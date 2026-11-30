// paper-advent / gifts.js: the 31 gift cards of December (and the "closed" parcel), each a layered cut-paper collage
// that stands on the window sill, plus two small paper "bits" per gift for the phone's confetti.
// A gift is drawn in a box about 4.8 wide and up to 6.2 tall (units; x centred, y up from the hinge on the sill).
export function makeGifts(K) {
  const { P2, C, sh, rgba, PI, collage, poly, disc, ell, halfEll, rrect, leaf, limb, stroke, star, heart, text, blade, snowCap } = K;
  const SN = { shadowColor: 'rgba(60,62,130,0.4)', lipColor: '#ffffff' };
  const G = {};
  const bit = (name, w, h, parts, o = {}) => collage(name, w, h, parts, { free: true, speck: 0.08, shade: 0.18, ...o });
  const flakeArms = (g, x, y, R, lw, twig = true) => { g.save(); g.translate(x, y); for (let i = 0; i < 6; i++) { g.rotate(PI / 3); stroke(g, [[0, 0], [0, R]], lw); if (twig) { stroke(g, [[0, R * 0.5], [R * 0.3, R * 0.8]], lw * 0.8); stroke(g, [[0, R * 0.5], [-R * 0.3, R * 0.8]], lw * 0.8); } } g.restore(); };

  // the parcel that stands at the gift spot when it is not December
  G.closed = () => ({ card: collage('closed', 5.6, 5.6, [
    { c: C.kraft, f: (g) => rrect(g, -1.9, 0, 3.8, 3.3, 0.14) },
    { c: C.kraftLight, f: (g) => rrect(g, -1.9, 2.5, 3.8, 0.8, 0.12), o: { lip: 0.8, shadow: 0.9 } },
    { c: C.red, f: (g) => { rrect(g, -0.28, 0, 0.56, 3.3); rrect(g, -1.9, 1.3, 3.8, 0.5); }, o: { lip: 0.8, shadow: 0.9, depth: 0.7 } },
    { c: C.red, f: (g) => { ell(g, -0.7, 3.75, 0.72, 0.42, 0.5); ell(g, 0.7, 3.75, 0.72, 0.42, -0.5); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.redDark, f: (g) => { ell(g, -0.7, 3.75, 0.36, 0.18, 0.5); ell(g, 0.7, 3.75, 0.36, 0.18, -0.5); }, o: { depth: 0.5, shadow: 0.3, lip: 0 } },
    { c: C.redLight, f: (g) => disc(g, 0, 3.5, 0.3), o: { depth: 0.6 } },
    { c: C.cream, f: (g) => { g.save(); g.translate(0.3, 2.15); g.rotate(-0.2); rrect(g, -0.2, -0.5, 2.3, 1.0, 0.2); g.restore(); }, o: { lip: 1, shadow: 1.4 } },
    { c: C.fir, print: true, f: (g) => { text(g, 'скоро', 1.28, 1.76, 0.62, { rot: -0.2 }); } },
    { c: C.gold, print: true, f: (g) => disc(g, 0.36, 2.14, 0.09) },
    { c: C.snowCard, f: (g) => { snowCap(g, -1.9, -0.5, 3.12, 0.3, 3, 0.4); halfEll(g, 0.2, 2.6, 0.34); }, o: { shadow: 0.9, ...SN } },
  ]), bits: null });

  // 1 Снежинка
  G[1] = () => ({ card: collage('snowflake', 5.2, 6.4, [
    { c: C.sky, f: (g) => { disc(g, 0, 3.35, 2.35); rrect(g, -0.5, 0, 1.0, 1.3, 0.1); rrect(g, -1.3, 0, 2.6, 0.5, 0.2); } },
    { c: sh(C.sky, 0.25), f: (g) => disc(g, 0, 3.35, 2.0), o: { lip: 0.8, shadow: 0.8 } },
    { c: C.snowCard, f: (g) => { g.strokeStyle = g.fillStyle; flakeArms(g, 0, 3.35, 1.8, 0.4); disc(g, 0, 3.35, 0.52); }, o: { lip: 1, shadow: 1.4, depth: 1.1, ...SN } },
    { c: C.sky, f: (g) => star(g, 0, 3.35, 0.36, 6, 0.5), o: { depth: 0.5, shadow: 0.4 } },
    { c: C.navy, print: true, f: (g) => { disc(g, -0.62, 3.75, 0.11); disc(g, 0.62, 3.75, 0.11); g.lineWidth = 0.09; g.beginPath(); g.arc(0, 3.72, 0.5, PI * 1.2, PI * 1.8); g.stroke(); } },
    { c: C.pink, print: true, f: (g) => { ell(g, -0.95, 3.45, 0.2, 0.12); ell(g, 0.95, 3.45, 0.2, 0.12); } },
    { c: C.snowCard, f: (g) => halfEll(g, 0, 1.45, 0.4), o: { shadow: 0.8, ...SN } },
  ]), bits: [
    bit('flake a', 2.4, 2.4, [{ c: C.snowCard, f: (g) => { g.strokeStyle = g.fillStyle; flakeArms(g, 0, 1.1, 0.95, 0.3); disc(g, 0, 1.1, 0.3); } }, { c: C.sky, f: (g) => disc(g, 0, 1.1, 0.16), o: { depth: 0.4 } }]),
    bit('flake b', 1.8, 1.8, [{ c: sh(C.sky, 0.3), f: (g) => star(g, 0, 0.8, 0.72, 6, 0.5) }, { c: C.snowCard, f: (g) => star(g, 0, 0.8, 0.36, 6, 0.5), o: { depth: 0.5 } }]),
  ] });
  // ---- shared little drawings ---------------------------------------------------------------------------------------
  const ORANGE = C.orange, ORL = '#f6a856', GINGER = '#b9743e', ICE = '#bfe0ee', ICEL = '#e4f3f8';
  const snowBase = (w, h = 0.42, x = 0) => ({ c: C.snowCard, f: (g) => halfEll(g, x, w, h), o: { shadow: 0.8, ...SN } });
  const eyes = (x, y, s = 1, dx = 0.42) => ({ c: C.ink, print: true, f: (g) => { disc(g, x - dx * s, y, 0.11 * s); disc(g, x + dx * s, y, 0.11 * s); } });
  const smile = (x, y, s = 1, c = C.ink) => ({ c, print: true, f: (g) => { g.lineWidth = 0.09 * s; g.beginPath(); g.arc(x, y, 0.3 * s, PI * 1.2, PI * 1.8); g.stroke(); } });
  const cheeks = (x, y, s = 1, dx = 0.7) => ({ c: rgba(C.pink, 0.9), print: true, f: (g) => { ell(g, x - dx * s, y, 0.19 * s, 0.11 * s); ell(g, x + dx * s, y, 0.19 * s, 0.11 * s); } });
  const glint = (pts, w = 0.12, a = 0.6) => ({ c: rgba('#fffaf0', a), print: true, f: (g) => stroke(g, pts, w) });
  const bowShape = (g, x, y, s = 1) => { ell(g, x - 0.42 * s, y, 0.44 * s, 0.26 * s, 0.45); ell(g, x + 0.42 * s, y, 0.44 * s, 0.26 * s, -0.45); poly(g, [[x - 0.06 * s, y], [x - 0.5 * s, y - 0.8 * s], [x - 0.02 * s, y - 0.5 * s]]); poly(g, [[x + 0.06 * s, y], [x + 0.5 * s, y - 0.8 * s], [x + 0.02 * s, y - 0.5 * s]]); };
  const bow = (x, y, s = 1, c = C.red, c2 = C.redLight) => [{ c, f: (g) => bowShape(g, x, y, s), o: { lip: 1, shadow: 1.1 } }, { c: c2, f: (g) => disc(g, x, y, 0.17 * s), o: { depth: 0.5 } }];
  const sprig = (x, y, s = 1, rot = 0) => [{ c: C.fir, f: (g) => { leaf(g, x, y, 0.9 * s, PI / 2 + rot + 0.75, 0.36); leaf(g, x, y, 0.9 * s, PI / 2 + rot - 0.75, 0.36); }, o: { lip: 0.9, shadow: 0.9, depth: 0.7 } },
    { c: C.red, f: (g) => { disc(g, x - 0.1 * s, y + 0.05 * s, 0.15 * s); disc(g, x + 0.14 * s, y - 0.02 * s, 0.13 * s); }, o: { depth: 0.5, shadow: 0.7 } }];
  const wave = (g, x0, x1, y, amp, th, ph, k = 2.2) => { const n = 24, up = [], dn = []; for (let i = 0; i <= n; i++) { const x = x0 + (x1 - x0) * i / n, yy = y + Math.sin(x * k + ph) * amp; up.push([x, yy + th / 2]); dn.push([x, yy - th / 2 * (0.7 + 0.3 * Math.sin(x * 3 + ph))]); } poly(g, [...up, ...dn.reverse()]); };
  const bell = (g, cx, y0, w, h) => { g.beginPath(); g.moveTo(cx - w / 2, y0); g.bezierCurveTo(cx - w * 0.36, y0 + h * 0.12, cx - w * 0.34, y0 + h * 0.55, cx - w * 0.3, y0 + h * 0.72); g.bezierCurveTo(cx - w * 0.26, y0 + h * 1.02, cx + w * 0.26, y0 + h * 1.02, cx + w * 0.3, y0 + h * 0.72); g.bezierCurveTo(cx + w * 0.34, y0 + h * 0.55, cx + w * 0.36, y0 + h * 0.12, cx + w / 2, y0); g.closePath(); g.fill(); };
  const note = (g, x, y, s) => { ell(g, x, y, 0.3 * s, 0.22 * s, 0.3); stroke(g, [[x + 0.26 * s, y + 0.05 * s], [x + 0.26 * s, y + 1.1 * s]], 0.13 * s); poly(g, [[x + 0.22 * s, y + 1.15 * s], [x + 0.8 * s, y + 0.75 * s], [x + 0.8 * s, y + 0.5 * s], [x + 0.22 * s, y + 0.82 * s]]); };

  // 2 Мандарин
  G[2] = () => ({ card: collage('mandarin', 5.2, 6.2, [
    { c: sh(ORANGE, -0.12), f: (g) => { disc(g, 0, 2.3, 2.1); rrect(g, -1.5, 0, 3.0, 0.6, 0.2); ell(g, 1.75, 0.55, 0.85, 0.5, 0.25); } },
    { c: ORANGE, f: (g) => disc(g, -0.06, 2.36, 1.92), o: { lip: 0.8, shadow: 0.6 } },
    { c: ORL, f: (g) => ell(g, -0.5, 2.9, 1.15, 0.95, 0.5), o: { lip: 0.5, shadow: 0.3, depth: 0.6 } },
    { c: rgba(sh(ORANGE, -0.3), 0.55), print: true, f: (g) => { const r = P2.rng(4); for (let k = 0; k < 46; k++) { const a = r() * 6.283, d = Math.sqrt(r()) * 1.75; disc(g, Math.cos(a) * d, 2.36 + Math.sin(a) * d, 0.045); } } },
    glint([[-1.35, 3.0], [-1.0, 3.55], [-0.5, 3.85]], 0.16, 0.7),
    { c: ORL, f: (g) => { g.beginPath(); g.ellipse(1.75, 0.55, 0.8, 0.45, 0.25, 0, PI); g.fill(); ell(g, 1.75, 0.55, 0.8, 0.16, 0.25); }, o: { lip: 1, shadow: 1.1 } },
    { c: rgba('#fff3d6', 0.9), print: true, f: (g) => { for (const a of [0.6, 1.2, 1.8, 2.4]) stroke(g, [[1.75, 0.55], [1.75 + Math.cos(a + 0.25) * 0.7, 0.55 + Math.sin(a + 0.25) * 0.4]], 0.05); } },
    { c: C.fir, f: (g) => { leaf(g, 0.05, 4.2, 1.7, 0.55, 0.36); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.firLight, f: (g) => { leaf(g, -0.05, 4.2, 1.35, 2.35, 0.38); }, o: { lip: 1, shadow: 1.2 } },
    { c: rgba(C.mint, 0.85), print: true, f: (g) => { stroke(g, [[0.2, 4.3], [1.2, 4.92]], 0.06); stroke(g, [[-0.2, 4.34], [-0.85, 5.0]], 0.06); } },
    { c: C.kraftDark, f: (g) => rrect(g, -0.16, 4.05, 0.32, 0.5, 0.1), o: { depth: 0.6 } },
    eyes(0, 2.45, 1.15, 0.55), smile(0, 2.35, 1.2), cheeks(0, 2.1, 1.2, 0.95),
    snowBase(1.6, 0.4, -0.5),
  ]), bits: [
    bit('slice', 2.6, 1.6, [{ c: ORANGE, f: (g) => { g.beginPath(); g.arc(0, 0.25, 1.1, 0, PI); g.fill(); } }, { c: ORL, f: (g) => { g.beginPath(); g.arc(0, 0.33, 0.9, 0, PI); g.fill(); }, o: { depth: 0.6 } },
      { c: rgba('#fff3d6', 0.95), print: true, f: (g) => { for (const a of [0.5, 1.05, 1.57, 2.1, 2.64]) stroke(g, [[0, 0.36], [Math.cos(a) * 0.82, 0.36 + Math.sin(a) * 0.82]], 0.07); } }]),
    bit('leaf', 2.2, 1.6, [{ c: C.fir, f: (g) => leaf(g, -0.9, 0.3, 1.9, 0.35, 0.4) }, { c: rgba(C.mint, 0.9), print: true, f: (g) => stroke(g, [[-0.7, 0.38], [0.6, 0.86]], 0.07) }]),
  ] });

  // 3 Колокольчик
  G[3] = () => ({ card: collage('bell', 5.2, 6.4, [
    { c: sh(C.gold, -0.2), f: (g) => { disc(g, 0, 0.72, 0.5); bell(g, 0, 1.0, 4.3, 3.7); rrect(g, -2.2, 0.82, 4.4, 0.56, 0.28); disc(g, 0, 4.85, 0.42); rrect(g, -1.0, 0, 2.0, 0.5, 0.2); } },
    { c: sh(C.gold, -0.3), f: (g) => disc(g, 0, 0.72, 0.44), o: { lip: 0.8 } },
    { c: C.gold, f: (g) => bell(g, 0, 1.05, 4.1, 3.6), o: { lip: 1, shadow: 1.2 } },
    { c: C.goldLight, f: (g) => bell(g, -0.2, 1.5, 2.9, 2.9), o: { lip: 0.6, shadow: 0.4, depth: 0.7 } },
    { c: C.goldLight, f: (g) => rrect(g, -2.2, 0.86, 4.4, 0.5, 0.25), o: { lip: 1, shadow: 1.2 } },
    { c: C.red, f: (g) => { for (let i = -3; i <= 3; i++) disc(g, i * 0.6, 1.11, 0.13); }, o: { depth: 0.4, shadow: 0.5 } },
    glint([[-1.25, 2.1], [-1.05, 3.1], [-0.7, 3.8]], 0.18, 0.75),
    eyes(0, 2.9, 1.15, 0.5), smile(0, 2.8, 1.2), cheeks(0, 2.55, 1.2, 0.9),
    { c: C.fir, f: (g) => { leaf(g, 0, 4.8, 1.3, 0.3, 0.38); leaf(g, 0, 4.8, 1.3, PI - 0.3, 0.38); }, o: { lip: 1, shadow: 1.1 } },
    ...bow(0, 5.05, 1.35),
    snowBase(1.5, 0.42),
  ]), bits: [
    bit('note', 1.8, 2.0, [{ c: C.red, f: (g) => { g.strokeStyle = g.fillStyle; note(g, -0.3, 0.35, 1.25); } }]),
    bit('jingle', 1.8, 1.8, [{ c: C.gold, f: (g) => { disc(g, 0, 0.8, 0.72); rrect(g, -0.2, 1.35, 0.4, 0.36, 0.1); } }, { c: C.goldLight, f: (g) => ell(g, -0.2, 1.0, 0.3, 0.24), o: { depth: 0.5 } },
      { c: C.ink, print: true, f: (g) => { disc(g, 0, 0.62, 0.11); stroke(g, [[-0.45, 0.6], [0.45, 0.6]], 0.08); } }]),
  ] });

  // 4 Пингвин
  G[4] = () => ({ card: collage('penguin', 5.2, 6.4, [
    { c: C.navy, f: (g) => { ell(g, 0, 2.55, 1.85, 2.45); ell(g, -1.8, 2.3, 0.45, 1.15, -0.35); ell(g, 1.8, 2.5, 0.45, 1.15, 0.6); rrect(g, -1.3, 0, 2.6, 0.5, 0.2); disc(g, 0, 5.7, 0.4); halfEll(g, 0, 1.15, 1.2, 4.55); } },
    { c: C.navyLight, f: (g) => { ell(g, -1.8, 2.3, 0.36, 1.02, -0.35); ell(g, 1.8, 2.5, 0.36, 1.02, 0.6); }, o: { lip: 0.8, shadow: 0.8 } },
    { c: C.cream, f: (g) => { ell(g, 0, 2.1, 1.3, 1.8); disc(g, -0.5, 3.75, 0.72); disc(g, 0.5, 3.75, 0.72); }, o: { lip: 0.9, shadow: 1.0 } },
    { c: ORANGE, f: (g) => { ell(g, -0.75, 0.22, 0.66, 0.26); ell(g, 0.75, 0.22, 0.66, 0.26); }, o: { lip: 1, shadow: 1.1 } },
    { c: ORANGE, f: (g) => poly(g, [[-0.42, 3.5], [0.42, 3.5], [0, 3.0]]), o: { lip: 1, shadow: 1.0, depth: 0.8 } },
    { c: C.ink, print: true, f: (g) => { disc(g, -0.52, 3.85, 0.16); disc(g, 0.52, 3.85, 0.16); } },
    { c: '#fffaf0', print: true, f: (g) => { disc(g, -0.47, 3.9, 0.055); disc(g, 0.57, 3.9, 0.055); } },
    cheeks(0, 3.42, 1.1, 0.98),
    { c: C.red, f: (g) => { rrect(g, -1.6, 2.72, 3.2, 0.52, 0.24); rrect(g, 0.75, 1.5, 0.56, 1.5, 0.12); }, o: { lip: 1, shadow: 1.3 } },
    { c: C.cream, print: true, f: (g) => { for (let i = -3; i <= 3; i++) g.fillRect(i * 0.42 - 0.06, 2.76, 0.12, 0.44); for (const x of [0.86, 1.03, 1.2]) g.fillRect(x - 0.03, 1.5, 0.06, 0.26); } },
    { c: C.red, f: (g) => halfEll(g, 0, 1.12, 1.15, 4.6), o: { lip: 1, shadow: 1.1 } },
    { c: C.snowCard, f: (g) => { rrect(g, -1.3, 4.42, 2.6, 0.44, 0.22); disc(g, 0, 5.72, 0.36); }, o: { shadow: 1, ...SN } },
    snowBase(1.9, 0.3),
  ]), bits: [
    bit('fish', 2.4, 1.5, [{ c: C.sky, f: (g) => { ell(g, -0.2, 0.7, 0.85, 0.5); poly(g, [[0.45, 0.7], [1.1, 1.2], [1.1, 0.2]]); } }, { c: sh(C.sky, 0.3), f: (g) => ell(g, -0.25, 0.6, 0.55, 0.22), o: { depth: 0.5 } },
      { c: C.ink, print: true, f: (g) => disc(g, -0.65, 0.82, 0.09) }]),
    bit('heart', 1.6, 1.6, [{ c: C.red, f: (g) => heart(g, 0, 0.75, 0.55) }, { c: C.redLight, f: (g) => heart(g, -0.03, 0.8, 0.3), o: { depth: 0.5 } }]),
  ] });

  // 5 Свеча
  G[5] = () => ({ card: collage('candle', 5.4, 6.4, [
    { c: '#f8e2a0', f: (g) => { disc(g, 0, 4.85, 1.3); rrect(g, -1.0, 0.5, 2.0, 3.6, 0.2); rrect(g, -2.0, 0, 4.0, 0.75, 0.3); disc(g, 2.1, 0.95, 0.62); } },
    { c: C.gold, f: (g) => { rrect(g, -2.0, 0.08, 4.0, 0.66, 0.3); g.strokeStyle = C.gold; g.lineWidth = 0.24; g.beginPath(); g.arc(2.1, 0.95, 0.45, 0, 7); g.stroke(); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.goldLight, f: (g) => rrect(g, -1.7, 0.42, 3.4, 0.2, 0.1), o: { depth: 0.5, shadow: 0.4 } },
    { c: C.cream, f: (g) => rrect(g, -0.95, 0.62, 1.9, 3.4, 0.18), o: { lip: 1, shadow: 1.2 } },
    { c: C.red, f: (g) => { for (const y of [0.78, 1.52, 2.26, 3.0]) poly(g, [[-0.95, y], [0.95, y + 0.5], [0.95, y + 0.86], [-0.95, y + 0.36]]); }, o: { lip: 0.7, shadow: 0.5, depth: 0.6 } },
    { c: '#fff6e2', f: (g) => { ell(g, 0, 3.98, 1.02, 0.24); rrect(g, -0.9, 3.15, 0.34, 0.8, 0.17); rrect(g, 0.42, 3.4, 0.3, 0.55, 0.15); rrect(g, -0.3, 3.55, 0.26, 0.4, 0.13); }, o: { lip: 1, shadow: 1.0 } },
    { c: C.ink, print: true, f: (g) => stroke(g, [[0, 4.0], [0.03, 4.35]], 0.09) },
    { c: ORANGE, f: (g) => blade(g, [0, 4.2], [-0.5, 4.8], [0.08, 5.95], 1.15, { root: 0.6, tip: 0.08, peak: 0.3 }), o: { lip: 1, shadow: 0.9 }, glow: 0.8 },
    { c: C.goldLight, f: (g) => blade(g, [0.02, 4.3], [-0.2, 4.7], [0.06, 5.3], 0.62, { root: 0.6, tip: 0.1, peak: 0.3 }), o: { depth: 0.5, shadow: 0.3 }, glow: 1 },
    ...sprig(-1.35, 0.9, 1.1, 0.5),
  ]), bits: [
    bit('flame', 1.5, 2.2, [{ c: ORANGE, f: (g) => blade(g, [0, 0.25], [-0.45, 0.8], [0.06, 1.95], 1.05, { root: 0.6, tip: 0.08, peak: 0.3 }) }, { c: C.goldLight, f: (g) => blade(g, [0.02, 0.35], [-0.18, 0.7], [0.05, 1.3], 0.55, { root: 0.6, tip: 0.1, peak: 0.3 }), o: { depth: 0.5 } }]),
    bit('spark', 1.6, 1.6, [{ c: C.gold, f: (g) => star(g, 0, 0.75, 0.7, 4, 0.32) }, { c: C.goldLight, f: (g) => star(g, 0, 0.75, 0.36, 4, 0.4), o: { depth: 0.4 } }]),
  ] });

  // 6 Варежка
  const mitten = (g, s = 1, x = 0, y = 0) => { rrect(g, x - 1.5 * s, y + 1.25 * s, 3.0 * s, 4.1 * s, 1.45 * s); ell(g, x + 1.72 * s, y + 2.75 * s, 0.62 * s, 1.05 * s, -0.5); };
  G[6] = () => ({ card: collage('mitten', 5.4, 6.2, [
    { c: C.redDark, f: (g) => { mitten(g); rrect(g, -1.72, 0, 3.44, 1.5, 0.3); } },
    { c: C.red, f: (g) => { rrect(g, -1.34, 1.3, 2.68, 3.9, 1.3); ell(g, 1.7, 2.75, 0.5, 0.92, -0.5); }, o: { lip: 0.8, shadow: 0.5, depth: 0.7 } },
    { c: C.cream, f: (g) => { g.strokeStyle = C.cream; g.save(); g.translate(0, 3.55); for (let i = 0; i < 6; i++) { g.rotate(PI / 3); stroke(g, [[0, 0], [0, 0.95]], 0.22); stroke(g, [[0, 0.5], [0.28, 0.78]], 0.17); stroke(g, [[0, 0.5], [-0.28, 0.78]], 0.17); } g.restore(); disc(g, 0, 3.55, 0.24); }, o: { lip: 0.8, shadow: 0.8, depth: 0.7 } },
    { c: C.cream, f: (g) => { g.strokeStyle = C.cream; const z = []; for (let i = 0; i <= 8; i++) z.push([-1.2 + i * 0.3, 1.85 + (i % 2) * 0.32]); stroke(g, z, 0.14); for (const x of [-0.95, 0.95]) disc(g, x, 4.55, 0.11); disc(g, 0, 4.95, 0.11); }, o: { depth: 0.5, shadow: 0.5 } },
    { c: C.snowCard, f: (g) => rrect(g, -1.72, 0.06, 3.44, 1.4, 0.32), o: { lip: 1, shadow: 1.3, ...SN } },
    { c: rgba(C.snowShade, 0.9), print: true, f: (g) => { for (let i = -4; i <= 4; i++) stroke(g, [[i * 0.37, 0.28], [i * 0.37, 1.24]], 0.07); } },
    { c: C.gold, f: (g) => { g.strokeStyle = C.gold; g.lineWidth = 0.14; g.beginPath(); g.arc(-1.75, 1.0, 0.36, 0, 7); g.stroke(); }, o: { depth: 0.5, shadow: 0.8 } },
  ]), bits: [
    bit('mini mitten', 1.9, 2.2, [{ c: C.fir, f: (g) => { rrect(g, -0.55, 0.5, 1.1, 1.5, 0.52); ell(g, 0.62, 1.05, 0.24, 0.42, -0.5); } }, { c: C.snowCard, f: (g) => rrect(g, -0.64, 0.1, 1.28, 0.55, 0.14), o: { ...SN } }]),
    bit('pompom', 1.6, 1.6, [{ c: C.snowCard, f: (g) => { for (let i = 0; i < 9; i++) { const a = i / 9 * 6.283; disc(g, Math.cos(a) * 0.42, 0.75 + Math.sin(a) * 0.42, 0.26); } disc(g, 0, 0.75, 0.45); } }, { c: C.red, f: (g) => disc(g, 0, 0.75, 0.2), o: { depth: 0.5 } }]),
  ] });

  // 7 Пряничный человечек
  const ginger = (g) => { disc(g, 0, 4.65, 1.25); rrect(g, -1.1, 1.5, 2.2, 2.6, 0.8); g.strokeStyle = g.fillStyle; stroke(g, [[-0.85, 3.3], [-2.0, 4.1]], 0.95); stroke(g, [[0.85, 3.3], [2.0, 3.0]], 0.95); stroke(g, [[-0.55, 1.7], [-1.0, 0.5]], 1.05); stroke(g, [[0.55, 1.7], [1.0, 0.5]], 1.05); };
  G[7] = () => ({ card: collage('gingerbread', 5.4, 6.2, [
    { c: sh(GINGER, -0.2), f: (g) => { ginger(g); rrect(g, -1.5, 0, 3.0, 0.4, 0.1); } },
    { c: GINGER, f: (g) => { g.save(); g.translate(0, 0.06); g.scale(0.94, 0.965); ginger(g); g.restore(); }, o: { lip: 0.9, shadow: 0.5, depth: 0.7 } },
    { c: C.cream, f: (g) => { g.strokeStyle = C.cream; const zz = (x0, y0, x1, y1) => { const p = []; for (let i = 0; i <= 4; i++) { const t = i / 4, nx = -(y1 - y0), ny = x1 - x0, l = Math.hypot(nx, ny), k = (i % 2 ? 0.1 : -0.1) / l; p.push([x0 + (x1 - x0) * t + nx * k, y0 + (y1 - y0) * t + ny * k]); } stroke(g, p, 0.13); };
      zz(-1.95, 3.6, -1.55, 4.2); zz(1.75, 2.6, 2.05, 3.3); zz(-1.35, 0.75, -0.55, 0.95); zz(0.55, 0.95, 1.35, 0.75);
      g.lineWidth = 0.14; g.beginPath(); g.arc(0, 4.55, 0.5, PI * 1.15, PI * 1.85); g.stroke(); }, o: { lip: 0.6, shadow: 0.7, depth: 0.5 } },
    { c: C.red, f: (g) => { disc(g, 0, 2.85, 0.21); g.fillStyle = C.fir; disc(g, 0, 2.2, 0.21); }, o: { depth: 0.6, shadow: 0.9 } },
    ...bow(0, 3.58, 0.9),
    eyes(0, 4.9, 1.2, 0.45), cheeks(0, 4.5, 1.2, 0.8),
    snowBase(1.7, 0.32),
  ], { speck: 0.26 }), bits: [
    bit('heart cookie', 1.9, 1.9, [{ c: GINGER, f: (g) => heart(g, 0, 0.9, 0.7) }, { c: C.cream, f: (g) => { g.strokeStyle = C.cream; g.lineWidth = 0.1; g.beginPath(); g.moveTo(0, 0.5); g.bezierCurveTo(-0.75, 0.95, -0.35, 1.5, 0, 1.12); g.bezierCurveTo(0.35, 1.5, 0.75, 0.95, 0, 0.5); g.stroke(); }, o: { depth: 0.4, shadow: 0.5 } }]),
    bit('star cookie', 1.9, 1.9, [{ c: GINGER, f: (g) => star(g, 0, 0.9, 0.85, 5, 0.52) }, { c: C.cream, f: (g) => { for (let i = 0; i < 5; i++) { const a = PI / 2 + i * 2 * PI / 5; disc(g, Math.cos(a) * 0.5, 0.9 + Math.sin(a) * 0.5, 0.08); } disc(g, 0, 0.9, 0.12); }, o: { depth: 0.4, shadow: 0.5 } }]),
  ] });

  // 8 Снеговик
  G[8] = () => ({ card: collage('snowman', 5.4, 6.2, [
    { c: '#d5dcec', f: (g) => { disc(g, 0, 1.5, 1.65); disc(g, 0, 3.6, 1.2); rrect(g, -0.8, 4.5, 1.6, 1.2, 0.1); g.strokeStyle = g.fillStyle; stroke(g, [[-1.2, 2.5], [-2.25, 3.5]], 0.22); stroke(g, [[1.2, 2.5], [2.25, 3.7]], 0.22); rrect(g, -1.4, 0, 2.8, 0.5, 0.2); } },
    { c: C.kraftDark, f: (g) => { g.strokeStyle = C.kraftDark; stroke(g, [[-1.2, 2.5], [-2.2, 3.45]], 0.17); stroke(g, [[-1.85, 3.1], [-2.3, 3.0]], 0.13); stroke(g, [[1.2, 2.5], [2.2, 3.65]], 0.17); stroke(g, [[1.85, 3.25], [2.3, 3.2]], 0.13); }, o: { lip: 0.6, shadow: 0.8 } },
    { c: C.snowCard, f: (g) => disc(g, -0.05, 1.55, 1.52), o: { lip: 1, shadow: 0.7, ...SN } },
    { c: C.snowCard, f: (g) => disc(g, -0.04, 3.64, 1.1), o: { lip: 1, shadow: 1.3, ...SN } },
    { c: rgba(C.snowShade, 0.5), print: true, f: (g) => { g.lineWidth = 0.2; g.beginPath(); g.arc(0, 1.55, 1.22, PI * 1.65, PI * 2.2); g.stroke(); g.beginPath(); g.arc(0, 3.64, 0.86, PI * 1.65, PI * 2.2); g.stroke(); } },
    { c: C.navy, f: (g) => { disc(g, 0, 2.0, 0.15); disc(g, 0, 1.4, 0.15); disc(g, 0, 0.8, 0.15); }, o: { depth: 0.5, shadow: 0.7 } },
    { c: C.red, f: (g) => { rrect(g, -1.1, 2.55, 2.2, 0.46, 0.22); rrect(g, 0.45, 1.5, 0.5, 1.3, 0.1); }, o: { lip: 1, shadow: 1.3 } },
    { c: C.gold, print: true, f: (g) => { for (let i = -2; i <= 2; i++) g.fillRect(i * 0.42 - 0.06, 2.58, 0.12, 0.4); g.fillRect(0.45, 1.72, 0.5, 0.1); } },
    { c: C.ink, print: true, f: (g) => { disc(g, -0.42, 3.95, 0.12); disc(g, 0.36, 3.95, 0.12); for (let i = 0; i < 5; i++) disc(g, -0.4 + i * 0.2, 3.22 - Math.sin(i / 4 * PI) * 0.14, 0.055); } },
    cheeks(-0.03, 3.6, 1.0, 0.78),
    { c: ORANGE, f: (g) => poly(g, [[-0.05, 3.78], [0.95, 3.52], [-0.05, 3.46]]), o: { lip: 1, shadow: 1.1, depth: 0.8 } },
    { c: C.navy, f: (g) => { rrect(g, -0.75, 4.55, 1.5, 1.12, 0.1); rrect(g, -1.15, 4.42, 2.3, 0.28, 0.14); }, o: { lip: 0.8, shadow: 1.2 } },
    { c: C.red, f: (g) => rrect(g, -0.75, 4.72, 1.5, 0.28), o: { depth: 0.5, shadow: 0.5 } },
    ...sprig(0.45, 4.9, 0.6, -0.4),
    snowBase(2.0, 0.34),
  ]), bits: [
    bit('carrot', 2.8, 1.4, [{ c: ORANGE, f: (g) => poly(g, [[-0.9, 0.9], [1.0, 0.5], [-0.9, 0.2]]) }, { c: rgba(sh(ORANGE, -0.3), 0.7), print: true, f: (g) => { for (const x of [-0.6, -0.2, 0.2]) stroke(g, [[x, 0.42], [x + 0.08, 0.7]], 0.06); } },
      { c: C.firLight, f: (g) => { leaf(g, -0.85, 0.55, 0.5, PI - 0.5, 0.4); leaf(g, -0.85, 0.55, 0.5, PI + 0.5, 0.4); }, o: { depth: 0.5 } }]),
    bit('top hat', 1.9, 1.8, [{ c: C.navy, f: (g) => { rrect(g, -0.55, 0.3, 1.1, 1.2, 0.1); rrect(g, -0.85, 0.2, 1.7, 0.26, 0.13); } }, { c: C.red, f: (g) => rrect(g, -0.55, 0.5, 1.1, 0.26), o: { depth: 0.5 } }]),
  ] });

  // 9 Леденец
  G[9] = () => { const hw = 0.52, pth = []; for (let y = 0.25; y <= 4.25; y += 0.1) pth.push([0.75, y, 0, 1]); for (let a = 0; a <= PI + 0.001; a += 0.09) pth.push([-0.35 + Math.cos(a) * 1.1, 4.25 + Math.sin(a) * 1.1, -Math.sin(a), Math.cos(a)]); for (let y = 4.25; y >= 3.4; y -= 0.1) pth.push([-1.45, y, 0, -1]);
    const cane = (g, w) => { g.strokeStyle = g.fillStyle; g.lineWidth = w; g.lineCap = 'round'; g.lineJoin = 'round'; g.beginPath(); pth.forEach(([x, y], i) => (i ? g.lineTo(x, y) : g.moveTo(x, y))); g.stroke(); };
    const stripes = (g) => { const k = hw - 0.03; for (let i = 2; i + 9 < pth.length; i += 9) { const a = pth[i], b = pth[i + 4], c = pth[i + 7], d = pth[i + 3]; const L = (p) => [p[0] - p[3] * k, p[1] + p[2] * k], R = (p) => [p[0] + p[3] * k, p[1] - p[2] * k]; poly(g, [L(a), L(b), R(c), R(d)]); } };
    return { card: collage('candy cane', 5.2, 6.2, [
      { c: C.creamDark, f: (g) => { cane(g, hw * 2 + 0.12); rrect(g, -1.2, 0, 2.6, 0.5, 0.2); disc(g, -1.15, 1.0, 0.92); } },
      { c: '#fbf3e4', f: (g) => cane(g, hw * 2), o: { lip: 1, shadow: 0.6 } },
      { c: C.red, f: stripes, o: { lip: 0.6, shadow: 0.5, depth: 0.6 } },
      glint([[0.48, 0.8], [0.48, 3.9]], 0.1, 0.55),
      { c: '#fbf3e4', f: (g) => disc(g, -1.15, 1.0, 0.86), o: { lip: 1, shadow: 1.3 } },
      { c: C.red, f: (g) => { for (let i = 0; i < 6; i++) { const a = i / 6 * 6.283; g.beginPath(); g.moveTo(-1.15, 1.0); g.arc(-1.15, 1.0, 0.8, a, a + 0.5); g.closePath(); g.fill(); } }, o: { lip: 0.5, shadow: 0.4, depth: 0.5 } },
      { c: '#fbf3e4', f: (g) => disc(g, -1.15, 1.0, 0.2), o: { depth: 0.4, shadow: 0.4 } },
      { c: C.fir, f: (g) => bowShape(g, 0.75, 2.5, 1.5), o: { lip: 1, shadow: 1.3 } },
      { c: C.gold, f: (g) => disc(g, 0.75, 2.5, 0.25), o: { depth: 0.6 } },
      snowBase(1.6, 0.36, 0.2),
    ]), bits: [
      bit('peppermint', 1.9, 1.9, [{ c: '#fbf3e4', f: (g) => disc(g, 0, 0.9, 0.8) }, { c: C.red, f: (g) => { for (let i = 0; i < 6; i++) { const a = i / 6 * 6.283; g.beginPath(); g.moveTo(0, 0.9); g.arc(0, 0.9, 0.74, a, a + 0.5); g.closePath(); g.fill(); } }, o: { depth: 0.5, shadow: 0.4 } }, { c: '#fbf3e4', f: (g) => disc(g, 0, 0.9, 0.18), o: { depth: 0.4 } }]),
      bit('wrapped candy', 2.4, 1.4, [{ c: C.fir, f: (g) => { ell(g, 0, 0.65, 0.62, 0.48); poly(g, [[-0.5, 0.65], [-1.1, 1.1], [-1.1, 0.2]]); poly(g, [[0.5, 0.65], [1.1, 1.1], [1.1, 0.2]]); } }, { c: C.goldLight, f: (g) => { rrect(g, -0.2, 0.2, 0.14, 0.9); rrect(g, 0.08, 0.2, 0.14, 0.9); }, o: { depth: 0.4, shadow: 0.4 } }]),
    ] }; };

  // 10 Северное сияние в банке
  G[10] = () => ({ card: collage('aurora jar', 5.4, 6.2, [
    { c: '#a9c8d8', f: (g) => { rrect(g, -1.95, 0, 3.9, 4.55, 0.75); rrect(g, -1.3, 4.3, 2.6, 0.7, 0.12); rrect(g, -1.5, 4.85, 3.0, 0.72, 0.18); } },
    { c: '#d9eaf1', f: (g) => { rrect(g, -1.86, 0.08, 3.72, 4.4, 0.7); rrect(g, -1.22, 4.3, 2.44, 0.6, 0.1); }, o: { lip: 0.8, shadow: 0.4 } },
    { c: '#2c2f5e', f: (g) => rrect(g, -1.62, 0.3, 3.24, 3.95, 0.52), o: { lip: 0, shade: 1.2, shadow: 0 } },
    { c: '#58c9a6', f: (g) => wave(g, -1.6, 1.6, 3.35, 0.2, 0.55, 0.4), o: { lip: 0.7, shadow: 0.6, depth: 0.6 }, glow: 0.7 },
    { c: '#a6e3b0', f: (g) => wave(g, -1.6, 1.6, 2.75, 0.24, 0.42, 1.7), o: { lip: 0.7, shadow: 0.6, depth: 0.6 }, glow: 0.8 },
    { c: '#c98bd0', f: (g) => wave(g, -1.6, 1.6, 2.2, 0.2, 0.36, 3.1), o: { lip: 0.7, shadow: 0.6, depth: 0.6 }, glow: 0.6 },
    { c: '#fff6da', print: true, f: (g) => { for (const [x, y, r] of [[-1.1, 3.95, 0.13], [0.2, 4.0, 0.1], [1.15, 3.85, 0.12], [-0.4, 3.78, 0.07], [0.8, 3.98, 0.07]]) star(g, x, y, r, 4, 0.35); } },
    { c: C.firDark, f: (g) => { poly(g, [[-1.25, 0.7], [-0.45, 0.7], [-0.85, 1.85]]); poly(g, [[0.35, 0.65], [1.3, 0.65], [0.82, 2.0]]); poly(g, [[-0.4, 0.6], [0.2, 0.6], [-0.1, 1.4]]); }, o: { lip: 0.7, shadow: 0.7, depth: 0.6 } },
    { c: C.snowCard, f: (g) => { g.beginPath(); g.moveTo(-1.62, 0.3); g.lineTo(-1.62, 0.85); g.quadraticCurveTo(-0.6, 1.25, 0.2, 0.85); g.quadraticCurveTo(1.0, 0.6, 1.62, 0.95); g.lineTo(1.62, 0.3); g.closePath(); g.fill(); }, o: { shadow: 0.8, ...SN } },
    glint([[-1.74, 1.2], [-1.74, 3.6]], 0.11, 0.75), glint([[1.72, 0.9], [1.72, 1.6]], 0.09, 0.5),
    { c: C.kraft, f: (g) => rrect(g, -1.5, 4.88, 3.0, 0.66, 0.16), o: { lip: 1, shadow: 1.2 } },
    { c: rgba(C.kraftDark, 0.6), print: true, f: (g) => { for (let i = -4; i <= 4; i++) stroke(g, [[i * 0.32, 4.98], [i * 0.32, 5.44]], 0.05); } },
    ...bow(0.0, 4.55, 0.95),
    { c: C.cream, f: (g) => { g.save(); g.translate(1.55, 3.9); g.rotate(-0.5); rrect(g, -0.35, -0.75, 0.7, 1.0, 0.14); g.restore(); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.gold, print: true, f: (g) => star(g, 1.42, 3.72, 0.2, 5, 0.45) },
  ]), bits: [
    bit('star', 1.8, 1.8, [{ c: C.gold, f: (g) => star(g, 0, 0.85, 0.8, 5, 0.48) }, { c: C.goldLight, f: (g) => star(g, 0, 0.85, 0.4, 5, 0.48), o: { depth: 0.4 } }]),
    bit('aurora', 2.4, 1.5, [{ c: '#58c9a6', f: (g) => wave(g, -1.05, 1.05, 0.75, 0.24, 0.6, 0.4, 3) }, { c: '#a6e3b0', f: (g) => wave(g, -0.9, 0.9, 0.78, 0.2, 0.22, 0.4, 3), o: { depth: 0.4 } }]),
  ] });

  // 11 Коньки
  const shift = (parts, dx) => parts.map((p) => ({ ...p, f: (g, P) => { g.save(); g.translate(dx, 0); p.f(g, P); g.restore(); } }));
  G[11] = () => ({ card: collage('skate', 5.4, 6.2, shift([
    { c: sh(C.teal, -0.25), f: (g) => { rrect(g, -1.15, 2.2, 2.0, 3.0, 0.3); rrect(g, -1.15, 1.3, 3.5, 1.7, 0.75); rrect(g, -1.3, 4.5, 2.3, 0.85, 0.4); rrect(g, -1.5, 0.3, 4.0, 0.3, 0.12); rrect(g, -0.75, 0.4, 0.3, 1.0); rrect(g, 1.25, 0.4, 0.3, 1.0); rrect(g, -1.2, 0, 3.2, 0.45, 0.2); disc(g, 2.45, 0.75, 0.42); } },
    { c: C.gold, f: (g) => { rrect(g, -1.5, 0.32, 3.9, 0.26, 0.12); rrect(g, -0.72, 0.5, 0.26, 0.8); rrect(g, 1.27, 0.5, 0.26, 0.8); g.strokeStyle = g.fillStyle; g.lineWidth = 0.24; g.lineCap = 'round'; g.beginPath(); g.arc(2.3, 0.82, 0.38, -PI / 2, PI * 0.75); g.stroke(); }, o: { lip: 1, shadow: 1 } },
    { c: C.teal, f: (g) => { rrect(g, -1.1, 2.2, 1.9, 2.9, 0.28); rrect(g, -1.1, 1.38, 3.38, 1.56, 0.7); }, o: { lip: 1, shadow: 1.1 } },
    { c: sh(C.teal, 0.25), f: (g) => { ell(g, 1.45, 2.1, 0.62, 0.5, 0.2); rrect(g, -1.1, 1.38, 0.7, 1.0, 0.3); }, o: { lip: 0.6, shadow: 0.5, depth: 0.6 } },
    { c: C.kraftDark, f: (g) => rrect(g, -1.2, 1.2, 3.55, 0.3, 0.12), o: { lip: 0.6, shadow: 0.8 } },
    { c: C.cream, f: (g) => rrect(g, 0.05, 2.5, 0.75, 2.2, 0.2), o: { lip: 0.7, shadow: 0.6, depth: 0.6 } },
    { c: C.red, f: (g) => { g.strokeStyle = g.fillStyle; for (let i = 0; i < 4; i++) { const y = 2.7 + i * 0.5; stroke(g, [[0.1, y], [0.75, y + 0.34]], 0.11); stroke(g, [[0.75, y], [0.1, y + 0.34]], 0.11); } }, o: { depth: 0.5, shadow: 0.6 } },
    ...bow(0.45, 4.75, 0.8),
    { c: C.snowCard, f: (g) => { for (let i = 0; i < 6; i++) disc(g, -1.05 + i * 0.4, 4.95, 0.4); rrect(g, -1.3, 4.55, 2.3, 0.5, 0.25); }, o: { shadow: 1.2, ...SN } },
    { c: C.cream, print: true, f: (g) => { g.save(); g.translate(-0.45, 3.4); for (let i = 0; i < 6; i++) { g.rotate(PI / 3); stroke(g, [[0, 0], [0, 0.34]], 0.08); } g.restore(); } },
    snowBase(2.2, 0.3, 0.4),
  ], -0.4)), bits: [
    bit('ice star', 1.9, 1.9, [{ c: ICE, f: (g) => star(g, 0, 0.9, 0.85, 6, 0.42) }, { c: ICEL, f: (g) => star(g, 0, 0.9, 0.42, 6, 0.5), o: { depth: 0.4 } }]),
    bit('lace bow', 2.0, 1.6, [{ c: C.red, f: (g) => bowShape(g, 0, 1.05, 1.15) }, { c: C.redLight, f: (g) => disc(g, 0, 1.05, 0.2), o: { depth: 0.5 } }]),
  ] });

  // 12 Шапка Деда Мороза
  const santaHat = (g, k = 1) => { g.beginPath(); g.moveTo(-1.85 * k, 2.2); g.bezierCurveTo(-1.6 * k, 4.9, -0.2, 6.1, 1.0, 5.8); g.bezierCurveTo(1.9, 5.6, 2.25, 4.9, 2.1, 4.2); g.lineTo(1.5, 4.3); g.bezierCurveTo(1.45, 4.9, 1.0, 4.95, 0.85, 4.5); g.bezierCurveTo(0.95, 3.6, 1.6, 2.9, 1.85 * k, 2.2); g.closePath(); g.fill(); };
  G[12] = () => ({ card: collage('santa hat', 5.4, 6.4, [
    { c: C.redDark, f: (g) => { santaHat(g); rrect(g, -2.15, 1.25, 4.3, 1.2, 0.6); disc(g, 1.85, 3.85, 0.6); ell(g, -0.75, 0.7, 0.95, 0.5, 0.25); ell(g, 0.75, 0.7, 0.95, 0.5, -0.25); rrect(g, -1.0, 0, 2.0, 0.6, 0.2); } },
    { c: C.red, f: (g) => { g.save(); g.translate(0.04, 0.1); g.scale(0.95, 0.975); santaHat(g); g.restore(); }, o: { lip: 1, shadow: 0.6 } },
    { c: C.redLight, f: (g) => { g.beginPath(); g.moveTo(-1.2, 2.5); g.bezierCurveTo(-1.0, 4.2, -0.2, 5.2, 0.6, 5.3); g.bezierCurveTo(-0.2, 4.6, -0.4, 3.4, -0.3, 2.5); g.closePath(); g.fill(); }, o: { lip: 0.5, shadow: 0.3, depth: 0.6 } },
    { c: C.snowCard, f: (g) => { rrect(g, -2.15, 1.3, 4.3, 1.1, 0.55); for (let i = 0; i < 7; i++) disc(g, -1.8 + i * 0.6, 2.35, 0.34); }, o: { lip: 1, shadow: 1.4, ...SN } },
    { c: C.snowCard, f: (g) => { for (let i = 0; i < 8; i++) { const a = i / 8 * 6.283; disc(g, 1.85 + Math.cos(a) * 0.36, 3.85 + Math.sin(a) * 0.36, 0.26); } disc(g, 1.85, 3.85, 0.4); }, o: { lip: 1, shadow: 1.3, ...SN } },
    { c: rgba(C.snowShade, 0.7), print: true, f: (g) => { for (let i = 0; i < 9; i++) stroke(g, [[-1.75 + i * 0.44, 1.55], [-1.68 + i * 0.44, 1.95]], 0.07); } },
    { c: C.snowCard, f: (g) => { ell(g, -0.72, 0.72, 0.9, 0.44, 0.25); ell(g, 0.72, 0.72, 0.9, 0.44, -0.25); }, o: { lip: 1, shadow: 1.1, ...SN } },
    { c: C.pink, f: (g) => disc(g, 0, 1.02, 0.34), o: { lip: 0.8, shadow: 0.9 } },
    { c: C.gold, f: (g) => star(g, -0.9, 3.5, 0.3, 5, 0.45), o: { depth: 0.5, shadow: 0.6 } },
  ]), bits: [
    bit('moustache', 2.4, 1.4, [{ c: C.snowCard, f: (g) => { ell(g, -0.5, 0.65, 0.68, 0.36, 0.3); ell(g, 0.5, 0.65, 0.68, 0.36, -0.3); } }, { c: C.pink, f: (g) => disc(g, 0, 0.88, 0.22), o: { depth: 0.5 } }]),
    bit('snow pompom', 1.7, 1.7, [{ c: C.snowCard, f: (g) => { for (let i = 0; i < 8; i++) { const a = i / 8 * 6.283; disc(g, Math.cos(a) * 0.4, 0.8 + Math.sin(a) * 0.4, 0.28); } disc(g, 0, 0.8, 0.45); } }, { c: rgba(C.snowShade, 0.7), print: true, f: (g) => { g.lineWidth = 0.1; g.beginPath(); g.arc(0, 0.8, 0.4, PI * 1.6, PI * 2.2); g.stroke(); } }]),
  ] });

  // 13 Олень
  const DEER = '#a8724a', antler = (g, s) => { stroke(g, [[s * 0.75, 3.9], [s * 1.2, 4.9], [s * 1.25, 5.8]], 0.3); stroke(g, [[s * 1.15, 4.7], [s * 2.0, 5.2]], 0.26); stroke(g, [[s * 1.0, 4.4], [s * 0.45, 5.2]], 0.24); stroke(g, [[s * 1.22, 5.3], [s * 1.8, 5.9]], 0.22); };
  G[13] = () => ({ card: collage('reindeer', 5.4, 6.4, [
    { c: sh(DEER, -0.25), f: (g) => { ell(g, 0, 2.5, 1.62, 1.8); ell(g, -1.7, 3.5, 0.75, 0.4, -0.5); ell(g, 1.7, 3.5, 0.75, 0.4, 0.5); rrect(g, -1.2, 0, 2.4, 1.4, 0.3); g.strokeStyle = g.fillStyle; antler(g, 1); antler(g, -1); } },
    { c: C.kraftDark, f: (g) => { g.strokeStyle = g.fillStyle; antler(g, 1); antler(g, -1); }, o: { lip: 0.8, shadow: 0.4 } },
    { c: DEER, f: (g) => { ell(g, -1.7, 3.5, 0.68, 0.34, -0.5); ell(g, 1.7, 3.5, 0.68, 0.34, 0.5); rrect(g, -1.12, 0, 2.24, 1.4, 0.3); }, o: { lip: 0.8, shadow: 0.6 } },
    { c: C.pink, f: (g) => { ell(g, -1.7, 3.48, 0.4, 0.17, -0.5); ell(g, 1.7, 3.48, 0.4, 0.17, 0.5); }, o: { depth: 0.4, shadow: 0.3, lip: 0 } },
    { c: DEER, f: (g) => ell(g, 0, 2.52, 1.52, 1.7), o: { lip: 1, shadow: 1.2 } },
    { c: '#e4c8a2', f: (g) => ell(g, 0, 1.78, 1.08, 0.82), o: { lip: 0.8, shadow: 0.7 } },
    { c: '#e4c8a2', print: true, f: (g) => { for (const [x, y] of [[-0.7, 3.75], [-0.35, 3.95], [0.4, 3.9], [0.75, 3.7]]) disc(g, x, y, 0.09); } },
    { c: C.red, f: (g) => disc(g, 0, 2.1, 0.44), o: { lip: 1, shadow: 1.1 }, glow: 0.5 },
    glint([[-0.2, 2.2], [-0.05, 2.34]], 0.11, 0.8),
    eyes(0, 2.95, 1.25, 0.62), smile(0, 1.62, 1.1), cheeks(0, 2.5, 1.2, 0.95),
    { c: C.fir, f: (g) => { rrect(g, -1.3, 0.6, 2.6, 0.52, 0.24); rrect(g, 0.5, 0, 0.55, 0.9, 0.1); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.gold, print: true, f: (g) => { for (let i = -2; i <= 2; i++) g.fillRect(i * 0.5 - 0.07, 0.64, 0.14, 0.44); } },
  ]), bits: [
    bit('antler', 2.0, 2.4, [{ c: C.kraftDark, f: (g) => { g.strokeStyle = g.fillStyle; stroke(g, [[-0.2, 0.2], [0.1, 1.2], [0.1, 2.1]], 0.3); stroke(g, [[0.05, 1.0], [0.75, 1.5]], 0.26); stroke(g, [[-0.05, 0.7], [-0.6, 1.4]], 0.24); } }]),
    bit('red nose', 1.6, 1.6, [{ c: C.red, f: (g) => disc(g, 0, 0.75, 0.65) }, { c: C.redLight, f: (g) => ell(g, -0.18, 0.95, 0.24, 0.18, 0.4), o: { depth: 0.4 } }]),
  ] });

  // 14 Подарок
  G[14] = () => ({ card: collage('gift box', 5.4, 6.2, [
    { c: C.redDark, f: (g) => { rrect(g, -1.95, 0, 3.9, 3.1, 0.14); rrect(g, -2.15, 2.85, 4.3, 0.95, 0.16); bowShape(g, 0, 4.55, 2.5); disc(g, 0, 4.4, 0.6); } },
    { c: C.red, f: (g) => rrect(g, -1.88, 0.06, 3.76, 2.9, 0.12), o: { lip: 0.8, shadow: 0.5 } },
    { c: C.cream, f: (g) => { for (let r = 0; r < 4; r++) for (let i = 0; i < 5; i++) { const x = -1.5 + i * 0.75 + (r % 2) * 0.37, y = 0.45 + r * 0.66; if (Math.abs(x) < 0.55 || x > 1.75) continue; star(g, x, y, 0.15, 5, 0.45); } }, o: { depth: 0.4, shadow: 0.5 } },
    { c: C.red, f: (g) => rrect(g, -2.12, 2.88, 4.24, 0.9, 0.15), o: { lip: 1, shadow: 1.3 } },
    { c: C.gold, f: (g) => { rrect(g, -0.4, 0, 0.8, 3.78); }, o: { lip: 0.8, shadow: 0.9, depth: 0.7 } },
    { c: rgba(C.goldLight, 0.9), print: true, f: (g) => stroke(g, [[-0.14, 0.2], [-0.14, 3.6]], 0.1) },
    { c: C.gold, f: (g) => bowShape(g, 0, 4.55, 2.4), o: { lip: 1, shadow: 1.4 } },
    { c: sh(C.gold, -0.2), f: (g) => { ell(g, -1.0, 4.55, 0.5, 0.26, 0.45); ell(g, 1.0, 4.55, 0.5, 0.26, -0.45); }, o: { lip: 0, shadow: 0.2, depth: 0.5 } },
    { c: C.goldLight, f: (g) => disc(g, 0, 4.5, 0.42), o: { lip: 1, shadow: 1 } },
    { c: C.cream, f: (g) => { g.save(); g.translate(1.15, 2.2); g.rotate(0.3); heart(g, 0, 0, 0.5); g.restore(); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.red, print: true, f: (g) => heart(g, 1.13, 2.2, 0.2) },
    snowBase(2.2, 0.28),
  ]), bits: [
    bit('gold bow', 3.0, 2.3, [{ c: C.gold, f: (g) => bowShape(g, 0, 1.25, 1.5) }, { c: C.goldLight, f: (g) => disc(g, 0, 1.25, 0.26), o: { depth: 0.5 } }]),
    bit('ribbon curl', 2.0, 1.9, [{ c: C.red, f: (g) => { g.strokeStyle = g.fillStyle; g.lineWidth = 0.3; g.lineCap = 'round'; g.beginPath(); g.arc(0, 0.95, 0.65, 0.4, PI * 1.7); g.stroke(); g.beginPath(); g.arc(0.2, 0.9, 0.28, PI * 1.2, PI * 2.6); g.stroke(); } }]),
  ] });

  // 15 Какао
  const COCOA = '#7b4a36';
  G[15] = () => ({ card: collage('cocoa', 5.4, 6.4, [
    { c: C.redDark, f: (g) => { rrect(g, -1.7, 0.3, 3.4, 3.4, 0.55); rrect(g, -2.2, 0, 4.4, 0.5, 0.22); g.strokeStyle = g.fillStyle; g.lineWidth = 0.5; g.beginPath(); g.arc(1.5, 2.0, 0.8, -PI / 2, PI / 2); g.stroke(); ell(g, 0, 3.6, 1.7, 0.5);
        blade(g, [-0.55, 3.9], [-1.3, 4.9], [-0.5, 6.0], 0.6, { root: 0.6 }); blade(g, [0.6, 3.9], [1.3, 4.7], [0.55, 5.6], 0.55, { root: 0.6 }); rrect(g, -0.9, 3.5, 1.9, 0.8, 0.2); } },
    { c: '#f1ecf2', f: (g) => { blade(g, [-0.55, 3.9], [-1.25, 4.9], [-0.5, 5.9], 0.46, { root: 0.6 }); blade(g, [0.6, 3.9], [1.25, 4.7], [0.55, 5.5], 0.42, { root: 0.6 }); }, o: { lip: 0.8, shadow: 0.6, ...SN } },
    { c: C.cream, f: (g) => rrect(g, -2.2, 0.04, 4.4, 0.44, 0.22), o: { lip: 1, shadow: 1 } },
    { c: C.red, f: (g) => { g.strokeStyle = g.fillStyle; g.lineWidth = 0.38; g.beginPath(); g.arc(1.5, 2.0, 0.8, -PI / 2, PI / 2); g.stroke(); }, o: { lip: 1, shadow: 1 } },
    { c: C.red, f: (g) => rrect(g, -1.62, 0.4, 3.24, 3.2, 0.5), o: { lip: 1, shadow: 1.2 } },
    { c: C.cream, f: (g) => { g.strokeStyle = g.fillStyle; const z = []; for (let i = 0; i <= 10; i++) z.push([-1.5 + i * 0.3, 0.8 + (i % 2) * 0.3]); stroke(g, z, 0.12); }, o: { depth: 0.4, shadow: 0.5 } },
    { c: C.cream, f: (g) => ell(g, 0, 3.6, 1.62, 0.42), o: { lip: 1, shadow: 0.8 } },
    { c: COCOA, f: (g) => ell(g, 0, 3.6, 1.42, 0.3), o: { lip: 0, shade: 1.2, shadow: 0 } },
    { c: '#fbf4ea', f: (g) => { g.save(); g.translate(-0.5, 3.82); g.rotate(0.2); rrect(g, -0.36, -0.3, 0.72, 0.6, 0.16); g.restore(); g.save(); g.translate(0.4, 3.9); g.rotate(-0.25); rrect(g, -0.34, -0.28, 0.68, 0.56, 0.16); g.restore(); rrect(g, -0.2, 3.5, 0.6, 0.42, 0.14); }, o: { lip: 1, shadow: 1.1 } },
    eyes(0, 2.3, 1.2, 0.55), smile(0, 2.2, 1.2, C.ink), cheeks(0, 1.95, 1.2, 0.95),
    glint([[-1.3, 1.5], [-1.3, 3.0]], 0.14, 0.5),
  ]), bits: [
    bit('marshmallow', 1.7, 1.6, [{ c: '#fbf4ea', f: (g) => rrect(g, -0.6, 0.2, 1.2, 1.05, 0.3) }, { c: C.pink, print: true, f: (g) => { ell(g, -0.3, 0.55, 0.14, 0.08); ell(g, 0.3, 0.55, 0.14, 0.08); } }, { c: C.ink, print: true, f: (g) => { disc(g, -0.2, 0.75, 0.07); disc(g, 0.2, 0.75, 0.07); } }]),
    bit('steam', 1.6, 2.3, [{ c: '#f1ecf2', f: (g) => { blade(g, [0, 0.2], [-0.8, 0.9], [0.1, 1.3], 0.5, { root: 0.6 }); blade(g, [0.1, 1.2], [0.8, 1.6], [0.05, 2.1], 0.42, { root: 0.8 }); } }]),
  ] });

  // 16 Снежный шар
  G[16] = () => ({ card: collage('snow globe', 5.4, 6.4, [
    { c: '#9fc0d6', f: (g) => { disc(g, 0, 3.45, 2.3); poly(g, [[-1.85, 0], [1.85, 0], [1.45, 1.35], [-1.45, 1.35]]); } },
    { c: '#a9d2ea', f: (g) => disc(g, 0, 3.45, 2.14), o: { lip: 0.8, shadow: 0.4 } },
    { c: '#c3e2f2', f: (g) => ell(g, -0.5, 4.2, 1.3, 0.9, 0.5), o: { lip: 0, shadow: 0, shade: 0, alpha: 0.6 } },
    { c: C.firDark, f: (g) => { poly(g, [[-1.5, 2.2], [-0.5, 2.2], [-1.0, 3.3]]); poly(g, [[-1.38, 2.8], [-0.62, 2.8], [-1.0, 3.75]]); }, o: { lip: 0.8, shadow: 0.8, depth: 0.7 } },
    { c: C.red, f: (g) => { rrect(g, -0.15, 2.2, 1.25, 0.95, 0.05); }, o: { lip: 0.8, shadow: 0.8, depth: 0.7 } },
    { c: C.cream, f: (g) => { rrect(g, 0.32, 2.2, 0.32, 0.55, 0.12); }, o: { depth: 0.4, shadow: 0.4 }, glow: 0.4 },
    { c: C.snowCard, f: (g) => { poly(g, [[-0.4, 3.08], [1.35, 3.08], [0.47, 3.95]]); }, o: { lip: 0.8, shadow: 1, depth: 0.7, ...SN } },
    { c: C.snowCard, f: (g) => { g.beginPath(); g.arc(0, 3.45, 2.14, PI + 0.52, 2 * PI - 0.52); g.quadraticCurveTo(0.6, 2.75, 0, 2.5); g.quadraticCurveTo(-0.9, 2.2, -1.86, 2.4); g.closePath(); g.fill(); }, o: { lip: 0.8, shadow: 0.9, ...SN } },
    { c: '#fbfbff', print: true, f: (g) => { const r = P2.rng(6); for (let k = 0; k < 26; k++) { const a = r() * 6.283, d = Math.sqrt(r()) * 1.9; if (Math.sin(a) * d < -0.6) continue; disc(g, Math.cos(a) * d, 3.45 + Math.sin(a) * d, 0.06 + r() * 0.05); } } },
    { c: rgba('#ffffff', 0.75), print: true, f: (g) => { g.lineWidth = 0.17; g.lineCap = 'round'; g.beginPath(); g.arc(0, 3.45, 1.8, PI * 0.62, PI * 0.9); g.stroke(); disc(g, -1.1, 4.95, 0.1); } },
    { c: C.red, f: (g) => poly(g, [[-1.8, 0], [1.8, 0], [1.42, 1.3], [-1.42, 1.3]]), o: { lip: 1, shadow: 1.3 } },
    { c: C.redDark, f: (g) => rrect(g, -1.55, 1.05, 3.1, 0.3, 0.12), o: { lip: 0.6, shadow: 0.6 } },
    { c: C.gold, f: (g) => rrect(g, -0.8, 0.3, 1.6, 0.48, 0.14), o: { lip: 0.8, shadow: 0.8, depth: 0.6 } },
    { c: C.redDark, print: true, f: (g) => star(g, 0, 0.54, 0.17, 5, 0.45) },
  ]), bits: [
    bit('tiny house', 1.8, 1.9, [{ c: C.red, f: (g) => { rrect(g, -0.6, 0.15, 1.2, 0.9, 0.06); poly(g, [[-0.85, 0.95], [0.85, 0.95], [0, 1.75]]); } }, { c: C.snowCard, f: (g) => poly(g, [[-0.82, 0.98], [0.82, 0.98], [0, 1.72]]), o: { depth: 0.5, ...SN } }, { c: C.goldLight, print: true, f: (g) => rrect(g, -0.15, 0.15, 0.3, 0.5, 0.1) }]),
    bit('snow dots', 1.8, 1.6, [{ c: C.snowCard, f: (g) => { disc(g, -0.4, 0.6, 0.42); disc(g, 0.3, 0.85, 0.36); disc(g, 0.25, 0.4, 0.28); } }]),
  ] });

  // 17 Бенгальский огонь
  const rays = (g, x, y, n, R0, R1, lw, tip) => { g.strokeStyle = g.fillStyle; for (let i = 0; i < n; i++) { const a = PI / 2 + i * 2 * PI / n, R = i % 2 ? R1 : R0; stroke(g, [[x, y], [x + Math.cos(a) * R, y + Math.sin(a) * R]], lw); if (tip) star(g, x + Math.cos(a) * R, y + Math.sin(a) * R, tip * (i % 2 ? 0.7 : 1), 4, 0.35, a); } };
  G[17] = () => ({ card: collage('sparkler', 5.2, 6.4, [
    { c: sh(C.gold, -0.15), f: (g) => { rays(g, -0.1, 3.9, 12, 2.0, 1.45, 0.3, 0.42); disc(g, -0.1, 3.9, 0.95); g.strokeStyle = g.fillStyle; stroke(g, [[0.5, 0.1], [-0.1, 3.9]], 0.3); rrect(g, -0.9, 0, 2.4, 0.5, 0.2); } },
    { c: C.kraftDark, f: (g) => { g.strokeStyle = g.fillStyle; stroke(g, [[0.5, 0.1], [0.02, 3.1]], 0.17); }, o: { lip: 0.6, shadow: 0.8 } },
    { c: C.gold, f: (g) => rays(g, -0.1, 3.9, 12, 1.98, 1.43, 0.2, 0.38), o: { lip: 0.9, shadow: 0.9 }, glow: 0.6 },
    { c: C.goldLight, f: (g) => star(g, -0.1, 3.9, 1.25, 12, 0.5), o: { lip: 0.8, shadow: 1.0 }, glow: 0.8 },
    { c: '#fff6da', f: (g) => star(g, -0.1, 3.9, 0.7, 8, 0.45), o: { lip: 0, shadow: 0.6, depth: 0.6 }, glow: 1 },
    { c: ORANGE, print: true, f: (g) => { for (let i = 0; i < 12; i++) { const a = PI / 2 + (i + 0.5) * PI / 6; disc(g, -0.1 + Math.cos(a) * 1.02, 3.9 + Math.sin(a) * 1.02, 0.07); } } },
    snowBase(1.5, 0.45, 0.35),
    { c: C.gold, f: (g) => { star(g, -0.5, 0.62, 0.22, 4, 0.35); star(g, 1.2, 0.5, 0.17, 4, 0.35); }, o: { depth: 0.4, shadow: 0.5 } },
  ]), bits: [
    bit('spark burst', 2.0, 2.0, [{ c: C.gold, f: (g) => { rays(g, 0, 0.95, 8, 0.8, 0.55, 0.2, 0); disc(g, 0, 0.95, 0.3); } }, { c: '#fff6da', f: (g) => disc(g, 0, 0.95, 0.17), o: { depth: 0.4 } }]),
    bit('glint', 1.5, 1.5, [{ c: '#fff6da', f: (g) => star(g, 0, 0.7, 0.62, 4, 0.3) }, { c: C.goldLight, f: (g) => disc(g, 0, 0.7, 0.14), o: { depth: 0.3 } }]),
  ] });

  // 18 Санки
  G[18] = () => ({ card: collage('sled', 5.6, 6.0, [
    { c: '#c3cce6', f: (g) => { g.strokeStyle = g.fillStyle; g.lineWidth = 0.42; g.lineCap = 'round'; g.beginPath(); g.moveTo(-2.1, 0.75); g.lineTo(1.35, 0.75); g.quadraticCurveTo(2.35, 0.75, 2.2, 1.75); g.stroke();
        for (const x of [-1.6, -0.3, 1.0]) rrect(g, x - 0.17, 0.75, 0.34, 0.9); rrect(g, -2.1, 1.5, 3.9, 0.6, 0.2); rrect(g, -1.7, 2.0, 1.8, 1.6, 0.14); ell(g, 0.75, 2.75, 0.85, 1.0); ell(g, 0.75, 3.85, 0.5, 0.3); rrect(g, -1.8, 0, 3.6, 0.8, 0.2); bowShape(g, -0.8, 3.75, 1.2); } },
    { c: C.red, f: (g) => { g.strokeStyle = g.fillStyle; g.lineWidth = 0.28; g.lineCap = 'round'; g.beginPath(); g.moveTo(-2.1, 0.75); g.lineTo(1.35, 0.75); g.quadraticCurveTo(2.35, 0.75, 2.2, 1.75); g.stroke(); for (const x of [-1.6, -0.3, 1.0]) rrect(g, x - 0.12, 0.75, 0.24, 0.85); }, o: { lip: 1, shadow: 0.8 } },
    { c: C.kraft, f: (g) => rrect(g, -2.05, 1.52, 3.8, 0.54, 0.18), o: { lip: 1, shadow: 1.2 } },
    { c: rgba(C.kraftDark, 0.6), print: true, f: (g) => { stroke(g, [[-1.9, 1.8], [1.6, 1.8]], 0.05); for (const x of [-0.8, 0.45]) stroke(g, [[x, 1.56], [x, 2.02]], 0.05); } },
    { c: C.kraftLight, f: (g) => { ell(g, 0.75, 2.75, 0.8, 0.95); ell(g, 0.75, 3.85, 0.45, 0.26); }, o: { lip: 1, shadow: 1.1 } },
    { c: C.red, f: (g) => rrect(g, 0.35, 3.52, 0.8, 0.2, 0.1), o: { depth: 0.5, shadow: 0.6 } },
    { c: rgba(C.kraftDark, 0.5), print: true, f: (g) => { stroke(g, [[0.4, 2.2], [0.5, 3.3]], 0.05); stroke(g, [[1.1, 2.2], [1.0, 3.3]], 0.05); } },
    { c: C.fir, f: (g) => rrect(g, -1.65, 2.04, 1.7, 1.5, 0.12), o: { lip: 1, shadow: 1.2 } },
    { c: C.gold, f: (g) => { rrect(g, -0.98, 2.04, 0.36, 1.5); rrect(g, -1.65, 2.62, 1.7, 0.32); }, o: { lip: 0.7, shadow: 0.6, depth: 0.6 } },
    ...bow(-0.8, 3.75, 1.1, C.gold, C.goldLight),
    { c: C.gold, f: (g) => { g.strokeStyle = g.fillStyle; g.lineWidth = 0.1; g.beginPath(); g.moveTo(2.2, 1.7); g.quadraticCurveTo(2.5, 2.6, 1.75, 2.05); g.stroke(); }, o: { depth: 0.4, shadow: 0.5 } },
    snowBase(2.5, 0.42),
  ]), bits: [
    bit('snowball', 1.6, 1.6, [{ c: C.snowCard, f: (g) => disc(g, 0, 0.75, 0.66) }, { c: rgba(C.snowShade, 0.7), print: true, f: (g) => { g.lineWidth = 0.14; g.beginPath(); g.arc(0, 0.75, 0.42, PI * 1.6, PI * 2.2); g.stroke(); } }]),
    bit('mini gift', 1.7, 1.8, [{ c: C.fir, f: (g) => { rrect(g, -0.6, 0.1, 1.2, 1.0, 0.08); bowShape(g, 0, 1.35, 0.7); } }, { c: C.gold, f: (g) => { rrect(g, -0.13, 0.1, 0.26, 1.0); bowShape(g, 0, 1.35, 0.66); }, o: { depth: 0.5 } }]),
  ] });

  // 19 Шишка
  G[19] = () => { const cy = 2.75, ry = 2.25, rx = 1.5, rows = []; for (let y = 4.5, k = 0; y > 0.75; y -= 0.5, k++) { const t = (y - cy) / ry, w = rx * Math.sqrt(Math.max(0.02, 1 - t * t)) * (t < 0 ? 1 + t * 0.25 : 1), n = Math.max(1, Math.round(w / 0.33) + (k % 2)); rows.push({ y, k, xs: Array.from({ length: n }, (_, i) => n === 1 ? 0 : -w + 0.28 + (2 * w - 0.56) * i / (n - 1)) }); }
    const tones = ['#9a6a42', '#b3804f', '#8a5c3a'];
    return { card: collage('pine cone', 5.2, 6.4, [
      { c: '#6f4a30', f: (g) => { ell(g, 0, cy - 0.1, rx + 0.02, ry + 0.25); rrect(g, -0.2, 4.5, 0.4, 0.8, 0.1); leaf(g, 0, 5.0, 1.9, 0.5, 0.2); leaf(g, 0, 5.0, 1.8, 0.95, 0.2); leaf(g, 0, 5.0, 1.9, PI - 0.5, 0.2); leaf(g, 0, 5.0, 1.8, PI - 0.95, 0.2); bowShape(g, 0, 4.85, 1.0); rrect(g, -0.9, 0, 1.8, 0.6, 0.2); } },
      { c: C.fir, f: (g) => { leaf(g, 0, 5.0, 1.85, 0.5, 0.17); leaf(g, 0, 5.0, 1.85, PI - 0.5, 0.17); }, o: { lip: 0.9, shadow: 0.9 } },
      { c: C.firLight, f: (g) => { leaf(g, 0, 5.0, 1.75, 0.95, 0.17); leaf(g, 0, 5.0, 1.75, PI - 0.95, 0.17); }, o: { lip: 0.9, shadow: 0.9 } },
      ...[...rows].reverse().flatMap((r) => [0, 1].map((par) => ({ c: tones[(r.k + par * 2) % 3], f: (g) => { r.xs.forEach((x, ix) => { if (ix % 2 !== par) return; g.beginPath(); g.moveTo(x - 0.34, r.y + 0.42); g.bezierCurveTo(x - 0.66, r.y + 0.05, x - 0.3, r.y - 0.4, x, r.y - 0.5); g.bezierCurveTo(x + 0.3, r.y - 0.4, x + 0.66, r.y + 0.05, x + 0.34, r.y + 0.42); g.closePath(); g.fill(); }); }, o: { lip: 1.1, shadow: 1.5, depth: 0.9 } }))),
      { c: C.snowCard, print: true, f: (g) => { for (const r of rows) for (const x of r.xs) ell(g, x, r.y - 0.38, 0.15, 0.07); } },
      ...bow(0, 4.85, 0.95),
      snowBase(1.5, 0.4),
    ], { speck: 0.2 }), bits: [
      bit('scale', 1.6, 1.7, [{ c: '#9a6a42', f: (g) => { g.beginPath(); g.moveTo(-0.6, 1.4); g.quadraticCurveTo(-0.7, 0.3, 0, 0.15); g.quadraticCurveTo(0.7, 0.3, 0.6, 1.4); g.closePath(); g.fill(); } }, { c: C.snowCard, f: (g) => ell(g, 0, 0.36, 0.36, 0.14), o: { depth: 0.4, ...SN } }]),
      bit('needles', 2.2, 1.8, [{ c: C.fir, f: (g) => { leaf(g, -0.8, 0.25, 1.7, 0.45, 0.2); leaf(g, -0.8, 0.25, 1.5, 0.9, 0.2); leaf(g, -0.8, 0.25, 1.5, 0.05, 0.2); } }, { c: C.firLight, f: (g) => leaf(g, -0.8, 0.25, 1.3, 0.45, 0.12), o: { depth: 0.4 } }]),
    ] }; };

  // 20 Ёлочный шар
  G[20] = () => { const inBall = (g, fn) => { g.save(); g.beginPath(); g.arc(0, 2.6, 2.02, 0, 7); g.clip(); fn(); g.restore(); };
    return { card: collage('bauble', 5.2, 6.4, [
      { c: C.redDark, f: (g) => { disc(g, 0, 2.6, 2.15); rrect(g, -0.5, 4.55, 1.0, 0.65, 0.12); disc(g, 0, 5.5, 0.48); rrect(g, -1.1, 0, 2.2, 0.7, 0.2); } },
      { c: C.gold, f: (g) => { g.strokeStyle = g.fillStyle; g.lineWidth = 0.16; g.beginPath(); g.arc(0, 5.5, 0.36, 0, 7); g.stroke(); }, o: { lip: 0.8, shadow: 0.6 } },
      { c: C.red, f: (g) => disc(g, 0, 2.6, 2.04), o: { lip: 1, shadow: 0.6 } },
      { c: C.cream, f: (g) => inBall(g, () => rrect(g, -2.2, 2.05, 4.4, 1.15)), o: { lip: 0.8, shadow: 0.9, depth: 0.7 } },
      { c: C.fir, f: (g) => inBall(g, () => { for (let i = -4; i <= 4; i++) poly(g, [[i * 0.52 - 0.26, 2.14], [i * 0.52 + 0.26, 2.14], [i * 0.52, 2.72]]); }), o: { lip: 0.6, shadow: 0.5, depth: 0.5 } },
      { c: C.red, f: (g) => { for (let i = -3; i <= 4; i++) disc(g, i * 0.52 - 0.26, 2.92, 0.11); }, o: { depth: 0.4, shadow: 0.4 } },
      { c: C.gold, f: (g) => inBall(g, () => { rrect(g, -2.2, 1.86, 4.4, 0.16); rrect(g, -2.2, 3.22, 4.4, 0.16); for (let i = -3; i <= 3; i++) { star(g, i * 0.6, 3.82, 0.17, 5, 0.45); disc(g, i * 0.55 + 0.27, 1.38, 0.1); } }), o: { depth: 0.5, shadow: 0.6 } },
      glint([[-1.5, 3.4], [-1.2, 3.95], [-0.75, 4.3]], 0.17, 0.7),
      { c: C.gold, f: (g) => rrect(g, -0.5, 4.5, 1.0, 0.62, 0.12), o: { lip: 1, shadow: 1.2 } },
      { c: rgba(sh(C.gold, -0.35), 0.7), print: true, f: (g) => { for (const x of [-0.25, 0, 0.25]) stroke(g, [[x, 4.6], [x, 5.02]], 0.05); } },
      snowBase(1.6, 0.48),
    ]), bits: [
      bit('mini bauble', 1.6, 2.0, [{ c: C.sky, f: (g) => { disc(g, 0, 0.75, 0.66); rrect(g, -0.18, 1.3, 0.36, 0.36, 0.06); } }, { c: C.gold, f: (g) => rrect(g, -0.18, 1.32, 0.36, 0.32, 0.06), o: { depth: 0.4 } }, { c: C.cream, f: (g) => star(g, 0, 0.75, 0.3, 5, 0.45), o: { depth: 0.4 } }]),
      bit('beads', 2.3, 1.3, [{ c: C.gold, f: (g) => { disc(g, -0.7, 0.55, 0.36); disc(g, 0, 0.75, 0.36); disc(g, 0.7, 0.55, 0.36); } }, { c: C.goldLight, f: (g) => { disc(g, -0.78, 0.64, 0.14); disc(g, -0.08, 0.84, 0.14); disc(g, 0.62, 0.64, 0.14); }, o: { depth: 0.3 } }]),
    ] }; };

  // 21 Сосулька (сосульки на окошке)
  const ICI = [[-1.1, 2.3, 0.36], [-0.38, 1.3, 0.3], [0.42, 3.0, 0.4], [1.15, 1.7, 0.32]];
  G[21] = () => ({ card: collage('icicles', 5.4, 6.4, [
    { c: C.kraftDark, f: (g) => { rrect(g, -2.0, 0, 4.0, 5.2, 0.2); rrect(g, -2.35, 4.75, 4.7, 0.7, 0.2); for (let i = 0; i < 6; i++) disc(g, -1.9 + i * 0.76, 5.45, 0.5); rrect(g, -2.3, 0.2, 4.6, 0.55, 0.2); } },
    { c: C.kraft, f: (g) => rrect(g, -1.95, 0.05, 3.9, 5.0, 0.18), o: { lip: 0.8, shadow: 0.5 } },
    { c: '#2c2f5e', f: (g) => rrect(g, -1.55, 0.7, 3.1, 4.15, 0.1), o: { lip: 0, shade: 1.3, shadow: 0 } },
    { c: '#fff6da', print: true, f: (g) => { for (const [x, y, r] of [[-1.15, 1.5, 0.12], [1.05, 4.3, 0.1], [-0.3, 0.95, 0.08], [1.2, 1.1, 0.1], [-1.2, 3.9, 0.07]]) star(g, x, y, r, 4, 0.35); disc(g, 0.95, 2.2, 0.0); } },
    { c: C.goldLight, f: (g) => { g.beginPath(); g.arc(-0.9, 1.45, 0.55, PI * 0.5, PI * 1.5); g.arc(-0.65, 1.45, 0.45, PI * 1.5, PI * 0.5, true); g.fill(); }, o: { depth: 0.4, shadow: 0.4 }, glow: 0.5 },
    { c: ICE, f: (g) => { for (const [x, L, w] of ICI) { poly(g, [[x - w, 4.95], [x + w, 4.95], [x + w * 0.5, 4.95 - L * 0.55], [x, 4.95 - L], [x - w * 0.5, 4.95 - L * 0.55]]); } }, o: { lip: 1, shadow: 1.2 } },
    { c: ICEL, f: (g) => { for (const [x, L, w] of ICI) poly(g, [[x - w * 0.6, 4.95], [x - w * 0.05, 4.95], [x - w * 0.1, 4.95 - L * 0.8]]); }, o: { lip: 0, shadow: 0.2, depth: 0.5 } },
    { c: ICEL, f: (g) => { ell(g, 0.42, 1.5, 0.13, 0.2); }, o: { depth: 0.4, shadow: 0.5 } },
    { c: C.ink, print: true, f: (g) => { disc(g, 0.27, 4.15, 0.07); disc(g, 0.57, 4.15, 0.07); g.lineWidth = 0.06; g.beginPath(); g.arc(0.42, 4.05, 0.13, PI * 1.2, PI * 1.8); g.stroke(); } },
    { c: C.kraftDark, f: (g) => rrect(g, -2.3, 4.78, 4.6, 0.42, 0.16), o: { lip: 0.8, shadow: 1.2 } },
    { c: C.snowCard, f: (g) => { for (let i = 0; i < 6; i++) disc(g, -1.9 + i * 0.76, 5.42, 0.46); rrect(g, -2.3, 5.0, 4.6, 0.45, 0.2); }, o: { lip: 1, shadow: 1.2, ...SN } },
    { c: C.cream, f: (g) => rrect(g, -2.3, 0.22, 4.6, 0.5, 0.18), o: { lip: 1, shadow: 1.1 } },
    { c: C.snowCard, f: (g) => { snowCap(g, -2.2, 2.2, 0.62, 0.28, 6, 0.4); }, o: { shadow: 0.8, ...SN } },
  ]), bits: [
    bit('drop', 1.4, 1.8, [{ c: ICE, f: (g) => { disc(g, 0, 0.6, 0.5); poly(g, [[-0.42, 0.85], [0.42, 0.85], [0, 1.65]]); } }, { c: ICEL, f: (g) => ell(g, -0.15, 0.65, 0.15, 0.24), o: { depth: 0.4 } }]),
    bit('ice shard', 1.5, 2.2, [{ c: ICE, f: (g) => poly(g, [[-0.45, 2.0], [0.45, 2.0], [0.25, 1.0], [0, 0.15], [-0.25, 1.0]]) }, { c: ICEL, f: (g) => poly(g, [[-0.3, 1.95], [0, 1.95], [-0.05, 0.6]]), o: { depth: 0.4 } }]),
  ] });

  // 22 Гирлянда
  const BC = [C.red, C.gold, C.sky, C.firLight, ORANGE, C.pink, C.gold, C.red];
  const bulbAt = (i) => { const a = PI / 2 + i * 2 * PI / 8 + 0.2; return [Math.cos(a) * 1.45, 3.15 + Math.sin(a) * 1.45, a]; };
  const bulb = (g, x, y, a, s, part) => { g.save(); g.translate(x, y); g.rotate(a - PI / 2); if (part !== 'glass') rrect(g, -0.17 * s, -0.12 * s, 0.34 * s, 0.34 * s, 0.05 * s); if (part !== 'cap') { g.beginPath(); g.moveTo(-0.2 * s, 0.18 * s); g.bezierCurveTo(-0.62 * s, 0.6 * s, -0.4 * s, 1.25 * s, 0, 1.25 * s); g.bezierCurveTo(0.4 * s, 1.25 * s, 0.62 * s, 0.6 * s, 0.2 * s, 0.18 * s); g.closePath(); g.fill(); } g.restore(); };
  G[22] = () => ({ card: collage('garland', 5.4, 6.4, [
    { c: '#23254c', f: (g) => { disc(g, 0, 3.15, 2.45); rrect(g, -0.5, 0, 1.0, 1.2, 0.1); rrect(g, -1.4, 0, 2.8, 0.5, 0.2); } },
    { c: '#2c2f5e', f: (g) => disc(g, 0, 3.15, 2.28), o: { lip: 0.6, shadow: 0.5 } },
    { c: '#fff6da', print: true, f: (g) => { for (const [x, y, r] of [[0, 3.2, 0.2], [-0.5, 2.7, 0.09], [0.55, 3.6, 0.1], [0.4, 2.6, 0.07], [-0.45, 3.75, 0.08]]) star(g, x, y, r, 4, 0.35); } },
    { c: C.firLight, f: (g) => { g.strokeStyle = g.fillStyle; g.lineWidth = 0.13; g.beginPath(); g.arc(0, 3.15, 1.45, 0, 7); g.stroke(); stroke(g, [[0.25, 1.72], [0.6, 1.2], [0.2, 0.75]], 0.13); }, o: { lip: 0.6, shadow: 0.8, depth: 0.6 } },
    { c: C.firDark, f: (g) => { for (let i = 0; i < 8; i++) bulb(g, ...bulbAt(i), 0.78, 'cap'); rrect(g, 0.02, 0.5, 0.36, 0.5, 0.08); }, o: { lip: 0.6, shadow: 0.7, depth: 0.6 } },
    { c: C.red, f: (g) => { for (let i = 0; i < 8; i++) { g.fillStyle = BC[i]; bulb(g, ...bulbAt(i), 0.78, 'glass'); } }, o: { lip: 1, shadow: 1.2 }, glow: 0.75 },
    { c: rgba('#fffaf0', 0.75), print: true, f: (g) => { for (let i = 0; i < 8; i++) { const [x, y, a] = bulbAt(i); ell(g, x + Math.cos(a) * 0.55 - 0.1, y + Math.sin(a) * 0.55 + 0.1, 0.08, 0.15, a); } } },
    snowBase(1.4, 0.4),
  ], { speck: 0.08 }), bits: [
    bit('red bulb', 1.5, 2.0, [{ c: C.firDark, f: (g) => bulb(g, 0, 1.75, -PI / 2, 1.15, 'all') }, { c: C.red, f: (g) => bulb(g, 0, 1.75, -PI / 2, 1.15, 'glass'), o: { depth: 0.5 } }, { c: rgba('#fffaf0', 0.8), print: true, f: (g) => ell(g, -0.18, 0.95, 0.09, 0.2, 0.2) }]),
    bit('gold bulb', 1.5, 2.0, [{ c: C.firDark, f: (g) => bulb(g, 0, 1.75, -PI / 2, 1.15, 'all') }, { c: C.gold, f: (g) => bulb(g, 0, 1.75, -PI / 2, 1.15, 'glass'), o: { depth: 0.5 } }, { c: rgba('#fffaf0', 0.8), print: true, f: (g) => ell(g, -0.18, 0.95, 0.09, 0.2, 0.2) }]),
  ] });

  // 23 Носок для подарков
  const sock = (g, k = 0) => { rrect(g, -1.15 + k, 1.4, 2.2 - 2 * k, 3.6, 0.3); rrect(g, -1.15 + k, 0.2 + k, 3.4 - 2 * k, 2.0 - 2 * k, 0.95 - k); };
  G[23] = () => ({ card: collage('stocking', 5.4, 6.4, [
    { c: C.firDark, f: (g) => { sock(g); rrect(g, -1.4, 4.3, 2.7, 1.1, 0.4); g.strokeStyle = g.fillStyle; g.lineWidth = 0.6; g.lineCap = 'round'; g.beginPath(); g.moveTo(0.45, 5.0); g.lineTo(0.45, 5.7); g.arc(0.85, 5.7, 0.4, PI, 0, true); g.stroke(); star(g, -0.55, 5.75, 0.62); rrect(g, -0.8, 0, 2.6, 0.5, 0.2); } },
    { c: '#fbf3e4', f: (g) => { g.strokeStyle = g.fillStyle; g.lineWidth = 0.44; g.lineCap = 'round'; g.beginPath(); g.moveTo(0.45, 5.0); g.lineTo(0.45, 5.7); g.arc(0.85, 5.7, 0.4, PI, 0, true); g.stroke(); }, o: { lip: 0.8, shadow: 0.6 } },
    { c: C.red, print: true, f: (g) => { for (const [x0, y0, x1, y1] of [[0.25, 5.35], [0.3, 5.85], [0.75, 6.2], [1.2, 5.9]].map(([x, y], i) => [x, y, x + (i < 2 ? 0.4 : 0.2), y + (i < 2 ? 0.14 : -0.3)])) stroke(g, [[x0, y0], [x1, y1]], 0.13); } },
    { c: C.gold, f: (g) => star(g, -0.55, 5.75, 0.58), o: { lip: 1, shadow: 0.8 } },
    { c: C.fir, f: (g) => sock(g, 0.07), o: { lip: 1, shadow: 0.8 } },
    { c: C.red, f: (g) => { g.save(); g.beginPath(); g.rect(-1.2, 0.2, 1.25, 1.5); g.clip(); sock(g, 0.07); g.restore(); g.save(); g.beginPath(); g.rect(1.35, 0.2, 1.0, 2.1); g.clip(); sock(g, 0.07); g.restore(); }, o: { lip: 0.8, shadow: 0.6, depth: 0.7 } },
    { c: C.cream, f: (g) => { rrect(g, -1.08, 3.55, 2.06, 0.26); rrect(g, -1.08, 2.75, 2.06, 0.26); }, o: { depth: 0.5, shadow: 0.5 } },
    { c: C.gold, f: (g) => { for (const x of [-0.6, 0, 0.6]) star(g, x - 0.05, 3.28, 0.15, 5, 0.45); }, o: { depth: 0.4, shadow: 0.4 } },
    { c: C.snowCard, f: (g) => { rrect(g, -1.4, 4.35, 2.7, 1.0, 0.4); }, o: { lip: 1, shadow: 1.4, ...SN } },
    { c: rgba(C.snowShade, 0.8), print: true, f: (g) => { for (let i = -3; i <= 3; i++) stroke(g, [[i * 0.36 - 0.05, 4.55], [i * 0.36 - 0.05, 5.15]], 0.07); } },
    { c: C.gold, f: (g) => { g.strokeStyle = g.fillStyle; g.lineWidth = 0.13; g.beginPath(); g.arc(-1.45, 5.0, 0.32, 0, 7); g.stroke(); }, o: { depth: 0.5, shadow: 0.7 } },
    snowBase(1.9, 0.3, 0.5),
  ]), bits: [
    bit('lollipop', 1.6, 2.4, [{ c: C.cream, f: (g) => { rrect(g, -0.08, 0.1, 0.16, 1.3, 0.05); disc(g, 0, 1.6, 0.66); } }, { c: C.pink, f: (g) => { for (let i = 0; i < 5; i++) { const a = i / 5 * 6.283; g.beginPath(); g.moveTo(0, 1.6); g.arc(0, 1.6, 0.6, a, a + 0.62); g.closePath(); g.fill(); } }, o: { depth: 0.4, shadow: 0.4 } }]),
    bit('mini sock', 1.9, 2.0, [{ c: C.red, f: (g) => { rrect(g, -0.5, 0.6, 0.9, 1.2, 0.12); rrect(g, -0.5, 0.15, 1.35, 0.8, 0.38); } }, { c: C.snowCard, f: (g) => rrect(g, -0.6, 1.45, 1.1, 0.42, 0.16), o: { depth: 0.5, ...SN } }]),
  ] });

  // 24 Часы с кукушкой
  const WOOD = '#9a6a42';
  G[24] = () => ({ card: collage('cuckoo clock', 5.4, 6.4, [
    { c: sh(WOOD, -0.35), f: (g) => { rrect(g, -1.6, 1.45, 3.2, 3.1, 0.15); poly(g, [[-2.2, 4.2], [2.2, 4.2], [0, 6.15]]); g.strokeStyle = g.fillStyle; stroke(g, [[-0.95, 1.6], [-0.95, 0.6]], 0.2); stroke(g, [[0.95, 1.6], [0.95, 0.9]], 0.2); stroke(g, [[0, 1.6], [0.2, 0.5]], 0.2); ell(g, -0.95, 0.55, 0.36, 0.52); ell(g, 0.95, 0.8, 0.36, 0.52); disc(g, 0.2, 0.45, 0.36); rrect(g, -1.4, 0, 2.8, 0.4, 0.15); leaf(g, -1.5, 4.25, 1.2, PI + 0.5, 0.4); leaf(g, 1.5, 4.25, 1.2, -0.5, 0.4); } },
    { c: C.gold, f: (g) => { g.strokeStyle = g.fillStyle; stroke(g, [[-0.95, 1.6], [-0.95, 0.9]], 0.08); stroke(g, [[0.95, 1.6], [0.95, 1.2]], 0.08); stroke(g, [[0, 1.6], [0.2, 0.6]], 0.1); disc(g, 0.2, 0.45, 0.3); }, o: { lip: 0.8, shadow: 0.6 } },
    { c: '#7a5236', f: (g) => { ell(g, -0.95, 0.55, 0.3, 0.46); ell(g, 0.95, 0.8, 0.3, 0.46); }, o: { lip: 0.9, shadow: 0.7 } },
    { c: rgba(C.kraftLight, 0.8), print: true, f: (g) => { for (const [x, y] of [[-0.95, 0.55], [0.95, 0.8]]) for (const d of [-0.2, 0, 0.2]) stroke(g, [[x - 0.18, y + d + 0.06], [x, y + d - 0.06], [x + 0.18, y + d + 0.06]], 0.05); } },
    { c: C.fir, f: (g) => { leaf(g, -1.5, 4.25, 1.15, PI + 0.5, 0.36); leaf(g, 1.5, 4.25, 1.15, -0.5, 0.36); leaf(g, -1.5, 4.2, 1.0, PI - 0.1, 0.36); leaf(g, 1.5, 4.2, 1.0, 0.1, 0.36); }, o: { lip: 0.9, shadow: 0.9 } },
    { c: WOOD, f: (g) => rrect(g, -1.52, 1.5, 3.04, 3.0, 0.13), o: { lip: 1, shadow: 1.1 } },
    { c: rgba(sh(WOOD, -0.4), 0.5), print: true, f: (g) => { for (const x of [-0.9, -0.3, 0.3, 0.9]) stroke(g, [[x, 1.6], [x, 4.4]], 0.045); } },
    { c: sh(WOOD, -0.3), f: (g) => poly(g, [[-2.15, 4.22], [2.15, 4.22], [0, 6.08]]), o: { lip: 1, shadow: 1.4 } },
    { c: C.snowCard, f: (g) => { poly(g, [[-2.15, 4.22], [-1.75, 4.22], [0, 5.74], [1.75, 4.22], [2.15, 4.22], [0, 6.08]]); disc(g, -1.9, 4.3, 0.24); disc(g, 1.9, 4.3, 0.24); }, o: { lip: 1, shadow: 1.1, ...SN } },
    { c: '#2c2f5e', f: (g) => { rrect(g, -0.42, 4.4, 0.84, 0.5); disc(g, 0, 4.9, 0.42); }, o: { lip: 0, shade: 1.2, shadow: 0 } },
    { c: C.gold, f: (g) => { disc(g, 0.08, 4.82, 0.34); }, o: { lip: 1, shadow: 1.0 } },
    { c: ORANGE, f: (g) => poly(g, [[0.32, 4.95], [0.85, 4.8], [0.32, 4.68]]), o: { depth: 0.6, shadow: 0.9 } },
    { c: C.ink, print: true, f: (g) => disc(g, 0.14, 4.92, 0.07) },
    { c: C.gold, f: (g) => disc(g, 0, 2.85, 1.12), o: { lip: 1, shadow: 1.3 } },
    { c: C.cream, f: (g) => disc(g, 0, 2.85, 0.94), o: { lip: 0.6, shadow: 0.6, depth: 0.6 } },
    { c: C.red, print: true, f: (g) => { for (let i = 0; i < 12; i++) { const a = i * PI / 6; disc(g, Math.cos(a) * 0.74, 2.85 + Math.sin(a) * 0.74, i % 3 ? 0.05 : 0.09); } } },
    { c: C.ink, f: (g) => { g.strokeStyle = g.fillStyle; stroke(g, [[0, 2.85], [-0.02, 3.42]], 0.13); stroke(g, [[0, 2.85], [-0.3, 3.4]], 0.1); disc(g, 0, 2.85, 0.12); }, o: { depth: 0.4, shadow: 0.6 } },
    snowBase(1.6, 0.3),
  ]), bits: [
    bit('cuckoo', 2.2, 1.7, [{ c: C.gold, f: (g) => { ell(g, -0.1, 0.75, 0.75, 0.55); poly(g, [[-0.7, 0.8], [-1.05, 1.25], [-0.6, 1.15]]); poly(g, [[0.55, 0.9], [1.05, 0.72], [0.55, 0.56]]); } }, { c: ORANGE, f: (g) => poly(g, [[0.55, 0.9], [1.02, 0.72], [0.55, 0.58]]), o: { depth: 0.4 } }, { c: sh(C.gold, -0.2), f: (g) => ell(g, -0.25, 0.65, 0.4, 0.24, 0.3), o: { depth: 0.4 } }, { c: C.ink, print: true, f: (g) => disc(g, 0.25, 0.92, 0.08) }]),
    bit('cone weight', 1.4, 2.0, [{ c: '#7a5236', f: (g) => { ell(g, 0, 0.85, 0.5, 0.75); rrect(g, -0.06, 1.5, 0.12, 0.4); } }, { c: rgba(C.kraftLight, 0.85), print: true, f: (g) => { for (const d of [-0.35, 0, 0.35]) stroke(g, [[-0.3, 0.9 + d + 0.08], [0, 0.9 + d - 0.08], [0.3, 0.9 + d + 0.08]], 0.07); } }]),
  ] });

  // 25 Звезда
  G[25] = () => ({ card: collage('star', 5.4, 6.4, [
    { c: sh(C.gold, -0.2), f: (g) => { star(g, 0, 3.6, 2.4, 5, 0.52, 0.08); blade(g, [-0.5, 2.2], [-1.6, 1.6], [-1.5, 0.1], 0.8, { root: 0.8, tip: 0.5 }); blade(g, [0, 2.0], [-0.5, 1.2], [-0.2, 0.1], 0.8, { root: 0.8, tip: 0.5 }); blade(g, [0.5, 2.2], [0.8, 1.4], [1.1, 0.1], 0.8, { root: 0.8, tip: 0.5 }); rrect(g, -1.7, 0, 3.1, 0.4, 0.15); } },
    { c: C.red, f: (g) => blade(g, [-0.5, 2.2], [-1.6, 1.6], [-1.5, 0.1], 0.62, { root: 0.8, tip: 0.5 }), o: { lip: 0.8, shadow: 0.6 } },
    { c: C.cream, f: (g) => blade(g, [0, 2.0], [-0.5, 1.2], [-0.2, 0.1], 0.62, { root: 0.8, tip: 0.5 }), o: { lip: 0.8, shadow: 0.6 } },
    { c: C.sky, f: (g) => blade(g, [0.5, 2.2], [0.8, 1.4], [1.1, 0.1], 0.62, { root: 0.8, tip: 0.5 }), o: { lip: 0.8, shadow: 0.6 } },
    { c: C.gold, f: (g) => star(g, 0, 3.6, 2.28, 5, 0.52, 0.08), o: { lip: 1, shadow: 1.3 } },
    { c: C.goldLight, f: (g) => star(g, -0.04, 3.62, 1.55, 5, 0.56, 0.08), o: { lip: 0.6, shadow: 0.5, depth: 0.7 } },
    eyes(0, 3.8, 1.3, 0.5), smile(0, 3.65, 1.3), cheeks(0, 3.4, 1.3, 0.85),
    glint([[-0.5, 4.7], [-0.15, 5.3]], 0.14, 0.7),
    snowBase(1.7, 0.36, -0.15),
  ]), bits: [
    bit('comet', 2.3, 1.8, [{ c: C.red, f: (g) => { blade(g, [0.4, 0.9], [-0.3, 0.9], [-1.0, 0.4], 0.6, { root: 0.9, tip: 0.2 }); star(g, 0.45, 1.0, 0.62, 5, 0.5); } }, { c: C.gold, f: (g) => star(g, 0.45, 1.0, 0.58, 5, 0.5), o: { depth: 0.5 } }]),
    bit('twinkle', 1.6, 1.6, [{ c: C.cream, f: (g) => star(g, 0, 0.75, 0.7, 4, 0.36) }, { c: C.sky, f: (g) => star(g, 0, 0.75, 0.3, 4, 0.45, PI / 4), o: { depth: 0.4 } }]),
  ] });

  // 26 Ракета
  const rocket = (g) => { g.beginPath(); g.moveTo(-1.05, 1.3); g.lineTo(-1.05, 3.6); g.bezierCurveTo(-1.05, 4.9, -0.45, 5.75, 0, 6.05); g.bezierCurveTo(0.45, 5.75, 1.05, 4.9, 1.05, 3.6); g.lineTo(1.05, 1.3); g.closePath(); };
  G[26] = () => ({ card: collage('rocket', 5.4, 6.4, [
    { c: '#d9d2de', f: (g) => { rocket(g); g.fill(); for (const s of [-1, 1]) poly(g, [[s * 1.0, 2.9], [s * 2.1, 1.3], [s * 2.1, 0.7], [s * 1.0, 1.35]]); blade(g, [0, 1.4], [0.2, 0.8], [0, 0.1], 1.3, { root: 0.8, tip: 0.2 }); disc(g, -0.95, 0.4, 0.55); disc(g, 0.95, 0.4, 0.55); disc(g, 0, 0.3, 0.5); } },
    { c: C.red, f: (g) => { for (const s of [-1, 1]) poly(g, [[s * 1.0, 2.8], [s * 2.02, 1.3], [s * 2.02, 0.78], [s * 1.0, 1.4]]); }, o: { lip: 1, shadow: 0.8 } },
    { c: ORANGE, f: (g) => blade(g, [0, 1.4], [0.2, 0.8], [0, 0.18], 1.15, { root: 0.8, tip: 0.2 }), o: { lip: 0.8, shadow: 0.6 }, glow: 0.8 },
    { c: C.goldLight, f: (g) => blade(g, [0, 1.4], [0.1, 1.0], [0, 0.6], 0.6, { root: 0.8, tip: 0.2 }), o: { depth: 0.5, shadow: 0.3 }, glow: 1 },
    { c: '#eeeaf2', f: (g) => { disc(g, -0.95, 0.4, 0.5); disc(g, 0.95, 0.4, 0.5); disc(g, 0, 0.26, 0.42); disc(g, -0.45, 0.2, 0.36); disc(g, 0.5, 0.2, 0.36); }, o: { lip: 0.8, shadow: 0.8, ...SN } },
    { c: '#f6f1ea', f: (g) => { g.save(); g.translate(0, 0.06); g.scale(0.94, 0.985); rocket(g); g.fill(); g.restore(); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.red, f: (g) => { g.save(); rocket(g); g.clip(); g.fillRect(-1.2, 4.55, 2.4, 1.6); g.fillRect(-1.2, 1.3, 2.4, 0.3); g.restore(); }, o: { lip: 0.8, shadow: 0.8, depth: 0.7 } },
    { c: C.fir, f: (g) => { g.save(); rocket(g); g.clip(); g.fillRect(-1.2, 2.2, 2.4, 0.3); g.restore(); }, o: { lip: 0.6, shadow: 0.5, depth: 0.5 } },
    { c: C.gold, f: (g) => disc(g, 0, 3.6, 0.66), o: { lip: 1, shadow: 1.1 } },
    { c: C.sky, f: (g) => disc(g, 0, 3.6, 0.46), o: { lip: 0, shade: 1, shadow: 0, depth: 0.5 } },
    glint([[-0.2, 3.72], [-0.02, 3.88]], 0.1, 0.8), glint([[-0.72, 2.7], [-0.72, 4.2]], 0.1, 0.5),
    { c: C.red, f: (g) => rrect(g, -0.15, 1.0, 0.3, 1.1, 0.15), o: { lip: 1, shadow: 1 } },
    { c: C.gold, print: true, f: (g) => { for (const x of [-0.7, -0.35, 0.35, 0.7]) disc(g, x, 2.35, 0.06); } },
  ]), bits: [
    bit('planet', 2.4, 1.7, [{ c: C.gold, f: (g) => { ell(g, 0, 0.8, 1.1, 0.3, 0.3); disc(g, 0, 0.8, 0.62); } }, { c: C.sky, f: (g) => disc(g, 0, 0.8, 0.6), o: { depth: 0.5 } }, { c: C.gold, f: (g) => { g.save(); g.beginPath(); g.rect(-1.3, -0.5, 2.6, 1.32); g.clip(); g.translate(0, 0.8); g.rotate(0.3); g.beginPath(); g.ellipse(0, 0, 1.05, 0.26, 0, 0, 7); g.ellipse(0, 0.1, 0.8, 0.12, 0, 0, 7); g.fill('evenodd'); g.restore(); }, o: { depth: 0.4, shadow: 0.5 } }]),
    bit('red star', 1.7, 1.7, [{ c: C.red, f: (g) => star(g, 0, 0.82, 0.75, 5, 0.5) }, { c: C.redLight, f: (g) => star(g, 0, 0.82, 0.36, 5, 0.5), o: { depth: 0.4 } }]),
  ] });

  // 27 Барабан
  const stick = (g, s) => { g.strokeStyle = g.fillStyle; stroke(g, [[s * 1.7, 3.3], [-s * 1.3, 5.5]], 0.26); disc(g, -s * 1.3, 5.5, 0.33); };
  G[27] = () => ({ card: collage('drum', 5.4, 6.2, [
    { c: C.redDark, f: (g) => { rrect(g, -1.95, 0.4, 3.9, 2.9, 0.2); rrect(g, -2.1, 0.2, 4.2, 0.6, 0.22); rrect(g, -2.1, 2.85, 4.2, 0.6, 0.22); ell(g, 0, 3.4, 2.05, 0.6); stick(g, 1); stick(g, -1); rrect(g, -1.5, 0, 3.0, 0.4, 0.15); } },
    { c: C.red, f: (g) => rrect(g, -1.88, 0.5, 3.76, 2.6, 0.15), o: { lip: 0.8, shadow: 0.5 } },
    { c: C.cream, f: (g) => { g.strokeStyle = g.fillStyle; const z = []; for (let i = 0; i <= 8; i++) z.push([-1.76 + i * 0.44, i % 2 ? 0.92 : 2.75]); stroke(g, z, 0.13); }, o: { lip: 0.6, shadow: 0.8, depth: 0.5 } },
    { c: C.gold, f: (g) => { rrect(g, -2.08, 0.24, 4.16, 0.54, 0.2); rrect(g, -2.08, 2.84, 4.16, 0.5, 0.2); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.redDark, print: true, f: (g) => { for (let i = 0; i <= 8; i++) disc(g, -1.76 + i * 0.44, i % 2 ? 0.52 : 3.08, 0.07); } },
    { c: C.gold, f: (g) => ell(g, 0, 3.42, 2.02, 0.56), o: { lip: 1, shadow: 0.9 } },
    { c: '#fbf3e4', f: (g) => ell(g, 0, 3.46, 1.8, 0.42), o: { lip: 0.6, shadow: 0.4, depth: 0.5 } },
    { c: C.gold, f: (g) => star(g, 0, 1.85, 0.5, 5, 0.48), o: { lip: 0.8, shadow: 0.9 } },
    { c: C.kraftLight, f: (g) => stick(g, -1), o: { lip: 1, shadow: 1.3 } },
    { c: C.kraftLight, f: (g) => stick(g, 1), o: { lip: 1, shadow: 1.5, depth: 1.2 } },
    { c: C.cream, f: (g) => { disc(g, -1.3, 5.5, 0.26); disc(g, 1.3, 5.5, 0.26); }, o: { depth: 0.5, shadow: 0.5 } },
    snowBase(1.9, 0.3),
  ]), bits: [
    bit('drumstick', 1.6, 2.4, [{ c: C.kraftLight, f: (g) => { g.strokeStyle = g.fillStyle; stroke(g, [[-0.3, 0.25], [0.2, 1.8]], 0.24); disc(g, 0.22, 1.85, 0.34); } }, { c: C.cream, f: (g) => disc(g, 0.22, 1.85, 0.26), o: { depth: 0.4 } }]),
    bit('blue note', 2.6, 2.4, [{ c: C.sky, f: (g) => { g.strokeStyle = g.fillStyle; note(g, -0.55, 0.4, 1.05); note(g, 0.25, 0.3, 1.05); rrect(g, -0.3, 1.38, 1.0, 0.24); } }]),
  ] });

  // 28 Юла
  G[28] = () => { const T = (g, fn) => { g.save(); g.translate(0.15, 0.4); g.rotate(-0.2); fn(); g.restore(); };
    const body = (g) => { g.beginPath(); g.moveTo(0, 0); g.bezierCurveTo(-0.6, 0.9, -2.2, 1.4, -2.2, 2.3); g.bezierCurveTo(-2.2, 3.1, -1.2, 3.6, 0, 3.6); g.bezierCurveTo(1.2, 3.6, 2.2, 3.1, 2.2, 2.3); g.bezierCurveTo(2.2, 1.4, 0.6, 0.9, 0, 0); g.closePath(); };
    const band = (g, y0, y1) => { g.save(); body(g); g.clip(); g.fillRect(-2.4, y0, 4.8, y1 - y0); g.restore(); };
    return { card: collage('spinning top', 5.6, 6.4, [
      { c: sh(C.teal, -0.3), f: (g) => { T(g, () => { body(g); g.fill(); rrect(g, -0.2, 3.4, 0.4, 1.7, 0.1); disc(g, 0, 5.2, 0.42); }); rrect(g, -1.1, 0, 2.5, 0.5, 0.2); ell(g, 0.2, 0.42, 1.9, 0.26); } },
      { c: '#c9d2ea', f: (g) => ell(g, 0.2, 0.42, 1.85, 0.22), o: { lip: 0.5, shadow: 0.3, ...SN } },
      { c: C.kraft, f: (g) => T(g, () => { rrect(g, -0.15, 3.4, 0.3, 1.7, 0.1); }), o: { lip: 0.8, shadow: 0.6 } },
      { c: C.red, f: (g) => T(g, () => disc(g, 0, 5.2, 0.36)), o: { lip: 1, shadow: 1 } },
      { c: C.teal, f: (g) => T(g, () => { g.save(); g.scale(0.96, 0.97); g.translate(0, 0.05); body(g); g.fill(); g.restore(); }), o: { lip: 1, shadow: 1.1 } },
      { c: C.red, f: (g) => T(g, () => band(g, 2.75, 3.7)), o: { lip: 0.7, shadow: 0.7, depth: 0.7 } },
      { c: C.cream, f: (g) => T(g, () => band(g, 1.95, 2.55)), o: { lip: 0.7, shadow: 0.7, depth: 0.7 } },
      { c: C.gold, f: (g) => T(g, () => { band(g, 1.05, 1.5); band(g, 2.55, 2.75); }), o: { lip: 0.7, shadow: 0.7, depth: 0.7 } },
      { c: C.red, f: (g) => T(g, () => { for (let i = -4; i <= 4; i++) poly(g, [[i * 0.46 - 0.2, 2.02], [i * 0.46 + 0.2, 2.02], [i * 0.46, 2.46]]); }), o: { depth: 0.4, shadow: 0.4 } },
      { c: C.gold, f: (g) => T(g, () => { for (let i = -2; i <= 2; i++) star(g, i * 0.62, 3.14, 0.17, 5, 0.45); }), o: { depth: 0.4, shadow: 0.4 } },
      { c: rgba('#fffaf0', 0.6), print: true, f: (g) => T(g, () => { g.lineWidth = 0.14; g.lineCap = 'round'; g.beginPath(); g.moveTo(-1.85, 2.5); g.quadraticCurveTo(-1.75, 3.1, -1.0, 3.32); g.stroke(); }) },
    ]), bits: [
      bit('swirl', 2.0, 2.0, [{ c: C.teal, f: (g) => { g.strokeStyle = g.fillStyle; g.lineWidth = 0.28; g.lineCap = 'round'; g.beginPath(); for (let t = 0; t <= 1; t += 0.04) { const a = t * 3.4 * PI, r = 0.15 + t * 0.68; g.lineTo(Math.cos(a) * r, 0.95 + Math.sin(a) * r); } g.stroke(); } }]),
      bit('mini top', 1.7, 1.9, [{ c: C.red, f: (g) => { poly(g, [[-0.7, 1.05], [0.7, 1.05], [0, 0.12]]); ell(g, 0, 1.05, 0.72, 0.3); rrect(g, -0.08, 1.2, 0.16, 0.55, 0.05); } }, { c: C.gold, f: (g) => ell(g, 0, 1.08, 0.6, 0.2), o: { depth: 0.4 } }]),
    ] }; };

  // 29 Ёлка
  const TREE = [[2.25, 1.15, 3.3], [1.8, 2.45, 4.4], [1.3, 3.65, 5.4]];
  const tierP = (g, [w, y0, y1], k = 0) => { poly(g, [[-w + k, y0 + 0.2], [w - k, y0 + 0.2], [0, y1 - k]]); const n = Math.round(w / 0.42); for (let i = 0; i < n; i++) disc(g, -w + k + (i + 0.5) * (2 * w - 2 * k) / n, y0 + 0.22, (w - k) / n * 0.98); };
  G[29] = () => ({ card: collage('christmas tree', 5.4, 6.4, [
    { c: C.firDark, f: (g) => { for (const t of TREE) tierP(g, t); rrect(g, -0.9, 0, 1.8, 1.2, 0.12); star(g, 0, 5.55, 0.7); rrect(g, -2.1, 0, 1.25, 0.9, 0.08); rrect(g, 0.95, 0, 1.2, 0.75, 0.08); } },
    { c: C.red, f: (g) => { poly(g, [[-0.85, 1.05], [0.85, 1.05], [0.65, 0], [-0.65, 0]]); }, o: { lip: 1, shadow: 0.8 } },
    { c: C.cream, f: (g) => rrect(g, -0.9, 0.82, 1.8, 0.28, 0.1), o: { depth: 0.5, shadow: 0.6 } },
    ...TREE.map((t, i) => ({ c: [C.firLight, '#5a9c72', '#6cab7c'][i], f: (g) => tierP(g, t, 0.07), o: { lip: 1, shadow: 1.5, depth: 1.1 } })),
    { c: C.goldLight, f: (g) => { g.strokeStyle = g.fillStyle; for (const [w, y0] of TREE) { const p = []; for (let i = 0; i <= 10; i++) { const u = i / 10; p.push([(-w * 0.72 + u * w * 1.44), y0 + 0.75 + (u - 0.5) * 0.5 - Math.sin(u * PI) * 0.22]); } stroke(g, p, 0.1); } }, o: { depth: 0.4, shadow: 0.6 } },
    { c: C.red, f: (g) => { const cols = [C.red, C.gold, C.sky, C.pink]; let k = 0; for (const [w, y0] of TREE) for (const u of [0.14, 0.4, 0.66, 0.9]) { g.fillStyle = cols[k++ % 4]; disc(g, -w * 0.72 + u * w * 1.44, y0 + 0.55 + (u - 0.5) * 0.5 - Math.sin(u * PI) * 0.22, 0.17); } }, o: { lip: 1, shadow: 1.0, depth: 0.6 }, glow: 0.3 },
    { c: C.gold, f: (g) => star(g, 0, 5.55, 0.66), o: { lip: 1, shadow: 1.2 } },
    { c: C.goldLight, f: (g) => star(g, 0, 5.55, 0.34), o: { depth: 0.4, shadow: 0.4 } },
    { c: C.sky, f: (g) => rrect(g, -2.05, 0.04, 1.15, 0.82, 0.07), o: { lip: 1, shadow: 1.1 } },
    { c: C.gold, f: (g) => rrect(g, 0.98, 0.04, 1.12, 0.68, 0.07), o: { lip: 1, shadow: 1.1 } },
    { c: C.red, f: (g) => { rrect(g, -1.58, 0.04, 0.22, 0.82); rrect(g, 1.44, 0.04, 0.2, 0.68); bowShape(g, -1.47, 0.95, 0.5); bowShape(g, 1.54, 0.8, 0.45); }, o: { depth: 0.5, shadow: 0.6 } },
  ]), bits: [
    bit('tiny tree', 1.8, 2.2, [{ c: C.firLight, f: (g) => { poly(g, [[-0.75, 0.4], [0.75, 0.4], [0, 1.4]]); poly(g, [[-0.55, 1.0], [0.55, 1.0], [0, 1.95]]); rrect(g, -0.14, 0.1, 0.28, 0.4); } }, { c: C.gold, f: (g) => { disc(g, -0.3, 0.62, 0.11); disc(g, 0.25, 0.75, 0.11); disc(g, 0, 1.25, 0.11); }, o: { depth: 0.4 } }]),
    bit('pink bauble', 1.5, 1.9, [{ c: C.pink, f: (g) => { disc(g, 0, 0.72, 0.62); rrect(g, -0.16, 1.25, 0.32, 0.34, 0.06); } }, { c: C.gold, f: (g) => rrect(g, -0.16, 1.27, 0.32, 0.3, 0.06), o: { depth: 0.4 } }, { c: rgba('#fffaf0', 0.8), print: true, f: (g) => ell(g, -0.22, 0.92, 0.1, 0.17, 0.5) }]),
  ] });

  // 30 Небесный фонарик
  const skyLantern = (g, k = 1, y = 0) => { g.beginPath(); g.moveTo(-0.95 * k, 1.95 + y); g.bezierCurveTo(-2.1 * k, 2.9 + y, -2.0 * k, 5.2, -0.95 * k, 5.85 - y * 0.6); g.quadraticCurveTo(0, 6.2 - y * 0.6, 0.95 * k, 5.85 - y * 0.6); g.bezierCurveTo(2.0 * k, 5.2, 2.1 * k, 2.9 + y, 0.95 * k, 1.95 + y); g.closePath(); g.fill(); };
  G[30] = () => ({ card: collage('sky lantern', 5.4, 6.5, [
    { c: sh(ORANGE, -0.2), f: (g) => { skyLantern(g); rrect(g, -1.0, 1.65, 2.0, 0.4, 0.1); disc(g, -1.15, 0.6, 0.75); disc(g, 0, 0.8, 0.95); disc(g, 1.15, 0.6, 0.75); rrect(g, -1.6, 0, 3.2, 0.6, 0.2); g.strokeStyle = g.fillStyle; stroke(g, [[-0.7, 1.8], [-0.5, 1.2]], 0.2); stroke(g, [[0.7, 1.8], [0.5, 1.2]], 0.2); } },
    { c: ORANGE, f: (g) => skyLantern(g, 0.955, 0.06), o: { lip: 1, shadow: 0.6 }, glow: 0.35 },
    { c: ORL, f: (g) => ell(g, 0, 3.6, 1.3, 1.75), o: { lip: 0, shadow: 0, shade: 0 }, glow: 0.6 },
    { c: '#f9da8c', f: (g) => ell(g, 0, 3.1, 0.85, 1.1), o: { lip: 0, shadow: 0, shade: 0 }, glow: 0.9 },
    { c: rgba(sh(ORANGE, -0.35), 0.5), print: true, f: (g) => { g.lineWidth = 0.07; for (const k of [-0.55, 0.55]) { g.beginPath(); g.moveTo(k * 0.9, 2.05); g.bezierCurveTo(k * 2.0, 3.0, k * 1.9, 5.1, k * 0.9, 5.85); g.stroke(); } stroke(g, [[0, 2.05], [0, 5.98]], 0.07); } },
    { c: C.ink, print: true, f: (g) => { g.lineWidth = 0.09; g.lineCap = 'round'; for (const x of [-0.55, 0.55]) { g.beginPath(); g.arc(x, 4.15, 0.17, PI * 0.15, PI * 0.85); g.stroke(); } g.beginPath(); g.arc(0, 3.95, 0.26, PI * 1.2, PI * 1.8); g.stroke(); } },
    cheeks(0, 3.8, 1.2, 0.85),
    { c: C.kraftDark, f: (g) => rrect(g, -1.0, 1.68, 2.0, 0.34, 0.1), o: { lip: 0.8, shadow: 1 } },
    { c: C.goldLight, f: (g) => blade(g, [0, 1.75], [-0.2, 2.1], [0.03, 2.6], 0.5, { root: 0.6, tip: 0.1 }), o: { depth: 0.5, shadow: 0.4 }, glow: 1 },
    { c: C.kraft, f: (g) => { g.strokeStyle = g.fillStyle; stroke(g, [[-0.7, 1.75], [-0.5, 1.25]], 0.08); stroke(g, [[0.7, 1.75], [0.5, 1.25]], 0.08); }, o: { depth: 0.3, shadow: 0.4 } },
    { c: '#e3e0ee', f: (g) => { disc(g, -1.15, 0.6, 0.7); disc(g, 0, 0.8, 0.9); disc(g, 1.15, 0.6, 0.7); rrect(g, -1.6, 0, 3.2, 0.6, 0.2); }, o: { lip: 1, shadow: 1.1, ...SN } },
    { c: '#f3f1f7', f: (g) => { disc(g, -0.9, 0.5, 0.45); disc(g, 0.2, 0.75, 0.6); disc(g, 1.2, 0.45, 0.4); }, o: { lip: 0.6, shadow: 0.5, depth: 0.6, ...SN } },
    { c: C.goldLight, print: true, f: (g) => { star(g, -1.45, 1.1, 0.14, 4, 0.35); star(g, 1.5, 1.0, 0.12, 4, 0.35); } },
  ]), bits: [
    bit('mini lantern', 1.6, 2.0, [{ c: ORANGE, f: (g) => { g.beginPath(); g.moveTo(-0.3, 0.3); g.bezierCurveTo(-0.9, 0.7, -0.85, 1.6, -0.35, 1.85); g.lineTo(0.35, 1.85); g.bezierCurveTo(0.85, 1.6, 0.9, 0.7, 0.3, 0.3); g.closePath(); g.fill(); } }, { c: '#f9da8c', f: (g) => ell(g, 0, 0.95, 0.36, 0.48), o: { depth: 0.4, shadow: 0.2 } }, { c: C.kraftDark, f: (g) => rrect(g, -0.34, 0.18, 0.68, 0.2, 0.06), o: { depth: 0.4 } }]),
    bit('paper heart', 1.6, 1.6, [{ c: C.pink, f: (g) => heart(g, 0, 0.75, 0.55) }, { c: '#f6c4be', f: (g) => heart(g, -0.03, 0.8, 0.28), o: { depth: 0.4 } }]),
  ] });

  // 31 Шампанское
  const BOTTLE = '#2d5a48';
  G[31] = () => ({ card: collage('champagne', 5.4, 6.5, [
    { c: sh(BOTTLE, -0.3), f: (g) => { rrect(g, -1.55, 0, 2.0, 3.4, 0.36); poly(g, [[-1.55, 3.0], [0.45, 3.0], [-0.12, 4.4], [-0.98, 4.4]]); rrect(g, -0.98, 4.3, 0.86, 1.05, 0.1); for (const [x, y, r] of [[-0.5, 5.5, 0.4], [-0.1, 5.75, 0.36], [0.35, 5.9, 0.3], [-0.85, 5.75, 0.26]]) disc(g, x, y, r); g.save(); g.translate(0.95, 5.85); g.rotate(-0.7); rrect(g, -0.36, -0.42, 0.72, 0.9, 0.16); g.restore();
        poly(g, [[0.95, 3.75], [2.35, 3.75], [1.95, 1.9], [1.35, 1.9]]); rrect(g, 1.54, 0.3, 0.22, 1.7); ell(g, 1.65, 0.28, 0.62, 0.2); rrect(g, -1.6, 0, 3.8, 0.34, 0.15); } },
    { c: BOTTLE, f: (g) => { rrect(g, -1.48, 0.06, 1.86, 3.3, 0.32); poly(g, [[-1.48, 3.0], [0.38, 3.0], [-0.17, 4.4], [-0.93, 4.4]]); }, o: { lip: 1, shadow: 0.6 } },
    glint([[-1.22, 0.6], [-1.22, 2.9], [-0.95, 3.7]], 0.13, 0.4),
    { c: C.gold, f: (g) => { rrect(g, -0.95, 4.05, 0.8, 1.26, 0.1); poly(g, [[-1.12, 3.7], [0.02, 3.7], [-0.17, 4.2], [-0.93, 4.2]]); }, o: { lip: 1, shadow: 1 } },
    { c: rgba(sh(C.gold, -0.35), 0.6), print: true, f: (g) => { stroke(g, [[-0.95, 4.75], [-0.15, 4.9]], 0.05); stroke(g, [[-0.95, 4.45], [-0.15, 4.6]], 0.05); } },
    { c: C.cream, f: (g) => rrect(g, -1.36, 0.85, 1.62, 1.55, 0.14), o: { lip: 1, shadow: 1 } },
    { c: C.red, f: (g) => rrect(g, -1.36, 1.02, 1.62, 0.26), o: { depth: 0.4, shadow: 0.4 } },
    { c: C.gold, f: (g) => star(g, -0.55, 1.82, 0.36, 5, 0.48), o: { depth: 0.5, shadow: 0.6 } },
    { c: '#f8f3e6', f: (g) => { for (const [x, y, r] of [[-0.5, 5.5, 0.36], [-0.1, 5.75, 0.32], [0.35, 5.9, 0.26], [-0.85, 5.75, 0.22]]) disc(g, x, y, r); }, o: { lip: 1, shadow: 0.9, ...SN } },
    { c: C.kraftLight, f: (g) => { g.save(); g.translate(0.95, 5.85); g.rotate(-0.7); rrect(g, -0.3, -0.36, 0.6, 0.78, 0.14); g.restore(); }, o: { lip: 1, shadow: 1.2 } },
    { c: C.gold, f: (g) => { g.save(); g.translate(0.95, 5.85); g.rotate(-0.7); rrect(g, -0.34, 0.1, 0.68, 0.34, 0.14); g.restore(); }, o: { depth: 0.5, shadow: 0.5 } },
    { c: '#d6e8f0', f: (g) => { poly(g, [[1.0, 3.7], [2.3, 3.7], [1.92, 1.92], [1.38, 1.92]]); rrect(g, 1.57, 0.3, 0.16, 1.7); ell(g, 1.65, 0.28, 0.58, 0.16); }, o: { lip: 1, shadow: 1.1 } },
    { c: C.goldLight, f: (g) => poly(g, [[1.12, 3.15], [2.18, 3.15], [1.9, 2.0], [1.4, 2.0]]), o: { lip: 0.5, shadow: 0.3, depth: 0.5 }, glow: 0.3 },
    { c: '#fffaf0', print: true, f: (g) => { for (const [x, y, r] of [[1.5, 2.4, 0.07], [1.8, 2.75, 0.06], [1.6, 2.95, 0.05], [1.95, 2.35, 0.05], [1.4, 3.3, 0.08], [1.75, 3.35, 0.09], [2.0, 3.3, 0.07]]) disc(g, x, y, r); } },
    glint([[1.2, 3.55], [1.42, 2.3]], 0.08, 0.7),
    ...sprig(0.6, 0.6, 0.9, -0.3),
    snowBase(2.0, 0.26, 0.2),
  ]), bits: [
    bit('cork', 1.5, 1.8, [{ c: C.kraftLight, f: (g) => { rrect(g, -0.4, 0.15, 0.8, 1.0, 0.14); rrect(g, -0.52, 0.95, 1.04, 0.6, 0.26); } }, { c: C.gold, f: (g) => rrect(g, -0.5, 0.98, 1.0, 0.54, 0.24), o: { depth: 0.5 } }]),
    bit('bubbles', 1.9, 1.7, [{ c: '#f8f3e6', f: (g) => { disc(g, -0.4, 0.6, 0.45); disc(g, 0.3, 0.95, 0.4); disc(g, 0.35, 0.4, 0.26); } }, { c: C.goldLight, f: (g) => { disc(g, -0.4, 0.6, 0.3); disc(g, 0.3, 0.95, 0.26); }, o: { depth: 0.3, shadow: 0.2 } }, { c: '#fffaf0', print: true, f: (g) => { disc(g, -0.5, 0.72, 0.08); disc(g, 0.22, 1.05, 0.07); } }]),
  ] });

  return G;
}
