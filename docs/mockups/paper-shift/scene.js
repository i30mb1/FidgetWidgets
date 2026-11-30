// paper-shift / scene.js: the art of the work-and-rest countdown widget ("Смена"), 4x2, 520x260 units, rendered 1560x780.
// The same paper theatre and tooling as docs/mockups/paper-aquarium (kit in lib/, harness.js without the idle camera sway).
//
// PAPER SPEC
// BRIEF     left 45 %: the countdown as things of card on a calm wall (a caption tag, thick numerals, punched pips);
//           right 55 %: at work a little person types at a desk, at rest the same person lies on a sofa with a cat.
// SUBJECT   the runner's family: cream face, red cap with a pompom, red scarf, navy jacket, mustard trousers.
// PALETTE   work wall sage #86bcae, rest wall dusk #5a5a8e (both mid tones, so cream numerals on coral card read on
//           either); wood #a8643c, teal #3fa39b, coral #e8604a, yellow #f0b83e, plum #4a3b52, ink #3b2a2a.
// LIGHT     warm key from the upper left. LENS: straight down, fov 3 (near-orthographic), no blur / haze / vignette.
// LAYOUT    1 board unit = 10 widget units = 30 px. Sprites are authored in frame units and rendered in place.
//
// URL: ?job=export (the two rooms as whole renders; every sprite over black and over white into raw/, for tools/build.py)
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

// ---- 4. the countdown: thick card numerals, caption tags, punched pips ---------------------------------------------------------
const DFONT = '900 100px "Segoe UI Black", "Arial Black", Impact, sans-serif', CAP = 3.7;
const glyph = (g, ch, fat, cap = CAP, sx = 0.88, font = DFONT) => { g.save(); g.translate(0, 0.35); g.scale(0.01 * sx, -0.01); g.font = font; const m0 = g.measureText(font === DFONT ? '0' : 'x'), size = cap * 100 / m0.actualBoundingBoxAscent * 100; g.font = font.replace('100px', size + 'px');
  const m = g.measureText(ch), x = -(m.actualBoundingBoxRight - m.actualBoundingBoxLeft) / 2; g.textAlign = 'left'; g.textBaseline = 'alphabetic'; g.lineJoin = 'round';
  if (fat) { g.lineWidth = fat * 100; g.strokeStyle = g.fillStyle; g.strokeText(ch, x, 0); } g.fillText(ch, x, 0); g.restore(); };
const numeral = (draw, back = C.coral, faceC = '#fff6e0', w = 4.6, h = 4.6) => [P2.fromDrawing((g) => draw(g, 0.36), { w, h, res: 90, simplify: 0.6 }), (P) => { P.fill(back); P.felt(0.5);
  P.layer((g) => draw(g, 0.04), faceC, { light: LIT, depth: 1.0, shadow: 1.1 }); P.innerShade('#2a2040', { alpha: 0.25, blurPx: 6 }); }];
for (let d = 0; d < 10; d++) piece('digit_' + d, 100 + d, (g) => { const at = [-22 + (d % 5) * 5, d < 5 ? 6 : 0]; put(g, numeral((q, fat) => glyph(q, String(d), fat)), at[0], at[1], 0, SP); return { c: [at[0], at[1] + 0.35 + CAP / 2] }; });
piece('colon', 120, (g) => { const at = [5, 6]; for (const k of [0.25, 0.75]) put(g, numeral((q, fat) => ell(q, 0, 0.35 + CAP * k, 0.3 + fat / 2)), at[0], at[1], 0, SP); return { c: [at[0], at[1] + 0.35 + CAP / 2] }; });
const TFONT = '700 100px "Segoe UI", "Arial", sans-serif';
[['cap_work', 'до конца работы'], ['cap_rest', 'до работы'], ['cap_free', 'выходной']].forEach(([n, text], i) => piece(n, 130 + i, (g) => {
  const at = [-16, -4 - i * 3.4], tag = [[-7.3, 0.15], [6.6, 0.15], [7.3, 1.1], [6.6, 2.05], [-7.3, 2.05]];
  put(g, [tag, (P) => { P.fill('#f6ead0'); P.felt(0.5);
    P.layer((q) => { q.beginPath(); q.roundRect(-7.05, 0.38, 13.5, 1.44, 0.2); q.fill(); }, '#fff8e6', { light: LIT, depth: 0.5, shadow: 0.5 });
    P.layer((q) => ell(q, 6.55, 1.1, 0.26), C.plum, { light: LIT, depth: 0.5, shadow: 0, lip: 0 });
    P.draw((q) => { q.fillStyle = C.ink; q.save(); q.translate(-0.4, 0.33); glyph(q, text, 0, 0.74, 1, TFONT); q.restore(); });
    P.innerShade('#2a2040', { alpha: 0.2, blurPx: 6 }); }], at[0], at[1], 0, SP);
  return { c: [at[0], at[1] + 1.1] };
}));
[['pip_on', '#f6cc3e', C.coral], ['pip_off', '#4a4466', '#3a3552']].forEach(([n, c, c2], i) => piece(n, 140 + i, (g) => { const at = [6 + i * 3, -4];
  put(g, drawn((q, ink) => { q.fillStyle = ink('#f6ead0'); ell(q, 0, 0.62, 0.6); q.fillStyle = ink(c2); ell(q, 0, 0.62, 0.42); q.fillStyle = ink(c, 'print'); ell(q, 0, 0.62, 0.3); if (!i) { q.fillStyle = ink('#fff6c8', 'print'); ell(q, -0.1, 0.72, 0.1); } }, 1.5, 1.4, { finish: false }), at[0], at[1], 0, SP);
  return { c: [at[0], at[1] + 0.62] }; }));

