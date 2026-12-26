package com.example.abyss.mob;

import com.example.abyss.entity.BlockRaycast;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Footing;
import com.example.abyss.life.Life;
import com.example.abyss.life.Stage;
import com.example.abyss.light.Lights;
import com.example.abyss.sound.Noises;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Everything that lives on the ledges and in the forest below them ({@code docs/game/ecology.md}). Where each belongs comes from the seed ({@link Homes}); they are
 * there while somebody is near, and what is kept of them is only who died, and what was taken from whom. Moves in ticks and is drawn in between. Main thread only.
 */
public final class Pit {

    /** Up to where any of them goes: nothing from down there comes into the town. */
    static final double TOP = -14;
    /** Between here and there somebody has to be for any of this to be about. */
    private static final double HIGHEST = 30;
    private static final double LOWEST = -12320;
    /** From how far off a home is filled, and from how far off it is left; and how far up and down. */
    private static final double COMES = 112;
    private static final double GOES = 150;
    private static final double HIGH = 52;
    /** The world's seconds until something that died has another in its place. */
    static final double BACK = 3000;
    /** Down to here nothing throws anybody off a ledge. */
    public static final double GENTLE = -800;
    private static final EnumSet<Sound> WILD = EnumSet.range(Sound.GOAT_BLEAT, Sound.THUD);

    /** A noise that reached one of them. */
    record Heard(double x, double y, double z, float carries, double at) {
    }

    World world;
    Keeper keeper;
    final Bits bits = new Bits();
    final List<Quarry> quarries = new ArrayList<>();
    double age;
    private double clock;
    double hour;
    boolean night;
    /** How light the day is, 0 to 1. */
    float day;

    private final Homes homes;
    final Dens dens;
    final Nets nets;
    private final Swarms swarms;
    private Backs backs;
    private final Parting parting;
    private final Tow tow;
    /** How far between two ticks the last frame was. */
    private float shown;
    final java.util.Random random = new java.util.Random();
    /** What those below the forest heard of each other lately: who, how far it carries, and when. */
    private final List<Cry> cries = new ArrayList<>();

    private record Cry(Mob who, double x, double y, double z, float carries, double at) {
    }

    private final Noises noises;
    private List<Noises.Noise> lately = List.of();
    private final List<Mob> all = new ArrayList<>();
    final Wiles wiles = new Wiles(this);
    /** Those that fell for a bone once: none does twice. */
    final java.util.Set<Long> fooled = new java.util.HashSet<>();
    private final Map<Long, List<Mob>> byHome = new HashMap<>();
    /** By home and slot: when it died. By home: when it was robbed. */
    private final Map<Long, Double> died = new HashMap<>();
    private final Map<Long, Double> robbed = new HashMap<>();
    private final Map<Long, Double> turns = new HashMap<>();
    /** What was done to one that went out of sight, and when: it comes back with it. By home and slot. */
    private final Map<Long, Hurt> hurts = new HashMap<>();

    private record Hurt(double when, float hurt, com.example.abyss.life.Flesh flesh) {
    }

    /** Remembers how one is that lives and was hurt. */
    private void minds(Mob m) {
        if (!m.dead && !pictured && m.flesh != null && m.hurt > 0) {
            hurts.put(slot(m), new Hurt(age, m.hurt, m.flesh));
        }
    }
    private final List<Mob> gone = new ArrayList<>();
    private final Map<Quarry, Trail> trails = new java.util.IdentityHashMap<>();
    Trail lastTrail;
    private double looked = -99;
    private boolean pictured;

    public Pit(long seed, Noises noises) {
        homes = new Homes(seed);
        dens = new Dens(seed);
        nets = new Nets(this, seed);
        swarms = new Swarms(this, seed);
        backs = new Backs(this, null);
        parting = new Parting(this);
        tow = new Tow(parting);
        swarms.wheels.old = by -> parting.at(by + age - breathed());
        swarms.wheels.sea = by -> keeper == null ? by : keeper.seconds() + by - breathed();
        this.noises = noises;
    }

    /** Works out the shapes of all of them on a thread of its own, so that none is made in the frame that first shows one. */
    public static void shapes() {
        Thread.ofPlatform().name("creatures").daemon().priority(Thread.MIN_PRIORITY).start(() -> {
            for (Class<?> c : List.of(Goat.class, Tern.class, Snuffer.class, Packwearer.class, Glim.class, Ox.class, Moth.class, Cat.class, Stump.class, Follower.class, ThroatBodies.class, Limpet.class, Glider.class, Kite.class, Spinner.class, Risers.class, Sweeps.class)) {
                try {
                    Class.forName(c.getName(), true, c.getClassLoader()); // each keeps its figure
                } catch (ClassNotFoundException e) {
                    throw new IllegalStateException(e);
                }
            }
            Wiles.all();
            Grove.all();
        });
    }

    /** What they can find out and leave in the world. */
    public void keep(World world, Keeper keeper) {
        this.world = world;
        this.keeper = keeper;
        nets.watch(world);
    }

    /** Those that are there were put there to be fought: none of them waits for a back to be turned. */
    boolean bold;
    /** And whether they stand there until the first blow. */
    boolean still;

    /** Only the first of them stays, and stands there, for a scene with one. */
    public void alone(double x, double z) {
        while (all.size() > 1) {
            out(all.getLast());
        }
        if (!all.isEmpty()) {
            all.getFirst().x = x;
            all.getFirst().z = z;
        }
    }

    public void bold(boolean still) {
        bold = true;
        this.still = still;
        for (Mob m : all) {
            if (m instanceof Cat c) {
                c.down();
            }
        }
    }

