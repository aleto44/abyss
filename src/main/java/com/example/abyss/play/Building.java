package com.example.abyss.play;

import com.example.abyss.build.Cubes;
import com.example.abyss.build.Furnish;
import com.example.abyss.build.Shapes;
import com.example.abyss.build.Work;
import com.example.abyss.build.Works;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Pouch;
import com.example.abyss.item.Stuff;

import java.util.List;

/**
 * Somebody with their pouch of material out: they stretch beams between points they look at, close gaps, cut doors, and take things
 * down again. What they would build is worked out as they look round, and shown before it is there ({@link #ghost}).
 */
public final class Building {

    /** From how far off a beam can be begun, and its other end chosen. */
    private static final double NEAR = 6;
    private static final double FAR = 13;
    /** How far out a beam goes when they look at nothing it could reach. */
    private static final double OUT = 3.5;
    /** So near to upright or level, as a share of its length, and it is meant to be. */
    private static final double STRAIGHT = 0.17;
    /** What stands is meant to stand: a place right over another is hard to look at. */
    private static final double UPRIGHT = 0.32;
    /** What a beam's middle keeps off what it stands on or lies along. */
    private static final double HALF = 0.25;

    /** What can be built, in the order the wheel goes through it. */
    public static final Work.Sort[] SORTS = {Work.Sort.BEAM, Work.Sort.PLANKS, Work.Sort.WOVEN, Work.Sort.STONES, Work.Sort.DOOR, Work.Sort.WINDOW,
            Work.Sort.LADDER, Work.Sort.LIFT, Work.Sort.CHEST, Work.Sort.SHELF, Work.Sort.LAMP, Work.Sort.BANNER};

    private final Play play;
    /** Whether the pouch is out. */
    boolean on;
    int nr;
    /** Where what they are building begins, or null; and what a door is to be cut into. */
    double[] from;
    private long corner;
    private Work in;
    /** Where a ladder or a lift begins. */
    private Furnish.Spot spot;
    /** Which colour a lamp or a banner is to have. */
    int colour;
    /** Where it would begin, or end. */
    double[] at;
    /** What would be built, or null; and why it can't be, or "". */
    Work ghost;
    String not = "";
    /** A gap that isn't closed all round, as far as it was looked at. */
    Cubes open;
    /** What they look at that was built, and what would fall if it were gone. */
    Work seen;
    List<Work> falls = List.of();
    private double[] looked = new double[6];
    private int still;

    Building(Play play) {
        this.play = play;
    }

    /** What the wheel is at, or null for a splint, which isn't built but made ({@link #splints}). */
    Work.Sort sort() {
        return splints() ? null : SORTS[nr];
    }

    /** Whether the wheel is at the splint, after all that is built. */
    boolean splints() {
        return nr == SORTS.length;
    }

    static String label(int nr) {
        int n = Math.floorMod(nr, SORTS.length + 1);
        return n == SORTS.length ? "Splint" : SORTS[n].label;
    }

    Pouch pouch() {
        return play.own.pouch;
    }

    void toggle() {
        on = !on;
        cancel();
        seen = null;
    }

    /** Lets go of what was begun. False if nothing was. */
    boolean cancel() {
        boolean had = from != null;
        from = null;
        in = null;
        spot = null;
        ghost = null;
        open = null;
        at = null;
        not = "";
        still = 0;
        return had;
    }

    void cycle(int step) {
        nr = Math.floorMod(nr + step, SORTS.length + 1);
        cancel();
    }

    void pick(int i) {
        if (i < SORTS.length) {
            nr = i;
            cancel();
        }
    }

    void tint() {
        colour = (colour + 1) % Furnish.COLOURS.length;
        looked = new double[6];
    }

    /** Whether what they are at comes in colours. */
    boolean tints() {
        return sort() == Work.Sort.LAMP || sort() == Work.Sort.BANNER;
    }

