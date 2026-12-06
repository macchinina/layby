// Layby Grand Prix: the race itself. A kart is a distance along the lap plus a sideways position (-1..1 is the road).
// Karts speed up by themselves; A is brake + drift (tighter turning, then a short burst when you let go), B uses the pickup.
// Online, each phone moves only the karts it owns (its player; the host also the computer drivers): the rest are followed.
'use strict';
const MAXV = 12000, CF = 0.5, DRIFT = 1.5, GRID_GAP = 430;
const DIFF = [{ v: 0.9, c: 0.84, rb: 0.07, wit: 0.35 }, { v: 0.95, c: 0.93, rb: 0.05, wit: 0.65 }, { v: 0.995, c: 1, rb: 0.035, wit: 0.95 }];
const clamp = (v, a, b) => v < a ? a : v > b ? b : v;

function mkKart(slot, o) {
  const c = CHARS[o.ch], k = { slot, ch: o.ch, name: o.name || c.name, human: !!o.human, ai: !o.human, remote: !!o.remote, id: o.id || '',
    dist: -(slot + 1) * GRID_GAP - 150, pd: 0, x: slot % 2 ? 0.42 : -0.42, v: 0, steer: 0, lapc: 0, lapStart: 0, laps: [], best: 0, fin: false, finT: 0, place: slot + 1, gone: false,
    spin: 0, boost: 0, mt: 0, shield: 0, drift: 0, draftT: 0, draft: false, off: false, item: 0, roul: 0, pend: 0, bumpT: 0, wallT: 0,
    inS: 0, inB: false, bias: 0, tx: 0, useT: 0, skill: 1, vmax: MAXV, acc: 5000, hand: 2.2, nd: 0, nx: 0, nv: 0, fl: 0, key: 0 };
  k.pd = k.nd = k.dist; k.nx = k.x; return k;
}
function tune(k, skill) { const c = CHARS[k.ch]; k.skill = skill; k.vmax = MAXV * (0.94 + c.sp * 0.02) * skill; k.acc = 3500 + c.ac * 520; k.hand = 1.78 + c.hd * 0.17; }

// opts: { track, mode, diff, grid: [{ ch, name, human, me, remote, id }], seed }
function newRace(o) {
  const tr = getTrack(o.track), r = rng(o.seed || (Date.now() & 0xffff)), D = DIFF[o.diff == null ? 1 : o.diff];
  const race = { track: tr, ti: o.track, mode: o.mode, diff: o.diff == null ? 1 : o.diff, D, t: -4.6, karts: [], order: [], boxes: tr.boxes, haz: [], hid: 0, me: null, cam: null,
    over: false, overT: 0, result: null, net: null, emit: o.emit || (() => {}), goSaid: false, cnt: 4, firstFin: -1, rocketStart: 0, demo: !!o.demo, laps: o.laps || LAPS };
  o.grid.forEach((g, i) => { const k = mkKart(i, g); tune(k, g.human ? 1 : D.v * (0.985 + r() * 0.03)); k.bias = (r() - 0.5) * 0.7; race.karts.push(k); race.order.push(i); if (g.me) race.me = k; });
  race.cam = race.me || race.karts[0];
  for (const b of race.boxes) b.t = 0;
  for (let i = 0; i < 20; i++) race.haz.push({ on: false, id: 0, kind: 0, z: 0, dist: 0, x: 0, v: 0, owner: -1, tg: -1, ttl: 0 });
  return race;
}

function pickKind(race, k) {
  const n = race.karts.length, f = n > 1 ? (k.place - 1) / (n - 1) : 0, w1 = 3 + 3 * f, w2 = 1 + 3 * (1 - f), w3 = 2, w4 = k.place === 1 ? 0 : 1 + 4 * f;
  let q = Math.random() * (w1 + w2 + w3 + w4); if ((q -= w1) < 0) return 1; if ((q -= w2) < 0) return 2; if ((q -= w3) < 0) return 3; return 4;
}
function addHaz(race, id, kind, a, x, owner, tg, v) {
  let h = race.haz.find(q => !q.on); if (!h) h = race.haz[0];
  h.on = true; h.id = id; h.kind = kind; h.x = x; h.owner = owner; h.tg = tg; h.v = v || 0;
  if (kind === 2) { h.z = ((a % race.track.len) + race.track.len) % race.track.len; h.ttl = race.t + 28; } else { h.dist = a; h.ttl = race.t + 3.5; }
  return h;
}
function useItem(race, k) {
  const it = k.item; if (!it || k.spin > 0) return; k.item = 0; const id = k.slot * 1000 + (++race.hid % 1000);
  if (it === 1) { k.boost = 1.9; }
  else if (it === 3) k.shield = 9;
  else if (it === 2) { const h = addHaz(race, id, 2, k.dist - 520, k.x, k.slot, -1, 0); if (race.net) race.net.haz(h); }
  else { let tg = -1, best = 14000; for (const o of race.karts) { const d = o.dist - k.dist; if (o !== k && d > 200 && d < best && !o.fin) { best = d; tg = o.slot; } }
    const h = addHaz(race, id, 4, k.dist + 500, k.x, k.slot, tg, Math.max(k.v, 7000) + 7500); if (race.net) race.net.haz(h); }
  race.emit('use', k, it);
}
function hitKart(race, k, hard) {
  if (k.shield > 0) { k.shield = 0; race.emit('pop', k); return; }
  k.spin = hard ? 1.35 : 1.05; k.v *= 0.45; k.boost = 0; k.mt = 0; k.drift = 0; race.emit('hit', k);
}

