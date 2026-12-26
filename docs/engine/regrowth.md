# Edits, saving and regrowth

How the world remembers what was changed in it and grows back over it (`world/edit`), and the powers
that break it (`world/power`). The design, and what is still to come, is in
[`../game/destruction_and_regrowth.md`](../game/destruction_and_regrowth.md).

## Edits (`WorldEdits`)

Every block that differs from what the generators make is kept with what was there first, what is
there now (with its cubes, if it is a `FINE` block), the world's age when it last changed, and how
it came to be (`stage`: by hand, thin or thick growth, grown, a limpet, heaved, grafted). `World.setBlock` records it,
whoever did it: the player, flowing water or growth. `World.putChunk` puts a chunk's edits back
when it loads, so they outlive their chunk. A block put back to what it was is forgotten,
except growth cut back to open air, which is kept so that its time starts again. The core can't be
changed.

**From afar.** Distant terrain and the coarse border samples of near chunks take one block of every
2^L, so an edit shows there when it falls on a sampled block (`DistantEdits`). A coarse chunk's
job takes along the packed edits of the chunks it can see, the same bytes a save is made of, which are never written to again. So jobs never read what is changing, and
the main thread copies nothing. Chunks with new edits are rebuilt every 240 frames.

**The world's age** (`Air.age`) counts seconds of play and never starts over, unlike the hour-long
clock the waves run on. It stands still while the game is shut.

## Saving (`SaveFile`, `core/WorldSaver`)

One gzipped file per world, `.abyss/saves/NAME.abyss` in the home folder: the seed, the age and
clock, where the player is, the levels of flowing water, the edits, and the models put
down with M with how long they have lain there, rubble still in the air, and named sections (version 4): `things` (what lies about, was
set up or taken), `player` (what they carry, wear and know, apart from the world's), `fallen` (bodies), `bases`, `dealings` (what was sold to whom), `book` (the knowledge book and the village's), `town` (who is dead, piles that were upset, chests that were opened, what it thinks of whom) and `below` (the boxes and bags that were opened down there), `delver` (what death takes here, who is down there now, whether the relic has their blood, who is dead for good and their books), `opening` (how far the first minutes
have got, where the bag is, and how whoever fits the helmets took it) and `bagless`. A section that isn't there leaves things as they are for a world from before it: Normal, linked, with a bag, nothing going on. The seed makes the rest
again. It is saved every minute, on closing and by `/save`: put together on the main thread,
compressed and written on its own, beside the old file, and then swapped in once it is on the disk. So a game that is killed in the middle leaves the save before. **Only what changed is packed anew:** `WorldEdits`
keeps each chunk's edits as the bytes they are in the file, and packs those with something new when distant terrain asks for them, or in the 20 s before a save, 0.1 ms a frame (`WorldEdits.pack`); the save does what is left and takes the list. Those bytes are never written to again, so
the writing thread has the world of one moment whatever happens meanwhile. An `Edit` must therefore only be changed through `WorldEdits` (`record`, `forget`, `restamp`). A save that can't be read, or was made
with another seed, is renamed `.unreadable-…` and a new world started; it is never written over.

