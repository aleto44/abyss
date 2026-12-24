package com.example.abyss.play;

import com.example.abyss.item.Dealings;
import com.example.abyss.item.Dealings.Trust;
import com.example.abyss.item.Item;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Person;
import com.example.abyss.life.Standing;
import com.example.abyss.play.Town.Choice;
import com.example.abyss.play.Town.Talk;

import java.util.List;

/**
 * Those with more to them than a counter: the leader, his clerks who keep people's coins, the smuggler at the port and their friend at the
 * ropeway ({@code docs/game/economy.md}). How far the smuggler trusts a party is only ever to be heard in how they talk.
 */
final class Dealers {

    private final Town town;
    private final Play play;
    private final Dealings deals;

    Dealers(Town town) {
        this.town = town;
        play = town.play;
        deals = play.dealings;
    }

    private static String one(int dice, String... of) {
        return of[Math.floorMod(dice * 31 ^ dice >> 7, of.length)];
    }

    /** What the smuggler calls them. They never ask for the real one. */
    private static final String[] BY_NAMES = {"Ledge", "Lantern", "Sparrow", "Rope-end", "Saltfoot", "Magpie", "Candle", "Heron"};

    String byName() {
        return BY_NAMES[Math.floorMod(town.id().hashCode() * 7 + (int) town.seed(), BY_NAMES.length)];
    }

    /** What one of these says when they are spoken to, or null for anybody else. */
    String greets(Person p, int dice) {
        Standing s = town.standing();
        if (p.isLeader()) {
            String due = s.killed() > 0 || s.mood().ordinal() > 1 ? null : due();
            return s.killed() > 0 ? one(dice, "You have been killing my people. I had plans for them.", "Ah. The one who breaks things.")
                    : s.mood().ordinal() > 1 ? "The guards are looking for you, and here you are, looking at me. How nice."
                    : due != null ? due
                    : deals.eaten() == 0 ? one(dice, "Come closer. I don't get up.", "A new face. Mine used to be new.")
                    : one(dice, "You again. Good. What did you bring?", "Is that for me?", "I can smell the bag from here.", "Sit, if you find somewhere. I have the chair.");
        }
        if (p.role().equals(Folk.CONTACT)) {
            return deals.trust() == Trust.TOLD ? one(dice, "Lid's up. Be quick.", byName() + ", isn't it? Stand so they can't see your hands.", "Next crate goes down in a minute. It's nice and empty.")
                    : one(dice, "Mind the crates.", "Full ones up, empty ones down.", "Busy.");
        }
        if (p.role().equals("scribe") && s.mood().ordinal() < 2 && s.killed() == 0) {
            return due();
        }
        if (!p.role().equals(Folk.SMUGGLER)) {
            return null;
        }
        if (deals.ready()) {
            deals.told();
            return "That's a long walk you keep making, " + byName() + ". There's somebody at the ropeway, up in town, who sees to the empty crates. Nobody ever looks in an empty crate. Say I sent you.";
        }
        if (s.mood().ordinal() > 1 && deals.trust() != Trust.STRANGER) {
            return "I hear they're after you. That makes two of us. What have you got?";
        }
        return switch (deals.trust()) {
            case STRANGER -> one(dice, "Hm.", "What.", "Show me, or walk on.");
            case CURIOUS -> one(dice, "You. Where was the last one from? No, don't tell me here.", "How deep do you go for these?", "The last one's across the water already. They asked if there's more where it came from.");
            case NAMED -> one(dice, byName() + ". Good. What have you got?", "I've started calling you " + byName() + ". I don't want the real one.", "Quiet tonight, " + byName() + ". Quiet every night. That's the trouble with no night.");
            case TOLD -> one(dice, byName() + ". You walked all this way? You must have something good.", "How's our friend with the crates, " + byName() + "?", "I pay best here. You know that, " + byName() + ".");
        };
    }

