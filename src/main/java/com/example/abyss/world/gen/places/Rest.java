package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Dead;
import com.example.abyss.world.gen.places.Place.Holder;
import com.example.abyss.world.gen.places.Place.Loose;
import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Pose;
import com.example.abyss.world.gen.places.Place.Refuge;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Once all has fallen and grown in a place that will: lays the dead, and what lies about, on what is under them now, clear of what came down or grew where they
 * are, and sees to it that a box that still stands can be got at. What has nothing left under it is gone.
 */
final class Rest {

    private Rest() {
    }

    static void of(Work w) {
        w.dead.replaceAll(d -> lay(w.on, d));
        w.dead.removeIf(Objects::isNull);
        w.loose.replaceAll(l -> lay(w.on, l));
        w.loose.removeIf(Objects::isNull);
        w.holders.removeIf(h -> !stands(w.on, h));
        for (Holder h : w.holders) {
            free(w.on, h);
        }
    }

    // ------------------------------------------------------------------ the way in

    /**
     * How far from the way in there has to be open ground that leads to it, in blocks, which is outside the hollow it is in; and how much of the ground round a
     * place is looked at for that.
     */
    private static final double AWAY = 4;
    private static final int ROUND = 7;
    /** Right where it was meant to be. */
    private static final double RIGHT = 0.3;

    /**
     * Sees to it that somebody can walk up to a place and into it, through what grows before it if need be, and that the way in is said to be where they can
     * really stand. What only somebody on a rope or in the air gets to has room to stand in, at least.
     *
     * @return false if nobody gets in there
     */
    static boolean enter(Work w) {
        if (w.door == null) {
            return false;
        }
        if (w.climbed) {
            return hangs(w);
        }
        for (int t = 0; t < 3; t++) {
            if (walk(w)) {
                return true;
            }
            if (t < 2) {
                trodden(w, 5 + 5 * t);
                if (!w.story.kept()) {
                    w.on.settle(0);
                }
            }
        }
        return false;
    }

    /**
     * Whether there is room for somebody to stand in what hangs there, which is where they get in then, or at least to hang before it. In a hole in a wall they
     * have to stand at its mouth, and to get from there to where it was slept.
     */
    private static boolean hangs(Work w) {
        Refuge in = inside(w);
        boolean hole = w.mouth != null;
        int side = hole ? 20 : 6;
        int x0 = Canvas.cube(in.x()) - side;
        int y0 = Canvas.cube(in.y());
        int z0 = Canvas.cube(in.z()) - side;
        int wide = 2 * side - 1;
        Ways ways = new Ways(land(w.on), x0, y0 - 2, z0, x0 + wide + 2, y0 + 18, z0 + wide + 2);
        double least = Double.MAX_VALUE;
        int[] best = null;
        for (int k = 0; k < wide * wide * 6; k++) {
            int x = x0 + 1 + k % wide;
            int y = y0 + k / (wide * wide);
            int z = z0 + 1 + k / wide % wide;
            double px = (x + 0.5) / 4;
            double pz = (z + 0.5) / 4;
            double far = Math.hypot(px - w.door[0], pz - w.door[2]);
            if (far < least && (!hole || w.mouth.inside(px, y / 4.0, pz)) && ways.from(x, y, z)) {
                least = far;
                best = new int[]{x, y, z};
            }
        }
        if (best != null) {
            w.door = new double[]{(best[0] + 0.5) / 4, best[1] / 4.0, (best[2] + 0.5) / 4};
        }
        if (hole) {
            return best != null && gets(new Ways(land(w.on), x0, y0 - 2, z0, x0 + wide + 2, y0 + 18, z0 + wide + 2), best, in);
        }
        for (double up = -1.75; up <= 0.5 && best == null; up += 0.25) {
            if (w.on.over(w.door[0], w.door[1] + up, w.door[2], 2) >= 2) {
                return true;
            }
        }
        return best != null;
    }

    private static boolean gets(Ways ways, int[] from, Refuge in) {
        boolean[] there = new boolean[1];
        ways.from(from[0], from[1], from[2]);
        ways.walk((x, y, z) -> {
            there[0] = in.holds((x + 0.5) / 4, y / 4.0, (z + 0.5) / 4);
            return !there[0];
        });
        return there[0];
    }

