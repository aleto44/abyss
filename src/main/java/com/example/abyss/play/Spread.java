package com.example.abyss.play;

import com.example.abyss.item.Bag;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

import java.util.ArrayList;
import java.util.List;

/**
 * Things laid out round the player, to go through with the mouse. What is in a bag, a crate or somebody's pockets is there as the grid of
 * slots it is, with places beside it for what isn't in it; what a shop has stands in rows. Everything is measured in slots from the
 * player it hangs round ({@link Hang}), to the right and down ({@code docs/game/inventory_and_ui.md}).
 */
public final class Spread {

    /** Whose things these are. */
    public enum Of {
        OWN, HOLDER, SHOP, PERSON, FALLEN,
        /** Something they built to keep things in. */
        CHEST,
        /** What somebody left behind, below. */
        LEFT;

        /** Whether what is in it is the player's own affair, and not the town's. */
        boolean free() {
            return this == FALLEN || this == CHEST || this == LEFT;
        }
    }

    /** What there is a place for beside a grid; and a hurt part of themselves, which takes only what heals it. */
    public enum Beside {HEAD, BODY, HOOK, PURSE, HANDS, SPARE, LITTLE, PART}

    /** How many slots there is room for on the screen at the least, across and down. */
    private static final double ACROSS = 40;
    private static final double DOWN = 30;
    /** How far from the player's middle the first of it begins, to either side: they stand between. */
    static final double BESIDE = 3.2;
    /** What a shop has takes up so much of it at most. */
    static final double ROWS_ACROSS = 16;
    private static final double ROWS_DOWN = 12;
    /** So far beside a grid or a place still counts as on it. */
    private static final double EDGE = 0.9;

    /** A grid, its upper left corner so many slots to the right of the middle and down from it; all of it to one side. */
    public record Panel(Bag bag, boolean own, String title, double u, double v) {

        public int rows() {
            return bag.rows();
        }
    }

    /** A place for one thing, as many slots big; {@code nr} tells hooks apart. */
    public record Spot(Beside what, int nr, boolean own, double u, double v, double wide, double high) {
    }

    /**
     * One of the things, and what it takes up.
     *
     * @param panel the grid it is in, or null
     * @param place where in there, or null
     * @param spot  or the place beside it that it is at, or null
     * @param price what one of it costs, or what one gets for it, in coins; -1 where nothing is sold
     */
    public record Slot(Item item, Panel panel, Bag.Place place, Spot spot, double u, double v, double wide, double high, int price) {

        /** Whether it is the player's own, and not for a trader to look at. */
        public boolean own() {
            return panel != null && panel.own || spot != null && spot.own;
        }
    }

    /**
     * Where what is on the pointer would lie.
     *
     * @param fits  whether it can
     * @param under the stack it would go onto, or what would make way for it; or null
     * @param joins whether it is a stack
     */
    public record Cell(Panel panel, int x, int y, boolean turned, boolean fits, Slot under, boolean joins) {
    }

    public final Of of;
    String title;
    /** What it was opened on; null for their own. */
    public final Object whose;
    public final List<Slot> slots = new ArrayList<>();
    public final List<Panel> panels = new ArrayList<>();
    public final List<Spot> spots = new ArrayList<>();
    /** Where they stood. */
    final double x;
    final double y;
    final double z;
    /** Where the pointer is. */
    double u;
    double v;
    /** Where they are themselves, right and down of the middle of it: it hangs away from them where they stand low on the screen ({@link Hang#keep}). */
    double bodyU;
    double bodyV;

