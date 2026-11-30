// Water and sand on a dot grid, for the atlas mock-up. No DOM here: the same code runs in node
// for self-checks. Gravity is a vector on the screen (x right, y down), any direction.
var RED = '#FF4533';
var STYLES = {
clean: { pitch: 10, r: [3.7, 3.7, 3.7],
water: ['#FFFFFF', '#CFCFD4', '#A2A2A9', '#77777F', '#55555C'],
sand: ['#FFFFFF', '#CFCFD4', '#A2A2A9', '#77777F', '#55555C'] },
dense: { pitch: 6.3, r: [2.7, 2.7, 2.7],
water: ['#D6EDFF', '#7DBBFF', '#3D86EE', '#2460C4', '#173F8C'],
sand: ['#FBE9C2', '#E6BE70', '#D4A04C', '#B88538', '#93662A'] },
line: { pitch: 10, r: [3.7, 2.6, 1.3],
water: ['#FFFFFF', '#9A9AA2', '#3A3A42', '#3A3A42', '#3A3A42'],
sand: ['#FFFFFF', '#9A9AA2', '#3A3A42', '#3A3A42', '#3A3A42'] }
};

// ------------------------------------------------------------------ water
// The body of water is "everything below a surface". The surface is a line square to gravity
// that lags behind it on a spring (the slosh), plus a 1-D wave running along it (the splash).
// Exactly the same number of cells is lit on every frame, so water is never created or lost.
function makeWater(cols, rows) {
var m = 64;
return { cols: cols, rows: rows, sx: 0, sy: 1, vx: 0, vy: 0, w: new Float32Array(m), wv: new Float32Array(m), m: m, t: 0,
half: Math.sqrt(cols * cols + rows * rows) / 2, count: Math.round(cols * rows * 0.46) };
}
function stepWater(s, gx, gy, dt) {
var sub = 4, h = dt / sub;
for (var k = 0; k < sub; k++) {
var px = s.sx, py = s.sy;
// Spring towards gravity: stiff enough to follow, loose enough to overshoot once or twice.
s.vx += (70 * (gx - s.sx) - 4.2 * s.vx) * h;
s.vy += (70 * (gy - s.sy) - 4.2 * s.vy) * h;
s.sx += s.vx * h; s.sy += s.vy * h;
// How fast the surface is turning: that is what throws a wave up the wall.
var turn = (px * s.sy - py * s.sx) / h;
var m = s.m, w = s.w, wv = s.wv;
for (var j = 0; j < m; j++) {
var u = (j / (m - 1) - 0.5) * 2;
var left = w[j > 0 ? j - 1 : 0], right = w[j < m - 1 ? j + 1 : m - 1];
wv[j] += (900 * (left + right - 2 * w[j]) - 26 * w[j] - 2.4 * wv[j] + turn * u * 9) * h;
}
var mean = 0;
for (j = 0; j < m; j++) { w[j] += wv[j] * h; mean += w[j]; }
mean /= m;
for (j = 0; j < m; j++) w[j] -= mean;
}
s.t += dt;
}
function drawWater(s, style, out) {
var cols = s.cols, rows = s.rows, n = cols * rows;
var len = Math.sqrt(s.sx * s.sx + s.sy * s.sy) || 1;
var nx = s.sx / len, ny = s.sy / len;
var scale = 10 / style.pitch;
var vals = new Float32Array(n);
for (var r = 0; r < rows; r++) for (var c = 0; c < cols; c++) {
var x = c - (cols - 1) / 2, y = r - (rows - 1) / 2;
var along = (x * -ny + y * nx) / s.half;
var f = (along * 0.5 + 0.5) * (s.m - 1);
var i = Math.max(0, Math.min(s.m - 2, Math.floor(f)));
var wave = s.w[i] + (s.w[i + 1] - s.w[i]) * (f - i);
// A slow swell so that still water is never dead.
wave += 0.22 * Math.sin(s.t * 1.9 + along * 7) * scale;
vals[r * cols + c] = x * nx + y * ny + wave * scale;
}
var sorted = Array.prototype.slice.call(vals).sort(function (a, b) { return b - a; });
var level = sorted[s.count - 1];
var best = -1, bestDist = 1e9, want = Math.sin(s.t * 0.5) * 0.35;
for (r = 0; r < rows; r++) for (c = 0; c < cols; c++) {
var d = vals[r * cols + c] - level;
if (d < 0) continue;
var depth = d / scale;
var b;
if (style === STYLES.line) b = depth < 1 ? 0 : depth < 2 ? 1 : 2;
else if (style === STYLES.dense) b = depth < 0.9 ? 0 : Math.min(4, 1 + Math.floor((depth + ((c * 5 + r * 3) % 3) * 0.5) / 3.2));
else b = Math.min(4, Math.floor(depth / 3));
out.push(c, r, b, style.r[Math.min(2, b)]);
if (style === STYLES.clean && depth < 1) {
var u2 = ((c - (cols - 1) / 2) * -ny + (r - (rows - 1) / 2) * nx) / s.half;
if (Math.abs(u2 - want) < bestDist) { bestDist = Math.abs(u2 - want); best = out.length - 4; }
}
}
if (best >= 0) out[best + 2] = 5;
}

