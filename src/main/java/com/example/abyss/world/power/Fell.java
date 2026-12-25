package com.example.abyss.world.power;

import com.example.abyss.entity.Body;
import com.example.abyss.world.World;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A piece of the world that was cut loose and comes down in one: a tree goes over round the edge it stands on, faster and faster, and what has nothing under it falls.
 * Where it comes to lie it is part of the world again, turned as it lies, quarter cube by quarter cube; what was too hard a landing for comes off it as rubble.
 */
public final class Fell {

    /** One block of it as it was: whole, or the cubes of it that came along. */
    record Block(int x, int y, int z, byte[] cubes, VoxelType whole, boolean soft) {

        static Block of(int x, int y, int z, byte[] cubes, boolean soft) {
            byte first = cubes[0];
            boolean all = first != 0;
            for (int i = 1; i < cubes.length && all; i++) {
                all = cubes[i] == first;
            }
            return new Block(x, y, z, cubes, all ? VoxelType.byId(first & 0xFF) : null, soft);
        }

        int cube(int sub) {
            return cubes[sub] & 0xFF;
        }
    }

    /** One cube to draw: where its middle is from the point the piece turns round, before it is turned; half its width; and what it is. */
    public record Seen(float x, float y, float z, float half, VoxelType type, int seed) {
    }

    /** So many of its places are looked at for whether they meet something. */
    private static final int FEELS = 260;
    /** How many blocks a tick turns back into world. */
    private static final int LAYS = 900;
    private static final double LONGEST = 25;
    /** How many ticks what is all world again is still drawn as it lay. */
    private static final int SEEN = 5;

    private final World world;
    final List<Block> blocks;
    private final Map<Long, Block> at = new HashMap<>();
    private final List<Seen> seen = new ArrayList<>();
    /** Places on it that feel for the ground, from the point it turns round. */
    private final List<float[]> feels = new ArrayList<>();
    /** Where the point it turns round was, and is. */
    private final double fromX;
    private final double fromY;
    private final double fromZ;
    public double x;
    public double y;
    public double z;
    /** Which way it goes over, level, and how far it has, in radians. */
    private final double gx;
    private final double gz;
    public double over;
    private double spin;
    private double vx;
    private double vy;
    private double vz;
    /** How far it still has to come down onto what it was cut off, in blocks, and how fast it does. */
    private double sinks = 0.2;
    private double sunk;
    /** Whether it still stands on its edge. */
    private boolean tips;
    private int lain;
    /** How high its middle is over the edge, and how far its furthest end is from it. */
    private final double middle;
    private final double long_;
    private double age;
    /** What is left to do of lying down, or null while it moves. */
    private ArrayDeque<long[]> lays;
    private double hard;
    private boolean rock;

    /** @param over the point it goes over at and which way, or NaN first if nothing is under it */
    Fell(World world, List<Block> blocks, double[] over) {
        this.world = world;
        this.blocks = blocks;
        double mx = 0;
        double my = 0;
        double mz = 0;
        int woody = 0;
        for (Block b : blocks) {
            mx += b.x + 0.5;
            my += b.y + 0.5;
            mz += b.z + 0.5;
            at.put(Slice.key(b.x, b.y, b.z), b);
            int id = b.whole == null ? 0 : b.whole.id();
            woody += b.soft || id == VoxelType.BARK.id() || id == VoxelType.WOOD.id() || id == VoxelType.DEADWOOD.id() || id == VoxelType.ROTWOOD.id() || b.whole == null ? 1 : 0;
        }
        rock = woody * 2 < blocks.size();
        mx /= blocks.size();
        my /= blocks.size();
        mz /= blocks.size();
        tips = !Double.isNaN(over[0]);
        fromX = x = tips ? over[0] : mx;
        fromY = y = tips ? over[1] : my;
        fromZ = z = tips ? over[2] : mz;
        gx = over[3];
        gz = over[4];
        middle = Math.max(0.5, my - fromY);
        spin = tips ? 0.2 + 0.4 / middle : rock ? 0.12 : 0.3;
        double far = 1;
        for (Block b : blocks) {
            far = Math.max(far, Math.sqrt(sq(b.x + 0.5 - fromX) + sq(b.y + 0.5 - fromY) + sq(b.z + 0.5 - fromZ)));
        }
        long_ = far;
        sees();
        feels();
    }

