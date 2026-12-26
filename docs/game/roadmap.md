# Roadmap

Phases in dependency order: each builds on the one before. The game it builds toward is in
[`concept.md`](concept.md). Engine work behind Phases 0–2 is recorded in
[`../engine/performance.md`](../engine/performance.md).

## Where we are (2026-12-22)

| Phase | State |
|---|---|
| 0 Foundation | Done: eleven layers down to the core at −12,900, each with its own hand-shaped generator, streaming, bench spots and capture views. Edits are saved and the world grows back over them. The town, the port and the ways between them stand on any seed, with about 290 people at their work, and artifacts lie in the abyss |
| 1 Rendering | Done: greedy meshing, per-layer haze and light, frustum and cave culling, distant terrain to 8 km, the shaft's light, glow and veil, caves dark by how closed in they are, glowing lava and core, shadows |
| 2 Player | Done: movement, collision, stepping up single blocks, gravity for the player and models, flying (`/fly`), crouching, rolling, head bob, the delver's body in third person and down your own arms, mining and placing. Falls hurt |
| Design workshops | Settled: destruction and regrowth, characters and models, what death takes and how you come back ([`modes_and_death.md`](modes_and_death.md)), the bag ([`inventory_and_ui.md`](inventory_and_ui.md)), no eating or drinking, bases ([`bases.md`](bases.md)), money and trade ([`economy.md`](economy.md)), pace ([`concept.md`](concept.md#how-long-things-take)), the knowledge book ([`knowledge.md`](knowledge.md)). Started: artifacts, ecology, the town. Not started: the bottom |
| 3 Inventory | Started: the bag as a grid of slots, hooks, clothes, things that lie about and are carried, chests and tables. The helmet and the bag are the first gift ([`first_minutes.md`](first_minutes.md)). Left: clothes and tools the design has added since. Bases: built ([`bases.md`](bases.md#built)), waiting to be tried by hand |
| 4 The village | Started: talking, trading out of the town's real piles, the leader on his throne and what is behind the curtain, selling to him, the hall's store and savings, the smuggler, their trust and their contact ([`economy.md`](economy.md#built)). Left: prices tuned by playing |
| 7 Artifacts | Started: everything kept in the workshop is built, utility artifacts, augments, weapons and small finds; it can be found, carried, sold and seen on the body, and does what it says. Left: how often and how deep, by playing |
| The town's answer | Built: health and fighting, theft and witnesses, guards, a town that gives in to the far too strong, buildings put back by hand ([`town.md`](town.md#crossing-the-town)) |
| 5 Death | Started: injuries by part of the body, heat and air, the body left behind, the town's relic and choosing where to wake. Portable relics root and are woken at. Normal and Hard, chosen when a world is made. The game begins in the delvers' house, with a helmet put on you ([`first_minutes.md`](first_minutes.md)). Left: a relic shared by a group, the layer growing over a body |
| 6 The knowledge book | Started: the book with its drawings, pages and notes, the layers' creatures, what goes into it when, and the master ledger in the delvers' house ([`knowledge.md`](knowledge.md#built)). Left: sharing with friends |
| 8 Ecology | Started: day and night, light and sound that count, and what lives on the Edge and in the Forest Depths: ten kinds, some of which hunt, and can be hidden from, misled, outrun or fought ([`ecology.md`](ecology.md#the-edge-and-the-forest-depths)). Left: the layers below |
| 9 onward | Not started |

## Design workshops

Open questions to settle, in conversation, before the phases that depend on them. Each ends in a
design doc (or a section of one) in `docs/game/`.

| Workshop | Questions | Feeds |
|---|---|---|
| **Artifacts and balancing** (started, [`artifacts.md`](artifacts.md): marking and knowledge settled) | The artifact list per layer and rarity; which ones open which obstacles (the gates between layers, the heat at the bottom); utility artifacts vs augments and what augments cost the body; how fast a player should get from one layer to the next, first time and with the right finds; what selling one is worth against keeping it | Phases 0 (placement), 4, 7 |
| **Ecology and creatures** (built down to the Boiler, 2026-12-25, [`ecology.md`](ecology.md), with the workshop page [`mockups/mobs.html`](mockups/mobs.html)) | For each layer: what lives there, what it eats, what eats it, how it fits that layer's one impossible thing (the lore's layer table already names some life); which creatures are harmless, useful or dangerous, and how a player avoids or uses them rather than fights them | Phase 8 |
| **Survival** (mostly settled 2026-12-22) | No food, no water, no weight: the helmet and the bag take care of them ([`lore.md`](lore.md#what-every-delver-is-given)). What hurts, and that the bag screen shows where: [`injuries.md`](injuries.md), the rest of it proposed. Left open: how far a fall has to be, how long rest takes | Phases 2, 3 |
| **Bases** (settled 2026-12-22, [`bases.md`](bases.md)) | Left open: who can get in; whether stretching beams feels right, which only playing can tell | Phase 3 |
| **Pace** (settled 2026-12-22, [`concept.md`](concept.md#how-long-things-take)) | Left open: tuning regrowth, a relic's rooting, augments growing in and prices to it | All |
| **The bottom** | What happens at the core, and what a player does afterwards | Phase 7 on |
| **Knowledge** (settled 2026-12-22, [`knowledge.md`](knowledge.md)) | An encyclopedia, not a mechanic, with room for players' own notes. Left open: how long a note may be, and whether people's tips go in it | Phases 6, 8 |
| **Destruction and regrowth** (settled 2026-12-21, [`destruction_and_regrowth.md`](destruction_and_regrowth.md)) | Left open: regrowth speeds (to be tuned against a trip of about an hour), each creature's reaction to destruction, what destructive artifacts cost | Phases 0 (regrowth), 6, 7 |
| **Characters and models** (settled 2026-12-21, [`character_design.md`](character_design.md); helmet and worn things added 2026-12-22) | Left open: how long augments take to grow in, cost at 1/48 block | Phases 2, 3, 7, 8 |
| **The town and structures** (started, [`town.md`](town.md): layout and buildings proposed on the real terrain) | The town and port are built on any seed ([rules](town.md#on-any-seed)), with a path and a hand-worked ropeway between them, stations down to the first ledges, a timber trade from the woods to the port, young delvers on the ledges, ships and animals, and its people talk, trade and answer to what is done to them. Below, the ten shelters and what earlier delvers left behind are built ([`shelters.md`](shelters.md)). Who lives in the shelters, the two base camps and the other delvers' fires are built, to be looked over by Alex ([`keepers.md`](keepers.md#decided-while-building)). Left open: names | Phases 0, 4 |
| **The village economy** (mostly settled 2026-12-22, [`economy.md`](economy.md)) | Built. Left open: what things cost, what the leader does if you cheat him | Phase 4 |

## Phase 0 – Foundation (what's left)
- Things that change over time: the breath's clock and the wind are built ([`../engine/air.md`](../engine/air.md)), and so are the tide, the whirlpool slackening before an eruption, the eruption's steam and geyser, swimming and water that flows where the player digs ([`../engine/water.md`](../engine/water.md)). The breath carries whoever is in the Throat, and the eruption throws, scalds and drops its water on them.
- Tuning how many artifacts there are, and how rare, at each depth (`item/Finds`).
- Worlds: built. Any number of them, each with its own seed, mode and save, on the shelf the game opens with ([`inventory_and_ui.md`](inventory_and_ui.md#the-shelf-of-worlds)).
- Persistence: the seed, the world's age, the player's place and every edit are saved ([`../engine/regrowth.md`](../engine/regrowth.md)). What people and players did and own is saved too.
- Regrowth: each layer growing back over edited cells and burying what lies there, worked out from elapsed world time when a chunk loads ([`destruction_and_regrowth.md`](destruction_and_regrowth.md)). Built, with the five destructive powers behind `/power` ([`../engine/regrowth.md`](../engine/regrowth.md)). Left: tuning the speeds, and burying gear and corpses.

## Phase 1 – Rendering
- Done. Shadows in the shaft's light were the last of it: near ones from everything, far ones from the floating islands ([`../engine/architecture.md`](../engine/architecture.md#rendering-worldrenderer)).

## Phase 2 – Player (what's left)
- Nothing. Built: falls and injuries by part of the body, shown on the bag screen ([`injuries.md`](injuries.md#built)).

## Phase 3 – Inventory & Survival
- Built: the bag's grid of slots, what is worn over the augments and what hangs on the hooks, on the player too ([`inventory_and_ui.md`](inventory_and_ui.md#built)).
- Built: the start of the game, being given the helmet and the bag, and what they do ([`first_minutes.md`](first_minutes.md)).
- Built: bases ([`bases.md`](bases.md#built)): beams, fills, doors, windows, ladders, lifts, chests, shelves, lamps and banners out of the material pouch, resting there, and layers growing over them.
- Milestone: A delver who comes up with a full bag and has had to choose what to leave behind.

## Phase 4 – The Village, the Leader & the Town Hall Store
- Built: the leader in the town hall: the grotesque figure on the throne, his body going back through the wall, his piles of artifacts and his servants. He is the village's centre and the only lawful buyer.
- Built: coins, and selling to him or his clerks at the town hall; what is sold is gone. The prices are a first guess ([`town.md`](town.md#talking-and-trading)).
- Built: the smuggler at the port, who pays more, the hidden trust a party builds with them, and their contact at the ropeway ([`economy.md`](economy.md)).
- Built: the store, run at the town hall from the leader's own stores: standard equipment, building materials, clothing, and a few common, rare and epic relics. Stock is finite and changes from day to day.
- Prices, and what the store carries, to be tuned by playing.
- Milestone: A delver can come up with a find, sell it to the leader, and spend the money in his store on gear for the next trip.

## Phase 5 – Death, Corpses & Respawn
- Built: Normal, the body that stays with all you had, the relic in the town, being made again and the map to choose where ([`modes_and_death.md`](modes_and_death.md#built)).
- Built: Hard, and choosing a mode when a world is made: a new delver in the same world, who can fetch the old one's things and knowledge book, and the dead one's name on the Wall of Names.
- Built: portable relics for camps, the relic's chamber in the delvers' house, where the game begins, and the drop of blood as one's own act.
- One relic shared by a group: giving it blood while a friend holds it.
- Built: the layer growing over a body, which is torn free or dug out.
- Milestone: Die deep, wake at a camp of your own, and fetch your things.

## Phase 6 – The Knowledge Book
- Built: the book itself, players' own notes, noticing what a player has seen and witnessed, and the master book ([`knowledge.md`](knowledge.md#built)).
- Built: the layers' creatures, by seeing them, and out of the ledger.
- Notes and knowledge going to friends nearby, with multiplayer.
- Milestone: A player can look up what they have met, and never has to.

## Phase 7 – Artifacts & Crafting
- Built: the kept artifacts, utility and augments, visible on the player and growing into the body ([`artifacts.md`](artifacts.md#built)), and the ones for a fight ([`artifacts.md`](artifacts.md#for-a-fight)). Which button does what: [`controls.md`](controls.md).
- The obstacles they open, so each find opens more of the abyss.
- Simple crafting. It never depends on the knowledge book.
- Milestone: Artifacts are findable, usable and sellable, visibly change the character, and gate progress through the layers.

## Phase 8 – Ecology & Wildlife
- Built: fighting with every weapon, bow and throwing among them, that goes the way the mouse does and hurts by what it is and where it lands, on people and creatures alike ([`fighting.md`](fighting.md#built)). Armor for the player: quilted coat, boiled hide, iron plates. People who fight with sense: they use ledges, go for the light, get behind you, call for help and give up. Left: artifacts for it, hostile delvers ([list](fighting.md#to-be-built)).
- Each layer's ecology from the ecology workshop: species with fixed layer ranges, what they eat, where they live and how they fit their layer.
- Built: the Edge and the Forest Depths, each creature with its own ways, tells to learn, and more than one answer; the senses and the machinery ([`../engine/creatures.md`](../engine/creatures.md)).
- Built: the 29 creatures below the forest, from the Hanging Gardens to the Boiler, among them the Risers, Sweeps and Knockers that belong to the whole shaft. They eat, fear and follow each other whether anybody is there or not ([`ecology.md`](ecology.md#below-the-forest)).
- Built: day and night, on every layer; lamps, torches and whatever else is carried; the town's day and night shifts; how the surface's animals and the guards take to the dark and to a light ([`ecology.md`](ecology.md#night-and-light)).
- Built: hunters that come to a noise or a light or follow a trail, animals that hide from them, going softly, and fights a player can win ([`ecology.md`](ecology.md#going-softly-and-fighting)).
- Built: the Old One carries a real wood and pushes the rafts in its way aside, and drags the water along, with whoever swims beside or behind it. Left: that it moves the shallows.
- Built: what creatures are useful for: routes they make or show, backs to ride on, a knuckle pick and blades of shed glass ([list](ecology.md#what-you-can-do-with-them)).
- Milestone: Every layer feels inhabited, and knowing its creatures matters more than fighting them.

## Phase 9 – Diegetic UI & Polish
- In-world UI that appears only with the right items ([`inventory_and_ui.md`](inventory_and_ui.md#conditional-ui)).
- Particles, sound and layer-specific atmosphere.
- Milestone: The game feels alive with minimal traditional HUD.

## Phase 10 – Multiplayer
The steps, what is sent and what isn't, and what to get right before then: [`multiplayer.md`](multiplayer.md).
- Networking for a shared world (one player hosts).
- Sync voxel changes, player positions, inventory visuals, corpses, creature states and the leader's store.
- Going down and being revived, and sharing knowledge when close together ([`modes_and_death.md`](modes_and_death.md)).
- Client-side prediction and lag compensation.
- Milestone: Up to 8 players explore the same abyss together with everything synchronized.

## Later
- **Running the town (a far reach, and only maybe).** A way to play where the town's prosperity is the goal: supply lines from bases up to the town, managing what comes in and goes out, and in the end killing the leader and taking his place, after which it is more of a town builder. Until then, one thing keeps the door open: the leader is a post that someone holds, not one fixed person.
- Meta progression: persistent village upgrades and shared maps.
- Audio: the system is built and plays placeholders for the layers, the air, water, the player, the town, the ropeway and the lifts ([`../engine/sound.md`](../engine/sound.md)). Left: the real sounds, bag rustle, blasts and rubble, and sounds in earnest for the creatures, which have placeholders.
- Saving everything: world state, corpses, edits, the store, meta progression.
- Controls: contextual hooking, climbing and gliding, accessibility options.
- Performance: LOD for creatures, memory for deep descents ([`../engine/performance.md`](../engine/performance.md#open-work)).
- A dev-only cheat menu and test scenes per system.
- The Comb, a later layer or side branch that rebuilds what you dig ([`lore.md`](lore.md#the-layers)); it runs on the regrowth system.
## Development rules
- No networking before Phase 10, but new features follow the [rules that keep it possible](multiplayer.md#rules-until-then).
- Every new feature must be visible on the player model or in the world itself.
- Keep a simple test scene for the current phase so you can iterate quickly.
