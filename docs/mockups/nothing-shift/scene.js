// "Smena" (work-and-rest countdown), Nothing look with acid glossy accents: every 3D sprite of ../shift-contract.md.
// Run: python tools/run.py "job=export"  (optional &only=name,name &n=32)  ->  raw/*.png (full frame, transparent),
// raw/geom.json (pivots in frame pixels), export/bg_work.png, export/bg_rest.png. Then python tools/build.py.
// World: x = frame x (units), y up from the floor, z towards the viewer; camera orthographic, 15 degrees down.
import { THREE, Q, log, stage, accumulate, bloom, vignette, grain, save, done, limb, ball, rbox, shadows, rnd, toFrame, FW, GROUND, TILT, SAMPLES } from './common.js';

const S = Math.sin(TILT), C = Math.cos(TILT);
const wy = (fy, z) => (GROUND + z * S - fy) / C;
const st = stage({ exposure: 1.0 });
const { renderer, scene } = st;
const BG = new THREE.Color(0x0b0b0c);
const ONLY = Q.get('only') ? Q.get('only').split(',') : null;
const V = (x, y, z) => new THREE.Vector3(x, y, z);
const f = (x, y, z) => toFrame(st, V(x, y, z)).map((v) => +(v * 3).toFixed(2));
const geom = {};

// ---- studio environment ---------------------------------------------------------------------------------------------
function studio() {
  const s = new THREE.Scene();
  s.add(new THREE.Mesh(new THREE.SphereGeometry(60, 32, 16), new THREE.MeshBasicMaterial({ color: 0x060606, side: THREE.BackSide })));
  const fade = (() => { const c = document.createElement('canvas'); c.width = 4; c.height = 256; const x = c.getContext('2d'), g = x.createLinearGradient(0, 0, 0, 256); g.addColorStop(0, '#000'); g.addColorStop(0.5, '#888'); g.addColorStop(1, '#fff'); x.fillStyle = g; x.fillRect(0, 0, 4, 256); return new THREE.CanvasTexture(c); })();
  const box = (w, h, pos, k, map = null) => { const m = new THREE.MeshBasicMaterial({ side: THREE.DoubleSide, map }); m.color.setRGB(k, k, k); const p = new THREE.Mesh(new THREE.PlaneGeometry(w, h), m); p.position.set(...pos); p.lookAt(0, 0, 0); s.add(p); };
  box(26, 12, [-4, 16, 6], 6, fade); box(3, 16, [-20, 6, 8], 7); box(2, 12, [20, 5, 4], 3.2); box(20, 5, [0, -3, 18], 1.6); box(24, 2, [0, 8, -18], 5);
  const pm = new THREE.PMREMGenerator(renderer); const rt = pm.fromScene(s, 0.03); pm.dispose(); return rt.texture;
}
scene.environment = studio();

// ---- light rigs -----------------------------------------------------------------------------------------------------
const rigs = {};
function rig(name, envI, keyColor, keyI, from, to, extras = []) {
  const g = new THREE.Group();
  const key = new THREE.DirectionalLight(keyColor, keyI);
  key.position.set(...from); key.target.position.set(...to);
  key.castShadow = true; key.shadow.mapSize.set(4096, 4096);
  Object.assign(key.shadow.camera, { left: -330, right: 330, top: 300, bottom: -300, near: 50, far: 1800 });
  key.shadow.bias = -0.0004; key.shadow.normalBias = 0.25;
  g.add(key, key.target, ...extras); scene.add(g);
  rigs[name] = { g, key, envI };
}
const pl = (color, i, dist, pos) => { const l = new THREE.PointLight(color, i, dist, 2); l.position.set(...pos); return l; };
const dl = (color, i, from, to) => { const l = new THREE.DirectionalLight(color, i); l.position.set(...from); l.target.position.set(...to); const g = new THREE.Group(); g.add(l, l.target); return g; };
{
  const spot = new THREE.SpotLight(0xe6eeff, 26000, 260, 0.95, 0.9, 2); spot.position.set(351, 119, -22); spot.target.position.set(366, 55, -14);
  rig('work', 0.75, 0xeef3ff, 1.9, [200, 520, 380], [390, 60, -30], [spot, spot.target,
    pl(0xcfe0ff, 1600, 130, [298, 95, -14]), pl(0xd8e6ff, 5000, 170, [472, 118, -46]), pl(0xe8f0ff, 7000, 170, [351, 112, -40]), pl(0xcfe0ff, 3000, 140, [298, 93, -52])]);
  rig('rest', 0.42, 0xffe2cc, 1.25, [180, 420, 360], [400, 40, -30], [
    pl(0xff9a3c, 16000, 360, [262, 152, -24]), pl(0xff9a3c, 4000, 220, [262, 150, -54]), pl(0xbfd4ff, 900, 100, [262, 62, 14]), pl(0xffdcc0, 7000, 300, [430, 150, 70])]);
  rig('studio', 1.0, 0xffffff, 2.1, [120, 480, 400], [260, 70, 0], [dl(0xffffff, 1.4, [200, 220, 500], [260, 70, 0])]);
}
function useRig(name) { for (const k in rigs) rigs[k].g.visible = k === name; scene.environmentIntensity = rigs[name].envI; return rigs[name].key; }

