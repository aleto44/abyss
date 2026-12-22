package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.example.abyss.entity.Player;
import com.example.abyss.render.RenderStats;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;

/**
 * Renders fixed views to PNG files without anyone at the screen, then exits. Each view waits
 * until near and distant terrain have finished loading and uploading, so the picture is the
 * finished scene and not whatever streamed in first.
 * <p>
 * With a baseline folder it also compares each picture against the one of the same name
 * there and fails when too many pixels changed: a quick check that a change didn't break
 * rendering, usable on a machine with no monitor (under {@code xvfb-run} on Linux).
 */
final class ViewCapture {

    /** How a view's camera is placed. */
    enum Kind {
        /** Exactly where the view says. */
        FREE,
        /** A player standing on the ground under (x, y, z): the camera at their eyes. */
        EYE,
        /**
         * A player standing on the ground under (x, y, z), drawn as a figure, and the camera
         * behind and above them looking the view's way: to judge the size of things.
         */
        THIRD,
        /**
         * A model ({@code Models.mushroomWalker}) standing on the ground under (x, y, z), facing
         * the camera, which stands behind and above it as for {@link #THIRD}.
         */
        MODEL
    }

    /**
     * A camera position to capture. For {@link Kind#EYE} and {@link Kind#THIRD} views y is
     * where to start looking down for the ground (up, if it starts inside rock).
     */
    record View(String name, float x, float y, float z, float yaw, float pitch, Kind kind) {
        View(String name, float x, float y, float z, float yaw, float pitch) {
            this(name, x, y, z, yaw, pitch, Kind.FREE);
        }
    }

    /** How far behind the figure the third-person camera stands, and how high over its feet. */
    static final float THIRD_BACK = 6f;
    static final float THIRD_UP = 2.4f;
    /** Furthest a view looks for the ground. */
    private static final int GROUND_SEARCH = 600;

