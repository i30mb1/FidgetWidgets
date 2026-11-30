// Fluff, style A "Nothing hardware": a white frosted-plastic vacuum robot on a machined black deck, fluff glowing in the dark.
// Run: python tools/run.py "style=a"  ->  a_nothing.png (1560x780). Layout numbers are in frame units (see common.js).
import { THREE, Q, log, stage, accumulate, bloom, vignette, grain, rounded, save, done, limb, ball, rbox, shadows, rnd, toFrame, FW, FH, W, H, GROUND, TILT } from './common.js';
import { wy, robot, tuftSet, tuft, drift, stream, cottonBump, AIR, ROBOT_X } from './fluffkit.js';
import { exportParts } from './export.js';

const RED = 0xd71921;
const st = stage({ toneMapping: THREE.ACESFilmicToneMapping, exposure: 1.0 });
const { renderer, scene } = st;
scene.background = new THREE.Color(0x0a0a0b);
scene.fog = new THREE.Fog(0x0a0a0b, 1240, 1720);
const C = Math.cos(TILT);

// ---- 1. studio --------------------------------------------------------------------------------------------------
function studio() {
  const s = new THREE.Scene();
  s.add(new THREE.Mesh(new THREE.SphereGeometry(60, 32, 16), new THREE.MeshBasicMaterial({ color: 0x060606, side: THREE.BackSide })));
  const fade = (() => { const c = document.createElement('canvas'); c.width = 4; c.height = 256; const x = c.getContext('2d'), g = x.createLinearGradient(0, 0, 0, 256); g.addColorStop(0, '#000'); g.addColorStop(0.5, '#888'); g.addColorStop(1, '#fff'); x.fillStyle = g; x.fillRect(0, 0, 4, 256); return new THREE.CanvasTexture(c); })();
  const box = (w, h, pos, k, map = null) => { const m = new THREE.MeshBasicMaterial({ side: THREE.DoubleSide, map }); m.color.setRGB(k, k, k); const p = new THREE.Mesh(new THREE.PlaneGeometry(w, h), m); p.position.set(...pos); p.lookAt(0, 0, 0); s.add(p); };
  box(26, 12, [-4, 16, 6], 6, fade);       // big top softbox
  box(3, 16, [-20, 6, 8], 7);              // tall strip, left
  box(2, 12, [20, 5, 4], 3.2);             // weaker strip, right
  box(20, 5, [0, -3, 18], 1.6);            // low front fill
  box(24, 2, [0, 8, -18], 5);              // rim from behind
  const pm = new THREE.PMREMGenerator(renderer); const rt = pm.fromScene(s, 0.03); pm.dispose(); return rt.texture;
}
scene.environment = studio();
scene.environmentIntensity = 1.0;

const key = new THREE.DirectionalLight(0xffffff, 2.2);
key.position.set(FW / 2 - 260, 620, 330); key.target.position.set(FW / 2, 0, -20);
key.castShadow = true; key.shadow.mapSize.set(4096, 4096);
Object.assign(key.shadow.camera, { left: -400, right: 400, top: 320, bottom: -320, near: 50, far: 1800 });
key.shadow.bias = -0.0004; key.shadow.normalBias = 0.25;
scene.add(key, key.target);
const rim = new THREE.DirectionalLight(0xffffff, 1.3); rim.position.set(-200, 420, -520); rim.target.position.set(260, 0, -120); scene.add(rim, rim.target);

