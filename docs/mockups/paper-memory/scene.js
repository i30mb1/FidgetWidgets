// paper-memory / scene.js: the art of the memory pairs game ("Мемори"), a SQUARE widget, 520x520 units, rendered 1560x1560.
// The same paper theatre and tooling as docs/mockups/paper-catch67 (kit in lib/, harness.js without the idle camera sway).
//
// PAPER SPEC
// BRIEF     a card table seen from above: indigo felt with sixteen stitched seats, coral card backs with a "?" badge, cream
//           faces, sixteen cut-paper pictures; behind the table's far edge a peach wall with an owl, a hanging clock, a plaque.
// LIGHT     warm key from the upper left. LENS: straight down, fov 3 (near-orthographic), no blur / haze / vignette.
// LAYOUT    1 board unit = 10 widget units = 30 px. The card grid is fixed by the game: x = 16 + c*124, y = 56 + r*114, 116 x 106.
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
const FW = 1560, FH = 1560, UNIT = 30;                  // px per board unit
const DIST = 26 / Math.tan(1.5 * PI / 180);            // 26 board units tall at fov 3
const H = createHarness({
  ground: '#cfe3ee', stock: '#f8f2e6', size: [FW, FH], bounds: { x0: -40, x1: 40, z0: -40, z1: 40 },
  view: { pitch: 89.995, dist: DIST, fov: 3, target: [0, 0, 0] }, focus: [0, 0, 0],
  light: { target: new THREE.Vector3(0, 0, 0), key: '#ffe6c6', keyIntensity: 3.2, keyDir: [-0.62, 1.0, -0.42], fill: '#f0e6da', fillIntensity: 0.66, fillDir: [0.35, 1.0, 0.5],
    sky: '#f4f1e8', ground: '#b9c0d0', skyIntensity: 0.3, shadowExtent: 46, distance: 80, mapSize: 4096, leak: C.leak, softness: 0.14, maxPenumbra: 0.6 },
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
const U = (ux, uy) => [(ux - 260) / 10, (260 - uy) / 10];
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


// ---- 4. the cards: one box of 116 x 106 units; the card itself is 110 x 98 and sits 2 units under the box's top -----------------------
const CW = 11.0, CH = 9.8;
const rrPts = (w, h, r, n = 8) => { const p = []; for (const [cx, cy, a0] of [[w / 2 - r, h - r, 0], [-w / 2 + r, h - r, PI / 2], [-w / 2 + r, r, PI], [w / 2 - r, r, PI * 1.5]]) for (let i = 0; i <= n; i++) { const a = a0 + i / n * PI / 2; p.push([cx + Math.cos(a) * r, cy + Math.sin(a) * r]); } return p; };
const rr = (q, inset, r) => { q.beginPath(); q.roundRect(-CW / 2 + inset, inset, CW - 2 * inset, CH - 2 * inset, r); q.fill(); };
const CARD = { ppu: 80, edge: 0.07, t: 0.09 }, CARD_C = { c: [0, -0.2] };          // the box's centre lies 2 units under the card's
piece('back', 100, (g) => { put(g, [rrPts(CW, CH, 1.0), (P) => { P.fill('#fff3dc'); P.felt(0.5);
  P.layer((q) => rr(q, 0.42, 0.72), C.coral, { light: LIT, depth: 0.8, shadow: 0.6 });
  P.draw((q) => { q.save(); q.beginPath(); q.roundRect(-CW / 2 + 0.42, 0.42, CW - 0.84, CH - 0.84, 0.72); q.clip(); q.strokeStyle = rgba('#fff3dc', 0.3); q.lineWidth = 0.09;
    for (let i = -14; i <= 14; i++) { q.beginPath(); q.moveTo(i * 1.1 - 6, -1); q.lineTo(i * 1.1 + 6, 11); q.stroke(); q.beginPath(); q.moveTo(i * 1.1 + 6, -1); q.lineTo(i * 1.1 - 6, 11); q.stroke(); }
    q.fillStyle = rgba('#b53631', 0.55); for (let i = -6; i <= 6; i++) for (let j = 0; j <= 9; j++) { const x = i * 1.1 + (j % 2) * 0.55, y = 0.55 + j * 1.0; q.beginPath(); q.moveTo(x, y + 0.16); q.lineTo(x + 0.16, y); q.lineTo(x, y - 0.16); q.lineTo(x - 0.16, y); q.fill(); } q.restore(); });
  P.layer((q) => starPath(q, 0, CH / 2, 3.0, 0.72, 12), '#fff3dc', { light: LIT, depth: 0.8, shadow: 0.8 });
  P.layer((q) => ell(q, 0, CH / 2, 2.15), C.yel, { light: LIT, depth: 0.8, shadow: 0.6 });
  P.layer((q) => { q.save(); q.translate(0.05, CH / 2 - 1.35 - 0.35); glyph(q, '?', 0.06, 2.7, 0.95); q.restore(); }, '#2a2444', { light: LIT, depth: 0.8, shadow: 0.7 });
  P.layer((q) => { for (const sx of [-1, 1]) for (const sy of [-1, 1]) starPath(q, sx * 4.2, CH / 2 + sy * 3.6, 0.5, 0.5); }, C.yel, { light: LIT, depth: 0.5, shadow: 0.5 });
  P.innerShade('#2a2040', { alpha: 0.22, blurPx: 10 }); }], 0, -CH / 2, 0, CARD); return CARD_C; });
piece('face', 101, (g) => { put(g, [rrPts(CW, CH, 1.0), (P) => { P.fill('#ead9b4'); P.felt(0.5);
  P.layer((q) => rr(q, 0.3, 0.8), '#fbf3df', { light: LIT, depth: 0.6, shadow: 0.5 });
  P.innerShade('#2a2040', { alpha: 0.16, blurPx: 10 }); }], 0, -CH / 2, 0, CARD); return CARD_C; });

// ---- 5. the sixteen pictures: one box of 76 x 76 units, each with its own silhouette and its own dominant colour -----------------------
const PICS = [];
const pic = (name, draw) => { const i = PICS.length; PICS.push(name); piece('pic_' + String(i).padStart(2, '0'), 200 + i * 7, (g) => { put(g, drawn(draw, 7.6, 7.6, { res: 110 }), 0, -3.8 * 1.1, 0, { ppu: 130, edge: 0.05, t: 0.07, s: 1.1 }); return { c: [0, 0] }; }); };
const halfDisc = (q, x, y, rx, ry = rx) => { q.beginPath(); if (ry < 0) q.ellipse(x, y, rx, -ry, 0, PI, 2 * PI); else q.ellipse(x, y, rx, ry, 0, 0, PI); q.closePath(); q.fill(); };
const stroke = (q, ink, c, w, pts) => { q.strokeStyle = ink(c, 'print'); line(q, pts, w); };
pic('apple', (q, ink) => { q.fillStyle = ink(C.hair); limb(q, 0, 5.2, 0.15, 6.2, 0.55, 6.95, 0.32, 0.26); q.fillStyle = ink('#5fbf5a'); leaf(q, 0.3, 5.9, 2.3, 0.35, 0.5);
  q.fillStyle = ink('#e0483c'); fillE(q, [[-0.9, 3.2, 2.1, 2.5], [0.9, 3.2, 2.1, 2.5]]); pr(q, ink, '#f59a88'); ell(q, -1.6, 4.3, 0.42, 0.85, -0.4); });
pic('fish', (q, ink) => { q.fillStyle = ink('#2f62b8'); poly(q, [[1.7, 3.8], [3.5, 5.7], [3.1, 3.8], [3.5, 1.9]]); q.fillStyle = ink('#2f62b8'); poly(q, [[-1.2, 5.3], [0.6, 6.6], [1.3, 5.0]]);
  q.fillStyle = ink('#3f7fd8'); ell(q, -0.5, 3.8, 2.8, 1.95); pr(q, ink, '#8fbdf5'); ell(q, -0.3, 3.0, 1.9, 0.75);
  q.fillStyle = ink('#2f62b8'); poly(q, [[-0.3, 3.6], [1.0, 3.9], [0.7, 2.6]]);
  pr(q, ink, '#ffffff'); ell(q, -2.0, 4.3, 0.5); pr(q, ink, C.ink); ell(q, -2.1, 4.3, 0.26); });
pic('moon', (q, ink) => { q.fillStyle = ink('#2a2f5e'); ell(q, 0, 3.8, 3.35);
  const x = -0.35, y = 3.7, R = 2.2, dx = 1.05, dy = 0.6, r = 1.85, d = Math.hypot(dx, dy), a = (R * R - r * r + d * d) / (2 * d), f = Math.atan2(dy, dx), al = Math.acos(a / R), ga = Math.acos((d - a) / r);
  q.fillStyle = ink('#f6d24e'); q.beginPath(); q.arc(x, y, R, f + al, f - al + 2 * PI, false); q.arc(x + dx, y + dy, r, f + PI + ga, f + PI - ga, true); q.closePath(); q.fill();
  for (const [sx, sy, sr] of [[1.5, 5.3, 0.42], [2.1, 2.9, 0.34], [0.9, 3.9, 0.26]]) { q.fillStyle = ink('#fff3c8'); starPath(q, sx, sy, sr, 0.45); } });
pic('umbrella', (q, ink) => { q.fillStyle = ink(C.woodD); rrect(q, -0.16, 1.2, 0.32, 6.0, 0.1); q.fillStyle = ink(C.woodD); limb(q, 0, 1.4, 0, 0.35, 0.85, 0.45, 0.32, 0.32); q.fillStyle = ink(C.woodD); limb(q, 0.85, 0.45, 1.5, 0.6, 1.4, 1.35, 0.32, 0.3);
  q.fillStyle = ink('#2fa39b'); halfDisc(q, 0, 3.7, 3.4, 3.2); q.fillStyle = ink('#6fd0c2'); q.beginPath(); q.moveTo(0, 6.9); q.quadraticCurveTo(-1.5, 5.6, -1.25, 3.7); q.lineTo(1.25, 3.7); q.quadraticCurveTo(1.5, 5.6, 0, 6.9); q.fill();
  for (const sx of [-2.3, 0, 2.3]) { q.fillStyle = ink(sx ? '#2fa39b' : '#6fd0c2'); halfDisc(q, sx, 3.72, 1.12, -0.5); } });
pic('cat', (q, ink) => { const K = '#2b2b36'; q.fillStyle = ink(K); limb(q, 1.2, 0.9, 3.3, 0.7, 2.9, 3.3, 0.75, 0.5);
  q.fillStyle = ink(K); ell(q, -0.2, 2.2, 1.9, 2.0); pr(q, ink, '#4a4a58'); ell(q, -0.2, 1.7, 0.9, 1.2);
  for (const s of [-1, 1]) { q.fillStyle = ink(K); poly(q, [[-0.2 + s * 1.65, 5.3], [-0.2 + s * 1.55, 7.1], [-0.2 + s * 0.4, 6.2]]); pr(q, ink, C.pink); poly(q, [[-0.2 + s * 1.4, 5.8], [-0.2 + s * 1.35, 6.6], [-0.2 + s * 0.85, 6.15]]); }
  q.fillStyle = ink(K); ell(q, -0.2, 5.0, 1.8, 1.5);
  for (const s of [-1, 1]) { pr(q, ink, '#d8e85a'); ell(q, -0.2 + s * 0.75, 5.15, 0.36, 0.4); pr(q, ink, '#15151c'); ell(q, -0.2 + s * 0.75, 5.15, 0.13, 0.32); stroke(q, ink, '#e8e0d0', 0.05, [[-0.2 + s * 0.9, 4.5], [-0.2 + s * 2.2, 4.7]]); stroke(q, ink, '#e8e0d0', 0.05, [[-0.2 + s * 0.9, 4.35], [-0.2 + s * 2.2, 4.2]]); }
  pr(q, ink, C.pink); poly(q, [[-0.4, 4.6], [0, 4.6], [-0.2, 4.35]]); });
pic('carrot', (q, ink) => { for (const a of [0.3, 0.9, 1.5]) { q.fillStyle = ink(a === 0.9 ? '#6fc060' : '#4fae5e'); leaf(q, 1.3, 4.8, 2.2, a, 0.42); }
  q.fillStyle = ink('#f08a2e'); limb(q, 1.5, 5.0, 0, 3.3, -2.9, 0.7, 2.1, 0.22);
  for (const [x, y] of [[0.5, 4.5], [-0.4, 3.3], [-1.3, 2.3]]) stroke(q, ink, '#c9601e', 0.1, [[x, y], [x + 0.7, y - 0.5]]); });
pic('frog', (q, ink) => { const L = '#8fcf3c', D2 = '#5fa02a'; for (const s of [-1, 1]) { q.fillStyle = ink(D2); ell(q, s * 2.3, 0.95, 1.1, 0.55); }
  for (const s of [-1, 1]) { q.fillStyle = ink(L); ell(q, s * 1.55, 5.3, 1.1); }
  q.fillStyle = ink(L); ell(q, 0, 2.95, 3.2, 2.35); pr(q, ink, '#d6f0a0'); ell(q, 0, 1.75, 1.9, 1.0);
  for (const s of [-1, 1]) { pr(q, ink, '#ffffff'); ell(q, s * 1.55, 5.4, 0.72); pr(q, ink, C.ink); ell(q, s * 1.55, 5.35, 0.36); pr(q, ink, C.pink); ell(q, s * 2.3, 3.2, 0.42, 0.28); }
  q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.13; q.lineCap = 'round'; q.beginPath(); q.ellipse(0, 3.7, 1.7, 0.9, 0, PI * 1.1, PI * 1.9); q.stroke(); });
pic('cactus', (q, ink) => { const G = '#2f8a5a'; q.fillStyle = ink(G); limb(q, -0.6, 3.3, -2.6, 3.2, -2.5, 5.3, 0.95, 0.85); q.fillStyle = ink(G); limb(q, 0.6, 4.1, 2.6, 4.0, 2.5, 6.0, 0.95, 0.85);
  q.fillStyle = ink(G); rrect(q, -1.05, 1.6, 2.1, 5.2, 1.05); q.fillStyle = ink(C.pink); ell(q, 0, 6.85, 0.5);
  q.fillStyle = ink('#d9744a'); poly(q, [[-1.9, 2.2], [1.9, 2.2], [1.5, 0.3], [-1.5, 0.3]]); q.fillStyle = ink('#e88a5e'); rrect(q, -2.15, 1.85, 4.3, 0.75, 0.2);
  for (const [x, y] of [[-0.4, 5.6], [0.4, 4.9], [-0.4, 4.2], [0.4, 3.4], [-2.5, 4.3], [2.5, 5.0]]) { pr(q, ink, '#bfe8c0'); ell(q, x, y, 0.1); } });
pic('grapes', (q, ink) => { q.fillStyle = ink(C.hair); rrect(q, -0.16, 5.4, 0.32, 1.7, 0.1); q.fillStyle = ink('#5fbf5a'); leaf(q, 0.1, 6.3, 2.2, 0.25, 0.55);
  [[5.0, [-2.25, -0.75, 0.75, 2.25]], [3.85, [-1.5, 0, 1.5]], [2.7, [-0.75, 0.75]], [1.55, [0]]].forEach(([y, xs], j) => xs.forEach((x, i) => { q.fillStyle = ink((i + j) % 2 ? '#8a5ac8' : '#7046b0'); ell(q, x, y, 0.92); pr(q, ink, '#c0a0f0'); ell(q, x - 0.3, y + 0.3, 0.2); })); });
pic('heart', (q, ink) => { q.fillStyle = ink('#f0508c'); q.beginPath(); E(q, -1.5, 4.7, 1.8); E(q, 1.5, 4.7, 1.8); q.moveTo(-3.08, 3.85); q.lineTo(0, 0.7); q.lineTo(3.08, 3.85); q.lineTo(0, 4.7); q.closePath(); q.fill();
  pr(q, ink, '#ffa0c4'); ell(q, -1.9, 5.3, 0.45, 0.8, -0.6); });
pic('mushroom', (q, ink) => { q.fillStyle = ink('#f3e2c0'); rrect(q, -1.1, 0.5, 2.2, 3.6, 0.9);
  q.fillStyle = ink('#8a5230'); halfDisc(q, 0, 3.4, 3.4, 3.5); for (const [x, y, r] of [[0, 5.5, 0.75], [-1.9, 4.3, 0.5], [1.8, 4.4, 0.58]]) { q.fillStyle = ink('#f3e2c0'); ell(q, x, y, r); }
  for (const s of [-1, 1]) { pr(q, ink, C.ink); ell(q, s * 0.45, 2.3, 0.13, 0.17); }
  q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.09; q.lineCap = 'round'; q.beginPath(); q.ellipse(0, 1.9, 0.32, 0.22, 0, PI * 1.1, PI * 1.9); q.stroke(); });
pic('crown', (q, ink) => { q.fillStyle = ink('#f6c22e'); poly(q, [[-3.0, 1.6], [3.0, 1.6], [3.25, 5.6], [1.6, 3.9], [0, 6.5], [-1.6, 3.9], [-3.25, 5.6]]);
  for (const [x, y] of [[-3.25, 5.75], [0, 6.65], [3.25, 5.75]]) { q.fillStyle = ink('#fff3c8'); ell(q, x, y, 0.42); }
  q.fillStyle = ink('#e0a030'); rrect(q, -3.15, 1.1, 6.3, 1.35, 0.3); for (const [x, c] of [[-1.9, '#3f7fd8'], [0, C.red], [1.9, '#3f7fd8']]) { pr(q, ink, c); ell(q, x, 1.78, 0.36); } });
pic('elephant', (q, ink) => { const G = '#8f9bb0', G2 = '#74809a'; for (const x of [-1.0, 1.5]) { q.fillStyle = ink(G2); rrect(q, x, 0.5, 1.15, 2.2, 0.3); }
  q.fillStyle = ink(G2); limb(q, 3.0, 4.0, 3.5, 3.3, 3.35, 2.6, 0.22, 0.16);
  q.fillStyle = ink(G); ell(q, 0.6, 3.4, 2.65, 2.1); q.fillStyle = ink(G); limb(q, -2.6, 4.4, -3.5, 2.7, -2.7, 1.3, 1.0, 0.45);
  q.fillStyle = ink(G); ell(q, -1.7, 4.5, 1.65, 1.65); q.fillStyle = ink(G2); ell(q, -0.5, 4.5, 1.15, 1.5); pr(q, ink, C.pink); ell(q, -0.45, 4.45, 0.6, 0.95);
  pr(q, ink, C.ink); ell(q, -2.2, 4.8, 0.17); pr(q, ink, '#fff8ea'); poly(q, [[-2.5, 3.6], [-2.0, 3.7], [-2.6, 2.9]]); });
pic('boat', (q, ink) => { q.fillStyle = ink(C.woodD); rrect(q, -0.14, 2.0, 0.28, 5.2, 0.08); q.fillStyle = ink(C.red); poly(q, [[0, 7.25], [0, 6.55], [1.15, 6.9]]);
  q.fillStyle = ink('#ffffff'); poly(q, [[0, 2.75], [0, 6.4], [3.1, 2.75]]); q.fillStyle = ink('#e3ecf6'); poly(q, [[0, 2.75], [0, 5.6], [-2.5, 2.75]]);
  stroke(q, ink, '#a8c4e6', 0.14, [[0.3, 3.7], [2.2, 3.7]]); stroke(q, ink, '#a8c4e6', 0.14, [[0.3, 4.7], [1.3, 4.7]]);
  q.fillStyle = ink('#2f4a7a'); poly(q, [[-3.3, 2.4], [3.3, 2.4], [2.4, 0.6], [-2.4, 0.6]]); stroke(q, ink, '#fff3dc', 0.14, [[-2.8, 1.9], [2.8, 1.9]]); });
pic('rainbow', (q, ink) => { ['#e8604a', '#f6cc3e', '#5fbf6a', '#4a8fe0', '#8a5ac8'].forEach((c, i) => { q.fillStyle = ink(c); halfDisc(q, 0, 2.3, 3.4 - i * 0.6); });
  for (const s of [-1, 1]) { q.fillStyle = ink('#ffffff'); fillE(q, [[s * 2.8, 2.1, 0.8], [s * 1.8, 2.25, 0.8], [s * 2.3, 2.75, 0.7]]); } });
pic('gem', (q, ink) => { q.fillStyle = ink('#3fc8e0'); poly(q, [[-3.1, 4.7], [-1.8, 6.4], [1.8, 6.4], [3.1, 4.7], [0, 0.9]]);
  q.fillStyle = ink('#9aeaf4'); poly(q, [[-3.1, 4.7], [-1.8, 6.4], [1.8, 6.4], [3.1, 4.7]]); q.fillStyle = ink('#1f9cc0'); poly(q, [[-1.3, 4.7], [1.3, 4.7], [0, 0.9]]);
  q.fillStyle = ink('#d8f8fc'); poly(q, [[-1.3, 4.7], [0, 6.4], [1.3, 4.7]]); pr(q, ink, '#ffffff'); starPath(q, -1.9, 3.6, 0.42, 0.3, 4); });
log('pics ' + PICS.join(','));

// ---- 6. the win banner -----------------------------------------------------------------------------------------------------------------
piece('won', 400, (g) => { const y0 = -5.4;
  put(g, drawn((q, ink) => { for (const s of [-1, 1]) { q.fillStyle = ink(C.redD); poly(q, [[s * 13, 1.2], [s * 16.9, 1.2], [s * 15.6, 4.3], [s * 16.9, 7.4], [s * 13, 7.4]]); } q.fillStyle = ink(C.redD); rrect(q, -13.2, 2, 26.4, 4, 0.2); }, 34, 8, { finish: false }), 0, y0, 0, { ppu: 60, edge: 0.07, t: 0.08 });
  put(g, [rrPts(30, 10.4, 1.2), (P) => { P.fill(C.red); P.felt(0.5);
    P.layer((q) => { q.beginPath(); q.roundRect(-14.5, 0.5, 29, 9.4, 0.8); q.fill(); }, '#fff3dc', { light: LIT, depth: 0.8, shadow: 0.6 });
    P.layer((q) => { q.save(); q.translate(0, 4.75 - 0.35); glyph(q, 'Победа!', 0.3, 3.1, 0.95); q.restore(); }, '#2a2444', { light: LIT, depth: 1.0, shadow: 0.9 });
    P.layer((q) => { q.save(); q.translate(-0.07, 4.82 - 0.35); glyph(q, 'Победа!', 0.02, 3.1, 0.95); q.restore(); }, C.red, { light: LIT, depth: 0.8, shadow: 0.5 });
    P.layer((q) => { for (const s of [-1, 1]) { starPath(q, s * 12.4, 6.3, 0.95, 0.48); starPath(q, s * 11.2, 2.3, 0.55, 0.48); } }, C.yel, { light: LIT, depth: 0.7, shadow: 0.6 });
    P.innerShade('#2a2040', { alpha: 0.18, blurPx: 10 }); }], 0, y0, 0.12, { ppu: 60, edge: 0.07, t: 0.09 });
  return { line: [0, y0 + 1.75] }; });

// ---- 7. the mascot: an owl behind the table's far edge (body cut flat at the edge; two heads on one neck) -------------------------------
const OWL = '#7a5aa8', OWLD = '#5f4585', MAT = U(62, 50), NECK = 1.55;
const MSP = { ppu: 170, edge: 0.045, t: 0.07 };
piece('m_body', 500, (g) => { put(g, drawn((q, ink) => { for (const s of [-1, 1]) { q.fillStyle = ink(OWLD); ell(q, s * 1.3, 0.75, 0.5, 1.0, -s * 0.2); }
  q.fillStyle = ink(OWL); ell(q, 0, 0.7, 1.4, 1.5); q.fillStyle = ink('#f3e2c0'); ell(q, 0, 0.5, 0.9, 1.05);
  for (const [x, y] of [[-0.35, 0.95], [0.35, 0.95], [0, 0.55], [-0.4, 0.2], [0.4, 0.2]]) stroke(q, ink, '#b9a07a', 0.06, [[x - 0.15, y + 0.1], [x, y - 0.05], [x + 0.15, y + 0.1]]); }, 4.0, 2.4), MAT[0], MAT[1], 0, MSP); return {}; });
for (const joy of [false, true]) piece(joy ? 'm_head_joy' : 'm_head', 510, (g) => { const at = [MAT[0], MAT[1] + NECK];
  put(g, drawn((q, ink) => { for (const s of [-1, 1]) { q.fillStyle = ink(OWLD); poly(q, [[s * 1.5, 1.8], [s * 1.8, 3.0], [s * 0.6, 2.45]]); }
    q.fillStyle = ink(OWL); ell(q, 0, 1.3, 1.75, 1.35); q.fillStyle = ink('#f3e2c0'); fillE(q, [[-0.72, 1.3, 0.78, 0.82], [0.72, 1.3, 0.78, 0.82]]);
    for (const s of [-1, 1]) { if (joy) { q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.12; q.lineCap = 'round'; q.beginPath(); q.ellipse(s * 0.72, 1.25, 0.38, 0.32, 0, PI * 0.1, PI * 0.9); q.stroke(); pr(q, ink, C.pink); ell(q, s * 1.05, 0.85, 0.22, 0.14); }
      else { pr(q, ink, C.yel); ell(q, s * 0.72, 1.32, 0.52); pr(q, ink, C.ink); ell(q, s * 0.72, 1.32, 0.33); pr(q, ink, '#ffffff'); ell(q, s * 0.72 - 0.1, 1.44, 0.1); } }
    q.fillStyle = ink('#f08a2e'); poly(q, joy ? [[-0.3, 1.02], [0.3, 1.02], [0, 0.7]] : [[-0.27, 1.05], [0.27, 1.05], [0, 0.5]]);
    if (joy) { q.fillStyle = ink('#c9601e'); poly(q, [[-0.22, 0.62], [0.22, 0.62], [0, 0.36]]); }
    pr(q, ink, OWLD); poly(q, [[-0.5, 2.6], [0.5, 2.6], [0, 2.05]]); }, 4.2, 3.2), at[0], at[1], 0, MSP);
  return { p: at }; });

// ---- 8. the small clock, the sparkle ----------------------------------------------------------------------------------------------------
const SCAP = 1.3, CSP = { ppu: 160, edge: 0.05, t: 0.07 };
for (let d = 0; d < 10; d++) piece('digit_' + d, 600 + d, (g) => { put(g, numeral((q, fat) => glyph(q, String(d), fat, SCAP, 0.9), C.coral, '#fff6e0', 2.0, 2.1, 0.21), 0, -1, 0, CSP); return { c: [0, -1 + 0.35 + SCAP / 2] }; });
piece('colon', 620, (g) => { for (const k of [0.25, 0.75]) put(g, numeral((q, fat) => ell(q, 0, 0.35 + SCAP * k, 0.1 + fat / 2), C.coral, '#fff6e0', 1.2, 2.1, 0.21), 0, -1, 0, CSP); return { c: [0, -1 + 0.35 + SCAP / 2] }; });
piece('spark', 630, (g) => { put(g, drawn((q, ink) => { q.fillStyle = ink('#f6cc3e'); starPath(q, 0, 1.0, 1.0, 0.3, 4); q.fillStyle = ink('#fff8d8'); starPath(q, 0, 1.0, 0.55, 0.36, 4); }, 2.2, 2.1, { finish: false }), 0, -1, 0, { ppu: 170, edge: 0.03, t: 0.06 }); return {}; });

// ---- 9. the table and the header (bg.png): one render with its real shadows ---------------------------------------------------------------
piece('bg', 700, (g) => {
  flatCard(g, [[-28, -28], [28, -28], [28, 28], [-28, 28]], '#34467e', 0, (P) => {
    P.draw((q) => { for (let r = 0; r < 4; r++) for (let c = 0; c < 4; c++) { const [x, y] = U(16 + c * 124 + 2, 56 + r * 114 + 104);
      q.fillStyle = rgba('#141a3a', 0.3); q.beginPath(); q.roundRect(x, y, 11.2, 10.2, 1.1); q.fill();
      q.strokeStyle = rgba('#8fa0e0', 0.35); q.lineWidth = 0.06; q.setLineDash([0.3, 0.3]); q.beginPath(); q.roundRect(x + 0.5, y + 0.5, 10.2, 9.2, 0.8); q.stroke(); q.setLineDash([]); } }); }, { edge: 0 });
  // the wall behind the table, then the table's far edge
  flatCard(g, R4(-20, -20, 540, 51), '#f2b58a', 0.15, (P) => { P.layer((q) => { for (let i = 0; i < 14; i++) { const [x] = U(-10 + i * 42, 0); q.fillRect(x, 20, 2.1, 9); } }, '#f6c6a0', { light: LIT, depth: 0.4, lip: 0.4, shadow: 0.4 }); });
  flatCard(g, R4(-20, 49, 540, 55), C.woodL, 0.5, null, { t: 0.1 });
  // the clock's backing (hangs in the middle), the move plaque on the right
  bgPart(g, 0.35, [260, 44], [92, 44], (q, ink, T) => { for (const x of [236, 284]) { q.fillStyle = ink(C.plum); T.rr(q, x - 0.6, 0, x + 0.6, 12, 0.2); }
    q.fillStyle = ink(C.yel); T.rr(q, 217, 9, 303, 43, 6); q.fillStyle = ink('#2a2444'); T.rr(q, 221, 13, 299, 39, 4); });
  bgPart(g, 0.35, [444, 44], [122, 44], (q, ink, T) => { for (const x of [410, 478]) { q.fillStyle = ink(C.plum); T.rr(q, x - 0.6, 0, x + 0.6, 13, 0.2); }
    q.fillStyle = ink(C.kraftD); T.rr(q, 386, 11, 502, 43, 5); q.fillStyle = ink('#fff3dc'); T.rr(q, 389, 14, 499, 40, 3.5); });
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
    if (n === 'bg') { settle(); await save(`raw/${n}.png`); continue; }
    for (const c of ['B', 'W']) { H.scene.background = new THREE.Color(c === 'W' ? 0xffffff : 0x000000); settle(); await save(`raw/${c}_${n}.png`); }
  }
  await post('/save?name=raw/meta.json', JSON.stringify(meta));
  await post('/done', '');
}
if (Q.has('job')) job();
