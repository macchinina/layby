// Layby Grand Prix: menus, the race screen and its HUD, results, cup. Everything is on the car screen and is
// worked with tilt left/right, A (select) and B (back), because the phone shows only the wheel and two buttons.
'use strict';
let prefs = Object.assign({ ch: 0, diff: 0, opp: 4, trk: 0 }, L.load('kartprefs') || {});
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
  if (outline !== false) { ctx.lineJoin = 'round'; ctx.lineWidth = Math.max(2, size * 0.16); ctx.strokeStyle = 'rgba(6,9,22,0.9)'; ctx.strokeText(s, x, y, maxW); }
  ctx.fillStyle = col || '#fff'; ctx.fillText(s, x, y, maxW);
}
function txClean(s, x, y, size, col, align, maxW, weight) {
  ctx.font = `${weight || 700} ${size}px system-ui, sans-serif`; ctx.textAlign = align || 'center'; ctx.textBaseline = 'middle';
  ctx.fillStyle = col || '#fff'; ctx.fillText(s, x, y, maxW);
}
function wrap(s, x, y, maxW, size, col, align) {
  ctx.font = `700 ${size}px system-ui, sans-serif`; const words = String(s).split(' '); let line = '', n = 0;
  for (const w of words) {
    if (line && ctx.measureText(line + ' ' + w).width > maxW) { txClean(line, x, y + n * size * 1.3, size, col, align, maxW, 600); n++; line = w; }
    else line = line ? line + ' ' + w : w;
  }
  if (line) { txClean(line, x, y + n * size * 1.3, size, col, align, maxW, 600); n++; }
  return n;
}
function pnl(x, y, w, h, r, fill, stroke, lw) {
  ctx.beginPath(); ctx.roundRect(x, y, w, h, Math.max(0, r));
  if (fill) { ctx.fillStyle = fill; ctx.fill(); }
  if (stroke) { ctx.strokeStyle = stroke; ctx.lineWidth = lw || 2; ctx.stroke(); }
}
function glass(x, y, w, h, r, accent, selected) {
  const g = ctx.createLinearGradient(x, y, x, y + h);
  if (selected) { g.addColorStop(0, 'rgba(32,46,92,0.94)'); g.addColorStop(1, 'rgba(14,20,44,0.94)'); }
  else { g.addColorStop(0, 'rgba(18,25,50,0.88)'); g.addColorStop(1, 'rgba(10,14,30,0.88)'); }
  pnl(x, y, w, h, r, g, selected ? (accent || '#ffd23f') : 'rgba(255,255,255,0.16)', selected ? Math.max(3, H * 0.0065) : 1.5);
  // subtle top edge sheen
  ctx.save(); ctx.beginPath(); ctx.roundRect(x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1)); ctx.clip();
  ctx.fillStyle = selected ? 'rgba(255,255,255,0.1)' : 'rgba(255,255,255,0.05)';
  ctx.fillRect(x, y, w, Math.max(2, h * 0.08));
  if (selected && accent) { ctx.fillStyle = accent; ctx.fillRect(x, y, w, Math.max(3, H * 0.009)); }
  ctx.restore();
}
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
// Race commentary (5.2): short spoken lines in the app's language, recorded for Layby (tools/kart_voice).
const VLANG = ['en', 'it', 'es', 'fr', 'de', 'pl', 'tr', 'zh', 'ar'].indexOf(L.lang) >= 0 ? L.lang : 'en';
function line(id) { if (id) voice('kart/voice/' + VLANG + '/' + id + '.ogg'); }

function onEvent(ev, k, a) {
  const r = race; if (!r || this !== r) return; const me = k && k === r.me;
  if (ev === 'count') { beep(440, 160, 'square', 0.07); hud.lights = 4 - a; }
  else if (ev === 'go') { beep(880, 420, 'square', 0.08); hud.lights = 5; say(KT.go, '#39ff7a', '', 1.1); line('go'); }
  else if (!me) return;
  else if (ev === 'lap') { const id = r.track.id, nb = !bests[id] || a < bests[id]; if (nb) { bests[id] = a; L.save('kartbest', { t: bests }); }
    say(k.lapc === r.laps - 1 ? KT.finalLap : KT.lap + ' ' + (k.lapc + 1) + '/' + r.laps, '#ffd23f', (nb ? KT.newBest + '  ' : '') + fmt(a), 2.4);
    line(k.lapc === r.laps - 1 ? 'final' : nb ? 'best' : '');  beep(660, 100, 'triangle'); setTimeout(() => beep(880, 160, 'triangle'), 110); }
  else if (ev === 'fin') { const lt = k.laps[k.laps.length - 1], id = r.track.id; if (!bests[id] || lt < bests[id]) { bests[id] = lt; L.save('kartbest', { t: bests }); }
    say(KT.finish, '#ffd23f', '', 4); line(k.place === 1 ? 'win' : k.place <= 3 ? 'podium' : 'finish'); [523, 659, 784, 1047].forEach((f, i) => setTimeout(() => beep(f, 200, 'triangle', 0.08), i * 140)); L.rumble(200); }
  else if (ev === 'pick') sfx('coin', 0.6);
  else if (ev === 'got') sfx('pick');
  else if (ev === 'use') beep(a === 1 ? 300 : 520, 180, 'sawtooth', 0.05);
  else if (ev === 'turbo') { sfx('power', 0.8); J.shake(0.12); say(KT.turbo, '#ff9f1c', '', 0.7); }
  else if (ev === 'hit') { if (Math.random() < 0.5) line('hit'); sfx('boom', 0.8); J.shake(0.6); J.flash('#fff', 0.18); L.rumble(350); }
  else if (ev === 'pop') { beep(1500, 90, 'sine', 0.06); L.rumble(60); }
  else if (ev === 'bump') { sfx('thud', 0.7); J.shake(0.22); L.rumble(70); }
  else if (ev === 'wall') { sfx('thud', 0.5); J.shake(0.15); L.rumble(45); }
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
  // refined dark motorsport vignette overlay
  const vg = ctx.createRadialGradient(W / 2, H * 0.45, H * 0.15, W / 2, H * 0.5, W * 0.72);
  vg.addColorStop(0, 'rgba(8,13,30,0.52)'); vg.addColorStop(1, 'rgba(5,8,20,0.82)');
  ctx.fillStyle = vg; ctx.fillRect(0, 0, W, H);
}

