# Adding a creature, a weapon, or an artifact

What to say about a new creature, a new weapon or a new artifact so that it is like all the others. Forgetting one of these doesn't compile, or fails a test that names what is missing.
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

## Adding an artifact

1. **A line in `item/Kind`:** what sort it is, how much room it takes, its rarity, its name, what it does in a sentence or two, and whether it is blue. From then on it can be found, sold, dropped, saved, and given with `/give NAME`. Its price is its rarity's.
   What is `UTILITY` is carried, an `AUGMENT` grows in, and a `CURIO` is a small find.
2. **Which button does what** in `item/Uses`. It doesn't compile without. The same gesture means the same as everywhere: left strikes, held it fills the ring, right uses it or sets it down, T covers, F shoves, R is for what has grown in. The line at the foot
   of the screen comes from there, and so does [`controls.md`](../game/controls.md): run `item.Uses` to write it anew.
3. **A note** in `item/Journal.about`, as a delver would scribble it, up to 60 letters.
4. **How it looks,** through `life/Things`: `RelicsArms` for a weapon, `RelicsGear` for what is carried, `RelicsFound` for an augment as it is found. What an augment looks like in somebody is in `Growths`, and in `Extras` if it moves by itself.
5. **What it does.** Whatever goes on in the world for a while (something that flies, hangs, burns) is a class of its own in `art/`: it implements `Going`, and asks a `Field` for the world and a `User` for whoever uses it, never the player. That way it does the same
   to people, creatures and the player, whoever holds it. Harm goes through `Field.lands`, so that armor, blood, pain and the town's anger come by themselves. Whose doing it was goes along (`by`): the town and the creatures hold only the player's own against the player. `OthersTest` has somebody of the town use one of each: add yours. Which button starts it is in `play/Arts` (weapons), `play/Handy` (what is carried) or
   `play/Grown` (augments).
   One that has an item out of the hand gives it in `out()`, so that it is saved, and lets it fall in `ends()`, which is also called when whoever it is of dies. In `moved()` it goes along when they
   are elsewhere at a stroke, through the door of a hut.
6. **If it strikes,** it is a weapon as well: [above](#adding-a-weapon).
7. **What it keeps** (how full, how grown, whose) goes into the item itself, with `Item.keeping`. That is saved.

**Then:** `--tests '*KindsCompleteTest'` (~2 s) names every kind that lacks something, `--tests '*ThingsTest'`, and a test of what it does next to `play/HandyTest`, `GrownTest` or `ArtsTest`. In the game `/artifacts` lays all of them out. Write it into
[`artifacts.md`](../game/artifacts.md), and run `./gradlew balanceData` and `./gradlew balance` ([`balance.md`](../game/balance.md)). A new kind changes which kind lies where in worlds that are already there, though not what has been taken from them.

## A new material, or a new way of hitting

A constant in `Hide` or `Cut.Way`. The table is a `switch` without a `default`, so it doesn't compile until every pair has an answer.
