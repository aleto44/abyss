# Inventory and UI

Design intent; nothing here is built yet (roadmap Phases 3 and 8).

## Principles

- **Minimal HUD.** Information lives in the world, on the player model or in brief contextual
  cues, not in overlays.
- **The player is the UI.** The backpack, its contents and anything hooked on are visible on
  the character and change how it moves.
- **UI is earned.** On-screen elements appear only when the player carries the item that
  provides them, which ties UI to exploration and knowledge.
- **Perspective**: the player model must be visible (third person, or mirrors and reflections).
- Optional accessibility settings (colour-blind modes, scaling) stay out of the way.

## Inventory

- **Volume and weight, no grid.** The backpack has a volume capacity (50–200 units) and a
  weight capacity (50–150 kg) that grow with bag upgrades. Items have a size and a weight.
- **Physical items.** Every storable item has an inventory model with a hitbox. Holding a key
  to inspect the bag lays its items out around the player, where they can be picked,
  rearranged or dropped by pointing at them. Similar items merge into one bundle model.
- **Dropped items** become persistent piles in the world.

### Encumbrance

| Load | Effect |
|---|---|
| Light (< 50%) | +10% speed, less noise, upright posture and quick steps |
| Balanced (50–80%) | No effect; the bag looks comfortably full |
| Overburdened (> 80%) | −20 to −50% speed, +50% stamina on climbs, hunched posture and a wobbling bag; staying overburdened causes fatigue (slow health drain, cured by resting at a camp) |

- Encumbrance drains stamina on climbs and runs and raises fall damage.
- During an ascent, an overburdened load strengthens the curse (around +25%), pushing the player
  to drop items or rest on ledges.
- Terrain matters: wind in sky layers sways a heavy bag; in ocean layers light loads float and
  heavy ones drag.

### The bag on the player model

- The backpack's size and shape follow its contents and upgrades: a small pouch for light
  loads, a bulging rucksack when heavy.
- **Protruding items**: long items (poles, sticks) stick out. They can snag in narrow caves
  (slower, may break) but allow quick draws and swipe attacks.
- **Hooks**: carabiners and straps hang tools, lights or sub-bags outside the bag. Start with 2
  hook slots, up to 6, each with a size limit. Hooked items sway with movement and can unbalance
  the player on steep ground. They work while hooked (a hooked light orb lights the
  surroundings from where it hangs) but are exposed: creatures can damage or steal them, and
  they rust in water unless waterproofed.
- **Synergies**: a glider hooked to a pole allows pole-vault glides; too many hooked items add
  noise and visibility. Artifacts such as a "Weight Balancer" can make a load count as light.

### Bags, camps and death

- Bags are crafted from abyss materials (deeper hides for waterproofing, relics for weight
  reduction) and upgraded with straps, hooks and reinforced seams (−20 to −40% encumbrance
  penalty).
- Packing techniques learned through the journal reduce volume (compressing blocks into bundles,
  about −30%).
- **Camps**: craft a temporary shelter to reorganise without curse risk and rest (double stamina
  regeneration). A visible bag attracts scavengers. In co-op, players trade hooked items there.
- **On death** the bag drops as a persistent object with its protruding items. Carrying a
  recovered bag stacks its load on top of your own.

## Conditional UI

UI elements appear only while the player carries what provides them, and fade in and out
with relevance (curse warnings only while ascending):

| Item | Unlocks |
|---|---|
| Depth meter | A small depth reading |
| Compass artifact | A direction indicator aligned with the world |
| Map relic | A minimap of explored areas only |
| Health monitor | Health shown as a glow on the player model |
| Knowledge journal | A book interface, once there are observations in it |

When shown, elements are diegetic: projections from the artifact or markings on items, with a
subtle sound or particle effect when one unlocks. In co-op, a shared element (group health)
appears for everyone if one player carries its item.

## Balance notes

- Shallow layers have common items and forgiving loads that teach the system; deep layers
  demand optimised loads.
- Heavy loads bring home more artifacts per run but risk failed ascents.
- Bag morphing and hanging items use cheap skeletal animation, so they cost little frame time.
