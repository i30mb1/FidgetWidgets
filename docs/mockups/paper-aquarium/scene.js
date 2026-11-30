// paper-aquarium / scene.js: the art of the aquarium widget, 4x2, 520x260 units, rendered 1560x780.
// The same paper theatre and tooling as docs/mockups/paper-fluff (kit in lib/, harness.js without the idle camera sway).
//
// PAPER SPEC
// BRIEF     a fish tank seen through its front glass, as a paper theatre: bands of blue card for the water (lighter at
//           the top), a speckled sand bed, muted far rocks and weed; in front the things to tap, each in its own loud
//           colour: a gold-banded chest, a coral snail, lime kelp, a magenta plant, a yellow lamp with a pull chain.
// SUBJECT   four fish that differ at a glance: an orange clownfish, a long pink wrasse, a round yellow puffer, a tall
//           cream angelfish; tails pinned with brass brads. The easter egg: a giant layered paper eye.
// PALETTE   water #1e5a8c .. #62b3d2 (night #0c1a3c .. #1f3c6e), sand #ecd5a0, warm fish against the blue, ink #3b2a2a.
// LIGHT     warm key from the upper left. LENS: straight down, fov 3 (near-orthographic), no blur / haze / vignette.
// LAYOUT    1 board unit = 10 widget units = 30 px; sand line y = 220 units (board y -9), water surface y = 20 units.
// BANNED    gloss, white, black, grey shadows, thin lines, sticker halos.
//
// URL: ?job=export (bg and night as whole renders; every sprite over black and over white into raw/, for tools/build.py)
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
  cream: '#f7ecd2', ink: '#3b2a2a', pink: '#ee9a94', red: '#d8473d', redD: '#b53631', brass: '#d9a441', brassD: '#96671f', plum: '#4a3b52',
  gold: '#f3c64e', wood: '#a8643c', woodD: '#7a4428', woodL: '#bb7748', coral: '#e8604a', snail: '#f6dc8a', lamp: '#fff0b0', yel: '#f0b83e',
  leak: '#4a5a9a',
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

const SAND = -9.0, SURF = 11.0;                         // sandY = 660 px, waterY = 60 px on the board
const LO = { light: LIT, depth: 0.7 };
/** One cut outline traced from sil(g), printed by paint(P): layers laid inside it are clipped to the cut. */
const cutout = (sil, w, h, paint, shade = 0.26) => [P2.fromDrawing(sil, { w, h, res: 90, simplify: 0.6 }), (P) => { paint(P); P.marks('dot', { color: '#2a1608', alpha: 0.1, size: 0.025, density: 0.4 }); if (shade) P.innerShade('#2a2040', { alpha: shade, blurPx: 8 }); }];
const fillE = (g, list) => { g.beginPath(); for (const e of list) E(g, ...e); g.fill(); };
const face = (P, ex, ey, r, mx, my, ring = null) => {
  if (ring) P.layer((g) => ell(g, ex, ey, r * 1.22), ring, LO);
  P.layer((g) => ell(g, ex, ey, r), '#fffaf0', LO);
  P.draw((g) => { g.fillStyle = C.ink; ell(g, ex + r * 0.18, ey - r * 0.05, r * 0.58, r * 0.62); g.fillStyle = '#ffffff'; ell(g, ex + r * 0.36, ey + r * 0.2, r * 0.2);
    g.strokeStyle = C.ink; g.lineWidth = 0.08; g.lineCap = 'round'; g.beginPath(); g.ellipse(mx - 0.32, my, 0.24, 0.16, 0, PI * 1.15, PI * 1.95); g.stroke();
    g.fillStyle = rgba(C.pink, 0.9); ell(g, ex - r * 0.5, ey - r * 1.3, 0.17, 0.12); });
};
const bradP = (P, x, y, r = 0.13) => { P.layer((g) => ell(g, x, y, r), C.brassD, LO); P.draw((g) => { g.fillStyle = C.brass; ell(g, x, y, r * 0.76); g.fillStyle = '#fff3c8'; ell(g, x - r * 0.24, y + r * 0.26, r * 0.3); }); };
const SP = { ppu: 120, edge: 0.055, t: 0.07 };

