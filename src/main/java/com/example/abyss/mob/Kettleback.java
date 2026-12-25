package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;
import java.util.List;

/**
 * A kettleback: a boiler on six legs. It goes from vent to vent and drinks, and what it drinks boils in its back, until that is full. Then it whistles, six seconds
 * long, and lets all of it go through seven chimneys, over everything within twenty blocks. It means nobody. But a blow on a full boiler lets it go at once, and
 * farther.
 * <p>
 * It is as long as two houses and as high as three floors: whoever keeps low walks through under it, between feet as wide as a table, and has to mind where it puts them.
 */
final class Kettleback extends Deep {

    enum Does {WALKS, DRINKS, GRAZES, WHISTLES, BLOWS, COOLS}

    private static final Anatomy BODY = BoilerBodies.kettle();
    static final Attack STEAM = new Attack("steam", Cut.Way.BLUNT, false, BoilerBodies.CHIMNEY, 0.7f, true, 9, Attack.Stopped.SLOWED, true, "It whistled first.");
    static final Attack BURST = new Attack("burst", Cut.Way.BLUNT, false, BoilerBodies.CHIMNEY, 1.4f, true, 14, Attack.Stopped.SLOWED, true, "It was full, and somebody hit it.");
    static final Attack TREADS = new Attack("foot", Cut.Way.WEIGHT, false, BoilerBodies.KETTLE_LEG + 1, 2.2f, true, 5, Attack.Stopped.SLOWED, true, "It didn't see you down there.");
    /** Seconds it whistles before it blows, and how long that takes. */
    static final float WHISTLES = 7;
    /** Blocks to one unit of its drawing: about twenty-eight blocks from its snout to its tail. */
    static final float SCALE = 3 / 16f;
    static final float BLOWS = 3.4f;

    /** How far its middle is from what it drinks at. */
    private static final double DRINKS_FROM = 17.6;

    Does does = Does.WALKS;
    /** Seconds left in which a foot that comes down can have somebody under it. */
    private final float[] comes = new float[6];
    private final Legs legs;
    private float left;
    /** How full its boiler is, 0 to 1. */
    float full;
    private boolean early;
    private float shook;
    private Worms at;
    private double toX;
    private double toZ;
    private float drinks;
    private float scalds;
    private float treads;
    private float cold;
    private float frightened;

