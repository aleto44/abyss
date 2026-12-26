package com.example.abyss.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Which key or button of the mouse does what in a world. Every {@link Action} has one, and no two have the same: who gives one's key to another gets the other's
 * for it. What is written on the screen about them is written with the usual ones, and goes through {@link #hint} or {@link #keys} before it is shown.
 * <p>
 * Rolling is a key of its own or, as usual, the jumping one pressed twice ({@link #TWICE}), whichever that is.
 * <p>
 * A code of 0 or more is a key ({@link Input.Keys}); below, a button of the mouse: -1 the left one, -2 the right one, and so on.
 */
public final class Keys {

    /** The code of what is done by pressing the key one jumps with twice: only rolling can have it. */
    public static final int TWICE = Integer.MIN_VALUE;

    /** What can be done, on the two pages of the settings book. */
    public enum Action {
        AHEAD("Walk ahead", Input.Keys.W), BACK("Walk back", Input.Keys.S), LEFT("Left", Input.Keys.A), RIGHT("Right", Input.Keys.D), JUMP("Jump, climb, swim up", Input.Keys.SPACE),
        DOWN("Crouch, climb down, dive", Input.Keys.CONTROL_LEFT), RUN("Run", Input.Keys.SHIFT_LEFT), ROLL("Roll", TWICE), BEHIND("See yourself from behind", Input.Keys.F5), LOOK("Look closely", Input.Keys.X),
        SLEEP("Sleep", Input.Keys.Z),
        STRIKE("Strike", -1), USE("Use, or hold up", -2), TAKE("Take, talk, open", Input.Keys.E), SHOVE("Shove", Input.Keys.F), DROP("Drop, or throw", Input.Keys.G),
        COVER("Cover a light, sheathe", Input.Keys.T), GROWN("What has grown into you", Input.Keys.R), BAG("Your bag", Input.Keys.TAB), BUILD("Build", Input.Keys.Q), BOOK("Your book", Input.Keys.J),
        NEXT("With the wheel: the next thing", Input.Keys.ALT_LEFT);

        public final String label;
        public final int usual;

        Action(String label, int usual) {
            this.label = label;
            this.usual = usual;
        }

        /** Whether it is for getting about; the others are for the hands. */
        public boolean moves() {
            return ordinal() < STRIKE.ordinal();
        }
    }

    private static final Action[] ALL = Action.values();
    /** What the keys are in this run of the game. */
    private static volatile Keys current = new Keys();

    public static Keys current() {
        return current;
    }

    /** From now on it is these. */
    public static void use(Keys keys) {
        current = keys;
    }

    private final int[] codes = new int[ALL.length];

    public Keys() {
        usual();
    }

    /** All as they were to begin with. */
    public void usual() {
        for (Action a : ALL) {
            codes[a.ordinal()] = a.usual;
        }
    }

    public boolean isUsual() {
        for (Action a : ALL) {
            if (codes[a.ordinal()] != a.usual) {
                return false;
            }
        }
        return true;
    }

    public int code(Action a) {
        return codes[a.ordinal()];
    }

    /** All of them, in the order of the actions. */
    public List<Integer> all() {
        List<Integer> out = new ArrayList<>();
        for (int c : codes) {
            out.add(c);
        }
        return out;
    }

    /** Who has it, or null. */
    public Action of(int code) {
        for (Action a : ALL) {
            if (codes[a.ordinal()] == code) {
                return a;
            }
        }
        return null;
    }

    /** Whether it always means the same and can't mean something else: what opens the console, answers in a talk, lets go of the mouse or fills the screen. */
    public static boolean fixed(int code) {
        return code == Input.Keys.UNKNOWN || code == Input.Keys.ESCAPE || code == Input.Keys.ENTER || code == Input.Keys.NUMPAD_ENTER || code == Input.Keys.SLASH || code == Input.Keys.F11
                || code >= Input.Keys.NUM_1 && code <= Input.Keys.NUM_9;
    }

    /** Whose key that is, if it can't be given to an action: rolling, while it has none of its own, has nothing to give for it. Else null. */
    public Action holds(Action a, int code) {
        Action had = of(code);
        return a == Action.ROLL && rollsTwice() && had != Action.JUMP && had != Action.ROLL ? had : null;
    }

    /** Whether one rolls by pressing twice what one jumps with. */
    public boolean rollsTwice() {
        return code(Action.ROLL) == TWICE;
    }

    /** Gives an action a key; whoever had that gets the one it had. Says who that was, or null. */
    public Action give(Action a, int code) {
        if (fixed(code)) {
            throw new IllegalArgumentException(name(code) + " can't be given away");
        }
        if (holds(a, code) != null) {
            throw new IllegalArgumentException(name(code) + " is for " + holds(a, code));
        }
        Action had = of(code);
        if (had == a) {
            return null;
        }
        if (a == Action.ROLL && had == Action.JUMP) {
            codes[a.ordinal()] = TWICE;
            return null;
        }
        if (had != null) {
            codes[had.ordinal()] = codes[a.ordinal()];
        }
        codes[a.ordinal()] = code;
        return had;
    }

    // ------------------------------------------------------------------ what is pressed

    public boolean down(Action a) {
        int c = code(a);
        return c != TWICE && (c >= 0 ? Gdx.input.isKeyPressed(c) : Gdx.input.isButtonPressed(-1 - c));
    }

    /** Never for rolling while that is pressing something twice: whoever asks has to count. */
    public boolean pressed(Action a) {
        int c = code(a);
        return c != TWICE && (c >= 0 ? Gdx.input.isKeyJustPressed(c) : Gdx.input.isButtonJustPressed(-1 - c));
    }

    /** For keys that are nobody's, such as those for looking into the engine: whether one was just pressed, and the player hasn't put anything on it. */
    public boolean spare(int key) {
        return Gdx.input.isKeyJustPressed(key) && of(key) == null;
    }

    // ------------------------------------------------------------------ what they are called

    public String name(Action a) {
        return code(a) == TWICE ? name(Action.JUMP) + " twice" : name(code(a));
    }

    /** What all of them are on, in the order of the actions. */
    public List<String> names() {
        List<String> out = new ArrayList<>();
        for (Action a : ALL) {
            out.add(name(a));
        }
        return out;
    }

    public static String name(int code) {
        return switch (code) {
            case -1 -> "left click";
            case -2 -> "right click";
            case -3 -> "middle click";
            case Input.Keys.CONTROL_LEFT -> "Ctrl";
            case Input.Keys.SHIFT_LEFT -> "Shift";
            case Input.Keys.ALT_LEFT -> "Alt";
            case Input.Keys.CONTROL_RIGHT -> "right Ctrl";
            case Input.Keys.SHIFT_RIGHT -> "right Shift";
            case Input.Keys.ALT_RIGHT -> "right Alt";
            default -> code < 0 ? "mouse button " + -code : String.valueOf(Input.Keys.toString(code));
        };
    }

    private static final Map<String, Action> WORDS = Map.ofEntries(Map.entry("left click", Action.STRIKE), Map.entry("right click", Action.USE), Map.entry("E", Action.TAKE), Map.entry("F", Action.SHOVE),
            Map.entry("G", Action.DROP), Map.entry("T", Action.COVER), Map.entry("R", Action.GROWN), Map.entry("X", Action.LOOK), Map.entry("Q", Action.BUILD), Map.entry("J", Action.BOOK),
            Map.entry("Tab", Action.BAG), Map.entry("Alt", Action.NEXT), Map.entry("Space", Action.JUMP), Map.entry("Ctrl", Action.DOWN), Map.entry("F5", Action.BEHIND));
    private static final Pattern KEYS = Pattern.compile("\\b(?:F5|[EFGTRXQJ]|Tab|Alt|Space|Ctrl)\\b(?!')");
    private static final Pattern WITH_CLICKS = Pattern.compile("\\b(?:left click|right click|" + KEYS.pattern().substring(2) + ")");

    /** A hint that was written with the usual keys, with those that do it now. */
    public String hint(String says) {
        return put(WITH_CLICKS, says);
    }

    /** The same for where the mouse is a pointer, as in the bag: its buttons are its buttons there. */
    public String keys(String says) {
        return put(KEYS, says);
    }

    private String put(Pattern p, String says) {
        if (isUsual()) {
            return says;
        }
        Matcher m = p.matcher(says);
        return m.replaceAll(r -> Matcher.quoteReplacement(word(r.group())));
    }

    private String word(String was) {
        Action a = WORDS.get(was);
        return code(a) == a.usual ? was : name(a);
    }

    // ------------------------------------------------------------------ keeping them

    /** Those that aren't the usual ones, by the action's name. */
    Map<Action, Integer> changed() {
        Map<Action, Integer> out = new EnumMap<>(Action.class);
        for (Action a : ALL) {
            if (code(a) != a.usual) {
                out.put(a, code(a));
            }
        }
        return out;
    }

    /** Takes over what was kept; if it makes no sense, as after a change by hand, all stay the usual ones. Says whether it did. */
    boolean take(Map<Action, Integer> kept) {
        kept.forEach((a, c) -> codes[a.ordinal()] = c);
        boolean good = all().stream().distinct().count() == codes.length && all().stream().noneMatch(Keys::fixed) && (of(TWICE) == null || of(TWICE) == Action.ROLL);
        if (!good) {
            usual();
        }
        return good;
    }
}
