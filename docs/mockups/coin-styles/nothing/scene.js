// "Монетка с характером": style trial NOTHING HARDWARE. Stills only.
// Run: python tools/run.py "job=shots" ; then python tools/sheet.py
// The page renders each pose supersampled (SS x 780) and POSTs it to shots/raw/<name>.png.
import * as THREE from 'three';

const Q = new URLSearchParams(location.search);
const post = (url, body) => fetch(url, { method: 'POST', body });
const log = (...a) => post('/log', a.map((v) => (typeof v === 'string' ? v : JSON.stringify(v))).join(' '));
addEventListener('error', (e) => { post('/log', 'ERROR ' + e.message + ' @' + e.lineno).then(() => post('/done', '')); });
addEventListener('unhandledrejection', (e) => { post('/log', 'REJECTION ' + (e.reason && (e.reason.stack || e.reason.message) || e.reason)).then(() => post('/done', '')); });
{ const w0 = console.warn; console.warn = (...a) => { w0(...a); post('/log', 'warn: ' + a.join(' ')); }; }

const OUT = 780, SS = +(Q.get('ss') || 2), SAMPLES = +(Q.get('n') || 48);
const RED = 0xd71921, WHITE = 0xe9e6de, BLACK = 0x0d0d0d;

const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true, powerPreference: 'high-performance' });
renderer.setPixelRatio(1);
renderer.setSize(OUT * SS, OUT * SS, false);
renderer.domElement.style.width = renderer.domElement.style.height = '780px';
renderer.toneMapping = THREE.ACESFilmicToneMapping;
renderer.toneMappingExposure = 1.0;
renderer.outputColorSpace = THREE.SRGBColorSpace;
renderer.shadowMap.enabled = true;
renderer.shadowMap.type = THREE.PCFShadowMap;
document.body.appendChild(renderer.domElement);

const scene = new THREE.Scene();
const BG = new THREE.Color(0x0c0c0c);
scene.background = BG;
renderer.setClearColor(0x000000, 0);

// ---- 1. studio: emissive softboxes baked into an environment map ---------------------------------------------------
function studio() {
  const s = new THREE.Scene();
  const room = new THREE.Mesh(new THREE.SphereGeometry(40, 32, 16), new THREE.MeshBasicMaterial({ color: 0x050505, side: THREE.BackSide }));
  s.add(room);
  const fade = (() => {                    // softbox with a soft falloff towards its top edge
    const c = document.createElement('canvas'); c.width = 4; c.height = 256;
    const x = c.getContext('2d'), g = x.createLinearGradient(0, 0, 0, 256);
    g.addColorStop(0, '#000'); g.addColorStop(0.55, '#777'); g.addColorStop(1, '#fff');
    x.fillStyle = g; x.fillRect(0, 0, 4, 256);
    return new THREE.CanvasTexture(c);
  })();
  const box = (w, h, pos, k, tint = [1, 1, 1], map = null) => {
    const m = new THREE.MeshBasicMaterial({ side: THREE.DoubleSide, map });
    m.color.setRGB(tint[0] * k, tint[1] * k, tint[2] * k);
    const p = new THREE.Mesh(new THREE.PlaneGeometry(w, h), m);
    p.position.set(...pos); p.lookAt(0, 0, 0); s.add(p);
  };
  box(12, 9, [-2, 8.5, -12], 7, [1, 1, 1], fade);            // big softbox, up and behind: the sheen on the plate and the faces
  box(16, 1.2, [0, 2.2, -14], 9);          // low strip behind: rim light on the far edge
  box(1.4, 9, [-13, 5, 2], 6);             // tall strip, left
  box(1.2, 7, [13, 4, -1], 3.5, [1, 0.96, 0.9]); // weaker strip, right
  box(7, 4, [1, 8, 10], 4);
  box(14, 1.0, [0, 1.2, 13], 2.5);         // low strip in front: the knurling facing the camera             // fill above the camera
  const pm = new THREE.PMREMGenerator(renderer);
  const rt = pm.fromScene(s, 0.02);
  pm.dispose();
  return rt.texture;
}
scene.environment = studio();
scene.environmentIntensity = 1.0;

