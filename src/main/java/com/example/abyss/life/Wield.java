package com.example.abyss.life;

import com.example.abyss.item.Kind;

import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.rod;

/**
 * How what is fought with lies in the hands: turned to where its blow has it ({@link Swing}), pushed on through the fist or held by its other end as its
 * {@link Weapon.Grip} says, with the place for the other hand. The same for whoever is seen from outside and for the player's own arms. Also what bends
 * and hangs loose: a bow as far as it is drawn, and the end of a flail.
 */
final class Wield {

    private static final float QUARTER = (float) Math.PI / 2;

    private Wield() {
    }

    /** Whether it was made standing up. */
    static boolean along(Things.Thing t) {
        return t.y1() - t.y0() > t.z1() - t.z0();
    }

    /**
     * Turns what lies in a fist to where a blow has it.
     *
     * @param a      where the fist is, and how; then where the thing is
     * @param p      the blow's {@link Swing#pose}, or null for none
     * @param facing which way whoever swings it aims
     */
    static void turn(Affine a, Things.Thing t, Kind kind, float[] p, Affine facing) {
        turn(a, t, kind, p, facing, 0);
    }

    /** The same by somebody who is so low, 0 to 1: a long thing is held level then, or its end would be in the ground before them. */
    static void turn(Affine a, Things.Thing t, Kind kind, float[] p, Affine facing, float low) {
        if (kind == Kind.LAST_WORD || kind == Kind.FAR_FIST) {
            a.pitch(1.426f); // they are worn round the arm, and lie along it
            return;
        }
        float k = p == null ? 0 : p[Swing.SHARE];
        a.pitch(0.35f - low * (1 - k) * Math.clamp(0.7f * (2 * t.reach() - 0.8f), 0f, 0.55f));
        if (k > 0) {
            blade(a, facing, p, k);
        }
        Weapon.Grip g = Weapon.of(kind).grip;
        float pushed = p == null ? 0 : g.push() * p[Swing.PUSH] * k;
        if (along(t)) {
            // What was made upright always points out of the fist, but for a torch, which only does when it is swung.
            float up = t.upright() ? 1 : k;
            a.pitch(QUARTER * (g.turned() ? up - 2 * k : up));
            if (g.turned()) {
                a.turn((float) Math.PI * k);
            }
            a.move(0, (g.turned() ? -1 : 1) * (g.slide() * k + pushed), 0);
        } else {
            if (kind == Kind.SICKLE) {
                a.roll(-QUARTER * k); // its curve goes first
            }
            a.move(0, 0, g.slide() * k + pushed);
        }
    }

    /** Where along a weapon the other hand has it: from the hand that swings it, so many units on. */
    static float[] other(Affine fist, float[] p, Affine facing, float on) {
        float s = scale(fist);
        float l = p[Swing.BLADE];
        float u = p[Swing.BLADE + 1];
        float h = p[Swing.BLADE + 2];
        return new float[]{fist.x + (facing.ax * l + facing.bx * u + facing.cx * h) * on * s, fist.y + (facing.ay * l + facing.by * u + facing.cy * h) * on * s,
                fist.z + (facing.az * l + facing.bz * u + facing.cz * h) * on * s};
    }

    static float scale(Affine a) {
        return (float) Math.sqrt(a.bx * a.bx + a.by * a.by + a.bz * a.bz);
    }

    /** Turns a blade from how it lies in the hand to where its swing has it: its z along the blade, its y along its back. */
    private static void blade(Affine a, Affine facing, float[] p, float k) {
        float scale = scale(a);
        float[] z = {a.cx / scale, a.cy / scale, a.cz / scale};
        float[] y = {a.bx / scale, a.by / scale, a.bz / scale};
        toward(z, facing, p, Swing.BLADE, k);
        toward(y, facing, p, Swing.SPINE, k);
        set(a, y, z, scale);
    }

