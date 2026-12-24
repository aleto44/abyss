package com.example.abyss.life;

import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.life.Beasts.Bird;
import com.example.abyss.life.Beasts.Kind;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The animals of the island's top. Most live in squares of {@value #CELL} blocks that are filled as the player comes near and
 * emptied as they leave, always with the same animals: goats, sheep and hares on the crater's grass, gulls and crabs on the coast,
 * bonedroppers along the rim. The town and the port have some of their own. Those on foot go by the world's real blocks, and
 * get out of the player's way; those on the wing follow loops, so they cost next to nothing.
 */
final class Wild {

    private static final int CELL = 96;
    private static final int REACH = 2;
    /** Furthest an animal is drawn, in times its size, about. */
    private static final float SEEN = 170;

    private final long seed;
    private final IslandShape shape;
    private final TownMap map;
    private final LongMap<Cell> cells = new LongMap<>();
    private final List<Walker> tame = new ArrayList<>();
    private final List<Flyer> flyers = new ArrayList<>();
    private final Affine[] at = new Affine[16];

    private static final class Cell {
        final List<Walker> walkers = new ArrayList<>();
        final List<Flyer> flyers = new ArrayList<>();
    }

    /** @param tied where a goat stands that is milked, and which way */
    Wild(long seed, TownMap map, List<double[]> tied) {
        this.seed = seed;
        this.map = map;
        shape = new IslandShape(seed);
        for (int i = 0; i < at.length; i++) {
            at[i] = new Affine();
        }
        settle(new Random(seed * 17 + 3));
        for (double[] t : tied) {
            Walker w = new Walker(Beasts.goat(), t[0], t[1], t[2], 0, (int) seed);
            w.tied = true;
            w.yaw = t[3];
            tame.add(w);
        }
    }

    // ------------------------------------------------------------------ the town's own

    private void settle(Random r) {
        for (Building b : map.all(TownPlan.Kind.FARM)) {
            double[] d = b.at(b.front() * 0.7, -10);
            for (int k = 0; k < 5; k++) {
                tame.add(new Walker(Beasts.hen(), d[0] + r.nextDouble() * 5 - 2.5, b.y(), d[1] + r.nextDouble() * 5 - 2.5, 5, r.nextInt()));
            }
        }
        for (Building b : map.all(TownPlan.Kind.FARM).stream().limit(1).toList()) {
            double[] d = b.door();
            tame.add(new Walker(Beasts.dog(), d[0], b.y(), d[1], 14, r.nextInt()));
        }
        for (Building b : map.all(TownPlan.Kind.FISH_RACKS, TownPlan.Kind.TAVERN, TownPlan.Kind.BAKERY).stream().limit(3).toList()) {
            double[] d = b.at(6, -5);
            tame.add(new Walker(Beasts.cat(), d[0], b.y(), d[1], 7, r.nextInt()));
        }
        // The herd: by the topmost field.
        map.all(TownPlan.Kind.FIELD).stream().max(java.util.Comparator.comparingInt(Building::y)).ifPresent(f -> {
            double[] c = f.at(f.front() / 2.0, f.deep() + 40);
            herd(tame, Beasts.goat(), c[0], c[1], 7, 14, r);
        });
        for (Lift l : map.lifts) {
            // Goats on the ledge behind each lower station.
            double x = l.x(l.length + 26, 9);
            double z = l.z(l.length + 26, 9);
            for (int k = 0; k < 4; k++) {
                tame.add(new Walker(Beasts.goat(), x + r.nextDouble() * 10 - 5, l.footY, z + r.nextDouble() * 10 - 5, 12, r.nextInt()));
            }
        }
        double qx = map.site.quay().x();
        double qz = map.site.quay().z();
        double mx = map.site.mooring().x();
        double mz = map.site.mooring().z();
        for (int k = 0; k < 13; k++) {
            flyers.add(new Loop(Beasts.gull(), (qx + mx) / 2 + r.nextDouble() * 50 - 25, 13 + r.nextDouble() * 20, (qz + mz) / 2 + r.nextDouble() * 50 - 25, 14 + r.nextDouble() * 38, r));
        }
        // On the jetty's edges, the fish racks and the roofs near them.
        for (int k = 0; k < 9; k++) {
            double t = 0.5 + 0.45 * r.nextDouble();
            double side = (r.nextBoolean() ? 1 : -1) * 2.7;
            double d = Math.max(1, Math.hypot(mx - qx, mz - qz));
            flyers.add(new Percher(Beasts.gull(), qx + 0.5 + (mx - qx) * t - (mz - qz) / d * side, 2, qz + 0.5 + (mz - qz) * t + (mx - qx) / d * side, r));
        }
        for (Building b : map.all(TownPlan.Kind.FISH_RACKS)) {
            for (int k = 0; k < 4; k++) {
                double[] p = b.at(6 + r.nextInt(b.front() - 12), 5.5 + 10 * r.nextInt(3));
                flyers.add(new Percher(Beasts.gull(), p[0], b.y() + 2.75, p[1], r));
            }
        }
        for (Building b : map.all(TownPlan.Kind.LIGHTHOUSE)) {
            double[] p = b.at(b.front() / 2.0, b.deep() / 2.0);
            for (int k = 0; k < 4; k++) {
                flyers.add(new Loop(Beasts.gull(), p[0], b.y() + 17 + r.nextInt(8), p[1], 9 + r.nextInt(10), r));
            }
        }
        for (Building b : map.all(TownPlan.Kind.TOWN_HALL, TownPlan.Kind.GRANARY, TownPlan.Kind.INN, TownPlan.Kind.WAREHOUSE).stream().limit(5).toList()) {
            double[] p = b.at(b.front() / 2.0, b.deep() / 3.0);
            for (int k = 0; k < 5; k++) {
                flyers.add(new Loop(Beasts.swallow(), p[0], b.y() + 7 + r.nextDouble() * 10, p[1], 10 + r.nextDouble() * 16, r));
            }
        }
        double gx = map.site.gate().x();
        double gz = map.site.gate().z();
        double g = Math.hypot(gx, gz);
        for (int k = 0; k < 4; k++) {
            double a = Math.atan2(gz, gx) + (k - 1.5) * 0.12;
            flyers.add(new Loop(Beasts.bonedropper(), Math.cos(a) * (g - 110), map.site.gate().y() + 20 + k * 14, Math.sin(a) * (g - 110), 45 + 12 * k, r));
        }
    }

