// Formula One "Race Wheel v3": a race steering wheel in carbon fibre with eleven team-inspired liveries.
// Top: fifteen shift lights (green, red, blue) that follow the rev dial (from speed and acceleration, not measured).
// The screen: the team badge, the clock and heading; speed in the middle with a pace bar; stint, distance, fuel and
// range either side; the G-meter (phone sensors) and the area weather; DRS / ERS / harvest-deploy at the bottom.
// Parked: grips with buttons and rotary knobs. Driving: a calmer screen with bigger numbers and no decoration.
'use strict';

(function (CK) {
  const { F, clamp, circle, line, rrect, txt, fillCarbon, drawGMeter, drawWxIcon, compass,
    drawThemeChip, drawNowPlayingDock, r0 } = CK;

  // id, name, (no real name), livery main, secondary surface, accent, primary ink (colours only: no team names or logos)
  const LIVERIES = [
    ['f1_rosso', 'F1 · ROSSO CORSA', null, '#d82e3b', '#40151d', '#f5cf57', '#fff2ee'],
    ['f1_papaya', 'F1 · PAPAYA', null, '#ff8b24', '#422719', '#75c9ff', '#fff1e3'],
    ['f1_energy', 'F1 · ENERGY BLUE', null, '#4268d9', '#18264b', '#f4d451', '#edf3ff'],
    ['f1_silver', 'F1 · SILVER ARROW', null, '#b7c4cc', '#25333a', '#51dcc3', '#f1f8fa'],
    ['f1_green', 'F1 · BRITISH GREEN', null, '#218c70', '#14392f', '#d2e75b', '#e8fff4'],
    ['f1_bleu', 'F1 · BLEU & ROSE', null, '#4789e7', '#1c2b49', '#f59acb', '#f2f4ff'],
    ['f1_grove', 'F1 · GROVE BLUE', null, '#327ddc', '#172d49', '#9dd6ff', '#eff7ff'],
    ['f1_faenza', 'F1 · FAENZA', null, '#f0f0f3', '#282e47', '#6688f1', '#f5f6ff'],
    ['f1_stars', 'F1 · STARS & STRIPES', null, '#d94c4e', '#303441', '#e4eaf4', '#fff5f5'],
    ['f1_titan', 'F1 · TITANIUM', null, '#e04b45', '#34363b', '#d6d9e1', '#f5f5f5'],
    ['f1_black', 'F1 · NEW CONTENDER', null, '#c8aa6a', '#303035', '#f0e4cc', '#faf6ed'],
  ];

  // Shared colours (day / night).
  const SH = {
    day: { bg: '#07080b', lcd: '#05070a', ink2: '#9aa4b0', off: '#1d2229', grid: 'rgba(255,255,255,.06)' },
    night: { bg: '#020203', lcd: '#030406', ink2: '#7d8896', off: '#13171c', grid: 'rgba(255,255,255,.04)' },
  };
  /** Night colour of a livery colour: its channels scaled down. */
  function dim(hex, k) {
    const n = parseInt(hex.slice(1), 16);
    const ch = s => Math.round(((n >> s) & 255) * k).toString(16).padStart(2, '0');
    return '#' + ch(16) + ch(8) + ch(0);
  }
  function alpha(hex, a) {
    const n = parseInt(hex.slice(1), 16);
    return `rgba(${(n >> 16) & 255},${(n >> 8) & 255},${n & 255},${a})`;
  }

  /**
   * Race "effects" worked out from real movement, not from the car's engine (which Layby can't see):
   *  - acceleration from how the speed changes (works whatever way the phone is mounted);
   *  - ERS store: fills while you slow down (harvest), empties while you speed up (deploy);
   *  - DRS: opens on a straight (steady heading for 5 s above 80 km/h, 50 mph), closes on braking or turning;
   *  - top speed of this drive.
   */
  const FX = { ers: 50, t: 0, sp: null, acc: 0, hdg: null, yaw: 0, straight: 0, drs: false, mode: '', top: 0 };
  function stepFx(D, S) {
    const now = performance.now(), dt = FX.t ? Math.min(0.5, (now - FX.t) / 1000) : 0;
    FX.t = now;
    const sp = D.src === 'none' ? null : Math.max(0, S.speed || 0);
    // Top speed from the measured value only (the start-up needle sweep doesn't count).
    if (D.src !== 'none' && D.speed != null && D.speed > FX.top && D.speed < 400) FX.top = D.speed;
    if (!dt || sp == null) { FX.sp = sp; FX.mode = ''; FX.drs = false; return; }
    const kmh = D.units === 'mph' ? 1.609 : 1;
    if (FX.sp != null) FX.acc += ((sp - FX.sp) * kmh / dt - FX.acc) * Math.min(1, dt * 2.5);
    FX.sp = sp;
    if (D.heading != null) {
      if (FX.hdg != null) { let d = D.heading - FX.hdg; d = ((d + 540) % 360) - 180; FX.yaw += (Math.abs(d) / dt - FX.yaw) * Math.min(1, dt * 2); }
      FX.hdg = D.heading;
    }
    if (FX.acc < -3) { FX.mode = 'HARVEST'; FX.ers = Math.min(100, FX.ers + -FX.acc * dt * 0.6); }
    else if (FX.acc > 2) { FX.mode = 'DEPLOY'; FX.ers = Math.max(0, FX.ers - FX.acc * dt * 0.5); }
    else FX.mode = '';
    const fast = sp * kmh >= 80, steady = FX.yaw < 3 && FX.acc > -3;
    FX.straight = fast && steady ? FX.straight + dt : 0;
    FX.drs = FX.straight >= 5;
  }

  /** Narrow (800×480) and wide (1920×720) layouts, blended by the screen's shape. [x, y, w, h] as screen fractions. */
  const L = {
    wheel: [[.02, .12, .96, .80], [.05, .11, .90, .82]],
    lcd: [[.11, .215, .78, .63], [.19, .215, .62, .63]],
    leds: [[.14, .155, .72, .04], [.24, .155, .52, .04]],
    gripL: [[.02, .22, .085, .62], [.05, .2, .135, .66]],
    gripR: [[.895, .22, .085, .62], [.815, .2, .135, .66]],
  };
  function box(name, W, H) {
    const t = clamp((W / H - 800 / 480) / (1920 / 720 - 800 / 480), 0, 1);
    const [a, b] = L[name];
    const v = a.map((x, i) => x + (b[i] - x) * t);
    return { x: v[0] * W, y: v[1] * H, w: v[2] * W, h: v[3] * H };
  }

  /** The wheel's body: wide at the top, narrowing to the bottom, carbon fibre with a livery-coloured edge. */
  function wheelPath(c, b) {
    const x = b.x, y = b.y, w = b.w, h = b.h, r = h * 0.09, inset = w * 0.06;
    c.beginPath();
    c.moveTo(x + r, y);
    c.lineTo(x + w - r, y);
    c.quadraticCurveTo(x + w, y, x + w, y + r);
    c.lineTo(x + w - inset * 0.4, y + h * 0.72);
    c.quadraticCurveTo(x + w - inset * 0.55, y + h, x + w - inset - r, y + h);
    c.lineTo(x + inset + r, y + h);
    c.quadraticCurveTo(x + inset * 0.55, y + h, x + inset * 0.4, y + h * 0.72);
    c.lineTo(x, y + r);
    c.quadraticCurveTo(x, y, x + r, y);
    c.closePath();
  }

  /** A round wheel button with a short label under it (decoration: they do nothing). */
  function wheelButton(c, x, y, r, col, label, ink) {
    circle(c, x, y + r * 0.12, r, 'rgba(0,0,0,.55)');
    const g = c.createRadialGradient(x - r * 0.3, y - r * 0.35, r * 0.1, x, y, r);
    g.addColorStop(0, '#ffffff55'); g.addColorStop(0.35, col); g.addColorStop(1, alpha(col.length === 7 ? col : '#888888', 0.85));
    circle(c, x, y, r, g, 'rgba(0,0,0,.7)', Math.max(1, r * 0.08));
    txt(c, label, x, y + r * 1.75, r * 0.62, ink, { base: 'middle', font: CK.F.mono, weight: '800', maxW: r * 3.2 });
  }

  /** A rotary knob with a tick ring and a pointer (decoration). */
  function rotary(c, x, y, r, pos, accent, label, ink) {
    for (let i = 0; i < 12; i++) {
      const a = Math.PI * 0.75 + (i / 11) * Math.PI * 1.5;
      line(c, x + Math.cos(a) * r * 1.18, y + Math.sin(a) * r * 1.18, x + Math.cos(a) * r * 1.38, y + Math.sin(a) * r * 1.38,
        i === pos ? accent : 'rgba(255,255,255,.35)', Math.max(1.2, r * 0.09));
    }
    const g = c.createLinearGradient(x, y - r, x, y + r);
    g.addColorStop(0, '#3a3f47'); g.addColorStop(1, '#0d0f12');
    circle(c, x, y, r, g, 'rgba(255,255,255,.18)', 1.2);
    for (let i = 0; i < 18; i++) { // knurled edge
      const a = (i / 18) * Math.PI * 2;
      line(c, x + Math.cos(a) * r * 0.82, y + Math.sin(a) * r * 0.82, x + Math.cos(a) * r * 0.97, y + Math.sin(a) * r * 0.97, 'rgba(0,0,0,.55)', 1);
    }
    const a = Math.PI * 0.75 + (pos / 11) * Math.PI * 1.5;
    line(c, x, y, x + Math.cos(a) * r * 0.75, y + Math.sin(a) * r * 0.75, accent, Math.max(2, r * 0.14));
    txt(c, label, x, y + r * 1.95, r * 0.5, ink, { base: 'middle', font: CK.F.mono, weight: '800', maxW: r * 3 });
  }

  /** Label over value, left or right aligned; "–" when missing. */
  function stat(c, x, y, k, v, size, align, ink, ink2, maxW) {
    txt(c, k, x, y, size * 0.42, ink2, { align, base: 'middle', font: F.mono, weight: '800', maxW });
    txt(c, v, x, y + size * 0.85, size, v === '–' ? ink2 : ink, { align, base: 'middle', font: F.mono, weight: '900', maxW });
  }

  /** Shift lights over [pts] ([x, y] centres): green, red then blue in thirds, filling with the rev dial. */
  function drawLeds(c, pts, lr, S, nt) {
    const n = pts.length, ratio = clamp(((S.rpm || 0) - 2000) / 6500, 0, 1), lit = Math.round(ratio * n);
    const ledCol = i => i < n / 3 ? '#22e06a' : i < n * 2 / 3 ? '#ff2a2a' : '#3b82ff';
    pts.forEach(([x, y], i) => {
      const on = i < lit;
      circle(c, x, y, lr * 1.3, '#020305', 'rgba(255,255,255,.12)', 1);
      if (on) {
        c.save(); c.shadowColor = ledCol(i); c.shadowBlur = lr * (nt ? 1.6 : 2.6);
        circle(c, x, y, lr, nt ? dim(ledCol(i), 0.7) : ledCol(i)); c.restore();
        circle(c, x - lr * 0.25, y - lr * 0.25, lr * 0.32, 'rgba(255,255,255,.55)');
      } else circle(c, x, y, lr * 0.85, 'rgba(255,255,255,.05)');
    });
  }

  function make(row) {
    const [id, name, realName, main, surf, accent, ink] = row;
    CK.register({
      id, cat: 'f1', name, title: name, realTitle: realName || name,
      subtitle: 'Race wheel · shift lights · G-meter · weather',
      accent, swatch: [main, surf],
      night: true, // draws its own night colours
      ownLogo: true, // shows the team's logo in its own badge

      /** The race screen in [lc] (a box in pixels): also used by the painted wheels (cockpit_art.js). */
      screen(c, lc, D, S) {
        const nt = !!D.night, sh = nt ? SH.night : SH.day;
        const M = nt ? dim(main, 0.6) : main;
        const A = nt ? dim(accent, 0.75) : accent, INK = nt ? dim(ink, 0.82) : ink;
        const drive = !!D.driving;
        const sp = D.src === 'none' ? null : Math.max(0, S.speed || 0);
        const unit = D.units === 'mph' ? 'MPH' : 'KM/H', dU = D.units === 'mph' ? 'mi' : 'km';
        const H = lc.h / 0.63; // sizes below were tuned for a screen 63% of the cockpit's height
        const pad = lc.w * 0.025;
        rrect(c, lc.x - 3, lc.y - 3, lc.w + 6, lc.h + 6, H * 0.024, '#000', M, Math.max(2, H * 0.005));
        rrect(c, lc.x, lc.y, lc.w, lc.h, H * 0.02, sh.lcd, null);
        c.save(); c.beginPath(); c.roundRect(lc.x, lc.y, lc.w, lc.h, H * 0.02); c.clip();
        for (let gx = lc.x; gx < lc.x + lc.w; gx += H * 0.03) line(c, gx, lc.y, gx, lc.y + lc.h, sh.grid, 1, 'butt');
        c.restore();

        // Top row: clock (left), team badge (centre), heading (right).
        const topH = lc.h * 0.14, ty = lc.y + topH * 0.55;
        const tSize = topH * 0.46;
        const now = new Date(), clk = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
        txt(c, clk, lc.x + pad, ty, tSize, INK, { align: 'left', base: 'middle', font: F.mono, weight: '800' });
        const hd = D.heading == null ? '–' : `${String(Math.round(D.heading) % 360).padStart(3, '0')}° ${compass(D.heading)}`;
        txt(c, hd, lc.x + lc.w - pad, ty, tSize, INK, { align: 'right', base: 'middle', font: F.mono, weight: '800' });
        // Team badge: the team's logo where the owner's build has one, else the livery's name.
        const bw = lc.w * 0.34, bh = topH * 0.78, bx = lc.x + lc.w / 2 - bw / 2, by = lc.y + topH * 0.11;
        rrect(c, bx, by, bw, bh, bh * 0.3, alpha(M, 0.18), M, 1.5);
        const logo = CK.logoImage ? CK.logoImage(id) : null;
        const label = CK.titleFor ? CK.titleFor(this) : name;
        if (logo) {
          const lh = bh * 0.78, lw = Math.min(bw * 0.3, lh * logo.naturalWidth / logo.naturalHeight);
          const lhh = lw * logo.naturalHeight / logo.naturalWidth;
          c.drawImage(logo, bx + bh * 0.25, by + (bh - lhh) / 2, lw, lhh);
          txt(c, label, bx + bh * 0.25 + lw + bh * 0.25, by + bh / 2, bh * 0.42, INK, { align: 'left', base: 'middle', font: F.sans, weight: '900', maxW: bw - lw - bh * 0.8 });
        } else {
          txt(c, label, bx + bw / 2, by + bh / 2, bh * 0.42, INK, { base: 'middle', font: F.sans, weight: '900', maxW: bw * 0.92 });
        }
        line(c, lc.x + pad, lc.y + topH, lc.x + lc.w - pad, lc.y + topH, alpha(M, 0.5), 1.2);

        // Middle: three columns.
        const midY = lc.y + topH, midH = lc.h * (drive ? 0.68 : 0.62);
        const colW = lc.w * (drive ? 0.26 : 0.27), cX = lc.x + colW, cW = lc.w - colW * 2;

        // Centre: speed, unit, pace bar (fraction of top speed this drive).
        const sSize = midH * (drive ? 0.62 : 0.56);
        const sY = midY + midH * 0.44;
        txt(c, sp == null ? '–' : String(sp | 0), cX + cW / 2, sY, sSize, INK, { base: 'middle', font: F.mono, weight: '900', maxW: cW * 0.96 });
        txt(c, unit, cX + cW / 2, sY + sSize * 0.55, midH * 0.075, A, { base: 'middle', font: F.mono, weight: '900' });
        const pbW = cW * 0.78, pbX = cX + (cW - pbW) / 2, pbY = midY + midH * 0.9, pbH = Math.max(4, midH * 0.035);
        rrect(c, pbX, pbY, pbW, pbH, pbH / 2, sh.off);
        const maxS = D.units === 'mph' ? 125 : 200;
        if (sp != null) {
          rrect(c, pbX, pbY, pbW * clamp(sp / maxS, 0, 1), pbH, pbH / 2, A);
          const tx = pbX + pbW * clamp(FX.top / maxS, 0, 1);
          line(c, tx, pbY - pbH, tx, pbY + pbH * 2, INK, 2);
        }
        txt(c, `TOP ${FX.top | 0}`, pbX + pbW, pbY - pbH * 1.6, midH * 0.05, sh.ink2, { align: 'right', base: 'bottom', font: F.mono, weight: '800' });

        // Left column: stint (drive time), distance, fuel when parked.
        const tm = D.driveMin == null ? '–' : `${(D.driveMin / 60) | 0}:${String(D.driveMin % 60).padStart(2, '0')}`;
        const trip = D.trip == null ? '–' : `${(+D.trip).toFixed(1)} ${dU}`;
        const fuel = D.fuel == null ? '–' : `${Math.round(D.fuel)}%`;
        const range = D.range == null ? '–' : `${r0(D.range)} ${dU}`;
        const vS = midH * (drive ? 0.16 : 0.12), lx = lc.x + pad, rx = lc.x + lc.w - pad;
        const lefts = drive ? [['STINT', tm], ['DIST', trip]] : [['STINT', tm], ['DIST', trip], ['FUEL', fuel]];
        lefts.forEach(([k, v], i) => stat(c, lx, midY + midH * (0.14 + i * (drive ? 0.42 : 0.3)), k, v, vS, 'left', INK, sh.ink2, colW - pad * 2));

        // Right column: G-meter and weather when parked; range and air temperature while driving.
        const wx = D.wx;
        const air = wx && wx.temp != null ? `${Math.round(wx.temp)}°C` : '–';
        if (drive) {
          [['RANGE', range], ['AIR', air]].forEach(([k, v], i) => stat(c, rx, midY + midH * (0.14 + i * 0.42), k, v, vS, 'right', INK, sh.ink2, colW - pad * 2));
        } else {
          const gr = Math.min(colW * 0.26, midH * 0.27);
          drawGMeter(c, rx - gr, midY + midH * 0.3, gr, { bg: '#000', ringCol: alpha(M, 0.45), dotCol: A, trailCol: A, textCol: INK, muted: sh.ink2, maxG: 1 });
          stat(c, rx - gr * 2.35, midY + midH * 0.1, 'RANGE', range, vS * 0.85, 'right', INK, sh.ink2, colW - gr * 2.4);
          if (wx && wx.icon) drawWxIcon(c, wx.icon, rx - colW * 0.82, midY + midH * 0.78, midH * 0.16, INK);
          stat(c, rx, midY + midH * 0.68, 'AIR', air, vS * 0.85, 'right', INK, sh.ink2, colW * 0.6);
        }

        // Bottom row: DRS lamp, ERS store, harvest / deploy.
        const ry = lc.y + lc.h * 0.91, rh = lc.h * (drive ? 0.075 : 0.07);
        line(c, lc.x + pad, ry - rh * 1.05, lc.x + lc.w - pad, ry - rh * 1.05, alpha(M, 0.5), 1.2);
        const dW = rh * 2.6, dx = lc.x + pad;
        rrect(c, dx, ry - rh / 2, dW, rh, rh * 0.25, FX.drs ? (nt ? '#15803d' : '#22c55e') : null, FX.drs ? null : sh.ink2, 1.5);
        txt(c, 'DRS', dx + dW / 2, ry, rh * 0.6, FX.drs ? '#04140a' : sh.ink2, { base: 'middle', font: F.mono, weight: '900' });
        const ex = dx + dW + lc.w * 0.07, ew = lc.w * 0.5, segs = 24, g2 = ew * 0.005, s2 = (ew - g2 * (segs - 1)) / segs;
        txt(c, 'ERS', ex - lc.w * 0.012, ry, rh * 0.55, sh.ink2, { align: 'right', base: 'middle', font: F.mono, weight: '800' });
        const on = Math.round(FX.ers / 100 * segs);
        for (let i = 0; i < segs; i++) {
          const col = i < on ? (i > segs * 0.8 ? '#a855f7' : '#38bdf8') : sh.off;
          rrect(c, ex + i * (s2 + g2), ry - rh * 0.32, s2, rh * 0.64, rh * 0.1, nt && i < on ? dim(col, 0.75) : col);
        }
        txt(c, `${Math.round(FX.ers)}%`, ex + ew + lc.w * 0.012, ry, rh * 0.6, INK, { align: 'left', base: 'middle', font: F.mono, weight: '800' });
        if (FX.mode) txt(c, (FX.mode === 'HARVEST' ? '▼ ' : '▲ ') + FX.mode, rx, ry, rh * 0.58, FX.mode === 'HARVEST' ? '#38bdf8' : A, { align: 'right', base: 'middle', font: F.mono, weight: '900' });
        else txt(c, 'MGU-K', rx, ry, rh * 0.55, sh.ink2, { align: 'right', base: 'middle', font: F.mono, weight: '700' });

      },

      draw(c, W, H, D, S) {
        const nt = !!D.night, sh = nt ? SH.night : SH.day;
        const M = nt ? dim(main, 0.6) : main;
        const A = nt ? dim(accent, 0.75) : accent, INK = nt ? dim(ink, 0.82) : ink;
        const drive = !!D.driving;
        stepFx(D, S);

        // ---- Background: dark, with a soft livery glow behind the wheel.
        c.fillStyle = sh.bg; c.fillRect(0, 0, W, H);
        const glow = c.createRadialGradient(W / 2, H * 0.55, H * 0.1, W / 2, H * 0.55, W * 0.6);
        glow.addColorStop(0, alpha(M, nt ? 0.12 : 0.2)); glow.addColorStop(1, 'rgba(0,0,0,0)');
        c.fillStyle = glow; c.fillRect(0, 0, W, H);

        // ---- The wheel: carbon body, livery edge.
        const wb = box('wheel', W, H);
        c.save(); wheelPath(c, wb); c.clip();
        fillCarbon(c, wb.x, wb.y, wb.w, wb.h, Math.max(6, H * 0.012), nt ? '#08090b' : '#0e1014');
        const shade = c.createLinearGradient(0, wb.y, 0, wb.y + wb.h);
        shade.addColorStop(0, 'rgba(255,255,255,.06)'); shade.addColorStop(0.5, 'rgba(0,0,0,0)'); shade.addColorStop(1, 'rgba(0,0,0,.45)');
        c.fillStyle = shade; c.fillRect(wb.x, wb.y, wb.w, wb.h);
        c.restore();
        wheelPath(c, wb); c.lineWidth = Math.max(2, H * 0.006); c.strokeStyle = M; c.stroke();

        // ---- Grips in the livery colour, with buttons and knobs when parked.
        ['gripL', 'gripR'].forEach((k, side) => {
          const g = box(k, W, H), cut = g.w * 0.4;
          c.beginPath();
          if (side === 0) { c.moveTo(g.x + cut, g.y); c.lineTo(g.x + g.w, g.y); c.lineTo(g.x + g.w, g.y + g.h); c.lineTo(g.x + cut * 1.4, g.y + g.h); c.lineTo(g.x, g.y + g.h - cut); c.lineTo(g.x, g.y + cut); }
          else { c.moveTo(g.x, g.y); c.lineTo(g.x + g.w - cut, g.y); c.lineTo(g.x + g.w, g.y + cut); c.lineTo(g.x + g.w, g.y + g.h - cut); c.lineTo(g.x + g.w - cut * 1.4, g.y + g.h); c.lineTo(g.x, g.y + g.h); }
          c.closePath();
          const gg = c.createLinearGradient(g.x, 0, g.x + g.w, 0);
          gg.addColorStop(side ? 1 : 0, dim(M.length === 7 ? M : '#888888', 0.55)); gg.addColorStop(side ? 0 : 1, M);
          c.fillStyle = gg; c.fill();
          c.lineWidth = 1.5; c.strokeStyle = 'rgba(0,0,0,.5)'; c.stroke();
          if (drive || g.w < H * 0.09) return;
          const cx = g.x + g.w * (side ? 0.42 : 0.58), r = Math.min(g.w * 0.17, H * 0.03), lab = 'rgba(255,255,255,.85)';
          const btns = side === 0 ? [['#22c55e', 'RADIO'], ['#f5f5f5', 'PIT'], ['#3b82f6', 'N']] : [['#facc15', 'DRS'], ['#ef4444', 'OK'], ['#a855f7', 'BOX']];
          btns.forEach(([col, lbl], i) => wheelButton(c, cx, g.y + g.h * (0.12 + i * 0.17), r, col, lbl, lab));
          rotary(c, cx, g.y + g.h * 0.72, r * 1.35, side ? 7 : 4, A, side ? 'DIFF' : 'BBAL', lab);
        });

        // ---- Shift lights and the screen.
        const lb = box('leds', W, H), n = 15, step = lb.w / (n - 1), lr = Math.min(step * 0.34, lb.h * 0.42);
        drawLeds(c, Array.from({ length: n }, (_, i) => [lb.x + i * step, lb.y + lb.h / 2]), lr, S, nt);
        this.screen(c, box('lcd', W, H), D, S);

        drawNowPlayingDock(c, { y: H * 0.95, w: W * 0.4, bg: sh.lcd, border: M, ink: INK, accent: A, font: F.mono });
        drawThemeChip(c, this, { bg: sh.lcd, border: M, ink: INK, accent: A });
      },
    });
  }

  LIVERIES.forEach(make);
  // For the painted race wheels (cockpit_art.js).
  CK.f1 = { drawLeds, stepFx };
})(window.CK);
