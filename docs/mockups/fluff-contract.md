# Fluff vacuum ("Пухосос"): sprite contract

The game code (`app/src/main/java/n7/fidgetwidgets/fluff/Fluff.kt`) moves these sprites by formulas.
One folder per style, all with the same file names and the same `meta.json` shape.

Frame: 520×260 units, rendered at 3 px per unit (1560×780). All numbers in `meta.json` are PIXELS of
that frame. Ground line (where the wheels stand and the fluff lies): about y = 204 units (612 px); put
the real value in `groundY`. PNG, RGBA, tightly cropped unless said otherwise. No dark or light fringe
from matting (check on a light and a dark backdrop).

## Sprites

1. `bg.png`: 1560×780, opaque. Everything that never moves: sky, far layers, courtyard, the ground
   surface. NO robot, NO fluff anywhere (not in the air, not on the ground), NO label or gauge.
2. `ground.png`: the front face of the ground, from the ground line down to the bottom of the frame,
   1560 px wide, opaque or with a soft top edge. It is drawn OVER the fluff heaps, so that a heap sinks
   into the ground as it is sucked away. Give its top `y`.
3. `heap_a.png`, `heap_b.png`: two soft mounds of poplar fluff, each about 100 units wide and 60 high,
   rounded top, with shading and a few seed specks so it reads as fluff and not snow. The code draws 13
   of them side by side (40 units apart, overlapping) and slides each one up and down. The bottom third
   will usually be hidden under `ground.png`, so the bottom edge need not be pretty. Give the top-centre
   point `tx, ty` inside the sprite (the peak).
4. `tuft_a.png`, `tuft_b.png`, `tuft_c.png`: single flying tufts, about 10 to 14 units across, a tiny
   seed in the middle, soft fuzzy edge.
5. `puff.png`: a big soft ball of fluff, about 60 units across (the sneeze throws these at the viewer,
   scaled up).
6. The robot, facing RIGHT (the code mirrors it for the left), in parts:
   - `body.png`: the whole robot without wheels and without the fluff inside the tank: body, face,
     hose and nozzle, the tank's glass dome (see-through where it is glass). Nozzle in working pose,
     down near the ground in front.
   - `wheel.png`: one wheel (the code spins it), with something on it that shows the turning.
   - `fill.png`: the fluff inside the tank when it is FULL, shaped to the inside of the tank. The code
     draws it over the body, scaled in height from its bottom edge by how full the tank is.
   - `robot_shadow.png`: soft contact shadow on the ground under the robot.
7. `mock.png`: a 1560×780 composed still of the whole scene (for the atlas).

## `meta.json`, exact shape

```json
{
  "frame": 1560, "groundY": 612,
  "ink": "#F4F4F5", "dim": "#8A8A93", "accent": "#D71921",
  "ground": {"y": 0, "h": 0},
  "heaps": { "heap_a": {"w": 0, "h": 0, "tx": 0, "ty": 0}, "heap_b": {"w": 0, "h": 0, "tx": 0, "ty": 0} },
  "tufts": { "tuft_a": {"w": 0, "h": 0}, "tuft_b": {"w": 0, "h": 0}, "tuft_c": {"w": 0, "h": 0} },
  "puff": {"w": 0, "h": 0},
  "robot": {
    "body":   {"w": 0, "h": 0, "feetX": 0, "feetY": 0, "nozX": 0, "nozY": 0},
    "wheel":  {"w": 0, "h": 0, "ax": 0, "ay": 0, "bx": 0, "by": 0},
    "fill":   {"w": 0, "h": 0, "ax": 0, "ay": 0},
    "shadow": {"w": 0, "h": 0}
  }
}
```

- `ink`, `dim`, `accent`: colours for the label on this backdrop ("собрано 128" is drawn by the code at
  the top left in `dim`, the number in `ink`, "АПЧХИ!" in `accent`). Keep the top-left corner of `bg.png`
  calm so the label reads.
- `body.feetX, feetY`: the point in the body sprite's coordinates that sits on the ground line, under
  the robot's middle (between the wheels at the bottom of the wheels; it may lie below the sprite).
- `body.nozX, nozY`: the mouth of the nozzle, in the body sprite's coordinates.
- `wheel.ax, ay` and `wheel.bx, by`: the centres of the back and the front wheel, in the body sprite's
  coordinates. The wheel sprite is drawn centred there.
- `fill.ax, ay`: the bottom-centre of the fluff inside the tank, in the body sprite's coordinates.
- `shadow`: drawn centred under `feetX` on the ground line.

## Checks to make (look at them)

- `shots/assembled.png`: the robot put together with PIL from the parts using only `meta.json`, on
  `bg.png`, with 13 heaps at different heights and `ground.png` over them, the tank at 0%, 50%, 100%,
  and once mirrored. At 520×260 (1 px per unit) and at 2×.
- `shots/fringe.png`: every free sprite on a light and on a dark backdrop.
