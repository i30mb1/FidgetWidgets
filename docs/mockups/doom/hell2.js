// "Подвал", second sketch: bends, forks with two doors, three monsters. No DOM here.
// Drawn as a painter's list of flat paths, like engine.js.
var CX = 272, CY = 250, F = 272, FAR = 8.5, SLOTS = 220;

function Pic() { this.list = []; }
Pic.prototype.add = function (fill, d) {
  var last = this.list[this.list.length - 1];
  if (last && last.f === fill) last.d += d; else this.list.push({ f: fill, d: d });
};
function n(v) { return Math.round(v * 10) / 10; }
function dot(x, y, r) { return 'M' + n(x - r) + ' ' + n(y) + 'a' + n(r) + ' ' + n(r) + ' 0 1 0 ' + n(2 * r) + ' 0a' + n(r) + ' ' + n(r) + ' 0 1 0 ' + n(-2 * r) + ' 0'; }
function rect(x, y, w, h) { return 'M' + n(x) + ' ' + n(y) + 'h' + n(w) + 'v' + n(h) + 'h' + n(-w) + 'z'; }
function poly(p) { return 'M' + p.map(function (q) { return n(q[0]) + ' ' + n(q[1]); }).join('L') + 'z'; }
function hex(a, b, k) {
  k = Math.max(0, Math.min(1, k));
  var o = '#';
  for (var i = 1; i < 7; i += 2) {
    var v = Math.round(parseInt(a.substr(i, 2), 16) * (1 - k) + parseInt(b.substr(i, 2), 16) * k);
    o += (v < 16 ? '0' : '') + v.toString(16);
  }
  return o;
}
function clamp(v, a, b) { return Math.max(a, Math.min(b, v)); }

// ---------- the world ----------
function curve(s) { return 1.5 * Math.sin(s * 0.42) + 0.8 * Math.sin(s * 0.19 + 1); }
function slope(s) { return 0.63 * Math.cos(s * 0.42) + 0.152 * Math.cos(s * 0.19 + 1); }
// How far the corridor has moved sideways at depth z, seen by someone looking along it.
function bend(g, z) { return curve(g.dist + z) - curve(g.dist) - slope(g.dist) * z; }
function pr(g, x, y, z) { var s = F / z; return [CX + (x + bend(g, z) - g.x) * s, CY + y * s]; }

function makeGame(seed) {
  var g = { x: 0, tilt: 0, dist: 0, t: 0, idle: 9, flash: 0, hurt: 0, heal: 0, hp: 3, score: 0, seed: seed || 5,
    mob: [], balls: [], next: 1.2, kind: 0, fork: 13, enter: 0, zone: 0 };
  return g;
}
function rnd(g) { g.seed = (g.seed * 16807) % 2147483647; return g.seed / 2147483647; }
var KINDS = ['skull', 'imp', 'hulk'];
function monster(g, kind, z) {
  return { kind: kind, x: (rnd(g) - 0.5) * 0.9, base: (rnd(g) - 0.5) * 0.7, z: z, hp: kind === 'hulk' ? 3 : 1,
    dead: 0, hit: 0, ph: rnd(g) * 6, age: 0, throwIn: 1.0 };
}
function hurt(g) { g.hp--; g.hurt = 0.45; if (g.hp <= 0) { g.hp = 3; g.score = 0; } }

