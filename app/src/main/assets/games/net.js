// Layby online play: a small client for Supabase Realtime (Phoenix channels over a WebSocket).
// Channels carry only game moves, presence (who is online) and preset reactions. Nothing is stored.
const NET = {
  url: 'wss://lbxoiugztewxuozsrwda.supabase.co/realtime/v1/websocket?apikey=sb_publishable_zKf-Ah1pA7b2AJJQQk-iZw_IglNZfkS&vsn=1.0.0',
  ws: null, ref: 0, channels: {}, open: false, onStatus: null, _hb: null, _queue: [],
  connect() {
    if (this.ws && this.ws.readyState <= 1) return;
    this.ws = new WebSocket(this.url);
    this.ws.onopen = () => {
      this.open = true; this.status('online');
      this._last = Date.now();
      this._hb = setInterval(() => {
        // a socket that went silent (no reply to the last heartbeat) is dead even if it looks open: start again
        if (Date.now() - this._last > 60000) { try { this.ws.close(); } catch (e) {} return; }
        this.send({ topic: 'phoenix', event: 'heartbeat', payload: {} });
      }, 25000);
      // Joins and presence are redone per channel below; channel messages wait for their channel's join.
      this._queue = this._queue.filter(m => m.topic === 'phoenix' ? false : !m.topic.startsWith('realtime:'));
      for (const ch of Object.values(this.channels)) ch._join();
      this._queue.splice(0).forEach(m => this.send(m));
    };
    this.ws.onclose = () => { this.open = false; for (const ch of Object.values(this.channels)) ch.joined = false; clearInterval(this._hb); this.status('offline'); if (Object.keys(this.channels).length) setTimeout(() => this.connect(), 3000); }; // no channel left: stay offline
    this.ws.onerror = () => {};
    this.ws.onmessage = e => {
      this._last = Date.now();
      let m; try { m = JSON.parse(e.data); } catch (_) { return; }
      const ch = this.channels[m.topic]; if (ch) ch._msg(m);
    };
  },
  status(s) { if (this.onStatus) this.onStatus(s); },
  send(m) {
    m.ref = String(++this.ref);
    if (this.open && this.ws.readyState === 1) this.ws.send(JSON.stringify(m)); else this._queue.push(m);
    return m.ref;
  },
  /** A channel: handlers.onBroadcast(event, payload), handlers.onPresence(state map key -> meta) */
  channel(name, key, handlers) {
    const topic = 'realtime:' + name;
    const ch = {
      topic, key, handlers, joinRef: null, presence: {}, meta: null, joined: false, pending: [],
      _join() {
        this.joined = false;
        this.joinRef = NET.send({ topic, event: 'phx_join', payload: { config: { broadcast: { self: false, ack: false }, presence: { key: this.key }, private: false } } });
        this.joinRefSent = this.joinRef;
      },
      _msg(m) {
        if (m.event === 'phx_reply' && m.ref === this.joinRefSent && m.payload && m.payload.status === 'ok') {
          this.joined = true;
          if (this.meta) this.track(this.meta);
          this.pending.splice(0).forEach(([ev, p]) => this.broadcast(ev, p));
          if (handlers.onJoined) handlers.onJoined();
        }
        else if (m.event === 'broadcast' && m.payload) { if (handlers.onBroadcast) handlers.onBroadcast(m.payload.event, m.payload.payload || {}); }
        else if (m.event === 'presence_state') { this.presence = {}; this._refs = {}; for (const [k, v] of Object.entries(m.payload || {})) this._add(k, v); this._p(); }
        else if (m.event === 'presence_diff') {
          // someone is here while at least one of their connections is (a reconnect can leave first, join after)
          for (const [k, v] of Object.entries((m.payload || {}).leaves || {})) {
            const set = this._refs[k]; if (set) for (const mt of (v.metas || [])) set.delete(mt.phx_ref || '?');
            if (!set || !set.size) { delete this._refs[k]; delete this.presence[k]; }
          }
          for (const [k, v] of Object.entries((m.payload || {}).joins || {})) this._add(k, v);
          this._p();
        }
      },
      _refs: {},
      _add(k, v) {
        if (!v.metas || !v.metas.length) return;
        const set = this._refs[k] || (this._refs[k] = new Set());
        for (const mt of v.metas) set.add(mt.phx_ref || '?');
        this.presence[k] = v.metas[v.metas.length - 1];
      },
      _p() { if (handlers.onPresence) handlers.onPresence(this.presence); },
      broadcast(event, payload) {
        if (!this.joined) { this.pending.push([event, payload]); if (this.pending.length > 50) this.pending.shift(); return; }
        NET.send({ topic, event: 'broadcast', join_ref: this.joinRef, payload: { type: 'broadcast', event, payload } });
      },
      track(meta) { this.meta = meta; if (!this.joined) return; NET.send({ topic, event: 'presence', join_ref: this.joinRef, payload: { type: 'presence', event: 'track', payload: meta } }); },
      leave() { if (this.joined) NET.send({ topic, event: 'phx_leave', join_ref: this.joinRef, payload: {} }); delete NET.channels[topic]; },
    };
    this.channels[topic] = ch;
    this.connect();
    if (this.open) ch._join();
    return ch;
  },
};
