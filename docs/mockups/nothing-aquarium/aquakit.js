// Aquarium, parts shared by both styles. Every builder takes the style's materials and returns a group whose
// userData.pts holds the points the game needs (local coordinates). World: x = frame x, y up from the sand, z to the viewer.
import { THREE, limb, ball, rbox, shadows, rnd, GROUND, TILT } from './common.js';

const S = Math.sin(TILT), C = Math.cos(TILT);
export const wy = (fy, z) => (GROUND + z * S - fy) / C;        // world y that lands on frame y at depth z
const fin = (p, sx, sy, mat, rot = 0, sz = 0.7) => { const m = ball(p, 1, mat, sx, sy, sz); m.rotation.z = rot; return m; };
function band(x, a, b, c, mat, w = 3) {                         // a stripe round an ellipsoid body at x
  const R = Math.sqrt(Math.max(0.02, 1 - x * x / (a * a))), t = new THREE.Mesh(new THREE.TorusGeometry(1, 0.07, 10, 56), mat);
  t.rotation.y = Math.PI / 2; t.scale.set(c * R, b * R, w / 0.14); t.position.x = x; return t;
}
function eye(g, [x, y, z], r, m) {
  g.add(ball([x, y, z], r, m.eyeW)); g.add(ball([x + r * 0.2, y - r * 0.02, z + r * 0.6], r * 0.58, m.pupil));
  if (m.hi) g.add(ball([x + r * 0.02, y + r * 0.3, z + r * 1.06], r * 0.2, m.hi));
}

