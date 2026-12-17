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
| `NoiseLayers`: the original generic one (below) | Sky Walls, Mycelium, Oceania, Deep Extremes, until each gets its own |

The aim is a hand-shaped generator for every layer, as the island has: shapes laid out on
purpose (walls, ledges, caves, islands) rather than one noise formula with different numbers.
A layer's generator replaces `NoiseLayers` for it in `ProceduralGenerator`'s constructor.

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

The world descends through eight layers (`Layer`). Each has a `LayerGenConfig`: density
threshold, noise frequency and amplitude, shaft diameter and a block palette. Haze colour,
light and visibility per layer live in `render/Atmosphere`.

| Layer | Y range | Character | Shaft Ø | Noise freq |
|---|---|---|---|---|
| Surface | 512 to 0 | The island: crater ring, outer slopes, coast and sea (see below) | — | — |
| The Edge | 0 to −800 | The pit through the island: cliffs, overhanging grassy ledges that wind down it as walkable staircases, and caves in the wall (see below) | — | — |
| Forest Depths | −800 to −1,500 | The pit goes on, its ledges forested and its walls hung with vines, narrowing into a terraced funnel; lower down, vines and roots hang from the ledges and the first rocks float (see below) | 700 | — |
| Hanging Gardens | −1,500 to −2,500 | A domed hall ~1,100 across full of floating islands (see below) | 700 neck, ~1,120 hall | — |
| Sky Walls | −2,500 to −3,500 | Vast open void, giant walls with ledges | 400 | 0.008 |
| Mycelium | −3,500 to −4,500 | Claustrophobic, giant mushrooms | 120 | 0.025 |
| Oceania | −4,500 to −5,500 | Underground ocean, ruins | 350 | 0.010 |
| Deep Extremes | −5,500 to −7,000 | Obsidian and crystal chaos | 150 | 0.008 |

Layer boundaries have a 192-block transition zone (`Layer.TRANSITION_SIZE`). Inside it,
`GenConfigResolver` interpolates the two layers' configs, so density and shaft width blend
instead of stepping. Atmosphere blends the same way.

Above y = −2,500 (the bottom of Hanging Gardens) none of this applies: the island and the
gardens own every block there. Their shaft diameters only shape the transition into Sky Walls
below, which `NoiseLayers` still blends.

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
- Trees: one candidate per 7-block cell, wood trunk and a ragged leaf crown.
- Columns are computed once per chunk on a 34 × 34 grid (slopes from the neighbours).
  Chunks wholly above −1,500 skip the density pass; a chunk across −1,500 runs both.
- Distant terrain uses the same column rules (`IslandProcessor.fillColumns`, `typeAt` with a
  stride), with trees drawn as leaf-coloured ground. At stride 1 it matches the near chunks
  block for block apart from trees (`IslandTest`).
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
| Foot | −2,230 to −2,500 | The floor funnels in to the radius Sky Walls has at the boundary (`GardensShape.footRadius`, 275 now). It faces up, so it is grass over dirt |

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

## The generic generator (`NoiseLayers`)

The lower layers still use the original generator: one density formula for all of them, with
each layer's numbers from its `LayerGenConfig`, blended over a 192-block zone at each boundary
between two of them. Steps for one chunk:

1. **Column cache** (`ColumnNoiseCache`, 1,024 XZ entries): distance to the shaft, boundary
   noise and block-type jitter, computed once per column.
2. **Density cache** (`DensityLerpCache`): terrain and cave noise sampled on a 9 × 9 × 9 grid
   (every 4 blocks) and interpolated, so noise is evaluated 729 times instead of 32,768.
3. **Fill**: per voxel, density from `DensityFunction` and block type from `VoxelTypeResolver`,
   using the config of that Y. The shaft is part of the density function, not a separate carve.
4. **Layer feature processor** (`LayerFeatureProcessor`), chosen by the layer at the chunk's centre:

   | Processor | Adds |
   |---|---|
   | `SkyWallsFeatureProcessor` | Ledges and cave pockets cut into the perimeter walls |
   | `MyceliumFeatureProcessor` | Giant mushroom stems with wide caps |
   | `OceaniaFeatureProcessor` | Eroded stone and coral ruin footprints on the ocean floor |
   | `DeepExtremesFeatureProcessor` | Crystal on cave surfaces, obsidian on thin pillars |

The gardens' generator then overwrites the rows above y = −2,500 of a chunk across that height.
The result goes into a reusable `VoxelData` buffer (float density plus one block byte per
voxel); the blocks are then copied into a `Chunk`.

## Distant terrain sampling

Each generator's `sample` takes one point per coarse voxel straight from its rules, without
generating full chunks: `IslandProcessor` from its columns, `NoiseLayers` through `LodSampler`. Small caves are left out and a solid bias
closes pockets smaller than a voxel. Open space meant to be seen from afar needs a density
clearly below −0.5. Details in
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
