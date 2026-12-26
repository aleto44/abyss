package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Sculpt.Form;
import com.example.abyss.life.Sculpt.Paint;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * The leader of the town ({@code docs/game/lore.md}), as the design workshop drew him, or as much of him as he lets anybody see: the part on the
 * throne. The face is still a man's; one hand is his own, the other is shell to the elbow; something he swallowed burns in his belly. He
 * breathes, follows whoever is before him with his eyes, all of them, and eats what he is sold. The rest of him, behind the curtain, is part of
 * the hall ({@code world.gen.island.Buildings}); only the eyes in it are here.
 */
final class Leader {

    /** Blocks a unit: he is bigger than the people he was drawn beside. */
    private static final float UNIT = Look.UNIT * 1.25f;
    /** What is lowest of him: that is on the seat. */
    private static final float SITS = 9;

    private static final int BODY = 0, PAUNCH = 1, HEAD = 2, JAW = 3, ARM = 4, HAND = 5, CLAW_ARM = 6, CLAW = 7, EYE_UP = 8, EYE_LOW = 9, EMBER = 10, LIDS = 11, PUPILS = 12, GULP = 13, JOINTS = 14;
    /** Seconds he takes over a meal. */
    private static final float MEAL = 9;

    private static final int FLESH = 0xd6b8a0, FLESH2 = 0xc19c86, FLESH3 = 0xa97f70, RED = 0xa5323b, RED2 = 0x7e2430, WHITE = 0xe8e4da, SHELL = 0xb8ab90, SHELL2 = 0x8f8470, SHELL3 = 0x8d9088,
            VEIN = glow(0xff7a22, 0.75f), CORE = glow(0xfff0b8, 1), GILL = glow(0x46e6cf, 0.5f), SAC = 0xdccaf2, BARK = 0x6a4a2f, LEAF = 0x8fb24a, TEAL = 0x5ff0dc, MAW = 0x3a1014;

    private static Figure figure;
    private static final Figure[] EYES = new Figure[3];

    private Leader() {
    }

    private static final Paint SKIN = (x, y, z) -> {
        float n = noise(x * 0.12f + 3, y * 0.12f, z * 0.12f);
        return n > 0.64f ? FLESH2 : n < 0.3f ? FLESH3 : FLESH;
    };
    private static final Paint CLOTH = (x, y, z) -> Math.sin(x * 0.55 + Math.sin(y * 0.12) * 2 + z * 0.2) > 0.55 ? RED2 : RED;

    private static final float[] SHOULDER_AT = {27, 50, 4}, ELBOW_AT = {37, 36, 14}, HAND_AT = {22, 25, 33};
    /** How far his fingers go beyond that, and where their tips lie. */
    private static final float FINGERS = 5;
    private static final float[] TIPS_AT = {19.2f, 22.9f, 36.6f};
    private static final float[] CLAW_SHOULDER = {-27, 50, 3}, CLAW_ELBOW = {-39, 38, 14};

