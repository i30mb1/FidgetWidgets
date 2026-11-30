// coin-styles/paper / scene.js: "Монетка с характером" (a coin with a temper) as a papercraft still, the art trial of a
// 2x2 home-screen widget. Built with the papercraft skill's harness (harness.js, as is) and kit (lib/).
//
// PAPER SPEC
// BRIEF     a paper coin on a paper table, square widget (780x780 stills, shown ~260-520 px, ~40 px rounded corners);
//           faces «ДА» and «НЕТ», each with a temper; four states: ДА up, mid-flip, НЕТ up, standing on its edge.
//           The phone redraws it as flat sprites (background, shadow, face ДА, face НЕТ, rim): chunky, few, big.
// SUBJECT   one fat coin cut from a stack of card: ДА = a beaming sun (scalloped yellow disc on a green band),
//           НЕТ = a grumpy stop sign (coral octagon on a navy band). The stack's stripes show on the rim.
// STOCK     cardstock everywhere, quiet fibre.
// PALETTE   table #6fbdc6 / #55a5b6 (paper turquoise), mat sand #f2d596 / #dba95f, pale ring #c2ecdc,
//           ДА: green #5d9a62 / #3f7a56 + sun #f0be4e / #f8d877, НЕТ: navy #34607c / #284a63 + coral #dc5a42 / #e9795f,
//           cream #f7ecd2 (never white), ink #3b2a22 (never black), pink #ee9a94, shadow leak: warm rosewood #87607a.
// LIGHT     warm key #ffe3c0 from the left and a little behind (-0.62, 1.0, -0.22): the flat coin's print is lit from the
//           upper left and its shadow falls right and toward the camera, where it is seen; frontal fill ~0.2.
// LENS      fov 19, 58 deg down (the hero lies flat: steeper than a standing world, so the faces stay readable; the
//           resting face is the circle squashed to ~0.85), sharp band 0.6 of the frame by screen height only, so the
//           background is the same pixels in all four states; the corners blur.
// GROUND    a turquoise table sheet with printed pale question marks and dots; a torn sand mat with a stitched ring.
// LAYOUT    coin in the middle; small standing cards in the upper corners (a "?" signpost, a clover bush, a die);
//           the lower ~110 px of the 780 frame stay calm (plain table): the widget draws its score text there.
// MOTION    none here (stills). The phone: translate / rotate / scale the face on one axis + the rim strip.
// BANNED    gloss, white, black, grey shadows, thin lines, sticker halos, a horizon.
//
// URL: ?state=idle|flip|net|edge, ?job=shots (render the four at 1560x1560 into raw/ through tools/run.py), ?diag=key,
//      ?job=export (raw/x/ for tools/export.py: the phone's sprites, see exportJob)
import * as THREE from 'three';
import * as P2 from 'papercraft/lib/paperkit-2d.js';
import { makeCard } from 'papercraft/lib/paperkit-3d.js';
import { createHarness } from './harness.js';

const Q = new URLSearchParams(location.search);
const post = (path, body) => fetch(path, { method: 'POST', body });
const log = (...a) => { console.log(...a); if (Q.has('job')) post('/log', a.map((v) => (typeof v === 'string' ? v : JSON.stringify(v))).join(' ')); };
addEventListener('error', (e) => { if (Q.has('job')) post('/log', 'ERROR ' + e.message + ' @' + (e.filename || '').split('/').pop() + ':' + e.lineno).then(() => post('/done', '')); });
addEventListener('unhandledrejection', (e) => { if (Q.has('job')) post('/log', 'REJECTION ' + (e.reason && (e.reason.stack || e.reason.message) || e.reason)).then(() => post('/done', '')); });

// ---- 1. palette ---------------------------------------------------------------------------------------------------
const C = {
  table: '#6fbdc6', tableDeep: '#55a5b6', tableLight: '#93d2d0', ring: '#c2ecdc',
  sand: '#f2d596', sandLight: '#f9e6b4', sandShade: '#dba95f',
  green: '#5d9a62', greenDark: '#3f7a56', greenLight: '#9cc06a', sun: '#f0be4e', sunLight: '#f8d877', sunDark: '#dc9f38',
  navy: '#34607c', navyDark: '#284a63', coral: '#dc5a42', coralLight: '#e9795f', coralDark: '#b8432f',
  cream: '#f7ecd2', ink: '#45312a', pink: '#ee9a94', kraft: '#c9a06a', wood: '#bb8452', woodDark: '#8a5a38', leak: '#87607a',
};
const sh = P2.shade, rgba = P2.rgba, D = P2.draw2, PI = Math.PI;
const FONT = '"Segoe UI Black", "Arial Black", Impact, sans-serif';
const LIT = [-0.8, 0.5];        // toward the key, in a print lying on the table (x right, y away from the camera)

