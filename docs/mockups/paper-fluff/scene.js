// paper-fluff / scene.js: the art of the fluff-vacuum widget ("Пухосос"), 4x2, 520x260 units, rendered 1560x780.
// The same paper theatre and tooling as docs/mockups/paper-runner (kit in lib/, harness.js without the idle camera sway).
//
// PAPER SPEC
// BRIEF     a June courtyard seen exactly from the side: poplar fluff drifts down and piles up on the paved path, a small
//           paper robot vacuum drives to the tap and sucks it in; a glass tank on its back fills up.
// SUBJECT   the robot (our own design): a rounded yellow body with two big eyes, a teal ribbed hose with a coral nozzle,
//           a cut-out tank dome, wheels pinned with brass brads. No livery, no logo, no text.
// PALETTE   sky #9fd0e8 -> cream #f8ead0; houses peach / cream / rose; poplars #5f9f7a and #7fae6a; lawn #9cc47e;
//           paving rose-terracotta #d79a80 (so white fluff reads on it); kerb cream on soil #b96f52;
//           robot yellow #f0b83e, coral #e8604a, teal #3fa39b, plum #4a3b52; fluff warm white on a lilac shade.
// LIGHT     warm key from the upper left. LENS: straight down, fov 3 (near-orthographic), no blur / haze / vignette.
// LAYOUT    1 board unit = 10 widget units = 30 px; ground line y = 204 units = board y -7.4. The top left stays calm.
// BANNED    gloss, white, black, grey shadows, thin lines, sticker halos; fluff that reads as snow.
//
// URL: ?job=export (bg as one render; every sprite over black and over white into raw/, for tools/build.py)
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
  skyTop: '#9fd0e8', skyMid: '#cfe6ea', skyLow: '#f8ead0', sun: '#f9d77e', cloud: '#fbf4e6', cloudShade: '#d6dcee',
  pop: '#5f9f7a', popL: '#86bf8f', pop2: '#7fae6a', pop2L: '#a6cd84', trunk: '#9a6a48',
  lawn: '#9cc47e', lawnL: '#b9d896', lawnD: '#84b272', yellow: '#f3c64e',
  pave: '#d79a80', paveL: '#e6b79e', paveD: '#b9765f', kerb: '#f1e2c2', kerbD: '#cdb48e',
  soil: '#b96f52', soilL: '#cf8767', soilD: '#a35c45', stone: '#ecd0a8',
  wood: '#d9a45c', woodL: '#e8bc78', plum: '#4a3b52', lamp: '#fbe9b0',
  yel: '#f0b83e', yelD: '#d99a2c', coral: '#e8604a', coralD: '#c4473a', teal: '#3fa39b', tealD: '#2c7f7c',
  cream: '#f7ecd2', ink: '#3b2a2a', pink: '#ee9a94', brass: '#d9a441', brassD: '#96671f',
  fluff: '#ffffff', fluff2: '#f8f6f8', fluffS: '#d6d3ea', seed: '#8a5a34', leak: '#7a6a9a',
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
    contact: { amount: 0 }, folds: o.folds ?? [], holes: o.holes ?? null, back: false, rimLight: LIT, tone: o.tone ?? 0.015 });
  m.position.set(x, y, z + t / 2); if (o.rot) m.rotation.z = o.rot; if (o.s) m.scale.set(o.s, o.s, 1); g.add(m); return m;
}
const drawn = (draw, w, h, o = {}) => P2.drawnPiece(draw, { w, h, res: 90, simplify: 0.6, layer: { light: LIT, depth: 0.7, ...(o.layer || {}) }, ...o });
const GY = -7.4;                                       // the ground line on the board

