# Work and rest countdown ("Смена"): sprite contract

A widget that counts down: during working hours, how long until the end of work; the rest of the time,
how long until work starts again. The picture changes with it: at work a little person sits at a desk,
at rest the same person lies on a sofa at home. Things can be tapped, each answers in its own way, and
every day a new thing appears on a shelf.

The game code (`app/src/main/java/n7/fidgetwidgets/shift/Shift.kt`) moves these sprites by formulas.
Frame: 520×260 units, rendered at 3 px per unit (1560×780). All numbers in `meta.json` are PIXELS of
that frame. PNG, RGBA, tightly cropped unless said otherwise; no fringe from matting. The widget has
rounded corners (radius about 44 px at this size): keep things that matter away from the corners.

## Layout (the same in both scenes, so the countdown does not jump)

- LEFT 45% of the frame: the countdown. A calm area of the wall with, from the top: a caption tag,
  the big digits `HH:MM:SS`, and a row of ten progress pips. Nothing else there.
- RIGHT 55%: the scene with the person.
- A shelf on the wall at the top right of the scene with room for eight small things in a row (each
  about 22 units wide): it is in BOTH backgrounds at exactly the same place.

## Sprites

Backgrounds (1560×780, opaque), with nothing that moves and nothing listed below baked in:
1. `bg_work.png`: an office corner by day: wall, window, the desk's far part, the chair, the empty shelf.
2. `bg_rest.png`: a living room in the evening: wall, a warm lamp, the sofa, a small table, the same
   empty shelf at the same place.

The countdown (shared by both scenes; must read on both backgrounds):
3. `digit_0.png` ... `digit_9.png`: ten digits in one box size (about 34 units wide, 46 tall), thick
   cut card numerals; `colon.png` in a box of the same height.
4. `cap_work.png`: a tag with the words «до конца работы»; `cap_rest.png`: «до работы»;
   `cap_free.png`: «выходной». All in one box size, about 150 units wide, 24 tall. Exact spelling,
   Russian, lower case.
5. `pip_on.png`, `pip_off.png`: one progress pip, lit and unlit (about 14 units), same box.

The work scene (drawn over `bg_work.png`):
6. `w_body.png`: the person sitting at the desk, torso without head and arms, seen from the side or
   three-quarters, facing LEFT-ish towards a monitor or simply facing us; `w_head.png`: the head
   (pivot at the neck: it nods and shakes); `w_arm_a.png`, `w_arm_b.png`: the two arms, each one
   piece, pivot at the shoulder, hands down on the keyboard in rest pose (the code makes them type).
7. `desk.png`: the near part of the desk with the keyboard, drawn OVER the person's lap and hands' lower part.
8. `monitor.png`: the monitor (or laptop) on the desk; `screen_a.png`: its screen at work (a chart, lines of
   text); `screen_b.png`: the screen caught off-duty (a cat picture), same box: the code swaps them.
9. `mug.png`: a mug on the desk; `steam.png`: a wisp of steam (about 14 units).
10. `sheet.png`: ONE sheet of paper lying flat (about 44 units wide, 6 thick as drawn): the code
    stacks up to twelve of them into the in-tray pile (the less work is left, the lower the pile) and
    throws them about in the easter egg. Give where the bottom sheet goes.

The rest scene (drawn over `bg_rest.png`):
11. `r_body.png`: the same person lying on the sofa, without the head and without the near leg;
    `r_head.png` (pivot at the neck); `r_leg.png`: the near leg, pivot at the hip, which swings lazily.
12. `cat_body.png`, `cat_tail.png`: a cat sitting on the sofa's back or arm; the tail is separate
    (pivot at its base).
13. `tv.png`: a small TV or tablet on the table with its screen dark; `tv_a.png`, `tv_b.png`: two
    different pictures for its screen, same box (the code flickers and swaps them).
14. `bowl.png`: a bowl of popcorn on the table; `corn.png`: one piece of popcorn (about 8 units).
15. `zzz.png`: a small "z" (about 12 units) that floats up when the person is asleep (late hours).
16. `feather.png`: one feather (about 16 units), for the easter egg (a pillow bursts).
17. `heart.png`: a small heart (about 14 units).

