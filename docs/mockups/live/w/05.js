// 05 «Одуванчик» — шар из точек-семян; тап, потом дуть в микрофон; отрастает за час.
(function () {
  var N = 120, CX = 130, CY = 104, R = 58, GROW_SEC = 3600 / N; // 60 мин на полный шар
  function clamp(v, a, b) { return v < a ? a : v > b ? b : v; }
  function ease(p) { p = clamp(p, 0, 1); return p * p * (3 - 2 * p); }
  function fg(a) { return "rgba(241,239,233," + clamp(a, 0, 1).toFixed(3) + ")"; }
  function rnd(a, b) { return a + Math.random() * (b - a); }

  function pappus(g, x, y, ang, len, alpha, spread, k) {
    // k — сжатие веера (кувыркание): 1 — раскрыт, 0 — ребром
    g.strokeStyle = fg(alpha * 0.8); g.lineWidth = 0.7; g.beginPath();
    for (var j = 0; j < 6; j++) {
      var a = ang + (j - 2.5) * spread;
      var dx = Math.cos(a) * len, dy = Math.sin(a) * len;
      // проекция на ось кувыркания
      var ax = Math.cos(ang), ay = Math.sin(ang);
      var along = dx * ax + dy * ay, perp = -dx * ay + dy * ax;
      perp *= k;
      g.moveTo(x, y); g.lineTo(x + along * ax - perp * ay, y + along * ay + perp * ax);
    }
    g.stroke();
  }
  function bead(g, x, y, r, a) { // глянцевая точка: тень + мягкий блик + зайчик
    g.fillStyle = "rgba(0,0,0," + (0.55 * a).toFixed(3) + ")"; g.beginPath(); g.arc(x + r * 0.45, y + r * 0.6, r, 0, 7); g.fill();
    g.fillStyle = fg(a); g.beginPath(); g.arc(x, y, r, 0, 7); g.fill();
    g.fillStyle = "rgba(255,255,255," + (0.35 * a).toFixed(3) + ")"; g.beginPath(); g.arc(x - r * 0.25, y - r * 0.25, r * 0.6, 0, 7); g.fill();
    g.fillStyle = "rgba(255,255,255," + (0.95 * a).toFixed(3) + ")"; g.beginPath(); g.arc(x - r * 0.38, y - r * 0.4, r * 0.22, 0, 7); g.fill();
  }

  function present(s) { var n = 0; for (var i = 0; i < N; i++) if (s.seeds[i].on) n++; return n; }

  function blow(s, t, str) {
    if (s.egg) return;
    if (t > s.listenUntil) { s.hintUntil = t + 2.2; return; }
    haptic();
    s.kickV += str * 0.06;
    var have = present(s);
    if (str >= 90 && have >= 0.9 * N && t > s.eggCool) { startEgg(s, t); return; }
    var share = Math.pow(clamp((str - 8) / 85, 0, 1), 1.3);
    var count = Math.round(have * share); if (str > 8 && have > 0) count = Math.max(1, count);
    var list = [];
    for (var i = 0; i < N; i++) { var e = s.seeds[i]; if (e.on) list.push({ e: e, sc: e.Z + 0.5 * e.X + Math.random() * 0.6 }); }
    list.sort(function (a, b) { return b.sc - a.sc; });
    for (var k = 0; k < count; k++) {
      var sd = list[k].e; sd.on = 0;
      var dx = sd.X + 0.9, dy = sd.Y - 0.45, l = Math.hypot(dx, dy) || 1;
      var sp = (35 + 3.2 * str) * rnd(0.55, 1.15);
      s.fly.push({ x: sd.px, y: sd.py, vx: dx / l * sp, vy: dy / l * sp, a: Math.atan2(sd.Y, sd.X), va: rnd(-4, 4), ph: rnd(0, 6.28), f: sd.f });
    }
  }

  function startEgg(s, t) {
    var d = new Date(), hh = ("0" + d.getHours()).slice(-2), mm = ("0" + d.getMinutes()).slice(-2), txt = hh + ":" + mm;
    var P = 8, cols = 0, i, ch;
    for (i = 0; i < txt.length; i++) cols += (txt[i] === ":" ? 1 : 5) + (i < txt.length - 1 ? 1 : 0);
    var x0 = CX - cols * P / 2, y0 = 118 - 3.5 * P, cx = x0, tg = [];
    for (i = 0; i < txt.length; i++) {
      ch = txt[i]; var rows = DIGITS[ch].split(" ");
      for (var r = 0; r < 7; r++) for (var c = 0; c < rows[r].length; c++) if (rows[r][c] === "1") tg.push({ x: cx + c * P + P / 2, y: y0 + r * P + P / 2, dig: 1 });
      cx += (rows[0].length + 1) * P;
    }
    var pts = [];
    for (i = 0; i < N; i++) { var e = s.seeds[i]; if (e.on) { pts.push({ x: e.px, y: e.py, vx: 0, vy: 0, a: Math.atan2(e.Y, e.X) }); e.on = 0; } }
    // лишние семена — тонкое вращающееся кольцо-рамка вокруг цифр
    var extra = pts.length - tg.length;
    for (i = 0; i < extra; i++) tg.push({ ring: (i / Math.max(1, extra)) * Math.PI * 2, dig: 0 });
    // перемешать цели, чтобы путь был вихрем, а не строем
    for (i = tg.length - 1; i > 0; i--) { var j = (Math.random() * (i + 1)) | 0, tmp = tg[i]; tg[i] = tg[j]; tg[j] = tmp; }
    for (i = 0; i < pts.length; i++) pts[i].tg = tg[i];
    s.egg = { t0: t, pts: pts, climax: false, snow: false };
    s.listenUntil = -1;
  }

  W.push({
    id: "05",
    title: "Одуванчик",
    size: "2x2",
    about: "Тапни и дуй в телефон: семена улетают — чем сильнее, тем больше и дальше. Шар отрастает сам за час, по нему видно, сколько прошло времени.",
    egg: "Сдуть весь шар одним сильным дуновением: семена не улетают, а закручиваются вихрем и складываются в текущее время, держатся 3 секунды и падают снегом.",
    controls: [
      { type: "range", label: "Сила дуновения", min: 0, max: 100, step: 1, value: 60, on: function (s, v) { s.strength = v; } },
      { type: "button", label: "Дунуть", on: function (s, t) { blow(s, t, s.strength); } },
      { type: "button", label: "+10 минут", on: function (s) { s.queue += 600 / GROW_SEC; } },
    ],
    init: function (s) {
      s.seeds = [];
      for (var i = 0; i < N; i++) {
        var y = 1 - 2 * (i + 0.5) / N, r = Math.sqrt(1 - y * y), ph = i * 2.39996;
        s.seeds.push({ x: Math.cos(ph) * r, y: y, z: Math.sin(ph) * r, on: 1, g: 1, gv: 0, X: 0, Y: 0, Z: 0, px: CX, py: CY, f: 1 });
      }
      s.fly = []; s.listenUntil = -1; s.hintUntil = -1; s.strength = 60; s.queue = 0; s.qT = 0; s.acc = 0;
      s.egg = null; s.eggCool = -1; s.fast = false; s.kick = 0; s.kickV = 0; s.pulse = -9; s.order = [];
      for (i = 0; i < N; i++) s.order.push(i);
    },
    tap: function (s, x, y, t) {
      if (s.egg) return;
      s.listenUntil = t + 3; s.pulse = t; haptic();
    },
    triggerEgg: function (s, t) {
      if (s.egg) return;
      for (var i = 0; i < N; i++) { var e = s.seeds[i]; if (!e.on) { e.on = 1; e.g = 1; } }
      startEgg(s, t);
    },
    frame: function (s, g, t, dt) {
      var i, e;
      // ---- отрастание: в жизни 1 семя за 30 с ----
      s.acc += dt; while (s.acc >= GROW_SEC) { s.acc -= GROW_SEC; s.queue += 1; }
      if (!s.egg) {
        s.qT -= dt;
        while (s.queue >= 1 && s.qT <= 0) {
          var abs = []; for (i = 0; i < N; i++) if (!s.seeds[i].on) abs.push(s.seeds[i]);
          if (!abs.length) { s.queue = 0; s.fast = false; break; }
          var pick = abs[(Math.random() * abs.length) | 0]; pick.on = 1; pick.g = 0; pick.gv = 0;
          s.queue -= 1; s.qT += s.fast ? 0.018 : 0.06;
        }
        if (s.qT < 0) s.qT = 0;
        if (present(s) === N) s.fast = false;
      }
      // ---- покачивание стебля: пружина + толчок от дуновения ----
      s.kickV += (-30 * s.kick - 4 * s.kickV) * dt; s.kick += s.kickV * dt;
      var sway = Math.sin(t * 0.7) * 1.6 + Math.sin(t * 1.9) * 0.6 + s.kick * 4;
      var hx = CX + sway, hy = CY + Math.abs(s.kick) * 0.8;
      // стебель
      g.strokeStyle = C.dim; g.lineWidth = 1.6; g.lineCap = "round";
      g.beginPath(); g.moveTo(hx, hy + 4); g.quadraticCurveTo(CX + sway * 0.5 - 4, 200, CX - 6, 252); g.stroke();
      // ---- семена на шаре ----
      var rot = t * 0.22, cr = Math.cos(rot), sr = Math.sin(rot), tl = 0.28, ct = Math.cos(tl), st = Math.sin(tl);
      for (i = 0; i < N; i++) {
        e = s.seeds[i];
        var X = e.x * cr - e.z * sr, Z0 = e.x * sr + e.z * cr;
        var Y = e.y * ct - Z0 * st, Z = e.y * st + Z0 * ct;
        e.X = X; e.Y = Y; e.Z = Z; e.f = (Z + 1) / 2;
        if (e.on && e.g < 1.2) { e.gv += (90 * (1 - e.g) - 9 * e.gv) * dt; e.g += e.gv * dt; }
        e.px = hx + R * X * clamp(e.g, 0, 1.2); e.py = hy + R * Y * clamp(e.g, 0, 1.2);
      }
      s.order.sort(function (a, b) { return s.seeds[a].Z - s.seeds[b].Z; });
      var drewCore = false;
      for (var o = 0; o < N; o++) {
        e = s.seeds[s.order[o]];
        if (!drewCore && e.Z > 0) { drewCore = true; g.fillStyle = C.dim; g.beginPath(); g.arc(hx, hy, 3.4, 0, 7); g.fill(); }
        if (!e.on) continue;
        var gg = clamp(e.g, 0, 1.2), al = (0.18 + 0.82 * e.f) * clamp(e.g * 1.5, 0, 1);
        g.strokeStyle = fg(al * 0.35); g.lineWidth = 0.6;
        g.beginPath(); g.moveTo(hx + (e.px - hx) * 0.18, hy + (e.py - hy) * 0.18); g.lineTo(e.px, e.py); g.stroke();
        pappus(g, e.px, e.py, Math.atan2(e.Y, e.X), (3.5 + 3 * e.f) * gg, al, 0.42, 1);
        g.fillStyle = fg(al); g.beginPath(); g.arc(e.px, e.py, (0.9 + 1.1 * e.f) * gg, 0, 7); g.fill();
      }
      if (!drewCore) { g.fillStyle = C.dim; g.beginPath(); g.arc(hx, hy, 3.4, 0, 7); g.fill(); }
      // ---- летящие семена ----
      for (i = s.fly.length - 1; i >= 0; i--) {
        var p = s.fly[i];
        p.vx += (Math.sin(t * 1.7 + p.ph) * 34 + Math.cos(t * 0.9 + p.ph * 2) * 18) * dt;
        p.vy += (-10 + Math.sin(t * 2.3 + p.ph) * 28) * dt;
        var drag = Math.exp(-0.7 * dt); p.vx *= drag; p.vy *= drag;
        p.x += p.vx * dt; p.y += p.vy * dt; p.a += p.va * dt;
        var m = Math.min(p.x, 260 - p.x, p.y, 260 - p.y);
        if (m < -12) { s.fly.splice(i, 1); continue; }
        var fa = clamp(m / 26, 0, 1) * (0.4 + 0.6 * p.f);
        pappus(g, p.x, p.y, p.a, 5 + 2 * p.f, fa, 0.42, 0.25 + 0.75 * Math.abs(Math.cos(p.a * 0.8 + p.ph)));
        g.fillStyle = fg(fa); g.beginPath(); g.arc(p.x, p.y, 1.4 + p.f * 0.6, 0, 7); g.fill();
      }
      // ---- пасхалка ----
      if (s.egg) {
        var E = s.egg, el = t - E.t0;
        if (el >= 4.6 && !E.snow) { E.snow = true; for (i = 0; i < E.pts.length; i++) { E.pts[i].vx = rnd(-8, 8); E.pts[i].vy = rnd(-15, 5); } }
        var sc = 1 + 1.2 * ease(el / 1.2);
        for (i = 0; i < E.pts.length; i++) {
          var q = E.pts[i], tx, ty;
          if (E.snow) {
            q.vy += (34 - q.vy) * 1.3 * dt; q.vx += (Math.sin(t * 2.1 + i) * 26 - q.vx) * 1.5 * dt;
            q.x += q.vx * dt; q.y += q.vy * dt;
          } else {
            if (el < 1.2) {
              var rad = 95 - 55 * ease(el / 1.2), ang = i * 2.39996 + el * (3 + el * 4);
              tx = CX + rad * Math.cos(ang); ty = 118 + rad * 0.8 * Math.sin(ang);
              q.vx += (50 * (tx - q.x) - 8 * q.vx) * dt; q.vy += (50 * (ty - q.y) - 8 * q.vy) * dt;
            } else {
              if (q.tg.dig) { tx = q.tg.x; ty = q.tg.y; }
              else { var ra = q.tg.ring + el * 0.5; tx = CX + 116 * Math.cos(ra); ty = 118 + 80 * Math.sin(ra); }
              q.vx += (95 * (tx - q.x) - 8 * q.vx) * dt; q.vy += (95 * (ty - q.y) - 8 * q.vy) * dt;
            }
            q.x += q.vx * dt; q.y += q.vy * dt;
          }
          q.a += dt * 2;
        }
        if (!E.climax && el >= 1.75) { E.climax = true; haptic(); }
        var alpha = E.snow ? clamp(1 - (el - 4.6) / 2.2, 0, 1) : 1;
        var wob = el > 1.75 ? 1 + 0.16 * Math.sin((el - 1.75) * 15) * Math.exp(-(el - 1.75) * 3) : 1;
        if (E.climax && el < 2.4) { // вспышка и ударное кольцо
          var k2 = (el - 1.75) / 0.65;
          g.fillStyle = "rgba(255,255,255," + (0.28 * (1 - k2)).toFixed(3) + ")"; g.fillRect(0, 0, 260, 260);
          g.strokeStyle = fg(0.7 * (1 - k2)); g.lineWidth = 2.5 * (1 - k2) + 0.5;
          g.beginPath(); g.ellipse(CX, 118, 20 + 170 * ease(k2), (20 + 170 * ease(k2)) * 0.7, 0, 0, 7); g.stroke();
        }
        for (i = 0; i < E.pts.length; i++) {
          q = E.pts[i];
          var dig = q.tg.dig || el < 1.2, rr = 1.3 * sc * (dig ? wob : 0.7), aa = alpha * (dig ? 1 : 0.45);
          pappus(g, q.x, q.y, q.a, rr * 2.4, aa * 0.6, 0.5, 1);
          bead(g, q.x, q.y, rr, aa);
        }
        if (el >= 6.8) {
          s.egg = null; s.fast = true; s.queue = N; s.qT = 0; s.eggCool = t + 5;
        }
      }
      // ---- «слушаю» ----
      if (t < s.listenUntil) {
        var pr = (s.listenUntil - t) / 3;
        g.strokeStyle = C.faint; g.lineWidth = 1;
        g.beginPath(); g.arc(hx, hy, R + 16, 0, 7); g.stroke();
        g.strokeStyle = C.red; g.lineWidth = 2.2; g.lineCap = "round";
        g.beginPath(); g.arc(hx, hy, R + 16, -Math.PI / 2, -Math.PI / 2 + pr * Math.PI * 2); g.stroke();
        var blink = 0.55 + 0.45 * Math.sin(t * 9);
        g.fillStyle = "rgba(255,59,65," + blink.toFixed(3) + ")"; g.beginPath(); g.arc(20, 18, 3, 0, 7); g.fill();
        label(g, "слушаю", 28, 22, C.red, 10);
      } else if (t < s.hintUntil) {
        label(g, "тапни, потом дуй", 14, 22, C.dim, 10);
      }
      if (t - s.pulse < 0.5) {
        var kp = (t - s.pulse) / 0.5;
        g.strokeStyle = "rgba(255,59,65," + (0.5 * (1 - kp)).toFixed(3) + ")"; g.lineWidth = 1.5;
        g.beginPath(); g.arc(hx, hy, R + 4 + 12 * ease(kp), 0, 7); g.stroke();
      }
      // ---- сколько осталось до полного шара ----
      var miss = N - present(s);
      if (miss > 0 && !s.egg) {
        var mins = Math.max(1, Math.ceil(miss * GROW_SEC / 60 - (s.queue * GROW_SEC) / 60));
        label(g, s.fast ? "отрастает" : "полный через " + mins + " мин", 14, 250, C.faint, 9);
      }
    },
  });
})();
