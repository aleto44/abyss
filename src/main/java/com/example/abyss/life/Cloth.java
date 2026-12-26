package com.example.abyss.life;

/**
 * What hangs from the hips: a coat, a robe, an apron, armor over them. Standing it is as stiff as any other piece, and this is where that is. Once a knee lifts it, or
 * the ground or a seat is in its way, it is cloth: a net of nodes, {@link #COLUMNS} round them and {@link #ROWS} down, hung from the belt a row after the other. Each
 * falls as far as the cloth is long, and where a leg, the ground or a seat is in its way it goes on along that. It is worked out from how they are just now; whoever moves
 * by themselves has it come after them a little ({@link Was}), so a fold that goes over to the other side of a knee is seen to go there.
 * <p>
 * The figure is made once, as it hangs from somebody who stands. A node says how what was made about it lies now, and what is between nodes goes by the four about it
 * ({@code render/Movers} does it for every corner of every cube, {@link #near} for one place): so whatever is on the cloth, dents, tears, moss, goes along.
 */
public final class Cloth extends Affine {

    public static final int COLUMNS = 14, ROWS = 7, NODES = COLUMNS * ROWS;
    /** How high the upper row is on somebody who stands, in the figure's units; how far apart they are; and how much deeper than wide a coat is. */
    public static final float TOP = 30, APART = 4.8f, DEEP = 0.75f;
    /** Where the piece turns, as the figure has it. */
    private static final float PIVOT = 28;
    /** Half as wide as the narrowest coat there is, at the belt, and what it gets wider by with each unit down. */
    private static final float WIDE = 5.7f, WIDENS = 0.13f;
    /** Half how thick a leg is with cloth over it: at the hip, the knee and the ankle. */
    private static final float HIP = 4.1f, KNEE = 4.4f, ANKLE = 3.8f;
    /** Cloth on the ground is so high, and the cloth of somebody who sits so far below their hips and up to so far before them. */
    private static final float GROUND = 0.8f, SEAT = 4.2f, EDGE = 3.4f;
    /** How far the thickest cape stands out from it. */
    private static final float THICK = 8;
    private static final float[] SIN = new float[COLUMNS], COS = new float[COLUMNS];

    static {
        for (int i = 0; i < COLUMNS; i++) {
            SIN[i] = (float) Math.sin(2 * Math.PI * i / COLUMNS);
            COS[i] = (float) Math.cos(2 * Math.PI * i / COLUMNS);
        }
    }

    /** Whether it is bent just now, and how what was made about each node lies then: three rows of four, as {@link Stage} has them. */
    private boolean bent;
    private float[] nodes;

    // What it is worked out with, in units and as the body stands: where nodes are, and were made; the legs, each a line of three points.
    private static final class Work {
        final float[] at = new float[NODES * 3];
        final float[] made = new float[NODES * 3];
        final float[] stiff = new float[NODES * 3];
        final float[] legs = new float[18];
        final float[] p = new float[3];
        final float[] n = new float[3];
        final float[] a = new float[9];
        final float[] b = new float[9];
        final float[] hung = new float[12];
        final float[] down = new float[3];
        /** Where in {@link #legs} the thigh is that was in the way, or -1. */
        int thigh;
    }

    /** Where somebody's cloth was a moment ago. */
    static final class Was {
        private float[] at;
        /** Where it is going, and for how long yet that will do. */
        private float[] to;
        private float due;
        private boolean known;
    }

    /** How fast it comes after them: so much of the way in a second, over and over. */
    private static final float FOLLOWS = 18;
    /** And no faster than so many units in a second. */
    private static final float FASTEST = 4.5f / Look.UNIT;

    /** For somebody further off it is worked out anew so many seconds apart. */
    private static final float OFTEN = 0.05f;

    private static final ThreadLocal<Work> WORK = ThreadLocal.withInitial(Work::new);

    public boolean bent() {
        return bent;
    }

    /** Of all nodes, a row after the other, each from before them round over their left. */
    public float[] nodes() {
        return nodes;
    }

