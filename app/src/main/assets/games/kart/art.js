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
function rr(g, x, y, w, h, r, c) { g.fillStyle = c; g.beginPath(); g.roundRect(x, y, w, h, Math.max(0, r)); g.fill(); }
function rrS(g, x, y, w, h, r, c, s, lw) { g.beginPath(); g.roundRect(x, y, w, h, Math.max(0, r)); if (c) { g.fillStyle = c; g.fill(); } if (s) { g.strokeStyle = s; g.lineWidth = lw || 1; g.stroke(); } }
function el(g, x, y, rx, ry, c) { g.fillStyle = c; g.beginPath(); g.ellipse(x, y, Math.abs(rx), Math.abs(ry), 0, 0, 6.2832); g.fill(); }
function po(g, c, p) { g.fillStyle = c; g.beginPath(); g.moveTo(p[0], p[1]); for (let i = 2; i < p.length; i += 2) g.lineTo(p[i], p[i + 1]); g.closePath(); g.fill(); }
function tint(hex, f) {
  if (!hex || hex[0] !== '#' || hex.length < 7) return hex;
  const v = parseInt(hex.slice(1, 7), 16);
  const c = s => Math.max(0, Math.min(255, Math.round((((v >> s) & 255) * f) + (f > 1 ? (f - 1) * 90 : 0))));
  return `rgb(${c(16)},${c(8)},${c(0)})`;
}
function vGrad(g, y0, y1, c0, c1, c2) {
  const gr = g.createLinearGradient(0, y0, 0, y1);
  gr.addColorStop(0, c0);
  if (c2) { gr.addColorStop(0.5, c1); gr.addColorStop(1, c2); } else gr.addColorStop(1, c1);
  return gr;
}
function hGrad(g, x0, x1, c0, c1, c2) {
  const gr = g.createLinearGradient(x0, 0, x1, 0);
  gr.addColorStop(0, c0);
  if (c2) { gr.addColorStop(0.5, c1); gr.addColorStop(1, c2); } else gr.addColorStop(1, c1);
  return gr;
}

