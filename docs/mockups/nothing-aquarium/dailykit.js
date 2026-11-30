// The eight things that arrive day by day (see ../aquarium-daily-contract.md): glossy toys. Every builder returns a group
// whose userData.pts has `b` (the point that stands on the sand) or `c` (the middle of the body, for a floater).
import { THREE, limb, ball, rbox, shadows, rnd } from './common.js';

const glint = (g, p, sx, sy, hi, rot = 0.5) => { const s = ball(p, 1, hi, sx, sy, 0.25); s.rotation.z = rot; g.add(s); return s; };
function eye(g, [x, y, z], r, m, look = 0.2) {
  g.add(ball([x, y, z], r, m.eyeW)); g.add(ball([x + r * look, y - r * 0.02, z + r * 0.6], r * 0.58, m.pupil));
  g.add(ball([x + r * (look - 0.2), y + r * 0.3, z + r * 1.08], r * 0.22, m.hi));
}
const cyl = (r0, r1, h, mat, seg = 40) => new THREE.Mesh(new THREE.CylinderGeometry(r1, r0, h, seg), mat);
const done = (g, pts) => { shadows(g); g.userData.pts = pts; return g; };

// 1. starfish: five fat arms, leaning back on the sand, a face
export function starfish(m) {
  const g = new THREE.Group(), s = new THREE.Group(), R = 11.5;
  for (let i = 0; i < 5; i++) {
    const a = Math.PI / 2 + i * Math.PI * 2 / 5, cx = Math.cos(a), sy = Math.sin(a);
    s.add(limb([0, 0, 0], [cx * R, sy * R, 0], 5.2, m.body, 1.9));
    for (const [t, rr] of [[0.5, 1.0], [0.74, 0.8], [0.93, 0.6]]) s.add(ball([cx * R * t, sy * R * t, 4.6 * (1 - t * 0.62) + 0.4], rr, m.dot, 1, 1, 0.6));
  }
  s.add(ball([0, 0, 0], 6.4, m.body));
  s.scale.z = 0.62;
  const f = new THREE.Group();
  eye(f, [-2.5, 1.2, 3.6], 2.0, m, 0.1); eye(f, [2.5, 1.2, 3.6], 2.0, m, 0.1);
  f.add(ball([0, -2.2, 3.9], 1, m.pupil, 1.5, 0.9, 0.5));
  glint(f, [-5.2, 6.6, 1.9], 2.2, 0.9, m.hi, 0.9);
  const t = new THREE.Group(); t.add(s, f); t.rotation.x = -0.3; t.rotation.z = 0.12; t.position.y = 10.6; g.add(t);
  return done(g, { b: [0, 0, 0] });
}

// 2. jellyfish: a glassy dome with a glowing core, a frilled rim, wavy tentacles
export function jellyfish(m) {
  const g = new THREE.Group(), R = 12.5, cap = Math.PI * 0.56;
  const dome = new THREE.Mesh(new THREE.SphereGeometry(R, 48, 28, 0, Math.PI * 2, 0, cap), m.dome); dome.scale.y = 0.95; g.add(dome);
  g.add(ball([0, 1.5, 0], 6.2, m.core, 1.1, 0.85, 1));
  const rr = R * Math.sin(cap), ry = R * Math.cos(cap) * 0.95;
  for (let i = 0; i < 12; i++) { const a = i / 12 * Math.PI * 2; g.add(ball([Math.cos(a) * rr, ry, Math.sin(a) * rr], 2.5, m.rim, 1, 0.8, 1)); }
  const r = rnd(9);
  for (const [x, z, len, ph] of [[-8.5, 1, 17, 0], [-4.4, 4, 22, 1.3], [0, 5, 19, 2.4], [4.4, 4, 23, 3.7], [8.5, 1, 16, 5]]) {
    let prev = [x, ry - 1, z]; const n = 9;
    for (let i = 1; i <= n; i++) { const t = i / n, p = [x + Math.sin(t * 5 + ph) * 2.1 * t, ry - 1 - t * len, z]; g.add(limb(prev, p, 1.35 * (1 - t * 0.6), m.arm, 1.35 * (1 - (t + 1 / n) * 0.6) + 0.1)); prev = p; }
    g.add(ball(prev, 1.2, m.rim));
  }
  eye(g, [-4.2, 3.2, R * 0.82], 2.0, m, 0.1); eye(g, [4.2, 3.2, R * 0.82], 2.0, m, 0.1);
  glint(g, [-5.6, 8.2, R * 0.6], 2.8, 1.1, m.hi, 0.6); glint(g, [-1.2, 10, R * 0.42], 0.8, 0.8, m.hi, 0);
  shadows(g, false, false); g.userData.pts = { c: [0, 0, 0] };
  return g;
}

