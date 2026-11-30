// Fluff widget, parts shared by both styles: the robot (built from the materials a style passes in), fluff tufts
// (sprites drawn on a canvas: cotton body, stray fibres, a tiny seed), the drifts on the ground, the suction stream.
// All numbers are world units = frame units; robot local origin = the ground under it, x forward (to the right).
import { THREE, limb, ball, rbox, shadows, rnd, GROUND, TILT } from './common.js';

const S = Math.sin(TILT), C = Math.cos(TILT);
export const wy = (fy, z) => (GROUND + z * S - fy) / C;        // world y that lands on frame y at depth z

// ---- layout shared by both stills ---------------------------------------------------------------------------------
export const ROBOT_X = 192, ROBOT_S = 1.15;                     // robot spans about 163..238 in frame x
export const MOUTH = [ROBOT_X + 36.6 * ROBOT_S, 5.4 * ROBOT_S, 0];
export const DRIFT_X0 = 250;
// tufts in the air: frame x, frame y, depth z, radius
export const AIR = [
  [150, 94, 16, 6.6], [338, 92, 18, 7.0], [446, 122, 14, 6.0], [58, 148, 18, 6.2],
  [232, 100, -6, 5.6], [118, 76, -24, 5.4], [287, 124, -20, 5.6], [372, 46, -30, 5.2], [402, 98, -26, 5.0], [344, 152, -12, 5.4], [262, 52, -34, 4.8],
  [30, 102, -120, 4.2], [204, 62, -150, 3.8], [300, 30, -200, 3.4], [424, 62, -170, 3.6], [474, 102, -110, 4.0], [142, 130, -100, 4.2], [366, 112, -140, 3.8], [498, 44, -210, 3.0], [88, 112, -190, 3.4],
];
export const driftProfile = (x) => {                            // height of the fluff lying on the ground at frame x
  if (x < DRIFT_X0) return 0;
  const k = Math.min(1, (x - DRIFT_X0) / 80), s = 0.25 + 0.75 * k * k * (3 - 2 * k);
  return 1.6 + s * (3.6 + 8.6 * Math.pow(0.5 + 0.5 * Math.sin(x * 0.062 + 0.2), 1.4) + 2.2 * Math.sin(x * 0.21 + 1.1));
};

// ---- a tuft of poplar fluff ---------------------------------------------------------------------------------------
export function tuftTexture(seed, { cotton = 0.6, fibres = 40, seedColor = '#8a6638', core = 0.6 } = {}) {
  const N = 256, c = document.createElement('canvas'); c.width = c.height = N;
  const x = c.getContext('2d'), r = rnd(seed * 7919 + 13), cx = N / 2, cy = N / 2;
  const blob = (px, py, R, a) => { const g = x.createRadialGradient(px, py, 0, px, py, R); g.addColorStop(0, `rgba(255,255,255,${a})`); g.addColorStop(0.45, `rgba(255,255,255,${a * 0.55})`); g.addColorStop(1, 'rgba(255,255,255,0)'); x.fillStyle = g; x.fillRect(px - R, py - R, R * 2, R * 2); };
  blob(cx, cy, N * 0.47, 0.22);
  const n = Math.round(6 + cotton * 8), lumps = [];
  for (let i = 0; i < n; i++) { const a = r() * Math.PI * 2, d = (0.25 + 0.75 * r()) * N * 0.2; lumps.push([cx + Math.cos(a) * d, cy + Math.sin(a) * d * 0.85, N * (0.12 + r() * 0.1)]); }
  x.lineCap = 'round';
  for (let i = 0; i < fibres; i++) {                      // fine hairs: a hazy fuzzy edge
    const [lx, ly] = lumps[i % n], a = Math.atan2(ly - cy, lx - cx) + (r() - 0.5) * 2.4, L = N * (0.16 + 0.2 * r()), b = (r() - 0.5) * 0.9;
    x.strokeStyle = `rgba(255,255,255,${0.22 + 0.4 * r()})`; x.lineWidth = i % 9 === 0 ? 2 : 1.1 + r() * 1.1;
    x.beginPath(); x.moveTo(lx, ly); x.quadraticCurveTo(lx + Math.cos(a + b) * L * 0.55, ly + Math.sin(a + b) * L * 0.55, lx + Math.cos(a) * L, ly + Math.sin(a) * L); x.stroke();
  }
  for (const [lx, ly, R] of lumps) blob(lx, ly, R, 0.4 + cotton * 0.5);
  blob(cx, cy, N * 0.22, core);
  // the seed: a tiny tan grain a little under the middle
  x.save(); x.translate(cx + (r() - 0.5) * 10, cy + N * 0.05); x.rotate((r() - 0.5) * 1.6);
  x.fillStyle = seedColor; x.beginPath(); x.ellipse(0, 0, N * 0.044, N * 0.026, 0, 0, 7); x.fill();
  x.fillStyle = 'rgba(255,240,210,0.55)'; x.beginPath(); x.ellipse(-2, -2, N * 0.016, N * 0.008, 0, 0, 7); x.fill();
  x.restore();
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace; t.anisotropy = 4;
  return t;
}
export function tuftSet(opts, n = 5) {
  return Array.from({ length: n }, (_, i) => new THREE.SpriteMaterial({ map: tuftTexture(i + 1, opts), transparent: true, depthWrite: false, fog: false, toneMapped: false }));
}
export function tuft(mats, i, pos, radius, { opacity = 1, tint = 0xffffff, rot = null } = {}) {
  const m = mats[i % mats.length].clone(); m.opacity = opacity; m.color.set(tint); m.rotation = rot == null ? i * 2.4 : rot;
  const s = new THREE.Sprite(m); s.position.set(...pos); s.scale.set(radius * 3.3, radius * 3.3, 1);   // the texture has soft margins
  return s;
}

