package com.example.abyss.mob;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.gen.throat.Weave;
import java.util.List;

/**
 * What a net does to one of those with wings that has flown into it. It hangs there by whichever strands have its feathers, beats, rests, beats again, and every beat goes
 * out along the spokes to whoever sits there. One strand after the other gives if it is left to it for long enough. If not, it is wound in: its wings are laid to its sides turn
 * by turn, until nothing of it moves. Then it is bitten, and hangs there until it is wanted.
 */
final class Snare {

    /** For how long it has to beat with all it has until one fresh strand gives, in seconds. */
    private static final float TEARS = 9;
    /** Turns of silk round one that is wound in all the way. */
    private static final int TURNS = 20;
    private static final int PIECES = 9;

    private final Deep who;
    private final Weave net;
    private final List<Weave.Strand> by;
    /** Where it is fast, and how far from there it swings just now, and how fast. */
    private double x;
    private double y;
    private double z;
    private final double[] off = new double[3];
    private final double[] goes = new double[3];

    /** How much of it is wound in, 0 to 1; and whether it was bitten. */
    float swathed;
    boolean bitten;
    /** Cut out of the net with all that is round it: then it falls. */
    boolean loose;
    /** Whether it beats just now, how hard, how long still, and how tired it is by now. */
    private boolean beats;
    private float beat;
    private float left = 2.2f;
    private float tired;
    private float flaps;
    private float works;
    private float tugs;
    private float cries = 0.2f;
    private float looks;
    private float pitch;
    private float roll;
    private final float hangs;
    /** How many more strands it can get into. */
    private int more = 4;

    Snare(Deep who, Weave net, List<Weave.Strand> by) {
        this.who = who;
        this.net = net;
        this.by = new java.util.ArrayList<>(by);
        x = who.x;
        y = who.y;
        z = who.z;
        goes[0] = who.vx * 0.45;
        goes[1] = who.vy * 0.45;
        goes[2] = who.vz * 0.45;
        beats = !who.dead;
        pitch = -who.climb;
        roll = -who.bank;
        hangs = (who.pit.random.nextFloat() - 0.5f) * 0.9f;
        // One wing in it, and the next beat has the other in it too.
        while (this.by.size() < 3 && another(this.by.isEmpty() ? 1.2 : 0.8)) {
            more--;
        }
    }

    /** It gets into one more strand, the nearest that a wing of it reaches: whether there is one. */
    private boolean another(double reach) {
        Weave.Strand best = null;
        double least = Math.max(1.4, who.span() * reach);
        for (Weave.Strand s : net.about(who.x, who.z)) {
            double far = s.dry() || by.contains(s) || !who.pit.nets.there(net, s) ? 99 : s.far(who.x, who.y, who.z);
            if (far < least) {
                least = far;
                best = s;
            }
        }
        return best != null && by.add(best);
    }

    /** Silk goes round it. */
    void swathe(float by) {
        swathed = Math.min(1, swathed + by);
    }

    /** What is in its blood now stills it before long. */
    void bites() {
        bitten = true;
    }

    void tick(float dt) {
        if (loose) {
            return;
        }
        who.falls = false;
        java.util.Random random = who.pit.random;
        left -= dt;
        if (who.dead || swathed >= 1 && bitten) {
            beats = false;
        } else if (left <= 0) {
            beats = !beats;
            left = beats ? (1 + 1.6f * random.nextFloat()) * (1 - 0.5f * tired) : 0.9f + 1.8f * random.nextFloat() + 4 * tired + 2 * swathed;
        }
        float hard = beats ? (1 - 0.35f * tired) * (1 - 0.88f * swathed) : 0;
        beat += (hard - beat) * Math.min(1, dt * 6);
        tired = Math.clamp(tired + (beats ? dt * 0.03f : -dt * 0.008f), 0, 1);
        flaps += dt * (11 + 4 * beat);
        // It hangs in what holds it as on springs, a little under the net, with its head down.
        double high = net.high(x, z) - 0.3 - 0.25 * swathed;
        y += (high - y) * Math.min(1, dt * 1.2);
        double[] pulls = {Math.sin(flaps * 0.37) * 3, Math.abs(Math.sin(flaps)) * 9 - 3, Math.cos(flaps * 0.29) * 3};
        for (int i = 0; i < 3; i++) {
            goes[i] += (-off[i] * 46 - goes[i] * 4.2 + pulls[i] * beat) * dt;
            off[i] += goes[i] * dt;
        }
        who.x = x + off[0];
        who.y = y + off[1];
        who.z = z + off[2];
        who.vx = who.vy = who.vz = 0;
        float k = Math.min(1, dt * 2.5f);
        pitch += ((0.55f + 0.25f * hangs) * (1 - 0.75f * swathed) + 0.3f * beat * (float) Math.sin(flaps * 0.5) - pitch) * k;
        roll += (hangs * (1 - 0.7f * swathed) + 0.45f * beat * (float) Math.sin(flaps * 0.41) - roll) * k;
        tugs -= dt;
        if (tugs <= 0 && beat > 0.05f) {
            tugs = 0.55f;
            who.pit.nets.tug(who.x, who.y, who.z, swathed >= 1 ? 0.2f : 0.35f + 0.6f * beat, who);
            who.pit.sound(Sound.NET_TWANG, who, 0.25f + 0.4f * beat, 1 + 0.2f * random.nextFloat());
        }
        cries -= dt;
        if (cries <= 0 && beats && swathed < 0.8f) {
            cries = 2.5f + 4 * random.nextFloat();
            who.pit.sound(who.voice(), who, 0.9f * (1 - 0.6f * swathed), 1.15f + 0.2f * random.nextFloat());
        }
        works += dt * beat * (swathed > 0.15f ? 0 : 1);
        looks -= dt;
        if (works > TEARS) {
            works = 0;
            for (Weave.Strand s : by) {
                if (who.pit.nets.there(net, s)) {
                    who.pit.nets.severs(net, s);
                    who.pit.sound(Sound.NET_TWANG, who, 0.8f, 1.25f);
                    break;
                }
            }
            looks = 0;
        }
        if (looks <= 0) {
            looks = 0.25f;
            by.removeIf(s -> !who.pit.nets.there(net, s));
            if (beat > 0.4f && more > 0 && !by.isEmpty() && another(0.7)) {
                more--; // the harder it beats the more of the net it gets into
            }
            if (by.isEmpty()) {
                frees();
            }
        }
        if (bitten && !who.dead) {
            who.hurt(dt * who.tough() / 14, 0, 0, null);
        }
    }