// ------------------------------------------------------------------ sand
// Port of the app's SandSim: grains with sub-cell position and velocity (after Adafruit
// PixelDust), plus crumbling off a ledge and avalanching past the angle of repose.
var UNIT = 256;
function makeSand(cols, rows) {
var s = { cols: cols, rows: rows, taken: new Uint8Array(cols * rows), grains: [], downX: 0, downY: 0, upX: 0, upY: 1, lean: 0, steep: 0 };
var wanted = Math.floor(cols * rows * 0.42);
for (var row = rows - 1; row >= 0 && s.grains.length < wanted; row--) for (var col = 0; col < cols && s.grains.length < wanted; col++) {
var i = s.grains.length;
s.taken[row * cols + col] = 1;
s.grains.push({ x: col * UNIT + 128, y: row * UNIT + 128, vx: 0, vy: 0, tone: i % 7 === 0 ? 2 : i % 3 === 0 ? 1 : 0, mark: i === wanted - (cols >> 1) });
}
return s;
}
function rnd(n) { return Math.floor(Math.random() * n); }
function stepSand(s, gx, gy) {
var cols = s.cols, rows = s.rows, taken = s.taken, grains = s.grains, g, i;
var open = function (c, r) { return c >= 0 && c < cols && r >= 0 && r < rows && !taken[r * cols + c]; };
var bounce = function (v) { return Math.trunc(-v * 110 / UNIT); };
var rest = gx * gx + gy * gy < 1.3 * 1.3;
if (rest) {
var moving = false;
for (i = 0; i < grains.length; i++) { g = grains[i]; g.vx = Math.trunc(g.vx / 2); g.vy = Math.trunc(g.vy / 2); if (g.vx || g.vy) moving = true; }
if (!moving) return;
s.downX = 0; s.downY = 0;
} else {
if (Math.abs(gx) > Math.abs(gy)) { s.downX = gx > 0 ? 1 : -1; s.downY = 0; s.lean = Math.abs(gy) < 0.8 ? 0 : gy > 0 ? 1 : -1; s.steep = Math.abs(gy / gx); }
else { s.downX = 0; s.downY = gy > 0 ? 1 : -1; s.lean = Math.abs(gx) < 0.8 ? 0 : gx > 0 ? 1 : -1; s.steep = Math.abs(gx / gy); }
s.upX = s.downX; s.upY = s.downY;
var ax = Math.trunc(gx * 6.5) - 1, ay = Math.trunc(gy * 6.5) - 1;
grains.sort(function (a, b) { return (b.x * ax + b.y * ay) - (a.x * ax + a.y * ay); });
for (i = 0; i < grains.length; i++) {
g = grains[i];
g.vx += ax + rnd(3); g.vy += ay + rnd(3);
var sp = g.vx * g.vx + g.vy * g.vy;
if (sp > UNIT * UNIT) { sp = Math.sqrt(sp); g.vx = Math.trunc(UNIT * g.vx / sp); g.vy = Math.trunc(UNIT * g.vy / sp); }
}
}
var xMax = cols * UNIT - 1, yMax = rows * UNIT - 1;
for (i = 0; i < grains.length; i++) {
g = grains[i];
var nx = g.x + g.vx, ny = g.y + g.vy;
if (nx < 0) { nx = 0; g.vx = bounce(g.vx); } else if (nx > xMax) { nx = xMax; g.vx = bounce(g.vx); }
if (ny < 0) { ny = 0; g.vy = bounce(g.vy); } else if (ny > yMax) { ny = yMax; g.vy = bounce(g.vy); }
var oc = g.x >> 8, or = g.y >> 8, nc = nx >> 8, nr = ny >> 8;
if ((nc !== oc || nr !== or) && taken[nr * cols + nc]) {
if (nr === or) { nx = g.x; g.vx = bounce(g.vx); }
else if (nc === oc) { ny = g.y; g.vy = bounce(g.vy); }
else {
var sideFree = !taken[or * cols + nc], downFree = !taken[nr * cols + oc];
var keepX = Math.abs(g.vx) >= Math.abs(g.vy) ? sideFree : sideFree && !downFree;
if (keepX) { ny = g.y; g.vy = bounce(g.vy); }
else if (downFree) { nx = g.x; g.vx = bounce(g.vx); }
else { nx = g.x; ny = g.y; g.vx = bounce(g.vx); g.vy = bounce(g.vy); }
}
}
taken[or * cols + oc] = 0;
g.x = nx; g.y = ny;
var col = g.x >> 8, row = g.y >> 8;
taken[row * cols + col] = 1;
if (col !== oc || row !== or || (!s.downX && !s.downY)) continue;
// Crumble: resting on something, roll off it diagonally if there is room.
var bc = col + s.downX, br = row + s.downY;
if (open(bc, br) || rnd(100) >= 70) continue;
var sx = s.downY ? 1 : 0, sy = s.downX ? 1 : 0;
var first = s.lean && rnd(100) < 85 ? s.lean : (rnd(2) ? 1 : -1);
var moved = false;
var k, side;
for (k = 0; k < 2 && !moved; k++) {
side = k ? -first : first;
var tc = bc + sx * side, tr = br + sy * side;
if (open(tc, tr) && open(col + sx * side, row + sy * side)) {
taken[row * cols + col] = 0; g.x = tc * UNIT + 128; g.y = tr * UNIT + 128; g.vx = Math.trunc(g.vx / 2); g.vy = Math.trunc(g.vy / 2); taken[tr * cols + tc] = 1; moved = true;
}
}
// A ledge one grain high does not hold either: step sideways onto it when the ground drops beyond.
for (k = 0; k < 2 && !moved; k++) {
side = k ? -first : first;
var ec = col + sx * side, er = row + sy * side;
if (rnd(100) < 45 && open(ec, er) && !open(bc + sx * side, br + sy * side) && open(ec + sx * side, er + sy * side) && open(bc + 2 * sx * side, br + 2 * sy * side)) {
taken[row * cols + col] = 0; g.x = ec * UNIT + 128; g.y = er * UNIT + 128; taken[er * cols + ec] = 1; moved = true;
}
}
if (moved || !s.lean || s.steep < 0.5 || rnd(100) >= 35) continue;
// Avalanche: too steep to hold, roll up over the neighbour and run downhill.
var ovc = col - s.downX + sx * s.lean, ovr = row - s.downY + sy * s.lean;
if (!open(col + sx * s.lean, row + sy * s.lean) && open(col - s.downX, row - s.downY) && open(ovc, ovr) && open(ovc + sx * s.lean, ovr + sy * s.lean)) {
taken[row * cols + col] = 0; g.x = ovc * UNIT + 128; g.y = ovr * UNIT + 128; taken[ovr * cols + ovc] = 1;
}
}
}
function drawSand(s, style, out) {
var cols = s.cols, rows = s.rows, taken = s.taken;
for (var i = 0; i < s.grains.length; i++) {
var g = s.grains[i], col = g.x >> 8, row = g.y >> 8;
var c = col - s.upX, r = row - s.upY, depth = 0;
while (depth < 40 && c >= 0 && c < cols && r >= 0 && r < rows && taken[r * cols + c]) { depth++; c -= s.upX; r -= s.upY; }
var b;
if (style === STYLES.line) b = Math.min(2, depth);
else if (style === STYLES.dense) b = depth === 0 ? 0 : Math.min(4, 1 + Math.floor((depth + g.tone) / 3.2));
else b = g.mark ? 5 : depth === 0 ? 0 : 1 + g.tone;
out.push(col, row, b, style.r[Math.min(2, b)]);
}
}
if (typeof module !== 'undefined') module.exports = { STYLES: STYLES, RED: RED, makeWater: makeWater, stepWater: stepWater, drawWater: drawWater, makeSand: makeSand, stepSand: stepSand, drawSand: drawSand };