// One kart, one step, from its controls (steer -1..1, brake/drift)
function stepKart(race, k, steer, brake, dt) {
  const tr = race.track, seg = tr.segs[Math.floor((((k.dist % tr.len) + tr.len) % tr.len) / SEG) % tr.n];
  k.pd = k.dist;
  if (race.t < 0) { k.steer += (steer * 0.6 - k.steer) * Math.min(1, dt * 9); return; }
  if (k.spin > 0) { k.spin -= dt; steer = 0; brake = false; }
  k.steer += (steer - k.steer) * Math.min(1, dt * 10);
  let vmax = k.vmax * clamp(1 - seg.slope * 0.55, 0.9, 1.08);
  k.off = Math.abs(k.x) > 1.13 && !seg.tun;
  if (k.off) vmax *= k.boost > 0 ? 0.85 : 0.45;
  if (k.boost > 0 || k.mt > 0) { vmax *= 1.27; k.boost -= dt; k.mt -= dt; }
  if (k.draft) vmax *= 1.06;
  if (brake) vmax *= 0.8;
  if (k.fin) vmax *= 0.72;
  if (k.spin > 0) vmax *= 0.3;
  if (k.v < vmax) k.v = Math.min(vmax, k.v + k.acc * (k.boost > 0 || k.mt > 0 ? 2.6 : 1) * (1.12 - k.v / vmax) * dt);
  else k.v = Math.max(vmax, k.v - (k.off ? 10000 : brake ? 6000 : 3200) * dt);
  const sp = k.v / MAXV, grip = clamp(sp * 2.4, 0, 1);
  k.x += k.steer * k.hand * (brake ? DRIFT : 1) * grip * dt - seg.curve * sp * sp * CF * dt;
  // drift: hold the brake through a corner, let go for a short burst
  if (brake && sp > 0.45 && !k.off) { if (Math.abs(k.steer) > 0.25) k.drift += dt; }
  else { if (k.drift > 0.6 && !brake) { k.mt = 0.5 + Math.min(0.7, (k.drift - 0.6) * 0.7); race.emit('turbo', k); } k.drift = 0; }
  if (Math.abs(k.x) > seg.lim) { k.x = Math.sign(k.x) * (seg.lim - 0.03); if (k.v > 3500) { k.v -= k.v * Math.min(1, 3.4 * dt); if (race.t > k.wallT) { k.wallT = race.t + 0.35; race.emit('wall', k); } } }
  if (k.shield > 0) k.shield -= dt;
  k.dist += k.v * dt;
  if (k.roul > 0) { k.roul -= dt; if (k.roul <= 0 && k.pend) { k.item = k.pend; k.pend = 0; race.emit('got', k); } }
  // laps
  const lc = Math.floor(k.dist / tr.len);
  if (k.dist > 0 && lc > k.lapc && !k.fin) {
    const over = (k.dist - lc * tr.len) / Math.max(1, k.v), now = race.t - over, lt = now - k.lapStart;
    k.lapc = lc; k.laps.push(lt); k.lapStart = now; if (!k.best || lt < k.best) k.best = lt;
    if (lc >= race.laps) { k.fin = true; k.finT = now; k.ai = true; if (race.firstFin < 0) race.firstFin = race.t; race.emit('fin', k); if (race.net) race.net.fin(k); }
    else race.emit('lap', k, lt);
  }
}

