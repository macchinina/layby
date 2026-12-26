// Layby games: shared helpers. The phone is the controller; Layby calls L.input(...) whenever it changes.
const L = {
  x: 0, y: 0, a: false, b: false,        // stick or tilt (-1..1), buttons
  _a: false, _b: false, _dir: '', _dirAt: 0,
  _pa: false, _pb: false,                // a press seen since the last tapA()/tapB(), even if already released
  input(x, y, a, b) { if (a && !this.a) this._pa = true; if (b && !this.b) this._pb = true; this.x = x; this.y = y; this.a = a; this.b = b; },
  // true once per press (a tap quicker than one frame still counts)
  tapA() { const t = this._pa || (this.a && !this._a); this._pa = false; this._a = this.a; return t; },
  // On the Game Over screen: true for an A press made there, after a short pause, so a press from the game
  // itself (boost, fire) can't skip the screen. Call it only while the game is over.
  again(waitMs = 800) { const n = performance.now(); if (!this._ovLast || n - this._ovLast > 250) { this._ovStart = n; this.tapA(); } this._ovLast = n; const t = this.tapA(); return n - this._ovStart > waitMs && t; }, // presses during the pause are dropped
  tapB() { const t = this._pb || (this.b && !this._b); this._pb = false; this._b = this.b; return t; },
  // D-pad style direction from the stick: 'l','r','u','d' once per push, repeating while held
  dir(repeatMs = 160) {
    let d = '';
    if (Math.abs(this.x) > 0.5 || Math.abs(this.y) > 0.5) d = Math.abs(this.x) > Math.abs(this.y) ? (this.x < 0 ? 'l' : 'r') : (this.y < 0 ? 'u' : 'd');
    const now = performance.now();
    if (d && (d !== this._dir || now - this._dirAt > repeatMs)) { this._dir = d; this._dirAt = now; return d; }
    if (!d) this._dir = '';
    return '';
  },
  // Analogue stick with a round deadzone: small drift reads as 0, and full speed is still reachable (input-systems).
  stick(dz = 0.14) { const m = Math.hypot(this.x, this.y); if (m < dz) return { x: 0, y: 0, m: 0 }; const k = Math.min(1, (m - dz) / (1 - dz)) / m; return { x: this.x * k, y: this.y * k, m: Math.min(1, m * k) }; },
  // Difficulty chosen on the start screen: 0 easy, 1 normal, 2 hard (only games that set L.useLevels = true show it).
  useLevels: false,
  level: 0,                              // Easy until the player picks another level (it's remembered per game)
  rumble(ms) { try { LaybyGame.rumble(ms | 0); } catch (e) {} },
  // Card games: what the phone shows (your hand), and what you tap there.
  toPhone(o) { try { LaybyGame.toPhone(JSON.stringify(o)); } catch (e) {} },
  onPhone: null,
  fromPhone(m) { if (this.onPhone) this.onPhone(m); },
  lang: (new URLSearchParams(location.search).get('lang') || 'en'),
  // Saved games (on this phone): a game against the computer carries on next time you open it.
  save(key, o) { try { localStorage.setItem('save_' + key, JSON.stringify(Object.assign({ at: Date.now() }, o))); } catch (e) {} },
  load(key) { try { const o = JSON.parse(localStorage.getItem('save_' + key) || 'null'); return o && Date.now() - o.at < 30 * 86400000 ? o : null; } catch (e) { return null; } },
  clear(key) { try { localStorage.removeItem('save_' + key); } catch (e) {} },
  // Shared words for the simple games, in every language Layby speaks.
  t(k) {
    const D = {
      en: { win: 'You win!', cpuWins: 'Computer wins', draw: 'Draw', again: 'A to play again', yourTurn: 'Your turn: ◀ ▶ then A', thinking: 'Computer is thinking…', score: 'Score', best: 'Best', gameOver: 'Game over', you: 'YOU', cpu: 'CPU', duelWin: 'You win the duel!', duelLose: 'The computer wins' },
      it: { win: 'Hai vinto!', cpuWins: 'Vince il computer', draw: 'Pareggio', again: 'A per giocare ancora', yourTurn: 'Tocca a te: ◀ ▶ poi A', thinking: 'Il computer sta pensando…', score: 'Punti', best: 'Record', gameOver: 'Fine partita', you: 'TU', cpu: 'CPU', duelWin: 'Hai vinto il duello!', duelLose: 'Vince il computer' },
      es: { win: '¡Has ganado!', cpuWins: 'Gana el ordenador', draw: 'Empate', again: 'A para jugar otra vez', yourTurn: 'Tu turno: ◀ ▶ y A', thinking: 'El ordenador está pensando…', score: 'Puntos', best: 'Récord', gameOver: 'Fin de la partida', you: 'TÚ', cpu: 'CPU', duelWin: '¡Has ganado el duelo!', duelLose: 'Gana el ordenador' },
      de: { win: 'Du gewinnst!', cpuWins: 'Der Computer gewinnt', draw: 'Unentschieden', again: 'A für eine neue Runde', yourTurn: 'Du bist dran: ◀ ▶ dann A', thinking: 'Der Computer denkt nach…', score: 'Punkte', best: 'Rekord', gameOver: 'Spiel vorbei', you: 'DU', cpu: 'CPU', duelWin: 'Du gewinnst das Duell!', duelLose: 'Der Computer gewinnt' },
      pl: { win: 'Wygrywasz!', cpuWins: 'Wygrywa komputer', draw: 'Remis', again: 'A, aby zagrać ponownie', yourTurn: 'Twój ruch: ◀ ▶ potem A', thinking: 'Komputer myśli…', score: 'Wynik', best: 'Rekord', gameOver: 'Koniec gry', you: 'TY', cpu: 'CPU', duelWin: 'Wygrywasz pojedynek!', duelLose: 'Wygrywa komputer' },
      fr: { win: 'Vous gagnez !', cpuWins: 'L’ordinateur gagne', draw: 'Match nul', again: 'A pour rejouer', yourTurn: 'À vous : ◀ ▶ puis A', thinking: 'L’ordinateur réfléchit…', score: 'Score', best: 'Record', gameOver: 'Partie terminée', you: 'VOUS', cpu: 'CPU', duelWin: 'Vous gagnez le duel !', duelLose: 'L’ordinateur gagne' },
      tr: { win: 'Kazandınız!', cpuWins: 'Bilgisayar kazandı', draw: 'Berabere', again: 'Yeniden oynamak için A', yourTurn: 'Sıra sizde: ◀ ▶ sonra A', thinking: 'Bilgisayar düşünüyor…', score: 'Skor', best: 'En iyi', gameOver: 'Oyun bitti', you: 'SİZ', cpu: 'CPU', duelWin: 'Düelloyu kazandınız!', duelLose: 'Bilgisayar kazandı' },
      zh: { win: '你赢了！', cpuWins: '电脑赢了', draw: '平局', again: '按 A 再玩一次', yourTurn: '轮到你：◀ ▶ 然后 A', thinking: '电脑正在思考…', score: '得分', best: '最高', gameOver: '游戏结束', you: '你', cpu: '电脑', duelWin: '你赢得了对决！', duelLose: '电脑赢了' },
      ar: { win: 'لقد فزت!', cpuWins: 'فاز الحاسوب', draw: 'تعادل', again: 'A للعب مجددًا', yourTurn: 'دورك: ◀ ▶ ثم A', thinking: 'الحاسوب يفكر…', score: 'النتيجة', best: 'الأفضل', gameOver: 'انتهت اللعبة', you: 'أنت', cpu: 'CPU', duelWin: 'فزت بالمبارزة!', duelLose: 'فاز الحاسوب' },
    };
    return (D[this.lang] || D.en)[k] || D.en[k] || k;
  },
  resumed() { return ({ it: 'Partita salvata: si riprende da dove eri rimasto', es: 'Partida guardada: sigues donde lo dejaste', de: 'Gespeichertes Spiel: es geht dort weiter, wo du aufgehört hast', fr: 'Partie enregistrée : vous reprenez là où vous vous étiez arrêté', tr: 'Kayıtlı oyun: kaldığınız yerden devam', ar: 'لعبة محفوظة: المتابعة من حيث توقفت', pl: 'Zapisana gra: grasz dalej od miejsca, w którym skończyłeś' })[this.lang] || 'Saved game: carrying on where you left off'; },
  best(key, v, world = true) { // high score kept on the phone (world = false: practice, not sent to the world boards)
    if (v > 0 && world) try { window.LaybyGame && LaybyGame.score && LaybyGame.score(key, Math.round(v)); } catch (e) {} // the world boards keep each finished game's score
    try { const k = 'best_' + key, o = +(localStorage.getItem(k) || 0); if (v > o) { localStorage.setItem(k, v); return v; } return o; } catch (e) { return v; }
  },
};

