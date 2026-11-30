// paper-tictac / scene.js: the art of tic-tac-toe against a rude bot ("Крестики-нолики"), 4x2, 520x260 units, rendered 1560x780.
// The same paper theatre and tooling as docs/mockups/paper-catch67 (kit in lib/, harness.js without the idle camera sway).
//
// PAPER SPEC
// BRIEF     left: a navy board with nine cream seats (636 x 636 px, fixed by the game); right: a haughty blue-grey cat with a
//           monocle and a cravat behind a counter, its speech bubble above, a clock sign, a scoreboard and its diploma.
// LIGHT     warm key from the upper left. LENS: straight down, fov 3 (near-orthographic), no blur / haze / vignette.
// LAYOUT    1 board unit = 10 widget units = 30 px. Sprites are authored in frame units and rendered in place.
//
// URL: ?job=export (bg as a whole render; every sprite over black and over white into raw/, for tools/build.py)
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
  skin: '#f7d6ae', hair: '#7a4a2e', navy: '#2f4a7a', navyL: '#3f5f9a', must: '#e3a83c', mustD: '#c98e2c', shoe: '#4a342c',
  wood: '#a8643c', woodD: '#7a4428', woodL: '#c98652', kraft: '#d9b48a', kraftD: '#b98b5e', coral: '#e8604a', teal: '#3fa39b', tealD: '#2c7f7c', yel: '#f0b83e',
  leak: '#6a5a8a',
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

// ---- 3b. authoring in frame units (520 x 260, y down): U -> board, part() = one drawn card with its own local origin ----------
const U = (ux, uy) => [(ux - 260) / 10, (130 - uy) / 10];
const SP = { ppu: 110, edge: 0.055, t: 0.07 };
/** A sprite drawn in frame units. draw(q, ink, T): T has rr / el / pl / lm / L that take frame units. anchors: { name: [ux, uy] }. */
function part(name, seed, [ox, oy], [w, h], draw, anchors = {}, o = {}) {
  const L = (ux, uy) => [(ux - ox) / 10, (oy - uy) / 10];
  const T = { L,
    rr: (q, x0, y0, x1, y1, r = 0) => rrect(q, (x0 - ox) / 10, (oy - y1) / 10, (x1 - x0) / 10, (y1 - y0) / 10, r / 10),
    el: (q, x, y, rx, ry = rx, rot = 0) => ell(q, (x - ox) / 10, (oy - y) / 10, rx / 10, ry / 10, rot),
    pl: (q, pts) => poly(q, pts.map(([x, y]) => L(x, y))),
    lm: (q, x0, y0, cx, cy, x1, y1, w0, w1) => limb(q, ...L(x0, y0), ...L(cx, cy), ...L(x1, y1), w0 / 10, w1 / 10) };
  piece(name, seed, (g) => { put(g, drawn((q, ink) => draw(q, ink, T), w / 10, h / 10, o.dr || {}), ...U(ox, oy), 0, { ...SP, ...o });
    const a = {}; for (const [k, v] of Object.entries(anchors)) a[k] = U(...v); return a; });
}
const fillE = (g, list) => { g.beginPath(); for (const e of list) E(g, ...e); g.fill(); };
const pr = (q, ink, c) => { q.fillStyle = ink(c, 'print'); };

// ---- 3c. card numerals --------------------------------------------------------------------------------------------------------------
const DFONT = '900 100px "Segoe UI Black", "Arial Black", Impact, sans-serif', CAP = 3.7;
const glyph = (g, ch, fat, cap = CAP, sx = 0.88, font = DFONT) => { g.save(); g.translate(0, 0.35); g.scale(0.01 * sx, -0.01); g.font = font; const m0 = g.measureText('0'), size = cap * 100 / m0.actualBoundingBoxAscent * 100; g.font = font.replace('100px', size + 'px');
  const m = g.measureText(ch), x = -(m.actualBoundingBoxRight - m.actualBoundingBoxLeft) / 2; g.textAlign = 'left'; g.textBaseline = 'alphabetic'; g.lineJoin = 'round';
  if (fat) { g.lineWidth = fat * 100; g.strokeStyle = g.fillStyle; g.strokeText(ch, x, 0); } g.fillText(ch, x, 0); g.restore(); };
