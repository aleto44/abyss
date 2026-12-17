# Engine architecture

Read this before changing engine code. World generation is in
[`world_generation.md`](world_generation.md); measurements and the history of the 2026-12
engine rebuild are in [`performance.md`](performance.md).

## Frame

`core/AbyssGame` runs one frame as:

1. **Input**: mouse look, toggles (F3, F, N, L, C, V, [ ], PgUp/PgDn, Home, 1–9).
2. **Tick** at a fixed 60 Hz (`Player.tick`); the camera interpolates between ticks.
3. **Raycast** for the targeted block, then mine (LMB) or place (RMB).
4. **Stream**: `ChunkStreamer.update(playerPos)`, then `LodStreamer.update(playerPos)`.
5. **Upload**: `WorldRenderer.uploadPending()`: near chunks capped at 2 ms, distant ones at 1.5 ms.
6. **Render**: `Atmosphere` picks haze, light and veil colours for the camera depth (and the underwater
   mood when the camera is in sea). Into `SceneTarget` (reversed-Z): `SkyRenderer` fills the
   background, `WorldRenderer.render` draws opaque near and distant terrain, then the sea
   surface (`OceanRenderer`), then transparent blocks. The result is copied to the window.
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
│   ├── mesh/                GreedyMesher, Openness (how closed in a spot is), ChunkMeshData
│   │                        (8-byte vertices), SectionedMeshData (octants)
│   ├── gen/                 world generation (see world_generation.md): ProceduralGenerator
│   │                        hands each layer to its LayerGenerator; island/ (the island and its
│   │                        waterfalls), NoiseLayers + LodSampler (the generic lower layers);
│   │                        ShaftLight (where light falls)
│   └── voxel/               VoxelType (materials, id = ordinal), VoxelData (generation buffer)
├── render/
│   ├── WorldRenderer        GPU meshes, cave-visibility walk, draw passes
│   ├── LodMeshes            distant-terrain GPU meshes, coverage and drawing
│   ├── SceneTarget          offscreen target with a float depth buffer (reversed-Z)
│   ├── Camera               camera-relative matrices, frustum, reversed infinite projection
│   ├── Atmosphere           per-layer haze colour, visibility, light level; sun, sky, shaft light and veil
│   ├── SkyRenderer          sky gradient, sun disk, faded into haze with depth
│   ├── OceanRenderer        the sea surface: waves, reflection, depth colour, foam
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
  enters render range, or when an edit comes within 25 blocks of it (the reach of openness,
  below). Candidates with all 26
  neighbours loaded are meshed nearest-first, at most `2 × workers` at a time. Mesh jobs
  outrank generation jobs at the same distance.
- Jobs run on workers and post results to concurrent queues; the main thread drains them.
  A result whose job no longer matches the chunk's entry (it was unloaded or re-requested)
  is dropped.

## Rendering (`WorldRenderer`)

- One VAO and VBO per chunk: opaque quads first, then transparent quads (drawn with
  `glDrawElementsBaseVertex`).
- **Water** (see [`water.md`](water.md)): `WATER` and `FALLING_WATER` are transparent quads.
  No face is drawn between two kinds of water (`VoxelType.isWater`). The fragment shader ripples
  still water and runs streaks down falling water on `WorldRenderer`'s clock (`tick`; held
  still for captures).
- **Visibility**: a breadth-first walk from the camera chunk. It only crosses chunk faces
  that `ChunkConnectivity` says are connected through open space, only moves away from the
  camera, and only enters chunks in the frustum. The result is ordered near to far. The
  opaque pass draws in that order (good for early-Z), the transparent pass in reverse. Press
  C to compare against plain frustum culling.
- **Camera-relative rendering**: the view matrix has no translation; each chunk is drawn at
  `origin − cameraPosition`. That keeps vertex math exact 7,000 blocks down.
- **Light**: near the surface, terrain gets sun (N·L), sky and ground ambient and its ambient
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
  same because the dim light there isn't scaled. Distant terrain has none, so from afar
  overhangs and cave mouths are lit as in the open.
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
- **Sampling** (each `LayerGenerator.sample`; `LodSampler` for the generic layers): one point
  per coarse voxel, straight from the generator's formulas, not from full chunks. Terrain noise is taken on a grid every two samples and
  interpolated. Small caves are left out and a solid bias (0.25 per level, at most 0.5)
  closes pockets smaller than a voxel; the shaft, the island and Hanging Gardens islands keep
  their shapes. **Open space meant to be seen from afar needs a
  density clearly below −0.5.**
- **Meshing**: `GreedyMesher.meshOctants()` in coarse mode: no ambient occlusion, and every
  solid block counts as opaque, so see-through blocks buried in rock (vines) emit no faces.
  Chunks that are all air or all solid get an empty mesh and no GPU memory.
- **Seams** (`GreedyMesher` borders): where two levels meet they disagree. Surfaces sit up to a
  coarse voxel apart, and coarse levels leave small caves out, so a near cave can run
  straight into coarse rock. Each level hides faces against its own data, so without help you
  would see through the rock at the join. So each chunk, near or coarse, is meshed together
  with the next coarser level's voxels just around it (`ProceduralGenerator.sampleCoarser`,
  18³ voxels), and gets a **border** for each of its six sides:
  - a *lid* where the chunk has rock and the coarser level open space: the rock's face, which
    the chunk's own neighbour data would hide;
  - a *cap* where the chunk has open space and the coarser level rock: the coarser rock's face,
    looking into the chunk.

  Borders are stored after the chunk's other opaque quads, side by side, and a side's border is
  drawn only when the coarser level is what is drawn beyond that side (`WorldRenderer`
  `distantSides`, `LodMeshes.coarserSides`). All-air near chunks are meshed too, since they can
  need caps. The coarsest level has no borders. Cost: about 5% more near quads, about 1 ms more
  per chunk to build (mostly the extra sample), and distant meshes as before.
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
