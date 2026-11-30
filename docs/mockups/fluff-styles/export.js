// Sprite export for the game (see ../fluff-contract.md). One page run renders every part of a style on a transparent
// background and posts the raw full-frame PNGs into raw_<style>/; tools/export.py crops them and writes export_<style>/.
// Run through: python tools/export.py a   (or b)
import { THREE, accumulate, save, done, log, toFrame, shadows, TILT, W, H } from './common.js';
import { heap, wheel, tuftTexture, ROBOT_X, ROBOT_S, WHEEL_X, WHEEL_Z, WHEEL_R, TANK, NOZZLE } from './fluffkit.js';

// o: style, key, lightR, aperture, world (static scene), live (fluff of the still), bot, M (robot materials),
//    heapMat [light, mid, shade], tufts (sprite materials), seedMat, tint, tuftOpts, postBg(canvas), hud(canvas)
export async function exportParts(st, o) {
  const { scene, renderer } = st, raw = `raw_${o.style}/`;
  const HX = 130, PY = 90;
  const mk = (kind, seed) => heap({ mat: o.heapMat, mats: o.tufts, seedMat: o.seedMat, tint: o.tint, kind, seed });
  const hA = mk('a', 1); hA.position.set(HX, 0, 0);
  const hB = mk('b', 2); hB.position.set(HX, 0, 0);
  const puff = mk('ball', 3); puff.position.set(HX, PY, 0);
  const wh = shadows(wheel(o.M)); wh.scale.setScalar(ROBOT_S); wh.rotation.x = -TILT; wh.position.set(HX, PY, 0);   // facing the camera: a true circle, so the code can spin it
  const tops = [o.world, o.live, o.bot, hA, hB, puff, wh];
  scene.add(hA, hB, puff, wh);
  const show = (...list) => tops.forEach((t) => { t.visible = list.includes(t); });
  const bot = o.bot, kids = bot.children.slice(), U = bot.userData;
  const botOnly = (pred) => kids.forEach((k) => { k.visible = pred(k); });
  const bg0 = scene.background;
  const shot = (alpha = true) => {
    scene.background = alpha ? null : bg0; renderer.setClearColor(0x000000, alpha ? 0 : 1);
    return accumulate(st, { key: o.key, lightR: o.lightR, aperture: alpha ? 0 : o.aperture, alpha });
  };
  U.fill.scale.y = 1;
  // 1. the backdrop: nothing that moves
  show(o.world); { const c = shot(false); o.postBg(c); await save('export_' + o.style + '/bg.png', c); }
  // 2. robot parts
  show(bot); botOnly((k) => k !== U.fill && !U.wheels.includes(k)); await save(raw + 'body.png', shot());
  botOnly((k) => k === U.fill); await save(raw + 'fill.png', shot());
  botOnly((k) => k === U.fill || k === U.dome); await save(raw + 'fillglass.png', shot());
  botOnly(() => true);
  show(wh); await save(raw + 'wheel.png', shot());
  // 3. fluff
  show(hA); await save(raw + 'heap_a.png', shot());
  show(hB); await save(raw + 'heap_b.png', shot());
  show(puff); await save(raw + 'puff.png', shot());
  for (const [i, n] of ['tuft_a', 'tuft_b', 'tuft_c'].entries()) await save(raw + n + '.png', tuftTexture(i + 1, o.tuftOpts).image);
  // 4. the label of the still, for mock.png only
  { const c = document.createElement('canvas'); c.width = W; c.height = H; o.hud(c); await save(raw + 'hud.png', c); }
  // 5. where things are, in frame pixels
  const f = (x, y, z) => toFrame(st, new THREE.Vector3(x, y, z)).map((v) => +(v * 3).toFixed(2));
  const S = ROBOT_S, geom = {
    wheelBack: f(ROBOT_X + WHEEL_X[0] * S, WHEEL_R * S, WHEEL_Z * S), wheelFront: f(ROBOT_X + WHEEL_X[1] * S, WHEEL_R * S, WHEEL_Z * S),
    feet: f(ROBOT_X + (WHEEL_X[0] + WHEEL_X[1]) / 2 * S, 0, WHEEL_Z * S), nozzle: f(ROBOT_X + NOZZLE[0] * S, NOZZLE[1] * S, 0),
    tank: f(ROBOT_X + TANK[0] * S, TANK[1] * S, 0), heapBase: f(HX, 0, 0), centre: f(HX, PY, 0),
  };
  await fetch('/save?name=' + encodeURIComponent(raw + 'geom.json'), { method: 'POST', body: JSON.stringify(geom) });
  log('export done', JSON.stringify(geom));
  await done();
}
