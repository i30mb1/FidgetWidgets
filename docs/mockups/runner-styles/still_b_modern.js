// Runner, style B "clay dusk": a soft toy diorama at blue hour. A kid in a yellow raincoat runs through a lantern
// forest; everything that glows (crystals, the firefly) is an obstacle.
// Run: python tools/run.py "style=b"  ->  b_modern.png (1560x780). Layout numbers are in frame units (see common.js).
import { THREE, Q, log, stage, accumulate, bloom, vignette, grain, rounded, save, done, limb, ball, rbox, shadows, rnd, toFrame, FW, FH, W, H, PX, GROUND, TILT } from './common.js';

const st = stage({ toneMapping: THREE.NeutralToneMapping || THREE.ACESFilmicToneMapping, exposure: 1.0 });
const { renderer, scene } = st;
const S = Math.sin(TILT), C = Math.cos(TILT);
const wy = (fy, z) => (GROUND + z * S - fy) / C;        // world y that lands on frame y at depth z
const FOG = 0xc8609c;
scene.background = new THREE.Color(0x2a1c66);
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
const bump = (() => {                       // soft hand-made unevenness
  const c = document.createElement('canvas'); c.width = c.height = 256; const x = c.getContext('2d'), r = rnd(11);
  x.fillStyle = '#808080'; x.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 900; i++) { const v = r() < 0.5 ? 255 : 0, R = 3 + r() * 14, px = r() * 256, py = r() * 256; for (const [ox, oy] of [[0, 0], [256, 0], [0, 256], [-256, 0], [0, -256]]) { const g = x.createRadialGradient(px + ox, py + oy, 0, px + ox, py + oy, R); g.addColorStop(0, `rgba(${v},${v},${v},0.16)`); g.addColorStop(1, `rgba(${v},${v},${v},0)`); x.fillStyle = g; x.fillRect(px + ox - R, py + oy - R, R * 2, R * 2); } }
  const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(3, 2); return t;
})();
const clay = (color, o = {}) => new THREE.MeshPhysicalMaterial({ color, roughness: 0.72, sheen: 0.7, sheenRoughness: 0.5, sheenColor: new THREE.Color(color).lerp(new THREE.Color(0xffffff), 0.45), bumpMap: bump, bumpScale: 0.5, ...o });
const glowMat = (color, k = 1.0) => new THREE.MeshPhysicalMaterial({ color, emissive: color, emissiveIntensity: k, roughness: 0.25, clearcoat: 1.0, clearcoatRoughness: 0.2, flatShading: true, fog: false });
const M = {
  coat: clay(0xf7b500, { sheen: 0.3 }), face: clay(0xffdcc0, { emissive: 0xffdcc0, emissiveIntensity: 0.08 }), legs: clay(0x2c2470), boot: clay(0xfff3e6, { emissive: 0xfff3e6, emissiveIntensity: 0.06 }),
  scarf: clay(0xff4f5e, { emissive: 0xff4f5e, emissiveIntensity: 0.12 }), eye: new THREE.MeshPhysicalMaterial({ color: 0x1a1030, roughness: 0.15, clearcoat: 1 }), cheek: clay(0xff8f8f),
  grass: clay(0x14a886, { sheen: 0.25 }), grassDark: clay(0x0f7f78, { sheen: 0.25 }), soil: clay(0x4a2478), soil2: clay(0x6a35a0), stone: clay(0x7a58c4), rock: clay(0x3a2a70),
  hillFar: clay(0x6a4fc0), hillMid: clay(0x3f339a), trunk: clay(0x4a2f80), teal: clay(0x1fa3a0), tealDeep: clay(0x23709c), pink: clay(0xe8508f), plum: clay(0x8a4fd0),
  cloud: clay(0xffc0d8, { emissive: 0xff9ac0, emissiveIntensity: 0.25 }), white: clay(0xfff6ee),
  lamp: new THREE.MeshBasicMaterial({ color: 0xffd98a, fog: false }),
  cyan: glowMat(0x12c8f0, 0.42), magenta: glowMat(0xf02fb0, 0.42), lime: new THREE.MeshPhysicalMaterial({ color: 0xb4f03c, emissive: 0xa8f030, emissiveIntensity: 0.55, roughness: 0.3, fog: false }),
  wing: new THREE.MeshPhysicalMaterial({ color: 0xeafcff, roughness: 0.2, transparent: true, opacity: 0.55, depthWrite: false, side: THREE.DoubleSide, emissive: 0xbfe8ff, emissiveIntensity: 0.3 }),
  dark: clay(0x241848),
};
const world = new THREE.Group(); scene.add(world);