    /** What one has to get into: its main room, or where else it shelters somebody, or about all of it, or the way in itself if there is only that. */
    private static Refuge inside(Work w) {
        if (w.main != null) {
            return w.main;
        }
        if (!w.refuges.isEmpty()) {
            return w.refuges.getFirst();
        }
        Work.Body b = w.body;
        if (b == null) {
            return new Refuge(Good.ROOF, false, w.door[0], w.door[1] - 1, w.door[2], 1.5, 2, 1.5, w.facing);
        }
        double[] m = b.p().world(0, 0, 0);
        return new Refuge(Good.ROOF, false, m[0], m[1] - 0.6, m[2], b.hx(), b.high(), b.hz(), b.p().facing(0));
    }

    static Ways.Land land(Canvas on) {
        return new Ways.Land() {
            @Override
            public boolean solid(int x, int y, int z) {
                return VoxelType.isSolid(on.at(x, y, z));
            }

            @Override
            public boolean wet(int x, int y, int z) {
                return swims(on.at(x, y, z));
            }
        };
    }

    /** Whether somebody can swim in it, by the rule of {@link com.example.abyss.entity.Swimming}: water that falls only pushes them down. */
    static boolean swims(int id) {
        return id == VoxelType.WATER.ordinal() || id == VoxelType.SEA.ordinal() || id == VoxelType.BRINE.ordinal();
    }

    /** Whether the same steps that lead out of it lead somewhere. Moves the way in to the nearest spot to it that they lead by. */
    private static boolean walk(Work w) {
        Refuge in = inside(w);
        double r = Math.hypot(in.halfWidth(), in.halfDepth());
        Canvas on = w.on;
        List<Refuge> rooms = new ArrayList<>(w.refuges);
        rooms.add(in);
        double[] lo = w.door.clone();
        double[] hi = w.door.clone();
        for (Refuge room : rooms) {
            double wide = Math.hypot(room.halfWidth(), room.halfDepth());
            double[] from = {room.x() - wide, room.y(), room.z() - wide};
            double[] to = {room.x() + wide, room.y() + room.high(), room.z() + wide};
            for (int a = 0; a < 3; a++) {
                lo[a] = Math.min(lo[a], from[a]);
                hi[a] = Math.max(hi[a], to[a]);
            }
        }
        if (w.in != null) {
            Place.Mouth mouth = w.in.before();
            double[] before = {mouth.x(), mouth.y(), mouth.z()};
            for (int a = 0; a < 3; a++) {
                lo[a] = Math.min(lo[a], before[a]);
                hi[a] = Math.max(hi[a], before[a]);
            }
        }
        // The way to a shelter may go some way round.
        int far = w.story.kept() ? 3 * ROUND : ROUND;
        Ways ways = new Ways(land(on), Math.max(on.x0, 4 * (int) Math.floor(lo[0] - far)), Math.max(on.y0, 4 * (int) Math.floor(lo[1] - far)),
                Math.max(on.z0, 4 * (int) Math.floor(lo[2] - far)), Math.min(on.x1, 4 * (int) Math.ceil(hi[0] + far)),
                Math.min(on.y1, 4 * (int) Math.ceil(hi[1] + far)), Math.min(on.z1, 4 * (int) Math.ceil(hi[2] + far)));
        Way best = null;
        // From its floor, or what lies on that: not from what is left of its roof. What came down may have cut it in two.
        for (int z = Canvas.cube(in.z() - r); z <= Canvas.cube(in.z() + r) && (best == null || best.off > RIGHT); z++) {
            for (int x = Canvas.cube(in.x() - r); x <= Canvas.cube(in.x() + r) && (best == null || best.off > RIGHT); x++) {
                for (int y = Canvas.cube(in.y()); y <= Canvas.cube(in.y() + Math.min(1.5, in.high() - 0.1)) && (best == null || best.off > RIGHT); y++) {
                    if (in.has((x + 0.5) / 4, y / 4.0, (z + 0.5) / 4) && !ways.been(x, y, z)) {
                        Way way = way(w, ways, x, y, z, rooms);
                        best = way != null && (best == null || way.off < best.off) ? way : best;
                    }
                }
            }
        }
        if (best == null) {
            return false;
        }
        // And in again from there: over what lies in a low doorway they may get one way and not the other.
        List<Refuge> shut = new ArrayList<>(rooms);
        boolean open = w.main == null && w.refuges.isEmpty();
        ways.anew();
        ways.from((int) Math.floor(4 * best.x), (int) Math.floor(4 * best.y), (int) Math.floor(4 * best.z));
        ways.walk((x, y, z) -> {
            shut.removeIf(room -> room.holds((x + 0.5) / 4, y / 4.0, (z + 0.5) / 4) || open && room.has((x + 0.5) / 4, y / 4.0, (z + 0.5) / 4));
            return !shut.isEmpty();
        });
        if (shut.contains(in) || w.story.kept() && !shut.isEmpty()) {
            return false;
        }
        if (best.off > 1.5) {
            w.facing = Math.atan2(best.z - in.z(), best.x - in.x());
        }
        w.door = new double[]{best.x, best.y, best.z};
        w.refuges.removeAll(best.shut);
        w.refuges.removeAll(shut);
        return true;
    }

