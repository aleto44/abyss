package com.example.abyss.life;

import com.example.abyss.entity.Stride;
import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Stance.Way;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How bodies move: nothing jumps, feet stay where they are set down, hands stay on what they hold. */
class MotionTest {

    private static final float UNIT = Look.UNIT;
    /** From the ankle to the sole, and to the ball of the foot, in units. */
    private static final float SOLE = -3;
    private static final float BALL = 4.2f;
    private static final float HEEL = -1.9f;

    private final Look look = Look.of(Look.SHIRT, Look.TROUSER);
    private final Actor actor = new Actor();

    /** Somebody who moves by themselves over level ground, without a world. */
    private static final class Mover {
        final Stance s = new Stance();
        double x;
        double y;
        double z;
        float phase;
        float amount;
        /** What they mean to do: ahead, to the left and up, in blocks a second, and how fast they turn. */
        float ahead;
        float left;
        float up;
        float turn;
        Way way = Way.FOOT;

        void step(float dt) {
            float c = (float) Math.cos(s.yaw);
            float n = (float) Math.sin(s.yaw);
            float k = 1 - (float) Math.exp(-dt * (way == Way.FOOT ? 20 : 5));
            s.vx += (c * ahead + n * left - s.vx) * k;
            s.vz += (n * ahead - c * left - s.vz) * k;
            s.vy += (way == Way.FOOT ? -s.vy : (up - s.vy) * k);
            x += s.vx * dt;
            y += s.vy * dt;
            z += s.vz * dt;
            s.yaw += turn * dt;
            float v = (float) Math.hypot(s.vx, s.vz);
            amount += ((way == Way.FOOT ? v / 4.6f : 0) - amount) * (1 - (float) Math.exp(-dt * 10));
            s.cycle = Stride.length(amount * 4.6f);
            phase += way == Way.FOOT ? v * dt * 2 * (float) Math.PI / s.cycle : 0;
            s.step = (float) (phase % (2 * Math.PI));
            s.pace = amount * 0.75f;
            s.y = (float) y;
            s.t += dt;
            s.dt = dt;
            s.way = way;
        }
    }

    private float[] joints(Mover m) {
        actor.free(look, 0, 0, 0, m.s);
        float[] at = new float[Look.JOINTS * 3];
        for (int j = 0; j < Look.JOINTS; j++) {
            at[j * 3] = actor.at[j].x;
            at[j * 3 + 1] = actor.at[j].y;
            at[j * 3 + 2] = actor.at[j].z;
        }
        return at;
    }

    /** Something to do for a while, drawn by lot. */
    private static void whim(Random dice, Mover m) {
        m.way = Way.values()[dice.nextInt(Way.values().length)];
        boolean flies = m.way == Way.FLY || m.way == Way.GLIDE;
        float fast = flies ? 20 : m.way == Way.FOOT ? 7 : m.way == Way.AIR ? 6 : m.way == Way.SWIM ? 4.8f : m.way == Way.YIELD || m.way == Way.COWER ? 0 : 2.5f;
        m.ahead = dice.nextInt(3) == 0 ? 0 : fast * (dice.nextFloat() * 1.3f - 0.3f);
        m.left = dice.nextInt(3) == 0 ? fast * (dice.nextFloat() - 0.5f) : 0;
        m.up = m.way == Way.FOOT ? 0 : dice.nextInt(2) == 0 ? 0 : (dice.nextFloat() - 0.5f) * (flies ? 25 : m.way == Way.AIR ? 20 : 5);
        m.turn = dice.nextInt(2) == 0 ? 0 : (dice.nextFloat() - 0.5f) * 5;
        m.s.doing = m.way == Way.FOOT && dice.nextInt(4) == 0 ? new Doing[]{Doing.TALK, Doing.LISTEN, Doing.HAMMER, Doing.PICK}[dice.nextInt(4)] : null;
        m.s.leftHeld = dice.nextInt(6) == 0;
        m.s.limpRight = dice.nextInt(6) == 0 ? 1 : 0;
        m.s.head = dice.nextFloat() - 0.5f;
    }

