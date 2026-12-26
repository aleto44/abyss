package com.example.abyss.mob;

import com.example.abyss.mob.Home.Kind;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.dome.Islands;
import com.example.abyss.world.gen.places.Grounds;
import com.example.abyss.world.gen.places.Grounds.Ground;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.gen.throat.Weave;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Who belongs where below the forest: hoppers on islands that hold, limpets on the Throat's polished wall, what flies there in its hollows. Everything comes from the
 * seed and from the shape of the layer itself ({@link Grounds}), and each has what it lives on near by. A layer is worked out once, on a thread of its own, the first
 * time somebody comes near it; until then nothing lives in it.
 */
final class Dens {

    /** About where one is: from here on it finds its place on the blocks as they are. */
    final long seed;
    private final Map<Layer, CompletableFuture<List<Home>>> layers = new EnumMap<>(Layer.class);
    /** The ways of those that have no home but a round. */
    final Roams roams = new Roams();
    /** The land under the clouds, for whoever puts a foot down there; known once those homes are. */
    volatile com.example.abyss.world.gen.splinters.SplintersShape land;
    /** The world's age, for where those are just now. */
    double age;

    Dens(long seed) {
        this.seed = seed;
    }

    /** From how far off a home is filled, in blocks: further for what can be seen from afar. */
    static double comes(Kind kind) {
        return switch (kind) {
            case LEAFWHALE -> 210;
            case UNDERSHADOW, LOGBACK, FLOATERS, TUMBLERS -> 150;
            case STILTWALKER, OLDONE -> 700;
            case KITES -> 260; // they are for looking up at
            default -> 112;
        };
    }

    /** And how far up and down. */
    static double high(Kind kind) {
        return switch (kind) {
            case STILTWALKER, OLDONE -> 400;
            case LEAFWHALE, UNDERSHADOW -> 130;
            case EELS -> 150;
            case KITES -> 240;
            case GLIDERS, LIMPETS, NETSPINNER, TUMBLERS, HOLDFASTS, CLIMBERS -> 90;
            default -> 60;
        };
    }

    /** Where a home is just now: most stay where they are. */
    Home now(Home h) {
        Roams.Round r = roams.of(h.key());
        if (r == null) {
            return h;
        }
        double[] p = new double[4];
        r.place(r.along(age), p);
        return new Home(h.key(), h.kind(), p[0], p[1], p[2], p[3], h.seed());
    }

    /** Whether those of a home stay while somebody is at a place. */
    boolean stays(Home home, double x, double y, double z) {
        Home h = now(home);
        return Math.hypot(h.x() - x, h.z() - z) < comes(h.kind()) + 40 && Math.abs(h.y() - y) < high(h.kind()) + 25;
    }

    /** All homes of the layer at a height, waiting until they are known: for checks and pictures. */
    List<Home> all(double x, double y, double z) {
        return y < Layer.FOREST_DEPTHS.getYStart() && y > Layer.THE_SOURCE.getYStart() ? of(Layer.forY((int) Math.floor(y))).join() : List.of();
    }

    /** Those of a layer, or none as long as they are still being worked out. */
    List<Home> known(Layer l) {
        return of(l).getNow(List.of());
    }

    /** All homes of the deeper ones near a place. */
    List<Home> near(double x, double y, double z) {
        List<Home> out = new ArrayList<>();
        for (Layer l : Layer.values()) {
            // The land under the clouds goes down past where the layer ends, and the Hollow Tree up and down past the Splinters.
            boolean tree = l == Layer.THE_SPLINTERS;
            if (y > l.getYStart() + (tree ? 430 : 130) || y < l.getYEnd() - (l == Layer.CLOUD_FLOOR ? 420 : tree ? 850 : 130)) {
                continue;
            }
            for (Home home : of(l).getNow(List.of())) {
                Home h = now(home);
                if (Math.abs(h.y() - y) < high(h.kind()) && Math.hypot(h.x() - x, h.z() - z) < comes(h.kind())) {
                    out.add(h);
                }
            }
        }
        return out;
    }

    /** All homes in a layer, once they are known. */
    synchronized CompletableFuture<List<Home>> of(Layer layer) {
        return layers.computeIfAbsent(layer, l -> {
            CompletableFuture<List<Home>> f = new CompletableFuture<>();
            Thread.ofPlatform().name("dens").daemon().priority(Thread.MIN_PRIORITY).start(() -> {
                try {
                    List<Home> all = lay(l);
                    all.stream().map(Home::kind).distinct().forEach(Deep::shape); // nobody waits for them when they are met
                    f.complete(all);
                } catch (RuntimeException e) {
                    f.completeExceptionally(e);
                }
            });
            return f;
        });
    }

