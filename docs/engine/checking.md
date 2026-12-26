# Checking a change

```
./gradlew test --tests '*PlayerPhysicsTest'  # only the tests named, slow ones included
./gradlew test                         # every test not tagged slow, ~30 s
./gradlew test -Pall                   # every test, about four minutes
./gradlew bench                        # headless generation / meshing / streaming benchmark, one spot per layer, CPU only
./gradlew bench -Players=mycelium,oceania  # ...only those layers' spots
./gradlew slice                        # terrain slices to build/slices, CPU only, ~13 s
./gradlew distantViews [-Ponly=word,...]  # the same places drawn in blocks and in distant terrain, side by side in build/distant
./gradlew distant [-Pseed=N -Ponly=word] # what near blocks show that distant terrain doesn't, CPU only, ~70 s
./gradlew sites -Pcount=24             # maps of where the town and port go to build/sites, CPU only, ~4 s a seed
./gradlew places [-Pseeds=42,7 -Ponly=hut,edge -Pmost=10]  # shelters and abandoned places: how many, how many one meets, and sheets of them in build/places
./gradlew run --args=--flythrough      # scripted descent, prints frame-time percentiles
./gradlew run --args=--flythrough=town # ...round the square, a station on the lip and the port (town-empty: with nobody there)
./gradlew run --args=--flythrough=stand,walk,over-island,start  # ...in any scenes, by name; also what a frame goes on (below)
./gradlew captureViews                 # renders the standard views to build/captures (hidden window)
./gradlew captureViews -Pbaseline=DIR  # ...compares them with DIR/*.png, fails on a change
./gradlew captureViews -Ponly=gardens,waterfall  # ...only the views whose names contain a word
./gradlew run --args="--capture=DIR --pose=x,y,z,yaw,pitch"   # capture one view
./gradlew models -Ponly=THIN_EDGE,+STING=0.5@SWORD,@SWORD#COIL   # pictures of things and of what grows into people, from four sides, to build/models, CPU only, ~5 s; `fall:20` is a fall of 20 blocks from hitting the ground to standing, `glide:-40` gliding with the nose 40° down, `cloth:GREATCOAT` how that hangs squatting, kneeling, sitting, cowering, rolling, walking and climbing (`cloth:` their own coat, `cloth:servant` a robe; more names in `ModelSheet.bends`)
./gradlew shelfViews [-Ponly=open,new] # the shelf of worlds the game opens with, to build/shelf, ~20 s
./gradlew tour [-Pscenes=town,bag,source]  # everywhere once in a hidden window, some 25 places: fails if anything breaks
./gradlew worldsRun [-Pseeds=42,7,fog -Pstays=8]  # in and out of several worlds in one run: how long the page waits and it stays dark, memory held, a picture of each
./gradlew openingRun [-Pways=sits,angry -Pseed=42 -Pfilms=30 -Phour=23]  # the first minutes played in several ways, to build/opening
./gradlew run --args=--home=DIR        # play with worlds and settings in another folder than ~/.abyss
./gradlew swaps                        # pop-in from level-of-detail swaps along fixed paths (hidden window)
./gradlew swaps -Pfades=off            # ...the same with swaps not fading, to compare
./gradlew swaps -Ponly=cloud          # ...only the paths with a word in their name
```

Toolchain: JDK 27, Gradle 9.9, LibGDX 1.14.2 with LWJGL forced to 3.4.3 (`build.gradle`).

## Which tests to run

Run the tests a change can break while working on it, not everything. `--tests` takes several patterns
(`--tests '*.entity.*' --tests '*RaftsTest'`) and runs slow tests too when they are named.