const key = new THREE.DirectionalLight(0xffffff, 3.4);
key.position.set(-4.5, 7, 0.8);
key.castShadow = true;
key.shadow.mapSize.set(2048, 2048);
Object.assign(key.shadow.camera, { left: -4, right: 4, top: 4, bottom: -4, near: 1, far: 20 });
key.shadow.bias = -0.0006; key.shadow.normalBias = 0.004;
key.shadow.radius = 1.5;
scene.add(key, key.target);

// ---- 2. dot matrix --------------------------------------------------------------------------------------------------
const GLYPH = {
  // ДА is two letters against three, so its letters are 7x9: both faces carry about the same number of lit pins
  'Д': ['..#####', '..#...#', '..#...#', '..#...#', '..#...#', '..#...#', '.#....#', '#######', '#.....#'],
  'А': ['..###..', '.#...#.', '#.....#', '#.....#', '#.....#', '#######', '#.....#', '#.....#', '#.....#'],
  'Н': ['#...#', '#...#', '#...#', '#####', '#...#', '#...#', '#...#'],
  'Е': ['#####', '#....', '#....', '####.', '#....', '#....', '#####'],
  'Т': ['#####', '..#..', '..#..', '..#..', '..#..', '..#..', '..#..'],
};
const N = 19, C = 9, PITCH = 0.0815, GRID_R2 = 86.5;
function matrix(word, extra) {
  const lit = new Set();
  const gw = GLYPH[word[0]][0].length, gh = GLYPH[word[0]].length;
  const w = word.length * (gw + 1) - 1, c0 = C - (w - 1) / 2, r0 = C - (gh - 1) / 2;
  [...word].forEach((ch, i) => GLYPH[ch].forEach((row, r) => [...row].forEach((v, c) => { if (v === '#') lit.add((c0 + i * (gw + 1) + c) + ',' + (r0 + r)); })));
  extra.forEach(([c, r]) => lit.add(c + ',' + r));
  const on = [], off = [];
  for (let r = 0; r < N; r++) for (let c = 0; c < N; c++) {
    if ((c - C) ** 2 + (r - C) ** 2 > GRID_R2) continue;
    (lit.has(c + ',' + r) ? on : off).push([(c - C) * PITCH, (C - r) * PITCH]);
  }
  return { on, off };
}
const span = (a, b, r) => Array.from({ length: b - a + 1 }, (_, i) => [a + i, r]);
const FACE_DA = matrix('ДА', [[6, 2], [5, 3], [7, 3], [12, 2], [11, 3], [13, 3], [6, 15], [12, 15], ...span(7, 11, 16)]);   // ^ ^ and a smile
const FACE_NET = matrix('НЕТ', [[4, 2], [5, 3], [6, 4], [14, 2], [13, 3], [12, 4], ...span(7, 11, 14), [6, 15], [12, 15]]); // \ / and a frown

function dots(list, geo, mat, z) {
  const m = new THREE.InstancedMesh(geo, mat, list.length);
  const o = new THREE.Object3D();
  list.forEach(([x, y], i) => { o.position.set(x, y, z); o.updateMatrix(); m.setMatrixAt(i, o.matrix); });
  m.castShadow = false; m.receiveShadow = true;
  return m;
}

