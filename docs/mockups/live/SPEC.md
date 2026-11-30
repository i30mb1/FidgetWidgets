# Spec for live widget mock-ups (Fidget Widgets, style «Точки»)

You write ONE OR MORE self-contained JS files `w/NN.js` (plain browser JS, no imports, no libraries).
The harness `index.html` (already written, read it) loads every file and draws each widget into a
canvas at home-screen proportions. The owner taps/swipes the mock-up in the browser to "try" the widget
before it is built for Android. Language of all on-widget text and captions: Russian.

## Registration

```js
W.push({
  id: "11",                     // concept number, two digits
  title: "Запотевшее стекло",
  size: "2x2",                  // "2x2" → logical canvas 260×260, "4x2" → 540×260
  about: "one-sentence caption under the widget: what the finger does",
  egg: "one sentence: the hidden condition and what happens",
  controls: [                   // optional stand-ins for sensors / data / time (browser can't read them)
    { type: "button", label: "Дунуть", on: (s) => {...} },
    { type: "range", label: "Температура, °C", min: 20, max: 50, value: 31, on: (s, v) => {...} },
  ],
  init(s) {},                   // s = your own state object (harness gives a fresh {} per widget); set fields on it
  frame(s, g, t, dt) {},        // draw one frame. g = CanvasRenderingContext2D already scaled to logical
                                //   size (260 or 540 wide, 260 high) and already cleared with the card colour.
                                //   t = seconds since start, dt = seconds since last frame (clamped ≤ 0.05)
  tap(s, x, y, t) {},           // logical coordinates
  swipe(s, x, y, dy, t) {},     // vertical swipe only (dy in logical px, + = down). Horizontal swipes do not exist on the home screen.
  triggerEgg(s, t) {},          // the harness has a «Пасхалка» button that calls this, so the owner can see the egg without earning it
});
```

The harness also calls `haptic()` (global function) — call it where the real widget would click (it flashes a tiny dot in the corner of the mock-up).

## Look («Точки», the app's minimal technological style — the owner rejected busy scenery and mascots)

Palette (use exactly these):
- card `#0b0b0c` (already filled), seat/cell `#17191c`, open `#101113`, lines `#222428`
- fg `#f1efe9`, dim `#8e8c86`, faint `#3a3d43`, accent red `#ff3b41`
- extra colours only when the concept is about that colour (aurora green, ISS sunlight, frost blue, metal), muted.
- Things are made of DOTS on a grid (circles r ≈ 0.35·pitch), thin lines, rounded cells. No gradients for decoration,
  no emoji, no images, no mascots, no characters.
- Numbers and clock digits: dot-matrix digits 5×7 (helper `dotDigits(g, text, x, y, pitch, colour)` is provided by the
  harness; supports 0-9 and ':' ). Labels: `label(g, text, x, y, colour, size, align)` helper, JetBrains Mono.
- Motion: springs and easing, no linear tweens; things settle. Smooth 60 fps.
- Easter egg (3–5 s, then back to normal by itself): glossy 2.5D, drawn live from formulas — volume from the trio
  «offset shadow + soft highlight + sharp white glint», perspective (grows and flies at the viewer), rotation,
  jelly wobble, particle bursts, flash, rings. Splats on glass are TAKEN by other widgets — do not use them.
  The egg moment gets one `haptic()` at its climax. After it, a cooldown of a few seconds before it can repeat.
- Card corner radius is handled by the harness; leave ~14 px margin from edges for important content.

## Constraints that mirror the real platform (keep the mock honest)
- Only taps and vertical swipes. No drag-and-hold, no horizontal gestures, no long press.
- Keep the scene drawable by circles/lines/text/paths — no pixel shaders, no getImageData per frame
  (an offscreen canvas that accumulates drawing IS allowed: the real widget has a persistent bitmap).
- Sensors / microphone / internet data are simulated through `controls`.

## Quality bar
Read the concept text you are given carefully and make the mock feel like the real thing: idle animation when nobody
touches it, a clear reaction to every tap, the egg reachable by the stated condition AND by the button.
Before finishing, run the smoke test: `node smoke.js w/NN.js` (provided) — it runs init/frame/tap/swipe/egg for 10 s of
simulated time on a stub canvas and must print OK. Then report in 3–5 lines what you built and any deviation from the concept.