// ---- materials ------------------------------------------------------------------------------------------------------
const tex = (w, h, draw, rx = 1, ry = 1) => { const c = document.createElement('canvas'); c.width = w; c.height = h; draw(c.getContext('2d'), w, h); const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(rx, ry); t.colorSpace = THREE.SRGBColorSpace; t.anisotropy = 8; return t; };
const acid = (color, em = 0.34) => new THREE.MeshPhysicalMaterial({ color, roughness: 0.16, clearcoat: 1, clearcoatRoughness: 0.04, emissive: color, emissiveIntensity: em });
const LIME = 0xa8ff00, MAGENTA = 0xff1fd0, CYAN = 0x00e5ff, YELLOW = 0xffe600, VIOLET = 0x7a4dff, ORANGE = 0xff6a00;
const basic = (r, g, b) => { const m = new THREE.MeshBasicMaterial(); m.color.setRGB(r, g, b); return m; };
const M = {
  white: new THREE.MeshPhysicalMaterial({ color: 0xe9e6df, roughness: 0.5, clearcoat: 0.35, clearcoatRoughness: 0.45, emissive: 0xe9e6df, emissiveIntensity: 0.05, sheen: 0.4, sheenRoughness: 0.6, sheenColor: 0xffffff }),
  gloss: new THREE.MeshPhysicalMaterial({ color: 0xf0ede6, roughness: 0.2, clearcoat: 1, clearcoatRoughness: 0.08, emissive: 0xf0ede6, emissiveIntensity: 0.05 }),
  grey: new THREE.MeshPhysicalMaterial({ color: 0xc4c2bc, roughness: 0.6, clearcoat: 0.2, clearcoatRoughness: 0.5 }),
  card: new THREE.MeshStandardMaterial({ color: 0xf1eee7, roughness: 0.75, emissive: 0xf1eee7, emissiveIntensity: 0.06 }),
  red: new THREE.MeshPhysicalMaterial({ color: 0xff3038, roughness: 0.45, clearcoat: 0.5, clearcoatRoughness: 0.3, emissive: 0xff3038, emissiveIntensity: 0.32 }),
  eye: new THREE.MeshPhysicalMaterial({ color: 0x050506, roughness: 0.2, clearcoat: 1, clearcoatRoughness: 0.05 }),
  glint: basic(1, 1, 1),
  visor: new THREE.MeshPhysicalMaterial({ color: 0x040405, roughness: 0.6, clearcoat: 0.3, clearcoatRoughness: 0.5 }),
  alu: new THREE.MeshStandardMaterial({ color: 0xd6d6d4, metalness: 1, roughness: 0.25 }),
  darkAlu: new THREE.MeshStandardMaterial({ color: 0x3a3a3e, metalness: 0.9, roughness: 0.4 }),
  deskTop: new THREE.MeshPhysicalMaterial({ color: 0x1c1c20, roughness: 0.42, metalness: 0.3, clearcoat: 0.6, clearcoatRoughness: 0.3 }),
  chair: new THREE.MeshPhysicalMaterial({ color: 0x47474d, roughness: 0.7, clearcoat: 0.2, clearcoatRoughness: 0.5 }),
  sofa: new THREE.MeshPhysicalMaterial({ color: 0x74747e, roughness: 0.95, sheen: 1, sheenRoughness: 0.5, sheenColor: 0x9a9aa6 }),
  pillow: new THREE.MeshPhysicalMaterial({ color: 0xcfccc6, roughness: 0.9, sheen: 0.8, sheenRoughness: 0.5, sheenColor: 0xffffff }),
  floor: new THREE.MeshStandardMaterial({ color: 0x08080a, roughness: 0.5, metalness: 0.1 }),
  glassDark: new THREE.MeshStandardMaterial({ color: 0x050608, roughness: 0.9 }),
  glyph: basic(1.5, 1.46, 1.38), redGlow: basic(1.6, 0.2, 0.22), amber: basic(1.5, 0.66, 0.14), coolGlow: basic(1.4, 1.5, 1.7),
  coffee: new THREE.MeshPhysicalMaterial({ color: 0x1a0f0a, roughness: 0.15, clearcoat: 1 }),
  lime: acid(LIME), magenta: acid(MAGENTA), cyan: acid(CYAN), yellow: acid(YELLOW), violet: acid(VIOLET, 0.5), orange: acid(ORANGE),
};
const shadowMat = new THREE.ShadowMaterial({ opacity: 0.5 });

// ---- helpers --------------------------------------------------------------------------------------------------------
const T = {};                                            // top-level things by name
const add = (name, g) => { shadows(g); g.traverse((o) => { if (o.isMesh && o.material.isMeshBasicMaterial) o.castShadow = false; }); T[name] = g; scene.add(g); return g; };
const grp = (...kids) => { const g = new THREE.Group(); g.add(...kids); return g; };
const at = (o, x, y, z) => { o.position.set(x, y, z); return o; };
const lathe = (prof, mat, seg = 48) => { const m = new THREE.Mesh(new THREE.LatheGeometry(prof.map(([a, b]) => new THREE.Vector2(a, b)), seg), mat); m.material = mat; return m; };
const torus = (R, t, mat, arc = Math.PI * 2) => new THREE.Mesh(new THREE.TorusGeometry(R, t, 16, 48, arc), mat);
const box = (w, h, d, r, mat, x, y, z) => at(rbox(w, h, d, r, mat), x, y, z);
const dots = (list, mat) => { const m = new THREE.InstancedMesh(new THREE.CircleGeometry(1, 20), mat, list.length); const o = new THREE.Object3D(); list.forEach(([x, y, z, r], i) => { o.position.set(x, y, z); o.scale.setScalar(r); o.updateMatrix(); m.setMatrixAt(i, o.matrix); }); return m; };

