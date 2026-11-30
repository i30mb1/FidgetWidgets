// paper-runner / scene.js: the art of an endless-runner home-screen widget (4x2, 520x260 units, rendered 1560x780),
// built with the papercraft skill's kit (lib/) and harness (harness.js: the idle camera sway is removed in this copy).
//
// PAPER SPEC
// BRIEF     a paper theatre seen exactly from the side: a jumping-jack puppet runs to the right, tap to jump over a
//           rock, a stump, a log, under/over an origami crane. Every piece is exported as a flat sprite and moved by
//           formulas on the phone, so the camera is straight on and (nearly) orthographic: fov 3 deg from 496 units.
// SUBJECT   the puppet: cream head, red cap and scarf, navy jacket, mustard trousers; limbs pinned with brass brads.
// STOCK     cardstock, quiet fibre.
// PALETTE   sky #a9d3e6 -> cream #f7e9cf; far ridges lilac #c9cfe6 and pale terracotta #e2a98f, snow cream #f8eeda;
//           hills sage #b7cf9d / green #8fb983; path cream #efd9a7 on terracotta soil #b96f52; foreground deep green
//           #3f7d5c; hero navy #2f4a7a + red #d8473d + mustard #e3a83c; ink #3b2a2a (never black); brass #d9a441.
// LIGHT     warm key from the upper left and a little toward the lens, so every layer's lit edge is its top-left one.
// LENS      no blur, haze, vignette or falloff: a sprite must look right wherever the phone puts it.
// LAYOUT    the cards lie flat on the board and the lens looks straight down: board x = right, board y = up.
//           1 board unit = 10 widget units = 30 px of the 1560x780 frame; ground line y = 206 units = board y -7.6.
// MOTION    none here: exported in rest pose; the phone swings limbs about the brads and scrolls the strips.
// BANNED    gloss, white, black, grey shadows, thin lines, sticker halos.
//
// URL: ?job=export (everything over black and over white into raw/, for tools/build.py), ?job=view&show=a,b&bg=hex
import * as THREE from 'three';
import * as P2 from 'papercraft/lib/paperkit-2d.js';
import { makeCard } from 'papercraft/lib/paperkit-3d.js';
import { createHarness } from './harness.js';

const Q = new URLSearchParams(location.search);
const post = (path, body) => fetch(path, { method: 'POST', body });
const log = (...a) => { console.log(...a); if (Q.has('job')) post('/log', a.map((v) => (typeof v === 'string' ? v : JSON.stringify(v))).join(' ')); };
addEventListener('error', (e) => { if (Q.has('job')) post('/log', 'ERROR ' + e.message + ' @' + (e.filename || '').split('/').pop() + ':' + e.lineno).then(() => post('/done', '')); });
addEventListener('unhandledrejection', (e) => { if (Q.has('job')) post('/log', 'REJECTION ' + (e.reason && (e.reason.stack || e.reason.message) || e.reason)).then(() => post('/done', '')); });
{ const w0 = console.warn; console.warn = (...a) => { w0(...a); if (Q.has('job')) post('/log', 'warn: ' + a.join(' ')); }; }

// ---- 1. palette ---------------------------------------------------------------------------------------------------
const C = {
  skyTop: '#a3cfe5', skyMid: '#cfe6ea', skyLow: '#f8ead0', sun: '#f9d77e', sunHalo: '#fcefc6', cloud: '#fbf4e6', cloudShade: '#d6dcee',
  ridgeBack: '#c9cfe6', ridgeBackD: '#b3bbdb', ridge: '#e2a98f', ridgeD: '#cf8f76', snow: '#f8eeda',
  sage: '#b7cf9d', sageL: '#cbdcae', sageD: '#9dbd8a', green: '#8fb983', greenD: '#78a673', greenL: '#a8cc93',
  tree: '#5f9f7a', treeL: '#86bf8f', pine: '#4f8f80', pineL: '#6aa893', poplar: '#c3cc7c', poplarL: '#dde3a0', trunk: '#9a6a48',
  house: '#f4e3c3', roof: '#cf7a5c',
  path: '#efd9a7', pathD: '#dcc189', soil: '#b96f52', soilL: '#cf8767', soilD: '#a35c45', stone: '#ecd0a8', stone2: '#dba98a',
  front: '#3b7659', frontL: '#56966a', blade: '#6fa86a', bladeD: '#2f6a50',
  red: '#d8473d', redD: '#b53631', redL: '#ea6a58', cream: '#f7ecd2', ink: '#3b2a2a', pink: '#ee9a94', yellow: '#f3c64e',
  skin: '#f7d6ae', hair: '#7a4a2e', navy: '#2f4a7a', navyL: '#3f5f9a', navyD: '#263c66', must: '#e3a83c', mustD: '#c98e2c', shoe: '#4a342c',
  brass: '#d9a441', brassD: '#96671f',
  rock: '#8794b4', rockL: '#aab6d2', rockD: '#6a7699', moss: '#7fae6a',
  wood: '#b98152', bark: '#96633e', woodTop: '#f0d7a6', ring: '#c99a64', leaf: '#5f9f5a', leafL: '#8cc46e',
  crane: '#3d4585', craneL: '#5b68b4', craneD: '#2a2f62', dust: '#ecdcb8', dustD: '#d6c098',
  leak: '#7a6a9a',
};
const sh = P2.shade, rgba = P2.rgba, D = P2.draw2, PI = Math.PI;
const LIT = [-0.62, 0.78];     // toward the key, in a print (x right, y up)

// ---- 2. the harness: a straight-down long lens over the board ------------------------------------------------------
const FW = 1560, FH = 780, UNIT = 30;                  // px per board unit
const DIST = 13 / Math.tan(1.5 * PI / 180);            // 26 board units tall at fov 3
const H = createHarness({
  ground: '#cfe3ee', stock: '#f8f2e6', size: [FW, FH], bounds: { x0: -40, x1: 40, z0: -24, z1: 24 },
  view: { pitch: 89.995, dist: DIST, fov: 3, target: [0, 0, 0] }, focus: [0, 0, 0],
  light: { target: new THREE.Vector3(0, 0, 0), key: '#ffe6c6', keyIntensity: 3.2, keyDir: [-0.62, 1.0, -0.42], fill: '#f0e6da', fillIntensity: 0.66, fillDir: [0.35, 1.0, 0.5],
    sky: '#f4f1e8', ground: '#b9c0d0', skyIntensity: 0.3, shadowExtent: 32, distance: 80, mapSize: 4096, leak: C.leak, softness: 0.14, maxPenumbra: 0.6 },
  lens: { focusBand: 1, ramp: 1, maxBlur: 0, depthWeight: 0, greenDesat: 0.05, exposure: 0.88, contrast: 1.12, saturation: 1.02, tint: [1.01, 0.995, 0.99],
    hazeAmount: 0, vignette: 0, falloff: 0, falloffTint: 0, edgeLine: 0, grain: 0, chroma: 0, aoTint: '#4a3a5a', shadowTint: '#3a2a4c', shadowLift: 0.06 },
});

