package com.example.abyss.life;

import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.example.abyss.life.Look.HIPS;
import static com.example.abyss.life.Look.SHOULDER_L;
import static com.example.abyss.life.Look.SHOULDER_R;
import static com.example.abyss.life.Look.WAIST;

/**
 * Puts somebody who moves by themselves on the stage, with what they hold and what hangs on their hooks: the player seen from
 * outside or down their own arms, and townspeople off their timetable. The player's body is made again, on a thread of its
 * own, whenever they look different.
 */
public final class Puppet {

    /** Blocks a unit of a figure. */
    public static final float UNIT = Look.UNIT;
    /** How big a cube of a figure is, in units. */
    public static final float CUBE = Look.CUBE;

    /** Where what hangs outside goes, in units: at the right hip, at the left; and what is long, across the back. */
    private static final float[][] HOOKS = {{-7.6f, 29.5f, -0.5f}, {7.6f, 29.5f, -0.5f}, {5, 40, -10.5f}, {-5, 40, -10.5f}};

    private static final Actor ACTOR = new Actor();
    private static final Affine[] ONE = {new Affine()};
    private static final Affine[] TWO = {new Affine(), new Affine()};
    private static final Affine HELD = new Affine();
    /** What moves by itself of whoever nobody says anything about. */
    static final Extras.Doing STILL = new Extras.Doing();
    private static final Affine[] UPPER = {new Affine(), new Affine()};

    private Outfit.Body body;
    private String key = "";
    private CompletableFuture<Outfit.Body> next;

    /** Where a hand of a blow is as they see it themselves: to the left, up and ahead of their eyes. */
    private static float[] before(int at, float offYaw, float offPitch) {
        return new float[]{-0.07f + (BLADE[at] + 4) * 0.033f - 0.55f * offYaw, -0.2f + (BLADE[at + 1] - 40) * 0.0235f + 0.5f * offPitch, 0.3f + 0.024f * BLADE[at + 2]};
    }

    /** From now on they look like this; the old look stays until the new one is made. */
    public void wear(Outfit o) {
        if (next != null && next.isDone()) {
            body = next.join();
            next = null;
        }
        String k = o.key();
        if (next == null && !k.equals(key)) {
            key = k;
            next = CompletableFuture.supplyAsync(o::figure);
        }
    }

    /** Waits until they look like they should: for pictures. */
    public void now() {
        if (next != null) {
            body = next.join();
            next = null;
        }
    }

    /** Whether there is anything to see of them yet. */
    public boolean made() {
        return body != null;
    }

    /** Shows them from outside, their feet at a place from the camera. */
    public void show(Stage stage, Stance s, Item hand, List<Item> hooks, float x, float y, float z, float open) {
        if (body != null) {
            put(stage, body.look, body.figure, body.figure.colours(), s, hand, hooks, 0, x, y, z, open);
        }
    }

    /** What whoever was put on the stage last had in their hand, as a line in the world, seen from a place in it; or null. */
    static double[] steel(Item hand, double x, double y, double z) {
        return hand == null || !Steel.is(hand.kind()) ? null : Steel.drawn(HELD, Things.of(hand), x, y, z);
    }

    /** How the joints were of whoever was put on the stage last. */
    static Affine[] shown() {
        return ACTOR.at;
    }

    static void put(Stage stage, Look look, Figure figure, int[] colours, Stance s, Item hand, List<Item> hooks, int lod, float x, float y, float z, float open) {
        boolean ropes = ropes(hand);
        s.hand = hand == null || hand == Things.PEBBLE || ropes ? null : hand.kind();
        ACTOR.free(look, x, y, z, s);
        Things.Thing t = hand == null ? null : Things.of(hand);
        LEFT[3] = 0;
        if (s.brace != null && s.brace.how > 0 && hand != null) {
            braced(look, s);
        }
        if (s.effort != null && ropes && !s.oneHand && s.sling == null) {
            spools(look, s);
        }
        boolean lined = s.effort != null && !s.leftHeld && !s.rightHeld && lined(look, s);
        if (s.effort != null && !lined && !s.rightHeld) {
            strains(look, s, hand);
        }
        if (s.hauls != null) {
            Affine on = ACTOR.at[WAIST];
            // From their shoulder as far that way as the arm goes.
            float far = 0.62f * look.tall;
            ACTOR.grips(look, true, on.x + (on.ax * 7 + on.bx * 20) + s.hauls[0] * far, on.y + (on.ay * 7 + on.by * 20) + s.hauls[1] * far, on.z + (on.az * 7 + on.bz * 20) + s.hauls[2] * far, 1);
            ACTOR.hand(look, ONE[0], true);
            LEFT[0] = ONE[0].x;
            LEFT[1] = ONE[0].y;
            LEFT[2] = ONE[0].z;
            LEFT[3] = 1;
        }
        boolean swings = s.swing != null && s.swing.on();
        boolean bow = s.draws >= 0 && hand != null && hand.kind() == Kind.BOW;
        Affine a = ONE[0];
        if (swings || bow) {
            FACING.stand(0, 0, 0, s.turned(), 1).pitch(-s.aims);
        }
        if (swings) {
            s.swing.pose(s.alpha, BLADE);
            if (s.effort != null) {
                s.effort.holds(BLADE);
            }
        }
        if (bow) {
            ACTOR.hand(look, a, true);
            Wield.aims(a, a.x, a.y, a.z, FACING, Look.UNIT * look.tall, 0.22f);
            float back = Wield.nock(s.draws) * Look.UNIT * look.tall;
            ACTOR.grips(look, false, a.x - FACING.cx * back, a.y - FACING.cy * back, a.z - FACING.cz * back, 1);
        } else if (hand != null) {
            boolean left = swings ? s.swing.leftly() : s.leftly;
            switch (t.grip()) {
                case ARMS -> {
                    Look.Held h = Things.held(hand.kind());
                    a.set(ACTOR.at[WAIST]);
                    if (h == null) {
                        a.move(0, 6, 9); // in both arms before them
                    }
                }
                case HAFT -> {
                    ACTOR.hand(look, a, left);
                    if (swings && s.swing.with().grip.both() && !s.leftHeld && !s.rightHeld && !s.leftly && !s.swing.shoves() && !s.swing.pitches()) {
                        both(look, a, s.swing.with().grip.other(), left);
                    }
                    Wield.turn(a, t, hand.kind(), swings ? BLADE : null, FACING, s.low);
                    clears(look, s, a, t, swings, left, y);
                }
                default -> {
                    boolean up = !swings && raised(hand);
                    if (up) {
                        raises(look, s, hand.kind(), left);
                    }
                    ACTOR.hand(look, a, left);
                    a.stand(a.x, a.y, a.z, s.turned(), Look.UNIT * look.tall);
                    if (s.effort != null && s.effort.since(Effort.Does.BLOWS) >= 0) {
                        a.pitch(1.15f * s.effort.of(Effort.Does.BLOWS)); // its neck goes where the wind does
                    }
                    if (t.grip() == Things.Grip.PALM) {
                        a.move(0, 1.4f, 1);
                    }
                    if (up && hand.kind() == Kind.UMBRELLA) {
                        a.roll(left ? 0.06f : -0.06f).pitch(s.way == Stance.Way.AIR ? -0.05f : -0.2f); // over the head, not before it
                    }
                }
            }
        }
        Folk.harmed(s.flesh, ACTOR.at);
        stage.add(s.flesh == null ? figure : s.flesh.left(figure), s.flesh == null ? colours : s.flesh.left(colours), lod, ACTOR.at, open, x, y + 0.9f, z, 1.8f);
        if (ropes) {
            if (s.sling != null) {
                // Through both their hands, and on down from there.
                ACTOR.hand(look, HELD, true);
                ACTOR.hand(look, BELOW, false);
                float low = 0.3f;
                HELD.x = (HELD.x + BELOW.x) / 2 - s.sling[0] * low;
                HELD.y = (HELD.y + BELOW.y) / 2 - s.sling[1] * low;
                HELD.z = (HELD.z + BELOW.z) / 2 - s.sling[2] * low;
            } else {
                ACTOR.hand(look, HELD, s.oneHand == s.leftly);
            }
            roped(HELD);
        }
        if (hand != null) {
            HELD.set(a);
            if (ropes) {
                // It is shown with all that is out there of it: art.Grapnel.
            } else if (bow) {
                Wield.bow(stage, HELD, s.draws, true, lod, open, x, y + 1, z);
                if (s.ties != null) {
                    Wield.tied(stage, HELD, s.draws, s.ties, open, x, y + 1, z);
                }
            } else if (hand.kind() == Kind.FLAIL && swings) {
                Wield.flail(stage, HELD, t, s.swing.trails(s.alpha), BLADE[Swing.SHARE], lod, open, x, y + 1, z);
            } else {
                Figure f = hand.kind() == Kind.COIL ? RopeCoil.worn(look.outfit == null ? null : look.outfit.body) : t.figure();
                stage.add(f, f.colours(), lod, ONE, open, x, y + 1, z, 1.5f + t.reach());
            }
            if (lod == 0) {
                Flames.of(stage, hand.kind(), HELD, t, 11);
                RelicsHeld.show(stage, hand, HELD, t, open, 11);
                tip(hand.kind(), HELD, t);
                if (lined) {
                    System.arraycopy(ON, 0, TIP, 0, 3); // it runs through both their hands
                }
                if (s.coils != null && hand.kind() == Kind.BACKBONE && s.coils.shows()) {
                    s.coils.show(stage, figure, ACTOR.at, HELD, s.yaw, swings ? s.swing.leftly() : s.leftly, false, open);
                }
            }
        }
        if (look.outfit != null && !look.outfit.grown.isEmpty()) {
            Extras.Doing d = s.extras == null ? STILL : s.extras;
            Extras.show(stage, look, ACTOR.at, d, lod, x, y, z, open);
            Pairs.motes(stage, look, ACTOR.at, d, lod, x, y, z, open);
        }
        if (s.flesh != null) {
            s.flesh.show(stage, figure, ACTOR.at, lod, open, x, y + 0.9f, z); // it uses ONE of its own
        }
        hang(stage, ACTOR, look, hooks, s.step, s.pace, lod, x, y, z, open);
    }

