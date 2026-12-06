// Layby Grand Prix: menus, the race screen and its HUD, results, cup. Everything is on the car screen and is
// worked with tilt left/right, A (select) and B (back), because the phone shows only the wheel and two buttons.
'use strict';
let prefs = Object.assign({ ch: 0, diff: 1, opp: 5, trk: 0 }, L.load('kartprefs') || {});
let bests = (L.load('kartbest') || {}).t || {};
let scr = 'main', sel = 0, flow = '', race = null, demo = null, demoTrk = -1, demoWant = 0, demoAt = 0, results = null, cup = null, cupFresh = false, clock = 0;
const hud = { msg: '', sub: '', t: 0, col: '#fff', newBest: false, lights: 0 };
const CUP_TRACKS = [2, 1, 3, 0], CUP_PTS = [10, 8, 6, 5, 4, 3, 2, 1];
const KART = window.KART = { fast: 1, get race() { return race; }, get scr() { return scr; }, get sel() { return sel; }, get on() { return ON; }, get demo() { return demo; }, frames: 0, ms: 0, worst: 0, gap: 0 };
const savePrefs = () => L.save('kartprefs', prefs);
// Very large car screens are drawn at up to 720 lines and stretched: it looks the same from the driver's seat and keeps
// the frame rate up. If the phone still struggles, the picture steps down once more by itself.
KART.cap = +(new URLSearchParams(location.search).get('cap')) || 720; KART.slow = 0;
function refit() { const dpr = devicePixelRatio || 1, h = innerHeight * dpr, s = Math.min(1, KART.cap / h); W = C.width = Math.max(2, Math.round(innerWidth * dpr * s)); H = C.height = Math.max(2, Math.round(h * s)); }
addEventListener('resize', refit); refit();

// ---- drawing helpers
function tx(s, x, y, size, col, align, outline, maxW) {
  ctx.font = `italic 800 ${size}px system-ui, sans-serif`; ctx.textAlign = align || 'center'; ctx.textBaseline = 'middle';
  if (outline !== false) { ctx.lineJoin = 'round'; ctx.lineWidth = Math.max(2, size * 0.17); ctx.strokeStyle = 'rgba(8,10,24,0.88)'; ctx.strokeText(s, x, y, maxW); }
  ctx.fillStyle = col || '#fff'; ctx.fillText(s, x, y, maxW);
}
function wrap(s, x, y, maxW, size, col, align) {
  ctx.font = `italic 800 ${size}px system-ui, sans-serif`; const words = String(s).split(' '); let line = '', n = 0;
  for (const w of words) { if (line && ctx.measureText(line + ' ' + w).width > maxW) { tx(line, x, y + n * size * 1.25, size, col, align, false); n++; line = w; } else line = line ? line + ' ' + w : w; }
  if (line) { tx(line, x, y + n * size * 1.25, size, col, align, false); n++; } return n;
}
function pnl(x, y, w, h, r, fill, stroke, lw) { ctx.beginPath(); ctx.roundRect(x, y, w, h, r); if (fill) { ctx.fillStyle = fill; ctx.fill(); } if (stroke) { ctx.strokeStyle = stroke; ctx.lineWidth = lw || 3; ctx.stroke(); } }
const fmt = t => { if (!(t > 0)) return '-:--.--'; const m = t / 60 | 0, s = t - m * 60; return m + ':' + (s < 10 ? '0' : '') + s.toFixed(2); };
const face = (ch, x, y, s) => { if (ART.face[ch]) ctx.drawImage(ART.face[ch], x - s / 2, y - s * 0.56, s, s); };
const kartImg = (ch, x, y, w, fr) => { if (ART.kart[ch]) ctx.drawImage(ART.kart[ch][fr == null ? 2 : fr], x - w / 2, y - w * 0.9, w, w * 0.9); };

// ---- sound: short beeps from lib.js plus one engine note that follows the speed
let eng = null;
function engine(sp, on) {
  try {
    if (!eng) { if (!on) return; if (!_audio) beep(1, 5, 'sine', 0.0001); const o = _audio.createOscillator(), g = _audio.createGain(); o.type = 'sawtooth'; g.gain.value = 0; o.connect(g); g.connect(_audio.destination); o.start(); eng = { o, g }; }
    eng.g.gain.value = on ? 0.022 + sp * 0.012 : 0; eng.o.frequency.value = 55 + sp * 150 + (sp * 6 % 1) * 12;
  } catch (e) {}
}
function say(m, col, sub, t) { hud.msg = m; hud.col = col || '#fff'; hud.sub = sub || ''; hud.t = t || 2; }
function onEvent(ev, k, a) {
  const r = race; if (!r || this !== r) return; const me = k && k === r.me;
  if (ev === 'count') { beep(440, 160, 'square', 0.07); hud.lights = 4 - a; }
  else if (ev === 'go') { beep(880, 420, 'square', 0.08); hud.lights = 5; say(KT.go, '#39ff7a', '', 1.1); }
  else if (!me) return;
  else if (ev === 'lap') { const id = r.track.id, nb = !bests[id] || a < bests[id]; if (nb) { bests[id] = a; L.save('kartbest', { t: bests }); }
    say(k.lapc === r.laps - 1 ? KT.finalLap : KT.lap + ' ' + (k.lapc + 1) + '/' + r.laps, '#ffd23f', (nb ? KT.newBest + '  ' : '') + fmt(a), 2.4); beep(660, 100, 'triangle'); setTimeout(() => beep(880, 160, 'triangle'), 110); }
  else if (ev === 'fin') { const lt = k.laps[k.laps.length - 1], id = r.track.id; if (!bests[id] || lt < bests[id]) { bests[id] = lt; L.save('kartbest', { t: bests }); }
    say(KT.finish, '#ffd23f', '', 4); [523, 659, 784, 1047].forEach((f, i) => setTimeout(() => beep(f, 200, 'triangle', 0.08), i * 140)); L.rumble(200); }
  else if (ev === 'pick') beep(990, 60, 'square', 0.04);
  else if (ev === 'got') beep(1320, 120, 'triangle', 0.06);
  else if (ev === 'use') beep(a === 1 ? 300 : 520, 180, 'sawtooth', 0.05);
  else if (ev === 'turbo') { beep(240, 260, 'sawtooth', 0.06); say(KT.turbo, '#ff9f1c', '', 0.7); }
  else if (ev === 'hit') { beep(120, 450, 'sawtooth', 0.09); L.rumble(350); }
  else if (ev === 'pop') { beep(1500, 90, 'sine', 0.06); L.rumble(60); }
  else if (ev === 'bump') { beep(160, 70, 'square', 0.05); L.rumble(70); }
  else if (ev === 'wall') { beep(90, 60, 'sawtooth', 0.05); L.rumble(45); }
}

