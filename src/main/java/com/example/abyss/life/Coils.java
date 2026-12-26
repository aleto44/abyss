package com.example.abyss.life;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The Backbone in somebody's hand while it is a whip: a chain of bones that is alive. Left alone it noses about before them, winds itself up their arm and over the
 * shoulder, or down their leg and round the shin, a little at a time, and lets go again. It only ever goes along the way it lies on: out by its tip, and back the way
 * it came until it is all at the hand again. So nothing of it ever passes through anybody, however fast it is called back.
 * <p>
 * Lengths are in the units figures are made in. Main thread only.
 */
public final class Coils {

    private static final int BONES = 19;
    /** How long it is as a blade, drawn together at the hand, and stretched as far as it goes when it isn't thrown. */
    private static final float BLADE = 24;
    private static final float STUB = 4;
    private static final float LONG = 132;
    /** How far the middle of a bone lies off what it is on. */
    private static final float OFF = 1.55f;

    private enum Way {LOOKS, ARM, LEG}

    /** How much of its way it covers. */
    private float out = BLADE;
    private float straight = 1;
    private Way way = Way.LOOKS;
    private Way next = Way.ARM;
    private float length = LONG;
    private double t;
    private double stays;
    private double stay = 2.5;
    private boolean whip;
    private int clicks;
    private final Random random = new Random(7);
    /** How fast whoever has it goes, in blocks a second: what hangs loose trails behind that. */
    public float vx;
    public float vy;
    public float vz;
    /** It is thrown just now, and shown by who throws it. */
    public boolean away;

    /** Whether it is anything else than a blade just now, and so is to be shown bone by bone. */
    public boolean shows() {
        return whip || straight < 1 || out < BLADE - 0.5f || out > BLADE + 0.5f;
    }

    /** Whether it lies round an arm or a leg. */
    public boolean winds() {
        return way != Way.LOOKS && out > 30;
    }

    /** How many bones have clicked into place since this was last asked. */
    public int clicks() {
        int n = clicks;
        clicks = 0;
        return n;
    }

    /** It is a blade, or a whip, from the beginning. */
    public void starts(boolean whip) {
        this.whip = whip;
        way = Way.LOOKS;
        next = Way.ARM;
        straight = whip ? 0 : 1;
        out = whip ? 40 : BLADE;
        stays = 0;
        stay = 2;
    }

    /**
     * A step of it.
     *
     * @param whip whether it is to be a whip
     * @param used whether whoever has it does something with it, so that it has to come away from them at once
     */
    public void tick(float dt, boolean whip, boolean used) {
        t += dt;
        if (this.whip && !whip) {
            stays = 0;
        }
        this.whip = whip;
        if (!whip || used) {
            if (way != Way.LOOKS) {
                // Back along itself, faster the more of it there is.
                out = Math.max(STUB, out - (used ? 260 + 5 * out : 150 + 3.4f * out) * dt);
                if (out <= STUB) {
                    way = Way.LOOKS;
                    stays = 0;
                    stay = 1.2;
                }
                return;
            }
            if (whip) {
                out = toward(out, 44, 420 * dt);
                straight = Math.max(0, straight - dt / 0.12f);
                return;
            }
            if (straight < 1) {
                out = toward(out, Math.min(out, STUB), 420 * dt);
                straight = Math.min(1, straight + dt / 0.1f);
                return;
            }
            // Out of the grip, one bone after the other.
            int had = (int) (out / 2.4f);
            out = toward(out, BLADE, 130 * dt);
            clicks += (int) (out / 2.4f) == had ? 0 : 1;
            return;
        }
        straight = Math.max(0, straight - dt / 0.3f);
        if (way != next) {
            out -= 46 * dt;
            if (out <= STUB) {
                out = STUB;
                way = next;
            }
            stays = 0;
            return;
        }
        float to = way == Way.LOOKS ? 62 : Math.min(LONG, length);
        if (out < to - 0.5f && stays == 0) {
            // It feels its way: a bit, a halt, a bit.
            out += dt * (way == Way.LOOKS ? 40 : 24) * (float) Math.max(0.12, 0.75 + 0.9 * Math.sin(t * 2.3) + 0.3 * Math.sin(t * 5.1));
            return;
        }
        out += (to - 2 + 2 * (float) Math.sin(t * 0.9) - out) * Math.min(1, dt * 2);
        stays += dt;
        if (stays > stay) {
            stays = 0;
            Way was = way;
            next = was == Way.LOOKS ? random.nextInt(5) < 3 ? Way.ARM : Way.LEG : random.nextInt(3) == 0 ? was == Way.ARM ? Way.LEG : Way.ARM : Way.LOOKS;
            stay = next == Way.LOOKS ? 1.5 + 2 * random.nextDouble() : 5 + 5 * random.nextDouble();
        }
    }

