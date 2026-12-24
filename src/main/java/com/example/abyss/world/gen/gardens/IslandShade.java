package com.example.abyss.world.gen.gardens;

import java.util.Arrays;
import java.util.List;

/**
 * How much of the shaft's light the floating islands ({@link Floaters}) leave for what is under them: a grid of
 * {@value #CELL}-block cells over all the space they float in, worked out from their shapes alone. So it is the same from near and
 * from far, and whatever terrain has loaded.
 * <p>
 * Light comes down nearly straight, but from the whole width of the shaft: right under an island it is dark, and the further down,
 * the more gets in round it, sooner under a small one than under a giant ({@link #left}), and the softer the shade's edge.
 */
public final class IslandShade {

    public static final int CELL = 8;
    /** Cells across, and up and down. */
    public static final int WIDE = 160;
    public static final int HIGH = 188;
    /** The grid's corner: least x and z, and least y. */
    public static final int FROM = -WIDE * CELL / 2;
    public static final int BOTTOM = GardensShape.BOTTOM - 60;

    /** What is smaller shades nothing worth telling from further off than the near shadows reach. */
    private static final float LEAST = 10f;
    /** What gets through whatever is overhead. */
    private static final float DARKEST = 0.08f;
    /** The shade's edge is this wide right under an island, and so much wider for each block further down. */
    private static final float EDGE = 4f;
    private static final float EDGE_GROWS = 0.11f;

    private IslandShade() {
    }

    /**
     * The grid for a seed, x fastest, then z, then y: 255 for all the light, 0 for none.
     *
     * @param leanX how far the light's way moves along x for each block up, and {@code leanZ} along z
     */
    public static byte[] work(long seed, float leanX, float leanZ) {
        Floaters floaters = new Floaters(seed);
        float[] light = new float[WIDE * WIDE * HIGH];
        Arrays.fill(light, 1f);
        List<Floaters.Isle> isles = floaters.all(FROM, BOTTOM, -FROM, BOTTOM + HIGH * CELL);
        for (Floaters.Isle s : isles) {
            if (s.radius() >= LEAST) {
                shade(floaters, s, light, leanX, leanZ);
            }
        }
        byte[] out = new byte[light.length];
        for (int i = 0; i < out.length; i++) {
            int a = i % WIDE;
            int b = i / WIDE % WIDE;
            // None at the grid's sides, and it ends with the gardens: past them nothing is known of any.
            boolean side = a == 0 || b == 0 || a == WIDE - 1 || b == WIDE - 1;
            float ends = GardensShape.smoothstep(BOTTOM + 10, BOTTOM + 130, height(i / WIDE / WIDE));
            out[i] = (byte) Math.round(255 * (side ? 1f : 1f - ends * (1f - DARKEST) * (1f - light[i])));
        }
        return out;
    }

    private static float height(int row) {
        return BOTTOM + (row + 0.5f) * CELL;
    }

    private static void shade(Floaters floaters, Floaters.Isle s, float[] light, float leanX, float leanZ) {
        for (int c = Math.min(HIGH - 1, (int) ((s.y() - BOTTOM) / CELL)); c >= 0; c--) {
            float y = height(c);
            float under = s.y() - y;
            float most = left(under - s.depth(), s.radius());
            if (most > 0.97f) {
                return;
            }
            float edge = EDGE + EDGE_GROWS * Math.max(0, under);
            float reach = s.radius() * 1.3f + edge;
            // Where the island is, seen from down here along the light.
            float mx = s.x() - leanX * under;
            float mz = s.z() - leanZ * under;
            int a1 = Math.min(WIDE - 1, (int) ((mx + reach - FROM) / CELL));
            int b1 = Math.min(WIDE - 1, (int) ((mz + reach - FROM) / CELL));
            for (int b = Math.max(0, (int) ((mz - reach - FROM) / CELL)); b <= b1; b++) {
                for (int a = Math.max(0, (int) ((mx - reach - FROM) / CELL)); a <= a1; a++) {
                    float dx = FROM + (a + 0.5f) * CELL - mx;
                    float dz = FROM + (b + 0.5f) * CELL - mz;
                    float inside = floaters.inside(s, dx, dz);
                    float covered = GardensShape.smoothstep(-edge, edge, inside);
                    if (covered <= 0f) {
                        continue;
                    }
                    // Its own top and rock are not in its shade, only what is a cell or so below.
                    float gap = under - floaters.thick(s, inside) - CELL;
                    float dark = covered * GardensShape.smoothstep(0, 2 * CELL, gap) * (1f - left(gap, s.radius()));
                    light[(c * WIDE + b) * WIDE + a] *= 1f - dark;
                }
            }
        }
    }

    /** How much light gets in under the middle of an island of a radius, so far below it. */
    static float left(float gap, float radius) {
        float t = Math.max(0f, gap) / (4f * radius);
        return 1f - 1f / (1f + t * t);
    }
}
