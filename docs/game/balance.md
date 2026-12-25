# Balancing

How the numbers of the game are tuned: what things cost, how many artifacts lie in each layer, how rare they are and where each may lie. Alex asked for it on
2026-12-23: something that makes the numbers easy to turn, and that plays out games and trips from assumptions, not by running the game.

## The simulator

`balance/` plays out some 600 careers of 60 hours in under a second and says what they come to: what a trip earns, when the first artifact of each rarity
turns up, what each layer is worth, and which goals are met.

| Run | Does |
|---|---|
| `./gradlew balance` | Takes the numbers from the game's code, prints the report and writes `build/balance/report.txt` and `index.html` |
| `./gradlew balance -Pset=store.markup=4,pays.common=100` | The same with some numbers changed, for this run only |
| `./gradlew balance -Psweep=store.markup=2..6` | Every goal at nine values of one number |
| `./gradlew balance -Ptune` | Looks for the fewest and smallest changes that meet the goals, and prints them |
| `node balance/run.js --list WORD` | Finds a number by name. The other options work here too, as `--set`, `--sweep` and `--tune` |
| `./gradlew balanceData -Pmeasure=floor` | Counts again what lies in the abyss (about a minute and a half). Needed after a change to the terrain or to where `Finds` puts things |
| `./gradlew balanceData -Pmeasure=ruins` | Counts again what is in the ruins (a few minutes). Needed after a change to where they stand (`world/gen/places`) or to what is left in them (`Leavings`). `-Pmeasure` alone does both |
| `node --test balance/model.test.js` | The simulator's own tests |

`index.html` is one page with a slider for each number, the same model behind it, and a button that tunes. What is changed there stays in the browser: its last
section gives the changes as text.

**Nothing here changes the game by itself.** Numbers that are agreed on go into `item/Numbers` and `item/Finds` by hand.

## Where the numbers come from