const C = document.getElementById('c');
const ctx = C.getContext('2d');
let W = 0, H = 0;
function fit() { W = C.width = innerWidth * devicePixelRatio; H = C.height = innerHeight * devicePixelRatio; }
addEventListener('resize', fit); fit();

let _audio;
function beep(freq = 440, ms = 80, type = 'square', vol = 0.06) {
  try {
    _audio = _audio || new AudioContext();
    const o = _audio.createOscillator(), g = _audio.createGain();
    o.type = type; o.frequency.value = freq; g.gain.value = vol;
    o.connect(g); g.connect(_audio.destination); o.start();
    g.gain.exponentialRampToValueAtTime(0.0001, _audio.currentTime + ms / 1000); o.stop(_audio.currentTime + ms / 1000);
  } catch (e) {}
}

// ---- Start screen --------------------------------------------------------------------------------------------
// Layby opens a game with ?title=1&tname=…&tmodes=…&tgo=…: the game waits behind its own cover (artwork, name, how
// many can play) until START is pressed, with A on the phone or a tap on the car screen, so it never begins by surprise.
const TITLE = (() => {
  const q = new URLSearchParams(location.search);
  if (q.get('title') !== '1') return null;
  const id = location.pathname.split('/').pop().replace('.html', '');
  return { id, name: q.get('tname') || id, modes: q.get('tmodes') || '', go: q.get('tgo') || 'START', hint: q.get('thint') || '', t0: performance.now() };
})();
L.waiting = !!TITLE;
const LEVEL_WORDS = { en: ['Easy', 'Normal', 'Hard'], it: ['Facile', 'Normale', 'Difficile'], es: ['Fácil', 'Normal', 'Difícil'], de: ['Leicht', 'Normal', 'Schwer'],
  pl: ['Łatwy', 'Normalny', 'Trudny'], fr: ['Facile', 'Normal', 'Difficile'], tr: ['Kolay', 'Normal', 'Zor'], zh: ['简单', '普通', '困难'], ar: ['سهل', 'عادي', 'صعب'] };
const _gid = location.pathname.split('/').pop().replace('.html', '');
// Snake and Tilt racer stay on Normal by default: their world high scores count from Normal up
if (_gid === 'snake' || _gid === 'racer') L.level = 1;
try { const v = +localStorage.getItem('level_' + _gid); if (v >= 0 && v <= 2 && localStorage.getItem('level_' + _gid) !== null) L.level = v; } catch (e) {}
function setLevel(v) { v = Math.max(0, Math.min(2, v)); if (v === L.level) return; L.level = v; beep(520 + v * 160, 50, 'triangle', 0.05); try { localStorage.setItem('level_' + _gid, v); } catch (e) {} }
let _chips = [];
function startGame() { if (!L.waiting) return; L.waiting = false; autoMusic(); beep(660, 90, 'triangle', 0.07); setTimeout(() => beep(990, 140, 'triangle', 0.07), 90); try { LaybyGame.started && LaybyGame.started(); } catch (e) {} }
addEventListener('pointerdown', e => {
  if (!L.waiting || performance.now() - (TITLE ? TITLE.t0 : 0) <= 400) return;
  const x = e.clientX * devicePixelRatio, y = e.clientY * devicePixelRatio, c = _chips.find(c => x > c.x && x < c.x + c.w && y > c.y && y < c.y + c.h);
  if (c) setLevel(c.v); else startGame();
}, true);

