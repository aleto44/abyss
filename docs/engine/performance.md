# Performance and open engine work

Numbers measured on the Windows desktop (16 logical cores, real GPU). How to run each check:
[`checking.md`](checking.md). Add new results here, newest last, with the date.

## The engine rebuild (2026-12-15)

The first engine was a debug viewer around a generator, and it stuttered. The causes, worst first:

- About 4,700 chunks loaded (a full box, not an ellipsoid) at 256 KB each (float density plus
  enum per voxel): ~1.2 GB of heap.
- One quad per exposed face with 40-byte vertices: 500–730 KB of mesh per chunk, gigabytes
  of vertex data in total.
- A "priority" queue that was really FIFO, so flying meant waiting for stale far-away chunks.
  Up to 18 CPU-bound threads across three pools.
- Each arriving chunk remeshed itself and six neighbours, so up to 7 meshes per chunk.
- Heightmap distant terrain at 175 ms per band, leaking GL meshes; the window froze at
  startup while ~1,500 chunks loaded on the main thread.

It was rebuilt as described in [`architecture.md`](architecture.md): byte blocks with uniform
chunks, one job system with a real priority queue, greedy meshing with 8-byte vertices, a
GL 3.3 renderer with cave culling, a fixed-tick player, and coarse LOD chunks for distance.

## Results

### Near chunks only

`./gradlew bench` (10 workers), render distance 10 × 6:

| Spot (x, y, z) | Gen ms | Mesh ms | Quads/chunk | GPU KB/chunk | Stream-in from empty |
|---|---|---|---|---|---|
| (700, 160, 0) surface | 1.46 | 1.42 | 518   | 16  | 0.89 s |
| (500, -400, 0) edge   | 3.56 | 0.47 | 129   | 4   | 1.64 s |
| (300, -1900, 200)     | 1.70 | 2.14 | 2,921 | 91  | 1.36 s |
| (100, -3900, 100)     | 0.84 | 1.33 | 3,204 | 100 | 0.92 s |
| (0, -6200, 300)       | 1.38 | 1.43 | 3,696 | 116 | 1.14 s |

4,123 chunks loaded; block storage 25–127 MB (was ~1.2 GB).

Flythrough (spiral from y=150 to y=−6,900 at 140 blocks/s, vsync off): avg 0.91 ms
(~1,100 fps), p99 2.2 ms, p99.9 5.4 ms, 3 frames over 16.7 ms, none over 33 ms.

### With distant terrain

Coarse chunk cost on one thread: sampling 1–2.4 ms, meshing 0–1.4 ms. All five levels load
from empty in a few seconds. From the rim (`--pose=0,450,-1100,90,-25`): GPU world pass
0.27 ms, 786 distant chunks using 5 MB, 154k quads drawn.

Flythrough: avg 1.43 ms (~700 fps), p99 3.6 ms, p99.9 8.6 ms, 4 frames over 16.7 ms, none
over 33 ms. Distant terrain used 4–27 MB of GPU memory; near chunks (90–370 MB) dominate.

Lessons:
- Deep coarse chunks first had 20–30k quads of cave speckle; leaving out caves and adding a
  solid bias fixed it.
- Vines buried in rock in Hanging Gardens are see-through, so every buried pocket drew
  faces (390 MB at the rim). Coarse meshing now treats every solid block as opaque (5 MB).
- No ambient occlusion in coarse meshes: about 40% fewer quads, invisible at a distance.

### Java 27 upgrade (2026-12-15)

Java 27, Gradle 9.9.4, LibGDX 1.14.2, LWJGL 3.4.3. Flythrough, two runs: avg 1.35 ms
(was 1.43), p99 3.2 ms (was 3.6), max ~23 ms, but 11–12 frames over 16.7 ms (was 4). The
extra slow frames were not investigated.

### Island, sky and sea (2026-12-16)

The surface became a heightfield island (no density pass above y = −500), with a sky pass, a
sea plane and a depth copy for it. `bench`: surface chunks generate in 1.0 ms (was 1.46);
Edge chunks 2.4 ms (was 3.6). Distant island chunks sample in 1.9–2.5 ms once the columns
share one height grid per chunk (5–6 ms when each column was computed alone). Flythrough:
avg 1.40 ms (~715 fps), p99 3.3 ms, p99.9 6.5 ms, max 24 ms, 13 frames over 16.7 ms, none
over 33 ms: the same as after the Java 27 upgrade.

Then the pit was doubled to 2 km across, which put the benchmark's surface spot (700, 160, 0)
in open air; it moved to (1250, 160, 0) on the town slope (gen 0.8 ms, distant sampling
1.5–2.4 ms). Results for that spot before this point are not comparable.

### Borders where levels of detail meet (2026-12-16)

Cracks where distant terrain met finer terrain (pinholes in the pit wall, holes looking up
the shaft) were closed with borders: each chunk is meshed with the next coarser level around
it and gets lids and caps per side, drawn only where that side meets the coarser level. A first
try, skirts on every chunk edge near open space plus dark back faces, cost 15–60% more distant
quads and still left holes, so it was replaced.

