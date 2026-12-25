package com.example.abyss.art;

import com.example.abyss.item.Item;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Pace;
import com.example.abyss.life.Shots;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Things;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A Downhill Marble on its way: it rolls to the deepest place it can come to from where it is without ever going up, over any edge, and on from where it lands. Where
 * there is no way further down it lies still, a thing like any other.
 */
public final class Rolling implements Going {

    /** How far round it knows its way, in blocks, and how far down it looks over an edge. */
    private static final int KNOWS = 22;
    private static final int DEEP = 48;
    private static final int MOST = 1800;
    /** What it rolls over without a stop: less than half a block. */
    private static final double BUMP = 0.3;
    private static final double FAST = 3.3;
    private static final double R = 0.06;

    private final Field field;
    private final Pace pace;
    private final Item item;
    private double x;
    private double y;
    private double z;
    private double wasX;
    private double wasY;
    private double wasZ;
    private double vx;
    private double vy;
    private double vz;
    private float turned;
    private float yaw;
    private double clinks;
    private double stuck;
    private List<double[]> way = List.of();
    private int on;
    private boolean falls = true;
    private boolean over;
    /** Where it has been lately: a few glints that hang there and go out. */
    private final ArrayDeque<double[]> trail = new ArrayDeque<>();
    private double t;

    public Rolling(Field field, Pace pace, Item item, double x, double y, double z, double vx, double vz) {
        this.field = field;
        this.pace = pace;
        this.item = item;
        this.x = wasX = x;
        this.y = wasY = y;
        this.z = wasZ = z;
        this.vx = vx;
        this.vz = vz;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }

    @Override
    public boolean tick(float dt) {
        dt *= pace.at(this, x, y, z, Math.sqrt(vx * vx + vy * vy + vz * vz));
        t += dt;
        wasX = x;
        wasY = y;
        wasZ = z;
        while (!trail.isEmpty() && t - trail.getFirst()[3] > 2.4) {
            trail.removeFirst();
        }
        double g = ground(field.world(), x, y + BUMP, z, 3);
        if (g == GONE) {
            lies(); // out of what there is just now: it falls on when that comes back
            return false;
        }
        if (g == WATER) {
            field.heard(Sound.PLOP, x, y, z, 0.7f, 1.4f);
            lies();
            return false;
        }
        boolean lands = y - R <= g + 0.02 && vy <= 0;
        if (!lands) {
            vy = Math.max(-45, vy - 24 * dt);
            falls = true;
        } else {
            if (vy < -2.5) {
                field.heard(Sound.STONE_SKIPS, x, y, z, (float) Math.min(1, 0.25 - vy * 0.03), 1.5f);
                vy *= -0.3;
            } else {
                vy = 0;
            }
            y = g + R;
            if (falls && vy == 0 || on >= way.size()) {
                falls = false;
                way = way(field.world(), x, y - R, z);
                on = 0;
                if (way.isEmpty()) {
                    lies();
                    return false;
                }
            }
        }
        if (on < way.size()) {
            double[] to = way.get(on);
            double dx = to[0] - x;
            double dz = to[1] - z;
            double d = Math.hypot(dx, dz);
            if (d < 0.18) {
                on++;
            } else if (lands || Math.abs(vy) < 2) {
                double k = 1 - Math.exp(-dt * 7);
                vx += (dx / d * FAST - vx) * k;
                vz += (dz / d * FAST - vz) * k;
            }
        }
        double nx = x + vx * dt;
        double nz = z + vz * dt;
        double before = ground(field.world(), nx, y + BUMP, nz, 1);
        if (before > y - R + BUMP || solid(field.world(), nx, y + 0.02, nz) && before == GONE) {
            vx *= -0.2;
            vz *= -0.2;
            stuck += 0.4;
        } else {
            x = nx;
            z = nz;
        }
        y += vy * dt;
        double went = Math.hypot(x - wasX, z - wasZ);
        stuck = went < 0.2 * dt && vy == 0 ? stuck + dt : Math.max(0, stuck - dt);
        if (stuck > 1.6) {
            lies();
            return false;
        }
        turned += (float) (went / R);
        if (went > 1e-4) {
            yaw = (float) Math.atan2(vz, vx);
        }
        if (trail.isEmpty() || Math.hypot(trail.getLast()[0] - x, trail.getLast()[2] - z) + Math.abs(trail.getLast()[1] - y) > 0.45) {
            trail.addLast(new double[]{x, y, z, t});
        }
        if (vy == 0 && (clinks -= went) < 0) {
            clinks = 0.9 + Math.random() * 0.7;
            field.heard(Sound.STONE_SKIPS, x, y, z, 0.14f, 1.8f + 0.3f * (float) Math.random());
        }
        return true;
    }

    /** It lies there from now on. */
    private void lies() {
        if (!over) {
            over = true;
            field.drop(item, x, y - R + 0.02, z, 0, 0, 0);
        }
    }

