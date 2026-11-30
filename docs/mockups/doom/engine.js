// "Подвал": a corridor shooter. Tilt to strafe, tap to shoot. No DOM here.
// The corridor is x = -1..1, y = -0.8 (ceiling)..0.8 (floor), z = distance ahead.
// Every picture is a painter's list of flat paths, so a widget document can draw it the same way.
var W = 544, CX = 272, CY = 250, F = 272, NEAR = 0.55, FAR = 9, SLOTS = 48;

function makeGame(seed) {
  var g = { x: 0, dist: 0, t: 0, flash: 0, hurt: 0, hp: 3, score: 0, mob: [], seed: seed || 7, idle: 9, tilt: 0 };
  for (var i = 0; i < 3; i++) g.mob.push(spawn(g, 3.4 + i * 2.2));
  return g;
}
function rnd(g) { g.seed = (g.seed * 16807) % 2147483647; return g.seed / 2147483647; }
function spawn(g, z) { return { x: (rnd(g) - 0.5) * 1.3, z: z, dead: 0, ph: rnd(g) * 6 }; }

function step(g, dt) {
  g.t += dt; g.idle += dt;
  // Nobody at the controls: the widget plays itself, to show what it does.
  if (g.idle > 1.5) {
    var near = nearest(g);
    g.tilt = near ? Math.max(-0.7, Math.min(0.7, near.x)) : 0;
    if (near && near.z < 3.2 && g.flash <= 0 && Math.abs(g.x - near.x) < 0.12) shoot(g);
  }
  g.x += (g.tilt - g.x) * Math.min(1, dt * 7);
  g.dist += dt * 0.9;
  g.flash = Math.max(0, g.flash - dt);
  g.hurt = Math.max(0, g.hurt - dt);
  for (var i = 0; i < g.mob.length; i++) {
    var m = g.mob[i];
    if (m.dead > 0) { m.dead += dt; if (m.dead > 0.5) g.mob[i] = spawn(g, 7.5); continue; }
    m.z -= dt * 1.25;
    if (m.z < 0.75) {
      // It reached you: dodged if you leaned far enough aside.
      if (Math.abs(m.x - g.x) < 0.4) { g.hp--; g.hurt = 0.45; if (g.hp <= 0) { g.hp = 3; g.score = 0; } }
      g.mob[i] = spawn(g, 7.5);
    }
  }
}
function nearest(g) {
  var best = null;
  g.mob.forEach(function (m) { if (!m.dead && (!best || m.z < best.z)) best = m; });
  return best;
}
function shoot(g) {
  if (g.flash > 0) return;
  g.flash = 0.18;
  var hit = null;
  g.mob.forEach(function (m) { if (!m.dead && Math.abs(m.x - g.x) < 0.3 && (!hit || m.z < hit.z)) hit = m; });
  if (hit) { hit.dead = 0.001; g.score++; }
}

// ---------- drawing helpers ----------
function Pic() { this.list = []; }
Pic.prototype.add = function (fill, d) {
  var last = this.list[this.list.length - 1];
  if (last && last.f === fill) last.d += d; else this.list.push({ f: fill, d: d });
};
function n(v) { return Math.round(v * 10) / 10; }
function dot(x, y, r) { return 'M' + n(x - r) + ' ' + n(y) + 'a' + n(r) + ' ' + n(r) + ' 0 1 0 ' + n(2 * r) + ' 0a' + n(r) + ' ' + n(r) + ' 0 1 0 ' + n(-2 * r) + ' 0'; }
function rect(x, y, w, h) { return 'M' + n(x) + ' ' + n(y) + 'h' + n(w) + 'v' + n(h) + 'h' + n(-w) + 'z'; }
function poly(p) { return 'M' + p.map(function (q) { return n(q[0]) + ' ' + n(q[1]); }).join('L') + 'z'; }
function pr(g, x, y, z) { var s = F / z; return [CX + (x - g.x) * s, CY + y * s]; }
function hex(a, b, k) {
  k = Math.max(0, Math.min(1, k));
  var o = '#';
  for (var i = 1; i < 7; i += 2) {
    var v = Math.round(parseInt(a.substr(i, 2), 16) * (1 - k) + parseInt(b.substr(i, 2), 16) * k);
    o += (v < 16 ? '0' : '') + v.toString(16);
  }
  return o;
}
function sprite(pic, rows, cx, cy, cell, colours, round) {
  var h = rows.length, w = rows[0].length, byC = {};
  for (var y = 0; y < h; y++) for (var x = 0; x < w; x++) {
    var ch = rows[y][x];
    if (!colours[ch]) continue;
    var px = cx + (x - w / 2 + 0.5) * cell, py = cy + (y - h / 2 + 0.5) * cell;
    byC[colours[ch]] = (byC[colours[ch]] || '') + (round ? dot(px, py, cell * 0.43) : rect(px - cell / 2, py - cell / 2, cell + 0.6, cell + 0.6));
  }
  for (var c in byC) pic.add(c, byC[c]);
}
// A burst where a monster was.
function burst(pic, x, y, size, age, colour) {
  var d = '', k = age / 0.5;
  for (var i = 0; i < 18; i++) {
    var a = i * 2.4, r = size * (0.2 + k * (0.7 + (i % 3) * 0.25));
    d += dot(x + Math.cos(a) * r, y + Math.sin(a) * r + k * k * size * 0.5, size * 0.07 * (1 - k) + 1);
  }
  pic.add(colour, d);
}
var DIGITS = ['111101101101111', '010110010010111', '111001111100111', '111001111001111', '101101111001001',
  '111100111001111', '111100111101111', '111001001001001', '111101111101111', '111101111001111'];
