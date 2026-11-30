# Aquarium ("Аквариум"): sprite contract

The game code (`app/src/main/java/n7/fidgetwidgets/aquarium/Aquarium.kt`) moves these sprites by formulas.
One folder per style, all with the same file names and the same `meta.json` shape.

The widget: a fish tank seen through its front glass. Four fish swim about by themselves. What the
player can do: tap the water and a food pellet drops in there and sinks, the fish race to it and one
eats it; tap a fish and it darts away in a burst of bubbles; tap the treasure chest and its lid opens
and lets out a column of bubbles; tap the snail and it hides in its shell; tap a plant and it shakes;
tap the lamp at the top and the light goes out for a while (night: the tank is dark, things glow).
Easter egg: something huge swims up behind and one giant eye looks in at you.

Frame: 520×260 units, rendered at 3 px per unit (1560×780). All numbers in `meta.json` are PIXELS of
that frame. PNG, RGBA, tightly cropped unless said otherwise. No fringe from matting (check on a light
and a dark backdrop). The widget has rounded corners (radius about 44 px at this size): keep things
that matter away from the corners.

## Sprites

1. `bg.png`: 1560×780, opaque. The inside of the tank with nothing that moves: water (lit from the
   top), the back wall, far plants and rocks, the sand bed along the bottom (its surface about 40 to 50
   units above the bottom of the frame). NO fish, NO chest, NO snail, NO near plants, NO bubbles, NO
   lamp, NO text. Keep the top-left calm: the code draws a small label there ("накормлены 12").
2. `night.png`: 1560×780, opaque: the same `bg.png` with the lamp off (dark, moonlit or with a faint
   glow from below). The code cross-fades to it.
3. `front.png`: 1560×780 RGBA overlay drawn over everything: the glass (soft reflections, a faint
   vignette, the tank's rim if the style has one). Mostly transparent; it must not hide the fish.
4. `lamp.png`: the lamp at the top of the tank, about 90 units wide, hanging in from the top edge near
   the right; and `lamp_glow.png`: its light (a soft cone or glow), drawn only while the lamp is on.
   Give where the lamp's top-left goes (`x, y`) and the glow's.
5. Four fish, `fish1` to `fish4`, each clearly its own species, colour and shape (one may be round and
   small, one long, one with big fins), facing RIGHT (the code mirrors them), 34 to 60 units long.
   Each in two parts: `fishN_body.png` (the whole fish without its tail fin) and `fishN_tail.png` (the
   tail fin, which the code wags about its pivot). Friendly faces, big eyes. In the night they should
   still read: light bellies, or bake a little glow into one species.
6. `chest_base.png` and `chest_lid.png`: a small treasure chest on the sand, about 56 units wide; the
   lid is a separate piece, drawn shut, with its hinge pivot at its back lower edge.
7. `snail_body.png` and `snail_shell.png`: a snail on the sand, about 30 units long, facing right; when
   it hides the code slides the body back under the shell.
8. `plant_a.png`, `plant_b.png`: two near plants, 70 to 110 units tall, rooted in the sand, each with
   its root point (the code sways and shakes them about it).
9. `food.png`: a food pellet or flake, about 7 units. `bubble.png`: one bubble, about 12 units, with a
   highlight. `heart.png`: a small heart, about 14 units (pops up when a fish has eaten).
10. Easter egg: `monster.png`: the dark blurred silhouette of something huge (a whale, a giant fish),
    about 500 units long, facing right, drawn BEHIND everything in the water; `eye.png`: one giant eye,
    about 150 units across, with an iris and a pupil that reads at once; it comes up to the glass.
11. `mock.png`: a 1560×780 composed still: all four fish, the chest slightly open with bubbles, the
    snail, both plants, a pellet sinking with a fish going for it, the lamp on, `front.png` over all.

## `meta.json`, exact shape

```json
{
  "frame": 1560, "sandY": 660, "waterY": 60,
  "ink": "#FFFFFF", "dim": "#CFE3F2", "accent": "#FFD24A",
  "lamp": {"w": 0, "h": 0, "x": 0, "y": 0}, "lamp_glow": {"w": 0, "h": 0, "x": 0, "y": 0},
  "fish": {
    "fish1": {"body": {"w": 0, "h": 0, "cx": 0, "cy": 0, "mx": 0, "my": 0}, "tail": {"w": 0, "h": 0, "px": 0, "py": 0, "ax": 0, "ay": 0}},
    "fish2": {"body": {}, "tail": {}}, "fish3": {"body": {}, "tail": {}}, "fish4": {"body": {}, "tail": {}}
  },
  "chest": {"base": {"w": 0, "h": 0, "x": 0, "y": 0}, "lid": {"w": 0, "h": 0, "px": 0, "py": 0, "ax": 0, "ay": 0}},
  "snail": {"body": {"w": 0, "h": 0, "ax": 0, "ay": 0}, "shell": {"w": 0, "h": 0, "bx": 0, "by": 0}},
  "plants": {"plant_a": {"w": 0, "h": 0, "rx": 0, "ry": 0, "x": 0, "y": 0}, "plant_b": {"w": 0, "h": 0, "rx": 0, "ry": 0, "x": 0, "y": 0}},
  "food": {"w": 0, "h": 0}, "bubble": {"w": 0, "h": 0}, "heart": {"w": 0, "h": 0},
  "monster": {"w": 0, "h": 0}, "eye": {"w": 0, "h": 0}
}
```

- `sandY`: where things standing on the sand have their base (the chest, the snail, the plants' roots).
  `waterY`: the water's surface (food drops in from there).
- `ink`, `dim`, `accent`: colours for the label the code draws on this backdrop.
- Fish: `body.cx, cy` = the body's middle (the fish is placed and mirrored about it); `body.mx, my` =
  its mouth; `tail.px, py` = the pivot inside the tail sprite; `tail.ax, ay` = where that pivot sits
  inside the BODY sprite. All fish keys have the same fields as `fish1`.
- Chest: `base.x, y` = where the base sprite's top-left goes in the frame; `lid.px, py` = the hinge
  inside the lid sprite; `lid.ax, ay` = where the hinge sits in the FRAME.
- Snail: `shell.bx, by` = the point inside the shell sprite that stands on the sand (bottom middle);
  `body.ax, ay` = where the body sprite's top-left goes relative to the shell sprite's top-left when
  the snail is out. The code moves the snail along the sand itself.
- Plants: `rx, ry` = the root point inside the sprite; `x, y` = where that root point is in the frame.
  Put one plant left of the middle and one near the right, not over the chest.
- Lamp and glow: `x, y` = top-left in the frame.

## Checks to make (look at them)

- `shots/assembled.png`: everything put together with PIL from the parts using only `meta.json`: each
  fish facing right and mirrored, tails at -25°, 0° and +25°; the chest shut and with the lid at 70°;
  the snail out and hidden; day and night; at 520×260 (1 px per unit) and at 2×.
- `shots/fringe.png`: every free sprite on a light and on a dark backdrop.