/** A far cloud: one cut outline in the shade colour, the pale sheet laid on it a little higher. */
const puffCloud = (blobs, w, h) => [P2.fromDrawing((g) => { g.beginPath(); for (const [x, y, rx, ry] of blobs) E(g, x, y, rx, ry); g.fill(); }, { w, h, res: 90, simplify: 0.6 }), (P) => {
  P.fill(C.cloudShade); P.felt(0.4);
  P.layer((g) => { g.beginPath(); for (const [x, y, rx, ry] of blobs) E(g, x - 0.05, y + 0.26, rx, ry); g.fill(); }, C.cloud, { light: LIT, depth: 1.0, shadow: 0.9 });
}];
/** Fluff (a heap, a tuft, a ball, the tank's fill): one cut outline in a lilac shade; every lobe a pale sheet lifted on it. */
function fluff(blobs, w, h, { seeds = 6, seed = 1, lift = 0.2, k = 0.86, bumps = 0, base = C.fluffS } = {}) {
  const pts = P2.fromDrawing((g) => { g.beginPath(); for (const [x, y, rx, ry] of blobs) E(g, x, y, rx, ry); g.fill(); }, { w, h, res: 90, simplify: 0.6 });
  return [pts, (P) => {
    P.fill(base); P.felt(0.3);
    const order = blobs.slice().sort((a, b) => b[1] - a[1]);               // the top lobes first: the lower ones lie on them
    order.forEach(([x, y, rx, ry], i) => P.layer((g) => { g.beginPath(); E(g, x - 0.05 * rx, y + lift * ry, rx * k, ry * k); g.fill(); }, i % 2 ? C.fluff : C.fluff2,
      { light: LIT, depth: 1.3, shadowColor: 'rgba(86,78,134,0.42)', lipColor: '#ffffff', shadeColor: '#7a74a8', shade: 0.9 }));
    const r = P2.rng(seed);
    if (bumps) for (const [x, y, rx, ry] of order) for (let j = 0; j < bumps; j++) { const a = r() * 7, d = 0.25 + 0.3 * r(), bx = x + Math.cos(a) * rx * d, by = y + lift * ry + Math.sin(a) * ry * d, br = Math.min(rx, ry) * (0.3 + 0.14 * r());
      P.layer((g) => { g.beginPath(); E(g, bx, by, br * 1.1, br); g.fill(); }, C.fluff, { light: LIT, depth: 0.9, shadowColor: 'rgba(86,78,134,0.34)', lipColor: '#ffffff', shadeColor: '#7a74a8', shade: 0.8 }); }
    P.draw((g) => { for (let i = 0; i < seeds; i++) { const [x, y, rx, ry] = blobs[Math.floor(r() * blobs.length)], a = r() * 7, d = Math.sqrt(r()) * 0.6;
      const sx = x + Math.cos(a) * rx * d, sy = y + Math.sin(a) * ry * d + lift * ry * 0.5, rot = r() * 3;
      g.fillStyle = rgba('#fffdf6', 0.9); ell(g, sx, sy, 0.15, 0.12); g.fillStyle = rgba(C.seed, 0.95); ell(g, sx, sy, 0.085, 0.05, rot); } });
    P.marks('tick', { color: '#a9a3c0', alpha: 0.3, size: 0.035, density: 0.5, width: 1 });
  }];
}
const FL = { ppu: 100, edge: 0, t: 0.07 };

// ---- 4. the fluff ---------------------------------------------------------------------------------------------------
const HEAP_A = [[0, 0.9, 5, 0.9], [-3, 1.5, 1.9, 1.5], [-1, 2.9, 2.3, 2.2], [1.6, 2.4, 2.2, 2.0], [3.4, 1.4, 1.6, 1.4], [0.2, 4.3, 1.7, 1.6]];
const HEAP_B = [[0, 0.9, 5, 0.9], [-3.3, 1.4, 1.7, 1.4], [-1.6, 2.5, 2.1, 2.0], [0.9, 3.3, 2.4, 2.5], [3.1, 1.7, 1.9, 1.7], [-0.6, 4.2, 1.3, 1.2]];
piece('heap_a', 100, (g) => { put(g, fluff(HEAP_A, 10.4, 6.2, { seeds: 16, seed: 3, bumps: 2 }), -8, -3, 0, FL); return { peak: [-8 + 0.2, -3 + 5.9] }; });
piece('heap_b', 110, (g) => { put(g, fluff(HEAP_B, 10.4, 6.2, { seeds: 16, seed: 8, bumps: 2 }), 8, -3, 0, FL); return { peak: [8 + 0.9, -3 + 5.8] }; });
const tuftPts = (n, R, seed) => { const r = P2.rng(seed), b = [[0, 0.7, R * 0.6, R * 0.55]]; for (let i = 0; i < n; i++) { const a = i / n * 2 * PI + r() * 0.5, d = R * (0.55 + 0.25 * r()); b.push([Math.cos(a) * d, 0.7 + Math.sin(a) * d * 0.92, R * 0.3, R * 0.27]); } return b; };
[['tuft_a', 0.42, 7, 21], ['tuft_b', 0.36, 6, 22], ['tuft_c', 0.46, 8, 23]].forEach(([n, R, k, sd], i) => piece(n, 120 + i * 5, (g) => {
  const pp = fluff(tuftPts(k, R, sd), 2.0, 1.5, { seeds: 0, lift: 0.1, k: 0.8 }), paint = pp[1];
  put(g, [pp[0], (P) => { paint(P); P.draw((q) => { q.fillStyle = C.seed; ell(q, 0.02, 0.7, 0.1, 0.065, 0.5 + i); q.fillStyle = rgba('#c9a070', 0.9); ell(q, 0, 0.72, 0.045, 0.03, 0.5 + i); }); }], -3 + i * 3, 4, 0, { ...FL, ppu: 130 });
  return {};
}));
piece('puff', 140, (g) => {
  const b = [[0, 3, 2.1, 2.0]]; for (let i = 0; i < 8; i++) { const a = i / 8 * 2 * PI + 0.3; b.push([Math.cos(a) * 1.75, 3 + Math.sin(a) * 1.7, 1.15, 1.1]); }
  put(g, fluff(b, 6.6, 6.2, { seeds: 9, seed: 5, lift: 0.14, bumps: 1 }), 0, -1, 0, FL); return {};
});

