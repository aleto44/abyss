package com.example.abyss.item;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What is pressed for everything that came out of the abyss, in one place: what the line at the foot of the screen says, and the table in {@code docs/game/controls.md}
 * ({@link #main} writes it). The same button means the same everywhere: the left one strikes, held it draws something out until the ring is full, the right one uses a
 * thing or sets it down, E takes it back, T covers what shines or is bare, F shoves, R is for what has grown in, and Space for what carries them.
 * <p>
 * A new kind doesn't compile before it is here.
 */
public final class Uses {

    /** What is pressed. */
    public enum Button {
        LEFT("left click"), HOLD("hold left click"), RIGHT("right click"), GUARD("hold right click"), SHOVE("F"), COVER("T"), GROWN("R"), JUMP("Space"), THROW("hold G"), TAKE("E"),
        /** Nothing has to be pressed: it works in the hand, or by itself. */
        NOTHING("");

        public final String says;

        Button(String says) {
            this.says = says;
        }
    }

    /**
     * One thing that can be done.
     *
     * @param where at what, or while what; empty for anywhere
     */
    public record Use(Button button, String where, String does) {

        @Override
        public String toString() {
            return button == Button.NOTHING ? does : button.says + (where.isEmpty() ? "" : " " + where) + ": " + does;
        }
    }

    private Uses() {
    }

    private static Use left(String does) {
        return new Use(Button.LEFT, "", does);
    }

    private static Use hold(String does) {
        return new Use(Button.HOLD, "", does);
    }

    /** Held for as long as they like, and it happens when they let go. */
    private static Use lets(String does) {
        return new Use(Button.HOLD, "and let go", does);
    }

    private static Use right(String does) {
        return new Use(Button.RIGHT, "", does);
    }

    private static Use right(String where, String does) {
        return new Use(Button.RIGHT, where, does);
    }

    private static Use guard(String does) {
        return new Use(Button.GUARD, "", does);
    }

    private static Use cover(String does) {
        return new Use(Button.COVER, "", does);
    }

    private static Use key(String where, String does) {
        return new Use(Button.GROWN, where, does);
    }

    private static Use jump(String where, String does) {
        return new Use(Button.JUMP, where, does);
    }

    private static Use self(String does) {
        return new Use(Button.NOTHING, "", does);
    }

    /** How a kind is used, by whoever knows it. Empty for what is only an ordinary thing: how those are used is in {@code docs/game/tools.md}. */
    public static List<Use> of(Kind k) {
        return switch (k) {
            case ENDLESS_ROPE -> List.of(right("by an edge", "throw it over"), jump("at it", "climb"));
            case ROCKSIGHT_LANTERN -> List.of(self("in your hand it works"), right("set it down"), cover("cover it"));
            case DEPTH_METER -> List.of(self("in your hand it works"));
            case BREATH_ANCHOR -> List.of(self("in your hand it holds you fast, in the air too"));
            case JOINT_PICK -> List.of(right("open the rock"), left("strike, and shells and plates come open"));
            case NAIL -> List.of(right("at a rock", "take it along, and again: nail it there"), left("nail a foot, a wing, a sleeve"), new Use(Button.TAKE, "at the nail", "pull it out"));
            case HALF_DOOR -> List.of(right("stand it there"));
            case JAR_OF_QUIET -> List.of(right("open or close"));
            case EARLY_MAP -> List.of(right("unroll it, or roll it up"));
            case UPWARD_BUCKET -> List.of(right("set it down, and the water falls up"), new Use(Button.TAKE, "at the water", "have it back"));
            case BOTTLED_NOON -> List.of(right("uncork it, or put the cork back"));
            case DARK_LANTERN -> List.of(right("light it, or put it out"));
            case QUICKTHORN -> List.of(right("throw it"), right("with a bow in your hand", "tie it to the arrow"));
            case SKIPSTONE, BONE_OF_CONTENTION -> List.of(right("throw it"));
            case MENDING_THREAD -> List.of(right("wind it round what is hurt worst, or lay it on a part in your bag"));
            case UMBRELLA -> List.of(right("open it, or shut it"));
            case PATIENT_HAMMER -> List.of(left("strike, and nothing happens yet"), hold("all of it lands at once"));
            case FAR_FIST -> List.of(left("strike whatever you look at"), hold("harder"));
            case THICK_AIR -> List.of(guard("hold it up"), hold("the same"));
            case OTHERS_COAT -> List.of(right("put it on"));
            case SLOW_CANDLE -> List.of(left("light it, or put it out"), right("set it down"), cover("light it, or put it out"));
            case BOTTLE_OF_BREATH -> List.of(self("it fills in the wind"), right("uncork it, and the wind comes out"), left("the same"));
            case ECHO_SHELL -> List.of(left("another sound"), right("set it down"), new Use(Button.THROW, "", "throw it"));
            case FOLDING_STAIR -> List.of(right("throw it down"));
            case HOMESICK_COMPASS -> List.of(right("set it down, and it points there from then on"));
            case THIN_EDGE -> List.of(left("strike"), cover("into its sheath, or out of it"));
            case HOUND_KNIVES -> List.of(right("let one go"), new Use(Button.LEFT, "with an empty hand", "send them"), new Use(Button.HOLD, "with an empty hand", "call them back, then into it"));
            case SMALL_MOON -> List.of(left("once round you"), hold("faster and faster; let go, and it flies"));
            case FIRST_LIGHT -> List.of(left("strike"), right("light it, or put it out"), cover("the same"));
            case STANDING_CUT -> List.of(left("strike, and the cut stays there"));
            case GLUTTON -> List.of(left("strike"));
            case BACKBONE -> List.of(left("strike"), hold("harder, or a wide lash"), cover("whip, or blade"), guard("block, as a blade"));
            case GIVE_AND_TAKE -> List.of(left("strike"), lets("throw it"), new Use(Button.HOLD, "with it stuck", "pull"), right("with it stuck", "have it back"));
            case CRESCENT -> List.of(left("strike"), lets("throw it, round by the side you flick to"));
            case GRUDGE -> List.of(guard("stop blows"), new Use(Button.SHOVE, "", "give them all back"));
            case DOWNSTROKE -> List.of(left("strike, downwards"), hold("leap with it, and come down on them"));
            case LAST_WORD -> List.of(new Use(Button.HOLD, "until the ring is full, and let go", "all that is ahead is gone"));

            case EMBER_HEART, HOLLOW_CHEST, PASSENGER, QUILLS, TIDAL_BLOOD, FEELERS, STING -> List.of(self("by itself"));
            case STORM_VEIN -> List.of(self("moving fast through the air fills it, touching something empties it"));
            case BRINE_GILLS -> List.of(self("under water"));
            case FLOATER_SACS -> List.of(self("in a fall"));
            case GLIDER_MEMBRANE -> List.of(jump("in the air", "hold it, and glide: look down for speed, up to spend it"));
            case LIMPET_GRIP -> List.of(jump("at a wall", "hold it, and cling"));
            case HEARTWOOD -> List.of(jump("at wood", "hold it, and grip"), new Use(Button.LEFT, "with an empty hand", "a fist like a staff"));
            case SPRING_SHINS -> List.of(jump("standing", "hold it and let go"));
            case SPARE_HANDS -> List.of(self("lay something in them, in the bag"));
            case SWARM -> List.of(key("at a thin wall", "stream through it"));
            case RAM_BROW -> List.of(key("running", "head first"), key("the one chosen, standing", "hold it: you scrape at the ground, and then head first"));
            case SPINNERET -> List.of(key("in the air, or the one chosen", "hold it: a line to what you look at"), jump("on the line", "up, and Ctrl: down"));
            case SMALL_WEATHER -> List.of(key("the one chosen", "mist, or none"), key("the one chosen, held", "it rains on you"));
            case MENDING_HANDS -> List.of(key("the one chosen", "hold it, and keep still"));
            case BELL_THROAT -> List.of(key("the one chosen", "hold it and let go: call"));
            case BOULDER -> List.of(key("the one chosen", "hold it: a stone"));
            case MOULT -> List.of(key("the one chosen", "out of your skin"));
            case MANTIS_ARMS -> List.of(new Use(Button.LEFT, "with an empty hand", "strike"));

            case FIND -> List.of(self("the hall pays for it"));
            case WARM_SPOON -> List.of(self("in your hand it warms"));
            case DOWNHILL_MARBLE -> List.of(right("let it roll"));
            case WET_MATCH -> List.of(self("it burns while it is wet"));
            case LOYAL_COIN -> List.of(right("throw it"));
            case DRY_SOCK -> List.of(right("rub yourself dry"));
            case FRIENDS_WHISTLE -> List.of(right("blow it"));

            case GRAPNEL -> List.of(new Use(Button.GUARD, "and let go", "swing it, and throw it"), new Use(Button.GUARD, "with it out there", "haul on the rope"), new Use(Button.LEFT, "with it out there", "have it back"));
            case COINS, LAMP, TORCH, CAP_LAMP, FLARE, GLOWCAP, KNIFE, SWORD, POWDER, DRESSING, BLOOD_RELIC, PICK, HAMMER, PEG, TONGS, AXE, SICKLE, CLEAVER, BOW, ARROW, SPEAR, STAFF, SAW,
                 BROOM, HOE, FLAIL, ROD, PADDLE, NET, PAIL, PAILS, YOKE, COIL, LEDGER, QUILL, BOOK, LETTER, KEY, CURTAIN_PELT, STUMP_FEATHER, PALE_SKIN, HOOD, WIDE_HAT, COWL, CREST, GREATCOAT, ROBE,
                 MANTLE, CAPE, PLATES, QUILT, BOILED, MUG, SPOON, BREAD, APPLE, CHEESE, BOTTLE, BOWL, CANDLE, FISH, CRATE, CHEST, CASE, SACK, FLOUR, KEG, BOARDS, LOG, STONE, BARS, CLOTH, HIDE,
                 SHEAF, GAME, BASKET, LOAF, CATCH, MEAT, TRAY, PACK, KNUCKLE, KNUCKLE_PICK, SHED_GLASS, GLASS_BLADE -> List.of();
        };
    }

    /** All of that in a line, for the foot of the screen; with the plain blow anything can be struck with, if its left button does nothing else. */
    public static String hint(Kind k) {
        return hint(k, false);
    }

    /** What one does to a thing that isn't in the hand just now but out there: a harpoon that is stuck, knives that hover. */
    private static boolean out(Kind k, Use u) {
        return switch (k) {
            case GIVE_AND_TAKE -> u.where.equals("with it stuck");
            case GRAPNEL -> u.where.equals("with it out there");
            case HOUND_KNIVES -> u.where.equals("with an empty hand");
            default -> false;
        };
    }

    /** The line at the foot of the screen for a thing in the hand, or for one that is {@code out} of it at work, with the hand empty. */
    public static String hint(Kind k, boolean isOut) {
        if (isOut) {
            StringBuilder says = new StringBuilder();
            for (Use u : of(k)) {
                if (out(k, u)) {
                    says.append(says.isEmpty() ? "" : "   ").append(u.button.says).append(": ").append(u.does);
                }
            }
            return says.toString();
        }
        StringBuilder out = new StringBuilder();
        boolean strikes = false;
        for (Use u : of(k)) {
            if (u.button == Button.TAKE || out(k, u)) {
                continue; // that is said when they look at it, or once it is out there
            }
            out.append(out.isEmpty() ? "" : "   ").append(u);
            strikes |= (u.button == Button.LEFT || u.button == Button.HOLD) && !u.where.startsWith("with an empty");
        }
        return strikes || k.part != null ? out.toString() : out + "   left click: strike";
    }

    /** What is said of one button twice, for whoever has the same thing at the same time: there must be nothing here. */
    static List<String> clashes() {
        List<String> out = new ArrayList<>();
        for (Kind k : Kind.values()) {
            Set<String> had = new HashSet<>();
            for (Use u : of(k)) {
                if (u.button != Button.NOTHING && !had.add(u.button + " " + u.where)) {
                    out.add(k + ": " + u.button.says + (u.where.isEmpty() ? "" : " " + u.where) + " twice");
                }
                boolean grown = k.sort == Kind.Sort.AUGMENT;
                if (u.button == Button.GROWN && !grown || grown && (u.button == Button.RIGHT || u.button == Button.GUARD || u.button == Button.COVER || u.button == Button.SHOVE)) {
                    out.add(k + ": " + u.button.says + " is " + (grown ? "for what is in the hand" : "for what has grown in"));
                }
                if (grown && u.button != Button.NOTHING && u.where.isEmpty()) {
                    out.add(k + ": " + u.button.says + " without saying when, and others have it too");
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ the table in the docs

    private static final String FROM = "<!-- written by item/Uses -->";

    /** The table, as it is in the docs. */
    static String table() {
        StringBuilder out = new StringBuilder(FROM).append("\n\n");
        for (int part = 0; part < 3; part++) {
            out.append(part == 0 ? "### In the hand\n\n" : part == 1 ? "\n### Grown in\n\n" : "\n### Small finds\n\n");
            out.append("| | How it is used |\n|---|---|\n");
            for (Kind k : Kind.values()) {
                List<Use> all = of(k);
                if (all.isEmpty() || part != (k.sort == Kind.Sort.AUGMENT ? 1 : k.small() ? 2 : 0)) {
                    continue;
                }
                out.append("| ").append(k.label).append(" |");
                String sep = " ";
                for (Use u : all) {
                    String s = u.toString();
                    out.append(sep).append(s.substring(0, 1).toUpperCase(Locale.ROOT)).append(s.substring(1).replace("|", "\\|")).append('.');
                    sep = " ";
                }
                out.append(" |\n");
            }
        }
        return out.toString();
    }

    /** The docs' file as it has to be: what is above the mark stays. */
    static String page(String was) {
        String text = was.replace("\r\n", "\n");
        int at = text.indexOf(FROM);
        return (at < 0 ? text + "\n" : text.substring(0, at)) + table();
    }

    static final Path DOCS = Path.of("docs/game/controls.md");

    /** Writes the table into the docs. */
    public static void main(String[] args) throws IOException {
        Files.writeString(DOCS, page(Files.exists(DOCS) ? Files.readString(DOCS) : "# Controls\n"));
        System.out.println("Wrote " + DOCS);
    }
}
