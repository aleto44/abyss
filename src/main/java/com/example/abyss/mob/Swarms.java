package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Stage;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;
import java.util.ArrayList;
import java.util.List;

/**
 * What goes up and down the whole shaft in its thousands and its millions, {@link Risers} and {@link Sweeps}, as far as anybody or anything there has to do with
 * it. Both are formulas of the clock; what is here is what stands in their way: lamps that make a hole in the one, rooms neither gets into, and whoever is on a ledge
 * when the other comes past.
 */
public final class Swarms {

    /** How many holes and dark places there can be at once, and how many heights the Risers' thickness is given at. */
    public static final int HOLES = 8;
    public static final int HEIGHTS = 32;
    /** So far up and down from whoever looks those reach, in blocks. */
    public static final float REACHES = 320;
    /** The room round whoever looks in which it is known what is out in the open: cells to a side, and how wide one is. */
    public static final int CELLS = 32;
    public static final int CELL = 2;

    private final Pit pit;
    private final Sweeps sweeps;
    /** Those of them that stay where they are. */
    final Wheels wheels;
    /** Those the breath got hold of, one by one. */
    final Blown blown = new Blown();
    /** How high whoever they are drawn for is, and somebody else's height who is asked about. */
    private double eye;
    private double eyeX;
    private double eyeZ;
    private final Risers risers = new Risers();

    // For whoever draws them.
    /** The Risers' thickness from {@link #REACHES} below whoever looks to as far above. */
    public final float[] thick = new float[HEIGHTS];
    public double risen;
    public boolean rises;
    /** Where they keep away from: x, y, z in the world and how far. */
    public final float[] holes = new float[HOLES * 4];
    public int holed;
    /** Where something large is among them, and they go dark. */
    public final float[] darks = new float[HOLES * 4];
    public int darkened;
    public List<Sweeps.Stream> flying = List.of();
    /** 255 for a cell in the open, 0 for one inside something; the corner it starts at, and a number that changes with it. */
    public final byte[] open = new byte[CELLS * CELLS * CELLS];
    public int openX;
    public int openY;
    public int openZ;
    public int openNr;

    private final boolean[] solid = new boolean[CELLS * CELLS * CELLS];
    private int slice = CELLS + 1;
    private int nextX;
    private int nextY;
    private int nextZ;
    private double looked = -99;

    private List<Sweeps.Stream> now = List.of();
    private double asked = -1;
    private final double[] to = new double[6];
    private float whirs;
    private final java.util.Map<Quarry, Float> swept = new java.util.IdentityHashMap<>();
    private final java.util.Map<Quarry, Float> among = new java.util.IdentityHashMap<>();
    private final List<Perch> perches = new ArrayList<>();
    private Sweeps.Roost of;
    private int tried;

    private record Perch(Hold on, double o, float size, float turn) {
    }

    Swarms(Pit pit, long seed) {
        this.pit = pit;
        sweeps = new Sweeps(seed);
        wheels = new Wheels(seed);
    }

    private double clock;
    private final Seats.All seats = new Seats.All();
    /** Those that sit near whoever looks. */
    private final List<Sweeps.Stream> down = new ArrayList<>();

    /** Has all that sit anywhere near find their places at once, the next time they are drawn: for films, which begin with them there. */
    public void seated() {
        seats.hurries = true;
    }

    /** Finds those that come down somewhere what they sit on. */
    private void settle(double cx, double cy, double cz, double age) {
        seats.begins();
        down.clear();
        double[] home = new double[4];
        for (Sweeps.Stream s : flying) {
            if (s.site == null || s.seed >= Wheels.COMING) {
                continue;
            }
            Wheels.Flock f = wheels.flock(s.seed);
            if (s.seed == Wheels.GUEST) {
                wheels.home(f, age, home);
            } else {
                home[0] = s.site.x();
                home[1] = s.site.y();
                home[2] = s.site.z();
            }
            s.seats = seats.of(pit, f, s, cx, cy, cz, home);
            if (Wheels.braces(f) && s.lands > 1) {
                // Whoever has no place yet, since what they sit on isn't there or is too far off, is less and less to be seen: in that wind nobody hovers about by the wall.
                double all = f.many() * Wheels.PARTIES[s.party] * (1 - wheels.lost(s.seed, s.party, age));
                double hover = Math.max(1 - (s.lands - 1) / 7, s.off / 5);
                s.many = (int) Math.min(all, Math.max(s.seats == null ? 0 : s.seats.many, all * Math.clamp(hover, 0, 1)));
            }
            if (s.seats != null) {
                down.add(s);
            }
        }
    }

