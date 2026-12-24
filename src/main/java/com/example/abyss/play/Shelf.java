package com.example.abyss.play;

import com.badlogic.gdx.Input;
import com.example.abyss.item.Party;
import com.example.abyss.life.Stage;
import com.example.abyss.play.ShelfView.Spine;
import com.example.abyss.render.Atmosphere;
import com.example.abyss.render.Camera;
import com.example.abyss.render.Sheets;

import java.util.List;

/**
 * What the game begins with: a shelf of books, one for every world, and an empty one for the next. One takes a book down and opens it, and then goes on
 * in it, gives it another name, puts it back or tears it up. It only says what was chosen; what comes of it is the {@link Keeper}'s business.
 * Main thread only.
 */
public final class Shelf {

    /**
     * What a book says of its world.
     *
     * @param party  how many it was made for
     * @param days   how old it is
     * @param begun  whether anybody has been in it yet
     * @param delver who is down there now, or empty; and how many before them are dead
     */
    public record Book(String id, String name, long seed, boolean hard, Party party, double days, boolean begun, String delver, int dead) {
    }

    /** Who does what is chosen here. */
    public interface Keeper {
        /** Somebody may go into this one soon; null for a new one whose seed is left to chance. */
        void near(Book b);

        /** Whether one can go into it now, or a new one with that written for a seed: until it is so, they wait. */
        boolean ready(Book b, String seed);

        void opens(Book b);

        void makes(String name, String seed, boolean hard, Party party);

        void renames(Book b, String name);

        void tears(Book b);

        /** Nobody wants any of them. */
        void leaves();
    }

    private static final int LONGEST = 28;
    /** Seconds until it is dark when one goes into a book. */
    private static final float DARKENS = 0.45f;

    private final Keeper keeper;
    private final ShelfView view = new ShelfView();
    private Spine taken;
    private String name = "";
    private String seed = "";
    private boolean hard;
    private Party party = Party.ALONE;
    private String pen;
    private String on;
    private boolean torn;
    private float x;
    private float y;
    private boolean pressed;
    /** Whether it is getting dark, for what was chosen. */
    private Runnable goes;
    /** For how long they have been waiting for what they are going into; below 0 if they aren't. */
    private float waits = -1;

    public Shelf(List<Book> books, Keeper keeper) {
        this.keeper = keeper;
        view.stand(books);
    }

    /** These are the books now. */
    public void stand(List<Book> books) {
        view.stand(books);
    }

    /** Where the pointer is, from -1 to 1 to the right and up, and whether it has just been pressed. */
    public void mouse(float x, float y, boolean press) {
        this.x = x;
        this.y = y;
        pressed |= press;
    }

    /** Puts all of it on the stage and lets time pass; {@code dt} 0 for a picture. */
    public void show(Stage stage, Sheets sheets, Camera camera, Atmosphere air, float dt) {
        if (waits >= 0) {
            waits += dt;
            if (keeper.ready(taken.book, seed)) {
                waits = -1;
                Book b = taken.book;
                goes = b != null ? () -> keeper.opens(b) : () -> keeper.makes(name, seed, hard, party);
            }
        }
        if (goes == null) {
            view.bright = dt == 0 ? 1 : Math.min(1, view.bright + dt / 0.7f);
        } else if ((view.bright = Math.max(0, view.bright - dt / DARKENS)) == 0) {
            Runnable now = goes;
            goes = null;
            now.run();
            return;
        }
        view.look(camera, taken == null ? x : x * 0.15f, dt);
        Spine pointed = null;
        if (goes == null && taken == null) {
            pointed = view.pointed(camera, x, y);
        }
        on = taken == null || goes != null || waits >= 0 ? null : view.under(camera, taken, x, y);
        if (pressed && goes == null && waits < 0) {
            press(pointed);
        }
        pressed = false;
        view.light(air);
        view.show(stage, sheets, camera, pointed, taken, taken == null ? null : page(camera), pen != null, dt);
    }