    /**
     * The standard set: the island from the sea and from above, down the pit, then a view across
     * the shaft and one by its wall in each layer below.
     */
    static List<View> standardViews() {
        return List.of(
                new View("island-from-sea", 0, 1700, 7000, 270, -17),
                new View("crater", 0, 1700, 3000, 270, -33),
                new View("ring", 1250, 150, 0, 180, 0),
                // In the rim mountains' shadow, which must reach the camera and not stop short of it.
                new View("ring-shade", 1150, 170, 600, 180, -35),
                new View("coast", 4200, 25, 0, 180, 4),
                new View("open-sea", 4200, 25, 0, 0, -6),
                new View("pit-from-rim", 0, 140, 1080, 270, -35),
                new View("edge-ledges", 0, -380, 350, 90, -8),
                new View("forest-ledges", 0, -1080, 250, 90, -12),
                new View("forest-funnel", 0, -1380, -100, 90, -20),
                new View("edge-path", 0, -436, 870, 30, -4),
                new View("model-walker", 0, -436, 870, 30, 4, Kind.MODEL),
                new View("waterfall-spray", 100, -160, -430, 261, -12),
                new View("waterfall-landing", -300, -420, 330, 133, -10),
                new View("waterfall-close", -420, -330, 470, 130, -14),
                new View("waterfall-stream", -560, -240, 640, 312, -62),
                new View("waterfall-lip", -925, 78, 427, 145, -25),
                new View("waterfall-steps", -384, 78, 925, 112, -30),
                new View("waterfall-foot", -384, 63, 938, 145, -20),
                new View("stream-pond", 985, 112, 644, 0, -30),
                new View("edge-grotto", 626, -222, 644, 47, -6),
                new View("grotto-mouth", 669, -230, 680, 45, -4),
                new View("shaft-upper", 0, -900, 0, 90, -20),
                new View("shaft-middle", 0, -2600, 0, 90, -20),
                new View("shaft-deep", 0, -3700, 0, 90, -20),
                new View("shaft-bottom", 0, -6000, 0, 90, -20),
                new View("looking-up", 0, -3000, 0, 0, 85),
                // One pair per lower layer: across the shaft, and close to its wall.
                new View("gardens-dome", 0, -1720, -250, 90, 25),
                new View("gardens-shaft", 0, -1700, 0, 30, -30),
                new View("gardens-wall", 420, -2000, 0, 0, -8),
                new View("gardens-foot", 0, -2150, -300, 90, -35),
                new View("throat-shaft", 0, -3200, 0, 30, -70),
                new View("throat-wall", 42, -3300, 0, 0, -6),
                new View("throat-cave", -11.4f, -3257, 19.3f, 49, -6),
                new View("throat-cave-room", 47.8f, -3264, 85.6f, 267, -4),
                new View("cloud-above", 300, -4310, 200, 30, -4),
                new View("cloud-below", 300, -4450, 200, 30, -18),
                new View("cloud-banks", 2400, -4560, -500, 160, -6),
                // A player's eye and a player seen from behind, for the size of things.
                new View("player-eye-spires", 1900, -6540, 480, 194, 16, Kind.EYE),
                new View("player-third-spires", 1900, -6540, 480, 194, 10, Kind.THIRD),
                new View("player-third-open", -2763, -6540, -873, 135, -16, Kind.THIRD),
                new View("player-eye-blocks", 1613, -6530, 1150, 225, 8, Kind.EYE),
                new View("player-third-blocks", 1640, -6530, 1096, 225, 8, Kind.THIRD),
                new View("player-third-pile", 1596, -6530, 1140, 300, 12, Kind.THIRD),
                new View("cloud-gorge", 1950, -6480, 0, 0, -38),
                new View("splinters-mountain", -2200, -6000, -900, 22, 6),
                new View("splinters-stump", -205, -5880, 600, 290, -24),
                new View("splinters-stump-foot", -60, -6085, 340, 280, 16),
                new View("splinters-roots", -1900, -6150, 1900, 315, -20),
                new View("splinters-ground", -1780, -6250, 420, 0, 6),
                new View("splinters-tubes", 600, -5450, 600, 225, -12),
                new View("cloud-spires", 2600, -5180, -1800, 145, -10),
                new View("splinters-pillars", -1700, -6330, 700, 338, 14),
                new View("splinters-tunnel", 560, -6440, -1370, 225, -8),
                new View("forest-tunnel", 310, -7480, -1250, 270, 38),
                new View("cloud-spires-low", -1900, -6300, 1500, 320, 14),
                new View("splinters-root-inside", -120, -7100, 0, 0, -35),
                new View("forest-dome", 0, -7400, -2600, 90, 6),
                new View("forest-giant", -1500, -7550, -1866, 180, 10),
                new View("forest-ceiling", -600, -7280, 600, 135, 40),
                new View("forest-roots", -1100, -7320, -300, 30, 14),
                new View("forest-bridges", 2200, -7500, 1000, 200, 0),
                new View("forest-canopy", 1400, -7780, -800, 160, -10),
                new View("hollow-trunk", 1000, -7600, 0, 180, 8),
                new View("hollow-inside", -150, -7280, 20, 0, -38),
                new View("oceania-under-canopy", 0, -8700, -3000, 90, 12),
                new View("oceania-crown", 2600, -9000, 300, 180, 16),
                new View("oceania-trunk-end", 760, -8230, 320, 203, 16),
                new View("oceania-shore", 0, -9385, -5450, 90, -4),
                new View("oceania-whirlpool", 0, -9370, -230, 90, -30),
                new View("oceania-rafts", -430, -9388, -5100, 90, -12),
                new View("drain-shaft", 0, -10500, 0, 30, -65),
                new View("drain-wall", -28, -10800, 0, 0, -12),
                new View("boiler-floor", 0, -11900, -650, 90, -16),
                new View("boiler-crystals", 350, -12050, 0, 0, -4),
                new View("source-core", 0, -12520, -240, 90, -12));
    }

    /** Frames in a row the scene must be fully loaded before it counts as finished. */
    private static final int STABLE_FRAMES = 10;
    private static final float MIN_SECONDS = 1.5f;
    private static final float TIMEOUT_SECONDS = 300f;
    /** A channel that moved more than this counts the pixel as changed. */
    private static final int PIXEL_TOLERANCE = 24;
    /** More changed pixels than this fraction fails the comparison. */
    private static final double MAX_CHANGED_FRACTION = 0.02;

    private final List<View> views;
    private final Path outDir;
    private final Path baselineDir;
    private final List<String> report = new ArrayList<>();

    private int index;
    /** The current view's player feet (for EYE and THIRD views), found once per view. */
    private float[] feet;
    private int feetIndex = -1;
    private ProceduralGenerator generator;
    private final Map<Long, VoxelData> chunks = new HashMap<>();
    private float elapsed;
    private int stableFrames;
    private boolean failed;

