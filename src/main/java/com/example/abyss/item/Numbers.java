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
    /** What he wants for one when he sells it on. */
    private static final double SOLD_ON = 5.6;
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
            return ARTIFACT[k.rarity.ordinal()];
        }
        return switch (k) {
            case COINS -> 1;
            case FIND -> 14;
            case TRAY -> 90;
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
            case KNIFE -> 8;
            case DRESSING, PAIL -> 6;
            case PICK, AXE, BOW -> 22;
            case HAMMER, TONGS, CLEAVER, SICKLE, NET -> 14;
            case SAW -> 26;
            case STAFF, HOE, FLAIL, ROD, PADDLE, PAILS, YOKE -> 9;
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
            case BOTTLE -> 8;
            case FISH, BOWL, MUG -> 2;
            case BREAD, APPLE, CANDLE, QUILL, LETTER, ARROW -> 1;
            default -> 5;
        };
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
    /** What a blow of the watch, a guard, and one of the hall's own takes off somebody. */
    public static final float[] GUARD_HARM = {9, 14, 24};

    // ------------------------------------------------------------------ fighting

    /** Everybody's health. */
    public static final float HEALTH = 100;
    /** How much harder somebody hits for each augment that has grown in, and how hard with nothing at all in their hands. */
    public static final float STRONGER = 0.15f;
    public static final float BARE_HANDS = 9;

    /** What one blow takes off someone's health. */
    public static float harm(Kind k) {
        return k == null ? BARE_HANDS : switch (k) {
            case SWORD -> 34;
            case AXE, CLEAVER, SPEAR -> 30;
            case PICK, JOINT_PICK, SICKLE -> 26;
            case KNIFE -> 24;
            case HAMMER, NAIL, FLAIL -> 22;
            case STAFF, SAW, HOE, BREATH_ANCHOR, PADDLE -> 17;
            default -> BARE_HANDS + Math.min(6, k.slots() * 0.3f);
        };
    }

    /** Seconds from one blow to the next: longer with something big. */
    public static float swing(Kind k) {
        return k == null ? 0.45f : 0.42f + Math.min(0.55f, k.slots() * 0.02f);
    }
}
