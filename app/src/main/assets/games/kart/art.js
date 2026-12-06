// Layby Grand Prix: everything you see is drawn here in code (drivers, karts, roadside objects, icons). No image files.
'use strict';
// sp = top speed, ac = acceleration, hd = handling (1..5, always 10 in total)
const CHARS = [
  { id: 'rocco', name: 'Rocco', kind: 'fox', kart: 'kart', c1: '#e4372e', c2: '#ffd23f', skin: '#f08a2c', helm: '#e4372e', sp: 3, ac: 4, hd: 3 },
  { id: 'nonna', name: 'Nonna Turbo', kind: 'granny', kart: 'hotrod', c1: '#9b6bd6', c2: '#ffe9a8', skin: '#f1c9a5', helm: '#d9d9e6', sp: 2, ac: 5, hd: 3 },
  { id: 'bolt', name: 'Bolt-9', kind: 'robot', kart: 'formula', c1: '#3f7de0', c2: '#e8eef7', skin: '#b9c4d1', helm: '#8fa0b3', sp: 5, ac: 2, hd: 3 },
  { id: 'gull', name: 'Captain Gull', kind: 'gull', kart: 'boat', c1: '#f4f4f4', c2: '#1e3a6e', skin: '#ffffff', helm: '#1e3a6e', sp: 3, ac: 2, hd: 5 },
  { id: 'mila', name: 'Mila', kind: 'cat', kart: 'kart', c1: '#18b7a6', c2: '#ff6fa8', skin: '#9aa0ad', helm: '#ff6fa8', sp: 3, ac: 3, hd: 4 },
  { id: 'bruno', name: 'Bruno', kind: 'dog', kart: 'buggy', c1: '#6b7a3a', c2: '#ff8c2e', skin: '#d6a46a', helm: '#4f5a2a', sp: 5, ac: 3, hd: 2 },
  { id: 'zuzu', name: 'Zuzu', kind: 'alien', kart: 'bubble', c1: '#7be04a', c2: '#7a3fe0', skin: '#8fe86a', helm: '#7a3fe0', sp: 2, ac: 4, hd: 4 },
  { id: 'duke', name: 'Duke Espresso', kind: 'gent', kart: 'formula', c1: '#22242c', c2: '#d9a441', skin: '#e2b08a', helm: '#22242c', sp: 4, ac: 3, hd: 3 },
];
const ART = { kart: [], kartH: 0, face: {}, spr: {}, icon: {} };
function mk(w, h) { const c = document.createElement('canvas'); c.width = Math.max(2, w | 0); c.height = Math.max(2, h | 0); return c; }
function rr(g, x, y, w, h, r, c) { g.fillStyle = c; g.beginPath(); g.roundRect(x, y, w, h, r); g.fill(); }
function el(g, x, y, rx, ry, c) { g.fillStyle = c; g.beginPath(); g.ellipse(x, y, Math.abs(rx), Math.abs(ry), 0, 0, 6.2832); g.fill(); }
function po(g, c, p) { g.fillStyle = c; g.beginPath(); g.moveTo(p[0], p[1]); for (let i = 2; i < p.length; i += 2) g.lineTo(p[i], p[i + 1]); g.closePath(); g.fill(); }