// ---- 3. helpers ----------------------------------------------------------------------------------------------------
const ell = (g, x, y, rx, ry = rx, rot = 0) => { g.beginPath(); g.ellipse(x, y, rx, ry, rot, 0, 7); g.fill(); };
/** One ellipse as its own sub-path (a bare g.ellipse joins the previous one with a filled sliver). */
const E = (g, x, y, rx, ry = rx) => { g.moveTo(x + rx, y); g.ellipse(x, y, rx, ry, 0, 0, 7); };
const poly = (g, pts) => { g.beginPath(); pts.forEach(([x, y], i) => (i ? g.lineTo(x, y) : g.moveTo(x, y))); g.closePath(); g.fill(); };
const rrect = (g, x, y, w, h, r = 0) => D.rect(g, x, y, w, h, r);
const line = (g, pts, w) => { g.lineWidth = w; g.lineCap = g.lineJoin = 'round'; g.beginPath(); pts.forEach(([x, y], i) => (i ? g.lineTo(x, y) : g.moveTo(x, y))); g.stroke(); };
const starPath = (g, x, y, R, k = 0.48, n = 5, rot = 0) => { g.beginPath(); for (let i = 0; i < n * 2; i++) { const a = PI / 2 + rot + i * PI / n, r = i % 2 ? R * k : R; g.lineTo(x + Math.cos(a) * r, y + Math.sin(a) * r); } g.closePath(); g.fill(); };
const leaf = P2.fillLeaf, limb = P2.fillLimb;

const board = new THREE.Group(); board.rotation.x = -PI / 2; H.scene.add(board);
const PIECES = {};
let seedN = 1;
/** One exported sprite: build(g) adds its cards to the group and returns its anchors { name: [boardX, boardY] }. */
function piece(name, seed, build) { const g = new THREE.Group(); g.visible = false; board.add(g); seedN = seed; PIECES[name] = { g, anchors: build(g) || {} }; }
/** A card on the board: pp = [outline, paint] in its own units (origin = its base centre), put at (x, y), stacked at z. */
function put(g, pp, x, y, z = 0, o = {}) {
  const t = o.t ?? 0.07;
  const m = makeCard(pp[0], { paint: pp[1], paper: H.paper, seed: seedN++, thickness: t, edgeWidth: o.edge ?? 0.06, pxPerUnit: o.ppu ?? 72, maxPx: 8192, effects: 1,
    contact: { amount: 0 }, folds: o.folds ?? [], back: false, rimLight: LIT, tone: o.tone ?? 0.015 });
  m.position.set(x, y, z + t / 2); if (o.rot) m.rotation.z = o.rot; if (o.s) m.scale.set(o.s, o.s, 1); g.add(m); return m;
}
const drawn = (draw, w, h, o = {}) => P2.drawnPiece(draw, { w, h, res: 90, simplify: 0.6, layer: { light: LIT, depth: 0.7, ...(o.layer || {}) }, ...o });
const GY = -7.6;                                       // the ground line on the board

// ---- 4. the puppet -------------------------------------------------------------------------------------------------
const brad = (g, ink, x, y, r = 0.14) => { g.fillStyle = ink(C.brassD); ell(g, x, y, r); g.fillStyle = ink(C.brass, 'print'); ell(g, x, y, r * 0.76); g.fillStyle = ink('#fff3c8', 'print'); ell(g, x - r * 0.24, y + r * 0.26, r * 0.3); };
const SHOULDER = { back: [0.3, 2.95], front: [-0.18, 2.95] }, HIP = { back: [0.3, 1.82], front: [-0.22, 1.82] };
const torso = (ouch) => drawn((g, ink) => {
  g.fillStyle = ink(C.redD); poly(g, [[-0.4, 3.52], [-1.85, 3.62], [-1.5, 3.3], [-1.95, 3.02], [-0.4, 3.02]]);   // the scarf's flying tail
  g.fillStyle = ink(C.hair); ell(g, -0.66, 3.95, 0.34, 0.5);
  g.fillStyle = ink(C.navy); rrect(g, -0.8, 1.5, 1.6, 2.05, 0.55);
  g.fillStyle = ink(C.navyD); g.beginPath(); g.roundRect(-0.8, 1.5, 1.6, 0.42, [0, 0, 0.3, 0.3]); g.fill();
  g.fillStyle = ink(C.cream, 'print'); ell(g, 0.36, 2.72, 0.1); g.fillStyle = ink(C.cream, 'print'); ell(g, 0.36, 2.28, 0.1);
  g.fillStyle = ink(C.skin); g.beginPath(); E(g, 0.1, 4.1, 1.0, 1.0); E(g, 1.1, 3.98, 0.17, 0.15); g.fill();
  g.fillStyle = ink(C.red); rrect(g, -0.84, 3.02, 1.74, 0.5, 0.22);                                              // the scarf
  g.fillStyle = ink(C.redD, 'print'); for (const x of [-0.4, 0.05, 0.5]) rrect(g, x, 3.02, 0.12, 0.5, 0);
  g.fillStyle = ink(C.red); g.beginPath(); g.ellipse(0.08, 4.62, 1.07, 0.66, 0, 0, PI); g.closePath(); g.fill();  // the cap
  g.fillStyle = ink(C.cream); rrect(g, -1.02, 4.44, 2.3, 0.32, 0.15);
  g.fillStyle = ink(C.cream); ell(g, -0.5, 5.24, 0.24);
  g.fillStyle = ink(C.pink, 'print'); ell(g, 0.38, 3.72, 0.2, 0.15);
  if (!ouch) {
    g.fillStyle = ink(C.ink, 'print'); ell(g, 0.62, 4.04, 0.145, 0.18);
    g.fillStyle = ink('#fff8e8', 'print'); ell(g, 0.66, 4.1, 0.045);
    g.strokeStyle = ink(C.ink, 'print'); g.lineWidth = 0.075; g.lineCap = 'round'; g.beginPath(); g.ellipse(0.72, 3.74, 0.22, 0.14, 0, PI * 1.1, PI * 1.9); g.stroke();
  } else {
    g.strokeStyle = ink(C.ink, 'print'); line(g, [[0.44, 4.2], [0.8, 3.88]], 0.09); g.strokeStyle = ink(C.ink, 'print'); line(g, [[0.44, 3.88], [0.8, 4.2]], 0.09);
    g.fillStyle = ink(C.ink, 'print'); ell(g, 0.76, 3.64, 0.13, 0.11);
  }
  brad(g, ink, ...SHOULDER.back); brad(g, ink, ...HIP.back);
}, 4.4, 5.7);
const LEG_PY = 1.82, ARM_PY = 1.72;
const leg = (dark) => drawn((g, ink) => {
  const k = dark ? -0.16 : 0;
  g.fillStyle = ink(sh(C.must, k)); rrect(g, -0.36, 0.3, 0.72, LEG_PY + 0.36 - 0.3, 0.36);
  g.fillStyle = ink(sh(C.mustD, k), 'print'); rrect(g, -0.36, 0.52, 0.72, 0.14, 0);
  g.fillStyle = ink(sh(C.shoe, k * 0.6)); g.beginPath(); g.roundRect(-0.42, 0, 1.24, 0.5, [0.22, 0.3, 0.1, 0.1]); g.fill();
  g.fillStyle = ink(sh(C.cream, k), 'print'); rrect(g, -0.42, 0, 1.24, 0.11, 0);
  brad(g, ink, 0, LEG_PY);
}, 2.0, 2.4);
const arm = (dark) => drawn((g, ink) => {
  const k = dark ? -0.16 : 0;
  g.fillStyle = ink(sh(C.red, k)); ell(g, 0, 0.3, 0.3);
  g.fillStyle = ink(sh(dark ? C.navyD : C.navyL, dark ? -0.05 : 0)); rrect(g, -0.28, 0.42, 0.56, ARM_PY + 0.28 - 0.42, 0.28);
  g.fillStyle = ink(sh(C.cream, k), 'print'); rrect(g, -0.28, 0.42, 0.56, 0.15, 0);
  brad(g, ink, 0, ARM_PY);
}, 1.0, 2.2);
const PX = -15;                                        // the runner stands at x = 110 units
const PUP = { ppu: 120, edge: 0.05, t: 0.06 };
for (const [name, ouch] of [['torso', false], ['torso_ouch', true]])
  piece(name, 100, (g) => { put(g, torso(ouch), PX, GY, 0, PUP); return { feet: [PX, GY], faceTL: [PX - 0.98, GY + 4.46], faceBR: [PX + 1.34, GY + 3.5] }; });