    // ------------------------------------------------------------------ who lives where

    private List<Home> lay(Layer layer) {
        List<Home> out = new ArrayList<>();
        switch (layer) {
            case FOREST_DEPTHS -> knockers(out, layer, 300);
            case THE_THROAT -> {
                throat(out);
                knockers(out, layer, 330);
            }
            case HANGING_GARDENS -> {
                gardens(out);
                knockers(out, layer, 300);
            }
            case CLOUD_FLOOR -> clouds(out);
            case THE_SPLINTERS -> splinters(out);
            case UPSIDE_DOWN_FOREST -> canopy(out);
            case OCEANIA -> sea(out);
            case THE_DRAIN -> drain(out);
            case THE_BOILER -> boiler(out);
            default -> {
            }
        }
        return List.copyOf(out);
    }

    /** From 0 to 1, by the seed and what is asked. */
    private double dice(long a, long b, int about) {
        return new Home(0, Kind.GOATS, 0, 0, 0, 0, mix(a, b)).dice(about);
    }

    private long mix(long a, long b) {
        long h = seed * 0x9E3779B97F4A7C15L + a * 0xC2B2AE3D27D4EB4FL + b * 0x165667B19E3779F9L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return h ^ h >>> 31;
    }

    private void add(List<Home> out, Kind kind, double x, double y, double z, double along, long which) {
        long s = mix(0xDE0000L + kind.ordinal(), which);
        out.add(new Home(1L << 52 | s >>> 12, kind, x, y, z, along, s));
    }

    /** One that is always on its way. */
    private void goes(List<Home> out, Kind kind, Roams.Round way, long which) {
        double[] p = new double[4];
        way.place(way.along(0), p);
        add(out, kind, p[0], p[1], p[2], p[3], which);
        roams.put(out.getLast().key(), way);
    }

    private void gardens(List<Home> out) {
        int n = 0;
        // Whole herds to an island that has grass enough, and none to the one next to it.
        List<Home> herds = new ArrayList<>();
        for (com.example.abyss.world.gen.gardens.Floaters.Island i : new com.example.abyss.world.gen.gardens.Floaters(seed).islands(11, 400)) {
            n++;
            double a = dice(0x74, n, 1) * 2 * Math.PI;
            double off = Math.min(i.radius() * 0.4, 60) * dice(0x74, n, 2);
            double x = i.x() + Math.cos(a) * off;
            double z = i.z() + Math.sin(a) * off;
            if (i.radius() > 14 && dice(0x74, n, 3) < 0.5 && herds.stream().noneMatch(h -> Deep.far(h.x() - x, h.y() - i.top(), h.z() - z) < 90)) {
                add(herds, Kind.ISLEHOPPERS, x, i.top(), z, a, n);
            } else if (dice(0x74, n, 4) < 0.3) {
                add(out, Kind.TUMBLERS, x, i.top(), z, a, n);
            }
        }
        out.addAll(herds);
    }

    private void clouds(List<Home> out) {
        com.example.abyss.world.gen.splinters.SplintersShape ground = new com.example.abyss.world.gen.splinters.SplintersShape(seed);
        int n = 0;
        for (int gx = -3000; gx <= 3000; gx += 90) {
            for (int gz = -3000; gz <= 3000; gz += 90) {
                n++;
                int x = gx + (int) (70 * dice(0x75, n, 1));
                int z = gz + (int) (70 * dice(0x75, n, 2));
                double r = Math.hypot(x, z);
                if (r < 460 || r > 3020 || !ground.ground(x, z)) {
                    continue;
                }
                double top = ground.top;
                double what = dice(0x75, n, 3);
                // A pack belongs to a gorge: level ground, and the edge not far off.
                double to = ground.gorge(x, z, (float) r) > 0 ? Double.NaN : gorge(ground, x, z);
                if (!Double.isNaN(to)) {
                    if (what < 0.8 && apart(out, Kind.HEELERS, x, top, z, 330) && room(ground, x, z)) {
                        add(out, Kind.HEELERS, x, top, z, to, n);
                        grazes(out, ground, x, top, z, to, n);
                        continue;
                    }
                }
                if (what > 0.55 && apart(out, Kind.LISTENER, x, top, z, 300)) {
                    add(out, Kind.LISTENER, x, top, z, what * 60, n);
                } else if (what < 0.4 && apart(out, Kind.FLOATERS, x, top, z, 230)) {
                    add(out, Kind.FLOATERS, x, top + 2 + 26 * dice(0x75, n, 4), z, what * 60, n);
                }
            }
        }
        double[] round = {820, 1380, 1960, 2560};
        for (int i = 0; i < round.length; i++) {
            Roams.Round way = Roams.walk(ground, round[i], dice(0x76, i, 1));
            goes(out, Kind.STILTWALKER, way, i);
        }
        land = ground;
        knockers(out, Layer.CLOUD_FLOOR, 420);
    }