| Changed | Run (`./gradlew test` with) |
|---|---|
| what is kept in files between starts (`Kept`, `CodePrint`, `KeptWalks`), or a new field in what a town is made of | `--tests '*Kept*Test' --tests '*CodePrintTest'` (~1 min) |
| `settings` | `--tests '*SettingsTest' --tests '*WorldBookTest' --tests '*LibraryTest'`, and `shelfViews -Ponly=settings,settings-ui,settings-keys` for how the book looks |
| `console`, `core` | `--tests '*.console.*'`, and `--tests '*.play.*'` for what a player does with their hands |
| worlds and what is saved (`Worlds`, `Start`, `WorldSaver`, `PlayMode`) | `--tests '*WorldsTest' --tests '*WorldSaverTest' --tests '*PlayModeTest' --tests '*BelowSavedTest'` (~5 s), and `worldsRun` |
| the first minutes, dying for good (`Opening`, `Fitter`, `Fate`) | `--tests '*FateTest' --tests '*OpeningTest'` (~20 s), and `openingRun` with the ways it touches |
| `entity` (moving, swimming, the camera) | `--tests '*.entity.*'` |
| gliding (`Wings`), and the delvers who do | `--tests '*WingsTest' --tests '*GlideTest' --tests '*BreathRideTest'` (`GlideTest` is `delve/Feet` on a line) |
| `model`, `render` | `--tests '*.render.*' --tests '*FineBlocksTest'`, and the picture checks |
| how bodies move (`Pose`, `Gait`, `Moves`, `Motion`, `Actor`) and how clothes hang (`Cloth`) | `--tests '*MotionTest' --tests '*PosturesTest'` (~15 s: everything held, swung or done, squatting, jumping and landing), and `--tests '*LifeTest'` for whoever sits, pushes or works |
| blows, weapons, bow and throwing (`Flick`, `Blade`, `Aiming`, `Swing`, `Weapon`, `Hide`, `Steel`, `Touch`, `Cut`, `Flesh`, `Shots`) | `--tests '*FlickTest' --tests '*SwingTest' --tests '*WeaponTest' --tests '*ContactTest' --tests '*mob.CutTest' --tests '*WeaponInteractionTest'` (~12 s), and `--tests '*FightTest' --tests '*TownTest'` (~40 s) for what it does to people and to the player |
| how people fight, and when they give up (`Wits`) | `--tests '*FightTest' --tests '*TownTest'` |
| meeting other delvers: what they make of somebody, asking for a bag, what is kept (`play/Other`, `Others`, `life/Stranger`); the kinds of them, going along, bodies, word of mouth; artifacts and creatures in their fights (`play/Craft`, `Foe`, `Hunted`); what they hear, and how they mind their own light and noise (`Heed`); how quick they are, and what a dead one leaves (`Spry`) | `--tests '*OtherTest' --tests '*TemperTest' --tests '*CraftTest' --tests '*HeedTest' --tests '*SpryTest' --tests '*LivesTest' --tests '*CareersTest' --tests '*RoundTest'` |
| what the player wears against it (`Armor`) | `--tests '*ArmorTest' --tests '*FightTest' --tests '*SwimmingTest' --tests '*PlayerPhysicsTest'` |
| a new creature's or weapon's place in a fight ([`adding.md`](adding.md)) | `--tests '*WeaponTest' --tests '*ContactTest' --tests '*WeaponInteractionTest'`: every creature against every weapon, whether each weapon touches what it hurts, and what is missing by name |
| `life` | `--tests '*LifeTest'` (~40 s), and `--tests '*TownTest'` (~30 s) for how people answer to what is done to them |
| `mob`, `play/Prey` | `--tests '*.mob.*' --tests '*PreyTest'` (~20 s, most of it `RambleTest`; `*MobsTest` alone ~3 s, `*DeepLifeTest` alone ~25 s: those below the forest, who hunts whom, whether each tell is true, and 150 rounds of rough handling that none may break under) |
| nets and their spinners (with `play/Prey`: silk on somebody, twisting free), heelers and trundlers | `--tests '*NetsTest' --tests '*PreyTest'`, `--tests '*HeelersTest'` |
| a Stiltwalker's walk or round | `--tests '*StiltTest' --tests '*RidesTest'` (~10 s) |
| large birds and nets | `--tests '*SnareTest' --tests '*KiteTest' --tests '*NetsTest'` (~20 s) |
| flocks, kites | `--tests '*WheelsTest' --tests '*KiteTest'` (~15 s) |
| what the Old One pushes, what lies on a back or a log | `--tests '*PartingTest' --tests '*RidesTest'` |
| the water the Old One takes along | `--tests '*TowTest' --tests '*SwimmingTest'` |
| where those below the forest live (`Dens`, `Grounds`, `Roams`) | `--tests '*DeepHomesTest'` (slow: a layer and a seed at a time, side by side) and `--tests '*CreatureCommandTest'` |
| `sound`, `life/Din` | `--tests 'com.example.abyss.sound.*'`, and `--tests '*DinTest'` (~40 s) for what is heard of the town, `--tests '*CallsTest'` of its animals, `--tests '*HandlingTest'` of a player's things, `--tests '*PowersTest'` of rubble |
| `item`, `play` | `--tests '*.item.*' --tests '*.play.*'` (~30 s, most of it `TownTest`) |
| an artifact: a new one, its buttons, price or note ([`adding.md`](adding.md#adding-an-artifact)) | `--tests '*KindsCompleteTest'` (~2 s) names the kind and what it lacks; what it does: `--tests '*ArtsTest'` (weapons), `'*OthersTest'` (in somebody else's hands), `'*HandyTest'` (carried), `'*GrownTest'` (augments), `'*AroundTest'` (anchor, bucket, noon, what is tied to an arrow), `'*NailTest'` (slow) |
| who keeps the shelters, the delvers' fires (`Keepers`, `Keeper`, `Fires`, `Sleep`) | `--tests '*KeepersTest' --tests '*FiresTest' --tests '*LedgerTest'` (~1 min), and `--tests '*PlacesTest'` if a post was moved |
| `build` | `--tests '*.build.*' --tests '*PlayTest'`, and `captureViews -Ponly=base-` for how it stands on real rock |
| `engine/jobs`, `world/stream` | `--tests '*.jobs.*' --tests '*.stream.*'` |
| `world/air`, `world/water` | `--tests '*.air.*' --tests '*.water.*' --tests '*RidingTest'` |
| `light`, the player's lights, what creatures make of them | `--tests '*.light.*' --tests '*LampShadowsTest' --tests '*GlowTest' --tests '*NatureTest'`; Rock-sight Lantern, Dark Lantern and Early Map: `--tests '*SeenThroughTest' --tests '*GlassRockTest' --tests '*DarkBallTest' --tests '*ForesightTest'`; who works and sleeps when, and the lamps: `--tests '*NightsTest'` |
| `world/edit`, `world/power` | `--tests '*.edit.*' --tests '*.power.*'` |
| `world` itself, `world/chunk`, `world/mesh`, `world/lod` | `--tests '*.chunk.*' --tests '*.mesh.*' --tests '*FineBlocksTest' --tests '*DistantNetsTest'` |
| one layer in `world/gen` | that layer's package, such as `--tests '*.gen.roots.*'`; `--tests '*.gen.*Test'` for all layers |
| the pit's wall, ledges or caves, streams on them | `--tests '*FloatingRockTest' --tests '*LedgeTreesTest' --tests '*IslandTest' --tests '*IslandWaterTest' --tests '*GardensTest'` (~40 s) |
| the town's buildings, plan or ropeway | `--tests '*BuildingsTest' --tests '*TownPlanTest' --tests '*TownTest' --tests '*TownTreesTest' --tests '*WayTest' --tests '*LifeTest'` |
| shelters and abandoned places (`gen/places`), or the shapes of the layers they stand on | `--tests '*.places.*'` (~2.5 min), `--tests '*FloatingRockTest'` if a hollow is cut another way (`Hollow`, ~35 s), and `--tests '*RuinsTest' --tests '*DoorwaysTest' --tests '*LeavingsTest' --tests '*Below*Test'` (~1 min) for opening them, what is in them, what moves and what is saved |
| what the world shows from afar, or something added to it | `--tests '*DistantTerrainTest' --tests '*DistantSeamsTest'` (~55 s) |

A change to one value or method usually needs one class out of its row. Then:

- No full suite (`./gradlew test`, `./gradlew test -Pall`) just because a change is finished. Full runs are done later, apart from the
  feature, and catch what the named tests miss. Run one only if Alex asks, or if the change is intrusive enough that you can't name what it
  might break (how chunks are stored, what every layer's generation goes through): once, at the end.
- `./gradlew tour` isn't required either, not even before merging into `main`: the same rule as for a full suite. The tests cover next to
  nothing of `core` and `render`, so for a change there `-Pscenes=NAME,...` goes through only the scenes it touches ([below](#nothing-breaks-tour)).

**Slow tests** carry `@Tag("slow")`, on the class or the method: those that take more than about 3 seconds,
which build whole towns, forests or layers on several seeds. Tag a new one that does. What `@BeforeAll` takes counts too, though the
report leaves it out of each test's time (`NightsTest`: 28 s that no test showed). The plain run leaves them out
(`build.gradle`), so nothing but `-Pall` or naming them runs them.

**Tests run at once**, methods too, in one process on half the processor's threads (`src/test/resources/junit-platform.properties`),
with a heap of up to 6 GB (with 4, `-Pall` ran out of memory on 2026-12-24). An island's water, its town and the great trees are kept by seed, so tests of the same seed share them
instead of each working them out. So, for a new test:

- Keep nothing in a static field that a test changes. Each method has its own instance of the class.
- A test that makes a `Play`, a `Finds`, a `Life` or a `Below` closes it at the end (`play.finds.close()`, `life.close()`, `below.close()`). Each has a thread of its own
  with ground of its own, some 12 MB, which otherwise goes on until the last test: a hundred of those are more than the heap holds.
- Look at several seeds with `@ParameterizedTest`, a seed each, not in a loop: they then run side by side. Use the seeds other
  tests use (42, 1749940626, -1155869325, 431529176) before new ones: a new one costs a whole island.
- Look at many shelters and ruins through `BuiltPlaces`, which builds each once for all tests, not through `Places.in`.
- Look at single blocks through `GeneratedBlocks`, which keeps each chunk, rather than making a chunk for every block.
- A `ProceduralGenerator` that has made chunks keeps some 100 MB. One that needs one for each thread lets its seeds follow each other (`FloatingRockTest`).
- In a parallel stream, make the seed's first `ProceduralGenerator` before the stream, not in it. Otherwise all the pool's threads wait for the seed's water,
  and that waits for a free thread of the pool: the run hangs for good.
- `@Execution(SAME_THREAD)` goes on a method. On a class it makes the class queue up behind all others that have it, and with
  `Lifecycle.PER_CLASS` it isn't needed: those methods follow each other anyway.
- One that goes by real time is `@Isolated`, and waits for all it asserts, not for a sign of it: jobs finish in any order.
- One that takes far longer than the rest gets an `@Order`, so it starts first and isn't left running alone at the end.

Two `test` runs in the
same clone at the same time overwrite each other's results, and one fails with an `EOFException` though no test did: run it again
once the other is done.

## How long each check takes

| Check | How long it takes |
|---|---|
| `test` | ~30 s; `-Pall` about four minutes |
| `bench` | compare runs from the same machine only |
| `slice` | ~13 s for the standard set, ~2 s a crop |
| `sites` | ~4 s a seed |
| `places` | ~30 s a seed to count (`-Pmost=0`), ~1 s more for every one drawn |
| `distant` | ~70 s |
| `distantViews` | ~5–15 s a place |
| `captureViews` | 2–25 s a view, the deep layers slowest; there are 782 (about 50 min for all of them), so name what you need |
| `tour` | 3–4 min |
| `shelfViews`, `worldsRun` | ~20 s and ~1 min |
| `openingRun` | 30 s to 2 min a way, in real time |
| `recordClip` | ~3 min a clip |
| `swaps` | ~1.5 min |
| flythrough | ~30 s to load the town, then 12 to 30 s a scene |
| playing | – |

Performance claims need the flythrough on the desktop. Record the numbers in
[`performance.md`](performance.md).

## Nothing breaks (`tour`)

Goes everywhere once, in a hidden window and with saves of its own in `build/tour`, and fails if the game crashes, a job on another thread fails, the graphics driver complains, what is near a place doesn't load
within 90 s or a picture is empty. It plays the game as `Start` starts it: the shelf, the first minute of a new world (looking at one's feet while the helmet is buckled), then 2.5 s in each of some 25 of the
flythrough's scenes, looking straight up and down, from behind and with F3. It leaves the world and comes back to it. Then it breaks the game on purpose, and checks that the world was saved, the
save from before kept and a report written. Last it takes a few pictures as `captureViews` does, whose scenes of people and play are made in ways of their own.

It says nothing of how things look or how fast they are. A new layer, or a new piece of play with a scene in `BenchmarkScenes`, goes into `Tour.SCENES`; a new kind of picture into `Tour.VIEWS`.

## Frame times: the flythrough

`--flythrough` alone is the descent of old. `--flythrough=NAME,...` plays through scenes instead (`core/BenchmarkScenes`): each is loaded first and
then timed for 12 to 30 seconds, with vsync off. It doesn't touch the saved world.

| Group | Scenes |
|---|---|
| `town` | `square`, `station` and `port`: in circles in the air, the ones measured since the town was built. `town-empty`: with nobody there |
| `foot` | `stand` in the square, `walk` through the streets |
| `fly` | `fall` down the pit from over the town; `over-island` at 250 blocks a second, `fast` over Oceania and `fast-rock` through rock at 2,500, all level and turning |
| `layers` | looking round at one place in each: `sky`, `rim`, `edge`, `forest`, `gardens` (among the floating islands), `throat`, `clouds`, `splinters`, `giants`, `oceania`, `drain`, `boiler`, `source` |
| `places` | looking round at a `shelter` (the Tide House, whose hammer moves) and a `ruin` (a rock room in the Splinters, with its dead) |
| `play` | `base` (many lamps), `rubble` (powers), `eruption`, `bag` and `book` (open) |
| `wild` | `wild-edge`, `wild-forest`: a ledge with whole homes of creatures round one (28 and 42 of them, more than twice what came together in simulated walks), by day and at night; `wild-forest-empty`: the same place with none |
| `deep` | `deep-throat` (at dusk), `deep-cloud-floor`, `deep-oceania`, `deep-boiler`: where most homes of those below the forest lie close together in a layer, with whoever lives there; each with an `-empty` twin, which has no Risers and Sweeps either |
| `all` | all of these |

`start` is the first minute of a new game, from the first frame on. Name it alone.

Options, all in the same `--args="..."`: `--size=2560x1440` (1600x900 unless set), `--hidden` (no window is shown, so it can run while somebody uses
the PC), `--busy=N` (beside another program that keeps N of the processor's threads busy, `debug/BusyComputer`), `--frames=DIR` (a table a scene with
every frame in it: how long it took, how long the main thread worked, the card, and each part) and `--gpu`, below.

**Times to keep come from a shown window**, in front, with nobody at the PC and nothing else running. In a hidden one the main thread waits for the
card at the end of every frame instead of working on the next, so a frame takes the work of both, one after the other: 9.4 ms in the square instead of 5.5
(2026-12-23). Hold hidden runs only against hidden runs. What the main thread works is much the same in both.

Even then one frame every 3.02 seconds can take 5 to 22 ms, all of it waiting in the swap, in a window smaller than the screen. That isn't the game: an empty window that draws nothing
gets the same pauses, each at the end of a burst of work of Corsair iCUE's `Corsair.Service.CpuIdRemote64.exe`, which reads the PC's sensors at that pace. So judge by 1 in 100
and 1 in 1,000 rather than by the longest frame, or look at what the longest went on.

**How it holds up on a busy PC** is a check of its own, since that is when lag shows: `--busy=12` leaves a quarter of the desktop's 16 threads free
and brings the whole PC to about 94%; 16 leaves none. The game comes through if frames stay under 7 ms with 12.

What it prints for a scene:

- **Frames**: the average, half, 1 in 20, 100 and 1,000 over so much, the longest, and how many took **over 7 ms**, which is what a frame has on a
  143 Hz screen, over 16.7 and over 33.3.
- **What the main thread works**: processor time, without what it spent waiting for its turn or the card. This is the game's own share. It holds better on
  a busy PC than times by the clock, but it grows too, because two threads share a core: to 2.3 times with the PC at 94%.
- **What it waits**, for the card or the screen and for its turn on a processor: the PC's share, or the card's.
- Garbage a frame, how many cores all threads took together, collections, and the heap.
- Draw calls and quads, with the shadows' apart, and uploads.
- **The worst frames**, each with the parts that took longest and how long the main thread worked in them. "bloom 52.3, working 0.3" was
  the PC, "working 13.3" the game.
- **Parts** of the main thread's work, the largest first (`engine/profile/Part`).
- **The card**, a frame. With other programs drawing too, or when the main thread keeps it waiting, this is more than the frame costs it. `--gpu` first gives it 16 ms of other
  work a frame, so that it is never kept waiting, and prints what each part really costs it. The frame times mean nothing then.

Holding two versions against each other on a PC that others use: run them in turn, several times, and compare what the main thread works.
Compare flights only if all threads together took about as many cores in both, for else one of them had less to load and draw. The PC's recorder says how busy it was.

## Town and port sites (`sites`)

Draws the island with the town, the port, and the path and ropeway built between them, one map a seed, to
`build/sites/`, with a close-up of the streets and plots of each (`seedN-town.png`, `seedN-port.png`), and prints how much the numbers vary over all of them (`debug/SiteMaps`; those for the road and ropeway are of the rough plan in `IslandSites`). `-Pseeds=42,7` names
the seeds; `-Pcount=N` takes 42 and N − 1 random ones, the same every time, and maps the first 12. A seed missing
a kind of building, or with no ropeway, too little ground to build on or an open harbour is listed as `poor`.

It also draws the slope round the pit with its lakes, streams and falls from above (`seedN-water.png`, 2 blocks a pixel)
and prints how many there are. `-Ponly=water` does only that.

## Shelters and abandoned places (`places`)

Builds every shelter and abandoned place of some seeds and prints, a layer at a time, how many spots have something, how many of them were built and
of what kind (`debug/PlaceSheets`). Then it sends delvers down: the pit's four staircases, and below them eight ways from one spot to the next one further down, and
counts what is within 45 blocks of each: ruins are hidden, and from further off one goes by without knowing. That table is what the rates in
`world/gen/places/Rates` are set by; twelve seeds settle it to about a tenth, one seed says little.

It also says how open they lie: from spots in and over a place, how many of the ways round and up run free for 56 blocks, the mean of 24 places of the
layer and the most of any. In a cave it is a few percent, on a bare ledge 40 to 60. And how much of what was built is in view from the middle of the shaft, which
ought to be about nothing. `PlacesTest.keepsOutOfSight` fails when a layer's mean is over 20% open or one place over 50%, or when more than 14 of 240 blocks of a
place that nobody keeps are in view from the middle.

It also draws up to `-Pmost=10` of each kind (0 for none) on sheets in `build/places/KIND-N.png`: from outside, from its door, and from above with the roof
taken off, with whose it is, how it ended, how old and how broken it is, and where. Drawn on the processor, from the blocks as the game makes them.
A shelter gets a sheet to itself. `-Ponly=` takes words from the names of kinds and layers, or `shelter` for nothing but those. Pieces that seem to hang in the first picture are usually an overhang the camera looks through:
`PlacesTest` fails for any that do hang.

How they look in the game: `captureViews -Ponly=shelter-,place-`.

## Terrain slices (`slice`)

The quick loop for world generation. It generates the chunks a plane passes through with the
real generator, on the CPU with no window, and
draws that plane's blocks in their game colours (`debug/TerrainSlicer`). Output goes to
`build/slices/`:

- `NAME.png`: the slice, with layer boundaries (dashed), axes in
  world blocks and a legend with each block's share. Vertical slices light floors and shade
  ceilings. Horizontal slices circle the configured shaft radius. Zoomed in to 3 px a block or
  more, a faint grid marks chunk borders, which shows seams.
- `NAME-diff.png`, when the slice changed since the previous run of the same slice: everything
  greyed out except blocks that appeared (green), disappeared (red) or changed type (yellow).
- `report.txt`, also printed: for a vertical slice, one row per layer with
  open space, water, the pit's width through x/z = 0 and the main solid blocks (counted over the
  full 32-block thickness of the chunks), plus how many blocks changed there since the last
  run. For a horizontal slice, the block mix and how far the pit is open from (0, 0) compared
  with the configured radius.

Without options it draws the standard set:

- `map`: the island from above, ±4,096 blocks at 8 blocks a pixel, with hillshade, 100-block
  contours and the sea shaded by depth. Its report gives land area, the highest point and, in
  32 directions, the pit edge, ring height, crest height and radius, and coast distance.
- `x0-island`: a cross-section of the island along x = 0 (z ±6,000, y 900 to −1,560, 6 blocks a pixel): the cone in the sea and the pit through the first two layers.
- `x0`: the whole abyss along x = 0 (y 576 down to −13,004, z ±5,800, 8 blocks a pixel), wide enough for the sea.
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
| `-Py=TOP..BOTTOM` | y extent of an `x` or `z` slice | 576..−13004 |
| `-Pscale=N` | blocks a pixel (most common block wins) | 1 |
| `-Pzoom=N` | pixels a block | 1 |
| `-Plabel=NAME` | file name instead of one built from the options | |
| `-Pseed=N` | world seed | the game's (42) |

Generation is deterministic, so a rerun with no code change reports "no change". To compare
against an older state, run the same slice there first, or copy `build/slices` aside.

## Near against distant (`distant`)

Finds what is there near by but missing from distant terrain, or thicker or thinner in it (`debug/DistantAudit`), whatever it is:
nobody has to tell it what was added. At
each spot it builds a 256-block box twice, from chunks and from distant voxels of 2, 4, 8 and 16 blocks, and looks
at both from above, below and the four sides. It compares how much of each view every material covers,
whether patches of the view show another shape altogether, and how thick thin things look: where a material fills
less than a third of a patch of the view (nets, vines, poles, shelves from the side), how many times as much it fills
from afar. Blocks made of quarter cubes count for just what the cubes cover. The first nets drawn in distant terrain,
a whole voxel a strand, come out 6 times too thick and fail; the limit is 2.2 times in 2-block voxels. The spots are named ones, three picked by
hash in every layer, and one for each thing `placed` lists; every material has to turn up at one of them. At the shelters and abandoned
places only what they change counts: what the bare ground there shows as well is in the printed table ("the ground's own"), not a finding.

`DistantTerrainTest` (tagged `slow`, so with `test -Pall` or by name) runs it on seed 42 and fails on any finding. When it does:

- Something new is missing: draw it in the distant path
  ([how](world_generation.md#distant-terrain-sampling)).
- Something is too thick: make its distant voxels `FINE` and give their cubes in `fineCube`, as the nets and the Hollow's
  fungus do.
- It really can't be seen from that far: add a `Waiver` with the reason. There are few; keep it so.

It allows a good deal: small things (2% of a view near by, 6% in 16-block voxels) aren't asked for, and a
material may shrink to 45% of its near cover in the smallest voxels, 15% in the largest. 32-block voxels
aren't compared, nor colours, light, plants, falls (drawn whole at any distance) or creatures. `distantViews` looks at those.

## Pictures near against distant (`distantViews`)

Finds what *looks* different in distant terrain (`core/DistantCapture`), at the same spots (one of the three picked in each
layer), so a structure listed in `DistantAudit.placed` is in it too. It finds a place with a clear view about 160 blocks off and draws it
twice: with the normal render distance, where it is blocks, and with the smallest, where it is 2-block voxels. Those really begin
three times as far off, so both pictures are shrunk to a third, then compared in tiles by colour and contrast. The two go side by
side to `build/distant/PLACE.png`, blocks on the left and the tiles that differ boxed on the right; `report.txt`
lists the places, the most different first, each with its `--pose`. It fails when more than 10% of a place's tiles differ, or more than
`KNOWN` allows where the reason is known. It isn't part of `test`, since it needs a window: run it after
adding something to the world or changing how distant terrain is drawn or lit. Only 2-block voxels are compared.

## Picture checks (`captureViews`)

This is how to check rendering without anybody looking at the screen (an
agent does). It opens a hidden window and puts the camera at each standard view (`ViewCapture`):
island from the sea, crater, ring, coast, open sea, the pit (ledges, paths, grottos), its
waterfalls (`waterfall-*`), the lakes and their vales (`lake-*`; these two are placed by the seed's water, so they follow it when it changes), the bottom of Forest Depths' funnel (`forest-funnel`), upper/middle/deep/bottom
shaft, looking up, and for each layer below Forest Depths one view across its shaft and one by
its wall (`gardens-shaft`/`-wall`), plus the gardens' dome from below (`gardens-dome`) and its foot
(`gardens-foot`), and two or more views per layer below: `throat-shaft`/`-wall`/`-cave` (a cave's mouth from the shaft)/`-cave-room` (inside it), `cloud-above`/`-below`/`-banks` (across the banks of cloud under the deck),
`cloud-gorge` (down into a gorge), `cloud-spires`/`-spires-low` (the spires among the banks, from above and from the land), `splinters-mountain` (the Hollow's mountain from out on the land)/`-stump` (down onto the stump on the summit)/`-stump-foot` (up at the stump from beside it)/`-roots` (over the root land)/`-ground`
(among the roots)/`-tubes` (the dead tubes down the mountain)/`-root-inside` (down the behemoth root, past its fungus), `splinters-pillars` (the jointed pillars from the land), `splinters-tunnel` (a tunnel's broken stump on the land), `forest-tunnel` (up at a tunnel's mouth under the ceiling), `forest-dome`, `forest-giant`,
`forest-ceiling` (roots along the ceiling), `forest-roots` (across the ceiling from just under it: the mother tree's roots), `forest-bridges` (limbs and arching roots between trees), `forest-canopy` (on top of it), `hollow-trunk` (the dead tree's
trunk in the forest), `hollow-inside` (down the hollow, past its shelves of fungus),
`oceania-under-canopy` (the gap between canopy and sea), `oceania-crown` (the mother tree's dead crown over the sea), `oceania-trunk-end` (up at the trunk's broken end and the crown from close under it), `oceania-shore`/`-whirlpool`, `sea-*` (`SeaScenes`: the sea at a time of the tide each view sets for itself: `sea-island-*` and `sea-beach-*` at low and high tide, `sea-line` and `sea-jam` the foam lines and driftwood, `sea-surge`, `sea-skimming` (just under the surface, looking along it), `sea-geyser-falls`, `sea-bed*`, `sea-crown-*` the mother tree's crown on the bed, `sea-grove`, `sea-brine-timber`), `breath-out`/`-lull`/`-in` (the Throat with the wind up, still and down), `drain-shaft`/`-wall`, `boiler-floor`/`-crystals`, and
`source-core`. The `town-*`, `port-above`, `port-rocks` (shore rocks level with the sea, which must stay dry), `building-*` (one of each kind, at its door), `legs-*` (the tallest legs, from downhill), `path-*` (walking the path to the port, onto its longest bridge and into its longest tunnel), `ropeway-*` (beside a tower), `lift-*` (the stations on the lip and below), `life-*` (people, ships and animals, each at a time when there is something to see; `life-with-ROLE`, or `life-with-ROLE-2` for the second of them, from beside whoever that is, wherever they are then) and `inside-*` views, and `hq-*` (the delvers' house from outside and in, without what `Play` puts there), find their
place from the plan. `grave-LAYER-HOW` have a body the layer grows over (`core/GraveScenes`), from `early` over `half` and `full` to `ground` (closed over) and `dug`. `find-*` look at an artifact lying in the abyss, `hands-*` at what a player holds, up close and laid out from the bag (`hands-behind`: that in third person; `hands-bag-low-behind` and `hands-chest-low-behind`: with a wall behind the camera, so that they stand low on the screen, and `-under-behind` under it; `hands-dark` and `hands-lamp`: a cave without a lantern and with one; `hands-rope`: a rope tied to a peg, over an edge). `glass-*` are the Rock-sight Lantern (`LampScenes`): a hollow behind three blocks of rock, with finds in it (`-cave`, and `-without` or `-covered` the lantern), a curtain-cat, water, lava, water under the floor, nothing (`-solid`), in third person, one set down and seen from the other side, and by day on a ledge and in a meadow. `shade-*` are the Dark Lantern, in a cave and on a ledge, from inside, `-behind` and from `-far` off; `map-*` the Early Map over a pit, a wall, a sealed cave and the front of a base. `cold-*` are somebody cold on a ledge in the Cloud Floor's deck, and wet (`-before`: face to face), and `mend-*` what mends and how it looks at work. `use-*` are things put to use (`AroundScenes`, `-side`: seen from beside them): the Breath Anchor in the air, the Nail through somebody and through a goat, the Joint Pick against plate, somebody in the Upward Bucket's water, Bottled Noon in a face, and a torch, a rope and a Quickthorn on an arrow. `handy-*` are the useful artifacts and the trinkets at work (`HandyScenes`), `grown-*` the augments and what R does with them, and `pair-*` two of them grown together (`GrownScenes`). `book-*` are the knowledge book (`BookScenes`): empty, a beginner's after the town's ledger (`book-copied-*`), after a few trips, with everything in it (`-many`, `-arms`, `-small`, `-rare`, `-grown`), creatures of an upper and a deep layer, with the pen at work, crossed out, and somebody reading, from behind. `base-*` build a base in a hollow of the Forest Depths with real clicks, step by step (named alone, one builds what comes before it first; the log says when a click built nothing). `behind-*` are the game's own third-person camera (`CameraRig`, `Kind.BEHIND`): with room, looking down, up from the ground, so close that the player fades (`behind-fades`), and in a cave. `keep-HOUSE` are those who live in the shelters (`KeeperScenes`; HOUSE: `stove`, `low`, `tether`, `wind`, `rain`, `bracket`, `hanger`, `tide`, `bell`, `last`), `-talk` with one of them, `-dark` nine days after nobody keeps it, `-bed@23` at night, `wind-`, `tide-` and `last-relic` their blood relics, `keep-low-shop` and `keep-stove-sells` buying and selling, `keep-bell-in` before an eruption, `keep-fire@22` somebody by their fire, `-talk`, and `-false` after sleeping there. `hut-LAYER` is one of the old hut's doors in a layer, seen by one's own lamp, and `-mouth` the way to it; `hut-inside*` the room behind all of them; `puddle-1` to `-4` the deep puddles from the top down, `puddle-inside-up` from the bottom of one, `-floor` along it, `-neck` right under the hole. `shelter-NAME`, `shelter-NAME-inside` and `shelter-NAME-outside` look at the ten shelters
(the Wind Door also shut, and down the tide house's shaft), `place-LAYER-KIND` at a spread of abandoned places and `place-LAYER-dead` at a body, each the one nearest the
middle of its layer, from wherever it can be seen (`PlaceViews`); with `-outside`, at the mouth of the hollow it is in, as somebody who comes by sees it. A view says so when the seed has none of what it is after. `meet-*` are little scenes, played out before the picture is taken
(`TownScenes`): talking, a shop, a table, a chest, caught as a thief, hunted, feared, hurt (`meet-hurt`, `-limping`, `-cracked`, `-heat`), dead with the settings open (`meet-settings`), dead and made again (`meet-relic`, `-falling`, `-body`, `-waking`, `-made`, `-taking`), before the leader (`meet-leader`, `-eating`, `-swallows`), at the hall's store, with the smuggler (`meet-smuggler`, `-wares`) and their contact (`meet-friend`), in the delvers' house (`meet-begin` is where a new game starts, `-helmet-reached`, `-helmet-lifted` and `-helmet-cleaned` the next helmet taken from the table to be rubbed clean, `-house`, `-ledger`, `-writing`, `-notices-*`, `-glows`, `-glow-blue`, `-fire`, `-arch`), at the door of a house (`meet-door`, `-door-opened`, `-door-within`), and a house broken, half put back, being worked at and whole again. The last four are one story,
told in order when named together (`-Ponly=meet-broken,meet-mending,meet-workers,meet-mended`); one named alone breaks the house first. Six more stand a player on the Cloud Floor, for the size of things:
`player-eye-spires` and `player-eye-blocks` at a player's eye height (1.62) on the ground, and
`player-third-spires`/`-pile`/`-open`/`-blocks` behind the player's figure
from 6 back and 2.4 up. These views (`View.Kind` `EYE` and `THIRD`) give a point to look down
from for the ground, found from the generator. `model-walker` (`Kind.MODEL`) stands a mushroom
walker on the ground by the pit's path and looks at it from 4 away, for models. `-Ponly=` picks views by name. It waits
until near
and distant terrain have finished loading and uploading, saves the frame as a PNG and writes
`report.txt` with chunk, GPU MB and quad counts per view.

- **At another hour:** a name may end in `@` and an hour, with `n` for a night without a moon: `-Ponly=square@22,forest-shaft@13,light-torch@23n`. Without one it is late afternoon, as it always was.
  `light-*` are the lights a player has, in the hand and `-behind` in third person; `eyes-*` animals that look into a lantern.
- Rendering is deterministic: two runs on one machine match pixel for pixel. Pictures have the game's smoothed edges and its grain since 2026-12-24:
  against a baseline from before that, most pixels are a step off, and about a third of the views fail only for their edges (23 of 65; at most 6% of the pixels moved by more than 24).
  Take a new baseline from a commit that has them.
- With `-Pbaseline=DIR`, a view fails when more than 2% of its pixels moved by more than 24
  in a channel. The exit code is 1 on a failure or a load timeout.
- For a rendering change, capture a baseline from the commit before it (copy `build/captures`
  somewhere outside `build/`), then compare after. Look at the pictures, not just the verdict.
- Pictures may differ slightly between graphics drivers, so use a baseline from the same machine. Plants sway with the
  water's clock, which captures hold still.
- On Linux without a display, Mesa's software renderer (llvmpipe) gives OpenGL 4.5, so clip
  control and reversed depth work. Capture mode draws only the finished frame of each view,
  which keeps software rendering fast enough. The 4 samples a pixel for smooth edges (since 2026-12-24) must make it slower; by how much hasn't been measured.

- **Creatures** (`wild-*`, `core/WildScenes`): each view finds where some of a kind live, stands a player there, and lets time run until it does what the view is named after (`wild-ox-warns`, `wild-stump-gapes`, `wild-cat-pounces`, ...).
  A view that can't get it to says so in the log. Those below the forest are in `core/DeepScenes` and are named the same way (`wild-hoppers-leap`, `wild-limpets-shut`, `wild-undershadow-rises`, `wild-ventworms-in`, ...), some with a second person who holds a lamp beside it, where nothing else gives light.

## Clips of play (`recordClip`)

`./gradlew recordClip -Pclip=NAME [-Psize=1280x720] [-Pframes=keep]` films a scripted bit of play
(`core/ClipRecorder`) and makes `build/clips/NAME.mp4` with ffmpeg. The frames, about a megabyte each, are
saved in `build/clips/NAME/` and deleted once the film is made; they stay if ffmpeg is missing or fails, or with
`-Pframes=keep`, to look at them one by one. It's for seeing motion, which still pictures can't show. The game runs
in a hidden window at a fixed 30 frames a second of game time, however slowly each frame is
drawn, so a clip comes out the same every run. The player's keys come from the script, and a
film camera circles the player in third person (or, for a clip at a fixed place, films through their eyes; `third-person` with the game's own camera behind them). It waits for the terrain to load before the
first frame. It has the game's sound, worked out frame by frame like the picture; `build/clips/NAME/sounds.txt` says when each began, `playing.txt` what plays all along.

- `sound-powder` (a keg is lit in a meadow, 14 s), `sound-farm` (a farm by day, 20 s; its animals are silent until they are recorded), `sound-things` (six things taken up and let fall, coins, the bag, 19 s), `sound-trade`
  (bought and sold at the smith's, 13 s): to listen to (`core/SoundClips`).
- `raft-ride`: standing on one of Oceania's floating logs as it rides the swell (14 s).
- `raft-walk`: walking, jumping, turning, running back and stepping towards the edge on a log
  (18 s).
- `powers`: blast, cut, lift and dissolve on a ledge of the Edge (14 s).
- `floating-rubble`: a blast in the Hanging Gardens, the rubble hanging in the air and settling again (16 s).
- `eruption`: Oceania's geyser from 640 blocks off, from breaking through the sea to its cloud leaning away (32 s).
- `breath-front`: somebody falling down the Throat when the out-breath's front comes up it (16 s). `deep-flock-lands`: a flock comes down on the wall there before it, and holds on (40 s). `deep-flock-blown`: something goes off by a flock that sits there in the gale (18 s). `deep-kites-blown`: kites frightened off the wall in it (11 s).
- `geyser-up`: somebody in the whirlpool's core when it erupts (26 s).
- `art-fall`, `art-fall-harpoon`, `art-fall-grapnel`: a long fall lying on the air, upright for two blows of a sword, a harpoon thrown and called back, or a grapnel, and the ground. `art-fall-7`, `-12`, `-20`, `-30`: falls of so many blocks that hurt and don't kill, and getting up from each (7.5 s). `fight-falls-eyes`: somebody else hurled up high, limbs trailing, and down again (12 s).
- `station-ride`: on foot in the car of a station on the lip, down to the ledge (about 75 s; 8 minutes to film).
- `ship-comes`: the trading ship coming in to the jetty (32 s). `square`: people in the square before the town hall (16 s).
- `third-person`: the game's own third-person camera on the meadow (12.6 s): on, to the right, back towards the camera, the view round a standing player, a run and a jump, and the view up from the ground.
- `hut-through`, `hut-through-behind` and `puddle-through`: in at the old hut's door and out again, through their own eyes and from behind, and down through a puddle and up again (`core/WayClips`). What to look for is
  whether one notices the frame in which they are moved.
- `cold-run` (the same way run warm, then freezing) and `mending` (Mending Thread, seven times as fast as it is, then Mending Hands), each also through their own eyes with `-eyes`: `core/ColdClips`.
- `night-torch` (a torch carried through the Forest Depths without a moon, thrown, and picked up again), `night-town` (over the square with a lantern at 22), `nightfall` (18:12 to 22:42 over the town in fourteen seconds):
  light that moves, from `core/NightClips`.
- `fight-armor`, `fight-armor-eyes`, `fight-armor-hammer`, `fight-armor-arrows`, `fight-armor-teeth`: a sword, a hammer, arrows and claws against somebody in iron plates; `fight-armor-look`, `-side`, `-back` and `fight-armor-look-beaten` only show them;
  with `fight-armor-quilt` or `fight-armor-hide` in place of `fight-armor` it is the quilted coat or the boiled hide (`fight-armor-quilt-hammer`); `iron-roll` and `iron-water` are a run and a roll in them, and the way to the bottom of the sea, `quilt-water` a swim in a coat that fills;
- `move-walk`, `move-jump`, `move-climb`, `move-fly`, `move-land`, `move-swim`, `move-roll` (crouching, a roll, and three in a row, the third a stumble): how the player's body moves, from beside them (`core/MoveClips`): walking, running, stopping and turning;
  jumps and landings from different heights; a rope and a wall; hovering, flying, banking, diving and stopping; coming down out of flight onto their feet; and swimming (9 to 23 s). Look at the frames in sequence too (`-Pframes=keep`), not only at the film.
- `fight-WEAPON` and `fight-WEAPON-eyes`, for every constant of `life/Weapon` in small letters (`fight-hammer`, `fight-joint-pick-eyes`; a new weapon has them by itself): its quick and heavy blows and a thrust on somebody who stands there, from beside and through their own eyes (`core/FightClips`, 10 s each).
  Besides those `fight-plate`, `-plate-pick`, `-plate-spear`, `-plate-arrows` (a guard in plates), `-bones` (an arm and a leg broken by a hammer), `-shell`, `-shell-eyes`, `-shell-pick` (a packwearer in a pen), `-guards`, `-parry`, `-bites`, `-brace` (weapons held up against staffs, a sword, a cat and an ox), `-shove`, `-throws`, `-stone`,
  `-arrows` (each of throws and arrows with `-eyes` too), `-archer`, `-axemen`, `-spearmen` (what others do with theirs), `-one-arm`. People who think: `fight-ledge` (pushed off one), `fight-lamp`, `fight-gang` (three; these with `-eyes` too), `fight-gives-up`, `-gives-up-leg`, `fight-delver` (one who rolls). Faster while working on one: the program argument `--near` loads only what is near, so the horizon looks bare.
- `art-*`: the artifacts one fights with, on a sand floor by the town (`core/ArtClips`, 7 to 14 s each): `art-thin-wall`, `-thin-tree`, `-thin-parry`, `-thin-plate`, `-thin-ox` (The Thin Edge through rock, a trunk, a raised sword, a guard in plates and an ox's leg), `art-knives`, `-moon`, `-crescent`, `-harpoon` (Give and Take), `-harpoon-wall` (it pulls them up a wall), `-whip` and `-backbone` (The Backbone: its lash, and winding round arm and leg),
  `-last-word`, `-last-word-close` (bracing), `-hammer`, `-fist`, `-standing`, `-light`, `-grudge`, `-downstroke`, `-glutton`, `-glutton-close` (its mouth), `-glutton-eats` (what it bites out of a goat, a crab and a guard in plates). Each also with `-eyes`, through their own eyes with the ring and the crosshair, and with `-behind`, by the game's own third-person camera. `fight-WEAPON` shows only the blows of the same weapons.
  With `-low` or `-jump` after a scene's name they squat all the while or jump again and again, in every one of them: `art-moon-low`, `art-fist-jump-eyes`. With `-eyes` the camera is the game's own, and goes up and down with them.
  What moves and isn't a weapon has its scenes in `core/ArtMoves`: `art-anchor`, `-umbrella`, `-stair`, `-candle`, `-breath`, `-bucket`, `-rain` (Small Weather), `-coat`, and grown in `-silk` (Spinneret), `-boulder`, `-shins`, `-ram`, `-paw` (Ram Brow from where they stand, against what is too thick), `-storm`, `-moult`, `-mantis`, `-glide`, `-glide-dive` (down for speed, up until it is spent, and level). `art-grapnel` (thrown, hauled in, climbed), `-grapnel-back` (called back over a roof, and again with a sword in hand), `-grapnel-swing` (a hanging one leapt at, swung on and climbed meanwhile), `-grapnel-slips` (the hold tears out), `-rope-top` (off a rope over an edge), `-grave` (the layer grows over a body, and it is torn free) and `-blast` (a keg goes off beside oxen) are there too. `art-every` puts everything that is carried into the hand, one after the other, and `art-every-grown` grows every augment in while they turn round.
  A new one is an entry there or in `ArtClips`: what is in their hand, where the camera stands, what is built first, and what they do at which frame.
- `sword-ways`, `sword-eyes` (every blow with the sword, from outside and through their own eyes), `sword-arm`, `sword-leg`, `sword-death`, `sword-fight`, `sword-cat`: what a cut does to somebody and to a creature; `sword-clash`, `sword-axe` (a blow that meets the sword they hold out), `sword-plate` (a guard's plates), `sword-dead` (hacking at somebody dead) (`core/SwordClips`).
- `wild-goats`, `wild-terns`, `wild-snuffer`, `wild-pack`, `wild-ox`, `wild-cat`, `wild-stump`, `wild-follower`, `wild-fight`: meeting each of them, from behind the player (`core/WildClips`): how it moves, how it hunts, a lamp covered and uncovered before the stump, a follower stopped with meat, and a fight with one (10 to 23 s).
- `delver-friend`, `delver-robber`: meeting another delver in the Forest Depths through the player's eyes, with what is said; `delver-robber-front` is the second from outside (`core/DelverClips`, about 33 s). `delver-hides`: one gets behind something, looks the player over and leaves; `delver-strikes`: one does the same and then strikes without a word. By night, `delver-lured`: one creeps up to a lamp that was put down; `delver-hush`: one who goes along covers their lamp and crouches as the player does, and stops at a noise. `delver-away-legs`, `-away-springs`, `-away-silk`: one has had enough and gets away from the player, who runs after them; `delver-quick`: the same quickness in a fight; `delver-dead`: going through what one had. `delver-news`: asking one of them whom they have seen. `delver-afar`: a lamp on a ledge at night, and over to whoever carries it; `delver-afar-over`: the same from the other side of the abyss.
  `delver-wary`, `-needy`, `-rope` (somebody who goes along comes down a cliff on their own rope) through the player's eyes; `-false`, `-beast` (a friend and a cat), `-two` (a friend and a robber) and `-arts-crescent`, `-line`, `-whip`, `-moon`, `-knives`, `-wind`, `-downstroke`, `-edge`
  (what they have found, used on somebody who stands there) from outside (`core/MeetClips`).
- Not a clip: `play/Soak` (a `main` among the tests: seed, layer, seconds, `lives`, `along` or creatures' names) lets a layer's delvers live, travel or be hunted in the real terrain without drawing anything, and writes down what came of it.
- `deep-NAME` (`core/DeepClips`), for those below the forest: `throat-dusk`, `gliders`, `kites`, `kites-net` (home round a net), `kite-caught`, `spinner`, `spinner-mends`, `spinner-spins`, `limpets`, `sweeps`, `sweeps-ledge`, `flock-throat`, `flock-old`, `flock-splits`, `flock-lands`, `flock-blown`, `kites-blown`, `flock-crag`, `risers`, `hoppers`, `tumblers`, `knocker`, `listener`, `heelers`, `trundler`, `stilt`, `stilt-ridge`, `stilt-rough`, `stilt-feet`, `stilt-under`, `stilt-back`, `floaters`, `seamsnake`, `falseshelf`, `borers`, `swingers`, `podfall`, `undershadow`, `logback`, `leafwhale`, `eels`, `oldone`, `oldone-back`, `oldone-logs`, `oldone-swim` (somebody floats at its side), `oldone-after` (behind it), `lilies`, `climbers`, `climbers-leap`, `climbers-ride`, `ventworms`, `crab`, `kettleback`.
  Some are watched by nobody (the creatures don't know of the camera), in the others somebody meets them; with `-eyes` after the name (`deep-spinner-eyes`) those are seen through that person's eyes. The camera finds its own way round whoever it is about, and stands nearer where there is no room (~1 min each).
- `book`: the knowledge book taken out, leafed through, written in and put away, by the mouse on what is on the page (15 s).
- `falling-rubble`: a blast in the Throat's wall, looking down after the rubble (10 s).
- `meadow-wind`: grass by the pit's lip in the wind (8 s), and `waterfall`: a cascade over the lip (6 s).
  Both start 2,900 s into the clock's hour, where motion that wrongly multiplies the time by
  something that varies shakes; at the usual 120 s it hardly shows.

The raft clips pick the thickest log near the `oceania-rafts` view that has a stretch free of mushrooms
long enough for their path. New clips are a name, a start time, a script of held keys and a
camera or a place (`Clip.at`), in `ClipRecorder.CLIPS`.

## The first minutes (`openingRun`)

Makes a new world in a folder of its own and plays its beginning in real time, in a hidden window, saving pictures and printing what is said, when, and how things stand (`debug/OpeningRun`). Each way
is a delver who does something else:

| Way | What they do |
|---|---|
| `sits`, `hears` | Sit still and look round; hear all of it and take the bag |
| `angry`, `annoyed`, `defeated`, `amused`, `worried` | Up in the first second, out of the door, look back, and come in again, with whoever fits the helmets taking it that way |
| `hits` | Hit them in the middle of a sentence |
| `blood`, `never` | Give their blood before being told; never do, and die |
| `quits` | Put the world away with the helmet half on, and again in the middle of the talk |
| `hard`, `wall` | The same in a Hard world, up to the arch; die three times and go to the Wall of Names |
| `clip` | Look about, get up, walk out: for filming |

`-Pfilms=SECONDS` saves every other tick as a picture in `build/opening/film-WAY`, for ffmpeg at 30 frames a second.

## Pop-in (`swaps`)

`SwapRecorder` flies fixed paths in a hidden 960×540 window at playing speeds (flying over the
island, falling through the Gardens at 30 and 70 blocks/s, walking and fast flying there, falling
out of the Throat through the cloud deck and banks, flying level through the banks and climbing
through them, falling down the Drain; the cloud and Drain
paths take their heights from `Layer`, so they follow the layers), stepping time by exactly 1/60 s a frame, fades included. Each frame it draws the
scene twice from the same camera: before that frame's streaming, uploads and fade progress, and
after. Water and plants hold still, so the pixels that differ are what swaps between levels of
detail changed that frame, with the camera's own movement taken out. A pop is one frame with many
changed pixels, a fade the same change spread over many frames, a gap a patch going to sky.

`-Ponly=cloud,drain` flies only the paths whose name contains one of the words.

`build/swaps/report.txt` (or `build/swaps-nofade/` with `-Pfades=off`) gives, per path, the share
of the picture changed per frame (mean, p99, max, frames over 0.5 % and 2 %), how far from the
camera near chunks arrived, and the six worst frames with what happened in them (`nearNew`,
`octOut`, ...). Their pictures are `worstN-before.png`, `-after.png` and `-marked.png` (changed
pixels red). `ABYSS_SWAP_FRAMES=segment:from-to[:step]` in the environment also saves those
frames to `frames/`, to watch a stretch as a clip. A pixel counts as changed when a channel moves
by more than 32 of 255. Streaming runs in real time on worker threads, so runs differ a little.
The frames are drawn as fast as they can be, so a version that draws faster also flies faster and leaves
the loader less time: its near chunks arrive nearer, though the loader is no slower.
