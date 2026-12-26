# Inventory and UI

Design intent (roadmap Phases 3 and 9). What of it is built is in [Built](#built). The bag's rules are Alex's decisions of 2026-12-22 and replace
the earlier ones about weight. Drawn, with a bag to try, under "The bag" in [`mockups/delver.html`](mockups/delver.html).

## Principles

- **Minimal HUD.** Information lives in the world, on the player model or in brief contextual
  cues, not in overlays.
- **The player is the UI.** What is worn, held and hooked on is visible on the character.
- **UI is earned.** On-screen elements appear only when the player carries the item that
  provides them, which ties UI to exploration and knowledge.
- **Perspective**: the player model must be visible (third person, or mirrors and reflections).
- **Readable from a chair.** What is written goes by the height of the window, not by a number of pixels, and can be made bigger or smaller in the settings.
- Optional accessibility settings (colour-blind modes, scaling) stay out of the way.

## The shelf of worlds

What the game opens with, since 2026-12-24: a shelf in lamplight. On the left stands *New World*, with ink and a quill beside it; on the right the worlds lie piled up, a book each with its name on the spine, the latest on top and the settings at the very bottom. When a pile gets too high the next begins to its right. A book taken from under others lets them down. A delver's helmet and a lantern stand beside
them. The settings are a book too.

- **Take a book down** (click it) and it opens in your hands. It says what the world is called, how old it is, who is down there now, how many before them are dead, what death takes there, how many it was made for and which abyss it is. On the right: *Go down*, *put it back*, or *tear it up*.
- **Another name:** click the name and write.
- **Tearing it up** asks once and says what goes: all of it, for good.
- **New World** asks what the world is called and which abyss it is. A number is that seed, a word stands for one, and nothing at all leaves it to chance. It asks how many of you will go down: *just me*, *a few* (two to four) or *a bunch* (five to eight), which says how much there is to find
  ([`artifacts.md`](artifacts.md#built)) and can't be changed later. Then it asks what death takes ([`modes_and_death.md`](modes_and_death.md#the-modes)); the first answer to both is already ringed.
  Nothing has to be written: *Go down* works at once.
- **The settings** are a plain book in canvas with iron bands, at the bottom of the first pile. Three tabs stand out over its right page. *Graphics* is what you hear (three volumes, silence), how fast the mouse turns you, and what you see (how far there is full detail, field of view, full screen, vsync, smooth edges, shadows, glow, plants). *UI* is how big things are on the screen: *UI size* for the bag, what is laid out beside it and what is written at the foot of the screen, *Conversation text size* for talking and for what people call out over their heads; under each is a line written about as big as it will be.
  *Key Bindings* (or the wheel, or the arrows) is what every key does: click one and press another key or a button of the mouse. If that was for something else, the two change places, and it says so. *Restore Defaults* brings the usual keys back.
  **Rolling** says *Space twice*: the key one jumps with, pressed twice, whichever that is. Give it a key of its own and one press of that rolls, and jumping twice no longer does; press the jumping key for it and it is twice again.
- **In a world, Esc opens that world's own book**, bound as it is on the shelf, held in both hands. It isn't the journal. Its tabs are *The story* on the left, and on the right, always, *Graphics*, *UI* and *Key Bindings*: the same pages as in the settings on the shelf.
  *Put the story back on the shelf* leaves, saved. *Keep playing*, Esc or a click past the book closes it. The world goes on while it is open, and one can walk with it.
  Whoever is dead can open it too: then there are no hands, and all behind it is black.
  **Pause the world** has everything stand still, silently. All of the screen goes a little grey but for *Unpause*, and nothing else can be clicked or pressed, Esc neither, until that is. It is for playing alone; when others can be in the same world, it has to go.
- **The world from before** there was a shelf stands first, as "The first way down".

## The bag: decided

- **Room is the only limit.** The bag is a grid of slots, as in DayZ. Every item takes up a block of slots of its own size, and
  bigger things take more. If it fits, it goes in.
- **Nothing has a weight you have to think about.** No carrying limit, no slowing down, no tiredness from a load.
- **The story's reason:** it is a delver's relic bag, and every delver is given one at the start. What is inside weighs nothing
  ([`lore.md`](lore.md#what-every-delver-is-given)). Until they take it they have none ([`first_minutes.md`](first_minutes.md#the-bag-and-the-blood)).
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
| 3 x 3 | A portable blood relic, a folded greatcoat, boiled hide |
| 4 x 3 | A quilted coat |
| 4 x 4 | Iron plates |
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

## Built

Since 2026-12-22. Your hands hold one thing; the rest is in the bag or on two hooks outside it.

- **A grid of slots.** The bag is 8 slots wide and 10 high, 14 with a Hollow Chest. Each thing takes a block of its own size (a nail 1 × 1, a coil of rope 3 × 3, a crate 5 × 5) and may lie
  turned. Small things lie in stacks, with their number: 20 arrows, 10 letters, quills, candles or apples, 5 dressings, loaves, cheeses or small finds, 3 bottles or fish. What is stolen doesn't stack with what isn't. Nothing weighs anything and no load slows you down: what finds a place goes in. Money has a purse of its own.
  The pack on your back is as big as what is in it, and what hangs on the hooks is seen there.
- **Laying it out.** Tab opens the bag in the air round you: its slots on your right, your hands, the two hooks and the places for clothes on your left, both turned in towards you. They stand upright in the
  world as you do and trail a little behind when you move. In third person you stand between them, but where you are low on the screen or out of sight (a wall right behind the camera) they hang over you, near the middle of the screen and all on it (`Hang.keep`); through your own eyes a small one of you does. What a shop has hangs on your right, a chest on your left. The view stays
  as it is, first person or third, and the mouse is a pointer. You can walk and jump meanwhile, but not look round until it is closed (Esc, Tab or E). The left button takes a thing up, all of its stack, and lays
  it down; dragging does the same. The right button takes half a stack, or lays down one of what the pointer carries; on a single thing it puts clothes on, hangs a tool or a utility artifact on a hook, or takes
  the thing in hand. R turns it. Over another thing the two change places. What can't lie where you let go of it goes back.
- **Dropping.** G drops what your hands hold; with the bag open, what the pointer carries or is on. So does letting go of a thing outside everything that is open.
- **Chests and pockets** open the same way, with your bag beside them, and close when you walk three blocks away. Shift and a click moves a thing straight across, as much of it as fits: into the bag, else onto
  a hook, else into empty hands. Taking something out of a chest that isn't yours is a theft once it is with you, not while the pointer only holds it over the chest.
- **Clothes.** One thing goes over the helmet (hood, wide hat, tall cowl, crest) and one over the body (greatcoat, robe, hide mantle, half cape, or [armor](fighting.md#armor): quilted coat, boiled hide, iron plates). They cover what has grown into you, which works all the same;
  what glows shows at the seams. The outfitter sells them, the finer ones one at a time.
- **No eating or drinking.** The helmet every delver wears sees to that. Bread is something people of the town want.
- **Everything is a thing.** What you drop or set down stays there, falls if the ground goes, and is saved. Loads too big for a bag (a
  crate, boards, a sack) are carried in both arms.
- **Looking closely.** Hold X to turn over what you hold.
- **Other people have the same.** What somebody carries is in their hands, and goes on the ground or to you when they lose it. In their pockets are some coins and
  what goes with their work.
- **What opens:** crates, barrels, shelves and chests, in every building; what lies on tables; the piles between the trades; the goods on the
  stalls. A chest you emptied has something in it again after three days, a table after one. Whose something is, is said when you look at it.
- **The knowledge book** is taken in both hands with J, a thing in the world like the open bag ([`knowledge.md`](knowledge.md#built)). It isn't a thing in the bag and can't be lost.
- **On screen** there is one line for what you look at and one for what your hands do, and what the town
  wants of you. How you are shows on the small delver when the bag is open ([`injuries.md`](injuries.md#built)). The Depth Meter's reading shows when you hold it or it hangs on a hook.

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