// ---- 2. materials -----------------------------------------------------------------------------------------------
const tex = (w, h, draw, rx = 1, ry = 1) => { const c = document.createElement('canvas'); c.width = w; c.height = h; draw(c.getContext('2d'), w, h); const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(rx, ry); t.colorSpace = THREE.SRGBColorSpace; t.anisotropy = 8; return t; };
const brushed = (() => { const t = tex(512, 512, (x, w, h) => { const r = rnd(7); x.fillStyle = '#808080'; x.fillRect(0, 0, w, h); for (let i = 0; i < 2600; i++) { const v = 96 + r() * 80 | 0; x.fillStyle = `rgb(${v},${v},${v})`; x.fillRect(r() * w, r() * h, 60 + r() * 260, 1); } }); t.colorSpace = THREE.NoColorSpace; return t; })();
const M = {
  white: new THREE.MeshPhysicalMaterial({ color: 0xe9e6df, roughness: 0.5, clearcoat: 0.35, clearcoatRoughness: 0.45, emissive: 0xe9e6df, emissiveIntensity: 0.05, sheen: 0.4, sheenRoughness: 0.6, sheenColor: 0xffffff }),
  joint: new THREE.MeshStandardMaterial({ color: 0x1b1b1d, metalness: 0.85, roughness: 0.35 }),
  rubber: new THREE.MeshStandardMaterial({ color: 0x1a1a1c, metalness: 0.1, roughness: 0.7 }),
  visor: new THREE.MeshPhysicalMaterial({ color: 0x050506, roughness: 0.35, clearcoat: 0.6, clearcoatRoughness: 0.3 }),
  eye: new THREE.MeshBasicMaterial({ color: 0xffffff }),
  aluSmooth: new THREE.MeshStandardMaterial({ color: 0xd6d6d4, metalness: 1, roughness: 0.2 }),
  alu: new THREE.MeshStandardMaterial({ color: 0xcfcfcc, metalness: 1, roughness: 0.34, roughnessMap: brushed, bumpMap: brushed, bumpScale: 0.25 }),
  gloss: new THREE.MeshPhysicalMaterial({ color: 0x08080a, roughness: 0.15, clearcoat: 1, clearcoatRoughness: 0.06 }),
  redPaint: new THREE.MeshPhysicalMaterial({ color: RED, roughness: 0.4, clearcoat: 0.6, clearcoatRoughness: 0.25, emissive: RED, emissiveIntensity: 0.45, side: THREE.DoubleSide }),
  glass: new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: 0.08, metalness: 0, transparent: true, opacity: 0.3, depthWrite: false, clearcoat: 1, clearcoatRoughness: 0.05, side: THREE.DoubleSide, envMapIntensity: 1.6 }),
  far: new THREE.MeshPhysicalMaterial({ color: 0x34343a, metalness: 0.1, roughness: 0.55, clearcoat: 0.3, clearcoatRoughness: 0.4, fog: false }),
  farTop: new THREE.MeshStandardMaterial({ color: 0x5a5a60, metalness: 0.6, roughness: 0.4, fog: false }),
  slot: new THREE.MeshBasicMaterial({ color: 0x030303 }),
  fluff: new THREE.MeshStandardMaterial({ color: 0xa8a8a8, roughness: 1, emissive: 0xffffff, emissiveIntensity: 0.03 }),
  seed: new THREE.MeshStandardMaterial({ color: 0x6b5a40, roughness: 0.8 }),
  lamp: new THREE.MeshBasicMaterial({ color: 0xfff4e2, fog: false }),
  line: new THREE.MeshBasicMaterial({ color: 0xffffff, transparent: true, opacity: 0.4, depthWrite: false, fog: false }),
};
const world = new THREE.Group(); scene.add(world);

// ---- 3. far layer: a dot-matrix courtyard on the back wall: houses with windows, poplars, a moon ---------------------
{
  const Z = -330, P = 6.5, r = rnd(3);
  const houses = [[-12, 58, 126], [58, 110, 108], [336, 396, 120], [396, 452, 138], [452, 536, 112]];
  const poplars = [[150, 78, 15], [190, 100, 11], [262, 88, 14], [302, 110, 10]];
  const moon = { x: 300, y: 56, r: 24 };
  const lists = { sky: [], dim: [], mid: [], hi: [], win: [] };
  let row = 0;
  for (let fy = 14; fy < 200; fy += P, row++) { let col = 0; for (let fx = -10; fx < FW + 10; fx += P, col++) {
    let inPop = 0; for (const [cx, top, rx] of poplars) { const t = (fy - top) / (200 - top); if (t > 0) { const w = rx * Math.min(1, 0.28 + 1.5 * Math.sqrt(t)) * (t > 0.86 ? 0.25 : 1); if (Math.abs(fx - cx) < w) inPop = Math.max(inPop, 1 - Math.abs(fx - cx) / w * 0.5); } }
    let inHouse = null; for (const h of houses) if (fx > h[0] && fx < h[1] && fy > h[2]) inHouse = h;
    const dm = Math.hypot(fx - moon.x, fy - moon.y);
    if (inPop) lists.mid.push([fx, fy, 1.25 + 0.85 * inPop]);
    else if (inHouse) { const lit = col % 3 === 1 && row % 3 === 1 && fy > inHouse[2] + P && r() < 0.5; (lit ? lists.win : lists.dim).push([fx, fy, lit ? 2.0 : 1.5]); }
    else if (dm < moon.r) lists.hi.push([fx, fy, 2.1 * Math.min(1, 0.45 + (moon.r - dm) / 12)]);
    else lists.sky.push([fx, fy, 0.45]);
  } }
  const glow = tex(512, 256, (x, w, h) => { x.fillStyle = '#0b0b0c'; x.fillRect(0, 0, w, h); const g = x.createRadialGradient(w * 0.5, h * 0.42, 0, w * 0.5, h * 0.42, w * 0.5); g.addColorStop(0, '#303036'); g.addColorStop(0.45, '#1a1a1e'); g.addColorStop(1, '#0b0b0c'); x.fillStyle = g; x.fillRect(0, 0, w, h); });
  const wall = new THREE.Mesh(new THREE.PlaneGeometry(FW + 40, (FH + 40) / C), new THREE.MeshBasicMaterial({ map: glow, fog: false }));
  wall.position.set(FW / 2, wy(FH / 2, Z - 2), Z - 2); world.add(wall);
  const put = (list, color) => { const m = new THREE.InstancedMesh(new THREE.CircleGeometry(1, 20), new THREE.MeshBasicMaterial({ color, fog: false }), list.length); const o = new THREE.Object3D(); list.forEach(([fx, fy, rad], i) => { o.position.set(fx, wy(fy, Z), Z); o.scale.setScalar(rad); o.updateMatrix(); m.setMatrixAt(i, o.matrix); }); world.add(m); };
  put(lists.sky, 0x25252a); put(lists.dim, 0x35353b); put(lists.mid, 0x56565c); put(lists.win, 0x9a9892); put(lists.hi, 0xa9a7a1);
}