    @Override
    public Affine set(Affine o) {
        super.set(o);
        bent = false;
        if (o instanceof Cloth c && c.bent) {
            bent = true;
            nodes = nodes == null ? new float[NODES * 12] : nodes;
            System.arraycopy(c.nodes, 0, nodes, 0, nodes.length);
        }
        return this;
    }

    @Override
    public Affine scale(float s) {
        bent &= s != 0;
        return super.scale(s);
    }

    @Override
    Affine along(Affine was, Affine now, float scale) {
        if (bent) {
            // Every node lies on a body that is turned over as a whole.
            Affine one = new Affine();
            for (int o = 0; o < nodes.length; o += 12) {
                read(one, o);
                one.along(was, now, scale);
                write(one, o);
            }
        }
        return super.along(was, now, scale);
    }

    private void read(Affine to, int o) {
        to.ax = nodes[o];
        to.bx = nodes[o + 1];
        to.cx = nodes[o + 2];
        to.x = nodes[o + 3];
        to.ay = nodes[o + 4];
        to.by = nodes[o + 5];
        to.cy = nodes[o + 6];
        to.y = nodes[o + 7];
        to.az = nodes[o + 8];
        to.bz = nodes[o + 9];
        to.cz = nodes[o + 10];
        to.z = nodes[o + 11];
    }

    private void write(Affine a, int o) {
        nodes[o] = a.ax;
        nodes[o + 1] = a.bx;
        nodes[o + 2] = a.cx;
        nodes[o + 3] = a.x;
        nodes[o + 4] = a.ay;
        nodes[o + 5] = a.by;
        nodes[o + 6] = a.cy;
        nodes[o + 7] = a.y;
        nodes[o + 8] = a.az;
        nodes[o + 9] = a.bz;
        nodes[o + 10] = a.cz;
        nodes[o + 11] = a.z;
    }

    /** How a piece lies about a place on it, given as the figure was made: the piece itself, but for cloth that is bent. */
    public static Affine near(Affine piece, float x, float y, float z) {
        if (!(piece instanceof Cloth c) || !c.bent) {
            return piece;
        }
        float[] m = new float[12];
        weigh(c.nodes, 0, x, y, z, m);
        Affine a = new Affine();
        a.ax = m[0];
        a.bx = m[1];
        a.cx = m[2];
        a.ay = m[4];
        a.by = m[5];
        a.cy = m[6];
        a.az = m[8];
        a.bz = m[9];
        a.cz = m[10];
        a.x = m[3] + m[1] * PIVOT;
        a.y = m[7] + m[5] * PIVOT;
        a.z = m[11] + m[9] * PIVOT;
        return a;
    }

    /** The four nodes about a place, each as much as it is near: what the vertex shader does. */
    static void weigh(float[] nodes, int from, float x, float y, float z, float[] out) {
        float u = (float) (Math.atan2(x * DEEP, z) / (2 * Math.PI)) * COLUMNS;
        float v = Math.clamp((TOP - y) / APART, 0, ROWS - 1.001f);
        int i = (int) Math.floor(u);
        int j = (int) v;
        java.util.Arrays.fill(out, 0);
        for (int k = 0; k < 4; k++) {
            float w = ((k & 1) == 0 ? 1 - u + i : u - i) * ((k & 2) == 0 ? 1 - v + j : v - j);
            int o = from + ((j + (k >> 1)) * COLUMNS + Math.floorMod(i + (k & 1), COLUMNS)) * 12;
            for (int c = 0; c < 12; c++) {
                out[c] += w * nodes[o + c];
            }
        }
    }

    // ------------------------------------------------------------------ hanging

