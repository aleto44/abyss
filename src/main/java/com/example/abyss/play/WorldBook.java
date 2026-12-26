package com.example.abyss.play;

import com.badlogic.gdx.Input;
import com.example.abyss.play.Shelf.Book;
import com.example.abyss.settings.Settings;

/**
 * The book of the world somebody is in, down in that world: the one that is taken from the {@link Shelf}, held open in both hands. It is for going back to the shelf, for having
 * everything stand still, and for the {@link Settings}, whose pages are the shelf's ({@link SettingsPages}). The world goes on meanwhile, unless it is told to stand still; then
 * nothing can be done but let it go on. How it looks is {@link WorldBookView}'s. Main thread only.
 */
public final class WorldBook {

    /** Who does what is chosen here. */
    public interface Keeper {
        /** What the book says of the world, now. */
        Book tells();

        /** It is to be put back on the shelf. */
        void leaves();

        /** Something of the settings was changed. */
        void sets();
    }

    private Keeper keeper;
    SettingsPages pages;
    Settings settings;
    boolean open;
    private boolean paused;
    /** Whether the settings are open in it. */
    private boolean sets;
    Book book;
    /** What the pointer is on. */
    private String on;
    /** Whether the button that was just pressed has done its work; and whether the book was shut by a key of this frame, which means nothing else then. */
    private boolean spent;
    private boolean shut;

    public void kept(Settings settings, Keeper keeper) {
        this.settings = settings;
        this.keeper = keeper;
        pages = new SettingsPages(settings, keeper::sets);
    }

    public boolean isOpen() {
        return open;
    }

    /** Whether everything stands still. */
    public boolean paused() {
        return paused;
    }

    /** Whether the keys are the book's in this frame. Ask once a frame. */
    public boolean takes() {
        boolean was = shut;
        shut = false;
        return open || was;
    }

    /** Whether the next key is meant for something in the settings, and nobody is to walk by it. */
    public boolean asks() {
        return open && pages.asking();
    }

    public void opens() {
        if (keeper == null) {
            return;
        }
        book = keeper.tells();
        open = true;
        sets = false;
        on = null;
        pages.opens(0);
    }

    private void closes() {
        pages.quits();
        open = false;
    }

    /** What is to be on its pages. */
    ShelfPainter.Page page(double scale) {
        String at = "page".equals(on) || "name".equals(on) ? null : on;
        return new ShelfPainter.Page(scale, sets ? pages.leaf() : null, book, book.name(), "", book.hard(), book.party(), null, at, false, -1, new ShelfPainter.In(paused));
    }

    /** The pointer is on something, or on nothing (null); whether the left button was just pressed, and is still held. True if that shut the book. */
    boolean mouse(String on, OpenBook pages, boolean press, boolean held) {
        this.on = paused && !"unpause".equals(on) ? null : on;
        this.pages.draws(pages, held);
        boolean means = press && !spent;
        spent = false;
        if (means && this.on != null) {
            click(this.on, pages);
        } else if (means && !paused && on == null) {
            closes(); // past the book
        }
        return !open;
    }

    private void click(String what, OpenBook on) {
        switch (what) {
            case "back" -> closes();
            case "pause" -> paused = true;
            case "unpause" -> paused = false;
            case "leave" -> {
                closes();
                keeper.leaves();
            }
            case "story" -> {
                pages.quits();
                sets = false;
            }
            default -> {
                sets |= what.startsWith("leaf:");
                if (sets) {
                    pages.click(what, on);
                }
            }
        }
    }

    /** A button of the mouse was pressed: in the settings it can be meant as a key. */
    public void button(int button) {
        spent |= !paused && pages.button(button, on);
    }

    public void wheel(int step) {
        if (sets && !paused) {
            pages.wheel(step);
        }
    }

    /** A key was pressed. */
    public void key(int key) {
        if (paused || sets && pages.key(key)) {
            return;
        }
        if (key == Input.Keys.ESCAPE) {
            closes();
            shut = true;
        }
    }

    /** For pictures: opens it there. */
    public void shows(boolean settings, int leaf, boolean still) {
        opens();
        sets = settings;
        pages.opens(leaf);
        paused = still;
    }
}