// ---- 4. the fish (facing right; body and tail are separate cards, the tail wags about the brad) ------------------------
const FISH = {
  fish1: {   // a clownfish: orange oval, cream bands
    w: 4.6, h: 3.6, c: [0, 1.7], m: [1.88, 1.6], p: [-1.7, 1.7],
    sil: (g) => { fillE(g, [[0, 1.7, 1.9, 1.25], [-0.2, 2.85, 1.0, 0.5], [-0.3, 0.55, 0.7, 0.4]]); },
    paint: (P) => { P.fill('#f0822e'); P.felt(0.5);
      P.layer((g) => ell(g, 0.2, 1.15, 1.6, 0.6), '#f8a455', { ...LO, shadow: 0.4 });
      P.layer((g) => { g.fillRect(-0.2, 0, 0.62, 4); g.fillRect(-1.5, 0, 0.46, 4); }, '#fff6e2', LO);
      P.layer((g) => leaf(g, 0.75, 1.35, 0.8, PI * 1.15, 0.36), '#d8601e', LO);
      face(P, 1.15, 1.98, 0.42, 1.88, 1.52); bradP(P, -1.55, 1.7); },
    tw: 2.4, th: 2.2, tp: [0.45, 1.1],
    tsil: (g) => { poly(g, [[0.75, 1.4], [-0.75, 2.05], [-0.5, 1.1], [-0.75, 0.15], [0.75, 0.8]]); },
    tpaint: (P) => { P.fill('#f0822e'); P.felt(0.5); P.layer((g) => poly(g, [[-0.2, 2.2], [-1, 2.2], [-0.72, 1.1], [-1, 0], [-0.2, 0], [0.02, 1.1]]), '#fff6e2', LO); },
  },
  fish2: {   // a long wrasse: pink with a yellow belly and a forked tail
    w: 6.0, h: 2.2, c: [0, 0.95], m: [2.62, 0.9], p: [-2.3, 0.92],
    sil: (g) => { fillE(g, [[0, 0.92, 2.5, 0.72], [1.6, 0.95, 1.05, 0.8], [-0.5, 1.5, 1.5, 0.36]]); },
    paint: (P) => { P.fill('#e8507c'); P.felt(0.5);
      P.layer((g) => ell(g, 0.3, 0.38, 2.6, 0.48), '#fbe07a', { ...LO, shadow: 0.4 });
      P.layer((g) => { g.beginPath(); g.roundRect(-2.2, 0.98, 3.0, 0.2, 0.1); g.fill(); }, '#3b3a6e', LO);
      P.layer((g) => fillE(g, [[-0.5, 1.72, 1.45, 0.2]]), '#b8345e', LO);
      face(P, 1.82, 1.18, 0.36, 2.6, 0.82); bradP(P, -2.2, 0.92, 0.12); },
    tw: 3.0, th: 2.6, tp: [0.85, 1.3],
    tsil: (g) => { leaf(g, 1.1, 1.3, 2.3, PI * 0.86, 0.26); leaf(g, 1.1, 1.3, 2.3, PI * 1.14, 0.26); ell(g, 0.85, 1.3, 0.34); },
    tpaint: (P) => { P.fill('#c93c6a'); P.felt(0.5); P.layer((g) => { leaf(g, 0.7, 1.42, 1.5, PI * 0.86, 0.14); leaf(g, 0.7, 1.18, 1.5, PI * 1.14, 0.14); }, '#fbe07a', LO); },
  },
  fish3: {   // a small round puffer: yellow with spots
    w: 3.6, h: 3.2, c: [0, 1.45], m: [1.55, 1.3], p: [-1.25, 1.45],
    sil: (g) => { fillE(g, [[0, 1.45, 1.4, 1.35], [-0.1, 2.82, 0.5, 0.26], [1.38, 1.3, 0.2, 0.22]]); },
    paint: (P) => { P.fill('#f6cc3e'); P.felt(0.5);
      P.layer((g) => ell(g, 0.1, 0.78, 1.25, 0.7), '#fff3cf', { ...LO, shadow: 0.4 });
      P.layer((g) => fillE(g, [[-0.6, 2.1, 0.17], [-0.95, 1.55, 0.14], [-0.3, 1.65, 0.13], [-0.15, 2.4, 0.13], [-0.75, 1.1, 0.12]]), '#d8742a', LO);
      P.layer((g) => leaf(g, 0.2, 1.25, 0.6, PI * 1.2, 0.4), '#e8a02c', LO);
      face(P, 0.62, 1.82, 0.46, 1.52, 1.22); bradP(P, -1.15, 1.45, 0.12); },
    tw: 1.8, th: 1.6, tp: [0.45, 0.8],
    tsil: (g) => { poly(g, [[0.7, 1.0], [-0.35, 1.45], [-0.6, 0.8], [-0.35, 0.15], [0.7, 0.6]]); },
    tpaint: (P) => { P.fill('#e8a02c'); P.felt(0.5); P.layer((g) => poly(g, [[-0.05, 1.6], [-0.7, 1.6], [-0.7, 0], [-0.05, 0], [0.1, 0.8]]), '#fff3cf', LO); },
  },
  fish4: {   // an angelfish: tall fins, cream with plum bands
    w: 4.2, h: 5.2, c: [0, 2.55], m: [1.74, 2.45], p: [-1.35, 2.55],
    sil: (g) => { fillE(g, [[0, 2.55, 1.5, 1.45], [1.4, 2.45, 0.36, 0.3]]); poly(g, [[-1.0, 3.3], [-1.35, 5.05], [0.7, 3.6]]); poly(g, [[-1.0, 1.8], [-1.35, 0.05], [0.7, 1.5]]); },
    paint: (P) => { P.fill('#f8f0dc'); P.felt(0.5);
      P.layer((g) => { g.fillRect(-0.05, 0, 0.42, 6); g.fillRect(-0.95, 0, 0.42, 6); }, '#3b3a6e', LO);
      P.layer((g) => { poly(g, [[-1.5, 5.2], [-1.5, 4.25], [-0.4, 4.25], [-0.9, 5.2]]); poly(g, [[-1.5, -0.1], [-1.5, 0.85], [-0.4, 0.85], [-0.9, -0.1]]); }, C.coral, LO);
      P.layer((g) => leaf(g, 0.55, 2.2, 0.7, PI * 1.25, 0.36), '#f0b83e', LO);
      face(P, 0.9, 2.8, 0.38, 1.72, 2.36, '#f0b83e'); bradP(P, -1.25, 2.55, 0.12); },
    tw: 2.4, th: 2.4, tp: [0.55, 1.2],
    tsil: (g) => { poly(g, [[0.8, 1.42], [-0.7, 2.2], [-0.45, 1.2], [-0.7, 0.2], [0.8, 0.98]]); },
    tpaint: (P) => { P.fill('#f8f0dc'); P.felt(0.5); P.layer((g) => poly(g, [[-0.25, 2.4], [-1, 2.4], [-0.7, 1.2], [-1, 0], [-0.25, 0], [-0.02, 1.2]]), C.coral, LO); },
  },
};
Object.entries(FISH).forEach(([n, f], i) => {
  const X = -18 + i * 9, Y = 0;
  piece(n + '_body', 100 + i * 10, (g) => { put(g, cutout(f.sil, f.w + 0.4, f.h + 0.2, f.paint), X, Y, 0, SP); return { c: [X + f.c[0], Y + f.c[1]], m: [X + f.m[0], Y + f.m[1]], p: [X + f.p[0], Y + f.p[1]] }; });
  piece(n + '_tail', 105 + i * 10, (g) => { put(g, cutout(f.tsil, f.tw + 0.4, f.th + 0.2, f.tpaint), X + f.p[0] - f.tp[0], Y + f.p[1] - f.tp[1], 0, SP); return { p: [X + f.p[0], Y + f.p[1]] }; });
});

