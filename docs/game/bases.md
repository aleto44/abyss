# Bases

How players build in the abyss, and what for. Design intent from Alex's workshop of 2026-12-22; what of it is there is in [Built](#built). Drawn, going up step by step,
under "Building a base" in [`mockups/delver.html`](mockups/delver.html).

## What a base is for: decided

- **A known safe place,** protected from creatures and from whatever else the layer does.
- **Storage:** what doesn't fit in the bag, finds to fetch later, spares of things that would hurt to lose.
- **A place to wake.** A blood relic takes root there ([`modes_and_death.md`](modes_and_death.md#it-has-to-take-root)).
- **Showing off:** a good-looking base, with relics and other finds put up as trophies and decoration.
- **A landmark,** seen from far off and known.

## How it is built: decided

**Not blocks, and not ready-made pieces.** A player never places a cube, and never picks "wall" or "hut" from a list. They stretch a frame over
what the rock already gives them, then close it.

1. **Frame it.** Pick a point on rock, wood or another beam, then a second one, and a beam stretches between them, at any angle.
2. **Fill it.** Pick a gap between beams and rock, and it closes with planks, woven branches or stone. The fill takes the shape of the gap, so it meets
   uneven rock without holes.
3. **Open it.** Draw a shape on a wall, and it becomes a door, a shutter, a window or a hatch of that size.

The least a base can be is a hollow in the rock with its front closed. The most is up to the player: platforms hung between trees, a stair of
beams up a cliff, a hall dug out behind a front.

### The material pouch

- **Standard delver kit,** like the helmet and the bag ([`lore.md`](lore.md#what-every-delver-is-given)). It is separate from the bag and takes no slots.
- **It holds raw material and nothing else.** Taking things apart fills it: cutting wood, digging stone, stripping vines.
- **Doors, ladders, shutters and shelves cost only material.** There is no crafting table, no recipe and no half-made parts.

## Proposed details

- **Four materials:** wood, stone, fibre and metal. The first three are found nearly everywhere below; metal comes mostly from the town, for hinges, chains
  and anchors in smooth rock, so it is the one to plan for.
- **The pouch holds plenty of each,** with a limit set so that a small base fits in one trip and a big one takes several.
- **It looks made by hand.** Beams are a little crooked, planks vary, lashings show where beams meet. Each layer's wood and stone keep their own
  colours, so a base looks like it belongs where it stands.
- **Everything has to reach rock.** A beam is tied to rock, a living tree or another beam that is. Cut the last tie and what hung from it falls. There are
  no numbers for strength: a beam has a longest length, and that is all.
- **Taking it down** gives all the material back.
- **Closed means safe.** Creatures don't get into a base that is closed all round, and don't break what is built. An open door is an open door.
- **Digging counts as building.** A hollow made bigger, a shelf cut in a wall and a stair cut in rock are as much a base as what is put up.
- **Ropes, ladders and hand-cranked lifts** out of the same materials, starting at a base, are how the way up and down gets easier.

### Things on show

- Anything can be hung on a wall, stood on a shelf or put on a stand, and stays the thing it is: take it down and use it.
- **Relics keep doing their small thing** where they stand: the glow, the hum, the sand that never finishes falling.
- **Lamps and banners** in a colour the player picks can be seen from far off. In Hard, where nothing marks a body, they are what a player finds their way by.

### How the layers take it back

A base is overgrown like everything else, each layer in its own way, and what lasts is something to learn
([`destruction_and_regrowth.md`](destruction_and_regrowth.md#per-layer)): flush with the wall in the Throat, off the root-heaved ground on the
Cloud Floor, grafted fast in the Upside-Down Forest.

- **It starts outside and can be read:** moss, then tendrils, then growth across the door. Cutting it back is quick while it is young.
- **Left for long enough, it closes over.** Coming home then means digging in. What was inside is still there.
- **Growth can carry a beam off its rock,** and then what hung from it falls. That is the worst a layer does to a good base.

## Before more is designed

Stretching a beam has to feel good in the hand, or none of this works. The test was made on real rock with scripted clicks (`captureViews -Ponly=base-`), and led to
three rules under [Built](#built): fills reach across to beams out of line, chinks don't count, and an open side is shown in red. Whether it *feels* good only Alex can say.

## Built

Since 2026-12-23, for one player. All the numbers are first guesses.

- **The pouch.** Q takes it out and puts it away; the wheel or 1–9 picks what to build, right click builds, left click takes down. It holds 160 wood, 160 stone, 80 fibre and 30 metal, and begins with a little (24, 0, 12, 4).
  After the banner the wheel comes to a splint, which isn't built but put with one's things ([`injuries.md`](injuries.md#built)).
  Blocks cut, dug or stripped fill it, four for each; boards, logs, stone, sheaves, cloth and bars held in the hand go in with a right click. It stays with the body on death.
- **Beams** go from rock, wood, a wall or another beam to another such place, half a block thick, up to 12 blocks long, at any angle; nearly level or upright ones snap to it. What nothing holds any more falls and is lost.
- **Fills** of planks, woven branches or stones close the gap looked at, up to about 160 square blocks. Beams on real rock are seldom in one plane, so a fill ends at a beam up to a block and a quarter off its own and steps across to it.
  A gap that is open somewhere is shown in red as far as it runs.
- **Doors and windows** are drawn corner to corner on a fill, up to 4 × 4 blocks. A door swings to the side with more room; E opens and closes it. People open them as they do their own, on their way or after you, and shut behind them what was shut. Stand where the leaf has to go and it holds for a while, but they strike at you through the gap; one held by growth doesn't open to them at all. Nobody walks through a hatch or a shutter.
- **Closed** means that nothing half a block wide could get out by air. Chinks of a quarter don't count, bars in a window do, an open door is open. In a closed room that something built has a part in, one rests and heals
  ([`injuries.md`](injuries.md)). The number of beams or what is in it doesn't matter.
- **You can see that it is ready.** The moment a room is closed, a wave of green runs along its walls. From then on, while you are in it, tiny green cubes rise slowly and the light has a breath of green, a little more while something of you is being mended.
  Open the door and it is gone.
- **Ladders** up to 16 blocks, and **lifts** up to 40 that hang from a beam or rock overhead and are cranked by whoever stands on them or beside them, about 1.4 blocks a second. Cranking takes one good arm.
- **Chests** of 8 × 8 slots, **shelves and stands** for one thing each, which goes on glowing and moving there, and **lamps and banners** in eight colours (R picks). A lamp lights what is round it and not what is behind a wall, and is seen from 900 blocks. In a closed room one can sleep until morning (Z, [`tools.md`](tools.md#light)).
- **Overgrown.** Skin first, closed over after three or four hours of play, on the outside only, faster and with other plants from layer to layer. A blade cuts it back, bare hands tear at it, and a door grown over is torn free with a few presses of E. From twice that
  age, growth can carry a beam off its rock. In the Upside-Down Forest it grafts fast and never does.
- **The portable blood relic** takes root there ([`modes_and_death.md`](modes_and_death.md#built)).
- **Not in the town,** nor within reach of its houses, and not in water.
- **From afar** a base shows as the blocks it fills by a fifth or more; thinner things don't show, lamps do.

## Open

- Whether other delvers, or thieves, can get into a base, and whether friends share one freely.
- Whether three or four hours is right for closing over (a normal trip is about an hour, [`concept.md`](concept.md#how-long-things-take)).
- Hatches, shutters, ropes from a base, platforms wider than one gap, and hanging things flat on a wall.
