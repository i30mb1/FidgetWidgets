// Fluff, style B "clay courtyard": a soft toy diorama of a June evening. A coral vacuum robot on a lavender path,
// poplars, panel houses with lit windows far away, fluff as glowing cotton.
// Run: python tools/run.py "style=b"  ->  b_modern.png (1560x780). Layout numbers are in frame units (see common.js).
import { THREE, Q, log, stage, accumulate, bloom, vignette, grain, rounded, save, done, limb, ball, rbox, shadows, rnd, toFrame, FW, FH, W, H, GROUND, TILT } from './common.js';
import { wy, robot, tuftSet, tuft, drift, stream, cottonBump, AIR, ROBOT_X } from './fluffkit.js';
import { exportParts } from './export.js';

const st = stage({ toneMapping: THREE.NeutralToneMapping || THREE.ACESFilmicToneMapping, exposure: 1.0 });
const { renderer, scene } = st;
const C = Math.cos(TILT);
scene.background = new THREE.Color(0x1d3f8f);
scene.fog = new THREE.Fog(0xf2a47c, 1250, 1950);

// ---- 1. light ------------------------------------------------------------------------------------------------------
function envmap() {
  const s = new THREE.Scene();
  const c = document.createElement('canvas'); c.width = 8; c.height = 256;
  const x = c.getContext('2d'), g = x.createLinearGradient(0, 0, 0, 256);
  g.addColorStop(0, '#2a4a9c'); g.addColorStop(0.42, '#6f8fd0'); g.addColorStop(0.52, '#ffc090'); g.addColorStop(0.6, '#4a6a70'); g.addColorStop(1, '#2a3a55');
  x.fillStyle = g; x.fillRect(0, 0, 8, 256);
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace;
  s.add(new THREE.Mesh(new THREE.SphereGeometry(60, 32, 16), new THREE.MeshBasicMaterial({ map: t, side: THREE.BackSide })));
  const box = (w, h, pos, col, k) => { const m = new THREE.MeshBasicMaterial({ side: THREE.DoubleSide }); m.color.set(col).multiplyScalar(k); const p = new THREE.Mesh(new THREE.PlaneGeometry(w, h), m); p.position.set(...pos); p.lookAt(0, 0, 0); s.add(p); };
  box(22, 14, [-12, 14, 12], 0xffe2c0, 5);        // warm softbox, front left top
  box(4, 14, [20, 6, -6], 0xff9a70, 5);           // orange rim, right behind
  box(18, 4, [0, 3, -20], 0xffc08a, 4);           // the horizon glow behind
  const pm = new THREE.PMREMGenerator(renderer); const rt = pm.fromScene(s, 0.04); pm.dispose(); return rt.texture;
}
scene.environment = envmap();
scene.environmentIntensity = 0.8;

const key = new THREE.DirectionalLight(0xffdfb8, 3.0);
key.position.set(FW / 2 - 300, 540, 400); key.target.position.set(FW / 2, 0, -30);
key.castShadow = true; key.shadow.mapSize.set(4096, 4096);
Object.assign(key.shadow.camera, { left: -420, right: 420, top: 340, bottom: -340, near: 50, far: 2000 });
key.shadow.bias = -0.0004; key.shadow.normalBias = 0.3;
scene.add(key, key.target);
const rim = new THREE.DirectionalLight(0xff8a5a, 1.7); rim.position.set(-260, 240, -520); rim.target.position.set(260, 30, 0); scene.add(rim, rim.target);
scene.add(new THREE.HemisphereLight(0x8fb0ff, 0x4a5a3a, 0.85));

