// Aquarium, the "Nothing" style with acid glossy creatures. A near-black tank with a faint dot-matrix back wall, bead
// gravel, white and grey hardware (lamp, chest, plants, snail shell); everything alive is a glossy acid-coloured toy.
// Run: python tools/build.py        (renders into raw/ and export/, then cuts the sprites and makes the checks)
import { THREE, Q, log, stage, accumulate, bloom, vignette, grain, save, done, limb, ball, rbox, shadows, rnd, FW, FH, W, H, GROUND, TILT } from './common.js';
import { wy, fish, chest, snail, plantRibbons, plantCoral, lamp, heart, food, bubbleCanvas, glowCanvas } from './aquakit.js';
import { starfish, jellyfish, crab, castle, seahorse, shell, helmet, submarine } from './dailykit.js';
import { exportAll } from './export.js';

const RED = 0xff3b41, LIME = 0xa8ff00, MAG = 0xff1fc8, CYAN = 0x00dcff, YEL = 0xffe600, ORA = 0xff6a00, VIO = 0x8f3dff, PINK = 0xff4f9e, MINT = 0x1dffb0;
const st = stage({ toneMapping: THREE.NeutralToneMapping || THREE.ACESFilmicToneMapping, exposure: 1.0 });
const { renderer, scene } = st;
scene.background = new THREE.Color(0x0b0b0c);
scene.fog = new THREE.Fog(0x0b0b0c, 1240, 1720);
const C = Math.cos(TILT), S = Math.sin(TILT);

// ---- 1. studio --------------------------------------------------------------------------------------------------
function studio() {
  const s = new THREE.Scene();
  s.add(new THREE.Mesh(new THREE.SphereGeometry(60, 32, 16), new THREE.MeshBasicMaterial({ color: 0x070707, side: THREE.BackSide })));
  const box = (w, h, pos, k) => { const m = new THREE.MeshBasicMaterial({ side: THREE.DoubleSide }); m.color.setRGB(k, k, k); const p = new THREE.Mesh(new THREE.PlaneGeometry(w, h), m); p.position.set(...pos); p.lookAt(0, 0, 0); s.add(p); };
  box(26, 12, [4, 16, 6], 6); box(3, 16, [-20, 6, 8], 6); box(2, 12, [20, 5, 4], 3.2); box(20, 5, [0, -3, 18], 1.6); box(24, 2, [0, 8, -18], 5);
  const pm = new THREE.PMREMGenerator(renderer); const rt = pm.fromScene(s, 0.03); pm.dispose(); return rt.texture;
}
scene.environment = studio();
scene.environmentIntensity = 1.0;
const key = new THREE.DirectionalLight(0xffffff, 2.2);
key.position.set(FW / 2 + 120, 640, 330); key.target.position.set(FW / 2, 0, -20);
key.castShadow = true; key.shadow.mapSize.set(4096, 4096);
Object.assign(key.shadow.camera, { left: -400, right: 400, top: 320, bottom: -320, near: 50, far: 1800 });
key.shadow.bias = -0.0004; key.shadow.normalBias = 0.25;
scene.add(key, key.target);
const rim = new THREE.DirectionalLight(0xffffff, 1.2); rim.position.set(-200, 420, -520); rim.target.position.set(260, 0, -120); scene.add(rim, rim.target);
// the lamp's pool of light on the sand (backdrop only)
const spot = new THREE.SpotLight(0xffffff, 16, 0, 0.5, 1, 0); spot.position.set(420, wy(18, 0), 6); spot.target.position.set(352, 0, -14); scene.add(spot, spot.target);

