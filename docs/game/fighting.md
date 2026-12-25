# Fighting

How a fight works, for players, creatures and people alike. From the workshop with Alex on 2026-12-24. What hurts a player and how they
heal is in [`injuries.md`](injuries.md); who hunts, and by what sense, in [`ecology.md`](ecology.md#hunting-sound-light-and-fighting).
Drawn, with weapons to try on six kinds of target and what a blow does to a body, in [`mockups/fight.html`](mockups/fight.html): every weapon, armor and artifact below.


## Decided

- **High stakes and realistic.** A fight is short, heavy and risky. It is won by watching the other one, using the place, and hitting well.
- **You really fight with what you hold.** A sword, a knife or a pick is swung at the thing and lands where it lands.
- **What a blow does follows from three things:** where it hits, what it hits with, and how hard. It holds both ways: a player is hurt by the same rules.
- **Bodies are damaged the way real ones are,** and it shows. A sharp edge can cut an arm or a leg off. That goes for players, people and creatures alike, each by how and where it was hit
  ([below](#what-comes-off)). Healing grows it back.
- **Shoving is an important part of it.**
- **You can roll out of the way,** and for a moment in the middle of the roll nothing touches you, as in the Dark Souls games.
- **The same for everybody:** guards, townspeople and other delvers fight and are hurt by these rules too. Some delvers below are hostile ([`delvers.md`](delvers.md)).
- **A bad hit can knock the weapon out of a hand** ([below](#what-knocks-a-weapon-out-of-a-hand)).
- **Armor** is worn over the body, in the place for a coat. There are only a few kinds, each with its own clear pros and cons, and the game only hints at them. Wearing something that is only for looks is the
  neutral choice, not the worse one.
- **There are ranged weapons:** the bow, and whatever can be thrown.
- **Animals can be hit** like anything else alive, the goats up top included.
- **Dropping boulders on things isn't a way to fight.** Too odd and too rare to build anything for.
- **The weapons have to differ** in more than how much they hurt.
- **Every weapon goes the way of the mouse,** as the sword does, and bounces off what it can't get through (decided 2026-12-24).
- **Bouncing and hurting are two things.** A hammer bangs off a plate, dents it, and still hurts whoever wears it.
- **Spacing matters among friends:** what you swing, throw or shoot hits them too.
- **Sneak attacks:** who hasn't noticed is hurt far worse. It goes for you as well.
- **Good offensive artifacts make fights easier.** That is the whole point of finding them.
- **It has to be well animated.** Every move, blow and wound moves the way a body and a weight do ([below](#how-it-moves)). The poses on the workshop page are only sketches.
- **No health bars and no numbers.** Hurt shows on the body and in how it moves.
- **Killing is sometimes worth it,** and never the only way.
- **It gets harsher with depth.** The Edge forgives and teaches. The Forest Depths are tense but fair. Below that it is open season, up to the truly frightening.

## Built

Since 2026-12-24, for every weapon, for players, the town's people and creatures. What the pages below say of it was the plan; where it came out differently, this counts.

**The keys**

| | |
|---|---|
| Click | A quick blow, the way the mouse is flicked. With something in both arms, a shove |
| Hold, let go | A heavy blow. With a bow: draw, and loose |
| Hold right click | Hold the weapon up before you. Standing still with a spear, that is bracing it. The point goes down and out ahead, the other end to the hip. A short right click does what it always did |
| F | Shove |
| G, held and let go | Throw what is in the hand, with all one has. A short G lays it down as ever. With empty hands, a stone from the ground |
| Space twice | Roll |

- **A blow or work?** If what you hold works on the block you look at and nobody stands before it, a click is work. Otherwise it is a blow. Digging is as it was.
- **Knives and fists are too short** to hold a blow off with.

**What a weapon does to what it hits** (`life/Hide`):

| | Bare flesh, fur | Plates | A shell | A big thick body |
|---|---|---|---|---|
| Edge | Cuts, and heavy takes a forearm or a lower leg off | Skids off, leaves a scratch | Skids off | Cuts |
| Axe | The same, and bone is no hindrance | Quick: thrown back, and a dent. Heavy: splits it, half is felt | Quick: thrown back. Heavy: cracks it | Cuts deep |
| Point | A hole, deep, little blood | Glances off. A fifth is felt | Glances off | A hole |
| Pick | A hole | Punches through | Punches through | A hole |
| Weight | Bruises and broken bones, no blood | Bangs off, **leaves a dent, and nearly all of it is felt** | Bangs off, cracks it, and in the end breaks it open | Sinks in, half is felt |
| Staff, fists | Bruises | Next to nothing | Nothing | Little |

- **A shell that is broken open** is as soft there as anybody.
- **By where:** a blow to the head stuns. A leg that is hurt limps, a broken one gives way. A broken arm hangs, drops what it held, and can't be used. Heavy axes, cleavers and swords take off a limb that was already broken, above the elbow or the knee too.
- **Who is hit** flinches from where it landed, staggers, and by enough weight, or a staff under the legs, goes down. A sickle's heavy blow pulls a leg away.
- **It marks them:** gash, hole, bruise, scratch, dent, crack, torn cloth, each where the blow went. Slim, and there until it heals: wounds, stumps and arrows are saved with the world. What is in somebody's armor or clothes never goes away.
- **The dead** take all of it too, and bleed less the longer they lie there.

**A weapon in the way** stops blows, bites, claws, arrows and thrown things. Something with real weight behind it (an ox, a goat's brow) is only slowed, and half still arrives. A heavy blow knocks a guard aside for a moment. A hoe, a broom, a paddle or a rod breaks
over it. A flail goes round it. What bites on an edge hurts itself. **A braced spear** stops an ox, which stands there dazed and then runs, and its herd with it. It only holds off what comes from the front: a second one from the side runs you over.

**From afar.** An arrow sticks in whatever isn't hard, glances off plates and shell, and can be pulled out of the dead or taken up from the ground. A spear or an axe stays in the living for a few seconds and then works loose. Drawing takes 1.3 seconds, and holding it for more than three
tires the arm. A hurt arm, the cold and being out of breath make the aim sway. Nothing on the screen says where it will go. The hunter sells bow and arrows; `/spar person bow` brings twenty.

**Who hasn't noticed you** is hurt more than twice as badly by the first blow, and more than three times by a stab or a knife.

**A weapon goes out of a hand** as decided [below](#what-knocks-a-weapon-out-of-a-hand), and when that arm breaks or comes off.

**The player** is hurt by the same rules ([`injuries.md`](injuries.md#built)). An arm or a leg that was already broken comes off by an axe, a heavy edge, or jaws that close on it, but never on the Edge, and never by a guard: they want you alive. With one arm: no bow, nothing that takes two hands, no climbing. With one leg you
hop on a staff or a spear, or crawl.

**Under water** a swing does hardly anything. A thrust still works, and what is thrown is slowed at once.

**Everybody else:** guards, thieves and whoever fights back have the blows of what they hold, keep the distance it needs, step back with something long, and hold it up now and then (guards more often). Archers draw, loose, and back away from whoever comes close.

**They fight with sense** (`life/Wits`):

- **On their feet.** Between two blows they take a step back and go on round you.
- **Ledges.** With a drop or deep water within two blocks of you they get to the other side of you and push with both hands. It is drawn back like a heavy blow, so there is time to roll or to step aside. However deep it is: they push you off the Edge as well.
  They don't stand with their own back to a drop if they can help it.
- **They push as well** when you have hidden behind your guard for about a second, or have come too close to somebody with a spear. It opens your guard.
- **Several at one.** Whoever you look at stays before you. The others go round to your back, not all strike at once, and nobody shoots or strikes through a friend.
- **They hit each other** when you get out of the way and somebody else stands there, and so do their arrows. Nobody holds that against you, nor against whoever did it: townspeople and guards never turn on each other.
- **The light.** In the dark a blow in three goes for a lamp or torch you carry open. It hurts little, but the light flies off and burns on where it lies.
- **The arm** that holds the weapon is what they go for more often when you hide behind it, or look strong.
- **Rolling:** the hall's best guards and delvers who have been down a few times throw themselves aside from about a third of what they see coming.
- **Calling for help.** Who gets the worst of it cries out. Guards within 26 blocks hear it. So do people of their trade and other strong ones, and at most two of those come. Guards further away than a shout carries (45 blocks) set out only once somebody has run to them.
- **Giving up.** Below about half their health (guards less, and less again with friends beside them), or without the arm or leg they need, most drop what they hold and put their hands up, if you are close. Some run instead, and one in eight never gives up. It holds as long as you stand there armed: you can go through
  their pockets, hit them, or walk off. Then they go too, tell if they have something to tell, and fight nobody for half a day.
- **Going for somebody who gave up** makes the town much angrier than a blow in a fight. Whoever is known to have killed one like that gets no more surrenders: people run, or fight to the end.

**To try it:** `/spar [person|fight|gang|delver|guard|guards|cat|crab|goats|oxen] [your weapon] [against their weapon] [still]`, `/hurt PART lose`, and `/spar none` to end it. `gang` is three at once, `delver` one who rolls.

**Decided while building it, and still to be judged by playing:**

- Breath only counts for blows once the body is hurt; a whole body can swing all day.
- People's blows never break a player's head or body, only arms and legs. Two of them would be death otherwise.
- Weapons reach a little less far than when the sword was first tried, so that they are seen to touch. At the end of their reach the step into the blow is long, and only seen from outside.
- A stone is always there to be thrown, wherever you stand.
- What fades of a creature's wounds when it goes out of sight: nothing for the time a hurt lasts (it comes back hurt), and a dead one that disappears lets fall what stuck in it.

**Armor for the player** (`life/Armor`): plates, a quilted coat and boiled hide.

**The plates:**

- **They stop** what the [table](#armor) says: blades, teeth and arrows skid off body and upper arms, and a weapon that is stopped is thrown back at whoever swung it. A hammer dents them and is still felt nearly as much. A heavy pick goes through, and now and then a point finds a gap.
- **Hits show, and stay for good:** scratches, dents and holes where the blow came from, in front, behind, left or right. That is only looks: it stops as much as when it was new.
- **They weigh.** A shove moves you less. The roll is shorter, slower, and less of it is untouchable. In water you go down on your feet, whatever you do, and walk along the bottom; a hop there gets you up one block.
- **They ring** with every step, farther the faster you go, and hunters and guards hear it. Going softly helps, but they are never silent. By a fire or lava they make it hotter, and in the cold they make it a little colder.
- The smith sells them for 260 coins, and one may lie in a company chest. Some of the most experienced delvers wear them.

**The quilted coat:**

- **It softens** cuts and small teeth, and hammers and stones the most of the three. Points go through it as if it weren't there. It has no gaps.
- **Water fills it,** in about 18 seconds. Full, it makes you slower on land and in the water, swimming up takes more, and breath lasts down to two thirds as long. It drips out again on land. Full, it chills instead of warming.
- **It is warm,** not quite as warm as a greatcoat, and by a fire or lava it is far too warm.
- **Where it was hit** it is torn and the wool shows, for good, and only as looks.
- 55 coins at the outfitter's. Delvers with little behind them wear it.

**The boiled hide:**

- **It softens** cuts and teeth more than the quilt, and a hammer hardly. Weak points are turned, and a good thrust goes through. An arrow from close by goes through too; from far off it doesn't.
- **Nothing speaks against it** but that it is worse than plates at everything they stop. Water runs off, heat is no matter, the roll is as ever. It creaks a little as you walk.
- **Where it was hit** it is split, only as looks too. 130 coins at the outfitter's.

**Not built:** hostile delvers and reputation, any new artifact, damage down to the cube, a blow of yours that catches friends standing beside you (there are none yet).

## What you can do

Decided: F shoves, a double tap of Space rolls, and flying is only for `/fly`. Digging stays as it is.

| Move | How | What for | What it costs |
|---|---|---|---|
| **Quick blow** | Click | Fast, and you can still get away after it | Seldom staggers anything |
| **Heavy blow** | Hold, and let go | Goes deeper, staggers, breaks | Slow. Miss, and you stand there open |
| **Shove** | F | Buys a second, opens a guard, sends something off a ledge | You have to be close. Who moves is a matter of weight, footing and run-up |
| **Roll** | Space twice, the way you are moving | Out of a lunge, or past it to its side | Breath, noise, and a moment to get up. A ledge is still a ledge |
| **Brace** | Stand still with something long held ready | A charge runs onto the point | You can't turn fast, and if it goes round you, you are late |

- **The roll** (built 2026-12-24, with the breath and the stumble below): some 0.7 seconds, of which about 0.3 near the start are untouchable. That goes for blows, bites, lunges and whatever is thrown. It doesn't
  go for what fills the place: heat, steam, a blast, falling rock, deep water.
- **Two taps take longer than one.** The first is a hop, and the second turns it into the roll at once, still off the ground. If that is too late in a real fight, tapping Shift (held, it sprints) is the next thing to try.
- **Breath, not a bar.** Heavy blows, shoves and rolls use it up. Out of breath you hear yourself, blows get slow, and the third roll in a row is a stumble.
- **A blow, once begun, is finished.** Everybody's is, so whoever attacks gives the other a chance.
- **No locking on.** The view is the aim, so hitting a leg means looking at the leg.

### Swinging with the mouse

Decided 2026-12-24, Alex's idea: the way the mouse moves as you click is the way the weapon goes. The sword comes first, to try it.

| Mouse, as you click | Blow | Good for |
|---|---|---|
| Left | Right to left | An arm, the neck, legs when you look low, more than one at once |
| Right | Left to right | The same, from the other side of a guard |
| Down | From above | The head, a shoulder, anything low. Heaviest |
| Up | From below | Under a shell, a jaw, a raised arm |
| Still | Straight ahead, a stab | Gaps in armor, a narrow passage |

Anything between is a slanting cut.

**Built** for every weapon ([above](#built)). The sword came first, and how it feels is the measure for the others:

- A click is a quick blow. Holding the button for about a quarter of a second makes it a heavy one, which goes on letting go.
- A cut lands where the blade goes. A quick one hurts an arm or a leg; a heavy one takes the forearm or the lower leg off. Above the elbow or the knee it takes the whole limb, but only if that was hurt before. A heavy blow to the neck that kills takes the head. A stab never takes anything off. Nobody dies of an arm or a leg.
- Without a forearm they drop what they hold and clutch the stump; without a leg they go down and push themselves away. A creature limps on what it has left. Dying, they fall the way the blow went.
- **A weapon in the way stops a blow,** theirs and yours: it rings, sparks fly, both are thrown back, and nobody is hurt.
- **The dead come apart where they are hacked at,** more easily than the living. They bleed as if alive at first, less and less over three minutes, and then not at all; late cuts are dry and dark.

The rest is how it was meant, and playing has to tell:

- **Being good at it comes by itself.** A small flick is enough and leaves you looking at the target for the next blow. A wild one works as well, but you end up looking past it. Nothing is added to punish it.
- **A bigger flick doesn't hit harder.** Only its direction counts, or the fastest mouse would win. How hard is a matter of quick or heavy.
- **The cut goes through what you looked at when you clicked,** and not what the flick carried the view to. It hits what the blade meets on its way.
- **Following somebody with the view isn't a flick.** What counts is the mouse moving otherwise than it just did, right before and after the click. This is the hard part, and only playing can tell if it is right.
- **A heavy blow** is drawn back while the button is held, and goes the way the mouse goes on letting go.
- **The room counts:** a sideways cut catches the wall of a passage, one from above a low roof.
- **Each weapon as it is made:** a spear mostly stabs, a hammer mostly comes down, a sword does all five.
- **Theirs have a side as well,** and you see it coming: roll away from it, or under it.
- **Digging stays as it is,** whatever the mouse does.

## What a blow does

The plan; what came of it is under [Built](#built).

**What it hits with**

| Kind | With | Good against | Bad against |
|---|---|---|---|
| **Edge** | Knife, sword, sickle, cleaver | Soft parts: legs, belly, wings, neck, tentacles | Shell, bone and stone turn it away |
| **Axe** | Axe, hatchet | Edge and weight in one: goes through a leg, bone and all, and splits thin shell | Slow, and can stick |
| **Point** | Spear, arrow, a knife thrust | Soft parts and hide, deep in one spot, from further off | Glances off shell, unless something heavy runs onto it |
| **Pick** | Pick, a big nail | Punches through shell, bone and stone, since it has weight behind the point | Slow, a small spot to hit with, and sticks |
| **Weight** | Hammer, flail, a heavy rock | Cracks shell and bone, staggers, throws things back | Cuts nothing. A thick soft body takes much of it |
| **Bare hands, a staff** | | Stuns, pushes, breaks what is small | Does next to nothing to shell or a big body |

**How hard:** quick or heavy, standing or at a run, down from above, how big the thing in the hand is, how hurt the arm that swings it is, and what has grown into it.

**Where:** a creature has the parts its body has, each fine, hurt, broken or gone, as a player's are.

| Part | Hurt | Broken, or gone |
|---|---|---|
| A leg | Limps, and turns badly | Drags itself: no charge, no leap. One of six is missed less than one of two |
| A wing | Flies low and crooked | Is on the ground |
| An eye, an ear, the nose | Misses with that sense, on that side | Has lost it, and hunts by the others |
| Jaw, claw, sting | Strikes weaker | That attack is gone |
| Head, body | Slower to come back at you | One more like it kills. Without a head nothing lives, unless it never needed one |

- **Covered parts** have to be cracked first, or got round: the soft belly under the shell, the back of the neck.
- **What is cut drips,** a few cubes at a time. It is a trail for you, and for others.
- **It answers.** Every blow is seen, heard and felt: the flinch, the sound of what was hit, a blade that rings off shell. A player should know without a word why that one did nothing.

### What comes off

Decided 2026-12-24:

- **Limbs can be cut off,** whoever they belong to, and healing grows them back.
- **A hand that is gone can't be used,** and neither can anything that needs it.
- **A stump can be bandaged, and doesn't have to be.** Left open it never kills. (Proposed: it drips until it is bound, which leaves a trail, and you tire sooner.)
- **An augment that has grown into the limb grows back with it.** It is never lost that way.

**What takes one off:** a heavy blow with something sharp that has weight behind it, or jaws and claws big enough. What only cuts, only crushes or only pokes does what that does.

| | An arm or a leg | The body |
|---|---|---|
| Axe | Off, bone and all | Deep |
| Sword, cleaver | Off if the blow is heavy and lands on the bare limb. A thigh or a thick leg takes a second one in the same place | A long cut |
| Knife, sickle | Cut to the bone and useless, never off. The sickle pulls the leg away | A cut, a stab |
| Hammer, flail | Broken: it hangs the wrong way | Ribs, dents, cracked shell |
| Spear, arrow, pick | A hole. The arrow stays in until it is pulled out | A deep hole |
| Big jaws, a crab's claw | Off, if they close on it | Held, and shaken |
| A blast close by | Off, or broken further away | Thrown |

- **Armor saves what it covers.** Plates turn an edge on the upper arm. The forearm and the legs are bare in every armor.
- **What it held goes with it.** The arm falls with the sword still in its hand, and both lie there to be picked up.
- **One arm:** no climbing, no bow, nothing that takes two hands. The other hand does all the rest.
- **One leg:** you go down. With a staff or a spear to lean on you hop, slowly, and that hand is taken. Without one you crawl.
- **A creature goes on with what it has left.** Without its claw it bites. Without an ear it turns its other side to you. On three legs it doesn't leap. Most run once something is gone. One that can't is at its most dangerous.
- **What came off stays lying there,** as a thing: a claw, a horn or a wing can be carried up. Cutting one off is a way to get it without killing the animal.
- **It isn't a show.** The cut face is flat, with the bone in the middle, and a few cubes drip from it. No fountains, nothing that lingers on it.
- **It comes back** where everything heals: [`injuries.md`](injuries.md#proposed-getting-well). A creature's grows back too, over days, so the cat you maimed still limps when you meet it again.
- **People remember.** Whoever takes a guard's arm off is known for it, long after the arm has grown back.

**On the table, not decided: down to the cube.** Every body is made of small cubes, so something could take away exactly those it hits, and leave a hole in its own shape: a late artifact that is a beam, say. Then no list
of parts says what happens, but what is missing: a hole through the arm and the hand is dead, a hole through the chest and that was that, a hole through the shell and the way in is open for everybody's spear. The same rule would serve
for blasts and for things that dissolve. To find out first: what each body can't do without, whether bodies can be drawn anew that often (not measured), and how friends' games hear of it.

**To a player:** the part that is hit is the one that was in the way. A low biter gets the legs, something dropping from above the head and arms. A hard
blow knocks you off your feet, or the thing out of your hand. Two or three good ones from something that hunts in earnest are the end; from most things in the Edge they aren't.

### What knocks a weapon out of a hand

Decided 2026-12-24. Both have to be true:

1. **It was a big attack:** a charge, a pounce, a heavy swing, the slow kind that can be seen coming. Quick bites and scratches never do it.
2. **It landed on the arm that holds the weapon.** Anywhere else it hurts that part, or knocks them down.

The weapon lands a step or two away and can be picked up again. Near a ledge it may go over. If the arm broke, the other hand has to take it. It holds for everybody, so a heavy blow on a guard's arm costs
him his club. Nothing in the Edge does it to a player.

## How it moves

Decided 2026-12-24: fighting gets proper animation, as walking, climbing and flying have. Built by these rules, except for growing back a cube at a time.

- **The whole body swings.** A step in, the hips, the shoulder, the arm, and the weapon last. A heavy blow begins in the feet.
- **Each weapon by its weight.** A knife flicks. A sword is carried through in a curve, and the next cut starts where the last one ended. An axe is slow to lift and pulls you after it. A flail's end comes late.
  A spear goes straight, with the back hand pushing. A drawn bow bends, and the string snaps back.
- **It ends where it hits.** An edge goes through and on. An axe that sticks holds the arm until it is wrenched free. A blade on plates or shell jumps back and jars the arm. A miss carries you a step too far.
- **Who is hit moves from where they were hit:** the head snaps round, a shoulder goes back, a knee gives way. How far is a matter of the blow and of their weight.
- **You see it coming.** Every heavy blow and every creature's attack is drawn back first, long enough to roll away from, and never twice in quite the same way.
- **Hurt changes how they move,** and goes on doing so: a limp, an arm held close, hopping on a staff, crawling, a creature that has to learn to walk on five legs.
- **What falls, falls.** A severed arm drops, tumbles and comes to rest, and so does the sword. The dead go down the way the blow sent them, along the slope they stand on, and over the edge if it is near.
- **Artifacts and growing back too:** bone, flesh and glove one after another, a cube at a time.
- **In first person as well,** where it is seen most: the same swing by the same arms, not another one made for the camera. The view gives a little with a heavy blow and is never thrown about.
- **What it looks like and what it does are one:** the blow lands at the moment and in the place where the blade is seen to be. Whoever strikes leans and steps in as far as it takes, is stopped there for a twentieth of a second with
  whoever they hit, and only then does the one who was hit give way.

## Offense

Ordinary weapons, what is shot or thrown, sneak attacks, and the artifacts that help you win. The weapons, what is thrown or shot, and sneak attacks are [built](#built). The artifacts are proposed unless it says otherwise.

### Weapons

`life/Weapon` holds these numbers. Reach is from the eyes, and it is what an arm, the weapon and a step into the blow cover: whatever is hurt is seen to be touched. For that nearly all of them got 0.1 to 0.5 shorter on
2026-12-24, the sword from 2.7 to 2.5.

Each is good at what the real thing is good at. The better ones may simply be better, and pay for it with their price, their size, or what they can't get through.

| Weapon | Reach, in blocks | Quick blow | Heavy blow | What sets it apart |
|---|---|---|---|---|
| **Fists** | 1.8 | 0.4 s | 0.8 s, a swing from the shoulder | Always there. They knock people out and don't kill them |
| **Knife** | 1.9 | 0.4 s, a slash | 0.8 s, a stab | Quietest and quickest. The best for a sneak attack, and finds the gaps in armor. You have to be right on top of it |
| **Cleaver** | 2.0 | 0.55 s | 1.1 s, a chop | A short, handy axe with less behind it |
| **Sickle** | 2.1 | 0.55 s | 1.1 s, a hook round the leg | Pulls a leg away. Poor at anything else |
| **Sword** | 2.5 | 0.5 s | 1.05 s, a full cut | The best against anything without armor or shell, and useless against both |
| **Axe** | 2.4 | 0.75 s | 1.35 s, down from above | Takes a leg off, gets through a bit of everything. Can stick |
| **Hammer** | 2.1 | 0.6 s | 1.2 s, staggers | Shell and plates. Small enough for any bag. Loud |
| **Pick** | 2.5 | 0.85 s | 1.5 s, punches through | Gets through whatever there is. The slowest, hits a small spot, and sticks |
| **Flail** | 2.4 | 0.9 s | 1.5 s, goes round what is held up against it | Can't be blocked. Needs room, and hits friends |
| **Staff** | 3.1, swung 2.9 | 0.5 s, a jab | 1.05 s, a sweep that puts them on their back | Keeps things off you, and doesn't kill people. Does little harm |
| **Spear** | 3.5, swung 3.2 | 0.65 s, a jab | 1.25 s, a lunge 0.3 further | Longest, stops a charge, can be thrown. Bad once something is past the point |
| **Bow** | Far | | 1.3 s to draw | An arrow is worth a stab with a knife ([from afar](#from-afar)) |

**How many heavy blows to the body it takes,** and in brackets the least time with either kind of blow. For tuning only, the game never says it:

| | A person | In plates | Something shelled | Something big and soft |
|---|---|---|---|---|
| Fists | 7 (5 s) | Hopeless | Hopeless | Hopeless |
| Knife | 3 (2.3 s) | 14 (11 s), unless into a gap | Hopeless | 7 (5.6 s) |
| Cleaver | 3 (2.2 s) | 6 (5.5 s) | 8 (7.7 s) | 6 (5.5 s) |
| Sickle | 3 (2.8 s) | Hopeless | Hopeless | 7 (7.2 s) |
| Sword | 2 (1.6 s) | 17 (16 s) | Hopeless | 5 (4.7 s) |
| Axe | 2 (2.2 s) | 4 (5.4 s) | 5 (6.8 s) | 4 (5.4 s) |
| Hammer | 3 (3.0 s) | 3 (3.6 s) | 3 (3.6 s) | 11 (13 s) |
| Pick | 2 (3.0 s) | 2 (3.0 s) | 3 (4.5 s) | 5 (7.5 s) |
| Flail | 2 (3.0 s) | 3 (4.5 s) | 3 (4.5 s) | 10 (15 s) |
| Staff | 4 (4.0 s) | 17 (18 s) | Hopeless | Hopeless |
| Spear | 2 (2.5 s) | 9 (11 s) | 18 (22 s) | 4 (5.0 s) |

- **Hopeless** means over 20 seconds of hitting it. Go for the legs, the eyes or a gap, shove it, or leave.
- **Hitting the right spot beats the right weapon.** The table is for the body only. A head takes about half as much, and one thing in a leg ends a chase.
- **The sword costs** the most of them (90 coins), only the smuggler sells it, and in town everybody can see whose it is.
- **Under water** nothing can be swung. Only what is pushed works: spear, knife, sword point.
- **Noise:** a knife makes none, wood and flesh little. A hammer or pick on shell, and anything on plates, rings a long way.
- **Other tools** do as what they are most like: hoe, paddle, rod and broom as a worse staff that breaks, tongs as a worse hammer, a saw as next to nothing.

**Augments and blows** (decided and built 2026-12-24). An augment doesn't make every blow harder just by having grown in: gills don't help a fist. It changes a blow only where that part of the body really would, as Quills do. Proposed: a fist of
Heartwood hits like a staff. The town may still be afraid of somebody with a lot grown into them.

### From afar

| Weapon | Good at | Bad at |
|---|---|---|
| **Bow** | Quiet, far, right for a sneak attack, wings and eyes | Both hands: no lamp but one on your head. Slow to draw, useless up close, glances off shell. Arrows run out |
| **Spear, thrown** | One deep hit | Then it is over there, and you are here |
| **Knife or hatchet, thrown** | Quick, and at hand | You have thrown away what you fight with. A knife does little unless it finds something soft |
| **A stone** | There is always one. It can kill a small thing, and a noise somewhere else is often worth more than the hit | A big thing hardly feels it, unless it hits an eye |

- **Things fly in an arc,** drop with distance and drift with the breath. No mark in the middle of the view shows where it will land.
- **Out of breath or with a hurt arm** the aim sways.
- **What was shot or thrown is still there:** in the ground, or in the creature, which runs off with it.
- **No guns.** Blasting is what powder is for.

### Sneak attacks

- **It hasn't noticed you:** not merely looking the other way. It hasn't heard, smelled or seen you or your light.
- **The first blow goes much deeper:** a small thing dies of it, a big one starts the fight with something broken. A point or an edge does it best, in the neck or under the shell.
- **One blow, then it is awake,** and so is whatever heard.
- **Against you** it is as bad. But there is always a sign first: a step that stops when yours do, birds that go quiet, a light that goes out. Nothing does it in the Edge.

### Offensive artifacts

Each bends a rule, and doesn't only add harm. Some are plain good weapons as well, and whoever has one should feel it at once. There are to be few: one or two good ones by halfway down. What took a plan in the first trips is brushed aside in
later ones, and deeper down there is always something it isn't enough for.

One that is as good for defense stands in both lists, marked **↔**. *In the game* means it is there, though what it does in a fight may still be a proposal (marked so).
*Idea* means nobody has decided on it. No rarity is given where none was ever set.

**To hurt with**

| Artifact | State | In a fight | What speaks against it |
|---|---|---|---|
| **Joint Pick** | In the game, rare | Proposed: finds the joint in a shell or in plates as it does in rock. One blow, and it is open | Slow, and on anything soft it is just a pick |
| **Skipping Stone** | In the game, common | Throw it, and it skips from one thing to the next, seven times, harder each time | Used up. Loud, and it doesn't know whose side it is on |
| **Long Knife** | Idea, rare | Let go of it, and it falls the way you are facing, faster and faster | Useless close by, and it has to be fetched |
| **Patient Hammer** | Idea, unique | Hit as often as you like, and nothing happens. Turn the ring, and every blow lands at once | You need the time beforehand. Then very loud |
| **Far Fist** | Idea, unique | Punch, and it lands where you are looking, up to 20 blocks off, as big as a cart | Loud over there |
| **Swallowed Thunder ↔** | In the game, unique, blue | Keeps a blast that goes off near by. Let out, it throws back all that stands before you | Needs something loud first. Heard from very far, and it pushes you back too |
| **The Plumb Line** | Idea, legendary | Set it down and walk away. A rock that has been falling since the Edge arrives there | Slow, and the whole layer hears it. *Close to dropping boulders, which is ruled out: keep it?* |

**To hold, turn or trip with**

| Artifact | State | In a fight | What speaks against it |
|---|---|---|---|
| **The Nail** | In the game, legendary | Proposed: nails a foot, a wing or a tail where it is. Today it holds only rocks | You have to get close, and there is one |
| **Twin Pins** | Idea, rare | One pin in it, one in a wall: they pull together until you take one out | Two hits before it does anything |
| **Heavy Dust** | Idea, rare | For ten seconds what it lands on weighs ten times as much: fliers drop, climbers slide | A pinch, and it is gone. What is heavy also lands heavily |
| **Quickthorn ↔** | In the game, common | A thicket where it lands. Whatever is in it is stuck, and hurt by struggling | Used up. Holds you as well |
| **Bone of Contention ↔** | In the game, rare | Whatever has teeth wants it, and fights the others for it | Used up. Does little with only one of them |
| **Slow Candle ↔** | Idea | Everything in its light but you moves at a quarter of its speed | Burns down for good, and is a light to be seen by |
| **Bottle of Breath ↔** | Idea | Lets a whole wind out at once: off the ledge with it | Has to be filled in the wind first |
| **Upward Bucket** | In the game, rare | Proposed: what stands in the falling water goes up with it, and comes down again | Has to be poured first, and swimmers don't mind |

**To catch them unaware with**

| Artifact | State | In a fight | What speaks against it |
|---|---|---|---|
| **Jar of Quiet ↔** | In the game, rare | Nothing near it makes a sound, so nobody hears you come, or the blow | You don't hear anything either |
| **Dark Lantern ↔** | In the game, rare | Nobody makes you out from more than two blocks | You hardly see what you hit |
| **Bottled Noon ↔** | In the game, rare | Proposed: blinds whatever has eyes and lives in the dark, for a moment | Seen from everywhere. Has to be filled in the sun |
| **Echo Shell ↔** | Idea | Makes a sound somewhere else, so it turns its back | Works on ears only, and has to be fetched |

**Augments**

| Augment | State | In a fight | What speaks against it |
|---|---|---|---|
| **Quills ↔** | In the game, rare, blue | Whatever hits you is hurt by it | Louder steps, and they rattle when you run |
| **Ram Brow** | Idea, rare | Run and hold the key: head first, and you win | Loud, and you need a run-up |
| **Storm Vein** | Idea, unique | Falling, sliding and gliding charge you up. The next thing you touch gets it all | The next thing may be a ladder, or a friend |
| **Spring Shins ↔** | Idea | Come down on it from fifteen blocks up | Miss, and you stand right in front of it |
| **Heartwood** | In the game, rare | Proposed: a fist of wood hits like a staff | No more than a staff does |

**New, to talk about**

- **The Thin Edge.** A blade with no thickness at all: it goes through shell, plates and stone as if they were bread. It has no weight either, so it staggers nothing, and laid down without its sheath it sinks through the floor.
- **The Short Cut.** A spear whose point comes out behind what you stab at. It gets round shells, held-up arms and doors. So does whatever grabs the point.

**What is missing:**

- **Something you just hold and swing** that is better than any smith's. Every idea so far is thrown, set down or prepared. The Thin Edge and the Short Cut are for that.
- **Something against fliers** besides Heavy Dust.
- **Something against the truly enormous,** if the Plumb Line goes.

## Defense

The best defense is not to be hit: rolling and shoving are [moves](#what-you-can-do) anybody has. Here is what you wear, and the artifacts that keep you alive.

### Armor

Three to begin with. All go where a greatcoat or a robe goes ([`inventory_and_ui.md`](inventory_and_ui.md#worn-held-and-hooked)), so it is one or the other, and like those they cover what has grown into you.

**Decided** (2026-12-24):

- **Common sense first.** Each does what its material would really do. What stops a sword stops teeth. A drawback has to follow from the thing itself, and isn't put there to even things out.
- **No armor makes you climb slower or reach less far.**
- **Plates** make the roll short and slow, and sink you.
- **The quilted coat** fills with water, so swimming is harder and drowning quicker, and it keeps out some of the cold ([`injuries.md`](injuries.md#cold)).
- **Boiled hide** is the light one.

**What each does** (built like this on 2026-12-24, [how](#built)):

| | **Quilted coat** (layers of cloth) | **Boiled hide** (hard, waxed leather) | **Plates** (iron over cloth) |
|---|---|---|---|
| Blades | Softens a cut | Softens it more | Stops it |
| Teeth and claws | Stops small ones, softens big ones | The same, a bit better | Stops all but the biggest jaws |
| Points: spear, arrow, pick | Go through | Turns weak ones, a good thrust goes through | Slide off, but for a heavy pick or a thrust into a gap |
| Hammers, kicks, stones | Best of the three | Softens them a little | Softens them a little, and dents |
| Being shoved or dragged | No help | No help | You are heavy: harder to move |
| Cold | Warm | Hardly helps | No help: iron is cold |
| Heat | Far too warm | Fine (decided) | The iron gets hot |
| Water | Fills up | Runs off | Straight to the bottom |
| Heard | Not at all | It creaks | From far away |
| Rolling | As ever | As ever | Short and slow |
| Price and room | Cheap, bulky | In between | Dear, and takes up the most |
| All it says | "Thick as a mattress. Mind the water." | "Hard as a board, and light." | "Rings like a kettle when you run." |

- **Plates protect best,** as they should. What speaks against them is everything else: things hear you coming, you can't get out of the way, and water and heat are far more dangerous.
- **Hide is for whoever wants some help and no trouble.** It is worse than plates at everything they stop, and hardly costs anything, in the heat neither.
- **The quilt is for the cold and for falling stones,** and for whoever has little money. It is no use against anything with a spear.
- **It covers the body and the upper arms.** Head, hands and legs are as open as ever, and every armor has gaps for whoever aims well.
- **Nothing helps against** a long fall, a really big rock, drowning, or being thrown off a ledge.
- **Nothing wears out** (decided 2026-12-24). No armor, weapon or tool gets worse with use, and nothing has to be repaired. The marks of blows on armor never go away, and never matter.
- **No numbers and no comparing.** One line each is all the game says. The rest anyone can guess, and hears and feels.
- **Clothes stay clothes.** Coat, robe, mantle and cape do nothing for or against you.
- **Others wear it too,** so a look at them tells what to do: a spear for the quilt, and for plates a hammer, a shove, or the legs.

### Defensive artifacts

The marks are the same as [above](#offensive-artifacts).

**To take or stop a blow with**

| Artifact | State | In a fight | What speaks against it |
|---|---|---|---|
| **Quickthorn ↔** | In the game, common | A thicket between you and it, for half a minute | Used up. Nothing against what flies or shoots |
| **Swallowed Thunder ↔** | In the game, unique, blue | Swallows a blast that was meant for you, and throws back what is coming | Has to be open at the time |
| **Slow Candle ↔** | Idea | You have four times as long to get out of the way | Burns down for good |
| **Bottle of Breath ↔** | Idea | Blows a charge, a swarm or arrows back | Once, until it is filled again |
| **Open Umbrella** | Idea | Nothing falling gets past it: stones, or what drops from the ceiling | Only from above, and your hand is full |
| **Breath Anchor** | In the game, common | Proposed: hold it fast, and nothing shoves you, throws you or drags you off | You don't move either |
| **Mending Thread** | Not built | Makes one hurt or broken part whole at once, even in the middle of it | One spool, one part |

**To not be found with**

| Artifact | State | In a fight | What speaks against it |
|---|---|---|---|
| **Jar of Quiet ↔** | In the game, rare | What hunts by ear has lost you | You don't hear it either |
| **Dark Lantern ↔** | In the game, rare | What hunts by eye has lost you | You hardly see. Doesn't help against ears or noses |
| **Bottled Noon ↔** | In the game, rare | Turns away what hates light. Proposed: blinds what lives in the dark | Ten seconds, and seen from everywhere |
| **Echo Shell ↔** | Idea | Sends it somewhere else | Works on ears only |
| **Bone of Contention ↔** | In the game, rare | Whatever has teeth has no eyes for you | Used up. Then it remembers you |
| **Rock-sight Lantern** | In the game, rare | Shows who is behind the wall before they are in front of it | It is a light |

**To get away with**

| Artifact | State | In a fight | What speaks against it |
|---|---|---|---|
| **Half a Door** | In the game, unique | Through it, and you are somewhere else | So is whatever comes through after you, unless you take the half with you |

**Augments**

| Augment | State | In a fight | What speaks against it |
|---|---|---|---|
| **Quills ↔** | In the game, rare, blue | Whatever grabs or bites you lets go | Louder steps |
| **Boulder** | Idea | Turn to stone: nothing hurts you, and what charges you runs into a rock | You can't move, and it can wait |
| **Moult** | Idea | Step out of a husk, and it goes for that | A new skin takes minutes |
| **Spring Shins ↔** | Idea | Up and out of it | Loud landing, and you need a ceiling high enough |
| **Swarm** | In the game, unique | Stream through a crack it doesn't fit through | You need a thin wall, and a second |
| **Small Weather** | In the game, common | Mist to vanish in | Doesn't help against ears or noses |
| **Feelers** | Idea | Bend toward what is coming, before you see or hear it | Don't say what it is |
| **Ember Heart, Brine Gills** | In the game | You stand in heat, or stay under water, where it can't follow | Some can |
| **Floater Sacs, Glider Membrane, Limpet Grip, Spinneret, Spare Hands** | The first three in the game, the others ideas | Being thrown off a ledge isn't the end | Nothing against the blow itself |
| **Mending Hands** | Not built | Heals you or a friend afterwards | Slow, and you both have to keep still |

**New, to talk about**

- **Thick Air.** Hold it up, and whatever comes at you fast slows down as if in honey: arrows, a pounce, a hammer. What comes slowly walks right through it, and your own blows are slowed as well.
- **Somebody Else's Coat.** Worn in the armor's place. Whatever looks at you sees one of its own kind. It stops no blow, and doesn't change how you sound or smell. People see a stranger, friends included.

**What is missing:**

- **Something that stops a single blow** while you can still move. Only Boulder does, and it roots you. Thick Air is for that.
- **Anything against noses.** Three artifacts are against eyes and two against ears. Only a pale skin off a creature helps, and it isn't an artifact.
- **An artifact worn as armor.** Somebody Else's Coat would be the first.

## Proposed: friends in a fight

- **Long things need room.** A spear or an axe swung in a narrow passage catches the wall, or whoever is beside you. A knife doesn't.
- **A shove works on friends,** which can also save one from what is coming.
- **Something that fights two watches one.** Who gets its back can do the most, and it turns to whoever hurts it.

## Proposed: how they fight

- **You can always see it coming.** Nothing lands without a wind-up you could have read. Deeper down the wind-ups are shorter, are heard rather than seen, or lie.
- **A miss costs them:** a tusk stuck in a root, a dive that ends on the ground, a jaw full of plank.
- **They don't stand and trade blows.** They circle, wait for your back, go for the light, call others, and back off when it goes badly.
- **Most give up** once they are hurt badly enough. Going after it is your choice.
- **The place works on everybody alike:** ledges, deep water, heat, a pit you dug, a door you shut, a lamp in the eyes.
- **They hurt each other too,** if you get them to.

## People and friends

The town's people have a count of health for head and body (`Numbers.HEALTH`), and arms and legs that are fine, hurt, broken or gone.

People think: they keep their distance, block with what they hold, go for the arm or the lamp, use ledges and shove, call for help, roll if they are any good, and give up or run when it goes badly. All of that is [built](#built). Whoever gives up
drops what is in their hand, and what happens then is up to you.

## Open

- How long the untouchable moment is, which only playing can tell.
- Whether a very big thing can be shoved at all, or only thrown off its blow.
- Whether something in the other hand can stop a blow.
- Whether a guard has a side too, now that blows do ([above](#swinging-with-the-mouse)). So far it is up or down, and stops what comes from the front.
- Damage down to the cube ([above](#what-comes-off)).

## To be built

Of the list this began with, the moves, the weapons, what a blow does, bow and thrown things, sneak attacks, armor, people who fight with sense and their animation are [built](#built). Left:

1. **The [offensive](#offensive-artifacts) and [defensive](#defensive-artifacts) artifacts,** those decided on by then.
2. **Hostile delvers** ([`delvers.md`](delvers.md)).
3. **Damage down to the cube,** if it is wanted.

Adding a creature or a weapon: [`adding.md`](../engine/adding.md).
