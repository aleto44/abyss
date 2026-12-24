package com.example.abyss.play;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Helmet;
import com.example.abyss.life.Outfit;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.play.Shelf.Book;
import com.example.abyss.play.ShelfPainter.Drawn;
import com.example.abyss.play.ShelfPainter.Page;
import com.example.abyss.render.Atmosphere;
import com.example.abyss.render.Camera;
import com.example.abyss.render.Sheets;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * How the {@link Shelf} looks: a board on a wall in the light of a lantern, a book on it for every world, and the one that is taken down, open in the
 * hands. All of it is of cubes, as in the world, and lit as there. What is written is painted by a thread of its own ({@link ShelfPainter}).
 * <p>
 * Places are in blocks: along the board to the right, up from it, and out from the backs of the books towards who looks.
 */
final class ShelfView {

    /** Edge of a cube of a book. */
    private static final float C = 0.01f;
    /** Units of the drawing to a cube, as for the knowledge book. */
    private static final double CUBE = 8;
    /** Half a book's height and how far it reaches from its back, in cubes. */
    private static final int HIGH = (int) Math.round(ShelfPainter.PAPER / CUBE / 2) + 2, DEEP = (int) Math.round(ShelfPainter.PAGE / CUBE) + 2;
    private static final double SPINE = ShelfPainter.EDGE + ShelfPainter.PAGE, MIDDLE = ShelfPainter.EDGE + ShelfPainter.PAPER / 2;
    private static final double[] STRIPS = {0, 8, 18, 32, 50, 75, 110, 170, 260, 370, ShelfPainter.PAGE, ShelfPainter.PAGE + ShelfPainter.EDGE};
    private static final float RISES = 1.0f, RETURNS = 0.7f;
    /** How far its top is tipped away when it is open, and how far its sides are raised, open and shut. */
    private static final double TIPPED = 0.14, FLAT = 0.1, SHUT = Math.PI / 2;
    /** How much of the view it takes, how far off the board is, and how high up on it one looks. */
    private static final float ACROSS = 0.86f, UP = 0.82f, OFF = 1.62f, EYES = 0.50f, FOV = 45;
    /** Where the board is in the world: up in the light of day, were there any here. */
    private static final float LEVEL = 100;
    private static final int[][] LEATHER = {{0x5f3f2a, 0x7a5136, 0x4a2f1f}, {0x6b2f28, 0x85443a, 0x4f211d}, {0x3f4a34, 0x566245, 0x2d3625}, {0x34435a, 0x485a74, 0x253143},
            {0x7d6142, 0x967a57, 0x604830}, {0x54415a, 0x6b5672, 0x3d2f42}};
    private static final int[] BLACK = {0x2c2a2b, 0x3f3c3c, 0x1d1b1c};

    /** One book, wherever it is. */
    static final class Spine {
        /** Null for the empty one. */
        Book book;
        private Figure figure;
        private int[] colours;
        /** How thick its leaves lie on either side, in cubes. */
        private int leaves;
        private float x;
        private float tall = 1;
        private float lean;
        private float deep;
        private String said;
        private CompletableFuture<Pixmap> written;
        private Texture label;
        /** How far it is tipped out because it is pointed at, how far it is up and open, and for how long it has been falling. */
        private float tip;
        float up;
        float falls = -1;

        private float half() {
            return (leaves + 2) * C * tall;
        }
    }

