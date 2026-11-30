// 11 «Запотевшее стекло» — fog lives in a persistent offscreen bitmap; taps erase it, it slowly comes back.
(function () {
  var LW = 260, LH = 260, K = 2, CELL = LW / 8;
  var FULL = 30;            // mock seconds for a full refog at 1× (real widget: 30 min)
  var STEP_A = 0.03;        // alpha per refog pass (≈ 8/255, survives 8-bit rounding)
  var STEPS = Math.log(0.05) / Math.log(1 - STEP_A); // passes to reach 95 % fog

  function mk(w, h) {
    var c = document.createElement("canvas"); c.width = w * K; c.height = h * K;
    var x = c.getContext("2d"); x.setTransform(K, 0, 0, K, 0, 0); return { c: c, x: x };
  }
  function rnd(seed) { return function () { seed = (seed * 16807) % 2147483647; return (seed - 1) / 2147483646; }; }

  // fog = dense small soft dots; refog always repaints this same pattern, so the texture never melts into a flat fill
  function makePattern() {
    var p = mk(LW, LH), r = rnd(7), g = p.x, pitch = 3.2;
    // a calm milky base that hides the clock (a faint ghost stays), then a fine, low-contrast dot grain on top
    g.fillStyle = "rgba(92,97,102,0.86)"; g.fillRect(0, 0, LW, LH);
    for (var row = 0, y = 0; y < LH + 3; y += pitch * 0.87, row++) {
      for (var x = (row % 2) * pitch / 2; x < LW + 3; x += pitch) {
        var a = 0.10 + r() * 0.10, rr = 0.9 + r() * 0.5;
        g.fillStyle = "rgba(196,202,208," + a.toFixed(3) + ")";
        g.beginPath(); g.arc(x + (r() - 0.5) * 1.1, y + (r() - 0.5) * 1.1, rr, 0, Math.PI * 2); g.fill();
      }
    }
    return p;
  }

  function fogAll(s) {
    var f = s.F.x; f.save(); f.globalCompositeOperation = "source-over"; f.globalAlpha = 1;
    f.clearRect(0, 0, LW, LH); f.drawImage(s.P.c, 0, 0, LW, LH); f.restore();
    for (var i = 0; i < 64; i++) s.wiped[i] = -1e9;
  }
  function refogPass(s, a) {
    var f = s.F.x; f.save(); f.globalAlpha = a; f.drawImage(s.P.c, 0, 0, LW, LH); f.restore();
  }
  // soft fingertip-shaped eraser
  function erase(s, x, y, r, rot, strength) {
    var f = s.F.x; f.save(); f.globalCompositeOperation = "destination-out";
    f.translate(x, y); f.rotate(rot); f.scale(1, 1.4);
    var gr = f.createRadialGradient(0, 0, 0, 0, 0, r);
    gr.addColorStop(0, "rgba(0,0,0," + strength + ")"); gr.addColorStop(0.55, "rgba(0,0,0," + (strength * 0.92) + ")"); gr.addColorStop(1, "rgba(0,0,0,0)");
    f.fillStyle = gr; f.beginPath(); f.arc(0, 0, r, 0, Math.PI * 2); f.fill(); f.restore();
  }
  function eraseLine(s, x0, y0, x1, y1, w, a) {
    var f = s.F.x; f.save(); f.globalCompositeOperation = "destination-out";
    f.strokeStyle = "rgba(0,0,0," + a + ")"; f.lineWidth = w; f.lineCap = "round"; f.lineJoin = "round";
    f.beginPath(); f.moveTo(x0, y0); f.lineTo(x1, y1); f.stroke(); f.restore();
  }
  function markCells(s, x, y) {
    for (var i = 0; i < 64; i++) {
      var cx = (i % 8 + 0.5) * CELL, cy = (Math.floor(i / 8) + 0.5) * CELL;
      var dx = (cx - x) / 36, dy = (cy - y) / 44;
      if (dx * dx + dy * dy <= 1) s.wiped[i] = s.fogT;
    }
  }
  function addDrop(s, x, y, r, wait) { if (s.drops.length < 90) s.drops.push({ x: x, y: y, r: r, wait: wait, ph: Math.random() * 6, v: 0 }); }

  function smileyPoints() {
    var pts = [], i, a;
    function push(x, y, brk) { pts.push({ x: x, y: y, brk: !!brk }); }
    for (i = 0; i <= 120; i++) { a = -Math.PI / 2 + i / 120 * Math.PI * 2; push(130 + Math.cos(a) * 74, 128 + Math.sin(a) * 74, i === 0); }
    for (i = 0; i <= 8; i++) push(104, 100 + i * 2.4, i === 0);
    for (i = 0; i <= 8; i++) push(156, 100 + i * 2.4, i === 0);
    for (i = 0; i <= 50; i++) { a = Math.PI * (0.13 + i / 50 * 0.74); push(130 + Math.cos(a) * 44, 128 + Math.sin(a) * 44, i === 0); }
    return pts;
  }

  function drawDrop(g, d) {
    var r = d.r;
    g.fillStyle = "rgba(0,0,0,0.45)"; g.beginPath(); g.arc(d.x + 0.7, d.y + 1.0, r, 0, Math.PI * 2); g.fill();
    g.fillStyle = "rgba(205,214,220,0.26)"; g.beginPath(); g.ellipse(d.x, d.y, r * 0.95, r * 1.08, 0, 0, Math.PI * 2); g.fill();
    g.strokeStyle = "rgba(241,239,233,0.32)"; g.lineWidth = 0.6; g.stroke();
    g.fillStyle = "rgba(241,239,233,0.18)"; g.beginPath(); g.arc(d.x - r * 0.15, d.y - r * 0.2, r * 0.6, 0, Math.PI * 2); g.fill();
    g.fillStyle = "#ffffff"; g.beginPath(); g.arc(d.x - r * 0.38, d.y - r * 0.4, Math.max(0.45, r * 0.28), 0, Math.PI * 2); g.fill();
  }

  W.push({
    id: "11",
    title: "Запотевшее стекло",
    size: "2x2",
    about: "Тап протирает матовое стекло — за ним крупные часы. Стекло медленно запотевает снова (на телефоне — за полчаса), а капли, сбегающие по протёртому, показывают, сколько прошло.",
    egg: "Протри всё стекло целиком — оно мгновенно запотеет, и невидимый палец сам нарисует на нём улыбку, которая стечёт каплями.",
    controls: [
      { type: "range", label: "Скорость запотевания, ×", min: 1, max: 60, step: 1, value: 1, on: function (s, v) { s.speed = v; } },
      { type: "button", label: "Запотеть", on: function (s) { fogAll(s); s.drops.length = 0; } },
    ],
    init: function (s) {
      s.P = makePattern(); s.F = mk(LW, LH); s.wiped = []; s.fogT = 0; s.budget = 0; s.speed = 1;
      s.drops = []; s.wipes = []; s.egg = null; s.eggReady = 0; s.idleAt = 3;
      fogAll(s);
    },
    frame: function (s, g, t, dt) {
      var i, d, boost = 1;
      // egg: invisible finger draws, then the picture runs down
      if (s.egg) {
        var e = s.egg, et = t - e.t0;
        if (et > 0.25 && et < 2.45) {
          var n = Math.min(e.pts.length, Math.floor((et - 0.25) / 2.1 * e.pts.length));
          for (i = Math.max(1, e.done); i < n; i++) {
            var p = e.pts[i], q = e.pts[i - 1];
            if (!p.brk) { eraseLine(s, q.x, q.y, p.x, p.y, 11, 0.45); eraseLine(s, q.x, q.y, p.x, p.y, 6.5, 1); }
          }
          e.done = Math.max(e.done, n); e.tip = e.pts[Math.max(0, n - 1)];
        }
        if (et >= 2.45 && !e.ran) {
          e.ran = true; haptic();
          for (i = 0; i < e.pts.length; i += 5) addDrop(s, e.pts[i].x + (Math.random() - 0.5) * 3, e.pts[i].y + 3, 1.3 + Math.random() * 1.4, Math.random() * 0.7);
        }
        if (et > 2.6) boost = 9;
        if (et > 5) { s.egg = null; s.eggReady = t + 5; }
      }
      // refog: a few faint passes of the same dot pattern
      s.fogT += dt * s.speed * boost;
      s.budget += dt * s.speed * boost * STEPS / FULL;
      var k = 0; while (s.budget >= 1 && k < 10) { refogPass(s, STEP_A); s.budget -= 1; k++; }
      if (s.budget > 1) s.budget = 1;
      // pending wipe growth (a fingertip lands in ~0.1 s)
      for (i = s.wipes.length - 1; i >= 0; i--) {
        var w = s.wipes[i]; w.k++;
        erase(s, w.x, w.y + w.k * 1.6, 13 + w.k * 2.6, w.rot, 0.55);
        if (w.k >= 4) s.wipes.splice(i, 1);
      }
      // idle: now and then a bead lets go somewhere on a recently wiped patch
      if (t > s.idleAt) {
        s.idleAt = t + 1.8 + Math.random() * 2.5;
        var fresh = [];
        for (i = 0; i < 64; i++) if (s.fogT - s.wiped[i] < FULL * 0.5) fresh.push(i);
        if (fresh.length) { var c = fresh[Math.floor(Math.random() * fresh.length)]; addDrop(s, (c % 8 + 0.2 + Math.random() * 0.6) * CELL, (Math.floor(c / 8) + 0.3) * CELL, 1.2 + Math.random() * 1.2, 0); }
      }
      // drops: hang, then run in jerky stop-and-go, erasing a thin trail
      for (i = s.drops.length - 1; i >= 0; i--) {
        d = s.drops[i];
        if (d.wait > 0) { d.wait -= dt; d.r = Math.min(3, d.r + dt * 0.12); continue; }
        var go = Math.max(0, Math.sin(t * 2.6 + d.ph)) + 0.25;
        d.v += (18 + d.r * 16) * go * dt * 6; d.v *= Math.pow(0.02, dt); // drag → settles to a crawl speed
        var ox = d.x, oy = d.y;
        d.y += d.v * dt; d.x += Math.sin(d.y * 0.11 + d.ph) * 0.12;
        eraseLine(s, ox, oy - d.r * 0.4, d.x, d.y - d.r * 0.4, Math.max(1, d.r * 0.75), 0.9);
        d.r -= dt * 0.08;
        if (d.y > LH + 6 || d.r < 0.6) s.drops.splice(i, 1);
      }

      // scene: clock behind the glass
      var now = new Date(), hh = ("0" + now.getHours()).slice(-2), mm = ("0" + now.getMinutes()).slice(-2);
      var x0 = 42.5, y0 = 105;
      dotDigits(g, hh, x0, y0, 7, C.fg);
      g.globalAlpha = 0.35 + 0.65 * (0.5 + 0.5 * Math.cos(now.getMilliseconds() / 1000 * Math.PI * 2));
      dotDigits(g, ":", x0 + 84, y0, 7, C.fg);
      g.globalAlpha = 1;
      dotDigits(g, mm, x0 + 98, y0, 7, C.fg);
      // the fog bitmap on top
      g.drawImage(s.F.c, 0, 0, LW, LH);
      // drops sit on the glass
      for (i = 0; i < s.drops.length; i++) drawDrop(g, s.drops[i]);
      // egg: faint ghost of the fingertip while it draws
      if (s.egg && s.egg.tip && t - s.egg.t0 < 2.45) {
        var tp = s.egg.tip;
        g.strokeStyle = "rgba(241,239,233,0.25)"; g.lineWidth = 1;
        g.beginPath(); g.arc(tp.x, tp.y, 7, 0, Math.PI * 2); g.stroke();
      }
      if (s.egg && t - s.egg.t0 < 0.3) { // the glass fogs over in one breath
        g.fillStyle = "rgba(200,205,210," + (0.35 * (1 - (t - s.egg.t0) / 0.3)).toFixed(3) + ")"; g.fillRect(0, 0, LW, LH);
      }
    },
    tap: function (s, x, y, t) {
      if (s.egg) return;
      haptic();
      var rot = (Math.random() - 0.5) * 0.5;
      s.wipes.push({ x: x, y: y - 3, rot: rot, k: 0 });
      markCells(s, x, y);
      var n = 3 + Math.floor(Math.random() * 3);
      for (var i = 0; i < n; i++) addDrop(s, x + (Math.random() - 0.5) * 30, y + 26 + Math.random() * 6, 1.2 + Math.random() * 1.3, 0.5 + Math.random() * 3.5);
      var all = true;
      for (var j = 0; j < 64; j++) if (s.fogT - s.wiped[j] > FULL * 0.6) { all = false; break; }
      if (all && t > s.eggReady) this.triggerEgg(s, t);
    },
    triggerEgg: function (s, t) {
      if (s.egg) return;
      fogAll(s); s.drops.length = 0; s.wipes.length = 0; s.budget = 0;
      s.egg = { t0: t, pts: smileyPoints(), done: 0, ran: false, tip: null };
    },
  });
})();