    private void herd(List<Walker> into, Kind kind, double x, double z, int many, double range, Random r) {
        for (int k = 0; k < many; k++) {
            double px = x + (r.nextDouble() - 0.5) * range * 1.4;
            double pz = z + (r.nextDouble() - 0.5) * range * 1.4;
            float h = shape.height((float) px, (float) pz);
            if (h > IslandShape.SEA_LEVEL) {
                into.add(new Walker(kind, px, h + 1, pz, range, r.nextInt()));
            }
        }
    }

    // ------------------------------------------------------------------ squares

    private Cell fill(int cx, int cz) {
        Cell cell = new Cell();
        Random r = new Random(seed * 1_000_003 + cx * 73_856_093L ^ cz * 19_349_663L);
        double x = (cx + 0.2 + 0.6 * r.nextDouble()) * CELL;
        double z = (cz + 0.2 + 0.6 * r.nextDouble()) * CELL;
        double far = Math.hypot(x, z);
        float h = shape.height((float) x, (float) z);
        boolean town = Math.hypot(x - map.site.yard().x(), z - map.site.yard().z()) < 230 || Math.hypot(x - map.site.gate().x(), z - map.site.gate().z()) < 170
                || Math.hypot(x - map.site.quay().x(), z - map.site.quay().z()) < 150;
        double dice = r.nextDouble();
        if (h < 14 && far > IslandShape.DRY_RADIUS) {
            coast(cell, x, z, h, r);
        } else if (far > IslandShape.PIT_RADIUS + 40 && gentle(x, z) && h < 420 && !town) {
            if (dice < 0.16) {
                herd(cell.walkers, Beasts.goat(), x, z, 4 + r.nextInt(4), 16, r);
            } else if (dice < 0.3) {
                herd(cell.walkers, Beasts.sheep(), x, z, 4 + r.nextInt(5), 13, r);
            } else if (dice < 0.6) {
                herd(cell.walkers, Beasts.hare(), x, z, 1 + r.nextInt(3), 18, r);
            }
            if (r.nextDouble() < 0.3) {
                for (int k = 0; k < 6; k++) {
                    cell.flyers.add(new Loop(Beasts.swallow(), x + r.nextDouble() * 20, h + 6 + r.nextDouble() * 9, z + r.nextDouble() * 20, 12 + r.nextDouble() * 18, r));
                }
            }
        } else if (h > 420 && dice < 0.3) {
            herd(cell.walkers, Beasts.goat(), x, z, 3, 9, r);
        }
        if (Math.abs(far - IslandShape.PIT_RADIUS) < 160 && dice > 0.7) {
            cell.flyers.add(new Loop(Beasts.bonedropper(), x, Math.max(h, 60) + 40 + r.nextInt(50), z, 40 + r.nextInt(50), r));
        }
        return cell;
    }

