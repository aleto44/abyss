# Performance and open engine work

Numbers measured on the Windows desktop (16 logical cores, real GPU). How to run each check:
[`checking.md`](checking.md). Add new results here, newest last, with the date. What every kind of scene costs now,
to hold changes against, is in [the audit](#the-audit-2026-12-23), and since the lamps in [the second look](#the-second-look-2026-12-24).

## The engine rebuild (2026-12-15)

The first engine was a debug viewer around a generator, and it stuttered. The causes, worst first:

- About 4,700 chunks loaded (a full box, not an ellipsoid) at 256 KB each (float density plus
  enum per voxel): ~1.2 GB of heap.
- One quad per exposed face with 40-byte vertices: 500–730 KB of mesh per chunk, gigabytes
  of vertex data in total.
- A "priority" queue that was really FIFO, so flying meant waiting for stale far-away chunks.
  Up to 18 CPU-bound threads across three pools.
- Each arriving chunk remeshed itself and six neighbours, so up to 7 meshes per chunk.
- Heightmap distant terrain at 175 ms per band, leaking GL meshes; the window froze at
  startup while ~1,500 chunks loaded on the main thread.

It was rebuilt as described in [`architecture.md`](architecture.md): byte blocks with uniform
chunks, one job system with a real priority queue, greedy meshing with 8-byte vertices, a
GL 3.3 renderer with cave culling, a fixed-tick player, and coarse LOD chunks for distance.

## The audit (2026-12-23)

Alex found the game much laggier than before. So every kind of place and of play got a scene in the flythrough
([`checking.md`](checking.md#frame-times-the-flythrough)), each was timed as the game was (`a91a913`), what its frames went on was taken apart, and the largest
shares were made smaller without changing a block, a picture or anything that happens. Here is what a frame costs now, whether it was the game or the PC, what was
changed, and what is still slow. Hold later changes against these numbers.

### What a frame costs

On the desktop with nobody at it and nothing else running, in a shown window, vsync off, seed 42, one run of each version. A screen at 143 Hz leaves a frame 7 ms.
Before → after, ms:

| | Average | 1 in 100 over | Longest | % over 7 ms | Average at 2560x1440 | 1 in 100 over | % over 7 ms |
|---|---|---|---|---|---|---|---|
| Town: over the square | 5.7 → 1.6 | 10.5 → 3.8 | 25 → 15 | 5.8 → 0.1 | 5.6 → 2.6 | 9.6 → 3.7 | 4.8 → 0.1 |
| Town: a station on the lip | 5.1 → 1.3 | 6.9 → 1.9 | 9 → 12 | 1.0 → 0 | 5.1 → 2.1 | 7.6 → 2.6 | 1.8 → 0 |
| Town: the port | 4.7 → 1.4 | 6.8 → 2.1 | 11 → 13 | 0.8 → 0 | 4.5 → 2.4 | 6.1 → 2.9 | 0.3 → 0 |
| Standing in the square | 5.6 → 1.3 | 7.0 → 1.9 | 10 → 9 | 1.0 → 0 | 5.4 → 2.1 | 6.3 → 2.5 | 0.1 → 0 |
| Walking the streets | 5.3 → 1.3 | 7.4 → 2.0 | 10 → 10 | 1.4 → 0 | 5.4 → 2.2 | 9.3 → 2.8 | 4.1 → 0 |
| The bag open in the square | 5.7 → 1.5 | 8.1 → 2.4 | 18 → 11 | 4.8 → 0.1 | – | – | – |
| The book open in the square | 5.3 → 1.5 | 7.9 → 2.2 | 17 → 14 | 2.5 → 0 | – | – | – |
| Over the island, 250 blocks a second | 4.6 → 1.3 | 7.2 → 2.5 | 12 → 9 | 1.5 → 0 | 4.6 → 2.3 | 7.1 → 3.0 | 1.2 → 0 |
| Falling down the pit | 1.9 → 1.1 | 4.4 → 2.0 | 13 → 9 | 0 → 0 | 2.8 → 2.1 | 4.8 → 3.3 | 0.2 → 0 |
| Over the sea of Oceania, 2,500 a second, turning | 2.0 → 1.3 | 4.0 → 2.1 | 125 → 21 | 0.3 → 0 | 2.5 → 2.2 | 5.0 → 2.5 | 0.5 → 0 |
| Through rock, 2,500 a second, turning | 2.3 → 2.2 | 4.7 → 4.3 | 8 → 13 | 0.1 → 0.1 | 4.5 → 4.5 | 9.2 → 9.4 | 6.9 → 6.1 |
| Sky Islands | 1.5 → 0.7 | 2.3 → 1.3 | 4 → 11 | 0 → 0 | 1.7 → 1.0 | 4.2 → 1.4 | 0.3 → 0 |
| The rim | 4.1 → 1.1 | 5.2 → 1.7 | 10 → 10 | 0.1 → 0 | 4.3 → 1.9 | 8.0 → 2.2 | 1.8 → 0 |
| The Edge | 2.1 → 1.0 | 3.1 → 1.6 | 6 → 20 | 0 → 0 | 2.2 → 1.6 | 3.3 → 1.9 | 0 → 0 |
| Forest Depths | 1.8 → 1.3 | 2.5 → 1.8 | 6 → 12 | 0 → 0 | 2.5 → 2.2 | 3.0 → 2.5 | 0 → 0 |
| Hanging Gardens, among the islands | 2.7 → 2.2 | 4.2 → 2.8 | 9 → 14 | 0 → 0.1 | 4.2 → 4.1 | 4.8 → 6.9 | 0 → 0.7 |
| The Throat | 1.4 → 0.9 | 2.5 → 1.4 | 7 → 14 | 0 → 0 | – | – | – |
| Cloud Floor | 2.3 → 0.8 | 3.4 → 1.3 | 5 → 13 | 0 → 0 | – | – | – |
| The Splinters | 3.8 → 2.0 | 5.9 → 3.0 | 10 → 12 | 0.1 → 0 | 3.5 → 3.0 | 5.9 → 4.8 | 0 → 0 |
| Upside-Down Forest | 3.2 → 1.6 | 5.1 → 2.5 | 7 → 8 | 0 → 0 | 2.7 → 2.3 | 3.6 → 3.0 | 0 → 0 |
| Oceania | 1.8 → 1.3 | 3.2 → 1.9 | 7 → 8 | 0 → 0 | – | – | – |
| The Drain | 1.4 → 1.2 | 2.1 → 1.8 | 12 → 14 | 0 → 0 | – | – | – |
| The Boiler | 1.4 → 1.2 | 2.0 → 1.8 | 8 → 12 | 0 → 0 | – | – | – |
| The Source | 1.4 → 1.2 | 2.1 → 1.8 | 11 → 9 | 0 → 0 | – | – | – |
| A base with 27 lamps | 2.0 → 1.1 | 3.8 → 2.0 | 63 → 24 | 0.2 → 0 | – | – | – |
| Powers and rubble | 1.2 → 0.8 | 1.9 → 1.4 | 14 → 10 | 0 → 0 | – | – | – |
| An eruption | 1.5 → 1.2 | 2.3 → 1.8 | 8 → 15 | 0 → 0 | – | – | – |

At 2560x1440 only these were timed with all changes in; the Splinters and the Upside-Down Forest are two runs from earlier that evening. Two things there are no better than before: rock at 2,500
blocks a second, and 1 frame in 100 in the gardens, 4.8 → 6.9 ms. That one is the main thread waiting: it is so far ahead of the card now that it has to wait for the screen, which is as large as the
window. With vsync on, as the game is played, neither version misses a refresh there.

The descent of old (`--flythrough`), two runs each in turns, before the last three changes: average 1.79 → 1.26 ms, 1 in 100 over 4.1 → 3.3, 1 in 1,000 over 6.0 → 4.9,
20 → 12 frames over 7 ms of about 28,000 → 40,000, and 1 over 16.7 in the two runs of either.

All threads together take as many cores as before in every scene (1.0 to 2.0 standing and walking, 4.2 flying over the island, 5.3 to 5.7 at 2,500 blocks a second), a place
loads as fast as before or faster, and nobody flying had to wait for missing chunks; only in some fast flights do somewhat fewer near chunks arrive (see [the open work](#open-work)). The heap is as big as before. The process holds 1.3 GB beside it instead of 1.0 (half of the time; 1.8 at most in both), and the card
0.2 GB more.

**What it goes on.** What the main thread works on, ms a frame at 1600x900, before → after:

| | Standing in the square | Over the square | Walking | Over the island | Hanging Gardens | The Splinters |
|---|---|---|---|---|---|---|
| Shadows of distant terrain | 1.49 → 0 | 1.32 → 0.01 | 1.32 → 0 | 1.56 → 0.02 | 0 → 0 | 0 → 0 |
| Shadows of near chunks | 0.95 → 0 | 0.99 → 0 | 0.97 → 0 | 0.45 → 0.01 | 0.26 → 0 | 0.32 → 0 |
| Shadows of people, animals and what moves | 0.52 → 0.13 | 0.57 → 0.17 | 0.52 → 0.12 | 0.15 → 0.08 | 0.02 → 0 | 0.02 → 0 |
| Working out what is in view | 0.40 → 0.07 | 0.36 → 0.08 | 0.36 → 0.08 | 0.48 → 0.13 | 0.54 → 0.10 | 0.73 → 0.14 |
| Distant terrain | 0.39 → 0.04 | 0.40 → 0.05 | 0.38 → 0.04 | 0.34 → 0.05 | 0.44 → 0.05 | 1.25 → 0.11 |
| Near chunks | 0.19 → 0.03 | 0.21 → 0.04 | 0.17 → 0.03 | 0.02 → 0.01 | 0.30 → 0.06 | 0.47 → 0.06 |
| People and animals: where they are and how they stand | 0.42 → 0.21 | 0.50 → 0.29 | 0.41 → 0.20 | 0.20 → 0.14 | 0 → 0 | 0 → 0 |
| Drawing them and what moves | 0.17 → 0.01 | 0.21 → 0.01 | 0.16 → 0.01 | 0.07 → 0.01 | 0 → 0 | 0 → 0 |
| Water, falls and spray | 0.06 → 0.04 | 0.07 → 0.05 | 0.07 → 0.04 | 0.08 → 0.05 | 0.23 → 0.09 | 0.10 → 0.07 |
| Overlay | 0.20 → 0.09 | 0.21 → 0.11 | 0.19 → 0.08 | 0.22 → 0.10 | 0.16 → 0.09 | 0.19 → 0.09 |
| Waiting for the card (the swap) | 0.28 → 0.38 | 0.29 → 0.48 | 0.28 → 0.44 | 0.27 → 0.31 | 0.39 → 1.49 | 0.28 → 1.29 |
| All else | 0.42 → 0.26 | 0.51 → 0.32 | 0.42 → 0.27 | 0.69 → 0.39 | 0.30 → 0.25 | 0.38 → 0.22 |
| **Together** | **5.52 → 1.27** | **5.64 → 1.60** | **5.26 → 1.31** | **4.54 → 1.30** | **2.64 → 2.14** | **3.77 → 1.99** |

Where waiting for the card is large now, in the lower layers, the card sets the pace. Before, the main thread did
nearly everywhere: the card was done sooner. What the card takes at 2560x1440, half of the frames under so much, before → after: over the square 3.7 → 2.4 ms, a station 3.2 → 1.9, the port 3.0 → 2.3, standing 3.3 → 2.0, walking 3.3 → 2.0,
over the island 2.8 → 2.1, the rim 2.7 → 1.7, the Edge 1.9 → 1.5, Forest Depths 2.3 → 2.0, gardens 4.1 → 3.4, the Splinters 3.2 → 2.6, Upside-Down Forest 2.4 → 2.0; through rock at 2,500 blocks a second
3.6 → 4.0.

**The longest frames** of 8 to 22 ms in quiet scenes are mostly not the game's. They come every 3.02 seconds, in both versions, and wait in the swap. A window that draws nothing at all
gets the same ones, each at the end of a burst of work of `Corsair.Service.CpuIdRemote64.exe`, the part of Corsair iCUE that reads the PC's sensors (10 bursts in 30 s, and 5 pauses, each
at the end of one). They don't come when the window is as large as the screen. That stopping iCUE ends them wasn't tried.

### The game or the PC, and since when

Both. As Alex plays, with vsync at 143 Hz, this is how many new pictures the screen got a second, and in brackets what part of its refreshes had to show the last one again. The
busy PC had another program keep 12 of its 16 threads busy (`--busy=12`), which made 93 to 95% in all.

| | Quiet PC: before | after | Busy PC: before | after |
|---|---|---|---|---|
| Town: over the square | 141.6 (1.5%) | 143.8 (0.2%) | 71.8 (52%) | 142.9 (0.8%) |
| Standing in the square | 143.9 (0.1%) | 143.9 (0.1%) | 78.6 (49%) | 143.9 (0.1%) |
| Walking the streets | – | – | 77.7 (49%) | 143.8 (0.0%) |

The game had grown to 5.0 to 5.5 ms of work a frame in the town. That still fits into 7 ms, with little to spare, and by itself hardly showed: over the square one refresh in 65
came without a new picture. On the busy PC the same work takes 2.3 times as long, because its threads share their cores, cache and memory with others, and so every
other refresh was missed. Neither alone would have been felt. The PC's recorder has it at 92% for Alex's first session of that day (13:27), of which the game itself took 14, and
at 79% for the second; on the 22nd (11:37) it was at 8%. The graphics card had time to spare in all of them: 41 to 49% busy, as this version keeps it with vsync on.

**Since when.** The town at earlier commits, one after the other on the quiet PC in a shown window, vsync off, one run each: average (1 in 100 over; how many took over 7 ms), ms:

| | Over the square | A station on the lip | The port |
|---|---|---|---|
| `f679050`, 22 December, 11:08: the town with its people | 4.2 (5.8; 0.2%) | 4.2 (6.5; 0.4%) | 4.3 (6.1; 0.2%) |
| `60c16d8`, 14:12: woods, timber and a ropeway that stops | 4.4 (6.7; 0.8%) | 4.4 (5.9; 0.3%) | 4.7 (7.2; 1.2%) |
| `99d1649`, 17:26: supply chains | 4.9 (7.3; 1.2%) | 4.8 (7.0; 1.0%) | 4.3 (6.0; 0.5%) |
| `ac2e6e5`, 22:52: things, guards, crime | 5.3 (8.1; 1.8%) | 5.0 (7.7; 1.9%) | 4.4 (6.0; 0.1%) |
| `051bead`, 23:43: the camera behind the player | 5.3 (7.4; 1.9%) | 5.1 (7.6; 1.9%) | 4.5 (6.2; 0.2%) |
| `a93edd4`, 23 December, 12:18: sound | 5.3 (8.1; 1.7%) | 5.0 (7.0; 1.0%) | 4.5 (6.3; 0.3%) |
| `a91a913`, 14:00: danger, bases, the book | 5.6 (9.9; 6.2%) | 5.1 (7.0; 1.0%) | 4.6 (6.2; 0.2%) |
| after the audit | 1.6 (3.3; 0.1%) | 1.3 (2.0; 0%) | 1.4 (2.1; 0%) |

So most of it came with the town itself: the game before it took 1.5 to 3 ms anywhere. Trades, things and guards added a millisecond in two days, and the frames that take longest grew
fastest, over the square from 1 in 500 over 7 ms to 1 in 16.

### What was changed

Each change was measured by itself before it stayed. How they work: [`architecture.md`](architecture.md#rendering-worldrenderer). "Work" is the processor time of the
main thread, which holds still better than frame times on a busy PC; "the card" is measured at 2560x1440 with `--gpu`.

**Drawing.** Before, everything in reach was drawn anew five times a frame, once for the picture and once for each of the four shadow maps, with a call and
a few settings for every chunk and every kind of figure.

| Change | Before → after |
|---|---|
| What stands still is drawn into the shadow maps once (`ShadowMap`), and only again where terrain changed or came into the square | Standing in the town 3,059 calls and 3.9 million quads a frame → none; work 6.64 → 5.16 and 5.87 → 5.00 ms, switched on and off every two seconds within one run |
| Chunk meshes in shared buffers (`MeshPool`): a call for all of a buffer's | 847 calls in view → 5 standing, about 27 walking |
| Figures and models in one buffer, all of them with one call a pass (`Movers`) | Their shadows 1.30–1.42 → 0.47 ms of work, themselves 0.36 → 0.03 |
| These three on the card | Standing 3.50 → 2.35 ms, square 4.29 → 2.97, rim 2.86 → 2.00, gardens 4.01 → 3.83 |
| Falls and spray one by one, only those in view; the picture copied for water to see through only when water is in view | On the card: spray 0.18–0.20 → 0.02–0.05 ms; standing 2.35 → 2.05, square 2.97 → 2.63, rim 2.00 → 1.79, Throat 1.68 → 1.43 |
| Out of the shared buffers the nearest chunks first, in steps, so that they hide the rest from the card | On the card at 2560x1440: Upside-Down Forest 2.64 → 2.01 ms, the Splinters 3.08 → 2.63, square 2.72 → 2.62, gardens 3.55 → 3.42. Without this the shared buffers had made the first of them slower than it was |
| What is in view, which octants of distant chunks are drawn and what casts shadows is kept until something it depends on changes | What is in view 0.39–0.67 → 0.11–0.17 ms of work; the octants another 0.3 |
| People and animals nobody can see, nor their shadows, aren't posed (110 of 195 are, on average) | A fifth of the work for figures when walking, about 0.2 ms; an eighth in the middle of the square |
| The overlay's text laid out when it changes, not every frame | 0.20 → 0.09 ms of work |

**Loading.** A step over a chunk's border looked at every one of the thousands of places in reach, near and far.

| Change | Before → after |
|---|---|
| The near loader looks only at the edges of its reach (`ChunkStreamer.Step`) | A border at walking pace 1.15–1.29 → 0.33–0.40 ms, at 250 blocks a second 0.83–1.29 → 0.18–0.39 |
| The far loader keeps what each level wants while it stays where it is (`LodStreamer.Range`) | A border 1.00–1.12 → 0.30–0.45 ms, its garbage 329–350 → 3–17 KB; any other frame 0.008–0.026 → under 0.005 ms |
| The shapes of Oceania's rafts are made on a thread of their own before one gets there | Flying over Oceania: five frames of 73 to 209 ms → none |

**Starting, and first times.**

| Change | Before → after |
|---|---|
| Ways on foot are looked for in tables of plain numbers (`LongTable`), not in maps of objects | Making the town's people 30.9 → 21.6 s of processor time side by side (20 to 33 before, depending on what else runs), garbage 12.7 → 4.8 GB |
| All that is loaded and made at the start, on the quiet PC | People after 22.6 → 15.4 s, all of the terrain after 7.2 → 6.9 s; cores in use over the first minute 2.1 → 1.4 |
| The game's classes are read from the disk ahead of time (`ReadAhead`) | The longest frame when the people appear 37 and 29 → 17 and 24 ms, on a busy PC |
| Planning the town looks water up in a plain table, and slopes banks only beside something built | 65.3 → 58.8 s of processor time for four seeds |
| What was found out about a closed room holds until a block near it changes (`Closed.Found`), and isn't looked for again every 40 ticks | Near anything built, a frame of 4 to 20 ms every two thirds of a second → one when the base comes in sight, then 0.02 to 0.06 ms each time. On a round of a base 4 of 39 looks need a new search, not 22 |
| Lamps and banners get their shapes on the people's thread, like all else, not in the frame that first shows one | The first frame in sight of a base 15.4 and 16.1 → 8.0 and 8.6 ms |
| Painted pictures (the book's pages, the notices) get room for their smaller sizes before those are made (`Sheets.texture`) | Making the smaller sizes 7.5–10 → 0.04 ms, the same byte for byte; the frame that gets a new page 13.1–13.8 → 7.1 ms the first time, 3.6 after |

**A full PC.** With 16 of 16 threads kept busy by another program, frames of 20 to 35 ms came from the drawing thread waiting for its turn, and now and then the game stood still for
seconds: Java stops all its threads for a moment now and then and waits for every one of them, and on a full PC a thread of less than normal priority gets no turn for 4 to 5 s. So
the thread that draws goes first now (`FirstTurn`, on Windows), and no thread of the game asks for less than normal (`build.gradle`).

| 16 of 16 threads busy | Before → after |
|---|---|
| Standing, vsync, switched every two seconds within one run | 1 in 100 over 32.9 → 7.2 ms; over 16.7 ms 8.3% → none |
| Walking, the same way | 1 in 100 over 35.9 → 7.7 ms; over 16.7 ms 11.4% → none |
| The first minute of a game: the longest wait of Java for all its threads | 4,986 → 37 ms |

The game uses no more of the processor for it: it is the order that changed. What it does change is that on a full PC loading takes a fair share instead of what is left over.

**Checked**, besides tests and pictures: the kept shadow maps against freshly drawn ones (3,598 maps, none differs), what is kept of distant chunks against
working it out again (over 90 million comparisons, none differs), the loaders against the old ones on simulated flights (24 of them: the same 978,390 chunks asked for in the same
order), 2,325 frames in the town with the people out of view left out and not (one differs, and there it does without any change too), the town's 316 people and their ways and the
island's blocks (hashes, the same on seeds 42 and 7), and the search for closed rooms (62,100 new ones and 333,628 kept answers in random rooms, none differs).

**The one thing that looks different:** see-through water far off is drawn from far to near, as it always was close by. Before, its order was that of a hash table, so that now and then a pool was painted over the
fall in front of it. Two views show it, the Drain's shaft (0.6% of the picture) and the Boiler's floor (0.2%). All other pictures are the same but for single pixels.
(`captureViews` against a baseline of `a91a913` shows more: with one frame a picture, the old version chose what casts far shadows by the picture before. So it was held to choosing afresh.)

**Tried and left out:** Java's cache of loaded and compiled code (`-XX:AOTCache`), because the town's people came after 51 and 56 s with it instead of 24
and 29; and, because they gained nothing that could be measured, remembering which piece of their way a walker is on, looking closed rooms up in a table of numbers, and copying painted
pictures to the card on another thread.

### With the shelters and the new movement (2026-12-24)

`main` had gone on meanwhile, with the shelters, the ruins and how bodies move. The changes were put on it as it was then (`77fadbc`), and the main scenes timed once more on the quiet PC, the
same way as above, one run of each. Average, ms:

| | `a91a913` | `main` (`77fadbc`) | with the changes | 1 in 100 over, `main` → with the changes | % over 7 ms |
|---|---|---|---|---|---|
| Town: over the square | 5.7 | 5.6 | 1.6 | 10.9 → 3.5 | 5.5 → 0.1 |
| Standing in the square | 5.6 | 5.3 | 1.3 | 6.8 → 1.9 | 0.8 → 0 |
| Walking the streets | 5.3 | 5.2 | 1.3 | 6.6 → 2.0 | 0.5 → 0 |
| Falling down the pit | 1.9 | 1.9 | 1.1 | 4.2 → 2.0 | 0 → 0 |
| Over the sea of Oceania, 2,500 a second, turning | 2.0 | 1.9 | 1.3 | 4.0 → 2.3 | 0.2 → 0 |
| Hanging Gardens, among the islands | 2.7 | 2.6 | 2.1 | 3.4 → 2.8 | 0.1 → 0.1 |
| The Splinters | 3.8 | 3.2 | 2.1 | 5.1 → 3.0 | 0.1 → 0 |
| By a shelter (the Tide House) | – | 1.4 | 1.0 | 2.3 → 1.6 | 0 → 0 |
| In a ruin (a rock room in the Splinters) | – | 2.8 | 1.9 | 3.7 → 2.5 | 0 → 0.1 |

The gains are the same there. What came in costs no frame time that shows here: the town takes no longer now that its people move with weight, and a shelter or a ruin no longer than the
layer round it. All threads together took as many cores with the changes as without.

On the busy PC (12 of 16 threads kept busy, 91 to 93% in all, vsync) the screen gets 143.4 new pictures a second instead of 81.2 standing in the square, with 0.5% of its refreshes missed instead
of 48.8%, and 143.8 instead of 78.2 walking (0.2% instead of 49.4%).

Checked there too: all 704 tests, the island's blocks at ten places and everybody in the town (the same, seeds 42 and 7), 35 pictures of
shelters, ruins and the town (30 without a pixel different, the others with 1 to 31, none by more than 8 of 255).

### What is still slow

- **The first start of a world.** Planning the town and making its people takes 26 s on a quiet PC and 30 to 40 on a full one. From the second start on it is kept in files
  ([below](#the-start-and-saving-2026-12-24)). ("26 to 35 ms a town chunk" in `bench` is mostly this plan, shared out over the first 125 chunks: a chunk of the
  town by itself takes 1.4 to 1.8 ms.)
- **Single frames that take longer once**, mostly because their code runs for the first time and Java hasn't compiled it yet: the town's people appear (15 ms), a base comes in sight
  (24, the air in it is followed for the first time), the book opens (14), the bag opens (10), the first blast (10).
- **The lower layers and the gardens** wait for the card: near chunks 1.0 to 1.4 ms at 2560x1440, in the gardens distant chunks and water as much again. Fewer hidden faces and quads are what would
  help there (see the open work below).
- **People and animals** are the largest thing the main thread still works on in the town, 0.2 to 0.3 ms with their shadows 0.1 to 0.2 more.
- **The first two seconds on a full PC**: some draw calls wait 100 to 200 ms inside the graphics driver, in both versions. Nothing of the game's holds them up.

## Day and night (2026-12-24)

Lamps, a sun that moves, and a town that sleeps ([`light.md`](light.md)). Before is `f4982e7`. Same desktop, shown window, 1600x900, vsync off, seed 42, one run of each, with small jobs of another session running now and
then, so tenths of a millisecond and single long frames mean little. Average / 1 in 100 over, ms:

| | Before | At 13 | At 22, lamps lit |
|---|---|---|---|
| Standing in the square | 1.3 / 3.2 | 1.5 / 3.5 | 2.0 / 4.1 |
| Walking the streets | 1.3 / 3.5 | 1.4 / 3.5 | 1.8 / 4.1 |
| Over the square | 1.5 / 2.5 | 1.6 / 3.9 | 1.8 / 5.6 |
| A station on the lip | 1.4 / 2.9 | 1.3 / 2.4 | 1.3 / 2.1 |
| The port | 1.5 / 2.5 | 1.8 / 3.2 | 1.6 / 2.1 |
| The rim | 1.3 / 2.1 | 1.4 / 2.5 | 1.3 / 2.2 |
| The Edge | 1.2 / 2.1 | 1.2 / 2.2 | 1.1 / 2.4 |
| Forest Depths | 1.4 / 2.9 | 1.3 / 2.0 | 1.3 / 4.0 |
| Hanging Gardens | 2.1 / 4.1 | 2.2 / 3.1 | 2.2 / 5.0 |
| The Throat | 0.9 / 2.0 | 0.9 / 2.7 | 0.9 / 1.3 |
| Cloud Floor | 1.0 / 1.9 | 0.8 / 1.5 | 0.8 / 1.4 |
| The Splinters | 1.9 / 2.6 | 2.0 / 2.8 | 2.0 / 2.7 |
| Upside-Down Forest | 1.4 / 2.1 | 1.5 / 1.9 | 1.5 / 1.9 |
| Oceania | 1.4 / 3.9 | 1.3 / 2.0 | 1.2 / 1.4 |
| The Boiler | 1.2 / 1.8 | 1.2 / 1.5 | 1.3 / 3.8 |
| A base with 27 lamps | 1.1 / 2.2 | 1.4 / 3.2 | 1.2 / 3.6 |

No scene has more than 0.8% of its frames over 7 ms, by day or by night. At 2560x1440, before → at 22: standing 2.1 → 2.3, over the square 2.8 → 3.1, the port 2.3 → 2.8, the base 2.0 → 2.1.

With time running (`--hour=-1`, from 8 in the morning), so that the shadows follow the sun: standing 1.3 / 2.4, over the square 1.6 / 2.1, the forest 1.3 / 1.4, the Splinters 1.9 / 2.7, the Edge 1.1 / 1.2. A moving sun can't be told from one that is held.

The very first frame of the town, with everybody and every lamp in it for the first time, takes 29 to 32 ms (18 before). It is one frame, while the world appears.

**Shadows of figures from lamps** (`LampShadows`, 2026-12-24). Standing in the square at 22, `--gpu`, hidden window, 1600x900, one run of each: the main thread works 3.04 → 3.39 ms a frame, 0.28 of it on
these; the card 1.43 → 1.61 ms, 0.05 for drawing them and most of the rest in the chunks' shader (0.55 → 0.65). A hidden window with ballast is slower throughout, so hold these only against each other.

## The second look (2026-12-24)

After day and night, the creatures and the sword, `main` was gone over once more for what is cheap to make better, in speed and in looks. Before is `5722fec`. Same desktop, seed 42, at 22 with the lamps lit.

**What everything costs.** All 31 scenes ran once in a hidden window at 1600x900 (a hidden window is slower throughout: a frame there is the main thread's work and the card's one after the other). Below the
town every scene stays under 7 ms but for single frames; the heaviest there are the creatures' forest (4.1 ms, 1 in 100 over 5.7), flying fast along rock (3.9, 6.1) and the gardens (3.6, 4.9).
The town at night is heavier than all of them, and most of what the main thread does there is people and the shadows lamps throw of them.

| | Before | After, with smooth edges | 1 in 100 over | % over 7 ms | Main thread works | Garbage a frame |
|---|---|---|---|---|---|---|
| Over the square | 5.09 | 4.11, 4.11 | 8.5 → 6.9, 6.1 | 7.1 → 0.9, 0.3 | 2.94 → 2.22, 2.24 | 25 → 14 KB |
| Standing in the square | 3.66 | 3.10, 3.09 | 4.9 → 4.1, 4.1 | 0 → 0 | 2.14 → 1.73, 1.74 | 20 → 8 |
| Walking the streets | 3.99, 3.97 | 3.41 | 6.9, 6.6 → 5.5 | 0.8, 0.7 → 0.3 | 2.28 → 1.94 | 21 → 10 |

Outside the town the scenes weren't timed again afterwards, since other work kept the PC full: nothing there was made faster, and smooth edges cost the card what the table further down says.

**What was changed**, none of which changes a picture:

- **People too far off to be drawn**: where each of the 391 is was looked up in every frame, and only then were those left out who are too far. Now somebody who is so many blocks too far isn't looked up again until the camera and they together could have come that
  much nearer, or half a second has passed (`Person.far`; `TownTest.nobodyIsMissedWhoHasComeNear`). People and animals: 0.62 → 0.48 ms over the square.
- **Shadows from lamps**: each of the 6 sides of each of the 12 lights went through all figures on the stage. Now those that throw any are listed once, with a bit for each side they are on (`LampShadows.sidesOf`). 0.24 → 0.11 ms.
- **The town's lamps** were all looked at again, block by block, after every chunk that came in, and each block that was changed asked every lamp. Now a chunk or a block has only the lamps looked at that are there
  (`TownLamps.look`). This was 1 to 1.7 ms in single frames while terrain loads.
- **Lists copied in every frame**: all sounds once for each sound, all layers for every question which one a height is in, all houses to find the delvers' own. They are kept now, and the garbage of a frame is halved.

**Smooth edges and no bands** ([`architecture.md`](architecture.md), post-processing). What 4 samples a pixel cost the card, at 2560x1440, ms a frame:

| | Without | With 4 samples |
|---|---|---|
| Over the square | 3.60 | 3.92 |
| Hanging Gardens, among the islands | 3.93 | 4.87 |
| The Splinters | 3.22 | 3.77 |

It also takes 177 MB of the card's memory at 2560x1440, 69 at 1600x900. Smoothing the finished picture instead (FXAA) costs next to nothing, but it blurs the texels, so it isn't used. The grain against bands in dark skies costs nothing that can be measured: on the open sea at night a
band of one colour is 10 pixels high at most, and was 52.

Distant rock is calmer with it: single pixels unlike all those round them fell from 683 to 5 among the Splinters' roots, from 286 to 36 on the Edge's ledges. Where levels of detail swap (`swaps`), as much of the picture changes from
one frame to the next as before or 10 to 25% less on 12 of 13 paths; the dive into the Drain differs more from run to run than between the versions.

**Looked at and left**: the first frame with the town's people and lamps in it, 35 to 43 ms, once a start (looking at every lamp 11, everybody and their shadows 21); the first start of a world, 25 s until its people are there ([above](#what-is-still-slow)), which is already down to what has to be worked out.

## Results

### Near chunks only

`./gradlew bench` (10 workers), render distance 10 × 6:

| Spot (x, y, z) | Gen ms | Mesh ms | Quads/chunk | GPU KB/chunk | Stream-in from empty |
|---|---|---|---|---|---|
| (700, 160, 0) surface | 1.46 | 1.42 | 518   | 16  | 0.89 s |
| (500, -400, 0) edge   | 3.56 | 0.47 | 129   | 4   | 1.64 s |
| (300, -1900, 200)     | 1.70 | 2.14 | 2,921 | 91  | 1.36 s |
| (100, -3900, 100)     | 0.84 | 1.33 | 3,204 | 100 | 0.92 s |
| (0, -6200, 300)       | 1.38 | 1.43 | 3,696 | 116 | 1.14 s |

4,123 chunks loaded; block storage 25–127 MB (was ~1.2 GB).

Flythrough (spiral from y=150 to y=−6,900 at 140 blocks/s, vsync off): avg 0.91 ms
(~1,100 fps), p99 2.2 ms, p99.9 5.4 ms, 3 frames over 16.7 ms, none over 33 ms.

### With distant terrain

Coarse chunk cost on one thread: sampling 1–2.4 ms, meshing 0–1.4 ms. All five levels load
from empty in a few seconds. From the rim (`--pose=0,450,-1100,90,-25`): GPU world pass
0.27 ms, 786 distant chunks using 5 MB, 154k quads drawn.

Flythrough: avg 1.43 ms (~700 fps), p99 3.6 ms, p99.9 8.6 ms, 4 frames over 16.7 ms, none
over 33 ms. Distant terrain used 4–27 MB of GPU memory; near chunks (90–370 MB) dominate.

Lessons:
- Deep coarse chunks first had 20–30k quads of cave speckle; leaving out caves and adding a
  solid bias fixed it.
- Vines buried in rock in Hanging Gardens are see-through, so every buried pocket drew
  faces (390 MB at the rim). Coarse meshing now treats every solid block as opaque (5 MB).
- No ambient occlusion in coarse meshes: about 40% fewer quads, invisible at a distance.

### Java 27 upgrade (2026-12-15)

Java 27, Gradle 9.9.4, LibGDX 1.14.2, LWJGL 3.4.3. Flythrough, two runs: avg 1.35 ms
(was 1.43), p99 3.2 ms (was 3.6), max ~23 ms, but 11–12 frames over 16.7 ms (was 4). The
extra slow frames were not investigated.

### Island, sky and sea (2026-12-16)

The surface became a heightfield island (no density pass above y = −500), with a sky pass, a
sea plane and a depth copy for it. `bench`: surface chunks generate in 1.0 ms (was 1.46);
Edge chunks 2.4 ms (was 3.6). Distant island chunks sample in 1.9–2.5 ms once the columns
share one height grid per chunk (5–6 ms when each column was computed alone). Flythrough:
avg 1.40 ms (~715 fps), p99 3.3 ms, p99.9 6.5 ms, max 24 ms, 13 frames over 16.7 ms, none
over 33 ms: the same as after the Java 27 upgrade.

Then the pit was doubled to 2 km across, which put the benchmark's surface spot (700, 160, 0)
in open air; it moved to (1250, 160, 0) on the town slope (gen 0.8 ms, distant sampling
1.5–2.4 ms). Results for that spot before this point are not comparable.

### Borders where levels of detail meet (2026-12-16)

Cracks where distant terrain met finer terrain (pinholes in the pit wall, holes looking up
the shaft) were closed with borders: each chunk is meshed with the next coarser level around
it and gets lids and caps per side, drawn only where that side meets the coarser level. A first
try, skirts on every chunk edge near open space plus dark back faces, cost 15–60% more distant
quads and still left holes, so it was replaced.

`bench`, before → after: near chunks 2,921 → 3,067 quads at (300, −1900, 200) (+5%), mesh
1.8–2.7 → 2.4–2.8 ms (the extra 18³ coarse sample); distant quads unchanged, distant mesh
0.3–1.2 → 0.4–1.9 ms (all-solid coarse chunks are now sampled and meshed too, for lids);
streaming settle 0.63–1.42 → 0.71–1.49 s. Captures: distant quads and memory as before the
fix. Flythrough (the first since the pit was doubled), two runs: avg 1.54 / 1.46 ms, p99 3.8 /
3.5 ms, p99.9 6.8 / 6.4 ms, max 23 ms, 13 / 14 frames over 16.7 ms, none over 33 ms. That is
in line with the last recorded run (1.40 ms, 13 frames over 16.7 ms). One run with the skirt
version gave 1.18 ms; whether that was noise was not checked.

### Deep sea and the pit through two layers (2026-12-16)

The island now owns everything down to −1,500 (the pit with its ledges, the sea down to its bed
at −1,400), instead of the density layers from −500. `bench`: chunk generation and meshing
unchanged (0.6–2.4 ms and 0.7–2.7 ms a chunk). The streaming spot at (300, −1900, 200) settles in
1.86 s (was 1.49) and uses 167 MB of GPU memory (was 241), because the funnel above it is open
where Forest Depths used to be solid caves. Captures: distant quads up where the deep sea's flank
is in view (coast 293k → 406k, ring 267k → 320k), the same elsewhere. Flythrough: avg 1.43 ms,
p99 3.4 ms, p99.9 6.1 ms, max 24 ms, 7 frames over 16.7 ms, none over 33 ms (before: 1.46–1.54 ms
and 13–14 frames).

### Light from the shaft and the veil (2026-12-16)

Terrain below the sun is lit by the force field's light down the shaft, and fades into a veil
by vertical distance (replacing the pit gloom). A few more instructions per pixel. Flythrough:
avg 1.40 ms, p99 3.2 ms, p99.9 5.9 ms, max 27 ms, 8 frames over 16.7 ms, none over 33 ms (before:
1.43 ms, 7 frames), so no measurable cost.

### Glow in the shaft (2026-12-16)

The air in the shaft glows (8 samples along each pixel's view ray), and the light is brighter
with the camera in the shaft; then retuned for contrast (a key and fill light in the shaft,
glow only past 300 blocks). After retuning: avg 1.44 ms, p99 3.4 ms, p99.9 6.7 ms, 7 frames over
16.7 ms. Flythrough: avg 1.40 ms, p99 3.3 ms, p99.9 5.9 ms, max
25 ms, 7 frames over 16.7 ms, none over 33 ms: no measurable cost.

### Staircases and caves in the pit (2026-12-16)

The pit's ledges became four walkable staircases, with grottos and tunnels in the wall. Chunks
on the pit wall (one thread, 125 chunks each at four spots from −230 to −1,200) generate in
3.3–4.0 ms, of which the caves take 0.6–0.8 ms (2.7–3.2 ms with them switched off); `bench`
spots are away from the wall and unchanged. Flythrough: avg 1.40 ms, p99 3.3 ms, p99.9 6.0 ms,
max 22 ms, 7 frames over 16.7 ms, none over 33 ms: unchanged.

### Openness: caves dark by how closed in they are (2026-12-16)

The mesher casts 26 short rays from the open block in front of each face to find how closed
in it is, and the light is scaled by it. `bench` single-thread meshing, before → after:
(300, −1900, 200) in Hanging Gardens' shaft 2.67 → 4.27 ms, (100, −3900, 100) at Mycelium's
shaft 2.03 → 3.36 ms, the surface 1.76 → 2.06 ms; (0, −6200, 300), away from the shaft's
light, skips it (2.12 → 2.20 ms). Quads per chunk +5–10% in lit caves (darkness levels break
some merges). Streaming settles 0.1–0.2 s later in the shaft (1.83 → 2.02 s, 1.15 → 1.34 s).
Flythrough: avg 1.41 ms, p99 3.4 ms, p99.9 6.1 ms, max 24 ms, 6 frames over 16.7 ms, none over
33 ms: unchanged.

### Layer generators, per-layer checks and waterfalls (2026-12-16)

Generation now hands each layer to a `LayerGenerator`; the island and the generic lower layers
were split out unchanged (a checksum over 189 chunks and every distant level matched before and
after). Waterfalls add a one-off 0.1 s per seed to work them out, then only stamping.
`bench` now has one spot per layer; The Edge's moved from open air in the pit (nothing to
measure) to the wall at (690, −300, 650): gen 4.64 ms, mesh 3.39 ms, 283 quads per chunk,
settles in 1.53 s. Forest Depths (700, −1100, 400): gen 3.61 ms, mesh 5.87 ms, 2,114 quads,
settles in 1.62 s. Flythrough: avg 1.38 ms, p99 3.4 ms, p99.9 6.4 ms, max 22 ms, 6 frames
over 16.7 ms, none over 33 ms: unchanged.

### Textured faces, shadows, bloom and plants (2026-12-17)

Faces got per-texel patterns and bumps in the fragment shader, the key light a four-cascade
shadow map (2,048² each, near chunks into all, distant terrain into the outer two), the scene
16-bit float colour with bloom and a tone curve, and grass and moss small instanced plants within
44 blocks ([`architecture.md`](architecture.md#rendering-worldrenderer)). Flythrough: avg 1.55 ms
(~645 fps), p50 1.40, p95 2.93, p99 3.84, p99.9 6.01, max 16.5 ms, no frames over 16.7 ms. The
last run recorded before (island, sky and sea, 2026-12-16) averaged 1.40 ms, but the working tree
had changed since, so the difference isn't all this change. The flythrough spends little time
near grass, so the plants' cost on open meadows isn't in these numbers; the F3 overlay shows
the GPU time of shadows, world and post together, and how many plants are drawn. `bench` after:
near chunks mesh in 0.55–3.74 ms single-threaded; collecting plants is one pass over the chunk's
blocks. No `bench` run from just before the change exists to compare.

### Fine blocks and models (2026-12-17)

Blocks of 4 × 4 × 4 quarter-block cubes for thin and round shapes (nets, round trunks, roots up
to radius 2.5, mushrooms), merged across blocks, and turnable models of such cubes
([`architecture.md`](architecture.md#rendering-worldrenderer)); the tone curve's knee went from
0.65 to 0.9 in the same run. Flythrough: avg 1.56 ms (~641 fps), p50 1.40, p95 2.93, p99 3.80,
p99.9 5.80, max 17.8 ms, one frame over 16.7 ms: no change from the entry above. `bench`: Forest
Depths 4,040 quads a chunk, a third of them fine cubes (all its trees are round now), mesh
6–9.5 ms single-threaded (was 6); Oceania 160, 44% fine (mushrooms); the other spots are
unchanged. In captures, the forest's roots view went from 0.75 M near quads to 1.06 M, the Throat's
and the Boiler's barely moved. Rods thicker than 2.5 stay whole blocks because cubes on their
surface quadrupled the quads.

### Fading level-of-detail swaps, calmer textures, more in distant terrain (2026-12-20)

Swaps between levels of detail fade over 0.6 s with a second terrain program; texel noise fades
by a pixel's longer footprint; the gardens' trees and the Drain's and Boiler's water are in
distant terrain up to 8-block voxels. Flythrough, same machine, before: avg 1.55 / 1.63 ms,
p99 3.96 / 4.04, max 17.9 / 21.3 ms, 1 / 3 frames over 16.7 ms. After: avg 1.87 / 1.69 ms,
p99 4.46 / 4.22, max 17.4 / 17.7 ms, 1 / 1 frame over 16.7 ms. So about 0.1–0.2 ms more on
average (the fade pass's extra program switches and draws, and the added distant geometry);
worst frames unchanged. Not split up further.

### Deeper, wider lower layers (2026-12-20)

The layers below the Throat grew from 6 km to 8.9 km deep and up to 11,200 across (the Cloud
Floor 6,400 across and 2,600 high, the forest 8,000, the sea 11,200), with ~4× the trees, a few
hundred stone spires, six root tunnels and the mother tree's crown. Not measured yet: the
flythrough still stops at y = −6,900 (now inside the Splinters' ripped stone) and the bench
spots moved, so older numbers don't compare. Known costs: `RootedForest` builds in ~580 ms per seed (was ~140)
and holds ~50 MB; the test JVM's heap is raised to 2 GB for it. To do: run `bench` and the
flythrough on the desktop, and decide whether the flythrough should go on down.

### Swaps without gaps (2026-12-21)

Chunks leaving their level's region stay until the coarser chunk over them has arrived, every swap
cross-fades both ways, and the rim of each hole is loaded ahead. `./gradlew swaps` (fades on):
fast flying across the Gardens went from 4 frames with over 2 % of the picture jumping at once
(chunk-sized gaps to the sky) and a worst frame of 2.9 % to none over 0.5 % and a worst of 0.33 %;
no path has a frame over 2 %. Near chunks arrive 176+ blocks from the camera even falling at
70 blocks/s. Flythrough on the desktop, same tree, the fix switched off by a temporary flag: avg
2.10 / 2.13 ms, p99 4.43 / 4.55, max 17.7 / 20.2 ms; on: avg 2.17 / 2.17 ms, p99 4.77 / 4.88, max
18.4 / 21.7 ms; 1 frame over 16.7 ms either way. So about 0.05 ms on average for the extra coarse
chunks and hand-over bookkeeping. (Both are slower than the fading entry's numbers above because the
lower layers grew in between.)

### Growth, powers and the Throat's caves (2026-12-21)

Flythrough before / after, one run each: avg 2.52 / 2.49 ms, p99 5.42 / 5.12, max 26.9 / 22.3 ms, 2 / 2 frames
over 16.7 ms: no difference. The route has no edits on it, so what edits cost was timed alone:

- Growth stops for the frame after 2 ms: at most 3.2 ms in a frame catching up 45 days over a tunnel and
  a crater (about 1,000 blocks), where it took up to 19 ms before that limit.
- Copying a coarse chunk's edits on the main thread (`DistantEdits.patch`): 3–5 ms on average, 5.8 ms at worst, for a crater of
  216,609 blocks. Normal digging is a thousandth of that. (Since 2026-12-24 nothing is copied: [below](#the-start-and-saving-2026-12-24).)
- Rubble falling outside the loaded world, up to 115 pieces from five blasts in the Throat, with everything else
  in the air: 0.06–0.09 ms a tick (median), 0.6–0.8 ms p99, 3–8 ms in the worst tick of 3,600, run at 12 times
  normal speed without the game round it.

Not measured: frame times while a blast's rubble is in the air.

### Far mountains shade the near ground (2026-12-21)

Every sun cascade looks 2,536 blocks towards the sun and distant terrain casts into all four, so a
mountain's shadow no longer stops 96 blocks from the camera. The standard flythrough leaves the
sun within seconds, so this was measured with its path moved to the sunlit ring (radius 1,150,
y 260 to 140, 15 s), two runs each, alternating: before avg 4.97 / 5.21 ms, p99 9.24 / 9.10;
after avg 5.57 / 5.59 ms, p99 10.30 / 9.91. So about 0.4–0.6 ms more in sunlight. Below
y ≈ −305 the sun casts nothing and nothing changed.

### Streams, ponds and cascades redone (2026-12-21)

247 waterfalls instead of 70, and streams in distant terrain. One flythrough each, before / after: avg
2.56 / 2.58 ms, p99 5.64 / 5.44, p99.9 9.19 / 7.92, max 20.3 / 19.7, frames over 16.7 ms 3 / 1: no
difference to see.

### Trees in distant terrain, waterfalls as closed sheets (2026-12-21)

The island's trees show up to 8-block voxels, and 200 rapids are drawn as sheets of their own. Captures,
distant quads before / after: `forest-ledges` 239k / 324k, `forest-funnel` 444k / 519k, `edge-ledges` 325k /
343k, `ring` 333k / 349k. Flythrough, two runs each, alternating, before: avg 2.67 / 2.89 ms, p99 5.74 / 6.10,
1 / 3 frames over 16.7 ms; after: avg 2.76 / 2.82 ms, p99 5.82 / 6.05, 6 / 0 frames: no difference beyond the
runs' own.

### Vines, trees and all else in distant terrain, falls into the gardens (2026-12-21)

Strands in distant terrain, trees up to 16-block voxels, distant grain in the shader, and falls that go on into
the Hanging Gardens. Captures, distant quads before / after: `edge-ledges` 343k / 352k, `forest-ledges`
324k / 372k, `forest-funnel` 519k / 692k, `gardens-dome` 524k / 701k, `gardens-shaft` 508k / 690k (100 / 135 MB of
GPU memory, the most of these). Flythrough, two runs each, alternating, before: avg 4.08 / 2.85 ms, p99 15.67 / 6.13;
after: avg 2.72 / 2.57 ms, p99 5.94 / 5.61, 5 / 6 frames over 16.7 ms. The first "before" run was disturbed, and
"after" had another change to clouds and shadows in it, so this shows no slowdown, not a gain. An earlier four
runs of this change alone, with tests running beside them: 2.90 / 3.00 before, 3.03 / 3.28 after.

### Darkness and cliff caves in distant terrain (2026-12-21)

2- and 4-block voxels are dark where closed in, 2-block voxels have the pit wall's caves, and the far sides of vines
are no longer shaded. Flythrough, two runs each, alternating, before: avg 2.28 / 2.39 ms, p99 6.03 / 6.25, 8 / 2 frames over
16.7 ms; after: avg 1.82 / 1.95 ms, p99 4.58 / 5.05, 0 / 1 over (that one 40.8 ms). Another copy of the game was running beside
all four. Probably the vines: nothing else in it draws less.

Building distant terrain costs more (`bench`, ms to mesh a chunk and quads a chunk, before / after): Cloud Floor 2-block voxels
3.8–5.6 / 9.5 ms and 1,360 / 1,594 quads, 4-block 4.4–6.3 / 8.5 ms and 3,682 / 4,413; Hanging Gardens 2-block 2.6–2.9 / 4.8 ms and
1,071 / 1,112. On the surface nothing measurable. With 8 shades and 8-block voxels too it was 1,685, 4,746 and 5,628 (from
4,853) quads in the Cloud Floor, for no visible gain. Loading everything near from nothing takes as long as before.

### Less CPU (2026-12-21)

Loading terrain kept up to 10 workers busy, and working out the island's water used every core. Now: 4 workers, and 4 threads
for streams; columns shared by all the chunks standing on one another (`ColumnGrid`); the shift of the rock's bands worked
out once a column, not once a block; the F3 text worked out 8 times a second, not every frame. The world is the same
block for block (hashes of 1,820 near and distant pieces on each of seeds 42 and 7).

The game in a hidden window at 144 Hz, processor cores in use on average, one run each, before / after:

| | Before | After |
|---|---|---|
| Start, before the first frame | 5.6 | 3.6 |
| First 7 s at spawn, loading | 6.5 | 4.1 |
| Flying at 14 blocks/s | 1.0 | 0.8 |
| Flying at 60 blocks/s | 4.4 | 2.8 |
| Standing still, all loaded | 0.6 | 0.6 |
| First 7 s at (260, −2300, 0) | 8.8 | 5.2 |

The workers' own CPU time for loading at spawn and for flying at 60 blocks/s fell by over 40%. Falling at 60 blocks/s from
−2,300 to −3,900, no chunk within 3 of the player was missing, before or after. Flythrough after: 4.6 cores on average, 5.3 at
most (about 10 before, from one 5 s sample), avg 2.90 ms, p99 6.27, max 10.17, none over 16.7 ms.

The price is loading from nothing in the lower layers: `bench` settles in 15.4 s in the Splinters and 11.5 s in the Cloud
Floor, 1 to 7 s elsewhere, nearest chunks first. At the flythrough's 140 blocks/s near chunks fall behind down there and
distant terrain stands in.

### Travelling fast (2026-12-21)

For delvers who cross the map in seconds: the way ahead loads first, and the player brakes before missing chunks instead of
stopping dead. Straight flights with collision, 4 workers, asked for 1,071 blocks/s; the average includes speeding up. Other
jobs ran on the machine in the "before" runs, so take them as rough:

| Route | Before: blocks/s, time frozen | After: blocks/s, time frozen |
|---|---|---|
| Down the pit | 325, 48% | 889, 0% |
| Clouds | 290 and 996, 69% and 1% | 1,044, 0% |
| Oceania | 637, 30% | 1,050, 0% |
| Splinters | 315 and 315, 54% and 58% | 988, 0% |

At 250 blocks/s the same routes and one across the pit ran at full speed, never frozen (before: up to 26% of the time).
Processor use after: 3.7 to 5.6 cores.

**Speed limits.** The brake is a safety net; a power's speed should stay below where it acts. That was 500 blocks/s at worst (the
Splinters; most dives 700, at the 200 blocks loaded up and down) until the path itself got the front of the queue
([architecture](architecture.md)). Since then, the fastest straight flight in blocks/s at which it never acts, over 4,000 blocks or
more from a standing start, through rock too, default render distance. Steps tried: 500 to 8,000; each limit held twice.
"2 workers" is what an 8-thread processor gets (`-XX:ActiveProcessorCount=8`), but on this Ryzen 7 3700X's cores, so an old PC would
do worse:

| Layer | 4 workers | 2 workers |
|---|---|---|
| Surface | 2,500 | 2,500 |
| The Edge | 5,000 | 4,000 |
| Forest Depths | 5,000 | 4,000 |
| Hanging Gardens | 5,000 | 4,000 |
| The Throat | 5,000 | 3,000 |
| Cloud Floor | 3,000 | 2,500 |
| The Splinters | 2,500 | 1,500 |
| Upside-Down Forest | 3,000 | 2,000 |
| Oceania | 3,000 | 2,500 |
| The Drain | 4,000 | 3,000 |
| The Boiler | 3,000 | 3,000 |
| The Source | 4,000 | 3,000 |
| Diving from the surface to the bottom | 2,500 | 2,500 |

Frames in these flights averaged 0.5 to 1.8 ms, worst 19 to 30 ms, with 0.1 to 0.6% over 16.7 ms; the test's own processor readings may
be behind some of those. The flythrough is unchanged: avg 1.49 ms before, 1.48 after, p99 3.43 and 3.38, none over 16.7 ms, 5.2 cores both.

What gives way instead is the picture: at 2,000 blocks/s the surroundings are distant terrain of 8 to 16 block cubes, half the size they
were before it loaded along the way too.
**Turning (2026-12-22).** The path was straight at first, so a turn swept its far end over thousands of chunks nobody reached and
the brake acted most of the time. Oceania at 2,500 blocks/s with collision, 4 workers; averages over 4 s from a standing start, which can
reach 2,330 to 2,440:

| Flight | Straight path | Following the course |
|---|---|---|
| Turning 90° a second | 998 | 2,201, with other jobs running |
| Turning 180° a second | 721 | 2,331 |
| 90° flicks of the view in 0.15 s, every 0.8 s | not measured | 2,245 to 2,314 (96 to 99% of the speed kept) |

At 3,000 there the flicks keep 95 to 96%, the rest all of it. In the Splinters, Upside-Down Forest, Forest Depths and Boiler at 2,500, and with 2 workers
at 1,500 in Oceania and the Splinters, the next chunks were late in at most 1.8% of frames. Processor use 4.4 to 6.8 cores with 4 workers, 2.7 to 4.1 with 2.
The first seconds after starting the game are worse, until Java has compiled the generators. The flythrough, with other jobs running, twice
each: avg 4.16 and 4.05 ms before, 3.63 and 3.75 after. The outer wall of Oceania is about 5,500 blocks out, two seconds away at this speed.

The wheel then went up to 3,000 blocks/s, and Shift to 5,000. In Oceania with 4 workers, turning 180° a second at 3,000 keeps all of
the speed (2,801 to 2,807 on average) and at 5,000 98 to 99%, with no chunk late. The 90° flicks at 5,000 keep 87 to 89%, with chunks late in 4 to 7% of
frames. Processor use 5.3 to 9.1 cores, highest just after starting.

### The whirlpool's eruption (2026-12-21)

GPU time of the frame (shadows, world, post) with and without the geyser's 74,800 cubes over the sea,
alternating frame by frame from a still camera, median of 300 each, on an RTX 3080 Ti. Worst of 15, 25
and 40 s into the cycle:

| Camera | 1600×900: without → with | 2560×1440: without → with |
|---|---|---|
| 640 blocks away | 0.85 → 1.04 ms | 1.54 → 1.79 ms |
| 200 blocks away | 0.81 → 1.28 ms | 1.47 → 2.35 ms |
| 70 blocks away, the cloud filling the view | 0.78 → 2.07 ms | 1.43 → 4.40 ms |
| Inside the cloud | 0.81 → 1.39 ms | 1.48 → 2.71 ms |

The cost grows with the pixels the see-through cubes cover, not with their number: up close at 1440p it
is 3 ms. If a weaker GPU needs it cheaper, draw fewer, more solid cubes near the camera. It is only drawn
from about 8 to 100 s into each 300 s cycle. Other programs were using the GPU during the run. CPU time
wasn't measured.

### The town (2026-12-21)

`bench` at the middle of the town against the empty slope at spawn, same machine, 5 × 5 × 5 chunks:

| | Slope | Town |
|---|---|---|
| Generate a chunk | 8.1 ms | 16.6 ms |
| Mesh a chunk | 2.5 ms | 13.0 ms |
| Quads a chunk | 45 | 3,576 |
| Everything near loaded from nothing | 0.86 s | 1.69 s |
| Near meshes on the GPU | 11 MB | 34 MB |

As heavy as the deep layers, over an area some 400 blocks across. The flythrough, which doesn't pass it: avg 1.46 ms,
p99 3.45 ms, max 8.25 ms, no frame over 16.7 ms. Frame times in the town itself weren't measured. Working the town out takes about 3 s
beside other work (sites 1.1, plan 1.4, building 0.9); chunks at spawn wait only for the first.

With the path and the ropeway (2026-12-22), working it out takes 1.4 s after the plan, 1.0 to 2.6 on 52 seeds, now on four
low-priority threads. Flythrough with the town switched off by a temporary flag and with it, two runs each,
alternating, on the streaming code of `4e6d2e6`: avg 1.58 / 1.59 ms without, 1.58 / 1.58 with; p99 3.84 / 3.83 and 3.83 / 3.84;
3 / 1 and 1 / 0 frames over 16.7 ms. So it costs nothing there. Frame times along the path weren't measured.

### People, ships and animals (2026-12-22)

`--flythrough=town` circles three places for 12 s each once they have loaded, `town-empty` the same with nobody there. Two runs of
each, alternating (the last column: two more after the fix below):

| | Empty: avg, p99 | Peopled: avg, p99 | After the fix: avg, p99, worst |
|---|---|---|---|
| Square | 3.08 / 3.04, 4.27 / 4.11 ms | 3.70 / 3.82, 5.35 / 5.55 ms | 3.71 / 3.72, 5.25 / 5.29, 13.4 / 13.2 ms |
| Station on the lip | 3.26 / 3.20, 4.21 / 4.17 | 3.64 / 3.69, 4.91 / 4.69 | 3.60 / 3.69, 4.71 / 4.76, 8.9 / 8.5 |
| Port | 3.03 / 3.15, 3.63 / 4.16 | 3.77 / 3.62, 4.60 / 4.50 | 3.81 / 3.81, 4.92 / 4.63, 8.4 / 6.1 |

So they cost 0.4 to 0.8 ms a frame. The first frame with everybody in it took 33 to 41 ms: some 50 figures' meshes, the machines' and all
animals near were made in it. Now the shapes are worked out on the life thread, at most 3 meshes are sent to the GPU a
frame, and one square of animals is filled a frame. The descent (`--flythrough`), before that fix: avg 1.47, p99 3.47, max 9.15 ms, no
frame over 16.7.

People appear 20 to 25 s after the game starts (three seeds, `Life` alone on a low-priority thread, nothing else running); most of it is
finding ways between their places. The town stands empty until then.

### Woods, timber, and a ropeway that stops (2026-12-22)

`--flythrough=town` with the version before (`38e1d1b`) and with this, one run each straight after the other. The game itself was open
beside it, so all of it is slower than the table above and only the difference says anything:

| | Before: avg, p99 | After: avg, p99 |
|---|---|---|
| Square | 5.33, 9.00 ms | 5.78, 10.38 ms |
| Station on the lip | 5.21, 8.42 | 5.51, 10.73 |
| Port | 5.00, 7.80 | 5.06, 8.23 |

So up to half a millisecond a frame, most of it probably the denser woods round the town. An earlier pair was thrown away: the machine was
busier during one of its runs. To be measured again on a quiet machine.

### Supply chains (2026-12-22)

80 more people, the piles between them, and six more kinds of building. `--flythrough=town` with the version before (`01a0431`) and with this, two runs
each, in the order before, after, after, before:

| | Before: avg, p99 | After: avg, p99 |
|---|---|---|
| Square | 4.80 / 4.82, 7.16 / 6.93 ms | 4.91 / 5.38, 7.18 / 9.13 ms |
| Station on the lip | 4.87 / 4.90, 8.53 / 7.37 | 4.82 / 5.20, 7.13 / 8.36 |
| Port | 4.45 / 4.77, 6.54 / 7.19 | 4.37 / 4.48, 5.99 / 6.59 |

At most half a millisecond a frame, and less than the runs differ among themselves at two of the three. 0 / 1 frames over 16.7 ms before, 3 / 1 after, none over 33.
Finding everybody's ways takes 16.7 s instead of 15.2 on seed 42, and 15.9 instead of 13.7 on 1749940626 (`Life.cast` alone, one run each).

### No loose rock at the pit (2026-12-22)

Every chunk by the pit's wall is searched for rock that hangs on nothing. `bench` with the version before (`01a0431`) and with everything
since, two runs each, in the order before, after, after, before: chunks on the Edge's wall 3.94, 3.90 / 4.14, 4.08 ms to generate, in the
town 31.4, 30.9 / 32.7, 31.9; loading round the Edge 2.58, 2.67 / 2.72, 2.65 s. The search itself is 0.08 ms: it goes through a chunk's
rock 32 blocks at a time, leaves the chunk only for pieces that do, straight away from the pit, and looks a second time only where the town
built something. Block by block and twice in every chunk it was 0.76 ms. Frame times weren't measured again.

### A few lakes instead of many ponds (2026-12-22)

Seed 42 has 10 lakes and about 90,000 stream blocks instead of 149 lakes, 90 ponds and 205,000. `bench` for the island's layers, two runs
each, alternating, before / after: chunks in the town 34.5, 35.3 / 26.0, 28.6 ms to generate, 15.8, 16.4 / 14.4, 15.0 to mesh (3,141 / 2,991
quads each); loading round the town 2.31, 2.10 / 2.76, 2.43 s; the other spots and distant terrain the same within the
runs' own spread. The town's layout changed too, so its numbers aren't the water's alone. Frame times weren't measured.

### Things, guards, crime and rebuilding (2026-12-22)

`--flythrough=town` with the version before (`99d1649`) and with this, two runs each, in the order before, after, after, before, on a quiet
machine. From here on the flythrough also draws what lies about and what the player holds, as the game does.

| | Before: avg, p99, worst | After: avg, p99, worst |
|---|---|---|
| Square | 4.80 / 4.92, 6.83 / 7.02, 19.0 / 21.3 ms | 5.08 / 5.14, 8.56 / 7.53, 20.0 / 25.8 ms |
| Station on the lip | 4.57 / 4.89, 6.25 / 6.72, 9.9 / 8.6 | 4.72 / 4.78, 6.41 / 6.12, 8.7 / 9.2 |
| Port | 4.25 / 4.28, 5.66 / 5.73, 7.5 / 8.5 | 4.36 / 4.41, 5.80 / 5.79, 19.2 / 7.8 |

At most 0.3 ms a frame. The descent (`--flythrough`), same order: avg 1.69 / 2.15 before, 1.75 / 1.74 after, no frame over 16.7 ms after.

The moment the people arrive cost one frame of 28 to 35 ms at first: the shape of each kind of thing was worked out when it was first drawn, and
the people, the town and its tables were all looked over in one tick. The shapes are now made on the life thread (`Things.all`), and the rest is
spread over a dozen ticks (`PlayMode.meet`), each part 8 ms or less.

What stays in memory once everybody is there went from 384 to 268 MB (seed 7, `Life` alone): the sawyers' day held on to every way through the town that had been
worked out. Ways looked for later, by people off their day, are let go of past 600 chunks, about 80 MB.

Not in the table: the helmets, clothes and the bag's slots, which came after it. Measured the same day on a busy machine, five runs of each version in turns:
the middle one of five was 5.9 / 6.1 / 6.3 ms before (square, station, port) and 6.9 / 7.6 / 5.8 after, but single runs of either lay anywhere from
4.8 to 11.2 ms. So nothing is settled by it; worth repeating on a quiet one.

### Shelters and abandoned places (2026-12-23)

Against the version before (`4e0926f`).

A chunk near a place builds the whole of it the first time, on its worker: 15 to 130 ms of processor time on average, by layer, and a third of a second at most.
More than half of that is bare ground, up to 23 chunks of it, in which a hollow is looked for that shows nothing to the middle of the shaft. The place is kept,
and after that such a chunk costs what it did. What a layer's spots are, and its shelter, is found once, when anything there is first asked for: 0.1 to 1 s, in
Forest Depths up to 2. `Nearby` does that in the background from the start of the game, 4 to 5 s of one thread for all layers.

In processor time, 125 chunks at each of the benchmark's spots below the pit, five worlds. Other programs were running, so it is the differences that count:

| Generating a chunk, ms | Bare ground | With places, the first time | Again |
|---|---|---|---|
| The Edge | 5.78 | 7.18 | 5.95 |
| Forest Depths | 5.55 | 6.93 | 5.68 |
| Hanging Gardens | 0.74 | 2.80 | 0.58 |
| The Throat | 2.19 | 2.45 | 2.10 |
| Cloud Floor | 5.44 | 5.68 | 5.43 |
| The Splinters | 12.14 | 12.63 | 11.78 |
| Upside-Down Forest | 1.99 | 1.85 | 1.78 |
| Oceania | 1.31 | 1.25 | 1.30 |
| The Drain | 0.39 | 0.78 | 0.45 |
| The Boiler | 5.51 | 5.73 | 5.50 |

What follows was measured earlier the same day, two runs each in turns on a quiet machine, when the places still stood in the open. Since they moved into caves
only one flight each was possible, with other programs running: avg 2.75 before and 2.39 ms after, which says no more than that nothing got much slower.

Loading round a spot from empty takes as long as before everywhere (the Cloud Floor 9.99 / 9.98 before, 10.03 / 9.97 s after), and so does meshing, though water
is now looked at cube by cube where it meets small cubes. The descent: avg 1.51 / 1.54 before, 1.53 / 1.53 ms after, p99 3.41 / 3.59 and 3.59 / 3.60, no frame
over 16.7 ms in any.

The descent doesn't stop at a shelter, so eight places were measured by themselves: standing still and looking at each once everything was loaded, 1600 x 900,
no vsync, the graphics card's part included, two runs each.

| Average frame, ms | Before | After | Worst after |
|---|---|---|---|
| The Low Lamp, outside | 2.67 / 2.85 | 2.72 / 2.77 | 3.8 |
| The Low Lamp, inside | 3.51 / 3.53 | 3.81 / 3.82 | 4.9 |
| The tethered house | 5.06 / 3.98 | 4.02 / 4.02 | 5.8 |
| A way station in the Hanging Gardens | 3.70 / 3.61 | 3.66 / 3.85 | 5.4 |
| Bracket camp | 4.52 / 4.22 | 4.62 / 4.43 | 7.7 |
| Oceania's drowned town | 3.44 / 2.44 | 2.56 / 2.54 | 3.7 |
| The Waiting Bell | 2.74 / 2.29 | 2.72 / 2.57 | 5.1 |
| The Last House | 2.05 / 2.09 | 2.62 / 2.21 | 4.4 |

About 0.3 ms more inside the Low Lamp and at the Last House; elsewhere no more than two runs of the same version differ.

In memory the 404 places of seed 42 outside Oceania take 6.4 MB of blocks and 5.9 MB of distant voxels, and no more than 300 are kept; where all the spots are
takes another 6 MB.

### Danger, bases, the leader and the knowledge book (2026-12-23)

`--flythrough=town`, four runs of the version before (`4e0926f`) and five of this, in turns. Other sessions' Java programs came and went meanwhile, and single runs show it; every run is given:

| Average, ms | Before | After |
|---|---|---|
| Square | 5.52, 5.59, 6.26, 7.23 | 5.02, 5.04, 5.11, 8.52, 9.00 |
| Station on the lip | 4.98, 5.11, 5.22, 5.33 | 4.68, 4.93, 5.10, 7.87, 8.29 |
| Port | 4.40, 4.42, 4.71, 4.86 | 4.31, 4.79, 4.92, 5.89, 6.58 |

The three undisturbed runs after are no slower than the ones before (p99 in the square 7.2 to 7.8 ms, 8.9 to 11.3 before). The two slow ones after look like the machine's doing, since the same version ran at full
speed between and after them, but how busy it was during them wasn't recorded. Worth repeating on a quiet one. The descent, one run each: 1.83 ms before, 2.00 after with the processor at 80% when it began, so that settles nothing.

The first frame that showed the town's blood relic took 39 ms or more, because its shape was worked out there. It is made on the life thread now (`Relic.all`), and the worst frame in the square is 25 ms.

The delvers' house came after that table. It was only measured on a very busy machine (an Android emulator took 12 of 16 cores, other Java programs most of the rest),
`4e0926f` and this in turns, p50 because the averages jump about. How busy it was during each run wasn't recorded:

| p50, ms | Before | With the house |
|---|---|---|
| Square | 8.68 | 8.98, 9.31, 9.96, 10.02 |
| Station on the lip | 9.12 | 9.04, 11.84, 8.69, 8.61 |
| Port | 10.82 | 7.45, 10.17, 9.99 |

One run before (a second was cut off) against three and a half after settles nothing about the town's square: worth repeating on a quiet machine. What it did find: the notices' five sheets all
went to the graphics card in the frame after they were painted, 30 ms of work. They go one a frame now, 4 to 10 ms each.

Not measured: a big base with many lamps, and several lanterns at once. The book's pages are painted on a thread of their own.

### Sound, and the floating islands' shade (2026-12-23)

Frame times against the commit before (`4e0926f`), on the desktop. Another clone was running the game most of the time, so each run watched for that,
and only those that ran undisturbed count. Milliseconds a frame:

| Flythrough | Before | After |
|---|---|---|
| Descent, first pair (average / p99 / worst) | 1.60 / 3.64 / 12.8 | 1.60 / 3.76 / 11.0 |
| Descent, second pair | 1.59 / 3.68 / 10.4 | 1.66 / 3.91 / 10.2 |
| Town: square, station, port (averages) | 5.22, 4.71, 5.07 | 5.29, 4.88, 6.02 and 5.28, 5.75, 4.40 |

At most 0.1 ms on the descent, with no frame over 16.7 ms in any of these four. In the town the difference is smaller than that between two runs of the same version.
Two undisturbed runs of the commit before are left out because something else held them up: a descent at 2.06 with frames up to 85 ms, and a town run at 9.76, 7.96, 7.15.
The descent passes the gardens in about ten seconds, too fast for their near chunks to load, so standing among the islands was not timed.

By itself, sound takes 0.013 to 0.050 ms a frame (`Soundscape.frame`, at seven places, played into memory). Its placeholders are made in 1.6 s when the game
starts, on a thread that gives way to all others. The islands' shade is 4.8 MB of GPU memory.

### How bodies move (2026-12-23)

Working out where all 316 of the town's people are and how they hold themselves, on one thread, by itself (processor time, three runs of each version side by side, medians): 0.29 to 0.34 ms a frame before (`a91a913`), 0.42 to 0.45 after.
It left 670 bytes of garbage a frame and leaves none now. In play fewer are posed, only those near enough to be drawn. Most of what it takes is sines, so `Pose.sin` is a short polynomial: with `Math.sin` it took 0.62 ms in one run and 0.34 in another.

`--flythrough=town`, in the order before, after, after, before. **The processor was at 100% throughout, with another session's work, so this settles nothing** beyond there being no large difference:

| Average (p50), ms | Before | After |
|---|---|---|
| Square | 12.52 (11.06), 10.76 (10.04) | 12.97 (11.97), 10.65 (10.20) |
| Station on the lip | 11.89 (10.43), 9.60 (9.43) | 16.35 (11.33), 9.91 (9.74) |
| Port | 15.12 (13.77), 8.23 (7.66) | 11.79 (11.46), 12.00 (10.59) |

Worth repeating on a quiet machine.

### Several worlds, and the first minutes (2026-12-24)

`--flythrough=town,foot` on the desktop, two runs of `f4982e7` and two of this in turns, on a quiet machine. Average / p99, ms:

| Scene | Before | After |
|---|---|---|
| Square | 1.51 / 3.47, 1.60 / 3.51 | 1.83 / 4.26, 1.60 / 3.57 |
| Station on the lip | 1.23 / 2.34, 1.56 / 2.95 | 1.32 / 2.27, 1.20 / 2.53 |
| Port | 1.56 / 2.69, 1.48 / 2.26 | 1.34 / 1.88, 1.53 / 2.89 |
| Standing in the square | 1.32 / 2.07, 1.20 / 1.70 | 1.20 / 1.78, 1.31 / 2.04 |
| Walking through the streets | 1.31 / 2.12, 1.51 / 2.93 | 1.32 / 2.30 |

No difference beyond that between two runs of one version. The first run after found the helmets on the table being shaped in the frame that first showed them (28 ms); they, the bag and the helmet's inside (277 ms) are made on
the life thread now (`Helmet.all`). **Not explained:** one frame of 11 to 20 ms under "hud" at the port, in each of the three runs after that came there from the square and the station, and in neither run before. It is neither the text nor
the crosshair, which were timed, so it is the F3 overlay or the measurement's own; a world that is played has the overlay off.

Planning the town and making its people takes as long as before (22.2 and 23.3 s together, 22.7 and 27.3 before; processor of the desktop, each by itself). What changed is when: `Start` begins with it while a book is open on the shelf, or at once if there is only one.
A new world waits on the page of its book until its people are there, since one of them has to put the helmet on (15 to 23 s from the moment `Start` begins with it, and about 5 s more since they have evenings and beds: 27 s against 22 for seed 7), and so does one that was left while somebody sat on the bench or lay dead (`sits` in its `.about`);
any other waits only for its town, about 7 s from a cold start. After the page a new one stays dark until the chunks round the bench are drawn (`AbyssGame.built`: 2 to each side, 1 up and down; 8 s at most, for a machine that is slower or busy), so that nobody sees the house put itself together: 2.8 to 3.9 s
in `worldsRun`, 4.3 to 5.8 s with 3 to each side.

Going in and out of worlds (`worldsRun`, seeds 42 and 7, then 42 again) held 0.6 GB of heap in the first world and 0.9 to 1.0 in the others, and nothing once all were left.

### Creatures below (2026-12-24)

`--hidden --flythrough=wild` on the desktop: a ledge with whole homes set round one, next to the same place with none. Hidden, so only to be held against each other. Two runs, ms a frame:

| Scene | Creatures within 30 blocks | The main thread works | 1 in 100 | A frame |
|---|---|---|---|---|
| `wild-forest-empty`, at night | 0 | 1.25, 1.23 | 1.94, 1.93 | 2.92, 3.00 |
| `wild-forest`, at night | 42 (counted in the second run) | 1.76, 1.73 | 2.85, 2.88 | 3.86, 3.93 |
| `wild-edge`, by day | 28 (the same) | 1.51, 1.37 | 2.39, 2.17 | 2.98, 2.91 |

So 42 of them cost the main thread **0.5 ms**, and a frame 0.9: drawing them 0.14, their shadows 0.06, play and sound 0.05, the rest spread thin. That is more than a small fraction of a millisecond, but it is a crowd that doesn't come about:
in twelve simulated walks along ledges (three seeds, 90 s each) at most 18 were within 30 blocks, and at most 78 within the 150 where they are kept. By share, 18 would cost about 0.2 ms; that wasn't timed. `wild-edge` has no empty twin, so its cost isn't known.

The scenes `edge` and `forest` took as long as in `ffeaf03` (1.28 and 1.12 ms of work, a run each). That says only that the machinery costs nothing by itself: `forest` has no creature about, and `edge` 11, none within 30 blocks.

The first frame of a kind took 10.8 ms of play while its shape was being made. All ten and the thorns are made on a thread of their own now (`Pit.shapes`). The worst frame's play is 4.6 ms since, and it was 4.5 in `edge` before there were creatures.

Rules this went by: homes are looked for once a second, not every tick; nobody is there who isn't within 150 blocks of a player; lines of sight are the dearest thing asked, so they come last in a condition.

### The start, and saving (2026-12-24)

Desktop, seed 42, hidden window at 60 frames a second, alone on a quiet PC. Seconds from the start of the program; before is `0dc12ca`. The page of a new world opens when its people are there, that of one somebody played in when its town is.

| | First start: before | after | Second start: before | after |
|---|---|---|---|---|
| The town is there | 7.4 | 7.4 | 7.3, 7.4 | **1.7, 1.6** |
| Its people are there | 30.2 | 25.9 | 29.5, 30.1 | **6.7, 6.6** |
| One sees something, going in as soon as people are there | 33.4 | 28.9 | 32.8, 33.1 | 11.0, 10.9 |
| All terrain is there | 40.2 | 35.9 | 39.8, 40.1 | 17.8, 17.6 |

With every processor busy with other sessions' tests and films, both versions running side by side: people are there on a first start after 46.3 → 40.5 s (seed 42), 37.0 → 29.7 (7) and 37.8 → 28.7 (1749940626); on a second one after 37.3 → 8.0, 49.4 → 13.2 and
42.8 → 10.0.

- **What it went on.** Of the people's time 40% were the ways they go, and 36% shaping their figures. The ways are kept now, and so are the water, the sites, the plan and the town ([`architecture.md`](architecture.md#streaming-chunkstreamer)). The figures are shaped by several threads,
  and the faces of only those cubes are looked at that have an open side. That is where the first start got faster, though it now writes the files too.
- **What a second start still does** is to make the people from their code (4 to 5 s), so that a change to them shows at once, and to read 25 to 40 MB.
- **Shaping on several threads hung the game at first**: `BookView` has a figure as a constant, its pieces waited for the class and the class for them. Only the town's people are shaped so now (`FigureTest`).

**Saving.** What the frame that saves takes, all of it, ms: three saves in a row with a change every 20 frames, a busy PC, both versions side by side.

| Blocks changed | Before | After | A frame otherwise |
|---|---|---|---|
| 1,000 | 12.5, 3.0, 4.0 | 10.6, 3.6, 2.9 | 2.2 |
| 1,000,000 | 163.7, 98.2, 112.6 | 14.4, 3.3, 2.5 | 2.3 |
| the same again | 159.4, 313.2, 120.3 | 15.3, 2.8, 2.7 | 2.3 |

The first save of a run takes 10 to 15 ms whatever was changed, in both versions: its code runs for the first time. 
**Digging in such a world.** With a million blocks changed close together, every further change there held up a frame for 100 to 1,000 ms, every 240 frames as long as somebody went on: `DistantEdits.patch` copied every changed block a distant chunk can see, on
the main thread, for each of the five levels. Now it only gathers the chunks' packed edits, the same bytes that are saved, and the jobs look through them. One change with everything round it, on the main thread: 27 to 40 ms a level → 0.9 for all of them together, which is packing the one chunk again.
A saved world with a million changes, loaded, with a change every 20 frames and three saves, 66 s, both versions side by side:

| | Before | After |
|---|---|---|
| Half of the frames | 2.6 | 2.4 |
| 1 in 1,000 | 101.6 | 9.6 |
| The longest | 166.8 | 14.5 |

A program that saved 150,000 changed blocks over and over was killed 25 times at any moment, 23 of them in the middle of writing: the save was whole and of one moment every time.

### Artifacts, augments and the doors that lead elsewhere (2026-12-25)

`--hidden --flythrough=square,walk,edge,forest,base,bag,wild-forest` on the desktop, `4e47d0b` and the version with all of them in turn, two runs each. Hidden, so only to be held
against each other. What the main thread works, ms a frame:

| Scene | Before | With all of them |
|---|---|---|
| `square` | 1.93, 1.95 | 1.94, 1.95 |
| `walk` | 1.49, 1.50 | 1.51, 1.49 |
| `edge` | 1.20, 1.21 | 1.21, 1.20 |
| `forest` | 1.77, 1.76 | 1.77, 1.77 |
| `base` | 1.75, 1.75 | 1.76, 1.76 |
| `bag` | 1.75, 1.77 | 1.77, 1.77 |
| `wild-forest` | 2.60, 2.62 | 2.62, 2.63 |

The card took the same to within 0.02 ms. So they cost nothing worth the name while nobody uses them. **What one costs in use wasn't measured this way**: no scene of the flythrough has a Rock-sight Lantern, First Light, the
Last Word's beam or somebody with everything grown in. Rough numbers while it was built: the Rock-sight Lantern about 1 ms on the main thread and 1 to 3 on the card.

### Creatures all the way down (2026-12-25)

`--hidden --flythrough=deep` on the desktop: in four layers the spot where most homes of those [below the forest](creatures.md#below-the-forest) lie close together, with whoever lives there, next to the same spot with nobody. Hidden, and other sessions kept every processor busy, so only to be held against
each other. Two runs, ms a frame:

| Scene | Creatures, and within 30 blocks | The main thread works | 1 in 100 | A frame | The worst frame |
|---|---|---|---|---|---|
| `deep-throat`, at dusk | 97, 5 | 1.13, 1.35 | 1.83, 2.58 | 1.17, 1.41 | 5.35, 7.23 |
| `deep-throat-empty` | 0 | 1.17, 1.13 | 1.87, 1.82 | 1.22, 1.20 | 5.82, 7.08 |
| `deep-cloud-floor` | 8, 7 | 2.47, 2.47 | 3.27, 3.40 | 2.53, 2.63 | 5.60, 9.21 |
| `deep-cloud-floor-empty` | 0 | 2.37, 2.42 | 3.14, 3.29 | 2.43, 2.48 | 7.29, 10.18 |
| `deep-oceania` | 8, 5 | 1.73, 1.76 | 2.29, 2.15 | 1.80, 1.80 | 3.29, 3.50 |
| `deep-oceania-empty` | 0 | 1.72, 1.69 | 2.29, 2.12 | 1.79, 1.73 | 6.02, 4.39 |
| `deep-boiler` | 15, 4 | 2.11, 1.52 | 3.33, 2.20 | 2.19, 1.59 | 6.49, 4.43 |
| `deep-boiler-empty` | 0 | 2.02, 1.44 | 3.51, 1.93 | 2.09, 1.50 | 4.18, 3.17 |

In these runs the Risers and Sweeps were drawn in the empty twins too. Without them there (`WorldRenderer.swarming`), the Throat at dusk, the busiest place there is, was measured twice more, turn about: 1.12 and 1.18 ms a frame against 1.04 and 1.05. So a hundred creatures and both swarms together cost
about **0.1 ms** there, as much on the main thread as on the graphics card. The other layers are the same within what two runs differ by.

What that took:

- **A swarm is a formula.** Where each of thousands of Risers and Sweeps is follows from the hour, the breath and its number, on the graphics card. The processor only knows how thick they are somewhere.
- **The ways of the flocks are found a breath ahead,** on a thread of their own (`Sweeps.ways`). All flocks leave in the same moment, and before this the tick in which the wind turned took up to 28 ms, a frame of 47 that could have come every two and a half minutes. The worst is 5 to 7 now. `DeepLifeTest` holds it there.
- **A layer's homes are worked out once** (`Dens`), on a thread of their own, when somebody first comes near it. Filling one takes under 1 ms.

**Measured again the same day,** after the nets, the heelers, the Old One's wood, the flocks that stay and the larger kettleback had been built, with another session at work on the PC. Half the frames under, with creatures and without, in ms: Throat 1.05 and 0.95, Cloud Floor 2.24 and 2.17, Oceania 1.65 and 1.62, Boiler 1.37 and 1.29. So all of it costs about 0.1 ms still.
In the first run the Cloud Floor had 40 frames over 7 ms, nearly all of them waiting for the picture to be swapped, and one of 25 in which `play` took 22. In a second run of that place alone there were none, and the longest was 3.1. What the 22 ms were wasn't found.

**And after the flocks split and sit, and the kites came,** with other programs at work on the PC again (average ms a frame, with creatures and without): Throat 1.28 and 1.13, with 164 creatures there, most of them kites; Oceania 1.82 and 1.78; Cloud Floor 2.75 and 2.42; Boiler 1.45 and 1.38. The last two were measured before the change below.
At first Oceania took 2.61 and 2.55, 0.8 of that for flocks alone: a flock is six parties now, and all sixteen over the sea were worked out every frame, however far off. Now `Wheels.flying` leaves out those more than 1,500 blocks away, works out those over 450 away five times a second (in between they fly on along the ways they have, `Sweeps.Stream.flown`), and asks for a party's plan once a round instead of at every point of its way. That also took the garbage from 363 KB a frame to 30. After the birds were drawn with their wings further off, so that none grows or vanishes in a jump: Throat 1.04 and 0.95, Oceania 1.70 and 1.67.

**And after the birds got to know the nets, and the Stiltwalkers a new gait** (half the frames under, with creatures and without, one run each with other programs at work): Throat 1.05 and 0.97, Cloud Floor 2.24 and 2.20. A walker takes 0.002 to 0.007 ms a tick. Finding its first footholds as it appears takes 0.4 to 10 ms, once. One frame at the Cloud Floor took 23 ms, 21 of it in `play`; that is probably this, but it wasn't traced.

Not measured: a visible window, a quiet PC, and a fight with a whole pack.

## Open work

- **Near chunks in fast flights**: diving through the Hanging Gardens and crossing and climbing at the Cloud Floor (`swaps`), 7 to 12% fewer arrive since the audit (2026-12-23; three runs,
  both versions held to 60 frames a second). It doesn't show: none arrives closer than 96 blocks, and the picture changes no more from frame to frame than before. The cause wasn't
  found. In one run each it was hardly there (2%) before the audit's last changes, and about half as large without those to the threads' priorities.
- **Memory beside the heap**: 0.3 GB more since the chunks' meshes lie in shared buffers (2026-12-23), perhaps the graphics driver's copies of them. Buffers made with
  `glBufferStorage`, which only the card writes to, might not need any. Not tried.
- **Searching a closed room** takes the drawing thread 4–8 ms, now only when something changed there. It could be a job.
- **Mesh size in deep layers**: greedy merging gains little in noisy, mixed-material caves
  (~3,500 quads per chunk, ~400 MB of GPU memory at depth). Options: drop per-block material
  jitter where it doesn't show, or stop AO from blocking merges.
- **Hidden faces in near chunks**: vine and crystal faces against solid rock are still drawn;
  hide them, or stop generating buried vines.
- **Openness** costs ~1.7 ms a chunk to mesh in the shaft; it could be computed on a coarser grid.
- **Caves in distant terrain**: 2-block voxels have the pit wall's (2026-12-21), the coarser levels drop them. Before that a slab around
  the axis from −3,800 to −4,400 was 5% open from afar versus 37% up close. The shaft stays open at every level.

**Lamps of delvers seen from afar** (`Lights.carried`, `Folk.afar`, 2026-12-26). Hidden, `--gpu`, 1600x900, two runs each with and without far lamps lighting the rock: the card takes 1.23 / 1.24 ms against 1.22 / 1.23 at
`edge`, and 1.78 / 1.78 against 1.77 / 1.78 in `forest`. The delvers who go about far off are in both. Working out where one of them goes takes 0.5 to 1.2 s on a quiet thread, once when somebody comes to a layer and when they move on.

The same day the glow became wider, went right across, and got six lights of its own. `forest` at 22:00, `--hidden --gpu`, two runs each: distant terrain, where it falls, takes 1.10 / 1.11 ms of the card, as before it (1.10 / 1.11).

**The tide, the bed and the breath** (2026-12-26). Hidden, `--gpu`, 1600x900, against the commit before them, with another session at work on the PC, so only the card's own times count, and those roughly.
The sea takes 1.0 to 1.5 ms of the card in `oceania` against 0.3 to 0.7, for its foam lines, and 0.19 against 0.16 in `eruption`; the whole picture there 2.6 to 3.6 ms against 2.5 to 3.1. The Throat's grit
takes 0.06. The foam's noise is worked out only where there can be foam: over the whole sea it took 0.7 ms in `eruption`.
Making a chunk of the bed takes about 1.1 ms against 0.9, in the mother tree's crown 4.8 (12 at most). At the surface `bench` shows no difference. Not measured: a visible window and a quiet PC.

**Finer figures from further off** (`Stage.lod`, 2026-12-26): the finest cubes up to 26 blocks and the next to 52, for everybody and everything, against 8 and 24 for all of them (before, it was 8 to 20 and 24 to 45, by what it was).
Hidden, 2560x1440, with a game open on the PC. In `wild-forest` with `--gpu`, one run each: figures take 0.22 ms of the card against 0.19, their shadows 0.24 against 0.18. Two runs each without it: `stand` and `walk` differ by less than two runs of one version
(the card 3.2 ms in both, of the quieter run). Not measured: a visible window and a quiet PC.

**Coats that hang as cloth** (`Cloth`, 2026-12-26). `--flythrough=square,stand,walk` against the commit before the branch: people and animals 0.41 / 0.31 / 0.27 → 0.96 / 0.70 / 0.55 ms of work a frame, whole frames 2.21 / 1.70 / 1.74 → 2.4 / 1.86 / 1.80 ms. Working it all out for everybody in every frame cost 2.2 ms in the square; what helped is 20 times a second from 10 blocks off, no steps in robes from 20, and no rows below the hem. One row more than the hem has was put back after that, for a steady hem; the run after it was disturbed (everything a third slower), with 1.08 / 0.80 / 0.63 for people.
