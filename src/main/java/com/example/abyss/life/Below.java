package com.example.abyss.life;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.light.Lights;
import com.example.abyss.model.FineModel;
import com.example.abyss.render.ModelRenderer;
import com.example.abyss.world.MovingGround;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.gen.places.Nearby;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.world.water.OceaniaSea;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What is in the shelters and abandoned places below that isn't of blocks: the works that still go, by the breath and the tide and the time alone, and those who
 * died there. Main thread only.
 */
public final class Below {

    /** The furthest the dead are drawn, in blocks, and up to where in the finest cubes and the next. */
    private static final float SEEN = 150;
    private static final float FINE = 13;
    private static final float MIDDLE = 40;
    /** Something this many times its own size away is a dot, and left out. */
    private static final float DOT = 260;

    /** Works out what is near on a thread of its own. */
    public final Nearby near;
    /** What hangs in the doors that lead somewhere else. */
    public final Curtains curtains = new Curtains();
    private final Bones bones = new Bones();
    private final Affine[] joints = Stream.generate(Affine::new).limit(Beasts.joints(false)).toArray(Affine[]::new);
    /** Whether somebody still keeps a place: its flames burn, and what they feed is fed. */
    public Predicate<Place> lives = p -> true;
    private final Actor actor = new Actor();
    private final Mover.Pose pose = new Mover.Pose();
    private final List<Mover> movers = new CopyOnWriteArrayList<>();
    private final Map<Place, List<Work>> works = new IdentityHashMap<>();
    private final Map<Mover, ModelRenderer.Instance> drawn = new IdentityHashMap<>();
    /** The places these are of. */
    private List<Place> all = List.of();
    /** How open the sky is over each of the dead that was in view, by their own number. */
    private final Map<Long, Float> open = new HashMap<>();

    public Below(long seed) {
        near = new Nearby(seed);
    }

    /** The world is put away. */
    public void close() {
        near.close();
    }

    /** What moves and can be stood on or is in the way, together with some other moving ground. */
    public MovingGround ground(MovingGround other) {
        return new Decks.Both(other, new Decks(movers, new Clock(), 1));
    }

    /** They are here now, this fast, in blocks a second: what is near is looked up as they go. */
    public void at(double x, double y, double z, double speed) {
        near.at(x, y, z, speed);
        curtains.at(x, y, z);
        List<Place> now = near.all();
        if (now == all) {
            return;
        }
        all = now;
        curtains.of(now);
        works.keySet().retainAll(now);
        List<Mover> moving = new ArrayList<>();
        for (Place p : now) {
            for (Work w : works.computeIfAbsent(p, Below::works)) {
                moving.add(w);
            }
        }
        movers.removeIf(m -> !moving.contains(m));
        for (Mover m : moving) {
            if (!movers.contains(m)) {
                movers.add(m);
            }
        }
        drawn.keySet().retainAll(moving);
        open.clear();
    }

    /** Whether all is there that there is round where they are: for pictures. */
    public boolean ready() {
        return near.settled() && all == near.all() & bones.ready();
    }

    /** Somebody pulls the handle in a place: its bell rings, however far off that is. */
    public void ring(Place p, double seconds) {
        for (Work w : works.getOrDefault(p, List.of())) {
            if (w instanceof Bell b && b.pulled) {
                b.rung = seconds;
            }
        }
    }

    /** Says which flames burn near by in what is kept. */
    public void lights(Lights to) {
        curtains.lights(to);
        for (Place p : all) {
            for (Place.Lit l : lives.test(p) ? p.lit : List.<Place.Lit>of()) {
                float strong = (float) Math.min(1, l.far() / 24); // a small flame in a small room
                to.still(l, l.x(), l.y(), l.z(), strong, 0.7f * strong, 0.4f * strong, (float) l.far(), l.far() / 2, p); // whatever is lit in there burns
            }
        }
    }

    // ------------------------------------------------------------------ drawing it