const numeral = (draw, back = C.coral, faceC = '#fff6e0', w = 4.6, h = 4.6, fat = 0.36) => [P2.fromDrawing((g) => draw(g, fat), { w, h, res: 150, simplify: 0.5 }), (P) => { P.fill(back); P.felt(0.5);
  P.layer((g) => draw(g, 0.03), faceC, { light: LIT, depth: fat * 2, shadow: 1.0 }); }];
const BG = { ppu: 66, edge: 0.07, t: 0.08, tone: 0 };
const R4 = (x0, y0, x1, y1) => { const a = U(x0, y1), b = U(x1, y0); return [[a[0], a[1]], [b[0], a[1]], [b[0], b[1]], [a[0], b[1]]]; };
const flatCard = (g, pts, c, z, paint = null, o = {}) => put(g, [pts, (P) => { P.fill(c); P.felt(0.5); if (paint) paint(P); P.marks('dot', { color: '#fffaf0', alpha: 0.14, size: 0.014, density: 0.3 }); }], 0, 0, z, { ...BG, ...o });
const bgPart = (g, z, [ox, oy], [w, h], draw) => { const L = (ux, uy) => [(ux - ox) / 10, (oy - uy) / 10];
  const T = { L, rr: (q, x0, y0, x1, y1, r = 0) => rrect(q, (x0 - ox) / 10, (oy - y1) / 10, (x1 - x0) / 10, (y1 - y0) / 10, r / 10), el: (q, x, y, rx, ry = rx, rot = 0) => ell(q, (x - ox) / 10, (oy - y) / 10, rx / 10, ry / 10, rot), pl: (q, pts) => poly(q, pts.map(([x, y]) => L(x, y))), lm: (q, x0, y0, cx, cy, x1, y1, w0, w1) => limb(q, ...L(x0, y0), ...L(cx, cy), ...L(x1, y1), w0 / 10, w1 / 10) };
  put(g, drawn((q, ink) => draw(q, ink, T), w / 10, h / 10), ...U(ox, oy), z, { ppu: 90, edge: 0.06, t: 0.08 }); };


// ---- 4. the board: a 636 x 636 px box; the card is 632 px so that a little shadow fits inside the box (right and under) ----------------
const rrPts = (w, h, r, n = 8) => { const p = []; for (const [cx, cy, a0] of [[w / 2 - r, h - r, 0], [-w / 2 + r, h - r, PI / 2], [-w / 2 + r, r, PI], [w / 2 - r, r, PI * 1.5]]) for (let i = 0; i <= n; i++) { const a = a0 + i / n * PI / 2; p.push([cx + Math.cos(a) * r, cy + Math.sin(a) * r]); } return p; };
const circle = (R, cy, n = 72) => Array.from({ length: n }, (_, i) => [Math.cos(i / n * 2 * PI) * R, cy + Math.sin(i / n * 2 * PI) * R]);
const halfDisc = (q, x, y, rx, ry = rx) => { q.beginPath(); if (ry < 0) q.ellipse(x, y, rx, -ry, 0, PI, 2 * PI); else q.ellipse(x, y, rx, ry, 0, 0, PI); q.closePath(); q.fill(); };
const stroke = (q, ink, c, w, pts) => { q.strokeStyle = ink(c, 'print'); line(q, pts, w); };
const BS = 632 / 30;
piece('board', 100, (g) => { const cell = (c, r) => [(107 + c * 210 - 316) / 30, (632 - 107 - r * 210) / 30];
  put(g, [rrPts(BS, BS, 1.0), (P) => { P.fill('#2a2f5e'); P.felt(0.5);
    P.layer((q) => { for (let r = 0; r < 3; r++) for (let c = 0; c < 3; c++) { const [x, y] = cell(c, r); q.beginPath(); q.roundRect(x - 3.2, y - 3.2, 6.4, 6.4, 0.8); q.fill(); } }, '#fbf1d8', { light: LIT, depth: 1.0, shadow: 0.9 });
    P.draw((q) => { q.strokeStyle = rgba('#b9a07a', 0.5); q.lineWidth = 0.07; q.setLineDash([0.28, 0.28]); for (let r = 0; r < 3; r++) for (let c = 0; c < 3; c++) { const [x, y] = cell(c, r); q.beginPath(); q.roundRect(x - 2.75, y - 2.75, 5.5, 5.5, 0.5); q.stroke(); } q.setLineDash([]); });
    P.innerShade('#141a3a', { alpha: 0.25, blurPx: 10 }); }], 0, -BS / 2, 0, { ppu: 80, edge: 0.08, t: 0.12 });
  return { c: [1 / 30, -1 / 30] }; });   // the box: 1 px of margin left and above the card, 3 px right and under (shadow)

