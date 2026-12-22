package com.example.abyss.debug;

import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.island.IslandSites;
import com.example.abyss.world.gen.island.IslandSites.Settlement;
import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.IslandSites.Tower;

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
 * Maps of where {@link IslandSites} puts the town, the port and the ways between them, and how what
 * it finds varies from seed to seed. Run it with {@code ./gradlew sites}; see
 * {@code docs/engine/checking.md}.
 */
public final class SiteMaps {

    private static final int BLOCKS = 5;
    private static final int SIZE = 1700;
    private static final int MAPS = 12;

    private SiteMaps() {
    }

    public static void main(String[] args) throws IOException {
        File out = new File("build/sites");
        List<Long> seeds = new ArrayList<>(List.of(42L));
        for (String a : args) {
            String value = a.substring(a.indexOf('=') + 1);
            if (a.startsWith("--out=")) {
                out = new File(value);
            } else if (a.startsWith("--seeds=")) {
                seeds.clear();
                for (String s : value.split(",")) {
                    seeds.add(Long.parseLong(s.trim()));
                }
            } else if (a.startsWith("--count=")) {
                // The same random seeds every time, after 42.
                Random random = new Random(1);
                while (seeds.size() < Integer.parseInt(value)) {
                    seeds.add((long) random.nextInt());
                }
            }
        }
        out.mkdirs();
        List<Settlement> found = new ArrayList<>();
        long start = System.nanoTime();
        for (long seed : seeds) {
            Settlement s = IslandSites.forSeed(seed);
            found.add(s);
            if (found.size() <= MAPS) {
                System.out.printf("seed %d: gate %s, yard %s, hoist %s, quay %s, pass %s, %d towers%n", seed, text(s.gate()),
                        text(s.yard()), text(s.hoist()), text(s.quay()), text(s.pass()), s.ropeway().size());
                ImageIO.write(draw(seed, s), "png", new File(out, "seed" + seed + ".png"));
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
        List<Settlement> roped = found.stream().filter(s -> !s.ropeway().isEmpty()).toList();
        if (!roped.isEmpty()) {
            spread("ropeway, blocks", roped, s -> length(s.ropeway().stream().map(Tower::foot).toList()));
            spread("ropeway, pass height", roped, s -> s.pass().y());
            spread("ropeway, towers", roped, s -> s.ropeway().size());
            spread("ropeway, steepest", roped, s -> ropeSteepest(s.ropeway()));
        }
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

    /** The steepest stretch of at least 80 blocks. */
    private static double steepest(List<Spot> way) {
        double worst = 0;
        for (int i = 0; i < way.size(); i++) {
            double run = 0;
            int j = i;
            while (run < 80 && j + 1 < way.size()) {
                run += distance(way.get(j), way.get(++j));
            }
            if (run >= 80) {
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
        line(g, s.road());
        g.setColor(new Color(0xC0202A));
        g.setStroke(new BasicStroke(2));
        line(g, s.ropeway().stream().map(Tower::foot).toList());
        for (Tower t : s.ropeway()) {
            g.fillRect(px(t.foot().x()) - 3, px(t.foot().z()) - 3, 6, 6);
        }
        label(g, "Gate", s.gate());
        label(g, "Yard", s.yard());
        label(g, "Hoist", s.hoist());
        label(g, "Pass", s.pass());
        label(g, "Quay", s.quay());
        g.dispose();
        return image;
    }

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
}
