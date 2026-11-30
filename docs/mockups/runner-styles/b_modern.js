// Runner, style B "clay dusk": SPRITE EXPORT (contract: docs/mockups/runner-contract.md).
// A kid in a yellow raincoat runs through a lantern forest; everything that glows (crystals, the firefly) is an obstacle.
// Run: python tools/run.py "style=b" --timeout 600   ->  export_b/*.png + export_b/raw/raw.json
// then python tools/finish.py b ; python tools/checks.py b.   (The first approved still: "style=b&job=still".)
// Layout numbers are in frame units (see common.js); every scrolling layer repeats every 520 units.
import { THREE, Q, log, stage, vignette, grain, done, limb, ball, rbox, shadows, rnd, tiled, runPasses, FW, FH, W, H, PX, GROUND, TILT } from './common.js';

const DIR = 'export_b';
const st = stage({ toneMapping: THREE.NeutralToneMapping || THREE.ACESFilmicToneMapping, exposure: 1.0 });
const { renderer, scene } = st;
const S = Math.sin(TILT), C = Math.cos(TILT), TAU = Math.PI * 2;
const wy = (fy, z) => (GROUND + z * S - fy) / C;        // world y that lands on frame y at depth z
const V = (x, y, z) => new THREE.Vector3(x, y, z);
const FOG = 0xc8609c;
scene.fog = new THREE.Fog(FOG, 1260, 1900);

// ---- 1. light ------------------------------------------------------------------------------------------------------
function envmap() {
  const s = new THREE.Scene();
  const c = document.createElement('canvas'); c.width = 8; c.height = 256;
  const x = c.getContext('2d'), g = x.createLinearGradient(0, 0, 0, 256);
  g.addColorStop(0, '#3a2a8c'); g.addColorStop(0.42, '#7a4ab8'); g.addColorStop(0.52, '#ff8fb0'); g.addColorStop(0.6, '#5a3a90'); g.addColorStop(1, '#2a1c55');
  x.fillStyle = g; x.fillRect(0, 0, 8, 256);
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace;
  s.add(new THREE.Mesh(new THREE.SphereGeometry(60, 32, 16), new THREE.MeshBasicMaterial({ map: t, side: THREE.BackSide })));
  const box = (w, h, pos, col, k) => { const m = new THREE.MeshBasicMaterial({ side: THREE.DoubleSide }); m.color.set(col).multiplyScalar(k); const p = new THREE.Mesh(new THREE.PlaneGeometry(w, h), m); p.position.set(...pos); p.lookAt(0, 0, 0); s.add(p); };
  box(22, 14, [-12, 14, 12], 0xffd9b0, 5);        // warm softbox, front left top
  box(4, 14, [20, 6, -6], 0xff6aa8, 5);           // pink rim, right behind
  box(18, 4, [0, 3, -20], 0xffb07a, 4);           // the horizon glow behind
  const pm = new THREE.PMREMGenerator(renderer);
  const rt = pm.fromScene(s, 0.04); pm.dispose();
  return rt.texture;
}
scene.environment = envmap();
scene.environmentIntensity = 0.75;

const key = new THREE.DirectionalLight(0xffdcb8, 2.9);
key.position.set(FW / 2 - 300, 560, 380);
key.target.position.set(FW / 2, 0, -30);
key.castShadow = true;
key.shadow.mapSize.set(4096, 4096);
Object.assign(key.shadow.camera, { left: -420, right: 420, top: 340, bottom: -340, near: 50, far: 2000 });
key.shadow.bias = -0.0004; key.shadow.normalBias = 0.3;
scene.add(key, key.target);
const rim = new THREE.DirectionalLight(0xff5fa8, 1.6); rim.position.set(700, 260, -500); rim.target.position.set(260, 30, 0); scene.add(rim, rim.target);
scene.add(new THREE.HemisphereLight(0x8f7cff, 0x5a2a7a, 0.9));

