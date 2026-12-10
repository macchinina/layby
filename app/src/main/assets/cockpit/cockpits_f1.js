// Formula One "Race Wheel v2": one shared race-steering-wheel display, eleven team-inspired liveries.
// Speed sits in the big centre slot (where a real wheel shows the gear); the light ribbon is a plain speed
// scale in one colour (no red zone, no shift sequence, no invented revs or gear). Own day and night colours.
'use strict';

(function (CK) {
  const { F, clamp, circle, line, rrect, txt, drawThemeChip, drawNowPlayingDock, r0 } = CK;

  // id, name, livery main, secondary surface, accent, primary ink (colours only: no team names or logos)
  const LIVERIES = [
    ['f1_rosso', 'F1 · ROSSO CORSA', '#d82e3b', '#40151d', '#f5cf57', '#fff2ee'],
    ['f1_papaya', 'F1 · PAPAYA', '#ff8b24', '#422719', '#75c9ff', '#fff1e3'],
    ['f1_energy', 'F1 · ENERGY BLUE', '#4268d9', '#18264b', '#f4d451', '#edf3ff'],
    ['f1_silver', 'F1 · SILVER ARROW', '#b7c4cc', '#25333a', '#51dcc3', '#f1f8fa'],
    ['f1_green', 'F1 · BRITISH GREEN', '#218c70', '#14392f', '#d2e75b', '#e8fff4'],
    ['f1_bleu', 'F1 · BLEU & ROSE', '#4789e7', '#1c2b49', '#f59acb', '#f2f4ff'],
    ['f1_grove', 'F1 · GROVE BLUE', '#327ddc', '#172d49', '#9dd6ff', '#eff7ff'],
    ['f1_faenza', 'F1 · FAENZA', '#f0f0f3', '#282e47', '#6688f1', '#f5f6ff'],
    ['f1_stars', 'F1 · STARS & STRIPES', '#d94c4e', '#303441', '#e4eaf4', '#fff5f5'],
    ['f1_titan', 'F1 · TITANIUM', '#e04b45', '#34363b', '#d6d9e1', '#f5f5f5'],
    ['f1_black', 'F1 · NEW CONTENDER', '#c8aa6a', '#303035', '#f0e4cc', '#faf6ed'],
  ];

  // Shared colours (day / night).
  const SH = {
    day: { bg: '#0c0e12', lcd: '#080a0d', ink2: '#a9b2bd', off: '#242930' },
    night: { bg: '#030405', lcd: '#050709', ink2: '#8995a3', off: '#161b20' },
  };
  /** Night colour of a livery colour: its channels scaled down (main .60, surface .55, accent .75, ink .82). */
  function dim(hex, k) {
    const n = parseInt(hex.slice(1), 16);
    const ch = s => Math.round(((n >> s) & 255) * k).toString(16).padStart(2, '0');
    return '#' + ch(16) + ch(8) + ch(0);
  }

  /** Narrow (800×480) and wide (1920×720) layouts, blended by the screen's shape. */
  const L = {
    wheel: [[.025, .15, .95, .70], [.045, .15, .91, .70]],
    lcd: [[.085, .17, .83, .66], [.18, .17, .64, .66]],
    ribbon: [[.13, .22, .74, .065], [.22, .22, .56, .065]],
    speed: [[.30, .34, .40, .43], [.35, .34, .30, .43]],
    left: [[.10, .34, .19, .43], [.20, .34, .14, .43]],
    right: [[.71, .34, .19, .43], [.66, .34, .14, .43]],
    shL: [[.025, .28, .055, .42], [.055, .25, .11, .48]],
    shR: [[.92, .28, .055, .42], [.835, .25, .11, .48]],
  };
  function box(name, W, H) {
    const t = clamp((W / H - 800 / 480) / (1920 / 720 - 800 / 480), 0, 1);
    const [a, b] = L[name];
    const v = a.map((x, i) => x + (b[i] - x) * t);
    return { x: v[0] * W, y: v[1] * H, w: v[2] * W, h: v[3] * H };
  }

  function make([id, name, main, surf, accent, ink]) {
    CK.register({
      id, cat: 'f1', name, title: name,
      subtitle: 'Race wheel · speed ribbon · trip and fuel',
      accent, swatch: [main, surf],
      night: true, // draws its own night colours

      draw(c, W, H, D, S) {
        const nt = !!D.night, sh = nt ? SH.night : SH.day;
        const M = nt ? dim(main, 0.60) : main, SF = nt ? dim(surf, 0.55) : surf;
        const A = nt ? dim(accent, 0.75) : accent, INK = nt ? dim(ink, 0.82) : ink;
        const drive = !!D.driving;

        // Background and the wheel's body in dark composite, trimmed in the livery colour.
        c.fillStyle = sh.bg; c.fillRect(0, 0, W, H);
        const wb = box('wheel', W, H);
        rrect(c, wb.x, wb.y, wb.w, wb.h, H * 0.06, SF, null);
        c.fillStyle = 'rgba(0,0,0,.35)'; c.fillRect(wb.x + H * 0.03, wb.y + wb.h * 0.5, wb.w - H * 0.06, wb.h * 0.5 - H * 0.03);
        // Angular shoulders (the grips) in the livery colour.
        ['shL', 'shR'].forEach((k, i) => {
          const s = box(k, W, H), cut = s.w * 0.35;
          c.beginPath();
          if (i === 0) { c.moveTo(s.x + cut, s.y); c.lineTo(s.x + s.w, s.y); c.lineTo(s.x + s.w, s.y + s.h); c.lineTo(s.x + cut, s.y + s.h); c.lineTo(s.x, s.y + s.h - cut); c.lineTo(s.x, s.y + cut); }
          else { c.moveTo(s.x, s.y); c.lineTo(s.x + s.w - cut, s.y); c.lineTo(s.x + s.w, s.y + cut); c.lineTo(s.x + s.w, s.y + s.h - cut); c.lineTo(s.x + s.w - cut, s.y + s.h); c.lineTo(s.x, s.y + s.h); }
          c.closePath(); c.fillStyle = M; c.fill();
          // Recessed knobs, parked only, with no settings or numbers on them (decoration).
          if (!drive && s.w > H * 0.1) [0.32, 0.68].forEach(f => {
            const kx = s.x + s.w * 0.5, ky = s.y + s.h * f, kr = Math.min(s.w * 0.28, H * 0.05);
            circle(c, kx, ky, kr, 'rgba(0,0,0,.45)', 'rgba(0,0,0,.6)', 2);
            circle(c, kx, ky, kr * 0.6, SF, 'rgba(255,255,255,.12)', 1);
          });
        });

        // The inset screen.
        const lc = box('lcd', W, H);
        rrect(c, lc.x, lc.y, lc.w, lc.h, H * 0.02, sh.lcd, M, Math.max(2, H * 0.006));
        c.fillStyle = A; c.fillRect(lc.x + lc.w * 0.3, lc.y + H * 0.004, lc.w * 0.4, H * 0.006); // livery trim on top

        // Speed ribbon: 16 segments in one colour, filled in proportion to the measured speed.
        const sp = D.src === 'none' ? null : Math.max(0, S.speed || 0);
        const max = D.units === 'mph' ? 125 : 200;
        const rb = box('ribbon', W, H), n = 16, gap = rb.w * 0.008, sw = (rb.w - gap * (n - 1)) / n;
        const lit = sp == null ? 0 : Math.round(clamp(sp / max, 0, 1) * n);
        const segH = drive ? rb.h * 0.45 : rb.h * 0.7;
        for (let i = 0; i < n; i++) {
          c.save(); c.globalAlpha = drive && i < lit ? 0.8 : 1;
          rrect(c, rb.x + i * (sw + gap), rb.y + (rb.h - segH) / 2, sw, segH, segH * 0.25, i < lit ? A : sh.off);
          c.restore();
        }
        const lblSize = H * (drive ? 0.032 : 0.027);
        txt(c, 'SPEED · KM/H', rb.x, rb.y - lblSize * 0.4, lblSize * 0.9, sh.ink2, { align: 'left', base: 'bottom', font: F.mono, weight: '700', maxW: rb.w * 0.4 });

        // The big centre number: speed, upright.
        const sb = box('speed', W, H), sSize = H * (drive ? 0.36 : 0.30);
        txt(c, sp == null ? '–' : String(sp | 0), sb.x + sb.w / 2, sb.y + sb.h * 0.44, sSize, INK, { base: 'middle', font: F.mono, weight: '900', maxW: sb.w * 0.98 });
        txt(c, 'KM/H', sb.x + sb.w / 2, sb.y + sb.h * 0.44 + sSize * 0.62, H * 0.035, A, { base: 'middle', font: F.mono, weight: '800' });

        // Values either side. Same places every time; missing ones show "–".
        const tm = D.driveMin == null ? '–' : `${(D.driveMin / 60) | 0}:${String(D.driveMin % 60).padStart(2, '0')}`;
        const trip = D.trip == null ? '–' : `${(+D.trip).toFixed(1)} km`;
        const fuel = D.fuel == null ? '–' : `${Math.round(D.fuel)}%`;
        const range = D.range == null ? '–' : `${r0(D.range)} km`;
        const left = drive ? [['TRIP', trip]] : [['TRIP', trip], ['TIME', tm]];
        const right = drive ? [['FUEL', fuel]] : [['FUEL', fuel], ['RANGE', range]];
        const vSize = H * (drive ? 0.075 : 0.065), lSize = H * (drive ? 0.032 : 0.027);
        const col = (list, b, align) => list.forEach(([k, v], i) => {
          const y = b.y + b.h * (list.length === 1 ? 0.42 : 0.2 + i * 0.5);
          const x = align === 'left' ? b.x : b.x + b.w;
          txt(c, k, x, y, lSize, sh.ink2, { align, base: 'middle', font: F.mono, weight: '700', maxW: b.w });
          txt(c, v, x, y + lSize * 0.6 + vSize * 0.55, vSize, v === '–' ? sh.ink2 : INK, { align, base: 'middle', font: F.mono, weight: '800', maxW: b.w });
        });
        col(left, box('left', W, H), 'left');
        col(right, box('right', W, H), 'right');

        drawNowPlayingDock(c, { y: H * 0.937, w: W * 0.4, bg: sh.lcd, border: M, ink: INK, accent: A, font: F.mono });
        drawThemeChip(c, this, { bg: sh.lcd, border: M, ink: INK, accent: A });
      },
    });
  }

  LIVERIES.forEach(make);
})(window.CK);
