// Sprite export for the aquarium (see ../aquarium-contract.md). One page run renders the backdrop (day and night) and
// every part alone on a transparent background, and posts the raw full-frame PNGs into raw_<style>/ together with
// geom.json (the points the game needs, in frame pixels). tools/export.py crops them and writes export_<style>/.
import { THREE, accumulate, save, done, log, toFrame, W, H } from './common.js';

// o: style, key, lightR, aperture, world, parts [{name, obj, pts: {k: [x, y, z] local to obj}, samples}],
//    canvases {name: canvas}, bgPost(c), night(on), nightPost(c)
export async function exportAll(st, o) {
  const { scene, renderer } = st, raw = 'raw/', out = 'export/';
  const objs = [...new Set(o.parts.map((p) => p.obj))];
  const bg0 = scene.background;
  const shot = (alpha, samples) => { scene.background = alpha ? null : bg0; renderer.setClearColor(0x000000, alpha ? 0 : 1); return accumulate(st, { key: o.key, lightR: o.lightR, aperture: alpha ? 0 : o.aperture, alpha, samples }); };
  const hide = () => { o.world.visible = false; objs.forEach((p) => { p.visible = false; }); };
  // 1. the backdrop, lamp on and lamp off
  hide(); o.world.visible = true;
  { const c = shot(false, 64); o.bgPost(c); await save(out + 'bg.png', c); }
  o.night(true); { const c = shot(false, 64); o.nightPost(c); await save(out + 'night.png', c); } o.night(false);
  // 2. the parts
  if (o.partsMode) o.partsMode(true);
  const geom = {};
  for (const p of o.parts) {
    hide(); p.obj.visible = true;
    let a = p.obj; const chain = []; while (a.parent && a.parent !== scene) { chain.push(a.parent); a = a.parent; }
    const sibs = []; for (const q of [p.obj, ...chain]) if (q.parent && q.parent !== scene) q.parent.children.forEach((s) => { if (s !== q && !chain.includes(s)) { sibs.push([s, s.visible]); s.visible = false; } });
    chain.forEach((q) => { q.visible = true; });
    await save(raw + p.name + '.png', shot(true, p.samples || 32));
    sibs.forEach(([s, v]) => { s.visible = v; });
    p.obj.updateWorldMatrix(true, false);
    geom[p.name] = {};
    for (const [k, v] of Object.entries(p.pts || {})) geom[p.name][k] = toFrame(st, p.obj.localToWorld(new THREE.Vector3(...v))).map((t) => +(t * 3).toFixed(2));
  }
  // 3. drawn sprites
  for (const [n, c] of Object.entries(o.canvases)) await save(raw + n + '.png', c);
  await fetch('/save?name=' + encodeURIComponent(raw + 'geom.json'), { method: 'POST', body: JSON.stringify(geom) });
  log('export done', Object.keys(geom).length, 'parts');
  await done();
}
