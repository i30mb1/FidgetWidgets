// "Укачало": a face on a 22x22 dot grid that gets seasick when shaken. No DOM here.
// Cell codes: 0 empty, 1 white, 2 grey, 3 red, 4 dim.
var N = 22;
function makeHero() { return { x: 0, y: 0, vx: 0, vy: 0, tx: 0, ty: 0, sick: 0, t: 0 }; }
// (ax, ay): how hard the phone is being moved right now, about -1..1 each.
function stepHero(h, ax, ay, dt) {
var sub = 4, k = dt / sub;
for (var i = 0; i < sub; i++) {
// The loose part hangs on a spring and lags behind the push.
h.vx += ((ax * 3 - h.x) * 110 - h.vx * 5.5) * k;
h.vy += ((ay * 3 - h.y) * 110 - h.vy * 5.5) * k;
h.x += h.vx * k; h.y += h.vy * k;
}
var shake = Math.sqrt(h.vx * h.vx + h.vy * h.vy);
h.sick += (shake * 0.05 - 0.09) * dt;
h.sick = Math.max(0, Math.min(1, h.sick));
h.t += dt;
}
function state(h) { return h.sick < 0.34 ? 0 : h.sick < 0.7 ? 1 : 2; }
function grid() { var g = []; for (var i = 0; i < N * N; i++) g.push(0); return g; }
function put(g, x, y, c) { x = Math.round(x); y = Math.round(y); if (x >= 0 && x < N && y >= 0 && y < N) g[y * N + x] = c; }
function box(g, x0, y0, w, hh, c) { for (var y = 0; y < hh; y++) for (var x = 0; x < w; x++) put(g, x0 + x, y0 + y, c); }
function meter(g, h) {
var lit = Math.round(h.sick * 10);
for (var i = 0; i < 10; i++) put(g, 2 + i * 2, 20, i < lit ? (lit >= 7 ? 3 : 1) : 4);
}
function clampInt(v, lim) { return Math.max(-lim, Math.min(lim, Math.round(v))); }

// A: the original's face, with eyes that slide on the spring.
function drawFace(h) {
var g = grid(), s = state(h), dx = clampInt(h.x, 2), dy = clampInt(h.y, 1), t = h.t, i;
var eyes = [[6, 5], [13, 5]];
eyes.forEach(function (e, n) {
var ex = e[0] + dx, ey = e[1] + dy;
if (s === 0) box(g, ex, ey, 3, 3, 1);
else if (s === 1) { put(g, ex, ey, 1); put(g, ex + 2, ey, 1); put(g, ex + 1, ey + 1, 1); put(g, ex, ey + 2, 1); put(g, ex + 2, ey + 2, 1); }
else {
// A ring with a gap that runs round it: the eye spins.
var ring = [[0, 0], [1, 0], [2, 0], [2, 1], [2, 2], [1, 2], [0, 2], [0, 1]], gap = Math.floor(t * 9 + n * 4) % 8;
ring.forEach(function (p, k) { if (k !== gap) put(g, ex + p[0], ey + p[1], 1); });
}
});
if (s === 0) { put(g, 6, 11, 1); put(g, 7, 12, 1); for (i = 8; i <= 13; i++) put(g, i, 13, 1); put(g, 14, 12, 1); put(g, 15, 11, 1); }
else if (s === 1) { for (i = 6; i <= 15; i++) put(g, i, 12 + Math.round(Math.sin(i * 1.3 + t * 7))); for (i = 6; i <= 15; i++) put(g, i, 12 + Math.round(Math.sin(i * 1.3 + t * 7)), 1); }
else {
for (i = 8; i <= 13; i++) { put(g, i, 11, 1); put(g, i, 14, 1); }
put(g, 7, 12, 1); put(g, 7, 13, 1); put(g, 14, 12, 1); put(g, 14, 13, 1);
// A stream runs out of the open mouth: joined to the face, never loose dots.
var len = 2 + Math.floor((t * 6) % 3);
for (i = 0; i < len; i++) { put(g, 10, 15 + i, 3); put(g, 11, 15 + i, 3); }
}
meter(g, h);
return g;
}

