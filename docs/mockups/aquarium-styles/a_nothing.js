// Aquarium, style A "Nothing hardware": a tank like a precise little device. Black water, a dot-matrix seabed on the back
// wall, bead gravel, white frosted mechanical-toy fish (one red), glass-bead bubbles, a camera-lens eye for the easter egg.
// Run: python tools/export.py a
import { THREE, Q, log, stage, accumulate, bloom, vignette, grain, save, done, limb, ball, rbox, shadows, rnd, FW, FH, W, H, GROUND, TILT } from './common.js';
import { wy, fish, chest, snail, plantRibbons, plantCoral, lamp, heart, food, bubbleCanvas, monsterCanvas, glowCanvas } from './aquakit.js';
import { exportAll } from './export.js';

const RED = 0xd71921;
const st = stage({ toneMapping: THREE.ACESFilmicToneMapping, exposure: 1.0 });
const { renderer, scene } = st;
scene.background = new THREE.Color(0x070708);
scene.fog = new THREE.Fog(0x070708, 1240, 1720);
const C = Math.cos(TILT);

// ---- 1. studio --------------------------------------------------------------------------------------------------
function studio() {
  const s = new THREE.Scene();
  s.add(new THREE.Mesh(new THREE.SphereGeometry(60, 32, 16), new THREE.MeshBasicMaterial({ color: 0x060606, side: THREE.BackSide })));
  const box = (w, h, pos, k) => { const m = new THREE.MeshBasicMaterial({ side: THREE.DoubleSide }); m.color.setRGB(k, k, k); const p = new THREE.Mesh(new THREE.PlaneGeometry(w, h), m); p.position.set(...pos); p.lookAt(0, 0, 0); s.add(p); };
  box(26, 12, [4, 16, 6], 6); box(3, 16, [-20, 6, 8], 6); box(2, 12, [20, 5, 4], 3.2); box(20, 5, [0, -3, 18], 1.8); box(24, 2, [0, 8, -18], 5);
  const pm = new THREE.PMREMGenerator(renderer); const rt = pm.fromScene(s, 0.03); pm.dispose(); return rt.texture;
}
scene.environment = studio();
scene.environmentIntensity = 1.0;
const key = new THREE.DirectionalLight(0xffffff, 2.3);
key.position.set(FW / 2 + 120, 640, 330); key.target.position.set(FW / 2, 0, -20);
key.castShadow = true; key.shadow.mapSize.set(4096, 4096);
Object.assign(key.shadow.camera, { left: -400, right: 400, top: 320, bottom: -320, near: 50, far: 1800 });
key.shadow.bias = -0.0004; key.shadow.normalBias = 0.25;
scene.add(key, key.target);
const rim = new THREE.DirectionalLight(0xffffff, 1.2); rim.position.set(-200, 420, -520); rim.target.position.set(260, 0, -120); scene.add(rim, rim.target);

