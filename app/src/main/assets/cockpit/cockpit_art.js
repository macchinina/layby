// Painted cockpits (Dec 2026): each look below sits on a painting of its dashboard (assets/cockpit/art/), whose
// gauges and screens are EMPTY. Everything you read is drawn live on top, inside the painted recesses:
// speed (dial, half-dial or digits), gear, heading, clock, area weather, trip.
// Until a painting has loaded, or if it is missing, the look keeps drawing its original coded version.
// V12 Fighter (lambo) and Rosso GT (gt, its own painting in cockpits_cars.js) are not touched here.
'use strict';

(function (CK) {
  const { F, clamp, deg, compass, circle, line, rrect, txt, textW, drawWxIcon, drawNowPlayingDock, drawThemeChip,
    gearTxt, artImage, artFit, drawArt, drawGMeter, BY_ID } = CK;

  // ---------------------------------------------------------------------------------------------------------
  // Slots, in fractions of the painting: circles [cx, cy, r] (x of width, y and r of height),
  // boxes [x0, y0, x1, y1]. Roles: speed, weather, clock, compass, trip, combo (clock + heading + temp),
  // gmeter (the G-force ball, from the phone's sensors), data (trip, drive time, and range or altitude).
  // A reading is never shown twice: combo lines and the speed screen's info leave out what another slot shows.
  // Styles: face (dial colour, null = draw straight on the recess), ink, accent, needle, font, digits.
  // ---------------------------------------------------------------------------------------------------------
  const SANS = 'sans', MONO = 'mono', SERIF = 'serif';
  const LOOKS = {
    // ---- Cars
    classic: { file: 'classic.webp', keep: 0.70, max: 300,
      st: { face: '#0d0e10', ink: '#f2f2ee', accent: '#e86842', needle: '#e86842', font: SANS },
      slots: [
        { c: [0.500, 0.485, 0.255], role: 'speed' },
        { c: [0.323, 0.545, 0.185], role: 'clock' },
        { c: [0.660, 0.545, 0.185], role: 'compass' },
        { c: [0.215, 0.575, 0.150], role: 'weather' },
        { c: [0.770, 0.575, 0.150], role: 'trip' }] },
    british: { file: 'british.webp', keep: 0.76, max: 200,
      st: { face: '#efe3c2', ink: '#2a2118', accent: '#8a1c12', needle: '#1d1a16', font: SERIF },
      slots: [
        { c: [0.5665, 0.452, 0.300], role: 'speed' },
        { c: [0.217, 0.472, 0.140], role: 'weather' },
        { c: [0.359, 0.474, 0.140], role: 'clock' },
        { c: [0.782, 0.474, 0.140], role: 'compass' }] },
    muscle: { file: 'muscle.webp', keep: 0.84, max: 240,
      st: { face: '#080706', ink: '#ff8a2a', accent: '#ff5a1a', needle: '#ff6a1f', font: SANS, glow: '#ff6a1f' },
      slots: [
        { c: [0.293, 0.534, 0.300], role: 'speed' },
        { c: [0.5175, 0.587, 0.160], role: 'clock' },
        { c: [0.672, 0.587, 0.160], role: 'compass' },
        { c: [0.831, 0.587, 0.160], role: 'weather' }] },
    autobahn: { file: 'autobahn.webp', keep: 0.66, max: 260,
      st: { face: '#0b0c0e', ink: '#f4f2ec', accent: '#f0a449', needle: '#f0a449', font: SANS },
      slots: [
        { c: [0.342, 0.529, 0.335], role: 'speed' },
        { c: [0.6545, 0.529, 0.335], role: 'combo' }] },
    rally: { file: 'rally.webp', keep: 0.84, max: 220,
      st: { face: null, ink: '#ffb030', accent: '#ffac33', needle: '#ffac33', font: MONO, digits: 'seg' },
      slots: [
        { r: [0.325, 0.245, 0.665, 0.630], role: 'speed', info: true },
        { c: [0.2005, 0.472, 0.148], role: 'gmeter' }] },

    // ---- Cartoon
    stone: { file: 'stone.webp', keep: 0.66, max: 160,
      st: { face: null, ink: '#5a2a12', accent: '#8a3a1a', needle: '#f3ead6', font: SERIF, engraved: true },
      slots: [
        { semi: [0.245, 0.135, 0.775, 0.695], role: 'speed' },
        { r: [0.262, 0.775, 0.408, 0.870], role: 'weather' },
        { r: [0.432, 0.775, 0.580, 0.870], role: 'clock' },
        { r: [0.607, 0.775, 0.755, 0.870], role: 'compass' }] },
    toon: { file: 'jetage.webp', keep: 0.66, max: 200,
      st: { face: null, ink: '#f6ecd0', accent: '#ff8a6a', needle: '#ff6f5a', font: SANS, glow: '#7fe6e0' },
      slots: [
        { semi: [0.235, 0.150, 0.765, 0.650], role: 'speed' },
        { r: [0.272, 0.705, 0.400, 0.785], role: 'weather' },
        { r: [0.422, 0.705, 0.555, 0.785], role: 'clock' },
        { r: [0.602, 0.705, 0.730, 0.785], role: 'compass' }] },
    route66: { file: 'route66.webp', keep: 0.66, max: 200,
      st: { face: '#f3e6c4', ink: '#5c1a14', accent: '#b8261c', needle: '#b8261c', font: SERIF, winInk: '#f3e6c4' },
      slots: [
        { semi: [0.262, 0.215, 0.738, 0.712], role: 'speed' },
        { r: [0.305, 0.790, 0.392, 0.858], role: 'weather' },
        { r: [0.421, 0.790, 0.593, 0.842], role: 'clock' },
        { r: [0.623, 0.790, 0.708, 0.855], role: 'compass' }] },
    mystery: { file: 'groovyvan.webp', keep: 0.70, max: 160,
      st: { face: null, ink: '#ffd38a', accent: '#ff8a2a', needle: '#ff8a2a', font: SANS, glow: '#ffb050' },
      slots: [
        { r: [0.225, 0.350, 0.758, 0.728], role: 'speed' },
        { r: [0.262, 0.818, 0.390, 0.898], role: 'weather' },
        { r: [0.425, 0.818, 0.561, 0.898], role: 'clock' },
        { r: [0.596, 0.818, 0.723, 0.898], role: 'compass' }] },
    pinball: { file: 'pinball.webp', keep: 0.70, max: 240,
      st: { face: null, ink: '#ffae2a', accent: '#ffd060', needle: '#ffae2a', font: MONO, digits: 'dot' },
      slots: [{ r: [0.212, 0.395, 0.784, 0.703], role: 'speed', info: true }] },
    maps: { file: 'maps.webp', keep: 0.66, max: 160,
      st: { face: '#ead9b0', ink: '#3b2a18', accent: '#7a2a16', needle: '#3b2a18', font: SERIF },
      slots: [
        { c: [0.497, 0.4675, 0.300], role: 'speed' },
        { c: [0.270, 0.529, 0.165], role: 'clock' },
        { c: [0.7235, 0.529, 0.165], role: 'compass' }] },

    // ---- Futuristic
    ship: { file: 'ship.webp', keep: 0.58, max: 300,
      st: { face: null, ink: '#c8fbff', accent: '#2ef2ff', needle: '#2ef2ff', font: SANS, glow: '#2ef2ff' },
      slots: [
        { r: [0.395, 0.425, 0.605, 0.695], role: 'speed' },
        { r: [0.262, 0.530, 0.362, 0.705], role: 'data' },
        { r: [0.638, 0.530, 0.738, 0.705], role: 'combo' }] },
    ev: { file: 'ev.webp', keep: 0.80, max: 260,
      st: { face: null, ink: '#e8fbff', accent: '#3ef0ff', needle: '#3ef0ff', font: SANS, glow: '#3ef0ff' },
      slots: [{ r: [0.165, 0.330, 0.835, 0.585], role: 'speed', info: true }] },
    synth: { file: 'synth.webp', keep: 0.72, max: 240,
      st: { face: null, ink: '#ffb347', accent: '#ff4fd8', needle: '#ff4fd8', font: MONO, digits: 'seg', glow: '#ff4fd8' },
      slots: [{ r: [0.270, 0.380, 0.770, 0.715], role: 'speed', info: true }] },
    tuner: { file: 'tuner.webp', keep: 0.66, max: 300,
      st: { face: '#07070b', ink: '#e9f7ff', accent: '#ff2fb4', needle: '#ff2fb4', font: SANS, glow: '#2ee6ff' },
      slots: [
        { c: [0.3395, 0.4885, 0.290], role: 'speed' },
        { c: [0.572, 0.578, 0.172], role: 'gmeter' },
        { c: [0.744, 0.598, 0.170], role: 'combo' }] },
  };

  // ---------------------------------------------------------------------------------------------------------
  const fontOf = st => F[st.font] || F.sans;
  const mph = D => D.units === 'mph';
  // The app already sends speed, trip and range in the user's unit (mph or km/h): never convert again here (#62).
  const speedOf = (D, S) => D.src === 'none' ? null : Math.max(0, S.speed || 0);
  const unitOf = D => mph(D) ? 'MPH' : 'KM/H';
  const clockStr = () => { const n = new Date(); return `${String(n.getHours()).padStart(2, '0')}:${String(n.getMinutes()).padStart(2, '0')}`; };
  const hdg = D => ((D.heading || 0) % 360 + 360) % 360;
  const hdgStr = D => `${String(Math.round(hdg(D)) % 360).padStart(3, '0')}° ${compass(D.heading || 0)}`;
  const tempStr = D => D.wx && D.wx.temp != null ? `${Math.round(D.wx.temp)}°C` : '--°';
  const tripStr = D => D.trip != null ? `${D.trip.toFixed(1)} ${mph(D) ? 'mi' : 'km'}` : '—';

  /** What a slot already shows, so combo lines and the speed screen don't repeat it. */
  const SHOWS = { weather: ['wx'], clock: ['clock'], compass: ['hdg'], trip: ['trip'], data: ['trip', 'time', 'alt', 'range'] };
  const drivenStr = D => { const m = D.driveMin || 0; return `${(m / 60) | 0}:${String(m % 60).padStart(2, '0')}`; };
  /** Up to [n] short readings for a combo or info screen: clock, heading and weather first, then trip, drive time
   *  and range or altitude, skipping whatever [shown] (the other slots) already has. */
  function picks(D, shown, n) {
    const all = ['clock', 'hdg', 'wx', 'trip', 'time', D.range != null ? 'range' : 'alt'];
    return all.filter(k => !(shown || []).includes(k)).slice(0, n);
  }
  function pickStr(D, k) {
    if (k === 'clock') return clockStr();
    if (k === 'hdg') return hdgStr(D);
    if (k === 'wx') return tempStr(D);
    if (k === 'trip') return 'TRIP ' + tripStr(D);
    if (k === 'time') return 'TIME ' + drivenStr(D);
    if (k === 'range') return 'RANGE ' + Math.round(D.range) + (mph(D) ? ' mi' : ' km');
    return 'ALT ' + (D.alt == null ? '—' : `${D.alt | 0} m`);
  }

  /** Text with the look's finish: a soft glow for lit displays, a carved shadow for engraved stone. */
  function ltxt(c, s, x, y, size, col, st, o = {}) {
    const opts = Object.assign({ base: 'middle', font: fontOf(st), weight: '800' }, o);
    if (st.engraved) {
      txt(c, s, x + size * 0.03, y + size * 0.04, size, 'rgba(255,235,200,.55)', opts);
    }
    if (st.glow && !o.noGlow) {
      c.save(); c.shadowColor = st.glow; c.shadowBlur = size * 0.35;
      const r = txt(c, s, x, y, size, col, opts); c.restore(); return r;
    }
    return txt(c, s, x, y, size, col, opts);
  }

  /** Speed as large digits; 'seg' and 'dot' looks get a faint unlit "8888" behind, like a real display. */
  function bigDigits(c, val, x, y, size, maxW, st, align = 'center') {
    const s = val == null ? '—' : String(Math.round(val));
    const r = ltxt(c, s, x, y, size, st.ink, st, { font: st.digits ? F.mono : fontOf(st), align, maxW });
    if (st.digits === 'dot') dotScreen(c, x - (align === 'center' ? r.width / 2 : 0), y - size * 0.6, r.width, size * 1.2, size);
    return r;
  }
  /** A dot-matrix grille over lit digits (pinball). */
  function dotScreen(c, x, y, w, h, size) {
    const p = Math.max(3, size * 0.075);
    c.save(); c.fillStyle = 'rgba(0,0,0,.42)';
    for (let yy = y; yy < y + h; yy += p) c.fillRect(x - p, yy, w + p * 2, p * 0.32);
    for (let xx = x - p; xx < x + w + p; xx += p) c.fillRect(xx, y, p * 0.32, h);
    c.restore();
  }

  /** Ticks and numerals round an arc; numeral size measured so neighbours never touch. */
  function arcScale(c, cx, cy, r, a0, span, max, st, numR = 0.72) {
    const step = [10, 20, 20, 40, 40, 60][Math.min(5, Math.floor(max / 80))] || 20;
    const n = Math.round(max / step), ink = st.ink;
    for (let i = 0; i <= n * 4; i++) {
      const a = deg(a0 + span * i / (n * 4)), maj = i % 4 === 0;
      const r1 = r * (maj ? 0.84 : 0.9);
      line(c, cx + Math.cos(a) * r1, cy + Math.sin(a) * r1, cx + Math.cos(a) * r * 0.97, cy + Math.sin(a) * r * 0.97,
        ink, maj ? Math.max(2, r * 0.022) : Math.max(1, r * 0.01));
    }
    const arcLen = r * numR * deg(span) / n;
    let size = Math.min(r * 0.13, arcLen * 0.55);
    const widest = textW(c, String(max), size, { font: fontOf(st), weight: '800' });
    if (widest > arcLen * 0.82) size *= arcLen * 0.82 / widest;
    for (let k = 0; k <= n; k++) {
      const a = deg(a0 + span * k / n);
      ltxt(c, String(k * step), cx + Math.cos(a) * r * numR, cy + Math.sin(a) * r * numR, size, ink, st, { noGlow: true });
    }
  }

  function needle(c, cx, cy, a, len, w, col) {
    c.save(); c.translate(cx, cy); c.rotate(a);
    c.shadowColor = 'rgba(0,0,0,.5)'; c.shadowBlur = w * 2; c.shadowOffsetY = w * 0.6;
    c.beginPath(); c.moveTo(-len * 0.16, -w); c.lineTo(len, -w * 0.25); c.lineTo(len, w * 0.25); c.lineTo(-len * 0.16, w); c.closePath();
    c.fillStyle = col; c.fill(); c.restore();
    circle(c, cx, cy, w * 2.4, '#1a1a1c', 'rgba(255,255,255,.35)', 1.5);
  }

  function glare(c, cx, cy, r) {
    c.save(); c.beginPath(); c.arc(cx, cy, r, 0, Math.PI * 2); c.clip();
    const g = c.createLinearGradient(cx, cy - r, cx, cy);
    g.addColorStop(0, 'rgba(255,255,255,.10)'); g.addColorStop(1, 'rgba(255,255,255,0)');
    c.fillStyle = g; c.beginPath(); c.ellipse(cx - r * 0.1, cy - r * 0.55, r * 0.9, r * 0.45, -0.2, 0, Math.PI * 2); c.fill();
    c.restore();
  }

  // ---- Instruments ---------------------------------------------------------------------------------------
  /** Round speed dial: face, 240° scale, needle, digits and gear in the lower window. */
  /** One line with what the left-out screens showed: clock, heading, temperature. */
  function mergedLine(c, cx, cy, size, maxW, D, st, shown) {
    const l = picks(D, shown, 3).map(k => k === 'hdg' ? compass(D.heading || 0) : pickStr(D, k));
    ltxt(c, l.join(' · '), cx, cy, size, st.ink, st, { font: F.mono, maxW, noGlow: true });
  }
  function speedDial(c, cx, cy, r, D, S, st, max, merge, shown) {
    if (st.face) {
      const g = c.createRadialGradient(cx - r * 0.2, cy - r * 0.25, r * 0.05, cx, cy, r);
      g.addColorStop(0, st.face); g.addColorStop(1, shade(st.face, -0.25));
      circle(c, cx, cy, r, g);
    }
    const v = speedOf(D, S), top = mph(D) ? Math.round(max * 0.62 / 20) * 20 : max;
    arcScale(c, cx, cy, r, 150, 240, top, st);
    if (st.shift) shiftLights(c, cx, cy - r * 0.36, r * 0.6, r * 0.03, S);
    const ww = r * 0.66, wh = r * 0.34, wy = cy + r * 0.26;
    const lightFace = st.face && lum(st.face) > 0.5;
    rrect(c, cx - ww / 2, wy, ww, wh, r * 0.05, lightFace ? 'rgba(0,0,0,.06)' : 'rgba(0,0,0,.55)', lightFace ? 'rgba(0,0,0,.25)' : null, 1.5);
    bigDigits(c, v, cx - ww * 0.1, wy + wh * 0.44, r * 0.2, ww * 0.62, st);
    ltxt(c, unitOf(D), cx - ww * 0.1, wy + wh * 0.86, r * 0.065, st.accent, st, { noGlow: true });
    ltxt(c, gearTxt(), cx + ww * 0.34, wy + wh * 0.5, r * 0.15, st.accent, st, { italic: true, weight: '900' });
    if (merge) mergedLine(c, cx, wy + wh + r * 0.12, r * 0.075, r * 0.9, D, st, shown);
    needle(c, cx, cy, deg(150 + 240 * clamp((v || 0) / top, 0, 1)), r * 0.86, Math.max(2, r * 0.028), st.needle);
    glare(c, cx, cy, r);
  }

  /** Half-round dial (cartoon domes): scale along the dome, hub at the bottom middle. */
  function speedSemi(c, b, D, S, st, max, merge, shown) {
    const cx = (b.x0 + b.x1) / 2, cy = b.y1 - (b.y1 - b.y0) * 0.06;
    const r = Math.min((b.x1 - b.x0) / 2, (b.y1 - b.y0)) * 0.9;
    if (st.face) {
      c.save(); c.beginPath(); c.arc(cx, cy, r * 1.02, Math.PI, 0); c.closePath();
      c.fillStyle = st.face; c.fill(); c.restore();
    }
    const v = speedOf(D, S), top = mph(D) ? Math.round(max * 0.62 / 20) * 20 : max;
    // 0 and the top speed sit a little above the hub's line, on the dial, not on the rim under it.
    arcScale(c, cx, cy, r, 190, 160, top, st, 0.74);
    bigDigits(c, v, cx, cy - r * 0.36, r * 0.22, r * 0.9, st);
    ltxt(c, unitOf(D), cx, cy - r * 0.2, r * 0.075, st.accent, st, { noGlow: true });
    if (merge) mergedLine(c, cx, cy - r * 0.58, r * 0.075, r * 0.8, D, st, shown);
    needle(c, cx, cy, deg(190 + 160 * clamp((v || 0) / top, 0, 1)), r * 0.88, Math.max(2.5, r * 0.03), st.needle);
  }

  /** Digital speed in a box; wide boxes also carry heading, clock and weather on the right. */
  function speedBox(c, b, D, S, st, max, info, shown) {
    const w = b.x1 - b.x0, h = b.y1 - b.y0, v = speedOf(D, S);
    const split = info && w / h > 1.6;
    const sw = split ? w * 0.6 : w, scx = b.x0 + sw / 2;
    // speed bar: segments along the top
    const segs = 24, sx0 = b.x0 + sw * 0.08, sx1 = b.x0 + sw * 0.92, sy = b.y0 + h * 0.13, sh = h * 0.09;
    const top = mph(D) ? Math.round(max * 0.62 / 20) * 20 : max, lit = Math.round(segs * clamp((v || 0) / top, 0, 1));
    const gw = (sx1 - sx0) / segs;
    for (let i = 0; i < segs; i++) {
      const on = i < lit;
      c.fillStyle = on ? (i > segs * 0.8 ? '#ff3b3b' : st.accent) : 'rgba(255,255,255,.07)';
      c.fillRect(sx0 + i * gw + gw * 0.12, sy + sh * (1 - (i + 4) / (segs + 4)) * 0.6, gw * 0.76, sh * (0.4 + 0.6 * (i + 4) / (segs + 4)));
    }
    if (st.shift) shiftLights(c, scx, b.y0 + h * 0.06, sw * 0.5, Math.min(h * 0.022, sw * 0.012), S);
    const ds = Math.min(h * 0.48, sw * 0.34), inline = info && !split;
    bigDigits(c, v, scx, b.y0 + h * (inline ? 0.5 : 0.55), ds * (inline ? 0.9 : 1), sw * 0.8, st);
    ltxt(c, unitOf(D) + '  ·  ' + gearTxt(), scx, b.y0 + h * (inline ? 0.77 : 0.86), ds * 0.2, st.accent, st, { noGlow: true });
    if (inline) mergedLine(c, scx, b.y0 + h * 0.9, ds * 0.17, sw * 0.86, D, st, shown);
    if (split) {
      const ix = b.x0 + sw, iw = w - sw;
      line(c, ix, b.y0 + h * 0.15, ix, b.y1 - h * 0.15, 'rgba(255,255,255,.14)', 1.5);
      infoStack(c, { x0: ix + iw * 0.08, y0: b.y0 + h * 0.1, x1: b.x1 - iw * 0.06, y1: b.y1 - h * 0.1 }, D, st, shown);
    }
  }

  /** Heading, clock, temperature, one per line. */
  function infoStack(c, b, D, st, shown) {
    const w = b.x1 - b.x0, h = b.y1 - b.y0, cx = (b.x0 + b.x1) / 2;
    const size = Math.min(h * 0.2, w * 0.2);
    // Clock in the middle, bigger; the other two readings above and below it.
    const l = picks(D, shown, 3), ys = [0.2, 0.52, 0.84];
    const order = l.includes('clock') ? [l.find(k => k !== 'clock'), 'clock', l.filter(k => k !== 'clock')[1]] : l;
    order.forEach((k, i) => {
      if (!k) return;
      const y = b.y0 + h * ys[i];
      if (k === 'clock') ltxt(c, clockStr(), cx, y, size * 1.2, st.ink, st, { font: F.mono, maxW: w * 0.95 });
      else if (k === 'wx') weatherLine(c, cx, y, size * 0.85, w * 0.95, D, st);
      else ltxt(c, pickStr(D, k), cx, y, size * 0.9, st.ink, st, { font: k === 'hdg' ? fontOf(st) : F.mono, maxW: w * 0.95 });
    });
  }
  function weatherLine(c, cx, cy, size, maxW, D, st) {
    const t = tempStr(D), tw = textW(c, t, size, { font: fontOf(st), weight: '800' });
    const icon = D.wx && D.wx.icon, box = icon ? size * 1.15 : 0;
    const x0 = cx - (box + tw + (icon ? size * 0.25 : 0)) / 2;
    if (icon) drawWxIcon(c, icon, x0 + box / 2, cy, box, st.ink);
    ltxt(c, t, x0 + box + (icon ? size * 0.25 : 0), cy, size, st.ink, st, { align: 'left', maxW });
  }

  function shiftLights(c, cx, cy, w, r, S) {
    const n = 9, ratio = clamp((S.rpm || 0) / 8800, 0, 1), on = Math.round(n * ratio);
    for (let i = 0; i < n; i++) {
      const col = i < 4 ? '#22c55e' : i < 7 ? '#ff2a2a' : '#5aa0ff';
      circle(c, cx - w / 2 + (w * i) / (n - 1), cy, r, i < on ? col : 'rgba(255,255,255,.08)');
    }
  }

  /** Small slots. */
  function infoSlot(c, s, D, st) {
    if (s.cx != null) { // round
      const { cx, cy, r } = s;
      if (st.face) circle(c, cx, cy, r, st.face);
      if (s.role === 'compass') return roseDial(c, cx, cy, r, D, st);
      if (s.role === 'gmeter') return gDial(c, cx, cy, r, st);
      if (s.role === 'clock') return clockDial(c, cx, cy, r, st);
      if (s.role === 'weather') {
        ltxt(c, 'AREA', cx, cy - r * 0.55, r * 0.14, st.accent, st, { noGlow: true });
        if (D.wx && D.wx.icon) drawWxIcon(c, D.wx.icon, cx, cy - r * 0.12, r * 0.55, st.ink);
        ltxt(c, tempStr(D), cx, cy + r * 0.42, r * 0.34, st.ink, st, { maxW: r * 1.5 });
        return;
      }
      if (s.role === 'trip') {
        ltxt(c, 'TRIP', cx, cy - r * 0.32, r * 0.18, st.accent, st, { noGlow: true });
        ltxt(c, tripStr(D), cx, cy + r * 0.12, r * 0.3, st.ink, st, { font: F.mono, maxW: r * 1.6 });
        return;
      }
      if (s.role === 'combo') {
        const l = picks(D, s.shown, 3), ys = [-0.3, 0.1, 0.48], sz = [0.34, 0.2, 0.22];
        l.forEach((k, i) => {
          if (k === 'wx') weatherLine(c, cx, cy + r * ys[i], r * sz[i], r * 1.4, D, st);
          else ltxt(c, pickStr(D, k), cx, cy + r * ys[i], r * sz[i], i ? st.accent : st.ink, st, { font: k === 'hdg' ? fontOf(st) : F.mono, maxW: r * 1.5 });
        });
        return;
      }
    }
    if (st.winInk) st = Object.assign({}, st, { ink: st.winInk, accent: st.winInk });
    const b = s.b, w = b.x1 - b.x0, h = b.y1 - b.y0, cx = (b.x0 + b.x1) / 2, cy = (b.y0 + b.y1) / 2;
    const size = Math.min(h * 0.56, w * 0.2);
    if (s.role === 'weather') return weatherLine(c, cx, cy, size, w * 0.9, D, st);
    if (s.role === 'gmeter') return gDial(c, cx, cy, Math.min(w, h) * 0.46, st);
    if (s.role === 'data') return dataStack(c, b, D, st);
    if (s.role === 'clock') return ltxt(c, clockStr(), cx, cy, size * 1.05, st.ink, st, { font: F.mono, maxW: w * 0.9 });
    if (s.role === 'compass') return ltxt(c, hdgStr(D), cx, cy, size * 0.85, st.ink, st, { maxW: w * 0.9 });
    if (s.role === 'trip') return ltxt(c, tripStr(D), cx, cy, size * 0.85, st.ink, st, { font: F.mono, maxW: w * 0.9 });
    if (s.role === 'digits') { // the speed again in digits, under a half dial
      const v = speedOf(D, (s.S));
      return ltxt(c, (v == null ? '—' : String(Math.round(v))) + ' ' + unitOf(D), cx, cy, size * 0.95, st.ink, st, { font: F.mono, maxW: w * 0.92 });
    }
    if (s.role === 'ribbon') { // thin strip: clock · heading · temperature · trip
      return ltxt(c, `${clockStr()}   ${hdgStr(D)}   ${tempStr(D)}   TRIP ${tripStr(D)}`, cx, cy, Math.min(h * 0.62, w * 0.035), st.accent, st, { font: F.mono, maxW: w * 0.94 });
    }
    if (s.role === 'combo') {
      if (s.big || h > w * 0.45) return infoStack(c, b, D, st, s.shown);
      return ltxt(c, picks(D, s.shown, 2).map(k => k === 'hdg' ? compass(D.heading || 0) : pickStr(D, k)).join(' · '), cx, cy, size * 0.85, st.ink, st, { font: F.mono, maxW: w * 0.92 });
    }
  }

  /** The G-force ball (phone's sensors): where the push comes from, its trail and the peak of the trip. */
  function gDial(c, cx, cy, r, st) {
    drawGMeter(c, cx, cy, r * 0.92, { bg: st.face || 'rgba(0,0,0,.55)', ringCol: 'rgba(255,255,255,.22)', dotCol: st.accent,
      trailCol: st.needle, textCol: st.ink, muted: 'rgba(255,255,255,.6)', glow: !!st.glow });
  }

  /** Trip, drive time, and the range when the car shares it (else the altitude), one per line with a label. */
  function dataStack(c, b, D, st) {
    const w = b.x1 - b.x0, h = b.y1 - b.y0, cx = (b.x0 + b.x1) / 2;
    const o = D.obd || {};
    // With an OBD adapter: the engine's own readings first (revs, coolant, battery), else trip, time and range or altitude.
    const rows = o.rpm != null || o.coolant != null ? [
      ['RPM', o.rpm != null ? String(Math.round(o.rpm / 10) * 10) : '—'],
      ['WATER', o.coolant != null ? `${Math.round(o.coolant)}°C` : '—'],
      o.volts != null ? ['VOLT', `${o.volts.toFixed(1)} V`] : ['TRIP', tripStr(D)]] : [['TRIP', tripStr(D)], ['TIME', drivenStr(D)],
      D.range != null ? ['RANGE', pickStr(D, 'range').slice(6)] : ['ALT', D.alt == null ? '—' : `${D.alt | 0} m`]];
    const lh = h / rows.length, size = Math.min(lh * 0.42, w * 0.13);
    rows.forEach(([k, v], i) => {
      const y = b.y0 + lh * (i + 0.5);
      ltxt(c, k, b.x0 + w * 0.1, y, size * 0.62, st.accent, st, { align: 'left', noGlow: true });
      ltxt(c, v, b.x1 - w * 0.1, y, size, st.ink, st, { align: 'right', font: F.mono, maxW: w * 0.6 });
    });
  }

  function roseDial(c, cx, cy, r, D, st) {
    const h = hdg(D);
    for (let i = 0; i < 36; i++) {
      const a = deg(i * 10 - h - 90), maj = i % 9 === 0;
      line(c, cx + Math.cos(a) * r * (maj ? 0.78 : 0.86), cy + Math.sin(a) * r * (maj ? 0.78 : 0.86),
        cx + Math.cos(a) * r * 0.94, cy + Math.sin(a) * r * 0.94, st.ink, maj ? Math.max(2, r * 0.035) : 1);
    }
    'NESW'.split('').forEach((l, k) => {
      const a = deg(k * 90 - h - 90);
      ltxt(c, l, cx + Math.cos(a) * r * 0.6, cy + Math.sin(a) * r * 0.6, r * 0.2, k === 0 ? st.accent : st.ink, st, { noGlow: true });
    });
    c.beginPath(); c.moveTo(cx, cy - r * 0.98); c.lineTo(cx - r * 0.08, cy - r * 0.82); c.lineTo(cx + r * 0.08, cy - r * 0.82); c.closePath();
    c.fillStyle = st.accent; c.fill();
    ltxt(c, String(Math.round(h) % 360).padStart(3, '0') + '°', cx, cy + r * 0.02, r * 0.22, st.ink, st, { font: F.mono });
    glare(c, cx, cy, r);
  }

  function clockDial(c, cx, cy, r, st) {
    const n = new Date(), m = n.getMinutes(), hh = (n.getHours() % 12) + m / 60;
    for (let i = 0; i < 12; i++) {
      const a = deg(i * 30 - 90);
      line(c, cx + Math.cos(a) * r * 0.8, cy + Math.sin(a) * r * 0.8, cx + Math.cos(a) * r * 0.93, cy + Math.sin(a) * r * 0.93, st.ink, i % 3 ? 1.5 : Math.max(2, r * 0.04));
    }
    ltxt(c, clockStr(), cx, cy + r * 0.42, r * 0.2, st.ink, st, { font: F.mono, noGlow: true });
    needle(c, cx, cy, deg(hh * 30 - 90), r * 0.5, Math.max(1.5, r * 0.035), st.ink);
    needle(c, cx, cy, deg(m * 6 - 90), r * 0.78, Math.max(1.2, r * 0.025), st.needle);
    glare(c, cx, cy, r);
  }

  function lum(hex) { const n = parseInt(hex.slice(1), 16); return (0.3 * (n >> 16) + 0.59 * ((n >> 8) & 255) + 0.11 * (n & 255)) / 255; }
  function shade(hex, k) {
    const n = parseInt(hex.slice(1), 16), f = v => clamp(Math.round(v + (k < 0 ? v * k : (255 - v) * k)), 0, 255);
    return `rgb(${f(n >> 16)},${f((n >> 8) & 255)},${f(n & 255)})`;
  }

  // ---- Wiring: each look keeps its coded version as the fallback --------------------------------------------
  Object.keys(LOOKS).forEach(id => {
    const t = BY_ID[id], L = LOOKS[id];
    if (!t || id === 'lambo' || id === 'gt') return;
    const orig = { buildBg: t.buildBg, buildFg: t.buildFg, draw: t.draw, night: t.night };
    // Paintings get the general night dimming; coded looks with their own night colours keep them.
    Object.defineProperty(t, 'night', { configurable: true, get: () => (artImage(L.file) ? false : orig.night) });
    // Three layouts from the screen's shape: wide (2.1:1 and wider) and standard (16:9) show the painting
    // around its middle; compact (5:3, 4:3) zooms on the main instrument. Any small screen or dial that doesn't
    // fit whole is left out, and its readings move into the main instrument.
    // The rows of the painting that hold the instruments, with some air: a wider screen may crop above and below.
    const ys = L.slots.map(s => s.c ? [s.c[1] - s.c[2], s.c[1] + s.c[2]] : [(s.r || s.semi)[1], (s.r || s.semi)[3]]);
    const band = [Math.max(0, Math.min(...ys.map(y => y[0])) - 0.08), Math.min(1, Math.max(...ys.map(y => y[1])) + 0.06)];
    const fitOf = (img, W, H) => {
      if (W / H >= 1.75) return { keep: L.keep, fx: 0.5, band };
      const sp = L.slots.find(s => s.role === 'speed'), asp = img.naturalHeight / img.naturalWidth;
      const x0 = sp.c ? sp.c[0] - sp.c[2] * asp : (sp.r || sp.semi)[0], x1 = sp.c ? sp.c[0] + sp.c[2] * asp : (sp.r || sp.semi)[2];
      return { keep: clamp((x1 - x0) * 1.2 + 0.04, 0.36, L.keep), fx: (x0 + x1) / 2, band };
    };
    const place = (img, W, H) => {
      const f = fitOf(img, W, H), m = artFit(img, W, H, f.keep, f.fx, f.band), tol = W * 0.01;
      const out = L.slots.map(s => {
        if (s.c) {
          const o = { role: s.role, cx: m.x(s.c[0]), cy: m.y(s.c[1]), r: m.h(s.c[2]), info: s.info, big: s.big };
          o.fits = o.cx - o.r >= -tol && o.cx + o.r <= W + tol;
          return o;
        }
        const a = s.r || s.semi;
        const o = { role: s.role, semi: !!s.semi, info: s.info, big: s.big, b: { x0: m.x(a[0]), y0: m.y(a[1]), x1: m.x(a[2]), y1: m.y(a[3]) } };
        o.fits = o.b.x0 >= -tol && o.b.x1 <= W + tol && o.b.y1 <= H + tol;
        return o;
      });
      const lost = out.some(o => o.role !== 'speed' && !o.fits);
      out.forEach(o => { if (o.role === 'speed') o.merge = lost; });
      const kept = out.filter(o => o.role === 'speed' || o.fits);
      // What the kept slots show, so the speed screen and combo lines never repeat it.
      kept.forEach(o => { o.shown = [].concat(...kept.filter(x => x !== o).map(x => SHOWS[x.role] || [])); });
      return kept;
    };
    t.buildBg = function (c, W, H, D, CKx) {
      const img = artImage(L.file);
      if (!img) return orig.buildBg && orig.buildBg.call(this, c, W, H, D, CKx);
      const f = fitOf(img, W, H);
      drawArt(c, img, W, H, f.keep, f.fx, f.band);
    };
    t.buildFg = function (c, W, H, D, CKx) {
      if (artImage(L.file)) return;
      if (orig.buildFg) orig.buildFg.call(this, c, W, H, D, CKx);
    };
    t.draw = function (c, W, H, D, S, CKx, fx) {
      const img = artImage(L.file);
      if (!img) return orig.draw.call(this, c, W, H, D, S, CKx, fx);
      const st = L.st;
      place(img, W, H).forEach(s => {
        c.save();
        if (s.role === 'speed') {
          if (s.semi) speedSemi(c, s.b, D, S, st, L.max, s.merge, s.shown);
          else if (s.cx != null) speedDial(c, s.cx, s.cy, s.r, D, S, st, L.max, s.merge, s.shown);
          else speedBox(c, s.b, D, S, st, L.max, s.info || s.merge, s.shown);
        } else {
          s.S = S;
          infoSlot(c, s, D, st);
        }
        c.restore();
      });
      drawNowPlayingDock(c, { y: H * 0.95, bg: 'rgba(8,8,10,.86)', border: st.accent, accent: st.accent });
      drawThemeChip(c, this, { bg: 'rgba(8,8,10,.82)', border: st.accent, ink: '#f4f2ec', accent: st.accent });
    };
  });

  // ---- F1: painted race steering wheels (Dec 2026). Each painting has an empty screen and unlit shift-light
  // lenses; the F1 look's own race screen (cockpits_f1.js) is drawn into the screen and its shift lights into the
  // lenses. Fractions of the 2560×960 painting: lcd [x0, y0, x1, y1], leds [x, y] centres, ledR of the height.
  const WHEELS = {
    f1_rosso: { file: 'f1_rosso.webp', lcd: [0.3281, 0.1833, 0.6703, 0.5208], ledR: 0.0187, leds: [[0.3619,0.1297],[0.383,0.1286],[0.4045,0.1318],[0.4252,0.1297],[0.4463,0.1286],[0.4674,0.1318],[0.4889,0.1297],[0.51,0.1297],[0.5314,0.1318],[0.5521,0.1297],[0.5732,0.1297],[0.5943,0.1286],[0.6162,0.1297],[0.6377,0.1297]] },
    f1_papaya: { file: 'f1_papaya.webp', lcd: [0.3203, 0.1792, 0.6813, 0.5667], ledR: 0.0223, leds: [[0.3459,0.1193],[0.3662,0.1193],[0.3865,0.1182],[0.4068,0.1193],[0.4268,0.1193],[0.4475,0.1193],[0.4678,0.1182],[0.4877,0.1182],[0.5084,0.1182],[0.5287,0.1182],[0.5494,0.1193],[0.5705,0.1193],[0.5912,0.1182],[0.6127,0.1203],[0.633,0.1214],[0.6541,0.1214]] },
    f1_energy: { file: 'f1_energy.webp', lcd: [0.3141, 0.1917, 0.6875, 0.5708], ledR: 0.0251, leds: [[0.3268,0.1307],[0.3518,0.1318],[0.3748,0.1297],[0.3998,0.1318],[0.424,0.1318],[0.4482,0.1349],[0.4729,0.1318],[0.4971,0.1359],[0.5229,0.1318],[0.5455,0.1339],[0.5701,0.1349],[0.5955,0.1318],[0.6201,0.1318],[0.6455,0.1307],[0.6701,0.1328]] },
    f1_silver: { file: 'f1_silver.webp', lcd: [0.3359, 0.1875, 0.6625, 0.5042], ledR: 0.0219, leds: [[0.343,0.1125],[0.3637,0.1125],[0.3949,0.1125],[0.4164,0.1125],[0.4379,0.1125],[0.4594,0.1125],[0.4809,0.1125],[0.5109,0.1125],[0.5324,0.1125],[0.5535,0.1125],[0.575,0.1125],[0.5961,0.1125],[0.6168,0.1125],[0.6375,0.1125],[0.659,0.1125]] },
    f1_green: { file: 'f1_green.webp', lcd: [0.3047, 0.1812, 0.7, 0.5854], ledR: 0.0234, leds: [[0.3439,0.1234],[0.3643,0.1255],[0.3857,0.1234],[0.4072,0.1214],[0.4275,0.1234],[0.4482,0.1245],[0.4697,0.1255],[0.4908,0.1245],[0.5123,0.1266],[0.533,0.1234],[0.5537,0.1266],[0.5748,0.1234],[0.5955,0.1266],[0.6174,0.1266],[0.6377,0.1245],[0.6588,0.1245]] },
    f1_bleu: { file: 'f1_bleu.webp', lcd: [0.3156, 0.1792, 0.6828, 0.5375], ledR: 0.0233, leds: [[0.3654,0.1203],[0.3846,0.1214],[0.4033,0.1214],[0.4225,0.1203],[0.4416,0.1193],[0.4607,0.1193],[0.4803,0.1172],[0.4994,0.1214],[0.5186,0.1193],[0.5373,0.1172],[0.5568,0.1193],[0.576,0.1214],[0.5951,0.1214],[0.6139,0.1193],[0.6338,0.1224]] },
    f1_grove: { file: 'f1_grove.webp', lcd: [0.3156, 0.1625, 0.6859, 0.5375], ledR: 0.0219, leds: [[0.3588,0.1109],[0.3807,0.1161],[0.4014,0.1141],[0.4221,0.1172],[0.4436,0.1172],[0.4639,0.1141],[0.485,0.1161],[0.5061,0.1141],[0.5268,0.1151],[0.5475,0.1141],[0.5686,0.1141],[0.5893,0.1141],[0.6092,0.1161],[0.6307,0.1141],[0.6518,0.1172]] },
    f1_faenza: { file: 'f1_faenza.webp', lcd: [0.3312, 0.175, 0.6703, 0.5125], ledR: 0.0216, leds: [[0.3658,0.1161],[0.3861,0.1172],[0.4068,0.1151],[0.4275,0.1151],[0.4486,0.1161],[0.4693,0.1161],[0.4904,0.113],[0.5115,0.1151],[0.5322,0.113],[0.5537,0.1214],[0.574,0.1182],[0.5947,0.1141],[0.615,0.1151],[0.6357,0.1161]] },
    f1_stars: { file: 'f1_stars.webp', lcd: [0.3172, 0.1625, 0.6813, 0.5208], ledR: 0.022, leds: [[0.3373,0.1141],[0.3604,0.113],[0.3834,0.1151],[0.4061,0.113],[0.4291,0.1141],[0.4533,0.1161],[0.4756,0.1141],[0.4998,0.113],[0.5225,0.1151],[0.5455,0.1161],[0.5686,0.1141],[0.592,0.1141],[0.615,0.1141],[0.6377,0.1161],[0.6604,0.1151]] },
    f1_titan: { file: 'f1_titan.webp', lcd: [0.3047, 0.1792, 0.6969, 0.5542], ledR: 0.0226, leds: [[0.3404,0.113],[0.3635,0.113],[0.3861,0.1151],[0.4092,0.1141],[0.4326,0.1141],[0.4553,0.113],[0.4779,0.1141],[0.5006,0.1161],[0.5236,0.113],[0.5463,0.1151],[0.5693,0.113],[0.592,0.1141],[0.615,0.1141],[0.6377,0.1141],[0.6607,0.113]] },
    f1_black: { file: 'f1_black.webp', lcd: [0.3172, 0.1667, 0.6828, 0.5625], ledR: 0.0217, leds: [[0.3545,0.1193],[0.3756,0.1182],[0.3963,0.1172],[0.4166,0.1172],[0.4373,0.1172],[0.4584,0.1182],[0.4791,0.1182],[0.4998,0.1182],[0.5205,0.1172],[0.5412,0.1172],[0.5619,0.1203],[0.5826,0.1182],[0.6033,0.1172],[0.6236,0.1182],[0.6443,0.1172]] },
  };
  Object.keys(WHEELS).forEach(id => {
    const t = BY_ID[id], L = WHEELS[id];
    if (!t || !CK.f1 || !t.screen) return;
    const orig = { buildBg: t.buildBg, buildFg: t.buildFg, draw: t.draw };
    // Wide and standard screens show the whole wheel, grips included; compact screens (5:3, 4:3) zoom in so the
    // screen stays readable, cropping the grips. Never stretched.
    const fit = (img, W, H) => W / H >= 1.75 ? { keep: 0.8, fx: 0.5 } : { keep: 0.5, fx: (L.lcd[0] + L.lcd[2]) / 2 };
    t.buildBg = function (c, W, H, D, CKx) {
      const img = artImage(L.file);
      if (!img) return orig.buildBg && orig.buildBg.call(this, c, W, H, D, CKx);
      const f = fit(img, W, H);
      drawArt(c, img, W, H, f.keep, f.fx);
    };
    t.buildFg = function (c, W, H, D, CKx) {
      if (artImage(L.file)) return;
      if (orig.buildFg) orig.buildFg.call(this, c, W, H, D, CKx);
    };
    t.draw = function (c, W, H, D, S, CKx, fx) {
      const img = artImage(L.file);
      if (!img) return orig.draw.call(this, c, W, H, D, S, CKx, fx);
      CK.f1.stepFx(D, S);
      const f = fit(img, W, H), m = artFit(img, W, H, f.keep, f.fx), nt = !!D.night;
      // Night: the painting dims; the screen and lights keep their own night colours.
      if (nt) { c.fillStyle = 'rgba(0,0,0,.38)'; c.fillRect(0, 0, W, H); }
      CK.f1.drawLeds(c, L.leds.map(([x, y]) => [m.x(x), m.y(y)]), m.h(L.ledR) * 0.78, S, nt);
      const lc = { x: m.x(L.lcd[0]), y: m.y(L.lcd[1]) };
      lc.w = m.x(L.lcd[2]) - lc.x; lc.h = m.y(L.lcd[3]) - lc.y;
      this.screen(c, lc, D, S);
      const st = this.accent || '#ffffff';
      drawNowPlayingDock(c, { y: H * 0.95, w: W * 0.4, bg: 'rgba(8,8,10,.86)', border: st, accent: st, font: F.mono });
      drawThemeChip(c, this, { bg: 'rgba(8,8,10,.82)', border: st, ink: '#f4f2ec', accent: st });
    };
  });
})(window.CK);
