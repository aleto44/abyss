# Ecology

What lives on each layer, what feeds it, and what it tells a player who watches. Design proposals from the
2026-12-21 workshop: but for [night and light](#night-and-light) and the surface's animals none of it is built or settled, but the creatures are drawn in the knowledge book already ([`knowledge.md`](knowledge.md#built)). The layers themselves are in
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
- **Players can fight back.** This is an adventure, not a run-based roguelike, so a hostile mob isn't only something to run from.
- **Killing is sometimes worth it.**
- **Some artifacts are weapons.**

**Proposed,** all of it in the temporary workshop page [`mockups/mobs.html`](mockups/mobs.html) until it is settled, then to be moved here:
fifteen new mobs, how far each sound carries, how a fight goes, what a kill is worth, ten weapons and three augments, and which of the
creatures below come to a noise or a light, hide from it or ignore it, and which are out at night.

**Proposed for the night:** each layer changes in its own way after dark (the page has a list), and what still shows makes its own light:
lava, mushrooms on real shelves, the sea where something swims. At dusk small glowing animals (Risers) climb the shaft to feed, hunters follow
them, and at dawn all of them sink again. So the Cloud Floor is quieter at night, and the Throat is busiest at dusk and dawn.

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

**For the creatures still to come** (proposed; from [`mockups/mobs.html`](mockups/mobs.html)):

| | At night | A light |
|---|---|---|
| Stairgoat | less | none; its eyes shine back |
| Bonedropper | less, roosts at dusk | none |
| Seamsnake | more | hides |
| Glider | more | comes |
| Net-spinner | more | none |
| Underswinger | less | comes |
| Islehopper | less | hides |
| Leafwhale | more | comes |
| Vent worms, false shelf, kettleback | the same | none |
| Moss ox, podfall | less | none |
| Floater | more | none |

## Food webs

| Layer | Fed by | Grazers and filterers | Hunters | Cleaners |
|---|---|---|---|---|
| The Edge | Sunlight, seabird droppings | Stairgoats | Few: falling does the killing | Bonedroppers |
| Forest Depths | Dim sun, falls, fallen scraps | Moss oxen | Curtain cats | Beetles, fungus |
| Hanging Gardens | The shaft's glow, mist, dust | Islehoppers, tumblers | Curtain cats that learned to glide | Roots that catch what drifts |
| The Throat | What the wind carries past | Limpets, net-spinners | Gliders | The wind |
| Cloud Floor | Rain, the shaft's light, rotting roots | Stiltwalkers | Listeners | Floaters |
| The Splinters | Dead wood, steam | Snails, beetles | Seamsnakes, false shelves | Bracket fungus |
| Upside-Down Forest | The shaft's daylight, rain through the stone | Underswingers | Podfalls | The sea below |
| Oceania | Falling leaves, minerals from the brine | Leafwhales, logbacks, mussels | Brine eels | Everything |
| The Drain | The sea pouring past | Holdfast lilies | None stay | The eruption |
| The Boiler | Sulphur and minerals from the vents | Vent worms, glass crabs | Kettlebacks | Heat |
| The Source | The core | The Undecided (an idea) | | |

**Built so far:** the harmless ones of the surface (goats, sheep, hares, hens, dogs, cats, crabs, gulls, swallows) and the
bonedroppers that circle off the gate ([`town.md`](town.md#people)). They keep away from the player and can't be hurt yet.

## What a player can learn, and what blasting does

| Layer | The tell | If you blast it |
|---|---|---|
| The Edge | Goat tracks are safe routes. A circling bonedropper marks something dead, perhaps with a pack | The birds go up, and the whole town looks |
| Forest Depths | Ox paths are open ground and lead to water. A vine that doesn't sway is a curtain cat | Oxen run downhill along their paths |
| Hanging Gardens | Islehoppers only leap to islands that hold | Rock drifts instead of falling: stepping stones, or shot |
| The Throat | Limpets click shut half a minute before the wind turns | Loose rock goes with the wind |
| Cloud Floor | Listeners strike at the last sound. Stand still, or make one elsewhere | Every listener comes to look |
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

- Which of these stay, and what is missing. The Edge has no shelter of its own yet.
- Which creatures harm a player, and how badly.
- Whether a day of 40 minutes, a third of it night, is right, and the moon as it is: a full moon shows the way, at a new one it is black without a lamp. Built so, and one setting each ([`light.md`](../engine/light.md#the-clock-day)).
- How frightening hunters should be, whether one follows you between layers, and whether a base is always safe from them.
- What each is useful for: materials, riding, a way to somewhere. Not food: delvers don't eat ([`lore.md`](lore.md#what-every-delver-is-given)).
