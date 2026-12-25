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

## Working on something big

There are two ways, and Alex's message says which. If it doesn't, work step by step.

**Step by step** (the usual way, while Alex is around):

- Show something small first, within about an hour: one or two finished examples with pictures (for the shelters, one shelter and two ruins).
  Build the rest once Alex says it's right.
- After about two hours, stop and show where it stands, even if it isn't done.

**All the way** (Alex says to build the whole thing, or is going to sleep or away):

- Don't stop to show or ask. Finish it, and decide open questions by Alex's known taste and the design docs.
- Get one example right first, against what Alex asked for, before making many like it. What would be costly to redo (where things stand, how
  they look) comes first.
- Ask anything that could sink the work before Alex leaves, in one message.
- At the end, show pictures first, then the choices made without Alex, the ones most likely to be wrong at the top.

**Either way:**

- Check lightly while building: one seed, a few views, the tests the change can break. The full check comes once, at the end.
- A big feature starts in a fresh session with a short brief, not in a copy of a long conversation.

## Checking a change

Which checks are possible depends on the machine:

| Check | Desktop (Windows, real GPU) | Laptop server (Ubuntu, no monitor) |
|---|---|---|
| `./gradlew test --tests '*NameTest'` (only the tests named, slow ones included) | yes, ~3 s plus the tests | yes |
| `./gradlew test` (every test not tagged `slow`) | yes, ~30 s | yes |
| `./gradlew test -Pall` (every test) | yes, about four minutes | yes, slower |
| `./gradlew tour` (everywhere once, in a hidden window: fails if anything breaks) | yes, 3–4 min | `xvfb-run -a ./gradlew tour`, slow |
| `./gradlew bench [-Players=a,b]` (generation, meshing, streaming at one spot per layer; CPU only) | yes | yes, compare runs on the same machine only |
| `./gradlew slice [-Paxis=x\|z\|y -Pat=N ...]` (terrain slices with block colours, per-layer report, diff against the last run; CPU only) | yes, ~13 s, a crop ~2 s | yes |
| `./gradlew distantViews [-Ponly=word,...]` (the same places drawn in blocks and in distant terrain, side by side, differences boxed) | yes, ~5–15 s a place | `xvfb-run -a ./gradlew distantViews`, slow |
| `./gradlew distant [-Pseed=N -Ponly=word]` (what near blocks show that distant terrain doesn't, or shows thicker or thinner, at spots in every layer; `DistantTerrainTest` runs it too, on seed 42; CPU only) | yes, ~45 s | yes |
| `./gradlew sites [-Pseeds=42,7 \| -Pcount=N] [-Ponly=water]` (maps of where the town, port, road and ropeway go on each seed, with their streets and building plots, and of its lakes and streams, and how the numbers vary; CPU only) | yes, ~4 s a seed | yes |
| `./gradlew captureViews [-Pbaseline=DIR] [-Ponly=word,...]` (pictures of fixed views; two views per lower layer, named after it; `town-`, `port-`, `building-`, `legs-` and `inside-` for the town, `path-` and `ropeway-` for the way to the port, `lift-` for the stations on the lip, `lake-` and `waterfall-` for the water, `life-` for people, ships and animals; `find-` and `hands-` for artifacts and what a player holds, `cold-` and `mend-` for being cold and getting well, `behind-` for the third-person camera, `meet-` for scenes with the town's people; `wild-` for the creatures below, all the way down; `use-`, `handy-`, `glass-`, `shade-` and `map-` for artifacts at work, `grown-` and `pair-` for augments, `hut-` and `puddle-` for the doors that lead elsewhere) | yes, 2–25 s a view, 878 of them | `xvfb-run -a ./gradlew captureViews`, software rendering, ~1 h for all of them |
| `./gradlew models -Ponly=THIN_EDGE,+STING=0.5@SWORD` (things, and a delver with what has grown into them, drawn from a few sides to `build/models`; CPU only) | yes, ~5 s | yes |
| `./gradlew recordClip -Pclip=raft-walk\|raft-ride\|powers\|floating-rubble\|falling-rubble\|eruption\|station-ride\|ship-comes\|square\|third-person\|move-walk\|move-jump\|move-climb\|move-fly\|move-land\|move-swim\|move-roll\|sword-ways\|sword-eyes\|sword-arm\|sword-leg\|sword-death\|sword-fight\|sword-cat\|sword-clash\|sword-plate\|sword-dead\|sword-axe\|art-SCENE\|art-SCENE-eyes\|art-SCENE-behind\|art-SCENE-low\|art-SCENE-jump\|fight-WEAPON\|fight-WEAPON-eyes\|fight-plate\|fight-bones\|fight-shell\|fight-guards\|fight-parry\|fight-bites\|fight-brace\|fight-shove\|fight-throws\|fight-stone\|fight-arrows\|fight-archer\|fight-one-arm\|fight-armor\|fight-armor-eyes\|fight-armor-hammer\|fight-armor-arrows\|fight-armor-teeth\|fight-armor-quilt\|fight-armor-hide\|quilt-water\|fight-ledge\|fight-lamp\|fight-gang\|fight-gives-up\|fight-delver\|iron-roll\|iron-water\|wild-goats\|wild-terns\|wild-snuffer\|wild-pack\|wild-ox\|wild-cat\|wild-stump\|wild-follower\|wild-fight\|deep-NAME\|night-torch\|night-town\|nightfall\|sound-powder\|sound-farm\|sound-things\|sound-trade\|cold-run\|cold-run-eyes\|mending\|mending-eyes\|hut-through\|hut-through-behind\|puddle-through` (`deep-NAME`: the creatures below the forest, names in [`checking.md`](docs/engine/checking.md#clips-of-play-recordclip); a scripted clip of play filmed at 30 fps, with its sound, to `build/clips/NAME.mp4`; needs ffmpeg) | yes, ~3 min a clip (`station-ride` 8) | `xvfb-run -a ./gradlew recordClip`, very slow |
| `./gradlew swaps [-Pfades=off] [-Ponly=word,...]` (pop-in from level-of-detail swaps along fixed paths: share of the picture changed per frame, worst frames as pictures) | yes, ~1.5 min | `xvfb-run -a ./gradlew swaps`, slow |
| `./gradlew run --args=--flythrough[=town\|foot\|fly\|layers\|places\|play\|all\|SCENE,...]` (frame times, those over 7 ms counted, and what they go on: down the abyss, or in the scenes named in [`checking.md`](docs/engine/checking.md#frame-times-the-flythrough)) | yes | no: numbers would be meaningless |
| Playing it | yes | no |

- **Run only the tests a change can break**, not the whole suite after each edit. Name them with `--tests`, from the table in
  [`docs/engine/checking.md`](docs/engine/checking.md#which-tests-to-run). A changed number or message needs its own
  test class and nothing more (the flying speed: `--tests '*PlayerPhysicsTest'`); a docs change needs none.
  - `./gradlew test`: once, when a change to code is finished and reaches past one package.
  - `./gradlew test -Pall`: once, before committing a change to world generation, `world/voxel` or `life`. Not while working on it,
    and not for anything else unless Alex asks. Nothing changed since the last pass means no rerun.
  - `./gradlew tour`: once, before a change to code is merged into `main`. The tests hardly touch what runs the game and draws it.
  - Tests run side by side and share what is worked out per seed. How to write one that fits:
    [`docs/engine/checking.md`](docs/engine/checking.md#which-tests-to-run).
- A rendering change: capture a baseline from the commit before it (copy `build/captures` somewhere outside
  `build/`), then run `captureViews -Pbaseline=that-folder` after. Look at the pictures, not just the verdict.
  A baseline from either machine works on the other. Details: [`docs/engine/checking.md`](docs/engine/checking.md).
- A world generation change: run `slice` (and a zoomed crop of the area touched) before and after; the second run's
  `-diff.png` and report show what moved. Use `captureViews` for how it looks in the game, at milestones.
  Options: [`docs/engine/checking.md`](docs/engine/checking.md#terrain-slices-slice).
- Anything added to the world must show in distant terrain, as thick as it is, and `DistantTerrainTest` (tagged `slow`: name it, or use `-Pall`) fails if it doesn't.
  Run `distantViews` too: it catches what only looks different (colour, light). A new
  structure adds the places it stands to `DistantAudit.placed`:
  [`docs/engine/checking.md`](docs/engine/checking.md#near-against-distant-distant).
- A new creature or a new weapon: follow [`docs/engine/adding.md`](docs/engine/adding.md), and run `--tests '*WeaponTest' --tests '*ContactTest' --tests '*WeaponInteractionTest'`. They name what is missing.
- Performance claims need the flythrough on the desktop; record results in
  [`docs/engine/performance.md`](docs/engine/performance.md). On the server, say that it wasn't measured.
- On the server, Gradle plus the game use 2–4 GB of RAM next to the live services; don't run two at once.
