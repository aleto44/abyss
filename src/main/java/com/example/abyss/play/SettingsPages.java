package com.example.abyss.play;

import com.badlogic.gdx.Input;
import com.example.abyss.settings.Keys;
import com.example.abyss.settings.Keys.Action;
import com.example.abyss.settings.Settings;
import com.example.abyss.settings.Settings.Level;
import com.example.abyss.settings.Settings.Switch;

import java.util.Locale;

/**
 * What the mouse and the keys do on the pages of the {@link Settings}: the same in the book on the {@link Shelf} and in the one of the world somebody is in
 * ({@link WorldBook}). They are painted by {@link ShelfPainter}. Main thread only.
 */
final class SettingsPages {

    private final Settings settings;
    /** Is told when something is set that shows at once; of what is drawn along a line, when it is let go. */
    private final Runnable changed;
    /** Which two pages are open: as in {@link ShelfPainter.Leaf#nr}. */
    private int leaf;
    /** What is to get another key, and what is said about that at the foot of the page. */
    private Action asks;
    private String note = "";
    /** What is being drawn along its line. */
    private Level drawn;

    SettingsPages(Settings settings, Runnable changed) {
        this.settings = settings;
        this.changed = changed;
    }

    /** What is to be painted. */
    ShelfPainter.Leaf leaf() {
        return new ShelfPainter.Leaf(leaf, settings.levels(), settings.switches(), settings.keys.names(), asks, note);
    }

    void opens(int nr) {
        quits();
        leaf = nr;
    }

    /** Something waits for a key. */
    void asks(Action a) {
        asks = a;
    }

    /** Whether the next key is meant for that. */
    boolean asking() {
        return asks != null;
    }

    /** Something on the pages was clicked. */
    void click(String what, OpenBook on) {
        quits();
        String[] is = what.split(":");
        switch (is[0]) {
            case "level" -> {
                drawn = Level.valueOf(is[1]);
                draws(on, true);
            }
            case "yes", "no" -> {
                settings.set(Switch.valueOf(is[1]), is[0].equals("yes"));
                changed.run();
            }
            case "key" -> asks = Action.valueOf(is[1]);
            case "leaf" -> leaf = Integer.parseInt(is[1]);
            case "usual" -> {
                settings.keys.usual();
                settings.keep();
                note = "Every key does what it did at first.";
            }
            default -> {
            }
        }
    }

    /** Each frame: the mark that is being drawn is where the pointer is along its line, until it is let go. */
    void draws(OpenBook on, boolean held) {
        if (drawn == null) {
            return;
        }
        ShelfPainter.Box line = on.box("level:" + drawn);
        if (line != null) {
            double part = Math.clamp((on.pointsAt() - line.x() - ShelfPainter.ROUND) / (line.w() - 2 * ShelfPainter.ROUND), 0, 1);
            settings.set(drawn, (float) (drawn.least + part * (drawn.most - drawn.least)));
        }
        if (!held) {
            lets();
        }
    }

    private void lets() {
        drawn = null;
        settings.keep();
        changed.run();
    }

    /** Nothing waits for a key any more, and nothing is held. */
    void quits() {
        asks = null;
        note = "";
        if (drawn != null) {
            lets();
        }
    }

    /** What was asked for gets this key or button, unless that has its own work. */
    private void gives(int code) {
        if (Keys.fixed(code)) {
            note = (code == Input.Keys.UNKNOWN ? "That key" : Keys.name(code)) + " has work of its own. Another one?";
            return;
        }
        Action a = asks;
        Action holds = settings.keys.holds(a, code);
        if (holds != null) {
            note = Keys.name(code) + " is for \"" + holds.label.toLowerCase(Locale.ROOT) + "\". Give that another first, or press one that is free.";
            return;
        }
        Action had = settings.keys.give(a, code);
        settings.keep();
        quits();
        if (had != null) {
            note = Keys.name(code) + " was for \"" + had.label.toLowerCase(Locale.ROOT) + "\". That is " + settings.keys.name(had) + " now.";
        }
    }

    /**
     * A button of the mouse was pressed. The left one is only meant as a key when it is pressed on what waits for one; anywhere else nothing waits any longer.
     *
     * @param on what the pointer is on
     * @return whether it was meant as a key, and does nothing else
     */
    boolean button(int button, String on) {
        if (asks == null || button == Input.Buttons.LEFT && !("key:" + asks).equals(on)) {
            return false;
        }
        gives(-1 - button);
        return true;
    }

    void wheel(int step) {
        if (asks == null) {
            opens(Math.clamp(leaf + (step > 0 ? 1 : -1), 0, ShelfPainter.Leaf.KEYS));
        }
    }

    /** A key was pressed. False if it means nothing here. */
    boolean key(int key) {
        if (asks != null) {
            if (key == Input.Keys.ESCAPE) {
                quits();
            } else {
                gives(key);
            }
            return true;
        }
        if (key == Input.Keys.LEFT || key == Input.Keys.RIGHT) {
            wheel(key == Input.Keys.RIGHT ? 1 : -1);
            return true;
        }
        return false;
    }
}
