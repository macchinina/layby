// Layby cockpit (Spaceship mode and its looks). Layby feeds it the phone's sensors, the speed (car or GPS),
// the car's info, the weather and what's playing: C.update({...}). Everything here is drawing.
// All looks are original designs: no real car makers, logos or cartoon characters.
'use strict';
const cv = document.getElementById('c'), x = cv.getContext('2d');
let W = 0, H = 0;
function fit() { W = cv.width = innerWidth * devicePixelRatio; H = cv.height = innerHeight * devicePixelRatio; }
addEventListener('resize', fit); fit();

// ---------------- data from Layby ----------------
const D = {
  speed: null, src: 'none', hasLoc: false, pitch: 0, roll: 0, heading: 0, g: 1, gPeak: 0, lx: 0, ly: 0, trail: [],
  alt: null, press: null, lux: null, mag: null, rot: 0, batt: null, odo: null, fuel: null, range: null, trip: 0, driveMin: 0,
  driving: false, np: null, wx: null, theme: 'ship',
};
let bootAt = performance.now(), eggAt = 0, shown = 0, themeToastAt = 0, lastTheme = null;
const C = {
  update(o) { Object.assign(D, o); if (D.theme !== lastTheme) { lastTheme = D.theme; } },
  boot() { bootAt = performance.now(); },
};
window.C = C;
const bridge = (m, a) => { try { LaybyCockpit[m](a); } catch (e) {} };

// ---------------- looks ----------------
const F = { mono: '"Roboto Mono", "DejaVu Sans Mono", monospace', sans: 'Roboto, "Helvetica Neue", Arial, sans-serif', serif: 'Georgia, "Times New Roman", serif', web: 'Arial, Helvetica, sans-serif' };
const T = (o) => Object.assign({
  face: 'chrome', glow: false, outline: 0, font: F.sans, fontW: '700', italic: false,
  accent: '#2ef2ff', accent2: '#ff2e9a', warn: '#ffb020', ok: '#39ff7a', ink: '#ffffff', muted: '#8fa3ad', head: '#ffffff',
  faceCol: '#101114', bezel: '#c8c8c8', needle: '#ff3b2f', tick: '#ffffff', redline: '#ff3b2f',
  panelFill: 'rgba(10,12,16,.85)', panelStroke: 'rgba(200,200,200,.6)', panelInk: '#ffffff', panelMuted: '#9aa5ad', led: '#ff2a1a',
}, o);
const THEMES = [
  T({ id: 'ship', name: 'SPACESHIP', title: '◢ LAYBY FLIGHT DECK ◣', face: 'neon', glow: true, font: F.mono, accent: '#2ef2ff', accent2: '#ff2e9a', ok: '#39ff7a', head: '#2ef2ff', muted: '#7fa8b8', panelFill: 'rgba(10,13,20,.8)', panelStroke: 'rgba(46,242,255,.35)', panelInk: '#2ef2ff', panelMuted: '#7fa8b8' }),
  T({ id: 'stone', name: 'STONE AGE', title: 'LAYBY · STONE AGE MOTORS', face: 'stone', outline: 3, font: F.serif, faceCol: '#8c8478', ink: '#fff3dc', tick: '#fff3dc', needle: '#fff8e8', accent: '#f4e3c1', accent2: '#e07a2e', head: '#f4e3c1', muted: '#d9c3a0', panelFill: 'rgba(94,86,75,.85)', panelStroke: '#3a332a', panelInk: '#2f2923', panelMuted: '#3b342c' }),
  T({ id: 'gt', name: 'ITALIAN GT', title: 'LAYBY · GRAN TURISMO', face: 'chrome', italic: true, faceCol: '#f3ebdd', ink: '#1a1a1a', tick: '#1a1a1a', needle: '#d7263d', accent: '#d7263d', accent2: '#d7263d', head: '#e9dcc4', muted: '#e9dcc4', panelFill: 'rgba(42,10,14,.92)', panelStroke: '#bdbdbd', panelInk: '#f3ebdd', panelMuted: '#bfa98c' }),
  T({ id: 'classic', name: 'CLASSIC SPORT', title: 'LAYBY · CLASSIC SPORT', face: 'chrome', faceCol: '#0e0f10', ink: '#e8f0e8', tick: '#e8f0e8', needle: '#ff7a1a', accent: '#e8f0e8', accent2: '#ff7a1a', head: '#e8f0e8', muted: '#9aa59a', panelFill: 'rgba(14,15,16,.92)', panelStroke: '#b0b0b0', panelInk: '#e8f0e8', panelMuted: '#9aa59a' }),
  T({ id: 'toon', name: 'TOON', title: 'LAYBY · TOON TOWN', face: 'toon', outline: 5, font: F.sans, fontW: '900', faceCol: '#fff59d', bezel: '#1b1b1b', ink: '#1b1b1b', tick: '#1b1b1b', needle: '#ff4081', accent: '#1e88e5', accent2: '#ff4081', head: '#1b1b1b', muted: '#3b3b3b', panelFill: '#ffffff', panelStroke: '#1b1b1b', panelInk: '#1b1b1b', panelMuted: '#555' }),
  // ---- the new ten ----
  T({ id: 'maps', name: 'ANCIENT MAPS', title: 'Layby Maps', face: 'map', font: F.web, fontW: '700', faceCol: '#ffffff', bezel: '#7f9db9', ink: '#333', tick: '#555', needle: '#3366cc', accent: '#3366cc', accent2: '#cc0000', head: '#3366cc', muted: '#666', panelFill: '#ffffff', panelStroke: '#7f9db9', panelInk: '#000', panelMuted: '#555', redline: '#cc0000' }),
  T({ id: 'muscle', name: 'AMERICAN MUSCLE', title: 'LAYBY · V8 MUSCLE', face: 'chrome', fontW: '900', faceCol: '#0b0b0b', ink: '#f5f5f5', tick: '#f5f5f5', needle: '#ff8c1a', accent: '#ff8c1a', accent2: '#ff3b2f', head: '#f5f5f5', muted: '#b8b8b8', panelFill: 'rgba(12,12,12,.9)', panelStroke: '#d9d9d9', panelInk: '#ff8c1a', panelMuted: '#b8b8b8' }),
  T({ id: 'autobahn', name: 'AUTOBAHN', title: 'LAYBY · AUTOBAHN', face: 'thin', fontW: '500', faceCol: '#111316', bezel: '#5c6066', ink: '#f2f2f2', tick: '#f2f2f2', needle: '#ff4e1a', accent: '#ff4e1a', accent2: '#ff4e1a', head: '#e6e6e6', muted: '#8d939a', panelFill: 'rgba(20,22,25,.92)', panelStroke: '#4a4e54', panelInk: '#f2f2f2', panelMuted: '#8d939a' }),
  T({ id: 'tuner', name: 'TOKYO TUNER', title: 'LAYBY · MIDNIGHT TUNER', face: 'neon', glow: true, font: F.sans, fontW: '900', italic: true, accent: '#b84dff', accent2: '#00f0ff', warn: '#ff2bd6', ok: '#00f0ff', head: '#00f0ff', muted: '#a58fc2', panelFill: 'rgba(16,6,30,.85)', panelStroke: 'rgba(184,77,255,.6)', panelInk: '#00f0ff', panelMuted: '#a58fc2' }),
  T({ id: 'british', name: 'BRITISH RACER', title: 'LAYBY · RACING GREEN', face: 'chrome', font: F.serif, faceCol: '#f1e8d0', ink: '#1a1a1a', tick: '#1a1a1a', needle: '#111', accent: '#0f5a3a', accent2: '#a51d1d', head: '#f1e8d0', muted: '#d9cfb3', panelFill: 'rgba(11,61,44,.92)', panelStroke: '#c9a227', panelInk: '#f1e8d0', panelMuted: '#c8bf9f' }),
  T({ id: 'ev', name: 'ELECTRIC', title: 'layby electric', face: 'flat', font: F.sans, fontW: '300', faceCol: '#ffffff', bezel: '#d5dbe1', ink: '#1c2833', tick: '#9aa8b5', needle: '#0a84ff', accent: '#0a84ff', accent2: '#30d158', head: '#1c2833', muted: '#7b8794', panelFill: '#ffffff', panelStroke: '#d5dbe1', panelInk: '#1c2833', panelMuted: '#7b8794', redline: '#ff453a' }),
  T({ id: 'rally', name: 'RALLY', title: 'LAYBY · RALLY STAGE', face: 'rally', italic: true, fontW: '900', faceCol: '#ffffff', bezel: '#ffd200', ink: '#111', tick: '#111', needle: '#e30613', accent: '#ffd200', accent2: '#1e4fa3', head: '#ffd200', muted: '#e9e1c7', panelFill: 'rgba(30,79,163,.92)', panelStroke: '#ffd200', panelInk: '#ffffff', panelMuted: '#cfd9ef' }),
  T({ id: 'pinball', name: 'PINBALL', title: '★ LAYBY PINBALL ★', face: 'dmd', font: F.mono, fontW: '700', faceCol: '#0a0603', bezel: '#ff8a00', ink: '#ff8a00', tick: '#ff8a00', needle: '#ffd000', accent: '#ff8a00', accent2: '#ff2a6d', head: '#ffd000', muted: '#c96d00', panelFill: 'rgba(12,6,2,.92)', panelStroke: '#ff8a00', panelInk: '#ff8a00', panelMuted: '#b36200' }),
  T({ id: 'synth', name: 'SYNTHWAVE', title: 'LAYBY · OUTRUN 1986', face: 'neon', glow: true, font: F.sans, fontW: '900', italic: true, accent: '#ff3cac', accent2: '#2bd2ff', warn: '#ffd319', ok: '#2bd2ff', head: '#ffd319', muted: '#e7a6ff', panelFill: 'rgba(30,6,40,.75)', panelStroke: 'rgba(255,60,172,.7)', panelInk: '#2bd2ff', panelMuted: '#e7a6ff' }),
  T({ id: 'route66', name: 'ROUTE 66 TOON', title: 'LAYBY · DESERT HIGHWAY', face: 'toon', outline: 5, fontW: '900', faceCol: '#fff3d6', bezel: '#2b1d14', ink: '#2b1d14', tick: '#2b1d14', needle: '#e53935', accent: '#e53935', accent2: '#1e88e5', head: '#2b1d14', muted: '#5d4636', panelFill: '#0f6b3a', panelStroke: '#ffffff', panelInk: '#ffffff', panelMuted: '#cdeacf' }),
];
const theme = () => THEMES.find(t => t.id === D.theme) || THEMES[0];
let th = theme();

