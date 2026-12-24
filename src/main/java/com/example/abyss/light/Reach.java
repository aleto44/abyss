package com.example.abyss.light;

/**
 * What a lamp that stays where it is lights: how strongly every block round it is lit, worked out once by looking from each to the lamp.
 * What is behind a wall gets nothing straight from it, only a little that comes round the corner, thrown back by what is lit.
 */
final class Reach {

    /** The strongest light there is, as it is kept: {@link #STRONGEST} is 255, and less goes by the root, which is finer where it is dark. */
    static final float STRONGEST = 1.6f;
    /** What comes round corners, of what would come straight that far. */
    private static final float ROUND = 0.17f;

    /** The block with the least coordinates, and how many there are each way from it. */
    final int x0;
    final int y0;
    final int z0;
    final int n;
    private final byte[] light;
    /** Only while it is worked out. */
    private boolean[] solid;

    /** For each cell of 4 and of 16 blocks that it touches, the light in what is open of it: x, z, y from {@link #coarse0}. */
    private final float[][] coarse = new float[2][];
    private final int[][] coarse0 = new int[2][3];
    private final int[] coarseN = new int[2];

    /** How strongly something is lit so far from a lamp that reaches {@code far}, with nothing in between, and its face to it. */
    static float falloff(double d2, float far) {
        double left = 1 - d2 / ((double) far * far);
        return left <= 0 ? 0 : (float) (1.25 * left * left / (0.85 + 0.035 * d2));
    }

    static int radius(float far) {
        return (int) Math.ceil(far);
    }

    /** @param chunks the bits of the chunks round it, x fastest, then z, then y, from the one that holds its least corner */
    Reach(double x, double y, double z, float far, int[][] chunks, int acrossX, int acrossZ) {
        int r = radius(far);
        n = 2 * r + 1;
        x0 = (int) Math.floor(x) - r;
        y0 = (int) Math.floor(y) - r;
        z0 = (int) Math.floor(z) - r;
        solid = new boolean[n * n * n];
        light = new byte[n * n * n];
        int cx0 = x0 >> 5;
        int cy0 = y0 >> 5;
        int cz0 = z0 >> 5;
        for (int k = 0, i = 0; k < n; k++) {
            int wy = y0 + k;
            for (int j = 0; j < n; j++) {
                int wz = z0 + j;
                for (int m = 0; m < n; m++, i++) {
                    int wx = x0 + m;
                    int[] bits = chunks[(((wy >> 5) - cy0) * acrossZ + (wz >> 5) - cz0) * acrossX + (wx >> 5) - cx0];
                    solid[i] = Solids.at(bits, wx, wy, wz);
                }
            }
        }
        float[] round = roundCorners(r, far);
        double lx = x - x0;
        double ly = y - y0;
        double lz = z - z0;
        for (int k = 0, i = 0; k < n; k++) {
            for (int j = 0; j < n; j++) {
                for (int m = 0; m < n; m++, i++) {
                    double dx = m + 0.5 - lx;
                    double dy = k + 0.5 - ly;
                    double dz = j + 0.5 - lz;
                    float full = falloff(dx * dx + dy * dy + dz * dz, far);
                    if (full <= 0 || solid[i]) {
                        continue;
                    }
                    float all = (clear(m, k, j, lx, ly, lz) ? full : 0) + ROUND * round[i];
                    light[i] = (byte) Math.min(255, Math.round(255 * (float) Math.sqrt(all / STRONGEST)));
                }
            }
        }
        for (int c = 0; c < 2; c++) {
            coarsen(c, c == 0 ? 2 : 4);
        }
        solid = null;
    }

    /** Light as it spreads from block to open block: how strong it would be straight from the lamp, as far as the way there is long. */
    private float[] roundCorners(int r, float far) {
        float[] round = new float[light.length];
        int[] queue = new int[light.length];
        short[] steps = new short[light.length];
        int head = 0;
        int tail = 0;
        int middle = (r * n + r) * n + r;
        queue[tail++] = middle;
        steps[middle] = 1;
        int[] to = {1, -1, n, -n, n * n, -n * n};
        while (head < tail) {
            int i = queue[head++];
            // A way of steps along the axes is longer than it would be straight.
            float gone = (steps[i] - 1) * 0.8f;
            round[i] = falloff(gone * gone, far);
            if (round[i] <= 0) {
                continue;
            }
            int m = i % n;
            int j = i / n % n;
            int k = i / (n * n);
            for (int s = 0; s < 6; s++) {
                boolean out = switch (s) {
                    case 0 -> m == n - 1;
                    case 1 -> m == 0;
                    case 2 -> j == n - 1;
                    case 3 -> j == 0;
                    case 4 -> k == n - 1;
                    default -> k == 0;
                };
                if (!out && steps[i + to[s]] == 0 && !solid[i + to[s]]) {
                    steps[i + to[s]] = (short) (steps[i] + 1);
                    queue[tail++] = i + to[s];
                }
            }
        }
        return round;
    }