// ---- a driver's head. front = portrait for the menus, otherwise seen from behind in the kart
function drawHead(g, ch, x, y, r, front) {
  const k = ch.kind, sk = ch.skin, hm = ch.helm, dark = '#151822', ol = Math.max(1.2, r * 0.09);
  g.save(); g.translate(x, y);
  g.lineJoin = 'round'; g.lineCap = 'round';

  // ears / antennae behind head
  if (k === 'fox' || k === 'cat' || k === 'dog') {
    const ec = k === 'dog' ? '#855228' : sk;
    if (k === 'dog') {
      for (const s of [-1, 1]) {
        g.save(); g.translate(s * r * 0.92, -r * 0.1); g.rotate(s * 0.16);
        el(g, 0, 0, r * 0.34, r * 0.62, dark);
        el(g, 0, 0, r * 0.28, r * 0.56, vGrad(g, -r * 0.5, r * 0.5, tint(ec, 1.15), tint(ec, 0.72)));
        g.restore();
      }
    } else {
      for (const s of [-1, 1]) {
        po(g, dark, [s * r * 1.0, -r * 0.3, s * r * 0.78, -r * 1.54, s * r * 0.14, -r * 0.82]);
        po(g, vGrad(g, -r * 1.5, -r * 0.3, tint(ec, 1.2), tint(ec, 0.85)), [s * r * 0.94, -r * 0.35, s * r * 0.75, -r * 1.44, s * r * 0.2, -r * 0.85]);
        if (front) po(g, '#ffd4c0', [s * r * 0.78, -r * 0.58, s * r * 0.69, -r * 1.18, s * r * 0.38, -r * 0.84]);
      }
    }
  }
  if (k === 'alien') {
    g.strokeStyle = dark; g.lineWidth = r * 0.18; g.beginPath();
    g.moveTo(-r * 0.4, -r * 0.8); g.quadraticCurveTo(-r * 0.65, -r * 1.2, -r * 0.72, -r * 1.52);
    g.moveTo(r * 0.4, -r * 0.8); g.quadraticCurveTo(r * 0.65, -r * 1.2, r * 0.72, -r * 1.52); g.stroke();
    g.strokeStyle = sk; g.lineWidth = r * 0.1; g.stroke();
    for (const s of [-1, 1]) {
      el(g, s * r * 0.72, -r * 1.52, r * 0.2, r * 0.2, dark);
      el(g, s * r * 0.72, -r * 1.52, r * 0.15, r * 0.15, '#ffe852');
      el(g, s * r * 0.72 - r * 0.04, -r * 1.56, r * 0.05, r * 0.05, '#fff');
    }
  }
  if (k === 'robot') {
    rrS(g, -r * 0.08, -r * 1.54, r * 0.16, r * 0.66, r * 0.06, '#7c8b9b', dark, ol * 0.7);
    el(g, 0, -r * 1.56, r * 0.2, r * 0.2, dark);
    el(g, 0, -r * 1.56, r * 0.15, r * 0.15, '#ff4545');
    el(g, -r * 0.05, -r * 1.61, r * 0.05, r * 0.05, '#ffc2c2');
    const rc = front ? sk : hm;
    rrS(g, -r * 1.02, -r * 0.96, r * 2.04, r * 1.92, r * 0.36, vGrad(g, -r, r, tint(rc, 1.2), rc, tint(rc, 0.72)), dark, ol);
    rr(g, -r * 0.82, -r * 0.82, r * 1.64, r * 0.24, r * 0.12, 'rgba(255,255,255,0.28)');
  } else if (k === 'alien') {
    const gr = g.createRadialGradient(-r * 0.3, -r * 0.35, r * 0.1, 0, 0, r * 1.15);
    gr.addColorStop(0, tint(sk, 1.25)); gr.addColorStop(0.65, sk); gr.addColorStop(1, tint(sk, 0.72));
    g.beginPath(); g.ellipse(0, 0, r * 1.02, r * 0.95, 0, 0, 6.2832);
    g.fillStyle = gr; g.fill(); g.strokeStyle = dark; g.lineWidth = ol; g.stroke();
  } else {
    const base = front ? sk : hm;
    const gr = g.createRadialGradient(-r * 0.32, -r * 0.38, r * 0.1, 0, 0, r * 1.15);
    gr.addColorStop(0, tint(base, 1.22)); gr.addColorStop(0.65, base); gr.addColorStop(1, tint(base, 0.72));
    g.beginPath(); g.arc(0, 0, r, 0, 6.2832);
    g.fillStyle = gr; g.fill(); g.strokeStyle = dark; g.lineWidth = ol; g.stroke();
  }

  // ---- back of head/helmet (in kart)
  if (!front) {
    if (k !== 'robot' && k !== 'alien') {
      g.save(); g.beginPath(); g.arc(0, 0, r * 0.97, 0, 6.2832); g.clip();
      g.fillStyle = ch.c2; g.fillRect(-r * 0.17, -r, r * 0.34, r * 2);
      g.fillStyle = 'rgba(255,255,255,0.35)'; g.fillRect(-r * 0.05, -r, r * 0.1, r * 2);
      // glossy helmet crescent highlight
      el(g, -r * 0.32, -r * 0.44, r * 0.42, r * 0.22, 'rgba(255,255,255,0.28)');
      // helmet neck trim
      rr(g, -r * 1.05, r * 0.62, r * 2.1, r * 0.45, r * 0.2, '#222633');
      g.restore();
    }
    if (k === 'granny') {
      el(g, 0, -r * 0.95, r * 0.46, r * 0.38, dark);
      el(g, 0, -r * 0.95, r * 0.4, r * 0.32, vGrad(g, -r * 1.3, -r * 0.6, '#ffffff', '#cfd3e0'));
      rrS(g, -r * 1.04, -r * 0.14, r * 2.08, r * 0.28, r * 0.1, ch.c2, dark, ol * 0.6);
    }
    if (k === 'gull') {
      rrS(g, -r * 1.06, -r * 1.04, r * 2.12, r * 0.54, r * 0.22, vGrad(g, -r, -r * 0.5, '#ffffff', '#dde4ef'), dark, ol * 0.8);
      rr(g, -r * 1.04, -r * 0.62, r * 2.08, r * 0.16, r * 0.04, '#e0ad42');
    }
    if (k === 'gent') {
      rrS(g, -r * 0.82, -r * 1.78, r * 1.64, r * 1.02, r * 0.14, vGrad(g, -r * 1.8, -r * 0.8, '#343846', '#161820'), dark, ol * 0.8);
      rrS(g, -r * 1.24, -r * 0.9, r * 2.48, r * 0.26, r * 0.12, '#1c1f29', dark, ol * 0.7);
      g.fillStyle = ch.c2; g.fillRect(-r * 0.79, -r * 1.07, r * 1.58, r * 0.17);
      g.fillStyle = 'rgba(255,255,255,0.22)'; g.fillRect(-r * 0.6, -r * 1.7, r * 0.22, r * 0.58);
    }
    if (k === 'robot') {
      for (const yv of [-0.26, 0.08, 0.42]) rr(g, -r * 0.62, r * yv, r * 1.24, r * 0.13, r * 0.05, '#475566');
      el(g, -r * 0.55, -r * 0.58, r * 0.1, r * 0.1, '#5ff2ff');
      el(g, r * 0.55, -r * 0.58, r * 0.1, r * 0.1, '#5ff2ff');
    }
    if (k === 'alien') {
      el(g, -r * 0.24, -r * 0.36, r * 0.4, r * 0.22, 'rgba(255,255,255,0.25)');
      el(g, 0, r * 0.05, r * 0.45, r * 0.22, 'rgba(90,180,60,0.45)');
    }
    g.restore(); return;
  }

  // ---- front portraits (menus / HUD / results)
  if (k === 'fox') {
    po(g, '#fff6ea', [-r * 0.76, r * 0.06, 0, r * 1.0, r * 0.76, r * 0.06, 0, -r * 0.1]);
    el(g, 0, r * 0.56, r * 0.17, r * 0.12, dark);
    el(g, -r * 0.05, r * 0.52, r * 0.05, r * 0.04, 'rgba(255,255,255,0.65)');
    g.strokeStyle = dark; g.lineWidth = r * 0.06; g.beginPath(); g.arc(0, r * 0.62, r * 0.24, 0.25, Math.PI - 0.25); g.stroke();
  }
  if (k === 'cat') {
    el(g, -r * 0.24, r * 0.46, r * 0.3, r * 0.24, '#f0f2f7'); el(g, r * 0.24, r * 0.46, r * 0.3, r * 0.24, '#f0f2f7');
    po(g, '#ff7ba8', [-r * 0.12, r * 0.28, r * 0.12, r * 0.28, 0, r * 0.43]);
    g.strokeStyle = '#fff'; g.lineWidth = r * 0.045; g.beginPath();
    for (const s of [-1, 1]) { g.moveTo(s * r * 0.42, r * 0.44); g.lineTo(s * r * 1.12, r * 0.34); g.moveTo(s * r * 0.42, r * 0.54); g.lineTo(s * r * 1.12, r * 0.62); }
    g.stroke();
  }
  if (k === 'dog') {
    el(g, 0, r * 0.48, r * 0.64, r * 0.46, '#f4ddb8');
    el(g, 0, r * 0.28, r * 0.22, r * 0.15, dark);
    el(g, -r * 0.06, r * 0.23, r * 0.06, r * 0.04, 'rgba(255,255,255,0.6)');
    g.fillStyle = dark; g.fillRect(-r * 0.32, r * 0.6, r * 0.64, r * 0.07);
    po(g, '#fff', [-r * 0.34, r * 0.65, -r * 0.2, r * 0.65, -r * 0.27, r * 0.85]);
    po(g, '#fff', [r * 0.34, r * 0.65, r * 0.2, r * 0.65, r * 0.27, r * 0.85]);
  }
  if (k === 'granny') {
    el(g, 0, -r * 0.96, r * 0.44, r * 0.36, dark);
    el(g, 0, -r * 0.96, r * 0.38, r * 0.3, vGrad(g, -r * 1.3, -r * 0.6, '#ffffff', '#d8dceb'));
    g.fillStyle = vGrad(g, -r, -r * 0.1, '#ffffff', '#dcdfec');
    g.beginPath(); g.arc(0, -r * 0.1, r * 1.03, Math.PI * 1.08, Math.PI * 1.92); g.fill();
    // stylish racing glasses
    for (const s of [-1, 1]) {
      el(g, s * r * 0.38, -r * 0.05, r * 0.29, r * 0.29, 'rgba(180,235,255,0.35)');
      g.strokeStyle = '#7a4fd0'; g.lineWidth = r * 0.095; g.beginPath(); g.arc(s * r * 0.38, -r * 0.05, r * 0.29, 0, 6.3); g.stroke();
    }
    g.strokeStyle = '#7a4fd0'; g.lineWidth = r * 0.09; g.beginPath(); g.moveTo(-r * 0.09, -r * 0.05); g.lineTo(r * 0.09, -r * 0.05); g.stroke();
    g.strokeStyle = '#c44b4b'; g.lineWidth = r * 0.08; g.beginPath(); g.arc(0, r * 0.34, r * 0.3, 0.2, Math.PI - 0.2); g.stroke();
    el(g, -r * 0.62, r * 0.3, r * 0.15, r * 0.1, 'rgba(245,130,140,0.65)');
    el(g, r * 0.62, r * 0.3, r * 0.15, r * 0.1, 'rgba(245,130,140,0.65)');
  }
  if (k === 'robot') {
    rrS(g, -r * 0.78, -r * 0.52, r * 1.56, r * 0.72, r * 0.18, '#141c28', '#3c4d66', ol * 0.7);
    for (const s of [-1, 1]) {
      el(g, s * r * 0.36, -r * 0.16, r * 0.24, r * 0.24, 'rgba(95,242,255,0.32)');
      el(g, s * r * 0.36, -r * 0.16, r * 0.17, r * 0.17, '#5ff2ff');
      el(g, s * r * 0.36 - r * 0.05, -r * 0.21, r * 0.06, r * 0.06, '#fff');
    }
    g.fillStyle = '#182230';
    for (let i = -2; i <= 2; i++) rr(g, i * r * 0.22 - r * 0.06, r * 0.42, r * 0.12, r * 0.28, r * 0.04, '#182230');
  }
  if (k === 'gull') {
    rrS(g, -r * 1.06, -r * 1.06, r * 2.12, r * 0.56, r * 0.22, vGrad(g, -r, -r * 0.5, '#ffffff', '#dde4ef'), dark, ol * 0.8);
    rrS(g, -r * 1.22, -r * 0.62, r * 2.44, r * 0.22, r * 0.09, '#1b3566', dark, ol * 0.7);
    el(g, 0, -r * 0.82, r * 0.17, r * 0.17, '#e5b347');
    po(g, dark, [-r * 0.32, r * 0.12, r * 0.32, r * 0.12, 0, r * 1.02]);
    po(g, '#ffb82e', [-r * 0.28, r * 0.15, r * 0.28, r * 0.15, 0, r * 0.94]);
    po(g, '#e68f17', [-r * 0.26, r * 0.15, r * 0.26, r * 0.15, 0, r * 0.42]);
  }
  if (k === 'alien') {
    for (const s of [-1, 1]) {
      g.fillStyle = dark; g.beginPath(); g.ellipse(s * r * 0.4, -r * 0.1, r * 0.31, r * 0.43, -s * 0.35, 0, 6.3); g.fill();
      el(g, s * r * 0.4 - r * 0.07, -r * 0.24, r * 0.09, r * 0.12, '#fff');
      el(g, s * r * 0.4 + r * 0.07, r * 0.06, r * 0.04, r * 0.05, 'rgba(180,255,220,0.65)');
    }
    g.strokeStyle = dark; g.lineWidth = r * 0.07; g.beginPath(); g.arc(0, r * 0.38, r * 0.26, 0.25, Math.PI - 0.25); g.stroke();
  }
  if (k === 'gent') {
    rrS(g, -r * 0.82, -r * 1.82, r * 1.64, r * 1.02, r * 0.14, vGrad(g, -r * 1.8, -r * 0.8, '#343846', '#151720'), dark, ol * 0.8);
    rrS(g, -r * 1.24, -r * 0.94, r * 2.48, r * 0.26, r * 0.12, '#1a1d26', dark, ol * 0.7);
    g.fillStyle = ch.c2; g.fillRect(-r * 0.79, -r * 1.12, r * 1.58, r * 0.18);
    g.fillStyle = '#362014';
    g.beginPath(); g.ellipse(-r * 0.3, r * 0.42, r * 0.38, r * 0.15, -0.25, 0, 6.3); g.fill();
    g.beginPath(); g.ellipse(r * 0.3, r * 0.42, r * 0.38, r * 0.15, 0.25, 0, 6.3); g.fill();
    el(g, r * 0.38, -r * 0.1, r * 0.28, r * 0.28, 'rgba(200,240,255,0.28)');
    g.strokeStyle = ch.c2; g.lineWidth = r * 0.08; g.beginPath(); g.arc(r * 0.38, -r * 0.1, r * 0.28, 0, 6.3); g.stroke();
    el(g, 0, r * 0.2, r * 0.12, r * 0.14, '#cf9670');
  }
  if (k !== 'robot' && k !== 'alien' && k !== 'granny') {
    const ey = k === 'gent' ? -r * 0.1 : -r * 0.15;
    for (const s of [-1, 1]) {
      el(g, s * r * 0.38, ey, r * 0.22, r * 0.25, '#fff');
      el(g, s * r * 0.38 + r * 0.03, ey + r * 0.03, r * 0.11, r * 0.14, dark);
      el(g, s * r * 0.38 - r * 0.04, ey - r * 0.06, r * 0.055, r * 0.065, '#fff');
    }
  } else if (k === 'granny') {
    for (const s of [-1, 1]) {
      el(g, s * r * 0.38, -r * 0.05, r * 0.1, r * 0.12, dark);
      el(g, s * r * 0.38 - r * 0.03, -r * 0.09, r * 0.035, r * 0.04, '#fff');
    }
  }
  if (k === 'fox' || k === 'cat' || k === 'dog') {
    g.save();
    g.beginPath(); g.arc(0, -r * 0.05, r * 1.05, Math.PI * 1.1, Math.PI * 1.9); g.closePath();
    g.fillStyle = vGrad(g, -r * 1.1, -r * 0.1, tint(hm, 1.2), hm, tint(hm, 0.78)); g.fill();
    g.strokeStyle = dark; g.lineWidth = ol * 0.85; g.stroke();
    g.clip();
    g.fillStyle = ch.c2; g.fillRect(-r * 0.14, -r * 1.1, r * 0.28, r * 0.7);
    el(g, -r * 0.36, -r * 0.65, r * 0.36, r * 0.16, 'rgba(255,255,255,0.34)');
    g.restore();
  }
  g.restore();
}

