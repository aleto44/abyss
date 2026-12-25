package com.example.abyss.world.power;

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
 * What a blade that nothing stops does to the world: it takes out the quarter cubes it goes through, so that a thin slit stays, and then sees whether
 * anything hangs on nothing any more. What does comes loose as one piece ({@link Fell}). Only the core stands up to it. Main thread only.
 */
public final class Slice {

    /** How thick a slit is: one quarter cube, wherever the blade goes through the grid. */
    private static final double THICK = 0.27;
    /** So many whole blocks or bits of one hang together before it counts as the rock itself, that nothing brings down. */
    private static final int MOST = 7000;
    /** How far from the wood its leaves go along with it. */
    private static final int LEAFY = 6;

    /** What a cut did: how many cubes it took out, what most of them were, and where the first was. */
    public record Done(int cubes, VoxelType of, double x, double y, double z, List<Fell> freed) {
        public boolean any() {
            return cubes > 0;
        }
    }

    private final World world;
    private final Powers powers;

    Slice(World world, Powers powers) {
        this.world = world;
        this.powers = powers;
    }

    /**
     * A blade goes round somebody: from a point, in the plane of two directions square to each other, from one angle to another off the first.
     *
     * @param near how far from the point it begins, and {@code far} how far it reaches, in blocks
     * @param push which way it pushes what it frees, level, of length one
     */
    public Done fan(double x, double y, double z, float[] f, float[] d, double from, double to, double near, double far, float[] push) {
        Done done = opens(x, y, z, f, d, from, to, near, far);
        return new Done(done.cubes, done.of, done.x, done.y, done.z, loosens(push));
    }

    /**
     * The same for a part of the way a blade goes, as far as it has got: the slit is there at once, and nothing comes loose until {@link #loosens} says that the blade
     * is through.
     */
    public Done opens(double x, double y, double z, float[] f, float[] d, double from, double to, double near, double far) {
        // Square to both: how far off the plane something is.
        double nx = f[1] * d[2] - f[2] * d[1];
        double ny = f[2] * d[0] - f[0] * d[2];
        double nz = f[0] * d[1] - f[1] * d[0];
        double x0 = x;
        double x1 = x;
        double y0 = y;
        double y1 = y;
        double z0 = z;
        double z1 = z;
        for (int i = 0; i <= 8; i++) {
            double a = from + (to - from) * i / 8;
            double c = Math.cos(a) * (far + TEARS);
            double s = Math.sin(a) * (far + TEARS);
            x0 = Math.min(x0, x + f[0] * c + d[0] * s);
            x1 = Math.max(x1, x + f[0] * c + d[0] * s);
            y0 = Math.min(y0, y + f[1] * c + d[1] * s);
            y1 = Math.max(y1, y + f[1] * c + d[1] * s);
            z0 = Math.min(z0, z + f[2] * c + d[2] * s);
            z1 = Math.max(z1, z + f[2] * c + d[2] * s);
        }
        return takes(x0 - 0.3, y0 - 0.3, z0 - 0.3, x1 + 0.3, y1 + 0.3, z1 + 0.3, (px, py, pz) -> {
            double ox = px - x;
            double oy = py - y;
            double oz = pz - z;
            if (Math.abs(ox * nx + oy * ny + oz * nz) > THICK / 2) {
                return false;
            }
            double ahead = ox * f[0] + oy * f[1] + oz * f[2];
            double side = ox * d[0] + oy * d[1] + oz * d[2];
            double r = Math.hypot(ahead, side);
            if (r < near || r > far + TEARS) {
                return false;
            }
            if (r > far) {
                // Out of its reach. But if there is nothing behind that any more, it was a sliver, and nothing hangs on by one: that tears.
                double k = (far + TEARS + 0.15) / r;
                if (open(x + ox * k, y + oy * k, z + oz * k) != Boolean.TRUE) {
                    return false;
                }
            }
            double a = Math.atan2(side, ahead);
            // A little to each side of the way it went on this time, so that no crumb stays between two steps.
            double wide = 0.14 / Math.max(0.3, r);
            return a > from - wide && a < to + wide;
        });
    }

    /** How thick a rest at the end of a cut tears by itself. */
    private static final double TEARS = 0.4;

