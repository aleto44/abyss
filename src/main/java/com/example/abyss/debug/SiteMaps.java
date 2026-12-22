package com.example.abyss.debug;

import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.island.IslandSites;
import com.example.abyss.world.gen.island.IslandSites.Settlement;
import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.IslandSites.Tower;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.Town;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.gen.island.TownPlan.Place;
import com.example.abyss.world.gen.island.TownPlan.Plan;
import com.example.abyss.world.gen.island.TownPlan.Plot;
import com.example.abyss.world.gen.island.TownPlan.Street;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;

/**
 * Maps of where {@link IslandSites} puts the town, the port and the ways between them, with close-ups of
 * the streets and plots {@link TownPlan} lays out there, and how what
 * it finds varies from seed to seed. Run it with {@code ./gradlew sites}; see
 * {@code docs/engine/checking.md}.
 */
public final class SiteMaps {

    private static final int BLOCKS = 5;
    private static final int SIZE = 1700;
    private static final int MAPS = 12;
    /** Pixels a block, and blocks across, on the maps of the town and the port. */
    private static final int CLOSE = 3;
    private static final int ACROSS = 460;
    /** Blocks a pixel on the map of the water, and how far from the axis it reaches. */
    private static final int WATER_BLOCKS = 2;
    private static final int WATER_REACH = 1950;

    private SiteMaps() {
    }

    public static void main(String[] args) throws IOException {
        File out = new File("build/sites");
        List<Long> seeds = new ArrayList<>(List.of(42L));
        boolean waterOnly = false;
        for (String a : args) {
            String value = a.substring(a.indexOf('=') + 1);
            if (a.startsWith("--out=")) {
                out = new File(value);
            } else if (a.startsWith("--seeds=")) {
                seeds.clear();
                for (String s : value.split(",")) {
                    seeds.add(Long.parseLong(s.trim()));
                }
            } else if (a.startsWith("--only=")) {
                waterOnly = value.equals("water");
            } else if (a.startsWith("--count=")) {
                // The same random seeds every time, after 42.
                Random random = new Random(1);
                while (seeds.size() < Integer.parseInt(value)) {
                    seeds.add((long) random.nextInt());
                }
            }
        }
        out.mkdirs();
        for (long seed : seeds.subList(0, Math.min(MAPS, seeds.size()))) {
            System.out.println("seed " + seed + ": " + IslandSites.forWater(seed));
            ImageIO.write(water(seed), "png", new File(out, "seed" + seed + "-water.png"));
        }
        if (waterOnly) {
            return;
        }
        List<Settlement> found = new ArrayList<>();
        List<Plan> plans = new ArrayList<>();
        long start = System.nanoTime();
        for (long seed : seeds) {
            Settlement s = IslandSites.forSeed(seed);
            found.add(s);
            Plan plan = TownPlan.forSeed(seed);
            plans.add(plan);
            if (found.size() <= MAPS) {
                System.out.printf("seed %d: gate %s, yard %s, hoist %s, quay %s, pass %s, %d towers%n", seed, text(s.gate()),
                        text(s.yard()), text(s.hoist()), text(s.quay()), text(s.pass()), s.ropeway().size());
                ImageIO.write(draw(seed, s), "png", new File(out, "seed" + seed + ".png"));
                ImageIO.write(closeUp(seed, plan.town(), s.gate(), s.yard()), "png", new File(out, "seed" + seed + "-town.png"));
                ImageIO.write(closeUp(seed, plan.port(), s.quay(), s.quay()), "png", new File(out, "seed" + seed + "-port.png"));
            }
            for (Kind k : Kind.values()) {
                if (!k.open && plan.town().plots().stream().noneMatch(p -> p.kind() == k)
                        && plan.port().plots().stream().noneMatch(p -> p.kind() == k)) {
                    System.out.printf("  poor: seed %d has no %s%n", seed, k);
                }
            }
            if (s.ropeway().isEmpty() || s.buildable() < 0.75f || s.shelter() < 0.6f) {
                System.out.printf("  poor: seed %d, %d towers, buildable %.2f, shelter %.2f%n", seed, s.ropeway().size(),
                        s.buildable(), s.shelter());
            }
        }
        System.out.printf("%d seeds, %.1f s each with their water and maps%n%-26s %8s %8s %8s %8s %8s%n", seeds.size(),
                (System.nanoTime() - start) / 1e9 / seeds.size(), "", "lowest", "10%", "middle", "90%", "highest");
        spread("buildable share", found, Settlement::buildable);
        spread("shelter", found, Settlement::shelter);
        spread("gate to stream", found, s -> distance(s.gate(), s.hoist()));
        spread("road, blocks", found, s -> length(s.road()));
        spread("road, highest", found, s -> s.road().stream().mapToInt(Spot::y).max().orElse(0));
        spread("road, steepest 80", found, s -> steepest(s.road()));
        spreadOf("stations on the lip", seeds, s -> Town.lifts(s).size());
        List<Settlement> roped = found.stream().filter(s -> !s.ropeway().isEmpty()).toList();
        if (!roped.isEmpty()) {
            spread("ropeway, blocks", roped, s -> length(s.ropeway().stream().map(Tower::foot).toList()));
            spread("ropeway, pass height", roped, s -> s.pass().y());
            spread("ropeway, towers", roped, s -> s.ropeway().size());
            spread("ropeway, steepest", roped, s -> ropeSteepest(s.ropeway()));
        }
        spreadPlaces("town", plans.stream().map(Plan::town).toList());
        spreadPlaces("port", plans.stream().map(Plan::port).toList());
    }

