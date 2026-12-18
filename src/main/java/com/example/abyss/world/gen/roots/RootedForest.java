package com.example.abyss.world.gen.roots;

import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Upside-Down Forest's trees, whole: trunks, limbs and crowns hanging in the chamber, and
 * the roots that grew up from them through the kilometre of stone above (the Splinters) to the
 * rain on top of it. Three generators draw from this one model, each only its own rows: the
 * forest ({@link DomeGenerator}), the stone ({@code SplintersGenerator}) and the land on top
 * ({@code CloudFloorGenerator}), so every root continues exactly where the next layer takes it up.
 * <p>
 * Why it looks like this. The core laid down the stone first; then, resting below it, it grew
 * the forest, which took the core for its sun: the trees grew down towards its light, leaning in
 * towards the axis where it still glows. Their water is the rain that falls on the stone's top
 * (the Cloud Floor), so their roots went the other way, up: spreading along the ceiling
 * first, as roots spread through topsoil, then sending sinker roots straight up through the
 * stone, and spreading out over the wet top, as roots spread over rock. Over ages the roots
 * thickened, split the stone and pushed it up: along every root the stone is heaved into broken
 * slabs, and over every great tree it rose into a hill of root and rock.
 * <ul>
 *   <li><b>Giants</b>: about ten trees with trunks 84–150 thick hanging 500–630 blocks, crowns
 *       some 500 across. Each has 7–9 lateral roots running along the ceiling, half sunk in it,
 *       up to ~800 out; two or three sinkers rising from each, and three taproots from the trunk,
 *       all through the stone to its top, where each runs out over it; and great roots pouring
 *       from the summit over the trunk. Over each giant the stone rises in a hill
 *       ({@link #surfaceBase}).</li>
 *   <li><b>The forest</b> between them, about half of whose trees have roots reaching the top.</li>
 *   <li><b>Roots on the top</b> ({@link #sprawl}): braided, branching, crossing, over boulders;
 *       dead ones rotted into tubes; the stone heaved into slabs along them ({@link #heave}).</li>
 * </ul>
 * Built once per seed and shared read-only between threads ({@link #forSeed}); stamping goes
 * through a {@link Stamper}, one per generator.
 */
public final class RootedForest {

    /** The forest's ceiling: the underside of the stone. */
    public static final int CEILING = Layer.UPSIDE_DOWN_FOREST.getYStart();
    /** Where the top of the stone was before the roots heaved it. */
    public static final int GROUND = -4790;
    /** The hollow tree on the axis, round which the geyser's steam keeps other roots away. */
    public static final float VENT_RADIUS = 110f;
    /** The lowest leaves stay this far above the sea. */
    static final float SEA_CLEARANCE = 100f;

    private static final int CELL = 64;
    private static final int SPAN = 2176;
    private static final int GRID = 2 * SPAN / CELL;

    static final byte BARK = 0;
    static final byte ROOT = 1;
    static final byte LEAF = 2;
    /** A dead root rotted hollow: a tube of wood, open inside. */
    static final byte TUBE = 3;
    /** A boulder (centre a, radius ra, squash rb). */
    static final byte ROCK = 4;
    /** Not drawn: the centre line of a root bundle on the surface, which heaves the stone. */
    static final byte GHOST = 5;
    /** Not drawn: the centre line of a root bundle on the forest's ceiling, which heaves it down. */
    static final byte CGHOST = 6;

    static final int GIANT = 0;
    static final int COLUMN = 1;
    static final int SPREADER = 2;
    static final int STRANGLER = 3;
    static final int SNAG = 4;
    static final int YOUNG = 5;

    /** A tree's trunk at the ceiling, and the hill its roots raised (giants only). */
    public record Tree(float x, float z, float trunkRadius, float length, boolean giant,
                       float domeRadius, float domeHeight) {
    }

    private static final Map<Long, RootedForest> BY_SEED = new ConcurrentHashMap<>();

    public static RootedForest forSeed(long seed) {
        return BY_SEED.computeIfAbsent(seed, RootedForest::new);
    }

    // ------------------------------------------------------------------ primitives

    /** Tapered rods (bark and roots) a → b with radii ra → rb, and leaf ellipsoids (centre a, radius ra, squash rb). */
    int count;
    float[] ax = new float[1024];
    float[] ay = new float[1024];
    float[] az = new float[1024];
    float[] bx = new float[1024];
    float[] by = new float[1024];
    float[] bz = new float[1024];
    float[] ra = new float[1024];
    float[] rb = new float[1024];
    byte[] kind = new byte[1024];
    byte[] mats = new byte[1024];
    /** Material of the wood being added now. */
    private byte mat = VoxelType.BARK.id();
    /** Whether the tree whose roots are being added now is dead. */
    private boolean deadRoots;
    int[] hash = new int[1024];
    boolean[] ridge = new boolean[1024];
    float[] minY = new float[1024];
    float[] maxY = new float[1024];

    final int[][] cells = new int[GRID * GRID][];
    private final int[][] ridgeCells = new int[GRID * GRID][];
    private final int[][] ceilCells = new int[GRID * GRID][];
    /** Whether the roots being added now hang from the forest's ceiling rather than lie on the top. */
    private boolean underside;

    private final List<Tree> trees = new ArrayList<>();
    private final List<Tree> giants = new ArrayList<>();
    private final float[] domeX;
    private final float[] domeZ;
    private final float[] domeR;
    private final float[] domeH;

    private RootedForest(long seed) {
        SplittableRandom rnd = new SplittableRandom(seed ^ 0x700757L);
        // Giants, spaced out in a ring round the clearing.
        List<float[]> spots = new ArrayList<>();
        for (int a = 0; a < 800 && spots.size() < 12; a++) {
            double angle = rnd.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(600.0 * 600.0 + rnd.nextDouble() * (1450.0 * 1450.0 - 600.0 * 600.0));
            float x = (float) (r * Math.cos(angle));
            float z = (float) (r * Math.sin(angle));
            boolean ok = true;
            for (float[] s : spots) {
                if (Math.hypot(s[0] - x, s[1] - z) < 640) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                spots.add(new float[]{x, z, (float) r});
            }
        }
        // The oldest giant is the one nearest the axis: its hill is the highest.
        int elder = 0;
        for (int i = 1; i < spots.size(); i++) {
            if (spots.get(i)[2] < spots.get(elder)[2]) {
                elder = i;
            }
        }
        domeX = new float[spots.size()];
        domeZ = new float[spots.size()];
        domeR = new float[spots.size()];
        domeH = new float[spots.size()];
        float[] trunkR = new float[spots.size()];
        float[] reach = new float[spots.size()];
        for (int i = 0; i < spots.size(); i++) {
            float rt = i == elder ? 75f : 42f + 24f * (float) rnd.nextDouble();
            trunkR[i] = rt;
            reach[i] = 9f * rt + 150f;
            domeX[i] = spots.get(i)[0];
            domeZ[i] = spots.get(i)[1];
            domeR[i] = 1.12f * reach[i];
            domeH[i] = 2.6f * rt * (i == elder ? 1.6f : 1f);
        }
        for (int i = 0; i < spots.size(); i++) {
            float[] s = spots.get(i);
            float rt = trunkR[i];
            float ceil = ceilingAt(s[0], s[1]);
            float length = Math.min(500f + 130f * (float) rnd.nextDouble() + (i == elder ? 40f : 0f),
                    ceil - (DomeGenerator.SEA + SEA_CLEARANCE + 60f));
            Tree t = new Tree(s[0], s[1], rt, length, true, domeR[i], domeH[i]);
            giants.add(t);
            trees.add(t);
            tree(rnd, t, reach[i], GIANT);
        }
        // The forest: canopy trees in groves of their own density, spaced by Poisson darts.
        Canopy canopy = new Canopy(seed);
        com.example.abyss.lib.FastNoiseLite grove = GridGenerator.noise(seed ^ 0x6F01L, 1f / 520f, 2);
        List<float[]> placed = new ArrayList<>();
        for (Tree g : giants) {
            placed.add(new float[]{g.x(), g.z(), g.trunkRadius(), 0f});
        }
        for (int a = 0; a < 9000; a++) {
            double angle = rnd.nextDouble() * Math.PI * 2;
            double rr = Math.sqrt(330.0 * 330.0 + rnd.nextDouble() * (1900.0 * 1900.0 - 330.0 * 330.0));
            float x = (float) (rr * Math.cos(angle));
            float z = (float) (rr * Math.sin(angle));
            float g = 0.5f + 0.5f * grove.GetNoise(x, z);
            float spacing = 100f + 160f * (1f - g);
            float rt = 13f + 17f * (float) rnd.nextDouble();
            double kind = rnd.nextDouble();
            double extra = rnd.nextDouble();
            if (!clear(placed, x, z, rt, spacing)) {
                continue;
            }
            float ceil = ceilingAt(x, z);
            float length = ceil - canopy.mid(x, z) + (float) (extra * 75.0 - 60.0);
            if (length < 70f) {
                continue;
            }
            int species = kind < 0.10 ? SNAG : kind < 0.10 + 0.22 * g ? STRANGLER : kind < 0.62 ? SPREADER : COLUMN;
            placed.add(new float[]{x, z, rt, spacing});
            Tree t = new Tree(x, z, rt, length, false, 0f, 0f);
            trees.add(t);
            tree(rnd, t, 6f * rt + 70f, species);
        }
        // Young trees in the gaps.
        for (int a = 0; a < 4000; a++) {
            double angle = rnd.nextDouble() * Math.PI * 2;
            double rr = Math.sqrt(330.0 * 330.0 + rnd.nextDouble() * (1900.0 * 1900.0 - 330.0 * 330.0));
            float x = (float) (rr * Math.cos(angle));
            float z = (float) (rr * Math.sin(angle));
            float rt = 4f + 4.5f * (float) rnd.nextDouble();
            double lu = rnd.nextDouble();
            if (!clear(placed, x, z, rt, 45f)) {
                continue;
            }
            float ceil = ceilingAt(x, z);
            float length = Math.min(60f + 190f * (float) lu, ceil - canopy.mid(x, z) - 40f);
            if (length < 40f) {
                continue;
            }
            placed.add(new float[]{x, z, rt, 45f});
            Tree t = new Tree(x, z, rt, length, false, 0f, 0f);
            trees.add(t);
            tree(rnd, t, 5f * rt + 40f, YOUNG);
        }
        // Trees that fell: gravity still pulls down, so they lie on top of the canopy.
        for (int k = 0; k < 45; k++) {
            double angle = rnd.nextDouble() * Math.PI * 2;
            double rr = 420.0 + rnd.nextDouble() * 1350.0;
            float x = (float) (rr * Math.cos(angle));
            float z = (float) (rr * Math.sin(angle));
            float a = (float) (rnd.nextDouble() * Math.PI);
            float len = 60f + 150f * (float) rnd.nextDouble();
            float rad = 4f + 7f * (float) rnd.nextDouble();
            float ex = (float) Math.cos(a) * len * 0.5f;
            float ez = (float) Math.sin(a) * len * 0.5f;
            if (canopy.hole(x, z)) {
                continue;
            }
            float y0 = canopy.top(x - ex, z - ez, canopy.mid(x - ex, z - ez)) + 0.3f * rad;
            float y1 = canopy.top(x + ex, z + ez, canopy.mid(x + ex, z + ez)) + 0.3f * rad;
            mat = VoxelType.DEADWOOD.id();
            seg(x - ex, y0, z - ez, rad, x + ex, y1, z + ez, rad * 0.7f, BARK, false, rnd.nextInt());
            for (int b = 0; b < 2; b++) {
                float f = 0.2f + 0.6f * (float) rnd.nextDouble();
                float bx0 = x - ex + 2f * ex * f;
                float bz0 = z - ez + 2f * ez * f;
                float by0 = y0 + (y1 - y0) * f;
                float ba = a + (rnd.nextBoolean() ? 1.2f : -1.2f);
                float bl = 3f * rad + 10f;
                seg(bx0, by0, bz0, rad * 0.4f, bx0 + (float) Math.cos(ba) * bl, by0 + 0.4f * bl, bz0 + (float) Math.sin(ba) * bl,
                        1f, BARK, false, rnd.nextInt());
            }
        }
        mat = VoxelType.BARK.id();
        hollowRoots(rnd);
        index();
    }

    /** The trees, giants first. */
    public List<Tree> trees() {
        return Collections.unmodifiableList(trees);
    }

    public List<Tree> giants() {
        return Collections.unmodifiableList(giants);
    }

    // ------------------------------------------------------------------ the heaved surface

    /**
     * Height of the stone's top at (x, z) as the giants' roots raised it, before it broke up: a
     * broad rise over each giant's root spread with a steep peak over its trunk. Flat near the
     * hollow tree, whose steam kept the roots away.
     */
    public float surfaceBase(float x, float z) {
        float sum = 0f;
        for (int i = 0; i < domeX.length; i++) {
            float dx = x - domeX[i];
            float dz = z - domeZ[i];
            float d2 = dx * dx + dz * dz;
            float rd = domeR[i];
            if (d2 >= rd * rd) {
                continue;
            }
            float q = d2 / (rd * rd);
            float broad = (1f - q) * (1f - q);
            float s = 1f - (float) Math.sqrt(q);
            float peak = s > 0.55f ? (float) Math.pow((s - 0.55f) / 0.45f, 1.5) : 0f;
            sum += domeH[i] * (0.6f * broad + 0.4f * peak);
        }
        return GROUND + crater(x, z) * sum;
    }

    /** 0 at the vent, rising to 1 a few hundred blocks out: how much the roots heaved here. */
    public static float crater(float x, float z) {
        float r = (float) Math.sqrt(x * x + z * z);
        return GridGenerator.smoothstep(VENT_RADIUS + 40f, VENT_RADIUS + 380f, r);
    }

    /**
     * How the roots on the surface left the stone at (x, z), given its height before they
     * heaved it ({@code base}): {@code out[0]} the height of the stone there above base,
     * {@code out[1]} the depth of a crack there (0 where there is none).
     * <p>
     * Along each root the stone is lifted into slabs that lean on it and slope away from it, as
     * paving does over a tree's roots: up to its middle and a third where it lies out of the
     * stone, a mound over it where it is under. The slabs are broken across every so often and
     * along their length, each piece leaning its own way, with cracks between them. Where roots
     * cross, the higher slab wins. Thread-safe.
     */
    public void heave(float x, float z, float base, float[] out) {
        heaveIn(ridgeCells, 1f, x, z, base, out);
    }

    /**
     * The same for the forest's ceiling, mirrored: {@code out[0]} how far below the ceiling's
     * height before ({@code base}) the stone now hangs at (x, z), pushed down into slabs along
     * the roots hanging from it; {@code out[1]} the depth of a crack up into it. Thread-safe.
     */
    public void ceilingHeave(float x, float z, float base, float[] out) {
        heaveIn(ceilCells, -1f, x, z, base, out);
    }

    private void heaveIn(int[][] index, float sgn, float x, float z, float base, float[] out) {
        out[0] = 0f;
        out[1] = 0f;
        int[] ids = index[cellOf(x, z)];
        if (ids == null) {
            return;
        }
        float best = 0f;
        float crack = 0f;
        for (int id : ids) {
            float dx = bx[id] - ax[id];
            float dz = bz[id] - az[id];
            float l2 = dx * dx + dz * dz;
            float t = l2 < 1e-3f ? 0f : GridGenerator.clamp01(((x - ax[id]) * dx + (z - az[id]) * dz) / l2);
            float px = ax[id] + dx * t - x;
            float pz = az[id] + dz * t - z;
            float r = ra[id] + (rb[id] - ra[id]) * t;
            float width = 3.2f * r + 10f;
            float d2 = px * px + pz * pz;
            if (d2 >= width * width) {
                continue;
            }
            float yc = ay[id] + (by[id] - ay[id]) * t;
            float edge = sgn * (yc - base) - (sgn < 0f ? 0.45f * r : 0f);
            float buried = sgn * (base - yc) - r;
            float mound = 0.8f * r * (1f - GridGenerator.smoothstep(0f, 3f * r, buried));
            float h0 = Math.min(Math.max(edge, mound), 1.6f * r);
            if (h0 <= 0f) {
                continue;
            }
            float d = (float) Math.sqrt(d2);
            float inner = 0.8f * r;
            float span = width - inner;
            int h = hash[id];
            float pieceLen = 1.3f * r + 14f;
            float pu = t * (float) Math.sqrt(l2) / pieceLen + GridGenerator.unit(h, 0);
            int iu = (int) Math.floor(pu);
            float fu = pu - iu;
            int side = dx * (z - az[id]) - dz * (x - ax[id]) > 0f ? 1 : 0;
            float ringEdge = inner + span * (0.4f + 0.2f * GridGenerator.unit(h, 8));
            int ring = d < ringEdge ? 0 : 1;
            int ph = GridGenerator.mix(h, iu, side * 2 + ring);
            float lin = d <= inner ? 1f : 1f - (d - inner) / span;
            float slope = 0.7f + 0.6f * GridGenerator.unit(ph, 0);
            float shove = (GridGenerator.unit(ph, 10) - 0.5f) * 0.35f * h0;
            float hh = h0 * Math.min(1f, lin * slope) + shove * lin;
            if (hh <= best) {
                continue;
            }
            best = hh;
            float cd = Math.min(Math.min(fu, 1f - fu) * pieceLen, Math.abs(d - ringEdge));
            float cw = 1.2f + 0.06f * r;
            crack = cd < cw ? (1f - cd / cw) * (0.8f * hh + 4f) : 0f;
        }
        out[0] = best;
        out[1] = crack;
    }

    private static float ceilingAt(float x, float z) {
        return DomeGenerator.ceiling((float) Math.sqrt(x * x + z * z));
    }

    // ------------------------------------------------------------------ building a tree

    /** Whether a trunk of radius rt at (x, z) keeps clear of every tree placed so far. */
    private static boolean clear(List<float[]> placed, float x, float z, float rt, float spacing) {
        for (float[] p : placed) {
            float d = (float) Math.hypot(p[0] - x, p[1] - z);
            float need = p[3] == 0f ? 3f * p[2] + 2f * rt + 70f : Math.max(0.5f * (spacing + p[3]), 2.2f * (rt + p[2]) + 15f);
            if (spacing < 50f || p[3] < 50f) {
                // Young trees only keep clear of trunks and crowns.
                need = p[3] == 0f ? 3f * p[2] + 2f * rt + 70f : 2f * (rt + p[2]) + 25f;
            }
            if (d < need) {
                return false;
            }
        }
        return true;
    }

    private void tree(SplittableRandom rnd, Tree t, float reach, int species) {
        boolean giant = species == GIANT;
        float rt = t.trunkRadius();
        float length = t.length();
        float x = t.x();
        float z = t.z();
        float ceil = ceilingAt(x, z);
        float r = (float) Math.hypot(x, z);
        mat = species == SNAG ? VoxelType.DEADWOOD.id() : VoxelType.BARK.id();
        // Leaning in towards the light on the axis, and bending its own way.
        float lean = giant ? 60f + 100f * (float) rnd.nextDouble() : (15f + 50f * (float) rnd.nextDouble()) * Math.min(1f, length / 300f);
        boolean straight = giant || species == COLUMN;
        float bend = (straight ? 0.04f : 0.09f) * length * (0.5f + (float) rnd.nextDouble());
        float ba = (float) (rnd.nextDouble() * Math.PI * 2);
        Trunk trunk = new Trunk(x, z, ceil, length, -x / r * lean, -z / r * lean, rt,
                (float) Math.cos(ba) * bend, (float) Math.sin(ba) * bend, 0.6f + 0.8f * (float) rnd.nextDouble(),
                (float) (rnd.nextDouble() * Math.PI * 2), straight ? 0.45f : 0.55f, (float) (rnd.nextDouble() * 6.3));
        float floor = DomeGenerator.SEA + SEA_CLEARANCE;
        float end = species == SNAG ? 0.4f + 0.4f * (float) rnd.nextDouble()
                : species == SPREADER ? 0.4f + 0.2f * (float) rnd.nextDouble() : 1f;

        // The trunk, from a flare at the ceiling.
        float prev = -0.35f * rt / length;
        for (float s : new float[]{0f, 0.035f, 0.07f, 0.12f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f, 1f}) {
            float e = Math.min(s, end);
            seg(trunk.x(prev), trunk.y(prev), trunk.z(prev), trunk.radius(prev),
                    trunk.x(e), trunk.y(e), trunk.z(e), trunk.radius(e), BARK, false, rnd.nextInt());
            prev = e;
            if (s >= end) {
                break;
            }
        }

        switch (species) {
            case SNAG -> snag(rnd, trunk, end);
            case SPREADER -> {
                // Forks into leaders, each a trunk of its own spreading out and down.
                int leaders = 2 + rnd.nextInt(2);
                float sx = trunk.x(end);
                float sy = trunk.y(end);
                float sz = trunk.z(end);
                float sr = trunk.radius(end) * 0.68f;
                for (int l = 0; l < leaders; l++) {
                    float az = ba + (float) (Math.PI * 2 * l / leaders + (rnd.nextDouble() - 0.5) * 0.8);
                    float elev = 1.0f + 0.25f * (float) rnd.nextDouble();
                    float len = (1f - end) * length * (0.85f + 0.3f * (float) rnd.nextDouble());
                    float[][] path = limbPath(rnd, sx, sy, sz, sr, Math.max(2f, 0.28f * rt), az, elev, -0.08f, len, 4, floor);
                    int limbs = 2 + rnd.nextInt(2);
                    for (int k = 0; k < limbs; k++) {
                        int p = 1 + rnd.nextInt(3);
                        limb(rnd, path[0][p], path[1][p], path[2][p], path[3][p] * 0.55f,
                                az + (rnd.nextBoolean() ? 1f : -1f) * (0.6f + 0.6f * (float) rnd.nextDouble()),
                                0.4f + 0.4f * (float) rnd.nextDouble(), 2.2f * rt + 25f, 22f + 14f * (float) rnd.nextDouble(), 2, floor, false);
                    }
                    leaves(rnd, path[0][4], path[1][4], path[2][4], 30f + 15f * (float) rnd.nextDouble(), floor);
                }
            }
            default -> {
                int limbs = switch (species) {
                    case GIANT -> 8 + rnd.nextInt(4);
                    case COLUMN -> 5 + rnd.nextInt(3);
                    case STRANGLER -> 6 + rnd.nextInt(3);
                    default -> 3 + rnd.nextInt(2);
                };
                float from = species == COLUMN ? 0.55f : 0.36f;
                for (int l = 0; l < limbs; l++) {
                    float s = from + (0.92f - from) * (l + 0.8f * (float) rnd.nextDouble()) / limbs;
                    float az = (float) (rnd.nextDouble() * Math.PI * 2);
                    float elev = 0.3f + 0.5f * (float) rnd.nextDouble() + 0.25f * s;
                    float base = switch (species) {
                        case GIANT -> 2.4f * rt + 70f;
                        case COLUMN -> 1.8f * rt + 25f;
                        case YOUNG -> 3.5f * rt + 15f;
                        default -> 2.8f * rt + 30f;
                    };
                    float len = base * (0.8f + 0.4f * (float) rnd.nextDouble()) * (1.25f - 0.45f * s);
                    float leafR = switch (species) {
                        case GIANT -> 48f + 26f * (float) rnd.nextDouble();
                        case COLUMN -> 18f + 10f * (float) rnd.nextDouble();
                        case YOUNG -> 8f + 5f * (float) rnd.nextDouble();
                        default -> 22f + 10f * (float) rnd.nextDouble();
                    };
                    int subs = giant ? 6 : species == YOUNG ? 1 : 3;
                    boolean props = species == STRANGLER || giant && rnd.nextDouble() < 0.35;
                    limb(rnd, trunk.x(s) + (float) Math.cos(az) * trunk.radius(s) * 0.5f, trunk.y(s),
                            trunk.z(s) + (float) Math.sin(az) * trunk.radius(s) * 0.5f, 0.32f * trunk.radius(s),
                            az, elev, len, leafR, subs, floor, props);
                }
                float cr = switch (species) {
                    case GIANT -> 60f + 20f * (float) rnd.nextDouble();
                    case COLUMN -> 30f + 15f * (float) rnd.nextDouble();
                    case YOUNG -> 10f + 6f * (float) rnd.nextDouble();
                    default -> 34f + 16f * (float) rnd.nextDouble();
                };
                leaves(rnd, trunk.x(1f), trunk.y(1f) - 0.2f * cr, trunk.z(1f), cr, floor);
            }
        }
        mat = VoxelType.BARK.id();
        deadRoots = species == SNAG;
        if (species != YOUNG) {
            roots(rnd, trunk, reach, giant);
            // Roots along the ceiling, out from the trunk's foot: the forest's ground is theirs.
            underside = true;
            int n = giant ? 8 + rnd.nextInt(4) : 4 + rnd.nextInt(3);
            for (int k = 0; k < n; k++) {
                float a = (float) (Math.PI * 2 * (k + 0.6 * rnd.nextDouble()) / n);
                float r0 = giant ? Math.min(26f, 0.4f * rt) : Math.max(5f, 0.55f * rt);
                float len = (giant ? reach : 8f * rt + 60f) * (0.7f + 0.6f * (float) rnd.nextDouble());
                float sx = x + (float) Math.cos(a) * 0.8f * rt;
                float sz = z + (float) Math.sin(a) * 0.8f * rt;
                sprawl(rnd, sx, sz, ceilingAt(sx, sz) - 0.3f * r0, a, len, r0, 0, deadRoots);
            }
            underside = false;
        } else {
            youngRoots(rnd, trunk);
        }
    }

    /**
     * A limb's path: from (x, y, z) out along az and down at elev (radians below level),
     * bending further down each piece. Returns x, y, z and radius of its pieces' ends.
     */
    private float[][] limbPath(SplittableRandom rnd, float x, float y, float z, float r0, float r1, float az,
                               float elev, float droop, float len, int pieces, float floor) {
        float[][] p = new float[4][pieces + 1];
        p[0][0] = x;
        p[1][0] = y;
        p[2][0] = z;
        p[3][0] = r0;
        float heading = az;
        for (int k = 1; k <= pieces; k++) {
            float e = elev + (k - 1) * droop;
            heading += (float) ((rnd.nextDouble() - 0.5) * 0.3);
            float step = len / pieces;
            p[0][k] = p[0][k - 1] + (float) (Math.cos(heading) * Math.cos(e)) * step;
            p[2][k] = p[2][k - 1] + (float) (Math.sin(heading) * Math.cos(e)) * step;
            p[1][k] = Math.max(floor + 20f, p[1][k - 1] - (float) Math.sin(e) * step);
            p[3][k] = r0 + (r1 - r0) * k / pieces;
            seg(p[0][k - 1], p[1][k - 1], p[2][k - 1], p[3][k - 1], p[0][k], p[1][k], p[2][k], p[3][k], BARK, false, rnd.nextInt());
        }
        return p;
    }

    /** A limb with smaller branches, each ending in leaves; a strangler's also sends props up to the ceiling. */
    private void limb(SplittableRandom rnd, float x, float y, float z, float r0, float az, float elev, float len,
                      float leafR, int subs, float floor, boolean props) {
        float[][] p = limbPath(rnd, x, y, z, r0, Math.max(1.2f, 0.2f * r0), az, elev, 0.22f, len, 3, floor);
        leaves(rnd, p[0][3], p[1][3], p[2][3], leafR, floor);
        for (int b = 0; b < subs; b++) {
            int k = rnd.nextInt(3);
            float f = 0.3f + 0.7f * (float) rnd.nextDouble();
            float sx = p[0][k] + (p[0][k + 1] - p[0][k]) * f;
            float sy = p[1][k] + (p[1][k + 1] - p[1][k]) * f;
            float sz = p[2][k] + (p[2][k + 1] - p[2][k]) * f;
            float sr = 0.5f * (p[3][k] + (p[3][k + 1] - p[3][k]) * f);
            float h = az + (rnd.nextBoolean() ? 1f : -1f) * (0.5f + 0.6f * (float) rnd.nextDouble());
            float bl = (0.35f + 0.2f * (float) rnd.nextDouble()) * len;
            float[][] q = limbPath(rnd, sx, sy, sz, Math.max(1f, sr), Math.max(0.8f, sr * 0.3f), h, elev + 0.35f, 0.2f, bl, 2, floor);
            leaves(rnd, q[0][2], q[1][2], q[2][2], leafR * 0.7f, floor);
        }
        if (props) {
            // Aerial roots: from the limb straight up to the ground (the ceiling), as a fig's
            // come down to the ground; they thicken into columns.
            int n = 1 + rnd.nextInt(3);
            for (int i = 0; i < n; i++) {
                int k = 1 + rnd.nextInt(3);
                float px = p[0][k];
                float py = p[1][k];
                float pz = p[2][k];
                float top = ceilingAt(px, pz) + 3f;
                if (top - py < 30f) {
                    continue;
                }
                float pr = Math.max(1.5f, Math.min(0.6f * p[3][k], 2f + 4f * (float) rnd.nextDouble()));
                float mx = px + (float) (rnd.nextDouble() - 0.5) * 16f;
                float mz = pz + (float) (rnd.nextDouble() - 0.5) * 16f;
                float my = (py + top) * 0.5f;
                seg(px, py, pz, pr, mx, my, mz, pr * 0.9f, BARK, false, rnd.nextInt());
                seg(mx, my, mz, pr * 0.9f, mx, top, mz, pr * 1.5f, BARK, false, rnd.nextInt());
            }
        }
    }

    /** A dead tree, broken off: splintered top, dead stubs, bracket fungus up its trunk. */
    private void snag(SplittableRandom rnd, Trunk trunk, float end) {
        float rt = trunk.rt;
        float ex = trunk.x(end);
        float ey = trunk.y(end);
        float ez = trunk.z(end);
        float er = trunk.radius(end);
        for (int k = 0; k < 4; k++) {
            float a = (float) (rnd.nextDouble() * Math.PI * 2);
            float d = er * 0.55f;
            float l = (0.6f + 1.4f * (float) rnd.nextDouble()) * rt;
            seg(ex + (float) Math.cos(a) * d, ey, ez + (float) Math.sin(a) * d, er * 0.35f,
                    ex + (float) Math.cos(a) * d * 1.3f, ey - l, ez + (float) Math.sin(a) * d * 1.3f, 0.8f, BARK, false, rnd.nextInt());
        }
        for (int k = 0; k < 3; k++) {
            float s = 0.25f + (end - 0.25f) * (float) rnd.nextDouble();
            float a = (float) (rnd.nextDouble() * Math.PI * 2);
            float l = (1.5f + 1.5f * (float) rnd.nextDouble()) * rt;
            float sx = trunk.x(s);
            float sz = trunk.z(s);
            seg(sx, trunk.y(s), sz, 0.25f * trunk.radius(s), sx + (float) Math.cos(a) * l, trunk.y(s) - 0.4f * l,
                    sz + (float) Math.sin(a) * l, 1f, BARK, false, rnd.nextInt());
        }
        byte keep = mat;
        mat = VoxelType.FUNGUS.id();
        for (int k = 0; k < 7; k++) {
            float s = 0.08f + (end - 0.08f) * (float) rnd.nextDouble();
            float a = (float) (rnd.nextDouble() * Math.PI * 2);
            float d = trunk.radius(s);
            float br = 3f + 0.25f * rt * (float) rnd.nextDouble();
            blobMat(trunk.x(s) + (float) Math.cos(a) * d, trunk.y(s), trunk.z(s) + (float) Math.sin(a) * d, br, 0.3f, rnd.nextInt());
        }
        mat = keep;
    }

    /** A young tree's roots: a few laterals along the ceiling. */
    private void youngRoots(SplittableRandom rnd, Trunk trunk) {
        int n = 3 + rnd.nextInt(2);
        for (int l = 0; l < n; l++) {
            float a = (float) (Math.PI * 2 * l / n + rnd.nextDouble());
            float len = (6f + 6f * (float) rnd.nextDouble()) * trunk.rt + 20f;
            float sx = trunk.x0 + (float) Math.cos(a) * trunk.rt * 0.7f;
            float sz = trunk.z0 + (float) Math.sin(a) * trunk.rt * 0.7f;
            float ex = trunk.x0 + (float) Math.cos(a) * len;
            float ez = trunk.z0 + (float) Math.sin(a) * len;
            float r0 = 0.45f * trunk.rt;
            seg(sx, ceilingAt(sx, sz) + 0.15f * r0, sz, r0, ex, ceilingAt(ex, ez) + 0.3f, ez, 1.2f, ROOT, false, rnd.nextInt());
        }
    }

    private void roots(SplittableRandom rnd, Trunk trunk, float reach, boolean giant) {
        float rt = trunk.rt;
        List<float[]> tops = new ArrayList<>();
        // Laterals along the ceiling, half sunk in it.
        int laterals = giant ? 7 + rnd.nextInt(3) : 4 + rnd.nextInt(2);
        for (int l = 0; l < laterals; l++) {
            float a = (float) (Math.PI * 2 * l / laterals + (rnd.nextDouble() - 0.5) * 0.6);
            float len = reach * (0.75f + 0.45f * (float) rnd.nextDouble());
            float r0 = (giant ? 0.42f : 0.4f) * rt;
            float rEnd = giant ? 3.5f : 2f;
            int pieces = giant ? 7 : 4;
            float[] px = new float[pieces + 1];
            float[] py = new float[pieces + 1];
            float[] pz = new float[pieces + 1];
            float[] pr = new float[pieces + 1];
            float[] ph = new float[pieces + 1];
            float heading = a;
            px[0] = trunk.x0 + (float) Math.cos(a) * rt * 0.8f;
            pz[0] = trunk.z0 + (float) Math.sin(a) * rt * 0.8f;
            pr[0] = r0;
            py[0] = ceilingAt(px[0], pz[0]) + 0.15f * r0;
            ph[0] = heading;
            for (int k = 1; k <= pieces; k++) {
                heading += (float) ((rnd.nextDouble() - 0.5) * 0.5);
                float step = len / pieces;
                px[k] = px[k - 1] + (float) Math.cos(heading) * step;
                pz[k] = pz[k - 1] + (float) Math.sin(heading) * step;
                pr[k] = r0 + (rEnd - r0) * (float) Math.pow(k / (float) pieces, 0.8);
                py[k] = ceilingAt(px[k], pz[k]) + 0.15f * pr[k];
                ph[k] = heading;
                if (Math.hypot(px[k], pz[k]) < VENT_RADIUS + 120f) {
                    // Turned back by the steam's heat.
                    px[k] = px[k - 1];
                    pz[k] = pz[k - 1];
                    break;
                }
                seg(px[k - 1], py[k - 1], pz[k - 1], pr[k - 1], px[k], py[k], pz[k], pr[k], ROOT, false, rnd.nextInt());
            }
            // Sinkers: straight up from the laterals, through the stone.
            for (int k : giant ? new int[]{1, 2, 3, 4, 5, 6} : new int[]{2}) {
                if (k > pieces || rnd.nextDouble() > (giant ? 0.7 : 0.6)) {
                    continue;
                }
                float rs = Math.max(giant ? 6f : 3f, 0.95f * pr[k]);
                float drift = (giant ? 60f : 20f) + (giant ? 140f : 60f) * (float) rnd.nextDouble();
                float ex = px[k] + (float) Math.cos(ph[k]) * drift + (float) (rnd.nextDouble() - 0.5) * 120f;
                float ez = pz[k] + (float) Math.sin(ph[k]) * drift + (float) (rnd.nextDouble() - 0.5) * 120f;
                if (Math.hypot(ex, ez) < VENT_RADIUS + 150f) {
                    continue;
                }
                float re = Math.max(giant ? 4f : 1.5f, (giant ? 0.6f : 0.35f) * rs);
                boolean up = giant || rnd.nextDouble() < 0.55;
                float ey = up ? surfaceBase(ex, ez) - 0.5f * re
                        : Math.min(py[k] + 150f + 350f * (float) rnd.nextDouble(), surfaceBase(ex, ez) - 120f);
                riser(rnd, px[k], py[k], pz[k], rs, ex, ey, ez, re, giant ? 9 : 6, giant);
                if (giant) {
                    tops.add(new float[]{ex, ey, ez, re, 0f});
                } else if (up) {
                    // Out over the stone, towards the rain.
                    float h = (float) Math.atan2(ez - trunk.z0, ex - trunk.x0);
                    sprawl(rnd, ex, ez, ey, h, 180f + 280f * (float) rnd.nextDouble(),
                            Math.max(5f, 0.45f * rt), 1, deadRoots);
                }
            }
        }
        if (!giant) {
            return;
        }
        // Taproots up from the trunk: a few nearly straight up, and great roots climbing out
        // and up at a slant, the ones that lifted the hill.
        int taps = 7 + rnd.nextInt(3);
        for (int k = 0; k < taps; k++) {
            boolean slant = k >= 4;
            float a = (float) (Math.PI * 2 * k / taps + rnd.nextDouble() * 0.8);
            float rs = (slant ? 0.4f : 0.45f) * rt;
            float sx = trunk.x0 + (float) Math.cos(a) * 0.4f * rt;
            float sz = trunk.z0 + (float) Math.sin(a) * 0.4f * rt;
            float sy = ceilingAt(trunk.x0, trunk.z0) + 0.3f * rt;
            float d = slant ? (0.35f + 0.3f * (float) rnd.nextDouble()) * reach : 60f + 140f * (float) rnd.nextDouble();
            float ex = trunk.x0 + (float) Math.cos(a) * d;
            float ez = trunk.z0 + (float) Math.sin(a) * d;
            if (Math.hypot(ex, ez) < VENT_RADIUS + 150f) {
                continue;
            }
            float re = 0.55f * rs;
            float ey = surfaceBase(ex, ez) - 0.5f * re;
            riser(rnd, sx, sy, sz, rs, ex, ey, ez, re, 10, true);
            tops.add(new float[]{ex, ey, ez, re, 1f});
        }
        // At the top, where the rain is, each runs out over the stone.
        for (float[] top : tops) {
            float out = (float) Math.atan2(top[2] - trunk.z0, top[0] - trunk.x0);
            float h = out + (float) ((rnd.nextDouble() - 0.5) * 1.6);
            float len = (250f + 350f * (float) rnd.nextDouble()) * Math.max(0.8f, Math.min(1.5f, top[3] / 12f));
            sprawl(rnd, top[0], top[2], top[1], h, len, Math.max(6f, 1.4f * top[3]), 1, false);
        }
        // And from the summit over the trunk, the great roots that lifted it, pouring down its flanks.
        int great = 9 + rnd.nextInt(4);
        float sy = surfaceBase(trunk.x0, trunk.z0);
        for (int g = 0; g < great; g++) {
            float a = (float) (Math.PI * 2 * (g + 0.5 * rnd.nextDouble()) / great);
            float r0 = Math.min(30f, 0.55f * rt * (0.8f + 0.4f * (float) rnd.nextDouble()));
            float sx = trunk.x0 + (float) Math.cos(a) * 0.25f * rt;
            float sz = trunk.z0 + (float) Math.sin(a) * 0.25f * rt;
            sprawl(rnd, sx, sz, sy + 0.3f * r0, a, reach * (0.7f + 0.5f * (float) rnd.nextDouble()), r0, 0, false);
        }
    }

    /** A root rising from (sx, sy, sz) to (ex, ey, ez), wandering. */
    private void riser(SplittableRandom rnd, float sx, float sy, float sz, float rs,
                       float ex, float ey, float ez, float re, int pieces, boolean giant) {
        float phase = (float) (rnd.nextDouble() * Math.PI * 2);
        float wob = (giant ? 22f : 10f) * Math.min(1.5f, rs / 15f);
        float nx = -(ez - sz);
        float nz = ex - sx;
        float nl = (float) Math.max(1e-3, Math.hypot(nx, nz));
        nx /= nl;
        nz /= nl;
        float qx = sx;
        float qy = sy;
        float qz = sz;
        float qr = rs;
        for (int i = 1; i <= pieces; i++) {
            float f = i / (float) pieces;
            float g = (float) Math.pow(f, 1.6);
            float w = i == pieces ? 0f : wob * (float) Math.sin(phase + f * 6.3f);
            float x = sx + (ex - sx) * g + nx * w;
            float z = sz + (ez - sz) * g + nz * w;
            float y = sy + (ey - sy) * f;
            float r = rs + (re - rs) * f;
            seg(qx, qy, qz, qr, x, y, z, r, ROOT, false, rnd.nextInt());
            qx = x;
            qy = y;
            qz = z;
            qr = r;
        }
    }

    // ------------------------------------------------------------------ roots over the surface

    /** Roots on the surface turn back short of the Cloud Floor's wall. */
    private static final float HALL = 1320f;

    /**
     * A root running out over the stone from (x, y0, z) along heading, as roots run out over
     * rock towards water: braided out of two or three strands while thick, twisting round each
     * other and parting now and then; branching; mostly lying half out of the stone, now and
     * then diving under it and coming up again; sometimes climbing over a boulder it lifted and
     * sending thinner roots down its sides. A dead tree's thick roots have rotted into hollow
     * tubes of dead wood.
     * <p>
     * Along it lies a ghost primitive, the bundle's centre line, which {@link #heave} uses to
     * lift and break the stone round it.
     */
    private void sprawl(SplittableRandom rnd, float x, float z, float y0, float heading, float len, float r0,
                        int depth, boolean dead) {
        float step = Math.max(14f, Math.min(40f, 2.2f * r0 + 12f));
        int n = Math.max(2, (int) Math.ceil(len / step));
        boolean tube = dead && r0 >= 9f;
        int strands = tube ? 1 : r0 >= 11f ? 3 : r0 >= 6f ? 2 : 1;
        float twist = 0.45f + 0.5f * (float) rnd.nextDouble();
        float twist0 = (float) (rnd.nextDouble() * Math.PI * 2);
        float sepPhase = (float) (rnd.nextDouble() * Math.PI * 2);
        float sepFreq = 0.15f + 0.25f * (float) rnd.nextDouble();
        float[] px = new float[n + 1];
        float[] py = new float[n + 1];
        float[] pz = new float[n + 1];
        float[] pr = new float[n + 1];
        px[0] = x;
        pz[0] = z;
        py[0] = y0;
        pr[0] = r0;
        float curl = (float) (rnd.nextDouble() - 0.5) * 0.2f;
        float sgn = underside ? -1f : 1f;
        float wall = underside ? DomeGenerator.RADIUS - 150f : HALL;
        float shy = underside ? 320f : HollowTree.INNER + 160f;
        float e = sgn * (y0 - face(x, z)) / Math.max(r0, 1f);
        int dive = 0;
        List<float[]> branches = new ArrayList<>();
        byte wood = dead ? VoxelType.DEADWOOD.id() : VoxelType.BARK.id();
        byte keep = mat;
        mat = wood;
        for (int k = 1; k <= n; k++) {
            curl = Math.max(-0.18f, Math.min(0.18f, curl + (float) (rnd.nextDouble() - 0.5) * 0.12f));
            heading += curl + (float) (rnd.nextDouble() - 0.5) * 0.3f;
            float hx = px[k - 1] + (float) Math.cos(heading) * step;
            float hz = pz[k - 1] + (float) Math.sin(heading) * step;
            float rr = (float) Math.hypot(hx, hz);
            boolean inward = rr < Math.hypot(px[k - 1], pz[k - 1]);
            if (rr > wall - 60f || inward && rr < shy) {
                // Turned by the hall's wall, or by the Hollow: along it, the way it was going.
                float out = (float) Math.atan2(hz, hx);
                float along = GridGenerator.wrapAngle(heading - out) > 0f ? out + 1.5708f : out - 1.5708f;
                float target = rr > wall - 60f ? along - 0.4f * Math.signum(GridGenerator.wrapAngle(along - out)) : out;
                heading += 0.7f * GridGenerator.wrapAngle(target - heading);
                hx = px[k - 1] + (float) Math.cos(heading) * step;
                hz = pz[k - 1] + (float) Math.sin(heading) * step;
                if (Math.hypot(hx, hz) > wall) {
                    n = k - 1;
                    break;
                }
            }
            px[k] = hx;
            pz[k] = hz;
            pr[k] = Math.max(1.8f, r0 * (1f - 0.8f * (float) Math.pow(k / (float) n, 1.4)));
            float target;
            double roll = rnd.nextDouble();
            if (dive > 0) {
                dive--;
                target = -1.5f;
            } else if (k < n - 2 && roll < 0.06) {
                dive = 1 + rnd.nextInt(3);
                target = -1.5f;
            } else if (k < n - 1 && pr[k] >= 6f && roll < 0.13) {
                // Arching up off the stone and down again.
                target = 2.4f;
            } else {
                target = (underside ? 0.45f : 0.1f) + 0.5f * (float) rnd.nextDouble();
            }
            e = 0.45f * e + 0.55f * target;
            py[k] = face(hx, hz) + sgn * e * pr[k];
            if (!underside && depth <= 1 && pr[k] >= 8f && k > 1 && k < n - 1 && rnd.nextDouble() < 0.09) {
                py[k] = boulder(rnd, px[k - 1], pz[k - 1], hx, hz, pr[k]);
            }
            if (!underside && depth == 0 && pr[k] >= 12f && k % 3 == 1 && rr > 260f) {
                greatRoots.add(new float[]{hx, py[k], hz, pr[k], heading});
            }
            if (k >= 2 && k <= n - 3 && depth < 3 && pr[k] >= 2.5f && rnd.nextDouble() < 0.2) {
                float h = heading + (rnd.nextBoolean() ? 1f : -1f) * (0.5f + 0.6f * (float) rnd.nextDouble());
                branches.add(new float[]{hx, hz, py[k], h, (n - k) * step * (0.5f + 0.3f * (float) rnd.nextDouble()),
                        0.62f * pr[k]});
            }
        }
        for (int k = 1; k <= n; k++) {
            seg(px[k - 1], py[k - 1], pz[k - 1], pr[k - 1], px[k], py[k], pz[k], pr[k], underside ? CGHOST : GHOST, true,
                    rnd.nextInt());
            if (strands == 1) {
                byte kind = tube && pr[k] >= 5f ? TUBE : ROOT;
                seg(px[k - 1], py[k - 1], pz[k - 1], pr[k - 1], px[k], py[k], pz[k], pr[k], kind, false, rnd.nextInt());
                continue;
            }
            float share = strands == 3 ? 0.58f : 0.7f;
            float[] a = strandPoint(px, py, pz, pr, k - 1, k, twist0 + twist * (k - 1), sepPhase + sepFreq * (k - 1), strands);
            float[] b = strandPoint(px, py, pz, pr, k, k, twist0 + twist * k, sepPhase + sepFreq * k, strands);
            for (int j = 0; j < strands; j++) {
                seg(a[3 * j], a[3 * j + 1], a[3 * j + 2], Math.max(1.5f, share * pr[k - 1]),
                        b[3 * j], b[3 * j + 1], b[3 * j + 2], Math.max(1.5f, share * pr[k]), ROOT, false, rnd.nextInt());
            }
        }
        for (float[] b : branches) {
            sprawl(rnd, b[0], b[1], b[2], b[3], b[4], b[5], depth + 1, dead);
        }
        mat = keep;
    }

    /** The face roots run along now: the top of the stone, or the forest's ceiling. */
    private float face(float x, float z) {
        return underside ? ceilingAt(x, z) : surfaceBase(x, z);
    }

    /**
     * Where the strands of a braided root are at point k of its path (direction taken from the
     * piece ending at dk): twisted round the centre by angle, spread apart where sep's sine is high.
     */
    private static float[] strandPoint(float[] px, float[] py, float[] pz, float[] pr, int k, int dk,
                                       float angle, float sep, int strands) {
        float dx = px[dk] - px[dk - 1];
        float dz = pz[dk] - pz[dk - 1];
        float l = (float) Math.max(1e-3, Math.hypot(dx, dz));
        float sx = -dz / l;
        float sz = dx / l;
        float o = pr[k] * 0.55f * (1f + 0.7f * Math.max(0f, (float) Math.sin(sep)));
        float[] p = new float[3 * strands];
        for (int j = 0; j < strands; j++) {
            float a = angle + 6.2832f * j / strands;
            float c = (float) Math.cos(a) * o;
            float s = (float) Math.sin(a) * o * 0.7f;
            p[3 * j] = px[k] + sx * c;
            p[3 * j + 1] = py[k] + s;
            p[3 * j + 2] = pz[k] + sz * c;
        }
        return p;
    }

    /**
     * A boulder the root lifted and grew over, beside its path from (x0, z0) to (x1, z1), with
     * two or three thinner roots draped down over it; returns the height the root crosses it at.
     */
    private float boulder(SplittableRandom rnd, float x0, float z0, float x1, float z1, float r) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float l = (float) Math.max(1e-3, Math.hypot(dx, dz));
        float sx = -dz / l;
        float sz = dx / l;
        float br = 1.3f * r + 8f + 12f * (float) rnd.nextDouble();
        float side = (rnd.nextBoolean() ? 1f : -1f) * 0.3f * br;
        float cx = x1 + sx * side;
        float cz = z1 + sz * side;
        float cy = surfaceBase(cx, cz) + 0.15f * br;
        int i = add(ROCK, rnd.nextInt());
        ax[i] = cx;
        ay[i] = cy;
        az[i] = cz;
        bx[i] = cx;
        by[i] = cy;
        bz[i] = cz;
        ra[i] = br;
        rb[i] = 0.85f;
        mats[i] = VoxelType.STONE.id();
        minY[i] = cy - br;
        maxY[i] = cy + br;
        // Roots draped over it from side to side, down to the ground.
        int wraps = 2;
        for (int w = 0; w < wraps; w++) {
            float along = (w - (wraps - 1) * 0.5f) * 0.5f * br + (float) (rnd.nextDouble() - 0.5) * 0.3f * br;
            float wr = Math.max(3f, (0.35f + 0.15f * (float) rnd.nextDouble()) * r);
            float ox = cx + dx / l * along;
            float oz = cz + dz / l * along;
            float rad = (float) Math.sqrt(Math.max(1f, br * br - along * along * 0.7f)) * 0.95f + 0.5f * wr;
            float qx = 0;
            float qy = 0;
            float qz = 0;
            for (int s = 0; s <= 6; s++) {
                float phi = -1.9f + 3.8f * s / 6f;
                float px = ox + sx * (float) Math.sin(phi) * rad;
                float pz = oz + sz * (float) Math.sin(phi) * rad;
                float py = cy + (float) Math.cos(phi) * rad * 0.85f;
                if (s == 0 || s == 6) {
                    // Down to the ground and a little way on.
                    float out = s == 0 ? -1f : 1f;
                    px += sx * out * 0.4f * br;
                    pz += sz * out * 0.4f * br;
                    py = surfaceBase(px, pz) - 0.3f * wr;
                }
                if (s > 0) {
                    seg(qx, qy, qz, wr, px, py, pz, wr * (s == 6 ? 0.7f : 1f), ROOT, false, rnd.nextInt());
                }
                qx = px;
                qy = py;
                qz = pz;
            }
        }
        return cy + 0.85f * br + 0.25f * r;
    }

    /**
     * The Hollow's own dead roots: from its stump on the Cloud Floor, great tubes pouring out
     * over the crater and across the land; under the forest's ceiling, tubes half sunk in it,
     * spreading from the top of its trunk; and bracket fungus up the outside of the trunk.
     */
    private void hollowRoots(SplittableRandom rnd) {
        int n = 15;
        for (int i = 0; i < n; i++) {
            float a = (float) (Math.PI * 2 * (i + 0.6 * (rnd.nextDouble() - 0.5)) / n);
            float d = HollowTree.INNER + 32f;
            float y0 = GROUND + 30f + 50f * (float) rnd.nextDouble();
            float r0 = 12f + 8f * (float) rnd.nextDouble();
            float len = 450f + 600f * (float) rnd.nextDouble();
            sprawl(rnd, (float) Math.cos(a) * d, (float) Math.sin(a) * d, y0, a, len, r0, 0, true);
        }
        byte keep = mat;
        mat = VoxelType.DEADWOOD.id();
        int m = 12;
        for (int i = 0; i < m; i++) {
            float a = (float) (Math.PI * 2 * (i + 0.6 * (rnd.nextDouble() - 0.5)) / m);
            float r = 11f + 7f * (float) rnd.nextDouble();
            float len = 260f + 380f * (float) rnd.nextDouble();
            float d = HollowTree.ring(CEILING) + 10f;
            float qx = (float) Math.cos(a) * d;
            float qz = (float) Math.sin(a) * d;
            float qr = r;
            float qy = CEILING + 0.1f * qr;
            float heading = a;
            int pieces = 9;
            for (int k = 1; k <= pieces; k++) {
                heading += (float) (rnd.nextDouble() - 0.5) * 0.45f;
                float x = qx + (float) Math.cos(heading) * len / pieces;
                float z = qz + (float) Math.sin(heading) * len / pieces;
                float pr = Math.max(2f, r * (1f - 0.85f * k / pieces));
                float y = ceilingAt(x, z) + 0.1f * pr;
                seg(qx, qy, qz, qr, x, y, z, pr, pr >= 5f ? TUBE : ROOT, false, rnd.nextInt());
                qx = x;
                qy = y;
                qz = z;
                qr = pr;
            }
        }
        mat = VoxelType.FUNGUS.id();
        for (int k = 0; k < 40; k++) {
            float y = HollowTree.BOTTOM + 60f + (CEILING - 180f - HollowTree.BOTTOM - 60f) * (float) rnd.nextDouble();
            float a = (float) (rnd.nextDouble() * Math.PI * 2);
            float d = HollowTree.ring(y) + 18f;
            float br = 6f + 10f * (float) rnd.nextDouble();
            blobMat((float) Math.cos(a) * d, y, (float) Math.sin(a) * d, br, 0.3f, rnd.nextInt());
        }
        mat = keep;
    }

    private void leaves(SplittableRandom rnd, float x, float y, float z, float r, float floor) {
        y = Math.max(y, floor + 0.6f * r);
        blob(x, y, z, 0.8f * r, 0.75f, rnd.nextInt());
        for (int i = 0; i < 3; i++) {
            float a = (float) (rnd.nextDouble() * Math.PI * 2);
            float d = 0.55f * r;
            blob(x + (float) Math.cos(a) * d, y + (float) (rnd.nextDouble() - 0.5) * 0.3f * r,
                    z + (float) Math.sin(a) * d, (0.5f + 0.2f * (float) rnd.nextDouble()) * r, 0.75f, rnd.nextInt());
        }
    }

    /**
     * Position and radius along a hanging trunk: s = 0 at the ceiling, 1 at its bottom end. It
     * leans in towards the axis, bends its own way, tapers and swells in burls.
     */
    private record Trunk(float x0, float z0, float ceil, float length, float leanX, float leanZ, float rt,
                         float bendX, float bendZ, float freq, float phase, float taper, float burl) {
        float x(float s) {
            s = Math.max(s, 0f);
            return x0 + leanX * s * s + bendX * s * (float) Math.sin(Math.PI * freq * s + phase);
        }

        float z(float s) {
            s = Math.max(s, 0f);
            return z0 + leanZ * s * s + bendZ * s * (float) Math.sin(Math.PI * freq * s + phase * 1.7f);
        }

        float y(float s) {
            return ceil - length * s;
        }

        float radius(float s) {
            s = Math.max(s, 0f);
            float flare = Math.max(0f, 1f - s / 0.07f);
            return rt * (1f - taper * s) + rt * 0.3f * flare * flare + rt * 0.06f * (float) Math.sin(17f * s + burl);
        }
    }

    // ------------------------------------------------------------------ great roots

    /**
     * Great roots on the top, as points (x, y, z, r, heading) every few steps: where the
     * stone's blocks are heaved up and tipped ({@code splinters.Joints}).
     */
    private final List<float[]> greatRoots = new ArrayList<>();

    /** The great roots on the top as points (x, y, z, r, heading), read-only. */
    public List<float[]> greatRoots() {
        return java.util.Collections.unmodifiableList(greatRoots);
    }

    // ------------------------------------------------------------------ storage and index

    private void seg(float x0, float y0, float z0, float r0, float x1, float y1, float z1, float r1,
                     byte k, boolean heaves, int h) {
        int i = add(k, h);
        ax[i] = x0;
        ay[i] = y0;
        az[i] = z0;
        bx[i] = x1;
        by[i] = y1;
        bz[i] = z1;
        ra[i] = r0;
        rb[i] = r1;
        ridge[i] = heaves;
        float m = Math.max(r0, r1) + (k == ROOT || k == TUBE ? 1.6f * Math.max(r0, r1) + 3f : 0f);
        minY[i] = Math.min(y0, y1) - m;
        maxY[i] = Math.max(y0, y1) + m;
    }

    private void blob(float x, float y, float z, float r, float squash, int h) {
        int i = add(LEAF, h);
        ax[i] = x;
        ay[i] = y;
        az[i] = z;
        bx[i] = x;
        by[i] = y;
        bz[i] = z;
        ra[i] = r;
        rb[i] = squash;
        minY[i] = y - r * squash;
        maxY[i] = y + r * squash;
    }

    /** A blob of the current material (fungus brackets), drawn over air like leaves. */
    private void blobMat(float x, float y, float z, float r, float squash, int h) {
        blob(x, y, z, r, squash, h);
        mats[count - 1] = mat;
    }

    private int add(byte k, int h) {
        if (count == ax.length) {
            int c = count * 2;
            ax = Arrays.copyOf(ax, c);
            ay = Arrays.copyOf(ay, c);
            az = Arrays.copyOf(az, c);
            bx = Arrays.copyOf(bx, c);
            by = Arrays.copyOf(by, c);
            bz = Arrays.copyOf(bz, c);
            ra = Arrays.copyOf(ra, c);
            rb = Arrays.copyOf(rb, c);
            kind = Arrays.copyOf(kind, c);
            mats = Arrays.copyOf(mats, c);
            hash = Arrays.copyOf(hash, c);
            ridge = Arrays.copyOf(ridge, c);
            minY = Arrays.copyOf(minY, c);
            maxY = Arrays.copyOf(maxY, c);
        }
        kind[count] = k;
        mats[count] = k == LEAF ? VoxelType.LEAVES.id() : mat;
        hash[count] = h;
        return count++;
    }

    /** Horizontal reach of primitive i beyond its axis: radius, plus the cracked shell round a root. */
    float margin(int i) {
        if (kind[i] == LEAF || kind[i] == ROCK) {
            return ra[i];
        }
        float m = Math.max(ra[i], rb[i]);
        return kind[i] == ROOT || kind[i] == TUBE ? m + 1.6f * m + 3f : m;
    }

    private void index() {
        List<List<Integer>> lists = new ArrayList<>();
        List<List<Integer>> ridges = new ArrayList<>();
        List<List<Integer>> ceils = new ArrayList<>();
        for (int c = 0; c < GRID * GRID; c++) {
            lists.add(null);
            ridges.add(null);
            ceils.add(null);
        }
        for (int i = 0; i < count; i++) {
            if (kind[i] == GHOST) {
                register(ridges, i, 3.2f * Math.max(ra[i], rb[i]) + 10f);
            } else if (kind[i] == CGHOST) {
                register(ceils, i, 3.2f * Math.max(ra[i], rb[i]) + 10f);
            } else {
                register(lists, i, margin(i));
            }
        }
        for (int c = 0; c < GRID * GRID; c++) {
            cells[c] = toArray(lists.get(c));
            ridgeCells[c] = toArray(ridges.get(c));
            ceilCells[c] = toArray(ceils.get(c));
        }
    }

    private void register(List<List<Integer>> lists, int i, float m) {
        int x0 = cellCoord(Math.min(ax[i], bx[i]) - m);
        int x1 = cellCoord(Math.max(ax[i], bx[i]) + m);
        int z0 = cellCoord(Math.min(az[i], bz[i]) - m);
        int z1 = cellCoord(Math.max(az[i], bz[i]) + m);
        for (int cz = z0; cz <= z1; cz++) {
            for (int cx = x0; cx <= x1; cx++) {
                int c = cz * GRID + cx;
                if (lists.get(c) == null) {
                    lists.set(c, new ArrayList<>());
                }
                lists.get(c).add(i);
            }
        }
    }

    private static int[] toArray(List<Integer> l) {
        if (l == null) {
            return null;
        }
        int[] a = new int[l.size()];
        for (int i = 0; i < a.length; i++) {
            a[i] = l.get(i);
        }
        return a;
    }

    static int cellCoord(float v) {
        return Math.max(0, Math.min(GRID - 1, (int) Math.floor((v + SPAN) / CELL)));
    }

    private static int cellOf(float x, float z) {
        return cellCoord(z) * GRID + cellCoord(x);
    }

    // ------------------------------------------------------------------ stamping

    /**
     * Draws the forest into a grid (the {@code GridGenerator} layout). Not thread-safe: one per
     * generator.
     */
    public static final class Stamper {

        private final RootedForest f;
        private final int[] mark;
        private int epoch;
        private int[] found = new int[256];

        public Stamper(RootedForest forest) {
            this.f = forest;
            this.mark = new int[forest.count];
        }

        public void stamp(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
            if (fromRow >= toRow) {
                return;
            }
            int last = (n - 1) * stride;
            float y0 = oy + fromRow * stride;
            float y1 = oy + (toRow - 1) * stride;
            epoch++;
            int nf = 0;
            int cx0 = cellCoord(ox);
            int cx1 = cellCoord(ox + last);
            int cz0 = cellCoord(oz);
            int cz1 = cellCoord(oz + last);
            for (int cz = cz0; cz <= cz1; cz++) {
                for (int cx = cx0; cx <= cx1; cx++) {
                    int[] ids = f.cells[cz * GRID + cx];
                    if (ids == null) {
                        continue;
                    }
                    for (int id : ids) {
                        if (mark[id] == epoch || f.maxY[id] < y0 || f.minY[id] > y1) {
                            continue;
                        }
                        mark[id] = epoch;
                        if (nf == found.length) {
                            found = Arrays.copyOf(found, nf * 2);
                        }
                        found[nf++] = id;
                    }
                }
            }
            if (nf == 0) {
                return;
            }
            Arrays.sort(found, 0, nf);
            if (stride == 1) {
                for (int k = 0; k < nf; k++) {
                    int i = found[k];
                    if ((f.kind[i] == ROOT || f.kind[i] == TUBE) && Math.max(f.ra[i], f.rb[i]) >= 3f) {
                        crack(out, ox, oy, oz, n, fromRow, toRow, i);
                    }
                }
            }
            // Rocks, then wood over them, then the tubes' hollows, then leaves in what is left.
            for (int k = 0; k < nf; k++) {
                if (f.kind[found[k]] == ROCK) {
                    rock(out, ox, oy, oz, stride, n, fromRow, toRow, found[k]);
                }
            }
            for (int k = 0; k < nf; k++) {
                byte kd = f.kind[found[k]];
                if (kd == BARK || kd == ROOT || kd == TUBE) {
                    rod(out, ox, oy, oz, stride, n, fromRow, toRow, found[k]);
                }
            }
            for (int k = 0; k < nf; k++) {
                if (f.kind[found[k]] == TUBE) {
                    hollow(out, ox, oy, oz, stride, n, fromRow, toRow, found[k]);
                }
            }
            for (int k = 0; k < nf; k++) {
                if (f.kind[found[k]] == LEAF) {
                    leaf(out, ox, oy, oz, stride, n, fromRow, toRow, found[k]);
                }
            }
        }

        /**
         * A tapered rod of wood. A root's skin, at full detail, is mossy on top and rotten in
         * patches.
         */
        private void rod(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, int i) {
            float m = Math.max(f.ra[i], f.rb[i]);
            if (stride > 1 && m < 0.3f * stride) {
                return;
            }
            float pad = m + 0.5f * stride;
            int a0 = Math.max(0, (int) Math.ceil((Math.min(f.ax[i], f.bx[i]) - pad - ox) / stride));
            int a1 = Math.min(n - 1, (int) Math.floor((Math.max(f.ax[i], f.bx[i]) + pad - ox) / stride));
            int b0 = Math.max(0, (int) Math.ceil((Math.min(f.az[i], f.bz[i]) - pad - oz) / stride));
            int b1 = Math.min(n - 1, (int) Math.floor((Math.max(f.az[i], f.bz[i]) + pad - oz) / stride));
            int c0 = Math.max(fromRow, (int) Math.ceil((Math.min(f.ay[i], f.by[i]) - pad - oy) / stride));
            int c1 = Math.min(toRow - 1, (int) Math.floor((Math.max(f.ay[i], f.by[i]) + pad - oy) / stride));
            if (a0 > a1 || b0 > b1 || c0 > c1) {
                return;
            }
            float dx = f.bx[i] - f.ax[i];
            float dy = f.by[i] - f.ay[i];
            float dz = f.bz[i] - f.az[i];
            float l2 = Math.max(1e-4f, dx * dx + dy * dy + dz * dz);
            float minR = stride > 1 ? 0.5f * stride : 0f;
            byte bark = f.mats[i];
            boolean skin = stride == 1 && f.kind[i] != BARK && m >= 3f;
            boolean tube = f.kind[i] == TUBE;
            int h = f.hash[i];
            byte moss = VoxelType.MOSS.id();
            byte rot = VoxelType.ROTWOOD.id();
            // Thin enough that a block's step shows: in a chunk, a surface of quarter-block cubes.
            FineGrid fine = stride == 1 && m <= GridGenerator.SMOOTH_MAX_RADIUS ? FineGrid.active() : null;
            for (int c = c0; c <= c1; c++) {
                float py = oy + c * stride - f.ay[i];
                for (int b = b0; b <= b1; b++) {
                    float pz = oz + b * stride - f.az[i];
                    for (int a = a0; a <= a1; a++) {
                        float px = ox + a * stride - f.ax[i];
                        if (fine != null) {
                            fineRod(out, fine, (c * n + b) * n + a, i, px, py, pz, dx, dy, dz, l2, tube,
                                    tube ? rot : bark, skin);
                            continue;
                        }
                        float raw = (px * dx + py * dy + pz * dz) / l2;
                        if (tube && (raw < 0f || raw > 1f)) {
                            continue; // a tube's ends are open
                        }
                        float t = GridGenerator.clamp01(raw);
                        float qx = px - dx * t;
                        float qy = py - dy * t;
                        float qz = pz - dz * t;
                        float r = Math.max(minR, f.ra[i] + (f.rb[i] - f.ra[i]) * t);
                        float q2 = qx * qx + qy * qy + qz * qz;
                        if (q2 >= r * r) {
                            continue;
                        }
                        int idx = (c * n + b) * n + a;
                        if (VoxelType.isGlowing(out[idx])) {
                            continue;
                        }
                        byte w = bark;
                        if (skin && q2 > (r - 1.4f) * (r - 1.4f)) {
                            int wx = ox + a;
                            int wy = oy + c;
                            int wz = oz + b;
                            if (qy > 0.45f * r && (GridGenerator.mix(h, wx >> 2, wz >> 2) & 3) == 0) {
                                w = moss;
                            } else if ((GridGenerator.mix(h ^ 0x5EED, wx >> 2, wy >> 2, wz >> 2) & 15) == 0) {
                                w = rot;
                            }
                        } else if (tube) {
                            w = rot;
                        }
                        out[idx] = w;
                    }
                }
            }
        }

        /**
         * Block {@code idx} of a thin rod (its lowest corner at (px, py, pz) from the rod's start):
         * whole if it is deep inside, cube by cube where the surface passes through it.
         */
        private void fineRod(byte[] out, FineGrid fine, int idx, int i, float px, float py, float pz,
                             float dx, float dy, float dz, float l2, boolean tube, byte wood, boolean skin) {
            if (VoxelType.isGlowing(out[idx])) {
                return;
            }
            float d = rodDistance(i, px + 0.5f, py + 0.5f, pz + 0.5f, dx, dy, dz, l2, tube);
            if (d >= 0.87f) {
                return;
            }
            if (skin && d > -1.4f) {
                // A root's skin: mossy on top, rotten in patches, as in rod().
                int wx = Math.round(px + f.ax[i]);
                int wy = Math.round(py + f.ay[i]);
                int wz = Math.round(pz + f.az[i]);
                float t = GridGenerator.clamp01(((px + 0.5f) * dx + (py + 0.5f) * dy + (pz + 0.5f) * dz) / l2);
                float qy = py + 0.5f - dy * t;
                float r = f.ra[i] + (f.rb[i] - f.ra[i]) * t;
                int h = f.hash[i];
                if (qy > 0.45f * r && (GridGenerator.mix(h, wx >> 2, wz >> 2) & 3) == 0) {
                    wood = VoxelType.MOSS.id();
                } else if ((GridGenerator.mix(h ^ 0x5EED, wx >> 2, wy >> 2, wz >> 2) & 15) == 0) {
                    wood = VoxelType.ROTWOOD.id();
                }
            }
            if (d <= -0.87f && out[idx] != VoxelType.FINE.id()) {
                out[idx] = wood;
                return;
            }
            int slot = -1;
            for (int sy = 0; sy < FineBlocks.N; sy++) {
                for (int sz = 0; sz < FineBlocks.N; sz++) {
                    for (int sx = 0; sx < FineBlocks.N; sx++) {
                        float e = rodDistance(i, px + (sx + 0.5f) * FineBlocks.CUBE, py + (sy + 0.5f) * FineBlocks.CUBE,
                                pz + (sz + 0.5f) * FineBlocks.CUBE, dx, dy, dz, l2, tube);
                        if (e >= 0f) {
                            continue;
                        }
                        if (slot < 0) {
                            slot = fine.edit(out, idx);
                        }
                        int sub = FineBlocks.sub(sx, sy, sz);
                        if (!VoxelType.isGlowing(fine.cube(slot, sub))) {
                            fine.set(slot, sub, wood);
                        }
                    }
                }
            }
        }

        /** Distance from (px, py, pz), relative to rod i's start, to its surface; past a tube's open ends, far. */
        private float rodDistance(int i, float px, float py, float pz, float dx, float dy, float dz, float l2,
                                  boolean tube) {
            float raw = (px * dx + py * dy + pz * dz) / l2;
            if (tube && (raw < 0f || raw > 1f)) {
                return Float.MAX_VALUE;
            }
            float t = GridGenerator.clamp01(raw);
            float qx = px - dx * t;
            float qy = py - dy * t;
            float qz = pz - dz * t;
            return (float) Math.sqrt(qx * qx + qy * qy + qz * qz) - (f.ra[i] + (f.rb[i] - f.ra[i]) * t);
        }

        /**
         * The inside of a dead root rotted hollow: open, about two thirds of its radius; and
         * holes rotted through its wall here and there.
         */
        private void hollow(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, int i) {
            float m = Math.max(f.ra[i], f.rb[i]);
            if (m < 4f || m * 0.65f < stride) {
                return;
            }
            int a0 = Math.max(0, (int) Math.ceil((Math.min(f.ax[i], f.bx[i]) - m - ox) / stride));
            int a1 = Math.min(n - 1, (int) Math.floor((Math.max(f.ax[i], f.bx[i]) + m - ox) / stride));
            int b0 = Math.max(0, (int) Math.ceil((Math.min(f.az[i], f.bz[i]) - m - oz) / stride));
            int b1 = Math.min(n - 1, (int) Math.floor((Math.max(f.az[i], f.bz[i]) + m - oz) / stride));
            int c0 = Math.max(fromRow, (int) Math.ceil((Math.min(f.ay[i], f.by[i]) - m - oy) / stride));
            int c1 = Math.min(toRow - 1, (int) Math.floor((Math.max(f.ay[i], f.by[i]) + m - oy) / stride));
            float dx = f.bx[i] - f.ax[i];
            float dy = f.by[i] - f.ay[i];
            float dz = f.bz[i] - f.az[i];
            float l2 = Math.max(1e-4f, dx * dx + dy * dy + dz * dz);
            byte air = VoxelType.AIR.id();
            int h = f.hash[i];
            for (int c = c0; c <= c1; c++) {
                float py = oy + c * stride - f.ay[i];
                for (int b = b0; b <= b1; b++) {
                    float pz = oz + b * stride - f.az[i];
                    for (int a = a0; a <= a1; a++) {
                        float px = ox + a * stride - f.ax[i];
                        float raw = (px * dx + py * dy + pz * dz) / l2;
                        if (raw < 0f || raw > 1f) {
                            continue;
                        }
                        float qx = px - dx * raw;
                        float qy = py - dy * raw;
                        float qz = pz - dz * raw;
                        float r = f.ra[i] + (f.rb[i] - f.ra[i]) * raw;
                        float in = 0.65f * r;
                        float q2 = qx * qx + qy * qy + qz * qz;
                        boolean open = q2 < in * in;
                        if (!open && stride == 1 && q2 < r * r) {
                            // Rotted through.
                            int wx = ox + a;
                            int wy = oy + c;
                            int wz = oz + b;
                            open = (GridGenerator.mix(h ^ 0x401E, wx / 5, wy / 5, wz / 5) & 7) == 0;
                        }
                        if (open) {
                            int idx = (c * n + b) * n + a;
                            if (!VoxelType.isGlowing(out[idx])) {
                                out[idx] = air;
                            }
                        }
                    }
                }
            }
        }

        /** A boulder: stone, mossy on top, under any wood already there. */
        private void rock(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, int i) {
            float r = f.ra[i];
            float ry = r * f.rb[i];
            if (stride > 1 && r < 0.5f * stride) {
                return;
            }
            int a0 = Math.max(0, (int) Math.ceil((f.ax[i] - r - ox) / stride));
            int a1 = Math.min(n - 1, (int) Math.floor((f.ax[i] + r - ox) / stride));
            int b0 = Math.max(0, (int) Math.ceil((f.az[i] - r - oz) / stride));
            int b1 = Math.min(n - 1, (int) Math.floor((f.az[i] + r - oz) / stride));
            int c0 = Math.max(fromRow, (int) Math.ceil((f.ay[i] - ry - oy) / stride));
            int c1 = Math.min(toRow - 1, (int) Math.floor((f.ay[i] + ry - oy) / stride));
            int h = f.hash[i];
            byte stone = f.mats[i];
            byte moss = VoxelType.MOSS.id();
            for (int c = c0; c <= c1; c++) {
                float dy = oy + c * stride - f.ay[i];
                for (int b = b0; b <= b1; b++) {
                    float dz = oz + b * stride - f.az[i];
                    for (int a = a0; a <= a1; a++) {
                        float dx = ox + a * stride - f.ax[i];
                        // Lumpy, not a ball.
                        float lump = 1f + 0.12f * (GridGenerator.unit(GridGenerator.mix(h, (int) (dx + r) / 6, (int) (dy + r) / 6, (int) (dz + r) / 6), 0) - 0.5f);
                        float q = (dx * dx + dz * dz) / (r * r) + dy * dy / (ry * ry);
                        if (q > lump * lump) {
                            continue;
                        }
                        int idx = (c * n + b) * n + a;
                        byte cur = out[idx];
                        if (VoxelType.isGlowing(cur) || isWood(cur)) {
                            continue;
                        }
                        boolean top = stride == 1 && dy > 0.55f * ry && q > 0.75f * lump * lump
                                && (GridGenerator.mix(h, (ox + a) >> 2, (oz + b) >> 2) & 1) == 0;
                        out[idx] = top ? moss : stone;
                    }
                }
            }
        }

        private static boolean isWood(byte id) {
            return id == VoxelType.BARK.id() || id == VoxelType.DEADWOOD.id() || id == VoxelType.ROTWOOD.id()
                    || id == VoxelType.MOSS.id();
        }

        private void leaf(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, int i) {
            float r = f.ra[i];
            float ry = r * f.rb[i];
            if (stride > 1 && r < 0.4f * stride) {
                return;
            }
            int a0 = Math.max(0, (int) Math.ceil((f.ax[i] - r - ox) / stride));
            int a1 = Math.min(n - 1, (int) Math.floor((f.ax[i] + r - ox) / stride));
            int b0 = Math.max(0, (int) Math.ceil((f.az[i] - r - oz) / stride));
            int b1 = Math.min(n - 1, (int) Math.floor((f.az[i] + r - oz) / stride));
            int c0 = Math.max(fromRow, (int) Math.ceil((f.ay[i] - ry - oy) / stride));
            int c1 = Math.min(toRow - 1, (int) Math.floor((f.ay[i] + ry - oy) / stride));
            float ir2 = 1f / (r * r);
            float iry2 = 1f / (ry * ry);
            byte air = VoxelType.AIR.id();
            byte leaves = f.mats[i];
            int h = f.hash[i];
            for (int c = c0; c <= c1; c++) {
                float dy = oy + c * stride - f.ay[i];
                float fy = dy * dy * iry2;
                for (int b = b0; b <= b1; b++) {
                    float dz = oz + b * stride - f.az[i];
                    for (int a = a0; a <= a1; a++) {
                        float dx = ox + a * stride - f.ax[i];
                        float q = (dx * dx + dz * dz) * ir2 + fy;
                        if (q > 1f) {
                            continue;
                        }
                        // A ragged edge: the outer shell is patchy.
                        if (stride == 1 && q > 0.8f && (GridGenerator.mix(h, (int) dx >> 1, (int) dy >> 1, (int) dz >> 1) & 3) == 0) {
                            continue;
                        }
                        int idx = (c * n + b) * n + a;
                        if (out[idx] == air) {
                            out[idx] = leaves;
                        }
                    }
                }
            }
        }

        /**
         * The stone a root has split round itself: a gap along it in places, where the rock was
         * pushed away, and a few cracks running out from it, wide at the root and closing.
         */
        private void crack(byte[] out, int ox, int oy, int oz, int n, int fromRow, int toRow, int i) {
            float m = Math.max(f.ra[i], f.rb[i]);
            float pad = m + 1.6f * m + 3f;
            int a0 = Math.max(0, (int) Math.ceil(Math.min(f.ax[i], f.bx[i]) - pad - ox));
            int a1 = Math.min(n - 1, (int) Math.floor(Math.max(f.ax[i], f.bx[i]) + pad - ox));
            int b0 = Math.max(0, (int) Math.ceil(Math.min(f.az[i], f.bz[i]) - pad - oz));
            int b1 = Math.min(n - 1, (int) Math.floor(Math.max(f.az[i], f.bz[i]) + pad - oz));
            int c0 = Math.max(fromRow, (int) Math.ceil(Math.min(f.ay[i], f.by[i]) - pad - oy));
            int c1 = Math.min(toRow - 1, (int) Math.floor(Math.max(f.ay[i], f.by[i]) + pad - oy));
            if (a0 > a1 || b0 > b1 || c0 > c1) {
                return;
            }
            float dx = f.bx[i] - f.ax[i];
            float dy = f.by[i] - f.ay[i];
            float dz = f.bz[i] - f.az[i];
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-3f) {
                return;
            }
            float l2 = len * len;
            float ux = dx / len;
            float uy = dy / len;
            float uz = dz / len;
            // A basis across the root.
            float sx;
            float sy;
            float sz;
            if (Math.abs(uy) < 0.9f) {
                sx = -uz;
                sy = 0f;
                sz = ux;
            } else {
                sx = 0f;
                sy = uz;
                sz = -uy;
            }
            float sl = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
            sx /= sl;
            sy /= sl;
            sz /= sl;
            float tx = uy * sz - uz * sy;
            float ty = uz * sx - ux * sz;
            float tz = ux * sy - uy * sx;
            int h = f.hash[i];
            int planes = 3 + (m > 14f ? 2 : 0);
            float[] mx = new float[planes];
            float[] my = new float[planes];
            float[] mz = new float[planes];
            float[] nx = new float[planes];
            float[] ny = new float[planes];
            float[] nz = new float[planes];
            for (int k = 0; k < planes; k++) {
                float th = GridGenerator.unit(GridGenerator.mix(h, k), 0) * 6.2832f;
                float co = (float) Math.cos(th);
                float si = (float) Math.sin(th);
                mx[k] = co * sx + si * tx;
                my[k] = co * sy + si * ty;
                mz[k] = co * sz + si * tz;
                nx[k] = -si * sx + co * tx;
                ny[k] = -si * sy + co * ty;
                nz[k] = -si * sz + co * tz;
            }
            for (int c = c0; c <= c1; c++) {
                float py = oy + c - f.ay[i];
                for (int b = b0; b <= b1; b++) {
                    float pz = oz + b - f.az[i];
                    for (int a = a0; a <= a1; a++) {
                        float px = ox + a - f.ax[i];
                        float t = GridGenerator.clamp01((px * dx + py * dy + pz * dz) / l2);
                        float qx = px - dx * t;
                        float qy = py - dy * t;
                        float qz = pz - dz * t;
                        float d = (float) Math.sqrt(qx * qx + qy * qy + qz * qz);
                        float r = f.ra[i] + (f.rb[i] - f.ra[i]) * t;
                        float zone = d - r;
                        float reach = 1.6f * r + 3f;
                        if (zone < 0f || zone > reach) {
                            continue;
                        }
                        boolean open = false;
                        if (zone < 1f + 0.1f * r) {
                            int quad = (qx * sx + qy * sy + qz * sz > 0f ? 1 : 0) + (qx * tx + qy * ty + qz * tz > 0f ? 2 : 0);
                            int band = (int) (t * len / (2f * r + 4f));
                            open = (GridGenerator.mix(h, quad, band) & 0xFF) < 140;
                        }
                        if (!open) {
                            float w = (0.6f + 0.04f * r) * (1f - zone / reach);
                            for (int k = 0; k < planes; k++) {
                                if (qx * mx[k] + qy * my[k] + qz * mz[k] > 0f
                                        && Math.abs(qx * nx[k] + qy * ny[k] + qz * nz[k]) < w) {
                                    open = true;
                                    break;
                                }
                            }
                        }
                        if (open) {
                            int idx = (c * n + b) * n + a;
                            if (isEarth(out[idx])) {
                                out[idx] = VoxelType.AIR.id();
                            }
                        }
                    }
                }
            }
        }

        private static boolean isEarth(byte id) {
            return id == VoxelType.STONE.id() || id == VoxelType.SHALE.id() || id == VoxelType.RUBBLE.id()
                    || id == VoxelType.DIRT.id() || id == VoxelType.GRASS.id();
        }
    }
}
