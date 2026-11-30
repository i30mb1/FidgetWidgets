// paper-island / scene.js: a tiny papercraft island in a paper sea, the art of a 4x2 home-screen widget.
// Built with the papercraft skill's harness (harness.js, as is) and kit (lib/); every piece here is designed for this
// brief. The island GROWS: every standing piece has a `day` (1..30).
//
// PAPER SPEC
// BRIEF     one small tropical island in a calm paper sea, a 2:1 widget frame (1560x780, shown ~1040x520 with ~40 px
//           rounded corners); grows over 30 days; day 1 already lovely; chunky, few and big; no hero, no text, no sky.
// SUBJECT   an islet that collects a life: sprout -> palms -> camp -> hut -> pier and boat -> lighthouse (the crown).
// STOCK     cardstock everywhere, quiet fibre (felt 0.45-0.7); kraft backs.
// PALETTE   sea #8fc9cf / #74b6c2 (muted paper turquoise, the page), shallows #b5e0da, foam cream #f8f1e0,
//           sand #f1e3bf / wet #e3cf9f, paper greens #5d9a62 / #3f7a56 / #9cc06a, wood #bb8452 / #8a5a38,
//           accents coral #dc5a42 and sun yellow #f0be4e, cream #f7ecd2 (never white), ink #3b2a22 (never black),
//           shadow tint: a warm rosewood (leak #8c6274): terracotta on sand, slate-teal on the sea.
// LIGHT     warm key #ffe3c0 3.0 from the left (-0.8, 0.95, 0.55): shadows fall right and behind; frontal fill 0.8.
// LENS      fov 26, 48 deg down, dist 36; sharp band 0.42 of the frame over the island, blur to 15 px on the far and
//           near sea (wave cards, buoy and the rock blur at the edges).
// FORMAT    1560x780 stills (and 1040x520 / 520x260 for review); the phone draws ground.png + one sprite per piece.
// GROUND    the page is the sea: turquoise washes, cream ripple slivers in drifts; a torn pale lagoon ring, a cream
//           foam fringe, wet sand, dry sand, a torn pale-green meadow, a sandy path that bends twice (pier -> hut ->
//           campfire -> lighthouse), printed starfish and pebbles.
// LAYOUT    tall things at the back (palms left, dune and palms right, lighthouse far right), the hut left of centre,
//           small things on the front beach, the pier and the boat on the left shore, buoy / rock / waves in the sea.
// TYPES     card: shell, sprout, crab, tufts, flowers, sandcastle, campfire, buoy, boat, dolphin, surfboard, crates;
//           landform sails: dune + meadow mound (nested, stepped in value); layered: bushes, rocks, waves;
//           full cross: palms; half cross: totem; box fold: hut; prisms stacked: lighthouse; platform: pier.
// MOTION    none here: exported settled; the launcher sways sprites about the hinge and folds them by scaling Y.
// BANNED    gloss, white, black, grey shadows, thin lines, sticker halos, a horizon, a raised island block.
// QA        days 1, 4, 8, 14, 21, 30 at 1560x780 and 1040x520, a sheet, 3x crops; composite-vs-direct diff.
//
// URL: ?day=N (pieces with day <= N), ?only=NN (one piece), ?bg=black|white (flat backdrop instead of the ground),
//      ?noshadows, ?clean (no grain / chroma), ?diag=key, ?job=one|shots|looks|export (render and POST to tools/run.py).
//      ?life=name (one of the extra life cards alone, section 8), ?job=life (their raw renders for tools/life.py).
import * as THREE from 'three';
import * as P2 from 'papercraft/lib/paperkit-2d.js';
import { makeCard, layeredCard, crossCard, boxFold, prismFold, platform } from 'papercraft/lib/paperkit-3d.js';
import { createHarness } from './harness.js';

const Q = new URLSearchParams(location.search);
const post = (path, body) => fetch(path, { method: 'POST', body });
const log = (...a) => { console.log(...a); if (Q.has('job')) post('/log', a.map((v) => (typeof v === 'string' ? v : JSON.stringify(v))).join(' ')); };
addEventListener('error', (e) => { if (Q.has('job')) post('/log', 'ERROR ' + e.message + ' @' + (e.filename || '').split('/').pop() + ':' + e.lineno).then(() => post('/done', '')); });
addEventListener('unhandledrejection', (e) => { if (Q.has('job')) post('/log', 'REJECTION ' + (e.reason && (e.reason.stack || e.reason.message) || e.reason)).then(() => post('/done', '')); });
{ const w0 = console.warn; console.warn = (...a) => { w0(...a); if (Q.has('job')) post('/log', 'warn: ' + a.join(' ')); }; }

// ---- 1. palette ---------------------------------------------------------------------------------------------------
const C = {
  sea: '#8ac4d4', seaDeep: '#6fb0c6', seaLight: '#a6d6dc', seaGreen: '#90cfcc', shallow: '#b4dfe0', lagoon: '#cdebe6', foam: '#f8f1e0',
  wet: '#e3cf9f', sand: '#f1e3bf', sandLight: '#f8eed4', sandShade: '#d9be8a', dune: '#dcb878', meadow: '#c9d39a', meadowDark: '#8fa860',
  frond: '#5d9a62', frondDark: '#3f7a56', frondLight: '#9cc06a', lime: '#c7d26c', grass: '#86ab5c',
  trunk: '#b07d50', trunkDark: '#7c5238', coconut: '#8a4f2c',
  coral: '#dc5a42', coralDark: '#b8432f', pink: '#ee9a94', yellow: '#f0be4e', cream: '#f7ecd2', teal: '#3f9590', tealDark: '#2f6f72', navy: '#34607c',
  stone: '#ada59a', stoneDark: '#847d78', wood: '#bb8452', woodDark: '#8a5a38', thatch: '#b9975a', ink: '#3b2a22', leak: '#87607a',
};
const sh = P2.shade, mix = P2.mix, rgba = P2.rgba, D = P2.draw2, PI = Math.PI;

// ---- 2. the harness: camera, light, lens --------------------------------------------------------------------------
const WIDE = Q.has('wide');   // the same view with half as much page again all round (the phone turns the page under the cards)
const H = createHarness({
  ground: C.sea, stock: '#f8f2e6', size: WIDE ? [2340, 1170] : [1560, 780], bounds: { x0: -34, x1: 34, z0: -34, z1: 22 },
  view: { pitch: 43, dist: 42.8, fov: WIDE ? 28.21 : 19, target: [-0.5, 1.5, -0.95] }, focus: [-0.5, 1.6, -0.2],
  light: { target: new THREE.Vector3(0, 0, -1), key: '#ffe3c0', keyIntensity: 3.25, keyDir: [-0.8, 0.95, 0.55], fill: '#efe2d2', fillIntensity: 0.56,
    sky: '#f4f1e4', ground: '#9ab7b0', skyIntensity: 0.3, shadowExtent: 24, distance: 100, mapSize: 4096, leak: C.leak, softness: 0.2, maxPenumbra: 0.9 },
  lens: { focusBand: WIDE ? 0.28 : 0.42, ramp: WIDE ? 0.2267 : 0.34, maxBlur: 15, greenDesat: 0.08, exposure: 0.88, contrast: 1.14, saturation: 1.0, tint: [1.02, 0.99, 0.98],
    haze: '#9fcdd0', hazeStart: 20, hazeEnd: 60, hazeAmount: 0.18, vignette: 0.03, vignetteColor: '#17333c', aoTint: '#5a3a40', shadowTint: '#2c2230',
    edgeLineColor: '#b9a79a' },
});

// ---- 3. the printed page: the sea, the lagoon, the island ---------------------------------------------------------
function closed(ctrl, per = 10) {       // a closed Catmull-Rom loop through control points [[x, z], ...]
  const out = [], n = ctrl.length;
  for (let i = 0; i < n; i++) {
    const p0 = ctrl[(i + n - 1) % n], p1 = ctrl[i], p2 = ctrl[(i + 1) % n], p3 = ctrl[(i + 2) % n];
    for (let k = 0; k < per; k++) { const t = k / per, t2 = t * t, t3 = t2 * t;
      out.push([0, 1].map((j) => 0.5 * (2 * p1[j] + (p2[j] - p0[j]) * t + (2 * p0[j] - 5 * p1[j] + 4 * p2[j] - p3[j]) * t2 + (3 * p1[j] - p0[j] - 3 * p2[j] + p3[j]) * t3))); }
  }
  return out;
}
const KX = 0.84;
const ISLE = closed([[-11.4, 0.4], [-10.3, -2.6], [-6.6, -4.5], [-1.5, -5.3], [3.6, -4.9], [7.6, -5.2], [10.7, -3.8], [11.7, -0.9], [10.2, 1.7], [7.4, 3.1], [4.9, 4.6], [1.0, 4.9], [-3.0, 4.3], [-6.6, 4.9], [-9.8, 3.4]].map(([x, z]) => [x * KX, z]));
const IC = [0, -0.2];
const isle = (k, dx = 0, dz = 0) => ISLE.map(([x, z]) => [IC[0] + (x - IC[0]) * k + dx, IC[1] + (z - IC[1]) * k + dz]);
const inPoly = (x, z, poly) => { let c = false; for (let i = 0, j = poly.length - 1; i < poly.length; j = i++) { const [xi, zi] = poly[i], [xj, zj] = poly[j]; if ((zi > z) !== (zj > z) && x < (xj - xi) * (z - zi) / (zj - zi) + xi) c = !c; } return c; };
const PATH = P2.pathLine([[-9.9, 1.9], [-7.0, 1.7], [-4.2, 1.5], [-1.4, 2.1], [1.4, 1.7], [4.4, 0.3], [7.4, -0.5], [8.6, -0.8]].map(([x, z]) => [x * KX, z]));
const MEADOW = closed([[-8.2, -1.6], [-5.5, -3.4], [-0.8, -3.9], [3.8, -3.6], [7.4, -3.3], [8.6, -1.9], [6.2, -0.9], [2.6, -0.6], [-0.2, -0.2], [-3.4, -0.3], [-6.4, -0.2]].map(([x, z]) => [x * KX, z]), 8);

const sheet = H.printGround(({ g, ppu, X, Z, W, H: SH, rnd, washes, torn, bandOf }) => {
  const B = H.bounds, wx = (px) => px / ppu + B.x0, wz = (py) => py / ppu + B.z0;
  const arc = (x, z, l, bow, col, lw) => { g.strokeStyle = col; g.lineWidth = lw * ppu; g.lineCap = 'round'; g.beginPath(); g.moveTo(X(x - l / 2), Z(z)); g.quadraticCurveTo(X(x), Z(z - bow), X(x + l / 2), Z(z)); g.stroke(); };
  // the sea: washes, deeper water as large soft torn patches, cream ripple slivers gathered in drifts
  washes([C.seaDeep, C.seaDeep, C.seaLight, C.seaLight, C.seaGreen]);
  const mask = P2.tileNoise(128, 7, rnd), at = (x, z) => mask[(Math.floor((z - B.z0) / (B.z1 - B.z0) * 128) & 127) * 128 + (Math.floor((x - B.x0) / (B.x1 - B.x0) * 128) & 127)];
  const far = isle(1.34);
  for (let k = 0, n = Math.round((B.x1 - B.x0) * (B.z1 - B.z0) * 0.9); k < n; k++) {
    const x = B.x0 + rnd() * (B.x1 - B.x0), z = B.z0 + rnd() * (B.z1 - B.z0);
    if (inPoly(x, z, far) || rnd() > (at(x, z) > 0.56 ? 0.75 : 0.07)) continue;
    const pale = rnd() < 0.72;
    arc(x, z, 0.7 + rnd() * 1.3, 0.1 + rnd() * 0.08, pale ? rgba(C.foam, 0.78) : rgba(C.tealDark, 0.3), pale ? 0.13 : 0.1);
  }
  // ?ripples=a|b: one more set of cream slivers on the open sea, from its own seeded stream (the page itself does not
  // change). tools/ripples.py takes the difference against the plain ground: a drifting glint layer for the phone.
  if (Q.get('ripples')) { const rr = P2.rng(Q.get('ripples') === 'b' ? 977 : 911), keep = isle(1.5), off = Q.get('ripples') === 'b' ? 37 : 11;
    for (let k = 0, n = Math.round((B.x1 - B.x0) * (B.z1 - B.z0) * 0.5); k < n; k++) { const x = B.x0 + rr() * (B.x1 - B.x0), z = B.z0 + rr() * (B.z1 - B.z0);
      if (inPoly(x, z, keep) || rr() > (at(x + off, z + off * 0.6) > 0.54 ? 0.6 : 0.03)) continue;
      arc(x, z, 0.8 + rr() * 1.2, 0.1 + rr() * 0.08, rgba(C.foam, 0.85), 0.13); } }
  // the lagoon: two torn rings of paler water, then the foam fringe, wet sand and dry sand (each a torn sheet)
  torn(isle(1.3, 0.2, 0.25), rgba(C.shallow, 0.9), rgba(C.foam, 0.35));
  torn(isle(1.17, 0.1, 0.15), rgba(C.lagoon, 0.92), rgba(C.foam, 0.5));
  for (let k = 0; k < 90; k++) {            // ripples in the shallows, following the shore
    const p = ISLE[Math.floor(rnd() * ISLE.length)], s = 1.1 + rnd() * 0.16, x = IC[0] + (p[0] - IC[0]) * s, z = IC[1] + (p[1] - IC[1]) * s;
    arc(x, z, 0.6 + rnd() * 0.9, 0.09, rgba(k % 3 ? C.foam : C.sea, 0.8), 0.11);
  }
  torn(isle(1.055, 0.03, 0.06), C.foam, 'rgba(255,252,240,0.9)');
  { // foam scallops just off the shore: a broken row of cream arcs
    const ring = isle(1.1, 0.05, 0.1);
    for (let i = 0; i < ring.length; i += 3) { if (rnd() < 0.25) continue; const [x, z] = ring[i], [x1, z1] = ring[(i + 3) % ring.length];
      g.strokeStyle = rgba(C.foam, 0.9); g.lineWidth = 0.17 * ppu; g.lineCap = 'round'; g.beginPath();
      const mx = (x + x1) / 2, mz = (z + z1) / 2, ox = (mx - IC[0]) * 0.045, oz = (mz - IC[1]) * 0.07;
      g.moveTo(X(x), Z(z)); g.quadraticCurveTo(X(mx + ox), Z(mz + oz), X(x1), Z(z1)); g.stroke(); }
  }
  torn(isle(1.0), C.wet, rgba(C.sandLight, 0.75));
  torn(isle(0.915, -0.1, -0.12), C.sand, rgba(C.sandLight, 0.85));
  // sand: soft warmer and paler patches, ripple arcs near the water, grit in two tones
  const dry = isle(0.9, -0.1, -0.12), wetR = isle(0.99);
  g.save(); g.beginPath(); dry.forEach(([x, z], i) => (i ? g.lineTo(X(x), Z(z)) : g.moveTo(X(x), Z(z)))); g.closePath(); g.clip();
  for (let k = 0; k < 46; k++) { const x = -11 + rnd() * 22, z = -5 + rnd() * 10, r = (1 + rnd() * 2.2) * ppu, col = k % 2 ? C.sandLight : C.sandShade;
    const gr = g.createRadialGradient(X(x), Z(z), 0, X(x), Z(z), r); gr.addColorStop(0, rgba(col, 0.34)); gr.addColorStop(0.75, rgba(col, 0.24)); gr.addColorStop(1, rgba(col, 0));
    g.fillStyle = gr; g.fillRect(X(x) - r, Z(z) - r, 2 * r, 2 * r); }
  g.restore();
  for (let k = 0; k < 1300; k++) { const x = -12 + rnd() * 24, z = -5.6 + rnd() * 11; if (!inPoly(x, z, wetR)) continue;
    g.fillStyle = rnd() < 0.55 ? rgba(sh(C.sandShade, -0.25), 0.5) : rgba('#fffaf0', 0.75); const r = (0.035 + rnd() * 0.05) * ppu;
    g.beginPath(); g.ellipse(X(x), Z(z), r * 1.3, r, rnd() * 3, 0, 7); g.fill(); }
  for (let k = 0; k < 60; k++) { const p = ISLE[Math.floor(rnd() * ISLE.length)], s = 0.8 + rnd() * 0.12; arc(IC[0] + (p[0] - IC[0]) * s, IC[1] + (p[1] - IC[1]) * s, 0.7 + rnd() * 0.8, 0.07, rgba(sh(C.sandShade, -0.12), 0.5), 0.09); }
  // the meadow: a torn sheet of pale green, grass ticks and tiny flowers in drifts
  torn(MEADOW, C.meadow, rgba('#eef0cf', 0.8));
  for (let k = 0; k < 900; k++) { const x = -9 + rnd() * 18, z = -4.2 + rnd() * 4.4; if (!inPoly(x, z, MEADOW) || (at(x * 3, z * 3) < 0.45 && rnd() < 0.75)) continue;
    if (rnd() < 0.82) { g.strokeStyle = rgba(rnd() < 0.5 ? C.meadowDark : sh(C.meadow, 0.3), 0.85); g.lineWidth = 0.075 * ppu; g.lineCap = 'round'; g.beginPath(); g.moveTo(X(x), Z(z)); g.lineTo(X(x + (rnd() - 0.5) * 0.14), Z(z - 0.22 - rnd() * 0.18)); g.stroke(); }
    else { g.fillStyle = rnd() < 0.6 ? C.cream : C.pink; for (let q = 0; q < 5; q++) { const t = q / 5 * 6.283; g.beginPath(); g.arc(X(x) + Math.cos(t) * 0.07 * ppu, Z(z) + Math.sin(t) * 0.07 * ppu, 0.055 * ppu, 0, 7); g.fill(); } g.fillStyle = C.yellow; g.beginPath(); g.arc(X(x), Z(z), 0.04 * ppu, 0, 7); g.fill(); } }
  // the path: a torn strip of pale sand that bends twice, a worn centre, grit
  torn(bandOf(PATH.pts, (t) => 0.5 + 0.1 * Math.sin(t * 9)), C.sandLight, rgba('#fffaf0', 0.8));
  for (let k = 0; k < 200; k++) { const p = PATH.pts[Math.floor(rnd() * PATH.pts.length)], x = p[0] + (rnd() - 0.5) * 0.9, z = p[1] + (rnd() - 0.5) * 0.9;
    g.fillStyle = rnd() < 0.6 ? rgba(sh(C.sandShade, -0.2), 0.5) : rgba(C.wet, 0.8); const r = (0.04 + rnd() * 0.05) * ppu; g.beginPath(); g.ellipse(X(x), Z(z), r * 1.4, r, rnd() * 3, 0, 7); g.fill(); }
  // printed flat on the beach: two starfish, pebbles, a few tiny shells (ink on the page, never standing)
  const star = (x, z, r, col, rot) => { g.save(); g.translate(X(x), Z(z)); g.rotate(rot); g.fillStyle = rgba(sh(C.sandShade, -0.3), 0.35); g.beginPath();
    for (let pass = 0; pass < 2; pass++) { g.beginPath(); for (let i = 0; i < 10; i++) { const a = i / 10 * 6.283, rr = (i % 2 ? 0.42 : 1) * r * ppu; g.lineTo(Math.cos(a) * rr + (pass ? 0 : 0.05 * ppu), Math.sin(a) * rr + (pass ? 0 : 0.05 * ppu)); } g.closePath(); g.fill(); g.fillStyle = col; }
    g.fillStyle = rgba(C.cream, 0.8); for (let i = 0; i < 5; i++) { const a = i / 5 * 6.283; g.beginPath(); g.arc(Math.cos(a) * r * 0.45 * ppu, Math.sin(a) * r * 0.45 * ppu, 0.04 * ppu, 0, 7); g.fill(); } g.restore(); };
  star(-1.2, 4.0, 0.36, C.coral, 0.3); star(6.6, 2.3, 0.3, C.pink, 1.1); star(-7.3, -2.9, 0.28, C.yellow, 0.7);
  for (const [x, z, r] of [[3.4, 3.9, 0.2], [3.8, 4.05, 0.13], [-4.0, 4.0, 0.16], [8.6, -0.2, 0.17], [-8.0, 0.3, 0.14], [0.6, 4.1, 0.12], [6.0, 2.9, 0.15]]) {
    g.fillStyle = rgba(sh(C.sandShade, -0.35), 0.4); g.beginPath(); g.ellipse(X(x + 0.04), Z(z + 0.04), r * 1.25 * ppu, r * ppu, 0.3, 0, 7); g.fill();
    g.fillStyle = C.stone; g.beginPath(); g.ellipse(X(x), Z(z), r * 1.25 * ppu, r * ppu, 0.3, 0, 7); g.fill();
    g.fillStyle = rgba('#fff8ea', 0.55); g.beginPath(); g.ellipse(X(x - r * 0.3), Z(z - r * 0.3), r * 0.5 * ppu, r * 0.3 * ppu, 0.3, 0, 7); g.fill(); }
}, { ppu: 26, seed: 31 });