// ---- 2. materials -----------------------------------------------------------------------------------------------
const tex = (w, h, draw) => { const c = document.createElement('canvas'); c.width = w; c.height = h; draw(c.getContext('2d'), w, h); const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace; return t; };
const acid = (hex, o = {}) => new THREE.MeshPhysicalMaterial({ color: hex, roughness: 0.2, clearcoat: 1, clearcoatRoughness: 0.05, emissive: hex, emissiveIntensity: 0.34, ...o });
const tint = (hex, k) => new THREE.Color(hex).lerp(new THREE.Color(0xffffff), k).getHex();
const shade = (hex, k) => new THREE.Color(hex).multiplyScalar(k).getHex();
const M = {
  white: new THREE.MeshPhysicalMaterial({ color: 0xe9e6df, roughness: 0.5, clearcoat: 0.35, clearcoatRoughness: 0.45, emissive: 0xe9e6df, emissiveIntensity: 0.1, sheen: 0.4, sheenRoughness: 0.6, sheenColor: 0xffffff }),
  gloss: new THREE.MeshPhysicalMaterial({ color: 0xf3f0e9, roughness: 0.16, clearcoat: 1, clearcoatRoughness: 0.05, emissive: 0xf3f0e9, emissiveIntensity: 0.16 }),
  frost: new THREE.MeshPhysicalMaterial({ color: 0xf2f2ee, roughness: 0.6, transparent: true, opacity: 0.8, emissive: 0xffffff, emissiveIntensity: 0.16, side: THREE.DoubleSide }),
  joint: new THREE.MeshStandardMaterial({ color: 0x1b1b1d, metalness: 0.85, roughness: 0.35 }),
  visor: new THREE.MeshPhysicalMaterial({ color: 0x050506, roughness: 0.2, clearcoat: 1, clearcoatRoughness: 0.1 }),
  hi: new THREE.MeshBasicMaterial({ color: 0xffffff, toneMapped: false }),
  alu: new THREE.MeshStandardMaterial({ color: 0xd6d6d4, metalness: 1, roughness: 0.24 }),
  steel: new THREE.MeshStandardMaterial({ color: 0xa8a8ac, metalness: 0.9, roughness: 0.3, emissive: 0xffffff, emissiveIntensity: 0.05 }),
  graph: new THREE.MeshPhysicalMaterial({ color: 0x4c4c54, metalness: 0.3, roughness: 0.45, clearcoat: 0.4, clearcoatRoughness: 0.35, emissive: 0x4c4c54, emissiveIntensity: 0.12 }),
  redGlow: new THREE.MeshBasicMaterial({ color: RED }),
  pearl: new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: 0.18, clearcoat: 1, emissive: 0xffffff, emissiveIntensity: 0.75 }),
  glow: new THREE.MeshBasicMaterial({ color: 0xfff8ea }),
  slot: new THREE.MeshBasicMaterial({ color: 0x050505 }),
  far: new THREE.MeshPhysicalMaterial({ color: 0x26262b, metalness: 0.1, roughness: 0.5, clearcoat: 0.4, clearcoatRoughness: 0.35, fog: false }),
  farTop: new THREE.MeshStandardMaterial({ color: 0x55555b, metalness: 0.6, roughness: 0.4, fog: false }),
  bed: new THREE.MeshStandardMaterial({ color: 0x0c0c0e, roughness: 0.8 }),
  bead: new THREE.MeshPhysicalMaterial({ color: 0x232327, roughness: 0.3, clearcoat: 1, clearcoatRoughness: 0.12, metalness: 0.2 }),
  beadLight: new THREE.MeshPhysicalMaterial({ color: 0x8f8d88, roughness: 0.3, clearcoat: 0.8, clearcoatRoughness: 0.15 }),
  glass: new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: 0.04, transparent: true, opacity: 0.14, depthWrite: false, clearcoat: 1, clearcoatRoughness: 0.03, envMapIntensity: 2.2 }),
  black: new THREE.MeshStandardMaterial({ color: 0x09090a, roughness: 0.5, metalness: 0.4 }),
};
const eyeM = { eyeW: new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: 0.15, clearcoat: 1, emissive: 0xffffff, emissiveIntensity: 0.45 }), pupil: M.visor, hi: M.hi };
const world = new THREE.Group(); scene.add(world);

