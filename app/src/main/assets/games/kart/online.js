// Layby Grand Prix online: a lobby, then one room per race (up to 4 phones).
// Every phone drives its own kart and tells the room where it is about ten times a second. The host also drives the
// computer karts, hands out the pickups and announces the final order. If a player goes, their kart carries on with a
// computer driver; if the host goes, the next player in the room takes over. Nothing is stored anywhere.
'use strict';
const Q = new URLSearchParams(location.search);
if (Q.get('net')) NET.url = Q.get('net'); // tests only
const ME = { id: Q.get('pid') || ('p' + Math.random().toString(36).slice(2, 10)), name: (Q.get('name') || 'Player').slice(0, 16) };
const WITH = Q.get('with'), HOSTP = Q.get('host') === '1';
let blocked = []; try { blocked = JSON.parse(localStorage.getItem('blocked') || '[]'); } catch (_) {}

const ON = {
  state: 'off', lobby: null, room: null, roomId: '', players: [], roster: [], trk: 0, diff: 1, inv: null, out: null, outAt: 0, seen: {}, goneT: {}, toast: '', toastT: 0,
  autoDone: false, auto: 0, joinAt: 0, helloAt: 0, sendAt: 0, resSent: false, net: null,
  say(s, t) { this.toast = s; this.toastT = t || 3; },
  host() { return this.roster.length > 0 && this.roster[0].id === ME.id; },
  status(s) { if (this.lobby) this.lobby.track({ name: ME.name, status: s, room: this.roomId, n: this.roster.length, v: 1 }); },

  enter() {
    if (this.lobby) return; this.state = 'lobby'; this.players = [];
    this.lobby = NET.channel('layby-lobby-kart', ME.id, {
      onPresence: p => {
        this.players = Object.entries(p).filter(([k, m]) => k !== ME.id && !blocked.includes(k) && m && m.name).map(([k, m]) => ({ id: k, name: String(m.name).slice(0, 16), status: m.status, room: m.room, n: m.n | 0 }));
        this.players.sort((a, b) => a.name.localeCompare(b.name));
        // started from a friend's ping: the one who pinged opens a room and invites as soon as the friend shows up
        const fr = WITH && HOSTP && !this.autoDone && this.state === 'lobby' && this.players.find(x => x.id === WITH && x.status === 'free');
        if (fr) { this.autoDone = true; this.open(fr); }
      },
      onBroadcast: (ev, m) => {
        if (m.to !== ME.id || blocked.includes(m.from)) return;
        if (ev === 'invite') {
          if (WITH && !HOSTP && m.from === WITH && this.state === 'lobby') { this.inv = m; this.accept(true); }
          else if (this.state === 'lobby' && !this.inv) { this.inv = m; L.rumble(150); beep(660, 120, 'triangle'); }
          else this.lobby.broadcast('reply', { to: m.from, from: ME.id, ok: false });
        }
        if (ev === 'cancel' && this.inv && this.inv.from === m.from) this.inv = null;
        if (ev === 'reply' && this.out && m.from === this.out.id && !m.ok) { this.say(kf(KT.declined, this.out.name)); this.out = null; }
      },
    });
    this.status('free');
  },
  accept(ok) {
    const m = this.inv; if (!m) return; this.inv = null;
    this.lobby.broadcast('reply', { to: m.from, from: ME.id, ok });
    if (ok) this.join(m.room);
  },
  // open a room as its host, optionally inviting someone from the lobby
  open(p) {
    this.roomId = ME.id.slice(0, 6) + Date.now().toString(36); this.roster = [{ id: ME.id, name: ME.name, ch: prefs.ch }]; this.trk = prefs.trk || 0; this.diff = prefs.diff;
    this.state = 'room'; this.auto = 0; this.openRoom(); this.status('host');
    if (p) { this.out = { id: p.id, name: p.name }; this.outAt = performance.now(); this.lobby.broadcast('invite', { to: p.id, from: ME.id, fromName: ME.name, game: 'kart', room: this.roomId }); }
  },
  join(id) { this.roomId = id; this.roster = []; this.state = 'joining'; this.joinAt = performance.now(); this.helloAt = 0; this.openRoom(); this.status('busy'); },
  openRoom() {
    this.seen = {}; this.goneT = {};
    this.room = NET.channel('layby-kart-' + this.roomId, ME.id, {
      onJoined: () => { if (this.host()) this.sendRoster(); else this.hello(); },
      onBroadcast: (ev, m) => this.msg(ev, m),
      onPresence: p => { for (const k in p) this.seen[k] = 1; this.watch(); },
    });
    this.room.track({ name: ME.name, ch: prefs.ch });
  },
  // who of the room is still reachable? a short signal drop is not leaving: wait 20 seconds before giving the kart away
  watch() {
    if (!this.room) return; const p = this.room.presence;
    for (const r of this.roster) {
      if (r.id === ME.id) continue;
      if (p[r.id]) { clearTimeout(this.goneT[r.id]); this.goneT[r.id] = null; }
      else if (this.seen[r.id] && !this.goneT[r.id]) { const id = r.id; this.goneT[id] = setTimeout(() => { this.goneT[id] = null; if (this.room && !this.room.presence[id]) this.drop(id); }, 20000); }
    }
  },
  hello() { this.helloAt = performance.now(); this.room.broadcast('hello', { id: ME.id, name: ME.name, ch: prefs.ch }); },
  sendRoster() { this.room.broadcast('roster', { r: this.roster, trk: this.trk, diff: this.diff }); },
  leaveRoom() {
    clearTimeout(this.goT); this.goT = 0;
    for (const k in this.goneT) clearTimeout(this.goneT[k]);
    if (this.room) { this.room.broadcast('bye', { id: ME.id }); this.room.leave(); this.room = null; }
    if (this.out && this.lobby) this.lobby.broadcast('cancel', { to: this.out.id, from: ME.id });
    this.roster = []; this.roomId = ''; this.out = null; this.auto = 0; this.state = this.lobby ? 'lobby' : 'off'; this.status('free');
  },
  leave() { if (this.room) this.leaveRoom(); if (this.lobby) { this.lobby.leave(); this.lobby = null; } this.state = 'off'; this.inv = null; },

  // someone left (said bye, or has been unreachable for 20 seconds)
  drop(id) {
    const i = this.roster.findIndex(r => r.id === id); if (i < 0) return;
    const who = this.roster[i], wasHost = i === 0; this.roster.splice(i, 1); this.say(kf(KT.left, who.name));
    if (race && race.mode === 'online') { const k = race.karts.find(q => q.id === id); if (k) { k.human = false; k.ai = true; k.id = ''; k.tx = k.x; } }
    if (this.host()) {
      if (race && race.mode === 'online') for (const k of race.karts) if (!k.human && k.remote) { k.remote = false; k.tx = k.x; k.pd = k.dist; if (k.fl & 16) k.fin = true; }
      if (wasHost) this.say(KT.youHost, 4);
      if (this.state === 'room') { this.sendRoster(); this.status('host'); }
    }
  },

  msg(ev, m) {
    const host = this.host(), R = race && race.mode === 'online' ? race : null;
    if (ev === 'hello' && host) {
      if (!this.roster.find(r => r.id === m.id)) {
        if (this.roster.length >= 4 || this.state !== 'room') { this.room.broadcast('full', { to: m.id }); return; }
        this.roster.push({ id: m.id, name: String(m.name).slice(0, 16), ch: (m.ch | 0) % CHARS.length }); this.say(kf(KT.joined, m.name)); beep(700, 90, 'triangle');
        if (this.out && this.out.id === m.id) this.out = null;
        if (WITH && m.id === WITH) this.auto = 6;
      }
      this.sendRoster(); this.status('host');
    }
    else if (ev === 'roster') { this.roster = m.r || []; this.trk = m.trk | 0; this.diff = m.diff | 0; if (this.state === 'joining') this.state = 'room'; this.watch(); }
    else if (ev === 'full' && m.to === ME.id) { this.leaveRoom(); this.say(KT.full); }
    else if (ev === 'go') this.begin(m);
    else if (ev === 'bye') this.drop(m.id);
    else if (!R) return;
    else if (ev === 'k') { for (const a of m.k) { const k = R.karts[a[0]]; if (!k || !k.remote) continue; if (!k.key) { k.key = 1; k.dist = a[1]; k.x = a[2]; } k.nd = a[1]; k.nx = a[2]; k.nv = a[3]; k.fl = a[4]; } }
    else if (ev === 'pick' && host) { const k = R.karts[m.s], b = R.boxes[m.b]; if (!k || !b) return; b.t = R.t + 5; this.room.broadcast('box', { b: m.b, s: m.s, k: pickKind(R, k) }); }
    else if (ev === 'box') { const b = R.boxes[m.b]; if (b) b.t = R.t + 5; const me = R.me; if (me && m.s === me.slot && m.k) { if (me.roul > 0) me.pend = m.k; else if (!me.item) me.item = m.k; } }
    else if (ev === 'haz') addHaz(R, m.id, m.kind, m.a, m.x, m.o, m.tg, m.v);
    else if (ev === 'hit') { const h = R.haz.find(q => q.on && q.id === m.id); if (h) h.on = false; }
    else if (ev === 'fin') { const k = R.karts[m.s]; if (k && k.remote && !k.fin) { k.fin = true; k.finT = m.t; k.best = m.b; if (R.firstFin < 0) R.firstFin = R.t; } }
    else if (ev === 'res') { R.result = m.o; }
  },

  // host: line everyone up (computer drivers in front, players behind) and give the start
  start() {
    const used = this.roster.map(r => r.ch), pool = CHARS.map((_, i) => i).filter(i => !used.includes(i)), r = rng(Date.now() & 0xffff), grid = [];
    for (let i = pool.length - 1; i > 0; i--) { const j = r() * (i + 1) | 0; [pool[i], pool[j]] = [pool[j], pool[i]]; }
    for (let i = 0; i < 8 - this.roster.length; i++) { const ch = pool[i % pool.length]; grid.push({ ch, name: CHARS[ch].name, id: '' }); }
    const hum = this.roster.slice().sort(() => r() - 0.5); for (const h of hum) grid.push({ ch: h.ch, name: h.name, id: h.id });
    const m = { trk: this.trk, diff: this.diff, grid, seed: Date.now() & 0xffff };
    if (this.goT) return; // A pressed twice
    this.room.broadcast('go', m); this.auto = 0; this.status('busy'); this.goT = setTimeout(() => { this.goT = 0; this.begin(m); }, 120);
  },
  begin(m) {
    // Left the room meanwhile, or a race we're not in: stay out of it (it would freeze on a missing player).
    if (!this.room || !m.grid || !m.grid.some(g => g.id === ME.id)) return;
    const host = this.host();
    this.state = 'race'; this.resSent = false; this.sendAt = 0;
    startRace({ track: m.trk, mode: 'online', diff: m.diff, seed: m.seed, grid: m.grid.map(g => ({ ch: g.ch, name: g.name, human: !!g.id, me: g.id === ME.id, id: g.id, remote: g.id ? g.id !== ME.id : !host })) });
    const room = this.room, self = this;
    race.net = { get host() { return self.host(); },
      pick(k, b) { room.broadcast('pick', { s: k.slot, b }); },
      box(b, k) { room.broadcast('box', { b, s: k ? k.slot : -1, k: 0 }); },
      haz(h) { room.broadcast('haz', { id: h.id, kind: h.kind, a: Math.round(h.kind === 2 ? h.z : h.dist), x: +h.x.toFixed(3), o: h.owner, tg: h.tg, v: Math.round(h.v) }); },
      hit(h, k) { room.broadcast('hit', { id: h.id, s: k.slot }); },
      fin(k) { room.broadcast('fin', { s: k.slot, t: +k.finT.toFixed(3), b: +k.best.toFixed(3) }); } };
  },
  backToRoom() { this.state = 'room'; this.auto = 0; if (this.host()) { this.sendRoster(); this.status('host'); } },

  tick(dt) {
    const now = performance.now();
    if (this.toastT > 0) this.toastT -= dt;
    if (this.state === 'joining') { if (now - this.helloAt > 2000 && this.room && this.room.joined) this.hello(); if (now - this.joinAt > 9000) { this.leaveRoom(); this.say(KT.full); } }
    if (this.out && now - this.outAt > 25000) { this.say(kf(KT.noReply, this.out.name)); this.lobby.broadcast('cancel', { to: this.out.id, from: ME.id }); this.out = null; }
    if (this.state === 'room' && this.auto > 0 && this.host()) { this.auto -= dt; if (this.auto <= 0) this.start(); }
    const R = race && race.mode === 'online' ? race : null;
    if (R && this.room && (this.state === 'race')) {
      if (now - this.sendAt > 95) { // where my karts are
        this.sendAt = now; const a = [];
        for (const k of R.karts) if (!k.remote) a.push([k.slot, Math.round(k.dist), +k.x.toFixed(3), Math.round(k.v), (k.spin > 0 ? 1 : 0) | (k.boost > 0 || k.mt > 0 ? 2 : 0) | (k.shield > 0 ? 4 : 0) | (k.drift > 0.15 ? 8 : 0) | (k.fin ? 16 : 0) | (k.off ? 32 : 0)]);
        this.room.broadcast('k', { k: a });
      }
      if (this.host() && !this.resSent && R.firstFin >= 0 && (R.karts.every(k => !k.human || k.fin) || R.t - R.firstFin > 35)) { this.resSent = true; R.result = classify(R); this.room.broadcast('res', { o: R.result }); }
      if (!R.result && R.me && R.me.fin && R.t - R.me.finT > 50) R.result = classify(R); // the host never answered
    }
  },
};
window.onLaybyExit = () => { try { ON.leave(); } catch (_) {} };