    static synchronized Figure figure() {
        if (figure != null) {
            return figure;
        }
        Sculpt q = new Sculpt();
        q.joint(0, SITS, 0);
        q.joint(0, 30, 8);
        q.joint(0, 66, 4);
        q.joint(0, 72, 4);
        q.joint(SHOULDER_AT[0], SHOULDER_AT[1], SHOULDER_AT[2]);
        q.joint(ELBOW_AT[0], ELBOW_AT[1], ELBOW_AT[2]);
        q.joint(CLAW_SHOULDER[0], CLAW_SHOULDER[1], CLAW_SHOULDER[2]);
        q.joint(CLAW_ELBOW[0], CLAW_ELBOW[1], CLAW_ELBOW[2]);
        q.joint(6.4f, 82.4f, 9.4f);
        q.joint(-8.4f, 67.4f, 14.2f);
        q.joint(4, 33, 25);
        q.joint(0, 78, 12);
        q.joint(0, 78, 12);
        q.joint(0, 0, 0);

        q.on(BODY);
        q.put(egg(0, 22, 2, 36, 22, 24).where((x, y, z) -> y > SITS), SKIN);
        q.put(egg(0, 44, -1, 27, 20, 18), SKIN);
        q.put(egg(-15, 51, 7, 10, 8, 9), SKIN);
        q.put(egg(15, 51, 7, 10, 8, 9), SKIN);
        // The cloth round him, open before him, and back through the wall.
        Form round = egg(0, 30, -4, 41, 34, 27).shell(1.3f);
        q.put(round.where((x, y, z) -> y > SITS && (z < 4 - Math.abs(x) * 0.05f || y < 17 + (float) Math.sin(x * 0.35f) * 2.5f)), CLOTH);
        q.fill(rod(0, 42, -10, 0, 44, -33, 30, 47).where((x, y, z) -> z < -8 && z > -36 && y > SITS), RED2);
        q.paint(rod(0, 42, -10, 0, 44, -33, 30, 47).where((x, y, z) -> z < -8 && z > -36 && y > SITS && Math.sin(Math.atan2(y - 42, x) * 21) > 0.1), RED);
        q.put(egg(0, 31, -4, 41.6f, 34.6f, 27.6f).shell(1.1f).where((x, y, z) -> y > SITS && Math.abs(y - (17.5f + (float) Math.sin(x * 0.35f) * 2.5f)) < 1.6f && z > -4), Look.GOLD);
        q.paint(egg(15, 51, 7, 10.4f, 8.4f, 9.4f).where((x, y, z) -> z > 9 && Math.floorMod((int) Math.floor(y * 0.9f), 3) == 0), GILL);
        q.put(ball(-22, 62, -4, 6), SAC);
        q.put(ball(-15, 67, -7, 5), SAC);
        q.put(ball(-27, 57, -8, 4.6f), 0xc8b2e2);
        q.put(rod(22, 60, -4, 31, 76, -8, 2.4f, 1), BARK);
        q.put(rod(27, 68, -6, 37, 72, -6, 1.4f, 0.6f), BARK);
        q.put(ball(31.4f, 77, -8, 3), LEAF);
        q.put(ball(37.6f, 72.6f, -6, 2.4f), LEAF);
        // Roots from under him, over the seat's edge.
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 4; i++) {
                float[] p = {s * (12 + i * 6), 13, 20 + i};
                for (int k = 1; k < 4; k++) {
                    float[] n = {s * (12 + i * 6 + k * 2.4f), Math.max(SITS + 0.6f, 13 - k * 2.2f), 20 + i + k * 3 + (float) Math.sin(k + i) * 2};
                    q.put(rod(p[0], p[1], p[2], n[0], n[1], n[2], 1.9f - k * 0.3f), k % 2 == 1 ? 0xeadfce : 0xcfc0a9);
                    p = n;
                }
            }
        }

        q.on(PAUNCH);
        q.put(egg(0, 30, 15, 24, 14, 12), SKIN);
        q.paint(egg(0, 30, 15, 24.3f, 14.3f, 12.3f).where((x, y, z) -> Math.abs(noise(x * 0.14f, y * 0.14f, z * 0.14f) - 0.55f) < 0.028f && Math.hypot(x - 4, y - 33) < 19), VEIN);
        q.on(EMBER).put(egg(4, 33, 25.4f, 3.4f, 3.4f, 2.2f), CORE);
        q.on(GULP).put(egg(0, 0, 0, 2.4f, 2, 1.6f), glow(0xffd890, 0.9f));

        // The head: small, and once an ordinary man's.
        q.on(HEAD);
        q.put(egg(0, 64, 6, 13, 8, 11), SKIN);
        q.put(egg(0, 76, 6, 8, 9, 8), SKIN);
        q.put(egg(-6, 73.4f, 10, 4.4f, 4, 4), SKIN);
        q.put(egg(6, 73.4f, 10, 4.4f, 4, 4), SKIN);
        q.put(egg(0, 70.4f, 9, 5.4f, 2.4f, 5), MAW);
        q.put(box(-3.4f, 71.4f, 12.4f, 3.4f, 72.6f, 13.6f), (x, y, z) -> Math.floorMod((int) Math.floor(x * 0.9f), 2) == 0 ? WHITE : 0xd8cfae);
        for (int s = -1; s <= 1; s += 2) {
            q.put(egg(s * 3.2f, 78, 12.6f, 1.9f, 1.2f, 1.4f), WHITE);
            q.put(rod(s * 1.4f, 80.6f, 13, s * 5, 80.2f, 12.4f, 0.8f), FLESH3);
            q.put(egg(s * 8, 76, 5, 1.2f, 2.4f, 1.8f), SKIN);
        }
        q.put(rod(0, 77.6f, 13.4f, 0, 74.9f, 15, 1.2f, 1.5f), FLESH2);
        // The crown, which was made for him when it still fitted.
        q.put(new Form((x, y, z) -> Math.abs((float) Math.hypot(x / 8.2f, (z - 5.4f) / 8.2f) - 1) * 8 - 1.1f, -10, 80, -4, 10, 85.6f, 16), (x, y, z) -> y > 84 || y < 81.2f ? 0xf0cb5e : Look.GOLD);
        for (int i = 0; i < 9; i++) {
            float a = i * 0.698f;
            float c = (float) Math.cos(a);
            float n = (float) Math.sin(a);
            float up = 91 - i % 2 * 2;
            q.put(rod(c * 8.2f, 84, 5.4f + n * 8.2f, c * 9.6f, up, 5.4f + n * 9.6f, 1.3f, 0.5f), Look.GOLD);
            q.put(ball(c * 9.6f, up + 0.6f, 5.4f + n * 9.6f, 1), i % 3 == 0 ? TEAL : i % 3 == 1 ? RED : Look.PURPLE);
        }
        q.on(JAW);
        q.put(egg(0, 68.4f, 6.6f, 11, 5.4f, 9.4f).where((x, y, z) -> y < 71.2f), SKIN);
        q.put(rod(-3.6f, 70.8f, 14, 3.6f, 70.8f, 14, 0.9f), Look.MAROON);
        q.put(egg(0, 63, 11, 8, 4, 6), SKIN);

        q.on(EYE_UP).put(ball(6.4f, 82.4f, 9.4f, 1.9f), WHITE).put(ball(6.4f, 82.4f, 10.9f, 1), 0xff7a5a);
        q.on(EYE_LOW).put(ball(-8.4f, 67.4f, 14.2f, 1.7f), WHITE).put(ball(-8.4f, 67.4f, 15.6f, 0.9f), 0x2f9f8c);
        q.on(LIDS);
        q.on(PUPILS);
        for (int s = -1; s <= 1; s += 2) {
            q.on(LIDS).put(egg(s * 3.2f, 78, 12.7f, 2.2f, 1.6f, 1.8f), FLESH2);
            q.on(PUPILS).put(ball(s * 3.2f, 78, 13.7f, 0.8f), Look.EYE);
        }

        // His own arm, with rings; and the one that isn't.
        q.on(ARM).put(rod(27, 50, 4, 37, 36, 14, 8, 6.6f), SKIN);
        q.on(HAND).put(rod(37, 36, 14, 25, 27, 28, 6.6f, 4.8f), SKIN);
        q.put(egg(23, 26, 30, 4.4f, 3.4f, 4.4f), SKIN);
        for (int i = 0; i < 4; i++) {
            q.put(rod(20.4f + i * 1.9f, 25.4f, 32.6f, 19 + i * 2.1f, 23.6f, 37.4f, 1.35f, 1.05f), SKIN);
            q.put(rod(19.9f + i * 1.95f, 24.9f, 34.2f, 19.6f + i * 1.97f, 24.6f, 35.2f, 1.7f), i == 2 ? 0xf0cb5e : Look.GOLD);
        }
        Paint shell = (x, y, z) -> Math.floorMod((int) Math.floor(Math.sqrt((x + 30) * (x + 30) + (y - 46) * (y - 46) + (z - 6) * (z - 6)) / 3.2), 2) == 1 ? SHELL : SHELL2;
        q.on(CLAW_ARM).put(rod(-27, 50, 3, -39, 38, 14, 10, 8), shell);
        q.on(CLAW).put(rod(-39, 38, 14, -31, 24, 27, 8, 6), shell);
        q.put(rod(-31, 24, 27, -22, 25, 40, 5, 2.2f), SHELL3);
        q.put(rod(-31, 21, 27, -24, 17, 38, 4, 1.6f), 0xc9c3b1);
        return figure = q.finish(1 / 48f / UNIT);
    }

    // ------------------------------------------------------------------ him, at a moment

    private static final Affine[] AT = new Affine[JOINTS];
    private static final Affine BASE = new Affine();
    private static final Affine[] ONE = {new Affine()};

    static {
        for (int i = 0; i < JOINTS; i++) {
            AT[i] = new Affine();
        }
    }

    private static float ease(float t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** From 0 up to 1 and back down again: begins, is there, begins to go, is gone. */
    private static float during(float t, float a, float b, float c, float d) {
        return ease((t - a) / (b - a)) * (1 - ease((t - c) / (d - c)));
    }

    private static Affine at(int joint) {
        float[] p = figure.pivot(joint);
        return AT[joint].set(BASE).move(p[0], p[1], p[2]);
    }

    /**
     * Puts him on his seat.
     *
     * @param x     the seat, from the camera
     * @param t     seconds, for his breath
     * @param head  how far he turns his head to the left, in radians
     * @param up    how far whoever is before him is over his eyes, as a slope
     * @param speaks whether he is saying something
     * @param fed   what he was given last, and {@code since} how many seconds ago
     */
    static void put(Stage stage, int lod, float x, float y, float z, float yaw, double t, float head, float up, boolean speaks, Kind fed, float since, float open) {
        Figure f = figure();
        float meal = fed == null || since < 0 || since > MEAL ? MEAL : since;
        float breath = (float) Math.sin(t * 1.05);
        BASE.stand(x, y - SITS * UNIT, z, yaw, UNIT);
        AT[BODY].set(BASE).move(0, SITS, 0).scale(1 + 0.008f * breath);
        at(PAUNCH).scale(1 + 0.022f * breath + 0.03f * during(meal, 5.4f, 6.2f, 7, 9));
        // Something burning: never quite even, and higher once it has been fed.
        float burns = 1 + 0.12f * (float) Math.sin(t * 2.3) + 0.07f * (float) Math.sin(t * 7.1) + 0.8f * during(meal, 5.6f, 6.2f, 6.8f, 9);
        at(EMBER).move(0, 0, 0.4f * breath).scale(burns);

        float lean = during(meal, 0, 0.9f, 1.4f, 2.4f);
        float open_ = Math.max(during(meal, 1.7f, 2.2f, 2.5f, 2.8f), meal > 2.8f && meal < 4.6f ? 0.32f * Math.abs((float) Math.sin(meal * 6.5)) * (1 - ease((meal - 4) / 0.6f)) : 0);
        if (speaks) {
            open_ = Math.max(open_, 0.1f + 0.2f * Math.abs((float) (Math.sin(t * 7.3) * Math.sin(t * 3.1 + 1))));
        }
        Affine h = at(HEAD).move(0, 0.25f * breath, 0).turn(head * 0.75f + 0.05f * (float) Math.sin(t * 0.37)).roll(0.05f * (float) Math.sin(t * 0.23 + 1)).pitch(0.05f + 0.16f * lean - Math.clamp(up, -0.6f, 0.6f) * 0.3f
                - 0.14f * during(meal, 4.4f, 5, 5.2f, 5.8f));
        onHead(JAW).pitch(0.62f * open_);
        // Every eye goes where it likes until there is somebody to look at.
        float idle = Math.abs(head) < 0.02f ? 1 : 0.25f;
        onHead(EYE_UP).turn(head * 0.5f + idle * 0.7f * (float) Math.sin(Math.floor(t * 0.7) * 2.7)).pitch(idle * 0.4f * (float) Math.sin(Math.floor(t * 0.7 + 0.4) * 4.1));
        onHead(EYE_LOW).turn(head * 0.5f + idle * 0.6f * (float) Math.sin(Math.floor(t * 0.53 + 0.7) * 3.9)).pitch(-0.25f);
        onHead(PUPILS).move(0.7f * Math.clamp(head * 1.4f, -1, 1), 0.35f * Math.clamp(up * 2, -1, 1), 0);
        Affine lids = onHead(LIDS);
        if (t % 5.3 > 0.16) {
            lids.hide();
        }

        // His own hand lies on his belly, goes out for what he is given, and up to his mouth with it.
        float out = during(meal, 0, 0.9f, 1.1f, 1.9f);
        float to = during(meal, 1.1f, 1.9f, 2.5f, 3.4f);
        float drum = 0.5f * (float) Math.sin(t * 0.8);
        float[] tips = {TIPS_AT[0] + (10 - TIPS_AT[0]) * out + (1 - TIPS_AT[0]) * to, TIPS_AT[1] + drum + (34 - TIPS_AT[1]) * out + (65.5f - TIPS_AT[1]) * to,
                TIPS_AT[2] + (46 - TIPS_AT[2]) * out + (18.5f - TIPS_AT[2]) * to};
        reach(tips);
        at(CLAW_ARM).pitch(0.02f * breath);
        AT[CLAW].set(AT[CLAW_ARM]).move(CLAW_ELBOW[0] - CLAW_SHOULDER[0], CLAW_ELBOW[1] - CLAW_SHOULDER[1], CLAW_ELBOW[2] - CLAW_SHOULDER[2]).turn(0.1f * (float) Math.sin(t * 0.31)).pitch(0.05f * (float) Math.max(0, Math.sin(t * 5) * Math.sin(t * 0.4)));

        // What goes down shows through him on its way.
        float gulp = (meal - 4.6f) / 1.1f;
        if (gulp > 0 && gulp < 1) {
            float g = ease(gulp);
            AT[GULP].set(BASE).move(3 * g, 62 - 27 * g, 17.6f + 9 * g + 5 * (float) Math.sin(g * Math.PI)).scale(1 + 0.5f * (float) Math.sin(g * Math.PI));
        } else {
            AT[GULP].set(BASE).move(0, 40, 0).hide();
        }
        stage.add(f, f.colours(), lod, AT, open, x, y + 1.4f, z, 3.4f);
        if (fed != null && meal > 0.2f && meal < 2.45f) {
            Things.Thing thing = Things.of(fed);
            float hold = meal < 0.9f ? ease((meal - 0.2f) / 0.5f) : 1;
            // Between his fingers.
            ONE[0].set(BASE).move(tips[0], tips[1] - 2, tips[2]).scale(hold / 1.25f);
            stage.add(thing.figure(), thing.figure().colours(), lod, ONE, open, x, y + 1.4f, z, 3.4f);
        }
    }

    private static Affine onHead(int joint) {
        float[] p = figure.pivot(joint);
        float[] h = figure.pivot(HEAD);
        return AT[joint].set(AT[HEAD]).move(p[0] - h[0], p[1] - h[1], p[2] - h[2]);
    }

    /** Turns his own arm so that its fingertips are at a place, the elbow out to the side and down. */
    private static void reach(float[] tips) {
        // Which way the hand points depends on where it is, and the other way round: a few rounds settle it.
        float[] hand = tips.clone();
        float[] elbow = null;
        for (int round = 0; round < 5; round++) {
            elbow = elbow(hand);
            float d = dist(elbow, tips);
            for (int i = 0; i < 3; i++) {
                hand[i] = tips[i] - (tips[i] - elbow[i]) / d * FINGERS;
            }
        }
        elbow = elbow(hand);
        swing(at(ARM), SHOULDER_AT, ELBOW_AT, SHOULDER_AT, elbow);
        swing(AT[HAND].set(BASE).move(elbow[0], elbow[1], elbow[2]), ELBOW_AT, HAND_AT, elbow, hand);
    }

    private static float[] elbow(float[] hand) {
        float a = dist(SHOULDER_AT, ELBOW_AT);
        float b = dist(ELBOW_AT, HAND_AT);
        float[] d = {hand[0] - SHOULDER_AT[0], hand[1] - SHOULDER_AT[1], hand[2] - SHOULDER_AT[2]};
        float far = (float) Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
        float n = Math.min(far, (a + b) * 0.995f);
        for (int i = 0; i < 3; i++) {
            d[i] /= far;
        }
        float along = (a * a - b * b + n * n) / (2 * n);
        float side = (float) Math.sqrt(Math.max(0, a * a - along * along));
        // Out and down, as far as that is across the way to the hand.
        float[] p = {0.8f, -0.55f, 0.1f};
        float dot = p[0] * d[0] + p[1] * d[1] + p[2] * d[2];
        float len = 0;
        for (int i = 0; i < 3; i++) {
            p[i] -= dot * d[i];
            len += p[i] * p[i];
        }
        len = (float) Math.sqrt(len);
        float[] elbow = new float[3];
        for (int i = 0; i < 3; i++) {
            elbow[i] = SHOULDER_AT[i] + d[i] * along + p[i] / len * side;
        }
        return elbow;
    }

    private static float dist(float[] a, float[] b) {
        return (float) Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    private static void swing(Affine m, float[] a, float[] b, float[] c, float[] d) {
        float u = dist(a, b);
        float v = dist(c, d);
        m.swing((b[0] - a[0]) / u, (b[1] - a[1]) / u, (b[2] - a[2]) / u, (d[0] - c[0]) / v, (d[1] - c[1]) / v, (d[2] - c[2]) / v);
    }

    // ------------------------------------------------------------------ the eyes in the rest of him

    private static final int[] IRIS = {0xff7a5a, 0x2f9f8c, 0xd8b23a};
    private static final Affine[] LID = {new Affine(), new Affine(), new Affine()};

    private static Figure eyeOf(int nr) {
        if (EYES[nr] == null) {
            Sculpt q = new Sculpt();
            q.joint(0, 0, 0);
            q.put(ball(0, 0, 0, 9), (x, y, z) -> noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.7f && z < 5 ? 0xd9a79a : WHITE);
            q.paint(ball(0, 0, 9, 4.6f), (x, y, z) -> Math.hypot(x / (nr == 2 ? 0.45 : 1), y) < 2.1 ? Look.EYE : hash(Math.round((float) Math.atan2(y, x) * 5), 1, nr) > 0.5f ? IRIS[nr] : shade(IRIS[nr]));
            for (int s = 1; s >= -1; s -= 2) {
                int up = s;
                q.joint(0, 0, 0);
                q.put(ball(0, 0, 0, 10.4f).shell(0.9f).where((x, y, z) -> y * up > 0), (x, y, z) -> Math.abs(y) < 1.4f ? FLESH3 : noise(x * 0.2f, y * 0.2f, z * 0.2f) > 0.6f ? FLESH2 : FLESH);
            }
            EYES[nr] = q.finish(Look.CUBE * 1.6f);
        }
        return EYES[nr];
    }

    private static int shade(int c) {
        return (c >> 1) & 0x7f7f7f;
    }

    /** All that is made once is made now, not in the frame that first shows it. */
    static void all() {
        figure();
        for (int i = 0; i < EYES.length; i++) {
            eyeOf(i);
        }
    }

    /**
     * One of the eyes that have opened in him.
     *
     * @param x    its middle, from the camera
     * @param toX  which way to look: to somebody's face, from it
     * @param wide how far it is open, 0 to 1
     */
    static void eye(Stage stage, int nr, float x, float y, float z, float toX, float toY, float toZ, float wide, float open) {
        Figure f = eyeOf(Math.floorMod(nr, EYES.length));
        float size = Look.UNIT * (1.15f - 0.12f * (nr % 3));
        float yaw = (float) Math.atan2(toZ, toX);
        float tilt = (float) Math.atan2(toY, Math.hypot(toX, toZ));
        LID[0].stand(x, y, z, yaw, size).pitch(-tilt);
        LID[1].stand(x, y, z, yaw, size).pitch(0.12f - 1.05f * wide);
        LID[2].stand(x, y, z, yaw, size).pitch(-0.12f + 0.8f * wide);
        float d = (float) Math.sqrt(x * x + y * y + z * z);
        stage.add(f, f.colours(), Stage.lod(d), LID, open, x, y, z, size * 12);
    }
}