// ---- 3. back wall: a faint dot grid; by day the dots inside the lamp's cone are lit ------------------------------------------
const wallDay = tex(1024, 512, (x, w, h) => {
  x.fillStyle = '#0b0b0c'; x.fillRect(0, 0, w, h);
  let g = x.createRadialGradient(w * 0.76, h * 0.06, 0, w * 0.72, h * 0.34, w * 0.5); g.addColorStop(0, '#2c2c30'); g.addColorStop(0.45, '#161618'); g.addColorStop(1, 'rgba(11,11,12,0)'); x.fillStyle = g; x.fillRect(0, 0, w, h);
  g = x.createLinearGradient(0, h * 0.5, 0, h * 0.82); g.addColorStop(0, 'rgba(40,40,46,0)'); g.addColorStop(1, 'rgba(40,40,46,0.55)'); x.fillStyle = g; x.fillRect(0, 0, w, h);
});
const wallNight = tex(1024, 512, (x, w, h) => {
  x.fillStyle = '#060607'; x.fillRect(0, 0, w, h);
  const g = x.createLinearGradient(0, h * 0.45, 0, h * 0.82); g.addColorStop(0, 'rgba(30,31,38,0)'); g.addColorStop(1, 'rgba(30,31,38,0.6)'); x.fillStyle = g; x.fillRect(0, 0, w, h);
});
let wall, dotsDay, dotsNight;
{
  const Z = -330, P = 6.5;
  wall = new THREE.Mesh(new THREE.PlaneGeometry(FW + 60, (FH + 60) / C), new THREE.MeshBasicMaterial({ map: wallDay, fog: false }));
  wall.position.set(FW / 2, wy(FH / 2, Z - 2), Z - 2); world.add(wall);
  const list = [];
  for (let fy = 10; fy < 206; fy += P) for (let fx = -6; fx < FW + 10; fx += P) list.push([fx, fy]);
  const make = (lum) => {
    const m = new THREE.InstancedMesh(new THREE.CircleGeometry(1, 20), new THREE.MeshBasicMaterial({ color: 0xffffff, fog: false }), list.length), o = new THREE.Object3D(), col = new THREE.Color();
    list.forEach(([fx, fy], i) => { const [v, rad] = lum(fx, fy); o.position.set(fx, wy(fy, Z), Z); o.scale.setScalar(rad); o.updateMatrix(); m.setMatrixAt(i, o.matrix); col.setRGB(v / 255, v / 255, v / 255, THREE.SRGBColorSpace); m.setColorAt(i, col); });
    world.add(m); return m;
  };
  const sm = (t) => { t = Math.min(1, Math.max(0, t)); return t * t * (3 - 2 * t); };
  dotsDay = make((fx, fy) => {
    const t = (fy - 20) / 190, left = 392 - 150 * t, right = 448 + 52 * t;
    const k = sm(Math.min(fx - left, right - fx) / 26 + 0.3) * (1 - 0.55 * t) * (fy > 20 ? 1 : 0);
    const hz = sm((fy - 130) / 70) * 16;
    return [54 + k * 120 + hz, 0.62 + k * 0.5];
  });
  dotsNight = make((fx, fy) => [24 + sm((fy - 120) / 80) * 22, 0.6]); dotsNight.visible = false;
}

// ---- 4. far rocks, an arch, rod "weeds" with bead tips ------------------------------------------------------------------
{
  const rock = (fx, top, rx, z, mat = M.far) => { const y0 = wy(205, z), h = wy(top, z) - y0; const m = ball([fx, y0 + h * 0.3, z], 1, mat, rx, h * 0.7, rx * 0.7); shadows(m); world.add(m); };
  rock(22, 158, 44, -180); rock(118, 176, 34, -150); rock(206, 168, 30, -190); rock(478, 152, 54, -180); rock(382, 178, 30, -140);
  const arch = new THREE.Mesh(new THREE.TorusGeometry(32, 8.5, 20, 48, Math.PI), M.far); arch.position.set(306, wy(200, -150), -150); arch.scale.y = 1.2; shadows(arch); world.add(arch);
  const r = rnd(12);
  for (const [fx, z, n] of [[96, -110, 3], [190, -120, 3], [240, -100, 3], [366, -110, 4], [506, -100, 3]]) for (let i = 0; i < n; i++) {
    const x = fx + (i - n / 2) * 7 + r() * 3, y0 = wy(203, z), h = 24 + r() * 32, lean = (r() - 0.5) * 10;
    const s = limb([x, y0, z], [x + lean, y0 + h, z], 0.9, M.farTop); const t = ball([x + lean, y0 + h, z], 2.5, M.farTop); shadows(s); shadows(t); world.add(s, t);
  }
}

