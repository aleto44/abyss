# Game modes, death and co-op

What a player loses when they die, how they come back, and how players look after each other. Design intent from the
2026-12-21 workshop and Alex's decisions of 2026-12-22, subject to change; what stands in the game is under [Built](#built). Whoever the guards
bring down isn't dead: they wake at the edge of town with everything but what was in their hands, less what they owed. Whoever
another delver knocks out below wakes where they fell ([`delvers.md`](delvers.md)).

## The blood relic

There is a relic that, given a drop of a delver's blood, can make that delver again, if the abyss finds them worthy. It is why anyone comes back.

- **One stands in the town.** At the start of a Normal world somebody explains what it does. Whether the new delver
  gives it a drop of blood is up to them ([`first_minutes.md`](first_minutes.md)); from then on that is where they wake.
- **There are portable ones,** bought or found. A player puts one down at a camp and gives it blood, and once it has taken root that camp is a
  place to come back at. This is what makes a deep base worth building.
- **Being made again is seen.** The body is built up voxel by voxel inside the relic, from the heart outwards, and steps out of it.
  Drawn, moving, under "Coming back" in [`mockups/delver.html`](mockups/delver.html).
- **In a Hard world there is none,** and nobody mentions one.

It has no name yet. "Blood relic" is what the docs call it.

### Who it brings back

Decided by Alex, 2026-12-26. Without it every delver in a Normal world would be immortal, robbers too.

