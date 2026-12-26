package com.example.abyss.life;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;

/** Where a line first meets a figure as it stands at that moment: which piece of it, and where on it. What is hit is what was seen to be in the way. */
public final class Touch {

    /** The piece, how far along the line, and where in the figure as it was made; and which of the figure's colours it has there, or -1. */
    public record Spot(int joint, float far, float x, float y, float z, int colour) {
        /** With no colour of its own to go by. */
        public Spot(int joint, float far, float x, float y, float z) {
            this(joint, far, x, y, z, -1);
        }
    }

    /** Per figure and piece its faces, seven numbers each: which axis they are square to, where on it, their two sides, and which colour. */
    private static final Map<Figure, float[][]> FACES = new WeakHashMap<>(); // no longer than there is somebody who looks like that

    private static final int SIDES = 7;

    private Touch() {
    }

    /**
     * @param at     its joints, in the space the line is in
     * @param pieces how many of them count: those after are what it holds
     * @param x      where the line begins, and its way, of length one
     */
    public static Spot of(Figure f, Affine[] at, int pieces, float x, float y, float z, float dx, float dy, float dz, float far) {
        float[][] faces = faces(f);
        Spot best = null;
        for (int j = 0; j < Math.min(pieces, faces.length); j++) {
            Affine a = at[j];
            float n = a.bx * a.bx + a.by * a.by + a.bz * a.bz;
            if (n < 1e-9f || faces[j].length == 0) {
                continue;
            }
            if (a instanceof Cloth c && c.bent()) {
                Spot s = on(c, faces[j], j, f.pivot(j), x, y, z, dx, dy, dz, far);
                best = s == null ? best : s;
                far = s == null ? far : s.far;
                continue;
            }
            float[] p = f.pivot(j);
            float ox = x - a.x;
            float oy = y - a.y;
            float oz = z - a.z;
            float[] from = {(a.ax * ox + a.ay * oy + a.az * oz) / n + p[0], (a.bx * ox + a.by * oy + a.bz * oz) / n + p[1], (a.cx * ox + a.cy * oy + a.cz * oz) / n + p[2]};
            float[] way = {(a.ax * dx + a.ay * dy + a.az * dz) / n, (a.bx * dx + a.by * dy + a.bz * dz) / n, (a.cx * dx + a.cy * dy + a.cz * dz) / n};
            float[] all = faces[j];
            for (int i = 0; i < all.length; i += SIDES) {
                int k = (int) all[i];
                if (Math.abs(way[k]) < 1e-6f) {
                    continue;
                }
                float t = (all[i + 1] - from[k]) / way[k];
                if (t < 0 || t > far) {
                    continue;
                }
                float u = from[(k + 1) % 3] + way[(k + 1) % 3] * t;
                float v = from[(k + 2) % 3] + way[(k + 2) % 3] * t;
                if (u >= all[i + 2] && u <= all[i + 3] && v >= all[i + 4] && v <= all[i + 5]) {
                    far = t;
                    best = new Spot(j, t, from[0] + way[0] * t, from[1] + way[1] * t, from[2] + way[2] * t, (int) all[i + 6]);
                }
            }
        }
        return best;
    }

