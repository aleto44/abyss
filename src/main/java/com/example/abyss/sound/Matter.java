package com.example.abyss.sound;

import com.example.abyss.item.Kind;

/** What a thing that is carried is made of, as a hand and a floor hear it. */
public enum Matter {

    METAL(Sound.TAKE_METAL, Sound.DROP_METAL),
    WOOD(Sound.TAKE_WOOD, Sound.DROP_WOOD),
    CLOTH(Sound.TAKE_CLOTH, Sound.DROP_CLOTH),
    STONE(Sound.TAKE_STONE, Sound.DROP_STONE),
    /** Clay, and glass. */
    CLAY(Sound.TAKE_CLAY, Sound.DROP_CLAY),
    PAPER(Sound.TAKE_PAPER, Sound.DROP_PAPER),
    SOFT(Sound.TAKE_SOFT, Sound.DROP_SOFT),
    BONE(Sound.TAKE_BONE, Sound.DROP_BONE);

    /** From so many slots on something is so heavy that the ground is heard as well. */
    private static final int HEAVY = 16;

    public final Sound take;
    public final Sound drop;

    Matter(Sound take, Sound drop) {
        this.take = take;
        this.drop = drop;
    }

    /** A kind nobody has thought of here goes by what sort it is. */
    public static Matter of(Kind k) {
        return switch (k) {
            case HALF_DOOR, QUICKTHORN, HEARTWOOD, TORCH, POWDER, BOW, ARROW, SPEAR, STAFF, SAW, BROOM, HOE, FLAIL, ROD, PADDLE, PAILS, YOKE, KEG, CRATE, CHEST, CASE,
                 BOARDS, LOG, LOAF, TRAY, PACK, BASKET, CATCH, MEAT -> WOOD;
            case ENDLESS_ROPE, COIL, NET, DRESSING, GLIDER_MEMBRANE, CURTAIN_PELT, SACK, FLOUR, CLOTH, HIDE, SHEAF -> CLOTH;
            case SKIPSTONE, STONE, BLOOD_RELIC -> STONE;
            case JAR_OF_QUIET, BOTTLED_NOON, SWALLOWED_THUNDER, FLARE, BOTTLE, MUG, BOWL -> CLAY;
            case EARLY_MAP, LEDGER, BOOK, LETTER, QUILL, STUMP_FEATHER -> PAPER;
            case BONE_OF_CONTENTION, QUILLS, FIND -> BONE;
            case GLOWCAP, PALE_SKIN, CANDLE, GAME -> SOFT;
            case KNUCKLE, SHED_GLASS -> STONE;
            case GLASS_BLADE -> CLAY;
            case BARS -> METAL;
            default -> switch (k.sort) {
                case UTILITY, TOOL, MONEY -> METAL;
                case AUGMENT, FOOD -> SOFT;
                case CURIO -> BONE;
                case CLOTHES -> CLOTH;
                case GOODS -> WOOD;
            };
        };
    }

    /** Whether the ground is heard under it as well when it comes down. */
    public static boolean heavy(Kind k) {
        return k.slots() >= HEAVY && !k.artifact() && of(k) != CLOTH || k.sort == Kind.Sort.GOODS;
    }

    /** The bigger, the lower. */
    public static float pitch(Kind k) {
        return (float) Math.clamp(1.2 - 0.09 * Math.log(k.slots()), 0.8, 1.2);
    }
}
