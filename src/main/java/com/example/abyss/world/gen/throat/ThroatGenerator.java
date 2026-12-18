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
 *   <li><b>Nets</b>: spun by animals across the tube to catch falling scraps, about one every
 *       200 blocks: spokes and rings of {@code SILK} sagging in the middle, some torn, built of
 *       quarter-block cubes ({@code FINE} blocks): spokes two cubes thick, rings one. They can
 *       be climbed.</li>
 * </ul>
 * At its top and bottom the tube is exactly round, so it meets the gardens' foot and the Cloud
 * Floor's ceiling. Distant terrain leaves out hollows and nets.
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

    private final int seed;
    private final FastNoiseLite polish;

    /** The current row's flattening (0 round), its angle, and the net in it (or -1). */
    private float flat;
    private float flatAngle;

    public ThroatGenerator(long seed) {
        this.seed = (int) (seed ^ 0x7417L);
        polish = noise(seed ^ 0x7418L, 1f / 45f, 2);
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
        flat = 0.14f * s;
        flatAngle = y / 380f + 0.8f * (float) Math.sin(y / 910f);
    }

    /** The wall's distance from the axis in the direction at {@code angle}, before polish. */
    private float wall(float angle) {
        return RADIUS * (1f + flat * (float) Math.cos(2f * (angle - flatAngle)));
    }

    @Override
    protected VoxelType block(int col, int x, int y, int z, int stride) {
        float r = colR[col];
        if (r < RADIUS * 0.8f) {
            return stride == 1 ? net(col, x, y, z) : VoxelType.AIR;
        }
        if (r > RADIUS * 1.25f + 12f) {
            return VoxelType.WINDSTONE;
        }
        float into = r - wall(colAngle[col]) - 3.5f * shaping(y) * polish.GetNoise(x, y * 0.6f, z);
        if (into < 0f) {
            return stride == 1 ? net(col, x, y, z) : VoxelType.AIR;
        }
        if (stride == 1 && into < 5f && hollow(colAngle[col], y, into)) {
            return VoxelType.AIR;
        }
        return VoxelType.WINDSTONE;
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

    /** Radius of a net's spokes and of its rings, in blocks. */
    private static final float SPOKE = 0.26f;
    private static final float RING = 0.18f;
    /** How far a block's centre can be from a strand passing through it. */
    private static final float BLOCK_SLACK = 0.87f;

    /**
     * Block (x, y, z) in the open tube: {@code FINE} where a net's strand passes through it,
     * else air. Its cubes come from {@link #fineCube}.
     */
    private VoxelType net(int col, int x, int y, int z) {
        return strand(x + 0.5f, y + 0.5f, z + 0.5f, BLOCK_SLACK) ? VoxelType.FINE : VoxelType.AIR;
    }

    @Override
    protected VoxelType fineCube(int col, float x, float y, float z) {
        return strand(x, y, z, 0f) ? VoxelType.SILK : VoxelType.AIR;
    }

    /**
     * Whether (x, y, z) is within {@code slack} of a strand of a net: spokes and rings of silk,
     * a quarter to half a block thick, sagging in the middle.
     */
    private boolean strand(float x, float y, float z, float slack) {
        int j = Math.floorDiv((int) Math.floor(y) + 12, NET_CELL);
        int h = mix(seed, 0x4E7, j);
        if (unit(h, 0) >= 0.6f) {
            return false;
        }
        float y0 = (j + 0.2f + 0.6f * unit(h, 10)) * NET_CELL;
        if (y0 > TOP - 30 || y0 < BOTTOM + 30) {
            return false;
        }
        float r = (float) Math.sqrt(x * x + z * z);
        float sag = 3f + 6f * unit(h, 20);
        float edge = RADIUS * (1f + flat) + 2f;
        if (r > edge + slack) {
            return false;
        }
        float ny = y0 - sag * (1f - (r / RADIUS) * (r / RADIUS));
        float dy = y - ny;
        if (Math.abs(dy) > SPOKE + slack) {
            return false;
        }
        float angle = (float) Math.atan2(z, x);
        int h2 = mix(h, 2);
        // A torn sector.
        if (unit(h2, 0) < 0.4f && Math.abs(wrapAngle(angle - unit(h2, 10) * 6.28f)) < 0.5f + unit(h2, 20)) {
            return false;
        }
        int spokes = 9 + (h2 >>> 28);
        float spacing = 7f + 3f * unit(mix(h, 3), 0);
        float sector = (float) (2 * Math.PI) / spokes;
        float off = unit(mix(h, 3), 10) * sector;
        float da = wrapAngle(angle - off);
        da -= sector * Math.round(da / sector);
        float across = Math.abs(da) * Math.max(r, 1f);
        float spoke = SPOKE + slack;
        if (across * across + dy * dy < spoke * spoke) {
            return true;
        }
        float ring = r / spacing;
        float along = Math.abs(ring - Math.round(ring)) * spacing;
        float ringR = RING + slack;
        return r > 3f && along * along + dy * dy < ringR * ringR;
    }
}
