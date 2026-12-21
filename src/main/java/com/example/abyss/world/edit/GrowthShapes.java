package com.example.abyss.world.edit;

import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.FineBlocks.CUBE;
import static com.example.abyss.world.voxel.FineBlocks.N;

/**
 * What young growth looks like: a block's 64 small cubes, worked out from where the block is and
 * which sides hold it up, so the same growth comes out every time.
 * <p>
 * Plants and crusts follow smooth noise over the whole world and limbs cross from block to block at
 * points fixed by the face they cross, so neighbours that grew at different times still join up.
 */
final class GrowthShapes {

    /** How young growth fills a hole. */
    enum Kind {
        /** Moss creeping over what is solid, leaves in clumps, a hanging vine here and there. */
        STRANDS,
        /** A layer settling on whatever is solid: grit, salt. */
        CRUST,
        /** Crystals standing out of whatever is solid. */
        SHARDS
    }

    /** Sides in the order of {@code Regrowth.SIDES}: +x −x +y −y +z −z. */
    static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private GrowthShapes() {
    }

    /**
     * Growth in block (x, y, z).
     *
     * @param held  bit per side: something there to hold on to
     * @param roof  whether there is something not far above for a vine to hang from
     * @param thick the later of the two stages
     */
    static byte[] growth(Habit habit, int x, int y, int z, int held, boolean roof, boolean thick) {
        return switch (habit.shape()) {
            case STRANDS -> strands(habit, x, y, z, held, roof, thick);
            case CRUST -> crust(habit.tendril(), x, y, z, held, thick);
            case SHARDS -> shards(habit.tendril(), x, y, z, held, thick);
        };
    }

    /**
     * A mat of moss over whatever is solid, thicker and thinner in patches, with bushes of leaves
     * standing out of it and vines hanging here and there under a roof. All of it follows smooth noise over the
     * world's small cubes, not chance cube by cube, so it runs on from block to block in clumps with
     * bare ground between them.
     */
    private static byte[] strands(Habit habit, int x, int y, int z, int held, boolean roof, boolean thick) {
        byte[] cubes = new byte[FineBlocks.CUBES];
        byte moss = (habit.stain() == null ? habit.leaf() : habit.stain()).id();
        boolean vine = roof && Regrowth.chance(x, 0, z, 23) < (thick ? 0.3 : 0.18);
        int vx = 1 + (int) (2 * Regrowth.chance(x, 0, z, 24));
        int vz = 1 + (int) (2 * Regrowth.chance(x, 0, z, 25));
        for (int i = 0; i < cubes.length; i++) {
            int cx = 4 * x + (i & 3);
            int cy = 4 * y + (i >> 4);
            int cz = 4 * z + (i >> 2 & 3);
            // Mostly the same all the way up, so a bush stands on the ground it grew from.
            double bush = 0.72 * noise(cx / 6.0, 0, cz / 6.0, 50) + 0.28 * noise(cx / 3.0, cy / 3.0, cz / 3.0, 51);
            double mat = (thick ? 1.2 : -0.6) + 3.2 * noise(cx / 7.0, cy / 7.0, cz / 7.0, 52);
            if (bush > (thick ? 0.50 : 0.64)) {
                cubes[i] = habit.leaf().id();
            } else if (depthFromHeld(i, held) < mat) {
                cubes[i] = moss;
            } else if (vine) {
                // A stem that wanders as it goes, a leaf beside it now and then.
                int sway = (int) (3 * noise(x * 3.7, cy / 5.0, z * 3.7, 53)) - 1;
                int off = Math.abs((i & 3) - vx - sway) + Math.abs((i >> 2 & 3) - vz);
                if (off == 0) {
                    cubes[i] = habit.tendril().id();
                } else if (off == 1 && noise(cx / 1.5, cy / 2.0, cz / 1.5, 54) > 0.66) {
                    cubes[i] = habit.leaf().id();
                }
            }
        }
        return cubes;
    }

    /** Smooth noise, 0..1. */
    private static double noise(double x, double y, double z, int step) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int iz = (int) Math.floor(z);
        double fx = smooth(x - ix);
        double fy = smooth(y - iy);
        double fz = smooth(z - iz);
        double sum = 0;
        for (int c = 0; c < 8; c++) {
            int ox = c & 1;
            int oy = c >> 1 & 1;
            int oz = c >> 2;
            sum += Regrowth.chance(ix + ox, iy + oy, iz + oz, step) * (ox == 1 ? fx : 1 - fx) * (oy == 1 ? fy : 1 - fy)
                    * (oz == 1 ? fz : 1 - fz);
        }
        return sum;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    /** Round limbs from the middle of the block out through each side in {@code links}. */
    static byte[] limb(VoxelType type, int x, int y, int z, int links, float radius) {
        byte[] cubes = new byte[FineBlocks.CUBES];
        float mx = 0.3f + 0.4f * (float) Regrowth.chance(x, y, z, 20);
        float my = 0.3f + 0.4f * (float) Regrowth.chance(x, y, z, 21);
        float mz = 0.3f + 0.4f * (float) Regrowth.chance(x, y, z, 22);
        for (int s = 0; s < 6; s++) {
            if ((links & 1 << s) == 0) {
                continue;
            }
            float u = 0.2f + 0.6f * (float) faceChance(x, y, z, s, 1);
            float v = 0.2f + 0.6f * (float) faceChance(x, y, z, s, 2);
            float end = s % 2 == 0 ? 1f : 0f;
            float ex = s / 2 == 0 ? end : u;
            float ey = s / 2 == 1 ? end : s / 2 == 0 ? v : u;
            float ez = s / 2 == 2 ? end : v;
            // Stepping along it marks at least the cubes it passes through, however thin it is.
            for (int k = 0; k <= 8; k++) {
                float t = k / 8f;
                ball(cubes, type, mx + (ex - mx) * t, my + (ey - my) * t, mz + (ez - mz) * t, radius);
            }
        }
        return cubes;
    }