// ---- 4. middle layer: poplars as machined spindles, a lamp, a bench ---------------------------------------------------
{
  const lathe = (prof, mat) => new THREE.Mesh(new THREE.LatheGeometry(prof.map(([a, b]) => new THREE.Vector2(a, b)), 56), mat);
  const poplar = (fx, top, r, z = -120) => {
    const y0 = wy(215, z), h = wy(top, z) - y0, g = new THREE.Group(), t = h * 0.2;
    // a pale bare trunk and a tall rounded crown of leaf clumps: a courtyard poplar, not a cypress
    const c0 = wy(176, z) - y0, rr = rnd(Math.round(fx) + 5), ch = h - c0, cy = c0 + ch * 0.5;
    g.add(lathe([[0, 0], [1.7, 0], [1.2, c0 + ch * 0.45], [0, c0 + ch * 0.45]], M.farTop));
    for (const sx of [-1, 1]) g.add(limb([0, c0 - 6, 0], [sx * r * 0.5, c0 + 6, 0], 0.7, M.farTop));
    g.add(ball([0, cy, 0], 1, M.far, r * 0.72, ch * 0.42, r * 0.7));
    for (let i = 0; i < 16; i++) { const u = (i + 0.5) / 16, a = i * 2.4, w = Math.sin(Math.PI * (0.12 + 0.8 * u)), d = r * 0.62 * w, R = r * (0.34 + 0.22 * rr()) * (0.6 + 0.5 * w);
      g.add(ball([Math.cos(a) * d, c0 + R * 0.6 + u * (ch - R * 1.5), Math.sin(a) * d * 0.9], R, M.far)); }
    g.position.set(fx, y0, z); shadows(g); world.add(g);
  };
  poplar(26, 92, 17); poplar(62, 124, 12); poplar(130, 106, 15); poplar(250, 116, 13); poplar(440, 100, 17); poplar(482, 128, 12); poplar(522, 110, 15);
  // lamp post on the deck, behind the drifts
  { const x = 372, z = -40, g = new THREE.Group(), hgt = 84;
    g.add(lathe([[0, 0], [3.4, 0], [3.4, 1.4], [2.2, 2.6], [1.0, 4], [0.8, hgt], [0, hgt]], M.alu));
    g.add(lathe([[0, hgt], [2.6, hgt], [2.6, hgt + 1.4], [0, hgt + 1.4]], M.joint));
    g.add(ball([0, hgt + 6.2, 0], 5.4, M.lamp));
    g.add(lathe([[0, hgt + 12.4], [3.4, hgt + 11.4], [3.0, hgt + 10.6], [0, hgt + 11]], M.joint));
    g.position.set(x, 0, z); shadows(g); g.children[2].castShadow = false; world.add(g);
    const l = new THREE.PointLight(0xfff0dc, 5200, 190, 2); l.position.set(x, hgt + 6, z + 14); scene.add(l); }
  // bench on the deck, behind the robot
  { const x = 92, z = -36, g = new THREE.Group();
    for (const dz of [-4.4, 0, 4.4]) { const s = rbox(50, 1.5, 3.6, 0.6, M.far); s.position.set(0, 12.4, dz); g.add(s); }
    for (const dy of [18.4, 23]) { const s = rbox(50, 3.4, 1.4, 0.6, M.far); s.position.set(0, dy, -6.6); g.add(s); }
    for (const dx of [-20, 20]) { g.add(limb([dx, 0, 5], [dx, 11.6, 5], 0.9, M.aluSmooth)); g.add(limb([dx, 0, -6.6], [dx, 24, -6.6], 0.9, M.aluSmooth)); g.add(limb([dx, 11.4, 5], [dx, 11.4, -6.6], 0.9, M.aluSmooth)); }
    g.position.set(x, 0, z); shadows(g); world.add(g); }
}