    /** The same for cloth, every face of which lies its own way. */
    private static Spot on(Cloth c, float[] all, int j, float[] p, float x, float y, float z, float dx, float dy, float dz, float far) {
        Spot best = null;
        float[] mid = new float[3];
        for (int i = 0; i < all.length; i += SIDES) {
            int k = (int) all[i];
            mid[k] = all[i + 1];
            mid[(k + 1) % 3] = (all[i + 2] + all[i + 3]) / 2;
            mid[(k + 2) % 3] = (all[i + 4] + all[i + 5]) / 2;
            Affine a = Cloth.near(c, mid[0], mid[1], mid[2]);
            float n = a.bx * a.bx + a.by * a.by + a.bz * a.bz;
            float ox = x - a.x;
            float oy = y - a.y;
            float oz = z - a.z;
            float[] from = {(a.ax * ox + a.ay * oy + a.az * oz) / n + p[0], (a.bx * ox + a.by * oy + a.bz * oz) / n + p[1], (a.cx * ox + a.cy * oy + a.cz * oz) / n + p[2]};
            float[] way = {(a.ax * dx + a.ay * dy + a.az * dz) / n, (a.bx * dx + a.by * dy + a.bz * dz) / n, (a.cx * dx + a.cy * dy + a.cz * dz) / n};
            float t = Math.abs(way[k]) < 1e-6f ? -1 : (all[i + 1] - from[k]) / way[k];
            float u = from[(k + 1) % 3] + way[(k + 1) % 3] * t;
            float v = from[(k + 2) % 3] + way[(k + 2) % 3] * t;
            if (t >= 0 && t <= far && u >= all[i + 2] && u <= all[i + 3] && v >= all[i + 4] && v <= all[i + 5]) {
                far = t;
                best = new Spot(j, t, from[0] + way[0] * t, from[1] + way[1] * t, from[2] + way[2] * t, (int) all[i + 6]);
            }
        }
        return best;
    }

    /**
     * How a mark lies on a piece at a spot: half how wide the piece is there, across whichever way it is long, for what is larger than that doesn't lie on it any more;
     * and the way out of it there, from its middle.
     */
    public static float[] lies(Figure f, Spot s) {
        float[] at = {s.x(), s.y(), s.z()};
        float[] all = faces(f)[s.joint()];
        float[] out = {Float.MAX_VALUE, 0, 0, 0};
        for (int along = 0; along < 3; along++) {
            float[] low = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
            float[] high = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
            for (int i = 0; i < all.length; i += SIDES) {
                int k = (int) all[i];
                float[] from = new float[3];
                float[] to = new float[3];
                from[k] = to[k] = all[i + 1];
                from[(k + 1) % 3] = all[i + 2];
                to[(k + 1) % 3] = all[i + 3];
                from[(k + 2) % 3] = all[i + 4];
                to[(k + 2) % 3] = all[i + 5];
                if (from[along] < at[along] + 0.7f && to[along] > at[along] - 0.7f) {
                    for (int a = 0; a < 3; a++) {
                        low[a] = Math.min(low[a], from[a]);
                        high[a] = Math.max(high[a], to[a]);
                    }
                }
            }
            int a = (along + 1) % 3;
            int b = (along + 2) % 3;
            float wide = Math.max(high[a] - low[a], high[b] - low[b]) / 2;
            float da = at[a] - (high[a] + low[a]) / 2;
            float db = at[b] - (high[b] + low[b]) / 2;
            float n = (float) Math.hypot(da, db);
            if (wide > 0 && wide < out[0] && n > 1e-3f) {
                out[0] = wide;
                out[1 + along] = 0;
                out[1 + a] = da / n;
                out[1 + b] = db / n;
            }
        }
        return out;
    }

    /** Half how thick a piece is where it hangs on the next, across the way it is long: 1 for up and down, 2 for before and behind. */
    public static float thick(Figure f, int joint, int along) {
        float[] p = f.pivot(joint);
        float[] all = faces(f)[joint];
        float low = Float.MAX_VALUE;
        float high = -Float.MAX_VALUE;
        int across = along == 1 ? 2 : 1;
        for (int i = 0; i < all.length; i += SIDES) {
            int k = (int) all[i];
            float[] from = new float[3];
            float[] to = new float[3];
            from[k] = to[k] = all[i + 1];
            from[(k + 1) % 3] = all[i + 2];
            to[(k + 1) % 3] = all[i + 3];
            from[(k + 2) % 3] = all[i + 4];
            to[(k + 2) % 3] = all[i + 5];
            if (from[along] < p[along] + 1.2f && to[along] > p[along] - 1.2f) {
                low = Math.min(low, from[across]);
                high = Math.max(high, to[across]);
            }
        }
        return high < low ? 1.5f : Math.max(0.8f, (high - low) / 2);
    }