// ---- menus
function menuPick(n, d) { if (d === 'l') { sel = (sel + n - 1) % n; beep(380, 30, 'square', 0.03); } if (d === 'r') { sel = (sel + 1) % n; beep(380, 30, 'square', 0.03); } }
function header(s) {
  const u = H / 100;
  tx(s.toUpperCase(), W / 2, u * 9.5, u * 7.2, '#ffffff');
  // checkered accent underline
  const bw = Math.min(W * 0.36, u * 34), sx = W / 2 - bw / 2, sw = u * 1.7;
  for (let x = 0; x < bw; x += sw) {
    ctx.fillStyle = ((x / sw) | 0) % 2 ? '#ffd23f' : '#e4372e';
    ctx.fillRect(sx + x, u * 14.8, Math.min(sw, bw - x), u * 0.75);
  }
}
function footer(s) {
  const u = H / 100;
  const g = ctx.createLinearGradient(0, H - u * 9.5, 0, H);
  g.addColorStop(0, 'rgba(6,10,24,0.72)'); g.addColorStop(1, 'rgba(4,7,18,0.92)');
  pnl(0, H - u * 9, W, u * 9, 0, g);
  ctx.fillStyle = 'rgba(255,255,255,0.12)'; ctx.fillRect(0, H - u * 9, W, 1.5);
  txClean(s || KT.hint, W / 2, H - u * 4.4, u * 3.8, '#dce8ff', 'center', W * 0.94, 700);
}
function card(x, y, w, h, on, col) {
  if (on) {
    ctx.save(); ctx.shadowColor = col || '#ffd23f'; ctx.shadowBlur = H * 0.025;
    glass(x - w / 2, y - h / 2, w, h, h * 0.075, col || '#ffd23f', true);
    ctx.restore();
  } else {
    glass(x - w / 2, y - h / 2, w, h, h * 0.075, null, false);
  }
}
function arrows(y) {
  const u = H / 100, p = Math.sin(clock * 5.5) * u * 0.8;
  pnl(u * 2.2 - p * 0.4, y - u * 5.5, u * 7.2, u * 11, u * 2.4, 'rgba(12,18,38,0.78)', 'rgba(255,210,63,0.55)', 2);
  pnl(W - u * 9.4 + p * 0.4, y - u * 5.5, u * 7.2, u * 11, u * 2.4, 'rgba(12,18,38,0.78)', 'rgba(255,210,63,0.55)', 2);
  tx('◀', u * 5.6 - p * 0.4, y + u * 0.2, u * 6.2, '#ffd23f', 'center', false);
  tx('▶', W - u * 5.6 + p * 0.4, y + u * 0.2, u * 6.2, '#ffd23f', 'center', false);
}
function trophy(x, y, s) {
  const g = ctx.createLinearGradient(x - s * 0.5, y - s * 0.6, x + s * 0.5, y + s * 0.5);
  g.addColorStop(0, '#fff29c'); g.addColorStop(0.5, '#ffd23f'); g.addColorStop(1, '#c98a18');
  ctx.strokeStyle = '#ffd23f'; ctx.lineWidth = s * 0.095;
  ctx.beginPath(); ctx.arc(x - s * 0.48, y - s * 0.28, s * 0.22, 1.4, 4.9); ctx.stroke();
  ctx.beginPath(); ctx.arc(x + s * 0.48, y - s * 0.28, s * 0.22, -1.75, 1.75); ctx.stroke();
  ctx.fillStyle = g;
  ctx.beginPath(); ctx.moveTo(x - s * 0.5, y - s * 0.6); ctx.lineTo(x + s * 0.5, y - s * 0.6);
  ctx.quadraticCurveTo(x + s * 0.5, y + s * 0.22, x, y + s * 0.26); ctx.quadraticCurveTo(x - s * 0.5, y + s * 0.22, x - s * 0.5, y - s * 0.6); ctx.fill();
  ctx.fillRect(x - s * 0.08, y + s * 0.22, s * 0.16, s * 0.24);
  pnl(x - s * 0.34, y + s * 0.42, s * 0.68, s * 0.16, s * 0.04, '#b87d14');
  ctx.fillStyle = 'rgba(255,255,255,0.48)'; ctx.fillRect(x - s * 0.32, y - s * 0.5, s * 0.11, s * 0.45);
}
function globe(x, y, s) {
  const gr = ctx.createRadialGradient(x - s * 0.15, y - s * 0.15, s * 0.05, x, y, s * 0.52);
  gr.addColorStop(0, 'rgba(95,242,255,0.35)'); gr.addColorStop(1, 'rgba(30,110,220,0.12)');
  ctx.fillStyle = gr; ctx.beginPath(); ctx.arc(x, y, s * 0.5, 0, 6.3); ctx.fill();
  ctx.strokeStyle = '#5ff2ff'; ctx.lineWidth = s * 0.065;
  ctx.beginPath(); ctx.arc(x, y, s * 0.5, 0, 6.3);
  ctx.moveTo(x - s * 0.5, y); ctx.lineTo(x + s * 0.5, y);
  ctx.moveTo(x + s * 0.22, y); ctx.ellipse(x, y, s * 0.22, s * 0.5, 0, 0, 6.3);
  ctx.moveTo(x - s * 0.43, y - s * 0.24); ctx.lineTo(x + s * 0.43, y - s * 0.24);
  ctx.moveTo(x - s * 0.43, y + s * 0.24); ctx.lineTo(x + s * 0.43, y + s * 0.24); ctx.stroke();
}
function statBar(label, v, x, y, w, col) {
  const u = H / 100;
  txClean(label, x, y, u * 3.5, '#cfe0ff', 'left', w * 0.46, 700);
  const bx = x + w * 0.48, bw = w * 0.52, gap = u * 0.9, segW = (bw - gap * 4) / 5;
  for (let i = 0; i < 5; i++) {
    const sx = bx + i * (segW + gap);
    pnl(sx, y - u * 1.45, segW, u * 2.9, u * 0.7, i < v ? (col || '#ffd23f') : 'rgba(255,255,255,0.12)');
    if (i < v) pnl(sx + 1, y - u * 1.35, segW - 2, u * 0.9, u * 0.4, 'rgba(255,255,255,0.32)');
  }
}