// ---- 3. the coin (built in the XY plane; +Z is the ДА face) ---------------------------------------------------------
const H = 0.11;           // half thickness
const M = {
  alu: new THREE.MeshPhysicalMaterial({ color: 0xc9c9c6, metalness: 1, roughness: 0.3, clearcoat: 0.0 }),
  aluDark: new THREE.MeshPhysicalMaterial({ color: 0x2a2a2b, metalness: 1, roughness: 0.42 }),
  white: new THREE.MeshPhysicalMaterial({ color: WHITE, metalness: 0, roughness: 0.62, clearcoat: 0.25, clearcoatRoughness: 0.55 }),
  black: new THREE.MeshPhysicalMaterial({ color: 0x101011, metalness: 0.25, roughness: 0.55, clearcoat: 0.3, clearcoatRoughness: 0.5 }),
  pinBlack: new THREE.MeshPhysicalMaterial({ color: 0x070707, metalness: 0, roughness: 0.25, clearcoat: 1, clearcoatRoughness: 0.1 }),
  pinWhite: new THREE.MeshPhysicalMaterial({ color: 0xf4f1ea, metalness: 0, roughness: 0.3, clearcoat: 1, clearcoatRoughness: 0.15, emissive: 0xf4f1ea, emissiveIntensity: 0.22 }),
  holeOnWhite: new THREE.MeshStandardMaterial({ color: 0xb9b6ae, roughness: 0.8 }),
  holeOnBlack: new THREE.MeshStandardMaterial({ color: 0x3a3a40, roughness: 0.6, metalness: 0.2 }),
  smoke: new THREE.MeshPhysicalMaterial({ color: 0xb8b8bc, metalness: 0, roughness: 0.06, transmission: 1, thickness: 0.06, ior: 1.52, clearcoat: 1, clearcoatRoughness: 0.04, specularIntensity: 1 }),
  steel: new THREE.MeshStandardMaterial({ color: 0xd8d8d8, metalness: 1, roughness: 0.22 }),
  slot: new THREE.MeshStandardMaterial({ color: 0x050505, roughness: 0.9 }),
  red: new THREE.MeshStandardMaterial({ color: RED, emissive: RED, emissiveIntensity: 2.6, roughness: 0.3 }),
  pcb: new THREE.MeshStandardMaterial({ color: 0x3a3a3d, metalness: 0.7, roughness: 0.45 }),
  chip: new THREE.MeshStandardMaterial({ color: 0xdedbd3, roughness: 0.5 }),
};

function lathe(profile, seg = 256) {            // profile: [r, z] pairs, hard edges
  const g = new THREE.LatheGeometry(profile.slice().reverse().map(([r, z]) => new THREE.Vector2(r, z)), seg).toNonIndexed();
  g.rotateX(Math.PI / 2);
  g.computeVertexNormals();
  return g;
}
function rim() {                                 // machined ring with a knurled band and two polished chamfers
  const seg = 720, prof = [[0.925, H - 0.022], [0.925, H], [0.972, H], [1.0, H - 0.028], [1.0, 0.012], [0.985, 0.006], [0.985, -0.006], [1.0, -0.012], [1.0, -H + 0.028], [0.972, -H], [0.925, -H], [0.925, -H + 0.022]];
  const g = new THREE.LatheGeometry(prof.reverse().map(([r, z]) => new THREE.Vector2(r, z)), seg);
  const p = g.attributes.position;
  for (let i = 0; i < p.count; i++) {
    const x = p.getX(i), y = p.getY(i), z = p.getZ(i), r = Math.hypot(x, z);
    if (r > 0.999) {
      const a = Math.atan2(z, x), k = Math.round((a / (Math.PI * 2)) * seg);
      const d = (((k % 4) + 4) % 4) < 2 ? 0 : -0.011;      // 180 teeth
      p.setXYZ(i, x * (1 + d), y, z * (1 + d));
    }
  }
  const n = g.toNonIndexed(); n.rotateX(Math.PI / 2); n.computeVertexNormals();
  return n;
}
function screw(r = 0.026, h = 0.012) {
  const g = new THREE.Group();
  const head = new THREE.Mesh(lathe([[0, h], [r * 0.82, h], [r, h * 0.45], [r, 0], [0, 0]], 40), M.steel);
  const s1 = new THREE.Mesh(new THREE.BoxGeometry(r * 1.25, r * 0.26, 0.004), M.slot); s1.position.z = h;
  const s2 = s1.clone(); s2.rotation.z = Math.PI / 2;
  g.add(head, s1, s2);
  g.traverse((o) => { if (o.isMesh) { o.castShadow = true; o.receiveShadow = true; } });
  return g;
}