    private void coast(Cell cell, double x, double z, float h, Random r) {
        // Near land, not out at sea.
        boolean near = false;
        for (int k = 0; k < 8 && !near; k++) {
            near = shape.height((float) (x + 90 * Math.cos(k * 0.785)), (float) (z + 90 * Math.sin(k * 0.785))) > 0;
        }
        if (!near) {
            return;
        }
        if (r.nextDouble() < 0.55) {
            int many = 3 + r.nextInt(5);
            for (int k = 0; k < many; k++) {
                cell.flyers.add(new Loop(Beasts.gull(), x + r.nextDouble() * 30, Math.max(h, 0) + 9 + r.nextDouble() * 22, z + r.nextDouble() * 30, 14 + r.nextDouble() * 30, r));
            }
        }
        // Down on the sand itself.
        for (int k = 0; k < 40; k++) {
            double px = x + (r.nextDouble() - 0.5) * CELL;
            double pz = z + (r.nextDouble() - 0.5) * CELL;
            float y = shape.height((float) px, (float) pz);
            if (y >= 0.6f && y < 2.4f) {
                if (cell.walkers.size() < 6) {
                    cell.walkers.add(new Walker(Beasts.crab(), px, y + 1, pz, 4, r.nextInt()));
                } else if (cell.flyers.size() < 12) {
                    cell.flyers.add(new Percher(Beasts.gull(), px, Math.floor(y) + 1, pz, r));
                }
            }
        }
    }

    private boolean gentle(double x, double z) {
        float a = shape.height((float) x + 6, (float) z) - shape.height((float) x - 6, (float) z);
        float b = shape.height((float) x, (float) z + 6) - shape.height((float) x, (float) z - 6);
        return Math.hypot(a, b) / 12 < 0.45;
    }

    // ------------------------------------------------------------------ on foot

    private enum Mood {GRAZE, LOOK, WALK, FLEE, SLEEP}

    /** A light that lies or hangs somewhere near, and draws what comes to one. */
    private record Lure(double x, double y, double z, float far) {
    }

    /** One that walks about a place, a few steps at a time, by what the world is like there. */
    private static final class Walker {
        final Kind kind;
        final Nature nature;
        /** How early it turns in, 0 to 1; how far it has lain down; and whether it stands in a light that it can't look away from. */
        final double early;
        float lies;
        boolean caught;
        final double homeX;
        final double homeZ;
        final double range;
        final int[] colours;
        final Random random;
        final float size;
        double x;
        double y;
        double z;
        double yaw;
        double shownY;
        Mood mood = Mood.GRAZE;
        double left;
        double toX;
        double toZ;
        float step;
        float pace;
        float down = 1;
        float t;
        boolean landed;
        /** On a rope: it eats and looks about, and that is all. */
        boolean tied;

        Walker(Kind kind, double x, double y, double z, double range, int dice) {
            this.kind = kind;
            nature = Nature.of(kind.name());
            early = (dice >>> 5 & 255) / 255.0;
            this.x = homeX = x;
            this.y = shownY = y;
            this.z = homeZ = z;
            this.range = range;
            random = new Random(dice);
            yaw = random.nextDouble() * 6.28;
            left = random.nextDouble() * 9;
            t = random.nextFloat() * 50;
            down = random.nextFloat() < 0.6 ? 1 : 0;
            mood = down > 0 ? Mood.GRAZE : Mood.LOOK;
            size = 0.9f + random.nextFloat() * 0.18f;
            int[] coat = kind.coats()[random.nextInt(kind.coats().length)];
            colours = coat.length == 0 ? kind.figure().colours() : COATS.computeIfAbsent(coat, c -> kind.figure().dyed(c));
        }

        /** The same coat is the same array: the renderer keeps one row of colours for each. */
        private static final java.util.Map<int[], int[]> COATS = new java.util.IdentityHashMap<>();

