# Abyss — Codebase Index

Start here.

| Document | What it covers |
|---|---|
| [`architecture/codebase_architecture.md`](architecture/codebase_architecture.md) | Engine architecture: frame, packages, data formats, streaming, rendering, player |
| [`engine_refactor_plan.md`](engine_refactor_plan.md) | Why the engine was rebuilt, measurements before and after, next phases |
| [`architecture/chunk_generation_pipeline.md`](architecture/chunk_generation_pipeline.md) | World generation: layers, density, feature processors |
| [`main_idea.md`](main_idea.md) | Game concept |
| [`roadmap.md`](roadmap.md) | Gameplay roadmap |
| [`worldgen/`](worldgen/) | Generation design notes |
| [`adversaries/`](adversaries/), [`ui/`](ui/) | Creature and UI/inventory design |

## Running

```
./gradlew run                          # the game
./gradlew run --args=--flythrough      # scripted descent, prints frame-time percentiles
./gradlew run --args="--pose=x,y,z,yaw,pitch"   # start at a viewpoint, in noclip
./gradlew bench                        # headless generation / meshing / streaming benchmark
./gradlew test
```

## Controls

WASD move · Space jump / fly up · Ctrl fly down · Shift sprint · F fly · N noclip ·
LMB mine · RMB place · 1–9 or wheel pick block · [ ] render distance · PgUp/PgDn ±256 blocks ·
Home spawn · L distant terrain · C cave culling · V vsync · F3 overlay · Esc release mouse
