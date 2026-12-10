// Cartoon and pop cockpits: Stone Age, Cartoon Roadster,
// Groovy Van, Route 66 Cruiser, Arcade Pinball, Ancient Maps
'use strict';

(function (CK) {
  const { F, rnd, clamp, deg, compass, lin, rad, circle, line, rrect, txt,
    draw7Seg, drawDmd, drawHorizon, drawGMeter, tripPairs, drawTripGrid, drawThemeChip,
    drawNowPlayingDock, drawWeatherCompact, titleFor, gearTxt } = CK;

  // Hand-carved irregular rock slab helper
  function rockSlab(c, X, Y, w, h, seed = 11, col1 = '#b8ae9e', col2 = '#7c7366') {
    const R = rnd(seed);
    c.save();
    c.beginPath();
    const pts = 10;
    for (let i = 0; i <= pts; i++) c.lineTo(X + (i / pts) * w, Y + (R() - 0.5) * h * 0.08);
    for (let i = 0; i <= pts; i++) c.lineTo(X + w + (R() - 0.5) * h * 0.08, Y + (i / pts) * h);
    for (let i = 0; i <= pts; i++) c.lineTo(X + w - (i / pts) * w, Y + h + (R() - 0.5) * h * 0.08);
    for (let i = 0; i <= pts; i++) c.lineTo(X + (R() - 0.5) * h * 0.08, Y + h - (i / pts) * h);
    c.closePath();
    c.shadowColor = 'rgba(0,0,0,.4)'; c.shadowBlur = 12; c.shadowOffsetY = 6;
    c.fillStyle = lin(c, X, Y, X + w * 0.4, Y + h, [col1, col2]); c.fill();
    c.shadowBlur = 0; c.shadowOffsetY = 0;
    c.lineWidth = 4; c.strokeStyle = '#33291f'; c.stroke();
    // Pits & crack
    for (let i = 0; i < 10; i++) circle(c, X + R() * w, Y + R() * h, 2 + R() * 5, 'rgba(0,0,0,.13)');
    c.restore();
  }

  function boneNeedle(c, cx, cy, ang, len, tail, thick) {
    c.save(); c.translate(cx, cy); c.rotate(ang);
    // Drop shadow
    line(c, -tail + 3, 4, len + 3, 4, 'rgba(0,0,0,.35)', thick);
    // Bone shaft
    line(c, -tail, 0, len, 0, '#f8efd8', thick * 0.85);
    line(c, -tail, 0, len, 0, '#33291f', thick * 1.15);
    line(c, -tail, 0, len, 0, '#f8efd8', thick * 0.72);
    // Bone knuckles at ends
    for (const ex of [-tail, len]) {
      circle(c, ex, -thick * 0.52, thick * 0.52, '#f8efd8', '#33291f', 2.5);
      circle(c, ex, thick * 0.52, thick * 0.52, '#f8efd8', '#33291f', 2.5);
    }
    c.restore();
  }

  // =========================================================================
  // 12. STONE AGE (stone)
  // =========================================================================
  CK.register({
    id: 'stone', cat: 'cartoon',
    name: 'STONE AGE',
    title: 'LAYBY · STONE AGE MOTORS',
    subtitle: 'Boulder Dash · Bone Needle · Foot-Power',
    accent: '#f0a030', swatch: ['#8f8270', '#544634'],

    buildBg(c, W, H) {
      // Warm prehistoric sunny sky + distant volcano & clouds through windshield!
      c.fillStyle = lin(c, 0, 0, 0, H * 0.45, ['#5cc4f0', '#b8e8f5', '#f5e4b8']);
      c.fillRect(0, 0, W, H);
      // Distant cartoon volcano
      c.beginPath(); c.moveTo(W * 0.62, H * 0.44); c.lineTo(W * 0.72, H * 0.15); c.lineTo(W * 0.76, H * 0.15); c.lineTo(W * 0.86, H * 0.44); c.closePath();
      c.fillStyle = '#80685a'; c.fill(); c.lineWidth = 4; c.strokeStyle = '#33291f'; c.stroke();
      // Smoke puff
      for (const [dx, dy, rr] of [[0.74, 0.12, 0.025], [0.76, 0.08, 0.032], [0.79, 0.05, 0.028]]) circle(c, W * dx, H * dy, H * rr, 'rgba(255,250,240,.85)', '#33291f', 2.5);

      // Massive carved BOULDER DASHBOARD filling bottom 64%
      c.beginPath();
      c.moveTo(0, H * 0.36);
      c.quadraticCurveTo(W * 0.25, H * 0.24, W * 0.5, H * 0.27);
      c.quadraticCurveTo(W * 0.75, H * 0.24, W, H * 0.36);
      c.lineTo(W, H); c.lineTo(0, H); c.closePath();
      c.fillStyle = lin(c, 0, H * 0.25, 0, H, ['#a89e8e', '#857b6c', '#635a4e']);
      c.fill(); c.lineWidth = 5; c.strokeStyle = '#33291f'; c.stroke();
      const R = rnd(19);
      for (let i = 0; i < 110; i++) circle(c, R() * W, H * 0.3 + R() * H * 0.7, 2 + R() * 7, R() > 0.5 ? 'rgba(0,0,0,.09)' : 'rgba(255,245,225,.08)');

      // Wooden Log Roof Beam + Side Log A-Pillars lashed with vines!
      const drawLog = (x1, y1, x2, y2, thick) => {
        c.save(); c.lineCap = 'round';
        line(c, x1, y1, x2, y2, '#332010', thick + 8);
        line(c, x1, y1, x2, y2, '#8f5928', thick);
        line(c, x1, y1 - thick * 0.18, x2, y2 - thick * 0.18, '#b87a3d', thick * 0.32);
        c.restore();
      };
      drawLog(0, H * 0.035, W, H * 0.035, H * 0.055);
      drawLog(W * 0.04, H * 0.03, W * 0.01, H * 0.44, H * 0.048);
      drawLog(W * 0.96, H * 0.03, W * 0.99, H * 0.44, H * 0.048);

      // Iconic Orange Sabretooth Leopard-Print Canopy Valance!
      c.beginPath(); c.moveTo(0, H * 0.065); c.lineTo(W, H * 0.065);
      for (let x = W; x >= 0; x -= W * 0.05) c.lineTo(x, H * (x / (W * 0.05) % 2 === 0 ? 0.105 : 0.125));
      c.closePath();
      c.fillStyle = '#f09422'; c.fill(); c.lineWidth = 3.5; c.strokeStyle = '#332010'; c.stroke();
      const sp = rnd(33);
      for (let x = W * 0.02; x < W; x += W * 0.048) {
        c.fillStyle = '#2d1c0d'; c.beginPath(); c.ellipse(x, H * 0.088, W * 0.011, H * 0.01, sp() * 3, 0, Math.PI * 2); c.fill();
      }

      // Lush Palm Fronds framing top corners
      const frond = (X, Y, ang, len) => {
        c.save(); c.translate(X, Y); c.rotate(ang);
        line(c, 0, 0, len, 0, '#2c6b1f', 5);
        for (let k = 1; k < 8; k++) {
          const px = (len * k) / 8;
          for (const sgn of [-1, 1]) {
            c.beginPath(); c.moveTo(px, 0);
            c.quadraticCurveTo(px + len * 0.06, sgn * len * 0.14, px + len * 0.12, sgn * len * 0.18);
            c.lineTo(px + len * 0.04, 0); c.fillStyle = k % 2 ? '#4ca632' : '#378222'; c.fill();
          }
        }
        c.restore();
      };
      frond(-10, H * 0.18, 0.25, H * 0.26); frond(W + 10, H * 0.18, Math.PI - 0.25, H * 0.26);
    },

    draw(c, W, H, D, S, CK, { px }) {
      const u = H / 720;
      txt(c, titleFor(this), W * 0.5, H * 0.046, H * 0.032, '#fff2d2', { font: F.serif, weight: '900', stroke: '#332010', strokeW: 5 * u, maxW: CK.titleMaxW(this, W * 0.5, 'center', H * 0.01) });

      // Side slabs first; the stone wheel is sized from the gap between them.
      const lx = W * 0.04, lw = W * 0.27;
      const cx = W * 0.5 + px * 0.3, cy = H * 0.52;
      const rBig = Math.min((W * 0.5 - (lx + lw) - W * 0.02) / 1.08, H * 0.255);
      // 1. CENTERPIECE: Giant Carved Stone-Wheel Speedometer + BONE NEEDLE!
      //    Numerals sit on the outer ring; the bone stops short of them so it never covers a number.
      circle(c, cx + 6 * u, cy + 8 * u, rBig * 1.07, 'rgba(0,0,0,.3)');
      circle(c, cx, cy, rBig * 1.06, rad(c, cx - rBig * 0.3, cy - rBig * 0.3, rBig * 0.1, rBig * 1.2, ['#c4b9a8', '#7d7466', '#5e564a']), '#33291f', 6 * u);
      const numO = { base: 'middle', font: F.serif, weight: '900', stroke: '#33291f', strokeW: 4 * u };
      for (let k = 0; k <= 12; k++) {
        const a = deg(135 + (k / 12) * 270), maj = k % 2 === 0;
        const r1 = rBig * (maj ? 0.88 : 0.92), r2 = rBig * 0.99;
        line(c, cx + Math.cos(a) * r1, cy + Math.sin(a) * r1, cx + Math.cos(a) * r2, cy + Math.sin(a) * r2, '#33291f', (maj ? 6 : 3) * u);
        if (maj) txt(c, String(k * 20), cx + Math.cos(a) * rBig * 0.70, cy + Math.sin(a) * rBig * 0.70, rBig * 0.15, '#fff4dc', Object.assign({ maxW: rBig * 0.34 }, numO));
      }
      boneNeedle(c, cx, cy, deg(135 + 270 * clamp(S.speed / 240, 0, 1)), rBig * 0.46, rBig * 0.14, rBig * 0.075);
      circle(c, cx, cy, rBig * 0.12, '#8f5928', '#332010', 4 * u);
      // Chiseled Speed Slab hung on the bottom of the wheel, sized to its text (below the 0 / 240 numerals)
      const sp = (D.src === 'none' ? '—' : String(S.speed | 0)) + ' KM/H';
      const spO = { font: F.serif, weight: '900' };
      const spSize = CK.fitInfo(c, sp, rBig * 0.2, rBig * 1.1, spO).px;
      const slabW = CK.textW(c, sp, spSize, spO) + rBig * 0.24, slabH = rBig * 0.36, slabY = cy + rBig * 0.72;
      rockSlab(c, cx - slabW / 2, slabY, slabW, slabH, 5);
      txt(c, sp, cx, slabY + slabH * 0.53, spSize, '#fff4dc', { base: 'middle', font: F.serif, weight: '900', stroke: '#332010', strokeW: 4 * u });

      // 2. Left Panel: FOOT-POWER RPM CADENCE METER + Rock-Tablet Trip
      rockSlab(c, lx, H * 0.34, lw, H * 0.24, 9);
      txt(c, 'FOOT-POWER RPM', lx + lw / 2, H * 0.388, H * 0.022, '#fff4dc', { font: F.serif, weight: '900', stroke: '#332010', strokeW: 4 * u, maxW: lw * 0.86 });
      // Animated Fred-Feet cadence bar!
      const feet = 6, litFeet = Math.max(1, Math.round(clamp(S.rpm / 8000, 0, 1) * feet));
      for (let i = 0; i < feet; i++) {
        const fx = lx + lw * 0.125 + i * (lw * 0.15), fy = H * 0.475 + (i % 2 === 0 ? -5 : 5) * u;
        const on = i < litFeet;
        c.save(); c.translate(fx, fy); c.rotate(i % 2 ? 0.15 : -0.15); c.scale(u, u);
        rrect(c, -10, -16, 20, 32, 10, on ? '#f09422' : 'rgba(51,41,31,.35)', '#332010', 2.5);
        for (let t = -1; t <= 1; t++) circle(c, t * 6, -19, 3.8, on ? '#f09422' : 'rgba(51,41,31,.35)', '#332010', 1.8);
        c.restore();
      }
      txt(c, `${Math.round(S.rpm / 60)} STEPS/MIN`, lx + lw / 2, H * 0.555, H * 0.02, '#ffdf9e', { font: F.serif, weight: '900', stroke: '#332010', strokeW: 3 * u, maxW: lw * 0.86 });

      rockSlab(c, lx, H * 0.61, lw, H * 0.26, 15);
      drawTripGrid(c, lx + 4, H * 0.62, lw - 8, H * 0.24, { keyCol: '#2e2216', valCol: '#fff4dc', font: F.serif, stroke: '#332010', strokeW: 3 * u });

      // 3. Right Panel: Carved Stone Sundial Clock + Prehistoric Weather Slab
      const rx = W - lx - lw;
      rockSlab(c, rx, H * 0.34, lw, H * 0.24, 21);
      const now = new Date(), hr = now.getHours() + now.getMinutes() / 60;
      const dr = Math.min(H * 0.08, lw * 0.17), dcx = rx + lw * 0.27, dcy = H * 0.47;
      c.save(); c.translate(dcx, dcy); c.scale(1, 0.52);
      circle(c, 0, 0, dr, '#b8ae9e', '#33291f', 4 * u);
      const sa = Math.PI + ((clamp(hr, 6, 18) - 6) / 12) * Math.PI;
      line(c, 0, 0, Math.cos(sa) * dr * 0.85, Math.sin(sa) * dr * 0.85, 'rgba(30,20,10,.55)', 6 * u);
      c.restore();
      c.beginPath(); c.moveTo(dcx - 6 * u, dcy); c.lineTo(dcx + 6 * u, dcy); c.lineTo(dcx, dcy - dr * 0.65); c.closePath();
      c.fillStyle = '#5e564a'; c.fill(); c.lineWidth = 3 * u; c.strokeStyle = '#33291f'; c.stroke();
      const tcx = rx + lw * 0.72, tMax = lw * 0.46;
      txt(c, `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`, tcx, H * 0.455, H * 0.055, '#fff4dc', { base: 'middle', font: F.serif, weight: '900', stroke: '#332010', strokeW: 5 * u, maxW: tMax });
      txt(c, `SUNDIAL · ${compass(D.heading || 0)}`, tcx, H * 0.535, H * 0.019, '#ffdf9e', { font: F.serif, weight: '900', stroke: '#332010', strokeW: 3 * u, maxW: tMax });

      rockSlab(c, rx, H * 0.61, lw, H * 0.26, 27);
      drawWeatherCompact(c, rx + 6, H * 0.62, lw - 12, H * 0.24, { ink: '#fff4dc', muted: '#2e2216', accent: '#f09422', font: F.serif, stroke: '#332010', strokeW: 3 * u, solidAqi: true });

      drawNowPlayingDock(c, { y: H * 0.942, bg: '#7a4b21', border: '#332010', ink: '#fff4dc', accent: '#ffdf9e', font: F.serif });
      drawThemeChip(c, this, { bg: '#7a4b21', border: '#332010', ink: '#fff4dc', accent: '#f09422', topY: H * 0.01 });
    }
  });

  // =========================================================================
  // 13. TOON TOWN ROADSTER (toon)
  // =========================================================================
  CK.register({
    id: 'toon', cat: 'cartoon',
    name: 'CARTOON ROADSTER',
    title: 'LAYBY · CARTOON ROADSTER',
    subtitle: 'Cel-Shaded · Rubber Needle · Comic FX',
    accent: '#ff4081', swatch: ['#29b6f6', '#ffca28'],

    buildBg(c, W, H) {
      // Bright Saturday-morning cartoon sky
      c.fillStyle = lin(c, 0, 0, 0, H * 0.42, ['#29b6f6', '#81d4fa', '#e1f5fe']);
      c.fillRect(0, 0, W, H);
      // Glossy red curved cartoon dashboard with thick ink outline & cel-highlight!
      c.beginPath();
      c.moveTo(0, H * 0.38);
      c.quadraticCurveTo(W * 0.5, H * 0.20, W, H * 0.38);
      c.lineTo(W, H); c.lineTo(0, H); c.closePath();
      c.fillStyle = '#ff5252'; c.fill(); c.lineWidth = 7; c.strokeStyle = '#181818'; c.stroke();
      // Cel-shaded glossy highlight arc
      c.beginPath(); c.moveTo(W * 0.08, H * 0.38); c.quadraticCurveTo(W * 0.5, H * 0.23, W * 0.92, H * 0.38);
      c.lineWidth = 14; c.lineCap = 'round'; c.strokeStyle = 'rgba(255,255,255,.32)'; c.stroke();
      // Yellow lower dash stripe
      c.fillStyle = '#ffd54f'; c.fillRect(0, H * 0.84, W, H * 0.16);
      line(c, 0, H * 0.84, W, H * 0.84, '#181818', 6);
    },

    draw(c, W, H, D, S, CK, { px }) {
      const u = H / 720;
      // Drifting fluffy cartoon clouds
      const drift = D.driving ? 0 : (S.t * 0.03) % (W + 200);
      [[0.12, 0.14], [0.55, 0.10], [0.85, 0.17]].forEach(([fx, fy]) => {
        const X = (fx * W + drift) % (W + 220) - 110, Y = fy * H;
        for (const [dx, dy, rr] of [[-26, 4, 24], [0, -10, 32], [28, 4, 24]]) circle(c, X + dx * u, Y + dy * u, rr * u, '#ffffff', '#181818', 4 * u);
        for (const [dx, dy, rr] of [[-26, 4, 22], [0, -10, 30], [28, 4, 22]]) circle(c, X + dx * u, Y + dy * u, rr * u, '#ffffff');
      });

      txt(c, titleFor(this), W * 0.5, H * 0.075, H * 0.044, '#fff176', { weight: '900', stroke: '#181818', strokeW: 8 * u, maxW: CK.titleMaxW(this, W * 0.5, 'center') });

      // Side panels first; the dial is sized from the gap between them.
      const lx = W * 0.04, lw = W * 0.27;
      const cx = W * 0.5 + px * 0.5, cy = H * 0.50;
      const rBig = Math.min((W * 0.5 - (lx + lw) - W * 0.022) / 1.08, H * 0.25);
      // 1. Center Giant Squashy Wobbly Cartoon Speedometer + Speech Bubble
      const wobble = (ox, oy, rr) => {
        const R = rnd(4); c.beginPath();
        for (let i = 0; i <= 24; i++) {
          const a = (i / 24) * Math.PI * 2, r2 = rr * (1 + (R() - 0.5) * 0.055);
          c.lineTo(ox + Math.cos(a) * r2, oy + Math.sin(a) * r2);
        }
        c.closePath();
      };
      wobble(cx + 8 * u, cy + 10 * u, rBig * 1.05); c.fillStyle = 'rgba(0,0,0,.3)'; c.fill();
      wobble(cx, cy, rBig * 1.05); c.fillStyle = '#fff59d'; c.fill(); c.lineWidth = 7 * u; c.strokeStyle = '#181818'; c.stroke();
      // Numerals on the outer ring, a dot between each pair; the rubber needle stays inside the ring
      for (let k = 0; k <= 6; k++) {
        const a = deg(150 + (k / 6) * 240);
        txt(c, String(k * 40), cx + Math.cos(a) * rBig * 0.76, cy + Math.sin(a) * rBig * 0.76, rBig * 0.155, '#ffffff', { base: 'middle', weight: '900', stroke: '#181818', strokeW: 5 * u, maxW: rBig * 0.36 });
        if (k < 6) {
          const am = deg(150 + ((k + 0.5) / 6) * 240);
          circle(c, cx + Math.cos(am) * rBig * 0.80, cy + Math.sin(am) * rBig * 0.80, rBig * 0.045, k >= 4 ? '#ff4081' : '#1e88e5', '#181818', 3 * u);
        }
      }
      // Rubbery bending pink needle!
      const k = clamp(S.speed / 240, 0, 1);
      const na = deg(150 + 240 * k + (D.driving ? 0 : Math.sin(S.t / 110) * 2.5));
      const nL = rBig * 0.47;
      const nx = cx + Math.cos(na) * nL, ny = cy + Math.sin(na) * nL;
      const mx = cx + Math.cos(na + 0.28) * nL * 0.54, my = cy + Math.sin(na + 0.28) * nL * 0.54;
      c.beginPath(); c.moveTo(cx, cy); c.quadraticCurveTo(mx, my, nx, ny); c.lineCap = 'round';
      c.lineWidth = rBig * 0.13; c.strokeStyle = '#181818'; c.stroke();
      c.lineWidth = rBig * 0.075; c.strokeStyle = '#ff4081'; c.stroke();
      circle(c, nx, ny, rBig * 0.075, '#ff4081', '#181818', 4 * u);
      circle(c, cx, cy, rBig * 0.12, '#1e88e5', '#181818', 5 * u);

      // Comic Speech Bubble Speed Readout, sized to its text
      const sp = (D.src === 'none' ? '—' : String(S.speed | 0)) + ' KM/H!';
      const bh = rBig * 0.42, by = cy + rBig * 0.84;
      const spO = { weight: '900' };
      const spSize = CK.fitInfo(c, sp, bh * 0.52, rBig * 1.5, spO).px;
      const bw = CK.textW(c, sp, spSize, spO) + bh * 0.9;
      rrect(c, cx - bw / 2 + 5 * u, by + 6 * u, bw, bh, bh / 2, 'rgba(0,0,0,.28)');
      rrect(c, cx - bw / 2, by, bw, bh, bh / 2, '#ffffff', '#181818', 5 * u);
      txt(c, sp, cx, by + bh * 0.56, spSize, '#ff4081', { base: 'middle', weight: '900', stroke: '#181818', strokeW: 4 * u });

      // Comic "ZOOM!" Starburst badge when moving fast (pinned to the dial's top-right shoulder, clear of the numerals)
      if (S.speed > 70) {
        const br = Math.min(H * 0.062, rBig * 0.3);
        const sx = cx + rBig * 0.93, sy = cy - rBig * 0.93;
        c.save(); c.translate(sx, sy); c.rotate(-0.18);
        c.beginPath();
        for (let i = 0; i < 16; i++) {
          const a = (i / 16) * Math.PI * 2, rr = i % 2 === 0 ? br : br * 0.6;
          c.lineTo(Math.cos(a) * rr, Math.sin(a) * rr);
        }
        c.closePath(); c.fillStyle = '#ffee58'; c.fill(); c.lineWidth = 4 * u; c.strokeStyle = '#181818'; c.stroke();
        txt(c, 'ZOOM!', 0, br * 0.06, br * 0.36, '#ff1744', { base: 'middle', weight: '900', stroke: '#181818', strokeW: 3 * u, maxW: br * 1.0 });
        c.restore();
      }

      // 2. Left Comic Panel: Goofy Horizon + G-meter (two separate dials) + Trip Card
      rrect(c, lx + 6 * u, H * 0.36 + 8 * u, lw, H * 0.44, 18 * u, 'rgba(0,0,0,.28)');
      rrect(c, lx, H * 0.36, lw, H * 0.44, 18 * u, '#ffffff', '#181818', 6 * u);
      const hr = Math.min(lw * 0.19, H * 0.1);
      circle(c, lx + lw * 0.27, H * 0.49, hr * 1.07, '#181818');
      drawHorizon(c, lx + lw * 0.27, H * 0.49, hr, { sky: ['#29b6f6', '#b3e5fc'], gnd: ['#7cb342', '#558b2f'], accent: '#ff4081', toon: true });
      circle(c, lx + lw * 0.73, H * 0.49, hr * 1.07, '#181818');
      drawGMeter(c, lx + lw * 0.73, H * 0.49, hr, { bg: '#fff59d', ringCol: 'rgba(24,24,24,.3)', dotCol: '#ff4081', trailCol: '#1e88e5', textCol: '#181818', muted: '#444', glow: false });
      drawTripGrid(c, lx + 4, H * 0.615, lw - 8, H * 0.17, { keyCol: '#1e88e5', valCol: '#181818', font: F.sans });

      // 3. Right Comic Panel: Bouncing Twin-Bell Alarm Clock + Weather
      const rx = W - lx - lw;
      rrect(c, rx + 6 * u, H * 0.36 + 8 * u, lw, H * 0.44, 18 * u, 'rgba(0,0,0,.28)');
      rrect(c, rx, H * 0.36, lw, H * 0.44, 18 * u, '#ffffff', '#181818', 6 * u);
      // Twin-bell cartoon alarm clock
      const ar = Math.min(H * 0.072, lw * 0.15), acx = rx + lw * 0.24, acy = H * 0.497;
      c.save(); c.translate(acx, acy); c.rotate(D.driving ? 0 : Math.sin(S.t / 90) * 0.06);
      for (const sgn of [-1, 1]) { c.save(); c.rotate(sgn * 0.6); circle(c, 0, -ar * 1.1, ar * 0.34, '#ffd54f', '#181818', 4 * u); c.restore(); }
      circle(c, 0, 0, ar, '#ff5252', '#181818', 5 * u);
      circle(c, 0, 0, ar * 0.78, '#ffffff', '#181818', 3 * u);
      const now = new Date();
      line(c, 0, 0, Math.cos(deg(((now.getHours() % 12) / 12) * 360 - 90)) * ar * 0.45, Math.sin(deg(((now.getHours() % 12) / 12) * 360 - 90)) * ar * 0.45, '#181818', 5 * u);
      line(c, 0, 0, Math.cos(deg((now.getMinutes() / 60) * 360 - 90)) * ar * 0.64, Math.sin(deg((now.getMinutes() / 60) * 360 - 90)) * ar * 0.64, '#1e88e5', 4 * u);
      c.restore();
      const tcx = rx + lw * 0.69, tMax = lw * 0.5;
      txt(c, `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`, tcx, H * 0.482, H * 0.055, '#1e88e5', { base: 'middle', weight: '900', stroke: '#181818', strokeW: 4 * u, maxW: tMax });
      txt(c, `HDG ${String(D.heading | 0).padStart(3, '0')}° ${compass(D.heading || 0)}`, tcx, H * 0.553, H * 0.02, '#ff4081', { weight: '900', maxW: tMax });
      drawWeatherCompact(c, rx + 8 * u, H * 0.59, lw - 16 * u, H * 0.20, { ink: '#181818', muted: '#555', accent: '#1e88e5' });

      drawNowPlayingDock(c, { y: H * 0.92, bg: '#ffffff', border: '#181818', ink: '#181818', accent: '#ff4081' });
      drawThemeChip(c, this, { bg: '#ffffff', border: '#181818', ink: '#181818', accent: '#ff4081' });
    }
  });

  // =========================================================================
  // 14. 60s MYSTERY VAN (mystery — NEW!)
  // =========================================================================
  CK.register({
    id: 'mystery', cat: 'cartoon',
    name: 'GROOVY VAN',
    title: 'LAYBY · GROOVY VAN',
    subtitle: 'Flower Power · Bobble Toy · AM Radio',
    accent: '#8ee026', swatch: ['#00b5b8', '#7acc1f'],

    buildBg(c, W, H) {
      // Spooky-fun twilight purple-indigo cartoon sky through van windshield
      c.fillStyle = lin(c, 0, 0, 0, H * 0.42, ['#1e1645', '#3e2d78', '#7a52a8']);
      c.fillRect(0, 0, W, H);
      // Full cartoon moon in upper left windshield
      circle(c, W * 0.14, H * 0.16, H * 0.08, '#fff5b8', '#1b1433', 4);
      // Rounded 1969 Aqua-Teal Steel Van Dashboard with Lime Stripe & Orange Flowers!
      c.beginPath();
      c.moveTo(0, H * 0.34);
      c.quadraticCurveTo(W * 0.5, H * 0.24, W, H * 0.34);
      c.lineTo(W, H); c.lineTo(0, H); c.closePath();
      c.fillStyle = lin(c, 0, H * 0.26, 0, H, ['#18cbd1', '#00a3ab', '#007d85']);
      c.fill(); c.lineWidth = 6; c.strokeStyle = '#14242b'; c.stroke();
      // Lime-green wavy groovy stripe across the dash!
      c.beginPath();
      c.moveTo(0, H * 0.72);
      c.bezierCurveTo(W * 0.25, H * 0.64, W * 0.75, H * 0.80, W, H * 0.70);
      c.lineTo(W, H * 0.85);
      c.bezierCurveTo(W * 0.75, H * 0.94, W * 0.25, H * 0.78, 0, H * 0.86);
      c.closePath();
      c.fillStyle = '#8ee026'; c.fill(); c.lineWidth = 5; c.strokeStyle = '#14242b'; c.stroke();

      // Psychedelic Orange Daisy Flowers painted on the van dash!
      const flower = (fx, fy, r, col = '#ff7b1c') => {
        for (let i = 0; i < 6; i++) {
          const a = (i / 6) * Math.PI * 2;
          circle(c, fx + Math.cos(a) * r * 0.65, fy + Math.sin(a) * r * 0.65, r * 0.45, col, '#14242b', 3);
        }
        circle(c, fx, fy, r * 0.38, '#ffe63b', '#14242b', 3);
      };
      flower(W * 0.08, H * 0.79, H * 0.045, '#ff7b1c');
      flower(W * 0.91, H * 0.78, H * 0.045, '#ff7b1c');
      flower(W * 0.86, H * 0.42, H * 0.032, '#8ee026');
    },

    draw(c, W, H, D, S, CK, { px }) {
      const u = H / 720;
      txt(c, titleFor(this), W * 0.5, H * 0.072, H * 0.042, '#8ee026', { weight: '900', stroke: '#14242b', strokeW: 7 * u, maxW: CK.titleMaxW(this, W * 0.5, 'center') });

      // Side panels first; the speedometer is sized from the gap between them.
      const lx = W * 0.04, lw = W * 0.27;
      const cx = W * 0.5 + px * 0.4, cy = H * 0.55;
      const rBig = Math.min((W * 0.5 - (lx + lw) - W * 0.02) / 1.12, H * 0.245);

      // 1. Bobbing Dashboard Flower-Van Mascot Ornament (sways with lateral G!)
      const bX = W * 0.5, bBaseY = cy - rBig * 1.09 + 4 * u;
      const sway = clamp(-S.lx * 0.55, -0.5, 0.5) + (D.driving ? 0 : Math.sin(S.t / 180) * 0.06);
      c.save(); c.translate(bX, bBaseY); c.rotate(sway);
      line(c, 0, 0, 0, -H * 0.05, '#c8d4db', 4 * u);
      for (let i = 0; i < 6; i++) {
        const a = (i / 6) * Math.PI * 2;
        circle(c, Math.cos(a) * H * 0.026, -H * 0.06 + Math.sin(a) * H * 0.026, H * 0.019, '#ff7b1c', '#14242b', 3 * u);
      }
      circle(c, 0, -H * 0.06, H * 0.019, '#ffe63b', '#14242b', 3 * u);
      circle(c, -5 * u, -H * 0.063, 2.5 * u, '#14242b'); circle(c, 5 * u, -H * 0.063, 2.5 * u, '#14242b');
      c.restore();

      // 2. Center Giant Chrome-Rimmed Groovy Speedometer Pod
      //    Numerals on the outer ring, little dots on the rim; the needle stops short of the numerals.
      circle(c, cx + 6 * u, cy + 8 * u, rBig * 1.1, 'rgba(0,0,0,.28)');
      circle(c, cx, cy, rBig * 1.09, lin(c, cx - rBig, cy - rBig, cx + rBig, cy + rBig, ['#ffffff', '#7a8a94', '#eef5f8']), '#14242b', 5 * u);
      circle(c, cx, cy, rBig * 0.96, '#fff8e1', '#14242b', 4 * u);
      for (let k = 0; k <= 8; k++) {
        const a = deg(140 + (k / 8) * 260);
        circle(c, cx + Math.cos(a) * rBig * 0.885, cy + Math.sin(a) * rBig * 0.885, rBig * 0.035, k >= 6 ? '#ff7b1c' : '#00b5b8', '#14242b', 2.5 * u);
        txt(c, String(k * 30), cx + Math.cos(a) * rBig * 0.68, cy + Math.sin(a) * rBig * 0.68, rBig * 0.14, '#14242b', { base: 'middle', weight: '900', maxW: rBig * 0.27 });
      }
      const na = deg(140 + 260 * clamp(S.speed / 240, 0, 1)), nL = rBig * 0.5;
      line(c, cx, cy, cx + Math.cos(na) * nL, cy + Math.sin(na) * nL, '#14242b', rBig * 0.11);
      line(c, cx, cy, cx + Math.cos(na) * nL, cy + Math.sin(na) * nL, '#ff7b1c', rBig * 0.065);
      // Flower center cap
      for (let i = 0; i < 5; i++) {
        const a = (i / 5) * Math.PI * 2;
        circle(c, cx + Math.cos(a) * rBig * 0.1, cy + Math.sin(a) * rBig * 0.1, rBig * 0.068, '#8ee026', '#14242b', 3 * u);
      }
      circle(c, cx, cy, rBig * 0.075, '#ffe63b', '#14242b', 3 * u);
      // Speed plate in the free bottom wedge, sized to its text (number + small unit)
      const num = D.src === 'none' ? '—' : String(S.speed | 0);
      const nO = { weight: '900' };
      const plateMax = rBig * 0.78;
      let nSize = rBig * 0.22, uSize = rBig * 0.095;
      const need = () => CK.textW(c, num, nSize, nO) + rBig * 0.05 + CK.textW(c, 'KM/H', uSize, nO) + rBig * 0.16;
      while (need() > plateMax && nSize > rBig * 0.1) { nSize *= 0.95; uSize *= 0.95; }
      const pW = need(), pH = rBig * 0.27, pY = cy + rBig * 0.54;
      rrect(c, cx - pW / 2, pY, pW, pH, 12 * u, '#14242b', '#8ee026', 3 * u);
      const nW = CK.textW(c, num, nSize, nO);
      txt(c, num, cx - pW / 2 + rBig * 0.08, pY + pH * 0.54, nSize, '#8ee026', { align: 'left', base: 'middle', weight: '900' });
      txt(c, 'KM/H', cx - pW / 2 + rBig * 0.08 + nW + rBig * 0.05, pY + pH * 0.6, uSize, '#8ee026', { align: 'left', base: 'middle', weight: '900' });

      // 3. Left Groovy Panel (Horizon + G + Trip)
      rrect(c, lx, H * 0.36, lw, H * 0.40, 20 * u, '#fff8e1', '#14242b', 5 * u);
      const mr = Math.min(lw * 0.19, H * 0.095);
      drawHorizon(c, lx + lw * 0.27, H * 0.478, mr, { sky: ['#7a52a8', '#ff7b1c'], gnd: ['#00a3ab', '#005a61'], accent: '#8ee026', toon: true });
      circle(c, lx + lw * 0.27, H * 0.478, mr, null, '#14242b', 4 * u);
      drawGMeter(c, lx + lw * 0.73, H * 0.478, mr, { bg: '#14242b', ringCol: 'rgba(142,224,38,.45)', dotCol: '#ff7b1c', trailCol: '#8ee026' });
      circle(c, lx + lw * 0.73, H * 0.478, mr, null, '#14242b', 4 * u);
      drawTripGrid(c, lx + 4, H * 0.59, lw - 8, H * 0.16, { keyCol: '#008c94', valCol: '#14242b', font: F.sans });

      // 4. Right Groovy Panel (Clock + Weather)
      const rx = W - lx - lw;
      rrect(c, rx, H * 0.36, lw, H * 0.40, 20 * u, '#fff8e1', '#14242b', 5 * u);
      const now = new Date();
      txt(c, `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')} · ${compass(D.heading || 0)}`, rx + lw * 0.5, H * 0.425, H * 0.036, '#ff7b1c', { weight: '900', stroke: '#14242b', strokeW: 4 * u, maxW: lw * 0.84 });
      drawWeatherCompact(c, rx + 8 * u, H * 0.45, lw - 16 * u, H * 0.295, { ink: '#14242b', muted: '#007d85', accent: '#ff7b1c' });

      // 5. Vintage Chrome AM/FM Radio Faceplate for Now Playing (title truncates inside the tuner window)
      const rw = W * 0.52, rh = H * 0.095, ry = H * 0.88;
      rrect(c, W * 0.5 - rw / 2, ry, rw, rh, 14 * u, lin(c, 0, ry, 0, ry + rh, ['#eef4f7', '#8999a3']), '#14242b', 4 * u);
      circle(c, W * 0.5 - rw / 2 + rh * 0.5, ry + rh * 0.5, rh * 0.32, '#14242b', '#ffffff', 3 * u);
      circle(c, W * 0.5 + rw / 2 - rh * 0.5, ry + rh * 0.5, rh * 0.32, '#14242b', '#ffffff', 3 * u);
      const wX = W * 0.5 - rw * 0.38, wW = rw * 0.76, wPad = rh * 0.22, wMid = ry + rh * 0.52;
      rrect(c, wX, ry + rh * 0.16, wW, rh * 0.68, 8 * u, '#1f160c', '#14242b', 3 * u);
      const rO = { base: 'middle', font: F.mono, weight: '800' };
      if (D.np) {
        const tf = D.np.time ? txt(c, `[${D.np.time}]`, wX + wW - wPad, wMid, H * 0.022, '#ffe082', Object.assign({ align: 'right', maxW: wW * 0.34 }, rO)) : { width: 0 };
        txt(c, `♫ AM/FM · ${D.np.label || ''}`, wX + wPad, wMid, H * 0.024, '#ffe082', Object.assign({ align: 'left', maxW: wW - wPad * 2 - tf.width - (tf.width ? wPad : 0), minScale: 0.86 }, rO));
      } else {
        txt(c, 'AM 540 · 800 · 1080 · GROOVY STEREO', W * 0.5, wMid, H * 0.024, '#ffe082', Object.assign({ maxW: wW - wPad * 2 }, rO));
      }

      drawThemeChip(c, this, { bg: '#14242b', border: '#8ee026', ink: '#8ee026', accent: '#ff7b1c' });
    }
  });

  // =========================================================================
  // 15. ROUTE 66 CRUISER (route66)
  // =========================================================================
  CK.register({
    id: 'route66', cat: 'cartoon',
    name: 'ROUTE 66 TOON',
    title: 'LAYBY · ROUTE 66 CRUISER',
    subtitle: '50s Turquoise Chrome · Highway Shield',
    accent: '#ff4f42', swatch: ['#26b5c4', '#c2643a'],

    buildBg(c, W, H) {
      // Sunlit desert blue sky + red-rock mesas & saguaro cacti
      c.fillStyle = lin(c, 0, 0, 0, H * 0.42, ['#29b6f6', '#81d4fa', '#ffe0b2']);
      c.fillRect(0, 0, W, H * 0.44);
      // Mesas
      const mesa = (pts) => { c.beginPath(); pts.forEach(([x, y], i) => i ? c.lineTo(x, y) : c.moveTo(x, y)); c.closePath(); c.fillStyle = '#c85a32'; c.fill(); c.lineWidth = 4; c.strokeStyle = '#2b1d14'; c.stroke(); };
      mesa([[0, H * 0.44], [W * 0.05, H * 0.24], [W * 0.20, H * 0.24], [W * 0.25, H * 0.44]]);
      mesa([[W * 0.72, H * 0.44], [W * 0.77, H * 0.20], [W * 0.93, H * 0.20], [W * 0.98, H * 0.44]]);
      // Glossy 1950s Turquoise-and-Chrome curved steel dashboard!
      c.beginPath();
      c.moveTo(0, H * 0.36); c.quadraticCurveTo(W * 0.5, H * 0.22, W, H * 0.36);
      c.lineTo(W, H); c.lineTo(0, H); c.closePath();
      c.fillStyle = lin(c, 0, H * 0.24, 0, H, ['#4ad8de', '#1ba3ad', '#0d6870']);
      c.fill(); c.lineWidth = 6; c.strokeStyle = '#2b1d14'; c.stroke();
      // Gleaming 50s chrome bumper strip across dash
      c.fillStyle = lin(c, 0, H * 0.84, 0, H * 0.875, ['#ffffff', '#7a8790', '#f5f9fa']);
      c.fillRect(0, H * 0.84, W, H * 0.035);
      line(c, 0, H * 0.84, W, H * 0.84, '#2b1d14', 4); line(c, 0, H * 0.875, W, H * 0.875, '#2b1d14', 4);
    },

    draw(c, W, H, D, S, CK, { px }) {
      const u = H / 720;
      txt(c, titleFor(this), W * 0.5, H * 0.072, H * 0.04, '#fff3d6', { weight: '900', stroke: '#2b1d14', strokeW: 6 * u, maxW: CK.titleMaxW(this, W * 0.5, 'center') });

      // Side signs first; the shield and its bulb ring are sized from the gap between them.
      const lx = W * 0.035, lw = W * 0.275;
      const cx = W * 0.5 + px * 0.35, cy = H * 0.55;
      const rBig = Math.min((W * 0.5 - (lx + lw) - W * 0.02) / 1.12, H * 0.26);
      // 1. Centerpiece: Iconic US Highway Shield Speedometer + Chasing Motel Marquee Bulbs!
      const nBulbs = 28, lit = Math.round(clamp(S.speed / 220, 0, 1) * nBulbs);
      for (let i = 0; i < nBulbs; i++) {
        const a = deg(145 + (i / (nBulbs - 1)) * 250);
        const on = i < lit || (!D.driving && (i + ((S.t / 150) | 0)) % 5 === 0);
        c.save(); if (on) { c.shadowColor = '#ffd54f'; c.shadowBlur = 12; }
        circle(c, cx + Math.cos(a) * rBig * 1.06, cy + Math.sin(a) * rBig * 1.06, rBig * 0.048, on ? '#ffe082' : '#5e4434', '#2b1d14', 2.5 * u);
        c.restore();
      }
      const shield = (ox, oy, w, h) => {
        c.beginPath(); c.moveTo(ox - w / 2, oy - h / 2 + h * 0.12);
        c.quadraticCurveTo(ox - w / 4, oy - h / 2 - h * 0.04, ox, oy - h / 2 + h * 0.06);
        c.quadraticCurveTo(ox + w / 4, oy - h / 2 - h * 0.04, ox + w / 2, oy - h / 2 + h * 0.12);
        c.quadraticCurveTo(ox + w * 0.54, oy + h * 0.18, ox, oy + h / 2);
        c.quadraticCurveTo(ox - w * 0.54, oy + h * 0.18, ox - w / 2, oy - h / 2 + h * 0.12);
        c.closePath();
      };
      shield(cx + 7 * u, cy + 9 * u, rBig * 1.38, rBig * 1.52); c.fillStyle = 'rgba(0,0,0,.3)'; c.fill();
      shield(cx, cy, rBig * 1.38, rBig * 1.52); c.fillStyle = '#fff9eb'; c.fill(); c.lineWidth = 7 * u; c.strokeStyle = '#2b1d14'; c.stroke();
      shield(cx, cy, rBig * 1.22, rBig * 1.36); c.lineWidth = 3 * u; c.stroke();
      c.fillStyle = '#2b1d14'; c.fillRect(cx - rBig * 0.5, cy - rBig * 0.30, rBig * 1.0, 4 * u);
      txt(c, 'ROUTE 66', cx, cy - rBig * 0.37, rBig * 0.15, '#2b1d14', { weight: '900', maxW: rBig * 0.92 });
      txt(c, D.src === 'none' ? '—' : String(S.speed | 0), cx, cy + rBig * 0.24, rBig * 0.56, '#2b1d14', { weight: '900', maxW: rBig * 0.96 });
      txt(c, 'KM/H', cx, cy + rBig * 0.44, rBig * 0.12, '#e53935', { weight: '900', maxW: rBig * 0.5 });

      // 2. Left Interstate Green Reflective Highway Sign (Horizon + G-Meter + Trip)
      rrect(c, lx, H * 0.37, lw, H * 0.43, 16 * u, '#0d6e38', '#ffffff', 5 * u);
      rrect(c, lx + 8 * u, H * 0.37 + 8 * u, lw - 16 * u, H * 0.43 - 16 * u, 10 * u, null, '#ffffff', 2);
      const mr = Math.min(lw * 0.19, H * 0.092);
      drawHorizon(c, lx + lw * 0.27, H * 0.49, mr, { sky: ['#29b6f6', '#b3e5fc'], gnd: ['#c85a32', '#7a3319'], accent: '#ffd54f', toon: true });
      drawGMeter(c, lx + lw * 0.73, H * 0.49, mr, { bg: '#094a26', ringCol: 'rgba(255,255,255,.35)', dotCol: '#ff5252', trailCol: '#ffd54f' });
      drawTripGrid(c, lx + 8 * u, H * 0.60, lw - 16 * u, H * 0.185, { keyCol: '#bde8cc', valCol: '#ffffff', font: F.sans });

      // 3. Right Neon Diner Clock + Highway Weather Sign
      const rx = W - lx - lw;
      rrect(c, rx, H * 0.37, lw, H * 0.43, 16 * u, '#0d6e38', '#ffffff', 5 * u);
      rrect(c, rx + 8 * u, H * 0.37 + 8 * u, lw - 16 * u, H * 0.43 - 16 * u, 10 * u, null, '#ffffff', 2);
      const now = new Date();
      c.save(); c.shadowColor = '#ff4fa3'; c.shadowBlur = 14;
      rrect(c, rx + 20 * u, H * 0.40, lw - 40 * u, H * 0.105, 10 * u, '#2b1420', '#ff4fa3', 3 * u);
      c.restore();
      txt(c, `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')} · OPEN 24H`, rx + lw / 2, H * 0.455, H * 0.032, '#fff3d6', { base: 'middle', weight: '900', glow: '#ff4fa3', maxW: lw - 72 * u });
      drawWeatherCompact(c, rx + 12 * u, H * 0.525, lw - 24 * u, H * 0.26, { ink: '#ffffff', muted: '#bde8cc', accent: '#ffd54f' });

      drawNowPlayingDock(c, { y: H * 0.935, bg: '#e53935', border: '#fff3d6', ink: '#fff3d6', accent: '#ffe082' });
      drawThemeChip(c, this, { bg: '#2b1d14', border: '#fff3d6', ink: '#ffe082', accent: '#e53935' });
    }
  });

  // =========================================================================
  // 16. ARCADE PINBALL BACKGLASS (pinball)
  // =========================================================================
  CK.register({
    id: 'pinball', cat: 'cartoon',
    name: 'ARCADE PINBALL',
    title: '★ LAYBY PINBALL ★',
    subtitle: 'Orange DMD · Chasing Lamp Inserts',
    accent: '#ff8a00', swatch: ['#2c005c', '#0b0317'],

    buildBg(c, W, H) {
      c.fillStyle = rad(c, W * 0.5, H * 0.35, H * 0.05, W * 0.72, ['#450082', '#1c0040', '#070014']);
      c.fillRect(0, 0, W, H);
      // Starburst light rays across cabinet backglass
      c.save(); c.translate(W * 0.5, H * 0.45);
      for (let i = 0; i < 18; i++) {
        c.rotate(Math.PI / 9);
        c.fillStyle = i % 2 ? 'rgba(255,42,109,.08)' : 'rgba(5,217,232,.07)';
        c.beginPath(); c.moveTo(0, 0); c.lineTo(W, -H * 0.08); c.lineTo(W, H * 0.08); c.closePath(); c.fill();
      }
      c.restore();
      // Cabinet speaker grille & DMD bezel surround
      rrect(c, W * 0.025, H * 0.09, W * 0.95, H * 0.81, 18, 'rgba(8,3,16,.55)', '#ff8a00', 4);
    },

    draw(c, W, H, D, S, CK) {
      const u = H / 720;
      txt(c, titleFor(this), W * 0.5, H * 0.06, H * 0.038, '#ffd000', { font: F.mono, weight: '900', glow: '#ff2a6d', maxW: CK.titleMaxW(this, W * 0.5, 'center') });

      // Side panels first; the insert ring is sized from the gap between them.
      const lx = W * 0.055, lw = W * 0.265;
      const cx = W * 0.5, cy = H * 0.46;
      const rBig = Math.min((W * 0.5 - (lx + lw) - W * 0.02) / 1.08, H * 0.27);
      // 1. Centerpiece: Classic Orange Dot-Matrix Display (DMD) Speed + Playfield Insert Ring
      const n = 26, lit = Math.round(clamp(S.speed / 240, 0, 1) * n), cols = ['#ff2a6d', '#ffd000', '#05d9e8', '#7bff00'];
      for (let i = 0; i < n; i++) {
        const a = deg(135 + (i / (n - 1)) * 270);
        const X = cx + Math.cos(a) * rBig * 0.96, Y = cy + Math.sin(a) * rBig * 0.96;
        const col = cols[(i / 7 | 0) % 4];
        const on = i < lit || (!D.driving && i === ((S.t / 90) | 0) % n);
        c.save(); c.translate(X, Y); c.rotate(a + Math.PI / 2);
        c.beginPath(); c.moveTo(0, -rBig * 0.09); c.lineTo(rBig * 0.06, rBig * 0.06); c.lineTo(-rBig * 0.06, rBig * 0.06); c.closePath();
        if (on) { c.shadowColor = col; c.shadowBlur = 14; }
        c.fillStyle = on ? col : 'rgba(255,255,255,.08)'; c.fill(); c.restore();
      }
      // Orange DMD Screen Box (kept inside the insert ring)
      const dw = rBig * 1.3, dh = rBig * 0.72;
      rrect(c, cx - dw / 2, cy - dh / 2, dw, dh, 10 * u, '#120600', '#ff8a00', 3.5);
      drawDmd(c, D.src === 'none' ? '---' : String(S.speed | 0), cx, cy + dh * 0.16, dh * 0.56, '#ff8a00', 'center', dw * 0.84);
      drawDmd(c, `KM/H  G${gearTxt()}`, cx, cy + dh * 0.41, dh * 0.17, '#ffd000', 'center', dw * 0.84);

      // 2. Left Illuminated Bumper + DMD Trip Scoreboard (every row fitted to the panel width)
      rrect(c, lx, H * 0.15, lw, H * 0.69, 14 * u, '#100602', '#ff2a6d', 3);
      const br = Math.min(lw * 0.3, H * 0.125);
      circle(c, lx + lw * 0.5, H * 0.305, br * 1.12, '#ffd000', '#ff2a6d', 5 * u);
      drawGMeter(c, lx + lw * 0.5, H * 0.305, br, { bg: '#1a0036', ringCol: 'rgba(5,217,232,.4)', dotCol: '#ff2a6d', trailCol: '#ffd000' });
      const rowMax = lw * 0.86;
      drawDmd(c, 'TRIP SCORE', lx + lw * 0.5, H * 0.52, H * 0.024, '#ffd000', 'center', rowMax);
      tripPairs().slice(0, 5).forEach(([k, v], i) => {
        drawDmd(c, `${k} ${v.replace(/,/g, '')}`, lx + lw * 0.5, H * 0.58 + i * H * 0.048, H * 0.022, '#ff8a00', 'center', rowMax);
      });

      // 3. Right Illuminated Bumper Horizon + DMD Clock & Weather
      const rx = W - lx - lw;
      rrect(c, rx, H * 0.15, lw, H * 0.69, 14 * u, '#100602', '#05d9e8', 3);
      const hr2 = Math.min(br, H * 0.105);
      circle(c, rx + lw * 0.5, H * 0.29, hr2 * 1.12, '#05d9e8', '#ffd000', 5 * u);
      drawHorizon(c, rx + lw * 0.5, H * 0.29, hr2, { sky: ['#05d9e8', '#1c2a6b'], gnd: ['#36006b', '#100020'], accent: '#ffd000' });
      const now = new Date();
      drawDmd(c, `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`, rx + lw * 0.5, H * 0.535, H * 0.062, '#ff8a00', 'center', rowMax);
      drawWeatherCompact(c, rx + 8 * u, H * 0.575, lw - 16 * u, H * 0.25, { ink: '#ffd000', muted: '#ff8a00', accent: '#05d9e8', font: F.mono });

      // Chasing marquee bulbs along bottom rail
      for (let i = 0; i < 18; i++) {
        const bx = W * 0.1 + i * (W * 0.8 / 17);
        const on = D.driving || ((i + ((S.t / 120) | 0)) % 3 === 0);
        const col = cols[i % 4];
        c.save(); if (on) { c.shadowColor = col; c.shadowBlur = 10; }
        circle(c, bx, H * 0.872, 6 * u, on ? col : 'rgba(255,255,255,.12)');
        c.restore();
      }

      drawNowPlayingDock(c, { y: H * 0.95, h: H * 0.054, bg: '#140600', border: '#ff8a00', ink: '#ffd000', accent: '#05d9e8', font: F.mono });
      drawThemeChip(c, this, { bg: '#140600', border: '#ff8a00', ink: '#ffd000', accent: '#ff2a6d' });
    }
  });

  // =========================================================================
  // 17. ANCIENT MAPS 2005 (maps)
  // =========================================================================
  CK.register({
    id: 'maps', cat: 'cartoon',
    name: 'ANCIENT MAPS',
    title: 'Layby Maps',
    subtitle: '2005 Web Chrome · Red Pin · Info Windows',
    accent: '#3366cc', swatch: ['#e5ecf9', '#c8dfb0'],

    buildBg(c, W, H) {
      // Classic 2005 beige map canvas with green parks & blue river
      c.fillStyle = '#efebe2'; c.fillRect(0, 0, W, H);
      const R = rnd(5);
      for (let i = 0; i < 10; i++) {
        c.fillStyle = '#c8dfb0';
        c.fillRect(R() * W, H * 0.14 + R() * H * 0.8, W * (0.06 + R() * 0.1), H * (0.08 + R() * 0.12));
      }
      c.fillStyle = '#99b3cc';
      c.beginPath(); c.moveTo(0, H * 0.78); c.bezierCurveTo(W * 0.3, H * 0.62, W * 0.6, H * 0.96, W, H * 0.74);
      c.lineTo(W, H * 0.84); c.bezierCurveTo(W * 0.6, H * 1.05, W * 0.3, H * 0.72, 0, H * 0.88); c.closePath(); c.fill();

      // Classic 2005 Browser Chrome Top Toolbar!
      c.fillStyle = lin(c, 0, 0, 0, H * 0.115, ['#ffffff', '#e5ecf9', '#c3d9ff']);
      c.fillRect(0, 0, W, H * 0.115);
      line(c, 0, H * 0.115, W, H * 0.115, '#7f9db9', 2);
      // Retro white search box
      rrect(c, W * 0.28, H * 0.028, W * 0.34, H * 0.058, 3, '#ffffff', '#7f9db9', 2);
      rrect(c, W * 0.63, H * 0.028, W * 0.11, H * 0.058, 3, lin(c, 0, H * 0.028, 0, H * 0.086, ['#f5f8fc', '#d5e0f0']), '#7f9db9', 1.8);
    },

    draw(c, W, H, D, S, CK) {
      const u = H / 720;
      // Panning street grid + yellow highways
      const step = H / 6.5, ox = D.driving ? 0 : -(S.t * 0.02) % step, oy = D.driving ? 0 : -(S.t * 0.015) % step;
      c.save(); c.beginPath(); c.rect(0, H * 0.116, W, H * 0.884); c.clip();
      for (let x = ox; x < W; x += step / 2) line(c, x, H * 0.116, x, H, '#ffffff', step * 0.055);
      for (let y = H * 0.116 + oy; y < H; y += step / 2) line(c, 0, y, W, y, '#ffffff', step * 0.055);
      for (let x = ox + step * 1.4; x < W; x += step * 2.8) { line(c, x, H * 0.116, x, H, '#e0b44a', step * 0.15); line(c, x, H * 0.116, x, H, '#ffd96a', step * 0.1); }
      for (let y = H * 0.116 + oy + step; y < H; y += step * 2.8) { line(c, 0, y, W, y, '#d79a3c', step * 0.18); line(c, 0, y, W, y, '#ffc35a', step * 0.12); }
      c.restore();

      // Top 2005 Header: Title · BETA badge · Search box text · Search button, each fitted to its own slot
      const tf = txt(c, titleFor(this), W * 0.022, H * 0.072, H * 0.04, '#3366cc', { align: 'left', font: F.web, weight: '700', maxW: W * 0.19 });
      const bw = W * 0.048, bX = Math.min(W * 0.222, W * 0.022 + tf.width + W * 0.012);
      rrect(c, bX, H * 0.032, bw, H * 0.036, 3 * u, '#cc0000');
      txt(c, 'BETA', bX + bw / 2, H * 0.052, H * 0.019, '#ffffff', { base: 'middle', font: F.web, weight: '700', maxW: bw * 0.84 });
      txt(c, `Heading ${String(D.heading | 0).padStart(3, '0')}° ${compass(D.heading || 0)}${D.alt == null ? '' : ' · ' + (D.alt | 0) + ' m'}`, W * 0.292, H * 0.058, H * 0.024, '#333333', { align: 'left', base: 'middle', font: F.web, weight: '400', maxW: W * 0.34 - W * 0.024 });
      txt(c, 'Search', W * 0.685, H * 0.058, H * 0.022, '#000000', { base: 'middle', font: F.web, weight: '700', maxW: W * 0.095 });

      // Retro Zoom Slider on Left
      const zx = W * 0.018, zy = H * 0.15;
      rrect(c, zx, zy, W * 0.028, H * 0.34, 4 * u, 'rgba(255,255,255,.92)', '#7f9db9', 2);
      txt(c, '+', zx + W * 0.014, zy + H * 0.035, H * 0.03, '#333', { font: F.web, weight: '700' });
      txt(c, '–', zx + W * 0.014, zy + H * 0.325, H * 0.03, '#333', { font: F.web, weight: '700' });
      for (let i = 0; i < 8; i++) line(c, zx + 6 * u, zy + H * 0.065 + i * H * 0.028, zx + W * 0.028 - 6 * u, zy + H * 0.065 + i * H * 0.028, '#7f9db9', 2);

      // Helper for classic 2005 glossy-blue-header info window
      const win = (X, Y, w, h, title) => {
        rrect(c, X + 5 * u, Y + 6 * u, w, h, 6 * u, 'rgba(0,0,0,.18)');
        rrect(c, X, Y, w, h, 5 * u, '#ffffff', '#7f9db9', 2);
        c.fillStyle = lin(c, 0, Y, 0, Y + H * 0.044, ['#e5ecf9', '#c3d9ff']);
        c.fillRect(X + 1, Y + 1, w - 2, H * 0.042);
        line(c, X, Y + H * 0.044, X + w, Y + H * 0.044, '#7f9db9', 1.2);
        txt(c, title, X + 12 * u, Y + H * 0.023, H * 0.02, '#000000', { align: 'left', base: 'middle', font: F.web, weight: '700', maxW: w - 24 * u });
      };

      // 1. Center Info Window: Iconic Red Teardrop Map Pin on Speed Scale Bar!
      const sw = W * 0.36, sh = H * 0.38, sx = W * 0.5 - sw / 2, sy = H * 0.16;
      win(sx, sy, sw, sh, 'Your current speed');
      const k = clamp(S.speed / 240, 0, 1);
      const barX = sx + sw * 0.1, barW = sw * 0.8, barY = sy + sh * 0.76;
      const pinX = barX + barW * k, pinY = barY - H * 0.015;
      c.beginPath(); c.moveTo(pinX, pinY);
      c.bezierCurveTo(pinX - H * 0.09, pinY - H * 0.09, pinX - H * 0.065, pinY - H * 0.19, pinX, pinY - H * 0.19);
      c.bezierCurveTo(pinX + H * 0.065, pinY - H * 0.19, pinX + H * 0.09, pinY - H * 0.09, pinX, pinY);
      c.fillStyle = '#e74c3c'; c.fill(); c.lineWidth = 2.5 * u; c.strokeStyle = '#992218'; c.stroke();
      circle(c, pinX, pinY - H * 0.13, H * 0.048, '#ffffff');
      txt(c, D.src === 'none' ? '—' : String(S.speed | 0), pinX, pinY - H * 0.128, H * 0.04, '#000000', { base: 'middle', font: F.web, weight: '700', maxW: H * 0.082 });
      // Scale bar
      c.fillStyle = '#333'; c.fillRect(barX, barY, barW, 6 * u);
      c.fillStyle = '#3366cc'; c.fillRect(barX, barY + 1 * u, barW * k, 4 * u);
      for (let i = 0; i <= 4; i++) {
        const tx = barX + (barW * i) / 4;
        c.fillStyle = '#333'; c.fillRect(tx - 1, barY - 6 * u, 2, 12 * u);
        txt(c, String(i * 60), tx, barY + H * 0.033, H * 0.019, '#333', { base: 'middle', font: F.web, maxW: barW * 0.2 });
      }
      txt(c, 'km/h (click here for directions)', sx + sw / 2, sy + sh - H * 0.03, H * 0.018, '#0000cc', { base: 'middle', font: F.web, maxW: sw * 0.9 });

      // 2. Bottom Left Info Window: Trip Details
      win(W * 0.06, H * 0.57, W * 0.28, H * 0.30, 'Trip details');
      drawTripGrid(c, W * 0.06, H * 0.62, W * 0.28, H * 0.24, { keyCol: '#666666', valCol: '#000000', font: F.web });

      // 3. Bottom Center Info Window: Local Time (left half) + "You Are Here" G-Dot (right half)
      const mwX = W * 0.36, mwW = W * 0.28;
      win(mwX, H * 0.57, mwW, H * 0.30, 'Local time & G-sensor');
      const now = new Date();
      const gR = Math.min(H * 0.09, mwW * 0.19), gX = mwX + mwW - gR - mwW * 0.07;
      const tMax = gX - gR - mwW * 0.05 - (mwX + mwW * 0.05), tMid = mwX + mwW * 0.05 + tMax / 2;
      txt(c, `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`, tMid, H * 0.72, H * 0.058, '#333', { font: F.web, weight: '700', maxW: tMax });
      txt(c, now.toDateString(), tMid, H * 0.78, H * 0.019, '#0000cc', { font: F.web, maxW: tMax });
      drawGMeter(c, gX, H * 0.74, gR, { bg: '#f2f6fc', ringCol: 'rgba(51,102,204,.3)', dotCol: '#3366cc', trailCol: '#cc0000', textCol: '#333', muted: '#666', glow: false });

      // 4. Bottom Right Info Window: Local Weather
      win(W * 0.66, H * 0.57, W * 0.28, H * 0.30, 'Local weather');
      drawWeatherCompact(c, W * 0.665, H * 0.62, W * 0.27, H * 0.243, { ink: '#000000', muted: '#555555', accent: '#3366cc', font: F.web });

      drawNowPlayingDock(c, { y: H * 0.94, bg: '#ffffff', border: '#7f9db9', ink: '#000000', accent: '#3366cc', font: F.web, radius: 5 * u });
      drawThemeChip(c, this, { bg: '#ffffff', border: '#7f9db9', ink: '#3366cc', accent: '#cc0000', topY: H * 0.028 });
    }
  });
})(window.CK);
