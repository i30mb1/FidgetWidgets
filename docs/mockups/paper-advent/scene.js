// paper-advent / scene.js: a papercraft advent calendar, the art of a 4x2 home-screen widget (1560x780).
// Built with the papercraft skill's harness (harness.js, as is) and kit (lib/); every piece is designed for this brief.
//
// PAPER SPEC
// BRIEF     a pop-up page in December: left, a standing board that counts the days to New Year (cut red digits, a row
//           of flip cards h:m:s); right, a small red house whose one window-door opens on today's gift; firs, drifts.
//           2:1 widget frame, chunky, few and big, readable at 520x260; no sky; a snowman is a gift, not scenery.
// SUBJECT   the door: shut with the day number, then open with a layered gift card standing on the sill.
// STOCK     cardstock, quiet fibre; kraft backs; a cool stock so snow never goes beige.
// PALETTE   snow page #dfe5f1 / #cdd6ea / #f1f3f8 (never white), shadow blue-violet (leak #6e6fb4),
//           barn red #c2423a / #a5332f, fir #2f6b55 / #4b8c6a / #234f45, kraft #b98b5e / #8a6240, gold #e3b04b,
//           cream #f6ecd6, plum-navy (flip cards, interior) #3a385c, ink #33283a (never black).
// LIGHT     warm key #ffe6c8 from the left (-0.8, 0.95, 0.55): shadows fall right and behind; cool frontal fill.
// LENS      fov 19, 38 deg down, dist 42.8; a wide sharp band over the board and the house, soft blur at the far
//           tree tops and the front drifts; no falloff / vignette (sprites must look right wherever they are placed).
// GROUND    the page is snow: cool washes, a trodden path that bends twice to the door, footprints, sparkles, twigs.
// LAYOUT    board left (x -12.6..-0.4), house right (x 3.2..12), tall firs behind and at the edges, drifts and small
//           props in front, the gap between board and house kept free for the open door leaf.
// TYPES     layered cards: board; box fold + cards: house (opening cut through, dark back card, sill, chimney prism);
//           full cross: firs; landform sails: drifts; cards: lantern, mailbox, holly, logs, gifts, digits, door leaf.
// MOTION    none here: exported settled; the phone sways sprites about the hinge and folds the gift up by scaling Y.
// BANNED    gloss, white, black, grey shadows, thin lines, sticker halos, a horizon.
//
// URL: ?state=days,hms,door,num,gift (e.g. 31,123456,shut,1,0), ?only=NN, ?bg=black|white, ?job=one|shots|export|sprites|gifts
import * as THREE from 'three';
import * as P2 from 'papercraft/lib/paperkit-2d.js';
import { makeCard, crossCard, boxFold, prismFold } from 'papercraft/lib/paperkit-3d.js';
import { createHarness } from './harness.js';
import { makeGifts } from './gifts.js';

const Q = new URLSearchParams(location.search);
const post = (path, body) => fetch(path, { method: 'POST', body });
const log = (...a) => { console.log(...a); if (Q.has('job')) post('/log', a.map((v) => (typeof v === 'string' ? v : JSON.stringify(v))).join(' ')); };
addEventListener('error', (e) => { if (Q.has('job')) post('/log', 'ERROR ' + e.message + ' @' + (e.filename || '').split('/').pop() + ':' + e.lineno).then(() => post('/done', '')); });
addEventListener('unhandledrejection', (e) => { if (Q.has('job')) post('/log', 'REJECTION ' + (e.reason && (e.reason.stack || e.reason.message) || e.reason)).then(() => post('/done', '')); });
{ const w0 = console.warn; console.warn = (...a) => { w0(...a); if (Q.has('job')) post('/log', 'warn: ' + a.join(' ')); }; }

// ---- 1. palette ---------------------------------------------------------------------------------------------------
const C = {
  snow: '#e6ebf5', snowBlue: '#cbd5ea', snowLilac: '#d6d4ea', snowLight: '#f0f2f8', snowCard: '#eef1f7', snowShade: '#b9c3e0', path: '#cfd7ea',
  red: '#c2423a', redDark: '#a5332f', redLight: '#dc5a4a', pink: '#eb9c94',
  fir: '#2f6b55', firLight: '#4b8c6a', firDark: '#234f45', spruce: '#3a7773', mint: '#9cc7a5',
  kraft: '#b98b5e', kraftDark: '#8a6240', kraftLight: '#d3ab7c', gold: '#e3b04b', goldLight: '#f3d27c', cream: '#f6ecd6', creamDark: '#e6d6b6',
  navy: '#3a385c', navyLight: '#5a5a8a', plum: '#4a3558', sky: '#7fb0d8', teal: '#3f9590', orange: '#ea8a3a', ink: '#33283a', leak: '#6e6fb4',
};
const sh = P2.shade, mix = P2.mix, rgba = P2.rgba, D = P2.draw2, PI = Math.PI;

// ---- 2. the harness: camera, light, lens --------------------------------------------------------------------------
const PITCH = 38;
const H = createHarness({
  ground: C.snow, stock: '#f1f1f4', size: [1560, 780], bounds: { x0: -34, x1: 34, z0: -34, z1: 22 },
  view: { pitch: PITCH, dist: 46, fov: 19, target: [0, 6.4, 0] }, focus: [0, 4.5, 0.5],
  light: { target: new THREE.Vector3(0, 0, -1), key: '#ffe6c8', keyIntensity: 3.05, keyDir: [-0.8, 0.95, 0.55], fill: '#e6e6f4', fillIntensity: 0.6,
    sky: '#eef0fb', ground: '#c4cbe6', skyIntensity: 0.32, shadowExtent: 26, distance: 100, mapSize: 4096, leak: C.leak, softness: 0.2, maxPenumbra: 0.9 },
  lens: { focusBand: 0.6, ramp: 0.4, maxBlur: 9, greenDesat: 0.05, exposure: 0.86, contrast: 1.12, saturation: 1.02, tint: [1.01, 0.995, 1.0],
    haze: '#dfe4f2', hazeStart: 22, hazeEnd: 60, hazeAmount: 0.14, vignette: 0, falloff: 0, falloffTint: 0, aoTint: '#4a4a8a', shadowTint: '#2a2a58',
    edgeLineColor: '#a9a6c6' },
});
const FW = 1560, FH = 780;

// ---- 3. the printed page: snow -------------------------------------------------------------------------------------
const PATH = P2.pathLine([[-3.5, 9.5], [-1.2, 6.6], [2.6, 4.9], [5.6, 4.4], [7.6, 2.9], [7.9, 1.6]]);
const PATH2 = P2.pathLine([[2.2, 5.0], [-1.5, 3.6], [-5.5, 3.2], [-7.5, 2.0]]);
const sheet = H.printGround(({ g, ppu, X, Z, rnd, washes, torn, bandOf, drifts }) => {
  const B = H.bounds;
  washes([C.snowBlue, C.snowBlue, C.snowLight, C.snowLight, C.snowLilac]);
  const arc = (x, z, l, bow, col, lw) => { g.strokeStyle = col; g.lineWidth = lw * ppu; g.lineCap = 'round'; g.beginPath(); g.moveTo(X(x - l / 2), Z(z)); g.quadraticCurveTo(X(x), Z(z - bow), X(x + l / 2), Z(z)); g.stroke(); };
  // wind ripples: soft blue arcs and pale crests, gathered in drifts
  const mask = P2.tileNoise(128, 7, rnd), at = (x, z) => mask[(Math.floor((z - B.z0) / (B.z1 - B.z0) * 128) & 127) * 128 + (Math.floor((x - B.x0) / (B.x1 - B.x0) * 128) & 127)];
  for (let k = 0, n = Math.round((B.x1 - B.x0) * (B.z1 - B.z0) * 0.5); k < n; k++) {
    const x = B.x0 + rnd() * (B.x1 - B.x0), z = B.z0 + rnd() * (B.z1 - B.z0);
    if (rnd() > (at(x, z) > 0.56 ? 0.7 : 0.05)) continue;
    const pale = rnd() < 0.5;
    arc(x, z, 0.8 + rnd() * 1.4, 0.1 + rnd() * 0.08, pale ? rgba('#fbfbff', 0.8) : rgba(C.snowShade, 0.55), pale ? 0.13 : 0.11);
  }
  // the trodden paths: torn strips of bluer snow, a pale fringe, footprints
  for (const [path, half] of [[PATH, 0.95], [PATH2, 0.7]]) {
    torn(bandOf(path.pts, (t) => half + 0.14 * Math.sin(t * 9)), rgba(C.path, 0.95), rgba('#f6f7fc', 0.9));
    const pts = path.pts;
    for (let i = 1; i < pts.length - 1; i += 2) { const [x, z] = pts[i], [x1, z1] = pts[i + 1], a = Math.atan2(z1 - z, x1 - x), s = (i >> 1) % 2 ? 1 : -1;
      const fx = x - Math.sin(a) * 0.26 * s, fz = z + Math.cos(a) * 0.26 * s;
      g.save(); g.translate(X(fx), Z(fz)); g.rotate(a); g.fillStyle = rgba(C.snowShade, 0.85);
      g.beginPath(); g.ellipse(0, 0, 0.26 * ppu, 0.13 * ppu, 0, 0, 7); g.fill(); g.beginPath(); g.ellipse(-0.3 * ppu, 0, 0.11 * ppu, 0.1 * ppu, 0, 0, 7); g.fill();
      g.fillStyle = rgba('#f8f9fd', 0.7); g.beginPath(); g.ellipse(0.02 * ppu, 0.07 * ppu, 0.2 * ppu, 0.04 * ppu, 0, 0, 7); g.fill(); g.restore(); }
  }
  // sparkles: small cream dots and four-point glints in drifts
  drifts((px, py) => { const r = (0.04 + rnd() * 0.05) * ppu; g.fillStyle = rnd() < 0.7 ? rgba('#fbfbff', 0.9) : rgba(C.goldLight, 0.7);
    if (rnd() < 0.25) { const R = r * 3; g.beginPath(); for (let i = 0; i < 8; i++) { const a = i / 8 * 6.283, rr = i % 2 ? R * 0.28 : R; g.lineTo(px + Math.cos(a) * rr, py + Math.sin(a) * rr); } g.closePath(); g.fill(); }
    else { g.beginPath(); g.arc(px, py, r, 0, 7); g.fill(); } }, { n: 16000, inside: 0.35, outside: 0.012, threshold: 0.62 });
  // printed flat: twigs with needles, fallen cones, a line of paw prints
  const twig = (x, z, rot, s) => { g.save(); g.translate(X(x), Z(z)); g.rotate(rot); g.lineCap = 'round';
    g.strokeStyle = rgba(C.kraftDark, 0.8); g.lineWidth = 0.08 * ppu * s; g.beginPath(); g.moveTo(-0.7 * ppu * s, 0); g.lineTo(0.7 * ppu * s, 0); g.stroke();
    g.strokeStyle = rgba(C.fir, 0.85); g.lineWidth = 0.07 * ppu * s; for (let i = -3; i <= 3; i++) for (const d of [-1, 1]) { g.beginPath(); g.moveTo(i * 0.2 * ppu * s, 0); g.lineTo((i * 0.2 + 0.16) * ppu * s, d * 0.24 * ppu * s); g.stroke(); } g.restore(); };
  for (const [x, z, rot, s] of [[-13.5, 4.6, 0.4, 1], [1.0, 2.1, -0.5, 0.9], [12.6, 4.2, 0.9, 1], [-4.6, 5.8, 2.6, 0.8], [3.6, 7.0, 0.2, 1]]) twig(x, z, rot, s);
  for (const [x, z] of [[-10.6, 5.2], [10.6, 5.6], [0.2, 4.2]]) { g.fillStyle = rgba(C.snowShade, 0.8); g.beginPath(); g.ellipse(X(x + 0.06), Z(z + 0.06), 0.32 * ppu, 0.2 * ppu, 0.4, 0, 7); g.fill();
    g.fillStyle = C.kraftDark; g.beginPath(); g.ellipse(X(x), Z(z), 0.3 * ppu, 0.18 * ppu, 0.4, 0, 7); g.fill(); g.fillStyle = rgba(C.kraftLight, 0.9); for (let i = -1; i <= 1; i++) { g.beginPath(); g.ellipse(X(x + i * 0.15), Z(z + i * 0.06), 0.06 * ppu, 0.1 * ppu, 0.4, 0, 7); g.fill(); } }
  for (let i = 0; i < 9; i++) { const x = -12.5 + i * 0.75, z = 6.9 + Math.sin(i * 0.9) * 0.35 - i * 0.12, s = i % 2 ? 0.16 : -0.16;
    g.fillStyle = rgba(C.snowShade, 0.9); g.beginPath(); g.ellipse(X(x), Z(z + s), 0.11 * ppu, 0.09 * ppu, 0, 0, 7); g.fill(); for (const d of [-0.1, 0, 0.1]) { g.beginPath(); g.arc(X(x + 0.13), Z(z + s + d), 0.04 * ppu, 0, 7); g.fill(); } }
}, { ppu: 26, seed: 47 });

