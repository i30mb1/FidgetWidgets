# Tic-tac-toe with a rude bot ("Крестики-нолики"): sprite contract

A 4×2 home-screen widget. Left: a 3×3 board, the player puts crosses by tapping. Right: the bot, a
smug character who plays noughts and talks trash in a speech bubble after every move («Моя бабушка
ходит лучше»), gloats when it wins and whines when it loses. The bot can be poked. Every day the bot
turns up in a new hat. A small clock is part of the scene.

The game code (`app/src/main/java/n7/fidgetwidgets/tictac/TicTac.kt`) moves these sprites by
formulas. Frame: 520×260 units, rendered at 3 px per unit (1560×780). All numbers in `meta.json` are
PIXELS of that frame. PNG, RGBA, tightly cropped unless said otherwise; no fringe. Rounded corners
(radius about 44 px): keep things that matter away from them.

## Layout

- LEFT: the board, a separate object lying on the table (it gets thrown in the easter egg):
  `board.png` is exactly **636×636 px** (212 units), drawn with its top-left at (54, 72) px, i.e. it
  occupies units x 18..230, y 24..236. Its nine cells are 192 px squares with 18 px between them and
  a 12 px rim: cell (row r, col c) has its centre at board-pixel (12 + 96 + c·210, 12 + 96 + r·210).
  Draw the cells as clear seats (the player taps them).
- RIGHT (units x 245..510): at the top the speech bubble, about 250 units wide and 62 tall, with its
  tail pointing down to the bot; under it the bot, about 120 units tall, at the right; left of the
  bot under the bubble: a score plaque (the code prints «ты 3 : 5 бот» in plain type) and the small clock.

## Sprites

1. `bg.png`: 1560×780 opaque: the table or room, with the plaque and the clock's backing baked in;
   NOT the board, the bubble, the bot.
2. `board.png`: 636×636, as above, opaque inside its outline; a soft shadow may be baked INSIDE the box.
3. `x.png`, `o.png`: the two marks, in one box of about 168×168 px, cut-paper, thick, very different
   colours (the cross warm, the nought cool).
4. `strike.png`: a bold stroke for the winning line: a horizontal bar about 600×48 px, centred; the
   code turns it for columns and diagonals (it is stretched 1.3× on diagonals).
5. The bot puppet: `b_body.png` (torso, no head, no arms); heads in ONE box with one neck pivot:
   `b_head.png` (smug, bored), `b_head_talk.png` (mouth open, sneering), `b_head_win.png` (gloating
   laugh), `b_head_lose.png` (outraged, sulking); `b_arm_a.png`, `b_arm_b.png` (pivot at the
   shoulder, hanging in rest pose; the code waves them).
6. `bubble.png`: the speech bubble, empty (the code prints two short lines of plain type in it).
7. Hats, one per day, all in one box with one anchor (the point that sits on the top of the head):
   `hat_1.png` ... `hat_8.png`: for example a party cone, a crown, a chef's hat, a cowboy hat, a
   propeller cap, a top hat, a pirate hat, a traffic cone. Funny, distinct silhouettes.
8. `digit_0.png` ... `digit_9.png`, `colon.png`: small clock digits (about 14 units wide, 20 tall), one box.
9. `mock.png`: 1560×780 still: a game in progress (three crosses, two noughts), the bot talking with
   a hat on, bubble with two lines of dummy type, score, clock 09:41. `mock_win.png`: the bot has
   three in a row with the strike, gloating head.

## `meta.json`, exact shape

```json
{
  "frame": 1560,
  "ink": "#000000", "dim": "#000000", "accent": "#000000",
  "mark": {"w": 0, "h": 0},
  "strike": {"w": 0, "h": 0},
  "bot": {
    "body": {"w": 0, "h": 0, "x": 0, "y": 0},
    "head": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "arm_a": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
    "arm_b": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0}
  },
  "hat": {"w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
  "bubble": {"w": 0, "h": 0, "x": 0, "y": 0, "textX": 0, "line1": 0, "line2": 0},
  "score": {"x": 0, "y": 0},
  "clock": {"w": 0, "h": 0, "colonW": 0, "x": 0, "y": 0, "gap": 0}
}
```

Rules for the numbers:
- `ink`, `dim`, `accent`: colours for the plain type (bubble text in `ink`, score in `ink`).
- `mark`: the common box of `x.png` and `o.png` (the code centres it on a cell).
- `bot.body` by top-left; `head` and arms by pivot (`px, py` inside the sprite; `x, y` in the frame).
- `hat`: `px, py` = the anchor inside the hat box; `x, y` = where that anchor is in the frame when
  the head is upright. The code turns the hat with the head, about the head's neck pivot.
- `bubble`: box and top-left; `textX` = the horizontal centre of the text; `line1`, `line2` = the
  baselines of the two lines (frame pixels). The type is about 15 units tall.
- `score`: the centre of the baseline of the printed score line.
- `clock`: `w, h` = one digit's box; `colonW`; `x, y` = the CENTRE of the `HH:MM` group; `gap`.

## Checks to make (look at them)

- `shots/assembled.png`, built with PIL only from `meta.json` and the fixed board geometry: a full
  board of mixed marks; strikes on a row, a column and both diagonals; the bot with each head, each
  of the eight hats, head at ±10° (the hat turning with it), arms at 0° and thrown up 140° (arm_a and
  arm_b in opposite directions); the bubble with two lines of 20 characters; at 520×260 and 2×.
- `shots/fringe.png`: every free sprite on a light and on a dark backdrop.
