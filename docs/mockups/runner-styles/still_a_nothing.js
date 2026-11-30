// Runner, style A "Nothing hardware": a little white articulated figure on a machined black deck.
// Run: python tools/run.py "style=a"  ->  a_nothing.png (1560x780). Layout numbers are in frame units (see common.js).
import { THREE, Q, log, stage, accumulate, bloom, vignette, grain, rounded, save, done, limb, ball, rbox, shadows, rnd, toFrame, FW, FH, W, H, PX, GROUND, TILT } from './common.js';

const RED = 0xd71921;
const st = stage({ toneMapping: THREE.ACESFilmicToneMapping, exposure: 1.0 });
const { renderer, scene } = st;
const BG = new THREE.Color(0x0a0a0b);
scene.background = BG;
scene.fog = new THREE.Fog(0x0a0a0b, 1240, 1720);       // view depth: z = 0 is 1200 away

const S = Math.sin(TILT), C = Math.cos(TILT);
const wy = (fy, z) => (GROUND + z * S - fy) / C;        // world y that lands on frame y at depth z

// ---- 1. studio --------------------------------------------------------------------------------------------------
function studio() {
  const s = new THREE.Scene();
  s.add(new THREE.Mesh(new THREE.SphereGeometry(60, 32, 16), new THREE.MeshBasicMaterial({ color: 0x060606, side: THREE.BackSide })));
  const fade = (() => {
    const c = document.createElement('canvas'); c.width = 4; c.height = 256;
    const x = c.getContext('2d'), g = x.createLinearGradient(0, 0, 0, 256);
    g.addColorStop(0, '#000'); g.addColorStop(0.5, '#888'); g.addColorStop(1, '#fff');
    x.fillStyle = g; x.fillRect(0, 0, 4, 256);
    return new THREE.CanvasTexture(c);
  })();
  const box = (w, h, pos, k, map = null) => {
    const m = new THREE.MeshBasicMaterial({ side: THREE.DoubleSide, map });
    m.color.setRGB(k, k, k);
    const p = new THREE.Mesh(new THREE.PlaneGeometry(w, h), m);
    p.position.set(...pos); p.lookAt(0, 0, 0); s.add(p);
  };
  box(26, 12, [-4, 16, 6], 6, fade);       // big top softbox, a little to the left
  box(3, 16, [-20, 6, 8], 7);              // tall strip, left: bright edge on every cylinder
  box(2, 12, [20, 5, 4], 3.2);             // weaker strip, right
  box(20, 5, [0, -3, 18], 1.6);            // low and in front: what the flat faces that look at the camera reflect
  box(24, 2, [0, 8, -18], 5);              // behind: rim on top edges
  const pm = new THREE.PMREMGenerator(renderer);
  const rt = pm.fromScene(s, 0.03);
  pm.dispose();
  return rt.texture;
}
scene.environment = studio();
scene.environmentIntensity = 1.0;

const key = new THREE.DirectionalLight(0xffffff, 2.2);
key.position.set(FW / 2 - 260, 620, 330);
key.target.position.set(FW / 2, 0, -20);
key.castShadow = true;
key.shadow.mapSize.set(4096, 4096);
Object.assign(key.shadow.camera, { left: -400, right: 400, top: 320, bottom: -320, near: 50, far: 1800 });
key.shadow.bias = -0.0004; key.shadow.normalBias = 0.25;
scene.add(key, key.target);
const rim = new THREE.DirectionalLight(0xffffff, 1.3); rim.position.set(-200, 420, -520); rim.target.position.set(260, 0, -120); scene.add(rim, rim.target);

