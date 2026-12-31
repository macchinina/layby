// Futuristic cockpits: Starfighter HUD, Hyper-EV Glass, Neon 1985, Tokyo Midnight
'use strict';

(function (CK) {
  const { F, rnd, clamp, deg, compass, lin, rad, circle, line, rrect, chamfRect, txt,
    fillCarbon, fillBrushedMetal, draw7Seg, drawHorizon, drawGMeter, drawShiftLights,
    tripPairs, drawTripGrid, drawThemeChip, drawNowPlayingDock, drawWeatherCompact, titleFor, gearTxt, rpmTxt } = CK;

  // =========================================================================
  // 1. STARFIGHTER FLIGHT DECK (ship)
  // =========================================================================
  const stars = Array.from({ length: 130 }, (_, i) => {
    const r = rnd(i * 37 + 11);
    return { a: r() * Math.PI * 2, d: 0.08 + r() * 0.92, s: 0.6 + r() * 1.8, c: r() > 0.7 ? '#8ceeff' : '#ffffff' };
  });

  CK.register({
    id: 'ship', cat: 'futuristic',
    name: 'STARFIGHTER HUD',
    title: 'LAYBY · FLIGHT DECK',
    subtitle: 'Canopy HUD · Warp Field',
    accent: '#2ef2ff', swatch: ['#081d33', '#030812'],

    buildBg(c, W, H) {
      // Deep space nebula backdrop
      c.fillStyle = rad(c, W * 0.5, H * 0.36, H * 0.05, W * 0.75, ['#0b1e36', '#050c19', '#020408']);
      c.fillRect(0, 0, W, H);
      // Subtle cyan nebula glow
      c.fillStyle = rad(c, W * 0.25, H * 0.28, 0, W * 0.32, ['rgba(46,242,255,.09)', 'rgba(0,0,0,0)']);
      c.fillRect(0, 0, W, H);
      c.fillStyle = rad(c, W * 0.78, H * 0.32, 0, W * 0.28, ['rgba(255,46,154,.07)', 'rgba(0,0,0,0)']);
      c.fillRect(0, 0, W, H);

      // Angled titanium cockpit canopy struts (top & sides)
      const strut = (pts) => {
        c.beginPath(); pts.forEach(([x, y], i) => i ? c.lineTo(x, y) : c.moveTo(x, y)); c.closePath();
        c.fillStyle = lin(c, 0, 0, 0, H, ['#1c2430', '#0a0e15', '#131922']); c.fill();
        c.strokeStyle = 'rgba(46,242,255,.28)'; c.lineWidth = 1.5; c.stroke();
      };
      // Left A-pillar strut
      strut([[0, 0], [W * 0.14, 0], [W * 0.055, H * 0.58], [0, H * 0.64]]);
      // Right A-pillar strut
      strut([[W, 0], [W * 0.86, 0], [W * 0.945, H * 0.58], [W, H * 0.64]]);
      // Top canopy arch
      strut([[W * 0.11, 0], [W * 0.89, 0], [W * 0.84, H * 0.075], [W * 0.16, H * 0.075]]);

      // Sculpted lower flight-deck console silhouette
      c.beginPath();
      c.moveTo(0, H * 0.62);
      c.lineTo(W * 0.24, H * 0.58);
      c.lineTo(W * 0.36, H * 0.64);
      c.lineTo(W * 0.64, H * 0.64);
      c.lineTo(W * 0.76, H * 0.58);
      c.lineTo(W, H * 0.62);
      c.lineTo(W, H); c.lineTo(0, H); c.closePath();
      c.fillStyle = lin(c, 0, H * 0.58, 0, H, ['#131b26', '#070a10', '#030508']);
      c.fill();
      // Glowing cyan console trim edge
      c.save(); c.shadowColor = '#2ef2ff'; c.shadowBlur = 14;
      c.beginPath();
      c.moveTo(0, H * 0.62); c.lineTo(W * 0.24, H * 0.58); c.lineTo(W * 0.36, H * 0.64);
      c.lineTo(W * 0.64, H * 0.64); c.lineTo(W * 0.76, H * 0.58); c.lineTo(W, H * 0.62);
      c.strokeStyle = 'rgba(46,242,255,.72)'; c.lineWidth = 2.5; c.stroke();
      c.restore();
    },

    buildFg(c, W, H) {
      // Subtle curved canopy glass reflection + scanline texture
      c.fillStyle = lin(c, 0, 0, W * 0.35, H * 0.45, ['rgba(120,235,255,.05)', 'rgba(0,0,0,0)']);
      c.fillRect(0, 0, W, H * 0.58);
      c.fillStyle = rad(c, W / 2, H / 2, H * 0.4, W * 0.72, ['rgba(0,0,0,0)', 'rgba(0,0,0,.48)']);
      c.fillRect(0, 0, W, H);
    },

    draw(c, W, H, D, S, CK, { boot, eggK, px, py }) {
      const u = H / 720;
      const cx = W * 0.5 + px * 0.6, cy = H * 0.34 + py * 0.6;
      const spdFactor = 0.25 + clamp(S.speed / 180, 0, 1.8);

      // 1. Live warp starfield inside canopy window
      c.save();
      c.beginPath(); c.rect(0, 0, W, H * 0.64); c.clip();
      stars.forEach((st, i) => {
        const d = D.driving ? st.d : ((st.d + (S.t * 0.00018 * spdFactor)) % 1);
        const r1 = d * d * W * 0.55;
        const r2 = Math.max(0, r1 - (D.driving ? 2 : spdFactor * 26 * d));
        const a = st.a - deg(S.roll * 0.35);
        const x1 = cx + Math.cos(a) * r1, y1 = cy + Math.sin(a) * r1 * 0.65;
        const x2 = cx + Math.cos(a) * r2, y2 = cy + Math.sin(a) * r2 * 0.65;
        c.globalAlpha = clamp(d * 1.1, 0.1, 0.88);
        line(c, x2, y2, x1, y1, st.c, st.s * d + 0.6);
      });
      c.restore();

      // 2. Top Sliding Heading Compass Tape
      const tapeW = W * 0.38, tapeX = W * 0.5 - tapeW / 2, tapeY = H * 0.095;
      c.save();
      c.beginPath(); c.rect(tapeX, tapeY - H * 0.02, tapeW, H * 0.065); c.clip();
      const hdg = ((D.heading || 0) % 360 + 360) % 360;
      const pxPerDeg = tapeW / 90;
      for (let d = -50; d <= 50; d += 5) {
        const val = ((Math.round(hdg / 5) * 5 + d) % 360 + 360) % 360;
        const diff = ((val - hdg + 540) % 360) - 180;
        const tx = W * 0.5 + diff * pxPerDeg;
        const maj = val % 15 === 0;
        line(c, tx, tapeY + H * 0.025, tx, tapeY + (maj ? H * 0.006 : H * 0.015), 'rgba(46,242,255,.8)', maj ? 2 : 1);
        if (maj) {
          const lbl = val % 45 === 0 ? compass(val) : String(val).padStart(3, '0');
          txt(c, lbl, tx, tapeY + H * 0.002, H * 0.02, val % 45 === 0 ? '#39ff7a' : '#8ceeff', { font: F.mono, weight: '800', maxW: pxPerDeg * 12 });
        }
      }
      c.restore();
      // Center heading caret + readout box
      rrect(c, W * 0.5 - W * 0.042, tapeY + H * 0.032, W * 0.084, H * 0.036, 4 * u, 'rgba(4,16,28,.9)', '#2ef2ff', 1.8);
      txt(c, `${String(hdg | 0).padStart(3, '0')}° ${compass(hdg)}`, W * 0.5, tapeY + H * 0.052, H * 0.021, '#2ef2ff', { base: 'middle', font: F.mono, weight: '800', maxW: W * 0.076 });

      // 3. Central Holographic Pitch Ladder & Artificial Horizon
      const hudR = Math.min(W * 0.16, H * 0.24);
      c.save();
      c.beginPath(); c.arc(cx, cy + H * 0.03, hudR, 0, Math.PI * 2); c.clip();
      c.translate(cx, cy + H * 0.03);
      c.rotate(-deg(S.roll));
      const pOff = clamp(S.pitch / 35, -0.8, 0.8) * hudR;
      c.shadowColor = '#2ef2ff'; c.shadowBlur = 10;
      line(c, -hudR * 0.9, pOff, -hudR * 0.18, pOff, '#39ff7a', 2.4);
      line(c, hudR * 0.18, pOff, hudR * 0.9, pOff, '#39ff7a', 2.4);
      for (const degMark of [-20, -10, 10, 20]) {
        const yy = pOff - (degMark / 35) * hudR;
        const w = hudR * 0.34;
        c.setLineDash(degMark < 0 ? [6, 5] : []);
        line(c, -w, yy, -hudR * 0.12, yy, 'rgba(46,242,255,.7)', 1.6);
        line(c, hudR * 0.12, yy, w, yy, 'rgba(46,242,255,.7)', 1.6);
        c.setLineDash([]);
        txt(c, `${degMark > 0 ? '+' : ''}${degMark}`, w + hudR * 0.06, yy, H * 0.017, 'rgba(46,242,255,.75)', { align: 'left', base: 'middle', font: F.mono });
      }
      c.restore();
      // Fixed central gunship flight-path reticle
      c.save(); c.shadowColor = '#ffb020'; c.shadowBlur = 10;
      const hcy = cy + H * 0.03;
      line(c, cx - hudR * 0.24, hcy, cx - hudR * 0.08, hcy, '#ffb020', 3);
      line(c, cx + hudR * 0.08, hcy, cx + hudR * 0.24, hcy, '#ffb020', 3);
      line(c, cx - hudR * 0.08, hcy, cx - hudR * 0.08, hcy + hudR * 0.06, '#ffb020', 3);
      line(c, cx + hudR * 0.08, hcy, cx + hudR * 0.08, hcy + hudR * 0.06, '#ffb020', 3);
      circle(c, cx, hcy, 3.5, '#ffb020');
      c.restore();

      // 4. Curved Holographic Left Wing: SPEED ARC & VELOCITY
      const arcR = Math.min(W * 0.215, H * 0.34);
      const vRatio = clamp(S.speed / 260, 0, 1);
      const segs = 28;
      for (let i = 0; i < segs; i++) {
        const a1 = deg(142 + (i / segs) * 76), a2 = deg(142 + ((i + 0.72) / segs) * 76);
        const lit = i < Math.round(vRatio * segs);
        const col = i < segs * 0.65 ? '#2ef2ff' : i < segs * 0.85 ? '#ffb020' : '#ff2e9a';
        c.beginPath(); c.arc(cx, hcy, arcR, a1, a2);
        c.lineWidth = H * 0.024; c.lineCap = 'butt';
        c.strokeStyle = lit ? col : 'rgba(46,242,255,.1)';
        if (lit) { c.shadowColor = col; c.shadowBlur = 12; }
        c.stroke(); c.shadowBlur = 0;
      }
      // Side zones between the canopy struts and the arcs: readouts are centred and fitted inside them
      const strutX = W * (0.14 - 0.085 * clamp((hcy / H) / 0.58, 0, 1));          // A-pillar edge at HUD height
      const zoneL = strutX + W * 0.012, zoneR = W * 0.5 - arcR - H * 0.012 - W * 0.014;
      const zoneW = Math.max(40, zoneR - zoneL), zoneMid = (zoneL + zoneR) / 2;
      const lx = zoneMid + px * 0.2, ly = hcy;
      txt(c, 'VELOCITY', lx, ly - H * 0.09, H * 0.018, '#79d9e8', { font: F.mono, weight: '700', maxW: zoneW });
      txt(c, D.src === 'none' && eggK < 0 ? '---' : String(S.speed | 0), lx, ly + H * 0.03, H * 0.11, eggK >= 0 ? '#ff2e9a' : '#ffffff', { font: F.mono, weight: '800', glow: '#2ef2ff', maxW: zoneW });
      txt(c, 'KM/H · ' + (D.src === 'car' ? 'CAR LINK' : D.src === 'gps' ? 'GPS LOCK' : 'STANDBY'), lx, ly + H * 0.075, H * 0.017, '#2ef2ff', { font: F.mono, weight: '700', maxW: zoneW });

      // 5. Curved Holographic Right Wing: THRUST / RPM & G-VECTOR
      const rpmRatio = clamp(S.rpm / 8500, 0, 1);
      for (let i = 0; i < segs; i++) {
        const a1 = deg(38 - (i / segs) * 76), a2 = deg(38 - ((i + 0.72) / segs) * 76);
        const lit = i < Math.round(rpmRatio * segs);
        const col = i < segs * 0.6 ? '#39ff7a' : i < segs * 0.82 ? '#ffb020' : '#ff2e9a';
        c.beginPath(); c.arc(cx, hcy, arcR, a2, a1);
        c.lineWidth = H * 0.024; c.lineCap = 'butt';
        c.strokeStyle = lit ? col : 'rgba(57,255,122,.09)';
        if (lit) { c.shadowColor = col; c.shadowBlur = 12; }
        c.stroke(); c.shadowBlur = 0;
      }
      // Live G-Radar centred in the right zone (opaque backing so star streaks never run through its text)
      const gr = Math.min(zoneW * 0.46, H * 0.125), gx = W - zoneMid + px * 0.2;
      circle(c, gx, hcy, gr, '#04101c');
      drawGMeter(c, gx, hcy, gr, { bg: 'rgba(4,14,24,.9)', ringCol: 'rgba(46,242,255,.32)', dotCol: '#ff2e9a', trailCol: '#2ef2ff', textCol: '#ffffff', muted: '#79d9e8' });

      // 6. Top Annunciator Bar & Title (title fitted between the annunciators and the chip)
      // On the right: on the left they sat under the look's name chip ("…ARO LINK" half hidden).
      const annX = i => W * 0.945 - (4 - i) * W * 0.042;
      ['PWR', 'NAV', 'GYRO', 'BARO', 'LINK'].forEach((nm, i) => {
        const ax = annX(i), ay = H * 0.042;
        const on = boot > i * 0.16 && (D.driving || i !== 4 || ((S.t / 450) | 0) % 2 === 0);
        const col = i === 0 ? '#39ff7a' : i === 4 ? '#ffb020' : '#2ef2ff';
        if (on) { c.shadowColor = col; c.shadowBlur = 8; }
        circle(c, ax, ay, H * 0.008, on ? col : '#182430');
        c.shadowBlur = 0;
        txt(c, nm, ax, ay + H * 0.025, H * 0.013, '#7aa4b8', { font: F.mono, weight: '700', maxW: W * 0.038 });
      });
      const tHalf = Math.min(annX(0) - W * 0.5 - W * 0.03, CK.titleMaxW(this, W * 0.5, 'center') / 2);
      txt(c, `◢  ${titleFor(this)}  ◣`, W * 0.5, H * 0.044, H * 0.028, '#2ef2ff', { font: F.mono, weight: '800', glow: '#2ef2ff', maxW: tHalf * 2 });

      // 7. Lower Holographic Console Wings
      const boxY = H * 0.655, boxH = H * 0.24;
      // Left Ship Systems Telemetry
      chamfRect(c, W * 0.025, boxY, W * 0.33, boxH, 16 * u, 'rgba(6,16,28,.82)', 'rgba(46,242,255,.45)', 1.8);
      drawTripGrid(c, W * 0.025, boxY + H * 0.015, W * 0.33, boxH - H * 0.03, { keyCol: '#6ea5b8', valCol: '#e8fbff', font: F.mono });

      // Center Chronometer + Gear/Drive Mode
      const ccW = W * 0.25, ccX = W * 0.375;
      chamfRect(c, ccX, boxY + H * 0.015, ccW, boxH - H * 0.015, 14 * u, 'rgba(8,12,22,.88)', 'rgba(255,46,154,.45)', 1.8);
      const now = new Date();
      const tStr = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
      txt(c, 'CHRONOMETER · GEAR ' + gearTxt(), W * 0.5, boxY + H * 0.052, H * 0.016, '#ff6ec7', { font: F.mono, weight: '700', maxW: ccW * 0.84 });
      draw7Seg(c, tStr, W * 0.5, boxY + H * 0.168, Math.min(H * 0.086, ccW * 0.84 / 3.2), '#2ef2ff', 'center', 'rgba(46,242,255,.08)');
      txt(c, `PITCH ${S.pitch | 0}° · ROLL ${S.roll | 0}° · ALT ${D.alt == null ? '—' : (D.alt | 0) + 'm'}`, W * 0.5, boxY + H * 0.215, H * 0.016, '#79d9e8', { font: F.mono, maxW: ccW * 0.84 });

      // Right Atmospheric Weather Panel
      chamfRect(c, W * 0.645, boxY, W * 0.33, boxH, 16 * u, 'rgba(6,16,28,.82)', 'rgba(46,242,255,.45)', 1.8);
      drawWeatherCompact(c, W * 0.65, boxY + H * 0.004, W * 0.32, boxH - H * 0.008, { ink: '#e8fbff', muted: '#6ea5b8', accent: '#2ef2ff', font: F.mono });

      // Bottom Now Playing or scanner Scanner
      if (!drawNowPlayingDock(c, { y: H * 0.948, bg: 'rgba(4,16,26,.9)', border: 'rgba(46,242,255,.55)', accent: '#39ff7a', font: F.mono })) {
        if (!D.driving) {
          const n = 22, bw = W * 0.42, x0 = W * 0.5 - bw / 2, cw = bw / n;
          const k = (S.t % 1500) / 1500, pos = (k < 0.5 ? k * 2 : 2 - k * 2) * (n - 1);
          for (let i = 0; i < n; i++) {
            const a = Math.max(0.08, 1 - Math.abs(i - pos) / 3.8);
            c.save(); if (a > 0.5) { c.shadowColor = '#ff2e55'; c.shadowBlur = 12; }
            rrect(c, x0 + i * cw + 2, H * 0.938, cw - 4, H * 0.02, 4, `rgba(255,46,85,${a})`);
            c.restore();
          }
        }
      }
      drawThemeChip(c, this, { bg: 'rgba(4,16,28,.82)', border: 'rgba(46,242,255,.55)', ink: '#e8fbff', accent: '#2ef2ff' });
    }
  });

  // =========================================================================
  // 2. HYPER-EV PANORAMIC GLASS COCKPIT (ev)
  // =========================================================================
  CK.register({
    id: 'ev', cat: 'futuristic',
    name: 'HYPER-EV GLASS',
    title: 'LAYBY · HYPER-EV',
    subtitle: '3D Road · Curved OLED',
    accent: '#00d2ff', swatch: ['#0b1c2e', '#05090f'],

    buildBg(c, W, H) {
      c.fillStyle = lin(c, 0, 0, 0, H, ['#08101c', '#0e1928', '#060a10']);
      c.fillRect(0, 0, W, H);
      // Ambient turquoise halo behind floating curved display
      c.fillStyle = rad(c, W * 0.5, H * 0.42, H * 0.05, W * 0.52, ['rgba(0,210,255,.16)', 'rgba(48,209,88,.06)', 'rgba(0,0,0,0)']);
      c.fillRect(0, 0, W, H);
      // Curved panoramic OLED bezel housing
      c.save();
      c.beginPath();
      c.moveTo(W * 0.02, H * 0.14);
      c.quadraticCurveTo(W * 0.5, H * 0.05, W * 0.98, H * 0.14);
      c.lineTo(W * 0.96, H * 0.88);
      c.quadraticCurveTo(W * 0.5, H * 0.94, W * 0.04, H * 0.88);
      c.closePath();
      c.fillStyle = lin(c, 0, H * 0.08, 0, H * 0.92, ['rgba(14,22,34,.92)', 'rgba(7,11,18,.96)']);
      c.fill();
      c.lineWidth = 2.5; c.strokeStyle = lin(c, 0, 0, W, 0, ['rgba(0,210,255,.15)', 'rgba(0,210,255,.65)', 'rgba(48,209,88,.55)', 'rgba(0,210,255,.15)']);
      c.stroke();
      c.restore();
    },

    buildFg(c, W, H) {
      // Soft diagonal glass sheen across panoramic OLED
      c.fillStyle = lin(c, 0, 0, W * 0.5, H * 0.6, ['rgba(255,255,255,.045)', 'rgba(255,255,255,0)']);
      c.fillRect(0, 0, W, H * 0.55);
    },

    draw(c, W, H, D, S, CK, { px, py }) {
      const cx = W * 0.5, u = H / 720;
      // 1. Centre column, stacked top to bottom with no overlap:
      //    giant speed → KM/H → P R N D strip → 3D road ribbon (curves with lateral G) with the car.
      txt(c, D.src === 'none' ? '—' : String(S.speed | 0), cx, H * 0.325, H * 0.185, '#ffffff', { font: F.sans, weight: '200', glow: 'rgba(0,210,255,.4)', maxW: W * 0.3 });
      txt(c, 'KM/H', cx, H * 0.372, H * 0.024, '#00d2ff', { font: F.sans, weight: '700', maxW: W * 0.2 });
      ['P', 'R', 'N', 'D'].forEach((g, i) => {
        const active = (S.speed > 1 ? 'D' : 'P') === g;
        txt(c, g, cx + (i - 1.5) * W * 0.032, H * 0.428, H * 0.028, active ? '#30d158' : 'rgba(255,255,255,.28)', { font: F.sans, weight: active ? '800' : '400' });
      });

      c.save();
      const horizonY = H * 0.455, bottomY = H * 0.68;
      c.beginPath(); c.rect(W * 0.32, horizonY - 2, W * 0.36, bottomY - horizonY + 2); c.clip();
      const curve = clamp(-S.lx * W * 0.14, -W * 0.14, W * 0.14);
      const topHalf = W * 0.03, botHalf = W * 0.16;
      // Road surface gradient
      c.beginPath();
      c.moveTo(cx - topHalf + curve * 0.6, horizonY);
      c.lineTo(cx + topHalf + curve * 0.6, horizonY);
      c.quadraticCurveTo(cx + W * 0.075 + curve * 0.2, (horizonY + bottomY) * 0.5, cx + botHalf, bottomY);
      c.lineTo(cx - botHalf, bottomY);
      c.quadraticCurveTo(cx - W * 0.075 + curve * 0.2, (horizonY + bottomY) * 0.5, cx - topHalf + curve * 0.6, horizonY);
      c.closePath();
      c.fillStyle = lin(c, 0, horizonY, 0, bottomY, ['rgba(0,210,255,.04)', 'rgba(0,210,255,.22)']);
      c.fill();
      // Glowing lane rails
      for (const sgn of [-1, 1]) {
        c.beginPath();
        c.moveTo(cx + sgn * topHalf + curve * 0.6, horizonY);
        c.quadraticCurveTo(cx + sgn * W * 0.078 + curve * 0.2, (horizonY + bottomY) * 0.5, cx + sgn * (botHalf - W * 0.005), bottomY);
        c.strokeStyle = '#00d2ff'; c.lineWidth = 3; c.shadowColor = '#00d2ff'; c.shadowBlur = 10; c.stroke(); c.shadowBlur = 0;
      }
      // Animated dashed center line
      const off = D.driving ? 0 : ((S.t * (0.0005 + S.speed * 0.00003)) % 1);
      for (let k = 0; k < 5; k++) {
        const t1 = Math.pow((k + off) / 5, 1.8), t2 = Math.pow(Math.min(1, (k + off + 0.42) / 5), 1.8);
        const y1 = horizonY + t1 * (bottomY - horizonY), y2 = horizonY + t2 * (bottomY - horizonY);
        if (y1 > bottomY - H * 0.085) continue; // keep clear of the car
        const x1 = cx + curve * 0.6 * Math.pow(1 - t1, 1.5), x2 = cx + curve * 0.6 * Math.pow(1 - t2, 1.5);
        line(c, x1, y1, x2, Math.min(y2, bottomY - H * 0.085), 'rgba(255,255,255,.55)', 1.5 + t1 * 4);
      }
      // Sleek minimalist car silhouette at bottom of lane
      rrect(c, cx - W * 0.036, bottomY - H * 0.072, W * 0.072, H * 0.055, 14 * u, lin(c, 0, bottomY - H * 0.08, 0, bottomY, ['#dce8f5', '#6b859e']), '#00d2ff', 2);
      c.save(); c.shadowColor = '#ff3b30'; c.shadowBlur = 12;
      line(c, cx - W * 0.028, bottomY - H * 0.03, cx + W * 0.028, bottomY - H * 0.03, '#ff3b30', 3.5);
      c.restore();
      c.restore();

      // 3. Left Giant Translucent Power / Speed Arc Pod
      const lr = Math.min(W * 0.135, H * 0.22), lcx = W * 0.19 + px * 0.4, lcy = H * 0.42;
      circle(c, lcx, lcy, lr, 'rgba(255,255,255,.03)', 'rgba(255,255,255,.1)', 1.5);
      const startA = deg(135), spanA = deg(270);
      c.beginPath(); c.arc(lcx, lcy, lr * 0.86, startA, startA + spanA);
      c.lineWidth = lr * 0.12; c.strokeStyle = 'rgba(255,255,255,.08)'; c.lineCap = 'round'; c.stroke();
      const vRat = clamp(S.speed / 260, 0.02, 1);
      c.save(); c.shadowColor = '#00d2ff'; c.shadowBlur = 16;
      c.beginPath(); c.arc(lcx, lcy, lr * 0.86, startA, startA + spanA * vRat);
      c.lineWidth = lr * 0.12; c.strokeStyle = lin(c, lcx - lr, lcy, lcx + lr, lcy, ['#00d2ff', '#30d158', '#ffb020']); c.lineCap = 'round'; c.stroke();
      c.restore();
      txt(c, `${Math.round(S.boost * 100)}%`, lcx, lcy + lr * 0.06, lr * 0.34, '#ffffff', { font: F.sans, weight: '300', maxW: lr * 1.2 });
      txt(c, 'POWER OUTPUT', lcx, lcy + lr * 0.28, lr * 0.105, '#7ea8be', { font: F.sans, weight: '700', maxW: lr * 1.25 });
      txt(c, D.fuel != null ? `BATT ${D.fuel | 0}% · ${Math.round(D.range || 0)} km` : `TRIP ${(D.trip || 0).toFixed(1)} km`, lcx, lcy + lr * 0.46, lr * 0.095, '#30d158', { font: F.mono, weight: '700', maxW: lr * 1.1 });

      // 4. Right Translucent G-Force + Compass Pod
      const rcx = W * 0.81 + px * 0.4;
      drawGMeter(c, rcx, lcy, lr * 0.88, { bg: 'rgba(255,255,255,.03)', ringCol: 'rgba(0,210,255,.24)', dotCol: '#00d2ff', trailCol: '#30d158', textCol: '#ffffff', muted: '#7ea8be' });
      txt(c, `${String(D.heading | 0).padStart(3, '0')}° ${compass(D.heading || 0)}`, rcx, lcy - lr * 1.02, H * 0.023, '#00d2ff', { font: F.mono, weight: '700', maxW: lr * 1.6 });

      // 5. Bottom Frosted Glass Cards (Trip · Time · Weather)
      const cardY = H * 0.70, cardH = H * 0.165;
      rrect(c, W * 0.06, cardY, W * 0.28, cardH, 18 * u, 'rgba(255,255,255,.055)', 'rgba(255,255,255,.12)', 1.2);
      drawTripGrid(c, W * 0.06, cardY + 6 * u, W * 0.28, cardH - 12 * u, { keyCol: '#7ea8be', valCol: '#f0f7ff', font: F.mono, keyFont: F.sans });
      rrect(c, W * 0.36, cardY, W * 0.28, cardH, 18 * u, 'rgba(255,255,255,.055)', 'rgba(0,210,255,.25)', 1.2);
      const now = new Date();
      txt(c, `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`, cx, cardY + cardH * 0.45, H * 0.078, '#ffffff', { base: 'middle', weight: '200', maxW: W * 0.24 });
      txt(c, now.toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short' }).toUpperCase(), cx, cardY + cardH * 0.84, H * 0.018, '#7ea8be', { base: 'middle', weight: '700', maxW: W * 0.24 });
      rrect(c, W * 0.66, cardY, W * 0.28, cardH, 18 * u, 'rgba(255,255,255,.055)', 'rgba(255,255,255,.12)', 1.2);
      drawWeatherCompact(c, W * 0.665, cardY + cardH * 0.03, W * 0.27, cardH * 0.94, { ink: '#f0f7ff', muted: '#7ea8be', accent: '#00d2ff' });

      // Header + Now Playing + Chip
      txt(c, titleFor(this), W * 0.95, H * 0.055, H * 0.027, '#dce8f5', { align: 'right', weight: '300', maxW: CK.titleMaxW(this, W * 0.95) });
      drawNowPlayingDock(c, { y: H * 0.945, bg: 'rgba(12,20,32,.88)', border: 'rgba(0,210,255,.4)', accent: '#30d158' });
      drawThemeChip(c, this, { bg: 'rgba(12,20,32,.8)', border: 'rgba(0,210,255,.45)', ink: '#e8f5ff', accent: '#00d2ff' });
    }
  });

  // =========================================================================
  // 3. NEON 1985 (synth)
  // =========================================================================
  CK.register({
    id: 'synth', cat: 'futuristic',
    name: 'NEON 1985',
    title: 'LAYBY · NEON 1985',
    subtitle: 'Retro LED Panel · Synth Grid',
    accent: '#ff3cac', swatch: ['#3b0852', '#120024'],

    buildBg(c, W, H) {
      // Sunset synthwave sky
      c.fillStyle = lin(c, 0, 0, 0, H * 0.52, ['#0c0020', '#3d065e', '#c9237d', '#ff7b3b']);
      c.fillRect(0, 0, W, H * 0.52);
      // Striped retro sun
      const sx = W * 0.5, sy = H * 0.42, sr = H * 0.24;
      c.save(); c.beginPath(); c.arc(sx, sy, sr, 0, Math.PI * 2); c.clip();
      c.fillStyle = lin(c, 0, sy - sr, 0, sy + sr, ['#ffe234', '#ff3cac']);
      c.fillRect(sx - sr, sy - sr, sr * 2, sr * 2);
      for (let k = 0; k < 7; k++) {
        c.fillStyle = '#3d065e';
        c.fillRect(sx - sr, sy + k * sr * 0.145, sr * 2, sr * (0.02 + k * 0.012));
      }
      c.restore();

      // Perspective neon floor behind lower binnacle
      c.fillStyle = '#120024'; c.fillRect(0, H * 0.52, W, H * 0.48);

      // Brushed stainless-steel DMC dashboard binnacle frame (bottom half)
      c.save();
      c.beginPath();
      c.moveTo(0, H * 0.54); c.lineTo(W * 0.18, H * 0.48); c.lineTo(W * 0.82, H * 0.48); c.lineTo(W, H * 0.54);
      c.lineTo(W, H); c.lineTo(0, H); c.closePath();
      c.clip();
      fillBrushedMetal(c, 0, H * 0.48, W, H * 0.52, '#5c616a', '#2c3037', '#444952');
      c.restore();
      // Stainless edge highlight + magenta neon strip
      c.save(); c.shadowColor = '#ff3cac'; c.shadowBlur = 14;
      c.beginPath(); c.moveTo(0, H * 0.54); c.lineTo(W * 0.18, H * 0.48); c.lineTo(W * 0.82, H * 0.48); c.lineTo(W, H * 0.54);
      c.strokeStyle = '#ff3cac'; c.lineWidth = 3; c.stroke();
      c.restore();
    },

    draw(c, W, H, D, S, CK) {
      const u = H / 720;
      // Animated perspective laser grid above the binnacle edge
      const off = D.driving ? 0 : (S.t / 350) % 1;
      for (let k = 0; k < 5; k++) {
        const y = H * 0.52 + Math.pow((k + off) / 5, 1.8) * H * 0.04;
        line(c, 0, y, W, y, 'rgba(255,60,172,.55)', 1.5);
      }

      // Header
      txt(c, titleFor(this), W * 0.5, H * 0.055, H * 0.036, '#ffd319', { font: F.sans, weight: '900', italic: true, glow: '#ff3cac', maxW: CK.titleMaxW(this, W * 0.5, 'center') });

      // 1. Centerpiece Top: Iconic 3-Row LED PANEL Display!
      const tcW = W * 0.36, tcH = H * 0.34, tcX = W * 0.5 - tcW / 2, tcY = H * 0.105;
      rrect(c, tcX, tcY, tcW, tcH, 10 * u, '#13151a', '#7c8490', 3);
      const now = new Date();
      const months = ['JAN', 'FEB', 'MAR', 'APR', 'MAY', 'JUN', 'JUL', 'AUG', 'SEP', 'OCT', 'NOV', 'DEC'];
      const hh = String(now.getHours()).padStart(2, '0'), mm = String(now.getMinutes()).padStart(2, '0');
      const fmt = d => `${months[d.getMonth()]} ${String(d.getDate()).padStart(2, '0')} ${d.getFullYear()}  ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
      const rows = [
        { lbl: 'TRIP STARTED', val: fmt(new Date(now.getTime() - (D.driveMin || 0) * 60000)), col: '#ff3529', tagBg: '#7a110c' },
        { lbl: 'PRESENT TIME', val: fmt(now), col: '#39ff5a', tagBg: '#0c5c1f' },
        { lbl: 'DISTANCE TODAY', val: `${(D.trip || 0).toFixed(1)} KM`, col: '#ffaa1d', tagBg: '#734406' },
      ];
      rows.forEach((rw, i) => {
        const ry = tcY + H * 0.014 + i * (tcH * 0.325);
        rrect(c, tcX + 10 * u, ry, tcW - 20 * u, tcH * 0.285, 5 * u, '#070609', '#383d46', 1.5);
        rrect(c, tcX + tcW * 0.27, ry + tcH * 0.2, tcW * 0.46, tcH * 0.075, 3 * u, rw.tagBg);
        txt(c, rw.lbl, tcX + tcW * 0.5, ry + tcH * 0.239, H * 0.0125, '#ffffff', { base: 'middle', font: F.mono, weight: '800', maxW: tcW * 0.43 });
        txt(c, rw.val, tcX + tcW * 0.5, ry + tcH * 0.105, Math.min(H * 0.027, tcW * 0.06), rw.col, { base: 'middle', font: F.mono, weight: '800', glow: rw.col, maxW: tcW * 0.86 });
      });

      // 2. Left Top Pod: Digital 88-Style Vacuum-Fluorescent Speedometer
      const spX = W * 0.16, spY = H * 0.28, spR = Math.min(W * 0.125, H * 0.175);
      rrect(c, spX - spR * 1.15, spY - spR * 0.95, spR * 2.3, spR * 1.9, 12 * u, 'rgba(12,6,24,.9)', '#ff3cac', 2.5);
      txt(c, 'DIGITAL SPEEDO', spX, spY - spR * 0.65, H * 0.019, '#ffd319', { font: F.mono, weight: '800', maxW: spR * 2.0 });
      draw7Seg(c, D.src === 'none' ? '---' : String(S.speed | 0).padStart(3, ' '), spX, spY + spR * 0.28, spR * 0.78, '#2bd2ff', 'center', 'rgba(43,210,255,.08)');
      // Speed progress LED strip toward 141.6 km/h (88 mph)
      const bars = 16, lit = Math.round(clamp(S.speed / 142, 0, 1) * bars);
      for (let i = 0; i < bars; i++) {
        const bx = spX - spR * 0.92 + i * (spR * 1.84 / bars);
        const col = i < 10 ? '#2bd2ff' : i < 14 ? '#ffd319' : '#ff3529';
        rrect(c, bx, spY + spR * 0.42, spR * 0.085, spR * 0.2, 2, i < lit ? col : 'rgba(255,255,255,.08)');
      }
      txt(c, 'KM/H · TARGET 142', spX, spY + spR * 0.84, H * 0.016, '#e5a4ff', { font: F.mono, maxW: spR * 2.0 });

      // 3. Right Top Pod: Retro CRT Horizon. Sits below the chip, with the heading label in its own strip above it.
      const rx = W * 0.84;
      const podTop = H * 0.105, podBot = H * 0.46;
      const hdgY = podTop + H * 0.022;
      const rr = Math.min(W * 0.11, (podBot - hdgY - H * 0.03) / 2.12);
      const rcy = hdgY + H * 0.024 + rr * 1.06;
      txt(c, `HDG ${String(D.heading | 0).padStart(3, '0')}° ${compass(D.heading || 0)}`, rx, hdgY, H * 0.02, '#2bd2ff', { base: 'middle', font: F.mono, weight: '800', maxW: W * 0.26 });
      circle(c, rx, rcy, rr * 1.06, '#0d041a', '#2bd2ff', 3);
      drawHorizon(c, rx, rcy, rr * 0.96, { sky: ['#25004d', '#ff3cac'], gnd: ['#120024', '#060012'], accent: '#ffd319', grid: true });

      // 4. Lower Brushed Steel Console: Trip · Flux Meter · Weather
      const by = H * 0.555, bh = H * 0.32;
      rrect(c, W * 0.035, by, W * 0.30, bh, 10 * u, '#0a0710', '#ff3cac', 2);
      drawTripGrid(c, W * 0.035, by + 10 * u, W * 0.30, bh - 20 * u, { keyCol: '#ff7bc9', valCol: '#2bd2ff', font: F.mono });

      // Center Flux / G-Force Unit
      rrect(c, W * 0.355, by, W * 0.29, bh, 10 * u, '#12141a', '#8c94a0', 2.5);
      const fcx = W * 0.5, fcy = by + bh * 0.52;
      c.save(); c.shadowColor = '#ffd319'; c.shadowBlur = 18;
      const fl = bh * 0.3;
      line(c, fcx, fcy, fcx - fl * 0.85, fcy - fl * 0.65, '#ffe26a', 5 * u);
      line(c, fcx, fcy, fcx + fl * 0.85, fcy - fl * 0.65, '#ffe26a', 5 * u);
      line(c, fcx, fcy, fcx, fcy + fl * 0.85, '#ffe26a', 5 * u);
      circle(c, fcx, fcy, 8 * u, '#ffffff');
      c.restore();
      txt(c, `${'G-FORCE'} · ${(D.g || 1).toFixed(2)} G`, fcx, by + bh * 0.13, H * 0.02, '#ffd319', { base: 'middle', font: F.mono, weight: '800', maxW: W * 0.26 });
      txt(c, `${rpmTxt()} · GEAR ${gearTxt()}`, fcx, by + bh * 0.9, H * 0.019, '#2bd2ff', { base: 'middle', font: F.mono, weight: '700', maxW: W * 0.26 });

      // Right Weather CRT
      rrect(c, W * 0.665, by, W * 0.30, bh, 10 * u, '#0a0710', '#2bd2ff', 2);
      drawWeatherCompact(c, W * 0.67, by + bh * 0.02, W * 0.29, bh * 0.96, { ink: '#2bd2ff', muted: '#e5a4ff', accent: '#ff3cac', font: F.mono });

      drawNowPlayingDock(c, { y: H * 0.945, bg: 'rgba(18,4,34,.92)', border: '#ff3cac', accent: '#ffd319', font: F.mono });
      drawThemeChip(c, this, { bg: 'rgba(20,4,38,.85)', border: '#ff3cac', ink: '#ffd319', accent: '#2bd2ff' });
    }
  });

  // =========================================================================
  // 4. TOKYO MIDNIGHT JDM TURBO (tuner)
  // =========================================================================
  CK.register({
    id: 'tuner', cat: 'futuristic',
    name: 'TOKYO MIDNIGHT',
    title: 'LAYBY · MIDNIGHT TUNER',
    subtitle: 'Carbon Hood · MFD Boost',
    accent: '#00f0ff', swatch: ['#240747', '#080214'],

    buildBg(c, W, H) {
      // Night Tokyo skyline upper viewport
      c.fillStyle = lin(c, 0, 0, 0, H * 0.45, ['#09021c', '#230742', '#0b041c']);
      c.fillRect(0, 0, W, H);
      const R = rnd(77);
      let bx = 0;
      while (bx < W) {
        const bw = W * (0.03 + R() * 0.045), bh = H * (0.14 + R() * 0.24);
        c.fillStyle = '#0f0524'; c.fillRect(bx, H * 0.42 - bh, bw, bh);
        for (let k = 0; k < 14; k++) {
          if (R() > 0.45) {
            c.fillStyle = ['rgba(0,240,255,.5)', 'rgba(255,43,214,.5)', 'rgba(255,230,0,.45)'][k % 3];
            c.fillRect(bx + R() * bw * 0.78, H * 0.42 - R() * bh * 0.9, bw * 0.1, H * 0.01);
          }
        }
        bx += bw + W * 0.004;
      }

      // Sculpted wet-carbon JDM dashboard cowl
      c.save();
      c.beginPath();
      c.moveTo(0, H * 0.36);
      c.quadraticCurveTo(W * 0.26, H * 0.15, W * 0.5, H * 0.22);
      c.quadraticCurveTo(W * 0.76, H * 0.15, W, H * 0.36);
      c.lineTo(W, H); c.lineTo(0, H); c.closePath();
      c.clip();
      fillCarbon(c, 0, H * 0.14, W, H * 0.86, 9, '#0b0c12');
      c.restore();

      // Glowing RGB neon light-pipe contour along cowl
      c.save(); c.shadowColor = '#ff2bd6'; c.shadowBlur = 16;
      c.beginPath();
      c.moveTo(0, H * 0.36);
      c.quadraticCurveTo(W * 0.26, H * 0.15, W * 0.5, H * 0.22);
      c.quadraticCurveTo(W * 0.76, H * 0.15, W, H * 0.36);
      c.strokeStyle = lin(c, 0, 0, W, 0, ['#00f0ff', '#b84dff', '#ff2bd6', '#00f0ff']);
      c.lineWidth = 3.5; c.stroke();
      c.restore();
    },

    draw(c, W, H, D, S, CK, { px }) {
      const u = H / 720;
      // Header: chip left, katakana tagline centred, title right; each fitted to its own slot
      const jp = '東京ミッドナイト · TURBO';
      const jpMax = CK.titleMaxW(this, W * 0.5, 'center');
      const jpW = Math.min(jpMax, CK.textW(c, jp, H * 0.022, { font: F.sans, weight: '800' }));
      txt(c, titleFor(this), W * 0.96, H * 0.058, H * 0.032, '#00f0ff', { align: 'right', font: F.sans, weight: '900', italic: true, glow: '#00f0ff', maxW: W * 0.5 - jpW / 2 - W * 0.02 - W * 0.04 });
      txt(c, jp, W * 0.5, H * 0.055, H * 0.022, '#ff2bd6', { font: F.sans, weight: '800', glow: '#ff2bd6', maxW: jpMax });

      // Centre MFD + right column are fixed; the tach radius comes from the space left of the MFD.
      const mW = W * 0.29, mH = H * 0.58, mX = W * 0.5 - mW / 2, mY = H * 0.27;
      const zl = W * 0.02, zr = mX - W * 0.014;
      const tr = Math.min((zr - zl) / 2.1, H * 0.27);
      const tx = (zl + zr) / 2 + px * 0.3, ty = H * 0.56;

      // 1. Left Large Rainbow-Arc Digital Tachometer + Shift LEDs (inside the dial, above the speed)
      circle(c, tx, ty, tr * 1.04, 'rgba(6,4,14,.92)', '#b84dff', 3);
      const segs = 44, rpmR = clamp(S.rpm / 8500, 0, 1), lit = Math.round(rpmR * segs);
      for (let i = 0; i < segs; i++) {
        const a1 = deg(135 + (i / segs) * 270), a2 = deg(135 + ((i + 0.65) / segs) * 270);
        const col = `hsl(${(185 + (i / segs) * 165) % 360},100%,60%)`;
        c.beginPath(); c.arc(tx, ty, tr * 0.86, a1, a2);
        c.lineWidth = tr * (0.10 + (i / segs) * 0.07); c.lineCap = 'butt';
        c.strokeStyle = i < lit ? col : 'rgba(255,255,255,.06)';
        if (i < lit) { c.shadowColor = col; c.shadowBlur = 10; }
        c.stroke(); c.shadowBlur = 0;
      }
      drawShiftLights(c, tx, ty - tr * 0.47, tr * 0.86, tr * 0.034, rpmR, 9);
      txt(c, D.src === 'none' ? '---' : String(S.speed | 0), tx, ty + tr * 0.17, tr * 0.5, '#00f0ff', { font: F.sans, weight: '900', italic: true, glow: '#00f0ff', maxW: tr * 1.18 });
      txt(c, 'KM/H · 速度', tx, ty + tr * 0.36, tr * 0.11, '#ff2bd6', { font: F.sans, weight: '800', maxW: tr * 1.0 });
      // Gear badge
      rrect(c, tx - tr * 0.2, ty + tr * 0.45, tr * 0.4, tr * 0.28, 8 * u, '#160628', '#ffe600', 2);
      txt(c, gearTxt(), tx, ty + tr * 0.60, tr * 0.2, '#ffe600', { base: 'middle', font: F.mono, weight: '900', maxW: tr * 0.32 });

      // 2. Center Iconic R34 MFD (Multi-Function Display)
      rrect(c, mX, mY, mW, mH, 12 * u, '#060812', '#00f0ff', 2.5);
      rrect(c, mX + 6 * u, mY + 6 * u, mW - 12 * u, H * 0.044, 6 * u, 'rgba(0,240,255,.16)');
      txt(c, 'MFD · BOOST / G-FORCE / TRIP', mX + mW / 2, mY + 6 * u + H * 0.023, H * 0.018, '#00f0ff', { base: 'middle', font: F.mono, weight: '800', maxW: mW - 36 * u });

      // Boost Bar (BAR)
      const boostBar = (S.boost * 1.8 - 0.3).toFixed(2);
      const padM = 16 * u;
      const bf = txt(c, `${boostBar} BAR`, mX + mW - padM, mY + H * 0.088, H * 0.022, '#ffe600', { align: 'right', font: F.mono, weight: '800', maxW: mW * 0.42 });
      txt(c, 'TURBO BOOST', mX + padM, mY + H * 0.088, H * 0.017, '#b8a0d8', { align: 'left', font: F.mono, weight: '700', maxW: mW - padM * 2 - bf.width - padM });
      rrect(c, mX + padM, mY + H * 0.102, mW - padM * 2, H * 0.032, 4 * u, 'rgba(255,255,255,.07)');
      rrect(c, mX + padM, mY + H * 0.102, (mW - padM * 2) * clamp(S.boost, 0.05, 1), H * 0.032, 4 * u, lin(c, mX, 0, mX + mW, 0, ['#00f0ff', '#b84dff', '#ff2bd6', '#ffe600']));

      // Embedded MFD G-Force Plot + Horizon (two separate circles with a clear gap)
      const gR = Math.min(mW * 0.2, H * 0.115);
      drawGMeter(c, mX + mW * 0.27, mY + H * 0.275, gR, { bg: '#0c081a', ringCol: 'rgba(184,77,255,.4)', dotCol: '#ff2bd6', trailCol: '#00f0ff' });
      drawHorizon(c, mX + mW * 0.73, mY + H * 0.275, gR, { sky: ['#1d053b', '#6d0d8a'], gnd: ['#14001f', '#040008'], accent: '#00f0ff' });

      // MFD Bottom Telemetry Grid
      drawTripGrid(c, mX + 4, mY + H * 0.405, mW - 8, mH - H * 0.415, { keyCol: '#9d85bd', valCol: i => (i % 2 ? '#00f0ff' : '#39ff7a'), font: F.mono });

      // 3. Right Side: Tokyo Neon Clock + Weather Pod
      const rx = W * 0.675, rw = W * 0.29;
      rrect(c, rx, H * 0.27, rw, H * 0.22, 12 * u, 'rgba(10,4,22,.88)', '#ff2bd6', 2);
      const now = new Date();
      txt(c, 'TOKYO TIME · ' + compass(D.heading || 0) + ' ' + (D.heading | 0) + '°', rx + rw / 2, H * 0.308, H * 0.018, '#ff2bd6', { font: F.mono, weight: '800', maxW: rw * 0.86 });
      draw7Seg(c, `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`, rx + rw / 2, H * 0.445, Math.min(H * 0.1, rw * 0.84 / 3.2), '#00f0ff', 'center', 'rgba(0,240,255,.08)');

      rrect(c, rx, H * 0.52, rw, H * 0.33, 12 * u, 'rgba(10,4,22,.88)', '#b84dff', 2);
      drawWeatherCompact(c, rx + 4, H * 0.528, rw - 8, H * 0.314, { ink: '#00f0ff', muted: '#b89ad9', accent: '#ff2bd6', font: F.mono });

      drawNowPlayingDock(c, { y: H * 0.942, bg: 'rgba(10,2,22,.92)', border: '#00f0ff', accent: '#ff2bd6', font: F.mono });
      drawThemeChip(c, this, { bg: 'rgba(14,4,30,.86)', border: '#ff2bd6', ink: '#00f0ff', accent: '#ffe600' });
    }
  });
})(window.CK);