function face(isDa) {                            // everything on one side, facing +Z
  const g = new THREE.Group();
  const zP = H - 0.03;                           // plate top
  // display plate with a small chamfer
  const plate = new THREE.Mesh(lathe([[0, zP], [0.795, zP], [0.805, zP - 0.01], [0.805, 0], [0, 0]], 256), isDa ? M.white : M.black);
  g.add(plate);
  const F = isDa ? FACE_DA : FACE_NET;
  // unlit positions: shallow dark dimples; lit: glossy domed pins
  g.add(dots(F.off, new THREE.CircleGeometry(0.017, 20), isDa ? M.holeOnWhite : M.holeOnBlack, zP + 0.0008));
  const dome = new THREE.SphereGeometry(0.034, 24, 12, 0, Math.PI * 2, 0, Math.PI / 2); dome.rotateX(Math.PI / 2); dome.scale(1, 1, 0.55);
  const pins = dots(F.on, dome, isDa ? M.pinBlack : M.pinWhite, zP); pins.castShadow = true;
  g.add(pins);
  // the channel under the smoked window: board, machined rings, components
  const zB = H - 0.07;
  g.add(new THREE.Mesh(lathe([[0.805, zB], [0.925, zB]], 128), M.pcb));
  for (const r of [0.826, 0.904]) { const t = new THREE.Mesh(new THREE.TorusGeometry(r, 0.009, 8, 200), M.steel); t.position.z = zB + 0.004; g.add(t); }
  for (let i = 0; i < 48; i++) {                 // fine ribs, like a machined scale
    const a = (i / 48) * Math.PI * 2, long = i % 4 === 2;
    const b = new THREE.Mesh(new THREE.BoxGeometry(long ? 0.06 : 0.034, long ? 0.03 : 0.012, 0.008), M.alu);
    b.material = long ? M.chip : M.alu;
    b.position.set(Math.cos(a) * 0.865, Math.sin(a) * 0.865, zB + 0.004); b.rotation.z = a; g.add(b);
  }
  // smoked polycarbonate ring over the channel
  const win = new THREE.Mesh(lathe([[0.807, zP + 0.004], [0.812, zP + 0.012], [0.918, zP + 0.012], [0.923, zP + 0.004], [0.923, zP - 0.02], [0.807, zP - 0.02], [0.807, zP + 0.004]], 256), M.smoke);
  g.add(win);
  // six screws through the window, one red indicator
  for (let i = 0; i < 6; i++) {
    const a = (i / 6) * Math.PI * 2, s = screw();
    s.position.set(Math.cos(a) * 0.865, Math.sin(a) * 0.865, zP + 0.011); s.rotation.z = a * 1.7 + i; g.add(s);
    const boss = new THREE.Mesh(new THREE.CylinderGeometry(0.036, 0.036, 0.05, 32), M.aluDark); boss.rotation.x = Math.PI / 2;
    boss.position.set(Math.cos(a) * 0.865, Math.sin(a) * 0.865, zP - 0.016); g.add(boss);
  }
  {
    const a = Math.PI / 6;                       // upper right as seen by the viewer on both faces
    const bezel = new THREE.Mesh(lathe([[0, 0.012], [0.034, 0.012], [0.04, 0.006], [0.04, -0.03], [0, -0.03]], 40), M.aluDark);
    const led = new THREE.Mesh(new THREE.SphereGeometry(0.024, 24, 12), M.red); led.scale.z = 0.6; led.position.z = 0.012;
    const k = new THREE.Group(); k.add(bezel, led);
    k.position.set(Math.cos(a) * 0.865, Math.sin(a) * 0.865, zP + 0.004); g.add(k);
  }
  g.traverse((o) => { if (o.isMesh && !o.isInstancedMesh) { o.receiveShadow = true; } });
  return g;
}

const coin = new THREE.Group();
{
  const r = new THREE.Mesh(rim(), M.alu); r.castShadow = true; r.receiveShadow = true; coin.add(r);
  const core = new THREE.Mesh(new THREE.CylinderGeometry(0.93, 0.93, (H - 0.071) * 2, 96), M.aluDark); core.rotation.x = Math.PI / 2; core.castShadow = true; coin.add(core);
  const a = face(true), b = face(false); b.rotation.x = Math.PI; coin.add(a, b);   // the back is turned about the horizontal axis: after a flip НЕТ reads upright
}
const holder = new THREE.Group(); holder.add(coin); scene.add(holder);