// ---- 2. materials -----------------------------------------------------------------------------------------------
const tex = (w, h, draw, rx = 1, ry = 1) => {
  const c = document.createElement('canvas'); c.width = w; c.height = h; draw(c.getContext('2d'), w, h);
  const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(rx, ry); t.colorSpace = THREE.SRGBColorSpace; t.anisotropy = 8; return t;
};
const brushed = (() => {                    // fine horizontal brushing, used as a roughness and bump map
  const t = tex(512, 512, (x, w, h) => { const r = rnd(7); x.fillStyle = '#808080'; x.fillRect(0, 0, w, h); for (let i = 0; i < 2600; i++) { const v = 96 + r() * 80 | 0; x.fillStyle = `rgb(${v},${v},${v})`; x.fillRect(r() * w, r() * h, 60 + r() * 260, 1); } });
  t.colorSpace = THREE.NoColorSpace; return t;
})();
const M = {
  white: new THREE.MeshPhysicalMaterial({ color: 0xe9e6df, roughness: 0.5, clearcoat: 0.35, clearcoatRoughness: 0.45, emissive: 0xe9e6df, emissiveIntensity: 0.03, sheen: 0.4, sheenRoughness: 0.6, sheenColor: 0xffffff }),
  joint: new THREE.MeshStandardMaterial({ color: 0x1b1b1d, metalness: 0.85, roughness: 0.35 }),
  visor: new THREE.MeshPhysicalMaterial({ color: 0x050506, roughness: 0.12, clearcoat: 1, clearcoatRoughness: 0.05 }),
  alu: new THREE.MeshStandardMaterial({ color: 0xcfcfcc, metalness: 1, roughness: 0.34, roughnessMap: brushed, bumpMap: brushed, bumpScale: 0.25 }),
  aluSmooth: new THREE.MeshStandardMaterial({ color: 0xd6d6d4, metalness: 1, roughness: 0.2 }),
  graphite: new THREE.MeshStandardMaterial({ color: 0x2b2b2e, metalness: 0.9, roughness: 0.46, roughnessMap: brushed }),
  black: new THREE.MeshPhysicalMaterial({ color: 0x0e0e0f, metalness: 0.2, roughness: 0.6, clearcoat: 0.25, clearcoatRoughness: 0.5 }),
  gloss: new THREE.MeshPhysicalMaterial({ color: 0x08080a, roughness: 0.15, clearcoat: 1, clearcoatRoughness: 0.06 }),
  red: new THREE.MeshStandardMaterial({ color: RED, emissive: RED, emissiveIntensity: 1.0, roughness: 0.35 }),
  redPaint: new THREE.MeshPhysicalMaterial({ color: RED, roughness: 0.4, clearcoat: 0.6, clearcoatRoughness: 0.25, emissive: RED, emissiveIntensity: 0.35 }),
  frost: new THREE.MeshPhysicalMaterial({ color: 0xdfe3e6, roughness: 0.55, transmission: 0.85, thickness: 6, ior: 1.5, clearcoat: 0.4, clearcoatRoughness: 0.4, transparent: true, opacity: 1 }),
  far: new THREE.MeshPhysicalMaterial({ color: 0x34343a, metalness: 0.1, roughness: 0.55, clearcoat: 0.3, clearcoatRoughness: 0.4, fog: false }),
  farTop: new THREE.MeshStandardMaterial({ color: 0x5a5a60, metalness: 0.6, roughness: 0.4, fog: false }),
  farDark: new THREE.MeshStandardMaterial({ color: 0x1d1d20, metalness: 0.6, roughness: 0.55 }),
  steel: new THREE.MeshStandardMaterial({ color: 0xdadada, metalness: 1, roughness: 0.22 }),
  slot: new THREE.MeshStandardMaterial({ color: 0x040404, roughness: 0.9 }),
};