    /** That arm straight out at what they mean, and the other hand round its wrist; thrown up when it is over, and hanging then. */
    private static void braced(Look look, Stance s) {
        Brace b = s.brace;
        float u = Look.UNIT * look.tall;
        float k = ease(b.how);
        float up = b.flung();
        float spent = b.spent();
        float shakes = b.shakes();
        boolean left = s.leftly;
        FACING.stand(0, 0, 0, b.speaks() ? b.yaw : s.yaw, 1).pitch(-(b.speaks() ? b.pitch : s.aims) - 1.35f * up + 0.95f * spent - 0.05f * b.struck());
        Affine from = ACTOR.at[left ? SHOULDER_L : SHOULDER_R];
        float side = left ? 1 : -1;
        // Not quite straight: it has to give.
        float far = (19.4f - 1.6f * b.struck() - 1.2f * spent) * u;
        float in = -side * 1.2f * u;
        float jx = 0.35f * shakes * Stance.tremble(s.t, 5) * u;
        float jy = 0.45f * shakes * Stance.tremble(s.t, 6) * u;
        ACTOR.grips(look, left, from.x + FACING.cx * far + FACING.ax * (in + jx) + FACING.bx * jy, from.y + FACING.cy * far + FACING.by * jy, from.z + FACING.cz * far + FACING.az * (in + jx) + FACING.bz * jy, k);
        if (left ? s.rightHeld : s.leftHeld) {
            return; // that one is of no use to them
        }
        float holds = k * (1 - Math.min(1, 1.6f * up));
        if (holds > 0.02f) {
            ACTOR.hand(look, HELD, left);
            float back = 7.5f * u;
            float off = 5.2f * u;
            float x = HELD.x - FACING.cx * back - side * FACING.ax * off * 0.75f - FACING.bx * off * 0.45f;
            float y = HELD.y - FACING.cy * back - side * FACING.ay * off * 0.75f - FACING.by * off * 0.45f;
            float z = HELD.z - FACING.cz * back - side * FACING.az * off * 0.75f - FACING.bz * off * 0.45f;
            ACTOR.grips(look, !left, x, y, z, holds);
        }
    }

    /** Where a line that is hauled on goes over their hands, from the camera. */
    private static final float[] ON = new float[3];

    /** Both hands on a line, one before the other, and by turns: whether they have one. */
    private static boolean lined(Look look, Stance s) {
        Effort e = s.effort;
        float k = Math.max(e.of(Effort.Does.HAULS), e.of(Effort.Does.YANKED));
        if (k <= 0.01f) {
            return false;
        }
        float u = Look.UNIT * look.tall;
        Affine on = ACTOR.at[WAIST];
        float[] d = e.line();
        for (int i = 0; i < 3; i++) {
            // From before the middle of their chest.
            ON[i] = (i == 0 ? on.x : i == 1 ? on.y : on.z) + 11 * (i == 0 ? on.bx : i == 1 ? on.by : on.bz) + 3 * (i == 0 ? on.cx : i == 1 ? on.cy : on.cz);
        }
        boolean yanked = e.of(Effort.Does.YANKED) > e.of(Effort.Does.HAULS);
        for (int side = 1; side >= -1; side -= 2) {
            float[] g = yanked ? new float[]{side > 0 ? 1 : 0.72f, 0} : e.grabs(side);
            float far = (6 + (yanked ? 14 : 12.5f) * g[0]) * u;
            float off = side * (0.7f + 2.6f * g[1]) * u;
            float up = 2.2f * g[1] * u;
            float n = Math.max(1e-3f, (float) Math.hypot(d[0], d[2]));
            ACTOR.grips(look, side > 0, ON[0] + d[0] * far + d[2] / n * off, ON[1] + d[1] * far + up, ON[2] + d[2] * far - d[0] / n * off, k);
        }
        return true;
    }

    /** Whether what is in their hands is a grapnel's rope, its iron out there or going round. */
    private static boolean ropes(Item hand) {
        return hand != null && hand.kind() == Kind.GRAPNEL && hand.marks() == 1;
    }

    /** Where the hand was that had a coil of rope in it, of whoever was shown last, from the camera; the last is 0 for none. */
    public static final float[] ROPED = new float[4];

    private static final Affine BELOW = new Affine();

    private static void roped(Affine at) {
        ROPED[0] = at.x;
        ROPED[1] = at.y;
        ROPED[2] = at.z;
        ROPED[3] = 1;
    }

    /** The one hand has the coil before them, and the other goes out along the rope and brings it there. */
    private static void spools(Look look, Stance s) {
        Effort e = s.effort;
        float k = e.of(Effort.Does.SPOOLS);
        if (k <= 0.01f) {
            return;
        }
        float u = Look.UNIT * look.tall;
        float side = s.leftly ? -1 : 1;
        Affine on = ACTOR.at[WAIST];
        float[] d = e.line();
        float[] g = e.strokes();
        float a = 5 * side;
        float b = 5.5f + 1.6f * (1 - g[0]); // it comes up a little to take the next turn
        float c = 10;
        float x = on.x + on.ax * a + on.bx * b + on.cx * c;
        float y = on.y + on.ay * a + on.by * b + on.cy * c;
        float z = on.z + on.az * a + on.bz * b + on.cz * c;
        ACTOR.grips(look, !s.leftly, x, y, z, k);
        float far = (3.5f + 14 * g[0]) * u;
        float off = -side * (1 + 2.8f * g[1]) * u;
        float n = Math.max(1e-3f, (float) Math.hypot(d[0], d[2]));
        ACTOR.grips(look, s.leftly, x + d[0] * far + d[2] / n * off, y + d[1] * far + 1.6f * g[1] * u, z + d[2] * far - d[0] / n * off, k);
    }

