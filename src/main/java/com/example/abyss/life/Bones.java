package com.example.abyss.life;

import com.example.abyss.life.Sculpt.Form;
import com.example.abyss.life.Sculpt.Paint;
import com.example.abyss.life.Sculpt.Where;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Story;

import java.util.HashMap;
import java.util.Map;

import static com.example.abyss.life.Look.*;
import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * The delvers who died below before the player came. Those of the town there is now lie there in their clothes, faded, the lights of the helmet out. Of those
 * who came centuries ago there are bones in what is left of a coat; but the helmet, the bag and the belt last, and they are the same as today's.
 * A few of each are made, and told apart by their colours, by how they lie, and by what the layer has laid over them.
 */
final class Bones {

    /** How many there are of either. */
    static final int KINDS = 4;

    private static final int PALE = 0xd6cbb0, DULL = 0xb3a585, DEEP = 0x8d7f63;
    /** What has grown or settled on them, until it is known what that is. */
    private static final int GROWN = 0x6f8f3e, GROWN2 = 0x55702f;
    private static final int[] COATS = {0x4a6662, 0x5b4a3a, 0x5a5470, 0x6b4038, 0x47584a, 0x7a6a48};
    private static final int[] SCARVES = {0x93432c, 0xc98f3a, 0x3f6f9a, 0x6a2f2f};

    /** One of them: how it is built, its cubes, and its colours. */
    record Body(Look look, Figure figure, int[] colours) {
    }

    private final Figure[] figures = new Figure[2 * KINDS];
    private final Look[] looks = new Look[2 * KINDS];
    private final Map<Integer, int[]> colours = new HashMap<>();
    private volatile boolean made;
    private volatile Throwable failed;

    /** Starts making them, on a thread of its own. */
    Bones() {
        Thread.ofPlatform().name("bones").daemon().priority(Thread.MIN_PRIORITY).start(() -> {
            try {
                for (int k = 0; k < figures.length; k++) {
                    looks[k] = look(k);
                    figures[k] = looks[k].finish();
                }
                made = true;
            } catch (Throwable e) {
                failed = e;
            }
        });
    }

    boolean ready() {
        if (failed != null) {
            throw new IllegalStateException("no bones", failed);
        }
        return made;
    }

    /** The first are bones, the rest in their clothes. */
    private static Look look(int k) {
        Outfit o = new Outfit().colours(COATS[0], SCARVES[0]);
        o.dice = 3 + 7 * k;
        o.pack = 0.35f + 0.17f * (k % KINDS);
        o.bedroll = k % 2 == 1;
        Look l = new Look();
        if (k < KINDS) {
            o.wear = 1;
            l.outfit = o;
            l.left = 0.62f - 0.16f * k;
            return l;
        }
        o.wear = 0.62f + 0.12f * (k - KINDS);
        return o.fit(l);
    }

    /** What somebody looks like who died in a place. Only once they are {@link #ready}. */
    Body of(Place p, Place.Dead d) {
        boolean old = p.story.maker() != Story.Maker.TOWN;
        int dice = (int) (d.hash() >>> 7 & 0xFFFF);
        // The longer ago, the less there is left of what they wore.
        int kind = old ? Math.min(KINDS - 1, (int) (p.story.old() * KINDS * 0.75 + dice % 3 * 0.7)) : KINDS + dice % KINDS;
        int coat = dice / 7 % COATS.length;
        int scarf = dice / 61 % SCARVES.length;
        int[] c = colours.computeIfAbsent(((kind * 16 + coat) * 16 + scarf) * 32 + p.layer.ordinal(), k -> {
            float worn = looks[kind].outfit.wear;
            int[] grown = grown(p.layer);
            return Delver.dark(figures[kind], Delver.fade(COATS[0], worn * 0.55f), Delver.fade(COATS[coat], worn * 0.55f), Delver.fade(SCARVES[0], worn * 0.4f),
                    Delver.fade(SCARVES[scarf], worn * 0.4f), GROWN, grown[0], GROWN2, grown[1]);
        });
        return new Body(looks[kind], figures[kind], c);
    }

    /** What a layer lays over whatever lies in it long enough. */
    private static int[] grown(Layer l) {
        return switch (l) {
            case SURFACE, THE_EDGE, FOREST_DEPTHS, HANGING_GARDENS -> new int[]{0x6f8f3e, 0x55702f};
            case THE_THROAT -> new int[]{0xa79f90, 0x8b8478};
            case CLOUD_FLOOR, THE_SPLINTERS -> new int[]{0xc9b88c, 0x7d8a4e};
            case UPSIDE_DOWN_FOREST -> new int[]{0x7f9a5a, 0x9b8a6c};
            case OCEANIA -> new int[]{0xc47a5c, 0x8f8272};
            case THE_DRAIN -> new int[]{0xdcd8cc, 0xb9c9c9};
            case THE_BOILER, THE_SOURCE -> new int[]{0xe4ddcb, 0x4b4550};
        };
    }

