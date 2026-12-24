# Money and trade

What a player sells, to whom, and what the money buys. Design intent from Alex's workshop of 2026-12-22, built on 2026-12-23 ([below](#built)). The goods the
townspeople carry about are another matter, and are ([`town.md`](town.md#where-things-come-from-and-go)). The coin, the smuggler and their
contact are drawn under "Money" in [`mockups/delver.html`](mockups/delver.html).

## Decided

- **Money is coins, minted by the leader** in the town hall.
- **Relics are sold to him, through the town hall.** That is the ordinary way, and it is close to the pit.
- **A smuggler at the port pays more.** The price of the better price is the way there: the port lies on the far side of the crater wall, a long walk with a
  full bag. Going there every time is the drawback.
- **What is sold is gone.** It gets shipped out or eaten, and which one doesn't matter. It never turns up in the store again.
- **Coins drop on death.** They stay with the body like everything else that was carried, and can be fetched
  ([`modes_and_death.md`](modes_and_death.md#getting-your-things-back)).
- **Nothing happens if you are seen selling to the smuggler** or their contact (2026-12-23). The guards don't care who buys a relic.
- **The smuggler has a name** like anybody else in town, a random one (2026-12-23).
- **The hall and the smuggler both buy a "?"** (2026-12-23). What it pays isn't decided.
- **For sale:** standard equipment ([`tools.md`](tools.md)), building materials, clothing, and common, rare and epic relics.

### The smuggler's trust

- **It is hidden.** Selling to the smuggler builds it, by the value of what was sold, not by how many things. Nothing on screen says so.
- **With enough of it, they let you in on something:** they have someone in the town who can get things onto the ropeway unseen. From then on you can hand
  your finds to that contact and be paid there, without the walk.
- **A party shares it.** What one has sold counts for all of them, and the contact deals with all of them.
- **Nobody in a party gains by selling first,** 2026-12-24. The same thing fetches the same at the hall however many of it were sold, by whomever and in whatever order, and what something new is worth goes
  to everybody alike. So there is no reason to run ahead with a find, nor to hide one. This replaces prices that fell with every one of a kind (decided 2026-12-23).

## Proposed details

- **Epic means purple,** called unique in the older notes. A legendary relic (gold) is never for sale: the only way to have one is to find it ([`artifacts.md`](artifacts.md#built)).
- **The store's few relics come from other delvers** and change from day to day. They cost several times what the hall pays for the same thing, so finding
  one is always better than buying it.
- **Prices to start from:** for a relic the hall buys for 100 coins, the smuggler pays about 150 and the contact about 125, because the contact
  takes a share. Both always pay more than the hall. So the walk is still worth it with a very good find, and the hall is for when you are in a hurry.
- **Savings:** coins can be left in a chest at a base, or with the clerk at the hall.
- **Trust can be heard.** The smuggler says little at first, then asks where things came from, then uses your name. A player can tell it is
  going somewhere.
- **They deal with anybody:** the smuggler and the contact also trade with someone the town has turned on, when nobody else will.
- **How it goes unseen:** relics the hall has bought go to the port along the path, on people's backs and under guard. The ropeway carries
  supplies up and goes back with empty crates, and nobody looks in an empty crate.
- **Something new pays a little more,** because the leader wants what he hasn't tasted, and everybody in the party gets that little more. It is a reason to look for new things and none to race.

## Built

Since 2026-12-23. Every number is in `item/Numbers`, and none of them is decided.

- **The leader** sits in the hall and buys for himself: E, "I brought you something." He takes it out of your hand and eats it in front of you, and it can be seen going down. The clerks at the
  desks buy for him at the same prices. He turns to whoever is before him. Nobody can hurt him or rob him, and trying is a crime like hitting a guard.
- **Prices at the hall:** 98, 550, 1,600 and 9,000 by rarity ([`balance.md`](balance.md)). Every one of a kind pays the same, the first and the tenth. A "?" is bought too; a
  known one brings a quarter more.
- **Something new to him:** the first artifact of a kind the party sells to the hall brings a fifth of its plain price on top, and that is paid to **every** member of the party, not only to who sold it. It is the same whether the artifact was known. Somebody who
  wasn't there gets theirs from the leader or the scribe the next time they talk to either. Who joins later gets it for what is new from then on. What is worth selling where doesn't change by it: the contact and the smuggler still
  always pay more. Alone, one simply gets a fifth more for a first find.
- **The store** is the clerks': rope, lanterns, hammer, pick, pegs, splints, bars, boards, cloth, clothes, two spools of Mending Thread and a few other common, rare and epic relics delvers brought up, at 5.6 times what the hall pays, and one blood relic at 2,500 coins.
  All of the clerks sell off the same shelf, and it is filled again at sunrise. One of them is there all night.
- **Savings.** A clerk keeps coins ("About my coins."). They are safe from dying, and can only be had back there.
- **The smuggler** ("Name, pedlar", which is what the town takes them for) stands behind the port's houses, wherever on that seed is furthest from its streets, with a coat full of finds. They pay 1.5 times what the hall does. Something stolen
  fetches 40% of what it would. They also sell what the hall won't to just anybody: a sword, blasting powder, and a find a day.
- **Trust** counts the coins they have paid out: 800, 2,000 and 3,500. It is only to be heard in how they talk. They never ask for a name and give you one of their own ("Lantern", "Saltfoot"), the same for good.
- **The contact** sees to the crates at the ropeway station in town, and says nothing but that until the smuggler has told you of them. Then they pay 1.25 times.
- Both deal with anybody the town is after, and both buy a "?" like the hall does, a known one for a quarter more. A guard looking on changes nothing.
- People at the port hint at it, if asked about the way down.

## Open

- What things cost, measured against what a normal trip of about an hour brings home ([`concept.md`](concept.md#how-long-things-take)).
- What happens to the smuggler's trust in Hard, when a delver dies and a new one takes over.
- Whether the leader's appetite comes back for something he hasn't had in a long time.
