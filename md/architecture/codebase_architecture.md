# Abyss — Engine Architecture

Last rebuilt 2026-12-15 (engine refactor, see `md/engine_refactor_plan.md`).
Read this before changing engine code. World *generation* is described separately in
`chunk_generation_pipeline.md` and was not changed by the refactor (except that it now
writes into a reusable buffer).

## Frame

`core/AbyssGame` runs one frame as:

1. **Input**: mouse look, toggles (F3, F, N, L, C, V, [ ], PgUp/PgDn, Home, 1–9).
2. **Tick** at a fixed 60 Hz (`Player.tick`); the camera interpolates between ticks.
3. **Raycast** for the targeted block, then mine (LMB) or place (RMB).
4. **Stream**: `ChunkStreamer.update(playerPos)`, then `LodStreamer.update(playerPos)`.
5. **Upload**: `WorldRenderer.uploadPending()`: near chunks capped at 2 ms, distant ones at 1.5 ms.
6. **Render**: `Atmosphere` picks haze and light for the camera depth; `WorldRenderer.render`
   draws into `SceneTarget` (reversed-Z), which is then copied to the window.
7. **HUD and F3 overlay**.

Each step is a `FrameProfiler` scope shown in the overlay as average and worst over the
last second. The world pass is also timed on the GPU (`GpuTimer`).

## Packages