    /** How high up any of them goes; where they were put for a picture or a trial, anywhere. */
    double top() {
        return pictured ? Double.MAX_VALUE : TOP;
    }

    /** An edge goes along a line of a length: how many strands of a net it cuts. */
    public int slashes(double x, double y, double z, double dx, double dy, double dz, double far) {
        return nets.slashes(x, y, z, dx, dy, dz, far);
    }

    /** One more who comes down. */
    public void joins(Quarry q) {
        quarries.add(q);
        trails.put(q, new Trail(q));
    }

    /** And from now on there is nothing there any more. */
    public void leaves(Quarry q) {
        quarries.remove(q);
        trails.remove(q);
    }

    // ------------------------------------------------------------------ time

    /** The age of the world by its breath: the same, but for a breath that was moved on by a command. What goes with the wind goes by it. */
    double breathed() {
        return age + off;
    }

    /** How far the breath is ahead of the world's age. */
    private double off;

    private void breathes() {
        double o = keeper.seconds() % Breath.PERIOD - age % Breath.PERIOD;
        o -= Breath.PERIOD * Math.rint(o / Breath.PERIOD);
        off = Math.abs(o) < 0.05 ? 0 : o;
    }

    private final Strewn strewn = new Strewn(this);
    private double spooked = -9;

    /** Those of the ledges and the forest look about for whoever hunts them out of the rock; the deeper ones do that by themselves. */
    private void spooks() {
        for (Mob by : all) {
            if (!(by instanceof Deep d) || by.dead || by.gone()) {
                continue;
            }
            for (Mob m : all) {
                double far = Math.hypot(m.x - by.x, m.z - by.z);
                if (!(m instanceof Deep) && !m.dead && far < 14 && Math.abs(m.y - by.y) < 6 && Web.eats(by.creature(), m.creature()) && far < Math.max(4 + 10 * d.loud(), 13 * day)
                        && clear(m.x, m.y + m.tall() * 0.7, m.z, by.x, by.y + by.tall() * 0.6, by.z)) {
                    m.startled(by);
                }
            }
        }
    }

    /** How loud something has to be to be felt and not only heard, and how far off that is so. */
    static final float BOOMS = 230;
    static final double FELT = 75;

    /** Those of the ledges and the forest feel a blast as the deeper ones do. */
    private void booms() {
        boolean any = false;
        for (Noises.Noise n : lately) {
            any |= n.carries() >= BOOMS;
        }
        if (!any) {
            return;
        }
        for (Mob m : all) {
            Heard h = m instanceof Deep || m.dead || m.gone() ? null : heard(m, 1, BOOMS);
            if (h != null && h.at() > m.boomed) {
                m.boomed = h.at();
                double d = Math.sqrt((h.x() - m.x) * (h.x() - m.x) + (h.y() - m.y) * (h.y() - m.y) + (h.z() - m.z) * (h.z() - m.z));
                if (d < FELT) {
                    m.feels(h.x(), h.y(), h.z(), d);
                }
            }
        }
    }

    /** A tick. @param now the time of day, @param age the world's own seconds */
    public void tick(float dt, double now, double age) {
        this.age = age;
        dens.age = age;
        breathes();
        clock = now;
        hour = Day.hourOf(now);
        night = Day.isNight(now);
        day = Day.light(now);
        bits.tick(dt);
        if (keeper != null) {
            parting.at(keeper.seconds(), age);
        }
        boolean near = false;
        for (Quarry q : quarries) {
            near |= q.y() < HIGHEST && q.y() > LOWEST;
            trails.get(q).tick(age);
        }
        swarms.tick(dt, now);
        if (!near && all.isEmpty()) {
            wiles.tick(dt);
            return;
        }
        if (age - looked > 1 || age < looked) {
            looked = age;
            about(near);
        }
        lately = noises.since(age, 0.6);
        cries.removeIf(c -> age - c.at > 0.6 || c.at > age);
        for (Noises.Noise n : lately) {
            if (n.carries() > 500 && age - n.at() < dt * 1.5) {
                swarms.blast(n.x(), n.y(), n.z());
            }
        }
        booms();
        nets.tick(dt);
        wiles.tick(dt);
        for (int i = 0; i < all.size(); i++) {
            Mob m = all.get(i);
            m.tick(dt * pace.at(m, m.x, m.y + m.tall() / 2, m.z, m.went(dt)));
            m.held(dt);
        }
        if (age - spooked > 0.45 || age < spooked) {
            spooked = age;
            spooks();
        }
        if (!gone.isEmpty()) {
            for (Mob m : gone) {
                if (!m.dead) {
                    died.put(slot(m), age);
                }
                out(m);
            }
            gone.clear();
        }
        if (!nowhere.isEmpty()) {
            all.removeAll(nowhere);
            nowhere.clear();
        }
        for (Quarry q : quarries) {
            q.dimmed(moths(q));
        }
        backs.moved(dt, keeper.seconds());
    }

    /** The ground there is, and with it the backs of those that are large enough to stand on. */
    public com.example.abyss.world.MovingGround ground(com.example.abyss.world.MovingGround other) {
        backs = new Backs(this, other);
        return backs;
    }

    com.example.abyss.world.MovingGround ground() {
        return backs;
    }

    static long slot(Mob m) {
        return m.home.key() * 32 + m.slot;
    }

    private void out(Mob m) {
        all.remove(m);
        List<Mob> there = byHome.get(m.home.key());
        if (there != null) {
            there.remove(m);
        }
        for (Item i : m.keeps()) {
            keeper.drop(i, m.home.x(), m.home.y() + 0.5, m.home.z(), 0, 0, 0);
        }
        if (m.flesh != null) {
            for (Item i : m.flesh.pulls()) {
                keeper.drop(i, m.x, m.y + 0.2, m.z, 0, 0, 0); // it rots away round them
            }
        }
    }