// ---- 5. the marks and the winning stroke --------------------------------------------------------------------------------------------------
const MK = { ppu: 130, edge: 0.06, t: 0.09 };
piece('x', 110, (g) => { put(g, drawn((q, ink) => { for (const [c, w, l] of [['#e8503c', 1.3, 2.75], ['#f58a72', 0.5, 2.3]]) for (const a of [PI / 4, -PI / 4]) { q.fillStyle = ink(c); q.save(); q.translate(0, 2.6); q.rotate(a); q.beginPath(); q.roundRect(-l, -w / 2, 2 * l, w, w * 0.35); q.fill(); q.restore(); } }, 5.4, 5.2), 0, -2.6, 0, MK); return { c: [0, 0] }; });
piece('o', 111, (g) => { put(g, [circle(2.4, 2.4), (P) => { P.fill('#2f86d0'); P.felt(0.5);
  P.layer((q) => { q.beginPath(); q.arc(0, 2.4, 2.02, 0, 7); q.moveTo(1.5, 2.4); q.arc(0, 2.4, 1.5, 0, 7, true); q.fill('evenodd'); }, '#6fb8f0', { light: LIT, depth: 0.7, shadow: 0.5 });
  P.innerShade('#141a3a', { alpha: 0.25, blurPx: 8 }); }], 0, -2.4, 0, { ...MK, holes: [circle(1.12, 2.4)] }); return { c: [0, 0] }; });
piece('strike', 112, (g) => { put(g, [rrPts(19.8, 1.5, 0.75), (P) => { P.fill('#2a2444'); P.felt(0.4);
  P.layer((q) => { q.beginPath(); q.roundRect(-9.6, 0.3, 19.2, 0.9, 0.45); q.fill(); }, '#f6cc3e', { light: LIT, depth: 0.7, shadow: 0.4 }); }], 0, -0.75, 0, { ppu: 100, edge: 0.05, t: 0.09 }); return {}; });