// ---- starting things
function startRace(o) {
  o.emit = onEvent; race = newRace(o); race.emit = onEvent.bind(race); scr = 'race'; results = null; hud.msg = ''; hud.t = 0; hud.lights = 0; hud.newBest = false; race.rs = false;
  say('', '#fff', '', 0);
}
function aiGrid(n, mine) {
  const pool = CHARS.map((_, i) => i).filter(i => i !== mine), r = rng(Date.now() & 0xffff);
  for (let i = pool.length - 1; i > 0; i--) { const j = r() * (i + 1) | 0; [pool[i], pool[j]] = [pool[j], pool[i]]; }
  return pool.slice(0, n).map(ch => ({ ch, name: CHARS[ch].name }));
}
function startQuick() { const g = aiGrid(prefs.opp, prefs.ch); g.push({ ch: prefs.ch, name: ME.name, human: true, me: true }); startRace({ track: prefs.trk, mode: 'quick', diff: prefs.diff, grid: g }); }
function newCup() { cup = { ch: prefs.ch, diff: prefs.diff, i: 0, grid: aiGrid(7, prefs.ch), pts: [0, 0, 0, 0, 0, 0, 0, 0], last: null }; L.save('kartcup', cup); }
function startCupRace() { const g = cup.grid.map(q => ({ ch: q.ch, name: q.name })); g.push({ ch: cup.ch, name: ME.name, human: true, me: true }); startRace({ track: CUP_TRACKS[cup.i], mode: 'cup', diff: cup.diff, grid: g }); }
function cupTable() { return cup.pts.map((p, i) => ({ i, p, ch: i < 7 ? cup.grid[i].ch : cup.ch, name: i < 7 ? cup.grid[i].name : ME.name, me: i === 7 })).sort((a, b) => b.p - a.p || b.i - a.i); }
function endRace() {
  const r = race, res = r.result || classify(r);
  results = res.map((q, i) => { const k = r.karts[q.slot]; return { ch: k.ch, name: k.name, t: q.t, fin: q.fin, me: k === r.me, human: k.human, best: q.best, slot: q.slot, pts: 0 }; });
  if (r.mode === 'cup') { results.forEach((q, i) => { q.pts = CUP_PTS[i] || 0; cup.pts[q.slot] += q.pts; }); cup.i++; L.save('kartcup', cup); cupFresh = true; }
  scr = 'results'; engine(0, false); demoTrk = -1;
}
function toMain() { scr = 'main'; sel = 0; flow = ''; race = null; engine(0, false); }
function go(s, v) { scr = s; sel = v || 0; beep(520, 50, 'triangle', 0.04); }

// ---- the demo race behind the menus
function runDemo(dt) {
  if (scr === 'track' && sel !== demoWant) { demoWant = sel; demoAt = clock + 0.35; }
  if (scr === 'room' || scr === 'lobby') { if (ON.state === 'room' && ON.trk !== demoWant) { demoWant = ON.trk; demoAt = clock + 0.35; } }
  if (!demo || (demoTrk !== demoWant && clock >= demoAt)) {
    demoTrk = demoWant; demo = newRace({ track: demoTrk, demo: true, diff: 2, seed: 7 + demoTrk, grid: aiGrid(6, -1) }); demo.t = 0.01;
    const off = (demo.track.n * 0.3 | 0) * SEG; for (const k of demo.karts) { k.dist += off; k.pd = k.dist; k.lapc = Math.floor(k.dist / demo.track.len); k.v = 9000; }
  }
  stepRace(demo, Math.min(dt, 0.034), 0, false, false);
  const c = demo.karts[demo.order[Math.min(2, demo.order.length - 1)]]; demo.cam = c;
  drawWorld(demo, c.dist, c.x, dt);
  ctx.fillStyle = 'rgba(8,10,26,0.62)'; ctx.fillRect(0, 0, W, H);
}