// ---- 5. the person's head (the runner's family: cream face, red cap with a pompom); neck at (0, 0), drawn in board units --------
function head(q, ink, mood) {
  q.fillStyle = ink(C.hair); fillE(q, [[-1.12, 1.55, 0.36, 0.5], [1.12, 1.55, 0.36, 0.5]]);
  q.fillStyle = ink(C.skin); q.beginPath(); E(q, 0, 1.85, 1.3, 1.28); E(q, -1.3, 1.7, 0.22); E(q, 1.3, 1.7, 0.22); q.fill();
  q.fillStyle = ink(C.red); q.beginPath(); q.moveTo(1.38, 2.3); q.ellipse(0, 2.3, 1.38, 1.1, 0, 0, PI); q.closePath(); q.fill();
  q.fillStyle = ink(C.cream); rrect(q, -1.46, 2.14, 2.92, 0.38, 0.17);
  q.fillStyle = ink(C.cream); ell(q, 0, 3.5, 0.3);
  pr(q, ink, C.pink); ell(q, -0.82, 1.32, 0.2, 0.14); pr(q, ink, C.pink); ell(q, 0.82, 1.32, 0.2, 0.14);
  q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.085; q.lineCap = 'round';
  if (mood === 'rest') { for (const s of [-1, 1]) { q.strokeStyle = ink(C.ink, 'print'); q.beginPath(); q.ellipse(s * 0.48, 1.62, 0.17, 0.12, 0, PI * 0.1, PI * 0.9); q.stroke(); } }
  else for (const s of [-1, 1]) { pr(q, ink, C.ink); ell(q, s * 0.48, 1.68, 0.14, 0.17); pr(q, ink, '#fff8e8'); ell(q, s * 0.48 + 0.05, 1.74, 0.05); }
  q.strokeStyle = ink(C.ink, 'print'); q.beginPath(); q.ellipse(0, 1.3, 0.26, 0.17, 0, PI * 1.1, PI * 1.9); q.stroke();
}

// ---- 6. the work scene ------------------------------------------------------------------------------------------------------------
part('w_body', 200, [400, 204], [60, 90], (q, ink, T) => {
  q.fillStyle = ink(C.redD); T.rr(q, 386, 128, 395, 152, 3);
  q.fillStyle = ink(C.navy); T.rr(q, 382, 124, 418, 204, 13);
  q.fillStyle = ink(C.red); T.rr(q, 383, 120, 417, 133, 6);
  for (const y of [146, 159, 172]) { pr(q, ink, C.cream); T.el(q, 404, y, 1.5); }
});
piece('w_head', 210, (g) => { const at = U(400, 122); put(g, drawn((q, ink) => head(q, ink, 'work'), 3.6, 4.0), at[0], at[1], 0, { ...SP, s: 1.25 }); return { p: at }; });
for (const [n, s] of [['w_arm_a', -1], ['w_arm_b', 1]]) part(n, s < 0 ? 220 : 225, [400 + s * 14, 186], [36, 62], (q, ink, T) => {
  const sx = 400 + s * 15, hx = 400 + s * 9;
  q.fillStyle = ink(C.red); T.el(q, hx, 177, 5.2, 4.6);
  q.fillStyle = ink(C.navyL); T.lm(q, sx, 131, sx + s * 9, 158, hx + s * 1, 172, 9.5, 8.5);
  q.fillStyle = ink(C.navyL); T.el(q, sx, 131, 5);
  q.fillStyle = ink(C.brassD); T.el(q, sx, 131, 1.5); pr(q, ink, C.brass); T.el(q, sx, 131, 1.1);
}, { p: [400 + s * 15, 131] });
part('desk', 230, [392, 262], [296, 96], (q, ink, T) => {
  q.fillStyle = ink(C.wood); T.rr(q, 250, 186, 534, 262, 2);
  q.fillStyle = ink(C.woodD); T.rr(q, 296, 200, 362, 226, 3); q.fillStyle = ink(C.wood); T.rr(q, 299, 203, 359, 223, 2); q.fillStyle = ink(C.brass); T.el(q, 329, 213, 2.6);
  q.fillStyle = ink(C.woodL); T.rr(q, 244, 180, 538, 190, 3);
  q.fillStyle = ink(C.kraft); T.rr(q, 446, 175, 502, 183, 2);                                      // the in-tray
  q.fillStyle = ink(C.plum); T.rr(q, 366, 172, 434, 182, 2.5);                                     // the keyboard
  for (let r = 0; r < 2; r++) for (let i = 0; i < 9; i++) { pr(q, ink, C.cream); T.rr(q, 370 + i * 6.9, 174.2 + r * 3.4, 375 + i * 6.9, 176.4 + r * 3.4, 0.6); }
});
part('monitor', 240, [302, 184], [76, 68], (q, ink, T) => {
  q.fillStyle = ink(C.plum); T.rr(q, 297, 166, 307, 182, 1); q.fillStyle = ink(C.plum); T.rr(q, 285, 178, 319, 184, 2.5);
  q.fillStyle = ink('#f4ead2'); T.rr(q, 268, 121, 336, 171, 5);
  q.fillStyle = ink('#2b2a44'); T.rr(q, 273, 126, 331, 164, 2.5);
  pr(q, ink, C.coral); T.el(q, 302, 167.6, 1.3);
}, { screen: [302, 145] });
const screenCard = (w, h, paint) => [[[-w / 2, 0], [w / 2, 0], [w / 2, h], [-w / 2, h]], paint];
const SCR = [5.8, 3.8], TVS = [3.2, 2.8], FLAT = { ppu: 120, edge: 0, t: 0.03 };
piece('screen_a', 250, (g) => { const at = U(302, 164); put(g, screenCard(...SCR, (P) => { P.fill('#fff6e0');
  P.layer((q) => { [0.9, 1.5, 1.1, 2.1, 2.6].forEach((hh, i) => q.fillRect(-2.5 + i * 0.62, 0.45, 0.42, hh)); }, C.teal, { light: LIT, depth: 0.5 });
  P.layer((q) => { for (let i = 0; i < 4; i++) q.fillRect(0.95, 2.9 - i * 0.55, i % 2 ? 1.3 : 1.8, 0.24); }, C.plum, { light: LIT, depth: 0.4, shadow: 0.4 });
  P.draw((q) => { q.strokeStyle = C.coral; q.lineWidth = 0.14; q.lineJoin = q.lineCap = 'round'; q.beginPath(); q.moveTo(-2.5, 1.5); q.lineTo(-1.7, 2.3); q.lineTo(-1.0, 1.9); q.lineTo(-0.2, 3.1); q.lineTo(0.5, 3.3); q.stroke(); q.fillStyle = C.plum; q.fillRect(-2.6, 0.32, 3.3, 0.08); });
}), at[0], at[1], 0, FLAT); return { c: U(302, 145) }; });
const catFace = (q, cx, cy, s, c = '#f0923a', cd = '#d86f24') => { q.fillStyle = c; poly(q, [[cx - 1.0 * s, cy + 0.5 * s], [cx - 0.9 * s, cy + 1.45 * s], [cx - 0.25 * s, cy + 0.85 * s]]); poly(q, [[cx + 1.0 * s, cy + 0.5 * s], [cx + 0.9 * s, cy + 1.45 * s], [cx + 0.25 * s, cy + 0.85 * s]]); ell(q, cx, cy, 1.1 * s, 0.95 * s);
  q.fillStyle = cd; for (const dx of [-0.3, 0, 0.3]) rrect(q, cx + dx * s - 0.06 * s, cy + 0.5 * s, 0.12 * s, 0.4 * s, 0.05 * s);
  q.fillStyle = '#fff6e0'; ell(q, cx, cy - 0.35 * s, 0.5 * s, 0.36 * s); q.fillStyle = C.ink; ell(q, cx - 0.45 * s, cy + 0.12 * s, 0.13 * s, 0.16 * s); ell(q, cx + 0.45 * s, cy + 0.12 * s, 0.13 * s, 0.16 * s); q.fillStyle = C.pink; ell(q, cx, cy - 0.2 * s, 0.12 * s, 0.09 * s); };