    ViewCapture(List<View> views, Path outDir, Path baselineDir) {
        this.views = views;
        this.outDir = outDir;
        this.baselineDir = baselineDir;
    }

    /** The exit code once finished: 0, or 1 if a view timed out or differed from its baseline. */
    int exitCode() {
        return failed ? 1 : 0;
    }

    /** The generator to find the ground with, for views that stand on it. */
    void useGenerator(ProceduralGenerator generator) {
        this.generator = generator;
    }

    /** Where the model of a {@link Kind#MODEL} view stands, and its yaw; null for other views. */
    float[] model() {
        View view = views.get(index);
        if (view.kind() != Kind.MODEL || feet == null || feetIndex != index) {
            return null;
        }
        return new float[] {feet[0], feet[1], feet[2], view.yaw() + 180f};
    }

    /** The feet of the figure to draw in the current view, or null when there is none. */
    float[] figure() {
        return views.get(index).kind() == Kind.THIRD ? feet : null;
    }

    /** Puts the player at the current view; call every frame before streaming. */
    void placePlayer(Player player) {
        View view = views.get(index);
        player.flying = true;
        player.noclip = true;
        if (view.kind() == Kind.FREE) {
            player.teleport(view.x(), view.y(), view.z());
        } else {
            if (feetIndex != index) {
                feet = ground(view);
                feetIndex = index;
            }
            if (view.kind() == Kind.EYE) {
                player.teleport(feet[0], feet[1], feet[2]);
            } else {
                double yaw = Math.toRadians(view.yaw());
                player.teleport(feet[0] - Math.cos(yaw) * THIRD_BACK,
                        feet[1] + THIRD_UP - Player.EYE_HEIGHT,
                        feet[2] - Math.sin(yaw) * THIRD_BACK);
            }
        }
        player.prevX = player.x;
        player.prevY = player.y;
        player.prevZ = player.z;
        player.vx = 0;
        player.vy = 0;
        player.vz = 0;
        player.yaw = view.yaw();
        player.pitch = view.pitch();
    }

    /**
     * Where a player stands under the view's point: on the first solid block with two blocks
     * of open space over it, looking down from the view's y (or up, if that is inside rock).
     */
    private float[] ground(View view) {
        int x = (int) Math.floor(view.x());
        int z = (int) Math.floor(view.z());
        int y = (int) Math.floor(view.y());
        if (solid(x, y, z)) {
            for (int k = 0; k < GROUND_SEARCH && solid(x, y, z); k++) {
                y++;
            }
            return new float[] {x + 0.5f, y, z + 0.5f};
        }
        for (int k = 0; k < GROUND_SEARCH; k++, y--) {
            if (solid(x, y - 1, z)) {
                return new float[] {x + 0.5f, y, z + 0.5f};
            }
        }
        System.out.printf("[capture] %s: no ground within %d blocks below%n", view.name(), GROUND_SEARCH);
        return new float[] {view.x(), view.y(), view.z()};
    }

    private boolean solid(int x, int y, int z) {
        int cx = Math.floorDiv(x, Chunk.SIZE);
        int cy = Math.floorDiv(y, Chunk.SIZE);
        int cz = Math.floorDiv(z, Chunk.SIZE);
        long key = ((long) cx & 0x1FFFFF) << 42 | ((long) cy & 0x1FFFFF) << 21 | ((long) cz & 0x1FFFFF);
        VoxelData data = chunks.computeIfAbsent(key, k -> generator.generateChunk(cx, cy, cz));
        VoxelType t = data.getType(Math.floorMod(x, Chunk.SIZE), Math.floorMod(y, Chunk.SIZE), Math.floorMod(z, Chunk.SIZE));
        return (t.isSolid() || t == VoxelType.FINE) && t != VoxelType.CLOUD;
    }

    /**
     * Whether the view has finished loading and should be drawn and saved now. Call every frame.
     *
     * @param loaded true when nothing is left to generate, mesh or upload
     */
    boolean shouldCapture(float dt, boolean loaded) {
        elapsed += dt;
        stableFrames = loaded ? stableFrames + 1 : 0;
        if (elapsed >= MIN_SECONDS && stableFrames >= STABLE_FRAMES) {
            return true;
        }
        if (elapsed >= TIMEOUT_SECONDS) {
            System.out.printf("[capture] %s: terrain still loading after %.0f s, capturing anyway%n",
                    views.get(index).name(), elapsed);
            failed = true;
            return true;
        }
        return false;
    }

