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
Processor use after: 3.7 to 5.6 cores. Not looked at yet: how the terrain beside the way looks at such speeds, where
distant terrain stands in for near chunks.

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

## Open work

- **Slow frames since Java 27**: find where the 11–12 frames over 16.7 ms come from (F3 overlay
  scopes, GC logs).
- **Mesh size in deep layers**: greedy merging gains little in noisy, mixed-material caves
  (~3,500 quads per chunk, ~400 MB of GPU memory at depth). Options: drop per-block material
  jitter where it doesn't show, or stop AO from blocking merges.
- **Hidden faces in near chunks**: vine and crystal faces against solid rock are still drawn;
  hide them, or stop generating buried vines.
- **Lighting** (roadmap Phase 1): shadows in the shaft's light (light
  comes from no direction in particular: openness darkens caves and closed pockets, but the
  underside of a wide overhang is lit like its top). Openness costs ~1.7 ms a chunk to mesh in
  the shaft; it could be computed on a coarser grid.
- **Caves in distant terrain**: coarse levels drop them, so from −3,800 to −4,400 a slab around
  the axis is 5% open from afar versus 37% up close. The shaft stays open at every level.
- **Vegetation**: when plants get their own models, draw them instanced, separate from chunk
  meshes, so they don't bloat meshes or slow remeshing.
