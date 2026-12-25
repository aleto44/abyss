package com.example.abyss.mob;

import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.splinters.SplintersShape;
import java.util.HashMap;
import java.util.Map;

/**
 * The rounds of the giants: a way that closes on itself, and where on it one of them is, from the world's age alone. Nobody has to be near for them to go on, and
 * whoever comes back after a week finds them where they have got to by then.
 */
final class Roams {

    /** A closed way: x, y and z of its points, all about as far from one another. */
    record Round(double[] at, double length, double speed, double begins) {

        private int points() {
            return at.length / 3;
        }

        /** Blocks along it that it has come at a time, counted on without end. */
        double along(double age) {
            return begins + age * speed;
        }

        /** How far a place is from it, seen from above. */
        double off(double x, double z) {
            double least = Double.MAX_VALUE;
            for (int i = 0; i < points(); i++) {
                int o = (i + 1) % points();
                double ax = at[i * 3];
                double az = at[i * 3 + 2];
                double dx = at[o * 3] - ax;
                double dz = at[o * 3 + 2] - az;
                double t = Math.clamp(((x - ax) * dx + (z - az) * dz) / (dx * dx + dz * dz), 0, 1);
                least = Math.min(least, Math.hypot(x - ax - dx * t, z - az - dz * t));
            }
            return least;
        }

        /** The place so many blocks along it, into x, y, z and which way it goes there. */
        void place(double along, double[] out) {
            int n = points();
            double s = along / length;
            s = (s - Math.floor(s)) * n;
            int i = Math.min(n - 1, (int) s);
            double f = s - i;
            for (int k = 0; k < 3; k++) {
                double a = at[Math.floorMod(i - 1, n) * 3 + k];
                double b = at[i * 3 + k];
                double c = at[(i + 1) % n * 3 + k];
                double d = at[(i + 2) % n * 3 + k];
                out[k] = b + 0.5 * f * (c - a + f * (2 * a - 5 * b + 4 * c - d + f * (3 * (b - c) + d - a)));
            }
            double tx = at[(i + 1) % n * 3] * (1 - f) + at[(i + 2) % n * 3] * f - at[Math.floorMod(i - 1, n) * 3] * (1 - f) - at[i * 3] * f;
            double tz = at[(i + 1) % n * 3 + 2] * (1 - f) + at[(i + 2) % n * 3 + 2] * f - at[Math.floorMod(i - 1, n) * 3 + 2] * (1 - f) - at[i * 3 + 2] * f;
            out[3] = Math.atan2(tz, tx);
        }
    }

    private final Map<Long, Round> rounds = new HashMap<>();

    synchronized Round of(long home) {
        return rounds.get(home);
    }

    synchronized void put(long home, Round r) {
        rounds.put(home, r);
    }

    /** Ways side by side it can choose from at every step. */
    private static final int WIDE = 121;
    /** As far from the middle as any goes. */
    private static final double MOST = 3050;

    /**
     * A Stiltwalker's: once round the land under the clouds, over what is levellest, so that its body clears it, at some distance from the middle.
     *
     * @param dice from 0 to 1: where on it it was when the world began
     */
    static Round walk(SplintersShape land, double radius, double dice) {
        int n = (int) (2 * Math.PI * radius / 36);
        int wide = WIDE;
        double apart = 24;
        float[] high = new float[n * wide];
        float[] rough = new float[n * wide];
        float[] tops = new float[9];
        for (int i = 0; i < n; i++) {
            double a = i * 2 * Math.PI / n;
            for (int j = 0; j < wide; j++) {
                double r = radius + (j - wide / 2) * apart;
                if (r < 560 || r > MOST) {
                    high[i * wide + j] = 9999;
                    continue;
                }
                int m = 0;
                for (int k = 0; k < tops.length; k++) {
                    double b = k * 2.4;
                    double off = 9 * Math.sqrt(k);
                    if (land.ground((int) (Math.cos(a) * r + Math.cos(b) * off), (int) (Math.sin(a) * r + Math.sin(b) * off))) {
                        tops[m++] = land.top;
                    }
                }
                if (m < tops.length) {
                    high[i * wide + j] = 9999;
                    continue;
                }
                // As high as most of it is; and how much of it lies so much higher or lower that a foot wouldn't find a stand there.
                java.util.Arrays.sort(tops);
                float level = tops[m / 2];
                high[i * wide + j] = level;
                for (float top : tops) {
                    rough[i * wide + j] += Math.abs(top - level) > 16 ? 6 : Math.abs(top - level) > 9 ? 0.3f : 0;
                }
            }
        }
        double[] at = chosen(high, rough, n, radius, apart);
        // A spire can stand between the places looked at: then it is written in, and the way goes round it.
        for (int again = 0; again < 16 && meets(land, at, rough, radius, apart); again++) {
            at = chosen(high, rough, n, radius, apart);
        }
        return new Round(at, length(at), 2.6, dice * length(at));
    }

