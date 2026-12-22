package com.example.abyss.life;

import com.example.abyss.model.FineModel;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What people work: the cars on the lifts' ropes, the bars of the capstans they walk round, and the crates on the long rope
 * between town and port. Each is where the time says ({@link Mover}), and its load changes when whoever loads it does so.
 */
final class Machines {

    private Machines() {
    }

    /** What lies in a car. */
    enum Load {NONE, GOODS, FINDS}

    /** Says what is in a car, by the lift's own time ({@link Lift#at}). */
    interface Loads {
        Load at(int car, double time);
    }

    // ------------------------------------------------------------------ the lifts' cars

    /** Cubes a car is long and wide, and from its bottom up to the rope. */
    private static final int LONG = 16;
    private static final int WIDE = 12;
    private static final int TALL = Math.round(Lift.HANG * 4) + 2;

    static final class Car extends Mover {
        private final Lift lift;
        private final int car;
        private final double yaw;
        private final Loads loads;
        private final FineModel[] models = new FineModel[Load.values().length];

        Car(Lift lift, int car, Loads loads) {
            super(car(Load.NONE, false), LONG / 2f, 1, WIDE / 2f);
            this.lift = lift;
            this.car = car;
            this.loads = loads;
            yaw = Math.atan2(lift.dirZ, lift.dirX);
            for (Load l : Load.values()) {
                models[l.ordinal()] = car(l, car == 1);
            }
        }

        @Override
        void at(double seconds, Pose out) {
            double s = lift.along(car, seconds);
            float side = Lift.side(car);
            out.x = lift.x(s, side);
            out.y = lift.rope(s) - Lift.HANG;
            out.z = lift.z(s, side);
            out.yaw = yaw;
            out.model = models[loads.at(car, lift.at(seconds)).ordinal()];
            out.gone = false;
        }
    }

    /** A floor, a post at each corner, a rail down each side, open at the ends, and four ropes up to the grip. The load is on the outer side. */
    private static FineModel car(Load load, boolean flip) {
        FineModel.Builder b = FineModel.builderInCubes("lift car", LONG, TALL, WIDE);
        b.box(0, 0, 0, LONG, 1, WIDE, PLANK);
        b.box(0, 0, 0, LONG, 1, 1, TIMBER).box(0, 0, WIDE - 1, LONG, 1, WIDE, TIMBER);
        for (int x = 3; x < LONG; x += 5) {
            b.box(x, 0, 1, x + 1, 1, WIDE - 1, DEADWOOD);
        }
        int post = 10;
        for (int k = 0; k < 4; k++) {
            int x = (k & 1) == 0 ? 0 : LONG - 1;
            int z = k < 2 ? 0 : WIDE - 1;
            b.box(x, 1, z, x + 1, post, z + 1, TIMBER);
            line(b, x, post, z, LONG / 2, TALL - 2, WIDE / 2, DEADWOOD);
        }
        for (int z : new int[]{0, WIDE - 1}) {
            b.box(0, 4, z, LONG, 5, z + 1, TIMBER);
            b.box(0, 2, z, LONG, 3, z + 1, PLANK);
            b.box(LONG / 2, 1, z, LONG / 2 + 1, 5, z + 1, TIMBER);
        }
        b.box(LONG / 2 - 1, TALL - 3, WIDE / 2 - 1, LONG / 2 + 1, TALL, WIDE / 2 + 1, IRON);
        b.box(0, post - 1, flip ? 0 : WIDE - 1, 1, post, flip ? 1 : WIDE, LAMP);
        int z = flip ? 1 : WIDE - 6;
        if (load == Load.GOODS) {
            crate(b, 2, 1, z, 5);
            b.box(8, 1, z + 1, 13, 4, z + 4, CANVAS).box(9, 4, z + 1, 12, 5, z + 4, CANVAS).box(8, 2, z + 1, 13, 3, z + 4, THATCH);
        } else if (load == Load.FINDS) {
            finds(b, 6, 1, z);
        }
        return b.build();
    }

    static void crate(FineModel.Builder b, int x, int y, int z, int size) {
        b.box(x, y, z, x + size, y + size, z + size, TIMBER);
        b.box(x + 1, y, z + 1, x + size - 1, y + size, z + size - 1, PLANK);
        b.box(x + 1, y + 1, z, x + size - 1, y + size - 1, z + size, PLANK);
        b.box(x, y + 1, z + 1, x + size, y + size - 1, z + size - 1, PLANK);
    }