// ---- 6. the bot: a haughty blue-grey cat with a monocle and a cravat (body behind the counter, four heads on one neck, two arms) --------
const CAT = '#8a96c8', CATD = '#6c79ad', FUR = '#fbf1d8', LIP = '#8a2430', EYE = '#e6e04a';
const MAT = U(452, 240), NECK = 4.7, HEADTOP = 5.1, SH = [[-2.35, 3.9], [2.35, 3.9]];
const BK = 1.15, BSP = { ...SP, ppu: 130, s: BK };     // the whole bot is drawn 1.15 times bigger than authored
const mAt = (p) => [MAT[0] + p[0] * BK, MAT[1] + p[1] * BK];
piece('b_body', 200, (g) => { put(g, drawn((q, ink) => {
  q.fillStyle = ink(CAT); limb(q, 2.0, 0.5, 4.2, 0.8, 3.5, 3.5, 0.85, 0.6); q.fillStyle = ink(CATD); ell(q, 3.5, 3.5, 0.42, 0.5);
  q.fillStyle = ink(CAT); ell(q, 0, 1.9, 2.75, 3.1); q.fillStyle = ink(FUR); ell(q, 0, 2.3, 1.55, 2.2);
  q.fillStyle = ink('#f6cc3e'); ell(q, 0, 2.75, 0.62); pr(q, ink, '#e0a030'); ell(q, 0, 2.75, 0.45); pr(q, ink, '#fff3c8'); starPath(q, 0, 2.75, 0.32, 0.5);
  q.fillStyle = ink('#7046b0'); poly(q, [[-1.5, 4.95], [1.5, 4.95], [1.05, 3.35], [0, 3.9], [-1.05, 3.35]]); q.fillStyle = ink('#8a5ac8'); poly(q, [[-0.75, 4.95], [0.75, 4.95], [0.5, 3.75], [0, 4.05], [-0.5, 3.75]]);
  for (const s of SH) { q.fillStyle = ink(CATD); ell(q, s[0], s[1], 0.16); }
}, 9.0, 5.6), ...mAt([0, 0]), 0, BSP); return {}; });
function catHead(q, ink, mood) {
  const lose = mood === 'lose', win = mood === 'win', talk = mood === 'talk';
  for (const s of [-1, 1]) { const e = lose ? [[s * 2.0, 3.9], [s * 4.3, 4.4], [s * 3.1, 2.8]] : [[s * 1.3, 4.2], [s * 2.95, 6.1], [s * 3.15, 3.3]];
    q.fillStyle = ink(CAT); poly(q, e); const m = [(e[0][0] + e[1][0] + e[2][0]) / 3, (e[0][1] + e[1][1] + e[2][1]) / 3]; pr(q, ink, C.pink); poly(q, e.map(([x, y]) => [m[0] + (x - m[0]) * 0.5, m[1] + (y - m[1]) * 0.5])); }
  for (const s of [-1, 1]) { q.fillStyle = ink(CAT); poly(q, [[s * 2.7, 2.9], [s * 4.1, 2.1], [s * 3.2, 1.7], [s * 3.9, 1.0], [s * 2.2, 0.5]]); }
  q.fillStyle = ink(CAT); ell(q, 0, 2.5, 3.3, 2.6);
  for (const x of [-0.7, 0, 0.7]) stroke(q, ink, CATD, 0.2, [[x, 5.0], [x * 0.9, 4.3 - Math.abs(x) * 0.3]]);
  q.fillStyle = ink(FUR); fillE(q, [[-0.75, 1.3, 1.05, 0.82], [0.75, 1.3, 1.05, 0.82]]);
  // the mouth (under the nose), then the nose
  if (talk) { pr(q, ink, LIP); q.beginPath(); q.ellipse(0.25, 0.72, 0.62, 0.5, 0.25, 0, 7); q.fill(); pr(q, ink, C.pink); ell(q, 0.3, 0.5, 0.36, 0.2); pr(q, ink, '#ffffff'); poly(q, [[-0.25, 1.05], [0.05, 1.1], [-0.08, 0.72]]); }
  else if (win) { pr(q, ink, LIP); q.beginPath(); q.moveTo(-1.15, 1.25); q.quadraticCurveTo(0, -0.75, 1.15, 1.25); q.closePath(); q.fill(); pr(q, ink, C.pink); ell(q, 0, 0.55, 0.5, 0.26);
    for (const s of [-1, 1]) { pr(q, ink, '#ffffff'); poly(q, [[s * 0.85, 1.25], [s * 0.5, 1.25], [s * 0.66, 0.85]]); } }
  else if (lose) { pr(q, ink, '#ffffff'); q.beginPath(); q.roundRect(-0.85, 0.5, 1.7, 0.6, 0.2); q.fill(); q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.08; q.beginPath(); q.roundRect(-0.85, 0.5, 1.7, 0.6, 0.2); q.stroke();
    for (const x of [-0.45, 0, 0.45]) stroke(q, ink, C.ink, 0.07, [[x, 0.5], [x, 1.1]]); stroke(q, ink, C.ink, 0.07, [[-0.85, 0.8], [0.85, 0.8]]); }
  else { q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.13; q.lineCap = 'round'; q.beginPath(); q.moveTo(-0.7, 0.98); q.quadraticCurveTo(0.2, 0.7, 1.0, 1.3); q.stroke(); }
  pr(q, ink, C.pink); poly(q, [[-0.32, 2.0], [0.32, 2.0], [0, 1.62]]);
  for (const s of [-1, 1]) { stroke(q, ink, '#fffaf0', 0.06, [[s * 1.5, 1.45], [s * 3.5, 1.75]]); stroke(q, ink, '#fffaf0', 0.06, [[s * 1.5, 1.2], [s * 3.5, 1.05]]); }
  // the eyes
  for (const s of [-1, 1]) { const x = s * 1.35, y = 3.05;
    if (win) { q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.16; q.lineCap = 'round'; q.beginPath(); q.ellipse(x, y - 0.15, 0.55, 0.45, 0, PI * 0.08, PI * 0.92); q.stroke(); pr(q, ink, C.pink); ell(q, s * 2.2, 2.0, 0.42, 0.26); }
    else if (lose) { pr(q, ink, '#ffffff'); ell(q, x, y, 0.72); pr(q, ink, C.ink); ell(q, x, y, 0.2); q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.07; q.beginPath(); q.arc(x, y, 0.72, 0, 7); q.stroke();
      stroke(q, ink, C.ink, 0.26, [[x - s * 0.95, y + 1.25], [x + s * 0.55, y + 0.75]].map(([a, b]) => [a, b])); stroke(q, ink, C.ink, 0.26, [[s * 0.5, y + 0.72], [s * 2.2, y + 1.3]]); }
    else { pr(q, ink, EYE); ell(q, x, y, 0.68, 0.56); pr(q, ink, C.ink); ell(q, x - 0.28, y - 0.12, 0.17, 0.4);
      pr(q, ink, CATD); halfDisc(q, x, y + 0.02, 0.74, 0.62); stroke(q, ink, C.ink, 0.11, [[x - 0.74, y + 0.02], [x + 0.74, y + 0.02]]);
      stroke(q, ink, C.ink, 0.2, s < 0 ? [[x - 0.7, y + 0.95], [x + 0.6, y + 0.85]] : [[x - 0.6, y + 1.05], [x + 0.1, y + 1.45], [x + 0.75, y + 1.2]]); } }
  if (lose) { for (const [a, b] of [[[2.3, 4.5], [2.7, 4.1]], [[2.9, 4.6], [2.9, 4.05]], [[2.2, 3.9], [2.75, 3.85]]]) stroke(q, ink, C.red, 0.14, [a, b]);
    q.fillStyle = ink('#7fc8ea'); leaf(q, -2.6, 2.5, 0.9, -PI / 2, 0.45); }
  else { q.strokeStyle = ink('#e0a030', 'print'); q.lineWidth = 0.17; q.beginPath(); q.arc(1.35, 3.0, 0.86, 0, 7); q.stroke(); stroke(q, ink, '#e0a030', 0.07, [[1.9, 2.3], [2.5, 1.2], [2.3, 0.3]]);
    pr(q, ink, rgba('#ffffff', 0.5)); ell(q, 1.6, 3.3, 0.14, 0.24, 0.6); }
}
['', 'talk', 'win', 'lose'].forEach((mood, i) => piece('b_head' + (mood ? '_' + mood : ''), 210 + i, (g) => { const at = mAt([0, NECK]); put(g, drawn((q, ink) => catHead(q, ink, mood), 9.0, 6.4, { res: 110 }), at[0], at[1], 0, BSP); return { p: at }; }));
SH.forEach((s, i) => piece('b_arm_' + 'ab'[i], 220 + i, (g) => { const at = mAt(s);
  put(g, drawn((q, ink) => { q.fillStyle = ink(CAT); rrect(q, -0.55, 0.35, 1.1, 3.6, 0.55); q.fillStyle = ink(FUR); ell(q, 0, 0.62, 0.66, 0.6); for (const x of [-0.2, 0.2]) stroke(q, ink, '#b9a07a', 0.06, [[x, 0.15], [x, 0.5]]);
    q.fillStyle = ink(CATD); ell(q, 0, 3.4, 0.16); pr(q, ink, C.brass); ell(q, 0, 3.4, 0.1); }, 1.8, 4.2), at[0], at[1] - 3.4 * BK, 0, BSP);
  return { p: at }; }));

