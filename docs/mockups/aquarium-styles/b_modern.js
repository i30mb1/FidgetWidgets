// Aquarium, style B "clay reef": bright juicy underwater colours, soft clay fish with big eyes, coral plants, light rays
// from the top, the far wall out of focus. Run: python tools/export.py b
import { THREE, Q, log, stage, accumulate, bloom, vignette, grain, save, done, limb, ball, rbox, shadows, rnd, FW, FH, W, H, GROUND, TILT } from './common.js';
import { wy, fish, chest, snail, plantRibbons, plantCoral, lamp, heart, food, bubbleCanvas, monsterCanvas, glowCanvas, irisTexture } from './aquakit.js';
import { exportAll } from './export.js';

const st = stage({ toneMapping: THREE.NeutralToneMapping || THREE.ACESFilmicToneMapping, exposure: 1.0 });
const { renderer, scene } = st;
const C = Math.cos(TILT);
scene.background = new THREE.Color(0x1a6fc0);
const FOG_DAY = new THREE.Color(0x2aa6d8), FOG_NIGHT = new THREE.Color(0x0c1f52);
scene.fog = new THREE.Fog(FOG_DAY.getHex(), 1235, 1700);

// ---- 1. light ------------------------------------------------------------------------------------------------------
function envmap() {
  const s = new THREE.Scene();
  const c = document.createElement('canvas'); c.width = 8; c.height = 256;
  const x = c.getContext('2d'), g = x.createLinearGradient(0, 0, 0, 256);
  g.addColorStop(0, '#c8f4ff'); g.addColorStop(0.4, '#48b8e8'); g.addColorStop(0.6, '#2a78c0'); g.addColorStop(1, '#e8c890');
  x.fillStyle = g; x.fillRect(0, 0, 8, 256);
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace;
  s.add(new THREE.Mesh(new THREE.SphereGeometry(60, 32, 16), new THREE.MeshBasicMaterial({ map: t, side: THREE.BackSide })));
  const box = (w, h, pos, col, k) => { const m = new THREE.MeshBasicMaterial({ side: THREE.DoubleSide }); m.color.set(col).multiplyScalar(k); const p = new THREE.Mesh(new THREE.PlaneGeometry(w, h), m); p.position.set(...pos); p.lookAt(0, 0, 0); s.add(p); };
  box(24, 14, [6, 16, 10], 0xffffff, 5); box(4, 14, [-20, 6, -4], 0x9fe8ff, 4);
  const pm = new THREE.PMREMGenerator(renderer); const rt = pm.fromScene(s, 0.04); pm.dispose(); return rt.texture;
}
scene.environment = envmap();
scene.environmentIntensity = 0.8;
const key = new THREE.DirectionalLight(0xfff4dc, 2.7);
key.position.set(FW / 2 + 140, 620, 360); key.target.position.set(FW / 2, 0, -30);
key.castShadow = true; key.shadow.mapSize.set(4096, 4096);
Object.assign(key.shadow.camera, { left: -420, right: 420, top: 340, bottom: -340, near: 50, far: 2000 });
key.shadow.bias = -0.0004; key.shadow.normalBias = 0.3;
scene.add(key, key.target);
const rim = new THREE.DirectionalLight(0x7fe0ff, 1.3); rim.position.set(-260, 300, -520); rim.target.position.set(260, 30, 0); scene.add(rim, rim.target);
const hemi = new THREE.HemisphereLight(0xa8ecff, 0xe8c080, 0.8); scene.add(hemi);