// ---- 3. far layer: a dot-matrix landscape on the back wall -------------------------------------------------------
const world = new THREE.Group(); scene.add(world);
{
  const Z = -330, P = 6.5, r = rnd(3);
  const hill1 = (x) => 150 - 30 * Math.sin(x * 0.0121 + 4.3) - 9 * Math.sin(x * 0.0363 + 2.0);
  const hill2 = (x) => 118 - 34 * Math.sin(x * 0.0121 + 1.2) - 8 * Math.sin(x * 0.0242 + 0.4);
  const lists = { sky: [], dim: [], mid: [], hi: [] };
  const moon = { x: 250, y: 70, r: 30 };
  for (let fy = 14; fy < 200; fy += P) for (let fx = -10; fx < FW + 10; fx += P) {
    const dm = Math.hypot(fx - moon.x, fy - moon.y);
    const d1 = fy - hill1(fx), d2 = fy - hill2(fx);
    if (d1 > 0) lists.mid.push([fx, fy, Math.min(1, 0.35 + d1 / 34) * 2.0]);
    else if (d2 > 0) lists.dim.push([fx, fy, Math.min(1, 0.3 + d2 / 40) * 1.7]);
    else if (dm < moon.r) lists.hi.push([fx, fy, 2.1 * Math.min(1, 0.45 + (moon.r - dm) / 14)]);
    else lists.sky.push([fx, fy, 0.45]);
  }
  const glow = tex(512, 256, (x, w, h) => {
    x.fillStyle = '#0b0b0c'; x.fillRect(0, 0, w, h);
    const g = x.createRadialGradient(w * 0.47, h * 0.42, 0, w * 0.47, h * 0.42, w * 0.5);
    g.addColorStop(0, '#34343a'); g.addColorStop(0.45, '#1c1c20'); g.addColorStop(1, '#0b0b0c');
    x.fillStyle = g; x.fillRect(0, 0, w, h);
  });
  const wall = new THREE.Mesh(new THREE.PlaneGeometry(FW + 40, (FH + 40) / C), new THREE.MeshBasicMaterial({ map: glow, fog: false }));
  wall.position.set(FW / 2, wy(FH / 2, Z - 2), Z - 2); world.add(wall);
  const put = (list, color) => {
    const m = new THREE.InstancedMesh(new THREE.CircleGeometry(1, 20), new THREE.MeshBasicMaterial({ color, fog: false }), list.length);
    const o = new THREE.Object3D();
    list.forEach(([fx, fy, rad], i) => { o.position.set(fx, wy(fy, Z), Z); o.scale.setScalar(rad); o.updateMatrix(); m.setMatrixAt(i, o.matrix); });
    world.add(m);
  };
  put(lists.sky, 0x26262b); put(lists.dim, 0x3a3a40); put(lists.mid, 0x5e5e64); put(lists.hi, 0xa9a7a1);
  const dot = new THREE.Mesh(new THREE.CircleGeometry(2.3, 24), new THREE.MeshBasicMaterial({ color: 0xd71921, fog: false }));
  dot.position.set(moon.x + moon.r + 13, wy(moon.y - moon.r + 6, Z), Z); world.add(dot);
}

