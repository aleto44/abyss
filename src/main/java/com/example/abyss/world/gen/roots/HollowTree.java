package com.example.abyss.world.gen.roots;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.FineShapes;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.PerSeed;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * The Hollow: the first and greatest tree of the forest, which grew right under the core, on the
 * axis. When the core sank on, the geyser it left came up through this tree; the steam killed it
 * and rotted it out from inside, and now it is a tube of dead wood the breath blows through. It
 * is the way down through two layers.
 * <ul>
 *   <li><b>The trunk</b>, in the Upside-Down Forest: dead and hollow, hanging from the ceiling,
 *       some {@value #TRUNK_OUTER} in radius, its strands splaying far out into the ceiling at the
 *       top and broken off under the canopy, rootlets hanging from the break. Inside it the hollow
 *       widens to {@value #TRUNK_INNER}. Its limbs and its other great roots, as big as the one
 *       below, are {@link RootedForest}'s.</li>
 *   <li><b>The taproot</b>, the behemoth: one root {@value #OUTER} in radius climbing the
 *       Splinters' stone, wandering as it goes, its wall {@value #WALL} of solid
 *       dead wood, rotted through in windows. Where the stone split away from it there is a
 *       crevasse round it, and its outside shows: the strands it grew from, fused, as a fig's
 *       trunk is.</li>
 *   <li><b>The stump</b>: where the root broke out at the top of the stone it lifted the
 *       highest mountain on the Cloud Floor round itself ({@link RootedForest#surfaceBase}), and
 *       broke off at the summit as a dead stump does: one shell of wood round the hollow, standing
 *       tall and splintered on one side and broken low on the rest, its wall thinning to a
 *       ragged edge of vertical splinters, split by cracks, mossy at the foot, with a dark cleft
 *       into the hollow and rotten wood heaped round it inside and out ({@link #stump}).</li>
 * </ul>
 * Inside, small bracket fungus grows on the rotten wood in colonies ({@link WallFungus}), and among it
 * larger ones, in tiers: shelves to land and to build on ({@link #shelves}). The middle is open all the way down.
 * <p>
 * Each generator that draws it asks {@link #block} first near the axis, and {@link #cube} for what
 * is {@code FINE}. The strands' paths are built once per seed and shared; an instance adds noise and
 * the fungus asked for last, so keep one per generator.
 */
public final class HollowTree {

    /** Radius of the hollow inside the root. */
    public static final float INNER = 170f;
    /** Thickness of the root's solid wall, under its strands. */
    public static final float WALL = 55f;
    /** The root's outside, strands and all. */
    public static final float OUTER = 255f;
    /** Radius of the hollow inside the trunk, and of the trunk's outside. */
    public static final float TRUNK_INNER = 280f;
    public static final float TRUNK_OUTER = 430f;
    /** Where the trunk ends, under the canopy, and its dead crown spreads from (the strands end within 60 of it). */
    public static final int BOTTOM = (int) Canopy.MID - 230;
    /** How many root strands make up the trunk. */
    static final int STRANDS = 30;
    private static final int CEILING = RootedForest.CEILING;
    private static final int SUMMIT = RootedForest.SUMMIT;
    /** Brackets stay clear of the layer boundaries, where the shaft must run straight on. */
    private static final int[] BOUNDARIES = {Layer.CLOUD_FLOOR.getYEnd(), Layer.THE_SPLINTERS.getYEnd()};
    /** A shelf goes on this far behind where the wall should be, for the wall is uneven; and its rim waves out to this much of its size. */
    private static final float BACK = 14f;
    private static final float RIM = 1.12f;
    /** How far the taproot's middle wanders off the axis. */
    private static final float WANDER = 60f;
    /** More than the noise in {@link #inner} ever narrows the hollow by. */
    private static final float INNER_ROUGH = 20f;
    /** How far the trunk's strands splay out into the ceiling. */
    private static final float FLARE = 330f;
    /** Where the trunk's broken end begins: its wall reaches down from here, further on its long side. */
    static final float BREAK_TOP = BOTTOM + 30f;
    /** How far the broken end hangs on its long side. */
    private static final float END_DROP = 240f;
    /** Slats round the broken end. */
    private static final int END_SLATS = 160;
    /** The stump's tallest standing side, above the summit. */
    private static final float STUMP_MAX = 400f;
    /** Rows of the strand table: from the lowest rootlet to above the tallest splinter. */
    private static final int Y_MIN = BOTTOM - 280;
    private static final int Y_MAX = SUMMIT + (int) STUMP_MAX + 10;
    /** Angles round the stump that its top heights are kept for. */
    private static final int ANGLES = 1024;

    /**
     * Strand positions and radii per row, the larger brackets inside and the first to look at from each row; and the
     * stump's broken top: its height above the summit by angle, and the angle of the cleft.
     */
    private record Strands(float[] x, float[] z, float[] r, float[] ringIn, float[] ringOut, Bracket[] brackets, int[] firstShelf,
                           float[] stumpTop, float cleft, int endSeed) {
    }

    /**
     * One of the larger brackets, a shelf somebody can stand on: it grows out of the wall at (x, z), its top at about {@code y} there, away from
     * the direction (dx, dz) and {@code reach} into the hollow, {@code half} to either side along the wall, {@code thick} at the wall.
     * {@code clump} is how many small stalked mushrooms grow on it.
     */
    record Bracket(float x, float y, float z, float dx, float dz, float reach, float half, float thick, int clump, int hash) {

        /** The height of its top, t of the way to its lip. */
        float top(float t) {
            return y + 1f + thick * (0.75f * (1f - t * t) - 0.35f * t);
        }
    }

    private static final Map<Long, Strands> BY_SEED = PerSeed.map();

    private final Strands s;
    private final FastNoiseLite inner;
    private final FastNoiseLite holes;
    private final FastNoiseLite rot;
    private final FastNoiseLite streaks;
    private final FastNoiseLite gap;
    private final FastNoiseLite rim;
    private final FastNoiseLite zone;
    private final WallFungus fungus;

    public HollowTree(long seed) {
        s = BY_SEED.computeIfAbsent(seed, HollowTree::build);
        inner = roughness(seed);
        holes = GridGenerator.noise(seed ^ 0x4013L, 1f / 16f, 2);
        rot = GridGenerator.noise(seed ^ 0x4012L, 1f / 26f, 2);
        streaks = GridGenerator.noise(seed ^ 0x4015L, 1f / 9f, 1);
        gap = GridGenerator.noise(seed ^ 0x4017L, 1f / 110f, 2);
        rim = GridGenerator.noise(seed ^ 0x4018L, 1f / 25f, 1);
        zone = GridGenerator.noise(seed ^ 0x4019L, 1f / 7f, 1);
        fungus = new WallFungus(this, seed);
    }

    /** How far out from the axis the tree reaches at most: callers check it from here in. */
    public static float reach() {
        return TRUNK_OUTER + FLARE + 80f;
    }

    /** Radius of the hollow at height y, before its ridges. */
    static float hollowRadius(float y) {
        if (y >= CEILING) {
            return INNER;
        }
        return INNER + (TRUNK_INNER - INNER) * GridGenerator.smoothstep(CEILING, CEILING - 160f, y);
    }

    /** Outer face of the solid wall at height y. */
    static float wallRadius(float y) {
        if (y >= CEILING) {
            return INNER + WALL;
        }
        return hollowRadius(y) + 80f;
    }

    /** Radius of the ring the strands stand on at height y. */
    static float ring(float y) {
        if (y > CEILING) {
            return INNER + WALL + 4f;
        }
        // The trunk: strands round the wall, splaying far out into the ceiling at the top.
        float f = GridGenerator.smoothstep(CEILING - FLARE, CEILING, y);
        return wallRadius(y) + 40f + FLARE * f * f;
    }

    /** How far the taproot's middle is off the axis at height y, x and z: none at its ends. */
    static float wanderX(float y) {
        return wander(y, true);
    }

    static float wanderZ(float y) {
        return wander(y, false);
    }

    private static float wander(float y, boolean x) {
        if (y >= SUMMIT || y <= CEILING) {
            return 0f;
        }
        float t = (SUMMIT - y) / (SUMMIT - CEILING);
        float amp = WANDER * (float) Math.sin(Math.PI * t);
        float turn = 1.3f + 2.6f * (float) Math.PI * t;
        return amp * (float) (x ? Math.cos(turn) : Math.sin(turn));
    }

    private static Strands build(long seed) {
        SplittableRandom rnd = new SplittableRandom(seed ^ 0x4016L);
        float[] stumpTop = stumpTop(new SplittableRandom(seed ^ 0x401AL));
        float cleft = stumpCleft(stumpTop);
        int endSeed = (int) (seed ^ (seed >>> 32) ^ 0x401B);
        int rows = Y_MAX - Y_MIN + 1;
        float[] x = new float[rows * STRANDS];
        float[] z = new float[rows * STRANDS];
        float[] r = new float[rows * STRANDS];
        float[] ringIn = new float[rows];
        float[] ringOut = new float[rows];
        for (int i = 0; i < STRANDS; i++) {
            float a0 = (float) (Math.PI * 2 * (i + 0.6 * (rnd.nextDouble() - 0.5)) / STRANDS);
            float wa = 0.03f + 0.06f * (float) rnd.nextDouble();
            float wl = 120f + 260f * (float) rnd.nextDouble();
            float wp = (float) (rnd.nextDouble() * Math.PI * 2);
            float twist = 0.0003f * (float) (rnd.nextDouble() - 0.5);
            float out = 4f + 8f * (float) rnd.nextDouble();
            float ol = 60f + 160f * (float) rnd.nextDouble();
            float op = (float) (rnd.nextDouble() * Math.PI * 2);
            float size = 0.7f + 0.6f * (float) rnd.nextDouble();
            float sl = 40f + 80f * (float) rnd.nextDouble();
            float sp = (float) (rnd.nextDouble() * Math.PI * 2);
            // Each strand snapped at its own height: below the stump's broken top where it stands
            // (a rib on the shell), and at the trunk's break.
            float top = SUMMIT + topAt(stumpTop, a0) * (0.35f + 0.55f * (float) rnd.nextDouble());
            // At the broken end each strand stops short of the shell's edge, a rib on it.
            float bottom = BREAK_TOP - (BREAK_TOP - endAt(endSeed, a0)) * (0.35f + 0.55f * (float) rnd.nextDouble());
            rnd.nextDouble();
            rnd.nextDouble();
            rnd.nextDouble();
            for (int row = 0; row < rows; row++) {
                int y = Y_MIN + row;
                float a = a0 + wa * (float) Math.sin(y / wl + wp) + twist * (y - SUMMIT);
                float rc = ring(y) + out * (float) Math.sin(y / ol + op);
                float base = y > SUMMIT ? 20f : y > CEILING ? 22f : 52f;
                float rad = base * size * (1f + 0.22f * (float) Math.sin(y / sl + sp));
                if (y > SUMMIT) {
                    // On the stump: a rib on the shell's outside, drawing in as the shell thins.
                    float f = GridGenerator.clamp01((y - SUMMIT) / Math.max(1f, topAt(stumpTop, a0)));
                    rc = shell(INNER, f) + rad * 0.35f;
                    rad *= 1f - 0.55f * f;
                }
                if (y > top - 30f) {
                    // The broken end: thinning out.
                    rad *= Math.max(0f, (top - y) / 30f);
                }
                if (y < BREAK_TOP) {
                    // On the trunk's broken end: drawing in as the shell thins.
                    float f = endThin(endSeed, a0, y);
                    rc -= endPull(f);
                    rad *= 1f - 0.55f * f;
                }
                if (y < bottom) {
                    rad = 0f;
                } else if (y < bottom + 30f) {
                    rad *= (y - bottom) / 30f;
                }
                int k = row * STRANDS + i;
                x[k] = (float) Math.cos(a) * rc;
                z[k] = (float) Math.sin(a) * rc;
                r[k] = Math.max(0f, rad);
            }
        }
        for (int row = 0; row < rows; row++) {
            float lo = Float.MAX_VALUE;
            float hi = 0f;
            for (int i = 0; i < STRANDS; i++) {
                int k = row * STRANDS + i;
                if (r[k] <= 0f) {
                    continue;
                }
                float d = (float) Math.sqrt(x[k] * x[k] + z[k] * z[k]);
                lo = Math.min(lo, d - r[k]);
                hi = Math.max(hi, d + r[k]);
            }
            ringIn[row] = lo;
            ringOut[row] = hi;
        }
        Bracket[] shelves = brackets(seed, rnd);
        return new Strands(x, z, r, ringIn, ringOut, shelves, firstShelves(shelves), stumpTop, cleft, endSeed);
    }

    /**
     * The trunk's broken lower end, broken as the stump is but hanging ({@link BrokenEnd}):
     * where the wall ends at angle a, up to {@value #END_DROP} under {@link #BREAK_TOP} on its
     * long side.
     */
    static float endAt(int seed, float a) {
        return BREAK_TOP - END_DROP * BrokenEnd.height(seed, a, END_SLATS);
    }

    /** How far down the broken end's shell has thinned at angle a and height y: 0 to 1. */
    private static float endThin(int seed, float a, float y) {
        float start = BREAK_TOP + 60f;
        return GridGenerator.clamp01((start - y) / (start - endAt(seed, a)));
    }

    /** The trunk's outer wall where its broken end has thinned by f. */
    private static float endWall(float f) {
        return wallRadius(BOTTOM) - endPull(f);
    }

    /** How far the broken end's wall has drawn in where it has thinned by f. */
    private static float endPull(float f) {
        return 0.7f * (wallRadius(BOTTOM) - TRUNK_INNER) * (float) Math.pow(f, 1.2);
    }

    /**
     * The stump's broken top, its height above the summit at each angle. A dead stump keeps one
     * side standing tall where the wood was soundest, a lesser stand across from it, and is
     * broken low between; along the top the wood broke unevenly, and here and there a whole
     * section fell away, leaving a notch with sheer sides.
     */
    private static float[] stumpTop(SplittableRandom rnd) {
        float tall = (float) (rnd.nextDouble() * Math.PI * 2);
        float other = tall + 2.2f + 0.8f * (float) rnd.nextDouble();
        int waves = 9;
        float[] amp = new float[waves];
        float[] phase = new float[waves];
        for (int k = 0; k < waves; k++) {
            amp[k] = (float) (0.6 + 0.8 * rnd.nextDouble()) / (k + 2);
            phase[k] = (float) (rnd.nextDouble() * Math.PI * 2);
        }
        int notches = 3 + rnd.nextInt(3);
        float[] notchA = new float[notches];
        float[] notchW = new float[notches];
        float[] notchD = new float[notches];
        for (int k = 0; k < notches; k++) {
            notchA[k] = (float) (rnd.nextDouble() * Math.PI * 2);
            notchW[k] = 0.06f + 0.14f * (float) rnd.nextDouble();
            notchD[k] = 0.3f + 0.5f * (float) rnd.nextDouble();
        }
        // The wood broke in slats: runs of the rim 10 to 30 blocks round, each snapped at its own
        // height, so the top steps sharply from one to the next.
        float[] slat = new float[ANGLES];
        for (int i = 0; i < ANGLES; ) {
            int run = 8 + rnd.nextInt(16);
            float v = (float) rnd.nextDouble();
            for (int j = 0; j < run && i < ANGLES; j++, i++) {
                slat[i] = v;
            }
        }
        float[] top = new float[ANGLES];
        for (int i = 0; i < ANGLES; i++) {
            float a = (float) (Math.PI * 2 * i / ANGLES);
            float envelope = 90f
                    + (STUMP_MAX - 90f) * lobe(a, tall, 1.2f)
                    + 120f * lobe(a, other, 0.7f);
            float jag = 0f;
            for (int k = 0; k < waves; k++) {
                jag += amp[k] * (float) Math.sin((k + 3) * a + phase[k]);
            }
            float h = envelope * (0.55f + 0.45f * slat[i]) * (1f + 0.35f * jag);
            for (int k = 0; k < notches; k++) {
                if (angle(a, notchA[k]) < notchW[k]) {
                    h *= 1f - notchD[k];
                }
            }
            top[i] = Math.max(18f, Math.min(STUMP_MAX, h));
        }
        return top;
    }

    /** 1 at angle c, falling smoothly to 0 at {@code half} either side. */
    private static float lobe(float a, float c, float half) {
        float d = angle(a, c) / half;
        return d >= 1f ? 0f : 0.5f + 0.5f * (float) Math.cos(Math.PI * d);
    }

    /** The angle between a and b, 0 to pi. */
    private static float angle(float a, float b) {
        float d = (float) Math.abs(Math.IEEEremainder(a - b, Math.PI * 2));
        return d;
    }

    /** The stump's top height above the summit at angle a. */
    private static float topAt(float[] top, float a) {
        int i = (int) Math.floor(a / (Math.PI * 2) * ANGLES);
        return top[Math.floorMod(i, ANGLES)];
    }

    /** The cleft into the hollow: under the tall side's flank, where the wall is still high over it. */
    private static float stumpCleft(float[] top) {
        int best = 0;
        for (int i = 0; i < ANGLES; i++) {
            if (top[i] > top[best]) {
                best = i;
            }
        }
        return (float) (Math.PI * 2 * best / ANGLES) + 0.55f;
    }

    /** Outer face of the stump's shell, f of the way up from the summit to its top there: thinning upward. */
    private static float shell(float in, float f) {
        return in + WALL * (1f - 0.78f * (float) Math.pow(f, 1.2));
    }

    /**
     * The larger brackets, in tiers where the small ones ({@link WallFungus}) stand thickest: one that reaches further out, and others over,
     * under and beside it. None comes near the hollow's middle, which is open all the way down.
     */
    private static Bracket[] brackets(long seed, SplittableRandom rnd) {
        FastNoiseLite rough = roughness(seed);
        FastNoiseLite colony = WallFungus.colonies(seed);
        List<Bracket> out = new ArrayList<>();
        for (float y = SUMMIT - 60f; y > BOTTOM + 110f; ) {
            boolean near = false;
            for (int b : BOUNDARIES) {
                near |= Math.abs(y - b) < 45f;
            }
            if (!near) {
                float hr = hollowRadius(y);
                // The trunk is wider than the root, and what grows in it larger.
                float grown = (float) Math.sqrt(hr / INNER);
                double angle = 0;
                float best = -1f;
                for (int k = 0; k < 5; k++) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    float d = WallFungus.dense(colony, (float) Math.cos(a) * hr, y, (float) Math.sin(a) * hr);
                    if (d > best) {
                        best = d;
                        angle = a;
                    }
                }
                int n = 5 + rnd.nextInt(8);
                float spread = 16f + 34f * (float) rnd.nextDouble();
                for (int i = 0; i < n; i++) {
                    boolean big = i == 0;
                    double a = big ? angle : angle + spread * (rnd.nextDouble() * 2 - 1) / hr;
                    float by = big ? y : y + 10f - 36f * (float) rnd.nextDouble();
                    // Of all sizes down to the largest of the small ones; now and then one reaches far out.
                    float reach = grown * (big ? 22f + 20f * (float) rnd.nextDouble() + (rnd.nextDouble() < 0.12 ? 20f : 0f)
                            : 3.5f + 26f * (float) Math.pow(rnd.nextDouble(), 1.6));
                    float half = reach * (0.75f + 0.55f * (float) rnd.nextDouble());
                    float thick = Math.max(1f, reach * (0.06f + 0.04f * (float) rnd.nextDouble()));
                    // Some on every one of them, down to the smallest: a shelf with nothing on it isn't one (mob/FalseShelf).
                    int clump = reach > 11f && rnd.nextDouble() < 0.7 ? 2 + rnd.nextInt(9) : 1 + (int) (reach / 9f);
                    float dx = (float) Math.cos(a);
                    float dz = (float) Math.sin(a);
                    float foot = inner(rough, Math.round(by), dx, dz);
                    out.add(new Bracket(dx * foot + Math.round(wanderX(by)), by, dz * foot + Math.round(wanderZ(by)), dx, dz,
                            reach, half, thick, clump, rnd.nextInt()));
                }
            }
            // Tiers bunch up: often close in height, now and then a long bare stretch.
            double gap = rnd.nextDouble();
            y -= gap < 0.65 ? 5f + 17f * (float) rnd.nextDouble()
                    : gap < 0.93 ? 22f + 28f * (float) rnd.nextDouble() : 50f + 45f * (float) rnd.nextDouble();
        }
        out.sort((p, q) -> Float.compare(q.y(), p.y()));
        return out.toArray(new Bracket[0]);
    }

    /**
     * A shelf of fungus in the hollow, as somebody standing on it sees it: where on the wall it grows from (x, z) at which height, which way out into the
     * hollow (radians), how far it reaches there, half its width along the wall and how thick it is at the wall.
     */
    public record Shelf(float x, float y, float z, float out, float reach, float half, float thick) {

        /** The height of its top some way out from the wall and along it, or NaN past its lip. */
        public float top(float far, float along) {
            float o = Math.max(0f, far) / reach;
            float w = along / half;
            float t = (float) Math.sqrt(o * o + w * w);
            return t >= 0.94f ? Float.NaN : y + thick * (0.75f * (1f - t * t) - 0.35f * t);
        }
    }

    /** All shelves of fungus, from the top down; those of a cluster follow each other, the biggest first or near it. */
    public List<Shelf> shelves() {
        List<Shelf> out = new ArrayList<>();
        for (Bracket b : s.brackets) {
            out.add(new Shelf(b.x(), b.y(), b.z(), (float) Math.atan2(-b.dz(), -b.dx()), b.reach(), b.half(), b.thick()));
        }
        return out;
    }

    /** Radius of the hollow at height y in direction (dx, dz): fluted where its strands fused, ragged where it rotted. */
    public float inner(int y, float dx, float dz) {
        return inner(inner, y, dx, dz);
    }

    private static FastNoiseLite roughness(long seed) {
        return GridGenerator.noise(seed ^ 0x4011L, 1f / 40f, 2);
    }

    private static float inner(FastNoiseLite inner, int y, float dx, float dz) {
        float a = (float) Math.atan2(dz, dx);
        float flute = (float) Math.abs(Math.sin(a * STRANDS * 0.5f + 0.002f * y));
        return hollowRadius(y) + 12f * inner.GetNoise(dx * 50f, y, dz * 50f) + 7f * flute;
    }

    /**
     * The block at (x, y, z), r from the axis in direction (dx, dz): the dead wood, the hollow
     * inside it (air, or fungus), the crevasse round it in the stone, or null outside the tree.
     */
    public VoxelType block(int x, int y, int z, float r, float dx, float dz, int stride) {
        if (r > reach() || y < Y_MIN || y > Y_MAX) {
            return null;
        }
        if (y > SUMMIT) {
            return stump(x, y, z, r, dx, dz, stride);
        }
        boolean stone = y < SUMMIT && y > CEILING;
        int wx = x;
        int wz = z;
        if (stone) {
            // The taproot wanders as it climbs, centred again where it meets the trunk and the stump.
            x -= Math.round(wanderX(y));
            z -= Math.round(wanderZ(y));
            r = (float) Math.sqrt((float) x * x + (float) z * z);
            dx = x / Math.max(r, 1f);
            dz = z / Math.max(r, 1f);
        }
        int row = y - Y_MIN;
        float wall = wallRadius(y);
        float hollow = hollowRadius(y);
        // The hollow's edge is only worth working out near it: not well inside, nor outside the wall, where nothing asks for it.
        boolean inside = r < hollow - INNER_ROUGH;
        boolean outside = r >= wall && y >= BREAK_TOP + 60;
        float in = inside || outside ? hollow : inner(y, dx, dz);
        if (inside || !outside && r < in) {
            if (y < BOTTOM - 60 || y >= SUMMIT + 40) {
                return null;
            }
            VoxelType shelf = shelf(wx, y, wz, stride);
            if (shelf != null) {
                return shelf;
            }
            // The small brackets are smaller than a block: drawn in its cubes, and in the quarters of distant voxels.
            if (inside || stride > 8 || r < in - WallFungus.REACH - 1.5f * stride - 2f) {
                return VoxelType.AIR;
            }
            float mid = stride == 1 ? 0.5f : 0f;
            return fungus.near(wx + mid, y + mid, wz + mid, stride) ? VoxelType.FINE : VoxelType.AIR;
        }
        if (y < BREAK_TOP + 60) {
            VoxelType e = brokenEnd(x, y, z, r, in, dx, dz, stride);
            if (e != null) {
                return e;
            }
        } else if (r < wall) {
            return wallBlock(x, y, z, r - in, stone, stride);
        }
        if (r >= s.ringIn[row] && r <= s.ringOut[row]) {
            VoxelType w = strand(x, y, z, row, stone, stride);
            if (w != null) {
                return w;
            }
        }
        if (stone && r >= wall && y < SUMMIT - 30 && y > CEILING + 30) {
            // Where the stone split away from the root: a crevasse round it, in places.
            float open = 34f * gap.GetNoise(dx * 300f, y * 0.7f, dz * 300f) - 6f;
            if (open > 0f && r < Math.max(wall, s.ringOut[row]) + open) {
                return VoxelType.AIR;
            }
        }
        return null;
    }

    /** What fills the cube centred at (x, y, z), a quarter as wide as a voxel of {@code stride}, that {@link #block} made {@code FINE}. */
    public VoxelType cube(float x, float y, float z, int stride) {
        for (int i = firstShelf(y); i < s.brackets.length && s.brackets[i].y() > y - 7f; i++) {
            VoxelType t = shelfCube(s.brackets[i], x, y, z, 0.25f * stride);
            if (t != null) {
                return t;
            }
        }
        VoxelType t = fungus.at(x, y, z, 0.25f * stride);
        return t == null ? VoxelType.AIR : t;
    }

    /** The first of the shelves, from the top down, that may reach down to height y. */
    private int firstShelf(float y) {
        return s.firstShelf[Math.clamp((int) Math.floor(y) - Y_MIN, 0, s.firstShelf.length - 1)];
    }

    private static int[] firstShelves(Bracket[] shelves) {
        int[] out = new int[Y_MAX - Y_MIN + 1];
        int first = 0;
        for (int row = out.length - 1; row >= 0; row--) {
            while (first < shelves.length && shelves[first].y() > row + Y_MIN + 15f) {
                first++;
            }
            out[row] = first;
        }
        return out;
    }

    /** The larger brackets in block or voxel (x, y, z): {@code FINE} where the surface of one may pass through it, what it is made of well inside, else null. */
    private VoxelType shelf(int x, int y, int z, int stride) {
        float mid = stride == 1 ? 0.5f : 0f;
        float cy = y + mid;
        float half = 0.5f * stride;
        for (int i = firstShelf(cy - half); i < s.brackets.length && s.brackets[i].y() > cy - half - 7f; i++) {
            Bracket k = s.brackets[i];
            float px = x + mid - k.x();
            float pz = z + mid - k.z();
            float out = -(px * k.dx() + pz * k.dz());
            float along = pz * k.dx() - px * k.dz();
            float pad = 0.71f * stride;
            if (out < -BACK - pad || out > k.reach() * RIM + pad || Math.abs(along) > k.half() * RIM + pad) {
                continue;
            }
            float o = Math.max(0f, out) / k.reach();
            float w = along / k.half();
            float t = (float) Math.sqrt(o * o + w * w);
            float edge = pad / Math.min(k.reach(), k.half());
            if (t > RIM + edge) {
                continue;
            }
            float slope = 0.4f + 0.12f * stride;
            float top = k.top(Math.min(t, 1f));
            float under = Math.min(under(k, Math.min(t, 1f)), top - Math.max(0.6f, 0.5f * stride));
            if (cy - half > top + slope || cy + half < under - slope) {
                continue;
            }
            if (stride > 8) {
                return VoxelType.STEM;
            }
            if (t + edge < 0.85f && cy + half < top - slope && cy - half > under + slope) {
                return VoxelType.STEM;
            }
            return VoxelType.FINE;
        }
        return null;
    }

    private static float under(Bracket k, float t) {
        return k.y() + 0.4f - k.thick() * 0.35f * (1f - t);
    }

    /**
     * What of shelf {@code k} is in a cube at (x, y, z), or null: half an ellipse seen from above with a wavy rim, its top drooping from the wall to a
     * thin lip, in rings as the small ones have them, a little raised; pale flesh underneath.
     */
    private VoxelType shelfCube(Bracket k, float x, float y, float z, float cube) {
        if (y > k.y() + k.thick() + 2f || y < k.y() - k.thick() - 1f - cube) {
            return null;
        }
        float px = x - k.x();
        float pz = z - k.z();
        float out = -(px * k.dx() + pz * k.dz());
        float along = pz * k.dx() - px * k.dz();
        if (out < -BACK || out > k.reach() * RIM || Math.abs(along) > k.half() * RIM) {
            return null;
        }
        float o = Math.max(0f, out) / k.reach();
        float w = along / k.half();
        float t = (float) Math.sqrt(o * o + w * w);
        if (t > RIM) {
            return null;
        }
        // Lobes round the rim, each shelf its own; the rings follow them.
        float turn = (float) Math.atan2(o, w);
        float phase = 6.28f * GridGenerator.unit(k.hash(), 0);
        float wave = 0.035f * (float) Math.sin(5f * turn + phase) + 0.02f * (float) Math.sin(13f * turn + 2f * phase)
                + 0.05f * zone.GetNoise(x, k.y() * 3f, z);
        float q = t - wave * Math.min(1f, 2f * t);
        if (q >= 1f) {
            return null;
        }
        float size = Math.min(k.reach(), k.half());
        float ring = q * (3f + 0.16f * size) + 0.25f * zone.GetNoise(x * 0.4f, k.y(), z * 0.4f) + GridGenerator.unit(k.hash(), 10);
        ring -= (float) Math.floor(ring);
        float at = Math.clamp(q, 0f, 1f);
        float top = k.top(at) + 0.22f * (float) Math.sin(6.28f * ring);
        // From afar two cubes thick, or the top's colours would show from below.
        float under = Math.min(under(k, at), top - (cube > 0.7f ? 1.5f * cube : 0.6f));
        if (y >= top || y < under) {
            return null;
        }
        if (y < top - Math.max(0.5f, cube) || q > 0.95f) {
            return VoxelType.STEM;
        }
        float old = q + 0.18f * zone.GetNoise(x * 0.7f, z * 0.7f);
        if (old < 0.3f) {
            // The oldest of it, by the wall: gone dark, green with algae in places.
            return ring < 0.4f ? VoxelType.DEADWOOD : zone.GetNoise(x * 0.5f + 40f, z * 0.5f) > 0.45f ? VoxelType.MOSS : VoxelType.ROTWOOD;
        }
        return ring < 0.42f ? VoxelType.STEM : ring < 0.86f ? VoxelType.FUNGUS : VoxelType.ROTWOOD;
    }

    /** The small stalked mushrooms in clumps on the shelves' tops. Stride 1 and 2 only. */
    public void stamp(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        if (stride > 2) {
            return;
        }
        int last = (n - 1) * stride;
        float y0 = oy + fromRow * stride - 8f;
        float y1 = oy + (toRow - 1) * stride + 8f;
        for (int i = firstShelf(y1); i < s.brackets.length; i++) {
            Bracket k = s.brackets[i];
            if (k.y() < y0) {
                break;
            }
            if (k.clump() == 0 || k.y() > y1) {
                continue;
            }
            float cOut = k.reach() * (0.3f + 0.3f * GridGenerator.unit(k.hash(), 0));
            float cAlong = k.half() * 0.7f * (GridGenerator.unit(k.hash(), 8) - 0.5f);
            for (int m = 0; m < k.clump(); m++) {
                int h = GridGenerator.mix(k.hash(), m);
                // Bunched: most close to the middle, a few straggling out.
                float spread = m == 0 ? 0f : (1f + 0.12f * k.reach()) * (float) Math.pow(GridGenerator.unit(h, 0), 1.4);
                float turn = GridGenerator.unit(h, 8) * 6.283f;
                float mo = cOut + (float) Math.cos(turn) * spread;
                float ma = cAlong + (float) Math.sin(turn) * spread;
                float t = (float) Math.hypot(mo / k.reach(), ma / k.half());
                float x = k.x() - k.dx() * mo - k.dz() * ma;
                float z = k.z() - k.dz() * mo + k.dx() * ma;
                if (mo < Math.min(2f, 0.28f * k.reach()) || t > 0.8f || x < ox - 3 || x > ox + last + 3 || z < oz - 3 || z > oz + last + 3) {
                    continue;
                }
                float u = GridGenerator.unit(h, 16);
                float cap = 0.3f + 0.65f * u * u;
                FineShapes.mushroom(out, ox, oy, oz, stride, n, fromRow, toRow, x, k.top(t) - 0.3f, z,
                        cap * (1.7f + 1.2f * GridGenerator.unit(h, 22)), cap, VoxelType.CAP);
            }
        }
    }

    /**
     * How far from the hollow's middle its wood begins in row y in direction (dx, dz), as the blocks have it; NaN where it is rotted through.
     */
    float face(int y, float dx, float dz) {
        float in = inner(y, dx, dz);
        int lastX = Integer.MIN_VALUE;
        int lastZ = 0;
        for (float r = in - 2.5f; r < in + 4f; r += 0.25f) {
            int x = (int) Math.floor(dx * r);
            int z = (int) Math.floor(dz * r);
            if (x == lastX && z == lastZ) {
                continue;
            }
            lastX = x;
            lastZ = z;
            float br = (float) Math.sqrt((float) x * x + (float) z * z);
            if (br >= inner(y, x / br, z / br)) {
                return rot.GetNoise(x, y * 0.6f, z) > 0.52f ? Float.NaN : r;
            }
        }
        return Float.NaN;
    }

    /**
     * The stump above the summit, at (x, y, z), r from the axis in direction (dx, dz): its shell,
     * the ribs on it, the cleft, rotten wood heaped round its foot; or null (open land) / air (the
     * hollow).
     */
    private VoxelType stump(int x, int y, int z, float r, float dx, float dz, int stride) {
        float a = (float) Math.atan2(dz, dx);
        float in = inner(y, dx, dz);
        float h = y - SUMMIT;
        float top = topAt(s.stumpTop, a);
        float f = GridGenerator.clamp01(h / top);
        float out = shell(in, f) + 26f * (1f - GridGenerator.smoothstep(0f, 40f, h));
        float heap = 0.5f + 0.5f * rim.GetNoise(x * 4f, z * 4f);
        if (r < in) {
            // Rotten wood fallen in, heaped against the inside of the wall.
            float d = (in - r) / 30f;
            return d < 1f && h < 16f * (1f - d) * (0.3f + heap) ? VoxelType.ROTWOOD : VoxelType.AIR;
        }
        float ca = angle(a, s.cleft);
        float cleftH = 95f;
        if (h < cleftH && ca < 0.16f * (float) Math.sqrt(1f - h / cleftH)) {
            // The cleft: a dark split into the hollow, pointed at the top.
            return r < out + 40f ? VoxelType.AIR : null;
        }
        // The broken edge: splinters standing at their own heights, the wood's grain running up.
        int arc = (int) Math.floor(a * in / 2.5f);
        int band = (int) Math.floor((r - in) / 3f);
        float u = GridGenerator.unit(GridGenerator.mix(arc * 31 + 7, band), 0);
        float edge = SUMMIT + top - 48f * u * u * u - 10f * u;
        boolean wall = r < out && y <= edge;
        if (!wall) {
            int row = y - Y_MIN;
            if (r >= s.ringIn[row] && r <= s.ringOut[row]) {
                VoxelType w = strand(x, y, z, row, false, stride);
                if (w != null) {
                    return w;
                }
            }
            // Rotten wood fallen off, heaped round the foot.
            float d = (r - out) / 45f;
            if (d >= 0f && d < 1f && h < 22f * (1f - d) * (1f - d) * (0.2f + heap)) {
                return h > 22f * (1f - d) * (1f - d) * (0.2f + heap) - 2f && heap > 0.45f ? VoxelType.MOSS : VoxelType.ROTWOOD;
            }
            return r < out + 2f && y < SUMMIT + top + 2f ? VoxelType.AIR : null;
        }
        // Cracks running up the wall, where the wood split along its grain.
        float depth = out - r;
        int crack = (int) Math.floor(a * out / 2f);
        float cu = GridGenerator.unit(GridGenerator.mix(crack * 17 + 3, (int) Math.floor(y / 40f)), 8);
        if (stride == 1 && cu < 0.07f && depth < 9f) {
            return VoxelType.AIR;
        }
        if (rot.GetNoise(x, y * 0.6f, z) > 0.64f) {
            return VoxelType.AIR;
        }
        if (r - in < Math.max(3f, stride) && depth > stride) {
            // Inside: soft dark rot.
            return VoxelType.ROTWOOD;
        }
        if (depth < Math.max(2.5f, stride)) {
            // The outside: moss up from the foot, scraps of bark low down, the rest weathered bare.
            float mossLine = 18f + 30f * heap + 10f * holes.GetNoise(x * 0.5f, z * 0.5f);
            if (h < mossLine && holes.GetNoise(x * 0.7f, y * 0.4f, z * 0.7f) > -0.3f) {
                return VoxelType.MOSS;
            }
            if (h < 70f && holes.GetNoise(x * 0.4f + 90f, y * 0.15f, z * 0.4f) > 0.35f) {
                return VoxelType.BARK;
            }
            return VoxelType.DEADWOOD;
        }
        return u > 0.5f ? VoxelType.DEADWOOD : VoxelType.ROTWOOD;
    }

    /**
     * The trunk's broken lower end, at (x, y, z) outside the hollow: the wall thinning to a
     * splintered edge that hangs lower on one side, cracked along the grain. Returns the wall's
     * block, or null off it (the strands are asked next).
     */
    private VoxelType brokenEnd(int x, int y, int z, float r, float in, float dx, float dz, int stride) {
        float a = (float) Math.atan2(dz, dx);
        float f = endThin(s.endSeed, a, y);
        float wall = endWall(f);
        float edge = endAt(s.endSeed, a) + BrokenEnd.splinter(s.endSeed, a, in, r - in, 70f);
        if (r < wall && y >= edge) {
            float depth = wall - r;
            if (stride == 1 && depth < 0.3f * (wall - in) && BrokenEnd.crack(s.endSeed, a * wall, y, 0.07f)) {
                return VoxelType.AIR;
            }
            return wallBlock(x, y, z, r - in, false, stride);
        }
        return null;
    }

    /** The solid wall, {@code depth} into it from the hollow. */
    private VoxelType wallBlock(int x, int y, int z, float depth, boolean stone, int stride) {
        if (rot.GetNoise(x, y * 0.6f, z) > 0.52f) {
            // Rotted through: a window into the crevasse, or a cave in the wood.
            return VoxelType.AIR;
        }
        if (depth < Math.max(2.5f, stride)) {
            // The inside face: soft rot, the steam's minerals streaking it in the stone.
            // None where the fungus stands thick: it grows on the wood.
            float streak = stone ? streaks.GetNoise(x, y * 0.15f, z) : 0f;
            if (streak > 0.2f && streak > 0.2f + 1.2f * fungus.dense(x, y, z)) {
                // In bands two blocks high; larger voxels can't show those, and take either as often as the bands do.
                int band = stride < 4 ? Math.floorMod(Math.floorDiv(y, stride), 7) : Math.floorMod(GridGenerator.mix(x, y, z), 7);
                return band < 2 ? VoxelType.OCHRE : VoxelType.SALT;
            }
            return holes.GetNoise(x * 0.5f, y * 0.12f, z * 0.5f) > 0.1f ? VoxelType.DEADWOOD : VoxelType.ROTWOOD;
        }
        return VoxelType.ROTWOOD;
    }

    /** The wood of whichever strand is at (x, y, z), or null between them. */
    private VoxelType strand(int x, int y, int z, int row, boolean stone, int stride) {
        int base = row * STRANDS;
        for (int i = 0; i < STRANDS; i++) {
            float sr = s.r[base + i];
            if (sr <= 0f) {
                continue;
            }
            float ex = x - s.x[base + i];
            float ez = z - s.z[base + i];
            float d2 = ex * ex + ez * ez;
            float reach = sr + 1.5f;
            if (d2 >= reach * reach) {
                continue;
            }
            float a = (float) Math.atan2(ez, ex);
            float arc = (a + 3.1416f) * sr;
            if (sr > 8f) {
                // The weathered wood stands in ridges along the grain, each its own height.
                int ridge = (int) Math.floor(arc / 3f);
                sr += 3f * (GridGenerator.unit(GridGenerator.mix(i * 7919, ridge, (int) Math.floor(y / 9f)), 0) - 0.5f);
            }
            if (d2 >= sr * sr) {
                continue;
            }
            float skin = sr - (float) Math.sqrt(d2);
            if (stride == 1 && sr > 8f && skin < 0.4f * sr && BrokenEnd.crack(i * 7919 + 13, arc, y, 0.05f)) {
                // Split along the grain.
                return VoxelType.AIR;
            }
            if (skin < 5f && holes.GetNoise(x, y * 0.5f, z) > 0.55f || rot.GetNoise(x, y * 0.6f, z) > 0.66f) {
                // Rotted through.
                return VoxelType.AIR;
            }
            if (skin < Math.max(2.2f, stride)) {
                // Weathered bare, bark left in scraps, moss in patches where it stays wet.
                int patch = GridGenerator.mix(i * 31 + 5, Math.round(arc / 9f), Math.round(y / 12f));
                if (!stone && (patch & 3) == 0 && holes.GetNoise(x * 0.4f + 90f, y * 0.2f, z * 0.4f) > 0f) {
                    return VoxelType.MOSS;
                }
                if ((patch & 7) < 2) {
                    return VoxelType.BARK;
                }
                return VoxelType.DEADWOOD;
            }
            return VoxelType.ROTWOOD;
        }
        return null;
    }
}
