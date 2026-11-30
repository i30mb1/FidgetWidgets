// Runner, style A "Nothing hardware": SPRITE EXPORT (contract: docs/mockups/runner-contract.md).
// Run: python tools/run.py "style=a" --timeout 600   ->  export_a/*.png + export_a/raw/raw.json
// then python tools/finish.py a ; python tools/checks.py a.   (The first approved still: "style=a&job=still".)
// Layout numbers are in frame units (see common.js); every scrolling layer repeats every 520 units.
import { THREE, Q, log, stage, vignette, grain, done, limb, ball, rbox, shadows, rnd, tiled, runPasses, FW, FH, W, H, PX, GROUND, TILT } from './common.js';

const RED = 0xd71921, DIR = 'export_a';
const st = stage({ toneMapping: THREE.ACESFilmicToneMapping, exposure: 1.0 });
const { renderer, scene } = st;
scene.fog = new THREE.Fog(0x0a0a0b, 1240, 1720);       // view depth: z = 0 is 1200 away
const S = Math.sin(TILT), C = Math.cos(TILT), TAU = Math.PI * 2;
const wy = (fy, z) => (GROUND + z * S - fy) / C;        // world y that lands on frame y at depth z
const V = (x, y, z) => new THREE.Vector3(x, y, z);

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
  gloss: new THREE.MeshPhysicalMaterial({ color: 0x08080a, roughness: 0.15, clearcoat: 1, clearcoatRoughness: 0.06 }),
  red: new THREE.MeshStandardMaterial({ color: RED, emissive: RED, emissiveIntensity: 1.0, roughness: 0.35 }),
  redPaint: new THREE.MeshPhysicalMaterial({ color: RED, roughness: 0.4, clearcoat: 0.6, clearcoatRoughness: 0.25, emissive: RED, emissiveIntensity: 0.35 }),
  far: new THREE.MeshPhysicalMaterial({ color: 0x34343a, metalness: 0.1, roughness: 0.55, clearcoat: 0.3, clearcoatRoughness: 0.4, fog: false }),
  farTop: new THREE.MeshStandardMaterial({ color: 0x5a5a60, metalness: 0.6, roughness: 0.4, fog: false }),
  rail: new THREE.MeshStandardMaterial({ color: 0x0c0c0d, metalness: 0.3, roughness: 0.7 }),
  steel: new THREE.MeshStandardMaterial({ color: 0xdadada, metalness: 1, roughness: 0.22 }),
  puff: new THREE.MeshStandardMaterial({ color: 0xb4b4b8, roughness: 0.9, transparent: true, opacity: 0.5 }),
};
const world = new THREE.Group(); scene.add(world);
const G = {};
const add = (name, o) => { G[name] = o; world.add(o); return o; };

