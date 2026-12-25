package com.example.abyss.world.gen.throat;

import com.example.abyss.lib.FastNoiseLite;

import java.util.ArrayList;
import java.util.List;

/**
 * One net across the Throat, strand by strand, made as an orb-weaver makes it: a close mat in the middle, spokes from there to a frame and lines from that to the
 * wall, and one long spiral laid over the spokes from the outside in. A strand runs straight from one knot to the next. The spokes are dry; the spiral is what
 * sticks. Nothing lasts that nobody mends: how worn a net is says how much of it is gone, in patches.
 * <p>
 * The same strands for whoever makes the blocks ({@link ThroatGenerator}) and for whatever walks on them ({@code mob/Nets}). Nothing in here changes.
 */
public final class Weave {

    /** Spokes, and as many again from {@link #SPLIT} outwards; and the lines that hold it to the wall. */
    static final int SPOKES = 18;
    public static final int M = 2 * SPOKES;
    /** How far from the middle the mat ends, the sticky part begins and it is half as dense, and the frame is, in blocks. */
    private static final float[] MAT = {0.9f, 1.8f, 2.7f};
    private static final float FREE = 5.2f;
    private static final float SPLIT = 20f;
    public static final float FRAME = 50.5f;
    /** How far apart two turns of the spiral are. */
    private static final float PITCH = 2.9f;
    /** Turns of the mat (below 0), of the spiral, then the frame, and the wall. */
    public static final int TURNS = (int) ((FRAME - 1.6f - FREE) / PITCH);
    static final int FIRST = -MAT.length;
    static final int EDGE = TURNS;
    static final int WALL = TURNS + 1;
    /** The first turn that all spokes go through. */
    static final int FINE = (int) Math.ceil((SPLIT - FREE) / PITCH);

    /** Half as thick as a spoke is, and a turn of the spiral, in blocks. */
    static final float THICK = 0.23f;
    static final float THIN = 0.17f;

    /**
     * One strand, from knot to knot.
     *
     * @param spoke whether it is a piece of a spoke, of the mat or of the frame: dry, and what it walks on. The rest sticks
     * @param i     which spoke, or the spoke it starts at
     * @param n     which turn, or the turn it starts at
     */
    public record Strand(int id, boolean spoke, boolean dry, int i, int n, float ax, float ay, float az, float bx, float by, float bz) {

        public float length() {
            return (float) Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        }

        public float thick() {
            return dry ? THICK : THIN;
        }

