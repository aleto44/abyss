package com.example.abyss.delve;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.places.Places;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Sends somebody with a kit from place to place in a layer, and writes down what came of it. */
final class WayTry {

    static final float TICK = 1 / 60f;

    final Terrain land;
    final Means means;
    final Player body = new Player(0, 0, 0);
    final PlayerInput in = new PlayerInput();
    final List<Device> devices = new ArrayList<>();
    float streams;
    final List<String> told = new ArrayList<>();
    final Map<String, Integer> odd = new TreeMap<>();
    double worst;
    int whole;
    int partly;
    int arrived;
    int lost;
    final Map<Route.Way, Integer> ways = new TreeMap<>();
    double millis;
    double most;

    WayTry(Terrain land, Means means) {
        this.land = land;
        this.means = means;
        var g = body.gifts;
        g.sacs = means.sacs();
        g.membrane = means.membrane();
        g.grip = means.grip();
        g.roots = means.roots();
        g.climbs = (x, y, z, out) -> {
            for (Device d : devices) {
                boolean rope = d.kind() == Kind.ENDLESS_ROPE || d.kind() == Kind.COIL;
                if (rope && Math.abs(x - d.x) < 0.8 && Math.abs(z - d.z) < 0.8 && y > d.extent - 0.5 && y < d.y + 1.1) {
                    out[0] = d.x;
                    out[1] = d.z;
                    out[2] = d.y + 0.2;
                    out[3] = d.extent;
                    out[4] = 0;
                    return true;
                }
                if (d.kind() == Kind.UPWARD_BUCKET && Math.hypot(x - d.x, z - d.z) < 1.35 && y > d.y - 0.5 && y < d.extent + 1) {
                    out[0] = d.x;
                    out[1] = d.z;
                    out[2] = d.extent;
                    out[3] = d.y;
                    out[4] = 5.5;
                    return true;
                }
            }
            return false;
        };
    }

    final Feet.Hands hands = new Feet.Hands() {
        @Override
        public Device hang(Kind rope, double x, double y, double z, double fromX, double fromZ) {
            Device d = new Device(new Item(rope), Math.floor(x) + 0.5, y, Math.floor(z) + 0.5, 0, 0, y - 2);
            devices.add(d);
            return d;
        }

        @Override
        public void takes(Device d) {
            devices.remove(d);
        }

        @Override
        public Device pours(double x, double y, double z) {
            int tall = 0;
            while (tall < 48 && !solid((int) Math.floor(x), (int) Math.floor(y + 0.3) + tall, (int) Math.floor(z))) {
                tall++;
            }
            Device d = new Device(new Item(Kind.UPWARD_BUCKET), Math.floor(x) + 0.5, y, Math.floor(z) + 0.5, 0, 0, Math.floor(y + 0.3) + tall);
            devices.add(d);
            return d;
        }

        @Override
        public boolean streams(float dx, float dy, float dz, double far) {
            body.gifts.streaming = true;
            body.gifts.streamX = dx * 9;
            body.gifts.streamY = dy * 9;
            body.gifts.streamZ = dz * 9;
            streams = (float) (far / 9);
            return true;
        }
    };

    private boolean solid(int x, int y, int z) {
        return land.world.isSolidOrUnloaded(x, y, z);
    }

    private void tick() {
        for (Device d : devices) {
            if (d.kind() != Kind.UPWARD_BUCKET) {
                double end = d.kind() == Kind.COIL ? d.y - 40 : -1e9;
                for (int k = 0; k < 3 && d.extent - 1 > end && !solid((int) Math.floor(d.x), (int) d.extent - 1, (int) Math.floor(d.z)); k++) {
                    d.extent--;
                }
            }
        }
        if (body.gifts.streaming && (streams -= TICK) < 0) {
            body.gifts.streaming = false;
            body.vx *= 0.3f;
            body.vz *= 0.3f;
        }
        body.tick(land.world, in, TICK);
    }