    private static void ball(byte[] cubes, VoxelType type, float cx, float cy, float cz, float r) {
        for (int i = 0; i < cubes.length; i++) {
            float dx = ((i & 3) + 0.5f) * CUBE - cx;
            float dz = ((i >> 2 & 3) + 0.5f) * CUBE - cz;
            float dy = ((i >> 4) + 0.5f) * CUBE - cy;
            if (dx * dx + dy * dy + dz * dz < r * r) {
                cubes[i] = type.id();
            }
        }
        cubes[FineBlocks.sub(cell(cx), cell(cy), cell(cz))] = type.id();
    }

    private static int cell(float v) {
        return Math.clamp((int) (v * N), 0, N - 1);
    }

    private static byte[] crust(VoxelType type, int x, int y, int z, int held, boolean thick) {
        byte[] cubes = new byte[FineBlocks.CUBES];
        int on = held == 0 ? 0b1000 : held;
        for (int i = 0; i < cubes.length; i++) {
            // Drifted deeper in some places than others.
            double deep = (thick ? 1.4 : -0.3) + 2.6 * noise((4 * x + (i & 3)) / 6.0, (4 * y + (i >> 4)) / 6.0,
                    (4 * z + (i >> 2 & 3)) / 6.0, 55);
            if (depthFromHeld(i, on) < deep) {
                cubes[i] = type.id();
            }
        }
        return cubes;
    }

    private static byte[] shards(VoxelType type, int x, int y, int z, int held, boolean thick) {
        byte[] cubes = new byte[FineBlocks.CUBES];
        int on = held == 0 ? 0b1000 : held;
        for (int s = 0; s < 6; s++) {
            if ((on & 1 << s) == 0) {
                continue;
            }
            for (int k = 0; k < (thick ? 4 : 2); k++) {
                int step = 300 + s * 40 + k * 5;
                float length = (thick ? 0.6f : 0.35f) + 0.4f * (float) Regrowth.chance(x, y, z, step);
                float u = 0.15f + 0.7f * (float) Regrowth.chance(x, y, z, step + 1);
                float v = 0.15f + 0.7f * (float) Regrowth.chance(x, y, z, step + 2);
                float lu = 0.5f * ((float) Regrowth.chance(x, y, z, step + 3) - 0.5f);
                float lv = 0.5f * ((float) Regrowth.chance(x, y, z, step + 4) - 0.5f);
                for (int i = 0; i <= 8; i++) {
                    float t = i / 8f;
                    float out = s % 2 == 0 ? 1 - length * t : length * t;
                    float a = u + lu * t;
                    float b = v + lv * t;
                    ball(cubes, type, s / 2 == 0 ? out : a, s / 2 == 1 ? out : s / 2 == 0 ? a : b,
                            s / 2 == 2 ? out : b, 0.2f * (1 - t));
                }
            }
        }
        return cubes;
    }

    /** A limpet: a low ridged cone of shell sitting on the given side. */
    static byte[] limpet(int x, int y, int z, int side) {
        byte[] cubes = new byte[FineBlocks.CUBES];
        float size = 0.8f + 0.3f * (float) Regrowth.chance(x, y, z, 30);
        for (int i = 0; i < cubes.length; i++) {
            float[] c = {((i & 3) + 0.5f) * CUBE, ((i >> 4) + 0.5f) * CUBE, ((i >> 2 & 3) + 0.5f) * CUBE};
            int axis = side / 2;
            float up = side % 2 == 0 ? 1 - c[axis] : c[axis];
            float a = c[(axis + 1) % 3] - 0.5f;
            float b = c[(axis + 2) % 3] - 0.5f;
            if (Math.sqrt(a * a + b * b) < size * (0.62f - 0.62f * up)) {
                boolean ridge = Regrowth.chance(x, y, z, 400 + i) < 0.2;
                cubes[i] = (ridge ? VoxelType.WINDSTONE : VoxelType.SHELL).id();
            }
        }
        return cubes;
    }

    /** Cubes between cube {@code i} and the nearest side in {@code held}: 0 touching it, 4 if none. */
    private static int depthFromHeld(int i, int held) {
        int sx = i & 3;
        int sz = i >> 2 & 3;
        int sy = i >> 4;
        int[] depth = {3 - sx, sx, 3 - sy, sy, 3 - sz, sz};
        int best = 4;
        for (int s = 0; s < 6; s++) {
            if ((held & 1 << s) != 0) {
                best = Math.min(best, depth[s]);
            }
        }
        return best;
    }

    /** 0 to 1 for a face of a block, the same seen from either side of it. */
    private static double faceChance(int x, int y, int z, int side, int step) {
        int axis = side / 2;
        boolean low = side % 2 == 1;
        return Regrowth.chance(low && axis == 0 ? x - 1 : x, low && axis == 1 ? y - 1 : y, low && axis == 2 ? z - 1 : z,
                40 + axis * 3 + step);
    }
}