// ---- 2. clay ---------------------------------------------------------------------------------------------------------
const bump = (() => {
  const c = document.createElement('canvas'); c.width = c.height = 256; const x = c.getContext('2d'), r = rnd(11);
  x.fillStyle = '#808080'; x.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 900; i++) { const v = r() < 0.5 ? 255 : 0, R = 3 + r() * 14, px = r() * 256, py = r() * 256; for (const [ox, oy] of [[0, 0], [256, 0], [0, 256], [-256, 0], [0, -256]]) { const g = x.createRadialGradient(px + ox, py + oy, 0, px + ox, py + oy, R); g.addColorStop(0, `rgba(${v},${v},${v},0.16)`); g.addColorStop(1, `rgba(${v},${v},${v},0)`); x.fillStyle = g; x.fillRect(px + ox - R, py + oy - R, R * 2, R * 2); } }
  const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(3, 2); return t;
})();
const clay = (color, o = {}) => new THREE.MeshPhysicalMaterial({ color, roughness: 0.72, sheen: 0.7, sheenRoughness: 0.5, sheenColor: new THREE.Color(color).lerp(new THREE.Color(0xffffff), 0.45), bumpMap: bump, bumpScale: 0.5, ...o });
const M = {
  coral: clay(0xff5a3c, { sheen: 0.4, roughness: 0.5, clearcoat: 0.5, clearcoatRoughness: 0.35 }), cream: clay(0xfff0dc, { emissive: 0xfff0dc, emissiveIntensity: 0.06 }),
  navy: clay(0x27285c), face: clay(0xfff1e0, { emissive: 0xfff1e0, emissiveIntensity: 0.1 }),
  eye: new THREE.MeshPhysicalMaterial({ color: 0x1a1030, roughness: 0.15, clearcoat: 1 }), eyeHi: new THREE.MeshBasicMaterial({ color: 0xffffff }), cheek: clay(0xff9a9a),
  teal: clay(0x1fb5ac, { sheen: 0.3 }), tealLight: clay(0x8fe6dc), yellow: clay(0xffc22e, { emissive: 0xffb020, emissiveIntensity: 0.25, side: THREE.DoubleSide }), dark: new THREE.MeshBasicMaterial({ color: 0x2a1a3a }),
  tip: new THREE.MeshBasicMaterial({ color: 0xffe08a, fog: false }),
  glass: new THREE.MeshPhysicalMaterial({ color: 0xdff4ff, roughness: 0.06, transparent: true, opacity: 0.36, depthWrite: false, clearcoat: 1, clearcoatRoughness: 0.04, side: THREE.DoubleSide, envMapIntensity: 1.8 }),
  fluff: new THREE.MeshPhysicalMaterial({ color: 0xb6b0b4, roughness: 1, sheen: 0.5, sheenRoughness: 0.9, sheenColor: 0xffffff, emissive: 0xfff2e0, emissiveIntensity: 0.06 }),
  seed: clay(0x9a6a34),
  path: clay(0x565aa6, { sheen: 0.3 }), kerb: clay(0xb9b4e6), soil: clay(0x34326e), soil2: clay(0x47458c), stone: clay(0x6f6cc0),
  grass: clay(0x2fae62, { sheen: 0.25 }), grassDark: clay(0x1f8a5a, { sheen: 0.25 }), grassLight: clay(0x7fd05a),
  trunk: clay(0x7a5a66), pop1: clay(0x2e9e5e), pop2: clay(0x1f7f64), pop3: clay(0x4fb85a), popFar1: clay(0x2a7f70), popFar2: clay(0x3d9068),
  house1: clay(0x8f96dc), house2: clay(0xa9a2e6), house3: clay(0x7fa6dc), roof: clay(0x5f5aa8), hedge1: clay(0x1c7a52, { sheen: 0.25 }), hedge2: clay(0x23895a, { sheen: 0.25 }),
  win: new THREE.MeshBasicMaterial({ color: 0xffe9a0, fog: false }), winOff: new THREE.MeshBasicMaterial({ color: 0x7f6fb0 }),
  wood: clay(0xf2a23c), post: clay(0x2f3f7a), lamp: new THREE.MeshBasicMaterial({ color: 0xfff0b8, fog: false }),
  cloud: clay(0xffd9c8, { emissive: 0xffb0a0, emissiveIntensity: 0.3 }), white: clay(0xfff6ee), dandelion: clay(0xffd22e, { emissive: 0xffc020, emissiveIntensity: 0.3 }),
  line: new THREE.MeshBasicMaterial({ color: 0xffffff, transparent: true, opacity: 0.5, depthWrite: false, fog: false }),
};
const world = new THREE.Group(); scene.add(world);

