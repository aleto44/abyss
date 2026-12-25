package com.example.abyss.mob;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Footing;

/**
 * Four long legs with springs in them. Slowly, it walks: one foot after the other, the body rocking over them. Any faster, and it goes in bounds: both hind feet push
 * it off together, it stretches, comes down on its front feet, folds, and the hind ones come through under it. The body's height and its slant follow from where in a
 * bound it is, and the neck and the tail come after the body, a moment late, as what hangs on springs does. A foot that is on the ground stays where it is.
 */
final class Bound {

    private static final float TWO_PI = 6.2831855f;
    /** From how many blocks a second on it bounds, and how much slower it has to be to walk again. */
    private static final double FAST = 2.7;

    final Legs.Leg[] legs;
    private final float scale;
    private final double[][] at;
    private final double[][] was;
    private final double[][] from;
    /** How far a foot is on its way, or -1 for one that stands; and how long that takes it. */
    private final float[] way;
    private final float[] lasts;
    private final double[] under;
    private boolean placed;

    private float phase;
    private boolean bounds;
    /** It hops where it stands, so high: 0 for not at all. */
    float dances;
    /** How far it is down on its hocks, 0 to 1, before it goes off. */
    float wantsLow;
    private float low;
    float lies;
    float wantsLies;
    /** Both front feet out before it, 0 to 1. */
    float kicks;
    private float kick;
    private float kickWas;

    private float up;
    private float upWas;
    private float pitch;
    private float pitchWas;
    private float roll;
    private float rollWas;
    private float sink;
    private float sinks;
    private float neck;
    private float necks;
    private float neckWas;
    private float tail;
    private float tails;
    private float tailWas;
    private float lowWas;
    private int landed;

    Bound(float scale, Legs.Leg... legs) {
        this.scale = scale;
        this.legs = legs;
        at = new double[legs.length][3];
        was = new double[legs.length][3];
        from = new double[legs.length][3];
        way = new float[legs.length];
        lasts = new float[legs.length];
        under = new double[legs.length];
        java.util.Arrays.fill(way, -1);
    }

    /** What the neck and the tail do of themselves, in radians, forward and down. */
    float neck(float alpha) {
        return neckWas + (neck - neckWas) * alpha;
    }

    float tail(float alpha) {
        return tailWas + (tail - tailWas) * alpha;
    }

    /** How many feet came down in this tick. */
    int landed() {
        return landed;
    }

    boolean bounding() {
        return bounds;
    }

    private boolean front(int i) {
        return legs[i].sz() >= 0;
    }

    /** Where a foot belongs with the body where that is, and going on for a while. */
    private void home(Mob m, int i, double ahead, double[] out) {
        double c = Math.cos(m.yaw);
        double s = Math.sin(m.yaw);
        double f = legs[i].sz() * scale;
        double l = legs[i].sx() * scale;
        out[0] = m.x + c * f + s * l + m.vx * ahead;
        out[2] = m.z + s * f - c * l + m.vz * ahead;
        double g = Footing.ground(m.pit.world, out[0], m.y + 0.2, out[2], 2, 3);
        out[1] = Double.isNaN(g) ? m.y : g;
    }

    private void puts(Mob m) {
        for (int i = 0; i < legs.length; i++) {
            home(m, i, 0, at[i]);
            under[i] = at[i][1];
            way[i] = -1;
            was[i] = at[i].clone();
        }
        placed = true;
    }

    /** Before anything has moved. */
    private void begins() {
        for (int i = 0; i < legs.length; i++) {
            System.arraycopy(at[i], 0, was[i], 0, 3);
        }
        upWas = up;
        pitchWas = pitch;
        rollWas = roll;
        neckWas = neck;
        tailWas = tail;
        lowWas = low;
        kickWas = kick;
        landed = 0;
    }

    private static float part(float p) {
        return p - (float) Math.floor(p);
    }

    /** Where in a bound, or a walk, a foot comes down, and for how much of it that stands. */
    private float down(int i) {
        boolean left = legs[i].sx() > 0;
        if (bounds) {
            return front(i) ? left ? 0.48f : 0.53f : left ? 0.75f : 0.72f;
        }
        return front(i) ? left ? 0.25f : 0.75f : left ? 0 : 0.5f;
    }

    private float stands() {
        return bounds ? 0.33f : 0.63f;
    }