// ---- 5. the things to tap: chest, snail, two plants, the lamp ---------------------------------------------------------------
const CX = 4, LID_Y = 1.85, HINGE = [-2.85, LID_Y];
piece('chest_base', 200, (g) => { put(g, drawn((q, ink) => {
  q.fillStyle = ink(C.plum); rrect(q, -2.55, 1.5, 5.1, 0.75, 0.1);
  q.fillStyle = ink(C.gold); fillE(q, [[-1.5, 2.2, 0.42, 0.34], [-0.6, 2.32, 0.46, 0.38], [0.4, 2.26, 0.44, 0.36], [1.35, 2.2, 0.42, 0.34]]);
  q.fillStyle = ink(C.wood); rrect(q, -2.8, 0, 5.6, 2.0, 0.16);
  q.fillStyle = ink(C.woodD); rrect(q, -2.8, 0.82, 5.6, 0.16, 0);
  q.fillStyle = ink(C.gold); q.beginPath(); q.rect(-2.05, 0, 0.5, 2.0); q.rect(1.55, 0, 0.5, 2.0); q.fill();
  q.fillStyle = ink(C.gold); rrect(q, -2.8, 0, 5.6, 0.3, 0.1);
  q.fillStyle = ink(C.gold); rrect(q, -0.48, 1.0, 0.96, 0.95, 0.18);
  q.fillStyle = ink(C.ink, 'print'); ell(q, 0, 1.55, 0.14); q.fillStyle = ink(C.ink, 'print'); rrect(q, -0.06, 1.2, 0.12, 0.3, 0);
  q.fillStyle = ink('#fff3c8', 'print'); for (const x of [-1.8, 1.8]) for (const y of [0.55, 1.5]) ell(q, x, y, 0.08);
}, 6.2, 2.9), CX, SAND, 0, SP); return {}; });
piece('chest_lid', 210, (g) => { put(g, cutout((q) => { q.beginPath(); q.moveTo(2.9, 0.5); q.ellipse(0, 0.5, 2.9, 1.2, 0, 0, PI); q.rect(-2.9, 0, 5.8, 0.52); q.fill(); }, 6.4, 1.9, (P) => {
  P.fill(C.woodL); P.felt(0.5);
  P.layer((q) => { q.fillRect(-3, 0.95, 6, 0.14); }, C.woodD, LO);
  P.layer((q) => { q.beginPath(); q.rect(-2.05, 0, 0.5, 2); q.rect(1.55, 0, 0.5, 2); q.rect(-3, 0, 6, 0.3); q.fill(); }, C.gold, LO);
  P.layer((q) => ell(q, 0, 0.2, 0.3), C.gold, LO);
  P.draw((q) => { q.fillStyle = '#fff3c8'; for (const x of [-1.8, 1.8]) ell(q, x, 1.0, 0.08); });
}), CX, SAND + LID_Y, 0.1, SP); return { hinge: [CX + HINGE[0], SAND + HINGE[1]] }; });
const SNX = -4;
piece('snail_shell', 220, (g) => { put(g, cutout((q) => { ell(q, 0, 1.0, 0.98); }, 2.4, 2.2, (P) => {
  P.fill(C.coral); P.felt(0.5);
  P.layer((q) => ell(q, -0.05, 0.98, 0.72), '#f6a08a', LO); P.layer((q) => ell(q, 0.02, 0.95, 0.48), C.coral, LO); P.layer((q) => ell(q, -0.02, 0.96, 0.24), '#fff3cf', LO);
}), SNX, SAND + 0.12, 0.1, SP); return { base: [SNX, SAND] }; });
piece('snail_body', 225, (g) => { put(g, drawn((q, ink) => {
  q.fillStyle = ink(C.snail); limb(q, 1.15, 0.6, 1.35, 1.2, 1.6, 1.55, 0.14, 0.12); q.fillStyle = ink(C.snail); limb(q, 0.85, 0.6, 0.9, 1.2, 1.0, 1.6, 0.14, 0.12);
  q.fillStyle = ink(C.snail); fillE(q, [[1.63, 1.6, 0.16], [1.02, 1.66, 0.16]]);
  q.fillStyle = ink(C.snail); q.beginPath(); q.roundRect(-1.5, 0, 3.1, 0.52, [0.2, 0.26, 0.26, 0.4]); q.fill();
  q.fillStyle = ink(C.snail); ell(q, 1.15, 0.52, 0.52, 0.5);
  q.fillStyle = ink(C.ink, 'print'); ell(q, 1.66, 1.6, 0.075); q.fillStyle = ink(C.ink, 'print'); ell(q, 1.05, 1.66, 0.075);
  q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.07; q.lineCap = 'round'; q.beginPath(); q.ellipse(1.35, 0.5, 0.17, 0.12, 0, PI * 1.15, PI * 1.9); q.stroke();
  q.fillStyle = ink(C.pink, 'print'); ell(q, 1.0, 0.42, 0.12, 0.09);
}, 3.8, 2.0), SNX + 0.1, SAND, 0, SP); return {}; });
const PA = [-14, SAND - 0.3], PB = [19.3, SAND - 0.3];
piece('plant_a', 230, (g) => { put(g, drawn((q, ink) => {      // kelp: tall bright ribbons
  const R = [[-0.5, -1.9, 4.5, -0.6, 8.0, 0.95, '#3f9f5a'], [0.4, 2.0, 3.5, 1.0, 6.6, 0.9, '#4fae5e'], [-0.1, -0.9, 5.5, 0.5, 9.6, 1.0, '#8fd05a'], [0.2, 1.6, 2.5, 2.0, 4.6, 0.8, '#a8dc6a'], [-0.3, -1.4, 2.0, -1.7, 3.6, 0.75, '#8fd05a']];
  for (const [x0, cx, cy, x1, y1, w, c] of R) { q.fillStyle = ink(c); limb(q, x0, 0, cx, cy, x1, y1, w, w * 0.45); }
  q.strokeStyle = ink('#2f7f4a', 'print'); q.lineWidth = 0.07; q.lineCap = 'round';
  for (const [x0, cx, cy, x1, y1] of R) { q.strokeStyle = ink('#2f7f4a', 'print'); q.beginPath(); q.moveTo(x0, 0.3); q.quadraticCurveTo(cx, cy, x1, y1 - 0.5); q.stroke(); }
  q.fillStyle = ink('#3f9f5a'); rrect(q, -0.9, 0, 1.8, 0.4, 0.15);
}, 5.4, 10.2), PA[0], PA[1], 0, { ppu: 100, edge: 0.06, t: 0.07 }); return { root: PA }; });
piece('plant_b', 240, (g) => { put(g, drawn((q, ink) => {      // a magenta plant: a fan of broad leaves
  const Lf = [[0.84, 5.2, '#b83a86'], [0.16, 5.0, '#b83a86'], [0.68, 7.0, '#d94f9c'], [0.32, 6.6, '#e0559e'], [0.5, 8.0, '#f08abe']];
  for (const [a, L, c] of Lf) { q.fillStyle = ink(c); leaf(q, 0, 0.1, L, PI * a, 0.24); }
  for (const [a, L] of Lf) { q.fillStyle = ink('#f8c6e0', 'print'); leaf(q, Math.cos(PI * a) * L * 0.2, 0.1 + Math.sin(PI * a) * L * 0.2, L * 0.6, PI * a, 0.035); }
  q.fillStyle = ink('#8a2f6e'); rrect(q, -0.8, 0, 1.6, 0.42, 0.15);
}, 9.6, 8.4), PB[0], PB[1], 0, { ppu: 100, edge: 0.06, t: 0.07 }); return { root: PB }; });
piece('lamp', 250, (g) => { put(g, drawn((q, ink) => {
  q.fillStyle = ink(C.plum); rrect(q, 3.3, 0.55, 0.1, 1.2, 0.04); q.fillStyle = ink(C.coral); ell(q, 3.35, 0.4, 0.26);            // the pull chain
  q.fillStyle = ink(C.plum); rrect(q, -0.1, 3.6, 0.2, 1.6, 0.05);
  q.fillStyle = ink(C.lamp); ell(q, 0, 1.75, 0.95, 0.85);
  q.fillStyle = ink(C.yel); poly(q, [[-4.4, 1.6], [4.4, 1.6], [2.5, 3.45], [-2.5, 3.45]]);
  q.fillStyle = ink(C.cream); q.beginPath(); for (let i = 0; i < 8; i++) E(q, -3.85 + i * 1.1, 1.62, 0.55, 0.36); q.fill();
  q.fillStyle = ink(C.coral); poly(q, [[-3.25, 2.72], [3.25, 2.72], [2.95, 3.02], [-2.95, 3.02]]);
  q.fillStyle = ink(C.plum); rrect(q, -0.9, 3.4, 1.8, 0.42, 0.14);
}, 9.4, 5.4), 15, 13.3 - 5.0, 0, { ppu: 100, edge: 0.06, t: 0.07 }); return {}; });