// ---- 5. gravel of glass beads: the bed's top and its cut front --------------------------------------------------------------
{
  const ZB = -86, ZF = 46, L = 640, r = rnd(2);
  const top = new THREE.Mesh(new THREE.PlaneGeometry(L, ZF - ZB), M.bed); top.rotation.x = -Math.PI / 2; top.position.set(FW / 2, -1.2, (ZF + ZB) / 2); top.receiveShadow = true; world.add(top);
  const face = new THREE.Mesh(new THREE.PlaneGeometry(L, 60), M.bed); face.position.set(FW / 2, -31, ZF - 1.5); world.add(face);
  const A = [], B2 = [];
  for (let fx = -20; fx < FW + 20; fx += 3.3) for (let z = ZB; z < ZF; z += 3.3) (r() < 0.045 ? B2 : A).push([fx + r() * 2, -1 + r() * 0.8, z + r() * 2, 1.5 + r() * 0.7]);
  for (let fx = -20; fx < FW + 20; fx += 3.3) for (let y = -2; y > -46; y -= 3.2) (r() < 0.03 ? B2 : A).push([fx + r() * 2, y + r(), ZF - 0.6 + r(), 1.5 + r() * 0.7]);
  const put = (list, mat) => { const m = new THREE.InstancedMesh(new THREE.SphereGeometry(1, 14, 10), mat, list.length); const o = new THREE.Object3D(); list.forEach(([x, y, z, s], i) => { o.position.set(x, y, z); o.scale.setScalar(s); o.updateMatrix(); m.setMatrixAt(i, o.matrix); }); m.receiveShadow = true; world.add(m); };
  put(A, M.bead); put(B2, M.beadLight);
}
// night: a faint glow from below
const nightLights = new THREE.Group(); nightLights.visible = false; world.add(nightLights);
for (const x of [90, 260, 430]) { const l = new THREE.PointLight(0xd8dcff, 1300, 150, 2); l.position.set(x, 14, 10); nightLights.add(l); }

// ---- 6. the things the game moves ---------------------------------------------------------------------------------------------
const parts = [];
const add = (name, obj, pts, samples) => parts.push({ name, obj, pts, samples });
const fin = (hex) => acid(hex, { transparent: true, opacity: 0.9, side: THREE.DoubleSide, emissiveIntensity: 0.4 });
const FM = [
  { ...eyeM, body: acid(LIME), belly: acid(tint(LIME, 0.3)), fin: fin(YEL), mark: acid(MAG), lip: acid(MAG) },                 // round puffer
  { ...eyeM, body: acid(MAG), belly: acid(tint(MAG, 0.22)), fin: fin(CYAN), mark: acid(CYAN), lip: acid(shade(MAG, 0.6)) },      // long one
  { ...eyeM, body: acid(CYAN), belly: acid(tint(CYAN, 0.35)), fin: fin(VIO), mark: acid(VIO), lip: acid(VIO) },                  // tall angel
  { ...eyeM, body: acid(ORA), belly: acid(tint(ORA, 0.12)), fin: fin(YEL), mark: M.gloss, lip: acid(shade(ORA, 0.6)) },         // banded clown
];
FM.forEach((m, i) => {
  const f = fish(i + 1, m); f.position.set(260, wy(110, 0), 0); scene.add(f);
  add(`fish${i + 1}_body`, f.userData.body, { c: f.userData.pts.c, m: f.userData.pts.m, p: f.userData.pts.p }); add(`fish${i + 1}_tail`, f.userData.tail, { p: [0, 0, 0] });
});
{ const c = chest({ wood: M.graph, band: M.alu, lock: M.white, gold: [acid(YEL), acid(MAG), acid(CYAN), acid(LIME), M.pearl, acid(ORA)], dark: M.slot }); c.position.set(285, 0, 0); scene.add(c);
  add('chest_base', c.userData.base, { b: [0, 0, 0] }); add('chest_lid', c.userData.lid, { h: [0, 0, 0] }); }
{ const s = snail({ skin: acid(MINT), shell: M.gloss, spiral: M.joint, ...eyeM }); s.position.set(100, 0, 0); scene.add(s);
  add('snail_body', s.userData.body, {}); add('snail_shell', s.userData.shell, { b: s.userData.pts.b }); }
{ const p = plantRibbons({ leaf: M.frost, leaf2: M.white }, 100); p.position.set(126, 0, 0); scene.add(p); add('plant_a', p, p.userData.pts, 48);
  const q = plantCoral({ stem: M.steel, tip: M.pearl }, 74); q.position.set(456, 0, 0); scene.add(q); add('plant_b', q, q.userData.pts, 48); }
{ const l = lamp({ shell: new THREE.MeshPhysicalMaterial({ color: 0x9a9891, roughness: 0.55, clearcoat: 0.3, clearcoatRoughness: 0.5 }), glow: new THREE.MeshBasicMaterial({ color: 0xfff8ea, transparent: true, opacity: 0.3 }), rod: M.alu, dot: M.redGlow }); l.position.set(420, wy(15, 0), 0); scene.add(l); add('lamp', l, {}); }
{ const h = heart({ heart: acid(RED, { emissiveIntensity: 0.5 }), hi: M.hi }); h.position.set(260, 100, 0); scene.add(h); add('heart', h, {});
  const f = food({ food: acid(YEL, { emissiveIntensity: 0.5 }), food2: acid(ORA, { emissiveIntensity: 0.5 }) }); f.add(ball([-0.8, 1.6, 2.4], 0.5, M.hi)); f.position.set(260, 100, 0); scene.add(f); add('food', f, {}); }