// ---- 2. materials -----------------------------------------------------------------------------------------------
const tex = (w, h, draw) => { const c = document.createElement('canvas'); c.width = w; c.height = h; draw(c.getContext('2d'), w, h); const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace; return t; };
const M = {
  white: new THREE.MeshPhysicalMaterial({ color: 0xe9e6df, roughness: 0.5, clearcoat: 0.35, clearcoatRoughness: 0.45, emissive: 0xe9e6df, emissiveIntensity: 0.1, sheen: 0.4, sheenRoughness: 0.6, sheenColor: 0xffffff }),
  frost: new THREE.MeshPhysicalMaterial({ color: 0xf2f2ee, roughness: 0.6, transparent: true, opacity: 0.78, emissive: 0xffffff, emissiveIntensity: 0.16, side: THREE.DoubleSide }),
  joint: new THREE.MeshStandardMaterial({ color: 0x1b1b1d, metalness: 0.85, roughness: 0.35 }),
  visor: new THREE.MeshPhysicalMaterial({ color: 0x050506, roughness: 0.3, clearcoat: 0.7, clearcoatRoughness: 0.25 }),
  eye: new THREE.MeshBasicMaterial({ color: 0xffffff }),
  alu: new THREE.MeshStandardMaterial({ color: 0xd6d6d4, metalness: 1, roughness: 0.24 }),
  steel: new THREE.MeshStandardMaterial({ color: 0xa8a8ac, metalness: 0.9, roughness: 0.3, emissive: 0xffffff, emissiveIntensity: 0.05 }),
  graph: new THREE.MeshPhysicalMaterial({ color: 0x4c4c54, metalness: 0.3, roughness: 0.45, clearcoat: 0.4, clearcoatRoughness: 0.35, emissive: 0x4c4c54, emissiveIntensity: 0.12 }),
  redPaint: new THREE.MeshPhysicalMaterial({ color: RED, roughness: 0.4, clearcoat: 0.6, clearcoatRoughness: 0.25, emissive: RED, emissiveIntensity: 0.5 }),
  redGlow: new THREE.MeshBasicMaterial({ color: 0xff2a30 }),
  pearl: new THREE.MeshStandardMaterial({ color: 0xffffff, roughness: 0.4, emissive: 0xffffff, emissiveIntensity: 0.7 }),
  glow: new THREE.MeshBasicMaterial({ color: 0xfff6e6 }),
  slot: new THREE.MeshBasicMaterial({ color: 0x050505 }),
  far: new THREE.MeshPhysicalMaterial({ color: 0x2c2c32, metalness: 0.1, roughness: 0.55, clearcoat: 0.3, clearcoatRoughness: 0.4, fog: false }),
  farTop: new THREE.MeshStandardMaterial({ color: 0x55555b, metalness: 0.6, roughness: 0.4, fog: false }),
  bed: new THREE.MeshStandardMaterial({ color: 0x0c0c0e, roughness: 0.8 }),
  bead: new THREE.MeshPhysicalMaterial({ color: 0x1c1c20, roughness: 0.25, clearcoat: 1, clearcoatRoughness: 0.1, metalness: 0.3 }),
  beadLight: new THREE.MeshStandardMaterial({ color: 0x8a8a90, metalness: 1, roughness: 0.3 }),
  glass: new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: 0.04, transparent: true, opacity: 0.14, depthWrite: false, clearcoat: 1, clearcoatRoughness: 0.03, envMapIntensity: 2.2 }),
  black: new THREE.MeshStandardMaterial({ color: 0x09090a, roughness: 0.5, metalness: 0.4 }),
};
const world = new THREE.Group(); scene.add(world);

// ---- 3. back wall: a seabed drawn in dots (hills, strings of kelp), a pool of light under the lamp ------------------
const dots = [];
{
  const Z = -330, P = 6.5;
  const hill1 = (x) => 168 - 16 * Math.sin(x * 0.0121 + 4.3) - 7 * Math.sin(x * 0.0363 + 2.0), hill2 = (x) => 146 - 20 * Math.sin(x * 0.0101 + 1.2) - 6 * Math.sin(x * 0.0242 + 0.4);
  const kelp = [[66, 96], [118, 120], [236, 84], [262, 112], [346, 100], [498, 90]];
  const lists = { sky: [], dim: [], mid: [], hi: [] };
  for (let fy = 26; fy < 204; fy += P) for (let fx = -10; fx < FW + 10; fx += P) {
    let k = 0; for (const [kx, top] of kelp) { const sx = kx + 7 * Math.sin(fy * 0.07 + kx); if (fy > top && Math.abs(fx - sx) < P * 0.75) k = 1; }
    const d1 = fy - hill1(fx), d2 = fy - hill2(fx);
    if (k) lists.hi.push([fx, fy, 1.9]);
    else if (d1 > 0) lists.mid.push([fx, fy, Math.min(1, 0.4 + d1 / 30) * 1.9]);
    else if (d2 > 0) lists.dim.push([fx, fy, Math.min(1, 0.3 + d2 / 36) * 1.6]);
    else lists.sky.push([fx, fy, 0.42]);
  }
  const glowT = tex(512, 256, (x, w, h) => { x.fillStyle = '#09090a'; x.fillRect(0, 0, w, h); const g = x.createRadialGradient(w * 0.74, h * 0.1, 0, w * 0.74, h * 0.3, w * 0.62); g.addColorStop(0, '#3a3a40'); g.addColorStop(0.4, '#1c1c20'); g.addColorStop(1, '#09090a'); x.fillStyle = g; x.fillRect(0, 0, w, h); });
  const wall = new THREE.Mesh(new THREE.PlaneGeometry(FW + 60, (FH + 60) / C), new THREE.MeshBasicMaterial({ map: glowT, fog: false }));
  wall.position.set(FW / 2, wy(FH / 2, Z - 2), Z - 2); world.add(wall); dots.push(wall.material);
  const put = (list, color) => { const mt = new THREE.MeshBasicMaterial({ color, fog: false }); dots.push(mt); const m = new THREE.InstancedMesh(new THREE.CircleGeometry(1, 20), mt, list.length); const o = new THREE.Object3D(); list.forEach(([fx, fy, rad], i) => { o.position.set(fx, wy(fy, Z), Z); o.scale.setScalar(rad); o.updateMatrix(); m.setMatrixAt(i, o.matrix); }); world.add(m); };
  put(lists.sky, 0x222227); put(lists.dim, 0x33333a); put(lists.mid, 0x4c4c53); put(lists.hi, 0x74747a);
}

