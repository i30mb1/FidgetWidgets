// node build2.js <outDir> — writes board2.dc.html (for the atlas) and preview2.html (to look at it locally).
const fs = require('fs');
const path = require('path');
const E = require('./hell2.js');
const out = process.argv[2];
const engine = fs.readFileSync(path.join(__dirname, 'hell2.js'), 'utf8').replace(/^if \(typeof module.*$/m, '');

let gameNeed = 0;
const g = E.makeGame(5);
const seen = { fork: 0, balls: 0, hurt: 0, kills: 0 };
let last = 0;
for (let i = 0; i < 9000; i++) {
  E.step(g, 0.033);
  gameNeed = Math.max(gameNeed, E.draw(g).length);
  if (g.enter > 0.47) seen.fork++;
  seen.balls = Math.max(seen.balls, g.balls.length);
  if (g.hurt > 0.43) seen.hurt++;
  if (g.score > last) seen.kills++;
  last = g.score;
}
let faceNeed = 0;
for (let t = 0; t < 6; t += 0.05) for (const k of ['skull', 'imp', 'hulk']) faceNeed = Math.max(faceNeed, E.portrait(k, t).length);
console.log('paths needed: game', gameNeed, 'portrait', faceNeed, '| self-play', JSON.stringify(seen));
const G = gameNeed + 40;
const P = faceNeed + 4;

const paths = (key, count) => Array.from({ length: count }, (_, i) => `<path d="{{ ${key}.d${i} }}" fill="{{ ${key}.f${i} }}" fill-rule="evenodd"></path>`).join('');
const monsters = [
  ['s', 'Летучий череп', 'Быстрый, мечется зигзагом. Один выстрел.'],
  ['i', 'Чёрт', 'Держится вдалеке и кидает огонь. Уклоняйтесь.'],
  ['h', 'Туша', 'Медленная и широкая. Три выстрела, 3 очка.'],
];
const faces = monsters.map(([key, name, text]) => `<div class="opt" style="width: 260px">
<div class="x x22" style="padding: 0"><svg width="260" height="260" viewBox="0 0 260 260" role="img" aria-label="${name}">${paths(key, P)}</svg></div>
<p class="tag"><b>${name}</b>${text}</p>
</div>`).join('\n');

const board = `<!doctype html>
<html lang="ru">
<head>
<meta charset="utf-8">
<title>07 Подвал 2</title>
<script src="./support.js"></script>
<link rel="stylesheet" href="./v2.css">
</head>
<body>
<x-dc>
<helmet>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Geologica:wght@300;400;500;600&family=Unbounded:wght@300;400;500;700&display=swap">
<style>body{margin:0}</style>
</helmet>
<div class="ab2" style="width: 1840px; height: 880px">
<div>
<h1>07 · Подвал: изгибы и развилки</h1>
<p class="sub">Коридор петляет, а в конце участка две двери: зелёная даёт жизнь, красная выпускает толпу ради очков. Мышь влево-вправо вместо наклона, клик стреляет. Пока мышь не трогают, играет сам.</p>
</div>
<div class="opts">
<div class="opt">
<button class="x x44 xbtn" style="padding: 0; cursor: crosshair" aria-label="Выстрелить" onMouseMove="{{ tilt }}" onClick="{{ fire }}"><svg width="544" height="544" viewBox="0 0 544 544" aria-hidden="true">${paths('a', G)}</svg></button>
<p class="tag"><b>Игра, 4×4</b>За каждой дверью коридор меняет цвет, чтобы было видно, что вы куда-то пришли.</p>
</div>
${faces}
</div>
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{"$preview":{"width":1840,"height":880}}'>
${engine}
class Component extends DCLogic {
boot() {
if (this.started) return;
this.started = true;
var self = this;
this.g = makeGame(5);
this.timer = setInterval(function () { step(self.g, 0.04); self.setState({ tick: self.g.t }); }, 40);
}
componentWillUnmount() { if (this.timer) clearInterval(this.timer); }
renderVals() {
this.boot();
var self = this, g = this.g;
return {
a: slots(draw(g), ${G}),
s: slots(portrait('skull', g.t), ${P}), i: slots(portrait('imp', g.t), ${P}), h: slots(portrait('hulk', g.t), ${P}),
tilt: function (e) {
var box = e.currentTarget.getBoundingClientRect();
g.tilt = Math.max(-0.7, Math.min(0.7, ((e.clientX - box.left) / box.width - 0.5) * 1.7));
g.idle = 0;
},
fire: function () { g.idle = 0; shoot(self.g); }
};
}
}
</script>
</body>
</html>
`;
fs.writeFileSync(path.join(out, 'board2.dc.html'), board);

// Preview: four moments of the game and the three monsters.
const svg = (list, size, box) => `<svg width="${size}" height="${size}" viewBox="0 0 ${box} ${box}" style="border-radius:30px;margin:6px">${list.map((s) => `<path d="${s.d}" fill="${s.f}" fill-rule="evenodd"/>`).join('')}</svg>`;
const moment = (setup) => {
  const g = E.makeGame(5);
  g.next = 99;
  setup(g);
  return svg(E.draw(g), 360, 544);
};
const shots = [
  moment((g) => { g.dist = 2.5; g.mob.push(E.monster(g, 'skull', 2.4)); }),
  moment((g) => { g.dist = 9; g.fork = 99; const m = E.monster(g, 'imp', 2.6); m.x = -0.2; m.throwIn = 0.2; g.mob.push(m); g.balls.push({ x: 0.3, from: -0.2, z: 1.7, z0: 3 }); }),
  moment((g) => { g.dist = 5; g.fork = 99; g.zone = 1; const m = E.monster(g, 'hulk', 2.2); m.x = 0.05; m.hp = 2; g.mob.push(m); g.flash = 0.15; }),
  moment((g) => { g.dist = 10.4; g.x = -0.3; g.fork = 13; }),
];
fs.writeFileSync(path.join(out, 'preview2.html'),
  `<!doctype html><meta charset="utf-8"><body style="margin:0;background:#050506"><div style="display:flex">${shots.join('')}</div>` +
  `<div style="display:flex">${['skull', 'imp', 'hulk'].map((k) => svg(E.portrait(k, 0.4), 360, 260)).join('')}</div>`);