`bench`, before → after: near chunks 2,921 → 3,067 quads at (300, −1900, 200) (+5%), mesh
1.8–2.7 → 2.4–2.8 ms (the extra 18³ coarse sample); distant quads unchanged, distant mesh
0.3–1.2 → 0.4–1.9 ms (all-solid coarse chunks are now sampled and meshed too, for lids);
streaming settle 0.63–1.42 → 0.71–1.49 s. Captures: distant quads and memory as before the
fix. Flythrough (the first since the pit was doubled), two runs: avg 1.54 / 1.46 ms, p99 3.8 /
3.5 ms, p99.9 6.8 / 6.4 ms, max 23 ms, 13 / 14 frames over 16.7 ms, none over 33 ms. That is
in line with the last recorded run (1.40 ms, 13 frames over 16.7 ms). One run with the skirt
version gave 1.18 ms; whether that was noise was not checked.

### Deep sea and the pit through two layers (2026-12-16)

The island now owns everything down to −1,500 (the pit with its ledges, the sea down to its bed
at −1,400), instead of the density layers from −500. `bench`: chunk generation and meshing
unchanged (0.6–2.4 ms and 0.7–2.7 ms a chunk). The streaming spot at (300, −1900, 200) settles in
1.86 s (was 1.49) and uses 167 MB of GPU memory (was 241), because the funnel above it is open
where Forest Depths used to be solid caves. Captures: distant quads up where the deep sea's flank
is in view (coast 293k → 406k, ring 267k → 320k), the same elsewhere. Flythrough: avg 1.43 ms,
p99 3.4 ms, p99.9 6.1 ms, max 24 ms, 7 frames over 16.7 ms, none over 33 ms (before: 1.46–1.54 ms
and 13–14 frames).

### Light from the shaft and the veil (2026-12-16)

Terrain below the sun is lit by the force field's light down the shaft, and fades into a veil
by vertical distance (replacing the pit gloom). A few more instructions per pixel. Flythrough:
avg 1.40 ms, p99 3.2 ms, p99.9 5.9 ms, max 27 ms, 8 frames over 16.7 ms, none over 33 ms (before:
1.43 ms, 7 frames), so no measurable cost.

### Glow in the shaft (2026-12-16)

The air in the shaft glows (8 samples along each pixel's view ray), and the light is brighter
with the camera in the shaft; then retuned for contrast (a key and fill light in the shaft,
glow only past 300 blocks). After retuning: avg 1.44 ms, p99 3.4 ms, p99.9 6.7 ms, 7 frames over
16.7 ms. Flythrough: avg 1.40 ms, p99 3.3 ms, p99.9 5.9 ms, max
25 ms, 7 frames over 16.7 ms, none over 33 ms: no measurable cost.

### Staircases and caves in the pit (2026-12-16)

The pit's ledges became four walkable staircases, with grottos and tunnels in the wall. Chunks
on the pit wall (one thread, 125 chunks each at four spots from −230 to −1,200) generate in
3.3–4.0 ms, of which the caves take 0.6–0.8 ms (2.7–3.2 ms with them switched off); `bench`
spots are away from the wall and unchanged. Flythrough: avg 1.40 ms, p99 3.3 ms, p99.9 6.0 ms,
max 22 ms, 7 frames over 16.7 ms, none over 33 ms: unchanged.

### Openness: caves dark by how closed in they are (2026-12-16)

The mesher casts 26 short rays from the open block in front of each face to find how closed
in it is, and the light is scaled by it. `bench` single-thread meshing, before → after:
(300, −1900, 200) in Hanging Gardens' shaft 2.67 → 4.27 ms, (100, −3900, 100) at Mycelium's
shaft 2.03 → 3.36 ms, the surface 1.76 → 2.06 ms; (0, −6200, 300), away from the shaft's
light, skips it (2.12 → 2.20 ms). Quads per chunk +5–10% in lit caves (darkness levels break
some merges). Streaming settles 0.1–0.2 s later in the shaft (1.83 → 2.02 s, 1.15 → 1.34 s).
Flythrough: avg 1.41 ms, p99 3.4 ms, p99.9 6.1 ms, max 24 ms, 6 frames over 16.7 ms, none over
33 ms: unchanged.

### Layer generators, per-layer checks and waterfalls (2026-12-16)

Generation now hands each layer to a `LayerGenerator`; the island and the generic lower layers
were split out unchanged (a checksum over 189 chunks and every distant level matched before and
after). Waterfalls add a one-off 0.1 s per seed to work them out, then only stamping.
`bench` now has one spot per layer; The Edge's moved from open air in the pit (nothing to
measure) to the wall at (690, −300, 650): gen 4.64 ms, mesh 3.39 ms, 283 quads per chunk,
settles in 1.53 s. Forest Depths (700, −1100, 400): gen 3.61 ms, mesh 5.87 ms, 2,114 quads,
settles in 1.62 s. Flythrough: avg 1.38 ms, p99 3.4 ms, p99.9 6.4 ms, max 22 ms, 6 frames
over 16.7 ms, none over 33 ms: unchanged.

### Textured faces, shadows, bloom and plants (2026-12-17)

