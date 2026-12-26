# abyss

A voxel descent game in Java 27 + LibGDX (LWJGL3). Start with [`docs/README.md`](docs/README.md); the engine is
described in [`docs/engine/architecture.md`](docs/engine/architecture.md). Docs that describe code are
updated in the same change as the code.

## Git

- **Never add a `Co-Authored-By:` trailer** or any Claude/AI attribution line ("Generated with Claude Code") to
  commits, tags or PR descriptions. Commits are Alex's alone.
- **Work in a worktree, on a new branch off the latest `main`**, unless Alex says otherwise. Not in the main folder (`IdeaProjects\abyss`):
  other sessions use it.
  - Reuse a worktree in `.claude/worktrees/` that has no work in it: `git status` is clean, every commit is in `origin/main`, and no other
    session is using it. If none is free, make a new one there. Never clean one out to make it free.
  - `git fetch origin` first, then `git switch --no-track -c NAME origin/main`. Never branch off another branch, or off whatever is checked out.
- All work is on the Windows desktop. Check for new commits on `main` before merging or pushing. Pushing deploys nothing.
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

- Check lightly while building: one seed, a few views, the tests the change can break. At the end, look at all of what changed once; that doesn't mean
  the full test suite ([below](#checking-a-change)).
- A big feature starts in a fresh session with a short brief, not in a copy of a long conversation.

## Checking a change

| Check | How long it takes |
|---|---|
| `./gradlew test --tests '*NameTest'` (only the tests named, slow ones included) | ~3 s plus the tests |
| `./gradlew test` (every test not tagged `slow`) | ~30 s |
| `./gradlew test -Pall` (every test) | about four minutes |
| `./gradlew tour` (everywhere once, in a hidden window: fails if anything breaks) | 3–4 min |
| `./gradlew bench [-Players=a,b]` (generation, meshing, streaming at one spot per layer; CPU only) | compare runs from the same machine only |
| `./gradlew slice [-Paxis=x\|z\|y -Pat=N ...]` (terrain slices with block colours, per-layer report, diff against the last run; CPU only) | ~13 s, a crop ~2 s |
| `./gradlew distantViews [-Ponly=word,...]` (the same places drawn in blocks and in distant terrain, side by side, differences boxed) | ~5–15 s a place |
| `./gradlew distant [-Pseed=N -Ponly=word]` (what near blocks show that distant terrain doesn't, or shows thicker or thinner, at spots in every layer; `DistantTerrainTest` runs it too, on seed 42; CPU only) | ~45 s |
| `./gradlew sites [-Pseeds=42,7 \| -Pcount=N] [-Ponly=water]` (maps of where the town, port, road and ropeway go on each seed, with their streets and building plots, and of its lakes and streams, and how the numbers vary; CPU only) | ~4 s a seed |
| `./gradlew careers [-Pseeds=20 -Pdays=100 -Plives=4]` (the lives of the other delvers played by themselves: how many of whom over the days, how it ends for them, some lives in full; CPU only) | ~5 s |
| `./gradlew captureViews [-Pbaseline=DIR] [-Ponly=word,...]` (pictures of fixed views; two views per lower layer, named after it; `town-`, `port-`, `building-`, `legs-` and `inside-` for the town, `path-` and `ropeway-` for the way to the port, `lift-` for the stations on the lip, `lake-` and `waterfall-` for the water, `sea-` for Oceania at its tides and its bed, `breath-` for the Throat's wind, `life-` for people, ships and animals; `find-` and `hands-` for artifacts and what a player holds, `cold-` and `mend-` for being cold and getting well, `behind-` for the third-person camera, `meet-` for scenes with the town's people; `wild-` for the creatures below, all the way down; `use-`, `handy-`, `glass-`, `shade-` and `map-` for artifacts at work, `grown-` and `pair-` for augments, `hut-` and `puddle-` for the doors that lead elsewhere; `keep-` for who lives in the shelters, and delvers' fires; `grave-` for bodies the layer grows over) | 2–25 s a view, 998 of them |
| `./gradlew models -Ponly=THIN_EDGE,+STING=0.5@SWORD` (things, and a delver with what has grown into them, drawn from a few sides to `build/models`; CPU only) | ~5 s |
| `./gradlew recordClip -Pclip=raft-walk\|raft-ride\|powers\|floating-rubble\|falling-rubble\|eruption\|breath-front\|geyser-up\|station-ride\|ship-comes\|square\|third-person\|move-walk\|move-jump\|move-climb\|move-fly\|move-land\|move-swim\|move-roll\|sword-ways\|sword-eyes\|sword-arm\|sword-leg\|sword-death\|sword-fight\|sword-cat\|sword-clash\|sword-plate\|sword-dead\|sword-axe\|art-SCENE\|art-SCENE-eyes\|art-SCENE-behind\|art-SCENE-low\|art-SCENE-jump\|fight-WEAPON\|fight-WEAPON-eyes\|fight-plate\|fight-bones\|fight-shell\|fight-guards\|fight-parry\|fight-bites\|fight-brace\|fight-shove\|fight-throws\|fight-stone\|fight-arrows\|fight-archer\|fight-one-arm\|fight-armor\|fight-armor-eyes\|fight-armor-hammer\|fight-armor-arrows\|fight-armor-teeth\|fight-armor-quilt\|fight-armor-hide\|quilt-water\|fight-ledge\|fight-falls-eyes\|fight-lamp\|fight-gang\|fight-gives-up\|fight-delver\|iron-roll\|iron-water\|wild-goats\|wild-terns\|wild-snuffer\|wild-pack\|wild-ox\|wild-cat\|wild-stump\|wild-follower\|wild-fight\|deep-NAME\|night-torch\|night-town\|nightfall\|sound-powder\|sound-farm\|sound-things\|sound-trade\|cold-run\|cold-run-eyes\|mending\|mending-eyes\|hut-through\|hut-through-behind\|puddle-through` (`deep-NAME`: the creatures below the forest, names in [`checking.md`](docs/engine/checking.md#clips-of-play-recordclip); a scripted clip of play filmed at 30 fps, with its sound, to `build/clips/NAME.mp4`; needs ffmpeg) | ~3 min a clip (`station-ride` 8) |
| `./gradlew swaps [-Pfades=off] [-Ponly=word,...]` (pop-in from level-of-detail swaps along fixed paths: share of the picture changed per frame, worst frames as pictures) | ~1.5 min |
| `./gradlew run --args=--flythrough[=town\|foot\|fly\|layers\|places\|play\|all\|SCENE,...]` (frame times, those over 7 ms counted, and what they go on: down the abyss, or in the scenes named in [`checking.md`](docs/engine/checking.md#frame-times-the-flythrough)) | – |
| Playing it | – |

- **Run only the tests a change can break**, while working and when it is finished. Name them with `--tests`, from the table in
  [`docs/engine/checking.md`](docs/engine/checking.md#which-tests-to-run). A changed number or message needs its own
  test class and nothing more (the flying speed: `--tests '*PlayerPhysicsTest'`); a docs change needs none.
  - **A finished feature doesn't call for a full suite** (`./gradlew test`, `./gradlew test -Pall`). Full runs are done later, apart from the
    feature, and catch what the named tests miss. Run one only if Alex asks, or if the change is intrusive enough that you can't name what
    it might break: shared code that much else rests on, such as how chunks are stored, or what every layer's generation goes through.
    Then run it once, at the end, and say why. `./gradlew test` is enough unless slow tests are what it could break.
  - Say at the end which tests ran, and that the full suite and the tour didn't.
  - `./gradlew tour` isn't required either, not even before merging into `main`: the same rule as for a full suite. For a change to `core` or
    `render`, which the tests hardly touch, `./gradlew tour -Pscenes=NAME,...` goes through only the scenes it touches.
  - Tests run side by side and share what is worked out per seed. How to write one that fits:
    [`docs/engine/checking.md`](docs/engine/checking.md#which-tests-to-run).
- `recordClip` deletes a clip's frames once its film is made. To look at them one by one, film with `-Pframes=keep`, and delete them when done.
  If the film is already made, don't film again: take them out of it, here two seconds from 0:03 (into a folder that exists):
  `ffmpeg -ss 3 -t 2 -i build/clips/NAME.mp4 FOLDER/%05d.png`.
- A rendering change: capture a baseline from the commit before it (copy `build/captures` somewhere outside
  `build/`), then run `captureViews -Pbaseline=that-folder` after. Look at the pictures, not just the verdict.
  Details: [`docs/engine/checking.md`](docs/engine/checking.md).
- A world generation change: run `slice` (and a zoomed crop of the area touched) before and after; the second run's
  `-diff.png` and report show what moved. Use `captureViews` for how it looks in the game, at milestones.
  Options: [`docs/engine/checking.md`](docs/engine/checking.md#terrain-slices-slice).
- Anything added to the world must show in distant terrain, as thick as it is, and `DistantTerrainTest` (tagged `slow`: name it, or use `-Pall`) fails if it doesn't.
  Run `distantViews` too: it catches what only looks different (colour, light). A new
  structure adds the places it stands to `DistantAudit.placed`:
  [`docs/engine/checking.md`](docs/engine/checking.md#near-against-distant-distant).
- A new creature or a new weapon: follow [`docs/engine/adding.md`](docs/engine/adding.md), and run `--tests '*WeaponTest' --tests '*ContactTest' --tests '*WeaponInteractionTest'`. They name what is missing.
- Performance claims need the flythrough on the desktop; record results in
  [`docs/engine/performance.md`](docs/engine/performance.md).