// 3. crab: a wide shell, eyes on stalks, two raised claws, six legs
export function crab(m) {
  const g = new THREE.Group(), s = new THREE.Group();
  s.add(ball([0, 8, 0], 1, m.body, 11.5, 7.2, 7.5)); s.add(ball([0, 6.4, 1.4], 1, m.belly, 9.6, 5.2, 7));
  for (const k of [-1, 1]) {
    for (const [x0, z, sp] of [[8, 4, 15.5], [9, 0.5, 17.5], [8, -3, 16]]) { s.add(limb([k * x0, 6, z], [k * (sp - 2.5), 7.6, z], 1.5, m.body, 1.3)); s.add(limb([k * (sp - 2.5), 7.6, z], [k * sp, 0.9, z + 0.6], 1.3, m.body, 0.7)); }
    s.add(limb([k * 8.5, 10.5, 3], [k * 14.5, 14.5, 4], 1.9, m.body, 1.7));
    s.add(ball([k * 16.2, 17.2, 4.4], 1, m.claw, 4.6, 4.1, 3.2));
    s.add(limb([k * 15.4, 19.5, 4.4], [k * 12.6, 23.6, 4.4], 1.9, m.claw, 0.8)); s.add(limb([k * 18.2, 19.8, 4.4], [k * 18.4, 24.2, 4.4], 1.7, m.claw, 0.7));
    s.add(limb([k * 3.6, 13, 3.4], [k * 4.4, 18, 3.8], 0.9, m.body)); eye(s, [k * 4.4, 19, 3.8], 2.7, m, k * 0.12);
  }
  s.add(ball([0, 6.4, 7.6], 1, m.pupil, 2.2, 0.8, 0.5));
  glint(s, [-4.6, 12.2, 5.4], 2.8, 1.0, m.hi, 0.25); glint(s, [-14.8, 18.6, 7.2], 1.2, 0.7, m.hi, 0.6); glint(s, [17.6, 18.6, 7.2], 1.2, 0.7, m.hi, 0.6);
  s.scale.setScalar(0.76); g.add(s);
  return done(g, { b: [0, 0, 0] });
}

// 4. castle: a toy keep with three towers, cone roofs, a gate and a flag
export function castle(m) {
  const g = new THREE.Group();
  const keep = rbox(25, 25, 15, 1.6, m.wall); keep.position.y = 12.5; g.add(keep);
  for (let i = 0; i < 4; i++) { const c = rbox(4.2, 4.6, 15, 1, m.wall); c.position.set(-9.9 + i * 6.6, 26.6, 0); g.add(c); }
  const gate = rbox(9, 14, 2, 4.2, m.dark); gate.position.set(0, 5.6, 7.3); g.add(gate);
  const gr = new THREE.Mesh(new THREE.TorusGeometry(5.1, 0.9, 10, 40, Math.PI), m.trim); gr.position.set(0, 8.2, 8); g.add(gr);
  for (const [x, z, r, h, rf] of [[-17.5, 1, 6.6, 34, m.roof], [17.5, 1, 6.6, 29, m.roof], [1, -6, 6.2, 46, m.roof2]]) {
    const t = cyl(r, r * 0.94, h, m.wall); t.position.set(x, h / 2, z); g.add(t);
    const ring = new THREE.Mesh(new THREE.TorusGeometry(r + 0.5, 1.1, 10, 44), m.trim); ring.rotation.x = Math.PI / 2; ring.position.set(x, h - 0.6, z); g.add(ring);
    const c = new THREE.Mesh(new THREE.ConeGeometry(r + 2, 12.5, 44), rf); c.position.set(x, h + 6.4, z); g.add(c);
    g.add(ball([x, h + 12.8, z], 1.3, m.trim));
    const w = rbox(3.2, 5.6, 1.6, 1.5, m.dark); w.position.set(x, h - 9, z + r - 0.3); g.add(w);
    glint(g, [x - r * 0.45, h - 4, z + r * 0.86], 0.8, 3.2, m.hi, 0);
  }
  g.add(limb([1, 59, -6], [1, 68, -6], 0.55, m.trim));
  const flag = new THREE.Mesh(new THREE.ConeGeometry(2.6, 7, 3), m.flag); flag.rotation.z = -Math.PI / 2; flag.scale.z = 0.3; flag.position.set(4.8, 65.6, -6); g.add(flag);
  return done(g, { b: [0, 0, 0] });
}