// ---- 4. middle layers: a skyline of components --------------------------------------------------------------------
function capacitor(r, h, mat) {
  const g = new THREE.Group();
  const prof = [[0, 0], [r, 0], [r, h * 0.16], [r * 0.93, h * 0.19], [r, h * 0.22], [r, h - r * 0.18], [r * 0.86, h], [0, h]].map(([a, b]) => new THREE.Vector2(a, b));
  g.add(new THREE.Mesh(new THREE.LatheGeometry(prof, 48), mat));
  const top = new THREE.Mesh(new THREE.CylinderGeometry(r * 0.8, r * 0.8, 0.6, 40), M.farTop); top.position.y = h + 0.1; g.add(top);
  const band = new THREE.Mesh(new THREE.CylinderGeometry(r * 1.01, r * 1.01, h * 0.07, 40, 1, true), M.farTop); band.position.y = h * 0.8; g.add(band);
  return g;
}
function chipTower(w, h, d, mat) {
  const g = new THREE.Group();
  const b = rbox(w, h, d, 1.2, mat); b.position.y = h / 2; g.add(b);
  const lid = rbox(w * 0.84, 1, d * 0.8, 0.4, M.farTop); lid.position.y = h + 0.2; g.add(lid);
  const mark = new THREE.Mesh(new THREE.CircleGeometry(1.3, 16), M.farTop); mark.position.set(-w / 2 + 5, h - 5, d / 2 + 0.05); g.add(mark);
  return g;
}
function heatsink(w, h, d, n, mat) {
  const g = new THREE.Group();
  const base = rbox(w, h * 0.22, d, 0.6, mat); base.position.y = h * 0.11; g.add(base);
  for (let i = 0; i < n; i++) { const f = rbox(w / (n * 2 - 1), h, d, 0.4, mat); f.position.set(-w / 2 + (w / (n * 2 - 1)) * (2 * i + 0.5), h / 2, 0); g.add(f); }
  return g;
}
function pin(h, mat, tip) {
  const g = new THREE.Group();
  const c = new THREE.Mesh(new THREE.CylinderGeometry(0.9, 0.9, h, 16), mat); c.position.y = h / 2; g.add(c);
  const b = new THREE.Mesh(new THREE.CylinderGeometry(2.6, 3.2, 5, 24), mat); b.position.y = 2.5; g.add(b);
  if (tip) g.add(ball([0, h + 1.2, 0], 2.0, tip));
  return g;
}
function layer(z, baseFy, items) {           // items: [kind, frame x, top frame y, ...]
  const y0 = wy(baseFy, z), g = new THREE.Group();
  for (const it of items) {
    const [kind, fx, top] = it, h = wy(top, z) - y0;
    let o;
    if (kind === 'cap') o = capacitor(it[3], h, it[4]);
    if (kind === 'chip') o = chipTower(it[3], h, it[3] * 0.8, it[4]);
    if (kind === 'sink') o = heatsink(it[3], h, 26, it[5] || 5, it[4]);
    if (kind === 'pin') o = pin(h, it[3], it[4]);
    o.position.set(fx, y0, z); g.add(o);
  }
  return shadows(g, true, true);
}
// skyline (z = -120): graphite parts with bright edges, low and calm
world.add(layer(-120, 215, [
  ['chip', 10, 170, 40, M.far], ['cap', 52, 150, 13, M.far], ['pin', 76, 136, M.far, M.red], ['cap', 168, 166, 16, M.far], ['chip', 214, 174, 44, M.far], ['cap', 256, 156, 10, M.far],
  ['sink', 318, 166, 40, M.far, 6], ['cap', 362, 178, 13, M.far], ['pin', 376, 142, M.far, null], ['chip', 416, 170, 38, M.far], ['cap', 462, 154, 12, M.far], ['sink', 512, 168, 34, M.far, 5],
]));
// glyph light strips far behind: an arc and a bar, out of focus
{
  const gm = new THREE.MeshBasicMaterial({ color: 0x8f8d88, fog: false });
  const arc = new THREE.Mesh(new THREE.TorusGeometry(46, 1.7, 12, 64, Math.PI * 0.62), gm); arc.rotation.z = Math.PI * 0.2; arc.position.set(392, wy(150, -230), -230); world.add(arc);
}

// ---- 5. the deck ---------------------------------------------------------------------------------------------------
{
  const ZB = -50, ZF = 26, L = 700;
  const topTex = tex(64, 64, (x) => { x.fillStyle = '#17171a'; x.fillRect(0, 0, 64, 64); x.fillStyle = '#060607'; x.beginPath(); x.arc(32, 32, 9, 0, 7); x.fill(); x.fillStyle = '#2a2a2e'; x.beginPath(); x.arc(32, 35, 9, 0.4, 2.74); x.fill(); x.fillStyle = '#060607'; x.beginPath(); x.arc(32, 32, 8, 0, 7); x.fill(); }, L / 6.5, (ZF - ZB) / 6.5);
  const top = new THREE.Mesh(new THREE.PlaneGeometry(L, ZF - ZB), new THREE.MeshStandardMaterial({ map: topTex, roughness: 0.62, metalness: 0.35 }));
  top.rotation.x = -Math.PI / 2; top.position.set(FW / 2, 0, (ZF + ZB) / 2); top.receiveShadow = true; world.add(top);
  // polished chamfer along the front edge: the bright line that draws the ground
  const ch = new THREE.Mesh(new THREE.BoxGeometry(L, 1.6, 1.6), M.aluSmooth); ch.rotation.x = Math.PI / 4; ch.position.set(FW / 2, -0.55, ZF - 0.1); world.add(ch);
  // front face: graphite panel with a printed scale, a smoked strip and screws
  const D = 70;
  const faceTex = tex(2080, 280, (x, w, h) => {      // one tile = 520 units
    x.fillStyle = '#222225'; x.fillRect(0, 0, w, h);
    x.fillStyle = '#d9d6cf';
    for (let i = 0; i < 65; i++) { const X = i * 32 + 16, big = i % 5 === 0; x.globalAlpha = big ? 0.8 : 0.34; x.fillRect(X - 1.5, 30, 3, big ? 30 : 15); }
    x.globalAlpha = 0.55; x.font = '500 22px "Segoe UI", Arial'; x.textBaseline = 'top';
    for (let i = 0; i < 13; i++) x.fillText(String(i * 4).padStart(3, '0'), i * 160 + 24, 42);
    x.globalAlpha = 1;
  }, L / 520, 1);
  faceTex.offset.x = (FW / 2 - L / 2) / 520;
  const face = new THREE.Mesh(new THREE.PlaneGeometry(L, D), new THREE.MeshStandardMaterial({ map: faceTex, roughness: 0.5, metalness: 0.75, roughnessMap: brushed }));
  face.position.set(FW / 2, -1.1 - D / 2, ZF + 0.9); face.receiveShadow = true; world.add(face);
  // recessed glossy strip with a row of pins: steel, with one lit red under the runner
  const SY = -30;
  const strip = rbox(L, 9, 2, 0.8, M.gloss); strip.position.set(FW / 2, SY, ZF + 1.2); world.add(strip);
  const pins = [], lit = [];
  for (let fx = 6; fx < FW; fx += 8) (Math.abs(fx - 110) < 4 ? lit : pins).push(fx);
  const pm = new THREE.InstancedMesh(new THREE.SphereGeometry(1.5, 16, 12), new THREE.MeshStandardMaterial({ color: 0x77777a, metalness: 1, roughness: 0.3 }), pins.length);
  const o = new THREE.Object3D(); pins.forEach((fx, i) => { o.position.set(fx, SY, ZF + 2.0); o.updateMatrix(); pm.setMatrixAt(i, o.matrix); }); world.add(pm);
  lit.forEach((fx) => world.add(ball([fx, SY, ZF + 2.0], 1.9, M.red)));
}