// ---- 3. sky ------------------------------------------------------------------------------------------------------------
{
  const Z = -345;
  const c = document.createElement('canvas'); c.width = 1040; c.height = 520; const x = c.getContext('2d');
  const g = x.createLinearGradient(0, 0, 0, 520);
  g.addColorStop(0, '#16327e'); g.addColorStop(0.25, '#2f58ac'); g.addColorStop(0.45, '#6f86cc'); g.addColorStop(0.58, '#e8a0a8'); g.addColorStop(0.7, '#ffb884'); g.addColorStop(1, '#ffc890');
  x.fillStyle = g; x.fillRect(0, 0, 1040, 520);
  const sun = [150 * 2, 150 * 2];
  const h = x.createRadialGradient(sun[0], sun[1], 0, sun[0], sun[1], 330);
  h.addColorStop(0, 'rgba(255,236,180,0.9)'); h.addColorStop(0.25, 'rgba(255,190,130,0.5)'); h.addColorStop(1, 'rgba(255,150,120,0)');
  x.fillStyle = h; x.fillRect(0, 0, 1040, 520);
  { const d = x.createRadialGradient(sun[0], sun[1] - 8, 0, sun[0], sun[1], 50); d.addColorStop(0, '#fff8dc'); d.addColorStop(0.8, '#ffe6a8'); d.addColorStop(0.96, '#ffd098'); d.addColorStop(1, 'rgba(255,200,150,0)'); x.fillStyle = d; x.beginPath(); x.arc(sun[0], sun[1], 50, 0, 7); x.fill(); }
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace;
  const sky = new THREE.Mesh(new THREE.PlaneGeometry(FW + 60, (FH + 60) / C), new THREE.MeshBasicMaterial({ map: t, fog: false, toneMapped: false }));
  sky.position.set(FW / 2, wy(FH / 2, Z), Z); world.add(sky);
  const cloud = (fx, fy, s, z = -300) => { const g = new THREE.Group(); for (const [dx, dy, rr] of [[-15, 0, 8], [-5, 4, 11], [7, 5, 12.5], [19, 0, 8.5], [1, -2, 10], [-25, -2, 5], [28, -2, 5]]) g.add(ball([dx, dy, 0], rr, M.cloud, 1, 0.8, 1)); g.scale.setScalar(s); g.position.set(fx, wy(fy, z), z); world.add(g); };
  cloud(250, 58, 0.9); cloud(60, 96, 0.55); cloud(436, 92, 0.5);
}

// ---- 4. far: panel houses; middle: poplars, a lamp, a bench ----------------------------------------------------------------
{
  const r = rnd(8);
  const house = (fx, top, w, mat, z = -300) => {
    const y0 = wy(216, z), h = wy(top, z) - y0, g = new THREE.Group();
    const b = rbox(w, h, 40, 4, mat); b.position.y = h / 2; g.add(b);
    const rf = rbox(w + 5, 4, 44, 2, M.roof); rf.position.y = h + 1; g.add(rf);
    const cols = Math.floor((w - 10) / 11), rows = Math.floor((h - 34) / 12);
    for (let i = 0; i < cols; i++) for (let j = 0; j < rows; j++) { const wn = rbox(6, 7, 1.2, 1.2, r() < 0.42 ? M.win : M.winOff); wn.position.set(-((cols - 1) * 11) / 2 + i * 11, h - 12 - j * 12, 20.2); g.add(wn); }
    g.position.set(fx, y0, z); shadows(g, false, true); world.add(g);
  };
  house(52, 116, 78, M.house1); house(150, 136, 62, M.house2); house(336, 128, 70, M.house3); house(418, 142, 56, M.house2); house(494, 110, 76, M.house1);
  // poplars: tall, narrow, stacked soft balls
  const poplar = (fx, top, r0, mat, z) => {
    const g = new THREE.Group(), base = wy(214, z), yTop = wy(top, z), hgt = yTop - base;
    g.add(limb([0, base, 0], [0, base + hgt * 0.45, 0], r0 * 0.2, M.trunk, r0 * 0.13));
    const n = 5; for (let i = 0; i < n; i++) { const u = i / (n - 1), rr = r0 * (1 - 0.62 * u) * (i === 0 ? 0.86 : 1); g.add(ball([(i % 2 ? 1 : -1) * r0 * 0.1, base + hgt * (0.3 + 0.62 * u) , (i % 2) * 2], rr, mat, 1, 1.25, 1)); }
    g.position.set(fx, 0, z); shadows(g); world.add(g);
  };
  poplar(18, 96, 15, M.popFar1, -170); poplar(100, 116, 12, M.popFar2, -170); poplar(196, 104, 14, M.popFar1, -170); poplar(282, 120, 12, M.popFar2, -170); poplar(378, 100, 15, M.popFar1, -170); poplar(462, 118, 12, M.popFar2, -170); poplar(528, 104, 14, M.popFar1, -170);
  poplar(-6, 112, 15, M.pop1, -100); poplar(54, 88, 17, M.pop2, -100); poplar(136, 124, 12, M.pop3, -100); poplar(236, 98, 16, M.pop1, -100); poplar(322, 126, 12, M.pop3, -100); poplar(424, 92, 17, M.pop2, -100); poplar(500, 122, 13, M.pop1, -100);
  // a clipped hedge along the back of the lawn: one calm dark-green band behind the robot, wherever it stops
  { const z = -68, rr = rnd(5);
    for (let fx = -30; fx < FW + 40; fx += 10) { const R = 17 + rr() * 4, b = ball([fx + rr() * 4, wy(153 + rr() * 5, z) - R * 0.9, z + rr() * 4], R, rr() < 0.5 ? M.hedge1 : M.hedge2, 1.1, 0.9, 0.8); shadows(b); world.add(b); }
    const slab = rbox(FW + 120, wy(176, z), 10, 4, M.hedge1); slab.position.set(FW / 2, wy(176, z) / 2, z - 4); shadows(slab); world.add(slab); }
  // lamp post behind the drifts
  { const x = 372, z = -50, hgt = 86, g = new THREE.Group();
    g.add(limb([0, 0, 0], [0, hgt, 0], 1.5, M.post, 1.1)); g.add(ball([0, 1, 0], 3.4, M.post, 1, 0.6, 1));
    g.add(ball([0, hgt + 5, 0], 5.6, M.lamp)); g.add(ball([0, hgt + 10.4, 0], 3.6, M.post, 1.1, 0.45, 1.1));
    g.position.set(x, 0, z); shadows(g); g.children[2].castShadow = false; world.add(g);
    const l = new THREE.PointLight(0xffd080, 9000, 220, 2); l.position.set(x, hgt, z + 16); scene.add(l); }
  // bench behind the robot
  { const x = 86, z = -42, g = new THREE.Group();
    for (const dz of [-4.4, 0, 4.4]) g.add(limb([-25, 12.6, dz], [25, 12.6, dz], 1.7, M.wood));
    for (const dy of [18.6, 23.4]) g.add(limb([-25, dy, -7], [25, dy, -7], 1.8, M.wood));
    for (const dx of [-19, 19]) { g.add(limb([dx, 0, 5], [dx, 11.4, 5], 1.3, M.cream)); g.add(limb([dx, 0, -7], [dx, 24, -7], 1.3, M.cream)); g.add(limb([dx, 11, 5], [dx, 11, -7], 1.3, M.cream)); }
    g.position.set(x, 1.6, z); shadows(g); world.add(g); }
}

