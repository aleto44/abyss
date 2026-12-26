package com.example.abyss.delve;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Where one of them goes about while nobody is near: a way there and back over real ground, along which it can be said at any time where they are. That costs nothing, so
 * they can be seen, or the light they carry, from as far as anybody sees.
 */
public final class Round {

    /** Chunks each way that are looked at, along the ground and up or down. */
    private static final int WIDE = 2;
    private static final int HIGH = 1;
    /** Blocks a second, and how long they stay at either end, in seconds. */
    private static final double PACE = 2.1;
    private static final double STAYS = 25;

    /** Four numbers a step: where, and how far along the way that is. */
    private final double[] way;
    private final double[] stays;

    private Round(double[] way, double[] stays) {
        this.way = way;
        this.stays = stays;
    }

    /** Somebody who stays where they are. */
    static Round still(double x, double y, double z) {
        return new Round(new double[]{x, y, z, 0}, new double[]{0, 0});
    }

    /**
     * Works one out near there. Takes a while: not for the thread that plays. Whoever is on their way down goes where there is a way down to be looked for, along the edges
     * over the abyss; one in four keeps to where they are.
     *
     * @param places where they may be about, the likeliest first: the others are for when nothing there looks out over anything
     * @param here   whether they set out from just there, wherever that is
     */
    public static Round of(ProceduralGenerator generator, List<double[]> places, boolean here, int dice) {
        if (!here && Math.floorMod(dice, 4) > 0) {
            for (double[] from : places) {
                Round open = of(generator, from, true, dice);
                if (open != null) {
                    return open;
                }
            }
        }
        return of(generator, places.getFirst(), false, dice);
    }

    private static Round of(ProceduralGenerator generator, double[] from, boolean open, int dice) {
        World world = new World();
        int cx = Math.floorDiv((int) Math.floor(from[0]), Chunk.SIZE);
        int cy = Math.floorDiv((int) Math.floor(from[1]), Chunk.SIZE);
        int cz = Math.floorDiv((int) Math.floor(from[2]), Chunk.SIZE);
        for (int x = cx - WIDE; x <= cx + WIDE; x++) {
            for (int y = cy - HIGH; y <= cy + HIGH; y++) {
                for (int z = cz - WIDE; z <= cz + WIDE; z++) {
                    VoxelData made = generator.generateChunk(x, y, z);
                    world.putChunk(Chunk.fromBlocks(x, y, z, made.getBlocks(), made.fine().finish(made.getBlocks())));
                }
            }
        }
        double[] at = Legs.stand(world, from[0], from[1], from[2]);
        if (at == null) {
            return open ? null : still(from[0], from[1], from[2]);
        }
        Ground ground = Ground.round(world, at[0], at[1], at[2], WIDE, HIGH, HIGH);
        Random r = new Random(dice);
        double[] stays = {STAYS * (0.4 + r.nextDouble()), STAYS * (0.4 + r.nextDouble())};
        if (open) {
            return open(world, new Sight(generator, at), ground, at, r, stays);
        }
        double turned = r.nextDouble() * 6.28;
        List<Route.Step> best = List.of();
        for (int i = 0; i < 6 && best.size() < 40; i++) {
            double a = turned + i * 2.4;
            double far = 60 - i * 6;
            List<Route.Step> on = walked(Wayfinder.find(ground, Means.LEGS, List.of(), at[0], at[1], at[2], true, at[0] + Math.cos(a) * far, at[1], at[2] + Math.sin(a) * far, 6));
            if (on.size() > best.size()) {
                best = on;
            }
        }
        return along(at, best, stays);
    }

    /** From one place that looks out over the abyss to another. Null if there is no such way. */
    private static Round open(World world, Sight sight, Ground ground, double[] near, Random r, double[] stays) {
        List<double[]> out = new ArrayList<>();
        for (int i = -OPEN; i <= OPEN; i += 4) {
            for (int j = -OPEN; j <= OPEN; j += 4) {
                double[] at = ground.stand(near[0] + i, near[1], near[2] + j, 0, 40);
                if (at != null && looksOut(world, sight, at)) {
                    out.add(at);
                }
            }
        }
        java.util.Collections.shuffle(out, r);
        Round best = null;
        for (int i = 0; i < Math.min(5, out.size()); i++) {
            double[] a = out.get(i);
            double[] b = out.stream().filter(p -> Math.abs(p[1] - a[1]) < 20).max(java.util.Comparator.comparingDouble(p -> Math.hypot(p[0] - a[0], p[2] - a[2]))).orElse(a);
            Round way = along(a, walked(Wayfinder.find(ground, Means.LEGS, List.of(), a[0], a[1], a[2], true, b[0], b[1], b[2], 3)), stays);
            if (way.length() > (best == null ? 12 : best.length())) {
                best = way;
            }
        }
        return best;
    }

    /** How far round a place they look for the open, in blocks. */
    private static final int OPEN = 48;

