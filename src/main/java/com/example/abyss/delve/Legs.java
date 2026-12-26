package com.example.abyss.delve;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Device;
import com.example.abyss.item.Kind;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Gets somebody from where they are to where they want to be: looks for a way on a thread of its own ({@link Wayfinder}) and takes their body along it ({@link Feet}). */
public final class Legs {

    /** One thread for all of them: a way takes tens of milliseconds, and nobody minds standing there for as long. */
    private static final ExecutorService LOOKS = Executors.newSingleThreadExecutor(r -> Thread.ofPlatform().name("delvers").daemon().priority(Thread.MIN_PRIORITY).unstarted(r));

    /** How it stands with where they were sent. */
    public enum How {NOWHERE, LOOKING, GOING, THERE, LOST}

    private final World world;
    public final Player body = new Player(0, 0, 0);
    private final PlayerInput in = new PlayerInput();
    private final Feet feet;
    private final java.util.function.ToDoubleFunction<Kind> grown;
    private final Gear gear;
    private List<Wayfinder.Line> lines = List.of();
    private CompletableFuture<Route> looks;
    private How how = How.NOWHERE;
    /** Waits until a way is found: for who runs time faster than it goes. */
    public boolean patient;

    /** What they have with them to get about with, and what they do with it in the world. */
    public interface Gear {
        /** How many of a kind they have on them just now. */
        int has(Kind k);

        /** They hang a rope of theirs over an edge, into a column of blocks; null if it can't be. */
        Device hang(Kind rope, double x, double y, double z);

        /** They are down it, and would pull it in. */
        void takes(Device d);

        /** They pour water that falls up, there. */
        Device pours(double x, double y, double z);

        /** What there is to climb anywhere, as for the player. */
        com.example.abyss.entity.Gifts.Climbs climbs();

        /** The ropes that hang there already: x, z, how high up and how far down they go. */
        List<double[]> lines();
    }

    /** @param grown how far something has grown into them */
    public Legs(World world, java.util.function.ToDoubleFunction<Kind> grown, Gear gear) {
        this.world = world;
        this.grown = grown;
        this.gear = gear;
        float sacs = (float) grown.applyAsDouble(Kind.FLOATER_SACS);
        float membrane = (float) grown.applyAsDouble(Kind.GLIDER_MEMBRANE);
        float grip = (float) grown.applyAsDouble(Kind.LIMPET_GRIP);
        float roots = (float) grown.applyAsDouble(Kind.HEARTWOOD);
        body.gifts.braced = true;
        body.gifts.sacs = sacs;
        body.gifts.membrane = membrane;
        body.gifts.grip = grip;
        body.gifts.roots = roots;
        body.gifts.climbs = gear.climbs();
        feet = new Feet(body, in, new Feet.Hands() {
            @Override
            public Device hang(Kind rope, double x, double y, double z, double fromX, double fromZ) {
                return gear.hang(rope, x, y, z);
            }

            @Override
            public void takes(Device d) {
                gear.takes(d);
            }

            @Override
            public Device pours(double x, double y, double z) {
                return gear.pours(x, y, z);
            }

            @Override
            public boolean streams(float dx, float dy, float dz, double far) {
                return false; // none is asked for as long as there is none in what they can
            }
        });
    }

    /** What they can just now: ropes come and go. */
    private Means means() {
        float sacs = body.gifts.sacs;
        boolean light = sacs >= Means.FLOATS || gear.has(Kind.UMBRELLA) > 0;
        float membrane = body.gifts.membrane;
        return new Means(light ? 999 : 4.5, true, true, body.gifts.grip >= Means.GRIPS ? body.gifts.grip : 0, body.gifts.roots >= Means.GRIPS ? body.gifts.roots : 0, sacs,
                membrane >= Means.GLIDES ? membrane : 0, true, grown.applyAsDouble(Kind.BRINE_GILLS) >= Means.DIVES, gear.has(Kind.ENDLESS_ROPE) > 0, gear.has(Kind.COIL),
                gear.has(Kind.PEG) > 0 && gear.has(Kind.HAMMER) > 0, gear.has(Kind.UPWARD_BUCKET) > 0, 0, false);
    }

    /** Whether they can go over an edge and come down on their feet far below. */
    public boolean flies() {
        Means m = means();
        return m.floats() || m.membrane() > 0 || m.rope();
    }

    /** Whether they hold an umbrella over themselves just now. */
    public boolean hangs() {
        return body.gifts.umbrella;
    }

    /** They stand somewhere now, and weren't going anywhere. */
    public void at(double x, double y, double z, double yaw) {
        body.teleport(x, y, z);
        body.yaw = (float) Math.toDegrees(yaw);
        stop();
    }

    /** Whether they set their feet down softly from now on: slower, and hardly heard. */
    public void softly(boolean so) {
        feet.softly = so;
    }

    public void stop() {
        looks = null;
        feet.stop();
        how = How.NOWHERE;
    }