// ---- 5. the robot (origin: on the ground line under its middle; faces right) -------------------------------------------
const RX = 0, WB = [-1.8, 0.75], WF = [1.5, 0.75], DOME = { cx: -1.3, y0: 3.45, rx: 1.4, ry: 1.82, in: 0.2, floor: 3.74 }, NOZ = [3.85, 0.1];
const halfEll = (cx, y0, rx, ry, floor = y0, n = 40) => { const p = []; for (let i = 0; i <= n; i++) { const a = PI * i / n, x = cx + Math.cos(a) * rx, y = y0 + Math.sin(a) * ry; if (y >= floor) p.push([x, y]); } const xe = rx * Math.sqrt(Math.max(0, 1 - ((floor - y0) / ry) ** 2)); return [[cx + xe, floor], ...p, [cx - xe, floor]]; };
const TANK_IN = halfEll(DOME.cx, DOME.y0, DOME.rx - DOME.in, DOME.ry - DOME.in, DOME.floor);
piece('body', 200, (g) => {
  // the tank: a card ring (the glass is cut out), behind the body
  put(g, [halfEll(DOME.cx, DOME.y0, DOME.rx, DOME.ry), (P) => { P.fill('#f3efe2'); P.felt(0.4); P.innerShade(C.ink, { alpha: 0.2, blurPx: 6 }); }], RX, GY, 0, { ppu: 120, edge: 0.05, t: 0.06, holes: [TANK_IN] });
  put(g, drawn((q, ink) => { q.fillStyle = ink(C.coral); ell(q, 0, 0.2, 0.2); }, 0.6, 0.5), RX + DOME.cx, GY + DOME.y0 + DOME.ry - 0.12, 0, { ppu: 120, edge: 0.04, t: 0.06 });
  put(g, drawn((q, ink) => {
    q.fillStyle = ink(C.plum); limb(q, 1.45, 3.3, 1.55, 4.0, 1.85, 4.4, 0.13, 0.11); q.fillStyle = ink(C.coral); ell(q, 1.92, 4.52, 0.23);
    q.fillStyle = ink(C.teal); limb(q, 2.2, 2.25, 3.75, 3.0, 3.75, 1.25, 0.62, 0.56);
    q.strokeStyle = ink(C.tealD, 'print'); q.lineWidth = 0.07; q.lineCap = 'round';
    for (let i = 1; i < 9; i++) { const t = i / 9, a = P2.limbPoint(2.2, 2.25, 3.75, 3.0, 3.75, 1.25, t - 0.02), b = P2.limbPoint(2.2, 2.25, 3.75, 3.0, 3.75, 1.25, t + 0.02), dx = b[0] - a[0], dy = b[1] - a[1], l = Math.hypot(dx, dy), m = [(a[0] + b[0]) / 2, (a[1] + b[1]) / 2];
      q.strokeStyle = ink(C.tealD, 'print'); q.beginPath(); q.moveTo(m[0] - dy / l * 0.22, m[1] + dx / l * 0.22); q.lineTo(m[0] + dy / l * 0.22, m[1] - dx / l * 0.22); q.stroke(); }
    q.fillStyle = ink(C.coral); poly(q, [[3.32, 1.4], [4.18, 1.4], [4.62, 0.14], [3.0, 0.14]]);
    q.fillStyle = ink(C.coralD); rrect(q, 2.92, 0.08, 1.78, 0.3, 0.1);
    q.fillStyle = ink(C.cream); rrect(q, 3.24, 1.28, 1.02, 0.28, 0.1);
    q.fillStyle = ink(C.cream); rrect(q, DOME.cx - 1.62, 3.3, 3.24, 0.44, 0.18);                        // the tank's collar
    q.fillStyle = ink(C.yel); rrect(q, -3.15, 0.85, 5.75, 2.7, 1.15);
    q.fillStyle = ink(C.yelD); q.beginPath(); q.roundRect(-3.15, 0.85, 5.75, 0.8, [1.0, 1.0, 0, 0]); q.fill();
    q.fillStyle = ink(C.plum); q.beginPath(); for (const [x, y] of [WB, WF]) { q.moveTo(x + 0.98, 0.85); q.ellipse(x, y, 0.98, 0.98, 0, 0, PI); } q.fill();   // wheel arches
    q.fillStyle = ink(C.cream); q.beginPath(); E(q, 0.62, 2.55, 0.5, 0.52); E(q, 1.78, 2.55, 0.5, 0.52); q.fill();
    q.fillStyle = ink(C.ink, 'print'); ell(q, 0.74, 2.5, 0.24, 0.27); q.fillStyle = ink(C.ink, 'print'); ell(q, 1.9, 2.5, 0.24, 0.27);
    q.fillStyle = ink('#fff8e8', 'print'); ell(q, 0.82, 2.6, 0.08); q.fillStyle = ink('#fff8e8', 'print'); ell(q, 1.98, 2.6, 0.08);
    q.fillStyle = ink(C.pink, 'print'); ell(q, 0.2, 1.95, 0.2, 0.14); q.fillStyle = ink(C.pink, 'print'); ell(q, 2.2, 1.95, 0.18, 0.13);
    q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.085; q.beginPath(); q.ellipse(1.22, 2.02, 0.3, 0.2, 0, PI * 1.12, PI * 1.88); q.stroke();
    q.fillStyle = ink(C.plum, 'print'); for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) ell(q, -2.45 + i * 0.3, 2.1 + j * 0.3, 0.085);
    q.fillStyle = ink(C.tealD); ell(q, 2.3, 2.25, 0.34, 0.44);
  }, 9.8, 5.0), RX, GY, 0.08, { ppu: 120, edge: 0.055, t: 0.07 });
  const at = (p) => [RX + p[0], GY + p[1]];
  return { feet: at([0, 0]), noz: at(NOZ), wb: at(WB), wf: at(WF), fill: at([DOME.cx, DOME.floor]) };
});
piece('glass', 210, (g) => { put(g, [TANK_IN, (P) => { P.fill('#cfe6ee'); P.layer((q) => { q.save(); q.translate(DOME.cx - 0.5, 4.5); q.rotate(0.5); q.beginPath(); q.roundRect(-0.12, -0.5, 0.24, 1.0, 0.12); q.fill(); q.restore(); }, '#ffffff', { shadow: 0, shade: 0, lip: 0 }); }], RX, GY, 0, { ppu: 120, edge: 0, t: 0.03 }); return {}; });
piece('fill', 220, (g) => {
  const b = [[DOME.cx, 4.0, 1.3, 0.45], [DOME.cx - 0.55, 4.25, 0.72, 0.6], [DOME.cx + 0.5, 4.3, 0.74, 0.6], [DOME.cx - 0.25, 4.62, 0.7, 0.5], [DOME.cx + 0.3, 4.72, 0.6, 0.42]];
  const paint = fluff(b, 8, 6, { seeds: 5, seed: 4, lift: 0.1, k: 0.92, base: C.fluff2 })[1];
  put(g, [halfEll(DOME.cx, DOME.y0, DOME.rx - DOME.in - 0.03, DOME.ry - DOME.in - 0.03, DOME.floor), paint], RX, GY, 0, { ...FL, ppu: 120 }); return {};
});
piece('wheel', 230, (g) => { put(g, drawn((q, ink) => {
  q.fillStyle = ink(C.plum); ell(q, 0, 0.75, 0.75);
  q.fillStyle = ink(C.cream); ell(q, 0, 0.75, 0.47);
  q.fillStyle = ink(C.coral); q.beginPath(); for (let i = 0; i < 3; i++) { const a = PI / 2 + i * 2 * PI / 3; E(q, Math.cos(a) * 0.29, 0.75 + Math.sin(a) * 0.29, 0.1); } q.fill();
  q.fillStyle = ink(C.brassD); ell(q, 0, 0.75, 0.13); q.fillStyle = ink(C.brass, 'print'); ell(q, 0, 0.75, 0.1); q.fillStyle = ink('#fff3c8', 'print'); ell(q, -0.03, 0.78, 0.035);
}, 1.8, 1.6), 6, 0, 0, { ppu: 130, edge: 0.05, t: 0.07 }); return {}; });