    private void splinters(List<Home> out) {
        int n = 0;
        for (Ground g : Grounds.of(seed, Layer.THE_SPLINTERS)) {
            n++;
            // In the cracks between the slabs, wherever one gets through between them.
            if ((g.sort().equals("TUNNEL") || g.sort().equals("CAVE") || g.sort().equals("GORGE")) && apart(out, Kind.SEAMSNAKE, g.x(), g.y(), g.z(), 46)) {
                add(out, Kind.SEAMSNAKE, g.x(), g.y(), g.z(), g.facing(), g.hash());
            }
        }
        com.example.abyss.world.gen.roots.HollowTree tree = new com.example.abyss.world.gen.roots.HollowTree(seed);
        double last = Double.MAX_VALUE;
        for (com.example.abyss.world.gen.roots.HollowTree.Shelf s : tree.shelves()) {
            n++;
            // Beside shelves one could stand on, not on every one's way.
            if (s.reach() > 4 && s.reach() < 16 && last - s.y() > 24 && dice(0x78, n, 1) < 0.5) {
                last = s.y();
                double side = dice(0x78, n, 2) < 0.5 ? 1 : -1;
                double a = Math.atan2(s.z(), s.x()) + side * (s.half() + 3) / Math.max(20, Math.hypot(s.x(), s.z()));
                double y = s.y() + 1 - 5 * dice(0x78, n, 3);
                double r = tree.inner((int) y, (float) Math.cos(a), (float) Math.sin(a)) - 2;
                add(out, Kind.FALSESHELF, Math.cos(a) * r, y, Math.sin(a) * r, a + Math.PI, n);
            }
        }
        // In the thick of its wall.
        for (int i = 0; i < 26; i++) {
            double y = com.example.abyss.world.gen.roots.HollowTree.BOTTOM + 90 + i * 62 + 30 * dice(0x79, i, 1);
            double a = dice(0x79, i, 2) * 2 * Math.PI;
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            double r = tree.inner((int) y, c, s) + 9 + 12 * dice(0x79, i, 3);
            if (y < com.example.abyss.world.gen.roots.RootedForest.SUMMIT) {
                add(out, Kind.BORERS, c * r, y, s * r, a, i);
            }
        }
        knockers(out, Layer.THE_SPLINTERS, 420);
    }

    private void canopy(List<Home> out) {
        int n = 0;
        for (Ground g : Grounds.of(seed, Layer.UPSIDE_DOWN_FOREST)) {
            n++;
            if (!g.sort().equals("LIMB") && !g.sort().equals("BOUGH")) {
                continue;
            }
            double what = dice(0x7A, g.hash(), 1);
            boolean limb = g.sort().equals("LIMB");
            if (limb && what < 0.42 && apart(out, Kind.UNDERSWINGERS, g.x(), g.y(), g.z(), 130)) {
                add(out, Kind.UNDERSWINGERS, g.x(), g.y(), g.z(), g.facing(), n);
            } else if (what < 0.8 && apart(out, Kind.PODFALL, g.x(), g.y(), g.z(), 60) && apart(out, Kind.UNDERSWINGERS, g.x(), g.y(), g.z(), 34)) {
                add(out, Kind.PODFALL, g.x(), g.y() + (limb ? 0 : 6), g.z(), g.facing(), n);
            } else if (what > 0.86 && apart(out, Kind.UNDERSHADOW, g.x(), g.y(), g.z(), 380)) {
                add(out, Kind.UNDERSHADOW, g.x(), g.y(), g.z(), g.facing(), n);
            }
        }
    }