// ---- 6. small things and the easter egg's eye -------------------------------------------------------------------------------
piece('food', 300, (g) => { put(g, drawn((q, ink) => { q.fillStyle = ink('#b8642c'); ell(q, 0, 0.35, 0.36, 0.33); q.fillStyle = ink('#e09a4a'); ell(q, -0.05, 0.4, 0.2, 0.17); }, 1.0, 0.8, { finish: false }), -6, 6, 0, { ppu: 140, edge: 0.04, t: 0.06 }); return {}; });
piece('bubble', 310, (g) => { put(g, cutout((q) => ell(q, 0, 0.6, 0.6), 1.5, 1.3, (P) => { P.fill('#d6eef6');
  P.layer((q) => ell(q, 0.03, 0.57, 0.47), '#bfe2ee', { ...LO, shadow: 0, shade: 0, lip: 0 }); P.layer((q) => ell(q, -0.2, 0.82, 0.14, 0.11, 0.6), '#ffffff', { ...LO, shadow: 0 }); P.draw((q) => { q.fillStyle = 'rgba(255,255,255,0.8)'; ell(q, 0.22, 0.36, 0.06); });
}, 0), -3, 6, 0, { ppu: 140, edge: 0, t: 0.05 }); return {}; });
piece('heart', 320, (g) => { const hp = (q, s) => { q.beginPath(); q.moveTo(0, 0.08 + (1 - s) * 0.6); q.bezierCurveTo(-1.5 * s, 0.75, -0.75 * s, 1.75 * s + (1 - s) * 0.7, 0, 1.12 * s + (1 - s) * 0.72); q.bezierCurveTo(0.75 * s, 1.75 * s + (1 - s) * 0.7, 1.5 * s, 0.75, 0, 0.08 + (1 - s) * 0.6); q.fill(); };
  put(g, drawn((q, ink) => { q.fillStyle = ink(C.red); hp(q, 1); q.fillStyle = ink('#f08a8a'); hp(q, 0.55); }, 2.0, 1.6, { finish: false }), 0, 6, 0, { ppu: 140, edge: 0.04, t: 0.06 }); return {}; });