        /** The top of the ground nearest to a height, a step up or a few down; NaN where there is none to stand on, or it isn't loaded. */
        private static double ground(World world, double x, double y, double z, int up, int down) {
            int bx = (int) Math.floor(x);
            int bz = (int) Math.floor(z);
            int from = (int) Math.floor(y + 0.01) + up;
            for (int by = from; by >= from - up - down; by--) {
                int id = world.getBlock(bx, by, bz);
                if (id == World.UNLOADED || VoxelType.isWater(id)) {
                    return Double.NaN;
                }
                if (id == VoxelType.FINE.ordinal()) {
                    for (int q = 3; q >= 0; q--) {
                        int sub = com.example.abyss.world.voxel.FineBlocks.sub((int) Math.floor((x - bx) * 4), q, (int) Math.floor((z - bz) * 4));
                        if (VoxelType.isSolid(world.getCube(bx, by, bz, sub))) {
                            return by + (q + 1) / 4.0;
                        }
                    }
                } else if (VoxelType.isSolid(id)) {
                    return by == from ? Double.NaN : by + 1;
                }
            }
            return Double.NaN;
        }

        boolean tick(World world, float dt, double px, double py, double pz, Around a) {
            t += dt;
            if (!landed) {
                double g = ground(world, x, y, z, 6, 14);
                if (Double.isNaN(g)) {
                    return false; // not loaded, or nothing to stand on
                }
                y = shownY = g;
                landed = true;
            }
            double dx = x - px;
            double dz = z - pz;
            double away = Math.hypot(dx, dz);
            boolean up = nature.up().at(a.hour, early);
            // A light that comes close wakes what looks into lights: it is up for as long as that is there.
            up |= nature.light() == Nature.Toward.LOOKS && a.night && a.glare > 0 && Math.abs(py - y) < 6 && away < a.glare * 0.3;
            boolean level = Math.abs(py - y) < 6;
            // As near as somebody may come that it makes out, or hears.
            double shy = kind.shy() * (mood == Mood.SLEEP ? 0.35 : Math.max(Senses.seen(a.lit, nature.sees()), Math.min(1.5, a.steps / 6)));
            caught = false;
            if (a.glare > 0 && level && away < a.glare * 0.8 && a.night && !tied && mood != Mood.FLEE && mood != Mood.SLEEP) {
                switch (nature.light()) {
                    case LOOKS -> {
                        if (away < a.glare * 0.5) {
                            mood = Mood.LOOK;
                            left = Math.max(left, 0.6);
                            turns(Math.atan2(-dz, -dx), dt);
                        }
                    }
                    case FREEZES -> {
                        if (away < a.glare * 0.42) {
                            caught = true;
                            shy *= 0.4;
                            mood = Mood.LOOK;
                            left = Math.max(left, 0.6);
                            turns(Math.atan2(-dz, -dx), dt);
                        }
                    }
                    case HIDES, COMES -> shy = Math.max(shy, nature.light() == Nature.Toward.HIDES ? a.glare * 0.35 : 0);
                    default -> {
                    }
                }
            }
            if (!up && !tied && mood != Mood.FLEE && mood != Mood.SLEEP && !caught && (dt == 0 || left - dt <= 0)) {
                if (dt == 0 || Math.hypot(x - homeX, z - homeZ) < Math.max(3, range)) {
                    mood = Mood.SLEEP;
                    left = 1e9;
                }
            } else if (up && mood == Mood.SLEEP) {
                mood = Mood.LOOK;
                left = 2 + random.nextDouble() * 4;
            }
            if (nature.light() == Nature.Toward.COMES && up && a.night && dt > 0 && mood != Mood.FLEE && left - dt <= 0) {
                Lure l = a.lure(x, y, z);
                if (l != null) {
                    // Round it, not into it; and once there it sits and looks.
                    double from = Math.hypot(x - l.x, z - l.z);
                    if (from > 2.4) {
                        double at = Math.atan2(z - l.z, x - l.x) + (random.nextDouble() - 0.5) * 1.2;
                        mood = Mood.WALK;
                        toX = l.x + Math.cos(at) * (1.1 + random.nextDouble());
                        toZ = l.z + Math.sin(at) * (1.1 + random.nextDouble());
                        left = 6;
                    } else {
                        mood = Mood.LOOK;
                        yaw = yaw + Math.IEEEremainder(Math.atan2(l.z - z, l.x - x) - yaw, 2 * Math.PI) * 0.6;
                        left = 5 + random.nextDouble() * 9;
                    }
                }
            }
            lies += ((mood == Mood.SLEEP ? 1 : 0) - lies) * (dt == 0 ? 1 : Math.min(1, dt * 1.6f));
            if (!tied && away < shy && level && mood != Mood.FLEE) {
                mood = Mood.FLEE;
                left = 1.5 + random.nextDouble() * 1.5;
                double off = Math.atan2(dz, dx) + (random.nextDouble() - 0.5);
                toX = x + Math.cos(off) * 40;
                toZ = z + Math.sin(off) * 40;
            }
            if (a.bang != null && dt > 0 && mood != Mood.FLEE && !tied && Math.hypot(x - a.bang[0], z - a.bang[2]) < a.bang[3]) {
                mood = Mood.FLEE;
                left = 3 + random.nextDouble() * 2;
                double off = Math.atan2(z - a.bang[2], x - a.bang[0]) + (random.nextDouble() - 0.5);
                toX = x + Math.cos(off) * 60;
                toZ = z + Math.sin(off) * 60;
            }
            left -= dt;
            if (left <= 0) {
                next(away);
            }
            boolean going = mood == Mood.WALK || mood == Mood.FLEE;
            float want = 0;
            if (going) {
                float speed = mood == Mood.FLEE ? kind.run() : kind.walk();
                double way = Math.atan2(toZ - z, toX - x);
                double turn = Math.IEEEremainder(way - yaw, 2 * Math.PI);
                yaw += Math.clamp(turn, -dt * 4.5, dt * 4.5);
                double go = speed * dt * Math.max(0.15, Math.cos(turn)) * size;
                double nx = x + Math.cos(yaw) * go;
                double nz = z + Math.sin(yaw) * go;
                double g = ground(world, x + Math.cos(yaw) * (go + 0.35), y, z + Math.sin(yaw) * (go + 0.35), 1, 2);
                if (Double.isNaN(g)) {
                    // A wall, a drop or water: some other way.
                    double b = yaw + (random.nextBoolean() ? 1.9 : -1.9);
                    toX = x + Math.cos(b) * 8;
                    toZ = z + Math.sin(b) * 8;
                    left = Math.min(left, 1.5);
                } else {
                    x = nx;
                    z = nz;
                    double here = ground(world, x, y, z, 1, 2);
                    y = Double.isNaN(here) ? y : here;
                    step = (float) ((step + go / kind.stride() / (mood == Mood.FLEE ? 1.5f : 1) * 2 * Math.PI) % (2 * Math.PI));
                }
                want = mood == Mood.FLEE ? 1.25f : 0.8f;
                if (Math.hypot(toX - x, toZ - z) < 0.6) {
                    left = 0;
                }
            }
            pace += (want - pace) * Math.min(1, dt * 7);
            float head = mood == Mood.GRAZE ? 1 : 0;
            down += (head - down) * (dt == 0 ? 1 : Math.min(1, dt * 2.6f));
            shownY += (y - shownY) * Math.min(1, dt * 11);
            return true;
        }