    /** Whoever comes too near to those that sit puts them up: sooner if they come fast. So does whatever large thing walks past. */
    private void flushes(double age) {
        for (Sweeps.Stream s : down) {
            if (!s.sits() || wheels.lost(s.seed, s.party, age) > 0) {
                continue;
            }
            boolean off = false;
            for (Quarry q : pit.quarries) {
                off |= q.there() && s.seats.near(q.x(), q.y() + 1, q.z()) < 7 + 1.6 * Math.min(8, q.speed());
            }
            for (Mob m : pit.mobs()) {
                // Whoever clings there next to them, out of the same wind, bothers nobody.
                off |= m.weight() >= 0.3f && (!Wheels.braces(wheels.flock(s.seed)) || Deep.far(m.vx, m.vy, m.vz) > 1.5) && !(m instanceof OldOne) && !m.gone() && Deep.far(m.x - s.seats.x, m.y - s.seats.y, m.z - s.seats.z) < 60 && s.seats.near(m.x, m.y + 1, m.z) < 4 + m.reach();
            }
            if (off && Wheels.braces(wheels.flock(s.seed))) {
                scatters(s, age); // those of the Throat sit because it blows, or is about to
            } else if (off) {
                wheels.puts(s, age);
                pit.keeper.sound(Sound.SWEEPS_PASS, s.seats.x, s.seats.y + 2, s.seats.z, 1.1f, 0.9f + pit.random.nextFloat() * 0.2f);
                // The others there see that, and are off as well.
                for (Sweeps.Stream o : down) {
                    if (o != s && o.sits() && Deep.far(o.seats.x - s.seats.x, o.seats.y - s.seats.y, o.seats.z - s.seats.z) < 45) {
                        wheels.puts(o, age + 0.4 + 0.5 * pit.random.nextFloat());
                    }
                }
                asked = -1;
            }
        }
    }

    /** Where those are that the breath has, all in all; or null. */
    public double[] swept() {
        return blown.middle();
    }

    /**
     * A party that sat out the wind in the Throat is put up all the same: from now on every one of them is on its own, and the others next to it are off as well. Those
     * nearest to whatever it was go first.
     */
    private void scatters(Sweeps.Stream s, double age) {
        Quarry by = null;
        for (Quarry q : pit.quarries) {
            by = q.there() && (by == null || s.seats.near(q.x(), q.y(), q.z()) < s.seats.near(by.x(), by.y(), by.z())) ? q : by;
        }
        for (Sweeps.Stream o : down) {
            if (o.seats == null || !o.sits() || wheels.lost(o.seed, o.party, age) > 0 || o != s && Deep.far(o.seats.x - s.seats.x, o.seats.y - s.seats.y, o.seats.z - s.seats.z) > 45) {
                continue;
            }
            wheels.loses(o.seed, o.party, age);
            Seats t = o.seats;
            for (int i = 0; i < t.many; i++) {
                double x = t.x + t.at[i * 8];
                double y = t.y + t.at[i * 8 + 1];
                double z = t.z + t.at[i * 8 + 2];
                float nx = t.at[i * 8 + 4];
                float ny = t.at[i * 8 + 5];
                float nz = t.at[i * 8 + 6];
                float size = 0.85f + 0.35f * pit.random.nextFloat();
                double comes = Math.clamp((o.lands - 11 * pit.random.nextDouble()) / 3.2, 0, 1);
                if (comes < 1) {
                    // Not quite down yet: off from where it is in the air.
                    double out = 0.5 + 3.5 * (1 - comes);
                    blown.add(x + nx * out, y + ny * out, z + nz * out, t.at[i * 8 + 3], nx, ny, nz, size, 0.01f);
                } else {
                    rises(x, y, z, t.at[i * 8 + 3], nx, ny, nz, size, by);
                }
            }
        }
        cries(s.seats.x, s.seats.y, s.seats.z);
        asked = -1;
    }

    private void rises(double x, double y, double z, float yaw, float nx, float ny, float nz, float size, Quarry by) {
        double far = by == null ? 12 : Math.min(60, Deep.far(x - by.x(), y - by.y(), z - by.z()));
        blown.add(x, y, z, yaw, nx, ny, nz, size, (float) (0.05 + far / 32 + 0.5 * pit.random.nextFloat()));
    }

