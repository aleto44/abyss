# abyss

A voxel descent game in Java 27 + LibGDX (LWJGL3). Start with [`md/codebase.md`](md/codebase.md); the engine is
described in [`md/architecture/codebase_architecture.md`](md/architecture/codebase_architecture.md).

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
| `./gradlew bench` (generation, meshing, streaming; CPU only) | yes | yes, compare runs on the same machine only |
| `./gradlew captureViews [-Pbaseline=DIR]` (pictures of fixed views) | yes, ~3 s a view | `xvfb-run -a ./gradlew captureViews`, software rendering, ~1 min for all 7 |
| `./gradlew run --args=--flythrough` (frame times) | yes | no: numbers would be meaningless |
| Playing it | yes | no |

- A rendering change: capture a baseline from the commit before it (copy `build/captures` somewhere outside
  `build/`), then run `captureViews -Pbaseline=that-folder` after. Look at the pictures, not just the verdict.
  The desktop's GPU and the server's software renderer gave the same pictures (2026-12-15, no pixel off by more
  than the tolerance), so a baseline from either machine works on the other.
- Performance claims need the flythrough on the desktop. On the server, say that it wasn't measured.
- On the server, Gradle plus the game use 2–4 GB of RAM next to the live services; don't run two at once.