// ---- 3. sky: gradient, sun, stars, clouds ---------------------------------------------------------------------------------
{
  const Z = -345;
  const c = document.createElement('canvas'); c.width = 1040; c.height = 520; const x = c.getContext('2d');
  const g = x.createLinearGradient(0, 0, 0, 520);
  g.addColorStop(0, '#231a6e'); g.addColorStop(0.28, '#4a2f9c'); g.addColorStop(0.47, '#a044b0'); g.addColorStop(0.6, '#f0669a'); g.addColorStop(0.7, '#ff9d7c'); g.addColorStop(1, '#ffb98a');
  x.fillStyle = g; x.fillRect(0, 0, 1040, 520);
  const sun = [330 * 2, 142 * 2];
  const h = x.createRadialGradient(sun[0], sun[1], 0, sun[0], sun[1], 300);
  h.addColorStop(0, 'rgba(255,225,170,0.85)'); h.addColorStop(0.25, 'rgba(255,170,140,0.45)'); h.addColorStop(1, 'rgba(255,120,160,0)');
  x.fillStyle = h; x.fillRect(0, 0, 1040, 520);
  { const d = x.createRadialGradient(sun[0], sun[1] - 10, 0, sun[0], sun[1], 54); d.addColorStop(0, '#fff6d8'); d.addColorStop(0.8, '#ffe0a0'); d.addColorStop(0.96, '#ffc890'); d.addColorStop(1, 'rgba(255,190,140,0)'); x.fillStyle = d; x.beginPath(); x.arc(sun[0], sun[1], 54, 0, 7); x.fill(); }
  const r = rnd(5);
  for (let i = 0; i < 90; i++) { const px = r() * 1040, py = r() * r() * 230, a = 0.35 + r() * 0.6, R = 0.8 + r() * 1.6; x.fillStyle = `rgba(255,240,255,${a})`; x.beginPath(); x.arc(px, py, R, 0, 7); x.fill(); }
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace;
  const sky = new THREE.Mesh(new THREE.PlaneGeometry(FW + 60, (FH + 60) / C), new THREE.MeshBasicMaterial({ map: t, fog: false, toneMapped: false }));
  sky.position.set(FW / 2, wy(FH / 2, Z), Z); world.add(sky);
  const cloud = (fx, fy, s, z = -300) => {
    const g = new THREE.Group();
    for (const [dx, dy, rr] of [[-15, 0, 8], [-5, 4, 11], [7, 5, 12.5], [19, 0, 8.5], [1, -2, 10], [-25, -2, 5], [28, -2, 5]]) g.add(ball([dx, dy, 0], rr, M.cloud, 1, 0.8, 1));
    g.scale.setScalar(s); g.position.set(fx, wy(fy, z), z); world.add(g);
  };
  cloud(196, 62, 1.0); cloud(404, 98, 0.62); cloud(60, 112, 0.7);
}