    private void cries(double x, double y, double z) {
        pit.keeper.sound(Sound.SWEEPS_PASS, x, y + 2, z, 1.2f, 1.05f + pit.random.nextFloat() * 0.2f);
        pit.keeper.sound(Sound.SWEEPS_PASS, x, y - 4, z, 1, 0.8f + pit.random.nextFloat() * 0.2f);
    }

    /** So near to somebody who moves the ones that sleep or wait on the Throat's wall are off as well, if they have to sit out the wind; and so far round that all others. */
    private static final double WAKES = 5;
    private static final double SPREADS = 17;

    private void wakes() {
        for (Quarry q : pit.quarries) {
            if (!q.there() || q.speed() < 0.5 || !gale(q.y())) {
                continue;
            }
            boolean near = false;
            for (Perch p : perches) {
                near |= Deep.far(p.on.x() - q.x(), p.on.y() - q.y() - 1, p.on.z() - q.z()) < WAKES;
            }
            boolean ours = beds >= 0 && beds != Wheels.GUEST && Wheels.braces(wheels.flock(beds)); // they sleep on rock, all of them
            for (int i = 0; i < sleepers.size() && ours && !near; i++) {
                Hold h = sleepers.get(i).on;
                near = Deep.far(h.x() - q.x(), h.y() - q.y() - 1, h.z() - q.z()) < WAKES;
            }
            if (!near) {
                continue;
            }
            perches.removeIf(p -> up(p.on, p.size, q));
            if (ours) {
                sleepers.removeIf(p -> up(p.on, p.size, q));
            }
            cries(q.x(), q.y(), q.z());
        }
    }

    private boolean up(Hold h, float size, Quarry q) {
        if (Deep.far(h.x() - q.x(), h.y() - q.y() - 1, h.z() - q.z()) > SPREADS) {
            return false;
        }
        rises(h.x(), h.y(), h.z(), 0, h.nx(), h.ny(), h.nz(), size, q);
        return true;
    }

    /** Whether it blows at a height of the Throat as nothing with wings can stand, or will before they could be down again. */
    private boolean gale(double y) {
        return y < com.example.abyss.world.gen.throat.ThroatGenerator.TOP && y > com.example.abyss.world.gen.throat.ThroatGenerator.BOTTOM && com.example.abyss.world.air.Breath.gale(pit.keeper.seconds(),
                (float) ((y - com.example.abyss.world.gen.throat.ThroatGenerator.BOTTOM) / (com.example.abyss.world.gen.throat.ThroatGenerator.TOP - com.example.abyss.world.gen.throat.ThroatGenerator.BOTTOM)), Deep.BRACES);
    }

    private List<Sweeps.Stream> now() {
        double age = pit.breathed();
        if (asked != age) {
            asked = age;
            now = sweeps.flying(age, clock);
            wheels.flying(now, age, clock, eyeX, eye, eyeZ, 420, false);
        }
        return now;
    }

    /** How much of what is small and drifts or flies is at a place, for whatever eats that: 0 for none, 1 for a mouthful with every turn. */
    float shoal(double x, double y, double z) {
        return (float) Math.max(Risers.thick(y, pit.hour), 1.2 * Sweeps.thick(now(), x, y, z, to));
    }

    List<Sweeps.Stream> near() {
        return now();
    }

    void stooped(int flock, double dx, double dy, double dz) {
        wheels.stooped(flock, dx, dy, dz, pit.breathed());
    }

    public void blast(double x, double y, double z) {
        sweeps.blast(x, y, z, pit.breathed(), clock);
        wheels.blast(x, y, z, pit.breathed(), clock);
        for (Sweeps.Stream s : down) {
            if (s.seats != null && s.sits() && Wheels.braces(wheels.flock(s.seed)) && wheels.lost(s.seed, s.party, pit.breathed()) == 0 && s.seats.near(x, y, z) < 70) {
                scatters(s, pit.breathed()); // nobody holds on through that
            }
        }
        asked = -1;
    }