function step(g, dt) {
  g.t += dt; g.idle += dt;
  var toFork = g.fork - g.dist;
  if (g.idle > 1.5) autoplay(g, toFork);
  g.x += (g.tilt - g.x) * Math.min(1, dt * 7);
  g.dist += dt * (toFork < 2.2 ? 1.6 : 1.0);
  g.flash = Math.max(0, g.flash - dt);
  g.hurt = Math.max(0, g.hurt - dt);
  g.heal = Math.max(0, g.heal - dt);
  g.enter = Math.max(0, g.enter - dt);
  g.next -= dt;
  // Nobody new walks out right in front of a fork.
  if (g.next <= 0 && g.mob.length < 2 && toFork > 6) {
    g.mob.push(monster(g, KINDS[g.kind++ % 3], 6.8));
    g.next = 2.2;
  }
  if (toFork < 0.7) takeDoor(g);
  for (var i = g.mob.length - 1; i >= 0; i--) {
    var m = g.mob[i];
    m.hit = Math.max(0, m.hit - dt);
    if (m.dead) { m.dead += dt; if (m.dead > 0.55) g.mob.splice(i, 1); continue; }
    m.age += dt;
    if (m.kind === 'skull') { m.z -= dt * 1.5; m.x = m.base * 0.5 + Math.sin(m.age * 3.2 + m.ph) * 0.55; }
    else if (m.kind === 'hulk') { m.z -= dt * 0.75; m.x = m.base * 0.5; }
    else {
      m.x = m.base;
      // The imp keeps its distance and throws; after a while it charges.
      if (m.z > 3.0 || m.age > 6) m.z -= dt * 1.1;
      else {
        m.throwIn -= dt;
        if (m.throwIn <= 0) { g.balls.push({ x: g.x, from: m.x, z: m.z, z0: m.z }); m.throwIn = 1.7; }
      }
    }
    if (m.z < 0.8) {
      if (Math.abs(m.x - g.x) < (m.kind === 'hulk' ? 0.55 : 0.38)) hurt(g);
      g.mob.splice(i, 1);
    }
  }
  for (var j = g.balls.length - 1; j >= 0; j--) {
    var b = g.balls[j];
    b.z -= dt * 3;
    if (b.z < 0.75) { if (Math.abs(b.x - g.x) < 0.3) hurt(g); g.balls.splice(j, 1); }
  }
}
function takeDoor(g) {
  // Left door: a first-aid room. Right door: a horde, for points.
  if (g.x < 0) { g.hp = Math.min(3, g.hp + 1); g.heal = 0.7; g.next = 1.5; }
  else { g.mob.push(monster(g, 'skull', 4.2), monster(g, 'imp', 5.6), monster(g, 'skull', 7)); g.next = 5; }
  g.fork = g.dist + 17;
  g.zone = (g.zone + 1) % 3;
  g.enter = 0.5;
  g.balls = [];
}
function autoplay(g, toFork) {
  if (toFork < 5) { g.tilt = g.hp < 3 ? -0.5 : 0.5; return; }
  var near = null;
  g.mob.forEach(function (m) { if (!m.dead && (!near || m.z < near.z)) near = m; });
  g.tilt = near ? clamp(near.x, -0.65, 0.65) : 0;
  g.balls.forEach(function (b) { if (b.z < 2.2 && Math.abs(b.x - g.tilt) < 0.4) g.tilt = b.x > 0 ? b.x - 0.55 : b.x + 0.55; });
  if (near && near.z < 2.5 && Math.abs(g.x - near.x) < 0.14 && g.flash <= 0) shoot(g);
}
function target(g) {
  var hit = null;
  g.mob.forEach(function (m) {
    if (!m.dead && m.z < 6 && Math.abs(m.x - g.x) < (m.kind === 'hulk' ? 0.48 : 0.32) && (!hit || m.z < hit.z)) hit = m;
  });
  return hit;
}
function shoot(g) {
  if (g.flash > 0) return;
  g.flash = 0.18;
  var hit = target(g);
  if (!hit) return;
  hit.hp--; hit.hit = 0.14;
  if (hit.hp <= 0) { hit.dead = 0.001; g.score += hit.kind === 'hulk' ? 3 : 1; }
  else hit.z += 0.35;
}