- **Only those the abyss finds worthy are made again.** Anybody can give their blood; most who did stayed dead.
- **Every player is worthy.** So are some keepers of the shelters, which is how they have lasted so long ([`keepers.md`](keepers.md#keepers-and-the-blood-relic)). Other delvers and the town's people aren't.
- **Nobody knows what it goes by.** It isn't goodness.
- **Nobody knows beforehand.** The town tells a new delver to give blood and hope. The first time a player steps out of the relic, people take notice.
- **The names cut into the stone** of the relic's chamber are those who gave blood and never came back.

In the game the fitter says so (`play/FitterWords`), the note on the wall (`play/Notices`), Wendel's note in the ledger (`item/Ledger`) and the relic's own words (`item/Kind`, `item/Journal`). The first two times the town's relic gives a player back, whoever stands about calls out,
and a few people have something to say about it afterwards (`Keepers.marvels`).

### It has to take root

Alex's rules, 2026-12-22. They are there so that a relic makes a base worth building, and can't be put down in front of every risky jump.

- **A portable relic only works when it is rooted.** Set down, it grows its legs into the ground, and until that is done nobody can wake at it.
  First guess: 20 minutes of play. It starts to glow as it goes, so how far along it is can be seen.
- **In a bag it is asleep,** whoever carries it.
- **Picking it up puts it back to sleep.** Set down again, it has to root again.
- **It never forgets.** Everyone who gave it blood stays linked, however often it is moved.
- **Rooted, it has no limit.** Anyone linked to it can come back at it as often as they die.

What keeps coming back from being free is what stays behind: the delver wakes with nothing they were carrying ([below](#the-modes)).

### Choosing where

A delver who is linked to more than one rooted relic picks where to wake. They see the abyss cut open, with a drop of
blood glowing at each of their places, how deep each is, and where the body they just left is lying. One press, and
the view falls down the shaft to that place.

**The map only shows where that player has been.** Everything else is dark: no outline, no layer names, and nothing that gives away how much
is left. Someone who has only been on the surface sees the town and the rim, and black below it.

- **The picture is scaled to what they know,** so how tall the dark is says nothing about how much further down it goes.
- **Being told isn't being there.** What friends share ([below](#shared-knowledge)) doesn't light the map up; going there does (proposed).
- **A relic a friend has rooted somewhere they have never been** is a drop alone in the dark, with no depth (proposed).

## The modes

There are two for now, Normal and Hard (Alex, 2026-12-22). No death ends a world, and a world's mode never changes. A world has one mode, chosen when it is
made, and everyone in it plays by it. They differ **only in what death takes**; creatures, falls and heat are the same in both.

| Mode | When you die, you lose | What happens next |
|---|---|---|
| Normal | **Everything you carry:** the bag's contents, your coins, and your tools and utility artifacts, hooked on or in hand | You are made again at a blood relic you choose, with your augments and what you know |
| Hard | **The delver** too: the augments for good, and the knowledge book until you fetch it | There is no relic. You start again in the town as a new delver |

**Why Normal takes the tools.** Waking in town with everything would make dying a quick way home. Normal can be this hard because the
relic is there: a base with a rooted relic, and spare tools in a chest, is how a player makes death cheap, and they have to build it.

**Choosing one.** The player is asked a question, not handed two difficulty names: *"When you
die, what do you lose?"* with the answers **What you carry** and **Who you are**, a sentence
under each, and the first picked already. The names Normal and Hard appear nowhere in the game: a
world's book says in a sentence what death takes there.

## Hard

- **There is no blood relic,** in the town or anywhere else. Apart from that it is the same game.
- **You come back as a new delver** in the town, with nothing but the helmet and the bag every delver is given. The dead one's name goes on the
  Wall of Names.
- **The same goes for whoever never gave the relic any blood** in a Normal world. Nobody can make them again, so somebody new starts, as here.
- **The world goes on, and everyone keeps playing.** Bases, chests, routes and the master book are all still there. One player's death takes nothing
  from the others.
- **The old body waits,** however long it takes. Its things can be fetched, and its knowledge book too: picking that up gives the new delver
  everything the old one knew. Only the augments are gone for good.
- **Finding it is meant to be hard.** Nothing marks it: no map, no arrow, no depth. What leads back is the player's own memory of the way, so someone
  who really knows their way around can do it, and someone who was lost when they died probably can't.
- A base is worth building here too: it is what one delver leaves the next.

## Downed, then dead

With another player in the world, someone who would die goes down first. A friend who reaches them
in time gets them back up; otherwise they die, by the world's mode. How long that takes is open.
Alone, there is no downed state.

## Sharing a blood relic

One portable relic works for a whole group.

1. **Give it blood.** Each player interacts with the relic themselves, once. It can be standing somewhere, or be in another player's hands: they
   hold it out, and you interact with it there. Nobody can be linked without doing it.
2. **Put it down** in a base or on bare ground, and let it take root.
3. **Wake there.** Any linked player who dies can choose it.

Any player can pick it up and move it. While it is in a bag or still rooting, nobody in the group can wake at it.

## Shared knowledge

What the book holds, and that nothing in the game needs it, is in [`knowledge.md`](knowledge.md).

Players in a party who are close together share what they know: everything one has learned about
artifacts, places and creatures goes to the others, by itself, and so do the notes they wrote in their books. It takes being near, so what a
split-up group has learned meets when they do. A delver who lost it all learns it back by reaching a friend.

## The master book

A book is kept in the village, in the delvers' house, one for the world. A delver back at the top writes what they know
into it, and any delver can copy from it into their own. What is written there survives any death,
so dying only loses what was learned since the last trip up.

## Getting your things back

Nobody brings a body up for you: its things stay where it fell until a player goes for them. **There is no time limit,** in either mode. The layer
grows over a body slowly, so a late trip means tearing that off, and a very late one digging, but nothing on it is ever lost
([`destruction_and_regrowth.md`](destruction_and_regrowth.md#buried-never-lost)). Dying again leaves another body and doesn't clear the first. That
works because no obstacle has only one way past it ([`artifacts.md`](artifacts.md#the-sandbox)), so
losing an augment never makes a place impossible to reach again.

## Built

Normal since 2026-12-23, Hard and giving the blood yourself since 2026-12-24, for one player.

- **A world's mode** is asked when it is made ([`inventory_and_ui.md`](inventory_and_ui.md#the-shelf-of-worlds)), and never again. Every world from before is Normal, and everybody in it has given their blood already.
- **In Hard** no blood relic is about: the stone in the house's chamber has the oldest helmet on it instead, the store sells none, none lies in the abyss, and neither the boards nor the people speak of one.
- **Dead for good.** The view goes outside the body and it falls, as in Normal. There is no map to choose from: it gets dark, a chisel taps, and somebody else sits in the delvers' house ([`first_minutes.md`](first_minutes.md#the-next-one)). They have the helmet
  and an empty bag, no augments, nothing hurt, and an empty book. The town has nothing against them. What the hall holds in savings and has bought, chests, bases and the ledger are as they were.
- **The old body** lies where it fell, for good, with everything and the book. Looked at, it says "NAME's book" with E: reading it gives the new one all the old one knew, and what they wrote, in their hand.
- **The Wall of Names** has the names of a world's own dead cut into it, twenty at most to be read. Each delver is called something, out of 55 names; nobody asks a player for one.

- **The town's relic** stands in a chamber of its own behind the delvers' house ([`town.md`](town.md#the-delvers-house)), set apart and well kept, because being made again is nothing anyone wants. Nobody is linked to it until they give it a drop of blood (E): one hand pricks the other and the stone drinks it.
- **Dying.** The view goes outside the body, which falls over and stays with everything: hands, hooks, bag, coins and what was worn over the augments. Then the abyss is shown cut open, lit only where you have been, with
  a drop at every place you can wake, how deep each is, and where the body lies. You choose one and the view falls to it.
- **Being made** takes five seconds: the body grows cube by cube from the heart outwards, inside the relic, and steps out with the helmet, an empty bag, the augments and nothing hurt.
- **A portable relic** is set down with a right click, given a drop of blood with E, and roots in 20 minutes of play, wherever it stands: in a base or not, watched or not. Its legs sink into the ground as it does. Only then is it a
  drop on the map. Taken up, or if the ground under it goes, it sleeps and has to root again; the blood stays in it. The hall's store has one a day ([`economy.md`](economy.md#built)).
- **The master book** lies in the delvers' house ([`knowledge.md`](knowledge.md#built)). In Normal nobody loses their own, so it is of use at the start, for what earlier delvers left in it, to whoever comes after somebody who is dead for good, and once there are friends.
- **The body waits** for good, however many there are. Looked at, it opens like a chest (E), and R takes back all there is room for. Clothes and hooked things go back where they were.
- **The layer grows over it** (2026-12-26). It creeps over the body first, in about two and a half days of the layer's pace: moss, leaves and vines in the forests, grit in the Throat, a white crust in Oceania, pale crystals in the Boiler. Once it holds
  the body, E tears at it, a handful at a time, three pulls with bare hands and two with something that cuts, and only then does the body open. Left longer, the ground closes over it as a low mound. Then it has to be dug out, which takes most of the
  growth along with it. What is torn off grows again if the body is left. Nothing on it is lost, and it stays where it lay. Other delvers' bodies are grown over the same way. How: [`regrowth.md`](../engine/regrowth.md#over-the-dead-shrouds).

## Open

- Whether 20 minutes is right for rooting, and whether time counts while everyone is asleep or away.
- What a portable relic costs (now 2,500 coins, one a day), and whether the abyss can grow over one or a creature break it. Proposed: it can, like
  anything left down there, so where the camp stands matters; its drop then goes out on the map.
- What a delver wakes in: proposed, the helmet and an empty bag, for both are made again with the body. Things worn over the augments
  stay with the old body like everything else (proposed).
- What happens in Hard when a player drops out by losing their connection while in danger.
