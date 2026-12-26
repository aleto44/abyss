package com.example.abyss.play;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Everything whoever fits the helmets says, in one place: more goes in here. They give people helmets for a living and have done it for years.
 * What they know is what anybody up in the town knows, and they have never been past the lip themselves. {@code NAME} is who sits before them,
 * {@code BEFORE} who sat there last and is dead.
 */
final class FitterWords {

    private FitterWords() {
    }

    /** What there is to tell, in the order they tell it. */
    enum Topic {
        HELMET, BAG,
        /** The blood relic, where there is one. */
        BLOOD,
        /** What becomes of the dead, where there is none. */
        WALL,
        WAY
    }

    /** How they took it when somebody walked out on them. It stays with them. */
    enum Temper {
        /** Nobody has. */
        NONE, ANGRY, ANNOYED, DEFEATED, AMUSED, WORRIED
    }

    /** What they do as they say something. */
    enum Act {
        /** They talk with their hands; they rub at the next helmet; they tap where a helmet sits. */
        TALK, WIPE, TAP,
        /** They hold out the bag, or put it down. */
        BAG, PUT,
        /** They go over to the arch; they point at what is behind it, at the lifts, at the hall that buys, and at the ledger. */
        ARCH, RELIC, LIFTS, HALL, LEDGER
    }

    record Line(Act act, String what) {
    }

    private static Line l(Act act, String what) {
        return new Line(act, what);
    }

    static String one(int dice, String... of) {
        return of[Math.floorMod(dice * 31 ^ dice >> 7, of.length)];
    }

    // ------------------------------------------------------------------ what they tell

    private static final Map<Topic, List<Line>> FIRST = new EnumMap<>(Topic.class);
    /** To whoever comes after somebody who is dead, or has to be told in one breath. */
    private static final Map<Topic, List<Line>> NEXT = new EnumMap<>(Topic.class);

    static {
        FIRST.put(Topic.HELMET, List.of(
                l(Act.TAP, "It's tight for an hour. Then you forget you've got it on."),
                l(Act.TALK, "While you wear it you won't be hungry, and you won't be thirsty. It sees to that. Don't ask me how."),
                l(Act.TALK, "So you leave it on, down there. There's nothing to eat, and nobody to ask."),
                l(Act.WIPE, "It's no help under water. And it won't keep the heat off you."),
                l(Act.WIPE, "Nobody up here makes them. They come out of the pit, same as the bags. The oldest one we have is just like yours."),
                l(Act.WIPE, "They're for delvers and nobody else. You're going down, so you get one. That's the whole rule.")));
        FIRST.put(Topic.BAG, List.of(
                l(Act.BAG, "This is yours as well."),
                l(Act.BAG, "Whatever fits in it, goes in it. You won't feel the weight. Go on, you'll try it with a rock, everybody does."),
                l(Act.BAG, "There's a lamp in there, a knife, and a few coins. That's from the town."),
                l(Act.PUT, "Long things hang on the outside. And there's a pouch for wood and stone, if you want to build yourself something."),
                l(Act.TALK, "Helmet and bag. Without those two, nobody lasts a week.")));
        FIRST.put(Topic.BLOOD, List.of(
                l(Act.RELIC, "There's one more thing. It's through the arch. Come and look at it."),
                l(Act.ARCH, "That's the blood relic."),
                l(Act.RELIC, "You give it a drop of your blood. Once. If you die down there, it may give you back, on that stone."),
                l(Act.ARCH, "It doesn't give everybody back. Those names cut round it all bled on it. Nobody knows what it goes by, and you don't find out beforehand."),
                l(Act.TALK, "And if it does, it's only you. What you had on you stays where you fell."),
                l(Act.TALK, "Nobody's going to make you. Some don't like the thought of it. If they die, they're dead.")));
        FIRST.put(Topic.WALL, List.of(
                l(Act.TALK, "And if you die down there, you're dead. I say it to everybody, so nobody can say I didn't."),
                l(Act.TALK, "We cut your name in the wall, across the falls. Somebody else gets the seat.")));
        FIRST.put(Topic.WAY, List.of(
                l(Act.LIFTS, "The lifts are over that way, on the lip. Get on when it stands, not when it moves."),
                l(Act.HALL, "What you bring up, the hall buys. That's over there."),
                l(Act.LEDGER, "And the book under the lamp is what the others found out. Read it, or don't."),
                l(Act.WIPE, "That's all I know. I've never been past the lip myself. Mind how you go, NAME.")));

        NEXT.put(Topic.HELMET, List.of(
                l(Act.TAP, "Leave it on. You won't be hungry and you won't be thirsty as long as you do."),
                l(Act.WIPE, "Same helmet as everybody's. It isn't the helmet that didn't come back.")));
        NEXT.put(Topic.BAG, List.of(
                l(Act.BAG, "Your bag. It's empty. Whatever fits, goes in, and you won't feel it."),
                l(Act.PUT, "BEFORE's is still down there with everything in it. Their book as well.")));
        NEXT.put(Topic.BLOOD, List.of(
                l(Act.RELIC, "And that's the blood relic, through the arch. One drop, and it may give you back if you die. It doesn't give everybody back."),
                l(Act.TALK, "BEFORE never gave it any. I'm only telling you.")));
        NEXT.put(Topic.WALL, List.of(
                l(Act.TALK, "BEFORE's name is in the wall now, across the falls. Go and look, if you like."),
                l(Act.TALK, "If you find them, read what they wrote down. That's what it's for.")));
        NEXT.put(Topic.WAY, List.of(
                l(Act.LIFTS, "Lifts are that way, on the lip."),
                l(Act.LEDGER, "What the others found out is in the book under the lamp. Go on, then, NAME. Mind how you go.")));
    }

