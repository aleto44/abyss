package com.example.abyss.item;

import static com.example.abyss.item.Kind.Part.*;
import static com.example.abyss.item.Kind.Sort.*;
import static com.example.abyss.item.Rarity.*;

/**
 * Every kind of thing that can be carried, by anyone: the artifacts kept in {@code docs/game/artifacts.md}, and what the
 * people of the island make, use, eat and sell. Nothing weighs anything: a thing takes up so many slots of a {@link Bag}, wide and
 * high. What it costs and how hard it hits is in {@link Numbers}, what it looks like in {@code life/Things}. Saved by name, so a kind may be added or moved but not renamed.
 */
public enum Kind {

    // ------------------------------------------------------------------ artifacts: utility, carried and used

    ENDLESS_ROPE(UTILITY, 2, 2, RARE, "Endless Rope", "Throw it over an edge and it hangs down to the next floor, however far that is. Climb it, and pull it to have it back."),
    ROCKSIGHT_LANTERN(UTILITY, 1, 2, RARE, "Rock-sight Lantern", "In its light rock turns to glass, ten blocks deep: caves, water, lava, finds, and whoever is alive."),
    DEPTH_METER(UTILITY, 1, 1, COMMON, "Depth Meter", "Reads how deep you are, and how long until the abyss breathes out hard."),
    BREATH_ANCHOR(UTILITY, 1, 4, COMMON, "Breath Anchor", "Hold it and nothing moves you, in the air either. If you were falling too fast, stopping is a landing."),
    JOINT_PICK(UTILITY, 1, 4, RARE, "Joint Pick", "Finds the joint in a rock, a shell or a plate and opens it: one blow, and there is a way through."),
    NAIL(UTILITY, 1, 1, UNIQUE, "The Nail", "What you nail stays exactly there: a boulder, even in the air, a foot, a wing, a sleeve. Pull the nail to free it."),
    HALF_DOOR(UTILITY, 3, 6, LEGENDARY, "Half a Door", "Stand one half somewhere and carry the other down. Walk into one, and you walk out of the other."),
    JAR_OF_QUIET(UTILITY, 1, 2, RARE, "Jar of Quiet", "Open it, and nothing near it makes a sound, you included."),
    EARLY_MAP(UTILITY, 2, 1, RARE, "The Early Map", "Unroll it, and the place as it will be stands over the real one: roots, rubble, the water line."),
    UPWARD_BUCKET(UTILITY, 2, 2, RARE, "Upward Bucket", "Pour it, and the water falls up, and takes whatever stands in it along. Swim in the column."),
    BOTTLED_NOON(UTILITY, 1, 2, RARE, "Bottled Noon", "It fills with daylight while the sun shines on it. Uncork it, and it is noon round you. Eyes used to the dark see nothing else."),
    DARK_LANTERN(UTILITY, 1, 2, RARE, "Dark Lantern", "Lit, it gives off dark. Nothing outside sees into it. You see out, and inside as at dusk."),

    QUICKTHORN(UTILITY, 1, 1, COMMON, "Quickthorn", "Thrown, it grows into a thicket where it lands, for half a minute. Nothing gets through it quickly, you included."),
    SKIPSTONE(UTILITY, 1, 1, COMMON, "Skipping Stone", "Thrown, it skips off whatever it meets, seven times, and hits harder each time. You can hear it all the way."),
    BONE_OF_CONTENTION(UTILITY, 2, 1, RARE, "Bone of Contention", "Whatever has teeth and sees it lie there wants it more than anything, and nobody else to have it."),
    MENDING_THREAD(UTILITY, 1, 2, RARE, "Mending Thread", "Wind it round one hurt or broken part. It sews itself in, and within a minute the part is whole. Then the spool is empty."),

