package com.example.abyss.play;

import com.example.abyss.item.Kind;
import com.example.abyss.world.gen.Layer;

import java.util.List;

/**
 * Who lives in the shelters below, one household to a layer that has a shelter: what they are called, what they are there, and what they have to say. Two are the town's camps, where coins
 * are good; in the others somebody keeps a lamp who came down once and stayed ({@code docs/game/keepers.md}).
 *
 * @param camp  whether it is one of the town's
 * @param relic whether whoever keeps it has given their blood to a relic that stands there
 * @param lamp  what the shelter is called in the middle of a sentence
 */
record Household(Layer layer, String lamp, boolean camp, boolean relic, List<Member> people) {

    /**
     * One of them.
     *
     * @param look   how they look ({@code Looks.below})
     * @param role   what they are, as whoever looks at them is told
     * @param arms   what they take up if they have to
     * @param away   on one day in so many they are somewhere else; 0 for never
     * @param greets what they say first
     * @param tells  what they tell of themselves, of the place and of whoever was there before, in turn
     * @param bread  what they say to a loaf
     */
    record Member(String look, String name, String role, Kind arms, int away, String[] greets, String[] tells, String bread) {
    }

    private static String[] of(String... lines) {
        return lines;
    }

    private static final List<Household> ALL = List.of(
            new Household(Layer.THE_EDGE, "the Stovepipe", true, false, List.of(
                    new Member("stove-0", "Jorun", "storekeeper", Kind.HAMMER, 0, of("Shut the door, the stove's on.", "Down or up? Sit, whichever it is.", "Boots off the bench. Then we can talk."),
                            of("Every board in here came down on somebody's back. I know whose. They remind me.", "I count what goes out and what comes in. What goes down past us I don't count.",
                                    "The lifts were to come as far as this once. They sent a man to look at the rock. He looked at it, and went home.",
                                    "We've no relic here. If you've bled on the one in the hall, and it wants you back, that's where you wake. It's a long way down again for your things. Most it doesn't want."),
                            "We've bread. Keep it for somebody further down. They'll cry."),
                    new Member("stove-1", "Pell", "cook", Kind.KNIFE, 0, of("There's stew. There's always stew.", "Mind the pot.", "You look like you slept on a ledge."),
                            of("The pipe goes up through the roof so that you see the smoke before you see us. My idea. Jorun says it was Jorun's.", "The helmet feeds you, I know. It doesn't taste of anything. That's why they all stop here on the way up.",
                                    "I was going to stay one winter."), "Half a day old and carried by hand. Somebody loves you. Eat it yourself."),
                    new Member("stove-2", "Dirk", "carrier", Kind.HAMMER, 2, of("Just down. Give me a moment to get my back straight.", "You're standing where I put things.", "Lifts were running when I left."),
                            of("One day down, one day up. If there's something the town hasn't got, I haven't got it either.", "Poles with a rag on. If you can see one, you're on the path. If you can't, don't move.",
                                    "The old people went up and down here too. There's steps under the path, if you scrape. They fit your foot."), "No, no. I carried that. I can't look at it."))),
            new Household(Layer.FOREST_DEPTHS, "the Low Lamp", true, false, List.of(
                    new Member("low-0", "Hanne", "innkeeper", Kind.AXE, 0, of("In you come. Wipe your feet, it's a house.", "Another one with a lamp. Good. Sit anywhere that isn't wet.", "There's a bed if you want it, and nobody'll ask what for."),
                            of("My mother kept it, and her uncle before. The posts are for the floods. The rock's for what falls. The lamp's for you.", "You're as deep as a mule can go. After us nobody brings you anything.",
                                    "Those who keep a lamp further down don't come up. Some send word. Take them bread, if you've room. Not gold. Bread.",
                                    "There's old steps behind the stall. Older than the companies. We put the turnips on them."),
                            "That's town bread. Oh, that's kind. We bake, but it never rises down here."),
                    new Member("low-1", "Oswin", "cook", Kind.KNIFE, 0, of("Not in the kitchen. All right, in the kitchen.", "Smell that? No, the other one. That's the soup.", "Hungry? You don't have to be. That's not what it's for."),
                            of("I came down as a delver. I got as far as the soup.", "We mend with what's here. That end of the bar is the town's, this end's off a tree that fell on the town's end.",
                                    "Wood from here doesn't burn like wood from up there. It takes its time and it talks."), "Give that here before anybody sees it."),
                    new Member("low-2", "Nel", "innkeeper's eldest", Kind.STAFF, 0, of("Are you going further? Everybody's going further.", "I've swept that. I'm only saying.", "Did you see the lamp from the top? How far off?"),
                            of("I've never been up. I've been down as far as the edge of this, and looked. It was all floating.", "I know every lamp there is, from people telling me. I say them over before I sleep. Tethered house, Wind Door, Rain House.",
                                    "Gorse says the old people went down and the abyss ate them. Mother says they went down and liked it."), "Is that what it's like up there? It's so... it's mostly air."),
                    new Member("low-3", "Gorse", "mule driver", Kind.STAFF, 3, of("Don't stand behind Biscuit.", "I'm off again when the mule is. That's not up to me.", "Got anything heavy? Biscuit's bored."),
                            of("Down with flour, up with whatever you lot have pulled out of a hole. I don't look in the chests. Biscuit won't walk next to some of them.", "I can take a find up to the hall for you. They pay me, I pay you, Biscuit gets an apple. One in eight, that is.",
                                    "The mule stops where the mule stops. I pulled once. Down there's something it knows and I don't."), "Biscuit'll have that if you don't look out."))),
            new Household(Layer.HANGING_GARDENS, "the tethered house", false, false, List.of(
                    new Member("tether-0", "Ilse", "keeper of the tethered house", Kind.KNIFE, 0, of("Hold on to something. You'll get used to it, and then you mustn't.", "Slowly. Everything here goes further than you meant.", "Somebody with weight in them. I can hear it on the rope."),
                            of("I meant to rest here a week. That was eighteen years ago. My bones have gone thin as straw. In the town I'd break getting out of a chair.", "That kettle is the last thing I have from up there. Everything else is vine by now. I mend a hole in the canvas, and then there's no canvas.",
                                    "The ones who went on built round halls, up where I come from. Everybody could see everybody. I think about that. I haven't seen everybody in a while.",
                                    "They lit lamps too, before us. I say it was for whoever was slow. To show them the way down."),
                            "Bread. Is that... it's heavy. Look, I have to hold it with both hands. Let me sit with it a moment."))),
            new Household(Layer.THE_THROAT, "the Wind Door", false, true, List.of(
                    new Member("wind-0", "Brock", "keeper of the Wind Door", Kind.HAMMER, 0, of("SHUT IT BEHIND YOU! Oh. It shuts itself. SIT DOWN!", "WHAT? YOU'LL HAVE TO SAY IT TO THIS EAR!", "YOU CAME BETWEEN BREATHS! CLEVER! OR LUCKY!"),
                            of("THIRTY YEARS OF THAT WIND! THE LEFT ONE WENT FIRST! I DON'T MISS IT!", "THE DOOR ISN'T MINE! IT WAS HERE! THE ONES WHO WENT ON CUT IT, AND IT STILL SHUTS! YOU TRY AND MAKE ONE!",
                                    "THE NET ON THE BED IS SPINNERS'! THEY DON'T MIND! I ASKED!", "I'VE DIED FOUR TIMES! WIND, WIND, WIND AND A SPINNER! IT KEEPS HAVING ME BACK! NOBODY SAYS WHY!"),
                            "BREAD! I'D FORGOTTEN IT HAD A NOISE! LISTEN! THE CRUST!"))),
            new Household(Layer.CLOUD_FLOOR, "the Rain House", false, false, List.of(
                    new Member("rain-0", "Sefa", "keeper of the Rain House", Kind.STAFF, 0, of("sh. sit. they're close tonight.", "you set your feet down well. most don't.", "the rain covers us. talk under it."),
                            of("i had a voice. i put it away. you'd be surprised how little it was for.", "they don't see. they never have. they stand and listen, and something as loud as you is the only thing in the world.", "the roof is slate so that it's loud. loud is safe, if it's the rain.",
                                    "the ones who went on had a hall near here. the steps are too high for me. not much. as if whoever cut them had grown."),
                            "it crackles. ...i'll eat it when it rains."))),
            new Household(Layer.THE_SPLINTERS, "Bracket camp", false, false, List.of(
                    new Member("bracket-0", "Rook", "partner in Bracket camp", Kind.SWORD, 0, of("Friend! You've the look of somebody with something to swap.", "Come in, come in. Mind your bag. I say that to everybody.", "No blades at the table. We're respectable."),
                            of("Partners, all three. Share and share alike. Tansy counts.", "Where do we get it? People put things down. We pick things up. It's housekeeping.", "The old ones? I'll tell you what I tell everybody. They're not down there. You're wearing them. ...That's what I tell everybody."),
                            "I'll give you a sword for that. No, I'm joking. Am I?"),
                    new Member("bracket-1", "Tansy", "partner in Bracket camp", Kind.KNIFE, 0, of("What have you got? Show me the good one.", "Don't let Rook sell you the rope.", "Four hands. Yes. You can look."),
                            of("Everything here is worth something to somebody. That's not dishonest. That's arithmetic.", "The planks are fungus. They don't burn, they don't rot, and if one breaks it's there again in a month.", "Sleep here if you like. I'd put your bag under your head. I'd do it with my own mother here."),
                            "Fresh? ...Fresh. Don't show Jem."),
                    new Member("bracket-2", "Jem", "partner in Bracket camp", Kind.AXE, 0, of("Mm.", "They're the ones who talk.", "You're bleeding on the good planks. No? Then somebody was."),
                            of("I carry.", "Rook found me on a ledge. Both legs. Rook says it was Rook.", "Steps down here are too high. Not for me. I like them."), "...All of it?"))),
            new Household(Layer.UPSIDE_DOWN_FOREST, "the Hangers", false, false, List.of(
                    new Member("hanger-0", "Linde", "mender", Kind.STAFF, 0, of("Let me see your hands. Now the rest of you.", "You're favouring a side. Everybody is, by the time they get to me.", "Don't drop anything. It's a long way, and I like it down there clean."),
                            of("They grew in on their own. I was a butcher. I suppose it thought that was funny.", "It takes a minute and a half for one step of better. I count. You can count too, it helps.", "The room's alive. If it creaks at night, it's only turning over.",
                                    "Most of what you've got growing in you was alive once. Nobody up there asks what. I don't either, and I've got my hands in it."),
                            "Oh, that's not for me. ...It is? Then you'll sit and have half."))),
            new Household(Layer.OCEANIA, "the tide house", false, true, List.of(
                    new Member("tide-0", "Maren", "keeper of the tide house", Kind.SPEAR, 0, of("You came at the ebb. Good. You've till the hammer rings.", "Sit. Dry off. It's not often somebody walks in.", "One more. I'll cut you in the wall, if you like. Not with the keepers. Under."),
                            of("The marks on the wall are us. Everybody who's kept this. I'm the last one, and there's room under me.", "This is where they quarrelled, the ones who went on. Some had looked at what it was making of them. They stayed, and lit lamps. The others didn't.",
                                    "The stone back there is older than any of us on the wall. Their blood's in it. And not one of them has ever come out. I've sat and waited. I can't tell you whether they didn't die, or didn't want to, or weren't let.",
                                    "They say the lamps are to show the way down. I don't believe it. I think they're for whoever turns round. Nobody's ever come back up. So we keep them lit.",
                                    "The drowned town has its doors on the wrong side. Every one looks away from the hole. You build a door like that when you don't want to see it in the morning."),
                            "My mother's hands smelled of that. Thank you. I'd stopped being able to remember them."))),
            new Household(Layer.THE_DRAIN, "the Waiting Bell", false, false, List.of(
                    new Member("bell-0", "Corin", "delver", Kind.SPEAR, 2, of("It's not mine. I only fill the lamp.", "If the bell goes, get in and hold on to me or the wall. The wall's better.", "Didn't think there was anybody but me."),
                            of("Nobody lives here. You couldn't. You wait in it, and then you go.", "I was in here with somebody once, for the whole of an eruption. We didn't speak. I'd know their boots anywhere.", "I came down with five others. I don't say that to be asked about it.",
                                    "The one in the Boiler was a delver. If it says anything to you, answer. It doesn't get much practice."),
                            "...I'd have sworn I didn't miss anything."))),
            new Household(Layer.THE_BOILER, "the Last House", false, true, List.of(
                    new Member("last-0", "Wick", "keeper of the Last House", Kind.AXE, 0, of("Somebody. ...Somebody. Wait. I had a word for this. Welcome.", "Stand in the middle. The walls are hot.", "You've still got your own face. Good. Keep looking at it."),
                            of("I had a name. It was longer. I kept the end of it.", "It grows. Then it's quiet. Then it grows. I don't mind any more. I did mind.", "There's a hall. By the lava. It has a seat, and it hasn't got a door. I've been round it. I've been round it many times.",
                                    "The ones who went on are still there. I don't mean bones. I went as far as where the floor stops. Something there knew what I was called. All of it.",
                                    "Everything in me leans, down there. Like grass."),
                            "This is. I know this. This is a morning."))));

    /** Who lives in a layer's shelter, or null. */
    static Household in(Layer layer) {
        return ALL.stream().filter(h -> h.layer == layer).findFirst().orElse(null);
    }

    static List<Household> all() {
        return ALL;
    }

    /** The next shelter down from this one, or null for the last. */
    Household next() {
        int i = ALL.indexOf(this) + 1;
        return i < ALL.size() ? ALL.get(i) : null;
    }

    /** How somebody's blood is written in the relic of a house. */
    String blood() {
        return people.getFirst().name() + " of " + lamp;
    }
}