// ---- 2. clay ---------------------------------------------------------------------------------------------------------
const bumpCanvas = (() => {                 // soft hand-made unevenness (tiles)
  const c = document.createElement('canvas'); c.width = c.height = 256; const x = c.getContext('2d'), r = rnd(11);
  x.fillStyle = '#808080'; x.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 900; i++) { const v = r() < 0.5 ? 255 : 0, R = 3 + r() * 14, px = r() * 256, py = r() * 256; for (const [ox, oy] of [[0, 0], [256, 0], [0, 256], [-256, 0], [0, -256]]) { const g = x.createRadialGradient(px + ox, py + oy, 0, px + ox, py + oy, R); g.addColorStop(0, `rgba(${v},${v},${v},0.16)`); g.addColorStop(1, `rgba(${v},${v},${v},0)`); x.fillStyle = g; x.fillRect(px + ox - R, py + oy - R, R * 2, R * 2); } }
  return c;
})();
const bumpTex = (rx, ry) => { const t = new THREE.CanvasTexture(bumpCanvas); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(rx, ry); return t; };
const bump = bumpTex(3, 2);
const clay = (color, o = {}) => new THREE.MeshPhysicalMaterial({ color, roughness: 0.72, sheen: 0.7, sheenRoughness: 0.5, sheenColor: new THREE.Color(color).lerp(new THREE.Color(0xffffff), 0.45), bumpMap: bump, bumpScale: 0.5, ...o });
const glowMat = (color, k = 1.0) => new THREE.MeshPhysicalMaterial({ color, emissive: color, emissiveIntensity: k, roughness: 0.25, clearcoat: 1.0, clearcoatRoughness: 0.2, flatShading: true, fog: false });
const M = {
  coat: clay(0xf7b500, { sheen: 0.3 }), face: clay(0xffdcc0, { emissive: 0xffdcc0, emissiveIntensity: 0.08 }), boot: clay(0xfff3e6, { emissive: 0xfff3e6, emissiveIntensity: 0.06 }),
  legs: clay(0xff4f5e, { emissive: 0xff4f5e, emissiveIntensity: 0.12 }),      // coral tights: they must stand out on the teal lawn
  scarf: clay(0xff4f5e, { emissive: 0xff4f5e, emissiveIntensity: 0.12 }), eye: new THREE.MeshPhysicalMaterial({ color: 0x1a1030, roughness: 0.15, clearcoat: 1 }), cheek: clay(0xff8f8f),
  grass: clay(0x14a886, { sheen: 0.25 }), grassDark: clay(0x0f7f78, { sheen: 0.25 }), soil: clay(0x4a2478), soil2: clay(0x6a35a0), stone: clay(0x7a58c4), rock: clay(0x3a2a70),
  hillFar: clay(0x6a4fc0), hillMid: clay(0x3f339a), trunk: clay(0x4a2f80), teal: clay(0x1fa3a0), tealDeep: clay(0x23709c), pink: clay(0xe8508f), plum: clay(0x8a4fd0),
  cloud: clay(0xffc0d8, { emissive: 0xff9ac0, emissiveIntensity: 0.25, fog: false }), white: clay(0xfff6ee), puff: clay(0xfff0e4, { transparent: true, opacity: 0.7 }),
  lamp: new THREE.MeshBasicMaterial({ color: 0xffd98a, fog: false }),
  cyan: glowMat(0x12c8f0, 0.42), magenta: glowMat(0xf02fb0, 0.42), amber: glowMat(0xff8a1a, 0.42),
  lime: new THREE.MeshPhysicalMaterial({ color: 0xb4f03c, emissive: 0xa8f030, emissiveIntensity: 0.55, roughness: 0.3, fog: false }),
  wing: new THREE.MeshPhysicalMaterial({ color: 0xeafcff, roughness: 0.2, transparent: true, opacity: 0.6, depthWrite: false, side: THREE.DoubleSide, emissive: 0xbfe8ff, emissiveIntensity: 0.3 }),
  dark: clay(0x241848), starGlow: clay(0xffd23a, { emissive: 0xffc21a, emissiveIntensity: 0.45, sheen: 0.2 }),
};
const world = new THREE.Group(); scene.add(world);
const G = {};
const add = (name, o) => { G[name] = o; world.add(o); return o; };

