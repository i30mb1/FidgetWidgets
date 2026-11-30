// "Монетка с характером", style trial GLOSSY TOY: an enamel token (gold relief + candy enamel under clear coat).
// Run: python tools/run.py "job=shots"  -> shots/01_idle_da.png ... 04_edge.png (780x780, rendered 2x and downscaled).
import * as THREE from 'three';

const Q = new URLSearchParams(location.search);
const post = (path, body) => fetch(path, { method: 'POST', body });
const log = (...a) => post('/log', a.map((v) => (typeof v === 'string' ? v : JSON.stringify(v))).join(' '));
addEventListener('error', (e) => { post('/log', 'ERROR ' + e.message + ' @' + e.lineno).then(() => post('/done', '')); });
addEventListener('unhandledrejection', (e) => { post('/log', 'REJECTION ' + (e.reason && (e.reason.stack || e.reason.message) || e.reason)).then(() => post('/done', '')); });

const num = (k, d) => (Q.has(k) ? +Q.get(k) : d);
const OUT = 780, SS = 2;
const GOLD = '#ffbd4a';
const PAL = {
  da: { hi: '#0aa173', lo: '#014a39' },
  net: { hi: '#dd2247', lo: '#74061f' },
  bgHi: '#8ea0ee', bgMid: '#5d6fd0', bgLo: '#3a4599', shadow: '#1a1f5c',
};

// ---- 1. renderer, camera -------------------------------------------------------------------------------------------
const renderer = new THREE.WebGLRenderer({ antialias: true, preserveDrawingBuffer: true });
renderer.setPixelRatio(1);
renderer.setSize(OUT * SS, OUT * SS);
renderer.toneMapping = THREE.ACESFilmicToneMapping;
renderer.toneMappingExposure = num('exp', 1.1);
renderer.outputColorSpace = THREE.SRGBColorSpace;
document.body.appendChild(renderer.domElement);
const MAXA = renderer.capabilities.getMaxAnisotropy();

const scene = new THREE.Scene();
const ELEV = 38 * Math.PI / 180;                      // camera tilt from the vertical
const camera = new THREE.PerspectiveCamera(20, 1, 1, 50);
const TARGET = new THREE.Vector3(0, 0.34, 0);
camera.position.set(0, Math.cos(ELEV), Math.sin(ELEV)).multiplyScalar(8.5).add(TARGET);
camera.lookAt(TARGET);