// ---- 3b. sunglasses for the easter egg: a matte black visor with two glossy lenses and a red dot ------------------------
const glasses = new THREE.Group();
{
  const fr = new THREE.Shape();
  fr.moveTo(-0.52, 0.13); fr.lineTo(0.52, 0.13); fr.quadraticCurveTo(0.58, 0.13, 0.58, 0.07); fr.lineTo(0.56, -0.07);
  fr.quadraticCurveTo(0.54, -0.13, 0.46, -0.13); fr.lineTo(0.16, -0.13); fr.quadraticCurveTo(0.09, -0.13, 0.07, -0.06); fr.quadraticCurveTo(0.05, 0, 0, 0);
  fr.quadraticCurveTo(-0.05, 0, -0.07, -0.06); fr.quadraticCurveTo(-0.09, -0.13, -0.16, -0.13); fr.lineTo(-0.46, -0.13);
  fr.quadraticCurveTo(-0.54, -0.13, -0.56, -0.07); fr.lineTo(-0.58, 0.07); fr.quadraticCurveTo(-0.58, 0.13, -0.52, 0.13);
  const frame = new THREE.Mesh(new THREE.ExtrudeGeometry(fr, { depth: 0.022, bevelEnabled: true, bevelThickness: 0.007, bevelSize: 0.007, bevelSegments: 3, curveSegments: 24 }),
    new THREE.MeshPhysicalMaterial({ color: 0x0b0b0c, metalness: 0.2, roughness: 0.5, clearcoat: 0.35, clearcoatRoughness: 0.45 }));
  glasses.add(frame);
  const lensMat = new THREE.MeshPhysicalMaterial({ color: 0x030304, metalness: 0, roughness: 0.06, clearcoat: 1, clearcoatRoughness: 0.03 });
  for (const sx of [-1, 1]) {
    const x0 = 0.125, x1 = 0.525, y0 = -0.095, y1 = 0.085, r = 0.045, l = new THREE.Shape();
    const mv = (x, y) => l.moveTo(sx * x, y), ln = (x, y) => l.lineTo(sx * x, y), qd = (a, b, x, y) => l.quadraticCurveTo(sx * a, b, sx * x, y);
    mv(x0 + r, y1); ln(x1 - r, y1); qd(x1, y1, x1, y1 - r); ln(x1 - 0.015, y0 + r); qd(x1 - 0.02, y0, x1 - 0.02 - r, y0);
    ln(x0 + r + 0.03, y0); qd(x0 + 0.02, y0, x0 + 0.01, y0 + r); ln(x0, y1 - r); qd(x0, y1, x0 + r, y1);
    const m = new THREE.Mesh(new THREE.ExtrudeGeometry(l, { depth: 0.004, bevelEnabled: true, bevelThickness: 0.004, bevelSize: 0.004, bevelSegments: 3, curveSegments: 16 }), lensMat);
    m.position.z = 0.03; glasses.add(m);
  }
  const dot = new THREE.Mesh(new THREE.SphereGeometry(0.02, 24, 12), M.red); dot.scale.z = 0.5; dot.position.set(0, 0.07, 0.03); glasses.add(dot);
  for (const sx of [-1, 1]) { const sc = screw(0.014, 0.007); sc.position.set(sx * 0.553, 0.092, 0.029); sc.rotation.z = sx; glasses.add(sc); }
  glasses.position.set(0, 0.535, H + 0.006); glasses.scale.set(1.14, 1.14, 1);
  glasses.visible = false;
  coin.add(glasses);
}

