package com.example.abyss.life;

import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What hurts is seen to touch: when a blow lands, the end of what is swung is on the spot it lands on, for whoever looks on from beside. */
class ContactTest {

    private static final float TICK = 1 / 60f;
    private static final float U = Look.UNIT;
    private static final float[][] WAYS = {null, {1, 0}, {-1, 0}, {0, -1}, {0.7f, -0.7f}};
    /** How high what is hit is: a shin, a hip, the chest and the head. */
    private static final double[] HIGH = {0.35, 0.85, 1.2, 1.6};

    private static final Outfit.Body BODY = new Outfit().figure();
    private static final Look LOOK = BODY.look;

    /** One blow at a spot so far off and so high, {@code round} from the middle: how far from it what is swung was drawn at the moment it landed, in blocks. */
    private static double gap(Weapon w, float[] way, boolean heavy, boolean left, double far, double high, float round, float speed) {
        Swing s = new Swing();
        s.with(w, left);
        s.draw();
        if (heavy) {
            s.hold();
            for (int i = 0; i < 40; i++) {
                s.tick(TICK);
            }
            s.let(way);
        } else {
            s.aim(way);
        }
        float at = s.stabs() ? 0 : round;
        // They look at what they mean to hit, along x.
        double pitch = Math.atan2(high - Player.EYE_HEIGHT, far);
        double[] f = {Math.cos(pitch), Math.sin(pitch), 0};
        double[] d = {-Math.sin(pitch) * s.up(), Math.cos(pitch) * s.up(), -s.left()};
        double long_ = Math.hypot(far, high - Player.EYE_HEIGHT);
        double[] spot = new double[3];
        for (int i = 0; i < 3; i++) {
            spot[i] = (f[i] * Math.cos(at) + d[i] * Math.sin(at)) * long_ + (i == 1 ? Player.EYE_HEIGHT : 0);
        }
        if (spot[1] > 1.85 || spot[1] < 0.05) {
            return -1; // nobody is there
        }
        Stance stance = new Stance();
        stance.swing = s;
        stance.aims = (float) pitch;
        stance.leftly = left;
        stance.dt = TICK;
        stance.vx = speed;
        stance.pace = Math.min(1, speed * 0.3f);
        Item hand = w.item();
        // A figure of its own: the one that is drawn with is there only once.
        Actor actor = new Actor();
        float hips = Float.NaN;
        for (int i = 0; i < 200; i++) {
            s.goesFor(spot[0], spot[1], spot[2], at);
            s.tick(TICK);
            boolean there = s.cuts() && s.to() >= at || !s.coming();
            if (there) {
                s.arrives(spot[0], spot[1], spot[2], at);
                s.met(0.4f);
            }
            stance.goesFor(0, 0, 0);
            stance.step += TICK * speed * 4;
            stance.hand = hand == null ? null : hand.kind();
            actor.free(LOOK, 0, 0, 0, stance);
            float now = actor.at[Look.HIPS].x;
            double[] steps = STEPS.get();
            if (steps != null && !Float.isNaN(hips)) {
                steps[0] = Math.max(steps[0], Math.abs(now - hips));
            }
            hips = now;
            if (there) {
                return off(actor, s, hand, spot, left, pitch);
            }
        }
        throw new AssertionError(w + " never got there");
    }

    /** From the part of it that does the harm to the spot. */
    private static double off(Actor actor, Swing s, Item hand, double[] spot, boolean left, double pitch) {
        Affine fist = new Affine();
        actor.hand(LOOK, fist, left);
        float[] part = Steel.strikes(hand == null ? null : hand.kind(), s.with(), s, false);
        double[] steel = hand == null || s.with().worn() || Things.of(hand).grip() != Things.Grip.HAFT ? null : drawn(fist, s, hand, pitch);
        if (steel == null) {
            return Math.max(0, Math.sqrt(sq(spot[0] - fist.x) + sq(spot[1] - fist.y) + sq(spot[2] - fist.z)) - part[2] * U); // out to the end of a blade on the arm, too
        }
        if (s.with().grip.turned()) {
            steel = new double[]{steel[3], steel[4], steel[5], steel[0], steel[1], steel[2]};
        }
        double x = steel[3] - steel[0];
        double y = steel[4] - steel[1];
        double z = steel[5] - steel[2];
        double n = Math.sqrt(sq(x) + sq(y) + sq(z));
        if (s.with().roundabout() && !s.stabs()) {
            // It is the loose end that hits: where it is tied, and on from there the way it points.
            float[] l = s.loose();
            double k = (Wield.TIED + 6) * U / n;
            double[] end = {fist.x + x * k, fist.y + y * k, fist.z + z * k};
            end[0] += (l[2] * Math.cos(pitch) - l[1] * Math.sin(pitch)) * Wield.LOOSE * U;
            end[1] += (l[2] * Math.sin(pitch) + l[1] * Math.cos(pitch)) * Wield.LOOSE * U;
            end[2] += -l[0] * Wield.LOOSE * U;
            return Math.sqrt(sq(end[0] - spot[0]) + sq(end[1] - spot[1]) + sq(end[2] - spot[2]));
        }
        float on = Steel.ends(Things.of(hand), s.with(), 1, s.stabs() ? 1 : 0)[1];
        double more = 0;
        if (s.with() == Weapon.FIRST_LIGHT) { // all of it is light, from its beam's end on
            more = RelicsHeld.LIGHT / Look.UNIT + 5.4 - Things.of(hand).z1();
            steel = new double[]{steel[0], steel[1], steel[2], steel[3] + x * more * U / n, steel[4] + y * more * U / n, steel[5] + z * more * U / n};
            x = steel[3] - steel[0];
            y = steel[4] - steel[1];
            z = steel[5] - steel[2];
            n = Math.sqrt(sq(x) + sq(y) + sq(z));
        }
        double best = 99;
        for (float p = part[0]; p <= part[2] + 0.01f; p += 0.25f) {
            double k = 1 - (on - p) * U / n;
            best = Math.min(best, Math.sqrt(sq(steel[0] + x * k - spot[0]) + sq(steel[1] + y * k - spot[1]) + sq(steel[2] + z * k - spot[2])));
        }
        return best;
    }