for (const [name, at, dark] of [['leg_back', HIP.back, true], ['leg_front', HIP.front, false]])
  piece(name, 110, (g) => { put(g, leg(dark), PX + at[0], GY + at[1] - LEG_PY, 0, PUP); return { pivot: [PX + at[0], GY + at[1]] }; });
for (const [name, at, dark] of [['arm_back', SHOULDER.back, true], ['arm_front', SHOULDER.front, false]])
  piece(name, 120, (g) => { put(g, arm(dark), PX + at[0], GY + at[1] - ARM_PY, 0, PUP); return { pivot: [PX + at[0], GY + at[1]] }; });

// ---- 5. obstacles ---------------------------------------------------------------------------------------------------
const OB = { ppu: 110, edge: 0.06, t: 0.07 };
piece('ob_small', 200, (g) => {                        // a rock, 26 x 28
  put(g, drawn((g, ink) => {
    g.fillStyle = ink(C.rock); g.beginPath(); g.moveTo(-1.3, 0); g.lineTo(-1.24, 0.8); g.quadraticCurveTo(-1.1, 1.9, -0.45, 2.5); g.quadraticCurveTo(0.1, 2.95, 0.65, 2.45); g.quadraticCurveTo(1.2, 1.7, 1.3, 0); g.closePath(); g.fill();
    g.fillStyle = ink(C.rockL); poly(g, [[-1.05, 0.85], [-0.86, 1.75], [-0.35, 2.3], [-0.05, 1.5], [-0.5, 0.7]]);
    g.fillStyle = ink(C.rockD); poly(g, [[0.55, 2.3], [1.02, 1.5], [1.14, 0.25], [0.45, 0.25], [0.25, 1.35]]);
    g.fillStyle = ink(C.moss); g.beginPath(); E(g, 0.05, 2.5, 0.62, 0.3); E(g, -0.42, 2.3, 0.3, 0.2); g.fill();
    g.fillStyle = ink(C.cream, 'print'); for (const [x, y] of [[-0.3, 0.45], [0.1, 0.8], [0.75, 0.6]]) ell(g, x, y, 0.07);
    g.fillStyle = ink(C.frontL); leaf(g, -1.0, 0, 0.75, PI * 0.62, 0.2); g.fillStyle = ink(C.blade); leaf(g, -0.82, 0, 0.6, PI * 0.42, 0.2);
  }, 3.0, 3.1), 0, GY, 0, OB);
  return { base: [0, GY] };
});
piece('ob_tall', 210, (g) => {                         // a stump with a sprout, 26 x 46
  put(g, drawn((g, ink) => {
    g.fillStyle = ink(C.leaf); limb(g, 0.15, 3.1, 0.2, 3.7, 0.3, 4.15, 0.16, 0.12);
    g.fillStyle = ink(C.leaf); leaf(g, 0.3, 4.05, 0.62, PI * 0.82, 0.3); g.fillStyle = ink(C.leafL); leaf(g, 0.3, 4.05, 0.6, PI * 0.3, 0.3);
    g.fillStyle = ink(C.wood); g.beginPath(); g.moveTo(-1.3, 0); g.quadraticCurveTo(-0.95, 0.25, -0.95, 0.9); g.lineTo(-0.95, 3.15); g.lineTo(0.95, 3.15); g.lineTo(0.95, 0.9); g.quadraticCurveTo(0.95, 0.25, 1.3, 0); g.closePath(); g.fill();
    g.fillStyle = ink(C.bark); rrect(g, -0.62, 0.5, 0.2, 2.0, 0.1); g.fillStyle = ink(C.bark); rrect(g, 0.38, 1.1, 0.2, 1.6, 0.1); g.fillStyle = ink(C.bark); rrect(g, -0.1, 0.25, 0.2, 1.1, 0.1);
    g.fillStyle = ink(C.bark); ell(g, -0.12, 2.1, 0.2, 0.26);
    g.fillStyle = ink(C.woodTop); ell(g, 0, 3.18, 1.02, 0.36);
    g.strokeStyle = ink(C.ring, 'print'); g.lineWidth = 0.06; g.beginPath(); E(g, 0, 3.18, 0.66, 0.21); g.stroke();
    g.strokeStyle = ink(C.ring, 'print'); g.beginPath(); E(g, 0, 3.18, 0.3, 0.09); g.stroke();
    g.fillStyle = ink(C.frontL); leaf(g, 1.05, 0, 0.7, PI * 0.36, 0.2); g.fillStyle = ink(C.blade); leaf(g, 0.9, 0, 0.55, PI * 0.56, 0.2);
  }, 3.0, 4.9), 0, GY, 0, OB);
  return { base: [0, GY] };
});
piece('ob_wide', 220, (g) => {                         // a fallen log, 60 x 28
  put(g, drawn((g, ink) => {
    g.fillStyle = ink(C.wood); limb(g, 1.3, 1.8, 1.5, 2.2, 1.75, 2.4, 0.5, 0.42);
    g.fillStyle = ink(C.leafL); leaf(g, 1.8, 2.35, 0.6, PI * 0.2, 0.3);
    g.fillStyle = ink(C.cream); rrect(g, -0.42, 1.9, 0.26, 0.5, 0.05);
    g.fillStyle = ink(C.wood); rrect(g, -3.0, 0, 6.0, 2.05, 0.95);
    g.fillStyle = ink(C.bark); rrect(g, -1.1, 1.3, 2.4, 0.22, 0.11); g.fillStyle = ink(C.bark); rrect(g, -0.2, 0.75, 2.3, 0.22, 0.11); g.fillStyle = ink(C.bark); rrect(g, -1.3, 0.28, 1.9, 0.22, 0.11);
    g.fillStyle = ink(C.bark); ell(g, 2.25, 1.25, 0.2, 0.26);
    g.fillStyle = ink(C.woodTop); ell(g, -2.2, 1.03, 0.74, 0.96);
    g.strokeStyle = ink(C.ring, 'print'); g.lineWidth = 0.07; g.beginPath(); E(g, -2.2, 1.03, 0.46, 0.6); g.stroke();
    g.strokeStyle = ink(C.ring, 'print'); g.beginPath(); E(g, -2.2, 1.03, 0.18, 0.24); g.stroke();
    g.fillStyle = ink(C.red); g.beginPath(); g.ellipse(-0.29, 2.36, 0.5, 0.42, 0, 0, PI); g.closePath(); g.fill();
    g.fillStyle = ink(C.cream, 'print'); ell(g, -0.45, 2.52, 0.07); g.fillStyle = ink(C.cream, 'print'); ell(g, -0.12, 2.6, 0.06);
  }, 6.4, 3.0), 0, GY, 0, OB);
  return { base: [0, GY] };
});
// the origami crane, flying left; the body's lowest point is its belly (y = 0)
const WING_AT = [0.0, 0.78];
piece('bird_body', 230, (g) => {
  const B = [-2.0, 1.18], Hd = [-1.6, 1.62], N1 = [-0.5, 0.98], K = [0.15, 0.9], T = [2.0, 1.56], U = [0.95, 0.42], L = [0.1, 0], Ch = [-0.9, 0.4], Hu = [-1.4, 1.26], M = [0.05, 0.48];
  put(g, drawn((g, ink) => {
    g.fillStyle = ink(C.crane); poly(g, [B, Hd, N1, K, T, U, L, Ch, Hu]);
    g.fillStyle = ink(C.craneL); poly(g, [Hd, N1, Ch, Hu]);
    g.fillStyle = ink(C.craneL); poly(g, [K, T, U]);
    g.fillStyle = ink(C.craneD); poly(g, [Ch, L, U, M]);
    g.fillStyle = ink(C.red); poly(g, [B, Hd, Hu]);
    g.fillStyle = ink(C.cream, 'print'); ell(g, -1.52, 1.44, 0.06);
  }, 4.4, 1.9), 0, 0, 0, OB);
  return { centre: [0, 0.8], wing: WING_AT, low: [0, 0] };
});
piece('bird_wing', 240, (g) => {                        // pivot = the wing's root, inside the sprite; rest pose: raised
  const R = [0, 0.2];
  put(g, drawn((g, ink) => {
    g.fillStyle = ink(C.craneL); poly(g, [[-0.62, 0.12], [0.6, 0], [1.3, 1.95], [0.25, 1.15]]);
    g.fillStyle = ink(C.crane); poly(g, [[0.6, 0], [1.3, 1.95], [0.3, 0.55]]);
  }, 3.0, 2.1), WING_AT[0] - R[0], WING_AT[1] - R[1], 0, OB);
  return { pivot: WING_AT };
});