    private static double sq(double v) {
        return v * v;
    }

    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /** What of it is to be seen from outside: whole blocks as one, and the rest cube by cube. */
    private void sees() {
        for (Block b : blocks) {
            int seed = (b.x * 73856093 ^ b.y * 19349663 ^ b.z * 83492791) & 4095;
            if (b.whole != null) {
                boolean open = false;
                for (int[] s : SIDES) {
                    Block n = at.get(Slice.key(b.x + s[0], b.y + s[1], b.z + s[2]));
                    open |= n == null || n.whole == null || n.soft && !b.soft;
                }
                if (open) {
                    seen.add(new Seen((float) (b.x + 0.5 - fromX), (float) (b.y + 0.5 - fromY), (float) (b.z + 0.5 - fromZ), 0.5f, b.whole, seed));
                }
                continue;
            }
            for (int s = 0; s < FineBlocks.CUBES; s++) {
                if (b.cubes[s] == 0) {
                    continue;
                }
                int cx = b.x * 4 + s % 4;
                int cz = b.z * 4 + s / 4 % 4;
                int cy = b.y * 4 + s / 16;
                boolean open = false;
                for (int[] d : SIDES) {
                    open |= cube(cx + d[0], cy + d[1], cz + d[2]) == 0;
                }
                if (open) {
                    seen.add(new Seen((float) ((cx + 0.5) / 4 - fromX), (float) ((cy + 0.5) / 4 - fromY), (float) ((cz + 0.5) / 4 - fromZ), 0.125f,
                            VoxelType.byId(b.cube(s)), seed + s));
                }
            }
        }
    }

    /** The middles of the faces it shows, a little within: they touch first. */
    private void feels() {
        List<float[]> all = new ArrayList<>();
        for (Block b : blocks) {
            if (b.soft) {
                continue;
            }
            for (int[] d : SIDES) {
                if (at.containsKey(Slice.key(b.x + d[0], b.y + d[1], b.z + d[2])) && !at.get(Slice.key(b.x + d[0], b.y + d[1], b.z + d[2])).soft) {
                    continue;
                }
                float[] p = {(float) (b.x + 0.5 + d[0] * 0.42 - fromX), (float) (b.y + 0.5 + d[1] * 0.42 - fromY), (float) (b.z + 0.5 + d[2] * 0.42 - fromZ)};
                boolean there = b.whole != null || cube((int) Math.floor((p[0] + fromX) * 4), (int) Math.floor((p[1] + fromY) * 4), (int) Math.floor((p[2] + fromZ) * 4)) != 0;
                if (there && (!tips || p[0] * p[0] + p[1] * p[1] + p[2] * p[2] > 3.5)) {
                    all.add(p);
                }
            }
        }
        if (all.isEmpty()) {
            Block b = blocks.getFirst();
            all.add(new float[]{(float) (b.x + 0.5 - fromX), (float) (b.y + 0.5 - fromY), (float) (b.z + 0.5 - fromZ)});
        }
        double every = Math.max(1, all.size() / (double) FEELS);
        for (double i = 0; i < all.size(); i += every) {
            feels.add(all.get((int) i));
        }
    }

    /** What it is made of at a quarter cube of the world as it was; 0 for nothing. */
    private int cube(int cx, int cy, int cz) {
        Block b = at.get(Slice.key(cx >> 2, cy >> 2, cz >> 2));
        return b == null ? 0 : b.cube(FineBlocks.sub(cx & 3, cy & 3, cz & 3));
    }

    /** What is to be seen of it. */
    public List<Seen> seen() {
        return seen;
    }