    /** The line of what lies in that fist, as it is turned by the blow. */
    private static double[] drawn(Affine fist, Swing s, Item hand, double pitch) {
        float[] p = new float[Swing.SIZE];
        s.pose(1, p);
        Affine a = new Affine().set(fist);
        Wield.turn(a, Things.of(hand), hand.kind(), p, new Affine().stand(0, 0, 0, 0, 1).pitch((float) -pitch));
        return Steel.drawn(a, Things.of(hand), 0, 0, 0);
    }

    private static double sq(double v) {
        return v * v;
    }

    /** Everything a weapon is swung at, in every way it is: how far off it was, by what was done. {@code less}: how much nearer than as far as it reaches. */
    private static List<String> apart(Weapon w, double less, double most, double[] sum) {
        List<String> wrong = new ArrayList<>();
        for (float[] way : WAYS) {
            for (int how = 0; how < 4; how++) {
                boolean heavy = (how & 1) != 0;
                boolean other = how > 1;
                for (double high : HIGH) {
                    for (float round : new float[]{-0.3f, 0, 0.3f}) {
                        double up = high - Player.EYE_HEIGHT;
                        Weapon.Goes goes = w.goes(way);
                        double reach = w.reaches(goes.stab(), heavy) - less;
                        double far = Math.sqrt(Math.max(0, reach * reach - up * up));
                        // The other hand while they walk.
                        double g = far < 0.55 ? -1 : gap(w, way, heavy, other, far, high, round, other ? 2.5f : 0);
                        if (g < 0) {
                            continue;
                        }
                        sum[0] += g;
                        sum[1]++;
                        if (g > most) {
                            wrong.add(String.format(Locale.ROOT, "%s %s %s, %.2f off, %.1f high, %.1f round: %.2f short", w, heavy ? "heavy" : "quick", Arrays.toString(way), far, high, round, g));
                        }
                    }
                }
            }
        }
        return wrong;
    }

    /** At any distance one fights at it is on the spot, whichever weapon, blow and hand, and however high that is. */
    @ParameterizedTest
    @EnumSource(Weapon.class)
    void whatHurtsTouches(Weapon w) {
        org.junit.jupiter.api.Assumptions.assumeTrue(w != Weapon.STING && w != Weapon.BROW, "no hand swings that");
        for (double less : new double[]{0.25, 0.5, 0.9}) {
            assertEquals(List.of(), apart(w, less, 0.16, new double[2]), "nearer by " + less + " than it reaches: what it hits it isn't seen to touch");
        }
    }

    /** And no weapon reaches further than whoever holds it can go for something with a step and an arm. */
    @ParameterizedTest
    @EnumSource(Weapon.class)
    void noneReachesFurtherThanAnArmAndAStep(Weapon w) {
        org.junit.jupiter.api.Assumptions.assumeTrue(w != Weapon.STING && w != Weapon.BROW, "no hand swings that");
        double[] sum = new double[2];
        apart(w, 0, 9, sum);
        assertTrue(sum[0] / sum[1] < 0.06, String.format(Locale.ROOT, "%s, as far off as it reaches, is %.2f short on the whole: it says it reaches %.1f", w, sum[0] / sum[1], w.reach));
    }

    @Test
    void theyDoNotJumpThere() {
        for (Weapon w : Weapon.values()) {
            for (boolean heavy : new boolean[]{false, true}) {
                double[] most = new double[1];
                STEPS.set(most);
                gap(w, new float[]{1, 0}, heavy, false, w.reaches(false, heavy) - 0.3, 1.3, 0, 0);
                STEPS.remove();
                assertTrue(most[0] < 0.42, w + " takes them " + most[0] + " blocks in a tick");
            }
        }
    }

    /** The furthest their hips went in a tick, if that is asked for. */
    private static final ThreadLocal<double[]> STEPS = new ThreadLocal<>();
}