// ---- 7. the hats: one box, one anchor (the point that sits on the top of the head = local (0, 0.5)) ----------------------------------------
const HAT = mAt([0, NECK + HEADTOP]);
const hat = (i, draw, w = 7.4, h = 6.2) => piece('hat_' + i, 300 + i * 5, (g) => { put(g, drawn(draw, w, h, { res: 110 }), HAT[0], HAT[1] - 0.5 * BK, 0, BSP); return { p: HAT }; });
hat(1, (q, ink) => { q.fillStyle = ink('#f0508c'); poly(q, [[-1.7, 0.3], [1.7, 0.3], [0.25, 4.9]]); for (const [y0, y1] of [[1.0, 1.6], [2.3, 2.9], [3.6, 4.1]]) { pr(q, ink, '#f6cc3e'); const w0 = 1.7 * (4.9 - y0) / 4.6, w1 = 1.7 * (4.9 - y1) / 4.6, k = (y) => 0.25 * (y - 0.3) / 4.6; poly(q, [[-w0 + k(y0), y0], [w0 + k(y0), y0], [w1 + k(y1), y1], [-w1 + k(y1), y1]]); }
  q.fillStyle = ink('#fff8ea'); fillE(q, [[0.25, 5.1, 0.55], [-0.15, 4.85, 0.4], [0.65, 4.85, 0.4]]); q.fillStyle = ink('#fff8ea'); rrect(q, -1.9, 0.15, 3.8, 0.55, 0.25); });
