# Character and model design

How the player, creatures, people, items and buildings look, and how artifacts change the player's
body, from the 2026-12-21 workshop. Built since 2026-12-22: the delver, all ten augments growing in, the four synergies as they look, the utility artifacts and
every other thing people carry; see [below](#as-built). Pictures: [`mockups/delver.html`](mockups/delver.html), a page of
voxel models you can turn, with a builder for trying augments together. Open it in a browser.

## Decided

| Question | Decision |
|---|---|
| Voxel size | 1/48 block for characters: the delver is 87 voxels tall |
| Can an augment come out? | No. An augment is permanent for that character's life |
| How many can one body take? | No limit for now |
| What makes an augment grow? | Time worn, nothing else |
| Synergies | Discovered by the player, not listed up front |
| The delver's face | Always hidden, by the helmet every delver is given |
| Can augments be hidden? | Yes: a delver can wear things over them, or let them show. The player's choice |
| Utility artifacts and augments | Stay apart: what is carried never changes the body, or reacts to what has grown into it |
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
  that body is what resets it: in Hard, death takes the augments for good. In Normal they come back with you
  ([`modes_and_death.md`](modes_and_death.md)).
- **There is no limit**, so the cost of taking many is what you turn into. The village leader is
  where that road ends.
- **It shows in first person** too: the hands and forearms are drawn, changed.

## Worn over the augments

The most experienced delvers have changed so much that many of them dress to hide it. A player can do the same, or walk through town with
everything showing. Both should look good: the first is a big, quiet shape nobody can read, the second is the whole run on display.

- **Worn things are a layer of their own,** over body and augments, and come off again. An augment never does.
- **They hide, they don't switch off.** What is underneath still works. Wings or sacs that need room push a coat open when used
  (proposed).
- **They give something away.** A coat over bark and shell hangs wrong, light leaks at the seams, a hem lifts by itself. Someone who
  looks closely can guess, and other delvers do.
- **Big shapes, not armour sets:** a greatcoat with shoulders built out over what is under them, a robe down to the ground, a mantle of
  hide strips, a cape, a high collar; over the helmet a hood, a wide hat, a crest.
- **NPC delvers come both ways.** First ranks have nothing to hide. Among veterans about half cover up, so a huge figure
  with nothing showing means as much as one covered in augments.
- **The town judges by what it sees** (proposed), so covering up is also a way not to be feared.

Alex's references are the veteran delvers of Made in Abyss: very different outlines side by side, each known by its shape alone. Ours are
our own designs. Drawn under "Worn over the augments" in the mockups, each both ways, and the builder at the top can dress any body.

## The helmet

A dome with goggles for eyes and a grille over the mouth, a hose from the jaw to a flask at the nape, and a thin line of light where the relic
in it works. It feeds its wearer and gives them water ([`lore.md`](lore.md#what-every-delver-is-given)). Everyone's is the same underneath;
what is worn over it, and what grows through it, tells delvers apart. From inside one sees the room through its two round glasses, with the brass round them at the edge of sight; that is only drawn while
one sits and has it put on ([`first_minutes.md`](first_minutes.md)), and never once they are up.

## Synergies

When two augments in one body have both grown far enough, they grow into each other: the places
they meet change material, gain parts or start an effect, and usually unlock something neither
does alone. The game never lists the pairs. A player finds one by growing it, or by seeing it on
someone else, and the knowledge book then keeps it
([`knowledge.md`](knowledge.md)).

Four are in the game, and do this once both have grown in all the way (the numbers are first guesses, in `item/Numbers`):

| Pair | Of | Does |
|---|---|---|
| Root Grip | Limpet Grip, Heartwood | You hold any wall for a whole breath: the wind doesn't push you off, and clinging doesn't tire you |
| Gas Sails | Floater Sacs, Glider Membrane | Rising air lifts you 2.6 times as strongly, enough to climb on the out-breath |
| Steam Gills | Ember Heart, Brine Gills | Steam and brine don't heat you, and you swim 60% faster |
| Smouldering Bark | Ember Heart, Heartwood | Heat of any kind gets to you only 40%, and you glow like a small lamp |

## Tools and utility artifacts

Both hang on the delver's hooks ([`inventory_and_ui.md`](inventory_and_ui.md)), swing, and work
from where they hang. They have voxel models of their own at the body's voxel size.

## The first augments

The augments in the mockups, with their synergies, and the first utility artifacts. All are kept; what they do is in [`artifacts.md`](artifacts.md#ideas). Names can still change.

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

Utility artifacts: Endless Rope, Rock-sight Lantern, Depth Meter, Breath Anchor, Joint Pick.

Many more artifacts and creatures will be added, so adding one must stay cheap: a set of shapes
with growth values, and rules only for the pairs that do something special. Most pairs need none.

## As built

- **One body for everybody.** The player, other delvers and the town's people are the same kind of figure (`life/Figure`, `Look`), at 1/48 block. A
  delver's helmet, coat and pack go over it, then each augment as far as it has grown, then what two of them do together
  (`life/Delver`), then what they wear over all of it (`life/Clothes`). It is made again, off the render thread, each time one passes a sixteenth of its growth.
- **You see it** in third person (F5) and down your own arms.
- **How far somebody has been shows on them.** The young ones on the ledges have clean, plain coats and a lamp. Older ones are patched and faded, carry utility
  artifacts on their hooks, and have something grown in, the more the longer they have been at it. About half of the most experienced have covered it with a greatcoat, a robe, a mantle or a cape, and the others let it show.
- **They move with weight.** Hips bob and sway against the shoulders, a planted foot stays put, landings go into the knees by how fast they came down, and nobody walks quite like the next one.
  Flying they hang upright and at ease, tip over the faster they go until they lie stretched out along their way with an arm ahead, bank into turns, and rear up to stop. The parts are still stiff blocks that turn at the joints.
  How: [`architecture.md`](../engine/architecture.md#how-bodies-move-lifepose-gait-moves-motion).
- **Things** (`life/Things`) are drawn at the same size, and the same one lies on the ground, hangs on a hook, sits in a hand and is laid out from the bag.

Left: parts that swing on springs (the coat's hem and the pack lag a little; what hangs from hooks doesn't), faces of older delvers' gear beyond the outfit, and what the synergies do rather than how they look.

## Open

- How long an augment takes to grow in, now that a normal trip is about an hour ([`concept.md`](concept.md#how-long-things-take)): three game days
  for now, an hour of play. And whether time spent at the surface counts; for now it does.
- The artifact list itself ([`artifacts.md`](artifacts.md)) and the creatures (ecology workshop).