    /** Whether there is nothing solid at a place; null if nobody knows. */
    private Boolean open(double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        int block = world.getBlock(bx, by, bz);
        if (block == World.UNLOADED) {
            return null;
        }
        if (block != VoxelType.FINE.id()) {
            return !matter(block);
        }
        int sub = (int) ((x - bx) * 4) + 4 * (int) ((z - bz) * 4) + 16 * (int) ((y - by) * 4);
        return !VoxelType.isSolid(world.getCube(bx, by, bz, sub));
    }

    /** Which places a cut goes through. */
    public interface Through {
        boolean at(double x, double y, double z);
    }

    /** Takes out every quarter cube within a box whose middle something goes through, and lets fall what hangs on nothing then. */
    public Done cut(double x0, double y0, double z0, double x1, double y1, double z1, Through what, float[] push) {
        Done done = takes(x0, y0, z0, x1, y1, z1, what);
        return new Done(done.cubes, done.of, done.x, done.y, done.z, loosens(push));
    }

    /** Where something was cut since last it was looked what hangs on nothing. */
    private final List<int[]> opened = new ArrayList<>();

    /** Whether something was cut, and nobody has looked yet what hangs on nothing now. */
    public boolean waits() {
        return !opened.isEmpty();
    }

    /** Lets fall what hangs on nothing after all that was cut since the last time. */
    public List<Fell> loosens(float[] push) {
        if (opened.isEmpty()) {
            return List.of();
        }
        List<int[]> at = List.copyOf(opened);
        opened.clear();
        List<Fell> freed = loosened(at, push);
        for (int[] t : at) {
            powers.changed(t[0], t[1], t[2]);
        }
        return freed;
    }

    private Done takes(double x0, double y0, double z0, double x1, double y1, double z1, Through what) {
        int cubes = 0;
        VoxelType first = null;
        double hx = 0;
        double hy = 0;
        double hz = 0;
        List<int[]> touched = new ArrayList<>();
        byte[] left = new byte[FineBlocks.CUBES];
        for (int by = (int) Math.floor(y0); by <= Math.floor(y1); by++) {
            for (int bz = (int) Math.floor(z0); bz <= Math.floor(z1); bz++) {
                for (int bx = (int) Math.floor(x0); bx <= Math.floor(x1); bx++) {
                    int block = world.getBlock(bx, by, bz);
                    if (!matter(block)) {
                        continue;
                    }
                    int gone = 0;
                    int stays = 0;
                    for (int s = 0; s < FineBlocks.CUBES; s++) {
                        int cube = block == VoxelType.FINE.id() ? world.getCube(bx, by, bz, s) : block;
                        left[s] = (byte) cube;
                        if (!VoxelType.isSolid(cube)) {
                            continue;
                        }
                        double px = bx + (s % 4 + 0.5) / 4;
                        double pz = bz + (s / 4 % 4 + 0.5) / 4;
                        double py = by + (s / 16 + 0.5) / 4;
                        if (cube != VoxelType.CORE.id() && what.at(px, py, pz)) {
                            left[s] = (byte) VoxelType.AIR.id();
                            gone++;
                            if (first == null) {
                                first = VoxelType.byId(cube);
                                hx = px;
                                hy = py;
                                hz = pz;
                            }
                        } else {
                            stays++;
                        }
                    }
                    if (gone == 0) {
                        continue;
                    }
                    cubes += gone;
                    boolean changed = stays == 0 ? world.setBlock(bx, by, bz, VoxelType.AIR) : world.change(bx, by, bz, VoxelType.FINE, left.clone(), WorldEdits.BY_HAND, world.age());
                    if (changed) {
                        touched.add(new int[]{bx, by, bz});
                    }
                }
            }
        }
        opened.addAll(touched);
        return new Done(cubes, first, hx, hy, hz, List.of());
    }