    /** A way in: where it starts, how far that is from where it was meant to, and which rooms it doesn't lead to. */
    private record Way(double x, double y, double z, double off, List<Refuge> shut) {
    }

    /** The one that somebody gets out by who stands there, or null if they don't. */
    private static Way way(Work w, Ways ways, int fromX, int fromY, int fromZ, List<Refuge> rooms) {
        int first = ways.walk((x, y, z) -> true);
        if (!ways.from(fromX, fromY, fromZ)) {
            return null;
        }
        double[] o = w.door;
        double[] at = {0, 0, 0, Double.MAX_VALUE};
        boolean[] away = new boolean[1];
        List<Refuge> shut = new ArrayList<>(w.refuges);
        ways.walk((x, y, z) -> {
            double px = (x + 0.5) / 4;
            double py = y / 4.0;
            double pz = (z + 0.5) / 4;
            double d = Math.hypot(Math.hypot(px - o[0], pz - o[2]), 0.7 * (py - o[1]));
            if (d < at[3]) {
                at[0] = px;
                at[1] = py;
                at[2] = pz;
                at[3] = d;
            }
            away[0] |= Math.hypot(px - o[0], pz - o[2]) > away(w) + RIGHT && left(w, px, py, pz) && rooms.stream().noneMatch(room -> near(room, px, py, pz));
            shut.removeIf(room -> room.holds(px, py, pz));
            // It may go on over the whole of a sea bed.
            return !away[0] || at[3] > RIGHT || !shut.isEmpty();
        });
        // Not somewhere else altogether.
        if (at[3] > 3 || w.story.kept() && !shut.isEmpty()) {
            return null;
        }
        if (at[3] > RIGHT) {
            // Seen from where the way in really is.
            away[0] = false;
            ways.again(first, (x, y, z) -> {
                double px = (x + 0.5) / 4;
                double py = y / 4.0;
                double pz = (z + 0.5) / 4;
                away[0] = Math.hypot(px - at[0], pz - at[2]) > away(w) && left(w, px, py, pz) && rooms.stream().noneMatch(room -> near(room, px, py, pz));
                return !away[0];
            });
        }
        return away[0] ? new Way(at[0], at[1], at[2], at[3], shut) : null;
    }

    /** How far off that is: well out of the hollow it is in, and past the last of the steps where such lead up to it. */
    private static double away(Work w) {
        return w.mouth != null ? 2 * AWAY : w.in != null ? 1.6 * AWAY : AWAY;
    }

    /** Whether somebody is out of what a place is in, if it is in something. */
    private static boolean left(Work w, double x, double y, double z) {
        return w.in != null ? w.in.left(x, y, z) : w.mouth == null || w.mouth.outside(x, y, z);
    }

    /** Whether somebody is in a room or right beside it, over it or under it. */
    private static boolean near(Refuge room, double x, double y, double z) {
        return new Refuge(room.good(), room.round(), room.x(), room.y() - 2, room.z(), room.halfWidth() + 0.75, room.high() + 4, room.halfDepth() + 0.75, room.facing()).has(x, y, z);
    }

