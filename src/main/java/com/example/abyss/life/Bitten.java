package com.example.abyss.life;

import com.example.abyss.model.Cubes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A figure with pieces bitten out of it: the cubes are gone, and what was under them is to be seen. The figure as it was isn't touched. What is inside it is worked out
 * from its skin, so any figure can be bitten into, whoever made it.
 */
final class Bitten {

    /** Where teeth met, on which piece, in the units the figure was made in; how far round that all of it is gone; and which way they came from. */
    record Bite(int joint, float x, float y, float z, float r, float[] from) {
    }

    /** What is under the skin. */
    private static final int[] INSIDE = {Flesh.RED, Flesh.RED2, Flesh.DARK, Flesh.BONE};

    private Bitten() {
    }

    /** The pieces that belong together where somebody is bitten: what they wear there goes along, but not an arm that hangs beside it. */
    private static boolean with(Figure f, int joint, int other) {
        return joint == other || f.joints() == Look.JOINTS && place(joint) == place(other) && place(joint) != 0;
    }

    private static int place(int joint) {
        return switch (joint) {
            case Look.HIPS, Look.WAIST, Look.SKIRT -> 1;
            case Look.SHOULDER_L, Look.ELBOW_L -> 2;
            case Look.SHOULDER_R, Look.ELBOW_R -> 3;
            case Look.HIP_L, Look.LAP_L, Look.KNEE_L, Look.CALF_L, Look.SHIN_L, Look.FOOT_L -> 4;
            case Look.HIP_R, Look.LAP_R, Look.KNEE_R, Look.CALF_R, Look.SHIN_R, Look.FOOT_R -> 5;
            default -> 0;
        };
    }

    /** The colours a figure has once it is bitten, for one that wears {@code own}: the same, and what is under them. */
    static int[] colours(int[] own) {
        int n = Math.min(own.length, Stage.COLOURS - INSIDE.length);
        int[] out = Arrays.copyOf(own, n + INSIDE.length);
        System.arraycopy(INSIDE, 0, out, n, INSIDE.length);
        return out;
    }

    static Figure of(Figure f, List<Bite> bites) {
        int inside = Math.min(f.colours().length, Stage.COLOURS - INSIDE.length);
        Figure.Mesh[] meshes = new Figure.Mesh[Figure.LODS];
        for (int l = 0; l < meshes.length; l++) {
            Figure.Mesh m = f.mesh(l);
            int[][] all = pieces(m, f.joints());
            for (int j = 0; j < all.length; j++) {
                int joint = j;
                List<Bite> here = bites.stream().filter(b -> with(f, b.joint, joint)).toList();
                if (!here.isEmpty() && all[j].length > 0) {
                    all[j] = carve(m, all[j], j, here, inside);
                }
            }
            int n = 0;
            for (int[] p : all) {
                n += p.length;
            }
            int[] v = new int[n];
            int at = 0;
            for (int[] p : all) {
                System.arraycopy(p, 0, v, at, p.length);
                at += p.length;
            }
            meshes[l] = new Figure.Mesh(v, m.originX(), m.originY(), m.originZ(), m.cube());
        }
        return new Figure(f, colours(f.colours()), meshes);
    }

    /** The faces of each piece by itself. */
    private static int[][] pieces(Figure.Mesh m, int joints) {
        List<List<Integer>> out = new ArrayList<>();
        for (int j = 0; j < joints; j++) {
            out.add(new ArrayList<>());
        }
        int[] v = m.vertices();
        for (int q = 0; q + 8 <= v.length; q += 8) {
            List<Integer> to = out.get(v[q + 1] >>> 16 & 0xFFFF);
            for (int i = 0; i < 8; i++) {
                to.add(v[q + i]);
            }
        }
        return out.stream().map(p -> p.stream().mapToInt(Integer::intValue).toArray()).toArray(int[][]::new);
    }

