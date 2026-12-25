package com.example.abyss.world.gen.throat;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The Throat: the breath squeezed through a tube {@value #RADIUS} blocks in radius and 1.5 km
 * tall. Ages of wind have polished its walls smooth ({@code WINDSTONE}), and its cross-section
 * is a slightly flattened circle that turns slowly with depth, as if wrung.
 * <ul>
 *   <li><b>Hollows</b>: shallow scoops in the wall, 4–9 wide and 2–4 deep with a flat floor,
 *       in about a third of the cells of a grid round the wall: the only shelter, and not
 *       much of it.</li>
 *   <li><b>Caves</b>: {@value #CAVES} down its length, the only real shelter. Each opens in one
 *       of the two ends of the flattened circle, where the wall bends away from the wind, under a
 *       crack that shows where it is: a landing, a passage that turns, and a room with grit
 *       drifted up its walls ({@link #caves}).</li>
 *   <li><b>Nets</b> ({@link Weave}): spun by animals across the tube to catch falling scraps, about one every
 *       200 blocks: spokes and a spiral of {@code SILK} sagging in the middle, kept, left to rot or half made, built of
 *       quarter-block cubes ({@code FINE} blocks): spokes two cubes thick, the spiral one. They can
 *       be climbed.</li>
 * </ul>
 * At its top and bottom the tube is exactly round, so it meets the gardens' foot and the Cloud
 * Floor's ceiling. Distant terrain leaves out hollows, and nets past {@value #NET_MAX_STRIDE}-block voxels.
 */
public final class ThroatGenerator extends GridGenerator {

    public static final int TOP = Layer.THE_THROAT.getYStart();
    public static final int BOTTOM = Layer.THE_THROAT.getYEnd();
    public static final float RADIUS = 60f;

    /** Hollow cells: around the wall, and their height. */
    private static final int HOLLOW_AROUND = 40;
    private static final int HOLLOW_CELL_Y = 12;
    /** Net cells up the tube. */
    private static final int NET_CELL = 190;

    /** The caves, and how far apart they are down the tube. */
    static final int CAVES = 5;
    private static final int CAVE_SPACING = 270;
    /** How far into the rock a cave goes, and how far over its floor its crack does. */
    private static final float CAVE_DEPTH = 36f;
    private static final int CRACK_TOP = 26;

    /**
     * A cave.
     *
     * @param floor the lowest open block's height
     * @param angle the direction from the axis to its mouth
     * @param wall  how far from the axis its mouth is
     * @param bend  which way the passage turns: −1 or 1
     */
    public record Cave(int floor, float angle, float wall, int bend) {
        /** World x of a point {@code in} blocks past the wall and {@code side} blocks along it. */
        public float x(float in, float side) {
            return (float) (Math.cos(angle) * (wall + in) - Math.sin(angle) * side);
        }

        public float z(float in, float side) {
            return (float) (Math.sin(angle) * (wall + in) + Math.cos(angle) * side);
        }

        /** The middle of the room, along the wall. */
        public float roomSide() {
            return 7f * bend;
        }
    }

    /** How far past the wall the middle of a cave's room is. */
    public static final float ROOM_IN = 25f;

    private final int seed;
    private final FastNoiseLite polish;
    private final Cave[] caves = new Cave[CAVES];
    /** The cave the current row goes through, or null. */
    private Cave cave;
    private final java.util.List<Weave> weaves;
    /** The net the current row goes through, or null. */
    private Weave weave;

    /** How flat the tube's cross-section is, away from its ends. */
    private static final float FLAT = 0.14f;

    /** The current row's flattening (0 round), its angle, and the net in it (or -1). */
    private float flat;
    private float flatAngle;

    public ThroatGenerator(long seed) {
        this.seed = (int) (seed ^ 0x7417L);
        polish = noise(seed ^ 0x7418L, 1f / 45f, 2);
        weaves = weaves(this.seed);
        for (int i = 0; i < CAVES; i++) {
            int h = mix(this.seed, 0xCA7E, i);
            int floor = TOP - 170 - i * CAVE_SPACING - (int) (90 * unit(h, 0));
            float angle = wrapAngle(flatAngle(floor) + (unit(h, 10) < 0.5f ? 0f : (float) Math.PI));
            caves[i] = new Cave(floor, angle, RADIUS * (1f + FLAT * shaping(floor)), unit(h, 20) < 0.5f ? -1 : 1);
        }
    }

    /** The caves, from the top down. */
    public java.util.List<Cave> caves() {
        return java.util.List.of(caves);
    }

    /** The hollows in the wall, from the top down: for each its direction, the height of its floor, half its width, and how deep it goes. */
    public java.util.List<float[]> hollows() {
        java.util.List<float[]> out = new java.util.ArrayList<>();
        float cellAngle = (float) (2 * Math.PI) / HOLLOW_AROUND;
        for (int j = Math.floorDiv(TOP - 60, HOLLOW_CELL_Y); j > Math.floorDiv(BOTTOM + 60, HOLLOW_CELL_Y); j--) {
            for (int i = 0; i < HOLLOW_AROUND; i++) {
                int h = mix(seed, i, j);
                if (unit(h, 0) < 0.33f) {
                    float w = 2f + 2.5f * unit(mix(h, 1), 0);
                    out.add(new float[]{(float) (-Math.PI + (i + 0.2f + 0.6f * unit(h, 10)) * cellAngle), (j + 0.3f + 0.4f * unit(h, 20)) * HOLLOW_CELL_Y - 0.45f * 0.8f * w, w,
                            2f + 2f * unit(mix(h, 1), 10)});
                }
            }
        }
        return out;
    }

    /**
     * The nets across the tube, from the top down. Whoever spins them lives on one of them for years: about half have an older one near by that they have left, which
     * hangs in rags, and some have only just moved and are still at the new one.
     */
    public java.util.List<Weave> nets() {
        return weaves;
    }

    private java.util.List<Weave> weaves(int seed) {
        java.util.List<Weave> out = new java.util.ArrayList<>();
        for (int j = Math.floorDiv(TOP, NET_CELL); j >= Math.floorDiv(BOTTOM, NET_CELL); j--) {
            int h = mix(seed, 0x4E7, j);
            float y = (j + 0.2f + 0.6f * unit(h, 10)) * NET_CELL;
            int h2 = mix(h, 2);
            if (unit(h, 0) >= 0.66f || y > TOP - 40 || y < BOTTOM + 40) {
                continue;
            }
            float roll = unit(h2, 0);
            boolean moves = roll < 0.34f; // it is at a new one still
            Weave home = new Weave(h2, y, 3f + 5f * unit(h, 20), moves ? 0 : 0.12f + 0.16f * unit(h2, 10), moves ? 0.25f + 0.4f * unit(h2, 20) : 1, true);
            float off = (unit(mix(h, 3), 0) < 0.5f ? -1 : 1) * (44f + 26f * unit(mix(h, 3), 10));
            boolean left = roll < 0.62f && y + off < TOP - 40 && y + off > BOTTOM + 40;
            Weave old = left ? new Weave(mix(h, 4), y + off, 4f + 6f * unit(mix(h, 3), 20), 0.5f + 0.32f * unit(mix(h, 5), 0), 1, false) : null;
            if (off > 0 && left) {
                out.add(old);
            }
            out.add(home);
            if (off < 0 && left) {
                out.add(old);
            }
        }
        return java.util.List.copyOf(out);
    }

    /** How far from the axis the wall is in a direction at some height, about. */
    public static float wallAt(int y, float angle) {
        return RADIUS * (1f + FLAT * shaping(y) * (float) Math.cos(2f * (angle - flatAngle(y))));
    }

    private static float flatAngle(int y) {
        return y / 380f + 0.8f * (float) Math.sin(y / 910f);
    }

    /** The tube's mean radius: the same all the way down. */
    public static float meanRadius(int y) {
        return RADIUS;
    }

    /** How much the cross-section may differ from a circle at height y: none at the ends. */
    private static float shaping(int y) {
        return smoothstep(TOP, TOP - 60, y) * smoothstep(BOTTOM, BOTTOM + 60, y);
    }

    @Override
    protected void row(int y, int stride) {
        float s = shaping(y);
        flat = FLAT * s;
        flatAngle = flatAngle(y);
        cave = null;
        for (Cave c : caves) {
            if (y >= c.floor && y <= c.floor + CRACK_TOP) {
                cave = c;
            }
        }
        weave = null;
        for (Weave w : weaves) {
            if (y >= w.lowest() - stride && y <= w.highest() + stride) {
                weave = w;
            }
        }
    }

    /** The wall's distance from the axis in the direction at {@code angle}, before polish. */
    private float wall(float angle) {
        return RADIUS * (1f + flat * (float) Math.cos(2f * (angle - flatAngle)));
    }

    @Override
    protected VoxelType block(int col, int x, int y, int z, int stride) {
        float r = colR[col];
        if (r < RADIUS * 0.8f) {
            return net(x, y, z, stride);
        }
        if (cave != null) {
            VoxelType inside = inCave(cave, x + 0.5f, y, z + 0.5f);
            if (inside != null) {
                return inside;
            }
        }
        if (r > RADIUS * 1.25f + 12f) {
            return VoxelType.WINDSTONE;
        }
        float into = r - wall(colAngle[col]) - 3.5f * shaping(y) * polish.GetNoise(x, y * 0.6f, z);
        if (into < 0f) {
            return net(x, y, z, stride);
        }
        if (stride == 1 && into < 5f && hollow(colAngle[col], y, into)) {
            return VoxelType.AIR;
        }
        return VoxelType.WINDSTONE;
    }

    /** The cave's air, or the grit lying in it, at a block; null where the rock is whole. */
    private VoxelType inCave(Cave c, float x, int y, float z) {
        float in = (float) (x * Math.cos(c.angle) + z * Math.sin(c.angle)) - c.wall;
        float side = (float) (z * Math.cos(c.angle) - x * Math.sin(c.angle));
        if (in < -8f || in > CAVE_DEPTH || Math.abs(side) > 20f) {
            return null;
        }
        float up = y - c.floor;
        float rough = 1.1f * polish.GetNoise(x * 5f, y * 5f, z * 5f);
        // The landing: scooped out of the wall, wide enough to catch hold of.
        float a = in / 7f;
        float b = side / (6f + rough);
        float h = up / 6.5f;
        boolean open = a * a + b * b + h * h < 1f;
        // The crack over it, narrowing upwards: what shows from out in the tube.
        open |= in < 3.5f + rough && Math.abs(side - 1.5f * (float) Math.sin(up * 0.35f)) < 1.6f * (1f - up / CRACK_TOP);
        // The passage: narrower towards its top, turning out of the wind's way.
        if (in > 3f && in < 22f) {
            float t = clamp01((in - 4f) / 15f);
            float middle = c.roomSide() * t * t * (3f - 2f * t);
            open |= up < 6f + rough && Math.abs(side - middle) < 2.3f + 0.6f * rough - 0.24f * up;
        }
        // The room.
        float rl = (in - ROOM_IN) / (9.5f + rough);
        float rs = (side - c.roomSide()) / (8.5f + rough);
        float across = rl * rl + rs * rs;
        float ceiling = up / (7.5f + rough);
        open |= across + ceiling * ceiling < 1f;
        if (!open) {
            return null;
        }
        // Grit the wind carried in, drifted up against the walls on the side away from the passage.
        float drift = 4f * smoothstep(0.35f, 1f, across) * clamp01(0.5f + rl) + rough * 0.5f - 0.5f;
        return in > ROOM_IN - 8f && up < drift ? VoxelType.RUBBLE : VoxelType.AIR;
    }

    /** Whether a hollow has scooped out the wall's rock {@code into} blocks behind its face. */
    private boolean hollow(float angle, int y, float into) {
        float cellAngle = (float) (2 * Math.PI) / HOLLOW_AROUND;
        int ai = (int) Math.floor((angle + Math.PI) / cellAngle);
        int yi = Math.floorDiv(y, HOLLOW_CELL_Y);
        for (int dj = -1; dj <= 1; dj++) {
            for (int di = -1; di <= 1; di++) {
                int i = Math.floorMod(ai + di, HOLLOW_AROUND);
                int j = yi + dj;
                int h = mix(seed, i, j);
                if (unit(h, 0) >= 0.33f) {
                    continue;
                }
                float a0 = (float) (-Math.PI + (i + 0.2f + 0.6f * unit(h, 10)) * cellAngle);
                float y0 = (j + 0.3f + 0.4f * unit(h, 20)) * HOLLOW_CELL_Y;
                float w = 2f + 2.5f * unit(mix(h, 1), 0);
                float d = 2f + 2f * unit(mix(h, 1), 10);
                float l = wrapAngle(angle - a0) * RADIUS / w;
                float v = (y - y0) / (w * 0.8f);
                if (v < -0.45f) {
                    continue; // flat floor
                }
                float q = into / d;
                if (l * l + v * v + q * q < 1f) {
                    return true;
                }
            }
        }
        return false;
    }

    /** How far a block's centre can be from a strand passing through it. */
    private static final float BLOCK_SLACK = 0.87f;
    /** Largest distant voxels nets are drawn in; past that a strand is well under a pixel wide. */
    private static final int NET_MAX_STRIDE = 4;

    /**
     * Block (x, y, z) in the open tube: {@code FINE} where a net's strand passes through it,
     * else air. Its cubes come from {@link #fineCube}. The same in distant voxels, or the net would be
     * a lattice of voxels several times as thick as its strands.
     */
    private VoxelType net(int x, int y, int z, int stride) {
        if (stride > NET_MAX_STRIDE || weave == null) {
            return VoxelType.AIR;
        }
        float middle = stride == 1 ? 0.5f : 0f; // a distant sample is its voxel's middle already
        return weave.strand(x + middle, y + middle, z + middle, BLOCK_SLACK * stride) ? VoxelType.FINE : VoxelType.AIR;
    }

    @Override
    protected VoxelType fineCube(int col, float x, float y, float z, int stride) {
        // Cubes half a block wide catch the strand if it passes near their middle, so it doesn't break up.
        return weave != null && weave.strand(x, y, z, stride == 1 ? 0f : SLACK_PER_STRIDE * stride) ? VoxelType.SILK : VoxelType.AIR;
    }

    private static final float SLACK_PER_STRIDE = 0.06f;
}