function number(pic, value, x, y, cell, colour, round) {
  var s = String(value), d = '';
  for (var i = 0; i < s.length; i++) for (var k = 0; k < 15; k++) if (DIGITS[+s[i]][k] === '1') {
    var px = x + (i * 4 + k % 3) * cell, py = y + Math.floor(k / 3) * cell;
    d += round ? dot(px, py, cell * 0.42) : rect(px - cell / 2, py - cell / 2, cell, cell);
  }
  pic.add(colour, d);
}
function mobsFarFirst(g) { return g.mob.slice().sort(function (a, b) { return b.z - a.z; }); }

// ---------- A: dots ----------
var SKULL = [
  '...rrrrr...', '.rrrrrrrrr.', 'rrrrrrrrrrr', 'rr..rrr..rr', 'rr..rrr..rr', 'rrrrrrrrrrr',
  '.rrrr.rrrr.', '..rrrrrrr..', '..r.r.r.r..', '..r.r.r.r..'];
function drawDots(g) {
  var p = new Pic();
  p.add('#08080A', rect(0, 0, W, W));
  var off = g.dist % 0.5;
  for (var k = 17; k >= 0; k--) {
    var z = NEAR + k * 0.5 - off + 0.25;
    if (z < NEAR) continue;
    var fade = (z - NEAR) / (FAR - NEAR), frame = ((k + Math.floor(g.dist / 0.5)) % 4) === 0;
    var d = '', u, q, r = Math.max(0.9, 5.2 / z);
    for (u = 0; u <= 8; u++) {
      var y = -0.8 + u * 0.2;
      q = pr(g, -1, y, z); d += dot(q[0], q[1], r);
      q = pr(g, 1, y, z); d += dot(q[0], q[1], r);
    }
    p.add(hex(frame ? '#FFFFFF' : '#8A8A93', '#16161A', fade), d);
    d = '';
    for (u = 1; u < 8; u++) {
      var x = -1 + u * 0.25;
      q = pr(g, x, 0.8, z); d += dot(q[0], q[1], r * 0.75);
      if (frame) { q = pr(g, x, -0.8, z); d += dot(q[0], q[1], r * 0.75); }
    }
    p.add(hex(frame ? '#C9C9D0' : '#55555E', '#101013', fade), d);
  }
  [[-0.8, "#F4F4F5"], [0.8, "#F4F4F5"], [0, "#4A4A52"]].forEach(function (rail) {
    for (var j = 0; j < 44; j++) {
      var rz = NEAR * Math.pow(1.065, j + 1 - (g.dist / 0.06) % 1);
      var a = pr(g, -1, rail[0], rz), b = pr(g, 1, rail[0], rz), rr = Math.max(0.8, 4.2 / rz);
      p.add(hex(rail[1], "#141418", (rz - NEAR) / (FAR - NEAR)), dot(a[0], a[1], rr) + dot(b[0], b[1], rr));
    }
  });
  mobsFarFirst(g).forEach(function (m) {
    var bob = Math.sin(g.t * 6 + m.ph) * 0.04, q = pr(g, m.x, 0.2 + bob, m.z), size = F * 1.15 / m.z;
    if (m.dead) { burst(p, q[0], q[1], size, m.dead, '#FF4533'); return; }
    // A black halo keeps the monster apart from the wall dots behind it.
    p.add('#08080A', dot(q[0], q[1], size * 0.56));
    var c = hex('#FF4533', '#3A1512', (m.z - 2) / 6);
    sprite(p, SKULL, q[0], q[1], size / 11, { r: c }, true);
  });
  var kick = g.flash * 90;
  if (g.flash > 0.08) p.add('#FFFFFF', dot(CX, 424 + kick, 22) + dot(CX - 34, 436, 7) + dot(CX + 34, 436, 7) + dot(CX, 390, 7));
  sprite(p, ['..ww.ww..', '..wg.gw..', '..wg.gw..', '..wg.gw..', '.wwgwgww.', 'wwwgwgwww', 'wwwwwwwww', 'wwwwwwwww'], CX, 488 + kick, 13, { w: '#F4F4F5', g: '#6E6E77' }, true);
  p.add('#F4F4F5', dot(CX, CY - 14, 3) + dot(CX, CY + 14, 3) + dot(CX - 14, CY, 3) + dot(CX + 14, CY, 3));
  number(p, g.score, 36, 38, 9, '#F4F4F5', true);
  for (var i = 0; i < 3; i++) p.add(i < g.hp ? '#FF4533' : '#2A2A30', dot(508 - i * 30, 46, 9));
  if (g.hurt > 0) p.add('#FF4533', 'M0 0H544V544H0Z M26 26V518H518V26Z');
  return p.list;
}

