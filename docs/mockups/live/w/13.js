// 13 «Одна линия» — visit every dot with one line, dot after dot. Endless, a bit harder each time.
(function () {
  var LW = 260, CX = 130, CY = 142, TAU = Math.PI * 2;
  function clamp(v, a, b) { return v < a ? a : v > b ? b : v; }
  function easeOut(k) { k = clamp(k, 0, 1); return 1 - Math.pow(1 - k, 3); }
  function easeIO(k) { k = clamp(k, 0, 1); return k < 0.5 ? 4 * k * k * k : 1 - Math.pow(-2 * k + 2, 3) / 2; }
  function spring(k) { return k <= 0 ? 0 : 1 - Math.exp(-7 * k) * Math.cos(12 * k); }

  function nb(n, i) {
    var r = Math.floor(i / n), c = i % n, out = [];
    if (r > 0) out.push(i - n); if (r < n - 1) out.push(i + n); if (c > 0) out.push(i - 1); if (c < n - 1) out.push(i + 1);
    return out;
  }
  // build a solvable puzzle: random gaps, then search a Hamiltonian path over the remaining dots
  function gen(n, bmin, bmax) {
    for (var at = 0; at < 300; at++) {
      var N = n * n, blk = [], i, b = bmin + Math.floor(Math.random() * (bmax - bmin + 1));
      for (i = 0; i < N; i++) blk.push(false);
      for (i = 0; i < b; i++) blk[Math.floor(Math.random() * N)] = true;
      var free = []; for (i = 0; i < N; i++) if (!blk[i]) free.push(i);
      var ends = free.filter(function (f) { return nb(n, f).filter(function (q) { return !blk[q]; }).length === 1; });
      if (ends.length > 2) continue;
      var start = ends.length ? ends[Math.floor(Math.random() * ends.length)] : free[Math.floor(Math.random() * free.length)];
      var seen = blk.slice(), path = [start], budget = 20000; seen[start] = true;
      var ok = (function dfs(h) {
        if (path.length === free.length) return true;
        if (--budget < 0) return false;
        var cand = nb(n, h).filter(function (q) { return !seen[q]; });
        cand.sort(function (a, b2) {
          var da = nb(n, a).filter(function (q) { return !seen[q]; }).length, db = nb(n, b2).filter(function (q) { return !seen[q]; }).length;
          return da - db || Math.random() - 0.5;
        });
        for (var k = 0; k < cand.length; k++) {
          seen[cand[k]] = true; path.push(cand[k]);
          if (dfs(cand[k])) return true;
          seen[cand[k]] = false; path.pop();
        }
        return false;
      })(start);
      if (ok) return { n: n, blk: blk, start: start, free: free.length, sol: path };
    }
    var sol = []; for (i = 0; i < n * n; i++) { var r = Math.floor(i / n); sol.push(r * n + (r % 2 ? n - 1 - i % n : i % n)); }
    return { n: n, blk: sol.map(function () { return false; }), start: 0, free: n * n, sol: sol };
  }
  function genLevel(level) {
    if (level <= 2) return gen(3, 0, 1);
    if (level <= 5) return gen(4, 1, 2);
    if (level <= 9) return gen(5, 2, 3);
    return gen(5, 3, 5);
  }
  function pitch(n) { return Math.min(70, 186 / (n - 1)); }
  function pos(pz, i) {
    var p = pitch(pz.n), r = Math.floor(i / pz.n), c = i % pz.n;
    return [CX + (c - (pz.n - 1) / 2) * p, CY + (r - (pz.n - 1) / 2) * p];
  }

  // 3D constellation: one star per solved puzzle
  var STARS = [[-82, -44, 14], [-52, -62, -24], [-22, -38, 32], [4, -10, -12], [36, -24, 22], [74, -8, -30], [88, 30, 12], [52, 48, -16], [16, 32, 26], [-30, 54, 0]];
  var EDGES = [[0, 1], [1, 2], [2, 3], [3, 4], [4, 5], [5, 6], [6, 7], [7, 8], [8, 3], [8, 9]];
  function proj(p, a) {
    var x = p[0] * Math.cos(a) + p[2] * Math.sin(a), z = -p[0] * Math.sin(a) + p[2] * Math.cos(a), sc = 240 / (240 + z);
    return [CX + x * sc, 128 + p[1] * sc, sc, z];
  }
  function star(g, x, y, r, glow) {
    g.fillStyle = "rgba(0,0,0,0.5)"; g.beginPath(); g.arc(x + r * 0.35, y + r * 0.45, r, 0, TAU); g.fill();
    if (glow > 0) { g.fillStyle = "rgba(241,239,233," + (0.12 * glow).toFixed(3) + ")"; g.beginPath(); g.arc(x, y, r * 2.6, 0, TAU); g.fill(); }
    g.fillStyle = "#c9c6bf"; g.beginPath(); g.arc(x, y, r, 0, TAU); g.fill();
    g.fillStyle = "rgba(241,239,233,0.75)"; g.beginPath(); g.arc(x - r * 0.2, y - r * 0.22, r * 0.62, 0, TAU); g.fill();
    g.fillStyle = "#ffffff"; g.beginPath(); g.arc(x - r * 0.38, y - r * 0.4, Math.max(0.6, r * 0.26), 0, TAU); g.fill();
  }

  function drawBoard(s, g, pz, path, oy, t, live) {
    var i, n = pz.n, p, vis = {};
    for (i = 0; i < path.length; i++) vis[path[i]] = true;
    for (i = 0; i < n * n; i++) {
      p = pos(pz, i);
      if (pz.blk[i]) { g.fillStyle = C.line; g.beginPath(); g.arc(p[0], p[1] + oy, 1.6, 0, TAU); g.fill(); continue; }
      if (vis[i]) continue;
      var r = Math.floor(i / n), c = i % n;
      g.globalAlpha = 0.7 + 0.3 * Math.sin(t * 2 - (r + c) * 0.6);
      g.fillStyle = C.dim; g.beginPath(); g.arc(p[0], p[1] + oy, 3.8, 0, TAU); g.fill(); g.globalAlpha = 1;
    }
    var sp = pos(pz, pz.start);
    if (path.length <= 1) { g.strokeStyle = C.dim; g.lineWidth = 1.2; g.beginPath(); g.arc(sp[0], sp[1] + oy, 10, 0, TAU); g.stroke(); }
    // line
    var col = C.fg, shake = 0, width = 8;
    if (live && s.dead) { var dk = (t - s.dead) / 0.8; col = C.red; shake = 4 * Math.sin(dk * 50) * (1 - dk); }
    if (live && s.solvedAt) { var fk = (t - s.solvedAt) / 0.55; width = 8 + 4 * Math.sin(clamp(fk, 0, 1) * Math.PI); }
    var pts = path.map(function (q) { var a = pos(pz, q); return [a[0] + shake, a[1] + oy]; });
    if (live && path.length > 1) { // spring snap of the newest segment
      var k = spring((t - s.headT) / 0.4), a0 = pts[pts.length - 2], a1 = pts[pts.length - 1];
      pts[pts.length - 1] = [a0[0] + (a1[0] - a0[0]) * k, a0[1] + (a1[1] - a0[1]) * k];
    }
    if (live && s.undo && t - s.undo.t < 0.25) { // retracting tail after a step back
      var uk = 1 - easeOut((t - s.undo.t) / 0.25), h = pts[pts.length - 1], u = pos(pz, s.undo.i);
      pts.push([h[0] + (u[0] + shake - h[0]) * uk, h[1] + (u[1] + oy - h[1]) * uk]);
    }
    g.strokeStyle = col; g.lineWidth = width; g.lineCap = "round"; g.lineJoin = "round";
    g.beginPath(); g.moveTo(pts[0][0], pts[0][1]); for (i = 1; i < pts.length; i++) g.lineTo(pts[i][0], pts[i][1]); g.stroke();
    if (live && s.solvedAt) { // flash
      var fl = 1 - clamp((t - s.solvedAt) / 0.5, 0, 1);
      g.strokeStyle = "rgba(255,255,255," + (0.7 * fl).toFixed(3) + ")"; g.lineWidth = width + 6; g.globalAlpha = 0.35 * fl; g.stroke(); g.globalAlpha = 1;
    }
    var hd = pts[path.length - 1];
    g.fillStyle = col; g.beginPath(); g.arc(hd[0], hd[1], 6.5, 0, TAU); g.fill();
    if (live && !s.dead && !s.solvedAt) {
      var nk = s.nudge ? clamp((t - s.nudge) / 0.3, 0, 1) : 1, rr = 10 + 2 * Math.sin(t * 3) + (1 - nk) * 4;
      g.strokeStyle = "rgba(241,239,233," + (0.25 + 0.35 * (1 - nk)).toFixed(3) + ")"; g.lineWidth = 1.2;
      g.beginPath(); g.arc(hd[0], hd[1], rr, 0, TAU); g.stroke();
    }
  }
  function nextPuzzle(s, t) {
    s.prev = { pz: s.pz, path: s.path }; s.pz = genLevel(s.level); s.path = [s.pz.start];
    s.slideT = t; s.solvedAt = 0; s.dead = 0; s.undo = null; s.headT = t;
  }

  W.push({
    id: "13",
    title: "Одна линия",
    size: "2x2",
    about: "Тапай точку за точкой рядом с концом линии, чтобы обойти все точки одной линией без самопересечений. Тап по концу линии — шаг назад (это не «возврат по линии», а отмена шага). Решил — сразу следующая, чуть сложнее.",
    egg: "Реши 10 подряд без сброса — решённые линии слетятся звёздами в созвездие, оно вспыхнет и повернётся в объёме.",
    init: function (s) {
      s.level = 1; s.streak = 0; s.history = []; s.pz = genLevel(1); s.path = [s.pz.start];
      s.headT = -9; s.dead = 0; s.solvedAt = 0; s.slideT = -9; s.prev = null; s.undo = null; s.nudge = 0;
      s.egg = null; s.eggReady = 0; s.lvlT = -9; s.eggPending = false;
    },
    frame: function (s, g, t, dt) {
      var i;
      if (s.dead && t - s.dead > 0.8) { s.dead = 0; s.path = [s.pz.start]; s.headT = t; }
      if (s.solvedAt && !s.egg && t - s.solvedAt > 0.55) { if (s.eggPending) { s.eggPending = false; this.triggerEgg(s, t); } else { s.level++; s.lvlT = t; nextPuzzle(s, t); } }

      if (s.egg) { this._egg(s, g, t); }
      else {
        var sk = (t - s.slideT) / 0.6;
        if (sk < 1 && s.prev) {
          var e = easeIO(sk);
          g.globalAlpha = 1 - e; drawBoard(s, g, s.prev.pz, s.prev.path, -150 * e, t, false); g.globalAlpha = 1;
          drawBoard(s, g, s.pz, s.path, 260 * (1 - spring(sk)), t, true);
        } else { s.prev = null; drawBoard(s, g, s.pz, s.path, 0, t, true); }
      }
      // level counter
      var bump = t - s.lvlT < 0.4;
      dotDigits(g, String(s.level), 16, 16, 2, bump ? C.fg : C.dim);
    },
    _egg: function (s, g, t) {
      var E = s.egg, et = t - E.t0, i, a = 0, glow = 0;
      if (et > 1.6) a = easeIO((et - 1.6) / 3) * TAU;
      var out = et > 4.6 ? easeIO((et - 4.6) / 0.4) : 0;
      // faint sky
      for (i = 0; i < 26; i++) {
        var bx = (i * 97.3) % 232 + 14, by = (i * 53.7) % 220 + 20;
        g.fillStyle = "rgba(142,140,134," + (0.25 * (0.5 + 0.5 * Math.sin(t * 2 + i)) * (1 - out)).toFixed(3) + ")";
        g.beginPath(); g.arc(bx, by, 0.9, 0, TAU); g.fill();
      }
      var P = STARS.map(function (p) { var q = proj(p, a); var m = 1 - out; return [CX + (q[0] - CX) * m, 128 + (q[1] - 128) * m, q[2] * (1 - 0.6 * out), q[3]]; });
      if (et > 1.6) glow = Math.max(0, 1 - (et - 1.6) / 0.6) + 0.35;
      // constellation lines draw in after the stars land
      var lk = clamp((et - 1.0) / 0.6, 0, 1);
      g.lineCap = "round";
      for (i = 0; i < EDGES.length; i++) {
        var ek = clamp(lk * EDGES.length - i, 0, 1); if (ek <= 0) break;
        var A = P[EDGES[i][0]], B = P[EDGES[i][1]];
        g.strokeStyle = "rgba(241,239,233," + ((0.3 + 0.35 * glow) * (1 - out)).toFixed(3) + ")"; g.lineWidth = 1.3 * (A[2] + B[2]) / 2;
        g.beginPath(); g.moveTo(A[0], A[1]); g.lineTo(A[0] + (B[0] - A[0]) * ek, A[1] + (B[1] - A[1]) * ek); g.stroke();
      }
      // solved lines fly in from the viewer, shrink into stars
      var order = P.map(function (p, k) { return k; }).sort(function (x, y) { return P[y][3] - P[x][3]; });
      for (var oi = 0; oi < order.length; oi++) {
        i = order[oi];
        var fk = easeOut((et - i * 0.05) / 0.9), ck = easeIO((et - 0.9) / 0.6);
        var tx = P[i][0], ty = P[i][1], h = s.eggPaths[i];
        if (ck < 1 && h) {
          var sc = (2.2 + (0.2 - 2.2) * fk) * (1 - ck), x = CX + (tx - CX) * fk, y = 130 + (ty - 130) * fk;
          g.strokeStyle = "rgba(241,239,233," + (0.9 * Math.min(1, fk * 2)).toFixed(3) + ")"; g.lineWidth = Math.max(0.8, 8 * sc); g.lineJoin = "round";
          g.beginPath(); for (var j = 0; j < h.length; j++) { var px = x + h[j][0] * sc, py = y + h[j][1] * sc; if (j) g.lineTo(px, py); else g.moveTo(px, py); } g.stroke();
        }
        if (ck > 0) star(g, tx, ty, (2 + 2.6 * ck) * P[i][2], glow);
      }
      // climax: flash + ring
      if (et > 1.6 && !E.hap) { E.hap = true; haptic(); }
      if (et > 1.6 && et < 2.4) {
        var rk = (et - 1.6) / 0.8;
        g.fillStyle = "rgba(255,255,255," + (0.25 * (1 - rk) * (1 - rk)).toFixed(3) + ")"; g.fillRect(0, 0, LW, 260);
        g.strokeStyle = "rgba(241,239,233," + (0.6 * (1 - rk)).toFixed(3) + ")"; g.lineWidth = 2 * (1 - rk) + 0.4;
        g.beginPath(); g.arc(CX, 128, 20 + rk * 150, 0, TAU); g.stroke();
      }
      if (et > 5.0) { s.egg = null; s.eggReady = t + 4; s.streak = 0; s.level++; s.lvlT = t; nextPuzzle(s, t); s.prev = null; }
    },
    tap: function (s, x, y, t) {
      if (s.egg || s.dead || s.solvedAt || t - s.slideT < 0.45) return;
      var pz = s.pz, n = pz.n, best = -1, bd = pitch(n) * 0.48;
      for (var i = 0; i < n * n; i++) { var p = pos(pz, i), d = Math.hypot(p[0] - x, p[1] - y); if (d < bd) { bd = d; best = i; } }
      var head = s.path[s.path.length - 1];
      if (best < 0 || pz.blk[best]) { s.nudge = t; return; }
      if (best === head) {
        if (s.path.length > 1) { s.undo = { i: s.path.pop(), t: t }; s.headT = -9; haptic(); } else s.nudge = t;
        return;
      }
      if (nb(n, head).indexOf(best) < 0 || s.path.indexOf(best) >= 0) { s.nudge = t; return; }
      s.path.push(best); s.headT = t; s.undo = null; haptic();
      if (s.path.length === pz.free) {
        s.solvedAt = t; s.streak++;
        s.history.push(s.path.map(function (q) { var a = pos(pz, q); return [a[0] - CX, a[1] - CY]; }));
        if (s.history.length > 10) s.history.shift();
        if (s.streak >= 10 && t > s.eggReady) s.eggPending = true;
        return;
      }
      var seen = {}; s.path.forEach(function (q) { seen[q] = true; });
      var moves = nb(n, best).filter(function (q) { return !pz.blk[q] && !seen[q]; });
      if (!moves.length) { s.dead = t; s.streak = 0; }
    },
    triggerEgg: function (s, t) {
      if (s.egg) return;
      var paths = s.history.slice();
      while (paths.length < 10) {
        var pz = genLevel(1 + paths.length);
        paths.unshift(pz.sol.map(function (q) { var a = pos(pz, q); return [a[0] - CX, a[1] - CY]; }));
      }
      s.eggPaths = paths.slice(-10); s.egg = { t0: t, hap: false };
      s.dead = 0; s.solvedAt = 0; s.undo = null;
    },
  });
})();