function rr(x, y, w, h, r) { ctx.beginPath(); ctx.moveTo(x + r, y); ctx.arcTo(x + w, y, x + w, y + h, r); ctx.arcTo(x + w, y + h, x, y + h, r); ctx.arcTo(x, y + h, x, y, r); ctx.arcTo(x, y, x + w, y, r); ctx.closePath(); }

// Each game's cover, drawn here (no pictures to load) in a box of width w and height h centred on cx, cy.
const COVERS = {
  racer(cx, cy, w, h, t) {
    const g = ctx.createLinearGradient(0, cy - h / 2, 0, cy + h / 2); g.addColorStop(0, '#ff6a3d'); g.addColorStop(0.45, '#a8326a'); g.addColorStop(1, '#2a1650');
    ctx.fillStyle = g; rr(cx - w / 2, cy - h / 2, w, h, h * 0.08); ctx.fill();
    ctx.save(); rr(cx - w / 2, cy - h / 2, w, h, h * 0.08); ctx.clip();
    ctx.fillStyle = '#ffd56b'; ctx.beginPath(); ctx.arc(cx, cy - h * 0.05, h * 0.2, 0, 7); ctx.fill();               // sun
    ctx.fillStyle = '#1d1030'; ctx.beginPath(); ctx.moveTo(cx - w * 0.06, cy); ctx.lineTo(cx + w * 0.06, cy); ctx.lineTo(cx + w * 0.5, cy + h / 2); ctx.lineTo(cx - w * 0.5, cy + h / 2); ctx.fill(); // road
    ctx.strokeStyle = '#ffd56b'; ctx.lineWidth = h * 0.015;
    for (let i = 0; i < 6; i++) { const k = ((i + (t * 1.5) % 1) / 6), y = cy + k * k * h / 2, l = h * 0.03 + k * h * 0.08; ctx.beginPath(); ctx.moveTo(cx, y); ctx.lineTo(cx, y + l); ctx.stroke(); }
    const s = h * 0.18, x = cx + Math.sin(t * 2) * w * 0.08, y = cy + h * 0.3;                                   // the car from behind
    ctx.fillStyle = '#e94560'; rr(x - s, y - s * 0.55, s * 2, s * 0.9, s * 0.25); ctx.fill();
    ctx.fillStyle = '#ffb3c1'; rr(x - s * 0.65, y - s * 0.95, s * 1.3, s * 0.5, s * 0.2); ctx.fill();
    ctx.fillStyle = '#111'; rr(x - s * 1.05, y + s * 0.2, s * 0.45, s * 0.35, s * 0.08); ctx.fill(); rr(x + s * 0.6, y + s * 0.2, s * 0.45, s * 0.35, s * 0.08); ctx.fill();
    ctx.fillStyle = '#ffe9a8'; ctx.fillRect(x - s * 0.85, y - s * 0.25, s * 0.3, s * 0.15); ctx.fillRect(x + s * 0.55, y - s * 0.25, s * 0.3, s * 0.15);
    ctx.restore();
  },
  tanks(cx, cy, w, h, t) {
    const g = ctx.createLinearGradient(0, cy - h / 2, 0, cy + h / 2); g.addColorStop(0, '#3e6b2f'); g.addColorStop(1, '#1b3217');
    ctx.fillStyle = g; rr(cx - w / 2, cy - h / 2, w, h, h * 0.08); ctx.fill();
    ctx.strokeStyle = 'rgba(255,255,255,0.06)'; ctx.lineWidth = 1;
    for (let i = 1; i < 10; i++) { ctx.beginPath(); ctx.moveTo(cx - w / 2 + i * w / 10, cy - h / 2); ctx.lineTo(cx - w / 2 + i * w / 10, cy + h / 2); ctx.stroke(); }
    const tank = (x, y, col, dir) => { const s = h * 0.13;
      ctx.fillStyle = '#222'; rr(x - s * 1.2, y - s * 0.95, s * 2.4, s * 0.4, s * 0.15); ctx.fill(); rr(x - s * 1.2, y + s * 0.55, s * 2.4, s * 0.4, s * 0.15); ctx.fill();
      ctx.fillStyle = col; rr(x - s, y - s * 0.6, s * 2, s * 1.2, s * 0.25); ctx.fill();
      ctx.fillStyle = 'rgba(255,255,255,0.25)'; ctx.beginPath(); ctx.arc(x, y, s * 0.42, 0, 7); ctx.fill();
      ctx.fillStyle = col; ctx.fillRect(dir > 0 ? x : x - s * 1.7, y - s * 0.12, s * 1.7, s * 0.24); };
    tank(cx - w * 0.28, cy + h * 0.05, '#4fc3f7', 1); tank(cx + w * 0.28, cy - h * 0.05, '#ef5350', -1);
    const k = (t * 0.8) % 1, bx = cx - w * 0.28 + h * 0.22 + k * (w * 0.56 - h * 0.44);                         // a shot crossing
    ctx.fillStyle = '#ffd54f'; ctx.shadowColor = '#ffd54f'; ctx.shadowBlur = 12; ctx.beginPath(); ctx.arc(bx, cy + h * 0.05 - k * h * 0.1, h * 0.025, 0, 7); ctx.fill(); ctx.shadowBlur = 0;
  },
  snake(cx, cy, w, h, t) {
    const g = ctx.createLinearGradient(0, cy - h / 2, 0, cy + h / 2); g.addColorStop(0, '#0f3d24'); g.addColorStop(1, '#06180e');
    ctx.fillStyle = g; rr(cx - w / 2, cy - h / 2, w, h, h * 0.08); ctx.fill();
    const n = 26, r = h * 0.055;
    for (let i = n; i >= 0; i--) { const a = t * 2 - i * 0.28, x = cx - w * 0.3 + i * w * 0.022, y = cy + Math.sin(a) * h * 0.18;
      ctx.fillStyle = i === 0 ? '#7CFC8A' : `hsl(${135 - i * 1.5},70%,${52 - i * 0.6}%)`; ctx.beginPath(); ctx.arc(x, y, r * (1 - i / (n * 2.2)), 0, 7); ctx.fill(); }
    const hx = cx - w * 0.3, hy = cy + Math.sin(t * 2) * h * 0.18;
    ctx.fillStyle = '#fff'; ctx.beginPath(); ctx.arc(hx - r * 0.35, hy - r * 0.3, r * 0.28, 0, 7); ctx.arc(hx + r * 0.35, hy - r * 0.3, r * 0.28, 0, 7); ctx.fill();
    ctx.fillStyle = '#111'; ctx.beginPath(); ctx.arc(hx - r * 0.35, hy - r * 0.3, r * 0.13, 0, 7); ctx.arc(hx + r * 0.35, hy - r * 0.3, r * 0.13, 0, 7); ctx.fill();
    const ax = cx - w * 0.42, ay = cy - h * 0.2;                                                                  // the apple
    ctx.fillStyle = '#e53935'; ctx.beginPath(); ctx.arc(ax, ay, h * 0.07, 0, 7); ctx.fill();
    ctx.fillStyle = '#66bb6a'; ctx.beginPath(); ctx.ellipse(ax + h * 0.03, ay - h * 0.08, h * 0.035, h * 0.018, -0.6, 0, 7); ctx.fill();
  },
  chase(cx, cy, w, h, t) {                                                                                     // a yellow car eating coins, a warden behind
    ctx.fillStyle = '#05060f'; rr(cx - w / 2, cy - h / 2, w, h, h * 0.08); ctx.fill();
    const u = h / 12; ctx.strokeStyle = '#2b3cff'; ctx.lineWidth = u * 0.5;
    rr(cx - w * 0.42, cy - h * 0.32, w * 0.84, h * 0.64, u); ctx.stroke(); rr(cx - w * 0.3, cy - h * 0.12, w * 0.6, h * 0.24, u * 0.6); ctx.stroke();
    const lane = cy + h * 0.22, run = (t * 0.25) % 1, px = cx - w * 0.36 + run * w * 0.72;
    for (let i = 0; i < 9; i++) { const x = cx - w * 0.36 + (i + 0.5) * w * 0.08; if (x > px) { ctx.fillStyle = '#ffd23f'; ctx.fillRect(x - u * 0.25, lane - u * 0.25, u * 0.5, u * 0.5); } }
    const car = (x, col) => { ctx.fillStyle = col; rr(x - u * 1.1, lane - u * 0.75, u * 2.2, u * 1.5, u * 0.35); ctx.fill(); ctx.fillStyle = '#111'; ctx.fillRect(x - u * 0.9, lane - u * 1, u * 0.5, u * 0.3); ctx.fillRect(x + u * 0.4, lane - u * 1, u * 0.5, u * 0.3); ctx.fillRect(x - u * 0.9, lane + u * 0.7, u * 0.5, u * 0.3); ctx.fillRect(x + u * 0.4, lane + u * 0.7, u * 0.5, u * 0.3); };
    car(px, '#ffd23f'); car(px - w * 0.2, '#ff4d6d');
    ctx.fillStyle = (t % 0.6) < 0.3 ? '#ffffff' : '#ffd23f'; ctx.font = `bold ${u * 2.4}px monospace`; ctx.textAlign = 'center'; ctx.textBaseline = 'middle'; ctx.fillText('T', cx, cy - h * 0.22);
  },
  fourrow(cx, cy, w, h, t) {
    const g = ctx.createLinearGradient(0, cy - h / 2, 0, cy + h / 2); g.addColorStop(0, '#16224d'); g.addColorStop(1, '#0a1029');
    ctx.fillStyle = g; rr(cx - w / 2, cy - h / 2, w, h, h * 0.08); ctx.fill();
    const cols = 7, rows = 6, cs = Math.min(w * 0.6 / cols, h * 0.78 / rows), bw = cs * cols, bh = cs * rows, bx = cx - bw / 2, by = cy - bh / 2 + h * 0.04;
    ctx.fillStyle = '#1f3fa8'; rr(bx - cs * 0.2, by - cs * 0.2, bw + cs * 0.4, bh + cs * 0.4, cs * 0.3); ctx.fill();
    const pat = ['.......', '.......', '...y...', '..ry...', '.yrr...', 'ryyrr.y'];
    for (let r = 0; r < rows; r++) for (let c = 0; c < cols; c++) {
      const p = pat[r][c]; ctx.fillStyle = p === 'r' ? '#e53935' : p === 'y' ? '#fdd835' : '#0a1029';
      ctx.beginPath(); ctx.arc(bx + c * cs + cs / 2, by + r * cs + cs / 2, cs * 0.38, 0, 7); ctx.fill(); }
    const k = (t * 0.7) % 1, dy = by - cs * 0.9 + k * k * (cs * 2.4);                                            // a disc dropping in
    ctx.fillStyle = '#e53935'; ctx.beginPath(); ctx.arc(bx + 3 * cs + cs / 2, Math.min(dy, by + 1.5 * cs), cs * 0.38, 0, 7); ctx.fill();
  },
  briscola(cx, cy, w, h, t) {
    const g = ctx.createRadialGradient(cx, cy, 10, cx, cy, w * 0.6); g.addColorStop(0, '#2e8b57'); g.addColorStop(1, '#0d3b22');
    ctx.fillStyle = g; rr(cx - w / 2, cy - h / 2, w, h, h * 0.08); ctx.fill();
    const cw = h * 0.34, ch = h * 0.52, suits = ['#d4a017', '#c62828', '#1565c0', '#2e7d32'];
    for (let i = 0; i < 4; i++) {
      const a = (i - 1.5) * 0.22 + Math.sin(t * 1.5) * 0.02;
      ctx.save(); ctx.translate(cx, cy + h * 0.32); ctx.rotate(a); ctx.translate(0, -h * 0.38);
      ctx.shadowColor = 'rgba(0,0,0,0.45)'; ctx.shadowBlur = 14;
      ctx.fillStyle = '#fdf8ec'; rr(-cw / 2, -ch / 2, cw, ch, cw * 0.1); ctx.fill(); ctx.shadowBlur = 0;
      ctx.strokeStyle = suits[i]; ctx.lineWidth = 3; rr(-cw / 2 + 6, -ch / 2 + 6, cw - 12, ch - 12, cw * 0.07); ctx.stroke();
      ctx.fillStyle = suits[i]; ctx.beginPath(); ctx.arc(0, 0, cw * 0.22, 0, 7); ctx.fill();
      ctx.font = `bold ${cw * 0.2}px system-ui`; ctx.textAlign = 'left'; ctx.fillText(['A', '3', 'R', '7'][i], -cw / 2 + 10, -ch / 2 + cw * 0.25);
      ctx.restore(); }
  },

  frontline(cx, cy, w, h, t) {
    const g = ctx.createLinearGradient(0, cy - h / 2, 0, cy + h / 2); g.addColorStop(0, '#4a6a34'); g.addColorStop(1, '#22361a');
    ctx.fillStyle = g; rr(cx - w / 2, cy - h / 2, w, h, h * 0.08); ctx.fill();
    ctx.save(); rr(cx - w / 2, cy - h / 2, w, h, h * 0.08); ctx.clip();
    ctx.strokeStyle = 'rgba(160,130,80,0.45)'; ctx.lineWidth = h * 0.08; ctx.beginPath(); ctx.moveTo(cx - w / 2, cy + h * 0.2); ctx.quadraticCurveTo(cx, cy - h * 0.1, cx + w / 2, cy + h * 0.25); ctx.stroke();
    ctx.fillStyle = '#7a6a5a'; ctx.fillRect(cx - w * 0.38, cy - h * 0.38, w * 0.2, h * 0.2); ctx.fillRect(cx + w * 0.2, cy + h * 0.12, w * 0.16, h * 0.18);
    const pole = cx + w * 0.02, fy = cy - h * 0.05, wv = Math.sin(t * 4) * h * 0.02;                                // the flag
    ctx.fillStyle = '#eee'; ctx.fillRect(pole - h * 0.006, fy - h * 0.28, h * 0.012, h * 0.3);
    ctx.fillStyle = '#4db8ff'; ctx.beginPath(); ctx.moveTo(pole, fy - h * 0.28); ctx.quadraticCurveTo(pole + h * 0.12, fy - h * 0.26 + wv, pole + h * 0.22, fy - h * 0.24 + wv); ctx.lineTo(pole, fy - h * 0.16); ctx.fill();
    const man = (x, y, col, a) => { const s = h * 0.045; ctx.save(); ctx.translate(x, y); ctx.rotate(a); ctx.fillStyle = '#222'; ctx.fillRect(s * 0.5, s * 0.2, s * 2.2, s * 0.5);
      ctx.fillStyle = col; ctx.beginPath(); ctx.arc(0, 0, s, 0, 7); ctx.fill(); ctx.restore(); };
    man(cx - w * 0.15, cy + h * 0.1, '#4db8ff', -0.2); man(cx - w * 0.25, cy + h * 0.25, '#4db8ff', -0.1); man(cx + w * 0.3, cy - h * 0.15, '#ff5a5a', Math.PI + 0.3); man(cx + w * 0.38, cy + h * 0.02, '#ff5a5a', Math.PI);
    const k = (t * 1.6) % 1; ctx.strokeStyle = 'rgba(170,230,255,0.9)'; ctx.lineWidth = h * 0.008; const bx = lerp(cx - w * 0.12, cx + w * 0.28, k), by = lerp(cy + h * 0.08, cy - h * 0.13, k);
    ctx.beginPath(); ctx.moveTo(bx, by); ctx.lineTo(bx - w * 0.04, by + h * 0.02); ctx.stroke();
    const b = (t * 0.7) % 1; if (b < 0.25) { ctx.fillStyle = `rgba(255,176,46,${1 - b * 4})`; ctx.beginPath(); ctx.arc(cx + w * 0.34, cy - h * 0.3, h * (0.05 + b * 0.5), 0, 7); ctx.fill(); }
    ctx.restore();
  },
  hockey(cx, cy, w, h, t) {
    ctx.fillStyle = '#0d1a3a'; rr(cx - w / 2, cy - h / 2, w, h, h * 0.08); ctx.fill();
    const tw = w * 0.9, th = h * 0.8, g = ctx.createLinearGradient(0, cy - th / 2, 0, cy + th / 2); g.addColorStop(0, '#e6f6ff'); g.addColorStop(1, '#bfe2fb');
    ctx.fillStyle = g; rr(cx - tw / 2, cy - th / 2, tw, th, th * 0.08); ctx.fill();
    ctx.strokeStyle = 'rgba(255,60,90,0.6)'; ctx.lineWidth = 2; ctx.beginPath(); ctx.moveTo(cx, cy - th / 2); ctx.lineTo(cx, cy + th / 2); ctx.stroke(); ctx.beginPath(); ctx.arc(cx, cy, th * 0.15, 0, 7); ctx.stroke();
    const px = cx + Math.sin(t * 2.2) * tw * 0.3, py = cy + Math.sin(t * 3.1) * th * 0.3, r = th * 0.06;
    ctx.fillStyle = '#1b1b1f'; ctx.beginPath(); ctx.arc(px, py, r, 0, 7); ctx.fill(); ctx.strokeStyle = '#ff9f1c'; ctx.lineWidth = 2; ctx.beginPath(); ctx.arc(px, py, r * 0.6, 0, 7); ctx.stroke();
    for (const [mx, col] of [[cx - tw * 0.36, '#4de1ff'], [cx + tw * 0.36, '#ff4d8d']]) { ctx.shadowColor = col; ctx.shadowBlur = 14; ctx.fillStyle = col; ctx.beginPath(); ctx.arc(mx, cy + Math.sin(t * 2.2 + (mx > cx ? 1 : 0)) * th * 0.15, th * 0.11, 0, 7); ctx.fill(); ctx.shadowBlur = 0; }
  },
  sumo(cx, cy, w, h, t) {
    const g = ctx.createRadialGradient(cx, cy, h * 0.2, cx, cy, w * 0.6); g.addColorStop(0, '#ff6a1a'); g.addColorStop(0.5, '#7a1410'); g.addColorStop(1, '#1a0610');
    ctx.fillStyle = g; rr(cx - w / 2, cy - h / 2, w, h, h * 0.08); ctx.fill();
    const R = h * 0.38; ctx.fillStyle = '#2b2b33'; ctx.beginPath(); ctx.arc(cx, cy + h * 0.02, R, 0, 7); ctx.fill(); ctx.fillStyle = '#4a4e5e'; ctx.beginPath(); ctx.arc(cx, cy, R, 0, 7); ctx.fill();
    ctx.strokeStyle = '#ffd23f'; ctx.lineWidth = 2; ctx.setLineDash([6, 4]); ctx.beginPath(); ctx.arc(cx, cy, R, 0, 7); ctx.stroke(); ctx.setLineDash([]);
    ['#4de1ff', '#ff5a7a', '#ffd23f', '#8cff6a'].forEach((col, i) => { const a = t * 0.8 + i * 1.57, rr2 = R * (0.45 + 0.15 * Math.sin(t * 2 + i)), x = cx + Math.cos(a) * rr2, y = cy + Math.sin(a) * rr2, s = h * 0.07;
      ctx.fillStyle = '#111'; ctx.beginPath(); ctx.arc(x, y, s * 1.2, 0, 7); ctx.fill(); ctx.fillStyle = col; ctx.beginPath(); ctx.arc(x, y, s, 0, 7); ctx.fill(); });
  }
};

