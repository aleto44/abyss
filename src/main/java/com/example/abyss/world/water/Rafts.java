package com.example.abyss.world.water;

import com.example.abyss.world.gen.PerSeed;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.dome.Islands;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.example.abyss.world.gen.GridGenerator.mix;
import static com.example.abyss.world.gen.GridGenerator.unit;

/**
 * What floats on Oceania's sea: limbs, trunks and a few whole trees that fell from the forest above, long ago ({@link Drift}). Most of it lies in the long lines where the
 * streams run together ({@link OceaniaSea#line}), here and there so close that it is jammed, and the water between them is open but for a stray.
 * <p>
 * Where each lies is worked out once for a seed, with the tide half way: its <b>resting place</b>, which is what a {@link Log} holds. Where it is now ({@link #now}) is as far
 * further out or in as the tide has carried it ({@link OceaniaSea#drifted}), and aside if something large pushes it ({@link Wake}). They keep clear of the islands
 * ({@link Islands}) and of one another all the way.
 * <p>
 * A log sits in the water under it and tips with the swell along its length, so they are not terrain but models ({@code render/RaftRenderer}), and ground that moves for a
 * body to stand on ({@link RaftGround}).
 */
public final class Rafts {

    /** The logs are looked up by squares this many blocks across. */
    private static final int CELL = 170;
    /** They rest between these distances from the axis. */
    static final float INNER = 760f;
    static final float OUTER = DomeGenerator.SEA_RADIUS - 330f;
    /** The most a log reaches from its middle. */
    static final float REACH = 95f;
    /** The most a wake moves a log. */
    public static final float ASIDE = 140f;
    /** Along a foam line, the places for one are this far apart. */
    private static final float EACH = 58f;
    /** What share of the squares away from the lines has a stray. */
    private static final float STRAYS = 0.085f;

    /**
     * A log: where its middle rests or is, the direction along it (cos, sin of {@code angle}), the length and the thickness of its trunk, which of {@link Drift}'s shapes it
     * is, and a hash.
     */
    public record Log(float x, float z, float angle, float length, float radius, int shape, int hash) {

        public float dirX() {
            return (float) Math.cos(angle);
        }

        public float dirZ() {
            return (float) Math.sin(angle);
        }

        public Drift.Shape looks() {
            return Drift.shape(shape);
        }

        /** How far its limbs and roots reach to its sides. */
        public float beam() {
            return looks().beam;
        }
    }

    /** Something so large that the logs in its way go aside for it. */
    public interface Wake {
        /** How far a log is off its resting place at a time of the sea, into out: x, z, and how far it is turned; false where it lies as ever. */
        boolean moves(Log log, float seconds, double[] out);
    }

    /** What goes about on that sea, if anything does. */
    public Wake wake;
    private final double[] off = new double[3];

    private static final Map<Long, Map<Long, List<Log>>> BY_SEED = PerSeed.map();
    private final Map<Long, List<Log>> cells;

    /** Those of a world. */
    public Rafts(long worldSeed) {
        int seed = DomeGenerator.raftSeed(worldSeed);
        cells = BY_SEED.computeIfAbsent(worldSeed, s -> new Places(seed).all());
    }

    /** Where a log is now. */
    public Log now(Log log, float seconds) {
        double x = log.x;
        double z = log.z;
        double angle = log.angle;
        if (aside(log, seconds)) {
            x += off[0];
            z += off[1];
            angle += off[2];
        }
        float r = (float) Math.hypot(x, z);
        double k = OceaniaSea.drifted(r, seconds) / r;
        return new Log((float) (x * k), (float) (z * k), (float) angle, log.length, log.radius, log.shape, log.hash);
    }

    /** Whether something is pushing it aside. */
    public boolean aside(Log log, float seconds) {
        return wake != null && wake.moves(log, seconds, off);
    }

    /** The logs whose middles rest within {@code reach} of (x, z), into {@code out}, as they rest. */
    public void floatingNear(float x, float z, float reach, List<Log> out) {
        int i0 = (int) Math.floor((x - reach) / CELL);
        int i1 = (int) Math.floor((x + reach) / CELL);
        int k0 = (int) Math.floor((z - reach) / CELL);
        int k1 = (int) Math.floor((z + reach) / CELL);
        for (int k = k0; k <= k1; k++) {
            for (int i = i0; i <= i1; i++) {
                for (Log log : cells.getOrDefault(key(i, k), List.of())) {
                    float dx = log.x - x;
                    float dz = log.z - z;
                    if (dx * dx + dz * dz <= reach * reach) {
                        out.add(log);
                    }
                }
            }
        }
    }

