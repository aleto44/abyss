package com.example.abyss.play;

import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.build.Closed;
import com.example.abyss.build.Cubes;
import com.example.abyss.build.Work;
import com.example.abyss.build.Works;
import com.example.abyss.world.World;
import com.example.abyss.world.voxel.FineBlocks;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The rooms somebody has closed all round: a player rests there, and nothing grows in them. They are found when somebody is in one, and looked at
 * again now and then from there, for as long as they are near.
 */
final class Homes {

    /** Further than this from anything built nobody is in a room. */
    private static final double NEAR = 40;
    private static final double CHECKED = 70;
    private static final int EVERY = 40;

    /** Seconds the sign of a room that has just closed takes, and how fast the glow in one comes and goes. */
    static final float CLOSES = 4;
    private static final float GLOWS = 0.6f;

    static final class Room {
        double x;
        double y;
        double z;
        LongMap<Long> air = new LongMap<>();
        /** What was found when somebody looked from there last. */
        Closed.Found found;
        /** Whether it is closed; with a door open it isn't, and is still known. */
        boolean shut;
        /** Seconds since it was closed for the first time, how far its glow has come, and whether there is anything to say about it. */
        float lit;
        float glow;
        boolean fresh;
        /** The blocks of its air with a floor under them, the middle of all of it, and how far it goes from there. */
        long[] floor = {};
        final double[] middle = new double[3];
        float wide;

        /** Works out what its glow needs to know. */
        void measure() {
            LongArray low = new LongArray();
            double mx = 0;
            double my = 0;
            double mz = 0;
            for (LongMap.Entry<Long> e : new LongMap.Entries<Long>(air)) {
                int bx = Cubes.x(e.key);
                int by = Cubes.y(e.key);
                int bz = Cubes.z(e.key);
                mx += bx + 0.5;
                my += by + 0.5;
                mz += bz + 0.5;
                if (!air.containsKey(Closed.block(bx, by - 1, bz))) {
                    low.add(e.key);
                }
            }
            floor = low.toArray();
            Arrays.sort(floor); // the same room looks the same however it was gone through
            middle[0] = mx / Math.max(1, air.size);
            middle[1] = my / Math.max(1, air.size);
            middle[2] = mz / Math.max(1, air.size);
            double far = 0;
            for (long b : floor) {
                far = Math.max(far, Math.hypot(Cubes.x(b) + 0.5 - middle[0], Cubes.z(b) + 0.5 - middle[2]));
            }
            wide = (float) far;
        }

        /** Whether a place is in its air. */
        boolean has(double px, double py, double pz) {
            return in(air, px, py, pz);
        }
    }

    private final World world;
    private final Works works;
    private final List<Room> rooms = new ArrayList<>();
    /** And from where they are. */
    private Closed.Found here;
    private int ticks;
    private int next;
    private boolean home;

    Homes(World world, Works works) {
        this.world = world;
        this.works = works;
    }

    /** Whether they were in a closed room when that was looked at last. */
    boolean home() {
        return home;
    }

    /** Those that are known, closed or not. */
    List<Room> rooms() {
        return rooms;
    }

    /** Whether they are in one that has just become a room: asked once for each. */
    boolean closed(double x, double y, double z) {
        for (Room r : rooms) {
            if (r.fresh && r.shut && r.has(x, y, z)) {
                r.fresh = false;
                return true;
            }
        }
        return false;
    }

    void tick(double x, double y, double z, float dt) {
        ticks++;
        for (Room r : rooms) {
            r.lit += r.shut ? dt : 0;
            r.glow = Math.clamp(r.glow + (r.shut ? dt : -dt) * GLOWS, 0f, 1f);
        }
        if (ticks % EVERY == 0) {
            look(x, y, z);
        } else if (ticks % EVERY == EVERY / 2 && !rooms.isEmpty()) {
            Room r = rooms.get(Math.floorMod(next++, rooms.size()));
            if (Math.abs(r.x - x) + Math.abs(r.y - y) + Math.abs(r.z - z) < CHECKED && world.getBlock(floor(r.x), floor(r.y), floor(r.z)) != World.UNLOADED) {
                check(r);
            }
        }
    }

