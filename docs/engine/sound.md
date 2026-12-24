# Sound

Everything in `sound/`. All sounds are **placeholders** made in code so far: they are there to be told apart and to try out what
plays where, not to stay.

## Hearing one, replacing one

In the game's console:

| Command | Does |
|---|---|
| `/sound list [word]` | names all of them, or those with a word in their name |
| `/sound NAME [seconds]` | plays one right in front of you: once, or for 8 seconds if it goes on by itself (Tab completes names) |
| `/sound` | what is playing now and how loud, the loudest first |
| `/sound volume 0-100`, `/sound mute [on\|off]` | how loud the game is; kept in `.abyss/sound.properties` in the home folder |
| `/sound stop` | ends the one that was asked for |
| `/sound reload` | looks for files again |

**The list is `sound/Sound.java`**, one line a sound: its name, how loud it is, how far it carries, and how its placeholder is made.
To replace a placeholder, name a `.wav` or `.ogg` file after the sound (`BED_THROAT` is `bed-throat.wav`) and

- to try it, put it in `.abyss/sounds` in the home folder and say `/sound reload`;
- to keep it, put it in `src/main/resources/sounds`.

No code changes. One that goes on by itself is played round and round, so its end has to run into its beginning. What comes from
somewhere is played from its place and mixed down to one channel; backgrounds may have two. A file is played as loud as it was
made, times the sound's `level`; placeholders are all made equally loud (`Pcm`). One that can't be read is told of in the log, and
the placeholder plays.

## What plays when

| Sounds | When |
|---|---|
| `bed-…` one for each layer, two for the Cloud Floor (over and under its deck) | everywhere in the layer, giving way to the next over 96 blocks to each side of where they meet, as the haze does. In a cave a third of it is left |
| `bed-cave` | the more closed in it is round the ears (`Enclosure`: 32 ways looked along, two a tick, up to 28 blocks). Everything placed is then a little dull and echoes |
| `bed-under-water` | with the ears in water; everything else is dull. A hurt head dulls too, on top of cave and water (`Soundscape.deafen`) |
| `bed-night`, `bed-night-below` | at night: crickets and a far call from the surface to the Hanging Gardens, something lower from the Throat to the Upside-Down Forest. The layer's own is then half as loud and a little lower |
| `wind`, `breath-out`, `breath-in` | as fast as the air moves where the ears are ([`air.md`](air.md)): across, up and down. A tenth of it in a cave |
| `breath-warning`, `eruption`, `eruption-burst` | the breath's warning from Oceania down, the eruption from the Cloud Floor's end down, and one blow from the vents as it starts |
| `waterfall`, `stream` | the pit's falls and rapids, from the nearest place on each (`Waterfalls.Sheet`), and falling or running water in the chunks round the ears (`Waters`: one chunk a tick, 3 × 3 × 3 of them). Water runs where its surface isn't level |
| `lapping`, `lava`, `sea`, `whirlpool` | still water, lava and the island's sea near by; Oceania's sea from its moving surface, louder the higher its waves; its whirlpool from its whole axis, less as the eruption comes |
| `step-…`, `land-soft`, `land`, `land-hard` | a foot comes down each time the stride says so, so steps keep time with the view and the figure; landings by speed, from 3.5, 11 and 24 blocks a second. What is underfoot is looked up in `Ground` |
| `falling` | the air rushing by, from 8 to 55 blocks a second |
| `splash`, `surfacing`, `swim` | going into water at speed, coming up from under it, and each stroke |
| `dig-…`, `place-…`, `strike` | a block broken, put down, or struck and held |
| `town-murmur` | the more people within 45 blocks, from the middle of them |
| `town-step`, `town-voice`, `town-hammer`, `town-saw`, `town-chop`, `town-scrape`, `town-dig` | people at their work within 90 blocks, at the moment the arm or foot comes down |
| `bellows`, `windlass`, `cart`, `ropeway`, `lift`, `capstan`, `ship` | each while it moves, from where it is; `lift-stop` when a car comes to rest |
| `harbour` | from the quay |
| `town-bell` | the hall's and the harbour office's, at 6 and at 18: the day's work and the night's |
| `fire` | hearths, ovens, forges and open fires that burn within 18 blocks |
| `kindle`, `town-snore` | a lamplighter lights one; somebody asleep, within 14 blocks |
| `torch`, `flare`, `flare-catches` | what burns in your hand or lies about; a flare as it catches is heard 60 blocks |
| `shutter`, `hiss` | a light covered or uncovered; a torch goes out |
| `noon-opens`, `dark-falls`, `lie-down` | Bottled Noon, the Dark Lantern, lying down to sleep |
| `helmet-on`, `helmet-ring`, `helmet-tap` | in the first minutes: the helmet comes down over the ears, is let go of, and is tapped to see if it sits |
| `goat-…`, `tern-…`, `snuffer-…`, `rattle`, `crab-…`, `glim-…`, `ox-…`, `moth-wings`, `cat-…`, `stump-…`, `follower-…`, `thud` | what lives below ([`creatures.md`](creatures.md)): its call, its steps, its warning and its attack, each from where it is. A hunter has a sound of its own that comes before it does. While one is on somebody's track near by, the birds and crickets of the layer's background go quiet (`Soundscape.hush`) |
| `thorns-…`, `skip`, `thunder-in`, `thunder-out`, `quills` | the artifacts for a fight |
| `teeth` | the player's, when they are very cold. What hunts by ear hears it |
| `drop`, `chisel` | a drop of blood on the relic; a name being cut, in the dark after somebody has died for good |

