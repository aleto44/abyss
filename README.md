# abyss

A voxel adventure game in Java 27 + LibGDX, set in a vast vertical abyss with distinct layers:
go down for artifacts, survive, and climb back up with what you found.

```
./gradlew run                          # play
./gradlew run --args=--world=test      # straight into the world saved as "test" (in ~/.abyss/saves), past the shelf of worlds
./gradlew run --args="--world=friends --party=few"   # a new world with enough to find for 2 to 4 (alone, few, many)
./gradlew run --args=--home=DIR        # with worlds and settings in another folder than ~/.abyss
./gradlew run --args=--flythrough      # performance run: surface to the bottom layer
./gradlew run --args="--pose=0,450,-1100,90,-25"   # start at x,y,z facing yaw,pitch (noclip)
./gradlew bench                        # headless engine benchmark
./gradlew slice                        # terrain slices to build/slices/*.png, CPU only, no window
./gradlew captureViews                 # render fixed views to build/captures/*.png, no window shown
./gradlew captureViews -Pbaseline=DIR  # ...and fail if a picture changed from DIR/*.png
```

If the game crashes it saves the world and writes what happened to `~/.abyss/crashes`.

Needs JDK 27 (Gradle's toolchain finds it; Gradle itself runs on 17 or newer). On a Linux
machine with no monitor, run `captureViews` under `xvfb-run -a` with Mesa installed.

The game opens with a shelf of books, one for each world: click one to open it, or New World, on the left, to begin another. Under the pile of worlds lie the settings: sound, graphics and the keys. In a world, Esc opens that world's own book: keep playing, pause, put it back on the shelf, or change the settings. Esc again closes it.

Controls, as they are until you change them in the settings book: WASD move · Space jump / fly up / swim up · Ctrl crouch / fly down / dive · Shift sprint · Space twice roll · F shove · hold the right button to guard · hold G and let go to throw · `/fly` fly / walk · wheel camera nearer or further (all the way in: first person; out again: third) · Alt+wheel fly speed (while flying) · F5 third person · N noclip · [ ] render distance · PgUp/PgDn ±256 blocks ·
Home back to the delvers' house · L distant terrain · C cave culling · K shadows · B bloom · P plants · M put a model down · V vsync · F3 debug overlay ·
F4 smooth edges · F11 full screen / window (it stays as you leave it) · Enter or / console · Esc this world's book: pause, settings, leave

Your hands: E take, talk, open or close a door · LMB strike, take, buy · RMB use what you hold or set it down (hold it to put an augment into your body) ·
G drop · Alt+wheel (while walking) next thing in hand · 1–9 answer in a talk · hold X look closely ·
R what has grown into you (stream through a wall, gather mist), and the wheel meanwhile: another of them · RMB with a bow: tie a torch, a rope or a Quickthorn to the arrow · hold jump glide or cling ·
T cover your light, or uncover it, and put a bare blade into its sheath · Z sleep until it is light, or dark, where it is safe

Every artifact, button by button: [`docs/game/controls.md`](docs/game/controls.md).

The bag: Tab opens and closes it (in a shop: buy or sell). It hangs in the air round you. While it, a chest or a shop is open the mouse is a pointer and the view stays where it is; you can still walk and jump. Esc or E closes it, and the
mouse looks round again · LMB take a whole stack, lay it down, or drag it · RMB take half a stack, or lay down one; on a single thing of yours, put it on, hang it up or take it in hand · Shift+click straight
across, wherever it fits · R turn it round · G, or let go of it outside: drop it

Building: Q takes the pouch out and puts it away · wheel or 1–9 what to build · RMB build · LMB take down · R colour of a lamp or banner

The knowledge book: J opens and closes it · LMB a slip, a flag or a corner to leaf (or wheel, or left/right arrow); a line or blank paper to write there; drag across words to cross them out, and back ·
Enter puts the pen down · Esc drops what you were writing, or closes the book

H turns the hands to blocks and back, for building and testing: LMB mine · RMB place · 1–9 or Alt+wheel pick block

Console: Enter opens it, Esc closes it, Tab completes, Up/Down recall. `/tp <layer>` (a name, part of
one, or its number: `/tp gardens`, `/tp 7`) or `/tp x y z [yaw pitch]` (`~` = where you are), `/layers`,
`/where` (prints a `/tp` back to here), `/up`/`/down [n]`, `/spawn`, `/fly`, `/speed [n]` (fly speed), `/noclip`, `/rd [n]`,
`/block [name]` (a block to build with), `/grow [days]` (age the world, so digging grows over),
`/power [cut|blast|dissolve|lift|grow|off]` (a destructive power on the left mouse button), `/sound [name]` (plays a sound, or shows what is playing; also `list`, `volume 0-100`, `mute`, `reload`), `/give NAME` or `/item NAME` (anything there is, into your hands), `/artifacts [weapons|utility|augments|small] [know]` (all of them laid out before you), `/wear [augment|all|none] [0-100]` (an augment into your body, grown so far),
`/finds [go|only]` (the nearest artifact nobody has taken), `/save`, `/breath [stage]` (the breath and wind here, or jump to `eruption`, `out`, `lull`, `in`,
`warning`), `/time [hour|dawn|noon|dusk|midnight|hold|go]` (the hour, or another one), `/calm` (the town forgets what you did and is no longer afraid of you), `/clear`, `/help`.

Docs: start at [`docs/README.md`](docs/README.md). Checks and where they run:
[`docs/engine/checking.md`](docs/engine/checking.md).