// ---- 5. the deck ---------------------------------------------------------------------------------------------------
{
  const ZB = -50, ZF = 26, L = 700;
  const topTex = tex(64, 64, (x) => { x.fillStyle = '#17171a'; x.fillRect(0, 0, 64, 64); x.fillStyle = '#060607'; x.beginPath(); x.arc(32, 32, 9, 0, 7); x.fill(); x.fillStyle = '#2a2a2e'; x.beginPath(); x.arc(32, 35, 9, 0.4, 2.74); x.fill(); x.fillStyle = '#060607'; x.beginPath(); x.arc(32, 32, 8, 0, 7); x.fill(); }, L / 6.5, (ZF - ZB) / 6.5);
  const top = new THREE.Mesh(new THREE.PlaneGeometry(L, ZF - ZB), new THREE.MeshStandardMaterial({ map: topTex, roughness: 0.62, metalness: 0.35 }));
  top.rotation.x = -Math.PI / 2; top.position.set(FW / 2, 0, (ZF + ZB) / 2); top.receiveShadow = true; world.add(top);
  const ch = new THREE.Mesh(new THREE.BoxGeometry(L, 1.6, 1.6), M.aluSmooth); ch.rotation.x = Math.PI / 4; ch.position.set(FW / 2, -0.55, ZF - 0.1); world.add(ch);
  const D = 70;
  const faceTex = tex(2080, 280, (x, w, h) => { x.fillStyle = '#222225'; x.fillRect(0, 0, w, h); x.fillStyle = '#d9d6cf'; for (let i = 0; i < 130; i++) { const X = i * 16 + 8, big = i % 10 === 0; x.globalAlpha = big ? 0.75 : 0.26; x.beginPath(); x.arc(X, 44, big ? 5 : 3.2, 0, 7); x.fill(); } x.globalAlpha = 1; }, L / 520, 1);
  faceTex.offset.x = (FW / 2 - L / 2) / 520;
  const face = new THREE.Mesh(new THREE.PlaneGeometry(L, D), new THREE.MeshStandardMaterial({ map: faceTex, roughness: 0.5, metalness: 0.75, roughnessMap: brushed }));
  face.position.set(FW / 2, -1.1 - D / 2, ZF + 0.9); face.receiveShadow = true; world.add(face);
  const SY = -30;
  const strip = rbox(L, 9, 2, 0.8, M.gloss); strip.position.set(FW / 2, SY, ZF + 1.2); world.add(strip);
  const pins = []; for (let fx = 6; fx < FW; fx += 8) pins.push(fx);
  const pm = new THREE.InstancedMesh(new THREE.SphereGeometry(1.5, 16, 12), new THREE.MeshStandardMaterial({ color: 0x77777a, metalness: 1, roughness: 0.3 }), pins.length);
  const o = new THREE.Object3D(); pins.forEach((fx, i) => { o.position.set(fx, SY, ZF + 2.0); o.updateMatrix(); pm.setMatrixAt(i, o.matrix); }); world.add(pm);
}

// ---- 6. the robot, the fluff -----------------------------------------------------------------------------------------
const RM = { body: M.white, trim: M.joint, tire: M.rubber, hub: M.white, glass: M.glass, visor: M.visor, eye: M.eye, hose: M.joint, ring: M.aluSmooth, accent: M.redPaint, dark: M.slot, fluff: M.fluff, tip: M.aluSmooth };
const bot = robot(RM);
bot.position.set(ROBOT_X, 0, 0); bot.userData.fill.scale.y = 0.58; scene.add(bot);
const live = new THREE.Group(); scene.add(live);          // the fluff of the still: not part of bg.png
const TUFT = { cotton: 0.5, fibres: 90, seedColor: '#7d6a4c', core: 0.75 };
const tufts = tuftSet(TUFT);
live.add(drift({ mat: M.fluff, mats: tufts, seedMat: M.seed, tint: 0xe6e6e6 }));
live.add(stream({ mats: tufts, lineMat: M.line }));
AIR.forEach(([fx, fy, z, rad], i) => live.add(tuft(tufts, i, [fx, wy(fy, z), z], rad, { opacity: z < -60 ? 0.75 : 1 })));
{ const l = new THREE.PointLight(0xffffff, 900, 80, 2); l.position.set(300, 26, 30); live.add(l); }   // the drifts light the deck a little