function drawTitle(t) {
  const T = TITLE, k = devicePixelRatio || 1;
  bg('#070a14', '#141c3a');
  const pad = Math.min(W, H) * 0.06, artW = Math.min(W * 0.5, H * 1.25), artH = Math.min(H - pad * 2, artW * 0.78);
  const ax = pad + artW / 2, ay = H / 2, tx = pad * 2 + artW, tw = W - tx - pad;
  (COVERS[T.id] || COVERS.fourrow)(ax, ay, artW, artH, t);
  // Name, who can play, and START
  const nameSize = Math.min(tw / Math.max(6, T.name.length) * 1.6, H * 0.13);
  txt(T.name, tx + tw / 2, H * 0.28, nameSize, '#fff', 'center', false);
  const my = L.useLevels ? H * 0.355 : H * 0.4;
  if (T.modes) {
    ctx.font = `600 ${H * 0.045}px system-ui, sans-serif`;
    const mw = Math.min(tw, ctx.measureText(T.modes).width + H * 0.08);
    ctx.fillStyle = 'rgba(255,255,255,0.1)'; rr(tx + tw / 2 - mw / 2, my, mw, H * 0.085, H * 0.0425); ctx.fill();
    txt(T.modes, tx + tw / 2, my + H * 0.0425, H * 0.045, '#cfd8ff', 'center', false);
  }
  _chips = [];
  if (L.useLevels) {                                       // ◀ Easy · Normal · Hard ▶
    const words = LEVEL_WORDS[L.lang] || LEVEL_WORDS.en, cw = Math.min(tw * 0.8, H * 0.95) / 3, ch = H * 0.075, cy0 = H * 0.465, cx0 = tx + tw / 2 - cw * 1.5;
    const cols = ['#4caf50', '#ffb300', '#ef5350'];
    for (let i = 0; i < 3; i++) {
      const on = i === L.level, x = cx0 + i * cw + cw * 0.05, w = cw * 0.9;
      ctx.fillStyle = on ? cols[i] : 'rgba(255,255,255,0.08)'; rr(x, cy0, w, ch, ch / 2); ctx.fill();
      if (on) { ctx.strokeStyle = '#fff'; ctx.lineWidth = Math.max(2, H * 0.004); ctx.stroke(); }
      txt(words[i], x + w / 2, cy0 + ch / 2, ch * 0.46, on ? '#111' : 'rgba(255,255,255,0.7)', 'center', false);
      _chips.push({ x, y: cy0, w, h: ch, v: i });
    }
    txt('◀', cx0 - ch * 0.4, cy0 + ch / 2, ch * 0.5, 'rgba(255,255,255,0.5)', 'center', false);
    txt('▶', cx0 + cw * 3 + ch * 0.4, cy0 + ch / 2, ch * 0.5, 'rgba(255,255,255,0.5)', 'center', false);
  }
  const pulse = 1 + Math.sin(t * 4) * 0.04, bw = Math.min(tw * 0.8, H * 0.6) * pulse, bh = H * 0.17 * pulse;
  const g = ctx.createLinearGradient(0, H * 0.6, 0, H * 0.6 + bh); g.addColorStop(0, '#ffcf3f'); g.addColorStop(1, '#ff8f1f');
  ctx.shadowColor = '#ffb02e'; ctx.shadowBlur = 30 * k; ctx.fillStyle = g; rr(tx + tw / 2 - bw / 2, H * 0.6, bw, bh, bh / 2); ctx.fill(); ctx.shadowBlur = 0;
  txt(T.go, tx + tw / 2, H * 0.6 + bh / 2, bh * 0.45, '#2a1600', 'center', false);
  if (T.hint) txt(T.hint, tx + tw / 2, H * 0.88, H * 0.04, 'rgba(255,255,255,0.6)', 'center', false);
}