// ---- 6. the runner ---------------------------------------------------------------------------------------------------
function runner() {
  const g = new THREE.Group(), w = M.white, zl = 3.3, za = 7.4;
  const hip = [0, 25], chest = [4.6, 41], head = [7.4, 49.4];
  g.add(limb([hip[0], hip[1], 0], [chest[0], chest[1], 0], 5.0, w, 6.3));
  g.add(ball([hip[0] - 0.3, hip[1] - 0.5, 0], 5.3, w, 1, 0.9, 1.05));
  g.add(limb([chest[0] + 0.8, chest[1] + 3, 0], [head[0] - 0.6, head[1] - 3, 0], 2.3, M.joint));
  g.add(ball([head[0], head[1], 0], 6.3, w));
  g.add(ball([head[0] + 2.1, head[1] + 0.1, 0], 5.15, M.visor, 1, 0.82, 0.98));
  const leg = (z, knee, ankle, toe) => {
    const h = [hip[0], hip[1] - 1, z];
    g.add(ball(h, 3.7, M.joint));
    g.add(limb(h, [knee[0], knee[1], z], 3.4, w, 2.9));
    g.add(ball([knee[0], knee[1], z], 3.1, M.joint));
    g.add(limb([knee[0], knee[1], z], [ankle[0], ankle[1], z], 2.8, w, 2.3));
    g.add(ball([ankle[0], ankle[1], z], 2.5, M.joint));
    g.add(limb([ankle[0], ankle[1] - 0.6, z], [toe[0], toe[1], z], 2.5, w, 2.1));
  };
  leg(zl, [10.6, 18.2], [9.8, 6.4], [16.2, 5.6]);            // near leg, reaching forward
  leg(-zl, [-4.2, 14.2], [-15.4, 16.2], [-18.6, 10.8]);      // far leg, kicked back
  const arm = (z, elbow, hand) => {
    const s = [chest[0] - 0.4, chest[1] - 0.6, z];
    g.add(ball(s, 3.2, M.joint));
    g.add(limb(s, [elbow[0], elbow[1], z], 2.7, w, 2.4));
    g.add(ball([elbow[0], elbow[1], z], 2.6, M.joint));
    g.add(limb([elbow[0], elbow[1], z], [hand[0], hand[1], z], 2.3, w, 2.0));
    g.add(ball([hand[0], hand[1], z], 2.7, w));
  };
  arm(za, [-4.4, 35.2], [-8.2, 27.2]);                       // near arm, swung back
  arm(-za, [10.4, 33.2], [17.0, 38.8]);                      // far arm, punched forward
  return shadows(g);
}
const man = runner(); man.position.set(110, 0, 0); world.add(man);