// ---- drifts ---------------------------------------------------------------------------------------------------------
export function drift({ mat, mats, seedMat, x0 = DRIFT_X0, x1 = 548, seed = 4, fuzz = 0.45, tint = 0xffffff }) {
  const g = new THREE.Group(), r = rnd(seed), geo = new THREE.SphereGeometry(1, 20, 14);
  let k = 0;
  for (let fx = x0; fx < x1; fx += 3.1) for (let z = -22; z <= 15; z += 4.6) {
    const zz = z + (r() - 0.5) * 3, xx = fx + (r() - 0.5) * 3;
    const zf = 1 - 0.6 * Math.pow((zz + 5) / 21, 2);
    const h = driftProfile(xx) * zf * (0.72 + 0.5 * r());
    if (h < 2.4) { if (h > 1.2 && r() < 0.5) g.add(tuft(mats, k++, [xx, 1.6, zz], 2.2 + r() * 1.4, { opacity: 0.9, tint })); continue; }
    const rr = Math.min(8, Math.max(3.6, h * 0.66)) * (0.85 + 0.4 * r());
    const m = new THREE.Mesh(geo, mat); m.position.set(xx, h - rr * 0.9, zz); m.scale.set(rr * 1.3, rr * 0.9, rr * 1.15); m.castShadow = true; m.receiveShadow = true; g.add(m);
    if (r() < fuzz) g.add(tuft(mats, k++, [xx + (r() - 0.5) * 3, h + 0.4 + r() * 1.4, zz + rr * 0.5], 2.4 + r() * 1.8, { opacity: 0.9, tint }));
    if (r() < 0.1) g.add(tuft(mats, k++, [xx, h * (0.25 + 0.5 * r()), zz + rr * 1.25], 2.0 + r() * 1.4, { opacity: 0.4, tint }));
    if (seedMat && r() < 0.16) { const a = r() * 1.2 - 0.6, sd = new THREE.Mesh(geo, seedMat); sd.position.set(xx + Math.sin(a) * rr * 0.8, h - rr * 0.9 + Math.cos(a) * rr * 0.62, zz + rr * 0.86); sd.scale.set(0.62, 0.36, 0.34); sd.rotation.z = r() * 3; g.add(sd); }
  }
  for (let fx = x0 + 4; fx < x1; fx += 4.2) { const h = driftProfile(fx); if (h > 3) g.add(tuft(mats, k++, [fx + (r() - 0.5) * 3, 1.2 + r() * 1.6, 15 + r() * 5], 2.0 + r() * 1.5, { opacity: 0.85, tint })); }   // fuzzy foot
  // loose edge towards the robot and a few wisps left behind on the clean side
  for (const [fx, y, z, rad] of [[246, 2.2, 6, 3.2], [249, 2.6, -9, 3.4], [243, 1.8, 14, 2.6], [150, 1.8, 10, 2.4], [96, 1.6, -12, 2.2], [36, 1.8, 6, 2.6]]) g.add(tuft(mats, k++, [fx, y, z], rad, { opacity: 0.9 }));
  return g;
}