// ---- the room shared by both scenes: wall, floor, shelf ----------------------------------------------------------------
const WZ = -70;
{
  const wt = tex(2400, 1040, (x, w, h) => {
    x.fillStyle = '#1b1b1e'; x.fillRect(0, 0, w, h);
    for (let fx = 6; fx < 600; fx += 6.5) for (let yy = 3; yy < 260; yy += 6.5) {
      const wx = fx - 40, k = Math.min(1, Math.max(0, (wx - 236) / 60)); if (k <= 0) continue;
      x.globalAlpha = k * k * (3 - 2 * k); x.fillStyle = '#3b3b42'; x.beginPath(); x.arc(fx * 4, yy * 4, 3.8, 0, 7); x.fill();
    }
    x.globalAlpha = 1;
  });
  const wall = new THREE.Mesh(new THREE.PlaneGeometry(600, 260), new THREE.MeshStandardMaterial({ map: wt, roughness: 0.93 }));
  wall.position.set(260, 115, WZ);
  add('wall', grp(wall));
  const fl = new THREE.Mesh(new THREE.PlaneGeometry(600, 190), M.floor); fl.rotation.x = -Math.PI / 2; fl.position.set(260, 0, 25);
  add('floor', grp(fl, box(600, 2.4, 1.2, 0.4, M.alu, 260, 1.2, WZ + 0.7)));
  add('shelf', grp(box(212, 2.6, 18, 0.9, M.white, 394, 171.1, -61), box(212, 0.7, 0.7, 0.2, M.alu, 394, 172.2, -51.9)));
  T.shelf.traverse((o) => { o.castShadow = false; });
  const p = f(302, 172.4, -61); geom.shelf = [p[0], p[1] + 6]; geom.shelfStep = 78;
}
function windowDots(kind, cx) {
  const cy = wy(104, WZ), g = new THREE.Group(), L = { hi: [], mid: [], dim: [] }, r = rnd(11);
  g.add(at(new THREE.Mesh(new THREE.PlaneGeometry(54, 50), M.glassDark), cx, cy, WZ + 0.4));
  for (const s of [-1, 1]) { g.add(box(58, 2.2, 2.6, 1, M.white, cx, cy + s * 25, WZ + 1.3)); g.add(box(2.2, 52, 2.6, 1, M.white, cx + s * 28, cy, WZ + 1.3)); }
  g.add(box(64, 1.6, 6, 0.6, M.white, cx, cy - 27, WZ + 3));
  for (let i = -7; i <= 7; i++) for (let j = -7; j <= 6; j++) {
    const x = i * 3.4, y = j * 3.4 + 1.7, P = [cx + x, cy + y, WZ + 0.6];
    if (kind === 'work') {
      const sun = Math.hypot(x - 11.5, y - 9.2) < 8, cloud = (Math.abs(y + 11.5) < 3 && x > -21 && x < 3) || (Math.abs(y + 6.9) < 3 && x > -16 && x < -3);
      if (cloud) L.mid.push([...P, 1.35]); else if (sun) L.hi.push([...P, 1.45]); else L.dim.push([...P, 0.85]);
    } else {
      const moon = Math.hypot(x - 3, y - 3) < 13 && Math.hypot(x - 9.5, y - 7) > 12;
      if (moon) L.hi.push([...P, 1.4]); else if (r() < 0.06) L.mid.push([...P, 0.8]); else L.dim.push([...P, 0.6]);
    }
  }
  if (kind === 'work') g.add(dots(L.hi, basic(1.7, 1.6, 1.3)), dots(L.mid, basic(0.95, 1.0, 1.1)), dots(L.dim, basic(0.1, 0.13, 0.19)));
  else g.add(dots(L.hi, basic(1.2, 1.15, 1.0)), dots(L.mid, basic(0.5, 0.5, 0.48)), dots(L.dim, basic(0.07, 0.075, 0.09)));
  return g;
}
add('winWork', windowDots('work', 472));
add('winRest', windowDots('rest', 408));

// ---- the person -----------------------------------------------------------------------------------------------------
function head(closed) {                                       // origin = the head's centre, facing +z
  const g = new THREE.Group();
  g.add(ball([0, 0, 0], 19, M.white, 1, 0.97, 0.98));
  for (const sx of [-1, 1]) {
    if (!closed) { g.add(ball([sx * 7.2, -2, 16.9], 1, M.eye, 2.7, 3.6, 1.5)); g.add(ball([sx * 7.2 - 0.9, -0.5, 18.2], 0.9, M.glint)); }
    else g.add(at(new THREE.Mesh(new THREE.TorusGeometry(3.1, 0.85, 10, 24, Math.PI), M.eye), sx * 7.2, -3.4, 17.2));
  }
  { const a = Math.PI * 0.62, t = new THREE.Mesh(new THREE.TorusGeometry(2.8, 0.72, 10, 20, a), M.eye); t.rotation.z = -Math.PI / 2 - a / 2; t.position.set(0, -7.0, 17.3); g.add(t); }
  const cap = new THREE.Group(); cap.rotation.x = -0.32;
  cap.add(at(new THREE.Mesh(new THREE.SphereGeometry(20.3, 44, 20, 0, Math.PI * 2, 0, Math.PI * 0.5), M.red), 0, 3.5, 0));
  { const b = torus(19.7, 3.1, M.red); b.rotation.x = Math.PI / 2; b.position.y = 3.5; cap.add(b); }
  cap.add(ball([0, 25, 0], 5.4, M.white));
  g.add(cap);
  return g;
}
const mitten = (p, sx) => grp(ball(p, 5.4, M.red), ball([p[0] + sx * 3.6, p[1] + 2.4, p[2] + 2.4], 2.3, M.red));

