# Engine Refactor Plan (2026-12-15)

Goal: a voxel engine that runs smoothly enough to start building gameplay on it, with
a player who can walk, fall, mine and place blocks in a streamed world that doesn't stutter.

This replaces the older planning docs where they disagree. `codebase_architecture.md` is
already out of date: it describes `LodProxy*` classes that no longer exist.

---

## 1. What was measured

A throwaway benchmark (seed 42, one thread) ran the current generator and mesher on 125-chunk
blocks at four depths:

| Location (chunk) | Gen ms/chunk | Mesh ms/chunk | Verts/chunk | VRAM/chunk |
|---|---|---|---|---|
| (15, 9, 0) sky   | 2.4 | 1.8 | 0      | 0      |
| (15, -16, 0)     | 3.5 | 3.5 | 11,900 | ~500 KB |
| (3, -60, 3)      | 2.6 | 2.3 | 15,800 | ~660 KB |
| (0, -120, 10)    | 1.3 | 1.9 | 17,400 | ~730 KB |

Distant terrain: **175 ms per macro-chunk band**, and the streamer asks for hundreds of them.

Generation speed is acceptable. The lag comes from **how much is loaded, how big the meshes
are, how many draw calls they take, and the order in which work is done.**

---

## 2. Pain points, worst first

### 2.1 Far too many chunks loaded
`NearChunkStreamer` loops over a full **box** of (2·9+1)² × (2·6+1) = **4,693 chunks**, not a
cylinder, and the "+1 shell" adds more. Each chunk holds 256 KB of voxel data, so that is
**~1.2 GB of heap** for the near field alone, plus GC churn as chunks come and go.

### 2.2 Voxel storage is 8× bigger than it needs to be
`VoxelData` stores `float[32768]` density **and** `VoxelType[32768]` enum references. The
density field is never read after generation (the mesher is blocky and only looks at types).
A `byte` per voxel is 32 KB. Chunks that are all air or all stone, the majority underground
and in the shaft, need no array at all.

### 2.3 Meshes are enormous
- One quad per exposed voxel face, no greedy merging.
- 40 bytes per vertex (float position, float normal, float RGBA color).
- Cave walls that can never be seen are fully meshed.

At 500–730 KB of VRAM per chunk and ~3,000 meshed chunks, that is **gigabytes** of vertex
data. This alone explains most of the frame drops.

### 2.4 Thousands of draw calls, with state changes on each
Every chunk is drawn separately in two passes, with 4–6 uniform uploads per draw (MVP matrix
computed on the CPU per chunk, tint, origin). `getRenderSnapshot()` allocates a fresh list of
entries every frame, and is called twice when the wireframe overlay is on. Old-style GL2 path:
no VAOs.

### 2.5 "Priority" scheduling is actually FIFO
`KeyedTaskQueue` comments and `MESH_PRIORITY` constants talk about priorities, but
`SharedWorkerPool` uses a `LinkedBlockingQueue`, so **work runs in submission order**. When
you fly, the pool chews through stale far-away chunks before the ones in front of you. That
is the "chunks pop in late" feeling.

On top of that:
- While moving, a sweep every 100 ms rebuilds and sorts a 4,693-element list.
- `forget()` cancels the future but leaves the task in the executor queue.
- `pollCompleted()` scans *every* pending entry every frame.

### 2.6 Too many threads
The shared pool (up to 6) + distant heightmap pool (6) + distant mesh pool (6) = up to 18
CPU-bound threads competing with the render thread on 16 logical cores.

### 2.7 Remesh storms
Each arriving chunk marks itself and all 6 neighbours dirty, so during the initial load a
chunk can be meshed up to 7 times. Meshing also requires all 6 neighbours to be present,
which together with FIFO ordering leaves holes for a long time.