    // ------------------------------------------------------------------ the sculpture

    /** Bones on the joints of a figure being made, and what is left over them. */
    static void dress(Sculpt q, Look l) {
        float left = l.left;
        int dice = l.outfit.dice;
        Paint bone = (x, y, z) -> {
            float n = noise(x * 0.45f + dice, y * 0.45f, z * 0.45f);
            return n > 0.66f ? DEEP : n > 0.52f ? DULL : PALE;
        };
        for (int s = 1; s >= -1; s -= 2) {
            leg(q, s, bone, left, dice);
            arm(q, s, bone);
        }
        trunk(q, bone);
        coat(q, l, left, dice);
        Delver.lasting(q, l);
        // One eye of the goggles is gone, and what was behind it.
        q.on(NECK).cut(rod(-1.45f, 52.4f, 3.4f, -1.45f, 52.4f, 5.6f, 1.2f));
        over(q, dice);
    }

    private static void leg(Sculpt q, int s, Paint bone, float left, int dice) {
        q.on(s > 0 ? HIP_L : HIP_R);
        q.put(rod(s * 3.1f, 27, 0, s * 3.4f, 15.6f, 0.8f, 0.95f, 0.85f), bone);
        q.put(ball(s * 3.2f, 26.8f, 0, 1.35f), bone);
        q.put(egg(s * 3.4f, 15.6f, 0.8f, 1.6f, 1.2f, 1.4f), bone);
        q.on(s > 0 ? KNEE_L : KNEE_R);
        q.put(egg(s * 3.4f, 14.2f, 0.9f, 1.4f, 1, 1.3f), bone);
        q.put(rod(s * 3.2f, 14, 0.8f, s * 3.4f, 4, 0.1f, 0.85f, 0.7f), bone);
        q.put(rod(s * 4.4f, 13.2f, 0.3f, s * 4.3f, 4.5f, -0.1f, 0.45f), bone);
        // The boots are thick, and go last but for the helmet.
        Where whole = (x, y, z) -> noise(x * 0.55f + s * 9 + dice, y * 0.55f, z * 0.55f) < 0.42f + left * 0.55f;
        q.put(rod(s * 3.5f, 9.4f, 0.1f, s * 3.5f, 2.2f, 0.2f, 2.3f, 2.4f).shell(0.45f).where((x, y, z) -> y < 9.6f && whole.at(x, y, z)), BOOT);
        q.on(s > 0 ? FOOT_L : FOOT_R).put(egg(s * 3.5f, 1.8f, 1.7f, 2.3f, 1.8f, 3.6f), BOOT);
    }

    private static void arm(Sculpt q, int s, Paint bone) {
        q.on(s > 0 ? SHOULDER_L : SHOULDER_R);
        q.put(rod(s * 6.8f, 43, 0, s * 8.5f, 34.6f, 0.4f, 0.8f, 0.7f), bone);
        q.put(ball(s * 6.8f, 43, 0, 1.25f), bone);
        q.on(s > 0 ? ELBOW_L : ELBOW_R);
        q.put(egg(s * 8.6f, 34, 0.4f, 1.1f, 0.9f, 1), bone);
        q.put(rod(s * 8.2f, 33.6f, 0.4f, s * 8.8f, 26, 1.5f, 0.5f), bone);
        q.put(rod(s * 9.2f, 33.6f, 0.3f, s * 9.7f, 26, 1.6f, 0.45f), bone);
        q.put(egg(s * 9.3f, 24.8f, 1.8f, 1.2f, 1.3f, 0.7f), bone);
        for (int k = -1; k <= 1; k++) {
            q.put(rod(s * 9.3f + k * 0.8f, 24, 1.9f, s * 9.3f + k * 1.1f, 21.6f - 0.4f * (1 - Math.abs(k)), 2.4f, 0.36f), bone);
        }
        q.put(rod(s * 8.4f, 24.8f, 2, s * 7.6f, 23.2f, 3, 0.36f), bone);
    }

