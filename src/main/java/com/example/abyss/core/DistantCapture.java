package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.example.abyss.WorldConstants;
import com.example.abyss.debug.DistantAudit;
import com.example.abyss.entity.Player;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelType;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Compares pictures of the same places in blocks and in distant terrain, to find what looks
 * different and not only what is missing: thickness, colour, light, texture.
 * <p>
 * At each spot of {@link DistantAudit#pictured} it draws one view twice from the same place, about {@value #AWAY}
 * blocks off: with the normal render distance, so the spot is blocks, and with the smallest, so it is
 * distant terrain. Distant terrain really begins {@value #SHRINK} times as far off as that, where everything
 * is that many times as small, so both pictures are shrunk that much before they are compared: what differs
 * then is what a player sees change on the way there. Everything nearer or further is the same in both.
 * <p>
 * A picture is compared in tiles of {@value #TILE}² shrunk pixels, by mean colour and by contrast (a web
 * that turned into a lattice of beams, a mottled wall that turned flat).
 */
final class DistantCapture {

    /** Render distance in chunks that puts distant terrain right behind the nearest blocks. */
    static final int NEAREST = 3;
    static final int AWAY = 160;
    /** Nearer than that where there isn't the room. */
    private static final int[] DISTANCES = {AWAY, 130, 105};
    static final int SHRINK = 3;
    private static final int TILE = 12;
    /** How far a tile's mean or contrast, 0..255, may be off, and the share of tiles that may be. */
    private static final float TILE_OFF = 22f;
    private static final float TILES_OFF = 0.10f;
    /**
     * Places known to differ more, and how much. On the first's rough cliff, steps twice as tall catch the light
     * differently. In the other, glowing cracks a block or two wide fall a little differently on black rock.
     */
    private static final Map<String, Float> KNOWN = Map.of(
            "the-edge-1", 0.13f,
            // The slope, the stream and, by the lighthouse, the cliff and the beach: the buildings match.
            "farm", 0.13f,
            "lighthouse", 0.35f,
            "on-arches", 0.12f,
            // The sunlit cliff behind it, as at the edge.
            "path-bridge", 0.15f,
            "the-source-1", 0.15f);

    private record View(String name, float x, float y, float z, float yaw, float pitch) {
    }

    private final Path outDir;
    private final List<String> only;
    private final List<View> views = new ArrayList<>();
    private final List<String[]> report = new ArrayList<>();
    private int index;
    private boolean distant;
    private int stableFrames;
    private float elapsed;
    private Pixmap blocks;
    private boolean failed;

    DistantCapture(Path outDir, List<String> only) {
        this.outDir = outDir;
        this.only = only;
    }

    /** Works out where to look from; needs the generator, so once the game has started. */
    void begin(long seed) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        for (DistantAudit.Spot spot : DistantAudit.pictured(seed)) {
            if (only == null || only.stream().anyMatch(word -> spot.name().contains(word.replace('-', ' ')))) {
                View view = lookAt(generator, spot);
                if (view == null) {
                    System.out.println("[distant] " + spot.name() + ": nowhere open to look from, left out");
                } else {
                    views.add(view);
                }
            }
        }
        if (views.isEmpty()) {
            throw new IllegalArgumentException("No spot's name contains any of " + only);
        }
    }

    /**
     * The place about {@link #AWAY} blocks from a spot from which most of a cone of rays towards it ends on something
     * past the nearest blocks and within reach of the normal ones; null if none is in the open.
     */
    private static View lookAt(ProceduralGenerator generator, DistantAudit.Spot spot) {
        int stride = 8;
        int reach = 34 * stride * 3 / 2; // three chunks of samples across
        byte[][] grids = new byte[27][34 * 34 * 34];
        int size = 32 * stride;
        int x0 = spot.x() - reach;
        int y0 = spot.y() - reach;
        int z0 = spot.z() - reach;
        x0 = Math.floorDiv(x0, stride) * stride;
        y0 = Math.floorDiv(y0, stride) * stride;
        z0 = Math.floorDiv(z0, stride) * stride;
        for (int g = 0; g < 27; g++) {
            generator.sampleCoarse(x0 + g % 3 * size, y0 + g / 9 * size, z0 + g / 3 % 3 * size, stride, grids[g]);
        }
        // A spot in rock is about the ground over it.
        for (int up = 0; up < 200 && VoxelType.isVisible(at(grids, size, stride, spot.x() - x0, spot.y() + up - y0, spot.z() - z0)); up += stride) {
            if (!VoxelType.isVisible(at(grids, size, stride, spot.x() - x0, spot.y() + up + stride - y0, spot.z() - z0))) {
                spot = new DistantAudit.Spot(spot.name(), spot.x(), spot.y() + up + stride, spot.z());
                break;
            }
        }
        View best = null;
        float most = -0.1f;
        for (int pitch : new int[]{-85, -60, -40, -20, 0, 20, 40, 60, 85}) {
            for (int yaw = 0; yaw < 360; yaw += 30) {
                double[] d = direction(yaw, pitch);
                for (int away : DISTANCES) {
                    float x = (float) (spot.x() - d[0] * away);
                    float y = (float) (spot.y() - d[1] * away);
                    float z = (float) (spot.z() - d[2] * away);
                    int inside = at(grids, size, stride, x - x0, y - y0, z - z0);
                    boolean wet = inside == VoxelType.WATER.ordinal() || inside == VoxelType.BRINE.ordinal();
                    if (VoxelType.isVisible(inside) && !wet) {
                        continue;
                    }
                    int rays = 0;
                    int good = 0;
                    for (int up = -24; up <= 24; up += 8) {
                        for (int side = -40; side <= 40; side += 8) {
                            double[] ray = direction(yaw + side, Math.clamp(pitch + up, -89, 89));
                            rays++;
                            for (int far = 0; far < 300; far += 6) {
                                int id = at(grids, size, stride, x - x0 + ray[0] * far, y - y0 + ray[1] * far, z - z0 + ray[2] * far);
                                if (id < 0) {
                                    break;
                                }
                                if (VoxelType.isVisible(id) && id != inside) {
                                    good += compared(ray, far) ? 1 : 0;
                                    break;
                                }
                            }
                        }
                    }
                    if (good * 20 < rays) {
                        continue; // next to nothing to compare
                    }
                    // Level views are what players see most.
                    float score = good / (float) rays - Math.abs(pitch) * 0.001f;
                    if (score > most) {
                        most = score;
                        best = new View(spot.name().replace(' ', '-'), x, y, z, yaw, pitch);
                    }
                }
            }
        }
        return best;
    }

    /** Whether what a ray meets there is blocks in one picture and distant terrain in the other. */
    private static boolean compared(double[] ray, double far) {
        double wide = far * Math.hypot(ray[0], ray[2]) / 32;
        double high = far * Math.abs(ray[1]) / 32;
        return Math.hypot(wide / WorldConstants.DEFAULT_RENDER_RADIUS_H, high / WorldConstants.DEFAULT_RENDER_RADIUS_V) < 1
                && Math.hypot(wide, high) > NEAREST + 1;
    }

    private static double[] direction(double yaw, double pitch) {
        double a = Math.toRadians(yaw);
        double b = Math.toRadians(pitch);
        return new double[]{Math.cos(b) * Math.cos(a), Math.sin(b), Math.cos(b) * Math.sin(a)};
    }

    /** The voxel at (x, y, z) from the lowest sampled block, or -1 outside. */
    private static int at(byte[][] grids, int size, int stride, double x, double y, double z) {
        int cx = (int) Math.floor(x / size);
        int cy = (int) Math.floor(y / size);
        int cz = (int) Math.floor(z / size);
        if (cx < 0 || cy < 0 || cz < 0 || cx > 2 || cy > 2 || cz > 2) {
            return -1;
        }
        int a = (int) (x - cx * size) / stride + 1;
        int b = (int) (z - cz * size) / stride + 1;
        int c = (int) (y - cy * size) / stride + 1;
        return grids[(cy * 3 + cz) * 3 + cx][(c * 34 + b) * 34 + a] & 0xFF;
    }

    int exitCode() {
        return failed ? 1 : 0;
    }

    /** The render distance the current picture needs, in chunks, where {@code normal} is the game's. */
    int renderDistance(int normal) {
        return distant ? NEAREST : normal;
    }

    void placePlayer(Player player) {
        View view = views.get(index);
        player.flying = true;
        player.noclip = true;
        player.teleport(view.x, view.y - Player.EYE_HEIGHT, view.z);
        player.prevX = player.x;
        player.prevY = player.y;
        player.prevZ = player.z;
        player.vx = 0;
        player.vy = 0;
        player.vz = 0;
        player.yaw = view.yaw;
        player.pitch = view.pitch;
    }

    /** As {@link ViewCapture#shouldCapture}. */
    boolean shouldCapture(float dt, boolean loaded) {
        elapsed += dt;
        stableFrames = loaded ? stableFrames + 1 : 0;
        if (elapsed > 300f) {
            System.out.println("[distant] " + views.get(index).name + ": terrain still loading after 300 s");
            failed = true;
            return true;
        }
        return stableFrames >= 10;
    }

    /** Takes a picture; returns true when every view is done. */
    boolean save(Pixmap frame) {
        elapsed = 0;
        stableFrames = 0;
        Pixmap small = shrink(frame);
        if (!distant) {
            blocks = small;
            distant = true;
            return false;
        }
        distant = false;
        compare(views.get(index), blocks, small);
        blocks.dispose();
        small.dispose();
        index++;
        if (index < views.size()) {
            return false;
        }
        write();
        return true;
    }

    private static Pixmap shrink(Pixmap in) {
        int w = in.getWidth() / SHRINK;
        int h = in.getHeight() / SHRINK;
        Pixmap out = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        out.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int r = 0;
                int g = 0;
                int b = 0;
                for (int k = 0; k < SHRINK * SHRINK; k++) {
                    int p = in.getPixel(x * SHRINK + k % SHRINK, y * SHRINK + k / SHRINK);
                    r += p >>> 24;
                    g += p >>> 16 & 0xFF;
                    b += p >>> 8 & 0xFF;
                }
                int n = SHRINK * SHRINK;
                out.drawPixel(x, y, r / n << 24 | g / n << 16 | b / n << 8 | 0xFF);
            }
        }
        return out;
    }

    /** Writes both pictures side by side, blocks on the left, with the tiles that differ outlined on the right. */
    private void compare(View view, Pixmap near, Pixmap far) {
        int w = near.getWidth();
        int h = near.getHeight();
        Pixmap both = new Pixmap(2 * w + 4, h, Pixmap.Format.RGBA8888);
        both.setBlending(Pixmap.Blending.None);
        both.drawPixmap(near, 0, 0);
        both.drawPixmap(far, w + 4, 0);
        both.setColor(1f, 0f, 0.6f, 1f);
        int tiles = 0;
        int off = 0;
        float worst = 0f;
        int[] at = new int[2];
        float[] colour = new float[3];
        for (int ty = 0; ty + TILE <= h; ty += TILE) {
            for (int tx = 0; tx + TILE <= w; tx += TILE) {
                float[] a = tile(near, tx, ty);
                float[] b = tile(far, tx, ty);
                float mean = Math.max(Math.abs(a[0] - b[0]), Math.max(Math.abs(a[1] - b[1]), Math.abs(a[2] - b[2])));
                float d = Math.max(mean, Math.abs(a[3] - b[3]));
                tiles++;
                for (int k = 0; k < 3; k++) {
                    colour[k] += b[k] - a[k];
                }
                if (d > TILE_OFF) {
                    off++;
                    both.drawRectangle(w + 4 + tx, ty, TILE, TILE);
                }
                if (d > worst) {
                    worst = d;
                    at[0] = tx;
                    at[1] = ty;
                }
            }
        }
        float share = off / (float) tiles;
        boolean ok = share <= KNOWN.getOrDefault(view.name, TILES_OFF);
        failed |= !ok;
        PixmapIO.writePNG(Gdx.files.absolute(outDir.resolve(view.name + ".png").toString()), both, -1, false);
        both.dispose();
        String line = String.format(Locale.ROOT, "%-32s %s %5.1f%% of tiles differ   worst %3.0f at (%d, %d)   mean colour %+.0f %+.0f %+.0f   --pose=%.0f,%.0f,%.0f,%.0f,%.0f",
                view.name, ok ? "ok       " : "DIFFERENT", 100 * share, worst, at[0], at[1], colour[0] / tiles, colour[1] / tiles, colour[2] / tiles,
                view.x, view.y, view.z, view.yaw, view.pitch);
        System.out.println("[distant] " + line);
        report.add(new String[]{String.format(Locale.ROOT, "%08.5f", share), line});
    }

    /** Mean red, green and blue of a tile, and its brightness' standard deviation. */
    private static float[] tile(Pixmap p, int tx, int ty) {
        float r = 0;
        float g = 0;
        float b = 0;
        float sum = 0;
        float squares = 0;
        for (int y = ty; y < ty + TILE; y++) {
            for (int x = tx; x < tx + TILE; x++) {
                int c = p.getPixel(x, y);
                int cr = c >>> 24;
                int cg = c >>> 16 & 0xFF;
                int cb = c >>> 8 & 0xFF;
                r += cr;
                g += cg;
                b += cb;
                float l = (cr + cg + cb) / 3f;
                sum += l;
                squares += l * l;
            }
        }
        float n = TILE * TILE;
        return new float[]{r / n, g / n, b / n, (float) Math.sqrt(Math.max(0f, squares / n - sum / n * sum / n))};
    }

    /** The report, most different first. */
    private void write() {
        report.sort(Comparator.comparing((String[] r) -> r[0]).reversed());
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(outDir.resolve("report.txt")))) {
            report.forEach(r -> out.println(r[1]));
        } catch (IOException e) {
            System.out.println("[distant] could not write the report: " + e.getMessage());
        }
        System.out.println("[distant] " + (failed ? "FAILED" : "done") + ": " + report.size() + " places in " + outDir.toAbsolutePath());
    }
}