    /** Drawn eight times as often as usual they go an eighth as far from one picture to the next; whatever jumps doesn't. */
    @Test
    void nothingJumpsWhateverTheyGoOverInto() {
        float dt = 1 / 480f;
        Map<String, Double> jumps = new TreeMap<>();
        for (int seed = 0; seed < 12; seed++) {
            Random dice = new Random(seed);
            Mover m = new Mover();
            m.step(dt);
            float[] before = joints(m);
            Way last = m.way;
            for (int i = 0; i < 480 * 20; i++) {
                if (i % 240 == 0) {
                    last = m.way;
                    whim(dice, m);
                }
                m.step(dt);
                float[] now = joints(m);
                for (int k = 0; k < now.length; k += 3) {
                    double far = Math.sqrt(Math.pow(now[k] - before[k], 2) + Math.pow(now[k + 1] - before[k + 1], 2) + Math.pow(now[k + 2] - before[k + 2], 2));
                    if (far > 0.12) {
                        jumps.merge("joint " + k / 3 + " from " + last + " to " + m.way + " " + m.s.doing + ", seed " + seed + " after " + i % 240 / 24, far, Math::max);
                    }
                }
                before = now;
            }
        }
        assertTrue(jumps.isEmpty(), "blocks in a 480th of a second: " + jumps);
    }

    @Test
    void theyMoveTheSameHoweverOftenTheyAreDrawn() {
        float[][] ends = new float[3][];
        int[] rates = {40, 80, 240};
        for (int r = 0; r < rates.length; r++) {
            Mover m = new Mover();
            for (int i = 0; i < rates[r] * 3; i++) {
                float t = (float) i / rates[r];
                m.way = t < 1 ? Way.FOOT : Way.FLY;
                m.ahead = t < 1 ? 4.6f : 14;
                m.up = t < 1 ? 0 : 4;
                m.step(1f / rates[r]);
                joints(m);
            }
            ends[r] = joints(m);
        }
        for (int k = 0; k < ends[0].length; k++) {
            assertEquals(ends[2][k], ends[0][k], 0.05, "joint " + k / 3);
            assertEquals(ends[2][k], ends[1][k], 0.03, "joint " + k / 3);
        }
    }

    /** How far their feet are from under their head, level, for how far those are apart: 0 upright, and a lot lying. */
    private double lies(Mover m) {
        float[] j = joints(m);
        double x = j[Look.NECK * 3] - j[Look.FOOT_L * 3];
        double y = j[Look.NECK * 3 + 1] - j[Look.FOOT_L * 3 + 1];
        double z = j[Look.NECK * 3 + 2] - j[Look.FOOT_L * 3 + 2];
        return Math.hypot(x, z) / Math.max(0.05, Math.abs(y));
    }

    private void falls(Mover m, double seconds) {
        for (int i = 0; i < 60 * seconds; i++) {
            m.step(1 / 60f);
            joints(m);
        }
    }

    /** Falling fast they lie down on the air; whatever they do with their hands has them upright at once, and after it they lie down again. Not under an umbrella. */
    @Test
    void whoeverFallsForLongLiesOnTheAir() {
        Mover m = new Mover();
        m.way = Way.AIR;
        m.up = -40;
        m.way = Way.FOOT;
        falls(m, 0.5);
        m.way = Way.AIR;
        falls(m, 0.3);
        assertTrue(lies(m) < 0.8, "upright in a short drop: " + lies(m));
        falls(m, 4);
        assertTrue(lies(m) > 1.2, "lying: " + lies(m));
        m.s.uses = true;
        falls(m, 0.5);
        assertTrue(lies(m) < 0.8, "upright to use something: " + lies(m));
        m.s.uses = false;
        falls(m, 3);
        assertTrue(lies(m) > 1.2, "lying again: " + lies(m));
        Mover under = new Mover();
        under.way = Way.AIR;
        under.up = -40;
        under.s.hand = com.example.abyss.item.Kind.UMBRELLA;
        falls(under, 4);
        assertTrue(lies(under) < 0.8, "under an umbrella: " + lies(under));
    }

    /** Hurled up, their arms and legs are left behind under them; whoever jumped that high stays upright; and over the top they lie on the air. */
    @Test
    void whoeverIsHurledUpHasTheirLimbsBehindThem() {
        Mover m = new Mover();
        falls(m, 0.3);
        m.way = Way.AIR;
        m.up = 45;
        falls(m, 1.5);
        float[] j = joints(m);
        float hips = j[Look.HIPS * 3 + 1];
        assertTrue(j[Look.FOOT_L * 3 + 1] < hips - 0.3 && j[Look.FOOT_R * 3 + 1] < hips - 0.3 && j[Look.ELBOW_L * 3 + 1] < hips && j[Look.ELBOW_R * 3 + 1] < hips, "limbs trail: hips at " + hips);
        assertTrue(lies(m) > 0.7, "over: " + lies(m));
        m.up = -40;
        falls(m, 2.5);
        assertTrue(lies(m) > 1.2, "lying: " + lies(m));
        Mover own = new Mover();
        falls(own, 0.3);
        own.way = Way.AIR;
        own.s.leaps = true;
        own.up = 25;
        falls(own, 0.8);
        assertTrue(lies(own) < 0.6, "a leap: " + lies(own));
    }