    /** One piece as cubes again: 0 for nothing there, else its colour and one more. */
    private record Block(int x0, int y0, int z0, int sizeX, int sizeY, int sizeZ, int[] cubes) implements Cubes {
        @Override
        public int cube(int x, int y, int z) {
            return x < 0 || y < 0 || z < 0 || x >= sizeX || y >= sizeY || z >= sizeZ ? 0 : cubes[(y * sizeZ + z) * sizeX + x];
        }

        @Override
        public boolean visible(int cube) {
            return cube != 0;
        }

        @Override
        public boolean opaque(int cube) {
            return cube != 0;
        }
    }

    private static Block solid(int[] v) {
        int[] low = {255, 255, 255};
        int[] high = new int[3];
        for (int i = 0; i < v.length; i += 2) {
            for (int a = 0; a < 3; a++) {
                int c = v[i] >> a * 8 & 255;
                low[a] = Math.min(low[a], c);
                high[a] = Math.max(high[a], c);
            }
        }
        int sx = high[0] - low[0];
        int sy = high[1] - low[1];
        int sz = high[2] - low[2];
        int[] cubes = new int[sx * sy * sz];
        // What is between a face that looks one way and the next that looks the other way is full.
        boolean[] opens = new boolean[(sx + 1) * sy * sz];
        boolean[] shuts = new boolean[(sx + 1) * sy * sz];
        int[] skin = new int[cubes.length];
        for (int q = 0; q < v.length; q += 8) {
            int[] a = {255, 255, 255};
            int[] b = new int[3];
            for (int c = 0; c < 4; c++) {
                for (int k = 0; k < 3; k++) {
                    int p = (v[q + c * 2] >> k * 8 & 255) - low[k];
                    a[k] = Math.min(a[k], p);
                    b[k] = Math.max(b[k], p);
                }
            }
            int face = v[q] >>> 24 & 7;
            int axis = a[0] == b[0] ? 0 : a[1] == b[1] ? 1 : 2;
            boolean out = (face & 1) == 0; // it looks along its axis
            int colour = (v[q + 1] & 255) + 1;
            int plane = a[axis];
            a[axis] = out ? plane - 1 : plane;
            b[axis] = a[axis] + 1;
            for (int y = a[1]; y < b[1]; y++) {
                for (int z = a[2]; z < b[2]; z++) {
                    for (int x = a[0]; x < b[0]; x++) {
                        skin[(y * sz + z) * sx + x] = colour;
                        if (axis == 0) {
                            (out ? shuts : opens)[(y * sz + z) * (sx + 1) + plane] = true;
                        }
                    }
                }
            }
        }
        for (int y = 0; y < sy; y++) {
            for (int z = 0; z < sz; z++) {
                boolean in = false;
                for (int x = 0; x < sx; x++) {
                    int o = (y * sz + z) * (sx + 1) + x;
                    in = opens[o] || in && !shuts[o];
                    int i = (y * sz + z) * sx + x;
                    cubes[i] = in ? skin[i] == 0 ? -1 : skin[i] : 0;
                }
            }
        }
        return new Block(low[0], low[1], low[2], sx, sy, sz, cubes);
    }