    /**
     * Everything within a box whose middle something goes through is gone, for good: rock, wood, water. Nothing ever grows over it, since the time it became that
     * never comes to an end, and nothing that hung on it falls by the rules of a cut, for there would be far too much of it at once: only what is loose already does.
     */
    public int unmakes(double x0, double y0, double z0, double x1, double y1, double z1, Through what) {
        int cubes = 0;
        List<int[]> touched = new ArrayList<>();
        byte[] left = new byte[FineBlocks.CUBES];
        for (int by = (int) Math.floor(y0); by <= Math.floor(y1); by++) {
            for (int bz = (int) Math.floor(z0); bz <= Math.floor(z1); bz++) {
                for (int bx = (int) Math.floor(x0); bx <= Math.floor(x1); bx++) {
                    int block = world.getBlock(bx, by, bz);
                    if (block == World.UNLOADED || block == VoxelType.AIR.id()) {
                        continue;
                    }
                    int gone = 0;
                    for (int s = 0; s < FineBlocks.CUBES; s++) {
                        int cube = block == VoxelType.FINE.id() ? world.getCube(bx, by, bz, s) : block;
                        left[s] = (byte) cube;
                        if (cube != VoxelType.AIR.id() && what.at(bx + (s % 4 + 0.5) / 4, by + (s / 16 + 0.5) / 4, bz + (s / 4 % 4 + 0.5) / 4)) {
                            left[s] = (byte) VoxelType.AIR.id();
                            gone++;
                        }
                    }
                    if (gone == 0) {
                        continue;
                    }
                    boolean all = gone == FineBlocks.CUBES || VoxelType.isWater(block) || block != VoxelType.FINE.id() && !VoxelType.isSolid(block);
                    // What was open air within a block of cubes before stays that; a whole block that is gone is noted as air.
                    boolean empty = all;
                    if (!all) {
                        empty = true;
                        for (byte c : left) {
                            empty &= c == VoxelType.AIR.id();
                        }
                    }
                    if (empty ? world.change(bx, by, bz, VoxelType.AIR, null, WorldEdits.BY_HAND, NEVER) : world.change(bx, by, bz, VoxelType.FINE, left.clone(), WorldEdits.BY_HAND, NEVER)) {
                        cubes += gone;
                        touched.add(new int[]{bx, by, bz});
                    }
                }
            }
        }
        for (int[] t : touched) {
            powers.changed(t[0], t[1], t[2]);
        }
        return cubes;
    }

    /** When something was undone that never comes back: so far ahead that nothing ever gets as old. */
    public static final double NEVER = 1e15;

    // ------------------------------------------------------------------ what hangs on nothing

    static boolean matter(int block) {
        return block != World.UNLOADED && block != VoxelType.CORE.id() && (VoxelType.isSolid(block) || block == VoxelType.FINE.id());
    }

    /** What holds nothing up, and only goes along with what it grows on. */
    public static boolean soft(int id) {
        return id == VoxelType.LEAVES.id() || id == VoxelType.VINE.id() || id == VoxelType.SILK.id() || id == VoxelType.CROP.id();
    }

    /** The parts of a fine block that hang together, 1 up for each cube; 0 for what is empty or soft. */
    private byte[] parts(int x, int y, int z) {
        byte[] at = new byte[FineBlocks.CUBES];
        byte next = 0;
        int[] open = new int[FineBlocks.CUBES];
        for (int s = 0; s < at.length; s++) {
            if (at[s] != 0 || !holds(world.getCube(x, y, z, s))) {
                continue;
            }
            next++;
            int n = 0;
            open[n++] = s;
            at[s] = next;
            while (n > 0) {
                int c = open[--n];
                for (int side = 0; side < 6; side++) {
                    int o = beside(c, side);
                    if (o >= 0 && at[o] == 0 && holds(world.getCube(x, y, z, o))) {
                        at[o] = next;
                        open[n++] = o;
                    }
                }
            }
        }
        return at;
    }

    private static boolean holds(int cube) {
        return VoxelType.isSolid(cube) && !soft(cube);
    }

    /** The cube beside one within a block, or -1. Sides: +x, -x, +y, -y, +z, -z. */
    private static int beside(int c, int side) {
        int x = c % 4;
        int z = c / 4 % 4;
        int y = c / 16;
        return switch (side) {
            case 0 -> x < 3 ? c + 1 : -1;
            case 1 -> x > 0 ? c - 1 : -1;
            case 2 -> y < 3 ? c + 16 : -1;
            case 3 -> y > 0 ? c - 16 : -1;
            case 4 -> z < 3 ? c + 4 : -1;
            default -> z > 0 ? c - 4 : -1;
        };
    }