    /** Turtles where logs drift, whales wherever there is water under them, eels where the brine meets the shore, and one island. */
    private void sea(List<Home> out) {
        DomeGenerator dome = new DomeGenerator(seed);
        int isles = DomeGenerator.raftSeed(seed);
        // Round the islands: what comes out of the water there at low tide is always there under it.
        Roams.Round way = null;
        double most = -1;
        for (int i = 0; i < 60 && most < 190; i++) {
            Roams.Round one = Roams.swim(3300 + 700 * dice(0x5EC, i, 1), dice(0x5EC, 0, 2), dice(0x5EC, i, 3) * 6);
            double off = Islands.of(isles).stream().mapToDouble(o -> one.off(o.x(), o.z()) - o.radius()).min().orElse(1e9);
            if (off > most) {
                most = off;
                way = one;
            }
        }
        int cell = 460;
        int n = 0;
        for (int gx = -5400; gx <= 5400; gx += cell) {
            for (int gz = -5400; gz <= 5400; gz += cell) {
                n++;
                double x = gx + cell * 0.8 * dice(0x5EA, n, 1);
                double z = gz + cell * 0.8 * dice(0x5EA, n, 2);
                double r = Math.hypot(x, z);
                double what = dice(0x5EA, n, 3);
                if (r < 330 || r > 5150 || dome.bedAt((float) x, (float) z, (float) r) > DomeGenerator.SEA - 170 || Islands.off(isles, (float) x, (float) z) < 130) {
                    continue;
                }
                if (what < 0.36 && r > 560) {
                    add(out, Kind.LOGBACK, x, DomeGenerator.SEA, z, what * 90, n);
                } else if (what < 0.74) {
                    add(out, Kind.LEAFWHALE, x, DomeGenerator.SEA, z, what * 90, n);
                    // And who is there when they aren't.
                    if (way.off(x + 30, z) > 130) { // what hangs in the Old One's road doesn't hang there long
                        add(out, Kind.EELS, x + 30, DomeGenerator.SEA - 26, z, what * 50, 100_000L + n);
                    }
                }
            }
        }
        int rim = 110;
        for (int i = 0; i < rim; i++) {
            double a = (i + 0.7 * dice(0x5EB, i, 1)) * 2 * Math.PI / rim;
            double lo = DomeGenerator.SEA_RADIUS - 400;
            double hi = DomeGenerator.SEA_RADIUS - 10;
            for (int k = 0; k < 18; k++) {
                double r = (lo + hi) / 2;
                if (dome.bedAt((float) (Math.cos(a) * r), (float) (Math.sin(a) * r), (float) r) < DomeGenerator.HALOCLINE) {
                    lo = r;
                } else {
                    hi = r;
                }
            }
            add(out, Kind.EELS, Math.cos(a) * lo, DomeGenerator.HALOCLINE + 1, Math.sin(a) * lo, a + Math.PI, 200_000L + i);
        }
        goes(out, Kind.OLDONE, way, 300_000L);
    }

    /** Schools of climbers, each at its own place in the day's work, lilies on the rims of the ledges, and eels at the top, where the climbers come over. */
    private void drain(List<Home> out) {
        int schools = 6;
        for (int i = 0; i < schools; i++) {
            double a = (i + 0.6 * dice(0xD4A, i, 1)) * 2 * Math.PI / schools - Math.PI;
            Haul haul = new Haul(a);
            // Spread over the height, so that there are some wherever somebody comes down.
            Roams.Round way = haul.round((Math.floorMod(i * 5, schools) + 0.5 * dice(0xD4A, i, 2)) / schools * haul.lasts());
            goes(out, Kind.CLIMBERS, way, 1000L + i);
            if (i % 2 == 0) {
                add(out, Kind.EELS, haul.x(6), haul.top() + 0.5, haul.z(6), a + 1.6, 2000L + i);
            }
        }
        int n = 0;
        for (Ground g : Grounds.of(seed, Layer.THE_DRAIN)) {
            n++;
            if (g.sort().equals("WINDING") && dice(0xD4C, g.hash(), 1) < 0.75) {
                add(out, Kind.HOLDFASTS, g.x(), g.y(), g.z(), g.facing(), n);
            }
        }
    }

