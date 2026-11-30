# "Мемори" (memory pairs): sprite contract

A 4×4 square home-screen widget: sixteen face-down cards, eight pairs. Tap two: a pair stays open,
others turn back. The game already works (`app/src/main/java/n7/fidgetwidgets/toys/MemoryGame.kt`)
but is drawn with plain dark boxes; this set gives it a real look. The widget also tells the time (a
small clock in the header, part of the scene) and every day one new picture joins the cards.

Frame: **520×520 units**, rendered at 3 px per unit (**1560×1560**). All numbers in `meta.json` are
PIXELS of that frame. PNG, RGBA, tightly cropped unless said otherwise; no fringe. The widget has
rounded corners (radius about 44 px): keep things that matter away from the corners.

## Layout (fixed by the game code: do not move the cards)

- Header: the top 56 units (168 px). From the left: a small mascot peeking over the header's lower
  edge (it is tappable and reacts), the small clock HH:MM in the middle, and on the right a plaque
  for the move counter (the code prints the number in plain type: give its place and colour).
- The cards: a 4×4 grid. Card p (row r, column c) has its top-left at
  x = 16 + c·124 units, y = 56 + r·114 units, and is **116 wide, 106 tall** (348×318 px). The card
  sprites below are drawn exactly into that box, so any shadow must lie INSIDE the box (keep the card
  itself about 110×98 with the shadow under it) or be painted into the background.

## Sprites

1. `bg.png`: 1560×1560 opaque: the table and the header, with sixteen faint seats (soft shadows or
   marks) where the cards lie, the move plaque and the clock's backing baked in; no cards, no digits,
   no mascot.
2. `back.png`: a card face down (348×318 box), a pattern one wants to turn over.
3. `face.png`: an empty card face up (same box): the pictures are drawn on it.
4. `pic_00.png` ... `pic_15.png`: sixteen different pictures for the pairs, each in one common box of
   about 76×76 units (228 px), centred, each instantly different from the others by BOTH shape and
   colour (two cards must never be confused at a glance at 1× size): for example apple, fish, moon,
   umbrella, cat, rocket, cactus, cupcake, key, leaf, heart, boat, mushroom, bell, crown, snail.
5. `won.png`: a ribbon or banner for the win, about 340×110 units, with the word «Победа!» on it and
   room under it (inside the banner) for a small line of plain type that the code prints
   («тап — новая игра»): give that line's place and colour.
6. The mascot (an owl, a cat, your choice; it sits behind the header's edge): `m_body.png` and
   `m_head.png` (pivot at the neck), `m_head_joy.png` (same box and pivot).
7. `digit_0.png` ... `digit_9.png`, `colon.png`: the small clock digits (about 14 units wide, 20 tall), same box.
8. `spark.png`: a small star sparkle (about 20 units) for a found pair.
9. `mock.png`: 1560×1560 still: six cards face up with pictures (two pairs among them), ten face
   down, clock 09:41, the mascot, "ходов 7". `mock_won.png`: all sixteen open, the banner over them.

## `meta.json`, exact shape

```json
{
  "frame": 1560,
  "ink": "#000000", "dim": "#000000", "accent": "#000000",
  "card": {"w": 348, "h": 318},
  "pic": {"w": 0, "h": 0, "x": 0, "y": 0},
  "won": {"w": 0, "h": 0, "x": 0, "y": 0, "lineX": 0, "lineY": 0},
  "moves": {"x": 0, "y": 0},
  "clock": {"w": 0, "h": 0, "colonW": 0, "x": 0, "y": 0, "gap": 0},
  "mascot": {
    "body": {"w": 0, "h": 0, "x": 0, "y": 0},
    "head": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0}
  },
  "spark": {"w": 0, "h": 0}
}
```

Rules for the numbers:
- `ink`, `dim`, `accent`: colours for the plain type the code prints (the move count, the banner's line).
- `pic`: the pictures' common box, and `x, y` = its top-left INSIDE the card box.
- `won`: the banner's box and top-left in the frame; `lineX, lineY` = the centre of the baseline of
  the printed line, in the frame.
- `moves`: where the right end of the move number's baseline goes.
- `clock`: `w, h` = one digit's box; `colonW`; `x, y` = the CENTRE of the `HH:MM` group; `gap`.
- Mascot: `body` by top-left; `head` by pivot (`px, py` inside the sprite, `x, y` in the frame).

## Checks to make (look at them)

- `shots/assembled.png`, built with PIL only from `meta.json` and the fixed grid above: all sixteen
  pictures on faces in the grid; a mixed board (some up, some down); the won banner with a line of
  type; the mascot with each head at 0° and ±10°; clock 09:41 and 23:58; at 520×520 and at 260×260
  (the pictures must still be told apart there).
- `shots/fringe.png`: every free sprite on a light and on a dark backdrop.
