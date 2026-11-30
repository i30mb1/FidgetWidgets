// paper-catch67 / scene.js: the art of the reaction game "Поймать 6-7", 4x2, 520x260 units, rendered 1560x780.
// The same paper theatre and tooling as docs/mockups/paper-shift (kit in lib/, harness.js without the idle camera sway).
//
// PAPER SPEC
// BRIEF     a fairground booth: a red marquee board with two split-flap cards (the hero, the thing one slaps), a fox in a
//           vest beside it, a streak plate of five bulbs, a hanging clock sign, a best-score plaque, a prize shelf.
// PALETTE   wall teal #2f7078, awning cream / red, board red #d8473d on navy #1f1a36, cards cream #fbf1d8 with navy numerals,
//           fox #f0822e, brass yellow #f0b83e.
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

// ---- 4. the board's digits: split-flap cards, one box for all ten ------------------------------------------------------------------
const CARD = [9.0, 12.0], BIGCAP = 8.3;
const rrPts = (w, h, r, n = 8) => { const p = []; for (const [cx, cy, a0] of [[w / 2 - r, h - r, 0], [-w / 2 + r, h - r, PI / 2], [-w / 2 + r, r, PI], [w / 2 - r, r, PI * 1.5]]) for (let i = 0; i <= n; i++) { const a = a0 + i / n * PI / 2; p.push([cx + Math.cos(a) * r, cy + Math.sin(a) * r]); } return p; };
for (let d = 0; d < 10; d++) piece('big_' + d, 100 + d, (g) => { const at = [-20 + (d % 5) * 10, d < 5 ? 0.4 : -12.4];
  put(g, [rrPts(CARD[0], CARD[1], 0.7), (P) => { P.fill('#fbf1d8'); P.felt(0.5);
    P.layer((q) => { q.save(); q.translate(0, (CARD[1] - BIGCAP) / 2 - 0.35); glyph(q, String(d), 0.1, BIGCAP, 0.9); q.restore(); }, '#2a2444', { light: LIT, depth: 1.2, shadow: 1.2 });
    P.draw((q) => { q.fillStyle = rgba('#2a2040', 0.07); q.fillRect(-5, 0, 10, CARD[1] / 2); q.fillStyle = rgba('#1a1430', 0.75); q.fillRect(-5, CARD[1] / 2 - 0.05, 10, 0.1); q.fillStyle = rgba('#ffffff', 0.5); q.fillRect(-5, CARD[1] / 2 - 0.13, 10, 0.07);
      q.fillStyle = '#4a3b52'; for (const s of [-1, 1]) rrect(q, s * 4.5 - 0.28, CARD[1] / 2 - 0.5, 0.56, 1.0, 0.12); });
    P.innerShade('#2a2040', { alpha: 0.22, blurPx: 10 }); }], at[0], at[1], 0, { ppu: 70, edge: 0.07, t: 0.09 });
  return { c: [at[0], at[1] + CARD[1] / 2] }; });

// ---- 5. flashes ----------------------------------------------------------------------------------------------------------------------
const starPts = (n, R, r, cy, rot = 0) => Array.from({ length: n * 2 }, (_, i) => { const a = PI / 2 + rot + i * PI / n, k = i % 2 ? r : R; return [Math.cos(a) * k, cy + Math.sin(a) * k]; });
piece('flash_ok', 150, (g) => { put(g, [starPts(16, 13, 8.2, 13), (P) => { P.fill('#f6cc3e'); P.felt(0.5);
  P.layer(starPts(16, 9.6, 6.4, 13, PI / 16), '#f08a2e', { light: LIT, depth: 1.2 }); P.layer(starPts(16, 6.6, 4.6, 13), '#fff3c8', { light: LIT, depth: 1.2 });
  P.innerShade('#5a2a10', { alpha: 0.2, blurPx: 12 }); }], 0, -13, 0, { ppu: 50, edge: 0.09, t: 0.09 }); return {}; });
