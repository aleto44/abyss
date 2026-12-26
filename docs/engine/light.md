# Day, night and light

The time of day (`world/air/Day`), what the sky gives at an hour (`render/Heavens`), and every light that isn't the sky's (`light/`).
What it means in the game: the town's day in [`town.md`](../game/town.md#day-and-night), the lights a player has in
[`tools.md`](../game/tools.md#light), creatures in [`ecology.md`](../game/ecology.md#night-and-light).

## The clock (`Day`)

- **One setting for each thing.** `WorldConstants.DAY_SECONDS` (40 minutes) is how long a day is; the sun is up from 5 to 21, so a third of
  it is night. `NEW_MOON_LIGHT` (0.062) and `FULL_MOON_LIGHT` (0.30) are how much is left of the afternoon's light at midnight.
- **It is the world's age and a shift.** Only the shift is saved (section `hour`); a world saved before there were days begins at 8 in the morning.
  So setting the clock, or sleeping, moves the sun, the town and nothing else: regrowth, rooting and the breath go by the age as before.
- **The moon** is full every 8 days, the first time in the second night. It stands opposite the sun and lights the shaft like it.
- **A picture may hold an hour** (`Day.hold`). All standard views are taken at 17.37, where the sun always stood, so old pictures can still be compared.
- In the console: `/time`, `/time 21.5`, `/time dawn|noon|dusk|midnight`, `/time hold`, `/time go`. From the command line: `--hour=22`; `--hour=-1` lets time run in a timing.

## What the sky gives (`Heavens`)

Where the sun and moon are, the colours of the sky, and `daylight`: all light from the sky against that of the afternoon. The shaft's light, the glow
through the cloud deck, the haze, the veil, the domes' light, the sea and all foam and mist are multiplied by it, so every layer goes dark together. What makes its own light (lava, the core,
crystals, mushrooms) is not.

One light at a time throws shadows: the sun until it is on the horizon, then the moon. Each fades to nothing before the other takes over.