    /** What else of their hands goes by where they aim: a hand that points, and two round something that a wind comes out of. */
    private static void strains(Look look, Stance s, Item hand) {
        Effort e = s.effort;
        float points = e.of(Effort.Does.POINTS);
        float blows = e.of(Effort.Does.BLOWS);
        if (points <= 0 && (blows <= 0 || hand == null)) {
            return;
        }
        float u = Look.UNIT * look.tall;
        FACING.stand(0, 0, 0, s.turned(), 1).pitch(-s.aims);
        Affine from = ACTOR.at[s.leftly ? SHOULDER_L : SHOULDER_R];
        float side = s.leftly ? 1 : -1;
        if (points > 0) {
            ACTOR.grips(look, s.leftly, from.x + FACING.cx * 20 * u, from.y + FACING.cy * 20 * u, from.z + FACING.cz * 20 * u, points);
            return;
        }
        float hard = e.gale();
        float far = (17 - 3.5f * hard * e.full()) * u;
        float in = -side * 5.2f * u + 0.3f * hard * Stance.tremble(s.t, 5) * u;
        float up = -2.5f * u + 0.35f * hard * Stance.tremble(s.t, 6) * u;
        float x = from.x + FACING.cx * far + FACING.ax * in + FACING.bx * up;
        float y = from.y + FACING.cy * far + FACING.ay * in + FACING.by * up;
        float z = from.z + FACING.cz * far + FACING.az * in + FACING.bz * up;
        ACTOR.grips(look, s.leftly, x, y, z, blows);
        if (!s.leftHeld) {
            float o = -side * 4.6f * u;
            ACTOR.grips(look, !s.leftly, x + FACING.ax * o - FACING.bx * 1.5f * u, y + FACING.ay * o - FACING.by * 1.5f * u, z + FACING.az * o - FACING.bz * 1.5f * u, blows);
        }
    }

    /** What their whole body does with what they hold, in what {@link #arms} shows next; or null. */
    public Effort effort;

    /** How they hold The Last Word, in what {@link #arms} shows next; or null. */
    public Brace brace;

    /** How far they hang from what is in their hand, in what {@link #arms} shows next, 0 to 1. */
    public float hangs;

    /** How far their arm is up at the side, 0 to 1, because something goes round over their head: so that they see past it. */
    public float whirls;

    /** Whether something is held up, and not only held: an umbrella that is open, a ring that thickens the air. */
    static boolean raised(Item i) {
        return i.marks() == 1 && (i.kind() == Kind.UMBRELLA || i.kind() == Kind.THICK_AIR);
    }

    /** The arm that does that. */
    private static void raises(Look look, Stance s, Kind k, boolean left) {
        Affine on = ACTOR.at[WAIST];
        FACING.stand(0, 0, 0, s.yaw, Look.UNIT * look.tall);
        boolean hangs = k == Kind.UMBRELLA && s.way == Stance.Way.AIR;
        float side = (left ? 1 : -1) * (k == Kind.THICK_AIR ? 4 : hangs ? 3 : 6);
        float high = k == Kind.THICK_AIR ? 15 : hangs ? 27 : 9;
        float ahead = k == Kind.THICK_AIR ? 19 : hangs ? 3 : 9;
        ACTOR.grips(look, left, on.x + FACING.ax * side + FACING.cx * ahead, on.y + FACING.by * high, on.z + FACING.az * side + FACING.cz * ahead, 1);
    }

    private static final Affine WAS = new Affine();

    /**
     * So near the ground they hold what they have just so far up that it isn't in it: the arm is raised, and what is in the hand goes with it as it lies there.
     *
     * @param ground how high that is
     */
    private static void clears(Look look, Stance s, Affine a, Things.Thing t, boolean swings, boolean left, float ground) {
        float low = s.way != Stance.Way.FOOT && s.way != Stance.Way.AIR ? 0 : Math.max(s.low, Pose.ramp(ACTOR.drop, 3, 9) * (swings ? 1 - BLADE[Swing.SHARE] : 1)); // or their knees give as they land
        float in = low > 0 ? Math.clamp(ground - t.lowest(a), 0f, 0.5f) * low : 0;
        s.lifts += (in - s.lifts) * (1 - (float) Math.exp(-s.dt * 24));
        if (s.lifts < 0.005f) {
            return;
        }
        ACTOR.hand(look, WAS, left);
        float x = WAS.x;
        float y = WAS.y;
        float z = WAS.z;
        ACTOR.lifts(look, left, s.lifts);
        ACTOR.hand(look, WAS, left);
        a.x += WAS.x - x;
        a.y += WAS.y - y;
        a.z += WAS.z - z;
        if (swings && s.swing.with().grip.both() && !s.leftHeld && !s.rightHeld && !s.leftly && !s.swing.shoves() && !s.swing.pitches()) {
            both(look, WAS, s.swing.with().grip.other(), left);
        }
    }

    /** The other hand takes hold of what is swung: where it belongs, or nearer to the first one if their arm is too short for that. */
    private static void both(Look look, Affine fist, float other, boolean left) {
        if (takes(look, fist, other, left)) {
            return;
        }
        // As far along as their arm goes.
        float near = 0.3f;
        float far = 1;
        for (int i = 0; i < 6; i++) {
            float k = (near + far) / 2;
            if (takes(look, fist, other * k, left)) {
                near = k;
            } else {
                far = k;
            }
        }
        takes(look, fist, other * near, left);
    }

    private static boolean takes(Look look, Affine fist, float on, boolean left) {
        float[] p = Wield.other(fist, BLADE, FACING, on);
        return ACTOR.grips(look, !left, p[0], p[1], p[2], BLADE[Swing.SHARE]) < 0.6f;
    }

    /** What hangs on somebody: at their hips, and what is long across their back; outside whatever they wear. */
    static void hang(Stage stage, Actor actor, Look look, List<Item> hooks, float step, float pace, int lod, float x, float y, float z, float open) {
        Kind over = look.outfit == null ? null : look.outfit.body;
        int hip = 0;
        int back = 2;
        for (Item i : hooks) {
            Things.Thing t = Things.hung(i.kind());
            boolean longer = t.reach() > 0.4f && i.kind() != Kind.COIL;
            if (longer ? back > 3 : hip > 1) {
                continue;
            }
            float[] p = HOOKS[longer ? back++ : hip++];
            Affine a = ONE[0].set(actor.at[longer ? WAIST : HIPS]).move(p[0] + (longer ? 0 : Math.signum(p[0]) * Clothes.out(over, p[0] > 0 ? 1 : -1)), p[1] - (longer ? 30 : 28), p[2] - (longer ? Clothes.behind(over) : 0));
            float swing = pace * 0.22f * (float) Math.sin(step * 2 + hip);
            if (t.grip() == Things.Grip.HAFT) {
                // Head down at the hip, head up across the back.
                a.pitch(longer ? 0 : swing);
                if (t.upright()) {
                    a.roll(longer ? (p[0] > 0 ? 0.5f : -0.5f) : (float) Math.PI);
                } else {
                    a.pitch((float) Math.PI / 2 + (longer ? 0.5f : 0.15f));
                }
            } else {
                a.pitch(swing).turn(p[0] > 0 ? 1.57f : -1.57f);
                float[] g = t.figure().pivot(0);
                a.move(0, g[1] - t.y1(), 0);
            }
            stage.add(t.figure(), t.figure().colours(), lod, ONE, open, x, y + 1, z, 1.5f);
        }
    }

    private static final float[] BLADE = new float[Swing.SIZE];
    private static final Affine FACING = new Affine();

    private Swing swing;
    private float swingAlpha;
    private float aimYaw;
    private float aimPitch;

    /** They swing a blade in what {@link #arms} shows next, at something that is that way: radians, up is positive. */
    public void swings(Swing s, float alpha, float yaw, float pitch) {
        swing = s;
        swingAlpha = alpha;
        aimYaw = yaw;
        aimPitch = pitch;
    }