/** A puff (cloud, dust): one cut outline in the shade colour, the pale sheet laid on it a little higher. */
const puff = (blobs, w, h, c, cs, lift = 0.28) => [P2.fromDrawing((g) => { g.beginPath(); for (const [x, y, rx, ry] of blobs) E(g, x, y, rx, ry); g.fill(); }, { w, h, res: 90, simplify: 0.6 }), (P) => {
  P.fill(cs); P.felt(0.4);
  P.layer((g) => { g.beginPath(); for (const [x, y, rx, ry] of blobs) E(g, x - 0.05, y + lift, rx, ry); g.fill(); }, c, { light: LIT, depth: 1.0, shadow: 0.9 });
  P.marks('dot', { color: '#fffaf0', alpha: 0.2, size: 0.02, density: 0.3 });
}];
// ---- 6. the easter egg and the effects -------------------------------------------------------------------------------
piece('plane', 300, (g) => {                           // the puppet folded into a dart, pointing right, 60 units long
  const N = [3.0, 0.95];
  put(g, drawn((g, ink) => {
    g.fillStyle = ink(C.cream); poly(g, [N, [-2.55, 2.3], [-3.0, 1.95]]);                       // the far wing
    g.fillStyle = ink(C.navyD); poly(g, [N, [-2.75, 1.2], [-2.3, 0]]);                          // the keel
    g.fillStyle = ink(C.navyL); poly(g, [N, [-3.0, 1.95], [-2.75, 1.12]]);                      // the near wing
    g.fillStyle = ink(C.red); poly(g, [[1.2, 1.12], [-2.92, 1.74], [-2.84, 1.46], [1.2, 1.04]]);
    g.fillStyle = ink(C.must, 'print'); poly(g, [[0.2, 0.62], [-2.42, 0.34], [-2.36, 0.18], [0.5, 0.6]]);
  }, 6.4, 2.5), 0, 0, 0, OB);
  return {};
});
piece('dust', 310, (g) => { put(g, puff([[-0.45, 0.42, 0.42, 0.4], [0.1, 0.6, 0.52, 0.5], [0.6, 0.4, 0.38, 0.38], [0.05, 0.25, 0.75, 0.25]], 2.2, 1.3, C.dust, C.dustD, 0.16), 0, 0, 0, OB); return {}; });
piece('star', 320, (g) => { put(g, drawn((g, ink) => {
  g.fillStyle = ink(C.yellow); starPath(g, 0, 0.86, 0.86);
  g.fillStyle = ink('#fbe08c'); starPath(g, 0, 0.86, 0.46);
}, 1.9, 1.8), 0, 0, 0, OB); return {}; });
piece('scrap', 330, (g) => { put(g, drawn((g, ink) => {
  g.fillStyle = ink(C.cream); poly(g, [[-0.5, 0.05], [0.3, 0], [0.5, 0.62], [-0.28, 0.7]]);
  g.fillStyle = ink('#e6d7b6'); poly(g, [[0.02, 0.02], [0.3, 0], [0.5, 0.62], [0.12, 0.66]]);
}, 1.3, 0.8), 0, 0, 0, OB); return {}; });
const cloud = (blobs, w, h) => puff(blobs, w, h, C.cloud, C.cloudShade);
piece('cloud_a', 340, (g) => { put(g, cloud([[-2.6, 0.9, 1.5, 0.9], [-0.9, 1.6, 1.9, 1.5], [1.1, 1.3, 1.7, 1.25], [2.9, 0.8, 1.3, 0.8], [0, 0.7, 3.6, 0.7]], 8.8, 3.4), 0, 0, 0, { ppu: 80, edge: 0.07 }); return {}; });
piece('cloud_b', 350, (g) => { put(g, cloud([[-1.5, 0.75, 1.2, 0.75], [0.1, 1.2, 1.5, 1.15], [1.6, 0.8, 1.1, 0.75], [0, 0.6, 2.4, 0.6]], 6.0, 2.6), 0, 0, 0, { ppu: 80, edge: 0.07 }); return {}; });