// ---- a driver's head. front = portrait for the menus, otherwise seen from behind in the kart
function drawHead(g, ch, x, y, r, front) {
  const k = ch.kind, sk = ch.skin, hm = ch.helm, dark = '#1b1d24';
  g.save(); g.translate(x, y);
  if (k === 'fox' || k === 'cat' || k === 'dog') { // ears
    const ec = k === 'dog' ? '#8a5a2e' : sk;
    if (k === 'dog') { el(g, -r * 0.95, -r * 0.2, r * 0.3, r * 0.55, ec); el(g, r * 0.95, -r * 0.2, r * 0.3, r * 0.55, ec); }
    else { po(g, ec, [-r * 0.95, -r * 0.35, -r * 0.75, -r * 1.45, -r * 0.2, -r * 0.85]); po(g, ec, [r * 0.95, -r * 0.35, r * 0.75, -r * 1.45, r * 0.2, -r * 0.85]);
      if (front) { po(g, '#ffd9c2', [-r * 0.8, -r * 0.6, -r * 0.7, -r * 1.2, -r * 0.4, -r * 0.85]); po(g, '#ffd9c2', [r * 0.8, -r * 0.6, r * 0.7, -r * 1.2, r * 0.4, -r * 0.85]); } }
  }
  if (k === 'alien') { g.strokeStyle = sk; g.lineWidth = r * 0.12; g.beginPath(); g.moveTo(-r * 0.4, -r * 0.8); g.lineTo(-r * 0.7, -r * 1.5); g.moveTo(r * 0.4, -r * 0.8); g.lineTo(r * 0.7, -r * 1.5); g.stroke(); el(g, -r * 0.7, -r * 1.5, r * 0.16, r * 0.16, '#ffe14a'); el(g, r * 0.7, -r * 1.5, r * 0.16, r * 0.16, '#ffe14a'); }
  if (k === 'robot') { g.fillStyle = '#6b7885'; g.fillRect(-r * 0.06, -r * 1.5, r * 0.12, r * 0.6); el(g, 0, -r * 1.5, r * 0.16, r * 0.16, '#ff4d4d'); rr(g, -r, -r * 0.95, r * 2, r * 1.9, r * 0.35, front ? sk : hm); }
  else if (k === 'alien') el(g, 0, 0, r * 1.02, r * 0.95, sk);
  else el(g, 0, 0, r, r, front ? sk : hm);
  if (!front) { // back of the helmet
    if (k !== 'robot' && k !== 'alien') { g.fillStyle = ch.c2; g.fillRect(-r * 0.14, -r * 0.98, r * 0.28, r * 1.9); }
    if (k === 'granny') { el(g, 0, -r * 0.95, r * 0.42, r * 0.36, '#f0f0f5'); g.fillStyle = ch.c2; g.fillRect(-r * 1.02, -r * 0.1, r * 2.04, r * 0.22); }
    if (k === 'gull') { rr(g, -r * 1.05, -r * 1.02, r * 2.1, r * 0.5, r * 0.2, '#ffffff'); g.fillStyle = '#d9a441'; g.fillRect(-r * 1.05, -r * 0.6, r * 2.1, r * 0.14); }
    if (k === 'gent') { rr(g, -r * 0.8, -r * 1.75, r * 1.6, r * 1.0, r * 0.12, dark); rr(g, -r * 1.2, -r * 0.88, r * 2.4, r * 0.24, r * 0.1, dark); g.fillStyle = ch.c2; g.fillRect(-r * 0.8, -r * 1.05, r * 1.6, r * 0.16); }
    if (k === 'robot') { g.fillStyle = '#5c6a78'; g.fillRect(-r * 0.6, -r * 0.2, r * 1.2, r * 0.12); g.fillRect(-r * 0.6, r * 0.15, r * 1.2, r * 0.12); }
    if (k === 'alien') { el(g, 0, -r * 0.1, r * 0.5, r * 0.3, '#7fd85c'); }
    g.restore(); return;
  }
  // faces
  if (k === 'fox') { po(g, '#fff4e6', [-r * 0.7, r * 0.05, 0, r * 1.05, r * 0.7, r * 0.05, 0, -r * 0.1]); el(g, 0, r * 0.62, r * 0.16, r * 0.12, dark); }
  if (k === 'cat') { el(g, -r * 0.25, r * 0.45, r * 0.3, r * 0.24, '#e9ebf0'); el(g, r * 0.25, r * 0.45, r * 0.3, r * 0.24, '#e9ebf0'); po(g, '#ff8fb5', [-r * 0.1, r * 0.28, r * 0.1, r * 0.28, 0, r * 0.42]);
    g.strokeStyle = '#fff'; g.lineWidth = r * 0.04; g.beginPath(); for (const s of [-1, 1]) { g.moveTo(s * r * 0.4, r * 0.45); g.lineTo(s * r * 1.1, r * 0.35); g.moveTo(s * r * 0.4, r * 0.55); g.lineTo(s * r * 1.1, r * 0.62); } g.stroke(); }
  if (k === 'dog') { el(g, 0, r * 0.5, r * 0.62, r * 0.45, '#f1d7b0'); el(g, 0, r * 0.3, r * 0.2, r * 0.14, dark); g.fillStyle = dark; g.fillRect(-r * 0.3, r * 0.62, r * 0.6, r * 0.06); po(g, '#fff', [-r * 0.32, r * 0.66, -r * 0.2, r * 0.66, -r * 0.26, r * 0.84]); po(g, '#fff', [r * 0.32, r * 0.66, r * 0.2, r * 0.66, r * 0.26, r * 0.84]); }
  if (k === 'granny') { el(g, 0, -r * 0.95, r * 0.4, r * 0.33, '#f0f0f5'); g.fillStyle = '#f0f0f5'; g.beginPath(); g.arc(0, -r * 0.1, r * 1.02, Math.PI * 1.08, Math.PI * 1.92); g.fill();
    g.strokeStyle = '#7a4fd0'; g.lineWidth = r * 0.09; g.beginPath(); g.arc(-r * 0.38, -r * 0.05, r * 0.28, 0, 6.3); g.moveTo(r * 0.66, -r * 0.05); g.arc(r * 0.38, -r * 0.05, r * 0.28, 0, 6.3); g.moveTo(-r * 0.1, -r * 0.05); g.lineTo(r * 0.1, -r * 0.05); g.stroke();
    g.strokeStyle = '#c0504d'; g.lineWidth = r * 0.08; g.beginPath(); g.arc(0, r * 0.35, r * 0.3, 0.2, Math.PI - 0.2); g.stroke(); el(g, -r * 0.62, r * 0.3, r * 0.14, r * 0.1, '#f5a3a3'); el(g, r * 0.62, r * 0.3, r * 0.14, r * 0.1, '#f5a3a3'); }
  if (k === 'robot') { rr(g, -r * 0.75, -r * 0.5, r * 1.5, r * 0.7, r * 0.15, '#1d2633'); el(g, -r * 0.35, -r * 0.15, r * 0.2, r * 0.2, '#5ff2ff'); el(g, r * 0.35, -r * 0.15, r * 0.2, r * 0.2, '#5ff2ff');
    g.fillStyle = '#1d2633'; for (let i = -2; i <= 2; i++) g.fillRect(i * r * 0.2 - r * 0.06, r * 0.45, r * 0.12, r * 0.25); }
  if (k === 'gull') { rr(g, -r * 1.05, -r * 1.05, r * 2.1, r * 0.55, r * 0.2, '#ffffff'); rr(g, -r * 1.2, -r * 0.6, r * 2.4, r * 0.2, r * 0.08, '#1e3a6e'); el(g, 0, -r * 0.82, r * 0.16, r * 0.16, '#d9a441');
    po(g, '#ffb52e', [-r * 0.28, r * 0.15, r * 0.28, r * 0.15, 0, r * 0.95]); po(g, '#e8961a', [-r * 0.28, r * 0.15, r * 0.28, r * 0.15, 0, r * 0.4]); }
  if (k === 'alien') { g.fillStyle = dark; g.beginPath(); g.ellipse(-r * 0.4, -r * 0.1, r * 0.3, r * 0.42, 0.35, 0, 6.3); g.fill(); g.beginPath(); g.ellipse(r * 0.4, -r * 0.1, r * 0.3, r * 0.42, -0.35, 0, 6.3); g.fill();
    el(g, -r * 0.46, -r * 0.24, r * 0.08, r * 0.1, '#fff'); el(g, r * 0.34, -r * 0.24, r * 0.08, r * 0.1, '#fff'); g.strokeStyle = dark; g.lineWidth = r * 0.07; g.beginPath(); g.arc(0, r * 0.4, r * 0.25, 0.3, Math.PI - 0.3); g.stroke(); }
  if (k === 'gent') { rr(g, -r * 0.8, -r * 1.8, r * 1.6, r * 1.0, r * 0.12, dark); rr(g, -r * 1.2, -r * 0.92, r * 2.4, r * 0.26, r * 0.1, dark); g.fillStyle = ch.c2; g.fillRect(-r * 0.8, -r * 1.1, r * 1.6, r * 0.18);
    g.fillStyle = '#3a2416'; g.beginPath(); g.ellipse(-r * 0.3, r * 0.42, r * 0.36, r * 0.14, -0.25, 0, 6.3); g.fill(); g.beginPath(); g.ellipse(r * 0.3, r * 0.42, r * 0.36, r * 0.14, 0.25, 0, 6.3); g.fill();
    g.strokeStyle = ch.c2; g.lineWidth = r * 0.07; g.beginPath(); g.arc(r * 0.38, -r * 0.1, r * 0.27, 0, 6.3); g.stroke(); el(g, 0, r * 0.2, r * 0.12, r * 0.14, '#cf9670'); }
  if (k !== 'robot' && k !== 'alien' && k !== 'granny') { // eyes
    const ey = k === 'gent' ? -r * 0.1 : -r * 0.15;
    for (const s of [-1, 1]) { el(g, s * r * 0.38, ey, r * 0.2, r * 0.23, '#fff'); el(g, s * r * 0.38 + r * 0.03, ey + r * 0.03, r * 0.1, r * 0.13, dark); }
  } else if (k === 'granny') for (const s of [-1, 1]) el(g, s * r * 0.38, -r * 0.05, r * 0.09, r * 0.11, dark);
  if (k === 'fox' || k === 'cat' || k === 'dog') { // open-face helmet
    g.fillStyle = hm; g.beginPath(); g.arc(0, -r * 0.05, r * 1.04, Math.PI * 1.12, Math.PI * 1.88); g.closePath(); g.fill(); g.fillStyle = ch.c2; g.fillRect(-r * 0.12, -r * 1.08, r * 0.24, r * 0.6);
  }
  g.restore();
}