    private Flesh lost;
    private String without = "";
    private boolean leftHanded;
    private boolean oneArmed;

    /** What of them is gone, and which hand they use. */
    public Flesh maim(Injuries i) {
        String now = java.util.Arrays.toString(Wounds.levels(i)) + java.util.Arrays.toString(Wounds.bound(i));
        if (body != null && !now.equals(without)) {
            without = now;
            lost = Flesh.lost(body.figure, i);
        }
        boolean right = i.of(Injuries.Part.RIGHT_ARM).compareTo(Injuries.State.BROKEN) >= 0;
        boolean left = i.of(Injuries.Part.LEFT_ARM).compareTo(Injuries.State.BROKEN) >= 0;
        leftHanded = right && !left;
        oneArmed = right || left;
        return lost;
    }

    private float draws = -1;
    /** What is tied to the arrow on their string, or null. */
    public Kind ties;
    /** How far a bow hangs, that isn't drawn. */
    private float low = 1;

    /** They hold a bow up, drawn so far, in what {@link #arms} shows next; below 0 for none. */
    public void draws(float draw) {
        draws = draw;
    }

    /** So far to the left, up and ahead of the eyes a point is that is given from them as the world has it: the other way round from {@link #at}. */
    private static float[] seen(float yaw, float pitch, float[] p) {
        float[] l = at(yaw, pitch, 1, 0, 0);
        float[] u = at(yaw, pitch, 0, 1, 0);
        float[] f = at(yaw, pitch, 0, 0, 1);
        return new float[]{p[0] * l[0] + p[1] * l[1] + p[2] * l[2], p[0] * u[0] + p[1] * u[1] + p[2] * u[2], p[0] * f[0] + p[1] * f[1] + p[2] * f[2]};
    }

    /** Their arms behind a bow. */
    private void archer(Stage stage, float yaw, float pitch, float side, float up, float shiver, float seconds, float open) {
        boolean rests = draws < 0; // it hangs from their left hand, with nothing on it
        float d = Math.max(0, draws);
        low += (((rests ? 1 : 0) - low)) * 0.16f;
        float sx = 0.004f * shiver * Stance.tremble(seconds, 5) - side;
        float sy = 0.005f * shiver * Stance.tremble(seconds, 6) + up - 0.2f * low;
        // Held out before them, lower than their eye and to the left of what they aim at, which they see past it.
        float bx = 0.15f + 0.1f * low + sx;
        float by = -0.17f + sy;
        float bz = 0.7f;
        float back = Wield.nock(d) * Look.UNIT;
        reach(TWO[0], yaw, pitch, 0.36f, -0.5f, 0.1f, bx, by, bz, 1);
        if (rests) {
            TWO[1].stand(0, -5, 0, 0, 0);
        } else {
            reach(TWO[1], yaw, pitch, -0.42f, -0.36f, -0.15f, bx - 0.03f, by - 0.02f, bz - back, -1);
        }
        stage.add(body.arms, body.arms.colours(), 0, TWO, open, 0, 0, 0, 1.2f);
        uppers(stage, yaw, pitch, true, !rests, open);
        FACING.stand(0, 0, 0, yaw, 1).pitch(-pitch);
        float[] p = at(yaw, pitch, bx, by, bz);
        Wield.aims(HELD, p[0], p[1], p[2], FACING, Look.UNIT, -0.06f - 0.5f * low);
        Wield.bow(stage, HELD, d, !rests || ties != null, 0, open, 0, 0, 0);
        if (ties != null) {
            Wield.tied(stage, HELD, d, ties, open, 0, 0, 0);
        }
    }