// ---- 7. label and gauge in dots -----------------------------------------------------------------------------------------
const F = {
  '1': ['..#..', '.##..', '..#..', '..#..', '..#..', '..#..', '.###.'], '2': ['.###.', '#...#', '....#', '...#.', '..#..', '.#...', '#####'], '8': ['.###.', '#...#', '#...#', '.###.', '#...#', '#...#', '.###.'],
  'С': ['.###.', '#...#', '#....', '#....', '#....', '#...#', '.###.'], 'О': ['.###.', '#...#', '#...#', '#...#', '#...#', '#...#', '.###.'], 'Б': ['#####', '#....', '#....', '####.', '#...#', '#...#', '####.'],
  'Р': ['####.', '#...#', '#...#', '####.', '#....', '#....', '#....'], 'А': ['.###.', '#...#', '#...#', '#####', '#...#', '#...#', '#...#'], 'Н': ['#...#', '#...#', '#...#', '#####', '#...#', '#...#', '#...#'],
};
function dotText(x, text, X, Y, pitch, rad, color) {
  let cx = X;
  for (const ch of text) { const gl = F[ch]; gl.forEach((row, r) => [...row].forEach((v, c) => { if (v !== '#') return; x.beginPath(); x.arc(cx + c * pitch, Y + r * pitch, rad, 0, 7); x.fillStyle = color; x.shadowColor = color; x.shadowBlur = pitch * 1.1; x.fill(); })); cx += (gl[0].length + 1) * pitch; }
  x.shadowBlur = 0; return cx;
}
function hud(c) {
  const x = c.getContext('2d'), sm = 5.1, X0 = 96, Y0 = 80;
  x.beginPath(); x.arc(X0 - 16, Y0 + 3 * sm, 3.6, 0, 7); x.fillStyle = '#ff2a30'; x.shadowColor = '#ff2a30'; x.shadowBlur = 12; x.fill(); x.shadowBlur = 0;
  const e = dotText(x, 'СОБРАНО', X0, Y0, sm, 1.95, '#9a9891');
  dotText(x, '128', e + 2 * sm, Y0, sm, 2.1, '#f3f0e9');
  // tank gauge: a row of dots, lit up to the fill level
  const n = 24, lit = 14, gy = Y0 + 7 * sm + 20, gp = 10.4;
  for (let i = 0; i < n; i++) { x.beginPath(); x.arc(X0 + i * gp, gy, i < lit ? 3.1 : 2.2, 0, 7); x.fillStyle = i < lit ? '#f3f0e9' : 'rgba(255,255,255,0.16)'; x.shadowColor = '#f3f0e9'; x.shadowBlur = i < lit ? 8 : 0; x.fill(); }
  x.shadowBlur = 0;
}

// ---- 8. render -------------------------------------------------------------------------------------------------------------
const cb = cottonBump(), hm = (c) => new THREE.MeshStandardMaterial({ color: c, roughness: 1, bumpMap: cb, bumpScale: 0.7, emissive: 0xffffff, emissiveIntensity: 0.16 });
const post = (c) => { bloom(c, { threshold: 0.8, radius: 14, strength: 0.5 }); vignette(c, 0.42); };
(async () => {
  if (Q.get('part') === 'export') return exportParts(st, { style: 'a', key, lightR: 38, aperture: 0.0042, world, live, bot, M: RM, heapMat: [hm(0xc8c8c8), hm(0xb2b2b4), hm(0x9a9a9e)], tufts, seedMat: M.seed, tint: 0xe6e6e6,
    tuftOpts: TUFT, postBg: (c) => { post(c); grain(c, 1.6); }, hud });
  log('mouth', toFrame(st, new THREE.Vector3(227, 3.6, 0)).map((v) => +v.toFixed(1)), 'top', toFrame(st, new THREE.Vector3(183, 43, 0)).map((v) => +v.toFixed(1)));
  const c = accumulate(st, { key, lightR: 38, aperture: +(Q.get('ap') || 0.0042) });
  bloom(c, { threshold: 0.8, radius: 14, strength: 0.5 });
  vignette(c, 0.42);
  hud(c);
  grain(c, 1.6);
  await save('a_nothing.png', rounded(c));
  await done();
})();
