# Abyss docs

Start here. Commands and controls are in the [project README](../README.md).

| Folder | Document | What it covers |
|---|---|---|
| `game/` | [`concept.md`](game/concept.md) | What kind of game it is, its pillars (survival over fighting, progression through artifacts), the world, the loop, death |
| | [`lore.md`](game/lore.md) | The core, the planned layers to −12,900 and how they connect, where artifacts come from, the village and its leader |
| | [`roadmap.md`](game/roadmap.md) | Where we are, the design workshops still open, and the phases in build order |
| | [`modes_and_death.md`](game/modes_and_death.md) | The blood relic and coming back, the two modes and what death takes in each, reviving a friend, sharing knowledge |
| | [`first_minutes.md`](game/first_minutes.md) | How a delver begins: the helmet, who puts it on you, what they tell, and how they take it if you walk out |
| | [`multiplayer.md`](game/multiplayer.md) | The multiplayer roadmap: what the host decides, what the code needs first, the order to build it |
| | [`artifacts.md`](game/artifacts.md) | How artifacts are marked (blue for pros and cons, rarity otherwise), how one becomes known, which are in the game, and what was cut ([drawn, to mark keep or cut](game/mockups/artifacts.html)) |
| | [`controls.md`](game/controls.md) | Which button does what with each artifact, written by the game's own code |
| | [`tools.md`](game/tools.md) | Ordinary gear, which is not artifacts: the first tools and what each does, and what you tie to an arrow |
| | [`character_design.md`](game/character_design.md) | How the player, creatures, people and buildings look, and how augments grow into the body ([mockups](game/mockups/delver.html)) |
| | [`mockups/sound.html`](game/mockups/sound.html) | Sound design, a page to listen to: every sound in the game and what Alex thinks of it, what still needs one, and what is decided about sound |
| | [`ecology.md`](game/ecology.md) | What lives on each layer, what feeds it, what it tells a player, hunting and fighting, and the shelters people built there (built down to the Boiler; every creature drawn, [to mark keep or cut](game/mockups/mobs.html)) |
| | [`shelters.md`](game/shelters.md) | The ten shelters below as they were built, and the abandoned places: who left them, what became of them, what is found, how often |
| | [`keepers.md`](game/keepers.md) | Who keeps the shelters, the town's two base camps, the keepers' blood relics, who the older people were, and delvers' fires, as built |
| | [`town.md`](game/town.md) | The town and the port: what stands where and why, the people, talking and trading, crime and guards, rebuilding |
| | [`destruction_and_regrowth.md`](game/destruction_and_regrowth.md) | Breaking the world, and each layer growing back over damage, shelters and lost gear |
| | [`knowledge.md`](game/knowledge.md) | The knowledge book: an encyclopedia of artifacts, tools, creatures and layers that nothing in the game requires |
| | [`fighting.md`](game/fighting.md) | How a fight works: blows, shoving, rolling, and what a hit does by where, with what and how hard ([drawn](game/mockups/fight.html)) |
| | [`delvers.md`](game/delvers.md) | Other delvers below: hostile or not, meeting them, and reputation (built, but for a few proposals) |
| | [`injuries.md`](game/injuries.md) | What hurts a player, how the bag screen shows where, and getting well |
| | [`economy.md`](game/economy.md) | Coins, selling relics at the hall or to the smuggler at the port, and what money buys |
| | [`balance.md`](game/balance.md) | Tuning prices, how many artifacts there are, how rare and where: the simulator in `balance/`, the goals, and what it says |
| | [`bases.md`](game/bases.md) | What a base is for, and building one by stretching a frame over the rock and filling it |
| | [`inventory_and_ui.md`](game/inventory_and_ui.md) | The shelf of worlds the game opens with, the relic bag and its slots, what is worn and hooked on, diegetic UI |
| `docs/` | [`media_collections.md`](media_collections.md) | When pictures and clips were last gathered from the sessions, and up to what time |
| `engine/` | [`architecture.md`](engine/architecture.md) | How the engine works: frame, packages, data formats, streaming, rendering, distant terrain, player, rules |
| | [`world_generation.md`](engine/world_generation.md) | The generators: one per layer, what each builds, writing a new one |
| | [`water.md`](engine/water.md) | Sea, still water, brine and falling water, the pit's waterfalls, and the plan for water that moves |
| | [`air.md`](engine/air.md) | The world's clock, the breath's cycle and the wind |
| | [`light.md`](engine/light.md) | The time of day, sun and moon, lamps and lights that move, how anything asks how lit a place is |
| | [`creatures.md`](engine/creatures.md) | What lives in the abyss: homes, senses, who eats whom, moving, what is saved, adding another |
| | [`adding.md`](engine/adding.md) | Checklists: what a new creature, a new weapon or a new artifact has to say to be like all the others |
| | [`sound.md`](engine/sound.md) | What plays when, hearing a sound by name, putting a file in a placeholder's place, how it is mixed |
| | [`regrowth.md`](engine/regrowth.md) | Edits, the save file, and the world growing back over what was changed |
| | [`performance.md`](engine/performance.md) | Measured numbers, what the engine refactor fixed, open performance work |
| | [`checking.md`](engine/checking.md) | Tests, benchmarks, terrain slices, headless picture and pop-in checks, and which run where |

Game documents are design intent; each says what of it is built. Engine documents describe the
code as it is; update them in the same change as the code.
