package com.example.abyss.delve;

import com.example.abyss.delve.Route.Step;
import com.example.abyss.delve.Route.Way;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Looks for a way through the world with what somebody has ({@link Means}): on foot, over gaps, off edges, on walls, on a rope, in water and through the air. It knows of
 * nothing they couldn't do with their own body, which is the player's, and what it says is only what they mean to do: {@link Feet} does it. Takes tens of milliseconds and
 * is for a thread of its own.
 */
final class Wayfinder {

    /** A rope or a ladder that hangs there already. */
    record Line(double x, double z, double top, double bottom) {
    }

    /** At most so many places are looked at. */
    private static final int MOST = 26000;
    /** How far one can jump, from the middle of one block to that of another, and with a run. */
    private static final int LEAPS = 4;
    /** How far down a rope is let, or somebody lets themselves float, in blocks. */
    private static final int DEEP = 220;
    /** How long a glide is at most, in blocks along the ground. */
    private static final int GLIDES = 170;
    private static final int[][] SIDES = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    private final Ground g;
    private final Means m;
    private final List<Line> lines;
    private final int gx;
    private final int gz;
    private final double goalY;
    private final double near;
    private final Map<Long, Node> nodes = new HashMap<>();
    private final PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.all, b.all));

    /** Standing somewhere (side -1), on a wall (0 to 3), or in water (4). */
    private static final class Node {
        final int x;
        final int q;
        final int z;
        final int side;
        double cost = Double.MAX_VALUE;
        double all;
        Node from;
        Way way;
        boolean done;

        Node(int x, int q, int z, int side) {
            this.x = x;
            this.q = q;
            this.z = z;
            this.side = side;
        }
    }

    private static final int WET = 4;

    private Wayfinder(Ground g, Means m, List<Line> lines, double toX, double toY, double toZ, double near) {
        this.g = g;
        this.m = m;
        this.lines = lines;
        this.near = near;
        gx = (int) Math.floor(toX);
        gz = (int) Math.floor(toZ);
        goalY = toY;
    }

    /**
     * The way from one place to another.
     *
     * @param stands whether there is ground under them, and not a wall they hang on or nothing at all
     * @param near   how near to it is there, in blocks
     * @return null if there is no ground under where they start; a way that isn't {@link Route#whole} if it can't be had
     */
    static Route find(Ground g, Means m, List<Line> lines, double x, double y, double z, boolean stands, double toX, double toY, double toZ, double near) {
        return new Wayfinder(g, m, lines, toX, toY, toZ, near).search(x, y, z, stands);
    }

    private Route search(double x, double y, double z, boolean stands) {
        Node start = start(x, y, z, stands);
        if (start == null) {
            return falling(x, y, z);
        }
        start.cost = 0;
        start.all = left(start);
        open.add(start);
        Node best = start;
        double least = left(start);
        int looked = 0;
        while (!open.isEmpty() && looked < MOST) {
            Node n = open.poll();
            if (n.done) {
                continue;
            }
            n.done = true;
            looked++;
            double l = left(n);
            if ((n.side < 0 || n.side == WET && m.dives()) && l < least) {
                least = l;
                best = n;
            }
            if ((n.side < 0 || n.side == WET && m.dives()) && there(n)) {
                return route(n, true, x, y, z);
            }
            on(n);
        }
        return route(best, false, x, y, z);
    }

    /** There is nothing under them: wherever they can come down whole, or null. */
    private Route falling(double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int q = (int) Math.floor(y * 4);
        if (m.membrane() > 0) {
            Node n = node(bx, q, bz, -1);
            n.cost = 0;
            glides(n);
            Node best = null;
            for (Node o : open) {
                if (best == null || o.cost + left(o) < best.cost + left(best)) {
                    best = o;
                }
            }
            if (best != null) {
                return route(best, there(best), x, y, z);
            }
        }
        int f = g.floor(bx, bz, q, q - DEEP * 4);
        return f == Ground.NONE || !m.floats() && (q - f) / 4.0 > m.drop() + 2 ? null
                : new Route(List.of(new Step(m.floats() ? Way.FLOAT : Way.DROP, bx + 0.5, f / 4.0, bz + 0.5, 0, 0)), false, 1);
    }

    private boolean there(Node n) {
        return Math.hypot(n.x - gx, n.z - gz) <= near && Math.abs(n.q / 4.0 - goalY) <= Math.max(1.6, near * 0.6);
    }

    /** About how many seconds it still is at best. */
    private double left(Node n) {
        double dx = n.x - gx;
        double dz = n.z - gz;
        double dy = goalY - n.q / 4.0;
        return Math.hypot(dx, dz) / 4.6 + (dy > 0 ? dy * 0.4 : -dy * 0.12);
    }

    private Node start(double x, double y, double z, boolean stands) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int q = (int) Math.round(y * 4);
        if (g.water(bx, (int) Math.floor(y + 0.4), bz) && !stands(bx, bz, q)) {
            return node(bx, (int) Math.floor(y) * 4, bz, WET);
        }
        if (!stands && m.clings()) {
            // On a wall: from there.
            for (int side = 0; side < 4; side++) {
                for (int k = 0; k < 5; k++) {
                    int up = k % 2 == 0 ? k / 2 : -(k + 1) / 2;
                    if (holds(bx, q + up, bz, side)) {
                        return node(bx, q + up, bz, side);
                    }
                }
            }
        }
        // Where they are, or right beside it: they may stand on the rim of a block with nothing under its middle.
        double least = 9;
        Node best = null;
        int over = stands ? 5 : 0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int f = g.floor(bx + i, bz + j, q + over, q - (stands ? 6 : 16));
                double d = Math.hypot(bx + i + 0.5 - x, bz + j + 0.5 - z) + Math.abs(f - q) * 0.1;
                if (f != Ground.NONE && d < least && (stands || i == 0 && j == 0)) {
                    least = d;
                    best = node(bx + i, f, bz + j, -1);
                }
            }
        }
        return best;
    }

    private boolean stands(int x, int z, int q) {
        int f = g.floor(x, z, q + 3, q - 3);
        return f != Ground.NONE && !deep(x, f >> 2, z);
    }

    /** Whether water there would lift them off their feet. */
    private boolean deep(int x, int y, int z) {
        return m.swims() && g.water(x, y, z) && g.water(x, y + 1, z);
    }

    private Node node(int x, int q, int z, int side) {
        long key = ((long) x & 0xFFFFF) << 44 | ((long) z & 0xFFFFF) << 24 | ((long) q & 0x1FFFFF) << 3 | side + 1;
        return nodes.computeIfAbsent(key, k -> new Node(x, q, z, side));
    }

    private void to(Node from, int x, int q, int z, int side, Way way, double seconds) {
        Node n = node(x, q, z, side);
        double cost = from.cost + seconds;
        if (n.done || cost >= n.cost) {
            return;
        }
        n.cost = cost;
        n.from = from;
        n.way = way;
        n.all = cost + left(n);
        open.remove(n);
        open.add(n);
    }

    // ------------------------------------------------------------------ what comes next

    private void on(Node n) {
        if (n.side == WET) {
            swims(n);
            return;
        }
        if (n.side >= 0) {
            clings(n);
            return;
        }
        boolean[] walks = new boolean[4];
        boolean edge = false;
        for (int s = 0; s < 4; s++) {
            int x = n.x + SIDES[s][0];
            int z = n.z + SIDES[s][1];
            int f = g.floor(x, z, n.q + 4, n.q - 4);
            if (f != Ground.NONE && g.clear(n.x, n.z, n.q, f + Ground.TALL) && g.clear(x, z, f, Math.max(f, n.q) + Ground.TALL)) {
                walks[s] = walks(n, x, f, z, 1);
                continue;
            }
            if (!g.clear(x, z, n.q - 1, n.q + Ground.TALL)) {
                if (m.clings()) {
                    grips(n, s);
                }
                if (m.through() > 0) {
                    streams(n, s);
                }
                continue;
            }
            edge = true;
            over(n, s);
        }
        for (int s = 0; s < 4; s++) {
            int t = s + 1 & 3;
            if (walks[s] && walks[t]) {
                int x = n.x + SIDES[s][0] + SIDES[t][0];
                int z = n.z + SIDES[s][1] + SIDES[t][1];
                int f = g.floor(x, z, n.q + 3, n.q - 3);
                if (f != Ground.NONE) {
                    walks(n, x, f, z, 1.42);
                }
            }
        }
        if (edge && m.membrane() > 0 && ((n.x * 7 + n.z * 13 & 7) == 0 || n.from == null)) {
            glides(n);
        }
        if (m.swims()) {
            for (int[] s : SIDES) {
                int y = Math.floorDiv(n.q, 4);
                for (int k = 0; k >= -1; k--) {
                    if (g.water(n.x + s[0], y + k, n.z + s[1]) && g.clear(n.x + s[0], n.z + s[1], n.q, n.q + Ground.TALL)) {
                        to(n, n.x + s[0], (y + k) * 4, n.z + s[1], WET, Way.SWIM, 1.5);
                        break;
                    }
                }
            }
        }
        for (Line l : lines) {
            if (Math.abs(l.x - n.x - 0.5) > 1.6 || Math.abs(l.z - n.z - 0.5) > 1.6) {
                continue;
            }
            double y = n.q / 4.0;
            if (y > l.bottom - 1.2 && y < l.top + 1.4) {
                rides(n, l, y);
            }
        }
        if (m.column() && !g.clear(n.x, n.z, n.q, n.q + 40)) {
            return;
        }
        if (m.column()) {
            rises(n);
        }
    }

    private boolean walks(Node n, int x, int f, int z, double far) {
        int y = Math.floorDiv(f, 4);
        if (g.burns(x, y, z) || deep(x, y, z)) {
            return false;
        }
        double cost = far / 4.4 + Math.abs(f - n.q) * 0.03;
        if (g.water(x, y, z)) {
            cost *= 1.7;
        }
        // Nobody goes along the very edge who has room.
        for (int[] s : SIDES) {
            if (g.clear(x + s[0], z + s[1], f - 16, f + 2)) {
                cost += 0.35;
                break;
            }
        }
        to(n, x, f, z, -1, Way.WALK, cost);
        return true;
    }

    /** Beyond the edge on one side: across, down, or down with something. */
    private void over(Node n, int s) {
        int dx = SIDES[s][0];
        int dz = SIDES[s][1];
        if (m.leaps()) {
            for (int far = 2; far <= (m.runs() ? LEAPS : 2); far++) {
                int x = n.x + dx * far;
                int z = n.z + dz * far;
                if (!g.clear(n.x + dx * (far - 1), n.z + dz * (far - 1), n.q - 1, n.q + Ground.TALL + 5)) {
                    break;
                }
                int f = g.floor(x, z, n.q + 2, n.q - 10);
                if (f != Ground.NONE && g.clear(x, z, f, n.q + Ground.TALL + 4) && !g.burns(x, f >> 2, z)) {
                    if (g.clear(n.x, n.z, n.q, n.q + Ground.TALL + 5)) {
                        // There has to be somewhere to come down on, not only a point.
                        boolean room = far < 4 || g.floor(x + dx, z + dz, f + 4, f - 4) != Ground.NONE;
                        if (room) {
                            to(n, x, f, z, -1, Way.LEAP, 1 + far * 0.35);
                        }
                    }
                    break;
                }
            }
        }
        int x = n.x + dx;
        int z = n.z + dz;
        int f = g.floor(x, z, n.q - 1, n.q - DEEP * 4);
        boolean ground = f != Ground.NONE && !g.burns(x, f >> 2, z) && g.clear(x, z, f, n.q + Ground.TALL);
        double deep = (n.q - f) / 4.0;
        if (ground && deep <= m.drop() && (deep <= 4.5 || m.floats())) {
            if (deep <= 4.5) {
                to(n, x, f, z, -1, Way.DROP, 0.8 + deep * 0.35);
            } else {
                to(n, x, f, z, -1, Way.FLOAT, 1.5 + deep / 6);
            }
        }
        int water = n.q - 1;
        if (m.swims()) {
            // Into deep water one can fall from further up.
            for (int y = n.q - 1 >> 2; y > (n.q >> 2) - 12; y--) {
                if (g.water(x, y, z)) {
                    if (g.water(x, y - 1, z) && g.water(x, y - 2, z)) {
                        to(n, x, y * 4, z, WET, Way.DROP, 1.5 + (n.q / 4.0 - y) * 0.3);
                    }
                    break;
                }
                if (!g.clear(x, z, y * 4, y * 4 + 4)) {
                    break;
                }
            }
        }
        if (m.clings() && deepens(n, x, z)) {
            // Over the edge and down the face of it, with their back to the drop.
            int side = s + 2 & 3;
            int q = n.q - 6;
            if (holds(x, q, z, side)) {
                to(n, x, q, z, side, Way.CLING, 1.6);
            }
        }
        if (ground && deep > 4.5 && deep < DEEP && (n.x * 5 + n.z * 11 & 3) == 0) {
            if (m.rope()) {
                to(n, x, f, z, -1, Way.OWN_ROPE, 5 + deep / 5);
            } else if (m.coils() > 0 && deep < 34 && (m.drives() || wood(n))) {
                to(n, x, f, z, -1, Way.TIE, 40 + deep / 4);
            }
        }
    }

    private boolean deepens(Node n, int x, int z) {
        return g.clear(x, z, n.q - 8, n.q + Ground.TALL);
    }

    private boolean wood(Node n) {
        for (int[] s : SIDES) {
            if (g.wall(n.x, n.z, s[0], s[1], n.q + 2, n.q + 4, true)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ on a wall

    /** Whether hands find something on one side of a column, with the feet that high. */
    private boolean holds(int x, int q, int z, int side) {
        int[] s = SIDES[side];
        boolean wood = m.grip() <= 0;
        for (int up = 2; up <= 5; up++) {
            if (g.wall(x, z, s[0], s[1], q + up, q + up + 1, wood)) {
                return g.clear(x, z, q, q + Ground.TALL);
            }
        }
        return false;
    }

    private double climbs() {
        return 1 / (2.1 * (0.4 + 0.6 * Math.max(m.grip(), m.roots())));
    }

    private void grips(Node n, int side) {
        if (g.clear(n.x, n.z, n.q, n.q + Ground.TALL + 4) && holds(n.x, n.q + 4, n.z, side)) {
            to(n, n.x, n.q + 4, n.z, side, Way.CLING, 1.2);
        }
    }

    private void clings(Node n) {
        double block = climbs() * 1.25;
        int[] s = SIDES[n.side];
        // Up over it.
        int f = g.floor(n.x + s[0], n.z + s[1], n.q + 7, n.q - 2);
        if (f != Ground.NONE && g.clear(n.x, n.z, n.q, Math.max(n.q, f) + Ground.TALL) && !g.burns(n.x + s[0], f >> 2, n.z + s[1])) {
            to(n, n.x + s[0], f, n.z + s[1], -1, Way.MOUNT, 0.9);
        }
        int under = g.floor(n.x, n.z, n.q, n.q - 14);
        if (under != Ground.NONE && !g.burns(n.x, under >> 2, n.z)) {
            to(n, n.x, under, n.z, -1, Way.LET_GO, 0.6 + (n.q - under) * 0.05);
        } else if (under == Ground.NONE && m.floats()) {
            under = g.floor(n.x, n.z, n.q, n.q - DEEP * 4);
            if (under != Ground.NONE && !g.burns(n.x, under >> 2, n.z)) {
                to(n, n.x, under, n.z, -1, Way.FLOAT, 1 + (n.q - under) / 24.0);
            }
        }
        if (holds(n.x, n.q + 4, n.z, n.side)) {
            to(n, n.x, n.q + 4, n.z, n.side, Way.CLING, block);
        }
        if (holds(n.x, n.q - 4, n.z, n.side)) {
            to(n, n.x, n.q - 4, n.z, n.side, Way.CLING, block);
        }
        for (int t = 1; t < 4; t += 2) {
            int[] a = SIDES[n.side + t & 3];
            if (holds(n.x + a[0], n.q, n.z + a[1], n.side)) {
                to(n, n.x + a[0], n.q, n.z + a[1], n.side, Way.CLING, block * 1.3);
            } else if (holds(n.x, n.q, n.z, n.side + t & 3)) {
                to(n, n.x, n.q, n.z, n.side + t & 3, Way.CLING, block); // round into a corner
            }
        }
    }

    // ------------------------------------------------------------------ in water

    private void swims(Node n) {
        int y = n.q >> 2;
        boolean top = !g.water(n.x, y + 1, n.z);
        for (int[] s : SIDES) {
            int x = n.x + s[0];
            int z = n.z + s[1];
            if (g.water(x, y, z) && g.clear(x, z, y * 4, y * 4 + 4) && (g.water(x, y + 1, z) || g.clear(x, z, y * 4 + 4, y * 4 + 8))) {
                to(n, x, y * 4, z, WET, Way.SWIM, 0.45);
            } else if (top) {
                int f = g.floor(x, z, y * 4 + 5, y * 4 - 2);
                if (f != Ground.NONE && !g.burns(x, f >> 2, z) && !deep(x, f >> 2, z)) {
                    to(n, x, f, z, -1, Way.WALK, 1);
                }
            }
        }
        int f = g.floor(n.x, n.z, n.q + 3, n.q - 3);
        if (f != Ground.NONE && !g.water(n.x, y + 1, n.z)) {
            to(n, n.x, f, n.z, -1, Way.WALK, 0.5);
        }
        if (g.water(n.x, y + 1, n.z)) {
            to(n, n.x, y * 4 + 4, n.z, WET, Way.SWIM, 0.35);
        }
        if (m.dives() && g.water(n.x, y - 1, n.z)) {
            to(n, n.x, y * 4 - 4, n.z, WET, Way.SWIM, 0.35);
        }
    }

    // ------------------------------------------------------------------ with things

    private void rides(Node n, Line l, double y) {
        int lx = (int) Math.floor(l.x);
        int lz = (int) Math.floor(l.z);
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int x = lx + i;
                int z = lz + j;
                // Off it at the top, and at the bottom.
                int up = g.floor(x, z, (int) (l.top * 4) + 3, (int) (l.top * 4) - 5);
                if (up != Ground.NONE && up / 4.0 > y + 2) {
                    to(n, x, up, z, -1, Way.ROPE, 1.5 + (up / 4.0 - y) / 2.7);
                }
                int down = g.floor(x, z, (int) (l.bottom * 4) + 4, (int) (l.bottom * 4) - 10);
                if (down != Ground.NONE && down / 4.0 < y - 2) {
                    to(n, x, down, z, -1, Way.ROPE, 1.5 + (y - down / 4.0) / 6);
                }
            }
        }
    }

    /** Up in water that falls up, and off it onto whatever ledge is by it: the bucket stays below, so it is a last way out. */
    private void rises(Node n) {
        int y = n.q >> 2;
        for (int up = 4; up < 44; up++) {
            if (!g.clear(n.x, n.z, (y + up) * 4, (y + up) * 4 + 4)) {
                return;
            }
            for (int[] s : SIDES) {
                int f = g.floor(n.x + s[0] * 2, n.z + s[1] * 2, (y + up) * 4 + 3, (y + up) * 4);
                if (f != Ground.NONE && g.clear(n.x + s[0], n.z + s[1], f - 4, f + Ground.TALL)) {
                    to(n, n.x + s[0] * 2, f, n.z + s[1] * 2, -1, Way.COLUMN, 70 + up / 5.0);
                }
            }
        }
    }

    private void streams(Node n, int s) {
        int dx = SIDES[s][0];
        int dz = SIDES[s][1];
        for (int far = 2; far <= m.through(); far++) {
            int x = n.x + dx * far;
            int z = n.z + dz * far;
            if (!g.known(x, n.q >> 2, z)) {
                return;
            }
            int f = g.floor(x, z, n.q, n.q - 8);
            if (f != Ground.NONE && g.clear(x, z, f, n.q + Ground.TALL)) {
                to(n, x, f, z, -1, Way.SWARM, 4);
                return;
            }
        }
    }

    /** What can be reached through the air from an edge: where a straight line down comes to a floor. */
    private void glides(Node n) {
        double x = n.x + 0.5;
        double y = n.q / 4.0 + 0.6;
        double z = n.z + 0.5;
        double at = Math.atan2(gz - n.z, gx - n.x);
        for (int k = 0; k < 14; k++) {
            double a = at + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * 0.42;
            line(n, x, y, z, a, flattest());
            line(n, x, y, z, a, flattest() * 1.3);
            line(n, x, y, z, a, flattest() * 1.9);
        }
        // And straight to where they want to be.
        double far = Math.hypot(gx - n.x, gz - n.z);
        double down = (y - goalY) / Math.max(1, far);
        if (far > 8 && down > flattest() && down < 2.6) {
            line(n, x, y, z, at, down);
        }
    }

    /** How little one goes down on a membrane for every block on, and a little to spare. */
    private double flattest() {
        return Glide.flattest(m.membrane(), m.sacs() > 0) + 0.08;
    }

    private void line(Node n, double x, double y, double z, double a, double slope) {
        double c = Math.cos(a);
        double s = Math.sin(a);
        int px = n.x;
        int pz = n.z;
        double most = GLIDES * m.membrane();
        for (double t = 1; t < most; t += 0.75) {
            // Out from the edge first, and then down.
            double h = y - Math.max(0, t - 2.5) * slope;
            int bx = (int) Math.floor(x + c * t);
            int bz = (int) Math.floor(z + s * t);
            int q = (int) Math.floor(h * 4);
            if (!g.known(bx, q >> 2, bz)) {
                return;
            }
            if (!g.clear(bx, bz, q, q + Ground.TALL)) {
                if (t < 7) {
                    return;
                }
                int f = g.floor(bx, bz, q, q - 8);
                if (f == Ground.NONE) {
                    f = g.floor(px, pz, q + 4, q - 14);
                    bx = px;
                    bz = pz;
                }
                if (f == Ground.NONE || g.burns(bx, f >> 2, bz)) {
                    return;
                }
                // It takes a few steps to come to a stand.
                int bx2 = (int) Math.floor(bx + 0.5 + c * 2);
                int bz2 = (int) Math.floor(bz + 0.5 + s * 2);
                if (g.floor(bx2, bz2, f + 12, f - 8) == Ground.NONE && g.clear(bx2, bz2, f, f + 4)) {
                    return;
                }
                to(n, bx, f, bz, -1, Way.GLIDE, 3 + t / 10);
                return;
            }
            px = bx;
            pz = bz;
        }
    }

    // ------------------------------------------------------------------ what comes of it

    private Route route(Node end, boolean whole, double x, double y, double z) {
        List<Step> all = new ArrayList<>();
        for (Node n = end; n.from != null; n = n.from) {
            int[] s = n.side >= 0 && n.side < WET ? SIDES[n.side] : new int[2];
            all.add(new Step(n.way, n.x + 0.5, n.q / 4.0, n.z + 0.5, s[0], s[1]));
        }
        Collections.reverse(all);
        return new Route(straight(all, x, y, z), whole, end.cost);
    }

    /** Leaves out the steps between which one can go straight. */
    private List<Step> straight(List<Step> all, double x, double y, double z) {
        List<Step> out = new ArrayList<>();
        double px = x;
        double py = y;
        double pz = z;
        for (int i = 0; i < all.size(); i++) {
            Step s = all.get(i);
            if (s.way() == Way.WALK) {
                int far = i;
                // A step before something else is taken as it is: from there they jump.
                for (int k = i + 1; k < all.size() && k < i + 14 && all.get(k).way() == Way.WALK; k++) {
                    if (level(px, py, pz, all.get(k))) {
                        far = k;
                    } else if (k > far + 3) {
                        break;
                    }
                }
                i = far;
                s = all.get(i);
            }
            out.add(s);
            px = s.x();
            py = s.y();
            pz = s.z();
        }
        return out;
    }

    /** Whether one can walk straight there. */
    private boolean level(double x, double y, double z, Step to) {
        double d = Math.hypot(to.x() - x, to.z() - z);
        int q = (int) Math.round(y * 4);
        int n = (int) Math.ceil(d / 0.3);
        for (int k = 1; k <= n; k++) {
            double t = (double) k / n;
            double px = x + (to.x() - x) * t;
            double pz = z + (to.z() - z) * t;
            q = g.under(px, pz, q);
            if (q == Ground.NONE || g.burns((int) Math.floor(px), q >> 2, (int) Math.floor(pz)) || g.water((int) Math.floor(px), (q >> 2) + 1, (int) Math.floor(pz))) {
                return false;
            }
        }
        return Math.abs(q - to.y() * 4) < 3;
    }
}