    /** Whether nothing stands between the middle of a block and the lamp. The lamp's own block doesn't count: it hangs on something. */
    private boolean clear(int m, int k, int j, double lx, double ly, double lz) {
        double dx = lx - m - 0.5;
        double dy = ly - k - 0.5;
        double dz = lz - j - 0.5;
        int em = (int) lx;
        int ek = (int) ly;
        int ej = (int) lz;
        int sm = dx > 0 ? 1 : -1;
        int sk = dy > 0 ? 1 : -1;
        int sj = dz > 0 ? 1 : -1;
        double im = 1 / Math.max(1e-9, Math.abs(dx));
        double ik = 1 / Math.max(1e-9, Math.abs(dy));
        double ij = 1 / Math.max(1e-9, Math.abs(dz));
        double tm = 0.5 * im;
        double tk = 0.5 * ik;
        double tj = 0.5 * ij;
        while (m != em || k != ek || j != ej) {
            if (tm < tk && tm < tj) {
                m += sm;
                tm += im;
            } else if (tk < tj) {
                k += sk;
                tk += ik;
            } else {
                j += sj;
                tj += ij;
            }
            if (m == em && k == ek && j == ej || Math.min(tm, Math.min(tk, tj)) > 1.0001) {
                return true;
            }
            if (solid[(k * n + j) * n + m]) {
                return false;
            }
        }
        return true;
    }

    private void coarsen(int c, int shift) {
        int[] from = {x0 >> shift, y0 >> shift, z0 >> shift};
        int across = 1 + Math.max((x0 + n - 1 >> shift) - from[0], Math.max((y0 + n - 1 >> shift) - from[1], (z0 + n - 1 >> shift) - from[2]));
        float[] sum = new float[across * across * across];
        int[] shut = new int[sum.length];
        for (int k = 0, i = 0; k < n; k++) {
            int ck = (y0 + k >> shift) - from[1];
            for (int j = 0; j < n; j++) {
                int cj = (z0 + j >> shift) - from[2];
                for (int m = 0; m < n; m++, i++) {
                    int cell = (ck * across + cj) * across + (x0 + m >> shift) - from[0];
                    if (solid[i]) {
                        shut[cell]++;
                    } else {
                        sum[cell] += decoded(light[i]);
                    }
                }
            }
        }
        int all = 1 << 3 * shift;
        for (int i = 0; i < sum.length; i++) {
            sum[i] /= Math.max(all / 16, all - shut[i]);
        }
        coarse[c] = sum;
        coarse0[c] = from;
        coarseN[c] = across;
    }

    private static final float[] DECODED = new float[256];

    static {
        for (int i = 0; i < 256; i++) {
            DECODED[i] = STRONGEST * (i / 255f) * (i / 255f);
        }
    }

    private static float decoded(byte b) {
        return DECODED[b & 0xFF];
    }

    /** The light in a block of the world, 0 outside. */
    float at(int x, int y, int z) {
        int m = x - x0;
        int k = y - y0;
        int j = z - z0;
        return m < 0 || k < 0 || j < 0 || m >= n || k >= n || j >= n ? 0 : decoded(light[(k * n + j) * n + m]);
    }

    /** The light in a cell of 4 (level 1) or 16 blocks (level 2), by the cell's number along each axis. */
    float atCoarse(int level, int cx, int cy, int cz) {
        int c = level - 1;
        int m = cx - coarse0[c][0];
        int k = cy - coarse0[c][1];
        int j = cz - coarse0[c][2];
        int across = coarseN[c];
        return m < 0 || k < 0 || j < 0 || m >= across || k >= across || j >= across ? 0 : coarse[c][(k * across + j) * across + m];
    }
}