// ---- a kart seen from behind. u = 1% of the width, origin at the bottom centre, steer -1..1
function drawKart(g, ch, w, steer) {
  const u = w / 100, t = ch.kart, dark = '#11141c', st = steer * u, ol = Math.max(1.2, 1.4 * u);
  g.save(); g.translate(w / 2, w * 0.86);
  g.lineJoin = 'round';

  // front wheels (further away), nudged by steering
  for (const s of [-1, 1]) {
    const fx = s * 37 * u - 6.5 * u + st * 7.5;
    rrS(g, fx, -41 * u, 13 * u, 16 * u, 3.5 * u, vGrad(g, -41 * u, -25 * u, '#2a2e3a', '#101218'), '#090a0e', ol * 0.7);
    g.fillStyle = 'rgba(255,255,255,0.12)'; g.fillRect(fx + 2 * u, -39 * u, 3 * u, 11 * u);
  }
  // front suspension / wishbones
  po(g, '#2a2f3d', [-35 * u + st * 6, -33 * u, 35 * u + st * 6, -33 * u, 26 * u, -25 * u, -26 * u, -25 * u]);
  g.strokeStyle = '#5c667d'; g.lineWidth = 1.2 * u;
  g.beginPath(); g.moveTo(-34 * u + st * 6, -32 * u); g.lineTo(-14 * u, -27 * u); g.moveTo(34 * u + st * 6, -32 * u); g.lineTo(14 * u, -27 * u); g.stroke();

  const bx = -st * 1.6;
  const bodyG = vGrad(g, -40 * u, -6 * u, tint(ch.c1, 1.24), ch.c1, tint(ch.c1, 0.65));
  const trimG = vGrad(g, -38 * u, -8 * u, tint(ch.c2, 1.18), ch.c2, tint(ch.c2, 0.75));

  // main sculpted body per vehicle type
  if (t === 'boat') {
    g.beginPath(); g.moveTo(bx - 32 * u, -37 * u); g.lineTo(bx + 32 * u, -37 * u); g.lineTo(bx + 27 * u, -7 * u); g.lineTo(bx - 27 * u, -7 * u); g.closePath();
    g.fillStyle = bodyG; g.fill(); g.strokeStyle = dark; g.lineWidth = ol; g.stroke();
    // mahogany upper deck trim & navy stripe
    rr(g, bx - 30 * u, -36 * u, 60 * u, 5 * u, 2 * u, '#9d6234');
    g.fillStyle = trimG; g.fillRect(bx - 29.5 * u, -30 * u, 59 * u, 5.5 * u);
    g.fillStyle = '#c4322b'; g.fillRect(bx - 27.5 * u, -13.5 * u, 55 * u, 5.5 * u);
    // brass lifesaver / stern crest
    el(g, bx, -20 * u, 6 * u, 6 * u, '#e3b247');
    el(g, bx, -20 * u, 4.2 * u, 4.2 * u, ch.c2);
    el(g, bx, -20 * u, 2.2 * u, 2.2 * u, '#f4f4f4');
  } else if (t === 'bubble') {
    rrS(g, bx - 30 * u, -35 * u, 60 * u, 29 * u, 14 * u, bodyG, dark, ol);
    rr(g, bx - 25 * u, -32 * u, 50 * u, 6 * u, 3 * u, 'rgba(255,255,255,0.28)');
    g.fillStyle = trimG; g.fillRect(bx - 28 * u, -25 * u, 56 * u, 3.6 * u);
    for (const s of [-1, 1]) {
      el(g, bx + s * 17 * u, -17 * u, 6.2 * u, 6.2 * u, '#1c1836');
      el(g, bx + s * 17 * u, -17 * u, 4.6 * u, 4.6 * u, '#5ff2ff');
      el(g, bx + s * 17 * u, -17 * u, 2.4 * u, 2.4 * u, '#ffffff');
    }
  } else if (t === 'buggy') {
    rrS(g, bx - 31 * u, -39 * u, 62 * u, 33 * u, 6 * u, bodyG, dark, ol);
    rr(g, bx - 28 * u, -36 * u, 56 * u, 5 * u, 2 * u, 'rgba(255,255,255,0.2)');
    g.fillStyle = trimG; g.fillRect(bx - 30 * u, -25 * u, 60 * u, 4.5 * u);
    // exposed rear coil springs & bash plate
    for (const s of [-1, 1]) {
      rrS(g, bx + s * 22 * u - 2.5 * u, -29 * u, 5 * u, 16 * u, 2 * u, '#d98a2b', dark, ol * 0.6);
      g.fillStyle = '#222'; for (let k = 0; k < 4; k++) g.fillRect(bx + s * 22 * u - 2.5 * u, -27 * u + k * 3.5 * u, 5 * u, 1.2 * u);
    }
    rrS(g, bx - 13 * u, -19 * u, 26 * u, 11 * u, 2.5 * u, '#2a2f3a', '#555d6e', ol * 0.6);
  } else if (t === 'hotrod') {
    rrS(g, bx - 25 * u, -37 * u, 50 * u, 31 * u, 9 * u, bodyG, dark, ol);
    rr(g, bx - 20 * u, -34 * u, 40 * u, 5 * u, 3 * u, 'rgba(255,255,255,0.28)');
    // stylized flame decals
    po(g, '#ff9f1c', [bx - 24 * u, -13 * u, bx - 12 * u, -23 * u, bx - 16 * u, -14 * u, bx - 3 * u, -21 * u, bx - 7 * u, -13 * u]);
    po(g, '#ffe66d', [bx - 21 * u, -13 * u, bx - 13 * u, -19 * u, bx - 15 * u, -14 * u, bx - 6 * u, -18 * u, bx - 9 * u, -13 * u]);
    po(g, '#ff9f1c', [bx + 24 * u, -13 * u, bx + 12 * u, -23 * u, bx + 16 * u, -14 * u, bx + 3 * u, -21 * u, bx + 7 * u, -13 * u]);
    // twin chrome side exhausts
    for (const s of [-1, 1]) {
      rrS(g, bx + s * 27.5 * u - 3.2 * u, -36 * u, 6.4 * u, 23 * u, 3.2 * u, hGrad(g, bx + s * 24 * u, bx + s * 31 * u, '#8c95a6', '#f2f5fa', '#646c7d'), dark, ol * 0.7);
      el(g, bx + s * 27.5 * u, -13 * u, 3.4 * u, 3.4 * u, '#1b1e26');
      el(g, bx + s * 27.5 * u, -13 * u, 2 * u, 2 * u, '#08090d');
    }
  } else {
    // classic racing kart & formula rear cowl + sidepods
    rrS(g, bx - 27 * u, -36 * u, 54 * u, 30 * u, 8 * u, bodyG, dark, ol);
    rr(g, bx - 23 * u, -34 * u, 46 * u, 5 * u, 2.5 * u, 'rgba(255,255,255,0.25)');
    // center racing stripe with pinstripes
    g.fillStyle = '#fff'; g.fillRect(bx - 5.5 * u, -35 * u, 11 * u, 28 * u);
    g.fillStyle = trimG; g.fillRect(bx - 4 * u, -35 * u, 8 * u, 28 * u);
  }

  // rear exhausts, brake lights & aerodynamic diffuser
  if (t === 'kart' || t === 'formula') {
    // glowing LED taillights
    for (const s of [-1, 1]) {
      rrS(g, bx + s * 18 * u - 4.5 * u, -27 * u, 9 * u, 3.6 * u, 1.6 * u, '#ff2e3b', '#550810', ol * 0.5);
      rr(g, bx + s * 18 * u - 2.5 * u, -26.2 * u, 5 * u, 1.4 * u, 0.7 * u, '#ff9aa2');
    }
    // chrome twin exhaust ports
    for (const s of [-1, 1]) {
      el(g, bx + s * 14.5 * u, -11.5 * u, 4.2 * u, 4.2 * u, '#cfd5e0');
      el(g, bx + s * 14.5 * u, -11.5 * u, 2.8 * u, 2.8 * u, '#161922');
    }
    // racing number plate / rain light
    rrS(g, bx - 8.5 * u, -19.5 * u, 17 * u, 10 * u, 2.4 * u, '#f8fafc', dark, ol * 0.65);
    if (t === 'formula') {
      rr(g, bx - 2.2 * u, -17.5 * u, 4.4 * u, 6 * u, 1.2 * u, '#ff2a2a');
      rr(g, bx - 1.1 * u, -16.2 * u, 2.2 * u, 3.4 * u, 0.7 * u, '#ffd1d1');
    } else {
      g.fillStyle = '#181c28'; g.font = `900 ${7.5 * u}px system-ui, sans-serif`; g.textAlign = 'center'; g.textBaseline = 'middle';
      g.fillText(String(CHARS.indexOf(ch) + 1), bx, -14.2 * u);
    }
  } else {
    // universal LED tail lights on other karts
    for (const s of [-1, 1]) rr(g, bx + s * 20 * u - 3 * u, -16 * u, 6 * u, 2.8 * u, 1.2 * u, '#ff3545');
  }

  // rear bumper & carbon diffuser vanes
  rrS(g, bx - 24 * u, -9.5 * u, 48 * u, 6 * u, 2.5 * u, vGrad(g, -9.5 * u, -3.5 * u, '#3b4152', '#171a22'), dark, ol * 0.7);
  g.fillStyle = '#525a6e';
  for (let i = -2; i <= 2; i++) g.fillRect(bx + i * 7 * u - 0.8 * u, -9 * u, 1.6 * u, 5 * u);

  // rear tyres (chunky shaded slicks with tread & subtle rim shine)
  for (const s of [-1, 1]) {
    const wx = s * 39 * u - 11.5 * u;
    rrS(g, wx - 0.8 * u, -29 * u, 24.6 * u, 30 * u, 6.8 * u, vGrad(g, -29 * u, 1 * u, '#323645', '#171921', '#0b0c11'), '#06070a', ol);
    // subtle sidewall highlight & tread bands
    rr(g, wx + 2.5 * u, -27 * u, 5 * u, 24 * u, 2.2 * u, 'rgba(255,255,255,0.09)');
    g.fillStyle = 'rgba(255,255,255,0.12)';
    for (let i = 0; i < 4; i++) g.fillRect(wx + 2.5 * u, -24 * u + i * 6.4 * u, 18 * u, 1.8 * u);
    // inner hub accent visible on inner/outer side
    const rimX = s < 0 ? wx + 21 * u : wx + 1.2 * u;
    rr(g, rimX, -21 * u, 2 * u, 14 * u, 1 * u, ch.c2);
  }
  if (t === 'buggy') {
    for (const s of [-1, 1]) rrS(g, s * 39 * u - 13 * u, -33.5 * u, 26 * u, 6.5 * u, 3.2 * u, bodyG, dark, ol * 0.8);
  }

  // bucket seat & driver shoulders
  rrS(g, bx - 15 * u, -53 * u, 30 * u, 23 * u, 6.5 * u, vGrad(g, -53 * u, -30 * u, '#363b4a', '#1b1e27'), dark, ol * 0.8);
  const suit = ch.kind === 'robot' ? '#9aa8b8' : ch.c2 === '#f4f4f4' ? ch.c1 : ch.c2;
  rrS(g, bx - 17.5 * u, -50.5 * u, 35 * u, 18.5 * u, 8.5 * u, vGrad(g, -50 * u, -32 * u, tint(suit, 1.18), suit, tint(suit, 0.72)), dark, ol * 0.8);
  // shoulder racing harness stripes
  g.fillStyle = ch.c1; g.fillRect(bx - 10 * u, -50 * u, 3.2 * u, 16 * u); g.fillRect(bx + 6.8 * u, -50 * u, 3.2 * u, 16 * u);

  if (t === 'buggy') {
    g.strokeStyle = dark; g.lineWidth = 4.6 * u;
    g.beginPath(); g.moveTo(bx - 26 * u, -34 * u); g.lineTo(bx - 20 * u, -75 * u); g.lineTo(bx + 20 * u, -75 * u); g.lineTo(bx + 26 * u, -34 * u); g.stroke();
    g.strokeStyle = '#5e677a'; g.lineWidth = 2.6 * u; g.stroke();
  }

  // driver head
  g.save(); g.translate(bx + st * 3.2, -62.5 * u); g.rotate(steer * 0.17); drawHead(g, ch, 0, 0, 12.8 * u, false); g.restore();

  // canopy / wing / mast overlays
  if (t === 'bubble') {
    const cg = g.createRadialGradient(bx - 8 * u, -62 * u, 2 * u, bx, -48 * u, 27 * u);
    cg.addColorStop(0, 'rgba(235,252,255,0.52)'); cg.addColorStop(0.55, 'rgba(130,225,255,0.22)'); cg.addColorStop(1, 'rgba(90,180,255,0.42)');
    g.fillStyle = cg; g.strokeStyle = 'rgba(230,250,255,0.85)'; g.lineWidth = 1.8 * u;
    g.beginPath(); g.arc(bx, -48 * u, 25.5 * u, Math.PI, 0); g.closePath(); g.fill(); g.stroke();
    // curved specular highlight on dome
    g.strokeStyle = 'rgba(255,255,255,0.75)'; g.lineWidth = 2.2 * u;
    g.beginPath(); g.arc(bx, -48 * u, 20.5 * u, Math.PI * 1.15, Math.PI * 1.48); g.stroke();
  }
  if (t === 'formula') {
    // swan-neck wing pylons
    g.fillStyle = '#1e222d'; g.fillRect(bx - 7 * u, -44 * u, 3 * u, 10 * u); g.fillRect(bx + 4 * u, -44 * u, 3 * u, 10 * u);
    // dual-element rear wing
    rrS(g, bx - 35 * u, -52 * u, 70 * u, 9.5 * u, 2.2 * u, vGrad(g, -52 * u, -42.5 * u, tint(ch.c1, 1.25), ch.c1, tint(ch.c1, 0.7)), dark, ol * 0.8);
    g.fillStyle = ch.c2; g.fillRect(bx - 34 * u, -47 * u, 68 * u, 2.6 * u);
    rr(g, bx - 32 * u, -51 * u, 64 * u, 1.8 * u, 1 * u, 'rgba(255,255,255,0.35)');
    for (const s of [-1, 1]) rrS(g, bx + s * 35 * u - 3 * u, -55.5 * u, 6 * u, 17.5 * u, 2.2 * u, trimG, dark, ol * 0.75);
  }
  if (t === 'boat') {
    rrS(g, bx + 19.5 * u, -79 * u, 2.8 * u, 45 * u, 1 * u, '#9e7540', dark, ol * 0.45);
    po(g, '#e4372e', [bx + 22.3 * u, -79 * u, bx + 40 * u, -73.5 * u, bx + 22.3 * u, -68 * u]);
    po(g, '#ffd23f', [bx + 22.3 * u, -75.5 * u, bx + 33 * u, -73.5 * u, bx + 22.3 * u, -71.5 * u]);
  }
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
  palm: [1500, 1.7, (g, w, h) => {
    // curved segmented trunk
    g.strokeStyle = '#5c4022'; g.lineWidth = w * 0.085; g.lineCap = 'round';
    g.beginPath(); g.moveTo(w * 0.5, h); g.quadraticCurveTo(w * 0.41, h * 0.6, w * 0.52, h * 0.3); g.stroke();
    g.strokeStyle = '#8b653c'; g.lineWidth = w * 0.055; g.stroke();
    // bark rings
    g.strokeStyle = 'rgba(40,25,10,0.35)'; g.lineWidth = w * 0.015;
    for (let k = 1; k < 9; k++) { const t = k / 9, tx = (1 - t) * (1 - t) * w * 0.5 + 2 * (1 - t) * t * w * 0.41 + t * t * w * 0.52, ty = (1 - t) * (1 - t) * h + 2 * (1 - t) * t * h * 0.6 + t * t * h * 0.3; g.beginPath(); g.moveTo(tx - w * 0.032, ty); g.lineTo(tx + w * 0.032, ty); g.stroke(); }
    // coconuts
    for (const ox of [-0.04, 0.04, 0]) el(g, w * (0.52 + ox), h * 0.315 + Math.abs(ox) * w * 0.3, w * 0.038, w * 0.038, '#5a3a1e');
    // lush layered palm fronds
    for (let i = 0; i < 9; i++) {
      const a = -3.0 + i * 0.38, c = i % 2 ? '#2da848' : '#1f7a34', hi = i % 2 ? '#59d16b' : '#359c4a';
      const ex = w * 0.52 + Math.cos(a) * w * 0.47, ey = h * 0.3 + Math.sin(a) * w * 0.24 + h * 0.07;
      const cx = w * 0.52 + Math.cos(a) * w * 0.32, cy = h * 0.3 + Math.sin(a) * w * 0.38 - h * 0.09;
      g.strokeStyle = c; g.lineWidth = w * 0.068; g.beginPath(); g.moveTo(w * 0.52, h * 0.3); g.quadraticCurveTo(cx, cy, ex, ey); g.stroke();
      g.strokeStyle = hi; g.lineWidth = w * 0.025; g.beginPath(); g.moveTo(w * 0.52, h * 0.295); g.quadraticCurveTo(cx, cy - h * 0.015, ex, ey - h * 0.01); g.stroke();
    }
  }],
  tree: [2400, 1.15, (g, w, h, v) => {
    const trG = hGrad(g, w * 0.44, w * 0.56, '#7c5633', '#5c3d21');
    g.fillStyle = trG; g.fillRect(w * 0.45, h * 0.52, w * 0.1, h * 0.48);
    po(g, '#5c3d21', [w * 0.42, h, w * 0.47, h * 0.85, w * 0.53, h * 0.85, w * 0.58, h]);
    const c = ['#2a8d3c', '#217834', '#369c40', '#278238'][v % 4];
    const sh = tint(c, 0.72), hi = tint(c, 1.25);
    // deep shadow underside
    el(g, w * 0.5, h * 0.44, w * 0.42, h * 0.28, sh);
    el(g, w * 0.28, h * 0.49, w * 0.25, h * 0.19, sh);
    el(g, w * 0.72, h * 0.49, w * 0.25, h * 0.19, sh);
    // mid foliage
    el(g, w * 0.5, h * 0.36, w * 0.4, h * 0.28, c);
    el(g, w * 0.29, h * 0.44, w * 0.24, h * 0.19, c);
    el(g, w * 0.71, h * 0.44, w * 0.24, h * 0.19, c);
    // sunlit top crown
    el(g, w * 0.42, h * 0.25, w * 0.24, h * 0.15, hi);
    el(g, w * 0.62, h * 0.32, w * 0.15, h * 0.1, hi);
  }],
  pine: [1500, 2, (g, w, h, v) => {
    g.fillStyle = hGrad(g, w * 0.43, w * 0.57, '#6b492b', '#472f1a'); g.fillRect(w * 0.44, h * 0.78, w * 0.12, h * 0.22);
    const c = ['#1d6035', '#175431', '#226d3c', '#154e2c'][v % 4], sh = tint(c, 0.7), hi = tint(c, 1.28);
    for (let i = 3; i >= 0; i--) {
      const ty = h * (0.02 + i * 0.18), by = h * (0.37 + i * 0.18), hw = w * (0.38 + i * 0.045);
      po(g, sh, [w * 0.5, ty, w * 0.5 + hw, by, w * 0.5 - hw, by]);
      po(g, c, [w * 0.5, ty, w * 0.5 + hw * 0.65, by - h * 0.015, w * 0.5 - hw, by - h * 0.01]);
      po(g, hi, [w * 0.5, ty, w * 0.5 - hw * 0.1, by - h * 0.04, w * 0.5 - hw * 0.72, by - h * 0.05]);
    }
  }],
  bush: [900, 0.6, (g, w, h, v) => {
    const c = v % 3 ? '#2c8e3c' : '#3ca348', sh = tint(c, 0.72), hi = tint(c, 1.25);
    el(g, w * 0.32, h * 0.68, w * 0.3, h * 0.32, sh); el(g, w * 0.66, h * 0.64, w * 0.34, h * 0.36, sh);
    el(g, w * 0.3, h * 0.6, w * 0.28, h * 0.3, c); el(g, w * 0.65, h * 0.55, w * 0.31, h * 0.34, c);
    el(g, w * 0.48, h * 0.42, w * 0.22, h * 0.22, hi);
    if (v % 2) for (let i = 0; i < 6; i++) el(g, w * (0.18 + i * 0.13), h * (0.42 + (i % 2) * 0.22), w * 0.045, w * 0.045, ['#ff6fa8', '#ffd23f', '#fff'][i % 3]);
  }],
  rock: [1300, 0.7, (g, w, h, v) => {
    const base = v % 2 ? '#8a7a66' : '#767d87';
    po(g, tint(base, 0.72), [0, h, w * 0.15, h * 0.38, w * 0.45, h * 0.04, w * 0.82, h * 0.28, w, h]);
    po(g, base, [0, h, w * 0.15, h * 0.38, w * 0.45, h * 0.04, w * 0.6, h * 0.52, w * 0.35, h]);
    po(g, tint(base, 1.25), [w * 0.15, h * 0.38, w * 0.45, h * 0.04, w * 0.52, h * 0.42]);
  }],
  dune: [5200, 0.3, (g, w, h) => {
    const dg = vGrad(g, 0, h, '#998256', '#695638');
    g.fillStyle = dg; g.beginPath(); g.moveTo(0, h); g.quadraticCurveTo(w * 0.3, -h * 0.3, w * 0.6, h * 0.5); g.quadraticCurveTo(w * 0.8, h * 0.1, w, h); g.fill();
    g.fillStyle = 'rgba(20,14,35,0.32)'; g.beginPath(); g.moveTo(w * 0.33, h * 0.2); g.quadraticCurveTo(w * 0.5, h * 0.3, w * 0.6, h * 0.5); g.lineTo(w * 0.48, h); g.lineTo(w * 0.28, h); g.fill();
  }],
  stand: [5200, 0.5, (g, w, h, v) => {
    const accent = ['#e4372e', '#2d6fd6', '#18b7a6', '#e0a938'][v % 4];
    // steel support columns
    g.fillStyle = '#383e4d'; g.fillRect(w * 0.025, h * 0.12, w * 0.032, h * 0.88); g.fillRect(w * 0.943, h * 0.12, w * 0.032, h * 0.88);
    g.fillRect(w * 0.33, h * 0.14, w * 0.018, h * 0.2); g.fillRect(w * 0.65, h * 0.14, w * 0.018, h * 0.2);
    // cantilevered canopy roof with specular top
    rr(g, 0, 0, w, h * 0.15, h * 0.04, vGrad(g, 0, h * 0.15, tint(accent, 1.2), accent, tint(accent, 0.72)));
    g.fillStyle = 'rgba(255,255,255,0.28)'; g.fillRect(w * 0.02, h * 0.02, w * 0.96, h * 0.028);
    // seating bowl with depth gradient
    po(g, vGrad(g, h * 0.28, h * 0.92, '#7d8699', '#c6cdd8'), [w * 0.03, h * 0.28, w * 0.97, h * 0.28, w * 0.97, h, w * 0.03, h]);
    // stepped benches + colourful spectators
    const cols = ['#e4372e', '#ffd23f', '#3f7de0', '#f4f4f4', '#18b7a6', '#ff8c2e', '#a36be0'];
    let s = v * 7 + 3;
    for (let r = 0; r < 5; r++) {
      g.fillStyle = 'rgba(0,0,0,0.12)'; g.fillRect(w * 0.04, h * (0.35 + r * 0.112), w * 0.92, h * 0.025);
      for (let c = 0; c < 30; c++) { s = (s * 31 + 7) % 97; el(g, w * (0.06 + c * 0.03), h * (0.37 + r * 0.112), w * 0.011, w * 0.011, cols[s % 7]); }
    }
    // front sponsor fascia wall
    g.fillStyle = '#222633'; g.fillRect(w * 0.025, h * 0.87, w * 0.95, h * 0.13);
    g.fillStyle = accent; g.fillRect(w * 0.025, h * 0.87, w * 0.95, h * 0.03);
  }],
  flag: [520, 2.6, (g, w, h, v) => {
    g.fillStyle = hGrad(g, w * 0.07, w * 0.17, '#eef2f7', '#8f98a8'); g.fillRect(w * 0.08, 0, w * 0.085, h);
    el(g, w * 0.122, h * 0.012, w * 0.07, w * 0.07, '#ffd23f');
    const c = ['#e4372e', '#ffd23f', '#3f7de0', '#18b7a6', '#f4f4f4', '#ff8c2e'][v % 6];
    g.fillStyle = vGrad(g, 0, h * 0.25, tint(c, 1.15), c, tint(c, 0.8));
    g.beginPath(); g.moveTo(w * 0.16, h * 0.02); g.quadraticCurveTo(w * 0.6, h * 0.08, w, h * 0.03); g.lineTo(w * 0.95, h * 0.23); g.quadraticCurveTo(w * 0.55, h * 0.28, w * 0.16, h * 0.22); g.fill();
  }],
  lampst: [520, 3.2, (g, w, h) => {
    g.fillStyle = '#232836'; g.fillRect(w * 0.45, h * 0.08, w * 0.1, h * 0.92); g.fillRect(w * 0.14, h * 0.078, w * 0.72, h * 0.018);
    for (const lx of [0.18, 0.82]) {
      el(g, w * lx, h * 0.105, w * 0.22, w * 0.22, 'rgba(255,244,195,0.35)');
      el(g, w * lx, h * 0.105, w * 0.14, w * 0.14, '#fffbe6');
    }
    el(g, w * 0.5, h * 0.34, w * 0.32, w * 0.22, '#278f3c');
    for (let i = 0; i < 6; i++) el(g, w * (0.24 + i * 0.105), h * 0.33 + (i % 2) * w * 0.1, w * 0.068, w * 0.068, ['#ff6fa8', '#e4372e', '#ffd23f'][i % 3]);
  }],
  board: [2700, 0.75, (g, w, h, v) => {
    const B = [['LAYBY', '#1a65e8', '#fff'], ['GELATO', '#ff5798', '#fff'], ['PIT CAFE', '#1e222e', '#ffd23f'], ['RIVIERA FM', '#12a898', '#fff'], ['GRAND PRIX', '#dc2f2a', '#fff'], ['LAYBY', '#ffd23f', '#1c202c'], ['TYRES & CO', '#2d3240', '#fff'], ['SUNNY OIL', '#ff8224', '#1c202c']][v % 8];
    g.fillStyle = '#383e4d'; g.fillRect(w * 0.13, h * 0.6, w * 0.055, h * 0.4); g.fillRect(w * 0.815, h * 0.6, w * 0.055, h * 0.4);
    rrS(g, 0, 0, w, h * 0.67, h * 0.07, vGrad(g, 0, h * 0.67, '#f2f5fa', '#aeb6c4'), '#2a2f3c', h * 0.02);
    rr(g, w * 0.025, h * 0.04, w * 0.95, h * 0.59, h * 0.045, vGrad(g, h * 0.04, h * 0.63, tint(B[1], 1.15), B[1], tint(B[1], 0.82)));
    // diagonal sheen
    po(g, 'rgba(255,255,255,0.12)', [w * 0.05, h * 0.04, w * 0.38, h * 0.04, w * 0.18, h * 0.63, w * 0.025, h * 0.63]);
    g.fillStyle = B[2]; g.font = `italic 900 ${h * 0.31}px system-ui, sans-serif`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText(B[0], w / 2, h * 0.35, w * 0.86);
  }],
  casino: [10500, 0.6, (g, w, h) => {
    const st = vGrad(g, h * 0.2, h, '#faf0dc', '#dfcca8'), sh = '#cdb68e', rf = vGrad(g, 0, h * 0.3, '#8fcfbd', '#559684');
    g.fillStyle = st; g.fillRect(w * 0.05, h * 0.42, w * 0.9, h * 0.58); g.fillRect(w * 0.36, h * 0.3, w * 0.28, h * 0.7);
    for (const x of [0.14, 0.86]) {
      g.fillStyle = st; g.fillRect(w * (x - 0.06), h * 0.2, w * 0.12, h * 0.8);
      g.fillStyle = rf; g.beginPath(); g.ellipse(w * x, h * 0.2, w * 0.064, h * 0.135, 0, Math.PI, 0); g.fill();
      g.fillStyle = '#d9a441'; g.fillRect(w * (x - 0.004), h * 0.02, w * 0.008, h * 0.08);
      el(g, w * x, h * 0.3, w * 0.024, w * 0.024, '#fff8e3');
    }
    g.fillStyle = rf; g.beginPath(); g.ellipse(w * 0.5, h * 0.3, w * 0.125, h * 0.2, 0, Math.PI, 0); g.fill();
    g.fillStyle = '#d9a441'; g.fillRect(w * 0.497, h * 0.03, w * 0.006, h * 0.1); el(g, w * 0.5, h * 0.03, w * 0.01, w * 0.01, '#ffd23f');
    g.fillStyle = sh; g.fillRect(w * 0.05, h * 0.42, w * 0.9, h * 0.035); g.fillRect(w * 0.05, h * 0.7, w * 0.9, h * 0.022);
    for (let i = 0; i < 13; i++) {
      const x = w * (0.2 + i * 0.05); if (i >= 4 && i <= 8) continue;
      rr(g, x - w * 0.012, h * 0.5, w * 0.024, h * 0.16, w * 0.012, '#5c4b37');
      rr(g, x - w * 0.012, h * 0.76, w * 0.024, h * 0.2, w * 0.012, '#5c4b37');
      g.fillStyle = 'rgba(255,235,175,0.45)'; g.fillRect(x - w * 0.008, h * 0.53, w * 0.016, h * 0.1);
    }
    for (let i = 0; i < 3; i++) {
      const x = w * (0.42 + i * 0.08);
      rr(g, x - w * 0.025, h * 0.62, w * 0.05, h * 0.38, w * 0.025, '#473624');
      rr(g, x - w * 0.02, h * 0.4, w * 0.04, h * 0.14, w * 0.02, '#69533c');
    }
    g.fillStyle = '#b8252b'; g.fillRect(w * 0.37, h * 0.57, w * 0.26, h * 0.045);
    g.fillStyle = '#d9a441'; g.fillRect(w * 0.37, h * 0.608, w * 0.26, h * 0.008);
    g.fillStyle = '#d9a441'; g.font = `900 ${h * 0.056}px system-ui`; g.textAlign = 'center'; g.fillText('PALAZZO FORTUNA', w * 0.5, h * 0.375);
  }],
  fountain: [2000, 0.8, (g, w, h) => {
    el(g, w * 0.5, h * 0.86, w * 0.5, h * 0.14, '#cfc2a8'); el(g, w * 0.5, h * 0.82, w * 0.44, h * 0.1, '#4db4eb');
    el(g, w * 0.44, h * 0.8, w * 0.18, h * 0.03, 'rgba(255,255,255,0.45)');
    g.fillStyle = '#ded3bc'; g.fillRect(w * 0.46, h * 0.45, w * 0.08, h * 0.4); el(g, w * 0.5, h * 0.46, w * 0.21, h * 0.055, '#ded3bc');
    g.strokeStyle = 'rgba(215,245,255,0.92)'; g.lineWidth = w * 0.026; g.lineCap = 'round';
    for (const s of [-1, 1]) { g.beginPath(); g.moveTo(w * 0.5, h * 0.42); g.quadraticCurveTo(w * (0.5 + s * 0.2), -h * 0.1, w * (0.5 + s * 0.32), h * 0.8); g.stroke(); }
    g.beginPath(); g.moveTo(w * 0.5, h * 0.42); g.lineTo(w * 0.5, h * 0.04); g.stroke();
  }],
  hotel: [5200, 1.5, (g, w, h, v) => {
    const c = ['#f7e4cb', '#f4d3b8', '#f0e7d8'][v % 3];
    rr(g, 0, h * 0.06, w, h, w * 0.02, vGrad(g, h * 0.06, h, c, tint(c, 0.86)));
    g.fillStyle = '#c46040'; g.fillRect(0, h * 0.035, w, h * 0.045);
    for (let r = 0; r < 9; r++) for (let q = 0; q < 6; q++) {
      rr(g, w * (0.07 + q * 0.15), h * (0.13 + r * 0.095), w * 0.09, h * 0.055, w * 0.01, '#4d7299');
      g.fillStyle = 'rgba(210,240,255,0.35)'; g.fillRect(w * (0.075 + q * 0.15), h * (0.134 + r * 0.095), w * 0.035, h * 0.045);
      g.fillStyle = '#fff'; g.fillRect(w * (0.06 + q * 0.15), h * (0.187 + r * 0.095), w * 0.11, h * 0.009);
    }
  }],
  yacht: [3800, 0.8, (g, w, h, v) => {
    const c = ['#ffffff', '#f5f7fa', '#1b386b', '#ffffff'][v % 4];
    po(g, vGrad(g, h * 0.62, h * 0.92, c, tint(c, 0.86)), [0, h * 0.7, w, h * 0.61, w * 0.9, h * 0.92, w * 0.08, h * 0.92]);
    g.fillStyle = '#1b386b'; g.fillRect(w * 0.06, h * 0.85, w * 0.86, h * 0.065);
    rr(g, w * 0.19, h * 0.49, w * 0.52, h * 0.18, h * 0.03, '#ffffff');
    rr(g, w * 0.28, h * 0.35, w * 0.31, h * 0.15, h * 0.03, '#f7f9fc');
    g.fillStyle = '#24415e'; rr(g, w * 0.22, h * 0.54, w * 0.46, h * 0.065, h * 0.02, '#24415e');
    rr(g, w * 0.31, h * 0.39, w * 0.24, h * 0.055, h * 0.015, '#2d5175');
    if (v % 2) { g.fillStyle = '#9aa3b2'; g.fillRect(w * 0.44, 0, w * 0.014, h * 0.38); po(g, ['#e4372e', '#ffd23f'][v % 4 >> 1], [w * 0.454, 0, w * 0.57, h * 0.04, w * 0.454, h * 0.085]); }
    g.fillStyle = 'rgba(255,255,255,0.65)'; g.fillRect(0, h * 0.935, w, h * 0.03);
  }],
  villa: [6500, 0.55, (g, w, h) => {
    g.fillStyle = vGrad(g, h * 0.2, h, '#f6e3be', '#dec69b'); g.fillRect(w * 0.05, h * 0.35, w * 0.9, h * 0.65); g.fillRect(w * 0.38, h * 0.18, w * 0.24, h * 0.3);
    po(g, '#b85035', [0, h * 0.37, w * 0.5, h * 0.19, w, h * 0.37]); po(g, '#c75b3e', [w * 0.34, h * 0.2, w * 0.5, 0, w * 0.66, h * 0.2]);
    for (let i = 0; i < 9; i++) rr(g, w * (0.1 + i * 0.092), h * 0.54, w * 0.045, h * 0.31, w * 0.02, '#523e2a');
  }],
  hangar: [5200, 0.5, (g, w, h, v) => {
    const col = ['#8e9aa8', '#7c8a78', '#a39985'][v % 3];
    g.fillStyle = vGrad(g, 0, h, tint(col, 1.18), col, tint(col, 0.78));
    g.beginPath(); g.ellipse(w * 0.5, h, w * 0.5, h, 0, Math.PI, 0); g.fill();
    g.fillStyle = '#2c323d'; g.beginPath(); g.ellipse(w * 0.5, h, w * 0.36, h * 0.72, 0, Math.PI, 0); g.fill();
    g.strokeStyle = 'rgba(255,255,255,0.22)'; g.lineWidth = w * 0.007;
    for (let i = 1; i < 6; i++) { g.beginPath(); g.ellipse(w * 0.5, h, w * 0.5 * i / 6 + w * 0.2, h, 0, Math.PI, 0); g.stroke(); }
  }],
  plane: [3200, 0.45, (g, w, h, v) => {
    const c = ['#e4372e', '#ffd23f', '#3f7de0', '#f4f4f4'][v % 4];
    g.fillStyle = '#2d313d'; g.fillRect(w * 0.3, h * 0.7, w * 0.024, h * 0.25);
    el(g, w * 0.31, h * 0.92, h * 0.085, h * 0.085, '#15171e'); el(g, w * 0.86, h * 0.9, h * 0.052, h * 0.052, '#15171e');
    g.fillStyle = vGrad(g, h * 0.4, h * 0.75, tint(c, 1.18), c, tint(c, 0.78));
    g.beginPath(); g.ellipse(w * 0.45, h * 0.58, w * 0.4, h * 0.16, -0.04, 0, 6.3); g.fill();
    po(g, c, [w * 0.78, h * 0.55, w * 0.97, h * 0.14, w, h * 0.2, w * 0.92, h * 0.62]);
    rr(g, w * 0.12, h * 0.29, w * 0.5, h * 0.085, h * 0.04, '#f5f7fa');
    g.fillStyle = '#3a3d47'; g.fillRect(w * 0.2, h * 0.36, w * 0.014, h * 0.2); g.fillRect(w * 0.5, h * 0.36, w * 0.014, h * 0.2);
    el(g, w * 0.4, h * 0.46, w * 0.055, h * 0.085, '#8ec7f0');
    g.fillStyle = '#5c3d22'; g.fillRect(w * 0.035, h * 0.24, w * 0.018, h * 0.68);
  }],
  sock: [760, 2.6, (g, w, h) => {
    g.fillStyle = '#d7dbe2'; g.fillRect(w * 0.06, 0, w * 0.075, h);
    for (let i = 0; i < 5; i++) po(g, i % 2 ? '#f7f9fc' : '#ff6f14', [w * (0.13 + i * 0.17), h * (0.02 + i * 0.006), w * (0.3 + i * 0.17), h * (0.026 + i * 0.006), w * (0.3 + i * 0.17), h * (0.13 - i * 0.008), w * (0.13 + i * 0.17), h * (0.14 - i * 0.008)]);
  }],
  ctower: [1900, 2.6, (g, w, h) => {
    g.fillStyle = hGrad(g, w * 0.32, w * 0.68, '#d9dfe8', '#9ea6b5'); g.fillRect(w * 0.32, h * 0.25, w * 0.36, h * 0.75);
    po(g, '#2e4c6b', [w * 0.04, h * 0.12, w * 0.96, h * 0.12, w * 0.8, h * 0.27, w * 0.2, h * 0.27]);
    po(g, 'rgba(170,225,255,0.35)', [w * 0.12, h * 0.13, w * 0.42, h * 0.13, w * 0.38, h * 0.25, w * 0.22, h * 0.25]);
    rr(g, w * 0.02, h * 0.07, w * 0.96, h * 0.06, w * 0.03, '#e4372e');
    g.fillStyle = '#8a8f99'; g.fillRect(w * 0.48, 0, w * 0.04, h * 0.08);
    g.fillStyle = '#e4372e'; for (let i = 0; i < 4; i++) g.fillRect(w * 0.32, h * (0.36 + i * 0.16), w * 0.36, h * 0.05);
  }],
  tyres: [760, 0.7, (g, w, h, v) => {
    for (let r = 0; r < 3; r++) for (let c = 0; c < 2; c++) {
      const col = (r + c + v) % 2 ? '#f4f6fa' : '#e0352d';
      rrS(g, w * (0.04 + c * 0.47), h * (0.04 + r * 0.32), w * 0.46, h * 0.3, h * 0.1, vGrad(g, h * (0.04 + r * 0.32), h * (0.34 + r * 0.32), tint(col, 1.15), col, tint(col, 0.78)), '#1b1d24', h * 0.02);
    }
  }],
  cone: [320, 1.3, (g, w, h) => {
    po(g, '#ff6e14', [w * 0.5, 0, w * 0.85, h * 0.88, w * 0.15, h * 0.88]);
    g.fillStyle = '#ffffff'; g.fillRect(w * 0.29, h * 0.38, w * 0.42, h * 0.15);
    rr(g, 0, h * 0.85, w, h * 0.15, h * 0.03, '#e05a0c');
  }],
  hay: [1000, 0.6, (g, w, h) => {
    rr(g, 0, 0, w, h, h * 0.2, vGrad(g, 0, h, '#e8c458', '#bfa03a'));
    g.fillStyle = '#9e7e24'; for (let i = 1; i < 5; i++) g.fillRect(w * i / 5, 0, w * 0.018, h);
    g.fillRect(0, h * 0.45, w, h * 0.06);
  }],
  cabin: [2600, 0.75, (g, w, h) => {
    g.fillStyle = '#7a5230'; g.fillRect(w * 0.08, h * 0.45, w * 0.84, h * 0.55);
    g.fillStyle = '#573920'; for (let i = 0; i < 5; i++) g.fillRect(w * 0.08, h * (0.5 + i * 0.1), w * 0.84, h * 0.024);
    po(g, '#362417', [0, h * 0.5, w * 0.5, 0, w, h * 0.5]);
    po(g, '#4f3622', [w * 0.05, h * 0.48, w * 0.5, h * 0.05, w * 0.5, h * 0.48]);
    rr(g, w * 0.42, h * 0.65, w * 0.16, h * 0.35, w * 0.01, '#332215');
    rr(g, w * 0.16, h * 0.62, w * 0.16, h * 0.16, w * 0.015, '#ffe89c');
    rr(g, w * 0.68, h * 0.62, w * 0.16, h * 0.16, w * 0.015, '#ffe89c');
  }],
  mast: [1700, 2.9, (g, w, h) => {
    const gl = g.createRadialGradient(w * 0.5, h * 0.11, 0, w * 0.5, h * 0.11, w * 0.55);
    gl.addColorStop(0, 'rgba(255,252,225,0.95)'); gl.addColorStop(0.28, 'rgba(255,244,190,0.48)'); gl.addColorStop(1, 'rgba(255,240,180,0)');
    g.fillStyle = gl; g.fillRect(0, 0, w, h * 0.32);
    g.fillStyle = hGrad(g, w * 0.47, w * 0.53, '#7b8396', '#464c59'); g.fillRect(w * 0.475, h * 0.12, w * 0.05, h * 0.88);
    rr(g, w * 0.28, h * 0.082, w * 0.44, h * 0.054, w * 0.02, '#2d3340');
    for (let i = 0; i < 4; i++) el(g, w * (0.34 + i * 0.106), h * 0.11, w * 0.038, w * 0.038, '#fffde8');
  }],
  tower: [3200, 3, (g, w, h, v) => {
    const c = ['#141a3a', '#1b1640', '#102030'][v % 3], l = ['#5ff2ff', '#ff6fd8', '#ffd23f'][v % 3];
    po(g, vGrad(g, 0, h, tint(c, 1.35), c), [w * 0.15, h, w * 0.22, h * 0.08, w * 0.5, 0, w * 0.78, h * 0.08, w * 0.85, h]);
    // glowing neon edge strips
    g.strokeStyle = l; g.lineWidth = w * 0.012; g.globalAlpha = 0.7;
    g.beginPath(); g.moveTo(w * 0.22, h * 0.08); g.lineTo(w * 0.5, 0); g.lineTo(w * 0.78, h * 0.08); g.stroke();
    g.fillStyle = l; g.globalAlpha = 0.88;
    for (let r = 0; r < 22; r++) { let s = (r * 13 + v * 5) % 7; for (let q = 0; q < 5; q++) { s = (s * 5 + 3) % 7; if (s < 4) g.fillRect(w * (0.27 + q * 0.1), h * (0.12 + r * 0.038), w * 0.06, h * 0.014); } }
    g.globalAlpha = 1; g.fillRect(w * 0.49, 0, w * 0.02, h * 0.05); g.fillRect(w * 0.2, h * 0.085, w * 0.6, h * 0.008);
  }],
  arch: [ROAD * 3.3, 0.36, (g, w, h) => {
    // metallic truss pillars
    g.fillStyle = hGrad(g, w * 0.015, w * 0.06, '#5f687a', '#2c313d'); g.fillRect(w * 0.018, 0, w * 0.04, h);
    g.fillStyle = hGrad(g, w * 0.94, w * 0.985, '#5f687a', '#2c313d'); g.fillRect(w * 0.942, 0, w * 0.04, h);
    // red/white pillar chevrons
    for (let k = 0; k < 4; k++) { g.fillStyle = k % 2 ? '#e4372e' : '#f4f6fa'; g.fillRect(w * 0.018, h * (0.62 + k * 0.095), w * 0.04, h * 0.075); g.fillRect(w * 0.942, h * (0.62 + k * 0.095), w * 0.04, h * 0.075); }
    // sleek dark metallic bridge gantry
    rrS(g, 0, 0, w, h * 0.32, h * 0.045, vGrad(g, 0, h * 0.32, '#2a3040', '#121622'), '#667085', h * 0.012);
    // top & bottom racing accent bars
    g.fillStyle = '#e4372e'; g.fillRect(w * 0.015, h * 0.018, w * 0.97, h * 0.028);
    g.fillStyle = '#ffd23f'; g.fillRect(w * 0.015, h * 0.295, w * 0.97, h * 0.022);
    // crisp checkered strip
    const s = h * 0.055;
    for (let r = 0; r < 2; r++) for (let c = 0; c * s < w * 0.96; c++) { g.fillStyle = (r + c) % 2 ? '#f4f6fa' : '#161a24'; g.fillRect(w * 0.02 + c * s, h * 0.052 + r * s, s + 0.8, s); }
    // illuminated marquee banner
    g.fillStyle = '#ffd23f'; g.font = `italic 900 ${h * 0.095}px system-ui, sans-serif`; g.textAlign = 'center'; g.textBaseline = 'middle';
    g.fillText('LAYBY GRAND PRIX', w * 0.5, h * 0.232);
  }],
};