// ---- 2. the harness: camera, light, lens --------------------------------------------------------------------------
const H = createHarness({
  ground: C.table, stock: '#f8f2e6', size: [1560, 1560], bounds: { x0: -13, x1: 13, z0: -14, z1: 12 },
  view: { pitch: 58, dist: 33.5, fov: 19, target: [0, 0.9, 0.85] }, focus: [0, 0.4, 0],
  light: { target: new THREE.Vector3(0, 0, 0), key: '#ffe3c0', keyIntensity: 3.25, keyDir: [-0.62, 1.0, -0.22], fill: '#efe2d2', fillIntensity: 0.62,
    sky: '#f4f1e4', ground: '#9ab7b0', skyIntensity: 0.3, shadowExtent: 13, distance: 80, mapSize: 4096, leak: C.leak, softness: 0.15, maxPenumbra: 0.85 },
  lens: { focusBand: 0.6, ramp: 0.3, maxBlur: 12, depthWeight: 0, greenDesat: 0.08, exposure: 0.88, contrast: 1.14, saturation: 1.0, tint: [1.02, 0.99, 0.98],
    haze: '#9fcdd0', hazeStart: 16, hazeEnd: 50, hazeAmount: 0.12, vignette: 0.04, vignetteColor: '#17333c', aoTint: '#5a3a40', shadowTint: '#3a2a3c', shadowLift: 0.09,
    edgeLineColor: '#b9a79a' },
});

// ---- 3. the printed page: a turquoise table, a torn sand mat ------------------------------------------------------
const circle = (r, n = 96, cx = 0, cy = 0, a0 = 0) => Array.from({ length: n }, (_, i) => [cx + Math.cos(a0 + i / n * 2 * PI) * r, cy + Math.sin(a0 + i / n * 2 * PI) * r]);
const MAT = 3.9;
const sheet = H.printGround(({ g, ppu, X, Z, rnd, washes, torn }) => {
  washes([C.tableDeep, C.tableDeep, C.tableLight, C.tableLight, '#7fcbbd']);
  // printed question marks, big and few, and fat dots in drifts
  const marks = [[0.9, -6.4, 0.18, 1.7], [-5.4, -1.9, -0.25, 1.3], [5.5, -2.6, 0.22, 1.3], [-8.2, -7.5, 0.2, 2.2], [8.2, 7.4, -0.2, 2.4], [7.6, -8.4, 0.3, 2.3], [-7.2, 8.6, -0.25, 2.5]];
  for (const [x, z, a, s] of marks) { g.save(); g.translate(X(x), Z(z)); g.rotate(a); g.font = `900 ${s * ppu}px ${FONT}`; g.textAlign = 'center'; g.textBaseline = 'middle';
    g.fillStyle = rgba(sh(C.tableDeep, -0.12), 0.5); g.fillText('?', 0.06 * ppu, 0.07 * ppu); g.fillStyle = rgba(C.ring, 0.9); g.fillText('?', 0, 0); g.restore(); }
  for (let k = 0; k < 150; k++) { const x = -13 + rnd() * 26, z = -14 + rnd() * 26; if (Math.hypot(x, z) < MAT + 1 || z > 4.7) continue;     // the lower strip of the frame stays calm (score text goes there)
    g.fillStyle = rnd() < 0.6 ? rgba(C.ring, 0.75) : rgba(sh(C.tableDeep, -0.18), 0.45); const r = (0.07 + rnd() * 0.09) * ppu; g.beginPath(); g.arc(X(x), Z(z), r, 0, 7); g.fill(); }
  // the mat: a pale torn ring, then the sand sheet, a stitched ring, grit
  const wob = (r, s) => circle(1, 40).map(([x, z], i) => { const k = r * (1 + 0.022 * Math.sin(i * 0.9 + s) + 0.016 * Math.sin(i * 2.3 + s * 2)); return [x * k, z * k]; });
  torn(wob(MAT + 0.55, 1), rgba(C.ring, 0.95), rgba('#f2fbf6', 0.7));
  torn(wob(MAT, 4), C.sand, rgba(C.sandLight, 0.9));
  g.save(); g.beginPath(); g.arc(X(0), Z(0), (MAT - 0.1) * ppu, 0, 7); g.clip();
  for (let k = 0; k < 30; k++) { const x = -MAT + rnd() * 2 * MAT, z = -MAT + rnd() * 2 * MAT, r = (0.8 + rnd() * 1.6) * ppu, col = k % 2 ? C.sandLight : C.sandShade;
    const gr = g.createRadialGradient(X(x), Z(z), 0, X(x), Z(z), r); gr.addColorStop(0, rgba(col, 0.34)); gr.addColorStop(0.75, rgba(col, 0.22)); gr.addColorStop(1, rgba(col, 0));
    g.fillStyle = gr; g.fillRect(X(x) - r, Z(z) - r, 2 * r, 2 * r); }
  for (let k = 0; k < 420; k++) { const a = rnd() * 7, d = Math.sqrt(rnd()) * (MAT - 0.2), x = Math.cos(a) * d, z = Math.sin(a) * d;
    g.fillStyle = rnd() < 0.55 ? rgba(sh(C.sandShade, -0.25), 0.5) : rgba('#fff6e2', 0.6); const r = (0.025 + rnd() * 0.035) * ppu;
    g.beginPath(); g.ellipse(X(x), Z(z), r * 1.3, r, rnd() * 3, 0, 7); g.fill(); }
  g.restore();
  // the stitched ring: fat dashes, a dark one with a pale lip
  const RS = MAT - 0.55, n = 26;
  for (let i = 0; i < n; i++) { const a0 = i / n * 2 * PI, a1 = a0 + 2 * PI / n * 0.52;
    for (const [col, off, lw] of [[rgba('#fffaf0', 0.8), 0.045, 0.15], [rgba(sh(C.sandShade, -0.28), 0.85), 0, 0.15]]) {
      g.strokeStyle = col; g.lineWidth = lw * ppu; g.lineCap = 'round'; g.beginPath(); g.arc(X(off), Z(off), RS * ppu, a0, a1); g.stroke(); } }
}, { ppu: 44 });