// ---- 4. far rocks, an arch, rod "weeds" with bead tips ------------------------------------------------------------------
{
  const rock = (fx, top, rx, z, mat = M.far) => { const y0 = wy(205, z), h = wy(top, z) - y0; const m = ball([fx, y0 + h * 0.3, z], 1, mat, rx, h * 0.7, rx * 0.7); shadows(m); world.add(m); };
  rock(30, 150, 46, -170); rock(110, 172, 34, -150); rock(206, 164, 30, -190); rock(470, 146, 56, -180); rock(388, 176, 30, -140);
  const arch = new THREE.Mesh(new THREE.TorusGeometry(34, 9, 20, 48, Math.PI), M.far); arch.position.set(300, wy(200, -150), -150); arch.scale.y = 1.25; shadows(arch); world.add(arch);
  const r = rnd(12);
  for (const [fx, z, n] of [[70, -110, 4], [176, -120, 3], [232, -100, 3], [366, -110, 4], [504, -100, 3]]) for (let i = 0; i < n; i++) {
    const x = fx + (i - n / 2) * 7 + r() * 3, y0 = wy(203, z), h = 26 + r() * 34, lean = (r() - 0.5) * 10;
    const s = limb([x, y0, z], [x + lean, y0 + h, z], 0.9, M.farTop); const t = ball([x + lean, y0 + h, z], 2.6, M.farTop); shadows(s); shadows(t); world.add(s, t);
  }
}

// ---- 5. gravel of glass beads: the bed's top and its cut front --------------------------------------------------------------
{
  const ZB = -86, ZF = 26, L = 640, r = rnd(2);
  const top = new THREE.Mesh(new THREE.PlaneGeometry(L, ZF - ZB), M.bed); top.rotation.x = -Math.PI / 2; top.position.set(FW / 2, -1.2, (ZF + ZB) / 2); top.receiveShadow = true; world.add(top);
  const face = new THREE.Mesh(new THREE.PlaneGeometry(L, 60), M.bed); face.position.set(FW / 2, -31, ZF - 1.5); world.add(face);
  const A = [], B2 = [];
  for (let fx = -20; fx < FW + 20; fx += 3.3) for (let z = ZB; z < ZF; z += 3.3) (r() < 0.07 ? B2 : A).push([fx + r() * 2, -1 + r() * 0.8, z + r() * 2, 1.5 + r() * 0.7]);
  for (let fx = -20; fx < FW + 20; fx += 3.3) for (let y = -2; y > -50; y -= 3.2) (r() < 0.05 ? B2 : A).push([fx + r() * 2, y + r(), ZF - 0.6 + r(), 1.5 + r() * 0.7]);
  const put = (list, mat) => { const m = new THREE.InstancedMesh(new THREE.SphereGeometry(1, 14, 10), mat, list.length); const o = new THREE.Object3D(); list.forEach(([x, y, z, s], i) => { o.position.set(x, y, z); o.scale.setScalar(s); o.updateMatrix(); m.setMatrixAt(i, o.matrix); }); m.receiveShadow = true; world.add(m); };
  put(A, M.bead); put(B2, M.beadLight);
}
// night: a faint glow from below
const nightLights = new THREE.Group(); nightLights.visible = false; world.add(nightLights);
for (const x of [90, 260, 430]) { const l = new THREE.PointLight(0xcfd8ff, 1500, 150, 2); l.position.set(x, 14, 10); nightLights.add(l); }

