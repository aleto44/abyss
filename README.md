# abyss

A voxel adventure game in Java 27 + LibGDX, set in a vast vertical abyss with distinct layers:
go down for artifacts, survive, and climb back up with what you found.

```
./gradlew run                          # play
./gradlew run --args=--world=test       # play another saved world (default "world", in ~/.abyss/saves)
./gradlew run --args=--flythrough      # performance run: surface to the bottom layer
./gradlew run --args="--pose=0,450,-1100,90,-25"   # start at x,y,z facing yaw,pitch (noclip)
./gradlew bench                        # headless engine benchmark
./gradlew slice                        # terrain slices to build/slices/*.png, CPU only, no window
./gradlew captureViews                 # render fixed views to build/captures/*.png, no window shown
./gradlew captureViews -Pbaseline=DIR  # ...and fail if a picture changed from DIR/*.png
```

Needs JDK 27 (Gradle's toolchain finds it; Gradle itself runs on 17 or newer). On a Linux
machine with no monitor, run `captureViews` under `xvfb-run -a` with Mesa installed.

Controls: WASD move · Space jump / fly up / swim up · Ctrl fly down / dive · Shift sprint · Space twice or F fly / walk · wheel fly speed (while flying) · F5 third person · N noclip ·
LMB mine · RMB place · 1–9 or wheel (while walking) pick block · [ ] render distance · PgUp/PgDn ±256 blocks ·
Home spawn · L distant terrain · C cave culling · G shadows · B bloom · P plants · M put a model down · V vsync · F3 debug overlay ·
Enter or / console · Esc release mouse

Console: Enter opens it, Esc closes it, Tab completes, Up/Down recall. `/tp <layer>` (a name, part of
one, or its number: `/tp gardens`, `/tp 7`) or `/tp x y z [yaw pitch]` (`~` = where you are), `/layers`,
`/where` (prints a `/tp` back to here), `/up`/`/down [n]`, `/spawn`, `/fly`, `/speed [n]` (fly speed), `/noclip`, `/rd [n]`,
`/block [name]`, `/grow [days]` (age the world, so digging grows over),
`/power [cut|blast|dissolve|lift|grow|off]` (a destructive power on the left mouse button), `/save`, `/breath [stage]` (the breath and wind here, or jump to `eruption`, `out`, `lull`, `in`,
`warning`), `/clear`, `/help`.

Docs: start at [`docs/README.md`](docs/README.md). Checks and where they run:
[`docs/engine/checking.md`](docs/engine/checking.md).