Faces got per-texel patterns and bumps in the fragment shader, the key light a four-cascade
shadow map (2,048² each, near chunks into all, distant terrain into the outer two), the scene
16-bit float colour with bloom and a tone curve, and grass and moss small instanced plants within
44 blocks ([`architecture.md`](architecture.md#rendering-worldrenderer)). Flythrough: avg 1.55 ms
(~645 fps), p50 1.40, p95 2.93, p99 3.84, p99.9 6.01, max 16.5 ms, no frames over 16.7 ms. The
last run recorded before (island, sky and sea, 2026-12-16) averaged 1.40 ms, but the working tree
had changed since, so the difference isn't all this change. The flythrough spends little time
near grass, so the plants' cost on open meadows isn't in these numbers; the F3 overlay shows
the GPU time of shadows, world and post together, and how many plants are drawn. `bench` after:
near chunks mesh in 0.55–3.74 ms single-threaded; collecting plants is one pass over the chunk's
blocks. No `bench` run from just before the change exists to compare.

### Fine blocks and models (2026-12-17)

Blocks of 4 × 4 × 4 quarter-block cubes for thin and round shapes (nets, round trunks, roots up
to radius 2.5, mushrooms), merged across blocks, and turnable models of such cubes
([`architecture.md`](architecture.md#rendering-worldrenderer)); the tone curve's knee went from
0.65 to 0.9 in the same run. Flythrough: avg 1.56 ms (~641 fps), p50 1.40, p95 2.93, p99 3.80,
p99.9 5.80, max 17.8 ms, one frame over 16.7 ms: no change from the entry above. `bench`: Forest
Depths 4,040 quads a chunk, a third of them fine cubes (all its trees are round now), mesh
6–9.5 ms single-threaded (was 6); Oceania 160, 44% fine (mushrooms); the other spots are
unchanged. In captures, the forest's roots view went from 0.75 M near quads to 1.06 M, the Throat's
and the Boiler's barely moved. Rods thicker than 2.5 stay whole blocks because cubes on their
surface quadrupled the quads.

### Fading level-of-detail swaps, calmer textures, more in distant terrain (2026-12-20)

Swaps between levels of detail fade over 0.6 s with a second terrain program; texel noise fades
by a pixel's longer footprint; the gardens' trees and the Drain's and Boiler's water are in
distant terrain up to 8-block voxels. Flythrough, same machine, before: avg 1.55 / 1.63 ms,
p99 3.96 / 4.04, max 17.9 / 21.3 ms, 1 / 3 frames over 16.7 ms. After: avg 1.87 / 1.69 ms,
p99 4.46 / 4.22, max 17.4 / 17.7 ms, 1 / 1 frame over 16.7 ms. So about 0.1–0.2 ms more on
average (the fade pass's extra program switches and draws, and the added distant geometry);
worst frames unchanged. Not split up further.

### Deeper, wider lower layers (2026-12-20)

The layers below the Throat grew from 6 km to 8.9 km deep and up to 11,200 across (the Cloud
Floor 6,400 across and 2,600 high, the forest 8,000, the sea 11,200), with ~4× the trees, a few
hundred stone spires, six root tunnels and the mother tree's crown. Not measured yet: the
flythrough still stops at y = −6,900 (now inside the Splinters' ripped stone) and the bench
spots moved, so older numbers don't compare. Known costs: `RootedForest` builds in ~580 ms per seed (was ~140)
and holds ~50 MB; the test JVM's heap is raised to 2 GB for it. To do: run `bench` and the
flythrough on the desktop, and decide whether the flythrough should go on down.

### Swaps without gaps (2026-12-21)

Chunks leaving their level's region stay until the coarser chunk over them has arrived, every swap
cross-fades both ways, and the rim of each hole is loaded ahead. `./gradlew swaps` (fades on):
fast flying across the Gardens went from 4 frames with over 2 % of the picture jumping at once
(chunk-sized gaps to the sky) and a worst frame of 2.9 % to none over 0.5 % and a worst of 0.33 %;
no path has a frame over 2 %. Near chunks arrive 176+ blocks from the camera even falling at
70 blocks/s. Flythrough on the desktop, same tree, the fix switched off by a temporary flag: avg
2.10 / 2.13 ms, p99 4.43 / 4.55, max 17.7 / 20.2 ms; on: avg 2.17 / 2.17 ms, p99 4.77 / 4.88, max
18.4 / 21.7 ms; 1 frame over 16.7 ms either way. So about 0.05 ms on average for the extra coarse
chunks and hand-over bookkeeping. (Both are slower than the fading entry's numbers above because the
lower layers grew in between.)

### Growth, powers and the Throat's caves (2026-12-21)

Flythrough before / after, one run each: avg 2.52 / 2.49 ms, p99 5.42 / 5.12, max 26.9 / 22.3 ms, 2 / 2 frames
over 16.7 ms: no difference. The route has no edits on it, so what edits cost was timed alone:

- Growth stops for the frame after 2 ms: at most 3.2 ms in a frame catching up 45 days over a tunnel and
  a crater (about 1,000 blocks), where it took up to 19 ms before that limit.
- Copying a coarse chunk's edits on the main thread (`DistantEdits.patch`): 3–5 ms on average, 5.8 ms at worst, for a crater of
  216,609 blocks. Normal digging is a thousandth of that.
- Rubble falling outside the loaded world, up to 115 pieces from five blasts in the Throat, with everything else
  in the air: 0.06–0.09 ms a tick (median), 0.6–0.8 ms p99, 3–8 ms in the worst tick of 3,600, run at 12 times
  normal speed without the game round it.

Not measured: frame times while a blast's rubble is in the air.

### Far mountains shade the near ground (2026-12-21)

Every sun cascade looks 2,536 blocks towards the sun and distant terrain casts into all four, so a
mountain's shadow no longer stops 96 blocks from the camera. The standard flythrough leaves the
sun within seconds, so this was measured with its path moved to the sunlit ring (radius 1,150,
y 260 to 140, 15 s), two runs each, alternating: before avg 4.97 / 5.21 ms, p99 9.24 / 9.10;
after avg 5.57 / 5.59 ms, p99 10.30 / 9.91. So about 0.4–0.6 ms more in sunlight. Below
y ≈ −305 the sun casts nothing and nothing changed.

### Streams, ponds and cascades redone (2026-12-21)

247 waterfalls instead of 70, and streams in distant terrain. One flythrough each, before / after: avg
2.56 / 2.58 ms, p99 5.64 / 5.44, p99.9 9.19 / 7.92, max 20.3 / 19.7, frames over 16.7 ms 3 / 1: no
difference to see.

### Trees in distant terrain, waterfalls as closed sheets (2026-12-21)

The island's trees show up to 8-block voxels, and 200 rapids are drawn as sheets of their own. Captures,
distant quads before / after: `forest-ledges` 239k / 324k, `forest-funnel` 444k / 519k, `edge-ledges` 325k /
343k, `ring` 333k / 349k. Flythrough, two runs each, alternating, before: avg 2.67 / 2.89 ms, p99 5.74 / 6.10,
1 / 3 frames over 16.7 ms; after: avg 2.76 / 2.82 ms, p99 5.82 / 6.05, 6 / 0 frames: no difference beyond the
runs' own.

### Vines, trees and all else in distant terrain, falls into the gardens (2026-12-21)

Strands in distant terrain, trees up to 16-block voxels, distant grain in the shader, and falls that go on into
the Hanging Gardens. Captures, distant quads before / after: `edge-ledges` 343k / 352k, `forest-ledges`
324k / 372k, `forest-funnel` 519k / 692k, `gardens-dome` 524k / 701k, `gardens-shaft` 508k / 690k (100 / 135 MB of
GPU memory, the most of these). Flythrough, two runs each, alternating, before: avg 4.08 / 2.85 ms, p99 15.67 / 6.13;
after: avg 2.72 / 2.57 ms, p99 5.94 / 5.61, 5 / 6 frames over 16.7 ms. The first "before" run was disturbed, and
"after" had another change to clouds and shadows in it, so this shows no slowdown, not a gain. An earlier four
runs of this change alone, with tests running beside them: 2.90 / 3.00 before, 3.03 / 3.28 after.

### Darkness and cliff caves in distant terrain (2026-12-21)

2- and 4-block voxels are dark where closed in, 2-block voxels have the pit wall's caves, and the far sides of vines
are no longer shaded. Flythrough, two runs each, alternating, before: avg 2.28 / 2.39 ms, p99 6.03 / 6.25, 8 / 2 frames over
16.7 ms; after: avg 1.82 / 1.95 ms, p99 4.58 / 5.05, 0 / 1 over (that one 40.8 ms). Another copy of the game was running beside
all four. Probably the vines: nothing else in it draws less.

Building distant terrain costs more (`bench`, ms to mesh a chunk and quads a chunk, before / after): Cloud Floor 2-block voxels
3.8–5.6 / 9.5 ms and 1,360 / 1,594 quads, 4-block 4.4–6.3 / 8.5 ms and 3,682 / 4,413; Hanging Gardens 2-block 2.6–2.9 / 4.8 ms and
1,071 / 1,112. On the surface nothing measurable. With 8 shades and 8-block voxels too it was 1,685, 4,746 and 5,628 (from
4,853) quads in the Cloud Floor, for no visible gain. Loading everything near from nothing takes as long as before.

### Less CPU (2026-12-21)

Loading terrain kept up to 10 workers busy, and working out the island's water used every core. Now: 4 workers, and 4 threads
for streams; columns shared by all the chunks standing on one another (`ColumnGrid`); the shift of the rock's bands worked
out once a column, not once a block; the F3 text worked out 8 times a second, not every frame. The world is the same
block for block (hashes of 1,820 near and distant pieces on each of seeds 42 and 7).

The game in a hidden window at 144 Hz, processor cores in use on average, one run each, before / after:

| | Before | After |
|---|---|---|
| Start, before the first frame | 5.6 | 3.6 |
| First 7 s at spawn, loading | 6.5 | 4.1 |
| Flying at 14 blocks/s | 1.0 | 0.8 |
| Flying at 60 blocks/s | 4.4 | 2.8 |
| Standing still, all loaded | 0.6 | 0.6 |
| First 7 s at (260, −2300, 0) | 8.8 | 5.2 |

The workers' own CPU time for loading at spawn and for flying at 60 blocks/s fell by over 40%. Falling at 60 blocks/s from
−2,300 to −3,900, no chunk within 3 of the player was missing, before or after. Flythrough after: 4.6 cores on average, 5.3 at
most (about 10 before, from one 5 s sample), avg 2.90 ms, p99 6.27, max 10.17, none over 16.7 ms.

The price is loading from nothing in the lower layers: `bench` settles in 15.4 s in the Splinters and 11.5 s in the Cloud
Floor, 1 to 7 s elsewhere, nearest chunks first. At the flythrough's 140 blocks/s near chunks fall behind down there and
distant terrain stands in.

### Travelling fast (2026-12-21)

For delvers who cross the map in seconds: the way ahead loads first, and the player brakes before missing chunks instead of
stopping dead. Straight flights with collision, 4 workers, asked for 1,071 blocks/s; the average includes speeding up. Other
jobs ran on the machine in the "before" runs, so take them as rough:

| Route | Before: blocks/s, time frozen | After: blocks/s, time frozen |
|---|---|---|
| Down the pit | 325, 48% | 889, 0% |
| Clouds | 290 and 996, 69% and 1% | 1,044, 0% |
| Oceania | 637, 30% | 1,050, 0% |
| Splinters | 315 and 315, 54% and 58% | 988, 0% |

At 250 blocks/s the same routes and one across the pit ran at full speed, never frozen (before: up to 26% of the time).
Processor use after: 3.7 to 5.6 cores.

**Speed limits.** The brake is a safety net; a power's speed should stay below where it acts. That was 500 blocks/s at worst (the
Splinters; most dives 700, at the 200 blocks loaded up and down) until the path itself got the front of the queue
([architecture](architecture.md)). Since then, the fastest straight flight in blocks/s at which it never acts, over 4,000 blocks or
more from a standing start, through rock too, default render distance. Steps tried: 500 to 8,000; each limit held twice.
"2 workers" is what an 8-thread processor gets (`-XX:ActiveProcessorCount=8`), but on this Ryzen 7 3700X's cores, so an old PC would
do worse:

| Layer | 4 workers | 2 workers |
|---|---|---|
| Surface | 2,500 | 2,500 |
| The Edge | 5,000 | 4,000 |
| Forest Depths | 5,000 | 4,000 |
| Hanging Gardens | 5,000 | 4,000 |
| The Throat | 5,000 | 3,000 |
| Cloud Floor | 3,000 | 2,500 |
| The Splinters | 2,500 | 1,500 |
| Upside-Down Forest | 3,000 | 2,000 |
| Oceania | 3,000 | 2,500 |
| The Drain | 4,000 | 3,000 |
| The Boiler | 3,000 | 3,000 |
| The Source | 4,000 | 3,000 |
| Diving from the surface to the bottom | 2,500 | 2,500 |

Frames in these flights averaged 0.5 to 1.8 ms, worst 19 to 30 ms, with 0.1 to 0.6% over 16.7 ms; the test's own processor readings may
be behind some of those. The flythrough is unchanged: avg 1.49 ms before, 1.48 after, p99 3.43 and 3.38, none over 16.7 ms, 5.2 cores both.

What gives way instead is the picture: at 2,000 blocks/s the surroundings are distant terrain of 8 to 16 block cubes, half the size they
were before it loaded along the way too.
**Turning (2026-12-22).** The path was straight at first, so a turn swept its far end over thousands of chunks nobody reached and
the brake acted most of the time. Oceania at 2,500 blocks/s with collision, 4 workers; averages over 4 s from a standing start, which can
reach 2,330 to 2,440:

| Flight | Straight path | Following the course |
|---|---|---|
| Turning 90° a second | 998 | 2,201, with other jobs running |
| Turning 180° a second | 721 | 2,331 |
| 90° flicks of the view in 0.15 s, every 0.8 s | not measured | 2,245 to 2,314 (96 to 99% of the speed kept) |

At 3,000 there the flicks keep 95 to 96%, the rest all of it. In the Splinters, Upside-Down Forest, Forest Depths and Boiler at 2,500, and with 2 workers
at 1,500 in Oceania and the Splinters, the next chunks were late in at most 1.8% of frames. Processor use 4.4 to 6.8 cores with 4 workers, 2.7 to 4.1 with 2.
The first seconds after starting the game are worse, until Java has compiled the generators. The flythrough, with other jobs running, twice
each: avg 4.16 and 4.05 ms before, 3.63 and 3.75 after. The outer wall of Oceania is about 5,500 blocks out, two seconds away at this speed.

The wheel then went up to 3,000 blocks/s, and Shift to 5,000. In Oceania with 4 workers, turning 180° a second at 3,000 keeps all of
the speed (2,801 to 2,807 on average) and at 5,000 98 to 99%, with no chunk late. The 90° flicks at 5,000 keep 87 to 89%, with chunks late in 4 to 7% of
frames. Processor use 5.3 to 9.1 cores, highest just after starting.

### The whirlpool's eruption (2026-12-21)

GPU time of the frame (shadows, world, post) with and without the geyser's 74,800 cubes over the sea,
alternating frame by frame from a still camera, median of 300 each, on an RTX 3080 Ti. Worst of 15, 25
and 40 s into the cycle:

| Camera | 1600×900: without → with | 2560×1440: without → with |
|---|---|---|
| 640 blocks away | 0.85 → 1.04 ms | 1.54 → 1.79 ms |
| 200 blocks away | 0.81 → 1.28 ms | 1.47 → 2.35 ms |
| 70 blocks away, the cloud filling the view | 0.78 → 2.07 ms | 1.43 → 4.40 ms |
| Inside the cloud | 0.81 → 1.39 ms | 1.48 → 2.71 ms |

The cost grows with the pixels the see-through cubes cover, not with their number: up close at 1440p it
is 3 ms. If a weaker GPU needs it cheaper, draw fewer, more solid cubes near the camera. It is only drawn
from about 8 to 100 s into each 300 s cycle. Other programs were using the GPU during the run. CPU time
wasn't measured.

### The town (2026-12-21)

`bench` at the middle of the town against the empty slope at spawn, same machine, 5 × 5 × 5 chunks:

| | Slope | Town |
|---|---|---|
| Generate a chunk | 8.1 ms | 16.6 ms |
| Mesh a chunk | 2.5 ms | 13.0 ms |
| Quads a chunk | 45 | 3,576 |
| Everything near loaded from nothing | 0.86 s | 1.69 s |
| Near meshes on the GPU | 11 MB | 34 MB |

As heavy as the deep layers, over an area some 400 blocks across. The flythrough, which doesn't pass it: avg 1.46 ms,
p99 3.45 ms, max 8.25 ms, no frame over 16.7 ms. Frame times in the town itself weren't measured. Working the town out takes about 3 s
beside other work (sites 1.1, plan 1.4, building 0.9); chunks at spawn wait only for the first.

With the path and the ropeway (2026-12-22), working it out takes 1.4 s after the plan, 1.0 to 2.6 on 52 seeds, now on four
low-priority threads. Flythrough with the town switched off by a temporary flag and with it, two runs each,
alternating, on the streaming code of `4e6d2e6`: avg 1.58 / 1.59 ms without, 1.58 / 1.58 with; p99 3.84 / 3.83 and 3.83 / 3.84;
3 / 1 and 1 / 0 frames over 16.7 ms. So it costs nothing there. Frame times along the path weren't measured.

### People, ships and animals (2026-12-22)

`--flythrough=town` circles three places for 12 s each once they have loaded, `town-empty` the same with nobody there. Two runs of
each, alternating (the last column: two more after the fix below):

| | Empty: avg, p99 | Peopled: avg, p99 | After the fix: avg, p99, worst |
|---|---|---|---|
| Square | 3.08 / 3.04, 4.27 / 4.11 ms | 3.70 / 3.82, 5.35 / 5.55 ms | 3.71 / 3.72, 5.25 / 5.29, 13.4 / 13.2 ms |
| Station on the lip | 3.26 / 3.20, 4.21 / 4.17 | 3.64 / 3.69, 4.91 / 4.69 | 3.60 / 3.69, 4.71 / 4.76, 8.9 / 8.5 |
| Port | 3.03 / 3.15, 3.63 / 4.16 | 3.77 / 3.62, 4.60 / 4.50 | 3.81 / 3.81, 4.92 / 4.63, 8.4 / 6.1 |

So they cost 0.4 to 0.8 ms a frame. The first frame with everybody in it took 33 to 41 ms: some 50 figures' meshes, the machines' and all
animals near were made in it. Now the shapes are worked out on the life thread, at most 3 meshes are sent to the GPU a
frame, and one square of animals is filled a frame. The descent (`--flythrough`), before that fix: avg 1.47, p99 3.47, max 9.15 ms, no
frame over 16.7.

People appear 20 to 25 s after the game starts (three seeds, `Life` alone on a low-priority thread, nothing else running); most of it is
finding ways between their places. The town stands empty until then.

### Woods, timber, and a ropeway that stops (2026-12-22)

`--flythrough=town` with the version before (`38e1d1b`) and with this, one run each straight after the other. The game itself was open
beside it, so all of it is slower than the table above and only the difference says anything:

| | Before: avg, p99 | After: avg, p99 |
|---|---|---|
| Square | 5.33, 9.00 ms | 5.78, 10.38 ms |
| Station on the lip | 5.21, 8.42 | 5.51, 10.73 |
| Port | 5.00, 7.80 | 5.06, 8.23 |

So up to half a millisecond a frame, most of it probably the denser woods round the town. An earlier pair was thrown away: the machine was
busier during one of its runs. To be measured again on a quiet machine.

### Supply chains (2026-12-22)

80 more people, the piles between them, and six more kinds of building. `--flythrough=town` with the version before (`01a0431`) and with this, two runs
each, in the order before, after, after, before:

| | Before: avg, p99 | After: avg, p99 |
|---|---|---|
| Square | 4.80 / 4.82, 7.16 / 6.93 ms | 4.91 / 5.38, 7.18 / 9.13 ms |
| Station on the lip | 4.87 / 4.90, 8.53 / 7.37 | 4.82 / 5.20, 7.13 / 8.36 |
| Port | 4.45 / 4.77, 6.54 / 7.19 | 4.37 / 4.48, 5.99 / 6.59 |

At most half a millisecond a frame, and less than the runs differ among themselves at two of the three. 0 / 1 frames over 16.7 ms before, 3 / 1 after, none over 33.
Finding everybody's ways takes 16.7 s instead of 15.2 on seed 42, and 15.9 instead of 13.7 on 1749940626 (`Life.cast` alone, one run each).

### No loose rock at the pit (2026-12-22)

Every chunk by the pit's wall is searched for rock that hangs on nothing. `bench` with the version before (`01a0431`) and with everything
since, two runs each, in the order before, after, after, before: chunks on the Edge's wall 3.94, 3.90 / 4.14, 4.08 ms to generate, in the
town 31.4, 30.9 / 32.7, 31.9; loading round the Edge 2.58, 2.67 / 2.72, 2.65 s. The search itself is 0.08 ms: it goes through a chunk's
rock 32 blocks at a time, leaves the chunk only for pieces that do, straight away from the pit, and looks a second time only where the town
built something. Block by block and twice in every chunk it was 0.76 ms. Frame times weren't measured again.

### A few lakes instead of many ponds (2026-12-22)

Seed 42 has 10 lakes and about 90,000 stream blocks instead of 149 lakes, 90 ponds and 205,000. `bench` for the island's layers, two runs
each, alternating, before / after: chunks in the town 34.5, 35.3 / 26.0, 28.6 ms to generate, 15.8, 16.4 / 14.4, 15.0 to mesh (3,141 / 2,991
quads each); loading round the town 2.31, 2.10 / 2.76, 2.43 s; the other spots and distant terrain the same within the
runs' own spread. The town's layout changed too, so its numbers aren't the water's alone. Frame times weren't measured.

### Things, guards, crime and rebuilding (2026-12-22)

`--flythrough=town` with the version before (`99d1649`) and with this, two runs each, in the order before, after, after, before, on a quiet
machine. From here on the flythrough also draws what lies about and what the player holds, as the game does.

| | Before: avg, p99, worst | After: avg, p99, worst |
|---|---|---|
| Square | 4.80 / 4.92, 6.83 / 7.02, 19.0 / 21.3 ms | 5.08 / 5.14, 8.56 / 7.53, 20.0 / 25.8 ms |
| Station on the lip | 4.57 / 4.89, 6.25 / 6.72, 9.9 / 8.6 | 4.72 / 4.78, 6.41 / 6.12, 8.7 / 9.2 |
| Port | 4.25 / 4.28, 5.66 / 5.73, 7.5 / 8.5 | 4.36 / 4.41, 5.80 / 5.79, 19.2 / 7.8 |

At most 0.3 ms a frame. The descent (`--flythrough`), same order: avg 1.69 / 2.15 before, 1.75 / 1.74 after, no frame over 16.7 ms after.

The moment the people arrive cost one frame of 28 to 35 ms at first: the shape of each kind of thing was worked out when it was first drawn, and
the people, the town and its tables were all looked over in one tick. The shapes are now made on the life thread (`Things.all`), and the rest is
spread over a dozen ticks (`PlayMode.meet`), each part 8 ms or less.

What stays in memory once everybody is there went from 384 to 268 MB (seed 7, `Life` alone): the sawyers' day held on to every way through the town that had been
worked out. Ways looked for later, by people off their day, are let go of past 600 chunks, about 80 MB.

Not in the table: the helmets, clothes and the bag's slots, which came after it. Measured the same day on a busy machine, five runs of each version in turns:
the middle one of five was 5.9 / 6.1 / 6.3 ms before (square, station, port) and 6.9 / 7.6 / 5.8 after, but single runs of either lay anywhere from
4.8 to 11.2 ms. So nothing is settled by it; worth repeating on a quiet one.

### Shelters and abandoned places (2026-12-23)

Against the version before (`4e0926f`).

A chunk near a place builds the whole of it the first time, on its worker: 15 to 130 ms of processor time on average, by layer, and a third of a second at most.
More than half of that is bare ground, up to 23 chunks of it, in which a hollow is looked for that shows nothing to the middle of the shaft. The place is kept,
and after that such a chunk costs what it did. What a layer's spots are, and its shelter, is found once, when anything there is first asked for: 0.1 to 1 s, in
Forest Depths up to 2. `Nearby` does that in the background from the start of the game, 4 to 5 s of one thread for all layers.

In processor time, 125 chunks at each of the benchmark's spots below the pit, five worlds. Other programs were running, so it is the differences that count:

| Generating a chunk, ms | Bare ground | With places, the first time | Again |
|---|---|---|---|
| The Edge | 5.78 | 7.18 | 5.95 |
| Forest Depths | 5.55 | 6.93 | 5.68 |
| Hanging Gardens | 0.74 | 2.80 | 0.58 |
| The Throat | 2.19 | 2.45 | 2.10 |
| Cloud Floor | 5.44 | 5.68 | 5.43 |
| The Splinters | 12.14 | 12.63 | 11.78 |
| Upside-Down Forest | 1.99 | 1.85 | 1.78 |
| Oceania | 1.31 | 1.25 | 1.30 |
| The Drain | 0.39 | 0.78 | 0.45 |
| The Boiler | 5.51 | 5.73 | 5.50 |

What follows was measured earlier the same day, two runs each in turns on a quiet machine, when the places still stood in the open. Since they moved into caves
only one flight each was possible, with other programs running: avg 2.75 before and 2.39 ms after, which says no more than that nothing got much slower.

Loading round a spot from empty takes as long as before everywhere (the Cloud Floor 9.99 / 9.98 before, 10.03 / 9.97 s after), and so does meshing, though water
is now looked at cube by cube where it meets small cubes. The descent: avg 1.51 / 1.54 before, 1.53 / 1.53 ms after, p99 3.41 / 3.59 and 3.59 / 3.60, no frame
over 16.7 ms in any.

The descent doesn't stop at a shelter, so eight places were measured by themselves: standing still and looking at each once everything was loaded, 1600 x 900,
no vsync, the graphics card's part included, two runs each.

| Average frame, ms | Before | After | Worst after |
|---|---|---|---|
| The Low Lamp, outside | 2.67 / 2.85 | 2.72 / 2.77 | 3.8 |
| The Low Lamp, inside | 3.51 / 3.53 | 3.81 / 3.82 | 4.9 |
| The tethered house | 5.06 / 3.98 | 4.02 / 4.02 | 5.8 |
| A way station in the Hanging Gardens | 3.70 / 3.61 | 3.66 / 3.85 | 5.4 |
| Bracket camp | 4.52 / 4.22 | 4.62 / 4.43 | 7.7 |
| Oceania's drowned town | 3.44 / 2.44 | 2.56 / 2.54 | 3.7 |
| The Waiting Bell | 2.74 / 2.29 | 2.72 / 2.57 | 5.1 |
| The Last House | 2.05 / 2.09 | 2.62 / 2.21 | 4.4 |

About 0.3 ms more inside the Low Lamp and at the Last House; elsewhere no more than two runs of the same version differ.

In memory the 404 places of seed 42 outside Oceania take 6.4 MB of blocks and 5.9 MB of distant voxels, and no more than 300 are kept; where all the spots are
takes another 6 MB.

### Danger, bases, the leader and the knowledge book (2026-12-23)

`--flythrough=town`, four runs of the version before (`4e0926f`) and five of this, in turns. Other sessions' Java programs came and went meanwhile, and single runs show it; every run is given:

| Average, ms | Before | After |
|---|---|---|
| Square | 5.52, 5.59, 6.26, 7.23 | 5.02, 5.04, 5.11, 8.52, 9.00 |
| Station on the lip | 4.98, 5.11, 5.22, 5.33 | 4.68, 4.93, 5.10, 7.87, 8.29 |
| Port | 4.40, 4.42, 4.71, 4.86 | 4.31, 4.79, 4.92, 5.89, 6.58 |

The three undisturbed runs after are no slower than the ones before (p99 in the square 7.2 to 7.8 ms, 8.9 to 11.3 before). The two slow ones after look like the machine's doing, since the same version ran at full
speed between and after them, but how busy it was during them wasn't recorded. Worth repeating on a quiet one. The descent, one run each: 1.83 ms before, 2.00 after with the processor at 80% when it began, so that settles nothing.

The first frame that showed the town's blood relic took 39 ms or more, because its shape was worked out there. It is made on the life thread now (`Relic.all`), and the worst frame in the square is 25 ms.

The delvers' house came after that table. It was only measured on a very busy machine (an Android emulator took 12 of 16 cores, other Java programs most of the rest),
`4e0926f` and this in turns, p50 because the averages jump about. How busy it was during each run wasn't recorded:

| p50, ms | Before | With the house |
|---|---|---|
| Square | 8.68 | 8.98, 9.31, 9.96, 10.02 |
| Station on the lip | 9.12 | 9.04, 11.84, 8.69, 8.61 |
| Port | 10.82 | 7.45, 10.17, 9.99 |

One run before (a second was cut off) against three and a half after settles nothing about the town's square: worth repeating on a quiet machine. What it did find: the notices' five sheets all
went to the graphics card in the frame after they were painted, 30 ms of work. They go one a frame now, 4 to 10 ms each.

Not measured: a big base with many lamps, and several lanterns at once. The book's pages are painted on a thread of their own.

### Sound, and the floating islands' shade (2026-12-23)

Frame times against the commit before (`4e0926f`), on the desktop. Another clone was running the game most of the time, so each run watched for that,
and only those that ran undisturbed count. Milliseconds a frame:

| Flythrough | Before | After |
|---|---|---|
| Descent, first pair (average / p99 / worst) | 1.60 / 3.64 / 12.8 | 1.60 / 3.76 / 11.0 |
| Descent, second pair | 1.59 / 3.68 / 10.4 | 1.66 / 3.91 / 10.2 |
| Town: square, station, port (averages) | 5.22, 4.71, 5.07 | 5.29, 4.88, 6.02 and 5.28, 5.75, 4.40 |

At most 0.1 ms on the descent, with no frame over 16.7 ms in any of these four. In the town the difference is smaller than that between two runs of the same version.
Two undisturbed runs of the commit before are left out because something else held them up: a descent at 2.06 with frames up to 85 ms, and a town run at 9.76, 7.96, 7.15.
The descent passes the gardens in about ten seconds, too fast for their near chunks to load, so standing among the islands was not timed.

By itself, sound takes 0.013 to 0.050 ms a frame (`Soundscape.frame`, at seven places, played into memory). Its placeholders are made in 1.6 s when the game
starts, on a thread that gives way to all others. The islands' shade is 4.8 MB of GPU memory.

### How bodies move (2026-12-23)

Working out where all 316 of the town's people are and how they hold themselves, on one thread, by itself (processor time, three runs of each version side by side, medians): 0.29 to 0.34 ms a frame before (`a91a913`), 0.42 to 0.45 after.
It left 670 bytes of garbage a frame and leaves none now. In play fewer are posed, only those near enough to be drawn. Most of what it takes is sines, so `Pose.sin` is a short polynomial: with `Math.sin` it took 0.62 ms in one run and 0.34 in another.

`--flythrough=town`, in the order before, after, after, before. **The processor was at 100% throughout, with another session's work, so this settles nothing** beyond there being no large difference:

| Average (p50), ms | Before | After |
|---|---|---|
| Square | 12.52 (11.06), 10.76 (10.04) | 12.97 (11.97), 10.65 (10.20) |
| Station on the lip | 11.89 (10.43), 9.60 (9.43) | 16.35 (11.33), 9.91 (9.74) |
| Port | 15.12 (13.77), 8.23 (7.66) | 11.79 (11.46), 12.00 (10.59) |

Worth repeating on a quiet machine.

## Open work

- **Slow frames since Java 27**: find where the 11–12 frames over 16.7 ms come from (F3 overlay
  scopes, GC logs).
- **Mesh size in deep layers**: greedy merging gains little in noisy, mixed-material caves
  (~3,500 quads per chunk, ~400 MB of GPU memory at depth). Options: drop per-block material
  jitter where it doesn't show, or stop AO from blocking merges.
- **Hidden faces in near chunks**: vine and crystal faces against solid rock are still drawn;
  hide them, or stop generating buried vines.
- **Openness** costs ~1.7 ms a chunk to mesh in the shaft; it could be computed on a coarser grid.
- **Caves in distant terrain**: coarse levels drop them, so from −3,800 to −4,400 a slab around
  the axis is 5% open from afar versus 37% up close. The shaft stays open at every level.
- **Vegetation**: when plants get their own models, draw them instanced, separate from chunk
  meshes, so they don't bloat meshes or slow remeshing.
