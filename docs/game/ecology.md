# Ecology

What lives on each layer, what feeds it, and what it tells a player who watches. Design proposals from the
2026-12-21 workshop. Built: the surface's animals, [night and light](#night-and-light), what lives on [the Edge and in the Forest Depths](#the-edge-and-the-forest-depths), and [everything below that](#below-the-forest) down to the Boiler. The layers themselves are in
[`lore.md`](lore.md#the-layers). Every creature and shelter here is drawn in
[`mockups/delver.html`](mockups/delver.html), "Life, layer by layer".

## Rules

- **Everything traces to a food source.** There are four: sunlight and what seabirds bring in (top), what
  falls down the shaft (middle), daylight carried down the shaft (Upside-Down Forest), and chemistry (bottom).
- **Every body fits its layer's one impossible thing.** Thin legs exist only where gravity is thin.
- **Each layer has at least one animal that is a warning or a map,** so watching pays better than fighting.
- **Artifacts are not tied to creatures.** Nothing here is a source of a particular artifact.
- **Sizes:** up to about 5 blocks at 1/48 block, larger at 1/16, landmarks coarser
  ([`character_design.md`](character_design.md)).

## Hunting, sound, light and fighting

**Decided** (2026-12-22):

- **Some mobs actively hunt the player.**
- **Sound matters,** once the game has sound: some hostile mobs come looking for it, and some animals hide from it.
- **Light matters as well as sound.** The world has day and night: things change after dark, and some mobs are more active then ([built](#night-and-light)).
- **Night is dark on every layer.** All the light in the shaft is the sun's ([`lore.md`](lore.md#how-the-layers-work-together)), so when the sun is gone it is gone everywhere (2026-12-23).
- **Players can fight back** ([`fighting.md`](fighting.md)). This is an adventure, not a run-based roguelike, so a hostile mob isn't only something to run from.
- **Killing is sometimes worth it.**
- **Some artifacts are weapons.**

- **The deeper, the more frightening.** The Edge forgives: it is where players learn. From the Forest Depths on it is tense but fair, with a first taste of real fear at night; deeper down it is open season (2026-12-24).

### How frightening

The rule for every creature, on every layer:

| | The Edge | Forest Depths | Deeper |
|---|---|---|---|
| **Warning** | Early, loud and plain: a scream before the dive, a gape before the bite | There, but it has to be noticed: tracks, a creak overhead, birds that stop, a vine that hangs too still | Shorter, and sometimes only the place itself: a bare shelf, a light that is missing, knocking that stops |
| **What a mistake costs** | A bruise, a lamp, something out of the bag. Nothing there kills by a blow or throws anybody off a ledge | A broken arm. Two or three mistakes in a row can kill | A trip |
| **Does it give up?** | Soon, and by itself | When you do the right thing: cover the lamp, cross water, get a wall between you, hurt it | Not always |
| **At night** | One more thing is about | It is another place | |

- **Every danger can be read before it lands,** at any depth. What changes is how loud it says so and how long there is.
- **Each thing on the Edge teaches one rule the deep plays in earnest:** terns *look up*, the snuffer *mind your light*, the packwearer *look twice*, glims *listen*, goats *leave it a way out*.
- **There is never only one answer:** go round, wait, hide, mislead, run or fight.
- **Fear comes from what it does, what is heard and what is half seen.** Nothing jumps at the screen, no sound is louder than what makes it, and nothing bleeds.

**All creatures** are in the mob workshop, [`mockups/mobs.html`](mockups/mobs.html), one card each. Alex marked every one of them keep (2026-12-24), and all but the Undecided are in the game. What is decided there goes into this document.

## The Edge and the Forest Depths

Built on 2026-12-24 (`mob/`, [`creatures.md`](../engine/creatures.md)). Where each lives comes from the seed. A ledge has empty stretches between, and most kinds aren't met on every trip. What is killed is gone for 50 minutes of play (a day and a quarter), then another
has moved in. They live nowhere near a lift station (30 blocks) or anything built (11 blocks), and never set foot in a shelter somebody keeps, a closed room of your own, or the town.

### The Edge

| | What it does | What you do about it | What it leaves |
|---|---|---|---|
| **Stairgoats**, by day; sleep lying down at night | A herd grazes the ledge, one looks up when you come, and all bound off together. Butt only when they have nowhere to go | Leave them a way out | A hide |
| **Cliff terns**, by day; roost at night. From the third ledge | Nest on the ground by the wall. Come near and they rise screaming, and if you stay they dive at your head in turns | Walk on. Hold something tall, or wear a wide hat: they go for whatever is highest | Nothing |
| **Snuffer**, at night. From the third ledge | A low, wide thing with a lid for a mouth. Comes for the brightest open light, opens wide for more than a second, swallows it, and carries it home glowing in its throat | Cover the light, set another one down for it, or step back from the gape. Hit it and it coughs yours up; a flare or a torch is too hot for it | Lights it has had before lie in its den: glowcaps, candles, a lantern, very seldom something stranger |
| **Packwearer**, rare | Somebody's lost pack, lying there. Open it and it nips and runs off on many legs. Picks up what lies about at night, though never at a base | Look at it: there are toes. Chase it, it drops a thing with every blow | What is in the pack |
| **Glims**, in the caves at the back | Dots of warm light on the rock, by day and night. All of them go dark at a noise | A cave lit by glims is quiet. If they go out and it wasn't you, something is there | Nothing |

On the first ledge there are only goats, glims and, seldom, a pack.

### Forest Depths

| | What it does | What you do about it | What it leaves |
|---|---|---|---|
| **Moss oxen**, by day; lie down at night | Two or three and a calf, with their own garden on their backs. Come close and one turns to you, lowers its head and paws for two seconds, then charges in a straight line | Back off while it paws. Or have a trunk behind you and step aside: it runs into that, and stands dazed for a while | Two hides and meat |
| **Lampmoths**, at night | Big soft moths that gather at any open light. One is pretty; ten of them take two thirds of the light away | Cover it for a moment, or leave a light behind for them | Nothing |
| **Curtain cat**, at all hours | Hangs from a limb like a vine that doesn't sway. Creaks for most of a second, then drops. After that it creeps up from behind, and freezes when you look | Look up. Look at it: it never pounces while watched. After three tries it gives up. It comes where moths are | A pelt the town pays 65 for |
| **The stump**, at night | A broken trunk among others. In any light it is one. In the dark it walks, without a sound, to whatever it hears, and opens | Keep a light on it, or be still: it stands and listens, and goes by. The first blow while it pretends counts double | Feathers that take the sound out of steps |
| **The follower**, at night, rare | Finds where you have walked and comes along it, slowly, however far. Stands at the edge of the lamp. Climbs the rope you left. Rears up before it strikes | Cross water, pull up the rope, or take off: the trail ends there. Drop meat and it stops to eat. Hurt it badly and it goes | A skin that smells of nothing |

- **They matter to each other.** Glims go out for whatever walks past. Moths come to a light, the cat comes to the moths. Meat draws the follower off you. The birds and crickets stop when something hunts near by, before you see it.
- **A lamp is a trade,** at night above all: it holds the stump and shows the cat, and calls moths and snuffers. Some snuffers, packs and goats live down here as well.
- **What a trip costs,** walked by a delver who never hides and hardly fights, over three seeds (`mob/RambleTest`): on the Edge at most one bruise in ten minutes, in the forest one to three. Nobody died.

### Going softly, and fighting

- **Left Ctrl on the ground: crouch.** Lower, less than half as fast, and heard from about 3 blocks instead of 14. Running is heard from further.
- **What you do is heard as far as it is loud:** blows on rock, landings, a flare, a blast. A thing thrown away from you is a noise over there. In the Jar of Quiet nobody hears you.
- **Blows** go the way the mouse does and do what they would to people, by what a creature is made of where they land: a sword skids off the packwearer's shell, and a hammer cracks it ([`fighting.md`](fighting.md#built)). Bites and claws are stopped by a weapon held in their way, an ox by a spear. What is hit flinches; small things are thrown, off a ledge too. How a new creature gets all that: [`adding.md`](../engine/adding.md). Beasts turn on you, flee or call the herd, each by its nature.
- **The kill is seldom the point.** An ox isn't worth the arm, a cat's pelt may be, the stump's feathers are, and the follower had better be lost than fought.
- **Things that help** are among the artifacts ([`artifacts.md`](artifacts.md#for-a-fight)) and belong to no creature.

## Below the forest

Built on 2026-12-25 (`mob/Deep` and the classes beside it, [`creatures.md`](../engine/creatures.md#below-the-forest)): 29 kinds, each as its card in the workshop says, changed since by what Alex saw in the films. Where each lives comes from the seed *and* from what it needs: a kettleback has
a vent within reach, a false shelf sits in a row of real ones, a net hangs where the Throat is narrowest, eels lie where the brine meets the shore.

### What they do about each other

A few rules hold for all of them, so that any two that meet know what to do (`mob/Web` says who eats what):

- **Hungry, full, and in between.** A hunter hunts when it is hungry and lets be when it is full. It takes what is easiest: near, hurt, or young. Whoever has eaten or sleeps is let much nearer than one that is looking for something.
- **Whatever eats you is a reason to be elsewhere,** as far off as you can see, hear or feel it, and so is anything very much bigger that comes fast. A herd passes it on.
- **Nobody hears with ears it hasn't got.** The listener has no eyes and doesn't know about whoever keeps still. The net-spinner has only its net. The undershadow sees shapes against the light. The podfall knows what goes by beneath it.
- **Those with wings know what a net is.** Gliders, kites, listeners and floaters keep some blocks over it or under it, and get to its other side only out by the wall, between the lines that hold it. None goes after what is caught in one or right behind one. It takes a fright, a blast, or a hunger that makes one forget it. Small birds fit through.
- **What they do is heard** like what you do: a heavy step, a landing, a call, a strike. A knocker goes to an ox as it does to you, and a listener to the glider that has just taken a bird.
- **The dead are eaten** by whoever eats the dead: heelers, eels, glass crabs, false shelves, listeners, gliders, kites, floaters, knockers. A carcass is the best way past most of them.
- **A blast is felt in the body,** ears or none. Most run. A floater draws itself together and sinks. A pod stays shut for a minute or so. The undershadow goes down into the dark. The net-spinner leaves its net. A logback dives. The two biggest only turn their heads. Climbers and lilies take no notice. In the upper layers goats and oxen run, a cat falls off its perch or slinks off, a snuffer spits out what it has in its mouth and makes for home, a follower gives up whoever it is after, terns go up screaming and leave people alone until they settle, moths scatter, glims stay dark for a minute or more, and a packwearer is a pack again. A stump claps shut and is deaf for up to 24 seconds, so powder no longer calls it. Whoever is close and lives reels. What a blast killed is smelt by scavengers from further off.
- **An eruption throws** whatever is in its way, them as well as you.
- **What is killed** stays dead for 50 minutes of play, as above.

### Who is where, and when

Everything in the shaft goes by two clocks: the breath, five minutes long, and the day. **At dusk** the Risers climb from the Cloud Floor as far as the forest, and what eats them comes behind: listeners and floaters up into the Throat, and half of every pack of heelers. So the Throat is busiest
at dusk and the Cloud Floor quietest at night. At dawn all of them sink again. **With the breath** the Sweeps pour up and down past the ledges, and leave the wall just before the wind turns. **In the Throat nothing flies into the front of the out-breath.** Whoever has wings there is on the wall, and holds on, or has left, before it blows harder than they can fly in, and while it does, out or in: the flocks come down on the rock half a minute before the eruption, kites go to their perch, and the listeners and floaters that are up there at night go down out of it. As the wind dies down they are out again, and the Sweeps let the last of it carry them up. **Whoever is put up while it blows pays for it.** Go near a flock that holds on there, or set something off by it, and all of them are off at once and are no flock any more: the breath whips them up or down the Throat, over and over. Those it throws against the rock are dead, about one in five; the others shoot out to where it dies down, and are back with their flock a few minutes later. A kite or a glider that is frightened off the wall is thrown about as well, hurt or killed by what it hits, and may end up in a net. A dark patch in either is something large.

**Other flocks stay where they live:** four in the Throat, one above the other; nine under the clouds, over the Splinters' crags; some sixteen over the sea, and one of them in the wood on the Old One's back. A flock is a handful of parties, and it is one flock only now and then. For a while all of it wheels, draws out and bunches up; then
one party goes off to sit on a crag, another turns about by itself, a dozen birds leave and come back, and a few always straggle. Sometimes all of them come down together, on a face of the wall, a hilltop, a row of logs, and there they hop about and flutter for a minute or two. Whoever comes near puts them up, sooner if they run, and those beside
them go as well. By evening they are all together, high up, and at dusk they pour down to where they sleep. A blast nearby and they are away, and only slowly back. In the clouds it is too cold for them: there they only come through, down when it gets light and up before it gets dark.

**Several layers**

| | Eats | Keeps away from | A noise | A light | At night |
|---|---|---|---|---|---|
| **Knocker** (Forest Depths to the Splinters) | Whatever walks over its rock: goats, islehoppers, heelers, packs, snuffers, seamsnakes, limpets, and the dead | Nothing | Digs to it, from furthest away; stops knocking when it has it | Won't leave the rock while a lamp is on the hole | Comes right out of the wall |
| **Risers** (whole shaft) | What drifts in the shaft | Go dark round anything large | Nothing | Leave a hole round it, with you in the middle | Up at dusk, down at dawn |
| **Sweeps** (whole shaft) | Moths, and what the wind brings | Gliders, floaters, listeners, cats: they part round them | A blast puts them all up | Nothing, they steer by the wind | Those of the shaft's mouth go out over the island at dusk, home at dawn; those below sleep |

**The Hanging Gardens**

| | Eats | Keeps away from | A noise | A light | At night |
|---|---|---|---|---|---|
| **Islehopper** | Grass; when it is short they cross | Knockers, cats, whoever comes near: one calls, and all leap after the first | The next island | In its eyes it leaps blind, and may miss | The herd lies asleep on one island |
| **Tumblers** | Whatever grows on the island they have bumped into | Nothing. Heelers, gliders and nets take one now and then | Nothing gets through wool | Nothing | Drift in their sleep |

**The Throat**

| | Eats | Keeps away from | A noise | A light | The breath |
|---|---|---|---|---|---|
| **Throat limpet** | What the wind leaves on the rock | Knockers, gliders: shuts | Shuts | Nothing | Shuts half a minute before the wind turns, all of the wall one after another |
| **Throat glider** | Sweeps, Risers, moths, tumblers, a limpet it can turn over | Floaters, nets, listeners | Swoops at it | Comes, for the moths | Clings in a hollow until the worst of the out-breath is over, flies on what is left of it and in the lull, clings for the rest |
| **Throat kite** | Sweeps, and whatever is dead | Flies round nets; it flees from whoever hurts it | Nothing | Nothing | It uses the air that rises by the wall by day, and sits on the wall at night and whenever the breath blows hard |
| **Net-spinner** | What is in the net: Sweeps, Risers, tumblers, a glider; limpets off the wall beside it | Nothing, but it leaves the net at a blast | Only what shakes the net | Nothing | Its harvest: the wind |

**Its net** is a wheel of cables and rungs close enough together that each of its eight feet stands on a strand. It isn't always in it: it goes along the rim, mends what is torn, takes limpets off the wall, or spins the next net somewhere else, and one can come upon that half done. A net that nobody keeps comes apart by itself: the rungs go first,
then loose ends hang, then only the cables are left.

Silk **sticks**, but only to what touches it. Whoever brushes a strand is slowed by it, and free again a moment after they step away, with a thread or two still pulling. Whoever goes on leaning on it, or falls into it, is caught. Cutting gets them loose, or fire, or twisting one way and then the other, which also shakes the net.

The spinner comes to that. It feels for what it has, turns its back, and goes round it close by while its hind legs draw the silk out and over, legs first, then arms. Once their legs are bound they go over, and from then on they lie in the net, slung from its strands. As long as an arm is free it can be fought, or the silk cut. While it winds, twisting is no use. Then it bites, and perhaps drinks.

After that it does as it pleases, and comes back to drink when it is hungry. It may wander off up the wall for a minute, where it feels nothing of the net: that is luck. It may mend torn strands close by, or sit right beside them, or go back to the middle.

**Getting out of that** is left, right, left, right (A and D). It takes about 15 seconds: the arms come free after 11, the legs a little later. The silk shows how far they are: one turn after the other frays, stands off and tears, its ends hang from them, and the threads that hold them to the net part one by one. But the spinner feels every tug, unless it is up on the wall. Beside them it is back at the first torn turns, from the middle once a good third is off, and while it mends sooner or later. So it is worth looking where it is before starting, and knowing what to do with free arms: cut, burn, strike, or drop.

**A bird in a net** hangs by its wings and beats, rests, beats again, and gets further into it. Left alone it may tear itself loose in the better part of a minute; whoever cuts the strands sets it free. But the net-spinner feels every beat. It feels the bird over and winds it in like anybody else, its wings laid to its sides turn by turn, then bites and drinks, and leaves the rest hanging for when it is hungry. While it is at that, it isn't at you. Old silk only tears under a bird, and so it does under something as heavy as a listener.

**Kites** are three and a half to five blocks from wing to wing and hardly beat them. A dozen or two of them turn one over the other in a column of rising air, pale from below, until it stops; then they slide across, one after another, to where it rises next. When they are hungry they drop with half-shut wings through a flock, which parts round them. They harm nobody, and hang over what is dead or about to be, so three of them turning over one spot is worth a look, and whoever is stuck in a net has them overhead.

**The Cloud Floor**

| | Eats | Keeps away from | A noise | A light | At night |
|---|---|---|---|---|---|
| **Listener** | Heelers, gliders, floaters, Risers, Sweeps | Nothing, but thunder and falling rock deafen it for a while | Strikes at the last one | No eyes | Up into the Throat |
| **Heelers** | Trundlers, once they are cracked; Risers, tumblers, a listener that is down, the dead, and whatever else they have driven over the edge | Knockers, listeners; one killed or half of them badly hurt and the pack goes | Nothing | See it from very far | Half the pack goes up |
| **Trundler** | Moss and roots | Heelers: rolls itself up, and nothing gets in | Rolls up | Nothing | The same |
| **Stiltwalker** | Treetops | Nothing | Looks round at a blast | Nothing | Walks on |
| **Cloud floater** | Whatever touches its threads: Risers, Sweeps, gliders | Listeners eat it, and it doesn't know | Nothing | Nothing, it has its own | Up among the Risers |

**Why heelers herd.** What they live on is the trundler, and a trundler rolled up is a ball of plates that nothing down there can bite open. But it rolls. So for longer than anybody can say, those packs have eaten that got one to the gorge: a pack leans on the ball from behind, keeps it from turning aside, and
kicks it off, and what a tooth can't open the fall does. Then they sail down after it on their fans. They do it to whatever moves near an edge, you among them, and they mean it. First they come round behind you and wait for you to go. Whoever doesn't is barked at, then pecked, then kicked, two of them at a time, as long as they stand there.
Walk the way they want and they only follow; turn on them, and one dead or half of them badly hurt ends it.

**The Splinters**

| | Eats | Keeps away from | A noise | A light | At night |
|---|---|---|---|---|---|
| **Seamsnake** | False shelves, borers, Sweeps that roost | Knockers, which come through the same rock | Digging, through the stone; a blast brings them out of every crack | Stays in the crack | Lies along the way through |
| **False shelf** | What sits down on it: Sweeps, a borer that has come through | Seamsnakes. When it has been found out it climbs somewhere else | Waits for weight | Nothing | Dark among shelves that glow |
| **Borers** | Dead wood | False shelves and seamsnakes at the hole; it draws back | Knocking on wood, and only that | Turns and chews somewhere else | The same |

**The Upside-Down Forest**

| | Eats | Keeps away from | A noise | A light | At night |
|---|---|---|---|---|---|
| **Underswinger** | Seeds and leaves | Podfalls that have opened, the undershadow: one shrieks and all of them go | Comes to look | Comes, and takes the lantern | Sleep in chains |
| **Podfall** | Underswingers, and whoever passes beneath | Nothing | Nothing; a blast shuts it | Nothing | Shut |
| **Undershadow** | Underswingers, Sweeps, whatever falls | Nothing, but a blast sends it down | Nothing | Makes you the easiest shape there is | Sinks and sleeps |

**Oceania and the Drain**

| | Eats | Keeps away from | A noise | A light | The eruption |
|---|---|---|---|---|---|
| **Logback** | Weed | Nothing; the Old One is let pass | Sleeps; a blast close by and it dives | Asleep | Wakes, groans and dives before it |
| **Leafwhale** | Leaves, and what lives among them | For the calf's sake the eels: it goes to her far side | A blast and they are gone for three minutes | The calf comes to a lamp on the water, and then she does | Nothing: they feed far from the middle |
| **Brine eels** | Climbers at the top of the Drain, calves, a hurt logback, the dead | The whales, when they are at home | They go by taste, but when the whales have fled they are there within a minute | None. Nothing was ever lit down there | Those at the top of the Drain keep to the rim |
| **The Old One** | The sea | Nothing | Looks round at a blast | It has its own | Goes on, and shoves the rafts in its way aside; what floats in it is moved, big logs too, and the water beside and behind it drags swimmers along |
| **Holdfast lily** | Climbers that come over the rim beside it | Nothing | Nothing | Nothing | Folds before it, the lowest first |
| **Climbers** | Nothing on the way | Nothing: they are going home | Too loud in there | Nothing | Hold on |

The eels at night: with the whales up feeding on what lights up, they breathe higher above the line, some thirty blocks. By day they come over it only for blood.

**The Boiler**

| | Eats | Keeps away from | A noise | A light | The vents |
|---|---|---|---|---|---|
| **Vent worms** | What the vent brings | Glass crabs and kettlebacks: in, when one walks up | Pull in, exactly as before the vent blows | No eyes | Pull in three seconds before |
| **Glass crab** | Vent worms, the dead | Kettlebacks | Folds up into a lump of glass | Nothing | Bathes in lava when its coat is worn, and leaves the old one lying |
| **Kettleback** | Vent worms, glass crabs | Nothing | It is louder than you; a blast makes it walk off, spilling | Nothing | Drinks at them; when it is full it whistles for seven seconds and lets everything go |

A kettleback is some twenty-eight blocks long and eleven high. There is room to walk through under it, between its feet; but it doesn't look where it puts them. What it lets go reaches twenty blocks, and nearly thirty if somebody has hit it while it was full. It steps over what others walk round, and turns slowly.

### What you can do with them

- **Ride** the Stiltwalker, a logback, the Old One and a climber, and sleep on the first three. Where it goes is where you wake.
- **Follow** an islehopper: it only lands where it holds. **Follow** a knocker's or a borer's tunnel: it stays, until the abyss has grown over it.
- **Read** the limpets, the birds, the plumes, the lilies, the shelves and the light of the Risers. None of them is ever wrong.
- **Get away from** any of them, once you know how. A seamsnake hisses and draws its head back before it strikes, and strikes only as far as you stood: one step back is enough. The undershadow loses whoever has a broad branch under them; a rope or a plank hides nobody.
  An underswinger that is looked at leaves your lantern alone. A net that is kept has gaps a careful diver fits through, and an old one has holes.
- **Set them on each other.** A stone in the net, a noise by the listener, meat before the heelers, a blast over the whales.
- **Take** a knocker's knuckle (hafted, it is a pick that goes through granite) and a glass crab's shed coat (the sharpest edge there is). Coats lie about near most crabs; nobody has to die for one. At the foot of the gorge below a pack of heelers lies what they have ever driven over it.

## Night and light

Built on 2026-12-24, for every animal and guard there is. The rules are written so that a new creature only needs a row in a table.

**What a light does for you, and against you:**

- **By day no light matters.** At night you are made out only as far as you are lit: in the dark from about a sixth of the usual distance, under a street lamp from all of it (`life/Senses`).
- **A light you carry open is seen from 2.6 times as far as it lights:** a torch from some 70 blocks, a lantern from 57, a candle cap from 36. It goes in a straight line. One corner stops it.
- **Covered, it lights your own feet** (3 blocks) and gives nobody away. A torch can't be covered.
- **Set down, thrown or hung up, it is no longer you.** Whatever comes to lights goes there, and nobody who sees it sees you by it, unless you stand in it.
- **Steps are told apart from that.** Creeping is heard from 3 blocks, walking from 6, running from 13, lit or not. Your light gives you away long before your feet do.

**What a creature does about it** (`life/Nature`, one row each): when it is up, what a light does to it, what colour its eyes shine back, and how much it sees in the dark.

| | Up | A light | Eyes shine back | Sees in the dark |
|---|---|---|---|---|
| Goat, sheep | by day; asleep on their folded legs at night | stop and look; a light that comes close wakes them | amber, pale green | half |
| Hare | at night | freezes in it, until you are right before it | red | well |
| Dog | at all hours | looks | orange | well |
| Cat | at night | comes to a lamp and stays round it | green | as by day |
| Crab | at night | comes to it | | some |
| Hen | by day | pays no heed | | hardly |
| Gull, swallow, bonedropper | by day; at dusk they go off to roost one after another | pays no heed | | |
| Guards | in two shifts, more at night, with lanterns | see you by it | | no better than anyone |

- **Eyes shine back.** What looks into your light shows as two dots beyond the edge of it, before you can see what they belong to. They blink, and go out when it turns away.
- **What can come of a light:** *not at all, looks, comes, hides, freezes*. "Comes" is only to a light nobody holds; one that is carried it keeps away from as it does from you. "Hides" has nobody yet.
- **A bang** (a blow on rock, a flare that catches, a hard landing) makes them run, further the louder it was.
- **Guards in the dark** see you as far as you are lit or your light shows. In the Dark Lantern's pool nobody sees you from more than 2 blocks. They hear you running.

What those below the forest do at night and about a light is [in their own tables](#who-is-where-and-when).

## Food webs

| Layer | Fed by | Grazers and filterers | Hunters | Cleaners |
|---|---|---|---|---|
| The Edge | Sunlight, seabird droppings | Stairgoats, glims (on what grows in the damp of the caves) | Terns (out at sea), snuffers (glims, and by mistake lamps). Falling does most of the killing | Bonedroppers, packwearers |
| Forest Depths | Dim sun, falls, fallen scraps | Moss oxen, lampmoths | Curtain cats (moths, and what looks at them), the stump (whatever it hears), the follower (whatever walked there) | Beetles, fungus |
| Hanging Gardens | The shaft's glow, mist, dust | Islehoppers, tumblers | Knockers, and heelers that come up at night | Roots that catch what drifts |
| The Throat | What the wind carries past | Limpets, net-spinners | Gliders, kites | The wind, kites |
| Cloud Floor | Rain, the shaft's light, rotting roots, Risers | Stiltwalkers, floaters | Listeners | Heelers |
| The Splinters | Dead wood, steam | Borers | Seamsnakes, false shelves | Bracket fungus |
| Upside-Down Forest | The shaft's daylight, rain through the stone | Underswingers | Podfalls, the undershadow | The sea below |
| Oceania | Falling leaves, minerals from the brine | Leafwhales, logbacks, mussels | Brine eels | Everything |
| The Drain | The sea pouring past | Holdfast lilies, climbers | Eels at the top | The eruption |
| The Boiler | Sulphur and minerals from the vents | Vent worms, glass crabs | Kettlebacks | Heat |
| The Source | The core | The Undecided (an idea) | | |

**Built:** [the first two layers](#the-edge-and-the-forest-depths), [the seven below](#below-the-forest), the harmless ones of the surface (goats, sheep, hares, hens, dogs, cats, crabs, gulls, swallows) and the
bonedroppers that circle off the gate ([`town.md`](town.md#people)). Those of the surface and the bonedroppers keep away from the player and can't be hurt yet.

## What a player can learn, and what blasting does

| Layer | The tell | If you blast it |
|---|---|---|
| The Edge | Goat tracks are safe routes. A circling bonedropper marks something dead, perhaps with a pack | The birds go up, and the whole town looks |
| Forest Depths | Ox paths are open ground and lead to water. A vine that doesn't sway is a curtain cat | Oxen run downhill along their paths |
| Hanging Gardens | Islehoppers only leap to islands that hold | Rock drifts instead of falling: stepping stones, or shot |
| The Throat | Limpets click shut half a minute before the wind turns | Loose rock goes with the wind |
| Cloud Floor | Listeners strike at the last sound. Stand still, or make one elsewhere | Listeners near it flee, and all are deaf for a few seconds: the best moment to walk |
| The Splinters | Real shelves have small mushrooms on them; a false one is bare | Snakes come out of every crack |
| Upside-Down Forest | A pod that turns as you pass isn't a pod | What you break falls 1,500 blocks |
| Oceania | A log raft that goes against the current is a logback, and knows the shallows. It dives before an eruption | The whales leave, and the eels notice |
| The Drain | Lilies fold before an eruption, the lowest first | The water finds a new way down |
| The Boiler | Red plumes out: safe to cross. In: wait | The vent opens somewhere else |

## What people have built below

One shelter a layer, each shaped by what the layer does to it.

| Layer | Shelter | The idea |
|---|---|---|
| Forest Depths | The Low Lamp | An inn on posts (floods) under an overhang (falling things), as deep as a mule can go |
| Hanging Gardens | A tethered house | Poles and canvas, since nothing weighs much, held down by rope and iron |
| The Throat | The Wind Door | A stone disc hung off centre: the in-breath shuts it, the out-breath opens it. Built by the people who followed the core |
| Cloud Floor | Rain House | In a spire above the floods, with a steep roof and a tank. Its bell, rung from far off, draws the listeners away |
| The Splinters | Bracket camp | Three fungus shelves linked by ropes, because a shelf gives way all at once |
| Upside-Down Forest | The Hangers | Baskets under a limb, with the windows and door in the floor, where the light is |
| Oceania | The tide house | A bell over a shaft open to the sea, rung by the tide. Built by the people who followed the core |
| The Drain | The Waiting Bell | A diving bell on a chain: climb in from below and sit out the eruption |
| The Boiler | The Last House | Two obsidian domes with water between them: while water is left, it can't get hotter inside than water boils |

### Placing them on any seed

Built on 2026-12-23 ([`shelters.md`](shelters.md)). Each shelter asks for a landform its layer's generator already makes, so it is
found, not given coordinates. None stands in the open where the whole shaft can see it: whoever keeps a house down there has it in a
cave, under an overhang or among leaves.

| Shelter | Looks for |
|---|---|
| The Low Lamp | A covered terrace where a staircase ramp passes over the next level |
| A tethered house | A mid-sized floating island with others in reach, and a hole where its top fell in |
| The Wind Door | One of the Throat's five caves, which already bend out of the wind |
| Rain House | A broad spire, well above the ground, with a hole in its top and another ledge in reach for the bell |
| Bracket camp | A cluster of three or two big brackets inside the Hollow, with others over them |
| The Hangers | A thick living limb, in the thick of its leaves |
| The tide house | A cave the waves have cut into the foot of Oceania's wall, at the sea's level |
| The Waiting Bell | A chamber behind the Drain's wall, over one of its two winding ledges |
| The Last House | Obsidian floor near the pit, clear of lava channels and vents, and a hole where it fell in |

If nothing fits on a seed, relax the wish (near water, hidden) before the need (a roof, a floor). Never drop
a shelter somewhere it makes no sense: leave it out instead.

## Open

- The Old One is to move the shallows as it passes. It goes round, carries whoever and whatever is on it, pushes the rafts aside and drags the water and whoever swims in it along, but the sea floor stays as it is.
- Whether a day of 40 minutes, a third of it night, is right, and the moon as it is: a full moon shows the way, at a new one it is black without a lamp. Built so, and one setting each ([`light.md`](../engine/light.md#the-clock-day)).
- Whether a hunter follows you between layers. Those there are stay on their own stretch of it, but for the follower, which goes as far as the trail does within the forest, and those that go up behind the Risers every night.
- Whether a base is always safe. Now it is, once it is closed; one with a wall missing isn't.
- Whether the young delvers on the ledges should meet any of this. They keep to within sight of their station, where nothing lives.
- What each is useful for: materials, riding, a way to somewhere. Not food: delvers don't eat ([`lore.md`](lore.md#what-every-delver-is-given)).