Day by day (one sprite each, they stand on the shelf in this order, about 22 units wide, 26 tall at most):
18. `day_plant.png`, `day_duck.png`, `day_frame.png` (a photo frame), `day_cactus.png`,
    `day_trophy.png`, `day_globe.png`, `day_robot.png`, `day_rocket.png`.

19. `mock_work.png`, `mock_rest.png`: 1560×780 composed stills of both scenes with the countdown
    (for example «до конца работы» 03:24:10 with 6 pips lit; «до работы» 13:05:42), four things on the shelf.

## `meta.json`, exact shape

```json
{
  "frame": 1560,
  "clock": {"w": 0, "h": 0, "colonW": 0, "x": 0, "y": 0, "gap": 0},
  "caption": {"w": 0, "h": 0, "x": 0, "y": 0},
  "pips": {"w": 0, "h": 0, "x": 0, "y": 0, "step": 0},
  "shelf": {"x": 0, "y": 0, "step": 0},
  "work": {
    "body": {"w": 0, "h": 0, "x": 0, "y": 0},
    "head": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "arm_a": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "arm_b": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "desk": {"w": 0, "h": 0, "x": 0, "y": 0},
    "monitor": {"w": 0, "h": 0, "x": 0, "y": 0},
    "screen": {"w": 0, "h": 0, "x": 0, "y": 0},
    "mug": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "steam": {"w": 0, "h": 0},
    "sheet": {"w": 0, "h": 0, "x": 0, "y": 0, "rise": 0}
  },
  "rest": {
    "body": {"w": 0, "h": 0, "x": 0, "y": 0},
    "head": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "leg": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "cat_body": {"w": 0, "h": 0, "x": 0, "y": 0},
    "cat_tail": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "tv": {"w": 0, "h": 0, "x": 0, "y": 0},
    "tv_screen": {"w": 0, "h": 0, "x": 0, "y": 0},
    "bowl": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "corn": {"w": 0, "h": 0}, "zzz": {"w": 0, "h": 0}, "feather": {"w": 0, "h": 0}, "heart": {"w": 0, "h": 0}
  },
  "days": {"plant": {"w": 0, "h": 0}, "duck": {"w": 0, "h": 0}, "frame": {"w": 0, "h": 0}, "cactus": {"w": 0, "h": 0},
           "trophy": {"w": 0, "h": 0}, "globe": {"w": 0, "h": 0}, "robot": {"w": 0, "h": 0}, "rocket": {"w": 0, "h": 0}}
}
```

Rules for the numbers:
- Where a part has `x, y` and NO `px, py`: `x, y` is where the sprite's TOP-LEFT goes in the frame.
- Where a part has `px, py`: that is its pivot (or base point) inside the sprite, and `x, y` is where
  that pivot is in the frame. (Head: the neck. Arms: the shoulder. Leg: the hip. Tail: its base. Mug
  and bowl: bottom middle, they hop when tapped.)
- `clock`: `w, h` = one digit's box; `colonW` = the colon's width; `x, y` = the CENTRE of the whole
  `HH:MM:SS` group; `gap` = space between neighbouring boxes (may be negative).
- `caption`: the tags' box and its top-left. `pips`: one pip's box, the top-left of the FIRST pip, and
  `step` = the distance from one pip's left edge to the next (ten pips in a row).
- `shelf`: `x, y` = where the bottom-middle of the FIRST thing stands; `step` = the distance to the
  next. The day sprites stand on it by their bottom middle.
- `sheet`: `x, y` = the top-left of the BOTTOM sheet of the pile; `rise` = how much higher each next
  sheet lies.
- `screen` and `tv_screen`: the box both screen pictures are drawn into.

## Checks to make (look at them)

- `shots/assembled.png`: both scenes put together with PIL using only `meta.json`: work with arms at
  0° and ±12°, head at ±8°, piles of 12, 6 and 1 sheets, both screens; rest with the leg at 0° and 20°,
  the tail at ±25°, both TV pictures; the countdown with each caption; shelf with 0 and 8 things;
  at 520×260 (1 px per unit) and at 2×.
- `shots/fringe.png`: every free sprite on a light and on a dark backdrop.
