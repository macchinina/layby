// Classic cars and supercars: Flat-Six GT (5 dials), Rosso GT, V12 Fighter,
// British GT (Walnut), American V8 Muscle, Autobahn GT, WRC Rally Stage
'use strict';

(function (CK) {
  const { F, clamp, deg, compass, lin, rad, circle, line, rrect, hexPath, chamfRect, txt,
    fillCarbon, fillLeather, fillWalnut, fillBrushedMetal, fillEngineTurned, drawStitching,
    drawBezel, drawGlassGlare, drawNeedle, drawOdoDrums, drawHorizon, drawGMeter,
    drawShiftLights, drawAnalogClock, tripPairs, drawTripGrid, drawThemeChip, drawNowPlayingDock,
    drawWeatherCompact, titleFor, textW, fitText, drawWxIcon, drawWeatherLine, titleMaxW, gearTxt,
    artImage, artFit, drawArt } = CK;

  // Helper: Draw realistic analog dial ticks & numbers.
  // Number size is chosen by measuring: neighbouring numerals never touch each other
  // (the font shrinks, and if that is not enough only every second numeral is printed).
  function drawScale(c, cx, cy, r, opts) {
    const { min = 0, max = 260, majorStep = 20, minorDiv = 2, startDeg = 135, spanDeg = 270,
      redFrom = null, ink = '#f2f2f2', redCol = '#e62222', font = F.sans, italic = false, numScale = 1,
      numR = 0.63, numSize = 0.135 } = opts;
    const nMaj = Math.round((max - min) / majorStep);
    const totalSteps = nMaj * minorDiv;
    const to = { font, weight: '800', italic };
    const labels = [];
    for (let k = 0; k <= nMaj; k++) {
      const val = min + k * majorStep;
      const a = deg(startDeg + spanDeg * (k / nMaj));
      labels.push({ val, s: String(Math.round(numScale === 1 ? val : val / numScale)), x: Math.cos(a) * r * numR, y: Math.sin(a) * r * numR });
    }
    const clash = (size, every) => {
      const pad = r * 0.04;
      const list = labels.filter((_, k) => k % every === 0);
      const ws = list.map(l => textW(c, l.s, size, to));
      for (let k = 1; k < list.length; k++) {
        const dx = Math.abs(list[k].x - list[k - 1].x), dy = Math.abs(list[k].y - list[k - 1].y);
        if (dx < (ws[k] + ws[k - 1]) / 2 + pad && dy < size * 0.74 + pad) return true;
      }
      // numerals must also stay clear of the tick ring
      for (let k = 0; k < list.length; k++) {
        if (Math.hypot(Math.abs(list[k].x) + ws[k] / 2, Math.abs(list[k].y) + size * 0.36) > r * 0.725) return true;
      }
      return false;
    };
    let every = 1, size = r * numSize;
    while (clash(size, every) && size > r * 0.085) size *= 0.96;
    if (clash(size, every)) { every = 2; size = r * numSize; while (clash(size, every) && size > r * 0.07) size *= 0.96; }

    for (let i = 0; i <= totalSteps; i++) {
      const frac = i / totalSteps;
      const val = min + frac * (max - min);
      const a = deg(startDeg + spanDeg * frac);
      const maj = i % minorDiv === 0;
      const isRed = redFrom != null && val >= redFrom;
      const col = isRed ? redCol : ink;
      const r1 = r * (maj ? 0.78 : 0.86), r2 = r * 0.93;
      line(c, cx + Math.cos(a) * r1, cy + Math.sin(a) * r1, cx + Math.cos(a) * r2, cy + Math.sin(a) * r2,
        col, maj ? Math.max(2, r * 0.028) : Math.max(1, r * 0.012));
    }
    labels.forEach((l, k) => {
      if (k % every !== 0) return;
      const col = redFrom != null && l.val >= redFrom ? redCol : ink;
      txt(c, l.s, cx + l.x, cy + l.y + r * 0.01, size, col, { base: 'middle', font, weight: '800', italic });
    });
    if (redFrom != null) {
      const a1 = deg(startDeg + spanDeg * ((redFrom - min) / (max - min)));
      const a2 = deg(startDeg + spanDeg);
      c.beginPath(); c.arc(cx, cy, r * 0.915, a1, a2);
      c.strokeStyle = redCol; c.lineWidth = r * 0.04; c.lineCap = 'butt'; c.stroke();
    }
  }
  // 240° sweep used by dials that carry a digital window in the (wider) bottom wedge
  const SW240 = { startDeg: 150, spanDeg: 240 };
  const sweepA = (ratio, sw = SW240) => deg(sw.startDeg + sw.spanDeg * clamp(ratio, 0, 1));
  const odoStr = D => (D.odo != null ? String(Math.round(D.odo) % 1000000).padStart(6, '0') : '042819');
  const hdgStr = D => `${String(Math.round(((D.heading || 0) % 360 + 360) % 360) % 360).padStart(3, '0')}° ${compass(D.heading || 0)}`;
  const clockStr = () => { const n = new Date(); return `${String(n.getHours()).padStart(2, '0')}:${String(n.getMinutes()).padStart(2, '0')}`; };

  // =========================================================================
  // 5. FLAT-SIX GT — ICONIC 5-DIAL OVERLAPPING BINNACLE (classic)
  // =========================================================================
  CK.register({
    id: 'classic', cat: 'cars',
    name: 'FLAT-SIX GT',
    title: 'LAYBY · FLAT-SIX GT',
    subtitle: '5-Dial Binnacle · Sport Chrono',
    accent: '#ff6a1a', swatch: ['#1f2126', '#0a0b0e'],

    buildBg(c, W, H) {
      // Sculpted dark stitched leather dashboard & binnacle hood
      fillLeather(c, 0, 0, W, H, '#1e2025', '#090a0d', 11);
      // Curved binnacle overhang arch shadow
      c.beginPath();
      c.moveTo(0, H * 0.34);
      c.bezierCurveTo(W * 0.16, H * 0.12, W * 0.84, H * 0.12, W, H * 0.34);
      c.lineTo(W, H * 0.86); c.lineTo(0, H * 0.86); c.closePath();
      c.fillStyle = lin(c, 0, H * 0.14, 0, H * 0.86, ['#060709', '#101216', '#07080a']);
      c.fill();
      // Contrast silver-grey French stitching along leather binnacle hood
      drawStitching(c, () => {
        c.beginPath(); c.moveTo(W * 0.02, H * 0.31);
        c.bezierCurveTo(W * 0.18, H * 0.105, W * 0.82, H * 0.105, W * 0.98, H * 0.31);
      }, 'rgba(215,220,228,.55)', 2);
      // Subtle lower brushed aluminum dash trim bar
      fillBrushedMetal(c, 0, H * 0.855, W, H * 0.018, '#b5bcc4', '#4e545c', '#9da4ac');
    },

    draw(c, W, H, D, S, CK, { px }) {
      // Geometry: the five dials overlap bezel-on-bezel only, so no dial face (and no text) is ever hidden.
      const cy = H * 0.57;
      const R = Math.min(W * 0.1175, H * 0.25);
      const rMid = R * 0.8, rOut = R * 0.66;
      const dxMid = R * 1.075 + rMid * 0.93;
      const dxOut = dxMid + rMid * 1.075 + rOut * 0.93;
      const cx = W * 0.5 + px * 0.35;

      // Sport Chrono Stopwatch mounted proud atop the center dash!
      const scR = Math.min(W * 0.055, H * 0.095);
      drawAnalogClock(c, W * 0.5, H * 0.125, scR, { face: '#111215', ink: '#f2f2f2', secCol: '#ff521a', bezel: 'silver', label: 'CHRONO' });

      // --- Outer dials first so the inner bezels sit on top ---
      // 1. Far-Left Dial: Fuel / Range pod
      const x1 = cx - dxOut, y1 = cy + R * 0.08;
      drawBezel(c, x1, y1, rOut, 'silver');
      circle(c, x1, y1, rOut * 0.97, rad(c, x1, cy, rOut * 0.1, rOut, ['#1a1c20', '#0a0b0d']));
      const fuelPct = D.fuel != null ? D.fuel : 74;
      c.beginPath(); c.arc(x1, y1, rOut * 0.75, deg(150), deg(390));
      c.strokeStyle = 'rgba(255,255,255,.1)'; c.lineWidth = rOut * 0.09; c.lineCap = 'round'; c.stroke();
      c.beginPath(); c.arc(x1, y1, rOut * 0.75, deg(150), deg(150 + 240 * clamp(fuelPct / 100, 0, 1)));
      c.strokeStyle = fuelPct < 20 ? '#ff3b30' : '#ff6a1a'; c.lineWidth = rOut * 0.09; c.lineCap = 'round'; c.stroke();
      txt(c, D.range != null ? 'FUEL · RANGE' : 'FUEL · TRIP', x1, y1 - rOut * 0.34, rOut * 0.125, '#9aa2ac', { weight: '700', maxW: rOut * 0.9 });
      txt(c, `${fuelPct | 0}%`, x1, y1 + rOut * 0.12, rOut * 0.34, '#ffffff', { font: F.mono, weight: '800', maxW: rOut * 1.05 });
      txt(c, D.range != null ? `${Math.round(D.range)} km` : `${(D.trip || 0).toFixed(1)} km`, x1, y1 + rOut * 0.42, rOut * 0.16, '#c5ccd4', { font: F.mono, maxW: rOut * 0.95 });
      drawGlassGlare(c, x1, y1, rOut, 0.16);

      // 5. Far-Right Dial: Weather & Altitude pod (icon in its own box above the temperature)
      const x5 = cx + dxOut;
      drawBezel(c, x5, y1, rOut, 'silver');
      circle(c, x5, y1, rOut * 0.97, rad(c, x5, cy, rOut * 0.1, rOut, ['#1a1c20', '#0a0b0d']));
      if (D.wx) {
        drawWxIcon(c, D.wx.icon, x5, y1 - rOut * 0.40, rOut * 0.52);
        txt(c, `${(D.wx.temp == null ? '–' : Math.round(D.wx.temp))}°C`, x5, y1 + rOut * 0.24, rOut * 0.30, '#ffffff', { font: F.mono, weight: '800', maxW: rOut * 1.35 });
        txt(c, `ALT ${D.alt == null ? '—' : (D.alt | 0) + ' m'}`, x5, y1 + rOut * 0.52, rOut * 0.14, '#9aa2ac', { font: F.mono, maxW: rOut * 1.2 });
      } else {
        txt(c, 'EXT TEMP', x5, y1 - rOut * 0.1, rOut * 0.16, '#9aa2ac', { maxW: rOut * 1.4 });
        txt(c, `ALT ${D.alt == null ? '—' : (D.alt | 0) + ' m'}`, x5, y1 + rOut * 0.3, rOut * 0.14, '#9aa2ac', { font: F.mono, maxW: rOut * 1.4 });
      }
      drawGlassGlare(c, x5, y1, rOut, 0.16);

      // 2. Inner-Left Dial: Classic 300 km/h Analog Speedometer + Odometer Drums (labels live in the bottom wedge)
      const x2 = cx - dxMid, y2 = cy + R * 0.02;
      drawBezel(c, x2, y2, rMid, 'silver');
      circle(c, x2, y2, rMid * 0.97, rad(c, x2, cy, rMid * 0.1, rMid, ['#1b1d21', '#0b0c0f']));
      drawScale(c, x2, y2, rMid * 0.94, { min: 0, max: 300, majorStep: 50, minorDiv: 5, startDeg: 135, spanDeg: 270, ink: '#eef2f5' });
      txt(c, 'km/h', x2, y2 + rMid * 0.36, rMid * 0.11, '#9aa2ac', { weight: '700', maxW: rMid * 0.4 });
      drawOdoDrums(c, odoStr(D), x2, y2 + rMid * 0.62, rMid * 0.13);
      drawNeedle(c, x2, y2, deg(135 + 270 * clamp(S.speed / 300, 0, 1)), rMid * 0.78, rMid * 0.18, rMid * 0.042, '#ff6a1a');
      drawGlassGlare(c, x2, y2, rMid, 0.18);

      // 4. Inner-Right Dial: G-Force & Heading pod
      const x4 = cx + dxMid;
      drawBezel(c, x4, y2, rMid, 'silver');
      drawGMeter(c, x4, y2, rMid * 0.95, { bg: '#0c0e12', ringCol: 'rgba(255,255,255,.2)', dotCol: '#ff6a1a', trailCol: '#ff944d', textCol: '#ffffff', muted: '#9aa2ac' });
      txt(c, hdgStr(D), x4, y2 - rMid * 0.73, rMid * 0.12, '#ff8b3d', { font: F.mono, weight: '700', maxW: rMid * 0.95 });
      drawGlassGlare(c, x4, y2, rMid, 0.16);

      // 3. CENTERPIECE: central tachometer. 240° sweep leaves a wide bottom wedge for
      //    the model plate and the digital speed/gear window, clear of every numeral.
      drawBezel(c, cx, cy, R, 'silver');
      circle(c, cx, cy, R * 0.97, rad(c, cx, cy, R * 0.1, R, ['#202328', '#0c0d10']));
      drawScale(c, cx, cy, R * 0.94, Object.assign({ min: 0, max: 8000, majorStep: 1000, minorDiv: 5, redFrom: 7000, ink: '#f2f5f8', redCol: '#e52521', numScale: 1000 }, SW240));
      txt(c, 'FLAT-SIX', cx, cy + R * 0.25, R * 0.09, '#b8c0c8', { weight: '800', maxW: R * 0.56 });
      txt(c, '1/min × 1000', cx, cy + R * 0.355, R * 0.068, '#8a929c', { weight: '600', maxW: R * 0.62 });
      // Recessed digital speed + gear window
      const bxw = R * 0.80, bxh = R * 0.34, bxx = cx - bxw / 2, bxy = cy + R * 0.415;
      rrect(c, bxx, bxy, bxw, bxh, R * 0.05, '#050608', 'rgba(255,255,255,.22)', 1.5);
      const split = bxx + bxw * 0.66;
      line(c, split, bxy + bxh * 0.18, split, bxy + bxh * 0.82, 'rgba(255,255,255,.16)', 1.2, 'butt');
      txt(c, D.src === 'none' ? '---' : String(S.speed | 0), (bxx + split) / 2, bxy + bxh * 0.40, R * 0.2, '#ffffff', { base: 'middle', font: F.mono, weight: '800', maxW: bxw * 0.58 });
      txt(c, 'km/h', (bxx + split) / 2, bxy + bxh * 0.82, R * 0.065, '#9aa2ac', { base: 'middle', maxW: bxw * 0.5 });
      txt(c, gearTxt(), (split + bxx + bxw) / 2, bxy + bxh * 0.42, R * 0.19, '#ff6a1a', { base: 'middle', font: F.mono, weight: '800', maxW: bxw * 0.26 });
      txt(c, 'GEAR', (split + bxx + bxw) / 2, bxy + bxh * 0.82, R * 0.055, '#9aa2ac', { base: 'middle', maxW: bxw * 0.28 });
      // Sweeping orange tach needle
      drawNeedle(c, cx, cy, sweepA(S.rpm / 8000), R * 0.80, R * 0.18, R * 0.044, '#ff6a1a');
      drawGlassGlare(c, cx, cy, R, 0.20);

      // Header + Now Playing + Theme Chip
      txt(c, titleFor(this), W * 0.965, H * 0.055, H * 0.028, '#dce2e8', { align: 'right', weight: '800', maxW: W * 0.5 - scR * 1.3 - W * 0.035 });
      drawNowPlayingDock(c, { y: H * 0.938, bg: 'rgba(12,13,16,.9)', border: 'rgba(255,106,26,.55)', accent: '#ff6a1a' });
      drawThemeChip(c, this, { bg: 'rgba(14,15,18,.86)', border: 'rgba(200,208,218,.45)', ink: '#f2f5f8', accent: '#ff6a1a' });
    }
  });

  // =========================================================================
  // 6. ITALIAN GT SUPERCAR — GIALLO MODENA YELLOW TACH + SHIFT LEDS (gt)
  // =========================================================================
  CK.register({
    id: 'gt', cat: 'cars',
    name: 'ROSSO GT',
    title: 'LAYBY · ROSSO GRAN TURISMO',
    subtitle: 'Yellow speed dial · twin screens',
    accent: '#ffd000', swatch: ['#6e0d14', '#1f0407'],
    // Painted dashboard (empty gauges); positions are fractions of the picture: x of its width, y and sizes of
    // its height. Without the picture the same positions are used on a virtual 2560×960 canvas.
    // Painted dashboard (model 2, scenery replaced by leather): where its dial and screens are.
    ARTS: { b: { file: 'rosso_gt.webp', keep: 0.82, dial: [0.4974, 0.478, 0.390], left: [0.14, 0.37, 0.325, 0.72], right: [0.675, 0.37, 0.86, 0.72] } },
    variant: 'b',
    // Coded housing (no picture yet): positions on a virtual 2560×960 canvas.
    L: { keep: 0.62, dial: [0.5, 0.50, 0.37], left: [0.205, 0.30, 0.335, 0.76], right: [0.665, 0.30, 0.795, 0.76] },

    /** Where everything sits on this screen (picture or coded housing). */
    place(W, H) {
      const V = this.ARTS[this.variant] || this.ARTS.b;
      const img = artImage(V.file), L = img ? V : this.L;
      // Compact screens (5:3, 4:3) zoom on the yellow dial; the side screens that no longer fit are left out.
      const compact = W / H < 1.75, iw = img ? img.naturalWidth : 2560, ih = img ? img.naturalHeight : 960;
      const keep = compact ? Math.max(0.36, L.dial[2] * 2 * ih / iw * 1.2 + 0.04) : L.keep;
      // Wider screens: fill the width, cropping only above and below the dial (6.0 fix for blurred side strips).
      const band = [Math.max(0, L.dial[1] - L.dial[2] - 0.03), Math.min(1, L.dial[1] + L.dial[2] + 0.03)];
      const m = artFit(img || { naturalWidth: 2560, naturalHeight: 960 }, W, H, keep, compact ? L.dial[0] : 0.5, band);
      const rect = a => ({ x: m.x(a[0]), y: m.y(a[1]), w: m.x(a[2]) - m.x(a[0]), h: m.y(a[3]) - m.y(a[1]) });
      const sideFits = b => b.x >= -W * 0.01 && b.x + b.w <= W * 1.01;
      return { img, keep, band, fx: compact ? L.dial[0] : 0.5, sideFits, m, cx: m.x(L.dial[0]), cy: m.y(L.dial[1]), r: m.h(L.dial[2]), left: rect(L.left), right: rect(L.right) };
    },

    buildBg(c, W, H) {
      const P = this.place(W, H);
      if (P.img) { drawArt(c, P.img, W, H, P.keep, P.fx, P.band); return; }
      // Coded housing until the painted one is there: leather hood, carbon bridge, three empty recesses.
      fillLeather(c, 0, 0, W, H, '#2a080c', '#0b0204', 23);
      c.save();
      c.beginPath();
      c.moveTo(W * 0.02, H * 0.2); c.quadraticCurveTo(W * 0.5, H * 0.02, W * 0.98, H * 0.2);
      c.lineTo(W * 0.96, H * 0.9); c.quadraticCurveTo(W * 0.5, H * 0.97, W * 0.04, H * 0.9); c.closePath();
      c.clip(); fillCarbon(c, 0, 0, W, H, 8, '#0b0c10'); c.restore();
      drawStitching(c, () => { c.beginPath(); c.moveTo(W * 0.02, H * 0.185); c.quadraticCurveTo(W * 0.5, H * 0.005, W * 0.98, H * 0.185); }, '#c9202c', 2.2);
      [P.left, P.right].forEach(b => {
        const cut = b.w * 0.12;
        c.save(); c.shadowColor = 'rgba(0,0,0,.8)'; c.shadowBlur = H * 0.03; c.shadowOffsetY = H * 0.01;
        chamfRect(c, b.x - 6, b.y - 6, b.w + 12, b.h + 12, cut, lin(c, b.x, b.y, b.x + b.w, b.y + b.h, ['#9aa1a9', '#2b2f35', '#c3c9cf']));
        c.restore();
        chamfRect(c, b.x, b.y, b.w, b.h, cut, lin(c, b.x, b.y, b.x, b.y + b.h, ['#0d0f13', '#050608']), '#c9202c', 1.2);
      });
      drawBezel(c, P.cx, P.cy, P.r, 'chrome');
    },

    draw(c, W, H, D, S, CK, { px }) {
      const P = this.place(W, H), { cx, cy } = P, r = P.r * (P.img ? 1.0 : 0.96);
      const mph = D.units === 'mph', top = mph ? 200 : 320, step = mph ? 20 : 40;
      const speedOk = D.src !== 'none';
      const v = speedOk ? Math.max(0, S.speed || 0) * (mph ? 0.621371 : 1) : 0;

      // 1. The yellow speed dial (the one thing to read): face, scale, needle, big digits.
      circle(c, cx, cy, r, rad(c, cx - r * 0.25, cy - r * 0.3, r * 0.05, r * 1.02, ['#ffe75a', '#f5c800', '#c99a00']));
      circle(c, cx, cy, r * 0.995, null, 'rgba(0,0,0,.35)', Math.max(2, r * 0.012));
      drawScale(c, cx, cy, r * 0.97, Object.assign({ min: 0, max: top, majorStep: step, minorDiv: 4, ink: '#141414', italic: true, numSize: 0.12 }, SW240));
      // Shift lights across the top of the face (simulated from speed, like before)
      drawShiftLights(c, cx, cy - r * 0.38, r * 0.62, r * 0.032, clamp(S.rpm / 8800, 0, 1), 7, i => i < 4 ? '#1f9d3a' : i < 6 ? '#d93a00' : '#c4001a');
      // Digital window: speed big, unit, gear tab
      const ww = r * 0.64, wh = r * 0.38, wx0 = cx - ww / 2, wy = cy + r * 0.27;
      rrect(c, wx0, wy, ww, wh, r * 0.06, '#0c0c0e', 'rgba(0,0,0,.6)', 2);
      const gw = ww * 0.24, gx = wx0 + ww - gw - ww * 0.05, sMid = (wx0 + gx) / 2;
      txt(c, speedOk ? String(Math.round(v)) : '—', sMid, wy + wh * 0.42, r * 0.24, '#ffffff', { base: 'middle', font: F.mono, weight: '800', maxW: (gx - wx0) * 0.86 });
      txt(c, mph ? 'MPH' : 'KM/H', sMid, wy + wh * 0.84, r * 0.075, '#ffd000', { base: 'middle', weight: '800', maxW: (gx - wx0) * 0.7 });
      rrect(c, gx, wy + wh * 0.16, gw, wh * 0.68, r * 0.04, '#c9121a');
      txt(c, gearTxt(), gx + gw / 2, wy + wh * 0.52, r * 0.16, '#ffffff', { base: 'middle', font: F.sans, weight: '900', italic: true, maxW: gw * 0.8 });
      drawNeedle(c, cx, cy, sweepA(v / top), r * 0.86, r * 0.18, r * 0.045, '#d4121a', '#141414', false);
      drawGlassGlare(c, cx, cy, r, 0.2);

      // 2. Left screen: area weather. Right screen: heading, clock, trip. Nothing else.
      const scr = (b, fn) => { if (!P.sideFits(b)) return; c.save(); c.beginPath(); c.rect(b.x, b.y, b.w, b.h); c.clip(); fn(b); c.restore(); };
      if (!P.sideFits(P.left) || !P.sideFits(P.right)) { // what the side screens showed, on one line under the digits
        const tc = D.wx && D.wx.temp != null ? ` · ${Math.round(D.wx.temp)}°C` : '';
        txt(c, `${clockStr()} · ${compass(D.heading || 0)}${tc}`, cx, wy + wh + r * 0.12, r * 0.075, '#141414', { base: 'middle', font: F.mono, weight: '800', maxW: r * 0.9 });
      }
      scr(P.left, b => {
        drawWeatherCompact(c, b.x + b.w * 0.04, b.y + b.h * 0.06, b.w * 0.92, b.h * 0.88, { ink: '#f7f3e8', muted: '#a39d90', accent: '#ffd000' });
      });
      scr(P.right, b => {
        const rr = Math.min(b.w * 0.3, b.h * 0.22), rx = b.x + b.w / 2, ry = b.y + b.h * 0.3;
        circle(c, rx, ry, rr, 'rgba(255,255,255,.03)', 'rgba(255,208,0,.55)', 2);
        const hd = ((D.heading || 0) % 360 + 360) % 360;
        for (let k = 0; k < 4; k++) {
          const a = deg(k * 90 - hd - 90);
          txt(c, 'NESW'[k], rx + Math.cos(a) * rr * 0.72, ry + Math.sin(a) * rr * 0.72, rr * 0.3, k === 0 ? '#ff3b3b' : '#cfc8b8', { base: 'middle', weight: '800' });
        }
        c.beginPath(); c.moveTo(rx, ry - rr * 1.12); c.lineTo(rx - rr * 0.12, ry - rr * 0.92); c.lineTo(rx + rr * 0.12, ry - rr * 0.92); c.closePath();
        c.fillStyle = '#ffd000'; c.fill();
        txt(c, hdgStr(D), rx, ry + rr * 0.02, rr * 0.34, '#ffffff', { base: 'middle', font: F.mono, weight: '800', maxW: rr * 1.2 });
        txt(c, clockStr(), rx, b.y + b.h * 0.7, Math.min(b.h * 0.16, b.w * 0.24), '#ffffff', { base: 'middle', font: F.mono, weight: '800', maxW: b.w * 0.9 });
        const trip = D.trip != null ? `TRIP ${(D.trip * (mph ? 0.621371 : 1)).toFixed(1)} ${mph ? 'mi' : 'km'}` : '';
        if (trip) txt(c, trip, rx, b.y + b.h * 0.88, Math.min(b.h * 0.07, b.w * 0.09), '#a39d90', { base: 'middle', font: F.mono, weight: '700', maxW: b.w * 0.9 });
      });

      drawNowPlayingDock(c, { y: H * 0.945, bg: 'rgba(20,4,7,.9)', border: '#ffd000', accent: '#ffd000' });
      drawThemeChip(c, this, { bg: 'rgba(20,4,7,.86)', border: '#ffd000', ink: '#f7ead0', accent: '#ce2b37' });
    }
  });

  // =========================================================================
  // 7. V12 FIGHTER — HEXAGONAL FIGHTER-JET COCKPIT (lambo — NEW!)
  // =========================================================================
  CK.register({
    id: 'lambo', cat: 'cars',
    name: 'V12 FIGHTER',
    title: 'LAYBY · V12 FIGHTER',
    subtitle: 'Hex Cowl · Boomerang RPM · Red Cover',
    accent: '#ff8000', swatch: ['#381c04', '#0b0b0e'],

    buildBg(c, W, H) {
      // Matte carbon stealth-fighter cockpit surround
      fillCarbon(c, 0, 0, W, H, 10, '#0a0b0e');
      // Sharp hexagonal sculpted stealth cowl framing the display
      c.save();
      c.beginPath();
      c.moveTo(W * 0.02, H * 0.28); c.lineTo(W * 0.14, H * 0.09); c.lineTo(W * 0.86, H * 0.09); c.lineTo(W * 0.98, H * 0.28);
      c.lineTo(W * 0.94, H * 0.86); c.lineTo(W * 0.80, H * 0.92); c.lineTo(W * 0.20, H * 0.92); c.lineTo(W * 0.06, H * 0.86);
      c.closePath();
      c.fillStyle = lin(c, 0, H * 0.09, 0, H * 0.92, ['#0e1016', '#050608', '#0c0d12']);
      c.fill();
      c.strokeStyle = '#ff8000'; c.lineWidth = 2.8; c.stroke();
      c.restore();
      // Signature V12 fighter Y-motif light accents in the left & right corners
      const drawY = (ox, dir) => {
        c.save(); c.shadowColor = '#ff8000'; c.shadowBlur = 14; c.strokeStyle = '#ff8000'; c.lineWidth = 3;
        c.beginPath(); c.moveTo(ox, H * 0.5); c.lineTo(ox + dir * W * 0.024, H * 0.5);
        c.moveTo(ox + dir * W * 0.024, H * 0.5); c.lineTo(ox + dir * W * 0.04, H * 0.44);
        c.moveTo(ox + dir * W * 0.024, H * 0.5); c.lineTo(ox + dir * W * 0.04, H * 0.56);
        c.stroke(); c.restore();
      };
      drawY(W * 0.035, 1); drawY(W * 0.965, -1);
    },

    draw(c, W, H, D, S, CK) {
      const cx = W * 0.5, u = H / 720;
      txt(c, titleFor(this), W * 0.955, H * 0.052, H * 0.028, '#ff981a', { align: 'right', weight: '900', italic: true, maxW: titleMaxW(this, W * 0.955) });

      // 1. Dramatic Slanted Boomerang Digital RPM Bar across top center!
      const segs = 34, rpmRat = clamp(S.rpm / 8800, 0, 1), lit = Math.round(rpmRat * segs);
      const bx0 = W * 0.16, bw = W * 0.68, baseY = H * 0.28;
      for (let i = 0; i < segs; i++) {
        const f = i / (segs - 1);
        const sx = bx0 + f * bw;
        const arch = Math.sin(f * Math.PI) * H * 0.095;
        const sy = baseY - arch;
        const bh = H * (0.042 + f * 0.045);
        const col = f < 0.6 ? '#f2f5f8' : f < 0.82 ? '#ffae00' : '#ff1e1e';
        c.save();
        c.transform(1, 0, -0.28, 1, sx, sy);
        if (i < lit) { c.shadowColor = col; c.shadowBlur = 12; }
        c.fillStyle = i < lit ? col : 'rgba(255,255,255,.08)';
        c.fillRect(0, -bh, (bw / segs) * 0.72, bh);
        c.restore();
        if (i % 4 === 0 && i <= 32) {
          txt(c, String(Math.round((i / 32) * 9)), sx + bh * 0.28 + (bw / segs) * 0.36, sy - bh - H * 0.012, H * 0.019, f >= 0.8 ? '#ff2a2a' : '#a8b0bc', { font: F.sans, weight: '900', italic: true });
        }
      }

      // 2. Massive Center Hexagonal Speed & Gear Display
      const hRx = W * 0.155, hRy = H * 0.205, hCy = H * 0.50;
      c.save();
      hexPath(c, cx, hCy, hRx, hRy, 0.22);
      c.fillStyle = rad(c, cx, hCy, 10, hRx, ['#1a1d26', '#090a0e']); c.fill();
      c.lineWidth = 3; c.strokeStyle = '#ff8000'; c.stroke();
      c.restore();
      // Gear (left of the slash) and speed (right of it): each has its own measured zone
      const divX = cx - hRx * 0.26;
      txt(c, gearTxt(), cx - hRx * 0.50, hCy + hRy * 0.26, hRy * 0.72, '#ff8000', { font: F.sans, weight: '900', italic: true, maxW: hRx * 0.34 });
      line(c, divX + hRx * 0.05, hCy - hRy * 0.5, divX - hRx * 0.05, hCy + hRy * 0.5, 'rgba(255,128,0,.4)', 2.5);
      const sMid = cx + hRx * 0.24;
      txt(c, D.src === 'none' ? '---' : String(S.speed | 0), sMid, hCy + hRy * 0.16, hRy * 0.62, '#ffffff', { font: F.sans, weight: '900', italic: true, maxW: hRx * 0.84 });
      txt(c, 'KM/H · CORSA', sMid, hCy + hRy * 0.52, hRy * 0.14, '#ffae00', { font: F.mono, weight: '800', maxW: hRx * 0.8 });

      // 3. Left Hex Tactical Wing: Hex G-Radar + Trip
      const lwX = W * 0.09, lwW = W * 0.23, lwY = H * 0.34, lwH = H * 0.48;
      chamfRect(c, lwX, lwY, lwW, lwH, 20 * u, 'rgba(14,16,22,.92)', 'rgba(255,128,0,.45)', 2);
      drawGMeter(c, lwX + lwW * 0.5, lwY + lwH * 0.32, Math.min(lwW * 0.32, lwH * 0.25), { bg: '#07080c', ringCol: 'rgba(255,128,0,.35)', dotCol: '#ff2e1f', trailCol: '#ffae00', hex: true });
      drawTripGrid(c, lwX + 4, lwY + lwH * 0.62, lwW - 8, lwH * 0.35, { keyCol: '#969da8', valCol: '#f2f5f8', font: F.mono });

      // 4. Right Hex Tactical Wing: Clock + Compass + Weather + Attitude
      const rwX = W - lwX - lwW;
      chamfRect(c, rwX, lwY, lwW, lwH, 20 * u, 'rgba(14,16,22,.92)', 'rgba(255,128,0,.45)', 2);
      txt(c, `${clockStr()} · ${hdgStr(D)}`, rwX + lwW * 0.5, lwY + H * 0.045, H * 0.021, '#ff981a', { font: F.mono, weight: '800', maxW: lwW * 0.84 });
      drawWeatherCompact(c, rwX + 4, lwY + H * 0.065, lwW - 8, lwH * 0.66, { ink: '#ffffff', muted: '#969da8', accent: '#ff8000', font: F.mono });
      txt(c, `PITCH ${S.pitch | 0}° · ROLL ${S.roll | 0}°`, rwX + lwW * 0.5, lwY + lwH * 0.90, H * 0.018, '#ffae00', { font: F.mono, weight: '700', maxW: lwW * 0.84 });

      // 5. Iconic Fighter-Jet Console Bar with RED FLIP-UP START BUTTON COVER!
      const cyB = H * 0.815;
      chamfRect(c, cx - W * 0.15, cyB - H * 0.068, W * 0.30, H * 0.125, 14 * u, '#14161c', 'rgba(255,255,255,.22)', 1.8);
      for (const sx of [cx - W * 0.11, cx - W * 0.075, cx + W * 0.075, cx + W * 0.11]) {
        rrect(c, sx - 7 * u, cyB - 18 * u, 14 * u, 34 * u, 4 * u, '#262a33', '#7a828e', 1.5);
        circle(c, sx, cyB - 8 * u, 5 * u, '#dce2e8');
      }
      const swW = W * 0.072, swH = H * 0.088;
      rrect(c, cx - swW / 2, cyB - swH / 2, swW, swH, 8 * u, lin(c, cx, cyB - swH / 2, cx, cyB + swH / 2, ['#ff3529', '#a80c06']), '#ff7a6b', 2);
      txt(c, 'START', cx, cyB - H * 0.008, H * 0.016, '#ffffff', { base: 'middle', weight: '900', maxW: swW * 0.84 });
      txt(c, 'ENGINE', cx, cyB + H * 0.016, H * 0.012, '#ffd0c4', { base: 'middle', weight: '700', maxW: swW * 0.84 });

      drawNowPlayingDock(c, { y: H * 0.955, w: W * 0.44, h: H * 0.05, bg: 'rgba(10,11,15,.94)', border: '#ff8000', accent: '#ffae00', font: F.mono, radius: 6 * u });
      drawThemeChip(c, this, { bg: 'rgba(14,16,22,.9)', border: '#ff8000', ink: '#ffffff', accent: '#ff8000' });
    }
  });

  // =========================================================================
  // 8. CLASSIC BRITISH GRAND TOURER (british)
  // =========================================================================
  CK.register({
    id: 'british', cat: 'cars',
    name: 'BRITISH RACING GT',
    title: 'LAYBY · BRITISH RACING GT',
    subtitle: 'Burled Walnut · Cream Dials · Brass',
    accent: '#d8b24c', swatch: ['#0b422d', '#5c3114'],

    buildBg(c, W, H) {
      // British Racing Green leather upper dash pad
      fillLeather(c, 0, 0, W, H * 0.24, '#0c4530', '#052116', 41);
      drawStitching(c, () => { line(c, 0, H * 0.20, W, H * 0.20, '#d8b24c', 1); }, '#d8b24c', 2);
      // Glossy Burled Walnut Veneer full fascia
      fillWalnut(c, 0, H * 0.22, W, H * 0.78, 17);
      // Brass inlay border trim
      line(c, 0, H * 0.22, W, H * 0.22, '#e3be58', 4);
      line(c, 0, H * 0.228, W, H * 0.228, '#6e4e10', 2);
      // Physical chrome toggle switches & jewel indicator lamps along center console
      const sy = H * 0.84;
      for (let i = 0; i < 5; i++) {
        const sx = W * 0.36 + i * W * 0.07;
        circle(c, sx, sy, H * 0.019, lin(c, sx - 12, sy - 12, sx + 12, sy + 12, ['#ffffff', '#686e75']), '#2a2216', 2);
        line(c, sx, sy, sx + (i % 2 ? 3 : -3), sy - H * 0.032, '#e6eaee', 5);
        circle(c, sx + (i % 2 ? 3 : -3), sy - H * 0.034, 4.5, '#ffffff');
      }
      // Glowing glass jewel indicator lamps (green, amber, ruby)
      [['#1fe065', W * 0.44], ['#ffae19', W * 0.50], ['#e82525', W * 0.56]].forEach(([col, jx]) => {
        circle(c, jx, H * 0.275, H * 0.015, '#c9a227', '#4a3508', 2);
        c.save(); c.shadowColor = col; c.shadowBlur = 10;
        circle(c, jx, H * 0.275, H * 0.01, col);
        circle(c, jx - 2, H * 0.272, H * 0.0035, 'rgba(255,255,255,.75)');
        c.restore();
      });
    },

    draw(c, W, H, D, S, CK, { px }) {
      txt(c, titleFor(this), W * 0.96, H * 0.085, H * 0.034, '#f1e5c8', { align: 'right', font: F.serif, weight: '700', maxW: titleMaxW(this, W * 0.96) });

      const cy = H * 0.53, rBig = Math.min(W * 0.135, H * 0.245);
      // 1. Left Large cream Cream-Face Speedometer (maker plate + odometer in the needle-free bottom wedge)
      const sx = W * 0.22 + px * 0.3;
      drawBezel(c, sx, cy, rBig, 'brass');
      circle(c, sx, cy, rBig * 0.96, rad(c, sx, cy, rBig * 0.1, rBig, ['#f9f2df', '#e3d5b3']));
      drawScale(c, sx, cy, rBig * 0.92, { min: 0, max: 260, majorStep: 20, minorDiv: 2, ink: '#1a1712', redFrom: 220, redCol: '#a61c1c', font: F.serif });
      txt(c, 'BRITISH', sx, cy + rBig * 0.33, rBig * 0.092, '#3a3225', { font: F.serif, weight: '700', maxW: rBig * 0.46 });
      txt(c, 'KM/H', sx, cy + rBig * 0.445, rBig * 0.066, '#5a4e3c', { font: F.serif, weight: '700', maxW: rBig * 0.5 });
      drawOdoDrums(c, odoStr(D), sx, cy + rBig * 0.61, rBig * 0.115);
      drawNeedle(c, sx, cy, deg(135 + 270 * clamp(S.speed / 260, 0, 1)), rBig * 0.78, rBig * 0.2, rBig * 0.036, '#141414', '#b8912e', false);
      drawGlassGlare(c, sx, cy, rBig, 0.22);

      // 2. Right Large cream Cream-Face Tachometer
      const tx = W * 0.78 + px * 0.3;
      drawBezel(c, tx, cy, rBig, 'brass');
      circle(c, tx, cy, rBig * 0.96, rad(c, tx, cy, rBig * 0.1, rBig, ['#f9f2df', '#e3d5b3']));
      drawScale(c, tx, cy, rBig * 0.92, { min: 0, max: 7000, majorStep: 1000, minorDiv: 4, redFrom: 5800, ink: '#1a1712', redCol: '#a61c1c', font: F.serif, numScale: 1000 });
      txt(c, 'RPM × 1000', tx, cy + rBig * 0.34, rBig * 0.085, '#3a3225', { font: F.serif, weight: '700', maxW: rBig * 0.5 });
      txt(c, `GEAR ${gearTxt()}`, tx, cy + rBig * 0.62, rBig * 0.13, '#0b4d34', { font: F.serif, weight: '800', maxW: rBig * 0.7 });
      drawNeedle(c, tx, cy, deg(135 + 270 * clamp(S.rpm / 7000, 0, 1)), rBig * 0.78, rBig * 0.2, rBig * 0.036, '#a61c1c', '#b8912e', false);
      drawGlassGlare(c, tx, cy, rBig, 0.22);

      // 3. Center Trio sized from the free zone between the big dials: Roman clock on top, G-meter + horizon below
      const zl = W * 0.22 + rBig * 1.08 + W * 0.012, zr = W * 0.78 - rBig * 1.08 - W * 0.012, zw = zr - zl;
      const zt = H * 0.305, zb = H * 0.775;
      const sumR = (zb - zt - H * 0.012) / 2.16;
      const rs = Math.min(zw / 4.5, sumR * 0.44), rc = Math.min(zw / 2.3, sumR - rs);
      const smY = zb - rs * 1.08, smDx = rs * 1.08 + W * 0.005;
      drawAnalogClock(c, W * 0.5, zt + rc * 1.08, rc, { face: '#f5ebd1', ink: '#1a1712', secCol: '#a61c1c', bezel: 'brass', roman: true });
      drawBezel(c, W * 0.5 - smDx, smY, rs, 'brass');
      drawGMeter(c, W * 0.5 - smDx, smY, rs * 0.96, { bg: '#f3e8ce', ringCol: 'rgba(30,25,18,.28)', dotCol: '#a61c1c', trailCol: '#0f5a3a', textCol: '#1a1712', muted: '#5a4e3c', glow: false });
      drawBezel(c, W * 0.5 + smDx, smY, rs, 'brass');
      drawHorizon(c, W * 0.5 + smDx, smY, rs * 0.96, { sky: ['#3b6ea5', '#a8c8e8'], gnd: ['#6b4a2a', '#3a2614'], accent: '#d8b24c' });

      // Brass-bolted Racing Green Trip & Weather Plaques (sides bottom)
      const pY = H * 0.805, pH = H * 0.112, pW = W * 0.305, u = H / 720;
      rrect(c, W * 0.03, pY, pW, pH, 10 * u, 'rgba(7,46,31,.94)', '#d8b24c', 2.5);
      drawTripGrid(c, W * 0.03, pY + pH * 0.06, pW, pH * 0.88, { keyCol: '#d8b24c', valCol: '#f1e5c8', font: F.serif, cols: 3 });
      const rpX = W * 0.97 - pW;
      rrect(c, rpX, pY, pW, pH, 10 * u, 'rgba(7,46,31,.94)', '#d8b24c', 2.5);
      drawWeatherLine(c, rpX + pW / 2, pY + pH * 0.34, pW * 0.9, H * 0.023, '#f1e5c8', { font: F.serif, weight: '700', empty: 'WEATHER · LOADING' });
      txt(c, `HDG ${hdgStr(D)} · ALT ${D.alt == null ? '—' : (D.alt | 0) + ' m'}`, rpX + pW / 2, pY + pH * 0.74, H * 0.018, '#d8b24c', { base: 'middle', font: F.mono, maxW: pW * 0.9 });

      drawNowPlayingDock(c, { y: H * 0.958, w: W * 0.44, h: H * 0.05, bg: 'rgba(7,46,31,.94)', border: '#d8b24c', accent: '#f6d672', font: F.serif });
      drawThemeChip(c, this, { bg: 'rgba(7,46,31,.9)', border: '#d8b24c', ink: '#f1e5c8', accent: '#d8b24c' });
    }
  });

  // =========================================================================
  // 9. AMERICAN V8 MUSCLE — TWIN CHROME TUNNEL PODS (muscle)
  // =========================================================================
  CK.register({
    id: 'muscle', cat: 'cars',
    name: 'DETROIT V8 MUSCLE',
    title: 'LAYBY · V8 MUSCLE',
    subtitle: 'Deep Chrome Tunnels · Engine-Turned Steel',
    accent: '#ff801a', swatch: ['#242426', '#0a0a0c'],

    buildBg(c, W, H) {
      fillLeather(c, 0, 0, W, H * 0.22, '#1c1c1e', '#08080a', 61);
      // Twin orange muscle racing stripes across top dash
      c.fillStyle = '#ff7714'; c.fillRect(W * 0.03, 0, W * 0.022, H * 0.22); c.fillRect(W * 0.06, 0, W * 0.022, H * 0.22);
      // Engine-turned machined aluminum dash fascia!
      fillEngineTurned(c, 0, H * 0.21, W, H * 0.79);
      // Heavy chrome horizontal dash molding bars
      c.fillStyle = lin(c, 0, H * 0.20, 0, H * 0.225, ['#ffffff', '#5e6268', '#e6eaee']);
      c.fillRect(0, H * 0.20, W, H * 0.022);
      c.fillStyle = lin(c, 0, H * 0.87, 0, H * 0.892, ['#ffffff', '#5e6268', '#e6eaee']);
      c.fillRect(0, H * 0.87, W, H * 0.022);
    },

    draw(c, W, H, D, S, CK, { px }) {
      const u = H / 720;
      txt(c, titleFor(this), W * 0.89, H * 0.10, H * 0.04, '#ffffff', { align: 'right', weight: '900', italic: true, glow: '#ff6a00', maxW: titleMaxW(this, W * 0.89) });

      const cy = H * 0.54, rBig = Math.min(W * 0.145, H * 0.255);
      // 1. Left Deep Chrome "Tunnel" Speedometer Pod (unit + odometer in the needle-free bottom wedge)
      const sx = W * 0.21 + px * 0.35;
      drawBezel(c, sx, cy, rBig, 'tunnel');
      circle(c, sx, cy, rBig * 0.92, '#0a0b0d');
      drawScale(c, sx, cy, rBig * 0.89, { min: 0, max: 260, majorStep: 20, minorDiv: 2, ink: '#ffffff', redFrom: 200, redCol: '#ff3b1f', font: F.cond });
      txt(c, 'KM/H', sx, cy + rBig * 0.36, rBig * 0.1, '#ff801a', { weight: '900', maxW: rBig * 0.42 });
      drawOdoDrums(c, odoStr(D), sx, cy + rBig * 0.58, rBig * 0.115);
      drawNeedle(c, sx, cy, deg(135 + 270 * clamp(S.speed / 260, 0, 1)), rBig * 0.76, rBig * 0.18, rBig * 0.052, '#ff6a00');
      drawGlassGlare(c, sx, cy, rBig * 0.94, 0.2);

      // 2. Right Deep Chrome "Tunnel" Tachometer Pod
      const tx = W * 0.79 + px * 0.35;
      drawBezel(c, tx, cy, rBig, 'tunnel');
      circle(c, tx, cy, rBig * 0.92, '#0a0b0d');
      drawScale(c, tx, cy, rBig * 0.89, { min: 0, max: 7000, majorStep: 1000, minorDiv: 4, redFrom: 5500, ink: '#ffffff', redCol: '#ff3b1f', font: F.cond, numScale: 1000 });
      txt(c, 'HEMI · RPM', tx, cy + rBig * 0.35, rBig * 0.09, '#ff801a', { weight: '900', maxW: rBig * 0.48 });
      txt(c, `GEAR ${gearTxt()}`, tx, cy + rBig * 0.61, rBig * 0.14, '#ffffff', { font: F.mono, weight: '900', maxW: rBig * 0.7 });
      drawNeedle(c, tx, cy, deg(135 + 270 * clamp(S.rpm / 7000, 0, 1)), rBig * 0.76, rBig * 0.18, rBig * 0.052, '#ff6a00');
      drawGlassGlare(c, tx, cy, rBig * 0.94, 0.2);

      // 3. Center Auxiliary Chrome Trio (Clock · G-Force · Horizon), sized from the free zone between the pods
      const zl = W * 0.21 + rBig * 1.14 + W * 0.012, zr = W * 0.79 - rBig * 1.14 - W * 0.012, zw = zr - zl;
      const stripY = H * 0.735, stripH = H * 0.118;
      const zt = H * 0.238, zb = stripY - H * 0.014;
      const sumR = (zb - zt - H * 0.012) / 2.15;
      const rs = Math.min(zw / 4.5, sumR * 0.44), rc = Math.min(zw / 2.3, sumR - rs);
      const smY = zb - rs * 1.075, smDx = rs * 1.075 + W * 0.005;
      drawAnalogClock(c, W * 0.5, zt + rc * 1.075, rc, { face: '#0b0b0c', ink: '#ffffff', secCol: '#ff6a00', bezel: 'chrome' });
      drawBezel(c, W * 0.5 - smDx, smY, rs, 'chrome');
      drawGMeter(c, W * 0.5 - smDx, smY, rs * 0.96, { bg: '#0a0a0c', ringCol: 'rgba(255,255,255,.22)', dotCol: '#ff6a00', trailCol: '#ffb020' });
      drawBezel(c, W * 0.5 + smDx, smY, rs, 'chrome');
      drawHorizon(c, W * 0.5 + smDx, smY, rs * 0.96, { accent: '#ff801a' });

      // Chrome-rimmed center trip/weather strip
      rrect(c, zl, stripY, zw, stripH, 8 * u, 'rgba(10,10,12,.92)', '#c8cfd6', 2.5);
      drawWeatherLine(c, W * 0.5, stripY + stripH * 0.32, zw * 0.9, H * 0.022, '#ff981a', { weight: '800' });
      txt(c, `FUEL ${D.fuel == null ? '--' : (D.fuel | 0) + '%'} · TRIP ${(D.trip || 0).toFixed(1)} km · ${compass(D.heading || 0)}`, W * 0.5, stripY + stripH * 0.72, H * 0.019, '#e8ecf0', { base: 'middle', font: F.mono, weight: '700', maxW: zw * 0.9 });

      drawNowPlayingDock(c, { y: H * 0.945, bg: 'rgba(10,10,12,.94)', border: '#ff801a', accent: '#ff801a' });
      drawThemeChip(c, this, { bg: 'rgba(10,10,12,.9)', border: '#d8dee6', ink: '#ff981a', accent: '#ff6a00' });
    }
  });

  // =========================================================================
  // 10. GERMAN AUTOBAHN GT (autobahn)
  // =========================================================================
  CK.register({
    id: 'autobahn', cat: 'cars',
    name: 'AUTOBAHN GT',
    title: 'LAYBY · AUTOBAHN GT',
    subtitle: 'Brushed Alu · Amber-Orange · Precision',
    accent: '#ff4e1a', swatch: ['#242830', '#0f1115'],

    buildBg(c, W, H) {
      fillBrushedMetal(c, 0, 0, W, H, '#252930', '#121418', '#1d2026');
      // Subtle German M / Motorsport tri-stripe at top left
      c.fillStyle = '#009ada'; c.fillRect(W * 0.03, H * 0.09, W * 0.035, 5);
      c.fillStyle = '#1b3d8f'; c.fillRect(W * 0.068, H * 0.09, W * 0.035, 5);
      c.fillStyle = '#e62325'; c.fillRect(W * 0.106, H * 0.09, W * 0.035, 5);
      // Recessed dark instrument trough
      rrect(c, W * 0.03, H * 0.14, W * 0.94, H * 0.74, 24, '#0b0d11', '#3b4048', 2);
      line(c, W * 0.06, H * 0.88, W * 0.94, H * 0.88, '#ff4e1a', 2.5);
    },

    draw(c, W, H, D, S, CK, { px }) {
      const u = H / 720;
      txt(c, titleFor(this), W * 0.97, H * 0.065, H * 0.03, '#f0f3f7', { align: 'right', weight: '700', maxW: titleMaxW(this, W * 0.97) });

      // Centre panel first; ring radius comes from the space left on each side so rings and panel never overlap.
      const cx = W * 0.5, cw = W * 0.27, ch = H * 0.67, cy0 = H * 0.175;
      const zl = W * 0.03 + W * 0.014, zr = cx - cw / 2 - W * 0.012;
      const cy = H * 0.47, rBig = Math.min((zr - zl) / 2.12, H * 0.27);
      const dOff = (zl + zr) / 2;

      // Left Precision Speedo Ring (ice white ticks + glowing amber swept arc)
      const lx = dOff + px * 0.3;
      drawBezel(c, lx, cy, rBig, 'dark');
      circle(c, lx, cy, rBig * 0.96, '#0d0f13');
      drawScale(c, lx, cy, rBig * 0.93, Object.assign({ min: 0, max: 300, majorStep: 50, minorDiv: 5, ink: '#edf1f5', redFrom: 250, redCol: '#ff4e1a', font: F.sans }, SW240));
      const spA = sweepA(S.speed / 300);
      c.save(); c.shadowColor = '#ff4e1a'; c.shadowBlur = 12;
      c.beginPath(); c.arc(lx, cy, rBig * 0.94, deg(150), Math.max(spA, deg(150.5))); c.strokeStyle = '#ff4e1a'; c.lineWidth = rBig * 0.04; c.lineCap = 'butt'; c.stroke();
      c.restore();
      drawNeedle(c, lx, cy, spA, rBig * 0.78, rBig * 0.15, rBig * 0.032, '#ff4e1a');
      txt(c, D.src === 'none' ? '---' : String(S.speed | 0), lx, cy + rBig * 0.60, rBig * 0.27, '#ffffff', { font: F.sans, weight: '300', maxW: rBig * 0.8 });
      txt(c, 'km/h', lx, cy + rBig * 0.76, rBig * 0.1, '#8c949e', { maxW: rBig * 0.6 });
      drawGlassGlare(c, lx, cy, rBig, 0.14);

      // Right Precision Tachometer Ring
      const rx = W - dOff + px * 0.3;
      drawBezel(c, rx, cy, rBig, 'dark');
      circle(c, rx, cy, rBig * 0.96, '#0d0f13');
      drawScale(c, rx, cy, rBig * 0.93, Object.assign({ min: 0, max: 8000, majorStep: 1000, minorDiv: 4, redFrom: 6800, ink: '#edf1f5', redCol: '#ff4e1a', numScale: 1000 }, SW240));
      drawNeedle(c, rx, cy, sweepA(S.rpm / 8000), rBig * 0.78, rBig * 0.15, rBig * 0.032, '#ff4e1a');
      txt(c, (S.gear ? `M${S.gear}` : gearTxt()), rx, cy + rBig * 0.60, rBig * 0.27, '#ff4e1a', { font: F.sans, weight: '700', maxW: rBig * 0.8 });
      txt(c, '1/min × 1000', rx, cy + rBig * 0.76, rBig * 0.088, '#8c949e', { maxW: rBig * 0.74 });
      drawGlassGlare(c, rx, cy, rBig, 0.14);

      // Center Crisp Digital Driver Info Panel (Horizon + G + Trip + Weather)
      rrect(c, cx - cw / 2, cy0, cw, ch, 14 * u, '#111419', 'rgba(255,255,255,.12)', 1.5);
      txt(c, `${clockStr()}  ·  ${hdgStr(D)}`, cx, cy0 + H * 0.038, H * 0.021, '#ff6836', { font: F.mono, weight: '700', maxW: cw * 0.88 });
      const mr = Math.min(cw * 0.2, H * 0.092);
      drawHorizon(c, cx - cw * 0.245, cy0 + H * 0.158, mr, { accent: '#ff4e1a' });
      drawGMeter(c, cx + cw * 0.245, cy0 + H * 0.158, mr, { bg: '#090b0f', ringCol: 'rgba(255,255,255,.2)', dotCol: '#ff4e1a', trailCol: '#ff8a5c' });
      line(c, cx - cw * 0.44, cy0 + H * 0.275, cx + cw * 0.44, cy0 + H * 0.275, 'rgba(255,255,255,.1)', 1);
      drawTripGrid(c, cx - cw / 2 + 4, cy0 + H * 0.285, cw - 8, H * 0.165, { keyCol: '#8c949e', valCol: '#f0f3f7', font: F.mono, keyFont: F.sans });
      line(c, cx - cw * 0.44, cy0 + H * 0.455, cx + cw * 0.44, cy0 + H * 0.455, 'rgba(255,255,255,.1)', 1);
      drawWeatherCompact(c, cx - cw * 0.48, cy0 + H * 0.462, cw * 0.96, H * 0.20, { ink: '#f0f3f7', muted: '#8c949e', accent: '#ff4e1a' });

      drawNowPlayingDock(c, { y: H * 0.94, bg: 'rgba(14,16,20,.92)', border: 'rgba(255,78,26,.55)', accent: '#ff4e1a' });
      drawThemeChip(c, this, { bg: 'rgba(18,20,24,.88)', border: '#4a4f58', ink: '#f0f3f7', accent: '#ff4e1a' });
    }
  });

  // =========================================================================
  // 11. WRC RALLY STAGE (rally)
  // =========================================================================
  CK.register({
    id: 'rally', cat: 'cars',
    name: 'RALLY STAGE',
    title: 'LAYBY · RALLY STAGE',
    subtitle: 'Roll Cage · Shift Cannon · Stopwatch',
    accent: '#ffd200', swatch: ['#133c82', '#17191c'],

    buildBg(c, W, H) {
      // Matte flocked anti-glare charcoal rally dash
      fillLeather(c, 0, 0, W, H, '#1e2024', '#101215', 91);
      // Exposed WRC Blue tubular roll-cage corner bars!
      const tube = (x1, y1, x2, y2) => {
        c.save(); c.lineCap = 'round';
        line(c, x1, y1, x2, y2, '#0c234d', H * 0.052);
        line(c, x1, y1, x2, y2, '#1d53b5', H * 0.036);
        line(c, x1 - 3, y1 - 3, x2 - 3, y2 - 3, 'rgba(140,195,255,.35)', H * 0.009);
        c.restore();
      };
      tube(0, H * 0.36, W * 0.09, 0);
      tube(W, H * 0.36, W * 0.91, 0);
      // Racing livery stripes along bottom edge
      c.fillStyle = '#1d53b5'; c.fillRect(0, H * 0.875, W, H * 0.015);
      c.fillStyle = '#ffd200'; c.fillRect(0, H * 0.890, W, H * 0.012);
    },

    draw(c, W, H, D, S, CK, { px }) {
      const u = H / 720;
      txt(c, titleFor(this), W * 0.89, H * 0.06, H * 0.032, '#ffd200', { align: 'right', weight: '900', italic: true, maxW: titleMaxW(this, W * 0.89) });

      // Side boxes first; the tach radius is derived from the gap so the bezel never covers them.
      const bx = W * 0.04, bw = W * 0.27, by = H * 0.16, bh = H * 0.68;
      const cx = W * 0.5 + px * 0.3, cy = H * 0.49;
      const rBig = Math.min((W * 0.5 - (bx + bw) - W * 0.014) / 1.10, H * 0.295);

      // 1. External Shift-Light Cannon mounted proud of the bezel (top-left), not under it
      const canR = H * 0.036, canD = rBig * 1.09 + canR * 1.15;
      const slx = cx - canD * 0.72, sly = cy - canD * 0.694;
      circle(c, slx, sly, canR, '#1a1c20', '#ffd200', 3);
      const shiftOn = S.rpm > 6500;
      if (shiftOn) { c.save(); c.shadowColor = '#ff1a1a'; c.shadowBlur = 24; circle(c, slx, sly, canR * 0.68, '#ff2626'); c.restore(); }
      else circle(c, slx, sly, canR * 0.68, '#4a1010');

      // 2. Center Giant White-Face Yellow-Bezel WRC Tachometer (240° sweep, window in the free bottom wedge)
      drawBezel(c, cx, cy, rBig, 'yellow');
      circle(c, cx, cy, rBig * 0.96, '#f8f9fa');
      drawScale(c, cx, cy, rBig * 0.92, Object.assign({ min: 0, max: 9000, majorStep: 1000, minorDiv: 4, redFrom: 7500, ink: '#111111', redCol: '#e30613', italic: true, numScale: 1000 }, SW240));
      txt(c, 'RPM × 1000', cx, cy + rBig * 0.30, rBig * 0.075, '#333', { weight: '900', italic: true, maxW: rBig * 0.6 });
      const ww = rBig * 0.84, wh = rBig * 0.36, wx0 = cx - ww / 2, wy = cy + rBig * 0.39;
      rrect(c, wx0, wy, ww, wh, 8 * u, '#0b0c0e', '#111', 2);
      const gw = ww * 0.27, gx = wx0 + ww - gw - ww * 0.05, sMid = (wx0 + gx) / 2;
      txt(c, D.src === 'none' ? '---' : String(S.speed | 0), sMid, wy + wh * 0.40, rBig * 0.21, '#ffd200', { base: 'middle', font: F.mono, weight: '900', maxW: (gx - wx0) * 0.84 });
      txt(c, 'KM/H', sMid, wy + wh * 0.82, rBig * 0.068, '#ffffff', { base: 'middle', weight: '800', maxW: (gx - wx0) * 0.7 });
      rrect(c, gx, wy + wh * 0.12, gw, wh * 0.76, 6 * u, '#e30613');
      txt(c, gearTxt(), gx + gw / 2, wy + wh * 0.53, rBig * 0.2, '#ffffff', { base: 'middle', font: F.mono, weight: '900', maxW: gw * 0.8 });
      drawNeedle(c, cx, cy, sweepA(S.rpm / 9000), rBig * 0.80, rBig * 0.18, rBig * 0.048, '#e30613', '#111', false);
      drawGlassGlare(c, cx, cy, rBig, 0.18);

      // 3. Left Co-Driver Digital Stage Computer (Blue/Yellow WRC Box)
      rrect(c, bx, by, bw, bh, 12 * u, '#103578', '#ffd200', 3.5);
      rrect(c, bx + 10 * u, by + 10 * u, bw - 20 * u, H * 0.045, 6 * u, '#ffd200');
      txt(c, 'STAGE COMPUTER · SS-04', bx + bw / 2, by + 10 * u + H * 0.024, H * 0.02, '#111', { base: 'middle', weight: '900', italic: true, maxW: bw - 44 * u });
      const mr = Math.min(bw * 0.195, H * 0.098);
      drawGMeter(c, bx + bw * 0.27, by + H * 0.195, mr, { bg: '#091836', ringCol: 'rgba(255,210,0,.4)', dotCol: '#ffd200', trailCol: '#ff2626' });
      drawHorizon(c, bx + bw * 0.73, by + H * 0.195, mr, { accent: '#ffd200' });
      const lbY = by + H * 0.325, lbH = bh - H * 0.345, lbPad = 14 * u;
      rrect(c, bx + 12 * u, lbY, bw - 24 * u, lbH, 8 * u, '#09152b', 'rgba(255,210,0,.4)', 1.5);
      const pairs = tripPairs(), rowH = (lbH - lbPad) / pairs.length, rowW = bw - 24 * u - lbPad * 2;
      pairs.forEach(([k, v], i) => {
        const ty = lbY + lbPad / 2 + rowH * (i + 0.5);
        const kf = txt(c, k, bx + 12 * u + lbPad, ty, Math.min(H * 0.018, rowH * 0.5), '#ffd200', { align: 'left', base: 'middle', font: F.mono, weight: '800', maxW: rowW * 0.36 });
        txt(c, v, bx + bw - 12 * u - lbPad, ty, Math.min(H * 0.024, rowH * 0.62), '#ffffff', { align: 'right', base: 'middle', font: F.mono, weight: '800', maxW: rowW - kf.width - rowW * 0.06 });
      });

      // 4. Right: Mechanical Rally Stopwatch (Top) + Stage Weather Card (Bottom)
      const rx = W - bx - bw;
      const cardY = H * 0.50, cardH = H * 0.34;
      const stR = Math.min(bw * 0.34, (cardY - by - H * 0.04) / 2.18);
      const stY = cardY - H * 0.016 - stR * 1.09;
      // Stopwatch top crown + red pusher
      rrect(c, rx + bw * 0.5 - 12 * u, stY - stR * 1.09 - 14 * u, 24 * u, 20 * u, 4 * u, '#c8cfd6', '#222', 2);
      rrect(c, rx + bw * 0.5 + stR * 0.62, stY - stR * 0.98, 20 * u, 16 * u, 4 * u, '#e30613', '#222', 2);
      drawAnalogClock(c, rx + bw * 0.5, stY, stR, { face: '#ffffff', ink: '#111', secCol: '#e30613', bezel: 'yellow', label: 'STAGE' });

      rrect(c, rx, cardY, bw, cardH, 12 * u, '#103578', '#ffd200', 3.5);
      txt(c, `HDG ${hdgStr(D)}`, rx + bw / 2, cardY + H * 0.042, H * 0.022, '#ffd200', { font: F.mono, weight: '900', maxW: bw * 0.86 });
      drawWeatherCompact(c, rx + 6, cardY + H * 0.055, bw - 12, cardH - H * 0.065, { ink: '#ffffff', muted: '#b8cef5', accent: '#ffd200', font: F.mono });

      drawNowPlayingDock(c, { y: H * 0.942, bg: 'rgba(16,53,120,.94)', border: '#ffd200', accent: '#ffd200' });
      drawThemeChip(c, this, { bg: 'rgba(16,53,120,.92)', border: '#ffd200', ink: '#ffd200', accent: '#e30613' });
    }
  });
})(window.CK);
