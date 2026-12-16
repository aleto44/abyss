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

## Open work

- **Slow frames since Java 27**: find where the 11–12 frames over 16.7 ms come from (F3 overlay
  scopes, GC logs).
- **Mesh size in deep layers**: greedy merging gains little in noisy, mixed-material caves
  (~3,500 quads per chunk, ~400 MB of GPU memory at depth). Options: drop per-block material
  jitter where it doesn't show, or stop AO from blocking merges.
- **Hidden faces in near chunks**: vine and crystal faces against solid rock are still drawn;
  hide them, or stop generating buried vines.
- **Lighting** (roadmap Phase 1): emissive blocks and light that falls with depth.
- **Player edits in distant terrain**: rebuild the coarse chunks that contain an edit.
- **Caves in distant terrain**: coarse levels drop them, so from −3,800 to −4,400 a slab around
  the axis is 5% open from afar versus 37% up close. The shaft stays open at every level.
- **Vegetation**: when plants get their own models, draw them instanced, separate from chunk
  meshes, so they don't bloat meshes or slow remeshing.