// the eight arrivals, each rendered where it lives: props behind the fish (z < 0), sitters in front of the sand line (z > 0)
const D = (name, obj, fx, z, fy) => { obj.position.set(fx, fy == null ? 0 : wy(fy, z), z); scene.add(obj); add('day_' + name, obj, obj.userData.pts, 40); };
D('starfish', starfish({ ...eyeM, body: acid(YEL), dot: acid(tint(ORA, 0.15)) }), 172, 26);
D('jellyfish', jellyfish({ ...eyeM, dome: acid(VIO, { transparent: true, opacity: 0.78, side: THREE.DoubleSide, emissiveIntensity: 0.55 }), core: acid(PINK, { emissiveIntensity: 0.9 }), rim: acid(tint(VIO, 0.35), { emissiveIntensity: 0.6 }), arm: acid(tint(PINK, 0.2), { emissiveIntensity: 0.6 }) }), 50, 0, 100);
D('crab', crab({ ...eyeM, body: acid(RED), belly: acid(tint(RED, 0.3)), claw: acid(shade(RED, 0.92)) }), 348, 13);
D('castle', castle({ wall: acid(VIO), roof: acid(LIME), roof2: acid(MAG), dark: M.visor, trim: M.gloss, flag: M.redGlow, hi: M.hi }), 62, -26);
D('seahorse', seahorse({ ...eyeM, body: acid(LIME), belly: acid(tint(YEL, 0.3)), fin: acid(MAG) }), 489, 0, 112);
D('shell', shell({ shell: M.gloss, inner: acid(PINK), ridge: acid(tint(PINK, 0.4)), pearl: M.pearl, hi: M.hi }), 226, 26);
D('helmet', helmet({ metal: acid(ORA), metal2: acid(YEL), trim: M.gloss, glass: acid(shade(CYAN, 0.55), { emissiveIntensity: 0.6, roughness: 0.05 }), hi: M.hi }), 392, -26);
D('submarine', submarine({ body: acid(YEL), belly: acid(tint(YEL, 0.4)), accent: acid(MAG), trim: M.gloss, glass: acid(CYAN, { emissiveIntensity: 0.7, roughness: 0.05 }), prop: acid(RED), hi: M.hi }), 152, 0, 92);

