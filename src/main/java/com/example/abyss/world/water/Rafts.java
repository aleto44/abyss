package com.example.abyss.world.water;

import com.example.abyss.world.gen.dome.DomeGenerator;

import java.util.List;

import static com.example.abyss.world.gen.GridGenerator.mix;
import static com.example.abyss.world.gen.GridGenerator.unit;

/**
 * Oceania's log rafts: fallen trunks, alone or a few side by side, some floating with fungus
 * on them, some sunk to the bed. Where they are is a formula of the seed, one chance per
 * {@value #CELL}-block cell.
 * <p>
 * The sunken ones are part of the terrain ({@link DomeGenerator}). The floating ones ride the
 * sea ({@link OceaniaSea#height}): each log sits at the water's height under it and tips with
 * the swell along its length, so they are not terrain but models ({@code render/RaftRenderer}),
 * and ground that moves for a body to stand on ({@link RaftGround}). A floating log is a capsule:
 * a rod of its radius with round ends, its sizes rounded to the few the renderer builds
 * ({@link #RADII} radii, lengths in tens), so the log drawn and the log stood on are one shape.
 */
public final class Rafts {

    /** One raft's chance per cell this many blocks across. */
    public static final int CELL = 170;
    /** Rafts lie between these distances from the axis. */
    static final float INNER = 520f;
    static final float OUTER = DomeGenerator.SEA_RADIUS - 200f;
    /** How far a log's axis floats above the water under it. */
    public static final float FREEBOARD = 0.5f;
    /** The most a log reaches from its cell's point: half the longest, and the side offset. */
    static final float REACH = 120f;
    /** The same, for the generator: how far past a chunk to look for cells. */
    public static final float REACH_FROM_CELL = REACH;
    /** How many radii a floating log comes in, from {@value #MIN_RADIUS} to {@value #MAX_RADIUS}. */
    public static final int RADII = 4;
    static final float MIN_RADIUS = 2.5f;
    static final float MAX_RADIUS = 6f;

    /**
     * A log: its middle (x, z), the direction along it (cos, sin of {@code angle}), its length
     * and radius, whether it sank, and a hash for what grows on it.
     */
    public record Log(float x, float z, float angle, float length, float radius, boolean sunk, int hash) {

        public float dirX() {
            return (float) Math.cos(angle);
        }

        public float dirZ() {
            return (float) Math.sin(angle);
        }
    }

    /** Something so large that the logs in its way go aside for it. */
    public interface Wake {
        /** How far a log is off its place at a time of the sea, into out: x, z, and how far it is turned; false where it lies as ever. */
        boolean moves(Log log, float seconds, double[] out);
    }

    /** What goes about on that sea, if anything does. */
    public Wake wake;
    private final double[] off = new double[3];

    /** Where a floating log lies now: its place, or as far aside as something has pushed it. */
    public Log now(Log log, float seconds) {
        return wake == null || !wake.moves(log, seconds, off) ? log
                : new Log((float) (log.x() + off[0]), (float) (log.z() + off[1]), (float) (log.angle() + off[2]), log.length(), log.radius(), false, log.hash());
    }

    /** The most a wake moves a log. */
    public static final float ASIDE = 140f;

    private final int seed;

    /** For the world's seed: the same rafts the generator places. */
    public Rafts(long worldSeed) {
        this.seed = DomeGenerator.raftSeed(worldSeed);
    }

    /** The logs of cell (i, k) into {@code out}, for the generator's seed. */
    public static void cell(int seed, int i, int k, List<Log> out) {
        int h = mix(seed, i, k, 0x4AF7);
        if (unit(h, 0) >= 0.55f) {
            return;
        }
        float x = (i + 0.2f + 0.6f * unit(h, 10)) * CELL;
        float z = (k + 0.2f + 0.6f * unit(h, 20)) * CELL;
        float r = (float) Math.sqrt(x * x + z * z);
        if (r < INNER || r > OUTER) {
            return;
        }
        int h2 = mix(h, 1);
        boolean sunk = unit(h2, 0) < 0.25f;
        float a = unit(h2, 10) * 3.1416f;
        float ca = (float) Math.cos(a);
        float sa = (float) Math.sin(a);
        int logs = 1 + (h2 >>> 30);
        for (int l = 0; l < logs; l++) {
            int hl = mix(h2, l + 5);
            float len = 60f + 140f * unit(hl, 0);
            float rad = MIN_RADIUS + (MAX_RADIUS - MIN_RADIUS) * unit(hl, 10);
            if (!sunk) {
                // To the shapes the renderer builds: what is drawn is what is stood on.
                len = length(len);
                rad = radius(radiusIndex(rad));
            }
            float off = (l - (logs - 1) * 0.5f) * 13f;
            out.add(new Log(x - sa * off, z + ca * off, a, len, rad, sunk, hl));
        }
    }

    /** Half the length of log a clump of mushrooms on it covers. */
    public static final int CLUMP_HALF = 8;
    /** The most clumps on one log. */
    public static final int MAX_CLUMPS = 4;

    /**
     * The clumps of mushrooms growing on a floating log: each one's middle, in blocks from the
     * log's middle along it, into {@code along}, and its hash (for its look) into {@code hashes},
     * both at least {@link #MAX_CLUMPS} long. Returns how many.
     */
    public static int clumps(Log log, float[] along, int[] hashes) {
        int n = 0;
        for (int m = 0; m < MAX_CLUMPS; m++) {
            int hm = mix(log.hash(), m);
            if (unit(hm, 0) < 0.4f) {
                continue;
            }
            along[n] = (unit(hm, 10) - 0.5f) * (log.length() - 2 * CLUMP_HALF);
            hashes[n] = hm;
            n++;
        }
        return n;
    }

    /** Which of the {@link #RADII} sizes a radius rounds to. */
    public static int radiusIndex(float radius) {
        return Math.max(0, Math.min(RADII - 1, (int) ((radius - MIN_RADIUS) / (MAX_RADIUS - MIN_RADIUS) * RADII)));
    }

    /** The radius of size {@code index}. */
    public static float radius(int index) {
        return MIN_RADIUS + (MAX_RADIUS - MIN_RADIUS) * (index + 0.5f) / RADII;
    }

    /** A length in whole tens of blocks, 60 to 200. */
    public static int length(float length) {
        return Math.max(60, Math.min(200, 10 * Math.round(length / 10f)));
    }

    /** The floating logs whose middles are within {@code reach} of (x, z), into {@code out}. */
    public void floatingNear(float x, float z, float reach, List<Log> out) {
        java.util.ArrayList<Log> cell = new java.util.ArrayList<>(4);
        float grow = reach + REACH;
        int i0 = (int) Math.floor((x - grow) / CELL);
        int i1 = (int) Math.floor((x + grow) / CELL);
        int k0 = (int) Math.floor((z - grow) / CELL);
        int k1 = (int) Math.floor((z + grow) / CELL);
        for (int k = k0; k <= k1; k++) {
            for (int i = i0; i <= i1; i++) {
                cell.clear();
                cell(seed, i, k, cell);
                for (Log log : cell) {
                    float dx = log.x() - x;
                    float dz = log.z() - z;
                    if (!log.sunk() && dx * dx + dz * dz <= reach * reach) {
                        out.add(log);
                    }
                }
            }
        }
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
        out[0] = 0.25f * (a + 2f * m + b) + FREEBOARD;
        out[1] = (b - a) / log.length();
    }
}