// work pose: sits behind the desk, faces us
{
  const X = 400, Z = -46;
  const body = grp(ball([X, 72, Z], 1, M.white, 17, 27, 14));
  { const s = torus(10, 4.4, M.red); s.rotation.x = Math.PI / 2; s.scale.z = 0.85; s.position.set(X, 96.5, Z); body.add(s); }
  { const t = box(7, 15, 3.2, 1.5, M.red, X - 9, 85, Z + 11.6); t.rotation.z = 0.12; body.add(t); }
  body.add(ball([X, 78, Z + 13.8], 1.3, M.eye), ball([X, 70, Z + 14], 1.3, M.eye));
  add('w_body', body);
  const h = head(false); h.position.set(X, 98 + 16.5, Z); h.rotation.x = -0.12; add('w_head', grp(h)); geom.w_head = f(X, 98, Z);
  for (const [n, sx] of [['w_arm_a', -1], ['w_arm_b', 1]]) {
    const sh = [X + sx * 15, 90, Z + 2], hd = [X + sx * 9, 67.5, Z + 15];
    add(n, grp(limb(sh, hd, 4.8, M.white, 4.3), mitten(hd, -sx))); geom[n] = f(...sh);
  }
}
// rest pose: lies on the sofa, head to the left
{
  const hc = [356, 53, -25], h = head(true); h.position.set(...hc); h.rotation.set(-0.1, 0, 1.1); add('r_head', grp(h));
  geom.r_head = f(hc[0] + 17 * Math.sin(1.1), hc[1] - 17 * Math.cos(1.1), hc[2]);
  const body = grp(limb([374, 43, -26], [412, 41.5, -26], 11, M.white, 10.5));
  { const s = torus(9.5, 4, M.red); s.rotation.y = Math.PI / 2; s.position.set(372.5, 44.5, -26); body.add(s); }
  { const t = box(13, 6, 3, 1.4, M.red, 381, 47.5, -14.6); t.rotation.z = -0.1; body.add(t); }
  body.add(limb([414, 40, -31], [466, 38, -31], 5.8, M.grey, 5.2), ball([471, 41, -31], 1, M.white, 5.2, 7.4, 5.4));
  body.add(limb([378, 50, -19], [398, 51, -16.5], 4.6, M.white, 4.2), mitten([400, 51, -16], 1));
  add('r_body', body);
  add('r_leg', grp(limb([414, 40, -20], [440, 65, -20], 6, M.grey, 5.6), limb([440, 65, -20], [462, 41, -20], 5.6, M.grey, 5.2), ball([467, 39, -20], 1, M.white, 7.4, 5.2, 5.4)));
  geom.r_leg = f(414, 40, -20);
}

