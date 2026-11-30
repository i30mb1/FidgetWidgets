// 06 «Металлоискатель» — стрелка компаса из точек; рядом железо — бегут волны и учащаются щелчки.
(function () {
  var G = 13, P = 16, OX = (260 - G * P) / 2, CX = 130, CY = 130, L = 5.6 * P;
  function clamp(v, a, b) { return v < a ? a : v > b ? b : v; }
  function ease(p) { p = clamp(p, 0, 1); return p * p * (3 - 2 * p); }
  function wrap(a) { while (a > Math.PI) a -= 2 * Math.PI; while (a < -Math.PI) a += 2 * Math.PI; return a; }
  function mix(a, b, k) { k = clamp(k, 0, 1); return "rgb(" + Math.round(a[0] + (b[0] - a[0]) * k) + "," + Math.round(a[1] + (b[1] - a[1]) * k) + "," + Math.round(a[2] + (b[2] - a[2]) * k) + ")"; }
  var FAINT = [58, 61, 67], FG = [241, 239, 233], DIM = [142, 140, 134], RED = [255, 59, 65];
  function rnd(a, b) { return a + Math.random() * (b - a); }

  function startEgg(s, t) { s.egg = { t0: t, climax: false, sparks: [] }; s.hold = 0; s.armed = false; }

  // слиток в перспективе: тень со сдвигом + мягкий блик + острый зайчик
  function ingot(g, sc, rot, glintK) {
    g.save(); g.translate(CX, CY); g.rotate(rot); g.scale(sc, sc);
    g.fillStyle = "rgba(0,0,0,0.55)"; g.beginPath(); g.ellipse(10, 30, 70, 14, 0, 0, 7); g.fill();
    function poly(pts, col) { g.fillStyle = col; g.beginPath(); g.moveTo(pts[0], pts[1]); for (var i = 2; i < pts.length; i += 2) g.lineTo(pts[i], pts[i + 1]); g.closePath(); g.fill(); }
    poly([-60, 20, 60, 20, 66, 12, 50, -10, -48, -10], "#6f6247");      // нижняя кромка / торец
    poly([-48, -10, 48, -10, 60, 20, -60, 20], "#9b8a62");               // передняя грань
    poly([48, -10, 40, -28, 52, -6, 66, 12, 60, 20], "#75684b");         // правый торец
    poly([-38, -28, 40, -28, 48, -10, -48, -10], "#cdb98a");             // верх
    poly([-34, -25, 36, -25, 40, -19, -40, -19], "rgba(255,250,230,0.35)"); // мягкий блик
    poly([-56, 16, 56, 16, 58, 19, -58, 19], "rgba(255,240,200,0.18)");
    g.strokeStyle = "rgba(255,255,255,0.25)"; g.lineWidth = 1; g.beginPath(); g.moveTo(-48, -10); g.lineTo(48, -10); g.stroke();
    // зайчик бежит вдоль верхней кромки
    var gx = -40 + 80 * glintK, gy = -24;
    g.fillStyle = "rgba(255,255,255,0.95)"; g.beginPath(); g.arc(gx, gy, 2.4, 0, 7); g.fill();
    g.strokeStyle = "rgba(255,255,255,0.8)"; g.lineWidth = 1.1; g.beginPath();
    g.moveTo(gx - 9, gy); g.lineTo(gx + 9, gy); g.moveTo(gx, gy - 6); g.lineTo(gx, gy + 6); g.stroke();
    g.restore();
  }

  W.push({
    id: "06",
    title: "Металлоискатель",
    size: "2x2",
    about: "В покое — компас, стрелка из точек смотрит на север. Поднеси телефон к железу: по точкам бегут волны и учащаются щелчки, как у настоящего металлоискателя. Тап — один «пинг».",
    egg: "Сильный магнит рядом полторы секунды: стрелка срывается и крутится волчком, точки стягивает в центр, вспышка — и на тебя вырастает слиток, потом всё возвращается.",
    controls: [
      { type: "range", label: "Поворот телефона, °", min: 0, max: 360, step: 1, value: 30, on: function (s, v) { s.turn = v; } },
      { type: "range", label: "Железо рядом, мкТл", min: 0, max: 300, step: 1, value: 0, on: function (s, v) { s.metal = v; } },
    ],
    init: function (s) {
      s.turn = 30; s.metal = 0; s.th = 0; s.om = 0; s.rp = 0; s.ping = -9; s.hold = 0; s.armed = true; s.egg = null; s.eggCool = -1;
      s.readT = 0; s.read = 48; s.tick = -9; s.jit = 0;
    },
    tap: function (s, x, y, t) { if (s.egg) return; s.ping = t; s.om += 5; haptic(); },
    triggerEgg: function (s, t) { if (!s.egg) startEgg(s, t); },
    frame: function (s, g, t, dt) {
      var m = s.metal, mk = clamp(m / 300, 0, 1), E = s.egg, el = E ? t - E.t0 : 0;
      // ---- пасхалка: удержание сильного поля ----
      if (!E) {
        if (m < 250) s.armed = true;
        if (m >= 250 && s.armed && t > s.eggCool) { s.hold += dt; if (s.hold >= 1.5) { startEgg(s, t); E = s.egg; el = 0; } }
        else s.hold = 0;
      }
      // ---- стрелка: пружина к северу с перелётом; железо тянет вбок и трясёт ----
      var north = -s.turn * Math.PI / 180;
      s.jit += (Math.random() - 0.5) * mk * 2.2 - s.jit * 6 * dt;
      var target = north + wrap(Math.PI / 2 - north) * 0.5 * mk * mk + s.jit * 0.35 * mk;
      if (E && el < 3.6) {
        var spin = el < 0.5 ? 26 * ease(el / 0.5) : 26 * (1 - ease((el - 2.8) / 0.8));
        s.om += (spin - s.om) * 4 * dt; s.th += s.om * dt;
      } else {
        s.om += (38 * wrap(target - s.th) - 5.5 * s.om) * dt; s.th += s.om * dt;
      }
      s.th = wrap(s.th);
      // ---- волны ----
      s.rp += dt * (0.35 + m / 70);
      var amp = clamp(m / 140, 0, 1);
      // ---- щелчки как у счётчика Гейгера ----
      var rate = m < 4 ? 0 : 0.5 + 24 * mk * mk;
      if (!E && Math.random() < rate * dt) { haptic(); s.tick = t; }
      // ---- поле точек ----
      var dx = Math.sin(s.th), dy = -Math.cos(s.th);
      var pull = 0, twist = 0, spinScale = 1;
      if (E) {
        if (el < 1.4) pull = ease((el - 0.4) / 1.0);
        else if (el < 3.4) pull = 1;
        else pull = 1 - ease((el - 3.4) / 1.0);
        twist = pull * 1.6;
        spinScale = 0.55 + 0.45 * Math.abs(Math.cos(el * 3.1)); // волчок: стрелка ложится и встаёт
      }
      var tickK = clamp(1 - (t - s.tick) / 0.09, 0, 1);
      for (var r = 0; r < G; r++) for (var c = 0; c < G; c++) {
        var x = OX + (c + 0.5) * P, y = OX + (r + 0.5) * P, px = x - CX, py = y - CY, d = Math.hypot(px, py);
        // стрелка
        var al = px * dx + py * dy, pe = Math.abs(-px * dy + py * dx) / spinScale;
        var w = 0.62 * P * (1 - 0.65 * Math.abs(al) / L);
        var n = Math.abs(al) < L * spinScale ? clamp(1 - pe / Math.max(1, w), 0, 1) : 0;
        if (E && el > 1.0 && el < 3.6) n *= clamp(1 - (el - 1.0) / 0.3, 0, 1) + (el > 3.3 ? ease((el - 3.3) / 0.3) : 0);
        // волны от центра
        var wv = 0;
        for (var k = 0; k < 3; k++) {
          var rk = ((s.rp + k / 3) % 1) * 150, fr = (s.rp + k / 3) % 1;
          wv += Math.exp(-Math.pow((d - rk) / (0.75 * P), 2)) * (1 - fr);
        }
        wv *= amp;
        if (t - s.ping < 1.2) { var kp = (t - s.ping) / 1.2, rr = 160 * ease(kp); wv += Math.exp(-Math.pow((d - rr) / (0.8 * P), 2)) * (1 - kp) * 0.9; }
        wv = clamp(wv, 0, 1);
        // притяжение к центру (пасхалка)
        if (pull > 0) {
          var a0 = Math.atan2(py, px) + twist * (1 - d / 150), dd = d * (1 - 0.93 * pull);
          x = CX + Math.cos(a0) * dd; y = CY + Math.sin(a0) * dd;
        }
        var col, rad;
        if (n > 0.02) {
          var base = al > 0 ? RED : DIM;
          col = mix(FAINT, base, n); rad = (0.2 + 0.15 * n) * P + wv * 1.5;
          if (d < 0.5 * P) { col = mix(FAINT, FG, 0.85); rad = 0.32 * P; }
        } else {
          col = mix(FAINT, FG, wv * 0.9); rad = 0.13 * P + wv * 0.18 * P;
        }
        if (d < 0.5 * P && tickK > 0) { col = mix(FAINT, FG, 1); rad += tickK * 2; }
        g.fillStyle = col; g.beginPath(); g.arc(x, y, rad, 0, 7); g.fill();
      }
      // ---- слиток ----
      if (E) {
        if (el >= 1.4 && !E.climax) {
          E.climax = true; haptic();
          for (var i = 0; i < 46; i++) { var a = rnd(0, 6.28), sp = rnd(60, 220); E.sparks.push({ x: CX, y: CY, vx: Math.cos(a) * sp, vy: Math.sin(a) * sp, z: rnd(0, 1) }); }
        }
        if (el >= 1.4 && el < 1.8) {
          var fk = (el - 1.4) / 0.4;
          g.fillStyle = "rgba(255,255,255," + (0.5 * (1 - fk)).toFixed(3) + ")"; g.fillRect(0, 0, 260, 260);
          g.strokeStyle = "rgba(241,239,233," + (0.8 * (1 - fk)).toFixed(3) + ")"; g.lineWidth = 3 * (1 - fk) + 0.5;
          g.beginPath(); g.arc(CX, CY, 10 + 150 * ease(fk), 0, 7); g.stroke();
        }
        for (i = E.sparks.length - 1; i >= 0; i--) {
          var p = E.sparks[i]; p.vx *= Math.exp(-2 * dt); p.vy = p.vy * Math.exp(-2 * dt) + 60 * dt; p.x += p.vx * dt; p.y += p.vy * dt; p.z += dt * 0.8;
          var sa = clamp(1 - (el - 1.4) / 1.4, 0, 1); if (sa <= 0) { E.sparks.splice(i, 1); continue; }
          g.fillStyle = "rgba(225,205,150," + sa.toFixed(3) + ")"; g.beginPath(); g.arc(p.x, p.y, 1 + p.z * 2.2, 0, 7); g.fill();
        }
        if (el >= 1.45 && el < 3.9) {
          var ge = el - 1.45, sc;
          if (el < 3.2) sc = 1.25 - 1.25 * Math.exp(-ge * 4) * Math.cos(ge * 9); // растёт на зрителя, желе-перелёт
          else sc = 1.25 * (1 - ease((el - 3.2) / 0.7));
          ingot(g, Math.max(0.001, sc), Math.sin(ge * 2.2) * 0.12 * Math.exp(-ge * 0.6), clamp((ge - 0.4) / 1.2, 0, 1));
        }
        if (el >= 4.5) { s.egg = null; s.eggCool = t + 5; s.om = 0; }
      }
      // ---- показания, мкТл ----
      s.readT -= dt;
      if (s.readT <= 0) { s.readT = 0.25; s.read = Math.round(48 + m + rnd(-1.5, 1.5) * (1 + mk * 6)); }
      var txt = String(clamp(s.read, 0, 999));
      var wpx = txt.length * 12 - 2;
      dotDigits(g, txt, 246 - 22 - wpx, 238, 2, m > 4 ? C.fg : C.dim);
      label(g, "мкТл", 246, 251, C.faint, 8, "right");
      if (s.hold > 0 && !E) { g.strokeStyle = C.red; g.lineWidth = 1.5; g.beginPath(); g.arc(CX, CY, 0.55 * P, -Math.PI / 2, -Math.PI / 2 + s.hold / 1.5 * 6.283); g.stroke(); }
    },
  });
})();