    /**
     * Shows their own arms and what they hold, as they see them.
     *
     * @param yaw   which way they look, radians; {@code pitch} up is positive
     * @param side  how far the view sways to the right, and {@code up} up, in blocks, with their walk
     * @param blow  how far through a blow, 0 to 1, or -1
     * @param chest how far something is held to the chest
     * @param close how far it is held up to look at, turned by {@code turned}
     * @param shiver how much what they hold trembles with cold, 0 to 1, and {@code seconds} the time
     */
    public void arms(Stage stage, Item hand, float yaw, float pitch, float side, float up, float blow, float chest, float close, float turned, float shiver, float seconds, float open) {
        if (body == null) {
            return;
        }
        TWO[0].stand(0, -5, 0, 0, 0);
        TWO[1].stand(0, -5, 0, 0, 0);
        boolean arms = hand != null && Things.of(hand).grip() == Things.Grip.ARMS;
        boolean swings = swing != null && swing.on() && !arms;
        if (hand != null && hand.kind() == Kind.BOW && (draws >= 0 || !swings && blow < 0 && chest <= 0 && close <= 0 && !leftHanded)) {
            archer(stage, yaw, pitch, side, up, shiver, seconds, open);
            return;
        }
        LEFT[3] = 0;
        boolean ropes = ropes(hand);
        if (grasps && !swings && close <= 0 && (hand == null || ropes || over)) {
            // Both are on what they climb.
            for (int k = 0; k < 2; k++) {
                float[] h = seen(yaw, pitch, GRASPS[k]);
                reach(TWO[k], yaw, pitch, k == 0 ? 0.36f : -0.36f, -0.6f, 0.1f, h[0], h[1], h[2], k == 0 ? 1 : -1);
            }
            stage.add(body.arms, body.arms.colours(), 0, TWO, open, 0, 0, 0, 1.2f);
            uppers(stage, yaw, pitch, true, !oneArmed, open);
            if (ropes && sling != null) {
                HELD.x = SLUNG[0];
                HELD.y = SLUNG[1];
                HELD.z = SLUNG[2];
                roped(HELD);
            }
            return;
        }
        if (ropes && !swings && blow < 0 && chest <= 0) {
            spooling(stage, yaw, pitch, side, up, seconds, open);
            return;
        }
        boolean hauling = hauls != null && !arms && !leftHanded;
        if (effort != null && !arms && !swings && !oneArmed && Math.max(effort.of(Effort.Does.HAULS), effort.of(Effort.Does.YANKED)) > 0.01f) {
            along(stage, hand, yaw, pitch, side, up, open);
            return;
        }
        boolean gives = effort != null && !arms && !swings && chest <= 0 && close <= 0 && gestures(yaw, pitch, side, up, seconds);
        if (gives && hand == null) {
            stage.add(body.arms, body.arms.colours(), 0, TWO, open, 0, 0, 0, 1.2f);
            uppers(stage, yaw, pitch, BOTH[0], BOTH[1], open);
            return;
        }
        if (hand == null && blow < 0 && chest <= 0 && !swings) {
            if (hauling) {
                hauled(yaw, pitch, side, up);
                stage.add(body.arms, body.arms.colours(), 0, TWO, open, 0, 0, 0, 1.2f);
                uppers(stage, yaw, pitch, true, false, open);
            }
            return;
        }
        // Where the right hand is: to the left, up and ahead of the eyes, in blocks.
        float px = -0.25f - side;
        float py = -0.27f + up;
        float pz = 0.5f;
        float ox = 0;
        float oy = 0;
        float oz = 0;
        if (hand != null && Things.of(hand).grip() == Things.Grip.HANG) {
            px += 0.02f;
            py += 0.22f;
            pz += 0.14f;
        }
        if (hand != null && hand.kind() == Kind.LAST_WORD && !swings) {
            float k = brace == null ? 0 : ease(brace.how);
            px -= 0.11f * (1 - 0.35f * k); // it is as big as their head: held so low that they see over it what they mean
            py -= 0.17f * (1 - 0.1f * k);
            if (k > 0) {
                // Out before them with both hands on it; back at them when it speaks, and up out of sight when it stops.
                float b = brace.struck();
                float j = 0.012f * brace.shakes();
                pz += (0.16f - 0.06f * brace.charge - 0.16f * b) * k;
                px += (0.02f * brace.charge) * k + j * Stance.tremble(seconds, 5);
                py += (0.05f * b + 0.42f * brace.flung() - 0.2f * brace.spent()) * k + j * Stance.tremble(seconds, 6);
            }
        }
        boolean raised = hand != null && !swings && raised(hand);
        if (raised) {
            boolean ring = hand.kind() == Kind.THICK_AIR;
            px += ring ? 0.06f : -0.14f;
            py += ring ? 0.12f : -0.08f;
            pz += ring ? 0.06f : 0.02f;
        }
        if (gives) {
            // Where that has the hand.
            px += (AT[0] - px) * AT[3];
            py += (AT[1] - py) * AT[3];
            pz += (AT[2] - pz) * AT[3];
        }
        if (effort != null && effort.shaking() > 0) {
            float j = 0.014f * effort.shaking();
            px += j * Stance.tremble(seconds, 5);
            py += j * Stance.tremble(seconds, 6);
        }
        if (hangs > 0 && !swings) {
            // They hang from it: it is up where the arm goes when it takes their weight.
            px += 0.03f * hangs;
            py += 0.36f * hangs;
            pz += 0.08f * hangs;
        }
        if (blow >= 0 && blow < 1) {
            float back = blow < 0.35f ? ease(blow / 0.35f) : 1 - ease((blow - 0.35f) / 0.18f);
            float on = blow < 0.35f ? 0 : blow < 0.53f ? ease((blow - 0.35f) / 0.18f) : 1 - ease((blow - 0.53f) / 0.47f);
            px += -0.1f * back + 0.2f * on;
            py += 0.24f * back - 0.02f * on;
            pz += -0.14f * back + 0.2f * on;
        }
        if (swings ? swing.leftly() : leftHanded && !arms) {
            px = -px; // it comes up on that side
        }
        if (swings) {
            // It goes through what they aimed at, though their look has gone on; but never out of sight.
            swing.pose(swingAlpha, BLADE);
            float k = BLADE[Swing.SHARE];
            float offYaw = Math.clamp((float) Math.IEEEremainder(aimYaw - yaw, 2 * Math.PI), -0.45f, 0.45f);
            float offPitch = Math.clamp(aimPitch - pitch, -0.35f, 0.35f);
            FACING.stand(0, 0, 0, yaw + offYaw, 1).pitch(-pitch - offPitch);
            float[] h = before(Swing.HAND, offYaw, offPitch);
            px += (h[0] - px) * k;
            py += (h[1] - py) * k;
            pz += (h[2] - pz) * k;
            if (swing.overhead()) {
                // In the air it is all over their head, out of their own sight; and where it lands they look over their hands at it.
                float f = swing.flight(swingAlpha);
                float low = f >= 3 ? 1 : ease(Math.clamp((f - 1.4f) / 0.6f, 0f, 1f));
                float over = ease(Math.clamp(f / 0.5f, 0f, 1f)) * (1 - low);
                py += (0.46f * over - 0.17f * low) * k;
                pz += (0.06f * over + 0.12f * low) * k;
            }
            if (swing.straight()) {
                // Wound up beside their head it is still seen, just.
                px = Math.clamp(px, -0.38f, 0.38f);
                py = Math.max(py, -0.27f);
                pz = Math.max(pz, 0.4f);
            }
            px += (swing.leftly() ? 0.2f : -0.2f) * whirls;
            py += 0.16f * whirls;
            pz += 0.1f * whirls;
            float[] o = before(Swing.OTHER, offYaw, offPitch);
            float s = swing.leftly() ? -1 : 1;
            ox = s * 0.34f + (o[0] - s * 0.34f) * k;
            oy = -0.6f + (o[1] + 0.6f) * k;
            oz = 0.3f + (o[2] - 0.3f) * k;
        }
        px += (0.02f - px) * chest;
        py += (-0.3f - py) * chest;
        pz += (0.4f - pz) * chest;
        boolean leftly = swings ? swing.leftly() : leftHanded && !arms;
        Affine right = TWO[leftly ? 0 : 1];
        Affine left = TWO[leftly ? 1 : 0];
        int s = leftly ? 1 : -1;
        float sx = 0.004f * shiver * Stance.tremble(seconds, 5);
        float sy = 0.005f * shiver * Stance.tremble(seconds, 6);
        px += sx;
        py += sy;
        reach(right, yaw, pitch, s * 0.36f, -0.6f, 0.1f, px, py, pz, s);
        boolean other = arms || chest > 0;
        if (swings && !oneArmed && (swing.with().grip.both() || hand == null && swing.with() == Weapon.FISTS || swing.shoves() || swing.pitches() || swing.straight())) {
            other = true;
            if (hand != null && swing.with().grip.both() && !swing.shoves() && !swing.pitches()) {
                // Where the haft is, that hand is.
                HELD.set(right).move(s * 0.8f, -10.2f, 1.6f);
                float[] p = null;
                for (float near = 1; near > 0.2f && (p == null || p[2] < 0.3f); near -= 0.2f) {
                    p = seen(yaw, pitch, Wield.other(HELD, BLADE, FACING, swing.with().grip.other() * near)); // never up against their own eyes
                }
                p[2] = Math.max(p[2], 0.3f);
                float k = BLADE[Swing.SHARE];
                ox = -s * 0.34f + (p[0] + s * 0.34f) * k;
                oy = -0.6f + (p[1] + 0.6f) * k;
                oz = 0.3f + (p[2] - 0.3f) * k;
            }
            reach(left, yaw, pitch, -s * 0.36f, -0.6f, 0.1f, ox, oy, oz, -s);
        } else if (arms || chest > 0 && !oneArmed) {
            reach(left, yaw, pitch, -s * 0.36f, -0.6f, 0.1f, arms ? 0.2f + sx : px - s * 0.1f, arms ? -0.36f - sy : py, pz, -s);
        } else if (hand != null && hand.kind() == Kind.LAST_WORD && !oneArmed && brace != null && brace.how > 0) {
            other = true;
            float k = ease(brace.how) * (1 - Math.min(1, 1.6f * brace.flung()));
            reach(left, yaw, pitch, -s * 0.36f, -0.6f, 0.1f, -s * 0.34f + (px - s * 0.17f + s * 0.34f) * k, -0.75f + (py + 0.02f + 0.75f) * k, 0.3f + (pz - 0.19f - 0.3f) * k, -s);
        } else if (gives && (leftly ? BOTH[1] : BOTH[0])) {
            other = true; // it is where that has it
            left.set(OTHER);
        } else {
            other = hauling;
            left.stand(0, -5, 0, 0, 0);
            if (hauling) {
                hauled(yaw, pitch, side, up);
            }
        }
        if (arms) {
            reach(right, yaw, pitch, -0.36f, -0.6f, 0.1f, -0.2f + sx, -0.36f + sy, pz, -1);
        }
        if (close < 0.5f) {
            stage.add(body.arms, body.arms.colours(), 0, TWO, open, 0, 0, 0, 1.2f);
            uppers(stage, yaw, pitch, leftly || other, !leftly || other, open);
        }
        if (hand == null || ropes) {
            return;
        }
        Things.Thing t = Things.of(hand);
        Affine a = ONE[0];
        if (close > 0) {
            float[] p = at(yaw, pitch, 0, -0.01f, 0.52f);
            // What lies flat is tipped up to be seen from above.
            double[] size = t.size();
            t.float_(a, p[0], p[1], p[2], yaw + (float) Math.PI + turned, size[1] < size[0] * 0.6 ? 0.9f : 0.25f, Math.min(1.2f, 0.17f / t.reach()));
        } else if (arms) {
            float[] p = at(yaw, pitch, 0, -0.42f, 0.72f);
            t.float_(a, p[0], p[1], p[2], yaw, 0, Math.min(1, 0.42f / t.reach()));
        } else {
            a.set(right).move(s * 0.8f, -10.2f, 1.6f);
            if (hand.kind() == Kind.TORCH && !swings) {
                // Upright and a little to the side, so that they see past the flame.
                a.stand(a.x, a.y, a.z, yaw, Look.UNIT).move(-1.5f, -5, 1).pitch(0.22f);
            } else if (t.grip() == Things.Grip.HAFT) {
                Wield.turn(a, t, hand.kind(), swings ? BLADE : null, FACING);
                if (swings && hand.kind() == Kind.FLAIL) {
                    HELD.set(a);
                    Wield.flail(stage, HELD, t, swing.trails(swingAlpha), BLADE[Swing.SHARE], 0, open, 0, 0, 0);
                    return;
                }
            } else {
                a.stand(a.x, a.y, a.z, yaw, Look.UNIT);
                if (effort != null && effort.since(Effort.Does.BLOWS) >= 0) {
                    a.pitch(1.2f * effort.of(Effort.Does.BLOWS));
                }
                if (t.grip() == Things.Grip.PALM) {
                    a.move(0, 1.4f, 1);
                }
                if (raised && hand.kind() == Kind.UMBRELLA) {
                    a.roll(leftly ? 0.1f : -0.1f).pitch(-0.03f); // its rim is seen at the top, and no more of it
                }
            }
        }
        stage.add(t.figure(), t.figure().colours(), 0, ONE, open, 0, 0, 0, 1.5f + t.reach());
        HELD.set(a);
        Flames.of(stage, hand.kind(), a, t, 11);
        RelicsHeld.show(stage, hand, HELD, t, open, 11);
        tip(hand.kind(), HELD, t);
        if (coils != null && hand.kind() == Kind.BACKBONE && coils.shows() && close <= 0) {
            FOREARM[Look.ELBOW_L] = TWO[0];
            FOREARM[Look.ELBOW_R] = TWO[1];
            coils.show(stage, body.figure, FOREARM, HELD, yaw, leftly, true, open);
        }
    }

