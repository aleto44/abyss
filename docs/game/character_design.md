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
| Synergies | Only looks: two augments that have both grown in show it where they meet. They do nothing and are written down nowhere (2026-12-24) |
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
our own designs. Drawn under "Worn over the augments" in the mockups, each both ways, and the builder at the top can dress the delver (over augments: "Try them on" in the [artifact workshop](mockups/artifacts.html)).

## The helmet

A dome with goggles for eyes and a grille over the mouth, a hose from the jaw to a flask at the nape, and a thin line of light where the relic
in it works. It feeds its wearer and gives them water ([`lore.md`](lore.md#what-every-delver-is-given)). Everyone's is the same underneath;
what is worn over it, and what grows through it, tells delvers apart. From inside one sees the room through its two round glasses, with the brass round them at the edge of sight; that is only drawn while
one sits and has it put on ([`first_minutes.md`](first_minutes.md)), and never once they are up.

## Synergies

When two augments in one body have both grown far enough, they grow into each other where they meet: a surface changes, a part is added, something glows.
**It is for the eye only** (decided 2026-12-24), with two exceptions [below](#synergies). A pair does nothing its two augments don't do alone, the game never says a word about it, and the knowledge
book has no entry for one. The first four ([below](#the-first-augments)) and 21 more are built, from the time both are grown in by a third (`life/Delver`, `life/PairsLooks`).

Alex asked for more on 2026-12-24. 21 were drawn, moving, at the top of the [artifact workshop](mockups/artifacts.html), and 20 of them kept, some with changes, which the table has. Drifting Isles was turned down, so it is drawn anew as Loose Stone. All 21 have been in the game since 2026-12-25. Every augment is in at least one.

- **Two may do something:** the Back-seat Driver's passenger holds one thing more, and the Lodger stops the whistling.
- **No pair may look as if it could do more than it does:** no extra arms on the Weaver, nothing like wings on the Jellyfish.
- **None may get in the way,** or be too big.

| Pair, built 2026-12-25 | From | What it looks like |
|---|---|---|
| Thunderhead | Small Weather + Storm Vein | The cloud round your shoulders goes dark and towers up behind your head. The more you have charged up, the more lightning there is in it: a flicker now and then, or bolts all the way down your arms. |
| Cooling Crust | Ember Heart + Boulder | The stone cools to black basalt and splits, and lava shows in every crack. It drips from your fingers and goes hard before it lands. |
| Bone Organ | Hollow Chest + Bell Throat | The hole in your chest gets a rim of bone, and a few short pipes grow behind your shoulders. The breath doesn't whistle through you any more: it plays a low chord, and your call comes out of all of them at once. |
| Weaver | Spare Hands + Spinneret | Your spare hands turn dark and hairy, like a spider's legs. When they have nothing to hold, they wind thread between them, and there is web in the crook of each arm. |
| Moth | Feelers + Glider Membrane | The skin of your wings turns to brown scales and grows eyes. The hem gets a fringe of fur, and dust falls from it when you move. |
| Stag | Ram Brow + Heartwood | The horns turn to wood and put out a few short branches. Moss hangs from them, and in the light they come into leaf. |
| Briar | Quills + Heartwood | The quills turn to thorny canes. They bud, then flower, and you are a rose hedge with somebody in it. |
| Saint Elmo's Fire | Quills + Storm Vein | The quills end in small blue flames that burn nothing. A few while you are calm, one on every quill when you are fully charged. |
| Lodger | Passenger + Hollow Chest | Somebody else moves into the hole in your chest. A small hooded face looks out, with its hands on the edge. It fills the hole, so the wind doesn't whistle through it any more. |
| Back-seat Driver | Passenger + Spare Hands | Your passenger grows small arms of its own. One has you by the helmet and steers. The other can hold anything you give it: one more hand slot. |
| Aquarium | Tidal Blood + Brine Gills | The sea in you clears. Weed and coral grow in it, and small fish swim round inside your arm, and sometimes round the outside. |
| Tide Rock | Boulder + Limpet Grip | You look like something the sea has just left. There are barnacles and mussels in every hollow, weed on your arms and a starfish on your coat. |
| Loose Stone (drawn anew, not yet seen by Alex) | Boulder + Floater Sacs | The stone lets go of you. Every slab hangs a hand's width off your body and follows a moment late when you move. Crumbs drift up out of the cracks. |
| Billy Goat | Spring Shins + Ram Brow | The coat stops where the fur starts. You have shaggy legs down to the hooves, a mane on your shoulders, a beard under the grille and a short tail that won't keep still. |
| Gossamer | Spinneret + Glider Membrane | The wings thin out until only the web is left. In fog and in the morning it hangs full of drops. |
| Undertow | Swarm + Hollow Chest | The bits that come loose at your cuffs and hem don't trail behind you. They drift up your coat, turn once round the hole in your chest, and go in. |
| Golden Seams | Mending Hands + Boulder | The stone has been broken often and mended every time. Gold runs in all the old cracks, and a few stitches hold the newest. |
| Patchwork | Mending Hands + Moult | The threads sew every old skin onto the next, and no two pieces are the same age. You can still step out of the whole thing: it goes on standing there, and the first new patch is already on you. |
| Jellyfish | Floater Sacs + Brine Gills | The sacs turn into clear bells that open and close as you breathe. Thin threads hang straight down your back from them, with a light at each tip. |
| Rain Garden | Small Weather + Heartwood | The cloud keeps the bark damp, so things grow there. Mushrooms, ferns and flowers come up on your shoulders, and moss creeps down to your belt. |
| Cinders | Ember Heart + Swarm | You are burning at the edges and never burn up. The bits that come loose glow, and stream out behind you as sparks. |

## Tools and utility artifacts

Both hang on the delver's hooks ([`inventory_and_ui.md`](inventory_and_ui.md)), swing, and work
from where they hang. They have voxel models of their own at the body's voxel size.

## The first augments

The augments in the [artifact workshop](mockups/artifacts.html), with their synergies, and the first utility artifacts. All are kept; what they do is in [`artifacts.md`](artifacts.md#ideas). Names can still change.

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
| Small Weather | A collar of cloud round the shoulders. It only rains while the key is held |

| Synergy | From | What happens |
|---|---|---|
| Steam Gills | Ember Heart + Brine Gills | The frills turn white-hot and vent steam |
| Gas Sails | Floater Sacs + Glider Membrane | The wings fill with gas and grow to the knees |
| Smouldering Bark | Ember Heart + Heartwood | The bark glows from inside and sheds embers |
| Root Grip | Limpet Grip + Heartwood | Roots grow out of the suckers and knees |

The useful ones, the weapons and the trinkets are in [`artifacts.md`](artifacts.md).

Built on 2026-12-25, after the drawings in the workshop with Alex's changes to them:

| Augment | What it looks like grown in |
|---|---|
| Spare Hands | The coat swells over a seam at each side of the chest, opens, and lets out a second pair of thin arms. They hold what is in them |
| Bell Throat | The throat opens into a horn of ribbed bone, braced across the chest |
| Boulder | Cracked stone in two shades that spreads in patches and joins, with moss where rain would lie. Curled up, a round rock |
| Spring Shins | The boots go. Under the knee the leg bends back on itself, with a coil of tendon behind it, and stands on a hoof |
| Spinneret | Silk winds round the forearms, a spinner opens at each wrist, and there are more eyes in the helmet than there were |
| Tidal Blood | One side of the body turns clear, with a sea in it |
| Ram Brow | A plate of horn over the brow, two horns that curl back round the ears, and more of it over the shoulders |
| Storm Vein | Forked veins of light, brighter and further the more charge there is |
| Feelers | Two long feelers from the brow, never quite still |
| Moult | Dry sheets of skin that lift off the back and the shoulders, always half shed |
| Mantis Arms | Folded blades along the forearms, that snap open with a blow |
| Sting | A jointed tail with a sting, over the shoulder |

Many more artifacts and creatures will be added, so adding one must stay cheap: a set of shapes
with growth values. A look for two of them together is an extra, and most pairs have none.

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

- **Two together** (2026-12-25): 21 more pairs have a look of their own (`life/PairsLooks`), on top of the four above. They are looks only, with two exceptions: whoever has the Back-seat Driver has a slot more, since the little one holds
  a thing for you, and the Lodger doesn't whistle any more. `./gradlew models` draws any of them from four sides ([`checking.md`](../engine/checking.md)).

Left: parts that swing on springs (the coat's hem and the pack lag a little; what hangs from hooks doesn't), and faces of older delvers' gear beyond the outfit.

## Open

- How long an augment takes to grow in, now that a normal trip is about an hour ([`concept.md`](concept.md#how-long-things-take)): three game days
  for now, an hour of play. And whether time spent at the surface counts; for now it does.
- The artifact list itself ([`artifacts.md`](artifacts.md)) and the creatures (ecology workshop).