### 2.8 Distant terrain is costly and leaks
- 175 ms per band × hundreds of bands = minutes of CPU just for background scenery.
- `removeMacroChunk()` drops the mesh state **without disposing the GL meshes** (VRAM leak).
- The near-field exclusion uses `discard` in the fragment shader, which disables early-Z for
  everything drawn with that shader.
- A banded heightmap is a poor fit for a world that is mostly a vertical shaft with
  overhangs and caves.

### 2.9 Startup freezes the window
`FirstPersonWorldDebugApp.create()` calls `loadChunksAround(...)` **synchronously on the
main thread** for the whole near radius: about 1,500 chunks × 2–3 ms.

### 2.10 Computed but unused work
- `ChunkFaceConnectivity` runs a BFS on every chunk at generation time, but
  `ChunkVisibilityGraph` is never called. Cave occlusion culling was written but never wired in.
- `ChunkStore` is an empty file. `CollapseSimulator` is unused.

### 2.11 Architecture
- **There is no game, only a debug viewer.** The render loop, renderer, shader and camera
  controller all live in `debug/`. No `Game`/`Screen`, no fixed-timestep simulation,
  no player, no collision.
- **The streaming chain is too deep:** Streamer → Loader → Manager → Coordinator → MeshManager →
  KeyedTaskQueue, plus Ports, Policies, Stats trackers and Sweep reasons, for what is one job:
  keep the right chunks generated and meshed in the right order. Every hop is another
  place for state to fall out of sync (dirty / queued / pending flags spread across 3 classes).
- **Streaming is tied to `PerspectiveCamera`**, not to a player position.
- **Observability is text-only:** a string overlay, no per-phase frame timing, no GPU
  timing, no VRAM or draw-call counters, no repeatable benchmark.

---

## 3. Target architecture

```
com.example.abyss
├── core/        AbyssGame (entry), GameScreen, fixed 60 Hz tick, input, settings
├── engine/
│   ├── jobs/    JobSystem: one pool (cores − 2), real priority queue, cancellation, main-thread inbox
│   ├── profile/ FrameProfiler (CPU scopes + GPU timer queries), counters, F3 graph overlay
│   └── gl/      thin GL 3.3 helpers: shader loading, VAO/VBO, buffer arena
├── world/
│   ├── chunk/   Chunk (palette-compressed blocks, uniform-chunk fast path), ChunkPos (packed long)
│   ├── World    chunk map + block get/set API + edit events (the only world facade)
│   ├── stream/  ChunkStreamer: one state machine per chunk
│   │            (QUEUED → GENERATING → GENERATED → MESHING → READY), distance-ordered, budgeted
│   ├── gen/     existing generator, kept: Layer, DensityFunction, feature processors
│   └── mesh/    GreedyMesher → packed vertices (8 B each) with baked AO
├── render/      WorldRenderer: one shader, per-chunk VAO, frustum + cave-visibility culling,
│                per-layer fog/ambient, opaque then sorted transparent
├── entity/      Player: AABB physics, swept collision, gravity, walking/flying
└── debug/       F3 overlay, chunk-border view, free-cam, benchmark scene
```

### Key decisions
1. **Blocks are `byte` ids into a material table.** Chunks that are all one block keep no
   array. About 32 KB per non-uniform chunk instead of 256 KB.
2. **Greedy meshing with packed vertices.** Position (6+6+6 bits), normal (3), AO (2) and
   material (8) fit in 8 bytes per vertex; color comes from a material lookup in the shader.
   Expect roughly 5× fewer vertices × 5× smaller vertices, so **~25× less VRAM**.
3. **One job system.** A single `PriorityBlockingQueue` with priorities recomputed from
   distance when the player crosses a chunk border. Cancelled jobs really leave the queue.
   Finished work lands in a `ConcurrentLinkedQueue` inbox drained by the main thread under a
   time budget.
4. **Mesh once, when ready.** A chunk is meshed when its 6 neighbours are generated; an edit
   remeshes the chunk and only the neighbours it touches. The old mesh stays visible until
   the new one is uploaded (no flicker).