// ---- 4. the plate it lands on ----------------------------------------------------------------------------------------
function dotTexture(kind) {
  const c = document.createElement('canvas'); c.width = c.height = 128;
  const x = c.getContext('2d');
  x.fillStyle = kind === 'color' ? '#ffffff' : '#808080'; x.fillRect(0, 0, 128, 128);
  x.fillStyle = kind === 'color' ? '#565656' : '#000000';
  x.beginPath(); x.arc(64, 64, 15, 0, Math.PI * 2); x.fill();
  const t = new THREE.CanvasTexture(c);
  t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(60, 60); t.anisotropy = 16;
  if (kind === 'color') t.colorSpace = THREE.SRGBColorSpace;
  return t;
}
const plate = new THREE.Group(); scene.add(plate);
{
  // two layers: a plain plate and the same plate with dimples, faded out towards the viewer, so the lower ~110 px of
  // the frame stay calm (the score is drawn there)
  const fadeZ = (() => {
    const c = document.createElement('canvas'); c.width = 4; c.height = 2048;
    const x = c.getContext('2d'), yOf = (z) => (1 - (6 - z) / 12) * 2048, g = x.createLinearGradient(0, yOf(0.95), 0, yOf(1.34));
    g.addColorStop(0, '#fff'); g.addColorStop(1, '#000');
    x.fillStyle = g; x.fillRect(0, 0, 4, 2048);
    return new THREE.CanvasTexture(c);
  })();
  const base = { color: 0x19191b, metalness: 0.15, roughness: 0.6 };
  const plain = new THREE.Mesh(new THREE.PlaneGeometry(12, 12), new THREE.MeshPhysicalMaterial(base));
  plain.rotation.x = -Math.PI / 2; plain.receiveShadow = true; plate.add(plain);
  const mat = new THREE.MeshPhysicalMaterial({ ...base, map: dotTexture('color'), bumpMap: dotTexture('bump'), bumpScale: 1.2, transparent: true, alphaMap: fadeZ, depthWrite: false });
  const floor = new THREE.Mesh(new THREE.PlaneGeometry(12, 12), mat);
  floor.rotation.x = -Math.PI / 2; floor.position.y = 0.0004; floor.receiveShadow = true; floor.renderOrder = 1; plate.add(floor);
  const mark = new THREE.MeshStandardMaterial({ color: 0x4c4c4f, metalness: 0.8, roughness: 0.5 });
  const ring = new THREE.Mesh(new THREE.RingGeometry(1.19, 1.198, 256), mark); ring.rotation.x = -Math.PI / 2; ring.position.y = 0.001; ring.receiveShadow = true; ring.renderOrder = 2; plate.add(ring);
  for (let i = 0; i < 120; i++) {
    const a = (i / 120) * Math.PI * 2, long = i % 10 === 0;
    const t = new THREE.Mesh(new THREE.PlaneGeometry(long ? 0.075 : 0.035, 0.006), mark);
    const r = 1.23 + (long ? 0.0375 : 0.0175);
    t.rotation.x = -Math.PI / 2; t.rotation.z = -a; t.position.set(Math.cos(a) * r, 0.001, Math.sin(a) * r); t.receiveShadow = true; t.renderOrder = 2; plate.add(t);
  }
  for (const sx of [-1, 1]) {                  // two screws at the top only
    const s = screw(0.05, 0.02); s.rotation.x = -Math.PI / 2; s.rotation.z = sx * 0.6 - 1; s.position.set(sx * 1.2, 0, -1.52); plate.add(s);
  }
  const rd = new THREE.Mesh(new THREE.CircleGeometry(0.022, 24), M.red); rd.rotation.x = -Math.PI / 2; rd.position.set(Math.cos(-Math.PI / 4) * 1.36, 0.002, Math.sin(-Math.PI / 4) * 1.36); rd.renderOrder = 2; plate.add(rd);
}

// ---- 5. camera and poses ---------------------------------------------------------------------------------------------
const TILT = THREE.MathUtils.degToRad(43), DIST = 9.2;
const camera = new THREE.PerspectiveCamera(19, 1, 1, 40);
camera.position.set(0, Math.cos(TILT) * DIST, Math.sin(TILT) * DIST);
camera.lookAt(0, 0, 0);
camera.updateMatrixWorld();

const EDGE_AT = new THREE.Vector3(0, 0, 0.75);   // where the standing coin touches the plate
const POSES = {
  '01_idle_da': () => { holder.position.set(0, H, 0); holder.rotation.set(-Math.PI / 2, 0, 0, 'XYZ'); coin.rotation.set(0, 0, 0); },
  '02_flip': () => { holder.position.set(-0.05, 1.4, 0.75); holder.rotation.set(-Math.PI / 2 - 0.38, 0, 0.42, 'ZYX'); coin.rotation.set(0, 0, 0.25); },
  '03_net': () => { holder.position.set(0, H, 0); holder.rotation.set(-Math.PI / 2, 0, 0, 'XYZ'); coin.rotation.set(Math.PI, 0, 0); },
  '04_edge': () => { holder.position.set(EDGE_AT.x, 1.0, EDGE_AT.z); holder.rotation.set(0, -1.2, 0, 'YZX'); coin.rotation.set(0, 0, 0.3); },
};
const turnPose = (i) => { holder.position.set(0, H, 0); holder.rotation.set(-Math.PI / 2 + (i * Math.PI) / 12, 0, 0, 'XYZ'); coin.rotation.set(0, 0, 0); };
const toFrame = (v) => { camera.clearViewOffset(); camera.updateProjectionMatrix(); const p = v.clone().project(camera); return [+(((p.x + 1) / 2) * OUT).toFixed(2), +(((1 - p.y) / 2) * OUT).toFixed(2)]; };

