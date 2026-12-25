package com.example.abyss.mob;

import com.example.abyss.item.Finds.Find;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Footing;
import com.example.abyss.world.gen.splinters.SplintersShape;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What those who live down there have left lying, always the same for a seed: at the foot of a gorge everything a pack of heelers ever drove over it, and where a
 * glass crab lives, the coat it grew out of last. It is seen, taken and remembered like any other find.
 */
final class Strewn {

    private static final long OURS = 1L << 61;
    /** What people had with them who went over, the commonest first. */
    private static final Kind[] CARRIED = {Kind.FIND, Kind.TORCH, Kind.FIND, Kind.DRESSING, Kind.LAMP, Kind.FIND, Kind.COIL, Kind.PEG, Kind.KNIFE, Kind.FIND, Kind.PICK, Kind.SPEAR, Kind.FLARE, Kind.HOOD, Kind.BOW, Kind.LETTER, Kind.CAP_LAMP,
            Kind.SWORD, Kind.TRAY};

    private final Pit pit;
    /** By home, once the blocks there have been seen. */
    private final Map<Long, List<Find>> known = new HashMap<>();
    private List<Find> also = List.of();
    private List<Find> ours = List.of();
    private List<Find> all = List.of();
    private double lookedX = Double.NaN;
    private double lookedZ;
    private double lookedAt;

    Strewn(Pit pit) {
        this.pit = pit;
    }

    /** All of that near a place, and what else there is: the same list as long as nothing changes. */
    List<Find> near(double x, double y, double z, List<Find> more) {
        boolean moved = !(Math.abs(x - lookedX) + Math.abs(z - lookedZ) < 12) || Math.abs(pit.age - lookedAt) > 4;
        if (moved) {
            lookedX = x;
            lookedZ = z;
            lookedAt = pit.age;
            List<Find> now = new ArrayList<>();
            for (Home h : pit.dens.near(x, y, z)) {
                if (h.kind() == Home.Kind.HEELERS || h.kind() == Home.Kind.GLASSCRABS) {
                    List<Find> of = known.get(h.key());
                    if (of == null) {
                        of = h.kind() == Home.Kind.HEELERS ? heap(h) : coat(h);
                        if (of != null) {
                            known.put(h.key(), of);
                        }
                    }
                    if (of != null) {
                        now.addAll(of);
                    }
                }
            }
            if (!now.equals(ours)) {
                ours = now;
                also = null;
            }
        }
        if (more != also) {
            also = more;
            if (ours.isEmpty()) {
                all = more;
            } else {
                all = new ArrayList<>(more);
                all.addAll(ours);
            }
        }
        return all;
    }

    /** At the foot of the gorge, under where they stand; null as long as nobody has been near enough for the blocks to be there. */
    private List<Find> heap(Home h) {
        double[] foot = foot(pit.dens, h);
        if (foot == null) {
            return List.of();
        }
        if (pit.missing(foot[0], foot[1], foot[2])) {
            return null;
        }
        List<Find> out = new ArrayList<>();
        int n = 4 + (int) (5 * h.dice(80));
        for (int i = 0; i < n; i++) {
            double a = h.dice(100 + i) * 6.283;
            double r = 0.6 + 4.6 * Math.sqrt(h.dice(120 + i));
            double x = foot[0] + Math.cos(a) * r;
            double z = foot[2] + Math.sin(a) * r;
            double g = Footing.ground(pit.world, x, foot[1] + 2, z, 6, 12);
            if (!Double.isNaN(g)) {
                double d = h.dice(140 + i);
                out.add(find(h, i, CARRIED[(int) (d * d * CARRIED.length)], x, g, z));
            }
        }
        return out;
    }

    /** The foot of the gorge before a pack's ground, or null. */
    static double[] foot(Dens dens, Home h) {
        SplintersShape land = dens.land;
        if (land == null) {
            return null;
        }
        synchronized (land) {
            double[] best = null;
            for (int far = 20; far <= 64; far += 4) {
                int x = (int) (h.x() + Math.cos(h.along()) * far);
                int z = (int) (h.z() + Math.sin(h.along()) * far);
                if (land.ground(x, z) && land.top < h.y() - 30 && (best == null || land.top < best[1] - 12)) {
                    best = new double[]{x + 0.5, land.top + 1, z + 0.5};
                }
            }
            return best;
        }
    }

    private List<Find> coat(Home h) {
        if (h.dice(80) > 0.55) {
            return List.of();
        }
        double a = h.dice(81) * 6.283;
        double x = h.x() + Math.cos(a) * 5;
        double z = h.z() + Math.sin(a) * 5;
        if (pit.missing(x, h.y(), z)) {
            return null;
        }
        double g = Footing.ground(pit.world, x, h.y() + 1, z, 5, 7);
        return Double.isNaN(g) ? List.of() : List.of(find(h, 0, Kind.SHED_GLASS, x, g, z));
    }

    private static Find find(Home h, int i, Kind k, double x, double y, double z) {
        long key = (h.seed() + i * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
        return new Find((key ^ key >>> 31) & OURS - 1 | OURS, k, x, y, z, (float) (h.dice(160 + i) * 360));
    }
}