    UMBRELLA(UTILITY, 1, 4, RARE, "Open Umbrella", "Open it in a fall, and you float down and land unhurt. The wind takes it, up or sideways. Nothing falling gets past it."),
    PATIENT_HAMMER(UTILITY, 2, 4, UNIQUE, "Patient Hammer", "Its blows do nothing. Hold it until the ring is full, and all of them land at once."),
    FAR_FIST(UTILITY, 2, 2, UNIQUE, "Far Fist", "Punch the air, and the blow lands where you are looking, up to twenty blocks off."),
    THICK_AIR(UTILITY, 2, 2, UNIQUE, "Thick Air", "Hold up the ring, and whatever comes at you fast comes as if through honey. What walks up slowly doesn't."),
    OTHERS_COAT(UTILITY, 3, 3, UNIQUE, "Somebody Else's Coat", "Whatever looks at you sees one of its own. It fools eyes, and nothing else.", BODY),
    SLOW_CANDLE(UTILITY, 1, 2, UNIQUE, "Slow Candle", "Everything in its light but you takes four times as long. It burns down only while it is lit."),
    BOTTLE_OF_BREATH(UTILITY, 1, 2, RARE, "Bottle of Breath", "Uncork it in the wind and it fills. Uncork it again, and all of that wind comes out at once."),
    ECHO_SHELL(UTILITY, 2, 1, COMMON, "Echo Shell", "Turn it to choose a sound you have heard. Set it down or throw it, and it makes that sound there until you pick it up."),
    FOLDING_STAIR(UTILITY, 2, 2, RARE, "Folding Stair", "Throw it down and it unfolds into twenty steps. Pull the last one, and it folds up."),
    HOMESICK_COMPASS(UTILITY, 1, 1, COMMON, "Homesick Compass", "Set it down somewhere, and from then on it points there."),

    // ------------------------------------------------------------------ artifacts: weapons

    THIN_EDGE(UTILITY, 1, 4, UNIQUE, "The Thin Edge", "It goes through anything: shell, plates, stone, another sword. It weighs nothing, so it staggers nobody. Mind where you lay it down."),
    HOUND_KNIVES(UTILITY, 1, 2, 6, RARE, "Hound Knives", "Throw one and it hovers by you. They go for whatever you fight, or point at with an empty hand. Hold to call them back; hold longer, and they come into it."),
    SMALL_MOON(UTILITY, 2, 4, LEGENDARY, "Small Moon", "Hold, and it circles you, faster and faster. Let go, and it flies where you look."),
    FIRST_LIGHT(UTILITY, 1, 2, LEGENDARY, "First Light", "A handle, and a ray of the morning. It goes through shields, plates and swords, and harms no wall. Light can't stop a blow, though."),
    STANDING_CUT(UTILITY, 1, 4, UNIQUE, "The Standing Cut", "Its cuts stay in the air for five seconds, and cut whoever walks into them. You as well."),
    GLUTTON(UTILITY, 2, 2, UNIQUE, "The Glutton", "It eats what it kills, and grows. In the bag it sleeps, curled up small."),
    BACKBONE(UTILITY, 1, 4, RARE, "The Backbone", "A sword, or a whip six blocks long that goes round shields and corners: it is whichever you tell it to be. As a whip it is alive, and winds itself round your arm and leg."),
    GIVE_AND_TAKE(UTILITY, 1, 6, RARE, "Give and Take", "Throw it, then hold: whichever is lighter, you or what it stuck in, is pulled to the other."),
    CRESCENT(UTILITY, 2, 3, RARE, "Crescent", "Throw it with a flick. It flies in a curve to where you look, cuts there and back, and finds your hand."),
    GRUDGE(UTILITY, 3, 3, RARE, "The Grudge", "It remembers every blow it stops, for a minute. Shove, and it gives them all back at once."),
    DOWNSTROKE(UTILITY, 3, 6, UNIQUE, "The Downstroke", "Light to lift, and terribly heavy when it falls. Swung sideways it does next to nothing."),
    LAST_WORD(UTILITY, 3, 5, LEGENDARY, "The Last Word", "Hold until the ring is full, and let go. What was in front of you is gone for good."),

    // ------------------------------------------------------------------ artifacts: augments