    /** Who is about: those come whose home somebody nears, those go that nobody is near any more. */
    private void about(boolean near) {
        for (Iterator<Map.Entry<Long, List<Mob>>> it = byHome.entrySet().iterator(); it.hasNext(); ) {
            List<Mob> there = it.next().getValue();
            boolean stays = pictured;
            Home h = there.isEmpty() ? null : there.getFirst().home;
            for (Quarry q : quarries) {
                stays |= h != null && (h.kind().deep() ? dens.stays(h, q.x(), q.y(), q.z()) : Math.hypot(q.x() - h.x(), q.z() - h.z()) < GOES && Math.abs(q.y() - h.y()) < HIGH + 25);
                for (Mob m : there) {
                    stays |= m.away(q) < 60 || m.busy() && m.away(q) < 190;
                }
            }
            if (!stays) {
                for (Mob m : there) {
                    minds(m);
                    all.remove(m);
                    for (Item i : m.keeps()) {
                        keeper.drop(i, m.home.x(), m.home.y() + 0.5, m.home.z(), 0, 0, 0);
                    }
                }
                it.remove();
            }
        }
        for (int i = all.size() - 1; i >= 0; i--) {
            Mob m = all.get(i);
            if (m.dead && (age - m.diedAt > Mob.LIES || m.stripped && age - m.diedAt > 90 || m.meat <= 0) && (m.meat <= 0 || !watched(m))) {
                out(m);
            }
        }
        if (!near || pictured) {
            return;
        }
        for (Quarry q : quarries) {
            for (Home h : homes.near(q.x(), q.y(), q.z(), COMES, HIGH)) {
                if (!byHome.containsKey(h.key())) {
                    fill(h);
                }
            }
            if (q.y() < Layer.FOREST_DEPTHS.getYStart() + 60) {
                for (Home h : dens.near(q.x(), q.y(), q.z())) {
                    if (!byHome.containsKey(h.key())) {
                        fill(h);
                    }
                }
            }
        }
    }

    private boolean watched(Mob m) {
        for (Quarry q : quarries) {
            if (m.away(q) < 40 && m.watched(q, 0.5)) {
                return true;
            }
        }
        return false;
    }

    /** Puts those who live somewhere there; nothing if the ground isn't loaded yet. */
    private void fill(Home h) {
        if (missing(h.x(), h.y(), h.z())) {
            return;
        }
        if (h.kind().deep()) {
            List<Mob> there = new ArrayList<>();
            byHome.put(h.key(), there);
            if (!keeper.kept(h.x(), h.y(), h.z())) {
                put(h, there);
            }
            return;
        }
        double g = Footing.ground(world, h.x(), h.y(), h.z(), 9, 22);
        List<Mob> there = new ArrayList<>();
        byHome.put(h.key(), there);
        if (Double.isNaN(g) || g > TOP || keeper.kept(h.x(), g, h.z())) {
            return;
        }
        put(new Home(h.key(), h.kind(), h.x(), g, h.z(), h.along(), h.seed()), there);
    }

    private void put(Home h, List<Mob> there) {
        for (int i = 0; i < h.many(); i++) {
            Double when = died.get(h.key() * 32 + i);
            if (h.key() >= 0 && when != null && age - when < BACK && age >= when) { // somebody that was brought is there
                continue;
            }
            Mob m = make(h, i);
            if (m != null) {
                Hurt was = hurts.remove(slot(m));
                if (was != null && age - was.when < BACK && age >= was.when) {
                    m.hurt = was.hurt;
                    m.flesh = was.flesh;
                }
                there.add(m);
                all.add(m);
            }
        }
    }

    /** One of those who live somewhere, in its place; or null if there is none for it. */
    private Mob make(Home h, int i) {
        if (h.kind().deep()) {
            Deep d = Deep.of(this, h, i);
            return d.place() ? d : null;
        }
        Mob m = switch (h.kind()) {
            case GOATS -> new Goat(this, h, i);
            case OXEN -> new Ox(this, h, i);
            case CAT -> new Cat(this, h, i);
            case STUMP -> new Stump(this, h, i);
            case FOLLOWER -> new Follower(this, h, i);
            case SNUFFER -> new Snuffer(this, h, i);
            case PACKWEARER -> new Packwearer(this, h, i);
            case TERNS -> new Tern(this, h, i);
            case MOTHS -> new Moth(this, h, i);
            case GLIMS -> new Glim(this, h, i);
            default -> throw new IllegalArgumentException(h.kind().name());
        };
        double r = switch (h.kind()) {
            case GOATS -> 5;
            case OXEN -> 9;
            default -> 0;
        };
        boolean placed = false;
        for (int n = 0; n < 12 && !placed; n++) {
            double a = m.random.nextDouble() * 6.28;
            double d = r == 0 && n == 0 ? 0 : (r + n * 0.4) * Math.sqrt(m.random.nextDouble());
            placed = m.settle(h.x() + Math.cos(a) * d, h.y(), h.z() + Math.sin(a) * d, 3, 5) && room(m);
        }
        if (!placed) {
            return null;
        }
        return switch (m) {
            case Tern t -> t.nests() ? t : null;
            case Moth t -> t.perch() ? t : null;
            case Glim t -> t.perch() ? t : null;
            case Cat t -> {
                t.perch(); // or it lies on the ground
                yield t;
            }
            case Snuffer t -> {
                t.hoard();
                yield t;
            }
            case Packwearer t -> {
                t.fill();
                yield t;
            }
            default -> m;
        };
    }