// the eye: a wet glossy eyeball in a white bezel, an acid iris with a slit pupil under a glass cornea, ring of LEDs
function irisTexture() {
  const N = 1024, c = document.createElement('canvas'); c.width = c.height = N; const x = c.getContext('2d'), r = rnd(77), h = N / 2;
  let g = x.createRadialGradient(h, h, h * 0.2, h, h, h); g.addColorStop(0, '#faff8a'); g.addColorStop(0.4, '#b4ff00'); g.addColorStop(0.74, '#00e0c8'); g.addColorStop(0.93, '#ff1fc8'); g.addColorStop(1, '#2a0030');
  x.fillStyle = g; x.beginPath(); x.arc(h, h, h, 0, 7); x.fill();
  x.lineCap = 'round';
  for (let i = 0; i < 900; i++) {
    const a = r() * Math.PI * 2, r0 = h * (0.24 + r() * 0.2), r1 = h * (0.6 + r() * 0.38), w = (r() - 0.5) * 0.09, dark = r() < 0.45;
    x.strokeStyle = dark ? `rgba(0,50,60,${0.1 + r() * 0.25})` : `rgba(250,255,190,${0.1 + r() * 0.3})`; x.lineWidth = 1 + r() * 3.4;
    x.beginPath(); x.moveTo(h + Math.cos(a) * r0, h + Math.sin(a) * r0); x.quadraticCurveTo(h + Math.cos(a + w) * (r0 + r1) / 2, h + Math.sin(a + w) * (r0 + r1) / 2, h + Math.cos(a) * r1, h + Math.sin(a) * r1); x.stroke();
  }
  g = x.createRadialGradient(h, h, h * 0.84, h, h, h); g.addColorStop(0, 'rgba(0,0,0,0)'); g.addColorStop(1, 'rgba(10,0,14,0.8)'); x.fillStyle = g; x.beginPath(); x.arc(h, h, h, 0, 7); x.fill();
  x.fillStyle = '#030203'; x.shadowColor = '#030203'; x.shadowBlur = 14; x.beginPath(); x.ellipse(h, h, h * 0.2, h * 0.52, 0, 0, 7); x.fill(); x.shadowBlur = 0;
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace; t.anisotropy = 8; return t;
}
{ const g = new THREE.Group(), e = new THREE.Group(), R = 60;
  const bez = new THREE.Mesh(new THREE.TorusGeometry(R + 6, 4.2, 28, 128), M.white); bez.scale.z = 0.9; bez.position.z = -2; e.add(bez);
  for (let i = 0; i < 48; i++) { const a = i / 48 * Math.PI * 2; e.add(ball([Math.cos(a) * (R + 6), Math.sin(a) * (R + 6), 2.2], 0.9, i % 12 === 0 ? M.redGlow : M.hi, 1, 1, 0.4)); }
  e.add(ball([0, 0, -8], R, M.gloss, 1, 1, 0.5));
  const it = irisTexture();
  const iris = new THREE.Mesh(new THREE.CircleGeometry(42, 96), new THREE.MeshBasicMaterial({ map: it, toneMapped: false })); iris.position.z = 23.2; e.add(iris);
  const irisRim = new THREE.Mesh(new THREE.TorusGeometry(42, 1.5, 10, 96), M.visor); irisRim.position.z = 23; e.add(irisRim);
  e.add(ball([0, 0, 4], 46, new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: 0.03, transparent: true, opacity: 0.16, depthWrite: false, clearcoat: 1, clearcoatRoughness: 0.02, envMapIntensity: 0.7 }), 1, 1, 0.56));
  const hl = new THREE.MeshBasicMaterial({ color: 0xffffff, transparent: true, opacity: 0.94, depthWrite: false, toneMapped: false });
  { const a = ball([-18, 17, 30.5], 1, hl, 11.5, 6.5, 0.3); a.rotation.z = 0.6; e.add(a); e.add(ball([-3, 27, 29.5], 1, hl, 2.6, 2.6, 0.3)); e.add(ball([16, -16, 29.5], 1, hl, 3.6, 3.6, 0.3)); }
  e.rotation.x = -TILT; g.add(e); shadows(g, true, true); g.position.set(260, wy(125, 0), 0); scene.add(g); add('eye', g, {}, 64); }

