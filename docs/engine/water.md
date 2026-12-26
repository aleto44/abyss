# Water

How water works now, and the plan for the rest of it. Water is **generated, not simulated**:
the generator places it, and it stays where it was put. Flowing water comes later (below).

## Kinds of water

| Block | What it is | Drawn as |
|---|---|---|
| `SEA` | The open sea around the island, below y = 0 | No faces: `render/OceanRenderer` draws one animated plane a tenth of a block under sea level (waves, reflection, depth colour, foam). Exactly at sea level it flickered through the shore rocks and beaches whose tops are level with the sea; now those are dry, with foam at their edges |
| `WATER` | Still water at any height: streams on ledges and in the Drain, pools, Oceania's sea | See-through faces where it meets air, with a slow ripple on top (`WorldShaders`). The top is a smooth surface, see below |
| `BRINE` | Oceania's hot, heavy brine under its fresh water | See-through faces, including where it meets `WATER`, so diving you hit a second surface; not in `VoxelType.isWater` for that reason |
| `FALLING_WATER` | Water falling through the air: the Drain's and Boiler's sheets | See-through faces with streaks running down them, thick and thin, at two speeds |
| `WATERFALL` | The pit's waterfall sheets and rapids | No faces: `render/WaterfallRenderer` draws each as one curved body of water, and `render/SprayRenderer` its spray and mist |

- No faces are drawn between two kinds of water (`VoxelType.isWater`), so a stream runs into its
  waterfall, and a waterfall into its pool, without a seam.
- Water is not solid: the player falls through it (no swimming yet), and it can't be targeted
  for mining. With the camera in `SEA`, `WATER` or `BRINE`, the underwater haze takes over; a
  waterfall's thin sheet doesn't count.
- Moving water runs on the world's clock (`world/air/Air`, see [`air.md`](air.md)), held still
  for captured views so they compare run to run.
- Distant terrain keeps the Drain's streams and sheets and the Boiler's falling ring and pools
  up to 8-block voxels too, a voxel thick, so they don't appear only as you come near.
- The pit's waterfalls aren't in distant terrain at all: their sheets are drawn whole, near
  and far. The island's streams, ponds and pools are: a coarse voxel's ground is water when enough
  of its columns are (`Hydrology.streamsAt`), so a stream seen from across the pit is there when
  you reach it, if a little wider than it is.

## Smooth surfaces (`world/mesh/GreedyMesher`)

Water's top is not drawn in block steps. Each top face's four corners are lifted or lowered, in
quarter blocks (the vertex's lift byte, see `ChunkMeshData`), to the average surface height of
the columns that meet there:

- A column's surface is found by searching up through its water (or down through air onto water
  below). Columns are only averaged together when their surfaces are within 2 blocks
  (`WATER_STEP`) of each other, so a pond beside a cliff doesn't sag towards the cliff top.
- Where a stream steps down by 1–2 blocks the step's side face is dropped: the top slopes down
  over it instead.
- Chunks look into their neighbours, so the surface joins across chunk edges. Distant terrain
  only sees its own bordered buffer and guesses past it (the water goes on level).
- A corner is never more than three quarters of a block under the highest column joined there: that
  water may be one deep, and any lower its bed would stick out. The lower water rises to meet it.
- Water across the corner of a wall, with ground on both sides of that corner, is other water and
  doesn't count: two pools with a wall one block thick between them each stay level.
- A block of small cubes that stands in water all through, no cube of it air, counts as that water
  (`FineBlocks.water`), so a pool runs on round a post. Against a block of small cubes water has a
  face only if, cube by cube, some of it has open space against it, so none shows on the outside of
  a thin wall that holds it in. The water in a block that also has air in it isn't drawn.
- A sloped top's normal comes from the surface's own slope in the fragment shader.

## Seeing into water (`WorldShaders`, `SceneTarget`)

