package com.example.abyss.life;

import com.example.abyss.life.Effort.Does;
import com.example.abyss.life.Stance.Way;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a whole body does while it uses something: that it is there when it should be, is over when it should be, and that nothing about it jumps. */
class EffortTest {

    private static final float DT = 1 / 480f;

    private final Look look = Look.of(Look.SHIRT, Look.TROUSER);
    private final Actor actor = new Actor();
    private final Effort effort = new Effort();
    private final Stance s = new Stance();

    private float[] joints() {
        actor.free(look, 0, 0, 0, s);
        float[] at = new float[Look.JOINTS * 3];
        for (int j = 0; j < Look.JOINTS; j++) {
            at[j * 3] = actor.at[j].x;
            at[j * 3 + 1] = actor.at[j].y;
            at[j * 3 + 2] = actor.at[j].z;
        }
        return at;
    }

    private void tick() {
        effort.along(s.yaw);
        effort.follows(s.yaw, DT);
        effort.tick(DT);
        s.t += DT;
        s.dt = DT;
        s.way = Way.FOOT;
        s.effort = effort;
    }

    /** As it goes on, with what has to be said every tick. */
    private void says(Does d, float t) {
        switch (d) {
            case WHIRLS -> {
                float charge = Math.min(1, t / 2);
                effort.circles(-5 * t - 2.75 * t * t, -(4.5 + 5.5 * t), charge);
            }
            case HAULS, YANKED -> effort.hauls(0.9, 0.3, 0.3, 5 * DT, d == Does.YANKED, d == Does.YANKED && t > 0.4f);
            case SHAKES -> effort.shakes(1);
            default -> effort.keeps(d);
        }
    }

    @Test
    void nothingJumpsWhateverTheyUse() {
        for (Does d : Does.values()) {
            effort.stops();
            tick();
            float[] was = joints();
            boolean begins = d == Does.HURLED || d == Does.POINTS || d == Does.FLICKS || d == Does.CAUGHT || d == Does.SPINS || d == Does.BLOWS || d == Does.STUNNED || d == Does.HEAVES || d == Does.LOBS || d == Does.TEARS;
            double worst = 0;
            float when = 0;
            for (int i = 0; i < 480 * 3; i++) {
                float t = i * DT;
                if (begins && i == 40) {
                    effort.begins(d);
                } else if (!begins && t < 1.6f) {
                    says(d, t);
                }
                if (d == Does.HURLED && i == 160) {
                    effort.jerks();
                }
                tick();
                float[] now = joints();
                for (int k = 0; k < now.length; k += 3) {
                    double far = Math.sqrt(Math.pow(now[k] - was[k], 2) + Math.pow(now[k + 1] - was[k + 1], 2) + Math.pow(now[k + 2] - was[k + 2], 2));
                    if (far > worst) {
                        worst = far;
                        when = t;
                    }
                }
                was = now;
            }
            assertTrue(worst < 0.075, d + ": " + worst + " blocks between two pictures at " + when + " s");
        }
    }

    @Test
    void whatIsOverIsOver() {
        tick();
        float[] rest = joints();
        for (Does d : Does.values()) {
            effort.stops();
            if (d == Does.WHIRLS || d == Does.HAULS || d == Does.YANKED || d == Does.SHAKES) {
                for (int i = 0; i < 400; i++) {
                    says(d, i * DT);
                    tick();
                }
            } else {
                effort.begins(d);
            }
            for (int i = 0; i < 480 * 3; i++) {
                tick();
            }
            assertEquals(0, effort.of(d), 1e-4, d.name());
            assertEquals(0, Math.IEEEremainder(effort.spun(), 2 * Math.PI), 0.02, d + ": they look where they looked");
        }
        s.t = 0;
        float[] now = joints();
        for (int k = 0; k < now.length; k++) {
            assertEquals(rest[k], now[k], 0.03, "they stand as before");
        }
    }

    @Test
    void theyGoRoundWithWhatCirclesThem() {
        float t = 0;
        double at = 0;
        for (int i = 0; i < 480 * 2; i++) {
            t += DT;
            float charge = Math.min(1, t / 2);
            at -= (4.5 + 11.5 * charge) * DT;
            effort.circles(at, -(4.5 + 11.5 * charge), charge);
            tick();
        }
        assertEquals(0, Math.IEEEremainder(at - effort.spun(), 2 * Math.PI), 0.35, "it is before them all the way round");
        assertTrue(effort.spins() > 0.95f);
    }

    @Test
    void aPunchGoesOutAtTheHeightOfTheirShoulder() {
        Swing swing = new Swing();
        swing.with(Weapon.FAR_FIST, false);
        swing.strike(new float[]{1, 0}, true);
        s.swing = swing;
        s.way = Way.FOOT;
        double far = 0;
        double high = 0;
        for (int i = 0; i < 480 * 2; i++) {
            swing.tick(DT);
            tick();
            joints();
            Affine h = new Affine();
            actor.hand(look, h, false);
            double out = h.x * Math.cos(s.yaw) + h.z * Math.sin(s.yaw);
            if (out > far) {
                far = out;
                high = h.y;
            }
        }
        assertTrue(far > 0.75, "right out before them: " + far);
        assertTrue(high > 1.0 && high < 1.5, "from the shoulder: " + high);
    }
}