// ---- menus
function menuPick(n, d) { if (d === 'l') { sel = (sel + n - 1) % n; beep(380, 30, 'square', 0.03); } if (d === 'r') { sel = (sel + 1) % n; beep(380, 30, 'square', 0.03); } }
function header(s) { const u = H / 100; tx(s, W / 2, u * 11, u * 8, '#fff'); ctx.fillStyle = '#ffd23f'; ctx.fillRect(W / 2 - u * 14, u * 16.5, u * 28, u * 0.8); }
function footer(s) { const u = H / 100; pnl(0, H - u * 9, W, u * 9, 0, 'rgba(6,8,20,0.7)'); tx(s || KT.hint, W / 2, H - u * 4.4, u * 4.2, '#cfe3ff', 'center', false, W * 0.94); }
function card(x, y, w, h, on, col) { pnl(x - w / 2, y - h / 2, w, h, h * 0.08, on ? 'rgba(30,40,80,0.94)' : 'rgba(16,20,40,0.82)', on ? (col || '#ffd23f') : 'rgba(255,255,255,0.18)', on ? H * 0.008 : 2); }
function arrows(y) { const u = H / 100, p = Math.sin(clock * 6) * u; tx('◀', u * 6 - p, y, u * 9, '#ffd23f'); tx('▶', W - u * 6 + p, y, u * 9, '#ffd23f'); }
function trophy(x, y, s) { ctx.fillStyle = '#ffd23f'; ctx.beginPath(); ctx.moveTo(x - s * 0.5, y - s * 0.6); ctx.lineTo(x + s * 0.5, y - s * 0.6); ctx.quadraticCurveTo(x + s * 0.5, y + s * 0.2, x, y + s * 0.25); ctx.quadraticCurveTo(x - s * 0.5, y + s * 0.2, x - s * 0.5, y - s * 0.6); ctx.fill();
  ctx.strokeStyle = '#ffd23f'; ctx.lineWidth = s * 0.09; ctx.beginPath(); ctx.arc(x - s * 0.5, y - s * 0.3, s * 0.2, 1.4, 4.9); ctx.stroke(); ctx.beginPath(); ctx.arc(x + s * 0.5, y - s * 0.3, s * 0.2, -1.75, 1.75); ctx.stroke();
  ctx.fillRect(x - s * 0.07, y + s * 0.2, s * 0.14, s * 0.25); ctx.fillRect(x - s * 0.3, y + s * 0.42, s * 0.6, s * 0.14); ctx.fillStyle = 'rgba(255,255,255,0.4)'; ctx.fillRect(x - s * 0.34, y - s * 0.5, s * 0.1, s * 0.45); }
function globe(x, y, s) { ctx.strokeStyle = '#5ff2ff'; ctx.lineWidth = s * 0.07; ctx.beginPath(); ctx.arc(x, y, s * 0.5, 0, 6.3); ctx.moveTo(x - s * 0.5, y); ctx.lineTo(x + s * 0.5, y); ctx.moveTo(x + s * 0.2, y); ctx.ellipse(x, y, s * 0.2, s * 0.5, 0, 0, 6.3); ctx.moveTo(x - s * 0.43, y - s * 0.25); ctx.lineTo(x + s * 0.43, y - s * 0.25); ctx.moveTo(x - s * 0.43, y + s * 0.25); ctx.lineTo(x + s * 0.43, y + s * 0.25); ctx.stroke(); }
function statBar(label, v, x, y, w) { const u = H / 100; tx(label, x, y, u * 3.6, '#cfe3ff', 'left', false); for (let i = 0; i < 5; i++) pnl(x + w * 0.5 + i * w * 0.1, y - u * 1.4, w * 0.085, u * 2.8, u * 0.6, i < v ? '#ffd23f' : 'rgba(255,255,255,0.16)'); }

