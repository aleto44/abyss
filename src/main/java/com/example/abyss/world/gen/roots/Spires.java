package com.example.abyss.world.gen.roots;

import com.example.abyss.world.gen.GridGenerator;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The spires: shards of the Splinters' stone that the forest's roots, thickening under them for
 * ages, levered up on end. They stand all over the Cloud Floor, sheer-sided and jagged:
 * <ul>
 *   <li>a ring of the tallest, up to ~{@value #CENTRE_MAX} high, round the Hollow's root, splayed
 *       out from it as if it had burst up through the stone;</li>
 *   <li>a cluster over every giant tree, taller the bigger the tree;</li>
 *   <li>lone spires between, where lesser roots broke through.</li>
 * </ul>
 * They are the stone as it breaks in nature, along its joints and its beds:
 * <ul>
 *   <li><b>Pillars</b>: the stone's vertical joints (a jittered grid of points, a few dozen
 *       blocks apart) cut each one into columns, every column standing to its own height, so the
 *       outline is a cluster of sheer faces and the top a stair of them, highest in the middle.
 *       Each column broke off along a bed, so its top is a flat ledge (grassed where it can
 *       hold soil) at a multiple of the bed's thickness, and the stone's layers run level
 *       through it. The joints between columns are open slots, deep, their edges chipped.</li>
 *   <li><b>Slabs</b>: a bed of stone levered up whole and tilted, its upper face a plane rising
 *       to a broken top edge, its layers parallel to that face; joints cut it too.</li>
 * </ul>
 * A rubble apron lies round every one. This is a height added to the land ({@link #sample});
 * the roots on the surface lie under it, so they come out of the spires' walls.
 * <p>
 * Built once with the forest; thread-safe to read.
 */
public final class Spires {

    /** The tallest spire round the Hollow, above the land. */
    public static final int CENTRE_MAX = 2050;
    private static final int CELL = 128;
    private static final int SPAN = 3328;
    private static final int GRID = 2 * SPAN / CELL;

    private final List<float[]> shards = new ArrayList<>();
    private final int[][] cells = new int[GRID * GRID][];

    // Per shard: cx, cz, cos, sin, A (half length), B (half width), H, tilt, slab (0/1), joint spacing,
    // bed thickness, hash seed, foot
    private static final int CX = 0, CZ = 1, CO = 2, SI = 3, A = 4, B = 5, H = 6, TILT = 7, SLAB = 8, JOINT = 9,
            BED = 10, SEED = 11, FOOT = 12;

    private final List<float[]> keepClear;

    Spires(SplittableRandom rnd, float[] gx, float[] gz, float[] grt, float[] greach, int elder, List<float[]> keepClear,
           float wall) {
        this.keepClear = keepClear;
        // Round the root: the tallest, splayed out from it.
        int ring = 12 + rnd.nextInt(4);
        for (int i = 0; i < ring; i++) {
            float a = (float) (Math.PI * 2 * (i + 0.7 * (rnd.nextDouble() - 0.5)) / ring);
            float d = HollowTree.OUTER + 140f + 900f * (float) Math.pow(rnd.nextDouble(), 1.4);
            float u = (d - HollowTree.OUTER) / 1100f;
            float h = CENTRE_MAX * (1f - 0.55f * u) * (0.7f + 0.3f * (float) rnd.nextDouble());
            float len = 130f + 200f * (float) rnd.nextDouble();
            add(rnd, (float) Math.cos(a) * d, (float) Math.sin(a) * d, a + 0.4f * (float) (rnd.nextDouble() - 0.5),
                    len, len * (0.4f + 0.3f * (float) rnd.nextDouble()), h, d + len < wall, 0.0);
        }
        // A second, lower ring among the mountain's flanks.
        for (int i = 0; i < 18; i++) {
            float a = (float) (rnd.nextDouble() * Math.PI * 2);
            float d = 1100f + 900f * (float) rnd.nextDouble();
            float h = 500f + 800f * (float) rnd.nextDouble();
            float len = 70f + 160f * (float) rnd.nextDouble();
            add(rnd, (float) Math.cos(a) * d, (float) Math.sin(a) * d, a + (float) (rnd.nextDouble() - 0.5),
                    len, len * (0.35f + 0.45f * (float) rnd.nextDouble()), h, true, 0.35);
        }
        // Over each giant: a cluster, the tallest near the trunk.
        for (int g = 0; g < gx.length; g++) {
            int n = 4 + (int) (grt[g] / 14f) + rnd.nextInt(3) + (g == elder ? 3 : 0);
            float spread = 0.85f * greach[g];
            for (int i = 0; i < n; i++) {
                float a = (float) (rnd.nextDouble() * Math.PI * 2);
                float d = spread * (float) Math.pow(rnd.nextDouble(), 0.8);
                float x = gx[g] + (float) Math.cos(a) * d;
                float z = gz[g] + (float) Math.sin(a) * d;
                float near = 1f - 0.6f * d / spread;
                float h = Math.min(1250f, grt[g] * (9f + 15f * (float) rnd.nextDouble()) * near * (g == elder ? 1.3f : 1f));
                float len = 50f + 4.5f * grt[g] * (float) (0.4 + 0.8 * rnd.nextDouble());
                add(rnd, x, z, (float) (rnd.nextDouble() * Math.PI), len, len * (0.35f + 0.5f * (float) rnd.nextDouble()),
                        h, (float) Math.hypot(x, z) + len < wall, 0.3);
            }
        }
        // Lone spires between, where lesser roots broke through.
        for (int i = 0; i < 160; i++) {
            float a = (float) (rnd.nextDouble() * Math.PI * 2);
            float d = 900f + (wall - 1100f) * (float) Math.sqrt(rnd.nextDouble());
            float h = 120f + 650f * (float) Math.pow(rnd.nextDouble(), 1.6);
            float len = 30f + 90f * (float) rnd.nextDouble();
            add(rnd, (float) Math.cos(a) * d, (float) Math.sin(a) * d, (float) (rnd.nextDouble() * Math.PI),
                    len, len * (0.4f + 0.5f * (float) rnd.nextDouble()), h, d + len < wall, 0.45);
        }
        index();
    }

    private void add(SplittableRandom rnd, float x, float z, float angle, float a, float b, float h, boolean ok,
                     double slabChance) {
        if (!ok || Math.hypot(x, z) < HollowTree.OUTER + 60f + b) {
            return;
        }
        // Not over a tunnel's mouth.
        for (float[] t : keepClear) {
            if (Math.hypot(x - t[0], z - t[1]) < t[2] + a * 1.8f + 80f) {
                return;
            }
        }
        float[] s = new float[13];
        boolean slab = rnd.nextDouble() < slabChance;
        s[CX] = x;
        s[CZ] = z;
        s[CO] = (float) Math.cos(angle);
        s[SI] = (float) Math.sin(angle);
        s[A] = a;
        // A slab is a bed on edge: thin across, a little lower.
        s[B] = Math.max(slab ? 14f : 18f, slab ? b * 0.45f : b);
        s[H] = slab ? h * 0.7f : h;
        s[TILT] = (float) (rnd.nextDouble() - 0.5) * 0.4f;
        s[SLAB] = slab ? 1f : 0f;
        s[JOINT] = Math.max(9f, Math.min(42f, (slab ? a : s[B]) * (0.35f + 0.2f * (float) rnd.nextDouble())));
        s[BED] = Math.max(5f, Math.min(48f, s[H] / (10f + 8f * (float) rnd.nextDouble())));
        s[SEED] = rnd.nextInt(1 << 20);
        s[FOOT] = 1.3f + 0.4f * (float) rnd.nextDouble();
        shards.add(s);
    }

    private void index() {
        List<List<Integer>> tmp = new ArrayList<>();
        for (int i = 0; i < GRID * GRID; i++) {
            tmp.add(null);
        }
        for (int id = 0; id < shards.size(); id++) {
            float[] s = shards.get(id);
            float ext = s[A] * s[FOOT] * 1.15f;
            int i0 = Math.max(0, (int) Math.floor((s[CX] - ext + SPAN) / CELL));
            int i1 = Math.min(GRID - 1, (int) Math.floor((s[CX] + ext + SPAN) / CELL));
            int k0 = Math.max(0, (int) Math.floor((s[CZ] - ext + SPAN) / CELL));
            int k1 = Math.min(GRID - 1, (int) Math.floor((s[CZ] + ext + SPAN) / CELL));
            for (int k = k0; k <= k1; k++) {
                for (int i = i0; i <= i1; i++) {
                    List<Integer> l = tmp.get(k * GRID + i);
                    if (l == null) {
                        l = new ArrayList<>();
                        tmp.set(k * GRID + i, l);
                    }
                    l.add(id);
                }
            }
        }
        for (int i = 0; i < GRID * GRID; i++) {
            List<Integer> l = tmp.get(i);
            if (l != null) {
                cells[i] = l.stream().mapToInt(Integer::intValue).toArray();
            }
        }
    }

    /** Every spire: where its middle is (x and z), half its length and width, how high it stands, and 1 for a tilted slab. */
    public List<float[]> all() {
        return shards.stream().map(s -> new float[]{s[CX], s[CZ], s[A], s[B], s[H], s[SLAB]}).toList();
    }

    /** How many spires there are. */
    public int count() {
        return shards.size();
    }

    /**
     * The spires at (x, z): {@code out[0]} how high they stand above the land there, {@code out[1]}
     * how far the stone's layers are shifted there (along a slab's tilt; level in a pillar),
     * {@code out[2]} 1 where this is a flat ledge that can hold soil, else 0, {@code out[3]} 1 inside
     * a spire's stone (where {@code out[1]} replaces the land's layers), 0 on the land or rubble.
     */
    public void sample(float x, float z, float[] out) {
        out[0] = 0f;
        out[1] = 0f;
        out[2] = 0f;
        out[3] = 0f;
        int i = (int) Math.floor((x + SPAN) / CELL);
        int k = (int) Math.floor((z + SPAN) / CELL);
        if (i < 0 || k < 0 || i >= GRID || k >= GRID) {
            return;
        }
        int[] ids = cells[k * GRID + i];
        if (ids == null) {
            return;
        }
        float best = 0f;
        float foot = 0f;
        for (int id : ids) {
            float[] s = shards.get(id);
            float dx = x - s[CX];
            float dz = z - s[CZ];
            float along = dx * s[CO] + dz * s[SI];
            float across = -dx * s[SI] + dz * s[CO];
            float q = shape(along / s[A], across / s[B]);
            if (q >= s[FOOT] * 1.25f) {
                continue;
            }
            // The two nearest joint points: which column this is, and how far to the joint.
            float j = s[JOINT];
            int seed = (int) s[SEED];
            int ia = (int) Math.floor(along / j);
            int ic = (int) Math.floor(across / j);
            float d1 = Float.MAX_VALUE;
            float d2 = Float.MAX_VALUE;
            float c1a = 0f;
            float c1c = 0f;
            int h1 = 0;
            float c2a = 0f;
            float c2c = 0f;
            int h2 = 0;
            for (int dc = -1; dc <= 1; dc++) {
                for (int da = -1; da <= 1; da++) {
                    int hh = GridGenerator.mix(seed, ia + da, ic + dc);
                    float pa = (ia + da + 0.15f + 0.7f * GridGenerator.unit(hh, 0)) * j;
                    float pc = (ic + dc + 0.15f + 0.7f * GridGenerator.unit(hh, 10)) * j;
                    float d = (pa - along) * (pa - along) + (pc - across) * (pc - across);
                    if (d < d1) {
                        d2 = d1;
                        c2a = c1a;
                        c2c = c1c;
                        h2 = h1;
                        d1 = d;
                        c1a = pa;
                        c1c = pc;
                        h1 = hh;
                    } else if (d < d2) {
                        d2 = d;
                        c2a = pa;
                        c2c = pc;
                        h2 = hh;
                    }
                }
            }
            float col = column(s, c1a, c1c, h1);
            boolean slab = s[SLAB] > 0.5f;
            if (col <= 0f) {
                // No column here: the rubble apron.
                float fq = (q - 1f) / (s[FOOT] - 1f);
                if (q > 0.6f && fq < 1f) {
                    float f = (1f - GridGenerator.clamp01(fq)) * Math.min(0.07f * s[H], 55f);
                    foot = Math.max(foot, f * f / Math.max(1f, Math.min(0.07f * s[H], 55f)));
                }
                continue;
            }
            // The open joint between this column and the next; rain has fluted the faces.
            float e = (float) (Math.sqrt(d2) - Math.sqrt(d1)) + flutes(x, z);
            float slot = 1.2f + 0.04f * j;
            float hh = col;
            boolean ledge = !slab;
            if (!slab && e >= slot) {
                // The column's face steps in at each tier, each a set of beds broken back.
                hh = tiers(s, col, h1, 0.5f * (e - slot));
            }
            if (slab) {
                // The bed's face: a plane rising along the slab to the column's broken top.
                float u = GridGenerator.clamp01((along / s[A] + 1f) * 0.5f);
                hh = Math.min(col, s[H] * (0.08f + 0.92f * u));
            }
            if (e < slot) {
                float other = column(s, c2a, c2c, h2);
                hh = Math.max(0f, Math.min(hh, other <= 0f ? hh : other)) * 0.35f;
                ledge = false;
            } else if (slab && e < slot + 3f) {
                hh -= (slot + 3f - e) * 1.4f;
                ledge = false;
            }
            if (hh > best) {
                best = hh;
                // Level beds through a pillar; a slab's run parallel to its face.
                out[1] = slab ? s[H] / (2f * s[A]) * along : 0f;
                out[2] = ledge ? 1f : 0f;
                out[3] = 1f;
            }
        }
        if (best < foot) {
            out[0] = foot;
            out[1] = 0f;
            out[2] = 0f;
            out[3] = 0f;
        } else {
            out[0] = best;
        }
    }

    /**
     * How high a column of height {@code col} stands {@code in} blocks in from its face: it rises
     * in 2–9 tiers, each set back from the one under it (a fifth of the joint spacing across them
     * all), so its face is a stack of ledges.
     */
    private static float tiers(float[] s, float col, int h, float in) {
        int t = Math.min(9, 2 + (int) (col / 120f));
        float tier = col / t;
        float back = 0f;
        float top = 0f;
        for (int k = 0; k < t; k++) {
            if (k > 0) {
                // Set back within the room the column has, a fifth of the joint spacing in all.
                back += 0.2f * s[JOINT] / (t - 1) * (0.4f + 1.2f * GridGenerator.unit(GridGenerator.mix(h, k), 4));
            }
            if (back > in) {
                break;
            }
            top = (k + 1) * tier;
        }
        return Math.max(s[BED], (float) Math.floor(top / s[BED]) * s[BED]);
    }

    /** Vertical grooves worn down the faces, ±2.6 blocks of depth over a few blocks. */
    private static float flutes(float x, float z) {
        return 1.6f * (float) (Math.sin(x * 0.9 + 2.0 * Math.sin(z * 0.31)) * Math.sin(z * 0.83 + 2.0 * Math.sin(x * 0.27)))
                + 1.0f * (float) Math.sin(x * 0.23 + z * 0.19 + 1.7 * Math.sin(x * 0.07));
    }

    /** A blocky ellipse: under 1 inside the footprint. */
    private static float shape(float u, float v) {
        float au = Math.abs(u);
        float av = Math.abs(v);
        return (float) Math.pow(Math.pow(au, 2.5) + Math.pow(av, 2.5), 1.0 / 2.5);
    }

    /**
     * How high the column round joint point (pa, pc) stands, or 0 where its point lies outside
     * the footprint: tallest in the middle, each at its own height, broken off at a bed.
     */
    private static float column(float[] s, float pa, float pc, int h) {
        float u = pa / s[A];
        float q = shape(u, pc / s[B]);
        if (q >= 1f) {
            return 0f;
        }
        float r1 = GridGenerator.unit(h, 20);
        float r2 = GridGenerator.unit(GridGenerator.mix(h, 7), 0);
        float hh;
        if (s[SLAB] > 0.5f) {
            // A slab's top edge breaks off column by column.
            hh = s[H] * (0.7f + 0.3f * r1);
        } else {
            float prof = (float) Math.pow(1f - Math.pow(q, 2.5), 0.55);
            // The middle columns stand near full height; the outer ones vary more.
            float spread = q < 0.35f ? 0.15f : 0.45f;
            hh = s[H] * prof * (1f - spread + spread * r1) * (1f + s[TILT] * u);
            if (r2 < 0.12f) {
                // One broke off low.
                hh *= 0.35f + 0.3f * r2 / 0.12f;
            }
        }
        // Broken off along a bed.
        return Math.max(s[BED], (float) Math.floor(hh / s[BED]) * s[BED]);
    }
}
