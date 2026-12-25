package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.gen.splinters.SplintersShape;
import java.util.List;

/**
 * A Stiltwalker: a hundred blocks of legs, and on top a back with grass on it, three trees and a pond. It goes the same way round every year, one step at a time, over
 * whatever is there. Where it is, and where each of its six feet stands, follows from the world's age ({@link Roams}). It has never noticed anybody. One can live up there.
 */
final class Stilt extends Deep {

    static final Anatomy BODY = CloudBodies.stilt();
    /** Blocks a unit of its drawing. */
    static final float BIG = 0.3f;
    /** Blocks it goes between two steps of the same foot, and which part of that time the foot is in the air. */
    private static final double STRIDE = 34;
    private static final double SWINGS = 0.34;
    private static final double[] PHASE = {0, 0.5, 0.66, 0.16, 0.33, 0.83};
    static final Attack STEP = new Attack("foot", Cut.Way.WEIGHT, false, CloudBodies.STILT_LEG + 1, 0.9f, false, 3, Attack.Stopped.SLOWED, true, "It put its foot down where you were. It never knew.");

    private final Roams.Round way;
    /** Where each foot stood last, and stands next: x, y, z, how the ground slopes there to x and to z, 1 where there is none in reach, and how much higher than the way it is held then. */
    private final double[][] was = new double[6][7];
    private final double[][] next = new double[6][7];
    private final long[] step = new long[6];
    private final double[][] foot = new double[6][3];
    private final double[][] footWas = new double[6][3];
    private final boolean[] up = new boolean[6];
    private boolean stood;
    private final double begun;