    /** Half how thick the end of a limb is that was cut off there. What has grown on an arm doesn't count: it is the arm that was cut. */
    public static float stump(Figure f, int joint, boolean arm) {
        float t = thick(f, joint, 1);
        return arm ? Math.min(t, 2.7f) : Math.min(t, 3.6f);
    }

    /**
     * What is missing between a piece of a figure and somebody who stands there: which way it would have to go to touch them, nothing if it does.
     *
     * @param a    how the piece stands, and {@code x}, {@code y}, {@code z} the feet of who it goes for, in the same space
     * @param wide how far from their middle they begin, and {@code tall} how high they are
     */
    public static float[] missing(Figure f, Affine a, int joint, double x, double y, double z, double wide, double tall) {
        float[] p = f.pivot(joint);
        float[] all = faces(f)[joint];
        float[] best = new float[3];
        double least = Double.MAX_VALUE;
        for (int i = 0; i < all.length; i += SIDES) {
            int k = (int) all[i];
            float[] q = new float[3];
            q[k] = all[i + 1] - p[k];
            q[(k + 1) % 3] = (all[i + 2] + all[i + 3]) / 2 - p[(k + 1) % 3];
            q[(k + 2) % 3] = (all[i + 4] + all[i + 5]) / 2 - p[(k + 2) % 3];
            double dx = x - (a.x + a.ax * q[0] + a.bx * q[1] + a.cx * q[2]);
            double dy = y - (a.y + a.ay * q[0] + a.by * q[1] + a.cy * q[2]);
            double dz = z - (a.z + a.az * q[0] + a.bz * q[1] + a.cz * q[2]);
            double far = Math.hypot(dx, dz);
            double level = Math.max(0, far - wide);
            double up = dy > 0 ? dy : Math.min(0, dy + tall);
            double miss = level * level + up * up;
            if (miss < least) {
                least = miss;
                best[0] = (float) (dx / Math.max(1e-6, far) * level);
                best[1] = (float) up;
                best[2] = (float) (dz / Math.max(1e-6, far) * level);
            }
        }
        return best;
    }

    private static synchronized float[][] faces(Figure f) {
        return FACES.computeIfAbsent(f, k -> {
            Figure.Mesh m = k.mesh(1);
            int[] v = m.vertices();
            float[][] out = new float[k.joints()][0];
            int[] count = new int[out.length];
            for (int q = 0; q + 8 <= v.length; q += 8) {
                int j = v[q + 1] >>> 16 & 0xFFFF;
                float[] low = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
                float[] high = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
                for (int c = 0; c < 4; c++) {
                    int p = v[q + c * 2];
                    float[] at = {(p & 255) * m.cube() + m.originX(), (p >> 8 & 255) * m.cube() + m.originY(), (p >> 16 & 255) * m.cube() + m.originZ()};
                    for (int a = 0; a < 3; a++) {
                        low[a] = Math.min(low[a], at[a]);
                        high[a] = Math.max(high[a], at[a]);
                    }
                }
                int axis = high[0] - low[0] < 1e-4f ? 0 : high[1] - low[1] < 1e-4f ? 1 : 2;
                if (count[j] + SIDES > out[j].length) {
                    out[j] = Arrays.copyOf(out[j], Math.max(112, out[j].length * 2));
                }
                int b = (axis + 1) % 3;
                int d = (axis + 2) % 3;
                float[] put = {axis, low[axis], low[b], high[b], low[d], high[d], v[q + 1] & 255};
                System.arraycopy(put, 0, out[j], count[j], SIDES);
                count[j] += SIDES;
            }
            for (int j = 0; j < out.length; j++) {
                out[j] = Arrays.copyOf(out[j], count[j]);
            }
            return out;
        });
    }
}