    EMBER_HEART(AUGMENT, 2, 2, UNIQUE, "Ember Heart", "A heart that bears heat, more as it grows. Grown in, you can stand by the lava."),
    FLOATER_SACS(AUGMENT, 2, 2, RARE, "Floater Sacs", "You fall slower. Grown in, you can hang in an updraft."),
    GLIDER_MEMBRANE(AUGMENT, 3, 2, RARE, "Glider Membrane", "Hold jump in the air to glide. Look down to gain speed, up to spend it."),
    LIMPET_GRIP(AUGMENT, 2, 2, COMMON, "Limpet Grip", "Hold jump against a wall to cling to it, polished stone included, and to climb."),
    HEARTWOOD(AUGMENT, 2, 2, RARE, "Heartwood", "Grip wood and roots, and hang under them. You heal slowly by yourself, and your fist hits like a staff."),
    BRINE_GILLS(AUGMENT, 2, 2, RARE, "Brine Gills", "You breathe under water. Grown in, you can dive into the brine."),
    SWARM(AUGMENT, 2, 3, UNIQUE, "Swarm", "Look at a thin wall and hold the key: you stream through it, pack and all."),
    /** Blue: the breath whistles through it. */
    HOLLOW_CHEST(AUGMENT, 2, 3, UNIQUE, "Hollow Chest", "Your bag has a good many more slots. The breath whistles through the hole, and what listens hears it.", true, true),
    PASSENGER(AUGMENT, 2, 3, RARE, "Passenger", "The head on your shoulder turns to look at artifacts nearby."),
    /** Blue: they rattle. */
    QUILLS(AUGMENT, 2, 2, RARE, "Quills", "Whatever hits you is sorry. They rattle when you run.", true, true),
    SMALL_WEATHER(AUGMENT, 2, 2, COMMON, "Small Weather", "Mist gathers round you to hide in, and its rain washes your scent away."),

    MENDING_HANDS(AUGMENT, 2, 2, UNIQUE, "Mending Hands", "Hold the key and stay still, and what is hurt slowly heals under your hand. Grown in, it mends broken bones."),

    SPARE_HANDS(AUGMENT, 2, 2, UNIQUE, "Spare Hands", "Two more hands, for anything but weapons. What they hold works. An empty one grabs the edge you slip off."),
    /** Blue: whatever listens hears the call. */
    BELL_THROAT(AUGMENT, 2, 2, RARE, "Bell Throat", "Call, and the echo draws the walls round you for a few seconds. Whatever hunts by ear has heard it.", true, true),
    BOULDER(AUGMENT, 1, 1, UNIQUE, "Boulder", "Hold the key and you are stone: nothing hurts you, nothing moves you, and you weigh what a boulder weighs."),
    SPRING_SHINS(AUGMENT, 2, 2, RARE, "Spring Shins", "Hold jump and let go: higher the more they have grown, and they land as well as they leap."),
    SPINNERET(AUGMENT, 1, 2, UNIQUE, "Spinneret", "Hold the key at a wall or a ceiling, and a line runs to it from your wrist and holds you."),
    /** Blue: heavy half of the time. */
    TIDAL_BLOOD(AUGMENT, 2, 2, RARE, "Tidal Blood", "When the abyss breathes out you are light, and when it breathes in you are heavy.", true, true),
    RAM_BROW(AUGMENT, 2, 2, RARE, "Ram Brow", "Run and hold the key: head first, and whatever is there goes down. Grown in, a block of rock does as well."),
    STORM_VEIN(AUGMENT, 1, 3, UNIQUE, "Storm Vein", "Moving fast through the air charges you. The next thing you touch gets all of it, a ladder or a friend included."),
    FEELERS(AUGMENT, 1, 2, COMMON, "Feelers", "They bend toward whatever lives nearest, through rock and in the dark."),
    MOULT(AUGMENT, 2, 3, RARE, "Moult", "Tap the key and step out of your skin. What hunts you goes for that. A new one takes minutes."),
    MANTIS_ARMS(AUGMENT, 2, 2, RARE, "Mantis Arms", "Strike with an empty hand, and a blade of bone folds out of your forearm. Nobody can knock it out of your hand."),
    STING(AUGMENT, 2, 2, UNIQUE, "Sting", "A tail that strikes by itself at whatever attacks you from behind."),