// ---- the stream into the nozzle -------------------------------------------------------------------------------------
export function stream({ mats, lineMat, from = [306, 17, 3], to = MOUTH, n = 7 }) {
  const g = new THREE.Group(), A = new THREE.Vector3(...from), B = new THREE.Vector3(...to);
  const at = (t, ph = 0, amp = 1) => {
    const p = A.clone().lerp(B, t), w = (1 - t) * (1 - t) * 7 * amp + 0.6, a = t * Math.PI * 2 * 1.35 + ph;
    p.y += Math.sin(a) * w * 0.75 + Math.sin(Math.pow(t, 0.8) * Math.PI) * 23; p.z += Math.cos(a) * w * 0.9; return p;
  };
  for (const [ph, amp, op] of [[0, 1, 0.5], [2.1, 1.25, 0.34], [4.2, 0.8, 0.26]]) {
    const pts = []; for (let i = 0; i <= 40; i++) pts.push(at(0.04 + i / 40 * 0.94, ph, amp));
    const m = lineMat.clone(); m.opacity = op;
    g.add(new THREE.Mesh(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts), 80, 0.34, 6), m));
  }
  for (let i = 0; i < n; i++) {
    const t = 0.03 + (i / (n - 1)) * 0.9, p = at(t, (i % 3) * 2.1, [1, 1.25, 0.8][i % 3]);
    g.add(tuft(mats, i + 2, [p.x, p.y, p.z + 1], 6.0 * (1 - t * 0.55), { opacity: 1 }));
  }
  return g;
}