// ---- 3. back wall (sky.png) and the dot landscape (far.png) --------------------------------------------------------
const P = 6.5, ZW = -330;                   // 520 / 6.5 = 80 dots per period
const dots = (list, color) => {
  const m = new THREE.InstancedMesh(new THREE.CircleGeometry(1, 20), new THREE.MeshBasicMaterial({ color, fog: false }), list.length);
  const o = new THREE.Object3D();
  list.forEach(([fx, fy, rad], i) => { o.position.set(fx, wy(fy, ZW), ZW); o.scale.setScalar(rad); o.updateMatrix(); m.setMatrixAt(i, o.matrix); });
  return m;
};
{
  const g = new THREE.Group(), moon = { x: 250, y: 70, r: 30 }, sky = [], hi = [];
  for (let fy = 14; fy < 200; fy += P) for (let fx = P / 2 - 2 * P; fx < FW + 2 * P; fx += P) {
    const dm = Math.hypot(fx - moon.x, fy - moon.y);
    if (dm < moon.r) hi.push([fx, fy, 2.1 * Math.min(1, 0.45 + (moon.r - dm) / 14)]); else sky.push([fx, fy, 0.45]);
  }
  const glow = tex(512, 256, (x, w, h) => {
    x.fillStyle = '#0b0b0c'; x.fillRect(0, 0, w, h);
    const gr = x.createRadialGradient(w * 0.47, h * 0.42, 0, w * 0.47, h * 0.42, w * 0.5);
    gr.addColorStop(0, '#34343a'); gr.addColorStop(0.45, '#1c1c20'); gr.addColorStop(1, '#0b0b0c');
    x.fillStyle = gr; x.fillRect(0, 0, w, h);
  });
  const wall = new THREE.Mesh(new THREE.PlaneGeometry(FW + 60, (FH + 60) / C), new THREE.MeshBasicMaterial({ map: glow, fog: false }));
  wall.position.set(FW / 2, wy(FH / 2, ZW - 2), ZW - 2); g.add(wall);
  g.add(dots(sky, 0x26262b), dots(hi, 0xa9a7a1));
  const dot = new THREE.Mesh(new THREE.CircleGeometry(2.3, 24), new THREE.MeshBasicMaterial({ color: RED, fog: false }));
  dot.position.set(moon.x + moon.r + 13, wy(moon.y - moon.r + 6, ZW), ZW); g.add(dot);
  add('sky', g);
}
{
  const g = new THREE.Group(), k = TAU / FW, mid = [], dim = [];
  const hill1 = (x) => 150 - 30 * Math.sin(x * k + 4.3) - 9 * Math.sin(x * 3 * k + 2.0);
  const hill2 = (x) => 118 - 34 * Math.sin(x * k + 1.2) - 8 * Math.sin(x * 2 * k + 0.4);
  for (let fy = 14; fy < 200; fy += P) for (let i = 0; i < 80; i++) {
    const fx = P / 2 + i * P, d1 = fy - hill1(fx), d2 = fy - hill2(fx);
    if (d1 > 0) mid.push([fx, fy, Math.min(1, 0.35 + d1 / 34) * 2.0]);
    else if (d2 > 0) dim.push([fx, fy, Math.min(1, 0.3 + d2 / 40) * 1.7]);
  }
  g.add(dots(dim, 0x3a3a40), dots(mid, 0x5e5e64));
  const arc = new THREE.Mesh(new THREE.TorusGeometry(46, 1.7, 12, 64, Math.PI * 0.62), new THREE.MeshBasicMaterial({ color: 0x8f8d88, fog: false }));
  arc.rotation.z = Math.PI * 0.2; arc.position.set(392, wy(150, -230), -230); g.add(arc);
  add('far', tiled(g));
}
// "clouds": drifting dot-matrix pills
function dotCloud(rows, color) {
  const list = [], n = Math.max(...rows);
  rows.forEach((w, r) => { for (let i = 0; i < w; i++) { const e = Math.min(i, w - 1 - i); list.push([260 + (i - (w - 1) / 2) * P, 100 + r * P, e === 0 ? 1.2 : 1.9]); } });
  const g = new THREE.Group(); g.add(dots(list, color)); return g;
}
add('cloud_a', dotCloud([5, 9, 11, 7], 0x6c6c72));
add('cloud_b', dotCloud([4, 7, 5], 0x55555b));

// ---- 4. mid.png: a skyline of components ---------------------------------------------------------------------------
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
add('mid', tiled(layer(-120, 215, [
  ['chip', 10, 170, 40, M.far], ['cap', 52, 150, 13, M.far], ['pin', 76, 136, M.far, M.red], ['cap', 122, 172, 14, M.far], ['cap', 168, 166, 16, M.far], ['chip', 214, 174, 44, M.far], ['cap', 256, 156, 10, M.far],
  ['sink', 318, 166, 40, M.far, 6], ['cap', 362, 178, 13, M.far], ['pin', 392, 142, M.far, null], ['chip', 426, 170, 38, M.far], ['cap', 468, 154, 12, M.far],
])));