piece('eye', 330, (g) => {
  const disc = (r, c, z, o = {}) => put(g, [Array.from({ length: 96 }, (_, i) => [Math.cos(i / 96 * 2 * PI) * r, Math.sin(i / 96 * 2 * PI) * r]), o.paint || ((P) => { P.fill(c); P.felt(0.5); P.innerShade('#1a1430', { alpha: 0.3, blurPx: 14 }); })], o.x || 0, o.y || 0, z, { ppu: 60, edge: o.edge ?? 0.09, t: 0.1 });
  disc(7.5, '#1c2450', 0);
  disc(6.7, '#fbf3e0', 0.14, { paint: (P) => { P.fill('#fbf3e0'); P.felt(0.5); P.innerShade('#3a2a6a', { alpha: 0.42, blurPx: 26 }); P.draw((q) => { q.strokeStyle = rgba(C.coral, 0.5); q.lineWidth = 0.1; q.lineCap = 'round'; for (const [a, l] of [[2.6, 1.5], [3.5, 1.2], [0.3, 1.3], [5.6, 1.1]]) { q.beginPath(); q.moveTo(Math.cos(a) * 6.5, Math.sin(a) * 6.5); q.quadraticCurveTo(Math.cos(a + 0.1) * 5.8, Math.sin(a + 0.1) * 5.8, Math.cos(a) * (6.5 - l), Math.sin(a) * (6.5 - l)); q.stroke(); } }); } });
  disc(4.7, '#167f86', 0.28);
  put(g, [Array.from({ length: 160 }, (_, i) => { const a = i / 160 * 2 * PI, r = 3.95 + 0.3 * Math.pow(Math.abs(Math.sin(a * 9)), 0.8); return [Math.cos(a) * r, Math.sin(a) * r]; }), (P) => { P.fill('#f0b83e'); P.felt(0.5);
    P.layer((q) => { for (let i = 0; i < 18; i++) leaf(q, Math.cos(i / 18 * 2 * PI) * 1.9, Math.sin(i / 18 * 2 * PI) * 1.9, 1.7, i / 18 * 2 * PI, 0.2); }, '#f8d877', LO); }], 0, 0, 0.42, { ppu: 60, edge: 0.09, t: 0.1 });
  disc(2.9, '#e8604a', 0.56);
  disc(2.05, '#1a1426', 0.7);
  disc(0.82, '#ffffff', 0.84, { x: -1.25, y: 1.4, edge: 0, paint: (P) => P.fill('#ffffff') });
  disc(0.36, '#ffffff', 0.84, { x: 1.1, y: -1.2, edge: 0, paint: (P) => P.fill('#ffffff') });
  return {};
});
// ---- 6b. the things that arrive day by day (docs/mockups/aquarium-daily-contract.md): one card each, rendered in place ----
const U = (ux, uy) => [(ux - 260) / 10, (130 - uy) / 10];
const eyes = (q, ink, pts, r = 0.1) => { for (const [x, y] of pts) { q.fillStyle = ink(C.ink, 'print'); ell(q, x, y, r, r * 1.1); q.fillStyle = ink('#ffffff', 'print'); ell(q, x + r * 0.3, y + r * 0.35, r * 0.32); } };
const smile = (q, ink, x, y, w = 0.2) => { q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.07; q.lineCap = 'round'; q.beginPath(); q.ellipse(x, y, w, w * 0.6, 0, PI * 1.15, PI * 1.85); q.stroke(); };
const daily = (name, seed, at, anchor, pp, o = {}) => piece('day_' + name, seed, (g) => { put(g, pp, at[0] - anchor[0], at[1] - anchor[1], 0, { ...SP, ...o }); return { a: at }; });
daily('starfish', 600, U(150, 240), [0, 0], drawn((q, ink) => {
  const st = (R, k) => { q.beginPath(); for (let i = 0; i < 10; i++) { const a = PI / 2 + i * PI / 5, r = i % 2 ? R * k : R; q.lineTo(Math.cos(a) * r, 1.25 + Math.sin(a) * r); } q.closePath(); q.fill(); };
  q.fillStyle = ink('#f59a2e'); st(1.3, 0.5); for (let i = 0; i < 5; i++) { const a = PI / 2 + i * 2 * PI / 5; q.fillStyle = ink('#f59a2e'); ell(q, Math.cos(a) * 1.12, 1.25 + Math.sin(a) * 1.12, 0.24); }
  q.fillStyle = ink('#fbc566'); st(0.8, 0.52);
  for (let i = 0; i < 5; i++) { const a = PI / 2 + i * 2 * PI / 5; q.fillStyle = ink('#fff3cf', 'print'); ell(q, Math.cos(a) * 0.98, 1.25 + Math.sin(a) * 0.98, 0.09); }
  eyes(q, ink, [[-0.2, 1.38], [0.22, 1.38]], 0.09); smile(q, ink, 0.01, 1.2, 0.16);
}, 3.2, 2.8));
daily('jellyfish', 610, U(58, 122), [0, 2.6], drawn((q, ink) => {
  [[-0.85, -0.3, 0.3], [-0.3, 0.25, 0.05], [0.3, -0.25, 0.4], [0.85, 0.3, 0.2]].forEach(([x, b, y1], i) => { q.fillStyle = ink(i % 2 ? '#f2a8cf' : '#d99be8'); limb(q, x, 2.2, x + b, 1.3, x - b * 0.6, y1 + 0.15, 0.3, 0.16); });
  q.fillStyle = ink('#f8cfe6'); q.beginPath(); q.moveTo(1.3, 2.1); q.ellipse(0, 2.1, 1.3, 1.45, 0, 0, PI); q.closePath(); q.fill();
  q.fillStyle = ink('#e6a2d2'); q.beginPath(); for (let i = 0; i < 4; i++) E(q, -0.97 + i * 0.65, 2.12, 0.34, 0.22); q.fill();
  q.fillStyle = ink('#ffffff', 'print'); ell(q, -0.55, 3.05, 0.3, 0.16, 0.5);
  eyes(q, ink, [[-0.32, 2.72], [0.36, 2.72]], 0.11); smile(q, ink, 0.02, 2.5, 0.16);
}, 3.0, 3.8));
daily('crab', 620, U(356, 228), [0, 0], drawn((q, ink) => {
  for (const s of [-1, 1]) { for (let i = 0; i < 3; i++) { q.fillStyle = ink('#c93c30'); limb(q, s * 0.6, 0.6, s * (1.0 + i * 0.12), 0.75 - i * 0.12, s * (1.12 + i * 0.1), 0.05, 0.2, 0.13); }
    q.fillStyle = ink('#c93c30'); limb(q, s * 0.75, 0.95, s * 1.25, 1.1, s * 1.05, 1.6, 0.22, 0.2);
    q.fillStyle = ink('#e8503e'); q.beginPath(); q.moveTo(s * 1.05, 1.75); q.arc(s * 1.05, 1.75, 0.36, PI * (s > 0 ? 0.62 : 0.38), PI * (s > 0 ? 0.62 : 0.38) + 2 * PI * 0.86, false); q.closePath(); q.fill();
    q.fillStyle = ink('#e8503e'); limb(q, s * 0.3, 1.1, s * 0.34, 1.4, s * 0.36, 1.55, 0.12, 0.1); }
  q.fillStyle = ink('#e8503e'); ell(q, 0, 0.75, 0.95, 0.62);
  q.fillStyle = ink('#f47a62'); ell(q, -0.05, 0.9, 0.6, 0.3);
  q.fillStyle = ink('#fffaf0'); fillE(q, [[-0.36, 1.62, 0.2], [0.36, 1.62, 0.2]]);
  eyes(q, ink, [[-0.33, 1.6], [0.39, 1.6]], 0.1); smile(q, ink, 0, 0.62, 0.2);
}, 3.2, 2.4));
daily('castle', 630, U(62, 219), [0, 0], drawn((q, ink) => {
  const st = '#e9b48c', stD = '#cf9670', stL = '#f6cfa8';
  q.fillStyle = ink(C.plum); rrect(q, -0.06, 5.0, 0.12, 1.0, 0.03); q.fillStyle = ink(C.red); poly(q, [[0.06, 5.95], [0.85, 5.72], [0.06, 5.45]]);
  q.fillStyle = ink(stD); rrect(q, -0.9, 0, 1.8, 5.0, 0.06); q.fillStyle = ink(stD); q.beginPath(); for (let i = 0; i < 3; i++) q.rect(-1.05 + i * 0.75, 4.9, 0.6, 0.5); q.fill();
  q.fillStyle = ink(st); rrect(q, -2.5, 0, 5.0, 2.6, 0.08); q.fillStyle = ink(st); q.beginPath(); for (let i = 0; i < 6; i++) q.rect(-2.5 + i * 0.9, 2.5, 0.5, 0.5); q.fill();
  q.fillStyle = ink(stL); rrect(q, -2.5, 0, 1.3, 3.6, 0.06); q.fillStyle = ink(stL); rrect(q, 1.2, 0, 1.3, 3.6, 0.06);
  q.fillStyle = ink(C.coral); poly(q, [[-2.7, 3.55], [-1.85, 4.7], [-1.0, 3.55]]); q.fillStyle = ink(C.coral); poly(q, [[1.0, 3.55], [1.85, 4.7], [2.7, 3.55]]);
  q.fillStyle = ink('#4a3550'); q.beginPath(); q.moveTo(0.6, 0); q.lineTo(0.6, 0.9); q.ellipse(0, 0.9, 0.6, 0.6, 0, 0, PI); q.lineTo(-0.6, 0); q.closePath(); q.fill();
  for (const [x, y] of [[-1.85, 2.5], [1.85, 2.5], [0, 3.9]]) { q.fillStyle = ink('#4a3550', 'print'); q.beginPath(); q.roundRect(x - 0.2, y - 0.3, 0.4, 0.62, [0, 0, 0.2, 0.2]); q.fill(); }
  for (const [x, y] of [[-1.5, 1.2], [0.9, 1.7], [-0.8, 2.0], [1.8, 0.8], [-2.1, 0.6]]) { q.fillStyle = ink(stD, 'print'); rrect(q, x, y, 0.5, 0.14, 0.05); }
}, 5.8, 6.2), { ppu: 100 });
daily('seahorse', 640, U(494, 104), [0, 2.1], drawn((q, ink) => {
  const v = '#8f62d8', vL = '#b79af0', vD = '#6a45b0';
  q.fillStyle = ink('#f0a04a'); leaf(q, -0.45, 2.3, 0.8, PI * 0.95, 0.4);
  q.fillStyle = ink(v); limb(q, -0.05, 1.8, -0.1, 0.9, 0.3, 0.55, 0.62, 0.3); q.fillStyle = ink(v); ell(q, 0.42, 0.42, 0.34); q.fillStyle = ink(vL); ell(q, 0.42, 0.42, 0.14);
  q.fillStyle = ink(v); ell(q, -0.08, 2.2, 0.62, 0.82);
  q.fillStyle = ink(vL); ell(q, 0.14, 2.1, 0.32, 0.6);
  q.fillStyle = ink(v); rrect(q, 0.3, 3.18, 0.95, 0.3, 0.14);
  q.fillStyle = ink(v); ell(q, 0.12, 3.38, 0.56, 0.52);
  q.fillStyle = ink(vD); poly(q, [[-0.4, 3.6], [-0.1, 4.05], [0.05, 3.75], [0.3, 4.0], [0.4, 3.7]]);
  q.fillStyle = ink('#fffaf0'); ell(q, 0.22, 3.45, 0.2); eyes(q, ink, [[0.26, 3.44]], 0.11);
  for (let i = 0; i < 4; i++) { q.fillStyle = ink(vD, 'print'); rrect(q, -0.2, 1.75 + i * 0.26, 0.6, 0.07, 0.03); }
}, 3.0, 4.3));
daily('shell', 650, U(236, 237), [0, 0], drawn((q, ink) => {
  q.fillStyle = ink('#d99bd0'); q.beginPath(); for (let i = 0; i < 5; i++) E(q, -1.1 + i * 0.55, 1.55, 0.42, 0.75); q.fill();                 // the open lid, behind
  for (let i = 0; i < 5; i++) { q.fillStyle = ink('#b873b0', 'print'); rrect(q, -1.13 + i * 0.55, 1.2, 0.06, 0.8, 0.03); }
  q.fillStyle = ink('#f6d6ec'); ell(q, 0, 1.0, 1.35, 0.5);
  q.fillStyle = ink('#ffffff'); ell(q, 0, 1.12, 0.42); q.fillStyle = ink('#dfe6f6', 'print'); ell(q, 0.08, 1.04, 0.26); q.fillStyle = ink('#ffffff', 'print'); ell(q, -0.14, 1.26, 0.11);
  q.fillStyle = ink('#e8a6d6'); q.beginPath(); q.moveTo(-1.5, 0.95); q.ellipse(0, 0.95, 1.5, 0.95, 0, PI, 2 * PI); q.closePath(); q.fill();
  for (let i = 0; i < 5; i++) { q.fillStyle = ink('#c77fba', 'print'); rrect(q, -1.0 + i * 0.5 - 0.03, 0.2, 0.06, 0.62, 0.03); }
}, 3.4, 2.6));
daily('helmet', 660, U(388, 219), [0, 0], drawn((q, ink) => {
  const cu = '#c98a3c', cuD = '#9a6426', cuL = '#e6b060';
  q.fillStyle = ink(cuD); rrect(q, -0.3, 3.2, 0.6, 0.45, 0.12);
  q.fillStyle = ink(cuD); q.beginPath(); q.roundRect(-1.8, 0, 3.6, 1.0, [0.2, 0.2, 0.6, 0.6]); q.fill();
  q.fillStyle = ink(cu); ell(q, 0, 1.95, 1.5, 1.45);
  q.fillStyle = ink(cuL); ell(q, -1.42, 1.9, 0.3, 0.44); q.fillStyle = ink(cuD); ell(q, -1.42, 1.9, 0.16, 0.26);
  q.fillStyle = ink(cuL); ell(q, 0.25, 1.95, 0.95); q.fillStyle = ink('#1f4f6a'); ell(q, 0.25, 1.95, 0.7);
  q.fillStyle = ink('#bfe2ee', 'print'); ell(q, 0.0, 2.2, 0.2, 0.12, 0.6);
  q.strokeStyle = ink(cuD, 'print'); q.lineWidth = 0.07; q.beginPath(); q.moveTo(0.25, 1.25); q.lineTo(0.25, 2.65); q.moveTo(-0.45, 1.95); q.lineTo(0.95, 1.95); q.stroke();
  for (const x of [-1.4, -0.7, 0, 0.7, 1.4]) { q.fillStyle = ink('#fff3c8', 'print'); ell(q, x, 0.5, 0.09); }
  q.fillStyle = ink('#7fae6a'); fillE(q, [[-0.9, 3.0, 0.4, 0.2], [-1.2, 2.75, 0.24, 0.16]]);
}, 4.0, 3.9));
daily('submarine', 670, U(152, 92), [0, 1.3], drawn((q, ink) => {
  q.fillStyle = ink(C.yel); poly(q, [[-2.85, 1.3], [-3.0, 2.0], [-2.55, 1.75], [-2.55, 0.85], [-3.0, 0.6]]);            // the propeller
  q.fillStyle = ink(C.plum); rrect(q, 0.2, 2.2, 0.16, 1.0, 0.05); q.fillStyle = ink(C.plum); rrect(q, 0.2, 3.02, 0.6, 0.18, 0.06);
  q.fillStyle = ink(C.redD); q.beginPath(); q.roundRect(-0.6, 2.0, 1.6, 0.62, [0, 0, 0.26, 0.26]); q.fill();
  q.fillStyle = ink(C.red); rrect(q, -2.6, 0.3, 5.6, 2.0, 1.0);
  q.fillStyle = ink(C.cream); rrect(q, -2.3, 0.62, 5.0, 0.26, 0.13);
  for (const [x, r] of [[1.6, 0.5], [0.2, 0.4], [-1.05, 0.4]]) { q.fillStyle = ink(C.yel); ell(q, x, 1.5, r); q.fillStyle = ink('#bfe2ee'); ell(q, x, 1.5, r * 0.64); q.fillStyle = ink('#ffffff', 'print'); ell(q, x - r * 0.2, 1.5 + r * 0.22, r * 0.18); }
  for (const x of [-1.9, -1.3, 0.85, 2.3]) { q.fillStyle = ink('#fff3c8', 'print'); ell(q, x, 2.0, 0.07); }
}, 6.6, 3.4));