// ---- 6. the courtyard (bg.png: everything that never moves, one render with its real shadows) --------------------------
const BG = { ppu: 66, edge: 0.07, t: 0.08 };
const S = (x, k, ph = 0) => Math.sin(2 * PI * k * x / 56 + ph);
const edgePts = (f, yBottom) => { const p = []; for (let x = -28; x <= 28.001; x += 0.2) p.push([x, f(x)]); p.push([28, yBottom], [-28, yBottom]); return p; };
const poplarT = (hh, c, cl, sd) => drawn((g, ink) => {
  g.fillStyle = ink(C.trunk); rrect(g, -0.17, 0, 0.34, 1.6, 0.08);
  const n = Math.round(hh / 1.25), L = [];
  g.fillStyle = ink(c); g.beginPath(); for (let i = 0; i < n; i++) { const t = i / (n - 1), rx = 1.2 * (1 - 0.6 * t * t), y = 1.5 + t * (hh - 2.3), x = (i % 2 ? 0.1 : -0.1); E(g, x, y + rx * 0.3, rx, rx * 1.05); L.push([x, y + rx * 0.3, rx]); } g.fill();
  g.fillStyle = ink(cl); L.forEach(([x, y, rx], i) => { leaf(g, x - rx * 0.35, y + rx * 0.05, rx * 0.62, 1.0 + 0.3 * ((i + sd) % 3), 0.34); if (rx > 0.8) leaf(g, x + rx * 0.3, y - rx * 0.35, rx * 0.5, 0.5, 0.34); });
}, 3.2, hh + 0.4);
const block = (w, h, c, roof, win, cols, rows, lit) => drawn((g, ink) => {
  g.fillStyle = ink(c); rrect(g, -w / 2, 0, w, h, 0.05);
  g.fillStyle = ink(roof); rrect(g, -w / 2 - 0.22, h - 0.12, w + 0.44, 0.55, 0.12);
  const gx = w / (cols + 0.6), gy = 1.15, cell = (k) => { g.beginPath(); for (let r = 0; r < rows; r++) for (let q = 0; q < cols; q++) if (((r * 5 + q * 3 + lit) % 4 === 0) === k) g.rect(-w / 2 + gx * (q + 0.55), h - 1.4 - r * gy, gx * 0.5, 0.62); g.fill(); };
  g.fillStyle = ink(win); cell(false); g.fillStyle = ink(C.cream); cell(true);
}, w + 1, h + 0.7);
const bushB = (c, cl) => drawn((g, ink) => {
  g.fillStyle = ink(c); g.beginPath(); E(g, 0, 0.4, 1.1, 0.8); E(g, -0.9, 0.25, 0.65, 0.55); E(g, 0.95, 0.27, 0.6, 0.55); g.rect(-1.3, 0, 2.6, 0.3); g.fill();
  g.fillStyle = ink(cl); for (const [x, y, a] of [[-0.45, 0.55, 1.0], [0.25, 0.7, 0.5], [0.85, 0.3, 0.3], [-0.95, 0.25, 1.3]]) leaf(g, x, y, 0.45, a, 0.34);
}, 3.4, 1.5);
const fLawn = (x) => -4.55 + 0.3 * S(x, 2, 0.6) + 0.14 * S(x, 5, 2), fPath = (x) => -6.25 + 0.03 * S(x, 6, 1);
piece('bg', 400, (g) => {
  put(g, [[[-27.5, -13.9], [27.5, -13.9], [27.5, 13.9], [-27.5, 13.9]], (P) => {
    P.draw((q) => { const gr = q.createLinearGradient(0, 13, 0, -4); gr.addColorStop(0, C.skyTop); gr.addColorStop(0.55, C.skyMid); gr.addColorStop(1, C.skyLow); q.fillStyle = gr; q.fillRect(-28, -14, 56, 28);
      const r = P2.rng(9); for (let i = 0; i < 40; i++) { const x = -27 + r() * 54, y = -6 + r() * 19, R = 2 + r() * 5, col = y > 3 ? (r() < 0.5 ? '#93c6e2' : '#bfe0ea') : (r() < 0.5 ? '#fdf3dc' : '#f8dcc0');
        const rg = q.createRadialGradient(x, y, 0, x, y, R); rg.addColorStop(0, rgba(col, 0.16)); rg.addColorStop(0.8, rgba(col, 0.1)); rg.addColorStop(1, rgba(col, 0)); q.fillStyle = rg; q.fillRect(x - R, y - R, 2 * R, 2 * R); } });
    P.felt(0.25); P.marks('dot', { color: '#fffaf0', alpha: 0.22, size: 0.012, density: 0.2 });
  }], 0, 0, 0, { ...BG, edge: 0 });
  const disc = (r, c, cl) => drawn((q, ink) => { q.fillStyle = ink(c); ell(q, 0, r, r); if (cl) { q.fillStyle = ink(cl); ell(q, 0, r, r * 0.74); } }, r * 2 + 0.4, r * 2 + 0.2, { finish: false });
  put(g, disc(2.9, '#f8eed2', null), 18.5, 8.3 - 2.9, 0.1, { ...BG, edge: 0.05, t: 0.05 });
  put(g, disc(1.9, C.sun, '#fbe5a2'), 18.5, 8.3 - 1.9, 0.2, BG);
  const far = (blobs, w, h) => puffCloud(blobs, w, h);
  put(g, far([[-2.2, 0.6, 1.4, 0.6], [-0.4, 1.0, 1.6, 0.95], [1.5, 0.75, 1.5, 0.7], [0, 0.45, 3.3, 0.45]], 7.6, 2.4), 3.5, 8.6, 0.1, { ...BG, t: 0.06 });
  put(g, far([[-1.2, 0.5, 1.1, 0.5], [0.4, 0.8, 1.3, 0.75], [0, 0.4, 2.2, 0.4]], 5.2, 2.0), -7.5, 5.4, 0.1, { ...BG, t: 0.06 });
  put(g, far([[-1.5, 0.5, 1.2, 0.5], [0.2, 0.85, 1.4, 0.8], [1.6, 0.5, 1.0, 0.5], [0, 0.4, 2.6, 0.4]], 6.0, 2.1), 11, 4.6, 0.1, { ...BG, t: 0.06 });
  // houses far away
  const HB = -5.2;
  put(g, block(7.5, 7.2, '#ecc4ac', '#cf8f7c', '#a9bdd6', 5, 4, 0), -20, HB, 0.3, BG);
  put(g, block(6.5, 5.6, '#f3e2c4', '#d9a37c', '#b4c4d8', 4, 3, 1), -10.6, HB, 0.25, BG);
  put(g, block(8.5, 8.0, '#e8b9ae', '#c5807a', '#a9b6d6', 6, 5, 2), 0.5, HB, 0.3, BG);
  put(g, block(6.2, 6.0, '#f1d9bc', '#d39a78', '#b4c4d8', 4, 4, 3), 10.4, HB, 0.25, BG);
  put(g, block(8, 7.4, '#ecc4ac', '#cf8f7c', '#a9bdd6', 5, 4, 1), 21, HB, 0.3, BG);
  // poplars
  [[-24.5, 8.6, 0], [-15.2, 7.2, 1], [-12.6, 9.4, 0], [-5.2, 8.2, 1], [4.6, 9.8, 0], [7.2, 7.4, 1], [15.2, 9.0, 0], [18, 7.0, 1], [25, 9.6, 0]].forEach(([x, hh, k], i) =>
    put(g, poplarT(hh, k ? C.pop2 : C.pop, k ? C.pop2L : C.popL, i), x, -5.0, 0.45 + 0.02 * (i % 3), BG));
  // the lawn
  put(g, [edgePts(fLawn, -13.9), (P) => {
    P.fill(C.lawn); P.felt(0.5);
    P.layer((q) => { q.beginPath(); q.moveTo(-28, -14); for (let x = -28; x <= 28; x += 0.2) q.lineTo(x, -5.5 + 0.2 * S(x, 3, 1) + 0.1 * S(x, 8, 0.4)); q.lineTo(28, -14); q.closePath(); q.fill(); }, C.lawnD, { light: LIT, shadow: 0.6, lip: 0.5 });
    P.layer((q) => { for (let i = 0; i < 16; i++) { const x = -26 + i * 3.4 + Math.sin(i * 5.1); for (let k = 0; k < 4; k++) leaf(q, x + (k - 1.5) * 0.4, fLawn(x) - 0.55 - 0.1 * (k % 2), 0.45, PI * (0.62 - 0.08 * k), 0.24); } }, C.lawnL, { light: LIT, depth: 0.6 });
    P.layer((q) => { for (let i = 0; i < 22; i++) ell(q, -27 + i * 2.5 + Math.sin(i * 3.7) * 0.8, -5.0 - 0.5 * ((i * 7) % 5) / 5, 0.12); }, C.yellow, { light: LIT, depth: 0.5 });
    P.marks('dot', { color: sh(C.lawn, -0.3), alpha: 0.15, size: 0.02, density: 0.5 }); P.marks('dot', { color: '#fffaf0', alpha: 0.18, size: 0.018, density: 0.4 });
  }], 0, 0, 0.6, BG);
  put(g, bushB(C.pop, C.popL), -22.5, fLawn(-22.5) - 0.3, 0.7, BG); put(g, bushB(C.pop2, C.pop2L), -1.5, fLawn(-1.5) - 0.3, 0.7, BG); put(g, bushB(C.pop, C.popL), 20.5, fLawn(20.5) - 0.3, 0.7, BG);
  // the paved path the robot drives on (its surface, behind the fluff)
  put(g, [edgePts(fPath, -13.9), (P) => {
    P.fill(C.pave); P.felt(0.5);
    P.layer((q) => { q.fillRect(-28, -6.55, 56, 0.2); }, C.paveL, { light: LIT, depth: 0.7 });
    P.draw((q) => { q.strokeStyle = rgba(C.paveD, 0.75); q.lineWidth = 0.06; q.lineCap = 'round'; for (let r = 0; r < 3; r++) { const y = -6.75 - r * 0.4; q.beginPath(); q.moveTo(-28, y - 0.2); q.lineTo(28, y - 0.2); q.stroke(); for (let x = -28 + (r % 2) * 0.8; x < 28; x += 1.6) { q.beginPath(); q.moveTo(x, y + 0.12); q.lineTo(x, y - 0.12); q.stroke(); } } });
    P.marks('dot', { color: sh(C.pave, -0.3), alpha: 0.16, size: 0.02, density: 0.5 }); P.marks('dot', { color: '#fffaf0', alpha: 0.18, size: 0.018, density: 0.4 });
  }], 0, 0, 0.8, BG);
  // the bench and the lamp post stand on the path's far edge
  put(g, drawn((q, ink) => {
    q.fillStyle = ink(C.plum); rrect(q, -1.9, 0, 0.2, 1.95, 0.06); q.fillStyle = ink(C.plum); rrect(q, 1.7, 0, 0.2, 1.95, 0.06);
    q.fillStyle = ink(C.wood); rrect(q, -2.35, 0.85, 4.7, 0.3, 0.1); q.fillStyle = ink(C.woodL); rrect(q, -2.35, 1.3, 4.7, 0.28, 0.1); q.fillStyle = ink(C.wood); rrect(q, -2.35, 1.7, 4.7, 0.28, 0.1);
  }, 5.2, 2.2), -17.5, fPath(0) - 0.1, 0.9, BG);
  put(g, drawn((q, ink) => {
    q.fillStyle = ink(C.plum); rrect(q, -0.09, 0, 0.18, 6.4, 0.05); q.fillStyle = ink(C.plum); rrect(q, -0.3, 0, 0.6, 0.5, 0.12);
    q.fillStyle = ink(C.lamp); ell(q, 0, 6.75, 0.5); q.fillStyle = ink(C.plum); rrect(q, -0.42, 7.1, 0.84, 0.2, 0.08); q.fillStyle = ink(C.plum); rrect(q, -0.3, 6.25, 0.6, 0.16, 0.06);
  }, 1.4, 7.5), 12.6, fPath(0) - 0.1, 0.9, BG);
  return {};
});