// ---- 3. sky.png (gradient, sun, stars) and the two clouds ---------------------------------------------------------------
{
  const Z = -345;
  const c = document.createElement('canvas'); c.width = 1040; c.height = 520; const x = c.getContext('2d');
  const g = x.createLinearGradient(0, 0, 0, 520);
  g.addColorStop(0, '#231a6e'); g.addColorStop(0.28, '#4a2f9c'); g.addColorStop(0.47, '#a044b0'); g.addColorStop(0.6, '#f0669a'); g.addColorStop(0.7, '#ff9d7c'); g.addColorStop(1, '#ffb98a');
  x.fillStyle = g; x.fillRect(0, 0, 1040, 520);
  const sun = [330 * 2, 132 * 2];
  const h = x.createRadialGradient(sun[0], sun[1], 0, sun[0], sun[1], 300);
  h.addColorStop(0, 'rgba(255,225,170,0.85)'); h.addColorStop(0.25, 'rgba(255,170,140,0.45)'); h.addColorStop(1, 'rgba(255,120,160,0)');
  x.fillStyle = h; x.fillRect(0, 0, 1040, 520);
  { const d = x.createRadialGradient(sun[0], sun[1] - 10, 0, sun[0], sun[1], 54); d.addColorStop(0, '#fff6d8'); d.addColorStop(0.8, '#ffe0a0'); d.addColorStop(0.96, '#ffc890'); d.addColorStop(1, 'rgba(255,190,140,0)'); x.fillStyle = d; x.beginPath(); x.arc(sun[0], sun[1], 54, 0, 7); x.fill(); }
  const r = rnd(5);
  for (let i = 0; i < 90; i++) { const px = r() * 1040, py = r() * r() * 230, a = 0.5 + r() * 0.5, R = 0.8 + r() * 1.6; x.fillStyle = `rgba(255,240,255,${a})`; x.beginPath(); x.arc(px, py, R, 0, 7); x.fill(); }
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace;
  const sky = new THREE.Mesh(new THREE.PlaneGeometry(FW + 60, (FH + 60) / C), new THREE.MeshBasicMaterial({ map: t, fog: false, toneMapped: false }));
  sky.position.set(FW / 2, wy(FH / 2, Z), Z); add('sky', sky);
  const cloud = (name, s, z = -300) => {
    const g = new THREE.Group();
    for (const [dx, dy, rr] of [[-15, 0, 8], [-5, 4, 11], [7, 5, 12.5], [19, 0, 8.5], [1, -2, 10], [-25, -2, 5], [28, -2, 5]]) g.add(ball([dx, dy, 0], rr, M.cloud, 1, 0.8, 1));
    g.scale.setScalar(s); g.position.set(260, wy(90, z), z); add(name, g);
  };
  cloud('cloud_a', 1.0); cloud('cloud_b', 0.62);
}

// ---- 4. far.png: hills; mid.png: the lantern forest ------------------------------------------------------------------------
{
  const g = new THREE.Group();
  const hills = (z, mat, list) => list.forEach(([fx, top, rx, ry]) => { const y = wy(top, z) - ry; const m = ball([fx, y, z], 1, mat, rx, ry, 9); m.receiveShadow = true; g.add(m); });
  hills(-320, M.hillFar, [[40, 132, 130, 70], [210, 150, 120, 60], [330, 160, 90, 50], [470, 126, 150, 80]]);
  hills(-215, M.hillMid, [[-20, 162, 110, 60], [130, 170, 100, 46], [290, 176, 120, 44], [440, 164, 110, 54]]);
  add('far', tiled(g));
}
{
  const g = new THREE.Group();
  const tree = (fx, top, r, mat, z = -115, kind = 0) => {
    const t = new THREE.Group(), base = wy(214, z), yTop = wy(top, z);
    t.add(limb([0, base, 0], [0, yTop - r, 0], r * 0.2, M.trunk, r * 0.14));
    if (kind === 0) { t.add(ball([0, yTop - r, 0], r, mat)); t.add(ball([-r * 0.62, yTop - r * 1.75, r * 0.2], r * 0.62, mat)); t.add(ball([r * 0.66, yTop - r * 1.55, r * 0.25], r * 0.55, mat)); }
    if (kind === 1) { for (let i = 0; i < 3; i++) t.add(ball([0, yTop - r * 0.7 - i * r * 0.95, 0], r * (0.62 + i * 0.2), mat, 1, 0.78, 1)); }
    if (kind === 2) { t.add(ball([0, yTop - r * 1.3, 0], r, mat, 0.72, 1.3, 0.72)); }
    t.position.set(fx, 0, z); shadows(t); g.add(t);
  };
  tree(22, 128, 20, M.tealDeep, -150, 0); tree(64, 150, 13, M.plum, -150, 2); tree(176, 140, 17, M.tealDeep, -150, 1); tree(250, 132, 21, M.plum, -150, 0); tree(352, 146, 14, M.tealDeep, -150, 2); tree(398, 122, 22, M.tealDeep, -150, 1); tree(488, 138, 19, M.plum, -150, 0);
  tree(44, 134, 19, M.teal, -92, 0); tree(112, 152, 14, M.teal, -92, 1); tree(168, 158, 12, M.pink, -92, 2); tree(214, 150, 15, M.teal, -92, 1); tree(318, 138, 18, M.pink, -92, 0); tree(372, 160, 11, M.teal, -92, 2); tree(452, 144, 17, M.teal, -92, 0); tree(512, 154, 13, M.pink, -92, 1);
  for (const [fx, fy, z] of [[136, 154, -120], [282, 160, -120], [424, 150, -120], [36, 166, -70], [246, 170, -70], [486, 168, -70]]) {
    const y = wy(fy, z); g.add(limb([fx, wy(214, z), z], [fx, y - 3, z], 0.7, M.dark));
    g.add(ball([fx, y, z], 3.4, M.lamp));
    const l = new THREE.PointLight(0xffc070, 420, 70, 2); l.position.set(fx, y, z + 8); g.add(l);
  }
  add('mid', tiled(g));
}

