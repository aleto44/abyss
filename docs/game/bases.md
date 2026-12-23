# Bases

How players build in the abyss, and what for. Design intent from Alex's workshop of 2026-12-22: none of it is built. Drawn, going up step by step,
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

Stretching a beam has to feel good in the hand, or none of this works. The first thing to build is a test: beams, one kind of fill and one door, on real
terrain.

**What it asks of the engine.** The world is blocks and regrowth works on blocks, while beams run at any angle and are thinner than one. So a beam or a fill is
probably a thing of its own, made of small voxels, that knows which blocks it covers for collision, regrowth and distant terrain. This needs
working out along with the test.

## Open

- How much the pouch holds.
- How a base shows in distant terrain.
- Whether other delvers, or thieves, can get into a base, and whether friends share one freely.
- How long each layer takes to close over a base (a normal trip is about an hour, [`concept.md`](concept.md#how-long-things-take)).
- What a base needs to have before one can rest there. Resting there heals, and nowhere else does ([`injuries.md`](injuries.md)).
