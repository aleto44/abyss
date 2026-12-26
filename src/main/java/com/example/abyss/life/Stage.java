package com.example.abyss.life;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * What is to be drawn of everything alive this frame: which figures stand where, and how their joints are turned. Filled
 * by whoever moves them and read by the renderer. Places are counted from the camera. Main thread only.
 */
public final class Stage {

    /** The most colours a figure may have. */
    public static final int COLOURS = 128;
    /** Floats of a joint's matrix: three rows of four. */
    public static final int JOINT_FLOATS = 12;

    /**
     * Up to how many blocks away the finest cubes are drawn, and the next. The finest are 1/48 block, about a pixel wide at the first of these (at a height of
     * 1440, the usual view) and the next ones at the second, so a change is hardly seen. The camera alone goes 12 blocks back from the player: with less, whatever is about them would
     * change while they turn the wheel.
     */
    public static final float FINE = 26, MIDDLE = 52;

    /** In which size of cubes to draw what is so many blocks away. */
    public static int lod(float away) {
        return away < FINE ? 0 : away < MIDDLE ? 1 : 2;
    }

    /** Those with the same mesh: for each its first joint, its row of colours, how open the sky is, and its size as seen for culling. */
    public static final class Batch {
        public final Figure figure;
        public final int lod;
        /** Whether they are fading: drawn with holes, which costs more. */
        public final boolean fades;
        /** Four a figure: first joint, colours, openness, how bright it is at the least; or, below 0, how far it has faded; or, from -2 to -3, how far it is made. */
        public float[] members = new float[64];
        public int count;
        /** Where each is from the camera, and how far it reaches: four a figure. */
        public float[] at = new float[64];

        Batch(Figure figure, int lod, boolean fades) {
            this.figure = figure;
            this.lod = lod;
            this.fades = fades;
        }
    }

    private final Map<Figure, Batch[]> batches = new IdentityHashMap<>();
    private final List<Batch> used = new ArrayList<>();
    private float[] joints = new float[JOINT_FLOATS * 256];
    private int jointCount;
    /** Rows of colours, by the array they came from: figures that look the same share one. */
    private final Map<int[], Integer> rows = new IdentityHashMap<>();
    private final List<int[]> palettes = new ArrayList<>();

    /** Tells whether any of a ball there, counted from the camera, or of its shadow can be in view. */
    public interface Sight {
        boolean sees(float x, float y, float z, float reach);
    }

    /** A figure that is about, in that size of cubes. */
    public record About(Figure figure, int lod) {
    }

    /** The sight of who sees everybody. */
    public static final Sight ALL = (x, y, z, reach) -> true;

    private Sight sight = ALL;
    private final Map<Figure, boolean[]> known = new IdentityHashMap<>();
    private final List<About> about = new ArrayList<>();

    private float least;
    private float faded;

    /** Whom to ask who can be in view of the camera as it is when they are added: until then, everybody. */
    public void watch(Sight sight) {
        this.sight = sight;
    }

    /**
     * Whether a figure there or its shadow can be in view. If not, there is no need to add it nor to work out how it stands; it is only noted
     * once that it is about, so that its mesh is there when it is seen.
     */
    public boolean sees(Figure figure, int lod, float x, float y, float z, float reach) {
        if (sight.sees(x, y, z, reach)) {
            return true;
        }
        boolean[] noted = known.computeIfAbsent(figure, f -> new boolean[Figure.LODS]);
        if (!noted[lod]) {
            noted[lod] = true;
            about.add(new About(figure, lod));
        }
        return false;
    }

    /** Those who were about without being seen, for the renderer to take off here one by one. */
    public List<About> about() {
        return about;
    }

    /** From here on what is put on is at least so bright, however dark it is there: for what is held out to be looked at. 0 for as it is. */
    public void light(float least) {
        this.least = least;
    }

    /** From here on what is put on is seen through by so much: 0 not at all, 1 altogether. Its shadow stays whole. */
    public void fade(float faded) {
        this.faded = faded;
    }

    /** From here on what is put on is only there so far as it is made, from the heart outwards, 0 to under 1 ({@code LifeRenderer}); 1 for whole. */
    public void made(float made) {
        faded = made >= 1 ? 0 : 2 + made;
    }

    /** Empties it for a new frame. */
    public void clear() {
        least = 0;
        faded = 0;
        for (Batch b : used) {
            b.count = 0;
        }
        used.clear();
        jointCount = 0;
    }

