# The town and the port

What stands on the surface, where, and why. Design proposals from the 2026-12-21 workshop: none of it is
built or settled. Who lives there and what the leader is: [`lore.md`](lore.md#the-village). Pictures, on the
real terrain: [`mockups/delver.html`](mockups/delver.html), "Town and port", "Buildings" and "People".

**The rule:** every building is there for a reason a player could guess.

## Where things are (seed 42)

Coordinates are x, z in blocks, from the generator's terrain, picked by hand. They hold for this seed only:
they are an example of what the rules below should produce.

| Place | Where | Why there |
|---|---|---|
| Port | (−1345, 2290) | The one inlet that is sheltered, 10–27 deep, and has flat ground behind it |
| Pass | (−788, 1908), 375 high | The lowest notch in the crater wall (440–780) between port and town |
| Ropeway | Port, pass, town yard: ~1,630 blocks | Cargo goes straight over. The road round takes ~4,870 blocks |
| Ropeway yard | (−764, 908), top of town | Crates arrive at the top and only ever go downhill |
| High Street | From the yard to the square | Joins what comes off the ships to what comes out of the pit |
| Town hall and Weighing Square | (−749, 762) and (−749, 735) | Where the two meet, so no find gets past the leader |
| Pit gate | (−734, 703) | Head of the staircase down. Everyone who goes under it is written down |
| Hoist | (−748, 675) | On the stream that falls into the pit, which turns its wheel |
| Lip Row | East along the lip | Inns and outfitters: the last and first doors a delver passes |
| Old quarter | (−650, 780), east | The farmers who came first took the driest ground, facing away from the pit |
| Newcomers | (−870, 770), west | Last to come, worst ground: tents, then frames, then houses |
| Smithy and saw | (−789, 722) | On the stream, for power |
| Wall of Names | (−800, 645) | Across the falls, where it is quiet |
| Fields | Top of the slope | The flattest soil, above the smoke |

## On any seed

Steps 1 to 5 are built (`IslandSites`, [`world_generation.md`](../engine/world_generation.md)): the
generator works out where these places are, but puts nothing there yet. Steps 6 and 7 are proposals. No
coordinates are stored: it looks for the kind of place each thing needs. The same seed always gives the same
town.

1. **Pit gate.** The four staircases down exist on every seed. Each head is a candidate.
2. **Town ground.** Behind the head, a plot about 300 x 230 that is mostly gentler than about 1 in 3.
3. **Hoist and smithy.** On the nearest stream that falls into the pit, which turns their wheels.
4. **Port.** Shore with deep water a ship can reach from the open sea, land round most of it, and flat low
   ground behind. Take the staircase and port with the easiest road between them.
5. **Road and ropeway.** The road is the cheapest path between the two, with steepness costing extra. The
   ropeway goes straighter, over a low point in the crater wall, and ends at the top of town.
6. **Streets.** High Street joins the ropeway yard to the pit gate, bending with the slope. The town hall and
   square go where it meets Lip Row. Lanes follow the contours.
7. **Buildings.** Each kind lists what it needs, and takes the best free plot: an inn wants the lip, a smithy
   the stream, the first farms the driest ground, the newcomers whatever is left. Foundations fill the
   slope under each.

So the logic stays and the map changes: another seed can have a longer High Street, or its old quarter on the
other side. Buildings are designs with a few variable parts (length, storeys, age), not one fixed town.

**Tested on 200 seeds** (seed 42 and 199 random ones, 2026-12-21, `./gradlew sites`). Every seed got all of it:

| | Lowest | Typical | Highest |
|---|---|---|---|
| Share of the town plot fit to build on | 0.76 | 0.9 | 0.99 |
| Pit gate to the stream's fall | 18 | 85 | 260 |
| Share of directions the harbour is sheltered from | 0.65 | 0.87 | 1.00 |
| Road, blocks | 4,117 | 4,970 | 6,381 |
| Steepest 80 blocks of road | 0.22 | 0.28 | 0.40 |
| Ropeway, blocks | 1,392 | 1,880 | 2,457 |
| Ropeway towers | 8 | 11 | 15 |

- On seed 42 it picks the same staircase and bay as the hand-picked layout above; the yard and the pass
  differ, so the coordinates in the table above are still the hand-picked ones.
- The road is a route, not a surface: it follows the ground in 16-block steps, and its steepest parts will
  need switchbacks, steps or cuttings.

## Three ages in one street

Field stone and thatch from the farmers; plaster, timber and tile from the first rich years; raw plank and
canvas from last month. Knowing the ages lets a player read how old a street is.

## The town hall

- **The front is a set:** marble and gold leaf, one block thick, an eye over the door.
- **Behind it is every room he outgrew:** stone, then plaster and plank held by iron bands, then a frame with
  canvas for a roof, each built faster and cheaper than the last. Pale roots come out round the foundations.
- **Inside:** red carpet, the store counter, heaps of artifacts, the throne. What sits on it is about a man
  and a half. The curtain behind him hides the wall he goes through; the rest fills the next two rooms.

## The port

The quay is too shallow for a loaded trader, so a jetty runs out to where the bottom drops away. Cranes swing
crates to four warehouses, which hold them until a ropeway car is free. The shipyard has the calm corner; the
fishermen, who were there first, keep the beach. The harbour light stands on the spit.

## People

Everyone in town shows a face, so they are never mistaken for a delver, and each holds one thing that says
what they do: the assayer, the leader's veiled servants, the hoist keeper, the map keeper (who holds the
master book), the outfitter, the cook at the Last Lamp, the goatherd, a fisher, an old delver with a
grown-in arm of bark, a ship's master, a child in a delver's hood, and the dock worker.

## Open

- Names of the town, the port and the leader.
- Whether a town may flatten ground, and how much, or must take the slope as it is.
- Whether a player can ride the hoist and the ropeway.
- Whether the Wall of Names shows real players' dead characters.