// ---- 2. studio environment built from glowing panels (no HDRI) ------------------------------------------------------
function feather(round, soft) {
  // white rounded rectangle with feathered edges: a softbox without hard borders (hard ones show the cube-map texels)
  const c = document.createElement('canvas'); c.width = c.height = 256;
  const g = c.getContext('2d');
  g.fillStyle = '#000'; g.fillRect(0, 0, 256, 256);
  g.filter = `blur(${soft}px)`; g.fillStyle = '#fff';
  const m = soft * 2.2 + 4;
  g.beginPath(); g.roundRect(m, m, 256 - 2 * m, 256 - 2 * m, round * (128 - m)); g.fill();
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.NoColorSpace;
  return t;
}
function buildEnv() {
  const env = new THREE.Scene();
  const add = (mesh) => { env.add(mesh); return mesh; };
  { // room: brighter overhead, darker towards the horizon, so polished gold has something to contrast with
    const c = document.createElement('canvas'); c.width = 4; c.height = 256;
    const g = c.getContext('2d'), gr = g.createLinearGradient(0, 0, 0, 256);
    gr.addColorStop(0, '#fff'); gr.addColorStop(0.28, '#9a98a8'); gr.addColorStop(0.5, '#2c2a3c'); gr.addColorStop(1, '#2c2a3c');
    g.fillStyle = gr; g.fillRect(0, 0, 4, 256);
    const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace;
    add(new THREE.Mesh(new THREE.SphereGeometry(40, 32, 32), new THREE.MeshBasicMaterial({ color: new THREE.Color().setScalar(0.62 * num('room', 1)), map: t, side: THREE.BackSide })));
  }
  // floor in the backdrop colour: the underside and the rim pick up the table
  const floor = add(new THREE.Mesh(new THREE.PlaneGeometry(80, 80), new THREE.MeshBasicMaterial({ color: new THREE.Color(0.17, 0.21, 0.55) })));
  floor.rotation.x = -Math.PI / 2; floor.position.y = -6;
  const panel = (dir, w, h, col, roll = 0, round = 0.25, soft = 14) => {
    const mat = new THREE.MeshBasicMaterial({ color: new THREE.Color(...col), map: feather(round, soft), transparent: true, blending: THREE.AdditiveBlending, depthWrite: false, side: THREE.DoubleSide });
    const m = add(new THREE.Mesh(new THREE.PlaneGeometry(w, h), mat));
    m.position.copy(new THREE.Vector3(...dir).normalize().multiplyScalar(10));
    m.lookAt(0, 0, 0); m.rotateZ(roll);
    return m;
  };
  const E = ENVP;
  panel(E.keyDir, E.keyW, E.keyH, E.key, E.keyRoll, 0.55, E.keySoft);   // key softbox, up and behind: its feathered edge crosses the mirror direction of the camera
  panel([0.95, 0.42, 0.25], 2.6, 12, [8, 5.8, 3.6], 0.25, 0.9, 16);   // warm strip, right
  panel([-0.9, 0.35, 0.55], 6, 8, [1.0, 1.7, 3.4], -0.2, 0.3, 22);    // cool fill, left front
  panel([0.75, 0.6, 0.3], 5, 7, [3.4, 3.3, 3.5].map((v) => v * num('fi', 0.75)), 0.3, 0.4, 8);   // front-right softbox: lights faces that turn towards the viewer
  panel([0.42, 0.9, 0.05], 1.6, 1.6, [26, 24, 21], 0, 1, 10);
  panel([num('gx', -0.16), num('gy', 0.70), num('gz', -0.70)], num('gw', 1.5), num('gh', 0.5), [22, 22, 22].map((v) => v * num('gi', 1.5)), num('gr', 0.5), 1, 9);   // glint: a short sharp highlight on the dome         // small hot kicker for sparkles
  panel([-0.2, 0.22, -0.95], 13, 2.6, [2.6, 1.6, 3.2], 0, 0.6, 20);   // violet horizon bar at the back
  const pm = new THREE.PMREMGenerator(renderer);
  const rt = pm.fromScene(env, 0, 0.1, 100);
  pm.dispose();
  return rt.texture;
}
const ENVP = { keyDir: [num('kx', -0.25), num('ky', 0.55), num('kz', -0.80)], keyW: num('kw', 8), keyH: num('kh', 5), key: [5.2, 5.0, 4.8].map((v) => v * num('ki', 0.58)), keyRoll: num('kr', 0.35), keySoft: num('ks', 5) };
scene.environment = buildEnv();
const keyLight = new THREE.DirectionalLight(0xfff4e6, 1.6);
keyLight.position.set(-3, 8, -4);
scene.add(keyLight);

// ---- 3. backdrop ---------------------------------------------------------------------------------------------------
function backdrop() {
  const c = document.createElement('canvas'); c.width = c.height = 1024;
  const g = c.getContext('2d');
  const lin = g.createLinearGradient(0, 0, 0, 1024);
  lin.addColorStop(0, PAL.bgHi); lin.addColorStop(0.5, PAL.bgMid); lin.addColorStop(1, PAL.bgLo);
  g.fillStyle = lin; g.fillRect(0, 0, 1024, 1024);
  const rad = g.createRadialGradient(400, 520, 40, 512, 560, 720);
  rad.addColorStop(0, 'rgba(190,200,255,0.42)'); rad.addColorStop(0.5, 'rgba(150,165,250,0.10)'); rad.addColorStop(1, 'rgba(30,30,110,0.38)');
  g.fillStyle = rad; g.fillRect(0, 0, 1024, 1024);
  // fine dither against banding
  const id = g.getImageData(0, 0, 1024, 1024), d = id.data;
  for (let i = 0; i < d.length; i += 4) { const n = (Math.random() - 0.5) * 3; d[i] += n; d[i + 1] += n; d[i + 2] += n; }
  g.putImageData(id, 0, 0);
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace;
  return t;
}
scene.background = backdrop();

