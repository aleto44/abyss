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
| 0–0.04 | Eruption | In the Throat the front arrives (below) |
| 0.04–0.24 | Out-breath, at its full strength | 1, for a minute |
| 0.24–0.40 | Out-breath | Dies away from 1 to 0 |
| 0.40–0.50 | Lull | 0 |
| 0.50–0.86 | In-breath | Down to −0.55 and back |
| 0.86–1 | Warning | 0; `Breath.warning` rises 0 → 1: the whirlpool slows and its core narrows |

The warning is the cue a player can learn before being in the Drain at the wrong moment.

**The front.** In the Throat the out-breath doesn't start everywhere at once: four seconds after the eruption it is at the
tube's lower end, and it takes ten more to run up it (`Breath.flow(seconds, up)`, `untilFront`). It can be heard coming from
below, over the quiet of the lull (`sound/Ambience`), and the limpets have shut by then.

## The wind (`Wind`)

Blocks per second at any point, the sum of three parts:

- **The breath**, up and down the central shaft. The same air passes every height, so it is
  fastest where the shaft is narrowest: `342,000 / r²` at full flow, `r` the shaft's radius
  there (`ShaftLight.radius`). The Throat (radius 60) gets 95 blocks a second up on the out-breath and 52 down on the
  in-breath; a body falls at 70 at most, so it goes up. The wide chambers get almost nothing, and from the sea down it is capped at 24.
  All of it blows in the middle of the Throat; from 22 blocks off the wall there is less and less, 0.3 of it right at the wall, and
  none seven blocks into the rock, so hollows give some shelter and caves all of it (`Wind.open`). Its jet reaches 110 blocks past either end.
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

- **Bodies** (`entity/Body.blown`): below.
- **Creatures** (`mob/Deep`), other delvers (`delve/Legs`, `play/Other`), and the sea's state (`OceaniaSea.strength`).
- **What shows it in the Throat**: grit that streaks past (`render/SteamRenderer`), and the nets, which belly up or down by up to 5.5 blocks
  (`Wind.belly`, and the same in `render/WorldShaders`). They are only drawn so: within 28 blocks of the eye a net eases back, and from 6 it hangs where it
  was spun, for that is where it holds whoever is in it.

## Bodies in the wind

One rule for everybody. The air drags at a body with the square of how fast it goes past, and as hard as gravity at the speed that body falls at
(`Player.falls`, 70 for a bare delver). So whoever falls more slowly than the wind blows goes up, and nobody needs a case of their own:

- plate armour falls faster, so in the open the out-breath takes it up more slowly, but it does take it up (on its feet it stays: below);
- Floater Sacs and whatever else makes a body light: up sooner, faster and for longer;
- the Open Umbrella takes the wind as it is: up fastest of all;
- the Breath Anchor: not at all.

In still air everything falls as it always did: a wind under a few blocks a second is not felt. On a wall the wind lifts at what climbs.

**On stone** (`entity/Lee`) no air comes up through the floor, so whoever stands on rock, or jumps on it, is left alone, however light they are: sacs, tidal
blood and an open umbrella too. It counts up to 6 blocks over the floor, and fades out by 10. By an edge with a drop of more than 6 under it the wind comes round:
it begins 2.6 blocks from the edge, and all of it is there from 0.6. At the lip it is squeezed past and rushes, up to 1.3 times what blows in the
middle of the Throat, but never more than 9 over what a body falls at: it lifts a bare delver some four blocks and holds them there; who is light goes up to the roof, or out into the stream and away with it. Within 3 blocks of a
roof it turns aside, so who rises from a floor comes up against it more softly; an open umbrella by the edge can still strike rock hard. Plate armour (`Gifts.heavy`) on its feet feels none of it, at the edge
either. A net is no floor: the wind goes through it. Other delvers know to keep low there (`Gifts.braced`): the rush at the lip doesn't lift them.
Only the wind that blows up is changed so. `BreathRideTest` has the numbers.

## The eruption's push (`Eruption`)

`Air.push` gives the velocity the eruption's blast carries a body at a point to, and how hard:
up the steam column out of the Boiler's pit, up the geyser in Oceania's whirlpool core, and over
each vent's mouth, timed like the steam ([`water.md`](water.md#steam-and-mist-rendersteamrenderer)).
Players, delvers and creatures are pushed by it.
