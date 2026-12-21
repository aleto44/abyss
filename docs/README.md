# Abyss docs

Start here. Commands and controls are in the [project README](../README.md).

| Folder | Document | What it covers |
|---|---|---|
| `game/` | [`concept.md`](game/concept.md) | The game's pillars (survival over fighting, progression through artifacts, knowledge as a mechanic), the world, the loop, death |
| | [`lore.md`](game/lore.md) | The core, the planned layers to −12,900 and how they connect, where artifacts come from, the village and its leader |
| | [`roadmap.md`](game/roadmap.md) | Where we are, the design workshops still open, and the phases in build order |
| | [`destruction_and_regrowth.md`](game/destruction_and_regrowth.md) | Breaking the world, and each layer growing back over damage, shelters and lost gear |
| | [`inventory_and_ui.md`](game/inventory_and_ui.md) | Physical backpack inventory, encumbrance, diegetic UI |
| `engine/` | [`architecture.md`](engine/architecture.md) | How the engine works: frame, packages, data formats, streaming, rendering, distant terrain, player, rules |
| | [`world_generation.md`](engine/world_generation.md) | The generators: one per layer, what each builds, writing a new one |
| | [`water.md`](engine/water.md) | Sea, still water, brine and falling water, the pit's waterfalls, and the plan for water that moves |
| | [`air.md`](engine/air.md) | The world's clock, the breath's cycle and the wind |
| | [`performance.md`](engine/performance.md) | Measured numbers, what the engine refactor fixed, open performance work |
| | [`checking.md`](engine/checking.md) | Tests, benchmarks, terrain slices, headless picture and pop-in checks, and which run where |

Game documents are design intent: little of them is built yet. Engine documents describe the
code as it is; update them in the same change as the code.