    /** How it is turned: a quaternion, about a level line square to the way it goes over. */
    public float[] turn() {
        double s = Math.sin(over / 2);
        return new float[]{(float) (gz * s), 0, (float) (-gx * s), (float) Math.cos(over / 2)};
    }

    /** Where a place on it, from the point it turns round, is now. */
    private double[] where(double px, double py, double pz) {
        double ahead = px * gx + pz * gz;
        double side = -px * gz + pz * gx;
        double c = Math.cos(over);
        double s = Math.sin(over);
        double a = ahead * c + py * s;
        return new double[]{x + a * gx - side * gz, y + py * c - ahead * s, z + a * gz + side * gx};
    }

    /** Which quarter cube of the world as it was is at a place now; into {@code to}. */
    private void was(double wx, double wy, double wz, int[] to) {
        double px = wx - x;
        double py = wy - y;
        double pz = wz - z;
        double ahead = px * gx + pz * gz;
        double side = -px * gz + pz * gx;
        double c = Math.cos(over);
        double s = Math.sin(over);
        double a = ahead * c - py * s;
        to[0] = (int) Math.floor((fromX + a * gx - side * gz) * 4);
        to[1] = (int) Math.floor((fromY + ahead * s + py * c) * 4);
        to[2] = (int) Math.floor((fromZ + a * gz + side * gx) * 4);
    }

    /** How fast it comes down on a place, in blocks a second; 0 if nothing hard of it is there. */
    public double strikes(double wx, double wy, double wz) {
        if (lays != null || Math.abs(wx - x) > long_ + 1 || Math.abs(wy - y) > long_ + 1 || Math.abs(wz - z) > long_ + 1) {
            return 0;
        }
        int[] c = new int[3];
        was(wx, wy, wz, c);
        int cube = cube(c[0], c[1], c[2]);
        if (cube == 0 || Slice.soft(cube)) {
            return 0;
        }
        return Math.max(0.01, tips ? spin * Math.sqrt(sq(wx - x) + sq(wy - y) + sq(wz - z)) : Math.abs(vy) + spin);
    }

    /** How heavy it is, in blocks of rock. */
    public double weight() {
        return blocks.size() * (rock ? 1 : 0.4);
    }

    /** One tick. False once it is all world again. */
    boolean tick(float dt, Powers powers, Debris debris) {
        if (lays != null) {
            // It is drawn for a moment longer, until the blocks it has become are: or it would be gone for the blink between.
            return lay(powers, debris) || ++lain < SEEN;
        }
        age += dt;
        if (tips && sinks > 0) {
            // Down onto what it was cut off, by as much as the blade took out: that is there to be seen long before it leans.
            sunk += Body.GRAVITY * dt;
            double by = Math.min(sinks, sunk * dt);
            y -= by;
            sinks -= by;
            if (meets() > feels.size() / 50) {
                y += by;
                sinks = 0;
            }
        }
        double g = Body.GRAVITY * Debris.weight(y + middle);
        if (tips) {
            spin += 0.75 * g / Math.max(1, middle) * Math.sin(Math.max(0.05, over)) * dt;
            over += spin * dt;
            if (over > 1.9) {
                // Over the edge altogether: from here it falls, and turns on.
                tips = false;
                vx = gx * spin * middle * 0.4;
                vz = gz * spin * middle * 0.4;
                vy = -spin * middle * 0.6;
                spin = Math.min(spin, 1.6);
            }
        } else {
            vy = Math.max(vy - g * dt, -Body.TERMINAL_VELOCITY);
            x += vx * dt;
            y += vy * dt;
            z += vz * dt;
            over += spin * dt;
        }
        int met = 0;
        int gone = 0;
        for (float[] p : feels) {
            double[] w = where(p[0], p[1], p[2]);
            int bx = (int) Math.floor(w[0]);
            int by = (int) Math.floor(w[1]);
            int bz = (int) Math.floor(w[2]);
            int cube = world.getCube(bx, by, bz, FineBlocks.sub((int) ((w[0] - bx) * 4) & 3, (int) ((w[1] - by) * 4) & 3, (int) ((w[2] - bz) * 4) & 3));
            if (cube == World.UNLOADED) {
                gone++;
            } else if (VoxelType.isSolid(cube) && !Slice.soft(cube)) {
                met++;
            }
        }
        if (gone * 2 > feels.size()) {
            crumbles(debris, 240); // out of what is loaded: what is left of it goes on down as rubble
            return false;
        }
        double fast = tips ? spin * long_ * 0.8 : Math.abs(vy);
        if (met > Math.max(0, feels.size() / 50) && (age > 0.25 || !tips && age > 0.1) || age > LONGEST) {
            hard = fast;
            comesDown(powers, debris);
        }
        return true;
    }