// ---- 5. ground.png: the deck; front.png: a nearer rail -----------------------------------------------------------------
{
  const g = new THREE.Group(), ZB = -50, ZF = 26, L = 1040;       // 1040 = 2 periods, centred: every texture keeps its phase
  const topTex = tex(64, 64, (x) => { x.fillStyle = '#17171a'; x.fillRect(0, 0, 64, 64); x.fillStyle = '#060607'; x.beginPath(); x.arc(32, 32, 9, 0, 7); x.fill(); x.fillStyle = '#2a2a2e'; x.beginPath(); x.arc(32, 35, 9, 0.4, 2.74); x.fill(); x.fillStyle = '#060607'; x.beginPath(); x.arc(32, 32, 8, 0, 7); x.fill(); }, L / P, (ZF - ZB) / P);
  const top = new THREE.Mesh(new THREE.PlaneGeometry(L, ZF - ZB), new THREE.MeshStandardMaterial({ map: topTex, roughness: 0.62, metalness: 0.35 }));
  top.rotation.x = -Math.PI / 2; top.position.set(FW / 2, 0, (ZF + ZB) / 2); top.receiveShadow = true; g.add(top);
  const ch = new THREE.Mesh(new THREE.BoxGeometry(L, 1.6, 1.6), M.aluSmooth); ch.rotation.x = Math.PI / 4; ch.position.set(FW / 2, -0.55, ZF - 0.1); g.add(ch);
  const D = 90;
  const faceTex = tex(2080, 360, (x, w, h) => {      // one tile = 520 units
    x.fillStyle = '#222225'; x.fillRect(0, 0, w, h);
    x.fillStyle = '#d9d6cf';
    for (let i = 0; i < 65; i++) { const X = i * 32 + 16, big = i % 5 === 0; x.globalAlpha = big ? 0.8 : 0.34; x.fillRect(X - 1.5, 30, 3, big ? 30 : 15); }
    x.globalAlpha = 0.55; x.font = '500 22px "Segoe UI", Arial'; x.textBaseline = 'top';
    for (let i = 0; i < 13; i++) x.fillText(String(i * 4).padStart(3, '0'), i * 160 + 24, 42);
    x.globalAlpha = 1;
  }, L / FW, 1);
  const brushedFace = brushed.clone(); brushedFace.repeat.set(4, 1); brushedFace.needsUpdate = true;
  const face = new THREE.Mesh(new THREE.PlaneGeometry(L, D), new THREE.MeshStandardMaterial({ map: faceTex, roughness: 0.5, metalness: 0.75, roughnessMap: brushedFace }));
  face.position.set(FW / 2, -1.1 - D / 2, ZF + 0.9); face.receiveShadow = true; g.add(face);
  add('ground', g);
}
{
  const g = new THREE.Group(), Z = 64, TOP = -18;
  const bar = new THREE.Mesh(new THREE.BoxGeometry(FW * 3, 44, 12), M.rail); bar.position.set(FW / 2, TOP - 22, Z); bar.receiveShadow = true;     // one piece under all three copies: no seam
  const pins = [];
  for (let i = 0; i < 65; i++) pins.push(4 + i * 8);
  const pm = new THREE.InstancedMesh(new THREE.SphereGeometry(1.5, 16, 12), new THREE.MeshStandardMaterial({ color: 0x77777a, metalness: 1, roughness: 0.3 }), pins.length);
  const o = new THREE.Object3D(); pins.forEach((fx, i) => { o.position.set(fx, TOP - 8, Z + 6.2); o.updateMatrix(); pm.setMatrixAt(i, o.matrix); }); g.add(pm);
  g.add(ball([116, TOP - 8, Z + 6.4], 1.9, M.red));
  for (let i = 0; i < 5; i++) {                // knurled thumb posts on the rail
    const x = 52 + i * 104, p = new THREE.Group();
    const c = new THREE.Mesh(new THREE.CylinderGeometry(3.4, 3.4, 9, 40), M.alu); c.position.y = 4.5; p.add(c);
    const cap = new THREE.Mesh(new THREE.CylinderGeometry(2.6, 3.4, 1.2, 40), M.aluSmooth); cap.position.y = 9.6; p.add(cap);
    const w = new THREE.Mesh(new THREE.CylinderGeometry(4.6, 4.6, 1.0, 40), M.steel); w.position.y = 0.5; p.add(w);
    p.position.set(x, TOP, Z); g.add(p);
  }
  shadows(g, true, true);
  const all = tiled(g); all.add(bar);
  add('front', all);
}