// ---- heaps and the big puff: lumps with their own shading, a fuzzy halo behind, seed specks -----------------------------
// mat: [light, mid, shade] materials; kind 'a' = one round peak, 'b' = a peak with a shoulder, 'ball' = the puff.
export function heap({ mat, mats, seedMat, kind = 'a', seed = 1, tint = 0xffffff, w = 100, h = 60 }) {
  const g = new THREE.Group(), r = rnd(seed * 131 + 7), geo = new THREE.SphereGeometry(1, 28, 20), ball3 = kind === 'ball', R = 26;
  const H = (x) => { const u = x / (w / 2); if (Math.abs(u) >= 1) return 0;
    if (kind === 'b') { const v = (x + 9) / (w / 2 - 9), q = (x - 24) / 24; return h * Math.max(Math.abs(v) < 1 ? Math.pow(1 - v * v, 0.8) : 0, Math.abs(q) < 1 ? 0.62 * Math.pow(1 - q * q, 0.7) : 0) * Math.pow(1 - u * u, 0.25); }
    return h * Math.pow(1 - u * u, 0.72); };
  let k = 0;
  const lump = (x, y, z, rr, lightness) => {
    const m = new THREE.Mesh(geo, mat[lightness > 0.62 ? 0 : lightness > 0.3 ? 1 : 2]); m.position.set(x, y, z); m.scale.set(rr * (1.05 + 0.3 * r()), rr * (0.82 + 0.2 * r()), rr); m.rotation.z = (r() - 0.5) * 0.8; m.castShadow = true; m.receiveShadow = true; g.add(m);
    if (seedMat && r() < 0.2) { const a = r() * 1.6 - 0.8, b = r() * 1.2 - 0.6, sd = new THREE.Mesh(geo, seedMat); sd.position.set(x + Math.sin(a) * rr * 0.62, y + Math.sin(b) * rr * 0.55, z + rr * Math.cos(a) * Math.cos(b) * 0.98); sd.scale.set(0.95, 0.5, 0.4); sd.rotation.z = r() * 3; g.add(sd); }
    if (r() < 0.3) g.add(tuft(mats, k++, [x + (r() - 0.5) * rr, y + rr * 0.5, z + rr * 1.15], 2.0 + r() * 1.6, { opacity: 0.4, tint }));
  };
  if (ball3) {
    for (let i = 0; i < 70; i++) { const a = r() * Math.PI * 2, c = r() * 2 - 1, s = Math.sqrt(1 - c * c), d = R * (0.45 + 0.4 * r()), rr = 6 + r() * 4.5; lump(Math.cos(a) * s * d, c * d, Math.sin(a) * s * d * 0.8, rr, 0.5 + c * 0.4 + r() * 0.3); }
    const core = new THREE.Mesh(geo, mat[1]); core.scale.setScalar(R * 0.7); g.add(core);
    for (let i = 0; i < 34; i++) { const a = r() * Math.PI * 2, d = Math.sqrt(r()) * R * 0.85; g.add(tuft(mats, k++, [Math.cos(a) * d, Math.sin(a) * d, R], 3.4 + r() * 3, { opacity: 0.2 + r() * 0.16, tint })); }
    for (let i = 0; i < 44; i++) { const a = i / 44 * Math.PI * 2 + r() * 0.1, d = R * (0.9 + 0.12 * r()); g.add(tuft(mats, k++, [Math.cos(a) * d, Math.sin(a) * d, -R], 4.2 + r() * 2.6, { opacity: 0.9, tint })); }
  } else {
    for (let x = -w / 2 + 5; x <= w / 2 - 5; x += 5.6) {
      const top = H(x); if (top < 5) continue;
      for (let y = 0; y < top; y += 6.4) {
        const rr = Math.min(11, 6.2 + r() * 4.2 + (top - y) * 0.03), yy = Math.min(top - rr * 0.82, y + r() * 4), xx = x + (r() - 0.5) * 4;
        if (yy < -2) continue;
        const front = r();                                   // some lumps bulge towards the viewer: they shade their neighbours
        lump(xx, yy, -8 + front * 16 * (0.4 + 0.6 * (1 - Math.abs(x) / (w / 2))), rr, (yy + rr) / top * 0.75 + r() * 0.35);
      }
    }
    for (let x = -w / 2 + 2; x <= w / 2 - 2; x += 3.4) { const top = H(x); g.add(tuft(mats, k++, [x + (r() - 0.5) * 2, top + 0.6 + r() * 1.6, -15], 3.6 + r() * 2.4, { opacity: 0.9, tint })); }
    for (const sx of [-1, 1]) for (let y = 2; y < 26; y += 5) g.add(tuft(mats, k++, [sx * (w / 2 - 3 - y * 0.25), y, -15], 3.6 + r() * 1.6, { opacity: 0.85, tint }));
    for (let i = 0; i < 70; i++) { const x = (r() * 2 - 1) * (w / 2 - 6), y = r() * (H(x) - 3); if (y > 0) g.add(tuft(mats, k++, [x, y, 16], 3.4 + r() * 3, { opacity: 0.2 + r() * 0.16, tint })); }   // a veil of loose fibres over the creases
  }
  return g;
}

export function cottonBump() {                  // soft mottling: lumps of cotton instead of smooth eggs
  const c = document.createElement('canvas'); c.width = c.height = 256; const x = c.getContext('2d'), r = rnd(31);
  x.fillStyle = '#808080'; x.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 700; i++) { const v = r() < 0.5 ? 255 : 0, R = 5 + r() * 16, px = r() * 256, py = r() * 256; for (const [ox, oy] of [[0, 0], [256, 0], [0, 256], [-256, 0], [0, -256]]) { const g = x.createRadialGradient(px + ox, py + oy, 0, px + ox, py + oy, R); g.addColorStop(0, `rgba(${v},${v},${v},0.22)`); g.addColorStop(1, `rgba(${v},${v},${v},0)`); x.fillStyle = g; x.fillRect(px + ox - R, py + oy - R, R * 2, R * 2); } }
  const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(3, 2); return t;
}