// ---- 5. ground.png: grass icing over plum soil; front.png: tufts and flowers on the near edge of the lawn -----------------------
const ZB = -62, ZF = 26;
{
  const g = new THREE.Group(), L = 1040, r = rnd(21);            // 1040 = 2 periods; the bump map repeats every 260
  const grassWide = M.grass.clone(); grassWide.bumpMap = bumpTex(4, 1);
  const soilWide = M.soil.clone(); soilWide.bumpMap = bumpTex(4, 1);
  const top = new THREE.Mesh(new THREE.PlaneGeometry(L, ZF - ZB, 1, 1), grassWide); top.rotation.x = -Math.PI / 2; top.position.set(FW / 2, 0, (ZF + ZB) / 2); top.receiveShadow = true; g.add(top);
  const lipMat = M.grass.clone(); lipMat.bumpMap = bumpTex(1, 4);
  const lip = new THREE.Mesh(new THREE.CylinderGeometry(3.6, 3.6, L, 24), lipMat); lip.rotation.z = Math.PI / 2; lip.position.set(FW / 2, -3.6, ZF - 3.4); lip.receiveShadow = true; g.add(lip);
  const soil = new THREE.Mesh(new THREE.PlaneGeometry(L, 110), soilWide); soil.position.set(FW / 2, -56, ZF - 4); soil.receiveShadow = true; g.add(soil);
  const band = limb([-400, -30, ZF - 4.6], [FW + 400, -30, ZF - 4.6], 5, M.soil2); band.scale.z = 0.25; shadows(band, false, true); g.add(band);
  const per = new THREE.Group();                                  // everything that is placed at random: one period, then copies
  for (let i = 0; i < 80; i++) {                                  // icing drips, 80 x 6.5 = 520
    const fx = 3.25 + i * 6.5, len = 2.5 + r() * r() * 11, rr = 3.5 + r() * 0.6;
    per.add(shadows(limb([fx, -3, ZF - 3.4], [fx, -3 - len, ZF - 3.2], rr, M.grass), true, true));
  }
  for (let i = 0; i < 30; i++) {                                  // pebbles pressed into the soil
    const fx = r() * FW, y = -16 - r() * 30, rr = 1.6 + r() * 3.2;
    per.add(shadows(ball([fx, y, ZF - 4.2], rr, r() < 0.12 ? M.pink : M.stone, 1.15, 0.9, 0.5), true, true));
  }
  for (let i = 0; i < 28; i++) {                                  // tufts, bushes and tiny flowers at the back of the lawn
    const fx = r() * FW, z = -58 + r() * 26, k = r();
    if (k < 0.3) per.add(shadows(ball([fx, 2, z], 5 + r() * 4, M.grassDark, 1.2, 0.85, 1)));
    else if (k < 0.7) { for (let j = -1; j <= 1; j++) per.add(shadows(limb([fx + j * 1.6, 0, z], [fx + j * 3.2, 5 + r() * 3, z], 1.1, M.grassDark, 0.5))); }
    else { per.add(shadows(limb([fx, 0, z], [fx, 5, z], 0.5, M.grassDark))); per.add(shadows(ball([fx, 6, z], 1.9, r() < 0.5 ? M.white : M.coat))); }
  }
  g.add(tiled(per));
  add('ground', g);
}
{
  const per = new THREE.Group(), r = rnd(77);
  for (let i = 0; i < 13; i++) {
    const fx = 20 + i * 40 + (r() - 0.5) * 22, z = 15 + r() * 7, k = i % 4;
    if (k === 0 || k === 2) { for (let j = -2; j <= 2; j++) per.add(shadows(limb([fx + j * 1.7, 0, z], [fx + j * 3.6, 7 + r() * 5 - Math.abs(j) * 1.2, z], 1.3, M.grassDark, 0.5))); }
    else if (k === 1) { per.add(shadows(limb([fx, 0, z], [fx + 0.6, 8, z], 0.6, M.grassDark))); per.add(shadows(ball([fx + 0.6, 9, z], 2.6, r() < 0.5 ? M.white : M.pink))); per.add(shadows(ball([fx + 0.6, 9.3, z + 1.6], 1.1, M.coat))); per.add(shadows(ball([fx - 3, 1.5, z + 1], 2.6, M.grassDark, 1.2, 0.8, 1))); }
    else { per.add(shadows(limb([fx, 0, z], [fx, 4.4, z], 1.5, M.white, 1.2))); per.add(shadows(ball([fx, 5.6, z], 4.2, M.pink, 1, 0.62, 1))); per.add(ball([fx - 1.6, 6.6, z + 2.6], 0.8, M.white)); per.add(ball([fx + 1.8, 6.2, z + 2.8], 0.6, M.white)); }
  }
  add('front', tiled(per));
}