    /** The cube across a side, in the next block. */
    private static int across(int c, int side) {
        return switch (side) {
            case 0 -> c - 3;
            case 1 -> c + 3;
            case 2 -> c - 48;
            case 3 -> c + 48;
            case 4 -> c - 12;
            default -> c + 12;
        };
    }

    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    /** The sides, and across the edges: leaves that only touch there hang on by a twig, and don't stay behind in the air. */
    private static final int[][] AROUND = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1},
            {1, 1, 0}, {1, -1, 0}, {-1, 1, 0}, {-1, -1, 0}, {0, 1, 1}, {0, 1, -1}, {0, -1, 1}, {0, -1, -1}, {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1}};
    private static final int[][] FACE = new int[6][16];

    static {
        for (int side = 0; side < 6; side++) {
            int n = 0;
            for (int c = 0; c < FineBlocks.CUBES; c++) {
                if (beside(c, side) < 0) {
                    FACE[side][n++] = c;
                }
            }
        }
    }

    /** One block of a piece, or as much of one as hangs together. */
    private record Bit(int x, int y, int z, byte part) {
    }

    static long key(int x, int y, int z) {
        return (long) (x & 0x1FFFFF) << 42 | (long) (y & 0x1FFFFF) << 21 | z & 0x1FFFFF;
    }

    private final Map<Long, byte[]> labels = new HashMap<>();

    private byte[] label(int x, int y, int z) {
        return labels.computeIfAbsent(key(x, y, z), k -> parts(x, y, z));
    }

    /** What came loose where blocks were cut. */
    List<Fell> loosened(List<int[]> cut, float[] push) {
        labels.clear();
        List<Fell> out = new ArrayList<>();
        Set<Bit> known = new HashSet<>();
        for (int[] c : cut) {
            // Whatever is left of the block, and whatever is beside it.
            List<Bit> from = new ArrayList<>();
            bits(c[0], c[1], c[2], from);
            for (int[] s : SIDES) {
                bits(c[0] + s[0], c[1] + s[1], c[2] + s[2], from);
            }
            for (Bit b : from) {
                if (known.contains(b)) {
                    continue;
                }
                Set<Bit> piece = piece(b, known);
                if (piece != null) {
                    double[] over = stands(piece, push);
                    if (over != null) {
                        out.add(powers.loose(fell(piece, over)));
                    }
                }
            }
        }
        labels.clear();
        return out;
    }

    private void bits(int x, int y, int z, List<Bit> to) {
        int block = world.getBlock(x, y, z);
        if (block == VoxelType.FINE.id()) {
            byte most = 0;
            for (byte b : label(x, y, z)) {
                most = (byte) Math.max(most, b);
            }
            for (byte k = 1; k <= most; k++) {
                to.add(new Bit(x, y, z, k));
            }
        } else if (matter(block) && !soft(block)) {
            to.add(new Bit(x, y, z, (byte) 0));
        }
    }

    /** All that hangs together with a bit, if that is little enough to come loose; null if it is the rock, or was seen to be before. */
    private Set<Bit> piece(Bit from, Set<Bit> known) {
        Set<Bit> piece = new HashSet<>();
        ArrayDeque<Bit> open = new ArrayDeque<>();
        open.add(from);
        piece.add(from);
        boolean rock = false;
        while (!open.isEmpty() && !rock) {
            Bit b = open.poll();
            byte[] own = b.part == 0 ? null : label(b.x, b.y, b.z);
            for (int side = 0; side < 6 && !rock; side++) {
                int nx = b.x + SIDES[side][0];
                int ny = b.y + SIDES[side][1];
                int nz = b.z + SIDES[side][2];
                int block = world.getBlock(nx, ny, nz);
                if (block == World.UNLOADED || block == VoxelType.CORE.id()) {
                    rock = own == null || reaches(own, b.part, side);
                    continue;
                }
                if (block == VoxelType.FINE.id()) {
                    byte[] theirs = label(nx, ny, nz);
                    for (int c : FACE[side]) {
                        byte there = theirs[across(c, side)];
                        if (there != 0 && (own == null || own[c] == b.part)) {
                            Bit n = new Bit(nx, ny, nz, there);
                            if (piece.add(n)) {
                                open.add(n);
                            }
                        }
                    }
                } else if (matter(block) && !soft(block) && (own == null || reaches(own, b.part, side))) {
                    Bit n = new Bit(nx, ny, nz, (byte) 0);
                    if (piece.add(n)) {
                        open.add(n);
                    }
                }
            }
            rock |= piece.size() > MOST || known.contains(b);
        }
        known.addAll(piece);
        return rock ? null : piece;
    }

    private static boolean reaches(byte[] own, byte part, int side) {
        for (int c : FACE[side]) {
            if (own[c] == part) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a piece stays where it is, cut off as it is: squat enough, and what is under it is under its middle. That is null; else where it goes over: the point
     * it turns round and which way, level, or {NaN...} for what has nothing under it at all.
     */
    private double[] stands(Set<Bit> piece, float[] push) {
        double x = 0;
        double y = 0;
        double z = 0;
        int n = 0;
        int cubes = 0;
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (Bit b : piece) {
            x += b.x + 0.5;
            y += b.y + 0.5;
            z += b.z + 0.5;
            low = Math.min(low, b.y);
            high = Math.max(high, b.y);
            n++;
            cubes += b.part == 0 ? 64 : 12;
        }
        x /= n;
        y /= n;
        z /= n;
        if (Debris.weight(y) < 0.1f) {
            return null; // nothing falls there
        }
        // What it rests on: the ground right under it, across the slit.
        double[] rest = {1e9, -1e9, 1e9, -1e9};
        double sx = 0;
        double sz = 0;
        double top = -1e9;
        int rests = 0;
        for (Bit b : piece) {
            byte[] own = b.part == 0 ? null : label(b.x, b.y, b.z);
            for (int c = 0; c < FineBlocks.CUBES; c++) {
                if (own != null ? own[c] != b.part : c >= 16) {
                    continue;
                }
                for (int down = 1; down <= 2; down++) {
                    int cy = b.y * 4 + c / 16 - down;
                    int by = Math.floorDiv(cy, 4);
                    int sub = c % 16 + 16 * Math.floorMod(cy, 4);
                    if (by == b.y ? own == null || own[sub] == b.part : mine(piece, b.x, by, b.z, sub)) {
                        break; // its own
                    }
                    if (holds(world.getCube(b.x, by, b.z, sub))) {
                        double px = b.x + (c % 4 + 0.5) / 4;
                        double pz = b.z + (c / 4 % 4 + 0.5) / 4;
                        rest[0] = Math.min(rest[0], px);
                        rest[1] = Math.max(rest[1], px);
                        rest[2] = Math.min(rest[2], pz);
                        rest[3] = Math.max(rest[3], pz);
                        sx += px;
                        sz += pz;
                        top = Math.max(top, (cy + 1) / 4.0);
                        rests++;
                        break;
                    }
                }
            }
        }
        if (rests == 0) {
            return new double[]{Double.NaN, y, 0, push[0], push[1]};
        }
        double wide = Math.max(0.25, Math.min(rest[1] - rest[0], rest[3] - rest[2]) + 0.25);
        double inX = (rest[1] - rest[0]) * 0.12;
        double inZ = (rest[3] - rest[2]) * 0.12;
        boolean over = x > rest[0] + inX && x < rest[1] - inX && z > rest[2] + inZ && z < rest[3] - inZ;
        if (over && high + 1 - top < 2.4 * wide || cubes < 24 && over) {
            return null;
        }
        sx /= rests;
        sz /= rests;
        // It goes where it leans, and where it was pushed.
        double lean = 1.6 / Math.max(1, y - top);
        double gx = (x - sx) * lean + push[0] * 0.45;
        double gz = (z - sz) * lean + push[1] * 0.45;
        double g = Math.max(1e-6, Math.hypot(gx, gz));
        gx /= g;
        gz /= g;
        double edge = Math.min(Math.abs(gx) < 1e-6 ? 1e9 : ((gx > 0 ? rest[1] : rest[0]) - sx) / gx, Math.abs(gz) < 1e-6 ? 1e9 : ((gz > 0 ? rest[3] : rest[2]) - sz) / gz);
        return new double[]{sx + gx * edge * 0.8, top, sz + gz * edge * 0.8, gx, gz};
    }

    private boolean mine(Set<Bit> piece, int x, int y, int z, int sub) {
        int block = world.getBlock(x, y, z);
        return block == VoxelType.FINE.id() ? label(x, y, z)[sub] != 0 && piece.contains(new Bit(x, y, z, label(x, y, z)[sub])) : piece.contains(new Bit(x, y, z, (byte) 0));
    }

    /** Takes a piece out of the world, with the leaves on it, to fall. */
    private Fell fell(Set<Bit> piece, double[] over) {
        Map<Long, byte[]> cubes = new HashMap<>();
        List<int[]> at = new ArrayList<>();
        for (Bit b : piece) {
            byte[] own = cubes.computeIfAbsent(key(b.x, b.y, b.z), k -> {
                at.add(new int[]{b.x, b.y, b.z});
                return new byte[FineBlocks.CUBES];
            });
            byte[] parts = b.part == 0 ? null : label(b.x, b.y, b.z);
            for (int s = 0; s < own.length; s++) {
                if (parts == null || parts[s] == b.part) {
                    own[s] = (byte) world.getCube(b.x, b.y, b.z, s);
                }
            }
        }
        // Its leaves, as far as they are nearer to it than to any other wood.
        int hard = at.size();
        Map<Long, Integer> far = new HashMap<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        for (int[] b : at) {
            far.put(key(b[0], b[1], b[2]), 0);
            open.add(b);
        }
        List<int[]> leaves = new ArrayList<>();
        while (!open.isEmpty()) {
            int[] b = open.poll();
            int d = far.get(key(b[0], b[1], b[2]));
            for (int[] s : AROUND) {
                int nx = b[0] + s[0];
                int ny = b[1] + s[1];
                int nz = b[2] + s[2];
                int block = world.getBlock(nx, ny, nz);
                long k = key(nx, ny, nz);
                boolean fine = block == VoxelType.FINE.id();
                if (d >= LEAFY || far.containsKey(k) || !fine && !soft(block) || fine && !leafy(nx, ny, nz)) {
                    continue;
                }
                far.put(k, d + 1);
                int[] n = {nx, ny, nz};
                leaves.add(n);
                open.add(n);
            }
        }
        for (int[] b : leaves) {
            byte[] own = new byte[FineBlocks.CUBES];
            for (int s = 0; s < own.length; s++) {
                int cube = world.getCube(b[0], b[1], b[2], s);
                own[s] = soft(cube) ? (byte) cube : 0;
            }
            cubes.put(key(b[0], b[1], b[2]), own);
            at.add(b);
        }
        List<Fell.Block> blocks = new ArrayList<>(at.size());
        for (int i = 0; i < at.size(); i++) {
            int[] b = at.get(i);
            byte[] own = cubes.get(key(b[0], b[1], b[2]));
            takeOut(b[0], b[1], b[2], own);
            blocks.add(Fell.Block.of(b[0], b[1], b[2], own, i >= hard));
        }
        return new Fell(world, blocks, over);
    }

    private boolean leafy(int x, int y, int z) {
        for (int s = 0; s < FineBlocks.CUBES; s++) {
            if (soft(world.getCube(x, y, z, s))) {
                return true;
            }
        }
        return false;
    }

    /** Empties the cubes of a block that go along with a piece. */
    private void takeOut(int x, int y, int z, byte[] own) {
        byte[] left = new byte[FineBlocks.CUBES];
        boolean any = false;
        for (int s = 0; s < left.length; s++) {
            int cube = world.getCube(x, y, z, s);
            left[s] = own[s] != 0 ? 0 : (byte) cube;
            any |= left[s] != 0;
        }
        if (any) {
            world.change(x, y, z, VoxelType.FINE, left, WorldEdits.BY_HAND, world.age());
        } else {
            world.setBlock(x, y, z, VoxelType.AIR);
        }
        powers.changed(x, y, z);
    }
}
