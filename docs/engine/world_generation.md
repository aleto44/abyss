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
| `places/Places` | what people built below, and what is left of it, put into the ground once every layer is there ([below](#shelters-and-abandoned-places)) |

Every layer is hand-shaped: shapes laid out on purpose (walls, ledges, islands, trees, cracks)
rather than one noise formula with different numbers. The generators below the gardens extend
`GridGenerator`, which runs the same per-block rule for chunks and for distant samples: it
fills each column's position, distance and angle from the axis once (`columns`), asks
`block(col, x, y, z, stride)` for every point, then lets the generator draw its objects over
the result (`stamp`: trees, spires, vents, crystals, with `ball` and `rod`). What is smaller than a
voxel still has to show from afar when there is much of it; see
[Distant terrain sampling](#distant-terrain-sampling).

### Fine shapes

In a chunk, a block can be finer than a block: `FINE`, 4 × 4 × 4 cubes a quarter block wide
with a material each (see [`architecture.md`](architecture.md#data)). While a chunk is generated
its `FineGrid` is the thread's active one (`FineGrid.active()`), so stamps reach it without
passing it along. Distant terrain has the same for what `block` makes `FINE`: cubes a quarter of a *voxel*
wide, from `fineCube` with the stride (the Throat's nets and the Hollow's fungus use it; `stamp`s don't).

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

The world descends through eleven layers (`Layer`) to the core at y = −12,900 (`Layer.BOTTOM`).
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
| Cloud Floor | −4,000 to −6,600 | A hall 6,400 across and 2,600 high: a deck of cloud, five banks of separate clouds under it, and a land of the forest's roots and the stone they broke, standing in spires up to ~2,000 high; rain below the deck | 60 flaring to 3,200 |
| The Splinters | −6,600 to −7,200 | 600 of layered stone that the forest's roots ripped apart; the hollow taproot of a dead tree through the middle, and six of its other great roots as tunnels | 170 (the hollow) |
| Upside-Down Forest | −7,200 to −8,100 | The upper part of a chamber 8,000 across: a forest hanging from its ceiling round a dead mother tree, closed underneath by its canopy | 4,000 |
| Oceania | −8,100 to −10,300 | The same chamber, its wall flaring out to 11,200 across, 1,550 under the canopy: a sea of fresh water over brine under the mother tree's dead crown, a whirlpool in its middle | 4,000 flaring to 5,600 |
| The Drain | −10,300 to −11,300 | The whirlpool's shaft: water spiralling down its wall on two helical ledges | 48 |
| The Boiler | −11,300 to −12,300 | A hot chamber 1,500 across: lava and obsidian round a pit, vent towers, giant crystals | 150 flaring to 750 |
| The Source | −12,300 to −12,900 | The core: a white-hot ball in a cavern with a lava lake | 300 |

## The island (`world/gen/island`)

The surface is an island in a deep sea, with the abyss in its middle: from the side, the top of
a cone standing on the sea bed at −1,400, with the pit going down through it, as in Made in
Abyss's cross-section. `IslandShape` is a heightfield plus a 3D pit wall and ledges;
`IslandProcessor` turns it into blocks.

| Part | Where (distance from the axis) | Shape |
|---|---|---|
| Pit | 0 to ~1,000 | Open down to y = −1,500 through The Edge and Forest Depths, its wall noisy within ±22 blocks and leaning in 8% down to −1,000; from there a funnel narrows it to ~350 at −1,500, where the Hanging Gardens' shaft carries on. Ledges stand out from the wall (below). The biggest thing on the island |
| Town slope | ~1,000 to ~1,620 | Rolling grass rising from ~70 above the sea at the lip to ~230 at the crater wall, lightly wooded, with 4 to 8 shallow vales, a lake or two in each (`Vales`); room for a town later |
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
- **Caves** (`IslandShape.grotto`, `IslandShape.cave`), in near chunks and 2-block voxels (larger
  ones leave them out): 1–3 grottos at the back of each staircase promontory, 12–24 blocks wide,
  25–60 deep, 8–15 high under an arched roof, with a floor level with the ledge, narrowing and
  winding as they go in; and winding tunnels a few blocks across (two 3D noises near zero, in
  clusters) in the wall's first 40 blocks from 20 down to −1,000, wider just above a ledge's
  top so more of them open onto one. They add ~0.7 ms to a chunk on the wall. Light fades into
  them by how closed in they are (openness, in [`architecture.md`](architecture.md)). One that comes within 5 blocks of
  the wall's face goes on through it (`wallCave`), so no thin shell is left before it.
- **No loose rock.** The wall's and the ledges' roughness is a noise on their surface: every block behind the same bit of
  face gets the same value (`IslandShape.wallRoughness`), so nothing stands off from the wall by itself. What caves and
  streams still cut off is taken out: `IslandProcessor.dropCrumbs` follows each piece of rock in a chunk by the wall, into
  the next chunks if it must, and leaves it out if it comes to fewer than 4,000 blocks that touch nothing else. It looks again
  once streets and platforms are cut, but never takes what was built. Below −1,040 rock floats and is meant to.
  `FloatingRockTest` looks for loose pieces in four places round the pit on three seeds.
- Check walkability with a flood fill over standable blocks (a 1-block step up, drops of 3 at
  most) from the town slope: in seed 42 it reaches −1,452.
- By the lip the uppermost ledges reach over the slope that runs down into the pit. There the slope is their top, and their grass and
  trees stand on it (`IslandProcessor.ledgeBlock`, `ledgeTreeGround`; `LedgeTreesTest`).
- Ledges in The Edge carry a few small trees; those in Forest Depths a dense forest of big trees
  that grow with depth (trunks 9–18 tall, half of them 2 × 2, at the top; up to 34 tall, 3 × 3,
  with wider crowns at the funnel's foot), and its pit wall has curtains of vines. Distant
  terrain shows the same trees (below).
- **Hanging growth** (`IslandProcessor.hanging`): from a fifth of the columns under a Forest
  Depths ledge hangs a vine (or, one in four, a root): a few blocks long under the top terraces,
  up to ~50 at the funnel's foot.
- **Floating rock**: from −1,080 down, the gardens' floating islands (`Floaters`, below) start
  over the funnel's open middle, as boulders and small islands; the island's generator stamps
  them into its own rows, so one across −1,500 comes out whole.
- The lowest ledges are kept thin enough to end above −1,500, so the floor doesn't cut one off
  flat.
- Sea level is y = 0. Open space below it and above the ground is `SEA`, which has no faces;
  `render/OceanRenderer` draws the water surface.
- **Water** (`IslandWater`): a drainage pass from rain fills the few lakes in the town slope's vales (`Vales`), runs
  streams out of them and along the ledges, with waterfalls wherever a stream reaches an edge
  (153 in seed 42, cascading from ledge to ledge) and springs at some grottos. See
  [`water.md`](water.md#where-water-is-drainage-worldgenislandislandwater).
- **Town and port sites** (`IslandSites`): where the settlement goes, found once per seed, on first use. The staircase and
  the bay are chosen on the ground as it would be without vales or water, so a change to those doesn't move the town to
  another; the exact spots then on the real ground. It tries the head of each of
  the four staircases with several bays: a plot fit to build on, the nearest fall over the lip, a
  sheltered shore a ship can reach from the open sea, the cheapest road (Dijkstra on 16-block
  cells, steepness costing extra; a rough line, which `Road` turns into a path), and ropeway towers over the crater wall (spans of 40 to 240 blocks, the
  rope no steeper than 45°). Takes about half a second a seed once the water is known. Maps and
  numbers: `./gradlew sites` ([`checking.md`](checking.md#town-and-port-sites-sites)); why:
  [`town.md`](../game/town.md#on-any-seed).
- **Streets and plots** (`TownPlan`, on the ground kept by `Layout`): the town and the port laid out on
  those sites, once per seed, on first use. The ground is a 640-block square in
  2-block cells. A street is a cheapest path over it, lanes keeping off other streets; a plot is an
  axis-aligned rectangle on free, dry ground, the best by a wish of its own (near the gate, by the water,
  far from it). Takes about a second a seed once the sites are known. `TownPlanTest` checks that streets join up and
  every door is on one.
- **The town built** (`Town`), stamped over the finished island, after the water. Its parts:
  - `TownGround` makes the ground fit: per column, what it became (bank, street, deck, plot, field) and its new
    height. A street's height follows the smoothed ground, climbs at most 0.75 a block, is kept at the height of
    any street or square it meets, and clears a stream by two blocks; it is stored for each quarter of a block, so
    ramps are smooth. Ground within 8 blocks is drawn up or down to it, and
    has no trees where it was (`TownTreesTest`). Buildings then take the street's height.
    Where the ground falls more than 2 blocks below a floor the plot is `RAISED`: open underneath, with legs
    (`Buildings.legs`, a model as tall as the fall) kept beside the sites; a home more than 5 above it is left out.
    `Layout` steers buildings away from both.
  - `Buildings` draws each kind as a `Model`: an array of quarter-block cubes, with its hollow parts marked so they
    clear the ground. Models are shared by all buildings of a kind, age and variant. Furniture that holds something (crates, barrels, shelves,
    tables, chests, the leader's hoards) is noted as it is drawn (`Buildings.Store`), so new furniture needs a `m.store(...)` to be opened.
  - `Road` is the path from the end of one Port Road to the other, for people and hand carts: 3 blocks wide, bare earth.
    Within 88 blocks of the rough line it searches 6-block cells in 16 directions, so that a turn costs something and
    steep ground is climbed in hairpins. Its height is then kept to at most 0.3 a block, or up to 0.46 where the
    gentler path would need too much digging. Up to 5 blocks are cut and 4 filled; over more it is a timber bridge, and
    more than 7 below the ground a propped tunnel, which also goes straight through crests up to 36 blocks thick.
    Where that is still a lot of digging the search runs again with those places dearer. It is kept in tiles of 128 blocks,
    each a `TownGround`.
  - `Ropeway` hangs an endless rope between the stations, on timber towers. `TownPlan` picks each station together with
    its towers, trying other plots until a rope clears the ground on both its sides all the way to the pass. A plot whose ends point more than 50°
    away from the pass is taken only if no other on any street will do: the rope would turn back along the station's own wall. Where a station
    stands with its back to a slope the ground in front is dug off for the crates (`TownGround.lane`), and no tree grows that would
    reach them (`Ropeway.over`). The rope and the crates on it are quarter-block cubes listed by chunk, drawn in distant terrain only in 2-block voxels: a rope is a quarter block thick.
    Only the still parts are blocks; the crates move (`life/Machines`).
  - `Lift` finds places for the stations on the lip: every pair of a spot there and one on a ledge below is judged by the
    ground first, then sounded block by block for room for the platforms, the ropes and the cars, sampled every 0.7 blocks. The best 260
    are kept, and the set of up to three is chosen from them together: one by one, the first took the spot that left no room for
    others. How far apart they land counts most. It draws both platforms, and its path is a `Road` to the nearest street.
  - `TownMap` is what `life/` reads: every building with its floor and which way it faces, what furniture holds something (`Fixture`), the streets, paths, lifts and stations.
  - Where one street comes in on another's bridge, the rail is left open there (`TownGround.openRails`).
  - `Town` stamps all of it into chunks and into distant voxels. Distant houses are solid; in 2- and 4-block voxels they are
    `FINE`, and a roof on posts is not filled (`Model.hollow`). From 4 cubes up, a voxel's material is picked by its share of the wall, so frames and windows neither
    vanish nor take over, and in 8-block voxels and up as many voxels stand as fill what the houses do.

  It is worked out on four low-priority threads, started with the game (`Town.prepare`). Chunks wait only for where the
  two places and the ways between are, unless they are within 640 blocks of a place or 128 of a way. Trees keep 4 blocks off (`Town.clear`). A new kind of
  building needs its size in `TownPlan.Kind`, a place in the plan and a drawing. `TownTest` walks to every door,
  `WayTest` walks the whole path in the generated blocks and checks that the towers, the rope and the
  cars' ways are clear of everything, and `LifeTest` follows everybody for an hour.
- Rock is in 5-block strata of `SANDSTONE` and `OCHRE`, turning to grey `STONE` from y = 40
  down, so the pit's wall is grey below its tan lip.
  Steep ground and anything above ~560 is bare rock; otherwise grass over 4 blocks of dirt.
- Anything that varies only with the angle around the axis (crest height, coast distance)
  must be smooth around the circle, or it is smeared down the slopes as streaks along the
  fall line. Fine crest detail fades out within 200 blocks of the crest.
- Trees: one candidate per 7-block cell, a ragged leaf crown on a round trunk of quarter-block
  cubes that flares at its foot. On the slopes `IslandShape.forest` says where woods are, and how dense: up to 88% of cells inside, with
  glades. Inside they grow taller, one in 32 is old and twice as thick, and from about y = 120 to 230 firs take over. `IslandProcessor.trees` lists
  those in a square, for whoever fells them. In the abyss trees 2–3 thick (Forest Depths) have 3–4 buttress roots running
  out into the ground.
- Columns are computed on a grid with a border (slopes from the neighbours), once for all the chunks standing on one
  another: `ColumnGrid` shares them between workers, for near and distant chunks alike. It may only hold what follows
  from the seed and the position.
  Chunks wholly above −1,500 skip the density pass; a chunk across −1,500 runs both.
- Distant terrain uses the same column rules (`IslandProcessor.fillColumns`, `typeAt` with a
  stride) and the same trees (`IslandProcessor.sampleTrees`), so the forest seen from across the
  pit is the one you walk into, up to 16-block voxels: crowns ragged at the edge as near ones are, or, where
  voxels are as big as crowns, one voxel for as many of the trees as cover the ground their crowns do; and
  as many trunks as cover what the trees' do, not one a voxel thick for each. In 32-block voxels leaves
  cover most of Forest Depths' ledges as high as its trees, and forested ground elsewhere is
  leaf-coloured (`DistantForestTest`). At stride 1 it matches the near chunks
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

Distant terrain draws the chamber, the islands, the vines under both (`Strands`) and the trees, up to
16-block voxels (`Floaters.TREE_MAX_STRIDE`), from the same rules. An island is never a single voxel thick:
it would be all grass, seen from below too. The pit's falls come down into the hall and give out at
their own heights (see [`water.md`](water.md)). Not walkable: the islands are spaced with drops and gaps between them.

## The Throat (`world/gen/throat`)

A tube of pale `WINDSTONE` 1,500 blocks long and 60 in radius (`ThroatGenerator.RADIUS`),
polished smooth by the breath (noise of only ±3.5). Its cross-section is an ellipse (14% flat)
whose long axis turns as you go down, so the tube twists; the last 60 blocks at each end round
out to a circle to meet the gardens' foot and the Cloud Floor's ceiling.

- Hollows: the wall is divided into a grid 40 around by 12 high and a third of the cells hold a
  hollow, a half-ellipsoid 2–4 deep with a flat floor, the only places to stand besides the caves.
- Silk nets: one per 190-block cell at 60%, strung across the tube: `SILK` spokes and rings,
  sagging in the middle, with torn sectors. Strands are quarter-block cubes (`FINE` blocks,
  `fineCube`): spokes 0.26 in radius, about two cubes thick, rings 0.18, one cube.
- Caves (`caves()`, `inCave`): five down its length, 180–360 blocks apart, each on a different side. A landing in the wall
  under a triangular mouth, a crack running up above it to be found by, a passage that bends out of the
  wind, and a room 25 blocks in with grit on its floor. `ThroatCavesTest` walks each from mouth to room.
- Hollows are drawn at stride 1 only, nets up to 4 (as cubes a quarter of a voxel wide, so they stay the
  thin webs they are; `DistantNetsTest`; past that a strand is well under a pixel), caves at
  every stride.

## The Cloud Floor (`world/gen/cloud`)

Out of the Throat the walls flare (ease-out over 250 blocks) to a hall 3,200 in radius, its
wall bulging ±55, `BASALT` below the deck and stone above. The land is ~2,600 below the ceiling,
so the layer is a long fall broken up by cloud and spires.

- The deck: `CLOUD` from ~−4,385 up to ~−4,338..−4,308: its top a sea of cloud in soft
  rounded swells, its underside hanging in broad bulges up to 34 deep, torn open where its
  noise is low, so there are holes to drop through.
- The banks: five layers of separate cumulus clouds (`Cumulus`) under the deck, their flat
  bases at −4,700, −5,060, −5,420, −5,780 and −6,140 (`BANK_BASE`, ±15 a cloud). At most one
  cloud in each 300-block cell of a bank, two in three cells filled, none near the wall. Each is
  built from rounded puffs, spheres cut off at the base: a broad body of 6–9 big ones sitting on
  the base (so its sides bulge out over it), 2–4 towers rising out of its middle and 2–4 small
  puffs heaped on top; 70–190 in half-width (wider along its heading), up to ~1.55 × that high,
  edges knobbled by a noise (1/16) on every puff's radius. A column holds one span per cloud,
  from its lowest puff's underside to its highest top. Clear air between them, so coming down is a crossing from cloud to cloud, among the
  tallest spires. (Planned, not built: gusts of wind across the
  hall that push anyone coming down the Throat's line off it, out over the banks.)
- The floor is the top of the Splinters' stone, heaved by the forest's roots
  (`splinters/SplintersShape`, below), at ~−6,590 (`RootedForest.GROUND`): roots sprawling
  everywhere over broken slabs, hills over the giant trees, spires of levered-up stone
  (`roots/Spires`, below) standing on it all, gorges between, and in the middle the low mountain
  the Hollow's root lifted, 450 high, with its broken stump on the summit (`roots/HollowTree`,
  below) and its dead roots pouring down the flanks. Six more broken stumps stand open on the
  land: the tunnels down to the forest.
- Rain: `FALLING_WATER` from the deck's underside in a few columns in 30,000 (stride 1 only).

## The great trees (`world/gen/roots`)

The Upside-Down Forest's trees and their roots are one model, `RootedForest`, built once per
seed and shared read-only; three generators draw from it, each only its own rows: the forest
(trunks, limbs, crowns, the roots along the ceiling), the Splinters (the roots in the stone)
and the Cloud Floor (the roots sprawling over the top of the stone). Why it is shaped this way is in
[the lore](../game/lore.md): the trees grew down towards the core's light, and their roots go up
through the stone to the rain on top of it.

- The mother tree (`planMother`, planned first so everything else keeps clear of it): the
  Hollow (below) was the forest's first and greatest tree. Its hanging trunk is `HollowTree`'s;
  `RootedForest` adds its 9 great roots, as big as the one that became the shaft (105–150 in
  radius at the trunk, tapering), running out across the ceiling, half sunk in it and sagging
  off it in places, each with 1–3 side roots. Dead tubes (`TUBE`, `DEADWOOD`), rotted through.
  - The tunnels (`tunnel`): six of the nine (all but every third) turn up, 30–60% of the way
    out, through the stone to the land. The hanging part ends rotted open; just past it the
    tunnel's mouth hangs open 0.7 × its radius under the ceiling, and the tunnel climbs,
    steepening, 120–280 out and up through the stone to the land (`GROUND` plus the mountain
    there, +15). There it stands as a broken stump (`STUMP`, `BrokenEnd`), as the Hollow's own
    stump is: a shell round the hollow (inside at 0.65 × its radius), up to 2.4 radii tall on
    one side, a lesser stand across from it, low between; snapped in slats ~16 round, a section
    fallen away now and then (8% of slats), splintered along the edge (up to 0.36 radii down);
    thinning to 0.3 of its thickness at the top; cracked along the grain (2 wide, ~40 long),
    rotted through in holes, mossy up from the foot, scraps of bark low down, a cleft into the
    hollow under the tall side. Its shell goes on 160 down under its foot, to meet the land
    wherever it lies. Hollow inside, so each is a way down from the Cloud
    Floor into the forest. Giants' hills and spires keep clear of the stumps (`tunnelTops`).
  - 6–8 dead limbs, 45–85 in radius and 350–800 long, out and down from the trunk, broken off
    in splinters with stubs of lost branches; bracket fungus in clusters up the trunk's outside
    and on the limbs.
  - The crown (`crown`): where the trunk ends, 230 under the canopy, 12–15 great boughs, 55–95
    in radius, spread out and down 800–1,300, hollow while 12 or more thick (so they decay as
    the great roots do). A dead snag: crooked (each piece kinks ±0.4 sideways and ±0.22 up or
    down), 30% of the boughs snapped off a third to two thirds of the way out; each forks 1–2
    times on each of its middle pieces into lesser boughs (half as thick), themselves broken off
    20–100% of the way along their 250–550; the twigs long gone, only now and then a stub 25–70
    long. Every end broken as dead wood breaks (`brokenTip`, `BrokenEnd`): 7–10 slivers of its
    rim carry on along it, 0.3–2.7 of its radius long, long on one side, splayed out a little,
    round the open end of its hollow. It spreads more than it droops and
    reaches no lower than 420 under the trunk's end, so it hangs dead high over the sea (~870
    above it), its middle open under the trunk.
  Other trees keep clear of all of it.
- Giants: 24, 720 apart, in a ring 1,300–3,300 from the axis. Trunks 84–150 thick with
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
    at two thirds of the radius, open-ended, holes rotted through). From 12 in radius
    (`DECAY_RADIUS`, the Hollow's great roots, limbs and crown) they decay as its stump does:
    grooved along their length where the strands they grew from fused (one per ~7 of radius,
    6% of the radius deep), split along the grain (`BrokenEnd.crack`, 5%), weathered bare with
    strips of bark left 4 wide and ~28 long, moss in patches on top, and rotted through in
    windows drawn out along the grain (10 round, 30 long);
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
- The forest between them, placed by dart throwing (each tree keeps a spacing from the rest,
  checked against a 256-block spatial hash), the spacing set by a slow noise so trees stand in
  groves (100 apart) and thin out into glades (260 apart), from the clearing round the mother
  tree (900) to near the wall. Canopy trees, trunks 26–60 thick, each hanging down to the canopy
  (below), leaning in to the axis and bending its own way, with burls along it. Five kinds:
  - columns: straight, limbs only low down;
  - spreaders: fork halfway into 2–3 leaders, each spreading out and down with its own limbs;
  - stranglers: in the groves, their limbs dropping aerial roots back up to the ceiling, which
    thicken into columns;
  - snags: dead (`DEADWOOD`), broken off with a splintered end, stubs of limbs and bracket
    fungus (`FUNGUS`) on them;
  - young trees: most of the trees, in the gaps, trunks 8–17 thick, 40–250 long, a few roots along the
    ceiling.
- Connections (`connect`): what makes the forest one place. Each giant reaches for its 5 nearest
  neighbours (within ~950), each other grown tree for its 2–3 nearest (within 160 + 6 × its
  trunk radius); per pair, most of the time:
  - a bridge (`bridge`): a limb grown across to the other trunk and grafted onto it, thick or
    thin (7–45% of the thinner trunk), thinning to the middle and sagging 4–18% of its length,
    bowed sideways, half of the live ones with a leaf mass on them; giants often get one each
    way;
  - an arch (`arch`): a root leaving the ceiling at the tree's foot, 18–40% of its trunk's
    radius (the bigger the tree the bigger the root), sweeping down 30 + 18–48% of its length
    and up again into the neighbour's trunk near its top or into the ceiling beside it.
  Both stay above the canopy. They are the ways from tree to tree.
- Fallen trees: about 170 dead trunks lying on top of the canopy, where they fell.
- The canopy (`Canopy`): every crown grown together into one roof of leaves at ~−7,850, 30–90
  thick, lumpy on both faces, swelling ±60 over ~300 blocks and rising near the wall, with a few
  small holes; moss and vines hang from its underside. It hides Oceania from the forest, and the
  forest from Oceania: you drop through it to go on. Nothing hangs below −7,960 (`LOWEST`) but the
  mother tree's trunk and crown.
- Cost: ~580 ms to build per seed (measured before the spires, tunnels and crown), ~4,200
  trees, ~680,000 primitives (~50 MB once trimmed by `compact`; the test JVM gets 2 GB for it).

### Spires (`roots/Spires`)

Shards of the stone the roots levered up on end, built with the forest and read as a height
added to the land (`sample`), so the roots on the surface lie under them and come out of their
walls:

- a ring of 12–15 round the Hollow's root (395–1,300 out), the tallest, up to ~2,050
  (`CENTRE_MAX`), splayed out from the root;
- 18 lower ones (500–1,300 high) on the mountain's flanks, 1,100–2,000 out;
- a cluster over every giant, 9–24 × its trunk radius high, taller near the trunk;
- 160 lone spires, 120–770 high, scattered between.

Each breaks as real stone does, along its joints and its beds. Its footprint is a blocky ellipse
(superellipse, power 2.5), but its outline is made of columns:

- Pillars (most): the stone's vertical joints (a jittered grid of points 9–42 apart, by the
  shard's width) cut it into columns, each standing to its own height, tallest in the middle
  and lower and more varied out to the edge, one in eight broken off low. Each column broke off
  along a bed, so its top is flat at a multiple of the bed's thickness (5–48), and it rises in
  2–9 tiers, each set back from the one under it, so its face is a stack of ledges. Between
  columns the joints stand open as deep slots; rain has fluted the faces in vertical grooves
  (±2.6). The stone's layers run level through a pillar. Ledges hold soil: grass on most of
  them (`SplintersShape.material`).
- Slabs (a third of those away from the root): a bed levered up whole and tilted, thin across,
  its face a plane rising to a top edge broken off column by column; its layers run parallel
  to that face.

A rubble apron lies round each. None near a tunnel's stump, the root, or the hall's wall; the
giants' clusters stop at 1,250 high; the highest round off 120 under the cloud deck. Looked up
through a 128-block grid.
- Drawing (`RootedForest.Stamper`): primitives are tapered rods (`BARK` or `DEADWOOD`), tubes,
  boulders and ellipsoids (`LEAVES`, or `FUNGUS` brackets), found through a 64-block grid. At
  stride 1, round each root over 3 thick the stone first splits: a gap along it in places and
  3–5 cracks running out from it, closing with distance. Then boulders, wood,
  the tubes' hollows and leaves, in that order.

## The Splinters (`world/gen/splinters`)

600 of stone in layers (`STONE` with `SHALE` bands), ripped apart by the roots: the hollow tree
and the tunnels through it, the roots and the cracks round them, and rips through its whole
thickness (`SplintersShape.ripped`): fissures running steeply down (where a 3D noise at 1/170,
squashed upright, is near zero, wider where a slow mask is high) and torn-out chambers. Rips
stop 70 above the forest's ceiling, so the forest stays hidden but for the tunnels, and keep
420 from the axis.

- The heave: over each giant a rise across its root spread with a peak over the trunk
  (`RootedForest.surfaceBase`), 4.2 × its trunk radius high (×1.5 for the oldest, ~470), and
  on it and everywhere else the roots' slabs (`RootedForest.heave`, above). In the middle, the
  mountain (`RootedForest.mountain`): the Hollow's root lifted the stone 450 at the root's wall,
  spreading out to 1,400 from the axis. The spires (above) stand on all of it. The rock layers bend
  up with it near the top and lie flat deep down, so cliffs show how far the stone was pushed.
- Broken (`SplintersShape`): on the rises the stone also cracks into plates ~72 across, each
  pushed up or down and tilted; cracks open between them. Settled: rubble fills the cracks
  partly and lies in slopes under each cliff, grassed over in places (a third of the bare
  rock); small boulders lie on the slopes. Above the cloud, grass.
- Heaved blocks (`Joints`): the stone's top is cut along its joints into blocks ~80 across
  (the cells of a jittered grid of points). Every block within 48 of a great root (405–3,100
  from the axis, not under a spire) was levered up by it: hinged on its bottom edge on the side away from the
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
- Gorges (`SplintersShape.gorge`): clefts 50–150 across with near-sheer walls, 380–680 deep
  but never below 110 above the forest's ceiling, winding across the land in long lines (where
  `|noise|` at 1/650 is small, masked off in places); none on the mountain (within 1,500 of the
  axis) or past 3,000. The roots follow the uncut surface, so they bridge
  them.
- The shaft is the hollow tree's taproot (below). The breath comes up it, and the shaft's light
  goes down it (`meanRadius` is its hollow's radius).
- The underside: the forest's ground, grass over dirt facing down, scorched (`BASALT`,
  `OBSIDIAN`) within 700 of the axis.
- Cost at the bench spot: ~51 MB of chunk meshes; the Cloud Floor's, roots and heaved
  blocks, ~87 MB, ~5.5 ms a chunk to generate (measured before the layers were deepened and
  widened; not measured since).

## The Hollow (`world/gen/roots/HollowTree`)

The first and greatest tree of the forest grew on the axis; the geyser's steam killed it and
rotted it out, and the way down through the Splinters and the forest is its inside. Three
generators ask it for blocks near the axis before anything else, and call its `stamp` for the
mushrooms: the Cloud Floor, the Splinters and the dome.

- The taproot, the behemoth, through the Splinters: a hollow 170 in radius (ragged) inside a
  solid wall of dead wood 55 thick (`DEADWOOD`, `ROTWOOD` in it), out to 255; its middle wanders
  up to 60 off the axis and back. Rotted through in windows where a 3D noise is high. Outside
  the wall, 30 strands of root it grew from, fused, as a fig's trunk is, wandering in and out
  (the strands' paths are a table per row, built once per seed). The steam's minerals streak
  the inner face in the stone (`OCHRE`, `SALT`). Where the stone split away from it there is a
  crevasse round the root in places, up to ~28 wide.
- The stump, on the Cloud Floor: the root broke out at the summit of the mountain
  (`RootedForest.mountain`, at ~−6,140), among the tallest spires, and broke off as a dead
  stump does (`HollowTree.stump`). One shell of wood round the hollow, its top height kept per
  angle (`stumpTop`, built once per seed): standing up to 400 on one side (a broad lobe ~140°
  across), ~210 on a lesser stand across from it, ~50–90 between; broken in slats 10–30 round,
  each snapped at its own height so the top steps sharply, with 3–5 notches where a section fell
  away; and along the edge splinters 2.5 round and 3 deep at their own heights, up to 58 down.
  The wall is 55 thick at the foot, flared 26 more there, and thins to a fifth of that at its
  top. Cracks 2 wide run up its outside; moss climbs 18–58 from the foot, scraps of bark below
  70, weathered wood above, soft rot inside. A cleft into the hollow, 95 high and pointed, opens
  under the tall side's flank. The strands stand on it as ribs, ending 35–90% of the way up.
  Rotten wood is heaped round the foot outside (up to ~25 high, 45 out) and against the inside
  of the wall. The banks that reach the summit keep 650 clear round it (`Cumulus`), so it
  stands in open air. Its 15 dead roots, 48–84 thick, pour down
  the mountain as tubes 1,100–2,000 long (`RootedForest`).
- The trunk, in the forest: the hollow widens to 280 inside a wall out to 430, the strands
  splaying out ~330 more into the ceiling. It hangs on through the canopy and ends 230 under it
  (`BOTTOM`, ~−8,080), where its dead crown spreads, broken off as the stump is, hanging: from
  `BREAK_TOP` (`BOTTOM` + 30) its wall reaches on down by up to 240 on its long side
  (`BrokenEnd`, 160 slats round), thinning to 0.3 of its thickness at the edge, splintered (up
  to 84) and cracked along the grain; its strands stop 35–90% of the way down it as ribs.
  The hollow stays open below. Its strands' wood stands in ridges along the grain
  (±1.5, 3 round, 9 long), split along it in places, weathered bare with bark in scraps and
  moss in patches. Its great roots, tunnels, limbs and crown are
  `RootedForest`'s (the mother tree, above).
- Inside: small bracket fungus on the wood (`WallFungus`), as it grows up a dead trunk: thin pale fans, most 1–3 blocks
  wide, drawn in quarter-block cubes, one over the other in uneven stacks. The stacks stand bunched in colonies (3D noise,
  1/75) with strays round them and bare stretches between; the minerals' streaks give way to them. There are too many to keep:
  the wall is cut into cells by angle and height, each stack is picked by its cell's hash, and an instance keeps the
  cells asked for last. Each bracket sits on the wall's real blocks (`HollowTree.face`), and none grows over a hole.
- Among them larger ones, the shelves (`HollowTree.brackets`): every 5–95 blocks of height (mostly close) a tier of 5–12, on the
  thickest colony of five places tried. One reaches 22–42 out (one in eight 20 more), the rest 3.5–30, most of them small; a quarter more in the
  trunk, which is wider. The middle stays open all the way down: a drop into the dark, by Alex's choice, and past it
  shelves to land on. In plan half an ellipse with a wavy rim, the top drooping to a thin lip, in raised rings of `STEM`,
  `FUNGUS` and `ROTWOOD`, dark or green by the wall. Tiers stay 45 clear of the layer boundaries.
  Bracket camp and the tunnel's abandoned places stand on them, going by their shape alone (`HollowTree.shelves`).
- Mushrooms: 70% of shelves over 11 in reach carry a clump of 2–10 small stalked ones (`FineShapes.mushroom`, `CAP`,
  at most 1 in radius), stride 2 and finer.
- From afar both are `FINE` up to 8-block voxels, at least a quarter voxel thick. The mineral bands can't be drawn in voxels
  of 4 and up: there each voxel is `OCHRE` or `SALT` by hash, as often as in the bands.

## The Upside-Down Forest and Oceania (`world/gen/dome`)

One chamber (`DomeGenerator`), 4,000 in radius round the forest: the ceiling is the Splinters'
underside, flat out to r = 2,600 and then curving 450 down to the wall. Below the canopy the
wall flares out (from −8,000 to −9,250, `wallRadius`) to 5,600 round the sea, and the ceiling
over the flare is its underside. The sea fills the floor, 800 under the canopy.

- Ceiling: grass over dirt, facing down, scorched round the hollow tree, pushed down into
  slabs along the roots hanging from it (`RootedForest.ceilingHeave`).
- The forest and its canopy (above, `roots`); bushes on the ground (the ceiling), one per
  26-block cell at 45%; a few vines hanging from the ceiling and moss from the canopy's underside
  (stride 1). The hollow tree's trunk in the middle (above).
- The sea: `WATER` from −9,400 down to ~−9,880 (`HALOCLINE`), `BRINE` below (a second surface
  where they meet), its bed at ~−10,170 (below), rising near the wall to a beach that slopes through the tide's twelve blocks, with
  driftwood along the tide mark. Over its middle hangs the mother tree's dead crown.
- The whirlpool: the surface drops as `SEA − VORTEX / r²`, reaching the bed at the Drain's radius
  (`DrainGenerator.RADIUS`, 48), with an open air core straight down into the Drain. The funnel is
  small: 300 blocks out the surface has dropped 18, 100 out about 180.
- The wall carries four old shorelines (−9,260, the beach at the surface, −9,560, −9,720):
  shelves 45 ± 25 wide with ruined `SANDSTONE` walls and pillars on them.
- What floats on the sea is no terrain ([`water.md`](water.md#driftwood-worldwaterrafts-drift-renderraftrenderer)).

### The sea's bed and its islands (`world/gen/dome/SeaBed`)

A forest hangs over the sea upside down, so what lies on the bed is what has come off that forest since the core sank away. It lies in rings:

- **Round the whirlpool**, out to about 430: bare rock with grooves worn into it that curve in to the Drain. The water runs too fast for anything to stay.
- **The mother tree's crown**: the trunk hangs broken off under the canopy ([the Hollow](#the-hollow-worldgenrootshollowtree)), and what hung below the break
  lies here on its side, half sunk into the bed: a hollow trunk 560 long and up to 410 thick, its torn end open towards the whirlpool, holes rotted into its sides,
  and the stumps of nine limbs standing up out of the brine into the clear water. One can swim in; it is dark in there. It lies wherever the islands leave most room.
- **Under the living forest**, from about 760 to 3,700: leaves gone to black `MUD` in long drifts, with fallen trees criss-cross and half buried in it, in heaps where many
  fell. Here and there a grove stands upright, bare: trees that came down with so much rock in their roots that they sank feet first.
- **Beyond the forest's edge**, all of it from about 4,350: pale sand, and boulders off the wall.

In the brine nothing rots, for nothing lives there to eat it: bark and leaves are still on, with salt grown over them. Above it wood rots like any other, with fungus on it,
and mussels along the line. Timber that is too heavy for the sea and too light for the brine hangs on the brine's surface, a second floor half way down.

**The islands** (`Islands`, up to 15): giants that fell crown first and still stand on their heads in the bed. The island is the root plate, stone and soil held by roots, 21 to
47 in radius, its ground 2.4 to 5.4 below the sea's middle level: under water at high tide, dry for one to two minutes of the five at low tide. Hollows in it keep pools. On every
third one an artifact is caught in the roots (`Islands.caught`, placed by `item/Finds`).

All of it is a formula of the seed. Lengths of wood thinner than about a third of a voxel aren't drawn from afar, since a voxel would make beams of them; the rest are drawn at least
as thick as they are. `SeaBedTest` checks the islands against the tide, what they stand on and hold, and that the crown can be swum into. See the `sea-*` views.

## The Drain (`world/gen/drain`)

A `BASALT` shaft 48 in radius (`RADIUS`, which the whirlpool above and the Boiler's ceiling
take theirs from), leaving an open core about 74 across. Two helical ledges wind down its wall,
one turn per 140 blocks, 11 deep, each carrying a stream (`WATER`) with a sheet of `FALLING_WATER` spilling off its rim.
The middle is open all the way down. Distant terrain keeps the stream and the sheet a voxel
thick, up to 8-block voxels, so the screw of water shows the whole way down.

## The Boiler (`world/gen/boiler`)

The Drain flares (over 130 blocks, from its 48) into a chamber 750 in radius with its floor at ~−12,200,
ordered by distance from the core below:

| Ring | Radius | What |
|---|---|---|
| Pit | < 260 | Open, down to the Source; walls of `OBSIDIAN` |
| Obsidian | 260–420 | `OBSIDIAN` floor with `LAVA` channels winding through it |
| Vents | 420–640 | `BASALT` with hot pools and vent towers 20–140 tall (one per 60-block cell at 60%), `OCHRE`-capped |
| Crystals | 600–750 and the wall | `CRYSTAL` beams 40–170 long and 5–14 thick, from the floor and the wall; mineral crust on the wall |

A ring of `FALLING_WATER` falls from the Drain's mouth (r 34–50), fraying 150–480 below the
ceiling. Distant terrain keeps it up to 8-block voxels, and the hot pools at least a voxel deep.

## The Source (`world/gen/source`)

A cavern 300 in radius and 290 high centred at −12,600, opening up into the Boiler's pit. In it
the `CORE`, a glowing ball 70 in radius at −12,625, with a bubble of open air 170 around it;
below −12,780 a `LAVA` lake. Walls: an `OBSIDIAN` skin with lava streaks over `BASALT`. Below
−12,900 everything is solid.

`LAVA` and `CORE` glow: the shader lights them by themselves instead of by the light around
them (`VoxelType.isGlowing`).

## Shelters and abandoned places

`world/gen/places`: the ten shelters people keep up, one a layer from the Edge to the Boiler, and what others left behind. What they are and the history
behind them is in [`shelters.md`](../game/shelters.md). They are the last thing put into a chunk: `ProceduralGenerator.generateInto` makes the bare
ground (`ground`), then `Places.build` puts in what of a place is in that chunk, and `sample` does the same for distant voxels.

**Where.** `Lies` lists a layer's spots from the layer's own shapes, some thousands: along the pit's ledges, on islands, spires, shelves, limbs and boughs,
in caves and cracks, on Oceania's shorelines and sea bed, on the Drain's ledges and the Boiler's floor. Each `Spot` has its `Lie` (what sort it is), which
way is open, and a hash that all chance there comes from. `Shelters.wanted` puts a layer's shelter on the best of them that takes it, 24 to 72 tries at most.
`Rates.share` says how many of the rest have something, none nearer another than 110 blocks or a shelter than 130, and `Rates.choices` what: up to
three guesses, the next used when the ground won't take the one before. Last of all come the old hut's doors and the deep puddles (`Elsewhere.wants`), so many in a layer whatever the rates say, on spots nothing else took;
they are asked for with `Elsewhere.huts` and `puddles`, and `Places.in` and `some` leave them out. All rates are in `Rates`; a layer's spots are worked out once, the first time
anything in it is asked for.

**Out of sight.** Nobody stays where the whole shaft can see them ([why](../game/shelters.md#nobody-builds-in-the-open)). So a kind says in `Kind` what it wants
round it (`Hollow.Want`: how wide, deep and high, and which shapes suit it).

- In a cave that is there already it is built where there is a roof over every corner (`Work.roofed`), and not in the cave's mouth: `Cover.open` counts how many
  of the ways out from a spot run free for 40 blocks, and more than 30% is too many.
- Anywhere else `Hollow.near` looks round the spot for a wall or for thick ground, and cuts one out of it before the builder comes: an alcove under a brow with a
  bank of what fell from it in front, a cavern round a bend from its mouth, a cleft, what waves wear out at a wall's foot, or a sinkhole with a way down over what
  fell in. The place moves in there. The bend, and the gap at one end of the bank, are always on the side where the middle of the shaft doesn't look in
  (`Cover.middle`), and a hollow is only cut where none of the room in it would be in view from there (`Hollow.hides`).
  If there is no rock for any of the shapes that suit it, nothing is built. Only Rain House's hole is open to the sky, or its tank would stay dry. A piece of rock that
  the cut leaves hanging between it and a cave next door is taken away with it (`Canvas.crumble`; `FloatingRockTest` looks for those round the pit).
- What has no want hides some other way: a sleeping hole, the Drain's rooms and the Waiting Bell's chamber are cut into a sheer wall, with a lane to one side behind it (`Cells.behind`), a basket hangs amid
  leaves, the drowned town lies under the sea bed. The shelters look for hidden spots themselves (`Shelters`), and four of them have a want as well.
- When a place stands, `Cover.shown` looks at up to 80 blocks of it from six heights along the shaft's axis, 60 below it to 120 above. If more than two are in view
  it isn't built. Only what is further in than the place's `Mouth` counts, so not the rock and the odd pole that lie in the way in, and where people dug for
  themselves only what they brought. A shelter takes the first of its spots where no more than a sixth of it shows, or else the one where least does
  (`Places.settle`); only Bracket camp is let off, for its ropes.
- `PlacesTest.keepsOutOfSight` holds all of it to that, and `./gradlew places` prints how open each layer's lie.

**What.** A place is built when a chunk or a distant voxel near it is asked for, on a `Canvas`: quarter-block cubes over the bare ground around it, which it
makes for itself, so what comes out is the same whichever chunk asks first. It never sees another place. Then in turn:

1. Its builder (`Kind`, `Shelter`) finds level ground (`Work.level`) and draws it with a `Pen`, which has a frame of its own that can face any way and lean. What
   it is made of comes from `Stuff` (whose work, how old, which layer), its furniture from `Parts`. It says no if the ground won't do. The floor of a cave is
   rough and rises: a wall or a deck across it goes by the ground there (`Pen.ground`), or nobody gets under it.
2. `Damage`: how it ended, from its `Story` (who, how it ended, how old, how much was broken).
3. `Canvas.settle`: what hangs on nothing falls until it lies on something.
4. `Reclaim`: what the layer has done to it since. `Pen.way` keeps growth out of doorways.
5. `Rest`: lays the dead and what lies about on what is under them now, and frees boxes that still stand.
6. `Rest.enter`: walks out of it and in again, cube by cube, the way a player's body moves (`Ways`), but never by leaping into water or swimming up a fall.
   What can't be got into and out of, right out by the mouth of its hollow (`Place.mouth`) and not only through some crack below it, isn't built. In a sleeping
   hole, which one comes to on a rope, somebody has to have room to stand at its mouth and get to the bed from there.
7. `Canvas.flood`: a ruin isn't tight, so where there was standing water there is water again, and in whatever was dug beside it as high as that stands; where rock
   over the water hides how high that is, as high as the sea does. Without that a drowned house would have air to breathe in it.

A `Place` is what differs from the bare ground, chunk by chunk, and in voxels of 2, 4, 8 and 16 blocks as far as its kind shows (`Canvas.far`: by how much of
a voxel it fills, or covers from a side, so that boards stay and a lone pole goes). Up to 300 are kept, those last asked for.

**What isn't blocks** is only listed in the `Place`, each with a hash of its own, for others to look after:

| In a place | Who looks after it |
|---|---|
| `holders` (boxes, shelves), `dead`, `loose` (what lies about) | `play/Ruins` opens them, `item/Leavings` says what is in them, `item/Finds` has what lies about |
| `dead` | `life/Below` draws them (`Bones`) |
| `moving`: the Wind Door's disc, the tide's hammer, bells, the bell pull | `life/Below`: each a formula of the clock, the breath and the tide, solid through `MovingGround` |
| `refuges`: where there is air, where it stays cool, where there is a roof | `Nearby.has(Good.COOL, x, y, z)`: `play/Condition` lets nobody get hot in the Last House. The Waiting Bell needs no help, its air is real |
| `posts`: where whoever lives there has something to do, sleeps, or has their blood relic (`Work.post`) | `play/Keepers` ([below](architecture.md#who-keeps-the-shelters-playkeepers)). `PlacesTest` walks to every one of them from the door |
| `lit`: the lamps of kept places | `Below.lights` puts the nearest among the lamps that light what is round them, after the player's own (`AbyssGame`) |

`Nearby` finds what is round the player on a thread of its own, on ground of its own, so nothing in a frame waits for a place to be built; idle, it looks up
the layers further down. Only what a player opened or took is saved (`PlayMode`'s section `below`), by the thing's own hash.

**Growth** takes ruins like anything else, so a hole in one closes with vines or salt, not boards ([`regrowth.md`](regrowth.md)). In kept shelters nothing
grows: `Powers.keepOff` asks `Nearby.keeps`. Once nobody keeps one any more, `Keepers.falls` puts out its flames and lets the layer's own plants in, more with every day.

**The older people's work** doesn't stay the size of people: `Elders.grown` gives a door, a bench or a stair's tread its size from the layer it is in, from what fits in the Edge to half as much again in the Boiler ([why](../game/keepers.md#what-shows-it)).

**How a place's things look** goes by its `Skin`: what the bed, table, lamp and box in it are made of, from the town's boards to bone and obsidian.

**A new kind of place:** a builder `static boolean name(Work w)`; a row in `Kind` with the room it may take, what it wants round it and whose work it is; its weight per `Lie` in
`Rates.fits` and what may become of it in `Rates.ending`. Then `./gradlew places -Ponly=name` draws every one of them on a sheet
([`checking.md`](checking.md#shelters-and-abandoned-places-places)), and `PlacesTest` checks the rest on several seeds: the same place whatever is built first,
nothing that hangs on nothing, nothing cut off at a chunk's edge, as thick from afar as near by, a way in and out, out of sight. `OnFootTest` sends the game's own player into
the first few of every layer.

- Where the edge of some water can be seen, what holds it ends with whole blocks (`Pen.blocks`): water isn't drawn in a block that also has air in it. A shell of
  small cubes all round it is fine if it is tight (`Pen.seal`), and so is what has only water round it ([`water.md`](water.md#smooth-surfaces-worldmeshgreedymesher)).
- Where water runs out of a gap, `Pen.spill` lets it fall wherever that gap borders on open air. A box of falling water before it isn't enough: a place seldom
  stands square to the blocks, and a corner stays bare.
- Out of deep water nobody gets onto something level with it, only onto what is half a block or more under its surface: a way out of a pool needs a step under
  the water, as the Waiting Bell has.
- What holds something is told to the `Work` (`holder`, or a part that does it), and so is the way in (`door`) and what must stay clear (`way`, `passage`).
- Never ask for the town with a place locked: the town's own chunks may be waiting for it.

## Distant terrain sampling

Each generator's `sample` takes one point per coarse voxel straight from its rules, without
generating full chunks: `IslandProcessor` from its columns, the others from the same
`block` rule at a stride (`GridGenerator`). Details in
[`architecture.md`](architecture.md#distant-terrain-worldlod-renderlodmeshes).

**Everything built near the player has to be in distant terrain too**, or it appears out of nothing as they
come close. `DistantTerrainTest` checks it for every layer and fails when something is missing or much
overgrown; `./gradlew distant` prints what each spot shows (see
[`checking.md`](checking.md#near-against-distant-distant)). Things smaller than a voxel are the ones that
get lost, and there are four ways to keep them:

- **Hanging strands** (vines, roots, moss): `Strands.longest`, the longest of a few of the columns the voxel
  stands for, with the same per-column rule as near chunks.
- **Skins** (moss, bark, salt crusts, grass): at least a voxel deep, `depth < Math.max(3f, stride)`. A thing
  that is grass on top needs a second voxel under it, or it is grass from below as well.
- **Thin things that make a pattern** (the nets): `FINE` voxels, drawn in quarters. A whole voxel for each
  strand turned a web into a lattice of beams.
- **Many small things** (crowns, trunks, bushes): draw a voxel for as many of them, picked by hash, as
  cover what they all do. Growing each to a voxel buries the ground; dropping each leaves it bare.

## Rules

- Generation must stay deterministic and seedable: noise comes only from seeded `FastNoiseLite`
  instances, never from `Math.random` or shared mutable state.
- Each worker thread owns its own generator, `VoxelData` and caches (the streamers keep them in a
  `ThreadLocal`); a generator is never shared between threads. `ColumnGrid` is the one cache they share: its grids
  don't change once published, except for columns added in a concurrent map.
- A processor that has to agree with another on geometry shares its constants (like
  `IslandShape.FLOOR_Y`) instead of copying them.
- When you add or change a layer, update the table above and `Atmosphere`'s moods.
- Whatever you add must show in distant terrain (above). A structure also adds the places it stands to
  `DistantAudit.placed`, one spot per thing built, so the check looks right at it; a new block type fails the
  check until some spot shows it or `UNSEEN` says why none needs to. (The shelters and one of each large kind of abandoned place are there;
  `PlacesTest` measures every one of them against its own blocks.)
- Check a generation change with `./gradlew slice` before and after (see
  [`checking.md`](checking.md#terrain-slices-slice)); the second run draws what changed.