// ---- a kart seen from behind. u = 1% of the width, origin at the bottom centre, steer -1..1
function drawKart(g, ch, w, steer) {
  const u = w / 100, t = ch.kart, tyre = '#1b1d24', st = steer * u;
  g.save(); g.translate(w / 2, w * 0.86);
  // front wheels (further away), nudged by the steering
  for (const s of [-1, 1]) rr(g, s * 37 * u - 6 * u + st * 7, -40 * u, 12 * u, 15 * u, 3 * u, tyre);
  po(g, '#3a3d47', [-34 * u + st * 6, -32 * u, 34 * u + st * 6, -32 * u, 26 * u, -26 * u, -26 * u, -26 * u]);
  // body
  const bx = -st * 1.5;
  if (t === 'boat') { po(g, ch.c1, [bx - 30 * u, -36 * u, bx + 30 * u, -36 * u, bx + 26 * u, -8 * u, bx - 26 * u, -8 * u]); g.fillStyle = ch.c2; g.fillRect(bx - 29 * u, -30 * u, 58 * u, 5 * u); g.fillStyle = '#c0392b'; g.fillRect(bx - 27 * u, -13 * u, 54 * u, 5 * u); el(g, bx, -20 * u, 5 * u, 5 * u, ch.c2); el(g, bx, -20 * u, 3 * u, 3 * u, ch.c1); }
  else if (t === 'bubble') { rr(g, bx - 28 * u, -34 * u, 56 * u, 28 * u, 14 * u, ch.c1); el(g, bx - 16 * u, -18 * u, 5 * u, 5 * u, '#fff36b'); el(g, bx + 16 * u, -18 * u, 5 * u, 5 * u, '#fff36b'); g.fillStyle = ch.c2; g.fillRect(bx - 26 * u, -27 * u, 52 * u, 3 * u); }
  else if (t === 'buggy') { rr(g, bx - 30 * u, -38 * u, 60 * u, 32 * u, 5 * u, ch.c1); g.fillStyle = ch.c2; g.fillRect(bx - 30 * u, -24 * u, 60 * u, 4 * u); rr(g, bx - 12 * u, -18 * u, 24 * u, 9 * u, 2 * u, '#2a2d35'); }
  else if (t === 'hotrod') { rr(g, bx - 24 * u, -36 * u, 48 * u, 30 * u, 8 * u, ch.c1); g.fillStyle = ch.c2; po(g, ch.c2, [bx - 24 * u, -14 * u, bx - 10 * u, -22 * u, bx - 16 * u, -14 * u, bx - 2 * u, -20 * u, bx - 8 * u, -14 * u]);
    for (const s of [-1, 1]) { rr(g, bx + s * 27 * u - 3 * u, -34 * u, 6 * u, 20 * u, 3 * u, '#c9ced6'); el(g, bx + s * 27 * u, -14 * u, 3.4 * u, 3.4 * u, '#2a2d35'); } }
  else { rr(g, bx - 25 * u, -35 * u, 50 * u, 29 * u, 7 * u, ch.c1); g.fillStyle = ch.c2; g.fillRect(bx - 4 * u, -35 * u, 8 * u, 29 * u); }
  if (t === 'kart' || t === 'formula') { rr(g, bx - 9 * u, -17 * u, 18 * u, 9 * u, 2 * u, '#fff'); el(g, bx - 15 * u, -11 * u, 3 * u, 3 * u, '#2a2d35'); el(g, bx + 15 * u, -11 * u, 3 * u, 3 * u, '#2a2d35'); }
  rr(g, bx - 22 * u, -9 * u, 44 * u, 5 * u, 2 * u, '#2a2d35'); // bumper
  // rear wheels
  for (const s of [-1, 1]) { const wx = s * 38 * u - 11 * u; rr(g, wx - 0.8 * u, -27.8 * u, 23.6 * u, 28.6 * u, 6.6 * u, '#0c0d12'); rr(g, wx, -27 * u, 22 * u, 27 * u, 6 * u, '#2a2d37'); g.fillStyle = '#444856'; for (let i = 0; i < 3; i++) g.fillRect(wx + 3 * u, -22 * u + i * 8 * u, 16 * u, 2 * u); }
  if (t === 'buggy') for (const s of [-1, 1]) rr(g, s * 38 * u - 12 * u, -31 * u, 24 * u, 6 * u, 3 * u, ch.c1);
  // seat and driver
  rr(g, bx - 14 * u, -52 * u, 28 * u, 22 * u, 6 * u, '#2a2d35');
  rr(g, bx - 17 * u, -50 * u, 34 * u, 18 * u, 8 * u, ch.kind === 'robot' ? '#9aa8b8' : ch.c2 === '#f4f4f4' ? ch.c1 : ch.c2);
  if (t === 'buggy') { g.strokeStyle = '#2a2d35'; g.lineWidth = 3 * u; g.beginPath(); g.moveTo(bx - 26 * u, -34 * u); g.lineTo(bx - 20 * u, -74 * u); g.lineTo(bx + 20 * u, -74 * u); g.lineTo(bx + 26 * u, -34 * u); g.stroke(); }
  g.save(); g.translate(bx + st * 3, -62 * u); g.rotate(steer * 0.16); drawHead(g, ch, 0, 0, 12.5 * u, false); g.restore();
  if (t === 'bubble') { g.fillStyle = 'rgba(190,240,255,0.28)'; g.strokeStyle = 'rgba(255,255,255,0.7)'; g.lineWidth = 1.5 * u; g.beginPath(); g.arc(bx, -48 * u, 25 * u, Math.PI, 0); g.closePath(); g.fill(); g.stroke(); }
  if (t === 'formula') { rr(g, bx - 34 * u, -50 * u, 68 * u, 8 * u, 2 * u, ch.c1); g.fillStyle = ch.c2; g.fillRect(bx - 34 * u, -45 * u, 68 * u, 2.4 * u); for (const s of [-1, 1]) rr(g, bx + s * 34 * u - 2.5 * u, -54 * u, 5 * u, 16 * u, 2 * u, ch.c2); g.fillStyle = '#2a2d35'; g.fillRect(bx - 2 * u, -42 * u, 4 * u, 8 * u); }
  if (t === 'boat') { g.fillStyle = '#8a6a3a'; g.fillRect(bx + 20 * u, -78 * u, 2 * u, 44 * u); po(g, '#e4372e', [bx + 22 * u, -78 * u, bx + 38 * u, -73 * u, bx + 22 * u, -68 * u]); }
  g.restore();
}
const KFR = 5; // steering frames per kart
function buildKarts(px) {
  ART.kartPx = px; ART.kartH = Math.round(px * 0.9); ART.kart = [];
  for (const ch of CHARS) { const fr = []; for (let f = 0; f < KFR; f++) { const c = mk(px, ART.kartH); drawKart(c.getContext('2d'), ch, px, (f - 2) / 2); fr.push(c); } ART.kart.push(fr); }
  ART.facePx = Math.round(px * 0.8); ART.face = CHARS.map(ch => { const s = ART.facePx, c = mk(s, s); drawHead(c.getContext('2d'), ch, s / 2, s * 0.62, s * 0.27, true); return c; });
}