    /** Those that are within {@code reach} of (x, z) now, as they rest; a few that are a little further off too. */
    public void near(float x, float z, float seconds, float reach, List<Log> out) {
        float k = rests(x, z, seconds);
        floatingNear(x * k, z * k, reach * 1.35f, out);
    }

    /** What to multiply (x, z) with for where the water that is there now lies with the tide half way. */
    public static float rests(float x, float z, float seconds) {
        float r = Math.max(1f, (float) Math.hypot(x, z));
        return OceaniaSea.rested(r, seconds) / r;
    }

    private static long key(int i, int k) {
        return (long) i << 32 | k & 0xFFFFFFFFL;
    }

    /**
     * Where a floating log is now: its axis's height at the middle into out[0], and how much it
     * tips, as the rise per block along its direction, into out[1]. It rides the water under its
     * two ends and its middle.
     */
    public static void pose(Log log, float seconds, float strength, float[] out) {
        float hx = 0.5f * log.length() * log.dirX();
        float hz = 0.5f * log.length() * log.dirZ();
        float a = OceaniaSea.height(log.x() - hx, log.z() - hz, seconds, strength);
        float m = OceaniaSea.height(log.x(), log.z(), seconds, strength);
        float b = OceaniaSea.height(log.x() + hx, log.z() + hz, seconds, strength);
        Drift.Shape looks = log.looks();
        out[0] = 0.25f * (a + 2f * m + b) + looks.sits;
        out[1] = (b - a) / log.length() * (looks.kind == Drift.Kind.UPRIGHT ? 0.25f : 1f); // one that goes so deep hardly nods
    }

    // ------------------------------------------------------------------ where they gather

    /** Puts them down one after another, each where there is room left. */
    private static final class Places {

        private final int seed;
        private final List<Islands.Island> islands;
        private final Map<Long, List<Log>> cells = new HashMap<>();

        Places(int seed) {
            this.seed = seed;
            islands = Islands.of(seed);
        }

        Map<Long, List<Log>> all() {
            for (int j = 0; j < OceaniaSea.LINES; j++) {
                int n = 0;
                for (float r = INNER; r < Math.min(OUTER, OceaniaSea.LINES_TO); r += EACH, n++) {
                    int h = mix(seed, j, n, 0x4AF7);
                    float much = OceaniaSea.gathers(j, r);
                    if (unit(h, 0) >= 0.92f * much) {
                        continue;
                    }
                    float at = r + EACH * 0.7f * (unit(h, 10) - 0.5f);
                    put(at, OceaniaSea.line(j, at), 11f * (unit(h, 20) - 0.5f), along(j, at) + 0.9f * lean(mix(h, 2)), h);
                    if (much > 0.75f && unit(mix(h, 3), 0) < 0.17f) {
                        jam(j, at, h);
                    }
                }
            }
            int far = (int) (OUTER / CELL) + 1;
            for (int k = -far; k <= far; k++) {
                for (int i = -far; i <= far; i++) {
                    int h = mix(seed, i, k, 0x57A7);
                    if (unit(h, 0) < STRAYS) {
                        float x = (i + unit(h, 10)) * CELL;
                        float z = (k + unit(h, 20)) * CELL;
                        put((float) Math.hypot(x, z), (float) Math.atan2(z, x), 0, 6.2832f * unit(mix(h, 1), 0), h);
                    }
                }
            }
            Map<Long, List<Log>> out = new HashMap<>();
            cells.forEach((c, logs) -> out.put(c, List.copyOf(logs)));
            return Map.copyOf(out);
        }

        /** -1 to 1, mostly little. */
        private static float lean(int h) {
            float u = 2 * unit(h, 0) - 1;
            return u * Math.abs(u);
        }

        /** Which way foam line j goes there. */
        private static float along(int j, float r) {
            float a = OceaniaSea.line(j, r - 10);
            float b = OceaniaSea.line(j, r + 10);
            return (float) Math.atan2((r + 10) * Math.sin(b) - (r - 10) * Math.sin(a), (r + 10) * Math.cos(b) - (r - 10) * Math.cos(a));
        }

