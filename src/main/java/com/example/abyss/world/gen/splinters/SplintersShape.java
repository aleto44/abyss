package com.example.abyss.world.gen.splinters;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.roots.HollowTree;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The top of the Splinters' stone as the forest's roots left it: the Cloud Floor's floor. Both
 * {@link SplintersGenerator} and the Cloud Floor's generator draw it, since the hills rise
 * far above the layer boundary and the cracks between slabs go below it.
 * <ol>
 *   <li>The roots' heave: a mound over each giant tree ({@link RootedForest#surfaceBase}),
 *       and along every root on the surface the stone lifted into slabs leaning on it, broken
 *       and cracked ({@link RootedForest#heave}).</li>
 *   <li>Broken into slabs: the heaved stone cracked into plates ~{@value #PLATE} across, each
 *       pushed up or down and tilted its own way, more the more it was heaved; so the
 *       hills are stepped with cliffs, and the flat land between them hardly broken.</li>
 *   <li>Cracks open between the plates, deeper on the hills, and between the roots' slabs.</li>
 *   <li>Settled over ages: rubble fills the cracks halfway and lies in slopes under each cliff,
 *       grassed over (rain falls here all the time).</li>
 * </ol>
 * Not thread-safe: {@link #ground} leaves its results in fields. One per generator.
 */
public final class SplintersShape {

    public static final int PLATE = 72;
    /** Summits higher than this are above the cloud: bright, grassy. */
    static final int ABOVE_CLOUD = com.example.abyss.world.gen.cloud.CloudFloorGenerator.DECK_TOP;

    private final RootedForest forest;
    private final int seed;
    private final FastNoiseLite crag;
    private final FastNoiseLite patch;
    private final FastNoiseLite strata;
    private final HollowTree hollow;
    /** The lowest a gorge's floor goes: deep into the Splinters' stone, still far above the forest. */
    private static final float GORGE_FLOOR = RootedForest.CEILING + 110f;
    /** Rips stop this far above the forest's ceiling: the forest stays hidden but for the tunnels. */
    private static final float RIP_FLOOR = RootedForest.CEILING + 70f;
    private final FastNoiseLite rip;
    private final FastNoiseLite ripMask;
    private final FastNoiseLite torn;
    /** Gorges cut the land between the mountain's foot and the hall's wall. */
    private static final float GORGE_IN = RootedForest.MOUNTAIN_RADIUS + 100f;
    private static final float GORGE_OUT = com.example.abyss.world.gen.cloud.CloudFloorGenerator.WALL_RADIUS - 200f;
    private final FastNoiseLite gorgeLine;
    private final FastNoiseLite gorgeWide;
    private final FastNoiseLite gorgeMask;
    private final FastNoiseLite gorgeDeep;

    /** Results of the last {@link #ground} call: top of the rock, top of the rubble over it, uplift. */
    public float rock;
    public float top;
    public float lift;
    private final float[] heave = new float[2];
    private final float[] spire = new float[4];
    private final float[] ledgeAt = new float[4];

    /** The stone broken along its joints, its blocks over the great roots heaved up; null while building it. */
    private final Joints joints;
    private final float[] tmp = new float[3];

    public SplintersShape(long seed) {
        this(seed, true);
    }

    /** With {@code jointed} false, the land as it was before the great roots heaved its blocks. */
    SplintersShape(long seed, boolean jointed) {
        forest = RootedForest.forSeed(seed);
        this.seed = (int) (seed ^ 0x5B21L);
        crag = GridGenerator.noise(seed ^ 0x5B22L, 1f / 95f, 2);
        patch = GridGenerator.noise(seed ^ 0x5B23L, 1f / 30f, 2);
        strata = GridGenerator.noise(seed ^ 0x5B24L, 1f / 160f, 1);
        hollow = new HollowTree(seed);
        gorgeLine = GridGenerator.noise(seed ^ 0x5B30L, 1f / 650f, 1);
        gorgeWide = GridGenerator.noise(seed ^ 0x5B31L, 1f / 160f, 1);
        gorgeMask = GridGenerator.noise(seed ^ 0x5B32L, 1f / 900f, 1);
        gorgeDeep = GridGenerator.noise(seed ^ 0x5B33L, 1f / 220f, 1);
        rip = GridGenerator.noise(seed ^ 0x5B40L, 1f / 170f, 2);
        ripMask = GridGenerator.noise(seed ^ 0x5B41L, 1f / 520f, 1);
        torn = GridGenerator.noise(seed ^ 0x5B42L, 1f / 120f, 1);
        joints = jointed ? Joints.forSeed(seed) : null;
    }

    public Joints joints() {
        return joints;
    }

    /** What heaved block m of the {@link Joints} is at (x, y, z), or null. */
    public VoxelType jointBlock(int m, int x, int y, int z, int stride) {
        return joints.block(m, x, y, z, stride, this, tmp);
    }

    /**
     * How deep a gorge cuts the land at (x, z), or 0: where the roots split the stone wide open
     * and the rain carried the broken rock away, a cleft 50–150 across and 260–460 deep with
     * walls nearly sheer, winding across the land in long lines; none near the Hollow or the
     * wall. The roots, which grew across before it opened, bridge it.
     */
    public float gorge(int x, int z, float r) {
        if (r < GORGE_IN || r > GORGE_OUT) {
            return 0f;
        }
        float m = gorgeMask.GetNoise(x, z);
        if (m < -0.4f) {
            return 0f;
        }
        float w = 0.14f + 0.06f * gorgeWide.GetNoise(x, z);
        float c = Math.abs(gorgeLine.GetNoise(x, z));
        if (c >= w) {
            return 0f;
        }
        float q = c / w;
        float fade = GridGenerator.smoothstep(-0.4f, -0.2f, m) * GridGenerator.smoothstep(GORGE_IN, GORGE_IN + 150f, r)
                * GridGenerator.smoothstep(GORGE_OUT, GORGE_OUT - 150f, r);
        float q3 = q * q * q;
        return (380f + 300f * (0.5f + 0.5f * gorgeDeep.GetNoise(x, z))) * fade * (1f - q3 * q3);
    }

    public RootedForest forest() {
        return forest;
    }

    /** The dead tree the shaft runs through. */
    public HollowTree hollow() {
        return hollow;
    }

    /**
     * The surface at (x, z) into {@link #rock}, {@link #top} and {@link #lift}. Returns false
     * inside the hollow tree's stump, where there is none.
     */
    public boolean ground(int x, int z) {
        float r = (float) Math.sqrt((float) x * x + (float) z * z);
        if (r < HollowTree.INNER + 14f) {
            return false;
        }
        float base = forest.surfaceBase(x, z);
        float up = base - RootedForest.GROUND;
        forest.heave(x, z, base, heave);
        float h = up + heave[0];
        float c = 1f - Math.abs(crag.GetNoise(x, z));
        h += c * c * 0.06f * up;
        // The spires the roots levered up, standing on it.
        forest.spires().sample(x, z, spire);
        float bent = h;
        h += spire[0];
        // The cloud deck is above: the highest summits round off under it.
        float hy = RootedForest.GROUND + h;
        float roof = com.example.abyss.world.gen.cloud.CloudFloorGenerator.DECK_BASE - 120f;
        if (hy > roof) {
            hy = roof + 60f * (float) Math.tanh((hy - roof) / 60f);
        }
        // The stone's layers: bent up with the land, tilted with a spire.
        // Inside a spire its own: level through a pillar, along a slab's face.
        lift = spire[3] > 0.5f ? spire[1] : Math.min(bent, hy - RootedForest.GROUND);
        float stress = GridGenerator.clamp01(up / 240f);

        // The two nearest plate centres.
        int ix = Math.floorDiv(x, PLATE);
        int iz = Math.floorDiv(z, PLATE);
        float f1 = Float.MAX_VALUE;
        float f2 = Float.MAX_VALUE;
        int h1 = 0;
        int h2 = 0;
        float c1x = 0;
        float c1z = 0;
        float c2x = 0;
        float c2z = 0;
        for (int dk = -1; dk <= 1; dk++) {
            for (int di = -1; di <= 1; di++) {
                int hh = GridGenerator.mix(seed, ix + di, iz + dk);
                float px = (ix + di + 0.1f + 0.8f * GridGenerator.unit(hh, 0)) * PLATE;
                float pz = (iz + dk + 0.1f + 0.8f * GridGenerator.unit(hh, 10)) * PLATE;
                float d = (float) Math.hypot(px - x, pz - z);
                if (d < f1) {
                    f2 = f1;
                    h2 = h1;
                    c2x = c1x;
                    c2z = c1z;
                    f1 = d;
                    h1 = hh;
                    c1x = px;
                    c1z = pz;
                } else if (d < f2) {
                    f2 = d;
                    h2 = hh;
                    c2x = px;
                    c2z = pz;
                }
            }
        }
        float s1 = hy + plate(h1, stress, x - c1x, z - c1z);
        float s2 = hy + plate(h2, stress, x - c2x, z - c2z);
        float e = f2 - f1;
        rock = s1;
        top = s1;
        float w = 8f * (stress - 0.12f);
        if (e < w) {
            float depth = (1f - e / w) * (5f + 50f * stress);
            rock = s1 - depth;
            top = rock + 0.5f * depth;
        }
        if (s2 > s1) {
            float apron = s1 + (s2 - s1) * 0.55f - 0.4f * e;
            if (apron > top) {
                top = apron;
            }
        }
        if (heave[1] > 0f && s1 - heave[1] < rock) {
            // A crack between the slabs the roots broke, part filled.
            rock = s1 - heave[1];
            top = rock + 0.3f * heave[1];
        }
        if (joints != null) {
            int m = joints.at(x, z);
            if (m >= 0) {
                // The hollow a heaved block left, half filled with what broke off it.
                float floor = joints.hollowFloor(m, x, z);
                if (floor < rock) {
                    float was = rock;
                    rock = floor;
                    top = floor + (0.3f + 0.15f * crag.GetNoise(x * 3f, z * 3f)) * (was - floor);
                }
            }
        }
        float g = gorge(x, z, r);
        if (g > 0f && s1 - g < rock) {
            // Deep into the stone, never near the forest under it.
            rock = Math.max(s1 - g, GORGE_FLOOR + 12f * gorgeDeep.GetNoise(x + 300f, z));
            top = rock + Math.min(8f, 0.05f * g);
        }
        return true;
    }

    /** How far a plate is pushed up or down and tilted, at (dx, dz) from its centre. */
    private static float plate(int h, float stress, float dx, float dz) {
        float shove = (GridGenerator.unit(h, 20) - 0.5f) * 2f * (4f + 0.09f * stress * 240f);
        float tx = (GridGenerator.unit(GridGenerator.mix(h, 1), 0) - 0.5f) * 0.56f;
        float tz = (GridGenerator.unit(GridGenerator.mix(h, 1), 10) - 0.5f) * 0.56f;
        return stress * (shove + tx * dx + tz * dz);
    }

    /**
     * The block at height y in a column whose surface {@link #ground} gave (rock, top, lift),
     * or null above it.
     */
    public VoxelType material(int x, int y, int z, float rock, float top, float lift, int stride) {
        if (y > top) {
            return null;
        }
        float below = top - y;
        float skin = Math.max(1f, stride);
        if (y < rock - 6f && ripped(x, y, z)) {
            return VoxelType.AIR;
        }
        if (y > rock) {
            // Rubble, settled and grassed over.
            if (below < skin) {
                return VoxelType.GRASS;
            }
            return below < 3f && stride <= 2 ? VoxelType.DIRT : VoxelType.RUBBLE;
        }
        if (top - rock < 0.5f && below < Math.max(3f, stride)) {
            float p = patch.GetNoise(x, z);
            boolean green = p > 0.2f && (y < RootedForest.GROUND + 330 || y > ABOVE_CLOUD);
            if (!green && p > -0.35f && y > RootedForest.GROUND + 40) {
                // A spire's ledges hold soil, and grass on them.
                forest.spires().sample(x, z, ledgeAt);
                green = ledgeAt[2] > 0.5f;
            }
            if (green && below < skin) {
                return VoxelType.GRASS;
            }
            if (green && below < 3f && stride <= 2) {
                return VoxelType.DIRT;
            }
        }
        return stone(x, y, z, lift);
    }

    /**
     * Whether the stone at (x, y, z) has been torn open: the roots ripped the whole thickness of
     * the stone apart, in fissures running steeply down through it (sheets where a 3D noise,
     * stretched upright, crosses zero) and in torn-out chambers where they meet; more in some
     * places than others. Never within {@link #RIP_FLOOR} of the forest under it, nor round the
     * Hollow's root.
     */
    public boolean ripped(int x, int y, int z) {
        float r2 = (float) x * x + (float) z * z;
        if (y < RIP_FLOOR || r2 < 420f * 420f || r2 > 3300f * 3300f) {
            return false;
        }
        float m = 0.5f + 0.5f * ripMask.GetNoise(x, z);
        // Thinning out to nothing just above the floor.
        float near = GridGenerator.smoothstep(RIP_FLOOR, RIP_FLOOR + 60f, y);
        float w = (0.025f + 0.12f * m * m) * near;
        float n = rip.GetNoise(x, y * 0.4f, z);
        if (Math.abs(n) < w) {
            return true;
        }
        return m > 0.45f && torn.GetNoise(x, y * 0.7f, z) > 0.78f - 0.25f * (m - 0.45f) * near
                && Math.abs(n) < 0.25f;
    }

    /**
     * The stone itself, in layers bent up by the heave: the bands follow the uplift at the top
     * and lie flat deep down.
     */
    public VoxelType stone(int x, int y, int z, float lift) {
        float bend = GridGenerator.smoothstep(RootedForest.CEILING + 50f, RootedForest.GROUND, y);
        float s = y - lift * bend + 3f * strata.GetNoise(x, z);
        int f = (int) Math.floor(s);
        // Thick beds of stone between bands of shale, each bed parted by a thin seam.
        return Math.floorMod(f, 43) < 8 || Math.floorMod(f, 43) == 25 ? VoxelType.SHALE : VoxelType.STONE;
    }

    /**
     * Boulders lying where the slabs broke, more on the hills: one per {@value #BOULDER} cell
     * at most, half sunk in the ground.
     */
    public void boulders(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        int last = (n - 1) * stride;
        int i0 = Math.floorDiv(ox - 12, BOULDER);
        int i1 = Math.floorDiv(ox + last + 12, BOULDER);
        int k0 = Math.floorDiv(oz - 12, BOULDER);
        int k1 = Math.floorDiv(oz + last + 12, BOULDER);
        float y0 = oy + fromRow * stride - 12;
        float y1 = oy + (toRow - 1) * stride + 12;
        for (int k = k0; k <= k1; k++) {
            for (int i = i0; i <= i1; i++) {
                int h = GridGenerator.mix(seed ^ 0xB0, i, k);
                if (GridGenerator.unit(h, 0) >= 0.45f) {
                    continue;
                }
                int x = (int) ((i + 0.1f + 0.8f * GridGenerator.unit(h, 10)) * BOULDER);
                int z = (int) ((k + 0.1f + 0.8f * GridGenerator.unit(h, 20)) * BOULDER);
                if (!ground(x, z)) {
                    continue;
                }
                float stress = GridGenerator.clamp01((top - RootedForest.GROUND) / 240f);
                float r = 1.5f + 7.5f * stress * GridGenerator.unit(GridGenerator.mix(h, 1), 0);
                if (r < 0.5f * stride || top < y0 || top > y1) {
                    continue;
                }
                GridGenerator.ball(out, ox, oy, oz, stride, n, fromRow, toRow, x, top + 0.2f * r, z, r, 0.8f,
                        stone(x, (int) top, z, lift), 0);
            }
        }
    }

    static final int BOULDER = 34;
}
