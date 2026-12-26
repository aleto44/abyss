package com.example.abyss.item;

/**
 * What things cost and how hard they hit, all in one place. What artifacts cost comes from the balance simulator
 * ({@code docs/game/balance.md}), to be refined; the rest is a proposal. A day's work in the town is about 20 coins, a loaf is 1.
 */
public final class Numbers {

    private Numbers() {
    }

    /** What the leader pays for an artifact of a rarity. */
    private static final int[] ARTIFACT = {98, 550, 1600, 9000};
    /** Known, he pays more: he likes to be told what he is about to eat. */
    private static final double KNOWN = 1.25;
    /** What he wants for one when he sells it on, which is when another delver brought more than he can eat. */
    private static final double SOLD_ON = 5.6;
    /**
     * What he adds for a kind he has never tasted, of its plain price: to everybody of the party, whoever brings it. After that a kind always fetches the
     * same, so it never matters who sells first. Less than what the contact pays over the hall, or the hall would be the better buyer.
     */
    public static final double NEW_TO_HIM = 0.2;
    /** What the smuggler at the port gives, of what the hall does; and their contact at the ropeway, who takes a share. */
    public static final double SMUGGLER = 1.5;
    public static final double CONTACT = 1.25;
    /** And the smuggler for what any trader has: a sword, powder. */
    public static final double SMUGGLER_ORDINARY = 0.5;
    /** What is left of that for something with somebody's mark on it. */
    public static final double HOT = 0.4;
    /** What the smuggler has to have paid out before they ask where things come from, before they have a name for whoever brings them, and before they tell of the contact. */
    public static final long[] TRUST = {800, 2000, 3500};
    /** What a captain gives for anything, of what it costs: they don't ask where it is from, but pay like it. */
    public static final double CAPTAIN = 0.25;
    /** What goods cost at the harbour, of what they cost in town. */
    public static final double PORT_PRICE = 0.8;
    /** What the assayer asks for a look at something. */
    public static final int LOOK = 25;
    /** What a trader gives for something, of what it costs. */
    private static final double BUYS = 0.5;

    /** What somebody starts out with. */
    public static final int FIRST_COINS = 30;
    /** The slots of a delver's bag, across and down, and how many rows with a hole through the chest. */
    public static final int BAG_WIDE = 8;
    public static final int BAG_HIGH = 10;
    public static final int BAG_HOLLOW = 14;
    /** Things that hang outside the bag at first. */
    public static final int HOOKS = 2;

    /** Game days until an augment has grown in. */
    public static final double GROWS_DAYS = 3;

    /** What one is worth, in coins. */
    public static int worth(Kind k) {
        if (k.artifact()) {
            return ARTIFACT[k.rarity.ordinal()] / (k == Kind.HALF_DOOR ? 2 : 1); // each half of it
        }
        return switch (k) {
            case COINS -> 1;
            case FIND, WARM_SPOON, DOWNHILL_MARBLE, WET_MATCH, LOYAL_COIN, DRY_SOCK, FRIENDS_WHISTLE -> 14;
            case TRAY -> 90;
            case CURTAIN_PELT -> 65;
            case STUMP_FEATHER -> 12;
            case PALE_SKIN -> 40;
            case KNUCKLE -> 30;
            case KNUCKLE_PICK, GLASS_BLADE -> 55;
            case SHED_GLASS -> 20;
            case CHEST -> 60;
            case CASE -> 150;
            case CRATE -> 40;
            case SACK -> 24;
            case FLOUR, LOG -> 12;
            case KEG -> 36;
            case BOARDS -> 15;
            case STONE -> 6;
            case BARS -> 48;
            case CLOTH -> 54;
            case HIDE, COIL -> 18;
            case SHEAF, CHEESE -> 4;
            case GAME -> 20;
            case BASKET, CATCH -> 6;
            case MEAT -> 10;
            case LOAF -> 5;
            case PACK -> 70;
            case SWORD -> 90;
            case SPEAR -> 40;
            case POWDER -> 45;
            case LAMP -> 16;
            case TORCH -> 2;
            case CAP_LAMP -> 30;
            case FLARE -> 9;
            case GLOWCAP -> 3;
            case KNIFE -> 8;
            case DRESSING, PAIL -> 6;
            case GRAPNEL -> 26;
            case PICK, AXE, BOW -> 22;
            case PEG -> 2;
            case HAMMER, TONGS, CLEAVER, SICKLE, NET -> 14;
            case SAW -> 26;
            case STAFF, HOE, FLAIL, ROD, PADDLE, PAILS, YOKE -> 9;
            case PLATES -> 260;
            case BOILED -> 130;
            case QUILT -> 55;
            case GREATCOAT -> 110;
            case MANTLE -> 95;
            case ROBE -> 80;
            case CREST -> 60;
            case COWL -> 45;
            case CAPE -> 40;
            case WIDE_HAT -> 16;
            case HOOD -> 12;
            case BROOM, SPOON -> 3;
            case LEDGER -> 10;
            case BOOK -> 200;
            case BLOOD_RELIC -> 2500;
            case BOTTLE -> 8;
            case FISH, BOWL, MUG -> 2;
            case BREAD, APPLE, CANDLE, QUILL, LETTER, KEY, ARROW -> 1;
            default -> 5;
        };
    }

