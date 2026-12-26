package com.example.abyss.world.water;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.model.FineModel;
import com.example.abyss.world.gen.FineShapes;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * What the forest's fallen wood looks like that floats on Oceania's sea ({@link Rafts}): limbs snapped off, trunks, now and then a whole tree with its roots and the soil in
 * them, and some that have soaked up so much that they stand upright in the water with only their broken tip out of it. All of it fell long ago. Some still has its bark,
 * most has gone silver and bare, some is overgrown with moss, mushrooms and seedlings; and where the water wets it, it is dark and slimy.
 * <p>
 * There are {@value #SHAPES} shapes, the same for every world. Each is a few dozen tapered rods filled with quarter-block cubes. The cubes that are drawn
 * ({@link Shape#pieces}, {@link Shape#far}) and the heights that are stood on ({@link Shape#top}) come from the same filling, so feet rest on what one sees.
 * <p>
 * A shape lies along x, the middle of its trunk at (0, 0, 0), y up.
 */
public final class Drift {

    public enum Kind {LIMB, TRUNK, TREE, UPRIGHT}

    /** Cubes in a block. */
    static final int Q = 4;
    static final int LIMBS = 7;
    static final int TRUNKS = 6;
    static final int TREES = 3;
    static final int UPRIGHTS = 2;
    public static final int SHAPES = LIMBS + TRUNKS + TREES + UPRIGHTS;
    /** Blocks of its length in one model near by. */
    private static final int PIECE = 40;
    /** Steeper than this, in blocks up for each along, nobody stands on it. */
    private static final float STEEP = 1.15f;
    static final short NONE = Short.MIN_VALUE;

    /** What a rod is of: the wood itself, where it broke, a root. */
    private static final int WOOD = 0;
    private static final int BROKEN = 1;
    private static final int ROOT = 2;

    /** A tapered length of wood. */
    record Rod(float x0, float y0, float z0, float r0, float x1, float y1, float z1, float r1, int part, boolean trunk) {
    }

    /** What grows on it, or is still caught in its roots: a ball, or the upper half of one. */
    private record Growth(float x, float y, float z, float r, float squash, VoxelType type, boolean half) {
    }

    /** A model of a part of a shape, and which of its cubes is the first, counted from the shape's middle. */
    public record Piece(FineModel model, int x, int y, int z) {
    }

    private static final Shape[] ALL = new Shape[SHAPES];

    static {
        for (int i = 0; i < SHAPES; i++) {
            ALL[i] = new Shape(i);
        }
    }

    private Drift() {
    }

    public static Shape shape(int nr) {
        return ALL[nr];
    }

    /** One of them. */
    public static final class Shape {

        public final int nr;
        public final Kind kind;
        /** How long its trunk is, how thick about, and how far anything of it reaches to its side and along it from its middle. */
        public final float length;
        public final float radius;
        public final float beam;
        public final float reach;
        /** How high its trunk's axis floats over the water: below 0, for it is full of it. */
        public final float sits;
        final int age;
        final List<Rod> rods = new ArrayList<>();
        private final List<Growth> grows = new ArrayList<>();
        // The first cube and how many there are, whole blocks.
        private final int x0;
        private final int y0;
        private final int z0;
        private final int nx;
        private final int ny;
        private final int nz;
        private volatile short[] tops;
        private List<Piece> pieces;
        private Piece far;

        private Shape(int nr) {
            this.nr = nr;
            SplittableRandom d = new SplittableRandom(0xD21F7L * 31 + nr);
            kind = nr < LIMBS ? Kind.LIMB : nr < LIMBS + TRUNKS ? Kind.TRUNK : nr < LIMBS + TRUNKS + TREES ? Kind.TREE : Kind.UPRIGHT;
            age = kind == Kind.UPRIGHT ? 1 : nr % 3;
            switch (kind) {
                case LIMB -> {
                    length = 26 + 34 * (nr + 0.5f) / LIMBS;
                    radius = 1.5f + 1.2f * (float) d.nextDouble();
                    sits = -0.12f * radius;
                    lies(d, radius * 1.25f, radius * 0.45f, 0.10f, 6);
                    limbs(d, 2 + d.nextInt(3), -0.15f, 0.42f, 5, 9, 0.42f, 1);
                    splinters(d, -length / 2, -1, radius * 1.2f, 2.6f);
                    splinters(d, length / 2, 1, radius * 0.42f, 1.4f);
                }
                case TRUNK -> {
                    length = 62 + 60 * (nr - LIMBS + 0.5f) / TRUNKS;
                    radius = 2.7f + 2.1f * (float) d.nextDouble();
                    sits = -0.2f * radius;
                    lies(d, radius * 1.18f, radius * 0.78f, 0.045f, 6);
                    limbs(d, 2 + d.nextInt(4), -0.2f, 0.46f, 2, 7, 0.3f, 0);
                    splinters(d, -length / 2, -1, radius * 1.15f, 6);
                    splinters(d, length / 2, 1, radius * 0.76f, 4);
                }
                case TREE -> {
                    length = 112 + 44 * (nr - LIMBS - TRUNKS + 0.5f) / TREES;
                    radius = 3.3f + 0.9f * (float) d.nextDouble();
                    sits = -0.1f * radius;
                    lies(d, radius * 1.35f, radius * 0.42f, 0.05f, 8);
                    limbs(d, 9 + d.nextInt(4), 0.02f, 0.49f, 8, 17, 0.36f, 2);
                    splinters(d, length / 2, 1, radius * 0.4f, 2);
                    roots(d);
                }
                default -> {
                    length = 6;
                    radius = 2.1f + 0.8f * (nr - LIMBS - TRUNKS - TREES);
                    sits = 0;
                    float lean = 3 + 3 * (float) d.nextDouble();
                    rods.add(new Rod(-lean, -40, 1, radius * 1.3f, 0, 2.5f, 0, radius, WOOD, true));
                    for (int i = 0; i < 11; i++) {
                        double a = i * 2 * Math.PI / 11;
                        float up = 2.5f + (float) (d.nextDouble() * d.nextDouble()) * 6 + (i < 4 ? 2 : 0);
                        float x = (float) Math.cos(a) * radius * 0.72f;
                        float z = (float) Math.sin(a) * radius * 0.72f;
                        rods.add(new Rod(x, 1, z, 0.75f, x * 1.05f, up + 1, z * 1.05f, 0.2f, BROKEN, false));
                    }
                }
            }
            grows(d);
            float loX = 1e9f;
            float loY = 1e9f;
            float loZ = 1e9f;
            float hiX = -1e9f;
            float hiY = -1e9f;
            float hiZ = -1e9f;
            for (Rod r : rods) {
                float m = Math.max(r.r0, r.r1) * 1.08f;
                loX = Math.min(loX, Math.min(r.x0, r.x1) - m);
                loY = Math.min(loY, Math.min(r.y0, r.y1) - m);
                loZ = Math.min(loZ, Math.min(r.z0, r.z1) - m);
                hiX = Math.max(hiX, Math.max(r.x0, r.x1) + m);
                hiY = Math.max(hiY, Math.max(r.y0, r.y1) + m);
                hiZ = Math.max(hiZ, Math.max(r.z0, r.z1) + m);
            }
            beam = Math.max(-loZ, hiZ);
            reach = Math.max(-loX, hiX);
            for (Growth g : grows) {
                loX = Math.min(loX, g.x - g.r);
                loY = Math.min(loY, g.y - g.r);
                loZ = Math.min(loZ, g.z - g.r);
                hiX = Math.max(hiX, g.x + g.r);
                hiY = Math.max(hiY, g.y + g.r);
                hiZ = Math.max(hiZ, g.z + g.r);
            }
            x0 = (int) Math.floor(loX) * Q;
            y0 = (int) Math.floor(loY) * Q;
            z0 = (int) Math.floor(loZ) * Q;
            nx = (int) Math.ceil(hiX) * Q - x0;
            ny = (int) Math.ceil(hiY) * Q - y0;
            nz = (int) Math.ceil(hiZ) * Q - z0;
        }

        // ------------------------------------------------------------------ how it grew, and broke

        /** The trunk: bent a little, and it floats with its bend lying flat. */
        private void lies(SplittableRandom d, float thick, float thin, float bends, int parts) {
            float bow = bends * length * (0.4f + 0.6f * (float) d.nextDouble()) * (d.nextBoolean() ? 1 : -1);
            float kink = 0.25f * bow * (float) (d.nextDouble() * 2 - 1);
            float[] p = null;
            for (int i = 0; i <= parts; i++) {
                float t = 2f * i / parts - 1;
                float r = thick + (thin - thick) * (float) Math.pow(0.5f + 0.5f * t, 0.85);
                float[] q = {t * length / 2, -0.12f * Math.abs(bow) * t * t, bow * t * t + kink * (float) Math.sin(3.1f * t), r};
                if (p != null) {
                    rods.add(new Rod(p[0], p[1], p[2], p[3], q[0], q[1], q[2], q[3], WOOD, true));
                }
                p = q;
            }
        }

        /** Where the trunk is at a part of its length, -0.5 to 0.5, and how thick. */
        private float[] on(float part) {
            float x = part * length;
            for (Rod r : rods) {
                if (r.trunk && x >= r.x0 - 1e-3f && x <= r.x1 + 1e-3f) {
                    float t = (x - r.x0) / (r.x1 - r.x0);
                    return new float[]{x, r.y0 + (r.y1 - r.y0) * t, r.z0 + (r.z1 - r.z0) * t, r.r0 + (r.r1 - r.r0) * t};
                }
            }
            throw new IllegalStateException();
        }

        /** What is left of its limbs: snapped off short, or bent and forked further out. */
        private void limbs(SplittableRandom d, int many, float from, float to, float shortest, float longest, float thick, int forks) {
            double turn = d.nextDouble() * 6.28;
            for (int i = 0; i < many; i++) {
                float[] at = on(from + (to - from) * (i + (float) d.nextDouble()) / many);
                turn += 2.4 + 0.6 * d.nextDouble();
                double out = 0.5 + 0.6 * d.nextDouble(); // from the trunk's own direction
                float dx = (float) Math.cos(out);
                float dy = (float) (Math.sin(out) * Math.cos(turn)) * 0.8f;
                float dz = (float) (Math.sin(out) * Math.sin(turn));
                float long_ = shortest + (longest - shortest) * (float) (d.nextDouble() * (0.4 + 0.6 * d.nextDouble()));
                grow(d, at[0], at[1], at[2], dx, dy, dz, long_, at[3] * thick * (0.8f + 0.5f * (float) d.nextDouble()), forks);
            }
        }

        private void grow(SplittableRandom d, float x, float y, float z, float dx, float dy, float dz, float long_, float r, int forks) {
            int parts = Math.max(2, Math.round(long_ / 4));
            for (int k = 0; k < parts; k++) {
                float step = long_ / parts;
                float a = r * (1 - 0.6f * k / parts);
                float b = r * (1 - 0.6f * (k + 1) / parts);
                float nx = x + dx * step;
                float ny = y + dy * step;
                float nz = z + dz * step;
                rods.add(new Rod(x, y, z, a, nx, ny, nz, b, WOOD, false));
                if (forks > 0 && k > 0 && b > 0.28f && d.nextDouble() < 0.7) {
                    grow(d, nx, ny, nz, dx + 0.9f * (float) (d.nextDouble() - 0.5), dy + 1.1f * (float) (d.nextDouble() - 0.5), dz + 1.1f * (float) (d.nextDouble() - 0.5),
                            long_ * (0.3f + 0.25f * (float) d.nextDouble()), b * 0.7f, forks - 1);
                }
                x = nx;
                y = ny;
                z = nz;
                dx += 0.45f * (float) (d.nextDouble() - 0.5);
                dy += 0.45f * (float) (d.nextDouble() - 0.5) + 0.04f;
                dz += 0.45f * (float) (d.nextDouble() - 0.5);
                float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                dx /= l;
                dy /= l;
                dz /= l;
            }
            if (r > 0.6f) { // it didn't break clean
                for (int k = 0; k < 3; k++) {
                    float l = 0.6f + 1.3f * (float) d.nextDouble();
                    float s = r * 0.22f;
                    float ox = s * (float) (d.nextDouble() * 2 - 1);
                    float oy = s * (float) (d.nextDouble() * 2 - 1);
                    float oz = s * (float) (d.nextDouble() * 2 - 1);
                    rods.add(new Rod(x + ox, y + oy, z + oz, r * 0.22f, x + ox + dx * l, y + oy + dy * l, z + oz + dz * l, 0.1f, BROKEN, false));
                }
            }
        }

        /** A broken end: it held longest on one side, so there the splinters are long. */
        private void splinters(SplittableRandom d, float x, int way, float r, float longest) {
            float[] at = on(x / length);
            int many = Math.clamp(Math.round(r * 6), 5, 26);
            double held = d.nextDouble() * 6.28;
            for (int i = 0; i < many; i++) {
                double a = i * 2 * Math.PI / many + 0.3 * d.nextDouble();
                float in = r * (0.3f + 0.55f * (float) Math.sqrt(d.nextDouble()));
                float y = at[1] + (float) Math.cos(a) * in;
                float z = at[2] + (float) Math.sin(a) * in;
                double most = 0.25 + 0.75 * Math.pow(0.5 + 0.5 * Math.cos(a - held), 2);
                float l = longest * (float) (most * (0.35 + 0.65 * d.nextDouble()));
                float s = Math.min(0.24f * r, 0.75f) * (0.7f + 0.6f * (float) d.nextDouble());
                rods.add(new Rod(at[0] - way * 1.5f, y, z, s, at[0] + way * l, y + 0.3f * (float) (d.nextDouble() - 0.5), z + 0.3f * (float) (d.nextDouble() - 0.5), s * 0.3f, BROKEN, false));
            }
        }

        /** Its root plate, as it came out of the ground up there. */
        private void roots(SplittableRandom d) {
            float[] at = on(-0.5f);
            int many = 17;
            for (int i = 0; i < many; i++) {
                double a = (i + 0.7 * d.nextDouble()) * 2 * Math.PI / many;
                float long_ = 6 + 8 * (float) d.nextDouble();
                float r = at[3] * (0.24f + 0.2f * (float) d.nextDouble());
                float x = at[0] + 1.5f;
                float y = at[1];
                float z = at[2];
                float back = 0.15f + 0.45f * (float) d.nextDouble();
                int parts = 5;
                for (int k = 0; k < parts; k++) {
                    float step = long_ / parts;
                    float wide = (float) Math.cos(back);
                    float nx = x - (float) Math.sin(back) * step;
                    float ny = y + (float) Math.cos(a) * wide * step;
                    float nz = z + (float) Math.sin(a) * wide * step;
                    rods.add(new Rod(x, y, z, r * (1 - 0.8f * k / parts), nx, ny, nz, r * (1 - 0.8f * (k + 1) / parts), ROOT, false));
                    x = nx;
                    y = ny;
                    z = nz;
                    a += 0.7 * (d.nextDouble() - 0.5);
                    back += 0.5f * (float) (d.nextDouble() - 0.45);
                }
            }
            for (int i = 0; i < 16; i++) { // the soil, and a few stones they still hold
                double a = d.nextDouble() * 6.28;
                float out = 1.5f + 6 * (float) d.nextDouble();
                grows.add(new Growth(at[0] - 0.5f - 1.6f * (float) d.nextDouble(), at[1] + out * (float) Math.cos(a), at[2] + out * (float) Math.sin(a),
                        0.9f + 1.5f * (float) d.nextDouble(), 0.9f, i % 5 == 4 ? VoxelType.STONE : i % 3 == 2 ? VoxelType.MOSS : VoxelType.DIRT, false));
            }
        }

        /** Mushrooms, shelves of fungus and seedlings, on what is old enough. */
        private void grows(SplittableRandom d) {
            if (kind == Kind.UPRIGHT || age == 0) {
                return;
            }
            int clumps = age == 2 ? 3 + (int) (length / 26) : 1 + (int) (length / 50);
            for (int c = 0; c < clumps; c++) {
                float[] at = on((float) (d.nextDouble() - 0.5) * 0.84f);
                int side = d.nextBoolean() ? 1 : -1; // beside the ridge: along that one walks
                int what = d.nextInt(age == 2 ? 3 : 2);
                for (int k = 0; k < 3 + d.nextInt(4); k++) {
                    float x = at[0] + 3 * (float) (d.nextDouble() - 0.5);
                    if (what == 0) {
                        double a = side * (1.15 + 0.35 * d.nextDouble()); // from straight up
                        float r = 0.5f + 0.7f * (float) d.nextDouble();
                        grows.add(new Growth(x + k * 0.8f, at[1] + at[3] * (float) Math.cos(a), at[2] + at[3] * (float) Math.sin(a), r, 0.35f, VoxelType.FUNGUS, false));
                        continue;
                    }
                    double a = side * (0.42 + 0.4 * d.nextDouble());
                    float y = at[1] + at[3] * (float) Math.cos(a) - 0.2f;
                    float z = at[2] + at[3] * (float) Math.sin(a);
                    float tall = what == 1 ? 0.5f + 0.9f * (float) d.nextDouble() : 0.9f + 1.6f * (float) d.nextDouble();
                    for (float h = 0; h < tall; h += 0.25f) {
                        grows.add(new Growth(x, y + h, z, 0.18f, 1, what == 1 ? VoxelType.STEM : VoxelType.WOOD, false));
                    }
                    if (what == 1) {
                        grows.add(new Growth(x, y + tall, z, 0.35f + 0.45f * (float) d.nextDouble(), 0.7f, nr % 2 == 0 ? VoxelType.MUSHROOM : VoxelType.CAP, true));
                    } else {
                        grows.add(new Growth(x, y + tall, z, 0.4f + 0.3f * (float) d.nextDouble(), 0.8f, VoxelType.LEAVES, false));
                    }
                }
            }
        }

        // ------------------------------------------------------------------ its cubes

        private int index(int x, int y, int z) {
            return (z * nx + x) * ny + y;
        }

        /** Every cube of its wood, columns one after another; what grows on it only if asked for. */
        private byte[] cubes(boolean grown) {
            byte[] out = new byte[nx * ny * nz];
            FastNoiseLite grain = GridGenerator.noise(0x6A1 + nr, 1f, 1);
            FastNoiseLite patch = GridGenerator.noise(0x6A2 + nr, 1f, 2);
            for (Rod r : rods) {
                float m = Math.max(r.r0, r.r1) * 1.08f;
                int[] lo = {cube(Math.min(r.x0, r.x1) - m) - x0, cube(Math.min(r.y0, r.y1) - m) - y0, cube(Math.min(r.z0, r.z1) - m) - z0};
                int[] hi = {cube(Math.max(r.x0, r.x1) + m) - x0, cube(Math.max(r.y0, r.y1) + m) - y0, cube(Math.max(r.z0, r.z1) + m) - z0};
                for (int z = Math.max(0, lo[2]); z <= Math.min(nz - 1, hi[2]); z++) {
                    for (int x = Math.max(0, lo[0]); x <= Math.min(nx - 1, hi[0]); x++) {
                        for (int y = Math.max(0, lo[1]); y <= Math.min(ny - 1, hi[1]); y++) {
                            int i = index(x, y, z);
                            if (out[i] != 0) {
                                continue;
                            }
                            float px = (x + x0 + 0.5f) / Q;
                            float py = (y + y0 + 0.5f) / Q;
                            float pz = (z + z0 + 0.5f) / Q;
                            float d = FineShapes.rod(px, py, pz, r.x0, r.y0, r.z0, r.r0, r.x1, r.y1, r.z1, r.r1);
                            if (d > 0.06f * r.r0 || r.trunk && d > 0.06f * r.r0 * grain.GetNoise(px / 9, py / 1.4f, pz / 1.4f) || !r.trunk && d > 0) {
                                continue;
                            }
                            out[i] = made(r, d, px, py, pz, grain, patch).id();
                        }
                    }
                }
            }
            if (grown) {
                for (Growth g : grows) {
                    for (int z = Math.max(0, cube(g.z - g.r) - z0); z <= Math.min(nz - 1, cube(g.z + g.r) - z0); z++) {
                        for (int x = Math.max(0, cube(g.x - g.r) - x0); x <= Math.min(nx - 1, cube(g.x + g.r) - x0); x++) {
                            for (int y = Math.max(0, cube(g.y - g.r) - y0); y <= Math.min(ny - 1, cube(g.y + g.r) - y0); y++) {
                                float py = (y + y0 + 0.5f) / Q;
                                int i = index(x, y, z);
                                if (out[i] == 0 && (!g.half || py > g.y - 0.2f)
                                        && FineShapes.ellipsoid((x + x0 + 0.5f) / Q, py, (z + z0 + 0.5f) / Q, g.x, g.y, g.z, g.r, g.squash) < 0) {
                                    out[i] = g.type.id();
                                }
                            }
                        }
                    }
                }
            }
            return out;
        }

        private static int cube(float v) {
            return (int) Math.floor(v * Q);
        }

        /** What the wood is like there: how old it is, whether it is wet, and where it broke. */
        private VoxelType made(Rod r, float d, float x, float y, float z, FastNoiseLite grain, FastNoiseLite patch) {
            float n = patch.GetNoise(x / 11, y / 5, z / 5);
            float g = grain.GetNoise(x / 6 + 40, y / 0.8f, z / 0.8f);
            float over = y + sits; // over the water, as it lies there
            if (over < 0.45f + 0.35f * n) {
                return over > -0.3f && n > 0.05f ? VoxelType.MOSS : VoxelType.TIMBER;
            }
            if (r.part == BROKEN) {
                return g > 0.2f ? VoxelType.WOOD : VoxelType.ROTWOOD;
            }
            if (r.part == ROOT) {
                return n > 0.1f ? VoxelType.BARK : VoxelType.DEADWOOD;
            }
            boolean top = y > (r.y0 + r.y1) / 2 + 0.4f * Math.max(r.r0, r.r1);
            return switch (age) {
                case 0 -> n + 0.4f * g > -0.12f ? VoxelType.BARK : VoxelType.DEADWOOD;
                case 1 -> n + 0.5f * g > 0.42f ? VoxelType.ROTWOOD : VoxelType.DEADWOOD;
                default -> top && n + 0.3f * g > -0.18f ? VoxelType.MOSS : n + 0.4f * g > 0.2f ? VoxelType.BARK : VoxelType.DEADWOOD;
            };
        }

        // ------------------------------------------------------------------ standing on it

        /**
         * The top of its cubes in the column of cubes that (x, z) is in, in cubes from its axis, or {@link #NONE} where there is nothing to stand on: nothing at all, a
         * flank too steep, a twig. Where a limb goes over the trunk it is the trunk's.
         */
        short top(double x, double z) {
            int i = (int) Math.floor(x * Q) - x0;
            int k = (int) Math.floor(z * Q) - z0;
            return i < 0 || k < 0 || i >= nx || k >= nz ? NONE : tops()[k * nx + i];
        }

        private short[] tops() {
            short[] t = tops;
            if (t == null) {
                synchronized (this) {
                    t = tops;
                    if (t == null) {
                        tops = t = heights(cubes(false));
                    }
                }
            }
            return t;
        }

        private short[] heights(byte[] cubes) {
            short[] all = new short[nx * nz];
            int water = (int) Math.floor((-sits - 0.5f) * Q) - y0;
            for (int z = 0; z < nz; z++) {
                for (int x = 0; x < nx; x++) {
                    short best = NONE;
                    int run = 0;
                    for (int y = 0; y <= ny; y++) {
                        if (y < ny && cubes[index(x, y, z)] != 0) {
                            run++;
                            continue;
                        }
                        if (run >= 2) {
                            best = (short) (y + y0);
                            if (y >= water) {
                                break;
                            }
                        }
                        run = 0;
                    }
                    all[z * nx + x] = best;
                }
            }
            short[] out = new short[nx * nz];
            for (int z = 0; z < nz; z++) {
                for (int x = 0; x < nx; x++) {
                    short h = all[z * nx + x];
                    out[z * nx + x] = h != NONE && level(all, x, z, 1, 0) && level(all, x, z, 0, 1) ? h : NONE;
                }
            }
            return out;
        }

        /** Whether it is level enough there in one direction. */
        private boolean level(short[] all, int x, int z, int dx, int dz) {
            int a = near(all, x, z, dx, dz);
            int b = near(all, x, z, -dx, -dz);
            return a != NONE && b != NONE && Math.abs(a - b) <= STEEP * 4;
        }

        /** The height two cubes on, or one if it ends there. */
        private int near(short[] all, int x, int z, int dx, int dz) {
            for (int far = 2; far > 0; far--) {
                int i = x + far * dx;
                int k = z + far * dz;
                if (i >= 0 && k >= 0 && i < nx && k < nz && all[k * nx + i] != NONE) {
                    return all[k * nx + i] + (far == 1 ? (all[k * nx + i] - all[z * nx + x]) : 0);
                }
            }
            return NONE;
        }

        /** Whether somebody can walk along its middle from one place to another with nothing in the way. */
        public boolean clear(float from, float to) {
            short was = NONE;
            for (float x = from; x <= to; x += 0.25f) {
                for (float z = -0.75f; z <= 0.75f; z += 0.25f) {
                    short h = top(x, z);
                    if (h == NONE || z == 0 && was != NONE && Math.abs(h - was) > 2) {
                        return false;
                    }
                    was = z == 0 ? h : was;
                }
                float head = (float) was / Q;
                for (Rod r : rods) {
                    if (!r.trunk && Math.max(r.y0, r.y1) > head + 0.1f && Math.min(r.x0, r.x1) < x + 1.5f && Math.max(r.x0, r.x1) > x - 1.5f && Math.min(r.z0, r.z1) < 1.6f && Math.max(r.z0, r.z1) > -1.6f) {
                        return false;
                    }
                }
                for (Growth g : grows) {
                    if (Math.abs(g.x - x) < g.r + 0.8f && Math.abs(g.z) < g.r + 0.6f && g.y > head) {
                        return false;
                    }
                }
            }
            return true;
        }

        // ------------------------------------------------------------------ drawing it

        /** Its models for near by, in quarter cubes. */
        public synchronized List<Piece> pieces() {
            if (pieces == null) {
                build();
            }
            return pieces;
        }

        /** The one for further off, in blocks. */
        public synchronized Piece far() {
            if (far == null) {
                build();
            }
            return far;
        }

        private void build() {
            byte[] cubes = cubes(true);
            List<Piece> out = new ArrayList<>();
            for (int from = 0; from < nx; from += PIECE * Q) {
                int wide = Math.min(PIECE * Q, nx - from);
                FineModel.Builder b = FineModel.builderInCubes("driftwood", wide, ny, nz);
                for (int z = 0; z < nz; z++) {
                    for (int x = 0; x < wide; x++) {
                        for (int y = 0; y < ny; ) {
                            byte c = cubes[index(from + x, y, z)];
                            int to = y + 1;
                            while (to < ny && cubes[index(from + x, to, z)] == c) {
                                to++;
                            }
                            if (c != 0) {
                                b.box(x, y, z, x + 1, to, z + 1, VoxelType.byId(c & 255));
                            }
                            y = to;
                        }
                    }
                }
                FineModel model = b.build();
                model.mesh();
                out.add(new Piece(model, x0 + from, y0, z0));
            }
            FineModel.Builder b = FineModel.builderInCubes("driftwood far", nx / Q, ny / Q, nz / Q);
            int[] count = new int[256];
            for (int z = 0; z < nz / Q; z++) {
                for (int x = 0; x < nx / Q; x++) {
                    for (int y = 0; y < ny / Q; y++) {
                        java.util.Arrays.fill(count, 0);
                        int all = 0;
                        int most = 0;
                        for (int k = 0; k < Q * Q * Q; k++) {
                            int c = cubes[index(x * Q + k % Q, y * Q + k / Q % Q, z * Q + k / Q / Q)] & 255;
                            if (c != 0) {
                                all++;
                                count[c]++;
                                most = most == 0 || count[c] > count[most] ? c : most;
                            }
                        }
                        if (all >= 20) {
                            b.box(x, y, z, x + 1, y + 1, z + 1, VoxelType.byId(most));
                        }
                    }
                }
            }
            FineModel model = b.build();
            model.mesh();
            far = new Piece(model, x0 / Q, y0 / Q, z0 / Q);
            pieces = List.copyOf(out);
        }
    }
}
