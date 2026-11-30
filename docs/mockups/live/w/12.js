// 12 «Дзен-сад» — sand of dots; furrows and rings accumulate in a persistent bitmap.
(function () {
  var LW = 540, LH = 260, K = 2, MAXS = 9, TAU = Math.PI * 2;
  var SAND = "rgba(184,176,160,", RIDGE = "rgba(214,206,190,0.5)", GROOVE = "#0b0b0c";

  function mk(w, h) {
    var c = document.createElement("canvas"); c.width = w * K; c.height = h * K;
    var x = c.getContext("2d"); x.setTransform(K, 0, 0, K, 0, 0); return { c: c, x: x };
  }
  function clamp(v, a, b) { return v < a ? a : v > b ? b : v; }
  function easeOut(k) { k = clamp(k, 0, 1); return 1 - Math.pow(1 - k, 3); }
  function easeIO(k) { k = clamp(k, 0, 1); return k < 0.5 ? 4 * k * k * k : 1 - Math.pow(-2 * k + 2, 3) / 2; }
  function spring(k) { return k <= 0 ? 0 : 1 - Math.exp(-6 * k) * Math.cos(11 * k); }

  function makeSand() {
    var p = mk(LW, LH), g = p.x, seed = 11;
    function r() { seed = (seed * 16807) % 2147483647; return seed / 2147483647; }
    for (var y = 3; y < LH; y += 6) for (var x = 3; x < LW; x += 6) {
      g.fillStyle = SAND + (0.13 + r() * 0.12).toFixed(3) + ")";
      g.beginPath(); g.arc(x + (r() - 0.5) * 0.8, y + (r() - 0.5) * 0.8, 0.85, 0, TAU); g.fill();
    }
    return p;
  }
  // one raked grain: dark groove + light ridge beside it
  function grain(g, x, y, nx, ny) {
    g.fillStyle = GROOVE; g.beginPath(); g.arc(x + nx * 0.9, y + ny * 0.9, 1.35, 0, TAU); g.fill();
    g.fillStyle = RIDGE; g.beginPath(); g.arc(x - nx * 0.7, y - ny * 0.7, 0.95, 0, TAU); g.fill();
  }
  function ringR(st, i) { return st.rs + 7 + i * 6; }
  function outer(st) { return ringR(st, 3) + 4; }
  // furrows bend around stones: radial distance d → sqrt(d² + R²)
  function deflect(s, x, y) {
    for (var i = 0; i < s.stones.length; i++) {
      var st = s.stones[i]; if (st.sink) continue;
      var dx = x - st.x, dy = y - st.y, d = Math.sqrt(dx * dx + dy * dy), R = outer(st);
      if (d < 0.01) { dx = 1; dy = 0; d = 1; }
      var nd = Math.sqrt(d * d + R * R); x = st.x + dx / d * nd; y = st.y + dy / d * nd;
    }
    return [x, y];
  }
  function stampRings(s, st) {
    var g = s.P.x;
    for (var i = 0; i < 4; i++) {
      var R = ringR(st, i), n = Math.max(12, Math.floor(TAU * R / 3));
      for (var j = 0; j < n; j++) {
        var a = j / n * TAU, c = Math.cos(a), sn = Math.sin(a);
        grain(g, st.x + c * R, st.y + sn * R, c, sn);
      }
    }
  }
  function clearDisk(g, x, y, r) {
    g.save(); g.globalCompositeOperation = "destination-out"; g.fillStyle = "#000";
    g.beginPath(); g.arc(x, y, r, 0, TAU); g.fill(); g.restore();
  }
  function stonePath(g, st, sx, sy, rot) {
    var n = st.shape.length, pts = [];
    for (var i = 0; i < n; i++) {
      var a = i / n * TAU + rot, r = st.rs * (1 + st.shape[i]);
      pts.push([Math.cos(a) * r * sx, Math.sin(a) * r * sy * 0.82]);
    }
    g.beginPath();
    var m0 = [(pts[0][0] + pts[n - 1][0]) / 2, (pts[0][1] + pts[n - 1][1]) / 2]; g.moveTo(m0[0], m0[1]);
    for (i = 0; i < n; i++) { var p = pts[i], q = pts[(i + 1) % n]; g.quadraticCurveTo(p[0], p[1], (p[0] + q[0]) / 2, (p[1] + q[1]) / 2); }
    g.closePath();
  }
  function drawStone(g, st, x, y, sc, sx, sy, rot, lift, alpha) {
    g.save(); g.globalAlpha = alpha;
    // offset shadow on the sand (drops further and fades as the stone rises)
    g.save(); g.translate(x + 3 + lift * 12, y + 4 + lift * 26); g.scale(sc * (1 - lift * 0.25), sc * (1 - lift * 0.25));
    g.fillStyle = "rgba(0,0,0," + (0.6 - lift * 0.35).toFixed(3) + ")"; stonePath(g, st, sx, sy, rot); g.fill(); g.restore();
    g.translate(x, y - lift * 18); g.scale(sc, sc);
    stonePath(g, st, sx, sy, rot); g.fillStyle = "#2a2d32"; g.fill();
    g.save(); stonePath(g, st, sx, sy, rot); g.clip();
    g.fillStyle = "rgba(0,0,0,0.35)"; g.beginPath(); g.ellipse(st.rs * 0.25, st.rs * 0.35, st.rs * 0.95, st.rs * 0.6, 0, 0, TAU); g.fill();
    g.fillStyle = "rgba(241,239,233,0.07)"; g.beginPath(); g.ellipse(-st.rs * 0.25, -st.rs * 0.28, st.rs * 0.7, st.rs * 0.45, -0.3, 0, TAU); g.fill();
    g.fillStyle = "rgba(241,239,233,0.11)"; g.beginPath(); g.ellipse(-st.rs * 0.32, -st.rs * 0.34, st.rs * 0.36, st.rs * 0.22, -0.3, 0, TAU); g.fill();
    g.restore();
    g.fillStyle = "#ffffff"; g.beginPath(); g.arc(-st.rs * 0.42, -st.rs * 0.36, 1.5 + lift * 0.6, 0, TAU); g.fill();
    g.restore();
  }
  function newStone(x, y, t) {
    var shape = [], ph = Math.random() * TAU, ph2 = Math.random() * TAU;
    for (var i = 0; i < 11; i++) shape.push(0.1 * Math.sin(i / 11 * TAU * 2 + ph) + 0.06 * Math.sin(i / 11 * TAU * 3 + ph2));
    return { x: x, y: y, rs: 11 + Math.random() * 5, shape: shape, rot: Math.random() * TAU, born: t, wob: -9, ringT: t, stamped: false, sink: 0 };
  }
  function freeSpot(s, x, y, rs) {
    if (x < 26 || x > LW - 26 || y < 26 || y > LH - 26) return false;
    for (var i = 0; i < s.stones.length; i++) { var o = s.stones[i], d = Math.hypot(o.x - x, o.y - y); if (d < o.rs + rs + 18) return false; }
    return true;
  }
  function place(s, x, y, t) {
    var st = newStone(x, y, t);
    if (!freeSpot(s, x, y, st.rs)) return null;
    s.stones.push(st); return st;
  }
  function concentric(s) { // the egg pattern, stamped once into its own bitmap
    var Q = s.Q.x; Q.clearRect(0, 0, LW, LH);
    for (var R = 12; R < 330; R += 9) {
      var n = Math.floor(TAU * R / 3.5);
      for (var j = 0; j < n; j++) {
        var a = j / n * TAU, c = Math.cos(a), sn = Math.sin(a), x = s.cm[0] + c * R, y = s.cm[1] + sn * R;
        if (x < -4 || x > LW + 4 || y < -4 || y > LH + 4) continue;
        grain(Q, x, y, c, sn);
      }
    }
  }

  W.push({
    id: "12",
    title: "Дзен-сад",
    size: "4x2",
    about: "Свайп вверх-вниз проводит граблями четыре борозды, тап кладёт камень — вокруг сами расходятся круги. Песок помнит узор, пока не разгладишь его серией быстрых тапов (12 за 4 с).",
    egg: "Положи девятый камень — все борозды стянутся в идеальные круги вокруг центра, камни поднимутся над песком, медленно повернутся хороводом и опустятся обратно.",
    controls: [{ type: "button", label: "Разгладить", on: function (s, t) { s.startWave(s, t); } }],
    init: function (s) {
      s.S = makeSand(); s.P = mk(LW, LH); s.Q = mk(LW, LH);
      s.stones = []; s.rakes = []; s.quick = []; s.lastTap = -9; s.wave = null; s.egg = null; s.eggReady = 0;
      s.tw = []; s.twAt = 0; s.dust = []; s.cm = [LW / 2, LH / 2];
      s.startWave = function (s, t) { if (!s.egg && !s.wave) { s.wave = { t0: t, x: -20 }; s.quick.length = 0; haptic(); } };
    },
    frame: function (s, g, t, dt) {
      var i, j, st, P = s.P.x;
      // rakes: stamp progressively over 0.3 s
      for (i = s.rakes.length - 1; i >= 0; i--) {
        var rk = s.rakes[i], k = easeOut((t - rk.t0) / 0.3), len = Math.abs(rk.y1 - rk.y0), dir = rk.y1 > rk.y0 ? 1 : -1;
        var upto = Math.floor(len * k / 3);
        for (j = rk.done; j <= upto; j++) {
          var y = rk.y0 + dir * j * 3;
          for (var o = -9; o <= 9; o += 6) {
            var p = deflect(s, rk.x + o + 2.2 * Math.sin(y * 0.045 + rk.ph) + 0.6 * Math.sin(y * 0.21 + o), y);
            grain(P, p[0], p[1], 1, 0);
          }
        }
        rk.done = upto + 1;
        if (k >= 1) s.rakes.splice(i, 1);
      }
      // rings grow out of each new / tapped stone, pushing the old furrows away, then stay in the sand
      for (i = 0; i < s.stones.length; i++) {
        st = s.stones[i];
        if (!st.stamped && !st.sink) {
          var gk = easeOut((t - st.ringT) / 1.1);
          clearDisk(P, st.x, st.y, st.rs + (outer(st) - st.rs) * gk);
          if (gk >= 1) { stampRings(s, st); st.stamped = true; }
        }
      }
      // smoothing wave, left to right
      if (s.wave) {
        var wk = easeIO((t - s.wave.t0) / 1.4), wx = -20 + wk * (LW + 40);
        P.clearRect(0, 0, Math.max(0, wx), LH);
        for (i = 0; i < s.stones.length; i++) if (s.stones[i].x < wx && !s.stones[i].sink) s.stones[i].sink = t;
        s.wave.x = wx;
        if (wk >= 1) s.wave = null;
      }
      for (i = s.stones.length - 1; i >= 0; i--) if (s.stones[i].sink && t - s.stones[i].sink > 0.35) s.stones.splice(i, 1);

      // --- draw
      g.drawImage(s.S.c, 0, 0, LW, LH);
      var E = s.egg, et = E ? t - E.t0 : 0;
      if (E && et < 1.2) {
        var pk = easeIO(et / 1.2);
        g.globalAlpha = 1 - pk; g.drawImage(s.P.c, 0, 0, LW, LH);
        g.globalAlpha = pk; g.save(); var zs = 1.5 - 0.5 * pk;
        g.translate(s.cm[0], s.cm[1]); g.scale(zs, zs); g.translate(-s.cm[0], -s.cm[1]);
        g.drawImage(s.Q.c, 0, 0, LW, LH); g.restore(); g.globalAlpha = 1;
      } else g.drawImage(s.P.c, 0, 0, LW, LH);
      if (E && et >= 1.2 && !E.stamped) { E.stamped = true; P.clearRect(0, 0, LW, LH); P.drawImage(s.Q.c, 0, 0, LW, LH); }

      // live growing rings
      for (i = 0; i < s.stones.length; i++) {
        st = s.stones[i]; if (st.stamped || st.sink) continue;
        var gr = st.rs + (outer(st) - st.rs) * easeOut((t - st.ringT) / 1.1);
        for (j = 0; j < 4; j++) {
          var R = ringR(st, j); if (R > gr) break;
          var n = Math.floor(TAU * R / 3);
          for (var q = 0; q < n; q++) { var a = q / n * TAU, c = Math.cos(a), sn = Math.sin(a); grain(g, st.x + c * R, st.y + sn * R, c, sn); }
        }
      }
      // idle: single grains catch the light
      if (t > s.twAt) { s.twAt = t + 0.12; s.tw.push({ x: 3 + 6 * Math.floor(Math.random() * 90), y: 3 + 6 * Math.floor(Math.random() * 43), t0: t }); }
      for (i = s.tw.length - 1; i >= 0; i--) {
        var tw = s.tw[i], tk = (t - tw.t0) / 1.4; if (tk > 1) { s.tw.splice(i, 1); continue; }
        g.fillStyle = "rgba(241,239,233," + (0.28 * Math.sin(tk * Math.PI)).toFixed(3) + ")"; g.beginPath(); g.arc(tw.x, tw.y, 1.0, 0, TAU); g.fill();
      }
      // wave front
      if (s.wave) {
        for (var yy = 2; yy < LH; yy += 4) {
          var fx = s.wave.x + 5 * Math.sin(yy * 0.05 + t * 6);
          g.fillStyle = "rgba(214,206,190,0.55)"; g.beginPath(); g.arc(fx, yy, 1.3, 0, TAU); g.fill();
          g.fillStyle = "rgba(184,176,160,0.25)"; g.beginPath(); g.arc(fx - 5, yy + 2, 1.0, 0, TAU); g.fill();
        }
      }
      // egg: rise, orbit around the centre of mass, land
      var lift = 0, orb = 0, tilt = 0;
      if (E) {
        if (et < 1.0) lift = 0;
        else if (et < 1.6) lift = easeOut((et - 1.0) / 0.6);
        else if (et < 3.7) lift = 1;
        else lift = Math.max(0, 1 - spring((et - 3.7) / 0.9));
        orb = easeIO((et - 1.5) / 2.3) * TAU; tilt = lift;
        if (et > 2.65 && !E.hap) { E.hap = true; haptic(); E.ringAt = t; }
        if (et > 3.9 && !E.landed) {
          E.landed = true;
          for (i = 0; i < s.stones.length; i++) {
            st = s.stones[i]; st.stamped = false; st.ringT = t;
            for (j = 0; j < 9; j++) { var da = j / 9 * TAU; s.dust.push({ x: st.x, y: st.y + 4, vx: Math.cos(da) * 40, vy: Math.sin(da) * 22, t0: t }); }
          }
        }
        if (et > 5) { s.egg = null; s.eggReady = t + 6; }
        if (E.ringAt) { // climax ring from the centre
          var rk2 = (t - E.ringAt) / 0.9;
          if (rk2 < 1) { g.strokeStyle = "rgba(241,239,233," + (0.5 * (1 - rk2)).toFixed(3) + ")"; g.lineWidth = 2 * (1 - rk2) + 0.5; g.beginPath(); g.ellipse(s.cm[0], s.cm[1], 20 + rk2 * 260, (20 + rk2 * 260) * 0.8, 0, 0, TAU); g.stroke(); }
        }
      }
      // dust from landing
      for (i = s.dust.length - 1; i >= 0; i--) {
        var du = s.dust[i], dk = (t - du.t0) / 0.6; if (dk > 1) { s.dust.splice(i, 1); continue; }
        var e2 = easeOut(dk);
        g.fillStyle = "rgba(214,206,190," + (0.6 * (1 - dk)).toFixed(3) + ")"; g.beginPath(); g.arc(du.x + du.vx * e2, du.y + du.vy * e2, 1.2, 0, TAU); g.fill();
      }
      // stones (far ones first while lifted)
      var order = s.stones.slice();
      var pos = order.map(function (st) {
        var dx = st.x - s.cm[0], dy = st.y - s.cm[1], c = Math.cos(orb), sn = Math.sin(orb);
        var rx = dx * c - dy * sn, ry = dx * sn + dy * c;
        return { st: st, x: s.cm[0] + rx, y: s.cm[1] + ry * (1 - 0.3 * tilt), z: ry };
      });
      pos.sort(function (a, b) { return a.z - b.z; });
      for (i = 0; i < pos.length; i++) {
        st = pos[i].st;
        var bk = (t - st.born) / 0.5, born = bk < 1 ? 1 + 0.3 * (1 - spring(bk)) : 1;
        var wt = t - st.wob, w = wt < 1.2 ? 0.14 * Math.sin(wt * 20) * Math.exp(-wt * 4) : 0;
        var sinkK = st.sink ? 1 - easeOut((t - st.sink) / 0.35) : 1;
        var persp = 1 + 0.5 * lift + 0.12 * lift * pos[i].z / 120;
        drawStone(g, st, pos[i].x, pos[i].y, born * persp * sinkK, 1 + w, 1 - w, st.rot + orb * 0.5 * lift, lift, Math.min(1, bk * 4) * sinkK);
      }
      // quick-tap series progress (only while a series is going)
      s.quick = s.quick.filter(function (q) { return t - q < 4; });
      if (s.quick.length >= 3 && !s.wave) {
        for (i = 0; i < 12; i++) { g.fillStyle = i < s.quick.length ? C.dim : C.faint; g.beginPath(); g.arc(LW / 2 - 33 + i * 6, LH - 12, 1.6, 0, TAU); g.fill(); }
      }
    },
    tap: function (s, x, y, t) {
      if (s.egg || s.wave) return;
      for (var i = 0; i < s.stones.length; i++) {
        var st = s.stones[i];
        if (!st.sink && Math.hypot(st.x - x, st.y - y) < st.rs + 4) { st.wob = t; st.ringT = t; st.stamped = false; haptic(); return; }
      }
      var quick = t - s.lastTap < 0.4; s.lastTap = t;
      s.quick.push(t); s.quick = s.quick.filter(function (q) { return t - q < 4; });
      if (s.quick.length >= 12) { s.startWave(s, t); return; }
      if (quick || s.stones.length >= MAXS) return;
      if (place(s, x, y, t)) {
        haptic();
        if (s.stones.length === MAXS && t > s.eggReady) this.triggerEgg(s, t + 1.0);
      }
    },
    swipe: function (s, x, y, dy, t) {
      if (s.egg || s.wave) return;
      var y0 = clamp(y - Math.sign(dy) * 8, 4, LH - 4), y1 = clamp(y + dy + Math.sign(dy) * 8, 4, LH - 4);
      s.rakes.push({ x: x, y0: y0, y1: y1, t0: t, done: 0, ph: Math.random() * TAU });
    },
    triggerEgg: function (s, t) {
      if (s.egg) return;
      s.wave = null;
      for (var tries = 0; s.stones.length < MAXS && tries < 400; tries++) place(s, 30 + Math.random() * (LW - 60), 30 + Math.random() * (LH - 60), t - 2);
      for (var i = 0; i < s.stones.length; i++) { s.stones[i].born = Math.min(s.stones[i].born, t - 2); }
      var mx = 0, my = 0; s.stones.forEach(function (st) { mx += st.x; my += st.y; });
      s.cm = [mx / s.stones.length, my / s.stones.length];
      concentric(s);
      s.egg = { t0: t, stamped: false, hap: false, landed: false, ringAt: 0 };
    },
  });
})();