piece('screen_b', 255, (g) => { const at = U(302, 164); put(g, screenCard(...SCR, (P) => { P.fill('#7fd0c4');
  P.layer((q) => { for (let i = 0; i < 7; i++) ell(q, -2.6 + i * 0.9, 3.6 - (i % 2) * 0.5, 0.16); }, '#fff6e0', { light: LIT, depth: 0.4, shadow: 0.3 });
  P.layer((q) => catFace(q, -0.4, 1.55, 1.25), '#f0923a', { light: LIT, depth: 0.6 });
  P.draw((q) => { catFace(q, -0.4, 1.55, 1.25); q.fillStyle = C.red; q.beginPath(); q.moveTo(2.0, 2.2); q.bezierCurveTo(1.3, 2.9, 1.65, 3.4, 2.0, 2.95); q.bezierCurveTo(2.35, 3.4, 2.7, 2.9, 2.0, 2.2); q.fill(); });
}), at[0], at[1], 0, FLAT); return { c: U(302, 145) }; });
part('mug', 260, [350, 182], [26, 22], (q, ink, T) => {
  q.fillStyle = ink(C.coral); T.lm(q, 355, 169, 364, 172, 355, 178, 2.6, 2.6);
  q.fillStyle = ink(C.coral); T.rr(q, 343, 165, 357, 182, 2.5);
  q.fillStyle = ink(C.cream); T.rr(q, 343, 165, 357, 168.5, 1.5);
  pr(q, ink, C.cream); const [hx, hy] = T.L(350, 177); q.beginPath(); q.moveTo(hx, hy); q.bezierCurveTo(hx - 0.45, hy + 0.45, hx - 0.2, hy + 0.75, hx, hy + 0.5); q.bezierCurveTo(hx + 0.2, hy + 0.75, hx + 0.45, hy + 0.45, hx, hy); q.fill();
}, { p: [350, 182] });
part('steam', 265, [330, 110], [14, 18], (q, ink, T) => { q.fillStyle = ink('#fff8ea'); T.lm(q, 330, 110, 325, 105, 330, 101, 3.2, 2.8); q.fillStyle = ink('#fff8ea'); T.lm(q, 330, 101, 335, 97, 331, 93, 2.8, 1.8); }, {}, { edge: 0, dr: { finish: false } });
part('sheet', 270, [474, 181], [56, 8], (q, ink, T) => {
  q.fillStyle = ink('#fbf5e4'); T.pl(q, [[452, 181], [492, 181], [496, 175.4], [456, 175.4]]);
  q.strokeStyle = ink('#b9b4c8', 'print'); q.lineWidth = 0.06; q.lineCap = 'round'; for (const [y, x0, x1] of [[179.4, 458, 486], [177.3, 460, 480]]) { q.strokeStyle = ink('#b9b4c8', 'print'); q.beginPath(); q.moveTo(...T.L(x0, y)); q.lineTo(...T.L(x1, y)); q.stroke(); }
}, {}, { edge: 0.04, t: 0.04, dr: { finish: false } });