// ---- 6. the runner, in parts, rest pose (standing at x = 110, limbs hanging down) --------------------------------------------
const RX = 110, ZL = 4.2, ZA = 8.6, HIP = [0.4, 15.6], SH = [0.8, 28.2];
{
  const g = new THREE.Group();
  const coat = new THREE.Mesh(new THREE.LatheGeometry([[0, -5.6], [9.3, -5.6], [10.1, -4.4], [9.3, -0.5], [7.6, 5], [5.6, 9.4], [0, 10.4]].map(([a, b]) => new THREE.Vector2(a, b)), 48), M.coat);
  coat.position.set(0.6, 23.4, 0); g.add(coat);
  g.add(ball([1.4, 31.2, 0], 7.0, M.scarf, 1.05, 0.5, 1.05));
  const tail = (pts, r0) => { for (let i = 0; i < pts.length - 1; i++) g.add(limb(pts[i], pts[i + 1], r0 * (1 - i * 0.14), M.scarf, r0 * (1 - (i + 1) * 0.14))); };
  tail([[-4, 31.4, 3], [-11, 33.6, 3.6], [-17.4, 32.2, 4], [-23, 34.6, 4.2]], 2.5);
  tail([[-4, 30.6, -2], [-10, 29.4, -2.6], [-15.6, 31, -3]], 2.2);
  const head = [2.6, 41.2];
  g.add(ball([head[0], head[1], 0], 11.4, M.coat));
  g.add(limb([head[0] - 6.5, head[1] + 6.5, 0], [head[0] - 13.5, head[1] + 10.5, 0], 5.0, M.coat, 1.7));
  const F = [head[0] + 4.0, head[1] - 0.9, 5.2], fr = 8.7;      // the face is turned a little to the viewer
  g.add(ball(F, fr, M.face));
  const on = (d, k = 1) => { const n = Math.hypot(...d); return [F[0] + d[0] / n * fr * k, F[1] + d[1] / n * fr * k, F[2] + d[2] / n * fr * k]; };
  const e1 = on([0.80, 0.16, 0.58]), e2 = on([0.22, 0.16, 0.96]);
  const eyes = new THREE.Group(); eyes.add(ball(e1, 1.5, M.eye, 0.85, 1.25, 0.85), ball(e2, 1.6, M.eye, 0.9, 1.25, 0.9)); g.add(eyes);
  g.add(ball(on([0.30, -0.42, 0.86], 0.93), 2.1, M.cheek, 1, 0.75, 0.6));
  g.add(ball(on([0.93, -0.2, 0.3], 0.97), 1.3, M.face));
  const ouch = new THREE.Group();                                // after a crash: X eyes and a round mouth
  for (const [e, s] of [[e1, 1.5], [e2, 1.9]]) for (const d of [1, -1]) ouch.add(limb([e[0] - s * 0.8, e[1] - s * d, e[2] + 0.5], [e[0] + s * 0.8, e[1] + s * d, e[2] + 0.5], 0.5, M.eye));
  ouch.add(ball(on([0.52, -0.5, 0.7], 1.0), 1.5, M.eye, 1, 1.1, 0.5));
  ouch.visible = false; g.add(ouch); G.ouch = ouch; G.eyes = eyes;
  shadows(g); g.position.set(RX, 0, 0); add('torso', g);
  const leg = (name, z) => {
    const l = new THREE.Group(), h = [HIP[0], HIP[1], z], knee = [0.4, 10.2, z], ankle = [0.4, 4.8, z];
    l.add(limb(h, knee, 4.0, M.legs, 3.6)); l.add(limb(knee, ankle, 3.6, M.legs, 3.3));
    l.add(limb([0.2, 4.15, z], [6.6, 3.95, z], 4.2, M.boot, 3.9)); l.add(ball([0.3, 5.9, z], 4.3, M.boot, 1, 0.75, 1));
    shadows(l); l.position.set(RX, 0, 0); add(name, l);
  };
  leg('leg_front', ZL); leg('leg_back', -ZL);
  const arm = (name, z) => {
    const a = new THREE.Group(), s = [SH[0], SH[1], z], elbow = [0.8, 22, z], hand = [1.2, 16.6, z];
    a.add(limb(s, elbow, 3.5, M.coat, 3.3)); a.add(limb(elbow, hand, 3.3, M.coat, 3.1)); a.add(ball(hand, 3.3, M.face));
    shadows(a); a.position.set(RX, 0, 0); add(name, a);
  };
  arm('arm_front', ZA); arm('arm_back', -ZA);
}