    /** Whether somebody there can be seen from a good part of the other side. */
    private static boolean looksOut(World world, Sight sight, double[] at) {
        double in = Math.atan2(-at[2], -at[0]);
        int free = 0;
        for (int k = -2; k <= 2; k++) {
            for (int up = 0; up < 3; up++) {
                double dx = Math.cos(in + k * 0.4);
                double dy = up * 0.12;
                double dz = Math.sin(in + k * 0.4);
                boolean clear = true;
                for (double s = 1.5; s < 30 && clear; s += 1) {
                    int id = world.getBlock((int) Math.floor(at[0] + dx * s), (int) Math.floor(at[1] + 1.4 + s * dy), (int) Math.floor(at[2] + dz * s));
                    clear = id == World.UNLOADED || !VoxelType.isSolid(id);
                }
                for (double s = 30; s < FAR && clear; s += 10) {
                    clear = !sight.solid(at[0] + dx * s, at[1] + 1.4 + s * dy, at[2] + dz * s);
                }
                free += clear ? 1 : 0;
            }
        }
        return free >= 8;
    }

    /** How far out they are to be seen at least, in blocks. */
    private static final double FAR = 400;

    /** The abyss before a place, as roughly as it is drawn from afar. */
    private static final class Sight {
        private static final int CELL = 16;
        private static final int N = 34;
        private final byte[] blocks = new byte[N * N * N];
        private final int x0;
        private final int y0;
        private final int z0;

        Sight(ProceduralGenerator generator, double[] at) {
            double n = Math.max(1, Math.hypot(at[0], at[2]));
            x0 = Math.floorDiv((int) (at[0] - at[0] / n * 230) - 256, CELL) * CELL;
            y0 = Math.floorDiv((int) at[1] - 160, CELL) * CELL;
            z0 = Math.floorDiv((int) (at[2] - at[2] / n * 230) - 256, CELL) * CELL;
            generator.sampleCoarse(x0, y0, z0, CELL, blocks);
        }

        boolean solid(double x, double y, double z) {
            int i = Math.floorDiv((int) x - x0, CELL) + 1;
            int j = Math.floorDiv((int) y - y0, CELL) + 1;
            int k = Math.floorDiv((int) z - z0, CELL) + 1;
            return i >= 0 && j >= 0 && k >= 0 && i < N && j < N && k < N && VoxelType.isSolid(blocks[(j * N + k) * N + i]);
        }
    }

    private static Round along(double[] at, List<Route.Step> best, double[] stays) {
        double[] way = new double[4 * (best.size() + 1)];
        way[0] = at[0];
        way[1] = at[1];
        way[2] = at[2];
        for (int i = 0; i < best.size(); i++) {
            Route.Step s = best.get(i);
            int k = 4 * (i + 1);
            way[k] = s.x();
            way[k + 1] = s.y();
            way[k + 2] = s.z();
            way[k + 3] = way[k - 1] + Math.hypot(s.x() - way[k - 4], s.z() - way[k - 2]);
        }
        return new Round(way, stays);
    }

    /** As much of a way as is on their feet: whatever else they do to get on can't be done there and back. */
    private static List<Route.Step> walked(Route route) {
        List<Route.Step> out = new ArrayList<>();
        if (route != null) {
            for (Route.Step s : route.steps()) {
                if (s.way() != Route.Way.WALK) {
                    break;
                }
                out.add(s);
            }
        }
        return out;
    }

    /** How long it is, in blocks. */
    public double length() {
        return way[way.length - 1];
    }

    /** Where they are so many seconds after they set out: fills in x, y, z and which way they look. */
    public void at(double seconds, double[] out) {
        double takes = length() / PACE;
        double all = 2 * takes + stays[0] + stays[1];
        double t = all <= 0 ? 0 : seconds % all;
        boolean back = t > takes + stays[1] / 2;
        double s = t < takes ? t * PACE : t < takes + stays[1] ? length() : Math.max(0, length() - (t - takes - stays[1]) * PACE);
        int k = 0;
        int last = way.length / 4 - 1;
        int high = last;
        while (k < high) { // the last step they have behind them
            int m = (k + high + 1) / 2;
            if (way[m * 4 + 3] <= s) {
                k = m;
            } else {
                high = m - 1;
            }
        }
        int i = 4 * Math.min(k, Math.max(0, last - 1));
        int j = last == 0 ? 0 : i + 4;
        double f = j == i || way[j + 3] <= way[i + 3] ? 0 : Math.clamp((s - way[i + 3]) / (way[j + 3] - way[i + 3]), 0, 1);
        out[0] = way[i] + (way[j] - way[i]) * f;
        out[1] = way[i + 1] + (way[j + 1] - way[i + 1]) * f;
        out[2] = way[i + 2] + (way[j + 2] - way[i + 2]) * f;
        // Which way they look: a few steps on, so that they don't turn at every block.
        int to = 4 * Math.clamp(i / 4 + (back ? -3 : 4), 0, last);
        double dx = way[to] - out[0];
        double dz = way[to + 2] - out[2];
        if (dx * dx + dz * dz > 0.3) {
            out[3] = Math.atan2(dz, dx);
        }
    }
}
