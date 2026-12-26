package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.item.Rarity;

import static com.example.abyss.life.Delver.len;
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
     * Shows the mark of something, all over it: the bigger it is, the more there is of it.
     *
     * @param known whether whoever looks knows what it is: only then does what has a price show its rarity too
     * @param salt  something of its own, so no two drift alike
     * @param shape what it looks like, on one joint, and {@code a} how that is put before the camera
     * @param up    which way is up there
     * @param seen  the way to who looks, if it is only ever seen from there, or null
     * @param least how big its cubes are at least, of their true size, or in a slot just how big
     */
    public void show(Stage stage, Kind kind, boolean known, double time, int salt, Figure shape, Affine a, float[] up, float[] seen, float open, float least) {
        if (!kind.artifact()) {
            return;
        }
        if (kind.blue) {
            drift(stage, BLUE, time, salt, shape, a, up, seen, open, least);
        }
        if (!kind.blue || known) {
            drift(stage, kind.rarity.ordinal(), time, salt + 1, shape, a, up, seen, open, least);
            if (kind.rarity == Rarity.LEGENDARY) {
                drift(stage, kind.rarity.ordinal(), time + 1.3, salt + 2, shape, a, up, seen, open, least);
            }
        }
    }

    /** The light by itself, about something that has it and nothing else to it: a rarity's, or for null the blue. */
    public void alone(Stage stage, Rarity rarity, double time, int salt, Figure shape, Affine a, float open) {
        int colour = rarity == null ? BLUE : rarity.ordinal();
        drift(stage, colour, time, salt, shape, a, UP, null, open, 1);
        if (rarity == Rarity.LEGENDARY) {
            drift(stage, colour, time + 1.3, salt + 1, shape, a, UP, null, open, 1);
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

    /**
     * Points all over the outside of a shape, as many on one bit of it as on another of the same size.
     *
     * @param at    six numbers for each: where it is, and which way is out there
     * @param grown how much bigger it is than a small thing, each way
     * @param reach how far it goes from its joint
     */
    private record Skin(float[] at, float grown, float reach) {

        static Skin of(Figure f) {
            Figure.Mesh m = f.mesh(0);
            int[] v = m.vertices();
            int quads = v.length / 8;
            float[] upTo = new float[quads];
            float area = 0;
            for (int i = 0; i < quads; i++) {
                float[] a = corner(m, i, 0);
                float[] b = corner(m, i, 1);
                float[] d = corner(m, i, 3);
                area += len(b[0] - a[0], b[1] - a[1], b[2] - a[2]) * len(d[0] - a[0], d[1] - a[1], d[2] - a[2]);
                upTo[i] = area;
            }
            float[] p = f.pivot(0);
            float[] at = new float[POINTS * 6];
            float reach = 0;
            for (int k = 0; k < POINTS && quads > 0; k++) {
                int i = java.util.Arrays.binarySearch(upTo, (k + 0.5f) / POINTS * area);
                i = Math.min(quads - 1, i < 0 ? -i - 1 : i);
                float[] a = corner(m, i, 0);
                float[] b = corner(m, i, 1);
                float[] d = corner(m, i, 3);
                float s = Sculpt.hash(k, 1, 0);
                float t = Sculpt.hash(k, 2, 0);
                for (int c = 0; c < 3; c++) {
                    at[k * 6 + c] = a[c] + (b[c] - a[c]) * s + (d[c] - a[c]) * t - p[c];
                }
                int face = v[i * 8] >>> 24;
                at[k * 6 + 3 + face / 2] = face % 2 == 0 ? 1 : -1;
                reach = Math.max(reach, len(at[k * 6], at[k * 6 + 1], at[k * 6 + 2]));
            }
            return new Skin(at, Math.clamp((float) Math.sqrt(area / SMALL), 1, 3), reach);
        }

        private static float[] corner(Figure.Mesh m, int quad, int nr) {
            int c = m.vertices()[quad * 8 + nr * 2];
            return new float[]{m.originX() + (c & 255) * m.cube(), m.originY() + (c >> 8 & 255) * m.cube(), m.originZ() + (c >> 16 & 255) * m.cube()};
        }
    }

    private static final int POINTS = 1024;
    /** How much outside a small thing has, in square units. */
    private static final float SMALL = 300;
    private static final float[] UP = {0, 1, 0};
    private final java.util.Map<Figure, Skin> skins = new java.util.IdentityHashMap<>();
    private final float[] from = new float[6];

    private void drift(Stage stage, int colour, double time, int salt, Figure shape, Affine a, float[] up, float[] seen, float open, float least) {
        boolean in = colour == BLUE;
        double life = in ? 2.4 : 2.8;
        Skin skin = skins.computeIfAbsent(shape, Skin::of);
        // The commonest has few, a legendary one many; and what is big has as many on each bit of it as what is small, but for the legendary, that has enough.
        // In a slot everything is about as big as everything else, and so are the cubes; they stay by their own thing.
        boolean slot = seen != null;
        float grown = slot ? Math.min(1.7f, skin.grown) : skin.grown;
        int shown = Math.round((in ? CUBES : Math.min(CUBES, 11 + colour * 4)) * (colour == Rarity.LEGENDARY.ordinal() ? grown : grown * grown));
        float u = Math.max(len(a.ax, a.ay, a.az), Math.max(len(a.bx, a.by, a.bz), len(a.cx, a.cy, a.cz)));
        float cube = slot ? 1.25f * Look.UNIT * least * SIZE[colour] : Math.max(u, Look.UNIT * least) * SIZE[colour] * (0.6f + 0.4f * grown);
        float far = slot ? 0.9f * Look.UNIT * least : (0.6f + 0.4f * grown) * u;
        for (int first = 0; first < shown; first += CUBES) {
            for (int k = 0; k < CUBES; k++) {
                int i = first + k;
                if (i >= shown) {
                    at[k].stand(a.x, a.y, a.z, 0, 0);
                    continue;
                }
                double turn = time / life + i * 0.6180339;
                int n = (int) Math.floor(turn);
                float f = (float) (turn - n);
                outside(skin, a, up, seen, i, n, salt);
                float out = (in ? 7.5f * (1 - f) : 0.8f + 2.6f * f) * far;
                float rise = (in ? 1.5f * (1 - f) : 7 * f) * far;
                at[k].stand(from[0] + from[3] * out + up[0] * rise, from[1] + from[4] * out + up[1] * rise, from[2] + from[5] * out + up[2] * rise,
                        Sculpt.hash(i, n, salt + 7) * 6.2832f + f, cube * (float) Math.sin(Math.PI * f));
            }
            stage.add(DUST, COLOURS[colour], 0, at, open, a.x, a.y, a.z, skin.reach * u + 10 * far);
        }
    }

    /** Finds one place on it, and which way is out there: neither under it nor on a far side that nobody sees, if there is another. */
    private void outside(Skin skin, Affine a, float[] up, float[] seen, int i, int n, int salt) {
        for (int tries = 0; tries < 5; tries++) {
            int o = Math.min(POINTS - 1, (int) (Sculpt.hash(i, n, salt + 3 + tries * 11) * POINTS)) * 6;
            float[] p = skin.at;
            float nx = a.ax * p[o + 3] + a.bx * p[o + 4] + a.cx * p[o + 5];
            float ny = a.ay * p[o + 3] + a.by * p[o + 4] + a.cy * p[o + 5];
            float nz = a.az * p[o + 3] + a.bz * p[o + 4] + a.cz * p[o + 5];
            float len = Math.max(1e-6f, len(nx, ny, nz));
            from[0] = a.x + a.ax * p[o] + a.bx * p[o + 1] + a.cx * p[o + 2];
            from[1] = a.y + a.ay * p[o] + a.by * p[o + 1] + a.cy * p[o + 2];
            from[2] = a.z + a.az * p[o] + a.bz * p[o + 1] + a.cz * p[o + 2];
            from[3] = nx / len;
            from[4] = ny / len;
            from[5] = nz / len;
            boolean under = from[3] * up[0] + from[4] * up[1] + from[5] * up[2] < -0.5f;
            boolean behind = seen != null && from[3] * seen[0] + from[4] * seen[1] + from[5] * seen[2] < -0.1f;
            if (!under && !behind) {
                return;
            }
        }
    }
}
