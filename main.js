(() => {
  const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
  const range = (v, a, b) => clamp((v - a) / (b - a));
  const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches;

  // ---------- one loop for the page ----------
  const subs = new Set();
  let lenis = null;
  if (!reduced && window.Lenis) lenis = new Lenis({ lerp: 0.09, smoothWheel: true, wheelMultiplier: 0.9 });
  const loop = (t) => { lenis?.raf(t); subs.forEach((f) => f(t)); requestAnimationFrame(loop); };
  requestAnimationFrame(loop);
  const pin = (el) => { const r = el.getBoundingClientRect(), vh = innerHeight; return { p: clamp(-r.top / Math.max(1, r.height - vh)), r, vh }; };
  const drive = (el, render) => { let last = -1; subs.add(() => { const { p, r, vh } = pin(el); if (r.bottom < 0 || r.top > vh) return; if (Math.abs(p - last) < 0.00005) return; last = p; render(p); }); };
  document.querySelectorAll('a[href^="#"]').forEach((a) => a.addEventListener('click', (e) => {
    const id = a.getAttribute('href'); if (id.length < 2) return; const t = document.querySelector(id); if (!t) return;
    e.preventDefault(); lenis ? lenis.scrollTo(t, { duration: 1.4 }) : t.scrollIntoView();
  }));

  // ---------- hero sky: stars, a shooting star now and then ----------
  const cv = document.querySelector('.hero__sky');
  if (cv) {
    const cx = cv.getContext('2d'); let W, H, stars = [], shoot = null;
    const size = () => { const d = Math.min(2, devicePixelRatio || 1); W = cv.clientWidth; H = cv.clientHeight; cv.width = W * d; cv.height = H * d; cx.setTransform(d, 0, 0, d, 0, 0);
      stars = Array.from({ length: Math.round(W * H / 5200) }, () => ({ x: Math.random() * W, y: Math.random() * H * 0.82, r: Math.random() * 1.3 + 0.3, s: Math.random() * 2 + 0.5, o: Math.random() * 6 })); };
    size(); addEventListener('resize', size);
    let heroOn = true; new IntersectionObserver(([e]) => (heroOn = e.isIntersecting)).observe(cv);
    subs.add((t) => {
      if (!heroOn) return;
      cx.clearRect(0, 0, W, H);
      for (const s of stars) { const a = reduced ? 0.7 : 0.45 + 0.45 * Math.sin(t / 1000 * s.s + s.o); cx.fillStyle = `rgba(255,246,214,${a})`; cx.beginPath(); cx.arc(s.x, s.y, s.r, 0, 6.283); cx.fill(); }
      if (!reduced) {
        if (!shoot && Math.random() < 0.004) shoot = { x: Math.random() * W * 0.7 + W * 0.2, y: Math.random() * H * 0.3, l: 0 };
        if (shoot) { shoot.l += 1; const k = shoot.l / 45; const x = shoot.x - k * 260, y = shoot.y + k * 110;
          const g = cx.createLinearGradient(x, y, x + 90, y - 38); g.addColorStop(0, 'rgba(255,246,214,.9)'); g.addColorStop(1, 'rgba(255,246,214,0)');
          cx.strokeStyle = g; cx.lineWidth = 2; cx.beginPath(); cx.moveTo(x, y); cx.lineTo(x + 90, y - 38); cx.stroke(); if (shoot.l > 45) shoot = null; }
      }
    });
  }

  // ---------- popcorn popping out of the tub ----------
  const kernels = document.querySelector('.kernels');
  if (kernels && !reduced) {
    for (let i = 0; i < 9; i++) {
      const k = document.createElement('i'); k.className = 'kernel';
      k.style.left = `${34 + Math.random() * 32}%`; k.style.top = `${24 + Math.random() * 8}%`;
      k.style.setProperty('--dx', `${(Math.random() - 0.5) * 220}px`); k.style.setProperty('--r', `${(Math.random() - 0.5) * 540}deg`);
      k.style.animationDelay = `${i * 0.5 + Math.random()}s`; kernels.appendChild(k);
    }
  }

  // ---------- the car screen stage ----------
  // 7 steps over the stage; inside each step its own little film.
  const stage = document.querySelector('#features');
  if (stage) {
    const steps = [...stage.querySelectorAll('.step')];
    const scrs = [...stage.querySelectorAll('.scr')];
    const glow = stage.querySelector('.stage__glow img');
    const rail = stage.querySelector('.stage__rail span');
    const phone = stage.querySelector('.phone');
    const fill = stage.querySelector('.pl__fill'), time = stage.querySelector('.pl__time');
    const lines = [...stage.querySelectorAll('.ly__lines li')], lyProg = stage.querySelector('.ly__prog span');
    const games = [...stage.querySelectorAll('.scr--games .g')], cockpits = [...stage.querySelectorAll('.scr--cockpit .c')];
    const pads = [...stage.querySelectorAll('.pad__d i, .pad__ab b')];
    const drv = stage.querySelector('.scr--drive'), drvPic = stage.querySelector('.dr__pic');
    const spd = stage.querySelector('.hud__speed'), state = stage.querySelector('.hud__state');
    const glowSrc = ['01-home', null, '05-live-tv', '02-spotify-lyrics', '15-kart', '12-cockpit-gt', '06-while-driving'];
    const N = steps.length; let cur = -1, sub = -1, line = -1, pad = -1;
    const setOn = (list, i) => list.forEach((el, j) => el.classList.toggle('is-on', j === i));
    drive(stage, (p) => {
      const k = range(p, 0.03, 0.97);
      const s = Math.min(N - 1, Math.floor(k * N));
      const local = k * N - s; // 0..1 inside the step
      if (s !== cur) {
        cur = s; setOn(steps, s); setOn(scrs, s);
        if (glowSrc[s]) glow.src = `img/shots/${glowSrc[s]}.webp`;
        phone.classList.toggle('is-on', s === 4);
      }
      rail.style.transform = `scaleX(${k})`;
      // speed: 0 everywhere, rising in the last step
      let v = 0;
      if (s === 1) { fill.style.transform = `scaleX(${0.08 + local * 0.6})`; const sec = Math.floor(1260 + local * 1500); time.textContent = `${String(Math.floor(sec / 60)).padStart(2, '0')}:${String(sec % 60).padStart(2, '0')}`; }
      if (s === 3) { const l = Math.min(lines.length - 1, Math.floor(local * lines.length)); if (l !== line) { line = l; lines.forEach((li, j) => li.classList.toggle('on', j === l)); } lyProg.style.transform = `scaleX(${0.2 + local * 0.6})`; }
      if (s === 4) { const g = Math.min(2, Math.floor(local * 3)); if (g !== sub) { sub = g; setOn(games, g); }
        const pd = Math.floor(local * 24) % pads.length; if (pd !== pad) { pad = pd; pads.forEach((b, j) => b.classList.toggle('hit', j === pd)); } }
      if (s === 5) { const c = Math.min(2, Math.floor(local * 3)); if (c + 10 !== sub) { sub = c + 10; setOn(cockpits, c); } }
      if (s === 6) { v = Math.round(clamp((local - 0.15) / 0.6) * 50); }
      spd.textContent = v;
      const moving = v > 7;
      state.textContent = moving ? 'MOVING · PICTURE HIDDEN' : 'PARKED';
      state.classList.toggle('moving', moving);
      drv.classList.toggle('moving', moving);
      drvPic.style.filter = s === 6 ? `blur(${clamp((v - 2) / 6) * 14}px)` : '';
    });
  }

  // ---------- the reel ----------
  const reelStage = document.querySelector('#ideas');
  if (reelStage) {
    const track = reelStage.querySelector('.reel__track'), cards = [...reelStage.querySelectorAll('.reel__card')];
    const imgs = cards.map((c) => c.querySelector('img')), bar = reelStage.querySelector('.bar > span'), now = reelStage.querySelector('.now');
    const mobile = () => innerWidth < 900;
    drive(reelStage, (p) => {
      const vw = innerWidth, k = range(p, 0.04, 0.96), FOCUS = mobile() ? 0.5 : 0.62;
      const travel = Math.max(0, track.offsetLeft + track.scrollWidth - vw * 0.94);
      track.style.transform = `translate3d(${-k * travel}px,0,0)`;
      let near = 0, best = Infinity; const rects = cards.map((c) => c.getBoundingClientRect());
      rects.forEach((r, i) => { const off = (r.left + r.width / 2 - vw * FOCUS) / vw, a = clamp(Math.abs(off) * 1.6);
        cards[i].style.opacity = String(1 - a * 0.55); cards[i].style.transform = `scale(${1 - a * 0.07})`;
        if (!reduced) imgs[i].style.transform = `translate3d(${off * -60}px,0,0) scale(1.15)`;
        if (Math.abs(off) < best) { best = Math.abs(off); near = i; } });
      bar.style.transform = `scaleX(${k})`; now.textContent = String(near + 1).padStart(2, '0');
    });
  }

  // ---------- reveals ----------
  const io = 'IntersectionObserver' in window ? new IntersectionObserver((es) => es.forEach((e) => { if (e.isIntersecting) { e.target.classList.add('is-in'); io.unobserve(e.target); } }), { rootMargin: '0px 0px -10% 0px' }) : null;
  document.querySelectorAll('[data-reveal]').forEach((el) => (io ? io.observe(el) : el.classList.add('is-in')));
  setTimeout(() => document.querySelectorAll('[data-reveal]').forEach((el) => { const r = el.getBoundingClientRect(); if (r.top < innerHeight) el.classList.add('is-in'); }), 2000);

  // ---------- footer wordmark fits the width ----------
  const wm = document.querySelector('.wordmark');
  if (wm) { const fit = () => { wm.style.fontSize = '100px'; const avail = wm.parentElement.clientWidth; wm.style.fontSize = `${(100 * avail) / wm.offsetWidth}px`; };
    fit(); document.fonts?.ready.then(fit); new ResizeObserver(fit).observe(wm.parentElement); }
})();