function menus(dt, A, B, d) {
  const u = H / 100, cx = W / 2;
  if (scr === 'main') {
    const hasCup = !!L.load('kartcup'), items = [['quick', KT.quick, KT.quickD, '#ff4d6d'], ['cup', KT.cup, hasCup ? KT.cupCont : KT.cupD, '#ffd23f'], ['online', KT.online, KT.onlineD, '#5ff2ff']];
    menuPick(3, d);
    // hero logo emblem
    const tg = ctx.createLinearGradient(0, u * 7, 0, u * 21);
    tg.addColorStop(0, '#fff7b8'); tg.addColorStop(0.5, '#ffd23f'); tg.addColorStop(1, '#f08a18');
    tx(KT.title, cx, u * 14.5, Math.min(u * 12.2, W * 0.072), tg, 'center', true, W * 0.92);
    // crisp motorsport checkered stripe
    const sw = Math.min(W * 0.62, u * 84), sx0 = cx - sw / 2, step = u * 2.4;
    for (let x = 0; x < sw; x += step) {
      ctx.fillStyle = ((x / step) | 0) % 2 ? '#f4f6fa' : '#e4372e';
      ctx.fillRect(sx0 + x, u * 22.8, Math.min(step, sw - x), u * 1.0);
    }
    const cw = Math.min(W * 0.285, u * 58), chh = u * 48, gap = cw * 1.08;
    items.forEach((it, i) => {
      const x = cx + (i - 1) * gap, y = u * 55, on = i === sel, s = on ? 1.04 : 0.95;
      card(x, y, cw * s, chh * s, on, it[3]);
      // pedestal glow under icon
      ctx.fillStyle = on ? 'rgba(255,210,63,0.14)' : 'rgba(255,255,255,0.04)';
      ctx.beginPath(); ctx.ellipse(x, y - u * 2.5, cw * 0.34, u * 4.5, 0, 0, 6.3); ctx.fill();
      if (i === 0) kartImg(prefs.ch, x, y + u * 1, u * 23 * s, on ? 2 + Math.round(Math.sin(clock * 3)) : 2);
      if (i === 1) trophy(x, y - u * 9.5, u * 16.5 * s);
      if (i === 2) globe(x, y - u * 9.5, u * 16.5 * s);
      tx(it[1], x, y + u * 7.5, u * 5.8, on ? '#ffd23f' : '#ffffff', 'center', true, cw * 0.88);
      wrap(it[2], x, y + u * 14.5, cw * 0.84, u * 3.1, '#c8d9f8');
    });
    footer();
    if (A) { flow = items[sel][0]; if (flow === 'cup' && hasCup) go('cupmenu'); else go('char', prefs.ch); }
  }
  else if (scr === 'char') {
    menuPick(8, d); header(KT.pickChar); const c = CHARS[sel];
    const acc = c.c1 === '#22242c' || c.c1 === '#f4f4f4' ? c.c2 : c.c1;
    const pw = Math.min(W * 0.86, u * 148), px = cx - pw / 2;
    glass(px, u * 19, pw, u * 45.5, u * 3, acc, true);
    // portrait medallion
    ctx.fillStyle = 'rgba(255,255,255,0.08)'; ctx.beginPath(); ctx.arc(px + pw * 0.16, u * 42, u * 16.5, 0, 6.3); ctx.fill();
    ctx.strokeStyle = acc; ctx.lineWidth = u * 0.6; ctx.stroke();
    face(sel, px + pw * 0.16, u * 44, u * 32);
    // showroom pedestal + turning kart
    ctx.fillStyle = 'rgba(0,0,0,0.38)'; ctx.beginPath(); ctx.ellipse(px + pw * 0.42, u * 57, u * 14, u * 3.2, 0, 0, 6.3); ctx.fill();
    kartImg(sel, px + pw * 0.42, u * 59.5, u * 30, 2 + Math.round(Math.sin(clock * 2.5) * 1.4));
    // name & stats
    tx(c.name, px + pw * 0.59, u * 27.5, u * 6.6, '#fff', 'left', true, pw * 0.38);
    statBar(KT.speed, c.sp, px + pw * 0.59, u * 37.5, pw * 0.37, '#ff5c72');
    statBar(KT.accel, c.ac, px + pw * 0.59, u * 45.5, pw * 0.37, '#ffd23f');
    statBar(KT.handling, c.hd, px + pw * 0.59, u * 53.5, pw * 0.37, '#39ff9e');
    // driver roster strip
    const ts = Math.min((W * 0.9) / 8.8, u * 18);
    for (let i = 0; i < 8; i++) {
      const x = cx + (i - 3.5) * ts * 1.07, on = i === sel;
      const ca = CHARS[i].c1 === '#22242c' || CHARS[i].c1 === '#f4f4f4' ? CHARS[i].c2 : CHARS[i].c1;
      card(x, u * 78.5, ts * (on ? 1.06 : 0.93), ts * (on ? 1.06 : 0.93), on, ca);
      face(i, x, u * 79, ts * (on ? 0.92 : 0.78));
    }
    footer();
    if (A) { prefs.ch = sel; savePrefs(); if (flow === 'quick') go('track', prefs.trk); else if (flow === 'cup') go('diff', prefs.diff); else { ON.enter(); go('lobby'); } }
    if (B) go('main', ['quick', 'cup', 'online'].indexOf(flow));
  }
  else if (scr === 'track') {
    menuPick(TRACKS.length, d); header(KT.pickTrack);
    const tr = getTrack(sel), pw = Math.min(W * 0.78, u * 144), px = cx - pw / 2;
    glass(px, u * 20, pw, u * 56, u * 3, '#ffd23f', true);
    // blueprint sub-panel for circuit map
    pnl(px + u * 3, u * 24, pw * 0.45, u * 48, u * 2.2, 'rgba(7,12,28,0.68)', 'rgba(95,242,255,0.22)', 1.5);
    drawShape(tr, px + u * 3 + pw * 0.225, u * 48, pw * 0.38, u * 38, u * 1.1, '#f4f8ff', demo && demoTrk === sel ? Math.floor((((demo.cam.dist % tr.len) + tr.len) % tr.len) / SEG) : null);
    const ix = px + pw * 0.52, iw = pw * 0.44;
    tx(tr.name, ix, u * 29.5, u * 6.8, '#ffd23f', 'left', true, iw);
    wrap(KT['trk_' + tr.id], ix, u * 38.5, iw, u * 3.5, '#e2ecff', 'left');
    pnl(ix, u * 54, iw, u * 7.5, u * 1.8, 'rgba(255,255,255,0.07)');
    txClean(kf(KT.laps, LAPS) + '   ·   ' + (tr.len / 1000 * 0.012).toFixed(1) + ' km', ix + u * 2.5, u * 57.8, u * 3.4, '#d8e6ff', 'left', iw - u * 4, 700);
    pnl(ix, u * 63.5, iw, u * 8, u * 1.8, bests[tr.id] ? 'rgba(57,255,122,0.14)' : 'rgba(255,255,255,0.05)', bests[tr.id] ? 'rgba(57,255,122,0.4)' : null, 1.5);
    txClean('★  ' + KT.bestLap + ': ' + (bests[tr.id] ? fmt(bests[tr.id]) : KT.noBest), ix + u * 2.5, u * 67.5, u * 3.6, bests[tr.id] ? '#39ff7a' : '#9aa6c0', 'left', iw - u * 4, 700);
    for (let i = 0; i < TRACKS.length; i++) {
      const on = i === sel;
      pnl(cx + (i - (TRACKS.length - 1) / 2) * u * 4.5 - (on ? u * 1.8 : u * 0.9), u * 81, on ? u * 3.6 : u * 1.8, u * 1.8, u * 0.9, on ? '#ffd23f' : 'rgba(255,255,255,0.3)');
    }
    arrows(u * 48); footer();
    if (A) { prefs.trk = sel; savePrefs(); go('diff', prefs.diff); } if (B) go('char', prefs.ch);
  }
  else if (scr === 'diff' || scr === 'opp') {
    const isD = scr === 'diff', opts = isD ? [KT.easy, KT.normal, KT.hard] : ['3', '4', '5', '6', '7'], n = opts.length;
    menuPick(n, d); header(isD ? KT.pickDiff : KT.pickOpp);
    const pw = Math.min((W * 0.86) / n, u * (isD ? 46 : 26));
    opts.forEach((o, i) => {
      const x = cx + (i - (n - 1) / 2) * pw * 1.09, on = i === sel;
      const col = isD ? ['#39ff7a', '#ffd23f', '#ff4d6d'][i] : '#ffd23f';
      card(x, u * 50, pw * (on ? 1.05 : 0.95), u * (on ? 34 : 29), on, col);
      tx(o, x, u * (isD ? 46.5 : 50), u * (isD ? 6.2 : 12), on ? '#fff' : '#b8c6e0', 'center', true, pw * 0.86);
      if (isD) for (let q = 0; q <= i; q++) pnl(x + (q - i / 2) * u * 4.2 - u * 1.4, u * 57, u * 2.8, u * 2.8, u * 1.4, col);
    });
    footer();
    if (A) { if (isD) { prefs.diff = sel; savePrefs(); if (flow === 'cup') { newCup(); cupFresh = false; go('cuptable'); } else go('opp', prefs.opp - 3); } else { prefs.opp = sel + 3; savePrefs(); startQuick(); } }
    if (B) { if (isD) { if (flow === 'cup') go('char', prefs.ch); else go('track', prefs.trk); } else go('diff', prefs.diff); }
  }
  else if (scr === 'cupmenu') {
    menuPick(2, d); header(KT.cup); const sv = L.load('kartcup'), cw = Math.min(W * 0.36, u * 68);
    [[KT.cupCont, sv ? kf(KT.cupRace, Math.min(4, sv.i + 1)) : ''], [KT.cupNew, KT.cupD]].forEach((it, i) => {
      const x = cx + (i - 0.5) * cw * 1.1, on = i === sel;
      card(x, u * 51, cw * (on ? 1.04 : 0.96), u * 42, on, '#ffd23f');
      trophy(x, u * 42.5, u * 14);
      tx(it[0], x, u * 59, u * 5.6, on ? '#ffd23f' : '#fff', 'center', true, cw * 0.88);
      txClean(it[1], x, u * 66.5, u * 3.4, '#cfe0ff', 'center', cw * 0.88, 600);
    });
    footer();
    if (A) { if (sel === 0 && sv) { cup = sv; cupFresh = false; go('cuptable'); } else { flow = 'cup'; go('char', prefs.ch); } } if (B) go('main', 1);
  }
  else if (scr === 'cuptable') {
    const done = cup.i >= 4, tb = cupTable(), myP = tb.findIndex(q => q.me) + 1;
    header(done ? (myP === 1 ? KT.cupWon : kf(KT.cupEnd, myP)) : KT.standings);
    const pw = Math.min(W * 0.46, u * 88), px = done ? cx - pw / 2 : cx - Math.min(W * 0.46, u * 90);
    glass(px, u * 19, pw, u * 69, u * 3, null, false);
    tb.forEach((q, i) => {
      const y = u * 24 + i * u * 8.1;
      if (q.me) pnl(px + u * 1.2, y - u * 3.6, pw - u * 2.4, u * 7.2, u * 1.8, 'rgba(255,210,63,0.22)', 'rgba(255,210,63,0.55)', 1.5);
      else if (i % 2 === 0) pnl(px + u * 1.2, y - u * 3.6, pw - u * 2.4, u * 7.2, u * 1.8, 'rgba(255,255,255,0.035)');
      tx(String(i + 1), px + u * 5, y, u * 4.8, i === 0 ? '#ffd23f' : i === 1 ? '#e2e8f0' : i === 2 ? '#e59a5c' : '#9eb0d1');
      face(q.ch, px + u * 12, y, u * 7.2);
      txClean(q.name, px + u * 18, y, u * 4.2, q.me ? '#ffd23f' : '#fff', 'left', pw - u * 40, q.me ? 800 : 600);
      txClean(q.p + ' ' + KT.pts, px + pw - u * 3.5, y, u * 4.4, '#fff', 'right', u * 20, 800);
    });
    if (!done) {
      const tr = getTrack(CUP_TRACKS[cup.i]), x0 = cx + u * 3, w2 = Math.min(W * 0.44, u * 86); demoWant = CUP_TRACKS[cup.i];
      glass(x0, u * 19, w2, u * 69, u * 3, '#ffd23f', true);
      txClean(kf(KT.cupRace, cup.i + 1).toUpperCase(), x0 + w2 / 2, u * 26.5, u * 3.8, '#5ff2ff', 'center', w2 * 0.9, 800);
      tx(tr.name, x0 + w2 / 2, u * 34, u * 6.2, '#ffd23f', 'center', true, w2 * 0.9);
      drawShape(tr, x0 + w2 / 2, u * 60, w2 * 0.78, u * 34, u * 1, '#f2f6ff');
    } else if (myP <= 3) trophy(px + pw + u * 16, u * 50, u * 22);
    footer(done ? KT.toMenu : KT.cupNext);
    if (done) { if (A || B) { L.clear('kartcup'); cup = null; toMain(); } }
    else { if (A) startCupRace(); if (B) { toMain(); sel = 1; } }
  }
  else if (scr === 'lobby' || scr === 'room') online(A, B, d);
  else if (scr === 'results') showResults(A, B);
  if (ON.toastT > 0 && ON.toast) {
    ctx.font = `800 ${u * 4}px system-ui, sans-serif`; const w = Math.min(W * 0.9, ctx.measureText(ON.toast).width + u * 8);
    pnl(cx - w / 2, u * 1.5, w, u * 7.6, u * 3.8, 'rgba(255,210,63,0.96)');
    txClean(ON.toast, cx, u * 5.4, u * 4, '#141826', 'center', w - u * 4, 800);
  }
}

