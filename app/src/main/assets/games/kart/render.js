// Layby Grand Prix: the road. Classic arcade pseudo-3D: the lap is a strip of segments, each projected to a
// screen row and painted from the horizon towards the camera, so hills, walls and the tunnel cover what is behind them.
'use strict';
const DD = 150, NEAR = 260, CAMH = 980, CAMD = 1950, HORI = 0.43, KARTW = 620;
const RV = { X: new Float32Array(DD + 2), Y: new Float32Array(DD + 2), S: new Float32Array(DD + 2), XA: new Float32Array(DD + 2), WY: new Float32Array(DD + 2),
  pano: null, key: '', P: 1, hy: 0, camX: 0, camY: 0, bp: 0, dyn: [], nd: 0, mini: null, miniKey: '', mm: null, t: 0 };
for (let i = 0; i < 64; i++) RV.dyn.push({ rel: 0, kind: 0, o: null });
const WATER = ['#1d7bc0', '#2387cf'];

function quad(c, x1, y1, x2, y2, x3, y3, x4, y4) { ctx.fillStyle = c; ctx.beginPath(); ctx.moveTo(x1, y1); ctx.lineTo(x2, y2); ctx.lineTo(x3, y3); ctx.lineTo(x4, y4); ctx.fill(); }

function prepView(tr) {
  const key = tr.id + W + 'x' + H; if (RV.key === key) return; RV.key = key;
  RV.P = H * 1.0; RV.hy = Math.round(H * HORI);
  const kp = Math.max(96, Math.min(420, Math.round(H * 0.34))); if (ART.kartPx !== kp) buildKarts(kp);
  if (!ART.icon[0]) buildIcons();
  const q = 0.5, pw = Math.round(Math.PI * RV.P * q); RV.pano = buildPano(tr.def, pw, Math.round(RV.hy * q) + 2, RV.hy * q); RV.panoW = pw / q;
  // minimap
  let x0 = 1, x1 = 0, y0 = 1, y1 = 0; for (const s of tr.segs) { x0 = Math.min(x0, s.mx); x1 = Math.max(x1, s.mx); y0 = Math.min(y0, s.my); y1 = Math.max(y1, s.my); }
  const bw = H * 0.32, bh = H * 0.22, sc = Math.min(bw / (x1 - x0), bh / (y1 - y0)), pad = H * 0.028, mw = (x1 - x0) * sc + pad * 2, mh = (y1 - y0) * sc + pad * 2;
  const c = mk(mw, mh), g = c.getContext('2d'); RV.mm = { c, sc, ox: pad - x0 * sc, oy: pad - y0 * sc, w: mw, h: mh };
  trackPath(g, tr, RV.mm.ox, RV.mm.oy, sc); g.lineJoin = 'round';
  g.strokeStyle = 'rgba(4,8,20,0.85)'; g.lineWidth = H * 0.025; g.stroke();
  g.strokeStyle = '#384664'; g.lineWidth = H * 0.015; g.stroke();
  g.strokeStyle = '#f2f6ff'; g.lineWidth = H * 0.007; g.stroke();
  const s0 = tr.segs[0], s1 = tr.segs[2], nx = -(s1.my - s0.my), ny = s1.mx - s0.mx, nl = Math.hypot(nx, ny) || 1;
  g.strokeStyle = '#ff4252'; g.lineWidth = H * 0.009; g.beginPath();
  g.moveTo(RV.mm.ox + s0.mx * sc - nx / nl * H * 0.016, RV.mm.oy + s0.my * sc - ny / nl * H * 0.016);
  g.lineTo(RV.mm.ox + s0.mx * sc + nx / nl * H * 0.016, RV.mm.oy + s0.my * sc + ny / nl * H * 0.016); g.stroke();
}

function trackPath(g, tr, ox, oy, sc) { g.beginPath(); for (let i = 0; i < tr.n; i += 2) { const s = tr.segs[i]; if (i) g.lineTo(ox + s.mx * sc, oy + s.my * sc); else g.moveTo(ox + s.mx * sc, oy + s.my * sc); } g.closePath(); }

