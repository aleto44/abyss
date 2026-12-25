package com.example.abyss.life;

import com.example.abyss.item.Kind;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.example.abyss.life.ExtrasRig.minus;
import static com.example.abyss.life.ExtrasRig.mix;
import static com.example.abyss.life.ExtrasRig.plus;
import static com.example.abyss.life.ExtrasRig.unit;
import static com.example.abyss.life.ExtrasRig.way;
import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.rod;

/** A moth's two antennae on top of the helmet. They arch forward, and bend towards whatever lives nearest, trembling the more the nearer it is. */
final class ExtrasFeelers {

    private static final int STEM = 0x8a6d4c, BARB = 0xefe3c4, BARBDARK = 0xd3b48a, TIP = glow(0xff9e4a, 0.8f);
    private static final int SEGMENTS = 5;
    /** The workshop's left one, as the head has it. */
    private static final float[][] ARCH = {{2, 57, 1}, {4.6f, 62, 3}, {8.4f, 66, 7}, {12.6f, 67.4f, 12}, {15.6f, 65.4f, 17}, {16.4f, 61.6f, 20.6f}};

    private static final Map<Integer, Figure> MADE = new ConcurrentHashMap<>();
    private static final Affine[] AT = Extras.places(SEGMENTS * 2);
    private static final Affine EYE = new Affine();

    private ExtrasFeelers() {
    }

    static Figure figure(Outfit o) {
        return MADE.computeIfAbsent(Extras.step(o.grown(Kind.FEELERS)), ExtrasFeelers::make);
    }

    private static float size(float g) {
        return 0.16f + 0.84f * g;
    }

    private static float length(int i) {
        return ExtrasRig.far(minus(ARCH[i + 1], ARCH[i]));
    }

    private static Figure make(int step) {
        float g = step / (float) Outfit.STEPS;
        Sculpt q = new Sculpt();
        for (int s = 1; s >= -1; s -= 2) {
            for (int i = 0; i < SEGMENTS; i++) {
                q.joint(0, 0, 0);
                segment(q, i, length(i) * size(g), g);
            }
        }
        return q.finish(Look.CUBE);
    }

    private static void segment(Sculpt q, int i, float n, float g) {
        float thick = 0.65f + 0.35f * g;
        q.put(rod(0, 0, 0, 0, n, 0, Math.max(0.48f, (1.05f - i * 0.11f) * thick), Math.max(0.46f, (0.94f - i * 0.11f) * thick)), STEM);
        for (int j = 0; j < 3 && i > 0; j++) {
            float f = (j + 0.4f) / 3;
            float along = i - 1 + f;
            float l = (3.4f * (float) Math.sin(Math.PI * (along + 0.4f) / 4.8f) + 1) * ExtrasRig.ramp(g, 0.1f + along * 0.1f, 0.5f + along * 0.12f);
            if (l < 0.8f) {
                continue;
            }
            for (int e = -1; e <= 1; e += 2) {
                q.put(rod(0, f * n, 0, e * l * 0.8f, f * n + l * 0.5f, 0.25f * l, 0.47f, 0.43f), j == 1 ? BARBDARK : BARB);
            }
        }
        if (i == SEGMENTS - 1 && g > 0.6f) {
            q.put(ball(0, n, 0, 0.95f), TIP);
        }
    }