    /** Sends them somewhere, to within so many blocks of it. Where they are in the middle of something that can't be left, they go on with it. */
    public void sends(double x, double y, double z, double near) {
        if (looks != null || feet.committed()) {
            return;
        }
        Ground g = Ground.round(world, body.x, body.y, body.z, 3, 2, 3);
        double fx = body.x;
        double fy = body.y;
        double fz = body.z;
        boolean stands = body.onGround;
        Means means = means();
        List<Wayfinder.Line> lines = gear.lines().stream().map(l -> new Wayfinder.Line(l[0], l[1], l[2], l[3])).toList();
        this.lines = lines;
        looks = CompletableFuture.supplyAsync(() -> Wayfinder.find(g, means, lines, fx, fy, fz, stands, x, y, z, near), LOOKS);
        how = feet.going() ? how : How.LOOKING;
    }

    public boolean looking() {
        return looks != null;
    }

    public How how() {
        return how;
    }

    /** Whether they hang on a wall or are in the air, and nobody could stop there. */
    public boolean committed() {
        return feet.committed();
    }

    /** A tick of their body. */
    public How tick(float dt, boolean hurries) {
        if (looks != null && (patient || looks.isDone())) {
            looks.handle((r, e) -> 0).join();
            Route r = looks.isCompletedExceptionally() ? null : looks.join();
            looks = null;
            if (r == null || r.steps().isEmpty()) {
                how = r != null && r.whole() ? How.THERE : How.LOST;
                feet.stop();
            } else {
                feet.take(r);
                how = How.GOING;
            }
        }
        feet.hurries = hurries;
        rope();
        if (feet.going() && waits(dt)) {
            in.clear();
        } else if (feet.going()) {
            Feet.How h = feet.tick(dt);
            if (h != Feet.How.GOING) {
                how = h == Feet.How.THERE ? How.THERE : How.LOST;
                feet.stop();
                in.clear();
            }
        } else {
            in.clear();
        }
        if (!feet.going() && !body.onGround && body.gifts.way == com.example.abyss.entity.Gifts.Way.CLING) {
            in.jump = true; // they hold on, and look for another way from there
        }
        body.gifts.umbrella = !body.onGround && body.vy < -5 && body.gifts.sacs < Means.FLOATS && gear.has(Kind.UMBRELLA) > 0;
        body.tick(world, in, dt);
        return how;
    }

    /** The wind moves them as it does everybody, and the sea. */
    public void feels(Air air) {
        body.air = air;
    }

    /**
     * Whether they would rather not leave the ground just now: whoever means to float down or glide waits for the breath to be over, and looks how long the lull lasts; nobody leaps when
     * it blows harder than they weigh.
     */
    private boolean waits(float dt) {
        Route.Step s = feet.step();
        if (body.air == null || s == null || !body.onGround || feet.committed()) {
            return false;
        }
        double takes = switch (s.way()) {
            case GLIDE -> Math.clamp(Math.sqrt(Math.pow(body.x - s.x(), 2) + Math.pow(body.y - s.y(), 2) + Math.pow(body.z - s.z(), 2)) / GLIDES, 3, LULL);
            case FLOAT -> Math.clamp((body.y - s.y()) / FLOATS_DOWN, 3, LULL);
            case LEAP, DROP, OWN_ROPE, TIE -> 2;
            default -> 0;
        };
        if (takes == 0) {
            return false;
        }
        sniffs -= dt;
        if (sniffs > 0) {
            return blows;
        }
        sniffs = 0.25f;
        float most = s.way() == Route.Way.FLOAT || s.way() == Route.Way.GLIDE ? 4 : 30;
        blows = false;
        for (double t = 0; t <= takes && !blows; t += 2) {
            for (double k = 0; k <= 1 && !blows; k += 0.5) {
                body.air.wind.at((float) (body.x + (s.x() - body.x) * k), (float) (body.y + (s.y() - body.y) * k) + 1, (float) (body.z + (s.z() - body.z) * k), body.air.time() + (float) t, wind);
                blows = Math.abs(wind[1]) > most;
            }
        }
        return blows;
    }

    /** How fast they reckon to come down through the air, and for no longer than this ahead do they look: the breath gives them no longer lull. */
    private static final double FLOATS_DOWN = 6;
    private static final double GLIDES = 9;
    private static final double LULL = 24;
    private float sniffs;
    private boolean blows;
    private final float[] wind = new float[3];

    /** Which rope they mean to take hold of, if the next step is along one. */
    private void rope() {
        Route.Step s = feet.step();
        if (s == null || s.way() != Route.Way.ROPE) {
            feet.line = null;
            return;
        }
        double least = 3;
        for (Wayfinder.Line l : lines) {
            double d = Math.hypot(l.x() - s.x(), l.z() - s.z());
            if (feet.line == null && d < least) {
                least = d;
                feet.line = l;
            }
        }
    }

    /** Whether somebody there stands or swims in water to the knees or deeper. */
    public static boolean wet(World world, double x, double y, double z) {
        return Ground.round(world, x, y, z, 0, 1, 1).water((int) Math.floor(x), (int) Math.floor(y + 0.5), (int) Math.floor(z));
    }

    /** The nearest dry ground to there, or null. */
    public static double[] bank(World world, double x, double y, double z) {
        return Ground.round(world, x, y, z, 2, 1, 1).stand(x, y, z, 24, 12);
    }

    /** Where somebody could stand about there, or null. */
    public static double[] stand(World world, double x, double y, double z) {
        return Ground.round(world, x, y, z, 1, 2, 2).stand(x, y, z, 10, 30);
    }
}
