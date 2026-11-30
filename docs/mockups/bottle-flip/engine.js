// Bottle flip physics, shared by the mock-up variants. Units: design units of a 260 card, seconds, degrees.
// The real trick: a third-full bottle. While it flies the water slides towards the bottom, the
// mass moves away from the centre, so the spin slows down; a good flick lands it upright.
var TABLE = 206, BX = 130;
var G = 900;
function makeBottle() {
  return { x: BX, y: TABLE, vx: 0, vy: 0, a: 0, w: 0, state: 'rest', t: 0, slosh: 0, sv: 0, result: '', resultT: 0, streak: 0, best: 0, tipDir: 1 };
}
// Launch: vy < 0 is up. spin in degrees per second (sign = direction).
// Spin follows the strength of the flick, as with a real wrist; a sideways move adds or takes a little.
function flick(b, up, side) { launch(b, -(230 + up), 2.2 * (230 + up) + side * 0.5); }
function launch(b, vy, spin) {
  if (b.state !== 'rest') return;
  b.state = 'fly'; b.vy = Math.max(-640, Math.min(-260, vy)); b.vx = 0;
  b.w = Math.max(-1500, Math.min(1500, spin)); b.t = 0; b.result = '';
}
function wrap(a) { a = ((a % 360) + 360) % 360; return a > 180 ? a - 360 : a; }
function stepBottle(b, dt) {
  b.t += dt;
  // The water lags behind the bottle's turn (a spring), and slides to the bottom in flight.
  var target = b.state === 'fly' ? -b.w * 0.02 : 0;
  b.sv += ((target - b.slosh) * 120 - b.sv * 9) * dt;
  b.slosh += b.sv * dt;
  if (b.state === 'fly') {
    b.vy += G * dt; b.y += b.vy * dt; b.x += b.vx * dt;
    // Spin slows as the water moves out to the bottom: strongest in the first half second.
    b.w *= Math.exp(-dt * (1.15 + 0.6 * Math.min(1, b.t / 0.4)));
    b.a += b.w * dt;
    if (b.y >= TABLE && b.vy > 0) land(b);
  } else if (b.state === 'tip') {
    // Falling over: a quarter turn onto its side, with a little bounce.
    b.w += b.tipDir * 2200 * dt;
    b.a += b.w * dt;
    var rest = b.tipBase + b.tipDir * 90;
    if ((b.tipDir > 0 && b.a >= rest) || (b.tipDir < 0 && b.a <= rest)) {
      b.a = rest; b.w = -b.w * 0.25;
      if (Math.abs(b.w) < 40) { b.state = 'lying'; b.t = 0; }
    }
  } else if (b.state === 'wobble') {
    // Landed upright: rocks a little and settles.
    b.w += (-wrap(b.a) * 260 - b.w * 9) * dt;
    b.a += b.w * dt;
    if (b.t > 0.9) { b.state = 'rest'; b.a = 0; b.w = 0; }
  } else if (b.state === 'lying') {
    if (b.t > 1.1) { b.state = 'rest'; b.a = 0; b.w = 0; b.y = TABLE; }
  }
  if (b.resultT > 0) b.resultT -= dt;
}
function land(b) {
  b.y = TABLE; b.vy = 0;
  var a = wrap(b.a), w = Math.abs(b.w);
  b.t = 0;
  if (Math.abs(a) < 24 && w < 520) {
    b.state = 'wobble'; b.a = a; b.w = b.w * 0.15; b.streak++; b.best = Math.max(b.best, b.streak);
    b.result = 'СТОИТ!'; b.resultT = 1.2;
  } else if (Math.abs(Math.abs(a) - 180) < 12 && w < 360) {
    b.state = 'wobble'; b.a = a; b.w = 0; b.streak += 3; b.best = Math.max(b.best, b.streak);
    b.result = 'НА КРЫШКУ!'; b.resultT = 1.6; b.cap = true;
  } else {
    b.state = 'tip'; b.tipDir = a >= 0 ? 1 : -1; b.tipBase = b.a; b.w = b.tipDir * 120;
    b.streak = 0; b.result = 'МИМО'; b.resultT = 1.0;
  }
}
if (typeof module !== 'undefined') module.exports = { makeBottle: makeBottle, launch: launch, flick: flick, stepBottle: stepBottle, wrap: wrap, TABLE: TABLE };
