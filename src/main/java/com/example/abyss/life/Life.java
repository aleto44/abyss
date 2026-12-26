package com.example.abyss.life;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.build.Furnish;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Actor.Doing;
import com.example.abyss.model.FineModel;
import com.example.abyss.render.ModelRenderer;
import com.example.abyss.world.MovingGround;
import com.example.abyss.light.Lights;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Kept;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.voxel.VoxelType;

import java.nio.BufferUnderflowException;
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

    /** The furthest a person is drawn, in blocks. */
    private static final float SEEN = 230;
    /** Something this many times its own size away is a dot, and left out. */
    private static final float DOT = 260;

    /** Further down there is nobody of these. */
    private static final float DEEPEST = -1500;
    /** Faster than anybody goes, in blocks a second; and how much nearer somebody too far off to be drawn may have come before it is looked again where they are. */
    private static final double FASTEST = 12;
    private static final double LOOKED = 6;

    private final long seed;
    private final Stage stage = new Stage();
    private final Actor actor = new Actor();
    private final Timeline.Moment moment = new Timeline.Moment();
    /** Ground that moves; filled when it is known, and asked by the player's ticks from then on. */
    private final List<Mover> movers = new CopyOnWriteArrayList<>();
    private final Clock clock = new Clock();
    private final Decks decks = new Decks(movers, clock, 0);
    private Day day;
    private TownLamps lamps;
    private final Map<Mover, Map<FineModel, ModelRenderer.Instance>> drawn = new IdentityHashMap<>();
    private final Mover.Pose pose = new Mover.Pose();
    /** Tells whoever listens what all of it sounds like. */
    public final Din din = new Din();
    private volatile Made made;
    private volatile RuntimeException failed;

    /** What the thread makes. */
    private record Made(List<Person> people, Wild wild, List<String> lost, Piles piles, TownMap map, Map<TownMap.Building, List<TownLamps.Up>> up, Map<TownMap.Flame, double[]> rounds, Doors doors) {
    }

    private Folk folk;

    /** Of a world that isn't there yet: {@link #livesBy} tells what day it goes by. */
    public Life(long seed) {
        this(seed, new Day());
    }

    /** @param day what hour it is, for all who go by that */
    public Life(long seed, Day day) {
        this.seed = seed;
        this.day = day;
        Thread t = Thread.ofPlatform().name("life").daemon().priority(Thread.MIN_PRIORITY).unstarted(this::make);
        t.start();
    }

    /** Those who were made before there was a world to live in go by its day from now on. */
    public void livesBy(Day day) {
        this.day = day;
    }

    private void make() {
        try {
            List<Mover> all = new ArrayList<>();
            Cast cast = cast(seed, all, clock);
            Wild wild = new Wild(seed, cast.map, cast.tied);
            // The shapes of all that moves: worked out here, not in the frame that first shows them.
            Beasts.all();
            Things.all();
            Fittings.all(Furnish.RGB);
            Leader.all();
            Relic.all();
            Helmet.all();
            Mover.Pose at = new Mover.Pose();
            for (Mover m : all) {
                for (int t = 0; t < Clock.DAY; t += 6) {
                    m.now(t, at);
                    if (!at.gone) {
                        at.model.mesh();
                    }
                }
            }
            movers.addAll(all);
            Doors doors = new Doors(cast.map);
            for (Doors.Door d : doors.all()) {
                d.now(0, at);
                at.model.mesh();
            }
            movers.addAll(doors.all());
            List<Person> people = List.copyOf(cast.people);
            made = new Made(people, wild, List.copyOf(cast.lost), new Piles(people, cast.acts, all), cast.map, cast.up, cast.rounds, doors);
        } catch (RuntimeException e) {
            failed = e;
        }
    }

    /** Everybody of a seed's town and port, and the machines, added to {@code movers}. */
    static Cast cast(long seed, List<Mover> movers, Clock clock) {
        return cast(seed, movers, clock, Kept.here());
    }

    /** @param files where the ways they go are kept for the next time */
    static Cast cast(long seed, List<Mover> movers, Clock clock, Kept files) {
        TownMap map = TownMap.of(seed);
        if (!files.on()) {
            return cast(map, new Walks(new Walks.Blocks(seed)), seed, movers, clock);
        }
        KeptWalks told = KeptWalks.told(seed, files);
        if (told != null) {
            try {
                return cast(map, told, seed, movers, clock);
            } catch (KeptWalks.Other | BufferUnderflowException e) {
                movers.clear(); // they have other ways to go than the last time
            }
        }
        KeptWalks walks = new KeptWalks(seed);
        Cast cast = cast(map, walks, seed, movers, clock);
        walks.keep(files);
        return cast;
    }

    private static Cast cast(TownMap map, Walks walks, long seed, List<Mover> movers, Clock clock) {
        walks.round(map);
        for (List<TownPlan.Street> streets : List.of(map.townStreets, map.portStreets)) {
            streets.forEach(s -> walks.street(TownMap.along(s, 3)));
        }
        map.liftPaths.forEach(walks::street);
        walks.street(map.portRoad);
        Cast cast = new Cast(map, walks, seed, clock);
        // The ships first: the work at the jetty goes by when they come.
        Ships.launch(cast, movers, seed);
        Townsfolk.gather(cast, movers);
        Nights.give(cast);
        cast.settle(movers);
        return cast;
    }

    /** The world is put away: whoever works for it on a thread of their own stops. */
    public void close() {
        if (folk != null) {
            folk.close();
        }
    }

    /** Whether everybody is there who will be. Throws what went wrong in the making, if anything did. */
    public boolean ready() {
        if (failed != null) {
            throw new IllegalStateException("nobody lives here", failed);
        }
        return made != null;
    }

    /** The people as they answer to what is done to them, in the world they live in; null until everybody is there. Always the same one. */
    public Folk folk(World world) {
        if (folk == null && ready()) {
            folk = new Folk(world, made.people, made.piles, made.map, seed, clock, made.doors);
        }
        return folk;
    }

    /** From how far off a light shows that is held where the player is: for pictures, which have nobody in them. */
    public void lantern(float glare) {
        pictured = glare;
    }

    private float pictured;

    /** The animals so near a place, where they are now. */
    public List<Beast> beasts(double x, double y, double z, double within) {
        return ready() ? made.wild.near(x, y, z, within) : List.of();
    }

    /** What moves and can be stood on, together with some other moving ground. */
    public MovingGround ground(MovingGround other) {
        return new Decks.Both(other, decks);
    }

    public Stage stage() {
        return stage;
    }

    /** Where someone is at a time ({@link #days}), x, y, z and which way they look, if nobody holds them up; null if there is nobody like that. */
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
        frame(world, camera, models, time, age, dt, px, py, pz, 1);
    }

    /** @param alpha how far between the last tick and this one those are who are off their day */
    public void frame(World world, Vector3 camera, List<ModelRenderer.Instance> models, double time, double age, float dt, double px, double py, double pz, float alpha) {
        stage.clear();
        models.clear();
        lanterns = 0;
        glimmers = Senses.glimmers(Day.light(day.now(age)));
        if (!ready()) {
            return;
        }
        if (folk != null) {
            for (Person p : folk.afar) {
                afar(p, world, camera, alpha, dt, px, py, pz);
            }
        }
        if (folk != null && !folk.strangers.isEmpty()) {
            now = age;
            for (Person p : folk.strangers) {
                astray(p, world, camera, alpha, dt, px, py, pz);
            }
        }
        if (camera.y < DEEPEST) {
            return;
        }
        // Their days are longer than the clock's hour.
        double t = days(time, age);
        now = age;
        nearer += Vector3.dst(camera.x, camera.y, camera.z, lastCamera.x, lastCamera.y, lastCamera.z) + Math.abs(t - days) * FASTEST;
        lastCamera.set(camera);
        days = t;
        for (Mover m : movers) {
            pose.tilt = 0;
            if (m instanceof Doors.Door d) {
                d.between(alpha, pose);
            } else {
                m.now(t, pose);
            }
            if (pose.gone) {
                continue;
            }
            double dx = pose.x - camera.x;
            double dy = pose.y - camera.y;
            double dz = pose.z - camera.z;
            din.machine(m, pose, dx * dx + dy * dy + dz * dz, dt);
            if (dx * dx + dy * dy + dz * dz < m.reach * m.reach * DOT * DOT) {
                models.add(instance(m));
            }
        }
        for (Person p : made.people) {
            if (p.off()) {
                astray(p, world, camera, alpha, dt, px, py, pz);
            } else {
                person(p, world, camera, t, dt, px, py, pz);
            }
        }
        if (folk != null) {
            folk.shots.show(stage, camera.x, camera.y, camera.z, alpha);
        }
        eyes(camera, t, dt, px, py, pz);
        Wild.Around a = made.wild.around;
        a.hour = clock.hour(t);
        if (din.heeds()) {
            if (lamps != null) {
                lamps.crackle(din, camera.x, camera.y, camera.z);
            }
            // The bells ring for those who go to work, at six in the morning and at six in the evening.
            for (double rings : new double[]{Clock.MORNING / Clock.HOUR, Clock.MORNING / Clock.HOUR + 12}) {
                if (dt > 0 && rang < rings && a.hour >= rings && a.hour < rings + 0.1) {
                    for (TownMap.Building b : made.map.all(TownPlan.Kind.TOWN_HALL, TownPlan.Kind.HARBOUR_OFFICE)) {
                        double[] at = b.at(b.front() / 2.0, b.deep() / 2.0);
                        din.bell(at[0], b.y() + 16, at[1]);
                    }
                }
            }
            rang = a.hour;
        }
        a.night = Day.light(day.isHeld() ? day.now(age) : t) < 0.45f;
        Visitor v = folk == null || folk.visitors().isEmpty() ? null : folk.visitors().getFirst();
        a.lit = v == null || dt == 0 ? 1 : v.hidden() ? 0 : v.lit();
        a.glare = dt == 0 ? pictured : v == null ? 0 : v.glare();
        a.steps = v == null ? 6 : v.steps();
        a.bang = bang;
        bang = null;
        if (burning != null && a.night && ++lured % 40 == 1) {
            a.clear();
            burning.around(px, py, pz, 90, (x, y, z, far, strong, by) -> {
                if (!(by instanceof com.example.abyss.entity.Player) && !(by instanceof Person) && strong > 0.3f) {
                    a.lure(x, y, z, far * 1.3f);
                }
            });
        }
        made.wild.heardBy(din);
        made.wild.frame(world, stage, camera, t, dt, px, py, pz);
    }

    /** The time everybody's day goes by ({@link Clock}), out of the simulation's clock, which starts over every so often, and the world's age. */
    public double days(double time, double age) {
        return clock.set(day, time, age);
    }

    /** Lights and puts out what burns in the town, by the hour; from the first time on it is among {@code lights}. */
    public void lights(World world, Lights lights) {
        burning = lights;
        if (!ready()) {
            return;
        }
        if (lamps == null) {
            lamps = new TownLamps(made.map, lights, world, made.rounds, made.up);
        }
        lamps.at(clock.hour(days));
        for (int i = 0; i < lanterns; i++) {
            if (((Person) carriers[i]).mind != null) { // a delver, whose light is all there is down there
                lights.carried(carried[i * 3], carried[i * 3 + 1], carried[i * 3 + 2], 1.05f, 0.66f, 0.31f, 13, glimmers, carriers[i]);
            } else {
                lights.moving(carried[i * 3], carried[i * 3 + 1], carried[i * 3 + 2], 1.05f, 0.66f, 0.31f, 13, carriers[i]);
            }
        }
    }

    /** Far off a flame is still a point of light: one cube, never much smaller than a pixel or two. Of one that is carried only its glow
     * on what is round it is left ({@link Lights#carried}). */
    public void sparks(Lights lights, Vector3 camera) {
        lights.around(camera.x, camera.y, camera.z, CARRIED, (x, y, z, far, strong, by) -> {
            float dx = (float) (x - camera.x);
            float dy = (float) (y - camera.y);
            float dz = (float) (z - camera.z);
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            boolean carried = by instanceof Person;
            if (d > SPARKS && !carried) {
                return;
            }
            // Far off the ground is only so rough: whoever walks on it is held a little nearer, or it would swallow their light.
            float k = carried && d > 200 ? 1 - 0.015f * Math.min(1, (d - 200) / 200) : 1;
            Fittings.spark(stage, dx * k, dy * k, dz * k, strong, carried);
        });
    }

    /** How much of a light that is carried shows far off at this hour ({@link Senses#glimmers}). */
    private float glimmers = 1;

    /** The light somebody carries is seen right across the abyss at night, which is 2000 blocks wide. */
    private static final double CARRIED = 2400;


    /** Up to where they are drawn, in blocks. */
    private static final double SPARKS = 1600;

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
        if (p.far > nearer && p.strayed == 0) {
            return;
        }
        moment(p, t);
        if (p.lacks != null && moment.held == p.lacks) {
            moment.held = null;
        }
        if (p.strayed > 0) {
            // Back from somewhere: the last step into where they should be.
            float s = p.strayed * p.strayed * (3 - 2 * p.strayed);
            moment.x += p.strayX * s;
            moment.y += p.strayY * s;
            moment.z += p.strayZ * s;
            p.strayed = Math.max(0, p.strayed - dt * 1.6f);
        }
        float x = (float) (moment.x - camera.x);
        float z = (float) (moment.z - camera.z);
        float y = (float) (moment.y - camera.y);
        float d2 = x * x + y * y + z * z;
        if (d2 > SEEN * SEEN) {
            p.far = nearer + Math.min(Math.sqrt(d2) - SEEN, LOOKED);
            return;
        }
        boolean sleeps = moment.doing == Doing.SLEEP;
        if (!sleeps) {
            din.person(p, moment, d2);
        } else {
            din.sleeper(p, moment, d2);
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
            if (p.talk != null && !blocked) {
                p.late += dt; // who sits stays sitting while they talk
            }
            p.held = blocked ? p.held + dt : Math.max(0, p.held - dt * 0.5f);
            if (blocked) {
                p.late += dt;
            }
            p.stopped = Math.clamp(p.stopped + (blocked ? dt : -dt) * 3.2f, 0, 1);
            if (p.stopped > 0 && moment.doing == Doing.WALK) {
                // Between the stride they were in and standing, there or back.
                moment.before = Doing.WALK;
                moment.doing = Doing.STAND;
                moment.beforeStep = moment.step;
                moment.beforePace = moment.pace;
                moment.into = p.stopped * p.stopped * (3 - 2 * p.stopped);
                moment.since = (float) (t % 600);
            }
        }
        float head = 0;
        if (here && away < 5 && dt > 0 && !sleeps && moment.doing != Doing.DOZE) {
            // They look at whoever comes close.
            double turn = Math.IEEEremainder(moment.yaw - Math.atan2(tz, tx), 2 * Math.PI);
            head = Math.abs(turn) < 1.7 ? (float) Math.clamp(turn, -1, 1) : 0;
        }
        p.head += (head - p.head) * Math.min(1, dt * 5);
        if (p.seen-- <= 0) {
            p.seen = dt > 0 ? 20 : 0;
            p.open = open(world, moment.x, moment.y, moment.z);
        }
        boolean lit = lit(p, moment.doing, moment.y);
        if (lit) {
            carry(p, moment.x, moment.y, moment.z, moment.yaw);
        }
        float d = (float) Math.sqrt(d2);
        if (d < 40 && p.waits) { // not who works a machine: they may be standing on it
            y += settled(world, moment.x, moment.y, moment.z);
        }
        if (p.soul == null && !p.isLeader() && !stage.sees(p.figure, Stage.lod(d), x, y + 0.9f, z, 1.6f)) {
            return; // nobody sees how they stand
        }
        if (p.isLeader()) {
            float up = (float) ((py + 1.5 - moment.y - 2.2) / Math.max(1, away));
            Leader.put(stage, Stage.lod(d), x, y, z, (float) moment.yaw, t, p.head, here ? up : 0, p.speaks > now, p.fed, (float) (now - p.fedAt), p.open);
            return;
        }
        actor.follows(p.hung, dt, Pose.ramp(d, 10, 20));
        actor.pose(p.look, x, y, z, moment, p.head, p.soul == null ? null : p.soul.stance.motion, dt);
        int lod = Stage.lod(d);
        if (p.flesh != null) {
            p.flesh.pegs = true; // they are on their feet again, one way or another
            Folk.harmed(p.flesh, actor.at);
        }
        if (d < CLOSE) {
            p.posed(actor.at, camera.x, camera.y, camera.z, ticks());
        }
        stage.add(p.flesh == null ? p.figure : p.flesh.left(p.figure), p.flesh == null ? p.colours : p.flesh.left(p.colours), lod, actor.at, p.open, x, y + 0.9f, z, 1.6f);
        if (p.flesh != null) {
            p.flesh.show(stage, p.figure, actor.at, lod, p.open, x, y + 0.9f, z);
        }
        if (moment.held == Look.Held.TAPER && d < 30) {
            Flames.at(t);
            Flames.taper(stage, actor.at[Look.ELBOW_L], p.figure, p.look.wide, p.id.hashCode() & 63);
        }
        if (sleeps && d < 90 && (moment.into > 0.55f || moment.before == Doing.SLEEP)) {
            Fittings.bedding(stage, p.id.hashCode() >> 3, Actor.sideways(p.look), p.straw, lod, x, y, z, (float) moment.yaw, p.look.tall, t + p.id.hashCode() % 7, p.open);
        } else if (d < 70 && !sleeps && (lit || !p.look.hooks.isEmpty())) {
            Puppet.hang(stage, actor, p.look, lit ? p.lit() : p.look.hooks, moment.step, moment.doing == Doing.WALK ? moment.pace : 0, lod, x, y, z, p.open);
        }
    }

    /** Whether somebody's lantern burns: out of doors in the dark, whatever they are at there. */
    private boolean lit(Person p, Doing doing, double y) {
        return p.lantern && doing != Doing.SLEEP && doing != Doing.DOZE && !doing.sits() && (p.open > 0.9f || y < -20) && Clock.within(clock.hour(days), 19.3, 5.3);
    }

    /** Lanterns people carry in this frame: x, y, z, and whose they are. */
    private double[] carried = new double[3 * 64];
    private Person[] carriers = new Person[64];
    private int lanterns;

    private void carry(Person p, double x, double y, double z, double yaw) {
        if (lanterns == carriers.length) {
            carriers = java.util.Arrays.copyOf(carriers, lanterns * 2);
            carried = java.util.Arrays.copyOf(carried, lanterns * 6);
        }
        // At the left hip, a little before them.
        carried[lanterns * 3] = x + Math.cos(yaw) * 0.2 + Math.sin(yaw) * 0.42;
        carried[lanterns * 3 + 1] = y + 0.8;
        carried[lanterns * 3 + 2] = z + Math.sin(yaw) * 0.2 - Math.cos(yaw) * 0.42;
        carriers[lanterns++] = p;
    }

    private Lights burning;
    /** Within so many blocks it is remembered how people were drawn, for blows to meet them so. */
    private static final float CLOSE = 9;
    /** The hour it was when the bells were last looked to. */
    private double rang = 99;
    private int lured;
    private double[] bang;

    /** Something went off there that frightens whatever lives within so many blocks. */
    public void startles(double x, double y, double z, double within) {
        if (bang == null || within > bang[3]) {
            bang = new double[]{x, y, z, within};
        }
    }

    /** What somebody's day has them do. */
    private void moment(Person p, double t) {
        moment.tall = p.look.tall;
        moment.style = p.style;
        p.doings.at(t - p.late, moment);
    }

    /** Somebody who is off their day: where the last ticks have put them. */
    /** Up to where somebody who goes about by themselves is still a figure: a few pixels. */
    private static final float AFAR = 600;

    /** Somebody a long way off: their light, as far as any is seen, and the figure as long as there is anything of it. */
    private void afar(Person p, World world, Vector3 camera, float alpha, float dt, double px, double py, double pz) {
        Soul s = p.soul;
        double x = s.wasX + (s.x - s.wasX) * alpha;
        double y = s.wasY + (s.y - s.wasY) * alpha;
        double z = s.wasZ + (s.z - s.wasZ) * alpha;
        if (Vector3.dst(camera.x, camera.y, camera.z, (float) x, (float) y, (float) z) < AFAR) {
            astray(p, world, camera, alpha, dt, px, py, pz);
        } else if (p.lamp) {
            carry(p, x, y, z, s.yaw);
        }
    }

    private void astray(Person p, World world, Vector3 camera, float alpha, float dt, double px, double py, double pz) {
        Soul s = p.soul;
        double wx = s.wasX + (s.x - s.wasX) * alpha;
        double wy = s.wasY + (s.y - s.wasY) * alpha;
        double wz = s.wasZ + (s.z - s.wasZ) * alpha;
        float x = (float) (wx - camera.x);
        float y = (float) (wy - camera.y);
        float z = (float) (wz - camera.z);
        float d = (float) Math.sqrt(x * x + y * y + z * z);
        if (d > AFAR || wy < -90000) { // of the town's nobody is off their day so far away
            return;
        }
        if (p.seen-- <= 0) {
            p.seen = dt > 0 ? 20 : 0;
            p.open = open(world, wx, wy, wz);
        }
        if (s.mode != Soul.Mode.DEAD) {
            din.person(p, s.stance, wx, wy, wz, d * d);
        }
        if (s.fresh) {
            // They go on from what their day had them at.
            s.fresh = false;
            moment(p, days);
            actor.holds(p.look, moment, p.head);
            s.stance.motion.from(actor, (float) moment.yaw);
        }
        s.stance.style = p.style;
        s.stance.splat = s.splat < 0 || !p.dead() ? -1 : (float) Math.max(0, folk.t + alpha * Folk.TICK - s.splat);
        s.stance.vx = (float) ((s.x - s.wasX) / Folk.TICK);
        s.stance.vy = (float) ((s.y - s.wasY) / Folk.TICK);
        s.stance.vz = (float) ((s.z - s.wasZ) / Folk.TICK);
        s.stance.y = (float) wy;
        s.stance.dt = dt;
        s.stance.alpha = alpha;
        s.stance.goesFor(wx, wy, wz);
        s.stance.flesh = p.flesh;
        if (p.flesh != null) {
            p.flesh.pegs = !p.dead() && (!p.lamed() || s.stance.down == 0);
        }
        s.stance.yaw = (float) (s.wasYaw + Math.IEEEremainder(s.yaw - s.wasYaw, 2 * Math.PI) * alpha);
        Item hand = s.mode == Soul.Mode.DEAD || s.mode == Soul.Mode.OUT || s.stance.way == Stance.Way.YIELD || s.stance.way == Stance.Way.COWER ? null
                : (s.mode == Soul.Mode.FIGHT || s.mode == Soul.Mode.SPAR || s.mode == Soul.Mode.CATCH || s.mode == Soul.Mode.SEARCH || p.drawn) && (s.weapon != null || s.stance.draws >= 0 || p.mind != null) ? held(p, s)
                : s.carried == null ? null : new Item(Things.kind(s.carried));
        boolean lit = s.mode != Soul.Mode.DEAD && (p.mind == null ? lit(p, Doing.STAND, wy) : p.lamp);
        if (lit) {
            carry(p, wx, wy, wz, s.yaw);
        }
        List<Item> hooks = lit ? p.lit() : p.hooks;
        if (!lit && p.mind != null) {
            hooks = hooks.stream().filter(i -> i.kind() != Kind.LAMP).toList(); // under their coat, or it would show
        }
        if (hand != null && s.weapon == hand.kind() && !hooks.isEmpty()) {
            hooks = hooks.stream().filter(i -> i.kind() != s.weapon).toList(); // it is in their hand now
        }
        Puppet.put(stage, p.look, p.figure, p.colours, s.stance, hand, d < 70 ? hooks : List.of(), Stage.lod(d), x, y, z, p.open);
        if (d < CLOSE) {
            p.posed(Puppet.shown(), camera.x, camera.y, camera.z, ticks());
            p.steel = Puppet.steel(hand, camera.x, camera.y, camera.z);
        }
    }

    /** What somebody has in their hand who is out to fight, or null. */
    private static Item held(Person p, Soul s) {
        return s.stance.draws >= 0 ? new Item(Kind.BOW) : p.mind != null ? p.mind.seen(s.weapon) : new Item(s.weapon);
    }

    /** How often the town has gone on; it has not where only pictures are taken of it. */
    private int ticks() {
        return folk == null ? 0 : folk.ticks();
    }

    /** The world's age at this frame, and the time everybody's day goes by. */
    private double now;
    private double days;
    /** How many blocks nearer the camera and somebody can have come to each other since the beginning, both going as fast as they can. */
    private double nearer;
    private final Vector3 lastCamera = new Vector3();
    /** How far each of the eyes behind the hall is open. */
    private float[] wide = new float[0];

    /** The eyes in what there is of the leader behind the curtain: they open for whoever comes along it, one after another, and don't let go of them. */
    private void eyes(Vector3 camera, double t, float dt, double px, double py, double pz) {
        List<double[]> all = made.map.eyes;
        if (wide.length != all.size()) {
            wide = new float[all.size()];
        }
        for (int i = 0; i < wide.length; i++) {
            double[] e = all.get(i);
            float x = (float) (e[0] - camera.x);
            float y = (float) (e[1] - camera.y);
            float z = (float) (e[2] - camera.z);
            if (x * x + y * y + z * z > 45 * 45) {
                wide[i] = 0;
                continue;
            }
            double tx = px - e[0];
            double ty = py + 1.5 - e[1];
            double tz = pz - e[2];
            double far = Math.sqrt(tx * tx + ty * ty + tz * tz);
            float to = far < 13 - i % 3 * 2 ? 1 : i % 2 == 0 ? 0.22f : 0;
            wide[i] = dt == 0 ? to : wide[i] + (to - wide[i]) * Math.min(1, dt * (1.2f + i % 3));
            boolean blinks = (t + i * 1.7) % (4.1 + i) < 0.18;
            Leader.eye(stage, i, x, y, z, (float) tx, (float) ty, (float) tz, blinks ? 0 : wide[i], 0.62f);
        }
    }

    /** How open the sky is over a place, as people and things are lit: less under a roof. */
    public static float open(World world, double x, double y, double z) {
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
    static float settled(World world, double x, double y, double z) {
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
