package com.example.abyss.sound;

import com.example.abyss.world.World;
import com.example.abyss.world.voxel.VoxelType;

/**
 * How closed in a place is, for the ears: 0 under the open sky or in a chamber too wide to tell, 1 in a cave. It looks out in
 * {@value #WAYS} directions, a few of them each tick, and goes by how many meet something solid within {@value #FAR} blocks.
 */
final class Enclosure {

    static final int WAYS = 32;
    static final int FAR = 28;
    private static final int EACH_TICK = 2;
    /** So many ways closed is no cave yet: the ground under one's feet, a cliff behind. */
    private static final float OPEN = 0.62f;
    private static final float CLOSED = 0.95f;

    private final float[] wayX = new float[WAYS];
    private final float[] wayY = new float[WAYS];
    private final float[] wayZ = new float[WAYS];
    private final boolean[] shut = new boolean[WAYS];
    private int next;
    private int looked;
    private float closed;

    Enclosure() {
        for (int i = 0; i < WAYS; i++) {
            // Evenly round a ball.
            double y = 1 - (i + 0.5) * 2 / WAYS;
            double r = Math.sqrt(1 - y * y);
            double a = i * Math.PI * (3 - Math.sqrt(5));
            wayX[i] = (float) (Math.cos(a) * r);
            wayY[i] = (float) y;
            wayZ[i] = (float) (Math.sin(a) * r);
        }
    }

    void tick(World world, double x, double y, double z) {
        for (int i = 0; i < EACH_TICK; i++) {
            shut[next] = hits(world, x, y, z, next);
            next = (next + 1) % WAYS;
            looked = Math.min(WAYS, looked + 1);
        }
        int n = 0;
        for (boolean s : shut) {
            n += s ? 1 : 0;
        }
        float t = Math.clamp(((float) n / looked - OPEN) / (CLOSED - OPEN), 0, 1);
        closed += (t * t * (3 - 2 * t) - closed) * 0.04f;
    }

    /** Forgets what it saw: they are somewhere else altogether. */
    void moved() {
        looked = 0;
        java.util.Arrays.fill(shut, false);
        closed = 0;
    }

    private boolean hits(World world, double x, double y, double z, int way) {
        for (int k = 1; k <= FAR; k++) {
            int id = world.getBlock((int) Math.floor(x + wayX[way] * k), (int) Math.floor(y + wayY[way] * k), (int) Math.floor(z + wayZ[way] * k));
            if (id > 0 && VoxelType.isSolid(id)) {
                return true;
            }
        }
        return false;
    }

    float closed() {
        return closed;
    }
}
