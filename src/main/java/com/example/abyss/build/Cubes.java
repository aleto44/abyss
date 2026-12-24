package com.example.abyss.build;

import com.badlogic.gdx.utils.ByteArray;
import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Quarter cubes of the world and what each is made of: the shape of something built, there or yet to be. A cube's place is
 * counted in quarter blocks and packed into a long, as a block's place is in blocks.
 */
public final class Cubes {

    public final LongArray at = new LongArray();
    public final ByteArray what = new ByteArray();
    private final LongMap<Integer> where = new LongMap<>();

    public static long key(int x, int y, int z) {
        return (long) (x & 0x1FFFFF) << 42 | (long) (y & 0x1FFFFF) << 21 | z & 0x1FFFFF;
    }

    public static int x(long key) {
        return (int) (key << 1 >> 43);
    }

    public static int y(long key) {
        return (int) (key << 22 >> 43);
    }

    public static int z(long key) {
        return (int) (key << 43 >> 43);
    }

    /** The block a cube is in. */
    static long block(long cube) {
        return key(x(cube) >> 2, y(cube) >> 2, z(cube) >> 2);
    }

    /** Which of its block's cubes it is. */
    static int sub(long cube) {
        return ((y(cube) & 3) * 4 + (z(cube) & 3)) * 4 + (x(cube) & 3);
    }

    /** Puts a cube there, instead of what was. */
    /** One of them, by its number. */
    public long at(int i) {
        return at.get(i);
    }

    void put(int x, int y, int z, VoxelType t) {
        put(key(x, y, z), t.id());
    }

    void put(long key, byte id) {
        Integer i = where.get(key);
        if (i != null) {
            what.set(i, id);
            return;
        }
        where.put(key, at.size);
        at.add(key);
        what.add(id);
    }

    /** Puts one there if there is none yet. */
    void add(int x, int y, int z, VoxelType t) {
        if (!has(key(x, y, z))) {
            put(x, y, z, t);
        }
    }

    /** What a cube is made of; air for none. */
    byte type(long key) {
        Integer i = where.get(key);
        return i == null ? 0 : what.get(i);
    }

    public boolean has(long key) {
        return where.containsKey(key);
    }

    void remove(long key) {
        Integer i = where.remove(key);
        if (i == null) {
            return;
        }
        long last = at.pop();
        byte id = what.pop();
        if (i < at.size) {
            at.set(i, last);
            what.set(i, id);
            where.put(last, i);
        }
    }

    public int size() {
        return at.size;
    }
}