// ---- 5. the ground: a lavender path with a kerb, a lawn behind it ------------------------------------------------------------
{
  const ZB = -66, ZG = -26, ZF = 26, L = 720, r = rnd(21);
  const top = new THREE.Mesh(new THREE.PlaneGeometry(L, ZF - ZB), M.path); top.rotation.x = -Math.PI / 2; top.position.set(FW / 2, 0, (ZF + ZB) / 2); top.receiveShadow = true; world.add(top);
  const lawn = rbox(L, 3.2, ZG - ZB + 6, 1.6, M.grass); lawn.position.set(FW / 2, 0.2, (ZG + ZB) / 2 - 3); shadows(lawn, true, true); world.add(lawn);
  const lip = new THREE.Mesh(new THREE.CylinderGeometry(3.4, 3.4, L, 24), M.kerb); lip.rotation.z = Math.PI / 2; lip.position.set(FW / 2, -3.3, ZF - 3.2); lip.receiveShadow = true; world.add(lip);
  for (let fx = -30; fx < FW + 30; fx += 43) { const j = new THREE.Mesh(new THREE.TorusGeometry(3.45, 0.35, 8, 24), M.soil2); j.rotation.y = Math.PI / 2; j.position.set(fx + 9, -3.3, ZF - 3.2); world.add(j); }
  const soil = new THREE.Mesh(new THREE.PlaneGeometry(L, 90), M.soil); soil.position.set(FW / 2, -48, ZF - 4); soil.receiveShadow = true; world.add(soil);
  const band = limb([-60, -31, ZF - 4.6], [FW + 60, -31, ZF - 4.6], 5, M.soil2); band.scale.z = 0.25; shadows(band, false, true); world.add(band);
  for (let i = 0; i < 26; i++) { const fx = -10 + r() * (FW + 20), y = -15 - r() * 32, rr = 1.6 + r() * 3.0; const p = ball([fx, y, ZF - 4.2], rr, r() < 0.14 ? M.kerb : M.stone, 1.15, 0.9, 0.5); shadows(p, true, true); world.add(p); }
  // lawn: tufts of grass, bushes, dandelions (yellow, and a couple gone white)
  for (let i = 0; i < 46; i++) {
    const fx = -10 + r() * (FW + 20), z = -62 + r() * 32, k = r();
    if (fx > 54 && fx < 118 && z > -52) continue;                 // the bench
    if (k < 0.2) { const b = ball([fx, 3, z], 5 + r() * 4, M.grassDark, 1.25, 0.8, 1); shadows(b); world.add(b); }
    else if (k < 0.66) { for (let j = -1; j <= 1; j++) { const t = limb([fx + j * 1.6, 1.6, z], [fx + j * 3.2, 7 + r() * 3, z], 1.1, j ? M.grassDark : M.grassLight, 0.5); shadows(t); world.add(t); } }
    else { const s = limb([fx, 1.6, z], [fx, 7.4, z], 0.5, M.grassDark); const f = ball([fx, 8.4, z], 2.0, M.dandelion, 1, 0.7, 1); shadows(s); shadows(f); world.add(s, f); }
  }
}

