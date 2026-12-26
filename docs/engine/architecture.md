# Engine architecture

Read this before changing engine code. World generation is in
[`world_generation.md`](world_generation.md); measurements and the history of the 2026-12
engine rebuild are in [`performance.md`](performance.md).

## Frame

`core/AbyssGame` runs one frame as:

1. **Input**: mouse look, toggles (F11 for full screen, in `Window`; F3, F4, F, N, L, C, G, B, P, V, [ ], PgUp/PgDn, Home, 1–9), M (put a model
   down). `console/Console` is the first input processor: Enter or / opens it, and while it is open
   (and on the frame it closes) the game ignores the keyboard. Its commands (`console/Commands`,
   filled by `core/GameCommands`, which also give the suggestions listed while typing) act on the player and settings; `/tp <layer>` goes to a fixed
   arrival spot per layer (`GameCommands.ARRIVALS`).
2. **Tick** at a fixed 60 Hz (`Air.tick`, the world's clock, then `Player.tick`, then `Body.tick`
   for each model put down, then `Play.tick`: things that fall, the town's people who are off their day, repairs); the camera and the models interpolate between ticks, and the world
   is drawn at the same in-between time (`Air.frame`). Models turn to face the player.
3. **Hands** (`core/PlayMode`, `play/`): what is looked at, and what the keys and buttons do with it. With H they are for
   blocks instead: raycast for the targeted block, then mine (LMB) or place (RMB). Water let loose by an edit
   flows a step every 0.2 s (`world/water/WaterFlow`) and sleeps once it settles.
   What is heard is worked out from the same moment (`sound/Soundscape`, see [`sound.md`](sound.md)).
   What is due grows back (`world/edit/Regrowth`, see [`regrowth.md`](regrowth.md)), what a
   power threw into the air moves on (`world/power/Powers`), and the world is saved every minute.
   If anything breaks on the main thread, `Start` saves the world once more before the game ends, and `engine/Failures` writes a report to `crashes` in the game's folder: what broke, where the player was, and what became of
   the world. That save is written beside the last one and read again before it takes its place, and the last one stays as `NAME.abyss.before-crash`. A world that had been open for less than a minute is left as it
   was, since the fault may be in it. Jobs that fail on other threads are reported too (3 a run), and the game goes on. A crash of the graphics driver or of Java itself isn't caught: Java leaves an `hs_err_pid` file
   where the game was started, and the last save is at most about a minute old.
4. **Stream**: `ChunkStreamer.update(playerPos)`, then `LodStreamer.update(playerPos)`.
5. **Upload**: `WorldRenderer.uploadPending()`: near chunks capped at 2 ms, distant ones at 1.5 ms.
6. **Render**: `Atmosphere` picks haze, light and veil colours for the camera depth (and the underwater
   mood when the camera is in sea). `WorldRenderer.renderShadows` writes down what moves and is in view or casts shadows (`Movers`),
   sends it to the card and draws the shadow map
   (`ShadowMap`). Into `SceneTarget` (reversed-Z, float colour): `SkyRenderer` fills the
   background (what the air shows past the end of drawn terrain), `WorldRenderer.render` draws
   opaque near terrain, fine blocks' cubes, models, Oceania's rafts (`RaftRenderer`),
   distant terrain and flying debris (`DebrisRenderer`), then the small plants
   (`PlantRenderer`), then the sea surface (`OceanRenderer` for the island's, `OceaniaRenderer` for
   Oceania's moving one), then, if any water is in view, copies the scene's colour and depth
   for it to see through, then transparent blocks, then the
   pit's waterfall ribbons and their spray (`WaterfallRenderer`, `SprayRenderer`), then steam and
   mist (`SteamRenderer`).
   `SceneTarget` takes the mean of each pixel's samples, and
   `PostProcess` turns the result into the picture in the window (bloom, tone curve, grade).
7. **F3 overlay, HUD and console log**, the console bottom left and the frame-time graph bottom right.

Each step is a `FrameProfiler` scope shown in the overlay as average and worst over the
last second. The GPU time from the shadow pass to the end of post-processing is timed too (`GpuTimer`).
Finer than that is `engine/profile/Part`: each part of the frame says when it `begins()`, which costs next to nothing, and only the benchmark
listens (`FrameLog`, [`checking.md`](checking.md#frame-times-the-flythrough)). A new part of the frame that takes time gets a name there.

## Packages

```
com.example.abyss
├── Main                     window setup; --flythrough runs the benchmark, --pose=x,y,z,yaw,pitch sets the start,
│                            --capture=DIR renders views headless (see ViewCapture), --home=DIR is where worlds and settings are
├── WorldConstants           chunk size, render distance defaults, worker count
├── core/
│   ├── Start                what is run when it is played: the shelf of worlds, the game of the one chosen, the shelf again
│   ├── Worlds               the worlds there are: a save each, and a few lines beside it that say what it is
│   ├── Window               whether the game fills the screen (F11, or the settings)
│   ├── AbyssGame            one world being played: owns everything below and runs the frame
│   ├── FlythroughBenchmark  plays through scenes and prints how long their frames take and what they go on
│   ├── BenchmarkScenes      the scenes: the descent, the town, on foot, flying, layers, a base, powers, a book
│   ├── GameCommands         the console's commands and /tp's arrival spot per layer
│   ├── PlayMode             playing with hands: keys to play/, what is drawn of it, what is saved
│   ├── WorldSaver           loads the world being played and keeps it saved, once more when the game crashes
│   ├── Tour                 goes everywhere once and fails if anything breaks (`tour`)
│   ├── ViewCapture          renders fixed views to PNG once loaded, compares with a baseline
│   ├── PlaceViews           where to look at shelters and abandoned places from, for ViewCapture
│   └── TownScenes           scenes with people in them for ViewCapture, played out before the picture
├── engine/
│   ├── Failures             reports of crashes and of jobs that failed, in the game's folder
│   ├── jobs/JobSystem       one worker pool, one priority queue, cancellable jobs
│   ├── ReadAhead            reads the game's classes from the disk before a frame needs them
│   ├── FirstTurn            puts the thread that draws first in line on a full computer
│   └── profile/             FrameProfiler (CPU scopes, frame history), GpuTimer; for the benchmark Part (the parts of a
│                            frame), FrameLog, GpuParts and ThreadClock (processor time, not time gone by)
├── lib/                     LongTable (a hash table from longs to a few longs each, without an object for anything), CodePrint (a print of
│                            the code some classes run, to notice that it was changed)
├── world/
│   ├── World                chunk map (LongMap) + block get/set + edit listener
│   ├── MovingGround         ground that moves as a formula of time, for bodies to stand on and ride, and for things to lie on
│   │                        (each piece has a name, and a place on it stays the same: `name`, `spot`, `place`)
│   ├── air/                 Day (the hour, the sun and the moon), Air (the world's clock for water, waves, plants and the breath), Breath
│   │                        (the eruption cycle), Wind (the air's movement anywhere), Eruption
│   │                        (the blast's push); see air.md
│   ├── water/               OceaniaSea (Oceania's waves, funnel, tide and currents as formulas),
│   │                        Rafts (where the logs float and how they ride the swell),
│   │                        RaftGround (the logs as ground, the shape drawn),
│   │                        WaterFlow (water let loose by edits); see water.md
│   ├── edit/                WorldEdits (every changed block), SaveFile, Regrowth and Habit (the world
│   │                        growing back, per layer), GrowthShapes (thin growth's cubes),
│   │                        DistantEdits (edits in distant terrain); see regrowth.md
│   ├── power/               Powers (five ways to break or grow the world), Debris (what flies),
│   │                        FarBlocks (what rubble falls through out of sight), Hardness, Slice (a thin cut through anything) and
│   │                        Fell (what a cut freed, falling in one piece); see regrowth.md
│   ├── chunk/               Chunk (byte blocks, uniform fast path), ChunkPos (packed long),
│   │                        ChunkConnectivity (15-bit face-pair mask for cave culling)
│   ├── stream/ChunkStreamer the per-chunk state machine: generate → load → mesh → unload
│   ├── lod/                 LodLayout (nested rings), LodStreamer (coarse chunk jobs), LodStats
│   ├── mesh/                GreedyMesher, Openness (how closed in a spot is), ChunkMeshData
│   │                        (8-byte vertices, plant list), SectionedMeshData (octants), Plants (where
│   │                        small plants grow)
│   ├── gen/                 world generation (see world_generation.md): ProceduralGenerator
│   │                        hands each layer to its LayerGenerator; island/ (the island and its
│   │                        waterfalls), gardens/, and one package per lower layer on
│   │                        GridGenerator; places/ (shelters and abandoned places, put in last);
│   │                        PerSeed and Kept (what is worked out once for a seed: held in memory, kept in files);
│   │                        FineShapes (shapes finer than blocks); ShaftLight (where light falls)
│   └── voxel/               VoxelType (materials, id = ordinal), VoxelData (generation buffer),
│                            FineBlocks (a chunk's quarter-block cubes), FineGrid (where generators
│                            write them)
├── model/                   FineModel (a shape of quarter-block cubes outside the world), ModelMesher,
│                            Models (the models there are)
├── render/
│   ├── WorldRenderer        GPU meshes, cave-visibility walk, draw passes
│   ├── MeshPool             the meshes of many chunks in a few big buffers, drawn with a call each
│   ├── Movers               all that moves, figures and models, drawn with one call a pass
│   ├── LodMeshes            distant-terrain GPU meshes, coverage and drawing
│   ├── SceneTarget          offscreen target: float colour, float depth buffer (reversed-Z), 4 samples a pixel for smooth edges
│   ├── PostProcess          bloom, tone curve and grade, into the window
│   ├── GlassRock            rock turned to glass by a Rock-sight Lantern: what is behind it, and its own faint face; see below
│   ├── SmallCubes           plain small cubes over the finished scene: DarkBall (the edge of a Dark Lantern's dark), the Early Map's
│   ├── ShadowMap            cascaded shadow map of the key light
│   ├── IslandShadeTexture   the shade of the Hanging Gardens' floating islands, near and far
│   ├── PlantRenderer        grass tufts, flowers and moss: instanced models of sixteenth-block cubes
│   ├── LifeRenderer         people and animals: jointed figures of tiny cubes, drawn instanced
│   ├── SwarmRenderer        Risers and Sweeps: thousands of them, each placed by a formula of the time, drawn instanced
│   ├── ModelRenderer        models placed in the world, turned about their feet
│   ├── Camera               camera-relative matrices, frustum, reversed infinite projection
│   ├── Heavens              what the sky gives at an hour: sun, moon, colours
│   ├── LampTextures         the lamps' light on the graphics card, and its GLSL
│   ├── LampShadows          what people and animals shade from lamps and lanterns
│   ├── Atmosphere           per-layer haze colour, visibility, light level; sun, sky, shaft light and veil
│   ├── SkyRenderer          sky gradient, sun disk; in the abyss, the air at the end of drawn terrain
│   ├── OceanRenderer        the sea surface: waves, reflection, depth colour, foam
│   ├── WaterfallRenderer    the pit's waterfalls as curved ribbons with streaks
│   ├── SprayRenderer        spray and mist off the waterfalls: instanced tiny cubes on the world's clock
│   ├── OceaniaRenderer      Oceania's moving sea: waves, funnel and tide in a ring grid round the camera
│   ├── SteamRenderer        steam off the Boiler's vents, the eruption, the geyser, sea mist: tiny cubes
│   ├── RaftRenderer         Oceania's floating logs as models riding the waves, built from shared pieces
│   └── GlShader, WorldShaders (terrain GLSL; light and air shared with plants), WorldUniforms
├── item/                    Kind (every kind of thing), Item, Bag, Belongings (what a player has and is), Numbers (prices,
│                            strength, how much the town puts up with), Finds (where artifacts lie), Leavings (what people left
│                            in boxes and bags below), Lying and Loose (what
│                            was dropped), Device (what was set up in the world), Injuries, Remains (a body left behind),
│                            Stuff and Pouch (building material), Journal (the knowledge book), Ledger (what the town's holds from the start), Hint, Creature and Haven (what it says
│                            of layers and what lives there), BalanceData (the numbers written out for the simulator in
│                            balance/, docs/game/balance.md); see below
├── play/                    Play (what a player does with things), Condition (hurt, hot, out of air, dead, made again), Chill (cold and wet), Mender (Mending Hands), WakeView
│                            (the map to choose where), Town (a player and the town), Ruins (a player and what was left below), Shop, Fill (what is in
│                            chests and on tables), Building and BuildingView (the pouch in the hands), Homes (closed rooms, where one
│                            rests and wakes), Doorways (through the doors that lead somewhere else), Rocksight and EarlyMap (what two artifacts show of a place), Witness (what they see happen), Pages, Reading, BookPainter, HavenSketch and BookView (the open book), Notices, HallView and GlowTable (the notices, the ledger and the lights in the delvers' house), Fate (who is there now, who is dead
│                            for good, what dying takes), Opening and OpeningView (the first minutes), FitterWords (all that is said in them), Drop (of blood), NamesView (the Wall of Names), Shelf, ShelfView and ShelfPainter (the books one chooses a world from), WorldBook and WorldBookView (the same book in the world, behind Esc), Lettering (the letters on the screen), OpenBook and SettingsPages (open pages, and what is clicked in the settings, for both), WellView (the green in a closed room), Aim, Spread (what is open, in slots), Hang (where it hangs), PlayView (shows it); see below
├── settings/                Settings (how loud, how it looks, kept in settings.properties) and Keys (which key does what); see below
├── art/                     what artifacts do in the world, whoever holds them: Art (all that goes on just now), Field (the world as they find it),
│                            User and Being (who holds one, and who stands in its way), and a class for each thing that goes on; see below
├── build/                   what players build: Work (one beam, fill, door...), Works (all of them, in the world's blocks), Shapes
│                            (beams, fills, doors), Furnish (ladders, lifts, chests, lamps), Overgrowth, Closed (is a room shut in),
│                            Cubes, Plane; see below
├── light/                   Lights: every light that isn't the sky's, for drawing and for asking (light.md)
├── life/                    who lives on the island and what they move (Life runs it), and how they answer to what is done
│                            to them (Folk); Below (what moves in the shelters, and those who died below); see below
├── mob/                     what lives below the town, down to the Boiler: Pit runs it (creatures.md)
├── sound/                   Sound (the list of all of them), Soundscape (what the game talks to), Mixer (which are heard and how loud),
│                            SpeakerOut (OpenAL), Ambience, PlayerSounds, TownSounds, CrashSounds; see sound.md
├── entity/                  Body (AABB physics, gravity), Player, Gifts (what artifacts let a body do), Wings (how a glide flies), Swimming (water's
│                            surface over a body), Riding (standing on moving ground), PlayerInput, DoubleTap, BlockRaycast
├── console/                 Console (in-game chat line and log), Commands (registry, suggestions)
└── debug/                   DebugOverlay (F3), EngineBenchmark (./gradlew bench)
```

## Data

- **Block**: one byte, the `VoxelType` ordinal. Append new materials at the end of the enum,
  since the order is the storage format. `VoxelType.isOpaque/isSolid/isVisible(id)` are
  table lookups for hot loops.
- **Chunk**: 32³ blocks indexed `y << 10 | z << 5 | x`. If every block is the same, there is
  no array (`isUniform()`), which covers most sky, shaft and deep-rock chunks. `version()`
  increases on every edit.
- **Chunk position**: `ChunkPos.pack(cx, cy, cz)` → `long`, 21 signed bits per axis.
- **Fine blocks**: a block of type `FINE` is built of 4 × 4 × 4 cubes a quarter block wide, each
  with a material of its own (air for none): thin strands, round trunks and roots, mushroom caps.
  The chunk keeps their cubes beside its block array (`FineBlocks`: sorted block indices and 64
  bytes each, immutable, replaced on an edit), so the block array stays one byte a block and a
  chunk without them costs nothing more. `Chunk.cubeAt` and `World.getCube` read a cube (a whole
  block's cubes are itself). Mining one removes the whole block. Generators write them through
  `FineGrid` (see [`world_generation.md`](world_generation.md#fine-shapes)); a fine block whose
  cubes all came out the same is stored as that block. In distant terrain only the Throat's
  nets and the Hollow's fungus are fine: their cubes are a quarter of a voxel, meshed per octant after the chunk's other quads
  (`GreedyMesher.meshDistantCubes`, `SectionedMeshData.fineStart`).
- **Mesh vertex**: 8 bytes. `x, y, z, face` then `material, ao, dark, 0`, all unsigned bytes. Colour
  comes from the material table uniform in the shader, and the face's pattern from its world
  position (see Surfaces below). All chunks share one index buffer (6 indices per quad).
- **Plants**: one int each in the chunk's mesh, listing the block it stands on, its kind, how
  closed in the spot is and a random seed (`world/mesh/Plants`).

## Streaming (`ChunkStreamer`)

- **Render range**: an ellipsoid of `radiusH` chunks across and `radiusV` vertically.
- **Load range**: the render range grown by one chunk, so every rendered chunk has all 26
  neighbours. **Unload**: two chunks past the load range (hysteresis).
- When the player enters a new chunk, the chunks that came into range at its edge are added to the wanted list and those that left are
  taken out. Which these are is the same for every step the same way, so it is worked out once for each of them (`Step`); only a leap or
  another render distance looks through everything (`lookThroughAll`). The list is sorted by distance again when the order may be another.
  Each frame tops up generation jobs from the front of that list, keeping at most
  `8 × workers` in flight, so the queue never fills with stale far-away work. The far loader keeps its lists the same way, one per level, as
  long as that level's place and hole stay the same (`LodStreamer.Range`, `LodLayout.version`).
- **Moving fast** (from about 30 blocks/s): chunks are ordered by their distance from the way ahead, up to a second of
  travel or the edge of the range, instead of from the player, so a corridor along it loads first and what is behind
  last (`priorityOf`, `aim`). Each time the list is sorted, jobs no worker has started are taken back, so chunks that
  mattered a moment ago don't hold up the way. Distant terrain stands in for what is passed before it loads.
- **The path** (from 40 blocks/s): the chunks a player will pass through in the next second, with 4 blocks to each side,
  go before every other job, and may lie past the load range (`layPath`, `submitPath`). It follows the player's `Course`:
  where they steer, which the velocity only reaches about a tenth of a second later, and how fast that is turning. In a
  turn it is 0.4 seconds long and widens to 20 blocks a side, as the expected way is some blocks off. The brake looks along
  the same course. Chunks that leave the path stay loaded for a second, and at most four per worker are on order at a time.
  They are urgent jobs (`JobSystem.submitUrgent`): helper threads, half as many as the workers, do only those and sleep
  otherwise, so a turn doesn't wait for scenery being built. They are one or a few per 32
  blocks at any speed, so a player outruns the scenery long before the ground. `Body.move` makes fast moves in parts of at
  most 3 blocks, so a slanting flight stays on that path.
- Scenery is ordered by use while moving fast, near chunks and distant terrain alike: its distance from the way ahead,
  plus the square of how many such chunks are passed in a second. The big shapes that stay in sight come before detail that
  would be behind a moment later (`LodStreamer.priorityOf`).
- A loaded chunk becomes a **mesh candidate** when it or a neighbour arrives, when it
  enters render range, or when an edit comes within 25 blocks of it (the reach of openness,
  below). Candidates with all 26
  neighbours loaded are meshed nearest-first, at most `5 × workers` at a time. Mesh jobs
  outrank generation jobs at the same distance.
- **Workers** are a quarter of the processor's threads, 2 to 4 (`WorldConstants.WORKER_THREADS`), and streams' shared
  pool gets as many (`Main`; `build.gradle` for the checks without a window), so loading never takes over the machine.
  The queues are topped up once a frame, so the limits here must be long enough that no worker runs dry in between.
- **Who goes first** matters when every processor is busy. On Windows the thread that draws does (`engine/FirstTurn`): it sleeps until the screen has
  shown a picture, and used to wait up to 30 ms more for a turn. The other threads take turns with the computer's other programs. Workers and
  the threads for single tasks (the town, its people, sounds) ask for less than normal priority, but `build.gradle` starts the game with that turned into
  normal: Java stops all threads for a moment now and then, waits for every one of them, and on a full computer one that gets no turn held up all of the
  game for up to 5 s. The checks and tools keep the low priorities and so give way to the game.
- **What a start works out is kept in files** (`world/gen/Kept`), since a seed's water, sites, plan and town and its people's ways come out the same every time: `home/kept/SEED-NAME.kept`,
  25 to 40 MB a seed, for the five seeds used last. The checks keep theirs in `build/kept`, the tests keep none. They are only a cache, and can be deleted at any time.
  - **Another version of the code notices by itself.** Each file begins with a print (`lib/CodePrint`) of the compiled classes that work it out, and of every class those name, and so on: a new number in
    `Buildings` changes the town's. What is only planned by numbers in classes is seen; a resource read from a file would not be, so whoever reads one there has to add it.
  - A file that is damaged, cut short, of another seed or of another version is as good as none: it is worked out anew and written again, beside the old one and then swapped in, on a thread of its own.
  - Whatever hangs on `Town`, `TownPlan`, `IslandSites` or `Hydrology` is `Serializable` with all in it, or `transient` and only used while it is made. One that isn't can't be kept: the game says so
    ("couldn't be written") and starts as slowly as without, and `KeptTownTest` fails.
- Jobs run on workers and post results to concurrent queues; the main thread drains them.
  A result whose job no longer matches the chunk's entry (it was unloaded or re-requested)
  is dropped.

## Rendering (`WorldRenderer`)

- **Meshes** (`MeshPool`): a chunk's are its opaque quads (and cloud's) first, then transparent quads, then the cubes of its fine
  blocks. They lie in a few buffers of 64 MB, shared out in stretches of 256 vertices. What the shader needs to know of a mesh, its corner in the
  world and its scale, is in a table with an entry for each stretch, looked up by the vertex's number (`gl_VertexID >> 8`, `placeOf`), so a pass
  draws everything it needs of a buffer with one `glMultiDrawElementsBaseVertex`. A call for each chunk, with what it had to be told,
  was most of the main thread's work: about 4,000 calls a frame in the town, now about 30. The opaque pass does so in steps, the 32 nearest chunks first,
  then the next 64 and so on, and distant terrain level by level: a buffer has near and far chunks in it, and what is near must be there first to hide the
  rest from the card. Only chunks fading in or out are drawn one by one.
  A new mesh is copied into its place by the card in turn with the drawing, so nothing waits for it. Every shader with `MeshPool.GLSL`
  in it is told once where the table is (`MeshPool.link`).
- **What moves** (`Movers`): the meshes of figures and models lie in one buffer too. Each frame `LifeRenderer`, `ModelRenderer` and
  `RaftRenderer` write down who there is, with the matrices of their joints, and who of them is drawn in which pass (each cascade of the
  shadow map, the picture). That is sent once, and each pass draws its stretch with one `glMultiDrawElementsIndirect`.
- **Fine blocks**: a `FINE` block has no faces of its own and hides nothing behind it, so its
  neighbours keep theirs. The mesher meshes its cubes at four times the resolution: a face where a
  cube meets air or a see-through cube, with ambient occlusion from the cubes around it (across
  into the neighbouring blocks) and the block's darkness. Faces are gathered over the whole chunk
  and merged, so a trunk's side runs on across blocks. Positions count quarter blocks (0..128, so
  the vertex format is the same), and the renderer draws them after the chunk's opaque quads with
  `u_scale` 0.25; they cast shadows. They are drawn opaque, so water and cloud in a fine block are
  left out, but water runs on through a fine block that stands in it ([`water.md`](water.md#smooth-surfaces-worldmeshgreedymesher)).
  Patterns are the world's, so a cube shows 4 × 4 texels.
- **Models** (`ModelRenderer`, `model/`): a `FineModel` is a grid of quarter-block cubes outside
  the world, meshed once like fine blocks (merged across the whole model, with its own ambient
  occlusion) and drawn per instance with the terrain's shader. An instance (`ModelRenderer.Instance`)
  puts its pivot, a point in the model's cubes (its foot unless set), at a world position, tilts it
  about its own side axis and turns it about +y there (a matrix in `Movers`), and draws each cube
  `scale` blocks across (a quarter block unless set). Its patterns are worked out in its
  own frame so they move with it, and its light and shadows are the world's where it stands
  (`u_model`, `u_camera`). Models cast shadows and are drawn within 320 blocks.
  `FineModel.builderInCubes` builds a model cube by cube (`box`), for one drawn at another size. M puts a mushroom walker (`Models.mushroomWalker`) down in front of
  you with a `Body` as wide as its narrower side and as tall as it, so it falls and lands like the
  player (dig out the ground under it and it drops); otherwise it only turns to face the player.
- **Surfaces** (`WorldShaders`): each block face is 16 texels across with a pattern for its
  material (`WorldShaders.patternOf`): speckled grass whose sides show dirt under a ragged fringe,
  blotchy rock with crevices, cobbles in rubble, thin layers in sandstone, windstone and shale,
  grain running up wood and bark, clumps with dark gaps in leaves, moss and vines. Patterns are
  worked out in the fragment shader from the world position (a hash and value noise per texel, with
  faces at different depths offset), so merged quads and distant terrain need nothing extra. The
  texel's position has to be whole numbers and the face's normal `flat`: the hash gives an unrelated
  value for a number a hair off, which once striped every texel with other colours that crawled as
  the view turned. Each
  texel has a height, and the slope to its neighbours tilts the normal the light sees, so texels
  read as small bumps. Each pixel shows one texel, unfiltered, so the shader follows how many
  texels a pixel spans along its longer side (as a mipmap would; ground seen at a low angle
  stretches a pixel's footprint far along one axis). The noise that changes from texel to texel
  (`texelNoise`, single-texel speckles) is a smooth noise that changes over about three texels
  plus a speckle of mean zero on top; the speckle fades out by 1.5 texels a pixel and leaves the
  same smooth noise, as a mipmap's coarser level is a blur of the finer one (fading to an
  unrelated pattern changed every texel's colour whenever the angle to a face changed, so a tilting
  log seemed to boil). Speckles fade together rather than popping out one by one. What pattern is
  left fades out from 3 texels a pixel and is gone at 24. So turning the view doesn't make the
  ground flicker.
- **Distant grain** (`distantGrain`): where the texels fade out, light and dark cells of whole blocks take
  over, fixed to the world and always a pixel or two across: clumps and dark gaps for leaves and vines,
  streaks up the trunk for wood, less for grass and rock. Without it distant forests were flat
  green boxes. A cell's size goes by distance alone, one size fading into the next, so turning the view
  changes nothing; it fades out at grazing angles. Leaves also vary in hue over patches of about 7 blocks, near
  and far.
- **Water** (see [`water.md`](water.md)): `WATER` and `FALLING_WATER` are transparent quads.
  No face is drawn between two kinds of water (`VoxelType.isWater`). The fragment shader ripples
  still water and runs streaks down falling water on `WorldRenderer`'s clock (`tick`; held
  still for captures).
- **Visibility**: a breadth-first walk from the camera chunk. It only crosses chunk faces
  that `ChunkConnectivity` says are connected through open space, only moves away from the
  camera, and only enters chunks in the frustum. The result is ordered near to far. The
  opaque pass draws in that order (good for early-Z), the transparent pass in reverse, and distant water the furthest first too. Press
  C to compare against plain frustum culling.
- **Kept from frame to frame**: most frames nothing has come, gone or changed, so what takes many lookups is worked out once and
  forgotten when something happens that it depends on, not after a while. Which chunks are open to which sides, until a chunk comes,
  goes or is edited (`World.comings`, `VisibilityWalk.connectivity`); which octants of a distant chunk are drawn and which of its sides, and
  a near chunk's, meet coarser terrain, until a mesh comes or goes that has a say in it (`LodMeshes.changed`, which knows which ones do)
  or the player's chunk is another. Whoever adds something these depend on has to say so there, or it is seen too late.
- **In view** (`Camera.sees`): a box is tested against each side of the view by its corner furthest in, not by all eight. What the
  sea, steam, falls and spray cover is tested too, each by itself (`OceanRenderer.inView`, `SteamRenderer.inView`,
  `WaterfallRenderer.gather`, `SprayRenderer.gather`), and what isn't in view isn't sent to the card.
- **Camera-relative rendering**: the view matrix has no translation; each chunk is drawn at
  `origin − cameraPosition`. That keeps vertex math exact 7,000 blocks down.
- **Light**: near the surface, terrain gets sun (N·L, at 1.3 × the sun's colour, so sunlit faces
  go past white and the tone curve rolls them off), sky and ground ambient and its ambient
  occlusion. The sun fades out with the block's own height, from y = 40 to y = −650
  (`WorldShaders`). Below that, light comes from the **force field**, which carries it down the
  central shaft: terrain within the shaft's radius at its height (a 64-entry table,
  `ShaftLight.radii()`: the pit's wall through the island, then each layer's shaft) is lit
  as brightly at any depth: a strong warm key light from high above, slanted like the surface's
  sun, and a weaker cool fill from the shaft's open air, so ledge tops and walls facing the
  light are bright and the rest falls into blue-grey shade. It fades out within 40 blocks plus a
  fifth of the radius past the shaft's edge, so caves away from the shaft are dark (a fifth of
  the per-face shading). The layer's light level scales it all. A smooth noise in world space
  varies brightness and warmth over large areas.
- **Under the Cloud Floor's deck** (above −7,200, off the axis by 150–200) light comes down
  through the cloud instead (`deckLight`): overcast from above, bright on tops and dark on
  undersides; a warm light from one side (`BREAK_DIR`) where it breaks through the deck, in
  patches 300 or so across (noise in x and z), standing in for the shadows nothing casts, so
  some blocks stand in light and others in shade; and less of it the deeper a point lies, down
  to a tenth at −6,950, so gorges and the ripped stone fall dark. Seen from under the deck, mist lies low among the
  blocks and in the gorges (below about −6,300 between the camera and the point, `MIST_COLOR`
  at 1,100 blocks), over the layer's haze, which under the deck is paler than the rock so
  further rock stands out paler behind nearer ones (`Atmosphere.UNDER_CLOUD`).
- **Cloud** (`CLOUD`) has a look of its own: white, no texture, grain or bump, lit softly
  through itself rather than by the light at the face: tops warm white, undersides a cool grey
  (by the face's normal), the faces' occlusion shading the hollows between puffs, and the
  surface light only brightening it (0.78 + 0.32 × its brightness). Its blocks count
  as see-through for meshing (rock against it keeps its faces) but its quads are drawn opaque,
  with the terrain's, and cast no shadows. Blended without depth, distant and fading cloud
  painted over nearer cloud, in an order that changed as chunks came and went, and the layer
  flickered whenever the camera moved.
- **Shadows** (`ShadowMap`): the key light casts shadows: the sun with the camera above
  y ≈ −305, the light breaking through the deck with the camera under the Cloud Floor's deck,
  and the shaft's key light everywhere else. Terrain lit by another light gets none. Four
  cascades round the camera cover spheres of 24, 96, 384 and 1,536 blocks, 2,048 texels across
  each (2 cm to 1.5 m a texel), snapped to whole texels in world space so edges hold still. The
  sun's all look the same 2,536 blocks along its direction for things casting shadows
  (`SUN_REACH`): when the near ones looked less far, a mountain's shadow stopped at their edge and
  a circle of sunlight followed the camera.
  The shaft's and the deck's light don't shine from far away, and slanted shadows from the pit's
  walls darkened every ledge the force field is meant to light, so theirs fall from nearly
  straight above, only from what is up to 120 blocks over the camera (overhangs, floating islands, roots), and only in
  the two near cascades (out to 96 blocks); the outer cascades' texels are bigger than a block, and there a wall would
  shade the one-block ledge beside it. Both look equally far up, as the sun's do: the nearer one once looked 48 blocks up and
  left a disc of light round whoever stood under an island.
  Near chunks cast into every cascade in use, distant terrain (octants not covered by finer
  terrain) into all of the sun's; transparent blocks and plants cast none.
  **What stands still is drawn once**: a cascade's terrain is kept in a map of its own (64 MB more on the card) and only drawn again when it is time to follow the sun
  ([`light.md`](light.md#what-the-sky-gives-heavens): one cascade in a frame at most),
  when the camera has gone further than its square has room for (7% of its radius; the new one is placed ahead of the way they go) or when
  terrain that casts into it changes (`ShadowMap.touch`, called for each mesh that comes, goes or changes and each distant octant that
  is drawn or no longer drawn). A change in the two outer cascades waits up to 0.03 and 0.06 seconds for more of them (`WAIT`); not in pictures.
  Each frame's map is the kept one with what moves drawn over it. Of its 16 × 16 squares only those that something was drawn into last frame are
  copied afresh, so whoever draws into it has to say where first (`ShadowMap.over`).
  The shader takes the first cascade that
  holds a point, pushes it off its face by a texel and a half, and averages four filtered taps
  for a soft edge; the last cascade fades out towards its edge. The pass runs before the scene
  target is bound, with OpenGL's default depth range. K turns shadows off.
- **The floating islands' shade** (`world/gen/gardens/IslandShade`, `IslandShadeTexture`, `islesLight` in `WorldShaders`): past
  96 blocks, and from islands further overhead than 120, the shadow map has nothing, and an island under three others was as bright as
  the top one. Their shapes are known from the seed alone, so how much light they leave is worked out once, in the background: a grid
  of 160 × 160 × 188 cells of 8 blocks round the axis from −1,056 to −2,560 (4.8 MB), read with one lookup a pixel wherever the
  shaft's light falls. It is the same for near and distant terrain and doesn't wait for either to load. Right under an island 8% of the key light is
  left; further down more gets in round it, half of it at four times the island's radius, and the edge of the shade gets softer. The shaft's cool
  fill is not touched. The lesser of this and the shadow map counts. It knows the islands as they were made: one that a
  player digs away or builds keeps, or lacks, its far shade.
- **Openness**: the sun's and the shaft's light are also scaled by how much open space each
  corner of a near face can see, so light gets into caves logically: a cave mouth facing the
  shaft is lit, the light fades as the cave goes in, and a closed pocket is nearly black (3%)
  even in the middle of the shaft. The mesher works it out (`Openness`): from each open block in
  front of a face it casts 26 rays (6 axes, 12 edge and 8 corner diagonals) up to 24 blocks
  through the chunk and its neighbours, and counts the share that escape without hitting an
  opaque block. Out in the open about half escape (the ground or wall behind takes the rest);
  light is full from a quarter up and falls to none at zero (smoothstep). Each corner averages
  the same four blocks as ambient occlusion, stored as one of 8 levels of darkness in the
  vertex, so it merges like AO. Rays stop once a quarter have escaped. Chunks no light can reach
  (`ShaftLight.reaches`: below the sun and away from the shaft's light) skip it, which looks the
  same because the dim light there isn't scaled. Distant terrain has it too in 2- and 4-block voxels:
  rays go the same 24 blocks, through the chunk's voxels and then ones twice as wide around it
  (`ProceduralGenerator.sampleAround`), and a face gets one of 4 shades, not a level for each corner, so
  more of them merge. Larger voxels are lit as in the open. `DistantDarknessTest` checks it.
- **See-through solid blocks** (vines, crystal, silk) are drawn unculled along with water, which is seen from
  below. The shader blends their far sides away: drawn over the near ones and lit as facing
  away, they made vines dark from one side of the world and bright from the other.
- **The veil**: the force field also blocks the view straight up and down. Terrain fades by
  its vertical distance from the camera alone (clear for 150 blocks, then 63% at 600): looking
  up into the glow of the shaft's light (`Atmosphere.veilUp`), looking down into darkness
  (`veilDown`). The sky behind the terrain does the same once it has faded out. There is no
  veil between two points both above y = 0, so the surface is unaffected, but from the rim the
  pit sinks into darkness and from the depths the surface can't be seen.
- **The glow**: the air in the shaft glows with its light. Each pixel takes 8 samples along
  its view ray and tints the terrain behind towards the glow colour by how many blocks of the
  ray run through the shaft below y = 0: none for the first 300 blocks, so nearby terrain stays
  crisp, then up to 40% (63% of that 1,400 blocks further). With the camera inside the shaft
  (`Atmosphere.inShaft`), the light level rises by 20%.
- **Sea**: one plane at y = 0, 80 km across, centred under the camera and drawn after opaque
  terrain. `SceneTarget.copyDepth()` copies the depth buffer to a texture, from which the
  shader gets the distance to the floor beneath each point: that sets the shallow-to-deep
  colour, how much shows through, and foam at the shore. Eight sine waves, faded with
  distance, give the normals; Fresnel mixes in the sky and a sun highlight. Inside the dry
  radius (1,350 blocks) nothing is drawn. Haze on the sea is exponential only, so it reaches
  the horizon instead of ending where distant terrain does.
- **Plants** (`PlantRenderer`, `world/mesh/Plants`): grass grows a tuft on 70% of its blocks with
  air above (three models, short, tall and sparse), and flowers (yellow, white, violet) on some in
  drifts 9 blocks across; moss grows low tufts on about half its blocks. The mesher lists them per
  near chunk, so they follow edits, with the darkness of the air they stand in. Models are boxes a
  sixteenth of a block across, the size of a face's texel, built once; each plant within 44 blocks
  is an instance, turned by quarter turns and mirrored so cubes stay on the grid, moved off centre
  by whole texels, scaled in height and tinted from its seed. They sink into the ground over the
  last quarter of the range instead of popping, bend as gusts pass ([`air.md`](air.md)), and take
  the ground's colour and broad patches. Light, shadows and air are the terrain's (`WorldShaders.COMMON`,
  `WorldUniforms`), lit as if facing half up so a tuft is about as bright as its ground. Instances
  are gathered each frame from visible chunks into one stream buffer. P turns them off.
- **Post-processing** (`PostProcess`): the scene is drawn in 16-bit float. Bloom: what is brighter
  than 0.95 (soft knee) is halved six times and added back up with a tent filter, 10% of it onto the
  scene. Then a tone curve that leaves colours below 0.9 as they were, so lit white stays white,
  and rolls off above towards 1, 10% more saturation, highlights a touch warmer and shadows a touch cooler, and a
  faint vignette. Last a fixed grain of half a step of the screen's 256 either way, or a night sky is bands of one colour each. B turns bloom off.
- **Smooth edges** (`SceneTarget`): 4 samples a pixel. Each says which surface is in front there, and the pixel shows the mean of them. Colours are still worked out once a
  pixel and surface, so texels stay sharp and it costs the card little ([`performance.md`](performance.md#the-second-look-2026-12-24)). Pixels of sky that shone through where faces of different sizes
  meet are all but gone with it. What a corner hands on to the pixels is `centroid` in the shaders of all that has edges: taken where the face is, not in the middle of the pixel, which can lie beside a face seen from its
  edge, where a value is anything at all. A shader for something new needs that too, or it leaves black specks. F4 turns it off.
- The OpenGL context is LibGDX's default compatibility profile; the world renderer calls
  GL 3.3 through LWJGL directly. It leaves VAO 0 bound and face culling off for LibGDX's 2D batches. Where the card has OpenGL 4.3, `Movers` and `SprayRenderer`
  hand over a whole list of draws at once; without it they go through the list one call at a time, with the same picture.

## Life on the surface (`life/`)

Who lives there and what they do: [`town.md`](../game/town.md#people).

- **Worked out once.** `Life.cast` reads the town as it stands (`TownMap`) on a low-priority thread and gives everybody a `Timeline`:
  stops (`Stage`, `Townsfolk`, `LiftCrew`, `RopeCrew`, `Timber`, `Food`, `Works`, `Trade`, `Carter`, `Delvers`), and the way between them. After that where someone is at a time is looked up. Whoever
  is too far to be drawn is looked for again only once they and the camera could have come near enough, and after half a second in any case (`Person.far`). A place that can't be reached is dropped and listed in `Cast.lost`.
- **Ways** (`Walks`): a search over the world's own blocks, generated for it, in steps a person can take, with room for the
  shoulders and head. It looks at millions of squares, so it keeps what it knows of them in tables of plain numbers (`LongTable`), without an object for
  any. **What it was asked and answered is kept** for the next start (`KeptWalks`), which is most of the work of making people; the people themselves are made anew each time from their code. That holds as long as the
  same is asked in the same order. The first other question, such as after a change to somebody's round, has all of it looked for again. Whatever is added to `Walks` for others to ask is overridden there (`KeptWalksTest` says if it isn't).
  The streets and paths are a network joined up first, and people take it for the long part of a way. Carts have
  ways of their own (`Walks.wide`), further from walls and banks, and none over steps. A cart's wheels follow where its puller went,
  and it tips with the ground.
- **Figures** of the town's people are shaped by several threads at once, joint by joint (`Look.finish(true)`, in `Cast`). So what says where a figure is solid and what colour it is there must keep nothing from one cube to the next. All others are made
  by the thread that asks: many are constants of a class, and a class being set up must never wait for other threads, which may be waiting for that class.
- **Day and night** (`Clock`, `Workday`, `Nights`): everybody goes by the town's time, seconds since the first midnight. Work is a round laid down once, from the hour it begins (`Cast.hours`) and for 12 hours; `Nights` then finds the rest of each day:
  the way home, supper, the evening, a bed or straw, and the way back. `Lamplighters` have rounds of their own, and `TownLamps` lights a post when they have been there and a house's lamps while somebody is up in it. A shift for the night takes its looks from
  dice of its own (`cast.others`), so whoever was there before looks as they did.
- **One clock.** Machines (`Machines`, `Ships`: cars, crates, capstans, the pit saw, ships) are pure functions of the town's time and
  repeat within an hour of it, so whoever loads a car sees the crate leave as it appears in their arms. People run on the same time less
  what they have been held up by a player in the way. A round that isn't a whole part of the hour goes by the hours too (`Mover.past`), as
  a cart's does: by the clock alone it would leave its puller behind from the second hour on.
- **Within reach** (`Doing.reach`, `Cast.near`): whoever works at something says only roughly where; they step up to it until it is as near as
  their hands go for that work. A crank turns as the hands on it do (`Machines.Windlass`, `Doing.WIND`), and a bellows too.
- **Piles** (`Stores`, `Stock`): what lies between two trades. A pile is a function of time too: `Cast` notes every time somebody's hands fill or empty within 1.9
  blocks of it (`Cast.hands`), and `Cast.settle` turns that into how much lies there through the hour, so a crate goes from the pile as it appears in their arms.
  A person's round is stretched to fit the hour a whole number of times; one longer than an hour is walked by several people, an hour apart. Someone
  who changes what they hold for another reason must do it further off than that.
- **Sitting** (`Cast.seated`, `Actor`): the seat's height is read from the blocks, and thighs and shins bend over its edge; what they wear lies on it as cloth (below). A pack is off while they sit. On a jetty people sit on its rim (`Cast.edge`).
- **Doors** (`Doors`): every doorway of the town has one, a `Mover` on a hinge, so it is drawn and solid like a cart. `Buildings.doorway` notes where (`TownMap.doors`). One that is `locked` (behind the leader) opens only for his servants or with a `Kind.KEY`, and is a wall to anybody else's way while it is shut (`Doors.bars`); a blast takes any door near it off its hinges. Those of a
  trade stand open from 7 to 19, the rest are shut. Whoever walks up opens one and it falls to behind them; what a player sets with E stays until somebody goes through. A shut door stops
  bodies, sight and arrows. How they stand isn't saved, and one whose post is broken is gone.
  Those that players build (`build/Works`) are cubes of the world; `Gates` lets people through them: to `Walks.Now` a shut one is no wall, and whoever has one on the next 2 blocks of their way opens it and waits before it until it is.
- **Ground that moves** (`Decks`, `Mover`): cars, decks and the gangplank carry a player like a raft does (`MovingGround`, `Riding`).
- **Figures** (`Figure`, `Sculpt`, `Looks`, `Beasts`): parts of cubes down to 1/48 block, with joints that `Actor` poses ([how bodies move](#how-bodies-move-lifepose-gait-moves-motion)).
  `LifeRenderer` draws every one of a part in one call, in coarser cubes past 26 and 52 blocks (`Stage.lod`, the one rule for people, creatures and things alike), to 230 blocks.
- **The leader** (`Leader`) is a figure too, of fourteen joints and 137,000 faces, so `LifeRenderer` draws whatever has more faces than the shared index buffer covers in parts. What is behind
  the curtain is blocks (`Buildings.himself`: `FLESH`, `BRUISE`), and only the eyes in it (`TownMap.eyes`, from `Store.EYE`) are figures.
- **Out of view**: who can't be seen, nor their shadow (`Stage.sees`, `Camera.seesShadowed`, `WorldRenderer.sight`; near a lamp, within 6 blocks of the view), is where their
  timetable has them, is heard and waits for a player in the way as ever, but isn't posed or sent to the card. A figure
  must lie inside the ball it is said to be in when it is put on the stage, give or take three quarters of a block (`ShadowMap.SPARE`).
- **The smuggler and the contact** (`Smugglers`) are placed after everybody else, by a score over spots along the outer walls: far from a street, a wall behind, room before, nobody else's place, and a way there and back.
- **Animals** (`Wild`): by cells of 96 blocks round the player, the same ones each time. Those that walk step on the blocks that are
  there now; birds fly loops or perch.
- `LifeTest` follows everybody through an hour on three seeds: ground under their feet, nothing in their heads, a seat under whoever sits, every pile on something and in nothing, brought to and taken from, everybody of the supply chains there, the ships afloat and clear of the
  jetty, the ropeway's crates and the carts through nothing solid, whoever hammers, cuts, scrubs or turns with something there to do it to,
  carters between their shafts in the fourth hour as in the first, and a player who rides each car down.

### How bodies move (`life/Pose`, `Gait`, `Moves`, `Motion`)

Everybody, the player too, holds themselves in one `Pose`: 41 numbers for where hands and feet are, how hips and back are turned, how far the
whole body is tipped and banked, and how far the coat and pack swing. `Actor.solve` makes joints of it: hips first, the back on them, then arms and legs of two bones
each that reach for their hand or foot, then the feet, which turn about the ankle. It allocates nothing.

- **`Gait`** walks, runs and stands. It is a function of where in the stride they are (`step`), how fast they go and how long their stride is, so a foot that is
  down goes back under the body exactly as fast as the body goes on, and stays put on the ground. Between 1.9 and 3.6 blocks/s a walk becomes a run. How long a stride is at a
  speed is `Stride.length` for everybody. `Gait.Style` is what differs from one to the next (bounce, swing of the arms, stoop, how long a stride, how late), drawn by lot from who they are.
- **Whoever falls for long lies on the air.** From about a second in the air, and 11 to 21 blocks a second on, `Motion` lays them down over 0.95 s (`Moves.free`): arms out first and blown up behind them, back arched, knees bent, buffeted a little and steering with it. Before that they only keep their balance (`Moves.balance`), small and firm.
- **Whoever is hurled up is in it the other way round** (`Moves.hurled`): from 9 to 17 blocks a second upwards, by the breath, an eruption, a blast or somebody's blow. Something has them by the body, so they go up back first, folded over, and arms, legs, head and coat stream down after them. Near the top the limbs come loose, and they go over into the free fall without standing up in between (`Motion.slung`). Not whoever jumped, on springs or without (`Player.leapt`, `Stance.leaps`). Other people from 14 on (`Folk.HURLED`); more slowly they are only knocked over.
- **Whatever they do with their hands has them upright first.** `Stance.busy` says whether they are at anything: a blow, a throw, something drawn, an artifact at work (`Stance.uses`), an augment. They come upright in 0.3 s, stay so for 0.45 s after it and lie down again. So nothing that is done on foot needs a pose of its own for the air. Not under an umbrella, on a line, or wound in silk; whoever glides, flies or floats goes by another way of moving.
- **Whoever hits the ground like that is flat on it** (`Actor.splat`, by `Stance.splat`, seconds since): on their front, limbs after the body, thrown up once, and still. From 30 blocks a second for a player (`Condition.SPLATS`), 28 for others (`Folk.SPLATS`), with red cubes and the sounds of it.
- **Other people fall as players do** (`Folk.plunges`, `flies`): whoever is thrown up or loses the ground, alive or dead, falls faster and faster however deep it is, and is only gone 700 blocks down or where the world isn't loaded.
- **`Moves`** is everything off the ground: in the air, flying, gliding, swimming, on a rope, on a wall, along a branch. On a rope and a wall the hand that holds
  stays where it is while the body goes by.
- **Whoever goes by the clock** has nothing but those two. `Timeline.Moment` carries the speed, the stride's length and their style besides the step, so how they walk stays a function of time.
- **What hangs from the hips** (coats, robes, aprons, the armor over them: joint `SKIRT`) is `Cloth`. Standing it is a stiff piece like any other. Once a thigh lifts it, a shin comes through it, they bow, or the ground or a seat is in its way, it is a net of 14 × 7 nodes hung from the belt row by row: each falls as far as the cloth is long and goes on along the leg, the ground or the seat that stops it; in front, a raised thigh can only be left over the top. In a roll it goes round the drawn-up legs. `Look.hem` and `Look.girth` say how far down and how wide it is: a new garment needs both.
  - It is worked out anew each frame. Whoever has a `Cloth.Was` (`Stance`, `Person`) has it come after them, no faster than 4.5 blocks a second, so folds slide over a knee instead of jumping. For the town's people from 10 blocks off on it is worked out 20 times a second, and from 20 on a shin that only comes through a hem is let be.
  - The mesh stays as it was made, with no face over a line between three cubes and the next three (`ModelMesher.mesh(model, most)`). `Stage` puts the node matrices before the figure's joints and marks its first joint with a half; `Movers.GLSL` blends the four nodes about each corner. `Cloth.weigh` is the same on the CPU: change both together.
  - Anything that asks how something lies on somebody at a place (marks, arrows, growths, blows) goes through `Cloth.near`, not the joint itself.
  - Joints 12–16 were the coat in pieces for sitting. They are empty, and stay, because marks are saved by joint number.
- **A fall that hurts and doesn't kill** goes through `Crash`: four ways down and up again, by `Numbers.FALLS`, each a row of poses made for the left leg and turned round for the right. `Condition.fell` starts it, and it has the last word on the pose in `Actor`. It gives a share of the pace (`Gifts.pace`), and how far the eyes dip and nod in first person. Only the player has one.
- **Whoever moves by themselves** (the player, people off their day) has a `Motion`, kept in their `Stance`. It remembers what a function of the present can't know:
  how fast they just went, for leaning into a start, a stop and a turn; a spring for a landing in the knees; where their feet stand, which they step after once the body has turned or drifted off
  them; and how far they are tipped over. It is only for the eye, and nothing in the world may read it.
- **From one way of moving to another** (`Motion.blend`): at the change, the difference between what was shown and what is wanted now is taken along, with its speed, and dies away in a few tenths of a second.
  Hands are blended as arms, by how they swing about the shoulder, so none goes through the chest on its way up.
- All of it goes by seconds: the same movement at 40 frames a second and at 240.
- What they do with their hands goes on top. Tools, loads, carts, blows, limps and held arms are set after the gait, and hands that hold something fixed are pinned to it (`grip`).
- `MotionTest` holds it to that: no joint jumps between any two ways of moving, planted feet don't slide, hands keep their hold, and limps and broken arms still show. The clips `move-walk`, `move-jump`,
  `move-climb`, `move-fly`, `move-land`, `move-swim` and `move-roll` show it ([`checking.md`](checking.md#clips-of-play-recordclip)).

### A blow (`play/Flick`, `play/Blade`, `life/Swing`, `life/Cut`)

One way for every weapon and everybody: the player, the town's people, creatures, what is shot and what is thrown. The rules it carries out: [`fighting.md`](../game/fighting.md#built). What a new creature or weapon has to say: [`adding.md`](adding.md).

- **`Weapon`** is what each weapon is: what it does swung and thrust, how far it reaches, how long its blows take, what it weighs on the arm, how it is held, how it flies. Everything else asks it, and nothing else knows one weapon from another but `Swing`, for the flail's late end.
- **`Hide`** is what somebody is made of where they are hit, and the one table of what each way of hitting does to it: whether the weapon is thrown back, how much is felt, what mark it leaves.
- **`Armor`** is what the player wears against it. `Armor.meets` stands between a blow and `Condition`: whether it is covered there, what is felt, and whether the weapon is thrown back. It never wears out. What a blow leaves to be seen is a byte for each of its four sides in `Item.marks`, saved with it
  and there for good. `Outfit` hands it to `Clothes`, which draws the scratches, dents and holes into the figure, so it is built anew only when one is added. What armor does besides (weight, sinking, ringing) goes through `Gifts`, as with artifacts. How full of water a coat is stands in `Condition` and isn't saved.
- **`Flick`** keeps how the look moved, frame by frame, and says which way a click was meant: how the mouse moves round the click, less how it moved before, so following somebody isn't a flick.
  Under about one degree it is what the weapon does by itself: a stab, a blow from above, a hook.
- **`Blade`** is the player's weapon: what the buttons do, and what is in its way. While it goes round, lines are cast from the eyes a twentieth of a radian apart, through where they aimed at the click.
  Each finds the first body or wall, and nobody is met twice by one blow. A wall right beside them throws it back. If what they hold works on the block they look at and nobody is before it, a click is work and never gets here.
- **`Aiming`** is the player's bow and throwing arm; **`Shots`** is all that flies, whoever sent it: an arc, first body, weapon or wall on its way, and then it sticks, glances off or falls. `item/Lying` keeps what stuck in the ground, at the slant it came in.
- **`Swing`** is how a blow looks and when it lands: drawn back, held, round, on and home. Hand, weapon and its back edge go along one path that is turned to the blow's direction, and `Weapon` says how slow, how far over and with how much of the body. It holds the guard, the shove, the throw and being
  thrown back too. `Wield` puts the second hand where it belongs, and bends the bow. The guards and whoever fights back use the same.
- **What hurts touches.** The rays say what a blow meets; the body has to get the weapon there. While a blow is on its way `Blade.minds` and `Folk` look each tick at what it will land on and tell the swing (`Swing.goesFor`).
  `Actor.meets` works out how the figure stands at that moment for the part that strikes (`Steel.strikes`: an edge anywhere along it, a point or a head only there) to be on the spot: the hand first, then a step of about a block at most, and
  bends into it as the blow comes round. When it lands, `Swing.arrives` stops it at that angle, whoever is hit is held for `Swing.HOLDS` ticks, and is pushed back after that and not in one go. The step is only in how they are drawn from outside: where they are
  and what they see through their own eyes doesn't change. A creature hurts when what it attacks with is on somebody (`Mob.gets`), not when it is near. A point that is braced against it is met first, where it is (`Quarry.braces`). `ContactTest` measures it for every weapon, `MobsTest` for the creatures.
- **`Touch`** finds which piece of a body a line meets, against the faces of the figure as it was last drawn, so what is hit is what was seen in the way.
- **`Cut`** is one blow on its way to whoever it meets. `Folk.cut`, `Mob.cut` and `Condition` decide what it does, by where it went and what `Hide` answers; **`Flesh`** keeps the marks, dents, cracks, broken and missing pieces and what sticks in them, and draws them. It is saved, with the people in `Folk`, with creatures in `Pit`.
  **`Strewn`** is what falls off, and the few cubes that drip; that isn't saved.
- **Being hit** is a jolt in the `Stance` (`jolted`, `joltLeft`, `joltAhead`): head, shoulder or leg gives way from the blow, and whoever dies falls the way it went. Creatures have `Hurtable.thrown` and `reels` for it.
- **`Steel`** is where a weapon is, as a line in the world: as it was last drawn for whoever is in view (`Person.steel`), worked out from their pose for everybody else and for the player (`Visitor.steel`).
  Every blow looks for one in its way before it looks for a body, whoever strikes. One that meets it is thrown back and does nothing, and so is the other's own blow if it was coming.
- **Creatures' attacks** are `mob/Attack`s and land through `Pit.hit`, which asks for the roll, a weapon held up (`Quarry.Ward`) and a braced spear first, and then hands them to `Condition`.
- **The dead** take cuts as well (`Folk.hacks`, `Mob.cut`), without harm. `Folk.fresh` says how much they still bleed: as the living for 15 seconds, then less and less until three minutes.
- **Through their own eyes** the forearms are drawn, and the upper arms from there to a shoulder just out of sight (`Outfit.Body.uppers`, `Puppet.shoulder`), so no arm ends in the air.
- `/spar` puts somebody or a creature there to try it on, and the clips `fight-*` and `sword-*` show it ([`checking.md`](checking.md#clips-of-play-recordclip)). `FlickTest`, `SwingTest`, `WeaponTest`, `ContactTest`, `WeaponInteractionTest`, `FightTest`, `CutTest` and `TownTest` hold it.

### When something happens to them (`life/Folk`)

A timetable can't be argued with, but people can be spoken to, robbed, hit and killed. Both hold because what happened is a thin
layer over the timetable, not a replacement for it.

- **Off their day.** Whoever is spoken to, frightened, hit or called gets a `Soul`: a place, a mode (`TALK`, `FLEE`, `HIDE`, `CHASE`,
  `YIELD`, `WORK`, ...) and a `Stance`, and is moved step by step from then on, over the blocks that are really there. When it is over they
  walk back to where their timetable has them by now, and the `Soul` is dropped. Everybody else is still a lookup by the clock, and what
  isn't touched costs nothing and isn't saved.
- **Fighting** (`life/Wits`). `Folk.chase` is a blow: when, with what, whether it lands. `Wits` is everything round it: where they put their feet (away from a drop, round to somebody's back, to where a drop is behind them), whether they push or roll, whom they call, and when they have had enough (`Wits.hurt`, asked
  after every blow). `Folk.lands` hands a blow to its `Visitor`; one that finds nobody goes on into whoever stands there (`Folk.strays`). `Soul.gave` tells a surrender from hands put up out of fear; `Person.rests` keeps who has had enough out of fights for a while (not saved), `Standing.slain` how many were killed
  who had given up (saved).
- **The dead** keep the time they died (`Person.died`). Their body lies 700 s, then they are gone, and after two days
  somebody new does their work.
- **Long ways** are found on a thread of their own through the world as it was built (`Ways`); what was dug since is seen on
  getting there (`Folk.along`). Where nobody is near and no blocks are loaded people go on by the way's own height.
- **Piles that were upset** (`Piles`). As long as everybody does their part, how much lies in a `Stock` is a function of time. When somebody takes from one,
  or whoever should bring something doesn't come, that pile is counted by hand: each time somebody would put something down or pick
  something up, it is looked at whether they are there and have it. Who finds nothing goes on with empty hands and says so, so what is missing goes missing
  further on: no flour, no bread. A pile that is again as it should be is let go.
- **Visitors.** Nothing here knows "the player": a `Visitor` is somebody not of the island, with a place, a look and a strength (`might`), and
  the town has one `Standing` for each ([multiplayer rules](../game/multiplayer.md#rules-until-then)). A visitor may be `disguised()` or `hidden()`, and may have left something that is taken for them (`stead()`, a skin they stepped out of): whoever is after them goes for that,
  strikes it, and knows better from then on (`unmasked`).
- **What the town knows** is what somebody saw and lived to tell: witnesses within 30 blocks and in sight, or 11 by ear. A crime only its victim saw
  is known once they have got away (`Person.told`).
- **Guards** (`Guards`) are people with a round like everybody else. Called, they come from 130 blocks, 260 when somebody is hunted.
- **Repairs** (`Repairs`). What is broken is what `WorldEdits` says differs from the world as generated, inside a building's box: 7 blocks round its
  walls, 12 under and 60 over. So nothing about it is saved, and it comes out the same after loading. The plan is the generated chunk, made on a thread of its own.
  45 s after the damage up to 6 people a building, 18 in all, leave their work for it. They fetch stone and boards from the
  town's piles, or cut them at the quarry and the sawmill if the piles are empty, and set the nearest block that is missing low
  down and has something to stand on. With nobody within 130 blocks it goes on by the clock, a block every 7 s, and uses up as much.
  Regrowth stays off that ground (`Regrowth.keepOff`), and a block put back is forgotten as an edit (`World.restore`).
- `TownTest` plays it: talking and buying, a chest, a thief fined, a killer brought down, a town that gives in, a house blown up and put
  back to the last block, and all of it saved and loaded.

## Things and hands (`item/`, `play/`)

What there is and how it plays: [`artifacts.md`](../game/artifacts.md#built) and [`inventory_and_ui.md`](../game/inventory_and_ui.md#built).

- **One kind of thing for all.** An `Item` is a `Kind`, a number and whose it is. Players, people, chests and the ground
  hold the same ones, in the same `Bag`. What somebody of the town is seen carrying is taken from them as that item.
- **A bag is a grid** (`Bag`): each thing is a `Place`, its upper left slot and whether it lies turned. Its size in slots is the kind's (`Kind.wide`, `high`), and `stack` says how many
  small ones lie in the same slots as one `Item` with a count. What is put in by the game rather than by hand (an old save, what somebody gives) and finds no room goes in a row under the last, from where it can
  only come out, so nothing is ever lost. Money is a number in the purse. A save from before there were slots is packed anew (`Belongings.read`).
- **Trade.** `Shop` is one counter, whoever stands behind it; `Dealers` is what the leader, his clerks, the smuggler and the contact say; `item/Dealings` is what they remember of the party: which kinds
  the hall has had, what it owes each member of the party for something new another sold (`joins`, `collects`), what the smuggler has paid out, and savings. It is saved as a section of its own (`dealings`), and a save without one starts with none.
- **What is open hangs round the player.** `Spread` lays it out flat, in slots from the player's middle, and knows nothing of places. `Hang` puts that into the world: a wing to either side, turned in by 16°,
  upright until one looks up or down by more than 24°. It is drawn as if it were where they stand, but as much smaller right before the camera, where no wall can be. A slot is a 30th of the screen's height
  there (`Spread.down`). `AbyssGame.pointer` lets go of the mouse while anything is open, `Hang.point` says which slot it is on and `Play.mouse` does the rest. The things in the slots are the same models as anywhere. `PlayView.plates`
  draws the slots after the scene. They cast no shadows. What lies in them is lit at least a little of its own (`Stage.light`), or nothing could be told apart deep down.
- **What the pointer carries** is `Belongings.lifted`, apart from the hands, with where it came from (`Play.Origin`). Closing puts it back there, or wherever there is room, or on the ground. A save puts it in the bag.
- **What was never touched isn't kept.** Where artifacts lie (`Finds`), what is in a chest and on a table (`Fill`), in somebody's pockets
  (`Pockets`) and in what was left below (`Leavings`) comes from the seed and the place. Saved is only what was opened, taken or sold.
- **What people left below** goes through `Ruins`: boxes and the bags of the dead open in `Spread` like a chest (`Of.LEFT`), what lies about is among the
  `Finds` (`Finds.also`). A box that is broken drops what is in it. Where it all is: [`world_generation.md`](world_generation.md#shelters-and-abandoned-places).
- **Doors that lead somewhere else** (`world/gen/places/Elsewhere`: the old hut and the deep puddles). Their insides are real blocks at x = 12,000, so building, chests, water, light and saves need nothing special there.
  `Doorways` moves the player from one end to the other in the doorway, where both ends look alike: same place against the door, same speed, same view turned with it, and the last tick's place too, so nothing is drawn
  between them. While they are near a way in, the chunks behind it are kept loaded and meshed (`ChunkStreamer.also`, `LodLayout.also`, one box of chunks); while they are inside, the streamers' middle stays at the door they
  came by (`Doorways.middle`), and `Nearby.also` keeps the places there known. `Standing` compares a hut with how it was built, twice a second, and says when it is a ruin. `life/Curtains` draws the hide and
  the moss over a puddle's edge. The frame after they have gone through waits up to 60 ms for the lamps there (`AbyssGame.arrives`), or the room would be dark for a few frames.
  Saved in the section `doorways`: the door they came by, the ruins, and that the chest was put in. `Regrowth`, `Overgrowth` and `Finds` leave everything beyond x = 11,000 alone (`Elsewhere.in`).
- **Finds** go by cells of 96 × 64 × 96 blocks. A hash says whether a cell has one and which; the first floor found in it says where. They are worked out on a
  thread of their own for cells near the player, and not while passing faster than 90 blocks a second.
  The legendary ones have places of their own, worked out between the cells around the player. Whoever takes one has it, and it is gone.
- **How many people a world is for** (`item/Party`: `ALONE`, `FEW`, `MANY`) is chosen when the world is made (`Worlds.make`), given to `AbyssGame.expects` by `Start`, saved in the section `party`, and never changes. A world that is saved goes by its save, and one without
  the section is `ALONE`. `Finds` throws for each cell, and `Leavings` for each box and bag, as often as `Party.more` says. The first throw is the same for all, so a world for more has everything the same world for one has, and more.
  The empty book on the shelf asks for it (`Shelf`, `ShelfPainter.parties`). Without the shelf: `./gradlew run --args="--world=NAME --party=few"` with a new name.
- **What lasts goes through `Play`**, with who did it, never straight from a click: later those calls become requests to a host. `PlayView`
  only reads. It lets by whatever is asked of it while they lie knocked out. A player's things are saved apart from the world's (`PlayMode.keep`: sections `things`, `player`, `fallen`, `body`, `bases`, `dealings`, `book`, `town`, `delver`, `opening`).
- **The knowledge book.** `item/Journal` is what is in it and nothing about pages: every line is a list of words, each with whose hand it is in and whether it is crossed out, so writing on, striking and putting two
  books together (`copy`) are the same for the book's own lines and for notes. Notes hang on a page's key (`utility-COMMON`, `tools`, `town`, `lights`, a layer), not on a page number, so they survive new entries. `Pages` lays it over double pages, pure and made
  for hundreds of entries. `Reading` is which page is open and what mouse and pen do. `BookPainter` paints a double page with Java's own 2D drawing (fonts: Georgia and Segoe Print, or whatever serif the system has) and says where on it
  everything is; `BookView` has it do so on a thread of its own, shows the last picture until the next is there, and turns pages. The covers and leaves are a `Figure` held in the puppet's hands. The painted paper lies on it as `render/Sheets`: textured
  triangles put there anew each frame, bent like the pages, and drawn last by `SheetRenderer` in the light of the place, but never darker or brighter than each sheet allows. All that is held is drawn small and close to the eye (`Stage.nearer`), so no wall cuts through it. `life/Sketch` draws a figure's mesh in ink, on the CPU. While the pen writes, `PlayMode.Pen`
  takes the keys before the console and the game do. A painted picture becomes a texture in `Sheets.texture`, which sets room aside for the smaller sizes before they are made: without that, making them
  holds up a frame for 8 ms.
- **The town's ledger** is a `Journal` like any other (`Play.master`). `item/Ledger.begin` puts in what earlier delvers knew, in a new world and whenever one is loaded; it only adds what isn't there. Its notes have fixed keys (`n-Marit-1`), so they come together with everybody else's by the same rules.
- **The delvers' house.** `Buildings.headquarters` draws it and names the places in it (`LEDGER`, `SHRINE`, `BUNK`, `BOARDS`, `LIGHTS`); `TownMap.start` and `relic` turn two of them into world coordinates. `Notices` holds what is on the boards and paints it once, on a pool thread, when somebody
  first comes within 90 blocks; `HallView` hangs it up as `Sheets` and lays the ledger on its stand, with the book's own figure. `GlowTable` puts the five chips on the sideboard under the last of the `BOARDS`, each under its note, with `Marks.alone` for the light. A new world starts there (`AbyssGame.toSpawn`); a save, a picture, a benchmark or a given pose doesn't.
- **The first minutes** ([`first_minutes.md`](../game/first_minutes.md)). `Opening` says where the player sits, how far the helmet is on, what is being told and how it was taken; it only runs once the town's people are there, and until then it stays dark. It holds no keys: while they sit,
  any of the walking keys calls `up()`. The one who fits the helmets is an ordinary person of `Folk` (role `Fitter.ROLE`), taken out of their day by `life/Fitter` as long as they talk, and put back by `release()`; blows, guards and witnesses see no difference.
  `OpeningView` draws the helmet in their hands and round the eyes (`Delver.within`), the bag, and the cloth they rub with.
- **Who dies for good.** `Fate` belongs to `Play`. `Condition` asks it whether the town's relic makes them again; if not and no rooted portable one does, it goes to `GONE` in place of `CHOOSING`, and `Play.another` puts somebody else there. What a delver is to relics and books is an id (`Fate.me`), not a name,
  so a book in the hand of somebody dead stays in their hand.
- **The shelf** knows nothing of files: `Shelf` says what was chosen to a `Keeper`, which is `Start`. It is drawn with the figures and paper of the game on a stage of its own (`render/Tableau`), without a world behind it. While somebody looks at a book, `Start` works its island and town out on other threads, so
  that most of the wait is over when they go in.
- **Settings** (`settings/Settings`) are read once, by `Main` or `Start`, and handed to `Window`, the shelf, `AbyssGame.likes` and `Soundscape`; everything keeps them in `settings.properties` in the game's folder. Pictures, films, timings and the tour get
  the usual ones, so nobody's taste changes a check. Their pages (`SettingsPages`, `ShelfPainter.senses`, `sizes` and `keys`) are the same on the shelf and in a world's book (`WorldBook`), where `AbyssGame.takesUp` has all of it show at once.
  While a world is paused (`WorldBook.paused`) no ticks run, sound is hushed and what is drawn gets a time step next to nothing, not 0: that would be a picture, with everything in its place at once. The toggles in a world (K, B, V, [ ] and so on) last until one leaves it.
- **How big what is on the screen is.** `play/Lettering` makes the letters at the size they are drawn at, a share of the window's height times `Level.SIZE` or `Level.TALK`. What is written was laid out for letters of 15 pixels; `PlayView.times` is how much further apart it stands now. `Hang` makes the bag `Level.SIZE` times as big as usual,
  but never bigger than all of it has room for on the screen (`room`, `keep`). The console and the debug overlay keep the small letters.
- **Keys** (`settings/Keys`): whatever a player does has an `Action`, and code asks `Keys.current()` for that, never `Gdx.input` for a key. No two actions have the same key: giving one away swaps them. Keys for looking into the engine are asked for with `spare`, so they do nothing once a player
  has put something on them. Hints are written with the usual keys and go through `Keys.hint` before they are drawn (`Keys.keys` where the mouse is a pointer). Esc, Enter, /, 1 to 9 and F11 can't be given away. Rolling alone may have no key of its own (`Keys.TWICE`): then it is the jumping key twice.
- **Creatures** are drawn into the book from their own figures (`mob/Bodies.of`, and `mob/Portraits` for those below the forest); how each is turned is in `life/Drawn`.
- **What goes into the book** is noticed by `play/Witness`, six times a second, from what is there anyway: the air, the heat, `Regrowth`'s listener, the animals of `Life.beasts`. Nothing in the game asks the book anything.
- **Being hurt.** `Injuries` is what is hurt and what that does, with no clock. `Condition` ticks what hurts: falls (from `Player.landed`), `Debris.strikes`, heat, air, rest, and the way from dying to standing up again
  (`ALIVE`, `DYING`, `CHOOSING`, `MAKING`, `STEPPING`; `GONE` for whoever nothing makes again). Speeds, jumps and climbing are read from `Injuries` by `Gifts`. While dead the camera is third person whatever the player chose (`Play.outside`).
- **Cold and wet** (`Chill`, owned by `Condition`): three times a second it looks for cloud, walls, a roof and fires about the player; each tick that and the wind give how cold the place is, and the body goes toward it. `ChillView` draws breath, drops and the white edges. In first person `Puppet.tends` shows both arms while thread or Mending Hands work: a hurt forearm laid across the view, or a hand from which thread runs to a part out of sight. Kept in the section `body`, with the thread that sews
  in each part; a save without it is warm and dry. Fires are `TownMap.Flame`s whose kind `warms()`, and `Place.Lit`s marked `fire`.
- **What mends.** `Injuries.wind` and `sews` are Mending Thread, `Mender` is Mending Hands and is given whose `Injuries` it mends, so that a friend's can be, `MendView` draws the threads for both.
- **A body left behind** (`Remains`) is a `Body` with a bag, and lies centred on where it is. It falls like anything else, sleeps, and the layer grows over it ([`regrowth.md`](regrowth.md#over-the-dead-shrouds)). The body growing in the relic is one figure whose fragments are left out by how far each is from the heart
  (`Stage.made`, `LifeRenderer`).
- **Ropes and pegs** are `Device`s. A coil keeps how far behind it its tie is, not which peg: `Play.on` finds that by place, so there is nothing to go stale. Ten times a second `loosened` lets go what nothing holds.
- **How a rope lies** has two answers. While somebody has to do with it, it is an `art/Rope`: a chain of points that fall, are never further apart than the rope is long and never in anything solid, so it lies over an edge and piles up by itself.
  Once it hangs still, `play/Hung` draws it from its tie round the edge and down close to the wall, out to the hands of whoever climbs it, with what is left in loops at the foot.
- **Over an edge** (`entity/Ledge`): whoever climbs a rope and gets both hands to the top takes hold of the edge, heaves up, gets a knee on it and stands. `Player.over` is how far they are; it is a way of moving (`Gifts.Way.OVER`), and going down, or stepping back from the edge, has them hang on the rope again.
- **The grapnel** is an `art/Grapnel` while anybody has its rope in hand: swung, thrown, dragged, holding, and on its way back (`RETURNS`, the iron running along the rope as it lies). It is a `Device` once they let the rope go, and an `art/Grapnel` again when somebody in the air takes hold of that.
  What rope isn't out there is in the coil in their hand, so none of it ever lies in a heap; `Rope.pulled` says whether an end is really drawn at, or only has loose bows beside it. It comes back by itself when something else is in hand, when they are further off than it is long, and when hauling gets it nowhere.
  Swinging is `Player.hangsOn`: the rope from the last corner it lies over (`Grapnel.from`) is a tether, and climbing changes how long that is. `play/Grapnels` is the player's side: the buttons, pulling to test it, and a poor hold giving way. How good a hold is follows from the place, so it is the same there every time; a poor one keeps mark 2 in the item, a tried one 3.
- **Lights** (`play/Glow`): what the player carries, wears, set down or threw, how long it still burns, and whether it is covered. It says so to `Lights` each frame, as everybody does ([`light.md`](light.md)).
- **Sleeping** (`play/Sleep`) moves the shift of the day, and nothing else.
- **What is built** (`build/`) is `Work`s: each a set of quarter cubes with a number, a sort and what it takes to be held. `Works` writes them into the world as `FINE` blocks (`WorldEdits`, by hand), over what was in the block before
  (`Under`), so collision, meshing, light and distant terrain need nothing new, and takes them out again when one goes. A block that several works share is composed anew. `settle` lets go whatever no chain of touching works ties to rock or
  a tree; it runs when something changes, not each tick.
- **A fill** (`Shapes.fill`) floods the cells of a `Plane` (one cube to a cell, along the axis it is steepest to, so nothing gets through) from where the look meets it. It tries planes through each two of the nearest eight beams, and through one, and takes the smallest that closes.
  It ends at beams and fills up to `PASSES` cubes off the plane and steps across to them.
- **Closed rooms** (`Closed.air`): a half-block body of air is flooded through the cubes, 64 to a long, up to 6,000 blocks of it. `Homes` keeps the rooms, and looks every 40 ticks whether somebody within
  40 blocks of anything built is in one, and whether those that are known are closed still. What was found (`Closed.Found`) holds, for whoever is in the same air, until a chunk that was looked at or something built
  changes, so the air is followed again only then.
- **Growth on a base** (`Overgrowth`) is a function of the time since a work was built or cut back, worked out when somebody is near and at most a step an hour, so an hour away costs what a minute does. It is a `Work` of its own, tied to its host.
- **Coloured lamps** are lamps like any other, with a colour each. Lamps, banners and cranks are drawn by `life/Fittings` like figures, their shapes made on the
  `life` thread with all others (`Fittings.all`): a new kind of shape that is only made when it is first drawn holds up that frame.
- **Loose things** (`Loose`) are bodies that sleep once they lie still and are woken by a change of the blocks near them.
- **How people and things look** (`Things`, `Outfit`, `Delver`, `Puppet`). The delver of the workshop in 1/48 blocks: helmet, coat and pack over the
  body of a `Look`, then each augment as far as it has grown in, 16 steps, then what is worn over all that (`Clothes`), which leaves out what would stick through it. A body is made anew on a thread of its own when a step
  is passed or something is put on. The player in third person, their own arms, other delvers and people off their day all go through `Puppet`.

### Other delvers (`delve/`, `life/Stranger`, `play/Others`)

- **Who there is** (`delve/Careers`, `Life`): each has a record that goes on by itself in numbers, by the world's clock. It is one step of chance after another from a state of one number (`Chance`), so a saved world goes on
  exactly as it would have. 400 days of it are played on another thread when a world begins.
- **Near the player** `play/Others` makes a `Who` and a `Stranger` of a `Life` and holds its record still; when they are left alone again, what they have, how they are and whether they live goes back into it. What was between
  them and the player is kept apart (`Past`). Both are saved in the section `others`; one in another version is left out, and the world gets new delvers.
- **Far from the player** each on the layer is a `Far`: a `Round`, worked out once on the quiet thread `rounds` (about a second each: it generates the ground round the place and looks for ways with `Wayfinder`), says where they are at any time.
  `Folk.afar` holds their figures, drawn up to 600 blocks off; nothing is simulated of them. Their lamps go through `Lights.carried`: a light far off is lit without looking for what stands between, wider and stronger the further it is (only as far as it is dark, `Senses.glimmers`), and the nearest
  six of them have places of their own among the lights ([`light.md`](light.md#lights-lightlights)).
- **What they want** (`play/Other`): a small set of states, shared by the five tempers in `Who.Temper`. It decides; `life/Stranger` is what it may do with the body: walk, wave, speak, hold something up, fight.
  A fight goes through `Folk` and `Wits` like everybody's. The town takes no notice of what is done to a stranger.
- **How they get about** (`delve/Legs`, `Wayfinder`, `Feet`): a body with the player's own physics follows a way that is looked for on one quiet thread, `delvers`. With `patient` set, as in tests and films, the game waits for the way instead.
- **What they do** (`play/Other`, their mind; `play/Craft`, artifacts and augments in a fight; `delve/Kit`, what they carry): the town's `Folk` moves them in a fight as it does a guard, against any `Visitor`. `play/Foe` makes a creature or another delver one, and `play/Hunted` makes a delver a `Quarry` that creatures hunt.

### Who keeps the shelters (`play/Keepers`)

- **`Household`** is a table: who lives in a layer's shelter, how they look (`Looks.below`), what they are armed with, how often they are away and everything they say.
- **`Keepers`** holds what has become of each house (`Kept`: robbed, killed, dark since when, who has taken it up) and of each person in it (`Past`), saved in its own section with the delvers' fires. From 85 blocks off it has them stand where they would be at that hour, at one of the
  place's `posts`, and lets them go again at 125. It answers what others ask: `burns` (`life/Below` puts the lamps out by it), `restful`, `truce`, `stays`.
- **`Keeper`** is what one of them does while somebody is there: goes from post to post on `delve/Legs`, sleeps at night, stands before their relic, goes after whoever has it, and their menu. Where the legs find no way and nobody looks, they are simply there.
- **Blood relics of theirs** are ordinary `Device`s given to the keeper's name (`Household.blood`), so stealing, setting down and rooting need no code of their own. `Keepers.again` makes them again at home, `follows` where a stolen one has rooted.
- **`Fires`** are the other delvers' at night: fine blocks that stay when they have burnt out, a light, and who sits up while the player sleeps (`Sleep`).
- **In the ledger** `Keepers.writes` puts where the two camps are, as soon as their places are worked out on another thread.
- `/keeper LAYER` takes one there, `/keeper list` says who is near and at what, `/keeper LAYER dark` shows it after nine days without anybody.

### What artifacts do (`art/`, `play/Arts`)

How to add one: [`adding.md`](adding.md). What each does: [`artifacts.md`](../game/artifacts.md). Which button does what: [`controls.md`](../game/controls.md), from the one table in `item/Uses`.

- **What it does knows nothing of the player.** Everything in `art/` is written against a `User` (whoever holds it: where they stand and look, where the hand is, how they are pushed) and the `Field` (the world: who is near, what a line meets, how a blow lands, how rock breaks).
  The one `Field` is `play/Ground`. `Ground.user(Person)` makes a user of somebody in the town, so another delver can use whatever the player can. Only the buttons, the ring and what is seen through the player's own eyes are in `play/`.
- **`Going`** is one thing that goes on for a while: a moon on its chain, a beam, a cut that hangs in the air, a slow light. It is stepped 60 times a second, shows itself with figures and `Dots` (tiny cubes, 32 to a figure), sheds light, and may slow time. `Art` holds them all. When the world is saved, what is
  out in the air is written down as lying at its owner's feet (`Arts.out`), so it is neither lost nor there twice.
- **A blow is a blow.** Whatever an artifact hits with goes through `Field.lands` as a `Weapon`, and from there the way every other blow goes: `Hide`, `Armor`, `Cut`, `Flesh`, `Injuries`, the town's anger. Nothing takes health away by itself.
- **`play/Arts`** is what the fighting ones do with the buttons (what is held, let go, thrown), **`play/Handy`** the useful ones and the trinkets, **`play/Around`** what older artifacts do to somebody (the nail through a foot, the pick on a shell, the falling water), **`play/Grown`** the augments, **`play/Rocksight`** and **`play/EarlyMap`** those two.
  `play/Ring` draws the one ring for everything that is held.
- **A cut** (`world/power/Slice`) takes out the quarter cubes a blade's fan went through, about one of them thick, and then looks at what still hangs on what: whatever is more than 7,000 blocks counts as the rock. A piece that hangs on nothing, or stands too tall on too little, becomes a `Fell`: it turns over as one, the way it leans and was pushed, with the leaves
  that were nearer to it than six blocks, hits who stands there, and is world again where it comes to lie. Everything else it goes through on its way (`Play.cutWorks`, `cutRope`, doors, lamps) is cut as what it is. What is cut is noted as changed by hand and grows back like any scar; what The Last Word takes (`Slice.unmakes`) is noted at a time that never
  comes to an end, and stays gone.
- **The slit opens with the blade**: a `Slice` is stepped along the fan, and only looks for what hangs loose once the blade is through. Chunks changed close to the player by it go to the front of the mesher (`ChunkStreamer`), so the picture keeps up.
- **What The Glutton bites off** (`life/Bitten`) is taken out of the figure's own mesh: the cubes in a jagged ball are gone, flesh and ribs show, and a core of bone stays so that nothing hangs in the air. `Flesh` keeps the bites, so they are saved with whoever has them. How much it gets out of what is `Cut.chunk`, by `Hide` and by its size. `play/Maw` and `life/Jaws` move its mouth.
- **The Backbone as a whip** (`life/Coils`) is 19 bones on a path that is fitted to the figure it winds round. It only ever goes out along that path and comes back along it, so it never passes through whoever holds it.
- **The Downstroke's leap** (`play/Slam`) moves the player and the hammer together; **bracing** (`life/Brace`) is a stance of the `Puppet` that anybody can be given.
- **The whole body uses them.** `life/Strokes` has the blows that are like no other as tables of moments (the punch of the Far Fist, the throws of the harpoon, the Crescent and the moon, the Patient Hammer's slam), and `Swing` goes smoothly from one to the next, for both views. `life/Effort` is what the rest of them does meanwhile: go round with a moon,
  haul on a line or be hauled by it, point, catch, brace against a wind, scrape at the ground, reel, heave. `Arts.strains` tells it every tick what goes on; `Actor` shows it from outside, and `Puppet` down their own arms. It never turns where the player looks, nor moves them: only the body is seen to turn. `EffortTest` fails if anything in it jumps.
- **Squatting and in the air.** `Actor.works` says how much of somebody is at a blow, a bow, a brace or an effort, and `Actor.crouches` goes from the idle squat to one knee with a straight back by that much;
  `Actor.counters` has the legs go against the upper body in the air. A landing and a blow that both go down add up to no more than the ground allows (`Actor.levels`). `Puppet.clears` holds
  a thing up whose lowest corner would be in the ground. `Swing.aloft` keeps the Patient Hammer up until there is ground. What flies out of a hand or hangs from it asks `User.hand` where that is: as it was last drawn, and moved on with them each tick (`Arts.tick`). `PosturesTest` puts everything that can be held, swung or done through seven postures
  and fails if they or what they hold go into the ground, if they get up for it, or if a joint jumps: a new weapon or effort is in it by itself.
- **Slowed time** (`Pace`). Whatever moves asks how fast time goes for it there: people, creatures, shots, rubble, loose things, falling pieces and the player. With nothing about that slows it, that is one look at an empty list.
- **Bodies.** `life/Growths` is what an augment looks like as it grows, on the parts that move with the body; what moves by itself (a tail, spare hands, blades that fold out, wings) is a figure of its own in `life/Extras*`, laid between places that move by `ExtrasRig`. `life/Pairs*` is what grows where two of them meet: looks only.
- **Models.** `life/Relics` has them all, in 1/48 blocks. `./gradlew models -Ponly=word,...` draws sheets of them in a few seconds, without the game ([`checking.md`](checking.md)). `Things.of(Item)` picks the figure by what state a thing is in (lit, bare, open, how grown). The growths of the body are parts of `Delver`, made anew at each of their 16 steps.
- `ArtsTest`, `HandyTest`, `AroundTest`, `GrownTest` press the buttons on a floor of stone high over the town (`play/Floor`), `SliceTest` cuts, and `KindsCompleteTest` fails and names whichever thing has no model, page, price, rarity, place to be found or use.

### Rock that turns to glass (`render/GlassRock`)

While a Rock-sight Lantern burns near (`play/Rocksight`), the rock within its ten blocks is drawn as glass. Nothing is meshed anew, and without a lantern nothing of this runs: only its shaders are made, with all the others. With one it took about 1 ms of the main thread and 1 to 3 ms of the card at 1080p (a rough measure on the desktop, on 2026-12-25, with other work going on).

1. The scene is drawn as always, and its depth is copied.
2. A second picture is taken of what lies right behind that, near the lanterns only: the chunks they reach, seen or not, since the walk through the caves leaves out what a wall hides, and figures and finds. The same shaders do it
   with `PEEL` defined: whatever isn't behind the first picture is left out, and the lantern's light goes through rock.
3. The rock's faces are drawn once more over themselves. Each pixel goes on into the rock through a box of 32³ blocks round the lantern (a texture of what each block is, sent again only when
   something in it changed) and sees whether it comes out: into a hollow, water, lava, or something that isn't rock. If it does, it shows the second picture, or the water or lava, and a little of the face. If it doesn't, the face stays, with the edges of blocks
   and specks in it. The further from the lantern, the more of the quarter cubes are plain rock.

It is one layer deep: behind a second wall one sees that wall. Distant terrain and plants aren't in it. Grass, moss, vines and what is built stay as they are.

## Distant terrain (`world/lod`, `render/LodMeshes`)

Coarse copies of the world let the player see the whole shaft and wide layers, out to
8,192 blocks, without loading them at full detail.

- **Rings**: level L is made of 32³ chunks whose voxels are 2^L blocks wide (L = 1..5).
  Each level covers 8 of its own chunks across and 5 vertically around the player, so each
  ring is twice as far as the one inside it. A level-L chunk is exactly 2 × 2 × 2 level L−1
  chunks. Level 1 always reaches at least two of its chunks past the near render range.
- **Holes**: a coarse chunk whose eight children all lie inside the finer region is not
  loaded. The mesh is built in eight 16³ octants, and an octant is skipped at draw time once
  the finer level has displayed that space (`LodMeshes.isDisplayed`, recursive down to the
  near chunks). Coarse terrain therefore fills gaps while finer terrain streams in.
- **Fading swaps**: finer terrain doesn't replace coarse terrain in one frame. For 0.6 s
  (`WorldRenderer.FADE_SECONDS`) the finer mesh shows a growing share of pixels and the coarse
  octant the rest, by a fixed per-pixel threshold (interleaved gradient noise), so together they
  cover the surface every frame. A near or coarse chunk fades in when it first gets geometry; a
  coarse octant fades out when it was drawn one frame and finer terrain covers it the next
  (`LodMeshes` tracks each chunk's drawn octants); an unloaded chunk that was on screen fades
  out before its memory is freed. Fading meshes are drawn after the others with a second
  program (`WorldShaders.FRAGMENT_FADE`), since a shader that can discard loses the early depth
  test. Captures turn fades off (`setFades`), so no picture catches one halfway.
  The other way round fades too: a coarse octant fades in when the finer terrain under it stops
  drawing, while that fades out.
- **Hand-over, never a gap**: moving shifts every region, and nothing leaves before what takes
  over has arrived. A chunk (near or coarse) outside its level's region keeps drawing until the
  coarser chunk over it is built and uploaded, then the two cross-fade
  (`LodMeshes.draws`, `WorldRenderer.trackRegion`); a near chunk coming back into range fades in
  over the coarse octant. To make that coarser chunk usually be there already, the rim of each
  hole is loaded too though finer terrain covers it (`LodLayout.HOLE_RIM`, 3 of the finer
  level's chunks deep), and `LodStreamer` unloads a chunk past its margin only once the coarser
  one is built (or a further 3 chunks on). A coarse chunk in its unload margin no longer draws
  over the next coarser level, which made the two flicker against each other.
- **Sampling** (each `LayerGenerator.sample`): one point per coarse voxel, straight from the
  generator's rules, not from full chunks. Small detail is left out, but
  not what a scene is made of, such as hanging vines
  ([how](world_generation.md#distant-terrain-sampling)). What makes a place what it is stays,
  a voxel thick if need be, up to 8-block voxels: the island's and the gardens' trees, the Drain's streams
  and sheets, the Boiler's falling ring and hot pools.
- **Meshing**: `GreedyMesher.meshOctants()` in coarse mode: no ambient occlusion, and every
  solid block counts as opaque, so see-through blocks buried in rock (vines) emit no faces.
  Chunks that are all air or all solid get an empty mesh and no GPU memory.
- **Seams** (`GreedyMesher` borders; cloud's are closed like rock's): where two levels meet they disagree. Surfaces sit up to a
  coarse voxel apart, and coarse levels leave small caves out, so a near cave can run
  straight into coarse rock. Each level hides faces against its own data, so without help you
  would see through the rock at the join. So each chunk, near or coarse, is meshed together
  with the next coarser level's voxels just around it (`ProceduralGenerator.sampleCoarser`,
  18³ voxels; for a distant chunk the middle of `sampleAround`'s), and gets a **border** for each of its six sides:
  - a *lid* where the chunk has rock and the coarser level open space: the rock's face, which
    the chunk's own neighbour data would hide;
  - a *cap* where the chunk has open space and the coarser level rock on both sides of the border:
    the coarser rock's face, looking into the chunk. Where the coarser level is open on the chunk's
    side it draws that face itself, and gets no cap: two faces in one plane, one fully lit and one
    dark, flickered over a distant cave's mouth whenever the view turned.

  Water standing higher on one side than on the other gets the same, but only on the four sides: a sheet lying on
  its surface would pass for its bed, and the shader would draw the lake as foam.

  Borders are stored after the chunk's other opaque quads, side by side, and a side's border is
  drawn only when the coarser level is what is drawn beyond that side (`WorldRenderer`
  `distantSides`, `LodMeshes.coarserSides`). All-air near chunks are meshed too, since they can
  need caps. The coarsest level has no borders. Cost: about 5% more near quads, about 1 ms more
  per chunk to build (mostly the extra sample), and distant meshes as before.
- **Jobs**: the shared `JobSystem`, priority (distance in that level's chunks)² · 2 + 3, so
  near chunks win. At most `4 × workers` are in flight.
- **Edits** are laid over a chunk's samples (`world/edit/DistantEdits`), and chunks with new ones are
  rebuilt every 240 frames; see [`regrowth.md`](regrowth.md#edits-worldedits).
- **Depth**: `SceneTarget` renders with a 32-bit float depth buffer, `glClipControl(0..1)`
  and a reversed infinite projection (depth test GEQUAL, cleared to 0). Precision is
  near-uniform from 0.1 blocks to 8 km. The frustum still comes from a normal projection.
  Without `glClipControl` it falls back to the standard depth range.
- **Haze** (`Atmosphere`, `WorldShaders`): fog = max(1 − exp(−d / visibility),
  smoothstep(0.80 · reach, 0.98 · reach, d)). Visibility is set per layer (9,000 blocks at the
  surface, a few hundred in the Throat), so the shape of the abyss stays readable and only the very
  end of the range fades out.

## Physics and the player (`entity/Body`, `entity/Player`)

- A `Body` is anything with weight: an AABB whose position (the centre of its bottom) is in
  doubles, pulled down by gravity (30 blocks/s², terminal 70) and stopped by the world. A body
  nothing steers slides to a stop once it lands. The player is one, 0.6 × 1.8 × 0.6 with eyes at
  1.62; each model put down is another.
- Movement is resolved per axis (Y, X, Z) against every solid block the box sweeps through, and
  every solid cube of a fine block: the player stands on a quarter-block root and walks up a
  quarter step. The targeted block (`BlockRaycast`) is a fine block only where the ray meets one
  of its cubes.
  Unloaded chunks count as solid, and the body freezes while its surrounding chunks are
  missing, so the player never falls out of the world while terrain streams in.
- Modes: walking (gravity, jump 8.6, about 1.2 blocks; Ctrl crouches), flying (no gravity; Space up, Ctrl down)
  and noclip (N, flying through blocks). F switches
  between flying and walking, and walking turns noclip off, so gravity and collision both apply.
  The game starts flying. Alt and the mouse wheel set the flying speed while flying or in noclip, a
  quarter per notch from 14 blocks/s, between 1 and 3,000 (`/speed n` for an exact one); Shift flies 4.3 times as fast, up to 5,000.
  A colliding player faster than 20 blocks/s looks 0.07 seconds ahead and slows down before chunks that
  aren't loaded (`Body.brakeBeforeUnloaded`), then speeds up again as they arrive.
- Crouching (`Player.low`, 0 to 1): the body is 1.2 blocks high instead of 1.8 and the eyes 1.04, less than half as fast, and steps are heard from about
  3 blocks. Under a low roof they stay down when Ctrl is let go. Whatever looks at a player asks how high they are now (`Visitor.height`, `Quarry.height`).
- Rolling: a double tap of Space (`DoubleTap`, within 0.3 s) rolls the way they are moving, or forward, some 4 blocks in 0.62 s. From 0.03 to 0.36 s
  nothing that strikes touches them (`Player.untouchable`; `Town.hurt` and `Prey.struck` ask it). The hop of the first tap turns into the roll. It costs breath
  (`Numbers.ROLL_BREATH`), and the third in a row, or one out of breath, is a stumble of 0.85 s that protects from nothing. In first person the view dips and nods.
- In water (`Swimming`) the player floats with the head out and swims (Space up, Ctrl down), carried
  by Oceania's current on its moving surface; see [`water.md`](water.md#swimming-entityswimming).
  It stands on Oceania's driftwood and rides them (`Riding`: the log's speed is its speed at
  rest, it settles onto the log's top after moving, and it is pushed out of their sides;
  [`water.md`](water.md#standing-on-a-log)), and the wind of the breath ([`air.md`](air.md#bodies-in-the-wind)) and the eruption's blast carry it
  up the Throat and the steam columns ([`water.md`](water.md#steam-and-mist-rendersteamrenderer)).
- Walking, the player keeps a stride (`stridePhase`, one cycle per two steps,
  advanced by the ground they cover themselves, not by what carries them, and `strideAmount`, 0 standing, 1 walking, up to 1.5
  sprinting, easing in and out). A step is longer the faster they go (`Stride.length`: about 1.3 blocks at a walk, 1.8 at a sprint),
  and footsteps are heard by it. Going down a step doesn't break it. The first-person camera bobs with it: down up to 6 cm between
  steps and 3.5 cm to each side (`bobUp`, `bobSide`; `/bob off` turns it off). A landing faster
  than 5 blocks/s dips the eyes through `stepOffset` (up to 0.35) and they spring back.
- Third person (F5 or `/third`) is seen with `CameraRig`, three parts that hang from one another:
  - The **pivot** follows the player 0.48 blocks over their eyes, so their head is under the middle of the screen and not on it. It
    trails a little (it closes at 18 a second: 0.4 blocks at a sprint, never more than 0.6, none while flying), the same at any
    frame rate. Its height is held level through jumps (`CameraHeight`): in the air it keeps the height the feet left the ground at,
    following only a fall below it or a rise of more than 2.5 blocks, and on the ground, in water or riding a log it eases to the feet
    at 10 a second (steps up glide; the landing dip is first person only). A camera tied to the feet rose and fell with every hop,
    which looking down read as a zoom on each landing. Rock over the head keeps the pivot down.
  - The **boom** (`CameraBoom`) goes 6 blocks back along the look, or as far as the mouse wheel has set it, from 2 to 12 (`CameraRig.zoom`). In past the nearest is first person, and out from there third. A 0.3-block box is swept out along it in 5 cm steps and stops before
    it would overlap a solid block, a solid cube of a fine block or an unloaded chunk (`Body.overlapsSolid`), so the view doesn't
    clip into rock beside the line of sight either. Rock coming between pulls the camera in at once; once it clears, the camera eases
    back out. With the eyes in rock (noclip) the boom stays full length.
  - The **camera** stands at its end and looks along it. The view is 60° high, widening to 70° at a sprint, in a long fall or flying
    fast (`CameraRig.speed`; not at a walk or in a jump). In first person it is always 75° (`Camera.FOV`).
- In third person the body turns the way it goes (`Player.facing`, eased at 12 a second, the short way round) and stays as it stopped, even with its
  face to the camera; the keys go by the camera's yaw, never its pitch. The head follows the look up to 60° to either side.
  Whatever they do with their hands or a power turns the body to what they aim at for as long as it takes (`Player.faceAim`). In first person the body faces the look.
- What they aim at in third person is what is under the middle of the screen (`CameraRig.aim`). The ray for that starts beside the player, so nothing between
  the camera and them is in the way, and from the eyes everything then goes towards what it meets (`Player.aimYaw`, `aimPitch`). Use those, not `yaw` and
  `pitch`, for anything the player does to something.
- Closer to the camera than 1.5 blocks the player's figure fades, and at 0.6 it is gone (`Stage.fade`): a screen door of holes, drawn with a program of its own
  because a shader that discards loses the early depth test. The shadow stays whole.
- What the player looks like in third person, and their arms in first, is a figure like any other in `life/`, posed by what they are
  doing (`Puppet`; [above](#things-and-hands-item-play)).
- **Gliding is flight** (`entity/Wings`): weight, a lift that only turns the way one goes, and drag, from the velocity one opens the membrane with. The look is where the nose points. It leans back no further than carries, but looked up steeply it stands across the air and brakes. Air going down counts for a third,
  so that the in-breath's speed is kept. The other delvers fly by the same rules (`delve/Feet.glides`), folding and opening to keep to their line.
  A spread wing flares by itself on coming down or against rock: up to 14 blocks a second come off the blow (`Player.flared`), half as much from a young one, and it fades within 0.7 s of folding it.
  The path never goes past straight down or up, or the heading would turn about every tick.
- What artifacts let a body do besides (glide, cling, climb a rope, stream through a wall) is set in `Gifts` before each tick by whoever keeps the
  player's things; `Player` only moves by it.
- Walking into a one-block step lifts the body onto it (the move is retried one block higher,
  then settled back down), so slopes and ramps need no jumping. `stepOffset` lowers the camera by
  the lift and eases it back over about a tenth of a second.

## Rules

1. Only the main thread touches `World`, `ChunkStreamer` and GL. Workers get immutable inputs
   (chunk references) and return new objects.
2. `Chunk` blocks are written only on the main thread, through `World.setBlock`, which
   notifies the streamer.
3. Anything that is per-frame and bounded by the number of chunks must not allocate per chunk.
4. New tunables go into `WorldConstants` (engine) or the class that owns them, not inline.
5. Measure before and after with `./gradlew bench` and `./gradlew run --args=--flythrough`.
   Check rendering changes with `./gradlew captureViews -Pbaseline=DIR` against pictures from
   before the change ([`checking.md`](checking.md)).
