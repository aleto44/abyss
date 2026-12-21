# Character and model design

How the player, creatures, people, items and buildings look, and how artifacts change the player's
body. Design intent from the 2026-12-21 workshop: none of it is built (today's player is a 16-cube
stand-in, `Models.delverBody`). Pictures: [`mockups/delver.html`](mockups/delver.html), a page of
voxel models you can turn, with a builder for trying augments together. Open it in a browser.

## Decided

| Question | Decision |
|---|---|
| Voxel size | 1/48 block for characters: the delver is 87 voxels tall |
| Can an augment come out? | No. An augment is permanent for that character's life |
| How many can one body take? | No limit for now |
| What makes an augment grow? | Time worn, nothing else |
| Synergies | Discovered by the player, not listed up front |
| The delver's face | Always hidden: hood, goggles, scarf mask |
| Tools and augments | Stay apart: a tool never changes the body, or reacts to what has grown into it |
| Where artifacts come from | Anything, anywhere: no artifact has to belong to a creature or a layer |

## The look

It must not look like Minecraft. The rules that keep it from doing so:

- **Everything is voxels**, effects included: sparks, steam, drips and motes are tiny cubes.
- **Rounded solids, not boxes.** Bodies are tapered capsules and ellipsoids cut into voxels, at
  about 6.5 heads tall. No box limbs, no square head.
- **Silhouette first.** Hood peak, pack and bedroll, long coat: a delver reads as a shape at a
  distance, before any colour. A fully grown augment changes that shape.
- **Flat colour, no textures.** Light and ambient occlusion per voxel do the rest.
- **Ordinary gear never glows.** Glow and see-through material belong to artifacts, so you can
  read what someone carries from across a cavern.

**Voxel sizes** are never mixed inside one object:

| Size | For |
|---|---|
| 1 block | Terrain |
| 1/4 block (fine blocks, built) | Buildings, plants, large props |
| 1/16 block | Creatures too big for the size below |
| 1/48 block | People, most creatures, items, tools |

A `FineModel` holds up to 252 cubes along an axis, so a 1/48 model can be 5.25 blocks long and a
1/16 one 15.75.

## Augments

An augment joins the body and grows into it for as long as it is worn.

- **Growth is gradual.** Every voxel of an augment has a growth value from 0 to 1, and the body
  shows the ones below the augment's current growth. It changes a few voxels at a time, not in
  stages.
- **It is permanent.** Putting one on is a decision for the rest of that character's life, so
  one with pros and cons is always marked blue ([`artifacts.md`](artifacts.md)). Wearing an unknown
  one is a gamble the player takes knowingly. A body becomes the record of its run, and losing
  that body is what resets it: in every mode but Casual, death takes the augments for good
  ([`modes_and_death.md`](modes_and_death.md)).
- **There is no limit**, so the cost of taking many is what you turn into. The village leader is
  where that road ends.
- **It shows in first person** too: the hands and forearms are drawn, changed.

## Synergies

When two augments in one body have both grown far enough, they grow into each other: the places
they meet change material, gain parts or start an effect, and usually unlock something neither
does alone. The game never lists the pairs. A player finds one by growing it, or by seeing it on
someone else, and the journal then keeps it.

## Tools

Tools hang on the delver's hooks ([`inventory_and_ui.md`](inventory_and_ui.md)), swing, and work
from where they hang. They have voxel models of their own at the body's voxel size.

## The first augments

The augments in the mockups, with their synergies and tools. All are kept; what they do is in [`artifacts.md`](artifacts.md#ideas). Names can still change.

| Augment | What it looks like grown in |
|---|---|
| Ember Heart | A crusted glowing heart; veins of light out to the hands |
| Floater Sacs | See-through bladders on the back that inflate as they grow |
| Glider Membrane | Skin from wrist to hip on bone spars |
| Limpet Grip | Shell plates on forearms and knees, suckers on palms |
| Heartwood | Bark shoulders, roots down the body, branches from the hood |
| Brine Gills | Glowing frills at the jaw, fins on the calves |
| Hollow Chest | A hole right through chest and pack, its wall dark with stars in it |
| Swarm | Hands, hem and hood coming apart, loose voxels trailing behind |
| Passenger | A small hooded head on the shoulder, holding on to the strap |
| Small Weather | A collar of cloud round the shoulders, raining |

| Synergy | From | What happens |
|---|---|---|
| Steam Gills | Ember Heart + Brine Gills | The frills turn white-hot and vent steam |
| Gas Sails | Floater Sacs + Glider Membrane | The wings fill with gas and grow to the knees |
| Smouldering Bark | Ember Heart + Heartwood | The bark glows from inside and sheds embers |
| Root Grip | Limpet Grip + Heartwood | Roots grow out of the suckers and knees |

Tools: Endless Rope, Rock-sight Lantern, Depth Meter, Breath Anchor, Joint Pick.

Many more artifacts and creatures will be added, so adding one must stay cheap: a set of shapes
with growth values, and rules only for the pairs that do something special. Most pairs need none.

## How the engine could do it

- **Model format.** `FineModel` can already be drawn at any cube size. It needs its own colour
  palette, with glow and see-through flags, in place of the world's `VoxelType` materials.
- **Composing the delver.** Body, then outfit, then augments cut off at their growth, then synergy
  rules, then tools at their hooks. Rebuild only when growth crosses a step (say 32 per augment),
  off the render thread.
- **Rig.** About 13 rigid parts, each meshed on its own as the stand-in's are now, plus parts that
  swing on springs (coat skirt, sacs, hooked tools). An augment's voxels move with the part they
  grew on.
- **Effects.** Colours flagged as emitters feed the voxel particles.
- **Authoring.** Models are written in code, from the same shape functions as the terrain. Importing
  hand-drawn models from a voxel editor can be added later if wanted; nothing depends on it.

The cost of composing, meshing and drawing at 1/48, with 8 players in view, has not been measured.

## Open

- How long an augment takes to grow in, once trips have a length, and whether time spent at the
  surface counts.
- The artifact list itself ([`artifacts.md`](artifacts.md)) and the creatures (ecology workshop).