// 5. seahorse: head with a snout, a round belly, a curled tail, a fin on the back; faces right
export function seahorse(m) {
  const g = new THREE.Group(), s = new THREE.Group();
  const spine = [[1.2, 15, 4.5], [-0.8, 10.4, 3.7], [0.4, 5, 5.0], [0.8, 0, 5.4], [-0.2, -5, 4.5], [-1.6, -9.6, 3.4]];
  const cx = 1.6, cy = -14.2;
  for (let i = 0; i <= 16; i++) { const t = i / 16, an = Math.PI * 0.9 + t * Math.PI * 2.5, rr = 4.6 * (1 - t * 0.78); spine.push([cx + Math.cos(an) * rr, cy + Math.sin(an) * rr * 1.05, 3.0 * (1 - t * 0.68)]); }
  for (let i = 1; i < spine.length; i++) s.add(limb([spine[i - 1][0], spine[i - 1][1], 0], [spine[i][0], spine[i][1], 0], spine[i - 1][2], m.body, spine[i][2]));
  s.add(ball([2.8, 2.2, 1.2], 1, m.belly, 3.9, 6.6, 4.4));
  for (const y of [5.4, 2.6, -0.2, -3]) s.add(ball([4.9 - Math.abs(y - 1.4) * 0.22, y, 2.6], 1, m.fin, 1.6, 0.5, 3.2));
  s.add(limb([4, 14.4, 0], [10.8, 12, 0], 2.3, m.body, 1.7)); s.add(ball([11.4, 11.8, 0], 2.0, m.fin, 0.7, 1, 1));
  for (const [x, y, r] of [[-1.6, 19.6, 1.6], [0.8, 20.4, 1.8], [3, 19.6, 1.4]]) s.add(ball([x, y, 0], r, m.fin));
  const fin = ball([-5.8, 1.6, 0], 1, m.fin, 3.4, 5.4, 0.8); fin.rotation.z = 0.25; s.add(fin);
  eye(s, [2.8, 15.8, 3.2], 2.5, m, 0.25);
  glint(s, [-1.6, 6, 5.4], 0.8, 2.6, m.hi, 0.1); glint(s, [-0.6, 17.6, 4.2], 1.3, 0.6, m.hi, 0.5);
  s.scale.z = 0.85; g.add(s);
  shadows(g, true, true); g.userData.pts = { c: [1, 0, 0] };
  return g;
}

// 6. shell: an open scallop with a glowing pearl
export function shell(m) {
  const g = new THREE.Group();
  g.add(ball([0, 3.6, 1], 1, m.shell, 14.5, 4.2, 9.5)); g.add(ball([0, 5.2, 1.8], 1, m.inner, 12.6, 3, 8.2));
  const up = new THREE.Group();
  up.add(ball([0, 12, 0], 1, m.shell, 14.5, 12.5, 3.2)); up.add(ball([0, 12, 1.5], 1, m.inner, 12.8, 10.9, 2.4));
  for (let i = 0; i < 7; i++) { const a = Math.PI * (0.12 + 0.76 * i / 6), q = [Math.cos(a) * 13, 12 + Math.sin(a) * 11.2 - 1.5, 2.3]; up.add(limb([0, 1.5, 3.4], q, 0.7, m.ridge, 0.9)); up.add(ball([q[0] * 1.06, q[1] + 0.6, 0.4], 2.3, m.shell, 1, 1, 0.9)); }
  up.rotation.x = -0.42; up.position.set(0, 3, -6.5); g.add(up);
  g.add(limb([-6, 2.6, -7], [6, 2.6, -7], 2.4, m.shell));
  g.add(ball([0, 9.4, 2.4], 4.5, m.pearl)); glint(g, [-1.5, 11, 6.4], 1.3, 0.8, m.hi, 0.5); g.add(ball([1.6, 8.2, 6.6], 0.45, m.hi));
  glint(g, [-8.6, 5.2, 9], 2.6, 0.7, m.hi, 0.05);
  return done(g, { b: [0, 0, 0] });
}

