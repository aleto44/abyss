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
./gradlew captureViews                 # renders the standard views to build/captures (hidden window)
./gradlew captureViews -Pbaseline=DIR  # ...compares them with DIR/*.png, fails on a change
./gradlew run --args="--capture=DIR --pose=x,y,z,yaw,pitch"   # capture one view
./gradlew test
```

Toolchain: JDK 27, Gradle 9.9, LibGDX 1.14.2 with LWJGL forced to 3.4.3 (`build.gradle`).

## Checking without a screen

`captureViews` is how to check rendering on a machine nobody is looking at (the laptop
server, or an agent). It opens a hidden window, puts the camera at each standard view
(rim, surface, upper/middle/deep/bottom shaft, looking up), waits until near and distant
terrain have finished loading and uploading, saves the frame as a PNG and writes
`report.txt` with chunk, GPU MB and quad counts per view. Rendering is deterministic: two
runs on the same machine match pixel for pixel. With `-Pbaseline=DIR` a view fails when
more than 2% of its pixels moved by more than 24 in a channel.

- Make a baseline with `captureViews` from a known-good commit (copy `build/captures` somewhere
  outside `build/`), then compare later commits against it. The Windows desktop's GPU and the
  laptop server's software renderer produced matching pictures, so a baseline from one works
  on the other; recheck that if the shading gets textures or noise.
- On Linux without a display: `xvfb-run -a ./gradlew captureViews` (about a minute for all seven
  views on the laptop server). Mesa's software renderer (llvmpipe) gives OpenGL 4.5, so clip
  control and reversed depth work. Capture mode draws only the finished frame of each view,
  which is what keeps software rendering fast enough.
- Frame times there mean nothing; measure performance with `bench` (CPU only, works anywhere)
  and the flythrough on a real GPU.

## Controls

WASD move · Space jump / fly up · Ctrl fly down · Shift sprint · F fly · N noclip ·
LMB mine · RMB place · 1–9 or wheel pick block · [ ] render distance · PgUp/PgDn ±256 blocks ·
Home spawn · L distant terrain · C cave culling · V vsync · F3 overlay · Esc release mouse