piece('flash_bad', 160, (g) => { put(g, drawn((q, ink) => { for (const [c, w, l] of [[C.red, 2.6, 7.4], ['#f08a8a', 1.0, 6.4]]) for (const a of [PI / 4, -PI / 4]) { q.fillStyle = ink(c); q.save(); q.translate(0, 6); q.rotate(a); q.beginPath(); q.roundRect(-l, -w / 2, 2 * l, w, w * 0.3); q.fill(); q.restore(); } }, 12.4, 12.2), 0, -6, 0, { ppu: 60, edge: 0.08, t: 0.09 }); return {}; });

// ---- 6. the mascot: a fox in a fairground vest (a puppet: body, three heads on one neck, two arms on brads) -------------------------
const FOX = '#f0822e', FOXD = '#c9601e', FUR = '#fff3dc', BROWN = '#5a3524';
function foxHead(q, ink, mood) {
  const ear = (s) => mood === 'sad' ? [[s * 1.5, 3.9], [s * 3.5, 3.5], [s * 2.3, 2.6]] : [[s * 2.45, 3.3], [s * 2.05, 5.5], [s * 0.6, 4.3]];
  for (const s of [-1, 1]) { q.fillStyle = ink(FOX); poly(q, ear(s)); const e = ear(s), m = [(e[0][0] + e[1][0] + e[2][0]) / 3, (e[0][1] + e[1][1] + e[2][1]) / 3]; q.fillStyle = ink(BROWN, 'print'); poly(q, e.map(([x, y]) => [m[0] + (x - m[0]) * 0.5, m[1] + (y - m[1]) * 0.5])); }
  q.fillStyle = ink(FOX); ell(q, 0, 2.4, 2.6, 2.15);
  q.fillStyle = ink(FUR); fillE(q, [[-1.35, 1.55, 1.45, 1.15], [1.35, 1.55, 1.45, 1.15]]);
  q.fillStyle = ink(FUR); ell(q, -0.2, 1.45, 1.05, 0.8);
  pr(q, ink, C.ink); ell(q, -0.4, 1.85, 0.3, 0.21);
  q.lineWidth = 0.11; q.lineCap = 'round';
  if (mood === 'joy') {
    for (const x of [-1.3, 0.8]) { q.strokeStyle = ink(C.ink, 'print'); q.beginPath(); q.ellipse(x, 2.7, 0.34, 0.3, 0, PI * 0.1, PI * 0.9); q.stroke(); }
    pr(q, ink, '#8a2430'); q.beginPath(); q.moveTo(0.45, 1.3); q.ellipse(-0.3, 1.3, 0.75, 0.8, 0, 0, PI, true); q.closePath(); q.fill(); pr(q, ink, C.pink); ell(q, -0.3, 0.82, 0.4, 0.25);
    for (const x of [-1.9, 1.5]) { pr(q, ink, C.pink); ell(q, x, 2.05, 0.34, 0.22); }
  } else if (mood === 'sad') {
    for (const x of [-1.3, 0.8]) { pr(q, ink, C.ink); ell(q, x, 2.6, 0.22, 0.27); }
    for (const [x, s] of [[-1.3, 1], [0.8, -1]]) { q.strokeStyle = ink(C.ink, 'print'); q.beginPath(); q.moveTo(x - 0.45, 3.1 - s * 0.24); q.lineTo(x + 0.45, 3.1 + s * 0.24); q.stroke(); }
    for (const x of [-1.55, 1.05]) { q.fillStyle = ink('#7fc8ea'); leaf(q, x, 2.25, 0.95, -PI / 2, 0.42); }
    q.strokeStyle = ink(C.ink, 'print'); q.beginPath(); q.stroke(); pr(q, ink, '#8a2430'); q.beginPath(); q.ellipse(-0.3, 0.72, 0.5, 0.42, 0, 0, PI); q.closePath(); q.fill();
  } else {
    for (const x of [-1.3, 0.8]) { pr(q, ink, '#fffaf0'); ell(q, x, 2.7, 0.36, 0.42); pr(q, ink, C.ink); ell(q, x - 0.1, 2.68, 0.22, 0.28); pr(q, ink, '#ffffff'); ell(q, x - 0.02, 2.8, 0.08); }
    q.strokeStyle = ink(C.ink, 'print'); q.beginPath(); q.ellipse(-0.3, 1.3, 0.4, 0.26, 0, PI * 1.15, PI * 1.85); q.stroke();
  }
}
const MX = 352, MY = 228, NECK = [0, 5.75], SH = [[-1.75, 4.85], [1.75, 4.85]];
const mAt = (p) => { const o = U(MX, MY); return [o[0] + p[0], o[1] + p[1]]; };
piece('m_body', 200, (g) => { put(g, drawn((q, ink) => {
  q.fillStyle = ink(FOX); limb(q, 1.2, 2.0, 3.7, 2.0, 3.5, 4.5, 1.5, 1.35); q.fillStyle = ink(FUR); ell(q, 3.5, 4.65, 0.72, 0.9);
  for (const x of [-1.3, 0.3]) { q.fillStyle = ink(BROWN); rrect(q, x, 0.1, 1.0, 1.9, 0.4); q.fillStyle = ink(BROWN); ell(q, x + 0.3, 0.32, 0.85, 0.32); }
  q.fillStyle = ink(FOX); fillE(q, [[0, 3.3, 2.05, 2.3], [0, 4.7, 1.55, 1.0]]);
  q.fillStyle = ink(FUR); ell(q, -0.15, 3.0, 1.15, 1.5);
  for (const s of [-1, 1]) { q.fillStyle = ink(C.teal); poly(q, [[s * 1.75, 5.2], [s * 0.45, 5.3], [s * 0.95, 1.7], [s * 2.05, 2.3]]); pr(q, ink, C.brass); ell(q, s * 1.2, 3.2, 0.13); pr(q, ink, C.brass); ell(q, s * 1.3, 2.5, 0.13); }
  q.fillStyle = ink(C.red); poly(q, [[0, 5.3], [-1.0, 5.85], [-1.0, 4.75]]); q.fillStyle = ink(C.red); poly(q, [[0, 5.3], [1.0, 5.85], [1.0, 4.75]]); q.fillStyle = ink(C.redD); ell(q, 0, 5.3, 0.3);
  for (const s of SH) { q.fillStyle = ink(C.brassD); ell(q, s[0], s[1], 0.14); }
}, 9.0, 6.2), ...mAt([0, 0]), 0, SP); return {}; });
for (const mood of ['', 'joy', 'sad']) piece('m_head' + (mood ? '_' + mood : ''), 210, (g) => { const at = mAt(NECK); put(g, drawn((q, ink) => foxHead(q, ink, mood), 7.4, 5.8), at[0], at[1], 0, SP); return { p: at }; });
SH.forEach((s, i) => piece('m_arm_' + 'ab'[i], 220 + i, (g) => { const at = mAt(s);
  put(g, drawn((q, ink) => { q.fillStyle = ink(BROWN); ell(q, 0, 0.55, 0.6, 0.55); q.fillStyle = ink(FOX); rrect(q, -0.5, 0.75, 1.0, 3.05, 0.5); q.fillStyle = ink(C.teal); q.beginPath(); q.roundRect(-0.5, 2.7, 1.0, 1.1, [0, 0, 0.5, 0.5]); q.fill(); q.fillStyle = ink(C.brassD); ell(q, 0, 3.3, 0.14); pr(q, ink, C.brass); ell(q, 0, 3.3, 0.1); }, 1.6, 4.0), at[0], at[1] - 3.3, 0, SP);
  return { p: at }; }));

