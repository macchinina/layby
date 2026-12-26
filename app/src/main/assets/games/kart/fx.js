// Layby Grand Prix — visual effects (5.2): tyre smoke, boost flames with heat shimmer, water splashes,
// speed streaks, sun glare, glossy karts and softer shadows. Plain 2D canvas, no WebGL; written for Layby (MIT).
// Everything is drawn in screen space around the karts the renderer has just placed, and scales itself down
// when frames get slow, so older phones driving the car screen keep their frame rate.
'use strict';

const FX = {
  p: [], max: 180, n: 0,          // particle pool
  lvl: 1,                         // 1 = full, 0.5 = reduced (slow frames)
  slow: 0, glare: null, glareK: 0, glossed: false,
};
for (let i = 0; i < FX.max; i++) FX.p.push({ on: false, x: 0, y: 0, vx: 0, vy: 0, r: 0, gr: 0, a: 0, da: 0, k: 0, c: '' });

/** One particle: kind 0 smoke, 1 water, 2 dust. */
function fxEmit(k, x, y, vx, vy, r, gr, a, life, c) {
  if (Math.random() > FX.lvl) return;
  let p = null;
  for (let i = 0; i < FX.max; i++) { const q = FX.p[(FX.n + i) % FX.max]; if (!q.on) { p = q; FX.n = (FX.n + i + 1) % FX.max; break; } }
  if (!p) return;
  p.on = true; p.k = k; p.x = x; p.y = y; p.vx = vx; p.vy = vy; p.r = r; p.gr = gr; p.a = a; p.da = a / life; p.c = c;
}

/** Called by drawDyn for every kart on screen, before its sprite: emits particles and draws the shadow + flames. */
function fxKartUnder(race, o, sx, sy, w, h, t, dt) {
  const fast = o.v > 2500;
  // tyre smoke: drifting, spinning, or braking hard
  const pv = o._fxv === undefined ? o.v : o._fxv; o._fxv = o.v;
  const decel = dt > 0 ? (pv - o.v) / dt : 0;
  const smoke = (o.drift > 0.3 && o.v > 3500) || o.spin > 0 || decel > 5200;
  if (smoke && w > 10) {
    for (let q = -1; q <= 1; q += 2) {
      fxEmit(0, sx + q * w * 0.36, sy - h * 0.04, q * w * (0.2 + Math.random() * 0.4), h * (0.6 + Math.random() * 0.6),
        w * 0.07, w * 0.55, 0.42, 0.55 + Math.random() * 0.3, o.drift > 0.6 ? '238,226,214' : '226,228,232');
    }
  }
  // water: running wide on the sea side of a harbour stretch
  const tr = race.track, s = tr.segs[Math.floor((((o.dist % tr.len) + tr.len) % tr.len) / SEG) % tr.n];
  if (s && s.wat && o.off && Math.sign(o.x) === s.wat && fast && w > 10) {
    for (let q = 0; q < 3; q++) fxEmit(1, sx + (Math.random() - 0.5) * w * 0.8, sy - h * 0.06, (Math.random() - 0.5) * w * 2.2,
      -h * (1.6 + Math.random() * 1.8), w * 0.035, w * 0.05, 0.85, 0.5 + Math.random() * 0.25, '205,236,255');
  }
  // softer shadow, a little off to the side the light comes from
  const night = tr.def && tr.def.night, so = night ? 0 : w * 0.06;
  const g = ctx.createRadialGradient(sx + so, sy, w * 0.05, sx + so, sy, w * 0.6);
  g.addColorStop(0, 'rgba(0,0,0,0.42)'); g.addColorStop(0.6, 'rgba(0,0,0,0.2)'); g.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = g; ctx.beginPath(); ctx.ellipse(sx + so, sy, w * 0.6, w * 0.13, 0, 0, 6.3); ctx.fill();
  // boost: glowing exhaust flames with a shimmer of hot air behind them
  if (o.boost > 0 || o.mt > 0) {
    const fl = h * (0.26 + 0.09 * Math.sin(t * 57 + o.slot) + 0.05 * Math.sin(t * 91));
    for (let q = -1; q <= 1; q += 2) {
      const ex = sx + q * w * 0.15, ey = sy - h * 0.1;
      const gl = ctx.createRadialGradient(ex, ey + fl * 0.4, 0, ex, ey + fl * 0.4, fl * 0.9);
      gl.addColorStop(0, 'rgba(255,170,60,0.55)'); gl.addColorStop(1, 'rgba(255,120,20,0)');
      ctx.fillStyle = gl; ctx.beginPath(); ctx.arc(ex, ey + fl * 0.4, fl * 0.9, 0, 6.3); ctx.fill();
      const fg = ctx.createLinearGradient(ex, ey, ex, ey + fl);
      fg.addColorStop(0, '#fff6d0'); fg.addColorStop(0.35, '#ffb02e'); fg.addColorStop(1, 'rgba(255,80,10,0)');
      ctx.fillStyle = fg; ctx.beginPath(); ctx.moveTo(ex - w * 0.065, ey);
      ctx.quadraticCurveTo(ex - w * 0.03, ey + fl * 0.6, ex, ey + fl); ctx.quadraticCurveTo(ex + w * 0.03, ey + fl * 0.6, ex + w * 0.065, ey); ctx.fill();
      ctx.fillStyle = '#7ef6ff'; ctx.beginPath(); ctx.moveTo(ex - w * 0.028, ey); ctx.lineTo(ex, ey + fl * 0.55); ctx.lineTo(ex + w * 0.028, ey); ctx.fill();
      if (FX.lvl === 1) {
        ctx.strokeStyle = 'rgba(255,255,255,0.13)'; ctx.lineWidth = Math.max(1, w * 0.012);
        for (let r = 0; r < 3; r++) {
          const yy = ey + fl * (1 + r * 0.35);
          ctx.beginPath(); ctx.moveTo(ex - w * 0.08, yy);
          ctx.quadraticCurveTo(ex, yy + Math.sin(t * 40 + r * 2 + q) * h * 0.03, ex + w * 0.08, yy); ctx.stroke();
        }
      }
    }
  }
}

