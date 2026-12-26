package com.example.abyss.art;

import com.badlogic.gdx.graphics.Color;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.voxel.VoxelType;

import java.util.HashMap;
import java.util.Map;

/**
 * What a layer grows over somebody who lies in it, each its own way: moss and vines that come up from the ground and close over them, grit and salt that
 * settle on them, crystals that stand out of them. It comes in clumps, thicker here than there, and whoever lies under it can be made out to the end.
 */
public final class Shroud {

    /** How many steps it grows in. */
    public static final int STEPS = 6;
    private static final Map<String, Figure> MADE = new HashMap<>();
    private static final Affine[] ONE = {new Affine()};

    private Shroud() {
    }

    /**
     * @param x    the middle of whoever lies there, on the ground, from the camera
     * @param yaw  where their feet point
     * @param much 0 to 1
     */
    public static void show(Stage stage, Regrowth.Cover cover, double much, float x, float y, float z, float yaw, int lod, float open) {
        int step = (int) Math.ceil(Math.min(1, much) * STEPS - 0.35);
        if (cover == null || step <= 0) {
            return;
        }
        Figure f = MADE.computeIfAbsent(cover.way() + " " + cover.mat() + " " + step, k -> make(cover, step / (float) STEPS));
        ONE[0].stand(x, y, z, yaw, Puppet.UNIT);
        stage.add(f, f.colours(), lod, ONE, open, x, y, z, 1.4f);
    }

    /** The shape of somebody on their back, in the units they are made in: how far a point is from them. */
    private static float from(float x, float y, float z) {
        float d = Float.MAX_VALUE;
        for (Sculpt.Form f : LIES) {
            d = Math.min(d, f.solid().at(x, y, z));
        }
        return d;
    }

    private static final Sculpt.Form[] LIES = {
            Sculpt.rod(-3.8f, 2.6f, 26, -3.4f, 3.6f, 2, 2.6f, 3.6f), Sculpt.rod(3.8f, 2.6f, 26, 3.4f, 3.6f, 2, 2.6f, 3.6f),
            Sculpt.rod(0, 4, 2, 0, 5, -14, 6, 7), Sculpt.rod(-9.5f, 4, -14, -10.5f, 3, 4, 2.6f), Sculpt.rod(9.5f, 4, -14, 10.5f, 3, 4, 2.6f), Sculpt.ball(0, 6, -25, 6.6f)};

