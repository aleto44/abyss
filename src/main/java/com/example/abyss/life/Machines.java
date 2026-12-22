package com.example.abyss.life;

import com.example.abyss.life.Look.Held;
import com.example.abyss.model.FineModel;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Map;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What people work: the cars on the lifts' ropes, the bars of the capstans they walk round, the crates on the long rope
 * between town and port, carts, and the long saw of the timber yard. Each is where the time says ({@link Mover}), and its load changes when whoever loads it does so.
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

    /** Says what is in a crate that stands at a station, some seconds after it came: goods, 0 to 2, and 4 more with boards. */
    interface Handling {
        int at(double since);
    }

    static final class RopeCrate extends Mover {
        private static final int BOARDS = 4;
        private static final FineModel[] MODELS = new FineModel[BOARDS + 3];

        static {
            for (int k = 0; k < MODELS.length; k++) {
                MODELS[k] = k == 3 ? MODELS[0] : hanging(k % BOARDS, k >= BOARDS);
            }
        }

        private final TownMap.Rope rope;
        private final int crate;
        private final Handling town;
        private final Handling port;
        private final double[] at = new double[4];

        RopeCrate(TownMap.Rope rope, int crate, Handling town, Handling port) {
            super(MODELS[0], 4.5f, DROP, 4.5f);
            this.rope = rope;
            this.crate = crate;
            this.town = town;
            this.port = port;
        }

        private static FineModel hanging(int goods, boolean boards) {
            int n = 9;
            FineModel.Builder b = FineModel.builderInCubes("rope crate", n, DROP + 1, n);
            // Low sides, to reach over.
            b.box(1, 0, 1, n - 1, 3, n - 1, PLANK);
            b.box(2, 1, 2, n - 2, 3, n - 2, AIR);
            for (int k = 0; k < 4; k++) {
                int x = (k & 1) == 0 ? 0 : n - 1;
                int z = k < 2 ? 0 : n - 1;
                b.box(Math.min(x, n - 2), 0, Math.min(z, n - 2), Math.min(x, n - 2) + 2, 4, Math.min(z, n - 2) + 2, TIMBER);
                line(b, x, 4, z, n / 2, DROP - 1, n / 2, DEADWOOD);
            }
            if (goods > 0) {
                crate(b, 2, 1, 2, 4);
            }
            if (goods > 1) {
                b.box(6, 1, 2, 7, 3, 7, CANVAS).box(2, 1, 6, 7, 4, 7, CANVAS).box(3, 5, 2, 7, 7, 6, CANVAS).box(4, 5, 2, 5, 7, 6, THATCH);
            }
            if (boards) {
                // On end, for they are longer than it is.
                b.box(3, 1, 3, 6, 11, 4, PLANK).box(3, 1, 4, 6, 10, 5, DEADWOOD).box(3, 1, 5, 6, 11, 6, PLANK).box(2, 6, 2, 7, 7, 3, THATCH);
            }
            b.box(n / 2 - 1, DROP - 1, n / 2, n / 2 + 2, DROP + 1, n / 2 + 1, IRON);
            return b.build();
        }

        @Override
        void at(double seconds, Pose out) {
            TownMap.Rope.Leg leg = rope.at(crate, seconds, at);
            double since = seconds - Math.floor(seconds / rope.every()) * rope.every();
            out.x = at[0];
            out.y = at[1];
            out.z = at[2];
            out.yaw = at[3];
            out.model = MODELS[switch (leg) {
                case UP -> 2;
                case DOWN -> BOARDS;
                case AT_TOWN -> town.at(since);
                case AT_PORT -> port.at(since);
            }];
            out.gone = false;
        }
    }

    // ------------------------------------------------------------------ the long saw

    /** The saw that two pull up and down between them, one on the log and one under it. */
    static final class PitSaw extends Mover {
        /** Seconds from one spell of work to the next, and how long each is: a whole number of strokes. */
        static final double SPELL = 60;
        static final double WORK = 46;
        private final FineModel model;
        private final double x;
        private final double y;
        private final double z;
        private final double yaw;

        /** @param y the feet of the one below; {@code over} those of the other, in blocks above that */
        PitSaw(double x, double y, double z, double yaw, double over) {
            this(saw((int) Math.round((over + (Actor.OVER - Actor.UNDER) * Look.UNIT) * 4)), x, y, z, yaw);
        }

        private PitSaw(FineModel m, double x, double y, double z, double yaw) {
            super(m, 1, 0.5f, 1.5f);
            model = m;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
        }

        private static FineModel saw(int tall) {
            FineModel.Builder b = FineModel.builderInCubes("pit saw", 2, tall + 1, 3);
            b.box(0, 1, 1, 2, tall, 2, IRON).box(0, 0, 0, 1, 1, 3, WOOD).box(0, tall, 0, 1, tall + 1, 3, WOOD);
            return b.build();
        }

        @Override
        void at(double seconds, Pose out) {
            double u = seconds % SPELL;
            out.x = x;
            out.y = y + (Actor.UNDER + (u < WORK ? Actor.STROKE * Math.sin(u * Actor.SAWING) : 0)) * Look.UNIT;
            out.z = z;
            out.yaw = yaw;
            out.model = model;
            out.gone = false;
        }
    }

    /** Something that lies where it is. */
    static final class Still extends Mover {
        private final FineModel model;
        private final double x;
        private final double y;
        private final double z;
        private final double yaw;

        Still(FineModel model, double x, double y, double z, double yaw) {
            super(model, model.sizeX / 2f, 0, model.sizeZ / 2f);
            this.model = model;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
        }

        /** Logs in a heap, some with their ends cut fresh. */
        static FineModel logs(int across, int rows) {
            FineModel.Builder b = FineModel.builderInCubes("logs", 22, rows * 3 + 1, across * 4);
            for (int row = 0; row < rows; row++) {
                for (int k = 0; k < across - row; k++) {
                    log(b, (k * 5 + row * 3) % 3, 20 + (k * 7 + row) % 3, row * 3, k * 4 + row * 2);
                }
            }
            return b.build();
        }

        @Override
        void at(double seconds, Pose out) {
            out.x = x;
            out.y = y;
            out.z = z;
            out.yaw = yaw;
            out.model = model;
            out.gone = false;
        }
    }

    /** A log along x, four cubes thick without its corners. */
    private static void log(FineModel.Builder b, int x0, int x1, int y, int z) {
        b.box(x0, y, z + 1, x1, y + 4, z + 3, WOOD).box(x0, y + 1, z, x1, y + 3, z + 4, WOOD);
        b.box(x0, y + 1, z + 1, x0 + 1, y + 3, z + 3, PLANK).box(x1 - 1, y + 1, z + 1, x1, y + 3, z + 3, PLANK);
    }

    // ------------------------------------------------------------------ carts

    /**
     * A cart someone pulls ({@link Carter}): it is where a timeline says that its puller's place is, between the shafts and behind
     * the bar across their ends. What the timeline has them hold is what lies in it.
     */
    static final class Cart extends Mover {
        /** Where along the model the puller stands: the bar is as far ahead as their hands. */
        private static final float PULLER = 21.5f - 1.8f;
        /** Blocks from there back to the wheels. */
        private static final double AXLE = (PULLER - 8) / 4;
        private static final Map<Held, FineModel> LOADED = new EnumMap<>(Held.class);
        private static final FineModel EMPTY = cart(null);

        static {
            for (Held h : new Held[]{Held.SACK, Held.LOG, Held.BOARDS}) {
                LOADED.put(h, cart(h));
            }
        }

        private final Timeline line;
        private final double offset;
        private final Timeline.Moment m = new Timeline.Moment();
        /** Which way it points and how it tips with the ground, every {@value #EACH} seconds of its line. */
        private static final double EACH = 0.25;
        private final float[] yaws;
        private final float[] tilts;

        Cart(Timeline line, double offset, Walks walks) {
            super(EMPTY, PULLER, 0, 5);
            this.line = line;
            this.offset = offset;
            int n = (int) Math.ceil(line.length / EACH) + 1;
            yaws = new float[n];
            tilts = new float[n];
            // The wheels go where the puller went before them; where they turn it on the spot, there is only which way they face.
            ArrayDeque<double[]> trail = new ArrayDeque<>();
            double x = Double.NaN;
            double z = 0;
            double faces = 0;
            for (int k = 0; k < n; k++) {
                line.at(Math.min(k * EACH, line.length - 1e-3), m);
                boolean stands = Math.hypot(m.x - x, m.z - z) < 1e-4;
                if (Double.isNaN(x) || stands && Math.abs(m.yaw - faces) > 1e-4) {
                    trail.clear();
                    trail.addFirst(new double[]{m.x - Math.cos(m.yaw) * AXLE * 1.1, m.z - Math.sin(m.yaw) * AXLE * 1.1});
                }
                if (!stands || trail.size() == 1) {
                    trail.addFirst(new double[]{m.x, m.z});
                }
                x = m.x;
                z = m.z;
                faces = m.yaw;
                double yaw = behind(trail, x, z);
                yaws[k] = (float) (k == 0 ? yaw : yaws[k - 1] + Math.IEEEremainder(yaw - yaws[k - 1], 2 * Math.PI));
                tilts[k] = tilt(x, m.y, z, yaw, walks);
            }
        }

        /** The way from where the trail was an axle's distance off to its end. */
        private static double behind(ArrayDeque<double[]> trail, double x, double z) {
            double[] near = trail.getFirst();
            for (double[] p : trail) {
                double d = Math.hypot(p[0] - x, p[1] - z);
                if (d >= AXLE) {
                    double before = Math.hypot(near[0] - x, near[1] - z);
                    double t = (AXLE - before) / Math.max(1e-6, d - before);
                    near = new double[]{near[0] + (p[0] - near[0]) * t, near[1] + (p[1] - near[1]) * t};
                    while (trail.getLast() != p) {
                        trail.removeLast();
                    }
                    break;
                }
                near = p;
            }
            return Math.atan2(z - near[1], x - near[0]);
        }

        /** From the puller's feet to the ground under the wheels. */
        private static float tilt(double x, double y, double z, double yaw, Walks walks) {
            double cos = Math.cos(yaw);
            double sin = Math.sin(yaw);
            double sum = 0;
            int n = 0;
            for (double side : new double[]{-0.9, 0, 0.9}) {
                // Along the ground from one to the other: on steps it may be a good way up or down.
                double g = y;
                for (int k = 1; k <= 8 && !Double.isNaN(g); k++) {
                    double back = AXLE * k / 8;
                    g = walks.ground(x - cos * back - sin * side, g, z - sin * back + cos * side);
                }
                if (!Double.isNaN(g)) {
                    sum += g - y;
                    n++;
                }
            }
            return n == 0 ? 0 : (float) -Math.atan2(Math.clamp(sum / n, -2.5, 2.5), AXLE);
        }

        /** Which way it points at a time of its line: whoever pulls it does too, with both hands on the bar. */
        double yaw(double when) {
            return between(yaws, when);
        }

        private double between(float[] of, double when) {
            double k = (when % line.length + line.length) % line.length / EACH;
            int i = Math.min((int) k, of.length - 2);
            return of[i] + (of[i + 1] - of[i]) * Math.min(1, k - i);
        }

        private static FineModel cart(Held load) {
            // Long shafts to the front (+x) with a bar across, two wheels, and what it carries.
            FineModel.Builder b = FineModel.builderInCubes("cart", 26, 13, 10);
            b.box(2, 4, 2, 14, 5, 8, PLANK).box(2, 5, 2, 14, 7, 3, PLANK).box(2, 5, 7, 14, 7, 8, PLANK).box(2, 5, 2, 3, 7, 8, PLANK);
            b.box(9, 3, 2, 22, 4, 3, TIMBER).box(9, 3, 7, 22, 4, 8, TIMBER).box(21, 3, 2, 22, 4, 8, TIMBER);
            for (int z : new int[]{1, 8}) {
                for (int y = 0; y < 8; y++) {
                    for (int x = 4; x < 12; x++) {
                        double d = Math.hypot(x - 7.5, y - 3.5);
                        if (d < 4.2 && (d > 2.9 || x == 7 || y == 3 || d < 1)) {
                            b.box(x, y, z, x + 1, y + 1, z + 1, d > 2.9 ? TIMBER : WOOD);
                        }
                    }
                }
            }
            b.box(7, 3, 1, 8, 4, 9, IRON);
            if (load == Held.SACK) {
                crate(b, 4, 5, 3, 4);
                b.box(9, 5, 3, 13, 8, 5, CANVAS).box(9, 5, 5, 13, 7, 7, CANVAS).box(9, 8, 3, 12, 9, 5, CLOTH).box(5, 9, 4, 8, 11, 7, CANVAS);
            } else if (load == Held.LOG) {
                // Too thick to lie between the sides.
                log(b, 0, 15, 7, 2);
                log(b, 1, 16, 7, 5);
                b.box(8, 10, 2, 9, 11, 8, THATCH);
            } else if (load == Held.BOARDS) {
                for (int k = 0; k < 5; k++) {
                    b.box(3 + k % 2, 5 + k, 3, 15 + k % 2, 6 + k, 7, k % 2 == 0 ? PLANK : DEADWOOD);
                }
            }
            return b.build();
        }

        @Override
        void at(double seconds, Pose out) {
            line.at(seconds + offset, m);
            out.x = m.x;
            out.z = m.z;
            out.y = m.y;
            out.yaw = between(yaws, seconds + offset);
            out.tilt = between(tilts, seconds + offset);
            out.model = m.held == null ? EMPTY : LOADED.get(m.held);
            out.gone = false;
        }
    }
}
