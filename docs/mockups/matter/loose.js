// Water must stay one body: count lit groups smaller than 4 cells over a long random tilt run.
var E = require('./engine.js');
['clean', 'dense'].forEach(function (name) {
  var st = E.STYLES[name], cols = Math.round(220 / st.pitch), rows = cols, w = E.makeWater(cols, rows);
  var bad = 0, frames = 0, a = 0, target = 0;
  for (var f = 0; f < 3000; f++) {
    if (f % 45 === 0) target = (Math.random() * 2 - 1) * Math.PI;
    a += (target - a) * 0.25;
    E.stepWater(w, Math.sin(a), Math.cos(a), 1 / 30);
    var out = []; E.drawWater(w, st, out);
    var lit = new Uint8Array(cols * rows); for (var i = 0; i < out.length; i += 4) lit[out[i + 1] * cols + out[i]] = 1;
    var seen = new Uint8Array(cols * rows), small = 0;
    for (var s = 0; s < lit.length; s++) if (lit[s] && !seen[s]) {
      var stack = [s], n = 0; seen[s] = 1;
      while (stack.length) { var p = stack.pop(); n++; var x = p % cols, y = (p / cols) | 0;
        [[1,0],[-1,0],[0,1],[0,-1]].forEach(function (d) { var X = x + d[0], Y = y + d[1]; if (X >= 0 && X < cols && Y >= 0 && Y < rows) { var q = Y * cols + X; if (lit[q] && !seen[q]) { seen[q] = 1; stack.push(q); } } }); }
      if (n < 4) small++;
    }
    frames++; if (small) bad++;
  }
  console.log(name, 'frames with a loose group of 1-3 cells:', bad, 'of', frames);
});