// ---- 4. the coin ---------------------------------------------------------------------------------------------------
const R = 3.0;
/** Draw a string centred on (cx, cy) by its cap height (shape units, y up) into a layer / print context. */
function label(g, str, cx, cy, cap, { track = 0, fat = 0.05 } = {}) {
  g.save(); g.translate(cx, cy); g.scale(0.01, -0.01);
  g.font = `900 100px ${FONT}`; const m0 = g.measureText('Н'), size = cap * 100 / m0.actualBoundingBoxAscent * 100;
  g.font = `900 ${size}px ${FONT}`; try { g.letterSpacing = `${track * 100}px`; } catch (e) { /* older canvas */ }
  g.textAlign = 'left'; g.textBaseline = 'alphabetic';
  const m = g.measureText(str), x = -(m.actualBoundingBoxRight + m.actualBoundingBoxLeft - track * 100) / 2 + m.actualBoundingBoxLeft, y = cap * 100 / 2;
  g.lineJoin = 'round'; g.lineWidth = fat * 100; g.fillText(str, x, y); if (fat) g.strokeText(str, x, y);
  g.restore();
}
const stroke = (g, w, fn) => { g.lineWidth = w; g.lineCap = 'round'; g.lineJoin = 'round'; g.beginPath(); fn(g); g.stroke(); };
const dot = (g, x, y, r) => { g.beginPath(); g.arc(x, y, r, 0, 7); g.fill(); };
const speckle = (P, r0, dark, pale, n = 260) => P.draw((g) => { for (let k = 0; k < n; k++) { const a = P.r() * 7, d = Math.sqrt(P.r()) * r0;
  g.fillStyle = P.r() < 0.55 ? rgba(dark, 0.3) : rgba(pale, 0.5); dot(g, Math.cos(a) * d, Math.sin(a) * d, 0.012 + P.r() * 0.02); } });