// ---- 4. hills and the lantern forest ------------------------------------------------------------------------------------------
{
  const hills = (z, mat, list) => list.forEach(([fx, top, rx, ry]) => { const y = wy(top, z) - ry; const m = ball([fx, y, z], 1, mat, rx, ry, 9); m.receiveShadow = true; world.add(m); });
  hills(-320, M.hillFar, [[40, 132, 130, 70], [210, 150, 120, 60], [330, 160, 90, 50], [470, 126, 150, 80]]);
  hills(-215, M.hillMid, [[-20, 162, 110, 60], [130, 170, 100, 46], [290, 176, 120, 44], [440, 164, 110, 54], [560, 168, 80, 50]]);
  const tree = (fx, top, r, mat, z = -115, kind = 0) => {
    const g = new THREE.Group(), base = wy(214, z), yTop = wy(top, z);
    const tr = limb([0, base, 0], [0, yTop - r, 0], r * 0.2, M.trunk, r * 0.14); g.add(tr);
    if (kind === 0) { g.add(ball([0, yTop - r, 0], r, mat)); g.add(ball([-r * 0.62, yTop - r * 1.75, r * 0.2], r * 0.62, mat)); g.add(ball([r * 0.66, yTop - r * 1.55, r * 0.25], r * 0.55, mat)); }
    if (kind === 1) { for (let i = 0; i < 3; i++) g.add(ball([0, yTop - r * 0.7 - i * r * 0.95, 0], r * (0.62 + i * 0.2), mat, 1, 0.78, 1)); }
    if (kind === 2) { g.add(ball([0, yTop - r * 1.3, 0], r, mat, 0.72, 1.3, 0.72)); }
    g.position.set(fx, 0, z); shadows(g); world.add(g);
  };
  tree(22, 128, 20, M.tealDeep, -150, 0); tree(64, 150, 13, M.plum, -150, 2); tree(176, 140, 17, M.tealDeep, -150, 1); tree(250, 132, 21, M.plum, -150, 0); tree(352, 146, 14, M.tealDeep, -150, 2); tree(398, 122, 22, M.tealDeep, -150, 1); tree(506, 138, 19, M.plum, -150, 0);
  tree(-24, 150, 15, M.teal, -92, 1); tree(44, 134, 19, M.teal, -92, 0); tree(168, 158, 12, M.pink, -92, 2); tree(214, 150, 15, M.teal, -92, 1); tree(318, 138, 18, M.pink, -92, 0); tree(372, 160, 11, M.teal, -92, 2); tree(452, 144, 17, M.teal, -92, 0); tree(528, 152, 14, M.pink, -92, 1);
  // lanterns on thin posts between the trees
  for (const [fx, fy, z] of [[136, 154, -120], [282, 160, -120], [424, 150, -120], [36, 166, -70], [246, 170, -70], [486, 168, -70]]) {
    const y = wy(fy, z); world.add(limb([fx, wy(214, z), z], [fx, y - 3, z], 0.7, M.dark));
    world.add(ball([fx, y, z], 3.4, M.lamp));
    const l = new THREE.PointLight(0xffc070, 420, 70, 2); l.position.set(fx, y, z + 8); scene.add(l);
  }
}

