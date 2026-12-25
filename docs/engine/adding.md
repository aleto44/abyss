# Adding a creature, or a weapon

What to say about a new creature or a new weapon so that it can be fought (with) like all the others. Forgetting one of these doesn't compile, or fails a test that names what is missing.
What the rules are for: [`fighting.md`](../game/fighting.md). How it works: [`architecture.md`](architecture.md#a-blow-playflick-playblade-lifeswing-lifecut).

Two questions are kept apart everywhere. **Is the weapon thrown back?** And **how much of the blow is felt?** A hammer bangs off a plate and still hurts whoever wears it. Both answers are in one table, `life/Hide`: what each way of hitting
(`Cut.Way`) does to each material. Neither a creature nor a weapon has rules of its own for the other.

## Adding a creature

Its figure, its home and what it does come first: [`creatures.md`](creatures.md#adding-one), and [below the forest](creatures.md#adding-one-down-there) with who eats it and whom it eats. Then `mob/Hurtable`, which every `Mob` implements and which has no defaults (a `Deep` answers the first four with its `Anatomy`):

| Method | The question |
|---|---|
| `hide(spot)` | What is it made of there? `FLESH`, `FUR`, `FEATHERS`, `THICK` (weight sinks in), `HORN`, `SHELL` (cracks), `PLATE` (dents), `CLOTH` (nothing to hurt) |
| `part(joint)` | Which part is that: `HEAD`, `TRUNK`, `TAIL`, `LEGS` and up, `WINGS` and up? A leg that is lower down belongs to its leg |
| `hangs(joint)` | What comes off with it, itself first? `null` if it never comes off |
| `holds(joint)` | What does it hang on? What hangs on something other than the body is thin, comes off at one heavy blow, and dangles when it is broken |
| `thrown(part, left, ahead, how)` | How does it flinch when it is hit there? |
| `reels()` | How does it look while it staggers? |
| `lame()` | How fast does it still get on, with what it has lost? |
| `maimed(by)` | It lost a limb, and lives. Does it run, or turn on them? |
| `dies(by)` | What does it let go of? |
| `knows(q)` | Has it noticed them? If not, the first blow goes far deeper |
| `attacks()` | Everything it attacks with. An empty list for what never does |

Each `Attack` says what it does it with (gone, it can't do it any more; hurt, it does it weakly; and a weapon in the way hurts that), what it does to whoever it gets, whether a weapon in its way turns it or only slows it, and whether it is big
enough to knock somebody down or a weapon out of a hand. It has to land through `Pit.hit`, never on a player directly. That is where the roll, a weapon held up and a braced spear are asked about.

- `weight()` decides how far it is thrown, by a shove too. Something of 6 hardly moves, and whoever pushes it goes back themselves.
- If running onto a braced spear should do more to it than stop it, override `halted(by)` (`Ox`: it stands dazed, then the whole herd is off).
- It hurts when it touches, not when it is near: ask `gets(q, ATTACK, sure)` before `Pit.hit`, and let it dart or lunge at them (`pushed`) if it wouldn't get there. `MobsTest` looks at every hit in it, and fails if nothing of the creature was on whoever was hurt.
- Put a new `Home.Kind` at the **end** of that list. Where all the others live, and what each of them is like, is drawn from their place in it; one put in the middle changes every creature after it.
- What it does before an attack has to be seen. Nothing lands without a posture that says so.

**Then:** `--tests '*WeaponInteractionTest'` (~10 s). It takes every `Home.Kind`, hits every piece of it with every weapon, quick, heavy and thrust, sends every attack against a weapon held up, and says which creature, which piece and what is
missing. In the game: its name in `mob/Called`, for `/spar NAME` and `/creature NAME`. On film: a scene in `core/FightClips`, with the weapon that should matter most to it.

## Adding a weapon

1. **A line in `life/Weapon`,** and nowhere else. Anything that swings, throws, blocks or is hit asks there:

   | | |
   |---|---|
   | `swung`, `thrust` | What it does either way: `EDGE` cuts, `AXE` cuts with weight behind it, `POINT` goes in, `PICK` goes in with weight, `WEIGHT` breaks, `BLUNT` hurts and that is all |
   | `reach`, `quick`, `heavy` | Blocks from the eyes, no further than an arm, the thing itself and a step get (`ContactTest` says if it is too much), and seconds from one blow to the next. Compare the table in [`fighting.md`](../game/fighting.md#weapons) |
   | `lug` | What it weighs on the arm: below 0 it flicks, 0 is a sword, 1 pulls you after it. Wind-up, the lean of the body and how it comes to rest follow from this |
   | `heft` | How much weight an edge has behind it, against plates and shell |
   | `grip` | One hand, or two and where they are. `turned` for what is held by its other end |
   | `still` | What a click without a flick is: a stab, a blow from above, a hook |
   | `flies` | Thrown: over and over, point first, or not at all |

2. **What only some do** are a few questions in the same file: `brittle`, `roundabout` (goes round what is held up), `sticks`, `braces`, `guards`, `spares`, `ways` (the blows of those who have no mouse).
3. **How it looks** in `life/Things`, on the cubes' grid (thinner than one cube shows as nothing). A thing with the grip `HAFT` that is long enough is in a blow's way by itself (`life/Steel` works out its line from the figure).
4. **How fast it flies** in `item/Numbers.thrown`, if it is worth throwing. What it hurts is `Numbers.harm`.
5. **If it swings like nothing there is,** a path of its own in `life/Swing`, as the flail's end that comes late.

**Then:** `--tests '*WeaponTest' --tests '*ContactTest' --tests '*WeaponInteractionTest' --tests '*SwingTest'` (~15 s). A thing with a handle that isn't in `Weapon` fails there. It needs nothing else to be tried or filmed: `/spar person NAME`, and the clips
`fight-NAME` and `fight-NAME-eyes` are there by themselves. Look at both. The arm has to reach a shoulder all the way through, and the weapon must not go through the body that holds it.

## A new material, or a new way of hitting

A constant in `Hide` or `Cut.Way`. The table is a `switch` without a `default`, so it doesn't compile until every pair has an answer.