    Kettleback(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, SCALE);
        Legs.Leg[] l = new Legs.Leg[6];
        for (int k = 0; k < 6; k++) {
            float[] f = BoilerBodies.KETTLE_FEET[k];
            int s = k % 2 == 0 ? 1 : -1;
            l[k] = new Legs.Leg(BoilerBodies.KETTLE_LEG + k * 2, BoilerBodies.KETTLE_LEG + k * 2 + 1, f[0], f[1], f[2], s, 0.4f, 0, (k / 2 + (s > 0 ? 0 : 1)) % 2);
        }
        legs = new Legs(scale, l);
        legs.gait.longest = 0.95f;
        legs.gait.climbs = 3;
        full = 0.2f + 0.5f * (float) home.dice(9);
        toX = home.x();
        toZ = home.z();
    }

    @Override
    boolean place() {
        for (int i = 0; i < 40; i++) {
            double a = home.along() + i * 2.4;
            double r = i * 0.8;
            if (settle(home.x() + Math.cos(a) * r, home.y(), home.z() + Math.sin(a) * r, 6, 14) && !wall(x, y + 6, z) && !Double.isNaN(holds(x, y, z, 4, 3, 4)) && block(x, y - 0.5, z) != VoxelType.LAVA.id() && (pit.pictured() || canStep())) {
                toX = x;
                toZ = z;
                return true;
            }
        }
        return super.place();
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        shook = 1;
        if (does != Does.WHISTLES && does != Does.BLOWS && does != Does.COOLS) {
            // Off, as fast as something this heavy goes, and it spills a little.
            does = Does.WALKS;
            at = null;
            prey = null;
            left = 14;
            frightened = 12;
            double r = Math.max(1, away(fx, fz));
            toX = x + (x - fx) / r * 34;
            toZ = z + (z - fz) / r * 34;
            for (int i = 0; i < 4; i++) {
                steam(random.nextInt(BoilerBodies.FLUES), 6, 1.2, 1.8f);
            }
        }
    }

    @Override
    void minds() {
        super.minds();
        if (does == Does.WALKS && food < HUNGRY && prey != null) {
            toX = prey.x;
            toZ = prey.z;
        }
    }

    /** Worms and crabs, and it doesn't run after either. */
    @Override
    boolean may(Mob m) {
        return !(m instanceof Kettleback);
    }

    @Override
    float ranges() {
        return 40;
    }

    @Override
    void lives(float dt) {
        left -= dt;
        treads -= dt;
        cold -= dt;
        frightened -= dt;
        drinks += ((does == Does.DRINKS || does == Does.GRAZES ? 1 : 0) - drinks) * Math.min(1, dt * 1.6f);
        shook = Math.max(0, shook - dt * 1.4f);
        int put = legs.tick(this, dt, 5.2f, 1.3f);
        for (int k = 0; k < 6; k++) { // up, or just put down
            comes[k] = legs.gait.up(k) ? 0.15f : comes[k] - dt;
        }
        if (put > 0) {
            pit.sound(Sound.KETTLE_STEPS, this, 1, 0.62f + random.nextFloat() * 0.14f);
            pit.cry(this, 40);
            treads();
        }
        // It simmers all the time; and it leaks.
        if (does != Does.COOLS && does != Does.BLOWS) {
            full = Math.min(1, full + dt / 260);
            if (random.nextFloat() < dt * (2 + 14 * full)) {
                steam(random.nextInt(BoilerBodies.FLUES), 2 + full * 4, 0.9, 2);
            }
        }
        for (Quarry q : pit.quarries) {
            if (q.there() && away(q) < 70) {
                q.meets(creature(), away(q) < 24);
            }
        }
        switch (does) {
            case WALKS -> {
                go(toX, toZ, frightened > 0 ? 3.2f : 1.9f);
                double d = away(toX, toZ);
                if (at != null && !at.dead && d < 2.2) {
                    does = Does.DRINKS;
                    left = 26 + random.nextFloat() * 14;
                } else if (prey != null && food < HUNGRY && reachable(prey)) {
                    does = Does.GRAZES;
                    left = 8;
                } else if (left <= 0 || d < 2 || stuckFor > 1) {
                    stuckFor = 0;
                    next();
                }
                if (full >= 1) {
                    whistles(WHISTLES);
                }
            }
            case DRINKS -> {
                stand();
                face(at.x, at.z, dt, 0.35);
                full = Math.min(1, full + dt / (at.blows() ? 8 : 45));
                if (full >= 1) {
                    whistles(WHISTLES);
                } else if (left <= 0 || at.dead) {
                    does = Does.WALKS;
                    left = 0;
                    at = null;
                }
            }
            case GRAZES -> {
                stand();
                if (prey != null) {
                    face(prey.x, prey.z, dt, 0.35);
                    if (prey instanceof Worms w) {
                        for (int i = 0; i < w.bitten.length; i++) {
                            w.bitten[i] = Math.min(1, w.bitten[i] + dt * 0.12f);
                        }
                        food = Math.min(1, food + dt * 0.06f);
                    } else if (reachable(prey) && left < 5) {
                        bites(prey, 60);
                        food = Math.min(1, food + 0.3f);
                        prey = null;
                    }
                }
                if (left <= 0 || prey == null) {
                    prey = null;
                    does = Does.WALKS;
                    left = 0;
                }
            }
            case WHISTLES -> {
                stand();
                shook = Math.min(1, shook + dt * 2.4f);
                for (int i = 0; i < BoilerBodies.FLUES; i++) {
                    if (random.nextFloat() < dt * 45) {
                        steam(i, 11, 0.6, 0.9f);
                    }
                }
                if (left <= 0) {
                    does = Does.BLOWS;
                    left = BLOWS;
                    scalds = 0;
                    pit.sound(Sound.KETTLE_BLOWS, this, 1, early ? 0.8f : 1);
                    pit.cry(this, 160);
                    shows(150);
                }
            }
            case BLOWS -> {
                stand();
                blows(dt);
                if (left <= 0) {
                    does = Does.COOLS;
                    left = 24;
                    cold = 24;
                    full = 0;
                    early = false;
                }
            }
            case COOLS -> {
                stand();
                if (left <= 0) {
                    does = Does.WALKS;
                    left = 0;
                }
            }
        }
    }

    /** Off to some vent; by way of anywhere, if there is none. */
    private void next() {
        left = 40;
        at = null;
        double least = Double.MAX_VALUE;
        for (Mob m : pit.near(this, 110)) {
            if (m instanceof Worms w && !w.dead) {
                double d = Math.hypot(w.x - x, w.z - z) * (0.6 + random.nextDouble());
                if (d < least && Math.hypot(w.x - home.x(), w.z - home.z()) < 120) {
                    least = d;
                    at = w;
                }
            }
        }
        if (at != null && random.nextInt(4) > 0) {
            // As far from it as its neck is long.
            double d = Math.max(0.1, Math.hypot(x - at.x, z - at.z));
            toX = at.x + (x - at.x) / d * DRINKS_FROM;
            toZ = at.z + (z - at.z) / d * DRINKS_FROM;
            left = 60;
            return;
        }
        at = null;
        for (int i = 0; i < 10; i++) {
            double a = random.nextDouble() * 6.28;
            double r = 14 + random.nextDouble() * 40;
            double px = home.x() + Math.cos(a) * r;
            double pz = home.z() + Math.sin(a) * r;
            if (!Double.isNaN(holds(px, y, pz, 4, 6, 6)) && block(px, y - 0.5, pz) != VoxelType.LAVA.id()) {
                toX = px;
                toZ = pz;
                return;
            }
        }
        toX = home.x();
        toZ = home.z();
    }

    private void whistles(float seconds) {
        does = Does.WHISTLES;
        left = seconds;
        early = seconds < 2;
        pit.sound(Sound.KETTLE_WHISTLES, this, 1, early ? 1.6f : 1);
        pit.cry(this, 130);
        shows(150);
    }

    /** How far it gets everybody. */
    double gets() {
        return early ? 15 + 13 * full : 21;
    }

    private void blows(float dt) {
        double far = gets();
        for (int i = 0; i < BoilerBodies.FLUES; i++) {
            steam(i, 26, 9, 1.4f);
            steam(i, 17, 5, 1);
        }
        // Up, and then down again all round.
        for (int k = 0; k < 14; k++) {
            double a = random.nextDouble() * 6.28;
            double r = 2 + random.nextDouble() * 8;
            double to = far * (0.45 + 0.6 * Math.sqrt(random.nextDouble()));
            pit.bits.puff(x + Math.cos(a) * r, y + 8 + random.nextDouble() * 5, z + Math.sin(a) * r, x + Math.cos(a) * to, y + 0.4 + Math.pow(random.nextDouble(), 2) * 9, z + Math.sin(a) * to, 1 + random.nextFloat() * 1.5f, random.nextInt(4) == 0 ? Inks.CLOUDY : Inks.STEAMY, 0.09f + random.nextFloat() * 0.17f);
        }
        scalds -= dt;
        if (scalds > 0) {
            return;
        }
        scalds = 0.8f;
        double grown = far * Math.clamp((BLOWS - left) / 0.7 + 0.45, 0, 1);
        for (Quarry q : pit.quarries) {
            double d = far(q.x() - x, q.y() - y - 1, q.z() - z);
            // Whoever has a rock between them and it has a rock between them and it.
            if (q.there() && d < grown && pit.clear(x, y + 13.2, z, q.x(), q.y() + 1, q.z())) {
                pit.hit(this, q, early ? BURST : STEAM);
                double l = Math.max(0.5, Math.hypot(q.x() - x, q.z() - z));
                q.hauled((float) ((q.x() - x) / l * 7), 4, (float) ((q.z() - z) / l * 7), 1);
            }
        }
        for (Mob m : pit.near(this, far)) {
            if (!m.dead && !(m instanceof Kettleback) && !(m instanceof Worms) && m.weight() < 200 && far(m) < grown) {
                m.hurt(m instanceof GlassCrab ? 3 : 45, m.x - x, m.z - z, null);
            }
        }
    }

    private void steam(int flue, double high, double wide, float seconds) {
        float[] f = BoilerBodies.flue(flue);
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        double px = x + (c * f[2] + s * f[0]) * scale;
        double pz = z + (s * f[2] - c * f[0]) * scale;
        double py = y + f[1] * scale;
        pit.bits.puff(px, py, pz, px + (random.nextDouble() - 0.5) * wide * 2, py + high * (0.6 + random.nextDouble() * 0.6), pz + (random.nextDouble() - 0.5) * wide * 2, seconds * (0.8f + random.nextFloat() * 0.4f), random.nextInt(5) == 0 ? Inks.CLOUDY : Inks.STEAMY, 0.07f + random.nextFloat() * 0.13f);
    }

    /** What is under its feet when it puts them down. */
    private void treads() {
        if (treads > 0) {
            return;
        }
        for (int k = 0; k < 6; k++) {
            double[] f = legs.gait.foot(k, 1);
            for (Quarry q : pit.quarries) {
                if (q.there() && Math.hypot(q.x() - f[0], q.z() - f[2]) < 1.7 && Math.abs(q.y() - f[1]) < 1.6 && comes[k] > 0 && Math.hypot(vx, vz) > 0.3) {
                    treads = 1.5f;
                    pit.hit(this, q, TREADS);
                    return;
                }
            }
        }
    }

    /** The worst idea in the abyss. */
    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        if (dead || cold > 0 || does == Does.BLOWS || does == Does.WHISTLES && early) {
            return;
        }
        full = Math.max(full, 0.3f);
        whistles(0.8f);
    }

    /** What is left in it goes when it does. */
    @Override
    public void dies(Quarry by) {
        super.dies(by);
        if (cold <= 0 && full > 0.2f) {
            early = true;
            left = BLOWS - 0.7f;
            scalds = 0;
            blows(0.1f);
            pit.sound(Sound.KETTLE_BLOWS, this, 1, 0.7f);
            full = 0;
        }
    }

    @Override
    void pushed(double dx, double dz, float how) {
    }

    @Override
    boolean may(double px, double py, double pz) {
        return super.may(px, py, pz) && block(px, py - 0.5, pz) != VoxelType.LAVA.id();
    }

    @Override
    boolean carries() {
        return !dead;
    }

    /** Its back is as hot as one thinks; but it is a back. */
    @Override
    double back(double left, double ahead) {
        double u = left / scale / 27;
        double v = ahead / scale / 42;
        double e = 1 - u * u - v * v;
        return e < 0.15 ? Double.NaN : (34 + 24 * Math.sqrt(e)) * scale;
    }

    @Override
    double belly() {
        return 10.4 * scale;
    }

    /** Its legs are in the way like so many pillars, those that stand. */
    @Override
    boolean trunk(double left, double up, double ahead, double half, double[] out) {
        if (up > 20 * scale) {
            return false;
        }
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        for (int k = 0; k < 6; k++) {
            if (comes[k] > 0) {
                continue;
            }
            double[] f = legs.gait.foot(k, 1);
            double a = left - (s * (f[0] - x) - c * (f[2] - z));
            double b = ahead - (c * (f[0] - x) + s * (f[2] - z));
            double d = Math.hypot(a, b);
            double r = 8 * scale + half;
            if (d < r && d > 1e-3) {
                out[0] = a / d * (r - d);
                out[1] = b / d * (r - d);
                return true;
            }
        }
        return false;
    }

    /** As long as it is, it comes round slowly. */
    @Override
    double turns() {
        return 0.5;
    }

    /** It makes room for nobody: whoever stands there stands under it. */
    @Override
    double apart() {
        return 0;
    }

    /** It steps up onto what would be a wall to others, and down as far. */
    @Override
    int steps() {
        return 3;
    }

    @Override
    int drops() {
        return 4;
    }

    /** Whether its snout gets there from where it stands. */
    private boolean reachable(Mob m) {
        return Math.hypot(m.x - x, m.z - z) < DRINKS_FROM + 3 && Math.abs(m.y - y) < 6;
    }

    @Override
    Creature creature() {
        return Creature.KETTLEBACK;
    }

    @Override
    float sight() {
        return 24;
    }

    @Override
    float tough() {
        return 3200;
    }

    @Override
    float weight() {
        return 1200;
    }

    @Override
    float wide() {
        return 4.6f;
    }

    @Override
    float tall() {
        return 10.5f;
    }

    @Override
    float reach() {
        return 15;
    }

    @Override
    Sound voice() {
        return Sound.KETTLE_STEPS;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.BASALT, Inks.BASALT2, Inks.OBS2};
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = legs.body(this, cx, cy, cz, alpha, 0.4f);
        float jitter = dead ? 0 : shook * 0.5f;
        b.move(jitter * (float) Math.sin(t * 61), (does == Does.COOLS ? -5 : -8 * drinks * 0.3f) + jitter * (float) Math.sin(t * 73), 0);
        fallen(b, 26);
        rig.joint(BoilerBodies.KETTLE_NECK).pitch(-0.26f * drinks + (does == Does.WHISTLES || does == Does.BLOWS ? -0.3f * shook : does == Does.COOLS ? 0.12f : 0) + 0.04f * (float) Math.sin(t * 0.8)).turn(0.12f * (float) Math.sin(t * 0.43) * (1 - drinks));
        rig.joint(BoilerBodies.KETTLE_HEAD).pitch(-0.3f * drinks + 0.06f * drinks * (float) Math.sin(t * 2.6)).turn(0.16f * (float) Math.sin(t * 0.31) * (1 - drinks));
        rig.joint(BoilerBodies.KETTLE_TAIL).turn(0.2f * (float) Math.sin(t * 0.7)).pitch(does == Does.WHISTLES ? 0.4f * shook : 0);
        rig.joint(BoilerBodies.CHIMNEY).move(0, does == Does.BLOWS ? 0.6f * (float) Math.sin(t * 50) : 0, 0);
        legs.reach(this, cx, cy, cz, alpha);
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(STEAM, BURST, TREADS);
    }
}