    /** Where a hand is that does something of its own: to the left, up and ahead of the eyes, and how far it is there; which of their arms are seen for it, left and right. */
    private static final float[] AT = new float[4];
    private static final boolean[] BOTH = new boolean[2];
    private static final Affine OTHER = new Affine();

    /** What their hands do besides holding something: whether there is anything to see of it. */
    private boolean gestures(float yaw, float pitch, float side, float up, float seconds) {
        Effort e = effort;
        int s = leftHanded ? 1 : -1;
        AT[3] = 0;
        BOTH[0] = s > 0;
        BOTH[1] = s < 0;
        float x = s * 0.25f - side;
        float y = -0.6f + up;
        float z = 0.3f;
        float points = e.of(Effort.Does.POINTS);
        float flicks = e.since(Effort.Does.FLICKS) < 0 ? 0 : e.of(Effort.Does.FLICKS);
        float reaches = e.of(Effort.Does.REACHES);
        float caught = e.of(Effort.Does.CAUGHT);
        float blows = e.of(Effort.Does.BLOWS);
        float heaves = e.of(Effort.Does.HEAVES);
        float twirls = e.of(Effort.Does.TWIRLS);
        float lobs = e.of(Effort.Does.LOBS);
        float tears = e.of(Effort.Does.TEARS);
        if (tears > 0) {
            float q = e.loose();
            put(s * (0.14f + 0.16f * q), -0.44f + 0.2f * q, 0.72f - 0.26f * q, tears);
        } else if (lobs > 0) {
            float q = e.lobs();
            put(s * (0.32f - 0.16f * q), -0.42f + 0.44f * q, 0.42f + 0.24f * q, lobs);
        } else if (twirls > 0) {
            float[] a = e.leads();
            put(s * 0.3f, -0.2f + 0.05f * a[1], 0.58f + 0.06f * a[0], twirls);
        } else if (points > 0) {
            put(s * 0.13f, -0.17f, 0.86f, points);
        } else if (flicks > 0) {
            float q = e.flicks();
            float to = e.flicked();
            put(to * (-0.2f + 0.62f * q), -0.24f + 0.16f * q, 0.52f + 0.08f * q, flicks);
        } else if (caught > 0) {
            float q = ease(e.since(Effort.Does.CAUGHT) / 0.12f);
            put(s * (0.24f + 0.3f * q), -0.12f - 0.2f * q, 0.66f - 0.42f * q, caught);
        } else if (reaches > 0) {
            put(s * 0.24f, -0.1f, 0.7f, reaches);
        } else if (blows > 0) {
            float hard = e.gale();
            float j = 0.014f * hard;
            put(s * 0.09f + j * Stance.tremble(seconds, 5), -0.23f + 0.05f * hard + j * Stance.tremble(seconds, 6), 0.62f - 0.12f * hard, blows);
        } else if (heaves > 0) {
            float q = ease((e.since(Effort.Does.HEAVES) - 0.12f) / (Effort.GATHERS - 0.04f));
            put(s * (0.3f - 0.2f * q), -0.5f + 0.34f * q, 0.34f + 0.42f * q, heaves);
        } else {
            return false;
        }
        x += (AT[0] - side - x) * AT[3];
        y += (AT[1] + up - y) * AT[3];
        z += (AT[2] - z) * AT[3];
        TWO[0].stand(0, -5, 0, 0, 0);
        TWO[1].stand(0, -5, 0, 0, 0);
        reach(TWO[s > 0 ? 0 : 1], yaw, pitch, s * 0.36f, -0.6f, 0.1f, x, y, z, s);
        if ((lobs > 0 || twirls > 0) && !oneArmed) {
            // The other has the coil, low before them, and lets it run.
            float k = Math.max(lobs, twirls);
            float runs = lobs > 0 ? 0.012f * (float) Math.sin(seconds * 31) : 0;
            BOTH[0] = BOTH[1] = true;
            reach(OTHER, yaw, pitch, -s * 0.36f, -0.6f, 0.1f, -s * 0.2f, -0.6f + 0.28f * k + runs, 0.5f, -s);
            TWO[s > 0 ? 1 : 0].set(OTHER);
        } else if ((blows > 0 || heaves > 0 || tears > 0) && !oneArmed) {
            BOTH[0] = BOTH[1] = true;
            reach(OTHER, yaw, pitch, -s * 0.36f, -0.6f, 0.1f, x - s * 0.18f * AT[3] - s * 0.3f * (1 - AT[3]), y - 0.02f, z, -s);
            TWO[s > 0 ? 1 : 0].set(OTHER);
        }
        return true;
    }

    private static void put(float x, float y, float z, float k) {
        AT[0] = x;
        AT[1] = y;
        AT[2] = z;
        AT[3] = k;
    }

    /** The coil of a grapnel's rope in their one hand, low before them, and whatever the other is at: it swings the iron, throws it, or brings in rope. */
    private void spooling(Stage stage, float yaw, float pitch, float side, float up, float seconds, float open) {
        boolean gives = effort != null && gestures(yaw, pitch, side, up, seconds);
        if (!gives) {
            TWO[0].stand(0, -5, 0, 0, 0);
            TWO[1].stand(0, -5, 0, 0, 0);
        }
        int s = leftHanded ? 1 : -1;
        Affine throwsIt = TWO[s > 0 ? 0 : 1];
        Affine has = TWO[oneArmed == s > 0 ? 0 : 1];
        float k = effort == null || oneArmed ? 0 : effort.of(Effort.Does.SPOOLS);
        if (!oneArmed || !gives) {
            int o = oneArmed ? s : -s;
            float[] g = k > 0 ? effort.strokes() : null;
            float x = o * (0.27f - 0.07f * k) - side;
            float y = -0.31f + up + (g == null ? 0 : 0.035f * (1 - g[0]) * k);
            float z = 0.55f;
            reach(has, yaw, pitch, o * 0.36f, -0.6f, 0.1f, x, y, z, o);
            if (k > 0 && !gives) {
                float[] d = seen(yaw, pitch, effort.line());
                float far = 0.09f + 0.4f * g[0];
                reach(throwsIt, yaw, pitch, s * 0.36f, -0.6f, 0.1f, x + d[0] * far + s * (0.03f + 0.09f * g[1]), y + d[1] * far + 0.05f * g[1] - 0.4f * (1 - k), Math.max(0.3f, z - 0.06f + d[2] * far), s);
            }
        }
        boolean both = !oneArmed && (gives || k > 0);
        stage.add(body.arms, body.arms.colours(), 0, TWO, open, 0, 0, 0, 1.2f);
        uppers(stage, yaw, pitch, both || oneArmed == s > 0, both || oneArmed != s > 0, open);
        HELD.set(has).move((oneArmed ? s : -s) * 0.8f, -10.2f, 1.6f);
        roped(HELD);
        if (gives) {
            HELD.set(throwsIt).move(s * 0.8f, -10.2f, 1.6f);
        }
        TIP[0] = HELD.x;
        TIP[1] = HELD.y;
        TIP[2] = HELD.z;
    }

