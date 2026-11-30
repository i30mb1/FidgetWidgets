// 02 «Капля на обоях» — a 2×2 flask widget + our live wallpaper: drops leave the widget, run past the icons, gather in a puddle.
(function () {
  var WALL = "#060607", TAU = Math.PI * 2;
  // cool cyan-grey water: calm on the dark wallpaper, does not fight the red accent, never reads as blood
  var LQ0 = [52, 84, 96], LQ1 = [118, 156, 168], LQ2 = [196, 220, 226];
  var CARD = { x: 14, y: 14, w: 200, h: 200 };
  var FL = { cx: 104, cy: 134, r: 52, nx0: 92, nx1: 116, ny: 40 };      // flask bulb + neck
  var TIP = { x: 207, y: 92 };                                         // end of the side arm, at the card's right edge
  var ICONS = [];
  [40, 104, 168].forEach(function (y) { [266, 334, 402, 470].forEach(function (x) { ICONS.push({ x: x, y: y, r: 19 }); }); });
  var LANES = [232, 300, 368, 436, 504];
  var H0 = 7, HFULL = 46, FULL = 12;

  function rgb(c, a) { return "rgba(" + c[0] + "," + c[1] + "," + c[2] + "," + (a == null ? 1 : a) + ")"; }
  function dot(g, x, y, r, c) { g.fillStyle = c; g.beginPath(); g.arc(x, y, r, 0, TAU); g.fill(); }
  function ease(k) { k = Math.max(0, Math.min(1, k)); return k * k * (3 - 2 * k); }
  function lerp(a, b, k) { return a + (b - a) * k; }
  function rr(g, x, y, w, h, r) {
    g.beginPath(); g.moveTo(x + r, y); g.arcTo(x + w, y, x + w, y + h, r); g.arcTo(x + w, y + h, x, y + h, r);
    g.arcTo(x, y + h, x, y, r); g.arcTo(x, y, x + w, y, r); g.closePath();
  }
  function glossy(g, x, y, r, sy, a) {
    a = a == null ? 1 : a;
    g.save(); g.globalAlpha = a;
    g.fillStyle = "rgba(0,0,0,0.5)"; g.beginPath(); g.ellipse(x + r * 0.35, y + r * 0.5, r, r * sy, 0, 0, TAU); g.fill();
    g.fillStyle = rgb(LQ0); g.beginPath(); g.ellipse(x, y, r, r * sy, 0, 0, TAU); g.fill();
    g.fillStyle = rgb(LQ1); g.beginPath(); g.ellipse(x - r * 0.12, y - r * 0.14 * sy, r * 0.82, r * 0.82 * sy, 0, 0, TAU); g.fill();
    g.fillStyle = "rgba(255,255,255,0.22)"; g.beginPath(); g.ellipse(x - r * 0.3, y - r * 0.36 * sy, r * 0.45, r * 0.45 * sy, 0, 0, TAU); g.fill();
    dot(g, x - r * 0.36, y - r * 0.44 * sy, Math.max(0.6, r * 0.17), "rgba(255,255,255,0.95)");
    g.restore();
  }

  // puddle / flood surface height at x
  function surf(s, x, t) {
    var y = s.floodY != null ? s.floodY(x) : 260 - s.h;
    for (var i = 0; i < s.rip.length; i++) {
      var R = s.rip[i], d = Math.abs(x - R.x), age = t - R.t0, front = 170 * age;
      if (d > front) continue;
      y += R.a * Math.exp(-1.6 * age) * Math.sin(0.11 * d - 10 * age) * Math.min(1, (front - d) / 30);
    }
    return y + Math.sin(x * 0.05 + t * 1.7) * 0.8;
  }

  function spawnDrop(s, t) {
    if (s.egg) return;
    s.drops.push({ st: "hang", t0: t, x: TIP.x, y: TIP.y, vx: 0, vy: 0, r: 0, lane: LANES[Math.floor(Math.random() * LANES.length)], ph: Math.random() * 9, tr: [], lastTr: t });
    s.lv = Math.max(0.28, s.lv - 0.045);
    s.va += (Math.random() < 0.5 ? -1 : 1) * 2.2 + 1.2;  // the flask flinches as the drop leaves
    haptic();
  }

  function merge(s, d, t) {
    d.st = "gone"; s.count++;
    var sy = surf(s, d.x, t);
    s.rip.push({ x: d.x, t0: t, a: 4.5 });
    s.rings.push({ x: d.x, y: sy, t0: t, big: 1 });
    for (var i = 0; i < 5; i++) s.spl.push({ x: d.x, y: sy, vx: (Math.random() - 0.5) * 120, vy: -60 - Math.random() * 110, r: 1.2 + Math.random() * 1.6 });
    if (s.count >= FULL && !s.egg && t > s.cool) s.eggAt = t + 0.6;
  }

  function startEgg(s, t) {
    if (s.egg) return;
    s.egg = { t0: t, hit: false, parts: [], y0: 260 - s.h };
    s.eggAt = null;
    for (var i = 0; i < 110; i++) s.egg.parts.push({ a0: Math.random() * TAU, r0: 140 + Math.random() * 330, d: 2.2 + Math.random() * 1.3, dur: 0.6 + Math.random() * 0.5, sz: 1.6 + Math.random() * 3 });
    s.drops.forEach(function (d) { d.st = "gone"; });
  }

  function eggUpdate(s, g, t) {
    var e = s.egg, k = t - e.t0, lv0 = e.y0;
    if (k < 1.4) {                       // the full puddle rises as a wave and floods the screen behind the icons
      var q = ease(k / 1.4);
      s.floodY = function (x) { return lerp(lv0, -40, q) + 26 * Math.sin(x * 0.017 - k * 6) * Math.sin(q * Math.PI) - 30 * Math.sin(q * Math.PI) * (x / 540); };
    } else if (k < 2.2) {
      s.floodY = function (x) { return -40 + 4 * Math.sin(x * 0.03 + k * 3); };
    } else if (k < 4.2) {                // drains back up into the flask through a whirl
      var q2 = ease((k - 2.2) / 2.0);
      s.floodY = function (x) { return lerp(-40, 264, q2) + 10 * Math.sin(x * 0.03 + k * 4) * (1 - q2); };
      s.lv = lerp(s.lvAtEgg, 0.86, q2);
    } else s.floodY = null;
    if (k >= 4.0 && !e.hit) {
      e.hit = true; haptic(); s.va += 7; s.jelly = t;
      s.rings.push({ x: FL.cx, y: FL.cy, t0: t, big: 3 });
    }
    if (k >= 4.2 && s.h > H0) { s.h = 0; s.count = 0; }
    if (k > 4.9) { s.egg = null; s.floodY = null; s.cool = t + 5; s.lv = 0.86; }
  }

  function drawWhirlArms(s, g, t) {
    var e = s.egg; if (!e) return;
    var k = t - e.t0; if (k < 2.0 || k > 4.3) return;
    var a = Math.sin(Math.PI * Math.min(1, (k - 2.0) / 2.3));
    g.save(); g.lineCap = "round";
    for (var arm = 0; arm < 4; arm++) {
      g.strokeStyle = rgb(LQ2, 0.28 * a); g.lineWidth = 2;
      g.beginPath();
      for (var j = 0; j <= 40; j++) {
        var u = j / 40, rad = 20 + 430 * u, th = arm * TAU / 4 - k * 5 + u * 5.5;
        var x = FL.cx + Math.cos(th) * rad, y = FL.cy + Math.sin(th) * rad * 0.8;
        if (j) g.lineTo(x, y); else g.moveTo(x, y);
      }
      g.stroke();
    }
    g.restore();
  }

  function drawWhirlParts(s, g, t) {
    var e = s.egg; if (!e) return;
    var k = t - e.t0;
    e.parts.forEach(function (p) {
      var u = (k - p.d) / p.dur; if (u < 0 || u > 1) return;
      var m = Math.pow(u, 1.6), rad = p.r0 * (1 - m), th = p.a0 + 7 * m;
      var x = FL.cx + Math.cos(th) * rad, y = FL.cy + Math.sin(th) * rad * 0.8;
      var sc = p.sz * (0.5 + 0.9 * Math.sin(Math.PI * u));   // swell as they fly past, shrink into the flask
      glossy(g, x, y, sc, 1, Math.min(1, (1 - u) * 4));
    });
  }

  function drawFlask(s, g, t) {
    // jelly wobble at the egg's climax
    var jk = t - s.jelly, jw = jk >= 0 && jk < 1.2 ? 0.12 * Math.exp(-jk * 3.5) * Math.sin(jk * 26) : 0;
    g.save();
    g.translate(FL.cx, FL.cy); g.scale(1 + jw, 1 - jw); g.translate(-FL.cx, -FL.cy);
    // liquid dots inside the bulb, below the sloshing surface
    var ys = lerp(FL.cy + FL.r - 6, FL.cy - FL.r * 0.42, s.lv), tn = Math.tan(s.a);
    var P = 6, rows = [];
    g.fillStyle = rgb(LQ1, 0.9); g.beginPath();
    var top = [];
    for (var y = FL.cy - FL.r + 3; y < FL.cy + FL.r; y += P) for (var x = FL.cx - FL.r + 3; x < FL.cx + FL.r; x += P) {
      var dx = x - FL.cx, dy = y - FL.cy; if (dx * dx + dy * dy > (FL.r - 4) * (FL.r - 4)) continue;
      var sy = ys + tn * dx + Math.sin(x * 0.18 + t * 2.6) * 1.2;
      if (y < sy) continue;
      if (y < sy + P) { top.push(x, y); continue; }
      g.moveTo(x + 2.1, y); g.arc(x, y, 2.1, 0, TAU);
    }
    g.fill();
    g.fillStyle = rgb(LQ2, 0.95); g.beginPath();
    for (var i = 0; i < top.length; i += 2) { g.moveTo(top[i] + 2.3, top[i + 1]); g.arc(top[i], top[i + 1], 2.3, 0, TAU); }
    g.fill();
    // a lazy bubble now and then
    var bp = (t * 0.35) % 1, bx = FL.cx - 12 + Math.sin(t * 2) * 3, by = lerp(FL.cy + FL.r - 10, ys + 6, bp);
    if (by > ys + 4) { g.strokeStyle = rgb(LQ2, 0.6); g.lineWidth = 1; g.beginPath(); g.arc(bx, by, 2.5, 0, TAU); g.stroke(); }
    // glass: bulb, neck, side arm to the card's edge
    g.lineCap = "round";
    g.strokeStyle = C.faint; g.lineWidth = 7; g.beginPath(); g.moveTo(FL.nx1 - 2, 62); g.lineTo(TIP.x, TIP.y); g.stroke();
    g.strokeStyle = C.card; g.lineWidth = 4; g.beginPath(); g.moveTo(FL.nx1 - 2, 62); g.lineTo(TIP.x + 4, TIP.y + 1.3); g.stroke();
    g.strokeStyle = C.dim; g.lineWidth = 1.5;
    var ang = Math.asin((FL.nx1 - FL.nx0) / 2 / FL.r);
    g.beginPath(); g.arc(FL.cx, FL.cy, FL.r, -Math.PI / 2 + ang, 3 * Math.PI / 2 - ang); g.stroke();
    var ny1 = FL.cy - Math.sqrt(FL.r * FL.r - Math.pow((FL.nx1 - FL.nx0) / 2, 2));
    g.beginPath(); g.moveTo(FL.nx0, ny1); g.lineTo(FL.nx0, FL.ny); g.moveTo(FL.nx1, ny1); g.lineTo(FL.nx1, FL.ny); g.stroke();
    g.beginPath(); g.moveTo(FL.nx0 - 4, FL.ny); g.lineTo(FL.nx1 + 4, FL.ny); g.stroke();
    // glass glint
    g.strokeStyle = "rgba(241,239,233,0.35)"; g.lineWidth = 2;
    g.beginPath(); g.arc(FL.cx, FL.cy, FL.r - 7, Math.PI * 1.08, Math.PI * 1.32); g.stroke();
    dot(g, FL.cx - 36, FL.cy - 30, 1.6, "rgba(255,255,255,0.8)");
    g.restore();
  }

  W.push({
    id: "02",
    title: "Капля на обоях",
    size: "4x2",
    about: "Тап по колбе — отрывается капля и стекает по обоям мимо значков в лужу у нижнего ряда. Тап по пустому месту рабочего стола пускает рябь по луже, а жидкость в колбе вздрагивает.",
    egg: "Наполнить лужу до краёв (12 капель): она поднимается волной и заливает весь экран позади значков, потом воронкой утекает обратно в колбу.",
    controls: [{ type: "button", label: "Капнуть 5 раз", on: function (s, t) { for (var i = 0; i < 5; i++) s.queue.push(t + i * 0.32); } }],
    init: function (s) {
      s.drops = []; s.rip = []; s.rings = []; s.spl = []; s.queue = []; s.icP = ICONS.map(function () { return -9; });
      s.count = 0; s.h = H0; s.lv = 0.86; s.a = 0; s.va = 0; s.egg = null; s.eggAt = null; s.cool = 0; s.jelly = -9; s.floodY = null; s.lvAtEgg = 0.3;
    },
    frame: function (s, g, t, dt) {
      // --- update
      s.queue = s.queue.filter(function (q) { if (q <= t) { spawnDrop(s, t); return false; } return true; });
      if (s.eggAt != null && t >= s.eggAt) { s.lvAtEgg = s.lv; startEgg(s, t); }
      s.va += (-70 * s.a - 2.6 * s.va + Math.sin(t * 0.9) * 0.6) * dt; s.a += s.va * dt;   // slosh spring + idle sway
      s.a = Math.max(-0.55, Math.min(0.55, s.a));
      var ht = H0 + (HFULL - H0) * Math.min(1, s.count / FULL);
      s.h += (ht - s.h) * Math.min(1, dt * 3);
      if (s.egg) eggUpdate(s, g, t);
      s.rip = s.rip.filter(function (r) { return t - r.t0 < 3.5; });

      s.drops.forEach(function (d) {
        if (d.st === "hang") {
          var k = (t - d.t0) / 0.45; d.r = 4.6 * ease(k); d.y = TIP.y + 2 + d.r * 0.6;
          if (k >= 1) { d.st = "run"; d.x = TIP.x + 9; d.vx = 30; d.vy = 20; }
        } else if (d.st === "run") {
          // drops on glass: wander, stick-and-slip, slow down near icons and slide round them
          var vt = 55 + 45 * Math.max(0, Math.sin(t * 2.3 + d.ph)) + 25 * Math.sin(t * 5.1 + d.ph * 2);
          var ax = (d.lane - d.x) * 0.9 + Math.sin(t * 1.7 + d.ph) * 18;
          ICONS.forEach(function (ic) {
            var dx = d.x - ic.x, dy = d.y - ic.y, dist = Math.hypot(dx, dy), lim = ic.r + d.r + 7;
            if (dist < lim + 14 && dy < 6) {
              var side = Math.abs(dx) < 1.5 ? (d.ph > 4.5 ? 1 : -1) : Math.sign(dx);
              ax += side * 260 * (1 - Math.max(0, dist - lim) / 14);
              vt *= 0.35 + 0.65 * Math.max(0, (dist - lim) / 14);
            }
          });
          d.vx += (ax - d.vx * 2.2) * dt; d.vy += (vt - d.vy) * dt * 3.5;
          d.x += d.vx * dt; d.y += d.vy * dt;
          d.x = Math.max(222, Math.min(530, d.x));
          if (t - d.lastTr > 0.035) { d.tr.push({ x: d.x, y: d.y, t: t }); d.lastTr = t; }
          if (d.y + d.r >= surf(s, d.x, t)) merge(s, d, t);
        }
        d.tr = d.tr.filter(function (p) { return t - p.t < 1.8; });
      });
      s.drops = s.drops.filter(function (d) { return d.st !== "gone" || d.tr.length; });
      s.spl.forEach(function (p) { p.vy += 420 * dt; p.x += p.vx * dt; p.y += p.vy * dt; });
      s.spl = s.spl.filter(function (p) { return p.vy < 0 || p.y < surf(s, p.x, t); });
      s.rings = s.rings.filter(function (r) { return t - r.t0 < 0.7 * r.big; });

      // --- draw: wallpaper
      g.fillStyle = WALL; g.fillRect(0, 0, 540, 260);
      g.fillStyle = "#0d0e10"; g.beginPath();
      for (var gy = 10; gy < 260; gy += 20) for (var gx = 10; gx < 540; gx += 20) { g.moveTo(gx + 1, gy); g.arc(gx, gy, 1, 0, TAU); }
      g.fill();
      // liquid on the wallpaper (puddle, or the flood during the egg) — behind widget and icons
      var P = 7, cols = [], sy;
      g.beginPath(); g.moveTo(0, 262);
      for (var x = 0; x <= 540; x += 6) { sy = surf(s, x, t); g.lineTo(x, sy); }
      g.lineTo(540, 262); g.closePath(); g.fillStyle = rgb(LQ0, 0.28); g.fill();
      for (var cx = 3; cx < 540; cx += P) cols.push(surf(s, cx, t));
      g.fillStyle = rgb(LQ1, 0.75); g.beginPath();
      var hi = [];
      cols.forEach(function (top, i) {
        var x2 = 3 + i * P, start = Math.ceil((top + 2) / P) * P + 3;
        for (var y2 = start; y2 < 262; y2 += P) {
          if (y2 < top + P + 2) { hi.push(x2, y2); continue; }
          g.moveTo(x2 + 2.2, y2); g.arc(x2, y2, 2.2, 0, TAU);
        }
      });
      g.fill();
      g.fillStyle = rgb(LQ2, 0.95); g.beginPath();
      for (var i = 0; i < hi.length; i += 2) { g.moveTo(hi[i] + 2.4, hi[i + 1]); g.arc(hi[i], hi[i + 1], 2.4, 0, TAU); }
      g.fill();
      g.strokeStyle = rgb(LQ2, 0.5); g.lineWidth = 1; g.beginPath();
      for (x = 0; x <= 540; x += 6) { sy = surf(s, x, t); if (x) g.lineTo(x, sy); else g.moveTo(x, sy); }
      g.stroke();
      drawWhirlArms(s, g, t);

      // widget card with the flask
      g.fillStyle = C.card; rr(g, CARD.x, CARD.y, CARD.w, CARD.h, 22); g.fill();
      drawFlask(s, g, t);
      dotDigits(g, String(s.count), CARD.x + 18, CARD.y + 18, 2, s.count ? C.dim : C.faint);

      // app icons (placeholders) stay on top of the liquid
      ICONS.forEach(function (ic, i) {
        var pk = t - s.icP[i], sc = pk >= 0 && pk < 0.5 ? 1 - 0.12 * Math.exp(-pk * 8) * Math.cos(pk * 30) : 1;
        dot(g, ic.x, ic.y, ic.r * sc, C.seat);
        g.strokeStyle = C.line; g.lineWidth = 1; g.beginPath(); g.arc(ic.x, ic.y, ic.r * sc, 0, TAU); g.stroke();
        dot(g, ic.x, ic.y, 3 * sc, C.faint);
      });

      // drops and their wet trails
      s.drops.forEach(function (d) {
        d.tr.forEach(function (p) { var a = 1 - (t - p.t) / 1.8; dot(g, p.x, p.y, 1.1 + a * 0.8, rgb(LQ1, 0.35 * a)); });
        if (d.st === "hang") glossy(g, d.x, d.y, d.r, 1 + 0.15 * Math.sin((t - d.t0) * 30));
        else if (d.st === "run") glossy(g, d.x, d.y, 4.6, 1 + Math.min(0.5, d.vy / 260));
      });
      s.spl.forEach(function (p) { glossy(g, p.x, p.y, p.r, 1); });
      s.rings.forEach(function (r) {
        var k = (t - r.t0) / (0.7 * r.big);
        g.strokeStyle = rgb(LQ2, 0.7 * (1 - k)); g.lineWidth = 1.2;
        g.beginPath(); g.ellipse(r.x, r.y, 4 + 26 * r.big * ease(k), (4 + 26 * r.big * ease(k)) * (r.big > 1 ? 0.8 : 0.28), 0, 0, TAU); g.stroke();
      });
      if (s.tapR) {
        var tk = (t - s.tapR.t0) / 0.5;
        if (tk < 1) { g.strokeStyle = "rgba(142,140,134," + 0.5 * (1 - tk) + ")"; g.lineWidth = 1; g.beginPath(); g.arc(s.tapR.x, s.tapR.y, 5 + 20 * ease(tk), 0, TAU); g.stroke(); }
      }
      drawWhirlParts(s, g, t);
      if (s.egg) {
        var fk = t - s.egg.t0 - 4.0;
        if (fk > 0 && fk < 0.3) { g.fillStyle = rgb(LQ2, 0.35 * (1 - fk / 0.3)); g.fillRect(0, 0, 540, 260); }
      }
    },
    tap: function (s, x, y, t) {
      if (x >= CARD.x && x <= CARD.x + CARD.w && y >= CARD.y && y <= CARD.y + CARD.h) { spawnDrop(s, t); return; }
      for (var i = 0; i < ICONS.length; i++) {
        if (Math.hypot(x - ICONS[i].x, y - ICONS[i].y) < ICONS[i].r + 4) { s.icP[i] = t; return; }   // would open that app
      }
      // empty wallpaper: ripple through the puddle, the flask flinches
      s.tapR = { x: x, y: y, t0: t };
      if (!s.egg) s.rip.push({ x: x, t0: t, a: 3.5 });
      s.va += (x < FL.cx + 120 ? 1 : -1) * 2.4;
    },
    swipe: function (s, x, y, dy, t) {
      s.va += dy > 0 ? 3.5 : -3.5;
      if (!s.egg) { s.rip.push({ x: 120, t0: t, a: 3 }); s.rip.push({ x: 420, t0: t + 0.1, a: 3 }); }
    },
    triggerEgg: function (s, t) { s.cool = 0; s.lvAtEgg = s.lv; startEgg(s, t); },
  });
})();