// ---- 7. streak lamps, the small clock, confetti, the 67 token ------------------------------------------------------------------------
[['lamp_on', '#ffe27a', '#f6b83a'], ['lamp_off', '#5a5470', '#3f3a55']].forEach(([n, c, c2], i) => piece(n, 300 + i, (g) => { const at = [-20 + i * 3, 8];
  put(g, drawn((q, ink) => { q.fillStyle = ink(C.plum); rrect(q, -0.3, 0, 0.6, 0.5, 0.1); q.fillStyle = ink(C.brass); ell(q, 0, 0.95, 0.68); q.fillStyle = ink(c2); ell(q, 0, 0.95, 0.52); pr(q, ink, c); ell(q, -0.03, 0.98, 0.4); pr(q, ink, i ? '#8a84a0' : '#fffbe6'); ell(q, -0.15, 1.12, 0.13); }, 1.7, 1.8, { finish: false }), at[0], at[1], 0, { ...SP, ppu: 140 });
  return { c: [at[0], at[1] + 0.85] }; }));
const SCAP = 1.5;
for (let d = 0; d < 10; d++) piece('digit_' + d, 310 + d, (g) => { const at = [-12 + d * 2.4, 8]; put(g, numeral((q, fat) => glyph(q, String(d), fat, SCAP, 0.9), C.coral, '#fff6e0', 2.2, 2.3, 0.24), at[0], at[1], 0, { ...SP, ppu: 150 }); return { c: [at[0], at[1] + 0.35 + SCAP / 2] }; });
piece('colon', 325, (g) => { const at = [13, 8]; for (const k of [0.25, 0.75]) put(g, numeral((q, fat) => ell(q, 0, 0.35 + SCAP * k, 0.12 + fat / 2), C.coral, '#fff6e0', 1.2, 2.3, 0.24), at[0], at[1], 0, { ...SP, ppu: 150 }); return { c: [at[0], at[1] + 0.35 + SCAP / 2] }; });
piece('confetti_a', 330, (g) => { put(g, drawn((q, ink) => { q.fillStyle = ink(C.red); q.save(); q.translate(0, 0.55); q.rotate(0.5); rrect(q, -0.5, -0.2, 1.0, 0.4, 0.06); q.restore(); }, 1.3, 1.2, { finish: false }), -20, 4, 0, { ...SP, ppu: 150, edge: 0.03 }); return { c: [-20, 4.55] }; });
piece('confetti_b', 331, (g) => { put(g, drawn((q, ink) => { q.fillStyle = ink(C.teal); poly(q, [[-0.45, 0.15], [0.5, 0.3], [-0.05, 1.0]]); }, 1.3, 1.2, { finish: false }), -17, 4, 0, { ...SP, ppu: 150, edge: 0.03 }); return { c: [-17, 4.55] }; });
piece('confetti_c', 332, (g) => { put(g, drawn((q, ink) => { q.fillStyle = ink(C.yel); ell(q, 0, 0.55, 0.42); pr(q, ink, '#fff3c8'); ell(q, -0.1, 0.65, 0.14); }, 1.3, 1.2, { finish: false }), -14, 4, 0, { ...SP, ppu: 150, edge: 0.03 }); return { c: [-14, 4.55] }; });
piece('coin', 340, (g) => { put(g, [Array.from({ length: 64 }, (_, i) => [Math.cos(i / 64 * 2 * PI) * 1.3, 1.3 + Math.sin(i / 64 * 2 * PI) * 1.3]), (P) => { P.fill('#e0a030'); P.felt(0.4);
  P.layer((q) => ell(q, 0, 1.3, 1.02), '#f6cc3e', { light: LIT, depth: 0.7 });
  P.layer((q) => { q.save(); q.translate(0, 0.85 - 0.35); glyph(q, '67', 0.02, 0.92, 0.86); q.restore(); }, '#2a2444', { light: LIT, depth: 0.5, shadow: 0.5 });
  P.draw((q) => { q.fillStyle = '#fff3c8'; for (let i = 0; i < 12; i++) { const a = i / 12 * 2 * PI; ell(q, Math.cos(a) * 1.16, 1.3 + Math.sin(a) * 1.16, 0.045); } }); }], -9, 3.5, 0, { ...SP, ppu: 150 }); return {}; });

