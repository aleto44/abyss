package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Folk.Crime;
import com.example.abyss.life.Look.Held;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What the people of the island say: about their work, about what is going on, and when something happens. */
final class Words {

    private Words() {
    }

    private static String one(int dice, String... of) {
        return of[Math.floorMod(dice * 31 ^ dice >> 7, of.length)];
    }

    // ------------------------------------------------------------------ called out

    static String shout(Crime c, boolean child, boolean feared, int dice) {
        if (child) {
            return one(dice, "Mama!", "Run!", "Go away!");
        }
        if (feared) {
            return one(dice, "Don't! Take what you want!", "It's them. Keep still.", "Please.", "We won't stop you.");
        }
        return switch (c) {
            case THEFT -> one(dice, "Hey! That isn't yours!", "Thief!", "Put that back!", "I saw that!");
            case HOLD_UP -> one(dice, "Guards! Robbers!", "Help! They've got a blade!", "Somebody fetch the watch!");
            case BLOW, GUARD_BLOW -> one(dice, "Stop it!", "Guards!", "They've gone mad!", "Get off!");
            case KILLING, GUARD_KILLING -> one(dice, "Murder!", "They killed somebody!", "Guards! Guards!", "Run, run!");
            case BREAKING -> one(dice, "That's somebody's house!", "What are you doing to that wall?", "Stop breaking things!");
        };
    }

    static String stop(Standing.Mood mood, int dice) {
        return switch (mood) {
            case FINE, OWES -> one(dice, "You there. A word.", "Stay where you are.", "Hold on. I saw that.");
            case WANTED -> one(dice, "Stop! You're coming with me!", "Hands where I can see them!", "Stand still, in the leader's name!");
            case HUNTED -> one(dice, "There! Bring them down!", "No more talking!", "Surround them!");
        };
    }

    /** Somebody who fights and gets the worst of it. */
    static String help(boolean guard, int dice) {
        return guard ? one(dice, "To me! Over here!", "Another hand here!", "They're at the end of my spear! Come on!") : one(dice, "Help! Somebody!", "Over here! Help me!", "Don't just stand there!", "Get them off me!");
    }

    /** Whoever comes to help them. */
    static String stands(int dice) {
        return one(dice, "Leave them be!", "Two of us, now.", "Hey! Pick on me!", "That's enough out of you!");
    }

    /** Whoever has had enough. */
    static String gives(boolean guard, int dice) {
        return guard ? one(dice, "Enough. I'm done.", "All right! It's down, look.", "They don't pay me for this.") : one(dice, "I give up! Please!", "Enough! Enough!", "Stop! I've got nothing left!", "Take it. Take what you want.");
    }

    /** Whoever is hit after that. */
    static String mercy(int dice) {
        return one(dice, "I gave up!", "Why? I stopped!", "No, no, no!");
    }

    /** Whoever sees that. */
    static String shame(boolean killed, int dice) {
        return killed ? one(dice, "They'd given up! They had their hands up!", "That was murder. Nothing else.") : one(dice, "They've given up! Leave off!", "Their hands were up!");
    }

    /** What the leader has to say to a blow. */
    static String struck(int dice) {
        return one(dice, "Was that you? How small.", "Oh, do stop. You'll wake the rest of me.", "I felt that. Somewhere at the back, a little later.");
    }

    // ------------------------------------------------------------------ who fights

    private static final Set<String> STURDY = Set.of("smith", "lumberjack", "quarryman", "hunter", "butcher", "docker", "stone cutter", "log carrier", "sailor", "lift hand", "ledge hand", "capstan hand", "rope hand",
            "timber master", "sawyer", "strong-room man", "bearer", "guest", "delver", "fitter");

    /** Whether they hit back when they are hit. */
    static boolean sturdy(String role) {
        return STURDY.contains(role);
    }

    static Kind weapon(String role, int delver) {
        return switch (role) {
            case "smith", "stone cutter" -> Kind.HAMMER;
            case "lumberjack", "log carrier" -> Kind.AXE;
            case "quarryman" -> Kind.PICK;
            case "butcher" -> Kind.CLEAVER;
            case "hunter" -> Kind.KNIFE;
            default -> delver > 1 ? Kind.JOINT_PICK : delver >= 0 ? Kind.KNIFE : null;
        };
    }

    // ------------------------------------------------------------------ talk

