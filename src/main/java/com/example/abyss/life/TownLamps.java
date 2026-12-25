package com.example.abyss.life;

import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.light.Lamp;
import com.example.abyss.light.Lights;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownMap.Flame;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * When what burns in the town burns. Somebody has to have lit it: those in the streets by whoever goes round with the pole, one after another, at dusk, and
 * out again at first light; those by the doors and on the tables by whoever lives or works there, as long as they are up. What is kept for the dead and
 * for those below never goes out. A lamp whose flame somebody took away is gone. Main thread only.
 */
final class TownLamps {

    /** When it is too dark to work without, and when one can see again. */
    static final double DARK = 19.4;
    static final double LIGHT = 6.2;

    /** Hours in which somebody is up in a building, or at work in it: from, to. */
    record Up(double from, double to) {
    }

    private static final class One {
        final Flame flame;
        final Lamp lamp;
        /** Hours it burns, two by two. */
        final double[] burns;
        /** Whether it may have been taken away since somebody last looked. */
        boolean unseen = true;

        One(Flame flame, Lamp lamp, double[] burns) {
            this.flame = flame;
            this.lamp = lamp;
            this.burns = burns;
        }
    }

    private final World world;
    private final Lights lights;
    private final List<One> all = new ArrayList<>();
    private final List<One> fires = new ArrayList<>();
    /** The lamps in a chunk, and those that are to be looked at again: something came or changed where they are. */
    private final LongMap<List<One>> byChunk = new LongMap<>();
    private final List<One> unseen = new ArrayList<>();
    private double seen = Double.NaN;

    /**
     * @param rounds when whoever lights the street lamps comes to each and puts it out again, two hours; a flame that isn't there nobody comes to
     * @param up     when somebody is up in each building
     */
    TownLamps(TownMap map, Lights lights, World world, Map<Flame, double[]> rounds, Map<TownMap.Building, List<Up>> up) {
        this.world = world;
        this.lights = lights;
        for (Flame f : map.flames) {
            float[] c = look(f);
            Lamp lamp = lights.add(f.x(), f.y(), f.z(), c[0], c[1], c[2], c[3]);
            lamp.glows(f.x0(), f.y0(), f.z0(), f.x1(), f.y1(), f.z1());
            lamp.by = f;
            all.add(new One(f, lamp, hours(f, rounds.get(f), f.in() == null ? List.of() : up.getOrDefault(f.in(), List.of()))));
        }
        for (One o : all) {
            switch (o.flame.what()) {
                case HEARTH, OVEN, FORGE, FIRE -> fires.add(o);
                default -> {
                }
            }
            index(o);
        }
        unseen.addAll(all);
        world.watch(new World.Watcher() {
            @Override
            public void loaded(Chunk chunk) {
                look(chunk.pos());
            }

            @Override
            public void changed(int x, int y, int z) {
                look(ChunkPos.pack(x >> 5, y >> 5, z >> 5));
            }
        });
    }

    /** Notes which chunks its flame is in. */
    private void index(One o) {
        Flame f = o.flame;
        for (int y = (int) Math.floor(f.y0()) >> 5; y <= (int) Math.floor(f.y1() - 0.01) >> 5; y++) {
            for (int z = (int) Math.floor(f.z0()) >> 5; z <= (int) Math.floor(f.z1() - 0.01) >> 5; z++) {
                for (int x = (int) Math.floor(f.x0()) >> 5; x <= (int) Math.floor(f.x1() - 0.01) >> 5; x++) {
                    long pos = ChunkPos.pack(x, y, z);
                    List<One> there = byChunk.get(pos);
                    if (there == null) {
                        byChunk.put(pos, there = new ArrayList<>());
                    }
                    there.add(o);
                }
            }
        }
    }

    /** Has the lamps of a chunk looked at in the next frame: whether they still stand. */
    private void look(long chunk) {
        List<One> there = byChunk.get(chunk);
        for (int i = 0; there != null && i < there.size(); i++) {
            One o = there.get(i);
            if (!o.unseen) {
                o.unseen = true;
                unseen.add(o);
            }
        }
    }

    /** Whether it hangs at one of the ropeway's stations. */
    private static boolean roped(Flame f) {
        return f.in() != null && f.in().kind() == com.example.abyss.world.gen.island.TownPlan.Kind.ROPE_STATION;
    }

    /** Red, green, blue and how far it reaches. */
    private static float[] look(Flame f) {
        return switch (f.what()) {
            case POST -> new float[]{1.5f, 0.92f, 0.42f, 22};
            case DOOR -> roped(f) ? new float[]{1.7f, 1.12f, 0.58f, 21} : new float[]{1.05f, 0.65f, 0.30f, f.x1() - f.x0() > 0.5 ? 18 : 13};
            // Over a lift's platform they work by it all night.
            case HANGING -> f.way() != null ? new float[]{1.15f, 0.76f, 0.39f, 21} : roped(f) ? new float[]{1.7f, 1.12f, 0.58f, 21} : new float[]{0.86f, 0.6f, 0.35f, 15};
            case CANDLE -> new float[]{0.62f, 0.4f, 0.19f, 8};
            case HEARTH -> new float[]{0.85f, 0.44f, 0.18f, 12};
            case OVEN -> new float[]{0.9f, 0.4f, 0.13f, 10};
            case FORGE -> new float[]{1.2f, 0.46f, 0.14f, 14};
            case FIRE -> new float[]{1, 0.5f, 0.2f, 13};
            case BEACON -> new float[]{2.4f, 1.9f, 1.2f, 40};
            case KEPT -> f.x1() - f.x0() > 3 ? new float[]{0.95f, 0.36f, 0.2f, 8} : f.x1() - f.x0() > 0.5 ? new float[]{1.5f, 1.08f, 0.62f, 23} : new float[]{0.42f, 0.26f, 0.12f, 5};
        };
    }