// ---- 7. the strips: every design is periodic in x with period 52 (= 1560 px) ---------------------------------------
const PER = 52, S = (x, k, ph = 0) => Math.sin(2 * PI * k * x / PER + ph);
const wrap = (x) => ((x % PER) + PER) % PER;
/** The outline of a strip card: top edge f(design x) over the visible window and its margins, straight sides and bottom. */
const stripPts = (f, phase, yBottom, step = 0.2) => { const pts = []; for (let i = 0; i <= Math.round(60 / step); i++) { const x = -30 + i * step; pts.push([x, f(x + 26 + phase)]); } pts.push([30, yBottom], [-30, yBottom]); return pts; };
/** Board x of every copy of a design position that can show in the window. */
const copies = (x, phase, half = 3) => [-1, 0, 1].map((k) => wrap(x - phase) - 26 + k * PER).filter((X) => Math.abs(X) < 27 + half);
const STRIP = { ppu: 66, edge: 0.07, t: 0.08, tone: 0 };
const ridge = (peaks, base, wob) => (x) => { let m = 0; for (const [px, h, w] of peaks) for (const k of [-1, 0, 1]) { const d = Math.abs(wrap(x) - px - k * PER) / w; if (d < 1) m = Math.max(m, h * (1 - Math.pow(d, 1.15))); } return base + m + wob * (S(x, 3, 1) + 0.5 * S(x, 7, 2)); };

// far: two paper ridges with cut snow caps
const PEAK_B = [[10, 5.2, 9], [23, 3.6, 7], [35, 5.9, 9.5], [47, 4.3, 7]], PEAK_F = [[4, 4.3, 7.5], [16.5, 2.7, 6], [28.5, 5.0, 8], [41, 3.3, 6.5], [48.5, 2.3, 5]];
const fRidgeB = ridge(PEAK_B, -2.3, 0.12), fRidgeF = ridge(PEAK_F, -3.5, 0.1);
function ridgeCard(g, f, peaks, phase, z, col, colD, capK) {
  put(g, [stripPts(f, phase, -8.7), (P) => {
    P.fill(col); P.felt(0.5);
    const at = (px) => copies(px, phase, 10);
    P.layer((q) => { for (const [px, h, w] of peaks) for (const X of at(px)) { const yT = f(px); poly(q, [[X + 0.02 * w, yT + 0.3], [X + 1.1 * w, yT - 1.02 * h], [X + 0.42 * w, yT - 1.05 * h - 1.2], [X + 0.12 * w, yT - 0.62 * h], [X - 0.06 * w, yT - 0.3 * h]]); } }, colD, { light: LIT, lip: 0.5, shadow: 0.7 });
    P.layer((q) => { for (const [px, h, w] of peaks) for (const X of at(px)) { const yT = f(px), a = capK * h;
      poly(q, [[X - 0.36 * w, yT + 1], [X - 0.36 * w, yT - a * 1.25], [X - 0.2 * w, yT - a * 0.95], [X - 0.1 * w, yT - a * 1.5], [X + 0.02 * w, yT - a * 0.9], [X + 0.14 * w, yT - a * 1.6], [X + 0.24 * w, yT - a * 1.1], [X + 0.36 * w, yT - a * 1.4], [X + 0.36 * w, yT + 1]]); } }, C.snow, { light: LIT, depth: 0.9 });
    P.marks('dot', { color: sh(col, -0.3), alpha: 0.16, size: 0.02, density: 0.5 }); P.marks('dot', { color: '#fffaf0', alpha: 0.22, size: 0.018, density: 0.4 });
  }], 0, 0, z, STRIP);
}
function buildFar(g, phase) { ridgeCard(g, fRidgeB, PEAK_B, phase, 0, C.ridgeBack, C.ridgeBackD, 0.3); ridgeCard(g, fRidgeF, PEAK_F, phase, 0.22, C.ridge, C.ridgeD, 0.26); }