// ---------- B: hell, flat shapes ----------
function demon(p, x, y, s, shade, t) {
  var skin = hex('#E8552B', '#2A0907', shade), dark = hex('#8E1F14', '#1C0605', shade), horn = hex('#F3D9A4', '#3A1B12', shade);
  var pt = function (a, b) { return [x + a * s, y + b * s]; };
  p.add(horn, poly([pt(-0.34, -0.3), pt(-0.6, -0.72), pt(-0.12, -0.42)]) + poly([pt(0.34, -0.3), pt(0.6, -0.72), pt(0.12, -0.42)]));
  var w = Math.sin(t * 7) * 0.05;
  p.add(dark, poly([pt(-0.4, 0.05), pt(-0.7, 0.25 + w), pt(-0.62, 0.55 + w), pt(-0.3, 0.3)]) + poly([pt(0.4, 0.05), pt(0.7, 0.25 - w), pt(0.62, 0.55 - w), pt(0.3, 0.3)]));
  p.add(skin, poly([pt(-0.3, -0.44), pt(0.3, -0.44), pt(0.46, -0.1), pt(0.34, 0.42), pt(0.14, 0.58), pt(-0.14, 0.58), pt(-0.34, 0.42), pt(-0.46, -0.1)]));
  p.add(hex('#FFE45C', '#4A2A10', shade), dot(x, y - 0.12 * s, 0.17 * s));
  p.add('#1A0403', rect(x - 0.025 * s, y - 0.25 * s, 0.05 * s, 0.26 * s));
  p.add('#1A0403', poly([pt(-0.24, 0.18), pt(0.24, 0.18), pt(0.14, 0.4), pt(-0.14, 0.4)]));
  p.add(horn, poly([pt(-0.18, 0.18), pt(-0.12, 0.28), pt(-0.06, 0.18)]) + poly([pt(0.06, 0.18), pt(0.12, 0.28), pt(0.18, 0.18)]));
}
function drawHell(g) {
  var p = new Pic();
  p.add('#120304', rect(0, 0, W, W));
  var off = g.dist % 1, first = Math.floor(g.dist);
  for (var k = 8; k >= 0; k--) {
    var z0 = Math.max(NEAR * 0.7, k - off + 0.3), z1 = k + 1 - off + 0.3;
    if (z1 <= z0) continue;
    var fade = Math.min(1, (z0 - 0.5) / 7), odd = (k + first) % 2;
    var a = pr(g, -1, -0.8, z0), b = pr(g, -1, -0.8, z1), c = pr(g, -1, 0.8, z1), d = pr(g, -1, 0.8, z0);
    var e = pr(g, 1, -0.8, z0), f = pr(g, 1, -0.8, z1), h = pr(g, 1, 0.8, z1), i = pr(g, 1, 0.8, z0);
    p.add(hex(odd ? '#A8301E' : '#842316', '#160405', fade), poly([a, b, c, d]) + poly([e, f, h, i]));
    p.add(hex(odd ? '#4A2A22' : '#361D18', '#130404', fade), poly([d, c, h, i]));
    p.add(hex(odd ? '#2A0F0D' : '#220B0A', '#100303', fade), poly([a, b, f, e]));
    // A rib at the far end of each segment, and a lamp on every other one.
    var z2 = z1 - 0.09;
    p.add(hex('#3A0D09', '#130304', fade), poly([pr(g, -1, -0.8, z2), pr(g, -1, -0.8, z1), pr(g, -1, 0.8, z1), pr(g, -1, 0.8, z2)]) +
      poly([pr(g, 1, -0.8, z2), pr(g, 1, -0.8, z1), pr(g, 1, 0.8, z1), pr(g, 1, 0.8, z2)]));
    if (odd) {
      var lz = (z0 + z1) / 2, glow = hex('#FFB13B', '#2A0A06', fade);
      var l = pr(g, -0.99, -0.3, lz), r = pr(g, 0.99, -0.3, lz);
      p.add(glow, dot(l[0], l[1], 14 / lz) + dot(r[0], r[1], 14 / lz));
    }
  }
  mobsFarFirst(g).forEach(function (m) {
    var q = pr(g, m.x, 0.16 + Math.sin(g.t * 5 + m.ph) * 0.05, m.z), size = F * 1.15 / m.z;
    if (m.dead) { burst(p, q[0], q[1], size, m.dead, '#FF7A33'); return; }
    var fl = pr(g, m.x, 0.8, m.z);
    p.add('#1A0705', poly([[fl[0] - size * 0.4, fl[1]], [fl[0], fl[1] - size * 0.07], [fl[0] + size * 0.4, fl[1]], [fl[0], fl[1] + size * 0.07]]));
    demon(p, q[0], q[1], size, Math.max(0, (m.z - 2) / 6), g.t + m.ph);
  });
  var kick = g.flash * 110, y = 430 + kick;
  if (g.flash > 0.08) {
    var star = [];
    for (var s = 0; s < 16; s++) { var rr = s % 2 ? 26 : 66, an = s * Math.PI / 8; star.push([CX + Math.cos(an) * rr, y - 18 + Math.sin(an) * rr]); }
    p.add('#FFB13B', poly(star)); p.add('#FFF3C4', dot(CX, y - 18, 24));
  }
  p.add('#26262C', poly([[236, y], [308, y], [328, 560], [216, 560]]));
  p.add('#55555E', poly([[244, y], [268, y], [262, 560], [232, 560]]) + poly([[276, y], [300, y], [312, 560], [282, 560]]));
  p.add('#0B0B0D', dot(256, y + 4, 9) + dot(288, y + 4, 9));
  p.add('#C9764A', poly([[160, 560], [186, 500], [240, 486], [236, 560]]) + poly([[384, 560], [358, 500], [304, 486], [308, 560]]));
  number(p, g.score, 36, 36, 10, '#FFE45C', false);
  for (var j = 0; j < 3; j++) p.add(j < g.hp ? '#FF4533' : '#3A1512', rect(494 - j * 34, 34, 24, 24));
  if (g.hurt > 0) p.add('#FF2A1F', 'M0 0H544V544H0Z M34 34V510H510V34Z');
  return p.list;
}