    /** What the leader adds for something he has never had. The same whether it is known or not, since it goes to everybody. */
    public static int newToHim(Item i) {
        return i.kind().artifact() ? (int) Math.round(ARTIFACT[i.kind().rarity.ordinal()] * NEW_TO_HIM) : 0;
    }

    /** What the leader gives for something from the abyss. */
    public static int leaderPays(Item i, boolean known) {
        return (int) Math.round(worth(i.kind()) * i.count() * (known && i.kind().artifact() ? KNOWN : 1));
    }

    /** And what his store wants for something: a relic costs several times what he gives for one, all else what it costs anywhere. */
    public static int leaderWants(Item i) {
        return (int) Math.max(1, Math.round(worth(i.kind()) * i.count() * (i.kind().artifact() ? SOLD_ON : 1)));
    }

    /** What a trader gives for something. */
    public static int traderPays(Item i) {
        return Math.max(i.kind() == Kind.LETTER ? 0 : 1, (int) (worth(i.kind()) * i.count() * BUYS));
    }

    /** How many a seller hands over at a time of what is of little use by itself. */
    public static int several(Kind k) {
        return k == Kind.PEG || k == Kind.TORCH ? 5 : k == Kind.CANDLE ? 3 : 1;
    }

    // ------------------------------------------------------------------ tools

    /** How long a coil of rope is, and how far from where it is tied it may run to an edge, in blocks. */
    public static final int ROPE_LONG = 40;
    /** The same of the one on a grapnel. */
    public static final int GRAPNEL_LONG = 30;
    public static final double ROPE_RUNS = 4;

    /** How far a thing lights up what is round it, in blocks; 0 for what gives no light. */
    public static float lights(Kind k) {
        return switch (k) {
            case LAMP -> 22;
            case ROCKSIGHT_LANTERN -> 16;
            case CANDLE -> 8;
            case TORCH -> 28;
            case CAP_LAMP -> 14;
            case GLOWCAP -> 7;
            default -> 0; // a flare only when it is lit
        };
    }

    /** What colour that light is, and how strong right by it: red, green and blue. */
    public static float[] shines(Kind k) {
        return switch (k) {
            case TORCH -> TORCH_LIGHT;
            case GLOWCAP -> GLOWCAP_LIGHT;
            case FLARE -> FLARE_LIGHT;
            case CANDLE, CAP_LAMP -> CANDLE_LIGHT;
            default -> LANTERN_LIGHT;
        };
    }