    static List<Line> tells(Topic t, boolean next) {
        return (next ? NEXT : FIRST).get(t);
    }

    // ------------------------------------------------------------------ putting it on

    /** Before it goes on, as it comes down, and once it sits. */
    static String[] fits(Temper t, boolean next, int dice) {
        if (!next) {
            return new String[]{one(dice, "Hold still.", "Sit up. Hold still.", "Look at me. Good. Hold still."), "Chin in.", one(dice, "There. That's on.", "There. That sits.")};
        }
        return switch (t) {
            case NONE -> new String[]{"You're next, then. Hold still.", "Chin in.", "There. BEFORE sat where you're sitting."};
            case ANGRY -> new String[]{"Another one. The last one walked out on me. Hold still.", "Chin in.", "There. Now you know as much as BEFORE did."};
            case ANNOYED -> new String[]{"Another one. This time I'd like to finish a sentence.", "Chin in.", "On. Good."};
            case DEFEATED -> new String[]{"Hold still. I never got to tell BEFORE half of it.", "Chin in.", "There."};
            case AMUSED -> new String[]{"Sit. I had a coin on BEFORE. That's gone.", "Chin in.", "There. Suits you."};
            case WORRIED -> new String[]{"Hold still. Please. I'm not losing another one like that.", "Chin in.", "There. And you stay till I'm done."};
        };
    }

    /** They got up before it was on. */
    static String upEarly(int dice) {
        return one(dice, "Up already. All right, it's on.", "Wait, wait. There. It's on.", "In a hurry. Fine. It's on.");
    }

    // ------------------------------------------------------------------ along the way

    /** They look round and aren't listening; and are back. */
    static String waits(int dice) {
        return one(dice, "Have a look round. I'll wait.", "Take your time.", "Go on, look. I'm not going anywhere.");
    }

    static String resumes(int dice) {
        return one(dice, "Where was I.", "Right. As I was saying.", "Now, then.");
    }

    /** Whoever doesn't come along to the arch is told where they are. */
    static String comesBack() {
        return "Or I tell you here. It's all the same to me.";
    }

    static String tookBag(int dice) {
        return one(dice, "That's yours, yes.", "Yes, take it. It's yours.");
    }

    /** They gave blood before anybody told them what for; and after. */
    static String[] bledEarly() {
        return new String[]{"I was getting to that one.", "It knows you now. If you die down there, it may give you back. Or not. The names round it all bled on it. Your things stay down there either way."};
    }

    static String bled(int dice) {
        return one(dice, "There. That's all it wants.", "That's it done. You'll forget it's there.");
    }

    // ------------------------------------------------------------------ walking out on them

    /** What they call after somebody who walks off in the middle of it: at once, and from the door or back at the table. */
    static String[] walksOut(Temper t, boolean next) {
        if (next) { // the one before did, or somebody did
            return switch (t) {
                case NONE -> new String[]{"Oh.", "Well."};
                case ANGRY -> new String[]{"Not you as well!", "Go and lie next to the other one, then!"};
                case ANNOYED -> new String[]{"Naturally.", "I should just hang them by the door."};
                case DEFEATED -> new String[]{"This one too.", "I'll start on the next helmet, then."};
                case AMUSED -> new String[]{"And there goes the next!", "I'm not putting a coin on this one."};
                case WORRIED -> new String[]{"No, no, no. Not again. Come back!", "Go slowly! At least go slowly!"};
            };
        }
        return switch (t) {
            case NONE -> new String[]{"Oh.", "Well."};
            case ANGRY -> new String[]{"Hey! I'm talking to you!", "Go on, then! Break your neck! See if I care!"};
            case ANNOYED -> new String[]{"No, no. Don't mind me.", "Every time."};
            case DEFEATED -> new String[]{"And there they go.", "I don't know why I bother."};
            case AMUSED -> new String[]{"Ha! In a hurry to fall off something?", "They all come back for the rest of it."};
            case WORRIED -> new String[]{"Wait! You haven't heard the half of it!", "Then hold on to the rail! Do you hear me? Hold on to the rail!"};
        };
    }