function loop(step) {
  let last = performance.now();
  // one bad frame must never stop the game: report it and keep going
  function f(now) {
    const dt = Math.min(0.05, (now - last) / 1000); last = now;
    try {
      if (L.waiting) {
        if (L.useLevels) { const d = L.dir(260); if (d === 'l') setLevel(L.level - 1); if (d === 'r') setLevel(L.level + 1); }
        if (L.tapA()) startGame(); else drawTitle(now / 1000);
      } else {
        J._tick(dt);
        ctx.save();
        if (J.trauma > 0) { ctx.fillStyle = '#000'; ctx.fillRect(0, 0, W, H); const o = J._offset(); ctx.translate(W / 2 + o.x, H / 2 + o.y); ctx.rotate(o.r); ctx.translate(-W / 2, -H / 2); }
        step(J.stop > 0 ? 0 : dt * J.slow);
        ctx.restore();
        J._draw(dt);
      }
    } catch (e) { console.error(e); }
    requestAnimationFrame(f);
  }
  requestAnimationFrame(f);
}

function txt(s, x, y, size, color = '#fff', align = 'center', glow = true) {
  ctx.font = `bold ${size}px system-ui, sans-serif`; ctx.textAlign = align; ctx.textBaseline = 'middle';
  ctx.shadowColor = glow ? color : 'transparent'; ctx.shadowBlur = glow ? size * 0.4 : 0;
  ctx.fillStyle = color; ctx.fillText(s, x, y); ctx.shadowBlur = 0;
}
function bg(c1 = '#070a14', c2 = '#121a33') {
  const g = ctx.createLinearGradient(0, 0, 0, H); g.addColorStop(0, c1); g.addColorStop(1, c2);
  ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
}
const U = () => Math.min(W, H) / 100; // 1 unit = 1% of the short side

