// paper-sunset / scene.js: a paper meadow cottage under a sun that slides down a carved post, the art of a 2x2
// sunset timer. Built with the papercraft skill's harness (harness.js, as is) and kit (lib/).
//
// THE TIMER: the time left IS the scene. The sun sits on the post at the height of the minutes left (a scale bent so
// short times get room: h = (min / 60) ^ 0.6, carved rings at 1, 5, 15, 30, 45 and 60 min); the light follows the same h
// from noon (h 1) through afternoon, gold and dusk to night (h 0): windows and the lamp light up, the moon comes out.
// The phone crossfades six full renders of the light by h and slides the sun sprite down the post.
//
// PAPER SPEC
// BRIEF     a small cosy meadow homestead in summer, seen from above; one light that changes from noon to night;
//           a 1:1 widget frame (1080x1080, shown ~520 px with ~56 px rounded corners); chunky, few and big; no sky.
// SUBJECT   the sun on a carved post at the back left: the clock everybody reads without numbers.
// STOCK     cardstock everywhere, quiet fibre (felt 0.5-0.7); kraft backs.
// PALETTE   meadow page #b6c886 / #9fb874 (muted paper green), path #ead9ae, plaster cream #f1e4c6, timber #8a5a38,
//           roof terracotta #c65a3e, door teal #3f8580, foliage #5f9658 / #3f7550 / #a3c46c, straw #e3bd64,
//           accents coral #dc5a42 and sun yellow #f6b93b, ink #3b2a22, shadow tint by light (amber -> plum -> navy).
// LIGHT     six states (STATES): the key goes from high and white (noon) to low and orange (gold) to pink (dusk) to a
//           pale-blue moon (night), always from the left, so the shadows lengthen to the right as the time runs out.
// LENS      fov 24, 47 deg down; sharp band ~0.44 over the cottage; the front grass blurs at the bottom edge.
// TYPES     card: post, sun, moon, haystack, lamp, fence, sheep, mailbox, reeds, flowers, tufts; layered: bushes;
//           full cross: round trees, firs; box fold: cottage.
// BANNED    gloss, white, black, grey shadows, thin lines, sticker halos, a horizon, text.
//
// URL: ?state=0..5 (the light; 0 noon .. 5 night), ?sun (show the sun card on the post top), ?bg=black|white,
//      ?job=state (render the state, sun and moon hidden, to raw/state_N.png), ?job=sprites (the sun alone, B/W, and
//      the post's scale in pixels, to raw/), ?job=moon (the moon alone, B/W, in the night light).
import * as THREE from 'three';
import * as P2 from 'papercraft/lib/paperkit-2d.js';
import { layeredCard, crossCard, boxFold } from 'papercraft/lib/paperkit-3d.js';
import { createHarness, MOODS } from './harness.js';

const Q = new URLSearchParams(location.search);
const post = (path, body) => fetch(path, { method: 'POST', body });
const log = (...a) => { console.log(...a); if (Q.has('job')) post('/log', a.map((v) => (typeof v === 'string' ? v : JSON.stringify(v))).join(' ')); };
addEventListener('error', (e) => { if (Q.has('job')) post('/log', 'ERROR ' + e.message + ' @' + (e.filename || '').split('/').pop() + ':' + e.lineno).then(() => post('/done', '')); });
addEventListener('unhandledrejection', (e) => { if (Q.has('job')) post('/log', 'REJECTION ' + (e.reason && (e.reason.stack || e.reason.message) || e.reason)).then(() => post('/done', '')); });

// ---- 1. palette ---------------------------------------------------------------------------------------------------
const C = {
  meadow: '#b6c886', meadowDeep: '#9fb874', meadowLight: '#cad79c', clover: '#8fae66', path: '#ead9ae', pathLight: '#f4e8c8', pathShade: '#cdb683',
  plaster: '#f1e4c6', plasterShade: '#dccaa2', timber: '#8a5a38', timberLight: '#a87246', roof: '#c65a3e', roofDark: '#a3442f', roofLight: '#dc7a52',
  door: '#3f8580', doorDark: '#2f6668', pane: '#f6d98a',
  leaf: '#5f9658', leafDark: '#3f7550', leafLight: '#a3c46c', lime: '#c7d26c', fir: '#3d6e57', firDark: '#2c5546', firLight: '#6f9a6a',
  trunk: '#9a6a44', trunkDark: '#6e4a30', straw: '#e3bd64', strawDark: '#c39a44', strawLight: '#f2d68a',
  coral: '#dc5a42', coralDark: '#b8432f', pink: '#ee9a94', lilac: '#b49ad8', yellow: '#f6b93b', orange: '#ef8a3a', cream: '#f7ecd2',
  wool: '#f3ead8', woolShade: '#ddd0b8', iron: '#3d3a46', ironLight: '#5a5666', stone: '#b2aa9c', stoneDark: '#8a837a', water: '#86b9c4', waterDeep: '#6aa2b4',
  wood: '#c09060', woodDark: '#8a6040', moon: '#f3ecd0', ink: '#3b2a22',
};
const sh = P2.shade, rgba = P2.rgba, D = P2.draw2, PI = Math.PI;

// ---- 2. the light of the six states (0 noon .. 5 night) ----------------------------------------------------------
const STATES = [
  { key: '#fff3e2', ki: 3.2, dir: [-0.5, 1.6, 0.55], fill: '#f2e4cc', fi: 0.75, sky: '#fff6e4', skyG: '#a8a07a', si: 0.45, leak: '#7f6a3c',
    post: { exposure: 0.86, tint: [1.01, 1.0, 0.98], saturation: 1.0, haze: '#d6dcae' } },
  { key: '#ffe8c4', ki: 3.3, dir: [-0.7, 1.05, 0.5], fill: '#efdcc4', fi: 0.78, sky: '#ffeed8', skyG: '#a0906e', si: 0.42, leak: '#87603a',
    post: { exposure: 0.86, tint: [1.02, 0.99, 0.97], saturation: 1.0, haze: '#e0d2a0' } },
  { key: '#ffd49c', ki: 3.35, dir: [-0.82, 0.7, 0.5], fill: '#d9c8c6', fi: 0.8, sky: '#ffe2c4', skyG: '#907c6e', si: 0.4, leak: '#8c5236',
    post: { exposure: 0.87, tint: [1.03, 0.98, 0.96], saturation: 1.02, haze: '#e8c48c' } },
  { key: '#ff9a50', ki: 3.6, dir: [-0.88, 0.36, 0.45], fill: '#9c8cc0', fi: 0.85, sky: '#ffcaa0', skyG: '#6a4a68', si: 0.4, leak: '#7a3a4a', glow: 0.8, lamp: 2.5,
    post: { exposure: 0.86, tint: [1.04, 0.97, 0.96], saturation: 1.08, haze: '#f0a070', hazeAmount: 0.12, vignette: 0.08, vignetteColor: '#3a1a2c', shadowTint: '#3a1830' } },
  { key: '#ff8c78', ki: 2.7, dir: [-0.92, 0.2, 0.4], fill: '#6a5ca8', fi: 1.2, sky: '#9c88c8', skyG: '#4a3a70', si: 0.9, leak: '#5a3a80', glow: 1.5, lamp: 7,
    post: { exposure: 0.92, tint: [1.02, 0.96, 1.02], saturation: 1.0, haze: '#b07898', hazeStart: 24, hazeEnd: 80, hazeAmount: 0.25, vignette: 0.14, vignetteColor: '#1a1230', shadowTint: '#1e1a48' } },
  { key: '#a8bcff', ki: 0.95, dir: [-0.55, 1.1, 0.5], fill: '#4058a8', fi: 0.55, sky: '#28388a', skyG: '#10142c', si: 0.75, leak: '#18287a', wrap: 0.4, glow: 2.6, lamp: 10,
    post: { exposure: 0.8, tint: [0.84, 0.92, 1.16], saturation: 0.92, haze: '#0c1640', hazeStart: 14, hazeEnd: 55, hazeAmount: 0.7, vignette: 0.18, vignetteColor: '#060818', shadowTint: '#101848', shadowLift: 0.03 } },
];
const STATE = Math.max(0, Math.min(5, Number(Q.get('state') ?? 0)));
// ?wide: the 4x2 widget (2:1, the camera closer, more meadow at both sides); its renders go to raw/wide/
const WIDE = Q.has('wide'), OUT = WIDE ? 'raw/wide' : 'raw';

// ---- 3. the harness: camera, light, lens --------------------------------------------------------------------------
const H = createHarness({
  ground: C.meadow, stock: '#f8f2e6', size: WIDE ? [2160, 1080] : [1080, 1080], bounds: { x0: -30, x1: 30, z0: -30, z1: 24 },
  view: WIDE ? { pitch: 45, dist: 41, fov: Number(Q.get('fov') || 22.5), target: [Number(Q.get('tx') || -1.0), 2.4, Number(Q.get('tz') || -0.7)] } : { pitch: 46, dist: 41, fov: 23.5, target: [-0.2, 2.7, -1.5] }, focus: [-1.2, 1.3, 0.6], subject: [0, -0.6],
  light: { target: new THREE.Vector3(0, 0, -1), key: '#fff3e2', keyIntensity: 3.2, keyDir: [-0.5, 1.6, 0.55], fill: '#f2e4cc', fillIntensity: 0.75,
    sky: '#fff6e4', ground: '#a8a07a', skyIntensity: 0.45, shadowExtent: 22, distance: 100, mapSize: 4096, leak: '#7f6a3c', softness: 0.2, maxPenumbra: 0.9 },
  lens: { focusBand: 0.44, ramp: 0.34, maxBlur: 14, greenDesat: 0.1, exposure: 0.86, contrast: 1.14, saturation: 1.0, tint: [1.02, 0.99, 0.98],
    haze: '#d6dcae', hazeStart: 22, hazeEnd: 64, hazeAmount: 0.16, vignette: 0.03, vignetteColor: '#1e2a1c', aoTint: '#4a3a30', shadowTint: '#2c2420',
    edgeLineColor: '#b9a79a' },
  moods: { s: STATES[STATE] }, mood: 's',
});

