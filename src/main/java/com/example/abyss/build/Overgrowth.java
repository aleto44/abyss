package com.example.abyss.build;

import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * How a layer takes back what was built ({@code docs/game/bases.md}): from outside, first a thin cover in patches, then a second skin and tufts of
 * it, over the door too, until it has closed over; and after long enough it can carry a beam off its rock. How far that is follows from how long ago
 * something was built or cut free, so it needs nobody there and catches up when a place loads again. What grows on something is a {@link Work} of
 * its own, of the sort {@link Work.Sort#GROWTH}.
 */
public final class Overgrowth {

    /** Whether a quarter cube is in a room that is closed: nothing grows in there. */
    public interface Inside {
        boolean at(long cube);
    }

    /** Seconds of play that are one step: at 0.3 it begins, by 1.5 the first skin is closed, by 3 it has closed over. */
    static final double STEP = 3600;
    /** From here on it can carry beams off, and so many of them in the end. */
    private static final double CARRIES = 6;
    private static final float CARRIED = 0.35f;
    /** With so much of it before a door, it doesn't open. */
    private static final double HOLDS = 0.3;
    /** After a cut it leaves off for so long, in seconds. */
    private static final double RESTS = 900;
    /** Works further off than this wait. */
    private static final double NEAR = 90;
    /** It grows on when it is so much further. */
    private static final double MORE = 0.05;

    private final Works works;
    private final Inside inside;
    private int next;

    public Overgrowth(Works works, Inside inside) {
        this.works = works;
        this.inside = inside;
    }

    /** How fast a layer is with it: 1 for closed over in three hours of play. */
    static double fast(double y) {
        return switch (Layer.forY((int) Math.floor(y))) {
            case SURFACE -> 0.25;
            case THE_EDGE -> 0.8;
            case FOREST_DEPTHS, UPSIDE_DOWN_FOREST -> 1.3;
            case HANGING_GARDENS -> 1.1;
            case THE_THROAT, THE_SPLINTERS -> 0.6;
            case THE_DRAIN, THE_BOILER -> 0.9;
            default -> 0.75;
        };
    }

    /** What it is: what lies close, and what stands out from that. */
    private static VoxelType[] kinds(double y) {
        return switch (Layer.forY((int) Math.floor(y))) {
            case SURFACE, THE_EDGE -> new VoxelType[]{MOSS, LEAVES};
            case FOREST_DEPTHS -> new VoxelType[]{MOSS, VINE};
            case HANGING_GARDENS -> new VoxelType[]{MOSS, BARK};
            case THE_THROAT -> new VoxelType[]{RUBBLE, SHELL};
            case CLOUD_FLOOR, UPSIDE_DOWN_FOREST -> new VoxelType[]{MOSS, BARK};
            case THE_SPLINTERS -> new VoxelType[]{RUBBLE, BARK};
            case OCEANIA -> new VoxelType[]{SALT, CORAL};
            default -> new VoxelType[]{SALT, CRYSTAL};
        };
    }

    /** How far it has got on something. */
    static double far(Work w, double age) {
        return Math.max(0, (age - w.tended) / STEP * fast(w.ay));
    }

    /** Lets it go on on the next thing in turn, if somebody is near. */
    public void tick(double age, double x, double y, double z) {
        List<Work> all = new ArrayList<>(works.all());
        for (int tried = 0; tried < Math.min(12, all.size()); tried++) {
            Work w = all.get(Math.floorMod(next++, all.size()));
            if (grows(w) && Math.abs(w.ax - x) + Math.abs(w.ay - y) + Math.abs(w.az - z) < NEAR && age - w.cut > RESTS && far(w, age) > w.grown + MORE) {
                grow(w, age);
                return;
            }
        }
    }

    private static boolean grows(Work w) {
        return switch (w.sort) {
            case GROWTH, LIFT, LAMP, BANNER, CHEST, SHELF, STAIR -> false;
            default -> !com.example.abyss.world.gen.places.Elsewhere.in(w.ax); // nothing comes in where the old hut's doors lead
        };
    }

    /** What grows on something, or null. */
    public Work on(Work host) {
        for (Work w : works.all()) {
            if (w.sort == Work.Sort.GROWTH && w.in == host.id) {
                return w;
            }
        }
        return null;
    }

    /** Whether it holds a door shut. */
    public boolean holds(Work door) {
        Work g = on(door);
        return g != null && g.cubes.size() > door.cubes.size() * HOLDS;
    }

    /** What will have grown on something by an age of the world, if it is left alone: only what isn't there yet. Null if nothing does, or not all of it is there. */
    public Cubes ahead(Work host, double age) {
        Cubes all = grows(host) ? covers(host, far(host, age)) : null;
        Work g = on(host);
        if (all == null || g == null) {
            return all;
        }
        Cubes out = new Cubes();
        for (int i = 0; i < all.size(); i++) {
            long k = all.at.get(i);
            if (!g.cubes.has(k)) {
                out.put(k, all.what.get(i));
            }
        }
        return out;
    }

    /** Whether it will have carried a beam off by then. */
    public boolean carries(Work host, double age) {
        double far = far(host, age);
        return far > CARRIES && host.sort == Work.Sort.BEAM && !host.carried && Layer.forY((int) Math.floor(host.ay)) != Layer.UPSIDE_DOWN_FOREST
                && Shapes.hash(host.id, (int) Math.floor(host.ax), 77) < CARRIED * Math.min(1, (far - CARRIES) / 3);
    }

    /** All that lies on something when it has got so far, or null if not all of the place is there to see. */
    private Cubes covers(Work host, double far) {
        Cubes c = host.cubes;
        VoxelType[] kinds = kinds(host.ay);
        Cubes got = new Cubes();
        LongArray from = c.at;
        for (int skin = 0; skin < 3; skin++) {
            double full = (far - 0.3 - skin * 1.0) / 1.2;
            if (full <= 0) {
                break;
            }
            LongArray now = new LongArray();
            for (int i = 0; i < from.size; i++) {
                for (int side = 0; side < 6; side++) {
                    long n = Works.beside(from.get(i), side);
                    if (c.has(n) || got.has(n) || patch(n, skin) >= full * 1.05) {
                        continue;
                    }
                    int x = Cubes.x(n);
                    int y = Cubes.y(n);
                    int z = Cubes.z(n);
                    Work o = works.of(n);
                    boolean own = o != null && o.sort == Work.Sort.GROWTH && o.in == host.id;
                    int id = works.world(n);
                    if (id == World.UNLOADED) {
                        return null;
                    }
                    if (own || works.free(x, y, z) && !inside.at(n) && !works.events().inTheWay((x + 0.5) / 4, (y + 0.5) / 4, (z + 0.5) / 4)) {
                        got.put(x, y, z, skin == 0 || Shapes.hash(x, y, z) < 0.35 ? kinds[0] : kinds[1]);
                        now.add(n);
                    }
                }
            }
            from = now;
        }
        return got;
    }

    /** Lets it grow to how far it would be by now. */
    public void grow(Work host, double age) {
        double far = far(host, age);
        Cubes got = covers(host, far);
        if (got == null) {
            return; // when all of it is there
        }
        host.grown = far;
        if (got.size() > 0) {
            Work g = on(host);
            if (g == null) {
                g = new Work(Work.Sort.GROWTH);
                g.in = host.id;
                g.ax = host.ax;
                g.ay = host.ay;
                g.az = host.az;
                g.cubes = got;
                works.add(g);
            } else {
                Work on = g;
                works.reshape(g, () -> on.cubes = got);
                g.whole = got.size();
            }
        }
        if (carries(host, age)) {
            host.carried = true;
            works.loosen(host);
        }
    }

    /** Patches some blocks wide, ragged at their edges: from 0, where it begins, to 1. */
    private static double patch(long c, int skin) {
        double x = Cubes.x(c) / 5.0;
        double y = Cubes.y(c) / 5.0;
        double z = Cubes.z(c) / 5.0;
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int iz = (int) Math.floor(z);
        double fx = x - ix;
        double fy = y - iy;
        double fz = z - iz;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        fz = fz * fz * (3 - 2 * fz);
        double sum = 0;
        for (int k = 0; k < 8; k++) {
            double by = ((k & 1) == 0 ? 1 - fx : fx) * ((k & 2) == 0 ? 1 - fy : fy) * ((k & 4) == 0 ? 1 - fz : fz);
            sum += by * Shapes.hash(ix + (k & 1), iy + (k >> 1 & 1), iz + (k >> 2) + 1000 * skin);
        }
        return Math.clamp(0.75 * (sum - 0.15) / 0.7 + 0.25 * Shapes.hash(Cubes.x(c), Cubes.y(c), Cubes.z(c) + skin), 0, 1);
    }

    /** Cuts some of it off round a cube. What is left when most is gone goes with it, and then it has to begin again. */
    public Cubes cut(Work g, long at, double reach, double age) {
        Cubes off = new Cubes();
        double r = reach * 4;
        for (int i = 0; i < g.cubes.size(); i++) {
            long k = g.cubes.at.get(i);
            double dx = Cubes.x(k) - Cubes.x(at);
            double dy = Cubes.y(k) - Cubes.y(at);
            double dz = Cubes.z(k) - Cubes.z(at);
            if (dx * dx + dy * dy + dz * dz <= r * r) {
                off.put(Cubes.x(k), Cubes.y(k), Cubes.z(k), VoxelType.byId(g.cubes.what.get(i) & 0xFF));
            }
        }
        Work host = works.byId(g.in);
        if (host != null) {
            host.cut = age;
        }
        if (g.cubes.size() - off.size() < g.whole * 0.3) {
            Cubes all = g.cubes;
            works.remove(g);
            if (host != null) {
                host.tended = age;
                host.grown = 0;
            }
            return all;
        }
        works.reshape(g, () -> {
            Cubes left = new Cubes();
            for (int i = 0; i < g.cubes.size(); i++) {
                long k = g.cubes.at.get(i);
                if (!off.has(k)) {
                    left.put(k, g.cubes.what.get(i));
                }
            }
            g.cubes = left;
        });
        return off;
    }
}