```
com.example.abyss
├── Main                     window setup; --flythrough runs the benchmark, --pose=x,y,z,yaw,pitch sets the start,
│                            --capture=DIR renders views headless (see ViewCapture)
├── WorldConstants           chunk size, render distance defaults, worker count
├── core/
│   ├── AbyssGame            owns everything below and runs the frame
│   ├── FlythroughBenchmark  scripted descent that prints frame-time percentiles
│   └── ViewCapture          renders fixed views to PNG once loaded, compares with a baseline
├── engine/
│   ├── jobs/JobSystem       one worker pool, one priority queue, cancellable jobs
│   └── profile/             FrameProfiler (CPU scopes, frame history), GpuTimer
├── world/
│   ├── World                chunk map (LongMap) + block get/set + edit listener
│   ├── chunk/               Chunk (byte blocks, uniform fast path), ChunkPos (packed long),
│   │                        ChunkConnectivity (15-bit face-pair mask for cave culling)
│   ├── stream/ChunkStreamer the per-chunk state machine: generate → load → mesh → unload
│   ├── lod/                 LodLayout (nested rings), LodStreamer (coarse chunk jobs), LodStats
│   ├── mesh/                GreedyMesher, ChunkMeshData (8-byte vertices), SectionedMeshData (octants)
│   ├── gen/                 world generation (see chunk_generation_pipeline.md); LodSampler
│   │                        point-samples it for distant terrain
│   └── voxel/               VoxelType (materials, id = ordinal), VoxelData (generation buffer)
├── render/
│   ├── WorldRenderer        GPU meshes, cave-visibility walk, draw passes
│   ├── LodMeshes            distant-terrain GPU meshes, coverage and drawing
│   ├── SceneTarget          offscreen target with a float depth buffer (reversed-Z)
│   ├── Camera               camera-relative matrices, frustum, reversed infinite projection
│   ├── Atmosphere           per-layer haze colour, visibility distance and light level
│   └── GlShader, WorldShaders
├── entity/                  Player (AABB physics), PlayerInput, BlockRaycast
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
- **Mesh vertex**: 8 bytes. `x, y, z, face` then `material, ao, 0, 0`, all unsigned bytes. Colour
  comes from the material table uniform in the shader; a hash of the block position adds a
  little per-block grain. All chunks share one index buffer (6 indices per quad).

## Streaming (`ChunkStreamer`)

- **Render range**: an ellipsoid of `radiusH` chunks across and `radiusV` vertically.
- **Load range**: the render range grown by one chunk, so every rendered chunk has all 26
  neighbours. **Unload**: two chunks past the load range (hysteresis).
- When the player enters a new chunk, the wanted list is rebuilt and sorted by distance.
  Each frame tops up generation jobs from the front of that list, keeping at most
  `3 × workers` in flight, so the queue never fills with stale far-away work.
- A loaded chunk becomes a **mesh candidate** when it or a neighbour arrives, when it
  enters render range, or when an edit touches it or its border. Candidates with all 26
  neighbours loaded are meshed nearest-first, at most `2 × workers` at a time. Mesh jobs
  outrank generation jobs at the same distance.
- Jobs run on workers and post results to concurrent queues; the main thread drains them.
  A result whose job no longer matches the chunk's entry (it was unloaded or re-requested)
  is dropped.

## Rendering (`WorldRenderer`)

- One VAO and VBO per chunk: opaque quads first, then transparent quads (drawn with
  `glDrawElementsBaseVertex`).
- **Visibility**: a breadth-first walk from the camera chunk. It only crosses chunk faces
  that `ChunkConnectivity` says are connected through open space, only moves away from the
  camera, and only enters chunks in the frustum. The result is ordered near to far. The
  opaque pass draws in that order (good for early-Z), the transparent pass in reverse. Press
  C to compare against plain frustum culling.
- **Camera-relative rendering**: the view matrix has no translation; each chunk is drawn at
  `origin − cameraPosition`. That keeps vertex math exact 7,000 blocks down.
- The OpenGL context is LibGDX's default compatibility profile; the world renderer calls
  GL 3.3 through LWJGL directly. It leaves VAO 0 bound and face culling off for LibGDX's 2D batches.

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
  near chunks). Coarse terrain therefore fills gaps while finer terrain streams in, and
  nothing is drawn twice.
- **Sampling** (`LodSampler`): one point per coarse voxel, straight from the generator's
  formulas, not from full chunks. Terrain noise is taken on a grid every two samples and
  interpolated. Small caves are left out and a solid bias (0.25 per level, at most 0.5)
  closes pockets smaller than a voxel; the shaft, the surface, the Edge cliff, the rim and
  Hanging Gardens islands keep their shapes. **Open space meant to be seen from afar needs a
  density clearly below −0.5.**
- **Meshing**: `GreedyMesher.meshOctants()` in coarse mode: no ambient occlusion, and every
  solid block counts as opaque, so see-through blocks buried in rock (vines) emit no faces.
  Chunks that are all air or all solid get an empty mesh and no GPU memory.
- **Jobs**: the shared `JobSystem`, priority (distance in that level's chunks)² · 2 + 3, so
  near chunks win. At most one job per worker thread is in flight.
- **Player edits** are not reflected in distant terrain.
- **Depth**: `SceneTarget` renders with a 32-bit float depth buffer, `glClipControl(0..1)`
  and a reversed infinite projection (depth test GEQUAL, cleared to 0). Precision is
  near-uniform from 0.1 blocks to 8 km. The frustum still comes from a normal projection.
  Without `glClipControl` it falls back to the standard depth range.
- **Haze** (`Atmosphere`, `WorldShaders`): fog = max(1 − exp(−d / visibility),
  smoothstep(0.80 · reach, 0.98 · reach, d)). Visibility is set per layer (9,000 blocks at the
  surface, 1,500 in the Mycelium), so the shape of the abyss stays readable and only the very
  end of the range fades out.

## Player (`entity/Player`)

- AABB 0.6 × 1.8 × 0.6, eyes at 1.62. Position is in doubles.
- Movement is resolved per axis (Y, X, Z) against every solid block the box sweeps through.
  Unloaded chunks count as solid, and the body freezes while its surrounding chunks are
  missing, so the player never falls out of the world while terrain streams in.
- Modes: walking (gravity 30, jump 8.6, about 1.2 blocks), flying (F), noclip (N).

## Rules

1. Only the main thread touches `World`, `ChunkStreamer` and GL. Workers get immutable inputs
   (chunk references) and return new objects.
2. `Chunk` blocks are written only on the main thread, through `World.setBlock`, which
   notifies the streamer.
3. Anything that is per-frame and bounded by the number of chunks must not allocate per chunk.
4. New tunables go into `WorldConstants` (engine) or the class that owns them, not inline.
5. Measure before and after with `./gradlew bench` and `./gradlew run --args=--flythrough`.
   Check rendering changes with `./gradlew captureViews -Pbaseline=DIR` against pictures from
   before the change.