    /** Whether rock stands as high as its body somewhere along a way; the places nearest to it are worse to go over from now on. */
    private static boolean meets(SplintersShape land, double[] at, float[] rough, double radius, double apart) {
        int n = at.length / 3;
        boolean any = false;
        Round way = new Round(at, length(at), 1, 0);
        double[] p = new double[4];
        for (double s = 0; s < way.length; s += 4) {
            way.place(s, p);
            for (int side = -2; side <= 2; side++) {
                int px = (int) Math.floor(p[0] - Math.sin(p[3]) * side * 10);
                int pz = (int) Math.floor(p[2] + Math.cos(p[3]) * side * 10);
                if (!land.ground(px, pz) || land.top < p[1] + 38) {
                    continue;
                }
                any = true;
                int i = Math.floorMod((int) Math.round(Math.atan2(pz, px) / (2 * Math.PI) * n), n);
                int j = (int) Math.round((Math.hypot(px, pz) - radius) / apart) + WIDE / 2;
                for (int k = -1; k <= 1; k++) {
                    int o = Math.clamp(j + k, 0, WIDE - 1);
                    rough[i * WIDE + o] += k == 0 ? 3 : 1;
                }
            }
        }
        return any;
    }

    /** The way with the least up and down in it, found from one to the next, twice round so that the ends meet. */
    private static double[] chosen(float[] high, float[] rough, int n, double radius, double apart) {
        int wide = WIDE;
        double[] cost = new double[wide];
        byte[] from = new byte[2 * n * wide];
        for (int i = 1; i < 2 * n; i++) {
            double[] next = new double[wide];
            for (int j = 0; j < wide; j++) {
                double best = Double.MAX_VALUE;
                float h = high[i % n * wide + j];
                for (int d = -3; d <= 3; d++) {
                    int o = j + d;
                    if (o < 0 || o >= wide) {
                        continue;
                    }
                    double up = (h - high[(i - 1) % n * wide + o]) / 14;
                    up *= up;
                    double c = cost[o] + up + 0.35 * up * up + (d * d) * 0.12; // rather a long way round than up a steep one
                    if (c < best) {
                        best = c;
                        from[i * wide + j] = (byte) d;
                    }
                }
                double rises = Math.max(0, h + 6480) / 40; // rather low than over the mountains
                double strays = (j - wide / 2) * apart / 900; // each has its own part of the land
                next[j] = best + rises * rises + 0.7 * strays * strays + rough[i % n * wide + j];
            }
            cost = next;
        }
        int j = 0;
        for (int k = 1; k < wide; k++) {
            j = cost[k] < cost[j] ? k : j;
        }
        double[] at = new double[n * 3];
        for (int i = 2 * n - 1; i >= n; i--) {
            double a = i % n * 2 * Math.PI / n;
            double r = radius + (j - wide / 2) * apart;
            at[i % n * 3] = Math.cos(a) * r;
            at[i % n * 3 + 1] = high[i % n * wide + j];
            at[i % n * 3 + 2] = Math.sin(a) * r;
            j += from[i * wide + j];
        }
        smooth(at, 3);
        double[] level = at.clone();
        smooth(level, 6);
        for (int i = 1; i < at.length; i += 3) {
            at[i] = level[i]; // over a step in the land it goes little by little: its legs do the rest
        }
        return even(at);
    }

    /** The same way with its points as far from one another everywhere, so that it goes as fast everywhere. */
    private static double[] even(double[] at) {
        int n = at.length / 3;
        double each = length(at) / n;
        double[] out = new double[n * 3];
        int i = 0;
        double done = 0;
        for (int k = 0; k < n; k++) {
            double to = k * each;
            while (true) {
                int o = (i + 1) % n;
                double l = Deep.far(at[o * 3] - at[i * 3], 0, at[o * 3 + 2] - at[i * 3 + 2]);
                if (done + l >= to || i == n - 1) {
                    double f = Math.min(1, (to - done) / l);
                    for (int q = 0; q < 3; q++) {
                        out[k * 3 + q] = at[i * 3 + q] + (at[o * 3 + q] - at[i * 3 + q]) * f;
                    }
                    break;
                }
                done += l;
                i++;
            }
        }
        return out;
    }

    /** The Old One's: round the sea, far out. */
    static Round swim(double radius, double dice, double phase) {
        int n = 160;
        double[] at = new double[n * 3];
        for (int i = 0; i < n; i++) {
            double a = i * 2 * Math.PI / n;
            double r = radius + 420 * Math.sin(a * 2 + phase) + 190 * Math.sin(a * 5 + phase * 2);
            at[i * 3] = Math.cos(a) * r;
            at[i * 3 + 1] = DomeGenerator.SEA;
            at[i * 3 + 2] = Math.sin(a) * r;
        }
        return new Round(at, length(at), 1.3, dice * length(at));
    }

    private static void smooth(double[] at, int times) {
        int n = at.length / 3;
        for (int pass = 0; pass < times; pass++) {
            double[] was = at.clone();
            for (int i = 0; i < n; i++) {
                for (int k = 0; k < 3; k++) {
                    at[i * 3 + k] = (was[Math.floorMod(i - 1, n) * 3 + k] + 2 * was[i * 3 + k] + was[(i + 1) % n * 3 + k]) / 4;
                }
            }
        }
    }

    private static double length(double[] at) {
        int n = at.length / 3;
        double l = 0;
        for (int i = 0; i < n; i++) {
            int o = (i + 1) % n;
            l += Deep.far(at[o * 3] - at[i * 3], 0, at[o * 3 + 2] - at[i * 3 + 2]);
        }
        return l;
    }
}
