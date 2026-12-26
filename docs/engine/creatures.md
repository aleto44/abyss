# Creatures

How what lives in the abyss works (`mob/`), and how to add another. What each one is and does: [`ecology.md`](../game/ecology.md#the-edge-and-the-forest-depths). First what all of them share, then [what only those below the forest have](#below-the-forest).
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
| `Wiles` | Thorns, skipping stones, the bone and a wind let out of a bottle. They are the world's, whoever threw them |
| `Bits` | Fur, bark and sparks that fly: tiny cubes |

Nothing here says "the player": there is a list of `Quarry`, and everything goes by the nearest, or the one it is after ([`multiplayer.md`](../game/multiplayer.md#rules-until-then)).

## Senses

| Sense | How | A player's side of it |
|---|---|---|
| **Hearing** | `Pit.heard(mob, ears, least)` looks through `sound/Noises`, which keeps for 5 seconds what sounded, where, and how far it carries. It is there with no speakers too. What creatures sound themselves doesn't count | `PlayerSounds`: a step carries 14 blocks, softly 3. A blast is heard from 160 blocks, any other noise from 90 at the most: powder sends off a herd, and leaves a stump deaf. The Jar of Quiet leaves nothing to hear |
| **Sight** | `Mob.sees(q, far, dark)`: as far as they are lit (`life/Senses`), or from most of the distance their open light shows; never through rock | Being in the dark, covering a light, mist |
| **Light itself** | `Keeper.lit(x, y, z)`, sun, moon and lamps; `Pit` keeps the lamps that burn near for moths and snuffers | Setting one down elsewhere |
| **Being watched** | `Mob.watched(q, cone)`: before their eyes, with nothing between | Turning round |
| **Smell** | `Trail` | Water, flight, a rope that is gone, a pale skin |

`Quarry.there()` is false for somebody who is dead, flies or passes through walls as a builder, or is shut in a closed room of their own. Nothing begins with them then, and what was after them lets go.

**Dread** (`Pit.dread`) is how near something is that hunts, 0 to 1. `Soundscape.hush` takes the birds and crickets down by it.

## When they are there

- **Near:** a home is filled when somebody comes within 112 blocks (52 up or down) and left at 150. Nothing further off costs anything. By day the night's kinds are there too, asleep.
- **What is kept** in the save (section `pit`): who died and when, so that another comes 3,000 s later; what was taken from a den or a pack, and what a snuffer or packwearer carries; and of the player, soft steps and lost scent.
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

**One that lives below the forest** extends `Deep` instead of `Mob`, and is placed by `Dens` instead of `Homes`: [its own steps](#adding-one-down-there).

## Below the forest

29 kinds, from the Hanging Gardens to the Boiler. Three of them belong to the whole shaft: Knockers, Risers and Sweeps.

| | Is |
|---|---|
| `Deep` | What they share: hunger, fear, a prey, how to swim, glide and climb, what a blast does to them, the way up to the Throat and back for those that go every night |
| `Web` | Who eats whom, who eats the dead, and who has reason to fear whom. One table |
| `Dens` | Where they live. A layer is worked out once, on a thread of its own, the first time somebody comes near it, from the seed and from `world/gen/places/Grounds`: the same spots shelters are chosen from. `comes` and `high` say from how far off a kind is there. A pack that runs needs ground to run on (`Dens.room`), and whoever walks settles only where it could take a step (`Mob.canStep`) |
| `Roams` | The rounds of the Stiltwalkers and the Old One. Where they are follows from the world's age, so nobody has to keep count of them. A walker's round is the easiest way through the land, found once, and found again where a spire turns out to stand in it: rather a long way round than up a steep one, and not where most of the ground lies too high or too low for a foot |
| `Stilt` | A Stiltwalker's gait. Each foot looks for ground near its place beside the way that is level as far as its toes reach; where there is none (a gorge, a spire) it stays drawn up and the others carry. It goes up over whatever lies between, comes down flat on the slope, and doesn't slide. The body looks two strides ahead (`carries`): it sinks before a foot has to reach down and comes up after, so no leg is ever too short and nothing jerks. It leans with the ground, sways over the feet that carry, and gives a little after each step; `back()` leans with it |
| `Snare` | One with wings that has flown into a net: how it hangs, beats, gets further into it, is wound in, and is drawn in its silk. `Nets.catches` decides who is caught: wing to wing and beak to tail, over the whole way since the last tick, by the rings, the spokes, or a strand it flew straight against. What touches nothing isn't caught, so a glider can fall through a gap wider than itself |
| `Haul` | The way up the Drain for a school of climbers: haul, rest, leap, over the rim |
| `Swarms`, `Risers`, `Sweeps`, `Wheels`, `Seats` | Millions of small ones. Where they are is a formula of hour, breath and place. `Sweeps` are the flocks that ride the breath, `Wheels` those that stay about where they sleep: their way is the place the first of them was at in the last few seconds. A flock of `Wheels` is six parties, each a `Stream` of its own; what each does in a round of five minutes (`Wheels.plan`: stay, fly about, come down where) follows from the seed, and only being put up and frightened is remembered. Nothing about a flock may jump from one frame to the next: a new fright is added to those before it, birds keep their places in the flock whichever way it turns (`Stream.loose`), and with distance they get fewer and larger bit by bit. `Seats` finds what the birds of a party sit on, a few casts a frame, and the shader takes each bird from its place in the flight to its seat and back, in its own time. `render/SwarmRenderer` draws them on the graphics card; the processor only knows how thick they are somewhere (`Pit.shoal`), which is what others eat. The flocks' ways are found a breath before they leave, on a thread of their own |
| `Nets`, `Stride` | The nets across the Throat (`world/gen/throat/Weave` spins them: kept, old or still being spun): who touches a strand (the body's box against the strand's cubes, nothing further off), how fast they stick to it (`Grip.glue`: brushing one slows, leaning on it or falling into it holds), and every tug at it. How much silk is on somebody, how twisting gets it off, and when they lie in the net, is in `play/Prey`; `play/MendView` draws the silk on them and what has torn of it, `Nets.slings` what they hang by. In first person whoever lies there is drawn whole but for the head (`Stance.headless`), so they look down along themselves. For a film or a test, `Pit.likes` sets what the spinner does once it lets go. `Stride` finds a strand for each of a spinner's feet, so it stands on its net and nowhere else. On the wall a spinner that gets no nearer to its line for a moment (a dent, a ledge) lets itself down to it on a thread |
| `Bound`, `Brink` | How a heeler runs, leaps and kicks, with a back that bends; and which way the edge of the gorge is from everywhere near a pack |
| `Grove` | What grows on the Old One: turf in the world's own blocks and small-cube trees, drawn like the wrecks and logs (`Mob.carries`), with the world's own grass on it (`Mob.tufts`, `render/Planting`); its trunks are in the way (`Mob.trunk`) |
| `Parting` | Where the logs go that the Old One pushes aside: worked out once for its whole way, which goes round the islands, whole jams at a time, and from then on a formula of the clock (`Rafts.Wake`), so that drawing, standing and swimming agree |
| `Tow` | The water the Old One takes along ([`water.md`](water.md)): it carries swimmers, other sea creatures and the dead, and moves the drawn sea |
| `Track`, `Trailing`, `Hold`, `Chain`, `Legs` | The way a snake or a borer has dug, and a body that follows it, with a head that can dart out from it (`Trailing.dartX`…); the shape of a wall under a hand; threads that hang; four or six legs that find ground |
| `Backs` | What can be stood on and ridden: a height at every place on a back, handed to the player, and to whatever is dropped there, as moving ground. `Pit.grip` is the same for hands, on a climber |
| `Strewn` | What lies about because of them: what heelers have driven over the edge, and shed glass coats |
| `GardenBodies`, `ThroatBodies`, `CloudBodies`, `SplinterBodies`, `CanopyBodies`, `SeaBodies`, `BoilerBodies` | Their figures (`Anatomy`), from the drawings in the workshop |

**How one makes up its mind.** `Deep.live` runs down hunger and fear, and about three times a second asks `minds()`. The default looks for whatever it fears (`Web.fears`) as far as `wary()`, runs from the nearest, and if it is hungry and unafraid picks a `meal()`: near, hurt and small first, the dead before all.
A class overrides `minds` to add its own senses, `lives(dt)` for its states, and leaves the rest. `notices(m)` is where a kind says how it knows of another: by sight with a clear line, by ear, or not at all.

**Blasts and eruptions.** `Deep.boom` is called once for everything louder than 230 blocks that goes off within about 75. By default it runs. `Prey.wind` adds the push of an eruption to the wind, so whatever swims or flies through the column is thrown, as a player is. The others have `Mob.boom`, which does nothing by default: `Pit.booms` tells each of them once per blast, and each jumps after a short time of its own (`feels`). Goats and oxen run from the noise itself instead. `Pit.blast` also dazes those close by that live and weigh less than 8, and marks what it killed as `torn`, which `Deep.meal` finds from twice as far.

**The breath.** `Breath.gale` says where in the Throat it blows too hard to fly in, or soon will. `Deep.braces` asks it for kites and for the visitors of the night; the flocks of `Wheels` that live there have two rounds to a breath, one on the wall for each way it blows (`Wheels.braced`), and in the dark they do that where they sleep (`Wheels.up`); the two flocks of `Sweeps` whose way goes through it leave 72 s after the eruption (`Sweeps.LATE`). A party that is put up while it blows (`Swarms.scatters`) is missing from its flock until some time after that round (`Wheels.loses`, `lost`), and each of its birds is a body of its own in `Blown`: up to 6,500 of them, about 1 ms a tick and as much to draw. Of a party that sits there, whoever has no seat yet isn't drawn. Who is put up is drawn as large, as far off and the same way round as who sits, and whoever wasn't quite down yet is off from where it was in the air: otherwise all of them jump at that moment. Whoever of the `Deep` flies in more than they can hold out against (`Deep.holdsOut`) is `tossed`: it goes along with 0.85 of the wind, turns over and over, is hurt by what it hits (`dashes`), and can't get hold of its perch. `Deep` gives everything the wind of the Throat too: they spill most of it, as animals that live there would, and lean on the rest. A net and all that is on it, spinner and bundles, bellies with it (`Wind.belly`).

**Those of the forest notice them too.** `Pit.spooks`, twice a second, tells goats, snuffers and packs of a `Deep` that eats them and that they can see: `Mob.startled`.

**Time.** What belongs to the shaft (birds, limpets, lilies) goes by `Pit.breathed()`: the world's age, set right by how far the shaft's own clock is ahead of it, since `/breath` moves only that one.

**What they do to the world** goes through `Keeper.dig`: a knocker's tunnel, a borer's, the strands a spinner bites through, what a Stiltwalker steps on. It stays like a hole somebody dug and grows over like one.

### Adding one down there

1. A figure in the layer's `…Bodies`, as an `Anatomy`: `draft.joint(on, part, hide, x, y, z)`, then shapes on it. The part and the material are said right there, so `Hurtable` is answered with the figure.
2. A class that extends `Deep`: `place()` (find a spot near the home that suits it; false if there is none), `minds`, `lives`, `pose`, `attacks`, and `boom` if it does anything but run.
3. A kind in `Home.Kind`, a `case` in `Deep.of` and `Deep.shape`, and where it lives in `Dens`.
4. Its row in `Web`. **Then go through everybody else in the layer:** who eats it, who should fear it, who hears it (`pit.cry` for what it does that is loud).
   A big one says how far it steps up and down (`steps`, `drops`), how slowly it turns (`turns`), and how long and high its feet go (`Gait.longest`, `climbs`): the kettleback.
5. Its name in `Called`, for `/creature` and `/spar`.
6. `DeepHomesTest` finds it by itself; a line in `DeepLifeTest` for what it tells and whom it hunts; a shot in `core/DeepScenes` and a film in `core/DeepClips`.

## Checking

- `--tests '*WeaponInteractionTest'`: every one of them against every weapon.
- `--tests '*.mob.*' --tests '*PreyTest'`: what each does when it is heard, seen, lit, hit, watched, or left alone. `RambleTest` (slow) sends a walker along real ledges on three seeds and counts what is odd: feet in the air, a body in rock, one that is stuck, too many at once, a walker who dies.
- `captureViews -Ponly=wild-` and the clips `wild-…` ([`checking.md`](checking.md)).
- `--tests '*DeepLifeTest'` (~25 s): `nothingThatIsDoneToThemBreaksThem` puts any five kinds together and does the worst to them at any moment (the person gone, a blow, a blast, the ground dug away, the wind); a new kind is in it by itself. Also who hunts whom, who runs, what each does about a blast, and that every tell is true: limpets, birds, worms, lilies, the kettle, the logback, the islehoppers, the snake's hiss. That what hurts somebody touches them. That a spinner comes for whoever is in its real net. `DeepHomesTest` (slow, ~15 s a layer and seed): looks in on homes of every kind in the real world, on two seeds, and counts what is
  odd: nobody home, a body in the rock or on air, one that is stuck, one wedged in where it can't take a step, a pack with nowhere to run.
- `*NetsTest`: every foot of a spinner on silk, who sticks and who only passes by, getting loose by twisting, being wound in, what the spinner does while they hang there and when it comes back to mend, old nets with holes. `*WheelsTest`: flocks split, sit, never jump, are put up, are together at dusk, keep clear of rock and water. `*SnareTest`: gliders and kites that live right over or under a net fly round it for minutes on end, one that comes down into it, at any of eight places, is wound in and bitten, one that is cut loose flies off. `*StiltTest`: along long stretches of all four rounds no foot slides, no leg is too short, hardly ever are more than three feet up at once, the body never jerks, and its back is where it is drawn. `*KiteTest`: up all day on still wings, on the wall at night, over whoever is caught. `*HeelersTest`: they warn before they bite, end somewhere they can hurt nobody, and stop when enough of them are hurt; the trundler goes over the edge. `*PartingTest`: no log in the Old One, none jerked aside. `*RidesTest`: what is dropped on a back or a log stays where it lies on it, also when saved.
- `/creature NAME` takes you to where the nearest of a kind lives, `/creature` says who lives near by, `/spar NAME` brings one that can stand where you are.
- `--flythrough=wild`: a crowd on a ledge, more than twice what came together in simulated walks ([`performance.md`](performance.md#creatures-below-2026-12-24)). `--flythrough=deep`: where most of those below the forest live close together, each place beside the same one with nobody ([`performance.md`](performance.md#creatures-all-the-way-down-2026-12-25)).