// ---- 7. ground.png: the front face of the ground (kerb stones on soil), drawn over the heaps ---------------------------
piece('ground', 500, (g) => {
  put(g, [[[-27.5, GY], [27.5, GY], [27.5, -13.9], [-27.5, -13.9]], (P) => {
    P.fill(C.soilD); P.felt(0.5);
    const band = (q, dy, a1, k1, a2, k2) => { q.beginPath(); q.moveTo(-28, GY + 1); for (let x = -28; x <= 28; x += 0.2) q.lineTo(x, GY - dy - a1 * S(x, k1, 0.7) - a2 * S(x, k2, 2)); q.lineTo(28, GY + 1); q.closePath(); q.fill(); };
    P.layer((q) => band(q, 3.9, 0.3, 2, 0.14, 7), C.soil, { light: LIT, depth: 1.1 });
    P.layer((q) => band(q, 2.5, 0.22, 3, 0.1, 8), C.soilL, { light: LIT, depth: 1.1 });
    P.layer((q) => { for (let i = 0; i < 17; i++) ell(q, -26 + i * 3.3 + Math.sin(i * 4.3), GY - 2.0 - 2.6 * ((i * 7) % 10) / 10, 0.3 + 0.25 * ((i * 3) % 4) / 3, 0.2 + 0.1 * (i % 3) / 2, 0.2 * Math.sin(i)); }, C.stone, { light: LIT, depth: 0.8 });
    P.layer((q) => { q.fillRect(-28, GY - 1.12, 56, 1.2); }, C.kerbD, { light: LIT, depth: 0.8 });
    P.layer((q) => { for (let x = -28.6; x < 28; x += 4.1) rrect(q, x, GY - 1.0, 3.95, 1.0, 0.16); }, C.kerb, { light: LIT, depth: 0.9 });
    P.marks('dot', { color: sh(C.soil, -0.35), alpha: 0.18, size: 0.02, density: 0.5 }); P.marks('dot', { color: '#fffaf0', alpha: 0.2, size: 0.018, density: 0.4 });
  }], 0, 0, 0, { ...BG, folds: ['top'] });
  return { top: [0, GY] };
});