    private static int dice(Flame f, int salt) {
        int h = (int) (f.x() * 73856093) ^ (int) (f.z() * 19349663) ^ salt * 83492791;
        return (h ^ h >>> 15) & 1023;
    }

    static double[] hours(Flame f, double[] round, List<Up> up) {
        double chance = dice(f, 1) / 1024.0;
        double late = dice(f, 2) / 1024.0;
        return switch (f.what()) {
            case KEPT -> new double[]{0, 24};
            case BEACON -> new double[]{19.2, 5.6};
            case POST -> {
                double[] all = {DARK + chance * 0.8, 4.8 + late * 0.8};
                for (int i = 0; i < 2 && round != null; i++) {
                    all[i] = Double.isNaN(round[i]) ? all[i] : round[i];
                }
                yield all;
            }
            case FIRE -> new double[]{18.5 + chance, 23 + 3 * late};
            case FORGE, OVEN -> spans(up, 0, 24, late * 0.1);
            // A fire is for warmth and the pot as well; at noon there is only ash.
            case HEARTH -> spans(up, 17 + chance, 8.5, late * 0.3);
            // At a lift somebody works all night.
            case HANGING -> f.way() != null ? new double[]{DARK - 0.3 + chance * 0.3, LIGHT - 0.3 + late * 0.3} : spans(up, DARK - 0.3 + chance * 0.7, LIGHT - 0.6 + late * 0.6, late * 0.2);
            case DOOR, CANDLE -> spans(up, DARK - 0.3 + chance * 0.7, LIGHT - 0.6 + late * 0.6, f.what() == Buildings.Flame.DOOR ? 0 : late * 0.2);
        };
    }

    /** The parts of the time somebody is up that are between two hours, a little after they are. */
    private static double[] spans(List<Up> up, double from, double to, double after) {
        List<Double> out = new ArrayList<>();
        for (Up u : up) {
            // In quarters of a tenth of an hour; there are few of them, and a day is short.
            Double start = null;
            for (double h = u.from; h < (u.to <= u.from ? u.to + 24 : u.to); h += 0.05) {
                boolean in = to - from >= 24 || Clock.within(h % 24, from, to);
                if (in && start == null) {
                    start = h;
                } else if (!in && start != null) {
                    out.add((start + after) % 24);
                    out.add(h % 24);
                    start = null;
                }
            }
            if (start != null) {
                out.add((start + after) % 24);
                out.add(u.to % 24);
            }
        }
        return out.stream().mapToDouble(d -> d).toArray();
    }

    /** Whether the flame is still there where one can look; where nobody is it hasn't been touched. */
    private boolean stands(Flame f) {
        for (int y = (int) Math.floor(f.y0()); y <= Math.floor(f.y1() - 0.01); y++) {
            for (int z = (int) Math.floor(f.z0()); z <= Math.floor(f.z1() - 0.01); z++) {
                for (int x = (int) Math.floor(f.x0()); x <= Math.floor(f.x1() - 0.01); x++) {
                    int id = world.getBlock(x, y, z);
                    if (id == VoxelType.LAMP.ordinal() || id == World.UNLOADED) {
                        return true;
                    }
                    for (int k = 0; id == VoxelType.FINE.ordinal() && k < FineBlocks.CUBES; k++) {
                        if (world.getCube(x, y, z, k) == VoxelType.LAMP.ordinal()) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /** Lights and puts out what is due at an hour. */
    void at(double hour) {
        for (One o : unseen) {
            o.unseen = false;
            if (!o.lamp.isGone() && !stands(o.flame)) {
                lights.remove(o.lamp);
            }
        }
        unseen.clear();
        if (Math.abs(hour - seen) < 0.004) {
            return;
        }
        seen = hour;
        for (One o : all) {
            if (o.lamp.isGone()) {
                continue;
            }
            boolean on = false;
            for (int i = 0; i < o.burns.length; i += 2) {
                on |= o.burns[i] == 0 && o.burns[i + 1] == 24 || Clock.within(hour, o.burns[i], o.burns[i + 1]);
            }
            lights.light(o.lamp, on);
        }
    }

    /** Tells of the fires that crackle near the ears. */
    void crackle(Din din, double x, double y, double z) {
        for (int i = 0; i < fires.size(); i++) {
            One o = fires.get(i);
            Flame f = o.flame;
            if (o.lamp.isLit() && Math.abs(f.x() - x) < 18 && Math.abs(f.z() - z) < 18 && Math.abs(f.y() - y) < 10) {
                din.burns(i, f.x(), f.y(), f.z(), f.what() == Buildings.Flame.FORGE || f.what() == Buildings.Flame.FIRE ? 1 : 0.6f);
            }
        }
    }

    /** What burns, for whoever lights them. */
    List<Flame> flames() {
        return all.stream().map(o -> o.flame).toList();
    }
}
