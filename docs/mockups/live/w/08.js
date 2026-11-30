// 08 «МКС над тобой» — sky dome, predicted pass arc, station dot on its (simulated) orbit.
(function () {
  var D2R = Math.PI / 180;
  var SUN = "255,236,204";               // warm-white sunlight on the station
  var GOLD = "#c9a24a", GOLD_D = "#7d6326", GOLD_L = "#f3d98c", METAL = "#9a9890";
  var CX = 170, CY = 188, RX = 150, RY = 158, ST = 0.26, CT = Math.cos(0.26), SN = Math.sin(0.26);
  var DAY = 86400, ORBIT = 5560;
  var DIRS = ["севера", "северо-востока", "востока", "юго-востока", "юга", "юго-запада", "запада", "северо-запада"];
  var DIRS2 = ["север", "северо-восток", "восток", "юго-восток", "юг", "юго-запад", "запад", "северо-запад"];
  var WEEK = ["вс", "пн", "вт", "ср", "чт", "пт", "сб"];
  var WEEKF = ["воскресенье", "понедельник", "вторник", "среду", "четверг", "пятницу", "субботу"];
  var TODAY = 0; // weekday of day 0 = воскресенье (29.11)

  function clamp(v, a, b) { return v < a ? a : v > b ? b : v; }
  function eo(u) { u = clamp(u, 0, 1); return 1 - Math.pow(1 - u, 3); }
  function eio(u) { u = clamp(u, 0, 1); return u < 0.5 ? 4 * u * u * u : 1 - Math.pow(-2 * u + 2, 3) / 2; }
  function back(u) { u = clamp(u, 0, 1); var c = 1.9; return 1 + (c + 1) * Math.pow(u - 1, 3) + c * Math.pow(u - 1, 2); }
  function mins(n) { var m = n % 10; return n + (m === 1 && n !== 11 ? " минута" : m >= 2 && m <= 4 && (n < 12 || n > 14) ? " минуты" : " минут"); }
  function dirIdx(az) { return Math.round(((az % 360) + 360) % 360 / 45) % 8; }
  function hhmm(sec) { sec = ((sec % DAY) + DAY) % DAY; var h = Math.floor(sec / 3600), m = Math.floor(sec % 3600 / 60); return (h < 10 ? "0" : "") + h + ":" + (m < 10 ? "0" : "") + m; }

  // (alt, az) in degrees → screen point on the oblique half-dome (viewer faces north, slightly from above)
  function proj(alt, az) {
    var a = alt * D2R, z = az * D2R, ca = Math.cos(a);
    var E = ca * Math.sin(z), N = ca * Math.cos(z), U = Math.sin(a);
    return { x: CX + RX * E, y: CY - RY * (U * CT + N * SN), n: N };
  }

  function makePasses(noPass) {
    if (noPass) return [
      { day: 4, t: 19 * 3600 + 42 * 60, dur: 300, max: 71, az0: 255, az1: 95, shadow: 0.9 },
      { day: 5, t: 18 * 3600 + 55 * 60, dur: 210, max: 38, az0: 235, az1: 140, shadow: 1 },
    ];
    return [
      { day: 0, t: 21 * 3600 + 14 * 60, dur: 240, max: 62, az0: 300, az1: 100, shadow: 0.86 },
      { day: 1, t: 20 * 3600 + 27 * 60, dur: 180, max: 34, az0: 262, az1: 150, shadow: 1 },
      { day: 2, t: 21 * 3600 + 2 * 60, dur: 330, max: 78, az0: 290, az1: 115, shadow: 0.8 },
    ];
  }
  function passAbs(p) { return p.day * DAY + p.t; }
  function passPos(p, u) { // u 0..1 across the visible pass
    var az = p.az0 + (p.az1 - p.az0 + (p.az1 < p.az0 ? 360 : 0)) * u;
    var alt = 9 + (p.max - 9) * Math.sin(Math.PI * u);
    return proj(alt, az);
  }
  function nextPass(s) {
    for (var i = 0; i < s.passes.length; i++) if (passAbs(s.passes[i]) + s.passes[i].dur > s.sim) return s.passes[i];
    return s.passes[s.passes.length - 1];
  }

  // ---------- ISS drawn schematically for the egg ----------
  function drawISS(g, x, y, k, roll, yaw, wave, t) {
    g.save(); g.translate(x, y); g.rotate(roll);
    var L = 470 * k, ph = 150 * k, pw = 34 * k, cy = Math.cos(yaw);
    function part(dx, dy, shadow) {
      // truss
      g.strokeStyle = shadow ? "rgba(0,0,0,0.45)" : METAL; g.lineWidth = Math.max(1, 5 * k);
      g.beginPath(); g.moveTo(-L / 2 * cy + dx, dy); g.lineTo(L / 2 * cy + dx, dy); g.stroke();
      // 8 wings: 2 columns at each end, one up + one down
      var cols = [-0.46, -0.33, 0.33, 0.46];
      for (var c = 0; c < 4; c++) for (var s = -1; s <= 1; s += 2) {
        var i = c * 2 + (s + 1) / 2;
        var fl = Math.cos(wave * Math.sin(t * 5.2 + i * 0.9));      // panel tilt about the truss → height
        var h = ph * (0.35 + 0.65 * Math.abs(fl)), px = cols[c] * L * cy - pw * cy / 2 + dx;
        var py = s < 0 ? dy - 5 * k - h : dy + 5 * k;
        if (shadow) { g.fillStyle = "rgba(0,0,0,0.42)"; g.fillRect(px, py, pw * cy, h); continue; }
        g.fillStyle = fl > 0 ? GOLD : GOLD_D; g.fillRect(px, py, pw * cy, h);
        g.strokeStyle = "rgba(40,28,8,0.55)"; g.lineWidth = Math.max(0.5, 1.1 * k);
        for (var r = 1; r < 6; r++) { var ly = py + h * r / 6; g.beginPath(); g.moveTo(px, ly); g.lineTo(px + pw * cy, ly); g.stroke(); }
        g.beginPath(); g.moveTo(px + pw * cy / 2, py); g.lineTo(px + pw * cy / 2, py + h); g.stroke();
        // soft highlight band that slides with the tilt
        var hy = py + h * (0.25 + 0.3 * (0.5 + 0.5 * Math.sin(t * 5.2 + i * 0.9)));
        g.fillStyle = "rgba(243,217,140,0.35)"; g.fillRect(px, hy, pw * cy, h * 0.18);
        // sharp glint
        g.fillStyle = "rgba(255,255,255,0.9)"; g.beginPath(); g.arc(px + pw * cy * 0.3, hy + h * 0.05, Math.max(0.8, 2.2 * k), 0, Math.PI * 2); g.fill();
      }
      // pressurised modules in the middle
      if (shadow) { g.fillStyle = "rgba(0,0,0,0.42)"; g.fillRect(-60 * k * cy + dx, dy - 10 * k, 120 * k * cy, 20 * k); return; }
      g.fillStyle = METAL; g.fillRect(-60 * k * cy + dx, dy - 9 * k, 120 * k * cy, 18 * k);
      g.fillRect(-10 * k * cy + dx, dy - 34 * k, 20 * k * cy, 68 * k);
      g.fillStyle = "rgba(255,255,255,0.35)"; g.fillRect(-60 * k * cy + dx, dy - 8 * k, 120 * k * cy, 4 * k);
      g.fillStyle = "#fff"; g.beginPath(); g.arc(-38 * k * cy + dx, dy - 6 * k, Math.max(0.8, 2 * k), 0, Math.PI * 2); g.fill();
    }
    part(7 * k, 9 * k, true);
    part(0, 0, false);
    g.restore();
  }

  W.push({
    id: "08", title: "МКС над тобой", size: "4x2",
    about: "Купол неба и точка станции на её орбите: когда пролёт видно, виджет светлеет — выйди и посмотри. Касание — что сейчас со станцией.",
    egg: "Коснись в ту минуту, когда станция в самой высокой точке пролёта, — она разворачивается к тебе, раскрывает солнечные панели на весь виджет, машет ими и улетает обратно, оставляя светящийся след.",
    controls: [
      { type: "button", label: "Перемотать к пролёту", on: function (s) {
        var p = nextPass(s), to = passAbs(p) - 30; if (to < s.sim) return;
        s.warp = { from: s.sim, to: to, t0: s.now };
      } },
      { type: "button", label: "Нет пролётов неделю", on: function (s) {
        s.noPass = !s.noPass; s.passes = makePasses(s.noPass); s.warp = null; s.trail = [];
        s.sim = 20 * 3600 + 58 * 60; s.flash = s.now;
      } },
      { type: "range", label: "Скорость времени", min: 1, max: 600, step: 1, value: 30, on: function (s, v) { s.speed = v; } },
    ],
    init: function (s) {
      s.sim = 20 * 3600 + 58 * 60; s.speed = 30; s.noPass = false; s.passes = makePasses(false);
      s.lit = 0; s.litV = 0; s.trail = []; s.egg = null; s.eggEnd = -99; s.now = 0; s.flash = -9; s.tapMsg = null;
      s.eggTrail = [];
      s.grid = [];
      for (var alt = 0; alt <= 60; alt += 30) for (var az = 0; az < 360; az += alt === 0 ? 5 : 7.5) s.grid.push(proj(alt, az));
      for (var m = 0; m < 360; m += 30) for (var a2 = 6; a2 < 90; a2 += 6) s.grid.push(proj(a2, m));
      s.grid.push(proj(90, 0));
    },
    frame: function (s, g, t, dt) {
      s.now = t;
      // ----- time -----
      if (s.warp) {
        var u = (t - s.warp.t0) / 1.6;
        s.sim = s.warp.from + (s.warp.to - s.warp.from) * eio(u);
        if (u >= 1) s.warp = null;
      } else if (!s.egg) s.sim += dt * (s.inPass ? Math.min(s.speed, 8) : s.speed);
      if (s.sim > 3 * DAY) s.sim -= 3 * DAY;
      var p = nextPass(s), pa = passAbs(p), into = s.sim - pa, u = into / p.dur;
      var inPass = u >= 0 && u <= 1, visible = inPass && u < p.shadow;
      s.inPass = inPass;
      // card brightness spring
      var target = visible ? 1 : inPass ? 0.35 : 0;
      s.litV += (target - s.lit) * 30 * dt; s.litV *= Math.exp(-9 * dt); s.lit += s.litV * dt;
      if (s.lit > 0.002) { g.fillStyle = "rgba(" + SUN + "," + (0.05 * clamp(s.lit, 0, 1.2)) + ")"; g.fillRect(0, 0, 540, 260); }

      // ----- dome -----
      for (var i = 0; i < s.grid.length; i++) {
        var q = s.grid[i];
        g.fillStyle = q.n < -0.2 ? "rgba(58,61,67,0.45)" : C.faint;
        g.beginPath(); g.arc(q.x, q.y, 1.05, 0, Math.PI * 2); g.fill();
      }
      // horizon line (front half solid, thin)
      g.strokeStyle = C.line; g.lineWidth = 1; g.beginPath();
      for (var az2 = 90; az2 <= 270; az2 += 5) { var h = proj(0, az2); az2 === 90 ? g.moveTo(h.x, h.y) : g.lineTo(h.x, h.y); }
      g.stroke();
      var cl = [["С", 0], ["В", 90], ["Ю", 180], ["З", 270]];
      for (var c = 0; c < 4; c++) { var hp = proj(0, cl[c][1]); label(g, cl[c][0], hp.x + (cl[c][1] === 90 ? 8 : cl[c][1] === 270 ? -8 : 0), hp.y + (cl[c][1] === 0 ? -5 : 13), C.dim, 10, "center"); }

      // predicted pass: dotted arc, part in Earth's shadow fainter
      for (var k = 0; k <= 46; k++) {
        var uu = k / 46, pp = passPos(p, uu), sh = uu > p.shadow;
        g.fillStyle = sh ? "rgba(58,61,67,0.6)" : (inPass ? "rgba(" + SUN + ",0.45)" : "rgba(142,140,134,0.55)");
        g.beginPath(); g.arc(pp.x, pp.y, sh ? 1 : 1.5, 0, Math.PI * 2); g.fill();
      }
      var st = passPos(p, 0), en = passPos(p, p.shadow);
      g.strokeStyle = C.dim; g.lineWidth = 1; g.beginPath(); g.moveTo(st.x - 3, st.y); g.lineTo(st.x + 3, st.y); g.moveTo(st.x, st.y - 3); g.lineTo(st.x, st.y + 3); g.stroke();
      g.strokeStyle = C.faint; g.beginPath(); g.arc(en.x, en.y, 3, 0, Math.PI * 2); g.stroke();

      // ----- station on the dome -----
      var sp = null;
      if (inPass) {
        sp = passPos(p, u);
        var fade = visible ? clamp(u / 0.04, 0, 1) : clamp(1 - (u - p.shadow) / 0.035, 0, 1); // dims into Earth's shadow
        if (!s.lastU || Math.abs(u - s.lastU) > 0.002) { s.trail.push({ x: sp.x, y: sp.y }); if (s.trail.length > 14) s.trail.shift(); s.lastU = u; }
        for (var tr = 0; tr < s.trail.length; tr++) {
          var a = (tr + 1) / s.trail.length * 0.35 * fade;
          g.fillStyle = "rgba(" + SUN + "," + a + ")"; g.beginPath(); g.arc(s.trail[tr].x, s.trail[tr].y, 1.2 + tr * 0.08, 0, Math.PI * 2); g.fill();
        }
        if (fade > 0.01 && !s.egg) {
          g.fillStyle = "rgba(" + SUN + "," + 0.12 * fade + ")"; g.beginPath(); g.arc(sp.x, sp.y, 11, 0, Math.PI * 2); g.fill();
          g.fillStyle = "rgba(" + SUN + "," + 0.25 * fade + ")"; g.beginPath(); g.arc(sp.x, sp.y, 6, 0, Math.PI * 2); g.fill();
          g.fillStyle = "rgba(255,250,240," + fade + ")"; g.beginPath(); g.arc(sp.x, sp.y, 3.1, 0, Math.PI * 2); g.fill();
        }
      } else { s.trail.length = 0; s.lastU = 0; }
      s.sp = sp; s.u = u; s.p = p;

      // ----- right panel -----
      var X = 352;
      var dayTxt = p.day === 0 ? "сегодня" : p.day === 1 ? "завтра" : "в " + WEEKF[(TODAY + p.day) % 7];
      if (visible) {
        label(g, "видно сейчас", X, 40, "rgba(" + SUN + ",0.95)", 11);
        var left = Math.max(0, Math.ceil(p.dur * p.shadow - into));
        dotDigits(g, Math.floor(left / 60) + ":" + (left % 60 < 10 ? "0" : "") + (left % 60), X, 52, 3, "rgb(" + SUN + ")");
        var spAz = p.az0 + (p.az1 - p.az0 + (p.az1 < p.az0 ? 360 : 0)) * u;
        label(g, "смотри на " + DIRS2[dirIdx(spAz)], X, 100, C.fg, 11);
        label(g, "— сейчас", X, 115, C.fg, 11);
        label(g, "яркая ровная точка,", X, 140, C.dim, 10); label(g, "не мигает", X, 154, C.dim, 10);
      } else if (inPass) {
        label(g, "ушла в тень Земли", X, 40, C.dim, 11);
        dotDigits(g, hhmm(p.t), X, 52, 3, C.dim);
        label(g, "погасла посреди неба —", X, 100, C.dim, 10); label(g, "так и бывает", X, 114, C.dim, 10);
      } else if (s.noPass) {
        label(g, "на этой неделе не видно", X, 40, C.dim, 10);
        label(g, "следующий видимый —", X, 58, C.dim, 10);
        dotDigits(g, hhmm(p.t), X, 68, 3, C.fg);
        label(g, dayTxt, X, 108, C.fg, 11);
        label(g, "с " + DIRS[dirIdx(p.az0)], X, 124, C.dim, 10);
        label(g, mins(Math.round(p.dur * p.shadow / 60)) + " · выс. " + p.max + "°", X, 138, C.dim, 10);
      } else {
        label(g, "видно " + dayTxt + " в", X, 40, C.dim, 11);
        dotDigits(g, hhmm(p.t), X, 52, 3, C.fg);
        label(g, "с " + DIRS[dirIdx(p.az0)] + ",", X, 100, C.fg, 11);
        label(g, mins(Math.round(p.dur / 60)) + " · выс. " + p.max + "°", X, 116, C.dim, 10);
        var wait = pa - s.sim, wt = wait > 5400 ? "через " + Math.round(wait / 3600) + " ч" : "через " + Math.max(1, Math.ceil(wait / 60)) + " мин";
        label(g, wt, X, 140, C.dim, 10);
      }
      // clock of the simulated now
      label(g, "сейчас " + hhmm(s.sim) + (s.speed > 1 && !inPass ? "  ×" + Math.round(s.speed) : ""), X, 178, C.faint, 10);

      // mini ground track: the station always moves, even when it's not visible
      var gx0 = X, gx1 = 526, gy = 214, gw = gx1 - gx0;
      for (var d = 0; d <= 46; d++) {
        var fx = d / 46, yy = gy - 12 * Math.sin(fx * Math.PI * 2 * 1.5);
        g.fillStyle = C.faint; g.beginPath(); g.arc(gx0 + fx * gw, yy, 0.9, 0, Math.PI * 2); g.fill();
      }
      var youX = gx0 + gw * 0.62, youY = gy - 12 * Math.sin(0.62 * Math.PI * 3);
      g.strokeStyle = C.dim; g.lineWidth = 1; g.beginPath(); g.arc(youX, youY, 4, 0, Math.PI * 2); g.stroke();
      var phase = (((s.sim - pa - p.dur / 2) / ORBIT) % 1 + 1) % 1;
      var ox = 0.62 + phase; ox -= Math.floor(ox);
      var oy = gy - 12 * Math.sin(ox * Math.PI * 3);
      g.fillStyle = visible ? "rgb(" + SUN + ")" : C.fg; g.beginPath(); g.arc(gx0 + ox * gw, oy, 2.2, 0, Math.PI * 2); g.fill();
      label(g, "орбита · 92 мин", gx0, 244, C.faint, 9);
      label(g, "ты", youX, youY + 15, C.faint, 9, "center");

      // tap message
      if (s.tapMsg && t - s.tapMsg.t < 2.2) {
        var al = clamp(Math.min((t - s.tapMsg.t) / 0.15, (2.2 - (t - s.tapMsg.t)) / 0.4), 0, 1);
        g.globalAlpha = al; g.fillStyle = C.seat; g.beginPath(); g.roundRect ? g.roundRect(18, 16, 250, 22, 8) : g.rect(18, 16, 250, 22); g.fill();
        label(g, s.tapMsg.txt, 28, 31, C.fg, 10); g.globalAlpha = 1;
      }
      if (t - s.flash < 0.4) { g.fillStyle = "rgba(241,239,233," + 0.08 * (1 - (t - s.flash) / 0.4) + ")"; g.fillRect(0, 0, 540, 260); }

      // ----- egg -----
      if (s.egg) {
        var e = t - s.egg.t0, o = s.egg.ox, oyy = s.egg.oy, tx = 270, ty = 130;
        var k2, x2, y2, roll, yaw, wave = 0;
        if (e < 1.1) { var a1 = back(e / 1.1); k2 = 0.02 + 0.98 * a1; x2 = o + (tx - o) * eo(e / 1.1); y2 = oyy + (ty - oyy) * eo(e / 1.1); roll = (1 - eo(e / 1.1)) * 1.6; yaw = (1 - eo(e / 1.1)) * 1.35; }
        else if (e < 3.2) {
          if (!s.egg.hit) { s.egg.hit = true; haptic(); }
          var j = Math.exp(-(e - 1.1) * 3) * Math.sin((e - 1.1) * 18);
          k2 = 1 + 0.05 * j; x2 = tx; y2 = ty + 4 * Math.sin((e - 1.1) * 3); roll = 0.05 * Math.sin((e - 1.1) * 2.4); yaw = 0; wave = 0.9 * clamp((e - 1.1) / 0.4, 0, 1);
        } else {
          var b = eio((e - 3.2) / 1.3); k2 = 1 - b * 0.985; x2 = tx + (o - tx) * b + Math.sin(b * Math.PI) * 60; y2 = ty + (oyy - ty) * b - Math.sin(b * Math.PI) * 40; roll = -b * 1.2; yaw = b * 1.2; wave = 0.9 * (1 - b);
          s.eggTrail.push({ x: x2, y: y2, t: t });
        }
        // glowing trail
        for (var n = 0; n < s.eggTrail.length; n++) {
          var ag = 1 - (t - s.eggTrail[n].t) / 1.6; if (ag <= 0) continue;
          g.fillStyle = "rgba(" + SUN + "," + 0.35 * ag + ")"; g.beginPath(); g.arc(s.eggTrail[n].x, s.eggTrail[n].y, 2.5 + 3 * ag, 0, Math.PI * 2); g.fill();
        }
        if (e < 1.1) { g.fillStyle = "rgba(" + SUN + "," + 0.25 * (1 - e / 1.1) + ")"; g.beginPath(); g.arc(x2, y2, 30 * k2 + 8, 0, Math.PI * 2); g.fill(); }
        if (e >= 1.1 && e < 1.4) { g.fillStyle = "rgba(255,250,240," + 0.22 * (1 - (e - 1.1) / 0.3) + ")"; g.fillRect(0, 0, 540, 260); }
        drawISS(g, x2, y2, k2, roll, yaw, wave, t);
        if (e > 4.5) { s.egg = null; s.eggEnd = t; }
      } else if (s.eggTrail.length) {
        for (var n2 = 0; n2 < s.eggTrail.length; n2++) {
          var ag2 = 1 - (t - s.eggTrail[n2].t) / 1.6; if (ag2 <= 0) continue;
          g.fillStyle = "rgba(" + SUN + "," + 0.35 * ag2 + ")"; g.beginPath(); g.arc(s.eggTrail[n2].x, s.eggTrail[n2].y, 2.5 + 3 * ag2, 0, Math.PI * 2); g.fill();
        }
        if (t - s.eggTrail[s.eggTrail.length - 1].t > 1.6) s.eggTrail = [];
      }
    },
    tap: function (s, x, y, t) {
      if (s.egg) return;
      var p = s.p; if (!p) return;
      var u = s.u, peak = Math.abs(u - 0.5) * p.dur <= 30 && u < p.shadow;  // the minute around the highest point
      if (s.sp && peak && t - s.eggEnd > 5) { this.triggerEgg(s, t); return; }
      haptic(); s.flash = t;
      var txt;
      if (s.sp && u < p.shadow) txt = "освещена Солнцем, а у тебя уже темно";
      else if (s.sp) txt = "в тени Земли — не видно";
      else if (s.noPass) txt = "летает, но пролёты днём — не видно";
      else txt = "сейчас за горизонтом · 7,7 км/с";
      s.tapMsg = { txt: txt, t: t };
    },
    triggerEgg: function (s, t) {
      if (s.egg) return;
      var o = s.sp || proj(70, 20);
      s.egg = { t0: t, ox: o.x, oy: o.y, hit: false }; s.eggTrail = []; s.tapMsg = null;
    },
  });
})();
