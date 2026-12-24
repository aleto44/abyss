# Multiplayer roadmap

How co-op will work, what the single-player code has to get right before then, and the order to
build it in. Nothing here is built, and no networking is written before Phase 10
([`roadmap.md`](roadmap.md#phase-10--multiplayer)). What was checked in the code is as of 2026-12-21.

Settled elsewhere: optional co-op for up to 8 players in one shared world
([`concept.md`](concept.md#multiplayer)), one of them hosting ([`roadmap.md`](roadmap.md)), and what
death, being downed and sharing knowledge mean in a group ([`modes_and_death.md`](modes_and_death.md)).
The rest of this page is the proposed way to get there.

## The main rule

**The host decides everything that lasts. Each player's game draws everything that doesn't.**

If something can become a block, hurt someone, be picked up or be saved, only the host works it
out, and it tells the others the result. If two players could see it slightly differently without
it mattering, it is never sent.

| Thing | Who works it out | What is sent |
|---|---|---|
| Terrain | Every game, from the world's seed | The seed |
| Waves, wind, the breath, eruptions, floating logs | Every game, from the world's clock | The clock |
| Dug and placed blocks | The host | The request to the host, the changed block back |
| Regrowth, flowing water | The host | The blocks that changed (water's levels stay with the host, [below](#water-worked-through)) |
| Powers: which blocks break | The host | The use of the power, then the changed blocks together |
| Whole pieces of rubble | The host | How each starts, and the block it becomes (below) |
| Chips, dust, spray, sparks | Every game for itself | Nothing |
| A player's own movement | That player's game, so it feels instant | Place, speed and pose, many times a second |
| Damage, being downed, death | The host | The result |
| Dropped gear, corpses, packs, the store | The host | Each change |
| Creatures | The host | Place and state, for those near the player |

Friends play together, so a player's game is trusted about its own movement. Stopping cheaters is
not a goal.

## Rubble, worked through

Rubble shows why the rule matters. It looks like an effect, but it turns into real blocks. If every
game worked out its own, two players would end up with different worlds.

1. A player blasts the wall. The host picks which blocks break and which fly off whole.
2. For each whole piece the host sends how it starts: the material, the place, the speed and the
   spin. Every game nearby draws it from that.
3. The host moves every piece itself until it comes to rest, also far from any player.
4. Then it places the block and sends it like any other change. If nobody is near, it is there when
   someone arrives.

Steps 3 and 4 are built, in single player ([`../engine/regrowth.md`](../engine/regrowth.md#powers-worldpower)):
rubble that leaves the loaded blocks falls on through terrain made just for its path, is saved in the
air, and becomes a block where it lands. This replaced the first idea, working out the landing in
advance and keeping a note of it: with the real thing still falling, nothing can change meanwhile that
the note wouldn't know of.

- **Someone halfway down.** When a piece comes into the blocks around a player, the host sends how
  it moves at that moment, and their game draws it falling past.
- **The landing spot** is looked at when the piece gets there, so what was dug or built on the way counts.
- **The Hanging Gardens** need nothing special: a piece drifts back to where it broke off.
- **Hitting a player** is decided by the host. With lag it can feel a little unfair, as anything
  that hurts players does.

## Water, worked through

How water works is in [`../engine/water.md`](../engine/water.md). For co-op it is two separate things.

**Water that moves by formula** (Oceania's waves, tide, whirlpool and currents, the floating logs,
steam, mist, the eruption's push) needs only the seed and the clock. No wave, log or push is ever
sent. Tiny differences between machines' `Math.sin` don't matter here, unlike in terrain. What does
matter is the clock:

- **Send the simulation's time, `Air.time()`, as well as the world's age.** They are two clocks. The
  time is a `float` adding up sixtieths of a second, and over an hour it falls about 2.8 s behind the
  age. Counting ticks and working both out from the count would make them one number to send.
- **Keep correcting it.** A game that hitches skips ticks (`MAX_TICKS_PER_FRAME`), so its clock falls
  behind the host's and never catches up by itself.
- **Correct it by running slightly fast or slow, never by jumping.** The sea can rise or fall at up to
  about 2.5 blocks a second, so a jump of a quarter of a second can move a log more than the 0.6
  blocks a rider is held through (`Riding.SNAP_DOWN`), and drops them off it.
- **The hour.** The time starts over every 3,600 s, and the waves don't fit a whole number of times into
  that, so the sea jumps then, typically by half a block and by 2 at worst. It happens in single player
  too. Rounding each wave's speed so that it fits (in `OceaniaSea.height` and its GLSL) removes it.

**A friend on a log or in the swell.** Their place arrives a little late, but the log is drawn where it is
now, so their feet would sink into the wood and lift off it. Logs only bob and tip, they don't drift, so
only the height is affected:

- On a log, send x, z, "on a log" and the height above its top. Each game adds the top it works out
  for the moment it draws (`RaftGround.top`).
- Swimming in Oceania, send the height relative to the surface (`OceaniaSea.height`) in the same way.
- Each player's game works out its own riding, swimming and eruption push, as part of its own movement.
  Once the blast hurts, the host decides the damage.
- `RaftGround` remembers the logs near one body. Give each body its own, or it gathers them again every
  time it is asked about another.

**Water that flows where someone digs** (`WaterFlow`) is a simulation that turns into blocks, so only the
host runs it:

- **Other games never run it, not even as a guess.** The order it works in and which blocks are loaded
  both change what happens on the way. A dug block looks empty until the host's water arrives.
- **A level is what tells flowed water from a source.** Both are the same `WATER` block, and `WATER`
  without a level never runs dry. If the host loses the levels, every puddle becomes an endless spring.
  The other games only draw and swim in the blocks, so they don't need levels. A game that
  takes over as host does.
- **Send each step's changes together**, five steps a second. A step looks at 6,000 blocks at most, so
  even the worst flood stays under some 80 KB a step at the save's 13 bytes a block.
- **That limit is for the whole world.** One player's flood slows everyone's water, so it
  may need sharing out between players.
- **It stops where the loaded blocks end.** Water that reaches the edge is forgotten there and doesn't go on
  when the next blocks load. Water beside an unloaded source also counts as cut off, so if something wakes it,
  it drains. With blocks loaded round eight players there are many more such edges.
- **A flow still running is not saved.** The blocks and levels are, but not which of them were about to move, so
  it stays frozen after loading until something beside it changes.
- **Compare two worlds only when the water is still** (`WaterFlow.asleep`), or after every step sent has
  arrived.

## Bodies and the stand-in, worked through

How bodies, the stride and third person work is in
[`../engine/architecture.md`](../engine/architecture.md). There are three kinds of body here: your own, a
friend's, and things lying about (`AbyssGame.Thing`, today only the mushroom walkers M puts down).

**Your own body** is moved by your game, as now.

- **Never send a rounded place to a body that collides.** Collision ignores a block the body is already in,
  so the smallest overlap opens it. Tried on 2026-12-21: feet 0.2 mm into a floor one block thick fall
  through it, and a body put 2 cm into a wall one block thick, as rounding to 1/32 of a block can do,
  walks through it. A `float` is enough to do it 6,000 blocks out. Corrections, spawns, revivals and saves
  need the full `double`, or a check that the spot is free (`Body.overlapsSolid`). Rounding is fine for
  friends, who are only drawn.
- **Ground isn't ready until the host's changes to it are in.** A body waits for the blocks around it to load
  (`Body.surroundingsLoaded`), but a friend's game makes those from the seed, without what was dug or built.
  It would stand on ground that is gone, or fall through a bridge. Count blocks as loaded only once their
  edits have arrived. A fall reaches 70 blocks a second, so ask for them early.
- **Only the faller's game knows how hard they landed.** The host decides the damage, but places sent some
  times a second don't show the speed at the moment of landing. Send the landing itself, once and surely, with
  its speed. `lastImpactSpeed` is written again every tick spent standing, so read it on the tick of landing.
- **A block can land on someone.** Placing checks only your own body and the things
  (`handleBlockInteraction`), and the host's idea of where a friend is runs late. Nothing breaks: a buried body
  stands still and can walk out. It isn't pushed out, though.
- **Aim goes with the request.** Send the block and face for digging and placing, and the eyes and direction
  for a power. The host must not work them out from where it last heard you were. It checks the reach with some
  slack.

**A friend's body** is drawn, never simulated. Don't call `Player.tick` for it: without their keys it
would fall and stop between messages.

- **Draw friends slightly in the past**, about a tenth of a second, moving between the last two places
  received. On a log or in the swell the height is worked out differently ([above](#water-worked-through)).
- **What to send:** place, yaw, pitch, which way the body faces (`Player.facing`: in third person not the yaw), and whether they are on the ground, swimming, flying or on a log.
- **Don't send the stride.** Each game can work it out from the ground a friend covers, as `Player.stride`
  does. It has to come out of `Player.tick` first. How they hold themselves needs nothing sent either: `life/Motion` works it out from place, speed and `Stance.Way`.
- **Mark a teleport.** Otherwise `/tp` or a respawn glides the friend across the world with their legs
  whirling.
- **Yaw never wraps.** It keeps growing as someone turns round and round. Going from one received angle to
  the next has to take the short way, or friends spin.
- **One `Puppet` each.** The game holds one, for yourself. What a friend wears, how far it has grown and what they hold have to be sent;
  each game makes the body from that by itself, on a thread of its own, when a step of growth is passed.
- **Friends vanish at 320 blocks** (`WorldRenderer.MODEL_DISTANCE`), though the shaft is seen much further. Someone
  climbing below you needs another sign, such as their light.
- **Players shouldn't block each other.** Each game sees the other a little late, so two solid players would
  shake and shove. Passing through, as now, is the safe choice.

**Things lying about** are the host's: growth closes round them, and they are saved.

- **They need a number each**, so a message can say which one moved. Today they are only a place in a list.
- **Send how a fall starts and where it ends**, as for rubble. One at rest sends nothing.
- **They hang in the air where nothing is loaded**, waiting for the blocks below. The save keeps no speed, so one
  saved while falling starts again from rest.
- **Turning to face the player is both seen and saved.** `faceModels` turns them by the frame, towards the one
  player, and `save` writes that yaw. Whom they look at must be the host's choice, or not be saved.

**Stays on each machine, never sent:** head bob, the dip on landing, the third-person camera
(`CameraRig`), how far the wheel has the camera, the double tap of Space (the roll itself is sent), `/bob`, `/third` and `/rd`. The camera follows
the player it is given, so watching a friend while you are down is within reach.

**Console commands need an owner.** `/grow` and `/breath` move the world's clock for everyone and `/save` is the
host's. `/tp`, `/fly`, `/noclip`, `/block` and `/power` are cheats: the host allows them or not.

## Where the code stands

**Already fits**
- Terrain comes from the seed, so only differences need sending. `WorldEdits` holds exactly those: 13
  bytes a block in the save before compression, 77 for a block of small cubes. A blast's crater of
  about 900 blocks is some 12 KB.
- Regrowth, limpets, heaving and grafting all end up as ordinary edits, stamped with the world's age.
- The breath, the wind, the waves and the floating logs are formulas of position and time
  ([`../engine/air.md`](../engine/air.md)).
- The simulation runs at a fixed 60 ticks a second, apart from the frame rate.

**Has to change**

| Today | Needed | Where |
|---|---|---|
| Blocks are loaded around one player | Loaded around every player. The host needs only the blocks for the others, not the meshes | `ChunkStreamer` |
| Digging, placing and powers change the world straight from the mouse click | A click makes a request, and one place carries requests out | `AbyssGame.handleBlockInteraction`, `Powers.use` |
| Rubble, chips and dust share one simulation | Rubble apart from what is only drawn | `Debris` |
| How many people a world is for is said when it is made (`Party`), and only the start of the game knows it | The host's save says it; a guest is told on joining, since what lies where is worked out from it | `AbyssGame.expects`, `Play.party` |
| Only one boulder can be carried, held by the powers themselves | One per player | `Powers` |
| Flowing water advances with the frame rate, after the ticks | In the fixed ticks, so a host without a window runs it | `AbyssGame.render`, `WaterFlow.update` |
| Flowing water stops for good at the edge of the loaded blocks and after loading a save | Remembered, and woken when the blocks load | `WaterFlow`, `WorldSaver` |
| The clock is a `float` that adds up, apart from the age | One count of ticks that both come from | `Air` |
| Growth and placed blocks keep clear of one player | Of every player | `AbyssGame.isOccupied`, `AbyssGame.handleBlockInteraction` |
| The stride is worked out inside the player's own tick | Apart, so it works from a friend's received places too | `Player.stride` |
| Things are known by their place in a list, and turn towards the one player as they are drawn | A number each, and a yaw the simulation decides | `AbyssGame.Thing`, `AbyssGame.faceModels` |
| A body the slightest bit inside a block passes through it | Places checked before a body is put there | `Body.clipAxis`, `Body.overlapsSolid` |
| A save holds one player, in a section of their own | A record per player | `PlayMode.keep` |
| One `Town` for the one player: what they are talking about, what is laid out before them | One each; what was opened and taken belongs to the world | `play/Town` |
| Things, blows, deals and crimes go through `Play` and `Town` straight from the key | A key makes a request, and the host carries it out | `Play`, `Town` |
| Every world has the same seed, 42 | A seed per world, sent on joining | `AbyssGame.SEED` |
| The game's window, input, simulation and drawing are in one class | A simulation that runs without a window | `AbyssGame` |

**A risk to test early: does every computer make the same terrain?** The generators call `Math.sin`,
`Math.exp` and the like in about 200 places, and Java allows those to differ in the last digit between
machines. A difference that small would only rarely move a block, but a player could then fall through
ground that the host thinks is solid. The check: make the same chunks on the desktop and the laptop
server and compare fingerprints, and later on a Mac, where a difference is likelier. If they differ,
use `StrictMath`, which is the same everywhere but slower, so measure it.

## Rules until then

These cost little now and save rewriting later:

1. **Ask which side it is on.** For each new feature: does it last, or is it only seen? Keep the two in
   separate classes.
2. **Never let an effect change the world.** Only simulation code calls `World.setBlock`.
3. **Use formulas of place and world time** for things that move on their own, where that is possible.
4. **Don't write "the player" into world code.** Pass in who did it, or ask about all players.
5. **No randomness in what lasts, unless only the host will run it.** Growth takes its chances from a
   hash of the position, which is the model to follow.
6. **Keep what a body does apart from how it looks.** Stride, bob and camera may read the body, but nothing
   that lasts may read them.
7. **Save a player's things apart from the world's**, as `Belongings` are.

## The order to build it

### Before Phase 10, in single player

| Step | When | Done when |
|---|---|---|
| Rubble that goes on falling out of sight | Done 2026-12-21 | Rubble blasted off the Throat's wall is found on the Cloud Floor, also after saving and loading (`FallingRubbleTest`) |
| Compare terrain between machines | Any time, it is small | The desktop and the laptop server give the same fingerprints |
| A seed per world | With a menu for making worlds | Two worlds differ |
| One clock counted in ticks, and a sea that doesn't jump on the hour | Any time, it is small | Someone on a log rides through the hour without a bump |
| Flowing water that carries on across loaded edges and saves | Next work on water | A stream let into the Throat keeps falling as the player follows it down, also after saving and loading midway |
| World and player saved apart | With the inventory, Phase 3 | An old save still loads |
| Clicks become requests | Before the artifacts, Phase 7 | Digging, placing and powers all go through one place |

### Phase 10

1. **Split the game in two**, a host and a player's game, talking inside one program with no network.
   Single player runs this way from then on, so there is only one version of the rules. *Done when it
   plays and measures as before.*
2. **Two players, seeing each other.** Connect over the local network, share the seed and the clock,
   and send movement. *Done when two people can climb down the pit together and stand on the same
   floating log.*
3. **One shared world.** Digging, building, regrowth and water, with blocks loaded round everyone, and
   joining a world that is already changed. *Done when two games' worlds match block for block after an
   hour of digging, blasting and growth.*
4. **Powers, rubble and dropped things.**
5. **The rest of the game:** packs and what shows of them, corpses, going down and being revived, shared
   knowledge, the store, creatures.
6. **Real connections.** Playing over the internet, hiding lag, dropping out and coming back.
7. **Eight players.** *Done when eight spread over eight layers still run smoothly on the host.*

**Tests.** From step 1, a test can run a host and several players without a window, delay and drop
messages on purpose, and compare the worlds at the end. That finds most mistakes without eight people.

## What will be hard

- **The host's load.** Eight players in eight layers is up to eight times the blocks to make and keep.
  Not measured yet. The host can keep a smaller area around the others than it draws for itself.
- **Players apart in time.** Regrowth catches up when a place loads, so the host must finish that before
  sending the place to anyone.
- **Lag on anything physical:** rubble, creatures, a friend's boulder. A block you dig can vanish at once
  and come back if the host says no.
- **Joining a world with a long history.** Send edits for what is near first, and the rest as the player
  moves. Distant terrain shows edits too, so it needs a coarse version.

## Open

- **How friends connect:** Steam, a direct address, or a relay. This decides which networking library to
  use, so neither is picked.
- **Whether a world can run with no host playing**, as a server that is always on. Step 1 makes it
  possible, but the world would then age and grow over while everyone is away.
- **Pausing.** Alone, the world stops when you pause. With friends it probably can't.
- **What happens to a delver when their player leaves**, above all in danger in Hard
  ([`modes_and_death.md`](modes_and_death.md#open)).
- **What happens if the host leaves:** the world closes for everyone, or someone else takes over.
- **Friends can hurt each other** (decided 2026-12-22, [`injuries.md`](injuries.md)). Open: whether that can be turned off when a world is made.
