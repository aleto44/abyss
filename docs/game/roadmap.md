# Roadmap

Phases in dependency order: each builds on the one before. The game it builds toward is in
[`concept.md`](concept.md). Engine work behind Phases 0–2 is recorded in
[`../engine/performance.md`](../engine/performance.md).

## Where we are (2026-12-22)

| Phase | State |
|---|---|
| 0 Foundation | Done: eleven layers down to the core at −12,900, each with its own hand-shaped generator, streaming, bench spots and capture views; edits saved and grown back over; the town and port with their people, supply chains, ropeway, stations and ships, on any seed ([`town.md`](town.md)). Left: the leader and his hall's inside, artifact placement (being built) |
| 1 Rendering | Done: greedy meshing, per-layer haze and light, frustum and cave culling, distant terrain to 8 km, the shaft's light, glow and veil, caves dark by how closed in they are, glowing lava and core. Left: shadows |
| 2 Player | Done: movement, collision, stepping up single blocks, gravity for the player and models, flying (double tap Space), head bob, a third-person view with a stand-in figure, mining and placing. Left: fall damage (landing speed is already recorded) |
| Design workshops | Settled: destruction and regrowth, characters and models, what death takes and how you come back ([`modes_and_death.md`](modes_and_death.md)), the bag ([`inventory_and_ui.md`](inventory_and_ui.md)), no eating or drinking, bases ([`bases.md`](bases.md)), money and trade ([`economy.md`](economy.md)), pace ([`concept.md`](concept.md#how-long-things-take)), the knowledge book ([`knowledge.md`](knowledge.md)). Started: artifacts, ecology, the town. Not started: the bottom |
| 3 onward | Being built since 2026-12-22, in its own worktree: artifacts and tools as items in the world, the player's and delvers' models, the bag, talking and trading, guards and a town that answers to crime, rebuilding |

## Design workshops

Open questions to settle, in conversation, before the phases that depend on them. Each ends in a
design doc (or a section of one) in `docs/game/`.

| Workshop | Questions | Feeds |
|---|---|---|
| **Artifacts and balancing** (started, [`artifacts.md`](artifacts.md): marking and knowledge settled) | The artifact list per layer and rarity; which ones open which obstacles (the gates between layers, the heat at the bottom); utility artifacts vs augments and what augments cost the body; how fast a player should get from one layer to the next, first time and with the right finds; what selling one is worth against keeping it | Phases 0 (placement), 4, 7 |
| **Ecology and creatures** (started, [`ecology.md`](ecology.md): proposals for every layer) | For each layer: what lives there, what it eats, what eats it, how it fits that layer's one impossible thing (the lore's layer table already names some life); which creatures are harmless, useful or dangerous, and how a player avoids or uses them rather than fights them | Phase 8 |
| **Survival** (mostly settled 2026-12-22) | No food, no water, no weight: the helmet and the bag take care of them ([`lore.md`](lore.md#what-every-delver-is-given)). What hurts, and that the bag screen shows where: [`injuries.md`](injuries.md), the rest of it proposed. Left open: how far a fall has to be, how long rest takes | Phases 2, 3 |
| **Bases** (settled 2026-12-22, [`bases.md`](bases.md)) | Left open: how much the pouch holds, who can get in, what resting does; whether stretching beams feels right, which only a test can tell | Phase 3 |
| **Pace** (settled 2026-12-22, [`concept.md`](concept.md#how-long-things-take)) | Left open: tuning regrowth, a relic's rooting, augments growing in and prices to it | All |
| **The bottom** | What happens at the core, and what a player does afterwards | Phase 7 on |
| **Knowledge** (settled 2026-12-22, [`knowledge.md`](knowledge.md)) | An encyclopedia, not a mechanic, with room for players' own notes. Left open: how long a note may be, and whether people's tips go in it | Phases 6, 8 |
| **Destruction and regrowth** (settled 2026-12-21, [`destruction_and_regrowth.md`](destruction_and_regrowth.md)) | Left open: regrowth speeds (to be tuned against a trip of about an hour), each creature's reaction to destruction, what destructive artifacts cost | Phases 0 (regrowth), 6, 7 |
| **Characters and models** (settled 2026-12-21, [`character_design.md`](character_design.md); helmet and worn things added 2026-12-22) | Left open: how long augments take to grow in, cost at 1/48 block | Phases 2, 3, 7, 8 |
| **The town and structures** (started, [`town.md`](town.md): layout and buildings proposed on the real terrain) | The town and port are built on any seed ([rules](town.md#on-any-seed)), with a path and a hand-worked ropeway between them, stations down to the first ledges, a timber trade from the woods to the port, young delvers on the ledges, ships and animals; next talking and trading; which shelters stand in the abyss and how a player uses them; names | Phases 0, 4 |
| **The village economy** (mostly settled 2026-12-22, [`economy.md`](economy.md)) | Left open: what things cost, whether anyone buys a "?", what the leader does if you cheat him | Phase 4 |

## Phase 0 – Foundation (what's left)
- The leader's throne room and the larger room behind it, in the town hall that stands ([`lore.md`](lore.md#the-village)). The rest of the town and the port are built.
- Things that change over time: the breath's clock and the wind are built ([`../engine/air.md`](../engine/air.md)), and so are the tide, the whirlpool slackening before an eruption, the eruption's steam and geyser, swimming and water that flows where the player digs ([`../engine/water.md`](../engine/water.md)). The eruption pushes the player, but doesn't harm anything yet.
- Artifact placement, from the artifacts workshop.
- Persistence: the seed, the world's age, the player's place and every edit are saved ([`../engine/regrowth.md`](../engine/regrowth.md)). Left: important objects, once there are any.
- Regrowth: each layer growing back over edited cells and burying what lies there, worked out from elapsed world time when a chunk loads ([`destruction_and_regrowth.md`](destruction_and_regrowth.md)). Built, with the five destructive powers behind `/power` ([`../engine/regrowth.md`](../engine/regrowth.md)). Left: tuning the speeds, and burying real gear and corpses once there are any.

## Phase 1 – Rendering (what's left)
- Shadows in the shaft's light.

## Phase 2 – Player (what's left)
- Fall damage, and injuries by part of the body, shown on the bag screen ([`injuries.md`](injuries.md)).

## Phase 3 – Inventory & Survival
- The relic bag: a grid of slots that bigger things take more of, no weight, and a place for each thing worn ([`inventory_and_ui.md`](inventory_and_ui.md)).
- Things worn over the augments, and tools and utility artifacts hooked on the outside, on the player model.
- The start of the game: being given the helmet and the bag, and what they do.
- Bases ([`bases.md`](bases.md)): first a test of stretching beams, filling gaps and opening a door, on real terrain. Then the material pouch, storage, things on show, and layers growing over them.
- Milestone: A delver who comes up with a full bag and has had to choose what to leave behind.

## Phase 4 – The Village, the Leader & the Town Hall Store
- The leader in the town hall: the grotesque figure on the throne, his body going back through the wall, his piles of artifacts and his servants. He is the village's centre and the only lawful buyer.
- Coins, and selling at the town hall. What is sold is gone.
- The smuggler at the port, who pays more, the hidden trust a party builds with them, and their contact at the ropeway ([`economy.md`](economy.md)).
- The store, run at the town hall from the leader's own stores: standard equipment, building materials, clothing, and a few common, rare and epic relics. Stock is finite and changes from day to day.
- Prices and what the store carries come from the village economy workshop.
- Milestone: A delver can come up with a find, sell it to the leader, and spend the money in his store on gear for the next trip.

## Phase 5 – Death, Corpses & Respawn
- The two modes, what death takes in each, and a persistent corpse ([`modes_and_death.md`](modes_and_death.md)).
- The blood relic in the town, its place in the start of the game, and portable ones for camps ([`modes_and_death.md`](modes_and_death.md#the-blood-relic)).
- Being made again, seen voxel by voxel, and the map to choose where, dark wherever that player hasn't been.
- One relic shared by a group: giving it blood while a friend holds it, taking root, and going back to sleep when it is picked up.
- Going back for the corpse's gear.
- Hard: a new delver in the same world, who can fetch the old one's things and knowledge book.
- Milestone: Die deep, wake at a camp of your own, and fetch your things.

## Phase 6 – The Knowledge Book
- The book: artifacts and tools with name, effect and rarity, and a section for each layer with its creatures and hints ([`knowledge.md`](knowledge.md)).
- Players' own notes, synced with the rest of what they know.
- Noticing what a player has seen and witnessed, so that entries and notes appear.
- Milestone: A player can look up what they have met, and never has to.

## Phase 7 – Artifacts & Crafting
- The artifacts from the artifacts workshop, utility artifacts and augments, visible on the player: augments grow into the body and into each other ([`character_design.md`](character_design.md)).
- The obstacles they open, so each find opens more of the abyss.
- Simple crafting. It never depends on the knowledge book.
- Milestone: Artifacts are findable, usable and sellable, visibly change the character, and gate progress through the layers.

## Phase 8 – Ecology & Wildlife
- Each layer's ecology from the ecology workshop: species with fixed layer ranges, what they eat, where they live and how they fit their layer.
- A state machine per creature (idle, alert, aggressive, pacified), with visual tells and behaviour a player can learn, so most encounters can be avoided, used or calmed; fighting is possible but costly.
- What creatures are useful for: materials, routes they make or reveal.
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
- Audio: diegetic sounds, layer ambience, bag rustle, creature tells.
- Saving everything: world state, corpses, edits, the store, meta progression.
- Controls: contextual hooking, climbing and gliding, accessibility options.
- Performance: LOD for creatures, memory for deep descents ([`../engine/performance.md`](../engine/performance.md#open-work)).
- A dev-only cheat menu and test scenes per system.
- The Comb, a later layer or side branch that rebuilds what you dig ([`lore.md`](lore.md#the-layers)); it runs on the regrowth system.
## Development rules
- No networking before Phase 10, but new features follow the [rules that keep it possible](multiplayer.md#rules-until-then).
- Every new feature must be visible on the player model or in the world itself.
- Keep a simple test scene for the current phase so you can iterate quickly.