// ---- 4. the faces: mask -> height -> normals, colours ---------------------------------------------------------------
const RF = 0.9, S = 2048, RELIEF = 0.046, DOME = num('dome', 0.055), HALF = 0.11, TOP = HALF + RELIEF;
const EM = num('em', 0.12);
const FONT = '"Segoe UI Black", "Arial Black", "Segoe UI", Arial, sans-serif';
const smooth = (a, b, x) => { const t = Math.min(1, Math.max(0, (x - a) / (b - a))); return t * t * (3 - 2 * t); };

function drawMask(kind) {
  const c = document.createElement('canvas'); c.width = c.height = S;
  const g = c.getContext('2d');
  const k = S / (2 * RF);
  g.fillStyle = '#000'; g.fillRect(0, 0, S, S);
  g.fillStyle = g.strokeStyle = '#fff'; g.lineCap = g.lineJoin = 'round';
  // word, in pixels (text and a y-flipped transform do not mix well)
  const word = kind === 'da' ? 'ДА' : 'НЕТ';
  const maxW = (kind === 'da' ? 0.86 : 1.06) * k, maxH = (kind === 'da' ? 0.40 : 0.36) * k, cy = (kind === 'da' ? -0.02 : -0.03);
  g.textAlign = 'left'; g.textBaseline = 'alphabetic';
  g.font = `900 200px ${FONT}`; g.letterSpacing = '9px';
  let cap = g.measureText('Н').actualBoundingBoxAscent, m = g.measureText(word);
  const fs = 200 * Math.min(maxW / (m.actualBoundingBoxLeft + m.actualBoundingBoxRight), maxH / cap);
  g.font = `900 ${fs}px ${FONT}`; g.letterSpacing = `${fs * 0.045}px`;
  cap = g.measureText('Н').actualBoundingBoxAscent; m = g.measureText(word);
  const tx = S / 2 - (m.actualBoundingBoxRight - fs * 0.045 - m.actualBoundingBoxLeft) / 2, ty = S / 2 - cy * k + cap / 2;
  g.lineWidth = 0.026 * k;
  g.fillText(word, tx, ty); g.strokeText(word, tx, ty); g.letterSpacing = '0px';
  g.setTransform(k, 0, 0, -k, S / 2, S / 2);            // units, y up
  // rim
  g.beginPath(); g.arc(0, 0, 1.4, 0, Math.PI * 2); g.closePath(); g.moveTo(0.795, 0); g.arc(0, 0, 0.795, 0, Math.PI * 2, true); g.closePath(); g.fill('evenodd');
  // ring of beads
  for (let i = 0; i < 48; i++) { const a = i / 48 * Math.PI * 2; g.beginPath(); g.arc(Math.cos(a) * 0.735, Math.sin(a) * 0.735, 0.0135, 0, 7); g.fill(); }
  // the temper (angles are mirrored by the y flip: 0..PI is the upper half)
  g.lineWidth = 0.066;
  if (kind === 'da') {
    for (const sx of [-1, 1]) { g.beginPath(); g.arc(sx * 0.27, 0.36, 0.105, Math.PI * 0.08, Math.PI * 0.92); g.stroke(); }   // happy closed eyes
    g.beginPath(); g.arc(0, -0.27, 0.27, Math.PI * 1.2, Math.PI * 1.8); g.stroke();                                           // smile
    const star = (x, y, r) => { g.beginPath(); for (let i = 0; i < 8; i++) { const a = i * Math.PI / 4, rr = i % 2 ? r * 0.3 : r; g.lineTo(x + Math.sin(a) * rr, y + Math.cos(a) * rr); } g.closePath(); g.fill(); };
    star(0.585, 0.25, 0.075); star(-0.60, -0.17, 0.05);
  } else {
    for (const sx of [-1, 1]) {
      g.beginPath(); g.moveTo(sx * 0.37, 0.555); g.lineTo(sx * 0.13, 0.445); g.stroke();                                      // brows
      g.beginPath(); g.arc(sx * 0.255, 0.335, 0.058, 0, 7); g.fill();                                                         // eyes
    }
    g.beginPath(); g.arc(0, -0.71, 0.25, Math.PI * 0.2, Math.PI * 0.8); g.stroke();                                           // frown
  }
  return c;
}