// ---- 8. the prizes on the counter, day by day (each stands on its bottom middle; at most 22 x 26 units) ------------------------------
const day = (name, i, draw) => part('day_' + name, 400 + i * 5, [40 + i * 30, 250], [26, 28], (q, ink, T) => draw(q, ink, T, 40 + i * 30, 250), {}, { ppu: 140, edge: 0.045 });
day('balloon', 0, (q, ink, T, x, y) => { q.fillStyle = ink(C.plum); T.rr(q, x - 0.5, y - 12, x + 0.5, y - 2, 0.2); q.fillStyle = ink(C.kraftD); T.rr(q, x - 4, y - 4, x + 4, y, 1);
  q.fillStyle = ink(C.red); T.pl(q, [[x - 1.6, y - 11], [x + 1.6, y - 11], [x, y - 13.5]]); q.fillStyle = ink(C.red); T.el(q, x, y - 18.5, 7, 7.5); pr(q, ink, '#f6a08a'); T.el(q, x - 2.6, y - 21.5, 1.6, 2.4, 0.5); });
day('ticket', 1, (q, ink, T, x, y) => { q.fillStyle = ink(C.kraftD); T.rr(q, x - 6, y - 3, x + 6, y, 1);
  q.fillStyle = ink('#fff3c8'); T.pl(q, [[x - 9, y - 4], [x + 6, y - 2.5], [x + 9.5, y - 21], [x - 5.5, y - 22.5]]);
  q.fillStyle = ink(C.red); const [sx, sy] = T.L(x + 0.3, y - 12.5); starPath(q, sx, sy, 0.52, 0.48, 5, 0.15);
  for (let i = 0; i < 5; i++) { pr(q, ink, C.coral); T.el(q, x - 7.6 + i * 0.75, y - 5.6 - i * 3.6, 0.7); } });
