package com.example.abyss.model;

import com.example.abyss.world.mesh.ChunkMeshData;

import java.util.Arrays;

/**
 * Builds the mesh of a {@link FineModel}, or of any {@link Cubes}: the faces of its cubes towards air, coplanar faces of one
 * material and ambient occlusion merged into larger quads, in the chunk vertex format
 * ({@link ChunkMeshData}) with positions counted in cubes. Nothing is dark: a model's light is
 * worked out where it is drawn.
 */
public final class ModelMesher {

    private ModelMesher() {
    }

    private static final byte VISIBLE = 1;
    private static final byte OPAQUE = 2;

    /** The model's quads, four vertices of two ints each. */
    public static int[] mesh(Cubes model) {
        return mesh(model, Integer.MAX_VALUE);
    }

    /** The same with no quad over a line between so many cubes and the next so many, for what is to bend there. */
    public static int[] mesh(Cubes model, int most) {
        int[] size = {model.sizeX(), model.sizeY(), model.sizeZ()};
        // The model in a shell of nothing, so that a cube's neighbours can be looked at without asking whether they are in it.
        int[] step = {1, (size[0] + 2) * (size[2] + 2), size[0] + 2};
        int[] cubes = new int[step[1] * (size[1] + 2)];
        byte[] sort = new byte[cubes.length];
        for (int y = -1, i = 0; y <= size[1]; y++) {
            for (int z = -1; z <= size[2]; z++) {
                for (int x = -1; x <= size[0]; x++, i++) {
                    int cube = model.cube(x, y, z);
                    cubes[i] = cube;
                    sort[i] = (byte) ((model.visible(cube) ? VISIBLE : 0) | (model.opaque(cube) ? OPAQUE : 0));
                }
            }
        }
        // Most cubes are air, or deep inside: only those that something can be seen of are looked at for every face.
        int[] skin = new int[256];
        int skins = 0;
        for (int y = 0; y < size[1]; y++) {
            for (int z = 0; z < size[2]; z++) {
                int at = (y + 1) * step[1] + (z + 1) * step[2] + 1;
                for (int x = 0; x < size[0]; x++, at++) {
                    if ((sort[at] & VISIBLE) != 0 && (sort[at - 1] & sort[at + 1] & sort[at - step[1]] & sort[at + step[1]] & sort[at - step[2]] & sort[at + step[2]] & OPAQUE) == 0) {
                        if (skins + 2 > skin.length) {
                            skin = Arrays.copyOf(skin, skins * 2);
                        }
                        skin[skins++] = at;
                        skin[skins++] = x | y << 10 | z << 20;
                    }
                }
            }
        }
        IntList out = new IntList();
        // The faces in one direction, a layer after the other; what is merged is taken out again.
        int[] masks = new int[size[0] * size[1] * size[2]];
        for (int face = 0; face < 6; face++) {
            int axis = face >> 1;
            int dir = (face & 1) == 0 ? 1 : -1;
            int ua = (axis + 1) % 3;
            int va = (axis + 2) % 3;
            int nu = size[ua];
            int nv = size[va];
            boolean[] any = new boolean[size[axis]];
            for (int k = 0; k < skins; k += 2) {
                int key = faceKey(cubes, sort, skin[k], dir * step[axis], step[ua], step[va]);
                if (key != 0) {
                    int s = skin[k + 1] >> 10 * axis & 1023;
                    masks[(s * nv + (skin[k + 1] >> 10 * va & 1023)) * nu + (skin[k + 1] >> 10 * ua & 1023)] = key;
                    any[s] = true;
                }
            }
            for (int s = 0; s < any.length; s++) {
                if (any[s]) {
                    merge(out, masks, s * nu * nv, nu, nv, face, axis, ua, va, dir, dir > 0 ? s + 1 : s, most);
                }
            }
        }
        return Arrays.copyOf(out.data, out.size);
    }

    /** Of a cube that is visible: 0 for no face, else (material + 1) | ambient occlusion corners &lt;&lt; 8 (as the chunk mesher's). */
    private static int faceKey(int[] cubes, byte[] sort, int at, int out, int u, int v) {
        int cube = cubes[at];
        int n = at + out;
        if ((sort[n] & OPAQUE) != 0 || cubes[n] == cube) {
            return 0;
        }
        int ao0 = ao(sort, n, -u, -v);
        int ao1 = ao(sort, n, u, -v);
        int ao2 = ao(sort, n, u, v);
        int ao3 = ao(sort, n, -u, v);
        return (cube + 1) | ((ao0 | (ao1 << 2) | (ao2 << 4) | (ao3 << 6)) << 8);
    }

    private static int ao(byte[] sort, int n, int du, int dv) {
        int side1 = (sort[n + du] & OPAQUE) >> 1;
        int side2 = (sort[n + dv] & OPAQUE) >> 1;
        if (side1 == 1 && side2 == 1) {
            return 0;
        }
        int corner = (sort[n + du + dv] & OPAQUE) >> 1;
        return 3 - side1 - side2 - corner;
    }

    private static void merge(IntList out, int[] mask, int from, int nu, int nv, int face, int axis, int ua, int va,
                              int dir, int plane, int most) {
        for (int v = 0; v < nv; v++) {
            int u = 0;
            while (u < nu) {
                int key = mask[from + u + v * nu];
                if (key == 0) {
                    u++;
                    continue;
                }
                int w = 1;
                while (u + w < nu && (u + w) % most != 0 && mask[from + u + w + v * nu] == key) {
                    w++;
                }
                int h = 1;
                outer:
                while (v + h < nv && (v + h) % most != 0) {
                    for (int k = 0; k < w; k++) {
                        if (mask[from + u + k + (v + h) * nu] != key) {
                            break outer;
                        }
                    }
                    h++;
                }
                for (int dv = 0; dv < h; dv++) {
                    Arrays.fill(mask, from + u + (v + dv) * nu, from + u + w + (v + dv) * nu, 0);
                }
                emit(out, key, face, axis, ua, va, dir, plane, u, v, w, h);
                u += w;
            }
        }
    }

    private static void emit(IntList out, int key, int face, int axis, int ua, int va, int dir, int plane,
                             int u, int v, int w, int h) {
        int material = (key & 0xFF) - 1;
        int aoBits = key >>> 8;
        int[] cu = {u, u + w, u + w, u};
        int[] cv = {v, v, v + h, v + h};
        int[] ao = {aoBits & 3, (aoBits >> 2) & 3, (aoBits >> 4) & 3, (aoBits >> 6) & 3};
        int[] order = dir > 0 ? new int[]{0, 1, 2, 3} : new int[]{0, 3, 2, 1};
        int start = ao[0] + ao[2] < ao[1] + ao[3] ? 1 : 0;
        int[] p = new int[3];
        for (int k = 0; k < 4; k++) {
            int c = order[(k + start) & 3];
            p[axis] = plane;
            p[ua] = cu[c];
            p[va] = cv[c];
            out.add(p[0] | (p[1] << 8) | (p[2] << 16) | (face << 24));
            out.add(material | (ao[c] << 8));
        }
    }

    private static final class IntList {
        int[] data = new int[1024];
        int size;

        void add(int value) {
            if (size == data.length) {
                data = Arrays.copyOf(data, size * 2);
            }
            data[size++] = value;
        }
    }
}