// mid: two rolling hills, trees and a small house standing on them
const fHillB = (x) => -3.0 + 0.95 * S(x, 1, 0.4) + 0.5 * S(x, 2, 2.1) + 0.18 * S(x, 5, 1), fHillF = (x) => -5.0 + 0.7 * S(x, 1, 3.3) + 0.45 * S(x, 3, 0.5) + 0.14 * S(x, 6, 2);
const roundTree = (s = 1, c = C.tree, cl = C.treeL) => drawn((g, ink) => {
  g.fillStyle = ink(C.trunk); rrect(g, -0.2 * s, 0, 0.4 * s, 1.6 * s, 0.1);
  g.fillStyle = ink(c); g.beginPath(); E(g, 0, 2.2 * s, 1.2 * s, 1.15 * s); E(g, -0.75 * s, 1.75 * s, 0.7 * s, 0.6 * s); E(g, 0.8 * s, 1.8 * s, 0.65 * s, 0.6 * s); g.fill();
  g.fillStyle = ink(cl); for (const [x, y, a] of [[-0.45, 2.55, 0.8], [0.3, 2.75, 0.5], [0.55, 2.05, 0.3], [-0.2, 1.85, 1.1], [-0.85, 1.9, 1.4]]) leaf(g, x * s, y * s, 0.55 * s, a, 0.34);
}, 3.6 * s, 3.6 * s);
const pineTree = (s = 1) => drawn((g, ink) => {
  g.fillStyle = ink(C.trunk); rrect(g, -0.18 * s, 0, 0.36 * s, 0.9 * s, 0.08);
  for (const [y, w, hh, c] of [[0.6, 1.3, 1.5, C.pine], [1.45, 1.05, 1.35, C.pineL], [2.3, 0.78, 1.25, C.pine]]) { g.fillStyle = ink(c); g.beginPath(); g.moveTo(-w * s, y * s); g.quadraticCurveTo(0, (y - 0.22) * s, w * s, y * s); g.lineTo(0.08 * s, (y + hh) * s); g.lineTo(-0.08 * s, (y + hh) * s); g.closePath(); g.fill(); }
}, 3.0 * s, 3.8 * s);
const poplar = (s = 1) => drawn((g, ink) => {
  g.fillStyle = ink(C.trunk); rrect(g, -0.16 * s, 0, 0.32 * s, 1.2 * s, 0.08);
  g.fillStyle = ink(C.poplar); ell(g, 0, 2.3 * s, 0.85 * s, 1.6 * s);
  g.fillStyle = ink(C.poplarL); for (const [x, y, a] of [[-0.2, 2.9, 1.2], [0.25, 2.2, 0.6], [-0.3, 1.6, 1.3]]) leaf(g, x * s, y * s, 0.55 * s, a, 0.32);
}, 2.2 * s, 4.1 * s);
const house = () => drawn((g, ink) => {
  g.fillStyle = ink(C.house); rrect(g, -0.9, 0, 1.8, 1.25, 0.04);
  g.fillStyle = ink(C.roof); poly(g, [[-1.2, 1.15], [0, 2.2], [1.2, 1.15]]);
  g.fillStyle = ink(C.trunk); rrect(g, -0.2, 0, 0.4, 0.72, 0.18);
  g.fillStyle = ink(C.navyL, 'print'); rrect(g, 0.38, 0.5, 0.3, 0.34, 0.04); g.fillStyle = ink(C.navyL, 'print'); rrect(g, -0.68, 0.5, 0.3, 0.34, 0.04);
}, 2.8, 2.4);
const bush = (c, cl) => drawn((g, ink) => {
  g.fillStyle = ink(c); g.beginPath(); E(g, 0, 0.35, 1.0, 0.75); E(g, -0.8, 0.2, 0.6, 0.5); E(g, 0.85, 0.22, 0.55, 0.5); g.rect(-1.2, 0, 2.4, 0.3); g.fill();
  g.fillStyle = ink(cl); for (const [x, y, a] of [[-0.4, 0.5, 1.0], [0.25, 0.6, 0.5], [0.8, 0.25, 0.3]]) leaf(g, x, y, 0.45, a, 0.34);
}, 3.0, 1.3);
function buildMid(g, phase) {
  const hill = (f, z, col, colL, colD, blobs, dots) => put(g, [stripPts(f, phase, -8.7), (P) => {
    P.fill(col); P.felt(0.5);
    P.layer((q) => { for (const [x, dy] of blobs) for (const X of copies(x, phase, 2)) for (let k = 0; k < 5; k++) leaf(q, X + (k - 2) * 0.42, f(x) - dy - 0.12 * (k % 2), 0.5, PI * (0.62 - 0.06 * k), 0.24); }, colL, { light: LIT, depth: 0.6 });
    P.layer((q) => { q.beginPath(); q.moveTo(-31, -9); for (let i = 0; i <= 310; i++) { const X = -31 + i * 0.2, x = X + 26 + phase; q.lineTo(X, f(x) - 2.3 - 0.35 * S(x, 4, 1.3) - 0.2 * S(x, 9, 0.2)); } q.lineTo(31, -9); q.closePath(); q.fill(); }, colD, { light: LIT, shadow: 0.6, lip: 0.5 });
    P.layer((q) => { for (const [x, dy] of dots) for (const X of copies(x, phase, 1)) ell(q, X, f(x) - dy, 0.11); }, C.cream, { light: LIT, depth: 0.5 });
    P.marks('dot', { color: sh(col, -0.3), alpha: 0.15, size: 0.02, density: 0.5 }); P.marks('dot', { color: '#fffaf0', alpha: 0.2, size: 0.018, density: 0.4 });
  }], 0, 0, z, STRIP);
  const stand = (pp, x, f, z, sink = 0.2) => { for (const X of copies(x, phase)) put(g, pp, X, f(x) - sink, z, STRIP); };
  hill(fHillB, 0, C.sage, C.sageL, C.sageD, [[6, 1.3, 3.2, 0.6], [21, 1.5, 4.0, 0.7], [34, 1.2, 3.0, 0.55], [45, 1.6, 3.6, 0.6]], [[2.5, 0.9], [3.1, 1.2], [3.6, 0.8], [26, 0.9], [26.7, 1.3], [27.3, 0.8], [40.2, 1.0], [40.9, 1.4], [50, 0.9], [50.6, 1.25]]);
  stand(roundTree(0.8), 4.5, fHillB, 0.1); stand(pineTree(0.85), 12.5, fHillB, 0.1); stand(house(), 20, fHillB, 0.1, 0.3); stand(roundTree(0.7), 22.6, fHillB, 0.1);
  stand(roundTree(0.9), 31, fHillB, 0.1); stand(poplar(0.85), 37.2, fHillB, 0.1); stand(pineTree(0.8), 45.5, fHillB, 0.1); stand(pineTree(0.6), 47.4, fHillB, 0.1);
  hill(fHillF, 0.3, C.green, C.greenL, C.greenD, [[10, 1.1, 3.4, 0.55], [24, 1.2, 3.0, 0.5], [38, 1.0, 3.6, 0.55], [49, 1.2, 2.4, 0.5]], [[5, 0.8], [5.7, 1.1], [18.5, 0.9], [19.2, 1.2], [19.8, 0.8], [30, 1.0], [30.7, 0.75], [44, 0.9], [44.6, 1.2]]);
  stand(pineTree(1.0), 8, fHillF, 0.4); stand(roundTree(1.0, '#57957a', '#7fb88c'), 16, fHillF, 0.4); stand(bush('#57957a', '#7fb88c'), 25.5, fHillF, 0.4); stand(poplar(0.95), 28.2, fHillF, 0.4);
  stand(pineTree(0.9), 34.5, fHillF, 0.4); stand(roundTree(1.05, '#57957a', '#7fb88c'), 42, fHillF, 0.4); stand(bush('#57957a', '#7fb88c'), 50.5, fHillF, 0.4);
}

