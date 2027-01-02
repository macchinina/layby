// the private build & Layby — Next-Gen Modular Cockpit Engine
// Layby cockpit engine: 17 looks drawn on a canvas, fed by Layby (C.update) through the LaybyCockpit bridge.
'use strict';

(function () {
  const cv = document.getElementById('c');
  const ctx = cv.getContext('2d');
  let W = 0, H = 0, DPR = 1;
  // 6.2.1: the canvas fills the whole screen (FULL_H) and the music strip floats over its bottom; the looks lay
  // out in the part above the strip (H). INSET is the strip's height in CSS pixels, set by Layby (C.setInset).
  let FULL_H = 0, LAYOUT_H = 0, INSET = 0, artCovered = false;

  // Offscreen static caches (rebuilt only on resize or theme switch)
  const bgCanvas = document.createElement('canvas');
  const bgCtx = bgCanvas.getContext('2d');
  const fgCanvas = document.createElement('canvas');
  const fgCtx = fgCanvas.getContext('2d');
  let cacheKey = '';

  // URL params for standalone preview / rendering
  const params = new URLSearchParams(location.search);
  const urlBrand = params.get('brand'); // 'real' | 'inspired'
  const urlTheme = params.get('theme');
  const demoMode = params.get('demo') === '1';
  const showPickerParam = params.get('picker') === '1';
  const driveParam = params.get('driving') === '1';
  const longParam = demoMode && params.get('long') === '1'; // demo-only stress values for layout checks

  // Live telemetry state (same schema as SpaceshipView.kt)
  const D = {
    speed: null, src: 'none', hasLoc: false,
    pitch: 0, roll: 0, heading: 0,
    g: 1, gPeak: 0, lx: 0, ly: 0, trail: [],
    alt: null, press: null, lux: null, mag: null, rot: 0, batt: null,
    odo: null, fuel: null, range: null, trip: 0, driveMin: 0,
    driving: driveParam, np: null, wx: null, units: 'kmh',
    theme: urlTheme || 'ship',
    brand: urlBrand === 'real' ? 'real' : 'inspired',
  };

  if (demoMode) {
    Object.assign(D, {
      speed: 138, src: 'car', hasLoc: true,
      pitch: 3.5, roll: -8.5, heading: 312,
      g: 1.18, gPeak: 1.42, lx: -0.46, ly: 0.28,
      trail: [
        [-0.08, 0.02], [-0.14, 0.06], [-0.22, 0.12], [-0.31, 0.19],
        [-0.38, 0.23], [-0.42, 0.26], [-0.46, 0.28]
      ],
      alt: 418, press: 1014, lux: 240, mag: 44, rot: 12, batt: 87,
      odo: 42819, fuel: 74, range: 465, trip: 38.4, driveMin: 47,
      np: { label: 'Neon Coast – Midnight Drive', time: '1:42 / 3:44' },
      wx: { icon: '⛅', temp: 21, sky: 'PARTLY CLOUDY', hum: 54, press: 1016, wind: 14, aqi: 24, pm25: 7.2 },
    });
    if (longParam) {
      Object.assign(D, {
        speed: 188, odo: 1284519, range: 1265, trip: 1238.4, driveMin: 647, alt: 2418,
        np: { label: 'The Chemical Brothers – Hey Boy Hey Girl (Extended Mix)', time: '12:42 / 13:44' },
        wx: { icon: '⛈', temp: -12, sky: 'THUNDERSTORM WITH HEAVY RAIN', hum: 100, press: 1016, wind: 114, aqi: 124, pm25: 7.2 },
      });
    }
  }

  // Smoothed & derived physics state
  const S = {
    speed: demoMode ? D.speed : 0,
    rpm: demoMode ? 5850 : 850,
    gear: demoMode ? 4 : 1,
    lx: demoMode ? D.lx : 0,
    ly: demoMode ? D.ly : 0,
    roll: demoMode ? D.roll : 0,
    pitch: demoMode ? D.pitch : 0,
    boost: demoMode ? 0.72 : 0,
    t: 0,
    bootAt: performance.now() - (demoMode ? 5000 : 0),
    eggAt: 0,
    toastAt: 0,
    pickerOpen: showPickerParam,
    pickerCat: null, // null: the categories; else the looks in that category
    lastFrame: performance.now(),
  };

  const REGISTRY = [];
  const BY_ID = Object.create(null);

  function register(def) {
    REGISTRY.push(def);
    BY_ID[def.id] = def;
  }

  function currentTheme() {
    return BY_ID[D.theme] || REGISTRY[0];
  }

  function labelFor(t) {
    return t.name;
  }
  function titleFor(t) {
    return t.title;
  }

  const bridge = (m, a) => { try { window.LaybyCockpit && LaybyCockpit[m](a); } catch (_) {} };

  // Public bridge expected by SpaceshipView.kt
  let lastTheme = null;
  const C = {
    update(o) {
      if (o.units && o.units !== D.units) cacheKey = '';
      Object.assign(D, o);
      if (D.theme !== lastTheme) { lastTheme = D.theme; cacheKey = ''; }
    },
    boot() { S.bootAt = performance.now(); },
    setInset(px) { const v = Math.max(0, Math.round(+px || 0)); if (v !== INSET) { INSET = v; fit(); } },
    setBrand(b) { D.brand = b === 'real' ? 'real' : 'inspired'; cacheKey = ''; },
    nextTheme() {
      const ids = REGISTRY.map(t => t.id), i = ids.indexOf(D.theme);
      C.setTheme(ids[(i + 1) % ids.length]);
    },
    setTheme(id) {
      if (!BY_ID[id]) return;
      D.theme = id; lastTheme = id; cacheKey = '';
      S.bootAt = performance.now(); S.toastAt = performance.now();
      bridge('setTheme', id);
    },
  };
  window.C = C;

  // Miles: Layby already sends speed, distances and wind converted; here only the unit words the looks draw
  // change (KM/H -> MPH, km -> mi), whatever look and wherever it writes them.
  (function () {
    const P = CanvasRenderingContext2D.prototype, fill = P.fillText, stroke = P.strokeText, measure = P.measureText;
    const conv = (t) => {
      if (D.units !== 'mph' || typeof t !== 'string') return t;
      return t.replace(/KM\/H/g, 'MPH').replace(/km\/h/g, 'mph').replace(/\bKPH\b/g, 'MPH')
        .replace(/(\d|\b)( ?)KM\b/g, '$1$2MI').replace(/(\d|\b)( ?)km\b/g, '$1$2mi');
    };
    P.fillText = function (t, ...r) { return fill.call(this, conv(t), ...r); };
    P.strokeText = function (t, ...r) { return stroke.call(this, conv(t), ...r); };
    P.measureText = function (t) { return measure.call(this, conv(t)); };
  })();

  function fit() {
    DPR = Math.min(window.devicePixelRatio || 1, 2);
    W = cv.width = Math.max(1, Math.round(innerWidth * DPR));
    FULL_H = cv.height = Math.max(1, Math.round(innerHeight * DPR));
    // never less than half the screen for the looks, whatever the strip
    H = LAYOUT_H = Math.max(1, Math.min(FULL_H, Math.max(Math.round(FULL_H * 0.5), FULL_H - Math.round(INSET * DPR))));
    bgCanvas.width = W; bgCanvas.height = FULL_H;
    fgCanvas.width = W; fgCanvas.height = FULL_H;
    cacheKey = '';
  }
  addEventListener('resize', fit);
  fit();

  // ---------------- Fonts & Math Helpers ----------------
  const F = {
    mono: '"Roboto Mono", "SF Mono", "DejaVu Sans Mono", monospace',
    sans: 'Roboto, "Helvetica Neue", Arial, sans-serif',
    serif: 'Georgia, "Times New Roman", serif',
    cond: '"Roboto Condensed", "Arial Narrow", "Helvetica Neue", sans-serif',
    web: 'Arial, Helvetica, sans-serif',
  };

  function rnd(seed) {
    let s = (Math.abs(seed | 0) || 1) % 2147483647;
    return () => (s = (s * 16807) % 2147483647) / 2147483647;
  }
  const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
  const lerp = (a, b, t) => a + (b - a) * t;
  const deg = a => a * Math.PI / 180;
  const compass = d => ['N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW'][Math.floor((((d % 360) + 360 + 22.5) % 360) / 45) % 8];
  const aqiBand = a => a <= 20 ? ['GOOD', '#39e575'] : a <= 40 ? ['FAIR', '#a6e22e'] : a <= 60 ? ['MODERATE', '#ffd23f'] : a <= 80 ? ['POOR', '#ff9f1c'] : a <= 100 ? ['VERY POOR', '#ff3b3b'] : ['EXTREME', '#d042ff'];

  // ---------------- Drawing Primitives ----------------
  function lin(c, x1, y1, x2, y2, stops) {
    const g = c.createLinearGradient(x1, y1, x2, y2);
    stops.forEach((s, i) => {
      if (Array.isArray(s)) g.addColorStop(s[0], s[1]);
      else g.addColorStop(i / Math.max(1, stops.length - 1), s);
    });
    return g;
  }
  function rad(c, cx, cy, r1, r2, stops) {
    const g = c.createRadialGradient(cx, cy, r1, cx, cy, r2);
    stops.forEach((s, i) => {
      if (Array.isArray(s)) g.addColorStop(s[0], s[1]);
      else g.addColorStop(i / Math.max(1, stops.length - 1), s);
    });
    return g;
  }
  function circle(c, cx, cy, r, fill, stroke, lw) {
    c.beginPath(); c.arc(cx, cy, Math.max(0.1, r), 0, Math.PI * 2);
    if (fill) { c.fillStyle = fill; c.fill(); }
    if (stroke) { c.lineWidth = lw || 2; c.strokeStyle = stroke; c.stroke(); }
  }
  function line(c, x1, y1, x2, y2, col, lw, cap = 'round') {
    c.beginPath(); c.moveTo(x1, y1); c.lineTo(x2, y2);
    c.strokeStyle = col; c.lineWidth = lw; c.lineCap = cap; c.stroke();
  }
  function rrect(c, X, Y, w, h, r, fill, stroke, lw) {
    c.beginPath(); c.roundRect(X, Y, w, h, r);
    if (fill) { c.fillStyle = fill; c.fill(); }
    if (stroke) { c.lineWidth = lw || 2; c.strokeStyle = stroke; c.stroke(); }
  }
  function hexPath(c, cx, cy, rx, ry, cut = 0.24) {
    const dx = rx * cut;
    c.beginPath();
    c.moveTo(cx - rx + dx, cy - ry);
    c.lineTo(cx + rx - dx, cy - ry);
    c.lineTo(cx + rx, cy);
    c.lineTo(cx + rx - dx, cy + ry);
    c.lineTo(cx - rx + dx, cy + ry);
    c.lineTo(cx - rx, cy);
    c.closePath();
  }
  function chamfRect(c, X, Y, w, h, cut, fill, stroke, lw) {
    c.beginPath();
    c.moveTo(X + cut, Y);
    c.lineTo(X + w - cut, Y);
    c.lineTo(X + w, Y + cut);
    c.lineTo(X + w, Y + h - cut);
    c.lineTo(X + w - cut, Y + h);
    c.lineTo(X + cut, Y + h);
    c.lineTo(X, Y + h - cut);
    c.lineTo(X, Y + cut);
    c.closePath();
    if (fill) { c.fillStyle = fill; c.fill(); }
    if (stroke) { c.lineWidth = lw || 2; c.strokeStyle = stroke; c.stroke(); }
  }
  // ---------------- Text measuring & fitting ----------------
  // Every label is fitted with measureText so it holds with any fallback font on the head unit.
  function fontOf(px, opts = {}) {
    const { font = F.sans, weight = '700', italic = false } = opts;
    return `${italic ? 'italic ' : ''}${weight} ${px}px ${font}`;
  }
  function textW(c, s, size, opts = {}) {
    c.save(); c.font = fontOf(Math.max(8, Math.round(size)), opts);
    const w = c.measureText(String(s)).width;
    c.restore();
    return w;
  }
  // Cut a string to maxW with an ellipsis, using the font currently set on the context.
  function ellipsize(c, s, maxW) {
    s = String(s);
    if (c.measureText(s).width <= maxW) return s;
    let lo = 0, hi = s.length;
    while (lo < hi) {
      const mid = (lo + hi + 1) >> 1;
      if (c.measureText(s.slice(0, mid).trimEnd() + '…').width <= maxW) lo = mid; else hi = mid - 1;
    }
    return lo > 0 ? s.slice(0, lo).trimEnd() + '…' : '…';
  }
  // Shrink the font (down to minScale) and then ellipsize so the string fits maxW.
  function fitInfo(c, s, size, maxW, opts = {}) {
    const minScale = opts.minScale == null ? 0.62 : opts.minScale;
    s = String(s);
    let px = Math.max(8, Math.round(size));
    c.save(); c.font = fontOf(px, opts);
    let w = c.measureText(s).width;
    if (maxW > 0 && w > maxW) {
      px = Math.max(8, Math.min(px, Math.floor(px * Math.max(minScale, maxW / w))));
      c.font = fontOf(px, opts);
      w = c.measureText(s).width;
      if (w > maxW) { s = ellipsize(c, s, maxW); w = c.measureText(s).width; }
    }
    c.restore();
    return { s, px, w };
  }
  function txt(c, s, X, Y, size, col, opts = {}) {
    const { align = 'center', base = 'alphabetic', glow = 0, stroke = null, strokeW = 0, maxW = 0 } = opts;
    let px = Math.max(8, Math.round(size)), w = 0;
    s = String(s);
    if (maxW > 0) { const f = fitInfo(c, s, size, Math.max(4, maxW - (stroke ? strokeW : 0)), opts); s = f.s; px = f.px; w = f.w; }
    c.save();
    c.font = fontOf(px, opts);
    c.textAlign = align; c.textBaseline = base;
    if (stroke && strokeW > 0) {
      c.lineWidth = strokeW; c.strokeStyle = stroke; c.lineJoin = 'round';
      c.strokeText(s, X, Y);
    }
    if (glow > 0) { c.shadowColor = typeof glow === 'string' ? glow : col; c.shadowBlur = px * 0.42; }
    c.fillStyle = col;
    c.fillText(s, X, Y);
    if (!w) w = c.measureText(s).width;
    c.restore();
    return { size: px, width: w, text: s };
  }
  // fitText: draw s at (x, y) no wider than maxW (shrinks, then ellipsizes). Returns {size, width, text}.
  function fitText(c, s, X, Y, maxW, size, col, opts = {}) {
    return txt(c, s, X, Y, size, col, Object.assign({}, opts, { maxW }));
  }
  // Split a label into at most two balanced lines (breaks at spaces / " · ").
  function twoLines(c, s, size, opts = {}) {
    const words = String(s).split(' ').filter(w => w && w !== '·');
    const one = words.join(' ');
    let best = [one], bestW = textW(c, one, size, opts);
    const oneW = bestW;
    for (let i = 1; i < words.length; i++) {
      const a = words.slice(0, i).join(' '), b = words.slice(i).join(' ');
      const w = Math.max(textW(c, a, size, opts), textW(c, b, size, opts));
      if (w < bestW) { bestW = w; best = [a, b]; }
    }
    return { one, oneW, lines: best, twoW: bestW };
  }

  // Weather glyph (emoji) centred inside its own reserved square box; never spills outside it.
  function drawWxIcon(c, icon, cx, cy, box, col = '#ffffff') {
    if (!icon) return;
    c.save();
    let px = Math.max(8, Math.floor(box * 0.74));
    c.font = `${px}px sans-serif`;
    let m = c.measureText(icon);
    const hgt = (m.actualBoundingBoxAscent || px * 0.8) + (m.actualBoundingBoxDescent || px * 0.2);
    const k = Math.min(1, (box * 0.96) / Math.max(1, m.width), (box * 0.96) / Math.max(1, hgt));
    if (k < 1) { px = Math.max(6, Math.floor(px * k)); c.font = `${px}px sans-serif`; m = c.measureText(icon); }
    const asc = m.actualBoundingBoxAscent || px * 0.8, desc = m.actualBoundingBoxDescent || px * 0.2;
    c.textAlign = 'center'; c.textBaseline = 'alphabetic'; c.fillStyle = col;
    c.beginPath(); c.rect(cx - box / 2, cy - box / 2, box, box); c.clip();
    c.fillText(icon, cx, cy + (asc - desc) / 2);
    c.restore();
  }

  // ---------------- High-Craft Procedural Materials (Cached Layer Only) ----------------
  function fillCarbon(c, X, Y, w, h, cell = 10, base = '#0d0f13') {
    c.save();
    c.fillStyle = base; c.fillRect(X, Y, w, h);
    const p = document.createElement('canvas'); p.width = cell * 2; p.height = cell * 2;
    const pc = p.getContext('2d');
    pc.fillStyle = base; pc.fillRect(0, 0, cell * 2, cell * 2);
    // 2x2 diagonal twill highlight
    const g1 = pc.createLinearGradient(0, 0, cell, cell);
    g1.addColorStop(0, 'rgba(255,255,255,.11)'); g1.addColorStop(0.5, 'rgba(255,255,255,.03)'); g1.addColorStop(1, 'rgba(0,0,0,.22)');
    pc.fillStyle = g1;
    pc.fillRect(0, 0, cell, cell * 0.5);
    pc.fillRect(cell, cell * 0.5, cell, cell * 0.5);
    pc.fillRect(cell * 0.5, cell, cell, cell * 0.5);
    pc.fillRect(0, cell * 1.5, cell * 0.5, cell * 0.5);
    pc.fillRect(cell * 1.5, cell * 1.5, cell * 0.5, cell * 0.5);
    c.fillStyle = c.createPattern(p, 'repeat');
    c.fillRect(X, Y, w, h);
    c.restore();
  }

  function fillLeather(c, X, Y, w, h, col1 = '#1c1d20', col2 = '#0d0e10', seed = 7) {
    c.save();
    c.fillStyle = lin(c, X, Y, X, Y + h, [col1, col2]);
    c.fillRect(X, Y, w, h);
    const p = document.createElement('canvas'); p.width = 48; p.height = 48;
    const pc = p.getContext('2d'), R = rnd(seed);
    for (let i = 0; i < 140; i++) {
      pc.fillStyle = R() > 0.5 ? 'rgba(255,255,255,.035)' : 'rgba(0,0,0,.09)';
      pc.beginPath(); pc.arc(R() * 48, R() * 48, 0.7 + R() * 1.4, 0, Math.PI * 2); pc.fill();
    }
    c.fillStyle = c.createPattern(p, 'repeat');
    c.fillRect(X, Y, w, h);
    c.restore();
  }

  function fillWalnut(c, X, Y, w, h, seed = 13) {
    c.save();
    c.fillStyle = lin(c, X, Y, X + w, Y + h, ['#4d280f', '#7c431b', '#5a2d10', '#8b4f22', '#3d1e0a']);
    c.fillRect(X, Y, w, h);
    const R = rnd(seed);
    for (let i = 0; i < 55; i++) {
      const yy = Y + R() * h;
      c.beginPath(); c.moveTo(X, yy);
      c.bezierCurveTo(X + w * 0.3, yy + (R() - 0.5) * 40, X + w * 0.65, yy + (R() - 0.5) * 40, X + w, yy + (R() - 0.5) * 20);
      c.strokeStyle = R() > 0.3 ? 'rgba(25,10,2,.24)' : 'rgba(235,165,90,.10)';
      c.lineWidth = 1 + R() * 4; c.stroke();
    }
    // Burled knots
    for (let i = 0; i < 9; i++) {
      const kx = X + R() * w, ky = Y + R() * h, kr = 12 + R() * 34;
      for (let k = 3; k >= 1; k--) {
        c.beginPath(); c.ellipse(kx, ky, kr * k * 0.45, kr * k * 0.24, R() * 0.5, 0, Math.PI * 2);
        c.strokeStyle = 'rgba(22,8,2,.22)'; c.lineWidth = 1.6; c.stroke();
      }
    }
    // Glossy lacquer sheen
    c.fillStyle = lin(c, X, Y, X, Y + h * 0.45, ['rgba(255,245,220,.16)', 'rgba(255,255,255,0)']);
    c.fillRect(X, Y, w, h * 0.45);
    c.restore();
  }

  function fillBrushedMetal(c, X, Y, w, h, c1 = '#464a50', c2 = '#23262b', c3 = '#3a3e44') {
    c.save();
    c.fillStyle = lin(c, X, Y, X, Y + h, [c1, c2, c3]);
    c.fillRect(X, Y, w, h);
    const R = rnd(19);
    for (let i = 0; i < 120; i++) {
      const yy = Y + R() * h;
      line(c, X, yy, X + w, yy, R() > 0.5 ? 'rgba(255,255,255,.045)' : 'rgba(0,0,0,.07)', 1);
    }
    c.restore();
  }

  function fillEngineTurned(c, X, Y, w, h) {
    c.save();
    c.fillStyle = '#242629'; c.fillRect(X, Y, w, h);
    const r = Math.max(12, Math.min(w, h) * 0.032);
    const p = document.createElement('canvas'); p.width = r * 2; p.height = r * 2;
    const pc = p.getContext('2d');
    const swirl = (sx, sy) => {
      for (let k = 1; k <= 3; k++) {
        pc.beginPath(); pc.arc(sx, sy, r * k * 0.31, 0, Math.PI * 2);
        pc.strokeStyle = k === 2 ? 'rgba(255,255,255,.11)' : 'rgba(255,255,255,.05)';
        pc.lineWidth = 1.2; pc.stroke();
      }
    };
    swirl(r, r); swirl(0, 0); swirl(r * 2, 0); swirl(0, r * 2); swirl(r * 2, r * 2);
    c.fillStyle = c.createPattern(p, 'repeat');
    c.fillRect(X, Y, w, h);
    c.restore();
  }

  function drawStitching(c, pathFn, col = 'rgba(235,215,180,.65)', lw = 2) {
    c.save();
    c.setLineDash([lw * 3.5, lw * 2.8]);
    c.lineWidth = lw; c.strokeStyle = col; c.lineCap = 'round';
    pathFn(); c.stroke();
    c.restore();
  }

  // ---------------- Painted artwork (optional per look) ----------------
  // A look may sit on a painted picture of its dashboard (assets/cockpit/art/<file>), with EMPTY gauges and
  // screens: every number, needle and reading is still drawn live on top. Until the picture has loaded (or if
  // it is missing) the look draws its own coded housing, so nothing ever waits on it.
  const ART = {};
  function artImage(file) {
    let a = ART[file];
    if (!a) {
      a = ART[file] = { img: new Image(), ok: false };
      a.img.onload = () => { a.ok = true; cacheKey = ''; };
      a.img.src = 'art/' + file;
    }
    return a.ok ? a.img : null;
  }
  /** How a picture sits on a W×H screen: full height, sides cropped, but its middle [keep] part of the width
   *  (where the gauges are) always shows; on narrow screens it is scaled down to that part.
   *  Returns a mapper from picture fractions to pixels. */
  function artFit(img, W, H, keep = 0.62, fx = 0.5, band = [0, 1]) {
    const iw = img.naturalWidth, ih = img.naturalHeight;
    if (FULL_H > H && H === LAYOUT_H) return artFitUnder(img, W, H, FULL_H, keep, fx, band);
    let s = H / ih;
    if (iw * s * keep > W) s = W / (iw * keep);
    // A screen wider than the picture: grow it to the full width, cutting only above and below [band] (the
    // part of the picture with the instruments), instead of leaving blurred strips at the sides.
    if (iw * s < W) s = Math.max(s, Math.min(W / iw, H / (ih * Math.max(0.05, band[1] - band[0]))));
    const dw = iw * s, dh = ih * s;
    const oy = dh > H ? Math.min(0, Math.max(H - dh, H / 2 - (band[0] + band[1]) / 2 * dh)) : (H - dh) / 2;
    // centred on the part that matters (fx), without uncovering an edge when the picture is wider than the screen
    let ox = dw > W ? Math.min(0, Math.max(W - dw, W / 2 - fx * dw)) : (W - dw) / 2;
    return { s, ox, oy, dw, dh, x: f => ox + f * dw, y: f => oy + f * dh, h: f => f * dh };
  }
  /** 6.2.1, with the music strip: the picture also covers the strip (up to FH), while its [band] (the dials) stays in
   *  the part above it (H). Without a strip artFit is unchanged. */
  function artFitUnder(img, W, H, FH, keep, fx, band) {
    const iw = img.naturalWidth, ih = img.naturalHeight, bf = Math.max(0.05, band[1] - band[0]);
    let s = FH / ih;
    if (iw * s * keep > W) s = W / (iw * keep);
    if (iw * s < W) s = W / iw;
    s = Math.max(Math.min(s, H / (ih * bf)), Math.min(H / ih, W / (iw * keep))); // the dials fit above the strip
    const dw = iw * s, dh = ih * s;
    // dials centred in the part above the strip; the picture covers the whole screen where it can
    let oy = H / 2 - (band[0] + band[1]) / 2 * dh;
    // taller than the screen: cover it all; shorter: centred on the whole screen, as without the strip
    oy = dh >= FH ? Math.min(0, Math.max(FH - dh, oy)) : (FH - dh) / 2;
    oy = Math.min(H - band[1] * dh, Math.max(-band[0] * dh, oy));
    let ox = dw > W ? Math.min(0, Math.max(W - dw, W / 2 - fx * dw)) : (W - dw) / 2;
    return { s, ox, oy, dw, dh, x: f => ox + f * dw, y: f => oy + f * dh, h: f => f * dh };
  }
  /** Draws the picture; any screen area it doesn't cover gets a dark, blurred copy of it (drawn once, cached). */
  function drawArt(c, img, W, H, keep, fx, band) {
    const m = artFit(img, W, H, keep, fx, band), iw = img.naturalWidth, ih = img.naturalHeight;
    const FH = H === LAYOUT_H ? Math.max(H, FULL_H) : H;
    if (c === bgCtx) artCovered = true;
    c.fillStyle = '#050506'; c.fillRect(0, 0, W, FH);
    if (m.ox > 0 || m.oy > 0 || m.ox + m.dw < W - 1 || m.oy + m.dh < FH - 1) {
      const cs = Math.max(W / iw, FH / ih);
      c.save(); c.filter = `blur(${Math.round(H * 0.03)}px) brightness(.45)`;
      c.drawImage(img, (W - iw * cs) / 2, (FH - ih * cs) / 2, iw * cs, ih * cs);
      c.restore();
      // soft edge where the sharp picture meets its blurred copy
      c.save(); c.shadowColor = 'rgba(0,0,0,.7)'; c.shadowBlur = H * 0.04; c.fillStyle = '#000';
      c.fillRect(m.ox, m.oy, m.dw, m.dh); c.restore();
    }
    c.drawImage(img, m.ox, m.oy, m.dw, m.dh);
    return m;
  }

  const stripCanvas = document.createElement('canvas');
  function underStrip() {
    const gap = FULL_H - H; if (gap <= 0) return;
    stripCanvas.width = W; stripCanvas.height = gap;
    const sc = stripCanvas.getContext('2d');
    sc.drawImage(bgCanvas, 0, H - gap, W, gap, 0, 0, W, gap);
    bgCtx.save(); bgCtx.fillStyle = '#050506'; bgCtx.fillRect(0, H, W, gap);
    bgCtx.filter = `blur(${Math.round(gap * 0.12)}px) brightness(.4)`;
    bgCtx.translate(0, H + gap); bgCtx.scale(1, -1); bgCtx.drawImage(stripCanvas, 0, 0); // mirrored
    bgCtx.restore();
  }

  // ---------------- Realistic Gauge Hardware ----------------
  function drawBezel(c, cx, cy, r, style = 'chrome') {
    c.save();
    // Outer drop shadow
    c.shadowColor = 'rgba(0,0,0,.7)'; c.shadowBlur = r * 0.14; c.shadowOffsetY = r * 0.05;
    circle(c, cx, cy, r * 1.07, '#08090b');
    c.shadowBlur = 0; c.shadowOffsetY = 0;

    if (style === 'chrome' || style === 'silver' || style === 'tunnel') {
      const outerR = style === 'tunnel' ? r * 1.14 : r * 1.075;
      const g = lin(c, cx - outerR, cy - outerR, cx + outerR, cy + outerR,
        style === 'silver'
          ? [[0, '#e6eaee'], [0.25, '#899098'], [0.5, '#f8fafc'], [0.75, '#4c5259'], [1, '#c8cfd6']]
          : [[0, '#ffffff'], [0.22, '#7d838a'], [0.46, '#f4f7fa'], [0.7, '#32363c'], [0.88, '#b5bcc4'], [1, '#ffffff']]);
      circle(c, cx, cy, outerR, g);
      // Inner chamfered step
      const g2 = lin(c, cx + r, cy + r, cx - r, cy - r, ['#d8dde3', '#23262b', '#aeb4bc']);
      circle(c, cx, cy, r * 1.02, g2);
      if (style === 'tunnel') {
        // Deep barrel recess
        circle(c, cx, cy, r * 0.99, rad(c, cx, cy, r * 0.72, r * 1.02, ['#050506', '#16171a', '#020203']));
      }
    } else if (style === 'brass') {
      const g = lin(c, cx - r, cy - r, cx + r, cy + r, [[0, '#fff0b3'], [0.3, '#a87d24'], [0.55, '#f6d672'], [0.8, '#66480d'], [1, '#e8c458']]);
      circle(c, cx, cy, r * 1.08, g);
      circle(c, cx, cy, r * 1.02, lin(c, cx + r, cy + r, cx - r, cy - r, ['#e2be56', '#3d2a06', '#c9a13b']));
    } else if (style === 'carbon') {
      circle(c, cx, cy, r * 1.08, lin(c, cx, cy - r, cx, cy + r, ['#383d46', '#111317', '#292d34']));
      circle(c, cx, cy, r * 1.03, null, 'rgba(255,255,255,.16)', r * 0.014);
    } else if (style === 'yellow') {
      circle(c, cx, cy, r * 1.09, lin(c, cx - r, cy - r, cx + r, cy + r, ['#ffe866', '#c99700', '#ffd200', '#6d5000']));
      circle(c, cx, cy, r * 1.03, '#1a1a1a');
    } else if (style === 'dark') {
      circle(c, cx, cy, r * 1.05, lin(c, cx, cy - r, cx, cy + r, ['#444a52', '#17191d', '#2d3138']));
    }
    c.restore();
  }

  function drawGlassGlare(c, cx, cy, r, intensity = 0.16) {
    c.save();
    c.beginPath(); c.arc(cx, cy, r * 0.985, 0, Math.PI * 2); c.clip();
    // Upper curved specular reflection
    c.beginPath();
    c.ellipse(cx - r * 0.12, cy - r * 0.56, r * 0.88, r * 0.44, -0.18, 0, Math.PI * 2);
    c.fillStyle = lin(c, cx, cy - r, cx, cy - r * 0.1, [`rgba(255,255,255,${intensity})`, 'rgba(255,255,255,0)']);
    c.fill();
    // Subtle inner bevel vignette
    circle(c, cx, cy, r * 0.985, rad(c, cx, cy, r * 0.72, r * 0.99, ['rgba(0,0,0,0)', 'rgba(0,0,0,.38)']));
    c.restore();
  }

  function drawNeedle(c, cx, cy, angleRad, len, tail, w, col, capCol = '#1c1e22', glow = true) {
    c.save();
    c.translate(cx, cy);
    c.rotate(angleRad);
    // Cast drop shadow on dial face
    c.save();
    c.translate(w * 0.6, w * 0.9);
    c.beginPath();
    c.moveTo(-tail, -w * 0.65); c.lineTo(len, -w * 0.15); c.lineTo(len, w * 0.15); c.lineTo(-tail, w * 0.65);
    c.closePath();
    c.fillStyle = 'rgba(0,0,0,.48)';
    c.fill();
    c.restore();

    // Main tapered needle body
    if (glow) { c.shadowColor = col; c.shadowBlur = w * 1.8; }
    c.beginPath();
    c.moveTo(-tail, -w * 0.62);
    c.lineTo(len, -w * 0.14);
    c.lineTo(len + w * 0.3, 0);
    c.lineTo(len, w * 0.14);
    c.lineTo(-tail, w * 0.62);
    c.closePath();
    c.fillStyle = col;
    c.fill();
    c.shadowBlur = 0;

    // Bright center spine highlight
    line(c, -tail * 0.4, 0, len * 0.94, 0, 'rgba(255,255,255,.45)', Math.max(1, w * 0.22));
    c.restore();

    // Machined center cap
    const capR = Math.max(w * 1.65, len * 0.115);
    circle(c, cx, cy, capR * 1.12, lin(c, cx - capR, cy - capR, cx + capR, cy + capR, ['#c8cfd6', '#2a2e33', '#7f8790']));
    circle(c, cx, cy, capR * 0.85, rad(c, cx - capR * 0.25, cy - capR * 0.25, capR * 0.1, capR, ['#474c54', capCol, '#090a0c']));
  }

  // ---------------- Shared Instrument Widgets ----------------
  const SEG = { 0: 'abcdef', 1: 'bc', 2: 'abdeg', 3: 'abcdg', 4: 'bcfg', 5: 'acdfg', 6: 'acdefg', 7: 'abc', 8: 'abcdefg', 9: 'abcdfg', '-': 'g' };
  function draw7SegChar(c, X, Y, w, h, ch, col, dim = 'rgba(255,255,255,.06)') {
    const t = w * 0.21, s = w * 0.06, on = SEG[ch] || '';
    const sk = w * 0.09;
    const P = (px, py) => [X + px + sk * (1 - (py - Y) / h), py];
    const seg = (id, ax, ay, bx, by) => {
      const lit = on.includes(id);
      c.beginPath();
      if (Math.abs(ay - by) < 0.5) {
        c.moveTo(ax + s, ay); c.lineTo(ax + t / 2 + s, ay - t / 2); c.lineTo(bx - t / 2 - s, by - t / 2);
        c.lineTo(bx - s, by); c.lineTo(bx - t / 2 - s, by + t / 2); c.lineTo(ax + t / 2 + s, ay + t / 2);
      } else {
        c.moveTo(ax, ay + s); c.lineTo(ax + t / 2, ay + t / 2 + s); c.lineTo(bx + t / 2, by - t / 2 - s);
        c.lineTo(bx, by - s); c.lineTo(bx - t / 2, by - t / 2 - s); c.lineTo(ax - t / 2, ay + t / 2 + s);
      }
      c.closePath();
      if (lit) { c.shadowColor = col; c.shadowBlur = w * 0.35; c.fillStyle = col; }
      else { c.shadowBlur = 0; c.fillStyle = dim; }
      c.fill(); c.shadowBlur = 0;
    };
    const [ax, ay] = P(0, Y), [bx] = P(w, Y), [cx_, cy_] = P(0, Y + h / 2), [dx_] = P(w, Y + h / 2), [ex, ey] = P(0, Y + h), [fx] = P(w, Y + h);
    seg('a', ax, ay, bx, ay); seg('g', cx_, cy_, dx_, cy_); seg('d', ex, ey, fx, ey);
    seg('f', ax, ay, cx_, cy_); seg('b', bx, ay, dx_, cy_); seg('e', cx_, cy_, ex, ey); seg('c', dx_, cy_, fx, ey);
  }

  function draw7Seg(c, str, X, Y, h, col, align = 'center', dim = 'rgba(255,255,255,.06)') {
    const dw = h * 0.52, gap = h * 0.16, cw = h * 0.24;
    const chars = [...String(str)];
    const wOf = ch => /[0-9-]/.test(ch) ? dw + gap : ch === ' ' ? dw * 0.55 : cw + gap;
    let total = 0; chars.forEach(ch => total += wOf(ch));
    let x0 = align === 'center' ? X - total / 2 : align === 'right' ? X - total : X;
    const top = Y - h;
    for (const ch of chars) {
      if (/[0-9-]/.test(ch)) draw7SegChar(c, x0, top, dw, h, ch, col, dim);
      else if (ch === ':' || ch === '.') {
        c.save(); c.shadowColor = col; c.shadowBlur = h * 0.25;
        if (ch === ':') circle(c, x0 + cw * 0.5, top + h * 0.3, h * 0.065, col);
        circle(c, x0 + cw * 0.5, top + h * (ch === ':' ? 0.72 : 0.94), h * 0.065, col);
        c.restore();
      }
      x0 += wOf(ch);
    }
  }

  // Mechanical odometer drums
  function drawOdoDrums(c, str, cx, cy, h, bg = '#0e0f11', ink = '#f0f0f0') {
    const chars = [...String(str)];
    const dw = h * 0.72, gap = h * 0.07;
    const total = chars.length * (dw + gap) + h * 0.25;
    rrect(c, cx - total / 2, cy - h * 0.6, total, h * 1.2, h * 0.12, '#050506', 'rgba(255,255,255,.22)', 1.5);
    let x0 = cx - (chars.length * (dw + gap)) / 2;
    chars.forEach((ch, i) => {
      const last = i === chars.length - 1 && chars.length > 3;
      const g = lin(c, x0, cy - h * 0.5, x0, cy + h * 0.5, last ? ['#a8a8a8', '#ffffff', '#9e9e9e'] : ['#000', '#2b2d30', '#000']);
      rrect(c, x0, cy - h * 0.5, dw, h, h * 0.07, g, 'rgba(255,255,255,.15)', 0.8);
      txt(c, ch, x0 + dw / 2, cy + h * 0.06, h * 0.78, last ? '#b8141b' : ink, { base: 'middle', font: F.mono, weight: '700' });
      x0 += dw + gap;
    });
  }

  // Dot-matrix display text (cached bitmaps)
  const dmdCache = new Map();
  function drawDmd(c, str, X, Y, size, col, align = 'center', maxW = 0) {
    const rows = size > 55 ? 13 : 9, key = rows + '|' + str;
    let m = dmdCache.get(key);
    if (!m) {
      const oc = document.createElement('canvas'), o = oc.getContext('2d');
      o.font = `bold ${rows + 2}px monospace`;
      const w = Math.max(4, Math.ceil(o.measureText(str).width) + 2);
      oc.width = w; oc.height = rows + 3;
      o.font = `bold ${rows + 2}px monospace`; o.fillStyle = '#fff'; o.textBaseline = 'top';
      o.fillText(str, 1, 0);
      const d = o.getImageData(0, 0, w, rows + 3).data;
      m = { w, h: rows + 3, on: [] };
      for (let yy = 0; yy < m.h; yy++) for (let xx = 0; xx < w; xx++) m.on.push(d[(yy * w + xx) * 4 + 3] > 105);
      if (dmdCache.size > 400) dmdCache.clear();
      dmdCache.set(key, m);
    }
    if (maxW > 0 && (m.w * size) / rows > maxW) size = (maxW * rows) / m.w; // shrink to fit
    const cell = size / rows, total = m.w * cell;
    const x0 = align === 'center' ? X - total / 2 : align === 'right' ? X - total : X;
    const top = Y - size;
    c.save(); c.fillStyle = col; c.shadowColor = col; c.shadowBlur = cell * 1.2;
    for (let yy = 0; yy < m.h; yy++) {
      for (let xx = 0; xx < m.w; xx++) {
        if (m.on[yy * m.w + xx]) {
          c.beginPath(); c.arc(x0 + xx * cell + cell * 0.5, top + yy * cell + cell * 0.5, cell * 0.37, 0, Math.PI * 2); c.fill();
        }
      }
    }
    c.restore();
  }

  // Live Artificial Horizon inside any circle
  function drawHorizon(c, cx, cy, r, opts = {}) {
    const {
      sky = ['#0d355e', '#1c78b8'], gnd = ['#5a3717', '#261507'],
      lineCol = '#ffffff', accent = '#ffb020', pitchScale = 45,
      toon = false, grid = false
    } = opts;
    c.save();
    c.beginPath(); c.arc(cx, cy, r, 0, Math.PI * 2); c.clip();
    c.translate(cx, cy);
    c.rotate(-deg(S.roll));
    const off = clamp(S.pitch / pitchScale, -0.85, 0.85) * r;
    c.fillStyle = lin(c, 0, -r, 0, off, sky);
    c.fillRect(-r * 2, -r * 2, r * 4, r * 2 + off);
    c.fillStyle = lin(c, 0, off, 0, r, gnd);
    c.fillRect(-r * 2, off, r * 4, r * 2);
    if (grid) {
      for (let k = 1; k <= 5; k++) {
        const yy = off + Math.pow(k / 5, 1.7) * r;
        line(c, -r * 1.5, yy, r * 1.5, yy, 'rgba(255,255,255,.16)', 1);
      }
    }
    line(c, -r * 2, off, r * 2, off, lineCol, toon ? 4 : 2);
    for (const d of [-20, -10, 10, 20]) {
      const yy = off - (d / pitchScale) * r;
      const w = Math.abs(d) === 20 ? r * 0.28 : r * 0.16;
      line(c, -w, yy, w, yy, 'rgba(255,255,255,.72)', 1.5);
      txt(c, String(Math.abs(d)), w + r * 0.14, yy + r * 0.04, r * 0.11, 'rgba(255,255,255,.75)', { font: F.mono });
    }
    c.restore();

    // Bank angle arc ticks at top
    for (const a of [-45, -30, -15, 0, 15, 30, 45]) {
      const radA = deg(a - 90);
      line(c, cx + Math.cos(radA) * r * 0.86, cy + Math.sin(radA) * r * 0.86,
        cx + Math.cos(radA) * r * 0.96, cy + Math.sin(radA) * r * 0.96, 'rgba(255,255,255,.65)', a === 0 ? 2.5 : 1.2);
    }
    // Aircraft / car reference reticle
    const rw = r * 0.42;
    line(c, cx - rw, cy, cx - r * 0.12, cy, accent, Math.max(2.5, r * 0.055));
    line(c, cx + r * 0.12, cy, cx + rw, cy, accent, Math.max(2.5, r * 0.055));
    circle(c, cx, cy, Math.max(3, r * 0.055), null, accent, Math.max(2, r * 0.04));
  }

  // Live G-Force Radar inside any circle
  function drawGMeter(c, cx, cy, r, opts = {}) {
    const {
      bg = 'rgba(8,10,14,.92)', ringCol = 'rgba(255,255,255,.2)',
      dotCol = '#ff3b30', trailCol = '#ff3b30', textCol = '#ffffff',
      muted = 'rgba(255,255,255,.55)', maxG = 1.5, glow = true, hex = false
    } = opts;
    c.save();
    if (hex) {
      hexPath(c, cx, cy, r, r * 0.92); c.fillStyle = bg; c.fill(); c.clip();
      for (let k = 1; k <= 3; k++) { hexPath(c, cx, cy, r * k / 3, r * 0.92 * k / 3); c.strokeStyle = ringCol; c.lineWidth = 1.2; c.stroke(); }
    } else {
      circle(c, cx, cy, r, bg);
      for (let k = 1; k <= 3; k++) circle(c, cx, cy, r * k / 3, null, ringCol, k === 3 ? 2 : 1.1);
    }
    line(c, cx - r, cy, cx + r, cy, ringCol, 1.1);
    line(c, cx, cy - r, cx, cy + r, ringCol, 1.1);
    const sc = (r * 0.88) / maxG;
    // Trail
    let prev = null;
    D.trail.forEach(([tx, ty], i) => {
      const px = cx + clamp(tx, -maxG, maxG) * sc;
      const py = cy - clamp(ty, -maxG, maxG) * sc;
      if (prev) {
        c.globalAlpha = 0.12 + (i / Math.max(1, D.trail.length)) * 0.65;
        line(c, prev[0], prev[1], px, py, trailCol, Math.max(2, r * 0.04));
      }
      prev = [px, py];
    });
    c.globalAlpha = 1;
    // Live ball
    const dx = cx + clamp(S.lx, -maxG, maxG) * sc;
    const dy = cy - clamp(S.ly, -maxG, maxG) * sc;
    if (glow) { c.shadowColor = dotCol; c.shadowBlur = r * 0.25; }
    circle(c, dx, dy, Math.max(4, r * 0.09), dotCol, '#ffffff', 1.5);
    c.shadowBlur = 0;
    txt(c, `${(D.g || 0).toFixed(2)}G`, cx, cy + r * 0.72, r * 0.18, textCol, { font: F.mono, weight: '700', maxW: r * 1.1 });
    txt(c, `PK ${(D.gPeak || 0).toFixed(1)}`, cx, cy - r * 0.56, r * 0.13, muted, { font: F.mono, weight: '600', maxW: r * 1.3 });
    c.restore();
  }

  // Shift LED bar (Italian GT / F1 / Tuner / Rally)
  function drawShiftLights(c, cx, cy, w, r, ratio, count = 9, colors = null) {
    const cols = colors || (i => i < count * 0.45 ? '#2dff6a' : i < count * 0.78 ? '#ffd000' : '#ff2233');
    const step = w / Math.max(1, count - 1);
    const x0 = cx - w / 2;
    const flash = ratio > 0.92 && !D.driving && ((S.t / 80) | 0) % 2 === 0;
    for (let i = 0; i < count; i++) {
      const threshold = 0.52 + (i / count) * 0.44;
      const on = flash || ratio >= threshold;
      const col = typeof cols === 'function' ? cols(i) : cols[i % cols.length];
      const lx = x0 + i * step;
      c.save();
      circle(c, lx, cy, r * 1.25, '#090a0c', 'rgba(255,255,255,.18)', 1);
      if (on) { c.shadowColor = col; c.shadowBlur = r * 2.8; circle(c, lx, cy, r, col); circle(c, lx - r * 0.2, cy - r * 0.2, r * 0.35, 'rgba(255,255,255,.7)'); }
      else circle(c, lx, cy, r * 0.85, 'rgba(255,255,255,.06)');
      c.restore();
    }
  }

  // Classic analog clock face helper
  function drawAnalogClock(c, cx, cy, r, opts = {}) {
    const { face = '#111214', ink = '#f0f0f0', secCol = '#ff4b2b', bezel = 'chrome', roman = false, label = '' } = opts;
    drawBezel(c, cx, cy, r, bezel);
    circle(c, cx, cy, r * 0.96, face);
    const now = new Date();
    const h = now.getHours() % 12, m = now.getMinutes(), s = now.getSeconds() + (D.driving ? 0 : now.getMilliseconds() / 1000);
    for (let i = 0; i < 60; i++) {
      const a = deg(i * 6 - 90), maj = i % 5 === 0;
      line(c, cx + Math.cos(a) * r * (maj ? 0.77 : 0.85), cy + Math.sin(a) * r * (maj ? 0.77 : 0.85),
        cx + Math.cos(a) * r * 0.91, cy + Math.sin(a) * r * 0.91, ink, maj ? r * 0.038 : r * 0.015);
    }
    const R = ['XII', 'I', 'II', 'III', 'IV', 'V', 'VI', 'VII', 'VIII', 'IX', 'X', 'XI'];
    for (let i = 0; i < 12; i++) {
      if (!roman && i % 3 !== 0) continue;
      const a = deg(i * 30 - 90);
      txt(c, roman ? R[i] : String(i || 12), cx + Math.cos(a) * r * 0.62, cy + Math.sin(a) * r * 0.62 + r * 0.01,
        r * (roman ? 0.14 : 0.21), ink, { base: 'middle', font: roman ? F.serif : F.sans, weight: '700' });
    }
    if (label) txt(c, label, cx, cy + r * 0.36, r * 0.11, ink, { font: F.sans, weight: '700', maxW: r * 0.7 });
    const ha = deg(((h + m / 60) / 12) * 360 - 90);
    const ma = deg(((m + s / 60) / 60) * 360 - 90);
    const sa = deg((s / 60) * 360 - 90);
    line(c, cx - Math.cos(ha) * r * 0.12, cy - Math.sin(ha) * r * 0.12, cx + Math.cos(ha) * r * 0.48, cy + Math.sin(ha) * r * 0.48, ink, r * 0.07);
    line(c, cx - Math.cos(ma) * r * 0.15, cy - Math.sin(ma) * r * 0.15, cx + Math.cos(ma) * r * 0.74, cy + Math.sin(ma) * r * 0.74, ink, r * 0.048);
    if (!D.driving) line(c, cx - Math.cos(sa) * r * 0.2, cy - Math.sin(sa) * r * 0.2, cx + Math.cos(sa) * r * 0.82, cy + Math.sin(sa) * r * 0.82, secCol, r * 0.02);
    circle(c, cx, cy, r * 0.075, secCol);
    drawGlassGlare(c, cx, cy, r, 0.15);
  }

  // Standard compact telemetry list
  function tripPairs() {
    const list = [];
    if (D.odo != null) list.push(['ODO', `${Math.round(D.odo).toLocaleString('en')} km`]);
    if (D.fuel != null) list.push(['FUEL', `${D.fuel | 0}%`]);
    if (D.range != null) list.push(['RANGE', `${Math.round(D.range)} km`]);
    list.push(['TRIP', `${(D.trip || 0).toFixed(1)} km`]);
    list.push(['TIME', `${(D.driveMin / 60) | 0}:${String(D.driveMin % 60).padStart(2, '0')}`]);
    list.push(['ALT', D.alt == null ? '—' : `${D.alt | 0} m`]);
    return list.slice(0, 6);
  }

  // Shared top theme pill + bottom Now Playing dock
  let chipRect = null;
  // Geometry of the top-right theme chip (so titles can be fitted to stop short of it)
  function chipBox(theme, topY = H * 0.024) {
    const h = H * 0.056;
    const label = D.driving ? `▸  ${labelFor(theme)}` : `☰  ${labelFor(theme)}`;
    const size = h * 0.40;
    const maxTextW = W * 0.34 - h * 1.45;
    const f = fitInfo(ctx, label, size, maxTextW, { font: F.sans, weight: '800' });
    const w = f.w + h * 1.45;
    // Top left: the top right corner is where some cars put Android Auto's own floating Home button.
    return { x: W * 0.022, y: topY, w, h, label: f.s, size: f.px };
  }
  function drawThemeChip(c, theme, opts = {}) {
    const {
      bg = 'rgba(8,10,16,.72)', border = 'rgba(255,255,255,.28)',
      ink = '#ffffff', accent = '#2ef2ff', topY = H * 0.024
    } = opts;
    const b = chipBox(theme, topY), h = b.h, X = b.x;
    chipRect = { x: X, y: topY, w: b.w, h };
    rrect(c, X, topY, b.w, h, h * 0.48, bg, border, 2);
    // Cleanly separated colored dot on the left
    circle(c, X + h * 0.44, topY + h * 0.5, h * 0.13, accent);
    txt(c, b.label, X + h * 0.78, topY + h * 0.53, b.size, ink, { align: 'left', base: 'middle', font: F.sans, weight: '800' });
  }
  // Width available for a title that ends at x (right-aligned) or is centred on x, clear of the chip (top left)
  // and of the sensor lights beside it.
  function titleMaxW(theme, x, align = 'right', topY) {
    const b = chipBox(theme, topY), gap = W * 0.02, clearX = b.x + b.w + H * 0.2 + gap;
    if (align === 'center') return Math.max(40, Math.min(x - clearX, W * 0.98 - x) * 2);
    if (align === 'left') return Math.max(40, W * 0.97 - x);
    return Math.max(40, x - clearX);
  }

  // Clean, zero-overlap telemetry grid (left-aligned key, right-aligned value per column).
  // The key keeps its measured width; the value is fitted into what is left of the cell.
  function drawTripGrid(c, X, Y, w, h, opts = {}) {
    const { keyCol = 'rgba(255,255,255,.58)', valCol = '#ffffff', font = F.mono, keyFont = null, stroke = null, strokeW = 0, cols = 2, maxSize = 0 } = opts;
    const pairs = tripPairs();
    const rows = Math.ceil(pairs.length / cols);
    const padX = w * 0.05, colGap = w * (cols > 2 ? 0.05 : 0.07);
    const colW = (w - padX * 2 - colGap * (cols - 1)) / cols;
    const rowH = h / Math.max(1, rows);
    const cap = maxSize || H * 0.024;
    const kSize = Math.min(rowH * 0.34, colW * 0.125, cap * 0.8);
    const vSize = Math.min(rowH * 0.42, colW * 0.145, cap);
    pairs.forEach(([k, v], i) => {
      const col = i % cols, row = (i / cols) | 0;
      const cx0 = X + padX + col * (colW + colGap);
      const cy = Y + row * rowH + rowH * 0.56;
      const kf = txt(c, k, cx0, cy, kSize, keyCol, { align: 'left', base: 'middle', font: keyFont || font, weight: '800', maxW: colW * 0.4 });
      const vMax = colW - kf.width - Math.max(6, colW * 0.07) - (stroke ? strokeW * 1.5 : 0);
      txt(c, v, cx0 + colW, cy, vSize, typeof valCol === 'function' ? valCol(i) : valCol, { align: 'right', base: 'middle', font, weight: '800', stroke, strokeW, maxW: vMax, minScale: 0.6 });
    });
  }

  function drawNowPlayingDock(c, opts = {}) {
    const {
      y = H * 0.945, w = W * 0.48, h = H * 0.058,
      bg = 'rgba(8,14,18,.86)', border = 'rgba(46,242,255,.45)',
      ink = '#f2fff6', accent = '#1db954', font = F.sans, radius = null
    } = opts;
    if (D.npOverlay) return true; // Layby's own player sits over the cockpit
    if (!D.np) {
      if (D.driving) {
        txt(c, 'DRIVE VIEW · EYES ON THE ROAD', W / 2, y + h * 0.12, H * 0.024, 'rgba(255,255,255,.45)', { base: 'middle', font: F.mono, maxW: W * 0.7 });
      }
      return false;
    }
    const X = (W - w) / 2, Y = y - h / 2, r = radius == null ? h * 0.5 : radius;
    rrect(c, X, Y, w, h, r, bg, border, 2);
    const pad = h * 0.55, gap = h * 0.6;
    // Time is fitted first on the right; the title takes the rest and truncates with an ellipsis.
    const tf = D.np.time ? txt(c, D.np.time, X + w - pad, y + h * 0.04, h * 0.41, accent, { align: 'right', base: 'middle', font: F.mono, weight: '700', maxW: w * 0.36 }) : { width: 0 };
    const noteW = textW(c, '♫', h * 0.43, { font, weight: '700' });
    txt(c, '♫', X + pad, y + h * 0.04, h * 0.43, ink, { align: 'left', base: 'middle', font, weight: '700' });
    const lx = X + pad + noteW + h * 0.3;
    const maxW = X + w - pad - tf.width - (tf.width ? gap : 0) - lx;
    txt(c, D.np.label || '', lx, y + h * 0.04, h * 0.43, ink, { align: 'left', base: 'middle', font, weight: '700', maxW, minScale: 0.86 });
    return true;
  }

  // Weather block. Fixed zones so nothing can overlap:
  //   [icon box] [temperature / condition]   ← head row (icon has its own reserved square)
  //   HUM | WIND | BARO                        ← three equal columns, each fitted to its column
  //   AQI pill                                 ← full width
  function drawWeatherCompact(c, X, Y, w, h, opts = {}) {
    const { ink = '#ffffff', muted = 'rgba(255,255,255,.55)', accent = '#2ef2ff', font = F.sans, stroke = null, strokeW = 0, solidAqi = false } = opts;
    const wx = D.wx;
    if (!wx) {
      txt(c, D.hasLoc ? 'WEATHER · LOADING…' : 'ALLOW LOCATION FOR WEATHER', X + w / 2, Y + h / 2, h * 0.11, muted, { base: 'middle', font, maxW: w * 0.9 });
      return;
    }
    c.save();
    const hasAqi = wx.aqi != null;
    const padX = w * 0.05, ix = X + padX, iw = w - padX * 2;
    const headY = Y + h * (hasAqi ? 0.05 : 0.09), headH = h * (hasAqi ? 0.39 : 0.45);
    const statY = Y + h * (hasAqi ? 0.50 : 0.63), statH = h * (hasAqi ? 0.26 : 0.30);
    // Head row
    const box = Math.min(headH * 0.92, iw * 0.24);
    drawWxIcon(c, wx.icon, ix + box / 2, headY + headH * 0.5, box, ink);
    const tx = ix + box + Math.max(4, box * 0.2), tw = X + w - padX - tx;
    const tSize = Math.min(headH * 0.62, tw * 0.3);
    txt(c, `${r0(wx.temp)}°C`, tx, headY + headH * 0.36, tSize, ink, { align: 'left', base: 'middle', font, weight: '800', stroke, strokeW, maxW: tw });
    // Marked as the area's estimate (not measured by the car); an amber clock when it's old.
    const skyF = txt(c, 'AREA · ' + (wx.sky || ''), tx, headY + headH * 0.86, Math.min(headH * 0.23, tw * 0.1), muted, { align: 'left', base: 'middle', font, weight: '800', maxW: tw * 0.86 });
    if (isStale(wx)) staleMark(c, tx + skyF.width + headH * 0.16, headY + headH * 0.86, headH * 0.09);
    // Stats row
    const cols = [['HUM', (wx.hum == null ? '–' : `${wx.hum}%`)], ['WIND', `${r0(wx.wind)} km/h`], ['BARO', `${r0(wx.press)} hPa`]];
    const cw = iw / 3, cellW = cw - Math.max(4, cw * 0.1);
    cols.forEach(([k, v], i) => {
      const cx = ix + i * cw;
      txt(c, k, cx, statY + statH * 0.24, Math.min(statH * 0.30, cw * 0.15), muted, { align: 'left', base: 'middle', font, weight: '700', maxW: cellW });
      txt(c, v, cx, statY + statH * 0.74, Math.min(statH * 0.38, cw * 0.17), ink, { align: 'left', base: 'middle', font: F.mono, weight: '800', stroke, strokeW: strokeW * 0.6, maxW: cellW });
    });
    if (hasAqi) {
      const [band, col] = aqiBand(wx.aqi);
      const py = Y + h * 0.80, ph = h * 0.15;
      // Dark ink means a light panel: use a solid pill with dark text so the band stays readable
      const m = /^#([0-9a-f]{6})$/i.exec(ink);
      const lightPanel = solidAqi || !!m && (parseInt(m[1].slice(0, 2), 16) * 0.3 + parseInt(m[1].slice(2, 4), 16) * 0.59 + parseInt(m[1].slice(4, 6), 16) * 0.11) < 90;
      rrect(c, ix, py, iw, ph, ph / 2, lightPanel ? col : col + '33', lightPanel ? 'rgba(0,0,0,.55)' : col, 1.5);
      txt(c, `AQI ${wx.aqi} · ${band}`, X + w / 2, py + ph * 0.54, Math.min(ph * 0.58, w * 0.048), lightPanel ? '#10151c' : col, { base: 'middle', font, weight: '800', maxW: iw - ph });
    }
    c.restore();
  }

  /** Weather older than 45 minutes (the area service refreshes every 15). */
  const isStale = wx => wx && wx.ageMin != null && wx.ageMin > 45;
  /** The shared "out of date" sign: a small amber clock. */
  function staleMark(c, x, y, r) {
    c.save();
    circle(c, x, y, r, null, '#f2ae66', Math.max(1.5, r * 0.22));
    line(c, x, y, x, y - r * 0.6, '#f2ae66', Math.max(1.2, r * 0.2));
    line(c, x, y, x + r * 0.45, y, '#f2ae66', Math.max(1.2, r * 0.2));
    c.restore();
  }

  /**
   * The shared sensor lights (GPS, gyro, barometer), just right of the look's name chip. Solid = working,
   * half = unreliable, hollow ring = missing. Shape tells them apart, not only colour; nothing blinks.
   */
  function drawStatusLights(c) {
    const st = D.status; if (!st || !chipRect) return;
    const r = H * 0.011, gap = H * 0.05;
    const items = [['G', st.gps], ['Y', st.gyro], ['B', st.baro]];
    let x = chipRect.x + chipRect.w + H * 0.04; // just right of the chip
    const y = chipRect.y + chipRect.h * 0.5;
    const on = D.night ? '#15803d' : '#22c55e', weak = D.night ? '#b45309' : '#f59e0b';
    items.forEach(([k, v]) => {
      c.save();
      if (v === 'ok') circle(c, x, y, r, on);
      else if (v === 'weak') {
        circle(c, x, y, r, null, weak, Math.max(1.5, r * 0.25));
        c.beginPath(); c.arc(x, y, r, Math.PI / 2, Math.PI * 1.5); c.closePath(); c.fillStyle = weak; c.fill();
      } else circle(c, x, y, r, null, 'rgba(255,255,255,.3)', Math.max(1.5, r * 0.2));
      txt(c, k, x, y + r * 2.4, r * 1.5, 'rgba(255,255,255,.55)', { base: 'middle', font: F.mono, weight: '800' });
      c.restore();
      x += gap;
    });
  }

  // One-line weather: [icon box] "21°C · PARTLY CLOUDY", centred on cx as a group and fitted to maxW.
  function drawWeatherLine(c, cx, cy, maxW, size, col, opts = {}) {
    const wx = D.wx;
    if (!wx) { txt(c, opts.empty || 'WEATHER · --', cx, cy, size, col, Object.assign({ base: 'middle', maxW }, opts)); return; }
    const box = size * 1.5, gap = size * 0.45;
    const o = Object.assign({ weight: '800' }, opts, { align: 'left', base: 'middle' });
    const f = fitInfo(c, `${r0(wx.temp)}°C · ${wx.sky || ''}`, size, maxW - box - gap, o);
    const x0 = cx - (box + gap + f.w) / 2;
    drawWxIcon(c, wx.icon, x0 + box / 2, cy, box, col);
    txt(c, f.s, x0 + box + gap, cy + size * 0.04, f.px, col, o);
  }

  // ---------------- Visual Category Picker Overlay ----------------
  let pickerHits = [];
  const PICKER_CATS = [
    ['futuristic', 'FUTURISTIC'],
    ['cars', 'CLASSICS & SUPERCARS'],
    ['cartoon', 'CARTOON & POP'],
    ['f1', 'FORMULA ONE'],
  ];
  /** The categories that have looks (known ones first, anything else under OTHER). */
  function pickerCats() {
    const known = PICKER_CATS.map(p => p[0]);
    const out = PICKER_CATS.map(([id, lbl]) => ({ id, lbl, list: REGISTRY.filter(t => t.cat === id) }));
    const rest = REGISTRY.filter(t => !known.includes(t.cat));
    if (rest.length) out.push({ id: 'other', lbl: 'OTHER', list: rest });
    return out.filter(k => k.list.length);
  }
  function catOf(id) { const t = REGISTRY.find(x => x.id === id); return t && PICKER_CATS.some(p => p[0] === t.cat) ? t.cat : 'other'; }

  /** Step 1: one big card per category, with the colours of its looks and how many there are. */
  function drawCategories(c, cats, padX, topY, closeH, closeX) {
    const sans = F.sans;
    txt(c, 'SELECT COCKPIT', padX, topY + closeH * 0.53, H * 0.04, '#ffffff', { align: 'left', base: 'middle', font: sans, weight: '800', maxW: closeX - padX - W * 0.03 });
    const areaY = topY + closeH + H * 0.04, areaH = H - areaY - H * 0.04, gridW = W - padX * 2;
    const n = cats.length, gap = Math.max(10, W * 0.014);
    const cols = (W / H > 2.1 || n <= 3) ? n : Math.ceil(n / 2), rows = Math.ceil(n / cols);
    const cw = (gridW - gap * (cols - 1)) / cols, ch = (areaH - gap * (rows - 1)) / rows;
    const cur = catOf(D.theme), rad = Math.min(18, ch * 0.08);
    // One name size for every card, as large as the longest name allows
    let ns = Math.min(ch * 0.13, H * 0.07);
    cats.forEach(k => { const w = fitInfo(c, k.lbl, 100, 1e6, { font: sans, weight: '800' }).w; ns = Math.min(ns, (cw * 0.84 / w) * 100); });
    cats.forEach((k, i) => {
      const X = padX + (i % cols) * (cw + gap), Y = areaY + ((i / cols) | 0) * (ch + gap);
      const sel = k.id === cur;
      c.save(); c.beginPath(); c.roundRect(X, Y, cw, ch, rad); c.clip();
      c.fillStyle = sel ? '#1b2433' : '#10151e'; c.fillRect(X, Y, cw, ch);
      // Colour bands: one per look in the category (up to 8)
      const sw = k.list.slice(0, 8), bandH = ch * 0.5, bw = cw / sw.length;
      sw.forEach((t, j) => { c.fillStyle = lin(c, X + j * bw, Y, X + (j + 1) * bw, Y + bandH, t.swatch || ['#162030', '#0a0e18']); c.fillRect(X + j * bw, Y, bw + 1, bandH); });
      const fade = c.createLinearGradient(0, Y + bandH * 0.4, 0, Y + bandH); fade.addColorStop(0, 'rgba(0,0,0,0)'); fade.addColorStop(1, sel ? '#1b2433' : '#10151e');
      c.fillStyle = fade; c.fillRect(X, Y, cw, bandH);
      c.restore();
      txt(c, k.lbl, X + cw / 2, Y + ch * 0.68, ns, '#ffffff', { base: 'middle', font: sans, weight: '800', maxW: cw * 0.86 });
      txt(c, k.list.length + (k.list.length === 1 ? ' LOOK' : ' LOOKS'), X + cw / 2, Y + ch * 0.68 + ns * 1.15, ns * 0.55, sel ? '#cfd8e3' : 'rgba(255,255,255,.55)', { base: 'middle', font: F.mono, weight: '700', maxW: cw * 0.86 });
      rrect(c, X, Y, cw, ch, rad, null, sel ? '#ffffff' : 'rgba(255,255,255,.16)', sel ? Math.max(3, H * 0.005) : 1.2);
      pickerHits.push({ x: X, y: Y, w: cw, h: ch, action: 'cat', id: k.id });
    });
  }

  // Tidy grid of the looks in one category, equal-size cards, every name on one or two
  // full lines (same font size on every card), current look highlighted. All text is measured.
  function drawPicker(c) {
    pickerHits = [];
    c.save();
    c.fillStyle = 'rgba(5,7,12,.96)';
    c.fillRect(0, 0, W, Math.max(H, FULL_H)); // under the music strip too

    const padX = W * 0.035, topY = H * 0.035;
    const sans = F.sans;

    // Header: title left, close button right
    const closeH = H * 0.064;
    const cf = fitInfo(c, '✕  CLOSE', closeH * 0.4, W * 0.2, { font: sans, weight: '800' });
    const closeW = cf.w + closeH * 1.1, closeX = W - padX - closeW;
    rrect(c, closeX, topY, closeW, closeH, closeH * 0.5, 'rgba(255,255,255,.10)', 'rgba(255,255,255,.38)', 1.5);
    txt(c, cf.s, closeX + closeW / 2, topY + closeH * 0.53, cf.px, '#ffffff', { base: 'middle', font: sans, weight: '800' });
    pickerHits.push({ x: closeX, y: topY, w: closeW, h: closeH, action: 'close' });

    // Two steps: first the categories, then the looks in the chosen one.
    const cats = pickerCats();
    const open = cats.find(k => k.id === S.pickerCat);
    if (!open) { S.pickerCat = null; drawCategories(c, cats, padX, topY, closeH, closeX); c.restore(); return; }
    const bf = fitInfo(c, '‹  CATEGORIES', closeH * 0.4, W * 0.25, { font: sans, weight: '800' });
    const backW = bf.w + closeH * 1.1;
    rrect(c, padX, topY, backW, closeH, closeH * 0.5, 'rgba(255,255,255,.10)', 'rgba(255,255,255,.38)', 1.5);
    txt(c, bf.s, padX + backW / 2, topY + closeH * 0.53, bf.px, '#ffffff', { base: 'middle', font: sans, weight: '800' });
    pickerHits.push({ x: padX, y: topY, w: backW, h: closeH, action: 'back' });
    txt(c, open.lbl, padX + backW + W * 0.025, topY + closeH * 0.53, H * 0.04, '#8fe9ff', { align: 'left', base: 'middle', font: sans, weight: '800', maxW: closeX - padX - backW - W * 0.05 });
    const secs = [{ lbl: open.lbl, list: open.list }];

    const areaY = topY + closeH + H * 0.03, areaH = H - areaY - H * 0.028;
    const gridW = W - padX * 2;
    const headH = 0; // one category at a time: its name is in the header
    const gapX = Math.max(8, W * 0.009), gapY = Math.max(6, H * 0.014), secGap = H * 0.012;
    const nameOpts = { font: sans, weight: '800' };

    // Reference measurements (at 100px) for every name: best two-line split
    const meta = new Map();
    open.list.forEach(t => meta.set(t.id, twoLines(c, labelFor(t), 100, nameOpts)));

    // Pick the column count that gives the largest name font with everything on screen
    let best = null;
    for (let cols = 2; cols <= 6; cols++) {
      let rows = 0; secs.forEach(sc => rows += Math.ceil(sc.list.length / cols));
      const ch = (areaH - secs.length * headH - (secs.length - 1) * secGap - rows * gapY) / rows;
      const cw = (gridW - gapX * (cols - 1)) / cols;
      if (ch < 40 || cw < 60) continue;
      const availW = cw - Math.max(12, cw * 0.14);
      let size = ch * 0.145;
      meta.forEach(m => { size = Math.min(size, (availW / m.twoW) * 100); });
      const orphan = secs.some(sc => sc.list.length > cols && sc.list.length % cols === 1) ? 0.9 : 1;
      const score = size * orphan;
      if (!best || score > best.score + 0.01) best = { cols, rows, ch, cw, size, score, availW };
    }
    if (!best) { c.restore(); return; }
    const { cols, ch, cw, availW } = best;
    const nameSize = Math.max(8, Math.floor(best.size));
    const tagSize = Math.max(8, nameSize * 0.6);
    const showTag = ch >= nameSize * 5.2;
    const rad8 = Math.min(14, ch * 0.1);

    let y = areaY;
    secs.forEach((sc, si) => {

      sc.list.forEach((t, i) => {
        const col = i % cols, row = (i / cols) | 0;
        const X = padX + col * (cw + gapX), Y = y + row * (ch + gapY);
        const selected = t.id === D.theme;
        const accent = t.accent || '#ffffff';
        // Card body
        rrect(c, X, Y, cw, ch, rad8, selected ? '#1b2433' : '#10151e');
        // Swatch band (top) with a mini dial, clipped to the card's rounded top
        const bandH = ch * (showTag ? 0.36 : 0.40);
        c.save();
        c.beginPath(); c.roundRect(X, Y, cw, ch, rad8); c.clip();
        c.fillStyle = lin(c, X, Y, X + cw, Y + bandH, t.swatch || ['#162030', '#0a0e18']);
        c.fillRect(X, Y, cw, bandH);
        c.fillStyle = 'rgba(0,0,0,.18)'; c.fillRect(X, Y, cw, bandH);
        const mr = Math.min(bandH * 0.32, cw * 0.14), mx = X + cw / 2, my = Y + bandH * 0.5;
        circle(c, mx, my, mr, 'rgba(0,0,0,.45)', accent, Math.max(1.5, mr * 0.14));
        line(c, mx, my, mx + mr * 0.55, my - mr * 0.5, accent, Math.max(1.5, mr * 0.16));
        circle(c, mx, my, mr * 0.16, '#ffffff');
        c.restore();
        // Name: one or two full lines, same size on every card
        const m = meta.get(t.id);
        const lines = (m.oneW * nameSize) / 100 <= availW ? [m.one] : m.lines;
        const textTop = Y + bandH, textH = ch - bandH;
        const lh = nameSize * 1.16;
        const blockH = lines.length * lh + (showTag ? tagSize * 1.5 : 0);
        let ty = textTop + (textH - blockH) / 2 + lh * 0.5;
        lines.forEach(ln => {
          txt(c, ln, X + cw / 2, ty, nameSize, '#ffffff', { base: 'middle', font: sans, weight: '800', maxW: availW });
          ty += lh;
        });
        if (showTag && t.subtitle) {
          const tag = String(t.subtitle).split(' · ')[0];
          txt(c, tag, X + cw / 2, ty + tagSize * 0.2, tagSize, selected ? '#cfd8e3' : 'rgba(255,255,255,.55)', { base: 'middle', font: sans, weight: '500', maxW: availW });
        }
        // Outline + current-look marker
        rrect(c, X, Y, cw, ch, rad8, null, selected ? '#ffffff' : 'rgba(255,255,255,.14)', selected ? Math.max(3, H * 0.005) : 1.2);
        if (selected) {
          const ph = Math.max(12, bandH * 0.3);
          const pf = fitInfo(c, '✓ CURRENT', ph * 0.56, cw * 0.6, { font: sans, weight: '800' });
          const pw = pf.w + ph * 0.8;
          rrect(c, X + cw - pw - ph * 0.3, Y + ph * 0.3, pw, ph, ph / 2, '#ffffff');
          txt(c, pf.s, X + cw - pw / 2 - ph * 0.3, Y + ph * 0.3 + ph * 0.54, pf.px, '#0a0e16', { base: 'middle', font: sans, weight: '800' });
        }
        pickerHits.push({ x: X, y: Y, w: cw, h: ch, action: 'theme', id: t.id });
      });
      y += Math.ceil(sc.list.length / cols) * (ch + gapY) + secGap;
    });
    c.restore();
  }

  // ---------------- Physics & Main Render Loop ----------------
  function stepPhysics(dt, boot, eggK) {
    let targetSpeed = D.speed == null ? 0 : D.speed;
    if (eggK >= 0) targetSpeed = 141.6 * Math.min(1, eggK * 2.2);
    const sweep = boot < 1 ? Math.sin(boot * Math.PI) : 0;
    const goalSpeed = Math.max(targetSpeed, sweep * 240);
    const k = D.driving ? 0.65 : clamp(dt * 8, 0.05, 0.35);
    S.speed = lerp(S.speed, goalSpeed, k);
    S.lx = lerp(S.lx, D.lx || 0, k);
    S.ly = lerp(S.ly, D.ly || 0, k);
    S.roll = lerp(S.roll, (D.roll || 0) + sweep * 18, k);
    S.pitch = lerp(S.pitch, (D.pitch || 0) + sweep * 10, k);

    // Derive realistic gear (1..6) and RPM (850..8500) from speed + acceleration
    const v = S.speed;
    const bands = [0, 48, 86, 128, 172, 220, 320];
    let gear = 1;
    for (let g = 1; g <= 6; g++) { if (v >= bands[g - 1]) gear = g; }
    const low = bands[gear - 1], high = bands[gear];
    const frac = clamp((v - low) / Math.max(1, high - low), 0, 1);
    const baseRpm = v < 2 ? 850 : (2100 + frac * 5900);
    const accelKick = clamp((D.ly || 0) * 1400, -500, 1200);
    // Revs aren't measured (Android Auto doesn't share them): the rev dial follows the speed and the push of
    // acceleration, for the feel of it. The gear is likewise worked out from the speed (N when standing still); the RPM
    // number stays hidden outside the demo.
    // 6.0: with an OBD adapter the revs are the engine's own.
    const realRpm = D.obd && D.obd.rpm != null ? D.obd.rpm : null;
    const goalRpm = sweep > 0.01 ? 850 + sweep * 7800 : realRpm != null ? clamp(realRpm, 0, 9500) : clamp(baseRpm + accelKick, 800, 8800);
    S.gear = (demoMode || v >= 2) ? gear : 0;
    S.rpm = lerp(S.rpm, goalRpm, k);
    S.boost = lerp(S.boost, clamp((S.rpm - 2200) / 5500, 0, 1), k);
  }

  function frame(now) {
    requestAnimationFrame(frame);
    const dt = Math.min(0.1, (now - S.lastFrame) / 1000);
    if (D.driving && now - S.lastFrame < 230) return;
    S.lastFrame = now;
    S.t = now;

    const th = currentTheme();
    if (!th) return;

    const boot = (D.driving || demoMode) ? 1 : Math.min(1, (now - S.bootAt) / 1500);
    const eggK = !D.driving && S.eggAt && (now - S.eggAt) < 4500 ? (now - S.eggAt) / 4500 : -1;
    stepPhysics(dt, boot, eggK);

    // Rebuild static offscreen layers if needed
    const key = `${th.id}|${D.brand}|${W}x${H}`;
    if (cacheKey !== key) {
      cacheKey = key;
      bgCtx.clearRect(0, 0, W, FULL_H);
      fgCtx.clearRect(0, 0, W, FULL_H);
      artCovered = false;
      if (th.buildBg) th.buildBg(bgCtx, W, H, D, CK);
      // Looks without a picture: under the music strip, a dark blurred reflection of their lower part.
      if (FULL_H > H && !artCovered) underStrip();
      if (th.buildFg) th.buildFg(fgCtx, W, H, D, CK);
    }

    // 1. Static cached backdrop / cockpit housing
    ctx.clearRect(0, 0, W, FULL_H);
    ctx.drawImage(bgCanvas, 0, 0);

    // 2. Dynamic gauges, needles, animations
    const px = D.driving ? 0 : clamp(-S.lx * W * 0.008, -W * 0.012, W * 0.012);
    const py = D.driving ? 0 : clamp(S.ly * H * 0.006, -H * 0.01, H * 0.01);
    th.draw(ctx, W, H, D, S, CK, { boot, eggK, px, py });
    drawStatusLights(ctx);
    // Night: looks with their own night colours (th.night) draw them; older looks get a softer, dimmer picture.
    const filt = D.night && !th.night ? 'brightness(.72) saturate(.8)' : 'none';
    if (cv.style.filter !== filt) cv.style.filter = filt;

    // 3. Cached glass sheen / vignette overlay
    ctx.drawImage(fgCanvas, 0, 0);

    // 4. Easter egg overlay (1.21 Gigawatts)
    if (eggK >= 0) {
      if (eggK > 0.45 && eggK < 0.62) {
        ctx.fillStyle = `rgba(180,230,255,${Math.sin((eggK - 0.45) / 0.17 * Math.PI) * 0.8})`;
        ctx.fillRect(0, 0, W, H);
      }
      if (eggK > 0.55) {
        ctx.save(); ctx.globalAlpha = clamp(1 - (eggK - 0.55) / 0.45, 0, 1);
        txt(ctx, '1.21 GIGAWATTS!', W / 2, H * 0.52, H * 0.1, '#ffb020', { font: F.mono, weight: '900', glow: '#ff6a00', maxW: W * 0.9 });
        ctx.restore();
      }
    }

    // 5. Theme toast
    if (!demoMode && now - S.toastAt < 1400) {
      ctx.save();
      ctx.globalAlpha = clamp(1 - (now - S.toastAt) / 1400, 0, 1);
      rrect(ctx, W * 0.25, H * 0.42, W * 0.5, H * 0.15, 22, 'rgba(6,8,14,.85)', th.accent || '#2ef2ff', 2.5);
      txt(ctx, labelFor(th), W / 2, H * 0.505, H * 0.06, '#ffffff', { base: 'middle', font: F.sans, weight: '900', maxW: W * 0.46 });
      ctx.restore();
    }

    // 6. Visual category picker overlay
    if (S.pickerOpen && !D.driving) drawPicker(ctx);
  }

  // ---------------- Touch / Click Handling ----------------
  const taps = [];
  cv.addEventListener('click', e => {
    const x = e.clientX * DPR, y = e.clientY * DPR;
    const onChip = chipRect && x >= chipRect.x - 14 && x <= chipRect.x + chipRect.w + 14 && y >= chipRect.y - 14 && y <= chipRect.y + chipRect.h + 14;
    // While driving: no picker (too much to read), but one tap on the chip moves to the next look,
    // so you can try them on the road and keep the one that works best.
    if (D.driving) {
      S.pickerOpen = false;
      if (onChip) {
        // Next look in the same category: the road isn't the place to jump between styles
        const cat = catOf(D.theme), ids = REGISTRY.filter(t => catOf(t.id) === cat).map(t => t.id), i = ids.indexOf(D.theme);
        C.setTheme(ids[(i + 1) % ids.length]);
      }
      return;
    }
    if (S.pickerOpen) {
      for (const h of pickerHits) {
        if (x >= h.x && x <= h.x + h.w && y >= h.y && y <= h.y + h.h) {
          if (h.action === 'close') S.pickerOpen = false;
          else if (h.action === 'cat') S.pickerCat = h.id;
          else if (h.action === 'back') S.pickerCat = null;
          else if (h.action === 'theme') { C.setTheme(h.id); S.pickerOpen = false; }
          return;
        }
      }
      S.pickerOpen = false;
      return;
    }
    if (onChip) {
      S.pickerOpen = true; S.pickerCat = null;
      return;
    }
    const now = performance.now();
    taps.push(now);
    while (taps.length && now - taps[0] > 1200) taps.shift();
    if (taps.length >= 3 && (D.theme === 'ship' || D.theme === 'synth')) {
      taps.length = 0; S.eggAt = now;
    }
  });

  /** A rounded number, or a dash when the value is missing (never a made-up 0). */
  const r0 = v => (v == null || !isFinite(v)) ? '–' : Math.round(v);
  /** Gear and revs as text: invented values only in the demo, a dash in live mode (they aren't measured). */
  const gearTxt = () => S.gear ? String(S.gear) : 'N';
  // The RPM number only when real: the demo, or an OBD adapter (6.0).
  const rpmTxt = () => demoMode || (D.obd && D.obd.rpm != null) ? `RPM ${S.rpm | 0}` : 'RPM –';
  const CK = {
    gearTxt, rpmTxt, r0, isStale, staleMark,
    register, REGISTRY, BY_ID, F, rnd, clamp, lerp, deg, compass, aqiBand,
    lin, rad, circle, line, rrect, hexPath, chamfRect, txt,
    textW, ellipsize, fitInfo, fitText, twoLines, drawWxIcon, drawWeatherLine, chipBox, titleMaxW,
    /** A team or brand logo picture for a look: none in Layby (it shows no real brands). */
    logoImage() { return null; },
    fillCarbon, fillLeather, fillWalnut, fillBrushedMetal, fillEngineTurned, drawStitching,
    drawBezel, drawGlassGlare, drawNeedle, artImage, artFit, drawArt,
    draw7Seg, drawOdoDrums, drawDmd, drawHorizon, drawGMeter, drawShiftLights, drawAnalogClock,
    tripPairs, drawTripGrid, drawThemeChip, drawNowPlayingDock, drawWeatherCompact, labelFor, titleFor,
    start() {
      window.COCKPIT_THEMES = REGISTRY.map(t => t.id);
      requestAnimationFrame(frame);
    },
  };
  window.CK = CK;
})();