        private void turns(double to, float dt) {
            double most = dt == 0 ? Math.PI : dt * 3; // in a picture it has done so long ago
            yaw += Math.clamp(Math.IEEEremainder(to - yaw, 2 * Math.PI), -most, most);
        }

        private void next(double away) {
            double dice = random.nextDouble();
            double home = Math.hypot(x - homeX, z - homeZ);
            if (!tied && (home > range || dice < 0.34)) {
                mood = Mood.WALK;
                double a = home > range ? Math.atan2(homeZ - z, homeX - x) + (random.nextDouble() - 0.5) * 0.8 : random.nextDouble() * 6.28;
                double far = 1.5 + random.nextDouble() * 5;
                toX = x + Math.cos(a) * far;
                toZ = z + Math.sin(a) * far;
                left = 9;
            } else if (dice < 0.78 && (tied || away > kind.shy() * 1.6)) {
                mood = Mood.GRAZE;
                left = 4 + random.nextDouble() * 9;
            } else {
                mood = Mood.LOOK;
                left = 2 + random.nextDouble() * 5;
            }
        }
    }

    /** What there is to see and hear for all of them, this frame. */
    static final class Around {
        double hour = 12;
        boolean night;
        /** How well the player is seen, from how far their light is, and how far off their steps are heard. */
        float lit = 1;
        float glare;
        float steps = 6;
        /** Where something went off, and how far that frightens; or null. */
        double[] bang;
        private final List<Lure> lures = new ArrayList<>();

        void lure(double x, double y, double z, float far) {
            lures.add(new Lure(x, y, z, far));
        }

        void clear() {
            lures.clear();
        }