    private static void spreadPlaces(String name, List<Place> places) {
        spreadOf(name + ", buildings", places, p -> p.plots().stream().filter(b -> !b.kind().open && !b.kind().rough()).count());
        spreadOf(name + ", streets", places, p -> p.streets().size());
        spreadOf(name + ", steepest 24", places, p -> p.streets().stream().filter(t -> !t.name().equals("Steps") && !t.name().equals("Light Path"))
                .mapToDouble(t -> steepest(t.path(), 24)).max().orElse(0));
        spreadOf(name + ", foundations", places, p -> p.plots().stream().filter(b -> !b.kind().open)
                .mapToInt(b -> b.high() - b.low()).average().orElse(0));
    }

    private static String text(Spot s) {
        return s == null ? "none" : "(" + s.x() + ", " + s.y() + ", " + s.z() + ")";
    }

    private static double distance(Spot a, Spot b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }

    private static double length(List<Spot> way) {
        return IntStream.range(1, way.size()).mapToDouble(i -> distance(way.get(i - 1), way.get(i))).sum();
    }

    /** The steepest stretch of at least 80 blocks, or of another length. */
    private static double steepest(List<Spot> way) {
        return steepest(way, 80);
    }

    private static double steepest(List<Spot> way, int over) {
        double worst = 0;
        for (int i = 0; i < way.size(); i++) {
            double run = 0;
            int j = i;
            while (run < over && j + 1 < way.size()) {
                run += distance(way.get(j), way.get(++j));
            }
            if (run >= over) {
                worst = Math.max(worst, Math.abs(way.get(j).y() - way.get(i).y()) / run);
            }
        }
        return worst;
    }

    private static double ropeSteepest(List<Tower> way) {
        return IntStream.range(1, way.size()).mapToDouble(i -> Math.abs(way.get(i).foot().y() + way.get(i).height()
                - way.get(i - 1).foot().y() - way.get(i - 1).height()) / distance(way.get(i).foot(), way.get(i - 1).foot()))
                .max().orElse(0);
    }

    private static void spread(String name, List<Settlement> all, ToDoubleFunction<Settlement> of) {
        spreadOf(name, all, of);
    }

    private static <T> void spreadOf(String name, List<T> all, ToDoubleFunction<T> of) {
        double[] v = all.stream().mapToDouble(of).sorted().toArray();
        int n = v.length - 1;
        System.out.printf("%-26s %8.2f %8.2f %8.2f %8.2f %8.2f%n", name, v[0], v[n / 10], v[n / 2], v[n * 9 / 10], v[n]);
    }

    // ------------------------------------------------------------------ drawing

    private static int px(double block) {
        return (int) Math.round(block / BLOCKS + SIZE / 2.0);
    }

