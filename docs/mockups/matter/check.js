// Self-check: turn the "phone" through a script of poses and dump frames for a contact sheet.
var E = require('./engine.js');
var fs = require('fs');
function gravityAt(t) {
  // 0-1s upright; 1-1.4 swing to the right side (90 deg); hold; 4-4.4 upside down; hold; 7-7.4 to 45 deg left.
  var a;
  if (t < 1) a = 0; else if (t < 1.4) a = (t - 1) / 0.4 * 90; else if (t < 4) a = 90;
  else if (t < 4.4) a = 90 + (t - 4) / 0.4 * 90; else if (t < 7) a = 180;
  else if (t < 7.4) a = 180 + (t - 7) / 0.4 * 135; else a = 315;
  var rad = a * Math.PI / 180;
  return [Math.sin(rad), Math.cos(rad)];
}
var times = [0.9, 1.2, 1.45, 1.7, 2.0, 2.6, 3.9, 4.25, 4.6, 5.2, 6.9, 7.3, 7.7, 9.5];
var out = { frames: [] };
['clean', 'dense', 'line'].forEach(function (name) {
  var st = E.STYLES[name];
  var cols = Math.round(220 / st.pitch), rows = cols;
  var water = E.makeWater(cols, rows), sand = E.makeSand(cols, rows);
  var dt = 1 / 30, t = 0, next = 0, counts = [];
  while (next < times.length) {
    var g = gravityAt(t);
    E.stepWater(water, g[0], g[1], dt);
    var steps = Math.round(2 * 10 / st.pitch);
    for (var k = 0; k < steps; k++) E.stepSand(sand, g[0] * 9.8, g[1] * 9.8);
    t += dt;
    if (t >= times[next]) {
      var w = [], s = [];
      E.drawWater(water, st, w); E.drawSand(sand, st, s);
      counts.push(w.length / 4);
      out.frames.push({ style: name, t: times[next], pitch: st.pitch, water: w, sand: s, wc: st.water, sc: st.sand });
      next++;
    }
  }
  console.log(name, 'water cells per frame', Math.min.apply(null, counts), '..', Math.max.apply(null, counts), 'grains', sand.grains.length);
});
fs.writeFileSync(__dirname + '/frames.json', JSON.stringify(out));