**Several worlds (`core/Worlds`, `core/Start`).** `NAME.about` beside each save says in a few lines of text what it is called, its seed, its mode, how many it was made for, when it was made, its age, who is there, how many are dead and whether somebody still sits on the bench (`sits`: the page of its book then waits for the town's people): what the shelf
shows without opening a save. A save without one is taken in as it is and listed first: it is copied to `saves/as-they-were/` and the copy compared byte for byte before anything else happens, and
the seed is read out of the save. Tearing a world up deletes its save and its `.about`, never what is in `as-they-were`. `Start` is what runs: the shelf, then an `AbyssGame` for the chosen world, then the shelf
again. A game is made anew each time and keeps nothing; what is worked out per seed (the island, its water, the town, the great trees) is held in `PerSeed` maps, and that of the last world is let go when another one is gone into (`PerSeed.keepOnly`).

`--world=NAME` goes straight into a world, made with seed 42 if there is none of that name. `--home=DIR` uses another folder than `.abyss` for all of it, and is how to try something without touching one's own worlds.
`--pose` runs save nothing unless given a world.
`--capture` with `--world` takes pictures of a saved world without writing to it. Files of versions 1
to 3 are still read.

`VoxelType` ids are in the save, so new materials go at the end of the enum. Changing a generator
under an old save leaves its edits where they were, in the new terrain.

## Regrowth (`Regrowth`, `Habit`)

`Habit` holds each layer's way of growing: what creeps over bare rock beside a hole (the stain),
what first fills a hole (the tendril) and in which shape, what that thickens into (the body), what
counts as alive, the pace, and what else the layer does (`Trait`). `Regrowth.next` works out what a block turns into and when, from the block, its six
neighbours and, in the Edge and Forest Depths, whether the shaft's light reaches it:

| Block | Becomes | After |
|---|---|---|
| Rock beside a hole and something alive | the stain | 0.25 days |
| Hole beside something alive | the tendril | 2 days |
| Hole at the mouth, nothing alive beside it | the tendril | 4 days |
| Tendril | thicker, then the body | 2 days, 5 days |
| Open block of a room built of placed blocks, beside something alive | the tendril | as a hole |
| Soft block put down beside something alive | the tendril | 3 days, stone 5 times that, obsidian never |
| Block sticking out in the Throat | what was there before | 1.5 days, stone 5 times that |

Times are multiplied by the layer's pace (0.6 in the Gardens to 4 in the Throat and the Boiler), by
4 for holes out of the light in the two layers that follow it, and by 0.5 to 1.5 by a hash of the position.
A game day is 20 minutes of play (`Habit.DAY`). All are first guesses, to be tuned against a normal trip of about
an hour, or three game days ([`concept.md`](../game/concept.md#how-long-things-take)).

**Catching up.** Blocks waiting to change sit in a queue ordered by the moment they are due, and a
change is recorded at that moment, not when the work is done, so what follows from it is timed
right too. A place left behind costs nothing; when its chunks load, their edits are looked over and
it runs through what it missed, ending as if it had been watched (`RegrowthTest`). Blocks whose
neighbours aren't loaded wait for them. Nothing grows over the town's buildings and the ground they stand on (`Regrowth.keepOff`): people
put those back ([`architecture.md`](architecture.md#when-something-happens-to-them-lifefolk)). Nor in the nine shelters below, which somebody keeps up; what was
abandoned grows over like anything else. Growth runs in rounds 2 s apart, so nearby chunks aren't
remeshed for every block, and stop for the frame after 2 ms or 3,000 blocks: a tunnel and a crater
(about 1,000 blocks) caught up over 45 days took at most 3.2 ms in a frame on the desktop.

**What follows from the rules:** a room sealed inside bare rock stays clear; a tunnel closes from its
mouth, or from anything alive it touches; cutting growth starts its time again; nothing grows where the
player or a model stands.

### Over the dead (`Shrouds`)

`play/Shrouds` has the layer grow over the dead: `Remains` and other delvers' `Person`s, both as a `Lies` (who, where, which way, since when). All that is kept is one moment, `grows`: what has grown is worked out from that, the world's age
and the layer's `Regrowth.Cover` (which way it grows, of what, how long until they are covered). Tearing moves the moment later, so growth comes back by itself, and an hour away costs nothing.

- **On them:** `art/Shroud` draws it in six steps, in one of three ways: strands, a crust or shards. Past `Shrouds.HOLDS` they can't be got at. `Shrouds.grips` takes a handful off when the hands of `Effort.Does.TEARS` give.
- **Over them:** once they are covered, `Regrowth.bury` is told which blocks lie on them and since when, and closes those like a hole in the layer. It stays off the blocks above (`Shrouds.above`), so it ends in a mound. In the Throat the wind doesn't scour that away.
- **Dug free:** a block taken away over them takes `DUG` of the growth along. While blocks have grown round a body it doesn't fall, even if the ground under it goes.
- Nothing grows over them in the Source, or where `keepOff` keeps growth away. `grows` is saved at the end of `fallen` and of what is kept of the other delvers. A save without it counts from when they died.

`/grow DAYS` makes the world older, to see it work. F3 shows the age, the edits and how many blocks wait.

**Looking ahead** (`Foresight`). For the Early Map a copy of the chunks round a place, with their edits, is taken on the main thread, and the same `Regrowth` runs on the copy on a thread of its own, up to 12 of these days
times the layer's pace. The world is never written to. Since growth depends only on what is there and when it changed, what is foreseen is what comes (`ForesightTest`), as long as nobody changes anything or stands in the way.

**Shapes** (`GrowthShapes`). Young growth is a `FINE` block of quarter-block cubes, thin and then thick:
a mat of moss with bushes of leaves in it and vines under a roof, a crust on the sides that touch something, or
crystal shards. Plants and crusts follow smooth noise over the world, not chance cube by cube, so they come in clumps
that run on from block to block with bare ground between.
The shape comes from the position, so it is the same however it is reached.

### What only some layers do

| Trait | Layers | What happens |
|---|---|---|
| `LIMPETS` | Throat | Within days, animals (`SHELL`) seal themselves to the walls of a dug hollow. They can be dug off |
| `SCOURS` | Throat | The wind wears away what sticks out |
| `HEAVES` | Cloud Floor, Splinters | Roots within 8 blocks under the ground lift what is built over them by 1–3 blocks, one at a time and in patches. Nothing is lost |
| `SPLITS` | Splinters | Stone beside a live root holds no longer than soft blocks |
| `GRAFTS` | Upside-Down Forest | Limbs reach out for something built near a trunk, and it turns to bark, block by block. Grafted blocks stay |
| `REWRITES` | Source | What is put down turns into something else, again and again, and in the end is gone |

**Burial.** Something left lying (`Regrowth.lay`) is grown round after 2.5 days (times the pace): a mound over
it, never through it. Digging gets it back, and picking it up ends it.

## Powers (`world/power`)

`/power cut|blast|dissolve|lift|grow|off` puts one of five powers on the left mouse button, until
artifacts do this. They cost nothing and are not tied to any artifact.

| Power | Does | Reach |
|---|---|---|
| `cut` | a clean tunnel 3.4 wide through 28 blocks of stone, no rubble | 48 |
| `blast` | a ragged crater 6 in radius; about one block in seven flies off whole as rubble, the rest as chips and specks | 48 |
| `dissolve` | crumbles what is joined to the touch, outwards, to dust that drifts down | 7 |
| `lift` | tears a boulder loose, carries it, and puts it down on the next use | 7 |
| `grow` | near: growth within 6 blocks is hurried by 4 days; far: a root bridge from there to your feet | 48 |

`Hardness` makes harder rock stand up better, and the core stands up to all of them. What they change
are ordinary edits: saved, and grown over. A boulder being carried is put back where it came from when
the game saves on closing, and autosaves wait while it is carried.

`Debris` is what flies: at most 3,000 tumbling cubes with the layer's gravity and wind. A broken block
isn't one piece: about one in seven stays whole as rubble, and each gives none to a few chips and specks, mostly
small, each with its own way and speed. Rubble bounces, rolls off the edge of a heap, then turns square and fills
out into a block; in water, brine or lava it does so on the bottom, and on a slab or anything else built of small cubes on top of it. Chips lie a while before they shrink away, and dust curls down in wisps. In the Hanging
Gardens rubble hangs for 2.5–6.5 s, then drifts back to where it broke off and becomes blocks again; all of it is
at rest within 20 s (`PowersTest`). What broke off above the Gardens falls on through them.

**Out of the loaded world** rubble goes on by the same rules, a millisecond a tick at most. `FarBlocks` has the
workers generate the chunks along its path, with the edits laid over them, and drops them after 5 to 10 s unused; a
piece whose blocks aren't made yet waits, then catches up. Where it comes to rest it becomes an edit, there when
the chunk loads and seen from afar. A piece that comes into the loaded world is handed over to it. So a blast
halfway down the Throat ends up on the Cloud Floor or, what goes down the middle, through the Hollow on the bed of Oceania, a minute or more later
(`FallingRubbleTest`). Rubble is saved
in the air; chips and dust aren't, and are gone once out of the loaded world.

`DebrisRenderer` draws the cubes instanced with their material's surface pattern, a texel the size it is on a
block, in the world's light as open as the place they broke off. They cast no shadows.

To see them: `recordClip -Pclip=powers`, `floating-rubble` and `falling-rubble`.

## Not built

- The powers as artifacts, with what they cost, and hand tools that hard rock stops.
- How creatures react to destruction, and its noise.
- Burial of real gear and corpses: only models put down with M lie anywhere yet.
- The tide's part in Oceania, and growth widening the Cloud Floor's natural gorges.
- An artifact coming out of the Source's rewriting.
- The speeds are first guesses.