    /** A tick. @param time the time of day, in seconds */
    void tick(float dt, double time) {
        clock = time;
        whirs -= dt;
        if (!pit.quarries.isEmpty()) {
            Quarry q = pit.quarries.getFirst();
            eyeX = q.x();
            eye = q.y();
            eyeZ = q.z();
        }
        flushes(pit.breathed());
        wakes();
        blown.tick(pit, dt, pit.breathed());
        for (Quarry q : pit.quarries) {
            if (!q.there() || q.y() < -11400 || q.y() > 200) {
                continue;
            }
            sweeps(q, dt);
            if (Risers.thick(q.y(), pit.hour) > 0.1 && q.y() < -20) {
                float was = among.merge(q, dt, Float::sum);
                if (was > 2 && was - dt <= 2) {
                    q.meets(Creature.RISERS, false);
                }
                if (was > 8 && was - dt <= 8 && Risers.thick(q.y(), pit.hour) > 0.4) {
                    q.meets(Creature.RISERS, true);
                }
            }
        }
    }

    /** They pour past, and whoever stands out there and holds on to nothing goes along. */
    private void sweeps(Quarry q, float dt) {
        double much = Sweeps.thick(now(), q.x(), q.y() + 1, q.z(), to);
        float was = swept.getOrDefault(q, 0f);
        if (much < 0.06) {
            swept.put(q, Math.max(0, was - dt * 0.2f));
            hears(q);
            return;
        }
        // In a crack, or behind anything, they go by outside.
        double d = Math.max(0.1, Deep.far(to[3] - q.x(), to[4] - q.y() - 1, to[5] - q.z()));
        double bx = -to[0] / 19;
        double by = -to[1] / 19;
        double bz = -to[2] / 19;
        double wind = pit.cast(q.x(), q.y() + 1, q.z(), bx, by, bz, 5);
        double side = d < 1 ? 5 : pit.cast(q.x(), q.y() + 1, q.z(), (to[3] - q.x()) / d, (to[4] - q.y() - 1) / d, (to[5] - q.z()) / d, 5);
        float hits = (float) (much * Math.min(1, Math.max(0, wind - 0.8) / 3) * Math.min(1, side / 4));
        q.meets(Creature.SWEEPS, hits > 0.2);
        if (whirs <= 0) {
            whirs = 0.16f;
            pit.keeper.sound(Sound.SWEEPS_PASS, q.x() + (to[3] - q.x()) * 0.3, q.y() + 2, q.z() + (to[5] - q.z()) * 0.3, 0.5f + (float) much * 0.6f, 0.85f + pit.random.nextFloat() * 0.35f);
        }
        if (hits > 0.12f) {
            swept.put(q, Math.min(1, was + dt * hits * 0.7f));
            if (was < 0.05f) {
                q.notes("They are all round you, all wings. Hold on.");
            }
            double x = to[0];
            double y = to[1] * 0.35;
            double z = to[2];
            float firm = hits * 0.8f;
            if (q.y() > Pit.GENTLE) {
                // On the Edge they jostle, and that is all: never towards the shaft.
                double r = Math.max(1, Math.hypot(q.x(), q.z()));
                double in = Math.min(0, (x * q.x() + z * q.z()) / r);
                x -= q.x() / r * in;
                z -= q.z() / r * in;
                firm *= 0.35f;
                y = 0;
            }
            q.hauled((float) x * 0.55f, (float) y * 0.4f, (float) z * 0.55f, firm);
            if (pit.random.nextFloat() < dt * 9 * hits) {
                double a = pit.random.nextDouble() * 6.28;
                pit.bits.draw(q.x() + Math.cos(a) * 0.8 - to[0] * 0.05, q.y() + 0.4 + pit.random.nextDouble() * 1.5, q.z() + Math.sin(a) * 0.8 - to[2] * 0.05,
                        q.x() + Math.cos(a) * 0.9 + to[0] * 0.2, q.y() + 1 + pit.random.nextDouble() + to[1] * 0.2, q.z() + Math.sin(a) * 0.9 + to[2] * 0.2, 0.4f, 0x3a3a40);
            }
        }
    }

    /** From far off they are a rush in the air. */
    private void hears(Quarry q) {
        if (whirs > 0) {
            return;
        }
        double least = 130;
        double[] p = new double[4];
        for (Sweeps.Stream s : now()) {
            double u = Sweeps.near(s, q.x(), q.y(), q.z());
            double o = (s.since - u * s.flies) / s.leaves;
            if (!s.round && o > -0.1 && o < 1.1) {
                s.place(u, p);
                least = Math.min(least, Deep.far(p[0] - q.x(), p[1] - q.y(), p[2] - q.z()));
                if (least < 90 && pit.clear(q.x(), q.y() + 1.6, q.z(), p[0], p[1], p[2])) {
                    q.meets(Creature.SWEEPS, false);
                }
            }
        }
        whirs = 0.3f;
        if (least < 130) {
            pit.keeper.sound(Sound.SWEEPS_PASS, p[0], p[1], p[2], (float) (1 - least / 140), 0.7f + pit.random.nextFloat() * 0.3f);
        }
    }