// ---- 7. the rest scene ------------------------------------------------------------------------------------------------------------
part('r_body', 300, [424, 204], [150, 50], (q, ink, T) => {
  q.fillStyle = ink(C.shoe); T.rr(q, 474, 172, 484, 192, 4);
  q.fillStyle = ink(C.mustD); T.lm(q, 408, 187, 442, 184, 478, 187, 10, 9);
  q.fillStyle = ink(C.navy); T.lm(q, 366, 174, 386, 177, 410, 187, 23, 20);
  q.fillStyle = ink(C.redD); T.rr(q, 362, 176, 371, 196, 3);
  q.fillStyle = ink(C.red); T.el(q, 367, 172, 9.5, 7.5, -0.5);
  for (const [x, y] of [[384, 174], [394, 177], [404, 181]]) { pr(q, ink, C.cream); T.el(q, x, y, 1.5); }
  q.fillStyle = ink(C.navyL); T.lm(q, 374, 178, 386, 196, 400, 186, 8.5, 8); q.fillStyle = ink(C.red); T.el(q, 402, 185, 5);
});
piece('r_head', 310, (g) => { const at = U(363, 170); put(g, drawn((q, ink) => { q.save(); q.translate(0, 1.6); q.rotate(0.6); head(q, ink, 'rest'); q.restore(); }, 8.4, 5.6), at[0], at[1] - 1.6 * 1.25, 0, { ...SP, s: 1.25 }); return { p: at }; });
part('r_leg', 320, [440, 198], [80, 50], (q, ink, T) => {
  q.fillStyle = ink(C.shoe); T.rr(q, 456, 178, 475, 192, 4.5);
  q.fillStyle = ink(C.must); T.lm(q, 439, 161, 452, 168, 461, 184, 10, 9);
  q.fillStyle = ink(C.must); T.lm(q, 410, 187, 422, 168, 439, 161, 11.5, 10.5);
  q.fillStyle = ink(C.must); T.el(q, 410, 187, 5.8);
  q.fillStyle = ink(C.brassD); T.el(q, 410, 187, 1.5); pr(q, ink, C.brass); T.el(q, 410, 187, 1.1);
}, { p: [410, 187] });
part('cat_body', 330, [468, 140], [36, 48], (q, ink, T) => {
  const o = '#f0923a', od = '#d86f24';
  q.fillStyle = ink(o); T.el(q, 468, 126, 11, 14);
  q.fillStyle = ink('#fff6e0'); T.el(q, 468, 130, 5.5, 8);
  for (const s of [-1, 1]) { q.fillStyle = ink(o); T.pl(q, [[468 + s * 9, 104], [468 + s * 8, 94], [468 + s * 2, 101]]); }
  q.fillStyle = ink(o); T.el(q, 468, 108, 10.5, 9);
  for (const dx of [-3, 0, 3]) { pr(q, ink, od); T.rr(q, 468 + dx - 0.7, 99.5, 468 + dx + 0.7, 103.5, 0.6); }
  q.fillStyle = ink('#fff6e0'); T.el(q, 468, 111.5, 4.6, 3.3);
  q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.08; q.lineCap = 'round'; for (const s of [-1, 1]) { q.strokeStyle = ink(C.ink, 'print'); q.beginPath(); const [x, y] = T.L(468 + s * 4.6, 106.5); q.ellipse(x, y, 0.16, 0.11, 0, PI * 1.1, PI * 1.9); q.stroke(); }
  pr(q, ink, C.pink); T.el(q, 468, 110, 1.2, 0.9);
  for (const s of [-1, 1]) { q.fillStyle = ink('#fff6e0'); T.el(q, 468 + s * 5, 138, 3.6, 2.6); }
});
part('cat_tail', 335, [486, 166], [30, 36], (q, ink, T) => { q.fillStyle = ink('#f0923a'); T.lm(q, 477, 137, 494, 138, 490, 160, 5.5, 4.6); q.fillStyle = ink('#d86f24'); T.el(q, 490, 160, 2.8, 3.4); }, { p: [477, 137] });
part('tv', 340, [268, 198], [56, 64], (q, ink, T) => {
  for (const s of [-1, 1]) { q.fillStyle = ink(C.plum); T.lm(q, 268, 156, 268 + s * 5, 148, 268 + s * 11, 140, 1.4, 1.2); q.fillStyle = ink(C.coral); T.el(q, 268 + s * 11, 139.5, 2); }
  for (const x of [252, 284]) { q.fillStyle = ink(C.plum); T.rr(q, x - 2, 190, x + 2, 198, 1); }
  q.fillStyle = ink(C.yel); T.rr(q, 244, 154, 292, 192, 6);
  q.fillStyle = ink('#fff3cf'); T.rr(q, 247, 157, 283, 189, 4.5);
  q.fillStyle = ink('#2b2a44'); T.rr(q, 249, 159, 281, 187, 4);
  for (const y of [166, 176]) { q.fillStyle = ink(C.cream); T.el(q, 287.2, y, 2.4); pr(q, ink, C.plum); T.rr(q, 286.8, y - 2, 287.6, y, 0.3); }
}, { screen: [265, 173] });
piece('tv_a', 350, (g) => { const at = U(265, 187); put(g, screenCard(...TVS, (P) => { P.fill('#3d4585');
  P.layer((q) => { for (const [x, y] of [[-1.1, 2.3], [0.9, 2.5], [1.3, 1.2], [-1.3, 0.9]]) ell(q, x, y, 0.09); }, '#fff6c8', { light: LIT, depth: 0.3, shadow: 0 });
  P.layer((q) => { poly(q, [[-0.35, 0.8], [-0.35, 1.8], [0, 2.4], [0.35, 1.8], [0.35, 0.8]]); }, '#fff6e0', { light: LIT, depth: 0.5 });
  P.layer((q) => { poly(q, [[-0.35, 0.8], [-0.75, 0.55], [-0.35, 1.3]]); poly(q, [[0.35, 0.8], [0.75, 0.55], [0.35, 1.3]]); ell(q, 0, 1.6, 0.16); }, C.red, { light: LIT, depth: 0.4 });
  P.layer((q) => poly(q, [[-0.2, 0.78], [0, 0.25], [0.2, 0.78]]), C.yel, { light: LIT, depth: 0.4 });
}), at[0], at[1], 0, FLAT); return { c: U(265, 173) }; });
piece('tv_b', 355, (g) => { const at = U(265, 187); put(g, screenCard(...TVS, (P) => { P.fill('#f6b860');
  P.layer((q) => ell(q, 0.2, 2.0, 0.55), '#fff3cf', { light: LIT, depth: 0.4 });
  P.layer((q) => { q.beginPath(); q.moveTo(-1.7, 0); q.lineTo(-1.7, 0.7); q.quadraticCurveTo(-0.8, 1.5, 0, 0.8); q.quadraticCurveTo(0.9, 0.3, 1.7, 1.1); q.lineTo(1.7, 0); q.closePath(); q.fill(); }, C.teal, { light: LIT, depth: 0.5 });
  P.layer((q) => { poly(q, [[-0.9, 0.9], [-0.9, 1.5], [-0.3, 1.5], [-0.3, 0.9]]); }, '#fff6e0', { light: LIT, depth: 0.4 });
  P.layer((q) => poly(q, [[-1.05, 1.45], [-0.6, 1.9], [-0.15, 1.45]]), C.red, { light: LIT, depth: 0.4 });
}), at[0], at[1], 0, FLAT); return { c: U(265, 173) }; });
part('bowl', 360, [304, 198], [34, 30], (q, ink, T) => {
  q.fillStyle = ink('#fff3c0'); const [bx, by] = T.L(304, 184); q.beginPath(); for (const [x, y, r] of [[-0.8, 0.1, 0.42], [-0.25, 0.4, 0.46], [0.4, 0.35, 0.44], [0.9, 0.05, 0.4], [0.05, 0.75, 0.4], [-0.5, 0.0, 0.4], [0.3, 0.0, 0.42]]) E(q, bx + x, by + y, r); q.fill();
  for (const [x, y] of [[-0.6, 0.25], [0.2, 0.55], [0.75, 0.2], [-0.05, 0.1]]) { pr(q, ink, '#f6cc3e'); ell(q, bx + x, by + y, 0.13); }
  q.fillStyle = ink(C.red); const [cx, cy] = T.L(304, 184); q.beginPath(); q.moveTo(cx - 1.3, cy); q.ellipse(cx, cy, 1.3, 1.2, 0, PI, 2 * PI); q.closePath(); q.fill();
  for (const dx of [-0.75, -0.05, 0.65]) { pr(q, ink, C.cream); q.beginPath(); q.moveTo(cx + dx - 0.16, cy - 0.02); q.lineTo(cx + dx + 0.26, cy - 0.02); q.lineTo(cx + dx * 0.72 + 0.2, cy - 1.1); q.lineTo(cx + dx * 0.72 - 0.1, cy - 1.1); q.closePath(); q.fill(); }
  q.fillStyle = ink(C.redD); T.rr(q, 298, 195, 310, 198, 1);
}, { p: [304, 198] });
part('corn', 365, [330, 60], [12, 10], (q, ink, T) => { q.fillStyle = ink('#fff3c0'); const [x, y] = T.L(330, 56); fillE(q, [[x - 0.18, y, 0.26], [x + 0.2, y + 0.05, 0.24], [x, y + 0.24, 0.24]]); pr(q, ink, '#f6cc3e'); ell(q, x, y + 0.04, 0.1); }, {}, { ppu: 140, edge: 0.035, dr: { finish: false } });
piece('zzz', 370, (g) => { const at = U(350, 60); put(g, numeral((q, fat) => glyph(q, 'z', fat * 0.7, 1.15, 1), C.navyL, '#fff6e0', 2.4, 2.2), at[0], at[1], 0, { ...SP, ppu: 140 }); return {}; });
part('feather', 375, [375, 62], [22, 14], (q, ink, T) => { q.fillStyle = ink('#fff8ea'); const [x, y] = T.L(368, 60); leaf(q, x, y, 1.5, 0.35, 0.3); q.strokeStyle = ink('#c9c2d8', 'print'); q.lineWidth = 0.05; q.beginPath(); q.moveTo(x - 0.15, y - 0.06); q.lineTo(x + 1.3, y + 0.47); q.stroke(); }, {}, { ppu: 140, edge: 0.03, dr: { finish: false } });
piece('heart', 380, (g) => { const at = U(400, 62); const hp = (q, s) => { q.beginPath(); q.moveTo(0, 0.08 + (1 - s) * 0.6); q.bezierCurveTo(-1.5 * s, 0.75, -0.75 * s, 1.75 * s + (1 - s) * 0.7, 0, 1.12 * s + (1 - s) * 0.72); q.bezierCurveTo(0.75 * s, 1.75 * s + (1 - s) * 0.7, 1.5 * s, 0.75, 0, 0.08 + (1 - s) * 0.6); q.fill(); };
  put(g, drawn((q, ink) => { q.fillStyle = ink(C.red); hp(q, 1); q.fillStyle = ink('#f08a8a'); hp(q, 0.55); }, 2.0, 1.6, { finish: false }), at[0], at[1], 0, { ppu: 140, edge: 0.04, t: 0.06 }); return {}; });