    private static final float[] LANTERN_LIGHT = {1.15f, 0.79f, 0.45f};
    private static final float[] CANDLE_LIGHT = {0.9f, 0.62f, 0.33f};
    private static final float[] TORCH_LIGHT = {1.5f, 0.86f, 0.36f};
    private static final float[] GLOWCAP_LIGHT = {0.16f, 0.62f, 0.5f};
    private static final float[] FLARE_LIGHT = {2.3f, 2.15f, 1.9f};
    private static final float[] NOON_LIGHT = {1.9f, 1.75f, 1.45f};

    /** A lantern with its shutter down, or a cap with a hand before it, lights one's own feet. */
    public static final float COVERED = 2.8f;
    /** How long a torch burns, in seconds: a good four hours of the day there. */
    public static final float TORCH_BURNS = 420;
    /** How far a flare lights, and for how many seconds. */
    public static final float FLARE_FAR = 46;
    public static final float FLARE_BURNS = 30;
    /** How far a bottled noon lights, for how many seconds, and how many seconds of sunshine fill it. */
    public static final float NOON_FAR = 52;
    public static final float NOON_LASTS = 10;
    public static final float NOON_FILLS = 150;
    /** How far the dark of a lantern of it goes. */
    public static final float DARK_FAR = 6;

    public static float[] noon() {
        return NOON_LIGHT;
    }

    // ------------------------------------------------------------------ against what lives below

    /** How long a thicket stands, how far it reaches, what it does to somebody who struggles in it in a second, and what is left of their pace. */
    public static final float THORN_LASTS = 32;
    public static final float THORN_WIDE = 2.1f;
    public static final float THORN_HARM = 9;
    public static final float THORN_PACE = 0.22f;
    /** How often a stone skips, how far it looks for the next to hit, and what the first and each one after takes off. */
    public static final int SKIPS = 7;
    public static final double SKIPS_FAR = 9;
    public static final float SKIP_HARM = 6;
    public static final float SKIP_MORE = 4;
    /** For how long one is fought over, from how far off, and how much harder than otherwise each hits then. */
    public static final float BONE_LASTS = 24;
    public static final double BONE_FAR = 15;
    /** What quills give back of a blow, grown in. */
    public static final float QUILLS_HARM = 30;
    /** Seconds that feathers under the boots and a skin's nothing last. */
    public static final float FEATHERS_LAST = 600;
    public static final float SKIN_LASTS = 900;
    /** How much louder the steps of somebody with quills are who runs. */
    public static final float RATTLES = 1.5f;

    // ------------------------------------------------------------------ building

    /** What a block taken apart by hand gives, of its stuff; a block of quarter cubes gives its share. A beam a block long, or a square block of planks, takes 1. */
    public static final int PER_BLOCK = 4;
    /** What is in the pouch a delver is given: wood, stone, fibre and metal. */
    public static final int[] FIRST_STUFF = {24, 0, 12, 4};

    /** How far a lamp in a base lights, in blocks. */
    public static final float BASE_LAMP = 18;
    /** Seconds of play a blood relic that was set down takes until it is rooted: a day of the abyss. */
    public static final double ROOTS = 1200;

    // ------------------------------------------------------------------ what the town puts up with

    /** How angry the town has to be, of 100, for a fine; to have somebody taken in; and to have them brought down. */
    public static final float OWES = 3;
    public static final float WANTED = 22;
    public static final float HUNTED = 60;
    /** Seconds until it is one less angry. */
    public static final float FORGETS = 26;
    /** How strong somebody has to look before nobody stands up to them, while all the guards are there. */
    public static final float YIELD = 105;
    /** What the town takes them for: something grown in all the way, one of the rarest, and a utility artifact in their hands or on a hook. */
    public static final float MIGHT_GROWN = 13;
    public static final float MIGHT_RARE = 6;
    public static final float MIGHT_UTILITY = 4;
    /** And for each guard they are known to have killed. */
    public static final float MIGHT_GUARD = 9;
    /** What a blow of the watch, a guard, and one of the hall's own takes off somebody: at {@link #HEALTH} they are knocked out. */
    public static final float[] GUARD_HARM = {9, 14, 24};

    // ------------------------------------------------------------------ getting hurt, and well again

