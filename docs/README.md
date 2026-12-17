# Abyss docs

Start here. Commands and controls are in the [project README](../README.md).

| Folder | Document | What it covers |
|---|---|---|
| `game/` | [`concept.md`](game/concept.md) | The game: layers, knowledge as progression, permadeath, no ascent curse |
| | [`lore.md`](game/lore.md) | The core, the planned layers to −10,000 and how they connect, where artifacts come from, the village and its leader |
| | [`roadmap.md`](game/roadmap.md) | Gameplay phases in build order, and where we are |
| | [`inventory_and_ui.md`](game/inventory_and_ui.md) | Physical backpack inventory, encumbrance, diegetic UI |
| | [`creatures.md`](game/creatures.md) | Layer-locked wildlife and their behaviour states |
| `engine/` | [`architecture.md`](engine/architecture.md) | How the engine works: frame, packages, data formats, streaming, rendering, distant terrain, player, rules |
| | [`world_generation.md`](engine/world_generation.md) | The generators: one per layer, the island, the generic lower layers, writing a new one |
| | [`water.md`](engine/water.md) | Sea, still and falling water, the pit's waterfalls, and the plan for the rest |
| | [`performance.md`](engine/performance.md) | Measured numbers, what the engine refactor fixed, open performance work |
| | [`checking.md`](engine/checking.md) | Tests, benchmarks, terrain slices and headless picture checks, and which run where |

Game documents are design intent: little of them is built yet. Engine documents describe the
code as it is; update them in the same change as the code.