// ---- 8. the shelf things, day by day (each stands on its bottom middle; at most 22 x 26 units) -------------------------------------
const day = (name, i, draw) => part('day_' + name, 400 + i * 5, [40 + i * 30, 240], [26, 28], (q, ink, T) => draw(q, ink, T, 40 + i * 30, 240), {}, { ppu: 140, edge: 0.045 });
day('plant', 0, (q, ink, T, x, y) => { for (const [a, L, c] of [[0.78, 1.7, '#4fae5e'], [0.22, 1.6, '#4fae5e'], [0.62, 2.0, '#8fd05a'], [0.38, 1.9, '#6fc060'], [0.5, 2.2, '#a8dc6a']]) { q.fillStyle = ink(c); leaf(q, 0, 0.8, L * 0.82, PI * a, 0.3); }
  q.fillStyle = ink(C.coral); T.pl(q, [[x - 7, y - 10], [x + 7, y - 10], [x + 5, y], [x - 5, y]]); q.fillStyle = ink(C.cream); T.rr(q, x - 8, y - 12, x + 8, y - 8.5, 1); });
day('duck', 1, (q, ink, T, x, y) => { q.fillStyle = ink('#f08a2e'); T.pl(q, [[x + 7, y - 15], [x + 11, y - 13.5], [x + 7, y - 12]]);
  q.fillStyle = ink('#f6cc3e'); q.beginPath(); E(q, ...T.L(x - 1, y - 6), 0.95, 0.62); E(q, ...T.L(x + 3.5, y - 14), 0.52, 0.5); q.fill(); q.fillStyle = ink('#f6cc3e'); T.pl(q, [[x - 10, y - 8], [x - 11, y - 13], [x - 6, y - 10]]);
  q.fillStyle = ink('#e8a82c'); T.el(q, x - 2, y - 6.5, 4.5, 2.6, 0.2); pr(q, ink, C.ink); T.el(q, x + 4.6, y - 15, 0.9); });
