package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.item.Rarity;

import static com.example.abyss.life.Sculpt.glow;

/**
 * The faint drift of tiny cubes about an artifact that tells what sort it is before anybody knows what it does: up and away in the
 * colour of its rarity, or, blue, sinking back into it for one with a price ({@code docs/game/artifacts.md}). Only seen, never kept:
 * where each cube is follows from the time.
 */
public final class Marks {

    private static final int CUBES = 20;
    private static final float C = Look.CUBE;
    private static final Figure DUST = dust();
    private static final int[][] COLOURS = new int[Rarity.values().length + 1][];
    /** How big a cube gets at most, of the finest, by rarity; and how much it glows. */
    private static final float[] SIZE = {0.55f, 0.72f, 0.8f, 1.05f, 0.78f};
    private static final float[] GLOW = {0.35f, 0.5f, 0.6f, 1, 0.6f};
    private static final int BLUE = COLOURS.length - 1;
    private static final int[] PALE = {0xcdd8de};
    private static final int[] WELL = {glow(0x52d862, 0.5f)};
    private static final int[] BREATH = {glow(0xf2f7fa, 0.12f)};
    private static final int[] WATER = {0x86a9b8};
    private static final int[] THREAD = {glow(0xefe3bd, 0.15f)};
    private static final int[] MEND = {glow(0xffbe5a, 0.7f)};

    static {
        for (int i = 0; i < COLOURS.length; i++) {
            COLOURS[i] = new int[]{glow(i == BLUE ? 0x4aa0ff : Rarity.values()[i].colour, GLOW[i])};
        }
    }

    private final Affine[] at = new Affine[CUBES];

    public Marks() {
        for (int i = 0; i < CUBES; i++) {
            at[i] = new Affine();
        }
    }

    private static Figure dust() {
        Sculpt s = new Sculpt();
        for (int i = 0; i < CUBES; i++) {
            s.joint(C / 2, C / 2, C / 2);
            s.put(Sculpt.box(0, 0, 0, C, C, C), glow(0xffffff, 1));
        }
        return s.finish(C);
    }

    /**
     * Shows the mark of something.
     *
     * @param known whether whoever looks knows what it is: only then does what has a price show its rarity too
     * @param salt  something of its own, so no two drift alike
     * @param x     the middle of its underside, from the camera
     * @param tall  how tall it is, in blocks
     * @param size  of its true size, for something shown small
     */
    public void show(Stage stage, Kind kind, boolean known, double time, int salt, float x, float y, float z, float tall, float open, float size) {
        if (!kind.artifact()) {
            return;
        }
        if (kind.blue) {
            drift(stage, BLUE, true, time, salt, x, y, z, tall, open, size);
        }
        if (!kind.blue || known) {
            drift(stage, kind.rarity.ordinal(), false, time, salt + 1, x, y, z, tall, open, size);
            if (kind.rarity == Rarity.LEGENDARY) {
                drift(stage, kind.rarity.ordinal(), false, time + 1.3, salt + 2, x, y, z, tall, open, size);
            }
        }
    }

    /** The light by itself, about something that has it and nothing else to it: a rarity's, or for null the blue. */
    public void alone(Stage stage, Rarity rarity, double time, int salt, float x, float y, float z, float tall, float open) {
        int colour = rarity == null ? BLUE : rarity.ordinal();
        drift(stage, colour, rarity == null, time, salt, x, y, z, tall, open, 1);
        if (rarity == Rarity.LEGENDARY) {
            drift(stage, colour, false, time + 1.3, salt + 1, x, y, z, tall, open, 1);
        }
    }