// ---- 2. clay ---------------------------------------------------------------------------------------------------------
const bump = (() => {
  const c = document.createElement('canvas'); c.width = c.height = 256; const x = c.getContext('2d'), r = rnd(11);
  x.fillStyle = '#808080'; x.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 900; i++) { const v = r() < 0.5 ? 255 : 0, R = 3 + r() * 14, px = r() * 256, py = r() * 256; for (const [ox, oy] of [[0, 0], [256, 0], [0, 256], [-256, 0], [0, -256]]) { const g = x.createRadialGradient(px + ox, py + oy, 0, px + ox, py + oy, R); g.addColorStop(0, `rgba(${v},${v},${v},0.16)`); g.addColorStop(1, `rgba(${v},${v},${v},0)`); x.fillStyle = g; x.fillRect(px + ox - R, py + oy - R, R * 2, R * 2); } }
  const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(3, 2); return t;
})();
const clay = (color, o = {}) => new THREE.MeshPhysicalMaterial({ color, roughness: 0.7, sheen: 0.7, sheenRoughness: 0.5, sheenColor: new THREE.Color(color).lerp(new THREE.Color(0xffffff), 0.45), bumpMap: bump, bumpScale: 0.4, ...o });
const lit = (color, k = 0.16, o = {}) => clay(color, { emissive: color, emissiveIntensity: k, ...o });      // things that must read in the night too
const basic = (color, o = {}) => new THREE.MeshBasicMaterial({ color, ...o });
const M = {
  eyeW: lit(0xffffff, 0.35, { roughness: 0.4 }), pupil: new THREE.MeshPhysicalMaterial({ color: 0x1a1030, roughness: 0.15, clearcoat: 1 }), hi: basic(0xffffff), lip: lit(0xff8f9f),
  sand: clay(0xf4dca2), sandDark: clay(0xd9b878), sandFace: clay(0xe6c88a), pebble: clay(0xb9a6e0), pebble2: clay(0xff9a8a), shell: clay(0xfff3e0),
  rockFar: clay(0x3a5fb8, { fog: true }), rockMid: clay(0x5a4ac0), farCoral: clay(0xc060c8), farCoral2: clay(0x2fb8a8), farTip: clay(0xffa0d8),
};
const world = new THREE.Group(); scene.add(world);

// ---- 3. back wall: water, lit from the top ---------------------------------------------------------------------------------
const wallMat = (() => {
  const c = document.createElement('canvas'); c.width = 1040; c.height = 520; const x = c.getContext('2d'), r = rnd(3);
  const g = x.createLinearGradient(0, 0, 0, 520); g.addColorStop(0, '#7fe6f2'); g.addColorStop(0.2, '#3cc4e6'); g.addColorStop(0.55, '#1c8ed2'); g.addColorStop(1, '#1b52a8');
  x.fillStyle = g; x.fillRect(0, 0, 1040, 520);
  for (let i = 0; i < 26; i++) { const px = r() * 1040, py = r() * 420, R = 60 + r() * 140; const h = x.createRadialGradient(px, py, 0, px, py, R); h.addColorStop(0, `rgba(${r() < 0.5 ? '160,240,255' : '20,60,160'},0.12)`); h.addColorStop(1, 'rgba(0,0,0,0)'); x.fillStyle = h; x.fillRect(px - R, py - R, 2 * R, 2 * R); }
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace;
  return new THREE.MeshBasicMaterial({ map: t, fog: false, toneMapped: false });
})();
{ const Z = -345, wall = new THREE.Mesh(new THREE.PlaneGeometry(FW + 60, (FH + 60) / C), wallMat); wall.position.set(FW / 2, wy(FH / 2, Z), Z); world.add(wall); }

// ---- 4. far rocks and corals (out of focus) ---------------------------------------------------------------------------------
{
  const rock = (fx, top, rx, z, mat) => { const y0 = wy(206, z), h = wy(top, z) - y0; const m = ball([fx, y0 + h * 0.3, z], 1, mat, rx, h * 0.7, rx * 0.7); shadows(m); world.add(m); };
  rock(20, 132, 60, -250, M.rockFar); rock(150, 160, 44, -230, M.rockFar); rock(330, 150, 54, -260, M.rockFar); rock(480, 124, 70, -250, M.rockFar);
  rock(84, 170, 36, -150, M.rockMid); rock(232, 178, 30, -140, M.rockMid); rock(392, 172, 40, -150, M.rockMid); rock(516, 164, 34, -140, M.rockMid);
  const arch = new THREE.Mesh(new THREE.TorusGeometry(32, 9, 20, 48, Math.PI), M.rockMid); arch.position.set(306, wy(202, -160), -160); arch.scale.y = 1.2; shadows(arch); world.add(arch);
  const far = (fx, z, s, m, seed) => { const p = plantCoral({ stem: m[0], tip: m[1] }, 70, seed); p.scale.setScalar(s); p.position.set(fx, wy(203, z), z); world.add(p); };
  far(52, -120, 0.9, [M.farCoral, M.farTip], 2); far(196, -110, 0.7, [M.farCoral2, M.sand], 9); far(360, -120, 0.8, [M.farCoral, M.farTip], 14); far(486, -105, 0.9, [M.farCoral2, M.sand], 21);
  const rb = (fx, z, h, seed) => { const p = plantRibbons({ leaf: M.farCoral2, leaf2: clay(0x3f9a50) }, h, seed); p.position.set(fx, wy(203, z), z); world.add(p); };
  rb(120, -100, 70, 4); rb(270, -110, 56, 6); rb(428, -100, 76, 8);
}