// ---- 4. drawing helpers -------------------------------------------------------------------------------------------
const q2 = (a, c, b, t) => { const m = 1 - t; return [m * m * a[0] + 2 * m * t * c[0] + t * t * b[0], m * m * a[1] + 2 * m * t * c[1] + t * t * b[1]]; };
const q2d = (a, c, b, t) => { const m = 1 - t; return [2 * m * (c[0] - a[0]) + 2 * t * (b[0] - c[0]), 2 * m * (c[1] - a[1]) + 2 * t * (b[1] - c[1])]; };
const poly = (g, pts) => { g.beginPath(); pts.forEach(([x, y], i) => (i ? g.lineTo(x, y) : g.moveTo(x, y))); g.closePath(); g.fill(); };
const disc = (g, x, y, r) => { g.beginPath(); g.arc(x, y, r, 0, 7); g.fill(); };
const halfEll = (g, cx, rx, ry, y0 = 0) => { g.beginPath(); g.moveTo(cx - rx, y0); for (let i = 0; i <= 20; i++) { const a = PI - PI * i / 20; g.lineTo(cx + Math.cos(a) * rx, y0 + Math.sin(a) * ry); } g.closePath(); g.fill(); };
const rrect = (g, x, y, w, h, r = 0) => D.rect(g, x, y, w, h, r);
const leaf = P2.fillLeaf;
const stroke = (g, pts, w) => { g.lineWidth = w; g.beginPath(); pts.forEach(([x, y], i) => (i ? g.lineTo(x, y) : g.moveTo(x, y))); g.stroke(); };
function blade(g, a, c, b, W, { root = 0.5, tip = 0.24, pw = 0.75, peak = 0.34, n = 16 } = {}) {
  const L = [], R = [];
  for (let i = 0; i <= n; i++) {
    const t = i / n, p = q2(a, c, b, t), d = q2d(a, c, b, t), dl = Math.hypot(d[0], d[1]) || 1;
    const prof = t < peak ? root + (1 - root) * Math.sin((t / peak) * PI / 2) : tip + (1 - tip) * Math.pow(Math.cos(((t - peak) / (1 - peak)) * PI / 2), pw);
    const w = W * prof / 2; L.push([p[0] - d[1] / dl * w, p[1] + d[0] / dl * w]); R.push([p[0] + d[1] / dl * w, p[1] - d[0] / dl * w]);
  }
  poly(g, [...L, ...R.reverse()]); disc(g, b[0], b[1], W * tip / 2);
}
/** fromDrawing, clipped to y >= 0 so the hinge base is a straight fold on the page. */
function cut(draw, o) { return P2.fromDrawing((g) => { g.beginPath(); g.rect(-o.w, 0, o.w * 2, o.h + 1); g.clip(); draw(g); }, { res: 60, simplify: 0.7, ...o }); }
/** One drawing, cut and printed as a collage: parts back to front { c, f: (g) => fills, o: layer options, print, glow }. */
function collage(name, w, h, parts, { base = null, shade = 0.28, speck = 0.2, felt = 0.6 } = {}) {
  const pts = cut((g) => { for (const p of parts) if (!p.print) { g.fillStyle = '#000'; p.f(g, null); } }, { w, h, name });
  const paint = (P) => {
    P.fill(base || parts[0].c); P.felt(felt);
    for (const p of parts) {
      if (p.print) P.draw((g) => { g.fillStyle = g.strokeStyle = p.c; g.lineCap = g.lineJoin = 'round'; p.f(g, P); });
      else P.layer((g) => p.f(g, P), p.c, { felt: 0.4, ...(p.o || {}) });
      if (p.glow) P.glow((g) => { g.fillStyle = '#fff'; const keep = g.fillStyle; p.f(new Proxy(g, { set: (t, k, v) => { if (k !== 'fillStyle') t[k] = v; return true; }, get: (t, k) => { const x = t[k]; return typeof x === 'function' ? x.bind(t) : x; } }), P); g.fillStyle = keep; });
    }
    if (speck) { P.marks('dot', { color: C.ink, alpha: speck * 0.7, size: 0.03, density: 0.45 }); P.marks('dot', { color: '#fff8e6', alpha: speck, size: 0.026, density: 0.35 }); }
    if (shade) P.innerShade(C.ink, { alpha: shade, blurPx: 7 });
  };
  return [pts, paint];
}
const scallop = (seed, w, h, lobes, depth = 0.16) => P2.roughen(P2.shape.mound(P2.rng(seed), { w, h, lobes, depth }), P2.rng(seed + 1));

// ---- 5. the printed page: the meadow, the path, the pond ----------------------------------------------------------
function closed(ctrl, per = 10) {
  const out = [], n = ctrl.length;
  for (let i = 0; i < n; i++) {
    const p0 = ctrl[(i + n - 1) % n], p1 = ctrl[i], p2 = ctrl[(i + 1) % n], p3 = ctrl[(i + 2) % n];
    for (let k = 0; k < per; k++) { const t = k / per, t2 = t * t, t3 = t2 * t;
      out.push([0, 1].map((j) => 0.5 * (2 * p1[j] + (p2[j] - p0[j]) * t + (2 * p0[j] - 5 * p1[j] + 4 * p2[j] - p3[j]) * t2 + (3 * p1[j] - p0[j] - 3 * p2[j] + p3[j]) * t3))); }
  }
  return out;
}
const inPoly = (x, z, pl) => { let c = false; for (let i = 0, j = pl.length - 1; i < pl.length; j = i++) { const [xi, zi] = pl[i], [xj, zj] = pl[j]; if ((zi > z) !== (zj > z) && x < (xj - xi) * (z - zi) / (zj - zi) + xi) c = !c; } return c; };
const PATH = P2.pathLine([[0.8, 11], [1.6, 7.2], [0.2, 4.4], [-0.6, 2.2], [0.4, 0.2], [0.9, -0.9]]);
const POND = closed([[4.1, 2.2], [5.6, 1.7], [7.4, 2.1], [8.2, 3.3], [7.6, 4.6], [5.8, 5.0], [4.3, 4.4], [3.8, 3.2]], 10);
const YARD = closed([[-3.6, -1.2], [-1.2, -0.6], [2.8, -0.6], [4.6, -1.4], [4.4, -4.2], [0.6, -4.8], [-2.6, -4.4]], 8);

const sheet = H.printGround(({ g, ppu, X, Z, rnd, washes, torn, bandOf }) => {
  const B = H.bounds;
  const arc = (x, z, l, bow, col, lw) => { g.strokeStyle = col; g.lineWidth = lw * ppu; g.lineCap = 'round'; g.beginPath(); g.moveTo(X(x - l / 2), Z(z)); g.quadraticCurveTo(X(x), Z(z - bow), X(x + l / 2), Z(z)); g.stroke(); };
  washes([C.meadow, C.meadowDeep, C.meadowLight, C.meadow, C.clover]);
  const mask = P2.tileNoise(128, 7, rnd), at = (x, z) => mask[(Math.floor((z - B.z0) / (B.z1 - B.z0) * 128) & 127) * 128 + (Math.floor((x - B.x0) / (B.x1 - B.x0) * 128) & 127)];
  // big torn patches of clover and of sun-bleached grass, so the page is never one flat green
  for (let k = 0; k < 9; k++) { const cx = -16 + rnd() * 32, cz = -14 + rnd() * 26, r = 2.5 + rnd() * 3.5, n = 9;
    const pts = Array.from({ length: n }, (_, i) => { const a = i / n * 2 * PI, rr = r * (0.7 + rnd() * 0.5); return [cx + Math.cos(a) * rr, cz + Math.sin(a) * rr * 0.75]; });
    torn(closed(pts, 6), rgba(k % 2 ? C.clover : C.meadowLight, 0.55), rgba(k % 2 ? C.meadowDeep : '#e4ebc4', 0.22)); }
  // grass ticks in drifts, tiny flowers
  for (let k = 0; k < 2600; k++) { const x = B.x0 + rnd() * (B.x1 - B.x0), z = B.z0 + rnd() * (B.z1 - B.z0); if (at(x, z) < 0.42 && rnd() < 0.7) continue;
    if (rnd() < 0.86) { g.strokeStyle = rgba(rnd() < 0.5 ? C.clover : sh(C.meadow, 0.32), 0.85); g.lineWidth = 0.075 * ppu; g.lineCap = 'round'; g.beginPath(); g.moveTo(X(x), Z(z)); g.lineTo(X(x + (rnd() - 0.5) * 0.14), Z(z - 0.22 - rnd() * 0.18)); g.stroke(); }
    else { g.fillStyle = [C.cream, C.pink, C.lilac, C.yellow][Math.floor(rnd() * 4)]; for (let q = 0; q < 5; q++) { const t = q / 5 * 6.283; g.beginPath(); g.arc(X(x) + Math.cos(t) * 0.07 * ppu, Z(z) + Math.sin(t) * 0.07 * ppu, 0.055 * ppu, 0, 7); g.fill(); } g.fillStyle = C.yellow; g.beginPath(); g.arc(X(x), Z(z), 0.04 * ppu, 0, 7); g.fill(); } }
  // the pen: trodden straw and earth
  torn(closed([[-8.2, 0.1], [-4.6, -0.1], [-1.7, 0.2], [-1.6, 5.9], [-5.2, 6.1], [-8.8, 5.9]], 8), rgba('#d8c08a', 0.95), rgba('#efe0b8', 0.7));
  for (let k = 0; k < 700; k++) { const x = -8.4 + rnd() * 6.6, z = 0.3 + rnd() * 5.6; g.fillStyle = rnd() < 0.5 ? rgba('#a88a52', 0.6) : rgba('#f2e2b0', 0.8); g.save(); g.translate(X(x), Z(z)); g.rotate(rnd() * 3); g.fillRect(-0.12 * ppu, -0.02 * ppu, 0.24 * ppu, 0.04 * ppu); g.restore(); }
  // the trodden yard in front of the cottage and the path that bends twice down to the front edge
  torn(YARD, rgba(C.path, 0.85), rgba(C.pathLight, 0.7));
  torn(bandOf(PATH.pts, (t) => 0.62 + 0.12 * Math.sin(t * 9)), C.path, rgba(C.pathLight, 0.85));
  for (let k = 0; k < 260; k++) { const p = PATH.pts[Math.floor(rnd() * PATH.pts.length)], x = p[0] + (rnd() - 0.5) * 1.0, z = p[1] + (rnd() - 0.5) * 1.0;
    g.fillStyle = rnd() < 0.5 ? rgba(C.pathShade, 0.7) : rgba('#fffaf0', 0.8); g.beginPath(); g.ellipse(X(x), Z(z), 0.06 * ppu, 0.045 * ppu, rnd() * 3, 0, 7); g.fill(); }
  // stepping stones on the path
  for (let i = 1; i < PATH.pts.length - 1; i += 6) { const [x, z] = PATH.pts[i]; g.fillStyle = C.stone; g.beginPath(); g.ellipse(X(x + (rnd() - 0.5) * 0.3), Z(z), 0.34 * ppu, 0.24 * ppu, rnd(), 0, 7); g.fill();
    g.fillStyle = rgba('#f4efe4', 0.6); g.beginPath(); g.ellipse(X(x - 0.06), Z(z - 0.05), 0.2 * ppu, 0.12 * ppu, 0.2, 0, 7); g.fill(); }
  // the pond: a torn cream rim, two waters, ripple arcs, lily pads
  torn(POND.map(([x, z]) => [6 + (x - 6) * 1.12, 3.4 + (z - 3.4) * 1.14]), rgba(C.pathLight, 0.9), rgba('#fffaf0', 0.7));
  torn(POND, C.water, rgba('#dff0ee', 0.6));
  torn(POND.map(([x, z]) => [6 + (x - 6) * 0.6, 3.4 + (z - 3.4) * 0.55]), C.waterDeep, rgba(C.water, 0.6));
  for (let k = 0; k < 14; k++) { const x = 4.6 + rnd() * 3.2, z = 2.4 + rnd() * 2.0; if (inPoly(x, z, POND)) arc(x, z, 0.5 + rnd() * 0.5, 0.06, rgba('#eef7f2', 0.8), 0.07); }
  for (const [x, z, r] of [[4.9, 3.9, 0.32], [5.5, 4.3, 0.26], [7.1, 2.8, 0.3]]) { g.fillStyle = C.leaf; g.beginPath(); g.moveTo(X(x), Z(z)); g.arc(X(x), Z(z), r * ppu, 0.4, 6.0); g.closePath(); g.fill();
    g.fillStyle = C.pink; g.beginPath(); g.arc(X(x + 0.06), Z(z - 0.04), 0.09 * ppu, 0, 7); g.fill(); }
});