    /** Whoever hits the ground out of that is flat on it, whatever they did before. */
    @Test
    void whoeverHitsTheGroundIsFlatOnIt() {
        Mover m = new Mover();
        falls(m, 1);
        m.s.fallen = 1;
        m.s.splat = 3;
        float[] j = joints(m);
        assertTrue(j[Look.NECK * 3 + 1] < 0.6 && j[Look.FOOT_L * 3 + 1] < 0.6 && j[Look.ELBOW_L * 3 + 1] < 0.7, "head at " + j[Look.NECK * 3 + 1]);
    }

    /** However far they fell, what is on their back stays there while they are down and get up. */
    @Test
    void whoeverIsThrownDownByAFallKeepsTheirPack() {
        for (float far : new float[]{7, 12, 20, 30}) {
            Mover m = new Mover();
            falls(m, 0.6);
            m.way = Way.FOOT;
            m.s.crash = new Crash();
            m.s.crash.begins(far, true);
            for (int i = 0; m.s.crash.on(); i++) {
                m.step(1 / 60f);
                m.s.way = Way.FOOT;
                joints(m);
                Affine pack = actor.at[Look.PACK];
                assertTrue(Math.abs(pack.by) + Math.abs(pack.bx) + Math.abs(pack.bz) > 1e-3, "no pack after a fall of " + far + ", tick " + i);
                m.s.crash.tick(1 / 60f, false, false);
            }
        }
    }

    /** What hangs from their hips is there in whatever they do, no longer than it is, not in the ground, and goes from one way of lying to the next. */
    @Test
    void aCoatHangsHoweverTheyKneelSquatAndSit() {
        Stance s = new Stance();
        s.dt = 1 / 60f;
        Look look = Looks.warden();
        actor.free(look, 0, 0, 0, s);
        Cloth c = (Cloth) actor.at[Look.SKIRT];
        assertTrue(!c.bent(), "it is bent on somebody who stands");
        float[] was = null;
        for (int way = 0; way < 2; way++) {
            for (int i = 0; i <= 120; i++) {
                float by = Math.min(i, 120 - i) / 60f;
                s.low = way == 0 ? by : 0;
                s.seat = way == 1 ? by : 0;
                actor.free(look, 0, 0, 0, s);
                String when = (way == 0 ? "low " : "on a seat ") + by;
                assertTrue(Math.abs(c.bx) + Math.abs(c.by) + Math.abs(c.bz) > 1e-3, "no coat " + when);
                float[] now = new float[Cloth.COLUMNS * 4 * 3];
                for (int k = 0; k < now.length / 3; k++) {
                    double turn = 2 * Math.PI * k / Cloth.COLUMNS;
                    float x = 7 * (float) Math.sin(turn);
                    float y = Cloth.TOP - 1 - k / Cloth.COLUMNS * 5.5f;
                    float z = 5 * (float) Math.cos(turn);
                    Affine a = Cloth.near(c, x, y, z);
                    now[k * 3] = a.x + a.ax * x + a.bx * (y - 28) + a.cx * z;
                    now[k * 3 + 1] = a.y + a.ay * x + a.by * (y - 28) + a.cy * z;
                    now[k * 3 + 2] = a.z + a.az * x + a.bz * (y - 28) + a.cz * z;
                    assertTrue(now[k * 3 + 1] > -0.02, "it is in the ground " + when + ": " + now[k * 3 + 1]);
                    if (k >= Cloth.COLUMNS) {
                        assertTrue(far(now, k, now, k - Cloth.COLUMNS) < 1.35 * 5.7 * Look.UNIT * look.tall, "it is stretched " + when + " at " + k + ": " + far(now, k, now, k - Cloth.COLUMNS));
                    }
                    if (was != null) {
                        assertTrue(far(now, k, was, k) < 0.1, "it jumps " + when + " at " + k + ": " + far(now, k, was, k));
                    }
                }
                was = now;
                assertTrue(by < 1 || c.bent(), "it is stiff " + when);
            }
        }
    }

    private static double far(float[] a, int i, float[] b, int k) {
        return Math.hypot(Math.hypot(a[i * 3] - b[k * 3], a[i * 3 + 1] - b[k * 3 + 1]), a[i * 3 + 2] - b[k * 3 + 2]);
    }

