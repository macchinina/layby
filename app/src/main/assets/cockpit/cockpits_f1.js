// Formula One steering-wheel displays: one shared design, one colour scheme per team.
// Only the colours: no team names or logos.
// The light bar measures speed (a real value), never invented revs; there is no made-up gear.
'use strict';

(function (CK) {
  const { F, clamp, circle, line, rrect, txt, fillCarbon, drawGMeter, tripPairs,
    drawThemeChip, drawNowPlayingDock, drawWeatherCompact, titleFor, titleMaxW } = CK;

  // id, name, main colour, second colour, accent, ink on the main colour
  const TEAMS = [
    ['f1_rosso', 'F1 · ROSSO CORSA', '#d40000', '#ffe500', '#ffe500', '#ffffff'],
    ['f1_papaya', 'F1 · PAPAYA', '#ff8000', '#1e1e1e', '#47c7fc', '#111111'],
    ['f1_energy', 'F1 · ENERGY BLUE', '#1b2559', '#db0a40', '#ffcc00', '#ffffff'],
    ['f1_silver', 'F1 · SILVER ARROW', '#101214', '#c8ccd0', '#00d7b6', '#ffffff'],
    ['f1_green', 'F1 · BRITISH GREEN', '#00594f', '#0b1a17', '#cedc00', '#ffffff'],
    ['f1_bleu', 'F1 · BLEU & ROSE', '#0078c1', '#ff87bc', '#ff87bc', '#ffffff'],
    ['f1_grove', 'F1 · GROVE BLUE', '#0a2d6e', '#00a0de', '#00a0de', '#ffffff'],
    ['f1_faenza', 'F1 · FAENZA', '#f2f4f8', '#2b4bff', '#e4002b', '#10154a'],
    ['f1_stars', 'F1 · STARS & STRIPES', '#b6babd', '#1a1a1a', '#e6002b', '#111111'],
    ['f1_titan', 'F1 · TITANIUM', '#8e9399', '#141414', '#ff2d1a', '#111111'],
    ['f1_black', 'F1 · NEW CONTENDER', '#121212', '#f2f2f2', '#c9a45c', '#ffffff'],
  ];

  /** The speed bar across the top: 15 lights (green, red, blue, like on a race wheel), lit by speed. */
  function speedLights(c, cx, cy, w, r, ratio) {
    const n = 15, step = w / (n - 1), x0 = cx - w / 2;
    for (let i = 0; i < n; i++) {
      const col = i < 5 ? '#2dff6a' : i < 10 ? '#ff2233' : '#3a7bff';
      const on = ratio >= (i + 1) / (n + 1);
      const lx = x0 + i * step;
      circle(c, lx, cy, r * 1.3, '#07080a', 'rgba(255,255,255,.16)', 1);
      if (on) { c.save(); c.shadowColor = col; c.shadowBlur = r * 2.4; circle(c, lx, cy, r, col); c.restore(); }
      else circle(c, lx, cy, r * 0.85, 'rgba(255,255,255,.07)');
    }
  }

  function wheel([id, name, main, second, accent, ink]) {
    CK.register({
      id, cat: 'f1', name,
      title: name,
      subtitle: 'Race wheel display · speed lights · G-meter',
      accent, swatch: [main, second],

      buildBg(c, W, H) {
        fillCarbon(c, 0, 0, W, H, Math.max(8, H / 70), '#0b0c0f');
        // The wheel's grips in the team's colour, with a second-colour stripe.
        const g = (x, flip) => {
          rrect(c, x, H * 0.10, W * 0.16, H * 0.80, H * 0.12, main, 'rgba(255,255,255,.12)', 2);
          c.fillStyle = second; c.fillRect(flip ? x + W * 0.012 : x + W * 0.16 - W * 0.022, H * 0.18, W * 0.01, H * 0.64);
        };
        g(W * 0.015, false); g(W * 0.825, true);
        // The screen's housing.
        rrect(c, W * 0.2, H * 0.06, W * 0.6, H * 0.80, H * 0.05, '#050608', main, 4);
      },

      draw(c, W, H, D, S) {
        const lx = W * 0.2, lw = W * 0.6, top = H * 0.06;
        const max = D.units === 'mph' ? 160 : 260;
        const sp = D.src === 'none' ? null : Math.max(0, S.speed || 0);
        speedLights(c, W * 0.5, top + H * 0.06, lw * 0.82, H * 0.018, sp == null ? 0 : clamp(sp / max, 0, 1));

        // Team name (or the colours' name in Layby), top left of the screen.
        txt(c, titleFor(this), lx + lw * 0.04, top + H * 0.135, H * 0.026, accent,
          { align: 'left', base: 'middle', weight: '900', italic: true, maxW: Math.min(titleMaxW(this, lx + lw * 0.04), lw * 0.4) });

        // Big speed in the middle, like the gear on a real wheel.
        const midY = top + H * 0.40;
        txt(c, sp == null ? '---' : String(sp | 0), W * 0.5, midY, H * 0.24, '#ffffff', { base: 'middle', font: F.mono, weight: '900', maxW: lw * 0.42 });
        txt(c, 'KM/H', W * 0.5, midY + H * 0.15, H * 0.03, accent, { base: 'middle', weight: '800' });

        // Values either side of the speed: trip, time, heading, altitude… (only real ones).
        const pairs = tripPairs();
        const half = Math.ceil(pairs.length / 2);
        const col = (list, X, align) => list.forEach(([k, v], i) => {
          const y = top + H * 0.22 + i * H * 0.115;
          rrect(c, X - (align === 'left' ? 0 : lw * 0.24), y - H * 0.045, lw * 0.24, H * 0.095, H * 0.015, 'rgba(255,255,255,.05)', main, 1.5);
          const tx = align === 'left' ? X + lw * 0.015 : X - lw * 0.015;
          txt(c, k, tx, y - H * 0.016, H * 0.019, accent, { align, base: 'middle', font: F.mono, weight: '800', maxW: lw * 0.2 });
          txt(c, v, tx, y + H * 0.022, H * 0.03, '#ffffff', { align, base: 'middle', font: F.mono, weight: '800', maxW: lw * 0.21 });
        });
        col(pairs.slice(0, half), lx + lw * 0.03, 'left');
        col(pairs.slice(half), lx + lw * 0.97, 'right');

        // Under the screen: a line of weather for the area.
        drawWeatherCompact(c, lx + lw * 0.06, top + H * 0.64, lw * 0.88, H * 0.12, { ink: '#ffffff', muted: '#9ca3ad', accent, font: F.mono });

        // Left grip: G-meter. Right grip: two rotary knobs in the team's accent (decoration only).
        const gr = Math.min(W * 0.06, H * 0.13);
        drawGMeter(c, W * 0.095, H * 0.5, gr, { bg: '#08090b', ringCol: accent, dotCol: accent, trailCol: second });
        [0.36, 0.64].forEach(f => {
          const kx = W * 0.905, ky = H * f, kr = Math.min(W * 0.035, H * 0.075);
          circle(c, kx, ky, kr, '#15171b', accent, 3);
          for (let k = 0; k < 10; k++) {
            const a = (k / 10) * Math.PI * 2;
            line(c, kx + Math.cos(a) * kr * 0.6, ky + Math.sin(a) * kr * 0.6, kx + Math.cos(a) * kr * 0.85, ky + Math.sin(a) * kr * 0.85, 'rgba(255,255,255,.35)', 2);
          }
          circle(c, kx, ky, kr * 0.3, main, ink === '#111111' ? '#222' : '#fff', 1.5);
        });

        drawNowPlayingDock(c, { y: H * 0.942, bg: 'rgba(8,9,12,.92)', border: main, ink: '#ffffff', accent });
        drawThemeChip(c, this, { bg: 'rgba(8,9,12,.9)', border: main, ink: '#ffffff', accent });
      },
    });
  }

  TEAMS.forEach(wheel);
})(window.CK);