    /** What somebody says when they are spoken to. */
    /** Out of their sleep. */
    static String mumble(Person p, double hour, int dice) {
        if (hour > 6.5 && hour < 19) {
            return p.isChild() ? "Mm." : one(dice, "I work nights. Go away.", "Mm. When it's dark.", "Some of us were up all night so you could ride down.");
        }
        return p.isChild() ? one(dice, "Is it morning?", "Mm.") : one(dice, "Mm? It's the middle of the night.", "Come back when it's light.", "What. No. Tomorrow.", "Mm. The hall has somebody up. Ask there.");
    }

    static String greet(Person p, Standing s, boolean feared, double hour, int dice) {
        boolean night = hour < 5 || hour > 20.7;
        if (p.isChild()) {
            return one(dice, "Are you a delver? You look like a delver.", "I'm going down there when I'm big.", "I found a snail. It's mine.", "Did you see the bonedroppers?");
        }
        if (feared && s.mood().ordinal() > 0) {
            return one(dice, "Whatever you need. Take it.", "I never saw you. Please.", "Yes? Anything. Yes.");
        }
        if (s.killed() > 0) {
            return one(dice, "I know what you did. Say what you want and go.", "People talk about you. Not kindly.", "Keep your hands where they are.");
        }
        if (s.mood().ordinal() > 1) {
            return one(dice, "The guards are looking for you.", "I shouldn't be seen talking to you.", "You've got nerve, coming here.");
        }
        if (p.guard() >= 0) {
            return s.mood() == Standing.Mood.OWES ? "You've a fine to pay. Settle it, and we're done." : p.guard() == 2 ? one(dice, "The hall is open. Your hands stay off what's in it.", "Speak.")
                    : one(dice, "Keep to the street and we'll get along.", night ? "Quiet night. Keep it that way." : "Quiet day. Keep it that way.", "Everything here belongs to somebody. Remember that.");
        }
        return switch (p.delver()) {
            case 0 -> one(dice, "Three days down and I've been sick on two of them.", "They gave me a bag, a lamp and this helmet. I haven't been hungry since. I miss it.");
            case 1 -> one(dice, "You'll want more rope than you think.", "Going down? Tie it twice.");
            case 2 -> one(dice, "It stops itching after a week. Nearly.", "First thing that grows in, you keep looking at it. Then you don't.");
            case 3 -> one(dice, "I can feel the weather down there from up here.", "Don't sit on my left. It isn't always asleep.");
            case 4 -> one(dice, "...", "You smell of the top.", "I only came up for salt.");
            default -> night ? one(dice, "You're up late.", "Mind the lip in the dark. It doesn't mind you.", "Yes?", "Got a light with you? Good.", "Everybody sensible is asleep. What can I do for you?")
                    : hour < 9 ? one(dice, "Morning.", "Early. Good.", "Mind the carts.", "Sleep well? They say the pit hums at night.", "What can I do for you?")
                    : hour > 18 ? one(dice, "Evening.", "They'll be lighting the lamps soon.", "Watch your step by the lip.", "Yes?", "Late to be going down.")
                    : one(dice, "Watch your step by the lip.", "Yes?", "Mind the carts.", "New here, or just dusty?", "What can I do for you?");
        };
    }

    private static final Map<String, String> WORK = new HashMap<>();