// ---- Game feel (from the game-feel skill) ----------------------------------------------------------------------
// One owner for shake and hit-stop. Tiers: small (coin, bounce), medium (hit, pickup), large (death, explosion).
// Shake grows with trauma², decays on its own, and is kept gentle: this is a car screen seen up close.
const J = {
  trauma: 0, stop: 0, slow: 1, _t: 0, pops: [], flashA: 0, flashC: '#fff',
  shake(a) { this.trauma = Math.min(1, this.trauma + Math.max(0, a)); },
  hitstop(s) { this.stop = Math.max(this.stop, s); },
  hit(tier) { const T = { small: [0.15, 0], medium: [0.4, 0.05], large: [0.85, 0.12] }[tier] || [0.3, 0]; this.shake(T[0]); this.hitstop(T[1]); },
  flash(color = '#fff', a = 0.35) { this.flashC = color; this.flashA = Math.max(this.flashA, Math.min(0.45, a)); },  // capped: no harsh flashes
  // A number or word that pops up and floats away, in screen pixels.
  pop(text, x, y, color = '#fff', size) { this.pops.push({ text, x, y, color, size: size || U() * 5, life: 0, max: 0.9 }); if (this.pops.length > 24) this.pops.shift(); },
  _tick(dt) { this.stop = Math.max(0, this.stop - dt); this.trauma = Math.max(0, this.trauma - dt * 1.4); this._t += dt * 30; },
  _offset() { const k = this.trauma * this.trauma, m = Math.min(W, H) * 0.022; return { x: m * k * Math.sin(this._t * 1.7), y: m * 0.7 * k * Math.sin(this._t * 2.3), r: 0.018 * k * Math.sin(this._t * 1.1) }; },
  _draw(dt) {
    if (this.flashA > 0) { ctx.globalAlpha = this.flashA; ctx.fillStyle = this.flashC; ctx.fillRect(0, 0, W, H); ctx.globalAlpha = 1; this.flashA = Math.max(0, this.flashA - dt * 2.2); }
    for (const p of this.pops) {
      p.life += dt; const k = p.life / p.max, s = p.size * (k < 0.15 ? Ease.outBack(k / 0.15) : 1);
      ctx.globalAlpha = Math.max(0, 1 - Math.max(0, k - 0.6) / 0.4); txt(p.text, p.x, p.y - Ease.outCubic(Math.min(1, k)) * p.size * 1.6, s, p.color);
    }
    ctx.globalAlpha = 1; this.pops = this.pops.filter(p => p.life < p.max);
  },
};
const Ease = {
  outCubic: k => 1 - Math.pow(1 - k, 3),
  inOutSine: k => -(Math.cos(Math.PI * k) - 1) / 2,
  outBack: k => { const c = 1.70158; return 1 + (c + 1) * Math.pow(k - 1, 3) + c * Math.pow(k - 1, 2); },
  outElastic: k => k === 0 || k === 1 ? k : Math.pow(2, -10 * k) * Math.sin((k * 10 - 0.75) * 2.094) + 1,
};
const lerp = (a, b, k) => a + (b - a) * k;
const clip = (v, a, b) => Math.max(a, Math.min(b, v)); // (named clip: Kart has its own clamp)