    /** What the first ranks brought up before the {@link #trinket trinkets}: it lies in older worlds, and the town's own chests. */
    FIND(CURIO, 1, 1, 5, COMMON, "Small find", "A light with bone grown round it. It does nothing anyone has found, and the hall pays for it."),

    /** Trinkets: what the first ranks bring up. Each is good for one small thing, and the hall pays for them ({@link #trinket}). */
    WARM_SPOON(CURIO, 1, 1, 5, COMMON, "Warm Spoon", "It never cools down. Hold it, and your hands don't go stiff in the cold."),
    DOWNHILL_MARBLE(CURIO, 1, 1, 5, COMMON, "Downhill Marble", "Set it down, and it rolls the way that leads deepest, over any edge."),
    WET_MATCH(CURIO, 1, 1, 5, COMMON, "Wet Match", "It burns only when it is wet, and never burns down."),
    LOYAL_COIN(CURIO, 1, 1, 5, COMMON, "Loyal Coin", "It clinks where you throw it, and a moment later it is back in your pocket."),
    DRY_SOCK(CURIO, 1, 1, 5, COMMON, "Dry Sock", "Never wet. Rub yourself down with it, and neither are you."),
    FRIENDS_WHISTLE(CURIO, 1, 1, 5, COMMON, "Friends' Whistle", "Only who has shared a fire with you hears it, however far off, and they know from where."),

    // ------------------------------------------------------------------ tools: ordinary things, the same for everyone

    COINS(MONEY, 1, 1, "Coins", "The town's money."),
    LAMP(TOOL, 1, 2, "Lantern", "Oil and a flame. It gives light in your hand, on a hook, or set down; none in the bag. Its shutter covers it."),
    TORCH(TOOL, 1, 4, 5, "Torch", "Rag and pitch on a stick: bright, and soon burnt down. Hold it, stick it in the ground, or throw it ahead of you. Water puts it out."),
    CAP_LAMP(CLOTHES, 2, 1, "Candle cap", "A leather cap with a candle in front. It lights what you look at and leaves your hands free.", HEAD),
    FLARE(TOOL, 1, 1, 3, "Quarry flare", "Powder and salt in a clay pot. It burns white for half a minute, and hisses for everyone to hear."),
    GLOWCAP(TOOL, 1, 1, 5, "Glowcap", "It goes on glowing after it is picked. Cold and faint, also under water, and it sticks where you throw it."),
    KNIFE(TOOL, 1, 2, "Knife", "For rope, and worse."),
    SWORD(TOOL, 1, 4, "Guard's sword", "Kept sharp by the town."),
    POWDER(TOOL, 2, 2, "Blasting keg", "Quarry powder with a short fuse. Set it down and get away."),
    DRESSING(TOOL, 1, 1, 5, "Splint and bandage", "Makes something broken only hurt, until you can rest."),
    /** It keeps who gave it blood, wherever it goes ({@link Item#blood}). */
    BLOOD_RELIC(TOOL, 3, 3, "Blood relic", "Set it down and it takes root. Rooted, it can make whoever gave it blood again when they die. Not everybody. In a bag it sleeps."),
    PICK(TOOL, 2, 5, "Pick", "A miner's."),
    HAMMER(TOOL, 1, 2, "Hammer", "Iron on a stick. Drives pegs into rock."),
    PEG(TOOL, 1, 1, 10, "Iron peg", "Drive it into rock with a hammer, and tie a rope to it. It comes out again."),
    TONGS(TOOL, 1, 3, "Tongs", "A smith's."),
    AXE(TOOL, 1, 4, "Axe", "A lumberjack's."),
    SICKLE(TOOL, 2, 2, "Sickle", "For grain."),
    CLEAVER(TOOL, 1, 2, "Cleaver", "A butcher's."),
    BOW(TOOL, 2, 4, "Bow", "A hunter's. An arrow takes a torch, a rope's end or a Quickthorn along, if you tie it on."),
    ARROW(TOOL, 1, 3, 20, "Arrow", "Somebody meant it for you."),
    SPEAR(TOOL, 1, 9, "Guard's spear", "Keeps you at the other end of it."),
    STAFF(TOOL, 1, 8, "Staff", "Long, hard, and good for keeping someone off."),
    SAW(TOOL, 1, 6, "Saw", "Takes two."),
    BROOM(TOOL, 1, 7, "Broom", "For the floor."),
    HOE(TOOL, 1, 6, "Hoe", "For the furrows."),
    FLAIL(TOOL, 2, 6, "Flail", "Beats grain out of the ear."),
    ROD(TOOL, 2, 8, "Fishing rod", "Line, float, patience."),
    PADDLE(TOOL, 1, 7, "Paddle", "For a boat."),
    NET(TOOL, 3, 3, "Net", "Knotted by hand."),
    PAIL(TOOL, 2, 2, "Pail", "Full to the brim."),
    PAILS(TOOL, 6, 5, "Pails and yoke", "Two empty pails."),
    YOKE(TOOL, 6, 5, "Water on a yoke", "Two pails, full."),
    COIL(TOOL, 3, 3, "Coil of rope", "Forty blocks of good hemp. Tie it to a peg or to wood, and climb it. It is untied where it is tied, at the top."),
    GRAPNEL(TOOL, 2, 3, "Grapnel", "Four claws on thirty blocks of rope. Swing it, throw it up, and pull before you trust it."),
    LEDGER(TOOL, 2, 2, "Ledger", "What came in, what went out."),
    QUILL(TOOL, 1, 1, 10, "Quill", "A goose's."),
    BOOK(TOOL, 2, 3, "Great book", "Page after page of the way down."),
    LETTER(TOOL, 1, 1, 10, "Letter", "Folded, in someone's own hand."),
    KEY(TOOL, 1, 1, "Servant's key", "Iron, and worn smooth. It is for the door behind the leader's seat."),