function menus(dt, A, B, d) {
  const u = H / 100, cx = W / 2;
  if (scr === 'main') {
    const hasCup = !!L.load('kartcup'), items = [['quick', KT.quick, KT.quickD], ['cup', KT.cup, hasCup ? KT.cupCont : KT.cupD], ['online', KT.online, KT.onlineD]];
    menuPick(3, d);
    tx(KT.title, cx + u * 0.6, u * 16.6, u * 13, '#0a0e20', 'center', false); tx(KT.title, cx, u * 16, u * 13, '#ffd23f');
    ctx.fillStyle = '#e4372e'; ctx.fillRect(cx - u * 40, u * 24.5, u * 80, u * 1); ctx.fillStyle = '#f4f4f4'; for (let i = 0; i < 40; i++) if (i % 2) ctx.fillRect(cx - u * 40 + i * u * 2, u * 24.5, u * 2, u * 1);
    const cw = Math.min(W * 0.28, u * 62), chh = u * 46, gap = cw * 1.08;
    items.forEach((it, i) => { const x = cx + (i - 1) * gap, y = u * 56, on = i === sel, s = on ? 1.05 : 0.96; card(x, y, cw * s, chh * s, on);
      if (i === 0) kartImg(prefs.ch, x, y - u * 1, u * 24 * s, on ? 2 + Math.round(Math.sin(clock * 3)) : 2); if (i === 1) trophy(x, y - u * 10, u * 17 * s); if (i === 2) { globe(x, y - u * 10, u * 17 * s); }
      tx(it[1], x, y + u * 7, u * 6.2, on ? '#ffd23f' : '#fff', 'center', true, cw * 0.9); wrap(it[2], x, y + u * 13.5, cw * 0.84, u * 3.3, '#cfe3ff'); });
    footer();
    if (A) { flow = items[sel][0]; if (flow === 'cup' && hasCup) go('cupmenu'); else go('char', prefs.ch); }
  }
  else if (scr === 'char') {
    menuPick(8, d); header(KT.pickChar); const c = CHARS[sel];
    const pw = Math.min(W * 0.8, u * 150), px = cx - pw / 2; pnl(px, u * 21, pw, u * 45, u * 3, 'rgba(16,20,40,0.86)', c.c1 === '#22242c' ? c.c2 : c.c1, u * 0.7);
    face(sel, px + pw * 0.16, u * 44, u * 36); kartImg(sel, px + pw * 0.42, u * 62, u * 32, 2 + Math.round(Math.sin(clock * 2.5) * 1.4));
    tx(c.name, px + pw * 0.6, u * 29, u * 7, '#fff', 'left', true, pw * 0.38);
    statBar(KT.speed, c.sp, px + pw * 0.6, u * 39, pw * 0.36); statBar(KT.accel, c.ac, px + pw * 0.6, u * 47, pw * 0.36); statBar(KT.handling, c.hd, px + pw * 0.6, u * 55, pw * 0.36);
    const ts = Math.min(W / 9, u * 19); for (let i = 0; i < 8; i++) { const x = cx + (i - 3.5) * ts * 1.06, on = i === sel; card(x, u * 79, ts * (on ? 1.08 : 0.94), ts * (on ? 1.08 : 0.94), on); face(i, x, u * 79.5, ts * (on ? 0.95 : 0.8)); }
    footer();
    if (A) { prefs.ch = sel; savePrefs(); if (flow === 'quick') go('track', prefs.trk); else if (flow === 'cup') go('diff', prefs.diff); else { ON.enter(); go('lobby'); } }
    if (B) go('main', ['quick', 'cup', 'online'].indexOf(flow));
  }
  else if (scr === 'track') {
    menuPick(TRACKS.length, d); header(KT.pickTrack); const tr = getTrack(sel), pw = Math.min(W * 0.74, u * 150), px = cx - pw / 2;
    pnl(px, u * 22, pw, u * 54, u * 3, 'rgba(16,20,40,0.86)', '#ffd23f', u * 0.7);
    drawShape(tr, px + pw * 0.27, u * 49, pw * 0.42, u * 40, u * 1.1, '#f2f4f8', demo && demoTrk === sel ? Math.floor((((demo.cam.dist % tr.len) + tr.len) % tr.len) / SEG) : null);
    tx(tr.name, px + pw * 0.53, u * 31, u * 7.4, '#ffd23f', 'left', true, pw * 0.44);
    const n = wrap(KT['trk_' + tr.id], px + pw * 0.53, u * 40, pw * 0.43, u * 3.6, '#e6eeff', 'left');
    tx(kf(KT.laps, LAPS) + '  ·  ' + (tr.len / 1000 * 0.012).toFixed(1) + ' km', px + pw * 0.53, u * 59, u * 3.6, '#cfe3ff', 'left', false);
    tx(KT.bestLap + ': ' + (bests[tr.id] ? fmt(bests[tr.id]) : KT.noBest), px + pw * 0.53, u * 66, u * 4.2, bests[tr.id] ? '#39ff7a' : '#9aa6c0', 'left', false);
    for (let i = 0; i < TRACKS.length; i++) pnl(cx + (i - (TRACKS.length - 1) / 2) * u * 4 - u, u * 81, u * 2, u * 2, u, i === sel ? '#ffd23f' : 'rgba(255,255,255,0.3)');
    arrows(u * 49); footer();
    if (A) { prefs.trk = sel; savePrefs(); go('diff', prefs.diff); } if (B) go('char', prefs.ch);
  }
  else if (scr === 'diff' || scr === 'opp') {
    const isD = scr === 'diff', opts = isD ? [KT.easy, KT.normal, KT.hard] : ['3', '4', '5', '6', '7'], n = opts.length; menuPick(n, d); header(isD ? KT.pickDiff : KT.pickOpp);
    const pw = Math.min(W * 0.9 / n, u * (isD ? 46 : 26)); opts.forEach((o, i) => { const x = cx + (i - (n - 1) / 2) * pw * 1.08, on = i === sel; card(x, u * 50, pw * (on ? 1.04 : 0.95), u * (on ? 32 : 28), on, isD ? ['#39ff7a', '#ffd23f', '#ff4d6d'][i] : '#ffd23f');
      tx(o, x, u * 50, u * (isD ? 6.4 : 12), on ? '#fff' : '#b9c4dd', 'center', true, pw * 0.86); if (isD) for (let q = 0; q <= i; q++) pnl(x + (q - i / 2) * u * 4 - u * 1.3, u * 58, u * 2.6, u * 2.6, u * 1.3, ['#39ff7a', '#ffd23f', '#ff4d6d'][i]); });
    footer();
    if (A) { if (isD) { prefs.diff = sel; savePrefs(); if (flow === 'cup') { newCup(); cupFresh = false; go('cuptable'); } else go('opp', prefs.opp - 3); } else { prefs.opp = sel + 3; savePrefs(); startQuick(); } }
    if (B) { if (isD) { if (flow === 'cup') go('char', prefs.ch); else go('track', prefs.trk); } else go('diff', prefs.diff); }
  }
  else if (scr === 'cupmenu') {
    menuPick(2, d); header(KT.cup); const sv = L.load('kartcup'), cw = Math.min(W * 0.36, u * 70);
    [[KT.cupCont, sv ? kf(KT.cupRace, Math.min(4, sv.i + 1)) : ''], [KT.cupNew, KT.cupD]].forEach((it, i) => { const x = cx + (i - 0.5) * cw * 1.1, on = i === sel; card(x, u * 52, cw * (on ? 1.04 : 0.96), u * 40, on); trophy(x, u * 44, u * 14);
      tx(it[0], x, u * 60, u * 5.6, on ? '#ffd23f' : '#fff', 'center', true, cw * 0.9); tx(it[1], x, u * 67, u * 3.4, '#cfe3ff', 'center', false, cw * 0.9); });
    footer();
    if (A) { if (sel === 0 && sv) { cup = sv; cupFresh = false; go('cuptable'); } else { flow = 'cup'; go('char', prefs.ch); } } if (B) go('main', 1);
  }
  else if (scr === 'cuptable') {
    const done = cup.i >= 4, tb = cupTable(), myP = tb.findIndex(q => q.me) + 1; header(done ? (myP === 1 ? KT.cupWon : kf(KT.cupEnd, myP)) : KT.standings);
    const pw = Math.min(W * 0.46, u * 90), px = done ? cx - pw / 2 : cx - Math.min(W * 0.46, u * 92);
    pnl(px, u * 20, pw, u * 68, u * 3, 'rgba(16,20,40,0.88)', 'rgba(255,255,255,0.2)', 2);
    tb.forEach((q, i) => { const y = u * 25 + i * u * 8; if (q.me) pnl(px + u, y - u * 3.7, pw - u * 2, u * 7.4, u * 2, 'rgba(255,210,63,0.22)'); tx(String(i + 1), px + u * 5, y, u * 5, i === 0 ? '#ffd23f' : '#fff'); face(q.ch, px + u * 12, y, u * 7.4);
      tx(q.name, px + u * 18, y, u * 4.4, q.me ? '#ffd23f' : '#fff', 'left', false, pw - u * 42); tx(q.p + ' ' + KT.pts, px + pw - u * 4, y, u * 4.6, '#fff', 'right', false); });
    if (!done) { const tr = getTrack(CUP_TRACKS[cup.i]), x0 = cx + u * 3, w2 = Math.min(W * 0.44, u * 88); demoWant = CUP_TRACKS[cup.i]; pnl(x0, u * 20, w2, u * 68, u * 3, 'rgba(16,20,40,0.88)', '#ffd23f', u * 0.6);
      tx(kf(KT.cupRace, cup.i + 1).toUpperCase(), x0 + w2 / 2, u * 27, u * 4.4, '#cfe3ff', 'center', false); tx(tr.name, x0 + w2 / 2, u * 35, u * 6.6, '#ffd23f', 'center', true, w2 * 0.92);
      drawShape(tr, x0 + w2 / 2, u * 60, w2 * 0.8, u * 34, u * 1, '#f2f4f8'); }
    else if (myP <= 3) trophy(px + pw + u * 16, u * 50, u * 22);
    footer(done ? KT.toMenu : KT.cupNext);
    if (done) { if (A || B) { L.clear('kartcup'); cup = null; toMain(); } }
    else { if (A) startCupRace(); if (B) { toMain(); sel = 1; } }
  }
  else if (scr === 'lobby' || scr === 'room') online(A, B, d);
  else if (scr === 'results') showResults(A, B);
  if (ON.toastT > 0 && ON.toast) { ctx.font = `italic 800 ${u * 4.4}px system-ui, sans-serif`; const w = ctx.measureText(ON.toast).width + u * 8; pnl(cx - w / 2, u * 1.5, w, u * 8, u * 4, 'rgba(255,210,63,0.95)'); tx(ON.toast, cx, u * 5.6, u * 4.4, '#141826', 'center', false); }
}