// ---------- monsters ----------
// All are drawn in a box about -0.6..0.6 around their centre; `c` fades a colour into the dark.
function skull(p, T, c, m, t) {
  var jaw = (Math.sin(t * 11 + m.ph) + 1) * 0.07, i;
  for (i = 0; i < 4; i++) {
    var w = Math.sin(t * 9 + i * 2) * 0.1, x = -0.3 + i * 0.2;
    p.add(c(i % 2 ? '#FF7A1F' : '#FFB13B'), poly([T(x - 0.14, -0.18), T(x + w, -0.78 + (i % 2) * 0.16), T(x + 0.14, -0.18)]));
  }
  p.add(c('#F4E6C8'), poly([T(-0.24, -0.42), T(0.24, -0.42), T(0.42, -0.22), T(0.42, 0.1), T(0.26, 0.2), T(0.22, 0.3), T(-0.22, 0.3), T(-0.26, 0.2), T(-0.42, 0.1), T(-0.42, -0.22)]));
  p.add('#1A0403', poly([T(-0.34, -0.14), T(-0.07, -0.04), T(-0.12, 0.1), T(-0.3, 0.08)]) + poly([T(0.34, -0.14), T(0.07, -0.04), T(0.12, 0.1), T(0.3, 0.08)]) + poly([T(0, 0.08), T(0.06, 0.19), T(-0.06, 0.19)]));
  p.add(c('#FF4533'), dot(T(-0.18, 0)[0], T(-0.18, 0)[1], T.s * 0.045) + dot(T(0.18, 0)[0], T(0.18, 0)[1], T.s * 0.045));
  p.add('#1A0403', poly([T(-0.2, 0.29), T(0.2, 0.29), T(0.18, 0.34 + jaw), T(-0.18, 0.34 + jaw)]));
  p.add(c('#D9C7A2'), poly([T(-0.2, 0.34 + jaw), T(0.2, 0.34 + jaw), T(0.14, 0.48 + jaw), T(-0.14, 0.48 + jaw)]));
  var teeth = '';
  for (i = -2; i <= 1; i++) teeth += poly([T(i * 0.09, 0.28), T(i * 0.09 + 0.09, 0.28), T(i * 0.09 + 0.045, 0.37)]);
  p.add(c('#FFFFFF'), teeth);
}
function imp(p, T, c, m, t) {
  var up = m.throwIn < 0.45, w = Math.sin(t * 5 + m.ph) * 0.03;
  var skin = c('#E0662B'), dark = c('#9C3A17');
  p.add(dark, poly([T(-0.18, 0.2), T(-0.34, 0.42), T(-0.24, 0.6), T(-0.12, 0.6), T(-0.18, 0.44), T(-0.04, 0.26)]) + poly([T(0.18, 0.2), T(0.34, 0.42), T(0.24, 0.6), T(0.12, 0.6), T(0.18, 0.44), T(0.04, 0.26)]));
  p.add(skin, poly([T(-0.26, -0.14), T(0.26, -0.14), T(0.14, 0.3), T(-0.14, 0.3)]));
  p.add(dark, poly([T(-0.1, -0.02), T(0.1, -0.02), T(0, 0.08)]) + poly([T(-0.08, 0.12), T(0.08, 0.12), T(0, 0.2)]));
  // Arms: one winds up with a fireball.
  p.add(skin, poly([T(-0.24, -0.12), T(-0.5, 0.06 + w), T(-0.46, 0.36 + w), T(-0.38, 0.1), T(-0.2, 0.02)]));
  p.add(skin, up ? poly([T(0.24, -0.12), T(0.52, -0.24), T(0.46, -0.52), T(0.4, -0.26), T(0.2, 0.02)])
    : poly([T(0.24, -0.12), T(0.5, 0.06 - w), T(0.46, 0.36 - w), T(0.38, 0.1), T(0.2, 0.02)]));
  p.add(c('#F3D9A4'), poly([T(-0.18, -0.4), T(-0.46, -0.66), T(-0.28, -0.3)]) + poly([T(0.18, -0.4), T(0.46, -0.66), T(0.28, -0.3)]));
  p.add(skin, poly([T(-0.2, -0.46), T(0.2, -0.46), T(0.28, -0.26), T(0.12, -0.06), T(-0.12, -0.06), T(-0.28, -0.26)]));
  p.add(c('#FFE45C'), poly([T(-0.19, -0.34), T(-0.05, -0.28), T(-0.16, -0.24)]) + poly([T(0.19, -0.34), T(0.05, -0.28), T(0.16, -0.24)]));
  p.add('#1A0403', poly([T(-0.13, -0.19), T(0.13, -0.19), T(0.07, -0.1), T(-0.07, -0.1)]));
  p.add(c('#FFFFFF'), poly([T(-0.1, -0.19), T(-0.07, -0.13), T(-0.04, -0.19)]) + poly([T(0.04, -0.19), T(0.07, -0.13), T(0.1, -0.19)]));
  if (up) {
    var f = T(0.47, -0.62);
    p.add(c('#FF7A1F'), dot(f[0], f[1], T.s * 0.15));
    p.add(c('#FFF3C4'), dot(f[0], f[1], T.s * 0.07));
  }
}
function hulk(p, T, c, m, t) {
  var s = Math.sin(t * 4 + m.ph) * 0.04, white = m.hit > 0;
  var skin = white ? '#FFFFFF' : c('#8E4FA8'), dark = white ? '#E0D0E8' : c('#572C6B'), belly = white ? '#FFFFFF' : c('#C98BC4');
  p.add(dark, rect(T(-0.34, 0.3)[0], T(-0.34, 0.3)[1], T.s * 0.24, T.s * 0.3) + rect(T(0.1, 0.3)[0], T(0.1, 0.3)[1], T.s * 0.24, T.s * 0.3));
  p.add(skin, poly([T(-0.36, -0.36), T(0.36, -0.36), T(0.52, -0.14), T(0.4, 0.4), T(-0.4, 0.4), T(-0.52, -0.14)]));
  p.add(belly, poly([T(-0.22, 0.02), T(0.22, 0.02), T(0.28, 0.22), T(0.16, 0.36), T(-0.16, 0.36), T(-0.28, 0.22)]));
  p.add(dark, poly([T(-0.4, -0.3), T(-0.68, -0.1 + s), T(-0.72, 0.36 + s), T(-0.5, 0.4 + s), T(-0.42, 0.02)]) + poly([T(0.4, -0.3), T(0.68, -0.1 - s), T(0.72, 0.36 - s), T(0.5, 0.4 - s), T(0.42, 0.02)]));
  p.add(c('#F3D9A4'), poly([T(-0.2, -0.42), T(-0.4, -0.58), T(-0.36, -0.34)]) + poly([T(0.2, -0.42), T(0.4, -0.58), T(0.36, -0.34)]));
  p.add(skin, poly([T(-0.2, -0.54), T(0.2, -0.54), T(0.26, -0.22), T(-0.26, -0.22)]));
  var e = T(0, -0.43);
  p.add(c('#FFFFFF'), dot(e[0], e[1], T.s * 0.085));
  p.add('#1A0403', dot(e[0], e[1], T.s * 0.04));
  p.add('#1A0403', poly([T(-0.2, -0.3), T(0.2, -0.3), T(0.14, -0.18), T(-0.14, -0.18)]));
  p.add(c('#FFFFFF'), poly([T(-0.16, -0.18), T(-0.11, -0.28), T(-0.07, -0.18)]) + poly([T(0.07, -0.18), T(0.11, -0.28), T(0.16, -0.18)]));
}
var DRAW = { skull: skull, imp: imp, hulk: hulk };
var SIZE = { skull: 0.9, imp: 1.2, hulk: 1.35 };
var DROP = { skull: -0.05, imp: 0.08, hulk: 0.0 };