// ---- 6. rendering ----------------------------------------------------------------------------------------------------
// Each image is an average of SAMPLES renders: the key light is moved over a disc (a real area light, so the shadow
// gets softer with height) and the camera is shifted by a fraction of a pixel (extra anti-aliasing). The sum is then
// box-filtered SS x SS down to 780. The result is premultiplied RGBA, 0..255 floats.
const KEY0 = key.position.clone(), LIGHT_R = 1.25;
const halton = (i, b) => { let f = 1, r = 0; while (i > 0) { f /= b; r += f * (i % b); i = Math.floor(i / b); } return r; };
const W = OUT * SS, buf = new Uint8Array(W * W * 4), sum = new Uint32Array(W * W * 4);
function accumulate() {
  const gl = renderer.getContext();
  sum.fill(0);
  const u = new THREE.Vector3().crossVectors(KEY0, new THREE.Vector3(0, 1, 0)).normalize(), v = new THREE.Vector3().crossVectors(KEY0, u).normalize();
  for (let i = 0; i < SAMPLES; i++) {
    const r = Math.sqrt(halton(i + 1, 2)) * LIGHT_R, a = halton(i + 1, 3) * Math.PI * 2;
    key.position.copy(KEY0).addScaledVector(u, Math.cos(a) * r).addScaledVector(v, Math.sin(a) * r);
    camera.setViewOffset(W, W, halton(i + 1, 5) - 0.5, halton(i + 1, 7) - 0.5, W, W);
    renderer.render(scene, camera);
    gl.readPixels(0, 0, W, W, gl.RGBA, gl.UNSIGNED_BYTE, buf);
    for (let p = 0; p < buf.length; p++) sum[p] += buf[p];
  }
  const out = new Float32Array(OUT * OUT * 4), k = 1 / (SAMPLES * SS * SS);
  for (let y = 0; y < OUT; y++) for (let x = 0; x < OUT; x++) {
    const o = (y * OUT + x) * 4;
    for (let dy = 0; dy < SS; dy++) for (let dx = 0; dx < SS; dx++) {
      const q = (((OUT - 1 - y) * SS + dy) * W + x * SS + dx) * 4;
      out[o] += sum[q]; out[o + 1] += sum[q + 1]; out[o + 2] += sum[q + 2]; out[o + 3] += sum[q + 3];
    }
    out[o] *= k; out[o + 1] *= k; out[o + 2] *= k; out[o + 3] *= k;
  }
  return out;
}
function bbox(d, pad = 2) {                      // of alpha >= 0.5/255
  let x0 = OUT, y0 = OUT, x1 = -1, y1 = -1;
  for (let y = 0; y < OUT; y++) for (let x = 0; x < OUT; x++) if (d[(y * OUT + x) * 4 + 3] >= 0.5) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y; }
  x0 = Math.max(0, x0 - pad); y0 = Math.max(0, y0 - pad); x1 = Math.min(OUT - 1, x1 + pad); y1 = Math.min(OUT - 1, y1 + pad);
  return { x: x0, y: y0, w: x1 - x0 + 1, h: y1 - y0 + 1 };
}
const union = (a, b) => { const x = Math.min(a.x, b.x), y = Math.min(a.y, b.y); return { x, y, w: Math.max(a.x + a.w, b.x + b.w) - x, h: Math.max(a.y + a.h, b.y + b.h) - y }; };
function png(d, rect = { x: 0, y: 0, w: OUT, h: OUT }, opaque = false) {   // premultiplied floats -> straight-alpha PNG
  const c = document.createElement('canvas'); c.width = rect.w; c.height = rect.h;
  const x = c.getContext('2d'), im = x.createImageData(rect.w, rect.h);
  for (let yy = 0; yy < rect.h; yy++) for (let xx = 0; xx < rect.w; xx++) {
    const s = ((rect.y + yy) * OUT + rect.x + xx) * 4, o = (yy * rect.w + xx) * 4, a = opaque ? 255 : d[s + 3];
    if (a < 0.5) continue;
    const k = opaque ? 1 : 255 / a;
    im.data[o] = Math.min(255, d[s] * k) + 0.5; im.data[o + 1] = Math.min(255, d[s + 1] * k) + 0.5; im.data[o + 2] = Math.min(255, d[s + 2] * k) + 0.5; im.data[o + 3] = a + 0.5;
  }
  x.putImageData(im, 0, 0);
  return c.toDataURL('image/png');
}
// The coin alone: rendered over black and over white, alpha from the difference. (A transparent clear does not work
// here: the smoked ring is a transmissive material and would take its alpha from whatever it refracts.)
const BLACK_BG = new THREE.Color(0x000000), WHITE_BG = new THREE.Color(0xffffff);
function matte() {
  plate.visible = false;
  scene.background = BLACK_BG; const K = accumulate();
  scene.background = WHITE_BG; const Wt = accumulate();
  for (let p = 0; p < K.length; p += 4) {
    let a = 255 - (Wt[p] - K[p] + Wt[p + 1] - K[p + 1] + Wt[p + 2] - K[p + 2]) / 3;
    if (a < 0.6) a = 0; if (a > 254.4) a = 255;
    K[p + 3] = a;
    if (a === 0) K[p] = K[p + 1] = K[p + 2] = 0;
  }
  return K;
}
const save = (name, url) => post('/save?name=' + encodeURIComponent(name), url);
const view = (o) => { plate.visible = !!o.plate; scene.background = o.plate ? BG : null; };