function makeFace(kind) {
  const mask = drawMask(kind);
  const b = document.createElement('canvas'); b.width = b.height = S;
  const bg = b.getContext('2d', { willReadFrequently: true });
  bg.filter = 'blur(26px)'; bg.drawImage(mask, 0, 0); bg.filter = 'none';
  const vw = bg.getImageData(0, 0, S, S).data;
  bg.filter = 'blur(7px)'; bg.drawImage(mask, 0, 0); bg.filter = 'none';
  const v = bg.getImageData(0, 0, S, S).data;
  const H = new Float32Array(S * S), M = new Float32Array(S * S);   // H: relief only, the dome is added on the vertices
  const u = 2 * RF / S;
  for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) {
    const i = y * S + x, t = v[i * 4] / 255;
    const px = (x + 0.5) * u - RF, py = RF - (y + 0.5) * u, r2 = (px * px + py * py) / (RF * RF);
    H[i] = RELIEF * smooth(0.16, 0.84, t) * (0.72 + 0.28 * (r2 > 0.74 ? 1 : vw[i * 4] / 255));   // pillowed tops, flat rim
    M[i] = smooth(0.13, 0.21, t);
  }
  const pal = PAL[kind], hi = new THREE.Color(pal.hi), lo = new THREE.Color(pal.lo), gold = new THREE.Color(GOLD);
  const toS = (x) => Math.round(255 * (x <= 0.0031308 ? 12.92 * x : 1.055 * Math.pow(x, 1 / 2.4) - 0.055));
  const mk = () => { const c = document.createElement('canvas'); c.width = c.height = S; const g = c.getContext('2d'); return [c, g, g.createImageData(S, S)]; };
  const [cC, gC, iC] = mk(), [cO, gO, iO] = mk(), [cN, gN, iN] = mk(), [cK, gK, iK] = mk();
  // flake cells
  const FC = 3, fw = Math.ceil(S / FC), fx = new Float32Array(fw * fw), fy = new Float32Array(fw * fw);
  for (let i = 0; i < fw * fw; i++) { const a = Math.random() * 6.283, r = Math.pow(Math.random(), 1.5) * num('flake', 0.09); fx[i] = Math.cos(a) * r; fy[i] = Math.sin(a) * r; }
  for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) {
    const i = y * S + x, o = i * 4, m = M[i];
    const xl = Math.max(0, x - 1), xr = Math.min(S - 1, x + 1), yu = Math.max(0, y - 1), yd = Math.min(S - 1, y + 1);
    const dx = (H[y * S + xr] - H[y * S + xl]) / ((xr - xl) * u), dy = (H[yd * S + x] - H[yu * S + x]) / ((yd - yu) * u);
    let nx = -dx, ny = dy, nz = 1, l = Math.hypot(nx, ny, nz);
    iK.data[o] = (nx / l * 0.5 + 0.5) * 255; iK.data[o + 1] = (ny / l * 0.5 + 0.5) * 255; iK.data[o + 2] = (nz / l * 0.5 + 0.5) * 255; iK.data[o + 3] = 255;
    const f = ((y / FC) | 0) * fw + ((x / FC) | 0);
    nx += fx[f] * (1 - m); ny += fy[f] * (1 - m); l = Math.hypot(nx, ny, nz);
    iN.data[o] = (nx / l * 0.5 + 0.5) * 255; iN.data[o + 1] = (ny / l * 0.5 + 0.5) * 255; iN.data[o + 2] = (nz / l * 0.5 + 0.5) * 255; iN.data[o + 3] = 255;
    const px = (x + 0.5) * u - RF, py = RF - (y + 0.5) * u;
    // enamel: lighter towards the upper left, deeper at the walls
    const gsh = Math.min(1, Math.max(0, 0.5 + (py - px) * 0.42 - (px * px + py * py) * 0.25));
    const er = lo.r + (hi.r - lo.r) * gsh, eg = lo.g + (hi.g - lo.g) * gsh, eb = lo.b + (hi.b - lo.b) * gsh;
    iC.data[o] = toS(er + (gold.r - er) * m); iC.data[o + 1] = toS(eg + (gold.g - eg) * m); iC.data[o + 2] = toS(eb + (gold.b - eb) * m); iC.data[o + 3] = 255;
    iO.data[o] = (1 - m) * 255;                          // R clear coat
    iO.data[o + 1] = (0.34 + (0.2 - 0.34) * m) * 255;   // G roughness
    iO.data[o + 2] = (EM + (1 - EM) * m) * 255;      // B metalness
    iO.data[o + 3] = 255;
  }
  gC.putImageData(iC, 0, 0); gO.putImageData(iO, 0, 0); gN.putImageData(iN, 0, 0); gK.putImageData(iK, 0, 0);
  const tex = (c, srgb) => { const t = new THREE.CanvasTexture(c); t.anisotropy = MAXA; if (srgb) t.colorSpace = THREE.SRGBColorSpace; return t; };
  const mat = new THREE.MeshPhysicalMaterial({
    map: tex(cC, true), roughnessMap: tex(cO), metalnessMap: tex(cO), roughness: 1, metalness: 1,
    clearcoat: 1, clearcoatMap: tex(cO), clearcoatRoughness: 0.035, normalMap: tex(cN), clearcoatNormalMap: tex(cK),
    envMapIntensity: 1,
  });
  mat.normalMap.minFilter = THREE.LinearFilter; mat.normalMap.generateMipmaps = false;   // keep the flakes sparkling
  const geo = new THREE.RingGeometry(0, RF, 720, 300);
  const pos = geo.attributes.position;
  const sample = (X, Y) => {
    const fxp = Math.min(S - 1.001, Math.max(0, (X + RF) / u - 0.5)), fyp = Math.min(S - 1.001, Math.max(0, (RF - Y) / u - 0.5));
    const x0 = fxp | 0, y0 = fyp | 0, ax = fxp - x0, ay = fyp - y0;
    return (H[y0 * S + x0] * (1 - ax) + H[y0 * S + x0 + 1] * ax) * (1 - ay) + (H[(y0 + 1) * S + x0] * (1 - ax) + H[(y0 + 1) * S + x0 + 1] * ax) * ay;
  };
  const nor = geo.attributes.normal;
  for (let i = 0; i < pos.count; i++) {
    const X = pos.getX(i), Y = pos.getY(i), r2 = Math.min(1, (X * X + Y * Y) / (RF * RF));
    pos.setZ(i, HALF + sample(X, Y) + DOME * (1 - r2));
    const nx = 2 * DOME * X / (RF * RF), ny = 2 * DOME * Y / (RF * RF), l = Math.hypot(nx, ny, 1);
    nor.setXYZ(i, nx / l, ny / l, 1 / l);
  }
  return new THREE.Mesh(geo, mat);
}