function online(A, B, d) {
  const u = H / 100, cx = W / 2;
  if (ON.inv && ON.state === 'lobby') { // an invitation covers the lobby
    header(KT.lobby); const pw = Math.min(W * 0.8, u * 130); pnl(cx - pw / 2, u * 30, pw, u * 36, u * 4, 'rgba(30,40,80,0.96)', '#ffd23f', u * 0.8);
    tx(kf(KT.invited, ON.inv.fromName), cx, u * 43, u * 6, '#fff', 'center', true, pw * 0.92); tx(KT.accept + '      ' + KT.decline, cx, u * 56, u * 5, '#ffd23f', 'center', false, pw * 0.9);
    if (A) ON.accept(true); else if (B) ON.accept(false); return;
  }
  if (ON.state === 'lobby') {
    scr = 'lobby'; const items = [{ t: 'host' }];
    for (const p of ON.players) if (p.status === 'host' && p.room && p.n < 4) items.push({ t: 'join', p });
    for (const p of ON.players) if (p.status === 'free') items.push({ t: 'inv', p });
    const busy = ON.players.filter(p => p.status === 'busy' || (p.status === 'host' && p.n >= 4)).length;
    if (sel >= items.length) sel = items.length - 1; menuPick(items.length, d); header(KT.lobby);
    const cw = Math.min(W * 0.27, u * 56), vis = Math.max(1, Math.floor(W / (cw * 1.08))), first = Math.max(0, Math.min(items.length - vis, sel - (vis >> 1))), nshow = Math.min(vis, items.length);
    for (let q = 0; q < nshow; q++) { const i = first + q, it = items[i], x = cx + (q - (nshow - 1) / 2) * cw * 1.08, on = i === sel; card(x, u * 48, cw * (on ? 1.04 : 0.95), u * 40, on, it.t === 'host' ? '#39ff7a' : '#ffd23f');
      if (it.t === 'host') { tx('+', x, u * 40, u * 18, '#39ff7a'); tx(KT.hostRace, x, u * 54, u * 5.2, on ? '#fff' : '#cfe3ff', 'center', true, cw * 0.9); wrap(KT.hostD, x, u * 60, cw * 0.84, u * 3.1, '#cfe3ff'); }
      else { pnl(x - u * 7, u * 31, u * 14, u * 14, u * 7, it.t === 'join' ? '#ffd23f' : '#5ff2ff'); tx(it.p.name.slice(0, 1).toUpperCase(), x, u * 38.4, u * 9, '#141826', 'center', false);
        tx(kf(it.t === 'join' ? KT.joinRace : KT.invite, it.p.name), x, u * 54, u * 4.6, on ? '#fff' : '#cfe3ff', 'center', true, cw * 0.9); if (it.t === 'join') tx(kf(KT.seats, it.p.n), x, u * 61, u * 3.4, '#ffd23f', 'center', false); } }
    if (items.length === 1) wrap(KT.nobody, cx, u * 76, W * 0.8, u * 3.6, '#cfe3ff'); else if (busy) tx(busy + ' × ' + KT.racing, cx, u * 78, u * 3.6, '#9aa6c0', 'center', false);
    if (!NET.open) tx(KT.offline, cx, u * 84, u * 3.6, '#ff8c8c', 'center', false);
    footer();
    if (A) { const it = items[sel]; if (it.t === 'host') ON.open(); else if (it.t === 'join') ON.join(it.p.room); else ON.open(it.p); beep(520, 50, 'triangle', 0.04); }
    if (B) { ON.leave(); toMain(); sel = 2; }
    return;
  }
  // in a room (or still knocking)
  scr = 'room'; header(KT.room); const host = ON.host(), tr = getTrack(ON.trk);
  if (ON.state === 'joining') { tx(KT.connecting, cx, u * 50, u * 6, '#cfe3ff'); footer(KT.leaveB); if (B) { ON.leaveRoom(); scr = 'lobby'; } return; }
  const sw = Math.min(W * 0.135, u * 30), lx = Math.max(u * 3, cx - sw * 4.4 - u * 2);
  for (let i = 0; i < 4; i++) { const r = ON.roster[i], x = lx + sw * 0.55 + i * sw * 1.08; card(x, u * 46, sw, u * 44, !!r && r.id === ME.id, '#ffd23f');
    if (r) { face(r.ch, x, u * 42, sw * 0.8); tx(r.name, x, u * 59, u * 3.8, '#fff', 'center', true, sw * 0.9); if (i === 0) tx('HOST', x, u * 64, u * 2.8, '#39ff7a', 'center', false); }
    else { tx('?', x, u * 42, u * 12, 'rgba(255,255,255,0.25)', 'center', false); tx(KT.empty, x, u * 59, u * 3.2, '#9aa6c0', 'center', false, sw * 0.9); tx('+ ' + KT.cpu, x, u * 64, u * 2.6, '#9aa6c0', 'center', false, sw * 0.9); } }
  const tx0 = lx + sw * 4.4, tw = W - tx0 - u * 3; pnl(tx0, u * 24, tw, u * 44, u * 3, 'rgba(16,20,40,0.88)', host ? '#ffd23f' : 'rgba(255,255,255,0.2)', host ? u * 0.6 : 2);
  tx(tr.name, tx0 + tw / 2, u * 30, u * 5.2, '#ffd23f', 'center', true, tw * 0.92); drawShape(tr, tx0 + tw / 2, u * 49, tw * 0.8, u * 26, u * 0.9, '#f2f4f8'); if (host) tx(KT.trackLR, tx0 + tw / 2, u * 64.5, u * 3.2, '#cfe3ff', 'center', false);
  let line = host ? (ON.auto > 0 ? kf(KT.starting, Math.ceil(ON.auto)) : ON.out ? kf(KT.waiting, ON.out.name) : ON.roster.length > 1 ? KT.startA : KT.needTwo) : kf(KT.waitHost, ON.roster[0] ? ON.roster[0].name : '…');
  tx(line, cx, u * 79, u * 5, host && ON.roster.length > 1 ? '#39ff7a' : '#cfe3ff', 'center', true, W * 0.94);
  footer((host ? KT.startA + '  ·  ' + KT.trackLR + '  ·  ' : '') + KT.leaveB);
  if (host) { if (d === 'l' || d === 'r') { ON.trk = (ON.trk + (d === 'r' ? 1 : TRACKS.length - 1)) % TRACKS.length; prefs.trk = ON.trk; savePrefs(); ON.sendRoster(); beep(380, 30, 'square', 0.03); } if (A) ON.start(); }
  if (B) { ON.leaveRoom(); scr = 'lobby'; sel = 0; }
}