    private ShelfPainter.Page page(Camera camera) {
        double scale = Math.max(0.3, camera.viewportHeight * 0.86 / ShelfPainter.HIGH * 1.1);
        String at = "page".equals(on) ? null : on;
        return new ShelfPainter.Page(scale, taken.book, name, seed, hard, party, pen, at, torn, waits < 0 && goes == null ? -1 : (int) (Math.max(0, waits) / 0.6f) % 4);
    }

    private void press(Spine pointed) {
        if (taken == null) {
            if (pointed != null) {
                take(pointed);
            }
            return;
        }
        if (taken.up < 0.98f) {
            return;
        }
        stops();
        switch (on == null ? "" : on) {
            case "" -> back(); // past the book: it goes back to its place
            case "name", "seed" -> pen = on;
            case "carry" -> hard = false;
            case "are" -> hard = true;
            case "ALONE", "FEW", "MANY" -> party = Party.valueOf(on);
            case "go", "begin" -> go();
            case "back" -> back();
            case "tear" -> torn = true;
            case "no" -> torn = false;
            case "yes" -> {
                Spine s = taken;
                taken = null;
                torn = false;
                s.falls = 0;
                keeper.tears(s.book);
            }
            default -> {
            }
        }
    }

    private void take(Spine s) {
        taken = s;
        torn = false;
        pen = null;
        name = s.book == null ? "" : s.book.name();
        seed = "";
        hard = false;
        party = Party.ALONE;
        if (s.book == null) {
            pen = "name";
        }
        if (keeper != null) {
            keeper.near(s.book);
        }
    }

    private void back() {
        stops();
        taken = null;
        torn = false;
    }

    /** What was being written is done. */
    private void stops() {
        if ("name".equals(pen) && taken.book != null) {
            if (name.isBlank()) {
                name = taken.book.name();
            } else if (!name.strip().equals(taken.book.name())) {
                name = name.strip();
                keeper.renames(taken.book, name);
            }
        }
        pen = null;
    }

    private void go() {
        stops();
        waits = 0;
    }

    /** Something was typed. */
    public void typed(char c) {
        if (pen == null || goes != null || waits >= 0 || c < 32 || c == 127) {
            return;
        }
        if (pen.equals("name") && name.length() < LONGEST) {
            name += c;
        } else if (pen.equals("seed") && seed.length() < LONGEST) {
            seed += c;
        }
    }

    /** A key was pressed, or is still held and counts again. */
    public void key(int key) {
        if (goes != null) {
            return;
        }
        if (waits >= 0) {
            waits = key == Input.Keys.ESCAPE ? -1 : waits; // they think again
            return;
        }
        if (taken == null) {
            if (key == Input.Keys.ESCAPE) {
                keeper.leaves();
            }
            return;
        }
        switch (key) {
            case Input.Keys.ESCAPE -> {
                if (torn) {
                    torn = false;
                } else {
                    back();
                }
            }
            case Input.Keys.BACKSPACE -> {
                if ("name".equals(pen) && !name.isEmpty()) {
                    name = name.substring(0, name.length() - 1);
                } else if ("seed".equals(pen) && !seed.isEmpty()) {
                    seed = seed.substring(0, seed.length() - 1);
                }
            }
            case Input.Keys.TAB -> {
                if (taken.book == null) {
                    pen = "name".equals(pen) ? "seed" : "name";
                }
            }
            case Input.Keys.ENTER, Input.Keys.NUMPAD_ENTER -> {
                if (pen != null) {
                    stops();
                } else if (!torn && taken.up >= 0.98f) {
                    go();
                }
            }
            default -> {
            }
        }
    }

    /** For pictures: takes a book down at once, by its place on the shelf; past the last one it is the empty one. */
    public void show(int nr, String on, boolean torn, String name, String seed, boolean hard, Party party) {
        take(nr < view.spines.size() ? view.spines.get(nr) : view.empty());
        this.torn = torn;
        if (taken.book == null) {
            this.name = name;
            this.seed = seed;
            this.hard = hard;
            this.party = party;
            pen = null;
        }
    }

    public void dispose() {
        view.dispose();
    }
}