    /** How many Risers there are at a height, from nothing to 1. */
    public static double thick(double y, double hour) {
        return Risers.thick(y, hour);
    }

    /** For a picture: a place so far along the way of a flock on one of its flights up. */
    public static double[] way(long seed, int flock, long breath, double part) {
        double[] out = new double[4];
        new Sweeps(seed).flight(flock, breath, true, false).place(part, out);
        return out;
    }

    /** For a picture: where so much of a flock that flies has gone past, 0 to 1, and how fast it goes; null when none of it flies. */
    public double[] midst(int flock, double part) {
        for (Sweeps.Stream s : now()) {
            double u = s.at(part);
            if (s.seed == flock && !Double.isNaN(u)) {
                double[] p = new double[4];
                double[] q = new double[4];
                s.place(u, p);
                s.place(Math.min(1, u + 0.02), q);
                return new double[]{p[0], p[1], p[2], q[0] - p[0], q[1] - p[1], q[2] - p[2]};
            }
        }
        return null;
    }

    /** For a picture: where one of those that stay sleeps, and how high over it they fly. */
    public double[] nest(int flock, double age) {
        wheels.ready();
        Wheels.Flock f = wheels.all().stream().filter(o -> o.nr() == flock).findFirst().orElseThrow();
        double[] at = new double[4];
        if (flock == Wheels.GUEST) {
            pit.homes(0, com.example.abyss.world.water.OceaniaSea.LEVEL, 0, 1, 1);
            pit.parting().settle();
        }
        wheels.home(f, age, at);
        at[3] = f.up();
        return at;
    }

    /** For a picture: where all of one of those that stay come down next, which way is out of that, and seconds from an age of the world until then. */
    public double[] lands(int flock, double age) {
        wheels.ready();
        Wheels.Flock f = wheels.flock(flock);
        for (double t = age; ; t++) {
            Wheels.Site s = wheels.comes(f, t);
            if (s != null) {
                return new double[]{s.x(), s.y(), s.z(), s.nx(), s.ny(), s.nz(), t - age};
            }
        }
    }

    /** For a picture: seconds from an age of the world until one of those that stay next goes several ways at once. */
    public double splits(int flock, double age) {
        wheels.ready();
        Wheels.Flock f = wheels.flock(flock);
        double t = age;
        while (!wheels.splits(f, t)) {
            t++;
        }
        return t - age;
    }

    /** For a picture: the middle of all of a flock that are up, wherever they have got to; or null. */
    public double[] middle(int flock) {
        double[] sum = new double[4];
        double[] p = new double[4];
        for (Sweeps.Stream s : now()) {
            if (s.seed == flock) {
                // Those that come down count for less and less, and for more again once they are off.
                double up = s.site == null ? 1 : Math.clamp(Math.max(-s.lands / 12, s.off / 8), 0, 1);
                s.place(0.5, p);
                for (int i = 0; i < 3; i++) {
                    sum[i] += p[i] * up;
                }
                sum[3] += up;
            }
        }
        return sum[3] < 0.01 ? null : new double[]{sum[0] / sum[3], sum[1] / sum[3], sum[2] / sum[3]};
    }

    /** For a picture: where the flock sits that lives nearest to a height. */
    public double[] sits(int flock, double age, double time) {
        Sweeps.Roost r = sweeps.sits(flock, age, time);
        return new double[]{r.x(), r.y(), r.z()};
    }

    public int from(double y) {
        return sweeps.nearest(y);
    }

    /** Gets ready what is drawn of them for whoever looks from a place. */
    public void frame(double cx, double cy, double cz, double age, double time, Stage stage) {
        clock = time;
        if (pit.pictured()) {
            wheels.ready();
        }
        flying = sweeps.flying(age, time);
        wheels.flying(flying, age, time, cx, cy, cz, 1500, true);
        settle(cx, cy, cz, age);
        sleeps(cx, cy, cz, age, time, stage);
        double hour = com.example.abyss.world.air.Day.hourOf(time);
        risen = Risers.risen(hour);
        rises = false;
        for (int i = 0; i < HEIGHTS; i++) {
            thick[i] = (float) Risers.thick(cy - REACHES + 2 * REACHES * i / (HEIGHTS - 1), hour);
            rises |= thick[i] > 0;
        }
        holed = darkened = 0;
        if (rises) {
            shapes(cx, cy, cz);
            risers.show(stage, cx, cy, cz, hour, age, holes, holed, pit);
            room(cx, cy, cz, age);
        }
        roosts(cx, cy, cz, age, time, stage);
        blown.show(stage, cx, cy, cz, age);
    }