    private static void trunk(Sculpt q, Paint bone) {
        q.on(HIPS);
        q.put(egg(0, 28.4f, -0.3f, 4.8f, 2.9f, 2.9f).shell(0.55f).where((x, y, z) -> y < 30.4f && !(z > 0.6f && Math.abs(x) < 2)), bone);
        q.put(rod(0, 27, -1.9f, 0, 31, -1.9f, 1.15f), bone);
        q.on(WAIST);
        q.put(rod(0, 30, -1.8f, 0, 44.5f, -1.7f, 0.95f), bone);
        Form ribs = egg(0, 38.4f, 0, 5, 6.4f, 3.7f).shell(0.42f);
        q.put(ribs.where((x, y, z) -> y > 33 && y < 44 && Math.floorMod((int) Math.floor((y + z * 0.35f) * 1.05f), 2) == 0 && !(y < 36.5f && z > 1.4f)), bone);
        q.put(rod(0, 37, 3.6f, 0, 43, 3, 0.65f), bone);
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(s * 0.8f, 43.8f, 2.4f, s * 6.6f, 43.6f, 0.2f, 0.55f), bone);
            q.put(egg(s * 4.1f, 40.8f, -3.1f, 1.9f, 2.7f, 0.7f), bone);
        }
        q.put(rod(0, 44, -1.4f, 0, 48.6f, -0.2f, 1), bone);
    }

    /** What is left of what they wore: more round the shoulders and under the belt, where it is thick, than anywhere else. */
    private static void coat(Sculpt q, Look l, float left, int dice) {
        int cloth = Delver.fade(l.outfit.coat, l.outfit.wear * 0.55f);
        int scarf = Delver.fade(l.outfit.scarf, l.outfit.wear * 0.4f);
        q.on(WAIST);
        q.put(egg(0, 37, 0.2f, 6.6f, 8.6f, 4.5f).shell(0.5f).where((x, y, z) -> {
            float thick = Math.max(0, y - 40) * 0.09f + Math.max(0, 33 - y) * 0.07f - (z > 1 && Math.abs(x) < 2.4f ? 0.6f : 0);
            return y > 29 && noise(x * 0.32f + dice, y * 0.28f, z * 0.32f) < left * 0.75f + thick;
        }), cloth);
        for (int s = -1; s <= 1; s += 2) {
            q.on(s > 0 ? SHOULDER_L : SHOULDER_R);
            int at = s;
            q.put(rod(s * 6.8f, 43, 0, s * 8.6f, 34, 0.4f, 2, 1.8f).shell(0.42f).where((x, y, z) -> noise(x * 0.4f, y * 0.35f + dice, z * 0.4f + at * 5) < left * 0.7f + (y - 38) * 0.05f), cloth);
            q.on(s > 0 ? ELBOW_L : ELBOW_R);
            q.put(rod(s * 8.6f, 34, 0.4f, s * 9.2f, 26.5f, 1.6f, 1.8f, 1.6f).shell(0.42f).where((x, y, z) -> noise(x * 0.4f + 3, y * 0.35f + dice, z * 0.4f + at * 7) < left * 0.66f), cloth);
        }
        // The skirt of it hangs in strips.
        q.on(SKIRT).put(new Form((x, y, z) -> {
            if (y > 29.5f || y < 12) {
                return 1;
            }
            float t = 29 - y;
            float rx = 5.7f + t * 0.14f;
            float rz = 4 + t * 0.11f;
            float a = (float) Math.atan2(z, x);
            if (z > 0 && Math.abs(x) < 2 + t * 0.2f || hash((int) Math.floor(a * 3.2f), dice, 4) > left * 0.8f + 0.25f - t * 0.02f || t > 6 + 12 * hash((int) Math.floor(a * 3.2f), dice, 9)) {
                return 1;
            }
            return Math.abs((float) Math.hypot(x / rx, (z - 0.2f) / rz) - 1) * Math.min(rx, rz) - 0.6f;
        }, -11, 11, -9, 11, 30, 9), cloth);
        q.on(WAIST).put(new Form((x, y, z) -> (float) Math.hypot(Math.hypot(x / 1.1f, z - 0.4f) - 2.9f, (y - 45.4f) / 0.8f) - 1.2f, -6, 43, -5, 6, 48, 6)
                .where((x, y, z) -> noise(x * 0.5f, y * 0.5f + dice, z * 0.5f) < 0.3f + left * 0.5f), scarf);
    }

    /** What has grown on them, in clumps, on whatever is there. */
    private static void over(Sculpt q, int dice) {
        int[] joints = {WAIST, NECK, HIPS, SHOULDER_L, SHOULDER_R, KNEE_L, KNEE_R, HIP_L, HIP_R, FOOT_L, FOOT_R, PACK};
        for (int j : joints) {
            q.on(j).paint(Sculpt.field(-13, 0, -14, 13, 60, 9, (x, y, z) -> noise(x * 0.19f + dice, y * 0.19f, z * 0.19f + 7) > 0.63f && noise(x * 0.8f, y * 0.8f, z * 0.8f + dice) > 0.34f),
                    (x, y, z) -> noise(x * 0.7f, y * 0.7f + 3, z * 0.7f) > 0.55f ? GROWN2 : GROWN);
        }
    }
}
