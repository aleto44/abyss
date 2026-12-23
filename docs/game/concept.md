# Game concept

A voxel survival and adventure game, inspired by Made in Abyss, about going down a vast vertical
abyss and coming back up with what you found. The world's story, its layers and where artifacts
come from are in [`lore.md`](lore.md); the build order and the open design questions (the
workshops) are in [`roadmap.md`](roadmap.md). Design intent: little of this is built yet.

## What kind of game

An adventure first, with something of a roguelike in it. You go down to find things, come up to sell the haul, and go
deeper the next time. Along the way you build bases, each deeper than the last, and the way up and down gets
easier because you made it so. **That is the goal: a way of your own to the bottom.**

- **From adventure:** one world that lasts, places worth getting to know, bases and routes that stay, things brought home.
- **From roguelikes:** every world is another seed, finds are what make one run different from the next, they combine in ways nobody
  lists, and death costs something ([`modes_and_death.md`](modes_and_death.md)).
- Where the two pull apart, adventure wins: death sets you back, it doesn't start the game over. In Hard it starts the delver over, in the same world.

**No eating or drinking.** Players never think about food or water. Every delver is given a helmet that feeds them
([`lore.md`](lore.md#what-every-delver-is-given)). Nor does anything they carry have weight, only size
([`inventory_and_ui.md`](inventory_and_ui.md)).

## The pillars

- **Survival and adventure, not monster fighting.** The main threat is the abyss itself: falls,
  heat, drowning, getting lost or stuck. Creatures are part of an ecology,
  mostly to be understood, avoided or used; a fight is a costly last resort.
- **Progression comes from the world, not from stats.** No XP, no levels. Places out of reach and
  conditions you can't survive hold you back; artifacts brought back up open them. A good find
  speeds you up, a lost one sets you back.
- **Knowledge is a mechanic.** Some things only work once you know something about a place or a
  creature: when it is safe, what it reacts to, what it is good for. You learn by watching, and
  the journal keeps what you learned.
- **The player is the UI.** What you wear, hold and have grown into shows on your character; on-
  screen information appears only when you carry the item that provides it
  ([`inventory_and_ui.md`](inventory_and_ui.md)).

## The world

Eleven layers from the island at the surface to the core at −12,900, each with one impossible
thing that the rest of it follows from ([`lore.md`](lore.md#the-layers); as built:
[`../engine/world_generation.md`](../engine/world_generation.md#layers)). From inside a layer you
can't see the next one, but once you choose to go on, dropping into it is easy.

- **Getting around.** The first two layers can be walked, down the pit's staircases. Below them
  the abyss is deliberately not walkable end to end: gaps, sheer drops and places out of reach are
  what artifacts are for, so each find opens more of the world. Every obstacle has several ways
  past it, brute force included ([`artifacts.md`](artifacts.md#the-sandbox)).
- **Going up** has no curse or penalty. It is hard only because it is a long climb, and artifacts
  or routes you have established make it faster.
- **Every layer is an adventure.** The surface layers and the Hanging Gardens teach the basics
  of surviving; the Throat, a sheer climb with few caves, is the first real test.
- **Voxels.** Everything but the core can be broken, and you can dig and build: ladders,
  shelters, a way past an obstacle; late artifacts blast holes. The world is alive and slowly
  grows back over what you broke and what you built, each layer in its own way, so building a
  shelter that lasts is knowledge too. Gear you drop stays where it fell, slowly buried, never
  lost ([`destruction_and_regrowth.md`](destruction_and_regrowth.md)).

## The loop

1. Start in the village on the surface, a gold-rush town on the green slope by the pit.
2. Go down, as far as your gear and knowledge allow, and learn the layers. Build a base further down than the last one, and put a
   blood relic in it, so that you can wake there ([`modes_and_death.md`](modes_and_death.md#the-blood-relic)).
3. Bring artifacts back up. Sell them to the village leader at the town hall, or keep them to go
   further. His store sells from his own stores: what delvers sold him and he hasn't eaten, and
   supplies off the ships ([`lore.md`](lore.md#the-village)).
4. Each trip leaves you with more: knowledge, artifacts, a route, a base. So the next goes faster and deeper.

## Death

A world's mode decides what death takes, and nothing else: everything you carry (Normal), or the delver as well, augments and all
(Hard). In Normal, a relic that was given a drop of your blood makes you again, in the town or at a
camp where you have put one. In Hard you start again as someone new. The world goes on either way. The rules are in
[`modes_and_death.md`](modes_and_death.md).

**The corpse stays**, with what it carried, so a trip back can recover it. The deeper the death, the
harder that is, and the more what you learned on the way matters.

## Multiplayer

Optional co-op for up to 8 players in one shared world, all by that world's mode. Friends can get
a downed player back up, and share what they know when they are close together. How it will be built:
[`multiplayer.md`](multiplayer.md).

## Win condition

No fixed end. Goals are depths reached and artifacts found; the Source, at the bottom, is out of
reach without the best ones.