    private boolean room(Mob m) {
        for (double h = 0.6; h < m.tall(); h += 0.8) {
            if (blocked(m.x, m.y + h, m.z)) {
                return false;
            }
        }
        double w = m.wide();
        return w < 0.5 || !blocked(m.x + w, m.y + 1.2, m.z) && !blocked(m.x - w, m.y + 1.2, m.z) && !blocked(m.x, m.y + 1.2, m.z + w) && !blocked(m.x, m.y + 1.2, m.z - w);
    }

    // ------------------------------------------------------------------ what they ask

    List<Mob> of(Home h) {
        return byHome.getOrDefault(h.key(), List.of());
    }

    List<Mob> near(Mob of, double within) {
        List<Mob> out = new ArrayList<>(0);
        for (Mob m : all) {
            double dx = m.x - of.x;
            double dy = m.y - of.y;
            double dz = m.z - of.z;
            if (m != of && dx * dx + dy * dy + dz * dz < within * within) {
                out.add(m);
            }
        }
        return out;
    }

    /** Whether something solid is at a place, down to a quarter of a block. */
    /** Frightens all that live somewhere, for films. */
    public void startles(long home) {
        for (Mob m : mobs()) {
            if (m instanceof Deep d && m.home.key() == home) {
                d.scared(m.x, m.y + 2, m.z, 6);
            }
        }
    }

    boolean blocked(double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        int id = world.getBlock(bx, by, bz);
        if (id == VoxelType.FINE.ordinal()) {
            int sub = com.example.abyss.world.voxel.FineBlocks.sub((int) Math.floor((x - bx) * 4), (int) Math.floor((y - by) * 4), (int) Math.floor((z - bz) * 4));
            return VoxelType.isSolid(world.getCube(bx, by, bz, sub));
        }
        return id != World.UNLOADED && VoxelType.isSolid(id);
    }

    boolean missing(double x, double y, double z) {
        return world.getBlock((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)) == World.UNLOADED;
    }

    /** How far one gets from a place in a direction of length one, up to so far. */
    double cast(double x, double y, double z, double dx, double dy, double dz, double far) {
        return BlockRaycast.distance(world, x, y, z, (float) dx, (float) dy, (float) dz, (float) far);
    }

    /** Whether nothing solid is between two places. */
    boolean clear(double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - y;
        double dz = tz - z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return d < 0.3 || BlockRaycast.cast(world, x, y, z, (float) (dx / d), (float) (dy / d), (float) (dz / d), (float) (d - 0.2)) == null;
    }

    float open(double x, double y, double z) {
        return world == null ? 1 : Life.open(world, x, y, z);
    }

    /** What sounds like something of their own, and isn't: they know that sound, and go and see all the same. */
    private Noises.Noise echo;

    /** Something makes a sound there that it is not itself. */
    public void echoes(Sound s, double x, double y, double z) {
        echo = new Noises.Noise(s, x, y, z, s.far, age);
    }

    /**
     * The latest noise that reached one of them, or null.
     *
     * @param ears  how much further than people it hears
     * @param least how far it has to carry to mean anything to it
     */
    Heard heard(Mob m, float ears, float least) {
        for (int i = lately.size() - 1; i >= 0; i--) {
            Noises.Noise n = lately.get(i);
            // Powder is heard by all that live near enough to be there.
            float far = Math.min(n.carries() > 500 ? 160 : 90, n.carries()) * ears;
            double dx = n.x() - m.x;
            double dy = n.y() - m.y;
            double dz = n.z() - m.z;
            boolean own = WILD.contains(n.sound()) && (echo == null || age - echo.at() > 1.5 || n.sound() != echo.sound() || Math.abs(n.x() - echo.x()) + Math.abs(n.z() - echo.z()) > 0.5);
            if (n.carries() < least || n.carries() > 2000 || dx * dx + dy * dy + dz * dz > far * far || own) {
                continue;
            }
            boolean hushed = false;
            for (Quarry q : quarries) {
                hushed |= q.quiet() && Math.abs(q.x() - n.x()) + Math.abs(q.y() - n.y()) + Math.abs(q.z() - n.z()) < 9;
            }
            if (!hushed) {
                return new Heard(n.x(), n.y(), n.z(), n.carries(), n.at());
            }
        }
        return null;
    }

    /** One of them makes a noise that others there may come to, or run from. */
    void cry(Mob m, float carries) {
        cries.add(new Cry(m, m.x, m.y + m.tall() * 0.6, m.z, carries, age));
    }

    /** The last noise of certain sorts within so many blocks, whatever is between: for what feels a thing through what it lies in. */
    Heard felt(Mob m, java.util.Set<Sound> sorts, double within) {
        for (int i = lately.size() - 1; i >= 0; i--) {
            Noises.Noise n = lately.get(i);
            if (sorts.contains(n.sound()) && Deep.far(n.x() - m.x, n.y() - m.y, n.z() - m.z) < within) {
                return new Heard(n.x(), n.y(), n.z(), n.carries(), n.at());
            }
        }
        return null;
    }

    /** The latest that one of them heard, of what comes from above and of what lives there itself. */
    Heard din(Mob m, float ears, float least) {
        Heard best = heard(m, ears, least);
        for (Cry c : cries) {
            if (c.who != m && c.who.creature() != m.creature() && c.carries >= least && Deep.far(c.x - m.x, c.y - m.y, c.z - m.z) < c.carries * ears && (best == null || c.at > best.at)) {
                best = new Heard(c.x, c.y, c.z, c.carries, c.at);
            }
        }
        return best;
    }

    /** How much of what is small and goes by in its thousands is at a place. */
    float shoal(double x, double y, double z) {
        return swarms.shoal(x, y, z);
    }

