# "Поймать 6-7" (catch 6-7): sprite contract

A reaction game on a 4×2 home-screen widget. A big two-digit board flips to a new number several
times a second. When it shows **67** the player must tap the board before it flips again. A catch:
the score goes up, the board flips faster, the mascot cheers. A tap on any other number, or a 67
that got away: the streak is lost, the mascot is upset. The widget also tells the time (a small
clock that is part of the scene), and every day a new thing appears in the scene.

The game code (`app/src/main/java/n7/fidgetwidgets/catch67/Catch67.kt`) moves these sprites by
formulas. Frame: 520×260 units, rendered at 3 px per unit (1560×780). All numbers in `meta.json`
are PIXELS of that frame. PNG, RGBA, tightly cropped unless said otherwise; no fringe. The widget has
rounded corners (radius about 44 px): keep things that matter away from the corners.

## Layout

- CENTRE-LEFT, the hero: the board with two huge digits side by side (each digit about 90 units
  wide, 120 tall). It must read from across a room. This is also the thing one taps.
- RIGHT: the mascot, about 110 units tall, standing next to the board, watching it.
- TOP LEFT: the streak ("подряд") shown as five lamps in a row; TOP RIGHT or under the mascot: a
  small clock HH:MM made of small digit sprites; a spot for the best score (the code prints the
  number in plain type, give its place and colour).
- A shelf or ledge with room for eight small things in a row (each about 22 units wide), away from
  the board.

## Sprites

1. `bg.png`: 1560×780 opaque: the place (a fairground booth, a game-show stage, a station
   departure hall: your choice, it must be charming), with the board's frame and the empty ledge
   baked in, but NOT the digits, the lamps, the mascot or the clock.
2. `big_0.png` ... `big_9.png`: the ten board digits, all in one box size, as split-flap cards or
   cut card numerals on their own card: the code swaps them and squashes them vertically for the
   flip, so each must look right as a whole card.
3. `glow.png`: a halo behind the board for the moment 67 is on (soft, about the size of both cards).
4. `flash_ok.png`: a burst (star-burst rays) for a catch, about 260 units across, centred;
   `flash_bad.png`: a cross or a "miss" stamp, about 120 units.
5. The mascot, a puppet: `m_body.png` (torso and legs, no head, no arms); `m_head.png` (neutral
   face, pivot at the neck); `m_head_joy.png` and `m_head_sad.png` (same box and pivot as
   `m_head.png`); `m_arm_a.png`, `m_arm_b.png` (pivot at the shoulder; hanging down in rest pose: the
   code throws them up for a cheer).
6. `lamp_on.png`, `lamp_off.png`: one streak lamp, same box (about 16 units).
7. `digit_0.png` ... `digit_9.png`, `colon.png`: the small clock digits (about 16 units wide, 22 tall), same box.
8. `confetti_a.png`, `confetti_b.png`, `confetti_c.png`: three confetti pieces (about 12 units) in
   different colours and shapes; `coin.png`: a "67" token (about 26 units) for the easter egg.
9. Day by day, on the ledge in this order (about 22 units wide, 26 tall at most): `day_balloon.png`,
   `day_ticket.png`, `day_cup.png`, `day_bell.png`, `day_dice.png`, `day_star.png`,
   `day_bear.png`, `day_crown.png`.
10. `mock.png`: 1560×780 composed still: the board at 67 with the glow, mascot cheering, three lamps
    lit, clock 09:41, four things on the ledge. `mock_idle.png`: board at 42, mascot neutral.

## `meta.json`, exact shape

```json
{
  "frame": 1560,
  "ink": "#000000", "accent": "#000000",
  "board": {"w": 0, "h": 0, "x": 0, "y": 0, "gap": 0},
  "glow": {"w": 0, "h": 0, "x": 0, "y": 0},
  "flash_ok": {"w": 0, "h": 0}, "flash_bad": {"w": 0, "h": 0},
  "mascot": {
    "body": {"w": 0, "h": 0, "x": 0, "y": 0},
    "head": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "arm_a": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "arm_b": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0}
  },
  "lamps": {"w": 0, "h": 0, "x": 0, "y": 0, "step": 0},
  "clock": {"w": 0, "h": 0, "colonW": 0, "x": 0, "y": 0, "gap": 0},
  "best": {"x": 0, "y": 0},
  "ledge": {"x": 0, "y": 0, "step": 0},
  "confetti": {"w": 0, "h": 0}, "coin": {"w": 0, "h": 0},
  "days": {"balloon": {"w": 0, "h": 0}, "ticket": {"w": 0, "h": 0}, "cup": {"w": 0, "h": 0}, "bell": {"w": 0, "h": 0},
           "dice": {"w": 0, "h": 0}, "star": {"w": 0, "h": 0}, "bear": {"w": 0, "h": 0}, "crown": {"w": 0, "h": 0}}
}
```

Rules for the numbers:
- `ink`, `accent`: colours for the plain type the code prints (labels, the best score).
- `board`: `w, h` = one big digit's box; `x, y` = the CENTRE of the two-digit group; `gap` = space
  between the two boxes (may be negative).
- `glow`: its box and top-left. `flash_ok`, `flash_bad`: sizes only, the code centres them on the board.
- Mascot parts: `body` by top-left; `head` and arms by pivot (`px, py` inside the sprite, `x, y`
  where the pivot is in the frame). All three heads share the box and pivot.
- `lamps`: one lamp's box, the top-left of the FIRST, `step` to the next (five in a row).
- `clock`: `w, h` = one small digit's box; `colonW`; `x, y` = the CENTRE of the `HH:MM` group; `gap`.
- `best`: where the right end of the best-score number's baseline goes.
- `ledge`: where the bottom-middle of the FIRST thing stands, `step` to the next.
- `confetti`: the common box of the three pieces.

## Checks to make (look at them)

- `shots/assembled.png`, built with PIL only from `meta.json`: the board at 67, 42, 10, 88; each
  digit card squashed to 40% height about its middle (the flip); mascot with each head, arms at 0°
  and thrown up by 150° (arm_a and arm_b turn in opposite directions); lamps 0, 3, 5 lit; clock
  09:41 and 23:58; ledge with 0 and 8 things; at 520×260 and at 2×.
- `shots/fringe.png`: every free sprite on a light and on a dark backdrop.