// ---- 6. the things the game moves ---------------------------------------------------------------------------------------------
const parts = [];
const add = (name, obj, pts, samples) => parts.push({ name, obj, pts, samples });
const eyeM = { eyeW: M.visor, pupil: M.eye, lip: M.joint };
const FM = [
  { ...eyeM, body: M.white, belly: M.white, fin: M.frost, mark: M.slot },
  { ...eyeM, body: M.white, belly: M.white, fin: M.frost, mark: M.joint },
  { ...eyeM, body: M.white, belly: M.white, fin: M.frost, mark: M.joint },
  { ...eyeM, body: M.redPaint, belly: M.redPaint, fin: M.frost, mark: M.alu },
];
FM.forEach((m, i) => {
  const f = fish(i + 1, m); f.position.set(260, wy(110, 0), 0); scene.add(f);
  add(`fish${i + 1}_body`, f.userData.body, { c: f.userData.pts.c, m: f.userData.pts.m, p: f.userData.pts.p }); add(`fish${i + 1}_tail`, f.userData.tail, { p: [0, 0, 0] });
});
{ const c = chest({ wood: M.graph, band: M.alu, lock: M.white, gold: M.pearl, dark: M.slot }); c.position.set(285, 0, 0); scene.add(c);
  add('chest_base', c.userData.base, { b: [0, 0, 0] }); add('chest_lid', c.userData.lid, { h: [0, 0, 0] }); }
{ const s = snail({ skin: M.steel, shell: M.white, spiral: M.joint, eyeW: M.visor, pupil: M.eye }); s.position.set(100, 0, 0); scene.add(s);
  add('snail_body', s.userData.body, {}); add('snail_shell', s.userData.shell, { b: s.userData.pts.b }); }
{ const p = plantRibbons({ leaf: M.frost, leaf2: M.white }, 104); p.position.set(150, 0, 0); scene.add(p); add('plant_a', p, p.userData.pts, 48);
  const q = plantCoral({ stem: M.steel, tip: M.pearl }, 80); q.position.set(440, 0, 0); scene.add(q); add('plant_b', q, q.userData.pts, 48); }
{ const l = lamp({ shell: M.graph, glow: M.glow, rod: M.alu, dot: M.redGlow }); l.position.set(420, wy(15, 0), 0); scene.add(l); add('lamp', l, {}); }
{ const h = heart({ heart: M.redPaint }); h.position.set(260, 100, 0); scene.add(h); add('heart', h, {});
  const f = food({ food: M.white, food2: M.alu }); f.position.set(260, 100, 0); scene.add(f); add('food', f, {}); }
// the eye: a camera lens. White frosted bezel, a ring of LEDs, machined steps, aperture blades, a red pupil under glass
{ const g = new THREE.Group(), e = new THREE.Group();
  const lathe = (prof, mat) => { const m = new THREE.Mesh(new THREE.LatheGeometry(prof.map(([a, b]) => new THREE.Vector2(a, b)), 128), mat); m.rotation.x = Math.PI / 2; return m; };
  e.add(lathe([[60, -4], [75, -4], [75, 6], [72, 10], [63, 10], [61, 6]], M.white));
  e.add(lathe([[61, 6], [58, 4], [42, -12], [0, -12]], M.black));
  for (const [rr, z, mat] of [[57, 3.4, M.alu], [51, -2.6, M.joint], [46, -7.6, M.alu]]) { const t = new THREE.Mesh(new THREE.TorusGeometry(rr, 0.8, 10, 128), mat); t.position.z = z; e.add(t); }
  for (let i = 0; i < 40; i++) { const a = i / 40 * Math.PI * 2; e.add(ball([Math.cos(a) * 67.5, Math.sin(a) * 67.5, 10.4], 1.5, i % 10 === 0 ? M.redGlow : M.eye, 1, 1, 0.4)); }
  for (let i = 0; i < 9; i++) { const b = new THREE.Mesh(new THREE.RingGeometry(17, 41, 12, 1, i / 9 * Math.PI * 2, Math.PI * 2 / 9 * 1.25), i % 2 ? M.joint : M.graph); b.position.z = -11 + i * 0.12; b.rotation.x = 0.07; e.add(b); }
  const ring = new THREE.Mesh(new THREE.TorusGeometry(16.5, 1.7, 12, 96), M.redGlow); ring.position.z = -9.6; e.add(ring);
  e.add(ball([0, 0, -10.5], 15.5, M.visor, 1, 1, 0.3)); e.add(ball([0, 0, -6], 4, M.redGlow, 1, 1, 0.4)); e.add(ball([0, 0, -4.6], 1.5, M.eye, 1, 1, 0.4));
  e.add(ball([0, 0, -30], 62, M.glass, 1, 1, 0.56));
  const hl = new THREE.MeshBasicMaterial({ color: 0xffffff, transparent: true, opacity: 0.75, depthWrite: false });
  { const a = ball([-21, 23, 5.5], 1, hl, 15, 6.5, 0.3); a.rotation.z = 0.7; e.add(a); e.add(ball([19, -22, 4.5], 1, hl, 3.6, 3.6, 0.3)); }
  e.rotation.x = -TILT; g.add(e); shadows(g, true, true); g.position.set(260, wy(125, 0), 0); scene.add(g); add('eye', g, {}, 64);
  const l = new THREE.PointLight(0xff2a30, 5200, 60, 2); l.position.set(0, 0, 14); e.add(l); }