// ---- 5. sand: a soft bed, its cut front with pebbles and shells --------------------------------------------------------------
{
  const ZB = -86, ZF = 26, L = 640, r = rnd(21);
  const top = new THREE.Mesh(new THREE.PlaneGeometry(L, ZF - ZB), M.sand); top.rotation.x = -Math.PI / 2; top.position.set(FW / 2, -0.6, (ZF + ZB) / 2); top.receiveShadow = true; world.add(top);
  for (let i = 0; i < 46; i++) { const b = ball([r() * (FW + 40) - 20, -0.8, ZB + 6 + r() * (ZF - ZB - 30)], 1, M.sand, 14 + r() * 18, 1.0 + r() * 1.2, 6 + r() * 8); b.receiveShadow = true; world.add(b); }
  for (let fx = -30; fx < FW + 40; fx += 26) { const b = ball([fx + r() * 10, wy(197, ZB) - 6, ZB], 1, M.sandDark, 26, 7 + r() * 4, 10); b.receiveShadow = true; world.add(b); }
  const lip = new THREE.Mesh(new THREE.CylinderGeometry(3.2, 3.2, L, 24), M.sand); lip.rotation.z = Math.PI / 2; lip.position.set(FW / 2, -3.8, ZF - 3.0); lip.receiveShadow = true; world.add(lip);
  const face = new THREE.Mesh(new THREE.PlaneGeometry(L, 70), M.sandFace); face.position.set(FW / 2, -38, ZF - 3.6); face.receiveShadow = true; world.add(face);
  const band = limb([-60, -30, ZF - 4.2], [FW + 60, -30, ZF - 4.2], 6, M.sandDark); band.scale.z = 0.2; shadows(band, false, true); world.add(band);
  for (let i = 0; i < 34; i++) { const fx = -10 + r() * (FW + 20), y = -11 - r() * 34, rr = 1.6 + r() * 3.0, k = r(); const p = ball([fx, y, ZF - 3.6], rr, k < 0.5 ? M.pebble : k < 0.75 ? M.pebble2 : M.shell, 1.2, 0.9, 0.5); shadows(p, true, true); world.add(p); }
  for (let i = 0; i < 14; i++) { const p = ball([r() * FW, 0.4, -60 + r() * 80], 1.6 + r() * 2, r() < 0.5 ? M.pebble : M.shell, 1.2, 0.6, 1); shadows(p); world.add(p); }
}
const nightLights = new THREE.Group(); nightLights.visible = false; world.add(nightLights);
for (const [x, col] of [[70, 0x40e0ff], [250, 0x80ffd0], [450, 0x60b0ff]]) { const l = new THREE.PointLight(col, 2600, 170, 2); l.position.set(x, 16, -20); nightLights.add(l); }

// ---- 6. the things the game moves ---------------------------------------------------------------------------------------------
const parts = [];
const add = (name, obj, pts, samples) => parts.push({ name, obj, pts, samples });
const eyeM = { eyeW: M.eyeW, pupil: M.pupil, hi: M.hi, lip: M.lip };
const FM = [
  { ...eyeM, body: lit(0xffc61a), belly: lit(0xfff2c0, 0.3), fin: lit(0xff9224), mark: clay(0xd9641a) },
  { ...eyeM, body: lit(0x8a4fe6), belly: lit(0xe6d4ff, 0.3), fin: lit(0xc49cff, 0.2), mark: lit(0xffd22e, 0.3) },
  { ...eyeM, body: lit(0xfff6ea, 0.3), belly: lit(0xfff6ea, 0.3), fin: lit(0xffd22e, 0.2), mark: clay(0x2a2466) },
  { ...eyeM, body: lit(0xff4a1c), belly: lit(0xff8a4a, 0.25), fin: lit(0xff7a2a, 0.2), mark: lit(0xffffff, 0.35) },
];
FM.forEach((m, i) => {
  const f = fish(i + 1, m); f.position.set(260, wy(110, 0), 0); scene.add(f);
  add(`fish${i + 1}_body`, f.userData.body, { c: f.userData.pts.c, m: f.userData.pts.m, p: f.userData.pts.p }); add(`fish${i + 1}_tail`, f.userData.tail, { p: [0, 0, 0] });
});
{ const c = chest({ wood: clay(0xa85a2a), band: lit(0xffc83a, 0.2), lock: lit(0xffe27a, 0.3), gold: lit(0xffd22e, 0.5, { roughness: 0.35, clearcoat: 0.6 }), dark: basic(0x3a1a10) }); c.position.set(285, 0, 0); scene.add(c);
  add('chest_base', c.userData.base, { b: [0, 0, 0] }); add('chest_lid', c.userData.lid, { h: [0, 0, 0] }); }
{ const s = snail({ skin: lit(0xb48cff), shell: lit(0xff5a4a), spiral: lit(0xffe6c8, 0.3), eyeW: M.eyeW, pupil: M.pupil, hi: M.hi }); s.position.set(100, 0, 0); scene.add(s);
  add('snail_body', s.userData.body, {}); add('snail_shell', s.userData.shell, { b: s.userData.pts.b }); }
{ const p = plantRibbons({ leaf: lit(0x4fd03a, 0.12), leaf2: lit(0x1fae5a, 0.12), base: M.sand }, 104); p.position.set(150, 0, 0); scene.add(p); add('plant_a', p, p.userData.pts, 48);
  const q = plantCoral({ stem: lit(0xff4f96, 0.14), tip: lit(0xffc2dc, 0.3), base: M.sand }, 80); q.position.set(440, 0, 0); scene.add(q); add('plant_b', q, q.userData.pts, 48); }
{ const l = lamp({ shell: clay(0xff5a3c, { roughness: 0.5, clearcoat: 0.5, clearcoatRoughness: 0.3 }), glow: basic(0xfff3c0), rod: clay(0xfff0dc), dot: basic(0xffe08a) }); l.position.set(420, wy(15, 0), 0); scene.add(l); add('lamp', l, {}); }
{ const h = heart({ heart: lit(0xff3360, 0.3, { roughness: 0.4, clearcoat: 0.6 }), hi: M.hi }); h.position.set(260, 100, 0); scene.add(h); add('heart', h, {});
  const f = food({ food: lit(0xd9822b, 0.2), food2: lit(0xf0a84a, 0.2) }); f.position.set(260, 100, 0); scene.add(f); add('food', f, {}); }
