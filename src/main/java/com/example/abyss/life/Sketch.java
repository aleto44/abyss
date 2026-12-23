package com.example.abyss.life;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Kind;

import java.util.Arrays;

/**
 * Ink drawings of what is in the world, for the knowledge book: the very figures the game shows, turned a little, in one colour of ink, with a line
 * round whatever stands before something else and strokes where it is dark. Any thread may draw.
 */
public final class Sketch {

    private static final int INK = 0x33261a;
    /** Drawn so many times larger and then made smaller. */
    private static final int FINE = 2;
    private static final float[][] NORMALS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private Sketch() {
    }

    /** Draws an artifact or a tool as it is found: ARGB, row by row from the top. */
    public static int[] of(Kind k, int width, int height) {
        Things.Thing t = Things.of(k);
        float x = t.x1() - t.x0();
        float y = t.y1() - t.y0();
        float z = t.z1() - t.z0();
        // Something long lies across the page.
        boolean tall = y > 2.4f * Math.max(x, z);
        return draw(t.figure(), 0.45f, 0.3f, tall ? -1.05f : z > 2.4f * Math.max(x, y) ? 0.3f : 0, width, height);
    }

    /** Draws two that have grown together, side by side. */
    public static int[] of(Kind a, Kind b, int width, int height) {
        int half = width / 2;
        int[] left = of(a, half, height);
        int[] right = of(b, half, height);
        int[] out = new int[width * height];
        for (int y = 0; y < height; y++) {
            System.arraycopy(left, y * half, out, y * width, half);
            System.arraycopy(right, y * half, out, y * width + half, half);
        }
        return out;
    }

    public static int[] of(Creature c, int width, int height) {
        return switch (c) {
            case GOAT -> draw(Beasts.goat().figure(), 0.9f, 0.2f, 0, width, height);
            case BONEDROPPER -> draw(Beasts.bonedropper().figure(), 0.9f, 0.75f, 0, width, height);
            default -> draw(Drawn.figure(c), Drawn.yaw(c), Drawn.pitch(c), 0, width, height);
        };
    }

