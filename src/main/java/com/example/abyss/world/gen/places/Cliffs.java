package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Pose;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Story.Ending;
import com.example.abyss.world.gen.places.Story.Maker;
import com.example.abyss.world.gen.places.Stuff.Way;

import static com.example.abyss.world.voxel.VoxelType.AIR;
import static com.example.abyss.world.voxel.VoxelType.PLASTER;

/**
 * What only stands where a cave does half of the work: rooms of laid stone along the back of one, the rock their back wall and their roof; a front of timber
 * across the mouth of another; a floor wedged between the sides of a cleft. All of it broken, for nobody has mended it.
 */
final class Cliffs {

    private Cliffs() {
    }

    /** How far it is open from a spot of a frame, that way. */
    static double reach(Pen p, double x, double y, double z, double dx, double dz, double most) {
        for (double t = 0; t < most; t += 0.25) {
            double[] m = p.world(x + t * dx, y, z + t * dz);
            if (!p.on.open(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2]))) {
                return t;
            }
        }
        return most;
    }

    /** How much room is over a spot of a frame. */
    private static double over(Pen p, double x, double y, double z, double most) {
        double[] m = p.world(x, y, z);
        return p.on.over(m[0], m[1], m[2], most);
    }

    // ------------------------------------------------------------------ rooms of stone

    /** One room of a row: where it is along the row, its front, the rock behind it, how high its walls go, and how much of them has come down. */
    private record Room(double x0, double x1, double front, double rock, boolean two, double top, double fallen, double door) {

        double mid() {
            return (x0 + x1) / 2;
        }
    }

    /** Up to the beams of the lower rooms, and what they and the floor on them take. */
    private static final double LOW = 2.5;
    private static final double DECK = 0.5;

    /**
     * Two to four rooms side by side against the back of a cave, some with another over them up to its roof; each a little further out or in than the next,
     * and more fallen down.
     */
    static boolean house(Work w) {
        Dice d = w.dice.fork(10);
        boolean company = w.story.maker() == Maker.COMPANY;
        Work.Site s = w.level(7.5, 4, 3.4, 4, 2.25, 0.25);
        if (s == null) {
            return false;
        }
        Pen p = w.pen(s.x(), s.y(), s.z(), s.facing());
        double left = reach(p, 0, 1.4, 1, -1, 0, 9);
        double right = reach(p, 0, 1.4, 1, 1, 0, 9);
        if (left + right < 6.5) {
            return false;
        }
        int n = Math.clamp((int) Math.round((left + right) / d.between(3.2, 4.1)), 2, 4);
        double[] at = new double[n + 1];
        for (int k = 0; k <= n; k++) {
            at[k] = (left + right) * k / n - left + (k > 0 && k < n ? d.between(-0.35, 0.35) : 0);
        }
        Room[] rooms = new Room[n];
        int main = -1;
        double wear = 0.65 * w.story.wreck() + 0.75 * (w.story.old() - 0.45);
        for (int k = 0; k < n; k++) {
            double mid = (at[k] + at[k + 1]) / 2;
            double rock = reach(p, mid, 1.4, 0, 0, 1, 9);
            if (rock < 2.2) {
                continue;
            }
            double front = Math.max(-1.2, rock - d.between(2.7, 3.5)) + (n > 2 ? d.between(-0.35, 0.35) : 0);
            double high = over(p, mid, 0.5, front + 1, 9) + 0.5;
            boolean two = high > LOW + DECK + 2 && d.chance(0.55);
            // Up to the rock where that isn't far, else to where the next floor's beams would have been.
            double top = two ? (high < 7.5 ? 9 : LOW + DECK + 2.3) : high < 4 ? 9 : LOW + DECK + d.between(0, 0.6);
            double half = (at[k + 1] - at[k]) / 2 - 1.35;
            rooms[k] = new Room(at[k], at[k + 1], front, rock, two, top, Math.clamp(wear + d.between(-0.25, 0.3), 0, 0.95), mid + 0.25 + d.between(-1, 1) * Math.max(0, half));
            if (at[k + 1] - at[k] > 2.8 && (main < 0 || rooms[main].fallen > rooms[k].fallen)) {
                main = k;
            }
        }
        if (main < 0) {
            return false;
        }
        for (int k = 0; k <= n; k++) {
            sides(w, p, at[k], k > 0 ? rooms[k - 1] : null, k < n ? rooms[k] : null);
        }
        for (int k = 0; k < n; k++) {
            if (rooms[k] != null) {
                room(w, p, rooms[k], d.fork(20 + k), company, k == main);
            }
        }
        Room m = rooms[main];
        w.main(p, m.x0 + 0.5, 0, m.front + 0.5, m.x1, LOW - 0.2, m.rock);
        w.refuge(p, Good.ROOF, m.x0 + 0.5, 0, m.front + 0.5, m.x1, LOW - 0.2, m.rock);
        w.body(p.at(m.mid(), 0, (m.front + m.rock) / 2), (m.x1 - m.x0) / 2, 3, (m.rock - m.front) / 2);
        w.doorway(p, m.door, 0, m.front);
        yard(w, p, d, left, right, m);
        return true;
    }

    /** How much of a wall still stands at a spot along it, fallen in most round {@code gap}. */
    private static double stands(Pen p, double along, double gap, double top, double fallen) {
        return Math.min(top, 7) * (1 - fallen * Math.max(0, 1.25 - Math.abs(along - gap) * 0.42)) * (0.92 + 0.16 * p.patch(along, 3, 0, 0.8));
    }

    /** The wall between two rooms, or between the last one and the rock. */
    private static void sides(Work w, Pen p, double x, Room a, Room b) {
        if (a == null && b == null) {
            return;
        }
        double front = Math.min(a == null ? 99 : a.front, b == null ? 99 : b.front);
        double top = Math.max(a == null ? 0 : a.top, b == null ? 0 : b.top);
        double fallen = Math.min(a == null ? 9 : a.fallen, b == null ? 9 : b.fallen);
        Paint stones = w.stuff.stones();
        p.fill(x, -1.5, front, x + 0.5, top, front + 7, (q, y, z) -> y < stands(p, z, front, top, fallen * 0.9) || top > 7 && fallen < 0.35 ? stones.at(q, y, z) : null);
    }

    private static void room(Work w, Pen p, Room r, Dice d, boolean company, boolean main) {
        Paint stones = w.stuff.stones();
        Paint beams = w.stuff.beams();
        double gap = r.door > r.mid() ? r.x0 + 0.4 : r.x1;
        double fallen = main ? Math.min(0.6, r.fallen) : r.fallen;
        // Rounded over by the first ones, squared by the companies.
        double upper = r.mid() + d.between(-0.4, 0.4);
        boolean window = Math.abs(gap - r.door) > 1.9;
        double pane = r.door + Math.signum(gap - r.door) * 1.45;
        p.fill(r.x0, -1.5, r.front, r.x1 + 0.5, r.top, r.front + 0.5, (x, y, z) -> {
            double a = Math.abs(x - r.door);
            if (a < 0.7 && y >= 0 && y < (company ? 2.25 : 2.4 - 0.45 * a * a)) {
                return null;
            }
            if (window && Math.abs(x - pane) < 0.4 && y > 1.25 && y < 1.85) {
                return null;
            }
            if (r.two && Math.abs(x - upper) < 0.55 && y > LOW + DECK && y < LOW + DECK + 1.7) {
                return null;
            }
            return y < stands(p, x, gap, r.top, fallen) || r.top > 7 && fallen < 0.25 ? stones.at(x, y, z) : null;
        });
        Pen o = p.own();
        o.fill(r.door - 0.95, 2.25, r.front, r.door + 0.95, 2.5, r.front + 0.5, beams);
        // Its beams go through the front and stand out of it; where that fell in, so did they.
        for (double x = r.x0 + 0.75; x < r.x1 - 0.2; x += 0.85) {
            double there = stands(p, x, gap, 7, fallen);
            if (there > LOW + 0.6) {
                o.fill(x, LOW - 0.05, r.front - d.between(0.25, 0.6), x + 0.3, LOW + 0.25, r.front + 8, beams);
            } else if (d.chance(0.6)) {
                // One end still up, the other on the floor.
                p.beam(x, LOW, r.rock - 0.2, x + d.between(-0.5, 0.5), 0.2, r.front + d.between(0.5, 1.2), 0.17, beams);
            }
        }
        Paint deck = w.stuff.boards(Way.X, Way.Z, 9);
        p.fill(r.x0, LOW + 0.25, r.front + 0.25, r.x1 + 0.5, LOW + DECK, r.front + 8, (x, y, z) -> stands(p, x, gap, 7, fallen) - 0.15 * (z - r.front) > LOW + 0.4 && p.patch(x, 7, z, 1.1) > 0.75 * w.story.old() - 0.25
                ? deck.at(x, y, z) : null);
        p.room(r.x0, 0, r.front, r.x1, LOW, r.rock);
        if (fallen > 0.3) {
            p.heap(gap, r.front - 0.5, 1 + fallen, 0.4 + 0.9 * fallen, w.stuff.wreckage(0.2));
            p.heap(gap + 0.5 * Math.signum(r.mid() - gap), r.front + 1.1, 0.6 + 0.6 * fallen, 0.3 + 0.4 * fallen, w.stuff.wreckage(0.3));
        }
        lived(w, p, r, d, company, main);
    }

    /** What is in a room: where they slept, in one; stores in the others. */
    private static void lived(Work w, Pen p, Room r, Dice d, boolean company, boolean main) {
        int away = r.door > r.mid() ? -1 : 1;
        double wall = away < 0 ? r.x0 + 0.5 : r.x1;
        double other = away < 0 ? r.x1 : r.x0 + 0.5;
        double deep = r.rock - r.front;
        double g = Camps.zero(p.ground(wall - away * 0.8, r.front + 0.6 + 0.5 * (deep - 0.6), 0.8, 1));
        if (main) {
            if (company) {
                Pen b = p.at(wall - away * 0.65, g, r.rock - 2.5);
                Parts.bunk(w, b, d.chance(0.5));
                if (w.story.ending() == Ending.WAITED) {
                    w.dead(b, 0, 0.75, 1, 0, Pose.BACK);
                }
            } else {
                // A bed of stones, as long as the room is deep.
                Paint stones = w.stuff.stones();
                p.fill(wall - away * 0.6 - 0.6, 0, r.front + 0.5, wall - away * 0.6 + 0.6, 0.5, r.rock + 1, stones);
                Parts.bedroll(w, p.at(wall - away * 0.6, 0.5, Math.max(r.front + 0.6, r.rock - 2.4)));
                if (w.story.ending() == Ending.WAITED) {
                    w.dead(p, wall - away * 0.6, 0.75, Math.max(r.front + 1.6, r.rock - 1.4), 0, Pose.BACK);
                }
            }
            double x = other + away * 0.75;
            double z = r.rock - 0.9;
            double h = Camps.zero(p.ground(x, z, 0.8, 1));
            if (d.chance(0.55)) {
                if (company) {
                    Parts.chest(w, p.at(x, h, z - 0.4).turned(d.between(-0.2, 0.2)));
                } else {
                    Stones.cist(w, p.at(x, h, z - 0.3).turned(d.between(-0.2, 0.2)), w.stuff.stones());
                }
            } else {
                Parts.pot(w, p.at(x, h, z - 0.2));
            }
            w.loose(p, d.chance(0.5) ? Role.LIGHT : Role.STUFF, r.mid(), Camps.zero(p.ground(r.mid(), r.front + 1.2, 0.5, 0.5)), r.front + 1.2);
        } else {
            int many = 1 + d.below(3);
            for (int k = 0; k < many; k++) {
                double x = wall - away * (0.6 + 1.1 * k);
                double z = r.rock - 1 - 0.3 * d.unit();
                double h = p.ground(x, z, 0.8, 1);
                if (Double.isNaN(h) || (away < 0 ? x > r.x1 - 0.4 : x < r.x0 + 0.9)) {
                    break;
                }
                Pen q = p.at(x, h, z - 0.2).turned(d.between(-0.3, 0.3));
                switch (d.below(company ? 4 : 2)) {
                    case 0 -> Parts.pot(w, q);
                    case 1 -> {
                        if (company) {
                            Parts.sacks(w, q, 1);
                        } else {
                            Stones.cist(w, q, w.stuff.stones());
                        }
                    }
                    case 2 -> Parts.barrel(w, q);
                    default -> Parts.crate(w, q, 1);
                }
            }
        }
        if (w.story.ending() == Ending.ROBBED) {
            Parts.litter(w, p.at(r.mid() + 0.25, 0, (r.front + r.rock) / 2), (r.x1 - r.x0) / 2 - 0.5, deep / 2 - 0.4, 8);
        }
    }

    /** Before the rooms: a fire, a stone to grind on, steps up to the roofs, and a low wall where the cave ends. */
    private static void yard(Work w, Pen p, Dice d, double left, double right, Room m) {
        Paint stones = w.stuff.stones();
        double side = m.door > 0 ? -1 : 1;
        double x = m.door + side * d.between(1.9, 2.8);
        double z = m.front - d.between(1.5, 2.1);
        double g = p.ground(x, z, 1, 1.5);
        if (!Double.isNaN(g) && over(p, x, g, z, 3) >= 2) {
            Parts.hearth(w, p.at(x, g, z), 0.75);
        }
        double edge = m.front - d.between(3.1, 3.8);
        double open = m.door + d.between(-0.4, 0.4);
        p.fill(-left - 1, -1.5, edge, right + 1, 1, edge + 0.5, (a, y, c) -> Math.abs(a - open) > 1.1 && y < 0.95 * (1 - 0.8 * w.story.old() * p.patch(a, 9, 0, 1.4)) ? stones.at(a, y, c) : null);
        if (d.chance(0.6)) {
            double a = -side * d.between(1.6, 2.4) + m.door;
            double h = p.ground(a, m.front - 1.1, 0.8, 1);
            if (!Double.isNaN(h)) {
                // Hollowed out by the grinding.
                p.at(a, h, m.front - 1.1).fill(-0.5, 0, -0.3, 0.5, 0.5, 0.3, (q, y, c) -> y > 0.25 && Math.abs(q) < 0.25 && Math.abs(c) < 0.15 ? null : stones.at(0.1, 0.1, 0.1));
            }
        }
        if (d.chance(0.5)) {
            Parts.woodstack(w, p.at(m.door + side * 1.9, Camps.zero(p.ground(m.door + side * 1.9, m.front - 0.6, 0.5, 0.5)), m.front - 0.7), 1.25, 3);
        }
    }

    // ------------------------------------------------------------------ a front of timber

    /**
     * A wall of timber on a footing of stone across a cave, up to its roof whatever shape that has, with a door, a window and a hatch high up, and a house's
     * worth of rooms behind it.
     */
    static boolean front(Work w) {
        Dice d = w.dice.fork(10);
        boolean company = w.story.maker() == Maker.COMPANY;
        Work.Site s = w.level(5, 5, 3.4, 4, 2, 0.25);
        if (s == null) {
            return false;
        }
        Pen o = w.pen(s.x(), s.y(), s.z(), s.facing());
        // Where the cave is narrowest in front of there, but not in its mouth: whoever sees that sees rock.
        double best = 99;
        double z = 0;
        double left = 0;
        double right = 0;
        for (double c = -4.5; c <= -1; c += 0.5) {
            double l = reach(o, 0, 1.4, c, -1, 0, 11);
            double r = reach(o, 0, 1.4, c, 1, 0, 11);
            if (l + r > 3.4 && l + r < best - 0.3) {
                best = l + r;
                z = c;
                left = l;
                right = r;
            }
        }
        if (best > 15) {
            return false;
        }
        double floor = o.ground((right - left) / 2, z, 1.5, 2);
        if (Double.isNaN(floor)) {
            return false;
        }
        Pen p = o.at((right - left) / 2, floor, z);
        double half = best / 2;
        double high = Math.min(9, over(p, 0, 0.5, 0.3, 9) + 0.5);
        if (high < 2.9) {
            return false;
        }
        double door = d.between(-1, 1) * (half - 1.5);
        face(w, p, d, half, high, door, company);
        inside(w, p, d, half, high, door, company);
        w.doorway(p, door, 0, 0);
        w.body(p.at(0, 0, 2.2), Math.min(half, 4), Math.min(3.5, high), 2.2);
        return true;
    }

    private static void face(Work w, Pen p, Dice d, double half, double high, double door, boolean company) {
        Stuff stuff = w.stuff;
        Paint stones = stuff.stones();
        Paint beams = stuff.beams();
        Paint skin = company ? stuff.boards(Way.Y, Way.X, 5) : stuff.boards(Way.X, Way.Y, 3.4);
        double base = company ? 1 : 0.5;
        double pane = door > 0 ? door - d.between(1.7, 2.6) : door + d.between(1.7, 2.6);
        boolean window = Math.abs(pane) < half - 0.7;
        boolean hatch = high > 5;
        double broken = Math.clamp(w.story.wreck() + 0.7 * (w.story.old() - 0.4), 0, 1);
        // Where it was stove in, or fell in.
        double hx = d.between(-1, 1) * half * 0.8;
        double hy = d.between(1.8, Math.max(2, high * 0.7));
        double hr = broken * d.between(1.1, 2.2);
        double wide = half + 3;
        p.fill(-wide, -1.5, 0, wide, high + 2, 0.5, (x, y, z) -> {
            boolean out = Math.abs(x - door) < 0.66 && y >= 0 && y < 2.3 || window && Math.abs(x - pane) < 0.55 && y > 1.1 && y < 2.05
                    || hatch && Math.abs(x - 0.3 * pane) < 0.6 && y > 3.7 && y < 4.7;
            if (out) {
                return null;
            }
            double keeps = base * (1 - 0.8 * broken * p.patch(x, 0, 0, 1.6));
            if (y < base) {
                return y < keeps ? stones.at(x, y, z) : null;
            }
            double q = Math.hypot((x - hx) / 1.2, y - hy) / Math.max(0.1, hr);
            return z >= 0.25 || q < 0.8 + 0.4 * p.patch(x, y, 0, 0.6) ? null : skin.at(x + 30, y, z);
        });
        Pen o = p.own();
        // The frame, from rock to rock.
        for (double x = -Math.floor(half / 1.7) * 1.7; x <= half; x += 1.7) {
            double at = Math.abs(x - door) < 0.9 ? door + Math.copySign(0.95, x - door) : x;
            boolean gone = Math.hypot(at - hx, 2 - hy) < hr && d.chance(0.6);
            p.fill(at - 0.17, 0, 0.25, at + 0.17, gone ? d.between(0.7, 2) : high + 2, 0.6, beams);
        }
        o.fill(door - 0.95, 0, -0.1, door - 0.65, 2.55, 0.3, beams);
        o.fill(door + 0.65, 0, -0.1, door + 0.95, 2.55, 0.3, beams);
        o.fill(door - 1.1, 2.3, -0.1, door + 1.1, 2.6, 0.3, beams);
        for (double y = 2.6; y < high; y += 2.2) {
            p.fill(-wide, y, 0.25, wide, y + 0.3, 0.55, (x, a, z) -> Math.hypot((x - hx) / 1.2, a - hy) < 0.8 * hr ? null : beams.at(x, a, z));
        }
        if (window) {
            o.fill(pane - 0.75, 0.9, -0.05, pane + 0.75, 1.1, 0.35, beams);
            o.fill(pane - 0.75, 2.05, -0.05, pane + 0.75, 2.3, 0.35, beams);
            if (d.chance(0.6)) {
                // A shutter by its last hinge.
                p.at(pane + 0.6, 2, -0.2).leaning(d.between(0.15, 0.5), 0).fill(0, -1, 0, 0.6, 0, 0.25, stuff.sound(Way.X));
            }
        }
        if (d.chance(0.75 - 0.4 * w.story.old())) {
            p.at(door - 0.65, 0, -0.15).turned(-d.between(1.5, 2.3)).fill(0, 0, 0, 1.25, 2.25, 0.25, stuff.sound(Way.X));
        } else {
            p.at(door + d.between(-0.2, 0.2), 0, -2.4).turned(d.between(-0.6, 0.6)).fill(-0.6, 0, 0, 0.6, 0.25, 2.2, stuff.sound(Way.X));
        }
        if (hr > 0.7) {
            Parts.boards(w, p, hx, -1.1, 1.4, 4);
            p.heap(hx, 0.9, 0.7 + 0.5 * hr, 0.25 + 0.25 * hr, stuff.wreckage(0.7));
        }
    }

    private static void inside(Work w, Pen p, Dice d, double half, double high, double door, boolean company) {
        Stuff stuff = w.stuff;
        Paint beams = stuff.beams();
        int away = door > 0 ? -1 : 1;
        double back = reach(p, 0, 1.4, 0.75, 0, 1, 12) + 0.75;
        double deep = Math.min(back, 8);
        double wide = Math.min(half, 5) - 0.3;
        // Two rooms where there is room for them, and a floor under the roof for what has to stay dry.
        double wall = deep > 6 ? d.between(3.6, 4.2) : 99;
        double way = -door * 0.5;
        // It stands on the floor as that is there: in a cave it rises towards the back.
        double rises = wall < 90 ? p.ground(way, wall, 1.6, 1.6) : 0;
        if (Double.isNaN(rises) || over(p, way, rises + 0.5, wall, 2.2) < 2.2) {
            wall = 99;
        }
        if (wall < 90) {
            Pen q = p.at(0, rises, wall);
            Paint skin = stuff.boards(Way.X, Way.Y, 3);
            q.fill(-half - 3, -rises, 0, half + 3, 2.6, 0.25, (x, y, z) -> Math.abs(x - way) < 0.7 ? null : skin.at(x + 60, y, z));
            // The floor of a cave is rough: where they went to and fro they took the worst of it away.
            q.fill(way - 0.7, 0.25, -0.9, way + 0.7, 2.6, 1.1, AIR);
            q.own().fill(-half - 3, 2.6, 0, half + 3, 2.85, 0.3, (x, y, z) -> Math.abs(x) < half + 1 && p.on.open(cube(q, x, y, z, 0), cube(q, x, y, z, 1), cube(q, x, y, z, 2)) ? beams.at(x, y, z) : null);
            q.way(way - 0.5, 0.25, -1, way + 0.5, 2.25, 1.2);
        }
        // High enough over the highest ground under it for somebody to walk upright.
        double to = wall < 90 ? wall : Math.min(deep - 1.5, 3.4);
        double lift = 0;
        for (int k = 0; k < 12; k++) {
            lift = Math.max(lift, Camps.zero(p.ground((k % 4 - 1.5) * 0.45 * wide, 0.8 + k / 4 * 0.45 * (to - 0.8), 1.6, 1)));
        }
        if (high > 4.6 + lift) {
            Pen q = p.at(0, lift, 0);
            for (double x = -half; x < half; x += 1.1) {
                q.fill(x, 2.75, 0.25, x + 0.3, 3, to + 0.3, beams);
            }
            Paint floor = stuff.boards(Way.X, Way.Z, 9);
            double hole = away * (half - 1.4);
            q.fill(-half - 2, 3, 0.5, half + 2, 3.25, to + 0.25, (x, y, z) -> Math.abs(x - hole) < 0.7 && z > to - 1.4 ? null : floor.at(x, y, z));
            Parts.ladder(w, p.at(hole, 0, to - 0.2), 0, 3.6 + lift);
        }
        double g = Camps.zero(p.ground(away * (wide - 0.6), 2, 0.8, 1));
        Pen b = p.at(away * (wide - 0.7), g, 0.9);
        Parts.bunk(w, b, d.chance(0.6));
        if (w.story.ending() == Ending.WAITED) {
            if (d.chance(0.5)) {
                w.dead(b, 0, 0.75, 1, 0, Pose.BACK);
            } else {
                double z = Math.min(wall, deep) - 0.55;
                w.dead(p, away * 0.6, Camps.zero(p.ground(away * 0.6, z, 0.6, 0.8)), z, 0, Pose.SAT);
            }
            Parts.tally(w, p.at(away * wide * 0.4, 0, Math.min(wall, deep) + 0.05), 20 + d.below(80), PLASTER);
        }
        double x = -away * (wide - 0.75);
        double h = Camps.zero(p.ground(x, 2.4, 0.8, 1));
        if (d.chance(0.6)) {
            Parts.stove(w, p.at(x, h, 2.2), Math.min(high - h, 5));
        } else {
            Parts.hearth(w, p.at(x * 0.6, Camps.zero(p.ground(x * 0.6, 2.6, 0.6, 0.6)), 2.6), 0.6);
        }
        Pen t = p.at(-away * wide * 0.15, 0, Math.min(wall, deep) - 1.5);
        if (d.chance(0.7)) {
            Parts.table(w, t, 1.25, 0.8);
            w.loose(t, d.chance(0.5) ? Role.LIGHT : Role.TOOL, 0.15, 0.75, 0.4);
        }
        // The stores: behind the second wall, or along the back.
        double from = wall < 90 ? wall + 0.5 : deep - 1.4;
        for (int k = 0; k < (company ? 4 : 3); k++) {
            double a = -wide * 0.75 + 1.5 * wide * (k + 0.5) / (company ? 4 : 3);
            double z = Math.max(from + 0.3, reach(p, a, 1.2, from, 0, 1, 7) + from - 1.3);
            double f = p.ground(a, z + 0.4, 0.8, 1);
            if (Double.isNaN(f)) {
                continue;
            }
            Pen q = p.at(a, f, z).turned(d.between(-0.35, 0.35));
            switch (k == 0 ? 0 : d.below(4)) {
                case 0 -> {
                    if (company && d.chance(0.5)) {
                        Parts.chest(w, q);
                    } else {
                        Parts.crate(w, q, 1);
                    }
                }
                case 1 -> Parts.barrel(w, q);
                case 2 -> Parts.sacks(w, q, 1 + d.below(2));
                default -> Parts.bucket(w, q);
            }
        }
        if (w.story.ending() == Ending.ROBBED) {
            Parts.litter(w, p.at(0, 0, Math.min(wall, deep) / 2 + 0.3), wide - 0.5, Math.min(wall, deep) / 2 - 0.5, 14);
        }
        double end = Math.min(wall, deep);
        w.main(p, -wide, 0, 0.5, wide, 2.6, end);
        w.refuge(p, Good.ROOF, -wide, 0, 0.5, wide, 2.6, end);
        p.room(-wide, 0, 0.5, wide, 2.6, end);
    }

    private static int cube(Pen p, double x, double y, double z, int axis) {
        return Canvas.cube(p.world(x, y, z)[axis]);
    }

    // ------------------------------------------------------------------ between the sides of a cleft

    /** Beams wedged across a cleft with a bed on them, out of reach of whatever walks about below, and logs wedged one over the other to get up there. */
    static boolean loft(Work w) {
        Dice d = w.dice.fork(10);
        Pen p = w.pen(w.spot.x(), w.spot.y(), w.spot.z(), w.spot.facing());
        double up = d.between(2.4, 3.1);
        double from = -0.6;
        double to = from + d.between(2.8, 3.8);
        // It has to be narrow enough for a beam, all the way.
        double wide = 0;
        for (double z = from - 2.5; z <= to; z += 1) {
            double y = z < from ? 1.2 : up;
            double l = reach(p, 0, y, z, -1, 0, 6);
            double r = reach(p, 0, y, z, 1, 0, 6);
            if (l + r > 7.5 || l + r < 1.3) {
                return false;
            }
            wide = Math.max(wide, l + r);
        }
        if (over(p, 0, up + 0.3, (from + to) / 2, 3) < 2.1) {
            return false;
        }
        Paint logs = w.stuff.logs();
        Paint floor = w.stuff.boards(Way.X, Way.Z, 9);
        boolean fell = w.story.ending() == Ending.CRUSHED;
        for (double z = from + 0.2; z < to + 0.1; z += 0.8) {
            if (fell && z > to - 1.2) {
                p.beam(-0.8, up, z, 1.2, 0.3, z - 0.6, 0.2, logs);
                continue;
            }
            p.fill(-5, up - 0.45, z - 0.17, 5, up - 0.1, z + 0.17, logs);
        }
        double end = fell ? to - 1.3 : to;
        p.fill(-5, up - 0.1, from, 5, up + 0.15, end, floor);
        // A log for each step, first on one side and then on the other.
        int n = (int) Math.ceil(up / 0.85);
        for (int k = 0; k < n; k++) {
            double y = up * (k + 1) / (n + 0.2) - 0.3;
            double z = from - 0.55 * (n - k) - 0.1;
            p.fill(k % 2 == 0 ? -5 : -0.6, y - 0.1, z - 0.22, k % 2 == 0 ? 0.6 : 5, y + 0.3, z + 0.22, logs);
        }
        double left = reach(p, 0, up + 0.8, 1, -1, 0, 5);
        double right = reach(p, 0, up + 0.8, 1, 1, 0, 5);
        int side = left > right ? -1 : 1;
        double x = side * (Math.max(left, right) - 0.65);
        Pen bed = p.at(x, up + 0.15, from + 0.6);
        Parts.bedroll(w, bed);
        if (w.story.ending() == Ending.WAITED) {
            w.dead(bed, 0, 0.25, 1, 0, d.chance(0.5) ? Pose.BACK : Pose.SIDE);
        }
        double other = -side * Math.max(0.1, Math.min(left, right) - 0.7);
        Pen box = p.at(other, up + 0.15, end - 1.1).turned(d.between(-0.2, 0.2));
        if (d.chance(0.4)) {
            Parts.chest(w, box);
        } else {
            Parts.crate(w, box, 0.9);
        }
        w.loose(p, d.chance(0.5) ? Role.LIGHT : Role.TOOL, 0, up + 0.15, from + 0.5);
        // A cloth before it, against the draught.
        if (d.chance(0.7)) {
            Paint cloth = w.stuff.canvas();
            p.fill(-5, up + 0.9, end, 5, up + 2.3, end + 0.25, (a, y, z) -> p.patch(a, y, 0, 0.8) < 0.45 + 0.3 * w.story.old() ? null : cloth.at(a, y, z));
        }
        if (wide > 3.6 && d.chance(0.6)) {
            Parts.barrel(w, p.at(other, up + 0.15, end - 2));
        }
        if (!Double.isNaN(p.ground(0.3 * side, to + 0.8, 1, 1))) {
            Parts.boards(w, p, 0, to + 0.6, 1, 3);
        }
        w.main(p, -left, up + 0.15, from, right, up + 2, end);
        w.refuge(p, Good.ROOF, -left, up + 0.15, from, right, up + 2, end);
        w.body(p.at(0, up, (from + end) / 2), Math.min(2, wide / 2), 1.5, (end - from) / 2);
        w.door(p, 0, 0, from - 0.55 * n - 0.9);
        p.way(-0.5, 0.25, from - 0.55 * n - 1.4, 0.5, 2.5, from);
        p.through().fill(-0.5, up + 0.15, from - 0.4, 0.5, up + 2, from + 0.4, (a, y, z) -> p.on.isWay(cube(p, a, y, z, 0), cube(p, a, y, z, 1), cube(p, a, y, z, 2)) ? AIR : null);
        return true;
    }
}