function creature(p, m, cx, cy, size, shade, t) {
  var T = function (a, b) { return [cx + a * size, cy + b * size]; };
  T.s = size;
  DRAW[m.kind](p, T, function (col) { return hex(col, '#2A0907', shade); }, m, t);
}
function burst(p, x, y, size, age) {
  var k = age / 0.55, a = '', b = '';
  for (var i = 0; i < 22; i++) {
    var an = i * 2.4, r = size * (0.1 + k * (0.45 + (i % 4) * 0.14)), q = size * 0.09 * (1 - k) + 1.5;
    var px = x + Math.cos(an) * r, py = y + Math.sin(an) * r + k * k * size * 0.45;
    var piece = poly([[px - q, py], [px, py - q * 1.4], [px + q, py + q * 0.4]]);
    if (i % 2) a += piece; else b += piece;
  }
  p.add('#FF7A1F', a);
  p.add('#FFE45C', b);
}

// ---------- the picture ----------
var ZONES = [
  { wall: ['#A8301E', '#842316'], floor: ['#4A2A22', '#361D18'], roof: ['#2A0F0D', '#220B0A'], lamp: '#FFB13B' },
  { wall: ['#5B6B2A', '#47541F'], floor: ['#32301C', '#272515'], roof: ['#17190D', '#12140A'], lamp: '#B8F25C' },
  { wall: ['#2F5578', '#244361'], floor: ['#232C38', '#1A222C'], roof: ['#0E151E', '#0B1018'], lamp: '#6FE0FF' },
];
var DARK = '#100304';