// The circuit outline fitted in a box (menus)
function drawShape(tr, cx, cy, bw, bh, lw, col, dot) {
  let x0 = 1, x1 = 0, y0 = 1, y1 = 0; for (let i = 0; i < tr.n; i += 8) { const s = tr.segs[i]; x0 = Math.min(x0, s.mx); x1 = Math.max(x1, s.mx); y0 = Math.min(y0, s.my); y1 = Math.max(y1, s.my); }
  const sc = Math.min(bw / (x1 - x0), bh / (y1 - y0)), ox = cx - (x0 + x1) / 2 * sc, oy = cy - (y0 + y1) / 2 * sc;
  trackPath(ctx, tr, ox, oy, sc); ctx.lineJoin = 'round';
  ctx.strokeStyle = 'rgba(0,0,0,0.55)'; ctx.lineWidth = lw * 2.8; ctx.stroke();
  ctx.strokeStyle = 'rgba(95,242,255,0.28)'; ctx.lineWidth = lw * 2.1; ctx.stroke();
  ctx.strokeStyle = col; ctx.lineWidth = lw; ctx.stroke();
  const s = tr.segs[0];
  ctx.fillStyle = '#ff3d4d'; ctx.beginPath(); ctx.arc(ox + s.mx * sc, oy + s.my * sc, lw * 1.45, 0, 6.3); ctx.fill();
  ctx.strokeStyle = '#fff'; ctx.lineWidth = lw * 0.35; ctx.stroke();
  if (dot != null) {
    const d = tr.segs[dot % tr.n];
    ctx.fillStyle = 'rgba(255,210,63,0.35)'; ctx.beginPath(); ctx.arc(ox + d.mx * sc, oy + d.my * sc, lw * 2.5, 0, 6.3); ctx.fill();
    ctx.fillStyle = '#ffd23f'; ctx.beginPath(); ctx.arc(ox + d.mx * sc, oy + d.my * sc, lw * 1.45, 0, 6.3); ctx.fill();
  }
}

function addDyn(rel, kind, o) { if (rel <= NEAR || rel >= (DD - 1) * SEG || RV.nd >= RV.dyn.length) return; const d = RV.dyn[RV.nd++]; d.rel = rel; d.kind = kind; d.o = o; }

