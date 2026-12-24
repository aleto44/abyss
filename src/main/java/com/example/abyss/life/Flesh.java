package com.example.abyss.life;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.disc;
import static com.example.abyss.life.Sculpt.rod;

/**
 * What blows have done to a body, whoever's it is: cuts and holes where they were made, pieces that are gone, and the flat stumps where they were. It is drawn
 * over the figure, which itself stays as it is; so any figure can be cut anywhere.
 */
public final class Flesh {

    static final int RED = 0x8f1d22, RED2 = 0x6e1318, DARK = 0x4a0c12, BONE = 0xe6dac2;
    /** As many cuts as show on somebody. */
    private static final int MOST = 14;

    /** How large the cubes of a cut are: half as large as those of a body, or it would be a slab. */
    private static final float FINE = Look.CUBE / 2;

    private static final Figure GASH = gash();
    private static final Figure HOLE = hole();
    private static final Figure STUMP = stump();
    private static final Figure PEG = peg(14.6f);
    private static final Figure LONG_PEG = peg(26.6f);
    /** Half how wide a stump is as it was made. */
    static final float WIDE = 2.75f;
    private static final Affine[] ONE = {new Affine()};

    /** On which piece and where, as the figure was made; along what it runs, and which way out is; and how large. */
    private record Mark(Figure figure, int joint, float x, float y, float z, float[] along, float[] out, float size, int[] colours) {
    }

    private final List<Mark> marks = new ArrayList<>();
    private final BitSet gone = new BitSet();
    /** How bad each part is, by whatever number its owner gives it: 0 for fine, 1 hurt, 2 useless, 3 gone. */
    private final int[] levels = new int[16];
    /** Whether there is any cut to be seen. */
    public boolean marked() {
        return !marks.isEmpty();
    }

    /** Whether they stand on a wooden leg where one is gone, because life goes on. */
    public boolean pegs;
    private final List<Mark> legs = new ArrayList<>();

    public int level(int part) {
        return levels[part];
    }

    public void level(int part, int to) {
        levels[part] = Math.max(levels[part], to);
    }

    public boolean gone(int joint) {
        return gone.get(joint);
    }

    /** Nothing is wrong with them any more. */
    public void heal() {
        marks.clear();
        gone.clear();
        legs.clear();
        java.util.Arrays.fill(levels, 0);
        pegs = false;
    }

    /** Leaves a cut or a hole where a blow met them. {@code at}: how that piece stands; {@code fresh}: 1 for the living, 0 for the long dead. */
    public void mark(Cut c, Affine at, boolean light, float fresh) {
        Touch.Spot s = c.spot;
        float[] out = turned(at, -c.lx, -c.ly, -c.lz);
        float[] along = turned(at, c.mx, c.my, c.mz);
        if (marks.size() >= MOST) {
            marks.removeFirst();
        }
        marks.add(new Mark(c.stab ? HOLE : GASH, s.joint(), s.x(), s.y(), s.z(), along, out, c.heavy ? 1.25f : light ? 0.7f : 1, colours(c.stab ? HOLE : GASH, fresh)));
    }

    /**
     * Pieces are gone from now on, and what is left ends flat.
     *
     * @param on   the piece that stays, and where on it the cut is
     * @param wide half how thick it is there
     * @param away the way from the stump to what is gone, on the figure as it was made
     */
    public void sever(int[] pieces, int on, float[] at, float wide, float[] away, boolean leg, float fresh) {
        for (int j : pieces) {
            gone.set(j);
        }
        marks.removeIf(m -> gone.get(m.joint) || m.joint == on && m.along == null && Math.abs(m.x - at[0]) + Math.abs(m.y - at[1]) + Math.abs(m.z - at[2]) < 0.1f);
        marks.add(new Mark(STUMP, on, at[0], at[1], at[2], null, away, wide / WIDE, colours(STUMP, fresh)));
        if (leg) {
            Figure peg = at[1] > 20 ? LONG_PEG : PEG;
            legs.removeIf(m -> m.x * at[0] > 0); // one to a side
            legs.add(new Mark(peg, on, at[0], at[1], at[2], null, away, 1, peg.colours()));
        }
    }

    /** Takes away what is gone from a figure that was just posed. */
    public void hide(Affine[] at) {
        for (int j = gone.nextSetBit(0); j >= 0; j = gone.nextSetBit(j + 1)) {
            at[j].hide();
        }
    }

    /** Puts the marks on it. {@code x, y, z}: where it is from the camera. */
    public void show(Stage stage, Figure f, Affine[] at, int lod, float open, float x, float y, float z) {
        if (lod > 1) {
            return;
        }
        for (Mark m : marks) {
            show(stage, f, at, m, lod, open, x, y, z);
        }
        if (pegs) {
            for (Mark m : legs) {
                show(stage, f, at, m, lod, open, x, y, z);
            }
        }
    }