**The still shadows and a sun that moves.** The shadow map keeps what stands still and draws it once
([`architecture.md`](architecture.md#rendering-worldrenderer)). The sun goes an eighth of a degree a second. Each of the four cascades follows it in steps of its own (every 0.2, 0.25, 0.5
and 1 s), at most one in a frame, so there is never more than one to draw again. A step moves a shadow's edge by less than its softness. The light on the faces goes by where the sun
really is. When the clock is set, or the moon takes over, all four are drawn at once. Below the sun's reach the light comes straight down and nothing is ever drawn again for it.

## Lights (`light/Lights`)

One list for lamps, items, the player, the townspeople and creatures. Whoever has a light says so:

| | For | How |
|---|---|---|
| `add` / `light` / `remove` | lamps that are part of the world | kept until removed; `light(lamp, on)` lights it or puts it out |
| `still(key, …)` | a lantern somebody set down | said every frame, worked out once |
| `moving(…)` | what is carried, thrown or alive | said every frame between `begin()` and the drawing |

**A lamp that stays** is worked out once, on a worker: which blocks round it see it (`Reach`), by looking from each to the lamp. Behind a wall there is nothing but a little that comes
round the corner. Those of all lamps are added up in three boxes round the camera: 160 × 96 × 160 blocks at one block to a cell, 640 at 4, and 2,560 at 16. A pixel looks up one place in one
box, so **a town full of lamps costs no more than one lamp**, and distant terrain is lit out of the same boxes as near, which is why the lit town shows from the far rim. Only the 16³ bricks a lamp
shines into are worked out, and again when one is lit, put out, or a block near it changes (`World.Watcher`).

**A light that moves** can't be worked out beforehand. The shader looks from the pixel to it, block by block, through a bitmap of the 8 × 8 × 8 chunks round the camera (`Solids`). At most the 12
that matter most shine at once, within 100 blocks; those further down the list fade out instead of going out.

**A lamp somebody carries far off** (`carried`) is seen by what it lights up: a glow on the trees and ground round it, wider and stronger the further off it is, up to 2,400 blocks, and no flame. Six more lights
are kept for these, so that what glows close by doesn't put them out. No blocks are looked through for them (`farShare`), and there are none by day (`Senses.glimmers`).

**Walls.** Both ways see whole blocks: a block of quarter cubes stops light if it is closed from one side to the other, as a floor or a wall of boards is. A post or a rail doesn't.

**Figures.** People, animals and what they carry throw shadows from lamps and from lights that move (`render/LampShadows`). The 12 lights that matter most, by how strongly they shine on
somebody within 44 blocks of the camera with no wall between, each have a cube of 256 texels a side, with only the figures near them drawn into it, anew every frame and only on the sides anybody is on. A moving
light isn't added where a figure stands between. A lamp that stays is in the boxes with all the others, so its share is worked out again there and taken off (`lampLight`), all but 15% of the light at that place.
A light with no room fades out of the list instead of dropping off it. Two things throw none: whoever carries a light, from that one (anybody within 0.9 blocks of a flame no higher than they are), and
models such as carts and cars. K turns these shadows off with the others.

**Flames in the blocks.** Glass and flames are `LAMP` blocks. They glow only while the lamp they belong to burns (`Lamp.glows`, `lampBurns` in the shader); otherwise they are dark glass. In a shelter whatever is within half of a lamp's reach burns with it.

**Darkness.** `Atmosphere.dark` is a pool of dusk: a place, and how far. One at a time, for the Dark Lantern. In it a point has a tenth of the light it would have and a dim blue of its own (`inDark` in
`WorldShaders`), so it is dusk in there by day and in a cave. What lies outside is untouched, so its bearer sees out. Seen from outside, `render/DarkBall` puts tiny dark cubes at its edge, at places fixed in the world,
none of them while the camera is in it (as it is behind its bearer) and none between it and the bearer.

**Rock as glass.** `Atmosphere.glass` are the Rock-sight Lanterns that burn near: a place each, and how far (four at most). See
[`architecture.md`](architecture.md#rock-that-turns-to-glass-renderglassrock).

**Night in the picture.** `PostProcess` takes a little of the colour out of what is very dark (`u_night`), as eyes do.

### Asking

| | Says |
|---|---|
| `at(x, y, z, Lit)` | how lit the place is by lamps and lights, and by whose most, and where that is. 1.4 next to a lantern, 0.6 at 5 blocks, 0.2 at 10 |
| `around(x, y, z, within, Seen)` | every light that burns near, whatever is between |
| `clear(from, to)` | whether anything solid is between |
| `life/Senses.lit`, `seen`, `shows` | how light it is by somebody, sky and all; from what share of the usual distance they are made out; from how far off their own light shows |

Lights that move are those of the frame before, so anybody may ask at any time.

### Adding one

- **On a block that is built:** a `Buildings.Flame` in the town (it then has hours, `life/TownLamps`), or an entry in the ruins' or bases' lamps.
- **On something that moves:** call `lights.moving` each frame with its place, colour, reach and whose it is. Its flame is `life/Flames`, tiny cubes that rise and are gone.
- **An item:** a reach and a colour in `item/Numbers` (`lights`, `shines`); hand, hook, head and ground follow by themselves (`play/Glow`).
- **With no world round it** (`render/Tableau`, the shelf of books): it has `Lights` of its own in `air.lamps`, with nothing in their way; whoever sets the stage lights them each frame.

## Checking it

- `--tests '*.light.*' --tests '*LampShadowsTest' --tests '*DayTest' --tests '*GlowTest' --tests '*NatureTest' --tests '*NightsTest'`.
- **Any view at any hour:** `captureViews -Ponly=square@22` is that view at ten in the evening with a full moon, `@22n` with none. `light-*` are the player's lights, `eyes-*` animals
  that look into a lantern, `life-with-lamplighter@19.6` somebody at work at dusk.
- What it costs: [`performance.md`](performance.md).