// ---- roadside objects: [world width, height/width, painter]
const SPR = {
  palm: [1500, 1.7, (g, w, h) => { g.strokeStyle = '#7a5a36'; g.lineWidth = w * 0.07; g.lineCap = 'round'; g.beginPath(); g.moveTo(w * 0.5, h); g.quadraticCurveTo(w * 0.42, h * 0.6, w * 0.52, h * 0.3); g.stroke();
    g.lineWidth = w * 0.06; for (let i = 0; i < 7; i++) { const a = -2.9 + i * 0.47, c = i % 2 ? '#2f9e44' : '#237a36'; g.strokeStyle = c; g.beginPath(); g.moveTo(w * 0.52, h * 0.3); g.quadraticCurveTo(w * 0.52 + Math.cos(a) * w * 0.35, h * 0.3 + Math.sin(a) * w * 0.4 - h * 0.08, w * 0.52 + Math.cos(a) * w * 0.48, h * 0.3 + Math.sin(a) * w * 0.22 + h * 0.07); g.stroke(); } }],
  tree: [2400, 1.15, (g, w, h, v) => { g.fillStyle = '#6b4a2a'; g.fillRect(w * 0.45, h * 0.55, w * 0.1, h * 0.45); const c = ['#2f8f3a', '#267a32', '#3a9a3f', '#2b8436'][v % 4];
    el(g, w * 0.5, h * 0.36, w * 0.4, h * 0.3, c); el(g, w * 0.3, h * 0.45, w * 0.26, h * 0.2, c); el(g, w * 0.7, h * 0.45, w * 0.26, h * 0.2, c); el(g, w * 0.42, h * 0.26, w * 0.2, h * 0.14, 'rgba(255,255,255,0.12)'); }],
  pine: [1500, 2, (g, w, h, v) => { g.fillStyle = '#5a3d22'; g.fillRect(w * 0.44, h * 0.8, w * 0.12, h * 0.2); const c = ['#1f5e33', '#1a5430', '#246b3a', '#17502b'][v % 4];
    for (let i = 0; i < 4; i++) po(g, c, [w * 0.5, h * (0.02 + i * 0.18), w * (0.88 + i * 0.04), h * (0.36 + i * 0.18), w * (0.12 - i * 0.04), h * (0.36 + i * 0.18)]); po(g, 'rgba(255,255,255,0.1)', [w * 0.5, h * 0.02, w * 0.62, h * 0.2, w * 0.5, h * 0.17]); }],
  bush: [900, 0.6, (g, w, h, v) => { const c = v % 3 ? '#2f8f3a' : '#3fa34a'; el(g, w * 0.3, h * 0.65, w * 0.3, h * 0.35, c); el(g, w * 0.65, h * 0.6, w * 0.34, h * 0.4, c); if (v % 2) for (let i = 0; i < 5; i++) el(g, w * (0.2 + i * 0.15), h * (0.45 + (i % 2) * 0.2), w * 0.04, w * 0.04, ['#ff6fa8', '#ffd23f'][i % 2]); }],
  rock: [1300, 0.7, (g, w, h, v) => { po(g, v % 2 ? '#8a7a66' : '#7b7f86', [0, h, w * 0.15, h * 0.4, w * 0.45, h * 0.05, w * 0.8, h * 0.3, w, h]); po(g, 'rgba(255,255,255,0.14)', [w * 0.15, h * 0.4, w * 0.45, h * 0.05, w * 0.5, h * 0.5]); }],
  dune: [5200, 0.3, (g, w, h) => { g.fillStyle = '#7d6a45'; g.beginPath(); g.moveTo(0, h); g.quadraticCurveTo(w * 0.3, -h * 0.3, w * 0.6, h * 0.5); g.quadraticCurveTo(w * 0.8, h * 0.1, w, h); g.fill(); g.fillStyle = 'rgba(0,0,0,0.18)'; g.beginPath(); g.moveTo(w * 0.33, h * 0.2); g.quadraticCurveTo(w * 0.5, h * 0.3, w * 0.6, h * 0.5); g.lineTo(w * 0.45, h); g.lineTo(w * 0.3, h); g.fill(); }],
  stand: [5200, 0.5, (g, w, h, v) => { g.fillStyle = '#4a4f5c'; g.fillRect(w * 0.03, h * 0.12, w * 0.03, h * 0.88); g.fillRect(w * 0.94, h * 0.12, w * 0.03, h * 0.88); rr(g, 0, 0, w, h * 0.14, h * 0.04, ['#e4372e', '#2d6fd6', '#18b7a6', '#d9a441'][v % 4]);
    po(g, '#c9ced6', [w * 0.03, h * 0.3, w * 0.97, h * 0.3, w * 0.97, h, w * 0.03, h]); const cols = ['#e4372e', '#ffd23f', '#3f7de0', '#f4f4f4', '#18b7a6', '#ff8c2e', '#9b6bd6'];
    let s = v * 7 + 3; for (let r = 0; r < 5; r++) for (let c = 0; c < 30; c++) { s = (s * 31 + 7) % 97; el(g, w * (0.06 + c * 0.03), h * (0.38 + r * 0.115), w * 0.011, w * 0.011, cols[s % 7]); } g.fillStyle = '#8f96a3'; g.fillRect(w * 0.03, h * 0.9, w * 0.94, h * 0.1); }],
  flag: [520, 2.6, (g, w, h, v) => { g.fillStyle = '#d7dbe2'; g.fillRect(w * 0.08, 0, w * 0.08, h); const c = ['#e4372e', '#ffd23f', '#3f7de0', '#18b7a6', '#f4f4f4', '#ff8c2e'][v % 6]; g.fillStyle = c; g.beginPath(); g.moveTo(w * 0.16, h * 0.02); g.quadraticCurveTo(w * 0.6, h * 0.08, w, h * 0.03); g.lineTo(w * 0.95, h * 0.22); g.quadraticCurveTo(w * 0.55, h * 0.27, w * 0.16, h * 0.22); g.fill(); }],
  lampst: [520, 3.2, (g, w, h) => { g.fillStyle = '#2f3440'; g.fillRect(w * 0.46, h * 0.08, w * 0.08, h * 0.92); g.fillRect(w * 0.15, h * 0.08, w * 0.7, h * 0.015); el(g, w * 0.18, h * 0.105, w * 0.15, w * 0.15, '#fff6d6'); el(g, w * 0.82, h * 0.105, w * 0.15, w * 0.15, '#fff6d6'); el(g, w * 0.5, h * 0.34, w * 0.3, w * 0.22, '#2f9e44'); for (let i = 0; i < 5; i++) el(g, w * (0.26 + i * 0.12), h * 0.33 + (i % 2) * w * 0.1, w * 0.07, w * 0.07, ['#ff6fa8', '#e4372e', '#ffd23f'][i % 3]); }],
  board: [2700, 0.75, (g, w, h, v) => { const B = [['LAYBY', '#1f6feb', '#fff'], ['GELATO', '#ff6fa8', '#fff'], ['PIT CAFE', '#22242c', '#ffd23f'], ['RIVIERA FM', '#18b7a6', '#fff'], ['GRAND PRIX', '#e4372e', '#fff'], ['LAYBY', '#ffd23f', '#22242c'], ['TYRES & CO', '#3a3d47', '#fff'], ['SUNNY OIL', '#ff8c2e', '#22242c']][v % 8];
    g.fillStyle = '#4a4f5c'; g.fillRect(w * 0.14, h * 0.6, w * 0.05, h * 0.4); g.fillRect(w * 0.81, h * 0.6, w * 0.05, h * 0.4); rr(g, 0, 0, w, h * 0.66, h * 0.06, '#e9edf2'); rr(g, w * 0.025, h * 0.04, w * 0.95, h * 0.58, h * 0.04, B[1]);
    g.fillStyle = B[2]; g.font = `italic 900 ${h * 0.3}px system-ui, sans-serif`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText(B[0], w / 2, h * 0.35, w * 0.86); }],
  casino: [10500, 0.6, (g, w, h) => { const st = '#f3e6cf', sh = '#dcc9a8', rf = '#7fb8a8';
    g.fillStyle = st; g.fillRect(w * 0.05, h * 0.42, w * 0.9, h * 0.58); g.fillRect(w * 0.36, h * 0.3, w * 0.28, h * 0.7);
    for (const x of [0.14, 0.86]) { g.fillStyle = st; g.fillRect(w * (x - 0.06), h * 0.2, w * 0.12, h * 0.8); g.fillStyle = rf; g.beginPath(); g.ellipse(w * x, h * 0.2, w * 0.062, h * 0.13, 0, Math.PI, 0); g.fill(); g.fillRect(w * (x - 0.004), h * 0.02, w * 0.008, h * 0.08); el(g, w * x, h * 0.3, w * 0.022, w * 0.022, '#fff7e0'); }
    g.fillStyle = rf; g.beginPath(); g.ellipse(w * 0.5, h * 0.3, w * 0.12, h * 0.2, 0, Math.PI, 0); g.fill(); g.fillRect(w * 0.497, h * 0.03, w * 0.006, h * 0.1); el(g, w * 0.5, h * 0.03, w * 0.008, w * 0.008, '#d9a441');
    g.fillStyle = sh; g.fillRect(w * 0.05, h * 0.42, w * 0.9, h * 0.035); g.fillRect(w * 0.05, h * 0.7, w * 0.9, h * 0.02);
    for (let i = 0; i < 13; i++) { const x = w * (0.2 + i * 0.05); if (i >= 4 && i <= 8) continue; rr(g, x - w * 0.012, h * 0.5, w * 0.024, h * 0.16, w * 0.012, '#6d5a44'); rr(g, x - w * 0.012, h * 0.76, w * 0.024, h * 0.2, w * 0.012, '#6d5a44'); }
    for (let i = 0; i < 3; i++) { const x = w * (0.42 + i * 0.08); rr(g, x - w * 0.025, h * 0.62, w * 0.05, h * 0.38, w * 0.025, '#5a4632'); rr(g, x - w * 0.02, h * 0.4, w * 0.04, h * 0.14, w * 0.02, '#6d5a44'); }
    g.fillStyle = '#b3262b'; g.fillRect(w * 0.38, h * 0.57, w * 0.24, h * 0.04); g.fillStyle = '#d9a441'; g.font = `900 ${h * 0.055}px system-ui`; g.textAlign = 'center'; g.fillText('PALAZZO FORTUNA', w * 0.5, h * 0.375); }],
  fountain: [2000, 0.8, (g, w, h) => { el(g, w * 0.5, h * 0.86, w * 0.5, h * 0.14, '#d9cdb6'); el(g, w * 0.5, h * 0.82, w * 0.44, h * 0.1, '#5ab4e6'); g.fillStyle = '#d9cdb6'; g.fillRect(w * 0.46, h * 0.45, w * 0.08, h * 0.4); el(g, w * 0.5, h * 0.46, w * 0.2, h * 0.05, '#d9cdb6');
    g.strokeStyle = 'rgba(210,240,255,0.9)'; g.lineWidth = w * 0.025; for (const s of [-1, 1]) { g.beginPath(); g.moveTo(w * 0.5, h * 0.42); g.quadraticCurveTo(w * (0.5 + s * 0.2), -h * 0.1, w * (0.5 + s * 0.32), h * 0.8); g.stroke(); } g.beginPath(); g.moveTo(w * 0.5, h * 0.42); g.lineTo(w * 0.5, h * 0.05); g.stroke(); }],
  hotel: [5200, 1.5, (g, w, h, v) => { const c = ['#f6e2c8', '#f3d3b8', '#efe6d6'][v % 3]; rr(g, 0, h * 0.06, w, h, w * 0.02, c); g.fillStyle = '#c96a4a'; g.fillRect(0, h * 0.04, w, h * 0.04);
    for (let r = 0; r < 9; r++) for (let q = 0; q < 6; q++) { rr(g, w * (0.07 + q * 0.15), h * (0.13 + r * 0.095), w * 0.09, h * 0.055, w * 0.01, '#5d7fa3'); g.fillStyle = '#fff'; g.fillRect(w * (0.06 + q * 0.15), h * (0.187 + r * 0.095), w * 0.11, h * 0.008); } }],
  yacht: [3800, 0.8, (g, w, h, v) => { const c = ['#ffffff', '#f4f4f4', '#1e3a6e', '#ffffff'][v % 4]; po(g, c, [0, h * 0.7, w, h * 0.62, w * 0.9, h * 0.92, w * 0.08, h * 0.92]); g.fillStyle = '#1e3a6e'; g.fillRect(w * 0.06, h * 0.86, w * 0.86, h * 0.06);
    rr(g, w * 0.2, h * 0.5, w * 0.5, h * 0.18, h * 0.03, '#fff'); rr(g, w * 0.28, h * 0.36, w * 0.3, h * 0.15, h * 0.03, '#fff'); g.fillStyle = '#35506e'; g.fillRect(w * 0.23, h * 0.55, w * 0.44, h * 0.06); g.fillRect(w * 0.31, h * 0.4, w * 0.24, h * 0.05);
    if (v % 2) { g.fillStyle = '#8a8f99'; g.fillRect(w * 0.44, 0, w * 0.012, h * 0.4); po(g, ['#e4372e', '#ffd23f'][v % 4 >> 1], [w * 0.452, 0, w * 0.56, h * 0.04, w * 0.452, h * 0.08]); } g.fillStyle = 'rgba(255,255,255,0.5)'; g.fillRect(0, h * 0.94, w, h * 0.03); }],
  villa: [6500, 0.55, (g, w, h) => { g.fillStyle = '#f1dcb5'; g.fillRect(w * 0.05, h * 0.35, w * 0.9, h * 0.65); g.fillRect(w * 0.38, h * 0.18, w * 0.24, h * 0.3); po(g, '#b5553a', [0, h * 0.37, w * 0.5, h * 0.2, w, h * 0.37]); po(g, '#b5553a', [w * 0.34, h * 0.2, w * 0.5, 0, w * 0.66, h * 0.2]);
    for (let i = 0; i < 9; i++) rr(g, w * (0.1 + i * 0.092), h * 0.55, w * 0.045, h * 0.3, w * 0.02, '#5a4632'); }],
  hangar: [5200, 0.5, (g, w, h, v) => { g.fillStyle = ['#8d98a6', '#7f8b7a', '#a39a86'][v % 3]; g.beginPath(); g.ellipse(w * 0.5, h, w * 0.5, h, 0, Math.PI, 0); g.fill(); g.fillStyle = '#3d444f'; g.beginPath(); g.ellipse(w * 0.5, h, w * 0.36, h * 0.72, 0, Math.PI, 0); g.fill();
    g.strokeStyle = 'rgba(255,255,255,0.18)'; g.lineWidth = w * 0.006; for (let i = 1; i < 6; i++) { g.beginPath(); g.ellipse(w * 0.5, h, w * 0.5 * i / 6 + w * 0.2, h, 0, Math.PI, 0); g.stroke(); } }],
  plane: [3200, 0.45, (g, w, h, v) => { const c = ['#e4372e', '#ffd23f', '#3f7de0', '#f4f4f4'][v % 4]; g.fillStyle = '#3a3d47'; g.fillRect(w * 0.3, h * 0.7, w * 0.02, h * 0.25); el(g, w * 0.31, h * 0.92, h * 0.08, h * 0.08, '#1b1d24'); el(g, w * 0.86, h * 0.9, h * 0.05, h * 0.05, '#1b1d24');
    g.fillStyle = c; g.beginPath(); g.ellipse(w * 0.45, h * 0.58, w * 0.4, h * 0.16, -0.04, 0, 6.3); g.fill(); po(g, c, [w * 0.78, h * 0.55, w * 0.97, h * 0.15, w, h * 0.2, w * 0.92, h * 0.62]); rr(g, w * 0.12, h * 0.3, w * 0.5, h * 0.08, h * 0.04, '#f4f4f4'); g.fillStyle = '#3a3d47'; g.fillRect(w * 0.2, h * 0.36, w * 0.012, h * 0.2); g.fillRect(w * 0.5, h * 0.36, w * 0.012, h * 0.2);
    el(g, w * 0.4, h * 0.46, w * 0.05, h * 0.08, '#9cc7e8'); g.fillStyle = '#6b4a2a'; g.fillRect(w * 0.035, h * 0.25, w * 0.015, h * 0.66); }],
  sock: [760, 2.6, (g, w, h) => { g.fillStyle = '#d7dbe2'; g.fillRect(w * 0.06, 0, w * 0.07, h); for (let i = 0; i < 5; i++) po(g, i % 2 ? '#f4f4f4' : '#ff7a1a', [w * (0.13 + i * 0.17), h * (0.02 + i * 0.006), w * (0.3 + i * 0.17), h * (0.026 + i * 0.006), w * (0.3 + i * 0.17), h * (0.13 - i * 0.008), w * (0.13 + i * 0.17), h * (0.14 - i * 0.008)]); }],
  ctower: [1900, 2.6, (g, w, h) => { g.fillStyle = '#c9ced6'; g.fillRect(w * 0.32, h * 0.25, w * 0.36, h * 0.75); po(g, '#3d5873', [w * 0.05, h * 0.12, w * 0.95, h * 0.12, w * 0.8, h * 0.27, w * 0.2, h * 0.27]); rr(g, w * 0.02, h * 0.07, w * 0.96, h * 0.06, w * 0.03, '#e4372e'); g.fillStyle = '#8a8f99'; g.fillRect(w * 0.48, 0, w * 0.04, h * 0.08);
    g.fillStyle = '#e4372e'; for (let i = 0; i < 4; i++) g.fillRect(w * 0.32, h * (0.36 + i * 0.16), w * 0.36, h * 0.05); }],
  tyres: [760, 0.7, (g, w, h, v) => { for (let r = 0; r < 3; r++) for (let c = 0; c < 2; c++) { rr(g, w * (0.04 + c * 0.47), h * (0.04 + r * 0.32), w * 0.46, h * 0.3, h * 0.1, (r + c + v) % 2 ? '#f4f4f4' : '#e4372e'); } }],
  cone: [320, 1.3, (g, w, h) => { po(g, '#ff7a1a', [w * 0.5, 0, w * 0.85, h * 0.88, w * 0.15, h * 0.88]); g.fillStyle = '#fff'; g.fillRect(w * 0.3, h * 0.4, w * 0.4, h * 0.14); g.fillStyle = '#ff7a1a'; g.fillRect(0, h * 0.86, w, h * 0.14); }],
  hay: [1000, 0.6, (g, w, h) => { rr(g, 0, 0, w, h, h * 0.2, '#d9b44a'); g.fillStyle = '#b8932f'; for (let i = 1; i < 5; i++) g.fillRect(w * i / 5, 0, w * 0.015, h); g.fillRect(0, h * 0.45, w, h * 0.06); }],
  cabin: [2600, 0.75, (g, w, h) => { g.fillStyle = '#7a5433'; g.fillRect(w * 0.08, h * 0.45, w * 0.84, h * 0.55); g.fillStyle = '#5f4026'; for (let i = 0; i < 5; i++) g.fillRect(w * 0.08, h * (0.5 + i * 0.1), w * 0.84, h * 0.02); po(g, '#3c2a1c', [0, h * 0.5, w * 0.5, 0, w, h * 0.5]); rr(g, w * 0.42, h * 0.65, w * 0.16, h * 0.35, w * 0.01, '#3c2a1c'); rr(g, w * 0.16, h * 0.62, w * 0.16, h * 0.16, w * 0.01, '#ffe9a8'); rr(g, w * 0.68, h * 0.62, w * 0.16, h * 0.16, w * 0.01, '#ffe9a8'); }],
  mast: [1700, 2.9, (g, w, h) => { const gl = g.createRadialGradient(w * 0.5, h * 0.11, 0, w * 0.5, h * 0.11, w * 0.5); gl.addColorStop(0, 'rgba(255,250,220,0.95)'); gl.addColorStop(0.25, 'rgba(255,244,190,0.45)'); gl.addColorStop(1, 'rgba(255,240,180,0)'); g.fillStyle = gl; g.fillRect(0, 0, w, h * 0.3);
    g.fillStyle = '#5a6070'; g.fillRect(w * 0.48, h * 0.12, w * 0.04, h * 0.88); rr(g, w * 0.3, h * 0.085, w * 0.4, h * 0.05, w * 0.02, '#3a3f4c'); for (let i = 0; i < 4; i++) el(g, w * (0.35 + i * 0.1), h * 0.11, w * 0.035, w * 0.035, '#fffbe6'); }],
  tower: [3200, 3, (g, w, h, v) => { const c = ['#141a3a', '#1b1640', '#10202e'][v % 3], l = ['#5ff2ff', '#ff6fd8', '#ffd23f'][v % 3]; po(g, c, [w * 0.15, h, w * 0.22, h * 0.08, w * 0.5, 0, w * 0.78, h * 0.08, w * 0.85, h]);
    g.fillStyle = l; g.globalAlpha = 0.85; for (let r = 0; r < 22; r++) { let s = (r * 13 + v * 5) % 7; for (let q = 0; q < 5; q++) { s = (s * 5 + 3) % 7; if (s < 4) g.fillRect(w * (0.27 + q * 0.1), h * (0.12 + r * 0.038), w * 0.06, h * 0.014); } } g.globalAlpha = 1; g.fillRect(w * 0.49, -h * 0.0, w * 0.02, h * 0.05); g.fillRect(w * 0.2, h * 0.085, w * 0.6, h * 0.008); }],
  arch: [ROAD * 3.3, 0.36, (g, w, h) => { g.fillStyle = '#3a3f4c'; g.fillRect(w * 0.02, 0, w * 0.035, h); g.fillRect(w * 0.945, 0, w * 0.035, h); rr(g, 0, 0, w, h * 0.3, h * 0.04, '#22242c');
    const s = h * 0.075; for (let r = 0; r < 2; r++) for (let c = 0; c * s < w * 0.96; c++) { g.fillStyle = (r + c) % 2 ? '#f4f4f4' : '#22242c'; g.fillRect(w * 0.02 + c * s, h * 0.06 + r * s, s + 1, s); }
    g.fillStyle = '#ffd23f'; g.font = `italic 900 ${h * 0.085}px system-ui, sans-serif`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText('LAYBY GRAND PRIX', w * 0.5, h * 0.255); }],
};
function sprite(t, v) {
  const key = t + (v & 7), c = ART.spr[key]; if (c) return c;
  const d = SPR[t], pw = Math.max(64, Math.min(640, d[0] / 9 | 0)), cv = mk(pw, pw * d[1]);
  d[2](cv.getContext('2d'), cv.width, cv.height, v & 7); cv.ww = d[0]; cv.ar = d[1];
  // smaller copies, so far-away objects can be drawn without smoothing (much cheaper where the canvas is not on the GPU)
  cv.mips = [cv]; for (let m = 1; m < 5; m++) { const pv = cv.mips[m - 1], c2 = mk(Math.max(2, pv.width >> 1), Math.max(2, pv.height >> 1)), g2 = c2.getContext('2d'); g2.imageSmoothingQuality = 'high'; g2.drawImage(pv, 0, 0, c2.width, c2.height); cv.mips.push(c2); }
  return (ART.spr[key] = cv);
}