    /** How old the world is, for whoever asks where something is before any time has passed. */
    public void since(double age) {
        this.age = age;
        dens.age = age;
    }

    /** What the giants push aside on the sea. */
    public com.example.abyss.world.water.Rafts.Wake wake() {
        return parting;
    }

    /** The water the Old One takes along. */
    public com.example.abyss.world.water.Wash wash() {
        return tow;
    }

    /** When the Old One next swims into a crowd of logs. */
    public double logs(double from) {
        return parting.busiest(from);
    }

    Parting parting() {
        return parting;
    }

    public Swarms swarms() {
        return swarms;
    }

    boolean pictured() {
        return pictured;
    }

    /** Whether something there shines that isn't a lamp. */
    boolean glimmers(double x, double y, double z) {
        for (Mob m : all) {
            if (m instanceof Glim g && g.lit() && Math.abs(m.x - x) + Math.abs(m.z - z) < 4.5 && Math.abs(m.y - y) < 4) {
                return true;
            }
        }
        return keeper.lit(x, y + 0.4, z) > Stump.LIT * 1.6f;
    }

    /** The step nearest to one of them on anybody's trail, and that trail in {@link #lastTrail}; -1 for none. */
    long nearestStep(Mob m, double within, double old) {
        long best = -1;
        for (Trail t : trails.values()) {
            long n = t.nearest(m.x, m.y, m.z, within, age, old);
            if (n >= 0) {
                best = n;
                lastTrail = t;
            }
        }
        return best;
    }

    int moths(Quarry q) {
        int n = 0;
        for (Mob m : all) {
            if (m instanceof Moth t && t.about(q)) {
                n++;
            }
        }
        return n;
    }

    /** They take turns: whether it is this one's, and then nobody's for so many seconds. */
    boolean turnOf(Home h, double seconds) {
        if (age - turns.getOrDefault(h.key(), -99.0) < seconds) {
            return false;
        }
        turns.put(h.key(), age);
        return true;
    }

    boolean robbed(Home h) {
        Double when = robbed.get(h.key());
        return when != null && age - when < BACK && age >= when;
    }

    void rob(Home h) {
        robbed.put(h.key(), age);
    }

    void died(Mob m) {
        died.put(slot(m), age);
    }

    /** There is nothing left of it, and nothing of it falls down at its home either. */
    void vanished(Mob m) {
        List<Mob> there = byHome.get(m.home.key());
        if (there != null) {
            there.remove(m);
        }
        nowhere.add(m);
    }

    private final List<Mob> nowhere = new ArrayList<>();

    /** It fell to where nobody will find it. */
    void lost(Mob m) {
        gone.add(m);
    }

    void sound(Sound s, Mob m, float loud, float pitch) {
        keeper.sound(s, m.x, m.y + m.tall() * 0.6, m.z, loud, pitch);
    }

    /**
     * One of them hits somebody, unless what it does that with is gone, or a weapon is in its way. On The Edge nobody is thrown over it.
     *
     * @return whether it got through
     */
    boolean hit(Mob m, Quarry q, Attack a) {
        float how = 1;
        if (m.flesh != null) {
            if (m.flesh.gone(a.joint())) {
                return false;
            }
            how = m.flesh.level(m.part(a.joint())) >= 2 ? 0.5f : 1;
        }
        double fx = m.x;
        double fz = m.z;
        float push = a.push();
        Rig r = m.pose(0, 0, 0, 1);
        float[] mouth = r.where(a.joint(), r.figure.pivot(a.joint())[0], r.figure.pivot(a.joint())[1], r.figure.pivot(a.joint())[2]);
        Quarry.Ward w = q.wards(a, mouth[0], mouth[1], mouth[2]);
        q.meets(m.creature(), true);
        if (w != null) {
            boolean stops = w.braced() || a.stopped() == Attack.Stopped.TURNED;
            m.turned(a, q.x(), q.z(), wards(m, q, a, w, mouth), q);
            if (stops) {
                if (w.braced()) {
                    m.halted(q);
                }
                return false;
            }
            how *= 0.45f;
            push *= 0.7f;
        }
        if (m.y > GENTLE && push > 1) {
            double d = Math.max(0.1, Math.hypot(q.x() - fx, q.z() - fz));
            for (double far = 1; far < 4; far++) {
                if (Double.isNaN(Footing.ground(world, q.x() + (q.x() - fx) / d * far, q.y(), q.z() + (q.z() - fz) / d * far, 2, 3))) {
                    push = 0.8f;
                }
            }
        }
        float back = q.struck(a, how, fx, fz, push);
        if (back > 0) {
            m.hurt(back, fx - q.x(), fz - q.z(), q);
        }
        return true;
    }

    /** Somebody pushes one of them with both hands; how much of that comes back to them, in blocks a second. */
    public float shoves(Met m, float dx, float dz, float how, Quarry by) {
        Mob mob = (Mob) m.what();
        if (mob.dead) {
            return 0;
        }
        float k = how / Math.max(0.5f, mob.weight());
        if (k > 0.45f) {
            mob.dazes(0.35f + 0.25f * Math.min(1.5f, k), dx * 7 * Math.min(1.6f, k), 1.5f * Math.min(1, k), dz * 7 * Math.min(1.6f, k));
        } else {
            mob.pushed(dx, dz, 3 * k);
        }
        mob.struck(by, 0);
        return Math.min(5, 2.2f / k * 0.5f);
    }