// ---- 6. the robot, the fluff -----------------------------------------------------------------------------------------------
const RM = { body: M.coral, trim: M.cream, tire: M.navy, hub: M.cream, glass: M.glass, visor: M.face, eye: M.eye, eyeHi: M.eyeHi, cheek: M.cheek, hose: M.teal, ring: M.tealLight, accent: M.yellow, dark: M.dark, mark: M.teal, fluff: M.fluff, tip: M.tip };
const bot = robot(RM);
bot.position.set(ROBOT_X, 0, 0); bot.userData.fill.scale.y = 0.58; scene.add(bot);
const live = new THREE.Group(); scene.add(live);          // the fluff of the still: not part of bg.png
const TUFT = { cotton: 1.0, fibres: 70, seedColor: '#9a6a30', core: 0.9 };
const tufts = tuftSet(TUFT);
live.add(drift({ mat: M.fluff, mats: tufts, seedMat: M.seed, tint: 0xf2ece6 }));
live.add(stream({ mats: tufts, lineMat: M.line }));
AIR.forEach(([fx, fy, z, rad], i) => live.add(tuft(tufts, i, [fx, wy(fy, z), z], rad * 1.05, { opacity: z < -60 ? 0.85 : 1, tint: 0xfffaf0 })));

// ---- 7. label and gauge ------------------------------------------------------------------------------------------------------
function hud(c) {
  const x = c.getContext('2d');
  x.textBaseline = 'alphabetic'; x.textAlign = 'left';
  x.shadowColor = 'rgba(16,30,90,0.55)'; x.shadowBlur = 10; x.shadowOffsetY = 3;
  x.font = '600 38px Montserrat, "Segoe UI", Arial'; x.fillStyle = 'rgba(255,255,255,0.8)'; x.fillText('собрано', 88, 104);
  const wl = x.measureText('собрано ').width;
  x.font = '800 38px Montserrat, "Segoe UI", Arial'; x.fillStyle = '#ffd24a'; x.fillText('128', 88 + wl + 4, 104);
  // tank gauge: a pill, filled to the level of the tank
  const gx = 88, gy = 124, gw = 250, gh = 16, k = 0.58;
  x.fillStyle = 'rgba(255,255,255,0.26)'; x.beginPath(); x.roundRect(gx, gy, gw, gh, gh / 2); x.fill();
  x.shadowColor = 'transparent';
  x.fillStyle = '#ffffff'; x.beginPath(); x.roundRect(gx, gy, gw * k, gh, gh / 2); x.fill();
}

// ---- 8. render ---------------------------------------------------------------------------------------------------------------
const cb = cottonBump(), hm = (c) => new THREE.MeshPhysicalMaterial({ color: c, roughness: 1, sheen: 0.4, sheenRoughness: 0.9, sheenColor: 0xffffff, bumpMap: cb, bumpScale: 0.7, emissive: 0xdfe6ff, emissiveIntensity: 0.14 });
const post = (c) => { bloom(c, { threshold: 0.82, radius: 16, strength: 0.45 }); vignette(c, 0.26); };
(async () => {
  await Promise.all([document.fonts.load('800 38px Montserrat'), document.fonts.load('600 38px Montserrat')]).catch(() => {});
  if (Q.get('part') === 'export') return exportParts(st, { style: 'b', key, lightR: 60, aperture: 0.0062, world, live, bot, M: RM, heapMat: [hm(0xdcdcdc), hm(0xc8c8d6), hm(0xaeb0d0)], tufts, seedMat: M.seed, tint: 0xf2ece6,
    tuftOpts: TUFT, postBg: (c) => { post(c); grain(c, 1.4); }, hud });
  const c = accumulate(st, { key, lightR: 60, aperture: +(Q.get('ap') || 0.0062) });
  bloom(c, { threshold: 0.82, radius: 16, strength: 0.45 });
  vignette(c, 0.26);
  hud(c);
  grain(c, 1.4);
  await save('b_modern.png', rounded(c));
  await done();
})();