    private static BufferedImage draw(long seed, Settlement s) {
        IslandShape shape = new IslandShape(seed);
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
        IntStream.range(0, SIZE).parallel().forEach(j -> {
            for (int i = 0; i < SIZE; i++) {
                float x = (i - SIZE / 2) * BLOCKS;
                float z = (j - SIZE / 2) * BLOCKS;
                image.setRGB(i, j, colour(shape, x, z));
            }
        });
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        g.setStroke(new BasicStroke(4));
        g.setColor(new Color(0x6B3E1E));
        List<float[]> way = Town.way(seed);
        line(g, way.stream().map(p -> new Spot((int) p[0], (int) p[1], (int) p[2])).toList());
        g.setColor(new Color(0xC0202A));
        g.setStroke(new BasicStroke(2));
        List<Spot> towers = Town.towers(seed).stream().map(t -> new Spot(t[0], t[1], t[2])).toList();
        line(g, towers);
        for (Spot t : towers) {
            g.fillRect(px(t.x()) - 3, px(t.z()) - 3, 6, 6);
        }
        TownMap map = TownMap.of(seed);
        g.setColor(new Color(0x6B3E1E));
        for (TownMap.Way w : map.liftPaths) {
            line(g, IntStream.range(0, w.x().length).mapToObj(i -> new Spot((int) w.x()[i], (int) w.y()[i], (int) w.z()[i])).toList());
        }
        g.setColor(new Color(0xC0202A));
        for (Lift l : map.lifts) {
            line(g, List.of(new Spot((int) l.topX, 0, (int) l.topZ), new Spot((int) l.footX, 0, (int) l.footZ)));
            g.fillRect(px(l.topX) - 4, px(l.topZ) - 4, 8, 8);
            g.fillRect(px(l.footX) - 4, px(l.footZ) - 4, 8, 8);
        }
        label(g, "Gate", s.gate());
        label(g, "Yard", s.yard());
        label(g, "Hoist", s.hoist());
        label(g, "Pass", s.pass());
        label(g, "Quay", s.quay());
        g.dispose();
        return image;
    }

    /** The slope round the pit from above, with its lakes and streams, and those on the ledges below its lip. */
    private static BufferedImage water(long seed) {
        int size = 2 * WATER_REACH / WATER_BLOCKS;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        IntStream.range(0, size).parallel().forEach(j -> {
            IslandShape shape = SHAPES.get().computeIfAbsent(seed, IslandShape::new);
            for (int i = 0; i < size; i++) {
                int x = i * WATER_BLOCKS - WATER_REACH;
                int z = j * WATER_BLOCKS - WATER_REACH;
                int rgb = colour(shape, x, z);
                for (int k = 0; k < WATER_BLOCKS * WATER_BLOCKS; k++) {
                    int bx = x + k % WATER_BLOCKS;
                    int bz = z + k / WATER_BLOCKS;
                    if (IslandSites.isLake(seed, bx, bz)) {
                        rgb = 0x1F5FD0;
                    } else if (IslandSites.isWater(seed, bx, (int) Math.floor(shape.height(bx, bz)), bz)) {
                        rgb = 0x3F86E6;
                    }
                }
                image.setRGB(i, j, rgb);
            }
        });
        return image;
    }

    /** Shapes aren't thread-safe. */
    private static final ThreadLocal<java.util.Map<Long, IslandShape>> SHAPES = ThreadLocal.withInitial(java.util.HashMap::new);

