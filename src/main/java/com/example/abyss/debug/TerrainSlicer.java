package com.example.abyss.debug;

import com.badlogic.gdx.graphics.Color;
import com.example.abyss.core.AbyssGame;
import com.example.abyss.world.gen.GenConfigResolver;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.IslandProcessor;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Terrain slices without a window: generates the chunks a plane passes through with the real
 * {@link ProceduralGenerator} (all feature and transition processors) and draws that plane's
 * blocks to a PNG, one colour per block type. Runs on the CPU only, on every core.
 * <p>
 * A {@code map} is a top-down view of the island instead: the top block of every column, shaded by
 * the lie of the land, with contour lines every 100 blocks and the sea darkening with depth.
 * <p>
 * Each slice also gets a section in {@code report.txt} (block mix, open space and pit width per
 * layer band), and a {@code -diff.png} against the previous run of the same slice, which marks
 * blocks that appeared (green), disappeared (red) or changed type (yellow).
 * <p>
 * Run it with {@code ./gradlew slice}; see {@code docs/engine/checking.md} for the options.
 */
public final class TerrainSlicer {

    private static final int CS = VoxelData.SIZE;
    private static final int TYPES = VoxelType.count();

    private static final int AIR_RGB = 0x0E1117;
    private static final int[] RGB = new int[TYPES];

    static {
        for (VoxelType t : VoxelType.values()) {
            Color c = t.getBaseColor();
            if (t == VoxelType.AIR) {
                RGB[t.ordinal()] = AIR_RGB;
                continue;
            }
            // Blend see-through blocks over the air colour, as they'd look against the void.
            float a = Math.max(c.a, 0.6f);
            int r = Math.round((c.r * a + ((AIR_RGB >> 16) & 255) / 255f * (1 - a)) * 255);
            int g = Math.round((c.g * a + ((AIR_RGB >> 8) & 255) / 255f * (1 - a)) * 255);
            int b = Math.round((c.b * a + (AIR_RGB & 255) / 255f * (1 - a)) * 255);
            RGB[t.ordinal()] = (r << 16) | (g << 8) | b;
        }
    }

    enum Axis { X, Z, Y, MAP }

    /**
     * One plane. Columns run along {@code u}: z for an x slice, x for a z or y slice, over
     * [uMin, uMax). Rows run along {@code v}: for a vertical slice y, from vMax-1 at the top down
     * to vMin; for a y slice z, from vMin at the top to vMax-1.
     */
    record Spec(String name, Axis axis, int at, int uMin, int uMax, int vMin, int vMax, int scale, int zoom) {
        boolean vertical() { return axis == Axis.X || axis == Axis.Z; }
        int width() { return uMax - uMin; }
        int height() { return vMax - vMin; }
        int rowOf(int v) { return vertical() ? vMax - 1 - v : v - vMin; }
        int vOfRow(int r) { return vertical() ? vMax - 1 - r : vMin + r; }
        char uName() { return axis == Axis.X ? 'z' : 'x'; }
        char vName() { return vertical() ? 'y' : 'z'; }
    }

    /**
     * Generated plane plus per-row block counts over the full chunk thickness (vertical slices).
     * A map holds one block per picture cell, with each cell's ground height and shading.
     */
    record Plane(byte[] blocks, long[][] rowCounts, int chunks, double seconds, float[] heights, float[] shade) {
        Plane(byte[] blocks, long[][] rowCounts, int chunks, double seconds) {
            this(blocks, rowCounts, chunks, seconds, null, null);
        }
    }

    public static void main(String[] args) throws IOException {
        Map<String, String> opt = new HashMap<>();
        for (String a : args) {
            if (a.startsWith("--")) {
                int eq = a.indexOf('=');
                opt.put(eq < 0 ? a.substring(2) : a.substring(2, eq), eq < 0 ? "" : a.substring(eq + 1));
            }
        }
        File out = new File(opt.getOrDefault("out", "build/slices"));
        out.mkdirs();
        long seed = opt.containsKey("seed") ? Long.parseLong(opt.get("seed")) : AbyssGame.SEED;

        List<Spec> specs = opt.containsKey("axis") ? List.of(customSpec(opt)) : standardSpecs();

        StringWriter reportText = new StringWriter();
        PrintWriter report = new PrintWriter(reportText);
        report.printf("Terrain slices, seed %d%n%n", seed);
        long start = System.nanoTime();
        for (Spec s : specs) {
            Plane p = s.axis() == Axis.MAP ? generateMap(s, seed) : generate(s, seed);
            File blocksFile = new File(out, s.name() + ".blocks");
            byte[] previous = readBlocks(blocksFile, p.blocks().length);
            writeBlocks(blocksFile, p.blocks());

            BufferedImage img = render(s, p, null, seed);
            ImageIO.write(img, "png", new File(out, s.name() + ".png"));

            describe(report, s, p, previous);
            File diffFile = new File(out, s.name() + "-diff.png");
            if (previous != null && !Arrays.equals(previous, p.blocks())) {
                ImageIO.write(render(s, p, previous, seed), "png", diffFile);
            } else {
                diffFile.delete();
            }
            report.println();
            System.out.printf("%s: %s in %.1f s%n", s.name(),
                    s.axis() == Axis.MAP ? p.chunks() + " columns" : p.chunks() + " chunks", p.seconds());
        }
        report.printf("Total %.1f s%n", (System.nanoTime() - start) / 1e9);
        report.flush();
        try (PrintStream ps = new PrintStream(new FileOutputStream(new File(out, "report.txt")), true, StandardCharsets.UTF_8)) {
            ps.print(reportText);
        }
        System.out.println();
        System.out.print(reportText);
        System.out.println("Pictures and report.txt in " + out.getAbsolutePath());
    }