/** After the kart sprite: a glint that runs across the bodywork now and then. */
function fxKartOver(o, sx, by, w, h, t) {
  if (w < 30 || FX.lvl < 1) return;
  const ph = (t * 0.55 + o.slot * 0.37) % 3; if (ph > 0.5) return;
  const gx = sx - w * 0.4 + w * 0.8 * (ph / 0.5), gy = by - h * 0.62, r = w * 0.045;
  ctx.fillStyle = 'rgba(255,255,255,0.9)';
  ctx.beginPath(); ctx.moveTo(gx, gy - r * 2.4); ctx.lineTo(gx + r * 0.45, gy - r * 0.45); ctx.lineTo(gx + r * 2.4, gy);
  ctx.lineTo(gx + r * 0.45, gy + r * 0.45); ctx.lineTo(gx, gy + r * 2.4); ctx.lineTo(gx - r * 0.45, gy + r * 0.45);
  ctx.lineTo(gx - r * 2.4, gy); ctx.lineTo(gx - r * 0.45, gy - r * 0.45); ctx.fill();
}

/** Glossy paint: a soft highlight band painted once onto every kart frame, only where the kart is drawn. */
function fxGloss() {
  if (FX.glossed || !ART.kart.length) return; FX.glossed = true;
  for (const fr of ART.kart) for (const c of fr) {
    const g = c.getContext('2d'), w = c.width, h = c.height;
    g.save(); g.globalCompositeOperation = 'source-atop';
    const lg = g.createLinearGradient(0, h * 0.25, 0, h * 0.62);
    lg.addColorStop(0, 'rgba(255,255,255,0)'); lg.addColorStop(0.45, 'rgba(255,255,255,0.22)'); lg.addColorStop(0.6, 'rgba(255,255,255,0.05)'); lg.addColorStop(1, 'rgba(255,255,255,0)');
    g.fillStyle = lg; g.fillRect(0, 0, w, h);
    const sh = g.createLinearGradient(0, h * 0.7, 0, h);
    sh.addColorStop(0, 'rgba(0,0,0,0)'); sh.addColorStop(1, 'rgba(0,0,0,0.18)');
    g.fillStyle = sh; g.fillRect(0, 0, w, h);
    g.restore();
  }
}