// the eye: a clay eyeball in heavy lids, an amber iris with a slit pupil under a wet cornea
{ const g = new THREE.Group(), e = new THREE.Group(), R = 58;
  const skin = clay(0x1f5a78, { bumpScale: 1.2 }), skin2 = clay(0x2f7a94, { bumpScale: 1.2 });
  const ring = new THREE.Mesh(new THREE.TorusGeometry(R + 5, 16, 28, 96), skin); ring.scale.z = 0.8; ring.position.z = -4; e.add(ring);
  e.add(ball([0, 0, -8], R, clay(0xfff4e2, { roughness: 0.35, clearcoat: 0.8, clearcoatRoughness: 0.15, bumpScale: 0.1 }), 1, 1, 0.5));
  const iris = new THREE.Mesh(new THREE.CircleGeometry(41, 96), new THREE.MeshPhysicalMaterial({ map: irisTexture(), roughness: 0.4, emissive: 0xffffff, emissiveMap: null, emissiveIntensity: 0 })); iris.position.z = 21.6; e.add(iris);
  const irisRim = new THREE.Mesh(new THREE.TorusGeometry(41, 1.6, 10, 96), clay(0x3a1204)); irisRim.position.z = 21.2; e.add(irisRim);
  e.add(ball([0, 0, 4], 45, new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: 0.03, transparent: true, opacity: 0.16, depthWrite: false, clearcoat: 1, clearcoatRoughness: 0.02, envMapIntensity: 2.4 }), 1, 1, 0.56));
  { const u = ball([0, 62, 8], 1, skin2, 76, 31, 24); u.rotation.z = -0.07; e.add(u); const l = ball([0, -70, 6], 1, skin2, 72, 24, 22); l.rotation.z = 0.04; e.add(l); }
  const r = rnd(6); for (let i = 0; i < 18; i++) { const a = r() * Math.PI * 2, d = R + 4 + r() * 12; e.add(ball([Math.cos(a) * d, Math.sin(a) * d, 6 + r() * 6], 2.4 + r() * 3.4, skin2, 1, 1, 0.6)); }
  const hl = new THREE.MeshBasicMaterial({ color: 0xffffff, transparent: true, opacity: 0.92, depthWrite: false });
  { const a = ball([-17, 15, 30.5], 1, hl, 10.5, 6.5, 0.3); a.rotation.z = 0.6; e.add(a); e.add(ball([15, -15, 29.5], 1, hl, 3.4, 3.4, 0.3)); }
  e.rotation.x = -TILT; g.add(e); shadows(g, true, true); g.position.set(260, wy(125, 0), 0); scene.add(g); add('eye', g, {}, 64); }