    /**
     * Hangs it on somebody, if it has to bend; it is where it would be if it didn't.
     *
     * @param body   the ground they are on, as they stand, in units
     * @param at     their joints
     * @param to     how far down it goes, as the figure was made, and {@code girth} how wide it is beside a plain coat
     * @param falls  how much what is down is down for it, too, 0 to 1: not for somebody who lies on their back, or goes head over heels
     * @param tucked whether they are in a roll: it goes round their legs, which are drawn up
     * @param seated whether they are on a seat, 0 to 1
     * @param was    where it was, if somebody knows, {@code dt} seconds ago
     * @param far    how far off they are, from 0 for near to 1: then it is worked out less often, and not for every step
     */
    void hang(Affine body, Affine[] at, float to, float girth, float falls, boolean tucked, boolean ground, float seated, Was was, float dt, float far) {
        bent = false;
        boolean known = was != null && was.known && !tucked;
        if (was != null) {
            was.known = false;
        }
        if (to > 26) {
            return; // nothing that hangs
        }
        Work w = WORK.get();
        float n = 1 / (body.bx * body.bx + body.by * body.by + body.bz * body.bz);
        float lifts = 0;
        float through = 0;
        for (int s = 0; s < 2; s++) {
            Affine thigh = at[s == 0 ? Look.HIP_L : Look.HIP_R];
            Affine shin = at[s == 0 ? Look.KNEE_L : Look.KNEE_R];
            place(body, n, thigh.x, thigh.y, thigh.z, w.legs, s * 9);
            place(body, n, shin.x, shin.y, shin.z, w.legs, s * 9 + 3);
            place(body, n, shin.x - 12 * shin.bx, shin.y - 12 * shin.by, shin.z - 12 * shin.bz, w.legs, s * 9 + 6);
            // How far the thigh is from where the cloth hangs: at a walk it has room in it.
            lifts = Math.max(lifts, 1 - (thigh.bx * bx + thigh.by * by + thigh.bz * bz) * n);
            // And how far the shin comes through it, if it goes down that far: a small thing, for whoever is near.
            for (int k = 6; k <= 12 && far < 1; k += 6) {
                float px = shin.x - k * shin.bx - x;
                float py = shin.y - k * shin.by - y;
                float pz = shin.z - k * shin.bz - z;
                float up = (px * bx + py * by + pz * bz) * n + PIVOT;
                float wide = (WIDE + (TOP - up) * WIDENS) * girth * DEEP;
                through = up < to ? through : Math.max(through, Math.abs(px * cx + py * cy + pz * cz) * n + (k == 6 ? KNEE : ANKLE) - wide);
            }
        }
        place(body, n, x, y, z, w.p, 0);
        float hipX = w.p[0];
        float hipY = w.p[1];
        float hipZ = w.p[2];
        float drags = ground ? 1 - (hipY - PIVOT + to) : 0;
        // Its upper edge goes with their back: bent over it would come apart from what is above it.
        Affine back = at[Look.WAIST];
        float bows = 1 - (back.bx * bx + back.by * by + back.bz * bz) * n;
        float much = Math.max(Pose.ramp(bows, 0.004f, 0.06f), Math.max(Math.max(Pose.ramp(lifts, 0.13f, 0.38f), (1 - far) * Pose.ramp(through, 0, 1.5f)), Pose.ramp(drags, 0.5f, 3)));
        if (much <= 0) {
            return;
        }
        // It comes up under their cloth as they let themselves down on it.
        float sits = Pose.ramp(seated, 0.05f, 0.8f);
        float seat = sits <= 0 ? -99 : (hipY - SEAT) * sits;
        float edge = hipZ + EDGE;
        // As it was made, and as it would be stiff.
        // One more than it has, or its hem would turn with every little thing.
        int rows = Math.min(ROWS, (int) Math.ceil((TOP - to) / APART) + 2);
        for (int j = 0, o = 0; j < rows; j++) {
            float down = j * APART;
            float wide = (WIDE + down * WIDENS) * girth;
            for (int i = 0; i < COLUMNS; i++, o += 3) {
                float px = w.made[o] = wide * SIN[i];
                float py = w.made[o + 1] = TOP - down;
                float pz = w.made[o + 2] = wide * DEEP * COS[i];
                py -= PIVOT;
                place(body, n, x + ax * px + bx * py + cx * pz, y + ay * px + by * py + cy * pz, z + az * px + bz * py + cz * pz, w.stiff, o);
            }
        }
        for (int i = 0; i < COLUMNS; i++) {
            float px = w.made[i * 3];
            float pz = w.made[i * 3 + 2];
            place(body, n, back.x + back.ax * px + back.cx * pz, back.y + back.ay * px + back.cy * pz, back.z + back.az * px + back.cz * pz, w.at, i * 3);
        }
        float[] g = w.down;
        for (int c = 0; c < 3; c++) {
            g[c] = tucked ? (w.legs[3 + c] - w.legs[c] + w.legs[12 + c] - w.legs[9 + c]) / 24 : c == 1 ? -1 : 0;
        }
        boolean does = known && far > 0 && was.due > 0;
        if (does) {
            was.due -= dt;
            System.arraycopy(was.to, COLUMNS * 3, w.at, COLUMNS * 3, (rows - 1) * COLUMNS * 3);
        }
        for (int j = 1; j < rows && !does; j++) {
            for (int i = 0; i < COLUMNS; i++) {
                falls(w, i, j, tucked ? 1 : falls, tucked, ground, sits, seat, edge);
            }
            // Cloth gives a little across, and no more: between two knees it hangs from both.
            for (int turn = 0; turn < 3; turn++) {
                for (int i = 0; i < COLUMNS; i++) {
                    ties(w, j, i, (i + 1) % COLUMNS);
                }
                for (int i = 0; i < COLUMNS; i++) {
                    settles(w, i, j, true, ground, seat, edge);
                }
            }
        }
        if (was != null && !does) {
            was.to = was.to == null ? new float[NODES * 3] : was.to;
            System.arraycopy(w.at, 0, was.to, 0, w.at.length);
            was.due = OFTEN;
        }
        if (known) {
            float k = 1 - (float) Math.exp(-FOLLOWS * dt);
            for (int o = COLUMNS * 3; o < rows * COLUMNS * 3; o += 3) {
                float dx = w.at[o] - was.at[o];
                float dy = w.at[o + 1] - was.at[o + 1];
                float dz = w.at[o + 2] - was.at[o + 2];
                float by = Math.min(k, FASTEST * dt / Math.max(1e-3f, (float) Math.sqrt(dx * dx + dy * dy + dz * dz)));
                w.at[o] = was.at[o] + dx * by;
                w.at[o + 1] = was.at[o + 1] + dy * by;
                w.at[o + 2] = was.at[o + 2] + dz * by;
            }
            // On its way over a knee it may be in that for a moment, or it would never get there.
            for (int j = 1; j < rows; j++) {
                for (int i = 0; i < COLUMNS; i++) {
                    settles(w, i, j, false, ground, seat, edge);
                }
            }
        }
        if (was != null) {
            was.at = was.at == null ? new float[NODES * 3] : was.at;
            System.arraycopy(w.at, 0, was.at, 0, w.at.length);
            was.known = true;
        }
        lays(w, rows, body, back, much, ground ? 0 : -99, seat, edge);
        bent = true;
    }