    /** What the weapon that was in the way does to what it stopped: a braced point goes deep, by the weight of whatever ran onto it. */
    private static Cut wards(Mob m, Quarry q, Attack a, Quarry.Ward w, float[] mouth) {
        double dx = m.x - q.x();
        double dz = m.z - q.z();
        double d = Math.max(1e-3, Math.hypot(dx, dz));
        float[] on = {(float) (dx / d), 0, (float) (dz / d)};
        int joint = w.braced() ? 0 : a.joint();
        float[] p = m.figure().pivot(joint);
        return new Cut(w.with(), w.braced(), true, w.braced() ? 0.9f + 0.5f * Math.min(4, m.weight()) : 0.3f, on, on, mouth[0], mouth[1], mouth[2],
                new com.example.abyss.life.Touch.Spot(joint, 0, p[0], p[1], p[2]), w.strewn());
    }

    // ------------------------------------------------------------------ what is done to them

    /** Whom a line meets first, up to so far along it: of the living, or of the dead that something can be taken from. */
    private Mob along(double x, double y, double z, float dx, float dy, float dz, double free, boolean living) {
        Mob best = null;
        double least = free;
        for (Mob m : all) {
            if (Math.abs(m.x - x) > free + 1.5 || Math.abs(m.z - z) > free + 1.5 || !m.solid() || m.dead == living || m.gone()) {
                continue;
            }
            double w = m.wide() + (living ? 0.24 : 0.5);
            double high = m.dead ? Math.max(0.7, m.wide() * 1.6) : m.tall() + 0.15;
            for (double t = 0; t < least; t += 0.08) {
                double px = x + dx * t - m.x;
                double py = y + dy * t - m.y;
                double pz = z + dz * t - m.z;
                if (px * px + pz * pz < w * w && py > -0.15 && py < high) {
                    least = t;
                    best = m;
                    break;
                }
            }
        }
        return best;
    }

    private com.example.abyss.life.Pace pace = com.example.abyss.life.Pace.EVEN;

    /** Told how fast time goes for them where they are. */
    public void paces(com.example.abyss.life.Pace by) {
        pace = by;
    }

    /** All of them near a place, dead or not. */
    public List<Wild> around(double x, double y, double z, double within) {
        List<Wild> out = new ArrayList<>(0);
        for (Mob m : all) {
            double r = within + m.wide();
            if (!m.gone() && m.solid() && Math.abs(m.x - x) < r && Math.abs(m.y + m.tall() / 2 - y) < within + m.tall() / 2 && Math.abs(m.z - z) < r) {
                out.add(new Wild(m));
            }
        }
        return out;
    }

    /** One of them that something met. */
    public static Wild wild(Object what) {
        return new Wild((Mob) what);
    }

    /** Where a blade's line meets one of them, and which; {@code met} are those it has been through. */
    public record Met(Object what, com.example.abyss.life.Touch.Spot spot) {
    }

    public Met touch(double x, double y, double z, float dx, float dy, float dz, float far, java.util.Collection<Object> met) {
        Met best = null;
        for (Mob m : all) {
            double r = far + m.reach();
            if (!m.solid() || m.gone() || met.contains(m) || Math.abs(m.x - x) > r || Math.abs(m.y - y) > r || Math.abs(m.z - z) > r) {
                continue;
            }
            com.example.abyss.life.Touch.Spot s = m.touch(x, y, z, dx, dy, dz, far);
            if (s != null) {
                far = s.far();
                best = new Met(m, s);
            }
        }
        return best;
    }

    public void cut(Met m, com.example.abyss.life.Cut c, Quarry by) {
        ((Mob) m.what()).cut(c, by);
    }

    /** Something hangs on to it with its teeth and shakes it, to the left or, below 0, to the right. */
    public void worried(Met m, float left) {
        Mob on = (Mob) m.what();
        on.rocked(left, -0.2f, 0.9f / (float) Math.sqrt(Math.max(0.6f, on.weight())));
    }

    /** How many times something was bitten out of it. */
    public int bitten(Met m) {
        Mob on = (Mob) m.what();
        return on.flesh == null ? 0 : on.flesh.bitten();
    }

    /** What can be done with what somebody looks at: a dead one, or a pack that isn't one. */
    public record Found(Object what, double x, double y, double z, String title, String does) {
    }

    public Found look(double x, double y, double z, float dx, float dy, float dz, double free, java.util.function.Predicate<Creature> known) {
        Mob m = along(x, y, z, dx, dy, dz, free, false);
        if (m != null) {
            return new Found(m, m.x, m.y, m.z, known.test(m.creature()) ? "Dead " + m.creature().label.toLowerCase(java.util.Locale.ROOT) : "Something dead", m.stripped || m.leaves().isEmpty() ? m.flesh != null && m.flesh.stuck() > 0 ? "pull out what is in it" : null : m.taking());
        }
        return along(x, y, z, dx, dy, dz, free, true) instanceof Packwearer p && p.shut() ? new Found(p, p.x, p.y, p.z, "Somebody's pack", "open it") : null;
    }

    /** Takes what a dead one leaves, or puts a hand on a pack. */
    public List<Item> take(Found f, Quarry by) {
        Mob m = (Mob) f.what();
        if (m instanceof Packwearer p && !p.dead) {
            p.touched(by);
            return List.of();
        }
        List<Item> out = new ArrayList<>(m.flesh == null ? List.of() : m.flesh.pulls());
        if (m.stripped) {
            return out;
        }
        m.stripped = true;
        bits.burst(m.x, m.y + 0.3, m.z, m.crumbs(), 8, 1, m.random);
        out.addAll(m.leaves());
        return out;
    }

    /** Somebody threw something that does more than fall. */
    public void thrown(com.example.abyss.item.Loose l, Quarry by) {
        wiles.thrown(l, by);
    }