// ---- 6. the runner, in parts, rest pose (standing at x = 110, limbs hanging down) ---------------------------------------
const RX = 110, ZL = 3.3, ZA = 7.4, HIP = [0, 24.6], SH = [-0.2, 41];
{
  const w = M.white, g = new THREE.Group();
  g.add(limb([0, 25.6, 0], [0, 41.6, 0], 5.0, w, 6.3));
  g.add(ball([-0.2, 25, 0], 5.3, w, 1, 0.9, 1.05));
  g.add(limb([0.6, 44.6, 0], [1.2, 47.4, 0], 2.3, M.joint));
  const head = [1.8, 50.2];
  g.add(ball([head[0], head[1], 0], 6.3, w));
  const vc = [head[0] + 2.1, head[1] + 0.1], vr = [5.15, 5.15 * 0.82, 5.15 * 0.98];
  g.add(ball([vc[0], vc[1], 0], 5.15, M.visor, 1, 0.82, 0.98));
  const ouch = new THREE.Group();          // after a crash: a red X of LEDs on the visor
  for (const [dx, dy] of [[0, 0], [-1.3, 1.3], [1.3, 1.3], [-1.3, -1.3], [1.3, -1.3]]) {
    const x = 2.0 + dx, y = dy, z = vr[2] * Math.sqrt(Math.max(0.02, 1 - (x / vr[0]) ** 2 - (y / vr[1]) ** 2));
    ouch.add(ball([vc[0] + x, vc[1] + y, z], 0.85, M.red));
  }
  ouch.visible = false; g.add(ouch); G.ouch = ouch;
  shadows(g); g.position.set(RX, 0, 0); add('torso', g);
  const leg = (name, z) => {
    const l = new THREE.Group(), h = [HIP[0], HIP[1], z], knee = [0.5, 13.2, z], ankle = [0, 3.2, z];
    l.add(ball(h, 3.7, M.joint)); l.add(limb(h, knee, 3.4, w, 2.9)); l.add(ball(knee, 3.1, M.joint)); l.add(limb(knee, ankle, 2.8, w, 2.3)); l.add(ball(ankle, 2.5, M.joint));
    l.add(limb([0, 2.45, z], [6.4, 2.2, z], 2.5, w, 2.15));
    shadows(l); l.position.set(RX, 0, 0); add(name, l);
  };
  leg('leg_front', ZL); leg('leg_back', -ZL);
  const arm = (name, z) => {
    const a = new THREE.Group(), s = [SH[0], SH[1], z], elbow = [0, 32.4, z], hand = [0.6, 24.6, z];
    a.add(ball(s, 3.2, M.joint)); a.add(limb(s, elbow, 2.7, w, 2.4)); a.add(ball(elbow, 2.6, M.joint)); a.add(limb(elbow, hand, 2.3, w, 2.0)); a.add(ball(hand, 2.7, w));
    shadows(a); a.position.set(RX, 0, 0); add(name, a);
  };
  arm('arm_front', ZA); arm('arm_back', -ZA);
}