// ground: the cream path on terracotta soil; its top edge is the ground line
const fGround = (x) => GY + 0.015 * S(x, 5, 1);
function buildGround(g, phase) {
  put(g, [stripPts(fGround, phase, -13.9), (P) => {
    P.fill(C.soilD); P.felt(0.5);
    const band = (q, dy, a1, k1, a2, k2) => { q.beginPath(); q.moveTo(-31, GY + 1); for (let i = 0; i <= 310; i++) { const X = -31 + i * 0.2, x = X + 26 + phase; q.lineTo(X, GY - dy - a1 * S(x, k1, 0.7) - a2 * S(x, k2, 2)); } q.lineTo(31, GY + 1); q.closePath(); q.fill(); };
    P.layer((q) => band(q, 3.6, 0.3, 2, 0.14, 7), C.soil, { light: LIT, depth: 1.1 });
    P.layer((q) => band(q, 2.1, 0.22, 3, 0.1, 8), C.soilL, { light: LIT, depth: 1.1 });
    P.layer((q) => { for (const [x, dy, rx, ry, r] of [[3, 1.55, 0.42, 0.2, 0.1], [9.5, 2.9, 0.6, 0.3, -0.1], [15, 1.6, 0.3, 0.17, 0], [22, 3.0, 0.55, 0.3, 0.3], [27, 1.5, 0.5, 0.2, -0.1], [33.5, 2.8, 0.45, 0.28, 0.1], [39, 1.6, 0.36, 0.18, 0], [45.5, 3.0, 0.5, 0.3, -0.3], [50, 1.55, 0.3, 0.17, 0.1]]) for (const X of copies(x, phase, 1)) ell(q, X, GY - dy, rx, ry, r); }, C.stone, { light: LIT, depth: 0.8 });
    P.layer((q) => band(q, 0.95, 0.1, 4, 0.05, 11), C.path, { light: LIT, depth: 1.2, shadow: 1.2 });
    P.draw((q) => { q.fillStyle = rgba(C.pathD, 0.9); for (let i = 0; i < 40; i++) for (const X of copies(i * 1.3 + 0.4 * Math.sin(i * 7.1), phase, 1)) ell(q, X, GY - 0.36 - 0.34 * ((i * 37) % 10) / 10, 0.16 + 0.1 * ((i * 13) % 5) / 5, 0.045); });
    P.marks('dot', { color: sh(C.soil, -0.35), alpha: 0.18, size: 0.02, density: 0.5 }); P.marks('dot', { color: '#fffaf0', alpha: 0.2, size: 0.018, density: 0.4 });
  }], 0, 0, 0, STRIP);
}

// front: a low deep-green bank with grass tufts and flowers, passing in front of the feet
const fFront = (x) => -9.8 + 0.26 * S(x, 2, 1.2) + 0.14 * S(x, 5, 0.3);
const tuft = (hgt, n, c1, c2) => drawn((g, ink) => { for (let i = 0; i < n; i++) { const t = n > 1 ? i / (n - 1) : 0.5, a = PI * (0.78 - 0.56 * t), L = hgt * (0.62 + 0.38 * Math.sin(PI * (0.15 + 0.7 * t))); g.fillStyle = ink(i % 2 ? c2 : c1); leaf(g, (t - 0.5) * 0.9, 0, L, a, 0.13); } g.fillStyle = ink(c1); g.fillRect(-0.55, 0, 1.1, 0.16); }, hgt * 1.6 + 1.2, hgt + 0.2);
const poppy = (hgt) => drawn((g, ink) => {
  g.fillStyle = ink(C.blade); limb(g, 0, 0, 0.12, hgt * 0.5, 0.05, hgt - 0.3, 0.14, 0.1); g.fillStyle = ink(C.blade); leaf(g, 0.05, hgt * 0.3, 0.6, PI * 0.2, 0.26);
  g.fillStyle = ink(C.red); g.beginPath(); E(g, -0.2, hgt - 0.32, 0.3, 0.3); E(g, 0.26, hgt - 0.32, 0.3, 0.3); E(g, 0.03, hgt - 0.18, 0.34, 0.3); g.fill();
  g.fillStyle = ink(C.ink, 'print'); ell(g, 0.03, hgt - 0.34, 0.1);
}, 1.8, hgt + 0.2);
const daisy = (hgt) => drawn((g, ink) => {
  g.fillStyle = ink(C.blade); limb(g, 0, 0, -0.1, hgt * 0.5, 0, hgt - 0.4, 0.14, 0.1); g.fillStyle = ink(C.blade); leaf(g, -0.03, hgt * 0.3, 0.55, PI * 0.8, 0.26);
  g.fillStyle = ink(C.cream); g.beginPath(); for (let i = 0; i < 6; i++) { const a = i * PI / 3 + 0.3; E(g, Math.cos(a) * 0.22, hgt - 0.4 + Math.sin(a) * 0.22, 0.17, 0.17); } g.fill();
  g.fillStyle = ink(C.yellow); ell(g, 0, hgt - 0.4, 0.13);
}, 1.8, hgt + 0.25);
function buildFront(g, phase) {
  put(g, [stripPts(fFront, phase, -13.9), (P) => {
    P.fill(C.front); P.felt(0.5);
    P.layer((q) => { q.beginPath(); q.moveTo(-31, -14); for (let i = 0; i <= 310; i++) { const X = -31 + i * 0.2, x = X + 26 + phase; q.lineTo(X, -11.2 + 0.3 * S(x, 3, 2.2) + 0.15 * S(x, 8, 0.5)); } q.lineTo(31, -14); q.closePath(); q.fill(); }, C.bladeD, { light: LIT, depth: 1.1 });
    P.layer((q) => { for (let i = 0; i < 26; i++) { const x = i * 2 + 0.6 * Math.sin(i * 3.3); for (const X of copies(x, phase, 1)) leaf(q, X, -10.5 - 0.22 * ((i * 7) % 3), 0.62, PI * (0.3 + 0.4 * ((i * 5) % 4) / 3), 0.3); } }, C.frontL, { light: LIT, depth: 0.7 });
    P.layer((q) => { for (let i = 0; i < 13; i++) { const x = i * 4 + 1.7; for (const X of copies(x, phase, 1)) ell(q, X, -11.9 - 0.5 * ((i * 3) % 4) / 3, 0.12); } }, C.cream, { light: LIT, depth: 0.5 });
    P.marks('dot', { color: sh(C.front, -0.35), alpha: 0.18, size: 0.02, density: 0.5 }); P.marks('dot', { color: '#fffaf0', alpha: 0.16, size: 0.018, density: 0.4 });
  }], 0, 0, 0, STRIP);
  const stand = (pp, x, z) => { for (const X of copies(x, phase)) put(g, pp, X, fFront(x) - 0.22, z, STRIP); };
  const T = [[2, 2.7, 5], [7.5, 1.8, 4], [13, 2.9, 5], [18.5, 1.9, 3], [24, 2.6, 5], [30, 1.7, 4], [35.5, 2.9, 5], [41, 2.0, 4], [47, 2.6, 5]];
  T.forEach(([x, hh, n], i) => stand(tuft(hh, n + 2, i % 2 ? C.frontL : C.front, i % 2 ? C.blade : C.frontL), x, 0.1 + 0.1 * (i % 2)));
  [[5, 3.1, 0], [15.5, 2.6, 1], [21.3, 2.9, 0], [32.6, 2.8, 1], [38.5, 3.15, 0], [44, 2.5, 1], [50, 2.8, 0]].forEach(([x, hh, kind]) => stand(kind ? daisy(hh) : poppy(hh), x, 0.3));
}
for (const [name, build, seed] of [['far', buildFar, 400], ['mid', buildMid, 500], ['ground', buildGround, 700], ['front', buildFront, 800]])
  for (const [tag, phase] of [['A', 0], ['B', 26]]) piece(`${name}_${tag}`, seed, (g) => { build(g, phase); return {}; });