async function shots() {
  const only = Q.get('only');
  view({ plate: true });
  for (const n of Object.keys(POSES)) if (!only || n.includes(only)) { POSES[n](); await save('shots/' + n + '.png', png(accumulate(), undefined, true)); log('saved', n); }
}

async function exportAll() {
  const meta = { frame: OUT };
  // 1. plate alone
  view({ plate: true }); holder.visible = false;
  const A = accumulate();
  await save('export/bg.png', png(A, undefined, true));
  // 2. contact shadow of the lying coin: the coin still casts, but writes neither colour nor depth
  holder.visible = true; POSES['01_idle_da']();
  const ghost = new THREE.MeshBasicMaterial({ colorWrite: false, depthWrite: false }), keep = new Map();
  holder.traverse((o) => { if (o.isMesh) { keep.set(o, o.material); o.material = ghost; } });
  const B = accumulate();
  keep.forEach((m, o) => { o.material = m; });
  const S = new Float32Array(OUT * OUT * 4);     // black with alpha a, so that bg * (1 - a) gives the shadowed plate
  for (let p = 0; p < S.length; p += 4) {
    let a = 1 - (B[p] + B[p + 1] + B[p + 2]) / Math.max(1, A[p] + A[p + 1] + A[p + 2]);
    if (a < 0.012) a = 0;
    S[p + 3] = Math.min(1, a) * 255;
  }
  meta.shadow = bbox(S, 1);
  await save('export/shadow.png', png(S, meta.shadow));
  // direct render of the rest pose, for the check
  await save('export/check/rest_direct.png', png(accumulate(), undefined, true));
  // 3. the turn
  const frames = [];
  let rect = null;
  for (let i = 0; i < 24; i++) { turnPose(i); const d = matte(); frames.push(d); const b = bbox(d); rect = rect ? union(rect, b) : b; log('turn', i, b); }
  meta.turn = rect;
  for (let i = 0; i < 24; i++) await save('export/turn_' + String(i).padStart(2, '0') + '.png', png(frames[i], rect));
  frames.length = 0;
  // 4. on its edge
  POSES['04_edge']();
  { const d = matte(), b = bbox(d), [px, py] = toFrame(EDGE_AT); meta.edge = { ...b, px, py }; await save('export/edge.png', png(d, b)); }
  // 5. sunglasses, placed for turn_00
  POSES['01_idle_da']();
  coin.children.forEach((o) => { o.visible = o === glasses; });
  { const d = matte(), b = bbox(d); meta.glasses = b; await save('export/glasses.png', png(d, b)); }
  coin.children.forEach((o) => { o.visible = o !== glasses; });
  { const [cx, cy] = toFrame(new THREE.Vector3(0, H, 0)); meta.rest = { cx, cy }; }
  const ordered = { frame: meta.frame, turn: meta.turn, shadow: meta.shadow, edge: meta.edge, glasses: meta.glasses, rest: meta.rest };
  await save('export/meta.json', JSON.stringify(ordered, null, 1));
  log('meta', ordered);
}

(async () => {
  if (Q.get('job') === 'export') await exportAll(); else await shots();
  await post('/done', '');
})();