    /** It goes there next, for whoever wants to see that: up the arm, else down the leg. */
    public void winds(boolean arm) {
        next = arm ? Way.ARM : Way.LEG;
        stay = 60;
    }

    private static float toward(float from, float to, float by) {
        return from < to ? Math.min(to, from + by) : Math.max(to, from - by);
    }

    // ------------------------------------------------------------------ where it lies on somebody

    /** A place on somebody as they were made: on which piece, and which way is out of them there. */
    private record On(int joint, float x, float y, float z, float nx, float ny, float nz) {
    }

    private Figure known;
    private boolean lefty;
    private final List<On> arm = new ArrayList<>();
    private final List<On> leg = new ArrayList<>();
    private final Affine[] bare = new Affine[Look.JOINTS];

    /** Works out, once for each look, how it goes round what they wear. */
    private void fits(Figure f, boolean left) {
        if (known == f && lefty == left) {
            return;
        }
        known = f;
        lefty = left;
        arm.clear();
        leg.clear();
        int s = left ? 1 : -1;
        int shoulder = left ? Look.SHOULDER_L : Look.SHOULDER_R;
        int elbow = left ? Look.ELBOW_L : Look.ELBOW_R;
        // Up the forearm, over the elbow, up the upper arm, and over the shoulder from behind.
        float turn = 0.2f;
        for (int i = 0; i <= 22; i++) {
            float k = i / 22f;
            around(f, arm, s, s * (9.15f - 0.5f * k), 27.6f + 5.6f * k, 1.4f - 0.9f * k, turn + 5 * k, 2.9f, elbow);
        }
        turn += 5;
        for (int i = 2; i <= 20; i++) {
            float k = i / 20f;
            around(f, arm, s, s * (8.6f - 1.2f * k), 33.4f + 7.6f * k, 0.5f - 0.4f * k, turn + 7.3f * k, 3.1f, shoulder);
        }
        above(f, arm, s * 7.8f, -1.8f, 44, Look.WAIST, shoulder);
        above(f, arm, s * 6.2f, -0.4f, 45, Look.WAIST, shoulder);
        above(f, arm, s * 6, 1.8f, 45, Look.WAIST, shoulder);
        // Down the outside of the thigh, over whatever hangs there, and round the shin.
        int[] over = left ? new int[]{Look.HIPS, Look.SKIRT, Look.HIP_L, Look.KNEE_L} : new int[]{Look.HIPS, Look.SKIRT, Look.HIP_R, Look.KNEE_R};
        int[] shin = left ? new int[]{Look.KNEE_L, Look.CALF_L, Look.FOOT_L} : new int[]{Look.KNEE_R, Look.CALF_R, Look.FOOT_R};
        float hem = 14;
        for (float y = 20; y > 3; y -= 0.5f) {
            if (hit(f, s * 3.3f, y, 0.4f, s, 0, 0, Look.SKIRT) != null) {
                hem = Math.min(hem, y - 1.4f);
            }
        }
        hem = Math.max(hem, 7);
        int n = Math.max(4, Math.round((21 - hem) * 1.4f));
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n;
            around(f, leg, s, s * 3.3f, 21 + (hem - 21) * k, 0.4f, 0.75f * (float) Math.sin(Math.PI * 2 * k), 3.6f, over);
        }
        float round = 2 * (float) Math.PI * (hem > 8.5f ? 2 : 1) + 0.4f; // whole turns: it comes off them on the outside
        n = Math.round(round * 3.4f);
        for (int i = 1; i <= n; i++) {
            float k = i / (float) n;
            around(f, leg, s, s * 3.4f, hem + (2.8f - hem) * k, 0.8f, round * k, 3.1f, shin);
        }
    }

    /** One place more round an axis that goes up and down: from outside straight at it, to where they begin. */
    private void around(Figure f, List<On> to, int s, float x, float y, float z, float turn, float least, int... joints) {
        float dx = s * (float) Math.cos(turn);
        float dz = (float) Math.sin(turn);
        Touch.Spot at = hit(f, x, y, z, dx, 0, dz, joints);
        float r = at == null ? least : Math.max(least - 0.9f, 14 - at.far());
        r = Math.min(r, least + 5) + OFF;
        to.add(new On(at == null ? joints[0] : at.joint(), x + dx * r, y, z + dz * r, dx, 0, dz));
    }

    private void above(Figure f, List<On> to, float x, float z, float least, int... joints) {
        Touch.Spot at = hit(f, x, 42, z, 0, 1, 0, joints);
        to.add(new On(Look.WAIST, x, Math.max(least, at == null ? 0 : 56 - at.far()) + OFF, z, 0, 1, 0));
    }

    /** Where they begin on a line to somewhere in them, from so far that way. */
    private Touch.Spot hit(Figure f, float x, float y, float z, float dx, float dy, float dz, int... joints) {
        for (int j = 0; j < bare.length; j++) {
            bare[j] = new Affine();
            bare[j].hide();
        }
        for (int j : joints) {
            float[] p = f.pivot(j);
            bare[j] = new Affine().move(p[0], p[1], p[2]);
        }
        return Touch.of(f, bare, bare.length, x + dx * 14, y + dy * 14, z + dz * 14, -dx, -dy, -dz, 14);
    }

    // ------------------------------------------------------------------ the way it lies on now

    /** Places it goes through, and which way is out there: six numbers each, from the camera. */
    private final List<float[]> through = new ArrayList<>();
    private float[][] line = new float[0][];
    private float[] far = new float[0];
    private int many;
    private final Affine[] one = {new Affine()};
    private final Affine stands = new Affine();

    private void on(Figure f, Affine[] at, On o, boolean eyes, float yaw, float u) {
        float[] p = f.pivot(o.joint);
        Affine a = Cloth.near(at[o.joint], o.x, o.y, o.z);
        if (eyes && o.joint != (lefty ? Look.ELBOW_L : Look.ELBOW_R)) {
            a = stands.stand(0, -1.62f, 0, yaw, u).move(p[0], p[1], p[2]);
        }
        float x = o.x - p[0];
        float y = o.y - p[1];
        float z = o.z - p[2];
        float n = Wield.scale(a);
        through.add(new float[]{a.x + a.ax * x + a.bx * y + a.cx * z, a.y + a.ay * x + a.by * y + a.cy * z, a.z + a.az * x + a.bz * y + a.cz * z,
                (a.ax * o.nx + a.bx * o.ny + a.cx * o.nz) / n, (a.ay * o.nx + a.by * o.ny + a.cy * o.nz) / n, (a.az * o.nx + a.bz * o.ny + a.cz * o.nz) / n});
    }

    /**
     * Shows it.
     *
     * @param f    whose joints {@code at} are, and as they were made
     * @param grip how the grip lies in the hand, and {@code left} whether that is the left one
     * @param eyes whether this is how they see it themselves: then only the forearm counts of {@code at}
     */
    void show(Stage stage, Figure f, Affine[] at, Affine grip, float yaw, boolean left, boolean eyes, float open) {
        if (away) {
            return;
        }
        float u = Wield.scale(grip);
        float[] g = {grip.cx / u, grip.cy / u, grip.cz / u};
        float[] from = {grip.x + g[0] * 3.4f * u, grip.y + g[1] * 3.4f * u, grip.z + g[2] * 3.4f * u};
        float[] back = {-grip.ax / u, -grip.ay / u, -grip.az / u};
        int s = left ? 1 : -1;
        // Ahead, and out to the side of the hand that has it.
        float ax = (float) Math.cos(yaw);
        float az = (float) Math.sin(yaw);
        float ox = s * az;
        float oz = -s * ax;
        through.clear();
        put(from, 0, 0, 0, back);
        put(from, g[0] * 2.4f * u, g[1] * 2.4f * u, g[2] * 2.4f * u, back);
        if (way == Way.LOOKS) {
            // Loose, with its point up like a snake's head: it looks about.
            double w = t * 1.7;
            float[][] p = {{10, -4, 1}, {14, -12, 3}, {19, -18, 3}, {26, -19, 1}, {32, -13, -1}, {34, -5, 0}};
            for (int i = 0; i < p.length; i++) {
                float k = (i + 1f) / p.length;
                float sway = (float) (4.6 * k * Math.sin(w - 2.6 * k) + 1.6 * Math.sin(w * 1.9 - 4 * k));
                float bob = (float) (3.2 * k * k * Math.sin(w * 0.63 + 1) + 1.1 * Math.sin(w * 1.3 - 3 * k));
                float lag = 1.5f * k * k;
                float fx = Math.clamp(-vx * lag, -16f, 16f);
                float fy = Math.clamp(-vy * lag, -14f, 14f);
                float fz = Math.clamp(-vz * lag, -16f, 16f);
                float ahead = p[i][0];
                float aside = p[i][2] + sway + 3;
                put(from, (ax * ahead + ox * aside + fx) * u, (p[i][1] + bob + fy) * u, (az * ahead + oz * aside + fz) * u, new float[]{0, 1, 0});
            }
        } else {
            fits(f, left);
            List<On> all = way == Way.ARM ? arm : leg;
            // Round before the fist, and in at the wrist from outside; or down past the hand.
            put(from, (ax * 1.6f + ox * 4.4f) * u, -2 * u, (az * 1.6f + oz * 4.4f) * u, new float[]{ox, 0, oz});
            if (way == Way.LEG) {
                put(from, (ax * 1.5f + ox * 5) * u, -9 * u, (az * 1.5f + oz * 5) * u, new float[]{ox, 0, oz});
            }
            int n = eyes && way == Way.ARM ? all.size() - 3 : all.size();
            for (int i = 0; i < n; i++) {
                on(f, at, all.get(i), eyes, yaw, u);
            }
            // The rest of it is off them, and looks about.
            float w1 = (float) Math.sin(t * 1.3);
            float w2 = (float) Math.sin(t * 1.9 + 1);
            float[] end = through.getLast();
            float[] up = {0, 1, 0};
            if (way == Way.LEG) {
                put(end, (ax * 3 + ox * 3.4f) * u, 1.2f * u, (az * 3 + oz * 3.4f) * u, up);
                put(end, (ax * (7 + w2) + ox * (4 + 2 * w1)) * u, (4 + w2) * u, (az * (7 + w2) + oz * (4 + 2 * w1)) * u, up);
                put(end, (ax * (11 + w2) + ox * (4 + 4 * w1)) * u, (8 + 2 * w2) * u, (az * (11 + w2) + oz * (4 + 4 * w1)) * u, up);
            } else if (!eyes) {
                put(end, (ax * 4 + ox * 1.6f) * u, 0.6f * u, (az * 4 + oz * 1.6f) * u, up);
                put(end, (ax * (8 + w2) + ox * (3 + 1.6f * w1)) * u, (2.6f + w2) * u, (az * (8 + w2) + oz * (3 + 1.6f * w1)) * u, up);
                put(end, (ax * (12 + w2) + ox * (4 + 3.4f * w1)) * u, (5.4f + 1.6f * w2) * u, (az * (12 + w2) + oz * (4 + 3.4f * w1)) * u, up);
            }
            // Where it goes from one piece of them to the next it doesn't break.
            for (int r = 0; r < 2; r++) {
                for (int i = 4; i < through.size() - 1; i++) {
                    float[] a = through.get(i - 1);
                    float[] b = through.get(i);
                    float[] c = through.get(i + 1);
                    for (int k = 0; k < 6; k++) {
                        b[k] = 0.5f * b[k] + 0.25f * (a[k] + c[k]);
                    }
                }
            }
        }
        lays(u);
        float k = straight * straight * (3 - 2 * straight);
        float[][] p = new float[BONES + 1][];
        for (int i = 0; i <= BONES; i++) {
            float on = out * i / BONES;
            float[] q = place(on * u);
            for (int c = 0; c < 3; c++) {
                q[c] += (from[c] + g[c] * on * u - q[c]) * k;
                q[c + 3] += (back[c] - q[c + 3]) * k;
            }
            p[i] = q;
        }
        Things.Thing bone = Relics.part(Relics.Part.SPINE_BONE);
        Things.Thing point = Relics.part(Relics.Part.SPINE_POINT);
        Things.Thing cord = Relics.part(Relics.Part.SPINE_CORD);
        for (int i = 0; i < BONES; i++) {
            float[] a = p[i];
            float[] b = p[i + 1];
            float x = b[0] - a[0];
            float y = b[1] - a[1];
            float z = b[2] - a[2];
            float n = (float) Math.sqrt(x * x + y * y + z * z);
            if (n < 1e-5f) {
                continue;
            }
            float[] way = {x / n, y / n, z / n};
            lies(way, a, a[0], a[1], a[2], u);
            one[0].stretch(n / (RelicsArms.BLOCK * u));
            stage.add(cord.figure(), cord.figure().colours(), 0, one, open, a[0], a[1], a[2], 0.6f);
            boolean last = i == BONES - 1;
            float[] m = {(a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2};
            lies(way, a, m[0], m[1], m[2], u * (last ? 1 : 1.04f - 0.017f * i));
            Things.Thing t = last ? point : bone;
            stage.add(t.figure(), t.figure().colours(), 0, one, open, m[0], m[1], m[2], 0.3f);
        }
    }

    private void put(float[] from, float x, float y, float z, float[] out) {
        through.add(new float[]{from[0] + x, from[1] + y, from[2] + z, out[0], out[1], out[2]});
    }

    /** Turns something so that it lies along there with its back outwards. */
    private void lies(float[] way, float[] out, float x, float y, float z, float scale) {
        float d = out[3] * way[0] + out[4] * way[1] + out[5] * way[2];
        float nx = out[3] - way[0] * d;
        float ny = out[4] - way[1] * d;
        float nz = out[5] - way[2] * d;
        float n = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (n < 1e-3f) {
            nx = way[1];
            ny = -way[0];
            nz = 0;
            n = Math.max(1e-3f, (float) Math.hypot(nx, ny));
        }
        Affine a = one[0];
        a.ax = -nx / n * scale;
        a.ay = -ny / n * scale;
        a.az = -nz / n * scale;
        a.cx = way[0] * scale;
        a.cy = way[1] * scale;
        a.cz = way[2] * scale;
        a.bx = way[1] * a.az - way[2] * a.ay;
        a.by = way[2] * a.ax - way[0] * a.az;
        a.bz = way[0] * a.ay - way[1] * a.ax;
        a.x = x;
        a.y = y;
        a.z = z;
    }

    /** One smooth line through all those places, and how far along it each piece of that is. */
    private void lays(float u) {
        many = 0;
        int n = through.size();
        for (int i = 0; i + 1 < n; i++) {
            float[] a = through.get(Math.max(0, i - 1));
            float[] b = through.get(i);
            float[] c = through.get(i + 1);
            float[] d = through.get(Math.min(n - 1, i + 2));
            double far_ = Math.hypot(Math.hypot(c[0] - b[0], c[1] - b[1]), c[2] - b[2]);
            int steps = Math.clamp((int) Math.ceil(far_ / (1.6 * u)), 1, 12);
            for (int k = 0; k < steps; k++) {
                float f = k / (float) steps;
                float[] q = next();
                for (int m = 0; m < 6; m++) {
                    q[m] = 0.5f * (2 * b[m] + (c[m] - a[m]) * f + (2 * a[m] - 5 * b[m] + 4 * c[m] - d[m]) * f * f + (3 * b[m] - a[m] - 3 * c[m] + d[m]) * f * f * f);
                }
            }
        }
        System.arraycopy(through.get(n - 1), 0, next(), 0, 6);
        for (int i = 1; i < many; i++) {
            far[i] = far[i - 1] + (float) Math.hypot(Math.hypot(line[i][0] - line[i - 1][0], line[i][1] - line[i - 1][1]), line[i][2] - line[i - 1][2]);
        }
        length = far[many - 1] / u;
    }

    private float[] next() {
        if (many == line.length) {
            int was = line.length;
            line = java.util.Arrays.copyOf(line, Math.max(128, was * 2));
            far = java.util.Arrays.copyOf(far, line.length);
            for (int i = was; i < line.length; i++) {
                line[i] = new float[6];
            }
        }
        return line[many++];
    }

    /** What is so far along that line. */
    private float[] place(float on) {
        int i = 1;
        while (i < many - 1 && far[i] < on) {
            i++;
        }
        float n = Math.max(1e-6f, far[i] - far[i - 1]);
        float k = (on - far[i - 1]) / n; // past its end it goes straight on
        float[] q = new float[6];
        for (int m = 0; m < 6; m++) {
            q[m] = line[i - 1][m] + (line[i][m] - line[i - 1][m]) * (m > 2 ? Math.min(1, k) : k);
        }
        return q;
    }
}