// ---- 7. obstacles -----------------------------------------------------------------------------------------------------
const OX = 300;
const lathe = (prof, mat, seg = 96) => new THREE.Mesh(new THREE.LatheGeometry(prof.map(([r, y]) => new THREE.Vector2(r, y)), seg), mat);
function knurl(r, y0, y1, mat, n = 44) {
  const g = new THREE.Group();
  for (let i = 0; i < n; i++) { const a = i / n * TAU, b = new THREE.Mesh(new THREE.BoxGeometry(0.62, y1 - y0, 0.62), mat); b.position.set(Math.cos(a) * r, (y0 + y1) / 2, Math.sin(a) * r); b.rotation.y = -a + Math.PI / 4; g.add(b); }
  return g;
}
function spikes(width, heights) {        // a graphite block with machined spikes, red tips: plainly "do not step here"
  const g = new THREE.Group(), n = heights.length, pitch = (width - 2) / n, BH = 7;
  const base = rbox(width, BH, 20, 1.4, M.alu); base.position.y = BH / 2; g.add(base);
  const strip = rbox(width - 5, 1.6, 0.8, 0.3, M.redPaint); strip.position.set(0, BH / 2, 10.1); g.add(strip);
  heights.forEach((h, i) => {
    const x = -width / 2 + 1 + pitch * (i + 0.5), r = pitch / 2 - 0.35, sh = h - BH + 0.4, tip = 0.3;
    const collar = new THREE.Mesh(new THREE.CylinderGeometry(r, r, 1.6, 40), M.aluSmooth); collar.position.set(x, BH + 0.5, 0); g.add(collar);
    const body = new THREE.Mesh(new THREE.CylinderGeometry(r * tip, r * 0.92, sh * (1 - tip), 40), M.alu); body.position.set(x, BH + 1 + sh * (1 - tip) / 2 - 0.6, 0); g.add(body);
    const t = new THREE.Mesh(new THREE.ConeGeometry(r * tip, sh * tip, 32), M.redPaint); t.position.set(x, BH + 0.4 + sh * (1 - tip) + sh * tip / 2 - 0.4, 0); g.add(t);
  });
  return shadows(g);
}
function tall() {                // 26 x 46: a standoff pillar, red band under the head, a spike on top
  const g = new THREE.Group();
  g.add(lathe([[0, 0], [13, 0], [13, 3], [11.6, 4.4], [9.2, 5.2], [9.2, 27], [0, 27]], M.alu));
  g.add(lathe([[0, 27], [9.6, 27], [9.6, 30.4], [0, 30.4]], M.redPaint));
  const hex = new THREE.Mesh(new THREE.CylinderGeometry(13, 13, 6.4, 6), M.aluSmooth); hex.position.y = 33.6; hex.rotation.y = Math.PI / 6; g.add(hex);
  g.add(lathe([[0, 36.8], [8.4, 36.8], [2.4, 43.4], [0, 43.4]], M.alu));
  const t = new THREE.Mesh(new THREE.ConeGeometry(2.4, 3, 32), M.redPaint); t.position.y = 44.7; g.add(t);
  g.add(knurl(9.25, 9, 15, M.alu, 56));
  return shadows(g);
}
add('ob_small', spikes(26, [22, 28, 22])).position.set(OX, 0, 0);
add('ob_tall', tall()).position.set(OX, 0, 0);
add('ob_wide', spikes(60, [20, 28, 22, 28, 20, 26, 21])).position.set(OX, 0, 0);
// the drone: flies LEFT, red eye in front; its rotor is the separate "wing"
const BY = 62 / C, BCY = 8;
{
  const g = new THREE.Group();
  g.add(limb([-9, BCY, 0], [11.5, BCY, 0], 8, M.white));
  const band = new THREE.Mesh(new THREE.CylinderGeometry(8.3, 8.3, 4.6, 48), M.joint); band.rotation.z = Math.PI / 2; band.position.set(3, BCY, 0); g.add(band);
  g.add(ball([-12.6, BCY, 0], 7.4, M.visor, 1.25, 1, 1));
  g.add(ball([-19.6, BCY + 0.8, 3.4], 2.3, M.red));
  const fin = rbox(7, 7, 1.2, 0.5, M.joint); fin.position.set(17.5, BCY + 6, 0); fin.rotation.z = -0.5; g.add(fin);
  shadows(g); g.position.set(OX, BY, 0); add('bird_body', g);
  const r = new THREE.Group();
  const mast = new THREE.Mesh(new THREE.CylinderGeometry(1.0, 1.0, 4.4, 12), M.joint); mast.position.y = 2.2; r.add(mast);
  const disc = new THREE.Mesh(new THREE.CylinderGeometry(13, 13, 0.5, 64), new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: 0.25, transparent: true, opacity: 0.22, depthWrite: false })); disc.position.y = 4.4; r.add(disc);
  const blade = new THREE.Mesh(new THREE.BoxGeometry(25.4, 0.5, 2.0), M.joint); blade.position.y = 4.5; blade.rotation.y = 0.5; r.add(blade);
  const hub = new THREE.Mesh(new THREE.CylinderGeometry(1.9, 1.9, 1.8, 16), M.steel); hub.position.y = 4.9; r.add(hub);
  r.position.set(OX + 1, BY + BCY + 7.6, 0); add('bird_wing', r);
}