    /** How fast somebody gets on at a place, of how fast they would: less among thorns. */
    public float pace(double x, double y, double z) {
        return wiles.pace(x, y, z) * nets.pace(x, y, z);
    }

    /** What has been heard lately, and where. */
    public Noises noises() {
        return noises;
    }

    /** Whether a net has hold of somebody, so that they don't get on. */
    public boolean held(Quarry q) {
        Nets.Grip g = nets.grip(q);
        return g != null && g.caught;
    }

    /** The flights of small birds there are near by. */
    List<Sweeps.Stream> flocks() {
        return swarms.near();
    }

    /** Something came down on a flock out of the air. */
    void stooped(int flock, double dx, double dy, double dz) {
        swarms.stooped(flock, dx, dy, dz);
    }

    /** Whether somebody who stood there would have one of the strands that stick across them. */
    public boolean sticks(double x, double y, double z) {
        return nets.sticks(x, y, z);
    }

    /** A turn of silk goes that was round somebody. */
    public void snaps(double x, double y, double z) {
        bits.burst(x, y, z, Nets.SILK, 5, 1.1f, random);
        keeper.sound(Sound.NET_TWANG, x, y, z, 0.35f, 1.7f + 0.3f * random.nextFloat());
    }

    /** For a film: what a spinner does once it lets somebody hang, from 0, off up the wall, to 1, back to the middle; below 0 for whatever it likes. */
    public float likes = -1;

    /** Whether the bottom of the abyss blew just now. */
    public boolean erupts() {
        for (Noises.Noise n : lately) {
            if (n.sound() == Sound.ERUPTION_BURST) {
                return true;
            }
        }
        return false;
    }

    /** Something went off there. */
    public void blast(double x, double y, double z, float radius) {
        swarms.blast(x, y, z);
        for (Mob m : List.copyOf(all)) {
            double d = Math.sqrt((m.x - x) * (m.x - x) + (m.y + 0.6 - y) * (m.y + 0.6 - y) + (m.z - z) * (m.z - z));
            double far = radius * 2.1;
            if (d < far && !m.gone()) {
                boolean was = m.dead;
                m.hurt((float) (190 * (1 - d / far)), m.x - x, m.z - z, null);
                if (m.dead) {
                    m.torn |= !was;
                } else if (d < far * 0.75 && m.weight() < 8) {
                    m.dazes((float) (2.6 * (1 - d / far)) + 0.6f, 0, 0, 0); // it doesn't know where it is
                }
            }
        }
    }

    /** Nobody is where they were: whoever was after them has lost them. */
    public void forget(Quarry q) {
        trails.get(q).forget();
    }

    /** How near something is that hunts, 0 for nothing to 1: what else lives there holds its breath. */
    public float dread(double x, double y, double z) {
        double most = 0;
        for (Mob m : all) {
            if (m.hunts() && !m.dead) {
                double d = Math.sqrt((m.x - x) * (m.x - x) + (m.y - y) * (m.y - y) + (m.z - z) * (m.z - z));
                most = Math.max(most, 1.4 - d / 32);
            }
        }
        return (float) Math.clamp(most, 0, 1);
    }

    // ------------------------------------------------------------------ being seen

    /** @param glare how far a light shines that whoever looks holds, for eyes that give it back */
    public void frame(double cx, double cy, double cz, Stage stage, List<com.example.abyss.render.ModelRenderer.Instance> models, float alpha, float glare) {
        shown = alpha;
        for (Mob m : all) {
            m.carries(models, cx, cy, cz, alpha);
        }
        for (Mob m : all) {
            boolean shines = day < 0.4f && glare > 0 && Math.abs(m.x - cx) + Math.abs(m.z - cz) < glare * 1.2 && Math.cos(Math.atan2(cz - m.z, cx - m.x) - m.yaw) > 0.3;
            m.show(stage, cx, cy, cz, alpha, shines);
        }
        swarms.frame(cx, cy, cz, breathed(), clock, stage);
        wiles.show(stage, cx, cy, cz);
        nets.show(stage, cx, cy, cz);
        bits.show(stage, cx, cy, cz);
    }

    /** The small plants on those that carry some, near a place. */
    public void tufts(com.example.abyss.render.Planting to, double cx, double cy, double cz) {
        for (Mob m : all) {
            m.tufts(to, cx, cy, cz, shown);
        }
    }

    public void lights(Lights to) {
        for (Mob m : all) {
            m.lights(to);
        }
    }

    // ------------------------------------------------------------------ keeping it

    public void write(DataOutput out) throws IOException {
        out.writeInt(2);
        for (Map<Long, Double> map : List.of(died, robbed)) {
            map.values().removeIf(when -> age - when > BACK);
            out.writeInt(map.size());
            for (Map.Entry<Long, Double> e : map.entrySet()) {
                out.writeLong(e.getKey());
                out.writeDouble(e.getValue());
            }
        }
        // What they carry of somebody's lies where they live, should the world be opened again without them.
        List<Mob> carry = all.stream().filter(m -> !m.keeps().isEmpty()).toList();
        out.writeInt(carry.stream().mapToInt(m -> m.keeps().size()).sum());
        for (Mob m : carry) {
            for (Item i : m.keeps()) {
                out.writeDouble(m.home.x());
                out.writeDouble(m.home.y() + 0.5);
                out.writeDouble(m.home.z());
                i.write(out);
            }
        }
        hurts.values().removeIf(h -> age - h.when > BACK);
        Map<Long, Hurt> now = new HashMap<>(hurts);
        for (Mob m : all) {
            if (!m.dead && !pictured && m.flesh != null && m.hurt > 0) {
                now.put(slot(m), new Hurt(age, m.hurt, m.flesh));
            }
        }
        out.writeInt(now.size());
        for (Map.Entry<Long, Hurt> e : now.entrySet()) {
            out.writeLong(e.getKey());
            out.writeDouble(e.getValue().when);
            out.writeFloat(e.getValue().hurt);
            e.getValue().flesh.write(out);
        }
    }