day('frame', 2, (q, ink, T, x, y) => { q.fillStyle = ink(C.wood); T.rr(q, x - 10, y - 22, x + 10, y, 1.5); q.fillStyle = ink('#bfe2ee'); T.rr(q, x - 7.5, y - 19.5, x + 7.5, y - 2.5, 0.5);
  q.fillStyle = ink('#7fae6a'); T.pl(q, [[x - 7.5, y - 2.5], [x - 7.5, y - 7], [x - 2, y - 11], [x + 3, y - 6], [x + 7.5, y - 9], [x + 7.5, y - 2.5]]); q.fillStyle = ink('#f6cc3e'); T.el(q, x + 3.5, y - 15.5, 2.2); });
day('cactus', 3, (q, ink, T, x, y) => { q.fillStyle = ink('#4fae5e'); T.lm(q, x - 2, y - 13, x - 8, y - 13, x - 7.5, y - 18, 3.4, 3.2); q.fillStyle = ink('#4fae5e'); T.lm(q, x + 2, y - 11, x + 8, y - 11, x + 7.5, y - 15, 3.4, 3.2);
  q.fillStyle = ink('#6fc060'); T.rr(q, x - 3.6, y - 23, x + 3.6, y - 6, 3.6); q.fillStyle = ink(C.pink); T.el(q, x, y - 23.5, 2.2, 1.8);
  for (const dy of [9, 13, 17]) { pr(q, ink, '#fff6e0'); T.el(q, x - 1.2, y - dy, 0.5); pr(q, ink, '#fff6e0'); T.el(q, x + 1.4, y - dy - 2, 0.5); }
  q.fillStyle = ink(C.kraftD); T.pl(q, [[x - 6.5, y - 8], [x + 6.5, y - 8], [x + 5, y], [x - 5, y]]); });
day('trophy', 4, (q, ink, T, x, y) => { for (const s of [-1, 1]) { q.fillStyle = ink('#e0a030'); T.lm(q, x + s * 6, y - 22, x + s * 12, y - 20, x + s * 5, y - 14, 2.2, 2.2); }
  q.fillStyle = ink(C.plum); T.rr(q, x - 7, y - 4, x + 7, y, 1); q.fillStyle = ink('#e0a030'); T.rr(q, x - 1.8, y - 11, x + 1.8, y - 3.5, 0.5);
  q.fillStyle = ink('#f6cc3e'); const [cx, cy] = T.L(x, y - 23); q.beginPath(); q.moveTo(cx - 0.75, cy); q.ellipse(cx, cy, 0.75, 1.3, 0, PI, 2 * PI); q.closePath(); q.fill(); q.fillStyle = ink('#fbe08c'); T.rr(q, x - 8, y - 25, x + 8, y - 22, 1.2);
  pr(q, ink, '#fff6e0'); starPath(q, cx, cy - 0.55, 0.3); });
day('globe', 5, (q, ink, T, x, y) => { q.fillStyle = ink(C.plum); T.rr(q, x - 6, y - 3, x + 6, y, 1); q.fillStyle = ink(C.plum); T.rr(q, x - 1, y - 7, x + 1, y - 2, 0.3);
  q.fillStyle = ink(C.brass); T.el(q, x, y - 15, 10.4); q.fillStyle = ink('#4c9fc6'); T.el(q, x, y - 15, 8.6);
  q.fillStyle = ink('#7fae6a'); q.beginPath(); E(q, ...T.L(x - 3, y - 18), 0.36, 0.3); E(q, ...T.L(x - 1.5, y - 14), 0.3, 0.42); E(q, ...T.L(x + 4, y - 12.5), 0.3, 0.22); E(q, ...T.L(x + 3.5, y - 19), 0.22, 0.16); q.fill(); });
day('robot', 6, (q, ink, T, x, y) => { q.fillStyle = ink(C.plum); T.rr(q, x - 0.6, y - 26, x + 0.6, y - 21, 0.3); q.fillStyle = ink(C.coral); T.el(q, x, y - 25.2, 1.5);
  for (const s of [-1, 1]) { q.fillStyle = ink(C.tealD); T.rr(q, x + s * 7 - 1.8, y - 12, x + s * 7 + 1.8, y - 4, 1.6); q.fillStyle = ink(C.plum); T.rr(q, x + s * 3 - 2, y - 3, x + s * 3 + 2, y, 1); }
  q.fillStyle = ink(C.teal); T.rr(q, x - 6, y - 13, x + 6, y - 2, 2); q.fillStyle = ink(C.teal); T.rr(q, x - 7.5, y - 22, x + 7.5, y - 12, 3);
  q.fillStyle = ink('#fff6e0'); T.rr(q, x - 5.5, y - 20, x + 5.5, y - 14.5, 2); for (const s of [-1, 1]) { pr(q, ink, C.ink); T.el(q, x + s * 2.6, y - 17.3, 1.1); }
  pr(q, ink, C.yel); T.el(q, x - 2.4, y - 7.5, 1.3); pr(q, ink, C.coral); T.el(q, x + 2.4, y - 7.5, 1.3); });