    // ------------------------------------------------------------------ what is left of what lives below

    CURTAIN_PELT(TOOL, 3, 2, "Curtain-cat pelt", "Hangs like a vine, and is as green. The town pays for it, to hang it on a wall."),
    STUMP_FEATHER(TOOL, 1, 2, 4, "Stump feather", "Edged like a comb. Tied under your boots, they take the sound out of your steps, until they wear down."),
    PALE_SKIN(TOOL, 2, 2, "Pale skin", "It smells of nothing at all. Rubbed over with it, for a while neither do you."),
    KNUCKLE(TOOL, 2, 2, "Knocker's knuckle", "Harder than what it lived in. Lashed to a pick, it goes through granite."),
    KNUCKLE_PICK(TOOL, 2, 5, "Knuckled pick", "A pick with somebody else's knuckle on it."),
    SHED_GLASS(TOOL, 2, 2, "Shed glass", "A crab has grown out of it. There is no sharper edge down here; wind something round one end."),
    GLASS_BLADE(TOOL, 1, 4, "Glass blade", "Black, light, and so sharp that it is through before it is felt."),

    // ------------------------------------------------------------------ worn over the rest

    HOOD(CLOTHES, 2, 1, "Hood", "Waxed cloth, pulled up over the helmet.", HEAD),
    WIDE_HAT(CLOTHES, 2, 2, "Wide hat", "Keeps the drip off. Its brim is as wide as your shoulders.", HEAD),
    COWL(CLOTHES, 2, 2, "Tall cowl", "Stiffened, laced with gold, and a head taller than you are.", HEAD),
    CREST(CLOTHES, 2, 2, "Crest", "A ridge of red bristle for the top of a helmet. You are seen coming.", HEAD),
    GREATCOAT(CLOTHES, 3, 3, "Greatcoat", "Down to the ankles, and built out at the shoulders over whatever is under there. Warm, as long as it is dry.", BODY),
    ROBE(CLOTHES, 3, 3, "Robe", "Down to the ground. Nobody can tell what stands in it.", BODY),
    MANTLE(CLOTHES, 3, 2, "Hide mantle", "Strips of hide, layer on layer, over shoulders and arms.", BODY),
    CAPE(CLOTHES, 2, 3, "Half cape", "Red, over one shoulder. The other side is for showing.", BODY),
    /** Armor is worn there too. */
    PLATES(CLOTHES, 4, 4, "Iron plates", "Rings like a kettle when you run.", BODY),
    QUILT(CLOTHES, 4, 3, "Quilted coat", "Thick as a mattress. Mind the water.", BODY),
    BOILED(CLOTHES, 3, 3, "Boiled hide", "Hard as a board, and light.", BODY),