    /** After the body has moved. */
    void tick(Mob m, float dt) {
        begins();
        if (!placed || Math.abs(at[0][0] - m.x) + Math.abs(at[0][2] - m.z) > 7) {
            puts(m);
        }
        lies += Math.clamp(wantsLies - lies, -dt * 1.6f, dt * 1.6f);
        low += (wantsLow - low) * Math.min(1, dt * 14);
        kick += (kicks - kick) * Math.min(1, dt * 22);
        if (loose(m)) {
            for (int i = 0; i < legs.length; i++) {
                home(m, i, 0, at[i]);
                at[i][1] = m.y;
                way[i] = -1;
            }
            springs(0, 0, m.dead ? 0 : Math.clamp(-m.vy * 0.03f, -0.4f, 0.4f), dt);
            up *= 0.8f;
            pitch *= 0.9f;
            return;
        }
        double speed = Math.hypot(m.vx, m.vz);
        boolean dance = dances > 0 && speed < 0.8;
        if (speed > (bounds ? FAST - 0.6 : FAST) != bounds) {
            bounds = !bounds;
            phase = bounds ? 0.72f : 0.1f; // it gathers, and goes
        }
        boolean goes = speed > 0.35 || dance;
        boolean hop = bounds || dance;
        float lasts = bounds ? (float) Math.clamp(3.3 / speed, 0.42, 0.74) : dance ? 0.52f : (float) Math.clamp(1.5 / Math.max(speed, 0.1), 0.62, 1.5);
        if (goes) {
            phase = part(phase + dt / lasts);
        }
        double[] to = new double[3];
        for (int i = 0; i < legs.length; i++) {
            float duty = stands();
            float p = part(phase - (dance && !bounds ? front(i) ? 0.55f : 0.45f : down(i)));
            if (way[i] < 0) {
                home(m, i, 0, to);
                double off = Math.hypot(to[0] - at[i][0], to[2] - at[i][2]);
                boolean lifts = goes ? dance && !bounds ? p > 0.5f && p < 0.7f : p > duty && p < duty + 0.4f * (1 - duty) || off > 1.1 : off > 0.24 && others(i);
                if (lifts) {
                    way[i] = 0;
                    this.lasts[i] = !goes ? 0.24f : dance && !bounds ? lasts * 0.5f : lasts * (1 - Math.max(p, duty));
                    System.arraycopy(at[i], 0, from[i], 0, 3);
                }
            }
            if (way[i] >= 0) {
                way[i] = Math.min(1, way[i] + dt / Math.max(0.09f, this.lasts[i]));
                // Down where it will stand under the body for as long as it stands, half before and half after.
                home(m, i, goes && !dance ? (1 - way[i]) * this.lasts[i] + lasts * duty * 0.5 : 0, to);
                float u = way[i];
                float e = u * u * (3 - 2 * u);
                double high = (hop ? 0.18 + Math.max(0, up) * 0.85 : goes ? 0.26 : 0.14) * Math.sin(Math.PI * Math.min(1, u * 1.04));
                at[i][0] = from[i][0] + (to[0] - from[i][0]) * e;
                at[i][1] = from[i][1] + (to[1] - from[i][1]) * e + high;
                at[i][2] = from[i][2] + (to[2] - from[i][2]) * e;
                if (u >= 1) {
                    way[i] = -1;
                    under[i] = at[i][1] = to[1];
                    landed++;
                    sinks -= hop ? 0.55f : 0.12f;
                }
            } else if (Math.abs(at[i][1] - m.y) > 3) {
                home(m, i, 0, at[i]);
            }
        }
        float wantUp = 0;
        float wantPitch = 0;
        float wantRoll = 0;
        if (bounds) {
            float high = 0.32f + 0.06f * (float) Math.min(6, speed);
            float u = part(phase - 0.05f);
            wantUp = u < 0.47f ? high * (float) Math.sin(Math.PI * u / 0.47f) : -0.17f * (float) Math.sin(Math.PI * (u - 0.47f) / 0.53f);
            wantPitch = -(0.13f + 0.02f * (float) speed) * (float) Math.cos(TWO_PI * (phase - 0.12f));
        } else if (dance) {
            float u = part(phase);
            wantUp = u < 0.5f ? dances * (float) Math.sin(TWO_PI * u) : -0.12f * (float) Math.sin(TWO_PI * (u - 0.5f));
            wantPitch = -0.05f * (float) Math.cos(TWO_PI * u);
            wantRoll = 0.05f * (float) Math.sin(Math.PI * phase);
        } else if (goes) {
            wantUp = -0.03f + 0.045f * (float) Math.cos(2 * TWO_PI * phase);
            wantPitch = 0.025f * (float) Math.sin(2 * TWO_PI * phase);
            wantRoll = 0.05f * (float) Math.sin(TWO_PI * (phase + 0.1f));
        }
        double turn = Math.IEEEremainder(m.yaw - m.wasYaw, 2 * Math.PI) / dt;
        wantRoll += (float) Math.clamp(turn * speed * 0.012, -0.32, 0.32);
        float quick = Math.min(1, dt * (hop ? 26 : 12));
        float before = up;
        up += (wantUp - up) * quick;
        pitch += (wantPitch - pitch) * quick;
        roll += (wantRoll - roll) * Math.min(1, dt * 9);
        sinks += (-sink * 190 - sinks * 17) * dt;
        sink += sinks * dt;
        springs(pitch, (up - before) / dt, 0, dt);
    }