    /** Both arms along a line, hand over hand. */
    private void along(Stage stage, Item hand, float yaw, float pitch, float side, float up, float open) {
        float k = Math.max(effort.of(Effort.Does.HAULS), effort.of(Effort.Does.YANKED));
        boolean yanked = effort.of(Effort.Does.YANKED) > effort.of(Effort.Does.HAULS);
        float[] d = seen(yaw, pitch, effort.line());
        float bx = -0.03f - side;
        float by = -0.36f + up;
        float bz = 0.24f;
        for (int s = 1; s >= -1; s -= 2) {
            float[] g = yanked ? new float[]{s > 0 ? 1 : 0.7f, 0} : effort.grabs(s);
            float far = 0.12f + 0.4f * g[0];
            float x = bx + d[0] * far + s * (0.03f + 0.09f * g[1]);
            float y = by + d[1] * far + 0.06f * g[1] - 0.4f * (1 - k);
            float z = Math.max(0.3f, bz + d[2] * far);
            reach(TWO[s > 0 ? 0 : 1], yaw, pitch, s * 0.36f, -0.6f, 0.1f, x, y, z, s);
        }
        stage.add(body.arms, body.arms.colours(), 0, TWO, open, 0, 0, 0, 1.2f);
        uppers(stage, yaw, pitch, true, true, open);
        if (hand != null) {
            Things.Thing t = Things.of(hand);
            Affine a = ONE[0].set(TWO[1]).move(-0.8f, -10.2f, 1.6f);
            if (t.grip() == Things.Grip.HAFT) {
                Wield.turn(a, t, hand.kind(), null, FACING);
            } else {
                a.stand(a.x, a.y, a.z, yaw, Look.UNIT);
            }
            stage.add(t.figure(), t.figure().colours(), 0, ONE, open, 0, 0, 0, 1.5f + t.reach());
        }
        float[] p = at(yaw, pitch, bx, by, bz);
        System.arraycopy(p, 0, TIP, 0, 3);
    }

    /** How The Backbone they hold winds itself about, in what {@link #arms} shows; null for not at all. */
    public Coils coils;
    private static final Affine[] FOREARM = new Affine[Look.JOINTS];

    /** What has grown on them and moves by itself, as they see it: once their arms are shown, or aren't. */
    public void grown(Stage stage, float yaw, float pitch, Extras.Doing doing, float open) {
        if (body != null && body.look.outfit != null && !body.look.outfit.grown.isEmpty()) {
            Extras.eyes(stage, body.look.outfit, TWO, yaw, pitch, doing == null ? STILL : doing, open);
        }
    }

    /** Where the left hand was that somebody last hauled on a line with, from the camera; the last is 0 for no hand. */
    public static final float[] LEFT = new float[4];

    private float[] hauls;

    /** They have a line in their left hand that goes that way, in the world, in what {@link #arms} shows next; null for none. */
    public void hauls(float[] way) {
        hauls = way;
    }

    private final Pose climber = new Pose();
    private final float[][] GRASPS = new float[2][3];
    private boolean grasps;
    private boolean over;
    private float goes;

    /**
     * They climb, or get up over an edge, in what {@link #arms} shows next: both hands are where they are for whoever sees them do it.
     *
     * @param b    whose body it is, or null for no longer
     * @param feet how high their feet are, and {@code eyes} how far their eyes are over that
     * @param x    where their middle is, as it is shown, and {@code z}
     * @param held how far before them they have hold of a rope
     */
    public void climbs(com.example.abyss.entity.Player b, double x, double feet, double z, float eyes, float held, float yaw, float dt) {
        var way = b == null ? null : b.gifts.way;
        over = way == com.example.abyss.entity.Gifts.Way.OVER;
        grasps = over || way == com.example.abyss.entity.Gifts.Way.CLIMB && b.gifts.rope[4] == 0;
        if (!grasps) {
            goes = 0;
            return;
        }
        climber.straight();
        float dx = over ? b.gifts.wallX : (float) b.gifts.rope[5];
        float dz = over ? b.gifts.wallZ : (float) b.gifts.rope[6];
        if (dx == 0 && dz == 0) {
            dx = (float) Math.cos(yaw);
            dz = (float) Math.sin(yaw);
        }
        if (over) {
            Moves.over(climber, b.over(), b.edgeUp(feet) / Look.UNIT, b.edgeAhead(x, z) / Look.UNIT, held / Look.UNIT);
        } else {
            goes += (Pose.ramp(Math.abs(b.vy), 0.1f, 1.1f) - goes) * (1 - (float) Math.exp(-dt * 8));
            Moves.rope(climber, (float) (feet / Moves.ROPE % 1 * 2 * Math.PI), goes, Pose.ramp(-b.vy, 4, 6.5f), Moves.ROPE / Look.UNIT, 0);
            climber.ahead = held / Look.UNIT - 8;
        }
        for (int k = 0; k < 2; k++) {
            float[] h = k == 0 ? climber.left : climber.right;
            float on = (h[2] + climber.ahead) * Look.UNIT;
            GRASPS[k][0] = dx * on + dz * h[0] * Look.UNIT;
            GRASPS[k][1] = h[1] * Look.UNIT - eyes;
            GRASPS[k][2] = dz * on - dx * h[0] * Look.UNIT;
        }
    }

    /** The way up the rope they swing on, and where before their eyes that ends that is above their hands. */
    private float[] sling;
    private static final float[] SLUNG = new float[3];
    private float slungAt;

    /** They hang on a rope that goes up that way, in the world, one long, in what {@link #arms} shows next, after {@link #climbs}; null for none. How far up it they are, in blocks from anywhere. */
    public void slings(float[] way, float at, float yaw, float dt) {
        sling = way;
        if (way == null) {
            return;
        }
        float rate = dt > 0 ? (at - slungAt) / dt : 0;
        slungAt = at;
        rate = Math.abs(rate) > 12 ? 0 : rate;
        grasps = true;
        over = false;
        goes += (Pose.ramp(Math.abs(rate), 0.1f, 1.1f) - goes) * (1 - (float) Math.exp(-dt * 8));
        climber.straight();
        Moves.rope(climber, (float) ((at / Moves.ROPE % 1 + 1) % 1 * 2 * Math.PI), goes, Pose.ramp(-rate, 4, 6.5f), Moves.ROPE / Look.UNIT, 0);
        float dx = (float) Math.cos(yaw);
        float dz = (float) Math.sin(yaw);
        // It passes a little before their eyes, and beside their head when it goes back over it.
        float ahead = way[0] * dx + way[2] * dz;
        float past = Pose.ramp(-ahead, 0.1f, 0.55f);
        float px = dx * (0.36f + 0.08f * past) - dz * 0.3f * past;
        float pz = dz * (0.36f + 0.08f * past) + dx * 0.3f * past;
        for (int k = 0; k < 2; k++) {
            float[] h = k == 0 ? climber.left : climber.right;
            float up = (h[1] - 51) * Look.UNIT;
            GRASPS[k][0] = px + way[0] * up + dz * h[0] * Look.UNIT;
            GRASPS[k][1] = -0.08f + way[1] * up;
            GRASPS[k][2] = pz + way[2] * up - dx * h[0] * Look.UNIT;
        }
        SLUNG[0] = px - way[0] * 0.5f;
        SLUNG[1] = -0.08f - way[1] * 0.5f;
        SLUNG[2] = pz - way[2] * 0.5f;
    }

