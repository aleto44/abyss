package com.example.abyss.debug;

import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Cover;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Places;
import com.example.abyss.world.gen.places.Trips;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

/**
 * Pictures of the shelters and abandoned places of some seeds, and how many there are: each from outside, from its door, and from above with
 * everything over one's head taken off. Drawn on the processor from the blocks as the game generates them, so it takes a second a place and needs no
 * window; {@code captureViews} shows how they look in the game. Run it with {@code ./gradlew places}; see {@code docs/engine/checking.md}.
 */
public final class PlaceSheets {

    private static final int WIDE = 480;
    private static final int HIGH = 340;
    private static final int ROWS = 5;
    /** Of how many places in a layer the report says how open they stand. */
    private static final int OPEN = 24;
    /** At how many blocks of each it is looked whether the middle of the abyss sees them. */
    private static final int SHOWN = 120;

    private PlaceSheets() {
    }

    public static void main(String[] args) throws IOException {
        File out = new File("build/places");
        List<Long> seeds = new ArrayList<>(List.of(42L));
        List<String> only = List.of();
        int most = 10;
        boolean pictures = true;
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
                only = List.of(value.toLowerCase(Locale.ROOT).split(","));
            } else if (a.startsWith("--most=")) {
                most = Integer.parseInt(value);
                pictures = most > 0;
            }
        }
        out.mkdirs();
        Map<String, List<Shot>> shots = new TreeMap<>();
        Map<Layer, Met> met = new TreeMap<>();
        for (long seed : seeds) {
            ProceduralGenerator g = new ProceduralGenerator(seed);
            ThreadLocal<ProceduralGenerator> each = ThreadLocal.withInitial(() -> new ProceduralGenerator(seed));
            for (Layer l : Layer.values()) {
                String layer = l.displayName().toLowerCase(Locale.ROOT);
                boolean all = only.isEmpty() || only.stream().anyMatch(layer::contains);
                if (!all && only.stream().anyMatch(PlaceSheets::isLayer)) {
                    continue; // a layer was named, and it isn't this one
                }
                if (only.contains("shelter")) {
                    long start = System.nanoTime();
                    Place p = Places.of(seed).shelter(l, g);
                    if (p != null) {
                        System.out.printf(Locale.ROOT, "seed %d, %s: %s found in %.0f ms%n", seed, l.displayName(), p.name, (System.nanoTime() - start) / 1e6);
                        shots.computeIfAbsent(p.name, k -> new ArrayList<>()).add(new Shot(seed, p));
                    }
                    continue;
                }
                long start = System.nanoTime();
                List<double[]> spots = Places.of(seed).spots(l, g);
                long found = System.nanoTime();
                // Side by side: asking for what is near a spot builds what is there.
                double[] spent = spots.parallelStream().mapToDouble(s -> {
                    ProceduralGenerator own = each.get();
                    long from = System.nanoTime();
                    Places.of(seed).near(own, s[0], s[1], s[2], 1);
                    return (System.nanoTime() - from) / 1e6;
                }).sorted().toArray();
                List<Place> built = Places.of(seed).in(l, g);
                for (Trips.Trip t : Trips.of(seed, l, g)) {
                    met.computeIfAbsent(l, k -> new Met()).add(t, built);
                }
                Map<String, Integer> kinds = new TreeMap<>();
                for (Place p : built) {
                    kinds.merge(p.name, 1, Integer::sum);
                    boolean named = only.stream().anyMatch(p.name.toLowerCase(Locale.ROOT)::contains);
                    boolean kindAsked = only.stream().anyMatch(PlaceSheets::isPlace);
                    if (only.isEmpty() || kindAsked && named && (all || only.stream().noneMatch(PlaceSheets::isLayer)) || !kindAsked && all) {
                        shots.computeIfAbsent(p.name, k -> new ArrayList<>()).add(new Shot(seed, p));
                    }
                }
                List<Shot> some = spread(built.stream().map(p -> new Shot(seed, p)).toList(), OPEN);
                double[] open = some.parallelStream().mapToDouble(s -> Cover.open(s.place, each.get(), 6, 24)).toArray();
                double shown = some.parallelStream().mapToDouble(s -> Cover.shown(s.place, each.get(), SHOWN)).average().orElse(0) / SHOWN;
                if (!spots.isEmpty()) {
                    System.out.printf(Locale.ROOT, "seed %d, %s: %d spots with something, %d built (%.0f ms to find, %.0f ms for the middle one), %.0f %% in the open, %.0f %% at most, %.1f %% in view from the middle %s%n", seed, l.displayName(),
                            spots.size(), built.size(), (found - start) / 1e6, spent[spent.length / 2], 100 * Arrays.stream(open).average().orElse(0),
                            100 * Arrays.stream(open).max().orElse(0), 100 * shown, kinds);
                }
            }
        }
        System.out.printf(Locale.ROOT, "What a delver comes across: within %.0f blocks of a way down through a layer, up to %.0f blocks long%n", Trips.NEAR, Trips.LONGEST);
        met.forEach((l, m) -> System.out.printf(Locale.ROOT, "  %-20s %3d ways, %5.0f blocks each: %4.2f places; none %2.0f %%, one %2.0f %%, two %2.0f %%, three %2.0f %%, more %2.0f %%; the shelter %2.0f %%%n",
                l.displayName(), m.ways, m.length / m.ways, m.places / (double) m.ways, m.share(0), m.share(1), m.share(2), m.share(3), m.share(4), 100.0 * m.shelter / m.ways));
        if (!pictures) {
            return;
        }
        for (Map.Entry<String, List<Shot>> e : shots.entrySet()) {
            if (e.getValue().getFirst().place.kept()) {
                // A shelter gets a sheet to itself.
                for (Shot s : e.getValue()) {
                    File file = new File(out, e.getKey().toLowerCase(Locale.ROOT).replace(' ', '-') + "-" + s.seed + ".png");
                    ImageIO.write(shelter(s), "png", file);
                    System.out.println(file);
                }
                continue;
            }
            List<Shot> some = spread(e.getValue(), most);
            BufferedImage[] rows = new BufferedImage[some.size()];
            IntStream.range(0, rows.length).parallel().forEach(i -> rows[i] = row(some.get(i)));
            for (int from = 0; from < rows.length; from += ROWS) {
                int n = Math.min(ROWS, rows.length - from);
                BufferedImage sheet = new BufferedImage(WIDE * 3, (HIGH + 18) * n, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = sheet.createGraphics();
                for (int i = 0; i < n; i++) {
                    g.drawImage(rows[from + i], 0, i * (HIGH + 18), null);
                }
                g.dispose();
                File file = new File(out, e.getKey().toLowerCase(Locale.ROOT).replace(' ', '-') + "-" + (from / ROWS + 1) + ".png");
                ImageIO.write(sheet, "png", file);
                System.out.println(file);
            }
        }
    }

    /** What lies along the ways through one layer. */
    private static final class Met {
        private int ways;
        private int places;
        private int shelter;
        private double length;
        private final int[] many = new int[5];

        void add(Trips.Trip t, List<Place> built) {
            int n = 0;
            for (Place p : built) {
                if (t.passes(p)) {
                    n += p.kept() ? 0 : 1;
                    shelter += p.kept() ? 1 : 0;
                }
            }
            ways++;
            length += t.length();
            places += n;
            many[Math.min(n, 4)]++;
        }

        double share(int n) {
            return 100.0 * many[n] / ways;
        }
    }

    private static boolean isLayer(String word) {
        for (Layer l : Layer.values()) {
            if (l.displayName().toLowerCase(Locale.ROOT).contains(word)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPlace(String word) {
        return !isLayer(word);
    }

    /** Some of them, from all over the list. */
    private static List<Shot> spread(List<Shot> all, int most) {
        if (all.size() <= most) {
            return all;
        }
        List<Shot> out = new ArrayList<>();
        for (int i = 0; i < most; i++) {
            out.add(all.get((int) ((i + 0.5) * all.size() / most)));
        }
        return out;
    }

    private record Shot(long seed, Place place) {
    }

    // ------------------------------------------------------------------ pictures

    /** A shelter from six sides: from afar, nearer by, before the door, from inside, and cut open at two heights. */
    private static BufferedImage shelter(Shot shot) {
        Place p = shot.place;
        BufferedImage sheet = new BufferedImage(WIDE * 3, 2 * HIGH + 18, BufferedImage.TYPE_INT_RGB);
        int[] b = p.box();
        double[] middle = {(b[0] + b[3] + 1) / 2.0, (b[1] + b[4] + 1) / 2.0, (b[2] + b[5] + 1) / 2.0};
        double size = 0.5 * Math.sqrt(Math.pow(b[3] - b[0], 2) + Math.pow(b[4] - b[1], 2) + Math.pow(b[5] - b[2], 2));
        double floor = p.y;
        double[] in = {middle[0], p.y + 1.6, middle[2]};
        for (Place.Refuge r : p.refuges) {
            // The room is where the first of them is.
            in = new double[]{r.x(), r.y() + 1.7, r.z()};
            floor = r.y();
            break;
        }
        double[] room = in;
        double level = floor;
        IntStream.range(0, 6).parallel().forEach(k -> {
            Blocks blocks = new Blocks(shot.seed, p);
            BufferedImage one = new BufferedImage(WIDE, HIGH, BufferedImage.TYPE_INT_RGB);
            double fx = Math.cos(p.facing);
            double fz = Math.sin(p.facing);
            Place.Moving gate = p.moving.isEmpty() || p.moving.getFirst().what() != Place.Works.WIND_DOOR ? null : p.moving.getFirst();
            if (gate != null && k < 2) {
                // Shut in by rock: straight at its door, from without and from within.
                double way = k == 0 ? 5 : -5;
                draw(one, 0, blocks, new double[]{gate.x() + way * Math.cos(gate.facing()), gate.y(), gate.z() + way * Math.sin(gate.facing())},
                        new double[]{gate.x(), gate.y(), gate.z()}, 75, 1e9);
            } else switch (k) {
                case 0, 1 -> {
                    // From whichever side most of the way there is open.
                    double far = size * (k == 0 ? 1.9 : 1.15);
                    double best = -1;
                    double[] dir = null;
                    double free = 0;
                    for (int t = 0; t < 7; t++) {
                        double turn = (k == 0 ? 1 : -1) * (0.45 + 0.3 * t);
                        double[] way = unit(Math.cos(p.facing + turn), k == 0 ? 0.35 : 0.2, Math.sin(p.facing + turn));
                        double open = blocks.free(middle, way, size * 0.7, far);
                        if (open - 0.4 * t > best) {
                            best = open - 0.4 * t;
                            dir = way;
                            free = open;
                        }
                    }
                    blocks.clear = Math.max(0, free - size * 0.8);
                    draw(one, 0, blocks, new double[]{middle[0] + dir[0] * free, middle[1] + dir[1] * free, middle[2] + dir[2] * free}, middle, 58, 1e9);
                }
                case 2 -> draw(one, 0, blocks, new double[]{p.x + fx * 4, p.y + 1.7, p.z + fz * 4}, new double[]{room[0], p.y + 0.55 * (room[1] - p.y) + 0.8, room[2]}, 82, 1e9);
                case 3 -> draw(one, 0, blocks, new double[]{room[0] + fx * 2.2, room[1] + 0.3, room[2] + fz * 2.2}, new double[]{room[0] - fx * 2, room[1] - 0.6, room[2] - fz * 2}, 95, 1e9);
                default -> {
                    double over = k == 4 ? level + 2.1 : level + 5.6;
                    draw(one, 0, blocks, new double[]{middle[0] + fx * size * 0.6, level + size * 1.35 + 3, middle[2] + fz * size * 0.6}, new double[]{middle[0], level, middle[2]}, 56, over);
                }
            }
            synchronized (sheet) {
                Graphics2D g = sheet.createGraphics();
                g.drawImage(one, k % 3 * WIDE, k / 3 * HIGH, null);
                g.dispose();
            }
        });
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g.drawString(String.format(Locale.ROOT, "seed %d  %s, %s  at %.0f,%.0f,%.0f facing %.2f  holders %d loose %d moving %d  %d blocks, box %d x %d x %d", shot.seed, p.layer.displayName(),
                p.name, p.x, p.y, p.z, p.facing, p.holders.size(), p.loose.size(), p.moving.size(), p.size(), b[3] - b[0] + 1, b[4] - b[1] + 1, b[5] - b[2] + 1), 6, 2 * HIGH + 13);
        g.dispose();
        return sheet;
    }

    private static BufferedImage row(Shot shot) {
        Place p = shot.place;
        Blocks blocks = new Blocks(shot.seed, p);
        BufferedImage row = new BufferedImage(WIDE * 3, HIGH + 18, BufferedImage.TYPE_INT_RGB);
        int[] b = p.box();
        double[] middle = {(b[0] + b[3] + 1) / 2.0, (b[1] + b[4] + 1) / 2.0, (b[2] + b[5] + 1) / 2.0};
        double size = 0.5 * Math.sqrt(Math.pow(b[3] - b[0], 2) + Math.pow(b[4] - b[1], 2) + Math.pow(b[5] - b[2], 2));
        // From outside: as far from its door as one gets and still sees it, out of the mouth of the cave it is in if it is in one.
        double best = -1;
        double[] eye = null;
        double[] from = {p.x, p.y + 1.6, p.z};
        for (double pitch : new double[]{0.4, 0.15, 0.75}) {
            for (int k = 0; k < 24; k++) {
                double yaw = p.facing + 0.3 + (k + 1) / 2 * 0.26 * ((k & 1) == 0 ? 1 : -1);
                double[] dir = {Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch), Math.sin(yaw) * Math.cos(pitch)};
                double free = blocks.free(from, dir, 0.5, Math.min(34, size * 1.4 + 5)) - 0.8;
                double score = free * (1 - 0.02 * k);
                if (score > best) {
                    best = score;
                    eye = new double[]{from[0] + dir[0] * free, from[1] + dir[1] * free, from[2] + dir[2] * free};
                }
            }
        }
        draw(row, 0, blocks, eye, new double[]{0.7 * from[0] + 0.3 * middle[0], 0.7 * from[1] + 0.3 * middle[1], 0.7 * from[2] + 0.3 * middle[2]}, 70, 1e9);
        // From a few steps before the door, at eye height, or as far as there is room.
        double back = Math.max(0.6, blocks.free(new double[]{p.x, p.y + 1.7, p.z}, new double[]{Math.cos(p.facing), 0, Math.sin(p.facing)}, 0.3, 3.7) - 0.4);
        double[] door = {p.x + Math.cos(p.facing) * back, p.y + 1.7, p.z + Math.sin(p.facing) * back};
        double[] in = {p.x - Math.cos(p.facing) * 4, p.y + 1.1, p.z - Math.sin(p.facing) * 4};
        draw(row, 1, blocks, door, in, 80, 1e9);
        // From above, without what is over one's head.
        double[] m = {middle[0], p.y + 0.5, middle[2]};
        double[] over = {m[0] + Math.cos(p.facing) * size * 0.75, p.y + size * 1.5 + 4, m[2] + Math.sin(p.facing) * size * 0.75};
        draw(row, 2, blocks, over, m, 58, p.y + 2.1);
        Graphics2D g = row.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g.drawString(String.format(Locale.ROOT, "seed %d  %s, %s  %s %s old %.2f wreck %.2f  at %.0f,%.0f,%.0f facing %.2f  holders %d dead %d loose %d  %d blocks", shot.seed,
                p.layer.displayName(), p.name, p.story.maker(), p.story.ending(), p.story.old(), p.story.wreck(), p.x, p.y, p.z, p.facing, p.holders.size(), p.dead.size(),
                p.loose.size(), p.size()), 6, HIGH + 13);
        g.dispose();
        return row;
    }

    private static final double[] SUN = unit(0.45, 0.8, 0.32);

    private static double[] unit(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / l, y / l, z / l};
    }

    /** @param above nothing over this height is drawn */
    private static void draw(BufferedImage into, int column, Blocks blocks, double[] eye, double[] at, double degrees, double above) {
        double[] f = unit(at[0] - eye[0], at[1] - eye[1], at[2] - eye[2]);
        double[] r = unit(-f[2], 0, f[0]);
        double[] u = {r[1] * f[2] - r[2] * f[1], r[2] * f[0] - r[0] * f[2], r[0] * f[1] - r[1] * f[0]};
        double t = Math.tan(Math.toRadians(degrees) / 2);
        Hit hit = new Hit();
        Hit other = new Hit();
        for (int py = 0; py < HIGH; py++) {
            for (int px = 0; px < WIDE; px++) {
                double sx = (px + 0.5 - WIDE / 2.0) / (HIGH / 2.0) * t;
                double sy = (HIGH / 2.0 - py - 0.5) / (HIGH / 2.0) * t;
                double[] d = unit(f[0] + r[0] * sx + u[0] * sy, f[1] + r[1] * sx + u[1] * sy, f[2] + r[2] * sx + u[2] * sy);
                double red = 0.62;
                double green = 0.70;
                double blue = 0.78;
                if (blocks.cast(eye, d, 160, above, hit, blocks.clear)) {
                    com.badlogic.gdx.graphics.Color c = VoxelType.byId(hit.type).getBaseColor();
                    double light;
                    if (VoxelType.isGlowing(hit.type)) {
                        light = 1.15;
                    } else {
                        double[] from = {hit.x + hit.nx * 0.02, hit.y + hit.ny * 0.02, hit.z + hit.nz * 0.02};
                        double lit = Math.max(0, hit.nx * SUN[0] + hit.ny * SUN[1] + hit.nz * SUN[2]);
                        if (lit > 0 && blocks.cast(from, SUN, 40, above, other)) {
                            lit = 0;
                        }
                        // How open it is there: a few short looks round.
                        int open = 0;
                        for (int k = 0; k < 6; k++) {
                            double a = k * 1.05 + (px * 7 + py * 13) % 6;
                            double tilt = k % 2 == 0 ? 0.5 : 1.1;
                            double[] n = {hit.nx * tilt, hit.ny * tilt, hit.nz * tilt};
                            double[] s = Math.abs(hit.ny) > 0.5 ? new double[]{Math.cos(a), 0, Math.sin(a)}
                                    : Math.abs(hit.nx) > 0.5 ? new double[]{0, Math.cos(a), Math.sin(a)} : new double[]{Math.cos(a), Math.sin(a), 0};
                            open += blocks.cast(from, unit(n[0] + s[0], n[1] + s[1], n[2] + s[2]), 3.5, above, other) ? 0 : 1;
                        }
                        double side = hit.ny > 0.5 ? 1 : hit.ny < -0.5 ? 0.55 : Math.abs(hit.nx) > 0.5 ? 0.82 : 0.72;
                        light = (0.28 + 0.4 * open / 6.0) * side + 0.62 * lit;
                    }
                    int hash = (int) (Math.floor(hit.x * 4 - hit.nx * 0.1) * 7349 + Math.floor(hit.y * 4 - hit.ny * 0.1) * 9151 + Math.floor(hit.z * 4 - hit.nz * 0.1) * 3571);
                    light *= 0.94 + 0.12 * ((hash * 0x9E3779B9 >>> 24) / 255.0);
                    red = c.r * light;
                    green = c.g * light;
                    blue = c.b * light;
                }
                if (hit.water > 0) {
                    double w = 1 - Math.exp(-hit.water * 0.09) * 0.75;
                    red = red * (1 - w) + 0.13 * w;
                    green = green * (1 - w) + 0.32 * w;
                    blue = blue * (1 - w) + 0.45 * w;
                }
                into.setRGB(column * WIDE + px, py, channel(red) << 16 | channel(green) << 8 | channel(blue));
            }
        }
    }

    private static int channel(double v) {
        return (int) (255 * Math.pow(Math.clamp(v, 0, 1), 0.8));
    }

    private static final class Hit {
        double x;
        double y;
        double z;
        double nx;
        double ny;
        double nz;
        int type;
        /** Blocks of water in between. */
        double water;
    }

    /** The world as it is generated, chunk by chunk as it is looked at. */
    private static final class Blocks {
        private static final int SIZE = VoxelData.SIZE;

        private record Chunk(byte[] blocks, FineBlocks fine) {
        }

        private final ProceduralGenerator generator;
        private final VoxelData data = new VoxelData();
        private final LongMap<Chunk> chunks = new LongMap<>();
        private Chunk last;
        private int lx = Integer.MIN_VALUE;
        private int ly;
        private int lz;

        /** Rays from the eye go through leaves and vines nearer than this. */
        double clear;
        /** What stands in for the dead: small cubes, x, y, z and what each is. */
        private final List<int[]> dead = new ArrayList<>();

        Blocks(long seed, Place p) {
            generator = new ProceduralGenerator(seed);
            for (Place.Dead d : p.dead) {
                double c = Math.cos(d.facing());
                double s = Math.sin(d.facing());
                boolean sat = d.pose() == Place.Pose.SAT;
                // Up from the seat or along from the feet: legs, body, arms, helmet.
                for (int k = 0; k < 7; k++) {
                    for (int side = -1; side <= 1; side++) {
                        boolean leg = k < 3;
                        if (leg && side == 0) {
                            continue;
                        }
                        double along = sat ? leg ? 0.15 + k * 0.25 : -0.1 : 0.8 - k * 0.25;
                        double up = sat ? leg ? 0.1 : 0.1 + (k - 3) * 0.25 : 0.1;
                        double wide = side * 0.22;
                        VoxelType what = k == 6 ? VoxelType.IRON : leg ? VoxelType.BARK : VoxelType.CLOTH;
                        dead.add(new int[]{(int) Math.floor((d.x() + along * c - wide * s) * 4), (int) Math.floor((d.y() + up) * 4), (int) Math.floor((d.z() + along * s + wide * c) * 4),
                                what.ordinal()});
                    }
                }
            }
            for (Place.Loose l : p.loose) {
                dead.add(new int[]{(int) Math.floor(l.x() * 4), (int) Math.floor((l.y() + 0.1) * 4), (int) Math.floor(l.z() * 4), VoxelType.GOLD.ordinal()});
            }
        }

        private void add(int cx, int cy, int cz) {
            byte[] blocks = data.getBlocks();
            for (int[] d : dead) {
                if (d[0] >> 7 != cx || d[1] >> 7 != cy || d[2] >> 7 != cz) {
                    continue;
                }
                int i = (d[1] >> 2 & 31) << 10 | (d[2] >> 2 & 31) << 5 | d[0] >> 2 & 31;
                byte was = blocks[i];
                int slot = was == VoxelType.FINE.id() ? data.fine().find(i) : data.fine().fresh(blocks, i);
                for (int s = 0; s < 64 && was != VoxelType.FINE.id(); s++) {
                    data.fine().set(slot, s, was);
                }
                data.fine().set(slot, (d[1] & 3) << 4 | (d[2] & 3) << 2 | d[0] & 3, (byte) d[3]);
            }
        }

        private Chunk chunk(int cx, int cy, int cz) {
            if (cx == lx && cy == ly && cz == lz) {
                return last;
            }
            long key = (cx & 0xFFFFFL) << 40 | (cy & 0xFFFFFL) << 20 | cz & 0xFFFFFL;
            Chunk c = chunks.get(key);
            if (c == null) {
                generator.generateInto(data, cx, cy, cz);
                add(cx, cy, cz);
                FineBlocks fine = data.fine().finish(data.getBlocks());
                c = new Chunk(data.getBlocks().clone(), fine);
                chunks.put(key, c);
            }
            lx = cx;
            ly = cy;
            lz = cz;
            last = c;
            return c;
        }

        /** How far one gets from {@code from} along {@code dir} past the first {@code skip} blocks before running into something, a little less than that. */
        double free(double[] from, double[] dir, double skip, double most) {
            Hit h = new Hit();
            double[] at = {from[0] + dir[0] * skip, from[1] + dir[1] * skip, from[2] + dir[2] * skip};
            if (cast(at, dir, most - skip, 1e9, h)) {
                double d = Math.sqrt(Math.pow(h.x - from[0], 2) + Math.pow(h.y - from[1], 2) + Math.pow(h.z - from[2], 2));
                return Math.max(skip, d - 0.7);
            }
            return most;
        }

        boolean cast(double[] o, double[] d, double most, double above, Hit out) {
            return cast(o, d, most, above, out, 0);
        }

        private static boolean growth(int id) {
            return id == VoxelType.LEAVES.ordinal() || id == VoxelType.VINE.ordinal() || id == VoxelType.SILK.ordinal();
        }

        /** @param clear leaves and vines nearer than this are looked through */
        boolean cast(double[] o, double[] d, double most, double above, Hit out, double clear) {
            int x = (int) Math.floor(o[0]);
            int y = (int) Math.floor(o[1]);
            int z = (int) Math.floor(o[2]);
            int sx = d[0] > 0 ? 1 : -1;
            int sy = d[1] > 0 ? 1 : -1;
            int sz = d[2] > 0 ? 1 : -1;
            double tx = d[0] == 0 ? 1e18 : (x + (sx > 0 ? 1 : 0) - o[0]) / d[0];
            double ty = d[1] == 0 ? 1e18 : (y + (sy > 0 ? 1 : 0) - o[1]) / d[1];
            double tz = d[2] == 0 ? 1e18 : (z + (sz > 0 ? 1 : 0) - o[2]) / d[2];
            double dx = Math.abs(1 / d[0]);
            double dy = Math.abs(1 / d[1]);
            double dz = Math.abs(1 / d[2]);
            double t = 0;
            int axis = -1;
            out.water = 0;
            while (t < most) {
                double next = Math.min(tx, Math.min(ty, tz));
                if (y <= above) {
                    Chunk c = chunk(x >> 5, y >> 5, z >> 5);
                    int i = (y & 31) << 10 | (z & 31) << 5 | x & 31;
                    int id = c.blocks[i];
                    if (t < clear && growth(id)) {
                        id = 0;
                    }
                    if (id == VoxelType.FINE.ordinal()) {
                        if (t >= clear && inside(c.fine, i, o, d, t, next, x, y, z, axis, above, out)) {
                            return true;
                        }
                    } else if (VoxelType.isWater(id) || id == VoxelType.BRINE.ordinal()) {
                        out.water += next - t;
                    } else if (id != 0 && id != VoxelType.CLOUD.ordinal() && VoxelType.isVisible(id) && t > 0) {
                        hit(o, d, t, axis, sx, sy, sz, id, out);
                        return true;
                    }
                }
                t = next;
                if (tx <= ty && tx <= tz) {
                    x += sx;
                    tx += dx;
                    axis = 0;
                } else if (ty <= tz) {
                    y += sy;
                    ty += dy;
                    axis = 1;
                } else {
                    z += sz;
                    tz += dz;
                    axis = 2;
                }
            }
            return false;
        }

        private static void hit(double[] o, double[] d, double t, int axis, int sx, int sy, int sz, int id, Hit out) {
            out.x = o[0] + d[0] * t;
            out.y = o[1] + d[1] * t;
            out.z = o[2] + d[2] * t;
            out.nx = axis == 0 ? -sx : 0;
            out.ny = axis == 1 ? -sy : 0;
            out.nz = axis == 2 ? -sz : 0;
            out.type = id;
        }

        /** Through one block's small cubes. */
        private static boolean inside(FineBlocks fine, int i, double[] o, double[] d, double from, double to, int bx, int by, int bz, int axis, double above, Hit out) {
            int slot = fine.find(i);
            if (slot < 0) {
                return false;
            }
            double e = from + 1e-7;
            int x = Math.clamp((int) Math.floor((o[0] + d[0] * e - bx) * 4), 0, 3);
            int y = Math.clamp((int) Math.floor((o[1] + d[1] * e - by) * 4), 0, 3);
            int z = Math.clamp((int) Math.floor((o[2] + d[2] * e - bz) * 4), 0, 3);
            int sx = d[0] > 0 ? 1 : -1;
            int sy = d[1] > 0 ? 1 : -1;
            int sz = d[2] > 0 ? 1 : -1;
            double tx = d[0] == 0 ? 1e18 : (bx + (x + (sx > 0 ? 1 : 0)) / 4.0 - o[0]) / d[0];
            double ty = d[1] == 0 ? 1e18 : (by + (y + (sy > 0 ? 1 : 0)) / 4.0 - o[1]) / d[1];
            double tz = d[2] == 0 ? 1e18 : (bz + (z + (sz > 0 ? 1 : 0)) / 4.0 - o[2]) / d[2];
            double t = from;
            while (x >= 0 && y >= 0 && z >= 0 && x < 4 && y < 4 && z < 4) {
                int id = fine.cube(slot, y << 4 | z << 2 | x);
                if (id != 0 && VoxelType.isVisible(id) && !VoxelType.isWater(id) && id != VoxelType.BRINE.ordinal() && id != VoxelType.CLOUD.ordinal() && t > 0 && by + y / 4.0 <= above) {
                    hit(o, d, t, axis, sx, sy, sz, id, out);
                    return true;
                }
                if (tx <= ty && tx <= tz) {
                    t = tx;
                    x += sx;
                    tx += Math.abs(0.25 / d[0]);
                    axis = 0;
                } else if (ty <= tz) {
                    t = ty;
                    y += sy;
                    ty += Math.abs(0.25 / d[1]);
                    axis = 1;
                } else {
                    t = tz;
                    z += sz;
                    tz += Math.abs(0.25 / d[2]);
                    axis = 2;
                }
            }
            return false;
        }
    }
}