    static {
        String[] of = {
                "smith", "Bars come off a ship, the boy fetches them, and I beat them into whatever's asked for. Picks, mostly. People break a lot of picks.",
                "smith's boy", "I do the bellows. And I fetch the iron. He does the hitting.",
                "baker", "Flour in, bread out. It's on the square before it's cold, if they don't stop to talk.",
                "miller", "I feed the stones. Two of them push, I feed, and the flour comes down the chute.",
                "mill hand", "I push. Round and round. I've walked to the mainland and back in here.",
                "thresher", "I hit sheaves until the grain gives up.",
                "grain porter", "From the mill to the granary, and from the granary to the mill. Don't ask me why it has to go twice.",
                "flour carrier", "Flour, from the mill to the ovens. I sneeze white.",
                "bread carrier", "From the oven to the stall. Yes, they're counted.",
                "reaper", "What's yellow gets cut. What's green doesn't. That's farming.",
                "sheaf carrier", "Sheaves up to the mill, before the rain that never comes.",
                "farmer", "I keep the weeds down. The slope does the rest.",
                "sower", "I sow. Somebody else reaps it. That's a saying, but it's also just my job.",
                "picker", "Greens, for the stall. You wouldn't believe what delvers will pay for something green.",
                "greens carrier", "I take the baskets down to the square.",
                "goatherd", "The goats go where they like, and I say it was my idea.",
                "hunter", "Goats on the high slopes, for the lodge. They're better at cliffs than you are.",
                "butcher", "It comes in on somebody's shoulders and goes out in a basket.",
                "tanner", "I scrape hides for the outfitter. You get used to the smell. Others don't.",
                "meat carrier", "From the lodge to the stall, quickly.",
                "hide carrier", "Hides, to the outfitter. They end up on delvers. Funny, that.",
                "fisher", "I sit. Now and then a fish makes a mistake.",
                "net fisher", "I throw it in, I haul it out. The fish do the rest.",
                "fish drier", "Wet fish on the rack, dry fish off it. The gulls help themselves.",
                "cook", "Whatever's in the larder goes in the pot. Ask what's in it and you'll wait longer.",
                "innkeeper", "I pour, they talk. Half of what they say is lies, and the other half I wish were.",
                "kitchen boy", "I run for the cook. Greens, meat, bread. All day.",
                "water carrier", "Two pails, one yoke. The well's downhill and the houses aren't.",
                "washer", "I wash what comes up from down there. Some of it moves.",
                "lumberjack", "Edge of the wood, one tree at a time. We leave the old ones.",
                "log carrier", "Logs, from the wood to the yard.",
                "log carter", "I pull the cart with the logs in it. It pushes back, downhill.",
                "sawyer", "One on top, one underneath. The one underneath gets the sawdust.",
                "yard hand", "Boards come off the saw wet. I stack them so they dry straight.",
                "timber master", "I count what comes in and what goes out. The two are never the same.",
                "board carrier", "Boards to whoever's building. Everybody's building.",
                "firewood carrier", "Offcuts, for the oven.",
                "carpenter", "Another house. There's always another house. People keep arriving.",
                "mason", "Stone at the bottom, wood on top. It stands longer than the people in it.",
                "master builder", "I've got the plans for every wall in this town. Break one and I'll know how it went.",
                "quarryman", "I take the hill apart. We sell powder too, if you've got a rock that won't listen.",
                "stone cutter", "They break it out crooked, I make it square.",
                "stone porter", "Stone. From where it is to where it isn't.",
                "porter", "Up the pass with a sack, down the pass without one.",
                "carter", "Up over the pass and down again, with a load behind me. Mind your feet.",
                "rope porter", "What comes up on the rope goes to the yard. That's me in between.",
                "rope loader", "The crates come round, I empty them, they go round again.",
                "rope hand", "The rope doesn't pull itself.",
                "lift porter", "Crates for the ledges, from the yard to the lift.",
                "lift hand", "I load the cars. Step on when it stands, not when it moves.",
                "ledge hand", "I load the cars. Step on when it stands, not when it moves.",
                "capstan hand", "Can't talk. Pushing.",
                "lift keeper", "I write down who goes down. And who comes up. The second list's shorter.",
                "finds sorter", "What they bring to the bench gets sorted, booked and sent up. What it does is somebody else's trouble.",
                "docker", "Off the ship, into the store, before she sails again.",
                "strong-room man", "Iron-bound cases, for the ships. I don't know what's in them, and I like it that way.",
                "bearer", "One case, three backs, two guards. We don't stop.",
                "storekeeper", "What's in the store stays in the store until it's on the rope.",
                "harbour clerk", "Every crate off a ship goes in my book. If it isn't in the book it didn't land.",
                "boat builder", "Planks, nails, and waiting for the glue.",
                "light keeper", "It's never dark. I light it anyway. Somebody's got to be in the habit.",
                "old captain", "I used to bring them in. Now I watch other people do it wrong.",
                "captain", "In, unload, load, out. Twenty minutes and I'm back again. It's a short sea.",
                "sailor", "I carry what I'm told to and look at the water in between.",
                "boatman", "Fish are further out this year. They're always further out this year.",
                "merchant", "It's all the hall's, down to the last nail. I only hand it over the counter.",
                "market clerk", "I write down what's sold, and carry the book back to the hall. He likes to read it.",
                "market porter", "From the yard to the market. Then back for more.",
                "unpacker", "I open the crates. Every one's a surprise, and it's always rope.",
                "stallholder", "What the island grows, I sell. No questions about the prices.",
                "weigher", "Everything that comes up is weighed here, in front of everybody. That's the point of the square.",
                "assayer", "Bring me something nobody can name, and I'll tell you what it does. For a fee. I still have most of my fingers.",
                "scribe", "He buys, I write. If you've something from below to sell, you've found the place.",
                "servant", "...",
                "packer", "Two trays to a case, straw between. Then down to the port.",
                "map keeper", "Everyone who comes back tells me how far they got. I draw it. Some of it agrees.",
                "ledger keeper", "They come up, they tell me, and I make them write it down themselves. Then somebody else doesn't fall in the same hole. The five lights on the sideboard, that's where you begin. Mind the blue one.",
                "fitter", "Helmets. I give them out, I see that they sit, I clean the ones nobody has come for yet.",
                "outfitter", "Leather, rope, lamps. If you come back you can complain about it.",
                "hoist keeper", "I wind it up, I look down, I let it down again.",
                "well keeper", "I wind up the pail and pour it out. They come with two and go with two.",
                "way warden", "I walk the path to the port and look at the towers. If the rope goes, I'm the one who says so.",
                "old delver", "I went down with six. Their names are over there.",
                "mourner", "My brother's is the fourth from the left.",
                "young delver", "I look along the ledges for what the abyss leaves there. Little things. It adds up.",
                "guard", "I stand here so that you think about it first.",
                "guest", "Eating. Then sleeping. Then down again.",
                "talker", "We were talking about the price of salt. You've saved us from it.",
                "townsperson", "I keep a house. That's more work than it looks.",
                "delver", "I go down, I come up. So far.",
                "child", "I'm guarding the square. Nobody told me to."};
        for (int i = 0; i < of.length; i += 2) {
            WORK.put(of[i], of[i + 1]);
        }
    }

