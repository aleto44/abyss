# Creatures

How what lives on the Edge and in the Forest Depths works (`mob/`), and how to add another. What each one is and does: [`ecology.md`](../game/ecology.md#the-edge-and-the-forest-depths).
The harmless animals of the surface are another thing: `life/Wild`, `life/Beasts`.

## The parts

| | Is |
|---|---|
| `Pit` | All of them. Fills the homes near anybody, moves everyone in ticks, draws them in between, and is asked everything: what was heard, what is clear, who is where. One for a world |
| `Homes`, `Home` | Who lives where, out of the seed: each ledge is cut into stretches of 84 blocks, and dice say what a stretch has by day, by night and besides. Glims have the caves |
| `Mob`, `Beast` | One creature: where it stands, how it steps over real blocks, falls, is hit, dies and lies there. `Beast` adds four feet that stay where they are put, a neck, and a look about |
| `Goat`, `Ox`, `Cat`, `Stump`, `Follower`, `Snuffer`, `Packwearer`, `Tern`, `Moth`, `Glim` | What each does, as a handful of named states (`Does`) and what leads from one to the next |
| `Bodies`, `Rig`, `Gait` | Their figures, made of cubes 1/48 block wide like people's; joints that are turned rather than solved; and where feet go in a walk, a bound and a creep |
| `Quarry` | A player as they know one. `play/Prey` is the one there is |
| `Keeper` | What they ask and do of the world beside its blocks: how lit a spot is, whether it is somebody's, what lies about, dropping something, words. `Prey` again |
| `Trail` | Where somebody walked in the last 15 minutes, a step every 1.25 blocks, and how: on foot, on a rope, through water, in the air |
| `Wiles` | Thorns, skipping stones, the bone and the thunder. They are the world's, whoever threw them |
| `Bits` | Fur, bark and sparks that fly: tiny cubes |

Nothing here says "the player": there is a list of `Quarry`, and everything goes by the nearest, or the one it is after ([`multiplayer.md`](../game/multiplayer.md#rules-until-then)).

## Senses

| Sense | How | A player's side of it |
|---|---|---|
| **Hearing** | `Pit.heard(mob, ears, least)` looks through `sound/Noises`, which keeps for 5 seconds what sounded, where, and how far it carries. It is there with no speakers too. What creatures sound themselves doesn't count | `PlayerSounds`: a step carries 14 blocks, softly 3. A blast is heard from 160 blocks, any other noise from 90 at the most: powder sends off a herd, and brings what comes to noise. The Jar of Quiet leaves nothing to hear |
| **Sight** | `Mob.sees(q, far, dark)`: as far as they are lit (`life/Senses`), or from most of the distance their open light shows; never through rock | Being in the dark, covering a light, mist |
| **Light itself** | `Keeper.lit(x, y, z)`, sun, moon and lamps; `Pit` keeps the lamps that burn near for moths and snuffers | Setting one down elsewhere |
| **Being watched** | `Mob.watched(q, cone)`: before their eyes, with nothing between | Turning round |
| **Smell** | `Trail` | Water, flight, a rope that is gone, a pale skin |

`Quarry.there()` is false for somebody who is dead, flies or passes through walls as a builder, or is shut in a closed room of their own. Nothing begins with them then, and what was after them lets go.

**Dread** (`Pit.dread`) is how near something is that hunts, 0 to 1. `Soundscape.hush` takes the birds and crickets down by it.

## When they are there

- **Near:** a home is filled when somebody comes within 112 blocks (52 up or down) and left at 150. Nothing further off costs anything. By day the night's kinds are there too, asleep.
- **What is kept** in the save (section `pit`): who died and when, so that another comes 3,000 s later; what was taken from a den or a pack, and what a snuffer or packwearer carries; and of the player, the thunder in the jar, soft steps and lost scent.
  What was hurt and went out of sight comes back hurt. Not kept: where each stood, what it was after, thickets.
- **Where they don't go:** above y −14, within 13 blocks of a station's foot, into a kept shelter or a closed room. None lives within 30 of a station or 11 of anything built.
- **On the Edge** (above y −800, `Pit.GENTLE`) no blow of theirs kills, and nobody is thrown off a ledge.

## Moving

- `Mob.steer` picks a way: straight on, or the least turn aside that has ground to stand on, at most so many blocks up and down (`steps`, `drops`). `life/Footing.ground` says where ground is, quarter cubes included. If it gets nowhere for a while it turns round or goes home.
- **Its height eases** to the ground's, so a step up is walked and not jumped.
- **It never stands in a person** (`Mob.apart`), nor two in each other.
- **Falling**: thrown or dropped, a body falls, lands on the first ground, and is hurt by more than it can take (`lands`: 4 blocks, a cat 17). One that falls out of the layer is gone.

## Adding one

1. A figure in `Bodies`: a `Sculpt` with joints, the largest part first. Turn it in a picture before going on. A silhouette that reads at 20 blocks matters more than anything on it.
2. A class with `live(dt)`, `pose(…)`, `leaves` and the rest of `Mob`'s abstract methods. Give every state a sound or a posture that says so before it can hurt.
3. A kind in `Home.Kind`, a row in `Homes.rolls` and `needs`, a `case` in `Pit`, its class in `Pit.shapes`.
4. An entry in `item/Creature` with one line for the book, and `q.meets(…, true)` where that line can be seen happening.
5. Sounds in `sound/Sound`, between `GOAT_BLEAT` and `THUD`, so that creatures don't hunt each other's calls.
6. What it is made of, what comes off, how it flinches and what it attacks with: `mob/Hurtable`, step by step in [`adding.md`](adding.md#adding-a-creature). It doesn't compile without it.
7. A few tests in `MobsTest`, on a made-up floor (`Arena`), and a view and a clip in `core/WildScenes` and `WildClips`.

**Harsher ones, deeper down,** need no other machinery: longer reach and shorter warnings are numbers in the class; following between ledges, climbing, hunting by ear, light, sight and trail, and several that go after one are there. What `Homes` lacks is a way to place homes below the forest, where there are no ledges:
it asks `IslandShape` for those, and each layer will have to say where its own are.

## Checking

- `--tests '*WeaponInteractionTest'`: every one of them against every weapon.
- `--tests '*.mob.*' --tests '*PreyTest'`: what each does when it is heard, seen, lit, hit, watched, or left alone. `RambleTest` (slow) sends a walker along real ledges on three seeds and counts what is odd: feet in the air, a body in rock, one that is stuck, too many at once, a walker who dies.
- `captureViews -Ponly=wild-` and the clips `wild-…` ([`checking.md`](checking.md)).
- `--flythrough=wild`: a crowd on a ledge, more than twice what came together in simulated walks ([`performance.md`](performance.md#creatures-below-2026-12-24)).