        private Lure lure(double x, double y, double z) {
            Lure best = null;
            double least = 1;
            for (Lure l : lures) {
                double d = Math.hypot(l.x - x, l.z - z) / l.far;
                if (d < least && Math.abs(l.y - y) < 7) {
                    least = d;
                    best = l;
                }
            }
            return best;
        }
    }

    final Around around = new Around();

    // ------------------------------------------------------------------ on the wing

    /** One that flies: where it is at a time. */
    private abstract static class Flyer {
        final Bird bird;
        final Nature nature;
        /** How far it is away to its roost, 0 to 1. */
        double roosts;
        double x;
        double y;
        double z;
        /** From its place on: how it goes. */
        double yaw;
        double bank;
        double climb;
        boolean flying = true;
        final double own;

        Flyer(Bird bird, Random r) {
            this.bird = bird;
            own = r.nextDouble() * 1000;
            nature = Nature.of(bird.name());
        }

        abstract void at(double t, float dt, double px, double py, double pz);

        /** How hard it beats its wings then. */
        double power(double t) {
            double g = Math.sin(t * 0.5 + own) * 0.5 + 0.5;
            return climb > 0.2 ? 1 : g < bird.glide() ? 0 : Math.min(1, (g - bird.glide()) * 8);
        }
    }

    /** Round and round a place for ever, never quite the same way. */
    private static final class Loop extends Flyer {
        private final double cx;
        private final double cy;
        private final double cz;
        private final double r;
        private final double rate;
        private final double lean;
        private final double sway;

        Loop(Bird bird, double x, double y, double z, double r, Random random) {
            super(bird, random);
            cx = x;
            cy = y;
            cz = z;
            this.r = r;
            rate = bird.speed() / r * (random.nextDouble() < 0.5 ? 1 : -1);
            lean = random.nextDouble() * Math.PI;
            sway = 0.2 + 0.25 * random.nextDouble();
        }

        private void place(double t) {
            double a = (t + own) * rate;
            double k = r * (1 + sway * Math.sin(a * 0.37 + own));
            double u = Math.cos(a) * k;
            double v = Math.sin(a) * k * (0.62 + 0.2 * Math.sin(a * 0.21));
            x = cx + u * Math.cos(lean) - v * Math.sin(lean) + r * 0.4 * Math.sin(a * 0.13 + own);
            z = cz + u * Math.sin(lean) + v * Math.cos(lean) + r * 0.4 * Math.cos(a * 0.17);
            y = cy + Math.min(6, r * 0.16) * Math.sin(a * 0.53 + own);
        }

        @Override
        void at(double t, float dt, double px, double py, double pz) {
            place(t + 0.25);
            double x2 = x;
            double y2 = y;
            double z2 = z;
            place(t - 0.25);
            double x0 = x;
            double y0 = y;
            double z0 = z;
            place(t);
            double before = Math.atan2(z - z0, x - x0);
            double after = Math.atan2(z2 - z, x2 - x);
            yaw = Math.atan2(z2 - z0, x2 - x0);
            double speed = Math.hypot(x2 - x0, z2 - z0) * 2;
            // Leaning into the turn: as far as holds it up.
            bank = Math.clamp(Math.IEEEremainder(after - before, 2 * Math.PI) * 4 * speed / 14, -0.95, 0.95);
            climb = Math.atan2(y2 - y0, Math.max(0.5, speed / 2));
        }
    }

    /** Sits somewhere, and goes for a turn in the air every now and then, or when somebody comes too near. */
    private static final class Percher extends Flyer {
        private final double sx;
        private final double sy;
        private final double sz;
        private final double every;
        private double since = -1;
        private double lastTurn = Double.NaN;
        private double r;
        private double way;
        private double faces;
        private final Random random;

        Percher(Bird bird, double x, double y, double z, Random r) {
            super(bird, r);
            this.x = sx = x;
            this.y = sy = y;
            this.z = sz = z;
            every = 40 + r.nextDouble() * 80;
            faces = r.nextDouble() * 6.28;
            random = new Random(r.nextInt());
        }

