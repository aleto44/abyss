# World generation

`world/gen/ProceduralGenerator` turns a chunk position and a seed into 32³ blocks. It is
deterministic: the same seed always gives the same world, so nothing generated needs saving.
Streaming, meshing and distant terrain are in [`architecture.md`](architecture.md); water is in
[`water.md`](water.md).

## Layer generators

Each layer is built by one `LayerGenerator` (`ProceduralGenerator.generatorFor`). A chunk, or a
grid of distant-terrain samples, is split into runs of rows by the layer of their height, and
each generator fills its own rows, both for chunks (`generate`) and for distant terrain
(`sample`), so near and far come from the same rules.

| Generator | Layers |
|---|---|
| `island/IslandProcessor` (shape in `IslandShape`) | Surface, The Edge, Forest Depths: everything above y = −1,500 |
| `gardens/GardensGenerator` (shape in `GardensShape`, islands in `Floaters`) | Hanging Gardens |
| `throat/ThroatGenerator` | The Throat |
| `cloud/CloudFloorGenerator` | Cloud Floor |
| `splinters/SplintersGenerator` | The Splinters |
| `dome/DomeGenerator` | Upside-Down Forest and Oceania (one chamber) |
| `roots/RootedForest` (shared by the three above) | the great trees and their roots |
| `drain/DrainGenerator` | The Drain |
| `boiler/BoilerGenerator` | The Boiler |
| `source/SourceGenerator` | The Source |

Every layer is hand-shaped: shapes laid out on purpose (walls, ledges, islands, trees, cracks)
rather than one noise formula with different numbers. The generators below the gardens extend
`GridGenerator`, which runs the same per-block rule for chunks and for distant samples: it
fills each column's position, distance and angle from the axis once (`columns`), asks
`block(col, x, y, z, stride)` for every point, then lets the generator draw its objects over
the result (`stamp`: trees, spires, vents, crystals, with `ball` and `rod`). Detail smaller
than the stride (vines, nets, rain, small hollows) is left out when `stride > 1`.

### Fine shapes

