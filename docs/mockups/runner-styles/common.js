// Runner style stills: shared stage. Frame 520x260 units, 3 px per unit, ground line at frame y = 206.
// World: x = frame x, y up from the ground (0 = ground), z towards the viewer; the runner lives at z = 0.
// Camera: ORTHOGRAPHIC, looking 15 degrees down (so the top of the ground is visible and takes contact shadows);
// no convergence, every depth layer tiles and can scroll at its own speed.
// Run: python tools/run.py "style=a"   /   python tools/run.py "style=b"   then   python tools/pack.py
import * as THREE from 'three';

export const Q = new URLSearchParams(location.search);
const post = (url, body) => fetch(url, { method: 'POST', body });
export const log = (...a) => post('/log', a.map((v) => (typeof v === 'string' ? v : JSON.stringify(v))).join(' '));
addEventListener('error', (e) => { post('/log', 'ERROR ' + e.message + ' @' + e.lineno).then(() => post('/done', '')); });
addEventListener('unhandledrejection', (e) => { post('/log', 'REJECTION ' + (e.reason && (e.reason.stack || e.reason.message) || e.reason)).then(() => post('/done', '')); });
{ const w0 = console.warn; console.warn = (...a) => { w0(...a); post('/log', 'warn: ' + a.join(' ')); }; }
{ const w0 = console.error; console.error = (...a) => { w0(...a); post('/log', 'error: ' + a.join(' ')); }; }

export const FW = 520, FH = 260, PX = 3, W = FW * PX, H = FH * PX, GROUND = 206;
export const TILT = 15 * Math.PI / 180;
export const SAMPLES = +(Q.get('n') || 64);

export function stage({ toneMapping = THREE.ACESFilmicToneMapping, exposure = 1 } = {}) {
  const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true, powerPreference: 'high-performance' });
  renderer.setPixelRatio(1);
  renderer.setSize(W, H, false);
  renderer.toneMapping = toneMapping;
  renderer.toneMappingExposure = exposure;
  renderer.outputColorSpace = THREE.SRGBColorSpace;
  renderer.shadowMap.enabled = true;
  renderer.shadowMap.type = THREE.PCFShadowMap;
  document.body.appendChild(renderer.domElement);
  const scene = new THREE.Scene();
  const camera = new THREE.OrthographicCamera(-FW / 2, FW / 2, FH / 2, -FH / 2, 1, 3000);
  const focus = new THREE.Vector3(FW / 2, (GROUND - FH / 2) / Math.cos(TILT), 0);
  const dir = new THREE.Vector3(0, -Math.sin(TILT), -Math.cos(TILT));
  const camPos = focus.clone().addScaledVector(dir, -1200);
  camera.position.copy(camPos); camera.lookAt(focus); camera.updateMatrixWorld();
  return { renderer, scene, camera, focus, camPos };
}

// frame position (units, y down) of a world point
export function toFrame(st, p) { const v = p.clone().project(st.camera); return [(v.x + 1) / 2 * FW, (1 - v.y) / 2 * FH]; }

const halton = (i, b) => { let f = 1, r = 0; while (i > 0) { f /= b; r += f * (i % b); i = Math.floor(i / b); } return r; };