5. **Load a sphere-ish volume** (horizontal radius ~10–12, vertical ~6–8, configurable). Unload
   with hysteresis. Fog hides the edge.
6. **Culling:** frustum + cave visibility BFS (finally using `ChunkFaceConnectivity`).
7. **Draw:** one shader, chunk origin as the only per-draw uniform, VAOs. Later, if needed,
   a single VBO arena + `glMultiDrawElementsIndirect` for ~1 draw call.
8. **Fixed-timestep simulation** separate from rendering, so the player and later creatures
   behave the same at any FPS.
9. **Distant terrain is removed for now** and comes back as LOD chunks: the same chunk
   format at 2×/4×/8× voxel size, generated by sampling the density function at a stride
   (no full-resolution generation). That handles caves and overhangs, unlike heightmaps.

### Keep
World generation (`Layer`, `DensityFunction`, `VoxelTypeResolver`, the caches, feature
processors), `FastNoiseLite`, `ChunkFaceConnectivity`, generation tests.

### Remove or replace
`KeyedTaskQueue`, `SharedWorkerPool`, `ChunkManager`, `ChunkLoader`, `MeshCoordinator`,
`MeshManager`, `ChunkMeshState`, `LoadedChunk`, `NearChunkStreamer`, `CylinderStreamer`, the
whole `render/distant` package, `BaseRenderEntry`, `WorldRenderSnapshot`, `VoxelData`
(float + enum), the old `ChunkMesher`, the 2D slice viewer apps, the empty `ChunkStore` and
unused `CollapseSimulator`.

---

## 4. Phases

| Phase | Delivers | Done when |
|---|---|---|
| **A. Engine core** | Chunk storage, job system, greedy mesher, GL 3.3 renderer, streamer, profiler overlay, benchmark | Free-flying from surface to layer 4 holds 144 fps with no frame over 16 ms; benchmark numbers recorded here |
| **B. Player** | Player entity, swept AABB collision, gravity, jump, fly toggle, block raycast, mine/place with remesh | Walk down into the abyss, dig, build, no falling through chunks |
| **C. Look** | Per-layer fog and ambient color, baked AO, darkness with depth, simple emissive blocks | Each layer is recognisable at a glance |
| **D. Distance** | LOD chunk rings for long sight lines across the shaft | Can see the far wall of the abyss without loading it at full detail |
| **E. Gameplay start** | Inventory and items, artifacts, ascension curse hooks | The roadmap's gameplay phases begin |

Each phase ends with the benchmark re-run and its numbers added to this file.

---

## 4a. Phase A + B results (2026-12-15)

Done: chunk storage, job system, streamer, greedy mesher, GL 3.3 renderer with cave culling,
per-layer fog and light, F3 profiler overlay, headless benchmark, flythrough benchmark,
player with collision, mining and placing. The old pipeline and distant terrain are deleted.

`./gradlew bench` (10 workers, 16 cores), render distance 10 × 6:

| Spot (x, y, z) | Gen ms | Mesh ms | Quads/chunk | GPU KB/chunk | Stream-in from empty |
|---|---|---|---|---|---|
| (700, 160, 0) surface | 1.46 | 1.42 | 518   | 16  | 0.89 s |
| (500, -400, 0) edge   | 3.56 | 0.47 | 129   | 4   | 1.64 s |
| (300, -1900, 200)     | 1.70 | 2.14 | 2,921 | 91  | 1.36 s |
| (100, -3900, 100)     | 0.84 | 1.33 | 3,204 | 100 | 0.92 s |
| (0, -6200, 300)       | 1.38 | 1.43 | 3,696 | 116 | 1.14 s |

4,123 chunks loaded; chunk block storage 25–127 MB (was ~1.2 GB).

`./gradlew run --args=--flythrough` (spiral from y=150 to y=-6900 at 140 blocks/s, vsync off):
55,167 frames in 50 s, **avg 0.91 ms (~1,100 fps), p99 2.2 ms, p99.9 5.4 ms**, 3 frames over
16.7 ms, none over 33 ms. The mesh backlog stayed near zero throughout.