day('cup', 2, (q, ink, T, x, y) => { q.fillStyle = ink(C.teal); T.lm(q, x + 1, y - 18, x + 3, y - 23, x + 5.5, y - 25.5, 1.6, 1.4);
  q.fillStyle = ink('#fff3dc'); T.pl(q, [[x - 7.5, y - 18], [x + 7.5, y - 18], [x + 5.5, y], [x - 5.5, y]]);
  for (const dx of [-4.5, 0, 4.5]) { q.fillStyle = ink(C.red); T.pl(q, [[x + dx - 1.3, y - 18], [x + dx + 1.3, y - 18], [x + dx * 0.74 + 1.0, y], [x + dx * 0.74 - 1.0, y]]); }
  q.fillStyle = ink('#fff8ea'); T.rr(q, x - 8.5, y - 20.5, x + 8.5, y - 17, 1.4); });
day('bell', 3, (q, ink, T, x, y) => { q.fillStyle = ink(C.brassD); T.el(q, x, y - 2.2, 2.2);
  q.fillStyle = ink('#f6cc3e'); const [cx, cy] = T.L(x, y - 5); q.beginPath(); q.moveTo(cx - 1.0, cy); q.lineTo(cx - 0.8, cy + 0.6); q.quadraticCurveTo(cx - 0.75, cy + 1.6, cx, cy + 1.6); q.quadraticCurveTo(cx + 0.75, cy + 1.6, cx + 0.8, cy + 0.6); q.lineTo(cx + 1.0, cy); q.closePath(); q.fill();
  q.fillStyle = ink('#e0a030'); T.rr(q, x - 10.5, y - 7, x + 10.5, y - 4, 1.4);
  q.fillStyle = ink(C.red); T.pl(q, [[x, y - 22], [x - 5, y - 25.5], [x - 5, y - 19]]); q.fillStyle = ink(C.red); T.pl(q, [[x, y - 22], [x + 5, y - 25.5], [x + 5, y - 19]]); q.fillStyle = ink(C.redD); T.el(q, x, y - 22, 1.5);
  pr(q, ink, '#fff3c8'); T.el(q, x - 3, y - 14, 1.2, 3, 0.3); });
day('dice', 4, (q, ink, T, x, y) => { q.fillStyle = ink('#fff8ea'); const [cx, cy] = T.L(x, y - 9.5); q.save(); q.translate(cx, cy); q.rotate(0.14); rrect(q, -0.92, -0.92, 1.84, 1.84, 0.32); q.restore();
  for (const [dx, dy] of [[-0.45, 0.45], [0.45, -0.45], [0, 0], [-0.45, -0.45], [0.45, 0.45]]) { pr(q, ink, C.red); const a = 0.14; ell(q, cx + dx * Math.cos(a) - dy * Math.sin(a), cy + dx * Math.sin(a) + dy * Math.cos(a), 0.16); } });