        /** How far along it, 0 to 1, the place on it is that is nearest to another. */
        public double along(double x, double y, double z) {
            double dx = bx - ax;
            double dy = by - ay;
            double dz = bz - az;
            return Math.clamp(((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / Math.max(1e-6, dx * dx + dy * dy + dz * dz), 0, 1);
        }

        public double far(double x, double y, double z) {
            double u = along(x, y, z);
            double dx = ax + (bx - ax) * u - x;
            double dy = ay + (by - ay) * u - y;
            double dz = az + (bz - az) * u - z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    /** Its middle, how high it is fast to the wall, and how far it hangs through. */
    public final float x;
    public final float z;
    public final float rim;
    public final float sag;
    /** How much of it time has taken, 0 for none; and how much of the spiral is spun yet, 1 for all. */
    public final float worn;
    public final float spun;
    /** Whether whoever spun it still lives on it. */
    public final boolean kept;

    private final int hash;
    private final FastNoiseLite patches;
    private final Strand[] all;

    Weave(int hash, float rim, float sag, float worn, float spun, boolean kept) {
        this.hash = hash;
        this.rim = rim;
        this.sag = sag;
        this.worn = worn;
        this.spun = spun;
        this.kept = kept;
        double a = dice(1) * 2 * Math.PI;
        double r = 2 + 5 * dice(2);
        x = (float) (Math.cos(a) * r);
        z = (float) (Math.sin(a) * r);
        patches = new FastNoiseLite(hash);
        patches.SetNoiseType(FastNoiseLite.NoiseType.OpenSimplex2);
        patches.SetFrequency(1f / 15f);
        all = strands();
    }

    private float dice(int k) {
        int h = hash * 0x9E3779B9 + k * 0x85EBCA6B;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;
        return (h >>> 8) / (float) (1 << 24);
    }

    /** How high it is at a place. */
    public float high(double px, double pz) {
        double r2 = (px - x) * (px - x) + (pz - z) * (pz - z);
        return (float) (rim - sag * (1 - r2 / (FRAME * FRAME)));
    }

    public float lowest() {
        return rim - sag - 1.5f;
    }

    public float highest() {
        return rim + 9;
    }

    /** The direction of a spoke: none is quite where it would be with a pair of compasses. */
    private double angle(int i) {
        int k = Math.floorMod(i, M);
        return (i + 0.42 * (dice(100 + k) - 0.5)) * 2 * Math.PI / M + dice(3) * 6.28;
    }

    /** The middle of the gap between two of its lines to the wall that is nearest to a direction. */
    public double between(double a) {
        double best = a;
        double least = 9;
        for (int i = 0; i < M; i += 2) {
            double mid = (angle(i) + angle(i + 2) + (i + 2 == M ? 2 * Math.PI : 0)) / 2;
            double off = Math.abs(Math.IEEEremainder(mid - a, 2 * Math.PI));
            if (off < least) {
                least = off;
                best = mid;
            }
        }
        return best;
    }

    private double out(int i, int n) {
        if (n < 0) {
            return MAT[n - FIRST];
        }
        if (n == EDGE) {
            return FRAME + (i % 2 == 0 ? 0.6 : -0.7);
        }
        if (n >= WALL) {
            return 84;
        }
        return FREE + PITCH * (n + i / (double) M + 0.3 * (dice(200 + n * M + i) - 0.5));
    }

    /** The knot where a spoke and a turn meet. */
    private float[] knot(int i, int n) {
        if (i == M && n >= 0 && n < TURNS) {
            return n + 1 < TURNS ? knot(0, n + 1) : knot(0, EDGE); // a turn ends where the next one begins, and the outermost at the frame
        }
        int k = Math.floorMod(i, M);
        if (k % 2 == 1 && n == FINE - 1) { // where a spoke begins that isn't there further in
            float[] a = knot(k - 1, n);
            float[] b = knot(k + 1, n);
            return new float[]{(a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2};
        }
        double a = angle(k);
        double r = out(k, n);
        float px = (float) (x + Math.cos(a) * r);
        float pz = (float) (z + Math.sin(a) * r);
        float y = n == WALL ? rim + 2 + 9 * (dice(300 + k) - 0.5f) : high(px, pz) - (n == EDGE && k % 2 == 1 ? 0.4f : 0);
        return new float[]{px, y, pz};
    }

    private Strand[] strands() {
        List<Strand> out = new ArrayList<>();
        for (int n = FIRST; n <= EDGE; n++) {
            boolean coarse = n < FINE;
            for (int i = 0; i < M; i += coarse ? 2 : 1) {
                float[] a = knot(i, n);
                float[] b = knot(i + (coarse ? 2 : 1), n);
                out.add(new Strand(out.size(), false, n < 0 || n == EDGE, i, n, a[0], a[1], a[2], b[0], b[1], b[2]));
            }
        }
        for (int i = 0; i < M; i++) {
            for (int n = i % 2 == 0 ? FIRST : FINE - 1; n < (i % 2 == 0 ? WALL : EDGE); n++) {
                float[] a = knot(i, n);
                float[] b = knot(i, n + 1);
                out.add(new Strand(out.size(), true, true, i, n, a[0], a[1], a[2], b[0], b[1], b[2]));
            }
        }
        // By square of the map, so that nobody has to look through all of them.
        for (Strand s : out) {
            int x0 = cell(Math.min(s.ax, s.bx) - 1);
            int x1 = cell(Math.max(s.ax, s.bx) + 1);
            int z0 = cell(Math.min(s.az, s.bz) - 1);
            int z1 = cell(Math.max(s.az, s.bz) + 1);
            for (int cx = x0; cx <= x1; cx++) {
                for (int cz = z0; cz <= z1; cz++) {
                    double mx = (cx + 0.5 - CELLS / 2.0) * CELL;
                    double mz = (cz + 0.5 - CELLS / 2.0) * CELL;
                    if (flat(s, mx, mz) < CELL * 0.71 + 1) {
                        (cells[cz * CELLS + cx] == null ? cells[cz * CELLS + cx] = new ArrayList<>(4) : cells[cz * CELLS + cx]).add(s);
                    }
                }
            }
        }
        return out.toArray(new Strand[0]);
    }

    private static double flat(Strand s, double px, double pz) {
        double dx = s.bx - s.ax;
        double dz = s.bz - s.az;
        double u = Math.clamp(((px - s.ax) * dx + (pz - s.az) * dz) / Math.max(1e-6, dx * dx + dz * dz), 0, 1);
        return Math.hypot(s.ax + dx * u - px, s.az + dz * u - pz);
    }

    private static final int CELL = 4;
    private static final int CELLS = 48;
    private final List<Strand>[] cells = lists();

    @SuppressWarnings("unchecked")
    private static List<Strand>[] lists() {
        return new List[CELLS * CELLS];
    }

    private static int cell(double p) {
        return Math.clamp((int) Math.floor(p / CELL) + CELLS / 2, 0, CELLS - 1);
    }

    /** Those that may pass within a block of a place, whether they are there or not. */
    public List<Strand> about(double px, double pz) {
        List<Strand> l = cells[cell(pz) * CELLS + cell(px)];
        return l == null ? List.of() : l;
    }

    /** All it has when it is whole. */
    public Strand[] all() {
        return all;
    }

    /** The strands that come to one end of another: its first end, or its second. */
    public List<Strand> at(Strand s, boolean second) {
        float ex = second ? s.bx : s.ax;
        float ey = second ? s.by : s.ay;
        float ez = second ? s.bz : s.az;
        List<Strand> out = new ArrayList<>(4);
        for (Strand o : about(ex, ez)) {
            if (o != s && o.far(ex, ey, ez) < 0.08) {
                out.add(o);
            }
        }
        return out;
    }

    /** Whether it was there when the world was made: spun already, and not lost since. */
    public boolean made(Strand s) {
        if (!s.dry && spun < 1 && order(s) >= spun) {
            return false;
        }
        if (worn <= 0) {
            return true;
        }
        float mx = (s.ax + s.bx) / 2;
        float mz = (s.az + s.bz) / 2;
        float lost = 0.72f * (0.5f + 0.62f * patches.GetNoise(mx, mz)) + 0.28f * dice(1000 + s.id);
        // The spiral goes first, what the frame hangs on last; and what has lost its spokes goes with them.
        return lost > worn * (!s.dry ? 1 : s.n >= EDGE ? 0.35f : s.n < 0 ? 0.5f : 0.62f);
    }

    /** When in the making of it a piece of the spiral is laid, 0 to 1: from the outside in. */
    public float order(Strand s) {
        return s.dry ? 0 : 1 - (s.n * M + s.i + 0.5f) / (TURNS * M);
    }

    /** Whether a place is within {@code slack} of a strand that was there when the world was made. */
    boolean strand(double px, double py, double pz, double slack) {
        if (py < lowest() - slack || py > highest() + slack) {
            return false;
        }
        double level = high(px, pz);
        if (Math.abs(py - level) > 1.4 + slack && Math.hypot(px - x, pz - z) < FRAME - 1) {
            return false;
        }
        for (Strand s : about(px, pz)) {
            if (s.far(px, py, pz) < s.thick() + slack && made(s)) {
                return true;
            }
        }
        return false;
    }
}