    /** How many of the places it feels with are in something hard. */
    private int meets() {
        int met = 0;
        for (float[] p : feels) {
            double[] w = where(p[0], p[1], p[2]);
            int bx = (int) Math.floor(w[0]);
            int by = (int) Math.floor(w[1]);
            int bz = (int) Math.floor(w[2]);
            int cube = world.getCube(bx, by, bz, FineBlocks.sub((int) ((w[0] - bx) * 4) & 3, (int) ((w[1] - by) * 4) & 3, (int) ((w[2] - bz) * 4) & 3));
            met += cube != World.UNLOADED && VoxelType.isSolid(cube) && !Slice.soft(cube) ? 1 : 0;
        }
        return met;
    }

    /** It has met the ground: from now on it is laid down. */
    private void comesDown(Powers powers, Debris debris) {
        Block one = blocks.getFirst();
        double[] m = where(gx * 0, tips ? Math.min(long_, middle) : 0, 0);
        powers.comesDown(one.whole == null ? VoxelType.byId(first(one)) : one.whole, m[0], m[1], m[2], (float) Math.min(1, 0.3 + hard / 18 + blocks.size() / 2500.0));
        // Dust and chips from under it, as if from many places and not a ring.
        for (int i = 0; i < Math.min(90, 10 + blocks.size() / 6); i++) {
            float[] p = feels.isEmpty() ? new float[3] : feels.get(debris.dice(feels.size()));
            double[] w = where(p[0], p[1], p[2]);
            debris.add(i % 3 == 0 ? Debris.Kind.CHIP : Debris.Kind.DUST, one.whole == null ? VoxelType.byId(first(one)) : Debris.loose(one.whole), w[0], w[1], w[2],
                    (debris.dice(100) - 50) * 0.05f, 0.5f + debris.dice(30) * 0.06f, (debris.dice(100) - 50) * 0.05f);
        }
        Set<Long> to = new HashSet<>();
        lays = new ArrayDeque<>();
        List<long[]> all = new ArrayList<>();
        for (Block b : blocks) {
            double[] w = where(b.x + 0.5 - fromX, b.y + 0.5 - fromY, b.z + 0.5 - fromZ);
            for (int by = (int) Math.floor(w[1] - 0.8); by <= Math.floor(w[1] + 0.8); by++) {
                for (int bz = (int) Math.floor(w[2] - 0.8); bz <= Math.floor(w[2] + 0.8); bz++) {
                    for (int bx = (int) Math.floor(w[0] - 0.8); bx <= Math.floor(w[0] + 0.8); bx++) {
                        if (to.add(Slice.key(bx, by, bz))) {
                            all.add(new long[]{bx, by, bz});
                        }
                    }
                }
            }
        }
        all.sort((a, b) -> Long.compare(a[1], b[1])); // from below
        lays.addAll(all);
    }

    private static int first(Block b) {
        for (byte c : b.cubes) {
            if (c != 0) {
                return c & 0xFF;
            }
        }
        return VoxelType.STONE.id();
    }

