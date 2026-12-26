package com.example.abyss.world.gen.dome;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.roots.BrokenEnd;
import com.example.abyss.world.voxel.VoxelType;

import java.util.List;

import static com.example.abyss.world.gen.GridGenerator.clamp01;
import static com.example.abyss.world.gen.GridGenerator.mix;
import static com.example.abyss.world.gen.GridGenerator.noise;
import static com.example.abyss.world.gen.GridGenerator.smoothstep;
import static com.example.abyss.world.gen.GridGenerator.unit;

/**
 * What lies at the bottom of Oceania's sea. A forest hangs over it upside down, so what is down there is what has come off that forest since the core sank away, and it lies
 * in rings:
 * <ol>
 *   <li><b>Round the whirlpool</b> the water runs too fast for anything to stay: bare rock, with grooves worn into it that curve in to the Drain.</li>
 *   <li><b>The mother tree's crown</b>: the first tree of the forest ({@link com.example.abyss.world.gen.roots.HollowTree}) broke off under the canopy, and all that hung
 *       below the break came down here. It lies on its side at the edge of the bare rock, half sunk into the bed: a hollow trunk some {@value #CROWN_LONG} blocks long, its
 *       torn end open towards the whirlpool, holes rotted into its sides, and the stumps of its limbs standing up out of the brine into the clear water. It is dark in there.</li>
 *   <li><b>Under the living forest</b>: leaves, for as long as there has been a forest, gone to deep black mud in long drifts, with fallen trees criss-cross and half
 *       buried in it, in heaps where many fell. Here and there a grove stands upright: trees that came down with so much rock in their roots that they sank feet first.</li>
 *   <li><b>Beyond the forest's edge</b> nothing falls but stones from the wall: pale sand and boulders.</li>
 * </ol>
 * All that is in the brine is as it was the day it sank, bark and leaves and all, with salt grown over it, for nothing lives there to eat it. What has soaked up fresh water
 * enough to sink, but not enough to sink into the brine, hangs on the brine's surface: a second floor of timber half way down. What stands up out of the brine rots like any
 * wood, and mussels sit on it along the line.
 * <p>
 * {@link Islands} are the giants that fell crown first and still stand on their heads.
 * <p>
 * All of it is a formula of the seed, worked out where it is asked for.
 */
final class SeaBed {

    /** Out to here the rock is bare, and from here it is all mud. */
    static final float BARE = 430f;
    private static final float MUD = 760f;
    /** From here the mud thins out, and from here there is none. */
    private static final float EDGE = 3700f;
    private static final float PALE = 4350f;
    /** The crown: how far out its torn end is, how long it is, how thick at either end, and how thick its wall. */
    static final float CROWN_FROM = 400f;
    static final float CROWN_LONG = 560f;
    private static final float CROWN_THICK = 205f;
    private static final float CROWN_THIN = 120f;
    private static final float CROWN_WALL = 34f;
    /** How deep the deepest of its broken end goes back. */
    private static final float TORN = 170f;
    private static final int LIMBS = 9;
    /** One chance for a fallen tree for each square so wide. */
    private static final int CELL = 230;
    private static final int GROVE = 1150;
    private static final int HANGS = 120;
    private static final int BOULDERS = 150;

    /** What a length of wood is of. */
    private enum Of {TRUNK, BROKEN, LEAF, STONE, SOIL}

    private final int seed;
    private final FastNoiseLite drifts;
    private final FastNoiseLite heaps;
    private final FastNoiseLite patch;
    private final FastNoiseLite rot;
    private final float crownX;
    private final float crownZ;
    private final float crownAngle;
    private final float[][] limbs = new float[LIMBS][];
    private final float floor;

    // The grid being filled.
    private byte[] out;
    private int ox;
    private int oy;
    private int oz;
    private int stride;
    private int n;
    private int from;
    private int to;

    /** @param seed the one the rafts and the islands are placed with */
    SeaBed(int seed) {
        this.seed = seed;
        drifts = noise(seed ^ 0x5EAB1, 1f, 2);
        heaps = noise(seed ^ 0x5EAB2, 1f / 620f, 2);
        patch = noise(seed ^ 0x5EAB3, 1f / 13f, 2);
        rot = noise(seed ^ 0x5EAB4, 1f / 46f, 2);
        crownAngle = crown(seed);
        crownX = (float) Math.cos(crownAngle);
        crownZ = (float) Math.sin(crownAngle);
        floor = DomeGenerator.BOTTOM + 16;
        for (int i = 0; i < LIMBS; i++) {
            int h = mix(seed, i, 0xC40);
            float s = CROWN_LONG * (0.42f + 0.56f * (i + 0.6f * unit(h, 0)) / LIMBS);
            // Up and to both sides, all leaning on towards where its top was.
            float turn = (i % 2 == 0 ? 1 : -1) * (0.15f + 1.15f * unit(h, 10));
            float lean = 0.35f + 0.55f * unit(h, 20);
            int h2 = mix(h, 1);
            limbs[i] = new float[]{s, turn, lean, 250f + 260f * unit(h2, 0), 21f + 17f * unit(h2, 10), h2};
        }
    }