    /** Where the sole is: under the ball of the foot, or under the heel, whichever is lower. */
    private double[] sole(Affine foot) {
        double[] ball = on(foot, SOLE, BALL);
        double[] heel = on(foot, SOLE, HEEL);
        return ball[1] < heel[1] ? ball : heel;
    }

    private static double[] on(Affine a, float y, float z) {
        return new double[]{a.x + a.bx * y + a.cx * z, a.y + a.by * y + a.cy * z, a.z + a.bz * y + a.cz * z};
    }

    @Test
    void feetStayWhereTheyAreSetDown() {
        for (float speed : new float[]{1.2f, 2, 3.2f, 4.6f, 7.2f}) {
            Mover m = new Mover();
            m.ahead = speed;
            m.turn = 0;
            float dt = 1 / 240f;
            for (int i = 0; i < 480; i++) {
                m.step(dt);
                joints(m);
            }
            double slid = 0;
            double gone = 0;
            double low = 0;
            double[][] was = new double[2][];
            for (int i = 0; i < 960; i++) {
                m.step(dt);
                joints(m);
                gone += speed * dt;
                for (int f = 0; f < 2; f++) {
                    Affine foot = actor.at[f == 0 ? Look.FOOT_L : Look.FOOT_R];
                    double[] at = on(foot, SOLE, BALL);
                    double[] heel = on(foot, SOLE, HEEL);
                    low = Math.min(low, Math.min(at[1], heel[1]));
                    // The ball of it, from when it is down until it leaves the ground.
                    double[] now = at[1] < 0.004 ? new double[]{at[0] + m.x, at[2] + m.z} : null;
                    if (now != null && was[f] != null) {
                        slid += Math.hypot(now[0] - was[f][0], now[1] - was[f][1]);
                    }
                    was[f] = now;
                }
            }
            assertTrue(slid < gone * 0.05, "at " + speed + " their feet slide " + slid + " blocks in " + gone);
            assertTrue(low > -0.03, "at " + speed + " a foot goes into the ground by " + -low);
        }
    }

    /** The same for somebody whose day is a timetable: nothing remembered, so it all has to come from the time. */
    @Test
    void feetOfWhoeverGoesByTheClockStayToo() {
        Timeline.Moment m = new Timeline.Moment();
        for (float tall : new float[]{0.62f, 1, 1.06f}) {
            look.size(1, tall);
            m.doing = Doing.WALK;
            m.speed = 1.4f;
            m.pace = 1;
            m.style = Gait.Style.of(77, false, false, tall < 0.8f);
            m.cycle = Timeline.stride(m.speed, tall, m.style);
            double slid = 0;
            double[] was = null;
            for (int i = 0; i < 400; i++) {
                double gone = i * 0.01;
                m.step = (float) (gone / m.cycle * 2 * Math.PI % (2 * Math.PI));
                actor.pose(look, 0, 0, 0, m, 0);
                double[] at = on(actor.at[Look.FOOT_L], SOLE, BALL);
                double[] now = at[1] < 0.004 ? new double[]{at[0] + gone, at[2]} : null;
                if (now != null && was != null) {
                    slid += Math.hypot(now[0] - was[0], now[1] - was[1]);
                }
                was = now;
            }
            assertTrue(slid < 0.2, "tall " + tall + ": slides " + slid + " blocks in 4");
        }
    }

    @Test
    void whoeverStandsKeepsTheirFeetWhereTheyStand() {
        Mover m = new Mover();
        double[] was = null;
        for (int i = 0; i < 60 * 40; i++) {
            m.step(1 / 60f);
            joints(m);
            double[] now = sole(actor.at[Look.FOOT_L]);
            if (was != null) {
                assertEquals(was[0], now[0], 1e-4);
                assertEquals(was[2], now[2], 1e-4);
            }
            was = now;
        }
        // Turning on the spot they step round after themselves, and end up with their feet the way they face.
        m.turn = 2;
        for (int i = 0; i < 90; i++) {
            m.step(1 / 60f);
            joints(m);
        }
        m.turn = 0;
        for (int i = 0; i < 90; i++) {
            m.step(1 / 60f);
            joints(m);
        }
        Affine foot = actor.at[Look.FOOT_L];
        double off = Math.IEEEremainder(Math.atan2(foot.cz, foot.cx) - m.s.yaw, 2 * Math.PI);
        assertTrue(Math.abs(off) < 0.8, "their left foot points " + off + " off");
    }