// ---- 5. the ground: grass icing over plum soil ---------------------------------------------------------------------------------
{
  const ZB = -62, ZF = 26, L = 720, r = rnd(21);
  const top = new THREE.Mesh(new THREE.PlaneGeometry(L, ZF - ZB, 1, 1), M.grass); top.rotation.x = -Math.PI / 2; top.position.set(FW / 2, 0, (ZF + ZB) / 2); top.receiveShadow = true; world.add(top);
  const lip = new THREE.Mesh(new THREE.CylinderGeometry(3.6, 3.6, L, 24), M.grass); lip.rotation.z = Math.PI / 2; lip.position.set(FW / 2, -3.6, ZF - 3.4); lip.receiveShadow = true; world.add(lip);
  for (let fx = -20; fx < FW + 24; fx += 6.4) {                 // icing drips
    const len = 2.5 + r() * r() * 11, rr = 3.5 + r() * 0.6;
    const d = limb([fx, -3, ZF - 3.4], [fx, -3 - len, ZF - 3.2], rr, M.grass); shadows(d, true, true); world.add(d);
  }
  const soil = new THREE.Mesh(new THREE.PlaneGeometry(L, 90), M.soil); soil.position.set(FW / 2, -48, ZF - 4); soil.receiveShadow = true; world.add(soil);
  const band = limb([-60, -30, ZF - 4.6], [FW + 60, -30, ZF - 4.6], 5, M.soil2); band.scale.z = 0.25; shadows(band, false, true); world.add(band);
  for (let i = 0; i < 30; i++) {                                 // pebbles pressed into the soil
    const fx = -10 + r() * (FW + 20), y = -16 - r() * 30, rr = 1.6 + r() * 3.2;
    const p = ball([fx, y, ZF - 4.2], rr, r() < 0.12 ? M.pink : M.stone, 1.15, 0.9, 0.5); shadows(p, true, true); world.add(p);
  }
  // tufts, bushes and tiny flowers at the back of the lawn (behind the runner's lane)
  for (let i = 0; i < 30; i++) {
    const fx = -10 + r() * (FW + 20), z = -58 + r() * 28, k = r();
    if (fx > 76 && fx < 146) continue;                           // keep the lawn behind the runner clean
    if (k < 0.3) { const b = ball([fx, 2, z], 5 + r() * 4, M.grassDark, 1.2, 0.85, 1); shadows(b); world.add(b); }
    else if (k < 0.7) { for (let j = -1; j <= 1; j++) { const t = limb([fx + j * 1.6, 0, z], [fx + j * 3.2, 5 + r() * 3, z], 1.1, M.grassDark, 0.5); shadows(t); world.add(t); } }
    else { const s = limb([fx, 0, z], [fx, 5, z], 0.5, M.grassDark); const f = ball([fx, 6, z], 1.9, r() < 0.5 ? M.white : M.coat); shadows(s); shadows(f); world.add(s, f); }
  }
  for (let i = 0; i < 16; i++) { const fx = r() * FW, z = 8 + r() * 14; const b = ball([fx, 0.3, z], 1.2 + r() * 1.4, r() < 0.5 ? M.white : M.stone, 1.2, 0.5, 1); shadows(b); world.add(b); }
}