    /** Their left arm along the line. */
    private void hauled(float yaw, float pitch, float side, float up) {
        float[] d = seen(yaw, pitch, hauls);
        float x = 0.29f - side + 0.22f * d[0];
        float y = -0.24f + up + 0.32f * d[1];
        float z = 0.5f + 0.16f * d[2];
        reach(TWO[0], yaw, pitch, 0.36f, -0.6f, 0.1f, x, y, z, 1);
        float[] p = at(yaw, pitch, x, y, z);
        System.arraycopy(p, 0, LEFT, 0, 3);
        LEFT[3] = 1;
    }

    /** Where what whoever was put on the stage last holds ends, for what hangs from it or flies out of it: from the camera. */
    public static final float[] TIP = new float[3];

    private static void tip(Kind k, Affine a, Things.Thing t) {
        float[] at = RelicsHeld.tip(k);
        TIP[0] = a.x;
        TIP[1] = a.y;
        TIP[2] = a.z;
        if (at != null) {
            float[] p = t.figure().pivot(0);
            float x = at[0] - p[0];
            float y = at[1] - p[1];
            float z = at[2] - p[2];
            TIP[0] += a.ax * x + a.bx * y + a.cx * z;
            TIP[1] += a.ay * x + a.by * y + a.cy * z;
            TIP[2] += a.az * x + a.bz * y + a.cz * z;
        }
    }

    /**
     * Shows how they see to a part of themselves: a forearm laid across before them with the other hand on it, or a hand that reaches to where the
     * part is, out of their sight.
     *
     * @param up how far the hands are there, 0 to 1
     * @return from where to where thread goes, from the eyes: along the forearm, or from the hand towards the part; null if there is nothing to see
     */
    public float[] tends(Stage stage, Injuries.Part part, boolean byLeft, float yaw, float pitch, float up, float seconds, float open) {
        if (body == null) {
            return null;
        }
        float low = 0.34f * (1 - ease(up)) - (part.arm() ? 0.03f : 0);
        float rubs = (float) Math.sin(seconds * 1.6f);
        float[] a;
        float[] b;
        if (part.arm()) {
            int s = part == Injuries.Part.LEFT_ARM ? 1 : -1;
            reach(TWO[s > 0 ? 0 : 1], yaw, pitch, s * 0.3f, -0.29f - low, 0.46f, s * -0.08f, -0.19f - low, 0.52f, s);
            reach(TWO[s > 0 ? 1 : 0], yaw, pitch, s * -0.36f, -0.52f - low, 0.26f, s * (0.05f + 0.025f * rubs), -0.17f - low, 0.46f, -s);
            a = at(yaw, pitch, s * 0.25f, -0.275f - low, 0.47f);
            b = at(yaw, pitch, s * 0.0f, -0.21f - low, 0.51f);
        } else {
            int s = byLeft ? 1 : -1;
            boolean head = part == Injuries.Part.HEAD;
            float hx = s * (head ? 0.2f : 0.1f);
            float hy = (head ? -0.06f : -0.1f + 0.01f * rubs) - low;
            reach(TWO[s > 0 ? 0 : 1], yaw, pitch, s * 0.36f, head ? -0.5f : -0.32f - low, 0.2f, hx, hy, head ? 0.44f : 0.52f, s);
            TWO[s > 0 ? 1 : 0].stand(0, -5, 0, 0, 0);
            a = at(yaw, pitch, hx, hy + (head ? 0.05f : -0.03f), head ? 0.47f : 0.55f);
            b = at(yaw, pitch, s * (head ? 0.1f : -0.02f), head ? 0.5f : -0.6f, head ? 0.4f : 0.5f);
        }
        stage.add(body.arms, body.arms.colours(), 0, TWO, open, 0, 0, 0, 1.2f);
        uppers(stage, yaw, pitch, part.arm() || byLeft, part.arm() || !byLeft, open);
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2]};
    }

    /**
     * Shows both their arms, holding something before them.
     *
     * @param right where their right hand is, to the left, up and ahead of the eyes, in blocks; and their left one
     */
    public void hold(Stage stage, float yaw, float pitch, float[] right, float[] left, float open) {
        if (body == null) {
            return;
        }
        reach(TWO[1], yaw, pitch, -0.42f, -0.72f, 0.12f, right[0], right[1], right[2], -1);
        reach(TWO[0], yaw, pitch, 0.42f, -0.72f, 0.12f, left[0], left[1], left[2], 1);
        stage.add(body.arms, body.arms.colours(), 0, TWO, open, 0, 0, 0, 1.2f);
    }

    /** A point so far to the left, up and ahead of the eyes, from them. */
    private static float[] at(float yaw, float pitch, float left, float up, float ahead) {
        float cy = (float) Math.cos(yaw);
        float sy = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pitch);
        float sp = (float) Math.sin(pitch);
        return new float[]{cy * cp * ahead - cy * sp * up + sy * left, sp * ahead + cp * up, sy * cp * ahead - sy * sp * up - cy * left};
    }

    /** A forearm from an elbow to a hand, both given as {@link #at} takes them. */
    private static void reach(Affine a, float yaw, float pitch, float ex, float ey, float ez, float hx, float hy, float hz, int s) {
        float[] e = at(yaw, pitch, ex, ey, ez);
        a.stand(e[0], e[1], e[2], yaw, Look.UNIT).pitch(-pitch);
        float dx = hx - ex;
        float dy = hy - ey;
        float dz = hz - ez;
        float n = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float ux = s * 0.8f;
        float uy = -10.2f;
        float uz = 1.6f;
        float m = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        // The arm is as long as it is: the hand comes to its place, wherever that puts the elbow.
        float along = n - m * Look.UNIT;
        a.move(dx / n * along / Look.UNIT, dy / n * along / Look.UNIT, dz / n * along / Look.UNIT);
        a.swing(ux / m, uy / m, uz / m, dx / n, dy / n, dz / n);
    }

    /** The upper arms of those forearms that are to be seen. */
    private void uppers(Stage stage, float yaw, float pitch, boolean left, boolean right, float open) {
        for (int k = 0; k < 2; k++) {
            if (k == 0 ? left : right) {
                shoulder(UPPER[k], TWO[k], yaw, pitch, k == 0 ? 1 : -1);
            } else {
                UPPER[k].stand(0, -5, 0, 0, 0);
            }
        }
        stage.add(body.uppers, body.uppers.colours(), 0, UPPER, open, 0, 0, 0, 1.2f);
    }

    /** The upper arm, from the elbow of a forearm that is where it should be back to the shoulder: however far they reach, it is still their arm. */
    private static void shoulder(Affine a, Affine fore, float yaw, float pitch, int s) {
        float[] to = at(yaw, pitch, s * 0.25f, -0.36f, -0.16f);
        float dx = to[0] - fore.x;
        float dy = to[1] - fore.y;
        float dz = to[2] - fore.z;
        float n = Math.max(1e-3f, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
        // From the elbow to the shoulder as it was made.
        float ux = s * -1.8f;
        float uy = 9;
        float uz = -0.4f;
        float m = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        // The way it goes, as a body sees it that stands like that.
        float cy = (float) Math.cos(yaw);
        float sy = (float) Math.sin(yaw);
        a.stand(fore.x, fore.y, fore.z, yaw, Look.UNIT).swing(ux / m, uy / m, uz / m, (sy * dx - cy * dz) / n, dy / n, (cy * dx + sy * dz) / n);
    }

    private static float ease(float t) {
        t = Math.clamp(t, 0f, 1f);
        return t * t * (3 - 2 * t);
    }
}