// the sky: one opaque sheet with a paper sun and far paper clouds lying on it (it does not scroll)
piece('sky', 900, (g) => {
  put(g, [[[-27.5, -13.9], [27.5, -13.9], [27.5, 13.9], [-27.5, 13.9]], (P) => {
    P.draw((q) => { const gr = q.createLinearGradient(0, 13, 0, -6); gr.addColorStop(0, C.skyTop); gr.addColorStop(0.55, C.skyMid); gr.addColorStop(1, C.skyLow); q.fillStyle = gr; q.fillRect(-28, -14, 56, 28);
      const r = P2.rng(5); for (let i = 0; i < 46; i++) { const x = -27 + r() * 54, y = -8 + r() * 21, R = 2 + r() * 5, col = y > 2 ? (r() < 0.5 ? '#8fc3df' : '#bfe0ea') : (r() < 0.5 ? '#fdf3dc' : '#f6dcc0');
        const rg = q.createRadialGradient(x, y, 0, x, y, R); rg.addColorStop(0, rgba(col, 0.2)); rg.addColorStop(0.8, rgba(col, 0.12)); rg.addColorStop(1, rgba(col, 0)); q.fillStyle = rg; q.fillRect(x - R, y - R, 2 * R, 2 * R); } });
    P.felt(0.28);
    P.marks('dot', { color: '#fffaf0', alpha: 0.25, size: 0.012, density: 0.25 });
  }], 0, 0, 0, { ...STRIP, edge: 0 });
  const disc = (r, c, cl) => drawn((q, ink) => { q.fillStyle = ink(c); ell(q, 0, r, r); if (cl) { q.fillStyle = ink(cl); ell(q, 0, r, r * 0.74); } }, r * 2 + 0.4, r * 2 + 0.2, { finish: false });
  put(g, disc(3.3, '#f6ecd0', null), 15.5, 5.2 - 3.3, 0.1, { ...STRIP, edge: 0.05, t: 0.05 });
  put(g, disc(2.15, C.sun, '#fbe5a2'), 15.5, 5.2 - 2.15, 0.2, STRIP);
  const far = (blobs, w, h) => drawn((q, ink) => { q.fillStyle = ink('#f3efe6'); q.beginPath(); for (const [x, y, rx, ry] of blobs) E(q, x, y, rx, ry); q.fill(); }, w, h, { finish: false });
  put(g, far([[-2.2, 0.6, 1.4, 0.6], [-0.4, 1.0, 1.6, 0.95], [1.5, 0.75, 1.5, 0.7], [0, 0.45, 3.3, 0.45]], 7.6, 2.2), -17, 6.6, 0.1, { ...STRIP, t: 0.05 });
  put(g, far([[-1.2, 0.5, 1.1, 0.5], [0.4, 0.8, 1.3, 0.75], [0, 0.4, 2.2, 0.4]], 5.2, 1.8), 2.5, 9.0, 0.1, { ...STRIP, t: 0.05 });
  put(g, far([[-1.5, 0.5, 1.2, 0.5], [0.2, 0.85, 1.4, 0.8], [1.6, 0.5, 1.0, 0.5], [0, 0.4, 2.6, 0.4]], 6.0, 1.9), 22, 0.6, 0.1, { ...STRIP, t: 0.05 });
  return {};
});

H.setHero(H.popup(null, null, { node: new THREE.Group(), height: 0.1, x: 0, z: 0, yaw: 0 }));   // no hero here: an empty handle
H.start();

// ---- 8. jobs -------------------------------------------------------------------------------------------------------
const pc = window.__papercraft, lens = pc.post;
const settle = () => { for (const h of H.hinges) { h.swayAmp = 0; h.reset(1); } pc.step(1 / 60); };
const save = (name) => post('/save?name=' + encodeURIComponent(name), H.renderer.domElement.toDataURL('image/png'));
const px = (bx, by) => { const q = new THREE.Vector3(bx, 0.04, -by).project(H.camera); return [+((q.x * 0.5 + 0.5) * FW).toFixed(2), +((1 - (q.y * 0.5 + 0.5)) * FH).toFixed(2)]; };
const only = (names) => { for (const [n, p] of Object.entries(PIECES)) p.g.visible = names.includes(n); };
async function job() {
  log(`build ${pc.buildMs} ms, frame ${pc.frame.w}x${pc.frame.h}, print x${pc.frame.printScale}`);
  try { const gl = H.renderer.getContext(), ext = gl.getExtension('WEBGL_debug_renderer_info'); if (ext) log('gpu: ' + gl.getParameter(ext.UNMASKED_RENDERER_WEBGL)); } catch (e) { /* no info */ }
  if (Q.get('job') === 'view') { H.scene.background = new THREE.Color(Q.get('bg') ? '#' + Q.get('bg') : '#cfe3ee'); only((Q.get('show') || 'sky').split(',')); settle(); await save('raw/view.png'); return post('/done', ''); }
  const names = Q.get('only') ? Q.get('only').split(',') : Object.keys(PIECES), meta = { frame: [FW, FH], cal: [px(0, 0), px(10, 0), px(0, -5)], pieces: {} };
  for (const c of ['B', 'W']) { H.scene.background = new THREE.Color(c === 'W' ? 0xffffff : 0x000000); only([]); settle(); await save(`raw/${c}0.png`); }
  for (const n of names) {
    only([n]); const a = {}; for (const [k, v] of Object.entries(PIECES[n].anchors)) a[k] = px(v[0], v[1]); meta.pieces[n] = a;
    if (n === 'sky') { settle(); await save('raw/sky.png'); continue; }
    for (const c of ['B', 'W']) { H.scene.background = new THREE.Color(c === 'W' ? 0xffffff : 0x000000); settle(); await save(`raw/${c}_${n}.png`); }
  }
  await post('/save?name=raw/meta.json', JSON.stringify(meta));
  await post('/done', '');
}
if (Q.has('job')) job();