// ---- 4. drawing helpers -------------------------------------------------------------------------------------------
const q2 = (a, c, b, t) => { const m = 1 - t; return [m * m * a[0] + 2 * m * t * c[0] + t * t * b[0], m * m * a[1] + 2 * m * t * c[1] + t * t * b[1]]; };
const q2d = (a, c, b, t) => { const m = 1 - t; return [2 * m * (c[0] - a[0]) + 2 * t * (b[0] - c[0]), 2 * m * (c[1] - a[1]) + 2 * t * (b[1] - c[1])]; };
const poly = (g, pts) => { g.beginPath(); pts.forEach(([x, y], i) => (i ? g.lineTo(x, y) : g.moveTo(x, y))); g.closePath(); g.fill(); };
const disc = (g, x, y, r) => { g.beginPath(); g.arc(x, y, r, 0, 7); g.fill(); };
const halfEll = (g, cx, rx, ry, y0 = 0) => { g.beginPath(); g.moveTo(cx - rx, y0); for (let i = 0; i <= 20; i++) { const a = PI - PI * i / 20; g.lineTo(cx + Math.cos(a) * rx, y0 + Math.sin(a) * ry); } g.closePath(); g.fill(); };
const rrect = (g, x, y, w, h, r = 0) => D.rect(g, x, y, w, h, r);
const leaf = P2.fillLeaf;
/** A fat curved blade (a frond, a big leaf, a tongue of flame) along a quadratic a -> c -> b, W wide, round tip. */
function blade(g, a, c, b, W, { root = 0.5, tip = 0.24, pw = 0.75, peak = 0.34, n = 16 } = {}) {
  const L = [], R = [];
  for (let i = 0; i <= n; i++) {
    const t = i / n, p = q2(a, c, b, t), d = q2d(a, c, b, t), dl = Math.hypot(d[0], d[1]) || 1;
    const prof = t < peak ? root + (1 - root) * Math.sin((t / peak) * PI / 2) : tip + (1 - tip) * Math.pow(Math.cos(((t - peak) / (1 - peak)) * PI / 2), pw);
    const w = W * prof / 2; L.push([p[0] - d[1] / dl * w, p[1] + d[0] / dl * w]); R.push([p[0] + d[1] / dl * w, p[1] - d[0] / dl * w]);
  }
  poly(g, [...L, ...R.reverse()]); disc(g, b[0], b[1], W * tip / 2);
}
/** One drawing, cut and printed as a collage: parts back to front, { c: colour, f: (g, P) => fills, o: P.layer options,
 *  print: true for a flat printed detail }. Every non-print part is a cut-paper layer with its own lip and shadow. */
function collage(name, w, h, parts, { base = null, shade = 0.28, speck = 0.2, felt = 0.6 } = {}) {
  const pts = cut((g) => { for (const p of parts) if (!p.print) { g.fillStyle = '#000'; p.f(g, null); } }, { w, h, name });
  const paint = (P) => {
    P.fill(base || parts[0].c); P.felt(felt);
    for (const p of parts) {
      if (p.print) P.draw((g) => { g.fillStyle = g.strokeStyle = p.c; g.lineCap = g.lineJoin = 'round'; p.f(g, P); });
      else P.layer((g) => p.f(g, P), p.c, { felt: 0.4, ...(p.o || {}) });
      if (p.glow) P.glow((g) => { const v = Math.round(255 * p.glow); g.fillStyle = `rgb(${v},${v},${v})`; const fs = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(g), 'fillStyle'); p.f(new Proxy(g, { set: (t, k, val) => { if (k !== 'fillStyle') t[k] = val; return true; }, get: (t, k) => { const x = t[k]; return typeof x === 'function' ? x.bind(t) : x; } }), P); });
    }
    if (speck) { P.marks('dot', { color: C.ink, alpha: speck * 0.7, size: 0.03, density: 0.45 }); P.marks('dot', { color: '#fff8e6', alpha: speck, size: 0.026, density: 0.35 }); }
    if (shade) P.innerShade(C.ink, { alpha: shade, blurPx: 7 });
  };
  return [pts, paint];
}
/** fromDrawing, clipped to y >= 0 so the hinge base is a straight fold on the page. */
function cut(draw, o) { return P2.fromDrawing((g) => { g.beginPath(); g.rect(-o.w, 0, o.w * 2, o.h + 1); g.clip(); draw(g); }, { res: 60, simplify: 0.7, ...o }); }
const stroke = (g, pts, w) => { g.lineWidth = w; g.beginPath(); pts.forEach(([x, y], i) => (i ? g.lineTo(x, y) : g.moveTo(x, y))); g.stroke(); };

// ---- 5. the pieces (each: an outline and a layered print, designed for this island) -------------------------------
// landform sail: a low curved card (the dune, the meadow mound): crest band lighter, lower band darker, its own marks
function landform(seed, { w, h, bumps, col, crest, low, deco }) {
  const r = P2.rng(seed), n = 96, a = r() * 6.28, b = r() * 6.28, top = [];
  for (let i = 0; i <= n; i++) { const u = i / n, env = Math.pow(Math.sin(PI * u), 0.5);
    top.push([-w / 2 + u * w, h * env * (0.8 + 0.14 * Math.sin(u * PI * bumps + a) + 0.06 * Math.sin(u * PI * bumps * 2.3 + b))]); }
  top[0][1] = 0; top[n][1] = 0;
  const yAt = (x) => { const u = Math.max(0, Math.min(n - 1e-6, (x + w / 2) / w * n)), i = Math.floor(u), f = u - i; return top[i][1] * (1 - f) + top[i + 1][1] * f; };
  const paint = (P) => {
    P.gradient(sh(col, 0.1), sh(col, -0.08), 0.5); P.felt(0.7);
    P.layer(top.map(([x, y], i) => [x, y * (0.4 + 0.1 * Math.sin(i * 0.21 + a))]).concat([[w / 2, 0], [-w / 2, 0]]), low, { lip: 0.7, felt: 0.5 });
    P.layer([...top, ...top.slice().reverse().map(([x, y]) => [x * 0.985, Math.max(0, y - 0.11 * h - 0.12 * y)])], crest, { lip: 0.8, shade: 0.6, felt: 0.4 });
    deco(P, yAt, r);
    P.innerShade(sh(col, -0.6), { alpha: 0.22, blurPx: 9 });
  };
  return [top, paint];
}
const dune = () => landform(5, { w: 6.8, h: 2.6, bumps: 2.2, col: C.dune, crest: sh(C.dune, 0.42), low: sh(C.dune, -0.13), deco: (P, yAt, r) => {
  P.draw((g) => { g.strokeStyle = rgba(sh(C.dune, -0.3), 0.5); g.lineCap = 'round';      // wind ripples
    for (let k = 0; k < 14; k++) { const x = -3.0 + r() * 6.0, y = yAt(x) * (0.42 + r() * 0.36), l = 0.5 + r() * 0.5; stroke(g, [[x - l / 2, y], [x, y + 0.05], [x + l / 2, y]], 0.05); } });
  P.layer((g) => { for (const [x, s] of [[-2.4, 1], [-1.6, 0.8], [2.3, 0.95], [0.3, 0.7]]) for (let k = -2; k <= 2; k++) { g.fillStyle = k % 2 ? C.frond : C.frondLight; leaf(g, x + k * 0.07, 0.02, (0.62 - Math.abs(k) * 0.09) * s, PI / 2 - k * 0.34, 0.24); } }, C.frond, { lip: 0.7, depth: 0.7 });
  P.layer((g) => { for (const [x, y] of [[-2.6, 0.5], [-1.4, 0.42], [2.5, 0.5]]) disc(g, x, y, 0.1); }, C.coral, { depth: 0.6 });
} });
const mound = () => landform(9, { w: 5.6, h: 1.9, bumps: 1.6, col: '#94b566', crest: '#c3d37e', low: '#6f9a55', deco: (P, yAt, r) => {
  P.layer((g) => { for (let k = 0; k < 13; k++) { const x = -2.45 + k * 0.41 + (r() - 0.5) * 0.2, y = yAt(x) * (0.05 + r() * 0.5); g.fillStyle = k % 3 ? C.frondDark : C.lime; for (const d of [-0.5, 0, 0.5]) leaf(g, x, y, 0.36 + r() * 0.12, PI / 2 + d, 0.26); } }, C.frondDark, { lip: 0.6, depth: 0.6 });
  P.layer((g) => { for (const [x, f] of [[-2.0, 0.62], [-0.7, 0.72], [0.9, 0.55], [1.8, 0.66], [0.0, 0.3], [-1.4, 0.3], [1.5, 0.25]]) { const y = yAt(x) * f; for (let q = 0; q < 5; q++) { const t = q / 5 * 6.283 + 0.3; disc(g, x + Math.cos(t) * 0.1, y + Math.sin(t) * 0.1, 0.085); } } }, C.cream, { depth: 0.6, shadow: 1.2 });
  P.layer((g) => { for (const [x, f] of [[-2.0, 0.62], [-0.7, 0.72], [0.9, 0.55], [1.8, 0.66], [0.0, 0.3], [-1.4, 0.3], [1.5, 0.25]]) disc(g, x, yAt(x) * f, 0.065); }, C.yellow, { depth: 0.4, shadow: 0.5 });
} });