## How it works

`Soundscape` is all the game talks to: `tick` after the bodies have moved, `listen` before `Life.frame`, `frame` after it, and
`dug`, `placed` and `struck` as they happen.

- **`Mixer`** decides what is heard, and knows nothing of speakers or the world. What goes on is *held*: whoever makes it says so
  every frame, with its place and loudness, and once nobody does it fades out. Nothing has to be stopped. How much of a sound is
  left at a distance is worked out here (`Sound.left`), at most 32 are played, the loudest, and at most 4 of one that happens once.
  One that plays keeps its place unless another is a third louder, so they don't take turns.
- **`SpeakerOut`** plays them with OpenAL, on the device and context libGDX has opened, with sources of its own (libGDX's `Sound` has no
  filters, echo or exact control over loops). The dullness and the cave's echo need `ALC_EXT_EFX`; without it they are left out.
- **No device**: `Soundscape` then has no speakers and does nothing but remember noises. Pictures, clips and the picture checks don't
  look for one (`Main` turns audio off). The flythrough plays everything with the volume of the whole at 0, so that it is measured and nobody has to hear it.
- **`Library`** reads the files and makes the placeholders on a thread that gives way to all others (1.6 s for all of them), and one a frame is
  handed to OpenAL. Until a sound is there it isn't heard; what goes on begins as soon as it is.
- **`Placeholders`** and `Synth` make them out of noise and tones. Loops have no seam because everything in them goes round.
- **`life/Din`** tells what the town sounds like: `Life` shows it each person and machine it moves, and out of the same numbers that
  move an arm (`Actor`) it tells when the hammer lands. It knows nothing of `sound/`.
- **`Noises`** remembers for 5 seconds what made a noise, where, and how far it carries: what happens at a moment, such as a step, a
  landing, a blow or the eruption, not the wind and the water. Whatever hunts by ear asks it (`mob/Pit.heard`), also when no sound comes out. The animals of the surface are told at once instead (`Soundscape.tell`): what the player makes heard frightens them from a third of as far as it carries.
- **The player's own** come as a `Cue` (`play/`), which knows nothing of `sound/`; `AbyssGame` says which sound each is.

## Adding one

A line in `Sound`, and whoever makes it calls `Mixer.once` where it happens or `Mixer.hold` every frame it goes on. The tests measure its
placeholder by themselves.

## Checked, and not

`--tests 'com.example.abyss.sound.*' --tests '*DinTest'`. The placeholders are measured: none goes over 0.8 of the most there is, all are
about as loud, loops don't jump where they begin again, little is above 6 kHz, no two are alike. The rules are tested against speakers that only count.

Whole scenes were played through OpenAL into memory once and measured (2026-12-23): from −38 dB on the calm surface to −22 dB next to the biggest
fall, highest peak 0.49, nothing clipped, 25 at once at the most. **What they sound like has not been judged by anyone's ears.**

Not there yet: rubble, blasts and the other powers, things picked up and used but for lights, trade, the surface's animals, voices, the plants.
