# Checking a change

```
./gradlew test                         # unit tests (generation, chunks, mesher, player physics)
./gradlew bench                        # headless generation / meshing / streaming benchmark, CPU only
./gradlew run --args=--flythrough      # scripted descent, prints frame-time percentiles
./gradlew captureViews                 # renders the standard views to build/captures (hidden window)
./gradlew captureViews -Pbaseline=DIR  # ...compares them with DIR/*.png, fails on a change
./gradlew run --args="--capture=DIR --pose=x,y,z,yaw,pitch"   # capture one view
```

Toolchain: JDK 27, Gradle 9.9, LibGDX 1.14.2 with LWJGL forced to 3.4.3 (`build.gradle`).

## Where each check runs

| Check | Desktop (Windows, real GPU) | Laptop server (Ubuntu, no monitor) |
|---|---|---|
| `test` | yes | yes |
| `bench` | yes | yes; compare runs from the same machine only |
| `captureViews` | yes, ~3 s a view | `xvfb-run -a ./gradlew captureViews`, ~1 min for all 7 |
| flythrough | yes | no: software-rendered frame times mean nothing |
| playing | yes | no |

Performance claims need the flythrough on the desktop. Record the numbers in
[`performance.md`](performance.md).

## Picture checks (`captureViews`)

This is how to check rendering on a machine nobody is looking at (the laptop server, or an
agent). It opens a hidden window and puts the camera at each standard view (`ViewCapture`):
rim, surface into the shaft, upper/middle/deep/bottom shaft, looking up. It waits until near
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
