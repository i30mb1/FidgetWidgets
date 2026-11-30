// Bubble wrap: bubbles of different sizes on a staggered sheet. No DOM here.
// Rule: a bubble that nobody touched does not move at all. Motion happens only in two
// one-shot moments: the pop (short swell, fast collapse, one ring) and the slow regrowth.
var W = 500, H = 188, REGROW = 5, GROW_TIME = 2.2, SWELL = 0.055, COLLAPSE = 0.16, RING_TIME = 0.34;
function rnd(i, k) { var x = Math.sin(i * 127.1 + k * 311.7) * 43758.5453; return x - Math.floor(x); }
function makeSheet() {
var s = { cells: [], count: 0, t: 0, buzz: 0 };
for (var r = 0; r < 3; r++) for (var i = 0; i < 8; i++) {
var n = s.cells.length;
s.cells.push({
x: 32 + (r % 2) * 29 + 58 * i + (rnd(n, 1) - 0.5) * 6, y: 34 + 60 * r + (rnd(n, 2) - 0.5) * 6,
r: [19, 23, 27][Math.floor(rnd(n, 3) * 3)], tone: Math.floor(rnd(n, 4) * 4),
alive: true, since: -99, born: -99, red: n === 13
});
}
return s;
}
function stepSheet(s, dt) {
s.t += dt;
s.cells.forEach(function (c, n) {
if (!c.alive && s.t - c.since > REGROW) { c.alive = true; c.born = s.t; c.red = rnd(n, Math.floor(s.t)) < 0.09; c.ticked = false; }
if (c.alive && !c.ticked && s.t - c.born > GROW_TIME) { c.ticked = true; if (c.born > 0) s.buzz = 1; }
});
}
function smooth(p) { p = Math.max(0, Math.min(1, p)); return p * p * p * (p * (p * 6 - 15) + 10); }
// Size of a bubble, 0..1.12, as a pure function of time: nothing to wobble or drift.
function size(c, t) {
if (c.alive) return smooth((t - c.born) / GROW_TIME);
var a = t - c.since;
// Anticipation: a short swell, then a fast collapse that slows into nothing.
if (a < SWELL) return 1 + 0.12 * Math.sin(a / SWELL * Math.PI / 2);
var p = Math.min(1, (a - SWELL) / COLLAPSE);
return 1.12 * (1 - p) * (1 - p) * (1 - p);
}
function radius(c, t) { return c.r * size(c, t); }
// The highlight comes back over the last third of the growth.
function shine(c, t) { return c.alive ? smooth(((t - c.born) / GROW_TIME - 0.6) / 0.4) : (t - c.since < SWELL ? 1 : 0); }
// One ring flies out of a popped bubble and thins away: [radius, stroke width] or null.
function ring(c, t) {
var a = t - c.since - SWELL;
if (c.alive || a < 0 || a > RING_TIME) return null;
var p = a / RING_TIME, out = 1 - (1 - p) * (1 - p) * (1 - p);
return [c.r * (0.95 + 0.33 * out), 2.4 * (1 - p)];
}
// Returns 0 if nothing was popped, else the size of the popped bubble (bigger = stronger click).
function popAt(s, x, y) {
var best = null;
s.cells.forEach(function (c) { var d = Math.hypot(c.x - x, c.y - y); if (c.alive && size(c, s.t) > 0.6 && d < c.r + 5 && (!best || d < best.d)) best = { c: c, d: d }; });
if (!best) return 0;
var c = best.c;
c.alive = false; c.since = s.t; s.count += c.red ? 5 : 1; c.red = false;
return c.r;
}
if (typeof module !== 'undefined') module.exports = { makeSheet: makeSheet, stepSheet: stepSheet, popAt: popAt, radius: radius, size: size, ring: ring };
