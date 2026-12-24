package com.example.abyss.play;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.item.Rarity;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Marks;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.TownMap.Building;

import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.disc;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.rod;

/**
 * What stands on the sideboard in the delvers' house, for whoever wants to know what the light about an artifact means: a chip of bone off five of them,
 * all alike but for that light, which is the very one ({@link Marks}) they will see below. By the blue one stands a hand carved of wood, with two fingers gone.
 * What is written over them is one of the {@link Notices}. None of it tells what any artifact does. Only seen; main thread only.
 */
final class GlowTable {

    /** What each chip shows, in the order their notes hang; null is the blue. */
    private static final Rarity[] SHOWN = {Rarity.COMMON, Rarity.RARE, Rarity.UNIQUE, Rarity.LEGENDARY, null};
    /** The same finest cube and size that people and things have. */
    private static final float UNIT = 1.8f / 58, CUBE = 1 / 48f / UNIT;
    private static final int WOOD = 0x6a4a2c, DARK = 0x4c3420, CLOTH = 0x7a2f2b, BONE = 0xd8cdb2, WORN = 0xb09f7c, PALE = 0xb08a58, GRAIN = 0x8f6c40;
    private static final Figure CHIP = chip(), HAND = hand();
    /** How high the chip lies, and how tall it is, in blocks. */
    private static final float LIES = 5.2f * UNIT, TALL = 4.5f * UNIT;

    private final Marks marks = new Marks();
    private final Affine[] one = {new Affine()};

    private static Figure chip() {
        Sculpt s = new Sculpt();
        s.joint(0, 0, 0);
        s.put(disc(0, 0, 4.4f, 0, 0.9f), DARK);
        s.put(disc(0, 0, 1.5f, 0.9f, 3), WOOD);
        s.put(disc(0, 0, 5.4f, 3, 4.6f), WOOD);
        s.put(disc(0, 0, 4.6f, 4, 5.2f), (x, y, z) -> Sculpt.hash(Math.round(x), 0, Math.round(z)) < 0.8f ? CLOTH : 0x662521);
        // Broken off something: thick at one end, a splinter at the other.
        s.put(rod(-2.6f, 6.6f, 0.3f, 2.9f, 8, -0.4f, 1.8f, 0.8f), (x, y, z) -> Sculpt.noise(x * 0.9f, y * 0.9f, z * 0.9f) < 0.42f ? WORN : BONE);
        s.put(egg(-2.2f, 7.4f, 0.9f, 1.4f, 1.7f, 1.3f), BONE);
        s.cut(rod(-3.8f, 6.8f, 0.4f, -1.6f, 7, 0.2f, 0.7f));
        return s.finish(CUBE);
    }

    private static Figure hand() {
        Sculpt s = new Sculpt();
        s.joint(0, 0, 0);
        s.put(disc(0, 0, 4.6f, 0, 1.6f), DARK);
        s.put(rod(0, 1.5f, 0, 0, 7, 0, 2, 1.7f), PALE);
        s.put(box(-4, 7, -1.3f, 4, 13, 1.3f), (x, y, z) -> Sculpt.noise(x * 0.3f, y * 1.5f, z) < 0.36f ? GRAIN : PALE);
        float[] tall = {19.5f, 21, 15, 14.4f};
        for (int k = 0; k < 4; k++) {
            float x = -3.35f + k * 2.23f;
            float lean = (k - 1.5f) * 0.6f;
            boolean gone = k > 1;
            s.put(rod(x, 13, 0, x + lean * (gone ? 0.25f : 1), tall[k], 0, 0.8f), PALE);
            if (gone) {
                s.paint(box(x - 1.2f, tall[k] - 0.6f, -1.3f, x + 1.4f, tall[k] + 1.4f, 1.3f), 0x241a14); // burnt off, by the look of it
            }
        }
        s.put(rod(-3.6f, 9, 0, -7, 13.6f, 0.4f, 1), PALE);
        return s.finish(CUBE);
    }

    void show(Stage stage, Building b, Vector3 camera, double time, float open) {
        Buildings.Board n = Buildings.BOARDS.getLast();
        double yaw = b.facing(1, 0);
        double[] m = b.at(Buildings.GLOWS[0], n.v() + (n.wide() + 1) / 2.0);
        float y = (float) (b.y() + Buildings.GLOWS[1] / 4 - camera.y);
        for (int i = 0; i < SHOWN.length; i++) {
            // Under the middle of its note, which hangs so far to the right.
            double aside = Notices.ALL.getLast().get(i).x() / Notices.BLOCK - (n.wide() + 1) / 8.0;
            float x = (float) (m[0] + Math.sin(yaw) * aside - camera.x);
            float z = (float) (m[1] - Math.cos(yaw) * aside - camera.z);
            one[0].stand(x, y, z, i * 2.3f + 0.4f, UNIT);
            stage.add(CHIP, CHIP.colours(), 0, one, open, x, y + 0.15f, z, 0.35f);
            marks.alone(stage, SHOWN[i], time, 31 + i * 13, x, y + LIES, z, TALL, open);
            if (SHOWN[i] == null) {
                float hx = (float) (x + Math.sin(yaw) * 0.45 - Math.cos(yaw) * 0.08);
                float hz = (float) (z - Math.cos(yaw) * 0.45 - Math.sin(yaw) * 0.08);
                one[0].stand(hx, y, hz, (float) yaw + 0.25f, UNIT);
                stage.add(HAND, HAND.colours(), 0, one, open, hx, y + 0.35f, hz, 0.6f);
            }
        }
    }
}