    public void read(DataInput in) throws IOException {
        int saved = in.readInt();
        for (Map<Long, Double> map : List.of(died, robbed)) {
            map.clear();
            for (int n = in.readInt(); n > 0; n--) {
                map.put(in.readLong(), in.readDouble());
            }
        }
        for (int n = in.readInt(); n > 0; n--) {
            double x = in.readDouble();
            double y = in.readDouble();
            double z = in.readDouble();
            Item i = Item.read(in);
            if (i != null) {
                keeper.drop(i, x, y, z, 0, 0, 0);
            }
        }
        hurts.clear();
        for (int n = saved > 1 ? in.readInt() : 0; n > 0; n--) {
            hurts.put(in.readLong(), new Hurt(in.readDouble(), in.readFloat(), com.example.abyss.life.Flesh.read(in)));
        }
    }

    // ------------------------------------------------------------------ for pictures, clips and checks

    /** Takes everything away and leaves it so: whatever is put there from now on is all there is. */
    public void empty() {
        all.clear();
        byHome.clear();
        pictured = true;
        bold = still = false;
    }

    /** It is as it would be again. */
    public void natural() {
        if (pictured) {
            all.clear();
            byHome.clear();
            pictured = bold = still = false;
            looked = -99;
        }
    }

    /** Puts one home of a kind somewhere, by its name; how many came. */
    public int put(String kind, double x, double y, double z, double along, long seed) {
        Home h = new Home(-1 - byHome.size() - seed * 64, Home.Kind.valueOf(kind), x, y, z, along, seed);
        List<Mob> there = new ArrayList<>();
        byHome.put(h.key(), there);
        put(h, there);
        return there.size();
    }

    /** One of them as it is just now. */
    public record Seen(String kind, long home, int slot, double x, double y, double z, double yaw, boolean dead, String does, float hurt) {
    }

    List<Mob> mobs() {
        return all;
    }

    public List<Seen> all() {
        return all.stream().map(m -> new Seen(m.home.kind().name(), m.home.key(), m.slot, m.x, m.y, m.z, m.yaw, m.dead, m.doing(), m.hurt)).toList();
    }

    /**
     * For films: one more kite, at home so high over the net somebody hangs near.
     *
     * @param at    where it is now, x, y, z
     * @param dives where it comes down, without a look at the net, or null
     */
    public Seen kite(double up, double[] at, double[] dives, int slot) {
        com.example.abyss.world.gen.throat.Weave net = nets.of(new Home(0, Home.Kind.NETSPINNER, 0, at[1], 0, 0, 0));
        double a = Math.atan2(at[2], at[0]);
        double r = com.example.abyss.world.gen.throat.ThroatGenerator.wallAt((int) (net.rim + up), (float) a) - 1.5;
        Kite k = new Kite(this, new Home(990_001, Home.Kind.KITES, Math.cos(a) * r, net.rim + up, Math.sin(a) * r, a, 17), slot);
        k.place();
        k.x = k.wasX = at[0];
        k.y = k.wasY = at[1];
        k.z = k.wasZ = at[2];
        k.loosed();
        if (dives != null) {
            k.dives(dives[0], dives[1], dives[2]);
            k.yaw = k.wasYaw = Math.atan2(dives[2] - at[2], dives[0] - at[0]);
        }
        all.add(k);
        return new Seen(k.home.kind().name(), k.home.key(), k.slot, k.x, k.y, k.z, k.yaw, false, k.doing(), 0);
    }

    /** For pictures and films: those of a kind are hungry from now on. */
    public void starve(String kind) {
        for (Mob m : all) {
            if (m instanceof Deep d && m.home.kind().name().equals(kind)) {
                d.food = 0.2f;
            }
        }
    }

    /** Where homes of each kind are near a place. */
    public List<Seen> homes(double x, double y, double z, double within, double high) {
        List<Home> all = new ArrayList<>(homes.near(x, y, z, within, high));
        for (Home there : dens.all(x, y, z)) {
            Home h = dens.now(there); // some of them go round
            if (Math.abs(h.y() - y) < high && Math.hypot(h.x() - x, h.z() - z) < within) {
                all.add(h);
            }
        }
        return all.stream().map(h -> new Seen(h.kind().name(), h.key(), 0, h.x(), h.y(), h.z(), h.along(), false, "", 0)).toList();
    }

    /** Turns one round, for a picture. */
    public void turn(int nr, double yaw) {
        Mob m = all.get(nr);
        m.yaw = m.wasYaw = yaw;
    }

    /** What they have left lying near a place, and what else does: the same list as long as nothing changes. */
    public List<com.example.abyss.item.Finds.Find> lying(double x, double y, double z, List<com.example.abyss.item.Finds.Find> more) {
        return strewn.near(x, y, z, more);
    }

    /** What of them somebody can hold on to that goes up a wall: where, and how fast it lifts them, as {@code Play.climbs} has it. */
    public boolean grip(double x, double y, double z, double[] out) {
        for (Mob m : mobs()) {
            if (m instanceof Climber c && c.holds(x, y, z, out)) {
                return true;
            }
        }
        return false;
    }

    /** Hurts one, whoever did it. */
    public void hurt(int nr, float harm, double dx, double dz, Quarry by) {
        all.get(nr).hurt(harm, dx, dz, by);
    }
}