    /**
     * How far a fall has to be, in blocks, to hurt a leg; to break one and hurt the other; to break both and hurt the body; to break that
     * too; and to kill. A block more than it reads: nobody is hurt by a fall that looks like exactly so many.
     */
    public static final float[] FALLS = {5.6f, 9.6f, 15.6f, 24.6f, 36.6f};
    /** What a blow that would take so much off somebody of the town is to a part of the player's body: this much is a step from fine to hurt. */
    public static final float STEP = 24;
    /** Steps that the middle of a blast is to somebody standing in it. */
    public static final float BLAST = 4;
    /** How many seconds a Slow Candle burns before it is all gone. */
    public static final int CANDLE_LASTS = 1200;
    /** How fast falling rock has to be to hurt, in blocks per second, and how fast it is a step. */
    public static final float RUBBLE_FROM = 6;
    public static final float RUBBLE_STEP = 17;
    /** Seconds that kill: without air; in the deep Drain; in the Boiler, at its bottom; in the Source; in the breath's steam; in brine; right beside lava; and in it. */
    public static final float AIR = 45;
    public static final float DRAIN_KILLS = 150;
    public static final float BOILER_KILLS = 40;
    public static final float SOURCE_KILLS = 12;
    public static final float STEAM_KILLS = 14;
    public static final float BRINE_KILLS = 110;
    public static final float LAVA_NEAR_KILLS = 14;
    public static final float LAVA_KILLS = 1.4f;
    /** Seconds until they have cooled down all the way, and until they have all their air back. */
    public static final float HEAT_FADES = 25;
    public static final float AIR_BACK = 6;
    // Cold: how cold a place is goes from 0 to 1, and that is how cold a body gets there. It never kills.
    /** How cold it is in the thick of the Cloud Floor's deck; in the Throat at night while the in-breath blows hardest; and what wind, in blocks a second, chills somebody soaked as much as can be. */
    public static final float DECK_COLD = 0.85f;
    public static final float THROAT_COLD = 0.8f;
    public static final float WIND_CHILLS = 6.5f;
    /** Seconds until a body is as cold as the coldest place, and until it is warm again in still air; by a fire a third of that. */
    public static final float COLD_COMES = 80;
    public static final float COLD_GOES = 60;
    /** What keeps the cold off, of all there can be: a fire they stand by, a torch in the hand, a closed room of their own, and the sun. */
    public static final float FIRE_WARMS = 1.1f;
    public static final float TORCH_WARMS = 0.2f;
    public static final float HOME_WARMS = 0.8f;
    public static final float SUN_WARMS = 0.35f;
    /** How wet the deck's fog makes somebody at most, and in how many seconds; and how long somebody soaked takes to dry in still air. */
    public static final float FOG_WETS = 0.4f;
    public static final float FOG_SOAKS = 240;
    public static final float DRIES = 260;

    /** Seconds in water until a quilted coat has drunk all it can. */
    public static final float FILLS = 18;

    /** From how cold on hands tremble, and teeth chatter; and how much slower everything goes at the coldest. */
    public static final float SHAKES = 0.3f;
    public static final float CHATTERS = 0.55f;
    public static final float COLD_SLOWS = 0.35f;
    /** How many times as long, on top of the usual, the coldest legs take to get going and to turn. */
    public static final float COLD_STIFFENS = 3;

    /**
     * How much of the cold something that is worn keeps off, 0 to 1, dry; and what of that is left when it is soaked, below 0 for what is colder
     * wet than nothing, and for iron. Whatever else warms belongs here.
     */
    public static float warms(Kind worn, float wet) {
        return switch (worn) {
            case GREATCOAT -> 0.75f - 0.55f * wet * wet; // wool: fog hardly matters to it, and soaked it still does a little
            case PLATES -> -0.12f;
            case QUILT -> 0.55f - 0.6f * wet * wet; // soaked it is only heavy and cold
            case BOILED -> 0.08f;
            default -> 0;
        };
    }