// cam: { dist (absolute distance of the kart we follow), x (-1..1 across the road) }
function drawWorld(race, camDist, camXn, dt) {
  const tr = race.track, segs = tr.segs, n = tr.n, len = tr.len, def = tr.def; prepView(tr); RV.t += dt;
  const P = RV.P, hy = RV.hy, cz = camDist - CAMD, cp = ((cz % len) + len) % len, base = Math.floor(cp / SEG) % n, bp = (cp % SEG) / SEG;
  const pp = (((camDist % len) + len) % len) / SEG, ps = segs[Math.floor(pp) % n], pf = pp - Math.floor(pp), py = ps.y + (segs[(ps.i + 1) % n].y - ps.y) * pf;
  const camX = camXn * ROAD * 0.82, camY = py + CAMH, X = RV.X, Y = RV.Y, S = RV.S, XA = RV.XA, WY = RV.WY, cx = W / 2;
  RV.camX = camX; RV.camY = camY;
  // sky and far background, scrolled by the heading
  const bs = segs[base], pw = RV.panoW; let off = -((bs.bh + bs.curve / SEG * bp) * P) % pw; if (off > 0) off -= pw;
  for (let x = off; x < W; x += pw) ctx.drawImage(RV.pano, x, 0, pw + 1, hy + 2);
  ctx.fillStyle = tr.grounds[ps.g][0]; ctx.fillRect(0, hy, W, H - hy);
  // project every segment edge once
  let xa = 0, dx = -bs.curve * bp;
  for (let i = 0; i <= DD; i++) {
    const s = segs[(base + i) % n], z = (i - bp) * SEG;
    XA[i] = xa; WY[i] = s.y;
    if (z > 1) { const sc = P / z; S[i] = sc; X[i] = cx + (xa - camX) * sc; Y[i] = hy - (s.y - camY) * sc; } else { S[i] = 0; X[i] = cx; Y[i] = H * 3; }
    xa += dx; dx += s.curve;
  }
  // moving things, far to near
  RV.nd = 0;
  for (const k of race.karts) addDyn((((k.dist - cz) % len) + len) % len, 1, k);
  for (const b of race.boxes) if (b.t <= race.t) addDyn((((b.z - cp) % len) + len) % len, 2, b);
  for (const h of race.haz) if (h.on) addDyn((((h.kind === 2 ? h.z - cp : h.dist - cz) % len) + len) % len, h.kind === 2 ? 3 : 4, h);
  const dyn = RV.dyn, nd = RV.nd;
  for (let i = 1; i < nd; i++) { const d = dyn[i]; let j = i - 1; while (j >= 0 && dyn[j].rel < d.rel) { dyn[j + 1] = dyn[j]; j--; } dyn[j + 1] = d; }
  let di = 0;
  const road = def.road, rum = def.rumble, night = def.night;
  const shimmer = Math.sin(RV.t * 3.5);
  for (let i = DD - 1; i >= 0; i--) {
    const s = segs[(base + i) % n], s1 = S[i], s2 = S[i + 1];
    if (s1 > 0) {
      const x1 = X[i], y1 = Y[i], x2 = X[i + 1], y2 = Y[i + 1] - 0.6, w1 = ROAD * s1, w2 = ROAD * s2;
      if (y1 > y2 && y2 < H) {
        const yt = Math.floor(y2), hh = Math.ceil(y1) - yt;
        ctx.fillStyle = tr.grounds[s.g][s.c]; ctx.fillRect(0, yt, W, hh);
        if (s.wat) {
          ctx.fillStyle = WATER[s.c];
          const xe = (x1 + x2) / 2 + s.wat * (w1 + w2) * 0.72;
          if (s.wat < 0) {
            ctx.fillRect(0, yt, xe, hh);
            // seawall quay edge & water shimmer
            ctx.fillStyle = '#c8c0b2'; ctx.fillRect(xe - w1 * 0.08, yt, w1 * 0.09, hh);
            if ((s.i + (RV.t * 3 | 0)) % 5 === 0 && i < 85) { ctx.fillStyle = 'rgba(215,245,255,0.28)'; ctx.fillRect(xe * (0.25 + 0.1 * shimmer), yt, Math.max(8, xe * 0.22), Math.max(1, hh * 0.55)); }
          } else {
            ctx.fillRect(xe, yt, W - xe, hh);
            ctx.fillStyle = '#c8c0b2'; ctx.fillRect(xe - w1 * 0.01, yt, w1 * 0.09, hh);
          }
        }
        // outer bevelled kerbs + subtle drop shadow shoulder
        if (!s.tun) {
          if (i < 105) quad('rgba(0,0,0,0.22)', x1 - w1 * 1.18, y1, x1 + w1 * 1.18, y1, x2 + w2 * 1.18, y2, x2 - w2 * 1.18, y2);
          quad(rum[s.c], x1 - w1 * 1.14, y1, x1 + w1 * 1.14, y1, x2 + w2 * 1.14, y2, x2 - w2 * 1.14, y2);
        }
        // main asphalt surface
        quad(s.tun ? (s.i % 4 === 0 ? '#484c5c' : '#3a3d49') : road[s.c], x1 - w1, y1, x1 + w1, y1, x2 + w2, y2, x2 - w2, y2);
        // subtle central racing-groove sheen on closer road
        if (!s.tun && i < 75) {
          quad('rgba(0,0,0,0.065)', x1 - w1 * 0.56, y1, x1 + w1 * 0.56, y1, x2 + w2 * 0.56, y2, x2 - w2 * 0.56, y2);
        }
        // crisp white track-edge lines
        if (i < 110) {
          const e1 = w1 * 0.032, e2 = w2 * 0.032;
          const ec = s.tun ? 'rgba(255,242,190,0.55)' : 'rgba(255,255,255,0.72)';
          quad(ec, x1 - w1 * 0.96, y1, x1 - w1 * 0.96 + e1, y1, x2 - w2 * 0.96 + e2, y2, x2 - w2 * 0.96, y2);
          quad(ec, x1 + w1 * 0.96 - e1, y1, x1 + w1 * 0.96, y1, x2 + w2 * 0.96, y2, x2 + w2 * 0.96 - e2, y2);
        }
        // start/finish checkered line
        if (s.i < 2) {
          const q = w1 / 6, q2 = w2 / 6;
          for (let c = 0; c < 12; c++) quad((c + s.i) % 2 ? '#f7f9fc' : '#181b24', x1 - w1 + c * q, y1, x1 - w1 + (c + 1) * q, y1, x2 - w2 + (c + 1) * q2, y2, x2 - w2 + c * q2, y2);
        } else if (s.c === 0 && i < 95) {
          const l1 = w1 * 0.026, l2 = w2 * 0.026;
          quad(def.lane, x1 - l1, y1, x1 + l1, y1, x2 + l2, y2, x2 - l2, y2);
        }
        // glowing pickup crate strip
        if (s.box) {
          const l1 = w1 * 0.92, l2 = w2 * 0.92;
          ctx.globalAlpha = 0.42; quad('#ffd23f', x1 - l1, y1, x1 + l1, y1, x2 + l2, y2, x2 - l2, y2);
          ctx.globalAlpha = 0.28; quad('#ffffff', x1 - l1 * 0.72, y1, x1 + l1 * 0.72, y1, x2 + l2 * 0.72, y2, x2 - l2 * 0.72, y2);
          ctx.globalAlpha = 1;
        }
      }
      // buildings and tunnel walls
      if (s.wl > 0) {
        const a = x1 - w1 * s.wx, b = x2 - w2 * s.wx, t1 = y1 - s.wl * s1, t2 = y2 - s.wl * s2;
        if (a > 0) { ctx.fillStyle = s.wld; ctx.fillRect(0, t1, a, y1 - t1 + 1); }
        quad(s.wlc, a, y1, a, t1, b, t2, b, y2);
        if (!s.tun && i < 65) {
          // cornice roof trim + sunlit/shaded window bands
          quad('rgba(165,78,52,0.75)', a, t1, a, t1 + (y1 - t1) * 0.06, b, t2 + (y2 - t2) * 0.06, b, t2);
          ctx.fillStyle = 'rgba(35,48,78,0.28)'; ctx.beginPath();
          for (let q = 1; q < 4; q++) { const f = q * 0.25; ctx.moveTo(a, y1 - (y1 - t1) * f); ctx.lineTo(b, y2 - (y2 - t2) * f); ctx.lineTo(b, y2 - (y2 - t2) * (f + 0.11)); ctx.lineTo(a, y1 - (y1 - t1) * (f + 0.11)); }
          ctx.fill();
        }
      }
      if (s.wr > 0) {
        const a = x1 + w1 * s.wx, b = x2 + w2 * s.wx, t1 = y1 - s.wr * s1, t2 = y2 - s.wr * s2;
        if (a < W) { ctx.fillStyle = s.wrd; ctx.fillRect(a, t1, W - a, y1 - t1 + 1); }
        quad(s.wrc, a, y1, a, t1, b, t2, b, y2);
        if (!s.tun && i < 65) {
          quad('rgba(165,78,52,0.75)', a, t1, a, t1 + (y1 - t1) * 0.06, b, t2 + (y2 - t2) * 0.06, b, t2);
          ctx.fillStyle = 'rgba(35,48,78,0.28)'; ctx.beginPath();
          for (let q = 1; q < 4; q++) { const f = q * 0.25; ctx.moveTo(a, y1 - (y1 - t1) * f); ctx.lineTo(b, y2 - (y2 - t2) * f); ctx.lineTo(b, y2 - (y2 - t2) * (f + 0.11)); ctx.lineTo(a, y1 - (y1 - t1) * (f + 0.11)); }
          ctx.fill();
        }
      }
      if (s.tun) {
        const ch = 1500, c1 = y1 - ch * s1, c2 = y2 - ch * s2, a = x1 - w1 * s.wx, b = x1 + w1 * s.wx, t1 = y1 - s.wl * s1;
        ctx.fillStyle = '#242732'; ctx.fillRect(a, t1, b - a, c1 - t1 + 1);
        quad(s.i % 4 === 0 ? '#fff6cf' : '#2d303c', a, c1, b, c1, x2 + w2 * s.wx, c2, x2 - w2 * s.wx, c2);
        if (s.i % 4 === 0) {
          quad('#ffe894', a, y1 - 880 * s1, a, y1 - 1060 * s1, x2 - w2 * s.wx, y2 - 1060 * s2, x2 - w2 * s.wx, y2 - 880 * s2);
          quad('#ffe894', b, y1 - 880 * s1, b, y1 - 1060 * s1, x2 + w2 * s.wx, y2 - 1060 * s2, x2 + w2 * s.wx, y2 - 880 * s2);
        } else if (s.i % 2 === 0 && i < 70) {
          // reflective amber safety markers along lower tunnel wall
          quad('rgba(255,175,50,0.65)', a, y1 - 240 * s1, a, y1 - 310 * s1, x2 - w2 * s.wx, y2 - 310 * s2, x2 - w2 * s.wx, y2 - 240 * s2);
          quad('rgba(255,175,50,0.65)', b, y1 - 240 * s1, b, y1 - 310 * s1, x2 + w2 * s.wx, y2 - 310 * s2, x2 + w2 * s.wx, y2 - 240 * s2);
        }
      } else if (s.rail && i < 110) {
        const r = s.lim + 0.2, hgt = 300, c = s.c ? '#edf1f7' : '#d63333', baseC = '#383d4a';
        quad(baseC, x1 - w1 * r, y1, x1 - w1 * r, y1 - hgt * 0.35 * s1, x2 - w2 * r, y2 - hgt * 0.35 * s2, x2 - w2 * r, y2);
        quad(baseC, x1 + w1 * r, y1, x1 + w1 * r, y1 - hgt * 0.35 * s1, x2 + w2 * r, y2 - hgt * 0.35 * s2, x2 + w2 * r, y2);
        quad(c, x1 - w1 * r, y1 - hgt * 0.3 * s1, x1 - w1 * r, y1 - hgt * s1, x2 - w2 * r, y2 - hgt * s2, x2 - w2 * r, y2 - hgt * 0.3 * s2);
        quad(c, x1 + w1 * r, y1 - hgt * 0.3 * s1, x1 + w1 * r, y1 - hgt * s1, x2 + w2 * r, y2 - hgt * s2, x2 + w2 * r, y2 - hgt * 0.3 * s2);
      }
    }
    while (di < nd && dyn[di].rel >= (i - bp) * SEG) { const d = dyn[di++]; if (d.rel < (i + 1 - bp) * SEG) drawDyn(race, d, i, bp, P, hy, camX, camY); }
    if (s.spr && s1 > 0 && (i - bp) * SEG > 420) {
      ctx.imageSmoothingEnabled = false;
      for (let q = 0; q < s.spr.length; q++) {
        const sp = s.spr[q], im = sprite(sp.t, sp.v), w = im.ww * sp.s * s1; if (w < 3) continue;
        const sx = X[i] + sp.x * ROAD * s1; if (sx + w / 2 < 0 || sx - w / 2 > W) continue;
        const h = w * im.ar; let m = 0; while (m < 4 && im.mips[m + 1].width >= w) m++;
        ctx.drawImage(im.mips[m], Math.round(sx - w / 2), Math.round(Y[i] - h), Math.round(w), Math.round(h));
      }
      ctx.imageSmoothingEnabled = true;
    }
  }
  if (ps.tun) { ctx.fillStyle = 'rgba(10,14,34,0.22)'; ctx.fillRect(0, 0, W, H); }
  else if (night) {
    const g = RV.vg && RV.vgk === W + H ? RV.vg : (RV.vgk = W + H, RV.vg = (() => {
      const q = ctx.createRadialGradient(W / 2, H * 0.72, H * 0.28, W / 2, H * 0.72, W * 0.75);
      q.addColorStop(0, 'rgba(0,0,20,0)'); q.addColorStop(1, 'rgba(0,0,22,0.48)'); return q;
    })());
    ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
  }
}