function showResults(A, B) {
  const u = H / 100, cx = W / 2, R = results; header(race ? race.track.name : KT.results);
  // podium
  const bx = Math.max(u * 30, cx - Math.min(W * 0.24, u * 50)), bw = Math.min(W * 0.13, u * 26), hs = [u * 22, u * 30, u * 16], ord = [1, 0, 2];
  ord.forEach((p, q) => { const r = R[p]; if (!r) return; const x = bx + (q - 1) * bw * 1.04, top = u * 86 - hs[q]; pnl(x - bw / 2, top, bw, hs[q], u * 1.2, ['#c9ced6', '#ffd23f', '#d98a4a'][q]); tx(String(p + 1), x, top + hs[q] * 0.5, u * 9, 'rgba(20,24,38,0.85)', 'center', false);
    kartImg(r.ch, x, top + u * 1, bw * 0.92, 2); tx(r.name, x, top - bw * 0.92 - u * 2, u * 3.4, r.me ? '#ffd23f' : '#fff', 'center', true, bw * 1.1); });
  // list
  const lw = Math.min(W * 0.42, u * 84), lx = Math.min(W - lw - u * 3, cx + u * 8), rh = Math.min(u * 8, u * 64 / R.length); pnl(lx, u * 21, lw, rh * R.length + u * 3, u * 3, 'rgba(16,20,40,0.88)', 'rgba(255,255,255,0.2)', 2);
  R.forEach((r, i) => { const y = u * 22.5 + rh * (i + 0.5); if (r.me) pnl(lx + u, y - rh * 0.46, lw - u * 2, rh * 0.92, u * 2, 'rgba(255,210,63,0.22)'); tx(String(i + 1), lx + u * 4.5, y, rh * 0.6, i === 0 ? '#ffd23f' : '#fff'); face(r.ch, lx + u * 11, y, rh * 0.95);
    tx(r.name + (r.human && !r.me ? ' ●' : ''), lx + u * 16, y, rh * 0.52, r.me ? '#ffd23f' : '#fff', 'left', false, lw - u * 46); tx(r.pts ? '+' + r.pts : '', lx + lw - u * 21, y, rh * 0.5, '#39ff7a', 'right', false); tx(i === 0 ? fmt(r.t) : '+' + Math.max(0, r.t - R[0].t).toFixed(1) + 's', lx + lw - u * 3, y, rh * 0.5, r.fin ? '#e6eeff' : '#9aa6c0', 'right', false); });
  const mode = race ? race.mode : 'quick'; footer(mode === 'quick' ? KT.again : KT.next);
  if (mode === 'quick') { if (A) startQuick(); else if (B) toMain(); }
  else if (mode === 'cup') { if (A || B) go('cuptable'); }
  else if (A || B) { ON.backToRoom(); race = null; scr = 'room'; }
}