// ---- 7. obstacles: glowing crystals and a firefly -----------------------------------------------------------------------------
const OX = 300;
function crystal(h, r, mat, tilt = 0) {
  const g = new THREE.Group(), cap = r * 1.25;
  const body = new THREE.Mesh(new THREE.CylinderGeometry(r, r * 0.78, h - cap, 6), mat); body.position.y = (h - cap) / 2; g.add(body);
  const top = new THREE.Mesh(new THREE.ConeGeometry(r, cap, 6), mat); top.position.y = h - cap / 2; g.add(top);
  g.rotation.z = tilt; g.rotation.y = 0.3 + tilt;
  return g;
}
function pool(color, rx) {                  // the light the crystals throw on the lawn, baked into the sprite
  const c = document.createElement('canvas'); c.width = c.height = 128; const x = c.getContext('2d'), g = x.createRadialGradient(64, 64, 0, 64, 64, 64);
  const col = new THREE.Color(color), rgb = `${col.r * 255 | 0},${col.g * 255 | 0},${col.b * 255 | 0}`;
  g.addColorStop(0, `rgba(${rgb},0.75)`); g.addColorStop(0.45, `rgba(${rgb},0.3)`); g.addColorStop(1, `rgba(${rgb},0)`);
  x.fillStyle = g; x.fillRect(0, 0, 128, 128);
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace;
  const m = new THREE.Mesh(new THREE.PlaneGeometry(rx * 2, 34), new THREE.MeshBasicMaterial({ map: t, transparent: true, depthWrite: false, fog: false, toneMapped: false }));
  m.rotation.x = -Math.PI / 2; m.position.set(0, 0.06, 3); m.renderOrder = -1; return m;
}
function cluster(parts, mat, light, lh, wide = 1) {
  const g = new THREE.Group();
  for (const [x, h, r, tilt, z] of parts) { const c = crystal(h, r, mat, tilt); c.position.set(x, -0.5, z || 0); g.add(c); }
  g.add(ball([0, 0, 0], 9, M.rock, 1.35 * wide, 0.3, 1.1)); g.add(ball([-8 * wide, 0.5, 4], 3.4, M.rock, 1, 0.7, 1)); g.add(ball([9 * wide, 0.5, 5], 2.6, M.rock, 1, 0.7, 1));
  shadows(g, false, false);
  g.add(pool(light, 22 * wide));
  const l = new THREE.PointLight(light, 2200, 110, 2); l.position.set(0, lh, 16); g.add(l);
  return g;
}
add('ob_small', cluster([[0, 28.6, 6.4, 0.04], [-7.4, 18, 4.6, 0.36, 2], [7.6, 15, 4.4, -0.42, 3], [2, 11, 3.6, -0.1, 8]], M.cyan, 0x38e6ff, 14)).position.set(OX, 0, 0);
add('ob_tall', cluster([[-1, 47, 7.4, -0.03], [7.4, 27, 5.2, -0.3, 3], [-8, 17, 4.4, 0.38, 3]], M.magenta, 0xff4fc8, 22)).position.set(OX, 0, 0);
add('ob_wide', cluster([[-21, 15, 4.4, 0.42, 2], [-12.5, 23, 5.4, 0.14], [-1, 28.6, 6.6, -0.03], [9.5, 21, 5.2, -0.16, 1], [18, 26, 5.6, 0.06], [24.5, 13, 4.0, -0.5, 3], [4, 10, 3.6, 0.2, 9], [-7, 9, 3.2, -0.2, 9]], M.amber, 0xff9a2a, 14, 2.5)).position.set(OX, 0, 0);
const BY = 62 / C, BCY = 8.2, WING = [1, BCY + 6.6, 3];
{
  const g = new THREE.Group();             // the firefly, flying LEFT
  g.add(ball([7, BCY, 0], 8.2, M.lime, 1.35, 1, 1));
  g.add(ball([-6.5, BCY + 0.6, 0], 6.6, M.dark));
  g.add(ball([-14.6, BCY + 0.2, 0], 5.0, M.dark));
  g.add(ball([-17.4, BCY + 1.2, 3.4], 1.7, M.white)); g.add(ball([-18.3, BCY + 1.2, 4.2], 0.9, M.eye));
  g.add(limb([-15.5, BCY + 4, 1], [-19.2, BCY + 9.6, 1.6], 0.55, M.dark)); g.add(ball([-19.2, BCY + 9.6, 1.6], 1.1, M.dark));
  const far = new THREE.Mesh(new THREE.SphereGeometry(1, 32, 20), M.wing); far.scale.set(10, 1.0, 5); far.position.set(9, BCY + 9.6, -3); far.rotation.set(-0.5, 0, 0.22); g.add(far);   // the far wing stays on the body
  shadows(g, true, false); g.position.set(OX, BY, 0); add('bird_body', g);
  const w = new THREE.Group();             // the near wing flaps about its root
  const m = new THREE.Mesh(new THREE.SphereGeometry(1, 32, 20), M.wing); m.scale.set(11, 1.0, 5.5); m.position.set(10.4, 0, 0); m.rotation.x = 0.5; w.add(m);
  w.rotation.z = 0.5; w.position.set(OX + WING[0], BY + WING[1], WING[2]); add('bird_wing', w);
}