    /** A crate without its lid, straw in it, and what came up out of the pit. */
    static void finds(FineModel.Builder b, int x, int y, int z) {
        crate(b, x, y, z, 5);
        b.box(x + 1, y + 3, z + 1, x + 4, y + 5, z + 4, AIR).box(x + 1, y + 3, z + 1, x + 4, y + 4, z + 4, THATCH);
        b.box(x + 1, y + 4, z + 2, x + 2, y + 6, z + 3, CRYSTAL).box(x + 3, y + 4, z + 1, x + 4, y + 5, z + 2, LAMP).box(x + 3, y + 4, z + 3, x + 4, y + 6, z + 4, GOLD);
    }

    /** A row of cubes from one to another. */
    static void line(FineModel.Builder b, int x0, int y0, int z0, int x1, int y1, int z1, VoxelType type) {
        int n = Math.max(Math.abs(x1 - x0), Math.max(Math.abs(y1 - y0), Math.abs(z1 - z0)));
        for (int i = 0; i <= n; i++) {
            int x = Math.round(x0 + (x1 - x0) * i / (float) n);
            int y = Math.round(y0 + (y1 - y0) * i / (float) n);
            int z = Math.round(z0 + (z1 - z0) * i / (float) n);
            b.box(x, y, z, x + 1, y + 1, z + 1, type);
        }
    }

    // ------------------------------------------------------------------ what waits on a platform

    /** A crate that waits somewhere at some times. */
    static final class Waiting extends Mover {
        /** What is there at a time, by whatever clock its owner goes by. */
        interface What {
            Load at(double seconds);
        }

        private static final FineModel GOODS_CRATE = waiting(Load.GOODS);
        private static final FineModel FINDS_CRATE = waiting(Load.FINDS);
        private final double x;
        private final double y;
        private final double z;
        private final double yaw;
        private final What what;

        Waiting(double x, double y, double z, double yaw, What what) {
            super(GOODS_CRATE, 2.5f, 0, 2.5f);
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.what = what;
        }

        private static FineModel waiting(Load load) {
            FineModel.Builder b = FineModel.builderInCubes("crate", 5, 7, 5);
            if (load == Load.FINDS) {
                finds(b, 0, 0, 0);
            } else {
                crate(b, 0, 0, 0, 5);
            }
            return b.build();
        }

        @Override
        void at(double seconds, Pose out) {
            Load now = what.at(seconds);
            out.x = x;
            out.y = y;
            out.z = z;
            out.yaw = yaw;
            out.model = now == Load.FINDS ? FINDS_CRATE : GOODS_CRATE;
            out.gone = now == Load.NONE;
        }
    }

    // ------------------------------------------------------------------ the bars

    /** How far round something has turned, in radians. */
    interface Turning {
        double at(double seconds);
    }

    /** Two bars through a post at chest height. */
    static final class Bars extends Mover {
        private final double x;
        private final double y;
        private final double z;
        private final Turning turning;
        private final FineModel model;

        Bars(double x, double y, double z, float reach, Turning turning) {
            this(bars(Math.round(reach * 4)), x, y, z, turning);
        }

        private Bars(FineModel m, double x, double y, double z, Turning turning) {
            super(m, m.sizeX / 2f, 0, m.sizeZ / 2f);
            model = m;
            this.x = x;
            this.y = y;
            this.z = z;
            this.turning = turning;
        }

        private static FineModel bars(int n) {
            FineModel.Builder b = FineModel.builderInCubes("bars", 2 * n + 1, 6, 2 * n + 1);
            b.box(0, 4, n, 2 * n + 1, 5, n + 1, WOOD).box(n, 4, 0, n + 1, 5, 2 * n + 1, WOOD);
            b.box(n - 1, 3, n - 1, n + 2, 6, n + 2, IRON);
            return b.build();
        }

        @Override
        void at(double seconds, Pose out) {
            out.x = x;
            out.y = y;
            out.z = z;
            out.yaw = turning.at(seconds);
            out.model = model;
            out.gone = false;
        }
    }

    // ------------------------------------------------------------------ the crates on the long rope

    /** From the rope down to a crate's bottom, in cubes: low enough to be loaded by hand in the stations. */
    private static final int DROP = 19;