// ---- work scene things ----------------------------------------------------------------------------------------------
{
  const desk = new THREE.Group();
  desk.add(box(250, 4, 68, 1.2, M.deskTop, 382, 58, 0));
  desk.add(box(250, 0.8, 0.8, 0.2, M.alu, 382, 59.7, 34));
  const pt = tex(1904, 440, (x, w, h) => { x.fillStyle = '#3a3a40'; x.fillRect(0, 0, w, h); x.fillStyle = '#0a0a0c'; for (let i = 0; i < 119; i++) for (let j = 0; j < 27; j++) { x.beginPath(); x.arc(i * 16 + 8, j * 16 + 12, 3.4, 0, 7); x.fill(); } });
  const panel = box(238, 55, 3, 1, new THREE.MeshStandardMaterial({ map: pt, roughness: 0.45, metalness: 0.7 }), 382, 27.5, 28);
  { const uv = panel.geometry.attributes.uv, pos = panel.geometry.attributes.position; for (let i = 0; i < uv.count; i++) uv.setXY(i, (pos.getX(i) + 119) / 238, (pos.getY(i) + 27.5) / 55); }
  desk.add(panel);
  desk.add(box(96, 1.5, 1, 0.45, M.glyph, 330, 46, 29.8), box(22, 1.5, 1, 0.45, M.glyph, 396, 46, 29.8), ball([414, 46, 29.6], 1.3, M.redGlow));
  // keyboard at the person's side of the desk, tipped towards us
  const kb = new THREE.Group(); kb.position.set(400, 60.1, -15); kb.rotation.x = 0.35;
  kb.add(box(60, 1.6, 18.6, 0.7, M.darkAlu, 0, 0.8, -9.2));
  for (let r = 0; r < 4; r++) for (let c = 0; c < 13; c++) kb.add(box(3.6, 1.2, 3.3, 0.45, M.gloss, (c - 6) * 4.4, 2.1, -2.7 - r * 4.3));
  desk.add(kb);
  // bar lamp
  desk.add(at(lathe([[0, 0], [6.2, 0], [6.2, 0.9], [1.3, 2.2], [0, 2.2]], M.alu), 340, 60, -22), limb([340, 60, -22], [340, 121, -22], 0.95, M.alu), ball([340, 121, -22], 2.1, M.red));
  desk.add(box(40, 3.4, 5.6, 1.5, M.white, 352, 121, -22), box(33, 0.9, 0.6, 0.25, M.coolGlow, 353, 120.2, -19.1));
  add('desk', desk);
  add('chair', grp(box(50, 60, 6, 2.9, M.chair, 400, 76, -60)));
  // the chair's back: a rounded shield
  { const s = new THREE.Shape(), w = 50, h = 60, r = 16; s.absarc(-w / 2 + r, -h / 2 + r, r, Math.PI, Math.PI * 1.5); s.absarc(w / 2 - r, -h / 2 + r, r, Math.PI * 1.5, Math.PI * 2); s.absarc(w / 2 - r, h / 2 - r, r, 0, Math.PI / 2); s.absarc(-w / 2 + r, h / 2 - r, r, Math.PI / 2, Math.PI);
    const m = new THREE.Mesh(new THREE.ExtrudeGeometry(s, { depth: 3, bevelEnabled: true, bevelThickness: 2, bevelSize: 2, bevelSegments: 6, curveSegments: 16 }), M.chair); m.position.set(400, 76, -62);
    scene.remove(T.chair); add('chair', grp(m)); }

  const mon = new THREE.Group();
  mon.add(box(64, 44, 3.5, 1.7, M.white, 298, 93, -40), box(58, 38, 0.6, 0.29, M.visor, 298, 93, -38.1), limb([298, 30, -43], [298, 84, -43], 1.6, M.alu));
  add('monitor', mon);
  { const a = f(269, 112, -37.8), b = f(327, 74, -37.8); geom.screen = [a[0], a[1], b[0], b[1]]; }

  const mug = new THREE.Group(); mug.position.set(352, 60, 6);
  mug.add(lathe([[0, 0], [5.0, 0], [5.6, 0.6], [5.8, 10.5], [5.3, 10.9], [4.9, 10.4], [4.9, 1.4], [0, 1.4]], M.gloss));
  mug.add(at(new THREE.Mesh(new THREE.CircleGeometry(4.9, 32).rotateX(-Math.PI / 2), M.coffee), 0, 9.2, 0));
  { const h = torus(3.1, 1.05, M.gloss, Math.PI * 1.1); h.rotation.z = -Math.PI * 0.55; h.position.set(5.6, 5.4, 0); mug.add(h); }
  mug.add(ball([-1.5, 5.6, 5.6], 1.1, M.lime, 1, 1, 0.5));
  add('mug', grp(mug)); geom.mug = f(352, 60, 6);

  const t = 8 / (3 * C);
  add('sheet', grp(box(44, t, 20, 0.9, M.card, 474, 60 + t / 2, 2)));
  geom.rise = 8;
}

