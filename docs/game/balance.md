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
| `./gradlew balanceData -Pmeasure` | Counts again what lies in the abyss (about a minute and a half). Needed after a change to the terrain or to where `Finds` puts things |
| `node --test balance/model.test.js` | The simulator's own tests |

`index.html` is one page with a slider for each number, the same model behind it, and a button that tunes. What is changed there stays in the browser: its last
section gives the changes as text.

**Nothing here changes the game by itself.** Numbers that are agreed on go into `item/Numbers` and `item/Finds` by hand.

## Where the numbers come from

| File | What | Changed by |
|---|---|---|
| `balance/game.json` | Prices, chances, shares and artifacts, as the game's code has them (`item/BalanceData`) | Written on every `./gradlew balance` |
| `balance/measured.json` | Near the shaft, on three seeds: how much floor each layer has, and in how many places a find could lie | `balanceData -Pmeasure` |
| `balance/settings.json` | Guesses about players, prices the game hasn't got yet, the goals, and `changes` to try for longer than one run | By hand |

## What a career is

A player makes one trip after another. Before each they buy gear, and perhaps a relic from the store. They go on into the next layer if they dare and have
enough artifacts for it, or else wherever pays best of what they know. How long they look about, how much floor they see in that time and how many places for finds that floor has give
what they find; places already searched are empty from then on. Some trips end in death, and some bodies are never fetched. What comes up is kept if they haven't got it, and sold otherwise: at the hall, or at the
port when the better price is worth more than the time the walk takes. From the Cloud Floor down they set out from a base.

Three kinds of player (careful, usual, bold) differ in how soon they go deeper, how fast they are, how much they notice and how often they die.

**What it can't tell:** whether any of it is fun, and anything that depends on where exactly things lie. The guesses about players matter most. The biggest is `search.floor`, how much floor somebody
looks over in a minute: with twice as much, a purchase takes less than half as many trips. Three findings about the numbers before
2026-12-23 held from half to twice that guess: the poor layers, the coins left over and how rarely anything one of a kind turned up. Once people have played, their trips should replace the guesses.

## The goals (proposed)

First guesses, to be changed freely in `settings.json` or on the page.

| Goal | Wanted |
|---|---|
| First artifact | Within half an hour to 2 hours |
| First unique | 8 to 18 hours |
| Different artifacts owned after 20 hours | 7 to 11 of 18 |
| Early trips to afford a common relic in the store | 1.5 to 3 |
| Gear, of what an early trip brings | 8 to 25% |
| Income an hour, hours 30–40 against 4–12 | 1.8 to 4 times |
| A layer's worth against the one above | At least 80% |
| Sales worth the walk to the smuggler | 15 to 45% |
| Players who ever find something one of a kind | 15 to 50% |
| Coins never spent | 5 to 40% |

## The numbers now in the game

Alex took the tuner's numbers on 2026-12-23 as a start, to be refined. They meet nine of the ten goals, and the tenth is at its edge: the Splinters are worth 80% of the Cloud Floor above them.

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

- **Hints to the two artifacts that are one of a kind** (`legend.help`), so that somebody comes on them 2.8 times as often as by blind luck. Without, about 6% of players ever find one.
- **More to spend on** (`cost.other`): materials, clothes and mending for a tenth to a sixth of an hour's income before each trip.

What the numbers don't cure:

- **The Throat is picked clean within an hour,** and the Drain in about one. Both are narrow, and hold few places at all.
- **Commons repeat a lot:** each of the five turns up about eleven times in 60 hours, each rare four times. More kinds of common artifacts would help more than any number.
- **Uniques are hardly rarer at the top than at the bottom** (3% against 7% of artifacts). Which layers each may lie in would do more for a deep layer than its chance.

## Open

- Which goals are right.
- Which layers each artifact may lie in. Today every one can lie anywhere; the page has a from and a to for each.
- What the leader pays for the second and third of a kind, and gear at the harbour: the game has prices for them now (`FIRST_OF_ITS_KIND`, `EACH_AGAIN`, `HAD_ENOUGH`) that the simulator doesn't know
  yet. Teach it those, then tune again.
- What a "?" pays. Both the hall and the smuggler buy them (decided 2026-12-23); 80% of the plain price is a guess.
- Ruins are built and counted now ([`shelters.md`](shelters.md#how-often)), but the simulator still has its guesses (`ruins` in `settings.json`): 1.4 to a layer, a quarter of them with
  an artifact, 20 coins in one near the top and 100 at the bottom. It is 1.6 to 2.6 to a layer, from one in thirty with an artifact in the Throat to every other one in the Boiler, and 0 to
  11 coins. Put those in, then tune again.
- Shelters, gear, blood relics and other things to buy are guesses too.