    // ---------------------------------------------------------------- specs

    /**
     * Default run: a map of the island, the island cut along x=0, the pit top to bottom, and a
     * horizontal cut through each layer below the island.
     */
    static List<Spec> standardSpecs() {
        List<Spec> specs = new ArrayList<>();
        specs.add(new Spec("map", Axis.MAP, 0, -4096, 4096, -4096, 4096, 8, 1));
        specs.add(new Spec("x0-island", Axis.X, 0, -6000, 6000, -1560, 900, 6, 1));
        specs.add(new Spec("x0", Axis.X, 0, -1024, 1024, -7104, 576, 4, 1));
        for (Layer l : Layer.values()) {
            if (l.getYStart() > IslandShape.FLOOR_Y) {
                continue;
            }
            int mid = (l.getYStart() + l.getYEnd()) / 2;
            specs.add(new Spec("y" + mid + "-" + l.name().toLowerCase(), Axis.Y, mid, -1024, 1024, -1024, 1024, 4, 1));
        }
        return specs;
    }

    /**
     * {@code --axis=x|z|y|map --at=N [--span=A..B] [--y=TOP..BOTTOM] [--scale=N] [--zoom=N] [--label=NAME]}.
     * span is the horizontal extent (both x and z for a y slice or a map); y is the extent of a
     * vertical slice.
     */
    static Spec customSpec(Map<String, String> opt) {
        Axis axis = Axis.valueOf(opt.get("axis").toUpperCase());
        int at = Integer.parseInt(opt.getOrDefault("at", "0"));
        boolean map = axis == Axis.MAP;
        int[] range = parseRange(opt.getOrDefault("span", map ? "-4096..4096" : "-1024..1024"));
        int scale = Integer.parseInt(opt.getOrDefault("scale", map ? "8" : "1"));
        int zoom = Integer.parseInt(opt.getOrDefault("zoom", "1"));
        int uMin = Math.min(range[0], range[1]), uMax = Math.max(range[0], range[1]);
        int vMin, vMax;
        if (!new Spec("", axis, 0, 0, 0, 0, 0, 1, 1).vertical()) {
            vMin = uMin;
            vMax = uMax;
        } else {
            int[] depth = parseRange(opt.getOrDefault("y", "576..-7104"));
            vMin = Math.min(depth[0], depth[1]);
            vMax = Math.max(depth[0], depth[1]);
        }
        String name = opt.getOrDefault("label",
                map ? "map_" + uMin + "_" + uMax + "_s" + scale
                        : axis.name().toLowerCase() + at + "_" + (axis == Axis.Y ? "" : "y" + vMax + "_" + vMin + "_")
                        + (axis == Axis.X ? "z" : "x") + uMin + "_" + uMax);
        return new Spec(name, axis, at, uMin, uMax, vMin, vMax, Math.max(1, scale), Math.max(1, zoom));
    }