    private static Figure make(Regrowth.Cover c, float much) {
        Sculpt s = new Sculpt();
        s.joint(0, 0, 0);
        int mat = rgb(c.mat());
        int leaf = rgb(c.leaf());
        int vine = rgb(c.vine());
        switch (c.way()) {
            case STRANDS -> {
                // Moss up from the ground, bushes of leaves out of it.
                s.put(field((x, y, z) -> {
                    float d = from(x, y, z);
                    return d > -2 && d < thick(x, y, z, much, 2.6f);
                }), shaded(mat, 0.26f));
                s.put(field((x, y, z) -> {
                    float d = from(x, y, z);
                    float bush = Sculpt.noise(x / 5.5f + 40, y / 9f, z / 5.5f + 7) + 0.25f * (Sculpt.noise(x / 1.7f, y / 1.7f + 9, z / 1.7f) - 0.5f);
                    return d > 0 && much > 0.3f && d < (bush - (0.9f - 0.32f * much)) * 26 && d < 7 - y * 0.2f;
                }), shaded(leaf, 0.4f));
                // Vines across, from one side to the other, lying close.
                int many = Math.round(9 * much);
                for (int k = 0; k < many; k++) {
                    float at = -29 + 55 * ((k * 0.618f + 0.21f) % 1);
                    float slant = (Sculpt.hash(k, 3, 71) - 0.5f) * 1.5f;
                    float wave = 6.28f * Sculpt.hash(k, 4, 71);
                    float to = -15 + 34 * Math.min(1, (much * 9 - k) / 2.5f) * (0.75f + 0.25f * Sculpt.hash(k, 5, 71));
                    float turn = k % 2 == 0 ? 1 : -1;
                    s.put(field((x, y, z) -> {
                        float along = x * turn;
                        float mid = at + slant * along * 0.5f + 1.6f * (float) Math.sin(along * 0.33f + wave);
                        float d = from(x, y, z);
                        return along < to && Math.abs(z - mid) < 0.8f && (d > -0.6f && d < 1.2f + 1.5f * much || y < 1 && d > 0);
                    }), shaded(vine, 0.3f));
                }
            }
            case CRUST -> s.put(field((x, y, z) -> {
                float d = from(x, y, z);
                return d > -2 && d < thick(x, y, z, much, 3.6f);
            }), shaded(mat, 0.2f));
            case SHARDS -> {
                s.put(field((x, y, z) -> {
                    float d = from(x, y, z);
                    return d > -2 && d < thick(x, y, z, much * 0.8f, 1.6f);
                }), shaded(mat, 0.22f));
                int many = Math.round(46 * much);
                for (int k = 0; k < many; k++) {
                    // Out of the body and the ground beside it, each its own way, the long ones few.
                    float px = (Sculpt.hash(k, 1, 73) - 0.5f) * 22;
                    float pz = -29 + 55 * Sculpt.hash(k, 2, 73);
                    float long1 = 3 + 9 * much * (float) Math.pow(Sculpt.hash(k, 3, 73), 2);
                    float top = 0;
                    for (float y = 14; y > 0; y -= 0.5f) {
                        if (from(px, y, pz) < 0) {
                            top = y;
                            break;
                        }
                    }
                    float lx = px * 0.05f + (Sculpt.hash(k, 4, 73) - 0.5f) * 0.9f;
                    float lz = (Sculpt.hash(k, 5, 73) - 0.5f) * 0.9f;
                    s.put(Sculpt.rod(px, top - 1, pz, px + lx * long1, top + long1, pz + lz * long1, 1.7f, 0.35f), shaded(mat, 0.3f));
                }
            }
        }
        return s.finish(Puppet.CUBE * 1.5f);
    }

    /** How thick it lies at a place; less than nothing where there is none yet. It comes from the ground, and in patches. */
    private static float thick(float x, float y, float z, float much, float most) {
        float patch = 0.75f * Sculpt.noise(x / 6f + 11, y / 6f + 5, z / 6f + 23) + 0.25f * Sculpt.noise(x / 2.2f, y / 2.2f, z / 2.2f + 50);
        float there = much * 1.12f - y * 0.03f * (1.2f - much) - patch;
        if (there <= 0) {
            return -9;
        }
        float lump = Sculpt.noise(x / 3.4f + 70, y / 3.4f + 3, z / 3.4f + 31);
        // On the ground beside them it runs out in tongues.
        return Math.min(there * most * 3, most * Math.max(0.2f, 2.4f * lump - 0.55f)) + (y < 1.6f ? 9 * much * Math.max(0, lump - 0.35f) : 0);
    }

    private static Sculpt.Form field(Sculpt.Where w) {
        return Sculpt.field(-19, 0, -39, 19, 21, 37, w);
    }

    private static Sculpt.Paint shaded(int rgb, float by) {
        return (x, y, z) -> {
            float k = 1 + by * (0.6f * Sculpt.hash((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)) + 0.8f * Sculpt.noise(x / 5, y / 5, z / 5) - 0.7f);
            return tone(rgb >> 16 & 255, k) << 16 | tone(rgb >> 8 & 255, k) << 8 | tone(rgb & 255, k);
        };
    }

    private static int tone(int c, float k) {
        return Math.clamp(Math.round(c * k), 0, 255);
    }

    private static int rgb(VoxelType t) {
        Color c = t.getBaseColor();
        return Math.round(c.r * 255) << 16 | Math.round(c.g * 255) << 8 | Math.round(c.b * 255);
    }
}