    /** Vents with their worms all over the floor, crabs by the lava, and what drinks at the vents. */
    private void boiler(List<Home> out) {
        int n = 0;
        for (Ground g : Grounds.of(seed, Layer.THE_BOILER)) {
            n++;
            if (g.sort().equals("CRYSTALS")) {
                continue;
            }
            // Beside the open places, not in the middle: something else may stand there.
            double a = dice(0xB01, g.hash(), 1) * 2 * Math.PI;
            double x = g.x() + Math.cos(a) * 17;
            double z = g.z() + Math.sin(a) * 17;
            double what = dice(0xB01, g.hash(), 2);
            if (what < 0.62) {
                add(out, Kind.VENTWORMS, x, g.y(), z, a, n);
                if (apart(out, Kind.KETTLEBACK, x, g.y(), z, 260)) {
                    add(out, Kind.KETTLEBACK, x + Math.cos(a + 1) * 30, g.y(), z + Math.sin(a + 1) * 30, a, 10_000L + n);
                }
            }
            if (what > (g.sort().equals("OBSIDIAN") ? 0.4 : 0.74)) {
                add(out, Kind.GLASSCRABS, g.x() - Math.cos(a) * 9, g.y(), g.z() - Math.sin(a) * 9, a, 20_000L + n);
            }
        }
    }

    private static boolean apart(List<Home> all, Kind kind, double x, double y, double z, double far) {
        return all.stream().noneMatch(h -> h.kind() == kind && Deep.far(h.x() - x, h.y() - y, h.z() - z) < far);
    }

    /** Which way the nearest gorge is that is deep enough for them, within a short run; NaN if there is none. */
    /** Whether a pack has ground to run on there, not only a knoll to stand on: whoever walks can get to a good part of what lies round it. */
    private static boolean room(com.example.abyss.world.gen.splinters.SplintersShape ground, int x, int z) {
        int half = 11; // steps of two blocks
        int wide = 2 * half + 1;
        double[] tops = new double[wide * wide];
        java.util.Arrays.fill(tops, Double.NaN);
        int[] next = new int[wide * wide];
        int from = 0;
        int to = 0;
        ground.ground(x, z);
        tops[next[to++] = half * wide + half] = ground.top;
        while (from < to) {
            int c = next[from++];
            int i = c % wide;
            int k = c / wide;
            for (int s = 0; s < 4; s++) {
                int ni = i + (s == 0 ? 1 : s == 1 ? -1 : 0);
                int nk = k + (s == 2 ? 1 : s == 3 ? -1 : 0);
                if (ni < 0 || nk < 0 || ni >= wide || nk >= wide || !Double.isNaN(tops[nk * wide + ni]) || !ground.ground(x + (ni - half) * 2, z + (nk - half) * 2)
                        || Math.abs(ground.top - tops[c]) > 2.2) {
                    continue;
                }
                tops[nk * wide + ni] = ground.top;
                next[to++] = nk * wide + ni;
            }
            if (to > wide * wide * 0.4) {
                return true;
            }
        }
        return false;
    }

    /** What a pack lives on is never far from it: on the same ground, a little way along the gorge. */
    private void grazes(List<Home> out, com.example.abyss.world.gen.splinters.SplintersShape ground, int x, double top, int z, double to, int n) {
        for (int i = 0; i < 14; i++) {
            double a = to + Math.PI / 2 * (i % 2 == 0 ? 1 : -1) + (dice(0x7b, n, i) - 0.5) * 1.5;
            double r = 24 + 16 * dice(0x7c, n, i);
            int px = (int) (x + Math.cos(a) * r);
            int pz = (int) (z + Math.sin(a) * r);
            if (ground.ground(px, pz) && Math.abs(ground.top - top) < 5 && ground.gorge(px, pz, (float) Math.hypot(px, pz)) <= 0) {
                double there = ground.top;
                double edge = gorge(ground, px, pz);
                if (!Double.isNaN(edge) && room(ground, px, pz)) {
                    add(out, Kind.TRUNDLERS, px, there, pz, edge, n * 31L + i);
                    return;
                }
            }
        }
    }