    /** Puts together what one can say to one of these. False for anybody else, who is asked the usual things. */
    boolean menu(Talk t) {
        Person p = t.who;
        List<Choice> c = t.choices;
        if (p.isLeader()) {
            boolean welcome = town.free() || town.standing().mood().ordinal() < 2 && town.standing().killed() == 0;
            c.add(new Choice("I brought you something.", () -> {
                if (welcome) {
                    town.shop(p, true);
                } else {
                    town.says("From you? No. It would taste of trouble.");
                }
            }));
            c.add(new Choice("What do you do with them?", () -> town.says(one(town.dice(), "Some go on a ship. The best stay with me. You see where.", "I had one, once, and I wanted another. That's all there is to tell.",
                    "Everybody down there changes a little. I only did it sitting down."))));
            c.add(new Choice("What's behind the curtain?", () -> town.says(one(town.dice(), "I am.", "The rest of me. It's shy.", "A builder asked that. He builds very quietly now."))));
            c.add(new Choice("What would you like to have?", () -> town.says(wants())));
            c.add(new Choice("That's all.", town::leave));
            return true;
        }
        if (p.role().equals("scribe") && !town.free()) {
            if (deals.kept() > 0 || play.own.bag.coins() > 0) {
                c.add(new Choice("About my coins.", () -> coins(t)));
            }
            return false;
        }
        if (p.role().equals(Folk.CONTACT) && deals.trust() != Trust.TOLD) {
            c.add(new Choice("What do you do here?", () -> town.says("I see to the crates. The full ones come up, I send the empty ones down again. It's not hard.")));
            c.add(new Choice("What's new in town?", () -> town.says("Couldn't tell you. I look at crates.")));
            c.add(new Choice("That's all.", town::leave));
            return true;
        }
        if (!Folk.shady(p)) {
            return false;
        }
        boolean smuggler = p.role().equals(Folk.SMUGGLER);
        c.add(new Choice(smuggler ? "I've something from below." : "I've something for an empty crate.", () -> town.shop(p, true)));
        if (smuggler) {
            c.add(new Choice(deals.trust() == Trust.STRANGER ? "What's in the coat?" : "What have you got?", () -> town.shop(p, false)));
            c.add(new Choice("Who do you sell to?", () -> town.says(deals.trust() == Trust.STRANGER ? "People who don't ask that."
                    : one(town.dice(), "Somebody across the water. They put them behind glass. He puts them behind his teeth.", "Whoever comes in on the next ship and has a cabin with a lock."))));
        } else {
            c.add(new Choice("How does it get out?", () -> town.says("The rope goes down with empty crates all day. One of them isn't. " + (town.standing().mood() == Standing.Mood.FINE ? "I keep a little for my trouble." : "And I haven't seen you, by the way."))));
        }
        c.add(new Choice("That's all.", town::leave));
        return true;
    }

    /** He never says no to anything, but there is always something he hasn't had. */
    private String wants() {
        return deals.eaten() == 0 ? "Something. Anything. I haven't tasted it yet, so I can't say."
                : one(town.dice(), "Something new. I always give a little more for the first taste.", "The same again is fine. I never get enough of any of them.", "Tell me what it is before you hand it over. I like to know what I'm about to be.");
    }

    /** Hands over what the hall has for them because somebody else of the party brought him something new. Null if there is nothing. */
    private String due() {
        int coins = deals.collects(Play.ME);
        if (coins == 0) {
            return null;
        }
        play.own.bag.put(Item.coins(coins));
        play.say("+" + coins + " coins");
        return "One of yours brought something nobody here had seen before. That's paid to all of you. Here is your part.";
    }

    // ------------------------------------------------------------------ what the hall keeps for them

    private void coins(Talk t) {
        int has = play.own.bag.coins();
        int kept = deals.kept();
        town.says(kept == 0 ? "The hall will look after your coins. They stay here whatever happens to you, and they're here when you come back." : "There are " + kept + " coins under your name.");
        t.choices.clear();
        if (has > 0) {
            t.choices.add(new Choice("Keep all of it. (" + has + " coins)", () -> put(t, has)));
        }
        if (has > 100) {
            t.choices.add(new Choice("Keep all but 50. (" + (has - 50) + " coins)", () -> put(t, has - 50)));
        }
        if (kept > 100) {
            t.choices.add(new Choice("I'll have 100 of it.", () -> put(t, -100)));
        }
        if (kept > 0) {
            t.choices.add(new Choice("I'll have it back. (" + kept + " coins)", () -> put(t, -kept)));
        }
        t.choices.add(new Choice("Something else.", town::menu));
    }

    /** So many coins go to the hall, or with a minus come back. */
    private void put(Talk t, int coins) {
        if (coins > 0 && !play.own.bag.pay(coins)) {
            return;
        }
        if (coins < 0) {
            play.own.bag.put(Item.coins(-coins));
        }
        deals.keep(coins);
        coins(t);
    }

    // ------------------------------------------------------------------ a deal

    /** What one of these gives of what the hall would at its best. */
    static double share(Person p) {
        return p.role().equals(Folk.SMUGGLER) ? Numbers.SMUGGLER : Numbers.CONTACT;
    }
}