    /** Looks now whether they are in one. */
    void look(double x, double y, double z) {
        home = false;
        boolean near = false;
        for (Work w : works.all()) {
            near |= Math.abs(w.ax - x) + Math.abs(w.ay - y) + Math.abs(w.az - z) < NEAR;
        }
        if (!near) {
            here = null;
            return;
        }
        if (here == null || !here.holds(x, y, z)) {
            here = new Closed.Found(world, works, x, y, z);
        }
        LongMap<Long> air = here.air;
        if (air == null) {
            return;
        }
        home = true;
        Room r = new Room();
        r.fresh = true;
        for (int i = rooms.size() - 1; i >= 0; i--) {
            Room was = rooms.get(i);
            if (in(air, was.x, was.y, was.z) || in(was.air, x, y, z)) {
                r.lit = Math.max(r.lit, was.lit);
                r.glow = Math.max(r.glow, was.glow);
                r.fresh &= was.fresh;
                rooms.remove(i);
            }
        }
        r.x = x;
        r.y = y;
        r.z = z;
        r.air = air;
        r.found = here;
        r.shut = true;
        r.measure();
        rooms.add(r);
    }

    private void check(Room r) {
        if (r.found == null || !r.found.holds(r.x, r.y, r.z)) {
            r.found = new Closed.Found(world, works, r.x, r.y, r.z);
        }
        LongMap<Long> air = r.found.air;
        r.shut = air != null;
        if (air != null) {
            r.air = air;
            r.measure();
        } else {
            boolean any = false;
            for (Work w : works.all()) {
                any |= Math.abs(w.ax - r.x) + Math.abs(w.ay - r.y) + Math.abs(w.az - r.z) < NEAR;
            }
            if (!any) {
                rooms.remove(r); // nothing is left of it
            }
        }
    }

    private static int floor(double v) {
        return (int) Math.floor(v);
    }

    private static boolean in(LongMap<Long> air, double x, double y, double z) {
        return at(air, floor(x * 4), floor(y * 4), floor(z * 4));
    }

    private static boolean at(LongMap<Long> air, int qx, int qy, int qz) {
        Long bits = air.get(Closed.block(qx >> 2, qy >> 2, qz >> 2));
        return bits != null && (bits >>> FineBlocks.sub(qx & 3, qy & 3, qz & 3) & 1) != 0;
    }

    /** Whether a quarter cube is in a closed room. */
    boolean at(int qx, int qy, int qz) {
        for (Room r : rooms) {
            if (r.shut && at(r.air, qx, qy, qz)) {
                return true;
            }
        }
        return false;
    }

    /** Whether any of a block is. */
    boolean block(int x, int y, int z) {
        for (Room r : rooms) {
            if (r.shut && r.air.containsKey(Closed.block(x, y, z))) {
                return true;
            }
        }
        return false;
    }

    void write(DataOutput out) throws IOException {
        out.writeInt(rooms.size());
        for (Room r : rooms) {
            out.writeDouble(r.x);
            out.writeDouble(r.y);
            out.writeDouble(r.z);
            out.writeBoolean(r.shut);
            out.writeInt(r.air.size);
            for (LongMap.Entry<Long> e : new LongMap.Entries<Long>(r.air)) {
                out.writeLong(e.key);
                out.writeLong(e.value);
            }
        }
    }

    void read(DataInput in) throws IOException {
        for (int n = in.readInt(); n > 0; n--) {
            Room r = new Room();
            r.x = in.readDouble();
            r.y = in.readDouble();
            r.z = in.readDouble();
            r.shut = in.readBoolean();
            for (int k = in.readInt(); k > 0; k--) {
                long key = in.readLong();
                r.air.put(key, in.readLong());
            }
            r.lit = 2 * CLOSES;
            r.glow = r.shut ? 1 : 0;
            r.measure();
            rooms.add(r);
        }
    }
}
