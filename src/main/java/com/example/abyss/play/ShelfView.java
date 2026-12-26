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
import com.example.abyss.play.ShelfPainter.Page;
import com.example.abyss.light.Lights;
import com.example.abyss.render.Atmosphere;
import com.example.abyss.render.Camera;
import com.example.abyss.render.Sheets;
import com.example.abyss.settings.Settings;
import com.example.abyss.world.air.Day;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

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
    private static final double CUBE = OpenBook.CUBE;
    /** Half a book's height and how far it reaches from its back, in cubes. */
    private static final int HIGH = (int) Math.round(ShelfPainter.PAPER / CUBE / 2) + 2, DEEP = (int) Math.round(ShelfPainter.PAGE / CUBE) + 2;
    private static final float RISES = 1.0f, RETURNS = 0.7f;
    /** How far its top is tipped away when it is open, and how far its sides are raised, open and shut. */
    private static final double TIPPED = 0.14, FLAT = OpenBook.FLAT, SHUT = OpenBook.SHUT;
    /** How much of the view it takes, how far off the board is, and how high up on it one looks. */
    private static final float ACROSS = 0.86f, UP = 0.82f, OFF = 1.62f, EYES = 0.50f, FOV = 45;
    /** Where the board is in the world: up in the light of day, were there any here. */
    private static final float LEVEL = 100;
    private static final int[][] LEATHER = {{0x5f3f2a, 0x7a5136, 0x4a2f1f}, {0x6b2f28, 0x85443a, 0x4f211d}, {0x3f4a34, 0x566245, 0x2d3625}, {0x34435a, 0x485a74, 0x253143},
            {0x7d6142, 0x967a57, 0x604830}, {0x54415a, 0x6b5672, 0x3d2f42}};
    private static final int[] BLACK = {0x2c2a2b, 0x3f3c3c, 0x1d1b1c};

    /** One book, wherever it is. */
    static final class Spine {
        /** Null for the new one, and for the settings. */
        Book book;
        boolean settings;
        private Figure figure;
        private int[] colours;
        /** How thick its leaves lie on either side, in cubes. */
        private int leaves;
        private float x;
        private float tall = 1;
        private float lean;
        private float deep;
        /** Which pile it lies in, from the left, or -1 if it stands; and how high up in it, below 0 until it is there. */
        private int pile = -1;
        private float base = -1;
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
    private final Spine settings = new Spine();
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
    /** Whichever book is being placed; its pages are those of the one that is taken down. */
    final OpenBook open = new OpenBook("shelf");

    private float along;
    private float from;
    private float to;
    /** Where the last pile ends. */
    private float end;
    private float time;
    /** How bright it is: it goes dark as one leaves. */
    float bright;

    private final Affine[] one = {new Affine()};
    private final Affine[] halves = {new Affine(), new Affine(), new Affine()};
    private final Vector3 at = open.at;
    private final Vector3 right = open.right;
    private final Vector3 high = open.high;
    private final Vector3 out = open.out;
    private final Vector3 point = new Vector3();
    private final Vector3 across = new Vector3();

    ShelfView() {
        empty.leaves = 4;
        empty.figure = body(4);
        empty.colours = coloured(empty.figure, new int[]{0x8d7a5a, 0xa08d6c, 0x746346}, false);
        settings.settings = true;
        settings.leaves = 3;
        settings.figure = body(3);
        settings.colours = coloured(settings.figure, new int[]{0x8a8371, 0x9f9883, 0x736d5e}, true);
        settings.tall = 0.96f;
    }

    // ------------------------------------------------------------------ what stands there

    /** Puts these books on it, in this order; those that were there stay as they are. A new world stands on the left; the settings lie on the right, and the worlds on them, the latest on top. */
    void stand(List<Book> books) {
        List<Spine> was = new ArrayList<>(spines);
        spines.clear();
        empty.x = empty.half();
        label(empty, "New World");
        settings.pile = 0;
        label(settings, "Settings");
        float high = 2 * settings.half();
        int pile = 0;
        for (Book b : books) {
            Spine s = was.stream().filter(o -> o.book != null && o.falls < 0 && o.book.id().equals(b.id())).findFirst().orElseGet(Spine::new);
            long h = own(b);
            int leaves = leaves(b);
            if (s.figure == null || leaves != s.leaves) {
                s.leaves = leaves;
                s.figure = body(leaves);
                s.colours = colours(s.figure, b);
            }
            s.book = b;
            s.tall = 0.93f + 0.07f * ((h >>> 8 & 255) / 255f);
            s.deep = -0.05f * ((h >>> 16 & 255) / 255f);
            label(s, b.name());
            if (high + 2 * s.half() > PILED) {
                pile++;
                high = 0;
            }
            high += 2 * s.half();
            s.pile = pile;
            s.x = piled(pile) + 0.025f * ((h >>> 24 & 255) / 127.5f - 1); // nobody lays them down quite straight
            spines.add(s);
        }
        settings.x = piled(0);
        spines.forEach(s -> s.lean = (float) Math.PI / 2);
        settings.lean = (float) Math.PI / 2;
        spines.add(empty);
        spines.add(settings);
        end = piled(pile) + HIGH * C + 0.03f;
        from = -0.50f;
        to = end + 0.52f;
        was.stream().filter(s -> s.falls >= 0).forEach(spines::add);
    }

    /** How thick a book is: the longer somebody has been at it, the more is written in it. */
    static int leaves(Book b) {
        return Math.min(8, 3 + (int) Math.round(Math.sqrt(b.days()) * 0.9));
    }

    /** The leather a book is bound in, always the same for the same one. */
    static int[] colours(Figure f, Book b) {
        return coloured(f, b.hard() ? BLACK : LEATHER[(int) Math.floorMod(own(b), LEATHER.length)], b.hard());
    }

    private static long own(Book b) {
        return mixed(b.seed() * 31 + b.id().hashCode());
    }

    /** How high they are piled up, and where the middle of a pile is. */
    private static final float PILED = 0.78f;

    private float piled(int pile) {
        return 2 * empty.half() + 0.52f + HIGH * C + pile * (2 * HIGH * C + 0.07f);
    }

    /** Has them lie on each other: when one is taken from under others they come down, and it lifts them again when it is put back. */
    private void settle(float dt) {
        float[] high = new float[spines.size() + 1];
        rests(settings, high, dt);
        for (Spine s : spines) {
            if (s.pile >= 0 && s != settings && s.falls < 0) {
                rests(s, high, dt);
            }
        }
    }

    private static void rests(Spine s, float[] high, float dt) {
        float goal = high[s.pile];
        s.base = dt == 0 || s.base < 0 ? goal : s.base + (goal - s.base) * Math.min(1, dt * 12);
        high[s.pile] += 2 * s.half() * (1 - (float) smooth((s.up - 0.4) / 0.3));
    }

    private void label(Spine s, String text) {
        if (!text.equals(s.said)) {
            s.said = text;
            s.written = open.label(text);
        }
    }

    private static long mixed(long h) {
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return h ^ h >>> 31;
    }

    // ------------------------------------------------------------------ what it is made of

    /** A book as {@link BookView} has it, but as thick as it is, with a back that is wide enough when it is shut. */
    private Figure body(int leaves) {
        return bodies.computeIfAbsent(leaves, ShelfView::bound);
    }

    static Figure bound(int n) {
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
            q.put(Sculpt.field(side < 0 ? -wide : 0, -tall, 0, side < 0 ? 0 : wide, tall, n, (x, y, z) -> (Math.ceil(z) + 0.2) * CUBE <= OpenBook.rises(Math.floor(Math.abs(x)) * CUBE, n)), (x, y, z) -> {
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

    /** Half as long as a piece of the board and of the wall, in their cubes. The next piece begins right where one ends: a cube more, and the two would lie in each other and flicker. */
    private static final int PIECE = 120;

    /** Noise that comes round again after a piece, so that the grain runs on from one into the next. {@code waves}: how many there are along a piece. */
    private static float round(float x, int waves, float y, float z) {
        float at = (x + PIECE) / (2 * PIECE) * waves;
        int i = (int) Math.floor(at);
        float t = at - i;
        t = t * t * (3 - 2 * t);
        return Sculpt.noise(Math.floorMod(i, waves), y, z) * (1 - t) + Sculpt.noise(Math.floorMod(i + 1, waves), y, z) * t;
    }

    /** A thick board, split along its grain. In cubes of a book, one and a half times as large. */
    private static Figure board() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(new Sculpt.Form((x, y, z) -> x > PIECE || z > 5 && y > -1.1f && round(x, 31, 7, 5) > 0.6f ? 1 : -1, -PIECE, -6, -50, PIECE, 0, 6), (x, y, z) -> {
            float grain = round(x, 4, y * 0.45f, z * 0.45f + round(x, 7, 0, z * 0.1f) * 2.2f);
            float split = round(x, 5, 40, z * 0.9f);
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
            return x > PIECE || z > front ? 1 : -1;
        }, -PIECE, -50, -3, PIECE, 60, 1), (x, y, z) -> {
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
        air.update(Day.AFTERNOON * Day.HOUR, 0, LEVEL, 0, 1200, false, 0, false);
        air.fogColor.set(0.012f, 0.010f, 0.009f, 1);
        air.fogDensity = 1e-5f;
        air.skyAmount = 0;
        air.inShaft = 0;
        air.light = 0.05f;
        Lights lights = air.lamps.lights();
        lights.begin();
        double t = time;
        float flicker = (float) (1 + 0.035 * Math.sin(t * 7.3) * Math.sin(t * 2.9 + 1) + 0.025 * Math.sin(t * 13.1 + 2));
        float k = bright * bright * flicker;
        lamp(lights, -0.25f, 0.33f, 0.42f, 5.5f, 0.92f * k, 0.76f * k, 0.53f * k);
        // The fire across the room, behind who looks.
        lamp(lights, along + 0.9f, 1.4f, 2.9f, 9, 0.78f * bright, 0.58f * bright, 0.41f * bright);
    }

    private static void lamp(Lights lights, float x, float y, float z, float reach, float r, float g, float b) {
        lights.moving(x, LEVEL + y, z, r, g, b, reach, null);
    }

    /**
     * Puts all of it on the stage.
     *
     * @param pointed the book the pointer is on, or null
     * @param taken   the one that is up, or null
     * @param page    what is to be on its pages
     * @param pen     whether something is being written
     * @param set     what the marks on the pages stand at, or null when there are none
     * @param dt      0 for a picture, which has everything in its place at once
     */
    void show(Stage stage, Sheets sheets, Camera camera, Spine pointed, Spine taken, Page page, boolean pen, Settings set, float dt) {
        time += dt;
        puppet.wear(dressed);
        if (page != null) {
            open.ask(page, dt == 0);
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
        // What one begins a new one with lies beside it.
        float beside = 2 * empty.half();
        put(stage, ink, ink.colours(), beside + 0.13f - cx, -cy, -0.30f - cz, 0.008f, 0, 0.2f);
        put(stage, quill, quill.colours(), beside + 0.27f - cx, -cy, -0.10f - cz, 0.0085f, 0.45f, 0.4f);
        put(stage, helmet, helmetDark, end + 0.28f - cx, -cy, -0.34f - cz, 0.033f, -0.3f, 0.6f);
        settle(dt);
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
                s.label = OpenBook.texture(s.written.join());
                s.written = null;
            }
            s.tip += ((s == pointed ? 1 : 0) - s.tip) * (dt == 0 ? 1 : Math.min(1, dt * 11));
            boolean goes = s == taken && page != null && open.shows(page);
            s.up = dt == 0 ? goes ? 1 : 0 : Math.clamp(s.up + (goes ? dt / RISES : s == taken ? (s.up < 0.25f ? dt / RISES : 0) : -dt / RETURNS), 0f, 1f);
            pose(s, camera);
            book(stage, sheets, s, camera, pen, set, dt);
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
        open.thick = s.leaves;
        open.unit = C * tall / CUBE;
        // Where it stands: its back to the front.
        double lean = s.lean * (1 - comes);
        double half = HIGH * C * s.tall;
        double y = Math.cos(s.lean) * half + Math.sin(s.lean) * s.half() + Math.max(0, s.base);
        boolean lies = s.lean > 1;
        double x = lies ? s.x : s.x - Math.sin(s.lean) * half;
        double z = -0.03 + s.deep + 0.07 * s.tip * (1 - comes) + 0.34 * pulled;
        // Where it is held: before the eyes, filling the view.
        double tan = Math.tan(Math.toRadians(FOV / 2));
        double aspect = (double) camera.viewportWidth / Math.max(1, camera.viewportHeight);
        double whole = C / CUBE;
        double tabs = s.settings ? ShelfPainter.LIFT : 0; // they stand out over its pages
        double away = Math.max((ShelfPainter.HIGH + tabs) * whole / (2 * tan * UP), ShelfPainter.WIDE * whole / (2 * tan * aspect * ACROSS));
        point.set(camera.position).mulAdd(camera.direction, (float) away);
        point.y += (float) (0.022 * away - tabs / 2 * whole); // there are hands below it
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
        open.opens(opens);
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

    private void book(Stage stage, Sheets sheets, Spine s, Camera camera, boolean pen, Settings set, float dt) {
        open.joints(halves);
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
        if (s.falls < 0) {
            sheets.light(0.93f * bright, 0.93f, 0);
            open.lay(sheets, set, pen && (dt == 0 || time % 1.06f < 0.6f));
        }
    }

    private static float smoothed(float t) {
        return (float) smooth(t);
    }

    private float[] hand(int s, Camera camera, float comes) {
        point.set(open.thumb(s));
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
        open.corner(sheets, -h, o, l, 0, -1, 0, 0, null);
        open.corner(sheets, -h, o, -l, 0, -1, 1, 0, null);
        open.corner(sheets, h, o, -l, 0, -1, 1, 1, null);
        open.corner(sheets, -h, o, l, 0, -1, 0, 0, null);
        open.corner(sheets, h, o, -l, 0, -1, 1, 1, null);
        open.corner(sheets, h, o, l, 0, -1, 0, 1, null);
    }

    /** What is on the pages under the pointer, or null. The pointer in the window, -1 to 1 each way, up being up. */
    String under(Camera camera, Spine taken, double px, double py) {
        if (taken.up < 0.98f) {
            return null;
        }
        pose(taken, camera);
        return open.under(camera, px, py);
    }

    /** The book on the shelf under the pointer, or null. */
    Spine pointed(Camera camera, double px, double py) {
        Vector3 point = open.ray(camera, px, py);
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
            double low = lies ? s.base : -0.02;
            double tall = lies ? s.base + 2 * s.half() : 2 * HIGH * C * s.tall;
            if (Math.abs(x + off - s.x) < wide + (lies ? 0 : 0.002) && y > low && y < tall) {
                return s;
            }
        }
        return null;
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
        spines.forEach(ShelfView::drop);
        open.dispose();
    }
}