    Stilt(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, BIG);
        wings = true;
        way = pit.pictured() ? null : pit.dens.roams.of(home.key());
        begun = pit.age;
        java.util.Arrays.fill(step, Long.MIN_VALUE);
        java.util.Arrays.fill(may, Long.MIN_VALUE);
        for (long[] h : holding) {
            java.util.Arrays.fill(h, Long.MIN_VALUE);
        }
    }

    /** All of them are as large as that. */
    private float k() {
        return scale;
    }

    @Override
    boolean place() {
        x = wasX = home.x();
        y = wasY = home.y();
        z = wasZ = home.z();
        yaw = wasYaw = home.along();
        lives(0);
        wasX = x;
        wasY = y;
        wasZ = z;
        wasYaw = yaw;
        for (int i = 0; i < 6; i++) {
            footWas[i] = foot[i].clone();
        }
        return true;
    }

    /** The way it is at, so far on from where its middle is. */
    private void at(double along, double[] out) {
        if (way == null) {
            double c = Math.cos(home.along());
            double s = Math.sin(home.along());
            out[0] = home.x() + c * along;
            out[1] = home.y();
            out[2] = home.z() + s * along;
            out[3] = home.along();
        } else {
            way.place(along, out);
        }
    }

    /** Where a foot is put down for its n-th step: beside the way, on ground that is level enough to stand on, and not into a gorge. How that slopes goes in as well. */
    private void finds(int i, long n, double[] out) {
        double[] p = new double[4];
        float[] f = CloudBodies.STILTS[i];
        at((n + PHASE[i] + SWINGS + (1 - SWINGS) / 2) * STRIDE, p);
        double c = Math.cos(p[3]);
        double s = Math.sin(p[3]);
        double fx = p[0] + c * f[2] * k() + s * f[0] * k();
        double fz = p[2] + s * f[2] * k() - c * f[0] * k();
        double best = Double.MAX_VALUE;
        out[5] = 0;
        for (int ring = 0; ring < 11; ring++) {
            for (int j = 0; j < (ring == 0 ? 1 : 8); j++) {
                // Further ahead or back than to its sides: that is how it gets over a gorge.
                double a = j * Math.PI / 4 + ring * 0.4;
                double l = Math.cos(a) * ring * 3;
                double o1 = Math.sin(a) * ring * (ring > 6 ? 1.6 : 2.4);
                double px = fx + c * l + s * o1;
                double pz = fz + s * l - c * o1;
                double g = ground(px, pz, p[1]);
                double off = Math.abs(g - p[1]);
                off = off * 0.8 + Math.max(0, off - (g < p[1] ? 7 : 11)) * 4 + ring * 1.2;
                if (off >= best) {
                    continue;
                }
                // As far as its toes reach.
                double e = ground(px + 3, pz, g);
                double w = ground(px - 3, pz, g);
                double o = ground(px, pz + 3, g);
                double u = ground(px, pz - 3, g);
                double rough = Math.max(Math.max(e, w), Math.max(o, u)) - Math.min(Math.min(e, w), Math.min(o, u)) + 2 * Math.abs((e + w + o + u) / 4 - g);
                off += Math.min(rough, 40) * 1.1;
                if (off < best) {
                    best = off;
                    out[0] = px;
                    out[1] = g;
                    out[2] = pz;
                    out[3] = Math.clamp((e - w) / 6, -0.6, 0.6);
                    out[4] = Math.clamp((o - u) / 6, -0.6, 0.6);
                }
            }
            if (best < 5 + ring * 1.2) {
                return;
            }
        }
        if (out[1] > p[1] + MOST || out[1] < p[1] - LOW) {
            // Nothing but a gorge under it, or a spire in its way: that foot stays drawn up, and the others carry it.
            out[0] = fx;
            out[1] = Math.max(p[1], ground(fx, fz, p[1])) + 6;
            out[1] = Math.min(out[1], p[1] + MOST);
            out[2] = fz;
            out[3] = out[4] = 0;
            out[5] = 1;
            out[6] = out[1] - p[1];
        }
    }

    /** So far up and down from the way a foot of it can stand: what is lower would have all of it crouch. */
    private static final double MOST = 19;
    private static final double LOW = 10;

    /** Where each foot stands for the steps around now, and which steps those are: found once, some way ahead, as its body goes by what is coming. */
    private final double[][][] holds = new double[6][8][7];
    private final long[][] holding = new long[6][8];

    private double[] hold(int i, long n) {
        int k = Math.floorMod(n, 8);
        if (holding[i][k] != n) {
            finds(i, n, holds[i][k]);
            holding[i][k] = n;
        }
        return holds[i][k];
    }

    /** Where it puts a foot down now: there, on the blocks as they are. */
    private void puts(int i, long n, double[] out) {
        System.arraycopy(hold(i, n), 0, out, 0, 7);
        if (way == null || out[5] > 0) {
            return;
        }
        double g = blocks(out[0], out[2], out[1]);
        if (Math.abs(g - out[1]) > 5) {
            return;
        }
        out[1] = g;
        double e = blocks(out[0] + 3, out[2], g);
        double w = blocks(out[0] - 3, out[2], g);
        double o = blocks(out[0], out[2] + 3, g);
        double u = blocks(out[0], out[2] - 3, g);
        out[3] = Math.clamp((e - w) / 6, -0.6, 0.6);
        out[4] = Math.clamp((o - u) / 6, -0.6, 0.6);
    }

    /** The top of the blocks at a place, or as the land lies where none are loaded. */
    private double blocks(double px, double pz, double near) {
        double top = ground(px, pz, near);
        double g = way == null || pit.world == null || pit.missing(px, top, pz) ? Double.NaN : com.example.abyss.life.Footing.ground(pit.world, px, top, pz, 14, 14);
        return Double.isNaN(g) ? top : g;
    }

    /** The top of the ground at a place, as the land lies. */
    private double ground(double px, double pz, double near) {
        if (way == null) {
            double g = com.example.abyss.life.Footing.ground(pit.world, px, near, pz, 10, 10);
            return Double.isNaN(g) ? near : g;
        }
        SplintersShape land = pit.dens.land;
        if (!land.ground((int) Math.floor(px), (int) Math.floor(pz))) {
            return -1e5;
        }
        return Math.floor(land.top) + 1;
    }

    /** How high a foot has to go to get from where it stood to where it will stand: over all that lies between. */
    private double over(int i) {
        double most = Math.max(was[i][1], next[i][1]);
        for (int k = 1; k < 8; k++) {
            double u = k / 8.0;
            most = Math.max(most, Math.min(most + 25, blocks(was[i][0] + (next[i][0] - was[i][0]) * u, was[i][2] + (next[i][2] - was[i][2]) * u, most)));
        }
        return Math.max(Math.max(was[i][1], next[i][1]) + 3, Math.min(most + 7, y + 170 * k()));
    }

    /** It looks so many blocks ahead and back for how high it can carry its body, in steps of so many. */
    private static final int LOOKS_ON = 12;
    private static final int APART = 2;
    /** How high its body can be at places along its way, by which that is, for as long as it needs to know. */
    private final double[] mays = new double[64];
    private final long[] may = new long[64];

    /** How high its body may be so far along its way, with every foot that stands there still in reach, and its knees bent. */
    private double may(long at) {
        int o = Math.floorMod(at, mays.length);
        if (may[o] == at) {
            return mays[o];
        }
        double along = at * APART;
        double[] p = new double[4];
        at(along, p);
        double c = Math.cos(p[3]);
        double s = Math.sin(p[3]);
        double least = Double.MAX_VALUE;
        double all = 0;
        double high = 0;
        for (int i = 0; i < 6; i++) {
            double u = along / STRIDE - PHASE[i];
            long n = (long) Math.floor(u);
            boolean swings = u - n < SWINGS;
            float[] hip = BODY.figure().pivot(CloudBodies.STILT_LEG + i * 2);
            double hx = p[0] + (c * hip[2] + s * hip[0]) * k();
            double hz = p[2] + (s * hip[2] - c * hip[0]) * k();
            for (int before = swings ? 1 : 0; before >= 0; before--) {
                double[] f = hold(i, n - before);
                if (f[5] == 0) {
                    double flat = Math.min(REACH * k() * 0.8, Math.hypot(f[0] - hx, f[2] - hz) + 2);
                    least = Math.min(least, f[1] + Math.sqrt(REACH * REACH * k() * k() - flat * flat) - hip[1] * k());
                    all++;
                    high += f[1];
                }
            }
        }
        double y = Math.min(least, (all > 0 ? high / all : p[1]) - DUCKS * k());
        may[o] = at;
        mays[o] = y;
        return y;
    }

    /** How high it carries its body: it begins to go down before it has to and comes up again after, so that it never jerks and no leg is ever too short. */
    private double carries(double along) {
        double sum = 0;
        double all = 0;
        int wide = LOOKS_ON / APART;
        long mid = (long) Math.floor(along / APART);
        for (long g = mid - wide; g <= mid + wide + 1; g++) {
            double off = (g * APART - along) / LOOKS_ON;
            if (Math.abs(off) >= 1) {
                continue;
            }
            double w = 1 + Math.cos(Math.PI * off);
            double least = Double.MAX_VALUE;
            for (long o = g - wide - 1; o <= g + wide + 1; o++) {
                least = Math.min(least, may(o));
            }
            sum += w * least;
            all += w;
        }
        return sum / all;
    }

    private static double smooth(double u) {
        u = Math.clamp(u, 0, 1);
        return u * u * (3 - 2 * u);
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        scared(fx, fy, fz, LOOKS); // it doesn't hurry, but it looks what that was
    }

    @Override
    void minds() {
    }

    @Override
    void lives(float dt) {
        double along = way == null ? (pit.age - begun) * 2.6 : way.along(pit.age);
        double[] p = new double[4];
        at(along, p);
        double all = 0;
        double high = 0;
        double cx = 0;
        double cz = 0;
        dips = 0;
        for (int i = 0; i < 6; i++) {
            System.arraycopy(foot[i], 0, footWas[i], 0, 3);
            liftWas[i] = lift[i];
            double u = along / STRIDE - PHASE[i];
            long n = (long) Math.floor(u);
            double f = u - n;
            if (step[i] != n) {
                if (step[i] == n - 1) {
                    System.arraycopy(next[i], 0, was[i], 0, 7);
                } else {
                    puts(i, n - 1, was[i]);
                }
                puts(i, n, next[i]);
                over[i] = over(i);
                step[i] = n;
                up[i] = true;
            }
            carried(i, was[i], p);
            carried(i, next[i], p);
            // It is drawn up first, then carried over, and then let down on its place.
            double e = Math.min(1, f / SWINGS);
            double on = smooth((e - 0.1) / 0.78);
            foot[i][0] = was[i][0] + (next[i][0] - was[i][0]) * on;
            foot[i][2] = was[i][2] + (next[i][2] - was[i][2]) * on;
            double down = Math.max(0, (e - 0.5) / 0.5);
            foot[i][1] = e < 0.5 ? was[i][1] + (over[i] - was[i][1]) * smooth(e / 0.5) : over[i] + (next[i][1] - over[i]) * (0.75 * smooth(down) + 0.25 * down * down);
            double air = Math.sin(Math.PI * e);
            lift[i] = (float) air;
            // What stands carries it; what is in the air carries nothing.
            drawn[i] = was[i][5] * (1 - smooth(e)) + next[i][5] * smooth(e);
            double held = (1 - 0.9 * was[i][5]) * (1 - smooth(e)) + (1 - 0.9 * next[i][5]) * smooth(e);
            // Its weight is off a foot a little before that goes up, and on it a little after it has come down.
            double off = f > 0.5 ? smooth((f - 0.9) / 0.18) : Math.min(smooth((f + 0.1) / 0.18), 1 - smooth((f - SWINGS + 0.06) / 0.18));
            double w = (1 - 0.85 * off) * held;
            double base = Math.clamp(was[i][1] + (next[i][1] - was[i][1]) * smooth(e), p[1] - LOW, p[1] + MOST);
            all += w;
            high += w * base;
            cx += w * foot[i][0];
            cz += w * foot[i][2];
            bases[i] = base;
            double since = (f - SWINGS) * STRIDE / 2.6;
            dips += since > 0 && next[i][5] == 0 ? since * since / 0.49 * Math.exp(2 - since / 0.35) : 0;
            if (up[i] && e >= 1) {
                up[i] = false;
                if (stood && dt > 0 && next[i][5] == 0) {
                    down(i);
                }
            } else if (up[i] && e > 0.8 && stood) {
                falls(i);
            }
        }
        stood = true;
        // It leans over those that carry it, as far as a few blocks.
        double sx = (cx / all - p[0]) * 0.45;
        double sz = (cz / all - p[2]) * 0.45;
        double sways = Math.hypot(sx, sz);
        double part = 3.5 * Math.tanh(sways / 3.5) / Math.max(1e-6, sways);
        x = p[0] + sx * part;
        z = p[2] + sz * part;
        yaw = p[3];
        // It leans the way its feet stand, uphill or to one side, but not as much as the ground does.
        double ahead2 = 0;
        double left2 = 0;
        double ahead = 0;
        double left = 0;
        for (int i = 0; i < 6; i++) {
            double a = CloudBodies.STILTS[i][2] * k();
            double l = CloudBodies.STILTS[i][0] * k();
            double h = Math.clamp(bases[i] - high / all, -25, 25);
            ahead += a * h;
            ahead2 += a * a;
            left += l * h;
            left2 += l * l;
        }
        climbs = Math.clamp(0.5 * ahead / ahead2, -0.17, 0.17);
        leans = Math.clamp(0.45 * left / left2, -0.13, 0.13);
        y = carries(along) - 0.45 * dips * k() / BIG;
        vx = dt > 0 ? (float) ((x - wasX) / dt) : 0;
        vz = dt > 0 ? (float) ((z - wasZ) / dt) : 0;
    }

    /** How much lower it carries itself than it could, and how far a leg of it reaches from hip to sole, in the drawing's units. */
    private static final double DUCKS = 10;
    private static final double REACH = 312;
    /** Its lean, as so many blocks up for one ahead, and for one to its left; how much it still gives under the last steps; and how far off the ground each foot is, 0 to 1. */
    private double climbs;
    private double leans;
    private double dips;
    private final double[] bases = new double[6];
    private final double[] over = new double[6];
    /** How far each is drawn up for want of ground, 0 to 1. */
    private final double[] drawn = new double[6];
    private final float[] lift = new float[6];
    private final float[] liftWas = new float[6];

    /** A foot that finds nothing to stand on goes along with the body. */
    private void carried(int i, double[] spot, double[] p) {
        if (spot[5] > 0) {
            double c = Math.cos(p[3]);
            double s = Math.sin(p[3]);
            float[] f = CloudBodies.STILTS[i];
            spot[0] = p[0] + (c * f[2] + s * f[0]) * k();
            spot[1] = p[1] + spot[6];
            spot[2] = p[2] + (s * f[2] - c * f[0]) * k();
        }
    }

    /** Whoever is under it while it comes down. */
    private void falls(int i) {
        for (Quarry q : pit.quarries) {
            if (q.there() && Math.hypot(q.x() - foot[i][0], q.z() - foot[i][2]) < 3 * k() / BIG && foot[i][1] < q.y() + q.height() && foot[i][1] > q.y() - 0.5) {
                pit.hit(this, q, STEP);
                q.hauled((float) (q.x() - foot[i][0]) * 6, 1, (float) (q.z() - foot[i][2]) * 6, 1);
            }
        }
        for (Mob m : pit.mobs()) {
            if (m != this && !m.dead && !m.wings && m.weight() < 30 && Math.hypot(m.x - foot[i][0], m.z - foot[i][2]) < 2.8 && Math.abs(m.y - foot[i][1]) < 1.5) {
                m.hurt(400, m.x - foot[i][0], m.z - foot[i][2], null);
            }
        }
    }

    /** A foot has come down: what it does to the ground is heard and felt a long way off. */
    private void down(int i) {
        double fx = foot[i][0];
        double fy = foot[i][1];
        double fz = foot[i][2];
        pit.keeper.sound(Sound.STILT_STEPS, fx, fy + 1, fz, 1, 0.85f + 0.3f * random.nextFloat());
        pit.cry(this, 90);
        for (Quarry q : pit.quarries) {
            double d = far(q.x() - fx, q.y() - fy, q.z() - fz);
            if (q.there() && d < 420) {
                q.meets(creature(), d < 120);
            }
        }
        pit.bits.burst(fx, fy + 0.3, fz, Bits.DUST, 40, 5, random);
        // What stood there doesn't any more.
        for (int bx = -2; bx <= 2; bx++) {
            for (int bz = -2; bz <= 2; bz++) {
                for (int by = 0; by < 3; by++) {
                    int px = (int) Math.floor(fx) + bx;
                    int py = (int) Math.floor(fy + 0.6) + by;
                    int pz = (int) Math.floor(fz) + bz;
                    if (bx * bx + bz * bz < 7 && !pit.missing(px, py, pz) && pit.blocked(px + 0.5, py + 0.5, pz + 0.5)) {
                        pit.keeper.dig(px, py, pz);
                    }
                }
            }
        }
    }

    /** How each foot is: where it is, x, y, z; how far off the ground, 0 to 1; and how much of its leg's length it is from its hip. For the tests. */
    double[][] legs() {
        Rig r = pose(x, y, z, 1);
        double[][] out = new double[6][];
        for (int i = 0; i < 6; i++) {
            Affine hip = r.at[CloudBodies.STILT_LEG + i * 2];
            out[i] = new double[]{foot[i][0], foot[i][1], foot[i][2], Math.max(lift[i], u(i)), far(foot[i][0] - x - hip.x, foot[i][1] + CloudBodies.ANKLE * k() - y - hip.y, foot[i][2] - z - hip.z) / k() / 318};
        }
        return out;
    }

    /** Whether a foot is held up for want of ground: 1, or 0. */
    private double u(int i) {
        return next[i][5] > 0 || lift[i] > 0 && was[i][5] > 0 ? 1 : 0;
    }

    // ------------------------------------------------------------------ being stood on

    @Override
    double back(double left, double ahead) {
        double u = left / k();
        double v = ahead / k() + 4;
        double e = u * u / (CloudBodies.BACK_X * CloudBodies.BACK_X) + v * v / (CloudBodies.BACK_Z * CloudBodies.BACK_Z);
        if (e > 1) {
            return Double.NaN;
        }
        // The pond, that one can wade through.
        double w = Math.hypot((u - CloudBodies.PONDS[0]) / CloudBodies.PONDS[2], (v - 4 - CloudBodies.PONDS[1]) / CloudBodies.PONDS[3]);
        double in = Math.clamp((1.15 - w) / 0.3, 0, 1);
        return (CloudBodies.BACK - 4 * in * in * (3 - 2 * in)) * k() + ahead * climbs + left * leans;
    }

    @Override
    double belly() {
        return 270 * k();
    }

    /** Nothing anybody could do to it amounts to anything. */
    @Override
    boolean shaken() {
        return false;
    }

    @Override
    void struck(Quarry by, float harm) {
    }

    @Override
    void pushed(double dx, double dz, float how) {
    }

    @Override
    Creature creature() {
        return Creature.STILTWALKER;
    }

    @Override
    float sight() {
        return 0;
    }

    @Override
    float ears() {
        return 0;
    }

    @Override
    float loud() {
        return 0;
    }

    @Override
    float tough() {
        return 20000;
    }

    @Override
    float weight() {
        return 4000;
    }

    @Override
    float wide() {
        return 1.2f;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    float tall() {
        return 350 * k();
    }

    @Override
    float reach() {
        return 64;
    }

    @Override
    Sound voice() {
        return Sound.STILT_STEPS;
    }

    @Override
    int[] crumbs() {
        return Bits.DUST;
    }

    @Override
    String doing() {
        return "WALKS";
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = rig.at[0].stand((float) (mix(wasX, x, alpha) - cx), (float) (mix(wasY, y, alpha) - cy), (float) (mix(wasZ, z, alpha) - cz), (float) turned(wasYaw, yaw, alpha), k());
        b.move(0, 300, 0).pitch((float) -Math.atan(climbs)).roll((float) Math.atan(leans));
        rig.joint(CloudBodies.STILT_NECK).pitch((float) (0.09 * Math.sin(t * 0.21) + climbs * 0.7 + 0.02 * dips)).turn(0.12f * (float) Math.sin(t * 0.13) + Math.clamp(aside(), -0.9f, 0.9f) * looksRound());
        rig.joint(CloudBodies.STILT_HEAD).pitch(0.22f * (float) Math.sin(t * 0.17 + 1)).turn(0.2f * (float) Math.sin(t * 0.11 + 2));
        float turned = (float) turned(wasYaw, yaw, alpha);
        float c = (float) Math.cos(turned);
        float n = (float) Math.sin(turned);
        for (int i = 0; i < 6; i++) {
            float s = Math.signum(CloudBodies.STILTS[i][0]);
            float px = (float) (mix(footWas[i][0], foot[i][0], alpha) - cx);
            float py = (float) (mix(footWas[i][1], foot[i][1], alpha) - cy);
            float pz = (float) (mix(footWas[i][2], foot[i][2], alpha) - cz);
            int leg = CloudBodies.STILT_LEG + i * 2;
            rig.reach(leg, leg + 1, new float[]{CloudBodies.STILTS[i][0], CloudBodies.ANKLE, CloudBodies.STILTS[i][2]}, px, py + CloudBodies.ANKLE * k(), pz, s, 0.35f, 0.25f * Math.signum(CloudBodies.STILTS[i][2]));
            // Flat on the ground, whichever way that slopes; in the air its toes hang.
            float air = Math.max((float) mix(liftWas[i], lift[i], alpha), 0.4f * (float) drawn[i]);
            double[] on = Math.hypot(foot[i][0] - next[i][0], foot[i][2] - next[i][2]) > Math.hypot(foot[i][0] - was[i][0], foot[i][2] - was[i][2]) ? was[i] : next[i];
            double flat = 1 - Math.min(1, air * 1.6);
            float[] w = rig.where(leg + 1, CloudBodies.STILTS[i][0], CloudBodies.ANKLE, CloudBodies.STILTS[i][2]);
            rig.at[CloudBodies.STILT_FOOT + i].stand(w[0], w[1], w[2], turned, k()).pitch((float) (0.75 * air - Math.atan(on[3] * c + on[4] * n) * flat)).roll((float) (Math.atan(on[3] * n - on[4] * c) * flat));
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(STEP);
    }
}