Before the refactor: 500–730 KB of mesh per chunk, ~4,700 chunks loaded, FIFO work queue,
and a frozen window during startup.

### What is still worth doing
- **Mesh size in deep layers.** Greedy merging gains little there (the terrain is noisy and
  materials vary), so ~3,500 quads per cave chunk and ~400 MB of GPU memory at depth.
  Options: drop the per-block material jitter from generation where it doesn't matter, or
  make AO an attribute that doesn't block merging.
- **Lighting** (Phase C): emissive blocks and a light level that falls with depth.
- **Upgrades**: Java 21 (not installed here yet) and LibGDX 1.13.

---

## 4b. Phase D results: distant terrain (2026-12-15)

Done: five nested rings of coarse chunks (voxels 2–32 blocks wide) out to 8,192 blocks,
sampled straight from the generator, octant meshes so rings never overlap, reversed-Z depth,
and per-layer haze instead of a fog wall. Design in
[`architecture/codebase_architecture.md`](architecture/codebase_architecture.md#distant-terrain-worldlod-renderlodmeshes).

`./gradlew bench`, coarse chunk cost on one thread: sampling 1–2.4 ms, meshing 0–1.4 ms.
All five levels load from empty in a few seconds.

In game, from the rim (`--pose=0,450,-1100,90,-25`): 144 fps (vsync), GPU world pass
0.27 ms, distant terrain 786 GPU chunks, **5 MB**, 154k quads drawn.

`./gradlew run --args=--flythrough`: 35,221 frames in 50 s, **avg 1.43 ms (~700 fps), p99
3.6 ms, p99.9 8.6 ms**, 4 frames over 16.7 ms, none over 33 ms. Distant terrain stayed at
4–27 MB of GPU memory and 14k–124k quads drawn; the near chunks (90–370 MB) still dominate.

Problems met on the way:
- Deep coarse chunks first had 20–30k quads (cave speckle). Fixed by leaving out caves and
  adding the solid bias.
- The rim view then still used 390 MB: bands of vines buried in rock in Hanging Gardens are
  see-through, so every buried pocket drew faces. Coarse meshing now treats every solid block
  as opaque (390 MB → 5 MB). **The same hidden faces are still drawn by near chunks there.**
- Ambient occlusion off in coarse meshes: about 40% fewer quads, invisible at a distance.

Still worth doing:
- Hide vine/crystal faces against solid rock in near chunks too, or stop generating buried vines.
- Reflect player edits in distant terrain (rebuild the coarse chunks that contain an edit).
- Coarse levels drop caves, so at −3,800 to −4,400 a slab around the axis is 5% open in
  distant terrain versus 37% at full detail. The shaft itself stays open at every level.

---

## 5. Other recommendations

- ~~Upgrade LibGDX and Java.~~ Done 2026-12-15: Java 27, Gradle 9.9.4, LibGDX 1.14.2,
  LWJGL 3.4.3. Flythrough on Java 27: avg 1.35 ms (was 1.43), p99 3.2 ms (was 3.6), but
  11–12 frames over 16.7 ms (was 4), max ~23 ms, in two runs. Use LibGDX for the window,
  input and GL bindings only; the rendering path should be our own GL 3.3 code.
- **Raise the heap explicitly** in `build.gradle` (`applicationDefaultJvmArgs = ['-Xmx2g', '-XX:+UseZGC']`)
  so GC pauses don't show up as frame spikes.
- **Fewer, larger classes.** The SRP rule produced ports, policies and coordinators that each
  hold a sliver of one state machine. Keep a class per concept, not per verb.
- **Retire the AI-agent docs** (`.github/agents`, `implementation_roadmap_for_ai.md`) or
  regenerate them after Phase A, since they describe code that will no longer exist.