hat(2, (q, ink) => { q.save(); q.translate(0, 0.5); q.rotate(-0.12); q.translate(0, -0.5); q.fillStyle = ink('#f6c22e'); poly(q, [[-2.2, 0.6], [2.2, 0.6], [2.5, 3.6], [1.2, 2.3], [0, 4.3], [-1.2, 2.3], [-2.5, 3.6]]);
  for (const [x, y] of [[-2.5, 3.7], [0, 4.4], [2.5, 3.7]]) { q.fillStyle = ink('#fff3c8'); ell(q, x, y, 0.36); }
  q.fillStyle = ink('#e0a030'); rrect(q, -2.3, 0.3, 4.6, 1.0, 0.25); for (const [x, c] of [[-1.4, '#3f7fd8'], [0, C.red], [1.4, '#3f7fd8']]) { pr(q, ink, c); ell(q, x, 0.8, 0.28); } q.restore(); });
hat(3, (q, ink) => { q.fillStyle = ink('#ffffff'); fillE(q, [[-1.5, 3.4, 1.5], [0, 4.0, 1.7], [1.5, 3.4, 1.5], [0, 2.8, 1.9]]); q.fillStyle = ink('#eef0f6'); rrect(q, -1.7, 0.2, 3.4, 2.3, 0.2);
  for (const x of [-0.9, 0, 0.9]) stroke(q, ink, '#c9cfe0', 0.08, [[x, 0.5], [x, 2.2]]); });
hat(4, (q, ink) => { const B = '#a8643c', B2 = '#7a4428'; q.fillStyle = ink(B); q.beginPath(); q.moveTo(-3.5, 1.3); q.quadraticCurveTo(-3.3, 0.2, 0, 0.25); q.quadraticCurveTo(3.3, 0.2, 3.5, 1.3); q.quadraticCurveTo(1.6, 0.75, 0, 0.8); q.quadraticCurveTo(-1.6, 0.75, -3.5, 1.3); q.fill();
  q.fillStyle = ink(B); q.beginPath(); q.moveTo(-1.7, 0.6); q.lineTo(-1.45, 3.3); q.quadraticCurveTo(-0.7, 3.9, 0, 3.2); q.quadraticCurveTo(0.7, 3.9, 1.45, 3.3); q.lineTo(1.7, 0.6); q.closePath(); q.fill();
  q.fillStyle = ink(B2); rrect(q, -1.72, 0.75, 3.44, 0.6, 0.1); q.fillStyle = ink('#f6cc3e'); starPath(q, 0, 1.05, 0.5, 0.5); });
hat(5, (q, ink) => { q.fillStyle = ink(C.plum); rrect(q, -0.1, 2.6, 0.2, 1.5, 0.05); q.fillStyle = ink('#f6cc3e'); q.beginPath(); q.ellipse(-1.15, 4.1, 1.2, 0.34, 0.2, 0, 7); q.fill(); q.fillStyle = ink('#f6cc3e'); q.beginPath(); q.ellipse(1.15, 4.1, 1.2, 0.34, -0.2, 0, 7); q.fill(); q.fillStyle = ink(C.red); ell(q, 0, 4.1, 0.3);
  q.fillStyle = ink('#3f7fd8'); rrect(q, -3.3, 0.2, 2.2, 0.5, 0.25);
  q.fillStyle = ink(C.red); halfDisc(q, 0, 0.4, 2.2, 2.4); q.fillStyle = ink('#f6cc3e'); q.beginPath(); q.moveTo(0, 2.8); q.quadraticCurveTo(-1.1, 2.0, -0.85, 0.4); q.lineTo(0.85, 0.4); q.quadraticCurveTo(1.1, 2.0, 0, 2.8); q.fill();
  q.fillStyle = ink('#3f7fd8'); q.beginPath(); q.moveTo(-2.2, 0.4); q.quadraticCurveTo(-2.2, 1.6, -1.55, 2.1); q.quadraticCurveTo(-1.2, 1.2, -1.3, 0.4); q.closePath(); q.fill(); });
hat(6, (q, ink) => { const K = '#2a2444'; q.save(); q.translate(0, 0.5); q.rotate(0.1); q.translate(0, -0.5); q.fillStyle = ink(K); rrect(q, -2.6, 0.2, 5.2, 0.55, 0.25); q.fillStyle = ink(K); poly(q, [[-1.6, 0.5], [1.6, 0.5], [1.85, 4.6], [-1.85, 4.6]]);
  q.fillStyle = ink(C.red); poly(q, [[-1.62, 0.75], [1.62, 0.75], [1.68, 1.6], [-1.68, 1.6]]); pr(q, ink, '#4a4466'); poly(q, [[-1.4, 2.0], [-0.9, 2.0], [-0.95, 4.2], [-1.55, 4.2]]); q.restore(); });