function shell() {
  const R = 1.12, n = 7, ang = Array.from({ length: n }, (_, i) => PI * (0.07 + 0.86 * i / (n - 1)));
  const fan = (g, k, rs) => { g.beginPath(); g.moveTo(0.34 * k, 0.24); for (let i = 0; i <= 24; i++) { const a = PI * (0.03 + 0.94 * i / 24); g.lineTo(Math.cos(a) * R * k, 0.3 + Math.sin(a) * R * k); } g.lineTo(-0.34 * k, 0.24); g.closePath(); g.fill();
    for (const a of ang) disc(g, Math.cos(a) * R * k, 0.3 + Math.sin(a) * R * k, rs); };
  return collage('shell', 3.2, 2.0, [
    { c: '#e79c84', f: (g) => { fan(g, 1, 0.27); rrect(g, -0.6, 0, 1.2, 0.36, 0.1); } },
    { c: '#f7dfc8', f: (g) => fan(g, 0.84, 0.21), o: { lip: 1, shadow: 1.1 } },
    { c: '#f2c2a8', f: (g) => { for (let i = 0; i < n; i += 2) { const a0 = ang[i] - 0.17, a1 = ang[i] + 0.17; poly(g, [[0, 0.36], [Math.cos(a0) * R * 0.86, 0.3 + Math.sin(a0) * R * 0.86], [Math.cos(ang[i]) * R * 0.96, 0.3 + Math.sin(ang[i]) * R * 0.96], [Math.cos(a1) * R * 0.86, 0.3 + Math.sin(a1) * R * 0.86]]); } }, o: { lip: 0.6, depth: 0.6, shadow: 0.5 } },
    { c: rgba('#cf7f6a', 0.85), print: true, f: (g) => { for (let i = 0; i < n - 1; i++) { const a = (ang[i] + ang[i + 1]) / 2; stroke(g, [[Math.cos(a) * 0.3, 0.3 + Math.sin(a) * 0.3], [Math.cos(a) * R * 0.86, 0.3 + Math.sin(a) * R * 0.86]], 0.05); } } },
    { c: '#c96a5c', f: (g) => { rrect(g, -0.54, 0, 1.08, 0.3, 0.1); disc(g, 0, 0.3, 0.24); }, o: { rim: 0.5, shadow: 1.1 } },
    { c: C.cream, print: true, f: (g) => { for (const x of [-0.32, 0, 0.32]) disc(g, x, 0.14, 0.055); } },
  ]);
}
function sprout() {
  return collage('sprout', 2.2, 1.9, [
    { c: '#c79a62', f: (g) => halfEll(g, 0, 0.72, 0.3) },
    { c: sh('#c79a62', 0.3), f: (g) => halfEll(g, -0.08, 0.5, 0.2, 0.06), o: { depth: 0.6 } },
    { c: C.frondLight, f: (g) => { P2.fillLimb(g, 0, 0.12, 0.05, 0.5, 0, 0.95, 0.24, 0.2); } },
    { c: C.frond, f: (g) => { leaf(g, 0, 0.8, 0.98, 0.5, 0.36); }, o: { lip: 1 } },
    { c: C.frondLight, f: (g) => { leaf(g, 0, 0.8, 0.9, PI - 0.62, 0.36); }, o: { lip: 1 } },
    { c: C.lime, f: (g) => { leaf(g, 0, 0.92, 0.5, PI / 2 + 0.1, 0.34); }, o: { depth: 0.7 } },
    { c: C.coral, f: (g) => disc(g, 0.03, 1.5, 0.15), o: { depth: 0.6 } },
    { c: rgba(C.cream, 0.75), print: true, f: (g) => { stroke(g, [[0.12, 0.88], [0.7, 1.2]], 0.045); stroke(g, [[-0.12, 0.88], [-0.6, 1.26]], 0.045); } },
  ], { speck: 0.12 });
}
function crab() {
  const legs = [[-0.78, 0.5, -1.12, 0.12], [-0.6, 0.36, -0.84, 0.04], [0.78, 0.5, 1.12, 0.12], [0.6, 0.36, 0.84, 0.04]];
  return collage('crab', 3.0, 1.9, [
    { c: C.coralDark, f: (g) => { for (const [x0, y0, x1, y1] of legs) P2.fillLimb(g, x0, y0, (x0 + x1) / 2 + Math.sign(x0) * 0.16, y0 + 0.12, x1, y1, 0.24, 0.2); rrect(g, -0.62, 0, 1.24, 0.3, 0.1); } },
    { c: C.coralDark, f: (g) => { P2.fillLimb(g, -0.66, 0.72, -1.02, 0.92, -1.0, 1.2, 0.26, 0.24); P2.fillLimb(g, 0.66, 0.72, 1.02, 0.92, 1.0, 1.2, 0.26, 0.24); } },
    { c: '#e9765a', f: (g) => { for (const s of [-1, 1]) { g.beginPath(); g.arc(s * 0.98, 1.36, 0.34, s > 0 ? 1.15 : PI - 1.15 + 0.0, s > 0 ? 1.15 + 5.3 : PI - 1.15 + 5.3 + 0.0); g.lineTo(s * 0.98, 1.36); g.closePath(); g.fill(); } }, o: { lip: 1 } },
    { c: C.coral, f: (g) => { g.beginPath(); g.ellipse(0, 0.62, 0.86, 0.52, 0, 0, 7); g.fill(); }, o: { lip: 1.1, shadow: 1.2 } },
    { c: '#f08a6c', f: (g) => { g.beginPath(); g.ellipse(-0.06, 0.74, 0.6, 0.3, 0, 0, 7); g.fill(); }, o: { depth: 0.6, shadow: 0.4 } },
    { c: C.coral, f: (g) => { rrect(g, -0.38, 0.98, 0.15, 0.36, 0.07); rrect(g, 0.23, 0.98, 0.15, 0.36, 0.07); } },
    { c: C.cream, f: (g) => { disc(g, -0.3, 1.4, 0.17); disc(g, 0.3, 1.4, 0.17); }, o: { depth: 0.6 } },
    { c: C.ink, print: true, f: (g) => { disc(g, -0.27, 1.4, 0.08); disc(g, 0.33, 1.4, 0.08); g.lineWidth = 0.05; g.beginPath(); g.arc(0, 0.62, 0.3, PI * 1.15, PI * 1.85); g.stroke(); } },
    { c: rgba(C.cream, 0.8), print: true, f: (g) => { for (const [x, y] of [[-0.42, 0.8], [0.1, 0.9], [0.44, 0.72], [-0.12, 0.66]]) disc(g, x, y, 0.05); } },
  ], { speck: 0.1 });
}
function tuft(seed, { w = 2.3, h = 1.7, heads = true } = {}) {
  const r = P2.rng(seed), bl = Array.from({ length: 9 }, (_, i) => { const t = i / 8 - 0.5; return { a: PI / 2 - t * 1.9 + (r() - 0.5) * 0.14, L: h * (0.98 - Math.abs(t) * 0.7 + r() * 0.1), x: t * w * 0.34, tone: i % 3 }; });
  const tones = [C.frondDark, C.grass, C.frondLight];
  return collage('tuft', w + 1.4, h + 0.5, [
    { c: C.frondDark, f: (g) => { for (const b of bl) if (b.tone === 0) leaf(g, b.x, 0, b.L, b.a, 0.2); rrect(g, -w * 0.3, 0, w * 0.6, 0.24, 0.08); } },
    { c: C.grass, f: (g) => { for (const b of bl) if (b.tone === 1) leaf(g, b.x, 0, b.L * 0.94, b.a, 0.2); }, o: { lip: 1 } },
    { c: C.frondLight, f: (g) => { for (const b of bl) if (b.tone === 2) leaf(g, b.x, 0, b.L * 0.86, b.a, 0.2); }, o: { lip: 1 } },
    ...(heads ? [{ c: C.cream, f: (g) => { for (const b of [bl[2], bl[5], bl[7]]) { const x = b.x + Math.cos(b.a) * b.L * 0.86, y = Math.sin(b.a) * b.L * 0.86; g.beginPath(); g.ellipse(x, y, 0.2, 0.13, b.a, 0, 7); g.fill(); } }, o: { depth: 0.7, shadow: 1.2 } }] : []),
    { c: C.lime, f: (g) => { for (const k of [-1, 0, 1]) leaf(g, k * 0.22, 0, 0.5, PI / 2 - k * 0.5, 0.26); }, o: { depth: 0.7 } },
  ], { base: tones[0], speck: 0.12 });
}
function flowers(seed, petal, petal2, centre) {
  const r = P2.rng(seed), fl = [[-0.62, 0.95, 0.36], [0.05, 1.42, 0.4], [0.72, 1.0, 0.36], [-0.2, 0.62, 0.3], [0.42, 0.5, 0.26]];
  const lv = Array.from({ length: 8 }, (_, i) => ({ a: PI * (0.08 + 0.84 * i / 7) + (r() - 0.5) * 0.1, L: 0.95 + r() * 0.35 }));
  return collage('flowers', 3.2, 2.2, [
    { c: C.frondDark, f: (g) => { for (const l of lv) leaf(g, 0, 0.02, l.L, l.a, 0.3); rrect(g, -0.5, 0, 1.0, 0.24, 0.08); for (const [x, y, s] of fl) disc(g, x, y, s * 1.02); } },
    { c: C.frond, f: (g) => { lv.forEach((l, i) => { if (i % 2) leaf(g, 0, 0.04, l.L * 0.9, l.a, 0.26); }); }, o: { lip: 1 } },
    { c: petal, f: (g) => { fl.forEach(([x, y, s], k) => { g.fillStyle = k % 2 ? petal2 : petal; for (let q = 0; q < 5; q++) { const t = q / 5 * 6.283 + k; disc(g, x + Math.cos(t) * s * 0.52, y + Math.sin(t) * s * 0.52, s * 0.5); } }); }, o: { lip: 1, shadow: 1.3 } },
    { c: centre, f: (g) => { for (const [x, y, s] of fl) disc(g, x, y, s * 0.3); }, o: { depth: 0.6 } },
    { c: rgba(C.ink, 0.6), print: true, f: (g) => { for (const [x, y, s] of fl) for (let q = 0; q < 5; q++) { const t = q / 5 * 6.283; disc(g, x + Math.cos(t) * s * 0.16, y + Math.sin(t) * s * 0.16, 0.025); } } },
  ], { speck: 0.1 });
}
// a mound outline cut in soft scallops, flat base
const scallop = (seed, w, h, lobes, depth = 0.16) => P2.roughen(P2.shape.mound(P2.rng(seed), { w, h, lobes, depth }), P2.rng(seed + 1));
function bush(x, z, yaw) {
  const r = P2.rng(77), back = scallop(41, 3.4, 2.05, 7), front = scallop(43, 2.5, 1.4, 5, 0.14);
  const paintBack = (P) => { P.gradient(sh(C.frondDark, 0.06), sh(C.frondDark, -0.14), 0.6); P.felt(0.7);
    P.layer((g) => { for (let k = 0; k < 15; k++) { const a = PI * (0.05 + 0.9 * k / 14), rr = 0.62 + r() * 0.3; g.fillStyle = k % 3 ? C.frond : sh(C.frondDark, -0.12); leaf(g, Math.cos(a) * 1.7 * rr * 0.55, Math.sin(a) * 2.05 * rr * 0.5, 0.62, a + (r() - 0.5) * 0.6, 0.32); } }, C.frond, { lip: 0.8, depth: 0.8 });
    P.layer((g) => { for (const [fx, fy] of [[-1.15, 1.1], [0.2, 1.72], [1.2, 1.05], [-0.5, 1.55]]) for (let q = 0; q < 5; q++) { const t = q / 5 * 6.283; disc(g, fx + Math.cos(t) * 0.12, fy + Math.sin(t) * 0.12, 0.11); } }, C.pink, { depth: 0.6, shadow: 1.2 });
    P.layer((g) => { for (const [fx, fy] of [[-1.15, 1.1], [0.2, 1.72], [1.2, 1.05], [-0.5, 1.55]]) disc(g, fx, fy, 0.075); }, C.yellow, { depth: 0.4, shadow: 0.5 });
    P.innerShade(C.ink, { alpha: 0.3, blurPx: 9 }); };
  const paintFront = (P) => { const c = '#86b466'; P.gradient(sh(c, 0.14), sh(c, -0.08), 0.6); P.felt(0.7);
    P.layer((g) => { for (let k = 0; k < 9; k++) { const a = PI * (0.1 + 0.8 * k / 8); g.fillStyle = k % 2 ? C.frondDark : C.frond; leaf(g, 0, 0.02, 0.78 + (k % 3) * 0.12, a, 0.3); } }, C.frond, { lip: 0.9 });
    P.layer((g) => { for (const [fx, fy] of [[-0.72, 0.62], [0.05, 1.0], [0.75, 0.6]]) for (let q = 0; q < 5; q++) { const t = q / 5 * 6.283 + 0.4; disc(g, fx + Math.cos(t) * 0.14, fy + Math.sin(t) * 0.14, 0.125); } }, C.pink, { shadow: 1.3 });
    P.layer((g) => { for (const [fx, fy] of [[-0.72, 0.62], [0.05, 1.0], [0.75, 0.6]]) disc(g, fx, fy, 0.085); }, C.yellow, { depth: 0.4, shadow: 0.5 });
    P.layer((g) => { for (const k of [-2, -1, 0, 1, 2]) leaf(g, k * 0.2, 0, 0.42, PI / 2 - k * 0.36, 0.24); }, C.lime, { depth: 0.6 });
    P.innerShade(C.ink, { alpha: 0.22, blurPx: 7 }); };
  return node(layeredCard([{ pts: back, paint: paintBack }, { pts: front, paint: paintFront, z: 0.42 }], card(x, z)), 2.05, x, z, yaw);
}
function banana(x, z, yaw) {
  const mk = (seed, n, L, spread, x0) => { const r = P2.rng(seed); return Array.from({ length: n }, (_, i) => { const t = n === 1 ? 0 : i / (n - 1) - 0.5, a = PI / 2 - t * spread + (r() - 0.5) * 0.12, len = L * (1 - Math.abs(t) * 0.25) * (0.92 + r() * 0.16);
    const b = [x0 + Math.cos(a) * len, Math.sin(a) * len * 0.95 - Math.abs(Math.cos(a)) * len * 0.22]; return { a: [x0 + t * 0.5, 0.05], c: [x0 + Math.cos(a) * len * 0.45, Math.sin(a) * len * 0.7 + len * 0.16], b, W: 1.0 + r() * 0.2 }; }); };
  const A = mk(11, 4, 3.0, 2.3, 0), Bf = mk(13, 3, 2.2, 2.0, 0.1);
  const leafLayer = (lv, col, rib) => (P) => {
    lv.forEach((l, i) => { P.layer((g) => blade(g, l.a, l.c, l.b, l.W, { root: 0.28, tip: 0.3, peak: 0.45 }), i % 2 ? col : sh(col, -0.1), { lip: 1, shadow: 1.2, felt: 0.5 });
      P.draw((g) => { g.lineCap = 'round'; g.strokeStyle = rgba(rib, 0.9); g.lineWidth = 0.075; g.beginPath(); g.moveTo(...q2(l.a, l.c, l.b, 0.06)); for (let t = 0.1; t <= 0.93; t += 0.06) g.lineTo(...q2(l.a, l.c, l.b, t)); g.stroke();
        g.strokeStyle = rgba(sh(col, -0.4), 0.42); g.lineWidth = 0.05; for (let t = 0.22; t < 0.9; t += 0.11) { const p = q2(l.a, l.c, l.b, t), d = q2d(l.a, l.c, l.b, t), dl = Math.hypot(...d), nx = -d[1] / dl, ny = d[0] / dl, tx = d[0] / dl, ty = d[1] / dl, k = l.W * 0.36;
          for (const s of [-1, 1]) { g.beginPath(); g.moveTo(p[0], p[1]); g.lineTo(p[0] + (nx * s + tx * 0.5) * k, p[1] + (ny * s + ty * 0.5) * k); g.stroke(); } } }); });
  };
  const outline = (lv, w, h, extra) => cut((g) => { for (const l of lv) blade(g, l.a, l.c, l.b, l.W, { root: 0.28, tip: 0.3, peak: 0.45 }); rrect(g, -0.55, 0, 1.1, 0.5, 0.12); if (extra) extra(g); }, { w, h, name: 'banana' });
  const bunch = (g) => { for (let k = 0; k < 4; k++) { const a = -PI / 2 + (k - 1.5) * 0.36; g.beginPath(); g.ellipse(0.62 + Math.cos(a) * 0.25, 1.22 + Math.sin(a) * 0.3, 0.33, 0.12, a, 0, 7); g.fill(); } };
  const back = outline(A, 7.4, 3.8), front = outline(Bf, 5.6, 3.0, (g) => { bunch(g); P2.fillLimb(g, 0.1, 0.3, 0.5, 1.5, 0.62, 1.5, 0.2, 0.16); });
  const pb = (P) => { P.fill(C.frondDark); P.felt(0.7); leafLayer(A, '#4f8f5c', C.lime)(P); P.innerShade(C.ink, { alpha: 0.25, blurPx: 9 }); };
  const pf = (P) => { P.fill(C.frond); P.felt(0.7); P.layer((g) => rrect(g, -0.5, 0, 1.0, 0.5, 0.12), '#8fa45c', { lip: 0.8 }); leafLayer(Bf, '#8dbb62', C.cream)(P);
    P.layer((g) => P2.fillLimb(g, 0.1, 0.3, 0.5, 1.5, 0.62, 1.5, 0.18, 0.14), '#8fa45c', { depth: 0.7 });
    P.layer(bunch, C.yellow, { lip: 1, shadow: 1.3 }); P.layer((g) => disc(g, 0.62, 0.84, 0.14), '#a8456a', { depth: 0.6 });
    P.innerShade(C.ink, { alpha: 0.2, blurPx: 7 }); };
  return node(layeredCard([{ pts: back, paint: pb }, { pts: front, paint: pf, z: 0.45 }], card(x, z)), 3.6, x, z, yaw);
}
// a boulder: a dome cut in straight snips, a darker facet turned from the light, a pale lit facet, a cap
function boulderPts(seed, w, h) { const r = P2.rng(seed), n = 8, p = [[w / 2, 0]]; for (let i = 1; i < n; i++) { const a = PI * i / n, k = 0.88 + r() * 0.2; p.push([Math.cos(a) * w / 2 * k, Math.sin(a) * h * k]); } p.push([-w / 2, 0]); return p; }
const paintBoulder = (col, cap, capCol, seed) => (P) => { const { box } = P, r = P2.rng(seed), X = (u) => box.x0 + box.w * u, Y = (v) => box.h * v;
  P.gradient(sh(col, 0.2), sh(col, -0.12), 0.7); P.felt(0.8);
  P.layer([[box.x1 + 0.1, -0.1], [box.x1 + 0.1, Y(0.62)], [X(0.6), Y(0.86)], [X(0.46), Y(0.34)], [X(0.52), -0.1]], sh(col, -0.3), { lip: 0.8, felt: 0.5 });
  P.layer([[X(0.06), Y(0.3)], [X(0.24), Y(0.86)], [X(0.54), Y(1.0)], [X(0.4), Y(0.44)]], sh(col, 0.5), { lip: 0.9, shadow: 0.7, felt: 0.4 });
  P.layer([[X(0.44), -0.1], [X(0.4), Y(0.3)], [X(0.14), Y(0.22)], [X(0.0), -0.1]], sh(col, 0.14), { lip: 0.7, shadow: 0.6, depth: 0.7, felt: 0.4 });
  P.draw((g) => { g.strokeStyle = rgba(sh(col, -0.5), 0.55); g.lineCap = 'round'; for (let k = 0; k < 4; k++) { const x = X(0.5 + r() * 0.36), y = Y(0.1 + k * 0.14 + r() * 0.05); stroke(g, [[x, y], [x + box.w * 0.08, y + 0.07], [x + box.w * 0.16, y + 0.02]], 0.05); }
    g.fillStyle = rgba(C.cream, 0.85); for (let k = 0; k < 5; k++) disc(g, X(0.12 + r() * 0.3), Y(0.06 + r() * 0.14), 0.05); });
  if (cap) { P.layer((g) => { g.beginPath(); g.ellipse(X(0.44), Y(1.0), box.w * 0.36, box.h * 0.3, 0, 0, 7); g.fill(); for (let k = 0; k < 5; k++) disc(g, X(0.16 + k * 0.15), Y(0.76 - (k % 2) * 0.05), box.w * 0.085); }, capCol, { lip: 1, shadow: 1.3, felt: 0.6 });
    P.layer((g) => { for (let k = 0; k < 3; k++) disc(g, X(0.26 + k * 0.17), Y(0.84), box.w * 0.035); }, C.cream, { depth: 0.5, shadow: 0.8 }); }
  P.marks('dot', { color: sh(col, -0.5), alpha: 0.3, size: 0.04, density: 0.5 }); P.marks('dot', { color: '#fff8e6', alpha: 0.3, size: 0.03, density: 0.35 });
  P.innerShade(sh(col, -0.6), { alpha: 0.3, blurPx: 8 }); };