// The computer driver: outside-inside-outside through corners, slows for the tight ones, goes round slower karts
function aiDrive(race, k, dt) {
  const tr = race.track, seg = tr.segs[Math.floor((((k.dist % tr.len) + tr.len) % tr.len) / SEG) % tr.n], D = race.D, sp = k.v / MAXV;
  const nr = clamp(seg.cn / 3.2, -1, 1), fr = clamp(seg.cf / 3.2, -1, 1), an = Math.abs(nr), room = Math.min(0.92, seg.lim - 0.3);
  let tx = (0.78 * nr - 0.6 * fr * (1 - an)) * room + k.bias * (1 - Math.max(an, Math.abs(fr)));
  let near = 1e9, block = null;
  for (const o of race.karts) { if (o === k) continue; const d = o.dist - k.dist; if (d > 80 && d < 1500 + k.v * 0.22 && d < near && Math.abs(o.x - k.x) < 0.5 && o.v < k.v + 400) { near = d; block = o; } }
  if (block) { let side = block.x > tx ? -1 : 1; if (Math.abs(block.x + side * 0.6) > room) side = -side; tx = block.x + side * 0.6; }
  for (const h of race.haz) if (h.on && h.kind === 2 && (k.key + h.id) % 10 < D.wit * 10) { const d = (((h.z - k.dist) % tr.len) + tr.len) % tr.len; if (d < 2600 && Math.abs(h.x - tx) < 0.36) tx = h.x + (h.x > 0 ? -0.5 : 0.5); }
  if (!k.item && k.roul <= 0 && !block) for (const b of race.boxes) { if (b.t > race.t) continue; const d = (((b.z - k.dist) % tr.len) + tr.len) % tr.len; if (d < 4200 && Math.abs(b.x - tx) < 0.3) { tx = b.x; break; } }
  tx = clamp(tx, -room, room); k.tx += (tx - k.tx) * Math.min(1, dt * 5);
  const need = seg.cm * sp * sp * CF, brake = need > k.hand * 0.96 * D.c + (k.inB ? -0.25 : 0);
  const grip = clamp(sp * 2.4, 0.2, 1), ff = seg.curve * sp * sp * CF / (k.hand * grip * (brake ? DRIFT : 1));
  k.inS = clamp(ff + (k.tx - k.x) * 3.4, -1, 1); k.inB = brake && race.t > 1;
  // rubber band against the leading human, and pickups
  if (race.ref != null && !race.demo) { const gap = k.dist - race.ref; k.vmax = MAXV * (0.94 + CHARS[k.ch].sp * 0.02) * k.skill * (1 - clamp(gap / 90000, -D.rb, D.rb * 1.2)); }
  if (k.item && race.t > k.useT) {
    k.useT = race.t + 0.4 + Math.random() * 0.6; let go = false;
    if (k.item === 1) go = seg.cm < 2.2 && !k.off;
    else if (k.item === 3) go = race.haz.some(h => h.on && h.kind === 4 && h.tg === k.slot) || Math.random() < 0.08;
    else if (k.item === 2) go = race.karts.some(o => o !== k && k.dist - o.dist > 300 && k.dist - o.dist < 3500) || Math.random() < 0.03;
    else go = race.karts.some(o => o !== k && o.dist - k.dist > 600 && o.dist - k.dist < 11000 && !o.fin) && Math.abs(seg.cn) < 3;
    if (go && Math.random() < D.wit) useItem(race, k);
  }
}