// ---- 8. bonus flight, effects ------------------------------------------------------------------------------------------------------
function starMesh(R, r, depth, mat) {
  const s = new THREE.Shape();
  for (let i = 0; i < 10; i++) { const a = Math.PI / 2 + i * Math.PI / 5, q = i % 2 ? r : R; i ? s.lineTo(Math.cos(a) * q, Math.sin(a) * q) : s.moveTo(Math.cos(a) * q, Math.sin(a) * q); }
  s.closePath();
  const bev = R * 0.2;
  const m = new THREE.Mesh(new THREE.ExtrudeGeometry(s, { depth, bevelEnabled: true, bevelThickness: bev, bevelSize: bev, bevelSegments: 6 }), mat);
  m.geometry.translate(0, 0, -depth / 2); return m;
}
{
  const g = new THREE.Group();             // a shooting star, 60 long, flying right
  const tail = (pts, r0, mat) => { for (let i = 0; i < pts.length - 1; i++) { const k0 = 1 - i / (pts.length - 1), k1 = 1 - (i + 1) / (pts.length - 1); g.add(limb(pts[i], pts[i + 1], r0 * (0.12 + 0.88 * k0), mat, r0 * (0.12 + 0.88 * k1))); } };
  tail([[6, 1, -2], [-8, 2.4, -2], [-22, 1.2, -2], [-36, 2.6, -2], [-46, 1.6, -2]], 6.4, M.scarf);
  tail([[6, -3, 0], [-6, -4.6, 0], [-18, -3.4, 0], [-30, -4.4, 0]], 4.6, M.pink);
  tail([[6, 5, 1], [-5, 7.4, 1], [-15, 6.2, 1], [-24, 7.2, 1]], 3.6, M.cloud);
  const s = starMesh(11.2, 5.6, 4, M.starGlow); s.rotation.z = -0.32; s.position.set(1.6, 0.6, 2); g.add(s);
  g.add(ball([3.4, 1.6, 6.4], 1.3, M.eye, 0.85, 1.25, 0.6)); g.add(ball([8.2, 1.9, 6.2], 1.3, M.eye, 0.85, 1.25, 0.6));
  g.add(ball([1.0, -1.4, 6.2], 1.5, M.cheek, 1, 0.7, 0.4));
  shadows(g, true, true); g.position.set(270, 60, 0); add('plane', g);
}
{ const s = starMesh(2.6, 1.3, 1, M.starGlow); s.rotation.z = 0.3; s.position.set(260, 60, 0); add('scrap', s); }
{ const s = starMesh(6.6, 3.3, 2.4, M.starGlow); s.rotation.set(-0.25, 0.4, 0.2); s.position.set(260, 60, 0); s.castShadow = s.receiveShadow = true; add('star', s); }
{ const g = new THREE.Group(); for (const [x, y, r] of [[-6, 3, 3.6], [-1, 4.6, 4.6], [5, 3.4, 3.8], [9.4, 2.2, 2.3], [-9.6, 2, 2.1]]) g.add(ball([x, y, 0], r, M.puff)); g.position.set(260, 0, 0); add('dust', g); }