    /** The same when the bag is standing there still. */
    static String leavesBag(Temper t) {
        return switch (t) {
            case NONE -> "Your bag.";
            case ANGRY -> "And take your bag!";
            case ANNOYED -> "The bag stays here, then. It can wait. I can't.";
            case DEFEATED -> "They've left the bag. They've even left the bag.";
            case AMUSED -> "You'll be back for the bag!";
            case WORRIED -> "Your bag! At least take your bag!";
        };
    }

    /** Whether they throw it after them. */
    static boolean throwsBag(Temper t) {
        return t == Temper.ANGRY || t == Temper.WORRIED;
    }

    static String again(int dice) {
        return one(dice, "Of course.", "Right.", "And off again.");
    }

    static String cameBack(Temper t) {
        return switch (t) {
            case NONE -> "Back again.";
            case ANGRY -> "Oh, it's you. Got tired of being clever?";
            case ANNOYED -> "Back, are we. I'd got as far as telling the door.";
            case DEFEATED -> "You came back. Huh. They don't, mostly.";
            case AMUSED -> "There they are. What did I say?";
            case WORRIED -> "Oh, good. Good. Stay there. Just listen.";
        };
    }

    // ------------------------------------------------------------------ later on

    /** What they say when they are spoken to, or somebody comes by whom they know. */
    static String greets(Temper t, boolean hit, boolean sorry, boolean heard, int dice) {
        if (hit && !sorry) {
            return one(dice, "You keep your hands where I can see them.", "I put a helmet on you and you hit me.", "Not so close.");
        }
        if (t == Temper.NONE || sorry && t != Temper.WORRIED) {
            return heard || sorry ? one(dice, "NAME. Does it sit right?", "Still in one piece. Good.", "Back up again. How's the helmet?", "Let's see it. No dents. Good.")
                    : one(dice, "Need something? I only do the helmets.", "Helmet trouble?", "Yes?");
        }
        return switch (t) {
            case ANGRY -> one(dice, "What.", "Look who's got time to talk.", "The door's over there. You know the way.");
            case ANNOYED -> one(dice, "Yes? I'll keep it short. You like it short.", "I'm in the middle of something. You'd know nothing about that.", "Is this going to take longer than last time?");
            case DEFEATED -> one(dice, "Oh. You.", "You're still alive. That's something, I suppose.", "I'd have told you. Never mind.");
            case AMUSED -> one(dice, "There goes the fastest delver in town.", "In a hurry again?", "Still not fallen off anything? I'm losing money.");
            default -> one(dice, "You're back! Turn round. Let me look at you.", "I heard the lift and I thought, let it be NAME.", "Have you eaten? No. Of course you haven't. Sorry. Habit.");
        };
    }

    /** Asked for something they had wanted to tell and couldn't, some don't say it at the first asking. Null for whoever does. */
    static String notAtOnce(Temper t) {
        return switch (t) {
            case ANGRY -> "Oh, now you want to know.";
            case ANNOYED -> "I told the door all about it. Ask the door.";
            default -> null;
        };
    }

    static String asks(Topic t) {
        return switch (t) {
            case HELMET -> "What does the helmet do?";
            case BAG -> "What about the bag?";
            case BLOOD -> "What's that behind the arch?";
            case WALL -> "What if I die?";
            case WAY -> "Where do I go from here?";
        };
    }

    /** All of it in one breath. */
    static String answers(Topic t) {
        return switch (t) {
            case HELMET -> "It keeps you fed and watered. Leave it on. It's no use under water, or in a fire. They come out of the pit, and only delvers get one.";
            case BAG -> "Whatever fits, goes in, and it never gets heavy. Long things on the outside, wood and stone in the pouch.";
            case BLOOD -> "The blood relic. One drop, and if you die it may give you back. It doesn't give everybody back, and nobody knows why. Your things stay where you fell.";
            case WALL -> "Then you're dead, and we cut your name in the wall. What you had stays down there, for whoever finds it.";
            case WAY -> "Lifts on the lip. The hall buys what you bring up. What everybody found out is in the book under the lamp.";
        };
    }

    static String sorry(boolean hit) {
        return hit ? "I'm sorry I hit you." : "I'm sorry I walked out.";
    }

    static String forgives(Temper t, boolean hit) {
        if (hit) {
            return t == Temper.ANGRY ? "You should be. All right. All right." : "It hurt. All right.";
        }
        return switch (t) {
            case ANGRY -> "Hm. Well. I shouldn't have shouted.";
            case ANNOYED -> "That's more than I usually get.";
            case DEFEATED -> "You don't have to say that. But thank you.";
            case AMUSED -> "Don't be. It was the best part of my day.";
            default -> "Never mind that. You're here, aren't you?";
        };
    }

    /** With something they give them that they needn't. */
    static String gives(Temper t) {
        return switch (t) {
            case AMUSED -> "I had a coin on you coming back up. Here, that's your half.";
            case WORRIED -> "Take this. Put it where you can reach it.";
            default -> "Here. That's from me, not from the town.";
        };
    }
}