// ---- 6. the pieces ------------------------------------------------------------------------------------------------
// the post: a carved wooden pole with rings at 1, 5, 15, 30, 45, 60 min, a stone foot, a little roof cap
const POST = { y0: 1.05, y1: 7.9, h: (min) => Math.pow(min / 60, 0.6) };
const postY = (h) => POST.y0 + (POST.y1 - POST.y0) * h;
function sunPost() {
  const ticks = [[1, 0.22], [5, 0.3], [15, 0.42], [30, 0.36], [45, 0.3], [60, 0.46]];
  return collage('sunpost', 2.6, 9.4, [
    { c: C.stoneDark, f: (g) => { halfEll(g, 0, 1.1, 0.75); } },
    { c: C.stone, f: (g) => { halfEll(g, -0.25, 0.7, 0.55); halfEll(g, 0.42, 0.5, 0.42); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.woodDark, f: (g) => { rrect(g, -0.38, 0.4, 0.76, 7.9, 0.12); } },
    { c: C.wood, f: (g) => { rrect(g, -0.3, 0.46, 0.5, 7.8, 0.1); }, o: { lip: 0.9 } },
    { c: sh(C.wood, 0.22), f: (g) => { rrect(g, -0.22, 0.6, 0.14, 7.4, 0.07); }, o: { depth: 0.6, shadow: 0.4 } },
    { c: C.cream, f: (g) => { for (const [m, k] of ticks) { const y = postY(POST.h(m)); rrect(g, -0.38 - k * 0.5, y - 0.07, 0.76 + k, 0.14, 0.07); } }, o: { lip: 0.6, shadow: 1.1 } },
    { c: C.coral, f: (g) => { for (const [m] of ticks) if (m === 60 || m === 30 || m === 15) disc(g, 0.38 + 0.3, postY(POST.h(m)), 0.13); }, o: { depth: 0.6 } },
    { c: C.roofDark, f: (g) => { poly(g, [[-0.85, 8.25], [0.85, 8.25], [0, 9.1]]); } },
    { c: C.roof, f: (g) => { poly(g, [[-0.7, 8.32], [0.7, 8.32], [0, 8.95]]); }, o: { lip: 1 } },
    { c: C.yellow, f: (g) => disc(g, 0, 9.12, 0.16), o: { depth: 0.6 } },
    { c: rgba(C.woodDark, 0.6), print: true, f: (g) => { g.lineWidth = 0.04; for (let k = 0; k < 9; k++) { const y = 1.3 + k * 0.78; stroke(g, [[0.04, y], [0.1, y + 0.3], [0.05, y + 0.55]], 0.04); } } },
  ], { speck: 0.14 });
}
// the sun: a round sun with two rings of rays; it is a sprite on the phone (it slides down the post)
function sunCard() {
  const rays = (g, n, r0, r1, w, off) => { for (let i = 0; i < n; i++) { const a = off + i / n * 2 * PI; poly(g, [[Math.cos(a - w) * r0, 1.6 + Math.sin(a - w) * r0], [Math.cos(a) * r1, 1.6 + Math.sin(a) * r1], [Math.cos(a + w) * r0, 1.6 + Math.sin(a + w) * r0]]); } };
  return collage('sun', 3.6, 3.4, [
    { c: C.orange, f: (g) => { rays(g, 12, 0.9, 1.55, 0.2, 0); rrect(g, -0.2, 0, 0.4, 0.4, 0.05); } },
    { c: C.yellow, f: (g) => rays(g, 12, 0.85, 1.3, 0.16, PI / 12), o: { lip: 0.8, shadow: 1.1 } },
    { c: '#f9cf5a', f: (g) => disc(g, 0, 1.6, 0.98), o: { lip: 1, shadow: 1.3 }, glow: true },
    { c: '#fde59a', f: (g) => disc(g, -0.08, 1.7, 0.7), o: { depth: 0.6, lip: 0.6 }, glow: true },
    { c: '#fff2c4', f: (g) => { g.beginPath(); g.ellipse(-0.3, 2.02, 0.26, 0.15, -0.5, 0, 7); g.fill(); }, o: { depth: 0.5 } },
    { c: C.woodDark, f: (g) => rrect(g, -0.18, 0, 0.36, 0.65, 0.06) },
  ], { speck: 0.08, shade: 0.18 });
}
function moonCard() {
  return collage('moon', 3.0, 3.2, [
    { c: C.woodDark, f: (g) => { rrect(g, -0.16, 0, 0.32, 0.7, 0.06); g.beginPath(); g.arc(0, 1.6, 1.0, 0, 7); g.arc(0.42, 1.78, 0.84, 0, 7, true); g.fill(); } },
    { c: C.moon, f: (g) => { g.beginPath(); g.arc(0, 1.6, 0.94, 0, 7); g.arc(0.42, 1.78, 0.8, 0, 7, true); g.fill(); }, o: { lip: 1, shadow: 1.2 }, glow: true },
    { c: sh(C.moon, -0.12), f: (g) => { disc(g, -0.62, 1.3, 0.12); disc(g, -0.4, 0.92, 0.08); disc(g, -0.72, 1.9, 0.09); }, o: { depth: 0.5 } },
    { c: C.yellow, f: (g) => { const st = (x, y, r) => { g.beginPath(); for (let i = 0; i < 10; i++) { const a = -PI / 2 + i * PI / 5, rr = i % 2 ? r * 0.45 : r; g.lineTo(x + Math.cos(a) * rr, y + Math.sin(a) * rr); } g.closePath(); g.fill(); }; st(0.95, 2.7, 0.28); st(1.15, 1.55, 0.18); }, o: { lip: 0.8 }, glow: true },
  ], { speck: 0.06, shade: 0.15 });
}
function haystack() {
  return collage('haystack', 3.6, 2.9, [
    { c: C.strawDark, f: (g) => { halfEll(g, 0, 1.55, 2.25); } },
    { c: C.straw, f: (g) => { halfEll(g, -0.1, 1.35, 2.05); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.strawLight, f: (g) => { g.beginPath(); g.ellipse(-0.45, 1.5, 0.55, 0.45, -0.4, 0, 7); g.fill(); }, o: { depth: 0.6 } },
    { c: C.strawDark, f: (g) => { for (let k = 0; k < 3; k++) halfEll(g, -1.1 + k * 1.1, 0.5, 0.28, 0.5 + (k % 2) * 0.5); }, o: { lip: 0.6, depth: 0.6 } },
    { c: C.coral, f: (g) => { rrect(g, -1.45, 0.62, 2.9, 0.18, 0.05); }, o: { lip: 0.7 } },
    { c: rgba(C.strawDark, 0.85), print: true, f: (g) => { for (let k = 0; k < 22; k++) { const x = -1.1 + (k % 11) * 0.22, y = 0.95 + Math.floor(k / 11) * 0.55; stroke(g, [[x, y], [x + 0.08, y + 0.32]], 0.04); } } },
    { c: C.trunkDark, f: (g) => { rrect(g, 1.0, 0, 0.1, 2.4, 0.04); for (const dx of [-0.13, 0, 0.13]) rrect(g, 1.0 + dx, 2.3, 0.05, 0.36, 0.02); rrect(g, 0.85, 2.28, 0.4, 0.08, 0.03); } },
  ], { speck: 0.12 });
}
function lampPost() {
  return collage('lamp', 1.8, 4.2, [
    { c: C.iron, f: (g) => { rrect(g, -0.45, 0, 0.9, 0.3, 0.08); rrect(g, -0.11, 0.2, 0.22, 2.9, 0.06); poly(g, [[-0.5, 3.05], [0.5, 3.05], [0.38, 3.95], [-0.38, 3.95]]); poly(g, [[-0.58, 3.92], [0.58, 3.92], [0, 4.4]]); } },
    { c: C.ironLight, f: (g) => { rrect(g, -0.07, 0.3, 0.07, 2.7, 0.03); }, o: { depth: 0.5 } },
    { c: C.pane, f: (g) => poly(g, [[-0.36, 3.15], [0.36, 3.15], [0.28, 3.86], [-0.28, 3.86]]), o: { lip: 0, shade: 0.7, depth: 0.6 }, glow: true },
    { c: C.iron, f: (g) => { rrect(g, -0.04, 3.12, 0.08, 0.78, 0.02); rrect(g, -0.36, 3.46, 0.72, 0.07, 0.02); }, o: { depth: 0.4 } },
    { c: C.coral, f: (g) => disc(g, 0, 4.42, 0.12), o: { depth: 0.5 } },
  ], { speck: 0.08, shade: 0.2 });
}
function fence() {
  const posts = [-2.1, -0.7, 0.7, 2.1];
  return collage('fence', 5.2, 1.9, [
    { c: C.woodDark, f: (g) => { for (const x of posts) { rrect(g, x - 0.17, 0, 0.34, 1.35, 0.06); poly(g, [[x - 0.17, 1.3], [x + 0.17, 1.3], [x, 1.55]]); } } },
    { c: C.wood, f: (g) => { rrect(g, -2.4, 0.38, 4.8, 0.2, 0.05); rrect(g, -2.4, 0.9, 4.8, 0.2, 0.05); }, o: { lip: 0.9, shadow: 1.2 } },
    { c: sh(C.wood, 0.18), f: (g) => { for (const x of posts) rrect(g, x - 0.11, 0.05, 0.12, 1.3, 0.04); }, o: { depth: 0.5 } },
    { c: C.leafLight, f: (g) => { for (const x of [-1.6, 1.3]) for (const d of [-0.5, 0, 0.5]) leaf(g, x, 0.02, 0.5, PI / 2 + d, 0.3); }, o: { depth: 0.6 } },
    { c: C.cream, print: true, f: (g) => { for (const x of posts) for (const y of [0.48, 1.0]) disc(g, x, y, 0.04); } },
  ], { speck: 0.12 });
}
function sheep(flip = 1) {
  const f = (x) => x * flip;
  return collage('sheep', 2.6, 2.0, [
    { c: C.ink, f: (g) => { for (const x of [-0.55, -0.3, 0.3, 0.55]) rrect(g, f(x) - 0.08, 0, 0.16, 0.55, 0.06); } },
    { c: C.woolShade, f: (g) => { for (const [x, y, r] of [[-0.7, 0.85, 0.4], [-0.25, 1.1, 0.46], [0.25, 1.08, 0.44], [0.62, 0.82, 0.38], [0, 0.7, 0.5]]) disc(g, f(x), y, r); } },
    { c: C.wool, f: (g) => { for (const [x, y, r] of [[-0.62, 0.92, 0.32], [-0.2, 1.18, 0.38], [0.22, 1.14, 0.36], [0, 0.82, 0.4]]) disc(g, f(x), y, r); }, o: { lip: 1, shadow: 1.2 } },
    { c: '#4a3a36', f: (g) => { g.beginPath(); g.ellipse(f(0.95), 1.08, 0.28, 0.36, flip * 0.3, 0, 7); g.fill(); g.beginPath(); g.ellipse(f(0.78), 1.36, 0.16, 0.08, flip * -0.6, 0, 7); g.fill(); }, o: { lip: 0.8, shadow: 1.1 } },
    { c: C.wool, f: (g) => { for (const [x, y, r] of [[0.85, 1.4, 0.14], [1.0, 1.42, 0.12]]) disc(g, f(x), y, r); }, o: { depth: 0.5 } },
    { c: C.cream, print: true, f: (g) => { disc(g, f(1.02), 1.16, 0.05); } },
    { c: C.pink, print: true, f: (g) => { disc(g, f(1.08), 0.92, 0.05); } },
  ], { speck: 0.08 });
}
function mailbox() {
  return collage('mailbox', 1.6, 2.6, [
    { c: C.woodDark, f: (g) => { rrect(g, -0.1, 0, 0.2, 1.6, 0.04); rrect(g, -0.35, 0, 0.7, 0.18, 0.05); } },
    { c: C.coralDark, f: (g) => { rrect(g, -0.6, 1.5, 1.2, 0.62, 0.08); halfEll(g, 0, 0.6, 0.3, 2.08); } },
    { c: C.coral, f: (g) => { rrect(g, -0.52, 1.56, 1.04, 0.5, 0.06); halfEll(g, 0, 0.52, 0.24, 2.04); }, o: { lip: 1 } },
    { c: C.cream, f: (g) => { rrect(g, -0.3, 1.74, 0.6, 0.12, 0.04); }, o: { depth: 0.5 } },
    { c: C.yellow, f: (g) => { rrect(g, 0.52, 1.9, 0.08, 0.6, 0.03); rrect(g, 0.52, 2.38, 0.34, 0.2, 0.03); }, o: { lip: 0.6 } },
  ], { speck: 0.1 });
}
function reeds() {
  return collage('reeds', 2.4, 2.8, [
    { c: C.leafDark, f: (g) => { for (const [x, a, L] of [[-0.5, 0.3, 1.9], [-0.15, -0.1, 2.2], [0.25, 0.15, 1.7], [0.55, -0.35, 1.5]]) leaf(g, x, 0, L, PI / 2 + a, 0.14); rrect(g, -0.7, 0, 1.4, 0.16, 0.05); } },
    { c: C.leaf, f: (g) => { for (const [x, a, L] of [[-0.3, 0.12, 1.6], [0.08, -0.22, 1.8], [0.4, 0.3, 1.3]]) leaf(g, x, 0, L, PI / 2 + a, 0.14); }, o: { lip: 0.8 } },
    { c: C.trunkDark, f: (g) => { for (const [x, h] of [[-0.25, 2.2], [0.15, 2.45], [0.45, 1.9]]) { rrect(g, x - 0.02, 0, 0.04, h, 0.02); rrect(g, x - 0.1, h - 0.1, 0.2, 0.5, 0.1); } }, o: { lip: 0.6 } },
  ], { speck: 0.08 });
}
function flowers(seed, petal, petal2, centre) {
  const r = P2.rng(seed), fl = [[-0.62, 0.95, 0.36], [0.05, 1.42, 0.4], [0.72, 1.0, 0.36], [-0.2, 0.62, 0.3], [0.42, 0.5, 0.26]];
  const lv = Array.from({ length: 8 }, (_, i) => ({ a: PI * (0.08 + 0.84 * i / 7) + (r() - 0.5) * 0.1, L: 0.95 + r() * 0.35 }));
  return collage('flowers', 3.2, 2.2, [
    { c: C.leafDark, f: (g) => { for (const l of lv) leaf(g, 0, 0.02, l.L, l.a, 0.3); rrect(g, -0.5, 0, 1.0, 0.24, 0.08); for (const [x, y, s] of fl) disc(g, x, y, s * 1.02); } },
    { c: C.leaf, f: (g) => { lv.forEach((l, i) => { if (i % 2) leaf(g, 0, 0.04, l.L * 0.9, l.a, 0.26); }); }, o: { lip: 1 } },
    { c: petal, f: (g) => { fl.forEach(([x, y, s], k) => { g.fillStyle = k % 2 ? petal2 : petal; for (let q = 0; q < 5; q++) { const t = q / 5 * 6.283 + k; disc(g, x + Math.cos(t) * s * 0.52, y + Math.sin(t) * s * 0.52, s * 0.5); } }); }, o: { lip: 1, shadow: 1.3 } },
    { c: centre, f: (g) => { for (const [x, y, s] of fl) disc(g, x, y, s * 0.3); }, o: { depth: 0.6 } },
  ], { speck: 0.1 });
}
function tuft(seed, { w = 2.3, h = 1.7 } = {}) {
  const r = P2.rng(seed), bl = Array.from({ length: 9 }, (_, i) => { const t = i / 8 - 0.5; return { a: PI / 2 - t * 1.9 + (r() - 0.5) * 0.14, L: h * (0.98 - Math.abs(t) * 0.7 + r() * 0.1), x: t * w * 0.34, tone: i % 3 }; });
  return collage('tuft', w + 1.4, h + 0.5, [
    { c: C.leafDark, f: (g) => { for (const b of bl) if (b.tone === 0) leaf(g, b.x, 0, b.L, b.a, 0.2); rrect(g, -w * 0.3, 0, w * 0.6, 0.24, 0.08); } },
    { c: C.clover, f: (g) => { for (const b of bl) if (b.tone === 1) leaf(g, b.x, 0, b.L * 0.94, b.a, 0.2); }, o: { lip: 1 } },
    { c: C.leafLight, f: (g) => { for (const b of bl) if (b.tone === 2) leaf(g, b.x, 0, b.L * 0.86, b.a, 0.2); }, o: { lip: 1 } },
    { c: C.cream, f: (g) => { for (const b of [bl[2], bl[5], bl[7]]) { const x = b.x + Math.cos(b.a) * b.L * 0.86, y = Math.sin(b.a) * b.L * 0.86; g.beginPath(); g.ellipse(x, y, 0.2, 0.13, b.a, 0, 7); g.fill(); } }, o: { depth: 0.7, shadow: 1.2 } },
  ], { base: C.leafDark, speck: 0.12 });
}
// a round tree: a trunk and a crown of scalloped lobes, leaves in two greens, apples or blossom
function treeCard(seed, { Ht = 5.6, R = 2.1, fruit = C.coral }) {
  const r = P2.rng(seed), cy = Ht - R, lobes = Array.from({ length: 9 }, (_, i) => { const a = i / 9 * 2 * PI + r() * 0.3; return [Math.cos(a) * R * 0.62, cy + Math.sin(a) * R * 0.52, R * (0.48 + r() * 0.12)]; });
  const pts = cut((g) => { P2.fillLimb(g, 0, 0, 0.1, cy * 0.5, 0, cy, 0.62, 0.36); rrect(g, -0.55, 0, 1.1, 0.28, 0.1); for (const [x, y, rr] of lobes) disc(g, x, y, rr); disc(g, 0, cy, R * 0.7); }, { w: 2 * R + 1.6, h: Ht + 0.6, name: 'tree' });
  const paint = (P) => {
    P.fill(C.leafDark); P.felt(0.7);
    P.layer((g) => { P2.fillLimb(g, 0, 0, 0.1, cy * 0.5, 0, cy, 0.62, 0.36); rrect(g, -0.55, 0, 1.1, 0.28, 0.1); P2.fillLimb(g, 0, cy * 0.6, 0.5, cy * 0.8, 0.9, cy + 0.3, 0.2, 0.12); }, C.trunk, { lip: 0.9 });
    P.layer((g) => { for (const [x, y, rr] of lobes) disc(g, x, y, rr); disc(g, 0, cy, R * 0.7); }, C.leafDark, { lip: 0.9, shadow: 1.2 });
    P.layer((g) => { for (const [x, y, rr] of lobes.slice(0, 6)) disc(g, x - 0.12, y + 0.12, rr * 0.78); }, C.leaf, { lip: 0.9, shadow: 1.1, depth: 0.8 });
    P.layer((g) => { for (let k = 0; k < 22; k++) { const a = r() * 2 * PI, d = r() * R * 0.75; g.fillStyle = k % 3 ? C.leafLight : C.lime; leaf(g, Math.cos(a) * d - 0.2, cy + Math.sin(a) * d * 0.8 + 0.2, 0.48 + r() * 0.16, r() * 2 * PI, 0.34); } }, C.leafLight, { lip: 0.7, depth: 0.6, shadow: 0.7 });
    if (fruit) P.layer((g) => { for (let k = 0; k < 9; k++) { const a = r() * 2 * PI, d = R * (0.25 + r() * 0.55); disc(g, Math.cos(a) * d, cy + Math.sin(a) * d * 0.8, 0.17); } }, fruit, { lip: 1, shadow: 1.3, depth: 0.6 });
    P.innerShade(C.ink, { alpha: 0.22, blurPx: 8 });
  };
  return [pts, paint];
}
function firCard(seed, { Ht = 5.0 }) {
  const r = P2.rng(seed), tiers = [[0.9, 2.1, 1.0], [1.9, 1.75, 0.9], [2.85, 1.35, 0.85], [3.75, 0.95, 0.75]];
  const tier = (g, y, w, h) => poly(g, [[-w, y], [w, y], [w * 0.55, y + h * 0.35], [0, y + h * 1.3], [-w * 0.55, y + h * 0.35]]);
  const pts = cut((g) => { rrect(g, -0.22, 0, 0.44, 1.2, 0.06); for (const [y, w, h] of tiers) tier(g, y, w, h); }, { w: 4.8, h: Ht + 0.4, name: 'fir' });
  const paint = (P) => {
    P.fill(C.firDark); P.felt(0.7);
    P.layer((g) => rrect(g, -0.22, 0, 0.44, 1.2, 0.06), C.trunkDark, { lip: 0.7 });
    tiers.forEach(([y, w, h], i) => { P.layer((g) => tier(g, y, w, h), i % 2 ? C.fir : sh(C.fir, -0.08), { lip: 1, shadow: 1.3 });
      P.layer((g) => { for (let k = -2; k <= 2; k++) { g.fillStyle = k % 2 ? C.firLight : sh(C.firLight, 0.12); leaf(g, k * w * 0.32, y + 0.05, h * 0.5, PI / 2 - k * 0.22, 0.3); } }, C.firLight, { depth: 0.6, lip: 0.6 }); });
    P.layer((g) => { for (let k = 0; k < 5; k++) disc(g, (r() - 0.5) * 2.2, 1.2 + r() * 2.4, 0.1); }, C.cream, { depth: 0.5, shadow: 0.8 });
    P.innerShade(C.ink, { alpha: 0.22, blurPx: 8 });
  };
  return [pts, paint];
}
// the cottage: a box fold, plaster and timber, a teal door, glowing windows, a terracotta tiled roof
function cottage(x, z, yaw) {
  const w = 4.2, d = 3.0, wallH = 2.5, roofH = 2.2;
  const plaster = (P) => { P.gradient(sh(C.plaster, 0.04), sh(C.plaster, -0.08), 0.5); P.felt(0.7);
    P.marks('dot', { color: C.plasterShade, alpha: 0.5, size: 0.05, density: 0.5 }); };
  const win = (P, cx, cy, ww, hh) => {
    P.layer((g) => rrect(g, cx - ww / 2 - 0.12, cy - 0.12, ww + 0.24, hh + 0.24, 0.06), C.timber, { lip: 0.8, shadow: 1.1 });
    P.layer((g) => rrect(g, cx - ww / 2, cy, ww, hh, 0.04), C.pane, { lip: 0, shade: 0.8, depth: 0.6 });
    P.glow((g) => { g.fillStyle = '#fff'; g.fillRect(cx - ww / 2 + 0.03, cy + 0.03, ww - 0.06, hh - 0.06); });
    P.layer((g) => { rrect(g, cx - 0.04, cy, 0.08, hh); rrect(g, cx - ww / 2, cy + hh / 2 - 0.04, ww, 0.08); }, C.timber, { depth: 0.5, shadow: 0.6 });
    P.layer((g) => rrect(g, cx - ww / 2 - 0.2, cy - 0.32, ww + 0.4, 0.22, 0.06), C.leafDark, { lip: 0.8, shadow: 1.1 });
    P.layer((g) => { for (let k = 0; k < 5; k++) { g.fillStyle = [C.coral, C.pink, C.yellow, C.coral, C.lilac][k]; disc(g, cx - ww / 2 + 0.05 + k * (ww - 0.1) / 4, cy - 0.12, 0.11); } }, C.coral, { depth: 0.5, shadow: 0.8 });
  };
  const front = (P) => { const { box } = P; plaster(P);
    P.layer((g) => { rrect(g, box.x0 - 0.1, -0.05, box.w + 0.2, 0.28); rrect(g, box.x0 - 0.1, wallH - 0.22, box.w + 0.2, 0.26); rrect(g, box.x0 - 0.05, 0, 0.2, wallH); rrect(g, box.x1 - 0.15, 0, 0.2, wallH); }, C.timber, { lip: 0.8, shadow: 1.1 });
    P.layer((g) => { poly(g, [[box.x0 + 0.15, 0.25], [box.x0 + 0.3, 0.25], [box.x0 + 0.95, wallH - 0.22], [box.x0 + 0.8, wallH - 0.22]]); poly(g, [[box.x1 - 0.15, 0.25], [box.x1 - 0.3, 0.25], [box.x1 - 0.95, wallH - 0.22], [box.x1 - 0.8, wallH - 0.22]]); }, C.timberLight, { lip: 0.6, depth: 0.6, shadow: 0.7 });
    const dx = -0.55, arch = (g, hw, hh) => { g.beginPath(); g.moveTo(dx - hw, 0); g.lineTo(dx - hw, hh - hw); g.arc(dx, hh - hw, hw, PI, 0, true); g.lineTo(dx + hw, 0); g.closePath(); g.fill(); };
    P.layer((g) => arch(g, 0.56, 1.75), C.timber, { lip: 0.8, shadow: 1.2 });
    P.layer((g) => arch(g, 0.44, 1.62), C.door, { lip: 0.6, depth: 0.7 });
    P.draw((g) => { g.strokeStyle = rgba(C.doorDark, 0.85); g.lineCap = 'round'; for (const k of [-0.15, 0.15]) stroke(g, [[dx + k, 0.08], [dx + k, 1.35]], 0.045); g.fillStyle = C.yellow; disc(g, dx + 0.27, 0.8, 0.07); });
    P.layer((g) => { rrect(g, dx - 0.7, 0, 1.4, 0.16, 0.05); }, C.stone, { lip: 0.7, shadow: 1.1 });
    win(P, 1.1, 1.0, 0.86, 0.82);
    P.innerShade(C.ink, { alpha: 0.2, blurPx: 9 }); };
  const gable = (P) => { const { box } = P; plaster(P); const cx = (box.x0 + box.x1) / 2;
    P.layer((g) => { rrect(g, box.x0 - 0.1, -0.05, box.w + 0.2, 0.28); rrect(g, box.x0 - 0.1, wallH - 0.22, box.w + 0.2, 0.26); }, C.timber, { lip: 0.8 });
    P.layer([[box.x0 - 0.05, wallH - 0.05], [cx, wallH + roofH - 0.05], [box.x1 + 0.05, wallH - 0.05], [box.x1 - 0.25, wallH - 0.05], [cx, wallH + roofH - 0.4], [box.x0 + 0.25, wallH - 0.05]], C.timber, { lip: 0.7, shadow: 1 });
    win(P, cx, 0.9, 0.8, 0.8);
    P.layer((g) => disc(g, cx, wallH + 0.75, 0.32), C.timber, { lip: 0.8, shadow: 1.1 }); P.layer((g) => disc(g, cx, wallH + 0.75, 0.22), C.pane, { lip: 0, shade: 0.8, depth: 0.6 });
    P.glow((g) => { g.fillStyle = '#fff'; g.beginPath(); g.arc(cx, wallH + 0.75, 0.2, 0, 7); g.fill(); });
    P.innerShade(C.ink, { alpha: 0.22, blurPx: 9 }); };
  const roof = (P) => { const { box } = P; P.fill(C.roofDark); P.felt(0.7);
    const rows = 6, rh = (box.h - 0.2) / rows, r = P2.rng(23), n = Math.round(box.w / 0.42);
    for (let k = 0; k < rows; k++) { const yTop = box.y0 + (k + 1.25) * rh;
      P.layer((g) => { for (let i = -1; i <= n; i++) { const x0 = box.x0 + (i + (k % 2) * 0.5) * box.w / n; g.fillStyle = [C.roof, C.roofLight, sh(C.roof, -0.08), C.roof][Math.floor(r() * 4)]; g.beginPath(); g.moveTo(x0, yTop); g.lineTo(x0 + box.w / n - 0.03, yTop); g.lineTo(x0 + box.w / n - 0.03, yTop - rh * 0.85); g.arc(x0 + (box.w / n) / 2 - 0.015, yTop - rh * 0.85, (box.w / n) / 2 - 0.015, 0, PI); g.closePath(); g.fill(); } }, C.roof, { lip: 0.9, shade: 0.9, shadow: 1.3, depth: 0.9, felt: 0.5 }); }
    P.layer((g) => rrect(g, box.x0 - 0.1, box.y1 - 0.28, box.w + 0.2, 0.36), C.timber, { rim: 0.5, lip: 0.6, shadow: 1.2 });
    P.layer((g) => { for (let k = 0; k < 6; k++) { g.fillStyle = k % 2 ? C.leaf : C.leafLight; leaf(g, box.x0 + 0.4 + k * 0.28, box.y0 + 0.25 + (k % 2) * 0.15, 0.42, PI / 2 + (k - 2.5) * 0.3, 0.34); } }, C.leaf, { lip: 0.7, depth: 0.6, shadow: 1 }); };
  const n = boxFold({ w, d, wallH, roofH, overhang: 0.34, paper: H.paper, seed: 301, edgeWidth: 0.08, paints: { front, gable, roof }, print: { pxPerUnit: 40, effects: 1 } });
  return node(n, wallH + roofH, x, z, yaw, { level: true });
}
function bush(seed, x, z, yaw, petal = C.pink) {
  const r = P2.rng(seed), back = scallop(seed, 3.0, 1.85, 7), front = scallop(seed + 2, 2.2, 1.25, 5, 0.14);
  const paintBack = (P) => { P.gradient(sh(C.leafDark, 0.06), sh(C.leafDark, -0.14), 0.6); P.felt(0.7);
    P.layer((g) => { for (let k = 0; k < 14; k++) { const a = PI * (0.05 + 0.9 * k / 13), rr = 0.62 + r() * 0.3; g.fillStyle = k % 3 ? C.leaf : sh(C.leafDark, -0.12); leaf(g, Math.cos(a) * 1.5 * rr * 0.55, Math.sin(a) * 1.85 * rr * 0.5, 0.58, a + (r() - 0.5) * 0.6, 0.32); } }, C.leaf, { lip: 0.8, depth: 0.8 });
    P.layer((g) => { for (const [fx, fy] of [[-1.0, 1.0], [0.2, 1.55], [1.05, 0.95], [-0.45, 1.4]]) for (let q = 0; q < 5; q++) { const t = q / 5 * 6.283; disc(g, fx + Math.cos(t) * 0.11, fy + Math.sin(t) * 0.11, 0.1); } }, petal, { depth: 0.6, shadow: 1.2 });
    P.innerShade(C.ink, { alpha: 0.3, blurPx: 9 }); };
  const paintFront = (P) => { const c = '#86b466'; P.gradient(sh(c, 0.14), sh(c, -0.08), 0.6); P.felt(0.7);
    P.layer((g) => { for (let k = 0; k < 9; k++) { const a = PI * (0.1 + 0.8 * k / 8); g.fillStyle = k % 2 ? C.leafDark : C.leaf; leaf(g, 0, 0.02, 0.7 + (k % 3) * 0.12, a, 0.3); } }, C.leaf, { lip: 0.9 });
    P.layer((g) => { for (const [fx, fy] of [[-0.62, 0.55], [0.05, 0.9], [0.66, 0.52]]) for (let q = 0; q < 5; q++) { const t = q / 5 * 6.283 + 0.4; disc(g, fx + Math.cos(t) * 0.13, fy + Math.sin(t) * 0.13, 0.115); } }, petal, { shadow: 1.3 });
    P.layer((g) => { for (const [fx, fy] of [[-0.62, 0.55], [0.05, 0.9], [0.66, 0.52]]) disc(g, fx, fy, 0.075); }, C.yellow, { depth: 0.4, shadow: 0.5 });
    P.innerShade(C.ink, { alpha: 0.22, blurPx: 7 }); };
  return node(layeredCard([{ pts: back, paint: paintBack }, { pts: front, paint: paintFront, z: 0.4 }], card(x, z)), 1.85, x, z, yaw);
}


// ---- 6b. the pen, the barn, the chimney, and the cards the phone moves (animals, birds, butterflies, smoke) ----------
function penFence(len, { posts = 4, h = 1.1 } = {}) {
  const xs = Array.from({ length: posts }, (_, i) => -len / 2 + 0.25 + i * (len - 0.5) / (posts - 1));
  return collage('pen', len + 0.6, h + 0.6, [
    { c: C.woodDark, f: (g) => { for (const x of xs) { rrect(g, x - 0.15, 0, 0.3, h, 0.06); poly(g, [[x - 0.15, h - 0.05], [x + 0.15, h - 0.05], [x, h + 0.2]]); } } },
    { c: C.wood, f: (g) => { rrect(g, -len / 2, h * 0.3, len, 0.17, 0.05); rrect(g, -len / 2, h * 0.68, len, 0.17, 0.05); }, o: { lip: 0.9, shadow: 1.2 } },
    { c: sh(C.wood, 0.18), f: (g) => { for (const x of xs) rrect(g, x - 0.1, 0.05, 0.1, h - 0.1, 0.04); }, o: { depth: 0.5 } },
    { c: C.leafLight, f: (g) => { for (const x of [xs[0] + 0.5, xs[xs.length - 1] - 0.4]) for (const d of [-0.5, 0, 0.5]) leaf(g, x, 0.02, 0.42, PI / 2 + d, 0.3); }, o: { depth: 0.6 } },
    { c: C.cream, print: true, f: (g) => { for (const x of xs) for (const y of [h * 0.38, h * 0.76]) disc(g, x, y, 0.035); } },
  ], { speck: 0.12 });
}
function gate() {
  return collage('gate', 2.2, 1.6, [
    { c: C.woodDark, f: (g) => { rrect(g, -0.9, 0, 0.22, 1.25, 0.05); rrect(g, 0.68, 0, 0.22, 1.25, 0.05); } },
    { c: C.wood, f: (g) => { rrect(g, -0.9, 0.25, 1.8, 0.16, 0.05); rrect(g, -0.9, 0.9, 1.8, 0.16, 0.05); poly(g, [[-0.78, 0.33], [-0.6, 0.33], [0.78, 0.98], [0.6, 0.98]]); }, o: { lip: 0.9, shadow: 1.2 } },
    { c: C.yellow, f: (g) => disc(g, 0.78, 0.62, 0.09), o: { depth: 0.5 } },
  ], { speck: 0.12 });
}
function chimney() {
  return collage('chimney', 1.2, 5.8, [
    { c: C.roofDark, f: (g) => { rrect(g, -0.34, 0, 0.68, 5.1, 0.04); rrect(g, -0.44, 5.0, 0.88, 0.3, 0.05); } },
    { c: C.roof, f: (g) => { for (let y = 3.2; y < 5.0; y += 0.3) for (let x = -0.3 + (Math.round(y * 10) % 6 < 3 ? 0 : 0.15); x < 0.28; x += 0.3) rrect(g, x, y + 0.02, 0.26, 0.24, 0.04); }, o: { lip: 0.6, depth: 0.6 } },
    { c: C.stone, f: (g) => rrect(g, -0.42, 5.02, 0.84, 0.22, 0.05), o: { lip: 0.8 } },
  ], { speck: 0.1 });
}
function barn(x, z, yaw) {
  const w = 2.8, d = 2.2, wallH = 1.8, roofH = 1.4;
  const boards = (P) => { const { box } = P; P.fill(sh(C.coral, -0.15)); P.felt(0.7);
    P.layer((g) => { const n = Math.round(box.w / 0.32); for (let i = 0; i < n; i++) { g.fillStyle = [C.coral, sh(C.coral, 0.12), C.coralDark][(i * 5 + 1) % 3]; rrect(g, box.x0 + i * box.w / n + 0.02, box.y0 - 0.1, box.w / n - 0.04, box.h + 0.2, 0.03); } }, C.coral, { lip: 0.7, depth: 0.7 }); };
  const front = (P) => { const { box } = P; boards(P);
    P.layer((g) => { rrect(g, box.x0 - 0.1, -0.05, box.w + 0.2, 0.2); rrect(g, box.x0 - 0.1, wallH - 0.18, box.w + 0.2, 0.2); }, C.cream, { lip: 0.7 });
    P.layer((g) => rrect(g, -0.62, 0, 1.24, 1.4, 0.05), C.cream, { lip: 0.8, shadow: 1.2 });
    P.layer((g) => rrect(g, -0.5, 0, 1.0, 1.28, 0.04), '#3a2a26', { lip: 0, depth: 0.6 });
    P.layer((g) => { poly(g, [[-0.62, 0.05], [-0.5, 0.05], [0.62, 1.35], [0.5, 1.35]]); }, C.cream, { depth: 0.4, shadow: 0.5 });
    P.innerShade(C.ink, { alpha: 0.22, blurPx: 8 }); };
  const gable = (P) => { const { box } = P; boards(P); const cx = (box.x0 + box.x1) / 2;
    P.layer([[box.x0 - 0.05, wallH - 0.05], [cx, wallH + roofH - 0.05], [box.x1 + 0.05, wallH - 0.05], [box.x1 - 0.2, wallH - 0.05], [cx, wallH + roofH - 0.32], [box.x0 + 0.2, wallH - 0.05]], C.cream, { lip: 0.7, shadow: 1 });
    P.layer((g) => { g.beginPath(); g.moveTo(cx - 0.3, wallH + 0.2); g.lineTo(cx + 0.3, wallH + 0.2); g.lineTo(cx, wallH + 0.7); g.closePath(); g.fill(); }, C.strawLight, { lip: 0.6 });
    P.innerShade(C.ink, { alpha: 0.22, blurPx: 8 }); };
  const roof = (P) => { const { box } = P; P.fill(sh(C.straw, -0.3)); P.felt(0.7);
    const r = P2.rng(41); for (let k = 0; k < 4; k++) P.layer((g) => { for (let i = -1; i < 12; i++) { g.fillStyle = [C.straw, C.strawDark, C.strawLight][Math.floor(r() * 3)]; leaf(g, box.x0 + (i + (k % 2) * 0.5) * box.w / 10, box.y0 + (k + 1.3) * box.h / 4.4, box.h / 3.2, -PI / 2, 0.4); } }, C.straw, { lip: 0.8, shadow: 1.2, depth: 0.8 }); };
  const n = boxFold({ w, d, wallH, roofH, overhang: 0.25, paper: H.paper, seed: 351, edgeWidth: 0.08, paints: { front, gable, roof }, print: { pxPerUnit: 40, effects: 1 } });
  return node(n, wallH + roofH, x, z, yaw, { level: true });
}
function sheepCard(flip = 1, graze = false) {
  const f = (x) => x * flip, hx = graze ? 0.98 : 0.95, hy = graze ? 0.5 : 1.08, ha = graze ? flip * 1.0 : flip * 0.3;
  return collage('sheep', 2.6, 2.0, [
    { c: C.ink, f: (g) => { for (const x of [-0.55, -0.3, 0.3, 0.55]) rrect(g, f(x) - 0.08, 0, 0.16, 0.55, 0.06); } },
    { c: C.woolShade, f: (g) => { for (const [x, y, r] of [[-0.7, 0.85, 0.4], [-0.25, 1.1, 0.46], [0.25, 1.08, 0.44], [0.62, 0.82, 0.38], [0, 0.7, 0.5]]) disc(g, f(x), y, r); } },
    { c: C.wool, f: (g) => { for (const [x, y, r] of [[-0.62, 0.92, 0.32], [-0.2, 1.18, 0.38], [0.22, 1.14, 0.36], [0, 0.82, 0.4]]) disc(g, f(x), y, r); }, o: { lip: 1, shadow: 1.2 } },
    { c: '#4a3a36', f: (g) => { g.beginPath(); g.ellipse(f(hx), hy, 0.28, 0.36, ha, 0, 7); g.fill(); g.beginPath(); g.ellipse(f(hx - 0.17), hy + 0.28, 0.16, 0.08, -ha * 2, 0, 7); g.fill(); }, o: { lip: 0.8, shadow: 1.1 } },
    { c: C.wool, f: (g) => { for (const [x, y, r] of [[hx - 0.1, hy + 0.32, 0.14], [hx + 0.05, hy + 0.34, 0.12]]) disc(g, f(x), y, r); }, o: { depth: 0.5 } },
    { c: C.cream, print: true, f: (g) => { disc(g, f(hx + 0.07), hy + 0.08, 0.05); } },
    { c: C.pink, print: true, f: (g) => { disc(g, f(hx + 0.13), hy - 0.16, 0.05); } },
  ], { speck: 0.08 });
}
function cowCard(flip = 1, graze = false) {
  const f = (x) => x * flip, hx = graze ? 1.2 : 1.25, hy = graze ? 0.62 : 1.45, BR = '#7a4a34', CW = '#f3ead8';
  return collage('cow', 3.4, 2.6, [
    { c: C.ink, f: (g) => { for (const x of [-0.9, -0.62, 0.55, 0.82]) rrect(g, f(x) - 0.1, 0, 0.2, 0.8, 0.07); poly(g, [[f(-1.05), 1.35], [f(-1.35), 0.9], [f(-1.3), 0.86], [f(-1.0), 1.25]]); disc(g, f(-1.33), 0.86, 0.1); } },
    { c: CW, f: (g) => { rrect(g, -1.15, 0.65, 2.3, 0.95, 0.4); }, o: { lip: 1, shadow: 1.2 } },
    { c: BR, f: (g) => { g.beginPath(); g.ellipse(f(-0.5), 1.2, 0.36, 0.26, 0.3, 0, 7); g.fill(); g.beginPath(); g.ellipse(f(0.35), 0.95, 0.3, 0.22, -0.2, 0, 7); g.fill(); g.beginPath(); g.ellipse(f(-0.05), 1.48, 0.2, 0.12, 0, 0, 7); g.fill(); }, o: { depth: 0.6, lip: 0.6 } },
    { c: C.pink, f: (g) => { g.beginPath(); g.ellipse(f(0.05), 0.66, 0.24, 0.12, 0, 0, 7); g.fill(); }, o: { depth: 0.5 } },
    { c: CW, f: (g) => { g.beginPath(); g.ellipse(f(hx), hy, 0.34, 0.4, flip * (graze ? 0.9 : 0.15), 0, 7); g.fill(); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.pink, f: (g) => { g.beginPath(); g.ellipse(f(hx + (graze ? 0.12 : 0.1)), hy - 0.24, 0.22, 0.14, 0, 0, 7); g.fill(); }, o: { depth: 0.5, lip: 0.5 } },
    { c: BR, f: (g) => { g.beginPath(); g.ellipse(f(hx - 0.3), hy + 0.26, 0.18, 0.09, flip * -0.5, 0, 7); g.fill(); }, o: { depth: 0.5 } },
    { c: C.cream, f: (g) => { poly(g, [[f(hx - 0.12), hy + 0.32], [f(hx - 0.2), hy + 0.62], [f(hx - 0.02), hy + 0.36]]); poly(g, [[f(hx + 0.12), hy + 0.32], [f(hx + 0.22), hy + 0.6], [f(hx + 0.2), hy + 0.3]]); }, o: { depth: 0.5 } },
    { c: C.ink, print: true, f: (g) => { disc(g, f(hx + 0.06), hy + 0.1, 0.05); } },
    { c: C.yellow, f: (g) => disc(g, f(hx - 0.12), hy - 0.42, 0.11), o: { depth: 0.5 } },
  ], { speck: 0.08 });
}
function birdCard(up = true) {
  return collage('bird', 2.4, 1.6, [
    { c: '#4a5a78', f: (g) => { if (up) { blade(g, [-0.1, 0.6], [-0.5, 1.2], [-1.0, 1.35], 0.4); blade(g, [0.1, 0.6], [0.5, 1.2], [1.0, 1.35], 0.4); } else { blade(g, [-0.1, 0.62], [-0.55, 0.5], [-1.0, 0.2], 0.4); blade(g, [0.1, 0.62], [0.55, 0.5], [1.0, 0.2], 0.4); } g.beginPath(); g.ellipse(0, 0.6, 0.42, 0.2, 0, 0, 7); g.fill(); poly(g, [[-0.4, 0.6], [-0.75, 0.75], [-0.75, 0.45]]); } },
    { c: C.cream, f: (g) => { g.beginPath(); g.ellipse(0.05, 0.55, 0.3, 0.1, 0, 0, 7); g.fill(); }, o: { depth: 0.5 } },
    { c: C.orange, f: (g) => poly(g, [[0.4, 0.62], [0.58, 0.6], [0.4, 0.56]]) },
  ], { speck: 0.05, shade: 0.15 });
}
function butterflyCard(open = true) {
  const s = open ? 1 : 0.45;
  return collage('butterfly', 1.4, 1.2, [
    { c: C.coralDark, f: (g) => { g.beginPath(); g.ellipse(-0.3 * s, 0.7, 0.32 * s, 0.26, -0.4, 0, 7); g.ellipse(0.3 * s, 0.7, 0.32 * s, 0.26, 0.4, 0, 7); g.fill(); g.beginPath(); g.ellipse(-0.22 * s, 0.38, 0.2 * s, 0.17, 0.4, 0, 7); g.ellipse(0.22 * s, 0.38, 0.2 * s, 0.17, -0.4, 0, 7); g.fill(); } },
    { c: C.yellow, f: (g) => { disc(g, -0.32 * s, 0.72, 0.1 * s + 0.02); disc(g, 0.32 * s, 0.72, 0.1 * s + 0.02); }, o: { depth: 0.5 } },
    { c: C.ink, f: (g) => rrect(g, -0.04, 0.25, 0.08, 0.6, 0.04) },
  ], { speck: 0.04, shade: 0.12 });
}
function puffCard() {
  return collage('puff', 1.6, 1.3, [
    { c: '#d9d2c8', f: (g) => { for (const [x, y, rr] of [[-0.35, 0.45, 0.35], [0.05, 0.62, 0.42], [0.4, 0.42, 0.32], [0, 0.35, 0.33]]) disc(g, x, y, rr); } },
    { c: '#efe9df', f: (g) => { for (const [x, y, rr] of [[-0.25, 0.55, 0.22], [0.08, 0.72, 0.26]]) disc(g, x, y, rr); }, o: { depth: 0.6 } },
  ], { speck: 0.04, shade: 0.12 });
}

// ---- 7. placement -------------------------------------------------------------------------------------------------
const EDGE = 0.06;
const card = (x, z) => ({ ...H.cardOpts(x, z), pxPerUnit: 40, effects: 1, edgeWidth: EDGE });
const node = (n, height, x, z, yaw = null, o = {}) => H.popup(null, null, { node: n, height, x, z, yaw: yaw ?? Math.atan2(H.camera.position.x - x, H.camera.position.z - z) * 0.6, effects: 1, ...o });
const put = (pp, x, z, o = {}) => H.popup(pp[0], pp[1], { x, z, effects: 1, edge: EDGE, ...o });
const face = (x, z, off = 0) => Math.atan2(H.camera.position.x - x, H.camera.position.z - z) * 0.6 + off;
const cross = (A, B, x, z, height, yaw) => node(crossCard(A[0], { ...card(x, z), paint: A[1], back: A[1], second: { pts: B[0], paint: B[1], back: B[1] } }), height, x, z, face(x, z, yaw));

const PX = -5.3, PZ = -4.6;                                      // the post
const postH = put(sunPost(), PX, PZ, { yaw: face(PX, PZ, 0.02), level: true });
const sunH = put(sunCard(), PX, PZ + 0.32, { yaw: face(PX, PZ, 0.02), level: true });
const moonH = put(moonCard(), PX, PZ + 0.32, { yaw: face(PX, PZ, 0.02), level: true });
H.glowing(sunH.group); H.glowing(moonH.group);
cottage(1.5, -2.6, 0.12);
cross(treeCard(11, { Ht: 6.0, R: 2.2 }), treeCard(12, { Ht: 6.0, R: 2.1 }), -1.9, -5.2, 6, 0.3);
cross(treeCard(13, { Ht: 5.2, R: 1.9, fruit: C.cream }), treeCard(14, { Ht: 5.2, R: 1.8, fruit: C.cream }), 5.6, -4.6, 5.2, -0.3);
cross(firCard(21, { Ht: 5.2 }), firCard(22, { Ht: 5.2 }), 7.6, -1.6, 5.2, 0.4);
cross(firCard(23, { Ht: 4.4 }), firCard(24, { Ht: 4.4 }), -9.6, -3.0, 4.4, 0.2);
put(haystack(), -3.0, -1.5, { yaw: face(-3.0, -1.5, 0.08), level: true });
const lampH = put(lampPost(), -1.3, 0.9, { yaw: face(-1.3, 0.9, 0.04) }); H.glowing(lampH.group); H.lamp(-1.3, 3.5, 1.1, 1, 9);
H.lamp(0.9, 1.6, -1.0, 0.7, 7);                                   // the windows' warm spill onto the yard

// the farm's signboard: a wooden board on two legs with a pinned paper sheet; the widget writes the time on the sheet
const SIGN_FACE = [-2.85, 1.5, 2.85, 4.55];          // the sheet, in the card's own units: x0, y0, x1, y1
function signBoard() {
  return collage('sign', 7.4, 5.4, [
    { c: C.woodDark, f: (g) => { rrect(g, -2.75, 0, 0.38, 2.0, 0.06); rrect(g, 2.37, 0, 0.38, 2.0, 0.06); rrect(g, -3.35, 1.05, 6.7, 3.95, 0.3); } },
    { c: C.wood, f: (g) => { for (let i = 0; i < 4; i++) rrect(g, -3.18, 1.2 + i * 0.93, 6.36, 0.86, 0.12); }, o: { lip: 0.9, depth: 0.7 } },
    { c: sh(C.wood, 0.16), f: (g) => { rrect(g, -2.7, 0.05, 0.14, 1.0, 0.04); rrect(g, 2.42, 0.05, 0.14, 1.0, 0.04); }, o: { depth: 0.5 } },
    { c: '#f4e8c8', f: (g) => rrect(g, SIGN_FACE[0], SIGN_FACE[1], SIGN_FACE[2] - SIGN_FACE[0], SIGN_FACE[3] - SIGN_FACE[1], 0.1), o: { lip: 0.9, shadow: 1.3, shade: 0.5 } },
    { c: C.coral, f: (g) => { for (const [x, y] of [[-2.6, 4.3], [2.6, 4.3], [-2.6, 1.75], [2.6, 1.75]]) disc(g, x, y, 0.12); }, o: { depth: 0.5, shadow: 0.8 } },
    { c: C.leafLight, f: (g) => { for (const x of [-2.9, 2.9]) for (const d of [-0.5, 0, 0.5]) leaf(g, x, 0.02, 0.55, PI / 2 + d, 0.3); }, o: { depth: 0.6 } },
  ], { speck: 0.12, shade: 0.22 });
}
const SX = WIDE ? 6.4 : 4.7, SZ = 1.0;                // straight at the camera, so the time reads flat
const signH = put(signBoard(), SX, SZ, { yaw: Q.has('syaw') ? Number(Q.get('syaw')) : 0, scale: WIDE ? 1.22 : 0.85 });
put(mailbox(), WIDE ? 2.4 : 1.0, WIDE ? 0.6 : -0.2, { yaw: face(2.5, 0.6, -0.05) });
put(reeds(), 8.3, 2.9, { yaw: face(8.3, 2.9, -0.1) });
bush(41, -9.0, 5.4, face(-9.0, 5.4, 0.1));
bush(45, 4.3, -0.9, face(4.3, -0.9, -0.1), C.lilac);
put(flowers(81, C.coral, '#e8765a', C.yellow), 0.0, 4.0, { yaw: face(0.0, 4.0, 0.05) });
put(flowers(83, C.yellow, C.cream, C.coral), -5.4, -2.9, { yaw: face(-5.4, -2.9, 0.08), scale: 0.9 });
put(flowers(85, C.lilac, C.pink, C.yellow), -0.6, -0.8, { yaw: face(-0.6, -0.8, -0.05), scale: 0.8 });
put(tuft(61), -7.4, 7.6, { yaw: face(-7.4, 7.6, 0.1), scale: 1.2 });
put(tuft(63), 1.8, 7.2, { yaw: face(1.8, 7.2, -0.05), scale: 1.3 });
put(tuft(65), 6.4, 6.4, { yaw: face(6.4, 6.4, -0.1), scale: 1.2 });

// the pen: a back fence and a slanted side fence; the front fence is a sprite (the animals go behind it)
put(penFence(4.4), -3.9, 0.3, { yaw: face(-3.9, 0.3, 0) });
put(gate(), -1.2, 5.0, { yaw: face(-1.2, 5.0, 0.55) });
barn(-7.0, -1.1, 0.5);
put(chimney(), 2.6, -3.4, { yaw: face(2.6, -3.4, 0.12) });

// ---- 7c. the time's own numerals: cut card, two layers (a dark base and a terracotta face), lit from inside at dusk
// like the windows. Each glyph is a sprite rendered on the sign's sheet; the widget shows the right one in each place.
const GLYPH_W = 0.36;                                  // stroke width of the cut, in glyph units (a glyph is 1 x 1.6)
function glyphPath(g, ch) {
  const L = (pts) => { g.beginPath(); pts.forEach(([x, y], i) => (i ? g.lineTo(x, y) : g.moveTo(x, y))); g.stroke(); };
  const E = (cx, cy, rx, ry) => { g.beginPath(); g.ellipse(cx, cy, rx, ry, 0, 0, 7); g.stroke(); };
  const Q = (a, c, b) => { g.beginPath(); g.moveTo(...a); g.quadraticCurveTo(...c, ...b); g.stroke(); };
  const B = (a, c1, c2, b) => { g.beginPath(); g.moveTo(...a); g.bezierCurveTo(...c1, ...c2, ...b); g.stroke(); };
  switch (ch) {
    case '0': E(0.5, 0.8, 0.31, 0.62); break;
    case '1': L([[0.24, 1.22], [0.56, 1.54], [0.56, 0.08]]); L([[0.28, 0.08], [0.82, 0.08]]); break;
    case '2': B([0.18, 1.18], [0.2, 1.64], [0.84, 1.64], [0.8, 1.12]); L([[0.8, 1.12], [0.2, 0.1], [0.84, 0.1]]); break;
    case '3': B([0.2, 1.36], [0.4, 1.66], [0.92, 1.5], [0.46, 0.86]); B([0.46, 0.86], [0.98, 0.8], [0.82, -0.08], [0.18, 0.26]); break;
    case '4': L([[0.64, 0.06], [0.64, 1.54], [0.12, 0.52], [0.9, 0.52]]); break;
    case '5': L([[0.8, 1.52], [0.26, 1.52], [0.22, 0.94]]); B([0.22, 0.94], [0.7, 1.16], [0.96, 0.72], [0.78, 0.32]); Q([0.78, 0.32], [0.6, -0.02], [0.18, 0.2]); break;
    case '6': Q([0.76, 1.5], [0.2, 1.36], [0.2, 0.56]); E(0.5, 0.46, 0.3, 0.38); break;
    case '7': L([[0.16, 1.52], [0.86, 1.52], [0.42, 0.06]]); break;
    case '8': E(0.5, 1.18, 0.26, 0.32); E(0.5, 0.45, 0.32, 0.38); break;
    case '9': E(0.5, 1.12, 0.3, 0.38); Q([0.8, 1.06], [0.82, 0.22], [0.26, 0.1]); break;
    case ':': g.beginPath(); g.arc(0.5, 0.36, 0.26, 0, 7); g.fill(); break;   // one dot (a card is one piece): the widget puts it twice
  }
}
function glyphCard(ch) {
  const drawW = (w) => (g) => { g.lineWidth = w; g.lineCap = g.lineJoin = 'round'; g.strokeStyle = g.fillStyle; glyphPath(g, ch); };
  return collage('glyph', 1.6, 2.2, [
    { c: '#3f2419', f: (g) => { g.save(); g.translate(-0.5, 0.12); drawW(GLYPH_W + 0.1)(g); g.restore(); } },
    { c: C.roofDark, f: (g) => { g.save(); g.translate(-0.5, 0.12); drawW(GLYPH_W - 0.02)(g); g.restore(); }, o: { lip: 1, shadow: 1.2 }, glow: true },
    { c: C.roofLight, f: (g) => { g.save(); g.translate(-0.54, 0.16); drawW(GLYPH_W * 0.34)(g); g.restore(); }, o: { depth: 0.5, lip: 0.5 }, glow: true },
  ], { speck: 0.05, shade: 0.15 });
}
// the glyphs stand on the sheet's middle, a hair in front of it (the widget moves each to its place)
const GS = (WIDE ? 1.22 : 0.85) * 1.07;                           // glyph scale (a glyph is 1.6 units tall times this)
const SHEET_MID = (SIGN_FACE[1] + SIGN_FACE[3]) / 2 * (WIDE ? 1.22 : 0.85);
const GLYPHS = '0123456789:';
// the cards the phone moves: rendered alone, one by one, in every light (?job=sprites2)
const REF = [-4.8, 3.0], SPR = {};
function sprite(name, pp, x, z, y = 0, o = {}) { const hd = put(pp, x, z, { yaw: face(x, z, 0), ...o }); hd.group.position.y += y; SPR[name] = { h: hd, x, y, z }; return hd; }
sprite('fence', penFence(7.0, { posts: 6, h: 0.95 }), -5.2, 5.9);
sprite('sheepR', sheepCard(1), REF[0], REF[1], 0, { scale: 1.0 }); sprite('sheepL', sheepCard(-1), REF[0], REF[1], 0, { scale: 1.0 });
sprite('sheepGR', sheepCard(1, true), REF[0], REF[1], 0, { scale: 1.0 }); sprite('sheepGL', sheepCard(-1, true), REF[0], REF[1], 0, { scale: 1.0 });
sprite('cowR', cowCard(1), REF[0], REF[1], 0, { scale: 1.08 }); sprite('cowL', cowCard(-1), REF[0], REF[1], 0, { scale: 1.08 });
sprite('cowGR', cowCard(1, true), REF[0], REF[1], 0, { scale: 1.08 }); sprite('cowGL', cowCard(-1, true), REF[0], REF[1], 0, { scale: 1.08 });
sprite('birdA', birdCard(true), -1, 0, 5.5, { scale: 0.7 }); sprite('birdB', birdCard(false), -1, 0, 5.5, { scale: 0.7 });
sprite('flyA', butterflyCard(true), -1, 2, 2.0, { scale: 0.6 }); sprite('flyB', butterflyCard(false), -1, 2, 2.0, { scale: 0.6 });
sprite('puff', puffCard(), 2.6, -3.4, 5.4, { scale: 0.8 });
for (const ch of GLYPHS) { const hd = sprite('g' + (ch === ':' ? 'c' : ch), glyphCard(ch), SX, SZ + 0.14, SHEET_MID - 0.92 * GS, { scale: GS, yaw: 0 }); H.glowing(hd.group); }

// ---- 7b. the wide frame's own edges: a well and a vegetable patch on the right, an orchard corner on the left
function well() {
  return collage('well', 3.0, 4.0, [
    { c: C.stoneDark, f: (g) => { rrect(g, -1.2, 0, 2.4, 1.3, 0.2); } },
    { c: C.stone, f: (g) => { for (let r = 0; r < 3; r++) for (let i = 0; i < 4; i++) rrect(g, -1.12 + i * 0.58 + (r % 2) * 0.29, 0.06 + r * 0.42, 0.52, 0.36, 0.08); }, o: { lip: 0.8, depth: 0.7 } },
    { c: C.woodDark, f: (g) => { rrect(g, -1.05, 1.2, 0.18, 1.9, 0.05); rrect(g, 0.87, 1.2, 0.18, 1.9, 0.05); rrect(g, -0.95, 2.35, 1.9, 0.12, 0.04); } },
    { c: C.roof, f: (g) => { poly(g, [[-1.45, 2.95], [1.45, 2.95], [0, 3.75]]); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.roofLight, f: (g) => { poly(g, [[-1.1, 3.02], [1.1, 3.02], [0, 3.6]]); }, o: { depth: 0.6 } },
    { c: C.wood, f: (g) => { rrect(g, -0.3, 1.55, 0.6, 0.55, 0.08); }, o: { lip: 0.8, shadow: 1.1 } },
    { c: C.ironLight, print: true, f: (g) => { g.lineWidth = 0.05; stroke(g, [[0, 2.35], [0, 2.1]], 0.05); rrect(g, -0.3, 1.75, 0.6, 0.06); } },
  ], { speck: 0.14 });
}
function cabbages(seed) {
  const r = P2.rng(seed);
  return collage('cabbages', 4.6, 1.6, [
    { c: '#8a6040', f: (g) => halfEll(g, 0, 2.1, 0.35) },
    { c: '#6f9a55', f: (g) => { for (let i = 0; i < 5; i++) { const x = -1.6 + i * 0.8; for (const d of [-0.6, 0, 0.6]) leaf(g, x, 0.15, 0.62, PI / 2 + d, 0.42); } } },
    { c: '#a8c878', f: (g) => { for (let i = 0; i < 5; i++) disc(g, -1.6 + i * 0.8 + (r() - 0.5) * 0.06, 0.55, 0.3); }, o: { lip: 1, shadow: 1.2 } },
    { c: '#d6e6a8', f: (g) => { for (let i = 0; i < 5; i++) disc(g, -1.66 + i * 0.8, 0.62, 0.15); }, o: { depth: 0.6 } },
    { c: C.orange, f: (g) => { for (const x of [-1.2, 0.4, 1.2]) { poly(g, [[x - 0.08, 0.2], [x + 0.08, 0.2], [x, -0.1]]); } }, o: { depth: 0.5 } },
  ], { speck: 0.1 });
}
if (WIDE) {
  put(well(), 11.9, -0.8, { yaw: face(11.9, -0.8, -0.12), level: true });
  put(cabbages(91), 12.2, 2.7, { yaw: face(12.2, 2.7, -0.1) });
  put(cabbages(93), 12.8, 3.9, { yaw: face(12.8, 3.9, -0.1) });
  cross(treeCard(15, { Ht: 5.8, R: 2.1 }), treeCard(16, { Ht: 5.8, R: 2.0 }), 12.6, -3.6, 5.8, -0.3);
  cross(firCard(25, { Ht: 4.8 }), firCard(26, { Ht: 4.8 }), 14.4, 0.4, 4.8, -0.3);
  bush(47, 13.2, 5.2, face(13.2, 5.2, -0.1));
  put(flowers(87, C.pink, C.cream, C.yellow), 9.4, 5.6, { yaw: face(9.4, 5.6, -0.05) });
  cross(treeCard(17, { Ht: 5.4, R: 2.0, fruit: C.coral }), treeCard(18, { Ht: 5.4, R: 1.9, fruit: C.coral }), -12.4, -2.6, 5.4, 0.3);
  cross(firCard(27, { Ht: 4.6 }), firCard(28, { Ht: 4.6 }), -13.8, 1.6, 4.6, 0.3);
  put(haystack(), -11.6, 3.8, { yaw: face(-11.6, 3.8, 0.1), level: true, scale: 0.85 });
  put(flowers(89, C.lilac, C.cream, C.yellow), -10.4, 6.4, { yaw: face(-10.4, 6.4, 0.05) });
  put(tuft(67), -13.4, 7.0, { yaw: face(-13.4, 7.0, 0.1), scale: 1.2 });
  put(tuft(69), 11.0, 7.4, { yaw: face(11.0, 7.4, -0.1), scale: 1.2 });
}
H.setHero(H.popup(null, null, { node: new THREE.Group(), height: 0.1, x: 0, z: 0, yaw: 0 }));   // no hero: an empty handle
H.start();

// ---- 8. switches and jobs -----------------------------------------------------------------------------------------
const pc = window.__papercraft, lens = pc.post;
const beyond = H.scene.children.find((o) => o.isMesh && o !== sheet && o.geometry.type === 'PlaneGeometry');
const mats0 = [sheet.material, beyond.material, H.scene.background];
function backdrop(c) {
  if (!c) { sheet.material = mats0[0]; beyond.material = mats0[1]; H.scene.background = mats0[2]; return; }
  const m = new THREE.MeshBasicMaterial({ color: c === 'white' ? 0xffffff : 0x000000 });
  sheet.material = m; beyond.material = m; H.scene.background = new THREE.Color(c === 'white' ? 0xffffff : 0x000000);
}
const settle = () => { for (const h of H.hinges) { h.swayAmp = 0; h.reset(1); } pc.step(1 / 60); };
const draw = () => lens.render(0);
const save = (name) => post('/save?name=' + encodeURIComponent(name), H.renderer.domElement.toDataURL('image/png'));
const clean = () => { lens.o.grain = 0; lens.o.chroma = 0; lens.apply(); };
const ghost = (grp, on) => grp.traverse((m) => { if (m.isMesh) for (const mat of [].concat(m.material)) { mat.colorWrite = !on; mat.depthWrite = !on; } });
const all = [];
H.scene.traverse((o) => { if (o.isMesh && o !== sheet && o !== beyond) all.push(o); });

sunH.group.visible = Q.has('sun'); moonH.group.visible = Q.has('moon');
sunH.group.traverse((o) => o.userData.setGlow?.(0.45)); moonH.group.traverse((o) => o.userData.setGlow?.(0.7));
for (const h of [sunH, moonH]) h.group.position.y += postY(1) - 1.6;      // up to the post's top ring
if (Q.has('clean') || Q.has('job')) clean();
if (Q.has('bg')) backdrop(Q.get('bg'));

async function job(kind) {
  log(`build ${pc.buildMs} ms, frame ${pc.frame.w}x${pc.frame.h}, state ${STATE}`);
  settle();
  if (kind === 'state') { sunH.group.visible = false; moonH.group.visible = false; for (const n in SPR) SPR[n].h.group.visible = n === 'fence'; ghost(SPR.fence.h.group, true); draw(); await save(`${OUT}/state_${STATE}.png`); }
  if (kind === 'sprites2') {
    const cam = H.camera, proj = (x, y, z) => { const q = new THREE.Vector3(x, y, z).project(cam); return [+((q.x * 0.5 + 0.5) * pc.frame.w).toFixed(1), +((1 - (q.y * 0.5 + 0.5)) * pc.frame.h).toFixed(1)]; };
    const unit = (x, z) => { const a = proj(x - 0.5, 0, z), b = proj(x + 0.5, 0, z); return +Math.hypot(b[0] - a[0], b[1] - a[1]).toFixed(2); };
    const o = lens.o, ao0 = o.ao, el0 = o.edgeLine, flat = (on) => { o.ao = on ? 0 : ao0; o.edgeLine = on ? 0 : el0; lens.apply(); };
    const meta = { frame: [pc.frame.w, pc.frame.h], sprites: {}, ref: { at: proj(REF[0], 0, REF[1]), unit: unit(REF[0], REF[1]) } };
    const pt = (x, z) => [...proj(x, 0, z), unit(x, z)];
    meta.slots = []; for (const [z, xs] of [[1.4, [-5.6, -3.8, -2.1]], [2.5, [-6.4, -4.7, -3.0]], [3.6, [-5.6, -3.8, -2.1]], [4.6, [-6.4, -4.7, -3.0]], [5.4, [-5.6, -3.8]]]) for (const x of xs) meta.slots.push(pt(x, z));
    meta.out = [[-1.7, 4.6], [-0.7, 5.0], [0.5, 5.6], [1.4, 7.0], [1.5, 8.6], [1.0, 11.5]].map(([x, z]) => pt(x, z));
    meta.barn = [[-6.7, 0.1], [-6.4, 1.0]].map(([x, z]) => pt(x, z));
    { const m = []; signH.group.traverse((o) => { if (o.isMesh && !m.length) m.push(o); }); const [x0, y0, x1, y1] = SIGN_FACE, at = (x, y) => { const q = m[0].localToWorld(new THREE.Vector3(x, y, 0.05)).project(cam); return [+((q.x * 0.5 + 0.5) * pc.frame.w).toFixed(1), +((1 - (q.y * 0.5 + 0.5)) * pc.frame.h).toFixed(1)]; };
      meta.sign = [at(x0, y1), at(x1, y1), at(x1, y0), at(x0, y0)]; }
    meta.glyph = { scale: GS, pitch: 1.05 * GS, colon: 0.58 * GS, up: 0.66 * GS };
    meta.chimney = proj(2.6, 5.35, -3.4); meta.flowers = [proj(0.0, 1.4, 4.0), proj(-5.4, 1.3, -2.9), proj(-0.6, 1.1, -0.8)];
    for (const m of all) m.visible = false;
    flat(true); backdrop('black'); draw(); await save(`${OUT}/spr/${STATE}_B0.png`); backdrop('white'); draw(); await save(`${OUT}/spr/${STATE}_W0.png`);
    for (const n in SPR) {
      const s = SPR[n]; s.h.group.visible = true; s.h.group.traverse((x) => { if (x.isMesh) x.visible = true; });
      meta.sprites[n] = { foot: proj(s.x, s.y, s.z), unit: unit(s.x, s.z) };
      backdrop('black'); draw(); await save(`${OUT}/spr/${STATE}_${n}_B.png`); backdrop('white'); draw(); await save(`${OUT}/spr/${STATE}_${n}_W.png`);
      s.h.group.traverse((x) => { if (x.isMesh) x.visible = false; });
    }
    backdrop(null); flat(false);
    await post(`/save?name=${OUT}/spr/meta.json`, JSON.stringify(meta));
  }
  if (kind === 'sprites' || kind === 'moon') {
    const who = kind === 'moon' ? moonH : sunH, cam = H.camera;
    const proj = (v) => { const q = v.clone().project(cam); return [+((q.x * 0.5 + 0.5) * pc.frame.w).toFixed(1), +((1 - (q.y * 0.5 + 0.5)) * pc.frame.h).toFixed(1)]; };
    // the post's scale in frame pixels: where the sun's centre sits at h = 1 and at h = 0
    const base = new THREE.Vector3(); postH.group.getWorldPosition(base);
    const at = (h) => proj(new THREE.Vector3(base.x, postY(h), base.z + 0.32));
    const meta = { frame: [pc.frame.w, pc.frame.h], top: at(1), bottom: at(0), ticks: [1, 5, 15, 30, 45, 60].map((m) => [m, ...at(POST.h(m))]) };
    const o = lens.o, ao0 = o.ao, el0 = o.edgeLine, flat = (on) => { o.ao = on ? 0 : ao0; o.edgeLine = on ? 0 : el0; lens.apply(); };
    for (const m of all) m.visible = false;
    who.group.visible = true; who.group.traverse((x) => { if (x.isMesh) x.visible = true; });
    draw(); await save(`${OUT}/${kind}_C.png`);
    flat(true); backdrop('black'); draw(); await save(`${OUT}/${kind}_B.png`); backdrop('white'); draw(); await save(`${OUT}/${kind}_W.png`);
    who.group.visible = false; draw(); await save(`${OUT}/${kind}_W0.png`); backdrop('black'); draw(); await save(`${OUT}/${kind}_B0.png`); backdrop(null); flat(false);
    await post(`/save?name=${OUT}/${kind}_meta.json`, JSON.stringify(meta));
  }
  if (kind === 'hero') {
    // the stampede's cards, big: each one alone, the camera square in front of it (for the app's full-screen finale)
    const cam = H.camera, o = lens.o, ao0 = o.ao, el0 = o.edgeLine, flat = (on) => { o.ao = on ? 0 : ao0; o.edgeLine = on ? 0 : el0; lens.apply(); };
    for (const m of all) m.visible = false;
    flat(true);
    for (const n of ['sheepR', 'sheepGR', 'cowR', 'puff']) {
      const s = SPR[n], g = s.h.group, pos = new THREE.Vector3(); g.getWorldPosition(pos);
      const box = new THREE.Box3().setFromObject(g), mid = box.getCenter(new THREE.Vector3()), size = box.getSize(new THREE.Vector3());
      const yaw = g.rotation.y, dist = Math.max(size.x, size.y, size.z) * 3.2;
      cam.position.set(mid.x + Math.sin(yaw) * dist, mid.y, mid.z + Math.cos(yaw) * dist); cam.lookAt(mid); cam.updateMatrixWorld();
      g.traverse((x) => { if (x.isMesh) x.visible = true; });
      backdrop('black'); draw(); await save(`${OUT}/hero/${n}_B.png`); backdrop('white'); draw(); await save(`${OUT}/hero/${n}_W.png`);
      g.traverse((x) => { if (x.isMesh) x.visible = false; });
      backdrop('black'); draw(); await save(`${OUT}/hero/${n}_B0.png`); backdrop('white'); draw(); await save(`${OUT}/hero/${n}_W0.png`);
    }
    backdrop(null); flat(false);
  }
  await post('/done', '');
}
if (Q.has('job')) job(Q.get('job')); else settle();