// outlines
const bandPts = (seed) => P2.roughen(circle(R, 120), P2.rng(seed), { amp: 0.012, keepBase: false });
const SUN_N = 14, sunPts = Array.from({ length: 420 }, (_, i) => { const a = i / 420 * 2 * PI, r = 2.16 + 0.27 * Math.pow(Math.abs(Math.sin(a * SUN_N / 2)), 0.8); return [Math.cos(a + PI / 2) * r, Math.sin(a + PI / 2) * r]; });
const octPts = (ap, rad = 0.34) => { const out = [], v = Array.from({ length: 8 }, (_, i) => { const a = PI / 8 + i * PI / 4, r = ap / Math.cos(PI / 8); return [Math.cos(a) * r, Math.sin(a) * r]; });
  for (let i = 0; i < 8; i++) { const p = v[i], a = v[(i + 7) % 8], b = v[(i + 1) % 8], la = Math.hypot(a[0] - p[0], a[1] - p[1]), lb = Math.hypot(b[0] - p[0], b[1] - p[1]);
    const A = [p[0] + (a[0] - p[0]) * rad / la, p[1] + (a[1] - p[1]) * rad / la], B = [p[0] + (b[0] - p[0]) * rad / lb, p[1] + (b[1] - p[1]) * rad / lb];
    for (let k = 0; k <= 6; k++) { const t = k / 6, mt = 1 - t; out.push([mt * mt * A[0] + 2 * mt * t * p[0] + t * t * B[0], mt * mt * A[1] + 2 * mt * t * p[1] + t * t * B[1]]); } }
  return out; };

// prints. ДА: the band (green, cream sun-ray dots), the sun panel (a beaming face).
function paintBandDa(P) {
  P.gradient(sh(C.green, 0.08), sh(C.greenDark, 0.02), 0.7); P.felt(0.6); speckle(P, R, C.greenDark, C.greenLight, 300);
  P.layer((g) => { for (let i = 0; i < SUN_N; i++) { const a = PI / 2 + i / SUN_N * 2 * PI; dot(g, Math.cos(a) * 2.68, Math.sin(a) * 2.68, 0.15); } }, C.cream, { light: LIT, depth: 0.8 });
}
function paintSun(P) {
  P.gradient(sh(C.sun, 0.04), sh(C.sunDark, 0.04), 0.7); P.felt(0.6);
  P.layer(P2.roughen(circle(1.93, 90), P2.rng(5), { amp: 0.012, keepBase: false }), C.sunLight, { light: LIT, rim: 0.7 });
  speckle(P, 1.9, C.sunDark, '#fff6d8', 200);
  P.layer((g) => { dot(g, -1.36, -0.72, 0.27); dot(g, 1.36, -0.72, 0.27); }, C.pink, { light: LIT, depth: 0.7 });                  // cheeks
  P.layer((g) => { for (const s of [-1, 1]) stroke(g, 0.19, (q) => q.arc(s * 0.78, 0.98, 0.32, 0.12 * PI, 0.88 * PI)); }, C.ink, { light: LIT, depth: 0.7 });   // happy eyes
  P.layer((g) => stroke(g, 0.19, (q) => q.arc(0, -0.72, 0.62, 1.16 * PI, 1.84 * PI)), C.ink, { light: LIT, depth: 0.7 });                                   // smile
  P.layer((g) => label(g, 'ДА', 0, -0.02, 1.02, { track: 0.06 }), C.ink, { light: LIT, depth: 0.55, shadow: 0.7, lip: 0.6 });
}
// НЕТ: the band (navy, cream studs), the stop-sign panel (a grumpy face).
function paintBandNet(P) {
  P.gradient(sh(C.navy, 0.08), sh(C.navyDark, 0.02), 0.7); P.felt(0.6); speckle(P, R, C.navyDark, '#7fa6bd', 300);
  P.layer((g) => { for (let i = 0; i < 8; i++) { const a = PI / 8 + i * PI / 4; dot(g, Math.cos(a) * 2.7, Math.sin(a) * 2.7, 0.14); } }, C.cream, { light: LIT, depth: 0.8 });
}
function paintStop(P) {
  P.gradient(sh(C.coral, 0.03), sh(C.coralDark, 0.06), 0.7); P.felt(0.6);
  P.layer(P2.roughen(octPts(1.93, 0.3), P2.rng(8), { amp: 0.01, keepBase: false }), C.coralLight, { light: LIT, rim: 0.7 });
  speckle(P, 1.9, C.coralDark, '#f6a48c', 140);
  P.layer((g) => { for (const s of [-1, 1]) dot(g, s * 0.74, 0.86, 0.2); }, C.navyDark, { light: LIT, depth: 0.6 });                  // eyes
  P.layer((g) => { for (const s of [-1, 1]) stroke(g, 0.24, (q) => { q.moveTo(s * 1.22, 1.38); q.lineTo(s * 0.36, 1.02); }); }, C.navyDark, { light: LIT, depth: 0.8 });   // brows
  P.layer((g) => stroke(g, 0.19, (q) => q.arc(0, -1.62, 0.6, 0.2 * PI, 0.8 * PI)), C.navyDark, { light: LIT, depth: 0.7 });           // frown
  P.layer((g) => label(g, 'НЕТ', 0, -0.06, 0.94, { track: 0.05 }), C.cream, { light: LIT, depth: 0.6, shadow: 1.1 });
}
const flatFill = (c, r0) => (P) => { P.fill(c); P.felt(0.5); speckle(P, r0, sh(c, -0.3), sh(c, 0.3), 120); };

