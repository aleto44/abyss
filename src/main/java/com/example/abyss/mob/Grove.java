package com.example.abyss.mob;

import com.example.abyss.model.FineModel;
import com.example.abyss.render.ModelRenderer;
import com.example.abyss.world.gen.FineShapes;
import com.example.abyss.world.mesh.Plants;
import com.example.abyss.world.voxel.VoxelType;
import java.util.ArrayList;
import java.util.List;

/**
 * What grows on the Old One: turf laid over its back in the world's own blocks, a wood of the islands' trees, mushrooms and bushes under them, and the boats of those who
 * tried to have it for themselves. All of it stands in the animal's own directions, left of its middle and ahead of it, in blocks, and is drawn where the animal is.
 */
final class Grove {

    /** The turf's columns: from so far to the right to so far to the left, and from behind to ahead. */
    private static final int WIDE = 25;
    private static final int BACK = -92;
    private static final int FRONT = 100;
    private static final float SEA = SeaBodies.OLD_SEA;
    /** How far under the sea the lowest of the turf's drawing is. */
    private static final int BASE = (int) SEA - 5;
    private static final int PIECE = 48;

    private static final float[] TOP = new float[2 * WIDE * (FRONT - BACK)];
    /** What the foot treads on, by the number of its material. */
    private static final byte[] SKIN = new byte[TOP.length];

    static {
        for (int a = BACK; a < FRONT; a++) {
            for (int l = -WIDE; l < WIDE; l++) {
                int i = index(l, a);
                TOP[i] = Float.NaN;
                float y = SeaBodies.old(l + 0.5f, a + 0.5f);
                float rough = noise(l * 0.21f, a * 0.21f);
                if (Float.isNaN(y) || y + rough * 3.2f < SEA - 1) {
                    continue; // its own hide
                }
                // Out into the water it gets thinner, until there is nothing on the hide.
                TOP[i] = Math.round((y + (0.55f + 0.9f * rough) * Math.clamp((y - SEA + 3) / 3.5f, 0.25f, 1)) * 2) / 2f;
                double hole = Math.hypot(l + 0.5, a + 0.5 - 82);
                if (hole < 2.6) {
                    TOP[i] = Float.NaN;
                    continue;
                }
                boolean beach = y < SEA + 0.2f + rough * 2.6f || hole < 6 + rough * 5;
                VoxelType t = beach ? VoxelType.SAND : noise(l * 0.13f + 40, a * 0.13f) > 0.62f ? VoxelType.MOSS : VoxelType.GRASS;
                SKIN[i] = t.id();
            }
        }
    }

    private Grove() {
    }

    private static int index(int left, int ahead) {
        return (ahead - BACK) * 2 * WIDE + left + WIDE;
    }

    /** How high the turf is there, over the bottom of its drawing, or none where its hide is bare. */
    static float turf(double left, double ahead) {
        int l = (int) Math.floor(left);
        int a = (int) Math.floor(ahead);
        return l < -WIDE || l >= WIDE || a < BACK || a >= FRONT ? Float.NaN : TOP[index(l, a)];
    }