// Accumulation: every sample moves the key light inside a disc (soft shadows), shifts the picture by a sub-pixel
// (antialiasing) and swings the camera around the focus point (depth of field: z = 0 stays sharp, far layers blur).
export function accumulate(st, { key, lightR = 0, aperture = 0, samples = SAMPLES }) {
  const { renderer, scene, camera, focus, camPos } = st;
  const gl = renderer.getContext();
  const buf = new Uint8Array(W * H * 4), sum = new Float32Array(W * H * 4);
  const K0 = key ? key.position.clone() : null;
  let u, v;
  if (key) { const d = K0.clone().sub(key.target.position).normalize(); u = new THREE.Vector3().crossVectors(d, new THREE.Vector3(0, 1, 0)).normalize(); v = new THREE.Vector3().crossVectors(d, u).normalize(); }
  const cx = new THREE.Vector3(1, 0, 0), cy = new THREE.Vector3(0, Math.cos(TILT), -Math.sin(TILT));
  for (let i = 0; i < samples; i++) {
    if (key) { const r = Math.sqrt(halton(i + 1, 2)) * lightR, a = halton(i + 1, 3) * Math.PI * 2; key.position.copy(K0).addScaledVector(u, Math.cos(a) * r).addScaledVector(v, Math.sin(a) * r); }
    { const r = Math.sqrt(halton(i + 1, 11)) * aperture * 1200, a = halton(i + 1, 13) * Math.PI * 2;
      camera.position.copy(camPos).addScaledVector(cx, Math.cos(a) * r).addScaledVector(cy, Math.sin(a) * r); camera.lookAt(focus); camera.updateMatrixWorld(); }
    camera.setViewOffset(W, H, halton(i + 1, 5) - 0.5, halton(i + 1, 7) - 0.5, W, H);
    renderer.render(scene, camera);
    gl.readPixels(0, 0, W, H, gl.RGBA, gl.UNSIGNED_BYTE, buf);
    for (let p = 0; p < buf.length; p++) sum[p] += buf[p];
  }
  if (key) key.position.copy(K0);
  camera.position.copy(camPos); camera.lookAt(focus); camera.clearViewOffset(); camera.updateMatrixWorld();
  // the drawing buffer is premultiplied: straight colour = sum(rgb) / sum(a), alpha = mean(a)
  const c = document.createElement('canvas'); c.width = W; c.height = H;
  const x = c.getContext('2d'), im = x.createImageData(W, H), k = 1 / samples;
  for (let y = 0; y < H; y++) for (let xx = 0; xx < W; xx++) {
    const s = ((H - 1 - y) * W + xx) * 4, o = (y * W + xx) * 4, a = sum[s + 3];
    if (a < 0.5) continue;
    const q = 255 / a;
    im.data[o] = Math.min(255, sum[s] * q + 0.5); im.data[o + 1] = Math.min(255, sum[s + 1] * q + 0.5); im.data[o + 2] = Math.min(255, sum[s + 2] * q + 0.5); im.data[o + 3] = a * k + 0.5;
  }
  x.putImageData(im, 0, 0);
  return c;
}

// soft glow of the bright parts, added on top
export function bloom(c, { threshold = 0.72, radius = 18, strength = 0.8 } = {}) {
  const t = document.createElement('canvas'); t.width = W; t.height = H;
  const tx = t.getContext('2d'); tx.drawImage(c, 0, 0);
  const im = tx.getImageData(0, 0, W, H), d = im.data, th = threshold * 255;
  for (let p = 0; p < d.length; p += 4) {
    const m = Math.max(d[p], d[p + 1], d[p + 2]), k = m <= th ? 0 : (m - th) / (255 - th);
    d[p] *= k; d[p + 1] *= k; d[p + 2] *= k;
  }
  tx.putImageData(im, 0, 0);
  const x = c.getContext('2d');
  x.save(); x.globalCompositeOperation = 'lighter';
  for (const [r, a] of [[radius * 0.25, 0.5], [radius, 0.6], [radius * 3, 0.5]]) { x.filter = `blur(${r}px)`; x.globalAlpha = a * strength; x.drawImage(t, 0, 0); }
  x.restore();
}

export function vignette(c, a = 0.35) {
  const x = c.getContext('2d'), g = x.createRadialGradient(W / 2, H / 2, H * 0.45, W / 2, H / 2, W * 0.62);
  g.addColorStop(0, 'rgba(0,0,0,0)'); g.addColorStop(1, `rgba(0,0,0,${a})`);
  x.fillStyle = g; x.fillRect(0, 0, W, H);
}