    private static double gorge(com.example.abyss.world.gen.splinters.SplintersShape ground, int x, int z) {
        double top = ground.top;
        for (int far = 24; far <= 48; far += 12) {
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                int px = x + (int) (Math.cos(a) * far);
                int pz = z + (int) (Math.sin(a) * far);
                if (ground.gorge(px, pz, (float) Math.hypot(px, pz)) > 60 && ground.ground(px, pz) && ground.top < top - 40) {
                    return a;
                }
            }
        }
        return Double.NaN;
    }

    /** Knockers belong in the rock behind a wall, each with a long stretch of it to itself. */
    private void knockers(List<Home> out, Layer layer, double apart) {
        for (Ground g : Grounds.of(seed, layer)) {
            boolean rock = switch (g.sort()) {
                case "WALL", "CAVE", "FACE", "TERRACE", "GORGE" -> true;
                default -> false;
            };
            if (rock && out.stream().noneMatch(h -> h.kind() == Kind.KNOCKER && Deep.far(h.x() - g.x(), h.y() - g.y(), h.z() - g.z()) < apart)) {
                add(out, Kind.KNOCKER, g.x(), g.y(), g.z(), g.facing(), g.hash());
            }
        }
    }

    private void throat(List<Home> out) {
        ThroatGenerator throat = new ThroatGenerator(seed);
        int top = ThroatGenerator.TOP - 40;
        int bottom = ThroatGenerator.BOTTOM + 40;
        // Limpets on the bare wall, out in the wind that feeds them: a field of them every so often, on one side and then on another.
        for (int i = 0; top - i * 27 > bottom; i++) {
            if (dice(0x71, i, 1) < 0.8) {
                double a = dice(0x71, i, 2) * 2 * Math.PI - Math.PI;
                double y = top - (i + 0.2 + 0.6 * dice(0x71, i, 3)) * 27;
                double r = ThroatGenerator.wallAt((int) y, (float) a) - 2.5;
                add(out, Kind.LIMPETS, Math.cos(a) * r, y, Math.sin(a) * r, a, i);
            }
        }
        // Gliders where hollows are near each other, each in one of its own.
        List<float[]> hollows = throat.hollows();
        double last = Double.MAX_VALUE;
        int n = 0;
        for (float[] h : hollows) {
            n++;
            if (h[2] < 2.6 || last - h[1] < 62 || h[1] < bottom || dice(0x72, n, 1) > 0.3) {
                continue;
            }
            last = h[1];
            double r = ThroatGenerator.wallAt((int) h[1], h[0]) - 1.5;
            add(out, Kind.GLIDERS, Math.cos(h[0]) * r, h[1] + 0.45 * 0.8 * h[2], Math.sin(h[0]) * r, h[0], n);
        }
        // Kites wherever a stretch of the shaft is free of nets, one family over the other: there is hardly a place from where none is to be seen.
        for (int i = 0; ; i++) {
            double y = top - 30 - (i + 0.5 * dice(0x78, i, 1)) * 52;
            if (y < bottom + 30) {
                break;
            }
            double free = 1e9;
            for (Weave net : throat.nets()) {
                free = Math.min(free, Math.abs(net.rim - 6 - y));
            }
            for (int k = 1; k < 9 && free < 46; k++) {
                double at = y + (k % 2 == 0 ? k : -k) * 7;
                double there = 1e9;
                for (Weave net : throat.nets()) {
                    there = Math.min(there, Math.abs(net.rim - 6 - at));
                }
                if (there >= 46 || k == 8) {
                    y = there >= 46 ? at : Double.NaN;
                    break;
                }
            }
            if (Double.isNaN(y) || y > top || y < bottom) {
                continue;
            }
            double a = dice(0x78, i, 2) * 2 * Math.PI - Math.PI;
            double r = ThroatGenerator.wallAt((int) y, (float) a) - 1.5;
            add(out, Kind.KITES, Math.cos(a) * r, y, Math.sin(a) * r, a, i);
        }
        // Every net that is kept has whoever spun it.
        for (Weave net : throat.nets()) {
            double a = dice(0x73, (long) net.rim, 1) * 2 * Math.PI;
            if (net.kept) {
                add(out, Kind.NETSPINNER, Math.cos(a) * 34, net.rim, Math.sin(a) * 34, a, (long) net.rim);
            }
        }
        // For the night some come up from under the clouds, to where the Risers are thick; between the nets, not in one.
        for (int i = 0; i < 9; i++) {
            double y = bottom + 60 + (i + dice(0x77, i, 1)) * 150;
            double a = dice(0x77, i, 2) * 2 * Math.PI;
            for (Weave net : throat.nets()) {
                if (Math.abs(net.rim - 8 - y) < 34) {
                    y = net.rim + 34;
                }
            }
            if (y < top - 20) {
                add(out, i % 3 == 1 ? Kind.LISTENER : Kind.FLOATERS, Math.cos(a) * 9, y, Math.sin(a) * 9, a, 7000 + i);
            }
        }
    }
}