    /** Seconds until a knock is forgotten that hurt nothing. */
    public static final float KNOCK = 90;
    /** Seconds they can run or climb with a hurt body, and with a broken one; and until they have their breath back. */
    public static final float BREATH_HURT = 14;
    public static final float BREATH_BROKEN = 5;
    public static final float BREATH_BACK = 7;
    /** A roll takes as much of it as so many seconds of running. */
    public static final float ROLL_BREATH = 2;
    /** Seconds of rest that take every part from broken to hurt, or from hurt to fine. */
    public static final float REST = 60;
    /** Seconds until a part that Mending Thread is wound round is whole, whatever was wrong with it. */
    public static final float THREAD_SEWS = 50;
    /** Seconds Mending Hands take to make somebody else's part from broken hurt, or from hurt fine; and how many times as long on their own body. */
    public static final float HANDS_HEAL = 90;
    public static final float HANDS_OWN = 2;
    /** What a splint takes out of the pouch: wood, stone, fibre and metal. Two sticks, and what holds them. */
    public static final int[] SPLINT = {6, 0, 4, 0};
    /** How strong the green in a closed room is: of a lamp. */
    public static final float HOME_GLOWS = 0.27f;
    /** Seconds the same takes Heartwood, grown in all the way, in the shaft's light. */
    public static final float HEARTWOOD_HEALS = 300;

    // ------------------------------------------------------------------ two augments grown together, all the way

    // ------------------------------------------------------------------ fighting

    /** What people of the town can take. A player has no health, but {@link Injuries}. */
    public static final float HEALTH = 100;
    /** How hard somebody hits with nothing at all in their hands. */
    public static final float BARE_HANDS = 9;

    /** What one blow takes off someone's health. */
    public static float harm(Kind k) {
        return k == null ? BARE_HANDS : switch (k) {
            case DOWNSTROKE -> 46;
            case FIRST_LIGHT -> 38;
            case SWORD, GLASS_BLADE, THIN_EDGE, STANDING_CUT, BACKBONE, MANTIS_ARMS -> 34;
            case AXE, CLEAVER, SPEAR, GIVE_AND_TAKE, SMALL_MOON, FAR_FIST, RAM_BROW -> 30;
            case KNUCKLE_PICK -> 29;
            case PICK, JOINT_PICK, SICKLE, GLUTTON, CRESCENT, STING -> 26;
            case KNIFE, PATIENT_HAMMER -> 24;
            case HAMMER, NAIL, FLAIL -> 22;
            case HOUND_KNIVES -> 20;
            case STAFF, SAW, HOE, BREATH_ANCHOR, PADDLE, HEARTWOOD, GRUDGE, LAST_WORD, UMBRELLA -> 17;
            default -> BARE_HANDS + Math.min(6, k.slots() * 0.3f);
        };
    }

    /** Breath that a heavy blow takes, a shove, and stopping a heavy blow with what one holds: in seconds of running, for whoever has only so much. */
    public static final float HEAVY_BREATH = 1.2f;
    public static final float SHOVE_BREATH = 1;
    /** How slow the blows of somebody are who has no breath left, of what they were. */
    public static final float WINDED = 0.7f;

    /** How fast something leaves the hand of somebody who throws it with all they have, in blocks a second. */
    public static float thrown(Kind k) {
        return switch (k) {
            case SPEAR, CRESCENT -> 21;
            case GIVE_AND_TAKE -> 26;
            case KNIFE, GLASS_BLADE, ARROW, NAIL, HOUND_KNIVES, THIN_EDGE -> 19;
            case AXE, SICKLE, CLEAVER, HAMMER, GLUTTON, GRUDGE -> 16;
            case STONE -> 23; // a small one
            default -> Math.max(7, 17 - k.slots() * 0.5f);
        };
    }

    /** Seconds from one blow to the next: longer with something big. */
    public static float swing(Kind k) {
        return k == null ? 0.45f : 0.42f + Math.min(0.55f, k.slots() * 0.02f);
    }
}