// fine film grain: hides banding in the smooth gradients
export function grain(c, amount = 2.2) {
  const x = c.getContext('2d'), im = x.getImageData(0, 0, W, H), d = im.data;
  let s = 12345;
  for (let p = 0; p < d.length; p += 4) { s = (s * 1664525 + 1013904223) >>> 0; const n = ((s >>> 8) / 16777216 - 0.5) * 2 * amount; d[p] += n; d[p + 1] += n; d[p + 2] += n; }
  x.putImageData(im, 0, 0);
}

export function rounded(c, r = 44) {
  const o = document.createElement('canvas'); o.width = W; o.height = H;
  const x = o.getContext('2d'); x.beginPath(); x.roundRect(0, 0, W, H, r); x.clip(); x.drawImage(c, 0, 0);
  return o;
}

export const save = (name, canvas) => post('/save?name=' + encodeURIComponent(name), canvas.toDataURL('image/png'));
export const done = () => post('/done', '');

// ---- geometry helpers --------------------------------------------------------------------------------------------
export function limb(a, b, r, mat, r2 = r) {       // capsule (or tapered capsule) from a to b
  const A = new THREE.Vector3(...a), B = new THREE.Vector3(...b), len = A.distanceTo(B);
  const g = new THREE.Group();
  const cyl = new THREE.Mesh(new THREE.CylinderGeometry(r2, r, len, 28, 1, true), mat);
  const s1 = new THREE.Mesh(new THREE.SphereGeometry(r, 28, 18), mat), s2 = new THREE.Mesh(new THREE.SphereGeometry(r2, 28, 18), mat);
  s1.position.y = -len / 2; s2.position.y = len / 2;
  g.add(cyl, s1, s2);
  g.position.copy(A).add(B).multiplyScalar(0.5);
  g.quaternion.setFromUnitVectors(new THREE.Vector3(0, 1, 0), B.clone().sub(A).normalize());
  return g;
}
export function ball(p, r, mat, sx = 1, sy = 1, sz = 1) {
  const m = new THREE.Mesh(new THREE.SphereGeometry(r, 40, 28), mat); m.position.set(...p); m.scale.set(sx, sy, sz); return m;
}
export function rbox(w, h, d, r, mat, seg = 6) {    // box with rounded edges, centred
  const s = new THREE.Shape(), x = -w / 2 + r, y = -h / 2 + r, ww = w - 2 * r, hh = h - 2 * r;
  s.absarc(x, y, r, Math.PI, Math.PI * 1.5); s.absarc(x + ww, y, r, Math.PI * 1.5, Math.PI * 2); s.absarc(x + ww, y + hh, r, 0, Math.PI / 2); s.absarc(x, y + hh, r, Math.PI / 2, Math.PI);
  const bev = Math.min(r, d / 2 - 0.01);
  const g = new THREE.ExtrudeGeometry(s, { depth: d - 2 * bev, bevelEnabled: true, bevelThickness: bev, bevelSize: bev, bevelOffset: -bev, bevelSegments: seg, curveSegments: 10 });
  g.translate(0, 0, -(d - 2 * bev) / 2);
  return new THREE.Mesh(g, mat);
}
export function shadows(root, cast = true, receive = true) { root.traverse((o) => { if (o.isMesh) { o.castShadow = cast; o.receiveShadow = receive; } }); return root; }
export function rnd(seed) { let s = seed >>> 0; return () => { s = (s * 1664525 + 1013904223) >>> 0; return (s >>> 8) / 16777216; }; }
export { THREE };