// ---- fish: 1 round puffer, 2 long one, 3 tall angel with big fins, 4 banded clown. Head at +x, body middle at the origin ----
export function fish(kind, m) {
  const B = new THREE.Group(), T = new THREE.Group(), g = new THREE.Group();
  let a, b, c, pivot, mouth;
  const zs = (x, y) => c * Math.sqrt(Math.max(0.05, 1 - x * x / (a * a) - y * y / (b * b)));
  const body = () => { B.add(ball([0, 0, 0], 1, m.body, a, b, c)); B.add(ball([a * 0.06, -b * 0.24, 0], 1, m.belly, a * 0.88, b * 0.8, c * 1.03));
    if (m.hi) { const gx = -a * 0.2, gy = b * 0.52, s1 = ball([gx, gy, zs(gx, gy) + 0.15], 1, m.hi, a * 0.2, b * 0.075, 0.25); s1.rotation.z = 0.12; B.add(s1); B.add(ball([gx + a * 0.3, gy - b * 0.04, zs(gx + a * 0.3, gy - b * 0.04) + 0.15], 1, m.hi, a * 0.045, a * 0.045, 0.25)); } };
  if (kind === 1) {
    a = 15; b = 13; c = 11; body();
    B.add(fin([-3, b + 0.6, 0], 5.5, 3.6, m.fin, 0.35)); B.add(fin([-4, -b - 0.2, 0], 4.5, 3, m.fin, -0.35));
    B.add(fin([-2.5, -3, c + 0.2], 4.8, 3, m.fin, -0.5, 1.3));
    for (const [x, y] of [[-6, 5], [-9, -1], [-3, 0.5], [0.5, 6.5], [-11, 5], [-6, -5.5], [2, -6]]) B.add(ball([x, y, zs(x, y) + 0.1], 1.25, m.mark, 1, 1, 0.4));
    eye(B, [7.4, 3.6, zs(7.4, 3.6) - 1.7], 4.6, m);
    B.add(ball([a - 0.5, -2.6, 0], 2.3, m.lip, 0.7, 1, 1.3));
    T.add(fin([-5.5, 0, 0], 7, 6.4, m.fin)); T.add(ball([-0.5, 0, 0], 2.6, m.body, 1.4, 1, 0.8));
    pivot = [-a + 2.5, 0]; mouth = [a + 0.6, -2.6];
  } else if (kind === 2) {
    a = 24; b = 6.6; c = 5.6; body();
    B.add(fin([-3, b + 1.3, 0], 14, 3.2, m.fin)); B.add(fin([-9, -b - 0.5, 0], 6.5, 2.4, m.fin));
    B.add(ball([-1.5, 0.9, c * 0.74], 1, m.mark, a * 0.74, 1.5, 1.7));
    B.add(fin([6, -2.4, c + 0.2], 4.2, 2.2, m.fin, -0.5, 1.1));
    eye(B, [16.6, 1.5, zs(16.6, 1.5) - 1.0], 3.2, m);
    B.add(ball([a - 0.4, -0.9, 0], 1.6, m.lip, 0.7, 1, 1.3));
    T.add(fin([-6.5, 3.8, 0], 7.5, 2.8, m.fin, -0.5)); T.add(fin([-6.5, -3.8, 0], 7.5, 2.8, m.fin, 0.5)); T.add(ball([-0.5, 0, 0], 2.2, m.body, 1.5, 1, 0.8));
    pivot = [-a + 2, 0]; mouth = [a + 0.4, -0.9];
  } else if (kind === 3) {
    a = 14; b = 14; c = 5.2; body();
    B.add(fin([-7.5, b + 7, 0], 6.2, 13, m.fin, 0.6)); B.add(fin([-7.5, -b - 7, 0], 6.2, 13, m.fin, -0.6));
    B.add(limb([5, -b + 3, 2], [-2, -b - 17, 2], 0.75, m.fin, 0.4)); B.add(limb([7, -b + 4, -2], [1.5, -b - 15, -2], 0.75, m.fin, 0.4));
    B.add(band(4.2, a, b, c, m.mark, 3.4)); B.add(band(-5, a, b, c, m.mark, 3.4));
    B.add(ball([a - 1.5, -1, 0], 3.2, m.body, 1.35, 0.85, 0.9));
    eye(B, [8.6, 3.4, zs(8.6, 3.4) - 1.2], 3.8, m);
    B.add(ball([a + 2.3, -1.4, 0], 1.5, m.lip, 0.7, 1, 1.3));
    T.add(fin([-6.5, 0, 0], 7.6, 6.6, m.fin)); T.add(ball([-0.5, 0, 0], 2.4, m.body, 1.4, 1, 0.8));
    pivot = [-a + 2, 0]; mouth = [a + 3, -1.4];
  } else {
    a = 17; b = 10; c = 8; body();
    B.add(fin([-1.5, b + 1.6, 0], 9.5, 4.6, m.fin)); B.add(fin([1, -b - 1.2, 0], 5.2, 3.3, m.fin, -0.2));
    B.add(band(5.6, a, b, c, m.mark, 4)); B.add(band(-6.4, a, b, c, m.mark, 4));
    B.add(fin([-0.5, -2.6, c + 0.2], 4.6, 2.8, m.fin, -0.5, 1.2));
    eye(B, [10.6, 2.6, zs(10.6, 2.6) - 1.4], 4.0, m);
    B.add(ball([a - 0.4, -1.6, 0], 1.9, m.lip, 0.7, 1, 1.3));
    T.add(fin([-7, 4.6, 0], 8.4, 5.2, m.fin, -0.45)); T.add(fin([-7, -4.6, 0], 8.4, 5.2, m.fin, 0.45)); T.add(ball([-0.5, 0, 0], 2.8, m.body, 1.5, 1, 0.8));
    pivot = [-a + 2.5, 0]; mouth = [a + 0.4, -1.6];
  }
  T.position.set(pivot[0], pivot[1], -0.2);
  shadows(B, true, true); shadows(T, false, true);
  g.add(T, B); g.userData = { body: B, tail: T, pts: { c: [0, 0, 0], m: [mouth[0], mouth[1], 0], p: [pivot[0], pivot[1], 0] } };
  return g;
}