    /** Nothing holds it any more. */
    private void frees() {
        if (!who.dead && swathed < 0.5f) {
            who.snare = null;
            who.vy = -2;
            who.careless = 0;
            who.scared(x, y + 2, z, 12);
            who.loosed();
            return;
        }
        loose = true;
        who.wings = false;
        who.falls = true;
    }

    /** How it hangs there: in the air as it was caught, one wing up and the other over its back, or in its silk. */
    Rig pose(double cx, double cy, double cz, float alpha) {
        Rig rig = who.rig;
        rig.at[0].stand((float) (Mob.mix(who.wasX, who.x, alpha) - cx), (float) (Mob.mix(who.wasY, who.y, alpha) - cy), (float) (Mob.mix(who.wasZ, who.z, alpha) - cz),
                (float) Mob.turned(who.wasYaw, who.yaw, alpha), who.scale).pitch(pitch).roll(roll);
        float in = swathed * swathed * (3 - 2 * swathed);
        float dies = who.dead ? 1 : 0;
        rig.joint(ThroatBodies.HEAD).pitch((0.35f * (float) Math.sin(flaps * 0.6) * beat + 0.4f * dies) * (1 - 0.4f * in)).turn(0.6f * (float) Math.sin(flaps * 0.33) * (0.3f + beat) * (1 - in) * (1 - dies));
        // Wound in, its wings are folded as when it sleeps: back from the shoulder, along its sides, and forward again from the wrist.
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            float stroke = (float) Math.sin(flaps + k * 0.5f) * beat;
            float up = k == 0 ? 0.55f : 0.15f; // each is held somewhere else
            rig.joint(k == 0 ? ThroatBodies.ARM_L : ThroatBodies.ARM_R).turn(s * (1.5f * in + (1 - in) * (k == 0 ? 0.25f : -0.1f))).pitch(-1.2f * in).roll(s * (up + 0.75f * stroke) * (1 - in));
            rig.joint(k == 0 ? ThroatBodies.HAND_L : ThroatBodies.HAND_R).turn(s * ((1 - in) * (k == 0 ? 0.5f : 0.15f) - 2.95f * in)).roll(s * ((0.5f * stroke - 0.25f) * (1 - in) + 0.06f * in));
        }
        rig.joint(ThroatBodies.RUDDER).pitch(-0.15f + 0.3f * beat * (float) Math.sin(flaps * 0.7)).turn(0.2f * hangs * (1 - in));
        return rig;
    }

    /** The silk round it, and what it hangs by. */
    void show(Stage stage, double cx, double cy, double cz, float alpha) {
        if (Deep.far(who.x - cx, who.y - cy, who.z - cz) > 80) {
            return;
        }
        Rig rig = pose(cx, cy, cz, alpha);
        float in = swathed * swathed * (3 - 2 * swathed);
        float whole = swathed * TURNS;
        for (int turn = 0; turn < whole; turn++) {
            float there = Math.min(1, whole - turn);
            // Here and there, from its neck to its tail, each a little askew.
            float along = 8 - 22 * ((turn * 7 % TURNS + 0.5f) / TURNS);
            float slant = 5 * (Sculpt.hash(turn, 3, 1) - 0.5f);
            float thin = 1 - 0.42f * Math.abs(along + 2) / 12;
            float wide = (5 + 0.8f * (1 - in)) * thin;
            float high = (who instanceof Glider ? 9.6f : 8.3f) * thin;
            float[] last = null;
            for (int i = 0; i <= PIECES * there; i++) {
                double a = 6.2832 * i / PIECES + turn;
                float[] p = rig.where(0, (float) Math.cos(a) * wide, 8.6f + 1.6f * in + (float) Math.sin(a) * high, along + slant * (float) Math.cos(a + turn));
                if (last != null) {
                    Nets.thread(stage, last[0], last[1], last[2], p[0], p[1], p[2], 0.05f + 0.03f * Sculpt.hash(turn, 5, 2));
                }
                last = p;
            }
        }
        if (loose) {
            return;
        }
        int n = 0;
        for (Weave.Strand s : by) {
            if (n++ > 5) {
                break;
            }
            float[] p = rig.where(0, n % 2 == 0 ? 2 : -2, 10, 7 - n * 3);
            double u = s.along(p[0] + cx, p[1] + cy, p[2] + cz);
            double[] to = {s.ax() + (s.bx() - s.ax()) * u - cx, s.ay() + (s.by() - s.ay()) * u - cy, s.az() + (s.bz() - s.az()) * u - cz};
            double far = Deep.far(to[0] - p[0], to[1] - p[1], to[2] - p[2]);
            if (far < 3.5) {
                Nets.cord(stage, new double[]{p[0], p[1], p[2]}, new double[]{(p[0] + to[0]) / 2, (p[1] + to[1]) / 2 - 0.06, (p[2] + to[2]) / 2}, to, 0.045f, 4);
            }
        }
    }
}