// ---- 7. obstacles ------------------------------------------------------------------------------------------------------
const lathe = (prof, mat, seg = 96) => new THREE.Mesh(new THREE.LatheGeometry(prof.map(([r, y]) => new THREE.Vector2(r, y)), seg), mat);
function knurl(r, y0, y1, mat, n = 44) {
  const g = new THREE.Group();
  for (let i = 0; i < n; i++) { const a = i / n * Math.PI * 2, b = new THREE.Mesh(new THREE.BoxGeometry(0.62, y1 - y0, 0.62), mat); b.position.set(Math.cos(a) * r, (y0 + y1) / 2, Math.sin(a) * r); b.rotation.y = -a + Math.PI / 4; g.add(b); }
  return g;
}
function low() {                 // 26 x 28: a squat machined drum with a red cap
  const g = new THREE.Group();
  g.add(lathe([[0, 0], [13, 0], [13, 2.5], [12, 3.5], [12, 7], [11.2, 7.6], [12, 8.2], [12, 11.2], [11.2, 11.8], [12, 12.4], [12, 15.4], [11.2, 16], [12, 16.6], [12, 19], [13, 20], [13, 22.2], [12.2, 23], [0, 23]], M.alu));
  g.add(lathe([[0, 23], [11.4, 23], [11.4, 26.8], [10.2, 28], [0, 28]], M.redPaint));
  return shadows(g);
}
function tall() {                // 26 x 46: a standoff pillar, red band under the head
  const g = new THREE.Group();
  g.add(lathe([[0, 0], [13, 0], [13, 3], [11.6, 4.4], [9.2, 5.2], [9.2, 33], [0, 33]], M.alu));
  g.add(lathe([[0, 33], [9.6, 33], [9.6, 36.6], [0, 36.6]], M.redPaint));
  const hex = new THREE.Mesh(new THREE.CylinderGeometry(13, 13, 7.6, 6), M.aluSmooth); hex.position.y = 40.6; hex.rotation.y = Math.PI / 6; g.add(hex);
  g.add(lathe([[0, 44.4], [10.4, 44.4], [9.4, 46], [0, 46]], M.aluSmooth));
  g.add(knurl(9.25, 9, 15, M.alu, 56));
  return shadows(g);
}
function flyer() {               // 40 x 22: a capsule drone with a red eye; origin = its lowest point, centre x
  const g = new THREE.Group(), cy = 8;
  const body = limb([-9, cy, 0], [11.5, cy, 0], 8, M.white); g.add(body);
  g.add(lathe([[8.25, -2.6], [8.25, 2.6]], M.joint).rotateZ(Math.PI / 2).translateY(0));
  const band = new THREE.Mesh(new THREE.CylinderGeometry(8.3, 8.3, 4.6, 48), M.joint); band.rotation.z = Math.PI / 2; band.position.set(3, cy, 0); g.add(band);
  g.add(ball([-12.6, cy, 0], 7.4, M.visor, 1.25, 1, 1));       // dark glass nose, looking at the runner
  g.add(ball([-19.6, cy + 0.8, 3.4], 2.3, M.red));
  for (const x of [-7, 13]) {                                // two rotors on short masts
    const mast = new THREE.Mesh(new THREE.CylinderGeometry(0.9, 0.9, 5, 12), M.joint); mast.position.set(x, cy + 9.6, 0); g.add(mast);
    const disc = new THREE.Mesh(new THREE.CylinderGeometry(8.4, 8.4, 0.5, 48), new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: 0.25, transparent: true, opacity: 0.2, depthWrite: false })); disc.position.set(x, cy + 12.6, 0); g.add(disc);
    const hub = new THREE.Mesh(new THREE.CylinderGeometry(1.8, 1.8, 1.8, 16), M.steel); hub.position.set(x, cy + 13, 0); g.add(hub);
    const blade = new THREE.Mesh(new THREE.BoxGeometry(16.4, 0.5, 1.7), M.joint); blade.position.set(x, cy + 12.8, 0); blade.rotation.y = x * 0.3; g.add(blade);
  }
  return shadows(g);
}
const o1 = low(); o1.position.set(300, 0, 0); world.add(o1);
const o2 = tall(); o2.position.set(430, 0, 0); world.add(o2);
const o3 = flyer(); o3.position.set(482, 62 / C, 0); world.add(o3);
{ const l = new THREE.PointLight(0xff2028, 250, 50, 2); l.position.set(462, 62 / C + 9, 6); scene.add(l); }