function sprite(t, v) {
  const key = t + (v & 7), c = ART.spr[key]; if (c) return c;
  const d = SPR[t], pw = Math.max(64, Math.min(640, d[0] / 9 | 0)), cv = mk(pw, pw * d[1]);
  d[2](cv.getContext('2d'), cv.width, cv.height, v & 7); cv.ww = d[0]; cv.ar = d[1];
  cv.mips = [cv]; for (let m = 1; m < 5; m++) { const pv = cv.mips[m - 1], c2 = mk(Math.max(2, pv.width >> 1), Math.max(2, pv.height >> 1)), g2 = c2.getContext('2d'); g2.imageSmoothingQuality = 'high'; g2.drawImage(pv, 0, 0, c2.width, c2.height); cv.mips.push(c2); }
  return (ART.spr[key] = cv);
}

// ---- pickups: 1 nitro, 2 oil, 3 shield, 4 firework rocket; 0 = the crate itself
function drawIcon(g, k, s) {
  g.save(); g.translate(s / 2, s / 2); const r = s * 0.42;
  if (k === 0) {
    g.rotate(0.1);
    rrS(g, -r * 0.88, -r * 0.88, r * 1.76, r * 1.76, r * 0.26, vGrad(g, -r, r, '#ffc233', '#f07b11'), '#7a3500', r * 0.08);
    rrS(g, -r * 0.68, -r * 0.68, r * 1.36, r * 1.36, r * 0.16, vGrad(g, -r * 0.7, r * 0.7, '#fff08a', '#ffd033'), '#e87a10', r * 0.07);
    rr(g, -r * 0.56, -r * 0.58, r * 1.12, r * 0.22, r * 0.1, 'rgba(255,255,255,0.55)');
    g.fillStyle = '#1b1f2b'; g.font = `italic 900 ${r * 1.16}px system-ui, sans-serif`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText('L', 0, r * 0.07);
  }
  if (k === 1) {
    rrS(g, -r * 0.42, -r * 0.52, r * 0.84, r * 1.44, r * 0.34, hGrad(g, -r * 0.42, r * 0.42, '#5ca8ff', '#2563eb', '#173d99'), '#0f1c3d', r * 0.07);
    rrS(g, -r * 0.22, -r * 0.88, r * 0.44, r * 0.42, r * 0.1, hGrad(g, -r * 0.22, r * 0.22, '#eef2f7', '#8f99ad'), '#1b1f2b', r * 0.06);
    g.fillStyle = '#ffffff'; g.fillRect(-r * 0.39, -r * 0.1, r * 0.78, r * 0.42);
    po(g, '#ff8c1a', [-r * 0.1, -r * 0.06, r * 0.18, -r * 0.06, 0, r * 0.09, r * 0.16, r * 0.09, -r * 0.16, r * 0.33, -r * 0.02, r * 0.14, -r * 0.18, r * 0.14]);
  }
  if (k === 2) {
    el(g, 0, r * 0.48, r * 0.96, r * 0.38, '#12131a');
    el(g, -r * 0.26, r * 0.4, r * 0.28, r * 0.09, 'rgba(165,130,255,0.45)');
    g.fillStyle = vGrad(g, -r * 0.9, r * 0.45, '#3b3452', '#101118');
    g.beginPath(); g.moveTo(0, -r * 0.92); g.bezierCurveTo(r * 0.62, -r * 0.1, r * 0.46, r * 0.42, 0, r * 0.42); g.bezierCurveTo(-r * 0.46, r * 0.42, -r * 0.62, -r * 0.1, 0, -r * 0.92); g.fill();
    el(g, -r * 0.15, r * 0.02, r * 0.09, r * 0.2, 'rgba(255,255,255,0.42)');
  }
  if (k === 3) {
    const gr = g.createRadialGradient(-r * 0.32, -r * 0.32, r * 0.08, 0, 0, r);
    gr.addColorStop(0, 'rgba(240,253,255,0.98)'); gr.addColorStop(0.55, 'rgba(80,210,255,0.62)'); gr.addColorStop(1, 'rgba(42,128,255,0.92)');
    g.fillStyle = gr; g.beginPath(); g.arc(0, 0, r, 0, 6.3); g.fill();
    g.strokeStyle = '#e8fbff'; g.lineWidth = r * 0.09; g.stroke();
    el(g, -r * 0.34, -r * 0.38, r * 0.24, r * 0.13, 'rgba(255,255,255,0.88)');
  }
  if (k === 4) {
    g.rotate(0.58);
    g.fillStyle = '#99733c'; g.fillRect(-r * 0.045, r * 0.55, r * 0.09, r * 0.55);
    rrS(g, -r * 0.26, -r * 0.5, r * 0.52, r * 1.08, r * 0.09, hGrad(g, -r * 0.26, r * 0.26, '#ff6259', '#dc2b24', '#9e1915'), '#201014', r * 0.06);
    po(g, '#ffd23f', [-r * 0.34, -r * 0.48, 0, -r * 1.08, r * 0.34, -r * 0.48]);
    g.fillStyle = '#fff'; g.fillRect(-r * 0.24, -r * 0.2, r * 0.48, r * 0.14); g.fillRect(-r * 0.24, r * 0.1, r * 0.48, r * 0.14);
    po(g, '#ff9f1c', [-r * 0.22, r * 0.58, r * 0.22, r * 0.58, 0, r * 1.06]);
    po(g, '#fff6a6', [-r * 0.11, r * 0.58, r * 0.11, r * 0.58, 0, r * 0.85]);
  }
  g.restore();
}
function buildIcons() { for (let k = 0; k < 5; k++) { const c = mk(128, 128); drawIcon(c.getContext('2d'), k, 128); ART.icon[k] = c; } }

