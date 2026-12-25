package com.example.abyss.mob;

import com.example.abyss.life.Affine;

/** Any number of legs under a body, each of two pieces: their feet stand where they were put ({@link Gait}), and the body goes up and down with them. */
final class Legs {

    /**
     * One leg.
     *
     * @param sx where its sole is in the drawing
     * @param bx which way its knee goes
     * @param group which others it steps with
     */
    record Leg(int upper, int lower, float sx, float sy, float sz, float bx, float by, float bz, int group) {
    }

    final Leg[] legs;
    final Gait gait;
    private final float scale;
    private float bob;
    private float bobs;
    float lies;
    float wantsLies;
    /** Up on its hind legs, and down on its front. */
    float rears;
    float wantsRears;
    /** It is in the air: nothing to stand on. */
    boolean loose;

    Legs(float scale, Leg... legs) {
        this.legs = legs;
        this.scale = scale;
        float[] feet = new float[legs.length * 3];
        for (int i = 0; i < legs.length; i++) {
            feet[i * 3] = legs[i].sx * scale;
            feet[i * 3 + 1] = legs[i].sz * scale;
            feet[i * 3 + 2] = legs[i].group;
        }
        gait = new Gait(feet);
    }

    /** After the body has moved. @return how many feet came down */
    int tick(Mob m, float dt, float stride, float lift) {
        lies += Math.clamp(wantsLies - lies, -dt * 1.3f, dt * 1.3f);
        rears += (wantsRears - rears) * Math.min(1, dt * 8);
        if (m.falls || m.dead || loose) {
            gait.hang(m.x, m.y, m.z, m.yaw, m.dead ? 0 : 0.1f, dt);
        } else {
            gait.tick(m.pit.world, m.x, m.y, m.z, m.yaw, m.vx, m.vz, dt, stride, lift);
        }
        int put = gait.landed();
        double speed = Math.hypot(m.vx, m.vz);
        if (put > 0) {
            bobs -= Math.min(0.4f, 0.1f * put * (float) Math.min(1, speed / 2));
        }
        bobs += (-bob * 80 - bobs * 11) * dt;
        bob += bobs * dt * 1.6f;
        return put;
    }

    /** Stands the first joint over the feet. @param sinks how much of its height it goes down by when it lies */
    Affine body(Deep m, double cx, double cy, double cz, float alpha, float sinks) {
        double px = Mob.mix(m.wasX, m.x, alpha);
        double py = Mob.mix(m.wasY, m.y, alpha);
        double pz = Mob.mix(m.wasZ, m.z, alpha);
        double front = 0;
        double back = 0;
        int nf = 0;
        int nb = 0;
        float far = 0;
        for (int i = 0; i < legs.length; i++) {
            double fy = gait.foot(i, alpha)[1];
            if (legs[i].sz >= 0) {
                front += fy;
                nf++;
            } else {
                back += fy;
                nb++;
            }
            far = Math.max(far, Math.abs(legs[i].sz) * 2 * scale);
        }
        boolean loose = m.falls || m.dead || this.loose;
        double tilt = loose || nf == 0 || nb == 0 ? 0 : Math.clamp((front / nf - back / nb) / Math.max(0.3, far), -0.6, 0.6);
        double under = loose ? py : Math.clamp((front + back) / legs.length, py - 0.6 - scale * 8, py + 0.6 + scale * 8);
        float[] pivot = m.rig.figure.pivot(0);
        Affine b = m.rig.at[0].stand((float) (px - cx), (float) (under - cy), (float) (pz - cz), (float) Mob.turned(m.wasYaw, m.yaw, alpha), scale);
        m.fallen(b, pivot[1]).move(pivot[0], pivot[1] * (1 - lies * sinks) + bob / scale, pivot[2]);
        return b.pitch((float) (-Math.atan(tilt) - rears + m.flinch * 0.25));
    }

    /** Bends every leg to where its foot stands; to be called once all they hang on is in its place. */
    void reach(Deep m, double cx, double cy, double cz, float alpha) {
        Rig r = m.rig;
        for (int i = 0; i < legs.length; i++) {
            Leg l = legs[i];
            double[] f = gait.foot(i, alpha);
            float tx = (float) (f[0] - cx);
            float ty = (float) (f[1] - cy);
            float tz = (float) (f[2] - cz);
            boolean lost = m.flesh != null && m.flesh.level(Hurtable.LEGS + i) > 2;
            if (m.dead || m.falls || loose || lost) {
                float[] w = r.where(0, l.sx * 0.9f, l.sy + (m.dead ? 2 : 5), l.sz * 0.95f);
                tx = w[0];
                ty = w[1];
                tz = w[2];
            } else if (rears > 0.05f && l.sz >= 0) {
                float[] w = r.where(0, l.sx, l.sy + 6, l.sz + 6);
                float k = Math.min(1, rears * 2.5f);
                tx += (w[0] - tx) * k;
                ty += (w[1] - ty) * k;
                tz += (w[2] - tz) * k;
            }
            r.reach(l.upper, l.lower, new float[]{l.sx, l.sy, l.sz}, tx, ty + l.sy * scale, tz, l.bx, l.by, l.bz);
        }
    }
}