    private static int[] carve(Figure.Mesh m, int[] v, int joint, List<Bite> bites, int inside) {
        Block b = solid(v);
        float c = m.cube();
        int[] cubes = b.cubes;
        boolean any = false;
        // Down the middle of it is the bone.
        float mx = (b.x0 + b.sizeX / 2f) * c + m.originX();
        float my = (b.y0 + b.sizeY / 2f) * c + m.originY();
        float mz = (b.z0 + b.sizeZ / 2f) * c + m.originZ();
        int along = b.sizeY >= b.sizeZ && b.sizeY >= b.sizeX ? 1 : b.sizeZ >= b.sizeX ? 2 : 0;
        float thick = c * Math.min(b.sizeX, Math.min(b.sizeY, b.sizeZ));
        float bone = Math.clamp(thick * 0.11f, 0.7f, 2.2f);
        for (int y = 0; y < b.sizeY; y++) {
            for (int z = 0; z < b.sizeZ; z++) {
                for (int x = 0; x < b.sizeX; x++) {
                    int i = (y * b.sizeZ + z) * b.sizeX + x;
                    if (cubes[i] == 0) {
                        continue;
                    }
                    float px = (b.x0 + x + 0.5f) * c + m.originX();
                    float py = (b.y0 + y + 0.5f) * c + m.originY();
                    float pz = (b.z0 + z + 0.5f) * c + m.originZ();
                    float near = 9;
                    for (Bite t : bites) {
                        near = Math.min(near, off(t, px, py, pz));
                    }
                    if (near < 0) {
                        any = true;
                        float bx = along == 0 ? 0 : px - mx;
                        float by = along == 1 ? 0 : py - my;
                        float bz = along == 2 ? 0 : pz - mz;
                        // The bone holds: gnawed at, but it is what keeps the two ends together.
                        boolean bare = bx * bx + by * by + bz * bz < bone * bone && b.sizeX > 2 && b.sizeZ > 2;
                        cubes[i] = bare ? inside + (Sculpt.noise(px * 0.8f, py * 0.8f, pz * 0.8f) > 0.6f ? 0 : 3) + 1 : 0;
                        continue;
                    }
                    if (cubes[i] == -1 || near < Math.max(1.05f, c * 1.2f) && Sculpt.hash(x + b.x0, y + b.y0, z + b.z0) < 0.8f) {
                        float ox = along == 0 ? 0 : px - mx;
                        float oy = along == 1 ? 0 : py - my;
                        float oz = along == 2 ? 0 : pz - mz;
                        float off = (float) Math.sqrt(ox * ox + oy * oy + oz * oz);
                        // In a trunk there are ribs, not far under the skin.
                        boolean rib = thick > 9 && off > thick * 0.3f && cubes[i] == -1 && Math.floorMod((int) Math.floor((along == 1 ? py : pz) * 0.55f), 3) == 0;
                        int what = off < bone || rib ? 3 : Sculpt.noise(px * 0.9f, py * 0.9f, pz * 0.9f) > 0.62f ? 2 : Sculpt.noise(px * 0.7f, py * 0.7f, pz * 0.7f + 9) > 0.5f ? 0 : 1;
                        cubes[i] = inside + what + 1;
                    }
                }
            }
        }
        if (!any) {
            return v;
        }
        int[] out = com.example.abyss.model.ModelMesher.mesh(b);
        int shift = b.x0 | b.y0 << 8 | b.z0 << 16;
        for (int i = 0; i < out.length; i += 2) {
            out[i] += shift;
            out[i + 1] = out[i + 1] & ~0xFF | (out[i + 1] & 0xFF) - 1 | joint << 16;
        }
        return out;
    }

    /** How far outside a bite a place is, below 0 for in it: round, with the marks of teeth at its rim. */
    private static float off(Bite t, float x, float y, float z) {
        float dx = x - t.x;
        float dy = y - t.y;
        float dz = z - t.z;
        float far = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (far > t.r * 1.3f) {
            return 9;
        }
        // How far round the way they came from it is.
        float[] f = t.from;
        float d = dx * f[0] + dy * f[1] + dz * f[2];
        float ux = Math.abs(f[1]) > 0.8f ? 1 : 0;
        float uy = 1 - ux;
        float rx = f[1] * 0 - f[2] * uy;
        float ry = f[2] * ux;
        float rz = f[0] * uy - f[1] * ux;
        float a = dx * rx + dy * ry + dz * rz;
        float b = dx * (f[1] * rz - f[2] * ry) + dy * (f[2] * rx - f[0] * rz) + dz * (f[0] * ry - f[1] * rx);
        float round = (float) Math.atan2(b, a);
        float teeth = Math.abs(((round * Math.max(5, Math.round(t.r * 1.5f)) / (2 * (float) Math.PI)) % 1 + 1) % 1 - 0.5f) * 2; // from one tooth to the next
        float rim = Math.clamp(1 - Math.abs(d) / t.r, 0f, 1f);
        return far - t.r * (0.9f + 0.2f * teeth * rim + 0.12f * (Sculpt.noise(x * 0.5f, y * 0.5f, z * 0.5f) - 0.5f));
    }
}