// ---- 6c. the clock: thick cut card numerals (a cream face on a coral backing card), one sprite per digit, and the colon --------
const DFONT = '900 100px "Segoe UI Black", "Arial Black", Impact, sans-serif', CAP = 2.55;
const glyph = (g, ch, fat) => { g.save(); g.translate(0, 0.35); g.scale(0.01, -0.01); g.font = DFONT; const m0 = g.measureText('0'), size = CAP * 100 / m0.actualBoundingBoxAscent * 100; g.font = DFONT.replace('100px', size + 'px');
  const m = g.measureText(ch), x = -(m.actualBoundingBoxRight - m.actualBoundingBoxLeft) / 2; g.textAlign = 'left'; g.textBaseline = 'alphabetic'; g.lineJoin = 'round';
  if (fat) { g.lineWidth = fat * 100; g.strokeStyle = g.fillStyle; g.strokeText(ch, x, 0); } g.fillText(ch, x, 0); g.restore(); };
const numeral = (draw) => [P2.fromDrawing((g) => draw(g, 0.34), { w: 3.6, h: 3.4, res: 90, simplify: 0.6 }), (P) => { P.fill(C.coral); P.felt(0.5);
  P.layer((g) => draw(g, 0.04), '#fff6e0', { light: LIT, depth: 1.0, shadow: 1.1 }); P.innerShade('#2a2040', { alpha: 0.25, blurPx: 6 }); }];