    static String work(Person p, int dice) {
        return WORK.getOrDefault(p.role, "This and that. There's always something to carry.");
    }

    /** What the town calls what lies in its piles. */
    static String thing(Held h) {
        return switch (h) {
            case CRATE -> "crates";
            case SACK -> "sacks";
            case FLOUR -> "flour";
            case BOARDS -> "boards";
            case LOG -> "logs";
            case STONE -> "stone";
            case SHEAF -> "sheaves";
            case CATCH, FISH -> "fish";
            case MEAT -> "meat";
            case BASKET -> "greens";
            case CASE -> "cases";
            case KEG -> "wine";
            case GAME -> "game";
            case HIDE -> "hides";
            case LOAF -> "bread";
            case TRAY -> "finds";
            case CLOTH -> "cloth";
            case BARS -> "iron";
            case COIL -> "rope";
            default -> "goods";
        };
    }

    /** What they know of the way down, the more the further they have been. */
    static String below(Person p, int dice) {
        if ((p.role().startsWith("sailor") || p.role().startsWith("dock") || p.role().equals("boatman") || p.role().equals("fisher")) && dice % 2 == 0) {
            // Nobody says it to anybody's face, but they all know.
            return one(dice / 2, "It all goes up to him at the hall. Nearly all.", "If you've got something from down there, some of us never saw the back of the port. If you see what I mean.",
                    "There's somebody round the back who wears a coat in all weathers. I've never asked what for.");
        }
        if (p.delver() >= 3) {
            return one(dice, "Past the gardens the trees grow the wrong way. You get used to it. Then you come up, and this is wrong.", "It breathes. Out hard, every five minutes. Be holding on to something.",
                    "What's at the bottom isn't a floor.", "Water runs up in the deep places. Bring a lid.", "There's a kind of rock that hears you. Walk where it's dead.");
        }
        if (p.delver() >= 0) {
            return one(dice, "The Edge is ledges. Look under things. Nobody looks under things.", "White dust is nothing much. Green dust, you run back up with it. Blue, you think first.",
                    "When it breathes in, wait. When it breathes out, don't be on a rope.", "The lifts end at the ledges. After that it's you.");
        }
        return one(dice, "I've never been past the lip, and I sleep well.", "Things come up out of there that nobody made. He buys them.", "My cousin says there are forests. My cousin says a lot.",
                "Ask a delver. The ragged ones know most and say least.", "The older people went down there, all of them. Nobody pushed.",
                "You know what they say the artifacts are? The older people. You're wearing them. That's what they say.", "Our houses stand on theirs. Their doors were our size, up here.", "It breathes. You can feel it from the square, some days.");
    }

    /** Which trades a pile matters to is known by who takes from it; this is what they say when it is empty. */
    static String missing(Held h, int dice) {
        String w = thing(h);
        return one(dice, "There's no " + w + ". Somebody's been at the pile.", "I came for " + w + ", and there's nothing there. What am I meant to do with my hands?", "We're short of " + w + ". It'll go round the whole town, you'll see.");
    }

    static String news(List<String> news, int dice) {
        return news.isEmpty() ? one(dice, "Nothing much. That's how I like it.", "A ship comes every twenty minutes. That's about it.", "More people every week. I don't know where they'll all sleep.", "They pay more down at the port, I heard. Heard from whom? I forget.",
                "He's hungry again, they say, up at the hall.") : news.get(Math.floorMod(dice, news.size()));
    }
}
