package com.example.abyss.life;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.life.Actor.Doing;
import com.example.abyss.model.FineModel;
import com.example.abyss.render.ModelRenderer;
import com.example.abyss.world.MovingGround;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Everything that lives on the island and all that it moves: people at their work, the cars and crates on the ropes. Who there is
 * and where they go is worked out once, on a thread of its own, from the town as it stands; after that where each of them is
 * at a time is a matter of looking it up, so nothing is spent on those too far to be seen. Main thread only, but for the making.
 */
public final class Life {

    /** The furthest a person is drawn, in blocks, and up to where in the finest cubes and the next. */
    private static final float SEEN = 230;
    private static final float FINE = 13;
    private static final float MIDDLE = 40;
    /** Something this many times its own size away is a dot, and left out. */
    private static final float DOT = 260;

    /** Further down there is nobody of these. */
    private static final float DEEPEST = -1500;

    private final long seed;
    private final Stage stage = new Stage();
    private final Actor actor = new Actor();
    private final Timeline.Moment moment = new Timeline.Moment();
    /** Ground that moves; filled when it is known, and asked by the player's ticks from then on. */
    private final List<Mover> movers = new CopyOnWriteArrayList<>();
    private final Decks decks = new Decks(movers);
    private final Map<Mover, Map<FineModel, ModelRenderer.Instance>> drawn = new IdentityHashMap<>();
    private final Mover.Pose pose = new Mover.Pose();
    private volatile Made made;
    private volatile RuntimeException failed;

    /** What the thread makes. */
    private record Made(List<Person> people, Wild wild, List<String> lost) {
    }

    public Life(long seed) {
        this.seed = seed;
        Thread t = Thread.ofPlatform().name("life").daemon().priority(Thread.MIN_PRIORITY).unstarted(this::make);
        t.start();
    }

    private void make() {
        try {
            List<Mover> all = new ArrayList<>();
            Cast cast = cast(seed, all);
            Wild wild = new Wild(seed, cast.map, cast.tied);
            // The shapes of all that moves: worked out here, not in the frame that first shows them.
            Beasts.all();
            Mover.Pose at = new Mover.Pose();
            for (Mover m : all) {
                for (int t = 0; t < 3600; t += 6) {
                    m.at(t, at);
                    if (!at.gone) {
                        at.model.mesh();
                    }
                }
            }
            movers.addAll(all);
            made = new Made(List.copyOf(cast.people), wild, List.copyOf(cast.lost));
        } catch (RuntimeException e) {
            failed = e;
        }
    }

    /** Everybody of a seed's town and port, and the machines, added to {@code movers}. */
    static Cast cast(long seed, List<Mover> movers) {
        TownMap map = TownMap.of(seed);
        Walks walks = new Walks(new Walks.Blocks(seed));
        for (List<TownPlan.Street> streets : List.of(map.townStreets, map.portStreets)) {
            streets.forEach(s -> walks.street(TownMap.along(s, 3)));
        }
        map.liftPaths.forEach(walks::street);
        walks.street(map.portRoad);
        Cast cast = new Cast(map, walks, seed);
        // The ships first: the work at the jetty goes by when they come.
        Ships.launch(cast, movers, seed);
        Townsfolk.gather(cast, movers);
        cast.settle(movers);
        return cast;
    }

    /** Whether everybody is there who will be. Throws what went wrong in the making, if anything did. */
    public boolean ready() {
        if (failed != null) {
            throw new IllegalStateException("nobody lives here", failed);
        }
        return made != null;
    }

    /** What moves and can be stood on, together with some other moving ground. */
    public MovingGround ground(MovingGround other) {
        return new Decks.Both(other, decks);
    }

    public Stage stage() {
        return stage;
    }

    /** Where someone is at a time, x, y, z and which way they look, if nobody holds them up; null if there is nobody like that. */
    public double[] whereIs(String role, int which, double time) {
        for (Person p : ready() ? made.people : List.<Person>of()) {
            if (p.role.equals(role) && which-- == 0) {
                p.doings.at(time, moment);
                return new double[]{moment.x, moment.y, moment.z, moment.yaw};
            }
        }
        return null;
    }

    /** How many there are. */
    public int people() {
        return made == null ? 0 : made.people.size();
    }