    /** One way: from somewhere to somewhere. */
    void go(double[] from, double[] to) {
        from = floor(from);
        to = floor(to);
        if (from == null || to == null) {
            odd.merge(from == null ? "no ground" : "no goal", 1, Integer::sum);
            return;
        }
        devices.clear();
        body.teleport(from[0], from[1] + 0.01, from[2]);
        for (int i = 0; i < 30; i++) {
            in.clear();
            tick();
        }
        int tries = 0;
        Feet feet = new Feet(body, in, hands);
        while (tries++ < 5) {
            long t0 = System.nanoTime();
            Ground ground = Ground.round(land.world, body.x, body.y, body.z, 4, 2, 4);
            Route r = Wayfinder.find(ground, means, List.of(), body.x, body.y, body.z, body.onGround, to[0], to[1], to[2], 2);
            double ms = (System.nanoTime() - t0) / 1e6;
            millis += ms;
            most = Math.max(most, ms);
            if (r == null) {
                odd.merge("no start", 1, Integer::sum);
                told.add(String.format("no start at %.1f %.2f %.1f", body.x, body.y, body.z));
                return;
            }
            if (r.whole()) {
                whole++;
            } else {
                partly++;
                told.add(String.format("only partly, %.0f ms, %d steps: from %.1f %.1f %.1f to %.1f %.1f %.1f, comes to %s", ms, r.steps().size(), body.x, body.y, body.z, to[0], to[1], to[2], r.steps().isEmpty() ? "" : r.last()));
            }
            if (r.steps().isEmpty()) {
                return;
            }
            r.steps().forEach(s -> ways.merge(s.way(), 1, Integer::sum));
            feet.take(r);
            Feet.How how = Feet.How.GOING;
            for (int i = 0; i < 60 * 240 && how == Feet.How.GOING; i++) {
                how = feet.tick(TICK);
                tick();
                if (System.getenv("TRACE") != null && feet.step() != null && feet.step().way().name().equals(System.getenv("TRACE")) && i % 12 == 0) {
                    Route.Step s = feet.step();
                    System.out.printf("%5.1fs at %.1f %.1f %.1f v %.1f %.1f, d %.1f down %.1f, %s jump %s pitch %.0f %s%n", i / 60.0, body.x, body.y, body.z, Math.hypot(body.vx, body.vz), body.vy,
                            Math.hypot(s.x() - body.x, s.z() - body.z), body.y - s.y(), body.gifts.way, in.jump, body.pitch, body.onGround ? "ground" : "");
                }
                worst = Math.max(worst, body.landed);
                if (body.landed > 18.5) {
                    Route.Step s = feet.step();
                    told.add(String.format("fell at %.1f onto %.1f %.1f %.1f, going %s", body.landed, body.x, body.y, body.z, s));
                    odd.merge("falls", 1, Integer::sum);
                }
            }
            if (how == Feet.How.THERE) {
                arrived++;
                if (!r.whole()) {
                    return;
                }
                return;
            }
            lost++;
            Route.Step s = feet.step();
            odd.merge(how + " " + (s == null ? "" : s.way()), 1, Integer::sum);
            if (System.getenv("ROUND") != null) {
                for (int y = (int) body.y + 2; y > body.y - 4; y--) {
                    StringBuilder b = new StringBuilder().append(y).append(": ");
                    for (int z = -2; z <= 2; z++) {
                        for (int x = -2; x <= 2; x++) {
                            int id = land.world.getBlock((int) Math.floor(body.x) + x, y, (int) Math.floor(body.z) + z);
                            b.append(id == 0 ? "." : com.example.abyss.world.voxel.VoxelType.byId(id).name().substring(0, 3)).append(' ');
                        }
                        b.append(" | ");
                    }
                    System.out.println(b);
                }
            }
            told.add(String.format("%s at %.2f %.2f %.2f, %s from %s", how, body.x, body.y, body.z, s, before(r, s)));
        }
    }

    private static String before(Route r, Route.Step s) {
        int i = r.steps().indexOf(s);
        return i > 0 ? r.steps().get(i - 1).toString() : "the start";
    }