    final List<Spine> spines = new ArrayList<>();
    private final Spine empty = new Spine();
    private final Map<Integer, Figure> bodies = new HashMap<>();
    private final Figure board = board();
    private final Figure wall = wall();
    private final Figure lantern = lantern();
    private final Figure helmet = Helmet.figure(0.25f);
    private final int[] helmetDark = Helmet.dark(helmet);
    private final Figure quill = quill();
    private final Figure ink = ink();
    private final Puppet puppet = new Puppet();
    private final Outfit dressed = Outfit.player(Map.of(), 0.5f, null, null);
    private final ExecutorService thread = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "shelf");
        t.setDaemon(true);
        return t;
    });
    /** The thread's own. */
    private ShelfPainter painter;
    private CompletableFuture<Drawn> coming;
    private Page asked;
    private Drawn now;
    private Texture picture;
    private Texture white;

    private float along;
    private float from;
    private float to;
    private float time;
    /** How bright it is: it goes dark as one leaves. */
    float bright;

    private final Affine[] one = {new Affine()};
    private final Affine[] halves = {new Affine(), new Affine(), new Affine()};
    private final Vector3 at = new Vector3();
    private final Vector3 right = new Vector3();
    private final Vector3 high = new Vector3();
    private final Vector3 out = new Vector3();
    private final Vector3 hinge = new Vector3();
    private final Vector3 point = new Vector3();
    private final Vector3 across = new Vector3();
    private double unit;
    private double raised = SHUT;
    private double closed;
    private int thick;
    private final double[] flat = new double[2];

    ShelfView() {
        empty.leaves = 4;
        empty.figure = body(4);
        empty.colours = coloured(empty.figure, new int[]{0x8d7a5a, 0xa08d6c, 0x746346}, false);
        empty.lean = (float) Math.PI / 2;
    }

    // ------------------------------------------------------------------ what stands there

    /** Puts these books on it, in this order; those that were there stay as they are. */
    void stand(List<Book> books) {
        List<Spine> was = new ArrayList<>(spines);
        spines.clear();
        float x = 0;
        for (Book b : books) {
            Spine s = was.stream().filter(o -> o.book != null && o.falls < 0 && o.book.id().equals(b.id())).findFirst().orElseGet(Spine::new);
            long h = mixed(b.seed() * 31 + b.id().hashCode());
            // The longer somebody has been at it, the more is written in it.
            int leaves = Math.min(8, 3 + (int) Math.round(Math.sqrt(b.days()) * 0.9));
            if (s.figure == null || leaves != s.leaves) {
                s.leaves = leaves;
                s.figure = body(leaves);
                s.colours = coloured(s.figure, b.hard() ? BLACK : LEATHER[(int) Math.floorMod(h, LEATHER.length)], b.hard());
            }
            s.book = b;
            s.tall = 0.93f + 0.07f * ((h >>> 8 & 255) / 255f);
            s.deep = -0.02f * ((h >>> 16 & 255) / 255f);
            label(s, b.name());
            s.x = x + s.half();
            x += 2 * s.half() + 0.004f + ((h >>> 24 & 7) == 0 ? 0.03f : 0);
            spines.add(s);
        }
        if (spines.size() > 1) {
            // The last one has nothing to hold it on its other side.
            Spine s = spines.getLast();
            s.lean = 0.11f;
            float over = 2 * HIGH * C * s.tall * (float) Math.sin(s.lean);
            s.x += over;
            x += over;
        }
        x += 0.16f;
        empty.x = x + HIGH * C;
        label(empty, "an empty one");
        spines.add(empty);
        x += 2 * HIGH * C;
        from = -0.50f;
        to = x + 0.52f;
        was.stream().filter(s -> s.falls >= 0).forEach(spines::add);
    }

    private void label(Spine s, String text) {
        if (!text.equals(s.said)) {
            s.said = text;
            s.written = CompletableFuture.supplyAsync(() -> painter().label(text), thread);
        }
    }

    private ShelfPainter painter() {
        return painter == null ? painter = new ShelfPainter() : painter;
    }

    private static long mixed(long h) {
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return h ^ h >>> 31;
    }

    // ------------------------------------------------------------------ what it is made of

    /** A book as {@link BookView} has it, but as thick as it is, with a back that is wide enough when it is shut. */
    private Figure body(int leaves) {
        return bodies.computeIfAbsent(leaves, n -> {
            int wide = DEEP - 2;
            int tall = HIGH - 2;
            int half = n + 2;
            Sculpt q = new Sculpt();
            Sculpt.Paint leather = (x, y, z) -> {
                float ax = Math.abs(x);
                float ay = Math.abs(y);
                if (ax > DEEP - 5 && ay > HIGH - 5 && DEEP - ax + (HIGH - ay) < 6) {
                    return 0xb08a45;
                }
                if (z > -1 && (Math.floor(ax) == DEEP - 1 || Math.floor(ay) == HIGH - 1) && Math.floorMod((int) Math.floor(ax + ay), 4) < 2) {
                    return 0x9c734c;
                }
                return worn(x, y);
            };
            for (int side = -1; side <= 1; side += 2) {
                q.joint(0, 0, 0);
                q.put(Sculpt.box(side < 0 ? -DEEP : -1, -HIGH, -2, side < 0 ? 1 : DEEP, HIGH, 0), leather);
                q.put(Sculpt.field(side < 0 ? -wide : 0, -tall, 0, side < 0 ? 0 : wide, tall, n, (x, y, z) -> (Math.ceil(z) + 0.2) * CUBE <= rises(Math.floor(Math.abs(x)) * CUBE, n)), (x, y, z) -> {
                    int row = (int) Math.floor(z);
                    float a = Sculpt.hash((int) Math.floor(x + y), row, 3);
                    return row % 2 == 0 ? a > 0.5f ? 0xd8c9a4 : 0xcdbd95 : a > 0.5f ? 0xc2b088 : 0xe0d3b0;
                });
            }
            q.joint(0, 0, 0);
            q.put(Sculpt.box(-half, -HIGH, -3, half, HIGH, -1), (x, y, z) -> worn(x * 1.7f + 40, y));
            for (int k = -1; k <= 1; k += 2) {
                for (int y = 27; y <= 32; y += 5) {
                    q.put(Sculpt.box(-half, k * y - 1, -4, half, k * y + 1, -3), (a, b, c) -> Math.abs(a) > half - 1 ? 0x4a2f1f : 0xb08a45);
                }
            }
            return q.finish(1);
        });
    }

    private static int worn(float x, float y) {
        float worn = Sculpt.noise(x * 0.16f, y * 0.16f, 3);
        return worn > 0.66f ? 0x7a5136 : worn < 0.3f ? 0x4a2f1f : 0x5f3f2a;
    }

    private static int[] coloured(Figure f, int[] leather, boolean iron) {
        int metal = iron ? 0x77777a : 0xb08a45;
        int thread = iron ? 0x7c2f2c : 0x9c734c;
        return f.dyed(0x5f3f2a, leather[0], 0x7a5136, leather[1], 0x4a2f1f, leather[2], 0xb08a45, metal, 0x9c734c, thread);
    }

    /** A thick board, split along its grain. In cubes of a book, one and a half times as large. */
    private static Figure board() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(new Sculpt.Form((x, y, z) -> z > 5 && y > -1.1f && Sculpt.noise(x * 0.13f, 7, 5) > 0.6f ? 1 : -1, -120, -6, -50, 120, 0, 6), (x, y, z) -> {
            float grain = Sculpt.noise(x * 0.018f, y * 0.45f, z * 0.45f + Sculpt.noise(x * 0.03f, 0, z * 0.1f) * 2.2f);
            float split = Sculpt.noise(x * 0.02f, 40, z * 0.9f);
            int c = grain > 0.62f ? 0x8a6a45 : grain > 0.5f ? 0x7d5f3d : grain > 0.36f ? 0x6f5335 : 0x5e452c;
            return split > 0.8f && z < 4.6f ? 0x46321f : z > 4.6f && y > -1.4f ? 0x94744d : c;
        });
        return q.finish(1);
    }

    /** What the board is on: planks beside each other, no two alike. In cubes twice as large as a book's. */
    private static Figure wall() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(new Sculpt.Form((x, y, z) -> {
            int plank = Math.floorDiv((int) Math.floor(x) + 120, 24);
            boolean gap = Math.floorMod((int) Math.floor(x) + 120, 24) == 0;
            float front = gap ? -2 : Sculpt.hash(plank, 3, 9) > 0.55f ? 1 : 0;
            return z > front ? 1 : -1;
        }, -120, -50, -3, 120, 60, 1), (x, y, z) -> {
            int plank = Math.floorDiv((int) Math.floor(x) + 120, 24);
            int in = Math.floorMod((int) Math.floor(x) + 120, 24);
            if (in == 0) {
                return 0x1f1711;
            }
            if ((in == 4 || in == 19) && Math.abs(y - 48) < 1.1f) {
                return 0x3a3835; // nails
            }
            float grain = Sculpt.noise(x * 0.42f + plank * 9, y * 0.022f, plank * 3.7f);
            float by = Sculpt.hash(plank, 1, 4);
            int[] c = by > 0.66f ? new int[]{0x5d4630, 0x523d29, 0x463422} : by > 0.33f ? new int[]{0x54402d, 0x4a3826, 0x3e2e1f} : new int[]{0x4e3d2e, 0x443527, 0x392c20};
            float knot = (float) Math.hypot(in - 7 - by * 9, (y - (by * 90 - 40)) * 0.6f);
            return knot < 1.6f ? 0x2f2218 : knot < 3 ? 0x3a2b1e : c[grain > 0.6f ? 0 : grain > 0.38f ? 1 : 2];
        });
        return q.finish(1);
    }

    /** One like those the delvers carry, in finer cubes: it stands close. */
    private static Figure lantern() {
        int iron = 0x3b3d40;
        int flame = Sculpt.glow(0xffb75a, 1);
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(Sculpt.egg(0, 4.5f, 0, 0.85f, 1.9f, 0.85f), flame);
        q.put(Sculpt.egg(0, 3.9f, 0, 0.5f, 0.9f, 0.5f), Sculpt.glow(0xfff0c0, 1));
        q.put(Sculpt.rod(0, 1.5f, 0, 0, 2.9f, 0, 0.55f), 0xe6dabc);
        for (int k = 0; k < 4; k++) {
            float x = (k & 1) == 0 ? -2.1f : 2.1f;
            float z = k < 2 ? -2.1f : 2.1f;
            q.put(Sculpt.rod(x, 1, z, x, 8, z, 0.3f), iron);
        }
        q.put(Sculpt.egg(0, 8.4f, 0, 3.1f, 1.5f, 3.1f).where((x, y, z) -> y > 7.6f), (x, y, z) -> y < 8.1f ? 0x5a5c60 : iron);
        q.put(Sculpt.disc(0, 0, 1.1f, 9.4f, 10.4f), 0x5a5c60);
        q.put(Sculpt.disc(0, 0, 3, 0, 0.9f), (x, y, z) -> y > 0.6f ? 0x5a5c60 : iron);
        q.put(Sculpt.disc(0, 0, 2.3f, 0.9f, 1.5f), 0x8f713c);
        q.put(new Sculpt.Form((x, y, z) -> (float) Math.hypot(Math.hypot(x, y - 9.6f) - 3.1f, z) - 0.28f, -4, 9.5f, -1, 4, 13.2f, 1), iron);
        return q.finish(0.25f);
    }

    private static Figure quill() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(Sculpt.field(-9, 0, -7, 27, 7, 7, (x, y, z) -> {
            float t = (x + 9) / 36;
            float wide = 5.4f * (float) Math.sin(Math.PI * Math.min(1, t * 1.05f + 0.06f)) * (z > 0 ? 1 : 0.7f);
            boolean split = Sculpt.noise(x * 0.5f - Math.abs(z) * 0.7f, 4, z > 0 ? 1 : 9) > 0.72f && Math.abs(z) > 1.6f;
            return Math.abs(y - 0.8f - 5.4f * t * t) < 0.95f && Math.abs(z + 1.8f * t * t) < wide && !split;
        }), (x, y, z) -> Math.floorMod((int) Math.floor(x - Math.abs(z)), 5) == 0 ? 0xb9b2a2 : x > 20 ? 0x8f897d : 0xdcd6c8);
        for (int k = 0; k < 12; k++) {
            float a = -24 + k * 4.2f;
            float b = a + 4.2f;
            q.put(Sculpt.rod(a, bent(a), wind(a), b, bent(b), wind(b), 0.6f), a < -20 ? 0x2a2622 : 0xe9e0c8);
        }
        return q.finish(1);
    }

    private static float bent(float x) {
        float t = Math.max(0, (x + 9) / 36);
        return 0.8f + 5.4f * t * t;
    }

    private static float wind(float x) {
        float t = Math.max(0, (x + 9) / 36);
        return -1.8f * t * t;
    }

    private static Figure ink() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(Sculpt.disc(0, 0, 6.5f, 0, 8), (x, y, z) -> y < 1 ? 0x1c2230 : 0x28324a);
        q.put(Sculpt.disc(0, 0, 4, 8, 10), 0x28324a);
        q.put(Sculpt.disc(0, 0, 3.2f, 9, 13), (x, y, z) -> Sculpt.hash((int) x, (int) y, (int) z) > 0.6f ? 0x8a6846 : 0xa07a52);
        return q.finish(1);
    }

    // ------------------------------------------------------------------ this frame

    /** Where one looks from: along the shelf with the pointer, as one leans over to see. */
    void look(Camera camera, float pointer, float dt) {
        camera.fovYDegrees = FOV;
        float wide = 2 * (float) Math.tan(Math.toRadians(FOV / 2)) * OFF * camera.viewportWidth / Math.max(1, camera.viewportHeight);
        float reach = Math.max(0.05f, (to - from - wide) / 2);
        float goal = (from + to) / 2 + Math.clamp(pointer, -1f, 1f) * reach;
        along = dt == 0 || bright == 0 ? goal : along + (goal - along) * Math.min(1, dt * 3.5f);
        camera.position.set(along, LEVEL + EYES, OFF);
        camera.yawDegrees = -90 - Math.clamp(pointer, -1f, 1f) * -1.2f;
        camera.pitchDegrees = -5.5f;
        camera.update();
    }

    void light(Atmosphere air) {
        air.update(0, LEVEL, 0, 1200, false, 0, false);
        air.fogColor.set(0.012f, 0.010f, 0.009f, 1);
        air.fogDensity = 1e-5f;
        air.skyAmount = 0;
        air.inShaft = 0;
        air.light = 0.05f;
        double t = time;
        float flicker = (float) (1 + 0.035 * Math.sin(t * 7.3) * Math.sin(t * 2.9 + 1) + 0.025 * Math.sin(t * 13.1 + 2));
        float k = bright * bright * flicker;
        lamp(air, 0, -0.25f, 0.33f, 0.42f, 5.5f, 0.92f * k, 0.76f * k, 0.53f * k);
        // The fire across the room, behind who looks.
        lamp(air, 1, along + 0.9f, 1.4f, 2.9f, 9, 0.78f * bright, 0.58f * bright, 0.41f * bright);
        air.lampCount = 2;
    }

    private static void lamp(Atmosphere air, int i, float x, float y, float z, float reach, float r, float g, float b) {
        air.lamps[i * 4] = x;
        air.lamps[i * 4 + 1] = LEVEL + y;
        air.lamps[i * 4 + 2] = z;
        air.lamps[i * 4 + 3] = reach;
        air.lampColours[i * 3] = r;
        air.lampColours[i * 3 + 1] = g;
        air.lampColours[i * 3 + 2] = b;
    }

    /**
     * Puts all of it on the stage.
     *
     * @param pointed the book the pointer is on, or null
     * @param taken   the one that is up, or null
     * @param page    what is to be on its pages
     * @param pen     whether something is being written
     * @param dt      0 for a picture, which has everything in its place at once
     */
    void show(Stage stage, Sheets sheets, Camera camera, Spine pointed, Spine taken, Page page, boolean pen, float dt) {
        time += dt;
        puppet.wear(dressed);
        if (page != null) {
            ask(page, dt == 0);
        }
        float cx = camera.position.x;
        float cy = camera.position.y - LEVEL;
        float cz = camera.position.z;
        int first = (int) Math.floor((from - 2) / 3.6f);
        int last = (int) Math.ceil((to + 2) / 3.6f);
        for (int i = first; i <= last; i++) {
            float x = i * 3.6f + 0.7f;
            put(stage, board, board.colours(), x - cx, -cy, -cz, 0.015f, 0, 2.2f);
            put(stage, board, board.colours(), x + 0.9f - cx, 1.08f - cy, -cz - 0.02f, 0.015f, 0, 2.2f);
        }
        for (int i = (int) Math.floor((from - 3) / 4.8f); i <= Math.ceil((to + 3) / 4.8f); i++) {
            put(stage, wall, wall.colours(), i * 4.8f - cx, -cy, -0.74f - cz, 0.02f, 0, 3);
        }
        put(stage, lantern, lantern.colours(), -0.25f - cx, -cy, -0.12f - cz, 0.036f, 0.3f, 0.6f);
        float end = empty.x + HIGH * C;
        if (empty.up == 0) {
            float top = 2 * empty.half() - cy;
            put(stage, quill, quill.colours(), empty.x + 0.02f - cx, top, -0.20f - cz, 0.0105f, 0.45f, 0.4f);
        }
        put(stage, ink, ink.colours(), end + 0.08f - cx, -cy, -0.08f - cz, 0.008f, 0, 0.2f);
        put(stage, helmet, helmetDark, end + 0.28f - cx, -cy, -0.34f - cz, 0.033f, -0.3f, 0.6f);
        for (int i = spines.size() - 1; i >= 0; i--) {
            Spine s = spines.get(i);
            if (s.falls >= 0) {
                s.falls += dt;
                if (s.falls > 1.2f) {
                    spines.remove(i);
                    drop(s);
                    continue;
                }
            }
            if (s.written != null && (s.written.isDone() || dt == 0)) {
                if (s.label != null) {
                    s.label.dispose();
                }
                s.label = texture(s.written.join());
                s.written = null;
            }
            s.tip += ((s == pointed ? 1 : 0) - s.tip) * (dt == 0 ? 1 : Math.min(1, dt * 11));
            boolean goes = s == taken && now != null && page != null && java.util.Objects.equals(now.page().book(), page.book());
            s.up = dt == 0 ? goes ? 1 : 0 : Math.clamp(s.up + (goes ? dt / RISES : s == taken ? (s.up < 0.25f ? dt / RISES : 0) : -dt / RETURNS), 0f, 1f);
            pose(s, camera);
            book(stage, sheets, s, camera, pen, dt);
        }
    }

    private void put(Stage stage, Figure f, int[] colours, float x, float y, float z, float scale, float turned, float reach) {
        one[0].stand(x, y, z, (float) Math.PI / 2 - turned, scale);
        stage.add(f, colours, 0, one, 0, x, y, z, reach);
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Works out where a book is: on the shelf, in the hands, or on its way. */
    private void pose(Spine s, Camera camera) {
        double t = s.up;
        double pulled = smooth(t / 0.35);
        double comes = smooth((t - 0.18) / 0.82);
        double opens = smooth((t - 0.42) / 0.58);
        float tall = s.tall + (1 - s.tall) * (float) comes;
        thick = s.leaves;
        unit = C * tall / CUBE;
        // Where it stands: its back to the front.
        double lean = s.lean * (1 - comes);
        double half = HIGH * C * s.tall;
        double y = Math.cos(s.lean) * half + Math.sin(s.lean) * s.half();
        boolean lies = s.lean > 1;
        double x = lies ? s.x : s.x - Math.sin(s.lean) * half;
        double z = -0.03 + s.deep + 0.07 * s.tip * (1 - comes) + 0.34 * pulled;
        // Where it is held: before the eyes, filling the view.
        double tan = Math.tan(Math.toRadians(FOV / 2));
        double aspect = (double) camera.viewportWidth / Math.max(1, camera.viewportHeight);
        double whole = C / CUBE;
        double away = Math.max(ShelfPainter.HIGH * whole / (2 * tan * UP), ShelfPainter.WIDE * whole / (2 * tan * aspect * ACROSS));
        point.set(camera.position).mulAdd(camera.direction, (float) away);
        point.y += (float) (0.022 * away); // there are hands below it
        double breath = 0.002 * Math.sin(time * 1.5) * comes;
        at.set((float) (x + (point.x - x) * comes), (float) (y + (point.y - LEVEL + 0.012 - y) * comes + breath + 0.05 * Math.sin(Math.PI * comes)), (float) (z + (point.z - z) * comes));
        double fall = Math.max(0, s.falls);
        at.y -= (float) (0.3 * fall + 4.5 * fall * fall);
        at.sub(camera.position.x, camera.position.y - LEVEL, camera.position.z);
        double a = Math.PI * (1 - comes);
        right.set((float) Math.cos(a), 0, (float) -Math.sin(a));
        high.set(0, 1, 0);
        double tip = (TIPPED - Math.toRadians(camera.pitchDegrees) * -1) * comes + fall * 1.6;
        about(right, tip, 0);
        about(high, tip, 0);
        about(right, 0, lean + fall * 0.7);
        about(high, 0, lean + fall * 0.7);
        out.set(right).crs(high);
        raised = SHUT + (FLAT - SHUT) * opens;
        closed = Math.max(0, (Math.sin(raised) - Math.sin(FLAT)) / (1 - Math.sin(FLAT)));
    }

    /** Turns a direction: its top away from who looks, and then leftwards. */
    private static void about(Vector3 v, double tip, double lean) {
        double c = Math.cos(tip);
        double s = Math.sin(tip);
        double y = v.y * c + v.z * s;
        double z = -v.y * s + v.z * c;
        double x = v.x * Math.cos(lean) - y * Math.sin(lean);
        v.set((float) x, (float) (v.x * Math.sin(lean) + y * Math.cos(lean)), (float) z);
    }

    private void book(Stage stage, Sheets sheets, Spine s, Camera camera, boolean pen, float dt) {
        for (int k = -1; k <= 1; k += 2) {
            hinge.set(at).mulAdd(right, (float) (k * thick * CUBE * closed * unit));
            BookView.side(halves[k < 0 ? 0 : 1], hinge, right, high, out, unit, k, raised);
        }
        BookView.side(halves[2], at, right, high, out, unit, 0, 0);
        stage.light(0.62f * bright * smoothed(s.up) + 0.09f * bright * s.tip);
        stage.add(s.figure, s.colours, 0, halves, 0, at.x, at.y, at.z, 1);
        if (s.up > 0.5f && s.falls < 0) {
            float comes = (float) smooth((s.up - 0.5) / 0.5);
            stage.light(0.6f * bright);
            puppet.hold(stage, (float) Math.toRadians(camera.yawDegrees), (float) Math.toRadians(camera.pitchDegrees), hand(1, camera, comes), hand(-1, camera, comes), 0);
        }
        stage.light(0);
        if (s.label != null && s.up < 0.7f) {
            sheets.light(0.16f * bright + 0.22f * bright * s.tip, 0.95f, 0);
            back(sheets, s.label);
        }
        if (raised < 1.3 && s.falls < 0 && picture != null) {
            sheets.light(0.93f * bright, 0.93f, 0);
            lay(sheets, picture, 0, 0, ShelfPainter.WIDE, ShelfPainter.HIGH, 0, null);
            if (now.caret() != null && pen && (dt == 0 || time % 1.06f < 0.6f)) {
                double[] c = now.caret();
                lay(sheets, white(), c[0], c[1], c[0] + 1.6, c[1] + c[2], 1, new float[]{0.14f, 0.25f, 0.42f, 1});
            }
        }
    }

    private static float smoothed(float t) {
        return (float) smooth(t);
    }

    private float[] hand(int s, Camera camera, float comes) {
        lies(s * 330, 6);
        point.set(at).mulAdd(right, (float) (flat[0] * unit)).mulAdd(high, (float) ((-ShelfPainter.PAPER / 2 - 12) * unit)).mulAdd(out, (float) (flat[1] * unit));
        point.y -= (1 - comes) * 0.5f;
        across.set(camera.direction).crs(camera.up).nor();
        float left = -point.dot(across);
        float ahead = point.dot(camera.direction);
        across.crs(camera.direction);
        return new float[]{left, point.dot(across), ahead};
    }

    /** The label on its back, its text from the top down, or from left to right if it lies. */
    private void back(Sheets sheets, Texture t) {
        double l = ShelfPainter.LONG / 2.0 * CUBE;
        double h = ShelfPainter.TALL / 2.0 * CUBE;
        double o = -3.12 * CUBE;
        sheets.sheet(t);
        // Right on it is down the back, and up on it is to the left of who reads the book.
        corner(sheets, -h, o, l, 0, -1, 0, 0, null);
        corner(sheets, -h, o, -l, 0, -1, 1, 0, null);
        corner(sheets, h, o, -l, 0, -1, 1, 1, null);
        corner(sheets, -h, o, l, 0, -1, 0, 0, null);
        corner(sheets, h, o, -l, 0, -1, 1, 1, null);
        corner(sheets, h, o, l, 0, -1, 0, 1, null);
    }

    // ------------------------------------------------------------------ its pages

    /** How high the paper lies over the cover, so far from the spine. */
    private static double rises(double d, int leaves) {
        return leaves * CUBE * (1 - Math.exp(-d / 26));
    }

    private void lies(double d, double off) {
        double way = Math.abs(d);
        double h = rises(way, thick) + 2.2 + off;
        double c = Math.cos(raised);
        double s = Math.sin(raised);
        flat[0] = Math.signum(d) * (way * c - h * s + thick * CUBE * closed);
        flat[1] = way * s + h * c;
    }

    private void corner(Sheets sheets, double r, double o, double y, double nr, double no, double u, double v, float[] c) {
        double x = r * unit;
        double e = o * unit;
        double h = y * unit;
        sheets.corner((float) (at.x + right.x * x + high.x * h + out.x * e), (float) (at.y + right.y * x + high.y * h + out.y * e), (float) (at.z + right.z * x + high.z * h + out.z * e),
                (float) (right.x * nr + out.x * no), (float) (right.y * nr + out.y * no), (float) (right.z * nr + out.z * no), (float) u, (float) v,
                c == null ? 1 : c[0], c == null ? 1 : c[1], c == null ? 1 : c[2], c == null ? 1 : c[3]);
    }

    private void lay(Sheets sheets, Texture t, double x0, double y0, double x1, double y1, double off, float[] colour) {
        sheets.sheet(t);
        double er = -at.dot(right) / unit;
        double eo = -at.dot(out) / unit;
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i + 1 < STRIPS.length; i++) {
                double from = Math.max(SPINE + s * STRIPS[s < 0 ? i + 1 : i], x0);
                double to = Math.min(SPINE + s * STRIPS[s < 0 ? i : i + 1], x1);
                if (from >= to) {
                    continue;
                }
                lies(from == SPINE ? s * 1e-6 : from - SPINE, off);
                double r0 = flat[0];
                double o0 = flat[1];
                lies(to == SPINE ? s * 1e-6 : to - SPINE, off);
                double r1 = flat[0];
                double o1 = flat[1];
                if ((r1 - r0) * (eo - o0) - (o1 - o0) * (er - r0) <= 0) {
                    continue; // it is turned away
                }
                double n = Math.max(1e-6, Math.hypot(r1 - r0, o1 - o0));
                double nr = -(o1 - o0) / n;
                double no = (r1 - r0) / n;
                double u0 = (from - x0) / (x1 - x0);
                double u1 = (to - x0) / (x1 - x0);
                double top = MIDDLE - y0;
                double bottom = MIDDLE - y1;
                corner(sheets, r0, o0, top, nr, no, u0, 0, colour);
                corner(sheets, r1, o1, top, nr, no, u1, 0, colour);
                corner(sheets, r1, o1, bottom, nr, no, u1, 1, colour);
                corner(sheets, r0, o0, top, nr, no, u0, 0, colour);
                corner(sheets, r1, o1, bottom, nr, no, u1, 1, colour);
                corner(sheets, r0, o0, bottom, nr, no, u0, 1, colour);
            }
        }
    }

    /** What is on the pages under the pointer, or null. The pointer in the window, -1 to 1 each way, up being up. */
    String under(Camera camera, Spine taken, double px, double py) {
        if (now == null || taken.up < 0.98f) {
            return null;
        }
        pose(taken, camera);
        ray(camera, px, py);
        double lr = point.dot(right);
        double lo = point.dot(out);
        double lh = point.dot(high);
        double er = -at.dot(right) / unit;
        double eo = -at.dot(out) / unit;
        double eh = -at.dot(high) / unit;
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i + 1 < STRIPS.length; i++) {
                lies(s * Math.max(1e-6, STRIPS[i]), 0);
                double r0 = flat[0];
                double o0 = flat[1];
                lies(s * STRIPS[i + 1], 0);
                double dr = flat[0] - r0;
                double d0 = flat[1] - o0;
                double by = lr * d0 - lo * dr;
                if (Math.abs(by) < 1e-12) {
                    continue;
                }
                double far = ((r0 - er) * d0 - (o0 - eo) * dr) / by;
                double part = ((r0 - er) * lo - (o0 - eo) * lr) / by;
                if (far > 0 && part >= 0 && part <= 1) {
                    double x = SPINE + s * (STRIPS[i] + part * (STRIPS[i + 1] - STRIPS[i]));
                    double y = MIDDLE - eh - lh * far;
                    for (int b = now.boxes().size() - 1; b >= 0; b--) {
                        if (now.boxes().get(b).has(x, y)) {
                            return now.boxes().get(b).key();
                        }
                    }
                    return "page";
                }
            }
        }
        return null;
    }

    private void ray(Camera camera, double px, double py) {
        double tan = Math.tan(Math.toRadians(camera.fovYDegrees) / 2);
        across.set(camera.direction).crs(camera.up).nor();
        point.set(camera.direction).mulAdd(across, (float) (px * tan * camera.viewportWidth / Math.max(1, camera.viewportHeight)));
        across.crs(camera.direction);
        point.mulAdd(across, (float) (py * tan));
    }

    /** The book on the shelf under the pointer, or null. */
    Spine pointed(Camera camera, double px, double py) {
        ray(camera, px, py);
        double far = -camera.position.z / point.z;
        double x = camera.position.x + point.x * far;
        double y = camera.position.y - LEVEL + point.y * far;
        for (Spine s : spines) {
            if (s.falls >= 0 || s.up > 0.1f) {
                continue;
            }
            boolean lies = s.lean > 1;
            double off = lies ? 0 : Math.sin(s.lean) * y;
            double wide = lies ? HIGH * C : s.half();
            double tall = lies ? 2 * s.half() + 0.10 : 2 * HIGH * C * s.tall;
            if (Math.abs(x + off - s.x) < wide + (lies ? 0 : 0.002) && y > -0.02 && y < tall) {
                return s;
            }
        }
        return null;
    }

    private void ask(Page p, boolean wait) {
        if (coming != null && (coming.isDone() || wait)) {
            take();
        }
        if (coming == null && !p.equals(asked)) {
            asked = p;
            coming = CompletableFuture.supplyAsync(() -> painter().paint(p), thread);
            if (wait) {
                take();
            }
        }
    }

    private void take() {
        try {
            Drawn d = coming.get();
            if (picture != null) {
                picture.dispose();
            }
            picture = texture(d.pixels());
            now = d;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            throw new IllegalStateException("Couldn't paint the book", e.getCause());
        } finally {
            coming = null;
        }
    }

    private static Texture texture(Pixmap p) {
        Texture t = Sheets.texture(p);
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        p.dispose();
        return t;
    }

    private Texture white() {
        if (white == null) {
            Pixmap p = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            p.setColor(1, 1, 1, 1);
            p.fill();
            white = new Texture(p);
            p.dispose();
        }
        return white;
    }

    Spine empty() {
        return empty;
    }

    private static void drop(Spine s) {
        if (s.label != null) {
            s.label.dispose();
        }
    }

    void dispose() {
        thread.shutdownNow();
        spines.forEach(ShelfView::drop);
        if (picture != null) {
            picture.dispose();
        }
        if (white != null) {
            white.dispose();
        }
    }
}