function corridor(p, g, limit) {
  var z = ZONES[g.zone], step = 0.5, off = g.dist % step, first = Math.floor(g.dist / step);
  for (var k = Math.ceil(FAR / step); k >= 0; k--) {
    var z0 = Math.max(0.4, k * step - off + 0.2), z1 = Math.min(limit, k * step - off + 0.2 + step);
    if (z1 <= z0) continue;
    var fade = (z0 - 0.6) / (FAR - 1.5), id = k + first, odd = Math.floor(id / 2) % 2;
    var a = pr(g, -1, -0.8, z0), b = pr(g, -1, -0.8, z1), c = pr(g, -1, 0.8, z1), d = pr(g, -1, 0.8, z0);
    var e = pr(g, 1, -0.8, z0), f = pr(g, 1, -0.8, z1), h = pr(g, 1, 0.8, z1), i = pr(g, 1, 0.8, z0);
    p.add(hex(z.floor[odd], DARK, fade), poly([d, c, h, i]));
    p.add(hex(z.roof[odd], DARK, fade), poly([a, b, f, e]));
    p.add(hex(z.wall[odd], DARK, fade), poly([a, b, c, d]) + poly([e, f, h, i]));
    // A seam between blocks, and a pair of lamps now and then.
    if (id % 2 === 0) {
      var z2 = z0 + (z1 - z0) * 0.18;
      p.add(hex('#240806', DARK, fade), poly([a, pr(g, -1, -0.8, z2), pr(g, -1, 0.8, z2), d]) + poly([e, pr(g, 1, -0.8, z2), pr(g, 1, 0.8, z2), i]));
    }
    if (id % 5 === 0) {
      var lz = (z0 + z1) / 2, l = pr(g, -0.98, -0.32, lz), r = pr(g, 0.98, -0.32, lz);
      p.add(hex(z.lamp, DARK, fade * 0.8), dot(l[0], l[1], 15 / lz) + dot(r[0], r[1], 15 / lz));
    }
  }
}
function doors(p, g, z) {
  var fade = (z - 1.5) / 8, q = function (x, y) { return pr(g, x, y, z); };
  var box = function (x0, y0, x1, y1) { return poly([q(x0, y0), q(x1, y0), q(x1, y1), q(x0, y1)]); };
  var s = F / z;
  p.add(hex('#6A1E14', DARK, fade), box(-1, -0.8, 1, 0.8));
  [-1, 1].forEach(function (side) {
    var chosen = (g.x < 0) === (side < 0), glow = side < 0 ? '#5CF28A' : '#FF4533';
    var x0 = side * 0.5 - 0.34, x1 = side * 0.5 + 0.34;
    p.add(hex(chosen ? glow : '#3A100B', DARK, fade), poly([q(x0 - 0.07, 0.8), q(x0 - 0.07, -0.28), q(side * 0.5, -0.5), q(x1 + 0.07, -0.28), q(x1 + 0.07, 0.8)]));
    p.add('#080202', poly([q(x0, 0.8), q(x0, -0.25), q(side * 0.5, -0.43), q(x1, -0.25), q(x1, 0.8)]));
    var c = q(side * 0.5, 0.05);
    if (side < 0) p.add(hex(glow, DARK, fade * 0.7), rect(c[0] - 0.045 * s, c[1] - 0.14 * s, 0.09 * s, 0.28 * s) + 'M0 0' + rect(c[0] - 0.14 * s, c[1] - 0.045 * s, 0.095 * s, 0.09 * s) + rect(c[0] + 0.045 * s, c[1] - 0.045 * s, 0.095 * s, 0.09 * s));
    else creature(p, { kind: 'skull', ph: 0 }, c[0], c[1] + 0.03 * s, 0.34 * s, fade * 0.7, g.t);
  });
}

