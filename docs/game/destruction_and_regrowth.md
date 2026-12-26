# Destruction and regrowth

Breaking the world, and the world slowly growing back over what you broke. Design intent from the
2026-12-21 workshop; most of it is built (below). The layers it refers to are in [`lore.md`](lore.md#the-layers).

## Destruction

Everything can be broken except the core (that may change later). What breaks something, and how,
depends on what you hold:

- **Early on**, hand tools dig the upper layers' soil and soft stone. Deeper rock is harder: the
  Throat's wind-polished walls and the Boiler's obsidian need artifacts.
- **Late game**, powerful artifacts make destruction both a tool and a power fantasy. Each one
  destroys according to its own rule, and each leaves a different scar. Examples:
  - a rewritten blade cuts clean, precise tunnels;
  - a force blast leaves a crater and throws the rubble out;
  - a dissolving touch crumbles matter to dust that drifts down;
  - a lifting rule (the Gardens' thin gravity in an object) tears a chunk loose to move it, so a
    boulder becomes a bridge;
  - a root augment does the opposite and makes growth faster: grow a bridge, seal a shelter.

**Brute force is allowed.** Blasting past an obstacle is as good an answer as any other
([`artifacts.md`](artifacts.md#the-sandbox)). The abyss below the first two layers still can't
simply be walked, because:

- **Shortcuts don't last.** A route you blast or dig is reclaimed (below) unless you keep it up. An
  established route is one you maintain. One artifact is the exception: what The Last Word burns away
  never grows back ([`artifacts.md`](artifacts.md#the-last-word)).
- **Rock gets harder with depth,** so cutting through deep layers needs deep finds.
- **It costs something.** Augments cost the body, utility artifacts use up a charge (the details belong to the
  artifacts workshop), and blasting is loud.

**Rubble obeys the layer.** In the Hanging Gardens it floats. Lower down it falls down the shaft,
where it joins the fall of scraps that the net-spinners and scavengers live on, or lands on
someone. Destruction is something you do to an ecology, not only to blocks. How each creature
reacts to it (flees, comes to the noise, moves in) is decided per creature in the ecology workshop.

## Regrowth

The world is alive and slowly grows back over damage and over what players build. Each layer
reclaims in its own way, following from its one impossible thing, so how to build a shelter that
lasts is something to learn again on every layer.

**What it looks like.** Growth spreads from living material already there: the edges of a scar,
the nearest root, a vine above the opening. It never appears in the middle of bare rock. It comes
in stages you can read, so you can tell how long a place has been left alone:

1. **Stain:** moss, lichen or a mineral film on freshly cut faces.
2. **Tendrils:** thin vines and rootlets reach across gaps.
3. **Growth:** openings narrow, floors fill.
4. **Structure:** roots heave blocks, crystal grows into walls, the shape itself changes.

It overgrows rather than heals: a crater fills with the layer's life and becomes a new place, not
the terrain it was. Only the Comb heals, rebuilding what you dig, which is what makes it unsettling.

**Speed** has to feel natural, so small scars close in a trip or two and big ones over many. Each
layer has its own pace: the Gardens and the Upside-Down Forest are lush and fast, the Throat slow,
the Boiler's crystal slow but unstoppable. Players can cut growth back. A normal trip is about
an hour, or three game days ([`concept.md`](concept.md#how-long-things-take)). At the speeds built now, the first growth shows in a hole in the
forest after two to four days, so about one trip.

**The clock** is game time: regrowth goes on while the game runs, whether the player is there or
at the surface, and stops while it is paused or shut down. In co-op it runs on the host's world
time.

### Per layer

| Layer | How it reclaims | What a lasting shelter needs |
|---|---|---|
| The Edge and Forest Depths | Vines and roots grow toward the shaft's light, into any opening | Open away from the shaft: vines don't go into a dark doorway |
| Hanging Gardens | With gravity thin, roots and vines grow sideways and up as easily as down, and loose rubble drifts back and settles | A floor as well as a roof: growth comes from every side |
| The Throat | Limpets move into any new hollow within days; grit in the wind scours off anything that sticks out | Build flush with the wall. A hollow you dug has tenants when you come back, which can be food or an eviction |
| Cloud Floor | Roots heave the stone, tip slabs and widen gorges | Build on a spire or on dead wood (a stump, a rotted root tube), not on root-heaved ground |
| The Splinters | Roots go on splitting the stone along its cracks | Keep clear of live roots |
| Upside-Down Forest | Grafting: limbs and roots reach for anything solid and grow into it | A platform hung between trees gets grafted in: it gets stronger but can't be moved |
| Oceania | The tide, and mineral crust from the brine | The ruins show it: the drowned ones are where not to build |
| The Drain and the Boiler | Crystal and vent chimneys grow over anything in mineral water | Seal against the vents. Obsidian holds |
| The Source | Rewriting: what is left there long enough becomes an artifact | No shelter. Perhaps, very late, a way to make artifacts |

**Other delvers' failed shelters teach it** ([`shelters.md`](shelters.md)): overgrown camps, huts tipped over by roots on the
Cloud Floor, all from people who got it wrong. You learn by looking at them, and the knowledge book
keeps a short note of it ([`knowledge.md`](knowledge.md)).

### Buried, never lost

Anything left lying around, dropped gear, a camp or a corpse, gets buried over time, the layer's
way: wrapped in vines in the forests, packed with limpets and grit in the Throat, crusted like a
reef in Oceania, sealed in clear crystal in the Boiler. You can always see that something is there
(a mound, a shape), and digging gets it back. Nothing is deleted.

This makes a rescue trip a race against the layer as well as the danger: the longer a corpse
lies, the more digging it needs ([`concept.md`](concept.md#death)).

## What is built

How it works, its first-guess speeds and the full list of what is missing:
[`../engine/regrowth.md`](../engine/regrowth.md).

- Edits are saved with the world time they were made, show from afar, and are grown over in every
  layer, catching up when a place loads again.
- What each layer does: limpets and scouring, heaving, splitting, grafting, the Source's rewriting,
  huts filling up inside, and things left lying being buried.
- **Bodies are grown over** (2026-12-26), a player's and the other delvers': first the growth creeps over them and is torn off by hand, much later the ground closes over them and they are dug out
  ([`modes_and_death.md`](modes_and_death.md#built)).
- The five powers, with rubble that obeys the layer, from the console (`/power`). They cost nothing, and hand tools still dig anything.
- **What artifacts do to it** (2026-12-25, [`fighting.md`](fighting.md#offensive-artifacts)), each with a scar of its own:
  - **The Thin Edge** leaves a slit a quarter of a block wide, as deep as the blade is long. If only a last thin rest is left behind it, that tears. Lying bare it goes down through whatever is under it and leaves a hole like a
    keyhole, down to the core.
  - **What is cut loose comes down in one piece** (`world/power/Fell`): a tree goes over the way the blade went, with all its leaves, faster and faster; a block out of a wall drops. Where it comes to lie it is part of the world
    again, turned as it lies, and what broke off is rubble. Whoever is under it is hurt by its weight.
  - **Small Moon, Far Fist, Patient Hammer, Downstroke, Ram Brow and Boulder** break holes with ragged edges, the bigger the harder they hit. The Downstroke's is where its head lands.
  - **First Light** cuts nothing, and sets nothing on fire.
  - **The Last Word** burns a round tunnel through everything but the core, for good. Nothing grows over it, ever, and it shows from afar.
- **A rope or a door is in two as well.** What was built comes down in pieces, a cut rope is two short ones, and a chest that is cut open spills what was in it.
- The Throat's few real caves.

- **Creatures mind a blast** ([`ecology.md`](ecology.md)).

Not built: notes on failed shelters in the knowledge book, the tide's part in Oceania,
and artifacts from the Source. Co-op: [`multiplayer.md`](multiplayer.md).

## Open

- The speeds, to be tuned in play against a trip of about an hour.
- Each creature's reaction to destruction (ecology workshop).
- Whether hand tools should go on digging anything, now that there are artifacts for it.
- Whether anything besides the core is indestructible.