function online(A, B, d) {
  const u = H / 100, cx = W / 2;
  if (ON.inv && ON.state === 'lobby') {
    header(KT.lobby); const pw = Math.min(W * 0.8, u * 128);
    glass(cx - pw / 2, u * 28, pw, u * 38, u * 4, '#ffd23f', true);
    tx(kf(KT.invited, ON.inv.fromName), cx, u * 42, u * 5.8, '#fff', 'center', true, pw * 0.9);
    txClean(KT.accept + '      ·      ' + KT.decline, cx, u * 56, u * 4.6, '#ffd23f', 'center', pw * 0.9, 800);
    if (A) ON.accept(true); else if (B) ON.accept(false); return;
  }
  if (ON.state === 'lobby') {
    scr = 'lobby'; const items = [{ t: 'host' }];
    for (const p of ON.players) if (p.status === 'host' && p.room && p.n < 4) items.push({ t: 'join', p });
    for (const p of ON.players) if (p.status === 'free') items.push({ t: 'inv', p });
    const busy = ON.players.filter(p => p.status === 'busy' || (p.status === 'host' && p.n >= 4)).length;
    if (sel >= items.length) sel = items.length - 1; menuPick(items.length, d); header(KT.lobby);
    const cw = Math.min(W * 0.27, u * 54), vis = Math.max(1, Math.floor(W / (cw * 1.08))), first = Math.max(0, Math.min(items.length - vis, sel - (vis >> 1))), nshow = Math.min(vis, items.length);
    for (let q = 0; q < nshow; q++) {
      const i = first + q, it = items[i], x = cx + (q - (nshow - 1) / 2) * cw * 1.08, on = i === sel;
      card(x, u * 47, cw * (on ? 1.04 : 0.95), u * 42, on, it.t === 'host' ? '#39ff7a' : '#ffd23f');
      if (it.t === 'host') {
        pnl(x - u * 7, u * 30, u * 14, u * 14, u * 7, 'rgba(57,255,122,0.18)', '#39ff7a', 2.5);
        tx('+', x, u * 37.3, u * 11, '#39ff7a', 'center', false);
        tx(KT.hostRace, x, u * 52, u * 5, on ? '#fff' : '#cfe3ff', 'center', true, cw * 0.88);
        wrap(KT.hostD, x, u * 59, cw * 0.84, u * 3.1, '#c8d9f8');
      } else {
        pnl(x - u * 7, u * 30, u * 14, u * 14, u * 7, it.t === 'join' ? '#ffd23f' : '#5ff2ff');
        txClean(it.p.name.slice(0, 1).toUpperCase(), x, u * 37.2, u * 8.5, '#141826', 'center', u * 12, 900);
        tx(kf(it.t === 'join' ? KT.joinRace : KT.invite, it.p.name), x, u * 52.5, u * 4.5, on ? '#fff' : '#cfe3ff', 'center', true, cw * 0.88);
        if (it.t === 'join') txClean(kf(KT.seats, it.p.n), x, u * 60, u * 3.4, '#ffd23f', 'center', cw * 0.88, 700);
      }
    }
    if (items.length === 1) wrap(KT.nobody, cx, u * 75, W * 0.78, u * 3.5, '#cfe3ff');
    else if (busy) txClean(busy + ' × ' + KT.racing, cx, u * 77, u * 3.5, '#9aa6c0', 'center', W * 0.8, 700);
    if (!NET.open) txClean(KT.offline, cx, u * 84, u * 3.5, '#ff8c8c', 'center', W * 0.8, 700);
    footer();
    if (A) { const it = items[sel]; if (it.t === 'host') ON.open(); else if (it.t === 'join') ON.join(it.p.room); else ON.open(it.p); beep(520, 50, 'triangle', 0.04); }
    if (B) { ON.leave(); toMain(); sel = 2; }
    return;
  }
  scr = 'room'; header(KT.room); const host = ON.host(), tr = getTrack(ON.trk);
  if (ON.state === 'joining') { tx(KT.connecting, cx, u * 50, u * 6, '#cfe3ff'); footer(KT.leaveB); if (B) { ON.leaveRoom(); scr = 'lobby'; } return; }
  const sw = Math.min(W * 0.135, u * 30), lx = Math.max(u * 3, cx - sw * 4.4 - u * 2);
  for (let i = 0; i < 4; i++) {
    const r = ON.roster[i], x = lx + sw * 0.55 + i * sw * 1.08;
    card(x, u * 45, sw, u * 44, !!r && r.id === ME.id, '#ffd23f');
    if (r) {
      face(r.ch, x, u * 41, sw * 0.8);
      tx(r.name, x, u * 58, u * 3.6, '#fff', 'center', true, sw * 0.88);
      if (i === 0) txClean(KT.hostTag || 'HOST', x, u * 63.5, u * 2.8, '#39ff7a', 'center', sw * 0.88, 800);
    } else {
      tx('?', x, u * 41, u * 11, 'rgba(255,255,255,0.2)', 'center', false);
      txClean(KT.empty, x, u * 58, u * 3.1, '#9aa6c0', 'center', sw * 0.88, 700);
      txClean('+ ' + KT.cpu, x, u * 63.5, u * 2.6, '#7f8ca8', 'center', sw * 0.88, 600);
    }
  }
  const tx0 = lx + sw * 4.4, tw = W - tx0 - u * 3;
  glass(tx0, u * 23, tw, u * 44, u * 3, host ? '#ffd23f' : null, host);
  tx(tr.name, tx0 + tw / 2, u * 29, u * 5, '#ffd23f', 'center', true, tw * 0.9);
  drawShape(tr, tx0 + tw / 2, u * 48, tw * 0.78, u * 25, u * 0.9, '#f2f6ff');
  if (host) txClean(KT.trackLR, tx0 + tw / 2, u * 63.5, u * 3.1, '#cfe3ff', 'center', tw * 0.9, 700);
  let line = host ? (ON.auto > 0 ? kf(KT.starting, Math.ceil(ON.auto)) : ON.out ? kf(KT.waiting, ON.out.name) : ON.roster.length > 1 ? KT.startA : KT.needTwo) : kf(KT.waitHost, ON.roster[0] ? ON.roster[0].name : '…');
  tx(line, cx, u * 78.5, u * 4.8, host && ON.roster.length > 1 ? '#39ff7a' : '#cfe3ff', 'center', true, W * 0.94);
  footer((host ? KT.startA + '  ·  ' + KT.trackLR + '  ·  ' : '') + KT.leaveB);
  if (host) { if (d === 'l' || d === 'r') { ON.trk = (ON.trk + (d === 'r' ? 1 : TRACKS.length - 1)) % TRACKS.length; prefs.trk = ON.trk; savePrefs(); ON.sendRoster(); beep(380, 30, 'square', 0.03); } if (A) ON.start(); }
  if (B) { ON.leaveRoom(); scr = 'lobby'; sel = 0; }
}