// ---- treasure chest, seen from its end: the lid is an arch, hinged at its lower left corner ---------------------------------
// m: wood, band, lock, gold, dark
export function chest(m) {
  const base = new THREE.Group(), lid = new THREE.Group(), g = new THREE.Group(), W2 = 26, D = 30, BH = 20;
  const b = rbox(W2 * 2 - 2, BH, D, 2.4, m.wood); b.position.y = BH / 2; base.add(b);
  for (const x of [-15, 15]) { const s = rbox(5, BH + 0.6, D + 1.6, 1, m.band); s.position.set(x, BH / 2, 0); base.add(s); }
  const rim = rbox(W2 * 2, 3, D + 1.6, 1.2, m.band); rim.position.y = BH - 1; base.add(rim);
  const foot = rbox(W2 * 2, 2.6, D + 1.6, 1.2, m.band); foot.position.y = 1.3; base.add(foot);
  const r = rnd(4); for (let i = 0; i < 16; i++) base.add(ball([-18 + r() * 36, BH + 1 + r() * 5.5, -8 + r() * 18], 2.6 + r() * 1.6, Array.isArray(m.gold) ? m.gold[i % m.gold.length] : m.gold));
  // lid: its own origin is the hinge (lower left corner)
  const arch = (w, h0, h1) => { const s = new THREE.Shape(); s.moveTo(0, 0); s.lineTo(w, 0); s.lineTo(w, h0); s.absellipse(w / 2, h0, w / 2, h1, 0, Math.PI, false); s.lineTo(0, 0); return s; };
  const ext = (shape, depth, mat, bev = 1.2) => { const geo = new THREE.ExtrudeGeometry(shape, { depth: depth - 2 * bev, bevelEnabled: true, bevelThickness: bev, bevelSize: bev, bevelOffset: -bev, bevelSegments: 4, curveSegments: 28 }); geo.translate(0, 0, -(depth - 2 * bev) / 2); return new THREE.Mesh(geo, mat); };
  lid.add(ext(arch(W2 * 2, 4, 13), D, m.wood, 2));
  for (const x of [-15, 15]) { const s = ext(arch(5, 4.4, 0.01), D + 1.6, m.band, 0.6); s.scale.set(1, 1, 1); const k = Math.sqrt(1 - (x / W2) * (x / W2)); s.scale.y = (4 + 13 * k + 0.5) / 4.4; s.position.set(W2 + x - 2.5, 0, 0); lid.add(s); }
  const lrim = rbox(W2 * 2 + 0.6, 3, D + 1.8, 1.2, m.band); lrim.position.set(W2, 1.5, 0); lid.add(lrim);
  const hasp = rbox(9, 12, 2.4, 1.6, m.lock); hasp.position.set(W2, -1.5, D / 2 + 1.2); lid.add(hasp);
  lid.add(ball([W2, -2.5, D / 2 + 2.4], 1.5, m.dark, 1, 1.3, 0.5));
  lid.position.set(-W2, BH + 0.4, 0);
  shadows(base); shadows(lid);
  g.add(base, lid); g.userData = { base, lid, pts: { h: [-W2, BH + 0.4, 0], b: [0, 0, 0] } };
  return g;
}

// ---- snail: about 30 long, facing right; the shell is a separate piece -------------------------------------------------------
// m: skin, shell, spiral, eyeW, pupil, hi
export function snail(m) {
  const body = new THREE.Group(), shell = new THREE.Group(), g = new THREE.Group();
  const foot = limb([-9, 2.4, 0], [9, 2.6, 0], 2.5, m.skin, 2.9); foot.scale.z = 1.5; body.add(foot);
  body.add(limb([-9, 2.2, 0], [-15, 1.2, 0], 2.2, m.skin, 1.0));
  body.add(limb([9, 3, 0], [12.4, 7.4, 0], 3.0, m.skin, 3.3));
  for (const z of [1.9, -1.9]) { body.add(limb([12.6, 9, z], [14.4, 15.4, z * 1.5], 0.75, m.skin)); eye(body, [14.4, 15.8, z * 1.5], 2.0, m); }
  body.add(ball([15.2, 6.4, 1.6], 0.7, m.pupil));
  const SX = -3, SY = 10.2, R = 9.6;
  shell.add(ball([SX, SY, 0], R, m.shell, 1, 1, 0.58));
  const pts = []; for (let i = 0; i <= 90; i++) { const t = i / 90, rr = R * 0.9 * (1 - t * 0.9), an = -0.9 + t * Math.PI * 4.4; pts.push(new THREE.Vector3(SX + Math.cos(an) * rr, SY + Math.sin(an) * rr, R * 0.58 * Math.sqrt(Math.max(0.02, 1 - (rr / R) * (rr / R))) + 0.2)); }
  shell.add(new THREE.Mesh(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts), 160, 0.95, 8), m.spiral));
  shadows(body); shadows(shell);
  g.add(body, shell); g.userData = { body, shell, pts: { b: [SX, 0, 0] } };
  return g;
}

