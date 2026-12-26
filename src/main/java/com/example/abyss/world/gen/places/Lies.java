package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.boiler.BoilerGenerator;
import com.example.abyss.world.gen.cloud.CloudFloorGenerator;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.drain.DrainGenerator;
import com.example.abyss.world.gen.gardens.Floaters;
import com.example.abyss.world.gen.island.IslandProcessor;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.places.Spot.Lie;
import com.example.abyss.world.gen.roots.HollowTree;
import com.example.abyss.world.gen.roots.HollowTree.Shelf;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.gen.roots.Spires;
import com.example.abyss.world.gen.splinters.SplintersShape;
import com.example.abyss.world.gen.throat.ThroatGenerator;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds where in a layer something could stand, from the layer's own shape: ledges and the caves behind them, islands, limbs, old shorelines.
 * Only about where: the exact ground is looked at when something is built there ({@link Work#level}). Each spot has a number of its own, from the
 * seed and what it is on, so the rest of what happens there follows from that.
 */
final class Lies {

    private final long seed;
    private final Layer layer;
    private final ProceduralGenerator generator;
    private final List<Spot> out = new ArrayList<>();

    private Lies(long seed, Layer layer, ProceduralGenerator generator) {
        this.seed = seed;
        this.layer = layer;
        this.generator = generator;
    }

    /** All spots in a layer, always in the same order. */
    static List<Spot> of(long seed, Layer layer, ProceduralGenerator generator) {
        Lies lies = new Lies(seed, layer, generator);
        switch (layer) {
            case THE_EDGE, FOREST_DEPTHS -> lies.ledges(((IslandProcessor) generator.generatorFor(layer)).shape());
            case HANGING_GARDENS -> lies.islands();
            case THE_THROAT -> lies.throat((ThroatGenerator) generator.generatorFor(layer));
            case CLOUD_FLOOR -> {
                SplintersShape land = new SplintersShape(seed);
                lies.land(land);
                lies.spires(land);
            }
            case THE_SPLINTERS -> {
                SplintersShape stone = new SplintersShape(seed);
                lies.shelves(stone.hollow());
                lies.cracks(stone);
            }
            case UPSIDE_DOWN_FOREST -> {
                lies.shelves(new HollowTree(seed));
                lies.limbs(RootedForest.forSeed(seed));
            }
            case OCEANIA -> {
                lies.shelves(new HollowTree(seed));
                lies.limbs(RootedForest.forSeed(seed));
                lies.shores((DomeGenerator) generator.generatorFor(layer));
                lies.bed((DomeGenerator) generator.generatorFor(layer));
            }
            case THE_DRAIN -> lies.winding();
            case THE_BOILER -> lies.floor((BoilerGenerator) generator.generatorFor(layer));
            default -> {
            }
        }
        return lies.out;
    }

    private void add(Lie lie, double x, double y, double z, double facing, double room, long which, Object of) {
        if (y <= layer.getYEnd() + 1 || y > layer.getYStart() + (layer == Layer.THE_EDGE ? -1 : 1)) {
            return; // a gorge's floor or a hill's top that is in the next layer's depth, or up where people live
        }
        out.add(new Spot(lie, layer, x, y, z, facing, room, Dice.of(seed, layer.ordinal(), which, lie.ordinal()), of));
    }

    private Dice dice(long what, long a, long b) {
        return new Dice(Dice.of(seed, what, a, b));
    }

    // ------------------------------------------------------------------ the pit

    /** Blocks of ledge from one spot to the next. */
    private static final double ALONG = 80;

    /** A ledge in one direction: how high its top is at the wall, how far from the axis the wall is, where the open part begins, and where its rim is. */
    private record Shelving(double top, double wall, double back, double rim) {

        double wide() {
            return back - rim;
        }

        /** How high its top is so far from the axis. */
        double at(double r) {
            return top - 0.04 * Math.max(0, wall - r) + 1;
        }
    }

    /** What ledge {@code k} is like in a direction; null for none. */
    private static Shelving ledge(IslandShape shape, int k, double angle) {
        float[] ledge = new float[2];
        float dx = (float) Math.cos(angle);
        float dz = (float) Math.sin(angle);
        float pitR = shape.pitRadius(dx, dz);
        shape.ledge(k, (float) angle, dx, dz, pitR, ledge);
        if (ledge[0] <= 0) {
            return null;
        }
        float mean = IslandShape.wallRadius((int) ledge[1], pitR);
        double back = mean + shape.wallRoughness(dx * mean, (int) ledge[1] + 2, dz * mean, mean, mean);
        double top = ledge[1];
        double reach = ledge[0];
        if (k > 0) {
            // The underside of the one above comes down before the wall.
            shape.ledge(k - 1, (float) angle, dx, dz, pitR, ledge);
            double under = 0;
            for (int t = 0; t < 3 && ledge[0] > 0; t++) {
                // Its top slopes, and its underside with it.
                under = Math.max(0, IslandShape.ledgeProfile(ledge[0], (float) (ledge[1] - 0.04 * under - top - 5)));
            }
            if (under > 0) {
                back = Math.min(back, IslandShape.wallRadius((int) top + 5, pitR) - under - 4);
            }
        }
        return new Shelving(top, mean, back, mean - reach);
    }

    private void ledges(IslandShape shape) {
        for (int k = 0; k < IslandShape.ledges(); k++) {
            int level = IslandShape.ledgeHeight(k);
            if (Layer.forY(level) != layer) {
                continue;
            }
            int slots = (int) (2 * Math.PI * IslandShape.wallRadius(level, IslandShape.PIT_RADIUS) / ALONG);
            for (int i = 0; i < slots; i++) {
                Dice d = dice(0x1ED6E, k, i);
                double a = (i + d.between(0.15, 0.85)) * 2 * Math.PI / slots;
                Shelving s = ledge(shape, k, a);
                if (s == null || s.wide() < 48) {
                    continue; // a ramp, or none here
                }
                put(Lie.WALL, s, s.back - 9, a, 12, k * 1000L + i, null);
            }
            int j = 0;
            for (float[] g : shape.grottosAt(k)) {
                Shelving s = ledge(shape, k, g[0]);
                if (s != null && s.wide() >= 48) {
                    put(Lie.CAVE, s, s.wall + g[3] * 0.4, g[0], g[1], 100_000L + k * 1000L + j, g);
                }
                j++;
            }
            for (int i = 0; i < IslandShape.stairs() && k > 0; i++) {
                // Where the ramp down from the level above passes over this one.
                double a = shape.rampAt(i, k - 1, dice(0x7E22A, k, i).between(0.16, 0.34));
                Shelving s = ledge(shape, k, a);
                if (s != null && s.wide() >= 60) {
                    put(Lie.TERRACE, s, s.back - 14, a, 25, 200_000L + k * 1000L + i, null);
                }
            }
        }
    }

    private void put(Lie lie, Shelving s, double r, double angle, double room, long which, Object of) {
        add(lie, Math.cos(angle) * r, s.at(r), Math.sin(angle) * r, angle + Math.PI, room, which, of);
    }

    // ------------------------------------------------------------------ the gardens and the Throat

    private void islands() {
        int n = 0;
        for (Floaters.Island isle : new Floaters(seed).islands(11, 400)) {
            Dice d = dice(0x151E, n, 0);
            // A big one has room for several.
            int many = isle.radius() < 45 ? 1 : isle.radius() < 85 ? 2 : 5;
            for (int k = 0; k < many; k++) {
                double r = many == 1 ? isle.radius() * 0.3 * d.unit() : isle.radius() * 0.75 * Math.sqrt(d.unit());
                double a = d.unit() * 2 * Math.PI;
                double q = r / isle.radius();
                double y = isle.top() - 0.05 * isle.radius() * q * q + 1;
                if (Layer.forY((int) isle.top()) == layer && y < Layer.HANGING_GARDENS.getYStart() - 20) {
                    add(Lie.ISLE, isle.x() + r * Math.cos(a), y, isle.z() + r * Math.sin(a), a, isle.radius() - r, n * 8L + k, isle);
                }
            }
            n++;
        }
    }

    private void throat(ThroatGenerator throat) {
        int n = 0;
        for (ThroatGenerator.Cave c : throat.caves()) {
            add(Lie.CAVE, c.x(ThroatGenerator.ROOM_IN, c.roomSide()), c.floor(), c.z(ThroatGenerator.ROOM_IN, c.roomSide()), c.angle() + Math.PI, 8, n++, c);
        }
        for (float[] h : throat.hollows()) {
            // Only the biggest are deep enough to lie down in.
            if (h[2] > 3.4f && h[3] > 3f) {
                double r = ThroatGenerator.wallAt((int) h[1], h[0]) + 1.2;
                add(Lie.FACE, Math.cos(h[0]) * r, h[1] + 1, Math.sin(h[0]) * r, h[0] + Math.PI, 3, 100 + n, h);
            }
            n++;
        }
    }

    // ------------------------------------------------------------------ the Cloud Floor and the Splinters

    private static final double FIELD = 170;

    private void land(SplintersShape land) {
        int reach = (int) (CloudFloorGenerator.WALL_RADIUS / FIELD);
        for (int k = -reach; k <= reach; k++) {
            for (int i = -reach; i <= reach; i++) {
                Dice d = dice(0x1A4D, i, k);
                for (int t = 0; t < 5; t++) {
                    int x = (int) ((i + d.unit()) * FIELD);
                    int z = (int) ((k + d.unit()) * FIELD);
                    double r = Math.hypot(x, z);
                    if (r < 330 || r > CloudFloorGenerator.WALL_RADIUS - 200 || !land.ground(x, z)) {
                        continue;
                    }
                    double y = land.top;
                    float g = land.gorge(x, z, (float) r);
                    if (g > 0 && g < 60) {
                        continue; // on a gorge's wall
                    }
                    double[] slope = slope(land, x, z, 7);
                    if (slope == null || slope[0] > 0.42) {
                        continue;
                    }
                    double rim = gorgeNear(land, x, z);
                    if (!Double.isNaN(rim) && g == 0) {
                        add(Lie.GORGE, x, y + 1, z, rim, 9, (i + 500L) * 2000 + k + 500, null);
                    } else {
                        add(Lie.LAND, x, y + 1, z, slope[1], 14, (i + 500L) * 2000 + k + 500, null);
                    }
                    break;
                }
            }
        }
    }

    /** How steep the land is round a spot, and which way is down; null where there is none. */
    private static double[] slope(SplintersShape land, int x, int z, int apart) {
        double[] h = new double[4];
        for (int k = 0; k < 4; k++) {
            if (!land.ground(x + (k == 0 ? apart : k == 1 ? -apart : 0), z + (k == 2 ? apart : k == 3 ? -apart : 0))) {
                return null;
            }
            h[k] = land.top;
        }
        double gx = (h[0] - h[1]) / (2 * apart);
        double gz = (h[2] - h[3]) / (2 * apart);
        land.ground(x, z);
        double bend = (Math.abs(h[0] + h[1] - 2 * land.top) + Math.abs(h[2] + h[3] - 2 * land.top)) / (2 * apart);
        return new double[]{Math.hypot(gx, gz) + bend, Math.atan2(-gz, -gx)};
    }

    /** Which way a gorge is that opens within a few steps, or NaN. */
    private static double gorgeNear(SplintersShape land, int x, int z) {
        for (int far = 12; far <= 22; far += 5) {
            for (int k = 0; k < 12; k++) {
                double a = k * Math.PI / 6;
                int gx = x + (int) (far * Math.cos(a));
                int gz = z + (int) (far * Math.sin(a));
                if (land.gorge(gx, gz, (float) Math.hypot(gx, gz)) > 90) {
                    return a;
                }
            }
        }
        return Double.NaN;
    }

    private void spires(SplintersShape land) {
        Spires spires = land.forest().spires();
        float[] at = new float[4];
        int n = 0;
        // At their feet, on the side away from the way down.
        for (float[] s : spires.all()) {
            Dice d = dice(0x591F, n, 0);
            for (int k = 0; k < 2; k++) {
                double a = Math.atan2(s[1], s[0]) + d.between(-1.3, 1.3);
                double far = Math.max(s[2], s[3]) + 12;
                do {
                    far--;
                    spires.sample((float) (s[0] + far * Math.cos(a)), (float) (s[1] + far * Math.sin(a)), at);
                } while (at[0] < 12 && far > 0);
                int x = (int) (s[0] + (far + 6) * Math.cos(a));
                int z = (int) (s[1] + (far + 6) * Math.sin(a));
                double r = Math.hypot(x, z);
                if (far > 0 && r > 300 && r < CloudFloorGenerator.WALL_RADIUS - 100 && land.ground(x, z) && land.gorge(x, z, (float) r) == 0) {
                    land.ground(x, z);
                    add(Lie.WALL, x, land.top + 1, z, a, 8, 3_000_000L + n * 4L + k, s);
                }
            }
            n++;
        }
        n = 0;
        for (float[] s : spires.all()) {
            Dice d = dice(0x591E, n, 0);
            int found = 0;
            for (int t = 0; t < 60 && found < 3; t++) {
                int x = (int) (s[0] + (d.unit() * 2 - 1) * s[2]);
                int z = (int) (s[1] + (d.unit() * 2 - 1) * s[2]);
                spires.sample(x, z, at);
                float high = at[0];
                if (at[2] < 0.5f || high < 45 || high > 900) {
                    continue;
                }
                // Level all round, and somewhere to look out.
                boolean level = true;
                double open = Double.NaN;
                for (int k = 0; k < 12 && level; k++) {
                    double a = k * Math.PI / 6;
                    spires.sample((float) (x + 4 * Math.cos(a)), (float) (z + 4 * Math.sin(a)), at);
                    level = Math.abs(at[0] - high) < 0.6;
                    spires.sample((float) (x + 13 * Math.cos(a)), (float) (z + 13 * Math.sin(a)), at);
                    if (at[0] < high - 25) {
                        open = a;
                    }
                }
                if (level && !Double.isNaN(open) && land.ground(x, z)) {
                    add(Lie.SPIRE, x, land.top + 1, z, open, 5, n * 4L + found++, s);
                }
            }
            n++;
        }
    }

    /** The shelves of fungus in the Hollow, as far as they are in this layer. */
    private void shelves(HollowTree hollow) {
        List<Shelf> all = hollow.shelves();
        for (int n = 0; n < all.size(); n++) {
            Shelf s = all.get(n);
            if (s.reach() < 18 || s.half() < 14 || Layer.forY((int) s.y()) != layer) {
                continue;
            }
            // Somewhere on it that isn't under the next one up.
            Dice d = dice(0x5E1F, n, 0);
            for (int t = 0; t < 12; t++) {
                double far = Math.min(s.reach() * d.between(0.15, 0.6), 60);
                double along = s.half() * d.between(-0.5, 0.5);
                double x = s.x() + Math.cos(s.out()) * far - Math.sin(s.out()) * along;
                double z = s.z() + Math.sin(s.out()) * far + Math.cos(s.out()) * along;
                double y = s.top((float) far, (float) along) + 1;
                if (!Double.isNaN(y) && !covered(all, n, x, y, z)) {
                    add(Lie.SHELF, x, y, z, s.out(), 0.4 * Math.min(s.reach(), s.half()), n, s);
                    break;
                }
            }
        }
    }

    /** Whether another shelf's flesh is over a spot, or in it, lower than a tent needs. */
    static boolean covered(List<Shelf> all, int on, double x, double y, double z) {
        for (int k = Math.max(0, on - 14); k < Math.min(all.size(), on + 14); k++) {
            Shelf o = all.get(k);
            if (k == on || o.y() + o.thick() < y - 1) {
                continue;
            }
            double dx = x - o.x();
            double dz = z - o.z();
            double far = dx * Math.cos(o.out()) + dz * Math.sin(o.out());
            double along = dz * Math.cos(o.out()) - dx * Math.sin(o.out());
            double top = o.top((float) far, (float) along);
            if (far > -8 && !Double.isNaN(top) && top - 1.2 * o.thick() - 2 < y + 6 && top > y - 1) {
                return true;
            }
        }
        return false;
    }

    /** Floors in the cracks that the roots tore through the stone. */
    private void cracks(SplintersShape stone) {
        double cell = 210;
        int reach = (int) (2600 / cell);
        for (int k = -reach; k <= reach; k++) {
            for (int i = -reach; i <= reach; i++) {
                Dice d = dice(0xC4AC, i, k);
                for (int t = 0; t < 40; t++) {
                    int x = (int) ((i + d.unit()) * cell);
                    int z = (int) ((k + d.unit()) * cell);
                    int y = (int) d.between(Layer.THE_SPLINTERS.getYEnd() + 90, Layer.THE_SPLINTERS.getYStart() - 60);
                    if (!stone.ripped(x, y, z)) {
                        continue;
                    }
                    int down = 0;
                    while (down < 30 && stone.ripped(x, y - 1, z)) {
                        y--;
                        down++;
                    }
                    boolean room = down < 30;
                    for (int b = -2; b <= 2 && room; b += 2) {
                        for (int a = -2; a <= 2 && room; a += 2) {
                            room = stone.ripped(x + a, y + 1, z + b) && stone.ripped(x + a, y + 3, z + b) && !stone.ripped(x + a, y - 3, z + b);
                        }
                    }
                    if (room) {
                        add(Lie.TUNNEL, x, y, z, d.unit() * 2 * Math.PI, 4, (i + 500L) * 2000 + k + 500, null);
                        break;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ the forest and the sea

    private void limbs(RootedForest forest) {
        int n = 0;
        if (layer == Layer.UPSIDE_DOWN_FOREST) {
            for (RootedForest.Span s : forest.spans()) {
                double x = (s.x0() + s.x1()) / 2;
                double y = (s.y0() + s.y1()) / 2;
                double z = (s.z0() + s.z1()) / 2;
                double long1 = Math.hypot(s.x1() - s.x0(), s.z1() - s.z0());
                if (s.radius() > 2.2 && long1 > 12 && Math.abs(s.y1() - s.y0()) < 0.3 * long1) {
                    add(Lie.LIMB, x, y - s.radius(), z, Math.atan2(s.z1() - s.z0(), s.x1() - s.x0()) + Math.PI / 2, long1 / 2, n, s);
                }
                n++;
            }
        }
        for (RootedForest.Foothold f : forest.footholds()) {
            if (Layer.forY((int) f.y()) == layer) {
                add(f.inside() ? Lie.TUNNEL : Lie.BOUGH, f.x(), f.y() + 1, f.z(), f.heading(), Math.min(9, f.radius() * 0.3), 50_000L + n, f);
            }
            n++;
        }
    }

    private void shores(DomeGenerator dome) {
        int[] levels = DomeGenerator.shores();
        int slots = (int) (2 * Math.PI * DomeGenerator.SEA_RADIUS / 170);
        for (int j = 0; j < levels.length; j++) {
            Lie lie = levels[j] > DomeGenerator.SEA + 20 ? Lie.SHORE : levels[j] > DomeGenerator.SEA ? Lie.BEACH : Lie.DROWNED;
            for (int i = 0; i < slots; i++) {
                Dice d = dice(0x5403E, j, i);
                double a = (i + d.between(0.1, 0.9)) * 2 * Math.PI / slots - Math.PI;
                float[] shore = dome.shore(levels[j], (float) a);
                // On the beach at the back, where it is level and the tide doesn't come.
                double far = shore[1] * (lie == Lie.BEACH ? d.between(0.12, 0.3) : d.between(0.35, 0.62));
                add(lie, Math.cos(a) * (shore[0] - far), levels[j] + 1, Math.sin(a) * (shore[0] - far), a + Math.PI, 12, j * 10_000L + i, null);
            }
        }
    }

    /** Rings about the whirlpool's mouth on the sea's bed, looking away from it, which is down the slope there. */
    private void bed(DomeGenerator dome) {
        int n = 0;
        for (int ring = 0; ring < 4; ring++) {
            double r = 90 + 34 * ring;
            int many = (int) (2 * Math.PI * r / 30);
            Dice turn = dice(0xBED, ring, 99);
            double off = turn.unit();
            for (int i = 0; i < many; i++) {
                Dice d = dice(0xBED, ring, i);
                double a = (i + off + d.between(-0.15, 0.15)) * 2 * Math.PI / many;
                double at = r + d.between(-3, 3);
                double x = Math.cos(a) * at;
                double z = Math.sin(a) * at;
                add(Lie.BED, x, dome.bedAt((float) x, (float) z, (float) at) + 1, z, a, 10, n++, ring);
            }
        }
    }

    // ------------------------------------------------------------------ under the sea

    private void winding() {
        int slots = 4;
        for (int arm = 0; arm < 2; arm++) {
            for (int turn = 0; turn < DrainGenerator.turns(); turn++) {
                for (int i = 0; i < slots; i++) {
                    Dice d = dice(0xD4A14, arm * 100L + turn, i);
                    double a = (i + d.between(0.1, 0.9)) * 2 * Math.PI / slots - Math.PI;
                    double y = DrainGenerator.ledge(arm, turn, (float) a);
                    if (y < DrainGenerator.TOP - 40 && y > DrainGenerator.BOTTOM + 60) {
                        double r = DrainGenerator.RADIUS - 5;
                        add(Lie.WINDING, Math.cos(a) * r, y, Math.sin(a) * r, a + Math.PI, 5, arm * 1000L + turn * 10L + i, null);
                    }
                }
            }
        }
    }

    private void floor(BoilerGenerator boiler) {
        double cell = 85;
        int reach = (int) (BoilerGenerator.RADIUS / cell) + 1;
        for (int k = -reach; k <= reach; k++) {
            for (int i = -reach; i <= reach; i++) {
                Dice d = dice(0xF1004, i, k);
                double x = (i + d.unit()) * cell;
                double z = (k + d.unit()) * cell;
                double r = Math.hypot(x, z);
                if (r < BoilerGenerator.PIT_RADIUS + 18 || r > 640) {
                    continue;
                }
                add(r < 420 ? Lie.OBSIDIAN : Lie.BASALT, x, BoilerGenerator.floorAt((float) r) + 1, z, Math.atan2(-z, -x), 10, (i + 100L) * 1000 + k + 100, null);
            }
        }
        // Along the foot of the wall, where the crystals are.
        int slots = 48;
        for (int i = 0; i < slots; i++) {
            double a = (i + dice(0xF1005, i, 0).between(0.15, 0.85)) * 2 * Math.PI / slots;
            float dx = (float) Math.cos(a);
            float dz = (float) Math.sin(a);
            double r = boiler.wallAt((int) BoilerGenerator.floorAt(BoilerGenerator.RADIUS) + 3, dx, dz) - 9;
            add(Lie.CRYSTALS, dx * r, BoilerGenerator.floorAt((float) r) + 1, dz * r, a + Math.PI, 10, 1_000_000L + i, null);
        }
    }
}
