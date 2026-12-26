package com.example.abyss.life;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Effort.Does;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Everything that can be held, swung or done, done squatting, in the middle of a jump and while they squat down or get up: whether they or what they hold go into
 * the ground, whether they get up for it who should stay low, and whether anything jumps.
 */
@Execution(ExecutionMode.SAME_THREAD) // whoever is drawn is worked out in one place, one after another
@ResourceLock("life/Puppet") // whoever is drawn is worked out in one place
class PosturesTest {

    private static final float DT = 1 / 120f;
    /** Squatting they are a block and a fifth high; and a helmet, and somebody who leans, a bit more. */
    private static final float HIGHEST = 1.5f;
    /** So deep soles and knees may be in the ground, and what is swung may be. */
    private static final float SINKS = 0.09f;
    private static final float DIGS = 0.17f;
    /** So far a hand goes in a hundred-and-twentieth of a second when it strikes. */
    private static final float JUMPS = 0.41f;

    private enum How {STANDING, LOW, LOW_WALKING, AIR, LANDING, LOW_IN_AIR, RISING}

    private interface Act {
        void at(Swing w, Effort e, Stance s, float t, int i);
    }

    private record Move(String name, Kind hand, Weapon with, Act act) {
    }

    private static final float[] ACROSS = {1, 0};
    private static final float[] DOWN = {0, -1};

    private static List<Move> blows() {
        List<Move> all = new ArrayList<>();
        for (Kind k : Kind.values()) {
            Weapon w = Weapon.of(k);
            if (w == Weapon.LUMP) {
                continue;
            }
            all.add(new Move(k + " across", k, w, (s, e, st, t, i) -> {
                if (i == 0) {
                    s.strike(ACROSS, false);
                }
            }));
            all.add(new Move(k + " down", k, w, (s, e, st, t, i) -> {
                if (i == 0) {
                    s.strike(DOWN, true);
                }
            }));
            all.add(new Move(k + " ahead", k, w, (s, e, st, t, i) -> {
                if (i == 0) {
                    s.strike(null, true);
                }
            }));
            if (w == Weapon.DOWNSTROKE) {
                continue; // whoever holds that back leaps with it
            }
            all.add(new Move(k + " held back", k, w, (s, e, st, t, i) -> {
                if (i == 0) {
                    s.casts(true);
                    s.draw();
                } else if (i == 24) {
                    s.hold();
                } else if (i == 60) {
                    s.let(ACROSS);
                }
            }));
        }
        return all;
    }

    private static List<Move> efforts() {
        List<Move> all = new ArrayList<>();
        for (Does d : Does.values()) {
            Kind k = switch (d) {
                case WHIRLS, HURLED -> Kind.SMALL_MOON;
                case HAULS, YANKED -> Kind.GIVE_AND_TAKE;
                case BLOWS -> Kind.BOTTLE_OF_BREATH;
                case CAUGHT -> Kind.CRESCENT;
                case HEAVES -> Kind.FOLDING_STAIR;
                case SHAKES -> Kind.PATIENT_HAMMER;
                case TWIRLS, LOBS -> Kind.GRAPNEL;
                default -> null;
            };
            all.add(new Move(d.name(), k, null, (s, e, st, t, i) -> {
                switch (d) {
                    case WHIRLS -> e.circles(-5 * t - 2.75 * t * t, -(4.5 + 5.5 * t), Math.min(1, t));
                    case HAULS, YANKED -> e.hauls(0.95, 0.05, 0, 5 * DT, d == Does.YANKED, d == Does.YANKED && st.way == Stance.Way.AIR);
                    case TWIRLS -> e.twirls(6.5 * t + 2.9 * t * t, Math.min(1, t / 1.3f));
                    case SHAKES -> e.shakes(1);
                    case PAWS, RAMS, REACHES -> {
                        if (t < 0.8f) {
                            e.keeps(d);
                        }
                    }
                    default -> {
                        if (i == 0) {
                            e.begins(d);
                        }
                        if (d == Does.HURLED && i == 20) {
                            e.jerks();
                        }
                    }
                }
            }));
        }
        return all;
    }