    /**
     * Adds all of it to a frame.
     *
     * @param models filled with what moves
     * @param time   the simulation's time to draw at
     */
    public void frame(World world, Vector3 camera, Stage stage, List<ModelRenderer.Instance> models, double time) {
        for (Mover m : movers) {
            pose.tilt = 0;
            m.at(time, pose);
            double dx = pose.x - camera.x;
            double dy = pose.y - camera.y;
            double dz = pose.z - camera.z;
            if (dx * dx + dy * dy + dz * dz < m.reach * m.reach * DOT * DOT) {
                models.add(instance(m));
            }
        }
        curtains.frame(world, camera, models, time);
        if (!bones.ready()) {
            return;
        }
        for (Place p : all) {
            for (Place.Moving m : p.moving) {
                if (m.what() == Place.Works.MULE && lives.test(p)) {
                    mule(world, camera, stage, m, time);
                }
            }
            for (Place.Dead d : p.dead) {
                dead(world, camera, stage, p, d);
            }
        }
    }

    /** The mule in its stall: it eats, looks up, and shifts from leg to leg. */
    private void mule(World world, Vector3 camera, Stage stage, Place.Moving m, double time) {
        float x = (float) (m.x() - camera.x);
        float y = (float) (m.y() - camera.y);
        float z = (float) (m.z() - camera.z);
        float away = (float) Math.sqrt(x * x + y * y + z * z);
        if (away > SEEN) {
            return;
        }
        double eats = Math.clamp(3 * Math.sin(time * 0.11) + 1, 0, 1);
        Beasts.pose(Beasts.mule(), joints, x, y, z, (float) m.facing(), 0, 0, (float) (0.75 * eats * eats * (3 - 2 * eats)), (float) time, 0);
        stage.add(Beasts.mule().figure(), Beasts.mule().figure().colours(), away < FINE ? 0 : away < MIDDLE ? 1 : 2, joints, Life.open(world, m.x(), m.y() + 1, m.z()), x, y + 1, z, 2);
    }

    private ModelRenderer.Instance instance(Mover m) {
        ModelRenderer.Instance in = drawn.computeIfAbsent(m, k -> new ModelRenderer.Instance(pose.model, 0, 0, 0, 0));
        in.x = pose.x;
        in.y = pose.y;
        in.z = pose.z;
        in.yaw = (float) Math.toDegrees(pose.yaw);
        in.tilt = (float) Math.toDegrees(pose.tilt);
        in.pivotX = m.pivotX;
        in.pivotY = m.pivotY;
        in.pivotZ = m.pivotZ;
        return in;
    }

    /** How far up one of the dead lies now: the ground under them may have been dug away. */
    public static double lies(World world, Place.Dead d) {
        return d.y() + Life.settled(world, d.x(), d.y() + 0.02, d.z());
    }

    private void dead(World world, Vector3 camera, Stage stage, Place p, Place.Dead d) {
        float x = (float) (d.x() - camera.x);
        float y = (float) (d.y() - camera.y);
        float z = (float) (d.z() - camera.z);
        float away = (float) Math.sqrt(x * x + y * y + z * z);
        if (away > SEEN) {
            return;
        }
        if (away < MIDDLE) {
            y = (float) (lies(world, d) - camera.y);
        }
        Float sky = open.get(d.hash());
        if (sky == null) {
            sky = Life.open(world, d.x(), d.y(), d.z());
            if (known(world, d, 0) && known(world, d, 11)) {
                open.put(d.hash(), sky);
            }
        }
        Bones.Body b = bones.of(p, d);
        actor.lie(b.look(), x, y, z, (float) d.facing(), d.pose(), (d.hash() >>> 20 & 255) / 255f, (d.hash() >>> 28 & 255) / 255f);
        stage.add(b.figure(), b.colours(), away < FINE ? 0 : away < MIDDLE ? 1 : 2, actor.at, sky, x, y + 0.3f, z, 1.6f);
    }

    /** Whether the ground so far over one of the dead is there yet. */
    private static boolean known(World world, Place.Dead d, int up) {
        return world.getBlock((int) Math.floor(d.x()), (int) Math.floor(d.y()) + up, (int) Math.floor(d.z())) != World.UNLOADED;
    }

    // ------------------------------------------------------------------ what moves

    /** Something that moves in a place. */
    private abstract static class Work extends Mover {
        final Place.Moving of;
        final FineModel model;

        Work(Place.Moving of, FineModel model, float pivotX, float pivotY, float pivotZ) {
            super(model, pivotX, pivotY, pivotZ);
            this.of = of;
            this.model = model;
        }

