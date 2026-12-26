# The town and the port

What stands on the surface, where, and why. The town and the port are built in the world, on any seed, with
people at their work, animals, and ships that call. A path and a ropeway join them, and stations on the pit's lip let down
cars to the ledges. You can talk to anyone, trade, steal and break things, and the town answers ([below](#talking-and-trading)). Deeper in the abyss nothing is built.
The designs are proposals from the 2026-12-21 workshop. Who lives there and what the leader is: [`lore.md`](lore.md#the-village). Pictures, on the
real terrain: [`mockups/delver.html`](mockups/delver.html), "Town and port", "Buildings" and "People".

**The rule:** every building is there for a reason a player could guess.

**Worked by hand:** there are no vehicles and no engines. People walk, carry, and pull carts, and turn the ropeway themselves.

## Where things are (seed 42)

Coordinates are x, z in blocks, from the generator's terrain, picked by hand. They hold for this seed only:
they are an example of what the rules below should produce.

| Place | Where | Why there |
|---|---|---|
| Port | (−1345, 2290) | The one inlet that is sheltered, 10–27 deep, and has flat ground behind it |
| Pass | (−788, 1908), 375 high | The lowest notch in the crater wall (440–780) between port and town |
| Ropeway | Port, pass, town yard: ~1,630 blocks | Cargo goes straight over. The path is longer and climbs |
| Ropeway yard | (−764, 908), top of town | Crates arrive at the top and only ever go downhill |
| High Street | From the yard to the square | Joins what comes off the ships to what comes out of the pit |
| Town hall and Weighing Square | (−749, 762) and (−749, 735) | Where the two meet, so no find gets past the leader |
| Pit gate | (−734, 703) | Head of the staircase down. Everyone who goes under it is written down |
| Hoist | (−748, 675) | On the stream that falls into the pit, with a wheel as tall as two people beside it. Its keeper winds the hook up and down by hand |
| Lip Row | East along the lip | Inns and outfitters: the last and first doors a delver passes |
| Old quarter | (−650, 780), east | The farmers who came first took the driest ground, facing away from the pit |
| Newcomers | (−870, 770), west | Last to come, worst ground: tents, then frames, then houses |
| Smithy and saw | (−789, 722) | On the stream, for power |
| Wall of Names | (−800, 645) | Across the falls, where it is quiet |
| Fields | Top of the slope | The flattest soil, above the smoke |

## On any seed

The generator works all of this out (`IslandSites` for steps 1 to 5, `TownPlan` for the rest,
[`world_generation.md`](../engine/world_generation.md)), and builds it (`Town`). No coordinates are stored: it looks for the kind of place each thing needs. The same seed always gives the same town.

1. **Pit gate.** The four staircases down exist on every seed. Each head is a candidate.
2. **Town ground.** Behind the head, a plot about 300 x 230 that is mostly gentler than about 1 in 3.
3. **Hoist and smithy.** On the nearest stream that falls into the pit, for the water. It comes out of a lake
   in a vale beside the town.
4. **Port.** Shore with deep water a ship can reach from the open sea, land round most of it, and flat low
   ground behind. Take the staircase and port with the easiest road between them, and the shortest ropeway.
5. **Path and ropeway.** The path is the easiest way on foot between the two, narrow and mostly bare earth, gentle
   enough to pull a cart along: it climbs in hairpins, crosses streams and gaps on timber bridges, and goes through the
   thin crests of the crater wall in short propped tunnels. The ropeway goes straighter, over a low point in the wall,
   and ends near the top of town.
6. **Square and town hall.** Just above the gate, where the ground takes both, the hall on the uphill side.
7. **Streets.** Each is the easiest way over the ground. High Street runs from the yard to the square, Gate
   Street on to the gate, Lip Row along the lip on the side away from the hoist, Hoist Lane to the falls, and
   the Wall of Names stands across the water. Lanes leave High Street along the contours, with steps between
   them. They cross streams on bridges.
8. **Buildings.** The pickiest choose first. An inn and the outfitters want the lip near the gate; the assayer
   and the map house the square; the smithy and wash-house the stream; the granary and the timber yard the ropeway's
   yard; the first farms dry ground far from the pit; fields the gentle top of the slope. The market stands near the middle of
   town, with a well there, one at the top and one in the port; the mill by the granary; the hunters' lodge on Wood Path;
   the house being built near the timber yard. The quarry is where the slope is steep, and homes keep 26 blocks from it. Trees are felled at the edge of
   the nearest wood, away from streets and water, and Wood Path joins that to the timber yard. Homes keep 30 blocks from its middle,
   or the wood would be felled for them.
9. **Homes** fill both sides of what is left, about 150 buildings in all. Stone stands round the farms, plaster
   near the hall and the yard, planks beyond, and tents at the edge on the hoist's side.
   The delvers' house chooses before all of these, right after the square and the hall: on Lip Row, as near the gate and the pit as there is room. Every seed has one.
10. **The port** is laid the same way: a jetty to deep water, Quay Street along the shore, the ropeway station
    and four warehouses nearest the quay, then the harbour office, tavern and chandler, with boats and fish
    off to the side and a lighthouse out along the shore.

11. **Stations on the lip**, up to three within 520 blocks of the gate, each over a ledge of the Edge that a rope
    can reach with nothing in the way, and each with a path from the nearest street. They are there to open up the abyss, so
    they are chosen together to land far from each other: at least 260 blocks apart below, 600 if they can. At the top
    they may stand 40 apart.

So the logic stays and the map changes. Buildings keep to the world's axes whatever way the street runs, each
with its floor level with the street at its door, and the ground cut back above. Below, what holds it up goes
with how far the slope falls away under it:

| Fall under the floor | What it stands on |
|---|---|
| Up to 2 blocks | A low stone footing |
| 3 to 5 blocks | Legs, with the slope running on underneath: braced timber posts, each on a stone, under plaster, plank and canvas; arches under field stone, the wash house's trough and the bakery's oven |
| More | No home is built there. The few working buildings a place can't do without look for gentler ground first, and stand on longer legs if there is none |

Homes of field stone are planned only where a footing will do; on steeper plots by the farms a plank house
stands instead. The town hall, the lighthouse, the Wall of Names and open squares are solid, and keep to gentle ground. Streets are ramps in quarter-block steps, dug in and
banked up so that nobody has to jump. On well over 100 seeds every building could be walked to from the square or the
warehouses.

**Tested on 200 seeds** (seed 42 and 199 random ones, 2026-12-21, `./gradlew sites`):

| | Lowest | Typical | Highest |
|---|---|---|---|
| Share of the town plot fit to build on | 0.79 | 0.92 | 0.99 |
| Pit gate to the stream's fall (12 seeds, 2026-12-22, since streams come from lakes) | 212 | 229 | 317 |
| Share of directions the harbour is sheltered from | 0.60 | 0.82 | 1.00 |
| Road, blocks | 4,224 | 5,064 | 6,136 |
| Steepest 80 blocks of road | 0.21 | 0.28 | 0.40 |
| Ropeway, blocks | 1,396 | 2,108 | 2,701 |
| Ropeway towers | 8 | 12 | 15 |
| Buildings in the town | 87 | 148 | 227 |
| Steepest 24 blocks of a town street (not steps) | 0.21 | 0.32 | 0.47 |
| Buildings in the port | 15 | 58 | 107 |
| Steepest 24 blocks of a port street | 0.12 | 0.40 | 0.96 |

- On every seed the streets all join up, every door is on a street, and nothing overlaps or stands in water.
- Where the coast is steep the port is only a hamlet: on 4 of the 200 it has 4 to 6 homes. About one town in
  forty has no tents, and one port had no room for a lighthouse.
- On seed 42 it picks the same staircase and inlet as the hand-picked layout above, but not the same spots, so
  the coordinates in the table above are still the hand-picked ones.
- The road and ropeway rows are of the rough plan. What is built, on 52 seeds (2026-12-22):

| | Lowest | Typical | Highest |
|---|---|---|---|
| Path, blocks | 2,184 | 4,019 | 6,249 |
| Its steepest 20 blocks | 0.28 | 0.30 | 0.46 |
| Of it on bridges | 17 | 79 | 253 |
| Of it in tunnels | 41 | 116 | 171 |
| Ropeway towers | 7 | 10 | 15 |

  On 104 seeds the path could be walked from end to end without a jump, and the ropeway's rope, crates and towers were clear of the
  ground, streets and buildings.

## What is built

Every kind of building has its own design (`Buildings`), in quarter-block cubes, with an inside: hearths,
beds, tables, shelves, stairs to the upper floors. Homes and shops come in four variants, mirrored or not.
Every floor can be walked to, up to the map house's tower, with room over one's head (`BuildingsTest`), and the smallest home has
space to move round the table.
Workshops, inns and halls have their doors open by day, and homes keep theirs shut. People open them and let them fall to behind them, and E does the same for a player. Not as in the pictures yet: the smithy's water wheel, and cranes on the quay.

**The town hall** has the leader on his throne (`life/Leader`). Behind the curtain is the rest of him, shut off from the hall. The one way in, up the steps beside the curtain, is an iron-bound door without a window (`TownMap.Door.locked`), and it is locked. Only his veiled servants have the key (`Kind.KEY`, in their pockets), and one of them goes in and out to look after him. Anybody else needs a servant's key, or digs or blasts a way in; from within it opens without one. He fills the back rooms, one can walk along him, and the eyes in him open and follow whoever does. His roots come out through the hall's walls beside the windows.

### The delvers' house

Every town has one, Alex's wish of 2026-12-23. It stands at the edge of the town by the pit: 28 × 26 blocks, stone below and timber and plaster above, a slate roof, and a lantern over the door that can be seen from the lip.

- **Everybody begins here,** on the bench at the long table, being given a helmet by whoever fits them ([`first_minutes.md`](first_minutes.md)). Home and `/spawn` lead back to the house, beside a bunk.
- **The one who fits the helmets** is at the long table, has a face and a work apron, and remembers for good how you treated them.
- **The master ledger** lies open on a stand under a lamp, in the middle of the hall ([`knowledge.md`](knowledge.md#built)).
- **What a beginner should know hangs on the walls:** four boards of notes, and a small fifth, that delvers pinned up for each other, each in somebody's own hand, with a drawing and a few words. They say how rope and pegs work, how far one can fall, what a closed room does,
  what the hall pays and what waking costs. The keys are pencilled in at the bottom. Nobody has to read them, and one is about a lost boot.
  The note about the relic hangs next to the arch and its arrow points at it, whichever way round the house is built.
- **On a sideboard to the left of the door** lie five chips of bone, all alike but for the light about them: white, green, purple, gold, and one that is blue and sinks back in. It is the very light an artifact has below
  ([`artifacts.md`](artifacts.md)). A note over each says in a few words what it means, and by the blue one stands a hand carved of wood with two fingers burnt off. None of it says what any artifact does. The ledger's keeper mentions it to whoever asks about the work (2026-12-24).
- **It is lived in.** A fire with benches and clothes drying over it, a long table, bunks, packs and rope on the floor, picks and helmets on the wall. About seven delvers sit, read the boards or look into the fire, and an old one keeps the ledger.
- **The blood relic has a room of its own,** behind an arch at the back: a round chamber of dark stone under a dome that is open to the sky, three steps up to it, ribs along the walls like its own, candles all round, and names cut into the stone.
  Boots nobody came back for stand beside the arch. Delvers stop before it and don't go in: waking there means having died. In a Hard world the oldest helmet lies on the stone instead ([`modes_and_death.md`](modes_and_death.md#built)).

**The ropeway** is one endless rope round a flat wheel in each station, over timber towers 12 to 60 blocks tall. People
walk the bars under the wheel round to turn it. Crates hang on it about every 46 blocks, spaced so that when one hangs in the
town's station another hangs in the port's. Then those at the bars stop, for at least 14 seconds: in the town goods and sacks
are lifted out and boards put in, in the port the other way round. A round of moving and standing takes 35 to 45 seconds. What waits
is stacked along the walls, clear of the crates.

**Timber.** Lumberjacks fell trees at the edge of the nearest wood, among stumps, and pile up the logs. A carter takes them to the
timber yard, where they lie in a pile until two sawyers cut them over a pit, one on the log and one below. The boards dry in stacks, and are carried to
the ropeway, for the shipyard, and into town; what is left over heats the bakery's oven. A timber master keeps the count.

### Where things come from and go

Whatever is used here is brought by somebody, and somebody made it. Between one pair of hands and the next it lies in a pile that
can be seen to grow and shrink. Every step is a person doing it, on every seed that has the buildings (all 40 tried had them).

| What | Its way, from hand to hand |
|---|---|
| **Bread** | Sowers and hoers in some fields, reapers with sickles in the ripe ones → sheaves in the field → carried to the mill → two threshers with flails → sacks in the granary → millstones, which two people push round, and a miller who feeds them → flour to the bakery → bread to the stall on the square |
| **Greens** | Picked in the fields into baskets → carried to their stall |
| **Meat, skins** | Hunters go out from the lodge into the wood with bows, and come back with game → the butcher's block, where one lies until it is cut up → the meat stall. The tanner scrapes the skins, and the outfitter sews them |
| **Fish** | Rods on the jetty, some sitting on its edge with their feet over the water, and nets hauled in over a bar on its edge → hung on the racks and dried → the tavern, and over the pass to the stall in town |
| **Meals** | A kitchen boy buys at the stalls for the inn's larder; the cook empties it into the pot. The innkeeper gets wine from the market |
| **Water** | A keeper at each well stands on a board, lets the pail down and winds it up on a crank, takes it off and tips it into the trough → people fill two pails there and carry them on a yoke, to inns, the bakery and homes |
| **Houses** | Stone broken out of the quarry's face and cut, boards from the timber yard → the house being built → a mason on the walls, carpenters at a trestle and up on the frame, a master builder with the plans |
| **Artifacts, out** | Up from the ledges by the stations → weighed and sold in the hall → packed in iron-bound cases → down the path on three backs, a guard before and one behind → the strong store at the port, guarded → onto the next ship |
| **Goods, in** | Off the ship onto the jetty → dockers → the first store → the ropeway → the yard → porters → the market, where two people open the crates and lay the counters |

**What has to come by ship** is what the island can't make: iron, cloth, salt, rope, glass and wine. It has no ore, no flax or sheep
enough, no sand fit for glass, and nobody with time to boil salt while there are finds to dig. Ships sail back with artifacts, which is what pays for it.

**The market** is an open hall with six counters, a merchant behind each. The smith's boy fetches iron, the outfitter cloth, delvers rope for the way
down, and people from the houses the rest. What is sold is the leader's, like everything off the ships
([`lore.md`](lore.md#the-village)), so a clerk from the hall writes it down and takes the book back. What the island grows itself is sold at
the four stalls on the square.

**The woods** are real ones, dense inside with glades and old trees, broadleaf below and firs higher up. Trees are cut down under
the ropeway, along the path and round buildings.

**The stations on the lip** are the quicker way down the first stretch. Two cars hang on one rope, so the one going down helps
the other up, and a crew walks a capstan round for the rest. A car waits at the platform while it is loaded, at least 18
seconds, and the ride takes about half a minute to a minute and a half. Anyone can step on. Each has a keeper with a book, a crew at the
bars, and a hand at each end who empties and fills the car: goods go down, and below, finds are sorted, packed into crates and sent
up. Tents and a fire stand behind the lower one. On 48 seeds each had one to three of them, mostly three, and nothing in the cars' way.
They end on ledges of the Edge, between about 40 and 310 blocks down; past that a delver is on their own.

**Delvers of the first ranks** work from the lower stations: up to three from each, 30 to 130 blocks out on the ledges and seldom near
each other. They look about, dig where something shows, weigh it in their hand, and bring it to the station's bench, where it is
sorted, booked and sent up.

**A trading ship** calls every 20 minutes and lies at the jetty for five. She takes in her sails as she comes, a plank goes over, and
two sailors carry crates down it, which dockers take away. Where the bay is a dead end she backs out before turning; where there is
no room at the jetty she anchors off it. One or two small boats fish further out.

## Three ages in one street

Field stone and thatch from the farmers; plaster, timber and tile from the first rich years; raw plank and
canvas from last month. Knowing the ages lets a player read how old a street is.

## The town hall

- **The front is a set:** marble and gold leaf, one block thick, an eye over the door.
- **Behind it is every room he outgrew:** stone, then plaster and plank held by iron bands, then a frame with
  canvas for a roof, each built faster and cheaper than the last. Pale roots come out round the foundations.
- **Inside:** red carpet, the store counter, heaps of artifacts, the throne. What sits on it is about a man
  and a half. The curtain behind him hides the wall he goes through; the rest fills the next two rooms.

## The port

The quay is too shallow for a loaded trader, so a jetty runs out to where the bottom drops away. Cranes swing
crates to four warehouses, which hold them until there is room on the ropeway. The shipyard has the calm corner; the
fishermen, who were there first, keep the beach. The harbour light stands on the spit.

## People

Everyone in town shows a face, so they are never mistaken for a delver, and each holds one thing that says
what they do: the assayer, the leader's veiled servants, the hoist keeper, the map keeper, the ledger
keeper in the delvers' house, the outfitter, the cook at the Last Lamp, the goatherd, a fisher, an old delver with a
grown-in arm of bark under a hide mantle, a ship's master, a child in a delver's hood, and the dock worker. Delvers all wear the helmet they are given, so nobody sees theirs, and it feeds them: they sit in the inn, but eat and drink nothing.

**How they live now.** About 290 people on seed 42, each with a round of their own that takes minutes: the smith heats, hammers and
cools, washers scrub and hang out cloth, everybody in the [table above](#where-things-come-from-and-go) does their part of it, carters pull handcarts over the pass (two together, for the path has no room to pass one), people sit at the Wall of Names, servants carry for the hall, children run about, and others stroll, sit down to eat, and stop to talk. They walk the streets, go through
doors and over bridges, and wait if you stand in their way. Whoever sits, sits on something, with their knees bent over its edge.

### Day and night

Built on 2026-12-24. A day is 40 minutes ([`light.md`](../engine/light.md#the-clock-day)): an hour of it 100 seconds.

- **Most work from 6 to 18.** Then they go home, sit down to supper, go to the tavern or stand about under a lamp with others, and lie down about 22. Everybody walks to their bed, gets into it, and sleeps under a blanket.
  There are fewer beds than people: two may have one after the other, and who finds none sleeps on straw along a wall, or in a blanket near their work. Those from the lower stations ride up and down in the cars.
- **Who works at night:** the crews at the capstans and landings of all lifts, and of the ropeway, so **both run at any hour**; half of the watch and the guards at the hall, the strong room and the port;
  the light keeper; the dockers of the evening ship; a scribe in the hall; somebody at the ledger in the delvers' house. They sleep by day.
- **Hours of others:** bakers from half past two in the morning, the cooks from 9:30 to 21:30, innkeepers from 13 to 1 and their guests with them. Children go to bed at 18.
- **What a player needs at any hour:** a scribe buys and sells in the hall all night, and the leader is always there. The smuggler is about from 16 to 8, by night more than by day; their contact at the ropeway from 6 to 22.
  The market and the shops are shut when whoever keeps them is asleep. A sleeper can be woken: they mumble something, and sleep on.
- **Lamplighters.** From about 19 they go from post to post with a flame on a pole; each lantern is lit when somebody has been there. At first light they go round once more and put them out.
- **Where light is, somebody is.** Lanterns on posts stand along the streets of both places, the road over the pass and the paths to the lifts. Lamps over doors, windows, candles and hearths burn while somebody is up
  in that house, and go out one by one. Forge and ovens burn while they are worked at. Over a lift's platform a lamp hangs all night. The harbour light burns from dusk to dawn, and the delvers' house is never dark.
  All of it is flames: candles, oil and wood.
- **Lanterns in hand.** Whoever is out of doors in the dark, and whoever works below, has one lit at the belt.
- **Shelves are filled at sunrise.**

**Animals.** Gulls circle over the port, stand on the jetty and hang round the fish racks and the lighthouse. Hens and a dog are at the farms, cats in the
streets, and swallows round the big roofs. A herd of goats is above the fields, with a few by each lower station.
Out on the slopes there are goats, sheep and hares, on the beaches crabs and gulls, and off the gate bonedroppers turn over the pit.
Those on the ground graze, look up, and run if you come too near. At night most sleep, and others come out ([`ecology.md`](ecology.md#night-and-light)).

## Talking and trading

- **Anybody can be talked to** (E). They say what they do, what they know of the way down and what is new: who died, what has run out, who is wanted. A delver
  knows more the further they have been.
- **Who trades:** the market's merchants, the stalls, the outfitter, smith, inns, baker, butcher, miller, hunter, quarry, timber yard, the harbour
  clerk at the port, and a ship's captain while the ship is in. Their goods come out of the piles the carriers fill, so what hasn't been brought, or was stolen,
  can't be bought. What you sell them is gone: it doesn't come back into their goods. Each has a few things of their own besides, new every day.
- **The leader and his clerks,** the store, savings, the smuggler and their contact: [`economy.md`](economy.md#built). The assayer says what a "?" is.
- **Money and prices (a proposal, nothing is decided).** Coins. A loaf is 1, a day's work about 20, a new delver has 30. Traders give half of what a thing costs. All of it is in `item/Numbers`; what artifacts bring comes from [`balance.md`](balance.md).

## Crossing the town

You can take what isn't yours, threaten, hit and kill, and break the buildings. What comes of it depends on who saw it and how strong
you are.

- **Whoever sees it tells.** With nobody in sight or hearing, nothing comes of it. One who got away tells later. The goods are
  marked: nobody in town buys what was stolen here, only the captain, for a quarter, and the smuggler, for 40%.
- **Guards.** About 20: watchmen on their rounds in the streets and at the port (not on the road over the pass), one at the market, and four of the hall's own by the seat, who are much better.
- **A little:** a fine. The nearest guard comes and asks for it, or for the thing back. They have to hear of it: further off than a shout carries, that takes as long as somebody takes to run there. **More:** you are wanted, and they take you in: what isn't yours goes back, what you owe is taken out of your
  purse and then your bag, and you are put out of town. **Killing, or hitting a guard:** you are hunted. They don't talk any more, and the stronger you are the more and the better ones come.
  All but the watchmen shoot at whoever keeps out of reach.
- **In the dark** they see you as far as you are lit, or as your own light shows. A crime nobody could make out has no witness, unless they heard it. A blow wakes whoever sleeps near.
- **People** run, hide, or put their hands up; some of the sturdy ones fight back, or come to help somebody of their trade. Hurt badly enough most of them [give up](fighting.md#built), guards too, and going for them after that is held against you more than anything but a killing.
- **Too strong.** How strong you are to them is what has grown into you, whether it shows or is covered by clothes, what you have in your hands and on your hooks, and how many guards you are known to have killed. Past a point nobody stands up to you:
  guards keep back, people hold still while you go through their pockets, and traders let you have things for nothing if you will only go. The fewer guards are left, the sooner that is.
- **It is forgotten,** slowly: a fine in minutes, a killing in about half an hour, though never altogether.
- **Children** run and hide, and can't be hurt.
- **The dead** are gone. What they did isn't done, and what they would have brought is missing further on; after two days somebody new has come for the work.

## Putting it back

A building that is broken is built again by the people of the town. Masons, carpenters and porters leave what they are at, fetch stone and
boards from the town's own piles, or from the quarry and the sawmill if those are empty, and put it back block by block from the bottom up, as it was. A corner blown out
of a house takes six people about a quarter of an hour. It goes on when you aren't there. Whatever you build or dig within 7 blocks of a building they take for damage too.

## Open

- Names of the town, the port and the leader.
- Whether a player can ride the ropeway to the port. (The stations' cars: yes.)
- What a ride costs, in coins ([`economy.md`](economy.md)); nothing, so far.
- Built: the Wall of Names shows the names of a world's own dead. Left: with friends, everybody's.