    private static void show(Stage stage, Figure f, Affine[] at, Mark m, int lod, float open, float x, float y, float z) {
        float[] p = f.pivot(m.joint);
        Affine a = ONE[0].set(at[m.joint]).move(m.x - p[0], m.y - p[1], m.z - p[2]);
        if (m.along == null) {
            a.swing(0, 1, 0, m.out[0], m.out[1], m.out[2]);
        } else {
            turn(a, m.along, m.out);
        }
        a.scale(m.size);
        stage.add(m.figure, m.colours, lod, ONE, open, x, y, z, 1.5f);
    }

    /** Blood that has dried is brown, and there is less and less of it in the dead. */
    static int[] colours(Figure f, float fresh) {
        int[] c = f.colours();
        if (fresh >= 1) {
            return c;
        }
        int[] out = new int[c.length];
        for (int i = 0; i < c.length; i++) {
            int r = c[i] >> 16 & 255;
            int g = c[i] >> 8 & 255;
            int b = c[i] & 255;
            boolean bone = g > 150;
            float k = bone ? 0 : 1 - fresh;
            out[i] = c[i] & 0xFF000000 | Math.round(r + (r * 0.62f - r) * k) << 16 | Math.round(g + (r * 0.24f - g) * k) << 8 | Math.round(b + (r * 0.2f - b) * k);
        }
        return out;
    }

    /** What a cut end looks like, for what came off as well. */
    static Figure end() {
        return STUMP;
    }

    /** Turns something so that its x runs along one way and its z comes out another. */
    private static void turn(Affine a, float[] along, float[] out) {
        float dot = along[0] * out[0] + along[1] * out[1] + along[2] * out[2];
        float xx = along[0] - dot * out[0];
        float xy = along[1] - dot * out[1];
        float xz = along[2] - dot * out[2];
        float n = (float) Math.sqrt(xx * xx + xy * xy + xz * xz);
        if (n < 1e-3f) {
            xx = 1;
            xy = xz = 0;
            n = 1;
        }
        a.swing(0, 0, 1, out[0], out[1], out[2]);
        // Where that has put x, and how far round it has still to go.
        float h = 1 + out[2];
        float[] x0 = h < 1e-3f ? new float[]{-1, 0, 0} : new float[]{1 - out[0] * out[0] / h, -out[0] * out[1] / h, -out[0]};
        float[] y0 = {out[1] * x0[2] - out[2] * x0[1], out[2] * x0[0] - out[0] * x0[2], out[0] * x0[1] - out[1] * x0[0]};
        float c = (xx * x0[0] + xy * x0[1] + xz * x0[2]) / n;
        float s = (xx * y0[0] + xy * y0[1] + xz * y0[2]) / n;
        a.roll((float) Math.atan2(s, c));
    }

    /** A way in the world, of length one, in a piece's own space. */
    static float[] turned(Affine a, float x, float y, float z) {
        float[] v = {a.ax * x + a.ay * y + a.az * z, a.bx * x + a.by * y + a.bz * z, a.cx * x + a.cy * y + a.cz * z};
        float n = Math.max(1e-6f, (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]));
        v[0] /= n;
        v[1] /= n;
        v[2] /= n;
        return v;
    }

    // ------------------------------------------------------------------ what they look like

    /** A thin line that goes in, and follows what is round: its ends run out under the skin. */
    private static Figure gash() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(new Sculpt.Form((x, y, z) -> Math.max(Math.abs(y) - 0.42f * (1 - x * x / 17), z - 0.2f + x * x * 0.045f), -4.1f, -0.6f, -1.5f, 4.1f, 0.6f, 0.3f),
                (x, y, z) -> Math.abs(y) < 0.2f && Math.abs(x) < 2.6f ? DARK : Sculpt.noise(x * 2, y * 2, z) > 0.55f ? RED2 : RED);
        // It has run down a little, in two places.
        q.put(box(-1.2f, -1.9f, -1, -0.9f, -0.2f, 0.12f), RED2);
        q.put(box(0.7f, -1.2f, -1, 1, -0.2f, 0.14f), RED2);
        return q.finish(FINE);
    }

    private static Figure hole() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(box(-0.9f, -0.9f, -1.5f, 0.9f, 0.9f, 0.18f).where((x, y, z) -> x * x * 2.2f + y * y < 0.7f), (x, y, z) -> x * x * 2.2f + y * y < 0.25f ? DARK : RED);
        q.put(box(-0.16f, -2.5f, -1, 0.16f, -0.6f, 0.12f), RED2);
        return q.finish(FINE);
    }

    /** Flat, a unit wide to each side, with the bone in the middle; it faces up. */
    private static Figure stump() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(disc(0, 0, 2.75f, -1.1f, 0.7f), (x, y, z) -> x * x + z * z < 0.95f ? BONE : Sculpt.noise(x * 0.9f, y, z * 0.9f) > 0.52f ? RED : RED2);
        return q.finish(Look.CUBE);
    }

    private static Figure peg(float tall) {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(disc(0, 0, 3, -2.6f, 1.6f), (x, y, z) -> Math.floorMod((int) Math.floor(y * 1.2f), 3) == 0 ? 0xbdb198 : 0xd9cfb8);
        q.put(rod(0, 1, 0, 0, tall, 0, 1.6f, 1.1f), Look.WOOD);
        return q.finish(Look.CUBE);
    }
}
