package com.example.abyss.build;

import com.example.abyss.item.Bag;
import com.example.abyss.item.Stuff;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What a base is fitted out with: ladders, lifts, chests, shelves, lamps and banners. Like {@link Shapes} it only works out what something would be made
 * of where somebody looks; {@link Works#add} puts it there.
 */
public final class Furnish {

    /** How far a ladder can go, and how far a lift, in blocks. */
    public static final int LADDER = 16;
    public static final int LIFT = 40;
    /** The colours lamps and banners come in. */
    public static final String[] COLOURS = {"amber", "red", "green", "blue", "violet", "white", "rose", "teal"};
    public static final int[] RGB = {0xffb75a, 0xf0483a, 0x74d85a, 0x4a8cf0, 0xa868f0, 0xf2ecdc, 0xf286a8, 0x4ad8c8};
    /** Quarter blocks from the platform of a lift to what it hangs from, at the top. */
    private static final int HEADROOM = 9;
    /** As much of something as this has to be out of the rock it is put in. */
    private static final double SINKS = 0.68;
    /** Half as wide as a lift's platform, in quarter blocks. */
    private static final int WIDE = 3;

    private Furnish() {
    }

    /** Where something goes: the first free quarter cube before what is looked at, the side of that it is at, and which way is out, away from the wall or towards whoever looks. */
    public record Spot(int x, int y, int z, int nx, int ny, int nz, int fx, int fz) {

        public static Spot of(Works.Look l, double dx, double dz) {
            int fx = l.nx();
            int fz = l.nz();
            if (l.ny() != 0) {
                fx = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? -1 : 1 : 0;
                fz = fx != 0 ? 0 : dz > 0 ? -1 : 1;
            }
            return new Spot(Cubes.x(l.cube()) + l.nx(), Cubes.y(l.cube()) + l.ny(), Cubes.z(l.cube()) + l.nz(), l.nx(), l.ny(), l.nz(), fx, fz);
        }

        /** A cube so many to the side, up and out from here. */
        int x(int side, int out) {
            return x - fz * side + fx * out;
        }

        int z(int side, int out) {
            return z + fx * side + fz * out;
        }

        float yaw() {
            return (float) Math.atan2(fz, fx);
        }
    }

    /** Puts one cube there if there is room for it. Whether there was. */
    private static boolean put(Works works, Work w, Spot s, int side, int up, int out, VoxelType t) {
        int x = s.x(side, out);
        int z = s.z(side, out);
        if (!works.free(x, s.y + up, z)) {
            return false;
        }
        w.cubes.put(x, s.y + up, z, t);
        return true;
    }

    private static void middle(Work w, Spot s, double side, double up, double out) {
        w.ax = (s.x - s.fz * side + s.fx * out + 0.5) / 4;
        w.ay = (s.y + up) / 4;
        w.az = (s.z + s.fx * side + s.fz * out + 0.5) / 4;
        w.yaw = s.yaw();
    }

    /** What stands or hangs by itself; null if it can't be there, and then why. */
    public static Work at(Works works, Work.Sort sort, Spot s, int colour, String[] why) {
        Work w = new Work(sort);
        w.colour = colour;
        boolean fits = true;
        switch (sort) {
            case CHEST -> {
                if (s.ny != 1) {
                    why[0] = "A chest stands on the floor.";
                    return null;
                }
                for (int side = -2; side <= 2; side++) {
                    for (int up = 0; up < 3; up++) {
                        for (int out = -1; out <= 1; out++) {
                            boolean latch = side == 0 && up == 1 && out == 1;
                            boolean band = Math.abs(side) == 2 || up == 2 && out != 0;
                            fits &= put(works, w, s, side, up, out, latch ? IRON : band ? TIMBER : PLANK);
                        }
                    }
                }
                middle(w, s, 0, 0, 0);
                w.costs(Stuff.WOOD, 6);
                w.costs(Stuff.METAL, 1);
                w.bag = new Bag(Work.CHEST_WIDE, Work.CHEST_HIGH, true);
            }
            case SHELF -> {
                if (s.ny == -1) {
                    why[0] = "It goes on a wall, or stands on the floor.";
                    return null;
                }
                if (s.ny == 0) {
                    for (int side = -2; side <= 2; side++) {
                        for (int out = 0; out < 2; out++) {
                            fits &= put(works, w, s, side, 0, out, Math.abs(side) == 2 ? TIMBER : PLANK);
                        }
                    }
                    put(works, w, s, -1, -1, 0, TIMBER);
                    put(works, w, s, 1, -1, 0, TIMBER);
                    middle(w, s, 0, 1, 0.5);
                } else {
                    for (int side = -1; side <= 1; side++) {
                        for (int out = -1; out <= 1; out++) {
                            fits &= put(works, w, s, side, 3, out, side == 0 && out == 0 ? PLANK : TIMBER);
                            if (side == 0 && out == 0) {
                                for (int up = 0; up < 3; up++) {
                                    fits &= put(works, w, s, 0, up, 0, TIMBER);
                                }
                            }
                        }
                    }
                    middle(w, s, 0, 4, 0);
                }
                w.costs(Stuff.WOOD, 2);
            }
            case LAMP -> {
                if (s.ny == 0) {
                    fits = put(works, w, s, 0, 0, 0, IRON) && put(works, w, s, 0, 0, 1, IRON) && works.free(s.x(0, 1), s.y - 1, s.z(0, 1)) && works.free(s.x(0, 1), s.y - 2, s.z(0, 1));
                    middle(w, s, 0, -2.3, 1);
                } else if (s.ny == 1) {
                    fits = put(works, w, s, 0, 0, 0, IRON) && works.free(s.x, s.y + 1, s.z) && works.free(s.x, s.y + 2, s.z);
                    middle(w, s, 0, 1, 0);
                } else {
                    fits = put(works, w, s, 0, 0, 0, IRON) && works.free(s.x, s.y - 1, s.z) && works.free(s.x, s.y - 2, s.z);
                    middle(w, s, 0, -2.3, 0);
                }
                w.costs(Stuff.METAL, 1);
                w.costs(Stuff.FIBRE, 1);
            }
            case BANNER -> {
                int up = 0;
                if (s.ny == 1) {
                    for (up = 0; up < 13; up++) {
                        fits &= put(works, w, s, 0, up, 0, TIMBER);
                    }
                    up--;
                }
                for (int side = -3; side <= 3; side++) {
                    if (side != 0 || s.ny != 1) {
                        fits &= put(works, w, s, side, up, 0, TIMBER);
                    }
                }
                for (int k = 1; k < 7; k += 2) {
                    fits &= works.free(s.x(0, 1), s.y + up - k, s.z(0, 1));
                }
                middle(w, s, 0, up + 0.6, 0.85);
                w.costs(Stuff.FIBRE, 5);
                w.costs(Stuff.WOOD, s.ny == 1 ? 4 : 2);
            }
            default -> throw new IllegalArgumentException(sort.name());
        }
        // On uneven rock it stands a little way in; its top has to be free.
        int all = switch (sort) {
            case CHEST -> 45;
            case SHELF -> 12;
            case BANNER -> s.ny == 1 ? 19 : 7;
            default -> 0;
        };
        if (all > 0 && w.cubes.size() >= all * SINKS) {
            fits = works.free(s.x, (int) Math.floor(w.ay * 4) + (sort == Work.Sort.CHEST ? 3 : 0), s.z);
        }
        if (!fits) {
            why[0] = "There is no room for it there.";
            return null;
        }
        return w;
    }

    // ------------------------------------------------------------------ up and down

    /** How high on the upright line through a place somebody looks: where their look comes nearest to it. */
    public static double height(double px, double pz, double x, double y, double z, double dx, double dy, double dz) {
        double flat = dx * dx + dz * dz;
        double t = flat < 1e-4 ? 0 : Math.max(0, ((px - x) * dx + (pz - z) * dz) / flat);
        // Straight up or down they mean as far as it goes.
        return flat < 0.004 || t > 60 ? y + Math.signum(dy) * 60 : y + dy * t;
    }

    /** A ladder from a place up or down to a height, as far as there is room. */
    public static Work ladder(Works works, Spot s, double to, String[] why) {
        int end = (int) Math.floor(to * 4);
        int step = end >= s.y ? 1 : -1;
        int most = Math.min(Math.abs(end - s.y), LADDER * 4 - 1);
        int n = 0;
        while (n <= most && works.free(s.x(0, 0), s.y + n * step, s.z(0, 0)) && works.free(s.x(-1, 0), s.y + n * step, s.z(-1, 0))) {
            n++;
        }
        if (n < 4) {
            why[0] = "Look up or down: a ladder goes that way from there.";
            return null;
        }
        Work w = new Work(Work.Sort.LADDER);
        int low = step > 0 ? 0 : 1 - n;
        for (int up = low; up < low + n; up++) {
            put(works, w, s, -2, up, 0, TIMBER);
            put(works, w, s, 1, up, 0, TIMBER);
            if (Math.floorMod(s.y + up, 2) == 0) {
                put(works, w, s, -1, up, 0, PLANK);
                put(works, w, s, 0, up, 0, PLANK);
            }
        }
        middle(w, s, -0.5, low, 0);
        w.bx = w.ax;
        w.bz = w.az;
        w.by = w.ay + n / 4.0;
        w.costs(Stuff.WOOD, n / 4.0 * 0.75);
        w.costs(Stuff.FIBRE, n / 16.0);
        return w;
    }

    /** A platform on a rope, down from something that sticks out or hangs over, as far as there is room or as they look. */
    public static Work lift(Works works, Spot s, double to, String[] why) {
        if (s.ny == 1) {
            why[0] = "A lift hangs: begin at the side of a beam, or under one.";
            return null;
        }
        Work w = new Work(Work.Sort.LIFT);
        int off = s.ny == -1 ? 0 : WIDE + 1; // clear of the wall
        w.b0 = s.x(0, off);
        w.b1 = s.z(0, off);
        int top = s.y - HEADROOM;
        int low = top + 1;
        int least = Math.max((int) Math.floor(to * 4), s.y - LIFT * 4);
        for (int y = s.y - 1; y >= least; y--) {
            boolean clear = true;
            for (int side = -WIDE; side < WIDE && clear; side++) {
                for (int out = -WIDE; out < WIDE && clear; out++) {
                    clear = works.free(w.b0 + side, y, w.b1 + out);
                }
            }
            if (!clear) {
                break;
            }
            low = Math.min(low, y);
        }
        if (top - low < 8) {
            why[0] = "There is not enough room under it for a lift.";
            return null;
        }
        w.c0 = low;
        w.c1 = top;
        for (int out = 0; out <= off; out++) {
            if (!put(works, w, s, 0, 0, out, out == off ? IRON : TIMBER)) {
                why[0] = "There is no room for it there.";
                return null;
            }
        }
        middle(w, s, 0, 0, off);
        w.side = off;
        w.bx = s.fx;
        w.bz = s.fz;
        w.swing = w.wants = top - low;
        platform(w, w.swing, w.cubes);
        w.costs(Stuff.WOOD, 5);
        w.costs(Stuff.METAL, 2);
        w.costs(Stuff.FIBRE, (top - low) / 8.0);
        return w;
    }

    /** What a lift is made of with its platform so many quarter blocks over its lowest. */
    static Cubes lift(Work w, int at) {
        Cubes c = new Cubes();
        int y = (int) Math.round(w.ay * 4);
        int fx = (int) w.bx;
        int fz = (int) w.bz;
        for (int back = 0; back <= w.side; back++) {
            c.put(w.b0 - fx * back, y, w.b1 - fz * back, back == 0 ? IRON : TIMBER);
        }
        platform(w, at, c);
        return c;
    }

    private static void platform(Work w, int at, Cubes c) {
        int y = w.c0 + at;
        for (int a = -WIDE; a < WIDE; a++) {
            for (int b = -WIDE; b < WIDE; b++) {
                boolean edge = a == -WIDE || a == WIDE - 1;
                c.put(w.b0 + a, y, w.b1 + b, edge ? TIMBER : PLANK);
            }
        }
        for (int up = 1; up < 4; up++) { // the crank's post, in a corner
            c.put(w.b0 - WIDE, y + up, w.b1 - WIDE, TIMBER);
        }
    }

    /** Where one stands on a lift: the middle of its platform. */
    public static double[] stands(Work w) {
        return new double[]{w.b0 / 4.0, (w.c0 + w.swing + 1) / 4.0, w.b1 / 4.0};
    }

    /** Where its crank is. */
    public static double[] crank(Work w) {
        return new double[]{(w.b0 - WIDE + 0.5) / 4, (w.c0 + w.swing + 4) / 4.0, (w.b1 - WIDE + 0.5) / 4};
    }

    /** Whether somebody with their feet at a place rides on it. */
    public static boolean rides(Work w, double x, double y, double z) {
        double[] m = stands(w);
        return Math.abs(x - m[0]) < WIDE / 4.0 + 0.2 && Math.abs(z - m[2]) < WIDE / 4.0 + 0.2 && Math.abs(y - m[1]) < 0.2;
    }
}