    /** One at a time, when it only sets its feet right: and never both of a pair. */
    private boolean others(int i) {
        for (int k = 0; k < way.length; k++) {
            if (k != i && way[k] >= 0 && way[k] < 0.6f) {
                return false;
            }
        }
        return true;
    }

    private void springs(float slant, float rises, float hangs, float dt) {
        // The head stays level while the body tips, and is left a little behind when that goes up.
        float to = Math.clamp(-slant * 0.9f + rises * 0.055f + hangs, -0.7f, 0.7f);
        necks += ((to - neck) * 150 - necks * 15) * dt;
        neck += necks * dt;
        to = Math.clamp(-slant * 0.6f - rises * 0.13f - hangs, -0.9f, 0.9f);
        tails += ((to - tail) * 85 - tails * 8) * dt;
        tail += tails * dt;
    }

    double foot(int i, int axis, float alpha) {
        return was[i][axis] + (at[i][axis] - was[i][axis]) * alpha;
    }

    /** How far the body is off its feet, in blocks. */
    float lift() {
        return up;
    }

    /** Whether its feet hang from it, and don't carry it. */
    private static boolean loose(Mob m) {
        return m.falls || m.dead || m instanceof Deep d && d.leapt();
    }

    /** Stands the first joint over the feet. @param sinksBy how much of its height it goes down by when it lies */
    Affine body(Deep m, double cx, double cy, double cz, float alpha, float sinksBy) {
        double py = Mob.mix(m.wasY, m.y, alpha);
        boolean loose = loose(m);
        double front = 0;
        double back = 0;
        for (int i = 0; i < legs.length; i++) {
            if (front(i)) {
                front += under[i] / 2;
            } else {
                back += under[i] / 2;
            }
        }
        float far = Math.abs(legs[0].sz() - legs[2].sz()) * scale;
        double tilt = loose ? 0 : Math.clamp((front - back) / Math.max(0.5, far), -0.5, 0.5);
        double on = loose ? py : Math.clamp((front + back) / 2, py - 0.7, py + 0.7);
        float[] pivot = m.rig.figure.pivot(0);
        Affine b = m.rig.at[0].stand((float) (Mob.mix(m.wasX, m.x, alpha) - cx), (float) ((on + py) / 2 - cy), (float) (Mob.mix(m.wasZ, m.z, alpha) - cz), (float) Mob.turned(m.wasYaw, m.yaw, alpha), scale);
        float l = lowWas + (low - lowWas) * alpha;
        float k = kickWas + (kick - kickWas) * alpha;
        float h = upWas + (up - upWas) * alpha + (loose ? 0 : Math.max(-0.3f, sink));
        m.fallen(b, pivot[1]).move(pivot[0], pivot[1] * (1 - lies * sinksBy - 0.3f * l) + h / scale, pivot[2]);
        return b.pitch((float) -Math.atan(tilt) + pitchWas + (pitch - pitchWas) * alpha + 0.14f * l - 0.5f * k + m.flinch * 0.25f).roll(rollWas + (roll - rollWas) * alpha);
    }

    /** Bends every leg to where its foot is; to be called once all they hang on is in its place. */
    void reach(Deep m, double cx, double cy, double cz, float alpha) {
        Rig r = m.rig;
        float k = kickWas + (kick - kickWas) * alpha;
        for (int i = 0; i < legs.length; i++) {
            Legs.Leg l = legs[i];
            float tx = (float) (foot(i, 0, alpha) - cx);
            float ty = (float) (foot(i, 1, alpha) - cy) + l.sy() * scale;
            float tz = (float) (foot(i, 2, alpha) - cz);
            if (loose(m) || m.flesh != null && m.flesh.level(Hurtable.LEGS + i) > 2) {
                // Trailing, or drawn in to land on.
                float[] w = r.where(0, l.sx() * 0.9f, l.sy() + (m.dead ? 2 : 9), l.sz() * (m.dead ? 0.95f : 0.8f));
                tx = w[0];
                ty = w[1];
                tz = w[2];
            } else if (k > 0.02f && front(i)) {
                float[] w = r.where(0, l.sx() * 0.7f, 33 + (l.sx() > 0 ? 3 : 0), 40);
                tx += (w[0] - tx) * k;
                ty += (w[1] - ty) * k;
                tz += (w[2] - tz) * k;
            }
            r.reach(l.upper(), l.lower(), new float[]{l.sx(), l.sy(), l.sz()}, tx, ty, tz, l.bx(), l.by(), l.bz());
        }
    }
}
