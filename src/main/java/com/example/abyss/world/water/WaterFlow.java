package com.example.abyss.world.water;

import com.badlogic.gdx.utils.LongMap;
import com.badlogic.gdx.utils.LongSet;
import com.example.abyss.world.World;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Water let loose by the player: a small cellular flow that only runs where blocks were changed,
 * and sleeps once the water has settled.
 * <p>
 * Water the world was generated with ({@code WATER}, {@code SEA}, {@code BRINE}) is a source that
 * never runs dry. Open a hole next to it and water flows in, a step every
 * {@value #STEP_SECONDS} s:
 * <ul>
 *   <li>Under water, a block fills at the same level: in the open as a falling column
 *       ({@code FALLING_WATER}), all the way down.</li>
 *   <li>Beside water that rests on something (ground, or water), a block fills one level lower
 *       ({@code WATER}): a source is level {@value #FULL}, so water runs out up to
 *       {@value #FULL} − 1 blocks across a floor from where it lands, thinning as it goes.</li>
 *   <li>Water that lost what fed it (the hole was filled in again) drains away the same way.</li>
 * </ul>
 * Only the blocks next to a change are looked at, each step those next to the last step's
 * changes, so it costs nothing while nothing moves. The levels of flowing water are kept here,
 * not in the chunk; what the flow leaves is ordinary blocks, kept like any other edit.
 */
public final class WaterFlow {

    public static final float STEP_SECONDS = 0.2f;
    /** A source's level; flowing water is one less per block it runs. */
    static final int FULL = 8;
    /** Most blocks looked at in one step, so a flood can't stall a frame. */
    static final int BUDGET = 6000;

    private final World world;
    /** Water that flowed here, and its level ({@link #FULL} for a falling column). */
    private final LongMap<Integer> levels = new LongMap<>();
    private LongSet active = new LongSet();
    private LongSet next = new LongSet();
    private float clock;

    public WaterFlow(World world) {
        this.world = world;
    }

    /** A block changed: it and its neighbours are looked at in the next step. */
    public void wake(int x, int y, int z) {
        next.add(pack(x, y, z));
        next.add(pack(x + 1, y, z));
        next.add(pack(x - 1, y, z));
        next.add(pack(x, y + 1, z));
        next.add(pack(x, y - 1, z));
        next.add(pack(x, y, z + 1));
        next.add(pack(x, y, z - 1));
    }

    /** The level of every block of flowing water, by packed position: for saving. */
    public LongMap<Integer> levels() {
        return levels;
    }

    /** Whether nothing is moving. */
    public boolean asleep() {
        return next.size == 0;
    }

    /** How many blocks hold flowing water. */
    public int flowing() {
        return levels.size;
    }

    /** Advances the flow by the time passed, a step at a time. */
    public void update(float dt) {
        if (next.size == 0) {
            clock = 0f;
            return;
        }
        clock += dt;
        int steps = 0;
        while (clock >= STEP_SECONDS && steps < 3 && next.size > 0) {
            clock -= STEP_SECONDS;
            step();
            steps++;
        }
    }

    /** One step: every block woken since the last is brought up to date. */
    public void step() {
        LongSet swap = active;
        active = next;
        next = swap;
        next.clear();
        int looked = 0;
        LongSet.LongSetIterator it = active.iterator();
        while (it.hasNext) {
            long p = it.next();
            if (looked++ >= BUDGET) {
                next.add(p); // the rest wait for the next step
                continue;
            }
            settle(unpackX(p), unpackY(p), unpackZ(p), p);
        }
        active.clear();
    }

    private void settle(int x, int y, int z, long p) {
        int block = world.getBlock(x, y, z);
        Integer had = levels.get(p);
        if (block == World.UNLOADED) {
            return; // its level is kept: the water is still there when the chunk comes back
        }
        boolean flowingHere = had != null && (block == VoxelType.WATER.id() || block == VoxelType.FALLING_WATER.id());
        if (had != null && !flowingHere) {
            levels.remove(p); // something else was put here
            return;
        }
        if (!flowingHere && block != VoxelType.AIR.id()) {
            return; // ground, or water the world made
        }
        int want = wanted(x, y, z);
        int now = flowingHere ? had : 0;
        int below = world.getBlock(x, y - 1, z);
        boolean open = below == VoxelType.AIR.id() || below == VoxelType.FALLING_WATER.id();
        VoxelType type = want == 0 ? VoxelType.AIR : open ? VoxelType.FALLING_WATER : VoxelType.WATER;
        if (want == now && (want == 0 || type.id() == block)) {
            return;
        }
        if (want == 0) {
            levels.remove(p);
        } else {
            levels.put(p, want);
        }
        world.setBlock(x, y, z, type);
        wake(x, y, z);
    }

    /** The level water would have at this block: running down from above, or in from the side. */
    private int wanted(int x, int y, int z) {
        int best = levelAt(x, y + 1, z) + 1; // no loss going down
        if (best == FULL + 1) {
            return FULL;
        }
        best = Math.max(best, sideLevel(x + 1, y, z));
        best = Math.max(best, sideLevel(x - 1, y, z));
        best = Math.max(best, sideLevel(x, y, z + 1));
        best = Math.max(best, sideLevel(x, y, z - 1));
        return Math.max(0, best - 1);
    }

    /** The level a neighbour passes sideways: only water resting on something spreads. */
    private int sideLevel(int x, int y, int z) {
        int level = levelAt(x, y, z);
        if (level == 0) {
            return 0;
        }
        int below = world.getBlock(x, y - 1, z);
        if (below == VoxelType.AIR.id()) {
            return 0; // it falls instead
        }
        return level;
    }

    private int levelAt(int x, int y, int z) {
        int block = world.getBlock(x, y, z);
        Integer flowed = levels.get(pack(x, y, z));
        if (flowed != null) {
            return block == VoxelType.WATER.id() || block == VoxelType.FALLING_WATER.id() ? flowed : 0;
        }
        return isSource(block) || block == VoxelType.FALLING_WATER.id() ? FULL : 0;
    }

    /** Water the world was made with, which never runs dry. */
    static boolean isSource(int block) {
        return block == VoxelType.WATER.id() || block == VoxelType.SEA.id() || block == VoxelType.BRINE.id();
    }

    // 21 bits each, offset so negatives fit.
    static long pack(int x, int y, int z) {
        return ((long) (x + (1 << 20)) << 42) | ((long) (y + (1 << 20)) << 21) | (z + (1 << 20));
    }

    static int unpackX(long p) {
        return (int) (p >>> 42) - (1 << 20);
    }

    static int unpackY(long p) {
        return (int) ((p >>> 21) & 0x1FFFFF) - (1 << 20);
    }

    static int unpackZ(long p) {
        return (int) (p & 0x1FFFFF) - (1 << 20);
    }
}
