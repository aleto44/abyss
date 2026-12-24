package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.BitSet;

/** The finished world round a place, cube by cube, as the game would get it: whole, with all that stands in it. */
final class Finished implements Ways.Land {

    private static final int N = FineBlocks.N;
    private static final int AROUND = 8;
    /** Eyes over somebody's feet, and how far they reach from there, in blocks. */
    private static final double EYES = 1.62;
    private static final double REACH = 3.4;

    final int x0;
    final int y0;
    final int z0;
    private final int wide;
    private final int high;
    private final int deep;
    private final BitSet solid;
    private final BitSet water;
    private final ProceduralGenerator generator;

    /** From one block to another, both included. */
    Finished(ProceduralGenerator generator, int bx0, int by0, int bz0, int bx1, int by1, int bz1) {
        x0 = N * bx0;
        y0 = N * by0;
        z0 = N * bz0;
        wide = N * (bx1 - bx0 + 1);
        high = N * (by1 - by0 + 1);
        deep = N * (bz1 - bz0 + 1);
        solid = new BitSet(wide * high * deep);
        water = new BitSet(wide * high * deep);
        this.generator = generator;
        VoxelData data = new VoxelData();
        for (int cy = by0 >> 5; cy <= by1 >> 5; cy++) {
            for (int cz = bz0 >> 5; cz <= bz1 >> 5; cz++) {
                for (int cx = bx0 >> 5; cx <= bx1 >> 5; cx++) {
                    generator.generateInto(data, cx, cy, cz);
                    read(data, cx << 5, cy << 5, cz << 5, bx0, by0, bz0, bx1, by1, bz1, solid, water);
                }
            }
        }
    }

    static Finished round(Place p, ProceduralGenerator generator) {
        int[] b = p.box().clone();
        if (p.mouth != null) {
            // And the ground one comes in from.
            double[] m = {p.mouth.x(), p.mouth.y(), p.mouth.z()};
            for (int k = 0; k < 3; k++) {
                b[k] = Math.min(b[k], (int) Math.floor(m[k]));
                b[k + 3] = Math.max(b[k + 3], (int) Math.floor(m[k]));
            }
        }
        return new Finished(generator, b[0] - AROUND, b[1] - AROUND, b[2] - AROUND, b[3] + AROUND, b[4] + AROUND, b[5] + AROUND);
    }

    private void read(VoxelData data, int ox, int oy, int oz, int bx0, int by0, int bz0, int bx1, int by1, int bz1, BitSet solid, BitSet water) {
        byte[] blocks = data.getBlocks();
        FineGrid fine = data.fine();
        for (int y = Math.max(oy, by0); y <= Math.min(oy + 31, by1); y++) {
            for (int z = Math.max(oz, bz0); z <= Math.min(oz + 31, bz1); z++) {
                for (int x = Math.max(ox, bx0); x <= Math.min(ox + 31, bx1); x++) {
                    int i = y - oy << 10 | z - oz << 5 | x - ox;
                    byte id = blocks[i];
                    if (id == VoxelType.AIR.id()) {
                        continue;
                    }
                    int slot = id == VoxelType.FINE.id() ? fine.find(i) : -1;
                    for (int s = 0; s < FineBlocks.CUBES; s++) {
                        int t = slot >= 0 ? fine.cube(slot, s) : id;
                        int at = index(N * x + (s & 3), N * y + (s >> 4), N * z + (s >> 2 & 3));
                        if (VoxelType.isSolid(t)) {
                            solid.set(at);
                        } else if (Rest.swims(t & 0xFF)) {
                            water.set(at);
                        }
                    }
                }
            }
        }
    }

    private int index(int x, int y, int z) {
        return ((y - y0) * deep + z - z0) * wide + x - x0;
    }

    private boolean inside(int x, int y, int z) {
        return x >= x0 && y >= y0 && z >= z0 && x < x0 + wide && y < y0 + high && z < z0 + deep;
    }

    /** Beside and over what it knows nobody gets any further; under it is nothing to stand on. */
    @Override
    public boolean solid(int x, int y, int z) {
        return inside(x, y, z) ? solid.get(index(x, y, z)) : y >= y0;
    }

    @Override
    public boolean wet(int x, int y, int z) {
        return inside(x, y, z) && water.get(index(x, y, z));
    }