day('rocket', 7, (q, ink, T, x, y) => { for (const s of [-1, 1]) { q.fillStyle = ink(C.red); T.pl(q, [[x + s * 4, y - 10], [x + s * 10, y], [x + s * 4, y - 2]]); }
  q.fillStyle = ink('#fff6e0'); const [cx, cy] = T.L(x, y - 2); q.beginPath(); q.moveTo(cx - 0.52, cy); q.lineTo(cx - 0.52, cy + 1.3); q.quadraticCurveTo(cx - 0.5, cy + 2.0, cx, cy + 2.4); q.quadraticCurveTo(cx + 0.5, cy + 2.0, cx + 0.52, cy + 1.3); q.lineTo(cx + 0.52, cy); q.closePath(); q.fill();
  q.fillStyle = ink(C.red); q.beginPath(); q.moveTo(cx - 0.5, cy + 1.62); q.quadraticCurveTo(cx - 0.4, cy + 2.05, cx, cy + 2.4); q.quadraticCurveTo(cx + 0.4, cy + 2.05, cx + 0.5, cy + 1.62); q.closePath(); q.fill();
  q.fillStyle = ink(C.brass); T.el(q, x, y - 12.5, 2.8); q.fillStyle = ink('#4c9fc6'); T.el(q, x, y - 12.5, 1.8); q.fillStyle = ink(C.plum); T.rr(q, x - 3.6, y - 2.5, x + 3.6, y, 0.6); });

// ---- 9. the two rooms (bg_work.png, bg_rest.png): whole renders with their real shadows ---------------------------------------------
const BG = { ppu: 66, edge: 0.07, t: 0.08, tone: 0 };
const R4 = (x0, y0, x1, y1) => { const a = U(x0, y1), b = U(x1, y0); return [[a[0], a[1]], [b[0], a[1]], [b[0], b[1]], [a[0], b[1]]]; };
const flatCard = (g, pts, c, z, paint = null, o = {}) => put(g, [pts, (P) => { P.fill(c); P.felt(0.5); if (paint) paint(P); P.marks('dot', { color: '#fffaf0', alpha: 0.14, size: 0.014, density: 0.3 }); }], 0, 0, z, { ...BG, ...o });
const bgPart = (g, z, [ox, oy], [w, h], draw) => { const L = (ux, uy) => [(ux - ox) / 10, (oy - uy) / 10];
  const T = { L, rr: (q, x0, y0, x1, y1, r = 0) => rrect(q, (x0 - ox) / 10, (oy - y1) / 10, (x1 - x0) / 10, (y1 - y0) / 10, r / 10), el: (q, x, y, rx, ry = rx, rot = 0) => ell(q, (x - ox) / 10, (oy - y) / 10, rx / 10, ry / 10, rot), pl: (q, pts) => poly(q, pts.map(([x, y]) => L(x, y))), lm: (q, x0, y0, cx, cy, x1, y1, w0, w1) => limb(q, ...L(x0, y0), ...L(cx, cy), ...L(x1, y1), w0 / 10, w1 / 10) };
  put(g, drawn((q, ink) => draw(q, ink, T), w / 10, h / 10), ...U(ox, oy), z, { ppu: 90, edge: 0.06, t: 0.08 }); };
