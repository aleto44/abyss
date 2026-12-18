# Copilot Instructions

High-performance procedurally generated voxel world: chunk streaming, multi-level LOD, mesh baking, memory-efficient data.

## Codebase Reference
- **Docs index:** [`docs/README.md`](../docs/README.md) — start here.
- **Engine architecture:** [`docs/engine/architecture.md`](../docs/engine/architecture.md) — frame, packages, data formats, streaming, rendering, player, and the rules to keep.
- **Measure performance changes** with `./gradlew bench` and `./gradlew run --args=--flythrough`;
  check rendering changes with `./gradlew captureViews` ([`docs/engine/checking.md`](../docs/engine/checking.md)).

## Architecture
- SRP: one responsibility per class/file.
- `Chunk` = block storage only. No generation, meshing, streaming, or rendering.
- One class per concept, not per verb: avoid ports/coordinators that each hold a sliver of one state machine.
- Meshing (`world/mesh/GreedyMesher`) is a pure function of block data to `ChunkMeshData`. No side effects.
- `ChunkStreamer` owns loading, unloading, priority, hysteresis and mesh scheduling.
- Prefer events/explicit queries over direct references between systems.
- Procedural generation must be deterministic and seedable.
- Hot paths: minimize allocations, prefer pooling.
- No god classes; methods ≤ 120 lines.

## Code Style
- Always use explicit `{}` for all control flow (`if`, `else`, `for`, `while`, etc.).
- Terminal commands: Git Bash syntax on Windows (e.g. `cd '/c/Users/alexj/IdeaProjects/abyss' && ./gradlew.bat test`).
- No obvious comments. Comment only non-obvious intent.
- Small, focused functions. Domain-specific naming (`Chunk`, `ChunkMeshData`, `LodStreamer`).
- All public APIs have a one-line summary.
- Renderer code isolated from data/generation layers.
- Preserve existing behavior and performance when refactoring.

## Communication Style
- Intermediate reasoning, planning, and tool use: terse/abbreviated is fine.
- Finalized output (summaries, docs, code comments, API descriptions): use clear, normal English.

## Booleans & Readability
- Extract conditions into named booleans or methods: `boolean isReady = ...; if (isReady) { ... }`
- Prefer structured control flow over early-return guards unless guards clearly simplify the whole method.
- 8+ parameters → group into a record/context object or split the method.