// ---- 7. drawn: glass, light, bubble, the monster ---------------------------------------------------------------------------------
function frontCanvas() {
  const c = document.createElement('canvas'); c.width = W; c.height = H; const x = c.getContext('2d');
  const g = x.createRadialGradient(W / 2, H / 2, H * 0.5, W / 2, H / 2, W * 0.62); g.addColorStop(0, 'rgba(0,0,0,0)'); g.addColorStop(1, 'rgba(0,0,0,0.45)'); x.fillStyle = g; x.fillRect(0, 0, W, H);
  x.save(); x.filter = 'blur(10px)'; x.transform(1, 0, -0.5, 1, 0, 0);
  for (const [px, w, a] of [[520, 120, 0.05], [700, 34, 0.04], [1700, 180, 0.04]]) { x.fillStyle = `rgba(255,255,255,${a})`; x.fillRect(px, -40, w, H + 80); }
  x.restore();
  // rim: a graphite frame with a thin bright edge inside
  x.lineWidth = 22; x.strokeStyle = '#141416'; x.beginPath(); x.roundRect(0, 0, W, H, 44); x.stroke();
  x.lineWidth = 2; x.strokeStyle = 'rgba(214,214,212,0.55)'; x.beginPath(); x.roundRect(12, 12, W - 24, H - 24, 34); x.stroke();
  x.fillStyle = '#ff2a30'; x.beginPath(); x.arc(W - 62, H - 6, 2.6, 0, 7); x.fill();
  return c;
}
const waterline = (c, a) => { const x = c.getContext('2d'); const g = x.createLinearGradient(0, 0, 0, 60); g.addColorStop(0, `rgba(255,255,255,${0.05 * a})`); g.addColorStop(1, `rgba(255,255,255,${0.015 * a})`); x.fillStyle = g; x.fillRect(0, 0, W, 60); x.fillStyle = `rgba(230,230,226,${0.5 * a})`; x.fillRect(0, 59, W, 2); x.fillStyle = `rgba(255,255,255,${0.07 * a})`; x.fillRect(0, 61, W, 5); };

// ---- 8. export -----------------------------------------------------------------------------------------------------------------
const day = { key: key.intensity, rim: rim.intensity, env: 1.0, cols: dots.map((m) => m.color.clone()) };
exportAll(st, {
  style: 'a', key, lightR: 38, aperture: 0.0042, world, parts,
  canvases: { front: frontCanvas(), lamp_glow: glowCanvas({ color: '255,252,244', k: 0.8 }), bubble: bubbleCanvas({ tint: '255,255,255', fill: 0.1 }), monster: monsterCanvas({ color: '60,60,68', alpha: 0.85, belly: '96,96,104', dots: '255,255,255' }) },
  bgPost: (c) => { bloom(c, { threshold: 0.8, radius: 14, strength: 0.4 }); vignette(c, 0.22); waterline(c, 1); grain(c, 1.5); },
  night: (on) => { key.intensity = on ? 0.14 : day.key; rim.intensity = on ? 0.35 : day.rim; scene.environmentIntensity = on ? 0.22 : day.env; nightLights.visible = on; dots.forEach((m, i) => m.color.copy(day.cols[i]).multiplyScalar(on ? 0.5 : 1)); },
  nightPost: (c) => { vignette(c, 0.3); waterline(c, 0.45); grain(c, 1.5); },
});
