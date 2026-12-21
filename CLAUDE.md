# abyss

A voxel descent game in Java 27 + LibGDX (LWJGL3). Start with [`docs/README.md`](docs/README.md); the engine is
described in [`docs/engine/architecture.md`](docs/engine/architecture.md). Docs that describe code are
updated in the same change as the code.

## Git

- **Never add a `Co-Authored-By:` trailer** or any Claude/AI attribution line ("Generated with Claude Code") to
  commits, tags or PR descriptions. Commits are Alex's alone.
- Work happens on `main` in two clones: the Windows desktop (`IdeaProjects\abyss`) and the laptop server
  (`/srv/dev/abyss`). Pull before starting, and check for new commits before pushing. Pushing deploys nothing.
- Commit or push only when Alex asks.

## Checking a change

Which checks are possible depends on the machine:

| Check | Desktop (Windows, real GPU) | Laptop server (Ubuntu, no monitor) |
|---|---|---|
| `./gradlew test` | yes | yes |
| `./gradlew bench [-Players=a,b]` (generation, meshing, streaming at one spot per layer; CPU only) | yes | yes, compare runs on the same machine only |
| `./gradlew slice [-Paxis=x\|z\|y -Pat=N ...]` (terrain slices with block colours, per-layer report, diff against the last run; CPU only) | yes, ~13 s, a crop ~2 s | yes |
| `./gradlew captureViews [-Pbaseline=DIR] [-Ponly=word,...]` (pictures of fixed views; two views per lower layer, named after it) | yes, ~3 s a view | `xvfb-run -a ./gradlew captureViews`, software rendering, ~8 min for all 75 |
| `./gradlew recordClip -Pclip=raft-walk\|raft-ride\|powers\|floating-rubble\|falling-rubble` (a scripted clip of play filmed at 30 fps to `build/clips/NAME.mp4`; needs ffmpeg) | yes, ~3 min a clip | `xvfb-run -a ./gradlew recordClip`, very slow |
| `./gradlew swaps [-Pfades=off]` (pop-in from level-of-detail swaps along fixed paths: share of the picture changed per frame, worst frames as pictures) | yes, ~1.5 min | `xvfb-run -a ./gradlew swaps`, slow |
| `./gradlew run --args=--flythrough` (frame times) | yes | no: numbers would be meaningless |
| Playing it | yes | no |

- A rendering change: capture a baseline from the commit before it (copy `build/captures` somewhere outside
  `build/`), then run `captureViews -Pbaseline=that-folder` after. Look at the pictures, not just the verdict.
  A baseline from either machine works on the other. Details: [`docs/engine/checking.md`](docs/engine/checking.md).
- A world generation change: run `slice` (and a zoomed crop of the area touched) before and after; the second run's
  `-diff.png` and report show what moved. Use `captureViews` for how it looks in the game, at milestones.
  Options: [`docs/engine/checking.md`](docs/engine/checking.md#terrain-slices-slice).
- Performance claims need the flythrough on the desktop; record results in
  [`docs/engine/performance.md`](docs/engine/performance.md). On the server, say that it wasn't measured.
- On the server, Gradle plus the game use 2–4 GB of RAM next to the live services; don't run two at once.