// ---- 7. drawn: glass, light, bubble, the monster ---------------------------------------------------------------------------------
function frontCanvas() {
  const c = document.createElement('canvas'); c.width = W; c.height = H; const x = c.getContext('2d');
  const g = x.createRadialGradient(W / 2, H / 2, H * 0.52, W / 2, H / 2, W * 0.62); g.addColorStop(0, 'rgba(8,30,90,0)'); g.addColorStop(1, 'rgba(8,30,90,0.34)'); x.fillStyle = g; x.fillRect(0, 0, W, H);
  x.save(); x.filter = 'blur(12px)'; x.transform(1, 0, -0.5, 1, 0, 0);
  for (const [px, w, a] of [[500, 130, 0.08], [690, 36, 0.06], [1720, 190, 0.06]]) { x.fillStyle = `rgba(255,255,255,${a})`; x.fillRect(px, -40, w, H + 80); }
  x.restore();
  x.lineWidth = 10; x.strokeStyle = 'rgba(255,255,255,0.3)'; x.beginPath(); x.roundRect(5, 5, W - 10, H - 10, 40); x.stroke();
  x.lineWidth = 2; x.strokeStyle = 'rgba(255,255,255,0.6)'; x.beginPath(); x.roundRect(11, 11, W - 22, H - 22, 34); x.stroke();
  return c;
}
const rays = (c, a) => { const x = c.getContext('2d'); x.save(); x.globalCompositeOperation = 'lighter'; x.filter = 'blur(16px)';
  for (const [x0, w, sl, k] of [[330, 70, -150, 0.5], [560, 120, -110, 0.7], [820, 60, -50, 0.5], [1010, 150, 20, 0.8], [1270, 90, 90, 0.9], [1440, 60, 150, 0.5]]) { const g = x.createLinearGradient(0, 60, 0, 640); g.addColorStop(0, `rgba(200,250,255,${0.2 * k * a})`); g.addColorStop(1, 'rgba(200,250,255,0)'); x.fillStyle = g; x.beginPath(); x.moveTo(x0, 60); x.lineTo(x0 + w, 60); x.lineTo(x0 + w * 1.9 + sl, 650); x.lineTo(x0 - w * 0.5 + sl, 650); x.closePath(); x.fill(); }
  x.restore(); };
const waterline = (c, a) => { const x = c.getContext('2d'); const g = x.createLinearGradient(0, 0, 0, 60); g.addColorStop(0, `rgba(255,255,255,${0.3 * a})`); g.addColorStop(1, `rgba(255,255,255,${0.1 * a})`); x.fillStyle = g; x.fillRect(0, 0, W, 60);
  x.strokeStyle = `rgba(255,255,255,${0.85 * a})`; x.lineWidth = 3; x.beginPath(); for (let px = 0; px <= W; px += 6) x.lineTo(px, 60 + Math.sin(px * 0.022) * 2.2 + Math.sin(px * 0.057 + 1) * 1.2); x.stroke();
  const h = x.createLinearGradient(0, 62, 0, 96); h.addColorStop(0, `rgba(255,255,255,${0.22 * a})`); h.addColorStop(1, 'rgba(255,255,255,0)'); x.fillStyle = h; x.fillRect(0, 62, W, 34); };

// ---- 8. export -----------------------------------------------------------------------------------------------------------------
const day = { key: key.intensity, rim: rim.intensity, hemi: hemi.intensity, env: 0.8 };
exportAll(st, {
  style: 'b', key, lightR: 60, aperture: 0.0062, world, parts,
  canvases: { front: frontCanvas(), lamp_glow: glowCanvas({ color: '255,246,200', k: 0.85 }), bubble: bubbleCanvas({ tint: '200,245,255', fill: 0.22 }), monster: monsterCanvas({ color: '10,26,84', alpha: 0.78, belly: '30,70,150' }) },
  bgPost: (c) => { bloom(c, { threshold: 0.84, radius: 16, strength: 0.4 }); rays(c, 1); waterline(c, 1); vignette(c, 0.16); grain(c, 1.3); },
  night: (on) => { key.intensity = on ? 0.3 : day.key; key.color.set(on ? 0x8fb0ff : 0xfff4dc); rim.intensity = on ? 0.5 : day.rim; hemi.intensity = on ? 0.16 : day.hemi; scene.environmentIntensity = on ? 0.14 : day.env;
    nightLights.visible = on; wallMat.color.set(on ? 0x24347a : 0xffffff); scene.fog.color.copy(on ? FOG_NIGHT : FOG_DAY); },
  nightPost: (c) => { rays(c, 0.16); waterline(c, 0.3); vignette(c, 0.34); grain(c, 1.3); },
});