    /** Has something point along {@code z}, with its {@code y} as near to that as it can be. */
    static void set(Affine a, float[] y, float[] z, float scale) {
        float dot = z[0] * y[0] + z[1] * y[1] + z[2] * y[2];
        for (int i = 0; i < 3; i++) {
            y[i] -= dot * z[i];
        }
        float n = (float) Math.sqrt(y[0] * y[0] + y[1] * y[1] + y[2] * y[2]);
        if (n < 1e-3f) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            y[i] /= n;
        }
        a.ax = (y[1] * z[2] - y[2] * z[1]) * scale;
        a.ay = (y[2] * z[0] - y[0] * z[2]) * scale;
        a.az = (y[0] * z[1] - y[1] * z[0]) * scale;
        a.bx = y[0] * scale;
        a.by = y[1] * scale;
        a.bz = y[2] * scale;
        a.cx = z[0] * scale;
        a.cy = z[1] * scale;
        a.cz = z[2] * scale;
    }

    private static void toward(float[] v, Affine f, float[] p, int at, float k) {
        float l = p[at];
        float u = p[at + 1];
        float h = p[at + 2];
        v[0] += (f.ax * l + f.bx * u + f.cx * h - v[0]) * k;
        v[1] += (f.ay * l + f.by * u + f.cy * h - v[1]) * k;
        v[2] += (f.az * l + f.bz * u + f.cz * h - v[2]) * k;
        float n = Math.max(1e-3f, (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]));
        for (int i = 0; i < 3; i++) {
            v[i] /= n;
        }
    }

    // ------------------------------------------------------------------ a flail

    private static final Figure HANDLE = handle();
    private static final Figure SWIPPLE = swipple();
    /** How far round from the handle its end hangs when nobody swings it, radians. */
    private static final float HANGS = 1.73f;
    /** Where on the handle it is tied, from the fist. */
    static final float TIED = 14.2f;
    /** Where on the loose piece it hits, from there. */
    static final float LOOSE = 11;
    private static final Affine[] ONE = {new Affine()};

    /** Shows a flail in two pieces, the loose one so far behind the other. {@code a}: how the whole of it was turned. */
    static void flail(Stage stage, Affine a, Things.Thing t, float trails, float k, int lod, float open, float x, float y, float z) {
        stage.add(HANDLE, HANDLE.colours(), lod, put(ONE, a), open, x, y, z, 2);
        put(ONE, a);
        ONE[0].move(0, TIED, 0).pitch(HANGS + (trails - HANGS) * k);
        stage.add(SWIPPLE, SWIPPLE.colours(), lod, ONE, open, x, y, z, 2);
    }

    private static Affine[] put(Affine[] to, Affine a) {
        to[0].set(a);
        return to;
    }

    private static Figure handle() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(rod(0, -18, 0, 0, 13, 0, 0.7f), Look.WOOD);
        q.put(rod(0, 12.4f, 0, 0, 14.6f, 0, 0.55f), Look.LEATHER);
        return q.finish(Look.CUBE);
    }

    private static Figure swipple() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(rod(0, 0, 0, 0, 2.6f, 0, 0.5f), Look.LEATHER);
        q.put(rod(0, 2.4f, 0, 0, 15, 0, 1.2f), Look.TIMBER);
        return q.finish(Look.CUBE);
    }

    // ------------------------------------------------------------------ a bow

    private static final int STAGES = 9;
    private static final Figure[] BOWS = new Figure[STAGES * 2];
    /** How far behind the grip the string is when it isn't drawn, and how much further when it is, in units. */
    private static final float STRING = 5.4f;
    private static final float DRAWN = 11.5f;

    /** How far behind the grip the hand on the string is. */
    static float nock(float draw) {
        return STRING + DRAWN * Math.max(0, draw);
    }

    /** Shows a bow drawn so far, with an arrow on it. Its z is the way it shoots. */
    static void bow(Stage stage, Affine a, float draw, boolean arrow, int lod, float open, float x, float y, float z) {
        int i = Math.round(Math.clamp(draw, 0f, 1f) * (STAGES - 1)) + (arrow ? STAGES : 0);
        if (BOWS[i] == null) {
            BOWS[i] = bow(i % STAGES / (float) (STAGES - 1), arrow);
        }
        stage.add(BOWS[i], BOWS[i].colours(), lod, put(ONE, a), open, x, y, z, 2);
    }

    /** Shows what is tied to an arrow. {@code a}: at the arrow's point, its z the way that points. */
    static void tied(Stage stage, Affine a, com.example.abyss.item.Kind k, float open, float x, float y, float z) {
        Figure f = k == com.example.abyss.item.Kind.TORCH ? BURNS : k == com.example.abyss.item.Kind.COIL ? ROPED : THORNED;
        stage.add(f, f.colours(), 0, put(TIES, a), open, x, y, z, 2);
    }

    /** The same on a bow that is drawn so far. {@code a}: how the bow is turned. */
    static void tied(Stage stage, Affine a, float draw, com.example.abyss.item.Kind k, float open, float x, float y, float z) {
        put(ONE, a);
        ONE[0].move(1, 0.3f, 19.6f - nock(draw));
        tied(stage, ONE[0], k, open, x, y, z);
    }

    private static final Affine[] TIES = {new Affine()};
    private static final Figure BURNS = tied(0), ROPED = tied(1), THORNED = tied(2);

    private static Figure tied(int what) {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        switch (what) {
            case 0 -> {
                q.put(Sculpt.egg(0, 0, -4.2f, 1.7f, 1.7f, 2.6f), 0x3a2f28);
                q.put(Sculpt.egg(0, 1.3f, -3.6f, 1.6f, 1.9f, 2.2f), Sculpt.glow(0xff9a3c, 1));
                q.put(Sculpt.egg(0, 2.8f, -4.4f, 0.8f, 1.6f, 1), Sculpt.glow(0xffd277, 1));
                q.put(rod(0, 0, -7.4f, 0, 0, -6.6f, 1), Look.ROPE);
            }
            case 1 -> {
                for (int i = 0; i < 4; i++) {
                    q.put(rod(0, -0.2f, -3.6f - i * 1.3f, 0, 0.2f, -3.2f - i * 1.3f, 1.25f), i % 2 == 0 ? Look.ROPE : 0x8f7647);
                }
                q.put(rod(0, -1, -7.6f, 0.4f, -5.5f, -9.4f, 0.5f), Look.ROPE);
                q.put(rod(0.4f, -5.5f, -9.4f, 0, -11, -12.6f, 0.5f), 0x8f7647);
            }
            default -> {
                q.put(Sculpt.egg(0, 0, -4.6f, 1.5f, 1.5f, 2), 0x4f5c33);
                for (int i = 0; i < 7; i++) {
                    double t = i * 2.4;
                    float z = -3.2f - i * 0.45f;
                    q.put(rod(0, 0, z, (float) Math.cos(t) * 2.8f, (float) Math.sin(t) * 2.8f, z - 0.8f, 0.45f, 0.3f), 0x7c6a45);
                }
            }
        }
        return q.finish(Look.CUBE);
    }

    private static Figure bow(float d, boolean arrow) {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        float nock = -nock(d);
        for (int s = -1; s <= 1; s += 2) {
            // It bends more towards its ends, which come together.
            float ky = s * (9 - 0.7f * d);
            float kz = -1.6f - 1.8f * d;
            float ty = s * (15 - 2.6f * d);
            float tz = -5 - 4.6f * d;
            q.put(rod(0, 0, 0, 0, ky, kz, 0.8f, 0.6f), Look.WOOD);
            q.put(rod(0, ky, kz, 0, ty, tz, 0.6f, 0.55f), Look.WOOD);
            q.put(rod(0, 0, nock, 0, ty, tz, 0.3f), Look.WHITE);
        }
        q.put(rod(0, -1.6f, 0, 0, 1.6f, 0, 1), Look.LEATHER);
        if (arrow) {
            q.put(box(0.7f, 0, nock, 1.3f, 0.65f, nock + 17), Look.WOOD);
            q.put(box(0.7f, -1.3f, nock, 1.3f, 1.9f, nock + 3.5f), Look.WHITE);
            q.put(box(0.7f, -0.6f, nock + 17, 1.3f, 1.3f, nock + 18.3f), Look.IRON);
            q.put(box(0.7f, 0, nock + 18.3f, 1.3f, 0.65f, nock + 19.6f), Look.IRON);
        }
        return q.finish(Look.CUBE);
    }

    /** Has something at a place point where somebody aims, a little aslant as a bow is held. */
    static void aims(Affine a, float x, float y, float z, Affine facing, float scale, float lean) {
        float[] f = {facing.cx, facing.cy, facing.cz};
        float[] u = {facing.bx - lean * facing.ax, facing.by - lean * facing.ay, facing.bz - lean * facing.az};
        set(a, u, f, scale);
        a.x = x;
        a.y = y;
        a.z = z;
    }
}