    private static int colour(IslandShape shape, float x, float z) {
        float r = (float) Math.hypot(x, z);
        if (r < 1100 && r < shape.pitRadius(x / Math.max(r, 1), z / Math.max(r, 1))) {
            return 0x14161C;
        }
        float h = shape.height(x, z);
        if (h <= 0) {
            return h > -8 ? 0x8FC7CF : h > -60 ? 0x5FA3B8 : 0x2F6E8C;
        }
        // Lit from the north-west, with a line every 50 blocks up.
        float light = 0.85f + 0.35f * Math.clamp((shape.height(x + 6, z + 6) - h) / -8f, -1f, 1f);
        if (Math.floor(h / 50) != Math.floor(shape.height(x + BLOCKS, z) / 50)) {
            light *= 0.8f;
        }
        int base = h < 6 ? 0xE0D3A0 : h < 300 ? 0xA9BF86 : 0xC2AE90;
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            out |= Math.min(255, (int) ((base >> shift & 255) * light)) << shift;
        }
        return out;
    }

    private static void line(Graphics2D g, List<Spot> way) {
        for (int i = 1; i < way.size(); i++) {
            g.drawLine(px(way.get(i - 1).x()), px(way.get(i - 1).z()), px(way.get(i).x()), px(way.get(i).z()));
        }
    }

    private static void label(Graphics2D g, String name, Spot at) {
        if (at == null) {
            return;
        }
        int x = px(at.x());
        int z = px(at.z());
        g.setColor(Color.WHITE);
        g.fillOval(x - 6, z - 6, 12, 12);
        g.setColor(Color.BLACK);
        g.drawOval(x - 6, z - 6, 12, 12);
        g.drawString(name, x + 11, z + 8);
        g.setColor(Color.WHITE);
        g.drawString(name, x + 10, z + 7);
    }

    /** The streets and plots of one place, with a contour every 5 blocks up. */
    private static BufferedImage closeUp(long seed, Place place, Spot a, Spot b) {
        IslandShape shape = new IslandShape(seed);
        int size = ACROSS * CLOSE;
        int x0 = (a.x() + b.x() - ACROSS) / 2;
        int z0 = (a.z() + b.z() - ACROSS) / 2;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        IntStream.range(0, size).parallel().forEach(j -> {
            for (int i = 0; i < size; i++) {
                float x = x0 + i / (float) CLOSE;
                float z = z0 + j / (float) CLOSE;
                int rgb = colour(shape, x, z);
                float r = (float) Math.hypot(x, z);
                float h = shape.height(x, z);
                boolean line = Math.floor(h / 5) != Math.floor(shape.height(x + 0.5f, z) / 5)
                        || Math.floor(h / 5) != Math.floor(shape.height(x, z + 0.5f) / 5);
                boolean water = r > 1000 && r < 1900 && IslandSites.isWater(seed, (int) Math.floor(x), (int) Math.floor(h), (int) Math.floor(z));
                image.setRGB(i, j, water ? 0x3F86C6 : line && h > 0 && r >= shape.pitRadius(x / r, z / r)
                        ? (rgb >> 1 & 0x7F7F7F) + 0x303030 : rgb);
            }
        });
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (Street s : place.streets()) {
            g.setColor(new Color(s.name().equals("Steps") ? 0xE8E0D0 : s.name().equals("Jetty") ? 0x6B4A2B : 0xF2E3BC));
            g.setStroke(new BasicStroke(s.width() * CLOSE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 1; i < s.path().size(); i++) {
                Spot p = s.path().get(i - 1);
                Spot q = s.path().get(i);
                g.drawLine((p.x() + 1 - x0) * CLOSE, (p.z() + 1 - z0) * CLOSE, (q.x() + 1 - x0) * CLOSE, (q.z() + 1 - z0) * CLOSE);
            }
        }
        g.setStroke(new BasicStroke(1.5f));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        for (Plot p : place.plots()) {
            int x = (p.x() - x0) * CLOSE;
            int z = (p.z() - z0) * CLOSE;
            int w = p.width() * CLOSE;
            int d = p.depth() * CLOSE;
            g.setColor(new Color(p.kind().open ? 0xE9D6A0 : p.kind() == Kind.CUTTING ? 0x6E8B3D : p.kind() == Kind.FIELD ? 0xC9B24A : p.kind() == Kind.TOWN_HALL ? 0xE0A92E
                    : switch (p.age()) {
                        case FIELD_STONE -> 0x8D9199;
                        case PLASTER -> 0xD98C6A;
                        case PLANK -> 0x9A6B43;
                        case CANVAS -> 0xF4F1E6;
                    }));
            g.fillRect(x, z, w, d);
            g.setColor(Color.DARK_GRAY);
            g.drawRect(x, z, w, d);
            if (!p.kind().open && !p.kind().rough()) {
                g.setColor(Color.BLACK);
                g.fillRect(x + w / 2 - 2 + p.faceX() * (w / 2 - 2), z + d / 2 - 2 + p.faceZ() * (d / 2 - 2), 5, 5);
            }
        }
        for (Plot p : place.plots()) {
            if (!p.kind().toString().endsWith("HOUSE") && p.kind() != Kind.TENT && p.kind() != Kind.FIELD && p.kind() != Kind.FARM
                    || List.of("WAREHOUSE", "MAP_HOUSE", "HOIST_HOUSE", "WASH_HOUSE", "LIGHTHOUSE").contains(p.kind().toString())) {
                String name = p.kind().toString().toLowerCase().replace('_', ' ');
                int x = (p.x() + p.width() - x0) * CLOSE + 2;
                int z = (p.z() + p.depth() / 2 - z0) * CLOSE + 4;
                g.setColor(Color.WHITE);
                for (int k = 0; k < 9; k++) {
                    g.drawString(name, x + k % 3 - 1, z + k / 3 - 1);
                }
                g.setColor(Color.BLACK);
                g.drawString(name, x, z);
            }
        }
        g.dispose();
        return image;
    }
}