function draw(g) {
  var p = new Pic();
  p.add(DARK, rect(0, 0, 544, 544));
  var toFork = g.fork - g.dist, limit = toFork < FAR ? Math.max(0.5, toFork) : FAR + 1;
  corridor(p, g, limit);
  if (toFork < FAR) doors(p, g, Math.max(0.75, toFork));

  var things = g.mob.map(function (m) { return { z: m.z, m: m }; }).concat(g.balls.map(function (b) { return { z: b.z, b: b }; }));
  things.sort(function (a, b) { return b.z - a.z; });
  things.forEach(function (it) {
    if (it.z >= limit) return;
    if (it.b) {
      var k = clamp((it.b.z - 0.75) / (it.b.z0 - 0.75), 0, 1);
      var x = it.b.x + (it.b.from - it.b.x) * k, q = pr(g, x, 0.12, it.b.z), r = F * 0.15 / it.b.z;
      p.add('#FF4A14', dot(q[0], q[1], r * (1 + Math.sin(g.t * 30) * 0.12)));
      p.add('#FFB13B', dot(q[0], q[1], r * 0.65));
      p.add('#FFF3C4', dot(q[0], q[1], r * 0.3));
      return;
    }
    var m = it.m, size = F * SIZE[m.kind] / m.z;
    var bob = m.kind === 'skull' ? Math.sin(m.age * 6) * 0.08 : 0;
    var at = pr(g, m.x, DROP[m.kind] + bob, m.z), floor = pr(g, m.x, 0.8, m.z);
    if (m.dead) { burst(p, at[0], at[1], size, m.dead); return; }
    p.add('#140403', poly([[floor[0] - size * 0.4, floor[1]], [floor[0], floor[1] - size * 0.06], [floor[0] + size * 0.4, floor[1]], [floor[0], floor[1] + size * 0.06]]));
    creature(p, m, at[0], at[1], size, clamp((m.z - 2.5) / 7, 0, 0.75), g.t);
    if (m.kind === 'hulk' && m.hp < 3) for (var i = 0; i < 3; i++) p.add(i < m.hp ? '#FF4533' : '#3A1512', rect(at[0] - size * 0.24 + i * size * 0.17, at[1] - size * 0.72, size * 0.13, size * 0.06));
  });

  // The gun.
  var kick = g.flash * 110, y = 432 + kick, sway = Math.sin(g.t * 6) * 4, X = CX + sway;
  if (g.flash > 0.08) {
    var star = [];
    for (var s = 0; s < 16; s++) { var rr = s % 2 ? 26 : 66, an = s * Math.PI / 8; star.push([X + Math.cos(an) * rr, y - 18 + Math.sin(an) * rr]); }
    p.add('#FFB13B', poly(star));
    p.add('#FFF3C4', dot(X, y - 18, 24));
  }
  p.add('#26262C', poly([[X - 36, y], [X + 36, y], [X + 56, 560], [X - 56, 560]]));
  p.add('#6E6E77', poly([[X - 28, y], [X - 4, y], [X - 10, 560], [X - 40, 560]]) + poly([[X + 4, y], [X + 28, y], [X + 40, 560], [X + 10, 560]]));
  p.add('#0B0B0D', dot(X - 16, y + 4, 9) + dot(X + 16, y + 4, 9));
  p.add('#C9764A', poly([[X - 112, 560], [X - 86, 502], [X - 32, 488], [X - 36, 560]]) + poly([[X + 112, 560], [X + 86, 502], [X + 32, 488], [X + 36, 560]]));
  // The sight rests in the middle and jumps onto whatever the shot would hit.
  var lock = target(g);
  if (lock) {
    var a = pr(g, lock.x, DROP[lock.kind], lock.z), h = Math.max(22, F * SIZE[lock.kind] / lock.z * 0.55), l = h * 0.4, d = '';
    [[-1, -1], [1, -1], [-1, 1], [1, 1]].forEach(function (c) {
      var x = a[0] + c[0] * h, yy = a[1] + c[1] * h;
      d += rect(Math.min(x, x - c[0] * l), yy - 2.5, l, 5) + rect(x - 2.5, Math.min(yy, yy - c[1] * l), 5, l);
    });
    p.add('#FFE45C', d);
  } else p.add('#FFF3C4', rect(CX - 2, CY - 20, 4, 11) + rect(CX - 2, CY + 9, 4, 11) + rect(CX - 20, CY - 2, 11, 4) + rect(CX + 9, CY - 2, 11, 4));

  number(p, g.score, 38, 36, 10, '#FFE45C');
  for (var j = 0; j < 3; j++) p.add(j < g.hp ? '#FF4533' : '#3A1512', rect(494 - j * 34, 34, 24, 24));
  var frame = function (w) { return 'M0 0H544V544H0Z M' + w + ' ' + w + 'V' + (544 - w) + 'H' + (544 - w) + 'V' + w + 'Z'; };
  if (g.hurt > 0) p.add('#FF2A1F', frame(34));
  if (g.heal > 0) p.add('#5CF28A', frame(18));
  if (g.enter > 0.25) p.add('#080202', rect(0, 0, 544, 544));
  return p.list;
}
var DIGITS = ['111101101101111', '010110010010111', '111001111100111', '111001111001111', '101101111001001',
  '111100111001111', '111100111101111', '111001001001001', '111101111101111', '111101111001111'];
