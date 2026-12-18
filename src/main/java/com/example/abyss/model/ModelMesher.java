package com.example.abyss.model;

import com.example.abyss.world.mesh.ChunkMeshData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Arrays;

/**
 * Builds a {@link FineModel}'s mesh: the faces of its cubes towards air, coplanar faces of one
 * material and ambient occlusion merged into larger quads, in the chunk vertex format
 * ({@link ChunkMeshData}) with positions counted in cubes. Nothing is dark: a model's light is
 * worked out where it is drawn.
 */
public final class ModelMesher {

    private ModelMesher() {
    }

    /** The model's quads, four vertices of two ints each. */
    public static int[] mesh(FineModel model) {
        int[] size = {model.sizeX, model.sizeY, model.sizeZ};
        IntList out = new IntList();
        int[] pos = new int[3];
        for (int face = 0; face < 6; face++) {
            int axis = face >> 1;
            int dir = (face & 1) == 0 ? 1 : -1;
            int ua = (axis + 1) % 3;
            int va = (axis + 2) % 3;
            int nu = size[ua];
            int nv = size[va];
            int[] mask = new int[nu * nv];
            for (int s = 0; s < size[axis]; s++) {
                boolean any = false;
                for (int v = 0; v < nv; v++) {
                    for (int u = 0; u < nu; u++) {
                        pos[axis] = s;
                        pos[ua] = u;
                        pos[va] = v;
                        int key = faceKey(model, pos, axis, dir, ua, va);
                        mask[u + v * nu] = key;
                        any |= key != 0;
                    }
                }
                if (any) {
                    merge(out, mask, nu, nv, face, axis, ua, va, dir, dir > 0 ? s + 1 : s);
                }
            }
        }
        return Arrays.copyOf(out.data, out.size);
    }

    /** 0 for no face, else (material + 1) | ambient occlusion corners &lt;&lt; 8 (as the chunk mesher's). */
    private static int faceKey(FineModel m, int[] p, int axis, int dir, int ua, int va) {
        int cube = m.cube(p[0], p[1], p[2]);
        if (!VoxelType.isVisible(cube)) {
            return 0;
        }
        int[] n = p.clone();
        n[axis] += dir;
        int neighbour = m.cube(n[0], n[1], n[2]);
        if (VoxelType.isOpaque(neighbour) || neighbour == cube) {
            return 0;
        }
        int ao0 = ao(m, n, ua, va, -1, -1);
        int ao1 = ao(m, n, ua, va, 1, -1);
        int ao2 = ao(m, n, ua, va, 1, 1);
        int ao3 = ao(m, n, ua, va, -1, 1);
        return (cube + 1) | ((ao0 | (ao1 << 2) | (ao2 << 4) | (ao3 << 6)) << 8);
    }

    private static int ao(FineModel m, int[] n, int ua, int va, int du, int dv) {
        int[] a = n.clone();
        a[ua] += du;
        int[] b = n.clone();
        b[va] += dv;
        int[] c = a.clone();
        c[va] += dv;
        int side1 = VoxelType.isOpaque(m.cube(a[0], a[1], a[2])) ? 1 : 0;
        int side2 = VoxelType.isOpaque(m.cube(b[0], b[1], b[2])) ? 1 : 0;
        if (side1 == 1 && side2 == 1) {
            return 0;
        }
        int corner = VoxelType.isOpaque(m.cube(c[0], c[1], c[2])) ? 1 : 0;
        return 3 - side1 - side2 - corner;
    }

    private static void merge(IntList out, int[] mask, int nu, int nv, int face, int axis, int ua, int va,
                              int dir, int plane) {
        for (int v = 0; v < nv; v++) {
            int u = 0;
            while (u < nu) {
                int key = mask[u + v * nu];
                if (key == 0) {
                    u++;
                    continue;
                }
                int w = 1;
                while (u + w < nu && mask[u + w + v * nu] == key) {
                    w++;
                }
                int h = 1;
                outer:
                while (v + h < nv) {
                    for (int k = 0; k < w; k++) {
                        if (mask[u + k + (v + h) * nu] != key) {
                            break outer;
                        }
                    }
                    h++;
                }
                for (int dv = 0; dv < h; dv++) {
                    Arrays.fill(mask, u + (v + dv) * nu, u + w + (v + dv) * nu, 0);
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