    private static List<Move> others() {
        List<Move> all = new ArrayList<>();
        for (Kind k : Kind.values()) {
            all.add(new Move(k + " in the hand", k, null, (s, e, st, t, i) -> {
            }));
        }
        all.add(new Move("the bow", Kind.BOW, null, (s, e, st, t, i) -> st.draws = Math.min(1, t * 2)));
        all.add(new Move("The Last Word", Kind.LAST_WORD, null, (s, e, st, t, i) -> st.brace.tick(DT, t < 0.9f, Math.min(1, t))));
        all.add(new Move("the hammer that has waited", Kind.PATIENT_HAMMER, Weapon.PATIENT_HAMMER, (s, e, st, t, i) -> {
            if (i == 0) {
                s.draw();
            } else if (i == 24) {
                s.hold();
            } else if (i == 60) {
                s.pounds();
            } else if (i > 60 && !s.pounded()) {
                s.aloft(st.y > 0.3f + s.poundsIn() * Math.max(0, -st.vy));
            } else if (s.pounded()) {
                s.slams();
            }
        }));
        return all;
    }

    private final Puppet puppet = new Puppet();
    private float body;
    private float top;
    private float thing;

    /** How low and high they are, and how low what is in their hand is, to the corner of every cube. */
    private void measures(Stage stage) {
        body = thing = 9;
        top = -9;
        float[] joints = stage.joints();
        float[] hung = new float[Stage.JOINT_FLOATS];
        for (Stage.Batch b : stage.batches()) {
            Figure.Mesh m = b.figure.mesh(b.lod);
            int[] v = m.vertices();
            boolean them = b.figure.joints() >= Look.JOINTS;
            for (int k = 0; k < b.count; k++) {
                int first = (int) b.members[k * 4];
                for (int i = 0; i + 1 < v.length; i += 2) {
                    int o = (first + (v[i + 1] >>> 16)) * Stage.JOINT_FLOATS;
                    int p = v[i];
                    float ax = m.originX() + (p & 255) * m.cube();
                    float ay = m.originY() + (p >> 8 & 255) * m.cube();
                    float az = m.originZ() + (p >> 16 & 255) * m.cube();
                    float[] j = joints;
                    if (b.members[k * 4] != first && v[i + 1] >>> 16 == Look.SKIRT) {
                        Cloth.weigh(joints, (first - Cloth.NODES) * Stage.JOINT_FLOATS, ax, ay, az, hung);
                        j = hung;
                        o = 0;
                    }
                    float y = j[o + 4] * ax + j[o + 5] * ay + j[o + 6] * az + j[o + 7];
                    if (them) {
                        body = Math.min(body, y);
                        if (v[i + 1] >>> 16 == Look.NECK) {
                            top = Math.max(top, y);
                        }
                    } else {
                        thing = Math.min(thing, y);
                    }
                }
            }
        }
    }

    /** The most of what is wrong with a move: how far they are in the ground, how far what they hold is, how high their head is, and how far a joint goes between two pictures. */
    private record Found(float sinks, float digs, float rises, float leaps, float when, int joint) {
    }

