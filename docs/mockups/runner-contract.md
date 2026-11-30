# Runner ("Бегун"): sprite contract

The game code (`app/src/main/java/n7/fidgetwidgets/runner/Runner.kt`) moves these sprites by formulas.
One folder per style, all with the same file names and the same `meta.json` shape. A finished set to
compare with: `docs/mockups/paper-runner/export/` (its `meta.json`, its `shots/poses.png` and
`shots/game_check.png`).

Frame: 520×260 units, rendered at 3 px per unit (1560×780). All numbers in `meta.json` are PIXELS of
that frame. Ground line (where feet and obstacle bases stand): y = 206 units (618 px). The runner stands
at x = 110 units, faces and runs RIGHT. PNG, RGBA, tightly cropped unless said otherwise. No fringe from
matting.

## Sprites

Scenery (each scrolls sideways at its own speed: each must TILE SEAMLESSLY left to right with a period
of exactly 1560 px; export each exactly 1560 px wide; transparent where nothing is):
1. `sky.png`: 1560×780, opaque, does not scroll.
2. `far.png`, `mid.png`: far and nearer background strips. Any depth-of-field blur is baked into the strip.
3. `ground.png`: the ground he runs on: its running surface exactly at the ground line, reaching to the
   bottom of the frame.
4. `front.png`: a low foreground strip that passes IN FRONT of his feet, at most about 14 units above
   the ground line.
5. `cloud_a.png`, `cloud_b.png`: two free things that drift in the sky (clouds, or the style's equivalent).
For every strip give `y` (top) and `h` in meta.

The runner, in parts, each drawn in REST POSE (limb hanging straight down), so the code can swing them:
6. `torso.png`: body with head, no limbs.
7. `arm_back.png`, `arm_front.png`, `leg_back.png`, `leg_front.png`: whole limb, one piece each (the
   leg with its foot pointing right).
8. `face_ouch.png`: optional small patch for the face after a crash.
9. `runner_shadow.png`: soft contact shadow.

Obstacles (base centre on the ground line; a small contact shadow baked in). The visible body in units,
keep within ±3 because collisions use these sizes:
10. `ob_small.png` 26×28, `ob_tall.png` 26×46, `ob_wide.png` 60×28.
11. `bird_body.png`, `bird_wing.png`: the flying thing, moving LEFT (towards the runner), about 40×22
    units, its lowest point 62 units above the ground line; the wing (or rotor, or whatever flaps) is a
    separate piece with a pivot. If nothing flaps in this style, make `bird_wing.png` a small part that
    can rock about its pivot.

Bonus and effects:
12. `plane.png`: what he turns into for the bonus flight, pointing right, about 60 units long (paper
    style: a paper aeroplane; choose what fits this style).
13. `dust.png` (landing puff), `star.png` (circles over his head after a crash), `scrap.png` (a small
    bit for the trail behind the bonus flight).
14. `mock.png`: a 1560×780 composed still.

## `meta.json`, exact shape

```json
{
  "frame": 1560, "groundY": 618,
  "ink": "#45312A", "dim": "#7A6A5E", "accent": "#B8432F", "score": "center",
  "strips": { "far": {"y": 0, "h": 0}, "mid": {"y": 0, "h": 0}, "ground": {"y": 0, "h": 0}, "front": {"y": 0, "h": 0} },
  "clouds": { "cloud_a": {"w": 0, "h": 0}, "cloud_b": {"w": 0, "h": 0} },
  "puppet": {
    "torso":     {"w": 0, "h": 0, "feetX": 0, "feetY": 0},
    "arm_back":  {"w": 0, "h": 0, "px": 0, "py": 0, "ax": 0, "ay": 0},
    "arm_front": {"w": 0, "h": 0, "px": 0, "py": 0, "ax": 0, "ay": 0},
    "leg_back":  {"w": 0, "h": 0, "px": 0, "py": 0, "ax": 0, "ay": 0},
    "leg_front": {"w": 0, "h": 0, "px": 0, "py": 0, "ax": 0, "ay": 0},
    "face_ouch": {"w": 0, "h": 0, "ax": 0, "ay": 0},
    "shadow":    {"w": 0, "h": 0}
  },
  "obstacles": {
    "ob_small": {"w": 0, "h": 0, "bx": 0, "by": 0},
    "ob_tall":  {"w": 0, "h": 0, "bx": 0, "by": 0},
    "ob_wide":  {"w": 0, "h": 0, "bx": 0, "by": 0},
    "bird_body": {"w": 0, "h": 0, "cx": 0, "cy": 0},
    "bird_wing": {"w": 0, "h": 0, "px": 0, "py": 0, "ax": 0, "ay": 0}
  },
  "plane": {"w": 0, "h": 0}, "dust": {"w": 0, "h": 0}, "star": {"w": 0, "h": 0}, "scrap": {"w": 0, "h": 0}
}
```

- `ink`, `dim`, `accent`: colours for the words the code draws on this backdrop (the big score in `ink`,
  the small "рекорд" label in `dim`, "ПОЛЕТЕЛИ!" in `accent`). `score`: `"center"` or `"right"`: where at
  the top the big score number goes so that nothing in `sky.png` sits under it (the record label is
  always at the top left).
- `w, h`: sprite size. Limbs: `px, py` = the pivot inside the limb sprite; `ax, ay` = where that pivot
  sits inside the TORSO sprite. `torso.feetX, feetY` = the point in the torso sprite's coordinates that
  sits on the ground line when he stands (centre between the soles; below the sprite, so feetY > h).
  `face_ouch.ax, ay` = its top-left inside the torso sprite. Obstacles: `bx, by` = base-centre point
  inside the sprite. Bird: `cx, cy` = body centre; the body's lowest point is the sprite's bottom row;
  wing `px, py` pivot in the wing, `ax, ay` where it attaches inside the body sprite.
- Do not rename keys or change the structure. Omit `face_ouch` if you skip it.

## Checks to make (look at them)

- `shots/tile_check.png`: each strip drawn twice side by side, no seam.
- `shots/poses.png`: the runner assembled with PIL from the parts using only `meta.json`: 8 run phases
  (legs ±35° in opposite phase, arms opposite, torso leaning 6°), a jump pose, a crash pose lying on his back.
- `shots/game_check.png`: 520×260 at 1 px per unit and a 2× view: runner at x=110, each obstacle on the
  ground line, the flying thing 62 units up.