function showResults(A, B) {
  const u = H / 100, cx = W / 2, R = results;
  // subtle celebratory confetti & spotlight beams
  ctx.save();
  for (let i = 0; i < 3; i++) {
    const bx0 = W * (0.14 + i * 0.15) + Math.sin(clock * 0.8 + i) * u * 5;
    const sg = ctx.createLinearGradient(bx0, 0, bx0, H * 0.9);
    sg.addColorStop(0, ['rgba(255,210,63,0.14)', 'rgba(95,242,255,0.12)', 'rgba(255,77,109,0.12)'][i]);
    sg.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = sg; ctx.beginPath(); ctx.moveTo(bx0 - u * 4, 0); ctx.lineTo(bx0 + u * 4, 0); ctx.lineTo(bx0 + u * 22, H * 0.9); ctx.lineTo(bx0 - u * 22, H * 0.9); ctx.fill();
  }
  const confC = ['#ffd23f', '#ff4d6d', '#39ff7a', '#5ff2ff', '#ffffff'];
  for (let i = 0; i < 28; i++) {
    const px = ((i * 173 + clock * (24 + (i % 5) * 9)) % (W + 40)) - 20;
    const py = ((i * 97 + clock * (55 + (i % 4) * 18)) % (H * 0.86));
    ctx.fillStyle = confC[i % confC.length]; ctx.globalAlpha = 0.6;
    ctx.save(); ctx.translate(px, py); ctx.rotate(clock * 2.5 + i); ctx.fillRect(-u * 0.7, -u * 0.35, u * 1.4, u * 0.7); ctx.restore();
  }
  ctx.restore();

  header((race ? race.track.name : KT.results) + '  ·  ' + KT.results);

  // left side: metallic 3D podium
  const leftW = Math.min(W * 0.45, u * 84), bx = Math.max(u * 28, cx - W * 0.23);
  const bw = Math.min(leftW * 0.31, u * 24), hs = [u * 21, u * 29, u * 15], ord = [1, 0, 2];
  const pCols = [['#e2e8f0', '#94a3b8', '#64748b'], ['#fff099', '#ffd23f', '#c98a18'], ['#f2b583', '#d48244', '#8f4d1e']];
  ord.forEach((p, q) => {
    const r = R[p]; if (!r) return;
    const x = bx + (q - 1) * bw * 1.08, top = u * 85 - hs[q];
    const g = ctx.createLinearGradient(x - bw / 2, top, x + bw / 2, top + hs[q]);
    g.addColorStop(0, pCols[q][0]); g.addColorStop(0.45, pCols[q][1]); g.addColorStop(1, pCols[q][2]);
    pnl(x - bw / 2, top, bw, hs[q], u * 1.6, g, 'rgba(255,255,255,0.45)', 2);
    pnl(x - bw / 2 + u * 0.8, top + u * 0.8, bw - u * 1.6, u * 1.4, u * 0.7, 'rgba(255,255,255,0.4)');
    tx(String(p + 1), x, top + hs[q] * 0.54, u * 8.5, 'rgba(18,22,36,0.82)', 'center', false);
    const kw = Math.min(bw * 0.92, u * 21);
    kartImg(r.ch, x, top + u * 1.2, kw, 2);
    // crisp name pill above driver head (never overlapping header)
    const ny = Math.max(u * 21, top - kw * 0.92 - u * 3.2);
    pnl(x - bw * 0.56, ny - u * 2.3, bw * 1.12, u * 4.6, u * 1.6, r.me ? 'rgba(255,210,63,0.92)' : 'rgba(12,18,38,0.85)', r.me ? '#fff' : 'rgba(255,255,255,0.2)', 1.5);
    txClean(r.name, x, ny, u * 3.1, r.me ? '#141826' : '#ffffff', 'center', bw * 1.02, 800);
  });

  // right side: timing tower
  const lw = Math.min(W * 0.44, u * 88), lx = Math.min(W - lw - u * 3, cx + u * 5);
  const rh = Math.min(u * 7.8, u * 62 / Math.max(1, R.length)), th = rh * R.length + u * 4;
  glass(lx, u * 20, lw, th, u * 3, '#ffd23f', false);
  R.forEach((r, i) => {
    const y = u * 22 + rh * (i + 0.5);
    if (r.me) pnl(lx + u * 1.2, y - rh * 0.44, lw - u * 2.4, rh * 0.88, u * 1.8, 'rgba(255,210,63,0.24)', 'rgba(255,210,63,0.65)', 1.5);
    else if (i % 2 === 0) pnl(lx + u * 1.2, y - rh * 0.44, lw - u * 2.4, rh * 0.88, u * 1.8, 'rgba(255,255,255,0.035)');
    const pCol = i === 0 ? '#ffd23f' : i === 1 ? '#e2e8f0' : i === 2 ? '#e59a5c' : '#96a8c8';
    tx(String(i + 1), lx + u * 4.6, y, rh * 0.56, pCol);
    face(r.ch, lx + u * 11, y, rh * 0.92);
    txClean(r.name + (r.human && !r.me ? ' ●' : ''), lx + u * 16.5, y, rh * 0.48, r.me ? '#ffd23f' : '#ffffff', 'left', lw - u * 44, r.me ? 800 : 600);
    if (r.pts) txClean('+' + r.pts, lx + lw - u * 21, y, rh * 0.46, '#39ff7a', 'right', u * 12, 800);
    txClean(i === 0 ? fmt(r.t) : '+' + Math.max(0, r.t - R[0].t).toFixed(1) + 's', lx + lw - u * 3, y, rh * 0.46, r.fin ? '#dce8ff' : '#8d9cb8', 'right', u * 18, 700);
  });

  const mode = race ? race.mode : 'quick'; footer(mode === 'quick' ? KT.again : KT.next);
  if (mode === 'quick') { if (A) startQuick(); else if (B) toMain(); }
  else if (mode === 'cup') { if (A || B) go('cuptable'); }
  else if (A || B) { ON.backToRoom(); race = null; scr = 'room'; }
}