// ---- 8. bonus flight, effects -------------------------------------------------------------------------------------------
const tri = (pts, depth, mat) => { const s = new THREE.Shape(); s.moveTo(...pts[0]); pts.slice(1).forEach((p) => s.lineTo(...p)); s.closePath(); const m = new THREE.Mesh(new THREE.ExtrudeGeometry(s, { depth, bevelEnabled: true, bevelThickness: 0.3, bevelSize: 0.3, bevelSegments: 2 }), mat); m.geometry.translate(0, 0, -depth / 2); return m; };
{
  const g = new THREE.Group();                         // a little white jet shell, 60 long, nose to the right
  g.add(limb([-22, 0, 0], [20, 0, 0], 4.2, M.white, 6.2));
  g.add(ball([20.6, 0.2, 0], 6.3, M.visor, 1.45, 0.96, 0.97));                 // dark glass nose
  g.add(ball([8, 4.2, 0], 5.2, M.visor, 1.7, 0.62, 0.8));                      // canopy
  const band = new THREE.Mesh(new THREE.CylinderGeometry(6.0, 5.7, 3.2, 48), M.joint); band.rotation.z = Math.PI / 2; band.position.set(-2, 0, 0); g.add(band);
  const wing = tri([[-16, 0], [4, 0], [-20, 22]], 0.9, M.white); wing.rotation.x = Math.PI / 2; wing.position.set(0, -1.2, 0);
  const wingN = wing.clone(); wingN.scale.y = -1; g.add(wing, wingN);           // delta wings, seen almost edge-on
  g.add(tri([[-26, 2], [-13, 2], [-27.5, 15]], 1.0, M.white));                 // tail fin
  const noz = new THREE.Mesh(new THREE.CylinderGeometry(3.4, 4.2, 4, 40), M.joint); noz.rotation.z = Math.PI / 2; noz.position.set(-26.5, 0, 0); g.add(noz);
  g.add(ball([-28.6, 0, 0], 2.9, M.red));
  shadows(g, true, true); g.position.set(260, 60, 0); add('plane', g);
}
{ const g = new THREE.Group(); g.add(ball([0, 0, 0], 2.1, M.red)); g.add(ball([-5.4, 0.6, 0], 1.2, M.white)); g.position.set(260, 60, 0); add('scrap', g); }
{                                                      // a hex nut that circles over his head
  const s = new THREE.Shape(); for (let i = 0; i < 6; i++) { const a = i / 6 * TAU; i ? s.lineTo(Math.cos(a) * 7.4, Math.sin(a) * 7.4) : s.moveTo(7.4, 0); } s.closePath();
  const hole = new THREE.Path(); hole.absarc(0, 0, 3.6, 0, TAU, true); s.holes.push(hole);
  const m = new THREE.Mesh(new THREE.ExtrudeGeometry(s, { depth: 3.6, bevelEnabled: true, bevelThickness: 0.6, bevelSize: 0.6, bevelSegments: 3, curveSegments: 32 }), M.aluSmooth);
  m.geometry.translate(0, 0, -1.8); m.rotation.set(-0.5, 0.55, 0.2); m.position.set(260, 60, 0); m.castShadow = m.receiveShadow = true; add('star', m);
}
{ const g = new THREE.Group(); for (const [x, y, r] of [[-6, 3, 3.6], [-1, 4.6, 4.6], [5, 3.4, 3.8], [9.4, 2.2, 2.3], [-9.6, 2, 2.1]]) g.add(ball([x, y, 0], r, M.puff)); g.position.set(260, 0, 0); add('dust', g); }