// ---- the robot --------------------------------------------------------------------------------------------------------
// M: body, trim, tire, hub, glass, visor, eye, hose, ring, accent, dark, fluff, tip; optional cheek, eyeHi.  66 x 46 before scaling.
export const WHEEL_X = [-17, 6], WHEEL_Z = 10.6, WHEEL_R = 6.4, TANK = [-12, 31.2], NOZZLE = [37.5, 4.6];   // robot-local points the export needs
export function wheel(M, marks = true) {            // axis along z, centre at the origin
  const g = new THREE.Group();
  g.add(new THREE.Mesh(new THREE.TorusGeometry(4.1, 2.3, 18, 44), M.tire));
  const hub = new THREE.Mesh(new THREE.CylinderGeometry(3.3, 3.3, 4.4, 32), M.hub); hub.rotation.x = Math.PI / 2; g.add(hub);
  for (const sz of [1, -1]) g.add(ball([0, 0, sz * 2.2], 1.25, M.trim, 1, 1, 0.6));
  if (marks) for (let i = 0; i < 3; i++) { const a = i / 3 * Math.PI * 2 + 0.5; g.add(ball([Math.cos(a) * 2.1, Math.sin(a) * 2.1, 2.2], 0.78, M.mark || M.dark, 1, 1, 0.4)); }
  return g;
}
export function robot(M) {
  const g = new THREE.Group();
  const body = limb([-13, 18.5, 0], [3, 18.5, 0], 12.5, M.body); body.scale.z = 0.92; g.add(body);
  { const s = new THREE.Group(); const t = new THREE.Mesh(new THREE.TorusGeometry(12.56, 0.42, 10, 72), M.trim); t.rotation.y = Math.PI / 2; s.add(t); s.scale.z = 0.92; s.position.set(-5.5, 18.5, 0); g.add(s); }
  const skirt = rbox(35, 6.4, 20.4, 3.0, M.trim); skirt.position.set(-5.5, 8.6, 0); g.add(skirt);
  g.userData.wheels = [];
  for (const wx of [WHEEL_X[0], WHEEL_X[1]]) for (const wz of [WHEEL_Z, -WHEEL_Z]) {
    const w = wheel(M, wz > 0); w.position.set(wx, WHEEL_R, wz); g.add(w);
    if (wz > 0) g.userData.wheels.push(w);            // the near pair is exported as a separate sprite
  }
  // tank: a clear dome on the back; the fluff inside is a separate group, built full and scaled in height from its bottom
  const TX = TANK[0], TY = TANK[1] - 0.6;
  const collar = new THREE.Mesh(new THREE.CylinderGeometry(9.9, 10.5, 2.8, 56), M.trim); collar.position.set(TX, TY - 0.6, 0); g.add(collar);
  { const r = rnd(9), f = new THREE.Group(), Rin = (y) => (y < 5.2 ? 8.3 : Math.sqrt(Math.max(0, 8.3 * 8.3 - (y - 5.2) * (y - 5.2))));
    for (let i = 0; i < 90; i++) { const br = 2.3 + r() * 1.2, y = br * 0.6 + r() * (13.4 - br), lim = Rin(y + br * 0.5) - br * 0.8; if (lim < 0.3) continue; const a = r() * Math.PI * 2, d = Math.sqrt(r()) * lim; f.add(ball([Math.cos(a) * d, y, Math.sin(a) * d], br, M.fluff)); }
    f.add(ball([0, 0.9, 0], 8.2, M.fluff, 1, 0.3, 1));
    f.position.set(TX, TY + 0.6, 0); g.add(f); g.userData.fill = f; }
  { const prof = [[9.2, 0], [9.2, 5.2]]; for (let i = 1; i <= 14; i++) { const a = i / 14 * Math.PI / 2; prof.push([9.2 * Math.cos(a), 5.2 + 9.2 * Math.sin(a)]); }
    const dome = new THREE.Mesh(new THREE.LatheGeometry(prof.map(([a, b]) => new THREE.Vector2(a, b)), 64), M.glass); dome.position.set(TX, TY + 0.6, 0); dome.renderOrder = 5; g.add(dome);
    g.userData.dome = dome;
    const cap = new THREE.Mesh(new THREE.CylinderGeometry(2.3, 2.9, 1.5, 28), M.trim); cap.position.set(TX, TY + 15.2, 0); g.add(cap); }
  // face: a goggle turned a little towards the viewer, two eyes on it
  const Cc = new THREE.Vector3(3, 18.9, 0), dir = new THREE.Vector3(0.62, 0.24, 0.75).normalize(), vr = 8.4;
  const V = Cc.clone().addScaledVector(dir, 5.5);
  g.add(ball([V.x, V.y, V.z], vr, M.visor));
  const on = (d, k = 1) => { const n = new THREE.Vector3(...d).normalize(); return [V.x + n.x * vr * k, V.y + n.y * vr * k, V.z + n.z * vr * k]; };
  for (const d of [[0.66, 0.2, 0.72], [-0.04, 0.2, 0.98]]) {
    g.add(ball(on(d, 0.97), 2.1, M.eye, 0.8, 1.3, 0.8));
    if (M.eyeHi) g.add(ball(on([d[0] - 0.06, d[1] + 0.13, d[2] + 0.1], 1.12), 0.55, M.eyeHi));
  }
  if (M.cheek) g.add(ball(on([0.36, -0.4, 0.84], 0.95), 2.0, M.cheek, 1, 0.7, 0.55));
  // hose: a trunk from the chin, forward and down, with a flared nozzle
  g.add(ball([12, 13.6, 0], 4.5, M.trim));
  const curve = new THREE.CatmullRomCurve3([[11.5, 13.6, 0], [18, 19.6, 0], [25, 21.2, 0], [30.2, 18, 0], [32, 11.5, 0]].map((p) => new THREE.Vector3(...p)));
  g.add(new THREE.Mesh(new THREE.TubeGeometry(curve, 48, 2.75, 20), M.hose));
  for (let t = 0.16; t < 0.97; t += 0.075) { const ring = new THREE.Mesh(new THREE.TorusGeometry(2.95, 0.55, 10, 28), M.ring); ring.position.copy(curve.getPointAt(t)); ring.quaternion.setFromUnitVectors(new THREE.Vector3(0, 0, 1), curve.getTangentAt(t)); g.add(ring); }
  { const d = new THREE.Vector3(0.62, -0.78, 0).normalize(), n = new THREE.Group();
    const noz = new THREE.Mesh(new THREE.LatheGeometry([[2.9, -0.6], [3.5, 1.2], [6.5, 7.2], [7.1, 8.2], [7.1, 8.9], [6.3, 8.9]].map(([a, b]) => new THREE.Vector2(a, b)), 56), M.accent); n.add(noz);
    const hole = new THREE.Mesh(new THREE.CircleGeometry(6.3, 40), M.dark); hole.rotation.x = Math.PI / 2; hole.position.y = 8.3; n.add(hole);
    const neck = new THREE.Mesh(new THREE.CylinderGeometry(3.3, 3.3, 1.6, 28), M.trim); neck.position.y = -0.4; n.add(neck);
    n.position.set(32, 11.5, 0); n.quaternion.setFromUnitVectors(new THREE.Vector3(0, 1, 0), d); g.add(n); }
  // vent: a little dot grille on the near side
  for (let i = 0; i < 4; i++) for (let j = 0; j < 3; j++) { const y = 15.4 + j * 2.5, z = 0.92 * Math.sqrt(12.5 * 12.5 - (y - 18.5) * (y - 18.5)); g.add(ball([-20 + i * 2.5, y, z], 0.72, M.dark, 1, 1, 0.4)); }
  // antenna
  g.add(limb([2.5, 30, -3.5], [5.2, 39.4, -3.5], 0.5, M.trim)); g.add(ball([5.2, 39.4, -3.5], 1.5, M.tip));
  shadows(g);
  g.userData.dome.castShadow = false;
  g.scale.setScalar(ROBOT_S);
  return g;
}
