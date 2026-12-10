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

function loop(step) {
  let last = performance.now();
  // one bad frame must never stop the game: report it and keep going
  function f(now) { const dt = Math.min(0.05, (now - last) / 1000); last = now; try { step(dt); } catch (e) { console.error(e); } requestAnimationFrame(f); }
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