        @Override
        void at(double t, float dt, double px, double py, double pz) {
            double turn = Math.floor((t + own) / every);
            boolean due = !Double.isNaN(lastTurn) && turn != lastTurn && roosts < 0.5;
            lastTurn = turn;
            boolean near = Math.abs(px - sx) + Math.abs(pz - sz) < 7 && Math.abs(py - sy) < 5;
            if (since < 0 && dt > 0 && (due || near)) {
                since = 0;
                r = 9 + random.nextDouble() * 14;
                way = near ? Math.atan2(sz - pz, sx - px) + (random.nextDouble() - 0.5) : random.nextDouble() * 6.28;
            }
            if (since >= 0) {
                since += dt;
                double secs = 2 * Math.PI * r * 0.85 / bird.speed() + 1.6;
                if (since > secs) {
                    if (near) {
                        since -= secs; // round again until it is quiet down there
                    } else {
                        since = -1;
                        faces = yaw;
                    }
                }
                if (since >= 0) {
                    fly(since / secs, secs);
                    return;
                }
            }
            flying = false;
            x = sx;
            y = sy;
            z = sz;
            yaw = faces;
            bank = 0;
            climb = 0;
        }

        private void fly(double p, double secs) {
            place(p + 0.01);
            double x2 = x;
            double y2 = y;
            double z2 = z;
            place(p - 0.01);
            yaw = Math.atan2(z2 - z, x2 - x);
            climb = Math.clamp(Math.atan2(y2 - y, Math.hypot(x2 - x, z2 - z)), -0.8, 0.8);
            place(p);
            bank = 0.35 * Math.sin(Math.PI * p);
            flying = true;
        }

        /** Out and round and back to where it sat, slowly off and slowly down. */
        private void place(double p) {
            p = Math.clamp(p, 0, 1);
            double q = p * p * (3 - 2 * p) * 0.35 + p * 0.65;
            double a = 2 * Math.PI * q;
            double u = r * (1 - Math.cos(a));
            double v = r * 0.7 * Math.sin(a);
            x = sx + Math.cos(way) * u - Math.sin(way) * v;
            z = sz + Math.sin(way) * u + Math.cos(way) * v;
            double s = Math.sin(Math.PI * Math.clamp(p, 0, 1));
            y = sy + (4 + r * 0.4) * Math.pow(s, 0.8);
        }

        @Override
        double power(double t) {
            return climb > -0.1 ? 1 : 0.3;
        }
    }

    // ------------------------------------------------------------------ a frame

    /** Moves them and sets them on the stage. {@code time} is one that never starts over; {@code dt} 0 for a still picture. */
    /** The animals so near a place, where they were last seen to be. */
    List<Beast> near(double x, double y, double z, double within) {
        List<Beast> out = new ArrayList<>();
        near(tame, flyers, x, y, z, within, out);
        for (Cell c : cells.values()) {
            near(c.walkers, c.flyers, x, y, z, within, out);
        }
        return out;
    }

    private static void near(List<Walker> walkers, List<Flyer> flyers, double x, double y, double z, double within, List<Beast> out) {
        for (Walker w : walkers) {
            if (w.mood != Mood.SLEEP && Math.abs(w.x - x) < within && Math.abs(w.y - y) < within && Math.abs(w.z - z) < within) {
                out.add(new Beast(w.kind.name(), w.x, w.y, w.z));
            }
        }
        for (Flyer f : flyers) {
            if (f.roosts < 0.5 && Math.abs(f.x - x) < within && Math.abs(f.y - y) < within && Math.abs(f.z - z) < within) {
                out.add(new Beast(f.bird.name(), f.x, f.y, f.z));
            }
        }
    }

    void frame(World world, Stage stage, Vector3 camera, double time, float dt, double px, double py, double pz) {
        int cx = (int) Math.floor(px / CELL);
        int cz = (int) Math.floor(pz / CELL);
        for (LongMap.Entries<Cell> it = cells.entries(); it.hasNext(); ) {
            long k = it.next().key;
            if (Math.abs((int) (k >> 32) - cx) > REACH + 1 || Math.abs((int) k - cz) > REACH + 1) {
                it.remove();
            }
        }
        boolean high = py > -200;
        // One square a frame, so that coming here all at once isn't felt; all of them for a picture on its own.
        int room = dt > 0 ? 1 : Integer.MAX_VALUE;
        for (int x = cx - REACH; high && x <= cx + REACH; x++) {
            for (int z = cz - REACH; z <= cz + REACH; z++) {
                long k = (long) x << 32 | z & 0xFFFFFFFFL;
                Cell c = cells.get(k);
                if (c == null) {
                    if (room-- <= 0) {
                        continue;
                    }
                    cells.put(k, c = fill(x, z));
                }
                walkers(c.walkers, world, stage, camera, dt, px, py, pz);
                flyers(c.flyers, stage, camera, time, dt, px, py, pz);
            }
        }
        walkers(tame, world, stage, camera, dt, px, py, pz);
        flyers(flyers, stage, camera, time, dt, px, py, pz);
    }

