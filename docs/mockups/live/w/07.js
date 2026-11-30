// 07 «Градусник телефона» — температура батареи столбиком точек; жара плавит точки, капли копятся внизу.
(function () {
  var ROWS = 18, RP = 9, COLX = [40, 52], BOT = 188, BULB = { x: 46, y: 213 }, FLOOR = 250;
  var DX = 104, DY = 58, DP = 7;
  var FG = [241, 239, 233], RED = [255, 59, 65], FAINT = [58, 61, 67], ICE = [172, 190, 205];
  function clamp(v, a, b) { return v < a ? a : v > b ? b : v; }
  function ease(p) { p = clamp(p, 0, 1); return p * p * (3 - 2 * p); }
  function rnd(a, b) { return a + Math.random() * (b - a); }
  function mixA(a, b, k) { k = clamp(k, 0, 1); return [a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k]; }
  function css(c, a) { return "rgba(" + Math.round(c[0]) + "," + Math.round(c[1]) + "," + Math.round(c[2]) + "," + (a == null ? 1 : clamp(a, 0, 1)).toFixed(3) + ")"; }
  function heatCol(T) { return mixA(FG, RED, (T - 30) / 12); }
  function mkCanvas() { var c = document.createElement("canvas"); c.width = 520; c.height = 520; var x = c.getContext("2d"); x.scale(2, 2); return { c: c, g: x }; }
  function mood(T) { return T < 32 ? "спокоен" : T < 38 ? "тёплый" : T < 45 ? "горячо" : "перегрев"; }

  function digitDots(txt) { // точки цифр 5×7 той же сетки, что dotDigits, но каждая — отдельно (чтобы оплывать)
    var out = [], cx = DX;
    for (var i = 0; i < txt.length; i++) {
      var rows = (DIGITS[txt[i]] || DIGITS[" "]).split(" ");
      for (var r = 0; r < 7; r++) for (var c = 0; c < rows[r].length; c++) if (rows[r][c] === "1")
        out.push({ x: cx + c * DP + DP / 2, y: DY + r * DP + DP / 2, r: r, h: (r * 7 + c * 13 + i * 31) % 17 / 17 });
      cx += (rows[0].length + 1) * DP;
    }
    return { dots: out, w: cx - DX - DP };
  }

  function addBlob(s, x, col, r) {
    var b = clamp(Math.floor(x / 5), 0, 51);
    var y = FLOOR - s.h[b];
    s.blobs.push({ x: x, y: y, r: r, col: col });
    if (s.h[b] < 30) {
      s.h[b] += r * 0.9;
      for (var k = -1; k <= 1; k += 2) { var n = b + k; if (n >= 0 && n < 52 && s.h[b] - s.h[n] > 5) { s.h[n] += r * 0.4; s.h[b] -= r * 0.3; } }
    }
    if (s.blobs.length > 420) s.blobs.shift();
    s.dirty = true;
  }
  function redrawPile(s) {
    var g = s.pile.g; g.clearRect(0, 0, 260, 260);
    for (var i = 0; i < s.blobs.length; i++) {
      var b = s.blobs[i], col = mixA(b.col, ICE, s.ice);
      g.fillStyle = "rgba(0,0,0,0.5)"; g.beginPath(); g.ellipse(b.x + 1, b.y + 1.2, b.r * 1.35, b.r * 0.8, 0, 0, 7); g.fill();
      g.fillStyle = css(col); g.beginPath(); g.ellipse(b.x, b.y, b.r * 1.35, b.r * 0.8, 0, 0, 7); g.fill();
      g.fillStyle = "rgba(255,255,255," + (0.18 + 0.2 * s.ice).toFixed(3) + ")"; g.beginPath(); g.ellipse(b.x - b.r * 0.3, b.y - b.r * 0.25, b.r * 0.6, b.r * 0.3, 0, 0, 7); g.fill();
      if (s.ice > 0.5) { g.fillStyle = "rgba(255,255,255," + (s.ice * 0.9).toFixed(3) + ")"; g.beginPath(); g.arc(b.x - b.r * 0.55, b.y - b.r * 0.35, 0.7, 0, 7); g.fill(); }
    }
    s.drawnIce = s.ice; s.dirty = false;
  }

  function startEgg(s, t) {
    var segs = [];
    function grow(x, y, ang, len, depth, t0) {
      var steps = Math.round(len / 6);
      for (var i = 0; i < steps && segs.length < 1100; i++) {
        ang += rnd(-0.32, 0.32);
        var nx = x + Math.cos(ang) * 6, ny = y + Math.sin(ang) * 6;
        segs.push({ x1: x, y1: y, x2: nx, y2: ny, b: t0 + i * 0.042, w: 1.8 / (depth + 1) + 0.35 });
        if (depth < 3 && Math.random() < 0.2) grow(nx, ny, ang + (Math.random() < 0.5 ? -1 : 1) * rnd(0.7, 1.1), (steps - i) * 6 * 0.55, depth + 1, t0 + i * 0.042);
        x = nx; y = ny;
        if (x < -4 || x > 264 || y < -4 || y > 264) break;
      }
    }
    for (var k = 0; k < 20; k++) {
      var side = k % 4, u = rnd(0.05, 0.95), x, y, a;
      if (side === 0) { x = u * 260; y = 0; a = Math.PI / 2; } else if (side === 1) { x = 260; y = u * 260; a = Math.PI; }
      else if (side === 2) { x = u * 260; y = 260; a = -Math.PI / 2; } else { x = 0; y = u * 260; a = 0; }
      grow(x, y, a + rnd(-0.4, 0.4), rnd(70, 125), 0, rnd(0, 0.25));
    }
    segs.sort(function (p, q) { return p.b - q.b; });
    s.frost.g.clearRect(0, 0, 260, 260);
    s.egg = { t0: t, segs: segs, idx: 0, climax: false, shattered: false, parts: [] };
    s.wasHot = false;
  }

  W.push({
    id: "07",
    title: "Градусник телефона",
    size: "2x2",
    about: "Температура батареи столбиком точек и «настроение» телефона. В игре или на зарядке точки плавятся и капают, капли копятся внизу; остынет — капли замерзают. Тап — максимум за сеанс.",
    egg: "Остудить телефон из «горячо» (42° и выше) до нормы (34° и ниже): от краёв по карточке разрастается иней, трескается и осыпается блёстками, лужица капель исчезает.",
    controls: [
      { type: "range", label: "Температура батареи, °C", min: 20, max: 50, step: 0.5, value: 31, on: function (s, v) { s.base = v; } },
      { type: "button", label: "Игра 5 минут", on: function (s, t) { s.gameAt = t; } },
    ],
    init: function (s) {
      s.base = 31; s.T = 31; s.gameAt = -99; s.max = 31; s.tapAt = -9; s.spawn = 0;
      s.drips = []; s.blobs = []; s.h = []; for (var i = 0; i < 52; i++) s.h.push(0);
      s.ice = 1; s.drawnIce = -1; s.dirty = true; s.wasHot = false; s.egg = null; s.eggCool = -1;
      s.pile = mkCanvas(); s.frost = mkCanvas();
    },
    tap: function (s, x, y, t) { s.tapAt = t; haptic(); },
    triggerEgg: function (s, t) { if (!s.egg) startEgg(s, t); },
    frame: function (s, g, t, dt) {
      var i, k;
      // ---- температура: ползунок + «игра» (6 с нагрев, потом остывает) ----
      var ge = t - s.gameAt, bump = 0;
      if (ge >= 0 && ge < 18) bump = ge < 6 ? 17 * ease(ge / 6) : ge < 7.5 ? 17 : 17 * (1 - ease((ge - 7.5) / 10));
      var target = clamp(s.base + bump, 20, 50);
      s.T += (target - s.T) * (1 - Math.exp(-2.2 * dt));
      var T = s.T; if (T > s.max) s.max = T;
      if (T >= 42) s.wasHot = true;
      if (s.wasHot && T <= 34 && !s.egg && t > s.eggCool) startEgg(s, t);
      var hot = clamp((T - 40) / 8, 0, 1), col = heatCol(T);
      s.ice += ((T < 40 ? 1 : 0) - s.ice) * (1 - Math.exp(-1.2 * dt));
      if (s.dirty || Math.abs(s.ice - s.drawnIce) > 0.015) redrawPile(s);
      // ---- кучка застывших капель (постоянная картинка) ----
      if (!s.egg || !s.egg.shattered) g.drawImage(s.pile.c, 0, 0, 260, 260);
      // ---- столбик ----
      var fill = clamp((T - 20) / 30, 0, 1) * ROWS, topRow = Math.ceil(fill) - 1;
      for (var r = 0; r < ROWS; r++) for (var c = 0; c < 2; c++) {
        var x = COLX[c], y = BOT - r * RP, on = r < fill, part = clamp(fill - r, 0, 1);
        var cc = on ? mixA(FAINT, col, 0.25 + 0.75 * part) : FAINT, ry = 3.1, sag = 0;
        if (on && r >= topRow - 1 && hot > 0) { sag = hot * (1.5 + 1.5 * Math.sin(t * 1.4 + c * 2 + r)) * (r === topRow ? 1 : 0.5); ry *= 1 + hot * 0.5; }
        g.fillStyle = css(cc); g.beginPath(); g.ellipse(x, y + sag, 3.1, ry, 0, 0, 7); g.fill();
      }
      // колба
      for (var by = -14; by <= 14; by += 7) for (var bx = -14; bx <= 14; bx += 7) {
        if (bx * bx + by * by > 16 * 16) continue;
        g.fillStyle = css(col); g.beginPath(); g.arc(BULB.x + bx, BULB.y + by, 2.6, 0, 7); g.fill();
      }
      // тап: огонёк бежит вверх по столбику
      if (t - s.tapAt < 0.6) {
        var kp = ease((t - s.tapAt) / 0.6), yy = BULB.y + (BOT - Math.max(0, topRow) * RP - BULB.y) * kp;
        g.fillStyle = "rgba(255,255,255," + (0.9 * (1 - kp * 0.6)).toFixed(3) + ")";
        g.beginPath(); g.arc(46, yy, 3.6, 0, 7); g.fill();
      }
      // ---- цифры ----
      var dd = digitDots(String(Math.round(T)));
      for (i = 0; i < dd.dots.length; i++) {
        var d = dd.dots[i], sg = 0, ery = DP * 0.36;
        if (hot > 0) { sg = hot * (1 + 2.2 * d.h) * (0.6 + 0.4 * Math.sin(t * 1.1 + d.h * 9)) * (d.r >= 5 ? 1.4 : 0.6); ery *= 1 + hot * 0.45 * d.h; }
        g.fillStyle = css(col); g.beginPath(); g.ellipse(d.x, d.y + sg, DP * 0.36, ery, 0, 0, 7); g.fill();
      }
      label(g, "°C", DX + dd.w + 7, DY + 18, css(col), 16);
      label(g, mood(T), DX, 140, T >= 42 ? C.red : C.fg, 13);
      label(g, "батарея", DX, 158, C.faint, 9);
      if (t - s.tapAt < 2.5) label(g, "макс " + Math.round(s.max) + "°", DX, 176, C.dim, 10);
      // ---- новые капли ----
      if (hot > 0 && !s.egg) {
        s.spawn += hot * 7 * dt;
        while (s.spawn >= 1) {
          s.spawn -= 1;
          if (Math.random() < 0.6 && dd.dots.length) {
            var src = dd.dots[(Math.random() * dd.dots.length) | 0];
            s.drips.push({ x: src.x, y: src.y + 3, vy: 0, hang: rnd(0.25, 0.5), col: col.slice(), r: rnd(1.8, 2.8), st: 0 });
          } else {
            var sx = Math.random() < 0.5 ? 30 : 62;
            s.drips.push({ x: sx + rnd(-2, 2), y: BOT - Math.max(0, topRow) * RP, vy: 0, hang: rnd(0.2, 0.4), col: col.slice(), r: rnd(1.6, 2.4), st: 0 });
          }
        }
      }
      for (i = s.drips.length - 1; i >= 0; i--) {
        var p = s.drips[i];
        if (p.hang > 0) { p.hang -= dt; p.y += 6 * dt; p.st = Math.min(1, p.st + dt * 3); }
        else { p.vy += 420 * dt; p.y += p.vy * dt; }
        var fl = FLOOR - s.h[clamp(Math.floor(p.x / 5), 0, 51)];
        if (p.y >= fl) { addBlob(s, p.x, mixA(p.col, FG, 0.1), p.r); s.drips.splice(i, 1); continue; }
        var str = p.hang > 0 ? 1 + p.st * 0.6 : 1 + clamp(p.vy / 300, 0, 1);
        g.fillStyle = css(p.col); g.beginPath(); g.ellipse(p.x, p.y, p.r / Math.sqrt(str), p.r * str, 0, 0, 7); g.fill();
        g.fillStyle = "rgba(255,255,255,0.45)"; g.beginPath(); g.arc(p.x - p.r * 0.3, p.y - p.r * 0.4, 0.7, 0, 7); g.fill();
      }
      // ---- пасхалка: иней от краёв, треск, осыпается блёстками ----
      if (s.egg) {
        var E = s.egg, el = t - E.t0, fg2 = s.frost.g;
        if (!E.shattered) {
          while (E.idx < E.segs.length && E.segs[E.idx].b <= el) {
            var sgm = E.segs[E.idx++];
            fg2.strokeStyle = "rgba(196,220,238,0.8)"; fg2.lineWidth = sgm.w; fg2.lineCap = "round";
            fg2.beginPath(); fg2.moveTo(sgm.x1, sgm.y1); fg2.lineTo(sgm.x2, sgm.y2); fg2.stroke();
            if (Math.random() < 0.12) { fg2.fillStyle = "rgba(235,245,252,0.9)"; fg2.beginPath(); fg2.arc(sgm.x2, sgm.y2, 0.9, 0, 7); fg2.fill(); }
          }
          g.fillStyle = "rgba(150,180,205," + (0.1 * ease(el / 2)).toFixed(3) + ")"; g.fillRect(0, 0, 260, 260);
          g.drawImage(s.frost.c, 0, 0, 260, 260);
          if (el >= 2.0) {
            if (!E.climax) { E.climax = true; haptic(); E.cracks = []; for (k = 0; k < 7; k++) { var a0 = k / 7 * 6.283 + rnd(-0.3, 0.3), pts = [130, 130], cx = 130, cy = 130; for (var j = 0; j < 9; j++) { a0 += rnd(-0.5, 0.5); cx += Math.cos(a0) * 18; cy += Math.sin(a0) * 18; pts.push(cx, cy); } E.cracks.push(pts); } }
            var ck = clamp((el - 2.0) / 0.12, 0, 1);
            g.strokeStyle = "rgba(255,255,255,0.95)"; g.lineWidth = 1.4;
            for (k = 0; k < E.cracks.length; k++) { var cp = E.cracks[k], nn = Math.max(2, Math.round(cp.length / 2 * ck)); g.beginPath(); g.moveTo(cp[0], cp[1]); for (j = 1; j < nn; j++) g.lineTo(cp[j * 2], cp[j * 2 + 1]); g.stroke(); }
            g.fillStyle = "rgba(255,255,255," + (0.35 * (1 - clamp((el - 2.0) / 0.35, 0, 1))).toFixed(3) + ")"; g.fillRect(0, 0, 260, 260);
          }
          if (el >= 2.35) {
            E.shattered = true;
            var step = Math.max(1, Math.floor(E.segs.length / 240));
            for (i = 0; i < E.segs.length; i += step) { var q = E.segs[i]; E.parts.push({ x: q.x2, y: q.y2, vx: rnd(-35, 35) + (q.x2 - 130) * 0.3, vy: rnd(-70, 0), z: 0, vz: Math.random() < 0.25 ? rnd(0.8, 1.6) : rnd(0, 0.3), a: rnd(0, 6.28), va: rnd(-8, 8), sz: rnd(1.6, 3.4), ph: rnd(0, 6.28), ice: 1 }); }
            for (i = 0; i < s.blobs.length; i += 2) { var b = s.blobs[i]; E.parts.push({ x: b.x, y: b.y, vx: rnd(-50, 50), vy: rnd(-140, -60), z: 0, vz: rnd(0.2, 1.0), a: rnd(0, 6.28), va: rnd(-8, 8), sz: rnd(1.6, 3), ph: rnd(0, 6.28), ice: 1 }); }
            s.frost.g.clearRect(0, 0, 260, 260);
            s.blobs = []; for (i = 0; i < 52; i++) s.h[i] = 0; s.drips = []; s.dirty = true;
          }
        } else {
          var fade = clamp(1 - (el - 3.6) / 0.9, 0, 1);
          for (i = 0; i < E.parts.length; i++) {
            var pt = E.parts[i];
            pt.vy += 230 * dt; pt.vx *= Math.exp(-0.8 * dt); pt.x += pt.vx * dt; pt.y += pt.vy * dt; pt.z += pt.vz * dt; pt.a += pt.va * dt;
            var scl = 1 + pt.z * 1.8, sz = pt.sz * scl, ca = Math.cos(pt.a), sa = Math.sin(pt.a);
            if (pt.y > 280) continue;
            var X = pt.x + (pt.x - 130) * pt.z * 0.5, Y = pt.y + (pt.y - 130) * pt.z * 0.5; // летит на зрителя
            var rh = function (ox, oy, k) { g.beginPath(); g.moveTo(X + ox + ca * sz * k, Y + oy + sa * sz * k); g.lineTo(X + ox - sa * sz * 0.5 * k, Y + oy + ca * sz * 0.5 * k); g.lineTo(X + ox - ca * sz * k, Y + oy - sa * sz * k); g.lineTo(X + ox + sa * sz * 0.5 * k, Y + oy - ca * sz * 0.5 * k); g.closePath(); g.fill(); };
            g.fillStyle = "rgba(0,0,0," + (0.45 * fade).toFixed(3) + ")"; rh(1 + pt.z * 3, 1.5 + pt.z * 4, 1);
            g.fillStyle = css(ICE, fade * 0.95); rh(0, 0, 1);
            g.fillStyle = "rgba(255,255,255," + (0.4 * fade).toFixed(3) + ")"; rh(-sz * 0.15, -sz * 0.15, 0.5);
            var tw = Math.sin(t * 18 + pt.ph);
            if (tw > 0.6) { g.fillStyle = "rgba(255,255,255," + fade.toFixed(3) + ")"; g.beginPath(); g.arc(X - sz * 0.2, Y - sz * 0.2, 0.6 + (tw - 0.6) * 2.5 * scl * 0.5, 0, 7); g.fill(); }
          }
        }
        if (el >= 4.6) { s.egg = null; s.eggCool = t + 5; }
      }
    },
  });
})();