    private boolean lay(Powers powers, Debris debris) {
        int[] was = new int[3];
        byte[] cubes = new byte[FineBlocks.CUBES];
        for (int n = 0; n < LAYS && !lays.isEmpty(); n++) {
            long[] b = lays.poll();
            int bx = (int) b[0];
            int by = (int) b[1];
            int bz = (int) b[2];
            int block = world.getBlock(bx, by, bz);
            if (block == World.UNLOADED || block == VoxelType.CORE.id() || powers.taken(bx, by, bz)) {
                continue;
            }
            boolean fine = block == VoxelType.FINE.id();
            if (!fine && VoxelType.isSolid(block) && !Slice.soft(block)) {
                continue;
            }
            // How it came down broke some of it: in clumps, more of rock, and most of its leaves.
            double breaks = (rock ? 0.04 : 0.008) * Math.max(0, hard - 5);
            boolean broke = clump(bx, by, bz, 0.31) < Math.min(rock ? 0.55 : 0.25, breaks);
            int lost = 0;
            int of = 0;
            boolean bare = clump(bx, by, bz, 0.47) < 0.6;
            int put = 0;
            boolean same = true;
            for (int s = 0; s < FineBlocks.CUBES; s++) {
                int there = fine ? world.getCube(bx, by, bz, s) : VoxelType.isSolid(block) ? block : 0;
                cubes[s] = (byte) (VoxelType.isSolid(there) ? there : 0);
                if (cubes[s] == 0 || Slice.soft(there)) {
                    was(bx + (s % 4 + 0.5) / 4, by + (s / 16 + 0.5) / 4, bz + (s / 4 % 4 + 0.5) / 4, was);
                    int mine = cube(was[0], was[1], was[2]);
                    boolean soft = Slice.soft(mine);
                    if (mine != 0 && !(soft ? bare || cubes[s] != 0 : broke)) {
                        cubes[s] = (byte) mine;
                        put++;
                    } else if (mine != 0 && !soft) {
                        lost++;
                        of = mine;
                    }
                }
                same &= cubes[s] == cubes[0];
            }
            for (int k = lost >= 24 && rock ? 1 : lost / 14; k > 0; k--) {
                debris.add(rock && lost >= 24 ? Debris.Kind.RUBBLE : Debris.Kind.CHIP, Debris.loose(VoxelType.byId(of)), bx + 0.5, by + 0.6, bz + 0.5,
                        (debris.dice(100) - 50) * 0.04f, 1 + debris.dice(30) * 0.08f, (debris.dice(100) - 50) * 0.04f);
            }
            if (put > 0 && (same ? world.setBlock(bx, by, bz, VoxelType.byId(cubes[0] & 0xFF)) : world.change(bx, by, bz, VoxelType.FINE, cubes.clone(), WorldEdits.BY_HAND, world.age()))) {
                powers.changed(bx, by, bz);
            }
        }
        return !lays.isEmpty();
    }

    /** 0 to 1, the same over a hand's breadth of blocks. */
    private static double clump(int x, int y, int z, double fine) {
        double a = Math.sin(x * fine * 2.1 + z * 1.3 * fine) + Math.sin(y * fine * 2.7 + x * fine * 0.9 + 1.7) + Math.sin(z * fine * 2.3 - y * fine * 1.1 + 4.1);
        int h = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        return Math.clamp(0.5 + a / 6 + ((h >>> 8 & 255) / 255.0 - 0.5) * 0.35, 0, 1);
    }

    /** It comes apart where it is: so many pieces of it fall on by themselves. */
    void crumbles(Debris debris, int most) {
        if (lain > 0) {
            return; // it is world already
        }
        int every = 1 + blocks.size() / most;
        for (int i = 0; i < blocks.size(); i += every) {
            Block b = blocks.get(i);
            if (!b.soft) {
                double[] w = where(b.x + 0.5 - fromX, b.y + 0.5 - fromY, b.z + 0.5 - fromZ);
                debris.add(Debris.Kind.RUBBLE, b.whole == null ? VoxelType.byId(first(b)) : b.whole, w[0], w[1], w[2], (float) vx, (float) vy, (float) vz);
            }
        }
    }
}