    void choose(Work.Sort s) {
        for (int i = 0; i < SORTS.length; i++) {
            if (SORTS[i] == s) {
                nr = i;
            }
        }
        cancel();
    }

    // ------------------------------------------------------------------ looking

    /** They look somewhere: works out what they would build there. */
    void look(double x, double y, double z, double dx, double dy, double dz) {
        double[] now = {x, y, z, dx, dy, dz};
        double moved = 0;
        for (int i = 0; i < 6; i++) {
            moved += Math.abs(now[i] - looked[i]);
        }
        if (moved < 1e-3 && still++ > 0 && still % 30 != 0) {
            return; // as it was
        }
        looked = now;
        Works.Look l = play.works.look(x, y, z, dx, dy, dz, FAR);
        Work was = seen;
        seen = l != null && l.far() < NEAR ? l.work() : null;
        if (seen != was) {
            falls = seen == null ? List.of() : play.works.hangs(seen);
        }
        ghost = null;
        open = null;
        not = "";
        if (splints()) {
            seen = null;
            falls = List.of();
            Stuff lacks = pouch().lacks(com.example.abyss.item.Numbers.SPLINT);
            not = lacks == null ? "" : "You need more " + lacks.label + ".";
            return;
        }
        switch (sort()) {
            case BEAM -> beam(l, x, y, z, dx, dy, dz);
            case PLANKS, WOVEN, STONES -> {
                Shapes.Gap g = Shapes.fill(play.works, sort(), x, y, z, dx, dy, dz);
                ghost = g.fill();
                open = g.open();
                not = g.not() == null ? "" : g.not();
            }
            case DOOR, WINDOW -> cut(x, y, z, dx, dy, dz);
            case LADDER, LIFT -> upright(l, x, y, z, dx, dy, dz);
            case CHEST, SHELF, LAMP, BANNER -> {
                String[] why = {"Look at where it should go."};
                ghost = l == null || l.far() > NEAR ? null : Furnish.at(play.works, sort(), Furnish.Spot.of(l, dx, dz), colour, why);
                not = ghost == null ? why[0] : "";
            }
            default -> {
            }
        }
        if (ghost != null) {
            Stuff lacks = pouch().lacks(ghost.cost);
            if (lacks != null) {
                not = "You need more " + lacks.label + ": " + ghost.cost[lacks.ordinal()] + ", and you have " + pouch().of(lacks) + ".";
            } else if (stands(ghost)) {
                not = "You stand in its way.";
            } else if (play.kept(ghost)) {
                not = "Nobody builds in the town.";
            }
        }
    }

    private boolean stands(Work w) {
        Player p = play.player;
        Cubes c = w.cubes();
        for (int i = 0; i < c.size(); i++) {
            double x = Cubes.x(c.at.get(i)) / 4.0;
            double y = Cubes.y(c.at.get(i)) / 4.0;
            double z = Cubes.z(c.at.get(i)) / 4.0;
            if (x < p.x + 0.28 && x + 0.25 > p.x - 0.28 && z < p.z + 0.28 && z + 0.25 > p.z - 0.28 && y < p.y + Player.HEIGHT - 0.05 && y + 0.25 > p.y + 0.05) {
                return true;
            }
        }
        return false;
    }

    private void beam(Works.Look l, double x, double y, double z, double dx, double dy, double dz) {
        if (from == null) {
            at = l != null && l.far() < NEAR ? point(l, x, y, z, dx, dy, dz) : null;
            not = at == null ? "A beam begins at rock, wood or another beam." : "";
            return;
        }
        double[] to = l == null ? new double[]{x + dx * OUT, y + dy * OUT, z + dz * OUT} : point(l, x, y, z, dx, dy, dz);
        to = straight(to, l != null);
        at = to;
        double ox = to[0] - from[0];
        double oy = to[1] - from[1];
        double oz = to[2] - from[2];
        double length = Math.sqrt(ox * ox + oy * oy + oz * oz);
        if (length < 0.4) {
            return;
        }
        if (length > Shapes.LONGEST) {
            // As far as it goes.
            double k = Shapes.LONGEST / length;
            to = at = new double[]{from[0] + ox * k, from[1] + oy * k, from[2] + oz * k};
        }
        ghost = Shapes.beam(play.works, from[0], from[1], from[2], to[0], to[1], to[2]);
        if (ghost.cubes().size() < 4) {
            ghost = null;
            not = "There is no room for it.";
        }
    }