// ---- 6. the runner --------------------------------------------------------------------------------------------------------------
function runner() {
  const g = new THREE.Group(), zl = 4.2, za = 8.6;
  const hip = [0, 17.5], chest = [2.6, 27], head = [5.2, 41.2];
  // legs first (navy), boots (cream)
  const leg = (z, knee, ankle, toe) => {
    g.add(limb([hip[0], hip[1], z], [knee[0], knee[1], z], 4.0, M.legs, 3.6));
    g.add(limb([knee[0], knee[1], z], [ankle[0], ankle[1], z], 3.6, M.legs, 3.3));
    const b = limb([ankle[0], ankle[1], z], [toe[0], toe[1], z], 4.2, M.boot, 3.9); g.add(b);
    g.add(ball([ankle[0], ankle[1] + 1.6, z], 4.3, M.boot, 1, 0.75, 1));
  };
  leg(zl, [8.2, 13.2], [8.8, 5.8], [14.4, 5.2]);             // near leg forward
  leg(-zl, [-5.2, 11.2], [-13.6, 12.6], [-16.4, 8.2]);       // far leg kicked back
  // raincoat: a bell
  const coat = new THREE.Mesh(new THREE.LatheGeometry([[0, -9], [9.6, -9], [10.4, -7.6], [9.4, -2], [7.6, 5], [5.6, 9.4], [0, 10.4]].map(([a, b]) => new THREE.Vector2(a, b)), 48), M.coat);
  coat.position.set(1.6, 23.4, 0); coat.rotation.z = -0.24; g.add(coat);
  const arm = (z, elbow, hand) => {
    const s = [chest[0] + 0.4, chest[1] + 1.4, z];
    g.add(limb(s, [elbow[0], elbow[1], z], 3.5, M.coat, 3.3));
    g.add(limb([elbow[0], elbow[1], z], [hand[0], hand[1], z], 3.3, M.coat, 3.1));
    g.add(ball([hand[0], hand[1], z], 3.3, M.face));
  };
  arm(za, [-6.4, 25.4], [-12.6, 21.6]);
  arm(-za, [9.4, 23.6], [15.2, 28.4]);
  // scarf: knot and two tails flying behind
  g.add(ball([3.4, 31.2, 0], 7.0, M.scarf, 1.05, 0.5, 1.05));
  const tail = (pts, r0) => { for (let i = 0; i < pts.length - 1; i++) g.add(limb(pts[i], pts[i + 1], r0 * (1 - i * 0.14), M.scarf, r0 * (1 - (i + 1) * 0.14))); };
  tail([[-2, 31.4, 3], [-9, 33.6, 3.6], [-15.4, 32.2, 4], [-21, 34.6, 4.2]], 2.5);
  tail([[-2, 30.6, -2], [-8, 29.4, -2.6], [-13.6, 31, -3]], 2.2);
  // head: hood with a face in it
  g.add(ball([head[0], head[1], 0], 11.4, M.coat));
  g.add(limb([head[0] - 6.5, head[1] + 6.5, 0], [head[0] - 13.5, head[1] + 10.5, 0], 5.0, M.coat, 1.7));
  const F = [head[0] + 4.0, head[1] - 0.9, 5.2], fr = 8.7;      // the face is turned a little to the viewer
  g.add(ball(F, fr, M.face));
  const on = (d, k = 1) => { const n = Math.hypot(...d); return [F[0] + d[0] / n * fr * k, F[1] + d[1] / n * fr * k, F[2] + d[2] / n * fr * k]; };
  g.add(ball(on([0.80, 0.16, 0.58]), 1.5, M.eye, 0.85, 1.25, 0.85));
  g.add(ball(on([0.22, 0.16, 0.96]), 1.6, M.eye, 0.9, 1.25, 0.9));
  g.add(ball(on([0.30, -0.42, 0.86], 0.93), 2.1, M.cheek, 1, 0.75, 0.6));
  g.add(ball(on([0.93, -0.2, 0.3], 0.97), 1.3, M.face));          // nose
  return shadows(g);
}
const kid = runner(); kid.position.set(110, 0.6, 0); world.add(kid);