// ---------- C: retro pixels ----------
var BLOB = [
  '....gggg....', '..gggggggg..', '.gggggggggg.', '.gwwggggwwg.', 'ggwkggggkwgg', 'gggggggggggg',
  'ggkkkkkkkkgg', 'ggkwkwkwkkgg', 'gggkkkkkkggg', '.gggggggggg.', '.gg.gg.gg.g.', '.d..d...d...'];
function snap(v) { return Math.round(v / 8) * 8; }
function drawRetro(g) {
  var p = new Pic();
  p.add('#14121C', rect(0, 0, W, W));
  var off = g.dist % 0.5, first = Math.floor(g.dist / 0.5);
  var px = function (x, y, z) { var q = pr(g, x, y, z); return [snap(q[0]), snap(q[1])]; };
  for (var k = 15; k >= 0; k--) {
    var z0 = Math.max(NEAR * 0.7, k * 0.5 - off + 0.45), z1 = k * 0.5 - off + 0.95;
    if (z1 <= z0) continue;
    var fade = Math.min(1, (z0 - 0.5) / 6.5), col = k + first;
    var floor = poly([px(-1, 0.8, z0), px(-1, 0.8, z1), px(1, 0.8, z1), px(1, 0.8, z0)]);
    p.add(hex(col % 2 ? '#4C4A5C' : '#393746', '#14121C', fade), floor);
    p.add(hex('#232130', '#14121C', fade), poly([px(-1, -0.8, z0), px(-1, -0.8, z1), px(1, -0.8, z1), px(1, -0.8, z0)]));
    var mortar = '', brick = ['', '', ''];
    [-1, 1].forEach(function (side) {
      mortar += poly([px(side, -0.8, z0), px(side, -0.8, z1), px(side, 0.8, z1), px(side, 0.8, z0)]);
      for (var row = 0; row < 4; row++) {
        var y0 = -0.8 + row * 0.4, shift = (row % 2) * 0.25, zb = z0 + (z1 - z0) * (shift ? 0.5 : 0.04);
        var ze = z1 - (z1 - z0) * (shift ? 0 : 0.08);
        brick[(col * 7 + row * 3 + (side > 0 ? 1 : 0)) % 3] += poly([px(side, y0 + 0.04, zb), px(side, y0 + 0.04, ze), px(side, y0 + 0.37, ze), px(side, y0 + 0.37, zb)]);
      }
    });
    p.add(hex('#2B2233', '#14121C', fade), mortar);
    ['#8C5A6E', '#7A4A62', '#9C6B76'].forEach(function (c, i) { if (brick[i]) p.add(hex(c, '#14121C', fade), brick[i]); });
  }
  mobsFarFirst(g).forEach(function (m) {
    var q = pr(g, m.x, 0.22 + Math.abs(Math.sin(g.t * 5 + m.ph)) * -0.08, m.z), size = F * 1.1 / m.z, shade = Math.max(0, (m.z - 2) / 6.5);
    if (m.dead) { burst(p, q[0], q[1], size, m.dead, '#9BE35B'); return; }
    sprite(p, BLOB, q[0], q[1], size / 12, { g: hex('#9BE35B', '#1C2418', shade), w: hex('#FFFFFF', '#2A2A30', shade), k: '#101018', d: hex('#5E9E3A', '#16201A', shade) }, false);
  });
  var kick = snap(g.flash * 100);
  if (g.flash > 0.08) sprite(p, ['..y..', '.yyy.', 'yywyy', '.yyy.', '..y..'], CX, 376 + kick, 16, { y: '#FFC93B', w: '#FFFFFF' }, false);
  sprite(p, ['....ll....', '....mm....', '...lmmd...', '...lmmd...', '..llmmdd..', '..ssmmss..', '.sssmmsss.', '.ssssssss.'], CX, 436 + kick, 16,
    { l: '#C9C9D0', m: '#8A8A93', d: '#55555E', s: '#D89A6E' }, false);
  p.add('#0B0A12', rect(0, 476, W, 68));
  p.add('#3A3750', rect(0, 476, W, 6));
  number(p, g.score, 40, 496, 10, '#FFC93B', false);
  var heart = ['.r.r.', 'rrrrr', 'rrrrr', '.rrr.', '..r..'];
  for (var j = 0; j < 3; j++) sprite(p, heart, 498 - j * 46, 511, 7, { r: j < g.hp ? '#FF4533' : '#33232A' }, false);
  if (g.hurt > 0) p.add('#FF4533', 'M0 0H544V544H0Z M24 24V520H520V24Z');
  return p.list;
}

// A painter's list as a fixed set of holes for the board's template.
function slots(list) {
  var o = {};
  for (var i = 0; i < SLOTS * 2; i++) {
    var s = list[i];
    o['d' + i] = s ? s.d : '';
    o['f' + i] = s ? s.f : 'none';
  }
  return o;
}
if (typeof module !== 'undefined') module.exports = { makeGame: makeGame, step: step, shoot: shoot, drawDots: drawDots, drawHell: drawHell, drawRetro: drawRetro, SLOTS: SLOTS };