// ---- near plants --------------------------------------------------------------------------------------------------------------
// ribbons: tall blades of weed, root at the origin
export function plantRibbons(m, h = 100, seed = 3) {
  const g = new THREE.Group(), r = rnd(seed);
  const blades = [[-9, 0.72, -0.5, 4.2, -3], [9, 0.6, 0.55, 4.0, -2], [-4, 1.0, 0.25, 5.0, 0], [5, 0.86, -0.3, 4.6, 2], [0, 0.5, 0.1, 3.6, 4]];
  blades.forEach(([dx, k, lean, w, z], bi) => {
    const s = new THREE.Group(), n = 16, H = h * k, ph = r() * 6; let prev = null;
    for (let i = 0; i <= n; i++) { const t = i / n, p = [dx * (1 - t * 0.4) + lean * H * 0.28 * t * t + Math.sin(t * 5.2 + ph) * 4.2 * t, t * H, 0]; if (prev) s.add(limb(prev.p, p, prev.w, bi % 2 ? m.leaf2 : m.leaf, w * (1 - t * 0.82) + 0.5)); prev = { p, w: w * (1 - t * 0.82) + 0.5 }; }
    s.scale.z = 0.3; s.position.z = z; g.add(s);
  });
  if (m.base) g.add(ball([0, 0.6, 0], 7.5, m.base, 1.5, 0.3, 1));
  shadows(g); g.userData.pts = { r: [0, 0, 0] };
  return g;
}
// coral: a branching bush with round tips
export function plantCoral(m, h = 76, seed = 5) {
  const g = new THREE.Group(), r = rnd(seed);
  const branch = (p, ang, len, rad, depth) => {
    const q = [p[0] + Math.sin(ang) * len, p[1] + Math.cos(ang) * len, p[2] + (r() - 0.5) * 5];
    g.add(limb(p, q, rad, m.stem, rad * 0.78));
    if (depth === 0) { g.add(ball(q, rad * 1.75, m.tip)); return; }
    const n = depth > 1 ? 2 : 2 + (r() < 0.4 ? 1 : 0);
    for (let i = 0; i < n; i++) branch(q, ang + (i - (n - 1) / 2) * (0.62 + r() * 0.2) + (r() - 0.5) * 0.25, len * (0.66 + r() * 0.16), rad * 0.76, depth - 1);
  };
  branch([-3, 0, 0], -0.2, h * 0.32, 4.2, 3); branch([6, 0, 2], 0.5, h * 0.22, 3.2, 2); branch([-10, 0, -2], -0.75, h * 0.17, 2.8, 1);
  if (m.base) g.add(ball([0, 0.6, 0], 9, m.base, 1.5, 0.3, 1));
  shadows(g); g.userData.pts = { r: [0, 0, 0] };
  return g;
}

// ---- lamp: a pill on two rods, hanging in from the top; origin = its centre ------------------------------------------------------
// m: shell, glow, rod, dot
export function lamp(m) {
  const g = new THREE.Group();
  const sh = limb([-36, 0, 0], [36, 0, 0], 8.5, m.shell); sh.scale.x = 0.82; sh.scale.z = 1.3; g.add(sh);     // limb's local x is world -y after its rotation
  const gl = limb([-33, -3.4, 0], [33, -3.4, 0], 6.6, m.glow); gl.scale.x = 0.7; gl.scale.z = 1.25; g.add(gl);
  for (const x of [-24, 24]) { g.add(limb([x, 5, 0], [x, 40, 0], 1.1, m.rod)); g.add(ball([x, 6.4, 0], 2.6, m.rod, 1, 0.7, 1)); }
  g.add(ball([38, 1.6, 6.5], 1.7, m.dot));
  shadows(g, true, false);
  return g;
}

export function heart(m) {
  const s = new THREE.Shape(); s.moveTo(0, -6.4); s.bezierCurveTo(-9.5, 0, -8.4, 7.6, -3.8, 7.6); s.bezierCurveTo(-1.6, 7.6, 0, 6, 0, 4.2); s.bezierCurveTo(0, 6, 1.6, 7.6, 3.8, 7.6); s.bezierCurveTo(8.4, 7.6, 9.5, 0, 0, -6.4);
  const geo = new THREE.ExtrudeGeometry(s, { depth: 1.6, bevelEnabled: true, bevelThickness: 2.2, bevelSize: 1.7, bevelSegments: 8, curveSegments: 24 }); geo.translate(0, 0, -0.8);
  const g = new THREE.Group(), me = new THREE.Mesh(geo, m.heart); me.scale.setScalar(0.62); g.add(me);
  if (m.hi) g.add(ball([-2.6, 2.6, 2.4], 1.0, m.hi, 1.3, 0.8, 0.4));
  return shadows(g, false, false);
}
export function food(m) {
  const g = new THREE.Group();
  g.add(ball([0, 0, 0], 2.6, m.food, 1.15, 0.9, 1)); g.add(ball([1.8, 1.2, 1], 1.5, m.food2 || m.food)); g.add(ball([-1.6, 1.4, 0.6], 1.2, m.food2 || m.food));
  return shadows(g, false, false);
}