// ---- 4. drawing helpers -------------------------------------------------------------------------------------------
const q2 = (a, c, b, t) => { const m = 1 - t; return [m * m * a[0] + 2 * m * t * c[0] + t * t * b[0], m * m * a[1] + 2 * m * t * c[1] + t * t * b[1]]; };
const q2d = (a, c, b, t) => { const m = 1 - t; return [2 * m * (c[0] - a[0]) + 2 * t * (b[0] - c[0]), 2 * m * (c[1] - a[1]) + 2 * t * (b[1] - c[1])]; };
const poly = (g, pts) => { g.beginPath(); pts.forEach(([x, y], i) => (i ? g.lineTo(x, y) : g.moveTo(x, y))); g.closePath(); g.fill(); };
const disc = (g, x, y, r) => { g.beginPath(); g.arc(x, y, r, 0, 7); g.fill(); };
const ell = (g, x, y, rx, ry, rot = 0) => { g.beginPath(); g.ellipse(x, y, rx, ry, rot, 0, 7); g.fill(); };
const halfEll = (g, cx, rx, ry, y0 = 0) => { g.beginPath(); g.moveTo(cx - rx, y0); for (let i = 0; i <= 20; i++) { const a = PI - PI * i / 20; g.lineTo(cx + Math.cos(a) * rx, y0 + Math.sin(a) * ry); } g.closePath(); g.fill(); };
const rrect = (g, x, y, w, h, r = 0) => D.rect(g, x, y, w, h, r);
const leaf = P2.fillLeaf, limb = P2.fillLimb;
const stroke = (g, pts, w) => { g.lineWidth = w; g.lineCap = g.lineJoin = 'round'; g.beginPath(); pts.forEach(([x, y], i) => (i ? g.lineTo(x, y) : g.moveTo(x, y))); g.stroke(); };
const star = (g, x, y, R, n = 5, k = 0.45, rot = 0) => { g.beginPath(); for (let i = 0; i < n * 2; i++) { const a = PI / 2 + rot + i * PI / n, r = i % 2 ? R * k : R; g.lineTo(x + Math.cos(a) * r, y + Math.sin(a) * r); } g.closePath(); g.fill(); };
const heart = (g, x, y, s) => { g.beginPath(); g.moveTo(x, y - s * 0.9); g.bezierCurveTo(x - s * 1.5, y + s * 0.1, x - s * 0.7, y + s * 1.1, x, y + s * 0.35); g.bezierCurveTo(x + s * 0.7, y + s * 1.1, x + s * 1.5, y + s * 0.1, x, y - s * 0.9); g.fill(); };
/** Text in shape units (the print is y-up: flip it back). size = cap height-ish em in units. */
const text = (g, s, x, y, size, { font = 'bold 100px Georgia', align = 'center', rot = 0 } = {}) => { g.save(); g.translate(x, y); g.rotate(rot); g.scale(size / 100, -size / 100); g.font = font; g.textAlign = align; g.textBaseline = 'alphabetic'; g.fillText(s, 0, 0); g.restore(); };
/** A fat curved blade along a quadratic a -> c -> b, W wide, round tip. */
function blade(g, a, c, b, W, { root = 0.5, tip = 0.24, pw = 0.75, peak = 0.34, n = 16 } = {}) {
  const L = [], R = [];
  for (let i = 0; i <= n; i++) {
    const t = i / n, p = q2(a, c, b, t), d = q2d(a, c, b, t), dl = Math.hypot(d[0], d[1]) || 1;
    const prof = t < peak ? root + (1 - root) * Math.sin((t / peak) * PI / 2) : tip + (1 - tip) * Math.pow(Math.cos(((t - peak) / (1 - peak)) * PI / 2), pw);
    const w = W * prof / 2; L.push([p[0] - d[1] / dl * w, p[1] + d[0] / dl * w]); R.push([p[0] + d[1] / dl * w, p[1] - d[0] / dl * w]);
  }
  poly(g, [...L, ...R.reverse()]); disc(g, b[0], b[1], W * tip / 2);
}
/** fromDrawing, clipped to y >= 0 so the hinge base is a straight fold. */
function cut(draw, o) { return P2.fromDrawing((g) => { g.beginPath(); g.rect(-o.w, 0, o.w * 2, o.h + 1); g.clip(); draw(g); }, { res: 60, simplify: 0.7, ...o }); }
/** One drawing, cut and printed as a collage: parts back to front, { c: colour, f: (g, P) => fills, o: P.layer options,
 *  print: true for a flat printed detail, glow: 0..1 lit }. Every non-print part is a cut-paper layer (lip + shadow). */
function collage(name, w, h, parts, { base = null, shade = 0.26, speck = 0.16, felt = 0.6, free = false } = {}) {
  const drawAll = (g) => { for (const p of parts) if (!p.print) { g.fillStyle = '#000'; p.f(g, null); } };
  const pts = free ? P2.fromDrawing(drawAll, { w, h, res: 60, simplify: 0.7, name }) : cut(drawAll, { w, h, name });
  const paint = (P) => {
    P.fill(base || parts[0].c); P.felt(felt);
    for (const p of parts) {
      if (p.print) P.draw((g) => { g.fillStyle = g.strokeStyle = p.c; g.lineCap = g.lineJoin = 'round'; p.f(g, P); });
      else P.layer((g) => p.f(g, P), p.c, { felt: 0.4, ...(p.o || {}) });
      if (p.glow) P.glow((g) => { const v = Math.round(255 * p.glow); g.fillStyle = `rgb(${v},${v},${v})`; p.f(new Proxy(g, { set: (t, k, val) => { if (k !== 'fillStyle') t[k] = val; return true; }, get: (t, k) => { const x = t[k]; return typeof x === 'function' ? x.bind(t) : x; } }), P); });
    }
    if (speck) { P.marks('dot', { color: C.ink, alpha: speck * 0.6, size: 0.022, density: 0.4 }); P.marks('dot', { color: '#fffaf0', alpha: speck, size: 0.02, density: 0.3 }); }
    if (shade) P.innerShade(C.ink, { alpha: shade, blurPx: 9 });
  };
  return [pts, paint];
}
/** An outline WITH its counters: { pts, holes } of whatever draw fills (digits, rings). Box: x -w/2..w/2, y 0..h. */
function traced(draw, { w, h, res = 60, simplify = 0.6, name = '' }) {
  const pts = P2.fromDrawing(draw, { w, h, res, simplify, name });
  const pad = 2, W = Math.ceil(w * res) + pad * 2, Hh = Math.ceil(h * res) + pad * 2;
  const c = document.createElement('canvas'); c.width = W; c.height = Hh; const g = c.getContext('2d', { willReadFrequently: true });
  g.setTransform(res, 0, 0, -res, pad + (w / 2) * res, Hh - pad); g.fillStyle = '#000'; draw(g);
  const d = g.getImageData(0, 0, W, Hh).data, lab = new Int32Array(W * Hh);
  for (let i = 0; i < W * Hh; i++) lab[i] = d[i * 4 + 3] > 127 ? -1 : 0;
  const flood = (s, v) => { const st = [s]; lab[s] = v; let n = 0; const px = []; while (st.length) { const p = st.pop(), x = p % W, y = (p - x) / W; n++; px.push(p);
    for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const nx = x + dx, ny = y + dy; if (nx < 0 || ny < 0 || nx >= W || ny >= Hh) continue; const q = ny * W + nx; if (lab[q] === 0) { lab[q] = v; st.push(q); } } } return px; };
  flood(0, 1);
  const holes = [];
  for (let i = 0; i < W * Hh; i++) if (lab[i] === 0) { const px = flood(i, 2 + holes.length); if (px.length < 14) continue;
    const m = document.createElement('canvas'); m.width = W; m.height = Hh; const mg = m.getContext('2d'), im = mg.createImageData(W, Hh); for (const p of px) im.data[p * 4 + 3] = 255; mg.putImageData(im, 0, 0);
    holes.push(P2.fromDrawing((gg) => { gg.save(); gg.setTransform(1, 0, 0, 1, 0, 0); gg.drawImage(m, 0, 0); gg.restore(); }, { w, h, res, simplify })); }
  return { pts, holes };
}
const snowCap = (g, x0, x1, y, th, n, drop = 0.5) => {     // a strip of snow lying on a top edge: bumps above, soft drips below
  g.beginPath(); g.moveTo(x0, y);
  for (let i = 0; i < n; i++) { const a = x0 + (x1 - x0) * i / n, b = x0 + (x1 - x0) * (i + 1) / n; g.quadraticCurveTo((a + b) / 2, y - th * drop * (0.6 + 0.8 * ((i * 37) % 5) / 4), b, y); }
  g.lineTo(x1, y + th * 0.5); for (let i = n; i > 0; i--) { const a = x0 + (x1 - x0) * i / n, b = x0 + (x1 - x0) * (i - 1) / n; g.quadraticCurveTo((a + b) / 2, y + th * (0.9 + 0.3 * ((i * 53) % 3) / 2), b, y + th * 0.5); }
  g.closePath(); g.fill();
};

// ---- 5. digits: a fat round stroke alphabet, cut with its counters ---------------------------------------------------
const rad = (d) => d * PI / 180;
const DIG = [
  (g) => { g.ellipse(0.5, 0.75, 0.35, 0.6, 0, 0, 2 * PI); },
  (g) => { g.moveTo(0.24, 1.0); g.lineTo(0.57, 1.35); g.lineTo(0.57, 0.15); },
  (g) => { g.arc(0.5, 1.0, 0.35, rad(160), rad(-40), true); g.lineTo(0.16, 0.15); g.lineTo(0.85, 0.15); },
  (g) => { g.arc(0.5, 1.06, 0.29, rad(150), rad(-90), true); g.arc(0.5, 0.46, 0.31, rad(90), rad(-150), true); },
  (g) => { g.moveTo(0.67, 0.15); g.lineTo(0.67, 1.35); g.lineTo(0.15, 0.52); g.lineTo(0.87, 0.52); },
  (g) => { g.moveTo(0.8, 1.35); g.lineTo(0.3, 1.35); g.lineTo(0.24, 0.8); g.arc(0.47, 0.5, 0.35, rad(125), rad(-150), true); },
  (g) => { g.moveTo(0.72, 1.35); g.quadraticCurveTo(0.15, 1.15, 0.15, 0.5); g.arc(0.5, 0.5, 0.35, PI, 3 * PI); },
  (g) => { g.moveTo(0.15, 1.35); g.lineTo(0.85, 1.35); g.lineTo(0.4, 0.15); },
  (g) => { g.arc(0.5, 1.07, 0.28, -PI / 2, 1.5 * PI); g.arc(0.5, 0.47, 0.32, PI / 2, 2.5 * PI); },
  (g) => { g.moveTo(0.28, 0.15); g.quadraticCurveTo(0.85, 0.35, 0.85, 1.0); g.arc(0.5, 1.0, 0.35, 0, 2 * PI); },
];
/** Stroke digit d into the box x0.., y0.. of height hgt (width = hgt / 1.5); lw = stroke as a share of the width. */
const digit = (g, d, xc, y0, hgt, lw = 0.28) => { const s = hgt / 1.5; g.save(); g.translate(xc - s / 2, y0); g.scale(s, s); g.lineWidth = lw; g.lineCap = g.lineJoin = 'round'; g.beginPath(); DIG[d](g); g.stroke(); g.restore(); };