// ---- Music and voice (5.2) ---------------------------------------------------------------------------------------
// Looping music per game (assets/games/music/*.ogg) and short spoken lines, both off when Layby opens the game with
// music=0 (Settings › Music in games). HTML audio, since the games load from file:// where fetch can't read files.
const MUSIC = { on: new URLSearchParams(location.search).get('music') !== '0', el: null, src: '', vol: 0.3, duck: 1 };
function music(src, vol = 0.3) {
  if (!MUSIC.on || MUSIC.src === (src || '')) return;
  const old = MUSIC.el; MUSIC.src = src || ''; MUSIC.el = null; MUSIC.vol = vol;
  if (old) { let v = old.volume; const f = setInterval(() => { v -= 0.05; if (v <= 0) { clearInterval(f); old.pause(); } else old.volume = v; }, 40); }
  if (!src) return;
  try {
    const a = new Audio(src); a.loop = true; a.volume = 0; MUSIC.el = a;
    const p = a.play(); if (p && p.catch) p.catch(() => {});
    let v = 0; const f = setInterval(() => { if (MUSIC.el !== a) return clearInterval(f); v = Math.min(vol * MUSIC.duck, v + 0.02); a.volume = v; if (v >= vol * MUSIC.duck) clearInterval(f); }, 50);
  } catch (e) {}
}
function _musicLevel() { if (MUSIC.el) MUSIC.el.volume = Math.min(1, MUSIC.vol * MUSIC.duck); }
document.addEventListener('visibilitychange', () => { if (!MUSIC.el) return; if (document.hidden) MUSIC.el.pause(); else { const p = MUSIC.el.play(); if (p && p.catch) p.catch(() => {}); } });
/** Games with their own track start it here: at load, or after the title screen's START. Kart picks its own. */
const MUSIC_FOR = { racer: 'racer', frontline: 'frontline', tanks: 'tanks', hockey: 'hockey', sumo: 'sumo', chase: 'chase', snake: 'snake',
  briscola: 'cards', burraco: 'cards', onlinebriscola: 'cards', guesswho: 'cards', fourrow: 'cards', online: 'cards' };
