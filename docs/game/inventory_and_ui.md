# Inventory and UI

Design intent; what is built is in [`roadmap.md`](roadmap.md). The bag's rules are Alex's decisions of 2026-12-22 and replace
the earlier ones about weight. Drawn, with a bag to try, under "The bag" in [`mockups/delver.html`](mockups/delver.html).

## Principles

- **Minimal HUD.** Information lives in the world, on the player model or in brief contextual
  cues, not in overlays.
- **The player is the UI.** What is worn, held and hooked on is visible on the character.
- **UI is earned.** On-screen elements appear only when the player carries the item that
  provides them, which ties UI to exploration and knowledge.
- **Perspective**: the player model must be visible (third person, or mirrors and reflections).
- Optional accessibility settings (colour-blind modes, scaling) stay out of the way.

## The bag: decided

- **Room is the only limit.** The bag is a grid of slots, as in DayZ. Every item takes up a block of slots of its own size, and
  bigger things take more. If it fits, it goes in.
- **Nothing has a weight you have to think about.** No carrying limit, no slowing down, no tiredness from a load.
- **The story's reason:** it is a delver's relic bag, and every delver is given one at the start. What is inside weighs nothing
  ([`lore.md`](lore.md#what-every-delver-is-given)).
- **Building material has a pouch of its own** and takes no slots ([`bases.md`](bases.md#the-material-pouch)).
- **NPC delvers have the same bag,** with the same slots and real things in it.

So the question on the way up is what to leave behind, not how slowly to walk.

## The bag: proposed details

- **Size:** 8 slots wide and 10 high to begin with. Whether a bigger one can be bought or found is open.
- **Items can be turned** a quarter round to fit, and moved about freely. Packing well is a small skill of its own.
- **Shapes are plain rectangles,** so what fits can be seen at a glance.
- **Small things of one kind share a slot,** up to a number.
- **The bag on the back swells** with how full it is. That is only looks.

| Size in slots | Such as |
|---|---|
| 1 x 1 | The Nail, a compass, chalk |
| 1 x 2 | Jar of Quiet, Rock-sight Lantern |
| 2 x 2 | Endless Rope, Upward Bucket |
| 1 x 4 | Joint Pick, Breath Anchor |
| 3 x 3 | A portable blood relic, a folded greatcoat |
| 3 x 6 | Half a Door |

## Worn, held and hooked

The screen shows the delver on one side, with a place for each thing worn, and the bag's grid on the other, as in the pictures Alex sent.

| Place | What goes there |
|---|---|
| Helmet | The delver's helmet. Always on ([`lore.md`](lore.md#what-every-delver-is-given)) |
| Over the helmet | Hood, hat, crest |
| Over the body | Coat, robe, mantle, plates: what hides augments, or doesn't ([`character_design.md`](character_design.md#worn-over-the-augments)) |
| Hands | What is being used |
| Hooks | Tools and utility artifacts hung on the outside: 2 to begin with, up to 6 |

- **Hooked things work from where they hang** (a hooked lantern lights the way) and take no room in the bag, but everyone can see
  them, and creatures and thieves can reach them.
- **Pockets (proposed):** as in DayZ, a coat may have a few slots of its own. A big coat then costs nothing to carry, and
  taking it off means emptying it.
- **Augments are not in the inventory.** They are body, and can't be taken off.

## What is hurt shows on the delver

The delver on this screen shows which parts of the body are hurt or broken, with a few words beside each, and needs no item for it: you would know if
your own arm was broken. What the states are and what they do is in [`injuries.md`](injuries.md).

## Things in the world

- **Anything lying about can be picked up and looked at:** things on tables, shelves and stalls, and what is in crates. Looking at
  one turns it in the hands before it is packed.
- **Dropped items** stay in the world where they fell.
- **On death,** in both modes, everything in the bag, in the hands and on the hooks stays with the body. Going back for it means having room for it.

## Conditional UI

UI elements appear only while the player carries what provides them, and fade in and out
with relevance (a depth reading only while it changes):

| Item | Unlocks |
|---|---|
| Depth meter | A small depth reading |
| Compass artifact | A direction indicator aligned with the world |
| Map relic | A minimap of explored areas only |
| Health monitor | The same red on the hurt parts without opening the bag, and on your friends |
| Knowledge book | A book to page through, once there is something in it ([`knowledge.md`](knowledge.md)) |

When shown, elements are diegetic: projections from the artifact or markings on items, with a
subtle sound or particle effect when one unlocks. In co-op, a shared element (group health)
appears for everyone if one player carries its item.

The map of places to come back at ([`modes_and_death.md`](modes_and_death.md#choosing-where)) is the exception: everyone sees it when they die.

## Open

- The bag's size, and whether it can grow.
- Pockets in worn things, and how many.
- How many small things share a slot.