        @Override
        void at(double seconds, Pose out) {
            out.x = of.x();
            out.y = of.y();
            out.z = of.z();
            // A frame's right is a quarter turn back from where its front looks.
            out.yaw = of.facing() - Math.PI / 2;
            out.model = model;
            out.gone = false;
        }
    }

    private static List<Work> works(Place p) {
        boolean tide = p.moving.stream().anyMatch(m -> m.what() == Place.Works.TIDE_HAMMER);
        List<Work> out = new ArrayList<>();
        for (Place.Moving m : p.moving) {
            switch (m.what()) {
                case WIND_DOOR -> out.add(new Disc(m));
                case TIDE_HAMMER -> out.add(new Hammer(m));
                case BELL -> out.add(new Bell(m, !tide));
                case PULL, HIDE, DEEP, MULE -> {
                }
            }
        }
        return out;
    }

    /**
     * The Wind Door: a disc of stone on an upright axis that is a little off its middle, so that the wind has more of it to push on one side. Going in, it
     * pushes that side back into the wall, and shut; coming out, it pushes it open.
     */
    static final class Disc extends Work {

        /** How far it swings, in radians, and how many seconds after the wind has turned it begins to and is there. */
        private static final double OPEN = 1.35;
        private static final double SHUTS = 0.5 * Breath.PERIOD + 1.5;
        private static final double SHUT = SHUTS + 9;
        private static final double OPENS = 1.5;
        private static final double OPENED = OPENS + 7;
        /** Cubes across, and where its axis is: half a block off. */
        private static final int WIDE = 16;

        Disc(Place.Moving of) {
            super(of, stone(), WIDE / 2f + 2, WIDE / 2f, 2);
        }

        /** How far open it is, 0 to 1. */
        static double open(double seconds) {
            double s = Breath.phase((float) seconds) * Breath.PERIOD;
            if (s < OPENED) {
                return heavy((s - OPENS) / (OPENED - OPENS));
            }
            return 1 - heavy((s - SHUTS) / (SHUT - SHUTS));
        }

        /** Slow to begin with, and then it can't be stopped. */
        private static double heavy(double t) {
            t = Math.clamp(t, 0, 1);
            return t * t * (1.6 - 0.6 * t);
        }

        @Override
        void at(double seconds, Pose out) {
            super.at(seconds, out);
            out.yaw -= OPEN * open(seconds);
        }

        private static FineModel stone() {
            FineModel.Builder b = FineModel.builderInCubes("wind door", WIDE, WIDE, 4);
            for (int y = 0; y < WIDE; y++) {
                for (int x = 0; x < WIDE; x++) {
                    double u = x + 0.5 - WIDE / 2.0;
                    double v = y + 0.5 - WIDE / 2.0;
                    double r = Math.hypot(u, v);
                    if (r > WIDE / 2.0) {
                        continue;
                    }
                    int h = x * 7 + y * 13 + x * y;
                    // The sign of those who made it: a ring, its hole off the middle, towards the core.
                    double eye = Math.hypot(u, v + 2.6);
                    VoxelType stone = eye < 1.5 ? BASALT : eye < 2.7 ? OCHRE : r > 6.9 && h % 9 != 0 ? WINDSTONE : SANDSTONE;
                    b.box(x, y, 1, x + 1, y + 1, 3, stone);
                    if (r > 6.9 && h % 5 != 0) {
                        b.box(x, y, 0, x + 1, y + 1, 1, WINDSTONE).box(x, y, 3, x + 1, y + 1, 4, WINDSTONE);
                    }
                }
            }
            int axis = WIDE / 2 + 2;
            return b.box(axis - 1, 0, 0, axis + 1, 2, 4, IRON).box(axis - 1, WIDE - 2, 0, axis + 1, WIDE, 4, IRON).build();
        }
    }

    /** A float in a shaft that is open to the sea, with a mast on it, and a hammer for its head. */
    static final class Hammer extends Work {

        private static final int WIDE = 9;

        Hammer(Place.Moving of) {
            super(of, wood((int) Math.round(of.size() * 4)), WIDE / 2f, 2, WIDE / 2f);
        }