// ---- the race screen
function drawHud(dt) {
  const r = race, me = r.me, u = H / 100, n = r.karts.length;

  // 1. Top-left Motorsport Telemetry Cluster (Position, Lap, Timer, Best Lap)
  const tlW = u * 48, tlH = u * 20.5;
  glass(u * 2.2, u * 2.2, tlW, tlH, u * 2.6, null, false);
  const posCol = me.place === 1 ? '#ffd23f' : me.place === 2 ? '#e2e8f0' : me.place === 3 ? '#e59a5c' : '#ffffff';
  // left accent stripe
  pnl(u * 2.2, u * 2.2, u * 1.2, tlH, u * 0.6, posCol);
  tx(String(me.place), u * 10.8, u * 12.6, u * 15.5, posCol);
  txClean('/' + n, u * 17.5, u * 16.5, u * 4.4, '#b8cae8', 'left', u * 8, 800);
  // vertical divider
  ctx.fillStyle = 'rgba(255,255,255,0.14)'; ctx.fillRect(u * 24.5, u * 4.6, 1.5, tlH - u * 4.8);
  // lap badge + times
  pnl(u * 27, u * 4.2, u * 20.5, u * 4.8, u * 1.4, 'rgba(255,210,63,0.18)', 'rgba(255,210,63,0.45)', 1.2);
  txClean(KT.lap + '  ' + Math.min(r.laps, me.lapc + 1) + ' / ' + r.laps, u * 37.2, u * 6.7, u * 3.4, '#ffd23f', 'center', u * 19, 800);
  txClean(fmt(me.fin ? me.finT : Math.max(0, r.t)), u * 27.5, u * 13.2, u * 4.4, '#ffffff', 'left', u * 21, 800);
  txClean('★ ' + (bests[r.track.id] ? fmt(bests[r.track.id]) : '-:--.--'), u * 27.5, u * 18.6, u * 3.3, '#39ff7a', 'left', u * 21, 700);

  // 2. Top-right Minimap
  drawMini(r, W - RV.mm.w - u * 2.2, u * 2.2);

  // 3. Bottom-left Item Pod
  const bs = u * 19.5, bx = u * 2.6, by = H - bs - u * 2.6;
  const hasIt = !!me.item && me.roul <= 0;
  glass(bx, by, bs, bs, u * 3.2, hasIt ? '#ffd23f' : (me.roul > 0 ? '#5ff2ff' : null), hasIt || me.roul > 0);
  const ic = me.roul > 0 ? 1 + (Math.floor(clock * 14) % 4) : me.item;
  if (ic) ctx.drawImage(ART.icon[ic], bx + bs * 0.14, by + bs * 0.08, bs * 0.72, bs * 0.72);
  else txClean(KT.itemSlot || 'ITEM', bx + bs / 2, by + bs / 2, u * 3.1, 'rgba(255,255,255,0.22)', 'center', bs * 0.8, 800);
  if (hasIt) {
    pnl(bx + bs - u * 3.8, by - u * 2.6, u * 7.2, u * 7.2, u * 3.6, '#ffd23f', '#141826', 2);
    txClean('B', bx + bs - u * 0.2, by + u * 1.1, u * 4.4, '#141826', 'center', u * 6, 900);
    pnl(bx + u * 1.2, by + bs - u * 4.6, bs - u * 2.4, u * 3.8, u * 1.2, 'rgba(8,12,26,0.85)');
    txClean(KT['it' + me.item], bx + bs / 2, by + bs - u * 2.6, u * 2.6, '#ffd23f', 'center', bs - u * 3, 800);
  }

  // 4. Bottom-right Speedometer Arc Gauge + Drift & Slipstream
  const spRatio = Math.min(1.15, me.v / MAXV), kmh = Math.round(me.v / MAXV * 172);
  const boostOn = me.boost > 0 || me.mt > 0;
  const gR = u * 12.2, gx = W - u * 15.5, gy = H - u * 11.2;
  // sleek frosted semicircular pod
  glass(W - u * 30, H - u * 22.8, u * 27.6, u * 20.2, u * 3, boostOn ? '#ff9f1c' : null, boostOn);
  // arc track & active sweep
  const a0 = Math.PI * 0.85, a1 = Math.PI * 2.15, span = a1 - a0;
  ctx.lineCap = 'round';
  ctx.strokeStyle = 'rgba(255,255,255,0.14)'; ctx.lineWidth = u * 2.1;
  ctx.beginPath(); ctx.arc(gx, gy, gR * 0.82, a0, a1); ctx.stroke();
  const ag = ctx.createLinearGradient(gx - gR, gy, gx + gR, gy);
  ag.addColorStop(0, '#38bdf8'); ag.addColorStop(0.65, '#ffd23f'); ag.addColorStop(1, '#ff4d4d');
  ctx.strokeStyle = boostOn ? '#ff9f1c' : ag; ctx.lineWidth = u * 2.1;
  ctx.beginPath(); ctx.arc(gx, gy, gR * 0.82, a0, a0 + span * Math.min(1, spRatio)); ctx.stroke();
  tx(String(kmh), gx, gy - u * 0.6, u * 9.2, boostOn ? '#ff9f1c' : '#ffffff', 'center', false);
  txClean(KT.kmh.toUpperCase(), gx, gy + u * 5.6, u * 2.7, '#9fb6db', 'center', u * 14, 800);

  // slipstream badge above speed pod
  let badgeY = H - u * 26.8;
  if (me.draft) {
    pnl(W - u * 30, badgeY - u * 2.6, u * 27.6, u * 5.2, u * 1.8, 'rgba(14,45,78,0.88)', '#5ff2ff', 2);
    txClean('⚡ ' + KT.draft, W - u * 16.2, badgeY, u * 3.1, '#5ff2ff', 'center', u * 25, 800);
    badgeY -= u * 6.4;
  }
  // drift charge meter above speed pod
  if (me.drift > 0.1) {
    const f = Math.min(1, me.drift / 0.6);
    pnl(W - u * 30, badgeY - u * 1.8, u * 27.6, u * 3.4, u * 1.7, 'rgba(8,12,28,0.82)', 'rgba(255,255,255,0.2)', 1.2);
    pnl(W - u * 29.6, badgeY - u * 1.4, u * 26.8 * f, u * 2.6, u * 1.3, f >= 1 ? '#ff7b14' : '#ffe14a');
  }

  // speed lines during turbo boost
  if (boostOn && RV.meW) {
    ctx.strokeStyle = 'rgba(255,255,255,0.42)'; ctx.lineWidth = u * 0.45; ctx.beginPath();
    for (let i = 0; i < 12; i++) {
      const a = Math.random() * 6.28, r1 = H * (0.44 + Math.random() * 0.2), r2 = r1 + H * 0.16;
      ctx.moveTo(W / 2 + Math.cos(a) * r1 * 1.6, H * 0.5 + Math.sin(a) * r1);
      ctx.lineTo(W / 2 + Math.cos(a) * r2 * 1.6, H * 0.5 + Math.sin(a) * r2);
    }
    ctx.stroke();
  }

  // 5. Overhead Motorsport Start Lights Gantry (r.t < 1.2)
  if (r.t < 1.2) {
    const on = r.t >= 0 ? 0 : Math.min(3, Math.floor(r.t + 4));
    const goNow = r.t >= 0;
    const lw = u * 48, lh = u * 17.5, gx0 = W / 2 - lw / 2, gy0 = u * 4.2;
    // gantry support struts from top edge
    ctx.fillStyle = '#252a38';
    ctx.fillRect(gx0 + u * 6, 0, u * 2.4, gy0 + u * 1);
    ctx.fillRect(gx0 + lw - u * 8.4, 0, u * 2.4, gy0 + u * 1);
    // metallic housing
    const hg = ctx.createLinearGradient(0, gy0, 0, gy0 + lh);
    hg.addColorStop(0, '#2a3040'); hg.addColorStop(0.5, '#171b26'); hg.addColorStop(1, '#0d1018');
    pnl(gx0, gy0, lw, lh, u * 3.4, hg, goNow ? '#39ff7a' : 'rgba(255,255,255,0.24)', goNow ? 3 : 2);
    for (let i = 0; i < 3; i++) {
      const lx = W / 2 + (i - 1) * u * 14, ly = gy0 + lh * 0.52, lr = u * 5.2;
      // dark metallic bezel & hood
      ctx.fillStyle = '#090b10'; ctx.beginPath(); ctx.arc(lx, ly, lr * 1.15, 0, 6.3); ctx.fill();
      ctx.strokeStyle = '#485168'; ctx.lineWidth = u * 0.55; ctx.stroke();
      const lit = goNow || i < on;
      if (lit) {
        const bc = goNow ? '#39ff7a' : '#ff2e3b';
        const gl = ctx.createRadialGradient(lx, ly, lr * 0.1, lx, ly, lr * 2.1);
        gl.addColorStop(0, goNow ? 'rgba(130,255,170,0.8)' : 'rgba(255,80,90,0.8)');
        gl.addColorStop(0.45, goNow ? 'rgba(57,255,122,0.3)' : 'rgba(255,46,59,0.3)');
        gl.addColorStop(1, 'rgba(0,0,0,0)');
        ctx.fillStyle = gl; ctx.beginPath(); ctx.arc(lx, ly, lr * 2.1, 0, 6.3); ctx.fill();
        ctx.fillStyle = bc; ctx.beginPath(); ctx.arc(lx, ly, lr, 0, 6.3); ctx.fill();
        ctx.fillStyle = 'rgba(255,255,255,0.65)'; ctx.beginPath(); ctx.ellipse(lx - lr * 0.25, ly - lr * 0.28, lr * 0.34, lr * 0.2, -0.5, 0, 6.3); ctx.fill();
      } else {
        ctx.fillStyle = '#24161b'; ctx.beginPath(); ctx.arc(lx, ly, lr, 0, 6.3); ctx.fill();
        ctx.fillStyle = 'rgba(255,255,255,0.08)'; ctx.beginPath(); ctx.ellipse(lx - lr * 0.22, ly - lr * 0.26, lr * 0.3, lr * 0.16, -0.5, 0, 6.3); ctx.fill();
      }
    }
    if (r.t < 0) {
      const pw = Math.min(W * 0.68, u * 108);
      // At the bottom, between the item and speed badges, clear of the start gantry and its checkered banner.
      const hy = H - u * 15.5;
      glass(W / 2 - pw / 2, hy, pw, u * 10.4, u * 2.6, null, false);
      txClean(KT.howTo, W / 2, hy + u * 3.6, u * 3.1, '#ffffff', 'center', pw * 0.94, 700);
      txClean(KT.startTip, W / 2, hy + u * 8.0, u * 2.8, '#ffd23f', 'center', pw * 0.94, 800);
    }
  }

  // 6. Center Broadcast Event Banner (GO!, LAP, FINAL LAP, TURBO!, FINISH!)
  if (hud.t > 0) {
    hud.t -= dt;
    const y = u * 34;
    if (hud.msg) {
      const bw = Math.min(W * 0.62, u * 84), bh = hud.sub ? u * 17.5 : u * 12.5;
      glass(W / 2 - bw / 2, y - u * 6.2, bw, bh, u * 2.8, hud.col, true);
      tx(hud.msg, W / 2, y + u * 0.2, u * 8.6, hud.col, 'center', true, bw * 0.92);
      if (hud.sub) txClean(hud.sub, W / 2, y + u * 7.6, u * 3.8, '#ffffff', 'center', bw * 0.92, 800);
    }
  }
  if (me.fin && r.mode === 'online' && !r.result) {
    glass(W / 2 - u * 32, u * 47, u * 64, u * 8.5, u * 2.4, null, false);
    txClean(KT.waitRes, W / 2, u * 51.3, u * 3.8, '#cfe3ff', 'center', u * 60, 700);
  }
  if (ON.toastT > 0 && ON.toast && r.mode === 'online') {
    pnl(W / 2 - u * 34, u * 23, u * 68, u * 6.8, u * 3.4, 'rgba(12,18,38,0.85)', '#ffd23f', 1.8);
    txClean(ON.toast, W / 2, u * 26.4, u * 3.5, '#ffd23f', 'center', u * 64, 800);
  }
}