day('star', 5, (q, ink, T, x, y) => { q.fillStyle = ink(C.kraftD); T.rr(q, x - 5, y - 3, x + 5, y, 1); q.fillStyle = ink(C.plum); T.rr(q, x - 0.6, y - 10, x + 0.6, y - 2, 0.2);
  q.fillStyle = ink('#f6cc3e'); const [cx, cy] = T.L(x, y - 14.5); starPath(q, cx, cy, 1.08, 0.52); q.fillStyle = ink('#fbe08c'); starPath(q, cx, cy, 0.6, 0.55);
  for (const s of [-1, 1]) { pr(q, ink, C.ink); ell(q, cx + s * 0.2, cy + 0.05, 0.06, 0.08); } });
day('bear', 6, (q, ink, T, x, y) => { const b = '#b9783e', bl = '#e6c08a';
  q.fillStyle = ink(b); fillE(q, [[...T.L(x - 6, y - 21.5), 0.3], [...T.L(x + 6, y - 21.5), 0.3]]);
  for (const s of [-1, 1]) { q.fillStyle = ink(b); T.el(q, x + s * 7, y - 9, 2.6, 3.4, s * 0.5); q.fillStyle = ink(b); T.el(q, x + s * 5, y - 2.4, 3.4, 2.4); pr(q, ink, bl); T.el(q, x + s * 5.4, y - 2.2, 1.6, 1.2); }
  q.fillStyle = ink(b); T.el(q, x, y - 8, 7, 7.5); q.fillStyle = ink(bl); T.el(q, x, y - 7, 4, 4.6);
  q.fillStyle = ink(b); T.el(q, x, y - 18, 7, 6.2); q.fillStyle = ink(bl); T.el(q, x, y - 16.6, 3, 2.3);
  pr(q, ink, C.ink); T.el(q, x, y - 17.4, 1.1, 0.8); for (const s of [-1, 1]) { pr(q, ink, C.ink); T.el(q, x + s * 3, y - 19.6, 0.8); }
  q.fillStyle = ink(C.red); T.pl(q, [[x, y - 12.6], [x - 3.4, y - 14.4], [x - 3.4, y - 10.8]]); q.fillStyle = ink(C.red); T.pl(q, [[x, y - 12.6], [x + 3.4, y - 14.4], [x + 3.4, y - 10.8]]); });
day('crown', 7, (q, ink, T, x, y) => { q.fillStyle = ink('#b8345e'); T.rr(q, x - 10.5, y - 6, x + 10.5, y, 2.8); for (const s of [-1, 1]) { q.fillStyle = ink('#f6cc3e'); T.el(q, x + s * 10.2, y - 3, 1.4); }
  q.fillStyle = ink('#f6cc3e'); T.pl(q, [[x - 8.5, y - 5], [x + 8.5, y - 5], [x + 9.5, y - 21], [x + 4.5, y - 13.5], [x, y - 23.5], [x - 4.5, y - 13.5], [x - 9.5, y - 21]]);
  q.fillStyle = ink('#e0a030'); T.rr(q, x - 8.7, y - 9.5, x + 8.7, y - 5, 1);
  for (const [dx, c] of [[-5, C.teal], [0, C.red], [5, C.teal]]) { pr(q, ink, c); T.el(q, x + dx, y - 7.2, 1.3); }
  for (const [dx, dy] of [[-9.5, 21.5], [0, 24], [9.5, 21.5]]) { q.fillStyle = ink('#fff3c8'); T.el(q, x + dx, y - dy, 1.5); } });