// ---- 5. the coin ---------------------------------------------------------------------------------------------------
function makeCoin() {
  const coin = new THREE.Group();
  const da = makeFace('da'); coin.add(da);
  const net = makeFace('net'); net.rotation.x = Math.PI; coin.add(net);
  const goldMat = new THREE.MeshPhysicalMaterial({ color: GOLD, metalness: 1, roughness: 0.2, side: THREE.DoubleSide });
  // body: gold rim with a groove; half profile from the middle of the edge up to the face
  const half = [[0.972, 0], [0.972, 0.070], [0.985, 0.078], [1.0, 0.082]];
  const R = 0.062, cx = 1.0 - R, cyy = TOP + 0.001 - R;
  for (let i = 0; i <= 14; i++) { const a = i / 14 * Math.PI / 2; half.push([cx + Math.cos(a) * R, cyy + Math.sin(a) * R]); }
  half.push([0.885, TOP + 0.001]);
  const pts = [...half.slice().reverse().map(([r, y]) => new THREE.Vector2(r, -y)), ...half.slice(1).map(([r, y]) => new THREE.Vector2(r, y))];
  const body = new THREE.Mesh(new THREE.LatheGeometry(pts, 256), goldMat);
  body.geometry.rotateX(Math.PI / 2);
  coin.add(body);
  // two enamel bands in the groove: the half next to each face wears that face's colour
  const band = (col, sign) => {
    const p = [[0.972, 0.0], [0.986, 0.008], [0.990, 0.035], [0.986, 0.062], [0.972, 0.071]].map(([r, y]) => new THREE.Vector2(r, y * sign));
    if (sign > 0) p.reverse();
    const m = new THREE.Mesh(new THREE.LatheGeometry(p, 256), new THREE.MeshPhysicalMaterial({ color: col, metalness: 0.35, roughness: 0.4, clearcoat: 1, clearcoatRoughness: 0.04, side: THREE.DoubleSide }));
    m.geometry.rotateX(Math.PI / 2);
    coin.add(m);
  };
  band(new THREE.Color(PAL.da.hi).lerp(new THREE.Color(PAL.da.lo), 0.45), 1);
  band(new THREE.Color(PAL.net.hi).lerp(new THREE.Color(PAL.net.lo), 0.45), -1);
  return coin;
}
const coin = makeCoin();
scene.add(coin);