// ---- pickups: 1 nitro, 2 oil, 3 shield, 4 firework rocket; 0 = the crate itself
function drawIcon(g, k, s) {
  g.save(); g.translate(s / 2, s / 2); const r = s * 0.42;
  if (k === 0) { g.rotate(0.12); rr(g, -r * 0.85, -r * 0.85, r * 1.7, r * 1.7, r * 0.22, '#ff9f1c'); rr(g, -r * 0.68, -r * 0.68, r * 1.36, r * 1.36, r * 0.14, '#ffd23f'); g.strokeStyle = '#ff9f1c'; g.lineWidth = r * 0.1; g.strokeRect(-r * 0.68, -r * 0.68, r * 1.36, r * 1.36);
    g.fillStyle = '#22242c'; g.font = `italic 900 ${r * 1.2}px system-ui, sans-serif`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText('L', 0, r * 0.06); }
  if (k === 1) { rr(g, -r * 0.38, -r * 0.5, r * 0.76, r * 1.4, r * 0.3, '#2d6fd6'); rr(g, -r * 0.2, -r * 0.85, r * 0.4, r * 0.4, r * 0.08, '#c9ced6'); g.fillStyle = '#fff'; g.fillRect(-r * 0.38, -r * 0.1, r * 0.76, r * 0.36); po(g, '#ff9f1c', [-r * 0.1, -r * 0.05, r * 0.16, -r * 0.05, 0, r * 0.08, r * 0.14, r * 0.08, -r * 0.14, r * 0.3, -r * 0.02, r * 0.12, -r * 0.16, r * 0.12]); }
  if (k === 2) { el(g, 0, r * 0.45, r * 0.95, r * 0.4, '#15161c'); el(g, -r * 0.3, r * 0.36, r * 0.25, r * 0.08, 'rgba(255,255,255,0.25)'); g.fillStyle = '#15161c'; g.beginPath(); g.moveTo(0, -r * 0.9); g.bezierCurveTo(r * 0.6, -r * 0.1, r * 0.45, r * 0.4, 0, r * 0.4); g.bezierCurveTo(-r * 0.45, r * 0.4, -r * 0.6, -r * 0.1, 0, -r * 0.9); g.fill(); el(g, -r * 0.14, r * 0.05, r * 0.08, r * 0.16, 'rgba(255,255,255,0.35)'); }
  if (k === 3) { const gr = g.createRadialGradient(-r * 0.3, -r * 0.3, r * 0.1, 0, 0, r); gr.addColorStop(0, 'rgba(220,250,255,0.95)'); gr.addColorStop(0.6, 'rgba(90,200,255,0.55)'); gr.addColorStop(1, 'rgba(60,140,255,0.85)'); g.fillStyle = gr; g.beginPath(); g.arc(0, 0, r, 0, 6.3); g.fill(); g.strokeStyle = '#e9fbff'; g.lineWidth = r * 0.08; g.stroke(); el(g, -r * 0.35, -r * 0.4, r * 0.2, r * 0.12, 'rgba(255,255,255,0.8)'); }
  if (k === 4) { g.rotate(0.6); rr(g, -r * 0.24, -r * 0.5, r * 0.48, r * 1.1, r * 0.08, '#e4372e'); po(g, '#ffd23f', [-r * 0.3, -r * 0.5, 0, -r * 1.05, r * 0.3, -r * 0.5]); g.fillStyle = '#fff'; g.fillRect(-r * 0.24, -r * 0.2, r * 0.48, r * 0.14); g.fillRect(-r * 0.24, r * 0.1, r * 0.48, r * 0.14); g.fillStyle = '#8a6a3a'; g.fillRect(-r * 0.04, r * 0.6, r * 0.08, r * 0.5); po(g, '#ff9f1c', [-r * 0.2, r * 0.6, r * 0.2, r * 0.6, 0, r * 1.0]); }
  g.restore();
}
function buildIcons() { for (let k = 0; k < 5; k++) { const c = mk(128, 128); drawIcon(c.getContext('2d'), k, 128); ART.icon[k] = c; } }