const catcher = new THREE.Mesh(new THREE.PlaneGeometry(400, 120), new THREE.ShadowMaterial({ opacity: 0.55 }));
catcher.rotation.x = -Math.PI / 2; catcher.position.set(OX, 0.02, 0); catcher.receiveShadow = true; world.add(catcher);

// ---- 9. passes --------------------------------------------------------------------------------------------------------------
const AP = 0.0042, glow = { threshold: 0.8, radius: 14, strength: 0.55 };
const limbPts = (z, p) => ({ pivot: V(RX + p[0], p[1], z) });
(async () => {
  await runPasses(st, DIR, world, [
    { name: 'sky', show: [G.sky], full: true, ap: AP, post: (c) => { vignette(c, 0.42); grain(c, 1.6); } },
    { name: 'far', show: [G.far], strip: true, ap: AP },
    { name: 'mid', show: [G.mid], strip: true, ap: AP, bloom: glow },
    { name: 'ground', show: [G.ground], strip: true, toBottom: true, ap: AP },
    { name: 'front', show: [G.front], strip: true, toBottom: true, ap: AP, bloom: glow },
    { name: 'cloud_a', show: [G.cloud_a], ap: AP }, { name: 'cloud_b', show: [G.cloud_b], ap: AP },
    { name: 'torso', show: [G.torso], points: { feet: V(RX, 0, 0), arm_back: V(RX + SH[0], SH[1], -ZA), arm_front: V(RX + SH[0], SH[1], ZA), leg_back: V(RX + HIP[0], HIP[1], -ZL), leg_front: V(RX + HIP[0], HIP[1], ZL) } },
    { name: 'raw/torso_ouch', show: [G.torso], sameRect: 'torso', before: () => { G.ouch.visible = true; }, after: () => { G.ouch.visible = false; } },
    { name: 'arm_back', show: [G.arm_back], points: limbPts(-ZA, SH) }, { name: 'arm_front', show: [G.arm_front], points: limbPts(ZA, SH) },
    { name: 'leg_back', show: [G.leg_back], points: limbPts(-ZL, HIP) }, { name: 'leg_front', show: [G.leg_front], points: limbPts(ZL, HIP) },
    { name: 'ob_small', show: [G.ob_small], shadow: true, points: { base: V(OX, 0, 0) } },
    { name: 'ob_tall', show: [G.ob_tall], shadow: true, points: { base: V(OX, 0, 0) } },
    { name: 'ob_wide', show: [G.ob_wide], shadow: true, points: { base: V(OX, 0, 0) } },
    { name: 'bird_body', show: [G.bird_body], points: { centre: V(OX, BY + BCY, 0), low: V(OX, BY, 0), wing: V(OX + 1, BY + BCY + 7.6, 0) } },
    { name: 'bird_wing', show: [G.bird_wing], points: { pivot: V(OX + 1, BY + BCY + 7.6, 0) } },
    { name: 'plane', show: [G.plane] },      // no glow pass on the white shells: it would haze the whole body
    { name: 'scrap', show: [G.scrap], bloom: glow }, { name: 'star', show: [G.star] }, { name: 'dust', show: [G.dust] },
  ], { key, lightR: 38, catcher });
  await done();
})();
