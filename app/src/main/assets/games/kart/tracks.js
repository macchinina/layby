// Layby Grand Prix: the circuits.
// A circuit is written as turtle steps (straights and arcs, in units of 1000) with markers for scenery zones,
// heights and crate rows. The builder closes the loop by stretching the straights marked adjustable, cuts it
// into road segments and dresses it with walls and roadside objects. All layouts and names are original.
'use strict';
const SEG = 200, ROAD = 1600, LAPS = 3;
function rng(seed) { let s = seed >>> 0; return () => (s = (s * 1664525 + 1013904223) >>> 0) / 4294967296; }

// Roadside rule: [sprite, side L|R|B, every n segments, xMin, xMax, chance, scaleMin, scaleMax]
const TRACKS = [
  {
    id: 'rocca', name: 'Rocca Marina', seed: 11, start: 16, far: 'riviera', night: false,
    sky: ['#2f8fe0', '#bfe6ff'], haze: '#d9eefc',
    road: ['#5b5f6b', '#555965'], rumble: ['#e23b3b', '#f4f4f4'], lane: '#e9e9e9',
    path: [['z', 'grid'], ['s', 46, 1], ['box'], ['c', 50, 7], ['s', 6], ['c', -70, 9], ['z', 'climb'], ['h', 0], ['s', 50], ['box'], ['c', -30, 14], ['s', 8], ['h', 9],
      ['z', 'casino'], ['c', 110, 8], ['s', 19, 1], ['c', 60, 7], ['h', 6.5], ['z', 'city'], ['s', 10], ['c', -180, 4.6], ['s', 8], ['box'], ['c', 90, 6], ['s', 8], ['c', 90, 7], ['h', 2.2], ['s', 6],
      ['z', 'tunnel'], ['c', 90, 30], ['s', 10], ['z', 'harbour'], ['h', 0.4], ['s', 14], ['box'], ['c', -35, 6], ['c', 70, 6], ['c', -35, 6], ['s', 6], ['c', -30, 10], ['s', 46, 1],
      ['c', -40, 7], ['s', 5], ['c', 80, 7], ['s', 5], ['c', -40, 7], ['z', 'city'], ['s', 12], ['c', 100, 5], ['s', 7], ['h', 0], ['c', 80, 6]],
    zones: {
      grid: { g: ['#8a8f99', '#858a94'], lim: 1.3, wall: { x: 2.5, L: [2600, 5200], R: [0, 0], cols: ['#f2d9b8', '#f6c9a4', '#f3e3c9', '#e9b79a', '#f7e7d2'], block: 7, gap: 0.12 }, rail: 1,
        deco: [['stand', 'R', 14, 3.5, 3.5, 1, 1, 1], ['palm', 'L', 9, 1.7, 1.9, 0.8, 0.9, 1.2], ['flag', 'R', 7, 1.5, 1.5, 1, 1, 1]] },
      climb: { g: ['#8a8f99', '#858a94'], lim: 1.3, wall: { x: 1.9, L: [2800, 6500], R: [2400, 5200], cols: ['#f2d9b8', '#f6c9a4', '#f3e3c9', '#e9b79a', '#f7e7d2', '#e8cfd0'], block: 6, gap: 0.08 }, rail: 1,
        deco: [['lampst', 'B', 12, 1.55, 1.55, 1, 1, 1], ['board', 'R', 67, 2.5, 2.5, 0.8, 0.7, 0.7]] },
      casino: { g: ['#c9b89a', '#c2b192'], lim: 1.3, rail: 1,
        deco: [['casino', 'L', 40, 5.4, 5.4, 1, 1, 1], ['palm', 'B', 5, 1.6, 2.4, 0.9, 1, 1.4], ['fountain', 'R', 31, 2.6, 2.6, 1, 1, 1], ['bush', 'B', 3, 1.5, 3.5, 0.7, 0.7, 1.2], ['hotel', 'R', 26, 5.5, 6, 1, 1, 1.2]] },
      city: { g: ['#8a8f99', '#858a94'], lim: 1.3, wall: { x: 1.7, L: [2600, 6000], R: [2600, 6000], cols: ['#f2d9b8', '#f6c9a4', '#f3e3c9', '#e9b79a', '#f7e7d2', '#e8cfd0'], block: 6, gap: 0.1 }, rail: 1,
        deco: [['lampst', 'B', 11, 1.5, 1.5, 1, 1, 1], ['palm', 'B', 13, 1.5, 1.6, 0.4, 0.8, 1]] },
      tunnel: { g: ['#3a3d47', '#373a44'], lim: 1.22, tunnel: 1, wall: { x: 1.34, L: [3600, 3600], R: [3600, 3600], cols: ['#4b4e5a'], block: 4, gap: 0 }, deco: [] },
      harbour: { g: ['#8a8f99', '#858a94'], lim: 1.3, water: 'L', rail: 1, wall: { x: 2.3, L: [0, 0], R: [2200, 4800], cols: ['#f2d9b8', '#f6c9a4', '#f3e3c9', '#f7e7d2'], block: 7, gap: 0.3 },
        deco: [['yacht', 'L', 9, 4, 7, 0.75, 0.8, 1.6], ['palm', 'R', 8, 1.55, 1.7, 0.8, 0.9, 1.2], ['lampst', 'L', 10, 1.5, 1.5, 1, 1, 1], ['stand', 'R', 45, 3.5, 3.5, 0.6, 0.8, 0.8], ['board', 'L', 67, 2.5, 2.5, 0.8, 0.7, 0.7]] },
    },
  },
  {
    id: 'parco', name: 'Parco Lampo', seed: 23, start: 30, far: 'park', night: false,
    sky: ['#4d9be0', '#d6ecf7'], haze: '#dcebd6',
    road: ['#62656c', '#5c5f66'], rumble: ['#e23b3b', '#f4f4f4'], lane: '#f0f0f0',
    path: [['z', 'grid'], ['h', 0], ['s', 80, 1], ['box'], ['c', 60, 5], ['c', -60, 5], ['z', 'woods'], ['s', 6], ['c', 100, 22], ['h', 1], ['s', 10], ['box'], ['c', -50, 6], ['c', 50, 6], ['s', 10],
      ['c', 55, 10], ['s', 10], ['c', 50, 9], ['h', 2.5], ['s', 46, 1], ['box'], ['h', 0.5], ['c', -40, 9], ['c', 50, 10], ['c', -35, 12], ['z', 'open'], ['s', 30, 1], ['box'], ['h', 0], ['c', 180, 25], ['z', 'grid']],
    zones: {
      grid: { g: ['#3f9a3c', '#399236'], lim: 2.1, deco: [['stand', 'B', 15, 3.5, 3.5, 1, 1, 1], ['flag', 'B', 6, 1.5, 1.5, 1, 1, 1], ['tree', 'B', 4, 5, 9, 0.9, 1, 1.6], ['board', 'L', 67, 2.5, 2.5, 0.8, 0.7, 0.7]] },
      woods: { g: ['#3a8f38', '#358733'], lim: 2.1, deco: [['tree', 'B', 2, 2.7, 3.6, 0.85, 1, 1.7], ['tree', 'B', 3, 4, 8, 0.9, 1.2, 2], ['bush', 'B', 5, 1.5, 1.9, 0.5, 0.7, 1], ['tyres', 'B', 29, 1.45, 1.45, 0.6, 1, 1]] },
      open: { g: ['#46a340', '#409b3a'], lim: 2.1, deco: [['tree', 'B', 5, 3, 9, 0.8, 1, 1.8], ['board', 'B', 83, 2.5, 2.5, 0.8, 0.7, 0.7], ['bush', 'B', 4, 1.6, 2.6, 0.5, 0.7, 1], ['villa', 'L', 120, 7, 7, 1, 1, 1]] },
    },
  },
  {
    id: 'field', name: 'Windsock Field', seed: 37, start: 14, far: 'field', night: false,
    sky: ['#6f8fb5', '#dfe6ea'], haze: '#e3e8e6',
    road: ['#6a6d72', '#63666b'], rumble: ['#2d6fd6', '#f4f4f4'], lane: '#f5d94a',
    path: [['z', 'grid'], ['h', 0], ['s', 30, 1], ['box'], ['c', 80, 14], ['z', 'apron'], ['s', 20], ['c', -50, 9], ['c', 60, 9], ['c', -60, 9], ['c', 50, 10], ['s', 30, 1], ['box'], ['c', 110, 10], ['z', 'grass'], ['s', 58, 1],
      ['c', -70, 6], ['s', 4], ['c', 150, 15], ['s', 52, 1], ['box'], ['c', 55, 16], ['z', 'apron'], ['s', 22], ['c', -50, 7], ['c', 85, 8], ['z', 'grid']],
    zones: {
      grid: { g: ['#7fae4e', '#78a748'], lim: 2.2, deco: [['stand', 'L', 15, 3.5, 3.5, 1, 1, 1], ['ctower', 'R', 60, 3.4, 3.4, 1, 1, 1], ['flag', 'B', 6, 1.5, 1.5, 1, 1, 1], ['hangar', 'R', 21, 5, 5.5, 0.8, 1, 1]] },
      apron: { g: ['#8fb457', '#88ad51'], lim: 2.2, deco: [['hangar', 'B', 23, 4.5, 6, 0.7, 1, 1.2], ['plane', 'B', 17, 3.1, 4, 0.6, 1, 1], ['sock', 'B', 19, 1.7, 1.9, 0.6, 1, 1], ['tyres', 'B', 9, 1.45, 1.45, 0.5, 1, 1], ['cone', 'B', 4, 1.3, 1.3, 0.5, 1, 1]] },
      grass: { g: ['#7fae4e', '#78a748'], lim: 2.2, deco: [['hay', 'B', 6, 1.5, 2.2, 0.6, 1, 1.2], ['sock', 'B', 31, 1.8, 1.8, 0.7, 1, 1], ['tree', 'B', 9, 5, 9, 0.6, 1, 1.5], ['plane', 'L', 43, 3.5, 3.5, 0.8, 1, 1], ['board', 'R', 67, 2.5, 2.5, 0.8, 0.7, 0.7]] },
    },
  },
  {
    id: 'pine', name: 'Black Pine Ridge', seed: 41, start: 9, scale: 0.88, far: 'alps', night: false,
    sky: ['#3b79b8', '#cfe2e8'], haze: '#cfdcd6',
    road: ['#55585f', '#4f5259'], rumble: ['#e2a23b', '#f4f4f4'], lane: '#e9e9e9',
    path: [['z', 'grid'], ['h', 3], ['s', 22, 1], ['h', 3.6], ['c', 150, 5], ['z', 'forest'], ['s', 43], ['box'], ['h', -2.5], ['c', -30, 8], ['c', 55, 8], ['c', -25, 10], ['h', 4], ['s', 86, 1], ['box'], ['h', 11],
      ['c', 70, 6], ['c', -70, 6], ['s', 10], ['c', 100, 10], ['h', 10], ['s', 4], ['c', 60, 8], ['s', 12], ['box'], ['h', 6], ['c', -110, 13], ['s', 10], ['c', 50, 8], ['h', 2], ['s', 6],
      ['c', 70, 9], ['h', -1], ['s', 6], ['c', 40, 12], ['s', 62, 1], ['box'], ['h', 1.5], ['c', -20, 25], ['s', 46, 1], ['h', 2.6], ['c', 70, 5], ['c', -75, 5], ['s', 6], ['z', 'grid'], ['c', 25, 10]],
    zones: {
      grid: { g: ['#2f7a3a', '#2a7235'], lim: 2.1, deco: [['stand', 'L', 15, 3.5, 3.5, 1, 1, 1], ['flag', 'B', 6, 1.5, 1.5, 1, 1, 1], ['pine', 'B', 2, 3.6, 9, 0.9, 1, 1.8], ['cabin', 'R', 31, 3, 3, 1, 1, 1]] },
      forest: { g: ['#2b7337', '#276b33'], lim: 2.1, deco: [['pine', 'B', 2, 2.3, 3.4, 0.85, 0.9, 1.6], ['pine', 'B', 3, 3.6, 9, 0.9, 1.2, 2.2], ['rock', 'B', 17, 2.0, 2.4, 0.5, 0.8, 1.4], ['cabin', 'B', 71, 3.2, 4, 0.7, 1, 1], ['board', 'B', 83, 2.5, 2.5, 0.8, 0.7, 0.7]] },
    },
  },
  {
    id: 'dune', name: 'Dune Lights', seed: 53, start: 22, scale: 1.12, far: 'dunes', night: true,
    sky: ['#070b24', '#2a2350'], haze: '#3a2f5c',
    road: ['#3c3f4c', '#373a47'], rumble: ['#29c7d6', '#f4f4f4'], lane: '#f5f5f5',
    path: [['z', 'grid'], ['h', 0], ['s', 36, 1], ['box'], ['c', -110, 6], ['z', 'sand'], ['s', 14], ['c', 60, 6], ['c', -100, 7], ['h', 1.5], ['s', 85, 1], ['box'], ['h', 0], ['c', -140, 5], ['z', 'marina'], ['s', 24, 1], ['box'],
      ['c', 75, 6], ['s', 10], ['c', -75, 7], ['h', 0], ['s', 15, 1], ['box'], ['z', 'sand'], ['h', 2], ['c', -90, 12], ['c', 50, 8], ['s', 14, 1], ['h', 0.5], ['c', -30, 20], ['z', 'grid']],
    zones: {
      grid: { g: ['#8a744f', '#84704b'], lim: 2.1, deco: [['stand', 'B', 15, 3.5, 3.5, 1, 1, 1], ['mast', 'B', 8, 1.6, 1.6, 1, 1, 1], ['flag', 'B', 6, 1.45, 1.45, 1, 1, 1], ['tower', 'L', 64, 6, 6, 1, 1, 1]] },
      sand: { g: ['#9a8256', '#947c51'], lim: 2.1, deco: [['mast', 'B', 9, 1.6, 1.6, 1, 1, 1], ['palm', 'B', 7, 1.9, 4, 0.5, 0.9, 1.4], ['rock', 'B', 6, 2, 7, 0.6, 0.8, 1.6], ['board', 'B', 83, 2.5, 2.5, 0.8, 0.7, 0.7], ['dune', 'B', 11, 5, 10, 0.7, 1, 2]] },
      marina: { g: ['#8a744f', '#84704b'], lim: 2.1, deco: [['mast', 'B', 8, 1.6, 1.6, 1, 1, 1], ['tower', 'B', 35, 5, 7, 0.9, 0.8, 1.3], ['palm', 'B', 4, 1.7, 2.2, 0.8, 1, 1.3], ['stand', 'R', 44, 3.5, 3.5, 0.7, 0.8, 0.8]] },
    },
  },
];