    /** Where the middle of a beam would be that begins or ends at what they look at: in the middle of another, or just before the rock. */
    private double[] point(Works.Look l, double x, double y, double z, double dx, double dy, double dz) {
        double[] p = {x + dx * l.far(), y + dy * l.far(), z + dz * l.far()};
        if (l.work() != null && l.work().sort == Work.Sort.BEAM) {
            return on(l.work(), p);
        }
        return round(new double[]{p[0] + l.nx() * HALF, p[1] + l.ny() * HALF, p[2] + l.nz() * HALF});
    }

    /** The place on a beam's middle line nearest to a point; its end, if that is near. */
    private static double[] on(Work b, double[] p) {
        double length = Shapes.length(b);
        double t = Shapes.along(b, p[0], p[1], p[2]) * length;
        t = t < 0.5 ? 0 : t > length - 0.5 ? length : Math.round(t * 4) / 4.0;
        double k = t / length;
        return new double[]{b.ax + (b.bx - b.ax) * k, b.ay + (b.by - b.ay) * k, b.az + (b.bz - b.az) * k};
    }

    private static double[] round(double[] p) {
        return new double[]{Math.round(p[0] * 4) / 4.0, Math.round(p[1] * 4) / 4.0, Math.round(p[2] * 4) / 4.0};
    }

    /** A beam that is nearly upright, level or square to the world is meant to be: it goes on that way until it meets something. */
    private double[] straight(double[] to, boolean meets) {
        double[] o = {to[0] - from[0], to[1] - from[1], to[2] - from[2]};
        double length = Math.sqrt(o[0] * o[0] + o[1] * o[1] + o[2] * o[2]);
        double[] d = o.clone();
        boolean any = false;
        if (Math.hypot(d[0], d[2]) < length * UPRIGHT) {
            any = d[0] != 0 || d[2] != 0;
            d[0] = d[2] = 0;
        }
        for (int k = 0; k < 3; k++) {
            if (Math.abs(d[k]) < length * STRAIGHT + 0.13) {
                any |= d[k] != 0;
                d[k] = 0;
            }
        }
        double n = Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
        if (!any || n < 0.4) {
            return to;
        }
        for (int k = 0; k < 3; k++) {
            d[k] /= n;
        }
        double far = n;
        if (meets) {
            // From where it is clear of what it begins in, to what is there.
            double s = HALF + 0.02;
            while (s < 1 && play.works.look(from[0], from[1], from[2], d[0], d[1], d[2], s) != null && s < n) {
                s += 0.1;
            }
            Works.Look l = null;
            for (double skip = 0; skip < 1 && (l == null || l.far() + skip < 0.6); skip += 0.2) {
                l = play.works.look(from[0] + d[0] * skip, from[1] + d[1] * skip, from[2] + d[2] * skip, d[0], d[1], d[2], n + 2);
                if (l != null && l.far() + skip >= 0.6) {
                    double met = l.far() + skip;
                    if (l.work() != null && l.work().sort == Work.Sort.BEAM) {
                        double[] p = on(l.work(), new double[]{from[0] + d[0] * met, from[1] + d[1] * met, from[2] + d[2] * met});
                        far = (p[0] - from[0]) * d[0] + (p[1] - from[1]) * d[1] + (p[2] - from[2]) * d[2];
                    } else {
                        far = Math.max(0.5, met - HALF);
                    }
                }
            }
        }
        return new double[]{from[0] + d[0] * far, from[1] + d[1] * far, from[2] + d[2] * far};
    }