    /**
     * Saves the frame read back from the scene and moves to the next view.
     *
     * @return true when every view is done
     */
    boolean save(Pixmap frame, RenderStats stats) {
        View view = views.get(index);
        FileHandle file = Gdx.files.absolute(outDir.resolve(view.name() + ".png").toString());
        PixmapIO.writePNG(file, frame, -1, false);
        String line = String.format(Locale.ROOT,
                "%-20s %6.1f s   near %4d chunks %6.1f MB %,9d quads   distant %4d chunks %5.1f MB %,9d quads",
                view.name(), elapsed, stats.drawnChunks(), stats.gpuBytes() / 1048576.0, stats.drawnQuads(),
                stats.lodDrawnChunks(), stats.lodGpuBytes() / 1048576.0, stats.lodDrawnQuads());
        if (baselineDir != null) {
            line += "   " + compare(view, frame);
        }
        System.out.println("[capture] " + line);
        report.add(line);
        index++;
        chunks.clear();
        elapsed = 0;
        stableFrames = 0;
        boolean done = index >= views.size();
        if (done) {
            writeReport();
        }
        return done;
    }

    private String compare(View view, Pixmap frame) {
        Path path = baselineDir.resolve(view.name() + ".png");
        if (!Files.exists(path)) {
            failed = true;
            return "NO BASELINE";
        }
        Pixmap base = new Pixmap(Gdx.files.absolute(path.toString()));
        try {
            if (base.getWidth() != frame.getWidth() || base.getHeight() != frame.getHeight()) {
                failed = true;
                return String.format(Locale.ROOT, "SIZE DIFFERS (baseline %dx%d)", base.getWidth(), base.getHeight());
            }
            double changed = changedFraction(base, frame);
            boolean ok = changed <= MAX_CHANGED_FRACTION;
            failed |= !ok;
            return String.format(Locale.ROOT, "%s %.2f%% of pixels changed", ok ? "ok" : "CHANGED", changed * 100);
        } finally {
            base.dispose();
        }
    }

    private static double changedFraction(Pixmap a, Pixmap b) {
        int changed = 0;
        int width = a.getWidth();
        int height = a.getHeight();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pa = a.getPixel(x, y);
                int pb = b.getPixel(x, y);
                for (int shift = 8; shift <= 24; shift += 8) {
                    if (Math.abs(((pa >>> shift) & 0xFF) - ((pb >>> shift) & 0xFF)) > PIXEL_TOLERANCE) {
                        changed++;
                        break;
                    }
                }
            }
        }
        return changed / (double) (width * height);
    }

    private void writeReport() {
        Path file = outDir.resolve("report.txt");
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file))) {
            for (String line : report) {
                out.println(line);
            }
        } catch (IOException e) {
            System.out.println("[capture] could not write " + file + ": " + e.getMessage());
        }
        System.out.println("[capture] " + (failed ? "FAILED" : "done") + ": " + views.size()
                + " views in " + outDir.toAbsolutePath());
    }

    /** Reads the currently bound framebuffer into a top-down RGBA pixmap. */
    static Pixmap readFrame(int width, int height) {
        Pixmap pixmap = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        ByteBuffer pixels = pixmap.getPixels();
        Gdx.gl.glPixelStorei(com.badlogic.gdx.graphics.GL20.GL_PACK_ALIGNMENT, 1);
        Gdx.gl.glReadPixels(0, 0, width, height, com.badlogic.gdx.graphics.GL20.GL_RGBA,
                com.badlogic.gdx.graphics.GL20.GL_UNSIGNED_BYTE, pixels);
        // OpenGL rows start at the bottom; flip, and force alpha opaque.
        int rowBytes = width * 4;
        byte[] row = new byte[rowBytes];
        byte[] other = new byte[rowBytes];
        for (int y = 0; y < height / 2; y++) {
            int top = y * rowBytes;
            int bottom = (height - 1 - y) * rowBytes;
            pixels.position(top);
            pixels.get(row);
            pixels.position(bottom);
            pixels.get(other);
            pixels.position(top);
            pixels.put(other);
            pixels.position(bottom);
            pixels.put(row);
        }
        for (int i = 3; i < width * height * 4; i += 4) {
            pixels.put(i, (byte) 0xFF);
        }
        pixels.position(0);
        return pixmap;
    }
}