    static final class RopeCrate extends Mover {
        private static final FineModel FULL = hanging(true);
        private static final FineModel EMPTY = hanging(false);
        private final TownMap.Rope rope;
        private final int crate;
        private final double[] at = new double[5];

        RopeCrate(TownMap.Rope rope, int crate) {
            super(FULL, 4.5f, DROP, 4.5f);
            this.rope = rope;
            this.crate = crate;
        }

        private static FineModel hanging(boolean full) {
            int n = 9;
            FineModel.Builder b = FineModel.builderInCubes("rope crate", n, DROP + 1, n);
            b.box(1, 0, 1, n - 1, 5, n - 1, PLANK);
            b.box(2, 1, 2, n - 2, 5, n - 2, AIR);
            for (int k = 0; k < 4; k++) {
                int x = (k & 1) == 0 ? 0 : n - 1;
                int z = k < 2 ? 0 : n - 1;
                b.box(Math.min(x, n - 2), 0, Math.min(z, n - 2), Math.min(x, n - 2) + 2, 5, Math.min(z, n - 2) + 2, TIMBER);
                line(b, x, 5, z, n / 2, DROP - 1, n / 2, DEADWOOD);
            }
            if (full) {
                b.box(2, 1, 2, n - 2, 5, n - 2, CANVAS).box(3, 5, 2, n - 3, 6, n - 2, CANVAS).box(2, 5, 4, 4, 7, n - 2, CLOTH).box(5, 5, 2, 7, 6, 5, PLANK);
            }
            b.box(n / 2 - 1, DROP - 1, n / 2, n / 2 + 2, DROP + 1, n / 2 + 1, IRON);
            return b.build();
        }

        @Override
        void at(double seconds, Pose out) {
            rope.at(crate, seconds, at);
            out.x = at[0];
            out.y = at[1];
            out.z = at[2];
            out.yaw = at[3];
            out.model = at[4] > 0 ? FULL : EMPTY;
            out.gone = false;
        }
    }

    // ------------------------------------------------------------------ carts

    /** A cart someone pulls: it follows its puller, who is where a timeline says. */
    static final class Cart extends Mover {
        private static final FineModel MODEL = cart();
        private final Timeline puller;
        private final double offset;
        private final Timeline.Moment m = new Timeline.Moment();

        Cart(Timeline puller, double offset) {
            super(MODEL, 14, 0, 6.5f);
            this.puller = puller;
            this.offset = offset;
        }

        private static FineModel cart() {
            // Shafts to the front (+x), two wheels, sacks and a crate.
            FineModel.Builder b = FineModel.builderInCubes("cart", 22, 11, 13);
            b.box(3, 4, 2, 15, 5, 11, PLANK).box(3, 5, 2, 15, 7, 3, PLANK).box(3, 5, 10, 15, 7, 11, PLANK).box(3, 5, 2, 4, 7, 11, PLANK);
            b.box(14, 4, 3, 22, 5, 4, TIMBER).box(14, 4, 9, 22, 5, 10, TIMBER).box(20, 4, 3, 21, 5, 10, TIMBER);
            for (int z : new int[]{1, 11}) {
                for (int y = 0; y < 8; y++) {
                    for (int x = 5; x < 13; x++) {
                        double d = Math.hypot(x - 8.5, y - 3.5);
                        if (d < 4.2 && (d > 2.9 || x == 8 || y == 3 || d < 1)) {
                            b.box(x, y, z, x + 1, y + 1, z + 1, d > 2.9 ? TIMBER : WOOD);
                        }
                    }
                }
            }
            b.box(8, 3, 1, 9, 4, 12, IRON);
            crate(b, 5, 5, 3, 4);
            b.box(5, 5, 7, 9, 8, 10, CANVAS).box(10, 5, 3, 14, 8, 6, CANVAS).box(10, 5, 6, 14, 7, 10, CANVAS).box(10, 8, 4, 13, 9, 6, CLOTH);
            return b.build();
        }

        @Override
        void at(double seconds, Pose out) {
            puller.at(seconds + offset, m);
            // The pivot is between the shafts, where the puller walks.
            out.x = m.x - 0.3 * Math.cos(m.yaw);
            out.z = m.z - 0.3 * Math.sin(m.yaw);
            out.y = m.y;
            out.yaw = m.yaw;
            out.model = MODEL;
            out.gone = false;
        }
    }
}