| File | What | Changed by |
|---|---|---|
| `balance/game.json` | Prices, chances, shares and artifacts, as the game's code has them (`item/BalanceData`) | Written on every `./gradlew balance` |
| `balance/measured.json` | Near the shaft, on three seeds: how much floor each layer has, and in how many places a find could lie | `balanceData -Pmeasure=floor` |
| `balance/ruins.json` | On the twelve seeds of [`shelters.md`](shelters.md#how-often): how many ruins a layer has (`ruins`) and how many of them near the shaft (`near`), how many lie within 45 blocks of one way down through it (`met`), and what one holds on average: artifacts, small finds, coins, and gear at what a trader pays for it, with the room it takes (`slots`). Ten ruins of each layer are looked into on every seed, and each box drawn 60 times over, so that no lucky one weighs much | `balanceData -Pmeasure=ruins` |
| `balance/settings.json` | Guesses about players, prices the game hasn't got yet, the goals, and `changes` to try for longer than one run | By hand |

## What a career is

A player makes one trip after another. Before each they buy gear, and perhaps a relic from the store. They go on into the next layer if they dare and have
enough artifacts for it, or else wherever pays best of what they know. How long they look about, how much floor they see in that time and how many places for finds that floor has give
what they find; places already searched are empty from then on. Some trips end in death, and some bodies are never fetched. What comes up is kept if they haven't got it, and sold otherwise: at the hall, or at the
port when the better price is worth more than the time the walk takes. From the Cloud Floor down they set out from a base.

They also come upon ruins: the first time through a layer some of those near one way down (`ruins.seen` of them), on later trips a few more, until there are none left. What one holds is
what the game puts there, on average, and its artifacts are never rarer than the game allows so deep. The gear in it gets what room is left in the bag.

Three kinds of player (careful, usual, bold) differ in how soon they go deeper, how fast they are, how much they notice and how often they die.

**What it can't tell:** whether any of it is fun, and anything that depends on where exactly things lie. The guesses about players matter most. The biggest is `search.floor`, how much floor somebody
looks over in a minute: with twice as much, a purchase takes less than half as many trips. Three findings about the numbers before
2026-12-23 held from half to twice that guess: the poor layers, the coins left over and how rarely anything legendary turned up. Once people have played, their trips should replace the guesses.

## The goals (proposed)

First guesses, to be changed freely in `settings.json` or on the page.

| Goal | Wanted |
|---|---|
| First artifact | Within half an hour to 2 hours |
| First unique | 8 to 18 hours |
| Different artifacts owned after 20 hours | 7 to 11, set when there were 18 to find |
| Early trips to afford a common relic in the store | 1.5 to 3 |
| Gear, of what an early trip brings | 8 to 25% |
| Income an hour, hours 30–40 against 4–12 | 1.8 to 4 times |
| A layer's worth against the one above | At least 80% |
| Sales worth the walk to the smuggler | 15 to 45% |
| Players who ever find something legendary | 15 to 50% |
| Coins never spent | 5 to 40% |

## The numbers now in the game

Alex took the tuner's numbers on 2026-12-23 as a start, to be refined. They met nine of the ten goals then, and the tenth was at its edge: the Splinters are worth 80% of the Cloud Floor above
them. The ruins were guesses at the time. Since they are counted the first unique comes too late ([below](#what-ruins-bring)), so it is eight.

| Number | Before | Now | Where |
|---|---|---|---|
| Chance of an artifact, the Edge | 5% | 3.3% | `Finds.artifacts` |
| Forest Depths | 9% | 6% | |
| Cloud Floor | 18% | 9.8% | |
| The Splinters | 20% | 8.9% | |
| Oceania | 16% | 18% | |
| Share that is unique at the very bottom | 20% | 7.2% | `Finds.shares` |
| The hall pays for a common, a rare | 120, 450 | 98, 550 | `Numbers.ARTIFACT` |
| A relic in the store, against what the hall pays | 2.5 times | 5.6 times | `Numbers.SOLD_ON` |

Two of the tuner's changes are no numbers of the game's, but things it still has to give. Until it does, they stand under `changes` in `settings.json` and the goals they
carry are not really met:

- **Hints to the two legendary artifacts** (`legend.help`), so that somebody comes on them 2.8 times as often as by blind luck. Without, about 6% of players ever find one.
  That was reckoned with one place in the world for each. In a world for one there are two since 2026-12-24 (`Party.gold`), which the simulator doesn't know yet and nothing was tuned for: at the next tuning, count the places and see what of `legend.help` is still needed.
  All the numbers here are for a world made for one (`Party.ALONE`). What 2 and 3.5 times as much to find does to a party of four or eight is a guess that nothing has checked.
- **More to spend on** (`cost.other`): materials, clothes and mending for a tenth to a sixth of an hour's income before each trip.

What the numbers don't cure:

- **The Throat is picked clean within an hour,** and the Drain in about one. Both are narrow, and hold few places at all.
- **Commons repeat a lot:** each of the nine turns up about five times in 60 hours. More kinds of common artifacts would help more than any number.
- **Uniques are hardly rarer at the top than at the bottom** (3% against 7% of artifacts). Which layers each may lie in would do more for a deep layer than its chance.

## With all the artifacts in

On 2026-12-25 the kinds went from 29 to 62: nine common, 30 rare, 19 unique, four legendary. No number was turned for it. What the simulator says of it:

| | Before | Now |
|---|---|---|
| Different artifacts after 20 hours | 11 | 12, one more than the goal wants, which was set for 18 kinds |
| After 40, and after 60 | 18, 23 | 22, 31 |
| How often a certain common one turns up in 60 hours | 7 | 5.5 |
| A certain rare one | 2.5 | 1.2. Two of three players ever find it |
| A certain unique one | 0.8 | 0.2. One player in five ever finds it |
| Players who ever find something legendary | 16% | 30%, since there are four |
| First unique | 19 hours | 20 |
| Early trips to afford a common relic in the store | 2.4 | 2.6 |
| Earned after 60 hours | 40,800 coins | 31,400 |

- **Two players hardly ever have the same things.** Whoever wants one certain unique artifact may never see it.
- **The same goals are missed as before,** and the one about 20 hours by one artifact. Whether that goal moves is Alex's to say.
- **Half a Door is worth what any legendary one is, as a pair.** Until then the hall paid for each half as for a whole one.
- Small finds are now one of seven kinds, each worth the 14 coins they always were.

## What ruins bring

What earlier delvers left behind ([`shelters.md`](shelters.md)) was a guess here until it was built: 1.4 ruins the first time through a layer, an artifact in every fourth, 20 coins in one near the top and 100 at the
bottom. Since 2026-12-23 it is counted in the game's own worlds. Coins are what a ruin has least of. Most of its worth is artifacts, in the Edge gear.

| Layer | Near one way down | Artifacts in one | One is worth, guessed | Counted |
|---|---|---|---|---|
| The Edge | 2.5 | 0.06 | 85 | 29 |
| Forest Depths | 2.5 | 0.09 | 94 | 54 |
| Hanging Gardens | 2.4 | 0.13 | 103 | 61 |
| The Throat | 2.1 | 0.12 | 118 | 53 |
| Cloud Floor | 2.0 | 0.29 | 141 | 146 |
| The Splinters | 1.7 | 0.34 | 160 | 182 |
| Upside-Down Forest | 1.7 | 0.28 | 168 | 167 |
| Oceania | 2.2 | 0.37 | 186 | 210 |
| The Drain | 1.6 | 0.41 | 204 | 238 |
| The Boiler | 2.5 | 0.64 | 216 | 367 |

A player opens about 50 of them in 60 hours. About one artifact in twelve comes out of a ruin, and a sixth of what an hour brings (hours 30 to 40; as it was guessed, a quarter).

- **The first unique comes after some 19 hours,** one later than wanted (20 before the hall's prices were made the same for everyone, 2026-12-24); with the guesses it was 17. No ruin above the Cloud Floor has one, and those near the rim have few artifacts at all. The other
  goals stay as they were.
- **Two guesses are left, and neither decides a goal:** how many of the ruins near the way somebody notices (`ruins.seen`, 0.6; tried from 0.3 to 1) and how much of the gear in them they carry off
  (`ruins.gear`, half; tried from none to all).
- **What would bring the first unique back under 18 hours,** either of them: artifacts in the Edge from 3.3% to 5%, which is what the tuner asks for and what they were before; or uniques at the very top
  from 3% to 4% of artifacts. Neither is in the game.

## Open

- The first unique, an hour late: change one of the two numbers above, or the goal. The simulator knows the hall's prices now (flat, and a fifth more for what is new, `pays.new`): with them nothing else moved out of its goal, so none of the prices needs another number.
- Which goals are right.
- Which layers each artifact may lie in. Today every one can lie anywhere; the page has a from and a to for each.
- Gear at the harbour: the game has prices for it now that the simulator doesn't know. What the leader pays for the second and third of a kind is settled: the same as for the first (2026-12-24, [`economy.md`](economy.md#decided)).
- What a "?" pays. Both the hall and the smuggler buy them (decided 2026-12-23); 80% of the plain price is a guess.
- Shelters, gear, blood relics and other things to buy are guesses too.