// ---- rest scene things ----------------------------------------------------------------------------------------------
{
  const sofa = new THREE.Group();
  sofa.add(box(196, 20, 58, 5, M.sofa, 418, 10, -33), box(88, 13, 54, 5.5, M.sofa, 376, 26.5, -31), box(88, 13, 54, 5.5, M.sofa, 466, 26.5, -31));
  sofa.add(box(180, 50, 14, 6.5, M.sofa, 421, 57, -56), box(18, 50, 60, 7, M.sofa, 327, 25, -33), box(18, 50, 60, 7, M.sofa, 513, 25, -33));
  { const p = box(27, 23, 9, 4.4, M.pillow, 343, 47, -31); p.rotation.z = 0.35; sofa.add(p); }
  for (const x of [330, 506]) sofa.add(limb([x, 0, -8], [x, 2, -8], 1.4, M.alu));
  add('sofa', sofa);
  const table = grp(box(74, 2.4, 40, 1, M.deskTop, 276, 44, -16));
  for (const x of [244, 308]) for (const z of [-32, 0]) table.add(limb([x, 0, z], [x, 43, z], 1, M.alu));
  add('table', table);
  add('flamp', grp(at(lathe([[0, 0], [9, 0], [9, 0.9], [1.3, 2.4], [0, 2.4]], M.alu), 262, 0, -42), limb([262, 0, -42], [262, 142, -42], 0.9, M.alu), ball([262, 152, -42], 10.5, M.amber), at(lathe([[0, 9.6], [4.2, 9.6], [3.2, 11.2], [0, 11.4]], M.alu), 262, 152, -42)));

  const tv = new THREE.Group();
  tv.add(box(44, 36, 24, 6, M.white, 264, 64.7, -16), box(31, 25, 1, 0.49, M.visor, 261, 64.7, -3.9));
  tv.add(ball([281.5, 70, -3.6], 1.7, M.alu), ball([281.5, 62.5, -3.6], 1.7, M.red));
  for (const [x, z] of [[248, -8], [280, -8], [248, -24], [280, -24]]) tv.add(ball([x, 46.4, z], 1.6, M.eye));
  tv.add(limb([264, 82, -16], [253, 101, -16], 0.55, M.alu), ball([253, 101, -16], 1.5, M.white), limb([264, 82, -16], [276, 98, -16], 0.55, M.alu), ball([276, 98, -16], 1.5, M.white));
  add('tv', tv);
  { const a = f(245.5, 77.2, -3.3), b = f(276.5, 52.2, -3.3); geom.tv_screen = [a[0], a[1], b[0], b[1]]; }

  const bowl = new THREE.Group(); bowl.position.set(300, 45.2, -6);
  { const b = lathe([[0, 0], [5, 0], [5.6, 0.8], [9.8, 7], [10.2, 7.8], [9.4, 7.8], [5, 1.8], [0, 1.8]], M.gloss); b.material = M.gloss.clone(); b.material.side = THREE.DoubleSide; bowl.add(b); }
  { const r = rnd(5); for (let i = 0; i < 17; i++) { const a = i * 2.4, d = i < 11 ? 5.6 * Math.sqrt((i + 0.5) / 11) : 2.6 * Math.sqrt((i - 10.5) / 6); bowl.add(ball([Math.cos(a) * d, (i < 11 ? 7 : 9.6) + r() * 0.8, Math.sin(a) * d], 2.2 + r() * 0.7, i % 4 === 1 ? M.gloss : M.yellow)); } }
  add('bowl', grp(bowl)); geom.bowl = f(300, 45.2, -6);

  const cat = new THREE.Group(), cx = 476, cz = -56;
  cat.add(ball([cx, 92, cz], 1, M.gloss, 9, 11.5, 8.5), ball([cx, 107, cz + 2], 7.8, M.gloss, 1.08, 0.95, 1));
  for (const sx of [-1, 1]) {
    const e = new THREE.Mesh(new THREE.ConeGeometry(3.3, 6, 20), M.gloss); e.position.set(cx + sx * 4.7, 114.6, cz + 2); e.rotation.z = -sx * 0.28; cat.add(e);
    cat.add(ball([cx + sx * 3.2, 107.6, cz + 9.0], 1, M.lime, 1.35, 1.8, 0.8), ball([cx + sx * 3.9, 83.8, cz + 7.4], 2.9, M.gloss));
  }
  cat.add(ball([cx, 104.9, cz + 9.6], 0.8, M.magenta));
  { const c = torus(6.1, 1.1, M.lime); c.rotation.x = Math.PI / 2; c.position.set(cx, 100.6, cz + 1); cat.add(c); }
  add('cat_body', cat);
  const pts = [[484, 86, cz], [490, 85, cz + 1], [495, 90, cz + 1], [495.5, 98, cz + 1], [491.5, 104, cz + 1]].map((p) => V(...p));
  const tail = grp(new THREE.Mesh(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts), 40, 2.1, 16), M.gloss), ball(pts[0].toArray(), 2.1, M.gloss), ball(pts[4].toArray(), 2.1, M.gloss));
  add('cat_tail', tail); geom.cat_tail = f(484, 86, cz);
}

// ---- loose acid things (studio light, centre of the frame) ------------------------------------------------------------
const O = [260, 70, 0];
const loose = (name, g, rz = 0, face = true) => { const o = new THREE.Group(); o.add(g); o.position.set(...O); o.rotation.set(face ? -TILT : 0, 0, rz); return add(name, o); };
{
  const steam = new THREE.Group(), cv = new THREE.CatmullRomCurve3([[0, -7, 0], [2.6, -3, 0], [-2.2, 1, 0], [1.6, 5, 0], [-0.2, 8, 0]].map((p) => V(...p)));
  for (let i = 0; i <= 22; i++) { const t = i / 22, p = cv.getPoint(t); steam.add(ball(p.toArray(), 2.5 - 1.5 * t + 0.35 * Math.sin(i * 1.9), M.cyan)); }
  loose('steam', steam);
  const s = new THREE.Shape(); s.moveTo(0, -5.5); s.bezierCurveTo(-9, 0.5, -7.5, 7, -3.4, 7); s.bezierCurveTo(-1.2, 7, 0, 5.6, 0, 4.2); s.bezierCurveTo(0, 5.6, 1.2, 7, 3.4, 7); s.bezierCurveTo(7.5, 7, 9, 0.5, 0, -5.5);
  const hg = new THREE.ExtrudeGeometry(s, { depth: 1.4, bevelEnabled: true, bevelThickness: 2.2, bevelSize: 1.5, bevelSegments: 10, curveSegments: 24 }); hg.translate(0, -0.7, -0.7);
  const hm = new THREE.Mesh(hg, M.magenta); hm.scale.setScalar(0.78); loose('heart', hm, -0.14);
  loose('corn', grp(...[[0, 0, 0, 2.4], [2.3, 1, 0.5, 1.9], [-2.1, 1.2, 0.3, 1.8], [0.3, 2.6, 0.2, 1.9], [-0.6, -1.9, 0.8, 1.6], [1.9, -1.5, 0.3, 1.5]].map(([x, y, z, r]) => ball([x, y, z], r, M.yellow))), 0.2);
  const prof = []; for (let i = 0; i <= 28; i++) { const t = i / 28; prof.push([4.7 * 2 * Math.sqrt(t) * (1 - t) + 0.001, 16 * t - 6]); }
  loose('feather', lathe(prof, M.lime), -0.95);
  const z = grp(box(8, 2.4, 2.4, 1.1, M.violet, 0, 4, 0), box(8, 2.4, 2.4, 1.1, M.violet, 0, -4, 0)); { const d = box(11, 2.4, 2.4, 1.1, M.violet, 0, 0, 0); d.rotation.z = Math.atan2(8, 5.6); z.add(d); } z.scale.setScalar(1.15);
  loose('zzz', z, 0.1);
  loose('pip_on', ball([0, 0, 0], 1, acid(LIME, 0.6), 4.5, 4.5, 2.8));
}