    private static float hash(int a, int b, int c) {
        int h = a * 0x27d4eb2d ^ b * 0x165667b1 ^ c * 0x5bd1e995;
        h ^= h >>> 15;
        h *= 0x2c1b3c6d;
        h ^= h >>> 12;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    private static float noise(float x, float z) {
        int i = (int) Math.floor(x);
        int k = (int) Math.floor(z);
        float u = x - i;
        float v = z - k;
        u = u * u * (3 - 2 * u);
        v = v * v * (3 - 2 * v);
        return (hash(i, k, 5) * (1 - u) + hash(i + 1, k, 5) * u) * (1 - v) + (hash(i, k + 1, 5) * (1 - u) + hash(i + 1, k + 1, 5) * u) * v;
    }

    /** A thing on its back: where, how it is turned (radians), how thick what stands in the way of somebody is there, and how high that goes. */
    record Stands(FineModel model, float left, float y, float ahead, float turned, float thick, float tall) {
    }

    /** A tuft or a flower. */
    record Tuft(float left, float y, float ahead, int kind, int dark, int seed) {
    }

    /** Where trees stand is asked for by whoever walks there, so it doesn't wait for their shapes. */
    private record Tree(int kind, float left, float y, float ahead, float turned) {
    }

    private static final int KINDS = 8;
    private static final float[] TRUNK = {6, 8, 9.5f, 11, 13, 7, 5, 10};
    private static final float[] CROWN = {2.6f, 3.2f, 3.8f, 4.3f, 5.1f, 3.4f, 2.3f, 3.4f};
    private static final float[] THICK = {0.36f, 0.42f, 0.5f, 0.62f, 0.84f, 0.42f, 0.33f, 0.46f};
    private static final List<Tree> TREES = trees();

    private static List<Tree> trees() {
        List<Tree> out = new ArrayList<>();
        for (int i = 0; i < 900 && out.size() < 60; i++) {
            float left = (hash(i, 1, 31) - 0.5f) * 40;
            float ahead = -58 + hash(i, 2, 31) * 128;
            float y = turf(left, ahead);
            if (Float.isNaN(y) || y < SEA + 1.4f || noise(left * 0.09f + 9, ahead * 0.09f) < 0.36f) {
                continue; // on the beach, or in a clearing
            }
            if (Math.hypot(left + 13, ahead + 8) < 8 || Math.hypot(left - 11, ahead - 34) < 8 || Math.hypot(left, ahead - 82) < 14) {
                continue;
            }
            // The large ones on top, where the soil is deepest.
            float deep = Math.clamp((y - SEA - 1.4f) / 4.5f, 0, 1);
            int kind = hash(i, 3, 31) < deep * 0.75f ? 2 + (int) (hash(i, 4, 31) * 3) : new int[]{0, 1, 5, 6, 7}[(int) (hash(i, 4, 31) * 5)];
            boolean room = true;
            for (Tree t : out) {
                room &= Math.hypot(t.left - left, t.ahead - ahead) > (CROWN[kind] + CROWN[t.kind]) * 0.66f;
            }
            if (room) {
                out.add(new Tree(kind, left, y, ahead, (int) (hash(i, 5, 31) * 4) * (float) Math.PI / 2 + (hash(i, 6, 31) - 0.5f) * 0.5f));
            }
        }
        return List.copyOf(out);
    }

    /** Whether a trunk is in the way of somebody who stands there: the way out of it, to the left and ahead. */
    static boolean trunk(double left, double y, double ahead, double halfWidth, double[] out) {
        for (Tree t : TREES) {
            double dx = left - t.left;
            double dz = ahead - t.ahead;
            double r = THICK[t.kind] + halfWidth;
            double d = Math.hypot(dx, dz);
            if (d < r && y < t.y + TRUNK[t.kind] && y > t.y - 2) {
                double by = (r - d) / Math.max(d, 1e-3);
                out[0] = d < 1e-3 ? r : dx * by;
                out[1] = d < 1e-3 ? 0 : dz * by;
                return true;
            }
        }
        return false;
    }

    /** The shapes, made the first time somebody asks for them ({@link Pit#shapes}). */
    private static final class Shapes {
        static final List<Stands> ALL = new ArrayList<>();
        static final List<Tuft> TUFTS = new ArrayList<>();

        static {
            for (int a = BACK; a < FRONT; a += PIECE) {
                ALL.add(new Stands(ground(a), 0, BASE, a + PIECE / 2f, 0, 0, 0));
            }
            FineModel[] trees = new FineModel[KINDS];
            for (int i = 0; i < KINDS; i++) {
                trees[i] = tree(i);
            }
            for (Tree t : TREES) {
                ALL.add(new Stands(trees[t.kind], t.left, t.y - 1, t.ahead, t.turned, THICK[t.kind], TRUNK[t.kind]));
            }
            under();
            FineModel wreck = boat(3);
            ALL.add(new Stands(wreck, -13, turf(-13, -8) - 1, -8, 0.3f, 0, 0));
            ALL.add(new Stands(boat(8), 11, turf(11, 34) - 1.2f, 34, -0.7f, 0, 0));
            for (int a = BACK; a < FRONT; a++) {
                for (int l = -WIDE; l < WIDE; l++) {
                    float y = turf(l, a);
                    int kind = Float.isNaN(y) ? -1 : Plants.kindFor(SKIN[index(l, a)] & 0xFF, l + 900, 7, a + 900);
                    if (kind < 0) {
                        continue;
                    }
                    float shade = 0;
                    for (Tree t : TREES) {
                        shade = Math.max(shade, 1.2f - (float) Math.hypot(t.left - l - 0.5, t.ahead - a - 0.5) / CROWN[t.kind]);
                    }
                    TUFTS.add(new Tuft(l + 0.5f, y, a + 0.5f, kind, Math.clamp((int) (shade * 3), 0, 3), Plants.seedFor(l + 900, 7, a + 900) & 2047));
                }
            }
            ALL.forEach(s -> s.model.mesh());
        }

        /** What stands in the shade of the trees. */
        private static void under() {
            FineModel[] caps = {cap(1.1f, 0.6f, VoxelType.CAP), cap(1.8f, 1.1f, VoxelType.CAP), cap(0.8f, 0.55f, VoxelType.FUNGUS)};
            FineModel[] bushes = {bush(1), bush(2)};
            FineModel log = log();
            for (int i = 0; i < 260; i++) {
                float left = (hash(i, 1, 57) - 0.5f) * 38;
                float ahead = -60 + hash(i, 2, 57) * 130;
                float y = turf(left, ahead);
                if (Float.isNaN(y) || y < SEA + 1.2f) {
                    continue;
                }
                float near = 99;
                for (Tree t : TREES) {
                    near = Math.min(near, (float) Math.hypot(t.left - left, t.ahead - ahead) - THICK[t.kind]);
                }
                float turned = hash(i, 3, 57) * 6.28f;
                if (near > 0.7f && near < 2.6f && i % 3 != 0) {
                    ALL.add(new Stands(caps[i % caps.length], left, y - 0.25f, ahead, turned, 0, 0));
                } else if (near > 2 && near < 6 && i % 4 == 0) {
                    ALL.add(new Stands(bushes[i / 4 % 2], left, y - 0.25f, ahead, turned, 0, 0));
                } else if (near > 3 && near < 9 && i % 23 == 0) {
                    ALL.add(new Stands(log, left, y - 0.5f, ahead, turned, 0, 0));
                }
            }
        }
    }

    static List<Stands> all() {
        return Shapes.ALL;
    }

    static List<Tuft> tufts() {
        return Shapes.TUFTS;
    }

    /** A piece of the turf: x is ahead, z to the right, as the drawing of models has it. */
    private static FineModel ground(int from) {
        int tall = 14;
        FineModel.Builder b = FineModel.builder("old-turf-" + from, PIECE, tall, 2 * WIDE);
        for (int a = from; a < Math.min(FRONT, from + PIECE); a++) {
            for (int l = -WIDE; l < WIDE; l++) {
                float y = turf(l, a);
                if (Float.isNaN(y)) {
                    continue;
                }
                float low = y;
                for (int k = 0; k < 4; k++) {
                    int nl = l + (k == 0 ? 1 : k == 1 ? -1 : 0);
                    int na = a + (k == 2 ? 1 : k == 3 ? -1 : 0);
                    float o = turf(nl, na);
                    low = Math.min(low, Float.isNaN(o) ? y - 3 : o);
                }
                int x = (a - from) * 4;
                int z = (WIDE - 1 - l) * 4;
                int top = Math.round((y - BASE) * 4);
                int bottom = Math.round((low - 1.5f - BASE) * 4);
                VoxelType skin = VoxelType.values()[SKIN[index(l, a)] & 0xFF];
                b.box(x, bottom, z, x + 4, top, z + 4, skin == VoxelType.SAND ? VoxelType.SAND : VoxelType.DIRT);
                b.box(x, top - (skin == VoxelType.GRASS ? 4 : 2), z, x + 4, top, z + 4, skin);
            }
        }
        return b.build();
    }

    /** One of the islands' trees, as {@code IslandProcessor} grows them: a round trunk with roots, and a ragged crown of whole blocks of leaves. */
    private static FineModel tree(int kind) {
        float trunk = TRUNK[kind];
        float radius = CROWN[kind];
        float rt = THICK[kind];
        int ri = (int) Math.ceil(radius);
        int wide = 2 * ri + 3;
        int crown = Math.round(trunk) + 1;
        FineModel.Builder b = FineModel.builder("old-tree-" + kind, wide, crown + ri + 1, wide);
        float ry = radius * 0.85f;
        for (int lobe = 0; lobe < (radius > 3.5f ? 3 : 2); lobe++) {
            // More than one round head: they grew into one another.
            float ox = lobe == 0 ? 0 : (hash(kind, lobe, 71) - 0.5f) * radius * 0.9f;
            float oz = lobe == 0 ? 0 : (hash(kind, lobe, 72) - 0.5f) * radius * 0.9f;
            float oy = lobe == 0 ? 0 : (hash(kind, lobe, 73) - 0.75f) * radius * 0.9f;
            float r = lobe == 0 ? radius : radius * 0.66f;
            for (int dy = -ri; dy <= ri; dy++) {
                for (int dz = -ri; dz <= ri; dz++) {
                    for (int dx = -ri; dx <= ri; dx++) {
                        float ex = dx - ox;
                        float ey = dy - oy;
                        float ez = dz - oz;
                        float d = (ex * ex + ez * ez) / (r * r) + ey * ey / (ry * ry * r / radius * r / radius);
                        if (d > 1 || d > 0.6f && hash(kind * 131 + dx, dy, dz) < 0.27f) {
                            continue;
                        }
                        int x = (dx + ri + 1) * 4;
                        int y = (crown + dy) * 4;
                        int z = (dz + ri + 1) * 4;
                        b.box(x, y, z, x + 4, y + 4, z + 4, VoxelType.LEAVES);
                    }
                }
            }
        }
        float flare = 0.9f + 0.5f * rt;
        b.fill((x, y, z) -> {
            float up = Math.max(0, y - 1);
            float bend = 0.25f * (float) Math.sin(up / trunk * 2.6 + kind);
            float r = rt * (1 + flare * (float) Math.exp(-up / (0.6f + 0.5f * rt)) - 0.2f * up / trunk);
            return Math.max((float) Math.hypot(x - bend + 0.25f * (float) Math.sin(kind), z) - r, y - crown - radius * 0.4f);
        }, VoxelType.WOOD, false);
        int roots = 3 + kind % 3;
        for (int k = 0; k < roots; k++) {
            double a = kind + k * 6.283 / roots + hash(kind, k, 77) * 0.7;
            float out = rt * (2.2f + hash(kind, k, 78) * 1.2f) + 0.3f;
            float ex = (float) Math.cos(a) * out;
            float ez = (float) Math.sin(a) * out;
            b.fill((x, y, z) -> FineShapes.rod(x, y, z, ex * 0.15f, 1 + rt * 1.4f, ez * 0.15f, rt * 0.45f, ex, 0.6f, ez, 0.16f), VoxelType.WOOD, true);
        }
        // Two boughs up into the crown.
        for (int k = 0; k < 2; k++) {
            double a = kind * 2.1 + k * 2.7;
            float ex = (float) Math.cos(a) * radius * 0.6f;
            float ez = (float) Math.sin(a) * radius * 0.6f;
            b.fill((x, y, z) -> FineShapes.rod(x, y, z, 0, crown - radius * 0.95f, 0, rt * 0.5f, ex, crown - radius * 0.1f, ez, 0.16f), VoxelType.WOOD, true);
        }
        return b.build();
    }

    /** A place on top of one of the crowns, for a bird: to the left, how high over the turf there, and ahead. */
    static double[] perch(java.util.Random d) {
        Tree t = TREES.get((int) (Math.pow(d.nextDouble(), 1.6) * TREES.size()));
        FineModel m = Shapes.ALL.stream().filter(s -> s.model.name.equals("old-tree-" + t.kind)).findFirst().orElseThrow().model;
        for (int i = 0; i < 12; i++) {
            int x = (int) (m.sizeX * (0.5 + 0.17 * d.nextGaussian()));
            int z = (int) (m.sizeZ * (0.5 + 0.17 * d.nextGaussian()));
            for (int y = m.sizeY - 1; y > m.sizeY / 2 && x >= 0 && z >= 0 && x < m.sizeX && z < m.sizeZ; y--) {
                if (m.cube(x, y, z) == VoxelType.LEAVES.ordinal()) {
                    double a = (x + 0.5 - m.sizeX * 0.5) / 4;
                    double b = (z + 0.5 - m.sizeZ * 0.5) / 4;
                    double c = Math.cos(t.turned);
                    double s = Math.sin(t.turned);
                    double ahead = t.ahead + a * c - b * s;
                    double left = t.left - (a * s + b * c);
                    float under = turf(left, ahead);
                    return new double[]{left, t.y - 1 + (y + 1) / 4.0 - (Float.isNaN(under) ? SeaBodies.old((float) left, (float) ahead) : under), ahead};
                }
            }
        }
        return new double[]{0, 0, 0};
    }

    private static FineModel cap(float tall, float wide, VoxelType of) {
        return FineModel.builder("old-cap-" + tall, wide * 2 + 0.5f, tall + 0.75f, wide * 2 + 0.5f)
                .fill((x, y, z) -> Math.max((float) Math.hypot(x, z) - 0.2f, y - tall), VoxelType.STEM)
                .fill((x, y, z) -> Math.max(FineShapes.ellipsoid(x, y, z, 0, tall - 0.25f, 0, wide, 0.7f), tall - 0.3f - y), of).build();
    }

    private static FineModel bush(int seed) {
        FineModel.Builder b = FineModel.builder("old-bush-" + seed, 3, 2, 3);
        for (int i = 0; i < 9; i++) {
            int x = i % 3;
            int z = i / 3;
            if (i == 4 || hash(i, seed, 81) > 0.45f) {
                b.box(x * 4, 0, z * 4, x * 4 + 4, 4, z * 4 + 4, VoxelType.LEAVES);
            }
        }
        return b.box(4, 4, 4, 8, seed == 1 ? 8 : 6, 8, VoxelType.LEAVES).build();
    }

    /** One that fell long ago. */
    private static FineModel log() {
        return FineModel.builder("old-log", 8, 1.5f, 2)
                .fill((x, y, z) -> FineShapes.rod(x, y, z, -3.6f, 0.55f, 0, 0.55f, 3.6f, 0.5f, 0.1f, 0.4f), VoxelType.DEADWOOD)
                .fill((x, y, z) -> y > 0.72f && noise(x * 1.1f + 20, z * 1.1f) > 0.45f ? FineShapes.rod(x, y, z, -3.6f, 0.55f, 0, 0.75f, 3.6f, 0.5f, 0.1f, 0.6f) : 1, VoxelType.MOSS, true).build();
    }

    /** What is left of a boat, half sunk into the turf, with the moss on it. */
    private static FineModel boat(int seed) {
        FineModel.Builder b = FineModel.builder("old-boat-" + seed, 15, 9, 7);
        float lean = seed % 2 == 0 ? 0.45f : -0.5f;
        FineShapes.Sdf hull = (x, y, z) -> {
            double e = 1 - x * x / 49;
            if (e <= 0 || y > 3.3f + 0.9f * x * x / 49) {
                return 1;
            }
            double w = 2.9 * Math.sqrt(e) * (0.45 + y * 0.17);
            double u = Math.abs(z - (y - 1) * lean);
            boolean in = y > 0.5 && u < w - 0.3;
            boolean gone = x > 0.8 && noise(x * 0.8f + seed * 7, y * 0.8f + z) > 0.56f;
            boolean rib = Math.floorMod((int) Math.floor(x * 4), 7) == 0 && u < w && u > w - 0.55;
            return u < w && (!in && !gone || rib) ? -1 : 1;
        };
        b.fill(hull, VoxelType.PLANK);
        b.fill((x, y, z) -> hull.at(x, y, z) < 0 && (y > 3 || Math.floorMod((int) Math.floor(x * 4), 7) == 0) ? -1 : 1, VoxelType.TIMBER);
        b.fill((x, y, z) -> hull.at(x, y, z) < 0 && noise(x * 0.7f + 60, y + z * 0.7f + seed) > 0.62f ? -1 : 1, VoxelType.MOSS);
        b.fill((x, y, z) -> FineShapes.rod(x, y, z, -1, 0.6f, 0, 0.2f, -1.6f, 8.2f, lean * 6, 0.14f), VoxelType.DEADWOOD, true);
        return b.build();
    }

    /** Has it all drawn on an animal that is there, turned so (radians), what is far too small to be seen from there left out. */
    static void show(List<ModelRenderer.Instance> to, double x, double y, double z, double yaw, double cx, double cy, double cz) {
        double far = Deep.far(x - cx, y - cy, z - cz);
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        for (Stands a : all()) {
            if (far > 260 && a.model.sizeX < 40 && a.thick == 0) {
                continue;
            }
            to.add(new ModelRenderer.Instance(a.model, x + s * a.left + c * a.ahead, y + a.y, z - c * a.left + s * a.ahead, (float) Math.toDegrees(yaw + a.turned)));
        }
    }
}