// ---- 6. baked contact shadow: top-down silhouette, blurred -----------------------------------------------------------
const SH = 512, SPAN = 3.2;
const shCam = new THREE.OrthographicCamera(-SPAN, SPAN, SPAN, -SPAN, 0.1, 20);
shCam.position.set(0, 10, 0); shCam.up.set(0, 0, -1); shCam.lookAt(0, 0, 0);
const shRT = new THREE.WebGLRenderTarget(SH, SH);
const white = new THREE.MeshBasicMaterial({ color: 0xffffff, side: THREE.DoubleSide, toneMapped: false });
const shadowLayers = [0, 1].map((i) => {
  const c = document.createElement('canvas'); c.width = c.height = SH;
  const t = new THREE.CanvasTexture(c); t.flipY = false;
  const m = new THREE.Mesh(new THREE.PlaneGeometry(SPAN * 2, SPAN * 2), new THREE.MeshBasicMaterial({ color: PAL.shadow, alphaMap: t, transparent: true, depthWrite: false, toneMapped: false }));
  m.rotation.x = -Math.PI / 2; m.position.y = 0.001 + i * 0.001; m.renderOrder = -1;
  scene.add(m);
  return { c, t, m };
});
function bakeShadow(spec) {
  const bgKeep = scene.background;
  shadowLayers.forEach((l) => { l.m.visible = false; });
  scene.background = null; scene.overrideMaterial = white;
  renderer.setRenderTarget(shRT); renderer.setClearColor(0x000000, 1); renderer.clear();
  renderer.render(scene, shCam);
  const px = new Uint8Array(SH * SH * 4);
  renderer.readRenderTargetPixels(shRT, 0, 0, SH, SH, px);
  renderer.setRenderTarget(null); scene.overrideMaterial = null; scene.background = bgKeep;
  const src = document.createElement('canvas'); src.width = src.height = SH;
  src.getContext('2d').putImageData(new ImageData(new Uint8ClampedArray(px.buffer), SH, SH), 0, 0);
  shadowLayers.forEach((l, i) => {
    const s = spec[i], g = l.c.getContext('2d');
    g.filter = 'none'; g.fillStyle = '#000'; g.fillRect(0, 0, SH, SH);
    g.filter = `blur(${s.blur * SH / (SPAN * 2)}px)`;
    const k = s.scale || 1, w = SH * k;
    g.drawImage(src, (SH - w) / 2, (SH - w) / 2, w, w);
    g.filter = 'none';
    l.t.needsUpdate = true; l.m.material.opacity = s.opacity; l.m.visible = true;
    l.m.position.x = s.dx || 0; l.m.position.z = s.dz || 0;
  });
}