In a chunk, a block can be finer than a block: `FINE`, 4 × 4 × 4 cubes a quarter block wide
with a material each (see [`architecture.md`](architecture.md#data)). While a chunk is generated
its `FineGrid` is the thread's active one (`FineGrid.active()`), so stamps reach it without
passing it along; distant samples have none.

- `GridGenerator.block` may return `FINE` for a block only partly filled; `fineCube(col, x, y, z)`
  is then asked for each of its cubes, at the cube's centre. At a stride above 1 a `FINE` answer
  counts as air, so a generator returns what the block mostly is there.
- `FineShapes.fill` stamps any shape given as a signed distance (negative inside): a block whose
  centre is more than half its diagonal inside is whole, one the surface passes through is filled
  cube by cube, and `over` is judged per cube. `rod`, `ellipsoid` and `mushroom` (a stem, a domed
  cap and pale gills) are built on it.
- `GridGenerator.rod` and `ball` use it in chunks, with cubes on the surface up to a radius of
  2.5 (`SMOOTH_MAX_RADIUS`); thicker shapes are whole blocks, where a block's step doesn't show
  and cubes would cost too many quads. The great trees' roots do the same
  (`RootedForest.Stamper.fineRod`).
- `FineGrid.finish` turns a fine block whose cubes all came out the same back into that block.

**The abyss is not meant to be walkable end to end.** The island's staircases make the first
two layers walkable by design; below them, gaps, sheer drops and places out of reach are
intended, because getting around them is what artifacts are for. The walk check (below) is a
measuring tool, not a goal.

Writing a layer generator:

- **Pure**: blocks depend only on the seed and position, never on what was generated before.
  Shared work can be built once per seed and kept read-only (as `IslandWater` does).
- **Both paths**: `generate` writes every block of its rows; `sample` gives the same large
  shapes at a stride (it may leave out what is smaller than a voxel). A generator that writes
  the whole chunk regardless (`writesWholeChunk`) runs first, and the owners of the other rows
  overwrite theirs.
- **Seams**: layers don't blend into each other. At its top and bottom a generator keeps the
  shaft where its neighbour has it (`ShaftLight.radius(y)` gives the radius at any height), so
  the shaft runs on across the boundary.
- **Checks**: `LayerGeneratorContractTest` (deterministic in any order, distant samples
  deterministic, shaft mostly open across every boundary), the layer's two capture views
  (`<layer>-shaft`, `<layer>-wall`) and its bench spot (`./gradlew bench -Players=<layer>`).
  Add more views as the layer gets features worth checking.

## Layers

The world descends through eleven layers (`Layer`) to the core at y = −10,000 (`Layer.BOTTOM`).
Layers don't blend: each owns its rows outright, and meets its neighbours' shaft at its top and
bottom. Haze colour, light and visibility per layer live in `render/Atmosphere`. The story
behind each is in [the lore](../game/lore.md).

| Layer | Y range | Character | Open radius (`ShaftLight`) |
|---|---|---|---|
| Surface | 512 to 0 | The island: crater ring, outer slopes, coast and sea (see below) | the pit |
| The Edge | 0 to −800 | The pit through the island: cliffs, overhanging grassy ledges that wind down it as walkable staircases, and caves in the wall (see below) | the pit |
| Forest Depths | −800 to −1,500 | The pit goes on, its ledges forested and its walls hung with vines, narrowing into a terraced funnel; lower down, vines and roots hang from the ledges and the first rocks float (see below) | the pit, ~350 at the bottom |
| Hanging Gardens | −1,500 to −2,500 | A domed hall ~1,100 across full of floating islands (see below) | 350 neck, ~560 hall, 60 foot |
| The Throat | −2,500 to −4,000 | A narrow, polished tube 1,500 long, twisting; hollows in its walls and silk nets across it | 60 |
| Cloud Floor | −4,000 to −4,800 | A hall 2,800 across, a deck of cloud over a land of the forest's roots and the stone they broke; rain below the cloud | 60 flaring to 1,400 |
| The Splinters | −4,800 to −5,800 | A kilometre of layered stone that the forest's roots climbed through, split and heaved; the hollow taproot of a dead tree through the middle | 100 (the hollow) |
| Upside-Down Forest | −5,800 to −6,600 | The upper half of a chamber 4,000 across: a forest hanging from its ceiling, closed underneath by its canopy | 2,000 |
| Oceania | −6,600 to −7,400 | The same chamber's floor: a sea of fresh water over brine, a whirlpool in its middle | 2,000 |
| The Drain | −7,400 to −8,400 | The whirlpool's shaft: water spiralling down its wall on two helical ledges | 150 |
| The Boiler | −8,400 to −9,400 | A hot chamber 1,500 across: lava and obsidian round a pit, vent towers, giant crystals | 150 flaring to 750 |
| The Source | −9,400 to −10,000 | The core: a white-hot ball in a cavern with a lava lake | 300 |

## The island (`world/gen/island`)

The surface is an island in a deep sea, with the abyss in its middle: from the side, the top of
a cone standing on the sea bed at −1,400, with the pit going down through it, as in Made in
Abyss's cross-section. `IslandShape` is a heightfield plus a 3D pit wall and ledges;
`IslandProcessor` turns it into blocks.

| Part | Where (distance from the axis) | Shape |
|---|---|---|
| Pit | 0 to ~1,000 | Open down to y = −1,500 through The Edge and Forest Depths, its wall noisy within ±22 blocks and leaning in 8% down to −1,000; from there a funnel narrows it to ~350 at −1,500, where the Hanging Gardens' shaft carries on. Ledges stand out from the wall (below). The biggest thing on the island |
| Town slope | ~1,000 to ~1,620 | Rolling grass rising from ~70 above the sea at the lip to ~230 at the crater wall, lightly wooded; room for a town later |
| Crater wall | ~1,620 to ~1,900 | Steep sandstone and ochre wall up to a crest 380–730 high, broken into separate spires and saddles (highest point ~780) |
| Outer slopes | ~1,900 to the coast | Fall to the sea in spurs and valleys, forest where it isn't too steep or high (trees stop at ~500) |
| Coast | ~2,500 to ~3,800, ragged | Sand beaches |
| Shelf | ~400 past the coast | Shallow water, sand down to −45 |
| Flank | ~400 to ~2,100 past the coast | Drops steeply (cut by spurs) to the sea bed; a few sea stacks stand up from it near the shore |
| Sea bed | beyond | Rock at ~−1,400 |

- **Ledges** (`IslandShape.ledge`, `IslandProcessor.ledgeBlock`): shelves of rock standing
  out from the pit wall, grass over dirt on top, and underneath a cliff that curves back into the
  wall, so they overhang (thickness 30 + 0.45 × reach at the wall). One level every 80 blocks
  from −55 down (18 levels), each top tilting ±14 around the pit.
- **Staircases**: the ledges make four staircases that wind down the pit, so it can be walked from
  the town slope to the bottom of Forest Depths. On each, a level's promontory (0.6–0.75 radians
  wide, ~600 blocks, reaching 110–220 out) ends in a ramp that narrows to a 44-block path and
  drops to the next level's promontory, which starts under it and carries on round the pit
  (0.375 radians per level, so a staircase goes a little over once round). Ramps drop ~80 blocks
  over ~220, about 1 in 3, which the player walks up a block at a time (`Player` steps up one
  block). At the top each staircase starts with a ramp of ~400 blocks down from the pit's lip.
  Where a promontory's ramp passes over the next level, the level below is a covered terrace
  under its overhang. In the funnel every level also goes all the way round, as terraces, and no
  ledge reaches past 45% of the way to the axis, so the middle stays open. A ledge only depends
  on the direction from the axis and the height, so a column computes each level's reach and top
  once, when first needed.
- **Caves** (`IslandShape.grotto`, `IslandShape.cave`), only in near chunks (distant terrain
  leaves them out): 1–3 grottos at the back of each staircase promontory, 12–24 blocks wide,
  25–60 deep, 8–15 high under an arched roof, with a floor level with the ledge, narrowing and
  winding as they go in; and winding tunnels a few blocks across (two 3D noises near zero, in
  clusters) in the wall's first 40 blocks from 20 down to −1,000, wider just above a ledge's
  top so more of them open onto one. They add ~0.7 ms to a chunk on the wall. Light fades into
  them by how closed in they are (openness, in [`architecture.md`](architecture.md)).
- Check walkability with a flood fill over standable blocks (a 1-block step up, drops of 3 at
  most) from the town slope: in seed 42 it reaches −1,452.
- Ledges in The Edge carry a few small trees; those in Forest Depths a dense forest of big trees
  that grow with depth (trunks 9–18 tall, half of them 2 × 2, at the top; up to 34 tall, 3 × 3,
  with wider crowns at the funnel's foot), and its pit wall has curtains of vines. Distant
  terrain draws Forest Depths' ledge tops as leaves.
- **Hanging growth** (`IslandProcessor.hanging`): from a fifth of the columns under a Forest
  Depths ledge hangs a vine (or, one in four, a root): a few blocks long under the top terraces,
  up to ~50 at the funnel's foot. Near chunks only.
- **Floating rock**: from −1,080 down, the gardens' floating islands (`Floaters`, below) start
  over the funnel's open middle, as boulders and small islands; the island's generator stamps
  them into its own rows, so one across −1,500 comes out whole.
- The lowest ledges are kept thin enough to end above −1,500, so the floor doesn't cut one off
  flat.
- Sea level is y = 0. Open space below it and above the ground is `SEA`, which has no faces;
  `render/OceanRenderer` draws the water surface.
- **Waterfalls** (`IslandWater`): streams that run out along ledges and pour off their edges,
  14 in seed 42, landing in pools on ledges below or fraying into spray after 360 blocks. See
  [`water.md`](water.md#waterfalls-in-the-pit-worldgenislandislandwater).
- Rock is in 5-block strata of `SANDSTONE` and `OCHRE`, turning to grey `STONE` from y = 40
  down, so the pit's wall is grey below its tan lip.
  Steep ground and anything above ~560 is bare rock; otherwise grass over 4 blocks of dirt.
- Anything that varies only with the angle around the axis (crest height, coast distance)
  must be smooth around the circle, or it is smeared down the slopes as streaks along the
  fall line. Fine crest detail fades out within 200 blocks of the crest.
- Trees: one candidate per 7-block cell, a ragged leaf crown on a round trunk of quarter-block
  cubes that flares at its foot; trees 2–3 thick (Forest Depths) have 3–4 buttress roots running
  out into the ground.
- Columns are computed once per chunk on a 34 × 34 grid (slopes from the neighbours).
  Chunks wholly above −1,500 skip the density pass; a chunk across −1,500 runs both.
- Distant terrain uses the same column rules (`IslandProcessor.fillColumns`, `typeAt` with a
  stride), with trees drawn as leaf-coloured ground. At stride 1 it matches the near chunks
  block for block apart from trees, their fine blocks included (`IslandTest`).
- Check changes with `./gradlew slice -Paxis=map`: a top-down map with hillshade and contours,
  and a report of pit, ring, crest and coast distances in 32 directions.

## The Hanging Gardens (`world/gen/gardens`)

The core rested here long enough to wear gravity thin (see [the lore](../game/lore.md)), so rock
that broke off the walls never came down. Everything else follows from that.

| Part | Height | Shape |
|---|---|---|
| Neck | −1,500 | The bottom of Forest Depths' funnel, ~350 radius. The gardens' wall starts exactly where the island's pit wall stops (same radius per direction, same ±22 roughness, `IslandShape.wallRoughness`) |
| Dome | −1,500 to −1,690 | The wall flares out to ~560, so through the neck you come out under a ceiling: the underside of the forest, with vines and roots up to ~65 long hanging from 30% of its columns |
| Hall | −1,690 to −2,230 | ~1,120 across, the wall bulging ±45 in and out; rock behind it, its face hung with vine curtains |
| Foot | −2,230 to −2,500 | The floor funnels in to the Throat's radius (`GardensShape.footRadius`, 60). It faces up, so it is grass over dirt |

**Floating islands** (`Floaters`): each one a flat, grassy top (grass, 3 dirt) over a body of
rock that tapers to a point underneath, an upside-down mountain, its rim ragged from noise.
How thin gravity is at a height is `Floaters.lift`: 0 above −1,080, full from −1,690, falling to
0.4 at the foot. It sets how many islands there are and how big.

- Ordinary islands: up to one per 96 × 80 × 96 cell (35% + 60% × lift of cells), radius 4 to
  ~60, depth below the top 0.7–1.5 × radius. In Forest Depths they stay over the funnel's open
  middle; in the gardens anywhere in the hall, and they may run into the wall.
- Giants: up to one per 380 × 300 × 380 cell (85%) with its centre between −1,650 and
  −2,280, radius 85–185 (up to ~370 across), depth 1.1–2 × radius; about eight in seed 42.
- Vines hang from a quarter of the columns under an island, up to 0.7 × its depth long (at most
  120), and three quarters of its underside is vine; islands of radius 9 or more carry trees,
  tall and thin with wide flat crowns (they hold up little weight); islands of radius 25 or more
  also have 1–6 trees hanging upside down from underneath.
- Islands are placed per cell from a hash, so finding those near a chunk is a few dozen hash
  lookups; each is drawn column by column (one top and one underside height per column), so a
  chunk costs well under a millisecond.

Distant terrain draws the chamber and the islands' bodies from the same rules, and leaves out
vines, roots and trees. Not walkable: the islands are spaced with drops and gaps between them.

## The Throat (`world/gen/throat`)

A tube of pale `WINDSTONE` 1,500 blocks long and 60 in radius (`ThroatGenerator.RADIUS`),
polished smooth by the breath (noise of only ±3.5). Its cross-section is an ellipse (14% flat)
whose long axis turns as you go down, so the tube twists; the last 60 blocks at each end round
out to a circle to meet the gardens' foot and the Cloud Floor's ceiling.

- Hollows: the wall is divided into a grid 40 around by 12 high and a third of the cells hold a
  hollow, a half-ellipsoid 2–4 deep with a flat floor, the only places to stand.
- Silk nets: one per 190-block cell at 60%, strung across the tube: `SILK` spokes and rings,
  sagging in the middle, with torn sectors. Strands are quarter-block cubes (`FINE` blocks,
  `fineCube`): spokes 0.26 in radius, about two cubes thick, rings 0.18, one cube.
- Hollows and nets are drawn at stride 1 only.

## The Cloud Floor (`world/gen/cloud`)

Out of the Throat the walls flare (ease-out over 150 blocks) to a hall 1,400 in radius, its
wall bulging ±55, `BASALT` below the deck and stone above.

- The deck: `CLOUD` (see-through, so it doesn't hide what is under it) from ~−4,205 up to
  ~−4,150 ± 14, torn open where its noise is low, so there are holes to drop through.
- The floor is the top of the Splinters' stone, heaved by the forest's roots
  (`splinters/SplintersShape`, below): roots sprawling everywhere over broken slabs, hills over
  the giant trees, and in the middle the crater round the dead tree's broken
  stump (`roots/HollowTree`, below), its dead roots pouring out of it.
- Rain: `FALLING_WATER` from the deck's underside in a few columns in 30,000 (stride 1 only).

## The great trees (`world/gen/roots`)

The Upside-Down Forest's trees and their roots are one model, `RootedForest`, built once per
seed and shared read-only; three generators draw from it, each only its own rows: the forest
(trunks, limbs, crowns, the roots along the ceiling), the Splinters (the roots in the stone)
and the Cloud Floor (the roots sprawling over the top of the stone). Why it is shaped this way is in
[the lore](../game/lore.md): the trees grow down towards the core's light, and their roots go up
through the stone to the rain on top of it.

- Giants: about twelve, 640 apart, in a ring 600–1,450 from the axis. Trunks 84–150 thick with
  a flare at the ceiling, hanging 500–640 and leaning 60–160 in towards the axis; 8–11 limbs out
  and down from the lower part, each with 6 branches and leaf masses 48–74 in radius; a crown at
  the bottom end. The oldest (nearest the axis) is the biggest.
- Their roots: 7–9 laterals along the ceiling, half sunk in it (visible from below), up to
  ~800 out; sinkers rising from them, and 7–9 taproots from the trunk (some straight up, some
  climbing out at a slant), all through the stone to its top, where each runs out over the
  surface (below). From the summit over each trunk 9–12 great roots, 35–60 thick, pour down its
  flanks and out across the land.
- Roots on the surface (`sprawl`), from the giants, from about half the large trees, and from
  the Hollow's stump:
  - braided from 2–3 strands while thick (over 12), twisting round each other and parting now
    and then; tapering slowly; branching (1 in 5 steps, 3 levels deep); curling;
  - lying mostly out of the stone, sometimes diving under it (a mound over it) or arching off it
    and down again;
  - now and then climbing over a boulder it lifted (`ROCK`, 18–40 across, mossy, lumpy), with
    two thinner roots draped down its sides;
  - a dead tree's thick roots are hollow tubes (`TUBE`: `DEADWOOD` over `ROTWOOD`, open inside
    at two thirds of the radius, open-ended, holes rotted through);
  - skins mossy on top (`MOSS`) and rotten in patches (stride 1);
  - they turn short of the hall's wall and of the Hollow.
- The heave (`heave`): under each bundle lies a ghost line, not drawn, which lifts the stone
  along it into slabs leaning on the root (up to its middle) and sloping away over 3.2 × its
  radius, as paving does over a tree's roots. The slabs break across every 1.3 × radius + 14 and
  in two bands along it, each piece leaning its own way, with cracks between them; where roots
  cross the higher slab wins.
- Roots on the ceiling: the same, mirrored. From every tree's foot (8–11 from a giant, 35–50
  thick; 4–6 from each other tree, a dead tree's as tubes) braided roots run out along the
  forest's ceiling, hanging mostly out of it, looping down off it and back, sinking into it.
  Their ghost lines push the ceiling's stone down into slabs along them (`ceilingHeave`), which
  the dome uses for its ceiling.
- Great roots: every few steps along each root on the top over 12 thick, a point (x, y, z,
  r, heading) in `greatRoots()`, from which `splinters.Joints` heaves the stone's blocks.
- The forest between them, placed by dart throwing (each tree keeps a spacing from the rest),
  the spacing set by a slow noise so trees stand in groves (100 apart) and thin out into glades
  (260 apart). About 200 canopy trees, trunks 26–60 thick, each hanging down to the canopy
  (below), leaning in to the axis and bending its own way, with burls along it. Five kinds:
  - columns: straight, limbs only low down;
  - spreaders: fork halfway into 2–3 leaders, each spreading out and down with its own limbs;
  - stranglers: in the groves, their limbs dropping aerial roots back up to the ceiling, which
    thicken into columns;
  - snags: dead (`DEADWOOD`), broken off with a splintered end, stubs of limbs and bracket
    fungus (`FUNGUS`) on them;
  - young trees: about 800 in the gaps, trunks 8–17 thick, 40–250 long, a few roots along the
    ceiling.
- Fallen trees: about 45 dead trunks lying on top of the canopy, where they fell.
- The canopy (`Canopy`): every crown grown together into one roof of leaves at ~−6,385, 30–90
  thick, lumpy on both faces, swelling ±60 over ~300 blocks and rising near the wall, with a few
  small holes; moss and vines hang from its underside. It hides Oceania from the forest, and the
  forest from Oceania: you drop through it to go on.
- Cost: ~140 ms or more to build per seed.
- Drawing (`RootedForest.Stamper`): primitives are tapered rods (`BARK` or `DEADWOOD`), tubes,
  boulders and ellipsoids (`LEAVES`, or `FUNGUS` brackets), found through a 64-block grid. At
  stride 1, round each root over 3 thick the stone first splits: a gap along it in places and
  3–5 cracks running out from it, closing with distance. Then boulders, wood,
  the tubes' hollows and leaves, in that order.

## The Splinters (`world/gen/splinters`)

A kilometre of stone in layers (`STONE` with `SHALE` bands), solid apart from the roots, the
cracks round them, and the hollow tree.

- The heave: over each giant a rise across its root spread with a peak over the trunk
  (`RootedForest.surfaceBase`), 2.6 × its trunk radius high (4.2 × for the oldest, ~310), and
  on it and everywhere else the roots' slabs (`RootedForest.heave`, above). The rock layers bend
  up with it near the top and lie flat deep down, so cliffs show how far the stone was pushed.
- Broken (`SplintersShape`): on the rises the stone also cracks into plates ~72 across, each
  pushed up or down and tilted; cracks open between them. Settled: rubble fills the cracks
  partly and lies in slopes under each cliff, grassed over in places (a third of the bare
  rock); small boulders lie on the slopes. Above the cloud, grass.
- Heaved blocks (`Joints`): the stone's top is cut along its joints into blocks ~80 across
  (the cells of a jittered grid of points). Every block within 48 of a great root (330–1,320
  from the axis) was levered up by it: hinged on its bottom edge on the side away from the
  root, its edge over the root lifted until its underside clears the root by 3, plus up to
  0.4 rad more for the biggest roots, at most 1.5 rad (nearly on end), and pushed up to a fifth
  of its depth further off. Its depth is 14 + 0.9 × the root's radius + up to 14, at most 55.
  Where it lay the ground drops to its underside, a third full of rubble. So along each great
  root the blocks on both sides stand tipped up over it, leaning over the root: sheer faces
  of the stone's broken side, its layers running across them at the block's tilt (the
  ground's strata, carried round with the block), overhangs over the root. Each block's top
  is a plane fitted to the land as it was (sampled before the heave); its edges are cracked
  back 1.5–3 from the joint and rounded where top meets side; its underside is rough; its
  top is grassed while it still faces up (tilt under 0.95). Drawn in `CloudFloorGenerator`
  by moving each block back to where it lay (Rodrigues rotation about the hinge) and testing
  the joint cell there; only blocks whose moved extent covers a column, and not deeper than
  3 into the ground. Built once per seed; the drawn extents are indexed by joint cell.
- Gorges (`SplintersShape.gorge`): clefts 50–150 across with near-sheer walls, 260–460 deep
  but never below −5,040 (into the Splinters' solid stone, 750 above the forest), winding across the land in long lines (where `|noise|` at 1/650 is
  small, masked off in places); none within 420 of the axis or past 1,300. The roots follow
  the uncut surface, so they bridge them.
- The shaft is the hollow tree's taproot (below). The breath comes up it, and the shaft's light
  goes down it (`meanRadius` is its hollow's radius).
- The underside: the forest's ground, grass over dirt facing down, scorched (`BASALT`,
  `OBSIDIAN`) within 300 of the axis.
- Cost at the bench spot: ~51 MB of chunk meshes; the Cloud Floor's, roots and heaved
  blocks, ~87 MB, ~5.5 ms a chunk to generate.

## The Hollow (`world/gen/roots/HollowTree`)

The first tree of the forest grew on the axis; the geyser's steam killed it and rotted it out,
and the way down through the Splinters and the forest is its inside. Three generators ask it for
blocks near the axis before anything else: the Cloud Floor, the Splinters and the dome.

- The hollow: 100 in radius, ragged ±9.
- The walls: 30 strands of root grown together, as a fig's trunk is, standing in a ring round
  the hollow; each wanders round it and in and out, swells and thins, so gaps open between
  them. Skin `DEADWOOD` with `BARK` furrows running along the strand (and `MOSS` in the
  forest), `ROTWOOD` inside; rotted through in holes (stride 1). The strands' paths are a
  table per row built once per seed.
- The stump, on the Cloud Floor: every strand snapped at its own height, 25–130 above the
  stone, tapering to a splinter; the Hollow's 15 dead roots pour out of it as tubes, 25–40
  thick, across the crater and the land (`RootedForest`).
- The taproot, through the Splinters: strands 13–25 thick on a ring of 109; its middle wanders
  up to 26 off the axis and back. The steam's minerals streak the faces towards the hollow
  (`OCHRE`, `SALT`).
- The trunk, in the forest: strands 25–50 thick on a ring of 126, splaying out to 200 into the
  ceiling, where 12 dead roots run out as tubes half sunk in it; bracket fungus up the outside.
  Each strand breaks off within 60 of −6,470, below the canopy, and 2 in 5 hang on as rootlets
  50–200 long.
- Inside: bracket-fungus shelves (`FUNGUS`, ringed with `ROTWOOD` on top) every 50–80 blocks
  from the stump to the break, each on roughly the opposite side from the last and reaching
  past the middle, so there is no straight view (or fall) from one layer into the next. None
  within 30 of a layer boundary.

## The Upside-Down Forest and Oceania (`world/gen/dome`)

One chamber 2,000 in radius (`DomeGenerator`): the ceiling is the Splinters' underside, flat
out to r = 1,100 and then curving 520 down to the wall; the sea fills its floor.

- Ceiling: grass over dirt, facing down, scorched round the hollow tree, pushed down into
  slabs along the roots hanging from it (`RootedForest.ceilingHeave`).
- The forest and its canopy (above, `roots`); bushes on the ground (the ceiling), one per
  26-block cell at 45%; a few vines hanging from the ceiling and moss from the canopy's underside
  (stride 1). The hollow tree's trunk in the middle (above).
- The sea: `WATER` from −6,600 down to ~−7,080, `BRINE` below (a second surface where they
  meet), bed of sand and fungus (salt under the brine) at ~−7,370, rising 520 near the wall.
- The whirlpool: the surface drops as `SEA − VORTEX / r²`, reaching the bed at r = 150, with an
  open air core straight down into the Drain.
- The wall carries four old shorelines (−6,440, the beach at the surface, −6,760, −6,920):
  shelves 45 ± 25 wide with ruined `SANDSTONE` walls and pillars on them.
- Log rafts (`WOOD`) float on the sea, a quarter sunk to the bed. Mushrooms grow on the floating
  ones (`FineShapes.mushroom`, `MUSHROOM` caps on pale `STEM`): up to four big ones a log, 2.4–5.6
  tall, each with up to five small ones round it, a quarter to three quarters of a block across.

## The Drain (`world/gen/drain`)

A `BASALT` shaft 150 in radius. Two helical ledges wind down its wall, one turn per 280 blocks,
11 deep, each carrying a stream (`WATER`) with a sheet of `FALLING_WATER` spilling off its rim.
The middle is open all the way down.

## The Boiler (`world/gen/boiler`)

The Drain flares (over 130 blocks) into a chamber 750 in radius with its floor at ~−9,300,
ordered by distance from the core below:

| Ring | Radius | What |
|---|---|---|
| Pit | < 260 | Open, down to the Source; walls of `OBSIDIAN` |
| Obsidian | 260–420 | `OBSIDIAN` floor with `LAVA` channels winding through it |
| Vents | 420–640 | `BASALT` with hot pools and vent towers 20–140 tall (one per 60-block cell at 60%), `OCHRE`-capped |
| Crystals | 600–750 and the wall | `CRYSTAL` beams 40–170 long and 5–14 thick, from the floor and the wall; mineral crust on the wall |

A ring of `FALLING_WATER` falls from the Drain's mouth (r 136–152), fraying 150–480 below the
ceiling.

## The Source (`world/gen/source`)

A cavern 300 in radius and 290 high centred at −9,700, opening up into the Boiler's pit. In it
the `CORE`, a glowing ball 70 in radius at −9,725, with a bubble of open air 170 around it;
below −9,880 a `LAVA` lake. Walls: an `OBSIDIAN` skin with lava streaks over `BASALT`. Below
−10,000 everything is solid.

`LAVA` and `CORE` glow: the shader lights them by themselves instead of by the light around
them (`VoxelType.isGlowing`).

## Distant terrain sampling

Each generator's `sample` takes one point per coarse voxel straight from its rules, without
generating full chunks: `IslandProcessor` from its columns, the others from the same
`block` rule at a stride (`GridGenerator`). Detail smaller than a voxel is left out. Details in
[`architecture.md`](architecture.md#distant-terrain-worldlod-renderlodmeshes).

## Rules

- Generation must stay deterministic and seedable: noise comes only from seeded `FastNoiseLite`
  instances, never from `Math.random` or shared mutable state.
- Each worker thread owns its own generator, `VoxelData` and caches (the streamers keep them in a
  `ThreadLocal`); a generator is never shared between threads.
- A processor that has to agree with another on geometry shares its constants (like
  `IslandShape.FLOOR_Y`) instead of copying them.
- When you add or change a layer, update the table above and `Atmosphere`'s moods.
- Check a generation change with `./gradlew slice` before and after (see
  [`checking.md`](checking.md#terrain-slices-slice)); the second run draws what changed.