for (let d = 0; d < 10; d++) piece('digit_' + d, 700 + d, (g) => { const at = [-20 + (d % 5) * 4, d < 5 ? 4 : -2]; put(g, numeral((q, fat) => glyph(q, String(d), fat)), at[0], at[1], 0, SP); return { c: [at[0], at[1] + 0.35 + CAP / 2] }; });
piece('colon', 720, (g) => { const at = [4, 4]; for (const k of [0.24, 0.76]) put(g, numeral((q, fat) => ell(q, 0, 0.35 + CAP * k, 0.3 + fat / 2)), at[0], at[1], 0, SP); return { c: [at[0], at[1] + 0.35 + CAP / 2] }; });

// the rim of the tank (front.png): a card frame with rounded inner corners
piece('rim', 340, (g) => { const hole = []; const hw = 25.45, hh = 12.45, r = 1.6; for (const [cx, cy, a0] of [[hw - r, hh - r, 0], [-hw + r, hh - r, PI / 2], [-hw + r, -hh + r, PI], [hw - r, -hh + r, PI * 1.5]]) for (let i = 0; i <= 12; i++) { const a = a0 + i / 12 * PI / 2; hole.push([cx + Math.cos(a) * r, cy + Math.sin(a) * r]); }
  put(g, [[[-27.5, -14.5], [27.5, -14.5], [27.5, 14.5], [-27.5, 14.5]], (P) => { P.fill('#f1e3c2'); P.felt(0.5); }], 0, 0, 0, { ppu: 66, edge: 0.07, t: 0.1, holes: [hole] }); return {}; });