    /** How much light the Risers give where whoever looks is, 0 to 1. */
    public float light() {
        return rises ? Math.min(1, (thick[HEIGHTS / 2 - 1] + thick[HEIGHTS / 2]) / 2) : 0;
    }

    /** Lamps drive them off, and something large among them is dark. */
    private void shapes(double cx, double cy, double cz) {
        for (Quarry q : pit.quarries) {
            if (q.there() && holed < HOLES) {
                double r = q.glare() > 0 ? 4.5 + q.glare() * 0.14 : 1.5;
                hole(q.x(), q.y() + 1.2, q.z(), r);
            }
        }
        for (Keeper.Bait b : pit.keeper.burning(cx, cy, cz, 60)) {
            hole(b.x(), b.y(), b.z(), 1.5 + b.far() * 0.14);
        }
        for (Mob m : pit.mobs()) {
            if (m.weight() >= 0.4f && darkened < HOLES && !m.gone() && Deep.far(m.x - cx, m.y - cy, m.z - cz) < 260) {
                double r = 1.2 + m.reach() * 1.25;
                darks[darkened * 4] = (float) m.x;
                darks[darkened * 4 + 1] = (float) (m.y + m.tall() * 0.5);
                darks[darkened * 4 + 2] = (float) m.z;
                darks[darkened++ * 4 + 3] = (float) r;
            }
        }
    }

    private void hole(double x, double y, double z, double r) {
        if (holed < HOLES) {
            holes[holed * 4] = (float) x;
            holes[holed * 4 + 1] = (float) y;
            holes[holed * 4 + 2] = (float) z;
            holes[holed++ * 4 + 3] = (float) r;
        }
    }

    // ------------------------------------------------------------------ what is out in the open

    /** Finds out, a piece at a time, which places round whoever looks the shaft's air goes through: none of them drifts through a wall into a room. */
    private void room(double cx, double cy, double cz, double age) {
        int gx = Math.floorDiv((int) Math.floor(cx), CELL) * CELL - CELLS / 2 * CELL;
        int gy = Math.floorDiv((int) Math.floor(cy), CELL) * CELL - CELLS / 2 * CELL;
        int gz = Math.floorDiv((int) Math.floor(cz), CELL) * CELL - CELLS / 2 * CELL;
        boolean far = Math.abs(gx - openX) + Math.abs(gy - openY) + Math.abs(gz - openZ) > 6;
        if (slice > CELLS && (far || age - looked > 3 || age < looked)) {
            boolean lost = Math.abs(gx - openX) + Math.abs(gy - openY) + Math.abs(gz - openZ) > 40;
            nextX = gx;
            nextY = gy;
            nextZ = gz;
            slice = 0;
            looked = age;
            if (lost) { // all of it now
                while (slice <= CELLS) {
                    slice();
                }
                return;
            }
        }
        if (slice <= CELLS) {
            slice();
            slice();
        }
    }

    private void slice() {
        if (slice > CELLS) {
            return;
        }
        if (slice < CELLS) {
            int z = nextZ + slice * CELL + 1;
            for (int j = 0; j < CELLS; j++) {
                for (int i = 0; i < CELLS; i++) {
                    int id = pit.world.getBlock(nextX + i * CELL + 1, nextY + j * CELL + 1, z);
                    solid[(slice * CELLS + j) * CELLS + i] = id >= 0 && id != VoxelType.FINE.ordinal() && VoxelType.isSolid(id);
                }
            }
            slice++;
            return;
        }
        slice++;
        openX = nextX;
        openY = nextY;
        openZ = nextZ;
        openNr++;
        for (int k = 0; k < CELLS; k++) {
            for (int j = 0; j < CELLS; j++) {
                for (int i = 0; i < CELLS; i++) {
                    double x = openX + i * CELL + 1;
                    double z = openZ + k * CELL + 1;
                    double r = Math.max(1, Math.hypot(x, z));
                    boolean free = !solid[(k * CELLS + j) * CELLS + i] && (free(i, j, k, -x / r, 0, -z / r) || free(i, j, k, 0, 1, 0) || free(i, j, k, -x / r * 0.7, 0.7, -z / r * 0.7));
                    open[(k * CELLS + j) * CELLS + i] = (byte) (free ? 255 : 0);
                }
            }
        }
    }