hat(7, (q, ink) => { const K = '#2a2444'; q.fillStyle = ink(K); q.beginPath(); q.moveTo(-3.6, 0.9); q.quadraticCurveTo(-2.0, 0.2, 0, 0.25); q.quadraticCurveTo(2.0, 0.2, 3.6, 0.9); q.quadraticCurveTo(2.2, 1.6, 1.3, 3.2); q.quadraticCurveTo(0, 4.3, -1.3, 3.2); q.quadraticCurveTo(-2.2, 1.6, -3.6, 0.9); q.fill();
  q.strokeStyle = ink('#f6cc3e', 'print'); q.lineWidth = 0.14; q.beginPath(); q.moveTo(-3.2, 0.95); q.quadraticCurveTo(-2.0, 1.6, -1.2, 3.0); q.quadraticCurveTo(0, 3.95, 1.2, 3.0); q.quadraticCurveTo(2.0, 1.6, 3.2, 0.95); q.stroke();
  stroke(q, ink, '#ffffff', 0.2, [[-0.8, 1.0], [0.8, 2.2]]); stroke(q, ink, '#ffffff', 0.2, [[0.8, 1.0], [-0.8, 2.2]]); pr(q, ink, '#ffffff'); ell(q, 0, 1.85, 0.6, 0.55); pr(q, ink, '#ffffff'); rrect(q, -0.32, 1.1, 0.64, 0.5, 0.1);
  for (const s of [-1, 1]) { pr(q, ink, K); ell(q, s * 0.24, 1.9, 0.15, 0.17); } });
hat(8, (q, ink) => { const O = '#f08a2e'; q.fillStyle = ink(O); rrect(q, -2.5, 0.15, 5.0, 0.7, 0.2); q.fillStyle = ink(O); poly(q, [[-1.7, 0.6], [1.7, 0.6], [0.5, 5.2], [-0.5, 5.2]]);
  for (const [y0, y1] of [[1.5, 2.4], [3.2, 3.9]]) { pr(q, ink, '#ffffff'); const w = (y) => 1.7 - 1.2 * (y - 0.6) / 4.6; poly(q, [[-w(y0), y0], [w(y0), y0], [w(y1), y1], [-w(y1), y1]]); } });

// ---- 8. the speech bubble (tail down, toward the bot), the small clock -------------------------------------------------------------------
const BUB = (() => { const p = rrPts(25.0, 5.2, 1.4).map(([x, y]) => [x, y + 1.2]); p.splice(27, 0, [1.0, 1.2], [3.3, 0], [2.7, 1.2]); return p; })();
piece('bubble', 400, (g) => { const at = U(377, 72); put(g, [BUB, (P) => { P.fill('#fffaf0'); P.felt(0.35);
  P.draw((q) => { q.strokeStyle = '#2a2444'; q.lineWidth = 0.34; q.lineJoin = 'round'; q.beginPath(); BUB.forEach(([x, y], i) => (i ? q.lineTo(x, y) : q.moveTo(x, y))); q.closePath(); q.stroke(); }); }], at[0], at[1], 0, { ppu: 70, edge: 0.05, t: 0.08 }); return {}; });
const SCAP = 1.3, CSP = { ppu: 160, edge: 0.05, t: 0.07 };
for (let d = 0; d < 10; d++) piece('digit_' + d, 600 + d, (g) => { put(g, numeral((q, fat) => glyph(q, String(d), fat, SCAP, 0.9), C.coral, '#fff6e0', 2.0, 2.1, 0.21), 0, -1, 0, CSP); return { c: [0, -1 + 0.35 + SCAP / 2] }; });
piece('colon', 620, (g) => { for (const k of [0.25, 0.75]) put(g, numeral((q, fat) => ell(q, 0, 0.35 + SCAP * k, 0.1 + fat / 2), C.coral, '#fff6e0', 1.2, 2.1, 0.21), 0, -1, 0, CSP); return { c: [0, -1 + 0.35 + SCAP / 2] }; });