// ---- 7. obstacles: glowing crystals and a firefly ------------------------------------------------------------------------------------
function crystal(h, r, mat, tilt = 0) {
  const g = new THREE.Group(), cap = r * 1.25;
  const body = new THREE.Mesh(new THREE.CylinderGeometry(r, r * 0.78, h - cap, 6), mat); body.position.y = (h - cap) / 2; g.add(body);
  const top = new THREE.Mesh(new THREE.ConeGeometry(r, cap, 6), mat); top.position.y = h - cap / 2; g.add(top);
  g.rotation.z = tilt; g.rotation.y = 0.3 + tilt;
  return g;
}
function cluster(parts, mat, light, lh) {
  const g = new THREE.Group();
  for (const [x, h, r, tilt, z] of parts) { const c = crystal(h, r, mat, tilt); c.position.set(x, -0.5, z || 0); g.add(c); }
  g.add(ball([0, 0, 0], 9, M.rock, 1.35, 0.3, 1.1)); g.add(ball([-8, 0.5, 4], 3.4, M.rock, 1, 0.7, 1)); g.add(ball([9, 0.5, 5], 2.6, M.rock, 1, 0.7, 1));
  shadows(g, false, false);
  const l = new THREE.PointLight(light, 2200, 110, 2); l.position.set(0, lh, 16); g.add(l);
  return g;
}
const low = cluster([[0, 28.6, 6.4, 0.04], [-7.4, 18, 4.6, 0.36, 2], [7.6, 15, 4.4, -0.42, 3], [2, 11, 3.6, -0.1, 8]], M.cyan, 0x38e6ff, 14); low.position.set(300, 0, 0); world.add(low);
const tall = cluster([[-1, 47, 7.4, -0.03], [7.4, 27, 5.2, -0.3, 3], [-8, 17, 4.4, 0.38, 3]], M.magenta, 0xff4fc8, 22); tall.position.set(430, 0, 0); world.add(tall);
function firefly() {             // 40 x 22, origin = lowest point
  const g = new THREE.Group(), cy = 8.2;
  g.add(ball([7, cy, 0], 8.2, M.lime, 1.35, 1, 1));           // glowing tail
  g.add(ball([-6.5, cy + 0.6, 0], 6.6, M.dark));              // thorax
  g.add(ball([-14.6, cy + 0.2, 0], 5.0, M.dark));             // head, looking at the runner
  g.add(ball([-17.4, cy + 1.2, 3.4], 1.7, M.white)); g.add(ball([-18.3, cy + 1.2, 4.2], 0.9, M.eye));
  g.add(limb([-15.5, cy + 4, 1], [-19.2, cy + 9.6, 1.6], 0.55, M.dark)); g.add(ball([-19.2, cy + 9.6, 1.6], 1.1, M.dark));
  for (const [z, rot] of [[3, -0.5], [-3, -0.25]]) { const w = new THREE.Mesh(new THREE.SphereGeometry(1, 32, 20), M.wing); w.scale.set(11, 1.0, 5.5); w.position.set(2.5, cy + 10.2, z); w.rotation.z = rot; w.rotation.x = z > 0 ? 0.5 : -0.5; g.add(w); }
  shadows(g, true, false);
  const l = new THREE.PointLight(0xb6ff3a, 900, 90, 2); l.position.set(8, cy, 12); g.add(l);
  return g;
}
const fly = firefly(); fly.position.set(480, 62 / C, 0); world.add(fly);

// ---- 8. score ---------------------------------------------------------------------------------------------------------------------------
function hud(c) {
  const x = c.getContext('2d');
  x.textBaseline = 'alphabetic';
  x.shadowColor = 'rgba(40,16,90,0.55)'; x.shadowBlur = 18; x.shadowOffsetY = 5;
  x.font = '800 104px Montserrat, "Segoe UI", Arial'; x.textAlign = 'right';
  const txt = '00342', right = W - 84, base = 150;
  const w = x.measureText(txt).width, w0 = x.measureText('342').width;
  x.fillStyle = 'rgba(255,255,255,0.38)'; x.fillText('00', right - w0, base);
  x.fillStyle = '#ffffff'; x.fillText('342', right, base);
  x.shadowBlur = 10; x.shadowOffsetY = 3;
  x.textAlign = 'left'; x.font = '600 38px Montserrat, "Segoe UI", Arial';
  x.fillStyle = 'rgba(255,255,255,0.72)'; x.fillText('рекорд', 88, 108);
  const wl = x.measureText('рекорд ').width;
  x.font = '800 38px Montserrat, "Segoe UI", Arial'; x.fillStyle = '#ffd24a'; x.fillText('128', 88 + wl + 4, 108);
  x.shadowColor = 'transparent';
}

// ---- 9. render ---------------------------------------------------------------------------------------------------------------------------
(async () => {
  await Promise.all([document.fonts.load('800 104px Montserrat'), document.fonts.load('600 38px Montserrat')]).catch(() => {});
  const c = accumulate(st, { key, lightR: 60, aperture: +(Q.get('ap') || 0.0062) });
  bloom(c, { threshold: 0.8, radius: 16, strength: 0.5 });
  vignette(c, 0.28);
  hud(c);
  grain(c, 1.4);
  await save('b_modern.png', rounded(c));
  await done();
})();