// ---- 7. drawn: glass, light, bubble, the monster ---------------------------------------------------------------------------------
function frontCanvas() {
  const c = document.createElement('canvas'); c.width = W; c.height = H; const x = c.getContext('2d');
  const g = x.createRadialGradient(W / 2, H / 2, H * 0.5, W / 2, H / 2, W * 0.62); g.addColorStop(0, 'rgba(0,0,0,0)'); g.addColorStop(1, 'rgba(0,0,0,0.4)'); x.fillStyle = g; x.fillRect(0, 0, W, H);
  x.save(); x.filter = 'blur(10px)'; x.transform(1, 0, -0.5, 1, 0, 0);
  for (const [px, w, a] of [[520, 120, 0.04], [700, 34, 0.035], [1700, 180, 0.035]]) { x.fillStyle = `rgba(255,255,255,${a})`; x.fillRect(px, -40, w, H + 80); }
  x.restore();
  x.lineWidth = 22; x.strokeStyle = '#141416'; x.beginPath(); x.roundRect(0, 0, W, H, 44); x.stroke();
  x.lineWidth = 2; x.strokeStyle = 'rgba(214,214,212,0.55)'; x.beginPath(); x.roundRect(12, 12, W - 24, H - 24, 34); x.stroke();
  x.fillStyle = '#ff3b41'; x.beginPath(); x.arc(W - 62, H - 6, 2.6, 0, 7); x.fill();
  return c;
}
// the huge thing behind: a whale of grey mist with a row of dot "portholes" and a dot-matrix edge, facing right
function monsterCanvas() {
  const c = document.createElement('canvas'); c.width = 1560; c.height = 700; const x = c.getContext('2d');
  x.save(); x.scale(1, 1.16);
  const path = () => { x.beginPath(); x.moveTo(1510, 300); x.bezierCurveTo(1470, 150, 1180, 76, 850, 92); x.bezierCurveTo(590, 106, 390, 176, 262, 222);
    x.bezierCurveTo(180, 190, 110, 110, 86, 60); x.bezierCurveTo(52, 60, 36, 110, 70, 170); x.bezierCurveTo(110, 222, 150, 246, 196, 262);
    x.bezierCurveTo(140, 300, 60, 340, 44, 430); x.bezierCurveTo(70, 452, 190, 410, 280, 318); x.bezierCurveTo(450, 410, 730, 486, 1030, 470); x.bezierCurveTo(1280, 452, 1480, 400, 1510, 300); x.closePath(); };
  x.filter = 'blur(16px)';
  const g = x.createLinearGradient(0, 80, 0, 500); g.addColorStop(0, 'rgba(178,178,190,0.62)'); g.addColorStop(0.5, 'rgba(120,120,132,0.56)'); g.addColorStop(1, 'rgba(84,84,96,0.5)');
  x.fillStyle = g; path(); x.fill();
  x.save(); x.translate(1010, 468); x.rotate(0.5); x.fillStyle = 'rgba(110,110,122,0.55)'; x.beginPath(); x.ellipse(0, 26, 46, 104, 0, 0, 7); x.fill(); x.restore();
  x.filter = 'blur(2px)';
  for (let i = 0; i < 26; i++) { x.fillStyle = `rgba(255,255,255,${0.22 + 0.25 * Math.sin(i * 0.5) ** 2})`; x.beginPath(); x.arc(500 + i * 34, 300 - 34 * Math.sin((i / 25) * Math.PI), 5, 0, 7); x.fill(); }
  x.filter = 'blur(6px)'; x.fillStyle = 'rgba(10,10,12,0.75)'; x.beginPath(); x.ellipse(1330, 250, 26, 22, 0, 0, 7); x.fill();      // the hollow where the eye is
  x.restore();
  return c;
}
const waterline = (c, a) => { const x = c.getContext('2d'); const g = x.createLinearGradient(0, 0, 0, 60); g.addColorStop(0, `rgba(255,255,255,${0.05 * a})`); g.addColorStop(1, `rgba(255,255,255,${0.015 * a})`); x.fillStyle = g; x.fillRect(0, 0, W, 60); x.fillStyle = `rgba(230,230,226,${0.4 * a})`; x.fillRect(0, 59, W, 2); x.fillStyle = `rgba(255,255,255,${0.06 * a})`; x.fillRect(0, 61, W, 5); };

function lampGlow() {                       // the cone plus the lit strip of the lamp itself (the lamp sprite's strip is see-through glass)
  const c = glowCanvas({ color: '255,252,244', k: 0.85 }), x = c.getContext('2d');
  x.fillStyle = 'rgba(255,250,238,0.9)'; x.filter = 'blur(9px)'; x.beginPath(); x.roundRect(1146, 54, 228, 18, 9); x.fill();
  x.fillStyle = '#fffaf0'; x.filter = 'blur(1.5px)'; x.beginPath(); x.roundRect(1150, 57, 220, 12, 6); x.fill();
  return c;
}
// ---- 8. export -----------------------------------------------------------------------------------------------------------------
const day = { key: key.intensity, rim: rim.intensity, env: 1.0, spot: spot.intensity };
exportAll(st, {
  style: 'a', key, lightR: 38, aperture: 0.003, world, parts,
  canvases: { front: frontCanvas(), lamp_glow: lampGlow(), bubble: bubbleCanvas({ tint: '120,240,255', fill: 0.2 }), monster: monsterCanvas() },
  bgPost: (c) => { bloom(c, { threshold: 0.8, radius: 14, strength: 0.4 }); vignette(c, 0.2); waterline(c, 1); grain(c, 1.4); },
  night: (on) => { key.intensity = on ? 0.1 : day.key; rim.intensity = on ? 0.3 : day.rim; scene.environmentIntensity = on ? 0.18 : day.env; spot.intensity = on ? 0 : day.spot; nightLights.visible = on;
    wall.material.map = on ? wallNight : wallDay; wall.material.needsUpdate = true; dotsDay.visible = !on; dotsNight.visible = on; },
  partsMode: () => { spot.intensity = 0; },
  nightPost: (c) => { vignette(c, 0.3); waterline(c, 0.4); grain(c, 1.4); },
});