// ---- sprite export -------------------------------------------------------------------------------------------------
// glow for a picture with alpha; wrap = the picture tiles sideways, so the glow must cross the seam
export function bloomA(c, { threshold = 0.78, radius = 16, strength = 0.5, wrap = false } = {}) {
  const P = wrap ? Math.ceil(radius * 8) : 0, BW = W + 2 * P;
  const big = document.createElement('canvas'); big.width = BW; big.height = H;
  const bx = big.getContext('2d');
  for (const dx of wrap ? [-W, 0, W] : [0]) bx.drawImage(c, P + dx, 0);
  const t = document.createElement('canvas'); t.width = BW; t.height = H;
  const tx = t.getContext('2d'); tx.drawImage(big, 0, 0);
  const im = tx.getImageData(0, 0, BW, H), d = im.data, th = threshold * 255;
  for (let p = 0; p < d.length; p += 4) {
    const m = Math.max(d[p], d[p + 1], d[p + 2]), k = m <= th ? 0 : (m - th) / (255 - th);
    d[p + 3] *= k;
  }
  tx.putImageData(im, 0, 0);
  bx.save(); bx.globalCompositeOperation = 'lighter';
  for (const [r, a] of [[radius * 0.25, 0.5], [radius, 0.6], [radius * 3, 0.5]]) { bx.filter = `blur(${r}px)`; bx.globalAlpha = a * strength; bx.drawImage(t, 0, 0); }
  bx.restore();
  const o = document.createElement('canvas'); o.width = W; o.height = H; o.getContext('2d').drawImage(big, -P, 0);
  return o;
}
export function bbox(c, rowsOnly = false, min = 3) {
  const d = c.getContext('2d').getImageData(0, 0, W, H).data;
  let x0 = W, y0 = H, x1 = -1, y1 = -1;
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) if (d[(y * W + x) * 4 + 3] >= min) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y; }
  if (rowsOnly) { x0 = 0; x1 = W - 1; }
  return { x: x0, y: y0, w: x1 - x0 + 1, h: y1 - y0 + 1 };
}
export function crop(c, r) { const o = document.createElement('canvas'); o.width = r.w; o.height = r.h; o.getContext('2d').drawImage(c, -r.x, -r.y); return o; }
// a layer that repeats every 520 units: the group plus a copy on each side
export function tiled(g) { const out = new THREE.Group(); out.add(g); for (const dx of [-FW, FW]) { const c = g.clone(true); c.position.x += dx; out.add(c); } return out; }

// passes: { name, show: [objects], strip, toBottom, full, ap, bloom, shadow, points: {k: Vector3}, before, after, post, sameRect }
export async function runPasses(st, dir, world, passes, base) {
  const raw = {}, only = Q.get('only');
  st.scene.background = null; st.renderer.setClearColor(0x000000, 0);
  for (const p of passes) {
    if (only && !only.split(',').includes(p.name)) continue;
    world.children.forEach((o) => { o.visible = false; });
    (p.show || []).forEach((o) => { o.visible = true; });
    if (p.shadow && base.catcher) base.catcher.visible = true;
    if (p.before) p.before();
    let c = accumulate(st, { key: base.key, lightR: base.lightR, aperture: p.ap || 0 });
    if (p.after) p.after();
    if (p.bloom) c = bloomA(c, { ...p.bloom, wrap: !!p.strip });
    if (p.post) p.post(c);
    let rect = p.full ? { x: 0, y: 0, w: W, h: H } : bbox(c, !!p.strip);
    if (p.toBottom) rect.h = H - rect.y;
    if (p.sameRect) rect = raw[p.sameRect].rect;
    await save(dir + '/' + p.name + '.png', crop(c, rect));
    const pts = {};
    for (const k in (p.points || {})) { const f = toFrame(st, p.points[k]); pts[k] = [Math.round(f[0] * PX - rect.x), Math.round(f[1] * PX - rect.y)]; }
    raw[p.name] = { rect, pts };
    log(p.name, rect, pts);
  }
  await post('/save?name=' + encodeURIComponent(dir + '/raw/raw' + (only ? '_' + only.replace(/,/g, '_') : '') + '.json'), JSON.stringify(raw, null, 1));
}