    private boolean free(int i, int j, int k, double dx, double dy, double dz) {
        for (int n = 1; n < 9; n++) {
            int a = (int) Math.round(i + dx * n);
            int b = (int) Math.round(j + dy * n);
            int c = (int) Math.round(k + dz * n);
            if (a < 0 || b < 0 || c < 0 || a >= CELLS || b >= CELLS || c >= CELLS) {
                return true;
            }
            if (solid[(c * CELLS + b) * CELLS + a]) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ those that sit

    /** One that sleeps: on a face, or with its log or its log's worth of a wood, so far along and across there. */
    private record Sleeper(Hold on, Object piece, double a, double b, double lift, double o, float size, float turn) {
    }

    private final List<Sleeper> sleepers = new ArrayList<>();
    private int beds = -1;
    private int sought;

    /** By night the ones that stay sit where they sleep, close together, and few of them stir. */
    private void sleeps(double cx, double cy, double cz, double age, double time, Stage stage) {
        Wheels.Flock near = null;
        double hour = com.example.abyss.world.air.Day.hourOf(time);
        double[] at = new double[4];
        for (Wheels.Flock f : wheels.all()) {
            if (Math.abs(f.y() - cy) > 160 || Wheels.up(f, age, hour) >= 1) {
                continue;
            }
            wheels.home(f, age, at);
            if (Math.hypot(at[0] - cx, at[2] - cz) < 190) {
                near = f;
            }
        }
        if (near == null || near.nr() != beds) {
            sleepers.clear();
            sought = 0;
            beds = near == null ? -1 : near.nr();
            if (near == null) {
                return;
            }
        }
        wheels.home(near, age, at);
        boolean guest = near.nr() == Wheels.GUEST;
        Mob host = null;
        if (guest) {
            for (Mob m : pit.mobs()) {
                host = m instanceof OldOne ? m : host;
            }
            if (host == null) {
                return;
            }
        }
        for (int i = 0; i < 30 && sought < 1300; i++) {
            java.util.Random d = new java.util.Random(near.nr() * 7919L + sought++ * 104729L);
            float size = 0.85f + 0.35f * d.nextFloat();
            float turn = (d.nextFloat() - 0.5f) * 0.7f;
            if (guest) {
                double[] perch = Grove.perch(d);
                sleepers.add(new Sleeper(null, host, perch[0], perch[2], perch[1], d.nextDouble(), size, turn));
            } else if (near.log() != null) {
                // In rows along the log, all with their heads into the wind.
                double along = Math.clamp(d.nextGaussian() * 5.5, -0.45 * near.log().length(), 0.45 * near.log().length());
                sleepers.add(new Sleeper(null, near.log(), along, (d.nextInt(5) - 2) * near.log().radius() * 0.22, 0, d.nextDouble(), size, turn));
            } else {
                Hold h;
                if (near.strays() == 0) {
                    double l = Math.hypot(near.x(), near.z());
                    double c = near.x() / l;
                    double s = near.z() / l;
                    double side = d.nextGaussian() * 9;
                    h = Hold.onto(pit, near.x() - c * 7 - s * side, near.y() + Math.round(d.nextGaussian() * 3) * 2.6 + 0.2 * d.nextGaussian(), near.z() - s * 7 + c * side, c, 0, s, 40);
                } else {
                    h = Hold.onto(pit, near.x() + d.nextGaussian() * 9, near.y() + 14, near.z() + d.nextGaussian() * 9, 0, -1, 0, 60);
                }
                if (h != null) {
                    sleepers.add(new Sleeper(h, null, 0, 0, 0, d.nextDouble(), size, turn));
                }
            }
        }
        double gone = Wheels.up(near, age, hour); // the more are up, the fewer are left
        for (Sleeper p : sleepers) {
            if (p.o < gone * 1.6) {
                continue;
            }
            Affine a = new Affine();
            float stirs = gone > 0 ? 0.3f : 0.03f;
            float px;
            float py;
            float pz;
            if (p.on != null) {
                px = (float) (p.on.x() - cx);
                py = (float) (p.on.y() - cy);
                pz = (float) (p.on.z() - cz);
                if (p.on.ny() < 0.5f) {
                    Hold.basis(a, px, py, pz, p.on.nx(), p.on.ny(), p.on.nz(), p.turn, 1, p.turn * 0.4, 1 / 26f * p.size);
                } else {
                    sits(a, px, py, pz, p.turn + near.nr(), p.size);
                }
            } else {
                if (!pit.ground().place(p.piece, p.a, p.b, 0.05, pit.keeper.seconds(), at)) {
                    continue;
                }
                px = (float) (at[0] - cx);
                py = (float) (at[1] + p.lift - cy);
                pz = (float) (at[2] - cz);
                sits(a, px, py, pz, (float) at[3] + 1.57f + p.turn, p.size);
            }
            float d2 = px * px + py * py + pz * pz;
            if (d2 < 150 * 150) {
                a.roll(stirs * (float) Math.sin(age * 9 + p.o * 60));
                stage.add(Sweeps.BIRD.figure(), Sweeps.BIRD.figure().colours(), d2 < 144 ? 0 : d2 < 1600 ? 1 : 2, new Affine[]{a}, 1, px, py, pz, 0.3f);
            }
        }
    }

    /** One on something level: half upright, the way it is turned. */
    private static void sits(Affine a, float x, float y, float z, float yaw, float size) {
        a.stand(x, y + 0.11f * size, z, yaw, 1).pitch(0.95f).scale(1 / 26f * size);
    }

    private void roosts(double cx, double cy, double cz, double age, double time, Stage stage) {
        Sweeps.Roost near = null;
        for (Sweeps.Roost r : sweeps.roosts(cy, 90, age, time)) {
            if (Math.hypot(r.x() - cx, r.z() - cz) < 130) {
                near = r;
            }
        }
        if (near == null) {
            if (!perches.isEmpty()) {
                perches.clear();
            }
            of = null;
            return;
        }
        if (of == null || of.flock() != near.flock() || of.high() != near.high()) {
            perches.clear();
            tried = 0;
        }
        of = near;
        // A few more places a frame, until the wall is full.
        for (int i = 0; i < 24 && tried < 1500; i++) {
            java.util.Random d = new java.util.Random(near.flock() * 7919L + (near.high() ? 1 : 0) + tried++ * 104729L);
            // They sit in rows, one beside the other.
            double side = d.nextGaussian() * 17;
            double up = Math.round(d.nextGaussian() * 4.5) * 3.1 + 1.5 * Math.sin(side * 0.31) + 0.2 * d.nextGaussian();
            double c = Math.cos(near.angle());
            double s = Math.sin(near.angle());
            double fx = near.x() - c * 6 - s * side;
            double fy = near.y() + up;
            double fz = near.z() - s * 6 + c * side;
            if (pit.missing(fx + c * 30, fy, fz + s * 30)) {
                tried--;
                break;
            }
            Hold h = Hold.onto(pit, fx, fy, fz, c, 0, s, 96);
            if (h != null && Math.abs(h.ny()) < 0.8) {
                perches.add(new Perch(h, d.nextDouble(), 0.8f + 0.4f * d.nextFloat(), (d.nextFloat() - 0.5f) * 0.5f));
            }
        }
        for (Perch p : perches) {
            if (p.o < near.gone() || p.o > near.back()) {
                continue;
            }
            float px = (float) (p.on.x() - cx);
            float py = (float) (p.on.y() - cy);
            float pz = (float) (p.on.z() - cz);
            float d2 = px * px + py * py + pz * pz;
            if (d2 > 110 * 110) {
                continue;
            }
            // Before they leave they all stir; and those next to whoever climbs there do.
            float stirs = near.gone() > 0 || d2 < 16 ? 0.35f : 0.05f;
            Affine a = Hold.basis(new Affine(), px, py, pz, p.on.nx(), p.on.ny(), p.on.nz(), p.turn, 1, p.turn * 0.4, 1 / 26f * p.size).roll(stirs * (float) Math.sin(age * 9 + p.o * 60));
            stage.add(Sweeps.BIRD.figure(), Sweeps.BIRD.figure().colours(), d2 < 144 ? 0 : d2 < 1600 ? 1 : 2, new Affine[]{a}, 1, px, py, pz, 0.3f);
        }
    }
}