    static void show(Stage stage, Outfit o, Affine neck, Extras.Doing doing, int lod, float x, float y, float z, float open) {
        float g = Extras.step(o.grown(Kind.FEELERS)) / (float) Outfit.STEPS;
        float unit = Wield.scale(neck);
        float[] head = ExtrasRig.spot(neck, 0, 45.5f, 0.4f, 0, 52.3f, 0.1f);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            float[][] p = bends(ExtrasRig.spot(neck, 0, 45.5f, 0.4f, s * ARCH[0][0], ARCH[0][1], ARCH[0][2]), neck, s, g, unit, doing, 1);
            for (int j = 1; j <= SEGMENTS; j++) {
                float[] d = minus(p[j], head);
                float far = ExtrasRig.far(d);
                if (far < 8.5f * unit) {
                    p[j] = plus(head, d, 8.5f * unit / Math.max(1e-4f, far)); // round the helmet, not through it
                }
            }
            lay(i * SEGMENTS, p, g, unit, way(neck, 0, 1, -0.3f));
        }
        Figure f = figure(o);
        stage.add(f, f.colours(), lod, AT, open, x, y, z, 1.4f);
    }

    /** Where the joints of one are: arched as it was drawn, and each further out turned more towards what it feels. */
    private static float[][] bends(float[] root, Affine head, int s, float g, float unit, Extras.Doing doing, float most) {
        float near = Math.min(1, ExtrasRig.far(doing.feels));
        float[] to = unit(doing.feels);
        float t = doing.seconds;
        float[][] p = new float[SEGMENTS + 1][];
        p[0] = root;
        for (int i = 0; i < SEGMENTS; i++) {
            float out = (i + 1) / (float) SEGMENTS;
            float[] d = minus(ARCH[i + 1], ARCH[i]);
            // Short ones stand up; it is their length that bows them.
            float swayed = 0.5f * (float) Math.sin(t * 0.8f + i * 0.5f + s) * out;
            float risen = (1 - g) * 3 * out + 0.4f * (float) Math.sin(t * 0.57f + i * 0.6f) * out;
            float[] e = unit(way(head, s * d[0] + swayed, d[1] + risen, d[2] * (0.5f + 0.5f * g)));
            if (near > 0.01f) {
                e = mix(e, to, Math.min(0.9f, (0.35f + 0.65f * near) * out) * most);
                float shakes = 0.17f * near * near * out;
                e = plus(e, way(head, (float) Math.sin(t * 51 + i * 1.3f + s * 2) / unit, (float) Math.sin(t * 43 + i + s) / unit, 0), shakes);
            }
            p[i + 1] = plus(p[i], unit(e), length(i) * size(g) * unit);
        }
        return p;
    }

    private static void lay(int first, float[][] p, float g, float unit, float[] before) {
        for (int j = 0; j < SEGMENTS; j++) {
            ExtrasRig.bone(AT[first + j], p[j], p[j + 1], length(j) * size(g), unit, before);
        }
    }

    /** How much higher they stand with nothing to feel, in slots. */
    private static final float RESTS = 6;

    /** From under them: they come down into the top of what they see when there is something to feel, never before the middle of it, and stand up out of the way else. */
    static void eyes(Stage stage, Outfit o, float yaw, float pitch, Extras.Doing doing, float open) {
        float g = Extras.step(o.grown(Kind.FEELERS)) / (float) Outfit.STEPS;
        Affine eye = EYE.stand(0, 0, 0, yaw, Look.UNIT).pitch(-pitch);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            float near = Math.min(1, 3 * ExtrasRig.far(doing.feels));
            float up = RESTS * (1 - near * near * (3 - 2 * near));
            float[][] p = bends(way(eye, s * 2, 5 + up, -2 - 0.5f * up), eye, s, g, Look.UNIT, doing, 0.7f);
            for (int j = 1; j <= SEGMENTS; j++) {
                p[j] = aside(p[j], eye, s);
            }
            lay(i * SEGMENTS, p, g, Look.UNIT, way(eye, 0, 1, -0.3f));
        }
        Figure f = figure(o);
        stage.add(f, f.colours(), 0, AT, open, 0, 0, 0, 1.4f);
    }

    private static float[] aside(float[] p, Affine eye, int s) {
        float[] l = ExtrasRig.as(eye, p[0], p[1], p[2]);
        float free = 0.42f * Math.max(0, l[2]);
        float off = (float) Math.hypot(l[0], l[1]);
        if (off >= free) {
            return p;
        }
        float k = free / Math.max(0.3f, off);
        return way(eye, off < 0.3f ? s * free : l[0] * k, off < 0.3f ? free * 0.5f : l[1] * k, l[2]);
    }
}
