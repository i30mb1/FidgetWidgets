// where points of the moving half land on the card, one entry per sprite step
const PATHS = {"seat": [[0.5349, 0.4681], [0.5334, 0.4691], [0.532, 0.4704], [0.5306, 0.472], [0.5296, 0.4738], [0.5289, 0.4755], [0.5286, 0.4769], [0.5286, 0.4779], [0.5289, 0.4783], [0.5293, 0.4782], [0.5298, 0.4775], [0.5304, 0.4763], [0.531, 0.4748], [0.5314, 0.4732], [0.5317, 0.4716], [0.5316, 0.4704], [0.531, 0.47], [0.53, 0.4706], [0.5284, 0.4725], [0.5268, 0.4749], [0.5251, 0.4776], [0.5234, 0.4805]], "left": [[0.3667, 0.4582], [0.3654, 0.4591], [0.3641, 0.4602], [0.3629, 0.4617], [0.3619, 0.4633], [0.3613, 0.4649], [0.3609, 0.4663], [0.3608, 0.4673], [0.3608, 0.4679], [0.361, 0.4681], [0.3613, 0.4678], [0.3617, 0.4672], [0.362, 0.4664], [0.3622, 0.4654], [0.3622, 0.4645], [0.362, 0.464], [0.3614, 0.464], [0.3604, 0.465], [0.359, 0.467], [0.3576, 0.4694], [0.3561, 0.472], [0.3546, 0.4749]], "right": [[0.6807, 0.5141], [0.6795, 0.515], [0.6782, 0.5161], [0.6769, 0.5175], [0.676, 0.5191], [0.6753, 0.5206], [0.6749, 0.522], [0.6747, 0.5231], [0.6747, 0.5238], [0.6748, 0.524], [0.675, 0.5239], [0.6752, 0.5235], [0.6754, 0.5228], [0.6756, 0.5221], [0.6755, 0.5214], [0.6752, 0.5211], [0.6746, 0.5214], [0.6736, 0.5225], [0.6722, 0.5246], [0.6707, 0.5271], [0.6692, 0.5299], [0.6676, 0.5328]], "gap": [[0.4893, 0.5336], [0.4893, 0.5266], [0.4894, 0.5199], [0.4894, 0.5133], [0.4893, 0.5072], [0.4893, 0.5014], [0.4893, 0.4959], [0.4893, 0.4907], [0.4894, 0.4857], [0.4893, 0.481], [0.4893, 0.4765], [0.4893, 0.4724], [0.4893, 0.4683], [0.4894, 0.4647], [0.4893, 0.4612], [0.4893, 0.4579], [0.4893, 0.4549], [0.4893, 0.4522], [0.4893, 0.4497], [0.4893, 0.4476], [0.4893, 0.4459], [0.4893, 0.4444]]}
// The flytrap widget, drawn the way the phone would draw it: ready-made sprites moved by formulas.
// Card is 200x200 units. TrapWidget.draw() can be called for several canvases, the state is one.
const TrapWidget = (() => {
  const CELL = 448, N = 22, P = PATHS
  const img = {}, names = { trap: 'trap.webp', near: 'near.webp', fly: 'fly.webp', jin: 'jaw_in.webp', jout: 'jaw_out.webp' }
  const ready = Promise.all(Object.entries(names).map(([k, f]) => new Promise((ok, no) => { const i = new Image(); i.onload = ok; i.onerror = no; i.src = f; img[k] = i })))
  const clamp = (x, a = 0, b = 1) => Math.min(b, Math.max(a, x)), mix = (a, b, k) => a + (b - a) * k
  const ss = (a, b, x) => { x = clamp((x - a) / (b - a)); return x * x * (3 - 2 * x) }
  const bell = (x, c, w) => Math.exp(-(((x - c) / w) ** 2))

  let t = 0, c = 0, phase = 'open', at = 0, from = 0, shake = 0, poke = -9
  let inside = null            // what the trap holds: 'fly' | 'ghost' | null
  let eaten = 0, egg = -1, say = null, says = () => {}
  const fly = { mode: 'away', at: 0, x: -20, y: 20, wait: 1.2, spot: 0, flip: 1, stay: 3, sx: 0, sy: 0 }
  const ghost = { mode: 'no', at: 0, x: 0, y: 0 }
  const tell = k => says(k)

  const point = (arr, cc) => { const f = clamp(cc) * (N - 1), i = Math.min(N - 2, f | 0), k = f - i; return [200 * mix(arr[i][0], arr[i + 1][0], k), 200 * mix(arr[i][1], arr[i + 1][1], k)] }
  // a spot on the far half that turns together with it; w goes from -1 (left) to 1 (right)
  const onLobe = (w, cc) => { const a = point(w < 0 ? P.left : P.right, cc), s = point(P.seat, cc), k = Math.abs(w); return [mix(s[0], a[0], k), mix(s[1], a[1], k)] }

  function snap() {
    if (phase !== 'open' || egg >= 0) { poke = t; return }
    phase = 'snap'; at = t; from = c
    try { navigator.vibrate && navigator.vibrate(18) } catch (e) {}
    if (ghost.mode === 'sit') { inside = 'ghost'; ghost.mode = 'caught'; ghost.at = t; say = null; tell('ghostCaught') }
    else if (fly.mode === 'sit') { inside = 'fly'; fly.mode = 'caught'; fly.at = t; tell('caught') }
    else { if (fly.mode === 'in') { fly.mode = 'out'; fly.at = t; fly.sx = fly.x; fly.sy = fly.y } tell('miss') }
  }
  const open = () => { phase = 'reopen'; at = t; from = c }
  function callFly() { if (fly.mode === 'away') fly.wait = 0 }
  function callGhost() {
    if (ghost.mode !== 'no' || egg >= 0) return
    if (fly.mode === 'in' || fly.mode === 'sit') { fly.mode = 'out'; fly.at = t; fly.sx = fly.x; fly.sy = fly.y }
    ghost.mode = 'in'; ghost.at = t; tell('ghost')
  }
  function bite() { if (egg < 0 && phase === 'open' && ghost.mode === 'no') { egg = t; fly.mode = 'away'; fly.at = t; fly.wait = 7; tell('egg') } }

  function step(dt) {
    t += dt
    const a = t - at
    if (phase === 'snap') { c = mix(from, 1, clamp(a / .1) ** 1.7); if (a >= .1) { phase = 'shut'; at = t; shake = t } }
    else if (phase === 'shut') {
      const hold = inside === 'fly' ? 2.5 : inside === 'ghost' ? 3.6 : .55
      if (a > hold) {
        if (inside === 'fly') { eaten++; tell('eaten') }
        if (inside === 'ghost') { ghost.mode = 'spat'; ghost.at = t; say = null }
        inside = null; open()
      }
    } else if (phase === 'reopen') {
      const d = ghost.mode === 'spat' ? .28 : 1.5
      c = mix(from, 0, ss(0, d, a)); if (a > d) { phase = 'open'; at = t; c = 0; if (eaten >= 5) { eaten = 5; bite() } }
    }
    // the fly
    const f = t - fly.at
    if (fly.mode === 'away') {
      if (f > fly.wait && egg < 0 && ghost.mode === 'no' && phase === 'open') {
        Object.assign(fly, { mode: 'in', at: t, flip: Math.random() < .5 ? -1 : 1, spot: Math.random() * 1.3 - .65, stay: 2.2 + Math.random() * 2.2 })
      }
    } else if (fly.mode === 'in') {
      const k = clamp(f / 1.9), e = k * k * (3 - 2 * k), [gx, gy] = onLobe(fly.spot, c), r = (1 - k) * 26
      fly.x = mix(fly.flip > 0 ? -25 : 225, gx, e) + Math.sin(f * 7.3) * r
      fly.y = mix(18, gy, e) + Math.cos(f * 6.1) * r * .8 - Math.sin(Math.PI * k) * 14
      if (k >= 1) { fly.mode = 'sit'; fly.at = t; tell('sit') }
    } else if (fly.mode === 'sit') {
      const go = clamp((f - .4) / (fly.stay - .8)), w = fly.spot + fly.flip * .34 * go
      const [x, y] = onLobe(clamp(w, -1, 1), c); fly.x = x; fly.y = y; fly.walk = go > 0 && go < 1
      if (f > fly.stay) { fly.mode = 'out'; fly.at = t; fly.sx = fly.x; fly.sy = fly.y }
    } else if (fly.mode === 'caught') {
      const [x, y] = onLobe(clamp(fly.spot, -1, 1), c); fly.x = x; fly.y = y
      if (!inside) { fly.mode = 'away'; fly.at = t; fly.wait = 1.8 }
    } else if (fly.mode === 'out') {
      const k = clamp(f / .9)
      fly.x = fly.sx + fly.flip * 150 * k * k + Math.sin(f * 15) * 6; fly.y = fly.sy - 190 * k ** 1.4
      if (k >= 1) { fly.mode = 'away'; fly.at = t; fly.wait = 1.4 + Math.random() * 1.6 }
    }
    // Glitch
    const g = t - ghost.at, seat = onLobe(.05, c)
    if (ghost.mode === 'in') {
      const k = ss(0, 1.8, g); ghost.x = mix(235, seat[0], k); ghost.y = mix(30, seat[1] - 14, k) + Math.sin(t * 3) * 4 * (1 - k * .6)
      if (g > 1.9) { ghost.mode = 'sit'; ghost.at = t; say = ['о, мягко', 2.4] ; say.at = t }
    } else if (ghost.mode === 'sit') {
      ghost.x = seat[0]; ghost.y = seat[1] - 14 + Math.sin(t * 3) * 1.6
      if (g > 3.2 && phase === 'open') snap()
    } else if (ghost.mode === 'caught') {
      ghost.x = seat[0]; ghost.y = seat[1]
      if (!say && g > 1) { say = ['ПУСТИ', 2.3]; say.at = t }
    } else if (ghost.mode === 'spat') {
      // out of the mouth and at the viewer, then he shakes it off and leaves
      const k = clamp(g / .55), q = clamp((g - 2.6) / 1.1)
      ghost.x = mix(mix(seat[0], 118, k), 260, q * q); ghost.y = mix(98, 84, k) - Math.sin(k * Math.PI) * 52 - q * 30 + Math.sin(t * 3) * 3
      if (g > .8 && !say && g < 2) { say = ['тьфу, слюни', 1.7]; say.at = t }
      if (g > 3.7) { ghost.mode = 'no'; fly.mode = 'away'; fly.at = t; fly.wait = 1; tell('ghostGone') }
    }
    if (say && t - say.at > say[1]) say = null
    if (egg >= 0 && t - egg > 4.6) { egg = -1; eaten = 0; fly.mode = 'away'; fly.at = t; fly.wait = 1.6; tell('idle') }
  }

  // ---- drawing
  const cell = (g, im, i) => g.drawImage(im, i % 6 * CELL, (i / 6 | 0) * CELL, CELL, CELL, 0, 0, 200, 200)
  function layer(g, im, cc) {
    const f = clamp(cc) * (N - 1), i = f | 0, k = f - i
    cell(g, im, i); if (k > .02 && i < N - 1) { g.globalAlpha = k; cell(g, im, i + 1); g.globalAlpha = 1 }
  }
  function drawFly(g, x, y, s, flying, dark) {
    g.save(); g.translate(x, y); g.scale(fly.flip * s, s)
    if (flying) {
      g.rotate(Math.sin(t * 9) * .18)
      // wings too fast to see
      for (let i = 0; i < 2; i++) { g.save(); g.translate(-8, -8); g.rotate(-2.2 + i * 1.35 + Math.sin(t * 90 + i) * .25); g.fillStyle = 'rgba(214,232,240,.3)'; g.beginPath(); g.ellipse(15, 0, 17, 6.5, 0, 0, 7); g.fill(); g.restore() }
    }
    const fr = flying ? 0 : fly.walk ? (t * 14 | 0) % 6 : (t % 1.7 < .25 ? (t * 20 | 0) % 2 : 0)
    if (dark) g.filter = `brightness(${1 - dark})`
    g.drawImage(img.fly, fr * 256, 0, 256, 256, -43, -43, 86, 86)
    g.restore()
  }
  const U = 13, BAR = [.92, .7, .48, .26]
  function eyes(g, look, blink, col) {
    g.fillStyle = col
    for (const s of [-1, 1]) { g.beginPath(); const h = U * .42 * blink; g.roundRect(s * U * .42 + look * 2 - U * .14, U * .95 - h / 2, U * .28, Math.max(1, h), U * .14); g.fill() }
  }
  function drawGhost(g, x, y, s, rot, mad) {
    const blink = t % 2.9 < .12 ? .1 : mad ? .55 : 1
    g.save(); g.translate(x, y); g.rotate(rot); g.scale(s, s); g.translate(0, -U * 1.4)
    const body = new Path2D(); body.moveTo(-U, U); body.arc(0, U, U, Math.PI, 0); body.lineTo(U * .94, U * 1.75); body.lineTo(-U * .94, U * 1.75); body.closePath()
    const gl = g.createRadialGradient(-U * .38, U * .5, 1, -U * .2, U * .8, U * 2); gl.addColorStop(0, '#fffbf4'); gl.addColorStop(.55, '#e9e2d8'); gl.addColorStop(1, '#9c94a6')
    g.save(); g.shadowColor = 'rgba(0,0,0,.5)'; g.shadowBlur = 8; g.shadowOffsetY = 3; g.fillStyle = gl; g.fill(body); g.restore()
    BAR.forEach((w, i) => { const sway = Math.sin(t * 4 - i * .8) * (1 + i * .8); g.fillStyle = gl; g.beginPath(); g.roundRect(-w * U + sway, U * (1.85 + i * .3), 2 * w * U, U * .2, U * .1); g.fill() })
    g.fillStyle = 'rgba(255,255,255,.85)'; g.beginPath(); g.ellipse(-U * .45, U * .33, U * .16, U * .08, -.5, 0, 7); g.fill()
    g.fillStyle = 'rgba(240,140,154,.45)'; for (const k of [-1, 1]) { g.beginPath(); g.ellipse(k * U * .62, U * 1.38, U * .13, U * .07, 0, 0, 7); g.fill() }
    eyes(g, Math.sin(t * .9), blink, '#1b1720'); g.restore()
  }
  function bubble(g, text, x, y, a) {
    g.save(); g.globalAlpha = a; g.font = '600 11px Onest, system-ui, sans-serif'; const w = g.measureText(text).width + 16
    x = clamp(x - w / 2, 8, 192 - w); g.fillStyle = '#f6f2ea'; g.beginPath(); g.roundRect(x, y - 19, w, 19, 9.5); g.fill()
    g.fillStyle = '#17130f'; g.textBaseline = 'middle'; g.fillText(text, x + 8, y - 9); g.restore()
  }
  function jaw(g, up, y, s) {
    g.save(); g.translate(up ? 108 : 98, y); g.scale(s, up ? -s : s); if (up) g.scale(-1, 1)
    g.drawImage(img.jin, -112, -44, 224, 224); g.restore()
  }

  function draw(g, W) {
    g.save(); g.setTransform(W / 200, 0, 0, W / 200, 0, 0); g.clearRect(0, 0, 200, 200)
    g.beginPath(); g.roundRect(0, 0, 200, 200, 33); g.clip(); g.fillStyle = '#141416'; g.fillRect(0, 0, 200, 200)
    const bg = g.createRadialGradient(100, 96, 8, 100, 96, 98); bg.addColorStop(0, 'rgba(72,96,30,.34)'); bg.addColorStop(1, 'rgba(20,20,22,0)'); g.fillStyle = bg; g.fillRect(0, 0, 200, 200)

    const e = egg < 0 ? -1 : t - egg
    // how the closed trap is moved from inside
    let sx = 0, sy = 0, rot = Math.sin(t * 1.1) * .012, big = 1
    const since = t - shake, hit = Math.exp(-since * 9) * Math.sin(since * 60)
    if (since < 1) { sy += hit * 4; rot += hit * .03 }
    const pk = t - poke; if (pk < .6) { const w = Math.exp(-pk * 7) * Math.sin(pk * 38); sx += w * 3; rot += w * .05 }
    const a = t - at
    if (phase === 'shut' && inside) {
      const n = inside === 'ghost' ? 5 : 3, every = inside === 'ghost' ? .62 : .55
      for (let i = 0; i < n; i++) { const q = a - .25 - i * every; if (q > 0 && q < .42) { const w = Math.sin(q * 44) * Math.exp(-q * 6) * (1 - i * .13); sx += w * 5; rot += w * .06; big += Math.sin(q / .42 * Math.PI) * .03 } }
      if (inside === 'fly') big -= bell(a, 2.2, .12) * .05                       // the gulp
      else big += ss(3.1, 3.55, a) * .09 * (1 + Math.sin(t * 70) * .15)          // about to spit
    }
    if (ghost.mode === 'spat') { const q = t - ghost.at; big -= Math.exp(-q * 6) * Math.cos(q * 24) * .07 }
    let cc = c, fade = 1
    if (e >= 0) {
      // leans back, then goes for the glass
      const back = ss(0, .55, e) * (1 - ss(.6, .72, e)), go = ss(.6, .86, e), home = ss(2.9, 3.6, e)
      big = e < 2.6 ? 1 - back * .16 + go * 1.9 : mix(.55, 1, home) + Math.sin(clamp((e - 3.5) / .6) * Math.PI) * .03
      sy += back * 8 - (e < 2.6 ? go * 6 : 0); fade = e < 2.6 ? 1 - ss(.8, .9, e) : 1; cc = e < 2.6 ? 0 : 1 - ss(3.6, 4.4, e)
    }
    if (fade > 0) {
      g.save(); g.globalAlpha = 1
      g.translate(100 + sx, 104 + sy); g.rotate(rot); g.scale(big, big); g.translate(-100, -100)
      layer(g, img.trap, cc)
      const held = fly.mode === 'caught' || ghost.mode === 'caught'
      if (fly.mode === 'sit' || fly.mode === 'caught') {
        const k = fly.mode === 'caught' ? c : 0
        g.fillStyle = `rgba(20,0,4,${.42 * (1 - k)})`; g.beginPath(); g.ellipse(fly.x - 2, fly.y + 7, 17, 6, .25, 0, 7); g.fill()
        if (k < .97) drawFly(g, fly.x, fly.y - 2, 1 - k * .25, false, k * .7)
      }
      if (ghost.mode === 'sit' || ghost.mode === 'caught') {
        if (c < .9) drawGhost(g, ghost.x, ghost.y, 1.2 - c * .35, 0)
        else { // only the eyes in the slit
          const p = point(P.gap, 1), q = t - ghost.at; g.save(); g.translate(p[0] + Math.sin(q * 1.7) * 9, p[1] + 2); g.rotate(.1); g.scale(1.3, 1.3); g.translate(0, -U * .95)
          g.shadowColor = '#fff'; g.shadowBlur = 5; eyes(g, Math.sin(q * 5), q % .9 < .1 ? .1 : .8, '#fffaf0'); g.restore()
        }
      }
      if (held) layer(g, img.near, cc)
      g.restore()
      if (fade < 1) { g.globalAlpha = 1 - fade; g.fillStyle = '#100205'; g.fillRect(0, 0, 200, 200); g.globalAlpha = 1 }
    }
    if (fly.mode === 'in' || fly.mode === 'out') drawFly(g, fly.x, fly.y, fly.mode === 'out' ? 1 + (t - fly.at) * .7 : 1, true)
    if (ghost.mode === 'in') drawGhost(g, ghost.x, ghost.y, 1.2, .06 * Math.sin(t * 3))
    if (ghost.mode === 'spat') {
      const q = t - ghost.at, fl = Math.sin(clamp(q / .75) * Math.PI)
      drawGhost(g, ghost.x, ghost.y, 1.2 + fl * 1.7, clamp(q / .75) * 6.283 + (q > .8 && q < 1.4 ? Math.sin(q * 50) * .12 : 0), q < 2.6)
    }
    if (e >= .74 && e < 3.75) {
      // both jaws slam on the glass, chew twice, let go
      const shut = clamp((e - .78) / .12) ** 2, chew = (bell(e, 1.72, .13) + bell(e, 2.22, .13)) * 26, off = ss(2.85, 3.5, e) * 150
      const gap = (1 - shut) * 130 + chew + off, jolt = Math.exp(-(e - .9) * 7) * Math.sin((e - .9) * 70) * (e > .9 ? 5 : 0)
      g.save(); g.translate(jolt, jolt * .6)
      g.fillStyle = `rgba(16,2,5,${(1 - ss(2.9, 3.4, e)) * ss(.78, .9, e) * .92})`; g.fillRect(-10, -10, 220, 220)
      jaw(g, true, 138 - gap, 1.12); jaw(g, false, 62 + gap, 1.12); g.restore()
    }
    if (say) { const q = t - say.at, al = clamp(q / .12) * clamp((say[1] - q) / .2); const gx = ghost.mode === 'caught' ? 100 : ghost.x; bubble(g, say[0], gx + (ghost.mode === 'caught' ? sx : 24), ghost.mode === 'caught' ? 40 : ghost.y - 26, al) }
    // eaten flies, the only counter
    if (e < 0) for (let i = 0; i < 5; i++) { g.globalAlpha = i < eaten ? 1 : .16; if (i >= eaten) g.filter = 'grayscale(1)'; g.drawImage(img.fly, 0, 0, 256, 256, 59 + i * 17, 173, 15, 15); g.filter = 'none' }
    g.globalAlpha = 1; g.restore()
  }
  return { ready, step, draw, snap, callFly, callGhost, bite, on: f => { says = f }, get state() { return { t, c, phase, fly: fly.mode, ghost: ghost.mode, eaten, egg } } }
})()