function stepRace(race, dt, inS, inB, inUse) {
  const tr = race.track, K = race.karts, me = race.me;
  const pt = race.t; race.t += dt;
  if (pt < 0) { const c = Math.ceil(-race.t); if (c !== race.cnt && c <= 3 && c >= 1) { race.cnt = c; race.emit('count', null, c); } if (race.t >= 0) { race.emit('go'); } }
  let ref = null; for (const k of K) if (k.human && !k.gone && (ref == null || k.dist > ref)) ref = k.dist; race.ref = ref;
  for (const k of K) {
    if (k.remote) { // follow what its owner last told us
      k.pd = k.dist; k.nd += k.nv * dt; k.dist += k.nv * dt; const e = k.nd - k.dist;
      if (Math.abs(e) > 4000) k.dist = k.nd; else k.dist += e * Math.min(1, dt * 5);
      const ex = k.nx - k.x; k.steer += (clamp(ex * 5, -1, 1) - k.steer) * Math.min(1, dt * 8); k.x += ex * Math.min(1, dt * 9); k.v = k.nv;
      k.spin = k.fl & 1 ? (k.spin > 0 ? k.spin + dt : 0.01) : 0; k.boost = k.fl & 2 ? 1 : 0; k.mt = 0; k.shield = k.fl & 4 ? 1 : 0; k.drift = k.fl & 8 ? 1 : 0; k.off = !!(k.fl & 32);
      const lc = Math.floor(k.dist / tr.len); if (lc > k.lapc && k.dist > 0) k.lapc = lc;
      continue;
    }
    if (k === me && !k.fin) { stepKart(race, k, inS, inB, dt); if (inUse) useItem(race, k); }
    else { aiDrive(race, k, dt); stepKart(race, k, k.inS, k.inB, dt); }
  }
  if (race.t > 0) {
    // bumps and slipstream
    for (let i = 0; i < K.length; i++) {
      const a = K[i]; if (a.remote) continue; let dr = false;
      for (let j = 0; j < K.length; j++) {
        if (i === j) continue; const b = K[j], dz = b.dist - a.dist, dx = b.x - a.x, ax = Math.abs(dx);
        if (dz > 550 && dz < 3400 && ax < 0.3 && a.v > 6000) dr = true;
        if (Math.abs(dz) < 560 && ax < 0.36) {
          const push = (0.36 - ax) * (b.remote ? 1 : 0.5) + 0.01; a.x -= (dx >= 0 ? 1 : -1) * push;
          if (dz > 0 && a.v > b.v) { const m = a.v; a.v = b.v * 0.96; if (!b.remote) b.v = Math.min(b.v + (m - b.v) * 0.35, b.vmax * 1.1); }
          if (race.t > a.bumpT) { a.bumpT = race.t + 0.4; race.emit('bump', a); }
        }
      }
      a.draftT = dr ? a.draftT + dt : Math.max(0, a.draftT - dt * 2); if (a.draftT > 0.9) a.draftT = 0.9; a.draft = a.draftT > 0.45;
    }
    // crates
    for (let bi = 0; bi < race.boxes.length; bi++) {
      const b = race.boxes[bi]; if (b.t > race.t) continue;
      for (const k of K) {
        if (k.remote || Math.abs(k.x - b.x) > 0.3 || Math.floor((k.pd - b.z) / tr.len) === Math.floor((k.dist - b.z) / tr.len)) continue;
        b.t = race.t + 5;
        if (!k.item && k.roul <= 0) { k.roul = 1.0; if (race.net && !race.net.host) { k.pend = 0; race.net.pick(k, bi); } else { k.pend = pickKind(race, k); if (race.net) race.net.box(bi, k); } race.emit('pick', k); }
        else if (race.net) race.net.box(bi, null);
        break;
      }
    }
    // oil and rockets
    for (const h of race.haz) {
      if (!h.on) continue; if (race.t > h.ttl) { h.on = false; continue; }
      if (h.kind === 2) { for (const k of K) { if (k.remote || k.spin > 0 || Math.abs(k.x - h.x) > 0.3 || Math.floor((k.pd - h.z) / tr.len) === Math.floor((k.dist - h.z) / tr.len)) continue; h.on = false; hitKart(race, k, false); if (race.net) race.net.hit(h, k); break; } }
      else { h.dist += h.v * dt; const tg = h.tg >= 0 ? K[h.tg] : null;
        if (tg) { h.x += clamp(tg.x - h.x, -2.2 * dt, 2.2 * dt); if (h.dist >= tg.dist - 250) { if (!tg.remote) { h.on = false; hitKart(race, tg, true); if (race.net) race.net.hit(h, tg); } else if (h.dist > tg.dist + 1200) h.on = false; } } }
    }
  }
  // places
  const ord = race.order;
  for (let i = 1; i < ord.length; i++) { const q = ord[i], kq = pkey(K[q]); let j = i - 1; while (j >= 0 && pkey(K[ord[j]]) < kq) { ord[j + 1] = ord[j]; j--; } ord[j + 1] = q; }
  for (let i = 0; i < ord.length; i++) K[ord[i]].place = i + 1;
}
function pkey(k) { return k.fin ? 1e12 - k.finT * 1000 : k.gone ? -1e12 + k.dist : k.dist; }

// Final order: finishers by time, the rest by how far they got (with a fair guess of their time)
function classify(race) {
  const tr = race.track; stepRace(race, 0);
  return race.order.map(i => { const k = race.karts[i]; return { slot: k.slot, t: k.fin ? k.finT : race.t + Math.max(0, race.laps * tr.len - k.dist) / (MAXV * 0.82), fin: k.fin, best: k.best }; });
}