// ---- the eight shelf things: small glossy acid toys (base at y = 0) ---------------------------------------------------
{
  const DS = { duck: 0.86, trophy: 0.9, robot: 0.88, rocket: 0.92, cactus: 0.95 };
  const day = (name, g) => { const o = new THREE.Group(); o.add(g); o.scale.setScalar(DS[name] || 1); o.position.set(260, 60, 0); add('day_' + name, o); };
  { const g = grp(lathe([[0, 0], [5.4, 0], [6, 0.6], [7.6, 9], [7.2, 9.6], [0, 9]], M.gloss));
    for (const [a, l] of [[-0.95, 8], [-0.45, 10], [0, 11.5], [0.45, 10], [0.95, 8]]) { const b = ball([Math.sin(a) * (l * 0.55 + 1), 9 + Math.cos(a) * l * 0.55, 0], 1, M.lime, 2.9, l * 0.62, 2); b.rotation.z = -a; g.add(b); }
    g.add(ball([2.5, 11, 3.4], 1, M.lime, 2.4, 5, 1.8), ball([-2.5, 10.5, 3.4], 1, M.lime, 2.4, 4.6, 1.8)); day('plant', g); }
  { const g = grp(ball([-1, 7, 0], 1, M.yellow, 9.4, 7, 7.6), ball([4.6, 15.6, 0], 5.6, M.yellow), ball([-9.4, 10.4, 0], 2.6, M.yellow), ball([-2.5, 8, 6.2], 1, M.yellow, 5, 3.2, 2));
    const bk = new THREE.Mesh(new THREE.ConeGeometry(2.3, 4.6, 20), M.orange); bk.rotation.z = -Math.PI / 2; bk.scale.z = 1.25; bk.position.set(10.8, 14.8, 0); g.add(bk);
    g.add(ball([6.8, 17.2, 4.4], 1.15, M.eye)); day('duck', g); }
  { const pic = tex(128, 160, (x, w, h) => { const gr = x.createLinearGradient(0, 0, 0, h); gr.addColorStop(0, '#00e5ff'); gr.addColorStop(0.75, '#ff1fd0'); x.fillStyle = gr; x.fillRect(0, 0, w, h); x.fillStyle = '#ffe600'; x.beginPath(); x.arc(84, 56, 26, 0, 7); x.fill(); x.fillStyle = '#16161a'; x.beginPath(); x.moveTo(0, h); x.lineTo(0, 118); x.lineTo(46, 84); x.lineTo(84, 124); x.lineTo(108, 104); x.lineTo(w, 126); x.lineTo(w, h); x.fill(); });
    const g = grp(box(19, 24, 3, 1.4, M.gloss, 0, 12, 0), at(new THREE.Mesh(new THREE.PlaneGeometry(14, 19), new THREE.MeshBasicMaterial({ map: pic })), 0, 12, 1.56));
    const o = new THREE.Group(); o.add(g); o.rotation.x = -0.2; o.position.z = 2; day('frame', grp(o)); }
  { const g = grp(lathe([[0, 0], [4.8, 0], [5.4, 0.6], [6.6, 7.4], [6.2, 8], [0, 7.6]], M.magenta), limb([0, 8, 0], [0, 20, 0], 4.1, M.lime, 3.7));
    g.add(limb([-3.6, 12.5, 0], [-7.4, 12.8, 0], 2, M.lime), limb([-7.4, 12.8, 0], [-7.6, 17, 0], 2, M.lime), limb([3.6, 14.5, 0], [7.2, 14.8, 0], 1.9, M.lime), limb([7.2, 14.8, 0], [7.4, 19.4, 0], 1.9, M.lime), ball([0.6, 24, 1], 2, M.yellow));
    day('cactus', g); }
  { const g = grp(box(11, 3, 9, 1.2, M.eye, 0, 1.5, 0), lathe([[0, 3], [3.4, 3], [1.5, 5], [1.3, 10], [2.2, 11.4], [5.6, 14], [7.6, 18.5], [8, 24], [7.3, 24.2], [6.8, 19], [4.8, 15.6], [0, 13.4]], M.yellow));
    for (const sx of [-1, 1]) { const h = torus(3.4, 0.95, M.yellow, Math.PI); h.rotation.z = -sx * Math.PI / 2; h.position.set(sx * 7.3, 19.4, 0); g.add(h); }
    day('trophy', g); }
  { const g = grp(lathe([[0, 0], [5.8, 0], [5.8, 1], [1.4, 2.2], [1.1, 4.6], [0, 4.6]], M.gloss)), sp = new THREE.Group(); sp.position.set(0, 14.4, 0); sp.rotation.z = -0.38;
    sp.add(ball([0, 0, 0], 8.4, M.cyan));
    for (const [th, ph, sx, sy] of [[0.3, 0.5, 4.2, 3.2], [-0.5, -0.2, 3.4, 4.6], [1.3, -0.5, 3, 2.6], [-1.2, 0.6, 2.6, 2.2], [0.6, -0.9, 2.2, 1.8]]) {
      const b = ball([0, 0, 0], 1, M.lime, sx, sy, 0.9), q = new THREE.Group(); b.position.z = 7.9; q.add(b); q.rotation.set(-ph, th, 0); sp.add(q); }
    { const r = torus(10, 0.7, M.alu, Math.PI * 1.1); r.rotation.z = -Math.PI * 0.55 - Math.PI / 2; sp.add(r); }
    g.add(sp); day('globe', g); }
  { const g = grp(box(13, 10.5, 9, 2.6, M.magenta, 0, 9.2, 0), box(15.5, 10, 10.5, 3.2, M.magenta, 0, 19.6, 0), box(11.4, 4.4, 1.2, 0.59, M.visor, 0, 19.9, 5.1));
    g.add(ball([-2.9, 19.9, 5.7], 1.25, basic(0.3, 1.6, 1.8)), ball([2.9, 19.9, 5.7], 1.25, basic(0.3, 1.6, 1.8)), limb([0, 24, 0], [0, 26.6, 0], 0.5, M.alu), ball([0, 27.4, 0], 1.5, M.yellow));
    g.add(box(4.4, 4.4, 5.6, 1.4, M.eye, -3.4, 2.2, 0), box(4.4, 4.4, 5.6, 1.4, M.eye, 3.4, 2.2, 0), ball([-8.4, 9.6, 0], 2.3, M.gloss), ball([8.4, 9.6, 0], 2.3, M.gloss), ball([0, 9.4, 4.5], 1.5, M.lime, 1, 1, 0.5));
    day('robot', g); }
  { const g = grp(lathe([[0, 3.4], [3.2, 3.4], [4.9, 7], [5.2, 12], [4.6, 17.4], [0, 17.6]], M.gloss), lathe([[4.62, 17.2], [3.4, 21.6], [1.5, 24.8], [0, 25.6]], M.cyan), ball([0, 12.6, 4.7], 2.1, M.eye, 1, 1, 0.5), torus(2.3, 0.6, M.cyan));
    g.children[3].position.set(0, 12.6, 4.9);
    for (let i = 0; i < 3; i++) { const q = new THREE.Group(), s = new THREE.Shape(); s.moveTo(4, 9.5); s.lineTo(9.6, 0); s.lineTo(7.2, 0); s.lineTo(4, 3.6); const m = new THREE.Mesh(new THREE.ExtrudeGeometry(s, { depth: 0.9, bevelEnabled: true, bevelThickness: 0.5, bevelSize: 0.5, bevelSegments: 4 }), M.magenta); m.position.z = -0.45; q.add(m); q.rotation.y = i * Math.PI * 2 / 3 + 0.25; g.add(q); }
    g.add(ball([0, 2.6, 0], 1, M.yellow, 2.4, 2.6, 2.4)); day('rocket', g); }
}