// ---- the far background: half a turn of sky and skyline, drawn once per circuit and scrolled by heading
function buildPano(def, pw, ph, hy) {
  const c = mk(pw, ph), g = c.getContext('2d'), r = rng(def.seed * 7 + 1);
  const sk = g.createLinearGradient(0, 0, 0, hy);
  sk.addColorStop(0, def.sky[0]);
  sk.addColorStop(0.65, def.sky[1]);
  sk.addColorStop(1, def.haze || def.sky[1]);
  g.fillStyle = sk; g.fillRect(0, 0, pw, ph);

  const ridge = (base, amp, col, n, rough, hiCol) => {
    const pts = [];
    const ph0 = r() * 6, ph1 = r() * 6;
    for (let x = 0; x <= pw; x += 4) {
      const a = x / pw * 6.2832;
      const y = hy - base - amp * (0.5 + 0.5 * Math.sin(a * n + ph0)) * (0.6 + 0.4 * Math.sin(a * (n * 2 + 1) + ph1)) - rough * Math.abs(Math.sin(a * n * 7 + ph0));
      pts.push(x, y);
    }
    g.fillStyle = hiCol ? vGrad(g, hy - base - amp - rough, hy, hiCol, col) : col;
    g.beginPath(); g.moveTo(0, ph);
    for (let i = 0; i < pts.length; i += 2) g.lineTo(pts[i], pts[i + 1]);
    g.lineTo(pw, ph); g.fill();
  };

  if (def.night) {
    // starry night sky + subtle nebula band + crescent moon with halo
    for (let i = 0; i < 260; i++) {
      g.fillStyle = `rgba(255,255,255,${0.25 + r() * 0.75})`;
      const s = 0.8 + r() * 1.8;
      g.fillRect(r() * pw, r() * hy * 0.88, s, s);
    }
    const mg = g.createRadialGradient(pw * 0.3, hy * 0.28, hy * 0.05, pw * 0.3, hy * 0.28, hy * 0.28);
    mg.addColorStop(0, 'rgba(246,241,214,0.32)'); mg.addColorStop(1, 'rgba(246,241,214,0)');
    g.fillStyle = mg; g.fillRect(pw * 0.1, 0, pw * 0.4, hy * 0.65);
    el(g, pw * 0.3, hy * 0.28, hy * 0.09, hy * 0.09, '#f8f3da');
    el(g, pw * 0.3 + hy * 0.036, hy * 0.26, hy * 0.08, hy * 0.08, def.sky[0]);
  } else {
    // warm sun with layered atmospheric bloom
    const sx = pw * 0.72, sy = hy * 0.28;
    const sg = g.createRadialGradient(sx, sy, hy * 0.04, sx, sy, hy * 0.35);
    sg.addColorStop(0, 'rgba(255,253,235,0.95)'); sg.addColorStop(0.22, 'rgba(255,244,195,0.45)'); sg.addColorStop(1, 'rgba(255,240,190,0)');
    g.fillStyle = sg; g.fillRect(sx - hy * 0.35, 0, hy * 0.7, hy * 0.7);
    el(g, sx, sy, hy * 0.075, hy * 0.075, '#fffef2');
    // volumetric layered clouds
    for (let i = 0; i < 11; i++) {
      const x = r() * pw, y = hy * (0.14 + r() * 0.42), s = hy * (0.045 + r() * 0.06);
      for (const X of [x, x - pw, x + pw]) {
        el(g, X, y + s * 0.12, s * 2.3, s * 0.52, 'rgba(180,205,232,0.45)');
        el(g, X, y, s * 2.2, s * 0.56, 'rgba(255,255,255,0.88)');
        el(g, X - s * 0.9, y - s * 0.28, s * 1.15, s * 0.58, 'rgba(255,255,255,0.92)');
        el(g, X + s * 0.8, y - s * 0.38, s * 1.25, s * 0.66, 'rgba(255,255,255,0.95)');
      }
    }
  }

  const f = def.far;
  if (f === 'riviera') {
    ridge(hy * 0.12, hy * 0.42, '#7b9ab3', 2, hy * 0.02, '#a8c2d6');
    ridge(hy * 0.02, hy * 0.26, '#658c75', 3, hy * 0.015, '#8bb399');
    for (let i = 0; i < 100; i++) {
      const x = r() * pw, w = pw * (0.004 + r() * 0.008), h = hy * (0.03 + r() * 0.12);
      g.fillStyle = ['#f5dcc0', '#f7caa6', '#f5e6cc', '#ebb89a', '#fff8ee'][r() * 5 | 0];
      g.fillRect(x, hy - h, w, h); g.fillStyle = '#c45f3e'; g.fillRect(x, hy - h, w, 2.5);
    }
  }
  if (f === 'park') {
    ridge(hy * 0.04, hy * 0.22, '#8daec4', 2, 0, '#b5cfe0');
    ridge(0, hy * 0.11, '#398645', 5, hy * 0.035, '#4da358');
    ridge(0, hy * 0.05, '#276e34', 9, hy * 0.03);
  }
  if (f === 'field') {
    ridge(0, hy * 0.08, '#95ab94', 3, 0, '#b5c9b3');
    ridge(0, hy * 0.035, '#668d57', 7, hy * 0.015);
    for (let i = 0; i < 12; i++) { const x = r() * pw, w = pw * 0.02; g.fillStyle = '#8b96a6'; g.beginPath(); g.ellipse(x, hy, w, hy * 0.032, 0, Math.PI, 0); g.fill(); }
  }
  if (f === 'alps') {
    ridge(hy * 0.14, hy * 0.5, '#8fa6ba', 3, hy * 0.055, '#eef5fa');
    ridge(hy * 0.05, hy * 0.3, '#527a68', 4, hy * 0.03, '#729e89');
    ridge(0, hy * 0.14, '#245e34', 7, hy * 0.05);
  }
  if (f === 'dunes') {
    ridge(hy * 0.02, hy * 0.17, '#34264d', 3, 0, '#4c386e');
    ridge(0, hy * 0.08, '#4f3a63', 5, 0);
    for (let i = 0; i < 30; i++) {
      const x = r() * pw, w = pw * (0.006 + r() * 0.011), h = hy * (0.07 + r() * 0.32);
      g.fillStyle = '#0e1433'; g.fillRect(x, hy - h, w, h);
      const col = ['#5ff2ff', '#ff6fd8', '#ffd23f'][i % 3];
      g.fillStyle = col; g.fillRect(x, hy - h, w, 2);
      for (let y = 5; y < h - 3; y += 6) if (r() < 0.72) g.fillRect(x + 2, hy - h + y, w - 4, 2);
    }
  }
  const hz = g.createLinearGradient(0, hy * 0.72, 0, hy); hz.addColorStop(0, 'rgba(255,255,255,0)'); hz.addColorStop(1, def.haze);
  g.globalAlpha = 0.62; g.fillStyle = hz; g.fillRect(0, hy * 0.72, pw, hy * 0.28); g.globalAlpha = 1;
  return c;
}