    @Override
    public void ends() {
        lies();
    }

    // ------------------------------------------------------------------ the way down

    private static final double GONE = Double.NEGATIVE_INFINITY;
    private static final double WATER = Double.POSITIVE_INFINITY;

    /** The top of the first ground under a point, no more than so far down; far under it if there is none, {@link #GONE} where nothing is loaded and {@link #WATER} on water. */
    private static double ground(World world, double x, double y, double z, int down) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int top = (int) Math.floor(y);
        for (int by = top; by >= top - down; by--) {
            int id = world.getBlock(bx, by, bz);
            if (id == World.UNLOADED) {
                return GONE;
            }
            if (VoxelType.isWater(id)) {
                return WATER;
            }
            if (id == VoxelType.FINE.ordinal()) {
                for (int q = by == top ? Math.min(3, (int) ((y - by) * 4)) : 3; q >= 0; q--) {
                    if (VoxelType.isSolid(world.getCube(bx, by, bz, FineBlocks.sub((int) ((x - bx) * 4) & 3, q, (int) ((z - bz) * 4) & 3)))) {
                        return by + (q + 1) / 4.0;
                    }
                }
            } else if (VoxelType.isSolid(id)) {
                return by + 1;
            }
        }
        return y - down - 99;
    }

    private static boolean solid(World world, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        int id = world.getBlock(bx, by, bz);
        if (id == VoxelType.FINE.ordinal()) {
            id = world.getCube(bx, by, bz, FineBlocks.sub((int) ((x - bx) * 4) & 3, (int) ((y - by) * 4) & 3, (int) ((z - bz) * 4) & 3));
        }
        return id > 0 && VoxelType.isSolid(id);
    }

    private record Cell(int x, int z, double y, Cell from) {
    }

    /** From one block to the next, to the lowest it can come to; none if that is where it is. */
    static List<double[]> way(World world, double x, double y, double z) {
        Cell first = new Cell((int) Math.floor(x), (int) Math.floor(z), y, null);
        ArrayDeque<Cell> todo = new ArrayDeque<>(List.of(first));
        Map<Long, Double> seen = new HashMap<>();
        seen.put(key(first), y);
        Cell best = first;
        while (!todo.isEmpty() && seen.size() < MOST) {
            Cell c = todo.poll();
            if (c.y < best.y - 0.2) {
                best = c;
            }
            if (c.y < y - DEEP) {
                break; // over the edge, and who knows how far down
            }
            for (int k = 0; k < 4; k++) {
                int nx = c.x + (k == 0 ? 1 : k == 1 ? -1 : 0);
                int nz = c.z + (k == 2 ? 1 : k == 3 ? -1 : 0);
                if (Math.abs(nx - first.x) > KNOWS || Math.abs(nz - first.z) > KNOWS) {
                    continue;
                }
                // Nothing may be in the way where it goes in.
                if (solid(world, nx + 0.5, c.y + BUMP + 0.02, nz + 0.5)) {
                    continue;
                }
                double g = ground(world, nx + 0.5, c.y + BUMP, nz + 0.5, DEEP);
                if (g == GONE || g > c.y + BUMP) {
                    continue; // nobody knows what is there, or it is water, or goes up
                }
                Cell n = new Cell(nx, nz, g, c);
                Double was = seen.get(key(n));
                if (was == null || was > g + 0.3) {
                    seen.put(key(n), g);
                    todo.add(n);
                }
            }
        }
        List<double[]> out = new ArrayList<>();
        if (best == first) {
            return out;
        }
        for (Cell c = best; c != first; c = c.from) {
            out.addFirst(new double[]{c.x + 0.5, c.z + 0.5});
        }
        return out;
    }

    private static long key(Cell c) {
        return (long) c.x << 32 | c.z & 0xFFFFFFFFL;
    }

    // ------------------------------------------------------------------ how it looks

    private static final Dots GLINT = new Dots(0x9fd0ff, 0.9f);
    private static final ThreadLocal<Affine[]> ONE = ThreadLocal.withInitial(() -> new Affine[]{new Affine()});

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        Things.Thing thing = Things.of(item);
        Affine[] one = ONE.get();
        float px = (float) (x - cx);
        float py = (float) (y - cy);
        float pz = (float) (z - cz);
        Shots.lie(one[0], thing, px, py, pz, yaw, turned % 6.2832f, false);
        stage.add(thing.figure(), thing.figure().colours(), 0, one, 1, px, py, pz, 0.4f);
        GLINT.begin(stage);
        for (double[] p : trail) {
            GLINT.dot(p[0] - cx, p[1] - cy, p[2] - cz, 0.02f * (float) Math.max(0, 1 - (t - p[3]) / 2.4));
        }
        GLINT.end();
    }

    @Override
    public List<Item> out() {
        return over ? List.of() : List.of(item);
    }
}
