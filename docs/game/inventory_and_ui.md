# Inventory and UI

Design intent (roadmap Phases 3 and 9). What of it is built is in [Built](#built).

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
- On a long climb an overburdened load wears the player out quickly, pushing them to drop items
  or rest on ledges.
- Terrain matters: the breath's wind in the Throat sways a heavy bag; in Oceania light loads
  float and heavy ones drag.

### The bag on the player model

- The backpack's size and shape follow its contents and upgrades: a small pouch for light
  loads, a bulging rucksack when heavy.
- **Protruding items**: long items (poles, sticks) stick out. They can snag in narrow caves
  (slower, may break) but are quick to draw.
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
- **Camps**: craft a temporary shelter to reorganise safely and rest (double stamina
  regeneration). A visible bag attracts scavengers. In co-op, players trade hooked items there.
- **On death** the bag drops as a persistent object with its protruding items. Carrying a
  recovered bag stacks its load on top of your own.

## Built

Since 2026-12-22. Your hands hold one thing; the rest is in the bag or on two hooks outside it.

- **A grid of slots.** The bag is 8 slots wide and 10 high, 14 with a Hollow Chest. Each thing takes a block of its own size (a nail 1 × 1, a coil of rope 3 × 3, a crate 5 × 5) and may lie
  turned. Small things lie in stacks, with their number: 20 arrows, 10 letters, quills, candles or apples, 5 dressings, loaves, cheeses or small finds, 3 bottles or fish. What is stolen doesn't stack with what isn't. Nothing weighs anything and no load slows you down: what finds a place goes in. Money has a purse of its own.
  The pack on your back is as big as what is in it, and what hangs on the hooks is seen there.
- **Laying it out.** Tab opens the bag in the air round you: its slots on your right, your hands, the two hooks and the places for clothes on your left, both turned in towards you. They stand upright in the
  world as you do and trail a little behind when you move. In third person you stand between them; through your own eyes a small one of you does. What a shop has hangs on your right, a chest on your left. The view stays
  as it is, first person or third, and the mouse is a pointer. You can walk and jump meanwhile, but not look round until it is closed (Esc, Tab or E). The left button takes a thing up, all of its stack, and lays
  it down; dragging does the same. The right button takes half a stack, or lays down one of what the pointer carries; on a single thing it puts clothes on, hangs a tool or a utility artifact on a hook, or takes
  the thing in hand. R turns it. Over another thing the two change places. What can't lie where you let go of it goes back.
- **Dropping.** G drops what your hands hold; with the bag open, what the pointer carries or is on. So does letting go of a thing outside everything that is open.
- **Chests and pockets** open the same way, with your bag beside them, and close when you walk three blocks away. Shift and a click moves a thing straight across, as much of it as fits: into the bag, else onto
  a hook, else into empty hands. Taking something out of a chest that isn't yours is a theft once it is with you, not while the pointer only holds it over the chest.
- **Clothes.** One thing goes over the helmet (hood, wide hat, tall cowl, crest) and one over the body (greatcoat, robe, hide mantle, half cape). They cover what has grown into you, which works all the same;
  what glows shows at the seams. The outfitter sells them, the finer ones one at a time.
- **No eating or drinking.** The helmet every delver wears sees to that. Bread is something people of the town want.
- **Everything is a thing.** What you drop or set down stays there, falls if the ground goes, and is saved. Loads too big for a bag (a
  crate, boards, a sack) are carried in both arms.
- **Looking closely.** Hold X to turn over what you hold.
- **Other people have the same.** What somebody carries is in their hands, and goes on the ground or to you when they lose it. In their pockets are some coins and
  what goes with their work.
- **What opens:** crates, barrels, shelves and chests, in every building; what lies on tables; the piles between the trades; the goods on the
  stalls. A chest you emptied has something in it again after three days, a table after one. Whose something is, is said when you look at it.
- **On screen** there is one line for what you look at and one for what your hands do, your health only when you are hurt, and what the town
  wants of you. The Depth Meter's reading shows when you hold it or it hangs on a hook.

Keys are in the [project README](../../README.md).

Not built: stamina, fatigue, things that stick out and snag, hooks beyond two, a pouch for building material, camps, things lost to water or creatures, taking the clothes off somebody else.

## Conditional UI

UI elements appear only while the player carries what provides them, and fade in and out
with relevance (a depth reading only while it changes):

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
