# Abyss — Engine Architecture

Last rebuilt 2026-12-15 (engine refactor, see `md/engine_refactor_plan.md`).
Read this before changing engine code. World *generation* is described separately in
`chunk_generation_pipeline.md` and was not changed by the refactor (except that it now
writes into a reusable buffer).

## Frame

`core/AbyssGame` runs one frame as:

1. **Input**: mouse look, toggles (F3, F, N, C, V, [ ], PgUp/PgDn, Home, 1–9).
2. **Tick** at a fixed 60 Hz (`Player.tick`); the camera interpolates between ticks.
3. **Raycast** for the targeted block, then mine (LMB) or place (RMB).
4. **Stream**: `ChunkStreamer.update(playerPos)`.
5. **Upload**: `WorldRenderer.uploadPending()`, capped at 2 ms per frame.
6. **Render**: `Atmosphere` picks fog and light for the camera depth, then `WorldRenderer.render`.
7. **HUD and F3 overlay**.

Each step is a `FrameProfiler` scope shown in the overlay as average and worst over the
last second. The world pass is also timed on the GPU (`GpuTimer`).

## Packages

```
com.example.abyss
├── Main                     window setup; --flythrough runs the benchmark path
├── WorldConstants           chunk size, render distance defaults, worker count
├── core/
│   ├── AbyssGame            owns everything below and runs the frame
│   └── FlythroughBenchmark  scripted descent that prints frame-time percentiles
├── engine/
│   ├── jobs/JobSystem       one worker pool, one priority queue, cancellable jobs
│   └── profile/             FrameProfiler (CPU scopes, frame history), GpuTimer
├── world/
│   ├── World                chunk map (LongMap) + block get/set + edit listener
│   ├── chunk/               Chunk (byte blocks, uniform fast path), ChunkPos (packed long),
│   │                        ChunkConnectivity (15-bit face-pair mask for cave culling)
│   ├── stream/ChunkStreamer the per-chunk state machine: generate → load → mesh → unload
│   ├── mesh/                GreedyMesher, ChunkMeshData (8-byte vertices)
│   ├── gen/                 world generation (unchanged; see chunk_generation_pipeline.md)
│   └── voxel/               VoxelType (materials, id = ordinal), VoxelData (generation buffer)
├── render/
│   ├── WorldRenderer        GPU meshes, cave-visibility walk, draw passes
│   ├── Camera               camera-relative matrices and frustum
│   ├── Atmosphere           per-layer fog colour, fog distance and light level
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