// ---- 7. the tank (bg.png by day, night.png with the lamp off: the same cards in deep blue) ------------------------------------
const S = (x, k, ph = 0) => Math.sin(2 * PI * k * x / 56 + ph);
const DAY = { air: '#2f6f96', bands: ['#1e5a8c', '#27699a', '#3079a8', '#3c8cb8', '#4c9fc6', '#62b3d2'], far: '#2a6a94', far2: '#35809f', rock: '#35628e', rockL: '#4a7aa4', sand: '#ecd5a0', sandD: '#d8ba80', sandL: '#f6e6bc', speck: '#b98a54', shell: '#f3b9a6' };
const NIGHT = { air: '#081226', bands: ['#0c1a3c', '#0f2046', '#12264f', '#162d59', '#1a3463', '#1f3c6e'], far: '#0e2148', far2: '#122a55', rock: '#152750', rockL: '#1d3466', sand: '#3c4a7c', sandD: '#2f3b68', sandL: '#4a5a90', speck: '#232c54', shell: '#5a5a94' };
const BG = { ppu: 66, edge: 0.07, t: 0.08, tone: 0 };
function buildTank(g, K) {
  const below = (f) => { const p = []; for (let x = -28; x <= 28.001; x += 0.25) p.push([x, f(x)]); p.push([28, -14], [-28, -14]); return p; };
  const above = (f) => { const p = [[-28, 14], [28, 14]]; for (let x = 28; x >= -28.001; x -= 0.25) p.push([x, f(x)]); return p; };
  const plain = (c, felt = 0.4) => (P) => { P.fill(c); P.felt(felt); P.marks('dot', { color: '#fffaf0', alpha: 0.14, size: 0.012, density: 0.25 }); };
  put(g, [[[-28, -14], [28, -14], [28, 14], [-28, 14]], plain(K.bands[0])], 0, 0, 0, { ...BG, edge: 0 });
  // the water: bands of card, each lighter one hanging from the top over the darker one below it
  [-5.6, -1.8, 2.0, 5.6, 8.6].forEach((y, i) => put(g, [above((x) => y + 0.32 * S(x, 2 + i % 2, i * 1.7) + 0.16 * S(x, 5, i)), plain(K.bands[i + 1])], 0, 0, 0.1 + i * 0.1, BG));
  put(g, [above((x) => SURF + 0.12 * S(x, 6, 1) + 0.06 * S(x, 13, 2)), plain(K.air)], 0, 0, 0.62, BG);        // the back wall above the water
  // far rocks and far weed, muted: scenery, not things to tap
  const rock = (w, h, c, cl) => drawn((q, ink) => { q.fillStyle = ink(c); q.beginPath(); q.moveTo(-w / 2, 0); q.quadraticCurveTo(-w * 0.45, h * 0.9, -w * 0.1, h); q.quadraticCurveTo(w * 0.35, h * 1.02, w / 2, 0); q.closePath(); q.fill();
    q.fillStyle = ink(cl); poly(q, [[-w * 0.36, h * 0.3], [-w * 0.26, h * 0.72], [-w * 0.06, h * 0.86], [0, h * 0.4]]); }, w + 0.6, h + 0.4, { finish: false });
  const weed = (hh, c, n, sd) => drawn((q, ink) => { for (let i = 0; i < n; i++) { const t = n > 1 ? i / (n - 1) : 0.5, x0 = (t - 0.5) * 1.2, L = hh * (0.6 + 0.4 * Math.sin(PI * (0.2 + 0.6 * t) + sd)), bend = (t - 0.5) * 2.4 + Math.sin(sd + i) * 0.8; q.fillStyle = ink(c); limb(q, x0, 0, x0 + bend, L * 0.5, x0 + bend * 0.4, L, 0.5, 0.2); } q.fillStyle = ink(c); rrect(q, -1.0, 0, 2.0, 0.5, 0.2); }, 9, hh + 0.6, { finish: false });
  put(g, rock(7, 3.4, K.rock, K.rockL), -21, -9.2, 0.75, BG); put(g, rock(4.5, 2.2, K.rock, K.rockL), -16.4, -9.2, 0.78, BG);
  put(g, rock(8.5, 4.2, K.rock, K.rockL), 12.5, -9.2, 0.75, BG); put(g, rock(5, 2.4, K.rock, K.rockL), 23, -9.2, 0.78, BG); put(g, rock(3.6, 1.7, K.rock, K.rockL), -2, -9.2, 0.75, BG);
  put(g, weed(6.5, K.far, 4, 1), -9.5, -9.2, 0.72, BG); put(g, weed(5, K.far2, 3, 2), -24.5, -9.2, 0.8, BG); put(g, weed(7.5, K.far, 4, 3), 8.5, -9.2, 0.72, BG); put(g, weed(5.5, K.far2, 3, 4), 24.6, -9.2, 0.8, BG); put(g, weed(4.2, K.far2, 3, 5), 0.6, -9.2, 0.72, BG);
  // the sand bed: speckled card, a paler dune behind a darker lip in front
  const fS = (x) => -8.45 + 0.3 * S(x, 2, 0.5) + 0.14 * S(x, 5, 2), fS2 = (x) => -10.9 + 0.3 * S(x, 3, 2.4) + 0.12 * S(x, 7, 1);
  put(g, [below(fS), (P) => { P.fill(K.sand); P.felt(0.5);
    P.layer((q) => { for (let i = 0; i < 14; i++) ell(q, -26 + i * 4 + Math.sin(i * 3.1), -9.6 - 0.5 * ((i * 7) % 4) / 3, 0.9 + 0.3 * (i % 3), 0.14); }, K.sandL, { ...LO, shadow: 0.3 });
    P.layer((q) => { for (const [x, y, r] of [[-19, -9.9, 0.2], [-8, -9.7, 0.16], [9, -10.0, 0.2], [14.5, -9.6, 0.15], [-25, -9.7, 0.17], [24, -10.1, 0.18], [-0.5, -10.1, 0.15]]) ell(q, x, y, r * 1.5, r); }, K.shell, LO);
    P.marks('dot', { color: K.speck, alpha: 0.5, size: 0.016, density: 1.2 }); P.marks('dot', { color: '#fffaf0', alpha: 0.3, size: 0.014, density: 0.6 }); }], 0, 0, 0.9, BG);
  put(g, [below(fS2), (P) => { P.fill(K.sandD); P.felt(0.5); P.marks('dot', { color: K.speck, alpha: 0.5, size: 0.016, density: 1.2 }); P.marks('dot', { color: '#fffaf0', alpha: 0.26, size: 0.014, density: 0.6 }); }], 0, 0, 1.05, BG);
}
piece('bg', 400, (g) => { buildTank(g, DAY); return {}; });
piece('night', 400, (g) => { buildTank(g, NIGHT); return {}; });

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
    if (n === 'bg' || n === 'night') { settle(); await save(`raw/${n}.png`); continue; }
    for (const c of ['B', 'W']) { H.scene.background = new THREE.Color(c === 'W' ? 0xffffff : 0x000000); settle(); await save(`raw/${c}_${n}.png`); }
  }
  await post('/save?name=raw/meta.json', JSON.stringify(meta));
  await post('/done', '');
}
if (Q.has('job')) job();