// ---- 8. score in dots ---------------------------------------------------------------------------------------------------
const F = {
  '0': ['.###.', '#...#', '#..##', '#.#.#', '##..#', '#...#', '.###.'], '1': ['..#..', '.##..', '..#..', '..#..', '..#..', '..#..', '.###.'],
  '2': ['.###.', '#...#', '....#', '...#.', '..#..', '.#...', '#####'], '3': ['.###.', '#...#', '....#', '..##.', '....#', '#...#', '.###.'],
  '4': ['...#.', '..##.', '.#.#.', '#..#.', '#####', '...#.', '...#.'], '8': ['.###.', '#...#', '#...#', '.###.', '#...#', '#...#', '.###.'],
  'Р': ['####.', '#...#', '#...#', '####.', '#....', '#....', '#....'], 'Е': ['#####', '#....', '#....', '####.', '#....', '#....', '#####'],
  'К': ['#...#', '#..#.', '#.#..', '##...', '#.#..', '#..#.', '#...#'], 'О': ['.###.', '#...#', '#...#', '#...#', '#...#', '#...#', '.###.'],
  'Д': ['..##.', '.#.#.', '.#.#.', '.#.#.', '.#.#.', '#####', '#...#'], ' ': ['...', '...', '...', '...', '...', '...', '...'],
};
function dotText(x, text, X, Y, pitch, rad, colors, ghost) {
  let cx = X;
  [...text].forEach((ch, i) => {
    const gl = F[ch];
    gl.forEach((row, r) => [...row].forEach((v, c) => {
      const on = v === '#';
      if (!on && !ghost) return;
      x.beginPath(); x.arc(cx + c * pitch, Y + r * pitch, on ? rad : rad * 0.55, 0, Math.PI * 2);
      x.fillStyle = on ? colors[i] : 'rgba(255,255,255,0.07)';
      if (on) { x.shadowColor = colors[i]; x.shadowBlur = pitch * 1.1; } else x.shadowBlur = 0;
      x.fill();
    }));
    cx += (gl[0].length + 1) * pitch;
  });
  x.shadowBlur = 0;
}
function hud(c) {
  const x = c.getContext('2d');
  const big = 11.4, bw = (5 * 6 - 1) * big;
  dotText(x, '00342', W - 96 - bw, 76, big, 4.3, ['#5b5b5f', '#5b5b5f', '#f3f0e9', '#f3f0e9', '#f3f0e9'], true);
  const sm = 5.1;
  dotText(x, 'РЕКОРД', 92, 82, sm, 1.95, Array(6).fill('#9a9891'), false);
  dotText(x, '128', 92 + 6 * 6 * sm + 3 * sm, 82, sm, 2.05, Array(3).fill('#f3f0e9'), false);
  x.beginPath(); x.arc(92 - 16, 82 + 3 * sm, 3.6, 0, 7); x.fillStyle = '#ff2a30'; x.shadowColor = '#ff2a30'; x.shadowBlur = 12; x.fill(); x.shadowBlur = 0;
}

// ---- 9. render -------------------------------------------------------------------------------------------------------------
(async () => {
  for (const [n, p] of [['runner feet', new THREE.Vector3(110, 0, 0)], ['runner top', new THREE.Vector3(117, 55.7, 0)], ['flyer low', new THREE.Vector3(482, 62 / C, 0)]]) log(n, toFrame(st, p).map((v) => +v.toFixed(1)));
  const c = accumulate(st, { key, lightR: 38, aperture: +(Q.get('ap') || 0.0042) });
  bloom(c, { threshold: 0.8, radius: 14, strength: 0.55 });
  vignette(c, 0.42);
  hud(c);
  grain(c, 1.6);
  await save('a_nothing.png', rounded(c));
  await done();
})();