// ---- 9. the booth (bg.png): one render with its real shadows --------------------------------------------------------------------------
piece('bg', 500, (g) => {
  flatCard(g, [[-28, -14], [28, -14], [28, 14], [-28, 14]], '#2f7078', 0, (P) => {
    P.layer((q) => { for (let i = 0; i < 12; i++) { const [x] = U(20 + i * 46, 0); q.fillRect(x, -14, 2.3, 28); } }, '#37808a', { light: LIT, depth: 0.4, lip: 0.4, shadow: 0.5 });
    P.layer((q) => { for (let i = 0; i < 11; i++) { const [x, y] = U(312 + (i % 4) * 58 + (i % 3) * 9, 124 + Math.floor(i / 4) * 44 + (i % 2) * 14); starPath(q, x, y, 0.34, 0.48); } }, '#6fb0b0', { light: LIT, depth: 0.3, shadow: 0, lip: 0 }); }, { edge: 0 });
  // the awning's scalloped valance along the top
  put(g, [(() => { const p = [[-28, 14], [28, 14]]; for (let i = 0; i <= 20; i++) { const cx = 27.3 - i * 2.73; for (let k = 0; k <= 10; k++) { const a = -k / 10 * PI; p.push([cx + Math.cos(a) * 1.365 - 1.365, 12.2 + Math.sin(a) * 1.0]); } } return p; })(), (P) => { P.fill('#fff3dc'); P.felt(0.5);
    P.layer((q) => { for (let i = 0; i < 21; i += 2) q.fillRect(27.3 - i * 2.73 - 2.73, 10, 2.73, 5); }, C.red, { light: LIT, depth: 0.6, shadow: 0.4 }); }], 0, 0, 0.2, BG);
  // the best-score plaque (hangs from the awning between the board and the clock)
  bgPart(g, 0.25, [361, 54], [92, 42], (q, ink, T) => { for (const x of [334, 388]) { q.fillStyle = ink(C.plum); T.rr(q, x - 0.6, 14, x + 0.6, 31, 0.2); }
    q.fillStyle = ink(C.kraftD); T.rr(q, 318, 28, 404, 52, 4); q.fillStyle = ink('#fff3dc'); T.rr(q, 320.5, 30.5, 401.5, 49.5, 3);
    q.fillStyle = ink(C.yel); const [sx, sy] = T.L(332, 40); starPath(q, sx, sy, 0.62, 0.5); });
  // the streak board (top left) and the clock sign (top right)
  bgPart(g, 0.3, [77, 52], [124, 44], (q, ink, T) => { q.fillStyle = ink(C.kraftD); T.rr(q, 18, 12, 136, 52, 5); q.fillStyle = ink('#fff3dc'); T.rr(q, 21, 15, 133, 49, 3.5); });
  bgPart(g, 0.3, [459, 62], [96, 56], (q, ink, T) => { for (const x of [430, 488]) { q.fillStyle = ink(C.plum); T.rr(q, x - 0.6, 8, x + 0.6, 24, 0.2); }
    q.fillStyle = ink(C.yel); T.rr(q, 414, 20, 504, 60, 6); q.fillStyle = ink('#2a2444'); T.rr(q, 418, 24, 500, 56, 4); });
  // the prize shelf above the mascot
  bgPart(g, 0.3, [410, 116], [216, 18], (q, ink, T) => { for (const x of [313, 507]) { q.fillStyle = ink(C.woodD); T.pl(q, [[x - 2.5, 103], [x + 2.5, 103], [x + 2.5, 110], [x - 2.5, 115]]); } q.fillStyle = ink(C.woodL); T.rr(q, 304, 100, 516, 106, 1.2); });
  // the board's frame: a marquee with bulbs, on two posts
  bgPart(g, 0.3, [190, 232], [230, 190], (q, ink, T) => { for (const x of [112, 268]) { q.fillStyle = ink(C.woodD); T.rr(q, x - 5, 194, x + 5, 232, 1); }
    q.fillStyle = ink(C.yel); T.rr(q, 160, 44, 220, 64, 9); q.fillStyle = ink(C.red); const [sx, sy] = T.L(190, 51); starPath(q, sx, sy, 0.55, 0.5);
    q.fillStyle = ink(C.red); T.rr(q, 82, 54, 298, 202, 11); q.fillStyle = ink('#1f1a36'); T.rr(q, 93, 65, 287, 191, 5);
    q.fillStyle = ink('#ffe9a0'); q.beginPath(); for (let i = 0; i < 15; i++) { E(q, ...T.L(92 + i * 14, 59.5), 0.3); E(q, ...T.L(92 + i * 14, 196.5), 0.3); } for (let j = 1; j < 10; j++) { E(q, ...T.L(87.5, 59.5 + j * 13.7), 0.3); E(q, ...T.L(292.5, 59.5 + j * 13.7), 0.3); } q.fill(); });
  // the counter: a wooden top, a striped front
  flatCard(g, R4(-20, 232, 540, 280), '#fff3dc', 0.6, (P) => { P.layer((q) => { for (let i = 0; i < 14; i++) { const [x] = U(-10 + i * 42, 0); q.fillRect(x, -14, 2.1, 5); } }, C.red, { light: LIT, depth: 0.6, shadow: 0.5 }); });
  flatCard(g, R4(-20, 225, 540, 235), C.woodL, 0.7, null, { t: 0.1 });
});

