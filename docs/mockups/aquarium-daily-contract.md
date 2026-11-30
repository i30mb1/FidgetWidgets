# Aquarium: the things that arrive day by day (addendum to aquarium-contract.md)

Every day the owner of the widget finds one new thing in the tank, and each can be tapped. Eight
things, in this order (day 2 brings the first). Add them to the SAME export folder as the rest of the
style, as `day_<name>.png`, and describe them in a new file `daily.json` next to `meta.json`.

| # | name | kind | what it is | size (units) |
|---|------|------|------------|--------------|
| 1 | `starfish` | sitter | a starfish lying on the sand | about 26 across |
| 2 | `jellyfish` | floater | a small jellyfish hanging in the water | about 26 wide, 36 tall |
| 3 | `crab` | crawler | a little crab that walks along the sand | about 28 wide |
| 4 | `castle` | prop | a small sand castle or tower standing at the back | about 50 wide, 60 tall |
| 5 | `seahorse` | floater | a seahorse | about 20 wide, 40 tall |
| 6 | `shell` | sitter | an open shell with a pearl | about 30 wide |
| 7 | `helmet` | prop | an old diver's helmet on the sand | about 36 across |
| 8 | `submarine` | floater | a tiny toy submarine with a porthole | about 60 long |

What the code does with each kind:
- `sitter`: stands on the sand; a tap makes it hop and wobble.
- `prop`: stands on the sand, drawn BEHIND the fish; a tap makes it wobble and let out bubbles.
- `crawler`: walks left and right along the sand by itself within `range`; a tap makes it jump.
- `floater`: hangs in the water bobbing gently; a tap makes it shoot up a little and sink back.

Each is one sprite (no separate parts), facing right if it has a direction. They must be clearly
different from the four fish and from each other, readable at phone size, and placed so that with all
eight present the tank is full but not a mess: nothing over the chest, the lamp, the label at the top
left or the clock at the top centre (the code draws the time of day there, about 130 units wide), and
the floaters where the fish's routes are less dense (the edges, the upper corners).

## `daily.json`, exact shape (numbers in PIXELS of the 1560×780 frame)

```json
{ "items": [
  {"name": "starfish", "kind": "sitter", "w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
  {"name": "jellyfish", "kind": "floater", "w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0},
  {"name": "crab", "kind": "crawler", "w": 0, "h": 0, "px": 0, "py": 0, "x": 0, "y": 0, "range": 0}
] }
```

All eight, in the table's order. `w, h` = sprite size. `px, py` = the anchor inside the sprite: the
point that stands on the sand for a sitter, a prop and a crawler (bottom middle), the middle of the
body for a floater. `x, y` = where that anchor is in the frame. `range` (crawler only) = how far it
walks to each side of `x`.

## Check

`shots/daily.png`: the scene assembled with PIL with all eight things in place (plus the chest, the
snail, the plants and the four fish from the main set), day and night, at 1× and 2×.

## The clock, as part of the scene (not printed text)

The widget shows the time of day (HH:MM). It must look like a thing that lives in the tank, in the
style's own material, and the code animates it (each digit bobs by itself as if floating, and jumps
when it changes). So export the digits as sprites:

- `digit_0.png` ... `digit_9.png`: ten digits, all the same height (about 30 units) and drawn in one
  box of the same size (same `w`, `h` for all ten, the digit centred in it), so they can be swapped.
  Paper: thick cut card numerals with a shadow, like little buoys or tags on threads. Clay: fat soft
  clay numerals. Nothing hardware: dot-matrix or frosted-glass numerals. They must read instantly over
  both `bg.png` and `night.png`.
- `colon.png`: the two dots between hours and minutes, same height box.

Add to `daily.json`:

```json
"clock": {"w": 0, "h": 0, "colonW": 0, "x": 0, "y": 0, "gap": 0}
```

`w, h` = the box of one digit sprite; `colonW` = the colon sprite's width (its height is `h`);
`x, y` = where the CENTRE of the whole "HH:MM" group goes in the frame (top centre of the tank, clear
of the label at the top left and the lamp); `gap` = the space to leave between neighbouring boxes
(may be negative if the boxes carry padding). Show the clock in `shots/daily.png` (for example 09:41).