    private static int[] parseRange(String s) {
        String[] parts = s.split("\\.\\.");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Expected a range like -512..512, got " + s);
        }
        return new int[]{Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())};
    }

    // ---------------------------------------------------------------- generation

    static Plane generate(Spec s, long seed) {
        int w = s.width(), h = s.height();
        byte[] blocks = new byte[w * h];
        long[][] rowCounts = s.vertical() ? new long[h][TYPES] : null;
        ThreadLocal<ProceduralGenerator> gens = ThreadLocal.withInitial(() -> new ProceduralGenerator(seed));
        ThreadLocal<VoxelData> bufs = ThreadLocal.withInitial(VoxelData::new);

        int cuMin = Math.floorDiv(s.uMin(), CS), cuMax = Math.floorDiv(s.uMax() - 1, CS);
        int cvMin = Math.floorDiv(s.vMin(), CS), cvMax = Math.floorDiv(s.vMax() - 1, CS);
        int cn = Math.floorDiv(s.at(), CS);
        int ln = Math.floorMod(s.at(), CS);

        long t0 = System.nanoTime();
        IntStream.rangeClosed(cuMin, cuMax).parallel().forEach(cu -> {
            ProceduralGenerator gen = gens.get();
            VoxelData data = bufs.get();
            long[][] local = s.vertical() ? new long[h][TYPES] : null;
            for (int cv = cvMin; cv <= cvMax; cv++) {
                switch (s.axis()) {
                    case X -> gen.generateInto(data, cn, cv, cu);
                    case Z -> gen.generateInto(data, cu, cv, cn);
                    case Y, MAP -> gen.generateInto(data, cu, cn, cv);
                }
                byte[] b = data.getBlocks();
                for (int lv = 0; lv < CS; lv++) {
                    int v = cv * CS + lv;
                    if (v < s.vMin() || v >= s.vMax()) continue;
                    int row = s.rowOf(v);
                    for (int lu = 0; lu < CS; lu++) {
                        int u = cu * CS + lu;
                        if (u < s.uMin() || u >= s.uMax()) continue;
                        int col = u - s.uMin();
                        blocks[row * w + col] = switch (s.axis()) {
                            case X -> b[(lv << 10) | (lu << 5) | ln];
                            case Z -> b[(lv << 10) | (ln << 5) | lu];
                            case Y, MAP -> b[(ln << 10) | (lv << 5) | lu];
                        };
                        if (local != null) {
                            for (int t = 0; t < CS; t++) {
                                int id = s.axis() == Axis.X ? b[(lv << 10) | (lu << 5) | t] : b[(lv << 10) | (t << 5) | lu];
                                local[row][id & 0xFF]++;
                            }
                        }
                    }
                }
            }
            if (local != null) {
                synchronized (rowCounts) {
                    for (int r = 0; r < h; r++) {
                        for (int t = 0; t < TYPES; t++) rowCounts[r][t] += local[r][t];
                    }
                }
            }
        });
        int chunks = (cuMax - cuMin + 1) * (cvMax - cvMin + 1);
        return new Plane(blocks, rowCounts, chunks, (System.nanoTime() - t0) / 1e9);
    }

    // ---------------------------------------------------------------- map

    /** The top block of each map cell's centre column, straight from the island. */
    static Plane generateMap(Spec s, long seed) {
        int sc = s.scale();
        int cw = (s.width() + sc - 1) / sc, ch = (s.height() + sc - 1) / sc;
        byte[] blocks = new byte[cw * ch];
        float[] heights = new float[cw * ch];
        ThreadLocal<IslandProcessor> islands = ThreadLocal.withInitial(() -> new IslandProcessor(seed));
        long t0 = System.nanoTime();
        IntStream.range(0, ch).parallel().forEach(r -> {
            IslandProcessor island = islands.get();
            int z = s.vMin() + r * sc + sc / 2;
            for (int c = 0; c < cw; c++) {
                int x = s.uMin() + c * sc + sc / 2;
                IslandProcessor.Column col = island.column(x, z, sc);
                int top = (int) Math.floor(col.height());
                VoxelType t = top < IslandShape.SEA_LEVEL ? VoxelType.SEA : island.typeAt(col, top, sc);
                blocks[r * cw + c] = t.id();
                heights[r * cw + c] = col.height();
            }
        });
        float[] shade = new float[cw * ch];
        // Light from the north-west and above.
        float lx = -0.5f, ly = 0.75f, lz = -0.45f;
        float ll = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
        lx /= ll; ly /= ll; lz /= ll;
        for (int r = 0; r < ch; r++) {
            for (int c = 0; c < cw; c++) {
                int i = r * cw + c;
                float hc = heights[i];
                if (blocks[i] == VoxelType.SEA.id()) {
                    shade[i] = 1f - 0.6f * Math.min(1f, -hc / 170f);
                    continue;
                }
                if (blocks[i] == VoxelType.AIR.id()) {
                    shade[i] = 0f;
                    continue;
                }
                float gx = (heights[r * cw + Math.min(cw - 1, c + 1)] - heights[r * cw + Math.max(0, c - 1)]) / (2f * sc);
                float gz = (heights[Math.min(ch - 1, r + 1) * cw + c] - heights[Math.max(0, r - 1) * cw + c]) / (2f * sc);
                float nl = (float) Math.sqrt(gx * gx + 1 + gz * gz);
                float dot = (-gx * lx + ly - gz * lz) / nl;
                float k = Math.max(0.45f, Math.min(1.35f, 1f + 1.4f * (dot - ly)));
                boolean contour = c + 1 < cw && r + 1 < ch && hc > 0
                        && (Math.floorDiv((int) hc, 100) != Math.floorDiv((int) heights[i + 1], 100)
                        || Math.floorDiv((int) hc, 100) != Math.floorDiv((int) heights[i + cw], 100));
                shade[i] = contour ? k * 0.72f : k;
            }
        }
        return new Plane(blocks, null, cw * ch, (System.nanoTime() - t0) / 1e9, heights, shade);
    }

    static void describeMap(PrintWriter rep, Spec s, Plane p, byte[] previous) {
        int sc = s.scale();
        int cw = (s.width() + sc - 1) / sc, ch = (s.height() + sc - 1) / sc;
        byte[] b = p.blocks();
        float[] h = p.heights();
        rep.printf("[%s] map, x %d..%d, z %d..%d, %d blocks/px: %d columns in %.1f s%n",
                s.name(), s.uMin(), s.uMax(), s.vMin(), s.vMax(), sc, p.chunks(), p.seconds());
        if (previous == null) {
            rep.println("  no previous run of this map to compare with");
        } else {
            int changed = 0;
            for (int i = 0; i < b.length; i++) if (previous[i] != b[i]) changed++;
            rep.printf("  since last run: %s%n", changed == 0 ? "no change"
                    : String.format("%,d of %,d cells have a different top block (%.1f%%)", changed, b.length, 100.0 * changed / b.length));
        }
        long land = 0;
        int best = 0;
        long[] counts = new long[TYPES];
        for (int i = 0; i < b.length; i++) {
            counts[b[i] & 0xFF]++;
            if (h[i] >= IslandShape.SEA_LEVEL) land++;
            if (h[i] > h[best]) best = i;
        }
        rep.printf("  land %.1f km2; highest point %.0f at x %d, z %d%n", land * sc * (double) sc / 1e6, h[best],
                s.uMin() + (best % cw) * sc, s.vMin() + (best / cw) * sc);
        long ground = b.length - counts[VoxelType.SEA.ordinal()] - counts[VoxelType.AIR.ordinal()];
        rep.printf("  top blocks on land: %s%n", topSolids(counts, ground));
        // Along 32 directions from the centre: pit edge, ring height, crest, coast.
        int dirs = 32;
        float[] pit = new float[dirs], ring = new float[dirs], crest = new float[dirs], crestR = new float[dirs], coast = new float[dirs];
        int cx = -s.uMin() / sc, cz = -s.vMin() / sc;
        for (int d = 0; d < dirs; d++) {
            double ang = 2 * Math.PI * d / dirs;
            pit[d] = Float.NaN; coast[d] = Float.NaN;
            float ringSum = 0; int ringN = 0;
            for (int step = 0; ; step++) {
                int c = cx + (int) Math.round(Math.cos(ang) * step), r = cz + (int) Math.round(Math.sin(ang) * step);
                if (c < 0 || c >= cw || r < 0 || r >= ch) break;
                int i = r * cw + c;
                float dist = step * sc;
                if (Float.isNaN(pit[d]) && b[i] != VoxelType.AIR.id()) pit[d] = dist;
                if (!Float.isNaN(pit[d]) && dist < pit[d] + 300) { ringSum += h[i]; ringN++; }
                if (dist > 600 && dist < 2000 && h[i] > crest[d]) { crest[d] = h[i]; crestR[d] = dist; }
                if (dist > IslandShape.DRY_RADIUS && Float.isNaN(coast[d]) && h[i] < IslandShape.SEA_LEVEL) coast[d] = dist;
            }
            ring[d] = ringN == 0 ? Float.NaN : ringSum / ringN;
        }
        rep.printf("  pit edge from centre: %s%n", spread(pit));
        rep.printf("  ring height (first 300 blocks out from the pit): %s%n", spread(ring));
        rep.printf("  crest height: %s, at %s from centre%n", spread(crest), spread(crestR));
        rep.printf("  coast from centre: %s%n", spread(coast));
    }

    private static String spread(float[] v) {
        float[] a = v.clone();
        Arrays.sort(a);
        int n = 0;
        while (n < a.length && !Float.isNaN(a[n])) n++;
        if (n == 0) return "none found";
        return String.format("min %.0f, median %.0f, max %.0f%s", a[0], a[n / 2], a[n - 1], n < a.length ? " (" + (a.length - n) + " directions missing)" : "");
    }

    // ---------------------------------------------------------------- report

    /** A run of rows that share a layer, or a transition zone between two layers. */
    record Band(String label, int top, int bottom, int rowStart, int rowEnd) { }

    static List<Band> bands(Spec s) {
        List<Band> out = new ArrayList<>();
        String cur = null;
        int start = 0;
        for (int r = 0; r <= s.height(); r++) {
            String label = r == s.height() ? null : bandLabel(s.vOfRow(r));
            if (r == s.height() || !label.equals(cur)) {
                if (cur != null) out.add(new Band(cur, s.vOfRow(start), s.vOfRow(r - 1), start, r));
                cur = label;
                start = r;
            }
        }
        return out;
    }

    static String bandLabel(int y) {
        Layer.TransitionInfo ti = Layer.getTransition(y);
        if (ti != null) return ti.upper().name() + " > " + ti.lower().name();
        return Layer.forY(y).name();
    }

    static void describe(PrintWriter rep, Spec s, Plane p, byte[] previous) {
        if (s.axis() == Axis.MAP) {
            describeMap(rep, s, p, previous);
            return;
        }
        int w = s.width(), h = s.height();
        byte[] b = p.blocks();
        rep.printf("[%s] %s=%d, %c %d..%d, %c %d..%d, %d block(s)/px x%d: %d chunks in %.1f s%n",
                s.name(), s.axis().name().toLowerCase(), s.at(), s.uName(), s.uMin(), s.uMax(),
                s.vName(), s.vertical() ? s.vMax() : s.vMin(), s.vertical() ? s.vMin() : s.vMax(),
                s.scale(), s.zoom(), p.chunks(), p.seconds());

        int[] diffCodes = previous == null ? null : diffCodes(previous, b);
        if (previous == null) {
            rep.println("  no previous run of this slice to compare with");
        } else {
            long[] n = new long[4];
            for (int c : diffCodes) n[c]++;
            long changed = n[1] + n[2] + n[3];
            rep.printf("  since last run: %s%n", changed == 0 ? "no change"
                    : String.format("%,d blocks changed (%.2f%%): %,d appeared, %,d disappeared, %,d changed type",
                    changed, 100.0 * changed / b.length, n[1], n[2], n[3]));
        }

        if (s.vertical()) {
            rep.println("  band                                y range         open%  water%  pit width at u=0 (median, min..max)  blocked  top solids (% of solid)" + (diffCodes != null ? "  changed" : ""));
            for (Band band : bands(s)) {
                long[] counts = new long[TYPES];
                for (int r = band.rowStart(); r < band.rowEnd(); r++) {
                    for (int t = 0; t < TYPES; t++) counts[t] += p.rowCounts()[r][t];
                }
                long total = Arrays.stream(counts).sum();
                long open = 0, solid = 0;
                for (int t = 0; t < TYPES; t++) {
                    if (VoxelType.isSolid(t)) solid += counts[t]; else open += counts[t];
                }
                // Pit width: the open run through u=0 in each row of the plane.
                List<Integer> widths = new ArrayList<>();
                int blocked = 0;
                boolean clipped = false;
                int c0 = -s.uMin();
                if (c0 >= 0 && c0 < w) {
                    for (int r = band.rowStart(); r < band.rowEnd(); r++) {
                        if (VoxelType.isSolid(b[r * w + c0])) {
                            blocked++;
                            continue;
                        }
                        int lo = c0, hi = c0;
                        while (lo > 0 && !VoxelType.isSolid(b[r * w + lo - 1])) lo--;
                        while (hi < w - 1 && !VoxelType.isSolid(b[r * w + hi + 1])) hi++;
                        if (lo == 0 || hi == w - 1) clipped = true;
                        widths.add(hi - lo + 1);
                    }
                }
                String width;
                if (widths.isEmpty()) {
                    width = c0 >= 0 && c0 < w ? "closed" : "u=0 not in slice";
                } else {
                    widths.sort(null);
                    width = String.format("%d, %d..%d%s", widths.get(widths.size() / 2), widths.getFirst(),
                            widths.getLast(), clipped ? " (hits slice edge)" : "");
                }
                int rows = band.rowEnd() - band.rowStart();
                String changed = "";
                if (diffCodes != null) {
                    long n = 0;
                    for (int i = band.rowStart() * w; i < band.rowEnd() * w; i++) if (diffCodes[i] != 0) n++;
                    changed = n == 0 ? "  -" : String.format("  %,d", n);
                }
                rep.printf("  %-35s %5d..%-6d %6.1f %6.1f   %-36s %5.0f%%   %s%s%n",
                        band.label(), band.top(), band.bottom(),
                        100.0 * open / total, 100.0 * counts[VoxelType.WATER.ordinal()] / total,
                        width, 100.0 * blocked / rows, topSolids(counts, solid), changed);
            }
        } else {
            long[] counts = new long[TYPES];
            for (byte id : b) counts[id & 0xFF]++;
            long solid = 0;
            for (int t = 0; t < TYPES; t++) if (VoxelType.isSolid(t)) solid += counts[t];
            rep.printf("  band %s, open %.1f%%, water %.1f%%, solids: %s%n", bandLabel(s.at()),
                    100.0 * (b.length - solid) / b.length, 100.0 * counts[VoxelType.WATER.ordinal()] / b.length,
                    topSolids(counts, solid));
            float nominal = GenConfigResolver.DEFAULT.resolve(s.at(), Layer.forY(s.at())).shaftDiameter() / 2f;
            int cx = -s.uMin(), cz = -s.vMin();
            if (cx < 0 || cx >= w || cz < 0 || cz >= h) {
                rep.printf("  pit centre not in slice; configured radius %.0f%n", nominal);
            } else if (VoxelType.isSolid(b[cz * w + cx])) {
                rep.printf("  pit centre (0,0) is solid; configured radius %.0f%n", nominal);
            } else {
                int dirs = 32;
                int[] radii = new int[dirs];
                boolean clipped = false;
                for (int d = 0; d < dirs; d++) {
                    double ang = 2 * Math.PI * d / dirs;
                    int r = 0;
                    while (true) {
                        int x = cx + (int) Math.round(Math.cos(ang) * (r + 1));
                        int z = cz + (int) Math.round(Math.sin(ang) * (r + 1));
                        if (x < 0 || x >= w || z < 0 || z >= h) { clipped = true; break; }
                        if (VoxelType.isSolid(b[z * w + x])) break;
                        r++;
                    }
                    radii[d] = r;
                }
                Arrays.sort(radii);
                rep.printf("  open distance from (0,0) over %d directions: min %d, median %d, max %d%s; configured radius %.0f%n",
                        dirs, radii[0], radii[dirs / 2], radii[dirs - 1], clipped ? " (hits slice edge)" : "", nominal);
            }
        }
    }

    private static String topSolids(long[] counts, long solid) {
        if (solid == 0) return "none";
        Integer[] order = new Integer[TYPES];
        for (int i = 0; i < TYPES; i++) order[i] = i;
        Arrays.sort(order, (a, c) -> Long.compare(counts[c], counts[a]));
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (int t : order) {
            if (!VoxelType.isSolid(t) || counts[t] == 0) continue;
            double pct = 100.0 * counts[t] / solid;
            if (shown >= 4 || (shown > 0 && pct < 0.5)) break;
            if (shown++ > 0) sb.append(", ");
            sb.append(VoxelType.byId(t).name().toLowerCase()).append(' ').append(String.format("%.0f", pct));
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------- diff

    /** 0 same, 1 appeared (open to solid), 2 disappeared (solid to open), 3 other change. */
    static int[] diffCodes(byte[] before, byte[] after) {
        int[] codes = new int[after.length];
        for (int i = 0; i < after.length; i++) {
            if (before[i] == after[i]) continue;
            boolean was = VoxelType.isSolid(before[i]), now = VoxelType.isSolid(after[i]);
            codes[i] = !was && now ? 1 : was && !now ? 2 : 3;
        }
        return codes;
    }

    private static byte[] readBlocks(File f, int length) {
        if (!f.isFile()) return null;
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new FileInputStream(f)))) {
            if (in.readInt() != length) return null;
            byte[] b = new byte[length];
            in.readFully(b);
            return b;
        } catch (IOException e) {
            return null;
        }
    }

    private static void writeBlocks(File f, byte[] b) throws IOException {
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(new FileOutputStream(f)))) {
            out.writeInt(b.length);
            out.write(b);
        }
    }

    // ---------------------------------------------------------------- drawing

    private static final int LEFT = 200, TOP = 34, RIGHT = 170, BOTTOM = 40;

    /** Draws the slice; with {@code previous}, draws the changes over a dimmed grey copy instead. */
    static BufferedImage render(Spec s, Plane plane, byte[] previous, long seed) {
        byte[] blocks = plane.blocks();
        int w = s.width(), h = s.height(), sc = s.scale(), zm = s.zoom();
        int cw = (w + sc - 1) / sc, ch = (h + sc - 1) / sc;
        boolean map = s.axis() == Axis.MAP;
        int[] cells, types;
        if (map) {
            types = new int[blocks.length];
            for (int i = 0; i < blocks.length; i++) types[i] = blocks[i] & 0xFF;
            cells = previous == null ? types : diffCodes(previous, blocks);
        } else {
            cells = previous == null ? downsampleTypes(blocks, w, h, sc) : downsampleDiff(diffCodes(previous, blocks), w, h, sc);
            types = previous == null ? cells : downsampleTypes(blocks, w, h, sc);
        }

        int iw = LEFT + cw * zm + RIGHT, ih = TOP + ch * zm + BOTTOM;
        BufferedImage img = new BufferedImage(iw, ih, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new java.awt.Color(0x1B1F27));
        g.fillRect(0, 0, iw, ih);

        for (int r = 0; r < ch; r++) {
            for (int c = 0; c < cw; c++) {
                int t = types[r * cw + c];
                int rgb;
                if (previous != null) {
                    int code = cells[r * cw + c];
                    rgb = code == 1 ? 0x30E050 : code == 2 ? 0xFF3030 : code == 3 ? 0xFFD020 : dimGrey(RGB[t]);
                } else if (map) {
                    rgb = RGB[t];
                    float k = plane.shade()[r * cw + c];
                    rgb = scaleRgb(rgb, k);
                } else {
                    rgb = RGB[t];
                    if (s.vertical() && VoxelType.isSolid(t)) {
                        // Light floors and shade ceilings so overhangs read at a glance.
                        if (r > 0 && !VoxelType.isSolid(types[(r - 1) * cw + c])) rgb = mix(rgb, 0xFFFFFF, 0.25f);
                        else if (r < ch - 1 && !VoxelType.isSolid(types[(r + 1) * cw + c])) rgb = mix(rgb, 0x000000, 0.35f);
                    }
                }
                if (zm == 1) {
                    img.setRGB(LEFT + c, TOP + r, rgb);
                } else {
                    g.setColor(new java.awt.Color(rgb));
                    g.fillRect(LEFT + c * zm, TOP + r * zm, zm, zm);
                }
            }
        }

        double pxPerBlock = (double) zm / sc;
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));

        // Chunk grid when blocks are big enough to see seams.
        if (pxPerBlock >= 3) {
            g.setColor(new java.awt.Color(255, 255, 255, 40));
            for (int u = Math.floorDiv(s.uMin(), CS) * CS + CS; u < s.uMax(); u += CS) {
                int x = LEFT + (int) Math.round((u - s.uMin()) * pxPerBlock);
                g.drawLine(x, TOP, x, TOP + ch * zm - 1);
            }
            for (int v = Math.floorDiv(s.vMin(), CS) * CS + CS; v < s.vMax(); v += CS) {
                int y = TOP + (int) Math.round((s.vertical() ? s.vMax() - v : v - s.vMin()) * pxPerBlock);
                g.drawLine(LEFT, y, LEFT + cw * zm - 1, y);
            }
        }

        int imgW = cw * zm, imgH = ch * zm;
        g.setColor(new java.awt.Color(0xC8CCD4));
        String title = String.format("%s=%d   %c %d..%d   %c %d..%d   %s   seed %d%s",
                s.axis().name().toLowerCase(), s.at(), s.uName(), s.uMin(), s.uMax(), s.vName(),
                s.vertical() ? s.vMax() : s.vMin(), s.vertical() ? s.vMin() : s.vMax(),
                sc > 1 ? sc + " blocks/px" : zm > 1 ? zm + " px/block" : "1 px/block", seed,
                previous != null ? "   CHANGES: green appeared, red gone, yellow other type" : "");
        g.drawString(title, LEFT, 20);

        // Horizontal axis ticks.
        int uStep = niceStep(pxPerBlock, 70);
        for (int u = Math.floorDiv(s.uMin(), uStep) * uStep; u <= s.uMax(); u += uStep) {
            if (u < s.uMin()) continue;
            int x = LEFT + (int) Math.round((u - s.uMin()) * pxPerBlock);
            g.drawLine(x, TOP + imgH, x, TOP + imgH + 5);
            String lab = String.valueOf(u);
            g.drawString(lab, x - g.getFontMetrics().stringWidth(lab) / 2, TOP + imgH + 19);
        }
        g.drawString(String.valueOf(s.uName()), LEFT + imgW + 8, TOP + imgH + 19);

        // Vertical axis ticks.
        int vStep = niceStep(pxPerBlock, 40);
        for (int v = Math.floorDiv(s.vMin(), vStep) * vStep; v <= s.vMax(); v += vStep) {
            if (v < s.vMin()) continue;
            int y = TOP + (int) Math.round((s.vertical() ? s.vMax() - v : v - s.vMin()) * pxPerBlock);
            g.drawLine(LEFT - 5, y, LEFT - 1, y);
            String lab = String.valueOf(v);
            g.drawString(lab, LEFT - 8 - g.getFontMetrics().stringWidth(lab), y + 4);
        }
        g.drawString(String.valueOf(s.vName()), LEFT - 20, TOP - 6);

        if (s.vertical()) {
            drawLayers(g, s, pxPerBlock, imgW);
        } else if (map) {
            g.setColor(new java.awt.Color(0xC8CCD4));
            int ty = TOP + 20;
            for (String line : new String[]{"top block of each column", "lit from the north-west", "contours every 100", "black: the pit"}) {
                g.drawString(line, 8, ty);
                ty += 16;
            }
        } else {
            // Configured shaft radius at this depth, centred on (0,0).
            float radius = GenConfigResolver.DEFAULT.resolve(s.at(), Layer.forY(s.at())).shaftDiameter() / 2f;
            int cx = LEFT + (int) Math.round(-s.uMin() * pxPerBlock), cz = TOP + (int) Math.round(-s.vMin() * pxPerBlock);
            int rp = (int) Math.round(radius * pxPerBlock);
            g.setClip(LEFT, TOP, imgW, imgH);
            g.setColor(new java.awt.Color(255, 211, 107, 220));
            g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{6, 6}, 0));
            g.drawOval(cx - rp, cz - rp, rp * 2, rp * 2);
            g.drawLine(cx - 6, cz, cx + 6, cz);
            g.drawLine(cx, cz - 6, cx, cz + 6);
            g.setClip(null);
            g.setStroke(new BasicStroke());
            g.setColor(new java.awt.Color(0xC8CCD4));
            int ty = TOP + 20;
            for (String line : new String[]{bandLabel(s.at()), "dashed: configured", String.format("shaft radius %.0f", radius)}) {
                g.drawString(line, 8, ty);
                ty += 16;
            }
        }

        drawLegend(g, s, blocks, previous != null, LEFT + imgW + 14);
        g.dispose();
        return img;
    }

    private static void drawLayers(Graphics2D g, Spec s, double pxPerBlock, int imgW) {
        Layer[] layers = Layer.values();
        int half = Layer.TRANSITION_SIZE / 2;
        java.awt.Stroke dashed = new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{8, 6}, 0);
        for (int i = 0; i < layers.length; i++) {
            Layer l = layers[i];
            // Transition zone below this layer, as an amber bar beside the picture.
            if (i < layers.length - 1) {
                int yb = l.getYEnd();
                int top = yToPx(s, yb + half, pxPerBlock), bottom = yToPx(s, yb - half, pxPerBlock);
                if (bottom > TOP && top < TOP + (int) Math.round(s.height() * pxPerBlock)) {
                    g.setColor(new java.awt.Color(0xD89A2B));
                    g.fillRect(LEFT - 4, Math.max(TOP, top), 3, Math.max(1, bottom - Math.max(TOP, top)));
                    int by = yToPx(s, yb, pxPerBlock);
                    g.setColor(new java.awt.Color(255, 255, 255, 90));
                    g.setStroke(dashed);
                    g.drawLine(LEFT, by, LEFT + imgW, by);
                    g.setStroke(new BasicStroke());
                }
            }
            int a = Math.min(l.getYStart(), s.vMax()), b = Math.max(l.getYEnd(), s.vMin());
            if (a <= b) continue;
            int mid = yToPx(s, (a + b) / 2, pxPerBlock);
            g.setColor(new java.awt.Color(0xE8EAF0));
            g.drawString(l.name(), 8, mid);
            g.setColor(new java.awt.Color(0x8A909C));
            g.drawString(l.getYStart() + ".." + l.getYEnd(), 8, mid + 15);
        }
    }

    private static int yToPx(Spec s, int y, double pxPerBlock) {
        return TOP + (int) Math.round((s.vMax() - y) * pxPerBlock);
    }

    private static void drawLegend(Graphics2D g, Spec s, byte[] blocks, boolean diff, int x) {
        long[] counts = new long[TYPES];
        for (byte id : blocks) counts[id & 0xFF]++;
        int y = TOP + 12;
        if (diff) {
            int[][] keys = {{0x30E050}, {0xFF3030}, {0xFFD020}};
            String[] names = {"appeared", "disappeared", "other type"};
            for (int i = 0; i < 3; i++) {
                g.setColor(new java.awt.Color(keys[i][0]));
                g.fillRect(x, y - 10, 12, 12);
                g.setColor(new java.awt.Color(0xC8CCD4));
                g.drawString(names[i], x + 18, y);
                y += 18;
            }
            return;
        }
        for (int t = 0; t < TYPES; t++) {
            if (counts[t] == 0) continue;
            g.setColor(new java.awt.Color(RGB[t]));
            g.fillRect(x, y - 10, 12, 12);
            g.setColor(new java.awt.Color(0x5A606C));
            g.drawRect(x, y - 10, 12, 12);
            g.setColor(new java.awt.Color(0xC8CCD4));
            g.drawString(String.format("%s %.1f%%", VoxelType.byId(t).name().toLowerCase(), 100.0 * counts[t] / blocks.length), x + 18, y);
            y += 18;
        }
    }

    /** Most common type in each scale×scale cell; a tie goes to the solid type. */
    static int[] downsampleTypes(byte[] b, int w, int h, int sc) {
        int cw = (w + sc - 1) / sc, ch = (h + sc - 1) / sc;
        int[] out = new int[cw * ch];
        int[] n = new int[TYPES];
        for (int r = 0; r < ch; r++) {
            for (int c = 0; c < cw; c++) {
                Arrays.fill(n, 0);
                for (int y = r * sc; y < Math.min(h, (r + 1) * sc); y++) {
                    for (int x = c * sc; x < Math.min(w, (c + 1) * sc); x++) n[b[y * w + x] & 0xFF]++;
                }
                int best = 0;
                for (int t = 1; t < TYPES; t++) {
                    if (n[t] > n[best] || (n[t] == n[best] && n[t] > 0 && VoxelType.isSolid(t))) best = t;
                }
                out[r * cw + c] = best;
            }
        }
        return out;
    }

    /** Any change in a cell marks it, with the most common kind of change. */
    static int[] downsampleDiff(int[] codes, int w, int h, int sc) {
        int cw = (w + sc - 1) / sc, ch = (h + sc - 1) / sc;
        int[] out = new int[cw * ch];
        int[] n = new int[4];
        for (int r = 0; r < ch; r++) {
            for (int c = 0; c < cw; c++) {
                Arrays.fill(n, 0);
                for (int y = r * sc; y < Math.min(h, (r + 1) * sc); y++) {
                    for (int x = c * sc; x < Math.min(w, (c + 1) * sc); x++) n[codes[y * w + x]]++;
                }
                int best = 0;
                for (int k = 1; k < 4; k++) if (n[k] > 0 && (best == 0 || n[k] > n[best])) best = k;
                out[r * cw + c] = best;
            }
        }
        return out;
    }

    /** Smallest round step that leaves at least {@code minPx} pixels between ticks. */
    private static int niceStep(double pxPerBlock, int minPx) {
        for (int step : new int[]{8, 16, 32, 64, 100, 128, 250, 500, 1000, 2000}) {
            if (step * pxPerBlock >= minPx) return step;
        }
        return 5000;
    }

    private static int mix(int rgb, int other, float t) {
        int r = Math.round(((rgb >> 16) & 255) * (1 - t) + ((other >> 16) & 255) * t);
        int g = Math.round(((rgb >> 8) & 255) * (1 - t) + ((other >> 8) & 255) * t);
        int b = Math.round((rgb & 255) * (1 - t) + (other & 255) * t);
        return (r << 16) | (g << 8) | b;
    }

    private static int scaleRgb(int rgb, float k) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 255) * k));
        int g = Math.min(255, Math.round(((rgb >> 8) & 255) * k));
        int b = Math.min(255, Math.round((rgb & 255) * k));
        return (r << 16) | (g << 8) | b;
    }

    private static int dimGrey(int rgb) {
        int lum = (int) (0.3 * ((rgb >> 16) & 255) + 0.59 * ((rgb >> 8) & 255) + 0.11 * (rgb & 255));
        int v = 20 + lum * 2 / 5;
        return (v << 16) | (v << 8) | v;
    }
}