    static int[] draw(Figure f, float yaw, float pitch, float roll, int width, int height) {
        int w = width * FINE;
        int h = height * FINE;
        Figure.Mesh m = f.mesh(0);
        int[] v = m.vertices();
        int n = v.length / 2;
        float[] px = new float[n];
        float[] py = new float[n];
        float[] pz = new float[n];
        float[][] turn = turn(yaw, pitch, roll);
        float x0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y0 = Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            int a = v[i * 2];
            float x = m.originX() + (a & 255) * m.cube();
            float y = m.originY() + (a >> 8 & 255) * m.cube();
            float z = m.originZ() + (a >> 16 & 255) * m.cube();
            px[i] = turn[0][0] * x + turn[0][1] * y + turn[0][2] * z;
            py[i] = turn[1][0] * x + turn[1][1] * y + turn[1][2] * z;
            pz[i] = turn[2][0] * x + turn[2][1] * y + turn[2][2] * z;
            x0 = Math.min(x0, px[i]);
            x1 = Math.max(x1, px[i]);
            y0 = Math.min(y0, py[i]);
            y1 = Math.max(y1, py[i]);
        }
        float scale = Math.min((w - 6) / (x1 - x0), (h - 6) / (y1 - y0));
        float cx = (x0 + x1) / 2;
        float cy = (y0 + y1) / 2;
        for (int i = 0; i < n; i++) {
            px[i] = w / 2f + (px[i] - cx) * scale;
            py[i] = h / 2f - (py[i] - cy) * scale;
            pz[i] *= scale;
        }
        float[] depth = new float[w * h];
        float[] tone = new float[w * h];
        Arrays.fill(depth, -Float.MAX_VALUE);
        int[] colours = f.colours();
        for (int q = 0; q + 3 < n; q += 4) {
            float[] normal = NORMALS[v[q * 2] >>> 24 & 7];
            float nx = turn[0][0] * normal[0] + turn[0][1] * normal[1] + turn[0][2] * normal[2];
            float ny = turn[1][0] * normal[0] + turn[1][1] * normal[1] + turn[1][2] * normal[2];
            float nz = turn[2][0] * normal[0] + turn[2][1] * normal[1] + turn[2][2] * normal[2];
            if (nz <= 0.001f) {
                continue;
            }
            int data = v[q * 2 + 1];
            int c = colours[data & 255];
            float grey = (0.3f * (c >> 16 & 255) + 0.59f * (c >> 8 & 255) + 0.11f * (c & 255)) / 255;
            float light = 0.62f + 0.38f * Math.max(0, -0.45f * nx + 0.75f * ny + 0.48f * nz);
            float shade = c >>> 24 > 0 ? 1.1f : (0.28f + 0.8f * (float) Math.sqrt(grey)) * light * (0.72f + 0.28f * (data >> 8 & 3) / 3f);
            fill(px, py, pz, q, q + 1, q + 2, shade, depth, tone, w, h);
            fill(px, py, pz, q, q + 2, q + 3, shade, depth, tone, w, h);
        }
        return ink(depth, tone, w, h, width, height, scale * 1.6f);
    }

    private static float[][] turn(float yaw, float pitch, float roll) {
        float c = (float) Math.cos(yaw), s = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float cr = (float) Math.cos(roll), sr = (float) Math.sin(roll);
        float[][] m = {{c, 0, s}, {sp * s, cp, -sp * c}, {-cp * s, sp, cp * c}};
        float[][] out = new float[3][3];
        for (int i = 0; i < 3; i++) {
            out[0][i] = cr * m[0][i] - sr * m[1][i];
            out[1][i] = sr * m[0][i] + cr * m[1][i];
            out[2][i] = m[2][i];
        }
        return out;
    }

    private static void fill(float[] x, float[] y, float[] z, int a, int b, int c, float shade, float[] depth, float[] tone, int w, int h) {
        float area = (x[b] - x[a]) * (y[c] - y[a]) - (x[c] - x[a]) * (y[b] - y[a]);
        if (Math.abs(area) < 1e-6f) {
            return;
        }
        int left = Math.max(0, (int) Math.floor(Math.min(x[a], Math.min(x[b], x[c]))));
        int right = Math.min(w - 1, (int) Math.ceil(Math.max(x[a], Math.max(x[b], x[c]))));
        int top = Math.max(0, (int) Math.floor(Math.min(y[a], Math.min(y[b], y[c]))));
        int bottom = Math.min(h - 1, (int) Math.ceil(Math.max(y[a], Math.max(y[b], y[c]))));
        for (int j = top; j <= bottom; j++) {
            for (int i = left; i <= right; i++) {
                float px = i + 0.5f;
                float py = j + 0.5f;
                float u = ((x[b] - px) * (y[c] - py) - (x[c] - px) * (y[b] - py)) / area;
                float v = ((x[c] - px) * (y[a] - py) - (x[a] - px) * (y[c] - py)) / area;
                float t = 1 - u - v;
                if (u < -0.001f || v < -0.001f || t < -0.001f) {
                    continue;
                }
                float d = u * z[a] + v * z[b] + t * z[c];
                int at = j * w + i;
                if (d > depth[at]) {
                    depth[at] = d;
                    tone[at] = shade;
                }
            }
        }
    }

    /** Ink on paper: a wash as dark as the thing, strokes over what is darkest, and a line at every edge. */
    private static int[] ink(float[] depth, float[] tone, int w, int h, int width, int height, float step) {
        float[] dark = new float[w * h];
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int at = j * w + i;
                boolean there = depth[at] > -Float.MAX_VALUE;
                float ink = 0;
                if (there) {
                    float t = Math.clamp(tone[at], 0, 1.05f);
                    ink = 0.16f + 0.72f * (1 - t);
                    if (t < 0.6f && Math.floorMod(i + j, 7) < 2) {
                        ink += 0.2f;
                    }
                    if (t < 0.42f && Math.floorMod(i - j, 7) < 2) {
                        ink += 0.2f;
                    }
                }
                for (int k = 0; k < 4; k++) {
                    int ni = i + (k == 0 ? 1 : k == 1 ? -1 : 0);
                    int nj = j + (k == 2 ? 1 : k == 3 ? -1 : 0);
                    boolean in = ni >= 0 && nj >= 0 && ni < w && nj < h && depth[nj * w + ni] > -Float.MAX_VALUE;
                    if (there != in) {
                        ink = Math.max(ink, 0.92f);
                    } else if (there && depth[nj * w + ni] - depth[at] > step) {
                        ink = Math.max(ink, 0.72f);
                    }
                }
                dark[at] = Math.min(1, ink);
            }
        }
        int[] out = new int[width * height];
        for (int j = 0; j < height; j++) {
            for (int i = 0; i < width; i++) {
                float sum = 0;
                for (int b = 0; b < FINE; b++) {
                    for (int a = 0; a < FINE; a++) {
                        sum += dark[(j * FINE + b) * w + i * FINE + a];
                    }
                }
                out[j * width + i] = Math.round(sum / (FINE * FINE) * 255) << 24 | INK;
            }
        }
        return out;
    }
}
