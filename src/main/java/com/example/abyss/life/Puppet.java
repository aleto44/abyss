package com.example.abyss.life;

import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.example.abyss.life.Look.HIPS;
import static com.example.abyss.life.Look.WAIST;

/**
 * Puts somebody who moves by themselves on the stage, with what they hold and what hangs on their hooks: the player seen from
 * outside or down their own arms, and townspeople off their timetable. The player's body is made again, on a thread of its
 * own, whenever they look different.
 */
public final class Puppet {

    /** Blocks a unit of a figure. */
    public static final float UNIT = Look.UNIT;

    /** Where what hangs outside goes, in units: at the right hip, at the left; and what is long, across the back. */
    private static final float[][] HOOKS = {{-7.6f, 29.5f, -0.5f}, {7.6f, 29.5f, -0.5f}, {5, 40, -10.5f}, {-5, 40, -10.5f}};

    private static final Actor ACTOR = new Actor();
    private static final Affine[] ONE = {new Affine()};
    private static final Affine[] TWO = {new Affine(), new Affine()};
    private static final Affine HELD = new Affine();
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
        s.hand = hand == null || hand == Things.PEBBLE ? null : hand.kind();
        ACTOR.free(look, x, y, z, s);
        Things.Thing t = hand == null ? null : Things.of(hand);
        boolean swings = s.swing != null && s.swing.on();
        boolean bow = s.draws >= 0 && hand != null && hand.kind() == Kind.BOW;
        Affine a = ONE[0];
        if (swings || bow) {
            FACING.stand(0, 0, 0, s.yaw, 1).pitch(-s.aims);
        }
        if (swings) {
            s.swing.pose(s.alpha, BLADE);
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
                    Wield.turn(a, t, hand.kind(), swings ? BLADE : null, FACING);
                }
                default -> {
                    ACTOR.hand(look, a, left);
                    a.stand(a.x, a.y, a.z, s.yaw, Look.UNIT * look.tall);
                    if (t.grip() == Things.Grip.PALM) {
                        a.move(0, 1.4f, 1);
                    }
                }
            }
        }
        Folk.harmed(s.flesh, ACTOR.at);
        stage.add(figure, colours, lod, ACTOR.at, open, x, y + 0.9f, z, 1.8f);
        if (hand != null) {
            HELD.set(a);
            if (bow) {
                Wield.bow(stage, HELD, s.draws, true, lod, open, x, y + 1, z);
            } else if (hand.kind() == Kind.FLAIL && swings) {
                Wield.flail(stage, HELD, t, s.swing.trails(s.alpha), BLADE[Swing.SHARE], lod, open, x, y + 1, z);
            } else {
                stage.add(t.figure(), t.figure().colours(), lod, ONE, open, x, y + 1, z, 1.5f + t.reach());
            }
            if (lod == 0) {
                Flames.of(stage, hand.kind(), HELD, t, 11);
            }
        }
        if (s.flesh != null) {
            s.flesh.show(stage, figure, ACTOR.at, lod, open, x, y + 0.9f, z); // it uses ONE of its own
        }
        hang(stage, ACTOR, look, hooks, s.step, s.pace, lod, x, y, z, open);
    }

    /** The other hand takes hold of what is swung: where it belongs, or nearer to the first one if their arm is too short for that. */
    private static void both(Look look, Affine fist, float other, boolean left) {
        for (float k = 1; k > 0.3f; k -= 0.15f) {
            float[] p = Wield.other(fist, BLADE, FACING, other * k);
            if (ACTOR.grips(look, !left, p[0], p[1], p[2], BLADE[Swing.SHARE]) < 0.6f) {
                return;
            }
        }
    }

    /** What hangs on somebody: at their hips, and what is long across their back; outside whatever they wear. */
    static void hang(Stage stage, Actor actor, Look look, List<Item> hooks, float step, float pace, int lod, float x, float y, float z, float open) {
        Kind over = look.outfit == null ? null : look.outfit.body;
        int hip = 0;
        int back = 2;
        for (Item i : hooks) {
            Things.Thing t = Things.of(i.kind());
            boolean longer = t.reach() > 0.4f;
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
        Wield.bow(stage, HELD, d, !rests, 0, open, 0, 0, 0);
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
        boolean arms = hand != null && Things.of(hand).grip() == Things.Grip.ARMS;
        boolean swings = swing != null && swing.on() && !arms;
        if (hand != null && hand.kind() == Kind.BOW && (draws >= 0 || !swings && blow < 0 && chest <= 0 && close <= 0 && !leftHanded)) {
            archer(stage, yaw, pitch, side, up, shiver, seconds, open);
            return;
        }
        if (hand == null && blow < 0 && chest <= 0 && !swings) {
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
        if (swings && !oneArmed && (swing.with().grip.both() || hand == null && swing.with() == Weapon.FISTS || swing.shoves() || swing.pitches())) {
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
        } else {
            other = false;
            left.stand(0, -5, 0, 0, 0);
        }
        if (arms) {
            reach(right, yaw, pitch, -0.36f, -0.6f, 0.1f, -0.2f + sx, -0.36f + sy, pz, -1);
        }
        if (close < 0.5f) {
            stage.add(body.arms, body.arms.colours(), 0, TWO, open, 0, 0, 0, 1.2f);
            uppers(stage, yaw, pitch, leftly || other, !leftly || other, open);
        }
        if (hand == null) {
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
                if (t.grip() == Things.Grip.PALM) {
                    a.move(0, 1.4f, 1);
                }
            }
        }
        stage.add(t.figure(), t.figure().colours(), 0, ONE, open, 0, 0, 0, 1.5f + t.reach());
        Flames.of(stage, hand.kind(), a, t, 11);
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