H.setHero(H.popup(null, null, { node: new THREE.Group(), height: 0.1, x: 0, z: 0, yaw: 0 }));   // no hero here: an empty handle
H.start();

// ---- 8. jobs -------------------------------------------------------------------------------------------------------
const pc = window.__papercraft;
const settle = () => { for (const h of H.hinges) { h.swayAmp = 0; h.reset(1); } pc.step(1 / 60); };
const save = (name) => post('/save?name=' + encodeURIComponent(name), H.renderer.domElement.toDataURL('image/png'));
const px = (bx, by) => { const q = new THREE.Vector3(bx, 0.04, -by).project(H.camera); return [+((q.x * 0.5 + 0.5) * FW).toFixed(2), +((1 - (q.y * 0.5 + 0.5)) * FH).toFixed(2)]; };
const only = (names) => { for (const [n, p] of Object.entries(PIECES)) p.g.visible = names.includes(n); };
async function job() {
  log(`build ${pc.buildMs} ms, frame ${pc.frame.w}x${pc.frame.h}, print x${pc.frame.printScale}`);
  const names = Q.get('only') ? Q.get('only').split(',') : Object.keys(PIECES), meta = { frame: [FW, FH], pieces: {} };
  for (const c of ['B', 'W']) { H.scene.background = new THREE.Color(c === 'W' ? 0xffffff : 0x000000); only([]); settle(); await save(`raw/${c}0.png`); }
  for (const n of names) {
    only([n]); const a = {}; for (const [k, v] of Object.entries(PIECES[n].anchors)) a[k] = px(v[0], v[1]); meta.pieces[n] = a;
    if (n === 'bg') { settle(); await save('raw/bg.png'); continue; }
    for (const c of ['B', 'W']) { H.scene.background = new THREE.Color(c === 'W' ? 0xffffff : 0x000000); settle(); await save(`raw/${c}_${n}.png`); }
  }
  await post('/save?name=raw/meta.json', JSON.stringify(meta));
  await post('/done', '');
}
if (Q.has('job')) job();