function runRace(dt, A, B) {
  const r = race, me = r.me, steer = clamp(L.x * 1.25, -1, 1);
  if (A && !r.rs && r.t < 0.35 && !me.fin) { r.rs = true; if (r.t > -0.3) { me.mt = 1.3; setTimeout(() => onEvent.call(r, 'turbo', me), 0); } } // rocket start: A just as the lights go green
  const n = KART.fast > 1 ? KART.fast : 1, sdt = n > 1 ? 1 / 60 : dt;
  for (let i = 0; i < n && scr === 'race'; i++) stepRace(r, sdt, steer, L.a && r.t > 0.35, B && i === 0);
  r.cam = me; drawWorld(r, me.dist, me.x, dt); drawHud(dt);
  if (me.place === 1 && r.lastPlace > 1 && r.t > 4 && !me.fin && r.t > (r.leadT || 0)) { line('lead'); r.leadT = r.t + 12; } r.lastPlace = me.place;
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
  if (!L.waiting) music(scr === 'race' && race ? 'music/kart_race.ogg' : 'music/kart_menu.ogg', scr === 'race' ? 0.26 : 0.32);
  if (dt > 0.037 && KART.fast <= 1) { if (++KART.slow > 150 && KART.cap > 480) { KART.cap = Math.max(480, Math.round(Math.min(KART.cap, H) * 0.8)); KART.slow = 0; refit(); } } else if (KART.slow > 0) KART.slow -= 0.5;
  const ms = performance.now() - t0; KART.frames++; KART.ms += ms; if (ms > KART.worst) KART.worst = ms; if (dt > KART.gap) KART.gap = dt;
});
// A friend's ping opens the online lobby straight away, with the driver used last time
if (WITH) { flow = 'online'; ON.enter(); scr = 'lobby'; }