        @Override
        void at(double seconds, Pose out) {
            super.at(seconds, out);
            out.y = of.y() + OceaniaSea.tide((float) seconds) + 0.05 * Math.sin(seconds * 1.1);
            out.yaw += 0.12 * Math.sin(seconds * 0.23);
        }

        private static FineModel wood(int high) {
            FineModel.Builder b = FineModel.builderInCubes("tide hammer", WIDE, high + 2, WIDE);
            for (int z = 0; z < WIDE; z++) {
                for (int x = 0; x < WIDE; x++) {
                    double r = Math.hypot(x - WIDE / 2, z - WIDE / 2);
                    if (r < 4.5) {
                        VoxelType stave = (x * 3 + z) % 4 == 0 ? TIMBER : DEADWOOD;
                        b.box(x, 0, z, x + 1, 3, z + 1, r > 3.4 ? stave : PLANK);
                        if (r > 3.4) {
                            b.box(x, 1, z, x + 1, 2, z + 1, IRON);
                        }
                    }
                }
            }
            int m = WIDE / 2;
            for (int k = 0; k < 4; k++) {
                int dx = k == 0 ? 1 : k == 1 ? -1 : 0;
                int dz = k == 2 ? 1 : k == 3 ? -1 : 0;
                b.box(m + dx, 3, m + dz, m + dx + 1, 5, m + dz + 1, TIMBER); // what holds the mast at its foot
            }
            return b.box(m, 3, m, m + 1, high, m + 1, WOOD).box(m - 1, high - 1, m - 1, m + 2, high + 1, m + 2, IRON).box(m, high + 1, m, m + 1, high + 2, m + 1, IRON).build();
        }
    }

    /** A bell: the tide's, which the hammer meets once in every breath, or one that somebody rings from far off. */
    static final class Bell extends Work {

        /** The clock starts over after so many seconds; a bell that was rung is still after so many. */
        private static final double HOUR = 3600;
        private static final double STILL = 60;

        /** Whether a hand rings it, by a line. */
        final boolean pulled;
        /** When one last did, in the simulation's time. */
        double rung = Double.NaN;

        Bell(Place.Moving of, boolean pulled) {
            super(of, bronze((int) Math.round(of.size() * 8)), Math.round(of.size() * 8) / 2f, high((int) Math.round(of.size() * 8)), Math.round(of.size() * 8) / 2f);
            this.pulled = pulled;
        }

        private static int high(int wide) {
            return Math.round(wide * 0.8f);
        }

        @Override
        void at(double seconds, Pose out) {
            super.at(seconds, out);
            // The sea is highest shortly after the eruption: see OceaniaSea.
            double since = pulled ? (seconds - rung + HOUR) % HOUR : ((Breath.phase((float) seconds) - 0.08) % 1 + 1) % 1 * Breath.PERIOD;
            if (pulled && since > STILL && since < HOUR - STILL) {
                rung = Double.NaN; // or it would ring once more when the clock comes round
            }
            double much = Double.isNaN(since) ? 0 : pulled ? 0.55 * Math.exp(-since / 5) : 0.3 * Math.exp(-since / 14);
            out.tilt = much < 0.004 ? 0 : much * Math.sin(2 * Math.PI * since / (pulled ? 1.3 : 2.2));
        }

        private static FineModel bronze(int wide) {
            int high = high(wide);
            FineModel.Builder b = FineModel.builderInCubes("bell", wide, high, wide);
            for (int y = 0; y < high; y++) {
                double up = (y + 0.5) / high;
                // Wide at the lip, straight, and round at the top.
                double r = wide / 2.0 * (up < 0.2 ? 1 : up < 0.75 ? 0.86 - 0.2 * up : 0.66 * Math.sqrt(Math.max(0.3, 1 - Math.pow((up - 0.75) / 0.25, 2))));
                for (int z = 0; z < wide; z++) {
                    for (int x = 0; x < wide; x++) {
                        double q = Math.hypot(x + 0.5 - wide / 2.0, z + 0.5 - wide / 2.0);
                        if (q < r && (q > r - 1.3 || up > 0.8)) {
                            b.box(x, y, z, x + 1, y + 1, z + 1, wide > 5 && y == high / 2 ? IRON : OCHRE);
                        }
                    }
                }
            }
            return b.build();
        }
    }
}