function room(g, K) {
  flatCard(g, [[-28, -14], [28, -14], [28, 14], [-28, 14]], K.wall, 0, (P) => { if (K.glow) P.draw((q) => { const [x, y] = U(268, 104), rg = q.createRadialGradient(x, y, 0, x, y - 3, 11); rg.addColorStop(0, rgba('#ffe9a8', 0.5)); rg.addColorStop(0.5, rgba('#ffd98a', 0.2)); rg.addColorStop(1, rgba('#ffd98a', 0)); q.fillStyle = rg; q.fillRect(x - 12, y - 15, 24, 27); });
    P.layer((q) => { for (let i = 0; i < 14; i++) for (let j = 0; j < 6; j++) { const [x, y] = U(22 + i * 38 + (j % 2) * 19, 22 + j * 36); ell(q, x, y, 0.1); } }, K.wallL, { light: LIT, depth: 0.3, shadow: 0, lip: 0 }); }, { edge: 0 });
  flatCard(g, R4(-20, 219, 540, 229), K.skirt, 0.5);
  flatCard(g, R4(-20, 226, 540, 280), K.floor, 0.6, (P) => { P.layer((q) => { for (let i = 0; i < 9; i++) { const [x, y] = U(-10 + i * 64, 238 + (i % 2) * 12); q.fillRect(x, y, 4.6, 0.1); } }, K.floorD, { light: LIT, depth: 0.4, lip: 0 }); });
  // the shelf: the same board at the same place in both rooms
  bgPart(g, 0.3, [393, 70], [224, 18], (q, ink, T) => { for (const x of [302, 484]) { q.fillStyle = ink(C.woodD); T.pl(q, [[x - 2, 59], [x + 2, 59], [x + 2, 70], [x - 2, 66]]); } q.fillStyle = ink(C.woodL); T.rr(q, 286, 56, 500, 61.5, 1.2); });
}
const WORK = { wall: '#86bcae', wallL: '#98c9bc', skirt: '#f4ead2', floor: '#c98d5c', floorD: '#a8703f' };
const REST = { wall: '#5a5a8e', wallL: '#67679b', skirt: '#cfc6dc', floor: '#8a5a48', floorD: '#6e4436', glow: true };
piece('bg_work', 500, (g) => { room(g, WORK);
  bgPart(g, 0.2, [467, 134], [80, 68], (q, ink, T) => { q.fillStyle = ink('#f4ead2'); T.rr(q, 432, 70, 502, 130, 3); q.fillStyle = ink('#a9d6ea'); T.rr(q, 437, 75, 497, 125, 1.5);
    q.fillStyle = ink('#f9d77e'); T.el(q, 484, 88, 6.5); q.fillStyle = ink('#fff8ea'); const [x, y] = T.L(456, 104); fillE(q, [[x - 0.8, y, 0.6, 0.42], [x, y + 0.25, 0.75, 0.6], [x + 0.85, y, 0.6, 0.42], [x, y - 0.12, 1.3, 0.3]]);
    q.fillStyle = ink('#f4ead2'); T.rr(q, 465.5, 75, 468.5, 125, 0); q.fillStyle = ink('#f4ead2'); T.rr(q, 428, 128, 506, 133, 1.5); });
  [[346, 84, '#f6cc3e', 0.06], [362, 80, '#f2a8cf', -0.08], [352, 100, '#bfe6c8', 0.03]].forEach(([x, y, c, r], i) => put(g, drawn((q, ink) => { q.fillStyle = ink(c); rrect(q, -0.65, 0, 1.3, 1.3, 0.05); q.strokeStyle = ink(C.ink, 'print'); q.lineWidth = 0.05; for (const yy of [0.5, 0.8]) { q.strokeStyle = ink('#7a6a6a', 'print'); q.beginPath(); q.moveTo(-0.4, yy); q.lineTo(0.35, yy); q.stroke(); } }, 1.6, 1.4, { finish: false }), ...U(x, y + 13), 0.15, { ppu: 90, edge: 0.04, t: 0.04, rot: r }));
  bgPart(g, 0.35, [400, 230], [80, 124], (q, ink, T) => { q.fillStyle = ink(C.plum); T.rr(q, 397, 186, 403, 222, 1); q.fillStyle = ink(C.plum); T.rr(q, 380, 220, 420, 226, 2.5); q.fillStyle = ink(C.tealD); T.rr(q, 373, 122, 427, 190, 14); q.fillStyle = ink(C.teal); T.rr(q, 378, 127, 422, 184, 11); });      // the chair
  flatCard(g, R4(244, 171, 540, 186), C.woodD, 0.45);                                                   // the desk's far part
});
piece('bg_rest', 500, (g) => { room(g, REST);
  bgPart(g, 0.2, [410, 130], [72, 64], (q, ink, T) => { q.fillStyle = ink('#cfc6dc'); T.rr(q, 380, 72, 440, 126, 3); q.fillStyle = ink('#262a5a'); T.rr(q, 385, 77, 435, 121, 1.5);
    q.fillStyle = ink('#fbe9b0'); T.el(q, 422, 91, 6.5); q.fillStyle = ink('#262a5a'); T.el(q, 425.5, 89, 5.4); for (const [x, y] of [[394, 86], [404, 108], [398, 100], [428, 110], [410, 84]]) { pr(q, ink, '#fff6c8'); T.el(q, x, y, 0.8); }
    q.fillStyle = ink('#cfc6dc'); T.rr(q, 408.5, 77, 411.5, 121, 0); q.fillStyle = ink('#cfc6dc'); T.rr(q, 376, 124, 444, 129, 1.5); });
  bgPart(g, 0.25, [268, 232], [50, 170], (q, ink, T) => { q.fillStyle = ink(C.plum); T.rr(q, 266.5, 96, 269.5, 228, 0.6); q.fillStyle = ink(C.plum); T.rr(q, 256, 226, 280, 231, 2); q.fillStyle = ink('#f6cc3e'); T.pl(q, [[250, 100], [286, 100], [279, 70], [257, 70]]); q.fillStyle = ink('#fbe08c'); T.rr(q, 249, 97, 287, 102, 1.5); });   // the floor lamp
  bgPart(g, 0.35, [415, 234], [232, 104], (q, ink, T) => {                                             // the sofa
    for (const x of [322, 508]) { q.fillStyle = ink(C.plum); T.rr(q, x - 3, 222, x + 3, 233, 1); }
    q.fillStyle = ink('#2f7f7c'); T.rr(q, 316, 136, 514, 212, 12);
    for (const x of [366, 415, 464]) { pr(q, ink, '#256866'); T.el(q, x, 160, 1.6); }
    q.fillStyle = ink('#2c7673'); T.rr(q, 310, 208, 520, 226, 4);
    q.fillStyle = ink('#4aa39b'); T.rr(q, 326, 188, 504, 214, 7);
    q.fillStyle = ink('#3a8f8a'); T.rr(q, 304, 162, 334, 224, 10); q.fillStyle = ink('#3a8f8a'); T.rr(q, 496, 162, 526, 224, 10);
    q.fillStyle = ink('#fff3cf'); T.el(q, 350, 170, 17, 15, 0.3); for (const d of [-7, 0, 7]) { pr(q, ink, C.coral); T.el(q, 350 + d, 170 - d * 0.3, 1.6, 12, 0.3); }
  });
  bgPart(g, 0.4, [276, 232], [84, 40], (q, ink, T) => { for (const x of [246, 306]) { q.fillStyle = ink(C.woodD); T.rr(q, x - 2, 202, x + 2, 232, 0.8); } q.fillStyle = ink(C.woodL); T.rr(q, 236, 197, 316, 204, 2); });    // the small table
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
    if (n.startsWith('bg_')) { settle(); await save(`raw/${n}.png`); continue; }
    for (const c of ['B', 'W']) { H.scene.background = new THREE.Color(c === 'W' ? 0xffffff : 0x000000); settle(); await save(`raw/${c}_${n}.png`); }
  }
  await post('/save?name=raw/meta.json', JSON.stringify(meta));
  await post('/done', '');
}
if (Q.has('job')) job();