const coin = new THREE.Group();
let seedN = 500;
function disc(pts, paint, { t, z, side = null, back = false, edge = 0.07 }) {
  const m = makeCard(pts, { paint, paper: H.paper, seed: seedN++, thickness: t, edgeWidth: edge, pxPerUnit: 64, effects: 1, contact: { amount: 0 }, folds: [], back: false, rimLight: LIT, tone: 0.02 });
  if (side) m.material[1].color.set(side);
  const g = new THREE.Group(); g.add(m); m.position.z = z; if (back) g.rotation.x = PI;   // the back is authored turned about the coin's horizontal axis: it reads upright after half a turn
  coin.add(g); return m;
}
// the stack, top (ДА) to bottom (НЕТ); TH = the coin's whole thickness
disc(sunPts, paintSun, { t: 0.08, z: 0.36 });
disc(bandPts(1), paintBandDa, { t: 0.11, z: 0.265, side: sh(C.green, -0.1) });
disc(circle(R - 0.07, 96), flatFill(C.cream, R), { t: 0.1, z: 0.16, side: C.cream, edge: 0 });
disc(bandPts(2), flatFill(C.sun, R), { t: 0.22, z: 0, side: C.sun, edge: 0 });
disc(circle(R - 0.07, 96), flatFill(C.cream, R), { t: 0.1, z: -0.16, side: C.cream, edge: 0 });
disc(bandPts(3), paintBandNet, { t: 0.11, z: 0.265, side: sh(C.navy, 0.22), back: true });
disc(octPts(2.36), paintStop, { t: 0.08, z: 0.36, back: true });
const TH = 0.8;

const flat = new THREE.Group(); flat.rotation.x = -PI / 2; flat.add(coin);
const pose = new THREE.Group(); pose.add(flat); H.scene.add(pose);
const AX = { x: new THREE.Vector3(1, 0, 0), y: new THREE.Vector3(0, 1, 0), z: new THREE.Vector3(0, 0, 1) };
const rot = (...steps) => { const q = new THREE.Quaternion(); for (const [ax, deg] of steps) q.multiply(new THREE.Quaternion().setFromAxisAngle(AX[ax], deg * PI / 180)); return q; };
const REST = [0, TH / 2, 0.1], YAW = 4;
/** The coin turned by deg about the horizontal screen axis through its centre (the far edge rises first); 0 = ДА up, 180 = НЕТ up. */
const turn = (deg) => { pose.position.set(...REST); pose.quaternion.copy(rot(['x', deg], ['y', YAW])); };
const STATES = {
  idle: () => turn(0),
  net: () => turn(180),
  flip: () => { pose.position.set(-0.3, 3.9, 0.2); pose.quaternion.copy(rot(['z', -13], ['x', -33], ['y', 10])); },
  edge: () => { pose.position.set(0.2, R - 0.02, 0.3); pose.quaternion.copy(rot(['y', -44], ['z', 5], ['x', 90], ['y', 32])); },
};
// the easter egg's sunglasses: one cut card lying on the ДА face over the eyes (hidden in the stills)
const glassesPP = P2.drawnPiece((g, ink) => {
  g.fillStyle = ink(C.ink); D.rect(g, -1.5, 0, 1.36, 0.92, 0.36); D.rect(g, 0.14, 0, 1.36, 0.92, 0.36); D.rect(g, -0.3, 0.52, 0.6, 0.24, 0.1);
  g.fillStyle = ink(C.navyDark); D.rect(g, -1.38, 0.12, 1.12, 0.68, 0.26); g.fillStyle = ink(C.navyDark); D.rect(g, 0.26, 0.12, 1.12, 0.68, 0.26);
  g.fillStyle = ink('#7fa6bd'); D.poly(g, [[-1.12, 0.22], [-0.9, 0.22], [-0.62, 0.7], [-0.84, 0.7]]); g.fillStyle = ink('#7fa6bd'); D.poly(g, [[0.52, 0.22], [0.74, 0.22], [1.02, 0.7], [0.8, 0.7]]);
}, { w: 3.2, h: 1.0, res: 110 });
const glasses = makeCard(glassesPP[0], { paint: glassesPP[1], paper: H.paper, seed: 590, thickness: 0.07, edgeWidth: 0.06, pxPerUnit: 64, effects: 1, contact: { amount: 0 }, folds: [], back: false, rimLight: LIT });
glasses.position.set(0, 0.98 - 0.46, 0.45); glasses.visible = false; coin.add(glasses);


