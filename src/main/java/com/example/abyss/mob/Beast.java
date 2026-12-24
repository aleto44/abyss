package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;

/** Whatever goes on four legs: its feet stand where they are put, its body goes with them, and it leans into what it does. */
abstract class Beast extends Mob {

    final Gait gait;
    /** Blocks a unit. */
    final float scale;
    /** How far it is down on the ground, and how far its head is down; both go there by themselves. */
    float lies;
    float down;
    float wantsLies;
    float wantsDown;
    /** How its body is thrown up or down besides: back on its haunches for more than 0. */
    float rears;
    float wantsRears;
    /** Turns its head aside, radians to its left. */
    float looks;
    float wantsLooks;
    private float bob;
    private float bobs;

    Beast(Pit pit, Home home, int slot, float unit, float... feet) {
        super(pit, home, slot);
        scale = unit * size;
        for (int i = 0; i < feet.length; i++) {
            if (i % 3 != 2) {
                feet[i] *= scale;
            }
        }
        gait = new Gait(feet);
    }

    /** How far it goes in one whole step, in blocks, at a speed. */
    abstract float stride(double speed);

    abstract float lift();

    /** Sideways turn of the head towards somebody; 0 for straight ahead. */
    void regards(Quarry q) {
        double a = Math.IEEEremainder(Math.atan2(q.z() - z, q.x() - x) - yaw, 2 * Math.PI);
        wantsLooks = (float) Math.clamp(-a, -1.1, 1.1);
    }

    void regardsNothing() {
        wantsLooks = 0;
    }

    @Override
    void live(float dt) {
        lives(dt);
    }

    abstract void lives(float dt);

    @Override
    void reels() {
        wantsLies = 0.25f;
        wantsDown = 0.8f;
        wantsLooks = (float) Math.sin(t * 5) * 0.5f;
        wantsRears = 0;
    }

    @Override
    void gnaws(boolean does) {
        wantsLies = 0;
        wantsRears = 0;
        wantsLooks = 0;
        wantsDown = does ? 1 : 0.15f;
    }

    /** After it has moved: its feet follow. */
    void follows(float dt) {
        lies += Math.clamp(wantsLies - lies, -dt * 1.4f, dt * 1.4f);
        down += (wantsDown - down) * Math.min(1, dt * 4);
        rears += (wantsRears - rears) * Math.min(1, dt * 9);
        looks += (wantsLooks - looks) * Math.min(1, dt * 5);
        double speed = Math.hypot(vx, vz);
        if (falls || dead) {
            gait.hang(x, y, z, yaw, dead ? 0 : 0.1f, dt);
        } else {
            gait.tick(pit.world, x, y, z, yaw, vx, vz, dt, stride(speed), lift());
        }
        // The body comes down with the feet and up again: heavier the more it weighs.
        int put = gait.landed();
        if (put > 0) {
            bobs -= Math.min(0.5f, 0.12f * put * (float) Math.min(1, speed / 2));
            steps(put, speed);
        }
        bobs += (-bob * 90 - bobs * 11) * dt;
        bob += bobs * dt * 1.6f;
    }

    /** Feet came down. */
    void steps(int feet, double speed) {
    }

    /** Which way the knees go: ahead for 1, before and behind. */
    float kneeFront() {
        return -1;
    }

    float kneeBack() {
        return -1;
    }

    /** Where the soles are in the figure as it was made: x, y, z of each foot. */
    abstract float[][] soles();

    /** How far it sinks when it lies, of how high its body is. */
    float sinks() {
        return 0.68f;
    }

    /** Stands the body and the legs. */
    Affine body(Rig r, double cx, double cy, double cz, float alpha) {
        double px = mix(wasX, x, alpha);
        double py = mix(wasY, y, alpha);
        double pz = mix(wasZ, z, alpha);
        float[][] soles = soles();
        double front = 0;
        double back = 0;
        double[][] feet = new double[soles.length][];
        for (int i = 0; i < soles.length; i++) {
            feet[i] = gait.foot(i, alpha);
            if (soles[i][2] >= 0) {
                front += feet[i][1];
            } else {
                back += feet[i][1];
            }
        }
        float base = (soles[0][2] - soles[soles.length - 1][2]) * scale;
        double tilt = falls || dead ? 0 : Math.clamp((front - back) / (soles.length / 2.0) / base, -0.6, 0.6);
        double under = falls || dead ? py : Math.clamp((front + back) / soles.length, py - 0.6, py + 0.6);
        float high = r.figure.pivot(0)[1];
        Affine b = r.at[0].stand((float) (px - cx), (float) (under - cy), (float) (pz - cz), (float) turned(wasYaw, yaw, alpha), scale);
        float breath = (float) Math.sin(t * 1.7) * 0.25f;
        fallen(b, high).move(0, high * (1 - lies * sinks()) + bob / scale + breath * (1 - Math.min(1, Math.abs(vx) + Math.abs(vz))), r.figure.pivot(0)[2]);
        b.pitch((float) (-Math.atan(tilt) - rears + (falls ? -vy * 0.02 : 0) + flinch * 0.5));
        r.joint(1);
        r.joint(2);
        r.joint(3);
        for (int i = 0; i < soles.length; i++) {
            float bend = soles[i][2] >= 0 ? kneeFront() : kneeBack();
            float tx = (float) (feet[i][0] - cx);
            float ty = (float) (feet[i][1] - cy);
            float tz = (float) (feet[i][2] - cz);
            if (dead || falls) {
                // Hanging, or stretched out stiffly beside it.
                float[] w = r.where(0, soles[i][0] * 0.9f, soles[i][1] + (dead ? 2 : 4), soles[i][2] * (dead ? 1.15f : 0.9f));
                tx = w[0];
                ty = w[1];
                tz = w[2];
            } else if (rears > 0.05f && soles[i][2] >= 0) {
                float[] w = r.where(0, soles[i][0], soles[i][1] + 5, soles[i][2] + 5);
                float k = Math.min(1, rears * 2.5f);
                tx += (w[0] - tx) * k;
                ty += (w[1] - ty) * k;
                tz += (w[2] - tz) * k;
            }
            r.reach(Bodies.LEG + i * 2, Bodies.LEG + i * 2 + 1, foot(i), tx, ty + soles[i][1] * scale, tz, outward(i), 0, bend);
        }
        return b;
    }

    /** Where the leg ends in the figure as it was made. */
    float[] foot(int i) {
        return soles()[i];
    }

    /** How far the knees go out to the side. */
    float outward(int i) {
        return 0;
    }

    /** Which note the book gets for it: none by default. */
    void shows(Creature c) {
        for (Quarry q : pit.quarries) {
            if (q.there() && away(q) < 40) {
                q.meets(c, true);
            }
        }
    }
}