const catcher = new THREE.Mesh(new THREE.PlaneGeometry(400, 120), new THREE.ShadowMaterial({ opacity: 0.4, color: 0x1c0a44 }));
catcher.rotation.x = -Math.PI / 2; catcher.position.set(OX, 0.02, 0); catcher.receiveShadow = true; world.add(catcher);

// ---- 9. passes ------------------------------------------------------------------------------------------------------------------------
const AP = 0.0062, glow = { threshold: 0.8, radius: 16, strength: 0.5 }, glowOb = { threshold: 0.8, radius: 14, strength: 0.32 };
const limbPts = (z, p) => ({ pivot: V(RX + p[0], p[1], z) });
(async () => {
  await runPasses(st, DIR, world, [
    { name: 'sky', show: [G.sky], full: true, ap: AP, post: (c) => { vignette(c, 0.28); grain(c, 1.4); } },
    { name: 'far', show: [G.far], strip: true, ap: AP },
    { name: 'mid', show: [G.mid], strip: true, ap: AP, bloom: glow },
    { name: 'ground', show: [G.ground], strip: true, toBottom: true, ap: AP },
    { name: 'front', show: [G.front], strip: true, ap: AP },
    { name: 'cloud_a', show: [G.cloud_a], ap: AP }, { name: 'cloud_b', show: [G.cloud_b], ap: AP },
    { name: 'torso', show: [G.torso], points: { feet: V(RX, 0, 0), arm_back: V(RX + SH[0], SH[1], -ZA), arm_front: V(RX + SH[0], SH[1], ZA), leg_back: V(RX + HIP[0], HIP[1], -ZL), leg_front: V(RX + HIP[0], HIP[1], ZL) } },
    { name: 'raw/torso_ouch', show: [G.torso], sameRect: 'torso', before: () => { G.ouch.visible = true; G.eyes.visible = false; }, after: () => { G.ouch.visible = false; G.eyes.visible = true; } },
    { name: 'arm_back', show: [G.arm_back], points: limbPts(-ZA, SH) }, { name: 'arm_front', show: [G.arm_front], points: limbPts(ZA, SH) },
    { name: 'leg_back', show: [G.leg_back], points: limbPts(-ZL, HIP) }, { name: 'leg_front', show: [G.leg_front], points: limbPts(ZL, HIP) },
    { name: 'ob_small', show: [G.ob_small], shadow: true, bloom: glowOb, points: { base: V(OX, 0, 0) } },
    { name: 'ob_tall', show: [G.ob_tall], shadow: true, bloom: glowOb, points: { base: V(OX, 0, 0) } },
    { name: 'ob_wide', show: [G.ob_wide], shadow: true, bloom: glowOb, points: { base: V(OX, 0, 0) } },
    { name: 'bird_body', show: [G.bird_body], bloom: { ...glow, strength: 0.3 }, points: { centre: V(OX, BY + BCY, 0), low: V(OX, BY, 0), wing: V(OX + WING[0], BY + WING[1], WING[2]) } },
    { name: 'bird_wing', show: [G.bird_wing], points: { pivot: V(OX + WING[0], BY + WING[1], WING[2]) } },
    { name: 'plane', show: [G.plane], bloom: glow },
    { name: 'scrap', show: [G.scrap], bloom: glow }, { name: 'star', show: [G.star] }, { name: 'dust', show: [G.dust] },
  ], { key, lightR: 60, catcher });
  await done();
})();