// ---- 5. the corners: small standing cards (blurred by the lens; one background sprite on the phone) ---------------
const EDGE = 0.07;
const put = (pp, x, z, o = {}) => H.popup(pp[0], pp[1], { x, z, effects: 1, edge: EDGE, res: 1.6, ...o });
const clover = (g, x, y, s, a) => { for (let k = 0; k < 4; k++) { const t = a + k * PI / 2; g.beginPath(); g.ellipse(x + Math.cos(t) * s * 0.52, y + Math.sin(t) * s * 0.52, s * 0.56, s * 0.44, t, 0, 7); g.fill(); } };
const signpost = () => P2.drawnPiece((g, ink) => {
  g.fillStyle = ink(C.wood); D.rect(g, -0.2, 0, 0.4, 1.5, 0.08);
  g.fillStyle = ink(C.cream); D.rect(g, -0.95, 1.05, 1.9, 1.75, 0.42);
  g.fillStyle = ink(C.coral, 'print'); g.save(); g.translate(0, 1.92); g.scale(0.01, -0.01); g.font = `900 150px ${FONT}`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText('?', 0, 6); g.restore();
  g.fillStyle = ink(C.green); D.ell(g, -0.42, 0.14, 0.4, 0.2); g.fillStyle = ink(C.greenLight); D.ell(g, 0.4, 0.12, 0.34, 0.17);
}, { w: 2.3, h: 3.0, res: 90 });
const bush = (s0) => P2.drawnPiece((g, ink) => {
  g.fillStyle = ink(C.green); D.ell(g, 0, 0.55, 1.5, 0.95); D.ell(g, -0.9, 0.45, 0.75, 0.6); D.ell(g, 0.95, 0.4, 0.7, 0.55); D.rect(g, -1.55, 0, 3.1, 0.45, 0.1);
  g.fillStyle = ink('#7fb06c'); D.ell(g, 0.05, 0.5, 1.15, 0.72);
  g.fillStyle = ink('#c2d98a'); clover(g, -0.5 + s0, 0.72, 0.36, 0.5); g.fillStyle = ink('#c2d98a'); clover(g, 0.55, 0.5 + s0, 0.3, 0.2);
  g.fillStyle = ink(C.sun); D.ell(g, 0.05, 1.12, 0.14, 0.14); g.fillStyle = ink(C.cream); D.ell(g, -1.05, 0.5, 0.13, 0.13); g.fillStyle = ink(C.pink); D.ell(g, 1.12, 0.62, 0.13, 0.13);
}, { w: 3.3, h: 1.7, res: 90 });
const die = () => P2.drawnPiece((g, ink) => {
  g.fillStyle = ink(C.cream); D.rect(g, -0.85, 0, 1.7, 1.7, 0.36);
  g.fillStyle = ink(C.navy); for (const [x, y] of [[-0.42, 1.27], [0.42, 0.43], [0, 0.85], [-0.42, 0.43], [0.42, 1.27]]) D.ell(g, x, y, 0.17, 0.17);
}, { w: 1.9, h: 1.8, res: 90 });
put(signpost(), -4.55, -5.3, { yaw: 0.12 });
put(bush(0), 4.5, -5.2, { yaw: -0.1 });
put(die(), 5.15, -2.3, { yaw: -0.2, scale: 0.8 });     // nothing stands in the lower strip: the score text is drawn there