    private Found goes(Move m, How how) {
        Stance s = new Stance();
        Swing w = new Swing();
        Effort e = new Effort();
        s.effort = e;
        s.brace = new Brace();
        s.dt = DT;
        s.swing = w;
        if (m.with != null) {
            w.with(m.with, false);
        }
        Item hand = m.hand == null ? null : new Item(m.hand);
        float y = 0;
        float vy = 0;
        int first = 48;
        float sinks = 0;
        float digs = 0;
        float rises = 0;
        float leaps = 0;
        float when = 0;
        int joint = 0;
        float[] was = null;
        int last = first + (m.with == null && m.name.endsWith("in the hand") ? 70 : 170);
        for (int i = 0; i < last; i++) {
            float t = (i - first) * DT;
            s.low = switch (how) {
                case LOW, LOW_WALKING, LOW_IN_AIR -> Math.min(1, i * DT * 8);
                case RISING -> Math.clamp(i < first + 40 ? i * DT * 8 : 1 - (i - first - 40) * DT * 8, 0f, 1f);
                case AIR, LANDING, STANDING -> 0;
            };
            if (how == How.AIR || how == How.LANDING || how == How.LOW_IN_AIR) {
                if (i == first + (how == How.LANDING ? 6 : -12)) {
                    vy = 8.6f;
                }
                y += vy * DT;
                vy -= 24 * DT;
                if (y <= 0) {
                    y = vy = 0;
                }
            }
            s.way = y > 0 ? Stance.Way.AIR : Stance.Way.FOOT;
            s.vx = how == How.LOW_WALKING ? 1.6f : 0;
            s.vy = vy;
            s.y = y;
            s.t += DT;
            if (i >= first) {
                m.act.at(w, e, s, t, i - first);
            }
            w.tick(DT);
            e.along(s.yaw);
            e.follows(s.yaw, DT);
            e.tick(DT);
            Stage stage = new Stage();
            puppet.show(stage, s, hand, List.of(), 0, y, 0, 1);
            Affine[] at = Puppet.shown();
            float[] now = new float[Look.JOINTS * 3];
            for (int j = 0; j < Look.JOINTS; j++) {
                now[j * 3] = at[j].x;
                now[j * 3 + 1] = at[j].y - y;
                now[j * 3 + 2] = at[j].z;
            }
            for (int k = 0; was != null && k < now.length; k += 3) {
                float far = (float) Math.sqrt(Math.pow(now[k] - was[k], 2) + Math.pow(now[k + 1] - was[k + 1], 2) + Math.pow(now[k + 2] - was[k + 2], 2));
                if (far > leaps) {
                    leaps = far;
                    when = t;
                    joint = k / 3;
                }
            }
            was = now;
            if (i % 6 == 0 && i >= first - 6 && y == 0) {
                measures(stage);
                sinks = Math.max(sinks, -body);
                digs = Math.max(digs, thing > 5 ? 0 : -thing);
                if (s.low == 1) {
                    rises = Math.max(rises, top);
                }
            }
        }
        return new Found(sinks, digs, rises, leaps, when, joint);
    }

    /** What is wrong with a move, against how it is for somebody who stands: a hammer goes into the ground from there too, until there is ground to stop it. */
    private void judges(Move m, How how, Found f, Found stands, List<String> wrong) {
        if (f.sinks > Math.max(SINKS, stands.sinks + 0.02f)) {
            wrong.add(m.name + " " + how + ": they are " + f.sinks + " in the ground");
        }
        if (f.digs > Math.max(DIGS, stands.digs + DIGS) + (how == How.LANDING && m.with != null ? 0.35f : 0)) { // what is swung as they land goes down with them
            wrong.add(m.name + " " + how + ": what they hold is " + f.digs + " in the ground");
        }
        if (f.rises > HIGHEST) {
            wrong.add(m.name + " " + how + ": they are up to " + f.rises + " high");
        }
        if (f.leaps > Math.max(JUMPS, stands.leaps * 1.2f)) {
            wrong.add(m.name + " " + how + ": a joint jumps " + f.leaps + " at " + f.when + " s, number " + f.joint);
        }
    }

    private void all(List<Move> moves) {
        puppet.wear(Outfit.player(Map.of(), 0.5f, null, null));
        puppet.now();
        List<String> wrong = new ArrayList<>();
        for (Move m : moves) {
            Found stands = goes(m, How.STANDING);
            for (How h : How.values()) {
                if (h != How.STANDING) {
                    judges(m, h, goes(m, h), stands, wrong);
                }
            }
        }
        assertTrue(wrong.isEmpty(), wrong.size() + " of " + moves.size() * (How.values().length - 1) + ":\n" + String.join("\n", wrong));
    }

    @Test
    void everyBlowCanBeStruckFromAnyPosture() {
        all(blows());
    }

    @Test
    void whatTakesTheWholeBodyCanBeDoneInAnyPosture() {
        all(efforts());
    }

    @Test
    void whatIsInTheirHandStaysOutOfTheGround() {
        all(others());
    }
}