    // ------------------------------------------------------------------ what the town eats, and what it is eaten with

    MUG(FOOD, 1, 1, "Mug of beer", "Somebody's."),
    SPOON(TOOL, 1, 2, "Ladle", "It has soup on it."),
    BREAD(FOOD, 1, 1, 5, "Loaf", "This morning's."),
    APPLE(FOOD, 1, 1, 10, "Apple", "From the slope under the wall."),
    CHEESE(FOOD, 1, 1, 5, "Cheese", "Goat's."),
    BOTTLE(FOOD, 1, 2, 3, "Bottle of wine", "It came by ship."),
    BOWL(FOOD, 1, 1, "Bowl of stew", "Still warm."),
    CANDLE(TOOL, 1, 1, 10, "Candle", "Half burnt."),
    FISH(FOOD, 1, 2, 3, "Fish on a string", "Three of them."),

    // ------------------------------------------------------------------ loads: what the town lives on

    CRATE(GOODS, 5, 5, "Crate", "Nailed shut. Something off a ship."),
    CHEST(GOODS, 5, 5, "Chest of finds", "Straw, and what came up out of the pit."),
    CASE(GOODS, 5, 5, "Iron-bound case", "Too good to send by the rope."),
    SACK(GOODS, 3, 6, "Sack of salt", "Off a ship."),
    FLOUR(GOODS, 3, 6, "Sack of flour", "From the mill."),
    KEG(GOODS, 5, 4, "Keg", "Beer or wine."),
    BOARDS(GOODS, 3, 9, "Boards", "Cut at the sawmill."),
    LOG(GOODS, 3, 10, "Log", "From the woods."),
    STONE(GOODS, 4, 3, "Building stone", "From the quarry."),
    BARS(GOODS, 2, 6, "Iron bars", "Off a ship."),
    CLOTH(GOODS, 4, 3, "Bales of cloth", "Off a ship."),
    HIDE(GOODS, 4, 2, "Hide", "Scraped and rolled."),
    SHEAF(GOODS, 4, 7, "Sheaf", "Cut this morning."),
    GAME(GOODS, 5, 6, "Goat", "A wild one, shot on the slopes."),
    BASKET(FOOD, 4, 3, "Basket of greens", "Greens and roots."),
    LOAF(FOOD, 4, 2, "Board of loaves", "Out of the oven."),
    CATCH(FOOD, 4, 3, "Basket of fish", "This morning's."),
    MEAT(FOOD, 4, 3, "Basket of meat", "From the butcher."),
    TRAY(CURIO, 3, 3, "The leader's tray", "Finds on red cloth."),
    PACK(GOODS, 6, 9, "Porter's frame", "A crate, a sack and a bedroll, roped.");

    /**
     * What a thing is for. Artifacts are for {@code UTILITY}, carried and used, or an {@code AUGMENT}, which grows into the body. A {@code TOOL} is not one:
     * it is ordinary, with no rarity, no glow and nothing to find out about it.
     */
    public enum Sort {UTILITY, AUGMENT, CURIO, TOOL, CLOTHES, FOOD, GOODS, MONEY}

    /** Where clothes are worn: over the helmet, which every delver has on for good, or over the body and what has grown out of it. */
    public enum Part {
        HEAD("Over the helmet"), BODY("Over the body");

        public final String label;

        Part(String label) {
            this.label = label;
        }
    }

