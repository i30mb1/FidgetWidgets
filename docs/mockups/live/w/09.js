// 09 «Сияние» — aurora curtain of particles; height and colour follow the Kp index.
(function () {
  var NCOL = 96, X0 = 16, X1 = 524, PITCH = 3.4;
  var GREEN = [127, 224, 168], VIOLET = [169, 140, 255], CRIMSON = [255, 77, 106];
  function clamp(v, a, b) { return v < a ? a : v > b ? b : v; }
  function eio(u) { u = clamp(u, 0, 1); return u < 0.5 ? 4 * u * u * u : 1 - Math.pow(-2 * u + 2, 3) / 2; }
  function eo(u) { u = clamp(u, 0, 1); return 1 - Math.pow(1 - u, 3); }
  function mix(a, b, k) { return [a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k]; }
  function rgb(c) { return "rgb(" + (c[0] | 0) + "," + (c[1] | 0) + "," + (c[2] | 0) + ")"; }
  // cheap smooth 1D noise from a few sines
  function nz(x, t, s) { return Math.sin(x * 0.021 + t * 0.31 + s) * 0.5 + Math.sin(x * 0.047 - t * 0.53 + s * 2.1) * 0.3 + Math.sin(x * 0.11 + t * 0.9 + s * 3.7) * 0.2; }
  function hillY(x) { return 226 + 7 * Math.sin(x * 0.012 + 0.7) + 5 * Math.sin(x * 0.031 + 2.2) + 2 * Math.sin(x * 0.09); }
  function kpNow(s, t) {
    if (!s.storm) return s.kpSet;
    var e = t - s.storm.t0, b = s.storm.base;
    if (e < 3) return b + (8 - b) * eio(e / 3);
    if (e < 13) return 8;
    if (e < 16) return 8 + (s.kpSet - 8) * eio((e - 13) / 3);
    s.storm = null; return s.kpSet;
  }

  W.push({
    id: "09", title: "Сияние", size: "4x2",
    about: "Занавес полярного сияния из частиц: высота и цвет — настоящий индекс Kp (NOAA). Тихо — тонкая зелёная лента, буря — малиновые столбы на весь виджет. Касание пускает волну по занавесу.",
    egg: "Семь касаний в ровном ритме (промежутки отличаются не больше чем на 20 %) — занавес закручивается в спираль, обнимает виджет кольцом света, наклоняет его к тебе и растворяется во вспышке.",
    controls: [
      { type: "range", label: "Kp индекс", min: 0, max: 9, step: 0.1, value: 2, on: function (s, v) { s.kpSet = v; } },
      { type: "button", label: "Буря", on: function (s, t) { if (!s.storm) s.storm = { t0: t, base: s.kp }; } },
    ],
    init: function (s) {
      s.kpSet = 2; s.kp = 2; s.kpV = 0; s.storm = null; s.waves = []; s.taps = []; s.egg = null; s.eggEnd = -99;
      s.stars = [];
      var r = 7;
      function rnd() { r = (r * 16807) % 2147483647; return r / 2147483647; }
      for (var i = 0; i < 70; i++) s.stars.push({ x: 16 + rnd() * 508, y: 16 + rnd() * 190, a: 0.25 + rnd() * 0.5, f: rnd() * 6 });
      s.seed = []; for (var c = 0; c < NCOL; c++) s.seed.push(rnd() * 10);
      s.hills = []; for (var x = 6; x <= 534; x += 4.2) s.hills.push(x);
    },
    frame: function (s, g, t, dt) {
      // Kp follows its target with a soft spring (settles, no linear tween)
      var kt = kpNow(s, t);
      s.kpV += (kt - s.kp) * 14 * dt; s.kpV *= Math.exp(-6 * dt); s.kp += s.kpV * dt;
      var kp = clamp(s.kp, 0, 9), q = kp / 9;

      // stars
      for (var i = 0; i < s.stars.length; i++) {
        var st = s.stars[i];
        g.globalAlpha = st.a * (0.7 + 0.3 * Math.sin(t * 1.3 + st.f));
        g.fillStyle = C.faint; g.beginPath(); g.arc(st.x, st.y, 0.9, 0, Math.PI * 2); g.fill();
      }

      // palette for this frame: 10 steps bottom → top
      var fringe = mix(VIOLET, CRIMSON, clamp((kp - 3) / 4, 0, 1));
      var fringeStart = 0.78 - 0.45 * q;           // the coloured upper fringe grows with Kp
      var pal = [];
      for (var p = 0; p < 10; p++) {
        var f = p / 9, k = clamp((f - fringeStart) / (1 - fringeStart + 0.001), 0, 1);
        var col = mix(GREEN, fringe, k * (0.35 + 0.65 * q));
        if (kp > 6.5) col = mix(col, CRIMSON, (kp - 6.5) / 2.5 * 0.35 * f); // pillars go red in a strong storm
        pal.push(rgb(col));
      }

      // waves from taps
      for (var w = s.waves.length - 1; w >= 0; w--) if (t - s.waves[w].t0 > 3.5) s.waves.splice(w, 1);

      var egg = s.egg, eg = egg ? t - egg.t0 : 0;
      var bl = 0, ringTilt = 1.25, ringK = 1, burst = 0, fadeIn = 1;
      if (egg) {
        bl = eio(eg / 1.6);                                     // curtain → spiral → ring
        ringTilt = 1.3 - 0.9 * eio((eg - 1.2) / 1.6);           // ring tilts toward the viewer
        ringK = 1 + 0.25 * eio((eg - 1.6) / 1.6);               // and flies a bit closer
        if (eg > 3.2) burst = eo((eg - 3.2) / 0.9);
        if (eg >= 3.2 && !egg.hit) { egg.hit = true; haptic(); }
        if (eg > 4.1) fadeIn = eo((eg - 4.1) / 0.8);
        if (eg > 4.9) { s.egg = null; s.eggEnd = t; egg = null; }
      }

      var baseH = 26 + 170 * Math.pow(q, 1.15);
      var dotsMax = Math.ceil((baseH + 40) / PITCH);
      var spin = egg ? eg * 1.8 : 0;
      for (var c = 0; c < NCOL; c++) {
        var cx = X0 + (X1 - X0) * c / (NCOL - 1), sd = s.seed[c];
        var by = 186 - 14 * nz(cx, t * 0.6, 1) - 18 * q;                // curtain's sharp lower edge
        var hh = baseH * (0.55 + 0.45 * (0.5 + 0.5 * nz(cx * 1.7, t * 0.8, sd)));
        if (kp > 5) hh *= 0.75 + 0.5 * Math.pow(0.5 + 0.5 * Math.sin(cx * 0.06 + t * 0.4 + sd * 0.3), 3); // pillars
        hh = Math.min(hh, by - 16);
        var bright = 0.35 + 0.45 * (0.5 + 0.5 * nz(cx, t * 1.4, sd + 4)) + 0.2 * q;
        var lift = 0, sx = 0;
        for (var w2 = 0; w2 < s.waves.length; w2++) {
          var wv = s.waves[w2], age = t - wv.t0, front = Math.abs(cx - wv.x) - age * 210;
          var amp = Math.exp(-front * front / 900) * Math.exp(-age * 0.9);
          bright += amp * 0.9; lift += amp * 22; sx += amp * 9 * Math.sign(cx - wv.x);
        }
        bright = Math.min(bright, 1.6);
        var n = Math.max(3, Math.round(hh / PITCH));
        for (var j = 0; j < n; j++) {
          var f2 = j / n;                                                  // 0 at the bottom, 1 at the top
          var a = bright * Math.pow(1 - f2, 1.5) * (j === 0 ? 0.7 : 1) * 0.55;
          if (a < 0.02) continue;
          var sway = (6 + 10 * q) * f2 * nz(cx * 0.8 + j * 3, t * 0.9, sd);
          var px = cx + sway + sx * (1 - f2 * 0.5), py = by - j * PITCH - lift * (0.4 + f2);
          if (egg || bl > 0) {
            // ring position: column → angle, height → radial thickness; spiral twist during the blend
            var th = (c / NCOL) * Math.PI * 2 + spin + (1 - bl) * f2 * 3;
            var R = (92 + j * 1.3) * ringK;
            var X = Math.cos(th) * R, Z = Math.sin(th) * R;
            var Yr = Z * Math.cos(ringTilt), Zr = Z * Math.sin(ringTilt);
            var per = 520 / (520 - Zr);
            var rx = 270 + X * per * 1.45, ry = 130 + Yr * per;
            if (burst > 0) { var bx = rx - 270, byy = ry - 130; rx += bx * burst * 1.4; ry += byy * burst * 1.4; }
            px = px + (rx - px) * bl; py = py + (ry - py) * bl;
            a *= (1 - burst) * (Zr > 0 ? 1.15 : 0.7);
          }
          a *= fadeIn;
          if (a < 0.02) continue;
          g.globalAlpha = Math.min(1, a);
          g.fillStyle = pal[Math.min(9, Math.floor(f2 * 10))];
          g.beginPath(); g.arc(px, py, j < 2 ? 1.35 : 1.15, 0, Math.PI * 2); g.fill();
        }
      }
      g.globalAlpha = 1;

      // egg flash + glossy ring highlight
      if (egg && eg > 1.4 && eg < 3.3) {
        var gk = eio((eg - 1.4) / 0.8) * (1 - clamp((eg - 3.0) / 0.3, 0, 1));
        g.strokeStyle = "rgba(255,255,255," + 0.5 * gk + ")"; g.lineWidth = 1.2;
        g.beginPath(); g.ellipse(270, 130, 92 * ringK * 1.45 * 1.05, 92 * ringK * Math.cos(ringTilt) * 1.05, 0, Math.PI * 1.15, Math.PI * 1.45); g.stroke();
        var ga = spin * 0.5; g.fillStyle = "rgba(255,255,255," + 0.9 * gk + ")";
        g.beginPath(); g.arc(270 + Math.cos(ga) * 92 * ringK * 1.45, 130 + Math.sin(ga) * 92 * ringK * Math.cos(ringTilt), 2.2, 0, Math.PI * 2); g.fill();
      }
      if (egg && eg > 3.2 && eg < 3.9) {
        var fl = 1 - (eg - 3.2) / 0.7;
        g.fillStyle = "rgba(220,255,236," + 0.35 * fl * fl + ")"; g.fillRect(0, 0, 540, 260);
        g.strokeStyle = "rgba(127,224,168," + 0.6 * fl + ")"; g.lineWidth = 2;
        g.beginPath(); g.ellipse(270, 130, 140 + 260 * (1 - fl), (140 + 260 * (1 - fl)) * 0.45, 0, 0, Math.PI * 2); g.stroke();
      }

      // hills: occlude below, then a line of faint dots
      g.fillStyle = C.card; g.beginPath(); g.moveTo(0, 260);
      for (var hx = 0; hx <= 540; hx += 10) g.lineTo(hx, hillY(hx) + 2);
      g.lineTo(540, 260); g.closePath(); g.fill();
      g.fillStyle = C.faint;
      for (var h = 0; h < s.hills.length; h++) { var x = s.hills[h]; g.beginPath(); g.arc(x, hillY(x), 1.1, 0, Math.PI * 2); g.fill(); }
      g.fillStyle = "rgba(58,61,67,0.45)";
      for (var h2 = 0; h2 < s.hills.length; h2 += 2) { var x2 = s.hills[h2]; g.beginPath(); g.arc(x2, hillY(x2) + 8, 0.8, 0, Math.PI * 2); g.fill(); }

      // Kp readout
      label(g, "Kp", 486, 30, C.dim, 10, "right");
      dotDigits(g, String(Math.round(kp)), 492, 18, 2.4, kp >= 5 ? C.red : C.fg);
      label(g, kp >= 7 ? "сильная буря" : kp >= 5 ? "буря" : kp >= 4 ? "неспокойно" : "спокойно", 510, 48, C.faint, 9, "right");
    },
    tap: function (s, x, y, t) {
      if (s.egg) return;
      haptic();
      s.waves.push({ x: x, t0: t });
      s.taps.push(t);
      if (s.taps.length > 7) s.taps.shift();
      if (s.taps.length >= 2 && s.taps[s.taps.length - 1] - s.taps[s.taps.length - 2] > 2) s.taps = [t];
      if (s.taps.length === 7 && t - s.eggEnd > 5) {
        var iv = [], m = 0;
        for (var i = 1; i < 7; i++) { iv.push(s.taps[i] - s.taps[i - 1]); m += iv[i - 1]; }
        m /= 6;
        var ok = m > 0.2 && m < 1.6;
        for (var k = 0; k < 6; k++) if (Math.abs(iv[k] - m) > 0.2 * m) ok = false;
        if (ok) { s.taps = []; this.triggerEgg(s, t); }
      }
    },
    triggerEgg: function (s, t) { if (s.egg) return; s.egg = { t0: t, hit: false }; s.waves = []; },
  });
})();