// ---- 6. placement helpers ------------------------------------------------------------------------------------------
const PIECES = [];
const EDGE = 0.06;
let seedN = 500;
const mk = (pp, o = {}) => makeCard(pp[0], { paint: pp[1], paper: H.paper, thickness: 0.08, edgeWidth: EDGE, pxPerUnit: 64, effects: 1, seed: seedN++, ...o });
const card = (x, z, ppu = 52) => ({ ...H.cardOpts(x, z), pxPerUnit: ppu, effects: 1, edgeWidth: EDGE });
const face = (x, z, off = 0) => Math.atan2(H.camera.position.x - x, H.camera.position.z - z) * 0.6 + off;
const node = (n, height, x, z, yaw = null, o = {}) => H.popup(null, null, { node: n, height, x, z, yaw: yaw ?? face(x, z), effects: 1, ...o });
const put = (pp, x, z, o = {}) => H.popup(pp[0], pp[1], { x, z, effects: 1, edge: EDGE, res: 1.3, ...o });
function add(name, kind, sway, handle) { PIECES.push({ id: String(PIECES.length + 1).padStart(2, '0'), name, kind, sway, handle }); return handle; }

// ---- 7. scenery pieces ---------------------------------------------------------------------------------------------
// a fir: tiers of scalloped skirts, each with its snow, cut as one card and slotted into a cross
function firSpec(seed, { Ht = 9, Wd = 5, tiers = 4 } = {}) {
  const r = P2.rng(seed), trunkH = Math.min(1.1, Ht * 0.1), T = [];
  for (let i = 0; i < tiers; i++) { const t0 = i / tiers, span = (Ht - trunkH) / tiers, y0 = trunkH + span * i, y1 = i === tiers - 1 ? Ht : y0 + span * 1.5, wb = Wd * (1 - 0.66 * t0) * (0.95 + r() * 0.1);
    T.push({ y0, y1, wb, wt: i === tiers - 1 ? 0.1 : wb * 0.34, n: Math.max(3, Math.round(wb / 0.95)), j: r() }); }
  return { Ht, Wd, trunkH, T, seed };
}
function tierPath(g, t, snow = 0) {
  const { y0, y1, wb, wt, n } = t, yb = snow ? y1 - (y1 - y0) * snow : y0, wB = snow ? wt + (wb - wt) * snow * 0.96 : wb, dip = snow ? 0.3 : 0.48;
  g.beginPath(); g.moveTo(-wt / 2, y1); g.lineTo(-wB / 2, yb + 0.3);
  for (let j = 0; j < n; j++) { const xa = -wB / 2 + wB * j / n, xb = -wB / 2 + wB * (j + 1) / n; g.quadraticCurveTo((xa + xb) / 2, yb - dip * (0.8 + 0.4 * ((j * 7 + Math.round(t.j * 9)) % 3) / 2), xb, yb + (j === n - 1 ? 0.3 : 0.14)); }
  g.lineTo(wt / 2, y1); g.closePath(); g.fill();
  if (wt < 0.2) disc(g, 0, y1 - 0.12, 0.2);
}
function firCard(S, { col = C.fir, top = null, baubles = false } = {}) {
  const pts = cut((g) => { rrect(g, -0.32, 0, 0.64, S.trunkH + 0.5, 0.05); for (const t of S.T) tierPath(g, t); if (top) star(g, 0, S.Ht + 0.25, 0.7); }, { w: S.Wd + 1.4, h: S.Ht + 1.3, name: 'fir' });
  const paint = (P) => { const r = P2.rng(S.seed + 3);
    P.fill(sh(col, -0.25)); P.felt(0.7);
    P.layer((g) => rrect(g, -0.3, -0.1, 0.6, S.trunkH + 0.6, 0.05), C.kraftDark, { lip: 0.6, shadow: 0 });
    S.T.forEach((t, i) => {
      P.layer((g) => tierPath(g, t), i % 2 ? sh(col, 0.1) : col, { lip: 1, shadow: 1.6, depth: 1.3, felt: 0.5 });
      P.draw((g) => { g.strokeStyle = rgba(sh(col, -0.42), 0.55); g.lineCap = 'round'; g.lineWidth = 0.07;      // needle ticks
        for (let k = 0; k < t.n * 3; k++) { const u = (k + 0.5) / (t.n * 3) - 0.5, x = u * t.wb * 0.86, y = t.y0 + 0.2 + r() * (t.y1 - t.y0) * 0.36; g.beginPath(); g.moveTo(x, y + 0.28); g.lineTo(x + u * 0.25, y); g.stroke(); } });
      P.layer((g) => tierPath(g, t, 0.5 + 0.08 * Math.sin(i * 2.1 + S.seed)), C.snowCard, { lip: 0.9, shadow: 1.0, depth: 0.8, shadowColor: 'rgba(60,62,130,0.42)', shadeColor: '#5a5c98', lipColor: '#ffffff' });
      if (baubles) P.layer((g) => { for (let j = 0; j < t.n; j += 2) { const x = -t.wb / 2 + t.wb * (j + 0.5 + (i % 2)) / t.n; if (Math.abs(x) > t.wb / 2 - 0.2) continue; g.fillStyle = (j + i) % 4 < 2 ? C.red : C.gold; disc(g, x, t.y0 + 0.22, 0.2); } }, C.red, { depth: 0.6, shadow: 0.9 });
    });
    if (top) { P.layer((g) => star(g, 0, S.Ht + 0.25, 0.68), C.gold, { lip: 1, shadow: 1.2 }); P.layer((g) => star(g, 0, S.Ht + 0.25, 0.36), C.goldLight, { depth: 0.5, shadow: 0.4 }); }
    P.innerShade(C.ink, { alpha: 0.24, blurPx: 9 }); };
  return [pts, paint];
}
const fir = (seed, x, z, yaw, o = {}) => { const SA = firSpec(seed, o), SB = firSpec(seed + 50, { ...o, Wd: (o.Wd || 5) * 0.9 }), A = firCard(SA, o), B = firCard(SB, { ...o, top: null });
  return node(crossCard(A[0], { ...card(x, z), paint: A[1], second: { pts: B[0], paint: B[1] } }), SA.Ht, x, z, face(x, z, yaw)); };