    @Test
    void handsStayOnWhatTheyPush() {
        Timeline.Moment m = new Timeline.Moment();
        m.doing = Doing.PUSH;
        m.cycle = 1.1;
        m.speed = 0.7f;
        m.pace = 0.7f;
        double[] was = null;
        for (int i = 0; i < 120; i++) {
            m.step = i * 0.06f;
            actor.pose(look, 0, 0, 0, m, 0);
            Affine h = actor.hand(look, new Affine(), false);
            double[] now = {h.x, h.y, h.z};
            if (was != null) {
                for (int k = 0; k < 3; k++) {
                    assertEquals(was[k], now[k], 0.012, "the right hand");
                }
            }
            was = was == null ? now : was;
        }
    }

    @Test
    void handsKeepTheirHoldOnARope() {
        Mover m = new Mover();
        m.way = Way.CLIMB;
        m.up = 3;
        for (int i = 0; i < 240; i++) {
            m.step(1 / 240f);
            joints(m);
        }
        // At any time one of the hands at least is still, while the body goes up.
        double held = 0;
        double gone = 0;
        double[] was = new double[2];
        for (int i = 0; i < 480; i++) {
            m.step(1 / 240f);
            joints(m);
            double least = 9;
            for (int f = 0; f < 2; f++) {
                Affine h = actor.hand(look, new Affine(), f == 0);
                double y = h.y + m.y;
                least = Math.min(least, i == 0 ? 0 : Math.abs(y - was[f]));
                was[f] = y;
            }
            held += least;
            gone += i == 0 ? 0 : m.s.vy / 240;
        }
        assertTrue(held < gone * 0.35, "their hands slip " + held + " blocks in " + gone);
    }

    /** What two of them have hold of together stays where it is, whatever else about them changes. */
    @Test
    void sawyersHaveTheSameSawBetweenThem() {
        Timeline.Moment m = new Timeline.Moment();
        for (float t = 0; t < 5; t += 0.05f) {
            m.since = t;
            m.doing = Doing.SAW_OVER;
            actor.pose(look, 0, 0, 0, m, 0);
            float over = actor.hand(look, new Affine(), false).y / UNIT;
            m.doing = Doing.SAW_UNDER;
            actor.pose(look, 0, 0, 0, m, 0);
            float under = actor.hand(look, new Affine(), false).y / UNIT;
            assertEquals(Actor.UNDER - Actor.OVER, under - over, 2.6, "at " + t);
        }
    }

    @Test
    void aLimpAndABrokenArmStillShow() {
        List<Float> low = new ArrayList<>();
        for (int side = 0; side < 2; side++) {
            Mover m = new Mover();
            m.ahead = 3;
            m.s.limpLeft = 1;
            m.s.rightHeld = true;
            float sum = 0;
            int n = 0;
            for (int i = 0; i < 600; i++) {
                m.step(1 / 120f);
                joints(m);
                if (i > 240 && (Math.cos(m.s.step) < -0.6) == (side == 0) && Math.abs(Math.cos(m.s.step)) > 0.6) {
                    sum += actor.at[Look.HIPS].y;
                    n++;
                }
            }
            low.add(sum / n);
            Affine h = actor.hand(look, new Affine(), false);
            assertTrue(h.y > 26 * UNIT, "the broken arm is held up: " + h.y / UNIT);
        }
        assertTrue(low.get(0) < low.get(1) - 1.5f * UNIT, "they go down over the hurt leg: " + low);
    }

    @Test
    void flyingFastTheyLieAlongTheirWay() {
        for (float[] way : new float[][]{{50, 0}, {35, 35}, {35, -35}, {0, 50}}) {
            Mover m = new Mover();
            m.way = Way.FLY;
            m.ahead = way[0];
            m.up = way[1];
            for (int i = 0; i < 240; i++) {
                m.step(1 / 60f);
                joints(m);
            }
            Affine hips = actor.at[Look.HIPS];
            double n = Math.hypot(way[0], way[1]) * UNIT;
            double along = (hips.bx * way[0] + hips.by * way[1]) / n;
            assertTrue(along > 0.93, "ahead " + way[0] + ", up " + way[1] + ": " + along);
        }
        Mover m = new Mover();
        m.way = Way.FLY;
        for (int i = 0; i < 240; i++) {
            m.step(1 / 60f);
            joints(m);
        }
        assertTrue(actor.at[Look.HIPS].by / UNIT > 0.97, "hanging there they are upright");
    }
}
