// 04 «Плёнка на двоих» — одна пупырчатая плёнка на два телефона: твои лопнутые белые, друга — красные.
(function () {
  function rgb(h) { return [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)]; }
  var FG = rgb(C.fg), RED = rgb(C.red), SEAT = rgb(C.seat), PAPD = rgb("#4a4945"), PAPL = rgb("#e9e6df");
  function lerp3(a, b, k) { return [a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k]; }
  function css(c, a) { return "rgba(" + (c[0] | 0) + "," + (c[1] | 0) + "," + (c[2] | 0) + "," + (a == null ? 1 : a) + ")"; }
  function cl(v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
  function ease(k) { k = cl(k); return k < 0.5 ? 4 * k * k * k : 1 - Math.pow(-2 * k + 2, 3) / 2; }
  function rnd(a, b) { return a + Math.random() * (b - a); }

  var COLS = 12, ROWS = 5, X0 = 20, X1 = 520, Y0 = 50, Y1 = 242;
  var PX = (X1 - X0) / COLS, PY = (Y1 - Y0) / ROWS, BR = 15, SCX = 270, SCY = (Y0 + Y1) / 2;
  var FOC = 700;

  function fresh(s, t) {
    s.b = [];
    for (var r = 0; r < ROWS; r++) for (var c = 0; c < COLS; c++) {
      var x = X0 + PX * (c + 0.5), y = Y0 + PY * (r + 0.5);
      s.b.push({ x: x, y: y, by: 0, at: -9, inf: t == null ? -9 : t + Math.hypot(x - SCX, y - SCY) * 0.0016, wob: -9 });
    }
    s.order = []; // who popped, in pop order (top progress dots)
  }
  function count(s, who) { var n = 0; for (var i = 0; i < s.b.length; i++) if (s.b[i].by === who) n++; return n; }
  function pop(s, i, who, t) {
    var b = s.b[i]; if (b.by) return;
    b.by = who; b.at = t; s.order.push(who);
    for (var k = 0; k < 7; k++) {
      var a = rnd(0, 6.28), v = rnd(50, 120);
      s.parts.push({ x: b.x, y: b.y, vx: Math.cos(a) * v, vy: Math.sin(a) * v - 20, life: rnd(0.3, 0.5), age: 0, red: who === 2 });
    }
    if (count(s, 0) === 0 && !s.egg) s.eggPending = t + 0.7;
  }

  // ---- paper plane: two keel quads + two wing quads, folded from the flat sheet ----
  // flat: local sheet coords (z = 0); fold: plane coords. y is down on screen, keel hangs down.
  var V = {
    c0: { f: [250, 0], p: [130, 6, 0], s: "k" },  c1: { f: [-250, 0], p: [-130, 30, 0], s: "k" },
    u0: { f: [250, -30], p: [128, 0, -2], s: "k" }, u1: { f: [-250, -30], p: [-130, 0, -5], s: "k" },
    w0: { f: [250, -96], p: [100, -3, -12], s: "w" }, w1: { f: [-250, -96], p: [-130, -10, -96], s: "w" },
    l0: { f: [250, 30], p: [128, 0, 2], s: "k" },  l1: { f: [-250, 30], p: [-130, 0, 5], s: "k" },
    m0: { f: [250, 96], p: [100, -3, 12], s: "w" },  m1: { f: [-250, 96], p: [-130, -10, 96], s: "w" },
  };
  var POLYS = [["c0", "c1", "u1", "u0"], ["u0", "u1", "w1", "w0"], ["c0", "c1", "l1", "l0"], ["l0", "l1", "m1", "m0"]];

  // pose of the sheet/plane at egg time u
  function pose(u) {
    var P = { ek: 0, ew: 0, ry: 0, rx: 0, rz: 0, tx: 0, ty: 0, tz: 0, red: 0, show: true, sheetA: 1 };
    var RX = 0.42, RY = -0.62;
    if (u < 2.1) {
      P.ek = ease((u - 0.2) / 0.9); P.ew = ease((u - 0.55) / 1.1); P.sheetA = cl(u / 0.35);
      var e = Math.max(P.ek, P.ew); P.rx = RX * e; P.ry = RY * e;
      var h = cl((u - 1.6) / 0.5); P.ty = -Math.sin(h * Math.PI) * 10; P.rz = Math.sin(h * Math.PI * 2) * 0.05;
    } else if (u < 3.25) { // takes off at the viewer, then swoops away to the right — «к другу»
      var k = (u - 2.1) / 1.15, kk = k * k;
      P.ek = P.ew = 1; P.rx = RX - 0.35 * k; P.ry = RY + 2.3 * ease(k * 1.1); P.rz = -0.5 * k;
      P.tz = -480 * Math.sin(Math.min(1, k * 1.3) * Math.PI / 2) + 900 * kk * kk;
      P.tx = 40 * k + 900 * kk * k; P.ty = -40 * k - 260 * kk;
    } else if (u < 3.6) { P.show = false; }
    else if (u < 4.5) { // the friend's plane arrives from the depth
      var a = (u - 3.6) / 0.9, ea = 1 - Math.pow(1 - a, 3);
      P.ek = P.ew = 1; P.red = 1;
      P.tz = 2600 * (1 - ea); P.ty = -60 * (1 - ea) + Math.sin(a * Math.PI) * -20; P.tx = -80 * (1 - ea);
      P.rx = RX; P.ry = RY + (1 - ea) * 2.2 + Math.sin(a * Math.PI * 2) * 0.06 * (1 - a); P.rz = 0.3 * (1 - ea);
    } else { // unfolds into a fresh sheet
      var b = (u - 4.5) / 1.0;
      P.ew = 1 - ease(b / 0.8); P.ek = 1 - ease((b - 0.25) / 0.75); P.red = 1 - cl(b);
      var e2 = Math.max(P.ek, P.ew); P.rx = RX * e2; P.ry = RY * e2;
      P.sheetA = 1 - cl((u - 5.5) / 0.35);
    }
    return P;
  }
  function project(P, v) {
    var e = v.s === "k" ? P.ek : P.ew;
    var x = v.f[0] + (v.p[0] - v.f[0]) * e, y = v.f[1] + (v.p[1] - v.f[1]) * e, z = v.p[2] * e;
    if (v.s === "w") z += -Math.sin(e * Math.PI) * 60 * (v.f[0] < 0 ? 1 : 0.5); // wings lift toward the viewer while folding
    // rotate: Rz, Ry, Rx
    var c = Math.cos(P.rz), sn = Math.sin(P.rz), x1 = x * c - y * sn, y1 = x * sn + y * c;
    c = Math.cos(P.ry); sn = Math.sin(P.ry); var x2 = x1 * c + z * sn, z2 = -x1 * sn + z * c;
    c = Math.cos(P.rx); sn = Math.sin(P.rx); var y3 = y1 * c - z2 * sn, z3 = y1 * sn + z2 * c;
    var X = x2 + P.tx, Y = y3 + P.ty, Z = z3 + P.tz, d = FOC + Z;
    var k = FOC / Math.max(30, d);
    return { x: SCX + X * k, y: SCY + Y * k, X: X, Y: Y, Z: Z, d: d, k: k };
  }
  function drawPlane(g, P, s, u, dt) {
    if (!P.show) return;
    var pts = {}; for (var key in V) pts[key] = project(P, V[key]);
    var polys = [], minD = 1e9, fold = Math.max(P.ek, P.ew);
    for (var i = 0; i < POLYS.length; i++) {
      var q = POLYS[i].map(function (n) { return pts[n]; }), z = 0, bad = false;
      for (var j = 0; j < 4; j++) { z += q[j].Z; if (q[j].d < 40) bad = true; minD = Math.min(minD, q[j].d); }
      if (bad) continue;
      var ax = q[1].X - q[0].X, ay = q[1].Y - q[0].Y, az = q[1].Z - q[0].Z, bx = q[3].X - q[0].X, by = q[3].Y - q[0].Y, bz = q[3].Z - q[0].Z;
      var nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, nl = Math.hypot(nx, ny, nz) || 1;
      var l = Math.abs((nx * -0.35 + ny * -0.6 + nz * -0.72) / nl);
      polys.push({ q: q, z: z / 4, l: l });
    }
    polys.sort(function (a, b) { return b.z - a.z; });
    var paperK = cl(fold * 1.6), sc = pts.c0.k;
    g.save(); g.globalAlpha = P.sheetA;
    // offset shadow
    g.fillStyle = "rgba(0,0,0," + (0.25 + 0.3 * paperK) + ")";
    var off = 6 + 10 * paperK;
    polys.forEach(function (p) {
      g.beginPath(); p.q.forEach(function (v, j) { j ? g.lineTo(v.x + off * sc, v.y + off * 1.3 * sc) : g.moveTo(v.x + off * sc, v.y + off * 1.3 * sc); }); g.closePath(); g.fill();
    });
    polys.forEach(function (p) {
      var col = lerp3(SEAT, lerp3(PAPD, PAPL, 0.15 + 0.85 * p.l), paperK);
      if (P.red) col = lerp3(col, RED, 0.22 * P.red);
      g.fillStyle = css(col); g.strokeStyle = P.red ? css(RED, 0.7 * P.red + 0.1) : css(FG, 0.12 + 0.25 * paperK); g.lineWidth = 1;
      g.lineJoin = "round";
      g.beginPath(); p.q.forEach(function (v, j) { j ? g.lineTo(v.x, v.y) : g.moveTo(v.x, v.y); }); g.closePath(); g.fill(); g.stroke();
      // soft highlight on the lit faces
      if (paperK > 0.5 && p.l > 0.6) {
        var cx = 0, cy = 0; p.q.forEach(function (v) { cx += v.x / 4; cy += v.y / 4; });
        g.fillStyle = "rgba(255,255,255," + (0.12 * (p.l - 0.6) / 0.4) + ")";
        g.beginPath(); p.q.forEach(function (v, j) { var x = cx + (v.x - cx) * 0.55, y = cy + (v.y - cy) * 0.55 - 2; j ? g.lineTo(x, y) : g.moveTo(x, y); }); g.closePath(); g.fill();
      }
    });
    // sharp glint at the nose
    if (paperK > 0.6) {
      var n = pts.u0, gr = Math.max(1.2, 2.4 * n.k);
      g.fillStyle = "rgba(255,255,255,0.95)"; g.beginPath(); g.arc(n.x, n.y, gr, 0, 6.283); g.fill();
      g.fillStyle = "rgba(255,255,255,0.35)"; g.beginPath(); g.arc(n.x, n.y, gr * 2.6, 0, 6.283); g.fill();
    }
    g.restore();
    // dotted trail while flying
    if (u > 2.1 && u < 3.3 && polys.length) {
      var tl = pts.c1; s.trail.push({ x: tl.x, y: tl.y, r: Math.max(1, 2.2 * tl.k), age: 0, red: false });
    }
    if (u > 3.6 && u < 4.4) { var t2 = pts.c1; s.trail.push({ x: t2.x, y: t2.y, r: Math.max(0.8, 1.8 * t2.k), age: 0, red: true }); }
  }

  function drawBubble(g, b, t, sc, sx, sy) {
    var r = BR * sc;
    g.save(); g.translate(b.x, b.y); g.scale(sx, sy);
    g.fillStyle = "rgba(0,0,0,0.55)"; g.beginPath(); g.arc(2, 3, r, 0, 6.283); g.fill();
    g.fillStyle = C.seat; g.beginPath(); g.arc(0, 0, r, 0, 6.283); g.fill();
    g.strokeStyle = C.line; g.lineWidth = 1; g.stroke();
    g.fillStyle = "rgba(241,239,233,0.06)"; g.beginPath(); g.arc(-r * 0.22, -r * 0.28, r * 0.62, 0, 6.283); g.fill();
    var sh = 0.5 + 0.5 * Math.sin(t * 1.4 - b.x * 0.012 - b.y * 0.02); // slow glint sweep across the sheet
    g.fillStyle = "rgba(241,239,233," + (0.35 + 0.6 * sh * sh) + ")"; g.beginPath(); g.arc(-r * 0.38, -r * 0.42, r * 0.14, 0, 6.283); g.fill();
    g.restore();
  }
  function drawRing(g, b, t, a) {
    var col = b.by === 2 ? RED : FG, rr = 9 + 5 * Math.exp(-a * 7) * Math.cos(a * 22), wa = t - b.wob;
    if (wa < 0.5) rr += 2.5 * Math.exp(-wa * 8) * Math.sin(wa * 30);
    var al = cl(a / 0.12);
    g.fillStyle = css(col, al * 0.9);
    for (var k = 0; k < 10; k++) { var an = k / 10 * 6.283; g.beginPath(); g.arc(b.x + Math.cos(an) * rr, b.y + Math.sin(an) * rr, 1.35, 0, 6.283); g.fill(); }
    g.fillStyle = css(col, al * 0.25); g.beginPath(); g.arc(b.x, b.y, 2, 0, 6.283); g.fill();
  }

  W.push({
    id: "04",
    title: "Плёнка на двоих",
    size: "4x2",
    about: "Одна пупырчатая плёнка на два телефона: тап лопает пузырь, твои — белые, друга — красные. Красное колечко — друг вот-вот лопнет здесь: успей первым.",
    egg: "Вдвоём долопайте лист до конца — плёнка складывается в бумажный самолётик, он взлетает на тебя и улетает к другу, а из глубины прилетает самолётик друга и разворачивается в новый лист.",
    controls: [
      { type: "button", label: "Друг лопает быстрее", on: function (s) { s.fast = !s.fast; s.bot.next = 0; } },
    ],
    init: function (s) {
      fresh(s); s.parts = []; s.trail = []; s.fast = false;
      s.bot = { next: 2, left: 0, target: -1, at: 0, lead: 0.4, last: -1 };
      s.egg = null; s.eggCool = 0; s.eggPending = 0;
    },
    tap: function (s, x, y, t) {
      if (s.egg) return;
      var best = -1, bd = 1e9;
      for (var i = 0; i < s.b.length; i++) { var d = Math.hypot(s.b[i].x - x, s.b[i].y - y); if (d < bd) { bd = d; best = i; } }
      if (best < 0 || bd > PX * 0.6) return;
      var b = s.b[best];
      if (!b.by && t >= b.inf) { pop(s, best, 1, t); haptic(); }
      else b.wob = t;
    },
    triggerEgg: function (s, t) { if (!s.egg) { s.egg = { t0: t, hit: false }; s.eggPending = 0; } },
    frame: function (s, g, t, dt) {
      if (s.eggPending && t >= s.eggPending && !s.egg && t >= s.eggCool) { s.egg = { t0: t, hit: false }; s.eggPending = 0; }
      var egg = s.egg, u = egg ? t - egg.t0 : -1;
      if (egg && !egg.hit && u >= 2.1) { egg.hit = true; haptic(); }
      if (egg && u >= 5.45 && !egg.reset) { egg.reset = true; fresh(s, t); s.bot.target = -1; s.bot.left = 0; s.bot.next = t + 3; }
      if (egg && u >= 5.9) { s.egg = null; egg = null; s.eggCool = t + 4; }

      // ---- friend bot: bursts of pops at human pace, red cursor before each one ----
      var bot = s.bot, free = [];
      for (var i = 0; i < s.b.length; i++) if (!s.b[i].by && t >= s.b[i].inf + 0.3) free.push(i);
      if (!egg && free.length) {
        if (bot.target >= 0 && s.b[bot.target].by) { bot.target = -1; bot.next = t + 0.15; } // you were faster
        if (bot.target >= 0 && t >= bot.at) {
          pop(s, bot.target, 2, t); bot.last = bot.target; bot.target = -1; bot.left--;
          bot.next = bot.left > 0 ? t + (s.fast ? rnd(0.05, 0.15) : rnd(0.25, 0.6)) : t + (s.fast ? rnd(0.6, 1.4) : rnd(2, 5));
        }
        if (bot.target < 0 && t >= bot.next) {
          if (bot.left <= 0) bot.left = s.fast ? 6 + (Math.random() * 7 | 0) : 3 + (Math.random() * 5 | 0);
          var near = [];
          if (bot.last >= 0) free.forEach(function (j) { if (Math.hypot(s.b[j].x - s.b[bot.last].x, s.b[j].y - s.b[bot.last].y) < PX * 1.6) near.push(j); });
          var pool = near.length && Math.random() < 0.75 ? near : free;
          bot.target = pool[Math.random() * pool.length | 0];
          bot.lead = s.fast ? 0.2 : 0.42; bot.at = t + bot.lead;
        }
      }

      // ---- score ----
      var my = count(s, 1), fr = count(s, 2);
      label(g, "ты", 20, 31, C.dim, 10, "left");
      dotDigits(g, String(my), 42, 17, 2.4, C.fg);
      var fs = String(fr), fw = fs.length * 6 * 2.4 - 2.4;
      label(g, "друг", 520, 31, C.dim, 10, "right");
      dotDigits(g, fs, 520 - 34 - fw, 17, 2.4, C.red);
      if (!egg && bot.left > 0) { // friend is popping right now
        var pl = 0.5 + 0.5 * Math.sin(t * 12);
        g.fillStyle = css(RED, 0.35 + 0.65 * pl); g.beginPath(); g.arc(520 - 34 - fw - 9, 25, 2.2, 0, 6.283); g.fill();
      }
      // progress: one dot per bubble, coloured in pop order
      var total = COLS * ROWS, pw = 3.4, px0 = SCX - (total - 1) * pw / 2;
      for (i = 0; i < total; i++) {
        var o = s.order[i];
        g.fillStyle = o === 1 ? C.fg : o === 2 ? C.red : C.faint;
        g.beginPath(); g.arc(px0 + i * pw, 25, o ? 1.15 : 0.8, 0, 6.283); g.fill();
      }

      // ---- sheet ----
      var sheetA = 1, P = null;
      if (egg) { P = pose(u); sheetA = u < 0.4 ? 1 - u / 0.4 : u > 5.45 ? cl((u - 5.45) / 0.3) : 0; }
      if (sheetA > 0) {
        g.save(); g.globalAlpha = sheetA;
        for (i = 0; i < s.b.length; i++) {
          var b = s.b[i];
          if (b.by) {
            var a = t - b.at;
            if (a < 0.12) { var k = a / 0.12; drawBubble(g, b, t, 1, 1 + 0.35 * k, 1 - 0.55 * k); }
            drawRing(g, b, t, a);
          } else {
            var ia = t - b.inf; if (ia < 0) continue;
            var sp = 1 - Math.exp(-ia * 7) * Math.cos(ia * 15); // inflates with a spring
            var wa = t - b.wob, wj = wa < 0.5 ? 0.08 * Math.exp(-wa * 7) * Math.sin(wa * 35) : 0;
            drawBubble(g, b, t, Math.max(0.01, sp), 1 + wj, 1 - wj);
          }
        }
        g.restore();
      }
      // friend's cursor ring
      if (!egg && bot.target >= 0) {
        var tb = s.b[bot.target], ck = cl(1 - (bot.at - t) / bot.lead);
        var cr = BR + 9 * (1 - ck * ck);
        g.strokeStyle = css(RED, 0.3 + 0.6 * ck); g.lineWidth = 1.6;
        g.beginPath(); g.arc(tb.x, tb.y, cr, 0, 6.283); g.stroke();
      }
      // particles
      for (i = s.parts.length - 1; i >= 0; i--) {
        var p = s.parts[i]; p.age += dt; if (p.age > p.life) { s.parts.splice(i, 1); continue; }
        p.vx *= Math.exp(-dt * 6); p.vy *= Math.exp(-dt * 6); p.x += p.vx * dt; p.y += p.vy * dt;
        g.fillStyle = css(p.red ? RED : FG, 1 - p.age / p.life); g.beginPath(); g.arc(p.x, p.y, 1.5 * (1 - p.age / p.life) + 0.4, 0, 6.283); g.fill();
      }
      // ---- egg: paper plane ----
      for (i = s.trail.length - 1; i >= 0; i--) {
        var tr = s.trail[i]; tr.age += dt; if (tr.age > 0.6) { s.trail.splice(i, 1); continue; }
        g.fillStyle = css(tr.red ? RED : FG, 0.6 * (1 - tr.age / 0.6)); g.beginPath(); g.arc(tr.x, tr.y, tr.r * (1 - tr.age / 0.6), 0, 6.283); g.fill();
      }
      if (egg && u > 0.05 && u < 5.8) drawPlane(g, P, s, u, dt);
      if (egg && u > 2.1 && u < 2.5) { // take-off flash ring
        var fa = (u - 2.1) / 0.4;
        g.strokeStyle = css(FG, 0.5 * (1 - fa)); g.lineWidth = 2; g.beginPath(); g.arc(SCX, SCY, 30 + fa * 160, 0, 6.283); g.stroke();
      }
    },
  });
})();