    /** A cloud of pale cubes, so tall, thick enough to hide in. */
    public void cloud(Stage stage, double time, int salt, float x, float y, float z, float tall, float open) {
        for (int i = 0; i < CUBES; i++) {
            double turn = time / 5 + i * 0.6180339;
            int n = (int) Math.floor(turn);
            float f = (float) (turn - n);
            float a = (Sculpt.hash(i, n, salt) + f * 0.12f) * 6.2832f;
            float q = 0.15f + 0.75f * Sculpt.hash(i, n, salt + 3);
            at[i].stand(x + (float) Math.cos(a) * q, y + Sculpt.hash(i, n, salt + 5) * tall + f * 0.25f, z + (float) Math.sin(a) * q, a,
                    Look.UNIT * (4.5f + 5 * Sculpt.hash(i, n, salt + 9)) * (float) Math.sin(Math.PI * f));
        }
        stage.add(DUST, PALE, 0, at, open, x, y + tall / 2, z, 2.2f);
    }

    /**
     * Green ones, where somebody can get well.
     *
     * @param to four numbers for each: where it is from the camera, and how big, of the finest cube
     * @param n  how many there are
     */
    public void well(Stage stage, float[] to, int n, float open) {
        each(stage, WELL, to, n, open);
    }

    /** White ones, of breath in the cold. */
    public void breath(Stage stage, float[] to, int n, float open) {
        each(stage, BREATH, to, n, open);
    }

    /** Bits of thread that mends, pale or of the gold among it. */
    public void thread(Stage stage, float[] to, int n, boolean gold, float open) {
        each(stage, gold ? MEND : THREAD, to, n, open);
    }

    /** Drops of water. */
    public void drops(Stage stage, float[] to, int n, float open) {
        each(stage, WATER, to, n, open);
    }

    private void each(Stage stage, int[] colours, float[] to, int n, float open) {
        for (int from = 0; from < n; from += CUBES) {
            float reach = 0;
            for (int i = 0; i < CUBES; i++) {
                int o = Math.min(from + i, n - 1) * 4;
                at[i].stand(to[o], to[o + 1], to[o + 2], from + i, from + i < n ? Look.UNIT * to[o + 3] : 0);
                reach = Math.max(reach, Math.max(Math.abs(to[o] - to[from * 4]), Math.max(Math.abs(to[o + 1] - to[from * 4 + 1]), Math.abs(to[o + 2] - to[from * 4 + 2]))));
            }
            stage.add(DUST, colours, 0, at, open, to[from * 4], to[from * 4 + 1], to[from * 4 + 2], reach * 1.8f + 0.2f);
        }
    }

    private void drift(Stage stage, int colour, boolean in, double time, int salt, float x, float y, float z, float tall, float open, float size) {
        double life = in ? 2.4 : 2.8;
        // The commonest has few, a legendary one many.
        int shown = colour == BLUE ? CUBES : Math.min(CUBES, 11 + colour * 4);
        float u = Look.UNIT * size;
        float h = Math.max(tall, 0.2f * size) / u;
        for (int i = 0; i < CUBES; i++) {
            if (i >= shown) {
                at[i].stand(x, y, z, 0, 0);
                continue;
            }
            double turn = time / life + i * 0.6180339;
            int n = (int) Math.floor(turn);
            float f = (float) (turn - n);
            float a = (Sculpt.hash(i, n, salt) + (Sculpt.hash(i, n, salt + 7) - 0.5f) * f * 0.24f) * 6.2832f;
            float q = in ? (9.5f + Sculpt.hash(i, n, salt + 3) * 2) * (1 - f * 0.72f) : 4.5f + Sculpt.hash(i, n, salt + 3) * 2.5f + f * 0.8f;
            float from = Sculpt.hash(i, n, salt + 5) * h;
            float up = in ? from + (h / 2 - from) * f * 0.7f : from + f * 7;
            at[i].stand(x + (float) Math.cos(a) * q * u, y + up * u, z + (float) Math.sin(a) * q * u, a,
                    u * SIZE[colour] * (float) Math.sin(Math.PI * f));
        }
        stage.add(DUST, COLOURS[colour], 0, at, open, x, y, z, 0.8f);
    }
}