function drawDyn(race, d, i, bp, P, hy, camX, camY) {
  const f = d.rel / SEG - (i - bp), xa = RV.XA[i] + (RV.XA[i + 1] - RV.XA[i]) * f, wy = RV.WY[i] + (RV.WY[i + 1] - RV.WY[i]) * f, sc = P / d.rel, o = d.o;
  const sx = W / 2 + (xa - camX + o.x * ROAD) * sc, sy = hy - (wy - camY) * sc, t = RV.t;
  if (d.kind === 1) { // kart
    const w = KARTW * sc; if (w < 4 || sx < -w || sx > W + w) return;
    const h = w * 0.9, me = o === race.cam;
    // soft two-stage contact shadow
    ctx.fillStyle = 'rgba(0,0,0,0.22)'; ctx.beginPath(); ctx.ellipse(sx, sy + w * 0.01, w * 0.56, w * 0.11, 0, 0, 6.3); ctx.fill();
    ctx.fillStyle = 'rgba(0,0,0,0.38)'; ctx.beginPath(); ctx.ellipse(sx, sy, w * 0.44, w * 0.075, 0, 0, 6.3); ctx.fill();
    let fr = Math.round(o.steer * 2 + (me ? 0 : (o.x - race.cam.x) * 0.5 * Math.min(1, 3000 / d.rel))); fr = fr < -2 ? 0 : fr > 2 ? 4 : fr + 2;
    const im = ART.kart[o.ch][fr], by = sy + h * 0.045 - (o.off ? Math.abs(Math.sin(t * 31 + o.slot)) * h * 0.04 : 0) - (o.v > 500 ? Math.abs(Math.sin(t * 43 + o.slot * 2)) * h * 0.008 : 0);
    // dual-layer turbo afterburner flames
    if (o.boost > 0 || o.mt > 0) {
      const fl = h * (0.24 + 0.1 * Math.sin(t * 60));
      for (let q = -1; q <= 1; q += 2) {
        ctx.fillStyle = '#ff7b14'; ctx.beginPath(); ctx.moveTo(sx + q * w * 0.15 - w * 0.06, sy - h * 0.1); ctx.lineTo(sx + q * w * 0.15 + w * 0.06, sy - h * 0.1); ctx.lineTo(sx + q * w * 0.15, sy - h * 0.1 + fl); ctx.fill();
        ctx.fillStyle = '#5ff2ff'; ctx.beginPath(); ctx.moveTo(sx + q * w * 0.15 - w * 0.032, sy - h * 0.1); ctx.lineTo(sx + q * w * 0.15 + w * 0.032, sy - h * 0.1); ctx.lineTo(sx + q * w * 0.15, sy - h * 0.1 + fl * 0.65); ctx.fill();
      }
    }
    if (o.spin > 0) { ctx.save(); ctx.translate(sx, by); ctx.scale(Math.cos(o.spin * 13), 1); ctx.drawImage(im, -w / 2, -h, w, h); ctx.restore(); }
    else ctx.drawImage(im, sx - w / 2, by - h, w, h);
    // crisp drift sparks (gold -> turbo orange)
    if (o.drift > 0.15 && o.v > 3000) {
      const hot = o.drift > 0.6;
      for (let q = 0; q < 8; q++) {
        const px = sx + (q % 2 ? 1 : -1) * w * (0.36 + Math.random() * 0.24), py = sy - Math.random() * h * 0.2;
        ctx.fillStyle = q % 3 === 0 ? '#ffffff' : (hot ? '#ff7a14' : '#ffe14a');
        ctx.fillRect(px, py, w * 0.028, w * 0.028);
      }
    }
    if (o.off && o.v > 2500) {
      ctx.fillStyle = 'rgba(195,175,135,0.52)';
      for (let q = 0; q < 5; q++) { ctx.beginPath(); ctx.arc(sx + (q % 2 ? 1 : -1) * w * (0.4 + Math.random() * 0.22), sy - Math.random() * h * 0.22, w * (0.04 + Math.random() * 0.055), 0, 6.3); ctx.fill(); }
    }
    if (o.shield > 0) {
      const sg = ctx.createRadialGradient(sx - w * 0.15, by - h * 0.6, w * 0.08, sx, by - h * 0.48, w * 0.66);
      sg.addColorStop(0, 'rgba(230,252,255,0.4)'); sg.addColorStop(0.65, 'rgba(95,215,255,0.18)'); sg.addColorStop(1, 'rgba(110,225,255,0.55)');
      ctx.fillStyle = sg; ctx.strokeStyle = 'rgba(185,244,255,0.95)'; ctx.lineWidth = Math.max(1.5, w * 0.032);
      ctx.beginPath(); ctx.ellipse(sx, by - h * 0.48, w * 0.64, h * 0.62, 0, 0, 6.3); ctx.fill(); ctx.stroke();
    }
    if (o.human && !me && w > 26) {
      const fs = Math.max(12, Math.min(H * 0.034, w * 0.2));
      ctx.font = `bold ${fs}px system-ui, sans-serif`; ctx.textAlign = 'center'; ctx.textBaseline = 'bottom';
      const nw = ctx.measureText(o.name).width + fs * 0.9;
      ctx.fillStyle = 'rgba(8,12,28,0.72)'; ctx.beginPath(); ctx.roundRect(sx - nw / 2, by - h * 1.04 - fs * 1.15, nw, fs * 1.25, fs * 0.4); ctx.fill();
      ctx.fillStyle = '#fff'; ctx.fillText(o.name, sx, by - h * 1.04);
    }
    if (me) { RV.meX = sx; RV.meY = by; RV.meW = w; }
  } else if (d.kind === 2) { // crate
    const w = 520 * sc; if (w < 3) return; const bob = Math.sin(t * 4.5 + o.x * 9) * w * 0.09;
    ctx.fillStyle = 'rgba(255,210,63,0.28)'; ctx.beginPath(); ctx.ellipse(sx, sy, w * 0.46, w * 0.1, 0, 0, 6.3); ctx.fill();
    ctx.drawImage(ART.icon[0], sx - w / 2, sy - w * 1.15 + bob, w, w);
  } else if (d.kind === 3) { // oil
    const w = 620 * sc;
    ctx.fillStyle = '#111218'; ctx.beginPath(); ctx.ellipse(sx, sy, w * 0.52, w * 0.13, 0, 0, 6.3); ctx.fill();
    ctx.fillStyle = 'rgba(130,115,255,0.42)'; ctx.beginPath(); ctx.ellipse(sx - w * 0.12, sy - w * 0.02, w * 0.22, w * 0.045, 0, 0, 6.3); ctx.fill();
    ctx.fillStyle = 'rgba(65,235,220,0.32)'; ctx.beginPath(); ctx.ellipse(sx + w * 0.14, sy + w * 0.02, w * 0.15, w * 0.032, 0, 0, 6.3); ctx.fill();
  } else { // rocket
    const w = 520 * sc; if (w < 3) return;
    ctx.save(); ctx.translate(sx, sy - w * 0.55); ctx.rotate(-0.6); ctx.drawImage(ART.icon[4], -w / 2, -w / 2, w, w); ctx.restore();
    for (let q = 0; q < 6; q++) { ctx.fillStyle = q % 2 ? '#ffe852' : '#ff7b14'; ctx.fillRect(sx + (Math.random() - 0.5) * w * 0.48, sy - Math.random() * w * 0.34, w * 0.065, w * 0.065); }
  }
}