function autoMusic() { const id = (location.pathname.split('/').pop() || '').replace('.html', ''), m = MUSIC_FOR[id]; if (m) music('music/' + m + '.ogg'); }
addEventListener('load', () => { if (!L.waiting) autoMusic(); });
let _voiceEl = null;
/** Plays a spoken line once, dipping the music under it. Skipped while another line is still speaking. */
function voice(src) {
  if (!MUSIC.on || (_voiceEl && !_voiceEl.ended && !_voiceEl.paused)) return;
  try {
    const a = new Audio(src); a.volume = 1; _voiceEl = a;
    MUSIC.duck = 0.35; _musicLevel();
    a.onended = a.onerror = () => { MUSIC.duck = 1; _musicLevel(); };
    const p = a.play(); if (p && p.catch) p.catch(() => { MUSIC.duck = 1; _musicLevel(); });
  } catch (e) {}
}

// ---- Sounds (audio-design: one bus, each sound slightly different every time so repeats don't grate) -------------
let _noise = null, _bus = null;
function _ac() { _audio = _audio || new AudioContext(); if (!_bus) { _bus = _audio.createDynamicsCompressor(); _bus.connect(_audio.destination); } return _audio; }
function _noiseBuf(a) { if (_noise) return _noise; const n = a.sampleRate; _noise = a.createBuffer(1, n, n); const d = _noise.getChannelData(0); for (let i = 0; i < n; i++) d[i] = Math.random() * 2 - 1; return _noise; }
const vary = (v, k = 0.08) => v * (1 + (Math.random() * 2 - 1) * k);
function sfx(kind, vol = 1) {
  try {
    const a = _ac(), t = a.currentTime, g = a.createGain(); g.connect(_bus);
    const noise = (ms, f0, f1, type = 'lowpass', v = 0.25) => {
      const src = a.createBufferSource(), fl = a.createBiquadFilter(); src.buffer = _noiseBuf(a); src.playbackRate.value = vary(1, 0.2);
      fl.type = type; fl.frequency.setValueAtTime(vary(f0), t); fl.frequency.exponentialRampToValueAtTime(Math.max(40, f1), t + ms / 1000);
      g.gain.setValueAtTime(v * vol, t); g.gain.exponentialRampToValueAtTime(0.0001, t + ms / 1000);
      src.connect(fl); fl.connect(g); src.start(t, Math.random() * 0.5); src.stop(t + ms / 1000 + 0.02);
    };
    const tone = (f0, f1, ms, type = 'square', v = 0.06, at = 0) => {
      const o = a.createOscillator(), og = a.createGain(); o.type = type; o.frequency.setValueAtTime(vary(f0, 0.05), t + at); o.frequency.exponentialRampToValueAtTime(Math.max(30, f1), t + at + ms / 1000);
      og.gain.setValueAtTime(0.0001, t); og.gain.setValueAtTime(v * vol, t + at); og.gain.exponentialRampToValueAtTime(0.0001, t + at + ms / 1000);
      o.connect(og); og.connect(_bus); o.start(t + at); o.stop(t + at + ms / 1000 + 0.02);
    };
    switch (kind) {
      case 'boom': noise(700, 1800, 60, 'lowpass', 0.5); tone(120, 35, 500, 'sine', 0.25); break;           // explosion
      case 'shot': noise(120, 4000, 600, 'bandpass', 0.22); tone(420, 120, 90, 'square', 0.03); break;     // gunshot / cannon
      case 'pew': tone(1200, 300, 110, 'square', 0.04); break;                                              // light shot
      case 'thud': noise(140, 900, 100, 'lowpass', 0.35); tone(180, 60, 140, 'sine', 0.12); break;          // body hit / bump
      case 'tick': tone(1800, 1600, 30, 'triangle', 0.04); break;                                           // small bounce
      case 'pick': tone(660, 660, 80, 'triangle', 0.06); tone(990, 990, 120, 'triangle', 0.06, 0.07); break; // pickup
      case 'coin': tone(988, 988, 60, 'square', 0.04); tone(1319, 1319, 160, 'square', 0.04, 0.06); break;
      case 'power': tone(300, 1200, 300, 'sawtooth', 0.04); break;                                          // power-up
      case 'lose': tone(400, 90, 700, 'sawtooth', 0.06); break;
      case 'win': [523, 659, 784, 1047].forEach((f, i) => tone(f, f, 180, 'triangle', 0.07, i * 0.11)); break;
      case 'whoosh': noise(250, 600, 3000, 'bandpass', 0.15); break;
      case 'capture': [392, 523, 659].forEach((f, i) => tone(f, f, 140, 'square', 0.04, i * 0.09)); break;
    }
  } catch (e) {}
}
