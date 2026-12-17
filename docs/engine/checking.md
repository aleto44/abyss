# Checking a change

```
./gradlew test                         # unit tests (generation, chunks, mesher, player physics)
./gradlew bench                        # headless generation / meshing / streaming benchmark, one spot per layer, CPU only
./gradlew bench -Players=mycelium,oceania  # ...only those layers' spots
./gradlew slice                        # terrain slices to build/slices, CPU only, ~13 s
./gradlew run --args=--flythrough      # scripted descent, prints frame-time percentiles
./gradlew captureViews                 # renders the standard views to build/captures (hidden window)
./gradlew captureViews -Pbaseline=DIR  # ...compares them with DIR/*.png, fails on a change
./gradlew captureViews -Ponly=gardens,waterfall  # ...only the views whose names contain a word
./gradlew run --args="--capture=DIR --pose=x,y,z,yaw,pitch"   # capture one view
```

Toolchain: JDK 27, Gradle 9.9, LibGDX 1.14.2 with LWJGL forced to 3.4.3 (`build.gradle`).

## Where each check runs

| Check | Desktop (Windows, real GPU) | Laptop server (Ubuntu, no monitor) |
|---|---|---|
| `test` | yes | yes |
| `bench` | yes | yes; compare runs from the same machine only |
| `slice` | yes, ~13 s for the standard set, ~2 s a crop | yes, same pictures |
| `captureViews` | yes, ~3 s a view | `xvfb-run -a ./gradlew captureViews`, ~5 min for all 33 (estimated: 7 took ~1 min) |
| flythrough | yes | no: software-rendered frame times mean nothing |
| playing | yes | no |

Performance claims need the flythrough on the desktop. Record the numbers in
[`performance.md`](performance.md).

## Terrain slices (`slice`)

The quick loop for world generation. It generates the chunks a plane passes through with the
real generator (feature and transition processors included), on the CPU with no window, and
draws that plane's blocks in their game colours (`debug/TerrainSlicer`). Output goes to
`build/slices/`:

- `NAME.png`: the slice, with layer boundaries (dashed), transition zones (amber bar), axes in
  world blocks and a legend with each block's share. Vertical slices light floors and shade
  ceilings. Horizontal slices circle the configured shaft radius. Zoomed in to 3 px a block or
  more, a faint grid marks chunk borders, which shows seams.
- `NAME-diff.png`, when the slice changed since the previous run of the same slice: everything
  greyed out except blocks that appeared (green), disappeared (red) or changed type (yellow).
- `report.txt`, also printed: for a vertical slice, one row per layer and transition zone with
  open space, water, the pit's width through x/z = 0 and the main solid blocks (counted over the
  full 32-block thickness of the chunks), plus how many blocks changed there since the last
  run. For a horizontal slice, the block mix and how far the pit is open from (0, 0) compared
  with the configured radius.

Without options it draws the standard set:

- `map`: the island from above, ±4,096 blocks at 8 blocks a pixel, with hillshade, 100-block
  contours and the sea shaded by depth. Its report gives land area, the highest point and, in
  32 directions, the pit edge, ring height, crest height and radius, and coast distance.
- `x0-island`: a cross-section of the island along x = 0 (z ±6,000, y 900 to −1,560, 6 blocks a pixel): the cone in the sea and the pit through the first two layers.
- `x0`: the whole pit along x = 0 (y 576 down to −7104, z ±1024, 4 blocks a pixel).
- a horizontal cut through the middle of each layer below the island (±1024, 4 blocks a pixel).

For a closer look:

```
./gradlew slice -Paxis=x -Pat=0 -Py=-400..-600 -Pspan=-300..0 -Pzoom=3
```

| Option | Meaning | Default |
|---|---|---|
| `-Paxis=x\|z\|y\|map` | which coordinate the plane holds fixed, or the top-down map | standard set |
| `-Pat=N` | its value | 0 |
| `-Pspan=A..B` | horizontal extent (x and z for a `y` slice) | −1024..1024 |
| `-Py=TOP..BOTTOM` | y extent of an `x` or `z` slice | 576..−7104 |
| `-Pscale=N` | blocks a pixel (most common block wins) | 1 |
| `-Pzoom=N` | pixels a block | 1 |
| `-Plabel=NAME` | file name instead of one built from the options | |
| `-Pseed=N` | world seed | the game's (42) |

Generation is deterministic, so a rerun with no code change reports "no change". To compare
against an older state, run the same slice there first, or copy `build/slices` aside.

## Picture checks (`captureViews`)

This is how to check rendering on a machine nobody is looking at (the laptop server, or an
agent). It opens a hidden window and puts the camera at each standard view (`ViewCapture`):
island from the sea, crater, ring, coast, open sea, the pit (ledges, paths, grottos), its
waterfalls (`waterfall-*`), the bottom of Forest Depths' funnel (`forest-funnel`), upper/middle/deep/bottom
shaft, looking up, and for each layer below Forest Depths one view across its shaft and one by
its wall (`gardens-`, `skywalls-`, `mycelium-`, `oceania-`, `deep-` + `shaft`/`wall`), plus the
gardens' dome from below (`gardens-dome`) and its foot (`gardens-foot`). `-Ponly=` picks views by name. It waits
until near
and distant terrain have finished loading and uploading, saves the frame as a PNG and writes
`report.txt` with chunk, GPU MB and quad counts per view.

- Rendering is deterministic: two runs on one machine match pixel for pixel.
- With `-Pbaseline=DIR`, a view fails when more than 2% of its pixels moved by more than 24
  in a channel. The exit code is 1 on a failure or a load timeout.
- For a rendering change, capture a baseline from the commit before it (copy `build/captures`
  somewhere outside `build/`), then compare after. Look at the pictures, not just the verdict.
- The desktop's GPU and the server's software renderer gave matching pictures (2026-12-15), so
  a baseline from one works on the other. Recheck that if shading gets textures or noise.
- On Linux without a display, Mesa's software renderer (llvmpipe) gives OpenGL 4.5, so clip
  control and reversed depth work. Capture mode draws only the finished frame of each view,
  which keeps software rendering fast enough.