// ---- the race screen
function drawHud(dt) {
  const r = race, me = r.me, u = H / 100, n = r.karts.length;
  // place, lap and times (top left)
  pnl(u * 2, u * 2, u * 44, u * 21, u * 3, 'rgba(8,10,24,0.55)');
  tx(String(me.place), u * 10, u * 12.5, u * 17, me.place === 1 ? '#ffd23f' : '#fff'); tx('/' + n, u * 17.5, u * 17, u * 5, '#cfe3ff', 'left');
  tx(KT.lap + ' ' + Math.min(r.laps, me.lapc + 1) + '/' + r.laps, u * 27, u * 7, u * 4.2, '#ffd23f', 'left', false, u * 18);
  tx(fmt(me.fin ? me.finT : Math.max(0, r.t)), u * 27, u * 12.6, u * 4.6, '#fff', 'left', false);
  tx('★ ' + (bests[r.track.id] ? fmt(bests[r.track.id]) : '-:--.--'), u * 27, u * 18, u * 3.6, '#39ff7a', 'left', false);
  drawMini(r, W - RV.mm.w - u * 2, u * 2);
  // pickup slot (bottom left)
  const bs = u * 20, bx = u * 3, by = H - bs - u * 3; pnl(bx, by, bs, bs, u * 3.5, 'rgba(8,10,24,0.6)', me.item ? '#ffd23f' : 'rgba(255,255,255,0.35)', u * 0.7);
  const ic = me.roul > 0 ? 1 + (Math.floor(clock * 14) % 4) : me.item; if (ic) ctx.drawImage(ART.icon[ic], bx + bs * 0.1, by + bs * 0.1, bs * 0.8, bs * 0.8);
  if (me.item && me.roul <= 0) { pnl(bx + bs - u * 4, by - u * 3, u * 8, u * 8, u * 4, '#ffd23f'); tx('B', bx + bs, by + u * 1.2, u * 5.4, '#141826', 'center', false); tx(KT['it' + me.item], bx + bs / 2, by + bs - u * 2.6, u * 3, '#fff', 'center', true, bs * 0.9); }
  // speed (bottom right)
  const kmh = Math.round(me.v / MAXV * 172); tx(String(kmh), W - u * 15, H - u * 11, u * 12, me.boost > 0 || me.mt > 0 ? '#ff9f1c' : '#fff', 'right'); tx(KT.kmh, W - u * 4, H - u * 8.5, u * 3.6, '#cfe3ff', 'right');
  if (me.draft) tx(KT.draft, W - u * 4, H - u * 20, u * 4, '#5ff2ff', 'right');
  if (me.drift > 0.1) { const f = Math.min(1, me.drift / 0.6); pnl(W - u * 34, H - u * 26.5, u * 30, u * 2.6, u * 1.3, 'rgba(8,10,24,0.6)'); pnl(W - u * 34, H - u * 26.5, u * 30 * f, u * 2.6, u * 1.3, f >= 1 ? '#ff9f1c' : '#ffe14a'); }
  if ((me.boost > 0 || me.mt > 0) && RV.meW) { ctx.strokeStyle = 'rgba(255,255,255,0.5)'; ctx.lineWidth = u * 0.5; ctx.beginPath(); for (let i = 0; i < 10; i++) { const a = Math.random() * 6.28, r1 = H * (0.42 + Math.random() * 0.2), r2 = r1 + H * 0.16; ctx.moveTo(W / 2 + Math.cos(a) * r1 * 1.6, H * 0.5 + Math.sin(a) * r1); ctx.lineTo(W / 2 + Math.cos(a) * r2 * 1.6, H * 0.5 + Math.sin(a) * r2); } ctx.stroke(); }
  // start lights and messages
  if (r.t < 1.2) { const on = r.t >= 0 ? 0 : Math.min(3, Math.floor(r.t + 4)), lw = u * 46; pnl(W / 2 - lw / 2, u * 5, lw, u * 17, u * 4, 'rgba(8,10,24,0.85)');
    for (let i = 0; i < 3; i++) { ctx.fillStyle = r.t >= 0 ? '#39ff7a' : i < on ? '#ff3b3b' : '#3a1f24'; ctx.beginPath(); ctx.arc(W / 2 + (i - 1) * u * 13, u * 13.5, u * 5.4, 0, 6.3); ctx.fill(); }
    if (r.t < 0) { const pw = Math.min(W * 0.94, u * 150); pnl(W / 2 - pw / 2, u * 24, pw, u * 13.5, u * 3, 'rgba(8,10,24,0.78)'); tx(KT.howTo, W / 2, u * 28, u * 3.9, '#fff', 'center', false, pw * 0.94); tx(KT.startTip, W / 2, u * 33.6, u * 3.4, '#ffd23f', 'center', false, pw * 0.94); } }
  if (hud.t > 0) { hud.t -= dt; const y = u * 31; if (hud.msg) tx(hud.msg, W / 2, y, u * 11, hud.col, 'center', true, W * 0.9); if (hud.sub) tx(hud.sub, W / 2, y + u * 9, u * 4.6, '#fff', 'center', true, W * 0.9); }
  if (me.fin) tx(r.mode === 'online' && !r.result ? KT.waitRes : '', W / 2, u * 50, u * 4.6, '#cfe3ff');
  if (ON.toastT > 0 && ON.toast && r.mode === 'online') tx(ON.toast, W / 2, u * 25, u * 4, '#ffd23f', 'center', true, W * 0.9);
}

