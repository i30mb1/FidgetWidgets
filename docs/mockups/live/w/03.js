// 03 «Тук-тук» — ритм на круге из точек, пересылается другу (два телефона по 6-значному коду).
(function () {
  function rgb(h) { return [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)]; }
  var FG = rgb(C.fg), RED = rgb(C.red), FAINT = rgb(C.faint), GLOW = rgb("#f4c7bd");
  function lerp3(a, b, k) { return [a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k]; }
  function css(c, a) { return "rgba(" + (c[0] | 0) + "," + (c[1] | 0) + "," + (c[2] | 0) + "," + (a == null ? 1 : a) + ")"; }
  function cl(v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
  function rnd(a, b) { return a + Math.random() * (b - a); }

  var R = 80, RINGS = [0, 20, 40, 60, 80], COUNTS = [1, 8, 16, 24, 32];
  var CX = [134, 406], CY = 116, HALF = 108; // two 2×2 cards 216×216
  var SPEED = 210;                            // wave front speed, px/s

  function makeDots() {
    var d = [];
    for (var r = 0; r < RINGS.length; r++) for (var i = 0; i < COUNTS[r]; i++) {
      var a = (i / COUNTS[r]) * Math.PI * 2 + (r % 2 ? Math.PI / COUNTS[r] : 0);
      d.push({ bx: Math.cos(a) * RINGS[r], by: Math.sin(a) * RINGS[r], ring: r, ox: 0, oy: 0, vx: 0, vy: 0, w: 0, rd: 0 });
    }
    return d;
  }
  function arcPt(k, dir) { // dotted arc across the gap; dir 0: you→friend, 1: friend→you
    if (dir) k = 1 - k;
    var x0 = CX[0] + R + 14, x1 = CX[1] - R - 14, y0 = CY - 10, cy = CY - 92;
    var mx = (x0 + x1) / 2, u = 1 - k;
    return { x: u * u * x0 + 2 * u * k * mx + k * k * x1, y: u * u * y0 + 2 * u * k * cy + k * k * y0 };
  }

  function wave(s, ci, x, y, red, amp, t) { s.c[ci].waves.push({ x: x, y: y, t0: t, red: red, amp: amp }); }
  function sched(s, at, ev) { ev.at = at; s.ev.push(ev); }

  // Plays a rhythm on circle ci: beats at offsets, waves from the stored points.
  function play(s, ci, start, rh, red, hap) {
    for (var i = 0; i < rh.length; i++) sched(s, start + rh[i].o, { k: "beat", ci: ci, x: rh[i].x, y: rh[i].y, red: red, hap: hap });
    return start + rh[rh.length - 1].o;
  }
  function send(s, t) {
    var rh = s.mine.map(function (m) { return { o: m.t - s.mine[0].t, x: m.x, y: m.y }; });
    var first = s.mine[0].t; s.mine = [];
    // egg «резонанс»: you answered the friend's rhythm with the same one right after it was replayed to you
    if (s.friendRh && first - s.friendEnd <= 2 && first >= s.friendEnd - 0.4 && rh.length === s.friendRh.length && rh.length >= 2 && !s.egg && t >= s.eggCool) {
      var ok = true;
      for (var i = 1; i < rh.length; i++) {
        var a = rh[i].o - rh[i - 1].o, b = s.friendRh[i].o - s.friendRh[i - 1].o;
        if (Math.abs(a - b) > Math.max(0.06, b * 0.25)) ok = false;
      }
      s.friendRh = null;
      if (ok) { startEgg(s, t); return; }
    }
    s.pulses.push({ t0: t, dur: 0.6, dir: 0, red: false });
    sched(s, t + 0.6, { k: "arrive", ci: 1, red: false });
    var end = play(s, 1, t + 0.85, rh, false, true);
    s.busyUntil = end + 1;
  }
  function friendTaps(s, t) {
    var n = 3 + (Math.random() * 3 | 0), steps = [0.16, 0.22, 0.32, 0.45, 0.6], rh = [], o = 0;
    for (var i = 0; i < n; i++) {
      if (i) o += steps[Math.random() * steps.length | 0];
      var a = rnd(0, 6.28), r = rnd(0, 70); rh.push({ o: o, x: Math.cos(a) * r, y: Math.sin(a) * r });
    }
    var end = play(s, 1, t + 0.2, rh, true, false);           // the friend taps on their own phone
    var go = end + 1.2;                                        // their silence → sent
    sched(s, go, { k: "pulse", dir: 1 });
    sched(s, go + 0.6, { k: "arrive", ci: 0, red: true });
    s.friendEnd = play(s, 0, go + 0.85, rh, true, true);       // replayed on your circle, with clicks
    s.friendRh = rh;
    s.busyUntil = s.friendEnd + 0.5;
    s.nextBot = s.friendEnd + rnd(15, 25);
  }
  function startEgg(s, t) {
    s.egg = { t0: t, hit: false, parts: [] };
    s.mine = []; s.ev = s.ev.filter(function (e) { return e.k === "none"; });
    s.busyUntil = t + 6; s.nextBot = Math.max(s.nextBot, t + 20);
  }

  W.push({
    id: "03",
    title: "Тук-тук",
    size: "4x2",
    about: "Стучи ритм по своему кругу — через секунду тишины он улетает другу, и его круг вздрагивает и повторяет твой ритм точками и щелчками. Друг отвечает так же.",
    egg: "Отстучи другу его же ритм сразу после того, как он у тебя проиграл (то же число ударов, темп ±25 %) — две волны сталкиваются, круг звенит как колокол и светится ещё минуту.",
    controls: [
      { type: "button", label: "Друг стучит", on: function (s, t) { if (!s.egg) friendTaps(s, t); } },
    ],
    init: function (s) {
      s.c = [{ dots: makeDots(), waves: [], shake: -9 }, { dots: makeDots(), waves: [], shake: -9 }];
      s.mine = []; s.lastTap = -9; s.ev = []; s.pulses = [];
      s.nextBot = 9; s.busyUntil = 0; s.friendEnd = -99; s.friendRh = null;
      s.egg = null; s.eggCool = 0; s.glowAt = -999;
    },
    tap: function (s, x, y, t) {
      if (s.egg) return;
      if (Math.abs(x - CX[0]) > HALF || Math.abs(y - CY) > HALF) return; // only your own card
      var lx = x - CX[0], ly = y - CY, d = Math.hypot(lx, ly);
      if (d > R) { lx *= R / d; ly *= R / d; }
      s.mine.push({ t: t, x: lx, y: ly }); s.lastTap = t;
      wave(s, 0, lx, ly, false, 1, t);
      haptic();
    },
    triggerEgg: function (s, t) { if (!s.egg) startEgg(s, t); },
    frame: function (s, g, t, dt) {
      // events
      for (var i = s.ev.length - 1; i >= 0; i--) {
        var e = s.ev[i]; if (e.at > t) continue; s.ev.splice(i, 1);
        if (e.k === "beat") { wave(s, e.ci, e.x, e.y, e.red, 1, t); if (e.hap) haptic(); }
        else if (e.k === "pulse") s.pulses.push({ t0: t, dur: 0.6, dir: e.dir, red: true });
        else if (e.k === "arrive") {
          s.c[e.ci].shake = t;  // the widget shudders: a soft wave from the side the rhythm came in
          wave(s, e.ci, e.ci ? -R : R, -20, e.red, 0.7, t);
        }
      }
      if (s.mine.length && t - s.lastTap > 1.2) send(s, t);
      if (!s.egg && !s.mine.length && t > s.nextBot && t > s.busyUntil && s.ev.length === 0) friendTaps(s, t);

      var egg = s.egg, ea = egg ? t - egg.t0 : -1;
      if (egg && !egg.hit && ea >= 0.7) {
        egg.hit = true; haptic(); s.glowAt = t;
        for (var ci = 0; ci < 2; ci++) for (var p = 0; p < 36; p++) {
          var a = rnd(0, 6.28), v = rnd(60, 200);
          egg.parts.push({ ci: ci, x: 0, y: 0, vx: Math.cos(a) * v, vy: Math.sin(a) * v, z: rnd(0.6, 1.6), red: p % 2 === 0 });
        }
      }
      if (egg && ea > 4.6) { s.egg = null; s.eggCool = t + 5; egg = null; ea = -1; }
      var glow = s.glowAt > -999 ? 0.5 * Math.exp(-(t - s.glowAt) / 22) : 0;
      if (glow < 0.01) glow = 0;

      // cards
      for (ci = 0; ci < 2; ci++) {
        g.fillStyle = C.open; g.strokeStyle = C.line; g.lineWidth = 1;
        g.beginPath(); g.roundRect ? g.roundRect(CX[ci] - HALF, CY - HALF, HALF * 2, HALF * 2, 22) : g.rect(CX[ci] - HALF, CY - HALF, HALF * 2, HALF * 2);
        g.fill(); g.stroke();
      }
      label(g, "ты", CX[0], 250, C.dim, 11, "center");
      label(g, "друг", CX[1], 250, C.dim, 11, "center");

      // dotted arc + travelling pulse
      for (i = s.pulses.length - 1; i >= 0; i--) {
        var pu = s.pulses[i], k = (t - pu.t0) / pu.dur;
        if (k > 1.4) { s.pulses.splice(i, 1); continue; }
        var fade = k < 1 ? 1 : 1 - (k - 1) / 0.4, col = pu.red ? RED : FG;
        for (var j = 0; j <= 14; j++) { var q = arcPt(j / 14, 0); g.fillStyle = css(FAINT, 0.9 * fade); g.beginPath(); g.arc(q.x, q.y, 1.3, 0, 6.283); g.fill(); }
        if (k <= 1) {
          var ek = k < 0.5 ? 2 * k * k : 1 - Math.pow(-2 * k + 2, 2) / 2;
          for (j = 0; j < 6; j++) {
            var kk = ek - j * 0.035; if (kk < 0) break;
            q = arcPt(kk, pu.dir); g.fillStyle = css(col, 1 - j / 6); g.beginPath(); g.arc(q.x, q.y, 3.2 - j * 0.4, 0, 6.283); g.fill();
          }
        }
      }

      // circles
      for (ci = 0; ci < 2; ci++) {
        var c = s.c[ci];
        c.waves = c.waves.filter(function (w) { return t - w.t0 < 2.2; });
        var sa = t - c.shake, shx = sa < 0.8 ? Math.sin(sa * 46) * 3.2 * Math.exp(-sa * 6) : 0;
        var sc = 1, rot = 0;
        if (egg) {
          var pa = ea - 0.7;
          sc = ea < 0.7 ? 1 + 0.06 * (ea / 0.7) : 1 + 0.16 * Math.exp(-pa * 2.2) * Math.cos(pa * 17) ; // jelly «bell» ring
          rot = ea > 0.7 ? 0.08 * Math.sin(pa * 9) * Math.exp(-pa * 1.4) : 0;
        }
        var ox0 = CX[ci] + shx, oy0 = CY;
        for (var d = 0; d < c.dots.length; d++) {
          var dot = c.dots[d], W0 = 0, Rr = 0, tx = 0, ty = 0;
          for (var wi = 0; wi < c.waves.length; wi++) {
            var w = c.waves[wi], age = t - w.t0, dx = dot.bx - w.x, dy = dot.by - w.y, dist = Math.hypot(dx, dy) || 1;
            var f = (dist - age * SPEED) / 13, amp = Math.exp(-f * f) * Math.exp(-age * 1.3) * w.amp;
            if (age < 0.08) amp += Math.exp(-dist / 12) * (1 - age / 0.08); // the tap point itself flashes
            if (w.red) Rr += amp; else W0 += amp;
            tx += dx / dist * amp * 7; ty += dy / dist * amp * 7;
          }
          if (egg) {
            if (ea < 0.7) { // two fronts run toward each other
              var u = ea / 0.7, xl = -R - 10 + u * (R + 10), xr = R + 10 - u * (R + 10);
              var fl = (dot.bx - xl) / 11, fr = (dot.bx - xr) / 11, al = Math.exp(-fl * fl), ar = Math.exp(-fr * fr);
              W0 += al; Rr += ar; tx += (al - ar) * 5;
            } else { // interference rings from the two collision sources
              var pe = ea - 0.7, env = Math.exp(-pe * 0.75) * (pe < 3.6 ? 1 : (3.9 - pe) / 0.3);
              if (env < 0) env = 0;
              var d1 = Math.hypot(dot.bx + 18, dot.by), d2 = Math.hypot(dot.bx - 18, dot.by);
              var v = (Math.cos(d1 * 0.22 - pe * 13) + Math.cos(d2 * 0.22 - pe * 13)) * 0.5;
              var r0 = Math.hypot(dot.bx, dot.by) || 1;
              W0 += Math.max(0, v) * env * 0.9; Rr += Math.max(0, -v) * env * 0.6;
              tx += dot.bx / r0 * v * env * 5; ty += dot.by / r0 * v * env * 5;
            }
          }
          // spring toward the wave displacement
          dot.vx += ((tx - dot.ox) * 320 - dot.vx * 15) * dt; dot.vy += ((ty - dot.oy) * 320 - dot.vy * 15) * dt;
          dot.ox += dot.vx * dt; dot.oy += dot.vy * dt;
          dot.w += (Math.min(1.3, W0) - dot.w) * cl(dt * 30); dot.rd += (Math.min(1.3, Rr) - dot.rd) * cl(dt * 30);

          var base = 0.2 + 0.09 * Math.sin(t * 1.25 - dot.ring * 0.75) + glow;
          var col = lerp3(FAINT, FG, cl(base + dot.w));
          if (glow) col = lerp3(col, GLOW, cl(glow * 0.9));
          col = lerp3(col, RED, cl(dot.rd));
          var lx = (dot.bx + dot.ox) * sc, ly = (dot.by + dot.oy) * sc;
          var cr = Math.cos(rot), sr = Math.sin(rot);
          var px = ox0 + lx * cr - ly * sr, py = oy0 + lx * sr + ly * cr;
          var lit = cl(dot.w + dot.rd), rad = (2.6 + 1.3 * lit + glow * 1.2) * (egg ? sc : 1);
          if (egg && lit > 0.25) { // glossy 2.5D bead: offset shadow + body + soft highlight + glint
            g.fillStyle = "rgba(0,0,0,0.6)"; g.beginPath(); g.arc(px + 1.4, py + 1.9, rad, 0, 6.283); g.fill();
          }
          g.fillStyle = css(col); g.beginPath(); g.arc(px, py, rad, 0, 6.283); g.fill();
          if (egg && lit > 0.25) {
            g.fillStyle = "rgba(255,255,255,0.22)"; g.beginPath(); g.arc(px - rad * 0.25, py - rad * 0.3, rad * 0.6, 0, 6.283); g.fill();
            g.fillStyle = "rgba(255,255,255,0.95)"; g.beginPath(); g.arc(px - rad * 0.4, py - rad * 0.45, rad * 0.2, 0, 6.283); g.fill();
          }
        }
        // waiting-to-send indicator: a dotted arc that fills during the 1.2 s of silence
        if (ci === 0 && s.mine.length) {
          var pr = cl((t - s.lastTap) / 1.2), n = Math.round(pr * 24);
          for (j = 0; j < n; j++) {
            var aa = -Math.PI / 2 + j / 24 * Math.PI * 2;
            g.fillStyle = C.dim; g.beginPath(); g.arc(ox0 + Math.cos(aa) * 95, oy0 + Math.sin(aa) * 95, 1.2, 0, 6.283); g.fill();
          }
        }
        // egg: collision flash, shock ring, beads flying out at the viewer
        if (egg && ea >= 0.7) {
          var pe2 = ea - 0.7;
          if (pe2 < 0.35) { g.fillStyle = "rgba(255,246,240," + (0.55 * (1 - pe2 / 0.35)) + ")"; g.beginPath(); g.arc(ox0, oy0, R * 1.15, 0, 6.283); g.fill(); }
          for (var rr = 0; rr < 3; rr++) {
            var ra = pe2 - rr * 0.35; if (ra < 0 || ra > 1.2) continue;
            var rad2 = 10 + (1 - Math.exp(-ra * 3)) * 100;
            g.strokeStyle = rr === 1 ? css(RED, 0.6 * (1 - ra / 1.2)) : css(FG, 0.6 * (1 - ra / 1.2)); g.lineWidth = 2.2 - rr * 0.5;
            g.beginPath(); g.arc(ox0, oy0, rad2, 0, 6.283); g.stroke();
          }
        }
      }
      if (egg) {
        for (i = 0; i < egg.parts.length; i++) {
          var pp = egg.parts[i]; pp.vx *= Math.exp(-dt * 2.2); pp.vy *= Math.exp(-dt * 2.2); pp.x += pp.vx * dt; pp.y += pp.vy * dt;
          var age2 = ea - 0.7, persp = 1 + age2 * pp.z * 1.4, al2 = cl(1 - age2 / 1.6);
          if (al2 <= 0) continue;
          var X = CX[pp.ci] + pp.x * persp, Y = CY + pp.y * persp, rad3 = 2 * persp;
          if (Math.abs(X - CX[pp.ci]) > HALF - 4 || Math.abs(Y - CY) > HALF - 4) continue;
          g.fillStyle = "rgba(0,0,0," + 0.5 * al2 + ")"; g.beginPath(); g.arc(X + rad3 * 0.5, Y + rad3 * 0.7, rad3, 0, 6.283); g.fill();
          g.fillStyle = css(pp.red ? RED : FG, al2); g.beginPath(); g.arc(X, Y, rad3, 0, 6.283); g.fill();
          g.fillStyle = "rgba(255,255,255," + 0.9 * al2 + ")"; g.beginPath(); g.arc(X - rad3 * 0.35, Y - rad3 * 0.4, rad3 * 0.25, 0, 6.283); g.fill();
        }
      }
    },
  });
})();