    /** In which direction from the whirlpool the crown lies: where there is the most room for it between the islands. */
    static float crown(int seed) {
        float best = 0;
        float most = -1;
        for (int i = 0; i < 24; i++) {
            float a = 6.2832f * (i + unit(mix(seed, 0xC40), 0)) / 24;
            float off = Islands.off(seed, (float) Math.cos(a) * 850, (float) Math.sin(a) * 850);
            if (off > most) {
                most = off;
                best = a;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ the ground

    /** How much higher the bed is there than it would be without all that has come to lie on it. */
    float heave(float x, float z, float r) {
        if (r > PALE + 200) {
            return 0;
        }
        float up = 0;
        if (r > 205 && r < MUD) {
            // Grooves, which the water wore as it runs: in, and round with the whirlpool.
            float a = (float) Math.atan2(z, x) + 1.5f * (float) Math.log(r);
            float w = (float) Math.sin(17 * a + 2.4f * drifts.GetNoise(x / 210, z / 210));
            float on = smoothstep(205, 250, r) * (1 - smoothstep(BARE, MUD, r));
            up -= 5.5f * on * Math.max(0, w) * Math.max(0, w);
        }
        float mud = mud(x, z, r);
        if (mud > 0) {
            // Long drifts across the way the tide runs, wandering.
            float bend = drifts.GetNoise(x / 700 + 50, z / 700);
            float a = bend * 2.4f;
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            float ridge = drifts.GetNoise((x * c + z * s) / 95, (-x * s + z * c) / 420);
            up += mud * (5f + 11f * ridge);
        }
        return up;
    }

    /** From 0 to 1, how much of the ground there is leaf mud. */
    private float mud(float x, float z, float r) {
        if (r < BARE || r > PALE) {
            return 0;
        }
        return smoothstep(BARE, MUD, r) * (1 - smoothstep(EDGE, PALE, r + 260 * drifts.GetNoise(x / 480, z / 480 + 90)));
    }

    /** What the ground is of, {@code deep} blocks under its surface; {@code brine} if that is under the brine; null for what it is by the shore. */
    VoxelType ground(float x, float z, float r, float deep, float skin, boolean brine) {
        if (r > PALE + 260) {
            return null;
        }
        float mud = mud(x, z, r);
        float spot = patch.GetNoise(x, z);
        if (mud > 0.5f + 0.22f * spot) {
            if (deep < skin && brine && spot > 0.42f) {
                return VoxelType.SALT;
            }
            return deep < Math.max(9f, 2 * skin) ? VoxelType.MUD : null;
        }
        if (r < MUD) {
            return deep < skin && spot > 0.5f ? VoxelType.SALT : VoxelType.BASALT;
        }
        return null;
    }

    // ------------------------------------------------------------------ the mother tree's crown

    /** Whether anything of the crown's trunk could be there. */
    boolean nearCrown(float x, float y, float z) {
        if (y > floor + 330) {
            return false;
        }
        float s = x * crownX + z * crownZ - CROWN_FROM;
        return s > -5 && s < CROWN_LONG + 90 && Math.abs(-x * crownZ + z * crownX) < CROWN_THICK + 30;
    }

    /** What the crown's trunk is there; null where it isn't, and in the hollow. The ground in it is as anywhere. */
    VoxelType crown(float x, float y, float z, float halo, int stride) {
        float s = x * crownX + z * crownZ - CROWN_FROM;
        float t = clamp01(s / CROWN_LONG);
        float thick = CROWN_THICK + (CROWN_THIN - CROWN_THICK) * t * t;
        float axis = floor + 0.52f * thick;
        float side = -x * crownZ + z * crownX - 26f * (float) Math.sin(s / 170f);
        float up = y - axis;
        float q = (float) Math.sqrt(side * side + up * up);
        if (q > thick + 14 || q < thick - CROWN_WALL - 26) {
            // Where it forked, further up, it is wood right through but for what has rotted out.
            if (q > thick || s < CROWN_LONG - 70) {
                return null;
            }
        }
        float a = (float) Math.atan2(side, up);
        // The strands it grew from, and how it has rotted from inside.
        float strands = 7f * (float) Math.abs(Math.sin(9f * a + 1.4f * (float) Math.sin(s / 95f))) + 4f * patch.GetNoise(s * 0.2f, 40 * a);
        float outer = thick - 7 + strands;
        float inner = thick - CROWN_WALL + 15f * rot.GetNoise(s, 60 * a, 7);
        if (s > CROWN_LONG - 70) {
            inner *= 1 - smoothstep(CROWN_LONG - 70, CROWN_LONG - 15, s);
        }
        if (q > outer || q < inner) {
            return null;
        }
        // Torn off, in slats: one side of it held longest.
        float torn = TORN * (1 - BrokenEnd.height(seed ^ 0x70B, a, 120));
        float deep = (q - inner) / Math.max(1, outer - inner);
        if (s < torn + 26 * deep * unit(mix(seed, (int) Math.floor(a * thick / 3)), 0)) {
            return null;
        }
        float end = CROWN_LONG + 60 * BrokenEnd.height(seed ^ 0x70C, a, 60) - 0.2f * q;
        if (s > end) {
            return null;
        }
        // Holes rotted through, and cracks along the grain.
        float hole = rot.GetNoise(s * 0.62f, thick * a * 0.75f, 90);
        if (hole > 0.44f && s < CROWN_LONG - 90 || stride <= 4 && BrokenEnd.crack(seed ^ 0x70D, a * thick, s, 0.045f)) {
            return null;
        }
        float depth = Math.min(outer - q, q - inner);
        float skin = Math.clamp(stride, 1.6f, 7f);
        if (outer - q < skin) {
            return crust(x, y, z, halo, up > 0.35f * thick) ;
        }
        float soft = stride > 4 ? skin : Math.min(skin, 3f);
        if (q - inner < soft || hole > 0.34f && depth < 3 * soft) {
            return patch.GetNoise(x, y, z) > 0.34f && y < halo ? VoxelType.SALT : VoxelType.ROTWOOD;
        }
        return VoxelType.DEADWOOD;
    }

    /** What is on the outside of old wood down there: in the brine its bark, with salt on it; over that what grows on wood under water. */
    private VoxelType crust(float x, float y, float z, float halo, boolean top) {
        float p = patch.GetNoise(x, y, z);
        if (Math.abs(y - halo) < 2.5f) {
            return p > -0.45f ? VoxelType.SHELL : VoxelType.DEADWOOD;
        }
        if (y < halo) {
            return p > (top ? 0.02f : 0.38f) ? VoxelType.SALT : VoxelType.BARK;
        }
        return p > 0.38f ? VoxelType.FUNGUS : p > 0.05f && top ? VoxelType.MOSS : VoxelType.DEADWOOD;
    }

    // ------------------------------------------------------------------ all that lies on it

    /** How high the ground is, for what is put down on it. */
    interface Ground {
        float at(float x, float z);
    }

    private float halo;

    void stamp(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, Ground ground) {
        this.out = out;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.stride = stride;
        this.n = n;
        from = fromRow;
        to = toRow;
        halo = DomeGenerator.HALOCLINE;
        float y0 = oy + fromRow * stride;
        float y1 = oy + (toRow - 1) * stride;
        if (y0 > DomeGenerator.SEA + 12 || y1 < DomeGenerator.BOTTOM - 20) {
            return;
        }
        islands(ground);
        limbs();
        if (y1 > DomeGenerator.HALOCLINE - 24 && y0 < DomeGenerator.HALOCLINE + 24) {
            hanging();
        }
        if (y0 < DomeGenerator.BOTTOM + 330) {
            groves(ground);
        }
        if (y0 < DomeGenerator.BOTTOM + 170) {
            fallen(ground);
        }
        boulders(ground);
    }

    /** Whether a box reaches into the grid. */
    private boolean meets(float x0, float y0, float z0, float x1, float y1, float z1) {
        int last = (n - 1) * stride;
        return x1 >= ox - stride && x0 <= ox + last + stride && z1 >= oz - stride && z0 <= oz + last + stride
                && y1 >= oy + (from - 1) * stride && y0 <= oy + to * stride;
    }

    private boolean meets(float x, float z, float reach) {
        int last = (n - 1) * stride;
        return x + reach >= ox && x - reach <= ox + last && z + reach >= oz && z - reach <= oz + last;
    }

    /** A tapered length of wood, or a ball where both ends are one. */
    private void rod(float ax, float ay, float az, float ra, float bx, float by, float bz, float rb, Of of) {
        // From afar what is near a voxel thick is drawn as one, or most of it would fall between the grid's points; and what is much thinner isn't drawn: it would be a beam.
        if (stride > 4 && Math.max(ra, rb) < (stride > 8 ? 0.3f : 0.24f) * stride) {
            return;
        }
        float least = stride > 1 ? 0.55f * stride : 0;
        ra = Math.max(ra, least);
        rb = Math.max(rb, least);
        float wide = Math.max(ra, rb);
        float loX = Math.min(ax, bx) - wide;
        float loY = Math.min(ay, by) - wide;
        float loZ = Math.min(az, bz) - wide;
        float hiX = Math.max(ax, bx) + wide;
        float hiY = Math.max(ay, by) + wide;
        float hiZ = Math.max(az, bz) + wide;
        if (!meets(loX, loY, loZ, hiX, hiY, hiZ)) {
            return;
        }
        int a0 = Math.max(0, (int) Math.ceil((loX - ox) / stride));
        int a1 = Math.min(n - 1, (int) Math.floor((hiX - ox) / stride));
        int b0 = Math.max(0, (int) Math.ceil((loZ - oz) / stride));
        int b1 = Math.min(n - 1, (int) Math.floor((hiZ - oz) / stride));
        int c0 = Math.max(from, (int) Math.ceil((loY - oy) / stride));
        int c1 = Math.min(to - 1, (int) Math.floor((hiY - oy) / stride));
        float dx = bx - ax;
        float dy = by - ay;
        float dz = bz - az;
        float l2 = Math.max(1e-6f, dx * dx + dy * dy + dz * dz);
        for (int c = c0; c <= c1; c++) {
            float y = oy + c * stride;
            for (int b = b0; b <= b1; b++) {
                float z = oz + b * stride;
                for (int a = a0; a <= a1; a++) {
                    float x = ox + a * stride;
                    float t = clamp01(((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / l2);
                    float px = x - ax - dx * t;
                    float py = y - ay - dy * t;
                    float pz = z - az - dz * t;
                    float r = ra + (rb - ra) * t;
                    float d2 = px * px + py * py + pz * pz;
                    if (d2 > r * r) {
                        continue;
                    }
                    int i = (c * n + b) * n + a;
                    byte cur = out[i];
                    if (cur != VoxelType.AIR.id() && !VoxelType.isWater(cur) && cur != VoxelType.BRINE.id()) {
                        continue;
                    }
                    float in = r - (float) Math.sqrt(d2);
                    out[i] = made(of, x, y, z, in, py > 0.45f * r, r).id();
                }
            }
        }
    }

    private VoxelType made(Of of, float x, float y, float z, float in, boolean top, float r) {
        return switch (of) {
            case TRUNK -> in < Math.max(1.5f, stride) ? crust(x, y, z, halo, top) : VoxelType.WOOD;
            case BROKEN -> VoxelType.ROTWOOD;
            case LEAF -> patch.GetNoise(x, y, z) > 0.3f && y < halo ? VoxelType.SALT : VoxelType.LEAVES;
            case STONE -> y > halo && patch.GetNoise(x, y, z) > 0.2f && top ? VoxelType.MOSS : VoxelType.STONE;
            case SOIL -> patch.GetNoise(x, y, z) > 0.35f ? VoxelType.RUBBLE : VoxelType.DIRT;
        };
    }

    /**
     * A tree or a piece of one from its thick end to its thin one, bent a little: snapped limbs along it, splinters at its ends, and if it still has its crown, that.
     */
    private void tree(int h, float ax, float ay, float az, float bx, float by, float bz, float r, float thin, boolean crowned, boolean rooted) {
        float dx = bx - ax;
        float dy = by - ay;
        float dz = bz - az;
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float reach = r + 0.2f * l + 16;
        if (!meets(Math.min(ax, bx) - reach, Math.min(ay, by) - reach, Math.min(az, bz) - reach, Math.max(ax, bx) + reach, Math.max(ay, by) + reach, Math.max(az, bz) + reach)) {
            return;
        }
        dx /= l;
        dy /= l;
        dz /= l;
        // Two directions across it.
        float flat = Math.max(1e-3f, (float) Math.hypot(dx, dz));
        float ux = Math.abs(dy) > 0.95f ? 1 : -dz / flat;
        float uz = Math.abs(dy) > 0.95f ? 0 : dx / flat;
        float vx = dy * uz;
        float vy = dz * ux - dx * uz;
        float vz = -dy * ux;
        int parts = 5;
        float bow = 0.05f * l * (unit(h, 0) - 0.5f) * 2;
        float px = ax;
        float py = ay;
        float pz = az;
        float pr = r;
        for (int i = 1; i <= parts; i++) {
            float t = i / (float) parts;
            float b = bow * 4 * t * (1 - t) + 0.012f * l * (unit(mix(h, i), 0) - 0.5f);
            float qx = ax + dx * l * t + ux * b;
            float qy = ay + dy * l * t;
            float qz = az + dz * l * t + uz * b;
            float qr = r * (1 + (thin - 1) * t);
            rod(px, py, pz, pr, qx, qy, qz, qr, Of.TRUNK);
            int hl = mix(h, i, 77);
            for (int k = 0; k < 2; k++) {
                int hk = mix(hl, k);
                if (i < 2 || unit(hk, 0) > 0.75f) {
                    continue;
                }
                double turn = 6.2832 * unit(hk, 10);
                float c = (float) Math.cos(turn);
                float s = (float) Math.sin(turn);
                float on = 0.35f + 0.4f * unit(hk, 20);
                float ex = dx * on + (ux * c + vx * s) * (1 - on * 0.4f);
                float ey = dy * on + vy * s * (1 - on * 0.4f);
                float ez = dz * on + (uz * c + vz * s) * (1 - on * 0.4f);
                float far = qr * (2.2f + 5 * unit(mix(hk, 3), 0) * (crowned ? 1.6f : 1));
                float lr = qr * (0.24f + 0.16f * unit(mix(hk, 3), 10));
                float mx = qx + ex * far * 0.6f;
                float my = qy + ey * far * 0.6f;
                float mz = qz + ez * far * 0.6f;
                rod(qx, qy, qz, lr, mx, my, mz, lr * 0.75f, Of.TRUNK);
                float nx = mx + (ex + 0.4f * (unit(mix(hk, 4), 0) - 0.5f)) * far * 0.5f;
                float ny = my + (ey + 0.5f * (unit(mix(hk, 4), 10) - 0.4f)) * far * 0.5f;
                float nz = mz + (ez + 0.4f * (unit(mix(hk, 4), 20) - 0.5f)) * far * 0.5f;
                rod(mx, my, mz, lr * 0.75f, nx, ny, nz, lr * 0.4f, Of.TRUNK);
                if (crowned && i > 2) {
                    float leaf = qr * (1.1f + 1.3f * unit(mix(hk, 5), 0));
                    rod(nx, ny, nz, leaf, mx + (nx - mx) * 0.4f, my + (ny - my) * 0.4f, mz + (nz - mz) * 0.4f, leaf * 0.55f, Of.LEAF);
                }
            }
            px = qx;
            py = qy;
            pz = qz;
            pr = qr;
        }
        for (int i = 0; i < 9; i++) {
            int hi = mix(h, i, 0x5B1);
            double turn = 6.2832 * i / 9;
            float c = (float) Math.cos(turn) * 0.7f;
            float s = (float) Math.sin(turn) * 0.7f;
            if (!rooted && ay < DomeGenerator.SEA - 40) { // one that ends at the surface is an island's: its thick end isn't torn, it has its root plate on
                float far = r * (0.3f + 1.6f * unit(hi, 0) * unit(hi, 10));
                rod(ax + (ux * c + vx * s) * r, ay + vy * s * r, az + (uz * c + vz * s) * r, r * 0.24f,
                        ax + (ux * c + vx * s) * r - dx * far, ay + vy * s * r - dy * far, az + (uz * c + vz * s) * r - dz * far, r * 0.06f, Of.BROKEN);
            }
            if (!crowned) {
                float far = pr * (0.3f + 1.4f * unit(hi, 20) * unit(hi, 5));
                rod(px + (ux * c + vx * s) * pr, py + vy * s * pr, pz + (uz * c + vz * s) * pr, pr * 0.24f,
                        px + (ux * c + vx * s) * pr + dx * far, py + vy * s * pr + dy * far, pz + (uz * c + vz * s) * pr + dz * far, pr * 0.06f, Of.BROKEN);
            }
        }
        if (rooted) {
            for (int i = 0; i < 10; i++) {
                int hi = mix(h, i, 0x5B2);
                double turn = 6.2832 * (i + 0.7 * unit(hi, 0)) / 10;
                float c = (float) Math.cos(turn);
                float s = (float) Math.sin(turn);
                float far = r * (1.6f + 1.5f * unit(hi, 10));
                float back = 0.25f + 0.5f * unit(hi, 20);
                rod(ax, ay, az, r * 0.45f, ax + (ux * c + vx * s) * far - dx * far * back, ay + vy * s * far - dy * far * back, az + (uz * c + vz * s) * far - dz * far * back,
                        r * 0.13f, Of.TRUNK);
                if (i % 2 == 0) {
                    float out = far * 0.45f;
                    float b = r * (0.35f + 0.35f * unit(hi, 5));
                    float x = ax + (ux * c + vx * s) * out - dx * r * 0.3f;
                    float y = ay + vy * s * out - dy * r * 0.3f;
                    float z = az + (uz * c + vz * s) * out - dz * r * 0.3f;
                    rod(x, y, z, b, x, y, z, b, i % 4 == 0 ? Of.STONE : Of.SOIL);
                }
            }
        }
    }

    /** The crown's limbs, up out of the brine. */
    private void limbs() {
        if (!meets(crownX * (CROWN_FROM + CROWN_LONG * 0.7f), crownZ * (CROWN_FROM + CROWN_LONG * 0.7f), 780)) {
            return;
        }
        for (float[] l : limbs) {
            float s = l[0];
            float t = s / CROWN_LONG;
            float thick = CROWN_THICK + (CROWN_THIN - CROWN_THICK) * t * t;
            float side = 26f * (float) Math.sin(s / 170f) + (float) Math.sin(l[1]) * thick * 0.8f;
            float up = floor + 0.52f * thick + (float) Math.cos(l[1]) * thick * 0.8f;
            float x = crownX * (CROWN_FROM + s) - crownZ * side;
            float z = crownZ * (CROWN_FROM + s) + crownX * side;
            // On along the trunk, out to the side it is on, and up.
            float on = (float) Math.sin(l[2]);
            float out = (float) (Math.cos(l[2]) * Math.sin(l[1]));
            float rise = (float) (Math.cos(l[2]) * Math.cos(l[1])) + 0.25f;
            float bx = x + (crownX * on - crownZ * out) * l[3];
            float bz = z + (crownZ * on + crownX * out) * l[3];
            tree((int) l[5], x, up, z, bx, up + rise * l[3], bz, l[4], 0.45f, false, false);
        }
    }

    /** Fallen trees in the mud, thick where many fell. */
    private void fallen(Ground ground) {
        int reach = 290;
        int last = (n - 1) * stride;
        for (int k = Math.floorDiv(oz - reach, CELL); k <= Math.floorDiv(oz + last + reach, CELL); k++) {
            for (int i = Math.floorDiv(ox - reach, CELL); i <= Math.floorDiv(ox + last + reach, CELL); i++) {
                float mx = (i + 0.5f) * CELL;
                float mz = (k + 0.5f) * CELL;
                float r0 = (float) Math.hypot(mx, mz);
                if (r0 < BARE + 130 || r0 > PALE) {
                    continue;
                }
                float heap = heaps.GetNoise(mx, mz);
                float share = 0.52f + 0.9f * heap;
                int many = heap > 0.38f ? 4 : heap > 0.15f ? 2 : 1;
                for (int m = 0; m < many; m++) {
                    int h = mix(seed, i, k, 0xFA11 + m);
                    if (unit(h, 0) > share * (r0 > EDGE ? 0.4f : 1)) {
                        continue;
                    }
                    float x = (i + unit(h, 10)) * CELL;
                    float z = (k + unit(h, 20)) * CELL;
                    int h2 = mix(h, 1);
                    // Mostly the common ones, now and then a giant.
                    boolean giant = unit(h2, 0) > 0.93f;
                    float r = giant ? 19 + 9 * unit(h2, 10) : 4 + 9 * unit(h2, 10) * unit(h2, 5);
                    float half = giant ? 190 + 70 * unit(h2, 20) : 45 + 95 * unit(h2, 20);
                    if (!meets(x, z, half + 40 + 3 * r) || crowned(x, z, half)) {
                        continue;
                    }
                    double a = 6.2832 * unit(mix(h, 2), 0);
                    float c = (float) Math.cos(a) * half;
                    float s = (float) Math.sin(a) * half;
                    float lift = r * (0.15f + 0.4f * unit(mix(h, 2), 10)) + m * 9f;
                    // It leans on whatever lies there already.
                    float tip = m * 14f * (unit(mix(h, 2), 20) - 0.3f);
                    tree(h2, x - c, ground.at(x - c, z - s) + lift, z - s, x + c, ground.at(x + c, z + s) + lift * 0.6f + tip, z + s, r, 0.5f,
                            unit(mix(h, 3), 0) < 0.45f, unit(mix(h, 3), 10) < 0.35f);
                }
            }
        }
    }

    /** Whether something that long would lie in the mother tree's crown. */
    private boolean crowned(float x, float z, float half) {
        float s = x * crownX + z * crownZ - CROWN_FROM;
        return s > -half - 40 && s < CROWN_LONG + half * 0.5f + 40 && Math.abs(-x * crownZ + z * crownX) < CROWN_THICK + half * 0.6f + 30;
    }

    /** The drowned forest: groves that sank feet first and stand there, bare, with the rock yet in their roots. */
    private void groves(Ground ground) {
        int reach = 260;
        int last = (n - 1) * stride;
        for (int k = Math.floorDiv(oz - reach, GROVE); k <= Math.floorDiv(oz + last + reach, GROVE); k++) {
            for (int i = Math.floorDiv(ox - reach, GROVE); i <= Math.floorDiv(ox + last + reach, GROVE); i++) {
                float[] g = grove(i, k);
                if (g == null || !meets(g[0], g[1], 240)) {
                    continue;
                }
                int many = 13 + (int) (14 * g[2]);
                int h = mix(seed, i, k, 0x64);
                for (int t = 0; t < many; t++) {
                    int ht = mix(h, t);
                    double a = 2.39996 * t + 0.6 * unit(ht, 0);
                    float out = 185 * (float) Math.sqrt((t + 0.6f) / many);
                    float x = g[0] + (float) Math.cos(a) * out;
                    float z = g[1] + (float) Math.sin(a) * out;
                    float r = 3.5f + 5.5f * unit(ht, 10) * unit(ht, 20);
                    float high = 95 + 190 * unit(mix(ht, 1), 0);
                    float lean = 0.13f * high;
                    if (!meets(x, z, 0.3f * high + 30)) {
                        continue;
                    }
                    float y = ground.at(x, z) + 1.5f * r;
                    tree(ht, x, y, z, x + lean * (unit(mix(ht, 1), 10) - 0.5f) * 2, y + high, z + lean * (unit(mix(ht, 1), 20) - 0.5f) * 2, r, 0.35f, false, true);
                }
            }
        }
    }

    /** A grove of a square, x, z and how large; null if it has none. */
    private float[] grove(int i, int k) {
        int h = mix(seed, i, k, 0x64);
        float x = (i + 0.25f + 0.5f * unit(h, 10)) * GROVE;
        float z = (k + 0.25f + 0.5f * unit(h, 20)) * GROVE;
        float r = (float) Math.hypot(x, z);
        return unit(h, 0) > 0.42f || r < 1250 || r > EDGE || Islands.off(seed, x, z) < 420 ? null : new float[]{x, z, unit(mix(h, 1), 0)};
    }

    /** The nearest of the drowned groves to a place, x and z: for pictures. */
    float[] grove(float x, float z) {
        float[] best = null;
        for (int i = -4; i <= 4; i++) {
            for (int k = -4; k <= 4; k++) {
                float[] g = grove(i, k);
                if (g != null && (best == null || Math.hypot(g[0] - x, g[1] - z) < Math.hypot(best[0] - x, best[1] - z))) {
                    best = g;
                }
            }
        }
        return best;
    }

    /** What hangs on the brine: too heavy for the sea, too light for what is under it. In long fields, with nothing between them. */
    private void hanging() {
        int reach = 95;
        int last = (n - 1) * stride;
        for (int k = Math.floorDiv(oz - reach, HANGS); k <= Math.floorDiv(oz + last + reach, HANGS); k++) {
            for (int i = Math.floorDiv(ox - reach, HANGS); i <= Math.floorDiv(ox + last + reach, HANGS); i++) {
                int h = mix(seed, i, k, 0x4A6);
                float x = (i + unit(h, 10)) * HANGS;
                float z = (k + unit(h, 20)) * HANGS;
                if (!hangs(h, x, z)) {
                    continue;
                }
                int h2 = mix(h, 1);
                float r = 1.6f + 3.4f * unit(h2, 0) * unit(h2, 10);
                float half = 16 + 46 * unit(h2, 20);
                double a = 6.2832 * unit(mix(h, 2), 0);
                float c = (float) Math.cos(a) * half;
                float s = (float) Math.sin(a) * half;
                float y = DomeGenerator.HALOCLINE + 0.2f * r;
                float tip = 5 * (unit(mix(h, 2), 10) - 0.5f);
                tree(h2, x - c, y - tip, z - s, x + c, y + tip, z + s, r, 0.45f, false, unit(mix(h, 2), 20) < 0.2f);
            }
        }
    }

    private boolean hangs(int h, float x, float z) {
        float r0 = (float) Math.hypot(x, z);
        return r0 > 620 && r0 < 4700 && unit(h, 0) < 0.05f + 1.5f * drifts.GetNoise(x / 330, z / 900 + 30);
    }

    /** Where the most of it hangs, not too far out, x and z: for pictures. */
    float[] timber() {
        float[] best = {0, 0};
        int most = 0;
        for (int k = -18; k <= 18; k++) {
            for (int i = -18; i <= 18; i++) {
                int many = 0;
                for (int c = 0; c < 9; c++) {
                    int a = i + c % 3 - 1;
                    int b = k + c / 3 - 1;
                    int h = mix(seed, a, b, 0x4A6);
                    many += hangs(h, (a + unit(h, 10)) * HANGS, (b + unit(h, 20)) * HANGS) ? 1 : 0;
                }
                if (many > most) {
                    most = many;
                    best = new float[]{(i + 0.5f) * HANGS, (k + 0.5f) * HANGS};
                }
            }
        }
        return best;
    }

    /** Stones from the wall. */
    private void boulders(Ground ground) {
        int last = (n - 1) * stride;
        if (Math.hypot(Math.max(Math.abs(ox), Math.abs(ox + last)), Math.max(Math.abs(oz), Math.abs(oz + last))) < EDGE) {
            return;
        }
        for (int k = Math.floorDiv(oz - 40, BOULDERS); k <= Math.floorDiv(oz + last + 40, BOULDERS); k++) {
            for (int i = Math.floorDiv(ox - 40, BOULDERS); i <= Math.floorDiv(ox + last + 40, BOULDERS); i++) {
                int h = mix(seed, i, k, 0xB01);
                float x = (i + unit(h, 10)) * BOULDERS;
                float z = (k + unit(h, 20)) * BOULDERS;
                float r0 = (float) Math.hypot(x, z);
                if (r0 < EDGE + 300 || r0 > DomeGenerator.SEA_RADIUS - 330 || unit(h, 0) > 0.55f * smoothstep(EDGE, 5000, r0)) {
                    continue;
                }
                int h2 = mix(h, 1);
                float r = 3 + 13 * unit(h2, 0) * unit(h2, 10);
                if (!meets(x, z, 2.6f * r)) {
                    continue;
                }
                float y = ground.at(x, z);
                for (int m = 0; m < 3; m++) { // no stone is round
                    int hm = mix(h2, m);
                    float b = r * (1 - 0.25f * m) * (0.7f + 0.3f * unit(hm, 0));
                    rod(x + r * (unit(hm, 10) - 0.5f), y + 0.25f * r * unit(hm, 20), z + r * (unit(hm, 5) - 0.5f), b,
                            x + 1.6f * r * (unit(hm, 15) - 0.5f), y + 0.3f * r, z + 1.6f * r * (unit(mix(hm, 1), 0) - 0.5f), 0.6f * b, Of.STONE);
                }
            }
        }
    }

    // ------------------------------------------------------------------ the islands

    private void islands(Ground ground) {
        for (Islands.Island i : Islands.of(seed)) {
            if (!meets(i.x() + i.leanX() / 2, i.z() + i.leanZ() / 2, 330)) {
                continue;
            }
            plate(i);
            float fx = i.x() + i.leanX();
            float fz = i.z() + i.leanZ();
            float foot = ground.at(fx, fz);
            float r = 0.5f * i.radius();
            // The trunk, thick end up. It has gone into the bed as far as its crown did, and what came down after it lies about it.
            tree(i.hash(), i.x(), i.top() - Math.max(10, r - 2), i.z(), fx, foot - 12, fz, r, 0.62f, true, false);
            for (int k = 0; k < 11; k++) {
                int h = mix(i.hash(), k, 0x15B);
                double a = 6.2832 * (k + unit(h, 0)) / 11;
                float c = (float) Math.cos(a);
                float s = (float) Math.sin(a);
                float out = 45 + 190 * unit(h, 10);
                float up = (250 - out) * (0.5f + 0.7f * unit(h, 20));
                int h2 = mix(h, 1);
                float wide = 5 + 10 * unit(h2, 0);
                // They lean against it, with their feet out in the mud.
                tree(h2, fx + c * out, ground.at(fx + c * out, fz + s * out), fz + s * out, fx - s * r * 0.9f - i.leanX() * 0.2f, foot + up, fz + c * r * 0.9f - i.leanZ() * 0.2f,
                        wide, 0.5f, false, unit(h2, 10) < 0.4f);
            }
        }
    }

    /** How high an island's ground is there, or not a number where it has none. Rough as a root plate is, with hollows that hold water when the tide has gone. */
    float island(Islands.Island i, float x, float z) {
        float dx = x - i.x();
        float dz = z - i.z();
        float a = (float) Math.atan2(dz, dx);
        float r = (float) Math.sqrt(dx * dx + dz * dz);
        float edge = i.radius() * (0.86f + 0.2f * (float) Math.sin(3 * a + i.hash() % 7) + 0.13f * (float) Math.sin(7 * a + i.hash() % 11)) + 3 * patch.GetNoise(x, z);
        if (r > edge) {
            return Float.NaN;
        }
        float out = r / edge;
        return i.top() + 1.3f * rot.GetNoise(x * 2.2f, z * 2.2f) * 1.6f - 6.5f * out * out * out * out;
    }

    /** How deep the pool there is under the ground about it; 0 or less for none. */
    private float pool(Islands.Island i, float x, float z) {
        float in = (float) Math.hypot(x - i.x(), z - i.z()) / i.radius();
        return 6f * (rot.GetNoise(x * 1.7f + 400, z * 1.7f) - 0.3f) * (1 - smoothstep(0.42f, 0.6f, in));
    }

    /** What somebody has lost lies here, in the roots of one that holds something: x, y, z. */
    float[] caught(Islands.Island i) {
        for (int k = 0; k < 60; k++) {
            int h = mix(i.hash(), k, 0xCA);
            double a = 6.2832 * unit(h, 0);
            float x = (float) Math.floor(i.x() + (float) Math.cos(a) * i.radius() * 0.6f * unit(h, 10)) + 0.5f;
            float z = (float) Math.floor(i.z() + (float) Math.sin(a) * i.radius() * 0.6f * unit(h, 10)) + 0.5f;
            float y = island(i, x, z);
            if (!Float.isNaN(y) && pool(i, x, z) <= 0 && y > i.top() - 1.5f) {
                return new float[]{x, (float) Math.floor(y) + 1, z};
            }
        }
        return new float[]{i.x(), i.top() + 1, i.z()};
    }

    /** Its root plate: stones and soil held by roots as thick as houses, that run out over its edge and into the water. */
    private void plate(Islands.Island i) {
        if (!meets(i.x(), i.z(), i.radius() * 2.2f) || oy + (to - 1) * stride < i.top() - 60) {
            return;
        }
        for (int b = 0; b < n; b++) {
            for (int a = 0; a < n; a++) {
                float x = ox + a * stride;
                float z = oz + b * stride;
                float top = island(i, x, z);
                if (Float.isNaN(top)) {
                    continue;
                }
                float r = (float) Math.hypot(x - i.x(), z - i.z()) / i.radius();
                float under = i.top() - 9 - 22 * (1 - r) - 4 * patch.GetNoise(x + 90, z);
                float pool = pool(i, x, z);
                for (int c = from; c < to; c++) {
                    float y = oy + c * stride;
                    int at = (c * n + b) * n + a;
                    if (y > top) {
                        if (stride == 1 && pool > 0 && y <= DomeGenerator.SEA) {
                            out[at] = VoxelType.AIR.id(); // open over a pool, so that its water shows once the sea has gone
                        }
                        continue;
                    }
                    if (y < Math.min(under, top - stride)) {
                        continue;
                    }
                    float deep = top - y;
                    if (stride == 1 && pool > 0 && deep < pool) {
                        out[at] = VoxelType.WATER.id();
                        continue;
                    }
                    float p = patch.GetNoise(x * 0.8f, y * 1.6f, z * 0.8f);
                    out[at] = (deep < Math.max(1, stride) && p < -0.12f ? p < -0.45f ? VoxelType.SAND : VoxelType.MOSS
                            : p > 0.36f ? VoxelType.STONE : p > 0.2f ? VoxelType.RUBBLE : p < -0.5f ? VoxelType.SALT : VoxelType.DIRT).id();
                }
            }
        }
        int many = 15;
        for (int k = 0; k < many; k++) {
            int h = mix(i.hash(), k, 0x500);
            double a = 6.2832 * (k + 0.7 * unit(h, 0)) / many;
            float r = 1.7f + 2.6f * unit(h, 10);
            float far = i.radius() * (1.05f + 0.75f * unit(h, 20));
            float px = i.x() + (float) Math.cos(a) * 4;
            float pz = i.z() + (float) Math.sin(a) * 4;
            float py = i.top() - 1.5f;
            int parts = 6;
            // Each comes up out of the soil and goes under again on its way out, and ends in the sea; a few stick up, broken.
            boolean up = unit(mix(h, 1), 0) < 0.22f;
            for (int q = 1; q <= parts; q++) {
                int hq = mix(h, q);
                float t = q / (float) parts;
                a += 0.5 * (unit(hq, 0) - 0.5);
                float qx = i.x() + (float) Math.cos(a) * far * t;
                float qz = i.z() + (float) Math.sin(a) * far * t;
                float qy = i.top() - 1.2f + 2.4f * unit(hq, 10) - (up ? -4.5f * t * t : 13 * t * t * t);
                qy = Math.min(qy, DomeGenerator.SEA + 2f - r * (1.15f - t)); // its upper side too is under the water at high tide
                rod(px, py, pz, r * (1.15f - (t - 1f / parts)), qx, qy, qz, r * (1.15f - t), Of.TRUNK);
                px = qx;
                py = qy;
                pz = qz;
            }
        }
    }

    /** What the crown looks like from outside: where its torn end is and which way it lies, for pictures. */
    float[] crownEnd() {
        return new float[]{crownX * CROWN_FROM, floor + 0.52f * CROWN_THICK, crownZ * CROWN_FROM, crownAngle};
    }

    static List<Islands.Island> isles(int seed) {
        return Islands.of(seed);
    }
}
