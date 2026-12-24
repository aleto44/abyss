# Artifacts

How artifacts are marked, how a player learns what one does, which ones are in the game, and the ideas gathered
so far, from the 2026-12-21 workshop. What artifacts are is in
[`lore.md`](lore.md#artifacts); how augments change the body is in
[`character_design.md`](character_design.md).

## Decided

- **Two kinds:** utility artifacts, which are carried and used, and augments, which grow into the body. **Tools are neither:** a tool is ordinary
  gear, like a rope or a lantern ([`tools.md`](tools.md)).
- **Most artifacts need no drawback.** Some are only good; some have pros and cons.
- **Pros and cons are always marked.** An artifact that has them gives off a faint effect of tiny
  **blue** voxels. The tutorial teaches it: blue means think before you use it.
- **Every other artifact shows its rarity** with the same faint effect in that rarity's colour.
  Only a legendary one is less faint.
- **An unknown artifact is a "?".** It has no name and no description, utility artifact or augment. Its shape
  and its effect are the only clues to what it does.
- **It becomes known** by using it, or by being close to someone else while theirs is seen working.
  From then on it shows its name and what it does. Players close together share what they know,
  and what death does to it depends on the mode ([`modes_and_death.md`](modes_and_death.md)).

## Built

Since 2026-12-22 every artifact under "kept" below lies somewhere in the abyss, with the marking and the "?" as decided.

- **Where.** On floors anywhere from the Edge down, never on the surface. How many there are and how rare goes by depth; no kind belongs to a layer.
  The same seed always has the same finds.
- **How much there is goes by how many a world is made for,** decided with Alex 2026-12-24 (`item/Party`). It is asked once, when the world is made, and can't be changed: nobody who joins later or stops playing makes anything appear
  or vanish. The same ruins stand in all three, with more in them.

  | | Just me | A few (2 to 4) | A bunch (5 to 8) |
  |---|---|---|---|
  | White, green, purple, blue, and small finds | as before | 2 times | 3.5 times |
  | Places of each legendary kind | 2 | 4 | 8 |

  Less than so many times as many people, since a party looks in more places than one does. What lies there is whoever's takes it. What the town has in its chests and shops is the same for all.
  A world from before this is for one.
- **Legendary ones** lie below the first three layers, at least 600 blocks from the next of their kind, as many of each as the world is made for (two for one alone, so that a missed one isn't the end of it). Nobody needs to go without. Nothing in the
  game says so: the hall and the ledger only call gold legendary.
- **Small finds** are what the first ranks bring up: a light with bone grown round it. They do nothing, and the hall pays for them.
- **An augment** is put on by holding the right button for 2.6 seconds, and letting go stops it. It then grows in over three
  game days (an hour of play), and shows on the body as it does.
- **What the lights mean** is shown in the delvers' house, on the sideboard by the door ([`town.md`](town.md#the-delvers-house)), and stands in the town's ledger ([`knowledge.md`](knowledge.md#what-the-ledger-begins-with)).
- **Known** by using it, or from the assayer in town, who looks at one for 25 coins.
- **The leader** buys them, himself or through his clerks, as a "?" too, though he gives a quarter more for one that is known ([`economy.md`](economy.md#built)).
- **Not working yet:** the Early Map. It can be found, carried and sold.

`/finds go` takes you to the nearest one, `/item NAME` puts one in your hands, `/wear NAME [0-100]` puts one into your body.

## The sandbox

Players use artifacts however they like, and brute force is a fair answer.

- **Every obstacle has more than one way past it.** Climb it, bridge it, blast it, glide over it,
  nail something in mid-air and stand on it. None needs one particular artifact.
- **An artifact's rule works on everything it touches**, with no exceptions made to protect an
  obstacle. If players find a way nobody planned, it stays in.
- **Obstacles are places, not locks.** A drop is far, rock is hard, the Boiler is hot. They hold
  back someone who carries nothing, and give way to anyone with enough means or nerve.

What keeps the descent interesting is that the world grows back over shortcuts
([`destruction_and_regrowth.md`](destruction_and_regrowth.md)), not that shortcuts are forbidden.

## Marking: proposed details

Drawn under "Found" in [`mockups/delver.html`](mockups/delver.html), on five unknown artifacts.

- **What counts as a con:** something it does to you that you would rather it didn't. A plain limit
  (a Nail holds one thing at a time, the Jar of Quiet silences you as well) is not a con and isn't marked.
- **Blue moves differently too:** its voxels sink back into the artifact, where rarity's voxels
  drift up and away. Colour alone would fail colour-blind players, and the tutorial has one more
  thing to point at.
- **A blue artifact shows no rarity** until it is known.
- **Colours** use the lore's rarities: common white, rare green, unique purple, legendary gold
  and brighter. No rarity uses blue or anything near it.
- **An augment is never put on by accident.** Because it is for life, it takes a slow, deliberate
  hold, and letting go stops it.

## Every idea has to pass this

Say what the player presses, what happens on screen, and where in the abyss they would want it. If
that takes more than two sentences, the idea isn't ready.

**Overlap is fine.** Two artifacts may do something alike, as long as each has its own way or place: Heartwood heals only in the light,
Mending Hands anywhere but slowly, Mending Thread at once but only once.

## Ideas

Names are placeholders. "Blue" means pros and cons.

### Utility artifacts: kept

| Utility artifact | How it plays |
|---|---|
| Endless Rope, Rock-sight Lantern, Depth Meter, Breath Anchor, Joint Pick | From the first mockups ([`character_design.md`](character_design.md#the-first-augments)) |
| The Nail | Nail an object and it stays exactly there, even in mid-air. Pull the nail to free it |
| Half a Door | Stand one half somewhere, haul the other down, and walk between them |
| Jar of Quiet | Open it and nothing nearby makes a sound: walk past what hunts by hearing |
| The Early Map | Draws places as they will be after the next regrowth or tide |
| Upward Bucket | Pour it and the water falls up: swim up the column |
| Bottled Noon (rare) | Hold it in the sun and it fills with daylight, in two and a half minutes. Uncork it below or at night: ten seconds of noon, 52 blocks round. Whatever has eyes sees it too |
| Dark Lantern (rare) | Lit, it gives off dark: six blocks of night round you, at noon as well, and your own lights are swallowed. Nobody makes you out from more than two blocks. You see little yourself |
| Mending Thread | Wind it round a hurt or broken part, yours or a friend's, and it sews itself in and is whole. One spool, one part ([`injuries.md`](injuries.md)) |

### Utility artifacts: proposed, not decided

Drawn under "Utility artifacts" in [`mockups/delver.html`](mockups/delver.html), with the kept ones above that had none.

| Utility artifact | How it plays |
|---|---|
| Folding Stair | Throw it down and it unfolds into twenty steps. Pull the last one to fold it up |
| Swapping Scales | Touch a pan to each of two things and they trade weights until you close it |
| Bottle of Breath | Uncork it in the wind to fill it, and again later to let all that wind out at once |
| Ledge Chalk | A line drawn on a wall becomes a ledge one hand deep. It rubs off after a while |
| Hurry Can | Water a plant and it grows ten years while you pour. It hurries regrowth too |
| Slow Candle | Everything in its light but you moves at a quarter speed. It burns down for good |
| Stubborn Cork | Push it into anything and that thing floats |
| Echo Shell | Keeps the last ten seconds it heard, and plays them where you throw it |
| Open Umbrella | Nothing falling gets past it. Held in a fall, it slows you |
| Homesick Compass | Set it down and it points to that place from then on |

### For a fight

Some artifacts are to be weapons (decided 2026-12-22). Built on 2026-12-24 (`mob/Wiles`, `play/Prey`); none is made for one creature or lies in one layer more than in another.

| Artifact | How it plays | Marked |
|---|---|---|
| **Quickthorn** (common) | Throw it, and a thicket grows where it lands: two blocks round, for half a minute. Nothing gets through quickly, and struggling hurts. You as well | Rarity |
| **Skipping Stone** (common) | Throw it, and it skips off whatever it meets to the next thing near by, seven times, harder each time. Everything hears it go | Rarity |
| **Bone of Contention** (rare) | Throw it down. Whatever has teeth and sees it wants it, fights the others for it, and has no eyes for you, for 24 seconds. Goats and moths don't care | Rarity |
| **Swallowed Thunder** (unique) | Have it out while something goes off near by: a blast, the eruption, another's thunder. It keeps that. Let it out, and it throws back all that stands before you within 15 blocks and leaves it reeling, and you a step the other way. It is heard from very far | Blue |
| **Quills** (rare, augment) | Nothing to press: what hits you is hurt by it. They make your steps half again as loud, and rattle when you run | Blue |

- **The first four are thrown or opened with the right button.** Quickthorn, stone and bone are used up; the jar is not.
- **Two things a creature leaves help as well,** and aren't artifacts: stump feathers, tied under the boots, take the sound out of your steps for ten minutes; a pale skin, rubbed over, takes away your scent for fifteen ([`ecology.md`](ecology.md#forest-depths)).
- **Others that were never made for it work:** the Jar of Quiet and the Dark Lantern hide you, Bottled Noon stops a stump, Half a Door is a way out, flares and torches turn some away.
- **In the balance simulator** they are in the finds like any other; every goal still holds ([`balance.md`](balance.md)). Over 40 hours a delver owns 18 different ones instead of 14, since there are more kinds, and earns a tenth less, since the same number of finds is spread over more that is worth keeping.

**Not built,** drawn in [`mockups/mobs.html`](mockups/mobs.html): Long Knife, Heavy Dust, Twin Pins, Patient Hammer, Far Fist and The Plumb Line, and the augments Ram Brow and Storm Vein.

### Augments: kept

What each looks like grown in is in [`character_design.md`](character_design.md#the-first-augments).
Powers can still be tuned.

| Augment | How it plays | Marked |
|---|---|---|
| Ember Heart | Nothing to press: you withstand heat, more as it grows, until you can stand in the Drain's steam and walk the Boiler's rock | Rarity |
| Floater Sacs | Nothing to press: you fall slower, and grown in you hang in an updraft | Rarity |
| Glider Membrane | Hold the key in the air to glide; the out-breath carries you further | Rarity |
| Limpet Grip | Hold the key at a wall to cling to it, polished stone included | Rarity |
| Heartwood | Hold the key to grip wood and roots, and hang under them; you heal slowly in the shaft's light | Rarity |
| Brine Gills | Nothing to press: you breathe under water, and grown in you can dive into the brine | Rarity |
| Swarm | Look at a crack too small to fit, hold the key, and you stream through it as voxels and re-form on the other side in about a second, pack and all | Rarity |
| Hollow Chest | Nothing to press: a hole through your chest, and your bag has a good many more slots. The breath whistles through it, so what hunts by sound hears you when the wind blows | Blue |
| Passenger | Nothing to press: a small hooded head on your shoulder turns to look at artifacts nearby | Rarity |
| Small Weather | Hold the key and mist gathers round you to hide in. In the heat it rains on you and cools you | Rarity |
| Mending Hands | Lay a hand on a hurt part, a friend's or your own, and hold the key: it slowly heals while you both stay still. Grown in, it mends broken ones ([`injuries.md`](injuries.md)) | Rarity |

### Augments: proposed, not decided

Drawn at three stages under "New augments" in the mockups.

| Augment | How it plays | Marked |
|---|---|---|
| Spare Hands | Nothing to press: once per fall they grab the edge you slipped off. They can also carry a light while you climb | Rarity |
| Bell Throat | Hold the key and call: the echo draws the walls around you for a few seconds. Whatever hunts by sound heard it | Blue |
| Boulder | Hold the key to turn to stone: nothing hurts you, you can't move, and you weigh what a boulder weighs | Rarity |
| Spring Shins | Hold jump and let go: five blocks after one trip, fifteen grown in, with landings to match | Rarity |
| Spinneret | Hold the key at a surface: a line runs to it from your wrist and holds you | Rarity |
| Tidal Blood | Nothing to press: light on the out-breath, heavy on the in-breath | Blue |
| Feelers | Nothing to press: they bend toward the nearest living thing, through rock and in the dark | Rarity |
| Hungry Pack | **Needs a new use:** it made food out of junk, and nobody eats any more. Idea: feed it junk and it grows more slots; unfed for a day, it starts on what you carry | Blue |
| Moult | Tap the key to step out of a husk that hunters go for. A new skin takes a few minutes | Rarity |

**Two together** do nothing but look it: Steam Gills, Gas Sails, Smouldering Bark and Root Grip ([`character_design.md`](character_design.md#synergies)). Decided 2026-12-24.

### Augments: what each is found as

What lies there before it is in anybody, and what the knowledge book draws ([`knowledge.md`](knowledge.md#artifacts-and-tools)). All are drawn in
[`mockups/delver.html`](mockups/delver.html); the looks are proposals.

| Augment | Found as |
|---|---|
| Ember Heart | A cracked heart, still glowing |
| Floater Sacs | Three see-through sacs tied in a bunch, pulling upward |
| Glider Membrane | A fan of skin on five bone spars |
| Limpet Grip | A ribbed shell with the foot still in it |
| Heartwood | A stump with light in its cracks, one twig in leaf |
| Brine Gills | Three frilled stalks with lit tips |
| Swarm | A broken hourglass whose sand never finishes falling out |
| Hollow Chest | A birdcage with nothing in it, and more room inside than there should be |
| Passenger | A rag doll in a delver's hood, with one eye that shines |
| Small Weather | A corked jar with a cloud in it |
| Mending Hands | A torn glove that is whole again whenever you look back at it |
| Spare Hands | A glove with a hand still in it, warm, that shakes yours |
| Bell Throat | A bell made of bone, with a tongue in it |
| Boulder | A pebble too heavy for its size, sunk into the boards it lies on |
| Spring Shins | A hoof that jumps when you put it down |
| Spinneret | A spool whose thread has no other end |
| Tidal Blood | A sealed glass of sea with a tide in it |
| Feelers | Two feathers that bend toward you when you look away |
| Moult | A perfect empty skin of something your size |

### Places: kept

- **The Hut.** Its door turns up in many places, always with the same room behind it. What you
  leave inside is there from every door, and nothing in it is ever overgrown. You leave by the door
  you came in by, so it is a home and a store, not a way to travel. In co-op, players in different
  layers can meet in it.
- **The Deep Puddle.** It looks one block wide. Step in and you sink into a pool as deep as a lake,
  with things lying at the bottom. The way out is the way in: a small circle of light above you. It
  uses the same trick as the Hut: a space that isn't where its entrance is.

### Given to everyone, or set down: decided

- **The delver's helmet** (food and water) and **the relic bag** (no weight, only room): every delver has both from the start
  ([`lore.md`](lore.md#what-every-delver-is-given)).
- **The blood relic, portable.** Set it down at a camp and give it a drop of blood, and you can be made again there. It is bought or
  found, takes 3 x 3 slots, takes the blood of anyone who interacts with it, and works only once it has taken root where it
  stands ([`modes_and_death.md`](modes_and_death.md#the-blood-relic)).

### Cut

Solid Shadow, Late Arm, Own Down, Afterimage, the Undoing Match and the endless staircase.

## Open

- How rare each artifact is, what it is worth, how many slots it takes and how many there are at each depth: what is built is a first guess
  (`item/Finds`, `item/Numbers`).