    private void walkers(List<Walker> all, World world, Stage stage, Vector3 camera, float dt, double px, double py, double pz) {
        for (Walker w : all) {
            float x = (float) (w.x - camera.x);
            float z = (float) (w.z - camera.z);
            float size = w.kind.scale() * 40;
            float d2 = x * x + z * z;
            float far = Math.min(200, SEEN * size);
            if (d2 > far * far || !w.tick(world, dt, px, py, pz, around)) {
                continue;
            }
            float y = (float) (w.shownY - camera.y);
            float d = (float) Math.sqrt(d2 + y * y);
            if (d > far) {
                continue;
            }
            Beasts.pose(w.kind, at, x, y, z, (float) w.yaw, w.step, w.pace, w.down, w.t, w.lies);
            stage.add(w.kind.figure(), w.colours, lod(d, 1), at, 1, x, y + size / 2, z, size);
            if (around.night && w.nature.eyes() != 0 && w.lies < 0.4f && around.glare > 0) {
                eyes(stage, w, px - w.x, pz - w.z, d);
            }
        }
    }

    /** Two points of light at the edge of a light, where something looks into it. */
    private void eyes(Stage stage, Walker w, double dx, double dz, float d) {
        if (d < 5 || d > around.glare * 0.9f) {
            return;
        }
        // Only when it looks this way; and it blinks.
        double off = Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - w.yaw, 2 * Math.PI));
        if (off > 0.9 || w.down > 0.5f || (w.t + 0.2 + w.early * 4) % 4.7 < 0.14) {
            return;
        }
        Affine head = at[Beasts.NECK];
        float s = w.kind.scale();
        float[] e = Beasts.eyes(w.kind.name());
        for (int k = -1; k <= 1; k += 2) {
            float x = head.x + head.ax * e[0] * k + head.bx * e[1] + head.cx * e[2];
            float y = head.y + head.ay * e[0] * k + head.by * e[1] + head.cy * e[2];
            float z = head.z + head.az * e[0] * k + head.bz * e[1] + head.cz * e[2];
            Fittings.eye(stage, w.nature.eyes(), x, y, z, Math.max(1.05f * s, d * 0.0014f));
        }
    }

    private void flyers(List<Flyer> all, Stage stage, Vector3 camera, double time, float dt, double px, double py, double pz) {
        for (Flyer f : all) {
            float reach = f.bird.span();
            double far = SEEN * reach * 1.6 + 60;
            f.at(time, dt, px, py, pz);
            // At dusk those that go round and round go off one after another, low over the land; those that sit stay and put their heads down.
            boolean up = f.nature.up().at(around.hour, f.own / 1000);
            f.roosts = Math.clamp(f.roosts + (dt == 0 ? up ? -1 : 1 : (up ? -dt : dt) / 14), 0, 1);
            if (f.roosts > 0 && f.flying && !(f instanceof Percher)) {
                if (f.roosts >= 1) {
                    continue;
                }
                double off = f.roosts * f.roosts * 160;
                double way = f.own * 6.28;
                f.x += Math.cos(way) * off;
                f.z += Math.sin(way) * off;
                f.y += off * 0.12;
            }
            float x = (float) (f.x - camera.x);
            float y = (float) (f.y - camera.y);
            float z = (float) (f.z - camera.z);
            float d = (float) Math.sqrt(x * x + y * y + z * z);
            if (d > far) {
                continue;
            }
            float beat = (float) ((time * f.bird.beat() + f.own) * 2 * Math.PI % (2 * Math.PI));
            float head = f.flying ? 0 : f.roosts > 0.5 ? 2.4f : (float) (Math.sin(time * 0.6 + f.own) * Math.sin(time * 0.23 + f.own * 3)) * 1.3f;
            Beasts.pose(f.bird, at, x, y, z, (float) f.yaw, (float) f.bank, (float) f.climb, beat, (float) f.power(time), f.flying, head);
            stage.add(f.bird.figure(), f.bird.figure().colours(), lod(d, 1.2f), at, 1, x, y, z, reach);
        }
    }

    private static int lod(float d, float k) {
        return d < 12 * k ? 0 : d < 34 * k ? 1 : 2;
    }

    int animals() {
        int n = tame.size() + flyers.size();
        for (Cell c : cells.values()) {
            n += c.walkers.size() + c.flyers.size();
        }
        return n;
    }
}
