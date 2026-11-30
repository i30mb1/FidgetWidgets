// 01 «Перекат» — two 2×2 trays on one home screen; a steel ball rolls from one into the other.
(function () {
  var WALL = "#060607";
  var TR = [{ x: 25, y: 15, w: 230, h: 230 }, { x: 285, y: 15, w: 230, h: 230 }];
  var IN = 14, R = 12, G = 1900, WINDOW = 2.4, NEED = 10;
  var TAU = Math.PI * 2;

  function rr(g, x, y, w, h, r) {
    g.beginPath(); g.moveTo(x + r, y); g.arcTo(x + w, y, x + w, y + h, r); g.arcTo(x + w, y + h, x, y + h, r);
    g.arcTo(x, y + h, x, y, r); g.arcTo(x, y, x + w, y, r); g.closePath();
  }
  function dot(g, x, y, r, c) { g.fillStyle = c; g.beginPath(); g.arc(x, y, r, 0, TAU); g.fill(); }
  function f0(i) { return { x0: TR[i].x + IN + R, x1: TR[i].x + TR[i].w - IN - R, y0: TR[i].y + IN + R, y1: TR[i].y + TR[i].h - IN - R }; }
  function lerp(a, b, k) { return a + (b - a) * k; }
  function ease(k) { k = Math.max(0, Math.min(1, k)); return k * k * (3 - 2 * k); }
  // heat 0..1 : steel grey → orange → white
  function heatRGB(h, which) {
    var A = which ? [154, 160, 168] : [78, 83, 90], B = which ? [255, 150, 60] : [190, 70, 20], Cc = which ? [255, 252, 244] : [255, 205, 150];
    var c = h < 0.6 ? A.map(function (v, i) { return lerp(v, B[i], h / 0.6); }) : B.map(function (v, i) { return lerp(v, Cc[i], (h - 0.6) / 0.4); });
    return c.map(Math.round);
  }
  function rgb(c, a) { return "rgba(" + c[0] + "," + c[1] + "," + c[2] + "," + (a == null ? 1 : a) + ")"; }

  function drawBall(s, g, x, y, scale, t, alpha) {
    var b = s.b, r = R * scale, h = s.heat;
    g.save(); g.globalAlpha = alpha == null ? 1 : alpha;
    // offset shadow on the matte tray
    g.fillStyle = "rgba(0,0,0,0.55)"; g.beginPath(); g.ellipse(x + 3 * scale, y + 5 * scale, r * 1.02, r * 0.9, 0, 0, TAU); g.fill();
    if (h > 0.25) { dot(g, x, y, r * (1.6 + 0.6 * h), rgb(heatRGB(h, 1), 0.10 + 0.18 * h)); }
    g.translate(x, y);
    var q = b.sq * Math.exp(-(t - b.sqT) * 8) * Math.cos((t - b.sqT) * 38);
    g.rotate(b.sqA); g.scale(1 - q, 1 + q * 0.6); g.rotate(-b.sqA);
    dot(g, 0, 0, r, rgb(heatRGB(h, 0)));
    dot(g, -r * 0.14, -r * 0.16, r * 0.84, rgb(heatRGB(h, 1)));
    // rolling mark: a small pit that travels across the ball in the direction of motion
    var ph = b.roll % TAU, cs = Math.cos(ph);
    if (cs > 0) {
      var off = Math.sin(ph) * r * 0.7, ca = Math.cos(b.dir), sa = Math.sin(b.dir);
      dot(g, off * ca + r * 0.12 * -sa, off * sa + r * 0.12 * ca, r * 0.13 * (0.4 + 0.6 * cs), rgb(heatRGB(h, 0), 0.8));
    }
    dot(g, -r * 0.34, -r * 0.38, r * 0.46, "rgba(255,255,255,0.20)");   // soft highlight
    dot(g, -r * 0.38, -r * 0.44, r * 0.15, "rgba(255,255,255,0.95)");   // sharp glint
    dot(g, r * 0.42, r * 0.46, r * 0.08, "rgba(255,255,255,0.25)");     // bounce light
    g.restore();
  }

  function clipInner(g) {
    g.beginPath();
    TR.forEach(function (T) { g.rect(T.x + IN, T.y + IN, T.w - 2 * IN, T.h - 2 * IN); });
    g.clip();
  }

  function startEgg(s, t) {
    if (s.egg || t < s.cool) return;
    s.egg = { t0: t, burst: false, sparks: [], prev: null, u0: s.b.tray === 1 ? Math.PI / 2 : -Math.PI / 2, sx: s.b.x, sy: s.b.y };
    s.b.mode = "egg";
    if (s.tg) { s.tg.setTransform(1, 0, 0, 1, 0, 0); s.tg.clearRect(0, 0, 1080, 520); s.tg.setTransform(2, 0, 0, 2, 0, 0); }
  }

  function bounce(s, t, ang, speed) {
    var b = s.b;
    b.sq = Math.min(0.22, speed / 2600); b.sqT = t; b.sqA = ang;
    if (speed > 70) haptic();
  }

  function arrive(s, t) {
    var b = s.b;
    b.mode = "roll"; b.tray = b.to; haptic();
    s.streak = (t - s.lastX < WINDOW) ? s.streak + 1 : 1; s.lastX = t; s.cnt[b.tray]++;
    if (s.streak >= NEED) startEgg(s, t);
  }

  function step(s, t, dt) {
    var b = s.b;
    TR.forEach(function (T, i) {
      var tl = s.tilt[i], on = t < tl.until;
      var tx = on ? tl.tx : 0, ty = on ? tl.ty : 0;
      tl.vx += ((tx - tl.x) * 160 - tl.vx * 15) * dt; tl.vy += ((ty - tl.y) * 160 - tl.vy * 15) * dt;
      tl.x += tl.vx * dt; tl.y += tl.vy * dt;
    });
    if (b.mode === "roll") {
      var tl = s.tilt[b.tray], F = f0(b.tray);
      b.vx += tl.x * G * dt; b.vy += tl.y * G * dt;
      var fr = Math.exp(-1.3 * dt); b.vx *= fr; b.vy *= fr;
      var sp = Math.hypot(b.vx, b.vy);
      if (sp < 4 && Math.abs(tl.x) + Math.abs(tl.y) < 0.02) { b.vx *= 0.8; b.vy *= 0.8; }
      b.x += b.vx * dt; b.y += b.vy * dt;
      b.roll += sp * dt / R; if (sp > 3) b.dir = Math.atan2(b.vy, b.vx);
      var linked = s.known[0] && s.known[1];
      if (b.x > F.x1) {
        if (b.tray === 0 && linked && b.vx > 40) { b.mode = "transit"; b.to = 1; b.fx = b.x; b.fy = b.y; b.ex = f0(1).x0 + 1; b.tt = 0; b.dur = Math.max(0.07, Math.min(0.28, (b.ex - b.x) / b.vx)); }
        else { b.x = F.x1; bounce(s, t, 0, Math.abs(b.vx)); b.vx = -b.vx * 0.5; }
      } else if (b.x < F.x0) {
        if (b.tray === 1 && linked && b.vx < -40) { b.mode = "transit"; b.to = 0; b.fx = b.x; b.fy = b.y; b.ex = f0(0).x1 - 1; b.tt = 0; b.dur = Math.max(0.07, Math.min(0.28, (b.x - b.ex) / -b.vx)); }
        else { b.x = F.x0; bounce(s, t, 0, Math.abs(b.vx)); b.vx = -b.vx * 0.5; }
      }
      if (b.y > F.y1) { b.y = F.y1; bounce(s, t, Math.PI / 2, Math.abs(b.vy)); b.vy = -b.vy * 0.5; }
      else if (b.y < F.y0) { b.y = F.y0; bounce(s, t, Math.PI / 2, Math.abs(b.vy)); b.vy = -b.vy * 0.5; }
    } else if (b.mode === "transit") {
      b.tt += dt; var k = Math.min(1, b.tt / b.dur);
      b.x = lerp(b.fx, b.ex, k); b.y += b.vy * dt * 0.3; b.roll += Math.abs(b.vx) * dt / R;
      if (k >= 1) arrive(s, t);
    }
    if (s.streak && t - s.lastX > WINDOW && !s.egg) s.streak = 0;
    var target = s.egg ? 1 : Math.min(1, s.streak / NEED);
    s.heat += (target - s.heat) * Math.min(1, dt * (target > s.heat ? 4 : 1.2));
  }

  function eggFrame(s, g, t, dt) {
    var e = s.egg, tau = t - e.t0, b = s.b;
    var LOOP = 3.0, u;
    if (tau < LOOP) {
      var k = tau / LOOP; u = e.u0 + TAU * 1.5 * Math.pow(k, 1.35);
      var px = 270 + 205 * Math.sin(u), py = 130 + 80 * Math.sin(2 * u);
      var m = ease(tau / 0.45); b.x = lerp(e.sx, px, m); b.y = lerp(e.sy, py, m);
      if (e.prev && s.tg) {
        var tg = s.tg; tg.lineCap = "round";
        tg.strokeStyle = "rgba(255,120,40,0.16)"; tg.lineWidth = 16; tg.beginPath(); tg.moveTo(e.prev[0], e.prev[1]); tg.lineTo(b.x, b.y); tg.stroke();
        tg.strokeStyle = "rgba(255,190,110,0.45)"; tg.lineWidth = 5; tg.stroke();
        tg.strokeStyle = "rgba(255,250,235,0.95)"; tg.lineWidth = 1.6; tg.stroke();
      }
      e.prev = [b.x, b.y]; b.roll += 0.5; b.dir = u;
    } else if (!e.burst) {
      e.burst = true; e.bx = b.x; e.by = b.y; haptic();
      for (var i = 0; i < 80; i++) {
        var a = Math.random() * TAU, v = 60 + Math.random() * 380;
        e.sparks.push({ x: b.x, y: b.y, vx: Math.cos(a) * v, vy: Math.sin(a) * v - 60, life: 0.5 + Math.random() * 1.0, age: 0, z: Math.random() });
      }
    }
    // persistent glowing trail (offscreen bitmap): bright over the trays, faint in the gap
    var fade = tau < 3.2 ? 1 : Math.max(0, 1 - (tau - 3.2) / 1.6);
    if (s.trail && fade > 0) {
      g.save(); g.globalAlpha = 0.25 * fade; g.drawImage(s.trail, 0, 0, 540, 260); g.restore();
      g.save(); clipInner(g); g.globalAlpha = fade; g.drawImage(s.trail, 0, 0, 540, 260); g.restore();
    }
    if (tau < LOOP) {
      var grow = tau > 2.5 ? 1 + 1.3 * ease((tau - 2.5) / 0.5) : 1;   // flies at the viewer before it pops
      var jit = tau > 2.5 ? (Math.random() - 0.5) * 2 * (grow - 1) : 0;
      drawBall(s, g, b.x + jit, b.y + jit, grow, t);
    }
    if (e.burst) {
      var bt = tau - LOOP;
      if (bt < 0.3) { g.fillStyle = "rgba(255,240,220," + (0.55 * (1 - bt / 0.3)) + ")"; g.fillRect(0, 0, 540, 260); }
      if (bt < 0.9) {
        var rr0 = 20 + 320 * ease(bt / 0.9);
        g.strokeStyle = "rgba(255,200,140," + (0.8 * (1 - bt / 0.9)) + ")"; g.lineWidth = 3 * (1 - bt / 0.9) + 0.5;
        g.beginPath(); g.arc(e.bx, e.by, rr0, 0, TAU); g.stroke();
      }
      e.sparks.forEach(function (p) {
        p.age += dt; if (p.age > p.life) return;
        var ox = p.x, oy = p.y;
        p.vy += 260 * dt; p.vx *= Math.exp(-1.5 * dt); p.vy *= Math.exp(-1.5 * dt);
        p.x += p.vx * dt; p.y += p.vy * dt;
        var k2 = 1 - p.age / p.life, sz = (1 + p.z * 2.2) * (0.5 + k2);
        var c = heatRGB(Math.max(0.35, k2), 1);
        g.strokeStyle = rgb(c, 0.5 * k2); g.lineWidth = sz; g.lineCap = "round";
        g.beginPath(); g.moveTo(ox - p.vx * 0.03, oy - p.vy * 0.03); g.lineTo(p.x, p.y); g.stroke();
        dot(g, p.x + sz * 0.5, p.y + sz * 0.6, sz * 0.9, "rgba(0,0,0," + 0.3 * k2 + ")");
        dot(g, p.x, p.y, sz, rgb(c, k2));
        dot(g, p.x - sz * 0.3, p.y - sz * 0.3, sz * 0.35, "rgba(255,255,255," + k2 + ")");
      });
    }
    if (tau > 4.4 && b.mode === "egg") {        // a new cold ball rolls in from a corner
      var F = f0(0); s.heat = 0; s.streak = 0;
      b.mode = "roll"; b.tray = 0; b.x = F.x0; b.y = F.y0; b.vx = 150; b.vy = 120; b.born = t;
    }
    if (tau > 5.4) { s.egg = null; s.cool = t + 4; }
  }

  W.push({
    id: "01",
    title: "Перекат",
    size: "4x2",
    about: "Тап у края лотка наклоняет его: стальной шарик скатывается и перекатывается в соседний такой же виджет; если соседа с той стороны нет — отскакивает от бортика. Первый тап по каждому виджету связывает их.",
    egg: "Прогнать шарик между лотками 10 раз подряд без остановки: он раскаляется добела, чертит светящуюся восьмёрку через оба виджета и рассыпается искрами; из угла выкатывается новый холодный.",
    init: function (s) {
      var F = f0(0);
      s.b = { tray: 0, x: (F.x0 + F.x1) / 2, y: (F.y0 + F.y1) / 2, vx: 0, vy: 0, mode: "roll", roll: 0, dir: 0, sq: 0, sqT: -9, sqA: 0, born: -9 };
      s.tilt = [{ x: 0, y: 0, vx: 0, vy: 0, tx: 0, ty: 0, until: 0 }, { x: 0, y: 0, vx: 0, vy: 0, tx: 0, ty: 0, until: 0 }];
      s.known = [false, false]; s.linkT = -9; s.streak = 0; s.lastX = -9; s.heat = 0; s.cnt = [0, 0]; s.cool = 0; s.egg = null;
      s.flash = [-9, -9];
      var cv = document.createElement("canvas"); cv.width = 1080; cv.height = 520;
      s.trail = cv; s.tg = cv.getContext("2d"); s.tg.setTransform(2, 0, 0, 2, 0, 0);
    },
    frame: function (s, g, t, dt) {
      var n = 3; for (var i = 0; i < n; i++) step(s, t, dt / n);
      g.fillStyle = WALL; g.fillRect(0, 0, 540, 260);
      // the link across the gap: faint until both widgets were tapped once
      var linked = s.known[0] && s.known[1], lk = Math.max(0, 1 - (t - s.linkT) / 0.8);
      for (var j = 0; j < 7; j++) dot(g, 270, 60 + j * 23, 1.2 + lk * 1.5, linked ? (lk > 0 ? C.dim : C.line) : "#121316");
      TR.forEach(function (T, i) {
        var tl = s.tilt[i];
        g.fillStyle = C.card; rr(g, T.x, T.y, T.w, T.h, 22); g.fill();
        var ox = tl.x * 9, oy = tl.y * 9;
        g.fillStyle = C.seat; rr(g, T.x + IN + ox * 0.3, T.y + IN + oy * 0.3, T.w - 2 * IN, T.h - 2 * IN, 14); g.fill();
        // matte dot texture, slides a touch with the tilt
        g.fillStyle = "#1d1f23";
        for (var yy = T.y + IN + 10; yy < T.y + T.h - IN - 4; yy += 12) for (var xx = T.x + IN + 10; xx < T.x + T.w - IN - 4; xx += 12) {
          g.beginPath(); g.arc(xx + ox * 0.5, yy + oy * 0.5, 1.1, 0, TAU); g.fill();
        }
        g.strokeStyle = C.line; g.lineWidth = 1; rr(g, T.x + IN + 0.5, T.y + IN + 0.5, T.w - 2 * IN - 1, T.h - 2 * IN - 1, 14); g.stroke();
        // the low side of the tilted tray catches light on its rim
        var L = [[tl.x, T.x + T.w - IN, T.y + IN + 16, T.x + T.w - IN, T.y + T.h - IN - 16], [-tl.x, T.x + IN, T.y + IN + 16, T.x + IN, T.y + T.h - IN - 16],
                 [tl.y, T.x + IN + 16, T.y + T.h - IN, T.x + T.w - IN - 16, T.y + T.h - IN], [-tl.y, T.x + IN + 16, T.y + IN, T.x + T.w - IN - 16, T.y + IN]];
        L.forEach(function (l) {
          if (l[0] <= 0.02) return;
          g.strokeStyle = "rgba(241,239,233," + Math.min(0.7, l[0] * 1.4) + ")"; g.lineWidth = 1.5;
          g.beginPath(); g.moveTo(l[1], l[2]); g.lineTo(l[3], l[4]); g.stroke();
        });
        // tap ring
        var fk = (t - s.flash[i]) / 0.4;
        if (fk >= 0 && fk < 1 && s.fp) { g.strokeStyle = "rgba(142,140,134," + 0.6 * (1 - fk) + ")"; g.lineWidth = 1; g.beginPath(); g.arc(s.fp[i][0], s.fp[i][1], 6 + 16 * ease(fk), 0, TAU); g.stroke(); }
        // transfer counter in the corner
        var txt = String(s.streak), wdt = txt.length * 12 - 2, col = s.streak ? (s.heat > 0.5 ? rgb(heatRGB(s.heat, 1)) : C.dim) : C.faint;
        dotDigits(g, txt, T.x + T.w - IN - 10 - wdt, T.y + IN + 10, 2, col);
        if (!s.known[i]) { g.fillStyle = C.faint; for (var d = 0; d < 3; d++) { g.beginPath(); g.arc(T.x + IN + 14 + d * 6, T.y + IN + 16, 1.4, 0, TAU); g.fill(); } }
      });
      if (s.egg) { eggFrame(s, g, t, dt); if (s.b.mode !== "roll") return; }
      var b = s.b;
      if (b.mode === "transit") {
        // inside the gap the ball is "between widgets": only a faint smear on the wallpaper
        var k = b.tt / b.dur, gx0 = TR[0].x + TR[0].w, gx1 = TR[1].x;
        if (b.x > gx0 - R && b.x < gx1 + R) {
          g.fillStyle = "rgba(154,160,168,0.18)"; g.beginPath(); g.ellipse(b.x, b.y, 18, R * 0.55, 0, 0, TAU); g.fill();
        }
        g.save(); clipInner(g); drawBall(s, g, b.x, b.y, 1, t); g.restore();
      } else {
        var born = Math.min(1, (t - b.born) / 0.35);
        drawBall(s, g, b.x, b.y, 0.6 + 0.4 * ease(born), t, ease(born * 1.5));
      }
    },
    tap: function (s, x, y, t) {
      var i = -1;
      TR.forEach(function (T, k) { if (x >= T.x && x <= T.x + T.w && y >= T.y && y <= T.y + T.h) i = k; });
      if (i < 0 || s.egg) return;
      var T = TR[i], lx = x - T.x, ly = y - T.y, tl = s.tilt[i];
      if (!s.known[i]) { s.known[i] = true; if (s.known[0] && s.known[1]) s.linkT = t; }
      var d = [lx, T.w - lx, ly, T.h - ly], m = Math.min.apply(null, d), side = d.indexOf(m);
      if (m < 72) { tl.tx = [-1, 1, 0, 0][side] * 0.42; tl.ty = [0, 0, -1, 1][side] * 0.42; }
      else { var vx = lx - T.w / 2, vy = ly - T.h / 2, l = Math.hypot(vx, vy) || 1; tl.tx = vx / l * 0.2; tl.ty = vy / l * 0.2; }
      tl.until = t + 0.9;
      s.flash[i] = t; s.fp = s.fp || [[0, 0], [0, 0]]; s.fp[i] = [x, y];
      haptic();
    },
    swipe: function (s, x, y, dy, t) {
      var i = x < 270 ? 0 : 1, tl = s.tilt[i];
      if (s.egg) return;
      tl.tx = 0; tl.ty = dy > 0 ? 0.42 : -0.42; tl.until = t + 0.8;
    },
    triggerEgg: function (s, t) { s.cool = 0; startEgg(s, t); },
  });
})();