    /**
     * Adds a figure: one matrix per joint, which maps the space it was made in to blocks from the camera.
     *
     * @param x where it is from the camera, for telling whether it is in view, and how far it {@code reach}es
     */
    public void add(Figure figure, int[] colours, int lod, Affine[] at, float open, float x, float y, float z, float reach) {
        if (!sees(figure, lod, x, y, z, reach)) {
            return;
        }
        Batch[] mine = batches.computeIfAbsent(figure, f -> new Batch[Figure.LODS * 2]);
        int which = faded > 0 ? Figure.LODS + lod : lod;
        Batch b = mine[which] == null ? mine[which] = new Batch(figure, lod, faded > 0) : mine[which];
        if (b.count == 0) {
            used.add(b);
        }
        int i = b.count++ * 4;
        if (i + 4 > b.members.length) {
            b.members = java.util.Arrays.copyOf(b.members, b.members.length * 2);
            b.at = java.util.Arrays.copyOf(b.at, b.at.length * 2);
        }
        // Cloth that is bent has its nodes before the first joint, and says so by a half: see render/Movers.
        float[] nodes = figure.hangs() && at[Look.SKIRT] instanceof Cloth c && c.bent() ? c.nodes() : null;
        if (nodes != null) {
            if (joints.length < jointCount * JOINT_FLOATS + nodes.length) {
                joints = java.util.Arrays.copyOf(joints, Math.max(joints.length * 2, jointCount * JOINT_FLOATS + nodes.length));
            }
            System.arraycopy(nodes, 0, joints, jointCount * JOINT_FLOATS, nodes.length);
            jointCount += Cloth.NODES;
        }
        b.members[i] = jointCount + (nodes != null ? 0.5f : 0);
        b.members[i + 1] = rows.computeIfAbsent(colours, c -> {
            palettes.add(c);
            return palettes.size() - 1;
        });
        b.members[i + 2] = open;
        b.members[i + 3] = faded > 0 ? -faded : least;
        b.at[i] = x;
        b.at[i + 1] = y;
        b.at[i + 2] = z;
        b.at[i + 3] = reach;
        int n = figure.joints();
        if ((jointCount + n) * JOINT_FLOATS > joints.length) {
            joints = java.util.Arrays.copyOf(joints, Math.max(joints.length * 2, (jointCount + n) * JOINT_FLOATS));
        }
        for (int j = 0; j < n; j++) {
            Affine a = at[j];
            float[] p = figure.pivot(j);
            int o = (jointCount + j) * JOINT_FLOATS;
            joints[o] = a.ax;
            joints[o + 1] = a.bx;
            joints[o + 2] = a.cx;
            joints[o + 3] = a.x - a.ax * p[0] - a.bx * p[1] - a.cx * p[2];
            joints[o + 4] = a.ay;
            joints[o + 5] = a.by;
            joints[o + 6] = a.cy;
            joints[o + 7] = a.y - a.ay * p[0] - a.by * p[1] - a.cy * p[2];
            joints[o + 8] = a.az;
            joints[o + 9] = a.bz;
            joints[o + 10] = a.cz;
            joints[o + 11] = a.z - a.az * p[0] - a.bz * p[1] - a.cz * p[2];
        }
        jointCount += n;
    }

    /**
     * Makes everything put on since there were so many joints smaller, about a place from the camera, and tilts it with what it stands on.
     *
     * @param right which way is right there; level
     * @param up    which way is up there
     */
    public void shrink(int from, float x, float y, float z, float by, float[] right, float[] up) {
        // Upright it has its right the same, and faces level: a turn about that by as much as up is off from straight up.
        float cos = up[1];
        float sin = up[0] * right[2] - up[2] * right[0]; // along level, away from who looks
        float ax = right[2];
        float az = -right[0];
        for (int o = from * JOINT_FLOATS; o < jointCount * JOINT_FLOATS; o += JOINT_FLOATS) {
            joints[o + 3] -= x;
            joints[o + 7] -= y;
            joints[o + 11] -= z;
            for (int c = o; c < o + 4; c++) {
                float r = joints[c] * right[0] + joints[c + 8] * right[2];
                float a = joints[c] * ax + joints[c + 8] * az;
                float h = joints[c + 4];
                float a2 = (a * cos + h * sin) * by;
                joints[c] = r * by * right[0] + a2 * ax;
                joints[c + 4] = (h * cos - a * sin) * by;
                joints[c + 8] = r * by * right[2] + a2 * az;
            }
            joints[o + 3] += x;
            joints[o + 7] += y;
            joints[o + 11] += z;
        }
    }

    /** Makes everything put on since there were so many joints smaller and as much nearer to the camera: it looks the same, and no wall comes between. */
    public void nearer(int from, float by) {
        for (int o = from * JOINT_FLOATS; o < jointCount * JOINT_FLOATS; o++) {
            joints[o] *= by;
        }
    }

    public List<Batch> batches() {
        return used;
    }

    public float[] joints() {
        return joints;
    }

    public int jointCount() {
        return jointCount;
    }

    public List<int[]> palettes() {
        return palettes;
    }

    public int figures() {
        int n = 0;
        for (Batch b : used) {
            n += b.count;
        }
        return n;
    }
}
