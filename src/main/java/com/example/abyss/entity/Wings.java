package com.example.abyss.entity;

/**
 * How a glider's membrane flies: as a wing does. Nothing drives it but what they weigh and how fast they already are. Nose down they trade height for speed, nose up speed
 * for height, and a little of it always goes to the air. Lift only ever turns them, so whoever opens it in a fall goes on as fast ahead as they fell, less what the turn costs.
 * Too steep for how fast they are, it no longer carries, and only holds them back as a sheet does; upright, whoever is in it does that on purpose, and loses all of their speed.
 * Everything is reckoned against the air, wherever that is going. Knows nothing of worlds.
 */
public final class Wings {

    /** As slow as a wing that is all grown in still carries anybody, in blocks a second. */
    private static final double STALLS = 9;
    /** The steepest it meets the air and carries, radians. Past that it lets go, until it stands square to the air at a right angle. */
    static final double STEEPEST = Math.toRadians(20);
    /** Its nose is so far below where they look: whoever looks level glides, and gently down. */
    static final double TRIM = Math.toRadians(3);
    /** What the air takes of them however they lie, what carrying them costs on top, and what the wing holds back square to it: against what it can carry. */
    private static final double SLIPS = 0.03;
    private static final double COSTS = 0.2;
    private static final double SQUARE = 1;
    /** The hardest it pulls them round and holds them back, in blocks a second squared: arms are no harder than that. */
    private static final double PULLS = 70;
    private static final double BRAKES = 90;
    /** How hard they lean into a turn, in blocks a second squared, and the fastest they turn, radians a second. */
    private static final double LEANS = 45;
    private static final double TURNS = 2.8;
    /** Up to the first of these speeds, looking up from the first of these angles to the second, they lean back against the air as far as they like; from the other speed on it lays them along itself. */
    private static final double LOOSE = 11;
    private static final double LAID = 19;
    private static final double LEANS_BACK = Math.toRadians(8);
    private static final double LEANT = Math.toRadians(14);
    /** Looking up as steeply as this they begin to stand up in it, and from the other on stand upright, however fast they are. */
    private static final double RISES = Math.toRadians(45);
    private static final double STANDS = Math.toRadians(75);
    /** Air that goes down has only so much of a hold on it: what a breath in has given them is theirs to glide on with. */
    private static final double DRAWN = 0.35;

    /** Where their nose points now, up from level, and which way they fly, radians. */
    public double nose;
    public double heading;

    /** How hard a wing that far grown can carry at a speed of 1. */
    private static double carries(double grown) {
        return Body.GRAVITY * grown / (STALLS * STALLS);
    }

    /** How much of what it can carry it does, so steep to the air. */
    static double lift(double steep) {
        double a = Math.abs(steep);
        double c = a < STEEPEST ? a / STEEPEST : Math.max(0, Math.cos(past(a) * Math.PI / 2));
        return Math.copySign(c, steep);
    }

    private static double past(double steep) {
        return Math.clamp((steep - STEEPEST) / (Math.PI / 2 - STEEPEST), 0, 1);
    }

    /** What the air holds back beside what lift costs, so steep to it and so far grown. */
    private static double drag(double steep, double grown) {
        double s = Math.sin(past(Math.abs(steep)) * Math.PI / 2);
        return SLIPS / grown + SQUARE * s * s;
    }

    private static double ramp(double v, double from, double to) {
        return Math.clamp((v - from) / (to - from), 0, 1);
    }

    /**
     * One moment of it.
     *
     * @param v      how fast they are, x, y, z: changed
     * @param wind   how fast the air is, the same way
     * @param yaw    where they look, radians, and {@code pitch} up from level
     * @param grown  how far the membrane has grown, over 0 to 1
     * @param weight how many times what they weigh they weigh now
     */
    public void fly(double[] v, float[] wind, double yaw, double pitch, double grown, double weight, double dt) {
        v[1] -= Body.GRAVITY * weight * dt;
        double wy = wind[1] < 0 ? wind[1] * DRAWN : wind[1];
        double ax = v[0] - wind[0];
        double ay = v[1] - wy;
        double az = v[2] - wind[2];
        double on = Math.hypot(ax, az);
        double fast = Math.hypot(on, ay);
        // Round to where they look: at once from a standstill, and in a wide bow at speed.
        double way = on < 0.5 ? yaw : Math.atan2(az, ax);
        double off = Math.IEEEremainder(yaw - way, 2 * Math.PI);
        double k = carries(grown);
        double holds = Math.min(LEANS, k * fast * fast + 8);
        double most = Math.min(TURNS, holds / Math.max(1, on));
        if (on < 4) {
            most = Math.max(most, 8);
        }
        double turn = Math.clamp(off, -most * dt, most * dt);
        heading = way + turn;
        double leans = Math.min(LEANS, Math.abs(turn) / dt * on);

        double path = Math.atan2(ay, on);
        double steep = Math.max(pitch - TRIM, -Math.PI / 2) - path; // straight down is as far as a nose goes, not over onto their back
        double free = Math.max((1 - ramp(fast, LOOSE, LAID)) * ramp(pitch, LEANS_BACK, LEANT), ramp(pitch, RISES, STANDS));
        steep = Math.clamp(steep, -STEEPEST, STEEPEST + free * (Math.toRadians(80) - STEEPEST));
        nose = path + steep;
        double q = k * fast * fast;
        double pulls = Math.clamp(q * lift(steep), -PULLS, PULLS);
        double brakes = q * drag(steep, grown) + (q > 1e-6 ? COSTS * (pulls * pulls + leans * leans) / q : 0);
        brakes = Math.min(BRAKES, brakes);

        // Lift turns them, up from the way they go; it makes them no faster.
        double by = fast > 0.1 ? pulls * dt / fast : 0;
        double now = Math.max(0, fast - brakes * dt);
        // Nor past straight down or up: they would go backwards, and turn about to it, and back again the next moment.
        double goes = Math.clamp(path + by, -Math.PI / 2, Math.PI / 2);
        double level = now * Math.cos(goes);
        v[0] = wind[0] + level * Math.cos(heading);
        v[1] = wy + now * Math.sin(goes);
        v[2] = wind[2] + level * Math.sin(heading);
    }

    // ------------------------------------------------------------------ for whoever has to know beforehand

    /** How many blocks down for each on somebody comes to go in still air whose wing meets it so steeply. */
    private static double falls(double steep, double grown) {
        double l = lift(steep);
        return (drag(steep, grown) + COSTS * l * l) / Math.max(1e-6, l);
    }

    /** The flattest there is, in blocks down for each on. */
    public static double flattest(double grown) {
        return falls(STEEPEST * Math.min(1, Math.sqrt(SLIPS / grown / COSTS)), grown);
    }
}