// ---------------- small helpers ----------------
const U = () => Math.min(W, H) / 100;
function font(size, t = th, w) { return `${t.italic ? 'italic ' : ''}${w || t.fontW} ${Math.round(size)}px ${t.font}`; }
function text(s, X, Y, size, col, align = 'center', glow = false, w) {
  x.font = font(size, th, w); x.textAlign = align; x.textBaseline = 'alphabetic';
  if (th.outline && glow) { x.lineWidth = Math.min(th.outline, size * 0.14); x.strokeStyle = dark(col) ? 'rgba(255,255,255,.95)' : 'rgba(0,0,0,.8)'; x.lineJoin = 'round'; x.strokeText(s, X, Y); }
  if (glow && th.glow) { x.shadowColor = col; x.shadowBlur = size * 0.5; }
  x.fillStyle = col; x.fillText(s, X, Y); x.shadowBlur = 0;
}
function dark(c) { const m = /^#([0-9a-f]{6})/i.exec(c || ''); if (!m) return false; const n = parseInt(m[1], 16); return ((n >> 16) * 0.3 + ((n >> 8) & 255) * 0.59 + (n & 255) * 0.11) < 110; }
function circle(cx, cy, r, fill, stroke, lw) { x.beginPath(); x.arc(cx, cy, r, 0, Math.PI * 2); if (fill) { x.fillStyle = fill; x.fill(); } if (stroke) { x.lineWidth = lw || 2; x.strokeStyle = stroke; x.stroke(); } }
function line(x1, y1, x2, y2, col, lw, cap = 'round') { x.beginPath(); x.moveTo(x1, y1); x.lineTo(x2, y2); x.strokeStyle = col; x.lineWidth = lw; x.lineCap = cap; x.stroke(); }
function rrect(X, Y, w, h, r, fill, stroke, lw) { x.beginPath(); x.roundRect(X, Y, w, h, r); if (fill) { x.fillStyle = fill; x.fill(); } if (stroke) { x.lineWidth = lw || 2; x.strokeStyle = stroke; x.stroke(); } }
function lin(x1, y1, x2, y2, stops) { const g = x.createLinearGradient(x1, y1, x2, y2); stops.forEach((s, i) => g.addColorStop(i / (stops.length - 1), s)); return g; }
function rnd(seed) { let s = seed; return () => (s = (s * 16807) % 2147483647) / 2147483647; }
const compass = d => ['N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW'][Math.floor(((d + 22.5) % 360) / 45) % 8];
function glowStroke(col, lw) { if (th.glow) { x.shadowColor = col; x.shadowBlur = lw * 2; } }

// ---------------- backgrounds ----------------
const BG = {
  ship(t) {
    x.fillStyle = '#04060c'; x.fillRect(0, 0, W, H);
    const step = H / 12, off = D.driving ? 0 : (t / 40) % step;
    x.strokeStyle = 'rgba(46,242,255,.1)'; x.lineWidth = 1;
    for (let X = off; X < W; X += step) line(X, 0, X, H, 'rgba(46,242,255,.1)', 1);
    for (let Y = 0; Y < H; Y += step) line(0, Y, W, Y, 'rgba(46,242,255,.1)', 1);
  },
  stone(t) {
    // a car carved out of rock: stone dashboard, log beams top and bottom, bones, spotted hide and palm fronds
    x.fillStyle = lin(0, 0, 0, H, ['#a39a8b', '#8a8174', '#776f63']); x.fillRect(0, 0, W, H);
    const r = rnd(3);
    for (let i = 0; i < 160; i++) circle(r() * W, r() * H, (0.003 + r() * 0.012) * H, r() > 0.5 ? 'rgba(0,0,0,.09)' : 'rgba(255,255,255,.07)');
    for (let i = 0; i < 9; i++) { let X = r() * W, Y = r() * H; x.beginPath(); x.moveTo(X, Y); for (let k = 0; k < 4; k++) { X += (r() - 0.5) * H * 0.12; Y += r() * H * 0.08; x.lineTo(X, Y); } x.strokeStyle = 'rgba(40,30,20,.3)'; x.lineWidth = 2; x.stroke(); }
    const log = (y, h) => { rrect(-10, y, W + 20, h, h / 2, lin(0, y, 0, y + h, ['#a8743f', '#7a4f26', '#5c3a1b']), '#3a2410', 3);
      for (let k = 0; k < 9; k++) line(W * (0.05 + k * 0.11), y + h * 0.3, W * (0.11 + k * 0.11), y + h * 0.38, 'rgba(0,0,0,.22)', 2);
      for (const ex of [0, W]) { circle(ex, y + h / 2, h * 0.48, '#c89a62', '#3a2410', 3); circle(ex, y + h / 2, h * 0.28, null, 'rgba(90,55,25,.6)', 2); circle(ex, y + h / 2, h * 0.1, null, 'rgba(90,55,25,.6)', 2); } };
    log(H * 0.005, H * 0.055); log(H * 0.6, H * 0.03); log(H * 0.94, H * 0.06);
    // spotted hide stripe under the top log
    x.fillStyle = '#e8a33c'; x.fillRect(0, H * 0.062, W, H * 0.018);
    const sp = rnd(17); for (let X = 0; X < W; X += H * 0.05) { x.fillStyle = '#3a2410'; x.beginPath(); x.ellipse(X + sp() * H * 0.03, H * 0.071, H * 0.009, H * 0.006, sp() * 3, 0, 7); x.fill(); }
    // palm fronds in the corners
    const frond = (X, Y, ang, len) => { x.save(); x.translate(X, Y); x.rotate(ang); line(0, 0, len, 0, '#3d7a2a', 5);
      for (let k = 1; k < 9; k++) { const px = len * k / 9; for (const sgn of [-1, 1]) { x.beginPath(); x.moveTo(px, 0); x.quadraticCurveTo(px + len * 0.05, sgn * len * 0.12, px + len * 0.1, sgn * len * 0.16); x.lineTo(px + len * 0.04, 0); x.fillStyle = k % 2 ? '#4f9a36' : '#3d7a2a'; x.fill(); } } x.restore(); };
    frond(-H * 0.02, H * 0.14, 0.25, H * 0.32); frond(W + H * 0.02, H * 0.14, Math.PI - 0.25, H * 0.32);
    // a bone on the dashboard
    const bone = (X, Y, L, ang) => { x.save(); x.translate(X, Y); x.rotate(ang); line(-L / 2, 0, L / 2, 0, '#f4ead2', L * 0.14); for (const e of [-1, 1]) { circle(e * L / 2, -L * 0.07, L * 0.1, '#f4ead2', '#8a7a5c', 2); circle(e * L / 2, L * 0.07, L * 0.1, '#f4ead2', '#8a7a5c', 2); } x.restore(); };
    bone(W * 0.66, H * 0.583, H * 0.1, 0.05);
  },
  gt() {
    x.fillStyle = lin(0, 0, 0, H, ['#5a0f16', '#22070a']); x.fillRect(0, 0, W, H);
    x.setLineDash([10, 8]); rrect(W * 0.01, H * 0.02, W * 0.98, H * 0.58, 30, null, 'rgba(233,220,196,.55)', 2); rrect(W * 0.01, H * 0.62, W * 0.98, H * 0.315, 30, null, 'rgba(233,220,196,.55)', 2); x.setLineDash([]);
  },
  classic() {
    x.fillStyle = '#111213'; x.fillRect(0, 0, W, H);
    x.fillStyle = lin(0, H * 0.6, 0, H * 0.94, ['#6b3e22', '#3c2112']); x.fillRect(0, H * 0.6, W, H * 0.34);
    const r = rnd(11); for (let i = 0; i < 14; i++) { const y = H * (0.61 + r() * 0.32); line(0, y, W, y + r() * 6 - 3, 'rgba(0,0,0,.14)', 2 + r() * 3); }
  },
  toon(t) {
    x.fillStyle = lin(0, 0, 0, H, ['#81d4fa', '#e1f5fe']); x.fillRect(0, 0, W, H);
    const drift = D.driving ? 0 : (t / 30) % W;
    for (const [fx, fy] of [[0.1, 0.08], [0.45, 0.05], [0.8, 0.1]]) { const X = (fx * W + drift) % (W + H * 0.2) - H * 0.1, Y = fy * H; for (const [dx, dy, rr] of [[0, 0, 0.05], [0.04, -0.02, 0.06], [0.09, 0, 0.045]]) circle(X + dx * H, Y + dy * H, rr * H, '#fff'); }
    x.fillStyle = '#ffcc80'; x.fillRect(0, H * 0.6, W, H); line(0, H * 0.6, W, H * 0.6, '#1b1b1b', 5);
  },
  maps(t) {
    // An early-2000s web map: beige land, white streets, yellow main roads, a blue river, green parks, a slow pan.
    x.fillStyle = '#efebe2'; x.fillRect(0, 0, W, H);
    const s = H / 7, ox = D.driving ? 0 : -(t / 60) % s, oy = D.driving ? 0 : -(t / 90) % s;
    const r = rnd(5);
    for (let i = 0; i < 8; i++) { x.fillStyle = '#c8dfb0'; x.fillRect(r() * W, r() * H, s * (0.6 + r()), s * (0.4 + r() * 0.6)); }
    x.fillStyle = '#99b3cc'; x.beginPath(); x.moveTo(0, H * 0.82); x.bezierCurveTo(W * 0.3, H * 0.7, W * 0.5, H * 0.98, W, H * 0.78); x.lineTo(W, H * 0.86); x.bezierCurveTo(W * 0.5, H * 1.05, W * 0.3, H * 0.78, 0, H * 0.9); x.fill();
    for (let X = ox; X < W; X += s / 2) line(X, 0, X, H, '#ffffff', s * 0.06);
    for (let Y = oy; Y < H; Y += s / 2) line(0, Y, W, Y, '#ffffff', s * 0.06);
    for (let X = ox + s * 1.5; X < W; X += s * 3) { line(X, 0, X, H, '#e0b44a', s * 0.16); line(X, 0, X, H, '#ffd96a', s * 0.11); }
    for (let Y = oy + s; Y < H; Y += s * 3) { line(0, Y, W, Y, '#d79a3c', s * 0.2); line(0, Y, W, Y, '#ffc35a', s * 0.14); }
    // the old "you are here" blue dot
    circle(W * 0.5, H * 0.55, s * 0.18, 'rgba(51,102,204,.25)'); circle(W * 0.5, H * 0.55, s * 0.08, '#3366cc', '#fff', 3);
    // the zoom slider in the corner
    const zx = W * 0.012, zy = H * 0.14; rrect(zx, zy, s * 0.32, s * 2.4, 4, 'rgba(255,255,255,.85)', '#7f9db9', 2);
    for (let i = 0; i < 9; i++) line(zx + s * 0.08, zy + s * 0.35 + i * s * 0.2, zx + s * 0.24, zy + s * 0.35 + i * s * 0.2, '#7f9db9', 2);
    text('+', zx + s * 0.16, zy + s * 0.25, s * 0.25, '#333'); text('–', zx + s * 0.16, zy + s * 2.32, s * 0.25, '#333');
    x.fillStyle = 'rgba(239,235,226,.55)'; x.fillRect(0, 0, W, H);
  },
  muscle() {
    x.fillStyle = lin(0, 0, 0, H, ['#1a1a1a', '#050505']); x.fillRect(0, 0, W, H);
    // twin racing stripes
    x.fillStyle = 'rgba(255,140,26,.85)'; x.fillRect(0, H * 0.035, W, H * 0.018); x.fillRect(0, H * 0.065, W, H * 0.018);
    // flames along the bottom
    const r = rnd(9); x.beginPath(); x.moveTo(0, H);
    for (let X = 0; X <= W; X += W / 26) x.quadraticCurveTo(X + W / 52, H * (0.88 - r() * 0.07), X + W / 26, H * 0.97);
    x.lineTo(W, H); x.closePath(); x.fillStyle = lin(0, H * 0.82, 0, H, ['#ffd23f', '#ff6b00', '#b31200']); x.globalAlpha = 0.35; x.fill(); x.globalAlpha = 1;
    // a chrome strip
    x.fillStyle = lin(0, H * 0.6, 0, H * 0.615, ['#fafafa', '#7a7a7a']); x.fillRect(0, H * 0.6, W, H * 0.012);
  },
  autobahn() {
    x.fillStyle = lin(0, 0, 0, H, ['#2a2d31', '#121417']); x.fillRect(0, 0, W, H);
    // brushed aluminium band
    x.fillStyle = lin(0, H * 0.6, 0, H * 0.94, ['#9aa0a6', '#5f656b', '#8a9096']); x.fillRect(0, H * 0.6, W, H * 0.34);
    const r = rnd(2); for (let i = 0; i < 60; i++) { const y = H * (0.6 + r() * 0.34); line(0, y, W, y, 'rgba(255,255,255,.06)', 1); }
    line(0, H * 0.6, W, H * 0.6, '#ff4e1a', 3);
  },
  tuner(t) {
    // Tokyo at night: skyscrapers, stacked neon signs, light bars and streaking traffic
    x.fillStyle = lin(0, 0, 0, H, ['#0d0221', '#2a0845', '#0d0221']); x.fillRect(0, 0, W, H);
    const r = rnd(7); let X = 0;
    while (X < W) { const bw = W * (0.03 + r() * 0.05), bh = H * (0.25 + r() * 0.35); x.fillStyle = '#12052b'; x.fillRect(X, H * 0.62 - bh, bw, bh);
      for (let k = 0; k < 18; k++) if (r() > 0.5) { x.fillStyle = ['rgba(0,240,255,.5)', 'rgba(255,43,214,.5)', 'rgba(255,230,0,.45)'][k % 3]; x.fillRect(X + bw * r() * 0.8, H * 0.62 - bh * r(), bw * 0.08, H * 0.008); }
      X += bw + W * 0.004; }
    // vertical neon signs
    const words = ['トーキョー', 'ラーメン', 'ネオン', 'ドライブ', 'カラオケ', 'スピード'];
    const sr = rnd(77);
    for (let i = 0; i < 6; i++) { const sx = W * (0.04 + i * 0.17 + sr() * 0.04), sy = H * (0.14 + sr() * 0.1), col = NEON[i % NEON.length], w = words[i];
      const fs = H * 0.03, sh = fs * 1.15 * w.length + fs * 0.6, flick = D.driving || ((t / 90 + i * 7) | 0) % 37 !== 0;
      rrect(sx - fs * 0.7, sy, fs * 1.4, sh, 6, 'rgba(10,0,20,.8)');
      x.shadowColor = col; x.shadowBlur = flick ? 18 : 0; rrect(sx - fs * 0.7, sy, fs * 1.4, sh, 6, null, flick ? col : 'rgba(255,255,255,.15)', 3);
      x.font = `900 ${fs}px sans-serif`; x.textAlign = 'center'; x.fillStyle = flick ? col : 'rgba(255,255,255,.15)';
      [...w].forEach((ch, k) => x.fillText(ch, sx, sy + fs * 1.1 + k * fs * 1.15)); x.shadowBlur = 0; }
    // colour light bars along the dashboard
    const bar = H * 0.6; for (let k = 0; k < 24; k++) { const col = NEON[(k + ((t / 300) | 0)) % NEON.length]; x.shadowColor = col; x.shadowBlur = 12; x.fillStyle = col; x.fillRect(k * W / 24 + 3, bar, W / 24 - 6, H * 0.008); } x.shadowBlur = 0;
    // traffic light streaks
    const off = D.driving ? 0 : (t / 6) % (W * 0.1);
    for (let k = -1; k < 12; k++) { line(k * W * 0.1 + off, H * 0.95, k * W * 0.1 + off + W * 0.05, H * 0.95, 'rgba(0,240,255,.5)', H * 0.006); line(W - (k * W * 0.1 + off), H * 0.965, W - (k * W * 0.1 + off + W * 0.04), H * 0.965, 'rgba(255,43,74,.5)', H * 0.005); }
  },
  british() {
    x.fillStyle = lin(0, 0, 0, H, ['#0f4d36', '#06261b']); x.fillRect(0, 0, W, H);
    x.fillStyle = lin(0, H * 0.6, 0, H * 0.94, ['#8a5a2b', '#5b3615']); x.fillRect(0, H * 0.6, W, H * 0.34);
    const r = rnd(4); for (let i = 0; i < 18; i++) { const y = H * (0.61 + r() * 0.32); x.beginPath(); x.moveTo(0, y); x.bezierCurveTo(W * 0.3, y + 8 * r(), W * 0.6, y - 8 * r(), W, y + 4); x.strokeStyle = 'rgba(0,0,0,.15)'; x.lineWidth = 1 + r() * 3; x.stroke(); }
    line(0, H * 0.6, W, H * 0.6, '#c9a227', 3); line(0, H * 0.94, W, H * 0.94, '#c9a227', 3);
  },
  ev() {
    x.fillStyle = lin(0, 0, 0, H, ['#f5f7fa', '#e6eaef']); x.fillRect(0, 0, W, H);
    line(0, H * 0.6, W, H * 0.6, '#d5dbe1', 2);
  },
  rally() {
    x.fillStyle = lin(0, 0, 0, H, ['#6d5a43', '#3b2f22']); x.fillRect(0, 0, W, H);
    const r = rnd(12); for (let i = 0; i < 90; i++) circle(r() * W, r() * H, H * (0.003 + r() * 0.012), `rgba(${r() > 0.5 ? '40,30,20' : '160,140,110'},.35)`);
    const s = H * 0.03; for (let X = 0; X < W; X += s) for (let k = 0; k < 2; k++) { x.fillStyle = ((X / s | 0) + k) % 2 ? '#fff' : '#111'; x.fillRect(X, H * 0.6 + k * s, s, s); }
  },
  pinball(t) {
    x.fillStyle = lin(0, 0, W, H, ['#16002e', '#2b0057', '#00163d']); x.fillRect(0, 0, W, H);
    const r = rnd(21);
    for (let i = 0; i < 26; i++) { const X = r() * W, Y = r() * H * 0.6, R = H * (0.015 + r() * 0.02), on = D.driving ? true : ((t / 250 + i) | 0) % 3 !== 0, col = ['#ff2a6d', '#ffd000', '#05d9e8', '#7bff00'][i % 4];
      if (on) { x.shadowColor = col; x.shadowBlur = R * 2; } circle(X, Y, R, on ? col : 'rgba(255,255,255,.08)'); x.shadowBlur = 0; }
    // star rollovers
    for (let i = 0; i < 6; i++) { const X = W * (0.1 + i * 0.16), Y = H * 0.035; text('★', X, Y + H * 0.012, H * 0.03, ((t / 200 + i) | 0) % 2 ? '#ffd000' : '#5a3c00'); }
  },
  synth(t) {
    x.fillStyle = lin(0, 0, 0, H * 0.62, ['#12002b', '#5a0a6b', '#ff3cac', '#ff9b3d']); x.fillRect(0, 0, W, H * 0.62);
    // the striped sun
    const sx = W / 2, sy = H * 0.5, sr = H * 0.25;
    x.save(); x.beginPath(); x.arc(sx, sy, sr, 0, Math.PI * 2); x.clip();
    x.fillStyle = lin(0, sy - sr, 0, sy + sr, ['#ffd319', '#ff3cac']); x.fillRect(sx - sr, sy - sr, sr * 2, sr * 2);
    for (let k = 0; k < 7; k++) { const y = sy + k * sr * 0.14; x.clearRect(sx - sr, y, sr * 2, sr * 0.02 + k * sr * 0.012); }
    x.restore();
    // perspective grid floor
    x.fillStyle = '#16002e'; x.fillRect(0, H * 0.62, W, H * 0.38);
    const off = D.driving ? 0 : (t / 400) % 1;
    for (let k = 0; k < 14; k++) { const p = Math.pow((k + off) / 14, 2.2), y = H * 0.62 + p * H * 0.38; line(0, y, W, y, 'rgba(255,60,172,.6)', 1 + p * 3); }
    for (let k = -12; k <= 12; k++) line(W / 2 + k * W * 0.012, H * 0.62, W / 2 + k * W * 0.12, H, 'rgba(43,210,255,.5)', 2);
  },
  route66() {
    x.fillStyle = lin(0, 0, 0, H * 0.62, ['#4fc3f7', '#b3e5fc']); x.fillRect(0, 0, W, H * 0.62);
    // mesas
    x.fillStyle = '#c2643a'; x.beginPath(); x.moveTo(0, H * 0.62); x.lineTo(W * 0.04, H * 0.42); x.lineTo(W * 0.2, H * 0.42); x.lineTo(W * 0.24, H * 0.62); x.fill();
    x.beginPath(); x.moveTo(W * 0.66, H * 0.62); x.lineTo(W * 0.7, H * 0.38); x.lineTo(W * 0.9, H * 0.38); x.lineTo(W * 0.96, H * 0.62); x.fill();
    x.lineWidth = 5; x.strokeStyle = '#2b1d14'; x.stroke();
    // sand and the road
    x.fillStyle = '#f2c46d'; x.fillRect(0, H * 0.6, W, H * 0.4); line(0, H * 0.6, W, H * 0.6, '#2b1d14', 5);
    // cacti
    for (const cx0 of [0.3, 0.56, 0.97]) { const X = W * cx0, Y = H * 0.6; x.fillStyle = '#43a047'; rrect(X - H * 0.015, Y - H * 0.16, H * 0.03, H * 0.16, H * 0.015, '#43a047', '#2b1d14', 4); rrect(X - H * 0.055, Y - H * 0.11, H * 0.025, H * 0.06, H * 0.012, '#43a047', '#2b1d14', 4); rrect(X + H * 0.03, Y - H * 0.13, H * 0.025, H * 0.07, H * 0.012, '#43a047', '#2b1d14', 4); }
  },
};

// ---------------- dial faces ----------------
function face(cx, cy, r) {
  switch (th.face) {
    case 'stone': {
      const g = x.createRadialGradient(cx - r * 0.3, cy - r * 0.3, r * 0.1, cx, cy, r * 1.4); g.addColorStop(0, '#a59d90'); g.addColorStop(1, '#5e564b');
      circle(cx, cy, r * 1.06, g); const R = rnd((cx * 7 + cy) | 0 || 1); for (let i = 0; i < 9; i++) { const a = R() * 6.28, d = R() * r * 0.9; circle(cx + Math.cos(a) * d, cy + Math.sin(a) * d, r * (0.03 + R() * 0.05), 'rgba(0,0,0,.2)'); }
      x.beginPath(); x.moveTo(cx - r * 0.9, cy + r * 0.2); x.lineTo(cx - r * 0.55, cy + r * 0.35); x.lineTo(cx - r * 0.4, cy + r * 0.62); x.strokeStyle = 'rgba(0,0,0,.35)'; x.lineWidth = 2.5; x.stroke();
      circle(cx, cy, r * 1.06, null, '#3a332a', r * 0.05); break;
    }
    case 'chrome': case 'rally': {
      x.lineWidth = r * 0.08; x.strokeStyle = th.face === 'rally' ? th.bezel : lin(cx, cy - r, cx, cy + r, ['#ffffff', '#6e6e6e']); circle(cx, cy, r, th.faceCol); x.beginPath(); x.arc(cx, cy, r * 1.04, 0, 7); x.stroke();
      if (th.face === 'rally') { circle(cx, cy, r * 1.11, null, '#111', r * 0.02); }
      break;
    }
    case 'thin': circle(cx, cy, r, th.faceCol, th.bezel, r * 0.02); break;
    case 'flat': circle(cx, cy, r, th.faceCol, th.bezel, r * 0.03); break;
    case 'toon': circle(cx + r * 0.06, cy + r * 0.08, r * 1.06, 'rgba(0,0,0,.33)'); circle(cx, cy, r * 1.04, th.faceCol, th.bezel, th.outline * 1.4); break;
    case 'map': {
      circle(cx, cy, r * 1.04, lin(cx, cy - r, cx, cy + r, ['#ffffff', '#dfe8f6']), th.bezel, 3);
      break;
    }
    case 'dmd': { circle(cx, cy, r * 1.04, th.faceCol, th.bezel, r * 0.04); const R = r * 0.98; for (let a = 0; a < 360; a += 6) { const rad = a * Math.PI / 180; circle(cx + Math.cos(rad) * R, cy + Math.sin(rad) * R, r * 0.012, 'rgba(255,138,0,.35)'); } break; }
  }
}
function ring(cx, cy, r) {
  switch (th.face) {
    case 'neon': glowStroke(th.accent, 3); circle(cx, cy, r, null, th.accent, 3); x.shadowBlur = 0; break;
    case 'stone': circle(cx, cy, r * 1.03, null, '#5e564b', r * 0.08); break;
    case 'chrome': x.lineWidth = r * 0.07; x.strokeStyle = lin(cx, cy - r, cx, cy + r, ['#ffffff', '#6e6e6e']); x.beginPath(); x.arc(cx, cy, r * 1.02, 0, 7); x.stroke(); break;
    case 'rally': circle(cx, cy, r * 1.02, null, th.bezel, r * 0.07); break;
    case 'thin': case 'flat': circle(cx, cy, r * 1.01, null, th.bezel, r * 0.03); break;
    case 'toon': circle(cx, cy, r * 1.02, null, th.bezel, th.outline * 1.4); break;
    case 'map': circle(cx, cy, r * 1.02, null, th.bezel, 3); break;
    case 'dmd': circle(cx, cy, r * 1.02, null, th.bezel, r * 0.04); break;
  }
}

// ---------------- gauges ----------------
const VMAX = 260;
function speedNeon(cx, cy, r, v, egg) {
  const start = 135, span = 270, segs = 36, lit = Math.floor(Math.min(1, v / VMAX) * segs), sw = r * 0.12;
  for (let i = 0; i < segs; i++) {
    const a = (start + span * i / segs) * Math.PI / 180, b = a + span / segs * 0.7 * Math.PI / 180;
    const col = i < segs * 0.6 ? th.accent : i < segs * 0.85 ? th.warn : th.accent2;
    x.beginPath(); x.arc(cx, cy, r, a, b); x.lineWidth = sw; x.lineCap = 'butt';
    if (i < lit) { glowStroke(col, sw); x.strokeStyle = col; } else x.strokeStyle = 'rgba(255,255,255,.08)';
    x.stroke(); x.shadowBlur = 0;
  }
  text(D.src === 'none' && egg < 0 ? '—' : String(v | 0), cx, cy + r * 0.18, r * 0.55, egg >= 0 ? th.accent2 : '#fff', 'center', true);
  text('KM/H', cx, cy + r * 0.42, r * 0.13, th.accent);
  source(cx, cy + r * 0.95, r);
}
function speedAnalog(cx, cy, r, v) {
  face(cx, cy, r);
  const start = 135, span = 270;
  for (let k = 0; k <= VMAX / 10; k++) {
    const a = (start + span * k * 10 / VMAX) * Math.PI / 180, major = k % 2 === 0, col = k * 10 >= 200 ? th.redline : th.tick;
    const r1 = r * (major ? 0.8 : 0.86), r2 = r * 0.94;
    if (th.face === 'dmd') { circle(cx + Math.cos(a) * r * 0.88, cy + Math.sin(a) * r * 0.88, major ? r * 0.03 : r * 0.016, col); }
    else line(cx + Math.cos(a) * r1, cy + Math.sin(a) * r1, cx + Math.cos(a) * r2, cy + Math.sin(a) * r2, col, major ? r * (th.face === 'thin' ? 0.015 : 0.03) : r * 0.012);
    if (major && (th.face !== 'thin' || k % 4 === 0)) text(String(k * 10), cx + Math.cos(a) * r * 0.66, cy + Math.sin(a) * r * 0.66 + r * 0.04, r * (th.font === F.serif ? 0.11 : 0.1), col, 'center', false, th.face === 'thin' ? '400' : '700');
  }
  const a = (start + span * Math.min(1, v / VMAX)) * Math.PI / 180, nx = cx + Math.cos(a) * r * 0.86, ny = cy + Math.sin(a) * r * 0.86;
  if (th.face === 'thin' || th.face === 'flat') { x.beginPath(); x.arc(cx, cy, r * 0.94, start * Math.PI / 180, a); x.strokeStyle = th.needle; x.lineWidth = r * 0.05; x.lineCap = 'round'; x.stroke(); }
  if (th.outline) line(cx, cy, nx, ny, '#1b1b1b', r * 0.07);
  line(cx - (nx - cx) * 0.15, cy - (ny - cy) * 0.15, nx, ny, th.needle, r * (th.face === 'thin' ? 0.025 : 0.045));
  circle(cx, cy, r * 0.09, th.face === 'flat' || th.face === 'map' ? '#fff' : '#2a2a2a', th.needle, r * 0.02);
  if (th.num === 'drum') {
    // classic cars: no digital figures, just the odometer drums in a little window
    const odo = D.odo != null ? String(Math.round(D.odo) % 1000000).padStart(6, '0') : String(Math.round((D.trip || 0) * 10) % 100000).padStart(5, '0');
    drumText(odo, cx, cy + r * 0.48, r * 0.13, th.ink);
    text('km/h', cx, cy + r * 0.66, r * 0.1, th.ink, 'center', false, '700');
  } else if (th.digital || th.face === 'flat') {
    num(D.src === 'none' ? '—' : String(v | 0), cx, cy + r * (th.face === 'flat' ? 0.5 : 0.45), th.face === 'flat' ? r * 0.36 : r * 0.24, th.ink);
    text('km/h', cx, cy + r * (th.face === 'flat' ? 0.66 : 0.6), r * 0.1, th.ink);
  } else {
    num(D.src === 'none' ? '—' : String(v | 0), cx, cy + r * 0.42, r * 0.22, th.ink);
    text('km/h', cx, cy + r * 0.58, r * 0.1, th.ink);
  }
  source(cx, cy + r * 1.22, r);
}
function source(X, Y, r) {
  const s = D.src === 'car' ? 'SPEED · FROM THE CAR' : D.src === 'gps' ? 'SPEED · FROM GPS' : D.hasLoc ? 'SPEED · WAITING FOR GPS' : 'SPEED · ALLOW LOCATION ON THE PHONE';
  text(s, X, Y, r * 0.1, D.src === 'none' ? th.warn : th.muted);
}
function horizon(cx, cy, r, sweep) {
  x.save(); x.beginPath(); x.arc(cx, cy, r, 0, 7); x.clip();
  x.translate(cx, cy); x.rotate(-(D.roll + sweep * 25) * Math.PI / 180);
  const off = Math.max(-1, Math.min(1, (D.pitch + sweep * 15) / 45)) * r;
  const [sky, gnd] = skyGround(); x.fillStyle = lin(0, -r, 0, off, sky); x.fillRect(-r * 2, -r * 2, r * 4, r * 2 + off);
  x.fillStyle = lin(0, off, 0, r, gnd); x.fillRect(-r * 2, off, r * 4, r * 2);
  line(-r * 2, off, r * 2, off, '#fff', 2.5);
  for (const d of [-20, -10, 10, 20]) { const yy = off - d / 45 * r; line(-r * 0.2, yy, r * 0.2, yy, 'rgba(255,255,255,.7)', 1.5); text(String(d), r * 0.32, yy + r * 0.04, r * 0.09, 'rgba(255,255,255,.7)'); }
  x.restore();
  rim(cx, cy, r, TT);
  line(cx - r * 0.45, cy, cx - r * 0.12, cy, th.warn, 5); line(cx + r * 0.12, cy, cx + r * 0.45, cy, th.warn, 5); circle(cx, cy, 5, null, th.warn, 5);
  const hd = (D.heading + sweep * 180) % 360;
  lab(`HDG ${String(hd | 0).padStart(3, '0')}° ${compass(hd)}`, cx, cy - r - r * 0.14, r * 0.14, th.face === 'neon' ? th.ok : th.head);
  lab(`PITCH ${D.pitch | 0}°  ROLL ${D.roll | 0}°`, cx, cy + r + r * 0.24, r * 0.11, th.muted);
}
function gforce(cx, cy, r, sweep) {
  if (th.face !== 'neon') face(cx, cy, r);
  const grid = th.face === 'neon' ? 'rgba(255,255,255,.18)' : th.face === 'toon' || th.face === 'flat' || th.face === 'map' || th.faceCol === '#ffffff' || th.faceCol === '#f3ebdd' || th.faceCol === '#f1e8d0' ? 'rgba(0,0,0,.25)' : 'rgba(255,255,255,.25)';
  for (let k = 1; k <= 3; k++) circle(cx, cy, r * k / 3, null, k === 3 && th.face === 'neon' ? th.accent : grid, k === 3 ? 3 : 1.5);
  if (th.face === 'neon' && th.panel === 'neon') { glowStroke(th.accent, 3); circle(cx, cy, r, null, th.accent, 3); x.shadowBlur = 0; } else rim(cx, cy, r, TT);
  line(cx - r, cy, cx + r, cy, grid, 1.5); line(cx, cy - r, cx, cy + r, grid, 1.5);
  const sc = r / 1.5; let prev = null;
  const cl = v => Math.max(-1.5, Math.min(1.5, v));
  D.trail.forEach(([tx, ty], i) => { const px = cx + cl(tx + sweep * 0.6) * sc, py = cy - cl(ty) * sc; if (prev) { x.globalAlpha = 0.15 + i / D.trail.length * 0.6; line(prev[0], prev[1], px, py, th.accent2, 3); x.globalAlpha = 1; } prev = [px, py]; });
  const dx = cx + Math.max(-1.5, Math.min(1.5, D.lx + sweep * 0.6)) * sc, dy = cy - Math.max(-1.5, Math.min(1.5, D.ly)) * sc;
  if (th.glow) { x.shadowColor = th.accent2; x.shadowBlur = r * 0.15; }
  circle(dx, dy, r * 0.07, th.accent2, th.outline ? '#1b1b1b' : null, th.outline * 0.6); x.shadowBlur = 0;
  lab(`${(D.g || 0).toFixed(2)} G`, cx, cy - r - r * 0.14, r * 0.14, th.face === 'neon' ? th.accent2 : th.head);
  lab(`PEAK ${(D.gPeak || 0).toFixed(2)} G`, cx, cy + r + r * 0.24, r * 0.11, th.muted);
}

// ---------------- the red LED clock (alarm-clock radio style) ----------------
// Seven segments per digit: a top, b top-right, c bottom-right, d bottom, e bottom-left, f top-left, g middle.
const SEG = { 0: 'abcdef', 1: 'bc', 2: 'abdeg', 3: 'abcdg', 4: 'bcfg', 5: 'acdfg', 6: 'acdefg', 7: 'abc', 8: 'abcdefg', 9: 'abcdfg' };
function digit(X, Y, w, h, n, col, dim = 'rgba(255,40,20,.09)') {
  const t = w * 0.2, s = 0.06 * w, on = SEG[n] || '';
  const seg = (id, ax, ay, bx, by) => {
    const lit = on.includes(id);
    x.beginPath();
    if (ay === by) { x.moveTo(ax + s, ay); x.lineTo(ax + t / 2 + s, ay - t / 2); x.lineTo(bx - t / 2 - s, by - t / 2); x.lineTo(bx - s, by); x.lineTo(bx - t / 2 - s, by + t / 2); x.lineTo(ax + t / 2 + s, ay + t / 2); }
    else { x.moveTo(ax, ay + s); x.lineTo(ax + t / 2, ay + t / 2 + s); x.lineTo(bx + t / 2, by - t / 2 - s); x.lineTo(bx, by - s); x.lineTo(bx - t / 2, by - t / 2 - s); x.lineTo(ax - t / 2, ay + t / 2 + s); }
    x.closePath();
    if (lit) { x.shadowColor = col; x.shadowBlur = w * 0.25; x.fillStyle = col; } else { x.shadowBlur = 0; x.fillStyle = dim; }
    x.fill(); x.shadowBlur = 0;
  };
  const sk = w * 0.1; // a little slant, like the real thing
  const P = (px, py) => [X + px + sk * (1 - (py - Y) / h), py];
  const [ax, ay] = P(0, Y), [bx] = P(w, Y), [cx_, cy_] = P(0, Y + h / 2), [dx_] = P(w, Y + h / 2), [ex, ey] = P(0, Y + h), [fx] = P(w, Y + h);
  seg('a', ax, ay, bx, ay); seg('g', cx_, cy_, dx_, cy_); seg('d', ex, ey, fx, ey);
  seg('f', ax, ay, cx_, cy_); seg('b', bx, ay, dx_, cy_); seg('e', cx_, cy_, ex, ey); seg('c', dx_, cy_, fx, ey);
}
function ledClock(cx, cy, h, t) {
  const now = new Date(), hh = now.getHours(), mm = now.getMinutes();
  const dw = h * 0.42, dh = h * 0.72, gap = dw * 0.32, colon = dw * 0.5;
  const total = dw * 4 + gap * 2 + colon, X0 = cx - total / 2, Y = cy - dh / 2 + h * 0.04;
  // the black window in its frame
  const fw = total + h * 0.5, fh = h * 1.12;
  rrect(cx - fw / 2 - h * 0.05, cy - fh / 2 - h * 0.05, fw + h * 0.1, fh + h * 0.1, h * 0.12, th.panelStroke);
  rrect(cx - fw / 2, cy - fh / 2, fw, fh, h * 0.1, '#0b0302');
  x.fillStyle = 'rgba(255,255,255,.04)'; x.fillRect(cx - fw / 2, cy - fh / 2, fw, fh * 0.45);
  const col = th.led, ds = [hh / 10 | 0, hh % 10, mm / 10 | 0, mm % 10];
  let X = X0;
  ds.forEach((d, i) => { digit(X, Y, dw, dh, d, col); X += dw + (i === 1 ? colon : gap) + (i === 1 ? gap : 0); });
  const cxp = X0 + dw * 2 + gap + colon / 2 + gap / 2, blink = D.driving || now.getMilliseconds() < 500;
  for (const k of [0.32, 0.68]) { if (blink) { x.shadowColor = col; x.shadowBlur = dw * 0.3; } circle(cxp, Y + dh * k, dw * 0.09, blink ? col : 'rgba(255,40,20,.09)'); x.shadowBlur = 0; }
  text('PRESENT TIME', cx, cy - fh / 2 - h * 0.12, h * 0.13, th.head, 'center', false);
}

// ---------------- panels: readouts and weather ----------------
function panel(X, Y, w, h) {
  const r = Math.min(h * 0.08, 18);
  if (th.face === 'toon') rrect(X + 6, Y + 8, w, h, r, 'rgba(0,0,0,.27)');
  if (th.face === 'map') { rrect(X, Y, w, h, 4, th.panelFill, th.panelStroke, 2); x.fillStyle = lin(0, Y, 0, Y + h * 0.13, ['#e5ecf9', '#c3d9ff']); x.fillRect(X + 1, Y + 1, w - 2, h * 0.12); return; }
  if (th.id === 'route66') { rrect(X, Y, w, h, r, th.panelFill, '#ffffff', 5); rrect(X + 7, Y + 7, w - 14, h - 14, r * 0.7, null, '#ffffff', 2); return; }
  rrect(X, Y, w, h, r, th.panelFill, th.panelStroke, th.outline || 2);
}
function readouts(y0, boot) {
  const items = [];
  if (D.odo != null) items.push(['ODO', `${Math.round(D.odo).toLocaleString('en')} km`]);
  if (D.fuel != null) items.push(['FUEL', `${D.fuel | 0} %`]);
  if (D.range != null) items.push(['RANGE', `${Math.round(D.range)} km`]);
  items.push(['TRIP', `${(D.trip || 0).toFixed(1)} km`], ['DRIVE', `${(D.driveMin / 60) | 0}:${String(D.driveMin % 60).padStart(2, '0')}`]);
  items.push(['ALT', D.alt == null ? '—' : `${D.alt | 0} m`]);
  if (!D.driving) items.push(['ROT', `${D.rot | 0} °/s`], ['LUX', D.lux == null ? '—' : `${D.lux | 0}`], ['BATT', D.batt == null ? '—' : `${D.batt} %`], ['MAG', D.mag == null ? '—' : `${D.mag | 0} µT`]);
  const list = items.slice(0, 8);
  const X = W * 0.02, w = W * 0.34, h = H * 0.92 - y0; material(X, y0, w, h, TT);
  const top = th.face === 'map' ? h * 0.13 : 0;
  if (th.face === 'map') text('Trip details', X + w * 0.04, y0 + h * 0.095, h * 0.075, '#000', 'left', false, '700');
  const rows = Math.ceil(list.length / 2), rh = (h - top) / Math.max(1, rows), cw = w / 2;
  list.forEach(([k, v], i) => {
    if (boot < (i + 1) / (list.length + 1)) return;
    const cx = X + w * 0.04 + (i % 2) * cw, cy = y0 + top + ((i / 2) | 0) * rh + rh * 0.66;
    lab(k, cx, cy, rh * 0.26, th.panelMuted, 'left');
    let vs = rh * 0.38; x.font = font(vs); while (x.measureText(v).width > cw * 0.6 && vs > rh * 0.18) { vs *= 0.92; x.font = font(vs); }
    if (th.num === 'drum' || th.num === 'seg' || th.num === 'dot') vs = Math.min(vs, cw * 0.6 / (v.length * 0.8));
    num(v, cx + cw * 0.36, cy, vs, th.id === 'tuner' ? NEON[i % NEON.length] : th.panelInk, 'left');
  });
}
const AQI = a => a <= 20 ? ['GOOD', '#39c46a'] : a <= 40 ? ['FAIR', '#9bcf3a'] : a <= 60 ? ['MODERATE', '#f2c12e'] : a <= 80 ? ['POOR', '#ff9f1c'] : a <= 100 ? ['VERY POOR', '#ff3b3b'] : ['EXTREMELY POOR', '#b5179e'];
function weather(y0, boot) {
  if (boot < 0.5) return;
  const X = W * 0.64, w = W * 0.34, h = H * 0.92 - y0; material(X, y0, w, h, TT);
  const p = w * 0.05, wx = D.wx, top = th.face === 'map' ? h * 0.13 : 0;
  if (th.face === 'map') text('Weather', X + p, y0 + h * 0.095, h * 0.075, '#000', 'left', false, '700');
  if (!wx) { text(D.hasLoc ? 'WEATHER · LOADING…' : 'WEATHER · ALLOW LOCATION ON THE PHONE', X + w / 2, y0 + h / 2, h * 0.075, th.panelMuted); return; }
  const by = y0 + top, bh = h - top;
  x.font = `${bh * 0.26}px sans-serif`; x.textAlign = 'left'; x.fillStyle = '#fff'; x.fillText(wx.icon, X + p, by + bh * 0.36);
  (th.num === 'drum' || th.num === 'seg' ? text : num)(`${Math.round(wx.temp)}°C`, X + p + bh * 0.36, by + bh * 0.34, bh * 0.24, th.id === 'tuner' ? '#ffe600' : th.panelInk, 'left', th.glow);
  lab(wx.sky, X + p + bh * 0.36, by + bh * 0.47, bh * 0.075, th.panelMuted, 'left');
  if (D.press != null) text(`PHONE BARO ${Math.round(D.press)} hPa`, X + w - p, by + bh * 0.47, bh * 0.065, th.panelMuted, 'right');
  const cols = [['HUMIDITY', `${wx.hum} %`], ['PRESSURE', `${Math.round(wx.press)} hPa`], ['WIND', `${Math.round(wx.wind)} km/h`]], cw = (w - 2 * p) / 3;
  cols.forEach(([k, v], i) => { lab(k, X + p + i * cw, by + bh * 0.65, bh * 0.065, th.panelMuted, 'left'); num(v, X + p + i * cw, by + bh * 0.77, Math.min(bh * 0.095, th.num === 'drum' || th.num === 'dot' || th.num === 'seg' ? cw * 0.85 / (v.length * 0.8) : 1e9), th.id === 'tuner' ? NEON[(i + 2) % NEON.length] : th.panelInk, 'left'); });
  if (wx.aqi != null) {
    const [band, col] = AQI(wx.aqi), py = by + bh * 0.83, ph = bh * 0.12;
    rrect(X + p, py, w - 2 * p, ph, ph / 2, col + '44', col, 2);
    text(`AIR QUALITY ${wx.aqi} · ${band}${wx.pm25 != null ? `  ·  PM2.5 ${Math.round(wx.pm25)} µg/m³` : ''}`, X + w / 2, py + ph * 0.72, ph * 0.5, th.face === 'toon' || th.face === 'flat' || th.face === 'map' ? '#111' : col);
  }
}

// ---------------- header, now playing, extras ----------------
let chip = null;
function header(top, t, boot) {
  const s = top * 0.42;
  if (th.face === 'map') {
    text(th.title, W * 0.03, top * 0.66, s * 1.1, '#3366cc', 'left', false, '700');
    x.font = font(s * 1.1); const tw = x.measureText(th.title).width; rrect(W * 0.03 + tw + s * 0.3, top * 0.3, s * 1.8, s * 0.6, 3, '#cc0000'); text('BETA', W * 0.03 + tw + s * 1.2, top * 0.3 + s * 0.48, s * 0.42, '#fff', 'center', false, '700');
  } else text(th.title, W / 2, top * 0.62, s, th.head, 'center', true);
  if (th.id === 'ship') ['PWR', 'NAV', 'GYRO', 'BARO', 'COMMS', 'SHLD'].forEach((nm, i, a) => {
    const X = W * 0.04 + i * W * 0.045, on = boot > i / a.length && (D.driving || i !== 4 || ((t / 500) | 0) % 2 === 0), col = i % 3 === 0 ? th.ok : i % 3 === 1 ? th.accent : th.warn;
    if (on) { x.shadowColor = col; x.shadowBlur = s * 0.6; } circle(X, top * 0.5, s * 0.28, on ? col : '#1a2230'); x.shadowBlur = 0;
    text(nm, X, top * 0.5 + s * 0.95, s * 0.42, th.muted);
  });
  const label = D.driving ? th.name : `◂ ${th.name} ▸`;
  x.font = font(s * 0.55); const tw = x.measureText(label).width + s;
  chip = { x: W * 0.97 - tw, y: top * 0.22, w: tw, h: top * 0.64 };
  rrect(chip.x, chip.y, chip.w, chip.h, s * 0.4, th.face === 'flat' || th.face === 'map' ? 'rgba(255,255,255,.85)' : 'rgba(0,0,0,.45)', th.panelStroke, 2);
  text(label, chip.x + chip.w / 2, chip.y + chip.h / 2 + s * 0.2, s * 0.55, th.face === 'toon' || th.face === 'flat' || th.face === 'map' ? th.ink : dark(th.accent) ? th.head : th.accent);
}
function nowPlaying() {
  const np = D.np; if (!np) return false;
  const size = H * 0.032, Y = H * 0.965, bw = W * 0.62, X0 = (W - bw) / 2;
  rrect(X0, Y - size * 1.1, bw, size * 1.65, size, 'rgba(10,26,18,.85)', '#1db954', 2);
  x.font = font(size); const tw = x.measureText(np.time).width; let name = '♫  ' + np.label; const max = bw - tw - size * 2.5;
  while (x.measureText(name).width > max && name.length > 6) name = name.slice(0, -2) + '…';
  text(name, X0 + size, Y, size, '#e8fff0', 'left'); text(np.time, X0 + bw - size, Y, size, '#1db954', 'right', true);
  return true;
}
function scanner(t) {
  const n = 24, Y = H * 0.95, bw = W * 0.5, X0 = (W - bw) / 2, cell = bw / n, k = (t % 1600) / 1600, pos = (k < 0.5 ? k * 2 : 2 - k * 2) * (n - 1);
  for (let i = 0; i < n; i++) { const a = Math.max(0.07, 1 - Math.abs(i - pos) / 4); if (a > 0.5) { x.shadowColor = '#ff3b3b'; x.shadowBlur = cell * 0.8; } rrect(X0 + i * cell + 2, Y - H * 0.012, cell - 4, H * 0.024, 4, `rgba(255,40,40,${a})`); x.shadowBlur = 0; }
}
function egg(k) {
  if (k > 0.45 && k < 0.62) { x.fillStyle = `rgba(200,230,255,${Math.sin((k - 0.45) / 0.17 * Math.PI) * 0.78})`; x.fillRect(0, 0, W, H); }
  if (k > 0.55) { const a = 1 - (k - 0.55) / 0.45; x.globalAlpha = Math.max(0, a); text('1.21 GIGAWATTS', W / 2, H * 0.55, H * 0.09, '#ffb020', 'center', true); x.globalAlpha = 1; }
}

// ---------------- kits: every look has its own gauges, numbers, clock and panels ----------------
// speedo: neon · stone · analog · tuner · synth · pinball · toon · shield · map · ev
// clock:  led · sundial · analog · neon7 · dmd · diner · alarm · web · flat · stopwatch
// num:    how numbers are drawn — neon · chisel · drum · print · seg · dot · toon · web · thin
// panel:  the material of the boxes — neon · stone · leather · blackchrome · walnut · muscle · alu · carbon · synth · backglass · sign · toon · web · card · rally
const KIT = {
  ship:     { speedo: 'neon',    clock: 'led',       num: 'neon',  panel: 'neon' },
  stone:    { speedo: 'stone',   clock: 'sundial',   num: 'chisel', panel: 'stone' },
  gt:       { speedo: 'analog',  clock: 'analog',    num: 'drum',  panel: 'leather', clockFace: 'gt' },
  classic:  { speedo: 'analog',  clock: 'analog',    num: 'drum',  panel: 'blackchrome', clockFace: 'classic' },
  toon:     { speedo: 'toon',    clock: 'alarm',     num: 'toon',  panel: 'toon' },
  maps:     { speedo: 'map',     clock: 'web',       num: 'web',   panel: 'web' },
  muscle:   { speedo: 'analog',  clock: 'analog',    num: 'drum',  panel: 'muscle', clockFace: 'muscle' },
  autobahn: { speedo: 'analog',  clock: 'analog',    num: 'thin',  panel: 'alu', clockFace: 'autobahn', digital: true },
  tuner:    { speedo: 'tuner',   clock: 'neon7',     num: 'neon',  panel: 'carbon' },
  british:  { speedo: 'analog',  clock: 'analog',    num: 'drum',  panel: 'walnut', clockFace: 'british' },
  ev:       { speedo: 'ev',      clock: 'flat',      num: 'thin',  panel: 'card' },
  rally:    { speedo: 'analog',  clock: 'stopwatch', num: 'print', panel: 'rally' },
  pinball:  { speedo: 'pinball', clock: 'dmd',       num: 'dot',   panel: 'backglass' },
  synth:    { speedo: 'synth',   clock: 'led',       num: 'seg',   panel: 'synth', led: '#ff3cac' },
  route66:  { speedo: 'shield',  clock: 'diner',     num: 'toon',  panel: 'sign' },
};
THEMES.forEach(t => Object.assign(t, KIT[t.id] || {}));
const NEON = ['#00f0ff', '#ff2bd6', '#b84dff', '#ffe600', '#39ff7a', '#ff6a00'];

// ---- numbers in the look's own style ----
function segText(s, X, Y, size, col, align = 'center', dim = 'rgba(255,255,255,.06)') {
  const dw = size * 0.5, gap = size * 0.14, cw = size * 0.22;
  const wOf = ch => /[0-9]/.test(ch) ? dw + gap : ch === ' ' ? dw * 0.6 : cw + gap;
  let total = 0; for (const ch of s) total += wOf(ch);
  let X0 = align === 'center' ? X - total / 2 : align === 'right' ? X - total : X;
  const top = Y - size;
  for (const ch of s) {
    if (/[0-9]/.test(ch)) digit(X0, top, dw, size, +ch, col, dim);
    else if (ch === ':' || ch === '.') { x.shadowColor = col; x.shadowBlur = size * 0.2; if (ch === ':') circle(X0 + cw / 2, top + size * 0.3, size * 0.06, col); circle(X0 + cw / 2, top + size * (ch === ':' ? 0.72 : 0.95), size * 0.06, col); x.shadowBlur = 0; }
    else if (ch !== ' ') { x.font = `700 ${size * 0.45}px ${F.sans}`; x.textAlign = 'left'; x.fillStyle = col; x.fillText(ch, X0, Y); }
    X0 += wOf(ch);
  }
}
const dotCache = new Map();
function dotText(s, X, Y, size, col, align = 'center') {
  // a dot-matrix display, like a pinball machine's score screen
  const rows = size > 70 ? 14 : 9, key = rows + '|' + s;
  let m = dotCache.get(key);
  if (!m) {
    const oc = document.createElement('canvas'), o = oc.getContext('2d'); o.font = `bold ${rows + 2}px monospace`;
    const w = Math.ceil(o.measureText(s).width) + 2; oc.width = w; oc.height = rows + 3;
    o.font = `bold ${rows + 2}px monospace`; o.fillStyle = '#fff'; o.textBaseline = 'top'; o.fillText(s, 1, 0);
    const d = o.getImageData(0, 0, w, rows + 3).data; m = { w, h: rows + 3, on: [] };
    for (let yy = 0; yy < m.h; yy++) for (let xx = 0; xx < w; xx++) m.on.push(d[(yy * w + xx) * 4 + 3] > 110);
    if (dotCache.size > 300) dotCache.clear(); dotCache.set(key, m);
  }
  const cell = size / rows, total = m.w * cell, X0 = align === 'center' ? X - total / 2 : align === 'right' ? X - total : X, top = Y - size;
  x.fillStyle = col; x.shadowColor = col; x.shadowBlur = cell;
  for (let yy = 0; yy < m.h; yy++) for (let xx = 0; xx < m.w; xx++) if (m.on[yy * m.w + xx]) { x.beginPath(); x.arc(X0 + xx * cell + cell / 2, top + yy * cell + cell / 2, cell * 0.38, 0, 7); x.fill(); }
  x.shadowBlur = 0;
}
function drumText(s, X, Y, size, col, align = 'center') {
  // odometer drums: each figure on its own little wheel
  const bw = size * 0.62, bh = size * 1.15, gap = size * 0.06;
  const parts = [...s]; let total = 0; x.font = `500 ${size * 0.62}px ${F.sans}`;
  const widths = parts.map(ch => /[0-9]/.test(ch) ? bw + gap : x.measureText(ch).width + gap * 2); widths.forEach(w => total += w);
  let X0 = align === 'center' ? X - total / 2 : align === 'right' ? X - total : X; const top = Y - bh * 0.82;
  const digits = parts.filter(c => /[0-9]/.test(c)).length; let di = 0;
  parts.forEach((ch, i) => {
    if (/[0-9]/.test(ch)) {
      di++; const last = di === digits && digits > 1 && /km|°|%/.test(s) === false;
      rrect(X0, top, bw, bh, size * 0.08, lin(0, top, 0, top + bh, last ? ['#bdbdbd', '#ffffff', '#bdbdbd'] : ['#000', '#262626', '#000']), 'rgba(255,255,255,.25)', 1);
      x.font = `500 ${size * 0.82}px ${F.sans}`; x.textAlign = 'center'; x.fillStyle = last ? '#b3141b' : '#f2f2f2'; x.fillText(ch, X0 + bw / 2, top + bh * 0.78);
    } else { x.font = `500 ${size * 0.62}px ${F.sans}`; x.textAlign = 'left'; x.fillStyle = col; x.fillText(ch, X0 + gap, Y); }
    X0 += widths[i];
  });
}
function num(s, X, Y, size, col, align = 'center') {
  s = String(s);
  switch (th.num) {
    case 'chisel': {
      x.font = `900 ${Math.round(size)}px ${F.serif}`; x.textAlign = align; x.textBaseline = 'alphabetic';
      x.fillStyle = 'rgba(255,244,220,.55)'; x.fillText(s, X + size * 0.04, Y + size * 0.04);
      x.fillStyle = 'rgba(25,18,10,.85)'; x.fillText(s, X - size * 0.03, Y - size * 0.03);
      x.fillStyle = col || '#5d554a'; x.fillText(s, X, Y); return;
    }
    case 'seg': if (size < 30) { x.font = font(size); x.textAlign = align; x.shadowColor = col; x.shadowBlur = size * 0.4; x.fillStyle = col; x.fillText(s, X, Y); x.shadowBlur = 0; return; } return segText(s, X, Y, size, col, align);
    case 'dot': return dotText(s, X, Y, size, col, align);
    case 'drum': return /[0-9]/.test(s) && size > 18 ? drumText(s, X, Y, size, col, align) : text(s, X, Y, size, col, align);
    case 'toon': {
      x.font = `900 ${Math.round(size)}px ${F.sans}`; x.textAlign = align; x.textBaseline = 'alphabetic'; x.lineJoin = 'round';
      x.fillStyle = 'rgba(0,0,0,.35)'; x.fillText(s, X + size * 0.06, Y + size * 0.07);
      x.lineWidth = size < 40 ? Math.max(1.5, size * 0.07) : Math.max(3, size * 0.14); x.strokeStyle = th.id === 'route66' ? '#2b1d14' : '#1b1b1b'; if (size >= 22) x.strokeText(s, X, Y);
      x.fillStyle = col; x.fillText(s, X, Y); return;
    }
    case 'web': x.font = `700 ${Math.round(size)}px ${F.web}`; x.textAlign = align; x.fillStyle = col; x.fillText(s, X, Y); return;
    case 'thin': x.font = `200 ${Math.round(size)}px ${F.sans}`; x.textAlign = align; x.fillStyle = col; x.fillText(s, X, Y); return;
    case 'neon': { x.font = font(size); x.textAlign = align; x.shadowColor = col; x.shadowBlur = size * 0.45; x.fillStyle = col; x.fillText(s, X, Y); x.shadowBlur = size * 0.15; x.fillStyle = '#ffffff'; x.globalAlpha = 0.55; x.fillText(s, X, Y); x.globalAlpha = 1; x.shadowBlur = 0; return; }
    default: return text(s, X, Y, size, col, align);
  }
}
// labels (KM/H, ODO, HUMIDITY…) in the look's style
function lab(s, X, Y, size, col, align = 'center') {
  if (th.num === 'chisel') return num(s, X, Y, size, col || '#6a6156', align);
  if (th.num === 'dot') return dotText(s, X, Y, size, col, align);
  if (th.num === 'web') { x.font = `400 ${Math.round(size)}px ${F.web}`; x.textAlign = align; x.fillStyle = col; x.fillText(s, X, Y); return; }
  if (th.num === 'toon') { x.font = `900 ${Math.round(size)}px ${F.sans}`; x.textAlign = align; x.fillStyle = col; x.fillText(s, X, Y); return; }
  text(s, X, Y, size, col, align);
}

// ---- speedometers ----
function speedStone(cx, cy, r, v) {
  // a round stone with carved notches, a bone for a needle and a pebble in the middle
  face(cx, cy, r);
  const start = 135, span = 270;
  for (let k = 0; k <= VMAX / 20; k++) {
    const a = (start + span * k * 20 / VMAX) * Math.PI / 180, major = k % 2 === 0;
    const r1 = r * (major ? 0.74 : 0.82), r2 = r * 0.95;
    line(cx + Math.cos(a) * r1 + 1.5, cy + Math.sin(a) * r1 + 1.5, cx + Math.cos(a) * r2 + 1.5, cy + Math.sin(a) * r2 + 1.5, 'rgba(255,240,210,.5)', r * (major ? 0.05 : 0.03));
    line(cx + Math.cos(a) * r1, cy + Math.sin(a) * r1, cx + Math.cos(a) * r2, cy + Math.sin(a) * r2, '#3a3128', r * (major ? 0.05 : 0.03));
    if (major) num(String(k * 20), cx + Math.cos(a) * r * 0.58, cy + Math.sin(a) * r * 0.58 + r * 0.05, r * 0.13, '#5d554a');
  }
  const a = (start + span * Math.min(1, v / VMAX)) * Math.PI / 180, L = r * 0.8;
  const nx = cx + Math.cos(a) * L, ny = cy + Math.sin(a) * L, bx = cx - Math.cos(a) * r * 0.12, by = cy - Math.sin(a) * r * 0.12;
  // the bone
  line(bx + 2, by + 3, nx + 2, ny + 3, 'rgba(0,0,0,.35)', r * 0.09);
  line(bx, by, nx, ny, '#f4ead2', r * 0.08);
  const px = -Math.sin(a) * r * 0.05, py = Math.cos(a) * r * 0.05;
  for (const [ex, ey] of [[nx, ny], [bx, by]]) { circle(ex + px, ey + py, r * 0.06, '#f4ead2', '#8a7a5c', 2); circle(ex - px, ey - py, r * 0.06, '#f4ead2', '#8a7a5c', 2); }
  circle(cx, cy, r * 0.13, '#7a7062', '#3a3128', 3); circle(cx - r * 0.04, cy - r * 0.04, r * 0.04, 'rgba(255,255,255,.25)');
  // the speed carved on a little slab
  const sw = r * 0.8, sh = r * 0.36, sy = cy + r * 0.32;
  slab(cx - sw / 2, sy, sw, sh);
  num(D.src === 'none' ? '—' : String(v | 0), cx, sy + sh * 0.72, sh * 0.62, '#5d554a');
  lab('KM/H', cx, sy + sh + r * 0.13, r * 0.1, '#f4e3c1');
  source(cx, cy + r * 1.28, r);
}
function slab(X, Y, w, h) {
  // an uneven slab of stone
  const R = rnd((X * 13 + Y * 7) | 0 || 1);
  x.beginPath(); const pts = 10;
  for (let i = 0; i <= pts; i++) { const t = i / pts; x.lineTo(X + t * w, Y + (R() - 0.5) * h * 0.08); }
  for (let i = 0; i <= pts; i++) { const t = i / pts; x.lineTo(X + w + (R() - 0.5) * h * 0.08, Y + t * h); }
  for (let i = 0; i <= pts; i++) { const t = i / pts; x.lineTo(X + w - t * w, Y + h + (R() - 0.5) * h * 0.08); }
  for (let i = 0; i <= pts; i++) { const t = i / pts; x.lineTo(X + (R() - 0.5) * h * 0.08, Y + h - t * h); }
  x.closePath(); x.fillStyle = lin(X, Y, X + w * 0.4, Y + h, ['#b3aa9b', '#8c8478', '#6f685d']); x.fill();
  x.lineWidth = Math.max(3, h * 0.04); x.strokeStyle = '#3a332a'; x.stroke();
  for (let i = 0; i < 8; i++) circle(X + R() * w, Y + R() * h, h * (0.01 + R() * 0.03), 'rgba(0,0,0,.12)');
  x.beginPath(); x.moveTo(X + w * (0.7 + R() * 0.2), Y); x.lineTo(X + w * (0.65 + R() * 0.1), Y + h * 0.3); x.lineTo(X + w * (0.72 + R() * 0.1), Y + h * 0.45); x.strokeStyle = 'rgba(0,0,0,.3)'; x.lineWidth = 2; x.stroke();
}
function speedTuner(cx, cy, r, v, t) {
  // Tokyo night: a rainbow LED tach, shift lights and a big neon number
  circle(cx, cy, r * 1.08, 'rgba(10,0,20,.85)'); x.shadowColor = '#ff2bd6'; x.shadowBlur = r * 0.15; circle(cx, cy, r * 1.08, null, '#ff2bd6', r * 0.02); x.shadowBlur = 0;
  circle(cx, cy, r * 1.01, null, lin(cx, cy - r, cx, cy + r, ['#ffffff', '#555']), r * 0.03);
  const start = 135, span = 270, segs = 48, k = Math.min(1, v / VMAX), lit = Math.round(k * segs);
  for (let i = 0; i < segs; i++) {
    const a = (start + span * i / segs) * Math.PI / 180, b = a + span / segs * 0.62 * Math.PI / 180, hue = 185 + i / segs * 150;
    const col = `hsl(${hue % 360},100%,60%)`;
    x.beginPath(); x.arc(cx, cy, r * 0.86, a, b); x.lineWidth = r * (0.12 + i / segs * 0.08); x.lineCap = 'butt';
    if (i < lit) { x.shadowColor = col; x.shadowBlur = r * 0.12; x.strokeStyle = col; } else x.strokeStyle = 'rgba(255,255,255,.06)';
    x.stroke(); x.shadowBlur = 0;
  }
  // shift lights
  const n = 9;
  for (let i = 0; i < n; i++) { const on = k > 0.45 + i * 0.05, col = i < 4 ? '#39ff7a' : i < 7 ? '#ffe600' : '#ff2b4a', X = cx + (i - (n - 1) / 2) * r * 0.16, Y = cy - r * 1.22;
    if (on) { x.shadowColor = col; x.shadowBlur = r * 0.12; } circle(X, Y, r * 0.055, on ? col : 'rgba(255,255,255,.08)', 'rgba(255,255,255,.2)', 1); x.shadowBlur = 0; }
  num(D.src === 'none' ? '—' : String(v | 0), cx, cy + r * 0.2, r * 0.56, '#00f0ff');
  num('KM/H', cx, cy + r * 0.44, r * 0.12, '#ff2bd6');
  text('速度', cx, cy - r * 0.32, r * 0.13, '#b84dff', 'center', true);
  source(cx, cy + r * 1.12, r);
}
function speedSynth(cx, cy, r, v) {
  // 1986: a wireframe dial with a sunset arc and vacuum-fluorescent figures
  x.save(); x.beginPath(); x.arc(cx, cy, r, 0, 7); x.clip();
  x.fillStyle = 'rgba(22,0,46,.85)'; x.fillRect(cx - r, cy - r, r * 2, r * 2);
  for (let k = 1; k < 6; k++) { const yy = cy + r * 0.15 + Math.pow(k / 6, 1.8) * r; line(cx - r, yy, cx + r, yy, 'rgba(255,60,172,.35)', 1.5); }
  for (let k = -5; k <= 5; k++) line(cx + k * r * 0.05, cy + r * 0.15, cx + k * r * 0.35, cy + r, 'rgba(43,210,255,.3)', 1.5);
  x.restore();
  const start = 135, span = 270, k = Math.min(1, v / VMAX);
  x.beginPath(); x.arc(cx, cy, r * 0.88, start * Math.PI / 180, (start + span) * Math.PI / 180); x.lineWidth = r * 0.12; x.strokeStyle = 'rgba(255,255,255,.07)'; x.lineCap = 'round'; x.stroke();
  if (k > 0.005) { x.beginPath(); x.arc(cx, cy, r * 0.88, start * Math.PI / 180, (start + span * k) * Math.PI / 180); x.strokeStyle = lin(cx - r, cy, cx + r, cy, ['#2bd2ff', '#ff3cac', '#ffd319']); x.shadowColor = '#ff3cac'; x.shadowBlur = r * 0.2; x.stroke(); x.shadowBlur = 0; }
  x.shadowColor = '#ff3cac'; x.shadowBlur = r * 0.15; circle(cx, cy, r, null, '#ff3cac', r * 0.025); x.shadowBlur = 0;
  segText(D.src === 'none' ? '---' : String(v | 0).padStart(3, ' '), cx, cy + r * 0.12, r * 0.42, '#2bd2ff', 'center', 'rgba(43,210,255,.08)');
  text('KM/H', cx, cy + r * 0.38, r * 0.11, '#ffd319', 'center', true);
  source(cx, cy + r * 1.12, r);
}
function speedPinball(cx, cy, r, v, t) {
  // a ring of lamp inserts like a pinball playfield, the speed on a dot-matrix screen
  circle(cx, cy, r * 1.05, '#0a0603', '#ff8a00', r * 0.03);
  const n = 26, k = Math.min(1, v / VMAX), lit = Math.round(k * n), cols = ['#ff2a6d', '#ffd000', '#05d9e8', '#7bff00'];
  for (let i = 0; i < n; i++) {
    const a = (135 + 270 * i / (n - 1)) * Math.PI / 180, X = cx + Math.cos(a) * r * 0.85, Y = cy + Math.sin(a) * r * 0.85, col = cols[(i / 7 | 0) % 4];
    const on = i < lit || (!D.driving && i === ((t / 90) | 0) % n);
    x.save(); x.translate(X, Y); x.rotate(a + Math.PI / 2);
    x.beginPath(); x.moveTo(0, -r * 0.08); x.lineTo(r * 0.055, r * 0.05); x.lineTo(-r * 0.055, r * 0.05); x.closePath();
    if (on) { x.shadowColor = col; x.shadowBlur = r * 0.15; } x.fillStyle = on ? col : 'rgba(255,255,255,.07)'; x.fill(); x.shadowBlur = 0; x.restore();
  }
  const sw = r * 1.15, sh = r * 0.5; rrect(cx - sw / 2, cy - sh / 2, sw, sh, r * 0.04, '#140800', '#ff8a00', 2);
  dotText(D.src === 'none' ? '---' : String(v | 0), cx, cy + sh * 0.3, sh * 0.62, '#ff8a00');
  dotText('KM/H', cx, cy + sh * 0.75, sh * 0.2, '#ffd000');
  dotText('SPEED', cx, cy - sh * 0.62, sh * 0.2, '#ffd000');
  source(cx, cy + r * 1.22, r);
}
function wobble(cx, cy, r, seed) { const R = rnd(seed); x.beginPath(); for (let i = 0; i <= 24; i++) { const a = i / 24 * Math.PI * 2, rr = r * (1 + (R() - 0.5) * 0.04); x.lineTo(cx + Math.cos(a) * rr, cy + Math.sin(a) * rr); } x.closePath(); }
function speedToon(cx, cy, r, v, t) {
  // a squashy cartoon dial: wobbly outline, rubbery needle, the number in a speech bubble
  wobble(cx + r * 0.07, cy + r * 0.09, r * 1.04, 4); x.fillStyle = 'rgba(0,0,0,.3)'; x.fill();
  wobble(cx, cy, r * 1.04, 4); x.fillStyle = '#fff59d'; x.fill(); x.lineWidth = 7; x.strokeStyle = '#1b1b1b'; x.stroke();
  const start = 150, span = 240;
  for (let k = 0; k <= 6; k++) { const a = (start + span * k / 6) * Math.PI / 180, col = k >= 5 ? '#ff4081' : '#1e88e5';
    circle(cx + Math.cos(a) * r * 0.8, cy + Math.sin(a) * r * 0.8, r * 0.075, col, '#1b1b1b', 4);
    num(String(k * 40), cx + Math.cos(a) * r * 0.55, cy + Math.sin(a) * r * 0.55 + r * 0.06, r * 0.15, '#ffffff'); }
  const k = Math.min(1, v / 240), a = (start + span * k + Math.sin(t / 120) * (D.driving ? 0 : 1.5)) * Math.PI / 180;
  const nx = cx + Math.cos(a) * r * 0.78, ny = cy + Math.sin(a) * r * 0.78, mx = cx + Math.cos(a + 0.25) * r * 0.4, my = cy + Math.sin(a + 0.25) * r * 0.4;
  x.beginPath(); x.moveTo(cx, cy); x.quadraticCurveTo(mx, my, nx, ny); x.lineCap = 'round'; x.lineWidth = r * 0.12; x.strokeStyle = '#1b1b1b'; x.stroke(); x.lineWidth = r * 0.07; x.strokeStyle = '#ff4081'; x.stroke();
  circle(nx, ny, r * 0.08, '#ff4081', '#1b1b1b', 4); circle(cx, cy, r * 0.12, '#1e88e5', '#1b1b1b', 5);
  // speech bubble
  const bw = r * 1.0, bh = r * 0.42, bx = cx - bw / 2, by = cy + r * 1.12;
  rrect(bx + 5, by + 6, bw, bh, bh / 2, 'rgba(0,0,0,.3)'); rrect(bx, by, bw, bh, bh / 2, '#ffffff', '#1b1b1b', 5);
  x.beginPath(); x.moveTo(cx - r * 0.08, by); x.lineTo(cx, by - r * 0.16); x.lineTo(cx + r * 0.08, by); x.fillStyle = '#fff'; x.fill(); line(cx - r * 0.08, by, cx, by - r * 0.16, '#1b1b1b', 5); line(cx, by - r * 0.16, cx + r * 0.08, by, '#1b1b1b', 5);
  num((D.src === 'none' ? '—' : String(v | 0)) + ' km/h!', cx, by + bh * 0.72, bh * 0.55, '#ff4081');
}
function shieldPath(cx, cy, w, h) {
  x.beginPath(); x.moveTo(cx - w / 2, cy - h / 2 + h * 0.12);
  x.quadraticCurveTo(cx - w / 4, cy - h / 2 - h * 0.04, cx, cy - h / 2 + h * 0.06); x.quadraticCurveTo(cx + w / 4, cy - h / 2 - h * 0.04, cx + w / 2, cy - h / 2 + h * 0.12);
  x.quadraticCurveTo(cx + w * 0.55, cy + h * 0.15, cx, cy + h / 2); x.quadraticCurveTo(cx - w * 0.55, cy + h * 0.15, cx - w / 2, cy - h / 2 + h * 0.12); x.closePath();
}
function speedShield(cx, cy, r, v, t) {
  // a road-trip highway sign, with motel-sign bulbs chasing round it as you speed up
  const n = 30, k = Math.min(1, v / VMAX), lit = Math.round(k * n);
  for (let i = 0; i < n; i++) { const a = (150 + 240 * i / (n - 1)) * Math.PI / 180, X = cx + Math.cos(a) * r * 1.05, Y = cy + Math.sin(a) * r * 1.05, on = i < lit || (!D.driving && (i + ((t / 160) | 0)) % 6 === 0);
    if (on) { x.shadowColor = '#ffd54f'; x.shadowBlur = r * 0.12; } circle(X, Y, r * 0.045, on ? '#ffe082' : '#6d4c41', '#2b1d14', 2); x.shadowBlur = 0; }
  shieldPath(cx + 6, cy + 8, r * 1.3, r * 1.45); x.fillStyle = 'rgba(0,0,0,.3)'; x.fill();
  shieldPath(cx, cy, r * 1.3, r * 1.45); x.fillStyle = '#ffffff'; x.fill(); x.lineWidth = r * 0.07; x.strokeStyle = '#2b1d14'; x.stroke();
  shieldPath(cx, cy, r * 1.14, r * 1.28); x.lineWidth = r * 0.025; x.stroke();
  x.fillStyle = '#2b1d14'; x.fillRect(cx - r * 0.56, cy - r * 0.3, r * 1.12, r * 0.03);
  text('SPEED', cx, cy - r * 0.38, r * 0.16, '#2b1d14', 'center', false, '900');
  text(D.src === 'none' ? '—' : String(v | 0), cx, cy + r * 0.3, r * 0.62, '#2b1d14', 'center', false, '900');
  text('KM/H', cx, cy + r * 0.48, r * 0.12, '#e53935', 'center', false, '900');
  source(cx, cy + r * 1.08, r);
}
function speedMap(cx, cy, r, v) {
  // the speed as an old web-map marker over a scale bar
  const bw = r * 2, bx = cx - r, by = cy + r * 0.55, k = Math.min(1, v / VMAX);
  rrect(bx - 8, cy - r * 1.1, bw + 16, r * 2.05, 4, '#ffffff', th.bezel, 2);
  x.fillStyle = lin(0, cy - r * 1.1, 0, cy - r * 0.86, ['#e5ecf9', '#c3d9ff']); x.fillRect(bx - 7, cy - r * 1.09, bw + 14, r * 0.22);
  x.font = `700 ${r * 0.13}px ${F.web}`; x.textAlign = 'left'; x.fillStyle = '#000'; x.fillText('Your speed', bx, cy - r * 0.93);
  // the pin
  const px = bx + bw * k, py = by - r * 0.08;
  x.beginPath(); x.moveTo(px, py); x.bezierCurveTo(px - r * 0.5, py - r * 0.55, px - r * 0.35, py - r * 1.05, px, py - r * 1.05); x.bezierCurveTo(px + r * 0.35, py - r * 1.05, px + r * 0.5, py - r * 0.55, px, py); x.fillStyle = '#e74c3c'; x.fill(); x.lineWidth = 2; x.strokeStyle = '#9e2a1f'; x.stroke();
  circle(px, py - r * 0.72, r * 0.26, '#ffffff');
  x.font = `700 ${r * 0.2}px ${F.web}`; x.textAlign = 'center'; x.fillStyle = '#000'; x.fillText(D.src === 'none' ? '—' : String(v | 0), px, py - r * 0.65);
  // scale bar
  x.fillStyle = '#000'; x.fillRect(bx, by, bw, r * 0.05); for (let i = 0; i <= 4; i++) x.fillRect(bx + bw * i / 4 - 1, by - r * 0.06, 3, r * 0.11);
  x.fillStyle = '#3366cc'; x.fillRect(bx, by + r * 0.01, bw * k, r * 0.03);
  x.font = `400 ${r * 0.1}px ${F.web}`; x.fillStyle = '#333'; for (let i = 0; i <= 4; i++) x.fillText(String(i * VMAX / 4 | 0), bx + bw * i / 4, by + r * 0.2);
  x.font = `400 ${r * 0.11}px ${F.web}`; x.fillStyle = '#0000cc'; x.textAlign = 'center'; x.fillText('km/h', cx, by + r * 0.34);
  source(cx, cy + r * 1.2, r);
}

// ---- clocks ----
function handClock(cx, cy, r, style, t) {
  const now = new Date(), h = now.getHours() % 12, m = now.getMinutes(), s = now.getSeconds() + (D.driving ? 0 : now.getMilliseconds() / 1000);
  const S = {
    classic:  { face: '#0e0f10', ink: '#e8f0e8', bezel: 'chrome', hand: '#e8f0e8', sec: '#ff7a1a', nums: 'arabic', font: F.sans },
    gt:       { face: '#f3ebdd', ink: '#1a1a1a', bezel: 'chrome', hand: '#1a1a1a', sec: '#d7263d', nums: 'arabic', font: F.sans, italic: true },
    muscle:   { face: '#0b0b0b', ink: '#f5f5f5', bezel: 'chrome', hand: '#ff8c1a', sec: '#ff3b2f', nums: 'arabic', font: F.sans },
    british:  { face: '#f1e8d0', ink: '#1a1a1a', bezel: 'brass', hand: '#111', sec: '#a51d1d', nums: 'roman', font: F.serif },
    autobahn: { face: '#111316', ink: '#f2f2f2', bezel: 'thin', hand: '#f2f2f2', sec: '#ff4e1a', nums: 'sticks', font: F.sans },
    rally:    { face: '#ffffff', ink: '#111', bezel: 'rally', hand: '#111', sec: '#e30613', nums: 'arabic', font: F.sans, italic: true },
  }[style];
  if (S.bezel === 'chrome') { circle(cx, cy, r * 1.1, lin(cx, cy - r, cx, cy + r, ['#ffffff', '#5e5e5e', '#e0e0e0'])); }
  else if (S.bezel === 'brass') { circle(cx, cy, r * 1.1, lin(cx, cy - r, cx, cy + r, ['#f7e08a', '#9a7417', '#e6c65a'])); }
  else if (S.bezel === 'rally') { circle(cx, cy, r * 1.1, '#ffd200', '#111', r * 0.03); rrect(cx - r * 0.12, cy - r * 1.32, r * 0.24, r * 0.2, r * 0.04, '#c0c0c0', '#333', 2); rrect(cx + r * 0.62, cy - r * 1.02, r * 0.2, r * 0.16, r * 0.04, '#e30613', '#333', 2); }
  else circle(cx, cy, r * 1.04, '#2a2d31', '#5c6066', r * 0.02);
  circle(cx, cy, r, S.face);
  for (let i = 0; i < 60; i++) { const a = i / 60 * Math.PI * 2 - Math.PI / 2, major = i % 5 === 0; if (S.nums === 'sticks' && !major) continue;
    line(cx + Math.cos(a) * r * (major ? 0.82 : 0.9), cy + Math.sin(a) * r * (major ? 0.82 : 0.9), cx + Math.cos(a) * r * 0.95, cy + Math.sin(a) * r * 0.95, S.ink, major ? r * 0.035 : r * 0.012); }
  if (S.nums !== 'sticks') { const R = ['XII', 'I', 'II', 'III', 'IV', 'V', 'VI', 'VII', 'VIII', 'IX', 'X', 'XI'];
    for (let i = 0; i < 12; i++) { if (S.nums === 'arabic' && i % 3) continue; const a = i / 12 * Math.PI * 2 - Math.PI / 2;
      x.font = `${S.italic ? 'italic ' : ''}700 ${r * (S.nums === 'roman' ? 0.15 : 0.22)}px ${S.font}`; x.textAlign = 'center'; x.textBaseline = 'middle'; x.fillStyle = S.ink;
      x.fillText(S.nums === 'roman' ? R[i] : String(i === 0 ? 12 : i), cx + Math.cos(a) * r * 0.66, cy + Math.sin(a) * r * 0.66); } x.textBaseline = 'alphabetic'; }
  const hand = (ang, len, w, col) => { line(cx - Math.cos(ang) * len * 0.15, cy - Math.sin(ang) * len * 0.15, cx + Math.cos(ang) * len, cy + Math.sin(ang) * len, col, w); };
  hand((h + m / 60) / 12 * Math.PI * 2 - Math.PI / 2, r * 0.5, r * 0.07, S.hand);
  hand((m + s / 60) / 60 * Math.PI * 2 - Math.PI / 2, r * 0.78, r * 0.045, S.hand);
  if (!D.driving) hand(s / 60 * Math.PI * 2 - Math.PI / 2, r * 0.85, r * 0.015, S.sec);
  circle(cx, cy, r * 0.06, S.sec);
  if (style === 'rally') { x.font = `italic 900 ${r * 0.1}px ${F.sans}`; x.textAlign = 'center'; x.fillStyle = '#111'; x.fillText('STAGE TIME', cx, cy + r * 0.38); }
}
function clockSundial(cx, cy, h) {
  // a sundial carved in stone, and the time chiselled underneath
  const r = h * 0.62, dy = cy - h * 0.12;
  x.save(); x.translate(cx, dy); x.scale(1, 0.45); circle(0, r * 0.18, r * 1.05, 'rgba(0,0,0,.3)'); x.restore();
  x.save(); x.translate(cx, dy); x.scale(1, 0.45);
  const g = x.createRadialGradient(-r * 0.3, -r * 0.3, r * 0.1, 0, 0, r * 1.2); g.addColorStop(0, '#b5ac9e'); g.addColorStop(1, '#6f685d'); circle(0, 0, r, g, '#3a332a', r * 0.05);
  const now = new Date(), hr = now.getHours() + now.getMinutes() / 60;
  for (let i = 6; i <= 18; i++) { const a = Math.PI + (i - 6) / 12 * Math.PI; line(Math.cos(a) * r * 0.7, Math.sin(a) * r * 0.7, Math.cos(a) * r * 0.92, Math.sin(a) * r * 0.92, '#3a332a', r * 0.04); }
  const sa = Math.PI + (Math.max(6, Math.min(18, hr)) - 6) / 12 * Math.PI;
  x.beginPath(); x.moveTo(0, 0); x.lineTo(Math.cos(sa - 0.06) * r * 0.85, Math.sin(sa - 0.06) * r * 0.85); x.lineTo(Math.cos(sa + 0.06) * r * 0.85, Math.sin(sa + 0.06) * r * 0.85); x.closePath(); x.fillStyle = 'rgba(30,20,10,.45)'; x.fill();
  x.restore();
  // the gnomon
  x.beginPath(); x.moveTo(cx - r * 0.05, dy); x.lineTo(cx + r * 0.05, dy); x.lineTo(cx, dy - r * 0.5); x.closePath(); x.fillStyle = '#5d554a'; x.fill(); x.lineWidth = 3; x.strokeStyle = '#3a332a'; x.stroke();
  const sw = h * 1.5, sh = h * 0.42, sy = cy + h * 0.2; slab(cx - sw / 2, sy, sw, sh);
  num(`${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`, cx, sy + sh * 0.75, sh * 0.62, '#5d554a');
}
function clockNeon7(cx, cy, h) {
  const now = new Date(), d = [now.getHours() / 10 | 0, now.getHours() % 10, now.getMinutes() / 10 | 0, now.getMinutes() % 10];
  const dw = h * 0.38, dh = h * 0.66, gap = dw * 0.3, colon = dw * 0.45, total = dw * 4 + gap * 3 + colon, fw = total + h * 0.4, fh = h * 1.0;
  rrect(cx - fw / 2, cy - fh / 2, fw, fh, h * 0.08, 'rgba(8,0,18,.92)');
  x.shadowColor = '#00f0ff'; x.shadowBlur = h * 0.2; rrect(cx - fw / 2, cy - fh / 2, fw, fh, h * 0.08, null, '#00f0ff', 3); x.shadowBlur = 0;
  x.shadowColor = '#ff2bd6'; x.shadowBlur = h * 0.2; rrect(cx - fw / 2 + 6, cy - fh / 2 + 6, fw - 12, fh - 12, h * 0.06, null, '#ff2bd6', 2); x.shadowBlur = 0;
  let X = cx - total / 2; const Y = cy - dh / 2;
  const cols = ['#00f0ff', '#b84dff', '#ff2bd6', '#ffe600'];
  d.forEach((n, i) => { digit(X, Y, dw, dh, n, cols[i], 'rgba(255,255,255,.04)'); X += dw + gap; if (i === 1) { const blink = D.driving || now.getMilliseconds() < 500; for (const k of [0.3, 0.7]) circle(X + colon / 2 - gap / 2, Y + dh * k, dw * 0.08, blink ? '#39ff7a' : 'rgba(255,255,255,.05)'); X += colon; } });
  text('東京 · TOKYO TIME', cx, cy - fh / 2 - h * 0.1, h * 0.13, '#ff2bd6', 'center', true);
}
function clockDmd(cx, cy, h, t) {
  const now = new Date(), fw = h * 2.4, fh = h * 1.0;
  rrect(cx - fw / 2 - 6, cy - fh / 2 - 6, fw + 12, fh + 12, 8, '#2a1800'); rrect(cx - fw / 2, cy - fh / 2, fw, fh, 6, '#100600');
  dotText('TIME', cx, cy - fh * 0.18, fh * 0.22, '#ffd000');
  const sep = D.driving || now.getMilliseconds() < 500 ? ':' : ' ';
  dotText(`${String(now.getHours()).padStart(2, '0')}${sep}${String(now.getMinutes()).padStart(2, '0')}`, cx, cy + fh * 0.36, fh * 0.46, '#ff8a00');
}
function clockDiner(cx, cy, h, t) {
  const r = h * 0.55;
  x.shadowColor = '#ff4fa3'; x.shadowBlur = r * 0.35; circle(cx, cy - h * 0.05, r * 1.12, null, '#ff4fa3', r * 0.09); x.shadowBlur = 0;
  circle(cx, cy - h * 0.05, r * 1.04, '#2b1d14');
  const now = new Date(), cyy = cy - h * 0.05, hr = now.getHours() % 12, m = now.getMinutes();
  circle(cx, cyy, r * 0.96, '#fff3d6', '#2b1d14', 3);
  for (let i = 0; i < 12; i++) { const a = i / 12 * Math.PI * 2 - Math.PI / 2; x.font = `900 ${r * 0.2}px ${F.sans}`; x.textAlign = 'center'; x.textBaseline = 'middle'; x.fillStyle = '#2b1d14'; x.fillText(String(i || 12), cx + Math.cos(a) * r * 0.72, cyy + Math.sin(a) * r * 0.72); }
  x.textBaseline = 'alphabetic';
  const ah = (hr + m / 60) / 12 * Math.PI * 2 - Math.PI / 2, am = m / 60 * Math.PI * 2 - Math.PI / 2;
  line(cx, cyy, cx + Math.cos(ah) * r * 0.45, cyy + Math.sin(ah) * r * 0.45, '#2b1d14', r * 0.09); line(cx, cyy, cx + Math.cos(am) * r * 0.7, cyy + Math.sin(am) * r * 0.7, '#e53935', r * 0.06);
  circle(cx, cyy, r * 0.07, '#2b1d14');
  const sw = r * 1.6, sh = h * 0.24, sy = cyy + r * 1.2; rrect(cx - sw / 2, sy, sw, sh, sh * 0.2, '#e53935', '#2b1d14', 4);
  const on = D.driving || ((t / 700) | 0) % 4 !== 0; text('OPEN 24 HRS', cx, sy + sh * 0.72, sh * 0.6, on ? '#fff3d6' : '#ffb3a8', 'center', false, '900');
}
function clockAlarm(cx, cy, h, t) {
  const r = h * 0.5, jig = D.driving ? 0 : (new Date().getMilliseconds() < 150 ? Math.sin(t / 15) * 0.06 : 0), cyy = cy;
  x.save(); x.translate(cx, cyy); x.rotate(jig);
  for (const s of [-1, 1]) { x.save(); x.rotate(s * 0.6); circle(0, -r * 1.12, r * 0.32, '#ffd54f', '#1b1b1b', 5); x.restore(); }
  line(-r * 0.6, r * 0.85, -r * 0.8, r * 1.1, '#1b1b1b', 8); line(r * 0.6, r * 0.85, r * 0.8, r * 1.1, '#1b1b1b', 8);
  circle(5, 7, r * 1.02, 'rgba(0,0,0,.3)'); circle(0, 0, r, '#ff5252', '#1b1b1b', 6); circle(0, 0, r * 0.8, '#ffffff', '#1b1b1b', 4);
  const now = new Date(), hr = now.getHours() % 12, m = now.getMinutes();
  for (let i = 0; i < 12; i += 3) { const a = i / 12 * Math.PI * 2 - Math.PI / 2; x.font = `900 ${r * 0.22}px ${F.sans}`; x.textAlign = 'center'; x.textBaseline = 'middle'; x.fillStyle = '#1b1b1b'; x.fillText(String(i || 12), Math.cos(a) * r * 0.58, Math.sin(a) * r * 0.58); }
  x.textBaseline = 'alphabetic';
  const ah = (hr + m / 60) / 12 * Math.PI * 2 - Math.PI / 2, am = m / 60 * Math.PI * 2 - Math.PI / 2;
  line(0, 0, Math.cos(ah) * r * 0.38, Math.sin(ah) * r * 0.38, '#1b1b1b', r * 0.1); line(0, 0, Math.cos(am) * r * 0.6, Math.sin(am) * r * 0.6, '#1e88e5', r * 0.07); circle(0, 0, r * 0.08, '#1b1b1b');
  x.restore();
}
function clockWeb(cx, cy, h) {
  const fw = h * 2.6, fh = h * 1.05, X = cx - fw / 2, Y = cy - fh / 2;
  rrect(X, Y, fw, fh, 4, '#ffffff', '#7f9db9', 2); x.fillStyle = lin(0, Y, 0, Y + fh * 0.22, ['#e5ecf9', '#c3d9ff']); x.fillRect(X + 1, Y + 1, fw - 2, fh * 0.22);
  x.font = `700 ${fh * 0.13}px ${F.web}`; x.textAlign = 'left'; x.fillStyle = '#000'; x.fillText('Local time', X + fh * 0.1, Y + fh * 0.16);
  const now = new Date(); x.font = `700 ${fh * 0.42}px ${F.web}`; x.textAlign = 'center'; x.fillStyle = '#333';
  x.fillText(`${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`, cx, Y + fh * 0.7);
  x.font = `400 ${fh * 0.11}px ${F.web}`; x.fillStyle = '#0000cc'; x.fillText(now.toDateString(), cx, Y + fh * 0.88); line(cx - fh * 0.6, Y + fh * 0.9, cx + fh * 0.6, Y + fh * 0.9, '#0000cc', 1);
}
function clockFlat(cx, cy, h) {
  const now = new Date();
  x.font = `200 ${h * 0.75}px ${F.sans}`; x.textAlign = 'center'; x.fillStyle = '#1c2833';
  x.fillText(`${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`, cx, cy + h * 0.2);
  x.font = `400 ${h * 0.13}px ${F.sans}`; x.fillStyle = '#7b8794'; x.fillText(now.toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' }), cx, cy + h * 0.45);
}
function drawClock(cx, cy, h, t) {
  switch (th.clock) {
    case 'sundial': return clockSundial(cx, cy, h * 1.35);
    case 'analog': return handClock(cx, cy, h * 0.82, th.clockFace, t);
    case 'stopwatch': return handClock(cx, cy + h * 0.08, h * 0.72, 'rally', t);
    case 'neon7': return clockNeon7(cx, cy, h);
    case 'dmd': return clockDmd(cx, cy, h, t);
    case 'diner': return clockDiner(cx, cy - h * 0.3, h * 1.15, t);
    case 'alarm': return clockAlarm(cx, cy + h * 0.1, h * 1.5, t);
    case 'web': return clockWeb(cx, cy, h);
    case 'flat': return clockFlat(cx, cy, h);
    default: return ledClock(cx, cy, h, t);
  }
}

// ---- panel materials ----
function bolts(X, Y, w, h, r, fill) { for (const [bx, by] of [[X + r * 2, Y + r * 2], [X + w - r * 2, Y + r * 2], [X + r * 2, Y + h - r * 2], [X + w - r * 2, Y + h - r * 2]]) { circle(bx, by, r, fill, 'rgba(0,0,0,.5)', 1); line(bx - r * 0.6, by, bx + r * 0.6, by, 'rgba(0,0,0,.5)', 1.5); } }
function material(X, Y, w, h, t) {
  const r = Math.min(h * 0.08, 18);
  switch (th.panel) {
    case 'stone': return slab(X, Y, w, h);
    case 'leather': {
      rrect(X, Y, w, h, r, lin(X, Y, X, Y + h, ['#5a1219', '#3a0a10'])); rrect(X, Y, w, h, r, null, '#bdbdbd', 2);
      x.setLineDash([8, 6]); rrect(X + 10, Y + 10, w - 20, h - 20, r * 0.7, null, 'rgba(243,235,221,.7)', 2); x.setLineDash([]); return;
    }
    case 'blackchrome': {
      rrect(X, Y, w, h, r, '#0f1011'); const R = rnd(31); for (let i = 0; i < 120; i++) circle(X + R() * w, Y + R() * h, 1.2, 'rgba(255,255,255,.05)');
      x.lineWidth = 6; x.strokeStyle = lin(X, Y, X, Y + h, ['#ffffff', '#6a6a6a', '#dcdcdc']); x.beginPath(); x.roundRect(X, Y, w, h, r); x.stroke(); return;
    }
    case 'walnut': {
      rrect(X, Y, w, h, r, lin(X, Y, X + w, Y + h, ['#6b3f1d', '#8a5a2b', '#5b3615']));
      const R = rnd(8); for (let i = 0; i < 26; i++) { const yy = Y + R() * h; x.beginPath(); x.moveTo(X, yy); x.bezierCurveTo(X + w * 0.3, yy + 10 * R() - 5, X + w * 0.7, yy - 10 * R() + 5, X + w, yy + 4 * R()); x.strokeStyle = 'rgba(30,15,5,.25)'; x.lineWidth = 1 + R() * 2.5; x.stroke(); }
      rrect(X, Y, w, h, r, null, '#c9a227', 4); bolts(X, Y, w, h, Math.max(4, h * 0.025), '#e0c060'); return;
    }
    case 'muscle': {
      rrect(X, Y, w, h, r, '#141414'); x.save(); x.beginPath(); x.roundRect(X, Y, w, h, r); x.clip();
      const s = h * 0.06; for (let yy = Y; yy < Y + h; yy += s) for (let xx = X + ((yy / s | 0) % 2) * s / 2; xx < X + w; xx += s) { x.save(); x.translate(xx, yy); x.rotate(0.6); x.fillStyle = 'rgba(255,255,255,.05)'; x.fillRect(-s * 0.3, -s * 0.06, s * 0.6, s * 0.12); x.restore(); }
      x.restore(); x.lineWidth = 5; x.strokeStyle = lin(X, Y, X, Y + h, ['#fafafa', '#7a7a7a']); x.beginPath(); x.roundRect(X, Y, w, h, r); x.stroke(); bolts(X, Y, w, h, Math.max(4, h * 0.025), '#d9d9d9'); return;
    }
    case 'alu': {
      rrect(X, Y, w, h, r * 0.5, lin(X, Y, X, Y + h, ['#3a3e43', '#22252a'])); const R = rnd(5); for (let i = 0; i < 40; i++) { const yy = Y + R() * h; line(X + 4, yy, X + w - 4, yy, 'rgba(255,255,255,.035)', 1); }
      rrect(X, Y, w, h, r * 0.5, null, '#5c6066', 2); line(X + w * 0.04, Y + h - 6, X + w * 0.3, Y + h - 6, '#ff4e1a', 3); return;
    }
    case 'carbon': {
      rrect(X, Y, w, h, r, '#0b0b10'); x.save(); x.beginPath(); x.roundRect(X, Y, w, h, r); x.clip();
      const s = Math.max(8, h * 0.035); for (let yy = Y; yy < Y + h; yy += s) for (let xx = X; xx < X + w; xx += s) { x.fillStyle = ((xx / s | 0) + (yy / s | 0)) % 2 ? 'rgba(255,255,255,.06)' : 'rgba(255,255,255,.015)'; x.fillRect(xx, yy, s, s * 0.5); x.fillRect(xx + s * 0.5, yy + s * 0.5, s * 0.5, s * 0.5); }
      x.restore();
      const c1 = NEON[((t / 1500) | 0) % NEON.length], c2 = NEON[(((t / 1500) | 0) + 2) % NEON.length];
      x.shadowColor = D.driving ? '#00f0ff' : c1; x.shadowBlur = 18; rrect(X, Y, w, h, r, null, D.driving ? '#00f0ff' : c1, 3); x.shadowColor = D.driving ? '#ff2bd6' : c2; rrect(X + 7, Y + 7, w - 14, h - 14, r * 0.7, null, D.driving ? '#ff2bd6' : c2, 2); x.shadowBlur = 0; return;
    }
    case 'synth': {
      rrect(X, Y, w, h, r, 'rgba(30,6,40,.75)'); x.save(); x.beginPath(); x.roundRect(X, Y, w, h, r); x.clip(); for (let yy = Y; yy < Y + h; yy += h / 10) line(X, yy, X + w, yy, 'rgba(43,210,255,.08)', 1); x.restore();
      x.shadowColor = '#ff3cac'; x.shadowBlur = 16; rrect(X, Y, w, h, r, null, '#ff3cac', 3); x.shadowBlur = 0; return;
    }
    case 'backglass': {
      rrect(X, Y, w, h, r, '#0c0602', '#ff8a00', 3); const n = Math.round((w + h) * 2 / (h * 0.09)); const cols = ['#ff2a6d', '#ffd000', '#05d9e8'];
      for (let i = 0; i < n; i++) { const p = i / n * (2 * w + 2 * h); let bx, by; if (p < w) { bx = X + p; by = Y; } else if (p < w + h) { bx = X + w; by = Y + p - w; } else if (p < 2 * w + h) { bx = X + w - (p - w - h); by = Y + h; } else { bx = X; by = Y + h - (p - 2 * w - h); }
        const on = D.driving || ((i + ((t / 120) | 0)) % 4 === 0), col = cols[i % 3]; if (on) { x.shadowColor = col; x.shadowBlur = 10; } circle(bx, by, h * 0.018, on ? col : 'rgba(255,255,255,.1)'); x.shadowBlur = 0; }
      return;
    }
    case 'card': rrect(X + 2, Y + 6, w, h, 18, 'rgba(0,0,0,.06)'); rrect(X, Y, w, h, 18, '#ffffff', '#e3e8ee', 1); return;
    case 'rally': rrect(X, Y, w, h, r, 'rgba(30,79,163,.95)', '#ffd200', 4); x.fillStyle = '#ffd200'; x.fillRect(X + w * 0.955, Y + 4, w * 0.018, h - 8); x.fillStyle = '#e30613'; x.fillRect(X + w * 0.975, Y + 4, w * 0.01, h - 8); return;
    default: return panel(X, Y, w, h);
  }
}

// ---- dial rims for the horizon and G-force ----
function rim(cx, cy, r, t) {
  switch (th.panel) {
    case 'stone': circle(cx, cy, r * 1.06, null, '#6f685d', r * 0.12); circle(cx, cy, r * 1.12, null, '#3a332a', r * 0.03); return;
    case 'carbon': x.shadowColor = '#00f0ff'; x.shadowBlur = r * 0.15; circle(cx, cy, r * 1.03, null, '#00f0ff', r * 0.03); x.shadowColor = '#ff2bd6'; circle(cx, cy, r * 1.09, null, '#ff2bd6', r * 0.02); x.shadowBlur = 0; return;
    case 'synth': x.shadowColor = '#ff3cac'; x.shadowBlur = r * 0.2; circle(cx, cy, r * 1.03, null, '#ff3cac', r * 0.03); x.shadowBlur = 0; return;
    case 'backglass': { circle(cx, cy, r * 1.04, null, '#ff8a00', r * 0.03); for (let i = 0; i < 20; i++) { const a = i / 20 * Math.PI * 2, on = D.driving || (i + ((t / 120) | 0)) % 3 === 0, col = ['#ff2a6d', '#ffd000', '#05d9e8'][i % 3]; if (on) { x.shadowColor = col; x.shadowBlur = 8; } circle(cx + Math.cos(a) * r * 1.12, cy + Math.sin(a) * r * 1.12, r * 0.035, on ? col : 'rgba(255,255,255,.1)'); x.shadowBlur = 0; } return; }
    case 'walnut': circle(cx, cy, r * 1.04, null, lin(cx, cy - r, cx, cy + r, ['#f7e08a', '#9a7417']), r * 0.08); return;
    case 'leather': case 'blackchrome': case 'muscle': circle(cx, cy, r * 1.04, null, lin(cx, cy - r, cx, cy + r, ['#ffffff', '#6e6e6e']), r * 0.08); return;
    case 'sign': circle(cx, cy, r * 1.04, null, '#ffffff', r * 0.07); circle(cx, cy, r * 1.1, null, '#2b1d14', r * 0.03); return;
    case 'toon': circle(cx, cy, r * 1.03, null, '#1b1b1b', 7); return;
    case 'card': circle(cx, cy, r * 1.02, null, '#d5dbe1', r * 0.03); return;
    default: return ring(cx, cy, r);
  }
}
function skyGround() {
  switch (th.id) {
    case 'stone': return [['#9fd3e6', '#e6dcc0'], ['#c9a46b', '#8a6a3e']];
    case 'tuner': return [['#1a0533', '#5a0a6b'], ['#14001f', '#05000a']];
    case 'synth': return [['#2b0057', '#ff3cac'], ['#16002e', '#08001a']];
    case 'pinball': return [['#05d9e8', '#1c2a6b'], ['#2b0057', '#100020']];
    case 'toon': case 'route66': return [['#29b6f6', '#b3e5fc'], ['#8bc34a', '#558b2f']];
    case 'maps': return [['#bcd3f2', '#e8f0fb'], ['#d9cfa8', '#b8ad85']];
    case 'ev': return [['#9cc7f5', '#e3f0ff'], ['#c9d3dc', '#98a5b1']];
    case 'british': case 'gt': return [['#3b6ea5', '#a8c8e8'], ['#6b4a2a', '#3a2614']];
    default: return [['#0b2a4a', '#1a6fa8'], ['#4a2a0b', '#1e1206']];
  }
}

// ---------------- frame ----------------
let TT = 0;
let lastT = performance.now();
function frame(t) {
  requestAnimationFrame(frame);
  if (D.driving && t - lastT < 240) return; // calm while driving
  lastT = t;
  th = theme();
  const boot = D.driving ? 1 : Math.min(1, (t - bootAt) / 1800), sweep = boot < 1 ? Math.sin(boot * Math.PI) : 0;
  const eggK = !D.driving && eggAt && t - eggAt < 4500 ? (t - eggAt) / 4500 : -1;
  (BG[th.id] || BG.ship)(t);
  let target = D.speed == null ? 0 : D.speed; if (eggK >= 0) target = 141.6 * Math.min(1, eggK * 2.2);
  shown += (Math.max(target, sweep * VMAX) - shown) * (D.driving ? 1 : 0.18);
  const top = H * 0.1, dialR = Math.min(W * 0.13, H * 0.2), cy = top + H * 0.04 + dialR;
  TT = t;
  const sx = W * 0.18;
  switch (th.speedo) {
    case 'stone': speedStone(sx, cy, dialR, shown); break;
    case 'tuner': speedTuner(sx, cy, dialR, shown, t); break;
    case 'synth': speedSynth(sx, cy, dialR, shown); break;
    case 'pinball': speedPinball(sx, cy, dialR, shown, t); break;
    case 'toon': speedToon(sx, cy - dialR * 0.12, dialR * 0.9, shown, t); break;
    case 'shield': speedShield(sx, cy, dialR, shown, t); break;
    case 'map': speedMap(sx, cy, dialR, shown); break;
    case 'neon': speedNeon(sx, cy, dialR, shown, eggK); break;
    default: speedAnalog(sx, cy, dialR, shown);
  }
  horizon(W * 0.5, cy, dialR * 0.92, sweep);
  gforce(W * 0.82, cy, dialR * 0.92, sweep);
  header(top, t, boot);
  const rowsTop = H * 0.63;
  readouts(rowsTop, boot);
  if (boot > 0.3) drawClock(W * 0.5, rowsTop + (H * 0.92 - rowsTop) * 0.55, (H * 0.92 - rowsTop) * 0.5, t);
  weather(rowsTop, boot);
  if (!nowPlaying()) { if (D.driving) text('DRIVE VIEW · eyes on the road', W / 2, H * 0.97, H * 0.03, th.muted); else if (th.id === 'ship') scanner(t); }
  if (eggK >= 0) egg(eggK);
  if (t - themeToastAt < 1500) text(th.name, W / 2, H * 0.5, H * 0.09, th.face === 'flat' || th.face === 'map' || th.face === 'toon' ? th.ink : th.accent, 'center', true);
}
requestAnimationFrame(frame);

// ---------------- touch ----------------
const taps = [];
cv.addEventListener('click', e => {
  if (D.driving) return;
  const px = e.clientX * devicePixelRatio, py = e.clientY * devicePixelRatio;
  if (chip && px >= chip.x && px <= chip.x + chip.w && py >= chip.y - 20 && py <= chip.y + chip.h + 20) {
    const i = THEMES.findIndex(t => t.id === D.theme), n = THEMES[(i + 1) % THEMES.length];
    D.theme = n.id; themeToastAt = performance.now(); bootAt = themeToastAt; bridge('setTheme', n.id); return;
  }
  const now = performance.now(); taps.push(now); while (taps.length && now - taps[0] > 1200) taps.shift();
  if (taps.length >= 3 && D.theme === 'ship') { taps.length = 0; eggAt = now; }
});
window.COCKPIT_THEMES = THEMES.map(t => t.id);
