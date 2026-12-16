# abyss

A voxel adventure game in Java 27 + LibGDX, set in a vast vertical abyss with distinct layers:
descend for better artifacts, while the way back up gets harder.

```
./gradlew run                          # play
./gradlew run --args=--flythrough      # performance run: surface to the bottom layer
./gradlew run --args="--pose=0,450,-1100,90,-25"   # start at x,y,z facing yaw,pitch (noclip)
./gradlew bench                        # headless engine benchmark
./gradlew captureViews                 # render fixed views to build/captures/*.png, no window shown
./gradlew captureViews -Pbaseline=DIR  # ...and fail if a picture changed from DIR/*.png
```

Needs JDK 27 (Gradle's toolchain finds it; Gradle itself runs on 17 or newer). On a Linux
machine with no monitor, run `captureViews` under `xvfb-run -a` with Mesa installed.

Controls: WASD move, Space jump, Shift sprint, F fly, N noclip, LMB mine, RMB place,
1–9 / wheel pick block, [ ] render distance, PgUp/PgDn jump ±256 blocks, L distant terrain, F3 debug overlay.

Docs: start at [`md/codebase.md`](md/codebase.md).