function number(p, value, x, y, cell, colour) {
  var s = String(value), d = '';
  for (var i = 0; i < s.length; i++) for (var k = 0; k < 15; k++) if (DIGITS[+s[i]][k] === '1')
    d += rect(x + (i * 4 + k % 3) * cell - cell / 2, y + Math.floor(k / 3) * cell - cell / 2, cell, cell);
  p.add(colour, d);
}
// One monster on its own, for the line-up. 260 x 260.
function portrait(kind, t) {
  var p = new Pic();
  var cycle = t % 2.6;
  var m = { kind: kind, ph: 0, hit: kind === 'hulk' && cycle < 0.12 ? 1 : 0, throwIn: cycle < 0.7 ? 0.2 : 1 };
  var bob = kind === 'skull' ? Math.sin(t * 5) * 8 : Math.sin(t * 3) * 3;
  p.add('#140403', poly([[60, 226], [130, 214], [200, 226], [130, 238]]));
  creature(p, m, 130, (kind === 'skull' ? 138 : kind === 'imp' ? 134 : 128) + bob, kind === 'hulk' ? 150 : kind === 'skull' ? 165 : 160, 0, t);
  return p.list;
}
// A painter's list as a fixed set of holes for the board's template.
function slots(list, count) {
  var o = {};
  for (var i = 0; i < count; i++) {
    var s = list[i];
    o['d' + i] = s ? s.d : '';
    o['f' + i] = s ? s.f : 'none';
  }
  return o;
}
if (typeof module !== 'undefined') module.exports = { makeGame: makeGame, monster: monster, step: step, shoot: shoot, draw: draw, portrait: portrait };