function drawMini(race, x, y) {
  const m = RV.mm, tr = race.track; if (!m) return;
  const g = ctx.createLinearGradient(x, y, x, y + m.h);
  g.addColorStop(0, 'rgba(14,20,42,0.78)'); g.addColorStop(1, 'rgba(8,12,26,0.72)');
  ctx.fillStyle = g; ctx.beginPath(); ctx.roundRect(x, y, m.w, m.h, H * 0.026); ctx.fill();
  ctx.strokeStyle = 'rgba(255,255,255,0.18)'; ctx.lineWidth = Math.max(1.5, H * 0.0028); ctx.stroke();
  ctx.drawImage(m.c, x, y);
  for (let p = race.karts.length - 1; p >= 0; p--) {
    const k = race.karts[race.order[p]], s = tr.segs[Math.floor((((k.dist % tr.len) + tr.len) % tr.len) / SEG) % tr.n], me = k === race.cam, r = H * (me ? 0.0135 : 0.0085);
    const px = x + m.ox + s.mx * m.sc, py = y + m.oy + s.my * m.sc;
    if (me) {
      ctx.fillStyle = 'rgba(255,210,63,0.35)'; ctx.beginPath(); ctx.arc(px, py, r * 2.1, 0, 6.3); ctx.fill();
    }
    ctx.fillStyle = me ? '#ffffff' : 'rgba(0,0,0,0.68)'; ctx.beginPath(); ctx.arc(px, py, r * 1.35, 0, 6.3); ctx.fill();
    ctx.fillStyle = me ? '#ffd23f' : (CHARS[k.ch].c1 === '#f4f4f4' || CHARS[k.ch].c1 === '#22242c' ? CHARS[k.ch].c2 : CHARS[k.ch].c1);
    ctx.beginPath(); ctx.arc(px, py, r, 0, 6.3); ctx.fill();
  }
}