function buildTrack(def) {
  const D2R = Math.PI / 180, K = 1000 * (def.scale || 1), pcs = [], adj = [];
  let h = 0, px = 0, py = 0, turn = 0;
  for (const p of def.path) {
    if (p[0] === 's') { const pc = { t: 's', len: p[1] * K, h }; pcs.push(pc); if (p[2]) adj.push(pc); px += Math.cos(h) * pc.len; py += Math.sin(h) * pc.len; }
    else if (p[0] === 'c') {
      const a = p[1] * D2R, r = p[2] * K, sg = Math.sign(a), cx = px - Math.sin(h) * r * sg, cy = py + Math.cos(h) * r * sg;
      pcs.push({ t: 'c', a, r, h, len: Math.abs(a) * r, cx, cy, sg }); h += a; turn += p[1];
      px = cx + Math.sin(h) * r * sg; py = cy - Math.cos(h) * r * sg;
    } else pcs.push({ t: 'm', m: p });
  }
  if (Math.abs(Math.abs(turn) - 360) > 0.01) throw new Error(def.id + ': turns add up to ' + turn);
  // Close the loop: the smallest change to the adjustable straights that brings the end back to the start.
  let a11 = 0, a12 = 0, a22 = 0;
  for (const pc of adj) { const c = Math.cos(pc.h), s = Math.sin(pc.h); a11 += c * c; a12 += c * s; a22 += s * s; }
  const det = a11 * a22 - a12 * a12, l1 = (-px * a22 + py * a12) / det, l2 = (px * a12 - py * a11) / det;
  for (const pc of adj) { pc.len += Math.cos(pc.h) * l1 + Math.sin(pc.h) * l2; if (pc.len < 3000) throw new Error(def.id + ': a straight shrank to ' + pc.len); }
  let total = 0; for (const pc of pcs) if (pc.t !== 'm') total += pc.len;
  const n = Math.round(total / SEG), step = total / n;
  const X = new Float64Array(n), Y = new Float64Array(n), Hd = new Float64Array(n), marks = [];
  let dist = 0, next = 0, k = 0; px = 0; py = 0;
  for (const pc of pcs) {
    if (pc.t === 'm') { marks.push({ m: pc.m, i: Math.min(n - 1, Math.round(dist / step)) % n }); continue; }
    if (pc.t === 'c') { pc.cx = px - Math.sin(pc.h) * pc.r * pc.sg; pc.cy = py + Math.cos(pc.h) * pc.r * pc.sg; } // the straights before it may have changed
    while (next < dist + pc.len - 1e-6 && k < n) {
      const s = next - dist;
      if (pc.t === 's') { X[k] = px + Math.cos(pc.h) * s; Y[k] = py + Math.sin(pc.h) * s; Hd[k] = pc.h; }
      else { const hh = pc.h + pc.sg * s / pc.r; X[k] = pc.cx + Math.sin(hh) * pc.r * pc.sg; Y[k] = pc.cy - Math.cos(hh) * pc.r * pc.sg; Hd[k] = hh; }
      k++; next += step;
    }
    if (pc.t === 's') { px += Math.cos(pc.h) * pc.len; py += Math.sin(pc.h) * pc.len; }
    else { const hh = pc.h + pc.a; px = pc.cx + Math.sin(hh) * pc.r * pc.sg; py = pc.cy - Math.cos(hh) * pc.r * pc.sg; }
    dist += pc.len;
  }
  // Curve per segment, eased in and out
  let cv = new Float64Array(n);
  for (let i = 0; i < n; i++) { let d = Hd[(i + 1) % n] - Hd[i]; while (d > Math.PI) d -= 2 * Math.PI; while (d < -Math.PI) d += 2 * Math.PI; cv[i] = d * SEG; }
  const smooth = (a, r) => { const o = new Float64Array(n); for (let i = 0; i < n; i++) { let s = 0; for (let j = -r; j <= r; j++) s += a[(i + j + n * 4) % n]; o[i] = s / (2 * r + 1); } return o; };
  cv = smooth(smooth(cv, 4), 3);
  // Heights from the keyframes
  let el = new Float64Array(n);
  const hk = marks.filter(m => m.m[0] === 'h').map(m => [m.i, m.m[1] * K]).sort((a, b) => a[0] - b[0]);
  if (hk.length > 1) for (let q = 0; q < hk.length; q++) {
    const A = hk[q], B = hk[(q + 1) % hk.length], span = ((B[0] - A[0] + n) % n) || n;
    for (let j = 0; j < span; j++) el[(A[0] + j) % n] = A[1] + (B[1] - A[1]) * (1 - Math.cos(Math.PI * j / span)) / 2;
  }
  el = smooth(smooth(el, 8), 6);
  const s0 = Math.round(def.start * 1000 / step), at = i => (i + s0) % n, back = i => (i - s0 + n * 2) % n;
  const segs = new Array(n); let bh = 0;
  for (let i = 0; i < n; i++) {
    const j = at(i);
    segs[i] = { i, mx: X[j], my: Y[j], hd: Hd[j], bh, curve: cv[j], y: el[j], c: (i / 3 | 0) % 2, g: 0, lim: 2.2, tun: false, wat: 0, rail: false,
      wl: 0, wr: 0, wlc: '', wrc: '', wld: '', wrd: '', wx: 1.7, spr: null, box: false, cn: 0, cf: 0, cm: 0, slope: 0 };
    bh += cv[j] / SEG;
  }
  for (let i = 0; i < n; i++) {
    const s = segs[i]; let a = 0, b = 0, m = 0;
    for (let j = 2; j < 16; j++) a += segs[(i + j) % n].curve;
    for (let j = 26; j < 62; j++) b += segs[(i + j) % n].curve;
    for (let j = 0; j < 34; j++) { const c = Math.abs(segs[(i + j) % n].curve) * (1 - j / 60); if (c > m) m = c; }
    s.cn = a / 14; s.cf = b / 36; s.cm = m; s.slope = (segs[(i + 1) % n].y - s.y) / SEG;
  }
  // Zones, walls and roadside objects
  const zm = marks.filter(m => m.m[0] === 'z').map(m => [back(m.i), m.m[1]]).sort((a, b) => a[0] - b[0]);
  const zoneOf = i => { let z = zm[zm.length - 1][1]; for (const m of zm) if (m[0] <= i) z = m[1]; return z; };
  const rnd = rng(def.seed), grounds = [], gi = g => { let x = grounds.findIndex(q => q[0] === g[0]); if (x < 0) { grounds.push(g); x = grounds.length - 1; } return x; };
  const shade = (hex, f) => { const v = parseInt(hex.slice(1), 16), c = q => Math.max(0, Math.min(255, Math.round(((v >> q) & 255) * f))); return 'rgb(' + c(16) + ',' + c(8) + ',' + c(0) + ')'; };
  const blocks = {};
  const block = (zn, w, side, i) => {
    const key = zn + side + (i / w.block | 0);
    if (!blocks[key]) { const r = w[side], hgt = r[1] <= 0 || rnd() < w.gap ? 0 : r[0] + rnd() * (r[1] - r[0]), col = w.cols[rnd() * w.cols.length | 0]; blocks[key] = { h: hgt, c: col, d: shade(col, 0.8) }; }
    return blocks[key];
  };
  for (let i = 0; i < n; i++) {
    const s = segs[i], zn = zoneOf(i), Z = def.zones[zn];
    s.g = gi(Z.g); s.lim = Z.lim || 2.2; s.tun = !!Z.tunnel; s.wat = Z.water === 'L' ? -1 : Z.water === 'R' ? 1 : 0; s.rail = !!Z.rail;
    if (Z.wall) { const l = block(zn, Z.wall, 'L', i), r = block(zn, Z.wall, 'R', i); s.wx = Z.wall.x; s.wl = l.h; s.wlc = l.c; s.wld = l.d; s.wr = r.h; s.wrc = r.c; s.wrd = r.d; }
    if (i < 6 || i > n - 40) continue; // keep the grid clear
    for (const d of Z.deco) for (const side of (d[1] === 'B' ? [-1, 1] : [d[1] === 'L' ? -1 : 1])) {
      if ((i + (side > 0 ? d[2] >> 1 : 0)) % d[2] !== 0 || rnd() > d[5]) continue;
      (s.spr = s.spr || []).push({ t: d[0], x: side * (d[3] + rnd() * (d[4] - d[3])), s: d[6] + rnd() * (d[7] - d[6]), v: rnd() * 8 | 0 });
    }
  }
  (segs[0].spr = segs[0].spr || []).push({ t: 'arch', x: 0, s: 1, v: 0 });
  // Crate rows
  const boxes = [];
  for (const m of marks) if (m.m[0] === 'box') { const i = back(m.i), wide = segs[i].lim > 1.5; segs[i].box = true; for (const x of (wide ? [-0.75, -0.25, 0.25, 0.75] : [-0.6, 0, 0.6])) boxes.push({ seg: i, z: i * SEG + SEG / 2, x, t: 0 }); }
  // Map outline, fitted to a unit square
  let x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9;
  for (let i = 0; i < n; i++) { x0 = Math.min(x0, X[i]); x1 = Math.max(x1, X[i]); y0 = Math.min(y0, Y[i]); y1 = Math.max(y1, Y[i]); }
  const sc = 1 / Math.max(x1 - x0, y1 - y0), ox = (1 - (x1 - x0) * sc) / 2, oy = (1 - (y1 - y0) * sc) / 2;
  for (const s of segs) { s.mx = (s.mx - x0) * sc + ox; s.my = (s.my - y0) * sc + oy; }
  return { def, id: def.id, name: def.name, n, len: n * SEG, segs, boxes, grounds, aspect: (y1 - y0) / (x1 - x0) };
}
const _built = {};
function getTrack(i) { return _built[i] || (_built[i] = buildTrack(TRACKS[i])); }
if (typeof module !== 'undefined') module.exports = { TRACKS, buildTrack, SEG, ROAD };