// ---- 10. the same booth recomposed for the SQUARE 2x2 widget (bg_sq.png, 260 x 260 units, no clock) ---------------------------------
// Rendered inside the wide frame: square unit sx lies at wide unit sx + 130; tools/build.py cuts px 390..1170 out of the render.
piece('bg_sq', 600, (g) => { const X = 130;
  flatCard(g, [[-28, -14], [28, -14], [28, 14], [-28, 14]], '#2f7078', 0, (P) => {
    P.layer((q) => { for (let i = 0; i < 12; i++) { const [x] = U(20 + i * 46, 0); q.fillRect(x, -14, 2.3, 28); } }, '#37808a', { light: LIT, depth: 0.4, lip: 0.4, shadow: 0.5 }); }, { edge: 0 });
  put(g, [(() => { const p = [[-28, 14], [28, 14]]; for (let i = 0; i <= 20; i++) { const cx = 27.3 - i * 2.73; for (let k = 0; k <= 10; k++) { const a = -k / 10 * PI; p.push([cx + Math.cos(a) * 1.365 - 1.365, 12.4 + Math.sin(a) * 1.0]); } } return p; })(), (P) => { P.fill('#fff3dc'); P.felt(0.5);
    P.layer((q) => { for (let i = 0; i < 21; i += 2) q.fillRect(27.3 - i * 2.73 - 2.73, 10, 2.73, 5); }, C.red, { light: LIT, depth: 0.6, shadow: 0.4 }); }], 0, 0, 0.2, BG);
  // the streak plate (five lamps) and the best-score plaque, side by side above the board
  bgPart(g, 0.3, [X + 68, 50], [120, 32], (q, ink, T) => { q.fillStyle = ink(C.kraftD); T.rr(q, X + 10, 20, X + 126, 50, 5); q.fillStyle = ink('#fff3dc'); T.rr(q, X + 13, 23, X + 123, 47, 3.5); });
  bgPart(g, 0.3, [X + 193, 50], [116, 32], (q, ink, T) => { q.fillStyle = ink(C.kraftD); T.rr(q, X + 136, 22, X + 250, 48, 4); q.fillStyle = ink('#fff3dc'); T.rr(q, X + 138.5, 24.5, X + 247.5, 45.5, 3);
    q.fillStyle = ink(C.yel); const [sx, sy] = T.L(X + 151, 35); starPath(q, sx, sy, 0.62, 0.5); });
  // the board's frame, the same size as in the wide scene, centred
  bgPart(g, 0.3, [X + 130, 232], [230, 182], (q, ink, T) => { for (const x of [X + 52, X + 208]) { q.fillStyle = ink(C.woodD); T.rr(q, x - 5, 194, x + 5, 232, 1); }
    q.fillStyle = ink(C.red); T.rr(q, X + 22, 54, X + 238, 202, 11); q.fillStyle = ink('#1f1a36'); T.rr(q, X + 33, 65, X + 227, 191, 5);
    q.fillStyle = ink('#ffe9a0'); q.beginPath(); for (let i = 0; i < 15; i++) { E(q, ...T.L(X + 32 + i * 14, 59.5), 0.3); E(q, ...T.L(X + 32 + i * 14, 196.5), 0.3); } for (let j = 1; j < 10; j++) { E(q, ...T.L(X + 27.5, 59.5 + j * 13.7), 0.3); E(q, ...T.L(X + 232.5, 59.5 + j * 13.7), 0.3); } q.fill(); });
  // the counter (the prizes stand on it)
  flatCard(g, R4(-20, 236, 540, 280), '#fff3dc', 0.6, (P) => { P.layer((q) => { for (let i = 0; i < 14; i++) { const [x] = U(-10 + i * 42 + 4, 0); q.fillRect(x, -14, 2.1, 5); } }, C.red, { light: LIT, depth: 0.6, shadow: 0.5 }); });
  flatCard(g, R4(-20, 228, 540, 239), C.woodL, 0.7, null, { t: 0.1 });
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