    double[] floor(double[] p) {
        return Ground.round(land.world, p[0], p[1], p[2], 1, 2, 2).stand(p[0], p[1], p[2], 14, 40);
    }

    static List<double[]> spots(long seed, Layer layer, Terrain land) {
        return Places.of(seed).spots(layer, land.generator());
    }

    public static void main(String[] args) {
        long seed = Long.parseLong(args[0]);
        Layer layer = Layer.valueOf(args[1]);
        int n = Integer.parseInt(args[2]);
        String kit = args.length > 3 ? args[3] : "legs";
        Means m = switch (kit) {
            case "grip" -> new Means(4.5, true, true, 0.7f, 0, 0, 0, true, false, false, 0, false, false, 0, false);
            case "wings" -> new Means(4.5, true, true, 0, 0, 0, 0.9f, true, false, false, 0, false, false, 0, false);
            case "sacs" -> new Means(999, true, true, 0, 0, 0.9f, 0, true, false, false, 0, false, false, 0, false);
            case "rope" -> new Means(4.5, true, true, 0, 0, 0, 0, true, false, true, 0, false, false, 0, false);
            case "coil" -> new Means(4.5, true, true, 0, 0, 0, 0, true, false, false, 3, true, false, 0, false);
            case "bucket" -> new Means(4.5, true, true, 0, 0, 0, 0, true, false, false, 0, false, true, 0, false);
            case "swarm" -> new Means(4.5, true, true, 0, 0, 0, 0, true, false, false, 0, false, false, 6, false);
            case "gills" -> new Means(4.5, true, true, 0, 0, 0, 0, true, true, false, 0, false, false, 0, false);
            case "all" -> new Means(999, true, true, 1, 1, 1, 1, true, true, true, 1, true, true, 7, true);
            default -> Means.LEGS;
        };
        Terrain land = new Terrain(seed);
        List<double[]> spots = spots(seed, layer, land);
        System.out.println(layer + ": " + spots.size() + " spots");
        WayTry t = new WayTry(land, m);
        java.util.Random dice = new java.util.Random(seed * 31 + layer.ordinal());
        for (int i = 0; i < n; i++) {
            double[] from = spots.get(dice.nextInt(spots.size()));
            double[] to = null;
            double near = 1e9;
            for (double[] s : spots) {
                double d = Math.hypot(s[0] - from[0], s[2] - from[2]);
                if (d > 8 && d < near && Math.abs(s[1] - from[1]) < 60) {
                    near = d;
                    to = s;
                }
            }
            double a = dice.nextDouble() * 6.28;
            if (to == null || near > 100) {
                to = new double[]{from[0] + 40 * Math.cos(a), from[1], from[2] + 40 * Math.sin(a)};
            }
            land.round(from[0], from[1], from[2], 5, 3, 5);
            String where = args.length > 4 ? args[4] : "near";
            if (!where.equals("near")) {
                Ground g = Ground.round(land.world, from[0], from[1], from[2], 4, 3, 4);
                from = g.stand(from[0], from[1], from[2], 14, 40);
                to = null;
                for (int k = 0; k < 60 && to == null && from != null; k++) {
                    double b = dice.nextDouble() * 6.28;
                    double far = 5 + 60 * dice.nextDouble();
                    double h = where.equals("down") ? -20 - 70 * dice.nextDouble() : 8 + 25 * dice.nextDouble();
                    to = g.stand(from[0] + far * Math.cos(b), from[1] + h, from[2] + far * Math.sin(b), 3, 6);
                }
                if (to == null) {
                    t.odd.merge("nothing there", 1, Integer::sum);
                    continue;
                }
            }
            t.go(from, to);
        }
        System.out.printf("whole %d, partly %d, arrived %d, lost %d, worst landing %.1f, %.0f ms a look, %.0f at most%n%s%n%s%n", t.whole, t.partly, t.arrived, t.lost, t.worst,
                t.millis / Math.max(1, t.whole + t.partly), t.most, t.ways, t.odd);
        t.told.stream().limit(40).forEach(System.out::println);
    }
}
