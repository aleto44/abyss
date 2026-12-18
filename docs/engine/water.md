# Water

How water works now, and the plan for the rest of it. Water is **generated, not simulated**:
the generator places it, and it stays where it was put. Flowing water comes later (below).

## Kinds of water

| Block | What it is | Drawn as |
|---|---|---|
| `SEA` | The open sea around the island, below y = 0 | No faces: `render/OceanRenderer` draws one animated plane at sea level (waves, reflection, depth colour, foam) |
| `WATER` | Still water at any height: streams on ledges and in the Drain, pools, Oceania's sea | See-through faces where it meets air, with a slow ripple on top (`WorldShaders`) |
| `BRINE` | Oceania's hot, heavy brine under its fresh water | See-through faces, including where it meets `WATER`, so diving you hit a second surface; not in `VoxelType.isWater` for that reason |
| `FALLING_WATER` | Water falling through the air: waterfall sheets | See-through faces with streaks running down them, thick and thin, at two speeds |

- No faces are drawn between two kinds of water (`VoxelType.isWater`), so a stream runs into its
  waterfall, and a waterfall into its pool, without a seam.
- Water is not solid: the player falls through it (no swimming yet), and it can't be targeted
  for mining. With the camera in `SEA`, `WATER` or `BRINE`, the underwater haze takes over; a
  waterfall's thin sheet doesn't count.
- Moving water uses `WorldRenderer`'s clock (`tick`), held still for captured views so they
  compare run to run.
- Distant terrain keeps waterfall sheets up to 8-block voxels (`IslandWater.MAX_STRIDE`), so
  they can be seen across the pit; streams and pools are smaller than a coarse voxel and are
  left out.

## Waterfalls in the pit (`world/gen/island/IslandWater`)

A stream rises at the back of a ledge, by the wall, runs out along the ledge's top and pours off
its edge:

- **Where**: up to two per ledge level, at ledges reaching at least 70 blocks out from the wall,
  not within 0.25 radians of another on the same or the next level. Seed 42 has 14.
- **Stream**: 7–19 blocks wide. Its surface is level across its width at the height of its
  middle, stepping down as the ledge falls towards its edge. The ground above the surface is cut
  away (14 blocks, banks and trees with it), and dips below it are filled.
- **Sheet**: leaves the edge as wide as the stream. It arcs out up to 9 blocks, thickens from
  2.5 to 6 blocks and widens by up to 7 blocks on each side as it falls; up close its sides are
  ragged.
- **End**: it falls until it hits something. On a ledge it makes a pool, one block deep, in the
  ground's dips around where it lands. With nothing to land on in 360 blocks it frays into spray
  over its last 140 blocks and is gone. One that reaches the island's floor (y = −1,500) stops
  there.
- **How**: worked out once per seed from the island without water (by walking the ledge's top
  and following the sheet down with `IslandProcessor.typeAt`), about 0.1 s, then shared by every
  generator. Chunks and distant samples only stamp the water in, so near and far agree.

Check them with the `waterfall-*` capture views.

## Still to do

- **Oceania's surface**: its sea is block faces (`dome/DomeGenerator`); a surface drawn like the
  sea's (`OceanRenderer`) would give waves and depth colour over a large area. The tide (rising
  and falling with the breath) isn't built.
- **More waterfalls**: from the pit's lip and out of cave mouths. `IslandWater` covers the
  island; the Drain and the Boiler draw their own.
- **Spray**: mist where a sheet lands or frays, so it doesn't just stop.
- **Flowing water**: when the player digs next to water, let it spread into the new space a
  limited number of blocks (a bounded update around the edit, not a world simulation), and save
  the result with the player's other edits.
- **Swimming**: buoyancy and slower movement in `WATER`; currents in streams and sheets could
  push the player along or down.