    /** Where a place is as the body has it. */
    private static void place(Affine body, float n, float x, float y, float z, float[] to, int o) {
        float dx = x - body.x;
        float dy = y - body.y;
        float dz = z - body.z;
        to[o] = (dx * body.ax + dy * body.ay + dz * body.az) * n;
        to[o + 1] = (dx * body.bx + dy * body.by + dz * body.bz) * n;
        to[o + 2] = (dx * body.cx + dy * body.cy + dz * body.cz) * n;
    }

    /** One node, from the one over it: down, and where that is barred, along what bars it. */
    private static void falls(Work w, int i, int j, float falls, boolean tucked, boolean ground, float sits, float seat, float edge) {
        int o = (j * COLUMNS + i) * 3;
        int up = o - COLUMNS * 3;
        float[] at = w.at;
        float dx = w.stiff[o] - w.stiff[up];
        float dy = w.stiff[o + 1] - w.stiff[up + 1];
        float dz = w.stiff[o + 2] - w.stiff[up + 2];
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        // Down it is for the cloth and not only for them, with what it is cut wider by.
        float sx = w.stiff[i * 3] - (w.stiff[0] + w.stiff[COLUMNS / 2 * 3]) / 2;
        float sz = w.stiff[i * 3 + 2] - (w.stiff[2] + w.stiff[COLUMNS / 2 * 3 + 2]) / 2;
        float out = Math.max(1e-3f, (float) Math.sqrt(sx * sx + sz * sz));
        sx /= out;
        sz /= out;
        float wide = tucked ? 0 : 0.12f;
        dx = Pose.mix(dx / l, w.down[0] + wide * sx, 0.8f * falls);
        dy = Pose.mix(dy / l, w.down[1], 0.8f * falls);
        dz = Pose.mix(dz / l, w.down[2] + wide * sz, 0.8f * falls);
        // On a seat it goes under them and along their thighs, and not out over it.
        sx *= 1 - 0.85f * sits;
        sz = Pose.mix(sz, 1, sits);
        float sy = 0;
        if (tucked) {
            sx = w.down[0];
            sy = w.down[1];
            sz = w.down[2];
        }
        float px = at[up];
        float py = at[up + 1];
        float pz = at[up + 2];
        for (int turn = 0; turn < 4; turn++) {
            float d = 1 / Math.max(1e-4f, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
            dx *= d;
            dy *= d;
            dz *= d;
            w.p[0] = px + dx * l;
            w.p[1] = py + dy * l;
            w.p[2] = pz + dz * l;
            float deep = barred(w, i, true, ground, seat, edge);
            if (deep <= 0) {
                break;
            }
            float nx = w.n[0];
            float ny = w.n[1];
            float nz = w.n[2];
            // What is left of the way once it doesn't go in; and if that is little, or back in under them, it slips outwards.
            float in = dx * nx + dy * ny + dz * nz;
            dx -= Math.min(0, in) * nx;
            dy -= Math.min(0, in) * ny;
            dz -= Math.min(0, in) * nz;
            float bx = sx;
            float by = sy;
            float bz = sz;
            if (w.thigh >= 0) {
                // On a thigh that is up it goes along that, and over the knee.
                int t = w.thigh;
                float raised = Math.clamp(1 + (w.legs[t + 4] - w.legs[t + 1]) / 12, 0f, 1f);
                bx = Pose.mix(bx, (w.legs[t + 3] - w.legs[t]) / 12, raised);
                by = Pose.mix(by, (w.legs[t + 4] - w.legs[t + 1]) / 12, raised);
                bz = Pose.mix(bz, (w.legs[t + 5] - w.legs[t + 2]) / 12, raised);
            }
            float side = bx * nx + by * ny + bz * nz;
            bx -= side * nx;
            by -= side * ny;
            bz -= side * nz;
            float back = dx * bx + dy * by + dz * bz;
            float slips = 0.35f + 0.9f * Math.max(0, -back) + 0.5f * Math.max(0, 1 - (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
            slips *= Math.min(1, deep / 1.5f); // little by little, or it would leap as it comes to touch
            float over = deep / l;
            dx += slips * bx + over * nx;
            dy += slips * by + over * ny;
            dz += slips * bz + over * nz;
        }
        at[o] = w.p[0];
        at[o + 1] = w.p[1];
        at[o + 2] = w.p[2];
    }

    private static void ties(Work w, int j, int i, int k) {
        int a = (j * COLUMNS + i) * 3;
        int b = (j * COLUMNS + k) * 3;
        float most = 1.6f * far(w.made, a, b);
        float is = far(w.at, a, b);
        if (is > most) {
            float by = 0.5f * (is - most) / is;
            for (int c = 0; c < 3; c++) {
                float d = (w.at[b + c] - w.at[a + c]) * by;
                w.at[a + c] += d;
                w.at[b + c] -= d;
            }
        }
    }

    /** Out of what it was drawn into, and as far from the one over it as it is long. */
    private static void settles(Work w, int i, int j, boolean legs, boolean ground, float seat, float edge) {
        int o = (j * COLUMNS + i) * 3;
        int up = o - COLUMNS * 3;
        System.arraycopy(w.at, o, w.p, 0, 3);
        float deep = barred(w, i, legs, ground, seat, edge);
        for (int c = 0; c < 3; c++) {
            w.at[o + c] += deep > 0 ? w.n[c] * deep : 0;
        }
        float is = far(w.at, o, up);
        float l = far(w.made, o, up);
        for (int c = 0; c < 3 && is > l; c++) {
            w.at[o + c] = w.at[up + c] + (w.at[o + c] - w.at[up + c]) * l / is;
        }
    }

    private static float far(float[] p, int a, int b) {
        float x = p[a] - p[b];
        float y = p[a + 1] - p[b + 1];
        float z = p[a + 2] - p[b + 2];
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    /** How deep the place looked at is in what is furthest in its way, and in {@code n} the way out. */
    private static float barred(Work w, int i, boolean legs, boolean ground, float seat, float edge) {
        float x = w.p[0];
        float y = w.p[1];
        float z = w.p[2];
        float most = 0;
        w.thigh = -1;
        for (int s = 0; s < 18 && legs; s += 9) {
            for (int k = 0; k < 6; k += 3) {
                float ax = w.legs[s + k];
                float ay = w.legs[s + k + 1];
                float az = w.legs[s + k + 2];
                float bx = w.legs[s + k + 3] - ax;
                float by = w.legs[s + k + 4] - ay;
                float bz = w.legs[s + k + 5] - az;
                float t = Math.clamp(((x - ax) * bx + (y - ay) * by + (z - az) * bz) / 144f, 0f, 1f);
                float dx = x - ax - bx * t;
                float dy = y - ay - by * t;
                float dz = z - az - bz * t;
                float r = k == 0 ? HIP + (KNEE - HIP) * t : KNEE + (ANKLE - KNEE) * t;
                float level = (float) Math.sqrt(bx * bx + bz * bz) / 12;
                if (k == 0 && COS[i] > 0.2f && by > -5 && level > 0.2f && t > 0 && t < 1) {
                    // A thigh that is up has what hangs before them on it: there is no way out below. How far to the side of it, and over it.
                    float side = (dx * bz - dz * bx) / (12 * level);
                    float over = dy / level;
                    if (Math.abs(side) < r) {
                        float top = (float) Math.sqrt(r * r - side * side);
                        if (top - over > most) {
                            most = top - over;
                            w.thigh = s;
                            w.n[0] = -by / 12 * bx / (12 * level);
                            w.n[1] = level;
                            w.n[2] = -by / 12 * bz / (12 * level);
                        }
                        continue;
                    }
                }
                float d = dx * dx + dy * dy + dz * dz;
                if (d < (r - most) * (r - most) && r > most) {
                    d = Math.max(1e-3f, (float) Math.sqrt(d));
                    most = r - d;
                    w.thigh = k == 0 ? s : -1;
                    w.n[0] = dx / d;
                    w.n[1] = dy / d;
                    w.n[2] = dz / d;
                }
            }
        }
        if (z < edge && seat - y > most) {
            // It lies on the seat, under them and beside them.
            most = seat - y;
            w.thigh = -1;
            w.n[0] = w.n[2] = 0;
            w.n[1] = 1;
        }
        if (ground && GROUND - y > most) {
            most = GROUND - y;
            w.thigh = -1;
            w.n[0] = w.n[2] = 0;
            w.n[1] = 1;
        }
        return most;
    }

    // ------------------------------------------------------------------ what comes of it

    /** Works out how what was made about each node lies now, from its neighbours. */
    private void lays(Work w, int rows, Affine body, Affine back, float much, float floor, float seat, float edge) {
        nodes = nodes == null ? new float[NODES * 12] : nodes;
        // As it is stiff.
        float[] h = w.hung;
        h[0] = ax;
        h[1] = bx;
        h[2] = cx;
        h[3] = x - bx * PIVOT;
        h[4] = ay;
        h[5] = by;
        h[6] = cy;
        h[7] = y - by * PIVOT;
        h[8] = az;
        h[9] = bz;
        h[10] = cz;
        h[11] = z - bz * PIVOT;
        float[] b = {back.ax, back.bx, back.cx, back.x - TOP * back.bx, back.ay, back.by, back.cy, back.y - TOP * back.by, back.az, back.bz, back.cz, back.z - TOP * back.bz};
        for (int j = 0; j < rows; j++) {
            for (int i = 0; i < COLUMNS; i++) {
                int o = (j * COLUMNS + i) * 12;
                if (j == 0) {
                    for (int c = 0; c < 12; c++) {
                        nodes[o + c] = Pose.mix(h[c], b[c], much);
                    }
                    continue;
                }
                frame(w.at, i, j, rows, w.a);
                frame(w.made, i, j, rows, w.b);
                int p = (j * COLUMNS + i) * 3;
                // Where its outside is down it is pressed, however thick it is: more on a seat, with them on it.
                boolean on = w.at[p + 2] < edge && seat > floor;
                float room = (w.at[p + 1] - (on ? seat : floor)) / ((on ? THICK : THICK / 3) * Math.max(1e-3f, -w.a[7]));
                for (int c = 6; c < 9 && room < 1; c++) {
                    w.a[c] *= Math.max(0.05f, room);
                }
                float mx = w.made[p];
                float my = w.made[p + 1];
                float mz = w.made[p + 2];
                // From how it was made to how it lies, as the body has it: one frame times the other the wrong way round.
                float tx = w.at[p];
                float ty = w.at[p + 1];
                float tz = w.at[p + 2];
                for (int c = 0; c < 3; c++) {
                    float m = c == 0 ? mx : c == 1 ? my : mz;
                    float rx = w.a[0] * w.b[c] + w.a[3] * w.b[3 + c] + w.a[6] * w.b[6 + c];
                    float ry = w.a[1] * w.b[c] + w.a[4] * w.b[3 + c] + w.a[7] * w.b[6 + c];
                    float rz = w.a[2] * w.b[c] + w.a[5] * w.b[3 + c] + w.a[8] * w.b[6 + c];
                    tx -= rx * m;
                    ty -= ry * m;
                    tz -= rz * m;
                    nodes[o + c] = Pose.mix(h[c], body.ax * rx + body.bx * ry + body.cx * rz, much);
                    nodes[o + 4 + c] = Pose.mix(h[4 + c], body.ay * rx + body.by * ry + body.cy * rz, much);
                    nodes[o + 8 + c] = Pose.mix(h[8 + c], body.az * rx + body.bz * ry + body.cz * rz, much);
                }
                nodes[o + 3] = Pose.mix(h[3], body.x + body.ax * tx + body.bx * ty + body.cx * tz, much);
                nodes[o + 7] = Pose.mix(h[7], body.y + body.ay * tx + body.by * ty + body.cy * tz, much);
                nodes[o + 11] = Pose.mix(h[11], body.z + body.az * tx + body.bz * ty + body.cz * tz, much);
            }
        }
        // There is nothing further down but for a bit of the hem.
        for (int j = rows; j < ROWS; j++) {
            System.arraycopy(nodes, (rows - 1) * COLUMNS * 12, nodes, j * COLUMNS * 12, COLUMNS * 12);
        }
    }

    /** Across, up and out of the cloth at a node, square to each other. */
    private static void frame(float[] p, int i, int j, int rows, float[] to) {
        int left = (j * COLUMNS + (i + 1) % COLUMNS) * 3;
        int right = (j * COLUMNS + (i + COLUMNS - 1) % COLUMNS) * 3;
        int up = ((j - 1) * COLUMNS + i) * 3;
        int down = (Math.min(j + 1, rows - 1) * COLUMNS + i) * 3;
        float ux = p[up] - p[down];
        float uy = p[up + 1] - p[down + 1];
        float uz = p[up + 2] - p[down + 2];
        float n = 1 / Math.max(1e-4f, (float) Math.sqrt(ux * ux + uy * uy + uz * uz));
        ux *= n;
        uy *= n;
        uz *= n;
        float ax = p[left] - p[right];
        float ay = p[left + 1] - p[right + 1];
        float az = p[left + 2] - p[right + 2];
        float d = ax * ux + ay * uy + az * uz;
        ax -= d * ux;
        ay -= d * uy;
        az -= d * uz;
        n = 1 / Math.max(1e-4f, (float) Math.sqrt(ax * ax + ay * ay + az * az));
        ax *= n;
        ay *= n;
        az *= n;
        to[0] = ax;
        to[1] = ay;
        to[2] = az;
        to[3] = ux;
        to[4] = uy;
        to[5] = uz;
        to[6] = ay * uz - az * uy;
        to[7] = az * ux - ax * uz;
        to[8] = ax * uy - ay * ux;
    }
}