// ---- rendering ------------------------------------------------------------------------------------------------------
const names = Object.keys(T);
const show = (list) => names.forEach((n) => { T[n].visible = list.includes(n); });
async function part(name, rigName, { catchers = [], n = SAMPLES } = {}) {
  if (ONLY && !ONLY.includes(name)) return;
  show([name, ...catchers]);
  const undo = [];
  for (const cn of catchers) T[cn].traverse((o) => { if (o.isMesh) { undo.push([o, o.material, o.castShadow]); o.material = shadowMat; o.castShadow = false; o.receiveShadow = true; } });
  const key = useRig(rigName);
  scene.background = null; renderer.setClearColor(0x000000, 0);
  const c = accumulate(st, { key, lightR: 30, alpha: true, samples: n });
  for (const [o, m, cs] of undo) { o.material = m; o.castShadow = cs; }
  await save('raw/' + name + '.png', c);
  log('part', name);
}
async function backdrop(name, rigName, list) {
  if (ONLY && !ONLY.includes(name)) return;
  show(list); const key = useRig(rigName);
  scene.background = BG; renderer.setClearColor(0x0b0b0c, 1);
  const c = accumulate(st, { key, lightR: 30, alpha: false });
  bloom(c, { threshold: 0.8, radius: 14, strength: 0.55 }); vignette(c, 0.34); grain(c, 1.5);
  await save('export/' + name + '.png', c);
  log('backdrop', name);
}

(async () => {
  await fetch('/save?name=' + encodeURIComponent('raw/geom.json'), { method: 'POST', body: JSON.stringify(geom) });
  await backdrop('bg_work', 'work', ['wall', 'floor', 'shelf', 'winWork', 'chair', 'desk']);
  await backdrop('bg_rest', 'rest', ['wall', 'floor', 'shelf', 'winRest', 'sofa', 'table', 'flamp']);
  await part('desk', 'work');
  await part('monitor', 'work', { catchers: ['wall'] });
  await part('w_body', 'work', { catchers: ['chair'] });
  for (const n of ['w_head', 'w_arm_a', 'w_arm_b', 'mug', 'sheet']) await part(n, 'work');
  await part('r_body', 'rest', { catchers: ['sofa'] });
  await part('r_head', 'rest'); await part('r_leg', 'rest');
  await part('cat_body', 'rest', { catchers: ['sofa'] });
  await part('cat_tail', 'rest');
  await part('tv', 'rest', { catchers: ['table'] });
  await part('bowl', 'rest');
  for (const n of ['steam', 'heart', 'corn', 'feather', 'zzz', 'pip_on']) await part(n, 'studio');
  for (const n of ['plant', 'duck', 'frame', 'cactus', 'trophy', 'globe', 'robot', 'rocket']) await part('day_' + n, 'studio');
  log('export done');
  await done();
})();