function runRace(dt, A, B) {
  const r = race, me = r.me, steer = clamp(L.x * 1.25, -1, 1);
  if (A && !r.rs && r.t < 0.35 && !me.fin) { r.rs = true; if (r.t > -0.3) { me.mt = 1.3; setTimeout(() => onEvent.call(r, 'turbo', me), 0); } } // rocket start: A just as the lights go green
  const n = KART.fast > 1 ? KART.fast : 1, sdt = n > 1 ? 1 / 60 : dt;
  for (let i = 0; i < n && scr === 'race'; i++) stepRace(r, sdt, steer, L.a && r.t > 0.35, B && i === 0);
  r.cam = me; drawWorld(r, me.dist, me.x, dt); drawHud(dt);
  engine(me.v / MAXV, r.t > -4);
  if (r.mode === 'online') { if (r.result && (!me.fin || r.t > me.finT + 3)) endRace(); }
  else if (me.fin) { if (!r.overT) r.overT = r.t + 3; if (r.t > r.overT) { r.result = classify(r); endRace(); } }
}

loop(dt => {
  const t0 = performance.now(); clock += dt;
  const A = L.tapA(), B = L.tapB();
  ON.tick(dt);
  if (scr === 'race' && race) runRace(dt, A, B);
  else { runDemo(dt); menus(dt, A, B, L.dir(300)); }
  if (dt > 0.037 && KART.fast <= 1) { if (++KART.slow > 150 && KART.cap > 480) { KART.cap = Math.max(480, Math.round(Math.min(KART.cap, H) * 0.8)); KART.slow = 0; refit(); } } else if (KART.slow > 0) KART.slow -= 0.5;
  const ms = performance.now() - t0; KART.frames++; KART.ms += ms; if (ms > KART.worst) KART.worst = ms; if (dt > KART.gap) KART.gap = dt;
});
// A friend's ping opens the online lobby straight away, with the driver used last time
if (WITH) { flow = 'online'; ON.enter(); scr = 'lobby'; }
