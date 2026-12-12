// Layby games: shared helpers. The phone is the controller; Layby calls L.input(...) whenever it changes.
const L = {
  x: 0, y: 0, a: false, b: false,        // stick or tilt (-1..1), buttons
  _a: false, _b: false, _dir: '', _dirAt: 0,
  _pa: false, _pb: false,                // a press seen since the last tapA()/tapB(), even if already released
  input(x, y, a, b) { if (a && !this.a) this._pa = true; if (b && !this.b) this._pb = true; this.x = x; this.y = y; this.a = a; this.b = b; },
  // true once per press (a tap quicker than one frame still counts)
  tapA() { const t = this._pa || (this.a && !this._a); this._pa = false; this._a = this.a; return t; },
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
  best(key, v) { // high score kept on the phone
    if (v > 0) try { window.LaybyGame && LaybyGame.score && LaybyGame.score(key, Math.round(v)); } catch (e) {} // the world boards keep each finished game's score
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
function startGame() { if (!L.waiting) return; L.waiting = false; beep(660, 90, 'triangle', 0.07); setTimeout(() => beep(990, 140, 'triangle', 0.07), 90); try { LaybyGame.started && LaybyGame.started(); } catch (e) {} }
addEventListener('pointerdown', () => { if (L.waiting && performance.now() - (TITLE ? TITLE.t0 : 0) > 400) startGame(); }, true);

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
  if (T.modes) {
    ctx.font = `600 ${H * 0.045}px system-ui, sans-serif`;
    const mw = Math.min(tw, ctx.measureText(T.modes).width + H * 0.08);
    ctx.fillStyle = 'rgba(255,255,255,0.1)'; rr(tx + tw / 2 - mw / 2, H * 0.4, mw, H * 0.085, H * 0.0425); ctx.fill();
    txt(T.modes, tx + tw / 2, H * 0.4 + H * 0.0425, H * 0.045, '#cfd8ff', 'center', false);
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
      if (L.waiting) { if (L.tapA()) startGame(); else drawTitle(now / 1000); }
      else step(dt);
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