// landform sail: a low curved card (a snow drift): crest lighter, lower band bluer
function drift(seed, { w, h, bumps = 2, tufts = [] }) {
  const r = P2.rng(seed), n = 96, a = r() * 6.28, b = r() * 6.28, top = [], col = '#dce3f0';
  for (let i = 0; i <= n; i++) { const u = i / n, env = Math.pow(Math.sin(PI * u), 0.55);
    top.push([-w / 2 + u * w, h * env * (0.8 + 0.14 * Math.sin(u * PI * bumps + a) + 0.06 * Math.sin(u * PI * bumps * 2.3 + b))]); }
  top[0][1] = 0; top[n][1] = 0;
  const yAt = (x) => { const u = Math.max(0, Math.min(n - 1e-6, (x + w / 2) / w * n)), i = Math.floor(u), f = u - i; return top[i][1] * (1 - f) + top[i + 1][1] * f; };
  const sn = { shadowColor: 'rgba(60,62,130,0.4)', shadeColor: '#5a5c98', lipColor: '#ffffff' };
  const paint = (P) => {
    P.gradient(sh(col, 0.06), sh(col, -0.06), 0.5); P.felt(0.6);
    P.layer(top.map(([x, y], i) => [x, y * (0.42 + 0.1 * Math.sin(i * 0.21 + a))]).concat([[w / 2, 0], [-w / 2, 0]]), '#c6cfe8', { lip: 0.7, felt: 0.4, ...sn });
    P.layer([...top, ...top.slice().reverse().map(([x, y]) => [x * 0.985, Math.max(0, y - 0.12 * h - 0.14 * y)])], '#f3f5fa', { lip: 0.8, shade: 0.5, felt: 0.3, ...sn });
    P.draw((g) => { g.strokeStyle = rgba(C.snowShade, 0.7); g.lineCap = 'round';
      for (let k = 0; k < 9; k++) { const x = -w * 0.42 + r() * w * 0.84, y = yAt(x) * (0.42 + r() * 0.3), l = 0.5 + r() * 0.6; stroke(g, [[x - l / 2, y], [x, y + 0.06], [x + l / 2, y]], 0.06); }
      g.fillStyle = rgba('#ffffff', 0.9); for (let k = 0; k < 8; k++) { const x = -w * 0.4 + r() * w * 0.8; star(g, x, yAt(x) * (0.15 + r() * 0.6), 0.09 + r() * 0.05, 4, 0.3); } });
    for (const [x, s] of tufts) P.layer((g) => { for (let k = -2; k <= 2; k++) { g.fillStyle = k % 2 ? C.kraft : C.kraftLight; leaf(g, x + k * 0.06, 0.02, (0.7 - Math.abs(k) * 0.1) * s, PI / 2 - k * 0.32, 0.2); } }, C.kraft, { lip: 0.7, depth: 0.7 });
    P.innerShade('#4a4c90', { alpha: 0.2, blurPx: 9 });
  };
  return [top, paint];
}
function lantern() {
  return collage('lantern', 3.0, 5.4, [
    { c: C.kraftDark, f: (g) => { rrect(g, -0.17, 0, 0.34, 3.2, 0.05); rrect(g, -0.6, 0, 1.2, 0.3, 0.1); } },
    { c: C.kraft, f: (g) => rrect(g, -0.06, 0.3, 0.14, 2.8, 0.04), o: { depth: 0.5, shadow: 0 } },
    { c: C.firDark, f: (g) => { poly(g, [[-0.72, 3.1], [0.72, 3.1], [0.6, 4.55], [-0.6, 4.55]]); rrect(g, -0.85, 2.95, 1.7, 0.26, 0.08); } , o: { lip: 1, shadow: 1.2 } },
    { c: '#f7d77a', f: (g) => poly(g, [[-0.5, 3.32], [0.5, 3.32], [0.42, 4.4], [-0.42, 4.4]]), o: { lip: 0, shade: 0.8, depth: 0.6 }, glow: 0.9 },
    { c: C.orange, f: (g) => blade(g, [0, 3.36], [-0.14, 3.7], [0.03, 4.1], 0.36, { root: 0.6, tip: 0.1 }), o: { depth: 0.5, shadow: 0.4 }, glow: 1 },
    { c: C.firDark, f: (g) => { rrect(g, -0.05, 3.3, 0.1, 1.1); } , o: { depth: 0.4, shadow: 0.4 } },
    { c: C.firDark, f: (g) => { poly(g, [[-0.9, 4.5], [0.9, 4.5], [0.3, 5.0], [-0.3, 5.0]]); disc(g, 0, 5.05, 0.16); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.snowCard, f: (g) => { snowCap(g, -0.86, 0.86, 4.72, 0.3, 4); ell(g, 0, 4.98, 0.4, 0.17); }, o: { shadow: 1, shadowColor: 'rgba(60,62,130,0.4)' } },
    { c: C.red, f: (g) => { ell(g, -0.3, 2.72, 0.3, 0.17, 0.4); ell(g, 0.3, 2.72, 0.3, 0.17, -0.4); poly(g, [[-0.05, 2.7], [-0.3, 2.15], [0, 2.3]]); poly(g, [[0.05, 2.7], [0.3, 2.15], [0, 2.3]]); }, o: { lip: 1, shadow: 1.1 } },
    { c: C.redLight, f: (g) => disc(g, 0, 2.72, 0.13), o: { depth: 0.5 } },
    { c: C.snowCard, f: (g) => halfEll(g, 0, 0.75, 0.3), o: { shadow: 0.8, shadowColor: 'rgba(60,62,130,0.4)' } },
  ], { speck: 0.1 });
}
function mailbox() {
  return collage('mailbox', 3.0, 4.2, [
    { c: C.kraftDark, f: (g) => { rrect(g, -0.2, 0, 0.4, 2.0, 0.05); rrect(g, -0.6, 0, 1.2, 0.26, 0.1); } },
    { c: C.red, f: (g) => { g.beginPath(); g.moveTo(-1.1, 1.75); g.lineTo(1.1, 1.75); g.lineTo(1.1, 2.9); g.arc(0.45, 2.9, 0.65, 0, PI / 2); g.lineTo(-0.45, 3.55); g.arc(-0.45, 2.9, 0.65, PI / 2, PI); g.closePath(); g.fill(); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.redDark, f: (g) => rrect(g, -1.16, 1.68, 2.32, 0.24, 0.08), o: { depth: 0.6 } },
    { c: C.cream, f: (g) => rrect(g, -0.62, 2.72, 1.24, 0.3, 0.12), o: { lip: 0.8, shadow: 1 } },
    { c: C.ink, print: true, f: (g) => rrect(g, -0.5, 2.82, 1.0, 0.1, 0.05) },
    { c: C.gold, f: (g) => { g.beginPath(); g.arc(0, 2.28, 0.28, PI * 0.15, PI * 1.25); g.lineTo(0.42, 2.5); g.closePath(); g.fill(); disc(g, -0.16, 2.14, 0.12); }, o: { depth: 0.6, shadow: 0.8 } },
    { c: C.gold, f: (g) => { rrect(g, 1.02, 2.4, 0.12, 0.9, 0.04); poly(g, [[1.1, 3.3], [1.62, 3.12], [1.1, 2.9]]); }, o: { depth: 0.6, shadow: 0.9 } },
    { c: C.snowCard, f: (g) => { g.beginPath(); g.moveTo(-1.12, 2.95); g.arc(-0.45, 2.9, 0.69, PI, PI / 2, true); g.lineTo(0.45, 3.59); g.arc(0.45, 2.9, 0.69, PI / 2, 0, true); g.quadraticCurveTo(0.8, 3.0, 0.5, 3.2); g.quadraticCurveTo(0, 3.05, -0.5, 3.22); g.quadraticCurveTo(-0.85, 2.9, -1.12, 2.95); g.fill(); ell(g, 0, 3.6, 0.6, 0.2); }, o: { shadow: 1, shadowColor: 'rgba(60,62,130,0.4)' } },
    { c: C.snowCard, f: (g) => halfEll(g, 0, 0.8, 0.3), o: { shadow: 0.8, shadowColor: 'rgba(60,62,130,0.4)' } },
  ], { speck: 0.1 });
}
function holly(seed) {
  const r = P2.rng(seed), lv = Array.from({ length: 11 }, (_, i) => ({ a: PI * (0.06 + 0.88 * i / 10) + (r() - 0.5) * 0.12, L: 1.15 + r() * 0.5, x: (i / 10 - 0.5) * 1.6 }));
  return collage('holly', 4.4, 2.8, [
    { c: C.firDark, f: (g) => { for (const l of lv) leaf(g, l.x, 0.05, l.L * 1.08, l.a, 0.34); rrect(g, -1.1, 0, 2.2, 0.4, 0.1); } },
    { c: C.fir, f: (g) => { lv.forEach((l, i) => { if (i % 2) leaf(g, l.x, 0.08, l.L, l.a, 0.3); }); }, o: { lip: 1 } },
    { c: C.firLight, f: (g) => { lv.forEach((l, i) => { if (i % 2 === 0) leaf(g, l.x * 0.8, 0.05, l.L * 0.74, l.a, 0.3); }); }, o: { lip: 1 } },
    { c: rgba(C.mint, 0.8), print: true, f: (g) => { for (const l of lv) stroke(g, [[l.x + Math.cos(l.a) * 0.2, 0.1 + Math.sin(l.a) * 0.2], [l.x + Math.cos(l.a) * l.L * 0.7, 0.1 + Math.sin(l.a) * l.L * 0.7]], 0.05); } },
    { c: C.red, f: (g) => { for (const [x, y] of [[-0.9, 0.8], [-0.62, 0.62], [0.3, 1.25], [0.6, 1.1], [0.95, 0.6], [-0.1, 0.7], [0.14, 0.52]]) disc(g, x, y, 0.19); }, o: { lip: 1, shadow: 1.3 } },
    { c: rgba('#fff4ea', 0.85), print: true, f: (g) => { for (const [x, y] of [[-0.9, 0.8], [-0.62, 0.62], [0.3, 1.25], [0.6, 1.1], [0.95, 0.6], [-0.1, 0.7], [0.14, 0.52]]) disc(g, x - 0.06, y + 0.06, 0.05); } },
    { c: C.snowCard, f: (g) => { ell(g, -0.2, 1.62, 0.7, 0.22, 0.1); ell(g, 0.75, 1.42, 0.4, 0.16, -0.3); halfEll(g, 0, 1.5, 0.3); }, o: { shadow: 0.9, shadowColor: 'rgba(60,62,130,0.4)' } },
  ], { speck: 0.1 });
}
function logs() {
  const L = [[-0.75, 0.52], [0.3, 0.52], [1.3, 0.5], [-0.22, 1.36], [0.82, 1.34]];
  return collage('logs', 4.2, 2.6, [
    { c: C.kraftDark, f: (g) => { for (const [x, y] of L) disc(g, x, y, 0.55); rrect(g, -1.2, 0, 3.0, 0.4, 0.1); } },
    { c: C.kraftLight, f: (g) => { for (const [x, y] of L) disc(g, x, y, 0.42); }, o: { lip: 0.8, shadow: 0.6, depth: 0.7 } },
    { c: rgba(C.kraftDark, 0.7), print: true, f: (g) => { g.lineWidth = 0.05; for (const [x, y] of L) { for (const rr of [0.14, 0.28]) { g.beginPath(); g.arc(x, y, rr, 0.4, 5.6); g.stroke(); } } } },
    { c: C.snowCard, f: (g) => { ell(g, -0.2, 1.95, 0.75, 0.24); ell(g, 0.85, 1.9, 0.6, 0.22); ell(g, -1.0, 1.08, 0.36, 0.15); ell(g, 1.6, 1.05, 0.34, 0.15); halfEll(g, 0.3, 1.8, 0.26); }, o: { shadow: 1, shadowColor: 'rgba(60,62,130,0.4)' } },
  ], { speck: 0.14 });
}

// ---- 8. the countdown board ---------------------------------------------------------------------------------------
// ?cap=one|few|many: the caption's wording (the phone lays cap_one / cap_few / cap_many.png over the baked strip)
const CAP = Q.get('cap') || 'many', CAPTION = { one: 'день', few: 'дня', many: 'дней' }[CAP] + ' до Нового года';
const BOARD = { W: 12.2, Hh: 10.0, lean: -0.12, faceZ: 0.24, dayH: 3.9, dayY: 5.3, flipW: 1.46, flipH: 2.0, flipY: 1.62,
  flipX: [-4.555, -2.985, -0.785, 0.785, 2.985, 4.555] };
BOARD.dayX = { 3: [-2.85, 0, 2.85], 2: [-1.45, 1.45], 1: [0] };
function boardNode() {
  const { W, Hh } = BOARD, G = new THREE.Group(), tilt = new THREE.Group(); tilt.rotation.x = BOARD.lean; G.add(tilt);
  const backPts = cut((g) => { rrect(g, -W / 2, 0, W, Hh, 0.6); disc(g, 0, Hh - 0.1, 1.75); }, { w: W + 1, h: Hh + 2.4, name: 'board' });
  const backPaint = (P) => { P.gradient(sh(C.kraft, 0.08), sh(C.kraft, -0.12), 0.4); P.felt(0.8);
    P.draw((g) => { g.strokeStyle = rgba(C.kraftDark, 0.5); for (let y = 0.6; y < Hh + 2; y += 0.62) stroke(g, [[-W / 2, y], [W / 2, y + 0.05]], 0.045); g.fillStyle = rgba(C.cream, 0.8); for (let i = 0; i < 16; i++) { disc(g, -W / 2 + 0.3, 0.6 + i * 0.6, 0.06); disc(g, W / 2 - 0.3, 0.6 + i * 0.6, 0.06); } });
    P.layer((g) => { disc(g, 0, Hh - 0.1, 1.42); }, C.fir, { lip: 1, shadow: 1.2 });
    P.layer((g) => { for (let i = 0; i < 9; i++) { const a = PI * (0.06 + 0.88 * i / 8); g.fillStyle = i % 2 ? C.firLight : C.firDark; leaf(g, Math.cos(a) * 0.5, Hh + 0.0 + Math.sin(a) * 0.4, 0.95, a, 0.34); } }, C.firLight, { lip: 0.9, shadow: 1, depth: 0.8 });
    P.layer((g) => star(g, 0, Hh + 0.62, 0.78), C.gold, { lip: 1, shadow: 1.4 }); P.layer((g) => star(g, 0, Hh + 0.62, 0.4), C.goldLight, { depth: 0.5, shadow: 0.4 });
    P.layer((g) => { for (const [x, y] of [[-0.95, Hh + 0.12], [0.98, Hh + 0.16], [-0.6, Hh - 0.25], [0.62, Hh - 0.2]]) disc(g, x, y, 0.17); }, C.red, { depth: 0.6, shadow: 1 });
    P.layer((g) => { snowCap(g, -W / 2 + 0.25, -1.55, Hh - 0.28, 0.42, 7); snowCap(g, 1.55, W / 2 - 0.25, Hh - 0.28, 0.42, 7); }, C.snowCard, { shadow: 1.1, shadowColor: 'rgba(60,62,130,0.4)', lipColor: '#ffffff' });
    P.layer((g) => halfEll(g, -4.6, 1.6, 0.42), C.snowCard, { shadow: 0.8, shadowColor: 'rgba(60,62,130,0.4)' }); P.layer((g) => halfEll(g, 4.9, 1.3, 0.36), C.snowCard, { shadow: 0.8, shadowColor: 'rgba(60,62,130,0.4)' });
    P.innerShade(C.ink, { alpha: 0.22, blurPx: 10 }); };
  const back = mk([backPts, backPaint]); tilt.add(back);
  const fx0 = -5.65, fy0 = 0.6, fw = 11.3, fh = 8.95;
  const facePts = P2.fromDrawing((g) => rrect(g, fx0, fy0, fw, fh, 0.4), { w: fw + 0.4, h: fy0 + fh + 0.2, res: 60, simplify: 0.5 });
  const facePaint = (P) => { P.gradient(sh(C.cream, 0.03), sh(C.cream, -0.05), 0.3); P.felt(0.6);
    P.draw((g) => { g.strokeStyle = rgba(C.red, 0.75); g.lineWidth = 0.07; g.beginPath(); g.roundRect(fx0 + 0.22, fy0 + 0.22, fw - 0.44, fh - 0.44, 0.28); g.stroke();
      g.strokeStyle = rgba(C.gold, 0.9); g.lineWidth = 0.04; g.beginPath(); g.roundRect(fx0 + 0.34, fy0 + 0.34, fw - 0.68, fh - 0.68, 0.2); g.stroke(); });
    // the flip row: a fir-green rail with six recesses, gold colon dots
    const fy = BOARD.flipY, fwd = BOARD.flipW, fhh = BOARD.flipH;
    P.layer((g) => rrect(g, -5.36, fy - 0.2, 10.72, fhh + 0.4, 0.3), C.fir, { lip: 0.9, shadow: 1.0, felt: 0.5 });
    P.layer((g) => { for (const x of BOARD.flipX) rrect(g, x - fwd / 2 - 0.02, fy - 0.02, fwd + 0.04, fhh + 0.04, 0.14); }, C.firDark, { lip: 0, shade: 1.2, shadow: 0, depth: 0.7 });
    P.layer((g) => { for (const x of [-1.885, 1.885]) { disc(g, x, fy + 0.62, 0.16); disc(g, x, fy + 1.38, 0.16); } }, C.gold, { depth: 0.6, shadow: 0.9 });
    // printed captions
    P.draw((g) => { g.fillStyle = C.fir; text(g, CAPTION, 0, 4.18, 0.8, { font: 'bold 100px Georgia' });
      g.fillStyle = rgba(C.red, 0.9); for (const s of [-1, 1]) { stroke(g, [[s * 4.55, 4.44], [s * 5.0, 4.44]], 0.07); }
      g.strokeStyle = rgba(C.red, 0.9); for (const s of [-1, 1]) stroke(g, [[s * 4.5, 4.44], [s * 5.05, 4.44]], 0.07);
      g.fillStyle = C.fir; const names = ['ч', 'м', 'с']; [-3.77, 0, 3.77].forEach((x, i) => text(g, names[i], x, 0.86, 0.62, { font: 'bold 100px Georgia' })); });
    // holly sprigs in the upper corners
    for (const s of [-1, 1]) { P.layer((g) => { leaf(g, s * 4.75, 8.8, 0.8, PI / 2 + s * 0.9, 0.36); leaf(g, s * 4.75, 8.8, 0.8, PI / 2 + s * 2.1, 0.36); }, C.fir, { lip: 0.9, shadow: 0.9, depth: 0.7 });
      P.layer((g) => { disc(g, s * 4.75, 8.8, 0.14); disc(g, s * 4.95, 8.66, 0.12); }, C.red, { depth: 0.5, shadow: 0.7 }); }
    P.innerShade(C.kraftDark, { alpha: 0.18, blurPx: 10 }); };
  const faceCard = mk([facePts, facePaint], { folds: [], contact: { amount: 0 } }); faceCard.position.z = BOARD.faceZ; tilt.add(faceCard);
  const slots = new THREE.Group(); slots.position.z = BOARD.faceZ + 0.09; tilt.add(slots);
  G.userData = { tilt, slots, face: faceCard };
  return G;
}

// ---- 9. the house ------------------------------------------------------------------------------------------------
const HOUSE = { w: 8.8, d: 4.2, wallH: 8.9, roofH: 2.3, ox: 2.6, oy0: 1.5, oys: 5.3, oy1: 7.5, sillZ: 1.5, giftZ: 0.85, giftLean: -0.16, openDeg: 150 };
const archPts = (hw, y0, ys, y1, n = 16, cx = 0) => { const p = [[cx - hw, y0]]; for (let i = 0; i <= n; i++) { const a = PI - PI * i / n; p.push([cx + Math.cos(a) * hw, ys + Math.sin(a) * (y1 - ys)]); } p.push([cx + hw, y0]); return p; };
const archFill = (g, hw, y0, ys, y1, cx = 0) => poly(g, archPts(hw, y0, ys, y1, 24, cx));
const BULB_COLS = [C.red, C.gold, C.sky, C.firLight, C.orange];
const BULBS = (() => { const out = [], pins = [-4.0, -1.35, 1.35, 4.0], y = HOUSE.wallH - 0.62;
  for (let s = 0; s < 3; s++) for (let i = 0; i < 4; i++) { const u = (i + 0.5) / 4, x = pins[s] + (pins[s + 1] - pins[s]) * u; out.push({ x, y: y - Math.sin(u * PI) * 0.42 - 0.24, c: BULB_COLS[(s * 4 + i) % 5] }); }
  return out; })();
function houseNode(x, z) {
  const { w, d, wallH, roofH, ox, oy0, oys, oy1 } = HOUSE;
  const planks = (P, n) => { const { box } = P;
    P.gradient(sh(C.red, 0.05), sh(C.red, -0.12), 0.5); P.felt(0.7);
    P.layer((g) => { const cw = box.w / n; for (let i = 0; i < n; i++) { g.fillStyle = [C.red, sh(C.red, 0.1), sh(C.red, -0.1)][(i * 7 + 1) % 3]; rrect(g, box.x0 + i * cw + 0.03, box.y0 - 0.2, cw - 0.06, box.h + 0.4, 0.06); } }, C.red, { lip: 0.7, depth: 0.7, shadow: 0.6 }); };
  const front = (P) => { const { box } = P; planks(P, 11);
    P.layer((g) => { rrect(g, box.x0 - 0.1, 0, 0.5, wallH + 0.2); rrect(g, box.x1 - 0.4, 0, 0.5, wallH + 0.2); rrect(g, box.x0 - 0.1, wallH - 0.2, box.w + 0.2, 0.3); }, C.cream, { lip: 0.7, shadow: 0.9 });
    // the opening's frame, a keystone star, a printed panel under the sill
    P.layer((g) => archFill(g, ox + 0.52, oy0 - 0.5, oys, oy1 + 0.52), C.cream, { lip: 0.9, shadow: 1.4 });
    P.layer((g) => archFill(g, ox + 0.14, oy0, oys, oy1 + 0.14), C.creamDark, { lip: 0, shade: 1, depth: 0.6 });
    P.layer((g) => { rrect(g, -2.2, 0.32, 4.4, 0.62, 0.2); }, C.fir, { lip: 0.8, shadow: 0.8, depth: 0.7 });
    P.layer((g) => { for (let i = -3; i <= 3; i++) star(g, i * 0.6, 0.63, i % 2 ? 0.13 : 0.19, 5, 0.45); }, C.gold, { depth: 0.4, shadow: 0.5 });
    // the garland: a string in three swags, paper bulbs
    P.draw((g) => { g.strokeStyle = C.firDark; const pins = [-4.0, -1.35, 1.35, 4.0], y = wallH - 0.62; g.lineWidth = 0.07; g.lineCap = 'round';
      for (let s = 0; s < 3; s++) { g.beginPath(); g.moveTo(pins[s], y); g.quadraticCurveTo((pins[s] + pins[s + 1]) / 2, y - 0.84, pins[s + 1], y); g.stroke(); } });
    P.layer((g) => { for (const b of BULBS) { g.fillStyle = C.firDark; rrect(g, b.x - 0.08, b.y + 0.12, 0.16, 0.16, 0.03); } }, C.firDark, { depth: 0.4, shadow: 0.4 });
    P.layer((g) => { for (const b of BULBS) { g.fillStyle = b.c; ell(g, b.x, b.y - 0.04, 0.17, 0.22); } }, C.red, { depth: 0.6, shadow: 1.0, lip: 1 });
    P.glow((g) => { g.fillStyle = '#888'; for (const b of BULBS) ell(g, b.x, b.y - 0.04, 0.15, 0.2); });
    // snow banked against the wall
    P.layer((g) => { g.beginPath(); g.moveTo(box.x0 - 0.2, -0.1); g.lineTo(box.x0 - 0.2, 0.7); g.quadraticCurveTo(-3.6, 0.9, -2.9, 0.34); g.quadraticCurveTo(-2.4, 0.1, -2.0, 0.18); g.lineTo(2.2, 0.16); g.quadraticCurveTo(3.0, 0.22, 3.4, 0.6); g.quadraticCurveTo(4.0, 1.0, box.x1 + 0.2, 0.6); g.lineTo(box.x1 + 0.2, -0.1); g.closePath(); g.fill(); }, C.snowCard, { shadow: 1, shadowColor: 'rgba(60,62,130,0.4)', lipColor: '#ffffff' });
    P.innerShade(C.ink, { alpha: 0.2, blurPx: 10 }); };
  const gable = (P) => { const { box } = P; planks(P, 6); const cx = (box.x0 + box.x1) / 2;
    P.layer([[box.x0 - 0.1, wallH - 0.1], [cx, wallH + roofH + 0.1], [box.x1 + 0.1, wallH - 0.1]], sh(C.red, -0.16), { lip: 0.7 });
    P.layer((g) => rrect(g, cx - 0.72, 4.3, 1.44, 1.9, 0.7), C.cream, { lip: 0.8, shadow: 1.2 }); P.layer((g) => rrect(g, cx - 0.5, 4.5, 1.0, 1.5, 0.5), '#f6d98a', { lip: 0, shade: 0.9, depth: 0.6 });
    P.layer((g) => { rrect(g, cx - 0.05, 4.5, 0.1, 1.5); rrect(g, cx - 0.5, 5.2, 1.0, 0.1); }, C.cream, { depth: 0.5, shadow: 0.5 });
    P.glow((g) => { g.fillStyle = '#aaa'; rrect(g, cx - 0.5, 4.5, 1.0, 1.5, 0.5); });
    P.layer((g) => { g.beginPath(); g.moveTo(box.x0 - 0.2, -0.1); g.lineTo(box.x0 - 0.2, 0.55); g.quadraticCurveTo(cx, 1.0, box.x1 + 0.2, 0.5); g.lineTo(box.x1 + 0.2, -0.1); g.closePath(); g.fill(); }, C.snowCard, { shadow: 1, shadowColor: 'rgba(60,62,130,0.4)' });
    P.innerShade(C.ink, { alpha: 0.22, blurPx: 9 }); };
  const roof = (P) => { const { box } = P; P.fill(sh(C.spruce, -0.3)); P.felt(0.7);
    const rows = 3, rh = 0.62, nl = Math.round(box.w / 0.7), r = P2.rng(23), tones = [C.spruce, sh(C.spruce, 0.12), sh(C.spruce, -0.14), '#4a8a80'];
    for (let k = rows - 1; k >= 0; k--) P.layer((g) => { for (let i = -1; i <= nl; i++) { const xx = box.x0 + (i + (k % 2) * 0.5) * box.w / nl; g.fillStyle = tones[Math.floor(r() * tones.length)]; rrect(g, xx + 0.03, box.y0 + k * rh - 0.1, box.w / nl - 0.06, rh + 0.5, 0.26); } }, C.spruce, { lip: 0.9, shade: 0.9, shadow: 1.3, depth: 0.9, felt: 0.5 });
    // the snow blanket: everything above the lowest rows, a scalloped melting edge
    P.layer((g) => { const y = box.y0 + rows * rh - 0.5, n = 9; g.beginPath(); g.moveTo(box.x0 - 0.2, box.y1 + 0.2); g.lineTo(box.x0 - 0.2, y);
      for (let i = 0; i < n; i++) { const a = box.x0 + box.w * i / n, b = box.x0 + box.w * (i + 1) / n; g.quadraticCurveTo((a + b) / 2, y - 0.5 - 0.5 * ((i * 5) % 3) / 2, b, y + 0.1 * ((i * 3) % 2)); }
      g.lineTo(box.x1 + 0.2, box.y1 + 0.2); g.closePath(); g.fill(); }, C.snowCard, { lip: 1, shadow: 1.5, depth: 1.2, shadowColor: 'rgba(60,62,130,0.45)', shadeColor: '#5a5c98', lipColor: '#ffffff', felt: 0.3 });
    P.draw((g) => { g.strokeStyle = rgba(C.snowShade, 0.7); for (let k = 0; k < 7; k++) { const x = box.x0 + 0.8 + r() * (box.w - 1.6), y = box.y0 + 2.2 + r() * (box.h - 2.8), l = 0.6 + r() * 0.6; stroke(g, [[x - l / 2, y], [x, y + 0.06], [x + l / 2, y]], 0.06); }
      g.fillStyle = rgba('#ffffff', 0.9); for (let k = 0; k < 7; k++) star(g, box.x0 + 0.6 + r() * (box.w - 1.2), box.y0 + 2.0 + r() * (box.h - 2.4), 0.1, 4, 0.3); }); };
  const hole = archPts(ox, oy0, oys, oy1, 16);
  const n = boxFold({ w, d, wallH, roofH, overhang: 0.5, paper: H.paper, seed: 301, edgeWidth: 0.07, paints: { front, gable, roof }, holes: { front: [hole] }, print: { pxPerUnit: 64, effects: 1 } });
  // inside: a dark back card with a warm glow low down (the room behind the door)
  const backPaint = (P) => { const { box } = P; P.fill(C.plum); P.felt(0.5);
    P.draw((g) => { const gr = g.createRadialGradient(0, 2.4, 0.2, 0, 2.4, 5.2); gr.addColorStop(0, rgba('#f0a860', 0.75)); gr.addColorStop(0.5, rgba('#a0506a', 0.4)); gr.addColorStop(1, rgba(C.plum, 0)); g.fillStyle = gr; g.fillRect(box.x0, box.y0, box.w, box.h);
      g.fillStyle = rgba(C.goldLight, 0.55); const r = P2.rng(5); for (let k = 0; k < 16; k++) star(g, box.x0 + 0.4 + r() * (box.w - 0.8), 3.2 + r() * 4.6, 0.1 + r() * 0.1, 4, 0.35); });
    P.glow((g) => { const gr = g.createRadialGradient(0, 2.6, 0.2, 0, 2.6, 5.0); gr.addColorStop(0, '#999'); gr.addColorStop(1, '#222'); g.fillStyle = gr; g.fillRect(box.x0, box.y0, box.w, box.h); }); };
  const back = mk([P2.shape.rect(w - 0.4, wallH - 0.3), backPaint], { edgeWidth: 0, pxPerUnit: 40 }); back.position.set(0, 0.05, -1.5); back.castShadow = false; n.add(back);
  const floor = mk([P2.shape.rect(w - 0.4, 1.6), (P) => { P.fill(sh(C.plum, 0.15)); P.felt(0.5); }], { edgeWidth: 0, pxPerUnit: 30 }); floor.rotation.x = -PI / 2; floor.position.set(0, oy0 - 0.06, -0.02); floor.castShadow = false; n.add(floor);
  // the sill: a snowy shelf on a scalloped apron
  const sw = 6.5, sz = HOUSE.sillZ;
  const sillTop = mk([P2.shape.rect(sw, sz), (P) => { const { box } = P; P.gradient(sh(C.snowCard, 0.02), sh(C.snowCard, -0.04), 0); P.felt(0.4);
    P.draw((g) => { g.strokeStyle = rgba(C.snowShade, 0.6); stroke(g, [[-2.4, 0.42], [-1.6, 0.47], [-0.9, 0.42]], 0.06); stroke(g, [[1.0, 0.8], [1.7, 0.85], [2.4, 0.8]], 0.06); g.fillStyle = rgba('#fff', 0.9); for (const [x, y] of [[-2.8, 0.9], [0.3, 0.3], [2.7, 0.4], [-0.9, 1.1]]) star(g, x, y, 0.09, 4, 0.3); });
    P.layer((g) => rrect(g, box.x0 - 0.1, sz - 0.2, box.w + 0.2, 0.3), sh(C.cream, -0.04), { lip: 0.5, shadow: 0.6 }); }], { folds: [], contact: { amount: 0 } });
  sillTop.rotation.x = -PI / 2; sillTop.position.set(0, oy0 - 0.02, sz + 0.06); n.add(sillTop);
  const apronPts = cut((g) => { rrect(g, -sw / 2, 0.42, sw, 0.6, 0.06); for (let i = 0; i < 9; i++) disc(g, -sw / 2 + (i + 0.5) * sw / 9, 0.44, sw / 18 - 0.02); }, { w: sw + 0.4, h: 1.2, name: 'apron' });
  const apron = mk([apronPts, (P) => { P.fill(C.cream); P.felt(0.6);
    P.layer((g) => { for (let i = 0; i < 9; i++) disc(g, -sw / 2 + (i + 0.5) * sw / 9, 0.5, 0.15); }, C.red, { depth: 0.5, shadow: 0.7 });
    P.layer((g) => snowCap(g, -sw / 2, sw / 2, 0.84, 0.26, 8, 0.4), C.snowCard, { shadow: 0.9, shadowColor: 'rgba(60,62,130,0.4)', lipColor: '#ffffff' }); }], { folds: [], contact: { amount: 0 } });
  apron.position.set(0, oy0 - 1.04, sz + 0.06); n.add(apron);
  for (const s of [-1, 1]) { const br = mk([[[0, 0], [sz - 0.1, 1.0], [0, 1.0]], (P) => { P.fill(sh(C.cream, -0.08)); P.felt(0.6); }], { folds: [], contact: { amount: 0 }, pxPerUnit: 40 }); br.rotation.y = -PI / 2; br.position.set(s * 2.9, oy0 - 1.06, 0.06); n.add(br); }
  // the chimney: a brick prism through the back slope, a snow lid
  const brick = (P) => { P.gradient(sh('#a8573f', 0.06), sh('#a8573f', -0.1), 0.4); P.felt(0.8);
    P.layer((g) => { let row = 0; for (let y = 0.05; y < P.box.h; y += 0.4, row++) for (let bx = P.box.x0 - 0.4 + (row % 2) * 0.35; bx < P.box.x1; bx += 0.7) { g.fillStyle = ['#a8573f', sh('#a8573f', 0.14), sh('#a8573f', -0.12)][Math.abs(Math.round(bx * 7 + row * 3)) % 3]; rrect(g, bx + 0.03, y, 0.64, 0.34, 0.06); } }, '#a8573f', { lip: 0.8, depth: 0.6 });
    P.layer((g) => rrect(g, P.box.x0 - 0.1, P.box.h - 0.42, P.box.w + 0.2, 0.5), C.cream, { lip: 0.7, shadow: 1 }); };
  const lid = (P) => { P.fill(C.snowCard); P.felt(0.4); P.layer((g) => rrect(g, P.box.x0 + 0.3, P.box.y0 + 0.3, P.box.w - 0.6, P.box.h - 0.6, 0.1), C.plum, { lip: 0, shade: 1 }); };
  const chim = prismFold([[-0.7, 0.7], [0.7, 0.7], [0.7, -0.7], [-0.7, -0.7]], { paper: H.paper, edgeWidth: 0.07, print: { pxPerUnit: 52, effects: 1 }, h: 2.9, roof: 'flat', seed: 601, paints: { wall: brick, roof: lid } });
  chim.position.set(2.5, wallH + roofH - 2.1, -d / 2 - 0.55); n.add(chim);
  // the door leaf on its vertical hinge (left edge), the gift spot on the sill
  const doorPivot = new THREE.Group(); doorPivot.position.set(-ox - 0.1, oy0 + 0.03, 0.1); n.add(doorPivot);
  const giftSpot = new THREE.Group(); giftSpot.position.set(0, oy0 + 0.02, HOUSE.giftZ); giftSpot.rotation.x = HOUSE.giftLean; n.add(giftSpot);
  n.userData.door = doorPivot; n.userData.giftSpot = giftSpot; n.userData.chimTop = new THREE.Vector3(2.5, wallH + roofH + 0.85, -d / 2 - 0.55); n.userData.front = n.userData.parts.front;
  return n;
}
// the door leaf: fir green, cream trim, a cream plaque for the number; its inside face is kraft with paper stars
const DOOR = { w: 2 * HOUSE.ox + 0.2, h: HOUSE.oy1 - HOUSE.oy0 + 0.1, ys: HOUSE.oys - HOUSE.oy0, numH: 1.75, numY: 2.55, numX: [1.83, 3.57], numX1: [2.7] };
function doorLeaf() {
  const { w, h, ys } = DOOR, cx = w / 2, pts = archPts(w / 2, 0, ys, h, 20, cx);
  const paint = (P) => { P.gradient(sh(C.fir, 0.08), sh(C.fir, -0.1), 0.4); P.felt(0.7);
    P.layer((g) => { const n = 5, cw = w / n; for (let i = 0; i < n; i++) { g.fillStyle = [C.fir, sh(C.fir, 0.1), sh(C.fir, -0.1)][(i * 5 + 1) % 3]; rrect(g, i * cw + 0.03, -0.2, cw - 0.06, h + 0.4, 0.06); } }, C.fir, { lip: 0.7, depth: 0.7, shadow: 0.6 });
    P.layer((g) => { g.fillStyle = C.cream; poly(g, [...archPts(w / 2 - 0.24, 0.24, ys, h - 0.24, 24, cx), ...archPts(w / 2 - 0.44, 0.44, ys, h - 0.44, 24, cx).reverse()]); }, C.cream, { lip: 0.8, shadow: 0.9, depth: 0.7 });
    // the wreath round the plaque
    P.layer((g) => { for (let i = 0; i < 22; i++) { const a = i / 22 * 2 * PI; g.fillStyle = i % 2 ? C.firLight : C.firDark; leaf(g, cx + Math.cos(a) * 1.95, 3.42 + Math.sin(a) * 1.62, 0.78, a + PI / 2 + 0.5, 0.36); } }, C.firLight, { lip: 0.9, shadow: 1.1, depth: 0.8 });
    P.layer((g) => ell(g, cx, 3.42, 1.86, 1.5), C.cream, { lip: 0.9, shadow: 1.2 });
    P.draw((g) => { g.strokeStyle = rgba(C.gold, 0.95); g.lineWidth = 0.05; g.beginPath(); g.ellipse(cx, 3.42, 1.7, 1.34, 0, 0, 7); g.stroke(); });
    P.layer((g) => { for (const a of [0.5, 1.9, 2.6, 4.1, 5.3]) disc(g, cx + Math.cos(a) * 2.02, 3.42 + Math.sin(a) * 1.7, 0.15); }, C.red, { depth: 0.5, shadow: 0.8 });
    P.layer((g) => { ell(g, cx - 0.36, 1.62, 0.36, 0.2, 0.4); ell(g, cx + 0.36, 1.62, 0.36, 0.2, -0.4); poly(g, [[cx - 0.06, 1.6], [cx - 0.4, 0.95], [cx - 0.02, 1.15]]); poly(g, [[cx + 0.06, 1.6], [cx + 0.4, 0.95], [cx + 0.02, 1.15]]); }, C.red, { lip: 1, shadow: 1.1 });
    P.layer((g) => disc(g, cx, 1.62, 0.15), C.redLight, { depth: 0.5 });
    P.layer((g) => disc(g, w - 0.62, 2.9, 0.17), C.gold, { depth: 0.6, shadow: 1 });
    P.innerShade(C.ink, { alpha: 0.22, blurPx: 10 }); };
  const backPaint = (P) => { P.gradient(sh(C.kraftLight, 0.05), sh(C.kraftLight, -0.08), 0.4); P.felt(0.8); const r = P2.rng(9);
    P.layer((g) => { for (let k = 0; k < 9; k++) star(g, -w + 0.7 + (k % 3) * 1.9 + r() * 0.3, 0.9 + Math.floor(k / 3) * 1.95 + r() * 0.3, 0.42, 5, 0.45, r()); }, C.cream, { lip: 0.8, shadow: 0.8, depth: 0.6 });
    P.layer((g) => { for (let k = 0; k < 6; k++) disc(g, -w + 1.65 + (k % 2) * 1.9, 1.85 + Math.floor(k / 2) * 1.95, 0.14); }, C.red, { depth: 0.4, shadow: 0.5 });
    P.innerShade(C.kraftDark, { alpha: 0.25, blurPx: 10 }); };
  const m = mk([pts, paint], { folds: [], contact: { amount: 0 }, back: backPaint, backRes: 1 });
  return m;
}

// ---- 10. digit cards ----------------------------------------------------------------------------------------------
function dayDigit(d) {
  const hgt = BOARD.dayH, w = hgt / 1.5, T = traced((g) => digit(g, d, 0, 0, hgt, 0.3), { w: w + 0.2, h: hgt + 0.1, name: 'day' + d });
  const paint = (P) => { P.gradient(sh(C.red, 0.04), sh(C.redDark, 0.0), 0.5); P.felt(0.7);
    P.layer((g) => { g.strokeStyle = C.redLight; digit(g, d, 0, 0, hgt, 0.12); }, C.redLight, { lip: 0.8, shadow: 0.7, depth: 0.6, felt: 0.4 });
    P.marks('dot', { color: '#fff3e0', alpha: 0.2, size: 0.02, density: 0.3 }); P.innerShade(C.ink, { alpha: 0.22, blurPx: 8 }); };
  return mk([T.pts, paint], { holes: T.holes, folds: [], contact: { amount: 0 }, thickness: 0.1 });
}
function numDigit(d) {
  const hgt = DOOR.numH, w = hgt / 1.5, T = traced((g) => digit(g, d, 0, 0, hgt, 0.31), { w: w + 0.2, h: hgt + 0.1, res: 90, name: 'num' + d });
  const paint = (P) => { P.gradient(sh(C.red, 0.04), sh(C.redDark, 0.0), 0.5); P.felt(0.6); P.innerShade(C.ink, { alpha: 0.2, blurPx: 5 }); };
  return mk([T.pts, paint], { holes: T.holes, folds: [], contact: { amount: 0 }, thickness: 0.07, edgeWidth: 0.045, pxPerUnit: 80 });
}
function flipCard(d) {
  const w = BOARD.flipW, h = BOARD.flipH;
  const pts = P2.fromDrawing((g) => rrect(g, -w / 2, 0, w, h, 0.16), { w: w + 0.2, h: h + 0.1, res: 80, simplify: 0.4 });
  const paint = (P) => { P.gradient(sh(C.navy, 0.14), sh(C.navy, -0.04), 0); P.felt(0.6);
    P.layer((g) => rrect(g, -w / 2 - 0.1, -0.1, w + 0.2, h / 2 + 0.08), sh(C.navy, -0.12), { lip: 0, shadow: 0, shade: 0, felt: 0.4 });
    P.layer((g) => { g.strokeStyle = C.cream; digit(g, d, 0, 0.27, h - 0.54, 0.25); }, C.cream, { lip: 0.6, shadow: 0.9, depth: 0.5 });
    P.draw((g) => { g.fillStyle = rgba('#17152c', 0.85); g.fillRect(-w / 2, h / 2 - 0.035, w, 0.07); g.fillStyle = rgba('#8b8cc0', 0.5); g.fillRect(-w / 2, h / 2 - 0.075, w, 0.035); });
    P.layer((g) => { rrect(g, -w / 2 - 0.02, h / 2 - 0.2, 0.14, 0.4, 0.05); rrect(g, w / 2 - 0.12, h / 2 - 0.2, 0.14, 0.4, 0.05); }, C.gold, { depth: 0.4, shadow: 0.6 }); };
  return mk([pts, paint], { folds: [], contact: { amount: 0 }, edgeWidth: 0.04, pxPerUnit: 80 });
}

// ---- 11. place everything (casters before the pieces they shade: the key is on the left) ------------------------------
const BX = -6.5, BZ = 0.6, HX = 7.75, HZ = 0.4;
add('lantern', 'prop', 0.3, put(lantern(), -13.6, 2.3, { yaw: face(-13.6, 2.3, 0.05), level: true }));
const boardN = boardNode();
add('board', 'board', 0, node(boardN, 11, BX, BZ, 0.07, { level: true }));
add('tree 1', 'tree', 1, fir(101, -13.6, -3.6, 0.45, { Ht: 12.5, Wd: 6.6, tiers: 5 }));
add('tree 2', 'tree', 1, fir(103, -8.2, -5.6, -0.45, { Ht: 13.5, Wd: 7.0, tiers: 5, col: C.spruce }));
add('tree 3', 'tree', 1, fir(105, -1.3, -6.2, 0.45, { Ht: 14.0, Wd: 7.2, tiers: 5 }));
add('drift back', 'drift', 0, put(drift(11, { w: 9.5, h: 2.4, bumps: 2.4 }), 1.4, -3.4, { yaw: face(1.4, -3.4, 0.04), level: true }));
add('tree 4', 'tree', 1, fir(107, 0.9, -2.2, -0.45, { Ht: 9.0, Wd: 4.8, tiers: 4, col: C.spruce, baubles: true, top: true }));
const houseN = houseNode(HX, HZ);
add('house', 'house', 0, node(houseN, HOUSE.wallH + HOUSE.roofH, HX, HZ, 0.13, { level: true }));
add('tree 5', 'tree', 1, fir(109, 13.6, -4.6, 0.45, { Ht: 13.0, Wd: 6.6, tiers: 5 }));
add('tree 7', 'tree', 1, fir(113, 14.6, -1.2, -0.45, { Ht: 6.6, Wd: 4.0, tiers: 3, col: C.fir }));
add('tree 6', 'tree', 1, fir(111, -15.2, 0.2, 0.45, { Ht: 6.2, Wd: 3.8, tiers: 3, col: C.firLight }));
add('logs', 'prop', 0, put(logs(), 11.3, 1.9, { yaw: face(11.3, 1.9, -0.05), level: true }));
add('mailbox', 'prop', 0, put(mailbox(), 13.3, 2.9, { yaw: face(13.3, 2.9, -0.1), level: true }));
add('holly', 'bush', 0.6, put(holly(31), -0.9, 3.4, { yaw: face(-0.9, 3.4, 0.06), scale: 1.15 }));
add('drift left', 'drift', 0, put(drift(13, { w: 7.5, h: 2.0, bumps: 2.1, tufts: [[-2.2, 1], [2.6, 0.8]] }), -6.6, 3.9, { yaw: face(-6.6, 3.9, 0.05), level: true }));
add('drift right', 'drift', 0, put(drift(17, { w: 7.0, h: 1.9, bumps: 1.7, tufts: [[1.9, 0.9]] }), 7.4, 4.1, { yaw: face(7.4, 4.1, -0.05), level: true }));
for (const p of PIECES) if (p.name === 'lantern' || p.name === 'house') H.glowing(p.handle.group);

H.setHero(H.popup(null, null, { node: new THREE.Group(), height: 0.1, x: 0, z: 0, yaw: 0 }));   // no hero: an empty handle
H.start();

// ---- 12. the moving parts: door, numbers, digits, gifts -----------------------------------------------------------
const pc = window.__papercraft, lens = pc.post;
seedN = 1500; const door = doorLeaf(); houseN.userData.door.add(door);
const setDoor = (how) => { door.visible = how !== 'none'; houseN.userData.door.rotation.y = how === 'open' ? -HOUSE.openDeg * PI / 180 : 0; };
const numG = new THREE.Group(); numG.position.z = 0.1; door.add(numG);
const slotsG = boardN.userData.slots;
const cache = { day: [], flip: [], num: [] };
const dig = (kind, d) => { if (!cache[kind][d]) { seedN = { day: 2000, flip: 2100, num: 2200 }[kind] + d * 3; cache[kind][d] = { day: dayDigit, flip: flipCard, num: numDigit }[kind](d); } return cache[kind][d]; };
const TILT = { 3: [-0.045, 0.03, -0.02], 2: [-0.04, 0.035], 1: [-0.03] };
function setDigits({ days = '', hms = '', num = '' } = {}) {
  slotsG.clear(); numG.clear();
  const n = days.length; [...days].forEach((ch, i) => { const m = dig('day', +ch).clone(); m.position.set(BOARD.dayX[n][i], BOARD.dayY, 0); m.rotation.z = TILT[n][i]; slotsG.add(m); });
  [...hms].forEach((ch, i) => { if (ch === ' ') return; const m = dig('flip', +ch).clone(); m.position.set(BOARD.flipX[i], BOARD.flipY, -0.03); slotsG.add(m); });
  const xs = num.length === 1 ? DOOR.numX1 : DOOR.numX; [...num].forEach((ch, i) => { const m = dig('num', +ch).clone(); m.position.set(xs[i], DOOR.numY, 0); numG.add(m); });
}
const GIFTS = makeGifts({ THREE, P2, C, sh, mix, rgba, PI, collage, cut, traced, poly, disc, ell, halfEll, rrect, leaf, limb, stroke, star, heart, text, blade, snowCap, digit, archPts, q2 });
const giftSpot = houseN.userData.giftSpot, giftCache = {};
const giftMesh = (key) => { if (giftCache[key]) return giftCache[key]; const S = GIFTS[key](); seedN = 3000 + (Number(key) || 0) * 7; const m = mk(S.card, { thickness: 0.09, edgeWidth: 0.065, ...(S.card[2] || {}) }); H.glowing(m); return (giftCache[key] = m); };
const bitMesh = (key, which) => { const S = GIFTS[key](), b = S.bits[which]; seedN = 5000 + (Number(key) || 0) * 7 + which * 3; const m = mk(b, { thickness: 0.07, edgeWidth: 0.05, folds: [], contact: { amount: 0 }, pxPerUnit: 80, ...(b[2] || {}) }); m.position.y = 1.2; return m; };
function setGift(key) { giftSpot.clear(); if (key != null && key !== 0 && key !== '0' && key !== '' && GIFTS[key]) giftSpot.add(giftMesh(key)); }
function setState(s) { const [days, hms, dr, num, gift] = s.split(','); setDigits({ days, hms, num: dr === 'shut' ? num : '' }); setDoor(dr); setGift(gift); }

// ---- 13. switches and jobs ----------------------------------------------------------------------------------------
const meshes = (g) => { const out = []; g.traverse((o) => { if (o.isMesh) out.push(o); }); return out; };
const showAll = (on) => { for (const p of PIECES) p.handle.group.visible = on; };
/** Only obj's meshes stay drawn (everything else in the pieces is hidden); returns the undo. */
const solo = (obj) => { const keep = new Set(obj ? meshes(obj) : []), ch = []; for (const p of PIECES) { p.handle.group.visible = true; p.handle.group.traverse((q) => { if (q.isMesh) { ch.push([q, q.visible]); q.visible = keep.has(q) && q.visible; } }); } return () => { for (const [q, v] of ch) q.visible = v; }; };
const only = (id) => { for (const p of PIECES) p.handle.group.visible = p.id === id; };
const ghost = (g, on) => { for (const m of meshes(g)) for (const mat of [].concat(m.material)) { mat.colorWrite = !on; mat.depthWrite = !on; } };   // casts its shadow, draws nothing
const beyond = H.scene.children.find((o) => o.isMesh && o !== sheet && o.geometry.type === 'PlaneGeometry');
const mats0 = [sheet.material, beyond.material, H.scene.background];
function backdrop(c) {
  if (!c) { sheet.material = mats0[0]; beyond.material = mats0[1]; H.scene.background = mats0[2]; return; }
  const m = new THREE.MeshBasicMaterial({ color: c === 'white' ? 0xffffff : 0x000000 });
  sheet.material = m; beyond.material = m; H.scene.background = new THREE.Color(c === 'white' ? 0xffffff : 0x000000);
}
const settle = () => { for (const h of H.hinges) { h.swayAmp = 0; h.reset(1); } pc.step(1 / 60); };
const draw = () => lens.render(0);
const cv = H.renderer.domElement;
const save = (name) => post('/save?name=' + encodeURIComponent(name), cv.toDataURL('image/png'));
const crop2d = document.createElement('canvas');
const saveCrop = (name, r) => { const k = cv.width / FW; crop2d.width = Math.round(r.w * k); crop2d.height = Math.round(r.h * k); crop2d.getContext('2d').drawImage(cv, Math.round(r.x * k), Math.round(r.y * k), crop2d.width, crop2d.height, 0, 0, crop2d.width, crop2d.height); return post('/save?name=' + encodeURIComponent(name), crop2d.toDataURL('image/png')); };
const clean = () => { lens.o.grain = 0; lens.o.chroma = 0; lens.apply(); };
const proj = (v) => { const q = v.clone().project(H.camera); return [+((q.x * 0.5 + 0.5) * FW).toFixed(2), +((1 - (q.y * 0.5 + 0.5)) * FH).toFixed(2)]; };
const wp = (obj, x = 0, y = 0, z = 0) => { obj.updateWorldMatrix(true, false); return proj(obj.localToWorld(new THREE.Vector3(x, y, z))); };
function rectOf(obj, pad = 0) { obj.updateWorldMatrix(true, true); const b = new THREE.Box3().setFromObject(obj); let x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;
  for (const x of [b.min.x, b.max.x]) for (const y of [b.min.y, b.max.y]) for (const z of [b.min.z, b.max.z]) { const [sx, sy] = proj(new THREE.Vector3(x, y, z)); x0 = Math.min(x0, sx); y0 = Math.min(y0, sy); x1 = Math.max(x1, sx); y1 = Math.max(y1, sy); }
  x0 = Math.max(0, Math.floor(x0 - pad)); y0 = Math.max(0, Math.floor(y0 - pad)); x1 = Math.min(FW, Math.ceil(x1 + pad)); y1 = Math.min(FH, Math.ceil(y1 + pad)); return { x: x0, y: y0, w: x1 - x0, h: y1 - y0 }; }
const o = lens.o, ao0 = o.ao, el0 = o.edgeLine;
const flat = (on) => { o.ao = on ? 0 : ao0; o.edgeLine = on ? 0 : el0; lens.apply(); };
/** B / W of whatever is visible now, cropped to r. */
async function bw(name, r) { flat(true); backdrop('black'); draw(); await saveCrop(`${name}_B.png`, r); backdrop('white'); draw(); await saveCrop(`${name}_W.png`, r); backdrop(null); flat(false); }

if (Q.has('clean') || Q.has('job')) clean();
setState(Q.get('state') || '31,123456,shut,1,0');
if (Q.has('only')) only(String(Q.get('only')).padStart(2, '0'));
if (Q.has('bg')) backdrop(Q.get('bg'));

const GIFT_RECT_PAD = 6;
function giftRect() {   // the common rect of every gift: the box a 4.9 x 6.4 card at the gift spot can fill
  const g = new THREE.Mesh(new THREE.BoxGeometry(5.0, 6.5, 0.2)); g.position.y = 3.25; giftSpot.add(g); const r = rectOf(g, GIFT_RECT_PAD); giftSpot.remove(g); return r; }

async function job(kind) {
  log(`build ${pc.buildMs} ms, ${PIECES.length} pieces, canvas ${cv.width}x${cv.height}`);
  settle();
  const DIR = Q.get('dir') || 'raw';
  if (kind === 'one') { draw(); await save(Q.get('name') || 'shots/one.png'); }
  if (kind === 'shots') {
    const list = (Q.get('list') || 'day01_shut=31,123456,shut,1,0;day01_open=31,123456,open,,1;day03_open=29,084512,open,,3;day24_open=8,201507,open,,24;not_december=214,093048,shut,,closed').split(';').map((s) => s.split('='));
    for (const [name, st] of list) { setState(st); draw(); await save(`${DIR}/shot_${name}.png`); }
  }
  if (kind === 'export') {     // scenery: exactly the island's passes (S_k: pieces 1..k cast, none drawn; C_k: + piece k; B_k / W_k alone)
    setState(',,none,,');
    const cam = H.camera, fw = new THREE.Vector3(); cam.getWorldDirection(fw);
    const meta = PIECES.map((p) => { const w = new THREE.Vector3(); p.handle.group.getWorldPosition(w); const v = proj(w);
      return { id: p.id, name: p.name, kind: p.kind, sway: p.sway, hx: v[0], hy: v[1], dist: +w.clone().sub(cam.position).dot(fw).toFixed(3) }; });
    await post('/save?name=raw/meta.json', JSON.stringify({ w: FW, h: FH, pieces: meta }, null, 1));
    showAll(false); draw(); await save('raw/G0.png');
    flat(true); backdrop('black'); draw(); await save('raw/B0.png'); backdrop('white'); draw(); await save('raw/W0.png'); backdrop(null); flat(false);
    for (let k = 0; k < PIECES.length; k++) {
      const p = PIECES[k];
      PIECES.forEach((q, j) => { q.handle.group.visible = j <= k; ghost(q.handle.group, true); });
      draw(); await save(`raw/S_${p.id}.png`);
      ghost(p.handle.group, false); draw(); await save(`raw/C_${p.id}.png`);
      only(p.id); flat(true); backdrop('black'); draw(); await save(`raw/B_${p.id}.png`); backdrop('white'); draw(); await save(`raw/W_${p.id}.png`); backdrop(null); flat(false);
      log(`export ${k + 1}/${PIECES.length}`);
    }
    PIECES.forEach((q) => { ghost(q.handle.group, false); q.handle.group.visible = true; });
  }
  if (kind === 'sprites') {    // door, digits, extras: each alone over black / white, plus the scene without (S) and with (C) it for its shadow
    const M = { frame: { w: FW, h: FH }, pitch: PITCH, crops: {} };
    const front = houseN.userData.front, hp = (x, y, z = 0) => wp(front, x, y, z);
    const shot = async (name, obj, pad, prep, hide) => {   // prep(): the scene with obj; hide(): the same without
      const r = rectOf(obj, pad); M.crops[name] = r;
      showAll(true); hide(); draw(); await saveCrop(`raw/sp/${name}_S.png`, r);
      prep(); draw(); await saveCrop(`raw/sp/${name}_C.png`, r);
      const un = solo(obj); await bw(`raw/sp/${name}`, r); un();
    };
    // the door
    setState(',,shut,,'); await shot('door_shut', door, 30, () => { door.visible = true; }, () => { door.visible = false; });
    M.doorLeaf = rectOf(door, 0); M.doorHinge = { top: wp(houseN.userData.door, 0, DOOR.h, 0), bottom: wp(houseN.userData.door, 0, 0, 0) };
    M.numSlots = DOOR.numX.map((x) => wp(door, x, DOOR.numY + DOOR.numH / 2, 0.1)); M.numSlot1 = DOOR.numX1.map((x) => wp(door, x, DOOR.numY + DOOR.numH / 2, 0.1));
    M.numRef = wp(door, DOOR.numX[0], DOOR.numY + DOOR.numH / 2, 0.1);
    setState(',,open,,'); await shot('door_open', door, 90, () => { door.visible = true; }, () => { door.visible = false; });
    // digits: each once, at a reference slot
    const c3 = (x, y) => wp(slotsG, x, y, 0);
    M.daySlots = { 3: BOARD.dayX[3].map((x) => c3(x, BOARD.dayY + BOARD.dayH / 2)), 2: BOARD.dayX[2].map((x) => c3(x, BOARD.dayY + BOARD.dayH / 2)), 1: BOARD.dayX[1].map((x) => c3(x, BOARD.dayY + BOARD.dayH / 2)) };
    M.dayRef = M.daySlots[3][1]; M.dayTilt = TILT;
    M.flipSlots = BOARD.flipX.map((x) => c3(x, BOARD.flipY + BOARD.flipH / 2)); M.flipRef = M.flipSlots[2];
    for (let d = 0; d < 10; d++) {
      setState(',,shut,,'); const m = dig('day', d).clone(); m.position.set(0, BOARD.dayY, 0); slotsG.add(m);
      await shot(`day_${d}`, m, 22, () => { m.visible = true; }, () => { m.visible = false; }); slotsG.clear();
      const f = dig('flip', d).clone(); f.position.set(BOARD.flipX[2], BOARD.flipY, -0.03); slotsG.add(f);
      await shot(`flip_${d}`, f, 16, () => { f.visible = true; }, () => { f.visible = false; }); slotsG.clear();
      const nn = dig('num', d).clone(); nn.position.set(DOOR.numX[0], DOOR.numY, 0); numG.add(nn);
      await shot(`num_${d}`, nn, 14, () => { nn.visible = true; }, () => { nn.visible = false; }); numG.clear();
      log('digits ' + d);
    }
    // the gift spot: the common rect, the hinge, a generic shadow (a ghost card casts it)
    setState(',,open,,');
    M.gift = giftRect(); M.giftHinge = { x: wp(giftSpot)[0], y: wp(giftSpot)[1] };
    { const gm = new THREE.Mesh(new THREE.ExtrudeGeometry(new THREE.Shape(archPts(1.9, 0, 3.4, 5.3, 16).map(([x, y]) => new THREE.Vector2(x, y))), { depth: 0.08, bevelEnabled: false }), new THREE.MeshBasicMaterial()); gm.castShadow = true; giftSpot.add(gm);
      const r = { x: M.gift.x - 40, y: M.gift.y - 20, w: M.gift.w + 200, h: M.gift.h + 60 }; r.w = Math.min(r.w, FW - r.x); r.h = Math.min(r.h, FH - r.y); M.crops.gift_shadow = r;
      gm.visible = false; draw(); await saveCrop('raw/sp/gift_shadow_S.png', r); gm.visible = true; ghost(gm, true); draw(); await saveCrop('raw/sp/gift_shadow_C.png', r); giftSpot.remove(gm); }
    // life: flakes, smoke, bulbs, the window, the chimney
    M.bulbs = BULBS.map((b) => { const [x, y] = hp(b.x, b.y - 0.04, 0.05); return { x, y, color: b.c }; });
    M.chimneyTop = wp(houseN, houseN.userData.chimTop.x, houseN.userData.chimTop.y, houseN.userData.chimTop.z);
    M.window = { tl: hp(-HOUSE.ox, HOUSE.oy1), br: hp(HOUSE.ox, HOUSE.oy0), spring: hp(0, HOUSE.oys) };
    M.windowPoly = archPts(HOUSE.ox, HOUSE.oy0, HOUSE.oys, HOUSE.oy1, 16).map(([x, y]) => hp(x, y));
    const loose = new THREE.Group(); loose.position.set(1.5, 0, 3.0); loose.rotation.x = -0.25; H.scene.add(loose);
    for (const [name, pp] of Object.entries(lifeCards())) { const m = mk(pp, { folds: [], contact: { amount: 0 }, thickness: 0.06, edgeWidth: 0.04, pxPerUnit: 90 }); m.position.y = 2; loose.add(m);
      const r = rectOf(m, 8); M.crops[name] = r; const un = solo(null); await bw(`raw/sp/${name}`, r); un(); loose.remove(m); }
    await post('/save?name=raw/sp/meta.json', JSON.stringify(M, null, 1));
  }
  if (kind === 'gifts') {      // gifts and their bits, alone over black / white, in the common rect / a tight crop
    setState(',,open,,'); const r = giftRect(), M = { gift: r, bits: {} }, keys = (Q.get('keys') || '').split(',').filter(Boolean);
    for (const key of keys) { setGift(key); let un = solo(giftSpot); await bw(`raw/g/g_${key}`, r); un();
      setGift(null); for (const ab of [0, 1]) { if (!GIFTS[key]().bits) continue; const m = bitMesh(key, ab); giftSpot.add(m); const rb = rectOf(m, 6); M.bits[`${key}_${'ab'[ab]}`] = rb; un = solo(giftSpot); await bw(`raw/g/b_${key}_${'ab'[ab]}`, rb); un(); giftSpot.remove(m); }
      log('gift ' + key); }
    await post(`/save?name=raw/g/meta_${keys[0]}.json`, JSON.stringify(M, null, 1));
  }
  if (kind === 'caption') {    // the caption strip of the board, rendered exactly as the board's own sprite pass (C_02: lantern casts, board drawn)
    setState(',,none,,'); const bi = PIECES.findIndex((p) => p.name === 'board');
    PIECES.forEach((q, j) => { q.handle.group.visible = j <= bi; ghost(q.handle.group, j < bi); });
    const f = boardN.userData.face, cs = [[-5.25, 3.86], [5.25, 3.86], [5.25, 4.98], [-5.25, 4.98]].map(([x, y]) => wp(f, x, y, 0.05));
    const x0 = Math.floor(Math.min(...cs.map((c) => c[0]))), x1 = Math.ceil(Math.max(...cs.map((c) => c[0]))), y0 = Math.floor(Math.min(...cs.map((c) => c[1]))), y1 = Math.ceil(Math.max(...cs.map((c) => c[1])));
    const r = { x: x0, y: y0, w: x1 - x0, h: y1 - y0 };
    draw(); await saveCrop(`raw/cap/cap_${CAP}.png`, r); await post('/save?name=raw/cap/meta.json', JSON.stringify({ caption: r, corners: cs }));
    PIECES.forEach((q) => { ghost(q.handle.group, false); q.handle.group.visible = true; });
  }
  if (kind === 'sheet') {      // gifts, 8 to a frame, standing in a row on the snow (review only)
    setState(',,none,,'); showAll(false); const keys = (Q.get('keys') || '').split(',').filter(Boolean);
    const row = new THREE.Group(); H.scene.add(row);
    keys.forEach((key, i) => { const m = giftMesh(key); const g = new THREE.Group(); g.position.set(-12.3 + (i % 5) * 6.15, 0.02, i < 5 ? -3.4 : 3.6); g.rotation.x = -0.16; g.add(m); row.add(g);
      GIFTS[key]().bits && [0, 1].forEach((ab) => { const b = bitMesh(key, ab); b.position.set(2.2 + (ab ? 0.5 : 0), ab ? 2.4 : 0.1, 0.3); g.add(b); }); });
    draw(); await save(`${DIR}/sheet_${Q.get('name') || keys[0]}.png`);
  }
  await post('/done', '');
}
// loose life cards: three snowflakes, three puffs of chimney smoke
function lifeCards() {
  const flake = (R, arms) => collage('flake', R * 2.4, R * 2.4, [
    { c: C.snowCard, f: (g) => { g.strokeStyle = g.fillStyle; g.save(); g.translate(0, R * 1.15); for (let i = 0; i < 6; i++) { g.rotate(PI / 3); stroke(g, [[0, 0], [0, R]], R * 0.3); if (arms) { stroke(g, [[0, R * 0.55], [R * 0.3, R * 0.85]], R * 0.24); stroke(g, [[0, R * 0.55], [-R * 0.3, R * 0.85]], R * 0.24); } } g.restore(); disc(g, 0, R * 1.15, R * 0.3); } },
  ], { free: true, shade: 0.12, speck: 0, base: C.snowCard });
  const puff = (seed, R) => { const r = P2.rng(seed), bl = Array.from({ length: 6 }, (_, i) => ({ a: i / 6 * 6.283 + r(), d: R * (0.4 + r() * 0.2), s: R * (0.5 + r() * 0.2) }));
    return collage('puff', R * 3.4, R * 3.4, [
      { c: '#e7e3ee', f: (g) => { disc(g, 0, R * 1.6, R * 0.75); for (const b of bl) disc(g, Math.cos(b.a) * b.d, R * 1.6 + Math.sin(b.a) * b.d, b.s); } },
      { c: '#f4f1f6', f: (g) => { disc(g, -R * 0.12, R * 1.72, R * 0.5); for (const b of bl.slice(0, 3)) disc(g, Math.cos(b.a) * b.d * 0.8 - R * 0.1, R * 1.7 + Math.sin(b.a) * b.d * 0.8, b.s * 0.55); }, o: { lip: 0.6, shadow: 0.7, shadowColor: 'rgba(90,80,130,0.35)' } },
    ], { free: true, shade: 0.16, speck: 0, base: '#e7e3ee' }); };
  return { flake_1: flake(0.32, false), flake_2: flake(0.5, true), flake_3: flake(0.72, true), smoke_1: puff(3, 0.5), smoke_2: puff(5, 0.72), smoke_3: puff(8, 0.98) };
}
if (Q.has('job')) job(Q.get('job')); else settle();