    /**
     * Sets the stage for a frame.
     *
     * @param models  filled with the machines to draw
     * @param time    the time to draw at: the simulation's, which starts over every hour
     * @param age     seconds since the world was new, about: tells one hour from the next
     * @param dt      seconds since the last frame; 0 for a picture on its own
     * @param px      the player's feet
     */
    public void frame(World world, Vector3 camera, List<ModelRenderer.Instance> models, double time, double age, float dt, double px, double py, double pz) {
        stage.clear();
        models.clear();
        if (!ready() || camera.y < DEEPEST) {
            return;
        }
        // Their days are longer than the clock's hour.
        double t = Math.rint((age - time) / 3600) * 3600 + time;
        for (Mover m : movers) {
            m.past(t - time);
            pose.tilt = 0;
            m.at(time, pose);
            if (pose.gone) {
                continue;
            }
            double dx = pose.x - camera.x;
            double dy = pose.y - camera.y;
            double dz = pose.z - camera.z;
            if (dx * dx + dy * dy + dz * dz < m.reach * m.reach * DOT * DOT) {
                models.add(instance(m));
            }
        }
        for (Person p : made.people) {
            person(p, world, camera, t, dt, px, py, pz);
        }
        made.wild.frame(world, stage, camera, t, dt, px, py, pz);
    }

    private ModelRenderer.Instance instance(Mover m) {
        ModelRenderer.Instance in = drawn.computeIfAbsent(m, k -> new IdentityHashMap<>()).computeIfAbsent(pose.model, f -> new ModelRenderer.Instance(f, 0, 0, 0, 0));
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

    private void person(Person p, World world, Vector3 camera, double t, float dt, double px, double py, double pz) {
        p.doings.at(t - p.late, moment);
        float x = (float) (moment.x - camera.x);
        float z = (float) (moment.z - camera.z);
        float y = (float) (moment.y - camera.y);
        float d2 = x * x + y * y + z * z;
        if (d2 > SEEN * SEEN) {
            return;
        }
        double tx = px - moment.x;
        double tz = pz - moment.z;
        double away = Math.sqrt(tx * tx + tz * tz);
        boolean here = Math.abs(py - moment.y) < 2.5;
        if (p.waits && dt > 0) {
            // What time they lost they make up on the way, or the piles would change with nobody at them.
            p.late = Math.max(0, p.late - dt * 0.08);
            // Somebody in the way is waited for, a while.
            boolean blocked = moment.doing == Doing.WALK && here && away < 1.3 && tx * Math.cos(moment.yaw) + tz * Math.sin(moment.yaw) > 0.25 && p.held < 8;
            p.held = blocked ? p.held + dt : Math.max(0, p.held - dt * 0.5f);
            if (blocked) {
                p.late += dt;
                moment.before = Doing.WALK;
                moment.doing = Doing.STAND;
                moment.beforeStep = moment.step;
                moment.beforePace = moment.pace;
                moment.into = Math.min(1, p.held * 4);
                moment.since = p.held;
            }
        }
        float head = 0;
        if (here && away < 5 && dt > 0) {
            // They look at whoever comes close.
            double turn = Math.IEEEremainder(moment.yaw - Math.atan2(tz, tx), 2 * Math.PI);
            head = Math.abs(turn) < 1.7 ? (float) Math.clamp(turn, -1, 1) : 0;
        }
        p.head += (head - p.head) * Math.min(1, dt * 5);
        if (p.seen-- <= 0) {
            p.seen = dt > 0 ? 20 : 0;
            p.open = open(world, moment.x, moment.y, moment.z);
        }
        float d = (float) Math.sqrt(d2);
        if (d < 40 && p.waits) { // not who works a machine: they may be standing on it
            y += settled(world, moment.x, moment.y, moment.z);
        }
        actor.pose(p.look, x, y, z, moment, p.head);
        stage.add(p.figure, p.colours, d < FINE ? 0 : d < MIDDLE ? 1 : 2, actor.at, p.open, x, y + 0.9f, z, 1.6f);
    }

    /** Less under a roof. */
    private static float open(World world, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        for (int k = 2; k < 12; k++) {
            int id = world.getBlock(bx, by + k, bz);
            if (id == VoxelType.FINE.ordinal() || id > 0 && VoxelType.isSolid(id)) {
                return 0.62f;
            }
        }
        return 1;
    }

    /** How far down to go where the ground under their way was dug off. */
    private static float settled(World world, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y - 0.05);
        int bz = (int) Math.floor(z);
        for (int k = 0; k < 6; k++) {
            int id = world.getBlock(bx, by - k, bz);
            if (id != VoxelType.AIR.ordinal()) {
                return k == 0 ? 0 : (float) (by - k + 1 - y);
            }
        }
        return 0;
    }

    /** What went missing in the making: ways that weren't found. For checks. */
    public List<String> lost() {
        return made == null ? List.of() : made.lost;
    }
}