function rocks(x, z, yaw) {
  return node(layeredCard([
    { pts: boulderPts(21, 2.7, 1.95).map(([px, py]) => [px - 0.5, py]), paint: paintBoulder(C.stone, true, '#9ab868', 3) },
    { pts: boulderPts(23, 1.9, 1.2).map(([px, py]) => [px + 1.15, py]), paint: paintBoulder(sh(C.stone, 0.1), false, null, 5), z: 0.4 },
    { pts: boulderPts(25, 1.3, 0.8).map(([px, py]) => [px - 1.3, py]), paint: paintBoulder(sh(C.stone, -0.06), true, '#b9c26a', 7), z: 0.62 },
  ], card(x, z)), 1.95, x, z, yaw);
}
function gullRock() {
  const rock = boulderPts(31, 3.0, 1.55), col = '#8f8f98';
  return collage('gullrock', 4.2, 3.2, [
    { c: col, f: (g) => { poly(g, rock); halfEll(g, 0, 1.75, 0.3); } },
    { c: sh(col, -0.22), f: (g) => poly(g, [[1.5, 0], [1.42, 0.7], [0.45, 1.2], [0.1, 0.5], [0.3, 0]]), o: { lip: 0.7 } },
    { c: sh(col, 0.36), f: (g) => poly(g, [[-1.15, 0.5], [-0.7, 1.3], [0.1, 1.42], [-0.3, 0.6]]), o: { lip: 0.8, shadow: 0.6 } },
    { c: '#9ab868', f: (g) => { for (let k = 0; k < 4; k++) disc(g, -0.75 + k * 0.4, 1.34 - Math.abs(k - 1.5) * 0.08, 0.22); }, o: { lip: 0.8 } },
    { c: C.foam, f: (g) => { for (let k = 0; k < 8; k++) disc(g, -1.5 + k * 0.43, 0.06, 0.25); }, o: { lip: 0.6, shadow: 1.2 } },
    { c: C.yellow, f: (g) => { rrect(g, 0.28, 1.4, 0.1, 0.32, 0.04); rrect(g, 0.5, 1.4, 0.1, 0.32, 0.04); poly(g, [[1.2, 2.34], [1.6, 2.22], [1.2, 2.12]]); } },
    { c: C.cream, f: (g) => { g.beginPath(); g.ellipse(0.35, 2.0, 0.62, 0.4, 0.12, 0, 7); g.fill(); disc(g, 0.94, 2.3, 0.3); poly(g, [[-0.15, 2.2], [-0.72, 2.34], [-0.2, 1.8]]); }, o: { lip: 1, shadow: 1.2 } },
    { c: '#8d9aa6', f: (g) => { g.beginPath(); g.ellipse(0.2, 2.02, 0.5, 0.25, 0.25, 0, 7); g.fill(); poly(g, [[-0.12, 2.16], [-0.74, 2.36], [-0.3, 1.94]]); }, o: { lip: 0.9 } },
    { c: C.ink, print: true, f: (g) => { disc(g, 1.02, 2.36, 0.055); } },
  ], { speck: 0.16 });
}
function waves(x, z, yaw, seed) {
  const mk = (sd, w, h, n) => P2.shape.waves(P2.rng(sd), { w, h, crests: n });
  const paintW = (col, sd) => (P) => { const { box, pts } = P, r = P2.rng(sd);
    P.gradient(sh(col, 0.12), sh(col, -0.1), 0.3); P.felt(0.6);
    P.layer([[box.x0, 0], ...pts.slice(1, -1).map(([px, py]) => [px, py * 0.42]), [box.x1, 0]], sh(col, -0.16), { lip: 0.6 });
    P.layer([...pts.slice(1, -1), ...pts.slice(1, -1).reverse().map(([px, py]) => [px, py - 0.17 - 0.1 * py])], C.foam, { lip: 0.5, shade: 0.8, shadow: 1.1 });
    P.draw((g) => { g.strokeStyle = rgba(C.foam, 0.8); g.lineCap = 'round'; for (let k = 0; k < 6; k++) { const px = box.x0 + box.w * (0.1 + r() * 0.8), py = box.h * (0.12 + r() * 0.2); stroke(g, [[px - 0.2, py], [px, py + 0.04], [px + 0.2, py]], 0.055); } }); };
  return node(layeredCard([{ pts: mk(seed, 4.2, 0.95, 4), paint: paintW('#5fb0b8', seed) }, { pts: mk(seed + 3, 3.1, 0.62, 3).map(([px, py]) => [px + 0.5, py]), paint: paintW('#7cc4c6', seed + 5), z: 0.5 }], card(x, z)), 0.95, x, z, yaw);
}
// palms: a crossed pair; each plane is its own seeded palm (front and side view)
function palmSpec(seed, { Hc = 5.6, n = 7, L = 2.7, lean = 0.2 } = {}) {
  const r = P2.rng(seed), cx = lean, cy = Hc, fr = [];
  for (let i = 0; i < n; i++) {
    const a = PI * (1.13 - 1.26 * (i / (n - 1))) + (r() - 0.5) * 0.14, len = L * (0.88 + r() * 0.22) * (0.84 + 0.16 * Math.abs(Math.cos(a)));
    const droop = len * (0.24 + 0.22 * Math.abs(Math.cos(a)));
    fr.push({ ang: a, a: [cx, cy], c: [cx + Math.cos(a) * len * 0.5, cy + Math.sin(a) * len * 0.75 + len * 0.22], b: [cx + Math.cos(a) * len, cy + Math.sin(a) * len * 0.8 - droop], W: 1.0 + r() * 0.2, tone: i % 2 });
  }
  fr.sort((p, q) => Math.abs(Math.cos(q.ang)) - Math.abs(Math.cos(p.ang)));     // side fronds at the back, the top ones in front
  return { cx, cy, fr, tr: [0, 0, lean * 1.7 - 0.2, Hc * 0.5, cx, cy, 0.86, 0.56] };
}
const mirrorPalm = (S) => ({ cx: -S.cx, cy: S.cy, fr: S.fr.map((f) => ({ ...f, a: [-f.a[0], f.a[1]], c: [-f.c[0], f.c[1]], b: [-f.b[0], f.b[1]] })), tr: [-S.tr[0], S.tr[1], -S.tr[2], S.tr[3], -S.tr[4], S.tr[5], S.tr[6], S.tr[7]] });
function palmCard(S) {
  const pts = cut((g) => { P2.fillLimb(g, ...S.tr); rrect(g, -0.58, 0, 1.16, 0.3, 0.1); for (const f of S.fr) blade(g, f.a, f.c, f.b, f.W); disc(g, S.cx, S.cy - 0.15, 0.55); }, { w: 7.6, h: S.cy + 2.6, name: 'palm' });
  const paint = (P) => {
    P.fill(C.frondDark); P.felt(0.7);
    const [x0, y0, mx, my, x1, y1, w0, w1] = S.tr, a = [x0, y0], c = [mx, my], b = [x1, y1];
    P.layer((g) => { P2.fillLimb(g, ...S.tr); rrect(g, -0.58, 0, 1.16, 0.3, 0.1); }, C.trunk, { lip: 0.9, felt: 0.6 });
    P.layer((g) => { for (let k = 0; k < 8; k++) { const t0 = 0.06 + k * 0.118, t1 = t0 + 0.062; const seg = (t, up) => { const p = q2(a, c, b, t), d = q2d(a, c, b, t), dl = Math.hypot(...d), w = (w0 + (w1 - w0) * t) / 2 + 0.03; return [[p[0] - d[1] / dl * w, p[1] + d[0] / dl * w], [p[0] + d[0] / dl * up, p[1] + d[1] / dl * up], [p[0] + d[1] / dl * w, p[1] - d[0] / dl * w]]; };
      g.fillStyle = k % 2 ? C.trunkDark : sh(C.trunk, 0.3); const lo = seg(t0, 0.13), hi = seg(t1, 0.13); poly(g, [lo[0], lo[1], lo[2], hi[2], hi[1], hi[0]]); } }, C.trunkDark, { lip: 0.7, depth: 0.7, shadow: 0.7 });
    for (const f of S.fr) {
      P.layer((g) => blade(g, f.a, f.c, f.b, f.W), f.tone ? C.frond : C.frondDark, { lip: 1, shadow: 1.3, felt: 0.5 });
      P.layer((g) => { for (let k = 0; k < 6; k++) { const t = 0.17 + k * 0.135, p = q2(f.a, f.c, f.b, t), d = q2d(f.a, f.c, f.b, t), an = Math.atan2(d[1], d[0]);
        for (const s of [-1, 1]) { g.fillStyle = (k + (s > 0 ? 1 : 0)) % 3 === 0 ? C.lime : C.frondLight; leaf(g, p[0], p[1], f.W * 0.6 * (1.05 - t * 0.5), an + s * 0.72, 0.36); } } }, C.frondLight, { lip: 0.7, depth: 0.6, shadow: 0.7 });
      P.draw((g) => { g.strokeStyle = rgba(C.cream, 0.7); g.lineCap = 'round'; g.lineWidth = 0.06; g.beginPath(); g.moveTo(...q2(f.a, f.c, f.b, 0.08)); for (let t = 0.14; t <= 0.94; t += 0.08) g.lineTo(...q2(f.a, f.c, f.b, t)); g.stroke(); });
    }
    P.layer((g) => { for (const [dx, dy] of [[-0.3, -0.2], [0.26, -0.26], [0, -0.52]]) disc(g, S.cx + dx, S.cy + dy, 0.29); }, C.coconut, { lip: 1, shadow: 1.3 });
    P.draw((g) => { g.fillStyle = rgba('#e7b98a', 0.7); for (const [dx, dy] of [[-0.3, -0.2], [0.26, -0.26], [0, -0.52]]) disc(g, S.cx + dx - 0.08, S.cy + dy + 0.09, 0.07); });
    P.innerShade(C.ink, { alpha: 0.2, blurPx: 8 });
  };
  return [pts, paint];
}
function campfire() {
  const stones = [[-0.95, 0.3], [-0.5, 0.25], [0.0, 0.3], [0.52, 0.26], [0.98, 0.3]];
  const tongue = (g, x, w, h, lean) => blade(g, [x, 0.5], [x - lean * 0.6, 0.5 + h * 0.5], [x + lean, 0.5 + h], w, { root: 0.75, tip: 0.2, peak: 0.25 });
  return collage('campfire', 3.2, 3.0, [
    { c: C.woodDark, f: (g) => { P2.fillLimb(g, -1.0, 0.36, 0, 0.6, 0.95, 0.95, 0.34, 0.3); P2.fillLimb(g, 1.0, 0.36, 0, 0.6, -0.95, 0.95, 0.34, 0.3); rrect(g, -1.2, 0, 2.4, 0.3, 0.1); } },
    { c: C.wood, f: (g) => { P2.fillLimb(g, 1.0, 0.36, 0, 0.6, -0.95, 0.95, 0.3, 0.26); }, o: { lip: 1 } },
    { c: C.cream, f: (g) => { disc(g, -0.95, 0.95, 0.12); disc(g, 0.95, 0.95, 0.12); }, o: { depth: 0.5 } },
    { c: C.coral, f: (g) => { tongue(g, 0, 1.05, 1.95, 0.16); tongue(g, -0.42, 0.62, 1.2, -0.2); tongue(g, 0.46, 0.6, 1.3, 0.24); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.yellow, f: (g) => { tongue(g, 0.02, 0.7, 1.35, 0.1); tongue(g, -0.36, 0.36, 0.72, -0.1); tongue(g, 0.4, 0.34, 0.8, 0.12); }, o: { lip: 0.8, depth: 0.8 }, glow: 0.8 },
    { c: C.cream, f: (g) => { tongue(g, 0.03, 0.36, 0.72, 0.04); }, o: { depth: 0.6 }, glow: 1 },
    { c: C.stone, f: (g) => { stones.forEach(([x, r], i) => { g.fillStyle = i % 2 ? sh(C.stone, 0.14) : C.stone; halfEll(g, x, r, r * 1.05); }); }, o: { lip: 1, shadow: 1.3 } },
  ], { speck: 0.1, shade: 0.2 });
}
function sandcastle() {
  const s = '#dba95f', tower = (g, x, w, h) => { rrect(g, x - w / 2, 0, w, h, 0.06); for (const k of [-1, 0, 1]) rrect(g, x + k * w * 0.36 - w * 0.13, h - 0.04, w * 0.26, 0.24, 0.05); };
  return collage('sandcastle', 3.4, 3.1, [
    { c: sh(s, -0.12), f: (g) => { halfEll(g, 0, 1.5, 0.42); tower(g, -0.92, 0.72, 1.25); tower(g, 0.92, 0.72, 1.25); rrect(g, -0.9, 0, 1.8, 0.95, 0.05); } },
    { c: s, f: (g) => { tower(g, 0, 1.0, 1.75); }, o: { lip: 1, shadow: 1.3 } },
    { c: sh(s, 0.3), f: (g) => { rrect(g, -0.5, 1.45, 1.0, 0.16, 0.04); rrect(g, -1.28, 1.0, 0.72, 0.13, 0.04); rrect(g, 0.56, 1.0, 0.72, 0.13, 0.04); }, o: { depth: 0.6 } },
    { c: sh(s, -0.42), f: (g) => { g.beginPath(); g.moveTo(-0.26, 0); g.lineTo(-0.26, 0.5); g.arc(0, 0.5, 0.26, PI, 0, true); g.lineTo(0.26, 0); g.closePath(); g.fill(); for (const x of [-0.92, 0.92]) rrect(g, x - 0.1, 0.55, 0.2, 0.3, 0.1); rrect(g, -0.09, 1.02, 0.18, 0.26, 0.09); }, o: { lip: 0, shade: 0, shadow: 0, depth: 0.5 } },
    { c: sh(s, 0.38), f: (g) => halfEll(g, -0.1, 1.2, 0.2, 0.0), o: { depth: 0.7 } },
    { c: C.woodDark, f: (g) => rrect(g, -0.06, 1.9, 0.13, 0.95, 0.04) },
    { c: C.coral, f: (g) => poly(g, [[0.05, 2.84], [0.92, 2.6], [0.05, 2.32]]), o: { lip: 1 } },
    { c: C.cream, print: true, f: (g) => { disc(g, 0.3, 2.59, 0.075); for (const [x, y] of [[-0.9, 0.3], [0.9, 0.3], [-0.5, 0.2], [0.55, 0.22]]) disc(g, x, y, 0.06); } },
  ], { speck: 0.2 });
}
function buoy() {
  const k = 0.12;   // a slight lean, as if riding a swell
  const sk = (x, y) => [x + y * k, y];
  return collage('buoy', 2.6, 3.4, [
    { c: C.foam, f: (g) => { for (let i = 0; i < 6; i++) disc(g, -0.85 + i * 0.34, 0.1, 0.24); rrect(g, -0.9, 0, 1.8, 0.14); } },
    { c: C.navy, f: (g) => poly(g, [sk(-0.72, 0.16), sk(0.72, 0.16), sk(0.6, 0.62), sk(-0.6, 0.62)]), o: { lip: 0.8 } },
    { c: C.coral, f: (g) => poly(g, [sk(-0.6, 0.56), sk(0.6, 0.56), sk(0.3, 2.1), sk(-0.3, 2.1)]), o: { lip: 1, shadow: 1.2 } },
    { c: C.cream, f: (g) => { poly(g, [sk(-0.5, 1.06), sk(0.5, 1.06), sk(0.41, 1.52), sk(-0.41, 1.52)]); }, o: { lip: 0.8, depth: 0.7 } },
    { c: C.woodDark, f: (g) => poly(g, [sk(-0.32, 2.05), sk(0.32, 2.05), sk(0.26, 2.3), sk(-0.26, 2.3)]) },
    { c: C.yellow, f: (g) => disc(g, ...sk(0, 2.62), 0.36), o: { lip: 1, shadow: 1.2 }, glow: 0.7 },
    { c: C.cream, print: true, f: (g) => disc(g, ...sk(-0.1, 2.72), 0.12) },
    { c: rgba(C.foam, 0.9), f: (g) => { for (let i = 0; i < 5; i++) disc(g, -0.7 + i * 0.35, 0.02, 0.17); }, o: { depth: 0.6, shadow: 1.1 } },
  ], { speck: 0.12 });
}
function totem() {
  const pts = cut((g) => { rrect(g, -0.62, 0, 1.24, 3.2, 0.3); rrect(g, -1.1, 2.3, 2.2, 0.56, 0.2); rrect(g, -0.74, 0, 1.48, 0.32, 0.08); }, { w: 2.6, h: 3.4, name: 'totem' });
  const paint = (P) => {
    P.fill(C.woodDark); P.felt(0.7);
    P.layer((g) => rrect(g, -1.04, 2.36, 2.08, 0.44, 0.16), C.yellow, { lip: 1 });
    P.layer((g) => rrect(g, -0.55, 2.16, 1.1, 0.98, 0.26), C.coral, { lip: 1, shadow: 1.2 });
    P.layer((g) => rrect(g, -0.55, 1.14, 1.1, 0.96, 0.2), C.teal, { lip: 1, shadow: 1.2 });
    P.layer((g) => rrect(g, -0.55, 0.36, 1.1, 0.72, 0.18), C.yellow, { lip: 1, shadow: 1.2 });
    P.layer((g) => { for (const y of [2.74, 1.72]) { disc(g, -0.24, y, 0.17); disc(g, 0.24, y, 0.17); } rrect(g, -0.36, 0.5, 0.72, 0.42, 0.1); rrect(g, -0.3, 2.3, 0.6, 0.2, 0.08); }, C.cream, { depth: 0.6, shadow: 1 });
    P.draw((g) => { g.fillStyle = C.ink; for (const y of [2.74, 1.72]) { disc(g, -0.22, y, 0.075); disc(g, 0.26, y, 0.075); } rrect(g, -0.3, 1.28, 0.6, 0.18, 0.08);
      g.fillStyle = C.coral; for (const x of [-0.24, -0.08, 0.08, 0.24]) rrect(g, x - 0.05, 0.56, 0.1, 0.3, 0.03); g.fillStyle = C.woodDark; for (const x of [-0.2, 0, 0.2]) rrect(g, x - 0.04, 2.32, 0.08, 0.16, 0.02);
      g.fillStyle = C.coral; for (const x of [-0.85, 0.85]) disc(g, x, 2.58, 0.1); });
    P.marks('dot', { color: '#fff8e6', alpha: 0.2, size: 0.03, density: 0.35 }); P.innerShade(C.ink, { alpha: 0.3, blurPx: 7 });
  };
  return [pts, paint];
}
function crates() {
  const plank = (g, x, y, w, h, n, tones) => { for (let i = 0; i < n; i++) { g.fillStyle = tones[i % tones.length]; rrect(g, x + 0.03, y + i * h / n + 0.02, w - 0.06, h / n - 0.04, 0.03); } };
  return collage('crates', 4.2, 2.8, [
    { c: C.woodDark, f: (g) => { rrect(g, -1.5, 0, 1.6, 1.42, 0.06); rrect(g, -1.22, 1.36, 1.1, 0.95, 0.06); rrect(g, 0.04, 0, 1.15, 1.6, 0.3); } },
    { c: C.wood, f: (g) => plank(g, -1.44, 0.06, 1.48, 1.3, 4, [C.wood, sh(C.wood, 0.14), sh(C.wood, -0.1)]), o: { lip: 0.9, depth: 0.7 } },
    { c: C.woodDark, f: (g) => { rrect(g, -1.5, 0, 0.2, 1.42, 0.04); rrect(g, -0.1, 0, 0.2, 1.42, 0.04); poly(g, [[-1.34, 0.06], [-1.14, 0.06], [-0.06, 1.36], [-0.26, 1.36]]); }, o: { lip: 0.9 } },
    { c: C.coral, f: (g) => plank(g, -1.16, 1.42, 0.98, 0.83, 3, [C.coral, sh(C.coral, 0.16), C.coralDark]), o: { lip: 0.9, depth: 0.7, shadow: 1.2 } },
    { c: C.cream, f: (g) => { disc(g, -0.67, 1.84, 0.22); }, o: { depth: 0.5 } },
    { c: C.coral, print: true, f: (g) => disc(g, -0.67, 1.84, 0.11) },
    { c: '#c99258', f: (g) => { for (let i = 0; i < 5; i++) { g.fillStyle = i % 2 ? '#c99258' : sh('#c99258', 0.16); const x = 0.1 + i * 0.207, bow = 0.07 * (1 - Math.abs(i - 2) / 2); rrect(g, x, 0.05 - bow * 0.2, 0.19, 1.5 + bow * 0.4, 0.07); } }, o: { lip: 0.8, depth: 0.7, shadow: 1.2 } },
    { c: C.tealDark, f: (g) => { rrect(g, 0.04, 0.3, 1.15, 0.17, 0.05); rrect(g, 0.04, 1.14, 1.15, 0.17, 0.05); }, o: { lip: 0.9, depth: 0.6 } },
    { c: C.cream, print: true, f: (g) => { for (const y of [0.385, 1.225]) for (const x of [0.24, 0.615, 0.99]) disc(g, x, y, 0.045); for (const [x, y] of [[-1.4, 0.16], [-1.4, 1.26], [0, 0.16], [0, 1.26]]) disc(g, x, y, 0.045); } },
  ], { speck: 0.16 });
}
function boat() {
  const hull = [[-1.5, 0.92], [1.62, 0.92], [1.2, 0.22], [0.9, 0.06], [-0.95, 0.06], [-1.25, 0.25]];
  return collage('boat', 4.6, 4.3, [
    { c: C.foam, f: (g) => { for (let i = 0; i < 9; i++) disc(g, -1.45 + i * 0.37, 0.1, 0.25); rrect(g, -1.5, 0, 3.0, 0.14); } },
    { c: C.woodDark, f: (g) => rrect(g, -0.1, 0.8, 0.2, 3.1, 0.06) },
    { c: C.cream, f: (g) => poly(g, [[0.06, 1.1], [0.06, 3.75], [1.55, 1.16]]), o: { lip: 1, shadow: 1.2 } },
    { c: C.coral, f: (g) => { poly(g, [[0.12, 1.62], [0.12, 2.02], [1.08, 2.02 - 0.0], [1.27, 1.62]]); poly(g, [[0.12, 2.52], [0.12, 2.9], [0.6, 2.9], [0.8, 2.52]]); }, o: { lip: 0.6, depth: 0.6, shadow: 0.5 } },
    { c: C.yellow, f: (g) => poly(g, [[-0.06, 1.12], [-0.06, 3.2], [-1.12, 1.18]]), o: { lip: 1, shadow: 1.2 } },
    { c: C.coral, f: (g) => poly(g, [[-0.08, 3.86], [-0.08, 4.18], [0.62, 4.02]]), o: { lip: 0.8 } },
    { c: C.coral, f: (g) => poly(g, hull), o: { lip: 1.1, shadow: 1.3 } },
    { c: C.cream, f: (g) => poly(g, [[-1.44, 0.82], [1.56, 0.82], [1.44, 0.62], [-1.36, 0.62]]), o: { lip: 0.6, depth: 0.6 } },
    { c: C.tealDark, f: (g) => poly(g, [[1.2, 0.22], [0.9, 0.06], [-0.95, 0.06], [-1.25, 0.25], [-1.2, 0.34], [1.26, 0.34]]), o: { lip: 0.5, depth: 0.6 } },
    { c: C.navy, print: true, f: (g) => { for (const x of [-0.7, 0, 0.7]) disc(g, x, 0.72, 0.07); } },
    { c: C.foam, f: (g) => { for (let i = 0; i < 8; i++) disc(g, -1.3 + i * 0.37, 0.02, 0.18); }, o: { depth: 0.6, shadow: 1.1 } },
  ], { speck: 0.12 });
}
function dolphin() {
  const a = [-1.05, 0.25], c = [0.1, 2.9], b = [1.25, 0.5], body = '#6a93ae';
  return collage('dolphin', 4.2, 2.9, [
    { c: C.foam, f: (g) => { for (let i = 0; i < 8; i++) disc(g, -1.3 + i * 0.37, 0.12, 0.27); rrect(g, -1.35, 0, 2.7, 0.16); } },
    { c: sh(body, -0.15), f: (g) => { poly(g, [[-0.25, 1.62], [-0.55, 2.42], [0.3, 1.86]]); poly(g, [[-0.9, 0.5], [-1.62, 0.3], [-1.2, 0.02], [-0.72, 0.05]]); poly(g, [[0.55, 1.2], [0.75, 0.55], [1.0, 1.1]]); } },
    { c: body, f: (g) => blade(g, a, c, b, 1.0, { root: 0.4, tip: 0.3, peak: 0.6, pw: 0.8 }), o: { lip: 1.1, shadow: 1.2 } },
    { c: C.cream, f: (g) => blade(g, [-0.72, 0.62], [0.16, 2.16], [1.14, 0.6], 0.42, { root: 0.3, tip: 0.3, peak: 0.6 }), o: { depth: 0.6, lip: 0.5, shadow: 0.4 } },
    { c: C.ink, print: true, f: (g) => disc(g, 0.92, 1.12, 0.06) },
    { c: C.foam, f: (g) => { for (let i = 0; i < 7; i++) disc(g, -1.1 + i * 0.37, 0.04, 0.2); }, o: { depth: 0.6, shadow: 1.1 } },
  ], { speck: 0.12 });
}
function surfboard() {
  const k = 0.11, sk = (x, y) => [x + y * k, y];
  const board = (g, s = 1) => { g.beginPath(); for (let i = 0; i <= 40; i++) { const t = i / 40 * 2 * PI, y = 1.75 + Math.cos(t) * 1.5 * s, x = Math.sin(t) * 0.5 * s * (1 - 0.18 * Math.cos(t)); const p = sk(x, y); i ? g.lineTo(...p) : g.moveTo(...p); } g.closePath(); g.fill(); };
  const band = (g, y0, y1) => { g.save(); g.beginPath(); for (let i = 0; i <= 40; i++) { const t = i / 40 * 2 * PI, y = 1.75 + Math.cos(t) * 1.44, x = Math.sin(t) * 0.45 * (1 - 0.18 * Math.cos(t)); const p = sk(x, y); i ? g.lineTo(...p) : g.moveTo(...p); } g.closePath(); g.clip(); poly(g, [sk(-0.7, y0), sk(0.7, y0 + 0.2), sk(0.7, y1 + 0.2), sk(-0.7, y1)]); g.restore(); };
  return collage('surfboard', 2.4, 3.5, [
    { c: '#c79a62', f: (g) => halfEll(g, 0.05, 0.85, 0.36) },
    { c: C.cream, f: (g) => board(g), o: { lip: 1.1, shadow: 1.3 } },
    { c: C.teal, f: (g) => board(g, 0.9), o: { depth: 0.6, lip: 0.6 } },
    { c: C.cream, f: (g) => band(g, 1.5, 2.0), o: { depth: 0.5, lip: 0.5, shadow: 0.5 } },
    { c: C.coral, f: (g) => { band(g, 1.62, 1.86); band(g, 2.35, 2.5); }, o: { depth: 0.5, lip: 0.5, shadow: 0.4 } },
    { c: C.yellow, f: (g) => { for (let q = 0; q < 5; q++) { const t = q / 5 * 6.283; disc(g, ...sk(0.02 + Math.cos(t) * 0.14, 2.78 + Math.sin(t) * 0.14), 0.12); } }, o: { depth: 0.5, shadow: 0.7 } },
    { c: C.coral, print: true, f: (g) => disc(g, ...sk(0.02, 2.78), 0.07) },
    { c: sh('#c79a62', 0.3), f: (g) => halfEll(g, -0.05, 0.7, 0.22), o: { depth: 0.7, shadow: 1.2 } },
  ], { speck: 0.12 });
}
// the hut: a box fold (bamboo walls, a coral door, teal shutters, bunting, a thatched roof)
function hut(x, z, yaw) {
  const w = 4.0, d = 2.7, wallH = 2.6, roofH = 2.1;
  const canes = (P, n) => { const { box } = P;
    P.gradient(sh(C.wood, 0.05), sh(C.wood, -0.12), 0.5); P.felt(0.7);
    P.layer((g) => { const cw = box.w / n; for (let i = 0; i < n; i++) { g.fillStyle = [C.wood, sh(C.wood, 0.2), sh(C.wood, -0.12)][(i * 7 + 1) % 3]; rrect(g, box.x0 + i * cw + 0.025, box.y0 - 0.2, cw - 0.05, box.h + 0.4, 0.07); } }, C.wood, { lip: 0.8, depth: 0.7, shadow: 0.6 });
    P.draw((g) => { const cw = box.w / n; g.strokeStyle = rgba(C.woodDark, 0.6); g.lineCap = 'round'; for (let i = 0; i < n; i++) for (const f of [0.3 + (i % 3) * 0.1, 0.72 + (i % 2) * 0.1]) stroke(g, [[box.x0 + i * cw + 0.06, box.y0 + box.h * f], [box.x0 + (i + 1) * cw - 0.06, box.y0 + box.h * f]], 0.04); }); };
  const front = (P) => { const { box } = P; canes(P, 12);
    P.layer((g) => rrect(g, box.x0 - 0.1, 0, box.w + 0.2, 0.3), C.woodDark, { lip: 0.8 });
    P.layer((g) => rrect(g, box.x0 - 0.1, wallH - 0.2, box.w + 0.2, 0.3), C.woodDark, { lip: 0.6, shade: 0.5 });
    const dx = -0.8, arch = (g, hw, hh) => { g.beginPath(); g.moveTo(dx - hw, 0); g.lineTo(dx - hw, hh - hw); g.arc(dx, hh - hw, hw, PI, 0, true); g.lineTo(dx + hw, 0); g.closePath(); g.fill(); };
    P.layer((g) => arch(g, 0.62, 1.74), C.cream, { lip: 0.8, shadow: 1.2 });
    P.layer((g) => arch(g, 0.48, 1.6), C.coral, { lip: 0.6, depth: 0.7 });
    P.draw((g) => { g.strokeStyle = rgba(C.coralDark, 0.8); g.lineCap = 'round'; for (const k of [-0.16, 0.16]) stroke(g, [[dx + k, 0.06], [dx + k, 1.38]], 0.045); g.fillStyle = C.yellow; disc(g, dx + 0.3, 0.8, 0.07); });
    const wx = 0.95, wy = 1.0;
    P.layer((g) => rrect(g, wx - 0.56, wy - 0.12, 1.12, 1.12, 0.08), C.cream, { lip: 0.8, shadow: 1.2 });
    P.layer((g) => rrect(g, wx - 0.42, wy, 0.84, 0.86, 0.05), '#f6d98a', { lip: 0, shade: 0.8, depth: 0.6 });
    P.layer((g) => { rrect(g, wx - 0.045, wy, 0.09, 0.86); rrect(g, wx - 0.42, wy + 0.39, 0.84, 0.09); rrect(g, wx - 0.62, wy - 0.2, 1.24, 0.14, 0.04); }, C.cream, { depth: 0.5, shadow: 0.6 });
    P.layer((g) => { rrect(g, wx - 0.93, wy - 0.04, 0.34, 0.96, 0.05); rrect(g, wx + 0.59, wy - 0.04, 0.34, 0.96, 0.05); }, C.teal, { lip: 0.9, shadow: 1.1 });
    P.draw((g) => { g.strokeStyle = rgba(C.tealDark, 0.9); g.lineCap = 'round'; for (const sx of [wx - 0.76, wx + 0.76]) for (const yy of [0.2, 0.42, 0.64]) stroke(g, [[sx - 0.1, wy + yy], [sx + 0.1, wy + yy]], 0.045); });
    P.layer((g) => { const cols = [C.coral, C.yellow, C.cream, C.teal, C.coral, C.yellow, C.cream, C.teal, C.coral]; for (let i = 0; i < 9; i++) { const u = (i + 0.5) / 9, fx = box.x0 + 0.3 + u * (box.w - 0.6), fy = wallH - 0.28 - Math.sin(u * PI) * 0.18; g.fillStyle = cols[i]; poly(g, [[fx - 0.17, fy], [fx + 0.17, fy], [fx, fy - 0.3]]); } }, C.coral, { lip: 0.6, depth: 0.6, shadow: 1.1 });
    P.innerShade(C.ink, { alpha: 0.2, blurPx: 9 }); };
  const gable = (P) => { const { box } = P; canes(P, 8); const cx = (box.x0 + box.x1) / 2;
    P.layer([[box.x0 - 0.1, wallH - 0.08], [cx, wallH + roofH + 0.1], [box.x1 + 0.1, wallH - 0.08]], sh(C.thatch, -0.2), { lip: 0.7 });
    P.draw((g) => { g.strokeStyle = rgba(C.woodDark, 0.5); g.lineCap = 'round'; for (let k = -3; k <= 3; k++) stroke(g, [[cx + k * 0.3, wallH], [cx + k * 0.12, wallH + roofH * (1 - Math.abs(k) / 3.6)]], 0.045); });
    P.layer((g) => rrect(g, box.x0 - 0.1, 0, box.w + 0.2, 0.3), C.woodDark, { lip: 0.8 });
    P.layer((g) => disc(g, cx, 1.45, 0.52), C.cream, { lip: 0.8, shadow: 1.2 }); P.layer((g) => disc(g, cx, 1.45, 0.37), '#f6d98a', { lip: 0, shade: 0.8, depth: 0.6 });
    P.layer((g) => { rrect(g, cx - 0.04, 1.08, 0.08, 0.74); rrect(g, cx - 0.37, 1.41, 0.74, 0.08); }, C.cream, { depth: 0.5, shadow: 0.5 });
    P.innerShade(C.ink, { alpha: 0.22, blurPx: 9 }); };
  const roof = (P) => { const { box } = P; P.fill(sh(C.thatch, -0.34)); P.felt(0.7);
    const rows = 5, rh = (box.h - 0.3) / rows, tones = [C.thatch, '#a8975a', sh(C.thatch, -0.2), sh(C.thatch, 0.24), '#a57c48', '#c9ae70'], r = P2.rng(17), nl = Math.round(box.w / 0.46);
    for (let k = 0; k < rows; k++) {       // from the eave up: every row of dried palm leaves overlaps the row below
      const yTop = box.y0 + (k + 1.42) * rh;
      P.layer((g) => { for (let i = -1; i <= nl; i++) { const x = box.x0 + (i + (k % 2) * 0.5) * box.w / nl + (r() - 0.5) * 0.1; g.fillStyle = tones[Math.floor(r() * tones.length)]; leaf(g, x, yTop, rh * (1.62 + r() * 0.2), -PI / 2 + (r() - 0.5) * 0.22, 0.4); } }, C.thatch, { lip: 0.9, shade: 0.9, shadow: 1.4, depth: 0.9, felt: 0.5 });
    }
    P.layer((g) => rrect(g, box.x0 - 0.1, box.y1 - 0.3, box.w + 0.2, 0.4), C.woodDark, { rim: 0.5, lip: 0.6, shadow: 1.2 });
    P.layer((g) => { for (let i = 0; i < 9; i++) { g.fillStyle = i % 2 ? C.frondDark : C.frond; leaf(g, box.x0 + 0.25 + i * (box.w - 0.5) / 8, box.y1 + 0.04, 0.6, -PI / 2 + (i % 2 ? 0.34 : -0.34), 0.36); } }, C.frond, { lip: 0.8, depth: 0.7, shadow: 1.1 }); };
  const n = boxFold({ w, d, wallH, roofH, overhang: 0.36, paper: H.paper, seed: 301, edgeWidth: 0.08, paints: { front, gable, roof }, print: { pxPerUnit: 40, effects: 1 } });
  return node(n, wallH + roofH, x, z, yaw, { level: true });
}
// the pier: a plank deck on posts (a platform: open timber), a mooring post and a life ring on the deck
function pier(x, z, yaw) {
  const w = 4.4, d = 1.8, h = 0.95, np = 4, pw = 0.46, beam = 0.34, gap = (w - np * pw) / (np - 1);
  const face = []; for (let i = 0; i < np; i++) { const xl = -w / 2 + i * (pw + gap), xr = xl + pw; face.push([xl, 0], [xr, 0]); if (i < np - 1) face.push([xr, h - beam], [xr + gap, h - beam]); } face.push([w / 2, h], [-w / 2, h]);
  const facePaint = (P) => { const { box } = P; P.gradient(sh(C.woodDark, 0.12), sh(C.woodDark, -0.1), 0.4); P.felt(0.7);
    P.layer((g) => rrect(g, box.x0 - 0.1, h - beam + 0.04, box.w + 0.2, beam, 0.03), sh(C.wood, -0.05), { lip: 0.9, shadow: 1.1 });
    P.draw((g) => { g.fillStyle = C.cream; for (let i = 0; i < np; i++) disc(g, -w / 2 + i * (pw + gap) + pw / 2, h - beam / 2 + 0.03, 0.055); g.fillStyle = rgba('#6f9a55', 0.75); for (let i = 0; i < np; i++) rrect(g, -w / 2 + i * (pw + gap) - 0.02, 0, pw + 0.04, 0.16, 0.03); }); };
  const deckPaint = (P) => { const { box } = P; P.fill(C.woodDark); P.felt(0.7);
    P.layer((g) => { const n = 10, pwd = box.w / n; for (let i = 0; i < n; i++) { g.fillStyle = [C.wood, sh(C.wood, 0.2), sh(C.wood, -0.1), sh(C.wood, 0.1)][(i * 5 + 2) % 4]; rrect(g, box.x0 + i * pwd + 0.03, box.y0 - 0.1, pwd - 0.06, box.h + 0.2, 0.03); } }, C.wood, { lip: 0.8, depth: 0.7 });
    P.draw((g) => { const n = 10, pwd = box.w / n; g.fillStyle = rgba(C.woodDark, 0.8); for (let i = 0; i < n; i++) for (const yy of [0.2, box.h - 0.2]) disc(g, box.x0 + (i + 0.5) * pwd, box.y0 + yy, 0.04);
      g.strokeStyle = rgba(C.woodDark, 0.35); g.lineCap = 'round'; for (let i = 0; i < n; i += 2) stroke(g, [[box.x0 + (i + 0.4) * pwd, box.y0 + 0.5], [box.x0 + (i + 0.5) * pwd, box.y0 + 1.3]], 0.035); }); };
  const n = platform({ w, d, h, paper: H.paper, seed: 401, edgeWidth: 0.08, facePts: face, supportPts: face.map(([px, py]) => [px * 0.92, py - h]), paints: { face: facePaint, deck: deckPaint, support: facePaint }, print: { pxPerUnit: 40, effects: 1 } });
  const deck = n.userData.deck, co = { ...card(x, z) };
  const [postPts, postPaint] = collage('mooring', 1.2, 1.5, [
    { c: C.woodDark, f: (g) => rrect(g, -0.24, 0, 0.48, 1.2, 0.1) }, { c: C.wood, f: (g) => rrect(g, -0.19, 0.05, 0.38, 0.86, 0.08), o: { lip: 0.9 } },
    { c: C.cream, f: (g) => rrect(g, -0.27, 0.86, 0.54, 0.2, 0.08), o: { lip: 0.7 } }, { c: C.coral, f: (g) => rrect(g, -0.24, 1.02, 0.48, 0.22, 0.1), o: { lip: 0.7 } }]);
  const [ringPts, ringPaint] = collage('lifering', 1.5, 1.4, [
    { c: C.cream, f: (g) => { disc(g, 0, 0.62, 0.6); rrect(g, -0.3, 0, 0.6, 0.2, 0.05); } },
    { c: C.coral, f: (g) => { for (const a0 of [0.35, 0.35 + PI / 2, 0.35 + PI, 0.35 + PI * 1.5]) { g.beginPath(); g.moveTo(0, 0.62); g.arc(0, 0.62, 0.6, a0, a0 + 0.85); g.closePath(); g.fill(); } }, o: { lip: 0.7, depth: 0.6 } },
    { c: C.woodDark, f: (g) => disc(g, 0, 0.62, 0.26), o: { lip: 0, shade: 0, shadow: 0, depth: 0.5 } }]);
  const p1 = makeCard(postPts, { ...co, paint: postPaint, seed: 411 }); p1.position.set(-w / 2 + 0.5, 0, -0.35); deck.add(p1);
  const p2 = makeCard(postPts, { ...co, paint: postPaint, seed: 412 }); p2.position.set(-w / 2 + 0.5, 0, -d + 0.3); deck.add(p2);
  const rg = makeCard(ringPts, { ...co, paint: ringPaint, seed: 413 }); rg.position.set(0.9, 0, -d + 0.35); rg.rotation.x = -0.16; deck.add(rg);
  return node(n, h + 1.2, x, z, yaw, { level: true });
}
// the lighthouse: stacked prisms (a stone plinth, a banded ten-sided tower, a gallery, a lamp room under a cone)
function lighthouse(x, z, yaw) {
  const ngon = (n, r) => Array.from({ length: n }, (_, k) => [r * Math.cos(2 * PI * k / n), r * Math.sin(2 * PI * k / n)]);
  const po = { paper: H.paper, edgeWidth: 0.07, print: { pxPerUnit: 40, effects: 1 } }, apo = (n, r) => r * Math.cos(PI / n);
  const stone = (P) => { const { box } = P; P.gradient(sh(C.stone, 0.12), sh(C.stone, -0.1), 0.4); P.felt(0.8);
    P.layer((g) => { let row = 0; for (let y = 0.04; y < box.h; y += 0.36, row++) for (let bx = box.x0 - 0.4 + (row % 2) * 0.33; bx < box.x1; bx += 0.66) { g.fillStyle = [C.stone, sh(C.stone, 0.2), sh(C.stone, -0.14)][Math.abs(Math.round(bx * 7 + row * 3)) % 3]; rrect(g, bx + 0.03, y, 0.6, 0.3, 0.06); } }, C.stone, { lip: 0.8, depth: 0.6 });
    P.draw((g) => { g.fillStyle = rgba('#7fa25a', 0.7); for (let k = 0; k < 3; k++) disc(g, box.x0 + box.w * (0.2 + k * 0.3), 0.04, 0.12); }); };
  const slab = (P) => { P.gradient(sh(C.stone, 0.3), sh(C.stone, 0.08), 0.5); P.felt(0.8); P.marks('dot', { color: C.stoneDark, alpha: 0.35, size: 0.04, density: 0.5 }); };
  const Ht = 4.3, band = Ht / 5;
  const wall = (door, win) => (P) => { const { box } = P; P.gradient(sh(C.cream, 0.02), sh(C.cream, -0.1), 0.4); P.felt(0.7);
    P.layer((g) => { for (const k of [0, 2, 4]) rrect(g, box.x0 - 0.1, k * band + (k ? 0 : -0.1), box.w + 0.2, band + (k ? 0 : 0.1)); }, C.coral, { lip: 0.7, shade: 0.7, felt: 0.5 });
    if (door) { const cx = (box.x0 + box.x1) / 2, arch = (g, hw, hh) => { g.beginPath(); g.moveTo(cx - hw, 0); g.lineTo(cx - hw, hh - hw); g.arc(cx, hh - hw, hw, PI, 0, true); g.lineTo(cx + hw, 0); g.closePath(); g.fill(); };
      P.layer((g) => arch(g, 0.3, 0.92), C.cream, { lip: 0.7, depth: 0.7 }); P.layer((g) => arch(g, 0.21, 0.82), C.tealDark, { lip: 0, depth: 0.5 }); }
    if (win != null) { const cx = (box.x0 + box.x1) / 2; P.layer((g) => rrect(g, cx - 0.19, win - 0.06, 0.38, 0.52, 0.16), C.cream, { depth: 0.6 }); P.layer((g) => rrect(g, cx - 0.11, win, 0.22, 0.38, 0.1), C.navy, { lip: 0, depth: 0.4 }); }
    P.marks('dot', { color: C.ink, alpha: 0.12, size: 0.05, density: 0.4 }); };
  const walls = [wall(true, 2.9), wall(false, null), wall(false, 2.0), wall(false, null), wall(false, null), wall(false, null), wall(false, null), wall(false, null), wall(false, 1.4), wall(false, null)];
  const collar = (P) => { P.fill(C.navy); P.felt(0.7); P.layer((g) => rrect(g, P.box.x0 - 0.1, P.box.h * 0.55, P.box.w + 0.2, P.box.h * 0.6), C.cream, { lip: 0.6, depth: 0.5 }); };
  const collarTop = (P) => { P.fill(sh(C.navy, 0.12)); P.felt(0.7); P.marks('dot', { color: C.cream, alpha: 0.35, size: 0.05, density: 0.4 }); };
  const lampWall = (P) => { const { box } = P; P.fill(C.cream); P.felt(0.6);
    P.layer((g) => rrect(g, box.x0 + 0.07, 0.14, box.w - 0.14, box.h - 0.28, 0.05), '#f8d878', { lip: 0, shade: 0.9, depth: 0.6 });
    P.layer((g) => rrect(g, box.x0 - 0.1, box.h * 0.46, box.w + 0.2, 0.1), C.cream, { depth: 0.4, shadow: 0.5 });
    P.glow((g) => { g.fillStyle = '#fff'; g.fillRect(box.x0 + 0.09, 0.16, box.w - 0.18, box.h - 0.32); }); };
  const cone = (P) => { const { box } = P; P.gradient(sh(C.coral, 0.08), sh(C.coralDark, -0.05), 0.3); P.felt(0.7);
    P.layer((g) => rrect(g, box.x0 - 0.1, -0.05, box.w + 0.2, 0.2), C.cream, { lip: 0.5, depth: 0.5 }); };
  const plinth = prismFold(ngon(8, 1.8), { ...po, h: 0.7, roof: 'flat', seed: 501, paints: { wall: stone, roof: slab } });
  const tower = prismFold(ngon(10, 1.18), { ...po, h: Ht, roof: 'flat', seed: 521, paints: { wall: walls, roof: collarTop } });
  tower.position.z = apo(10, 1.18); plinth.userData.top.add(tower);
  const gallery = prismFold(ngon(10, 1.56), { ...po, h: 0.4, roof: 'flat', seed: 541, paints: { wall: collar, roof: collarTop } });
  gallery.position.z = apo(10, 1.56); tower.userData.top.add(gallery);
  const lamp = prismFold(ngon(8, 0.86), { ...po, h: 1.15, roof: 'pyramid', roofH: 1.05, seed: 561, paints: { wall: lampWall, roof: cone } });
  lamp.position.z = apo(8, 0.86); gallery.userData.top.add(lamp);
  H.glowing(lamp);
  return node(plinth, 7.6, x, z, yaw, { level: true });
}

// ---- 6. placement: the island's 30 days ---------------------------------------------------------------------------
const PIECES = [];
const EDGE = 0.06;
const card = (x, z) => ({ ...H.cardOpts(x, z), pxPerUnit: 40, effects: 1, edgeWidth: EDGE });
const node = (n, height, x, z, yaw = null, o = {}) => H.popup(null, null, { node: n, height, x, z, yaw: yaw ?? Math.atan2(H.camera.position.x - x, H.camera.position.z - z) * 0.6, effects: 1, ...o });
const put = (pp, x, z, o = {}) => H.popup(pp[0], pp[1], { x, z, effects: 1, edge: EDGE, ...o });
const face = (x, z, off = 0) => Math.atan2(H.camera.position.x - x, H.camera.position.z - z) * 0.6 + off;
function add(name, day, kind, sway, handle) { PIECES.push({ id: String(PIECES.length + 1).padStart(2, '0'), name, day, kind, sway, handle }); return handle; }
const palm = (seed, x, z, yaw, o) => { const SA = palmSpec(seed, o), SB = palmSpec(seed + 50, { ...o, lean: 0 }), A = palmCard(SA), B = palmCard(SB);
  return node(crossCard(A[0], { ...card(x, z), paint: A[1], back: palmCard(mirrorPalm(SA))[1], backRes: 1, second: { pts: B[0], paint: B[1], back: palmCard(mirrorPalm(SB))[1] } }), SA.cy + 2, x, z, face(x, z, yaw)); };

add('dune', 1, 'rock', 0, put(dune(), 4.9, -3.5, { yaw: face(4.9, -3.5, -0.06), level: true }));
add('shell', 1, 'prop', 0, put(shell(), -4.7, 3.9, { yaw: face(-4.7, 3.9, 0.12), scale: 1.15 }));
add('sprout', 1, 'grass', 3, put(sprout(), 1.3, 0.5, { yaw: face(1.3, 0.5, -0.1), scale: 1.4 }));
add('crab', 1, 'prop', 0, put(crab(), 4.2, 3.9, { yaw: face(4.2, 3.9, -0.14), scale: 1.2 }));
add('grass tuft', 2, 'grass', 3, put(tuft(61), -6.6, -1.0, { yaw: face(-6.6, -1.0, 0.1) }));
add('wave', 3, 'sea', 1, waves(-3.0, 6.2, face(-3.0, 6.2, 0.05), 71));
add('red flowers', 4, 'grass', 2.5, put(flowers(81, C.coral, '#e8765a', C.yellow), 2.9, 1.0, { yaw: face(2.9, 1.0, 0.08) }));
add('meadow mound', 5, 'rock', 0, put(mound(), 5.0, -2.4, { yaw: face(5.0, -2.4, 0.05), level: true }));
add('flower bush', 6, 'bush', 1.5, bush(-5.6, 1.0, face(-5.6, 1.0, 0.08)));
add('rocks', 7, 'rock', 0, rocks(9.1, 3.4, face(9.1, 3.4, -0.1)));
add('palm', 8, 'tree', 2, palm(101, -7.6, -1.5, 0.42, { Hc: 5.5, L: 2.8, lean: -0.3 }));
add('grass tuft 2', 9, 'grass', 3, put(tuft(63, { w: 2.0, h: 1.5 }), 6.5, 0.7, { yaw: face(6.5, 0.7, -0.1) }));
add('rock with a seagull', 10, 'sea', 0, put(gullRock(), 11.3, 1.2, { yaw: face(11.3, 1.2, -0.08), level: true }));
add('yellow flowers', 11, 'grass', 2.5, put(flowers(83, C.yellow, C.cream, C.coral), -0.4, 3.8, { yaw: face(-0.4, 3.8, -0.1) }));
add('banana plant', 12, 'bush', 2, banana(6.2, 1.8, face(6.2, 1.8, -0.05)));
add('palm 2', 13, 'tree', 2, palm(103, 5.4, -4.3, -0.4, { Hc: 5.1, L: 2.5, lean: 0.3 }));
add('sandcastle', 14, 'prop', 0, put(sandcastle(), -2.9, 2.6, { yaw: face(-2.9, 2.6, 0.06), level: true }));
add('campfire', 15, 'prop', 0, put(campfire(), 2.3, 2.5, { yaw: face(2.3, 2.5, -0.05), level: true }));
add('buoy', 16, 'sea', 2, put(buoy(), -12.2, -4.2, { yaw: face(-12.2, -4.2, 0.1) }));
add('palm 3', 17, 'tree', 2, palm(105, -4.9, -3.2, -0.38, { Hc: 4.8, L: 2.5, lean: 0.3 }));
add('wave 2', 18, 'sea', 1, waves(9.4, 5.9, face(9.4, 5.9, -0.06), 75));
add('hut', 19, 'building', 0, hut(-2.6, 0.0, 0.3));
add('totem', 20, 'prop', 0, H.popup(...totem(), { x: 4.9, z: 0.2, cross: 'half', yaw: face(4.9, 0.2, -0.12), effects: 1, edge: EDGE, level: true }));
add('pier', 21, 'building', 0, pier(-10.0, 2.6, 0.45));
add('crates and barrel', 22, 'prop', 0, put(crates(), -7.5, 3.1, { yaw: face(-7.5, 3.1, 0.1), level: true }));
add('boat', 23, 'sea', 1.5, put(boat(), -9.9, 5.3, { yaw: face(-9.9, 5.3, 0.12) }));
add('palm 4', 25, 'tree', 2, palm(107, -1.5, -4.3, 0.4, { Hc: 5.5, L: 2.6, lean: 0.3 }));
add('dolphin', 26, 'sea', 1, put(dolphin(), 12.6, -2.4, { yaw: face(12.6, -2.4, -0.1) }));
add('surfboard', 28, 'prop', 0, put(surfboard(), 2.6, -0.1, { yaw: face(2.6, -0.1, -0.08), level: true }));
add('lighthouse', 30, 'building', 0, lighthouse(7.7, -1.9, 0.32));
for (const p of PIECES) if (p.name === 'campfire' || p.name === 'buoy') H.glowing(p.handle.group);

H.setHero(H.popup(null, null, { node: new THREE.Group(), height: 0.1, x: 0, z: 0, yaw: 0 }));   // no hero in this brief: an empty handle
H.start();

// ---- 7. switches and jobs -----------------------------------------------------------------------------------------
const pc = window.__papercraft, lens = pc.post;
const meshes = (p) => { const out = []; p.handle.group.traverse((o) => { if (o.isMesh) out.push(o); }); return out; };
const setDay = (n) => { for (const p of PIECES) p.handle.group.visible = p.day <= n; };
const only = (id) => { for (const p of PIECES) p.handle.group.visible = p.id === id; };
const ghost = (p, on) => { for (const m of meshes(p)) for (const mat of [].concat(m.material)) { mat.colorWrite = !on; mat.depthWrite = !on; } };   // casts its shadow, draws nothing
const beyond = H.scene.children.find((o) => o.isMesh && o !== sheet && o.geometry.type === 'PlaneGeometry');
const mats0 = [sheet.material, beyond.material, H.scene.background];
function backdrop(c) {     // 'black' | 'white' | null: a flat unlit backdrop in the ground's place (the difference matte)
  if (!c) { sheet.material = mats0[0]; beyond.material = mats0[1]; H.scene.background = mats0[2]; return; }
  const m = new THREE.MeshBasicMaterial({ color: c === 'white' ? 0xffffff : 0x000000 });
  sheet.material = m; beyond.material = m; H.scene.background = new THREE.Color(c === 'white' ? 0xffffff : 0x000000);
}
const settle = () => { for (const h of H.hinges) { h.swayAmp = 0; h.reset(1); } pc.step(1 / 60); };
const draw = () => lens.render(0);
const save = (name) => post('/save?name=' + encodeURIComponent(name), H.renderer.domElement.toDataURL('image/png'));
const clean = () => { lens.o.grain = 0; lens.o.chroma = 0; lens.apply(); };
const two = (n) => String(n).padStart(2, '0');

if (Q.has('clean') || Q.has('job')) clean();
if (Q.has('noshadows')) for (const p of PIECES) for (const m of meshes(p)) m.castShadow = false;
if (Q.has('day')) setDay(Number(Q.get('day')));
if (Q.has('only')) only(two(Q.get('only')));
if (Q.has('bg')) backdrop(Q.get('bg'));

// ---- 8. life: small extra cards for the phone to move about (gull, butterflies, smoke, fish, splash, turtle, crab pose) ----
// Built ONLY with ?life=name (show that one card alone, floating in the sharp band) or ?job=life (render every card over
// the ground, black and white into raw/life/ for tools/life.py). They are not PIECES: days and ?job=export never see them.
const LIFE = [];
function buildLife() {
  const PXU = 54.5, AT = [-0.5, 2.2, -0.4];   // px per world unit across the view at the focus; where the cards float
  const ell = (g, x, y, rx, ry, rot = 0) => { g.beginPath(); g.ellipse(x, y, rx, ry, rot, 0, 7); g.fill(); };
  /** px: the card's width in the frame; mode 'bill' faces the camera, 'stand' stands plumb, 'flat' lies on the page. */
  const lifeCard = (name, pp, { px, mode = 'bill', c = null, s = null, yaw = 0, K = 50, edge = 0.05, base = false }) => {
    const [pts, paint] = pp, box = P2.bbox(pts); s = s || px / (PXU * box.w); c = c || [(box.x0 + box.x1) / 2, (box.y0 + box.y1) / 2];
    const m = makeCard(pts, { paint, paper: H.paper, seed: 900 + LIFE.length, thickness: 0.05 / s, edgeWidth: edge / s, pxPerUnit: K / s, effects: 1, contact: { amount: base ? 0.1 : 0, height: 0.4 }, folds: base ? ['bottom'] : [] });
    m.castShadow = false; m.receiveShadow = false; m.scale.setScalar(s); m.position.set(-c[0] * s, -c[1] * s, 0);
    const g = new THREE.Group(); g.add(m); g.position.set(...AT); g.visible = false;
    if (mode === 'bill') g.quaternion.copy(H.camera.quaternion);
    else if (mode === 'flat') { g.rotation.order = 'YXZ'; g.rotation.y = yaw; g.rotation.x = -PI / 2; }
    else g.rotation.y = face(AT[0], AT[2], yaw);
    H.scene.add(g); LIFE.push({ name, g, m }); return s;
  };
  // the gull: grey wings with dark tips, a cream body; wings up (a) / down (b) about the same shoulder
  const gull = (up) => { const y0 = 1.9, wing = (s) => [[s * 0.12, y0 + 0.05], [s * 0.95, y0 + (up ? 1.35 : 0.5)], [s * 1.9, y0 + (up ? 0.8 : -0.95)]];
    const wo = { root: 0.62, tip: 0.3, peak: 0.42 }, tipOf = (s) => { const [a, c, b] = wing(s); return [q2(a, c, b, 0.66), q2(a, c, b, 0.86), b]; };
    const body = (g) => { ell(g, -0.02, y0 - 0.08, 0.52, 0.36, 0.1); poly(g, [[-0.3, y0 + 0.14], [-1.0, y0 - 0.12], [-0.3, y0 - 0.36]]); disc(g, 0.5, y0 + 0.12, 0.28); };
    const beak = (g) => poly(g, [[0.7, y0 + 0.26], [1.14, y0 + 0.08], [0.7, y0 - 0.04]]);
    return collage('gull', 4.6, 3.8, [
      { c: '#7f8c99', f: (g) => { for (const s of [-1, 1]) blade(g, ...wing(s), 0.78, wo); body(g); beak(g); } },
      { c: '#aab5bf', f: (g) => { for (const s of [-1, 1]) { const [a, c, b] = wing(s); blade(g, a, c, q2(a, c, b, 0.9), 0.56, wo); } }, o: { lip: 1, depth: 0.7 } },
      { c: '#4d4a55', f: (g) => { for (const s of [-1, 1]) blade(g, ...tipOf(s), 0.5, { root: 0.9, tip: 0.45, peak: 0.2 }); }, o: { lip: 0.5, depth: 0.5, shadow: 0.6 } },
      { c: C.cream, f: body, o: { lip: 1, shadow: 1.2 } },
      { c: C.yellow, f: beak, o: { lip: 0.6, depth: 0.5 } },
      { c: C.ink, print: true, f: (g) => disc(g, 0.58, y0 + 0.2, 0.07) },
    ], { speck: 0.08, shade: 0.2 }); };
  const gs = lifeCard('gull_a', gull(true), { px: 80, c: [0, 1.9] }); lifeCard('gull_b', gull(false), { s: gs, c: [0, 1.9] });
  // butterflies: four wings and a dark body; open (a) / nearly closed (b)
  const fly = (edge, wingC, spot, open) => { const k = open ? 1 : 0.36, y0 = 1.3;
    const wings = (g, f) => { for (const s of [-1, 1]) { ell(g, s * 0.66 * k, y0 + 0.3, 0.66 * k * f, 0.56 * f, -s * 0.4 * k); ell(g, s * 0.5 * k, y0 - 0.48, 0.48 * k * f, 0.42 * f, s * 0.3 * k); } };
    const body = (g) => { P2.fillLimb(g, 0, y0 - 0.75, 0, y0, 0, y0 + 0.5, 0.2, 0.26); disc(g, 0, y0 + 0.62, 0.17); };
    return collage('butterfly', 3.0, 2.8, [
      { c: edge, f: (g) => { wings(g, 1); body(g); } },
      { c: wingC, f: (g) => wings(g, 0.76), o: { lip: 1, depth: 0.7 } },
      { c: spot, f: (g) => { for (const s of [-1, 1]) { disc(g, s * 0.7 * k, y0 + 0.34, 0.2 * Math.max(k, 0.6)); disc(g, s * 0.52 * k, y0 - 0.5, 0.14 * Math.max(k, 0.6)); } }, o: { depth: 0.4, shadow: 0.5, lip: 0.5 } },
      { c: C.ink, f: body, o: { lip: 0.4, depth: 0.6, shadow: 1 } },
    ], { speck: 0, shade: 0.15 }); };
  for (const [nm, e, w, sp] of [['butterfly', C.coralDark, C.coral, C.yellow], ['butterfly2', '#7d3f6a', C.yellow, C.coral]]) {
    const s = lifeCard(nm + '_a', fly(e, w, sp, true), { px: 32, c: [0, 1.3], edge: 0.035 }); lifeCard(nm + '_b', fly(e, w, sp, false), { s, c: [0, 1.3], edge: 0.035 }); }
  // smoke: cream puffs cut in scallops, a paler puff on top, a printed curl
  const smoke = (L) => { const up = 0.3, D2 = L.map(([x, y, r]) => [x, y + up, r]);
    return collage('smoke', 3.6, 2.6, [
      { c: '#e3d6b8', f: (g) => { for (const [x, y, r] of D2) disc(g, x, y, r); } },
      { c: C.cream, f: (g) => { for (const [x, y, r] of D2) disc(g, x - 0.05, y + 0.07, r * 0.74); }, o: { lip: 1, depth: 0.7, shadow: 0.8 } },
      { c: '#fbf3df', f: (g) => { for (const [x, y, r] of D2.slice(0, 2)) disc(g, x - r * 0.2, y + r * 0.26, r * 0.34); }, o: { depth: 0.4, shadow: 0.4, lip: 0.5 } },
      { c: rgba(sh(C.sandShade, -0.1), 0.75), print: true, f: (g) => { g.lineWidth = 0.075; for (const [x, y, r] of D2.slice(0, 3)) { g.beginPath(); g.arc(x + 0.04, y - 0.02, r * 0.42, -2.3, 0.2); g.stroke(); } } },
    ], { speck: 0.06, shade: 0.16 }); };
  lifeCard('smoke_1', smoke([[0, 0.5, 0.5], [-0.42, 0.34, 0.34], [0.4, 0.36, 0.36]]), { px: 30, edge: 0.04 });
  lifeCard('smoke_2', smoke([[0.1, 0.85, 0.62], [-0.55, 0.6, 0.5], [0.66, 0.55, 0.45], [0, 0.42, 0.5]]), { px: 44, edge: 0.045 });
  lifeCard('smoke_3', smoke([[-0.15, 1.0, 0.7], [0.62, 0.92, 0.58], [-0.82, 0.62, 0.55], [1.02, 0.5, 0.46], [0.1, 0.45, 0.6], [-0.45, 0.4, 0.45]]), { px: 60 });
  // the fish: an arced side view, sun yellow with coral fins
  { const a = [-1.0, 0.9], c = [0.05, 2.75], b = [1.15, 1.15], bo = { root: 0.4, tip: 0.42, peak: 0.62, pw: 0.8 };
    const fins = (g) => { leaf(g, -0.92, 1.05, 0.85, PI + 0.5, 0.5); leaf(g, -0.92, 1.05, 0.85, PI + 1.55, 0.5); poly(g, [[-0.42, 2.1], [-0.12, 2.78], [0.55, 2.12]]); poly(g, [[0.12, 1.6], [0.2, 1.08], [0.62, 1.52]]); };
    lifeCard('fish_a', collage('fish', 3.6, 3.2, [
      { c: C.coralDark, f: (g) => { fins(g); blade(g, a, c, b, 0.86, bo); } },
      { c: C.coral, f: (g) => { leaf(g, -0.9, 1.05, 0.7, PI + 0.5, 0.42); leaf(g, -0.9, 1.05, 0.7, PI + 1.55, 0.42); poly(g, [[-0.3, 2.1], [-0.1, 2.6], [0.4, 2.12]]); }, o: { lip: 0.8, depth: 0.6 } },
      { c: C.yellow, f: (g) => blade(g, a, c, b, 0.8, bo), o: { lip: 1.1, shadow: 1.2 } },
      { c: C.cream, f: (g) => blade(g, [-0.72, 1.12], [0.1, 2.3], [1.02, 1.12], 0.32, { root: 0.4, tip: 0.4, peak: 0.6 }), o: { depth: 0.5, lip: 0.5, shadow: 0.4 } },
      { c: C.coral, print: true, f: (g) => { for (const t of [0.3, 0.44, 0.58]) { const p = q2(a, c, b, t), d = q2d(a, c, b, t), dl = Math.hypot(...d), nx = -d[1] / dl, ny = d[0] / dl; stroke(g, [[p[0] + nx * 0.3, p[1] + ny * 0.3], [p[0] + nx * 0.02, p[1] + ny * 0.02]], 0.13); } } },
      { c: C.cream, print: true, f: (g) => disc(g, 0.9, 1.6, 0.14) }, { c: C.ink, print: true, f: (g) => disc(g, 0.92, 1.59, 0.08) },
    ], { speck: 0.08, shade: 0.2 }), { px: 50, mode: 'stand', edge: 0.045 }); }
  // the splash: a crown of water tongues with drops at the tips, a foam row at the foot
  { const T = [[-1.05, 0.85], [-0.55, 1.3], [0, 1.65], [0.52, 1.25], [1.05, 0.9]];
    const tongues = (g, kh, w, drop) => { for (const [x, h] of T) { const tip = [x * 1.45, h * kh]; blade(g, [x, 0.1], [x * 1.1, h * kh * 0.55], tip, w, { root: 0.85, tip: 0.4, peak: 0.25 }); if (drop) disc(g, tip[0], tip[1], drop); } };
    lifeCard('splash', collage('splash', 4.2, 2.4, [
      { c: '#7cc4c6', f: (g) => { tongues(g, 1, 0.56, 0.2); for (let i = 0; i < 8; i++) disc(g, -1.3 + i * 0.37, 0.12, 0.27); rrect(g, -1.35, 0, 2.7, 0.16); } },
      { c: C.seaLight, f: (g) => tongues(g, 0.9, 0.38, 0), o: { lip: 0.8, depth: 0.6 } },
      { c: C.foam, f: (g) => { for (const [x, h] of T) disc(g, x * 1.45, h, 0.13); }, o: { depth: 0.5, lip: 0.6, shadow: 0.6 } },
      { c: C.foam, f: (g) => { for (let i = 0; i < 8; i++) disc(g, -1.3 + i * 0.37, 0.14, 0.25); }, o: { lip: 0.8, shadow: 1.1 } },
      { c: rgba(C.foam, 0.92), f: (g) => { for (let i = 0; i < 7; i++) disc(g, -1.1 + i * 0.37, 0.03, 0.19); }, o: { depth: 0.6, shadow: 1.1 } },
    ], { speck: 0.06, shade: 0.14 }), { px: 60, mode: 'stand', base: true }); }
  // the turtle, from above (lies flat on the page, head to the right and a little up the frame)
  { const y0 = 1.6, limbs = (g, k = 1) => { for (const s of [-1, 1]) { blade(g, [0.42, y0 + s * 0.4], [1.0, y0 + s * 1.0], [0.3, y0 + s * 1.3], 0.46 * k, { root: 0.6, tip: 0.5, peak: 0.5 }); blade(g, [-0.55, y0 + s * 0.4], [-0.95, y0 + s * 0.7], [-1.2, y0 + s * 0.85], 0.34 * k, { root: 0.7, tip: 0.55, peak: 0.4 }); }
      disc(g, 1.1, y0, 0.32 * k); rrect(g, 0.6, y0 - 0.2 * k, 0.5, 0.4 * k); poly(g, [[-0.8, y0 + 0.14], [-1.25, y0], [-0.8, y0 - 0.14]]); };
    lifeCard('turtle', collage('turtle', 3.4, 3.4, [
      { c: sh(C.grass, -0.3), f: (g) => { limbs(g); ell(g, 0, y0, 0.92, 0.74); } },
      { c: '#9cc06a', f: (g) => limbs(g, 0.72), o: { lip: 0.8, depth: 0.6 } },
      { c: C.frondDark, f: (g) => ell(g, 0, y0, 0.88, 0.7), o: { lip: 1, shadow: 1.2 } },
      { c: C.frond, f: (g) => ell(g, -0.02, y0 + 0.02, 0.68, 0.52), o: { lip: 0.8, depth: 0.6 } },
      { c: C.lime, f: (g) => { disc(g, 0, y0, 0.2); for (let q = 0; q < 6; q++) { const t = q / 6 * 6.283 + 0.5; ell(g, Math.cos(t) * 0.43, y0 + Math.sin(t) * 0.33, 0.14, 0.12); } }, o: { depth: 0.4, shadow: 0.5, lip: 0.5 } },
      { c: C.ink, print: true, f: (g) => { disc(g, 1.2, y0 + 0.14, 0.055); disc(g, 1.2, y0 - 0.14, 0.055); } },
    ], { speck: 0.06, shade: 0.18 }), { px: 60, mode: 'flat', yaw: 0.35, edge: 0.045 }); }
}
// the crab with its claws raised: a second print on the crab's own fold line (same hinge, scale and sheet tone)
function crabUp() {
  const legs = [[-0.78, 0.5, -1.12, 0.12], [-0.6, 0.36, -0.84, 0.04], [0.78, 0.5, 1.12, 0.12], [0.6, 0.36, 0.84, 0.04]], cy = 1.62, cx = 1.08;
  return collage('crab', 3.2, 2.4, [
    { c: C.coralDark, f: (g) => { for (const [x0, y0, x1, y1] of legs) P2.fillLimb(g, x0, y0, (x0 + x1) / 2 + Math.sign(x0) * 0.16, y0 + 0.12, x1, y1, 0.24, 0.2); rrect(g, -0.62, 0, 1.24, 0.3, 0.1); } },
    { c: C.coralDark, f: (g) => { P2.fillLimb(g, -0.66, 0.72, -1.2, 0.95, -1.12, 1.45, 0.26, 0.24); P2.fillLimb(g, 0.66, 0.72, 1.2, 0.95, 1.12, 1.45, 0.26, 0.24); } },
    { c: '#e9765a', f: (g) => { for (const s of [-1, 1]) { const a0 = s > 0 ? 1.6 : 2.52; g.beginPath(); g.arc(s * cx, cy, 0.34, a0, a0 + 5.3); g.lineTo(s * cx, cy); g.closePath(); g.fill(); } }, o: { lip: 1 } },
    { c: C.coral, f: (g) => { g.beginPath(); g.ellipse(0, 0.62, 0.86, 0.52, 0, 0, 7); g.fill(); }, o: { lip: 1.1, shadow: 1.2 } },
    { c: '#f08a6c', f: (g) => { g.beginPath(); g.ellipse(-0.06, 0.74, 0.6, 0.3, 0, 0, 7); g.fill(); }, o: { depth: 0.6, shadow: 0.4 } },
    { c: C.coral, f: (g) => { rrect(g, -0.38, 0.98, 0.15, 0.36, 0.07); rrect(g, 0.23, 0.98, 0.15, 0.36, 0.07); } },
    { c: C.cream, f: (g) => { disc(g, -0.3, 1.4, 0.17); disc(g, 0.3, 1.4, 0.17); }, o: { depth: 0.6 } },
    { c: C.ink, print: true, f: (g) => { disc(g, -0.27, 1.4, 0.08); disc(g, 0.33, 1.4, 0.08); g.lineWidth = 0.05; g.beginPath(); g.arc(0, 0.62, 0.3, PI * 1.15, PI * 1.85); g.stroke(); } },
    { c: rgba(C.cream, 0.8), print: true, f: (g) => { for (const [x, y] of [[-0.42, 0.8], [0.1, 0.9], [0.44, 0.72], [-0.12, 0.66]]) disc(g, x, y, 0.05); } },
  ], { speck: 0.1 });
}
if (Q.has('life') || Q.get('job') === 'life') {
  buildLife();
  if (Q.has('life')) { for (const p of PIECES) p.handle.group.visible = false; for (const l of LIFE) l.g.visible = l.name === Q.get('life'); }
}
async function lifeJob() {
  const o = lens.o, ao0 = o.ao, el0 = o.edgeLine, flat = (on) => { o.ao = on ? 0 : ao0; o.edgeLine = on ? 0 : el0; lens.apply(); };
  const bw = async (name) => { flat(true); backdrop('black'); draw(); await save(`raw/life/B_${name}.png`); backdrop('white'); draw(); await save(`raw/life/W_${name}.png`); backdrop(null); flat(false); };
  const cam = H.camera, proj = (v) => { const q = v.clone().project(cam); return [+((q.x * 0.5 + 0.5) * pc.frame.w).toFixed(1), +((1 - (q.y * 0.5 + 0.5)) * pc.frame.h).toFixed(1)]; };
  const P3 = (x, y, z) => proj(new THREE.Vector3(x, y, z));
  // anchors in the frame: the campfire's flame tip, the lamp room, and a grid of ground points to pick spots from
  const fire = PIECES.find((p) => p.name === 'campfire'), fm = meshes(fire)[0], tower = PIECES.find((p) => p.name === 'lighthouse');
  const lampBox = new THREE.Box3(); for (const m of meshes(tower)) { const b = new THREE.Box3().setFromObject(m); if (b.min.y > 5.3) lampBox.union(b); }
  const meta = { frame: [pc.frame.w, pc.frame.h], flameTip: proj(fm.localToWorld(new THREE.Vector3(0.16, 2.45, 0))), fireBase: proj(fm.localToWorld(new THREE.Vector3(0, 0, 0))),
    lampCentre: P3((lampBox.min.x + lampBox.max.x) / 2, lampBox.min.y + 0.575, (lampBox.min.z + lampBox.max.z) / 2), lampBox: [lampBox.min.toArray(), lampBox.max.toArray()], grid: [], cards: {} };
  for (let x = -18; x <= 18; x += 1) for (let z = -9; z <= 10; z += 1) meta.grid.push([x, z, ...P3(x, 0, z)]);
  for (const l of LIFE) { const w = new THREE.Vector3(); l.g.getWorldPosition(w); meta.cards[l.name] = proj(w); }
  for (const p of PIECES) p.handle.group.visible = false;
  draw(); await save('raw/life/G0.png');
  flat(true); backdrop('black'); draw(); await save('raw/life/B0.png'); backdrop('white'); draw(); await save('raw/life/W0.png'); backdrop(null); flat(false);
  for (const l of LIFE) { l.g.visible = true; draw(); await save(`raw/life/C_${l.name}.png`); await bw(l.name); l.g.visible = false; }
  // crab_b: as ?job=export does piece 04 (pieces 01-03 cast and are not drawn), with the second print in the crab's place
  const cr = PIECES[3], m0 = meshes(cr)[0], pp = crabUp(), sc = m0.scale.x;
  const mB = makeCard(pp[0], { paint: pp[1], paper: H.paper, seed: 4, thickness: 0.08, edgeWidth: EDGE / sc, pxPerUnit: 40 / sc, effects: 1 });
  mB.position.copy(m0.position); mB.quaternion.copy(m0.quaternion); mB.scale.copy(m0.scale); [].concat(mB.material).forEach((mat, i) => mat.color.copy([].concat(m0.material)[i].color));
  m0.parent.add(mB); m0.visible = false;
  PIECES.forEach((q, j) => { q.handle.group.visible = j <= 3; ghost(q, true); });
  draw(); await save('raw/life/S_crab_b.png'); ghost(cr, false); draw(); await save('raw/life/C_crab_b.png');
  only('04'); await bw('crab_b');
  await post('/save?name=raw/life/meta.json', JSON.stringify(meta));
}

async function job(kind) {
  log(`build ${pc.buildMs} ms, ${PIECES.length} pieces, frame ${pc.frame.w}x${pc.frame.h}, gl: ${H.renderer.getContext().getParameter(H.renderer.getContext().VERSION)}`);
  try { const gl = H.renderer.getContext(), ext = gl.getExtension('WEBGL_debug_renderer_info'); if (ext) log('gpu: ' + gl.getParameter(ext.UNMASKED_RENDERER_WEBGL)); } catch (e) { /* no info */ }
  settle();
  if (kind === 'one') { await save(Q.get('name') || 'shots/one.png'); }
  if (kind === 'shots') for (const d of (Q.get('days') || '1,4,8,14,21,30').split(',').map(Number)) { setDay(d); draw(); await save(`${Q.get('dir') || 'raw'}/day${two(d)}.png`); }
  if (kind === 'looks') {    // close review frames: looks=x,z,dist;x,z,dist
    const list = (Q.get('looks') || '0,0,16').split(';').map((s) => s.split(',').map(Number));
    for (let i = 0; i < list.length; i++) { const [x, z, dist] = list[i]; pc.look(x, z, dist || 16); pc.step(1 / 60); await save(`raw/look${i + 1}.png`); }
  }
  if (kind === 'export') {
    const cam = H.camera, fw = new THREE.Vector3(); cam.getWorldDirection(fw);
    const meta = PIECES.map((p) => { const w = new THREE.Vector3(); p.handle.group.getWorldPosition(w); const v = w.clone().project(cam);
      return { id: p.id, name: p.name, day: p.day, kind: p.kind, sway: p.sway, hx: +((v.x * 0.5 + 0.5) * pc.frame.w).toFixed(2), hy: +((1 - (v.y * 0.5 + 0.5)) * pc.frame.h).toFixed(2), dist: +w.clone().sub(cam.position).dot(fw).toFixed(3), wx: +w.x.toFixed(2), wz: +w.z.toFixed(2) }; });
    await post('/save?name=raw/meta.json', JSON.stringify({ w: pc.frame.w, h: pc.frame.h, pieces: meta }, null, 1));
    for (const d of [1, 4, 8, 14, 21, 30]) { setDay(d); draw(); await save(`raw/day${two(d)}.png`); }
    for (const p of PIECES) p.handle.group.visible = false;
    draw(); await save('raw/G0.png');
    const o = lens.o, ao0 = o.ao, el0 = o.edgeLine;
    const flat = (on) => { o.ao = on ? 0 : ao0; o.edgeLine = on ? 0 : el0; lens.apply(); };
    flat(true); backdrop('black'); draw(); await save('raw/B0.png'); backdrop('white'); draw(); await save('raw/W0.png'); backdrop(null); flat(false);
    for (let k = 0; k < PIECES.length; k++) {
      const p = PIECES[k];
      PIECES.forEach((q, j) => { q.handle.group.visible = j <= k; ghost(q, true); });          // pieces 1..k cast, none is drawn
      draw(); await save(`raw/S_${p.id}.png`);
      ghost(p, false); draw(); await save(`raw/C_${p.id}.png`);                                 // + piece k itself
      only(p.id); flat(true); backdrop('black'); draw(); await save(`raw/B_${p.id}.png`); backdrop('white'); draw(); await save(`raw/W_${p.id}.png`); backdrop(null); flat(false);
      if (k % 5 === 4) log(`export ${k + 1}/${PIECES.length}`);
    }
    PIECES.forEach((q) => { ghost(q, false); q.handle.group.visible = true; });
  }
  if (kind === 'life') await lifeJob();
  await post('/done', '');
}
if (Q.has('job')) job(Q.get('job')); else if (Q.has('settle')) settle();