// ---- 7. poses and jobs ----------------------------------------------------------------------------------------------
const FLAT = new THREE.Quaternion().setFromAxisAngle(new THREE.Vector3(1, 0, 0), -Math.PI / 2);   // ДА up, word upright for the camera
const qAxis = (x, y, z, deg) => new THREE.Quaternion().setFromAxisAngle(new THREE.Vector3(x, y, z).normalize(), deg * Math.PI / 180);
const LIE = TOP + DOME * 0.5;
const POSES = {
  '01_idle_da': () => {
    coin.position.set(0, LIE, 0); coin.quaternion.copy(FLAT);
    return [{ blur: 0.05, opacity: 0.72, dx: 0.03, dz: 0.03 }, { blur: 0.30, opacity: 0.55, dx: 0.12, dz: 0.10, scale: 1.04 }];
  },
  '02_flip': () => {
    coin.position.set(0, 0.86, 0.25);
    const n = new THREE.Vector3(num('nx', 0.52), num('ny', 0.60), num('nz', 0.60)).normalize();
    coin.quaternion.setFromUnitVectors(new THREE.Vector3(0, 1, 0), n).multiply(qAxis(0, 1, 0, num('fr', 14))).multiply(FLAT);
    return [{ blur: 0.20, opacity: 0.34, dx: 0.10, dz: 0.12, scale: 0.84 }, { blur: 0.45, opacity: 0.40, dx: 0.16, dz: 0.16, scale: 0.9 }];
  },
  '03_net': () => {
    coin.position.set(0, LIE, 0); coin.quaternion.copy(qAxis(1, 0, 0, 180)).multiply(FLAT);
    return [{ blur: 0.05, opacity: 0.72, dx: 0.03, dz: 0.03 }, { blur: 0.30, opacity: 0.55, dx: 0.12, dz: 0.10, scale: 1.04 }];
  },
  '04_edge': () => {
    coin.quaternion.copy(qAxis(0, 0, 1, -5)).multiply(qAxis(0, 1, 0, num('ey', 32))).multiply(qAxis(1, 0, 0, num('ex', -11)));
    coin.position.set(-0.12, 0.985, 0.5);
    return [{ blur: 0.05, opacity: 0.75, dx: 0.02, dz: 0.02 }, { blur: 0.32, opacity: 0.45, dx: 0.25, dz: 0.2, scale: 1.0 }];
  },
};
const out = document.createElement('canvas'); out.width = out.height = OUT;
async function shot(name) {
  const spec = POSES[name]();
  coin.updateMatrixWorld(true);
  bakeShadow(spec);
  renderer.setClearColor(0x000000, 1);
  renderer.render(scene, camera);
  const g = out.getContext('2d'); g.imageSmoothingEnabled = true; g.imageSmoothingQuality = 'high';
  g.drawImage(renderer.domElement, 0, 0, OUT, OUT);
  await post('/save?name=' + encodeURIComponent('shots/' + name + '.png'), out.toDataURL('image/png'));
}
(async () => {
  await document.fonts.ready;
  log('font Segoe UI Black: ' + document.fonts.check('900 20px "Segoe UI Black"') + ', anisotropy ' + MAXA);
  const only = Q.get('only');
  for (const name of Object.keys(POSES)) if (!only || name.startsWith(only)) await shot(name);
  await post('/done', '');
})();