// ---- drawn sprites ------------------------------------------------------------------------------------------------------------------
export function bubbleCanvas({ rim = '255,255,255', tint = '190,235,255', fill = 0.16 } = {}) {
  const N = 144, c = document.createElement('canvas'); c.width = c.height = N; const x = c.getContext('2d'), R = N / 2 - 3;
  let g = x.createRadialGradient(N / 2, N / 2, R * 0.3, N / 2, N / 2, R);
  g.addColorStop(0, `rgba(${tint},${fill * 0.4})`); g.addColorStop(0.72, `rgba(${tint},${fill})`); g.addColorStop(0.93, `rgba(${rim},0.75)`); g.addColorStop(1, `rgba(${rim},0)`);
  x.fillStyle = g; x.beginPath(); x.arc(N / 2, N / 2, R, 0, 7); x.fill();
  x.save(); x.translate(N * 0.34, N * 0.3); x.rotate(-0.7); x.fillStyle = 'rgba(255,255,255,0.95)'; x.beginPath(); x.ellipse(0, 0, N * 0.13, N * 0.07, 0, 0, 7); x.fill(); x.restore();
  x.fillStyle = 'rgba(255,255,255,0.8)'; x.beginPath(); x.arc(N * 0.69, N * 0.7, N * 0.035, 0, 7); x.fill();
  x.strokeStyle = `rgba(${rim},0.5)`; x.lineWidth = 3; x.beginPath(); x.arc(N / 2, N / 2, R * 0.86, 0.5, 1.5); x.stroke();
  return c;
}
// the huge thing behind: a whale's silhouette, facing right, 1500 px long; `dots` adds a row of portholes (style A)
export function monsterCanvas({ color = '8,22,60', alpha = 0.8, belly = '40,70,130', dots = null } = {}) {
  const c = document.createElement('canvas'); c.width = 1560; c.height = 600; const x = c.getContext('2d');
  const path = () => { x.beginPath(); x.moveTo(1510, 300); x.bezierCurveTo(1470, 150, 1180, 76, 850, 92); x.bezierCurveTo(590, 106, 390, 176, 262, 222);
    x.bezierCurveTo(180, 190, 110, 110, 86, 60); x.bezierCurveTo(52, 60, 36, 110, 70, 170); x.bezierCurveTo(110, 222, 150, 246, 196, 262);
    x.bezierCurveTo(140, 300, 60, 340, 44, 430); x.bezierCurveTo(70, 452, 190, 410, 280, 318); x.bezierCurveTo(450, 410, 730, 486, 1030, 470); x.bezierCurveTo(1280, 452, 1480, 400, 1510, 300); x.closePath(); };
  x.filter = 'blur(13px)';
  const g = x.createLinearGradient(0, 80, 0, 500); g.addColorStop(0, `rgba(${color},${alpha})`); g.addColorStop(0.62, `rgba(${color},${alpha})`); g.addColorStop(1, `rgba(${belly},${alpha * 0.85})`);
  x.fillStyle = g; path(); x.fill();
  x.save(); x.translate(1010, 468); x.rotate(0.5); x.fillStyle = `rgba(${color},${alpha})`; x.beginPath(); x.ellipse(0, 26, 46, 104, 0, 0, 7); x.fill(); x.restore();
  x.filter = 'blur(3px)';
  if (dots) for (let i = 0; i < 26; i++) { x.fillStyle = `rgba(${dots},${0.16 + 0.2 * Math.sin(i * 0.5) ** 2})`; x.beginPath(); x.arc(500 + i * 34, 300 - 34 * Math.sin((i / 25) * Math.PI), 5, 0, 7); x.fill(); }
  return c;
}
export function irisTexture({ c1 = '#ffb020', c2 = '#e05a10', c3 = '#fff0a0', rim = '#3a1204', slit = true } = {}) {
  const N = 1024, c = document.createElement('canvas'); c.width = c.height = N; const x = c.getContext('2d'), r = rnd(77), h = N / 2;
  let g = x.createRadialGradient(h, h, h * 0.2, h, h, h); g.addColorStop(0, c3); g.addColorStop(0.45, c1); g.addColorStop(0.86, c2); g.addColorStop(1, rim);
  x.fillStyle = g; x.beginPath(); x.arc(h, h, h, 0, 7); x.fill();
  x.lineCap = 'round';
  for (let i = 0; i < 900; i++) {                               // fibres
    const a = r() * Math.PI * 2, r0 = h * (0.24 + r() * 0.2), r1 = h * (0.6 + r() * 0.38), w = (r() - 0.5) * 0.09, dark = r() < 0.45;
    x.strokeStyle = dark ? `rgba(60,20,0,${0.1 + r() * 0.22})` : `rgba(255,240,170,${0.1 + r() * 0.3})`; x.lineWidth = 1 + r() * 3.4;
    x.beginPath(); x.moveTo(h + Math.cos(a) * r0, h + Math.sin(a) * r0); x.quadraticCurveTo(h + Math.cos(a + w) * (r0 + r1) / 2, h + Math.sin(a + w) * (r0 + r1) / 2, h + Math.cos(a) * r1, h + Math.sin(a) * r1); x.stroke();
  }
  for (let i = 0; i < 46; i++) { const a = r() * Math.PI * 2, d = h * (0.5 + r() * 0.36); x.fillStyle = `rgba(70,24,0,${0.12 + r() * 0.2})`; x.beginPath(); x.ellipse(h + Math.cos(a) * d, h + Math.sin(a) * d, 5 + r() * 12, 3 + r() * 5, a, 0, 7); x.fill(); }
  g = x.createRadialGradient(h, h, h * 0.8, h, h, h); g.addColorStop(0, 'rgba(0,0,0,0)'); g.addColorStop(1, 'rgba(20,6,0,0.85)'); x.fillStyle = g; x.beginPath(); x.arc(h, h, h, 0, 7); x.fill();
  g = x.createRadialGradient(h, h, h * 0.2, h, h, h * 0.46); g.addColorStop(0, 'rgba(255,250,200,0.55)'); g.addColorStop(1, 'rgba(255,250,200,0)'); x.fillStyle = g; x.beginPath(); x.arc(h, h, h * 0.46, 0, 7); x.fill();
  x.fillStyle = '#040203'; x.shadowColor = '#040203'; x.shadowBlur = 14; x.beginPath(); if (slit) x.ellipse(h, h, h * 0.2, h * 0.5, 0, 0, 7); else x.arc(h, h, h * 0.36, 0, 7); x.fill(); x.shadowBlur = 0;
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace; t.anisotropy = 8; return t;
}
// glass, lit from the top: a soft cone for lamp_glow.png (full frame; the export crops it)
export function glowCanvas({ x0 = 1260, y0 = 62, color = '255,250,235', k = 1, bottom = 700 } = {}) {
  const c = document.createElement('canvas'); c.width = 1560; c.height = 780; const x = c.getContext('2d');
  x.filter = 'blur(26px)';
  const g = x.createLinearGradient(0, y0, 0, bottom); g.addColorStop(0, `rgba(${color},${0.42 * k})`); g.addColorStop(0.5, `rgba(${color},${0.16 * k})`); g.addColorStop(1, `rgba(${color},0)`);
  x.fillStyle = g; x.beginPath(); x.moveTo(x0 - 96, y0); x.lineTo(x0 + 96, y0); x.lineTo(x0 + 250, bottom); x.lineTo(x0 - 520, bottom); x.closePath(); x.fill();
  x.filter = 'blur(40px)';
  const h = x.createRadialGradient(x0, y0 + 20, 0, x0, y0 + 20, 260); h.addColorStop(0, `rgba(${color},${0.5 * k})`); h.addColorStop(1, `rgba(${color},0)`); x.fillStyle = h; x.fillRect(x0 - 300, y0 - 60, 600, 400);
  return c;
}
export { THREE };
