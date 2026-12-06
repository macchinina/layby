// Burraco (classic Italian rules) — the rules and a computer player. No drawing here: used by burraco.html and by tests.
// 108 cards: two French decks + 4 jokers. 2s ("pinelle") and jokers are wild; at most one wild per meld.
// 11 cards each, two "pozzetti" of 11. A burraco is a meld of 7+ cards: clean (no wild) 200, dirty 100.
// Close (+100) only after your side has taken a pozzetto and made a burraco, by discarding your last card.
// Card points: joker 30, 2 20, ace 15, K-8 10, 7-3 5. Hand end: melds + bonuses − cards left in hand − 100 without pozzetto.
(function (root) {
  const JOKER = 4;
  const RANKS = ['', 'A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K'];
  const SUITS = ['♥', '♦', '♣', '♠', '🃏'];

  function newDeck() {
    const d = []; let id = 0;
    for (let k = 0; k < 2; k++) for (let s = 0; s < 4; s++) for (let r = 1; r <= 13; r++) d.push({ id: id++, s, r });
    for (let k = 0; k < 4; k++) d.push({ id: id++, s: JOKER, r: 0 });
    return d;
  }
  function shuffle(a, rnd) { rnd = rnd || Math.random; for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(rnd() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; }
  const isJoker = c => c.s === JOKER;
  const canBeWild = c => c.s === JOKER || c.r === 2;
  function pts(c) { if (c.s === JOKER) return 30; if (c.r === 2) return 20; if (c.r === 1) return 15; if (c.r >= 8) return 10; return 5; }
  const name = c => c.s === JOKER ? '🃏' : RANKS[c.r] + SUITS[c.s];

  /**
   * Is this a valid meld? Returns {type:'set'|'seq', order, wild:card|null, clean} or null.
   * Sequences: same suit, consecutive, ace low (A-2-3) or high (Q-K-A), no wrap; a 2 of the suit may stand as itself.
   * Sets: 3+ of the same rank (3 to K or A). At most one wild in either.
   */
  function analyze(cards) {
    if (!cards || cards.length < 3) return null;
    return asSet(cards) || asSeq(cards);
  }
  function asSet(cards) {
    const wilds = cards.filter(canBeWild), nat = cards.filter(c => !canBeWild(c));
    if (wilds.length > 1 || nat.length < 2) return null;
    if (!nat.every(c => c.r === nat[0].r)) return null;
    return { type: 'set', order: nat.concat(wilds), wild: wilds[0] || null, clean: wilds.length === 0 };
  }
  function asSeq(cards) {
    const jokers = cards.filter(isJoker);
    const others = cards.filter(c => !isJoker(c));
    if (jokers.length > 1) return null;
    // the suit: from cards that are not 2s; if all are 2s it can't be a sequence
    const non2 = others.filter(c => c.r !== 2);
    if (non2.length === 0) return null;
    const suit = non2[0].s;
    if (!non2.every(c => c.s === suit)) {
      return null;
    }
    const twos = others.filter(c => c.r === 2);
    // Each 2 is either natural (same suit, rank 2) or the one wild. Try all choices (there are at most a few 2s).
    const n2 = twos.length; let best = null;
    for (let mask = 0; mask < (1 << n2); mask++) {
      const nat = non2.slice(), wild = jokers.slice();
      let ok = true;
      for (let i = 0; i < n2; i++) {
        if (mask & (1 << i)) { if (twos[i].s !== suit) { ok = false; break; } nat.push(twos[i]); } else wild.push(twos[i]);
      }
      if (!ok || wild.length > 1) continue;
      for (const aceHigh of [false, true]) {
        const rank = c => (c.r === 1 && aceHigh) ? 14 : c.r;
        const rs = nat.map(rank).sort((a, b) => a - b);
        if (new Set(rs).size !== rs.length) continue;
        if (aceHigh && rs.includes(2)) continue;
        const lo = rs[0], hi = rs[rs.length - 1], gaps = hi - lo + 1 - rs.length;
        if (gaps > wild.length) continue;
        const maxR = aceHigh ? 14 : 13, minR = aceHigh ? 3 : 1;
        if (lo < minR || hi > maxR) continue;
        let start = lo, end = hi;
        if (gaps === 0 && wild.length === 1) { if (hi < maxR) end = hi + 1; else if (lo > minR) start = lo - 1; else continue; }
        // order the cards
        const byRank = new Map(nat.map(c => [rank(c), c]));
        const order = []; let w = wild[0] || null, wildAt = -1;
        for (let r = start; r <= end; r++) { if (byRank.has(r)) order.push(byRank.get(r)); else { order.push(w); wildAt = r; } }
        const res = { type: 'seq', order, wild: wild[0] || null, clean: wild.length === 0, suit, start, end, wildAt };
        // prefer the reading with no wild, then natural 2s
        if (!best || (best.wild && !res.wild)) best = res;
      }
    }
    return best;
  }

  const teamOf = (G, seat) => G.n === 4 ? seat % 2 : seat;
  const partners = (G, team) => G.n === 4 ? [team, team + 2] : [team];
  const hasBurraco = (G, team) => G.melds[team].some(m => m.cards.length >= 7);
  const canClose = (G, team) => G.pozzTaken[team] && hasBurraco(G, team);
  const pozzAvailable = (G, team) => !G.pozzTaken[team] && G.pozz.length > 0;

  function createGame(n, opts) {
    opts = opts || {};
    const rnd = opts.rnd || Math.random;
    const deck = shuffle(newDeck(), rnd);
    const hands = []; for (let i = 0; i < n; i++) hands.push(deck.splice(0, 11));
    const pozz = [deck.splice(0, 11), deck.splice(0, 11)];
    const teams = n === 4 ? 2 : n;
    return {
      n, hands, deck, pile: [deck.pop()], pozz, pozzTaken: Array(teams).fill(false), melds: Array.from({ length: teams }, () => []),
      turn: opts.first || 0, phase: 'draw', over: null, last: '', moves: 0,
    };
  }

  function sortHand(h) {
    const key = c => c.s === JOKER ? 999 : c.r === 2 ? 900 + c.s : c.s * 20 + (c.r === 1 ? 14 : c.r);
    return h.sort((a, b) => key(a) - key(b) || a.id - b.id);
  }

  /** Can [seat] end its play with [left] cards in hand (after a meld/attach)? */
  function leaveOk(G, seat, left, makesBurraco) {
    const t = teamOf(G, seat);
    if (left === 0) return pozzAvailable(G, t);          // take the pozzetto "in volo"
    // the last card will be discarded to close: fine if the side can close, counting a burraco made by this very play
    if (left === 1) return pozzAvailable(G, t) || canClose(G, t) || (G.pozzTaken[t] && !!makesBurraco);
    return true;
  }

  function takeCards(hand, ids) {
    const out = [];
    for (const id of ids) { const i = hand.findIndex(c => c.id === id); if (i < 0) return null; out.push(hand[i]); }
    if (new Set(ids).size !== ids.length) return null;
    return out;
  }
  function removeCards(hand, cards) { for (const c of cards) hand.splice(hand.findIndex(x => x.id === c.id), 1); }

  function takePozzetto(G, seat) {
    const t = teamOf(G, seat);
    G.hands[seat] = G.pozz.pop(); G.pozzTaken[t] = true;
    sortHand(G.hands[seat]);
  }

  function endHand(G, closedBy) {
    G.over = { closedBy, scores: score(G, closedBy) };
    G.phase = 'over';
  }

  /** One move. a = {t:'draw'|'pile'|'meld'|'attach'|'discard', cards:[ids], meld:index, card:id}. Returns {ok, err}. */
  function act(G, seat, a) {
    if (G.over) return { ok: false, err: 'over' };
    if (seat !== G.turn) return { ok: false, err: 'turn' };
    const hand = G.hands[seat], t = teamOf(G, seat);
    switch (a.t) {
      case 'draw': {
        if (G.phase !== 'draw') return { ok: false, err: 'phase' };
        if (G.deck.length === 0) { endHand(G, null); return { ok: true, ended: true }; }
        hand.push(G.deck.pop()); sortHand(hand); G.phase = 'play'; G.last = 'draw'; G.drewPile = false; G.moves++;
        return { ok: true };
      }
      case 'pile': {
        if (G.phase !== 'draw') return { ok: false, err: 'phase' };
        if (!G.pile.length) return { ok: false, err: 'empty' };
        hand.push(...G.pile.splice(0)); sortHand(hand); G.phase = 'play'; G.last = 'pile'; G.drewPile = true; G.moves++;
        return { ok: true };
      }
      case 'meld': {
        if (G.phase !== 'play') return { ok: false, err: 'phase' };
        const cs = takeCards(hand, a.cards || []); if (!cs) return { ok: false, err: 'cards' };
        const m = analyze(cs); if (!m) return { ok: false, err: 'invalid' };
        if (!leaveOk(G, seat, hand.length - cs.length, m.order.length >= 7)) return { ok: false, err: 'keep' };
        removeCards(hand, cs);
        G.melds[t].push({ cards: m.order, type: m.type, clean: m.clean });
        if (hand.length === 0) takePozzetto(G, seat);
        return { ok: true };
      }
      case 'attach': {
        if (G.phase !== 'play') return { ok: false, err: 'phase' };
        const meld = G.melds[t][a.meld]; if (!meld) return { ok: false, err: 'meld' };
        const cs = takeCards(hand, a.cards || []); if (!cs || !cs.length) return { ok: false, err: 'cards' };
        const all = meld.cards.concat(cs);
        let m = analyze(all);
        if (m && m.type !== meld.type) m = meld.type === 'set' ? asSet(all) : asSeq(all);
        if (!m) return { ok: false, err: 'invalid' };
        if (!leaveOk(G, seat, hand.length - cs.length, m.order.length >= 7)) return { ok: false, err: 'keep' };
        removeCards(hand, cs);
        meld.cards = m.order; meld.clean = m.clean;
        if (hand.length === 0) takePozzetto(G, seat);
        return { ok: true };
      }
      case 'discard': {
        if (G.phase !== 'play') return { ok: false, err: 'phase' };
        const i = hand.findIndex(c => c.id === a.card); if (i < 0) return { ok: false, err: 'cards' };
        if (hand.length === 1 && !pozzAvailable(G, t)) {
          if (!canClose(G, t)) return { ok: false, err: 'keep' };
          if (canBeWild(hand[0]) && G.pile.length >= 0) { /* closing on a wild is allowed here, to never get stuck */ }
        }
        const c = hand.splice(i, 1)[0]; G.pile.push(c);
        (G.lastDisc = G.lastDisc || {})[seat] = c.id;
        if (hand.length === 0) {
          if (pozzAvailable(G, t)) takePozzetto(G, seat);
          else { endHand(G, seat); return { ok: true, ended: true }; }
        }
        G.turn = (G.turn + 1) % G.n; G.phase = 'draw'; G.last = 'discard';
        if (G.deck.length === 0) { endHand(G, null); return { ok: true, ended: true }; }
        return { ok: true };
      }
    }
    return { ok: false, err: 'unknown' };
  }

  function score(G, closedBy) {
    const teams = G.melds.length, out = [];
    for (let t = 0; t < teams; t++) {
      let melds = 0, bonus = 0, burraco = 0;
      for (const m of G.melds[t]) {
        for (const c of m.cards) melds += pts(c);
        if (m.cards.length >= 7) { bonus += m.clean ? 200 : 100; burraco++; }
      }
      let inHand = 0; for (const s of partners(G, t)) for (const c of G.hands[s]) inHand += pts(c);
      const close = closedBy != null && teamOf(G, closedBy) === t ? 100 : 0;
      const noPozz = G.pozzTaken[t] ? 0 : -100;
      out.push({ melds, bonus, burraco, close, inHand: -inHand, noPozz, total: melds + bonus + close - inHand + noPozz });
    }
    return out;
  }

  // ---------------- computer player ----------------
  // Plays a whole turn for [seat]: draws, melds, attaches, discards (or closes).
  function usefulFor(card, hand) {
    if (canBeWild(card)) return 100;
    let u = 0;
    for (const c of hand) {
      if (c.id === card.id || canBeWild(c)) continue;
      if (c.r === card.r) u += 3;
      if (c.s === card.s) { const d = Math.abs(c.r - card.r); if (d === 1) u += 3; else if (d === 2) u += 1.5; }
    }
    return u;
  }
  function attachable(G, team, card) {
    return G.melds[team].some(m => { const r = analyze(m.cards.concat([card])); return r && r.type === m.type; });
  }
  /** Does the pile's top card make a natural meld with two cards from the hand? */
  function meldsWithTop(top, hand) {
    const nat = hand.filter(c => !canBeWild(c));
    for (let i = 0; i < nat.length; i++) for (let j = i + 1; j < nat.length; j++) {
      const m = analyze([top, nat[i], nat[j]]); if (m && m.clean) return true;
    }
    return false;
  }
  function bestNaturalMelds(hand) {
    const found = [];
    const nat = hand.filter(c => !canBeWild(c));
    // sets
    const byRank = {};
    for (const c of nat) (byRank[c.r] = byRank[c.r] || []).push(c);
    for (const r in byRank) if (byRank[r].length >= 3) found.push(byRank[r].slice(0, Math.min(byRank[r].length, 8)));
    // sequences: per suit, runs of distinct ranks (ace low and high)
    for (let s = 0; s < 4; s++) {
      const cs = nat.filter(c => c.s === s);
      const byR = new Map(); for (const c of cs) if (!byR.has(c.r)) byR.set(c.r, c);
      for (const aceHigh of [false, true]) {
        const ranks = [...byR.keys()].map(r => r === 1 && aceHigh ? 14 : r).sort((a, b) => a - b);
        let run = [];
        const flush = () => { if (run.length >= 3) found.push(run.map(r => byR.get(r === 14 ? 1 : r))); run = []; };
        for (const r of ranks) { if (run.length && r !== run[run.length - 1] + 1) flush(); run.push(r); }
        flush();
      }
    }
    // longest first
    return found.sort((a, b) => b.length - a.length);
  }
  function oneWildMelds(hand) {
    const wild = hand.find(canBeWild); if (!wild) return [];
    const nat = hand.filter(c => !canBeWild(c)); const out = [];
    for (let i = 0; i < nat.length; i++) for (let j = i + 1; j < nat.length; j++) {
      const a = nat[i], b = nat[j];
      if (a.r === b.r && a.s !== b.s || (a.r === b.r)) out.push([a, b, wild]);
      else if (a.s === b.s && Math.abs(a.r - b.r) <= 2 && a.r !== b.r) out.push([a, b, wild]);
    }
    return out.filter(m => analyze(m));
  }

  function cpuTurn(G, seat) {
    const t = teamOf(G, seat), opp = G.melds.length === 2 ? 1 - t : null;
    // 1. draw: take the pile if its top card fits something, or if it's big and helps
    if (G.phase === 'draw') {
      const top = G.pile[G.pile.length - 1], hand = G.hands[seat];
      let take = false;
      const mine = G.lastDisc && G.lastDisc[seat] === (top && top.id);
      if (top && !mine) {
        if (canBeWild(top)) take = G.pile.length <= 6;
        else if (attachable(G, t, top)) take = true;
        else take = meldsWithTop(top, hand);
      }
      const r = act(G, seat, { t: take ? 'pile' : 'draw' });
      if (G.over) return;
      if (!r.ok) act(G, seat, { t: 'draw' });
      if (G.over) return;
    }
    // 2. meld and attach, a few rounds
    for (let guard = 0; guard < 30 && !G.over && G.turn === seat && G.phase === 'play'; guard++) {
      const hand = G.hands[seat]; let did = false;
      for (const m of bestNaturalMelds(hand)) { if (act(G, seat, { t: 'meld', cards: m.map(c => c.id) }).ok) { did = true; break; } }
      if (did) continue;
      // attach natural cards
      outer: for (const c of hand.filter(c => !canBeWild(c))) {
        for (let i = 0; i < G.melds[t].length; i++) if (act(G, seat, { t: 'attach', meld: i, cards: [c.id] }).ok) { did = true; break outer; }
      }
      if (did) continue;
      // a wild: to make a dirty burraco out of a 6, to start a meld when it helps, or to attach when the hand is big
      const wild = hand.find(canBeWild);
      if (wild) {
        for (let i = 0; i < G.melds[t].length && !did; i++) {
          const m = G.melds[t][i];
          if (m.clean && m.cards.length === 6 && hasBurraco(G, t)) continue; // keep a chance at a clean one if a burraco already exists
          if ((m.cards.length === 6 || hand.length > 9) && act(G, seat, { t: 'attach', meld: i, cards: [wild.id] }).ok) did = true;
        }
        if (!did && (hand.length > 6 || G.pozzTaken[t])) for (const m of oneWildMelds(hand)) if (act(G, seat, { t: 'meld', cards: m.map(c => c.id) }).ok) { did = true; break; }
      }
      if (!did) break;
    }
    if (G.over || G.turn !== seat || G.phase !== 'play') return;
    // 3. discard: the least useful card, avoiding cards the other side can use
    const hand = G.hands[seat];
    const cand = hand.slice().sort((a, b) => {
      const va = usefulFor(a, hand) + (opp != null && attachable(G, opp, a) ? 8 : 0) + (canBeWild(a) ? 50 : 0) - pts(a) / 20;
      const vb = usefulFor(b, hand) + (opp != null && attachable(G, opp, b) ? 8 : 0) + (canBeWild(b) ? 50 : 0) - pts(b) / 20;
      return va - vb;
    });
    for (const c of cand) if (act(G, seat, { t: 'discard', card: c.id }).ok) return;
    // nothing could be discarded (e.g. a single card that can't close): take a meld back? Never happens with the keep rule; end the hand.
    endHand(G, null);
  }

  /** What one seat sees: its own hand, the others' card counts, all melds, pile, deck, pozzetti, scores. */
  function view(G, seat) {
    const t = teamOf(G, seat), teams = G.melds.length;
    return {
      n: G.n, seat, team: t, hand: G.hands[seat].map(c => ({ id: c.id, s: c.s, r: c.r })),
      counts: G.hands.map(h => h.length), turn: G.turn, phase: G.phase,
      melds: G.melds.map(ms => ms.map(m => ({ cards: m.cards.map(c => ({ s: c.s, r: c.r })), clean: m.clean, type: m.type }))),
      pile: G.pile.slice(-6).map(c => ({ s: c.s, r: c.r })), pileCount: G.pile.length, deck: G.deck.length,
      pozz: G.pozz.length, pozzTaken: G.pozzTaken.slice(), canClose: canClose(G, t), burraco: hasBurraco(G, t),
      over: G.over ? { closedBy: G.over.closedBy, scores: G.over.scores } : null, teams,
    };
  }

  const API = { newDeck, shuffle, analyze, asSet, asSeq, pts, name, canBeWild, createGame, act, cpuTurn, score, view, teamOf, canClose, sortHand, RANKS, SUITS, JOKER };
  if (typeof module !== 'undefined' && module.exports) module.exports = API; else root.BR = API;
})(this);
