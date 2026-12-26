# Other delvers

Who else is down there, why meeting them is a risk, and what they come to think of you. From the workshop with Alex on 2026-12-24. Most of it is
[built](#built); what isn't is marked as proposed. How a fight with one goes is in [`fighting.md`](fighting.md); the dead ones, and the places they left, are in [`shelters.md`](shelters.md).

## Decided

- **Some delvers are hostile,** on some of the lower levels. People fighting players is a real danger there, by the same rules as everything else.
- **Keeping out of other delvers' way** is an important skill deep down.
- **Sometimes it is a gamble,** about even. They may as well be friendly, and trade with you, or simply give you supplies if they have enough.
- **Reputation:** how you deal with other delvers and with people counts, where it makes sense. Chatting with townspeople doesn't, unless something is built for that one day.

## Built

Each of them leads a life of their own ([below](#their-lives)), and whoever you meet is who they have become by then. About 28 are down there at a time: six on The Edge, seven in the
forest, six in the Hanging Gardens, three in the Throat, one or two each on the Cloud Floor and in the Splinters, and one altogether below that. Nobody on The Edge is after your bag; of all of them a bit over a
third are hostile, some of them openly and some not.

### Their lives

What they live through while nobody is near is played in numbers (`delve/Careers`, one `Life` each), and costs next to nothing: a day of all of them takes a tenth of a millisecond.

- **Something happens to each every few hours:** they find something, let it grow into them, get hurt, go deeper, go home to heal and sell, help somebody, go on together, rob or are robbed, stop for good, or die. What it
  takes goes by how far they have come, what they fight with, how well they are and who is with them, against what lives in that layer.
- **It makes somebody of them.** Whoever is robbed may trust nobody after that, or do the same to others; somebody helped may think better of people. They remember one another, and keep clear of who robbed them.
- **A world begins in the middle of it,** 400 days in. With their beginnings as beginners, it takes one of them about four months to come as far as anybody has.
- **There are always some.** Beginners come from the town as others go: one within a day or so when there are fewer than ten. When only a few of a rank are left, what would have killed one of them leaves them alive, just
  (`Careers.LEAST`). That holds nothing up that you do: kill all who have come far and there is nobody like that for 40 days, and none of the furthest for over 80.
- **Near you their time stands still,** and what comes of it goes back into their life: what they lost, how hurt they are, that they died. Come back within the hour and they are where you left them. A day later they are
  somewhere else, with other things on their hooks; what was between you stays.
- **Whoever dies leaves a body** where they fell, with what they had, unless somebody took it. Those from the last ten days before you came lie there too. The layer has grown over them for as long as they have lain there, as it does over yours
  ([`modes_and_death.md`](modes_and_death.md#built)).
- **They tell only what they went through.** Ask one who is friendly whether they have seen anybody: who robbed them, what nearly had them, who they found hurt, how whoever they went with died. Of anybody else they know
  nothing, and nobody passes on what somebody else told them. Two of three have nothing to tell. After a week they don't speak of it any more.
- **Worlds from before this** have the same new delvers as any other: nothing is kept of the ones who were there.

### Seen from afar

- **Everybody on your layer is somewhere,** all the time, and goes about there, on ground that is really there (`delve/Round`): from place to place at a walk, with a rest at either end. Three of four go along edges that look out over the
  abyss, one in four keeps to the woods and caves.
- **Their lamp is what gives them away.** At night a patch of light goes along the rock on the other side. What is seen is the glow on the trees and ground round it, from up to 2400 blocks off, right across. Most sit by a fire then, in some hollow; robbers and one in three of the rest are still on their way, so a light that moves may be either. It comes out as it gets dark: by day a lamp is lost in the light from 160 blocks on. From 600 blocks on there is a figure too, a few pixels high.
- **A light says that there is somebody, and not who.** Far from anybody even robbers and the wary have their lamps open. When they notice you they shut it: the light on the ledge goes out. Whoever is glad of company leaves it on.
- **You find them where you saw the light.** Within 95 blocks they are there in full, in the same place. Nobody comes out of nothing or is gone within 300 blocks of you: they stay about until you are further off.

`./gradlew careers` plays twenty worlds and reads out the numbers and some lives in full.

### What they are like

| | How to tell | What they do |
|---|---|---|
| **Glad of company** | Lamp open, calls and waves | Asks you to put a blade away. Says what is nearby, dresses a wound once, swaps things, comes along if asked |
| **Wary** | Lamp covered, but stands still in plain sight and speaks | Tells you to stop. Three seconds still with empty hands and they open the lamp and are as good as friends; come on regardless and they go |
| **Hurt** | Calls for whoever has a light, and doesn't get up | A dressing or mending thread gets them on their feet, and they give you the best thing they don't fight with |
| **After your bag** | Lamp covered, silent, always about eleven blocks behind | Gets behind something when they see you first, looks out from there now and then, and makes up their mind. Then they slip away, or come up when you have had your back to them for a few seconds: some ask for the bag with a blade out, others strike without a word |
| **False** | Two lamps too many on their hooks. Ask whose they are | As friendly as a friend until you turn your back within six blocks. Some say something first, some don't. It can be heard when the blade comes off its hook |

### What they carry

What they have found, bought or taken in their life, and all of it hangs on them to be seen, and to be had. What they mean to sell is in their bag. By and large (somebody asked for with `/delver` has what `delve/Kit` gives their rank):

- **The Edge and the forest:** a knife, an axe, a spear or a sword; sometimes rope, a Quickthorn or a Skipping Stone. Of those who have come further, one in three has a Backbone or a Crescent.
- **From the Throat down:** nearly all fight with an artifact, and have one or two more. Nobody of that kind is without a way over an edge: augments that fly or hold on, an Endless Rope or an Umbrella.
- **Rare:** a Thin Edge: only the furthest find one, and never two at a time. On four days of five nobody has it. Nobody has The Last Word, and nobody burns a Slow Candle.
- Whoever throws what they fight with has a second blade, and goes to fetch the first.

### How they fight

The same whoever it is against: you, a creature, another delver (`play/Foe` makes any of them somebody to fight; `play/Craft` is when they reach for what).

- **Seen coming.** The arm goes back for four tenths of a second first, and they aim at where you were a moment ago: moving, rolling and a wall between all help.
- **By distance.** A Crescent, Give and Take, Far Fist, Skipping Stone or Hound Knives from afar; Backbone and Small Moon from just outside your reach, where they try to stay; a Standing Cut left in the air between you.
- **By what is around.** A Bottle of Breath for somebody with a drop behind them, unless there is one at their own back; Thick Air when something flies at them; the Ram Brow only where the ground goes on behind you.
- **The ground gets it too,** as from you: a Small Moon is thrown for the legs and goes on into the ground behind them, a Downstroke leaves a crater, a Thin Edge cuts what stands in its way, and an old Ram Brow that misses goes through the wall.
- **They leap with a Downstroke** as you do (`play/Slam`): half a second over the shoulder, up, and down on where you stood. That can't be held off, only got out from under.
- **What has grown into them** works too: storm veins, the sting for whoever gets behind them, mantis arms when they have nothing else, small weather to vanish in, heartwood.
- **They are as quick as you** (`play/Spry`). They run, leap, bound on spring shins (seven blocks up when old) and swing on silk with the same body you have, so with what has grown into them they can do what you could, and no more. Before each they try out where it would take them, so none ends in a hole, in water or in a broken leg, and while one goes on they think about the next. In a fight they close a gap at a run or a bound, circle, roll, and hop back from a blow they see coming: a rookie hardly ever, the furthest three times in four.
- **Knocked out by one of them, you wake where you fell**, a few seconds later and half beaten. A robber has gone through your bag by then and is on their way.
- **They would rather live.** With about half of what they can take gone they break it off, before it is too late to; robbers a little later, one in five never. Off they go at once, with no moment to think, over whatever is in the way, out of sight if there is something to get behind; and down the abyss on wings, sacs or a rope if they have them. On legs alone somebody as fast as you stays as far ahead as they began.
- **Enough is enough.** Cornered or beaten, some still slip away and keep what they fight with; the others put up their hands. Whoever runs leaves thorns or a Bone of Contention behind them. A decent one lets go of whoever runs; a robber comes after you, down cliffs too. An animal that has had enough may go.

### Creatures

What lives there hunts them as it hunts you. They stand up to what they can take on, more the further they have come, and run from the rest, shouting to you which it is. From what bites out of a hole or out of the water, and can't be got at, they get away, and keep off that place for a minute. A friend near you helps against
what is after you, and against a robber.

### Going along

A friend, or somebody who seems one, can be asked along. They keep a few steps behind over whatever the way goes, hang their rope where there is no way and leave it for you, and fight beside you. At the
end of the layer they turn round. If they can't follow they call, and wait.

### What stays

- **Robbers size you up** (`play/Scout`): what you hold and wear, how hurt you are, who walks with you and what is told of you, against how far they have come, how well they are, how bold they are for life and how full your bag is. Whoever looks too strong is left alone, and they remember it: next time they go at once, unless you look weaker by then. The less sure they are of it, the likelier they strike without a word.
- **They can be found out.** Leaves rustle when they get behind something, they have to look out to see you, and they duck when you look their way. Within eight blocks there is no hiding. A blade can be heard coming out seven blocks behind you.
- **They have ears and eyes for more than you** (`play/Heed`). They hear every noise a creature would, as far as it carries, and go by where it was, not by who made it: a stone thrown away from you is somebody over there. They cover their lamp, get low and listen. Then robbers, and the friendly who have been down a while, creep over to look; the wary go the other way; from a blast everybody does. The same noise in the same place a few times over is nothing any more.
- **A light left lying in the dark draws them too.** At night they come to look who put it down, which makes it bait.
- **They mind their own light and noise,** since what hunts there sees and hears them by the same rules as you: lit as the place is, their open lamp seen from 57 blocks at night, heard from 3 blocks creeping, 6 walking, 13 running. They cover the lamp when something that comes to light is about, when they run and when they listen, and keep it open before what a light holds off. Near what hunts by ear they creep, and whisper instead of calling to you. It takes having been down there to know a stump from a trunk.
- **Whoever goes along with you does as you do:** crouch and they crouch, cover your lamp at night and they cover theirs. At a noise that wasn't yours they stop you: "Shh. Did you hear that?"
- **The Thin Edge takes limbs off you** as it does off them: nothing you wear or hold up stops it, and whoever has one swings for arms and legs.
- **They don't come back.** The blood relic makes only those again whom the abyss finds worthy, and these aren't ([`modes_and_death.md`](modes_and_death.md#who-it-brings-back)).
- **What was between you** is saved with the world: met, helped, wronged, traded, and what hangs on them and is in their bag. All a dead delver had is there to be seen and taken, and is nobody's then, so it can be sold: what hangs on them, their bag and coins, what they wore over helmet and body (it comes off them, and stays off). What they had in their hand, or in the air, falls beside them. Only what has grown into them stays. The dead lie where they fell for good, with whatever wasn't taken from them. In time a beginner comes down in their place, who is somebody else.
- **What is said of you** (`Others.liked`, never shown). Better: helping somebody hurt (+2), a robber killed in front of somebody (+1.5), a first fair trade (+0.5). Worse: going for somebody without a reason (−4) or with one (−1), once
  they have got away; killing somebody decent in front of others (−5). With a bad name the friendly turn wary, then go when they see you, and nobody steps in for you. With a good one they have heard of you.

`/delver friend|wary|needy|robber|false [0-4]` puts one there (`too`: beside whoever was asked for before), `/delver list` says who is near, `/delver lives` where all of them are and what happened to them last, and `/delver none` sends them off.

## Proposed: who they are

- **The deeper, the fewer.** Most of today's delvers stay in the upper layers ([`lore.md`](lore.md)). Someone alive below the Cloud Floor is an event, and has a reason to be there.
- **The deeper, the more changed.** Whoever has lived that long has a body full of augments, and shows it. So how dangerous one is can be seen from afar; which way they lean can't.
- **Each is somebody:** a name, a way of walking, what they carry, what they want. All that is settled before you meet, so it isn't a coin thrown as you step out, and coming back later doesn't throw it again.
- **The Edge has no hostile ones.** In the Forest Depths the worst is somebody who wants what is in your bag. Further down some would rather nobody came back up.

## Proposed: meeting one

**Even odds for whoever walks straight up.** Watching first makes them better. The signs help, and none is certain:

- A lamp carried open, or covered as soon as they hear you.
- Whether they call out, stop, or go quiet.
- What is in their hands, and what hangs on their hooks: three helmets are two too many.
- What they do with things: a camp that is kept, or one that has been gone through.

**What you can do:** cover your light and let them pass. Follow them. Call out. Put down what is in your hand. Lay something down and step back. Go round. Or strike first, and find out afterwards who it was.

**The friendly ones** trade thing for thing, for coins are no use below. If they have plenty they give: a torch, a splint, a rope. If they are hurt or short of something they ask. They
tell you what lies ahead, and let you sleep by their fire while they keep watch.

**The others** seldom just run at you. They follow your light, wait at the rope you came down, ask for your bag with a blade out, or are friendly until you turn your back. Asked for the bag,
you can hand it over and walk away. They get hurt like you do, and most run or give up when it goes badly.

## Proposed: reputation

**One thing, never shown as a number.** It is heard: they use your name, lower the blade, or put out the lamp when they see who it is.

| Better | Worse |
|---|---|
| Giving something to somebody who needs it | Robbing, or going back on a deal |
| Fair trades | Striking first at somebody who meant no harm |
| Mending somebody, or getting them out | Killing one who gave up |
| Leaving something on a shelter's shelf | Emptying it |
| Bringing a dead delver's helmet home, for the Wall of Names | Selling it |

- **It takes somebody to tell.** What nobody saw, nobody knows, as in town ([`town.md`](town.md#crossing-the-town)). Word goes up and down with whoever lives.
- **What it does:** with a good name the even odds become good ones, and people give more. With a bad one, decent delvers hide or strike first, and shelters may not open.
- **It doesn't make you safe.** Some never heard of you, and some don't care. A good name with a full bag is worth robbing.
- **Apart from** the smuggler's trust ([`economy.md`](economy.md#the-smugglers-trust)) and the town's anger, which stay as they are.

## Open

- Whether somebody can be asked along for good, not only for a layer.
- Leaving something on a shelter's shelf, and bringing helmets home, don't count for the name yet.
- Whether a party of players shares one name, or each has their own.
