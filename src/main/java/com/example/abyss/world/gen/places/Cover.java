package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * How well hidden a spot is: how many of the ways round it and over it run on into the open. Somebody who sleeps where half of them do is seen from all
 * over the shaft.
 */
public final class Cover {

    /** What is seen from further off than this is seen from everywhere. */
    private static final double FAR = 56;

    /** What stops one from seeing further, in blocks of the world. */
    interface Rock {
        boolean at(int x, int y, int z);
    }

    /** Whatever hunts in the shaft looks from its middle, from so far under something and over it; and it makes nothing out from further off than this. */
    private static final double[] FROM = {-60, -20, 2, 25, 60, 120};
    private static final double SIGHT = 1400;
    /** So far round itself a place knows what is in the way. Beyond that it is taken to be open. */
    static final double NEAR = 56;
    /** The cube of a block by which it is told whether one sees through it. */
    private static final int MIDDLE = 2 << 4 | 2 << 2 | 2;

    /** Which way it is asked: from a little down to straight up, evenly over all of that. */
    private static final double DOWN = -0.26;
    private static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));

    private Cover() {
    }

    /**
     * How many of the ways from a spot go on for so many blocks: 0 for a room without a window, 1 for a mountain's top.
     *
     * @param ways how many to try
     */
    static double open(Rock rock, double x, double y, double z, double far, int ways) {
        int free = 0;
        for (int k = 0; k < ways; k++) {
            double up = DOWN + (1 - DOWN) * (k + 0.5) / ways;
            double c = Math.sqrt(1 - up * up);
            free += sees(rock, x, y, z, c * Math.cos(k * GOLDEN), up, c * Math.sin(k * GOLDEN), far) ? 1 : 0;
        }
        return free / (double) ways;
    }

    /** Whether nothing is in the way for so many blocks. */
    static boolean sees(Rock rock, double x, double y, double z, double dx, double dy, double dz, double far) {
        for (double t = 1; t < far; t += 0.7) {
            if (rock.at((int) Math.floor(x + dx * t), (int) Math.floor(y + dy * t), (int) Math.floor(z + dz * t))) {
                return false;
            }
        }
        return true;
    }

    /** On which side of somebody who looks out of there the middle of the abyss is, in the frame of what they are in: 1 for its right. */
    static int middle(double x, double z, double facing) {
        return z * Math.cos(facing) - x * Math.sin(facing) >= 0 ? 1 : -1;
    }

    /** Whether a spot can be seen from the middle of the abyss. */
    static boolean shown(Rock rock, double x, double y, double z) {
        if (Math.hypot(x, z) > SIGHT) {
            return false;
        }
        for (double up : FROM) {
            double far = Math.sqrt(x * x + up * up + z * z);
            if (sees(rock, x, y, z, -x / far, up / far, -z / far, Math.min(NEAR, far))) {
                return true;
            }
        }
        return false;
    }

    /**
     * How many blocks of what was built can be seen from there, as it stands, of so many at most that are looked at. What lies in the mouth of a hollow doesn't count, for that is rock that came down, and
     * maybe a pole; nor does rock that somebody left standing where they dug.
     *
     * @param ground what was there before
     * @param rock   all that is in the way now, the place itself too
     * @param spots  at how many of its blocks it is looked at
     */
    static int shown(List<Canvas.Piece> pieces, Place.Mouth mouth, Canvas ground, Rock rock, int spots) {
        List<int[]> built = new ArrayList<>();
        for (Canvas.Piece q : pieces) {
            int from = 0;
            for (int k = 0; k < q.keys().length; k++) {
                int i = q.keys()[k];
                int x = q.cx() << 5 | i & 31;
                int y = q.cy() << 5 | i >> 10;
                int z = q.cz() << 5 | i >> 5 & 31;
                boolean fine = q.ids()[k] == VoxelType.FINE.id();
                boolean theirs = false;
                for (int c = 0; c < FineBlocks.CUBES && !theirs; c++) {
                    int id = fine ? q.cubes()[from + c] : q.ids()[k];
                    theirs = !Canvas.soft(id) && (mouth != null && !mouth.dug() || id != ground.was(4 * x + (c & 3), 4 * y + (c >> 4), 4 * z + (c >> 2 & 3)));
                }
                from += fine ? FineBlocks.CUBES : 0;
                if (theirs && (mouth == null || mouth.inside(x + 0.5, y, z + 0.5))) {
                    built.add(new int[]{x, y, z});
                }
            }
        }
        int n = Math.min(spots, built.size());
        int seen = 0;
        for (int k = 0; k < n; k++) {
            int[] at = built.get((int) ((k + 0.5) * built.size() / n));
            seen += shown(rock, at[0] + 0.5, at[1] + 0.5, at[2] + 0.5) ? 1 : 0;
        }
        return seen;
    }

    /** The same for a place that is there, with leaves and fungus in the way as well: whoever builds doesn't count on those, but they do hide it. */
    public static int shown(Place p, ProceduralGenerator generator, int spots) {
        Set<Long> stands = new HashSet<>();
        Set<Long> gone = new HashSet<>();
        for (Canvas.Piece q : p.pieces) {
            int from = 0;
            for (int k = 0; k < q.keys().length; k++) {
                int i = q.keys()[k];
                boolean fine = q.ids()[k] == VoxelType.FINE.id();
                int id = fine ? q.cubes()[from + MIDDLE] : q.ids()[k];
                from += fine ? FineBlocks.CUBES : 0;
                (VoxelType.isSolid(id) ? stands : gone).add(key(q.cx() << 5 | i & 31, q.cy() << 5 | i >> 10, q.cz() << 5 | i >> 5 & 31));
            }
        }
        Canvas on = round(p, generator, Places.REACH + (int) NEAR + 1);
        return shown(p.pieces, p.mouth, on, (a, b, c) -> {
            long key = key(a, b, c);
            return stands.contains(key) || !gone.contains(key) && VoxelType.isSolid(on.was(4 * a + 2, 4 * b + 2, 4 * c + 2));
        }, spots);
    }

    /** The ground round a place as it was made. */
    private static Canvas round(Place p, ProceduralGenerator generator, int r) {
        int x = (int) p.x;
        int y = (int) p.y;
        int z = (int) p.z;
        return new Canvas(generator::ground, generator.scratch(), x - r, y - r, z - r, x + r, y + r, z + r);
    }

    /**
     * How open a place lies that is there, from all over it: rock hides it and so do leaves, but nothing that it is built of.
     *
     * @param spots from how many of its blocks it is looked at
     */
    public static double open(Place p, ProceduralGenerator generator, int spots, int ways) {
        Set<Long> own = new HashSet<>();
        List<int[]> built = new ArrayList<>();
        for (Canvas.Piece q : p.pieces) {
            for (int k = 0; k < q.keys().length; k++) {
                int i = q.keys()[k];
                int[] at = {q.cx() << 5 | i & 31, q.cy() << 5 | i >> 10, q.cz() << 5 | i >> 5 & 31};
                own.add(key(at[0], at[1], at[2]));
                if (q.ids()[k] == VoxelType.FINE.id() || VoxelType.isSolid(q.ids()[k])) {
                    built.add(at);
                }
            }
        }
        Canvas on = round(p, generator, Places.REACH + (int) FAR + 1);
        Rock rock = (a, b, c) -> !own.contains(key(a, b, c)) && VoxelType.isSolid(on.was(4 * a + 2, 4 * b + 2, 4 * c + 2));
        double sum = 0;
        int n = Math.min(spots, built.size());
        for (int k = 0; k < n; k++) {
            int[] at = built.get((int) ((k + 0.5) * built.size() / n));
            sum += open(rock, at[0] + 0.5, at[1] + 0.5, at[2] + 0.5, FAR, ways);
        }
        return n == 0 ? 0 : sum / n;
    }

    private static long key(int x, int y, int z) {
        return (x & 0x1FFFFFL) << 42 | (y & 0x1FFFFFL) << 21 | z & 0x1FFFFFL;
    }
}