// 7. diver's helmet: a ball on a collar, a big front window, side windows, bolts, a valve
export function helmet(m) {
  const g = new THREE.Group();
  const col = cyl(17.5, 14.5, 6.5, m.metal2); col.position.y = 3.25; g.add(col);
  const cr = new THREE.Mesh(new THREE.TorusGeometry(17.3, 1.3, 12, 56), m.trim); cr.rotation.x = Math.PI / 2; cr.position.y = 1.2; g.add(cr);
  for (let i = 0; i < 10; i++) { const a = i / 10 * Math.PI * 2 + 0.3; g.add(ball([Math.cos(a) * 16, 4.6, Math.sin(a) * 16], 1.25, m.trim)); }
  g.add(ball([0, 18.5, 0], 13.6, m.metal));
  const win = (x, y, z, ry, r, rx = 0) => { const w = new THREE.Group();
    const t = new THREE.Mesh(new THREE.TorusGeometry(r, r * 0.26, 14, 48), m.trim); w.add(t);
    w.add(ball([0, 0, -r * 0.2], r, m.glass, 1, 1, 0.42));
    const b = new THREE.Mesh(new THREE.TorusGeometry(r * 1.32, r * 0.16, 10, 48), m.metal2); b.position.z = -r * 0.24; w.add(b);
    w.position.set(x, y, z); w.rotation.y = ry; w.rotation.x = rx; g.add(w); return w; };
  const f = win(2.8, 18.2, 12.6, 0.2, 6.3, -0.05);
  for (const dx of [-2.6, 0, 2.6]) { const bar = limb([dx, -5.8, 2.2], [dx, 5.8, 2.2], 0.5, m.trim); f.add(bar); }
  glint(f, [-2.6, 2.8, 2.9], 1.7, 0.8, m.hi, 0.6);
  win(-11.6, 19.6, 6.4, -1.05, 3.4); win(12.9, 18.6, 3.2, 1.25, 3.2);
  const top = cyl(4.2, 3.4, 3.4, m.metal2); top.position.y = 32.6; g.add(top); g.add(ball([0, 35, 0], 2.7, m.trim));
  g.add(limb([-9.5, 27.5, -2], [-14.5, 31.5, -2], 1.7, m.metal2)); g.add(ball([-15, 32, -2], 2.3, m.trim));
  glint(g, [-6.2, 27.4, 9.4], 3.0, 1.1, m.hi, 0.55); g.add(ball([-1.4, 29.6, 8.2], 0.6, m.hi));
  return done(g, { b: [0, 0, 0] });
}

// 8. submarine: a fat capsule with a tower, a periscope, three portholes, a propeller; faces right
export function submarine(m) {
  const g = new THREE.Group();
  const hull = limb([-17, 0, 0], [16, 0, 0], 10.2, m.body, 9.4); hull.scale.x = 0.9; g.add(hull);      // limb's local x is world -y
  g.add(ball([2, -3.2, 0], 1, m.belly, 23, 6.2, 9.7));
  const tw = rbox(13, 11, 9, 3.4, m.accent); tw.position.set(1.5, 11.4, 0); g.add(tw);
  const tr = rbox(15, 2.6, 10.4, 1.2, m.trim); tr.position.set(1.5, 16.4, 0); g.add(tr);
  g.add(limb([4, 16, 0], [4, 23, 0], 1.15, m.trim)); g.add(limb([4, 23, 0], [8.4, 23, 0], 1.15, m.trim)); g.add(ball([9.2, 23, 0], 1.7, m.glass));
  for (const x of [-11, 1.5, 14]) {
    const z = 8.9 - Math.abs(x - 1.5) * 0.045;
    const t = new THREE.Mesh(new THREE.TorusGeometry(3.7, 1.15, 12, 40), m.trim); t.position.set(x, 1.2, z); g.add(t);
    g.add(ball([x, 1.2, z - 0.6], 3.5, m.glass, 1, 1, 0.5)); g.add(ball([x - 1.1, 2.4, z + 1.3], 0.7, m.hi, 1.4, 0.8, 0.3));
  }
  for (const k of [-1, 1]) { const f = ball([-23, k * 8, 0], 1, m.accent, 5.4, 3.4, 1.4); f.rotation.z = k * 0.5; g.add(f); }
  { const f = ball([-22, -1, 8.6], 1, m.accent, 5, 1.4, 3); f.rotation.y = 0.5; g.add(f); }
  g.add(limb([-26, 0, 0], [-30.5, 0, 0], 2.2, m.trim, 1.7)); g.add(ball([-31.6, 0, 0], 2.5, m.prop));
  for (const a of [0.35, 0.35 + Math.PI]) { const b = ball([-31.6, Math.sin(a + Math.PI / 2) * 5, Math.cos(a + Math.PI / 2) * 5], 1, m.prop, 1.1, 5.4, 2.6); b.rotation.x = a; g.add(b); }
  g.add(ball([24.6, 1.4, 4.4], 1.6, m.trim, 0.6, 1, 1));
  glint(g, [-6, 7.2, 6.6], 6.5, 1.0, m.hi, 0.03); glint(g, [8.4, 6.6, 6.8], 1.1, 0.8, m.hi, 0);
  shadows(g, true, true); g.userData.pts = { c: [0, 0, 0] };
  return g;
}
