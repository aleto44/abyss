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
    /** Thrown over to its right, and forward, by a blow: how far, and how fast it comes back. */
    private float tips;
    private float tipping;
    private float dips;
    private float dipping;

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
    public void reels() {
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
        // On three legs it goes down over the one that is gone at every step, and comes up again.
        float leanR = 0;
        float leanP = 0;
        if (flesh != null && !dead) {
            for (int i = 0; i < soles().length; i++) {
                int level = flesh.level(LEGS + i);
                if (level > 0) {
                    float much = level > 2 ? 1 : level * 0.35f;
                    float beat = 0.6f + 0.4f * (float) Math.sin(t * (4 + 2.2 * Math.min(3, speed)));
                    float k = much * (speed > 0.2 ? 0.5f + 0.9f * beat : 0.7f);
                    leanR += (soles()[i][0] > 0 ? -1 : 1) * 0.13f * k;
                    leanP += (soles()[i][2] >= 0 ? 1 : -1) * 0.15f * k;
                }
            }
        }
        tipping += ((leanR - tips) * 95 - tipping * 10) * dt;
        tips += tipping * dt;
        dipping += ((leanP - dips) * 95 - dipping * 10) * dt;
        dips += dipping * dt;
        if (off() > 1) {
            wantsLies = 0.75f; // it drags itself
        }
    }

    /** The first joint of its first leg; each leg has two, one after the other. */
    int firstLeg() {
        return Bodies.LEG;
    }

    /** How many legs it has lost. */
    private int off() {
        int n = 0;
        for (int i = 0; flesh != null && i < soles().length; i++) {
            n += flesh.level(LEGS + i) > 2 ? 1 : 0;
        }
        return n;
    }

    @Override
    public float lame() {
        if (flesh == null) {
            return 1;
        }
        float k = 1;
        for (int i = 0; i < soles().length; i++) {
            int level = flesh.level(LEGS + i);
            k *= level == 0 ? 1 : level == 1 ? 0.8f : level == 2 ? 0.55f : 0.45f;
        }
        return Math.max(0.1f, k);
    }

    @Override
    public int part(int joint) {
        int leg = Math.floorDiv(joint - firstLeg(), 2);
        return joint == Bodies.BODY ? TRUNK : joint < Bodies.TAIL ? HEAD : joint == Bodies.TAIL ? TAIL : leg >= 0 && leg < soles().length ? LEGS + leg : TRUNK;
    }

    @Override
    public int[] hangs(int joint) {
        int part = part(joint);
        return joint == Bodies.HEAD ? new int[]{joint} : part == HEAD ? new int[]{Bodies.NECK, Bodies.HEAD}
                : part >= LEGS ? holds(joint) == 0 ? new int[]{joint, joint + 1} : new int[]{joint} : null;
    }

    @Override
    public int holds(int joint) {
        return joint == Bodies.HEAD ? Bodies.NECK : joint == Bodies.NECK || joint == Bodies.TAIL ? Bodies.BODY
                : part(joint) >= LEGS && Math.floorMod(joint - firstLeg(), 2) == 0 ? Bodies.BODY : joint - 1;
    }

    @Override
    public void thrown(int part, float left, float ahead, float how) {
        float h = Math.min(2, how);
        if (part == HEAD) {
            looks = Math.clamp(looks + 1.1f * left * h, -1.5f, 1.5f);
            down = Math.clamp(down + 0.5f * h, -0.5f, 1.3f);
            tipping -= 1.2f * left * h;
        } else if (part >= LEGS) {
            float[] s = soles()[part - LEGS];
            tipping += (s[0] > 0 ? -1 : 1) * 2.6f * h - left * h;
            dipping += (s[2] >= 0 ? 1 : -1) * 2.8f * h;
            bobs -= 0.7f * h;
        } else {
            tipping -= 3.4f * left * h;
            dipping += 1.8f * ahead * h;
            bobs -= 0.8f * h;
        }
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
        b.roll(dead ? 0 : tips).pitch((float) (-Math.atan(tilt) - rears + (falls ? -vy * 0.02 : 0) + flinch * 0.3) + (dead ? 0 : dips));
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
            } else if (flesh != null && flesh.level(LEGS + i) > 2) {
                // What is left of it is held up, and jerks along with the others.
                float[] w = r.where(0, soles[i][0], soles[i][1] + 5 + 1.5f * (float) Math.sin(t * 9 + i), soles[i][2] * 0.9f + 2);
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