    Spread(Of of, String title, Object whose, double x, double y, double z) {
        this.of = of;
        this.title = title;
        this.whose = whose;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /** How many slots high a screen of a size is, where the player stands: as small as is still easy to hit, and smaller if they had no room. */
    public static double down(double width, double height) {
        return Math.max(DOWN, ACROSS * height / width);
    }

    // ------------------------------------------------------------------ laying things out

    void clear() {
        slots.clear();
        panels.clear();
        spots.clear();
    }

    /** Lays out a grid with everything in it. */
    void grid(Bag bag, boolean own, String title, double u, double v) {
        Panel p = new Panel(bag, own, title, u, v);
        panels.add(p);
        for (Bag.Place i : bag.places()) {
            slots.add(new Slot(i.item(), p, i, null, u + i.x(), v + i.y(), i.wide(), i.high(), -1));
        }
    }

    /** Makes a place, with what is there, or null. */
    void spot(Spot s, Item item) {
        spots.add(s);
        if (item != null) {
            slots.add(new Slot(item, null, null, s, s.u, s.v, s.wide, s.high, -1));
        }
    }

    /** Stands things in rows to their right, each with a price: the more there are, the smaller. */
    void rows(List<Item> items, List<Integer> prices) {
        int across = Math.max(6, (int) Math.ceil(Math.sqrt(items.size() * ROWS_ACROSS / ROWS_DOWN)));
        int rows = (items.size() + across - 1) / across;
        double box = Math.min(ROWS_ACROSS / across, ROWS_DOWN / Math.max(1, rows));
        for (int i = 0; i < items.size(); i++) {
            int row = i / across;
            int in = Math.min(across, items.size() - row * across);
            slots.add(new Slot(items.get(i), null, null, null, BESIDE + (i % across + (across - in) / 2.0) * box + 0.1, (row - rows / 2.0) * box + 0.1, box - 0.2, box - 0.2, prices.get(i)));
        }
    }

    /** How far all of it goes with what is written over it, but for the parts of themselves: left, up, right and down of the middle. */
    double[] bounds() {
        double[] b = {1e9, 1e9, -1e9, -1e9};
        for (Panel p : panels) {
            take(b, p.u, p.v - 1.7, p.bag.wide, p.rows() + 1.7);
        }
        for (Spot s : spots) {
            if (s.what != Beside.PART) {
                take(b, s.u, s.v - 0.8, s.wide, s.high + 0.8);
            }
        }
        for (Slot s : slots) {
            take(b, s.u, s.v - 1, s.wide, s.high + 1);
        }
        return b[0] > b[2] ? new double[]{BESIDE, -1, BESIDE + ROWS_ACROSS, 1} : b;
    }

    private static void take(double[] b, double u, double v, double wide, double high) {
        b[0] = Math.min(b[0], u);
        b[1] = Math.min(b[1], v);
        b[2] = Math.max(b[2], u + wide);
        b[3] = Math.max(b[3], v + high);
    }

    /** Where a place is by now: a part of themselves is where they are. */
    double u(Spot s) {
        return s.what == Beside.PART ? s.u + bodyU : s.u;
    }

    double v(Spot s) {
        return s.what == Beside.PART ? s.v + bodyV : s.v;
    }

    // ------------------------------------------------------------------ pointing

    private static boolean in(double at, double from, double size) {
        return at >= from && at < from + size;
    }

    /** The thing they point at, or null. */
    Slot under() {
        for (Slot s : slots) {
            if (in(u, s.u, s.wide) && in(v, s.v, s.high)) {
                return s;
            }
        }
        return null;
    }

    /** The place beside the grids they point at, or null. */
    Spot spot() {
        for (Spot s : spots) {
            if (in(u, u(s), s.wide) && in(v, v(s), s.high) && (s.what != Beside.PART || panels.stream().noneMatch(p -> in(u, p.u, p.bag.wide) && in(v, p.v, p.rows())))) {
                return s;
            }
        }
        return null;
    }

    /** Where what is on the pointer would lie in the grid they point at, its middle under the pointer; null for no grid. */
    Cell cell(Item held, boolean turned) {
        for (Panel p : panels) {
            if (!in(u, p.u, p.bag.wide) || !in(v, p.v, p.rows())) {
                continue;
            }
            if (of == Of.PERSON && !p.own) {
                return at(p, held, turned, false); // they have enough to carry
            }
            if (p.own && held.kind().heaps()) {
                return new Cell(p, (int) (u - p.u), Math.min(p.bag.high - 1, (int) (v - p.v)), false, true, null, false); // into the purse, wherever it is let go of
            }
            Slot under = under();
            if (under != null && under.item.joins(held) && under.item.spare() > 0) {
                return new Cell(p, under.place.x(), under.place.y(), under.place.turned(), true, under, true);
            }
            Cell c = at(p, held, turned, true);
            if (c.fits) {
                return c;
            }
            // It may take the place of one thing, wherever on it they point.
            for (Slot s : slots) {
                if (s.panel == p && p.bag.free(held, c.x, c.y, turned, s.item)) {
                    return new Cell(p, c.x, c.y, turned, true, s, false);
                }
            }
            return c;
        }
        return null;
    }

    private Cell at(Panel p, Item held, boolean turned, boolean may) {
        Kind k = held.kind();
        int wide = turned ? k.high : k.wide;
        int high = turned ? k.wide : k.high;
        int cx = Math.clamp(Math.round(u - p.u - wide / 2.0), 0, Math.max(0, p.bag.wide - wide));
        int cy = Math.clamp(Math.round(v - p.v - high / 2.0), 0, Math.max(0, p.bag.high - high));
        return new Cell(p, cx, cy, turned, may && p.bag.free(held, cx, cy, turned), null, false);
    }

    /** Whether they point past all of it, at the world: what is let go of there is dropped. */
    boolean outside() {
        for (Panel p : panels) {
            if (in(u, p.u - EDGE, p.bag.wide + 2 * EDGE) && in(v, p.v - EDGE, p.rows() + 2 * EDGE)) {
                return false;
            }
        }
        for (Spot s : spots) {
            if (in(u, s.u - EDGE, s.wide + 2 * EDGE) && in(v, s.v - EDGE, s.high + 2 * EDGE)) {
                return false;
            }
        }
        return true;
    }
}