H.setHero(H.popup(null, null, { node: new THREE.Group(), height: 0.1, x: 0, z: 0, yaw: 0 }));   // no hero here: an empty handle
H.start();

// ---- 6. states and jobs -------------------------------------------------------------------------------------------
const pc = window.__papercraft, lens = pc.post;
const settle = () => { for (const h of H.hinges) { h.swayAmp = 0; h.reset(1); } pc.step(1 / 60); };
const save = (name) => post('/save?name=' + encodeURIComponent(name), H.renderer.domElement.toDataURL('image/png'));
const show = (s) => { STATES[s](); pose.updateMatrixWorld(true); settle(); };
if (Q.has('job')) { lens.o.grain = 0.006; lens.o.chroma = 0; lens.apply(); }
show(Q.get('state') || 'idle');
async function job() {
  log(`build ${pc.buildMs} ms, frame ${pc.frame.w}x${pc.frame.h}, print x${pc.frame.printScale}`);
  try { const gl = H.renderer.getContext(), ext = gl.getExtension('WEBGL_debug_renderer_info'); if (ext) log('gpu: ' + gl.getParameter(ext.UNMASKED_RENDERER_WEBGL)); } catch (e) { /* no info */ }
  if (Q.get('job') === 'export') return exportJob();
  const list = (Q.get('states') || 'idle,flip,net,edge').split(',');
  for (const s of list) { show(s); await save(`raw/${s}.png`); }
  await post('/done', '');
}
// ?job=export: the raw renders for tools/export.py (raw/x/): the rest frame (C), the ground with the coin's shadow only
// (S) and without the coin (G0); then, with the page and the corner cards hidden and no lens blur, the coin alone over
// flat black and white for difference matting: 24 turn frames, the edge pose, the sunglasses.
async function exportJob() {
  const two = (n) => String(n).padStart(2, '0'), o = lens.o; o.grain = 0; lens.apply();
  const discs = coin.children.filter((c) => c !== glasses);
  const ghost = (on) => coin.traverse((m) => { if (m.isMesh) for (const mat of [].concat(m.material)) { mat.colorWrite = !on; mat.depthWrite = !on; } });
  const shot = async (name) => { pose.updateMatrixWorld(true); settle(); await save(`raw/x/${name}.png`); };
  const px = (v) => { const q = v.clone().project(H.camera); return [+((q.x * 0.5 + 0.5) * 780).toFixed(2), +((1 - (q.y * 0.5 + 0.5)) * 780).toFixed(2)]; };
  STATES.idle(); await shot('C');
  ghost(true); await shot('S'); ghost(false);
  pose.visible = false; await shot('G0');
  o.maxBlur = 0; o.edgeLine = 0; o.hazeAmount = 0; lens.apply();
  const beyond = H.scene.children.find((c) => c.isMesh && c !== sheet && c.geometry.type === 'PlaneGeometry');
  sheet.visible = false; if (beyond) beyond.visible = false; for (const h of H.hinges) h.group.visible = false;
  const bw = async (name) => { for (const c of ['B', 'W']) { H.scene.background = new THREE.Color(c === 'W' ? 0xffffff : 0x000000); await shot(`${c}_${name}`); } };
  await bw('0'); pose.visible = true;
  for (let k = 0; k < 24; k++) { turn(k * 15); await bw('t' + two(k)); }
  const meta = { rest: px(new THREE.Vector3(...REST)) };
  STATES.edge(); pose.updateMatrixWorld(true);
  { // the point of the rim that touches the page: the lowest point of the coin's circle
    let low = null; for (let i = 0; i < 720; i++) { const a = i / 720 * 2 * PI, v = coin.localToWorld(new THREE.Vector3(Math.cos(a) * R, Math.sin(a) * R, 0)); if (!low || v.y < low.y) low = v; }
    meta.edgePivot = px(low); meta.edgeLowY = +low.y.toFixed(3); }
  await bw('edge');
  STATES.idle(); for (const d of discs) d.visible = false; glasses.visible = true; await bw('glasses');
  await post('/save?name=raw/x/meta.json', JSON.stringify(meta));
  await post('/done', '');
}
if (Q.has('job')) job();