/** Over the whole world, before the HUD: particles, speed streaks and sun glare. */
function fxScreen(race, dt) {
  // fewer particles while frames are slow, back to full when they recover
  if (dt > 0.026) FX.slow = Math.min(3, FX.slow + dt); else FX.slow = Math.max(0, FX.slow - dt * 0.5);
  FX.lvl = FX.slow > 1 ? 0.5 : 1;
  for (let i = 0; i < FX.max; i++) {
    const p = FX.p[i]; if (!p.on) continue;
    p.a -= p.da * dt; if (p.a <= 0) { p.on = false; continue; }
    p.x += p.vx * dt; p.y += p.vy * dt; p.r += p.gr * dt;
    if (p.k === 1) p.vy += H * 2.4 * dt; else p.vx *= 1 - 1.5 * dt;
    if (p.y > H + p.r || p.y < -p.r) { p.on = false; continue; }
    ctx.fillStyle = `rgba(${p.c},${p.a.toFixed(3)})`;
    ctx.beginPath(); ctx.arc(p.x, p.y, p.r, 0, 6.3); ctx.fill();
  }
  const me = race.cam; if (!me) return;
  // speed streaks from the edges toward the horizon at top speed or on a boost
  const sp = me.vmax ? me.v / me.vmax : 0, boost = me.boost > 0 || me.mt > 0;
  const k = Math.max(0, (sp - 0.86) / 0.3) + (boost ? 0.6 : 0);
  if (k > 0.02) {
    const cx = W / 2, cy = RV.hy, n = boost ? 18 : 12, t = RV.t;
    ctx.lineCap = 'round';
    for (let i = 0; i < n; i++) {
      const a = (i / n) * Math.PI * 2 + 0.17, seed = Math.sin(i * 12.9898) * 43758.5453, fr = seed - Math.floor(seed);
      const ph = (t * (1.6 + fr) + fr) % 1, r0 = Math.max(W, H) * (0.36 + ph * 0.5), r1 = r0 + Math.max(W, H) * (0.08 + 0.1 * k);
      const ca = Math.cos(a), sa = Math.sin(a) * 0.62;
      const x0 = cx + ca * r0, y0 = cy + sa * r0; if (y0 < cy + H * 0.04 && Math.abs(ca) < 0.6) continue;
      ctx.strokeStyle = `rgba(255,255,255,${Math.min(0.32, 0.18 * k) * (1 - ph * 0.6)})`;
      ctx.lineWidth = Math.max(1, H * 0.003 * (1 + ph));
      ctx.beginPath(); ctx.moveTo(x0, y0); ctx.lineTo(cx + ca * r1, cy + sa * r1); ctx.stroke();
    }
  }
  // sun glare on daytime circuits, outside tunnels, sliding a little with the curves
  const def = race.track.def;
  if (def && !def.night && !RV.tun) {
    if (!FX.glare || FX.glareK !== W + H) {
      FX.glareK = W + H; const s = Math.max(W, H), c = document.createElement('canvas'); c.width = c.height = Math.round(s * 0.5);
      const g = c.getContext('2d'), m = c.width / 2, gr = g.createRadialGradient(m, m, 0, m, m, m);
      gr.addColorStop(0, 'rgba(255,252,236,0.55)'); gr.addColorStop(0.12, 'rgba(255,240,200,0.28)'); gr.addColorStop(0.45, 'rgba(255,225,170,0.07)'); gr.addColorStop(1, 'rgba(255,220,160,0)');
      g.fillStyle = gr; g.fillRect(0, 0, c.width, c.height); FX.glare = c;
    }
    const gx = RV.sunX === undefined ? W * 0.72 : RV.sunX, gy = RV.hy * 0.28, gs = FX.glare.width;
    if (gx > -gs / 2 && gx < W + gs / 2) {
      ctx.globalCompositeOperation = 'lighter';
      ctx.drawImage(FX.glare, gx - gs / 2, gy - gs / 2);
      if (FX.lvl === 1) { // two faint lens flares along the line through the centre
        const lx = W / 2 - gx, ly = H * 0.55 - gy;
        for (const [f, r, al] of [[0.55, 0.03, 0.09], [1.25, 0.06, 0.06]]) {
          ctx.fillStyle = `rgba(190,225,255,${al})`; ctx.beginPath(); ctx.arc(gx + lx * f * 2, gy + ly * f * 2, H * r, 0, 6.3); ctx.fill();
        }
      }
      ctx.globalCompositeOperation = 'source-over';
    }
  }
}
