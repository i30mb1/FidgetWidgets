// node build.js <outDir> — writes board.dc.html (for the atlas) and preview.html (to look at it locally).
const fs = require('fs');
const path = require('path');
const E = require('./engine.js');
const out = process.argv[2];
const engine = fs.readFileSync(path.join(__dirname, 'engine.js'), 'utf8').replace(/^if \(typeof module.*$/m, '');

const lists = [E.drawDots, E.drawHell, E.drawRetro];
// How many paths each variant really needs, with room to spare.
const need = lists.map((draw) => {
  let max = 0;
  const g = E.makeGame(11);
  for (let i = 0; i < 3000; i++) {
    E.step(g, 0.033);
    max = Math.max(max, draw(g).length);
  }
  return max;
});
console.log('paths needed', need.join(' '));
const count = Math.max(...need) + 16;

const info = [
  ['a', 'А · Точки', 'Наш стиль: коридор из точек, чёрное и белое, красные только черепа. Ближе всего к остальным виджетам.'],
  ['b', 'Б · Преисподняя', 'Красные стены, лампы и одноглазые черти. Самый «думовский» и самый заметный на рабочем столе.'],
  ['c', 'В · Ретро-пиксель', 'Кирпич, пиксельные слизни и нижняя панель, как в играх 90-х. Самый игрушечный.'],
];
const options = info.map(([key, title, text]) => {
  let paths = '';
  for (let i = 0; i < count; i++) paths += `<path d="{{ ${key}.d${i} }}" fill="{{ ${key}.f${i} }}" fill-rule="evenodd"></path>`;
  const K = key.toUpperCase();
  return `<div class="opt">
<button class="x x44 xbtn" style="padding: 0; cursor: crosshair" aria-label="${title}: выстрелить" onMouseMove="{{ tilt${K} }}" onClick="{{ fire${K} }}"><svg width="544" height="544" viewBox="0 0 544 544" aria-hidden="true">${paths}</svg></button>
<p class="tag"><b>${title}</b>${text}</p>
</div>`;
}).join('\n');

const board = `<!doctype html>
<html lang="ru">
<head>
<meta charset="utf-8">
<title>06 Подвал</title>
<script src="./support.js"></script>
<link rel="stylesheet" href="./v2.css">
</head>
<body>
<x-dc>
<helmet>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Geologica:wght@300;400;500;600&family=Unbounded:wght@300;400;500;700&display=swap">
<style>body{margin:0}</style>
</helmet>
<div class="ab2" style="width: 1840px; height: 920px">
<div>
<h1>06 · Подвал</h1>
<p class="sub">Стрелялка 4×4 в духе игр 90-х. Наклон телефона уводит вбок (здесь это мышь влево-вправо), тап стреляет (клик). Пропустили монстра в лоб — минус жизнь. Пока мышь не трогают, играет сам.</p>
</div>
<div class="opts">
${options}
</div>
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{"$preview":{"width":1840,"height":920}}'>
${engine.replace('SLOTS = 48', 'SLOTS = ' + Math.ceil(count / 2))}
class Component extends DCLogic {
boot() {
if (this.started) return;
this.started = true;
var self = this;
this.g = [makeGame(11), makeGame(23), makeGame(41)];
this.timer = setInterval(function () {
for (var i = 0; i < 3; i++) step(self.g[i], 0.04);
self.setState({ tick: self.g[0].t });
}, 40);
}
componentWillUnmount() { if (this.timer) clearInterval(this.timer); }
lean(i, e) {
var box = e.currentTarget.getBoundingClientRect();
this.g[i].tilt = Math.max(-0.75, Math.min(0.75, ((e.clientX - box.left) / box.width - 0.5) * 1.8));
this.g[i].idle = 0;
}
fire(i) { this.g[i].idle = 0; shoot(this.g[i]); }
renderVals() {
this.boot();
var self = this;
return {
a: slots(drawDots(this.g[0])), b: slots(drawHell(this.g[1])), c: slots(drawRetro(this.g[2])),
tiltA: function (e) { self.lean(0, e); }, tiltB: function (e) { self.lean(1, e); }, tiltC: function (e) { self.lean(2, e); },
fireA: function () { self.fire(0); }, fireB: function () { self.fire(1); }, fireC: function () { self.fire(2); }
};
}
}
</script>
</body>
</html>
`;
fs.writeFileSync(path.join(out, 'board.dc.html'), board);

// The preview shows one frame of each variant: a normal moment on top, a shot below.
const frame = (draw, seed, steps, fire) => {
  const g = E.makeGame(seed);
  for (let i = 0; i < steps; i++) E.step(g, 0.033);
  if (fire) E.shoot(g);
  return `<svg width="460" height="460" viewBox="0 0 544 544" style="border-radius:36px;margin:8px">${draw(g).map((s) => `<path d="${s.d}" fill="${s.f}" fill-rule="evenodd"/>`).join('')}</svg>`;
};
fs.writeFileSync(path.join(out, 'preview.html'),
  `<!doctype html><meta charset="utf-8"><body style="margin:0;background:#050506">` +
  `<div>${lists.map((d) => frame(d, 11, 38, false)).join('')}</div><div>${lists.map((d) => frame(d, 11, 60, true)).join('')}</div>`);