        /** So many together that they have caught in one another and lie nearly side by side. */
        private void jam(int j, float r, int h) {
            int many = 5 + (mix(h, 4) >>> 30) * 2;
            float along = along(j, r);
            for (int i = 0; i < many * 5 && many > 0; i++) {
                int hi = mix(h, i, 0x7A3);
                if (put(r + 90 * (unit(hi, 0) - 0.5f), OceaniaSea.line(j, r), 58 * (unit(hi, 10) - 0.5f), along + 0.5f * lean(mix(hi, 2)), hi)) {
                    many--;
                }
            }
        }

        /** One of them so far out in a direction and so far beside that, if there is room; which one it is follows from the hash. */
        private boolean put(float r, float direction, float beside, float angle, int h) {
            int what = mix(h, 0x11);
            float u = unit(what, 0);
            float v = unit(what, 10);
            int shape = u < 0.6f ? (int) (v * (Drift.LIMBS - 0.01f))
                    : u < 0.88f ? Drift.LIMBS + (int) (v * (Drift.TRUNKS - 0.01f))
                    : u < 0.93f ? Drift.LIMBS + Drift.TRUNKS + (int) (v * (Drift.TREES - 0.01f))
                    : Drift.LIMBS + Drift.TRUNKS + Drift.TREES + (int) (v * (Drift.UPRIGHTS - 0.01f));
            Drift.Shape looks = Drift.shape(shape);
            float c = (float) Math.cos(direction);
            float s = (float) Math.sin(direction);
            Log log = new Log(r * c - beside * s, r * s + beside * c, angle + (unit(what, 20) < 0.5f ? 0 : 3.1415927f), looks.length, looks.radius, shape, what);
            float at = (float) Math.hypot(log.x, log.z);
            if (at < INNER || at > OUTER || !free(log, at)) {
                return false;
            }
            cells.computeIfAbsent(key((int) Math.floor(log.x / CELL), (int) Math.floor(log.z / CELL)), x -> new ArrayList<>()).add(log);
            return true;
        }

        private boolean free(Log log, float r) {
            // At low tide they are drawn in towards the middle, and so together.
            float together = r / low(r);
            float reach = log.looks().reach;
            for (Islands.Island i : islands) {
                // The way it goes with the tide is a stretch of the line from the middle through it.
                float from = low(r);
                float to = high(r);
                float t = Math.clamp((i.x() * log.x + i.z() * log.z) / r, from, to);
                if (Math.hypot(log.x / r * t - i.x(), log.z / r * t - i.z()) < i.radius() * 1.4f + reach + 8) {
                    return false;
                }
            }
            int ci = (int) Math.floor(log.x / CELL);
            int ck = (int) Math.floor(log.z / CELL);
            for (int k = ck - 2; k <= ck + 2; k++) {
                for (int i = ci - 2; i <= ci + 2; i++) {
                    for (Log o : cells.getOrDefault(key(i, k), List.of())) {
                        if (apart(log, o) < (log.beam() + o.beam()) * together + 0.7f) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }

        private static float low(float r) {
            return OceaniaSea.drifted(r, OceaniaSea.LOWEST);
        }

        private static float high(float r) {
            return OceaniaSea.drifted(r, OceaniaSea.HIGHEST);
        }
    }

    /** How far the middles of two logs are apart where they come closest, seen from above. */
    static float apart(Log a, Log b) {
        float best = Float.MAX_VALUE;
        float ha = a.looks().reach;
        float hb = b.looks().reach;
        if (Math.hypot(a.x - b.x, a.z - b.z) > ha + hb + 60) {
            return best;
        }
        // Whether they cross; else it is at one of the four ends.
        float dx = b.x - a.x;
        float dz = b.z - a.z;
        float cross = a.dirX() * b.dirZ() - a.dirZ() * b.dirX();
        if (Math.abs(cross) > 1e-4f) {
            float s = (dx * b.dirZ() - dz * b.dirX()) / cross;
            float t = (dx * a.dirZ() - dz * a.dirX()) / cross;
            if (Math.abs(s) <= ha && Math.abs(t) <= hb) {
                return 0;
            }
        }
        for (int end = -1; end <= 1; end += 2) {
            best = Math.min(best, off(a.x + end * ha * a.dirX(), a.z + end * ha * a.dirZ(), b, hb));
            best = Math.min(best, off(b.x + end * hb * b.dirX(), b.z + end * hb * b.dirZ(), a, ha));
        }
        return best;
    }

    private static float off(float x, float z, Log log, float half) {
        float t = Math.clamp((x - log.x) * log.dirX() + (z - log.z) * log.dirZ(), -half, half);
        return (float) Math.hypot(log.x + t * log.dirX() - x, log.z + t * log.dirZ() - z);
    }
}