    /** How many of the cubes a place is made of hang on nothing: on nothing else of it, corner to corner, that touches what was there before it. Leaves that hung there without it don't count. */
    int floating(Place p) {
        BitSet own = new BitSet(wide * high * deep);
        for (Canvas.Piece piece : p.pieces) {
            for (int key : piece.keys()) {
                int bx = piece.cx() << 5 | key & 31;
                int by = piece.cy() << 5 | key >> 10;
                int bz = piece.cz() << 5 | key >> 5 & 31;
                for (int s = 0; s < FineBlocks.CUBES; s++) {
                    int at = index(N * bx + (s & 3), N * by + (s >> 4), N * bz + (s >> 2 & 3));
                    if (solid.get(at)) {
                        own.set(at);
                    }
                }
            }
        }
        int[] next = new int[own.cardinality()];
        int end = 0;
        // What lies against the ground, then whatever that holds.
        for (int i = own.nextSetBit(0); i >= 0; i = own.nextSetBit(i + 1)) {
            boolean held = false;
            for (int k = 0; k < 27 && !held; k++) {
                int n = beside(i, k);
                held = solid.get(n) && !own.get(n);
            }
            if (held) {
                next[end++] = i;
            }
        }
        for (int k = 0; k < end; k++) {
            own.clear(next[k]);
        }
        for (int k = 0; k < end; k++) {
            for (int j = 0; j < 27; j++) {
                int n = beside(next[k], j);
                if (own.get(n)) {
                    own.clear(n);
                    next[end++] = n;
                }
            }
        }
        if (!own.isEmpty()) {
            BitSet before = new BitSet(wide * high * deep);
            VoxelData data = new VoxelData();
            for (Canvas.Piece piece : p.pieces) {
                generator.ground(data, piece.cx(), piece.cy(), piece.cz());
                read(data, piece.cx() << 5, piece.cy() << 5, piece.cz() << 5, Math.floorDiv(x0, N), Math.floorDiv(y0, N), Math.floorDiv(z0, N),
                        Math.floorDiv(x0 + wide, N) - 1, Math.floorDiv(y0 + high, N) - 1, Math.floorDiv(z0 + deep, N) - 1, before, new BitSet());
            }
            own.andNot(before);
        }
        return own.cardinality();
    }

    /** One of the 27 cubes round one, itself included; there is always a rim of ground round what stands there, so none is outside. */
    private int beside(int i, int k) {
        return i + (k / 9 - 1) * deep * wide + (k / 3 % 3 - 1) * wide + k % 3 - 1;
    }

    /** Where one can walk in it, starting from right at a place's way in. */
    Ways from(Place p) {
        return from(p.x, p.y, p.z);
    }

    /** From about there. */
    Ways from(double x, double y, double z) {
        Ways ways = new Ways(this, x0, y0, z0, x0 + wide, y0 + high, z0 + deep);
        for (int k = 0; k < 125; k++) {
            ways.from((int) Math.floor(N * x) + k % 5 - 2, (int) Math.floor(N * y + 0.01) + k / 25 - 2, (int) Math.floor(N * z) + k / 5 % 5 - 2);
        }
        return ways;
    }

    /** Whether somebody with their feet there gets at a box: it is near enough, and they see some of it. */
    boolean gets(double x, double y, double z, Place.Holder h) {
        double ey = y + EYES;
        double thin = Math.min(h.halfWidth(), h.halfDepth());
        if (Math.hypot(Math.hypot(h.x() - x, h.z() - z), h.y() - ey) > REACH + thin) {
            return false;
        }
        double c = Math.cos(h.facing());
        double s = Math.sin(h.facing());
        for (int t = 0; t < 7; t++) {
            double out = t == 1 ? h.halfDepth() : t == 2 ? -h.halfDepth() : 0;
            double side = t == 3 ? h.halfWidth() : t == 4 ? -h.halfWidth() : 0;
            double up = t == 5 ? h.halfHeight() : t == 6 ? 0.5 * h.halfHeight() : 0;
            if (Ways.sees(this, x, ey, z, h.x() + out * c - side * s, h.y() + up, h.z() + out * s + side * c, t == 0 ? Math.max(0.3, thin) + 0.15 : 0.2)) {
                return true;
            }
        }
        return false;
    }

    /** The same for somebody dead. */
    boolean gets(double x, double y, double z, Place.Dead d) {
        double ey = y + EYES;
        return Math.hypot(Math.hypot(d.x() - x, d.z() - z), d.y() + 0.3 - ey) < REACH && Ways.sees(this, x, ey, z, d.x(), d.y() + 0.3, d.z(), 0.4);
    }
}