    public final Sort sort;
    /** How many slots of a bag it takes up when it isn't turned, and how many of its kind make a stack in the same ones. */
    public final int wide;
    public final int high;
    public final int stack;
    /** Where it is worn; null for what isn't. */
    public final Part part;
    /** Null for what isn't an artifact. */
    public final Rarity rarity;
    public final String label;
    public final String does;
    /** Pros and cons: marked blue. */
    public final boolean blue;
    /** Whether it does yet what it says. */
    public final boolean works;

    Kind(Sort sort, int wide, int high, int stack, Rarity rarity, String label, String does, boolean works, boolean blue, Part part) {
        this.sort = sort;
        this.wide = wide;
        this.high = high;
        this.stack = stack;
        this.rarity = rarity;
        this.label = label;
        this.does = does;
        this.works = works;
        this.blue = blue;
        this.part = part;
    }

    Kind(Sort sort, int wide, int high, Rarity rarity, String label, String does, boolean works, boolean blue) {
        this(sort, wide, high, 1, rarity, label, does, works, blue, null);
    }

    Kind(Sort sort, int wide, int high, Rarity rarity, String label, String does, boolean works) {
        this(sort, wide, high, 1, rarity, label, does, works, false, null);
    }

    Kind(Sort sort, int wide, int high, Rarity rarity, String label, String does) {
        this(sort, wide, high, 1, rarity, label, does, true, false, null);
    }

    Kind(Sort sort, int wide, int high, String label, String does) {
        this(sort, wide, high, 1, null, label, does, true, false, null);
    }

    Kind(Sort sort, int wide, int high, int stack, Rarity rarity, String label, String does) {
        this(sort, wide, high, stack, rarity, label, does, true, false, null);
    }

    Kind(Sort sort, int wide, int high, int stack, String label, String does) {
        this(sort, wide, high, stack, null, label, does, true, false, null);
    }

    Kind(Sort sort, int wide, int high, Rarity rarity, String label, String does, Part part) {
        this(sort, wide, high, 1, rarity, label, does, true, false, part);
    }

    Kind(Sort sort, int wide, int high, String label, String does, Part part) {
        this(sort, wide, high, 1, null, label, does, true, false, part);
    }

    /** How many slots that is. */
    public int slots() {
        return wide * high;
    }

    /** Whether it came out of the abyss and does something: what is a "?" until it is known. */
    public boolean artifact() {
        return sort == UTILITY || sort == AUGMENT;
    }

    private static final Kind[] TRINKETS = {WARM_SPOON, DOWNHILL_MARBLE, WET_MATCH, LOYAL_COIN, DRY_SOCK, FRIENDS_WHISTLE};

    /** One of the small finds that are good for one small thing each, by any number. */
    public static Kind trinket(long nr) {
        return TRINKETS[(int) Math.floorMod(nr, (long) TRINKETS.length)];
    }

    /** Whether it is one of those, or the light in its bone that was all there was before. */
    public boolean small() {
        return sort == CURIO && this != TRAY;
    }

    /**
     * Whether a thing of this kind has something of its own to remember, in the two notes an {@link Item} has: how much an axe has eaten, what is in a bottle, how far a
     * candle has burnt down, which sound a shell makes, where a compass points, whether a blade is out of its sheath.
     */
    public boolean keeps() {
        return switch (this) {
            case GLUTTON, BOTTLE_OF_BREATH, SLOW_CANDLE, ECHO_SHELL, HOMESICK_COMPASS, LAST_WORD, THIN_EDGE -> true;
            default -> false;
        };
    }

    /** Whether it is worn against blows. */
    public boolean armor() {
        return this == PLATES || this == QUILT || this == BOILED;
    }

    /** Whether any number lies together as one. */
    public boolean heaps() {
        return this == COINS;
    }

    /** What to call it, by someone who knows it or not. */
    public String name(boolean known) {
        return artifact() && !known ? "?" : label;
    }

    /** The kind with a name, or null if there is none any more: for saves. */
    public static Kind named(String name) {
        for (Kind k : values()) {
            if (k.name().equals(name)) {
                return k;
            }
        }
        return null;
    }
}
