// 10 «Пульс Земли» — dot world map; every earthquake of the last day pulses rings at its place.
(function () {
  var D2R = Math.PI / 180;
  var MX = 14, MW = 512, LAT0 = 80, LAT1 = -60, MY = 34, MH = MW * (LAT0 - LAT1) / 360; // ≈ 199 px tall
  var STEP = 5; // degrees per dot
  // Hand-written land mask: for each 5° latitude band (top edge from 80N down to 55S) — land longitude ranges.
  var LAND = [
    /* 80 */ [[-120, -65], [-70, -15], [10, 25], [45, 65], [90, 110]],
    /* 75 */ [[-125, -70], [-60, -20], [55, 62], [70, 75], [82, 140], [140, 150]],
    /* 70 */ [[-165, -140], [-130, -80], [-55, -22], [18, 32], [40, 180]],
    /* 65 */ [[-165, -140], [-140, -95], [-78, -62], [-52, -38], [-24, -14], [10, 32], [32, 180]],
    /* 60 */ [[-160, -135], [-135, -93], [-78, -60], [-50, -42], [5, 30], [28, 140], [155, 165]],
    /* 55 */ [[-132, -95], [-90, -58], [-8, -1], [8, 22], [22, 140], [156, 162]],
    /* 50 */ [[-127, -57], [-10, 2], [-4, 140], [142, 144]],
    /* 45 */ [[-124, -64], [-2, 30], [40, 47], [53, 135], [141, 145]],
    /* 40 */ [[-124, -71], [-9, 3], [8, 18], [20, 28], [27, 50], [53, 122], [125, 130], [139, 142]],
    /* 35 */ [[-121, -77], [-9, -1], [-6, 11], [27, 44], [46, 120], [126, 129], [132, 140]],
    /* 30 */ [[-117, -81], [-10, 33], [35, 50], [50, 122], [130, 133]],
    /* 25 */ [[-114, -98], [-82, -80], [-15, 35], [35, 56], [57, 67], [68, 121]],
    /* 20 */ [[-106, -97], [-85, -74], [-17, 37], [39, 59], [68, 90], [92, 110], [120, 121]],
    /* 15 */ [[-104, -87], [-17, 40], [42, 52], [73, 86], [95, 108], [120, 123]],
    /* 10 */ [[-92, -83], [-17, 44], [44, 51], [74, 80], [98, 109], [122, 126]],
    /*  5 */ [[-83, -60], [-13, 48], [77, 81], [98, 104], [122, 126]],
    /*  0 */ [[-80, -50], [-8, 42], [95, 104], [109, 118], [120, 125]],
    /* -5 */ [[-80, -35], [9, 40], [100, 106], [110, 116], [120, 123], [132, 150]],
    /*-10 */ [[-80, -35], [12, 40], [105, 115], [140, 150]],
    /*-15 */ [[-77, -37], [13, 40], [44, 50], [130, 142]],
    /*-20 */ [[-75, -39], [12, 37], [44, 50], [122, 146]],
    /*-25 */ [[-70, -41], [14, 35], [43, 48], [114, 152]],
    /*-30 */ [[-71, -48], [15, 32], [114, 153]],
    /*-35 */ [[-72, -52], [18, 28], [115, 130], [137, 151]],
    /*-40 */ [[-73, -57], [140, 150], [174, 178]],
    /*-45 */ [[-73, -63], [145, 148], [170, 176]],
    /*-50 */ [[-75, -66], [167, 171]],
    /*-55 */ [[-74, -68]],
  ];
  var QUAKES = [
    { lat: 37.8, lon: 142.0, m: 5.1, place: "Япония", h: 2 },
    { lat: -23.5, lon: -70.5, m: 5.4, place: "Чили", h: 3 },
    { lat: -2.1, lon: 121.5, m: 6.2, place: "Индонезия", h: 7 },
    { lat: 60.2, lon: -152.9, m: 3.8, place: "Аляска", h: 1 },
    { lat: 63.9, lon: -22.4, m: 2.9, place: "Исландия", h: 5 },
    { lat: 38.2, lon: 37.6, m: 4.3, place: "Турция", h: 11 },
    { lat: 35.8, lon: -117.6, m: 3.1, place: "Калифорния", h: 4 },
    { lat: 52.9, lon: 160.2, m: 4.9, place: "Камчатка", h: 9 },
    { lat: -41.4, lon: 174.5, m: 4.6, place: "Новая Зеландия", h: 14 },
    { lat: 16.8, lon: -99.9, m: 5.0, place: "Мексика", h: 6 },
    { lat: -20.1, lon: -174.3, m: 5.6, place: "Тонга", h: 18 },
    { lat: -15.4, lon: -74.9, m: 4.1, place: "Перу", h: 21 },
    { lat: 9.6, lon: 126.2, m: 6.8, place: "Филиппины", h: 16 },
  ];
  var ZONES = [
    { lat: 36, lon: 141, place: "Япония" }, { lat: -33, lon: -72, place: "Чили" }, { lat: -6, lon: 130, place: "Индонезия" },
    { lat: 51, lon: 178, place: "Алеуты" }, { lat: 28, lon: 84, place: "Непал" }, { lat: 37, lon: 71, place: "Памир" },
    { lat: -18, lon: 168, place: "Вануату" }, { lat: 14, lon: -91, place: "Гватемала" }, { lat: 54, lon: 161, place: "Камчатка" },
  ];
  var HOME = { lat: 55.75, lon: 37.6 };

  function clamp(v, a, b) { return v < a ? a : v > b ? b : v; }
  function eo(u) { u = clamp(u, 0, 1); return 1 - Math.pow(1 - u, 3); }
  function eio(u) { u = clamp(u, 0, 1); return u < 0.5 ? 4 * u * u * u : 1 - Math.pow(-2 * u + 2, 3) / 2; }
  function mapX(lon) { return MX + (lon + 180) / 360 * MW; }
  function mapY(lat) { return MY + (LAT0 - lat) / (LAT0 - LAT1) * MH; }
  function hoursTxt(h) { if (h < 1) return "только что"; var m = h % 10; return h + (m === 1 && h !== 11 ? " час" : m >= 2 && m <= 4 && (h < 12 || h > 14) ? " часа" : " часов") + " назад"; }
  function hoursShort(h) { return h < 1 ? "только что" : h + " ч назад"; }
  function radius(m) { return 5 + (m - 2.5) * 6.5; }   // stronger = wider
  function period(m) { return 1.1 + m * 0.42; }         // stronger = slower, deeper beat

  // globe projection (used by the egg): returns screen x, y and depth z
  function globe(lat, lon, lon0, tilt, R, cx, cy) {
    var la = lat * D2R, lo = (lon - lon0) * D2R;
    var x = Math.cos(la) * Math.sin(lo), y = Math.sin(la), z = Math.cos(la) * Math.cos(lo);
    var y2 = y * Math.cos(tilt) - z * Math.sin(tilt), z2 = y * Math.sin(tilt) + z * Math.cos(tilt);
    return { x: cx + R * x, y: cy - R * y2, z: z2 };
  }

  function dottedRing(g, x, y, r, col, a) {
    var n = Math.max(8, Math.round(r * 2 * Math.PI / 4));
    g.globalAlpha = a; g.fillStyle = col;
    for (var i = 0; i < n; i++) { var th = i / n * Math.PI * 2; g.beginPath(); g.arc(x + Math.cos(th) * r, y + Math.sin(th) * r, 0.95, 0, Math.PI * 2); g.fill(); }
    g.globalAlpha = 1;
  }

  W.push({
    id: "10", title: "Пульс Земли", size: "4x2",
    about: "Карта мира из точек: каждое землетрясение последних суток (USGS) расходится кольцами на своём месте — чем сильнее, тем шире. Касание кольца — магнитуда и место.",
    egg: "Пять касаний по своему городу подряд — карта сворачивается в глобус, поворачивается к тебе твоей стороной, над городом загорается маяк, и глобус разворачивается обратно в карту.",
    controls: [
      { type: "button", label: "Новое землетрясение", on: function (s, t) {
        var z = ZONES[Math.floor(Math.random() * ZONES.length)];
        var q = { lat: z.lat + (Math.random() - 0.5) * 4, lon: z.lon + (Math.random() - 0.5) * 4, m: Math.round((5.6 + Math.random() * 1.4) * 10) / 10, place: z.place, h: 0, born: t, ph: 0 };
        s.q.push(q); if (s.q.length > 16) s.q.shift();
        s.info = { q: q, t: t }; haptic();
      } },
    ],
    init: function (s) {
      s.land = []; s.sea = [];
      for (var r = 0; r < LAND.length; r++) {
        var lat = LAT0 - r * STEP - STEP / 2;
        for (var lon = -180 + STEP / 2; lon < 180; lon += STEP) {
          var on = false;
          for (var k = 0; k < LAND[r].length; k++) if (lon >= LAND[r][k][0] && lon <= LAND[r][k][1]) on = true;
          (on ? s.land : s.sea).push({ lat: lat, lon: lon, x: mapX(lon), y: mapY(lat), d: Math.abs(mapX(lon) - 270) / 270 });
        }
      }
      s.q = QUAKES.map(function (q, i) { return { lat: q.lat, lon: q.lon, m: q.m, place: q.place, h: q.h, born: -99, ph: (i * 0.37) % 1 }; });
      s.info = null; s.homeTaps = []; s.egg = null; s.eggEnd = -99; s.touch = [];
    },
    frame: function (s, g, t, dt) {
      var egg = s.egg, e = egg ? t - egg.t0 : 0;
      if (egg && e > 4.8) { s.egg = null; s.eggEnd = t; egg = null; }
      // roll: 0 = flat map, 1 = globe
      var roll = 0, lon0 = 37.6, tilt = 0, R = 98, gcx = 270, gcy = 136, beacon = 0;
      if (egg) {
        roll = e < 1.3 ? eio(e / 1.3) : e < 3.7 ? 1 : 1 - eio((e - 3.7) / 1.1);
        lon0 = -150 + (37.6 + 150) * eio((e - 0.3) / 1.9);           // spins round to face your side
        tilt = 0.62 * eio((e - 0.6) / 1.5);                          // and leans so your latitude faces you
        R = 98 * (1 + 0.12 * eio((e - 2.0) / 0.8) * (1 - eio((e - 3.4) / 0.4)));   // flies a touch closer for the beacon
        if (e > 2.1) beacon = clamp((e - 2.1) / 0.25, 0, 1) * (1 - clamp((e - 3.4) / 0.4, 0, 1));
        if (e > 2.1 && !egg.hit) { egg.hit = true; haptic(); }
      }
      function place(p, fadeBack) {
        if (roll <= 0) return { x: p.x, y: p.y, a: 1 };
        var gp = globe(p.lat, p.lon, lon0, tilt, R, gcx, gcy);
        var d = p.d !== undefined ? p.d : Math.abs(p.x - 270) / 270;
        var b = clamp(roll * 1.5 - d * 0.5, 0, 1); b = eio(b);       // the edges roll in last
        var a = gp.z < 0 ? 1 - b * (fadeBack ? 0.85 : 1) : 1;
        return { x: p.x + (gp.x - p.x) * b, y: p.y + (gp.y - p.y) * b, a: a, z: gp.z, b: b };
      }

      // globe body (egg): offset shadow + soft highlight
      if (roll > 0.05) {
        var ga = eio((roll - 0.05) / 0.6);
        g.globalAlpha = ga;
        g.fillStyle = "rgba(0,0,0,0.6)"; g.beginPath(); g.arc(gcx + 7, gcy + 9, R, 0, Math.PI * 2); g.fill();
        g.fillStyle = C.open; g.beginPath(); g.arc(gcx, gcy, R, 0, Math.PI * 2); g.fill();
        g.strokeStyle = C.line; g.lineWidth = 1; g.stroke();
        g.globalAlpha = 1;
      }
      // ocean dots
      for (var i = 0; i < s.sea.length; i += 1) {
        var p = place(s.sea[i], false); if (p.a <= 0.02) continue;
        g.globalAlpha = p.a; g.fillStyle = C.seat; g.beginPath(); g.arc(p.x, p.y, 1, 0, Math.PI * 2); g.fill();
      }
      // land dots
      for (var j = 0; j < s.land.length; j++) {
        var lp = place(s.land[j], true); if (lp.a <= 0.02) continue;
        g.globalAlpha = lp.a;
        g.fillStyle = roll > 0 && lp.z > 0.55 && lp.b > 0.9 ? "#565a62" : C.faint;
        g.beginPath(); g.arc(lp.x, lp.y, 2.2, 0, Math.PI * 2); g.fill();
      }
      g.globalAlpha = 1;
      if (roll > 0.05) { // soft highlight + sharp glint on the globe
        var gk = eio((roll - 0.3) / 0.7);
        g.fillStyle = "rgba(241,239,233," + 0.06 * gk + ")"; g.beginPath(); g.arc(gcx - R * 0.35, gcy - R * 0.4, R * 0.45, 0, Math.PI * 2); g.fill();
        g.fillStyle = "rgba(255,255,255," + 0.85 * gk + ")"; g.beginPath(); g.arc(gcx - R * 0.48, gcy - R * 0.55, 2.6, 0, Math.PI * 2); g.fill();
      }

      // quakes
      for (var n = 0; n < s.q.length; n++) {
        var q = s.q[n], qp = place({ lat: q.lat, lon: q.lon, x: mapX(q.lon), y: mapY(q.lat) }, false);
        if (qp.a <= 0.02) continue;
        var col = q.m >= 5 ? C.red : C.fg, age = clamp(1 - q.h / 30, 0.35, 1), rr = radius(q.m) * (roll > 0 ? 1 - 0.5 * roll : 1);
        var per = period(q.m);
        for (var ring = 0; ring < 2; ring++) {
          var ph = ((t / per + q.ph + ring * 0.5) % 1);
          dottedRing(g, qp.x, qp.y, 2 + rr * eo(ph), col, 0.75 * (1 - ph) * (1 - ph) * age * qp.a);
        }
        if (t - q.born < 2.6) { // big first pulse for a fresh quake
          var fb = (t - q.born) / 2.6;
          dottedRing(g, qp.x, qp.y, 4 + rr * 3.2 * eo(fb), col, 0.9 * (1 - fb) * qp.a);
          dottedRing(g, qp.x, qp.y, 2 + rr * 2.0 * eo(fb), col, 0.6 * (1 - fb) * qp.a);
        }
        if (s.info && s.info.q === q && t - s.info.t < 0.8) { var ft = (t - s.info.t) / 0.8; dottedRing(g, qp.x, qp.y, 3 + rr * 1.6 * eo(ft), C.fg, (1 - ft) * qp.a); }
        g.globalAlpha = qp.a * (0.6 + 0.4 * age); g.fillStyle = col; g.beginPath(); g.arc(qp.x, qp.y, 2.1, 0, Math.PI * 2); g.fill(); g.globalAlpha = 1;
      }

      // you: a dim ring at Moscow
      var hp = place({ lat: HOME.lat, lon: HOME.lon, x: mapX(HOME.lon), y: mapY(HOME.lat) }, false);
      g.globalAlpha = hp.a; g.strokeStyle = C.dim; g.lineWidth = 1;
      g.beginPath(); g.arc(hp.x, hp.y, 4.5 + 0.6 * Math.sin(t * 2), 0, Math.PI * 2); g.stroke();
      g.fillStyle = C.dim; g.beginPath(); g.arc(hp.x, hp.y, 1.3, 0, Math.PI * 2); g.fill(); g.globalAlpha = 1;
      for (var tt = s.touch.length - 1; tt >= 0; tt--) {
        var to = s.touch[tt], ta = (t - to.t) / 0.6; if (ta > 1) { s.touch.splice(tt, 1); continue; }
        dottedRing(g, to.x, to.y, 3 + 12 * eo(ta), to.home ? C.fg : C.dim, 0.7 * (1 - ta));
      }
      // home-tap progress (quiet hint: dots under the ring)
      if (!egg && s.homeTaps.length > 1 && t - s.homeTaps[s.homeTaps.length - 1] < 2.5) {
        for (var ht = 0; ht < s.homeTaps.length; ht++) { g.fillStyle = C.dim; g.beginPath(); g.arc(hp.x - 8 + ht * 4, hp.y + 10, 0.9, 0, Math.PI * 2); g.fill(); }
      }

      // beacon over your city (egg climax)
      if (beacon > 0) {
        var bx = hp.x, by = hp.y;
        for (var bl = 0; bl < 5; bl++) {
          g.strokeStyle = "rgba(241,239,233," + (0.5 - bl * 0.09) * beacon + ")"; g.lineWidth = 1 + bl * 2.2;
          g.beginPath(); g.moveTo(bx, by); g.lineTo(bx, by - (by - 6) * eo(beacon)); g.stroke();
        }
        var rp = ((t - egg.t0 - 2.1) / 0.9) % 1;
        g.strokeStyle = "rgba(255,59,65," + 0.8 * (1 - rp) * beacon + ")"; g.lineWidth = 1.5;
        g.beginPath(); g.ellipse(bx, by, 4 + 26 * eo(rp), (4 + 26 * eo(rp)) * 0.4, 0, 0, Math.PI * 2); g.stroke();
        g.fillStyle = "rgba(255,255,255," + beacon + ")"; g.beginPath(); g.arc(bx, by, 3.2, 0, Math.PI * 2); g.fill();
        if (e < 2.45) { g.fillStyle = "rgba(241,239,233," + 0.18 * (1 - (e - 2.1) / 0.35) + ")"; g.fillRect(0, 0, 540, 260); }
      }

      // header
      var big = 0; for (var b2 = 0; b2 < s.q.length; b2++) big = Math.max(big, s.q[b2].m);
      g.globalAlpha = 1 - roll;
      label(g, "сутки · " + s.q.length + " толчков", 16, 22, C.dim, 10);
      label(g, "макс M " + big.toFixed(1).replace(".", ","), 524, 22, C.dim, 10, "right");
      g.globalAlpha = 1;

      // info box
      if (s.info && t - s.info.t < 3) {
        var iq = s.info.q, a2 = clamp(Math.min((t - s.info.t) / 0.15, (3 - (t - s.info.t)) / 0.35), 0, 1);
        var txt = "M " + iq.m.toFixed(1).replace(".", ",") + " · " + iq.place + " · " + hoursShort(iq.h);
        var w = txt.length * 6.1 + 18, x0 = clamp(mapX(iq.lon) - w / 2, 14, 526 - w), y0 = mapY(iq.lat) > 130 ? mapY(iq.lat) - 46 : mapY(iq.lat) + 18;
        g.globalAlpha = a2 * (1 - roll); g.fillStyle = C.seat; g.strokeStyle = C.line; g.lineWidth = 1;
        g.beginPath(); if (g.roundRect) g.roundRect(x0, y0, w, 24, 8); else g.rect(x0, y0, w, 24); g.fill(); g.stroke();
        label(g, txt, x0 + 9, y0 + 16, iq.m >= 5 ? C.red : C.fg, 10);
        g.globalAlpha = 1;
      }
    },
    tap: function (s, x, y, t) {
      if (s.egg) return;
      var hx = mapX(HOME.lon), hy = mapY(HOME.lat);
      var best = null, bd = 18;
      for (var i = 0; i < s.q.length; i++) { var d = Math.hypot(mapX(s.q[i].lon) - x, mapY(s.q[i].lat) - y); if (d < bd) { bd = d; best = s.q[i]; } }
      var dh = Math.hypot(hx - x, hy - y);
      haptic();
      if (dh < 14 && (!best || dh < bd)) {
        if (s.homeTaps.length && t - s.homeTaps[s.homeTaps.length - 1] > 1.5) s.homeTaps = [];
        s.homeTaps.push(t); s.touch.push({ x: hx, y: hy, t: t, home: true });
        if (s.homeTaps.length >= 5 && t - s.eggEnd > 5) { s.homeTaps = []; this.triggerEgg(s, t); }
        return;
      }
      s.homeTaps = [];
      if (best) { s.info = { q: best, t: t }; return; }
      s.touch.push({ x: x, y: y, t: t });
    },
    triggerEgg: function (s, t) { if (s.egg) return; s.egg = { t0: t, hit: false }; s.info = null; s.homeTaps = []; },
  });
})();
