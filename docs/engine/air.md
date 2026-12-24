# Air

The world's clock, the breath and the wind (`world/air`). Everything here is a function of
position and world time only: nothing is stored or saved, and in co-op every player would see
the same breath and the same gusts without anything being sent between them.

## The clock (`Air`)

`AbyssGame` owns one `Air`. It is the simulation's clock: it advances with each fixed 60 Hz tick,
just before the bodies, so a body and the waves, wind and push it meets are worked out at the
same moment (`time`). Renderers draw at `drawTime`, the moment between the last two ticks that
the bodies are drawn at too (`frame(alpha)`), so water, waves, logs, plants and the breath run in
step with the player at any frame rate. Captured views set it to 10 s, which holds all of them
still the same way every run.
What time of day it is, and where the sun stands, is `Day`: the world's age and a shift ([`light.md`](light.md)).
The time runs to an hour and starts over (precision in shaders); the breath's cycle divides the
hour, so it carries on unbroken across the wrap.

## The breath (`Breath`)

The Boiler erupts on a cycle, and that drives the air up and down the whole shaft
([`../game/lore.md`](../game/lore.md#the-bottom-heat-under-an-ocean)). One cycle is 300 s:

| Phase | Stage | Flow (+ is up) |
|---|---|---|
| 0–0.04 | Eruption | Rises to 1 in 12 s |
| 0.04–0.40 | Out-breath | Dies away from 1 to 0 |
| 0.40–0.50 | Lull | 0 |
| 0.50–0.86 | In-breath | Down to −0.6 and back |
| 0.86–1 | Warning | 0; `Breath.warning` rises 0 → 1: the whirlpool slows and its core narrows |

The warning is the cue a player can learn before being in the Drain at the wrong moment. Nothing
reads it yet but the wind's spin in the Drain; the whirlpool's surface is still generated, not
drawn from it ([`water.md`](water.md#the-plan)).

## The wind (`Wind`)

Blocks per second at any point, the sum of three parts:

- **The breath**, up and down the central shaft. The same air passes every height, so it is
  fastest where the shaft is narrowest: `57,600 / r²` at full flow, `r` the shaft's radius
  there (`ShaftLight.radius`), capped at 24. The Throat (radius 60) gets 16 blocks a second up on
  the out-breath and 9.6 down on the in-breath; the Drain 24; the wide chambers almost nothing.
  It fades out past the shaft's edge the way the shaft's light does.
- **Each layer's drift**: a prevailing wind (7 on the surface, 4 over the Cloud Floor, 3 over
  Oceania, 1–1.5 in the forests and the Boiler, under 1 in the narrow places), dying away going
  down into the pit. Its direction veers slowly over minutes. Gusts are noise carried along with
  the wind, so a gust crosses a meadow as a wave. How far they have come is time × speed, so both
  the speed and the direction they travel at are the layer's fixed ones: anything that varies
  there is multiplied by up to an hour and throws the whole field about.
- **The whirlpool's spin**: in its core and down the Drain the air turns with the water,
  anticlockwise from above, 5 a second at the Drain's wall, less towards the warning.

What reads it now:

- **Plants** (`PlantRenderer`) bend with the wind at the camera, eased over 2.5 s: broad gusts cross a
  meadow at the wind's speed, each plant bowing in an arc as one passes and straightening behind it,
  with a slight quiver of its own at a fixed pace. The gusts' way so far is added up frame by
  frame. It used to be time × speed in the shader, and after some minutes of play the grass
  shook, each small change of the wind jumping it by whole gusts.
- **The debug overlay** (F3) and the `/breath` command show the stage, the flow, the time to the
  next eruption and the wind where you are; `/breath out|in|warning|eruption|lull` jumps the
  clock to a stage's start.
- **The cold** (`play/Chill`): the wind at a player who is wet, as far as no wall or roof keeps it off, and the flow, for the night air
  the Throat draws down.

Next to read it, in [`water.md`](water.md#the-plan)'s order: spray, mist and steam particles;
the seas' waves; the player (the Throat's updraft, the Cloud Floor's gusts).

## The eruption's push (`Eruption`)

`Air.push` gives the velocity the eruption's blast carries a body at a point to, and how hard:
up the steam column out of the Boiler's pit, up the geyser in Oceania's whirlpool core, and over
each vent's mouth, timed like the steam ([`water.md`](water.md#steam-and-mist-rendersteamrenderer)).
The player is pushed by it.