// ---- the far background: half a turn of sky and skyline, drawn once per circuit and scrolled by heading
function buildPano(def, pw, ph, hy) {
  const c = mk(pw, ph), g = c.getContext('2d'), r = rng(def.seed * 7 + 1);
  const sk = g.createLinearGradient(0, 0, 0, hy); sk.addColorStop(0, def.sky[0]); sk.addColorStop(1, def.sky[1]); g.fillStyle = sk; g.fillRect(0, 0, pw, ph);
  const ridge = (base, amp, col, n, rough) => { g.fillStyle = col; g.beginPath(); g.moveTo(0, ph); const ph0 = r() * 6, ph1 = r() * 6;
    for (let x = 0; x <= pw; x += 4) { const a = x / pw * 6.2832; g.lineTo(x, hy - base - amp * (0.5 + 0.5 * Math.sin(a * n + ph0)) * (0.6 + 0.4 * Math.sin(a * (n * 2 + 1) + ph1)) - rough * Math.abs(Math.sin(a * n * 7 + ph0))); } g.lineTo(pw, ph); g.fill(); };
  if (def.night) { for (let i = 0; i < 220; i++) { g.fillStyle = `rgba(255,255,255,${0.3 + r() * 0.7})`; const s = 1 + r() * 1.6; g.fillRect(r() * pw, r() * hy * 0.9, s, s); } el(g, pw * 0.3, hy * 0.28, hy * 0.09, hy * 0.09, '#f6f1d6'); el(g, pw * 0.3 + hy * 0.035, hy * 0.26, hy * 0.08, hy * 0.08, def.sky[0]); }
  else { el(g, pw * 0.72, hy * 0.3, hy * 0.09, hy * 0.09, 'rgba(255,250,220,0.95)'); el(g, pw * 0.72, hy * 0.3, hy * 0.16, hy * 0.16, 'rgba(255,250,220,0.25)');
    for (let i = 0; i < 9; i++) { const x = r() * pw, y = hy * (0.15 + r() * 0.45), s = hy * (0.05 + r() * 0.06); for (const X of [x, x - pw, x + pw]) { el(g, X, y, s * 2.2, s * 0.6, 'rgba(255,255,255,0.8)'); el(g, X - s, y - s * 0.3, s * 1.1, s * 0.6, 'rgba(255,255,255,0.8)'); el(g, X + s * 0.8, y - s * 0.4, s * 1.2, s * 0.7, 'rgba(255,255,255,0.8)'); } } }
  const f = def.far;
  if (f === 'riviera') { ridge(hy * 0.1, hy * 0.42, '#8fa9bd', 2, hy * 0.02); ridge(hy * 0.02, hy * 0.26, '#7a9a86', 3, hy * 0.015);
    for (let i = 0; i < 90; i++) { const x = r() * pw, w = pw * (0.004 + r() * 0.008), h = hy * (0.03 + r() * 0.12); g.fillStyle = ['#f2d9b8', '#f6c9a4', '#f3e3c9', '#e9b79a', '#fff'][r() * 5 | 0]; g.fillRect(x, hy - h, w, h); g.fillStyle = '#c96a4a'; g.fillRect(x, hy - h, w, 2); } }
  if (f === 'park') { ridge(hy * 0.03, hy * 0.2, '#9db8c9', 2, 0); ridge(0, hy * 0.1, '#3f8a4a', 5, hy * 0.035); ridge(0, hy * 0.05, '#2f7a3c', 9, hy * 0.03); }
  if (f === 'field') { ridge(0, hy * 0.07, '#9fb39c', 3, 0); ridge(0, hy * 0.03, '#6f9460', 7, hy * 0.015); for (let i = 0; i < 12; i++) { const x = r() * pw, w = pw * 0.02; g.fillStyle = '#8d98a6'; g.beginPath(); g.ellipse(x, hy, w, hy * 0.03, 0, Math.PI, 0); g.fill(); } }
  if (f === 'alps') { ridge(hy * 0.12, hy * 0.5, '#a9bccb', 3, hy * 0.05); ridge(hy * 0.05, hy * 0.3, '#5f8573', 4, hy * 0.03); ridge(0, hy * 0.14, '#2b6a3c', 7, hy * 0.05); }
  if (f === 'dunes') { ridge(hy * 0.02, hy * 0.16, '#3d2f55', 3, 0); ridge(0, hy * 0.08, '#57426a', 5, 0);
    for (let i = 0; i < 26; i++) { const x = r() * pw, w = pw * (0.006 + r() * 0.01), h = hy * (0.06 + r() * 0.3); g.fillStyle = '#12173a'; g.fillRect(x, hy - h, w, h); g.fillStyle = ['#5ff2ff', '#ff6fd8', '#ffd23f'][i % 3]; for (let y = 4; y < h - 3; y += 7) if (r() < 0.7) g.fillRect(x + 2, hy - h + y, w - 4, 2); } }
  const hz = g.createLinearGradient(0, hy * 0.75, 0, hy); hz.addColorStop(0, 'rgba(255,255,255,0)'); hz.addColorStop(1, def.haze); g.globalAlpha = 0.55; g.fillStyle = hz; g.fillRect(0, hy * 0.75, pw, hy * 0.25); g.globalAlpha = 1;
  return c;
}
