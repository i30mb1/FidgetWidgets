// The creme brulee widget, drawn the way the phone would draw it: ready-made sprites moved by formulas of time.
// Card is 200x200 units, the bowl's surface is measured in its own units: x to the right, z to the viewer.
const BruleeWidget = (() => {
  const img = {}, names = ['crust', 'crust2', 'burnt', 'cream', 'bite1', 'bite2', 'bite3', 'rim', 'blow0', 'blow1', 'blow2', 'spoon', 'shards', 'shards_burnt', 'fire']
  const ready = Promise.all(names.map(n => new Promise((ok, no) => { const i = new Image(); i.onload = ok; i.onerror = no; i.src = n + '.webp'; img[n] = i })))
  const clamp = (x, a = 0, b = 1) => Math.min(b, Math.max(a, x)), mix = (a, b, k) => a + (b - a) * k
  const ss = (a, b, x) => { x = clamp((x - a) / (b - a)); return x * x * (3 - 2 * x) }
  const rnd = n => { const s = Math.sin(n * 127.1 + 11.7) * 43758.5453; return s - Math.floor(s) }
  const SIZE = 190, K = SIZE / 2.85, MID = 102, FLAT = .913, UP = .126
  const sx = x => 100 + x * K, sy = z => MID + (z * FLAT - UP) * K
  const PIECES = [[0, 0, .667], [.429, .106, .816], [-.139, .416, .915], [-.475, -.232, .877], [.16, -.516, .972], [.844, .076, .9], [.518, .746, .862], [-.284, .805, .953], [-.772, .328, .892], [-.705, -.484, .846], [-.093, -.755, 1.003], [.662, -.627, .751]]
  const NEED = 5, BITES = [[-.42, .18], [.36, -.3], [.05, .3]]
  const FILL = 1, SUGAR = 2.1, TORCH = 4.6, DONE = 5.2, EGG = 5.4

  let t = 0, phase = 'crust', at = 0, skin = 'crust', burnt = false, hits = [], bites = 0, portions = 0
  let broke = null, scoop = null, strike = null, egg = -1, guest = null, say = null, says = () => {}
  const tell = k => says(k), go = p => { phase = p; at = t }
  const talk = (s, d) => { say = { s, d, at: t } }
  const buzz = p => { try { navigator.vibrate && navigator.vibrate(p) } catch (e) {} }

  function smash(x, z) { broke = { at: t, x, z, burnt }; burnt = false; hits = []; go('cream'); bites = 0; buzz([30, 20, 50]); tell('broken') }
  function tap(px, py) {
    if (egg >= 0 || phase === 'fill' || (scoop && t - scoop.at < .5)) return
    let x = (px - 100) / K, z = ((py - MID) / K + UP) / FLAT; const r = Math.hypot(x, z); if (r > .86) { x *= .86 / r; z *= .86 / r }
    if (phase === 'crust') {
      strike = { at: t, x, z }
      if (burnt) return smash(x, z)
      hits.push({ x, z, at: t, k: hits.length % 3, a: rnd(t) * 6.28, s: 1.02 + hits.length * .07 }); buzz(14 + hits.length * 7)
      const h = hits.slice(-3)
      if (h.length === 3 && h.every(o => Math.hypot(o.x - x, o.z - z) < .24) && h[2].at - h[0].at < 2.5) return fire()
      if (hits.length >= NEED) smash(x, z); else tell('hit' + hits.length)
      return
    }
    if (phase === 'cream') {
      if (guest && guest.mode === 'bath') { guest.mode = 'ride'; guest.at = t; buzz(20); talk('эй!', .7); tell('ride'); return }
      if (guest || (broke && t - broke.at < .35)) return
      const b = BITES[bites]; bites++; scoop = { at: t, x: b[0], z: b[1], n: bites }; buzz(12); tell('bite' + bites)
    }
  }
  function callGhost() {
    if (guest || egg >= 0) return
    if (phase === 'fill' || bites) { go('cream'); bites = 0; scoop = null } else if (phase === 'crust') { strike = { at: t, x: -.1, z: .1 }; smash(-.1, .1) }
    guest = { mode: 'bath', at: t + .5 }; tell('guest')
  }
  function fire() { if (egg >= 0 || guest) return; egg = t; scoop = null; tell('egg') }

  function step(dt) {
    t += dt; const a = t - at
    if (phase === 'cream' && bites === 3 && t - scoop.at > 1.15) { go('fill'); portions++; skin = portions % 2 ? 'crust2' : 'crust'; scoop = null; tell('fill') }
    else if (phase === 'fill' && a > DONE) { go('crust'); hits = []; bites = 0; tell('new') }
    if (egg >= 0) {
      if (t - egg > 2.4 && !burnt) { burnt = true; phase = 'crust'; hits = []; bites = 0; broke = null }
      if (t - egg > EGG) { egg = -1; tell('burnt') }
    }
    if (guest) {
      const g = t - guest.at
      if (guest.mode === 'bath') { if (g > .7 && !guest.said) { guest.said = 1; talk('занято!', 1.6) } if (g > 3 && guest.said === 1) { guest.said = 2; talk('тёпленький…', 1.8) } if (g > 8) tap(sx(-.42), sy(.18)) }
      else { if (g > .95 && guest.said !== 3) { guest.said = 3; talk('я не десерт!', 1.2); bites = Math.max(bites, 1) } if (g > 2.5) { guest = null; tell('gone') } }
    }
    if (say && t - say.at > say.d) say = null
    if (strike && t - strike.at > .6) strike = null
    if (broke && t - broke.at > 1.4) broke = null
    if (scoop && t - scoop.at > 1.3) scoop = null
  }

  // ---- drawing
  const bowl = (g, n, a = 1) => { if (a <= 0) return; g.globalAlpha = a; g.drawImage(img[n], 100 - SIZE / 2, MID - SIZE / 2, SIZE, SIZE); g.globalAlpha = 1 }
  const inside = (g, r = 1.09) => { g.beginPath(); g.ellipse(100, sy(0), r * K, r * K * FLAT, 0, 0, 7); g.clip() }
  const glow = (g, x, y, r, c, a) => { if (a <= 0 || r <= 0) return; const q = g.createRadialGradient(x, y, 0, x, y, r); q.addColorStop(0, `rgba(${c},${a})`); q.addColorStop(.45, `rgba(${c},${a * .42})`); q.addColorStop(1, `rgba(${c},0)`); g.fillStyle = q; g.fillRect(x - r, y - r, 2 * r, 2 * r) }
  function tongue(g, x, y, w, h, n, rot, a) {
    const p = t * 9 + n * 1.7, i = p | 0, k = p - i
    g.save(); g.translate(x, y); g.rotate(rot + Math.sin(t * 11 + n * 2) * .09)
    for (const [f, al] of [[i, 1 - k], [i + 1, k]]) { g.globalAlpha = a * al; g.save(); g.scale(rnd(f + n * 9) < .5 ? -1 : 1, 1); g.drawImage(img.fire, f % 3 * 180, 0, 180, 260, -w / 2, -h, w, h); g.restore() }
    g.restore(); g.globalAlpha = 1
  }
  // lift 0: the bowl of the spoon touches the surface; higher: nearer to the viewer
  function spoon(g, x, y, lift, rot, load, big = 1) {
    const s = .34 * big * (1 + lift * .35), put = (dx, dy, f) => { g.save(); g.translate(x + dx, y + dy); g.rotate(rot); g.scale(s, s); f(); g.restore() }
    put(6 + lift * 22, 8 + lift * 34, () => { g.globalAlpha = .3 * (1 - clamp(lift) * .55); g.filter = `blur(${(3 + lift * 5) * g.getTransform().a}px) brightness(0)`; g.drawImage(img.spoon, -87, -58) }); g.filter = 'none'; g.globalAlpha = 1
    put(0, 0, () => {
      g.drawImage(img.spoon, -87, -58); if (!load) return
      const c = g.createRadialGradient(-22, -26, 4, 0, -8, 78); c.addColorStop(0, '#fffbe6'); c.addColorStop(.45, '#f3e3a6'); c.addColorStop(1, '#b89448')
      g.fillStyle = c; g.beginPath(); g.moveTo(-66, 6); g.bezierCurveTo(-72, -32, -36, -58, 0, -50); g.bezierCurveTo(26, -60, 66, -34, 62, 2); g.bezierCurveTo(46, 34, -46, 36, -66, 6); g.fill()
      g.fillStyle = 'rgba(255,255,255,.75)'; g.beginPath(); g.ellipse(-24, -32, 16, 6, -.4, 0, 7); g.fill()
      g.fillStyle = '#4a3214'; for (let i = 0; i < 9; i++) { g.beginPath(); g.arc(-46 + rnd(i) * 92, -28 + rnd(i + 20) * 42, 1.6, 0, 7); g.fill() }
    })
  }
  // the gas torch: a steel tube, its mouth at (x, y), pointing along rot
  function torch(g, x, y, rot) {
    g.save(); g.translate(x, y); g.rotate(rot)
    const tube = (a, b, r, c) => { const q = g.createLinearGradient(0, -r, 0, r); c.forEach((s, i) => q.addColorStop(i / (c.length - 1), s)); g.fillStyle = q; g.beginPath(); g.roundRect(a, -r, b - a, 2 * r, 1.5); g.fill() }
    const steel = ['#4c5057', '#e9edf2', '#a9afb8', '#5a5f68', '#2b2e33', '#70767f'], brass = ['#6b4312', '#ffe3a0', '#d49b3c', '#8a5718', '#4a2c08', '#a8732a']
    tube(40, 130, 7, steel); tube(0, 34, 10, steel); tube(30, 44, 12, brass); tube(-3, 3, 11, brass)
    g.fillStyle = '#17181b'; for (let i = 0; i < 3; i++) { g.beginPath(); g.ellipse(11 + i * 7, -1, 1.7, 3.4, 0, 0, 7); g.fill() }
    g.restore()
  }
  function jet(g, x, y, rot, len) {
    g.save(); g.translate(x, y); g.rotate(rot); g.globalCompositeOperation = 'lighter'; const l = len * (1 + .06 * Math.sin(t * 61))
    for (const [w, k, c] of [[8, 1, '70,120,255'], [5, .72, '110,180,255'], [2.6, .42, '225,245,255']]) { const q = g.createLinearGradient(0, 0, -l * k, 0); q.addColorStop(0, `rgba(${c},.95)`); q.addColorStop(1, `rgba(${c},0)`); g.fillStyle = q; g.beginPath(); g.moveTo(0, -w); g.quadraticCurveTo(-l * k * .5, -w * 1.1, -l * k, 0); g.quadraticCurveTo(-l * k * .5, w * 1.1, 0, w); g.fill() }
    g.restore()
  }
  const U = 13, BAR = [.92, .7, .48, .26]
  function ghost(g, x, y, s, rot, o = {}) {
    const blink = t % 2.9 < .12 ? .1 : o.mad ? .55 : o.calm ? .28 : 1
    g.save(); g.translate(x, y); g.rotate(rot); g.scale(s, s); g.translate(0, -U * 1.4)
    const body = new Path2D(); body.moveTo(-U, U); body.arc(0, U, U, Math.PI, 0); body.lineTo(U * .94, U * 1.75); body.lineTo(-U * .94, U * 1.75); body.closePath()
    const c = g.createRadialGradient(-U * .38, U * .5, 1, -U * .2, U * .8, U * 2); c.addColorStop(0, '#fffdf0'); c.addColorStop(.5, '#f6e7b2'); c.addColorStop(1, '#b7934a')
    g.save(); g.shadowColor = 'rgba(60,30,0,.5)'; g.shadowBlur = 8; g.shadowOffsetY = 3; g.fillStyle = c; g.fill(body); g.restore()
    BAR.forEach((w, i) => { const sway = Math.sin(t * 4 - i * .8) * (1 + i * .8); g.fillStyle = c; g.beginPath(); g.roundRect(-w * U + sway, U * (1.85 + i * .3), 2 * w * U, U * .2, U * .1); g.fill() })
    g.fillStyle = '#6b4a1c'; for (let i = 0; i < 8; i++) { g.beginPath(); g.arc((rnd(i + 3) - .5) * U * 1.7, U * (.75 + rnd(i + 40) * .9), .32, 0, 7); g.fill() }
    // a piece of the crust for a hat
    g.save(); g.translate(U * .12, U * .16); g.rotate(.16); g.drawImage(img.shards, 300, 0, 150, 150, -U * 1.0, -U * .62, U * 2, U * 1.05); g.restore()
    g.fillStyle = 'rgba(240,120,120,.45)'; for (const k of [-1, 1]) { g.beginPath(); g.ellipse(k * U * .62, U * 1.38, U * .13, U * .07, 0, 0, 7); g.fill() }
    g.fillStyle = '#2b1606'; for (const k of [-1, 1]) { const h = U * .42 * blink; g.beginPath(); g.roundRect(k * U * .42 + Math.sin(t * .9) * 2 - U * .14, U * .98 - h / 2, U * .28, Math.max(1, h), U * .14); g.fill() }
    g.restore()
  }
  function bubble(g, x, y) {
    const q = t - say.at, a = clamp(q / .12) * clamp((say.d - q) / .2)
    g.save(); g.globalAlpha = a; g.font = '600 12px Onest, system-ui, sans-serif'; const w = g.measureText(say.s).width + 18
    x = clamp(x - w / 2, 8, 192 - w); y = Math.max(30, y); g.fillStyle = '#fffaf0'; g.beginPath(); g.roundRect(x, y - 21, w, 21, 10.5); g.fill()
    g.fillStyle = '#2b1606'; g.textBaseline = 'middle'; g.fillText(say.s, x + 9, y - 10); g.restore()
  }

  function drawCrust(g) {
    bowl(g, burnt ? 'burnt' : skin); g.save(); inside(g)
    for (const h of hits) {
      const q = t - h.at, pop = 1 + .12 * Math.exp(-q * 22)
      g.save(); g.translate(sx(h.x), sy(h.z)); g.scale(1, FLAT); g.rotate(h.a); const s = 2 * K * h.s * pop; g.globalAlpha = clamp(q / .03); g.drawImage(img['blow' + h.k], -s / 2, -s / 2, s, s); g.restore()
    }
    g.restore(); bowl(g, 'rim')
  }
  function crumbs(g, x, z, q, seed, n, col) {
    if (q > .7) return
    for (let i = 0; i < n; i++) {
      const a = rnd(seed + i) * 6.28, v = 24 + rnd(seed + i + 50) * 62, s = 1 + rnd(seed + i + 90) * 2.1, up = q * 120 - q * q * 330
      g.save(); g.translate(sx(x) + Math.cos(a) * v * q * 1.5, sy(z) + Math.sin(a) * v * q - up * (.5 + rnd(i + seed + 7) * .6)); g.rotate(q * 14 * (rnd(i) - .5) + a); g.globalAlpha = clamp((.7 - q) / .2)
      g.fillStyle = col[i % col.length]; g.beginPath(); g.moveTo(-s, -s * .6); g.lineTo(s, -s * .3); g.lineTo(s * .2, s); g.fill(); g.restore()
    }
  }
  // the flame's way over the sugar; the crust appears in soft patches, each when the flame has passed it
  const flame = b => [mix(22, 178, clamp((b - .06) / .8)), sy(.05) + Math.sin(b * 34) * 52]
  const PATCH = [], made = {}
  for (let i = 0; i < 7; i++) for (let j = 0; j < 6; j++) {
    const x = 26 + i * 24.5 + (j % 2) * 7 - 5 + rnd(i * 9 + j) * 6, y = 26 + j * 25 + rnd(i * 5 + j + 40) * 8; if (Math.hypot(x - 95, y - 87) > 88) continue
    let best = 1e9, when = 0; for (let b = .05; b < .9; b += .005) { const f = flame(b), d = Math.hypot(f[0] - 100 + SIZE / 2 - x, f[1] - MID + SIZE / 2 - y); if (d < best) { best = d; when = b } }
    PATCH.push({ x, y, when: when + best * .0006, id: i * 9 + j })
  }
  function patch(n, c) {
    const key = n + c.id; if (made[key]) return made[key]
    const o = document.createElement('canvas'), f = 600 / SIZE; o.width = o.height = 214; const q = o.getContext('2d'), m = q.createRadialGradient(107, 107, 25, 107, 107, 105); m.addColorStop(0, '#000'); m.addColorStop(1, 'rgba(0,0,0,0)')
    q.drawImage(img[n], (c.x - 34) * f, (c.y - 34) * f, 68 * f, 68 * f, 0, 0, 214, 214); q.globalCompositeOperation = 'destination-in'; q.fillStyle = m; q.fillRect(0, 0, 214, 214); return made[key] = o
  }
  function drawFill(g, a) {
    bowl(g, 'bite3')
    if (a < FILL) { g.save(); inside(g, ss(0, FILL, a) * 1.12); bowl(g, 'cream'); g.restore(); bowl(g, 'rim') } else bowl(g, 'cream')
    const su = (a - FILL) / (SUGAR - FILL), burn = (a - SUGAR) / (TORCH - SUGAR)
    if (su > 0) {
      g.save(); inside(g); glow(g, 100, sy(0), 130, '255,252,244', .8 * ss(.1, 1, su)); g.restore(); bowl(g, 'rim')
      for (let i = 0; i < 420; i++) {
        const r = Math.sqrt(rnd(i)) * 1.03, an = rnd(i + 300) * 6.28, x = sx(Math.cos(an) * r), y = sy(Math.sin(an) * r), born = rnd(i + 600) * .8, f = clamp((su - born) / .2)
        if (f <= 0) continue
        g.fillStyle = i % 3 ? '#fff' : '#e9d9b8'; g.globalAlpha = .9 * (burn > 0 ? 1 - ss(0, 1, (burn - .1 - (x - 24) / 152 * .74) * 8) : 1); const s = mix(1.7, .8, f); g.fillRect(x, y - (1 - f * f) * 120, s, s)
      }
      g.globalAlpha = 1
    }
    if (burn <= 0) return
    // the crust appears behind the flame, strip by strip
    const [fx, fy] = flame(burn), on = ss(0, .07, burn) * (1 - ss(.88, .95, burn))
    g.save(); inside(g)
    for (const c of PATCH) { const k = ss(c.when, c.when + .07, burn); if (k > 0) { g.globalAlpha = k; g.drawImage(patch(skin, c), 100 - SIZE / 2 + c.x - 34, MID - SIZE / 2 + c.y - 34, 68, 68) } }
    g.restore(); bowl(g, skin, ss(.8, .97, burn)); bowl(g, 'rim')
    g.save(); inside(g); g.globalCompositeOperation = 'lighter'
    for (let i = 0; i < 7; i++) { const b = burn - i * .022, [x, y] = flame(b); glow(g, x, y, 30 - i * 2, i < 2 ? '255,190,90' : '255,90,10', on * (.5 - i * .065)) }
    g.restore()
    const inn = ss(0, .07, burn) - ss(.9, 1, burn), tx = fx + 26 + (1 - inn) * 120, ty = fy - 40 - (1 - inn) * 110
    if (on > 0) { g.save(); g.globalCompositeOperation = 'lighter'; tongue(g, fx, fy + 8, 34, 42, 1, -.25, on * .8); tongue(g, fx - 7, fy + 6, 24, 30, 4, -.5, on * .7); g.restore(); jet(g, tx, ty, -.99, 50 * on) }
    torch(g, tx, ty, -.99)
    bubbles(g, fx, burn)
  }
  function bubbles(g, fx, burn) { // sugar boiling where the flame has just been
    for (let i = 0; i < 26; i++) { const r = Math.sqrt(rnd(i + 70)) * .95, an = rnd(i + 170) * 6.28, x = sx(Math.cos(an) * r), q = (fx - x) / 40; if (q < 0 || q > 1 || burn > .96) continue; const s = Math.sin(q * Math.PI) * (1 + rnd(i) * 2.2), y = sy(Math.sin(an) * r); g.fillStyle = 'rgba(255,170,50,.55)'; g.beginPath(); g.arc(x, y, s, 0, 7); g.fill(); g.fillStyle = 'rgba(255,255,255,.8)'; g.beginPath(); g.arc(x - s * .3, y - s * .3, s * .28, 0, 7); g.fill() }
  }
  function drawShards(g) {
    const q = t - broke.at, sh = img[broke.burnt ? 'shards_burnt' : 'shards']
    PIECES.map((p, i) => [p, i]).sort((a, b) => rnd(a[1] + 5) - rnd(b[1] + 5)).forEach(([p, i]) => {
      const dx = p[0] - broke.x, dz = p[1] - broke.z, far = Math.hypot(dx, dz), z = t - broke.at - far * .04; const u = Math.max(0, z)
      const near = 1 + u * (.4 + rnd(i) * 2), x = sx(p[0]) + (dx * 62 + (rnd(i + 9) - .5) * 50) * u * near, y = sy(p[1]) + (dz * 46 - 95 - rnd(i + 30) * 70) * u + 330 * u * u
      const s = p[2] * K * near, spin = (rnd(i + 60) - .5) * 7 * u
      g.save(); g.globalAlpha = .16 * clamp(1 - u * 2); g.fillStyle = '#2b1200'; g.beginPath(); g.ellipse(sx(p[0]) + dx * 40 * u, sy(p[1]) + 4, s * .3 / near, s * .22 / near, 0, 0, 7); g.fill(); g.restore()
      g.save(); g.translate(x, y); g.rotate(spin); g.scale(1, FLAT * Math.cos(u * (rnd(i + 80) - .5) * 11)); g.globalAlpha = clamp((1.3 - q) / .2); g.drawImage(sh, i * 150, 0, 150, 150, -s / 2, -s / 2, s, s); g.restore()
    })
  }
  function drawScoop(g) {
    const q = t - scoop.at, b = [sx(scoop.x), sy(scoop.z)], sweep = scoop.n === 3 ? 1 : 0
    if (q < .34) { const k = ss(0, .14, q), d = ss(.12, .34, q); spoon(g, b[0] + mix(40, 12, k) - d * 12 - sweep * Math.sin(d * 3.14) * 40, b[1] - mix(60, 0, k) + d * 3, (1 - k) * .9, -.62 + d * .12, false) }
    else { const k = clamp((q - .34) / .8), e = k * k; spoon(g, mix(b[0], 100, ss(0, .6, k)), b[1] - Math.sin(clamp(k * 1.7) * 1.57) * 34 + e * 210, .1 + k * 1.1, -.5 - k * .3, true, 1 + e * 2.4) }
  }
  function drawEgg(g, e) {
    const turn = ss(.5, 1.15, e), blaze = ss(1.15, 1.6, e) * (1 - ss(3, 3.7, e))
    if (e < 1.15) {
      const k = ss(0, .45, e); g.save(); g.globalAlpha = 1 - ss(.2, .6, turn); const r = mix(-.99, -1.5, turn); jet(g, mix(230, 128, k), mix(-60, 70, k), r, 40); torch(g, mix(230, 128, k), mix(-60, 70, k), r); g.restore()
    }
    if (turn > 0 && e < 1.9) { // the mouth of the torch looks straight at you
      const R = mix(10, 46, turn) + ss(1.1, 1.8, e) * 40, x = mix(128, 100, turn), y = mix(70, 98, turn), q = g.createRadialGradient(x - R * .3, y - R * .4, R * .1, x, y, R * 1.1)
      g.globalAlpha = ss(0, .35, turn); g.save(); g.shadowColor = 'rgba(0,0,0,.6)'; g.shadowBlur = 24 * g.getTransform().a; q.addColorStop(0, '#f4f6f8'); q.addColorStop(.6, '#8f959e'); q.addColorStop(1, '#3b3f45'); g.fillStyle = q; g.beginPath(); g.arc(x, y, R, 0, 7); g.fill(); g.restore()
      g.strokeStyle = '#d49b3c'; g.lineWidth = R * .09; g.beginPath(); g.arc(x, y, R * .86, 0, 7); g.stroke(); g.fillStyle = '#0c0d10'; g.beginPath(); g.arc(x, y, R * .7, 0, 7); g.fill()
      g.globalCompositeOperation = 'lighter'; for (let i = 0; i < 10; i++) { const a = i * .628 + t * 2; glow(g, x + Math.cos(a) * R * .45, y + Math.sin(a) * R * .45, R * (.3 + .06 * Math.sin(t * 40 + i * 2)), '80,140,255', .85) } glow(g, x, y, R * .6, '200,230,255', .7); g.globalCompositeOperation = 'source-over'; g.globalAlpha = 1
    }
    if (blaze > 0) {
      g.fillStyle = `rgba(70,12,0,${blaze * .75})`; g.fillRect(0, 0, 200, 200); g.save()
      glow(g, 100, 150, 190, '255,90,0', blaze * .8)
      for (let i = 0; i < 15; i++) { const j = i * 7 % 15, r = rnd(i + 2), k = (t * (.75 + r * .5) + r * 7) % 1, deep = i / 14; tongue(g, 100 + (j / 14 - .5) * 220, 222 + deep * 18 - k * 30, 105 * (.7 + r * .6), mix(290, 120, deep) * (.8 + r * .35) * blaze * (.85 + .3 * Math.sin(k * 3.14)), i, (j / 14 - .5) * .4, blaze * .85 * Math.sin(clamp(k * 1.1 + .12) * 3.14)) }
      g.globalCompositeOperation = 'lighter'
      glow(g, 100, 100, 80 * (1 - ss(1.2, 2.2, e)) + 1, '255,240,200', blaze * (1 - ss(1.4, 1.9, e)))
      for (let i = 0; i < 34; i++) { const k = (t * (.6 + rnd(i) * .8) + rnd(i + 44)) % 1; g.fillStyle = `rgba(255,${170 + rnd(i) * 70 | 0},80,${blaze * (1 - k)})`; g.beginPath(); g.arc(100 + (rnd(i + 12) - .5) * 220 + Math.sin(k * 9 + i) * 9, 210 - k * 220, .7 + rnd(i + 5) * 1.5, 0, 7); g.fill() }
      g.restore()
    }
    const soot = ss(2.2, 3, e) * (1 - ss(4.3, EGG, e))
    if (soot > 0) { const q = g.createRadialGradient(100, 96, 40, 100, 100, 138); q.addColorStop(0, 'rgba(12,8,6,0)'); q.addColorStop(.6, `rgba(12,8,6,${soot * .72})`); q.addColorStop(1, `rgba(8,5,4,${soot * .97})`); g.fillStyle = q; g.fillRect(0, 0, 200, 200) }
  }

  function draw(g, W) {
    g.save(); g.setTransform(W / 200, 0, 0, W / 200, 0, 0); g.clearRect(0, 0, 200, 200); g.imageSmoothingQuality = 'high'
    g.beginPath(); g.roundRect(0, 0, 200, 200, 33); g.clip(); g.fillStyle = '#141416'; g.fillRect(0, 0, 200, 200); glow(g, 100, 100, 110, '150,80,20', .38)
    g.save()
    const h = hits.length ? hits[hits.length - 1].at : broke ? broke.at : -9, j = Math.exp(-(t - h) * 13) * (broke ? 4 : 1.6); g.translate(Math.sin(t * 95) * j, Math.abs(Math.cos(t * 80)) * j)
    g.save(); g.translate(100, MID + 60); g.scale(1, .42); glow(g, 0, 0, 104, '0,0,0', .8); g.restore()
    if (phase === 'crust') drawCrust(g)
    else if (phase === 'cream') {
      const eaten = scoop && t - scoop.at < .3 ? bites - 1 : bites, pic = n => n ? 'bite' + n : 'cream'
      bowl(g, pic(eaten)); if (scoop) { const k = ss(.2, .3, t - scoop.at); if (k < 1) bowl(g, pic(bites), k) }
    } else drawFill(g, t - at)
    const amber = ['#f0a02c', '#b4520e', '#ffd071', '#5c2408']
    if (strike) crumbs(g, strike.x, strike.z, t - strike.at, strike.at, broke ? 26 : 11, broke && broke.burnt ? ['#241a16', '#120c0a', '#c4480c'] : amber)
    if (guest) {
      const q = t - guest.at, gx = sx(-.42), gy = sy(.18)
      if (guest.mode === 'bath') {
        const up = ss(0, .6, q) + .12 * Math.sin(clamp(q / .6) * 3.14), bob = Math.sin(t * 2.2) * 1.2, y = gy + 34 - up * 32 + bob
        g.save(); g.beginPath(); g.rect(0, 0, 200, gy + 3); g.ellipse(gx, gy + 3, 27, 9, 0, 0, 7); g.clip(); if (q > 0) ghost(g, gx, y, 1.5, Math.sin(t * 1.7) * .05, { calm: q > 3 }); g.restore()
        if (q > 0) for (let i = 0; i < 2; i++) { const k = (t * .6 + i * .5) % 1; g.strokeStyle = `rgba(150,110,40,${.5 * (1 - k)})`; g.lineWidth = 1.4; g.beginPath(); g.ellipse(gx, gy + 3, 25 + k * 13, 8 + k * 5, 0, 0, Math.PI); g.stroke() }
        if (say) bubble(g, gx + 20, y - 40)
      } else {
        const k = ss(0, .55, q), f = clamp((q - .75) / 1.5), lx = mix(gx, 92, k), ly = mix(gy + 4, 96, k)
        if (q < 1.5) spoon(g, lx + ss(.8, 1.5, q) * 150, ly + 10 - Math.sin(ss(.7, .95, q) * 3.14) * 26 + ss(.9, 1.5, q) * 40, .2 + k * .5, -.55 - Math.sin(ss(.7, .95, q) * 3.14) * .35, false, 1.35)
        const x = lx + f * f * 130 * (f > 0 ? 1 : 0), y = ly - 4 - Math.sin(clamp(f * 1.5) * 3.14 * .62) * 62 + f * f * 10
        ghost(g, x, y, 1.5 + Math.sin(clamp(f * 1.35) * 3.14) * 1.5, f ? ss(0, .55, f) * 6.283 : Math.sin(t * 22) * .1, { mad: q > .6 })
        if (say) f > 0 ? bubble(g, x, Math.min(186, y + 78)) : bubble(g, x, y - 42)
      }
    } else if (scoop) drawScoop(g)
    if (broke) drawShards(g)
    if (strike) { const q = t - strike.at; if (q < .5) { const l = ss(.05, .5, q); spoon(g, sx(strike.x) + 8 + l * 120, sy(strike.z) - 6 - l * 110 + Math.sin(clamp(q / .12) * 3.14) * -5, l * 1.1, -.62 - l * .25, false) } }
    if (burnt) for (let i = 0; i < 9; i++) { const k = (t * .22 + i / 9) % 1; glow(g, 60 + rnd(i) * 80 + Math.sin(k * 5 + i) * 10, 110 - k * 120, 10 + k * 26, '190,180,172', .16 * Math.sin(k * 3.14)) }
    g.restore()
    if (egg >= 0) drawEgg(g, t - egg)
    g.restore()
  }
  return { ready, step, draw, tap, callGhost, fire, on: f => { says = f }, get state() { return { t, phase, hits: hits.length, bites, egg, burnt, guest: guest && guest.mode } } }
})()