Before the see-through pass, the scene drawn so far is copied, its colour and its depth
(`SceneTarget.copyColor`, `copyDepth`). A `WATER` top face seen from above then draws that scene
itself, opaque, instead of being blended over it:

- **Depth**: from the copy, how many blocks of water lie between the surface and what is behind
  it, along the view.
- **Refraction**: what is behind is read a little off to the side, bent by moving ripples and
  the surface's slope, more in deeper water and less far away. Where the bent look would land
  on something in front of the water it isn't bent.
- **Tint**: what is behind loses red first, then green, the deeper it lies, and the water's own
  colour covers more of it with depth and at grazing angles.
  Only the light from under the water is tinted, not the haze in front of it, so far streams fade
  into the haze with the ground.
- **Light on the bed**: in shallow sunlit water (a fraction of a block to about six deep) a net of
  bright lines wanders over the bed, worked out where the view meets the bed, in the terrain's
  sixteenth-block texels.
- **Foam**: where the water is under about a third of a block deep (against a shore, over the
  lip of a step), white foam in the terrain's sixteenth-block texels, breaking up further out
  and fizzing slowly.
- Side faces, and the surface seen from below, keep the old blending: what is behind them is
  often open air, not water.
- Without the scene target (no reversed depth) there are no copies and water blends as before.

## Waterfalls, rapids and spray (`render/WaterfallRenderer`, `render/SprayRenderer`)

The renderer reads the same sheets the generator fills (`world/gen/island/Waterfalls`, a public
view of `IslandWater`), so what is drawn is where the water is. The falls come first in the list,
then the rapids: every step of 3 to 6 blocks, as a short sheet.

- **One closed body of water** per sheet: a back, two sides and a front, up to 72 rows bunched towards
  the lip. It starts 1.5 blocks upstream, level on the stream, runs out past the ground under the
  lip (`Sheet.lead`) and only then bends down, a thin skin at first that swells to at most about its
  own width. No other block or face is drawn where it falls: glassy `FALLING_WATER` columns
  beside a ribbon that began in mid-air is what used to make falls look broken.
- **Its pattern** is in sixteenths of a block, like the terrain's faces, in seven flat tones from
  the stream's blue to white. Streaks run down on the square root of the drop (as a falling body's
  time goes), so they stretch and speed up. It is whiter lower down, at its ragged sides and where
  it lands. Grain finer than a pixel gives way to its mean, so far falls don't shimmer.
- **Foam** churns on the pool where a sheet lands, a patch on the water's surface.
- **Fraying**: a sheet that never lands tears into strands, the strands into clots, and the clots into
  nothing, over a stretch of its own (`Sheet.left(y)`: how much is left at a height). Where it ends is up
  to its water; see "Over the edge" below.
- **Spray**: tiny voxel cubes, instanced and flat-shaded, shrinking away at the end of their
  lives (every effect in the game is in this style). Where a fall lands, droplets are thrown up and
  out, harder for a longer fall (a 7-block one hardly lifts any), fall back and drift off downwind;
  where one frays, mist sinks and blows away all along the thinning stretch, in slow fat drops where the
  Hanging Gardens' gravity is weak. A cube is a tenth or two of a block close by and is
  drawn up to 3.5 times bigger with distance, so spray still shows across the pit. Each cube's
  place is a formula of its seed and the world's clock, so a held time gives the same picture. The
  wind is read once a frame at each fall near the camera. Rapids have foam but no spray, and
  neither do the shortest falls past the 256 tallest.
- Both are skipped when their bounding box is out of view.

## Where water is: drainage (`world/gen/island/IslandWater`)

The island's water comes from rain, worked out once per seed (about a second) from the island
without water:

- **Grids**: the town slope round the pit, in 4-block cells out to the crest (it falls towards
  the pit's lip), and each ledge level in the pit, in cells about 3 blocks round and out from the
  wall (ledge tops fall gently towards their edge). Heights come straight from `IslandShape`.
- **Flow** (Priority-Flood+ε): from where water leaves a grid (the pit, the sea, the crest, a
  ledge's edge), the lowest cell next to what is known is taken in next, so each hollow fills to
  the height it overflows at. Every cell drains to the cell that took it in; rain is added up
  down that tree.
- **Vales** (`Vales`, part of `IslandShape`'s ground): left to itself the town slope is an even ramp, and
  its rain ran down it in some 45 streams side by side. So 4 to 8 vales, up to 22 blocks deep and 190 to a side, gather it:
  one beside the head of each staircase (200 blocks along the lip, clear of the town's plot and of the lifts) and in most gaps
  between those another. In each a lake lies on a bench a third to half of the way up, 70 to 110 blocks across one way and
  more the other, and in about half a smaller tarn under the crater wall runs down into it. The bench is mostly cut into the slope,
  with a low rim that has a gap where the vale goes on down.
- **Lakes**: on the town slope, hollows at least 2 blocks deep and 100 cells big that a stream's worth of rain
  runs into (each vale's basins have a spring for that); the water stands level with the overflow. Everything smaller stays
  dry. No other water stands on the slope: no puddles.
  - Their surfaces are at multiples of 8, where voxels of up to 8 blocks have their tops too, so no step shows across
    a lake where one voxel size meets the next. A basin is slid along its vale to where such a height fits.
- **Streams**: below the lakes, and below where falls land and one in four of the grottos in the pit, wherever 60,000 blocks²
  of rain drain through; wider for more (up to 14 blocks). Their course is the grid's, with the corners eased out. So every
  stream on the slope comes out of a lake, and reaches the lip as one fall. Rain elsewhere isn't drawn.
  - **The water is level from bank to bank** and only ever steps down on its way. The ground is made
    to fit it (`Builder.dig`): cut with sloping banks where it stands higher, built up under the water
    and along its edge where it is lower. Cliffs are left standing. No tree grows on what was changed.
- **Over the edge** (`Builder.cascade`): the water is followed out from its lip towards the axis,
  block by block. It cuts through a rim that hangs over, goes down steps as rapids
  (short sheets where it drops 3 to 6 blocks), and falls as a sheet wherever it has 7 blocks or
  more. Scraps of overhang just past a lip are cleared out of its way (`clearPath`). Under each sheet is a pool, and it goes on from there until it reaches a ledge (whose
  streams it joins), a floating island, or nothing. Lips side by side join into one.
- **Where a fall ends** (`Builder.dissipate`): one that lands on nothing gives out after a distance that
  grows with the square root of its water, with a random part of its own: up in the pit after 230 blocks and
  more, and past the island's floor (−1,500) anywhere from about 90 to a few hundred blocks into the
  Hanging Gardens, where weak gravity lets the water come apart. No two end level. On seed 42 the
  funnel's falls end between −1,505 and −2,013. They fall through the gardens' generator as well
  (`Waterfalls.stamp`), and one that meets a floating island lands on it and goes no further.
- **Sheets** leave the lip exactly as wide as the stream, arc out up to 9 blocks, thicken from 2.5 to 6
  blocks and widen by up to 7 on each side.
- **Springs**: only at one in four of the grottos at the back of the ledges, each as much as a stream needs.
- Seed 42: 10 lakes, 160 waterfalls (15 of them from the town slope), 185 rapids, 32 springs, about 90,000 stream blocks.
  Twelve seeds: 10 to 16 lakes, 150 to 233 waterfalls. A map of any seed's: `./gradlew sites -Pseeds=N -Ponly=water`.
- Kept as runs of blocks per chunk column, stamped in after the ground and trees.

Check them with the `lake-*` and `waterfall-*` capture views, which go wherever the seed has its water. `IslandWaterTest`
checks that there are few lakes, one in every basin, that every stream on the slope is joined to one, that hardly
any water near a lip stands with its side bare, and that streams show in distant terrain.

## Oceania's sea (`world/water/OceaniaSea`, `render/OceaniaRenderer`)

Oceania's surface is a formula of position and world time (`OceaniaSea`), written once in Java
for the game and once as GLSL (`OceaniaSea.GLSL`, built from the same numbers) for drawing:

- **Waves**: five Gerstner waves, 23 to 150 blocks long, from one prevailing direction give or
  take. Their height follows the wind over the sea (`strength`), from a gentle swell to about
  1.5 blocks. They die away towards the whirlpool. The sea state is one for the whole sea at a
  time, from the wind's mean speed around a ring over the open water, never from where it is
  asked: the sea drawn, a swimmer and the logs drawn and stood on all see the same water.
- **The funnel**: `VORTEX / r²` below the sea, reaching the bed at the Drain's edge (48). As an
  eruption nears (`Breath.warning`) it is a fifth shallower and turns at a third of the speed.
- **The tide**: ±6 blocks with each breath, highest just after the eruption (0.08 of the cycle), lowest half a cycle later. At low tide the
  [islands](world_generation.md#the-seas-bed-and-its-islands-worldgendomeseabed) stand dry and the beach is wide.
- **The tide's stream**: what the tide takes away has to go somewhere, so on the ebb the sea runs in to the whirlpool and on the flood out from
  it, as fast as the water that has to pass there asks (`stream`), up to 8 blocks a second. Whatever floats is carried in and out with it and is back where
  it was a cycle later (`drifted`, `rested`).
- **Currents**: the stream, and the whirlpool's swirl, counter-clockwise from above like the air in its core,
  `400 / r` blocks a second up to 6. Under the surface it is weaker, and deep down the water goes the other way (`under`): a diver can
  swim home against the ebb.
- **Foam lines**: 21 long, wandering lines out from the whirlpool, where the streams run together. Foam and driftwood gather in them, and they show which way
  the sea runs.
- **The surge**: nine seconds into an eruption a ring of swell leaves the whirlpool and runs outwards at 30 blocks a second, some six blocks high close in and
  gone after 135 s (`surge`). It lifts and shoves swimmers and logs.
- **What the Old One takes along** (`Wash`, worked out in `mob/Tow`): a formula of the clock too, for a body that swims 1.3 blocks
  a second. Its bow pushes water ahead and aside, and the water comes in again behind it. Along its sides, some 20 blocks out, the
  water goes with it, nearly as fast as it does close by. Behind its tail that becomes a stream that follows it, wider and slower
  the further back, with an eddy to each side every 62 blocks, and gone after 640. Below, its fins throw the water up and down
  as they beat. Where the water goes with it, the whirlpool's pull and the slow drift are left out;
  the tide's stream and the surge carry it as they carry all of the sea, the Old One with it. The surface's part of it is worked out once into a map
  (`Wash.map`), which the shader reads, so what is drawn is what pulls. The height of the sea and its bed stay as they are.

The generator fills the sea up to the funnel's level, but its top four blocks (more on the
funnel's steep sides, and at least two strides in distant terrain) are `SEA`, which has no faces,
so the only surface drawn is the moving one. `OceaniaRenderer` draws it as rings round the camera
(close together near it, wide apart far off), each point lifted by the waves, tide and funnel in
the vertex shader. Per pixel there are:

- the waves' slope, plus ripples carried along by the current;
- depth from the scene's depth copy: clear and green in the shallows, dark blue deep, foam on the
  shore;
- the whirlpool's foam: seven arms wound tight, broken into dashes, turning with the water;
- the foam lines, and foam on the surge;
- along the Old One and behind it, ripples and strings of foam that go with the water it takes along;
- white caps on crests when the wind is up;
- the terrain's light and air.

From below the surface is a bright, murky ceiling. It is drawn only with the camera between the
Splinters' floor and the Drain.

## Driftwood (`world/water/Rafts`, `Drift`, `render/RaftRenderer`)

What floats fell from the forest above, long ago: limbs, trunks, and a few whole trees, grey, bare, worn round, the roots or the stubs of limbs still on. No two
kinds are alike (`Drift` grows the shapes once), and none is fresh. There are about 950 in all.

- **Where they lie**: most in the foam lines, in places so close that they jam; elsewhere the sea is open but for a stray. They keep clear of the islands and of
  one another the whole way of the tide. `Rafts` keeps a log's *resting place*, with the tide half way; where it is now is a formula of the clock (`now`).
- **Riding the swell**: a log sits in the water under it and tips along its length with the slope between its ends (`Rafts.pose`).
- **Drawn** (`RaftRenderer`) every frame out to 1,500 blocks, culled to the view: near by in quarter cubes, further off in whole blocks, from meshes shared by all logs
  of a shape. The shapes are made on a thread of their own when somebody comes near Oceania. The sea's shore foam forms round them by itself, from the depth copy.
- **Stood on** (`RaftGround`, `entity/Riding`): see below.
- **Stranded**: the same shapes lie along the beach's tide mark as terrain (`DomeGenerator.driftwood`), and hang on the brine
  ([the bed](world_generation.md#the-seas-bed-and-its-islands-worldgendomeseabed)).

Floating logs can't be mined or built on. See them in the `oceania-rafts`, `sea-line` and `sea-jam` views.

### Standing on a log

Moving ground is where games most often feel janky, so this follows the usual character-
controller practice ("based movement"):

- **One clock.** The logs are a formula of the simulation's time, which advances with the fixed
  ticks (`Air`). They are drawn at the same in-between moment as the player, so the feet
  stay on the drawn wood at any frame rate (`RidingTest`: within 0.002 blocks at 37 and 144 fps).
- **One shape.** `RaftGround` is the drawn log: the top of the quarter-block cubes, in the same
  tilt about the log's middle and at the same sea state. It looks under the body's whole
  footprint, not one point, and only where the round top is no steeper than about 49°
  (`WALKABLE`): the flanks and ends are too steep to stand on.
- **The body keeps what it stands on** (`Riding`, `MovingGround`). Before moving, the speed of
  the wood under its feet (from where that spot is now and was a tick ago) becomes its speed
  at rest. Gravity doesn't build up while standing, and it doesn't trail the log by a tick.
  After moving, it settles: onto a top within 0.6 above (stepping up, with the eyes eased as on
  blocks), staying on one that drops away by up to 0.6 while it stands, and onto one it fell
  through in the tick, so even a fall at terminal speed lands instead of passing through.
- **Leaving keeps the log's speed.** A jump adds to it, so jumping off a rising log goes higher;
  walking off a sinking one drops with it.
- **Solid sides.** A body in a log it doesn't stand on is pushed out: sideways out of a flank or
  an end, to the log's width at the body's height. Only one whose middle is under the log (a
  diver) is pushed down, so swimming into a log stops at its side and diving goes under it. Feet
  on or above the top the body could stand on there are never pushed: the quarter-cube top lies a
  little inside the round rod, and a body landing through that sliver was shoved sideways. A
  log's top stands three to six blocks above the water, too high to climb from it.

Only players ride logs; models put down don't yet (`Body.tick` has no clock).

## Swimming (`entity/Swimming`)

The player floats in water with 72 % of their height under, head out, slowed by drag:

- Space strokes up and Ctrl dives, both at 4.5 blocks a second.
- Swimming is 3.2 blocks a second, or 4.8 with sprint.
- At a bank, Space kicks out onto the ground.

In Oceania's open sea the surface is `OceaniaSea`'s, so the swimmer rides the swell they see and
the current of their depth carries them. Near the Old One they go with the water it drags (`Water.wash`): whoever floats at its side is taken along at
about half its speed, close behind its tail at about four fifths, and swimming gets them out of it. Where the tide has left an island or the beach dry, only the pools count as water. Everywhere else the surface is the top of the water blocks. A
waterfall's sheet pushes down at 9 blocks a second. The underwater view uses the same surface.

## Under water

With the camera under water, only the water lies between it and what it sees
(`WorldShaders.WATER_HAZE`, used by everything that calls `throughAir` and by the island's sea).
Things fade to 63% in 30 blocks and are gone by 120, red first; in Oceania's deep, where nothing stirs the water, in 130, and in the brine in 150 and greener
(`Atmosphere.CLEAR`, `IN_BRINE`), so that its bed can be seen from above. The haze's colour goes by the
direction looked in only, brighter up and darker down, so nothing far off leaves an outline. The
shaft's glow and the veil are left out: on top of the haze they drew the whirlpool and the logs
back in from hundreds of blocks away. It gets darker with depth, down to half the light
(`Atmosphere`), and tiny specks hang in it ([below](#steam-and-mist-rendersteamrenderer)).

## Flowing water (`world/water/WaterFlow`)

Water the world was generated with is a source that never runs dry. Open a way for it and it
flows, one step every 0.2 s, but only at blocks next to a change:

- **Down**: a block under water fills at the same level. In the open it fills as a falling
  column (`FALLING_WATER`), all the way down.
- **Sideways**: beside water that rests on something, a block fills one level lower. A source is
  8, so water runs up to seven blocks across a floor.
- **Draining**: water that lost what fed it drains away the same way.

Levels can only fall from a source, so the flow always settles, and then it costs nothing. The
levels of flowing water are kept in `WaterFlow`; what it leaves is ordinary blocks, kept like any
other edit (the game does not save edits yet). Each step looks at no more than 6,000 blocks, so a
flood can't stall a frame.

## Steam and mist (`render/SteamRenderer`)

Steam and mist are tiny voxel cubes, like the spray, each a formula of its seed and the world's
clock. The breath's eruption (`Breath`, the cycle's first twelve seconds, dying away over the
half minute after) drives them, and pushes too (below):

- **Vents**: steam off each vent tower's mouth in the Boiler (`BoilerGenerator.ventMouths`), a
  wisp most of the time and a plume in an eruption.
- **The eruption**: a column of steam boiling up out of the Boiler's pit to its ceiling.
- **The geyser**: steam up the whirlpool's air core from the Drain, turning with the whirlpool, and
  what comes out over the sea, up to about 420 blocks high (`Eruption.GEYSER_TOP`). It behaves as a
  real geyser does, only far bigger; what makes it fantastical is its size and the core's light,
  never patterns or colours of its own:
  - *spouts* of water thrown up in uneven bursts, that slow, hang, and break into spray as they fall;
  - *the slugs*: 420 masses of water, up to 400 blocks high, that come down again round the whirlpool. The ones drawn are the ones that hit (`Eruption.SLUGS`);
  - *clouds* of steam boiling off them, that swell, roll outwards over themselves and lean away on
    the wind, lit from above and in shade underneath, with the core's warm light low down inside;
  - *the surge*: spray and mist rolling out over the sea where the water comes down, far one way and
    hardly at all another;
  - *the warning*: steam seeping up out of the whirlpool, thicker and thicker, before the blast.

  Each is made of clumps of cubes that share a clump's path and timing, so they hold together as
  water and cloud. The blast starts at the Boiler and takes about 9 s to reach the sea. All of it
  is gone by 100 s into the cycle and is only drawn until then. The cubes are drawn up to about
  twice as big from far off, by the camera's distance to the axis.
- **Grit in the Throat**: tiny light and dark cubes that fly past with the breath. How far they have come is added up frame by frame, for the wind's speed changes.
- **Sea mist**: thin wisps of tiny cubes drifting low over Oceania's sea, the way the layer's wind
  blows. They lie in a 480-block tile that repeats round the camera but stays put in the world, and
  fade within a few blocks of the camera.
- **Specks in the water**: with the camera under any water, tiny motes hang in it, drifting and
  sinking slowly, in a 36-block tile like the mist's. They give open water something to move past.

The cubes are small and thin: at most a few blocks across in an eruption seen from near, a third of
a block or less in the mist. **None of them may read the wind at the camera.** A cube's drift is the
wind times its age, so every cube would shift whenever the player moved; each group reads the wind
at one fixed place instead, and the mist and the specks go by the clock alone.

Every cube is soft where it meets something: from the scene's depth copy it fades out over its
last blocks (1.5 for steam, 0.5 for mist) before whatever is behind it, so mist lying on the sea
or a shore shows no hard line.

**The push** (`world/air/Eruption`, read through `Air.push`): the same three places blow a body
upwards with the same timing. The blast leaves the bottom at the eruption's strength then and
climbs at the steam's speed (72 blocks a second in the Boiler, 96 up the geyser), so it reaches
the top seconds after it starts below and dies away the same way:

- the column: up to 28 blocks a second at the axis, less towards its edge (156 blocks out);
- the geyser: up to 90 in the whirlpool's core, enough to be thrown some 400 blocks over the sea; over its top it throws outwards at 16;
- each vent: 14 up its mouth's 2.5 blocks, a quarter of that between eruptions.

`Player` blends its velocity towards the blast's as hard as the blast holds it (3 a second at
full), so at the axis it is carried up even against gravity, and near the edge it only slows a
fall. Creatures and other delvers go the same way.

**What it does to a body** (`play/Condition`): the steam scalds, in the geyser as in the Boiler and the Drain; a slug that lands on somebody hits like falling rock
(`Eruption.strikes`, up to 46 blocks a second), within about 170 blocks of the whirlpool and for the first 50 s; and whoever was thrown up comes down again, on water or not.
The sign that it is coming is the whirlpool slowing.

Captures run at world time 10 s, inside an eruption, so the standard views show it.

## The plan

Water is three separate problems, with different tools:

| Question | How | When it runs |
|---|---|---|
| Where is water? | A drainage pass in world generation | Once per seed |
| How does it move? | Formulas of position and time, and a small simulation only where the player digs | Every frame, cheap |
| How does it look? | Its own meshes and shaders, not voxel faces | Every frame, on the GPU |

A whole-world fluid simulation is ruled out: an 11 km sea at block resolution is far too
expensive, would still look blocky drawn as cubes, and would have to be kept in step between co-op
players. A formula of world time looks the same on every machine for free.

In order:

1. **The air model and the breath's clock.** Done: [`air.md`](air.md). The whirlpool was made
   small (the Drain narrowed to 48 to match) in the same change.
2. **Drawing water.** Keep the water blocks for collision, swimming and generation, but stop
   drawing their faces:
   - smooth surfaces (done, above);
   - waterfalls as curved sheets (done, above);
   - spray and mist where a sheet lands or frays, drifting with the wind (done, above);
   - foam where water meets the shore, and refraction (done, above);
   - light patterns on the bottom of shallow water (done: in the see-through pass).
3. **The drainage pass.** Done for the island, above. Still to do: rain under the Cloud Floor's
   deck, and springs from cracks and water-bearing layers in the pit wall (only grottos so far).
4. **Oceania's surface.** Done, above, rafts riding it included.
5. **Swimming and currents.** Done, above, for the player and the rafts. Things that fall in are
   next, from the same formulas.
6. **Flowing water where the player digs.** Done, above, and saved with the world. In co-op
   the host runs it ([`../game/multiplayer.md`](../game/multiplayer.md)).
7. **Steam and mist.** Done, above, with the eruption's push. Still to do: fog that varies
   through the air for mist banks thicker than cubes can make.