    /** The path up to it, where people went in and out so often that nothing stands in it: so far out through whatever leaves there are. */
    private static void trodden(Work w, double far) {
        double c = Math.cos(w.facing);
        double s = Math.sin(w.facing);
        double y = w.door[1];
        for (double t = -0.5; t < far; t += 0.25) {
            double bend = 0.12 * t * (Dice.patch(w.spot.hash(), t / 3, 0, 0) - 0.5) * 2;
            double mx = w.door[0] + t * c - bend * s;
            double mz = w.door[2] + t * s + bend * c;
            double g = w.on.floor(mx, mz, y + 0.1, 1.2, 1.6);
            if (Double.isNaN(g)) {
                return;
            }
            y = g;
            for (double a = -1; a <= 1; a += 0.2) {
                double half = 0.65 + 0.35 * Dice.patch(w.spot.hash() + 1, t / 1.5, a > 0 ? 9 : 0, 0);
                if (Math.abs(a) > half) {
                    continue;
                }
                int cx = Canvas.cube(mx - a * s);
                int cz = Canvas.cube(mz + a * c);
                int top = Canvas.cube(y + 2.5 - 0.6 * a * a + 0.5 * Dice.patch(w.spot.hash() + 2, mx, mz, a));
                for (int cy = Canvas.cube(y + 0.01) - 2; cy <= top; cy++) {
                    int id = w.on.at(cx, cy, cz);
                    if (VoxelType.isSolid(id) && Canvas.soft(id)) {
                        open(w.on, cx, cy, cz);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ the dead

    /** Whether a spot by a body, so far along the way it faces, aside and up, is where the body is. */
    private static boolean in(boolean sat, double along, double aside, double up) {
        double a = Math.abs(aside);
        if (sat) {
            return along > -0.22 && along < 0.3 && a < 0.3 && up < 1.15 || along >= 0.3 && along < 1 && a < 0.26 && up < 0.35;
        }
        return along > -0.92 && along < 0.9 && a < (along > 0.1 ? 0.22 : 0.3) && up < 0.42;
    }

    private interface Cube {
        void at(int x, int y, int z);
    }

    /** Every cube somebody's body is in. */
    private static void body(double x, double y, double z, double facing, boolean sat, Cube each) {
        double c = Math.cos(facing);
        double s = Math.sin(facing);
        for (int cy = Canvas.cube(y + 0.01); cy <= Canvas.cube(y + (sat ? 1.15 : 0.42)); cy++) {
            for (int cz = Canvas.cube(z - 1.1); cz <= Canvas.cube(z + 1.1); cz++) {
                for (int cx = Canvas.cube(x - 1.1); cx <= Canvas.cube(x + 1.1); cx++) {
                    double dx = (cx + 0.5) / 4 - x;
                    double dz = (cz + 0.5) / 4 - z;
                    if (in(sat, dx * c + dz * s, dz * c - dx * s, (cy + 0.5) / 4 - y)) {
                        each.at(cx, cy, cz);
                    }
                }
            }
        }
    }

    private static Dead lay(Canvas on, Dead d) {
        boolean sat = d.pose() == Pose.SAT;
        double c = Math.cos(d.facing());
        double s = Math.sin(d.facing());
        Dead best = null;
        double least = Double.MAX_VALUE;
        for (int k = 0; k < 75; k++) {
            double along = 0.25 * (k % 5 - 2);
            double aside = 0.25 * (k / 5 % 5 - 2);
            double turn = 0.35 * (k / 25 - 1);
            double x = d.x() + along * c - aside * s;
            double z = d.z() + along * s + aside * c;
            double facing = d.facing() + turn;
            double y = under(on, x, d.y(), z, facing, sat);
            if (Double.isNaN(y)) {
                continue;
            }
            int[] in = new int[2];
            body(x, y, z, facing, sat, (cx, cy, cz) -> {
                in[0]++;
                in[1] += on.open(cx, cy, cz) ? 0 : 1;
            });
            double wrong = 2.0 * in[1] / in[0] + 0.3 * (Math.hypot(along, aside) + 0.5 * Math.abs(turn)) + 0.6 * Math.abs(y - d.y());
            for (int n = 0; n < 4; n++) {
                // Their legs too, or all of them.
                double t = sat ? 0.2 + 0.25 * n : -0.75 + 0.5 * n;
                double g = on.floor(x + t * Math.cos(facing), z + t * Math.sin(facing), y + 0.1, 0.8, 1);
                wrong += Double.isNaN(g) || g < y - 0.3 ? 0.16 : 0;
            }
            if (wrong < least) {
                least = wrong;
                best = new Dead(x, y, z, facing, d.pose(), d.hash());
            }
        }
        if (best != null) {
            body(best.x(), best.y(), best.z(), best.facing(), sat, (cx, cy, cz) -> open(on, cx, cy, cz));
        }
        return best;
    }

    /** What holds somebody: the ground where they sit, or most of what they lie on. NaN if that is nothing. */
    private static double under(Canvas on, double x, double y, double z, double facing, boolean sat) {
        if (sat) {
            return on.floor(x, z, y + 0.1, 0.8, 2.6);
        }
        double[] at = new double[5];
        int n = 0;
        for (int k = -2; k <= 2; k++) {
            double g = on.floor(x + 0.36 * k * Math.cos(facing), z + 0.36 * k * Math.sin(facing), y + 0.1, 0.8, 2.6);
            if (!Double.isNaN(g)) {
                at[n++] = g;
            }
        }
        if (n < 3) {
            return Double.NaN;
        }
        Arrays.sort(at, 0, n);
        return at[n / 2];
    }

    // ------------------------------------------------------------------ what lies about, and boxes

    private static Loose lay(Canvas on, Loose l) {
        double y = on.floor(l.x(), l.z(), l.y() + 0.1, 0.8, 4);
        if (Double.isNaN(y)) {
            return null;
        }
        for (int k = 0; k < 18; k++) {
            open(on, Canvas.cube(l.x()) + k % 3 - 1, Canvas.cube(y + 0.01) + k / 9, Canvas.cube(l.z()) + k / 3 % 3 - 1);
        }
        return new Loose(l.role(), l.x(), y, l.z(), l.yaw(), l.hash());
    }

    /** Whether there is still something of a box to open. */
    private static boolean stands(Canvas on, Holder h) {
        int[] in = new int[2];
        box(h, 0, h.halfWidth(), -h.halfDepth(), h.halfDepth(), -h.halfHeight(), h.halfHeight(), (cx, cy, cz) -> {
            in[0]++;
            in[1] += VoxelType.isSolid(on.at(cx, cy, cz)) ? 1 : 0;
        });
        return in[1] > 0.3 * in[0];
    }

    /** Clears what came down or grew before a box, at least on one side of it: before it, or over it, whichever has more room already. */
    private static void free(Canvas on, Holder h) {
        int[] shut = new int[4];
        front(h, (cx, cy, cz) -> {
            shut[0]++;
            shut[1] += on.open(cx, cy, cz) ? 0 : 1;
        });
        over(h, (cx, cy, cz) -> {
            shut[2]++;
            shut[3] += on.open(cx, cy, cz) ? 0 : 1;
        });
        double before = shut[0] == 0 ? 1 : shut[1] / (double) shut[0];
        double above = shut[2] == 0 ? 1 : shut[3] / (double) shut[2];
        if (Math.min(before, above) < 0.35) {
            return;
        }
        if (before <= above) {
            front(h, (cx, cy, cz) -> open(on, cx, cy, cz));
        } else {
            over(h, (cx, cy, cz) -> open(on, cx, cy, cz));
        }
    }

    private static void front(Holder h, Cube each) {
        box(h, 0, Math.min(0.5, h.halfWidth()), h.halfDepth(), h.halfDepth() + 0.75, -h.halfHeight() + 0.1, h.halfHeight(), each);
    }

    private static void over(Holder h, Cube each) {
        box(h, 0, h.halfWidth(), -h.halfDepth(), h.halfDepth(), h.halfHeight(), h.halfHeight() + 0.75, each);
    }

    /** The cubes in a box given by how far out of its front, to the sides and up from its middle. */
    private static void box(Holder h, double side, double halfWidth, double from, double to, double low, double high, Cube each) {
        double c = Math.cos(h.facing());
        double s = Math.sin(h.facing());
        double r = Math.hypot(halfWidth, Math.max(Math.abs(from), Math.abs(to))) + 0.2;
        for (int cy = Canvas.cube(h.y() + low); cy <= Canvas.cube(h.y() + high); cy++) {
            for (int cz = Canvas.cube(h.z() - r); cz <= Canvas.cube(h.z() + r); cz++) {
                for (int cx = Canvas.cube(h.x() - r); cx <= Canvas.cube(h.x() + r); cx++) {
                    double dx = (cx + 0.5) / 4 - h.x();
                    double dy = (cy + 0.5) / 4 - h.y();
                    double dz = (cz + 0.5) / 4 - h.z();
                    double out = dx * c + dz * s;
                    double aside = dz * c - dx * s - side;
                    if (out >= from && out < to && Math.abs(aside) < halfWidth && dy >= low && dy < high) {
                        each.at(cx, cy, cz);
                    }
                }
            }
        }
    }

    /** Takes out what fills a cube, unless that is ground under water: water is only drawn in whole blocks. */
    private static void open(Canvas on, int cx, int cy, int cz) {
        if (!VoxelType.isSolid(on.at(cx, cy, cz))) {
            return;
        }
        on.clear(cx, cy, cz);
        if (VoxelType.isSolid(on.at(cx, cy, cz))) {
            int top = cy;
            while (top < cy + 12 && VoxelType.isSolid(on.at(cx, top, cz))) {
                top++;
            }
            if (!VoxelType.isWater(on.at(cx, top, cz))) {
                on.set(cx, cy, cz, VoxelType.AIR);
            }
        }
    }
}