// B: a robot head with dark-LED eyes and an antenna on the spring.
function drawRobot(h) {
var g = grid(), s = state(h), lean = clampInt(h.x * 0.5, 1), t = h.t, i;
box(g, 5 + lean, 7, 12, 11, 2);
// Rounded corners.
[[5, 7], [16, 7], [5, 17], [16, 17]].forEach(function (p) { put(g, p[0] + lean, p[1], 0); });
// Antenna: a stalk that bends with the spring, a red ball on its tip.
var bend = Math.max(-1.1, Math.min(1.1, h.x * 0.45));
for (i = 1; i <= 4; i++) { var ax = 10.5 + lean + bend * (i * i) / 6, ay = 7 - i; put(g, Math.floor(ax), ay, 1); put(g, Math.floor(ax) + 1, ay, 1); }
var tipX = Math.floor(10.5 + lean + bend * 25 / 6), tipY = 2;
box(g, tipX, tipY - 1, 2, 2, 3);
// Eyes are unlit cells in the lit head.
var ex = [8 + lean, 13 + lean], ey = 10;
ex.forEach(function (x) {
if (s === 0) box(g, x, ey, 2, 2, 0);
else if (s === 1) { put(g, x, ey, 0); put(g, x + 1, ey + 1, 0); put(g, x - 1, ey + 1, 0); put(g, x + 2, ey, 0); }
else { put(g, x - 1, ey - 1, 0); put(g, x + 2, ey - 1, 0); put(g, x, ey, 0); put(g, x + 1, ey, 0); put(g, x - 1, ey + 2, 0); put(g, x + 2, ey + 2, 0); put(g, x, ey + 1, 0); put(g, x + 1, ey + 1, 0); }
});
if (s === 0) for (i = 9; i <= 12; i++) put(g, i + lean, 14, 0);
else if (s === 1) for (i = 8; i <= 13; i++) put(g, i + lean, 14 + ((i + Math.floor(t * 8)) % 2), 0);
else box(g, 9 + lean, 13, 4, 3, 0);
if (s === 2) { var len = 1 + Math.floor((t * 6) % 3); for (i = 0; i < len; i++) { put(g, 10 + lean, 16 + i, 3); put(g, 11 + lean, 16 + i, 3); } }
meter(g, h);
return g;
}

// C: two big eyes; the pupils roll on the spring and the lids come down as it gets worse.
function drawEyes(h) {
var g = grid(), s = state(h), t = h.t, i;
var lid = s === 0 ? 0 : s === 1 ? 2 : 4;
[[5.5, 9.5], [15.5, 9.5]].forEach(function (c, n) {
for (var y = 0; y < N; y++) for (var x = 0; x < N; x++) {
var d = (x - c[0]) * (x - c[0]) + (y - c[1]) * (y - c[1]);
if (d <= 20 && y >= 5 + lid) put(g, x, y, 1);
}
var px, py;
if (s === 2) { px = Math.cos(t * 7 + n) * 2; py = Math.sin(t * 7 + n) * 2 + 1; }
else { px = Math.max(-2, Math.min(2, h.x)); py = Math.max(-2, Math.min(2, h.y)) + (s === 1 ? 1 : 0); }
box(g, Math.round(c[0] + px - 0.5), Math.round(c[1] + py - 0.5), 2, 2, 0);
});
// The lower lid turns red when it is really bad.
if (s === 2) for (i = 3; i <= 8; i++) { put(g, i, 15, 3); put(g, i + 10, 15, 3); }
meter(g, h);
return g;
}
if (typeof module !== 'undefined') module.exports = { N: N, makeHero: makeHero, stepHero: stepHero, state: state, drawFace: drawFace, drawRobot: drawRobot, drawEyes: drawEyes };
