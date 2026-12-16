# abyss

A voxel adventure game in Java + LibGDX, set in a vast vertical abyss with distinct layers:
descend for better artifacts, while the way back up gets harder.

```
./gradlew run                          # play
./gradlew run --args=--flythrough      # performance run: surface to the bottom layer
./gradlew bench                        # headless engine benchmark
```

Controls: WASD move, Space jump, Shift sprint, F fly, N noclip, LMB mine, RMB place,
1–9 / wheel pick block, [ ] render distance, PgUp/PgDn jump ±256 blocks, F3 debug overlay.

Docs: start at [`md/codebase.md`](md/codebase.md).