// ---- 9. the room (bg.png): one render with its real shadows --------------------------------------------------------------------------------
piece('bg', 700, (g) => {
  flatCard(g, [[-28, -14], [28, -14], [28, 14], [-28, 14]], '#dba23c', 0, (P) => {
    P.layer((q) => { for (let i = 0; i < 12; i++) { const [x] = U(20 + i * 46, 0); q.fillRect(x, -14, 2.3, 28); } }, '#e4b24e', { light: LIT, depth: 0.4, lip: 0.4, shadow: 0.4 });
    P.layer((q) => { for (let i = 0; i < 7; i++) for (let j = 0; j < 4; j++) { const [x, y] = U(40 + i * 80 + (j % 2) * 40, 30 + j * 60); q.save(); q.translate(x, y); q.rotate(PI / 4); q.fillRect(-0.22, -0.22, 0.44, 0.44); q.restore(); } }, '#f0c670', { light: LIT, depth: 0.3, shadow: 0, lip: 0 }); }, { edge: 0 });
  // the clock sign and the score plaque (left of the bot, under the bubble), the bot's diploma
  bgPart(g, 0.3, [323, 118], [104, 36], (q, ink, T) => { q.fillStyle = ink('#3f7fd8'); T.rr(q, 274, 84, 372, 118, 6); q.fillStyle = ink('#2a2444'); T.rr(q, 278, 88, 368, 114, 4); });
  { const at = U(323, 168), TF = '700 100px "Segoe UI", "Arial", sans-serif', word = (q, t, ux) => { q.save(); q.translate((ux - 323) / 10, 1.9 - 0.45 - 0.35); glyph(q, t, 0.03, 0.9, 1, TF); q.restore(); };
    put(g, [rrPts(14.6, 3.8, 0.5), (P) => { P.fill(C.woodD); P.felt(0.5);
      P.layer((q) => { q.beginPath(); q.roundRect(-7.0, 0.3, 14.0, 3.2, 0.35); q.fill(); }, '#2a2444', { light: LIT, depth: 0.6, shadow: 0.5 });
      P.draw((q) => { q.fillStyle = rgba('#000000', 0.28); for (const ux of [301, 345]) { q.beginPath(); q.roundRect((ux - 323) / 10 - 1.65, 0.6, 3.3, 2.6, 0.3); q.fill(); } });
      P.layer((q) => { word(q, 'ты', 268.5); word(q, 'бот', 377); ell(q, 0, 1.5, 0.17); ell(q, 0, 2.3, 0.17); }, '#fff6e0', { light: LIT, depth: 0.5, shadow: 0.5 }); }], at[0], at[1], 0.3, { ppu: 110, edge: 0.06, t: 0.08 }); }
  bgPart(g, 0.3, [323, 232], [70, 54], (q, ink, T) => { q.fillStyle = ink('#e0a030'); T.rr(q, 292, 182, 354, 228, 3); q.fillStyle = ink('#fff8ea'); T.rr(q, 296, 186, 350, 224, 1.5);
    for (const [y, x0, x1] of [[193, 304, 342], [199, 308, 338], [205, 304, 330]]) { q.fillStyle = ink('#b9a07a'); T.rr(q, x0, y - 0.9, x1, y + 0.9, 0.9); }
    q.fillStyle = ink(C.red); T.pl(q, [[336, 214], [333, 228], [338, 225], [343, 229], [341, 214]]); q.fillStyle = ink(C.red); const [sx, sy] = T.L(338, 212); starPath(q, sx, sy, 0.62, 0.8, 10); q.fillStyle = ink('#f6cc3e'); ell(q, sx, sy, 0.3); });
  // the counter the bot sits behind (and the board stands on)
  flatCard(g, R4(-20, 246, 540, 280), '#2f7078', 0.6, (P) => { P.layer((q) => { for (let i = 0; i < 14; i++) { const [x] = U(-10 + i * 42, 0); q.fillRect(x, -14, 2.1, 5); } }, '#37808a', { light: LIT, depth: 0.5, shadow: 0.4 }); });
  flatCard(g, R4(-20, 238.5, 540, 248), C.woodL, 0.7, null, { t: 0.1 });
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
    if (n.startsWith('bg')) { settle(); await save(`raw/${n}.png`); continue; }
    for (const c of ['B', 'W']) { H.scene.background = new THREE.Color(c === 'W' ? 0xffffff : 0x000000); settle(); await save(`raw/${c}_${n}.png`); }
  }
  await post('/save?name=raw/meta.json', JSON.stringify(meta));
  await post('/done', '');
}
if (Q.has('job')) job();