    /** What goes straight up or down from where it begins, as far as they look. */
    private void upright(Works.Look l, double x, double y, double z, double dx, double dy, double dz) {
        if (spot == null) {
            at = l != null && l.far() < NEAR ? point(l, x, y, z, dx, dy, dz) : null;
            not = at != null ? "" : sort() == Work.Sort.LIFT ? "A lift hangs from something: a beam that sticks out, or rock overhead." : "A ladder begins at rock, wood or a beam.";
            return;
        }
        String[] why = {""};
        double to = Furnish.height(from[0], from[2], x, y, z, dx, dy, dz);
        ghost = sort() == Work.Sort.LIFT ? Furnish.lift(play.works, spot, to, why) : Furnish.ladder(play.works, spot, to, why);
        not = why[0];
    }

    private void cut(double x, double y, double z, double dx, double dy, double dz) {
        if (in == null) {
            Works.Look l = play.works.look(x, y, z, dx, dy, dz, NEAR);
            boolean wall = l != null && l.work() != null && l.work().sort.fills();
            at = wall ? new double[]{(Cubes.x(l.cube()) + 0.5) / 4, (Cubes.y(l.cube()) + 0.5) / 4, (Cubes.z(l.cube()) + 0.5) / 4} : null;
            not = wall ? "" : "Look at a corner for it, on planks, woven branches or stones.";
            return;
        }
        long to = Shapes.cell(in, x, y, z, dx, dy, dz);
        if (to == 0) {
            return;
        }
        String[] why = {""};
        ghost = Shapes.cut(play.works, sort(), in, corner, to, why);
        not = why[0];
    }

    // ------------------------------------------------------------------ building

    /** The right button: begins something where they look, or builds what is shown. */
    void build() {
        if (splints()) {
            play.makesSplint();
            return;
        }
        if (from == null && (sort() == Work.Sort.BEAM || sort().opens() || sort().climbs())) {
            if (at == null) {
                play.say(not);
                return;
            }
            from = at;
            if (sort().climbs()) {
                Works.Look l = play.works.look(looked[0], looked[1], looked[2], looked[3], looked[4], looked[5], NEAR);
                if (l == null) {
                    cancel();
                    return;
                }
                spot = Furnish.Spot.of(l, looked[3], looked[5]);
            }
            if (sort().opens()) {
                Works.Look l = play.works.look(looked[0], looked[1], looked[2], looked[3], looked[4], looked[5], NEAR);
                in = l == null ? null : l.work();
                if (in == null) {
                    cancel();
                    return;
                }
                corner = Shapes.cell(in, looked[0], looked[1], looked[2], looked[3], looked[4], looked[5]);
            }
            still = 0;
            return;
        }
        if (ghost == null || !not.isEmpty()) {
            if (!not.isEmpty()) {
                play.say(not);
            }
            return;
        }
        Work w = ghost;
        Work into = in;
        pouch().spend(w.cost);
        double[] end = at;
        cancel();
        if (w.sort.opens()) {
            Shapes.open(play.works, into, w);
        } else {
            play.works.add(w);
            if (w.sort == Work.Sort.BEAM && !play.works.held(w)) {
                play.say("It isn't held by anything.");
            }
        }
        play.built(w);
        if (w.sort == Work.Sort.BEAM && end != null) {
            at = end;
        }
    }

    /** The left button: takes down what they look at. All that went into it comes back. */
    void takeDown() {
        if (cancel()) {
            return;
        }
        if (seen == null || play.works.byId(seen.id()) != seen) {
            return;
        }
        if (seen.sort == Work.Sort.GROWTH) {
            play.say("Cut it back with a blade: put the pouch away first.");
            return;
        }
        if (seen.shown != null || seen.bag != null && !seen.bag.items().isEmpty()) {
            play.say("There is something in it.");
            return;
        }
        for (Work w : play.works.remove(seen)) {
            pouch().back(w.cost);
        }
        seen = null;
    }
}
