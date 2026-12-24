package com.example.abyss.play;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Journal;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.play.BookPainter.Box;
import com.example.abyss.play.BookPainter.Drawn;
import com.example.abyss.play.BookPainter.Scene;
import com.example.abyss.render.Camera;
import com.example.abyss.render.Sheets;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The knowledge book in the hands of whoever reads it: a thing in the world like any other, with covers and leaves of cubes, that opens as it is
 * brought up, moves with who holds it and has the light of the place on it. What is on its pages is painted by a thread of its own, so that no frame
 * waits for it, and lies on them as {@link Sheets}. Like all that is held before the eyes it is drawn small and right before the camera, where no
 * wall can come between. Main thread only.
 * <p>
 * Places on it are measured in units of the drawing: from the spine to the right, from the middle of the page up, and off the paper towards who reads.
 */
final class BookView {

    /** Seconds it takes to come up and open, and a page to turn. */
    private static final float RISES = 0.5f, TURNS = 0.5f;
    /** How much of the screen its pages take at most, with the slips and flags on them. */
    private static final double ACROSS = 0.83, UP = 0.78;
    /** How far before the eyes it is held, in blocks; and how much smaller and nearer it is drawn. */
    private static final float AWAY = 0.72f, NEARER = 0.28f;
    /** How far its top is tipped away, and how far each side is raised off flat, when it is open and when it is shut; in radians. */
    private static final double TIPPED = 0.16, SHUT = 1.5;
    static final double FLAT = 0.1;
    /** Edge of one of its cubes, and how high its leaves lie on each other. */
    private static final double CUBE = 8, LEAVES = 23;
    /** So bright are the pages at the least and at the most. */
    private static final float LEAST = 0.95f, MOST = 1.12f;
    /** Where they hold it: so far from the spine, in units. */
    private static final double HANDS = 318;
    static final Figure BODY = body();
    private static final double SPINE = BookPainter.LEFT + BookPainter.PAGE;
    private static final double MIDDLE = BookPainter.TOP + BookPainter.PAPER / 2;
    /** The paper bends into the spine: it is laid in strips that end here. */
    private static final double[] STRIPS = {0, 8, 18, 32, 50, 75, 110, 170, 260, 370, BookPainter.PAGE, BookPainter.WIDE};
    private static final int TURNING = 18;

    private final Play play;
    /** The paper, as it lies this frame. */
    final Sheets pages = new Sheets();
    private final ExecutorService thread = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "knowledge book");
        t.setDaemon(true);
        return t;
    });
    /** The thread's own: made there, for looking through the fonts takes a while. */
    private BookPainter painter;
    private CompletableFuture<Drawn> coming;
    /** How often pages had been turned when that was asked for. */
    private int comingTurned;
    private Scene asked;
    private int changes = -1;
    private List<Pages.Slip> slips = List.of();
    private List<Pages.Group> groups = List.of();
    private String of;

    private Drawn now;
    private Texture picture;
    /** The pages that are being turned from, and how far that is. */
    private Texture before;
    private float turning = 1;
    private boolean forwards;
    private int turned;
    private float up;
    private float time;
    private Texture corner;
    private Texture cornerBack;
    private Texture white;
    private final Affine[] halves = {new Affine(), new Affine(), new Affine()};

    /** How it is held: its middle from the eyes, which way are right, up and out of the paper on it, and how long a unit is, in blocks as it is drawn. */
    private final Vector3 at = new Vector3();
    private final Vector3 right = new Vector3();
    private final Vector3 high = new Vector3();
    private final Vector3 out = new Vector3();
    private double unit;
    private double raised = FLAT;
    private final Vector3 ahead = new Vector3();
    private final Vector3 across = new Vector3();
    private final Vector3 over = new Vector3();
    private double tan;
    private int width = 1;
    private int height = 1;
    private final Vector3 trail = new Vector3();
    private final Vector3 point = new Vector3();
    private final double[] flat = new double[2];

    BookView(Play play) {
        this.play = play;
    }

    /** Covers, leaves and spine: a joint for each side, and one for what holds them together. In cubes; the paper on top is a sheet. */
    private static Figure body() {
        int wide = (int) Math.round(BookPainter.PAGE / CUBE);
        int tall = (int) Math.round(BookPainter.PAPER / CUBE / 2);
        int w = wide + 2;
        int h = tall + 2;
        Sculpt q = new Sculpt();
        Sculpt.Paint leather = (x, y, z) -> {
            float ax = Math.abs(x);
            float ay = Math.abs(y);
            if (ax > w - 5 && ay > h - 5 && (w - ax) + (h - ay) < 6) {
                return 0xb08a45; // brass at the corners
            }
            if (z > -1 && (Math.floor(ax) == w - 1 || Math.floor(ay) == h - 1) && Math.floorMod((int) Math.floor(ax + ay), 4) < 2) {
                return 0x9c734c;
            }
            float worn = Sculpt.noise(x * 0.16f, y * 0.16f, 3);
            return worn > 0.66f ? 0x7a5136 : worn < 0.3f ? 0x4a2f1f : 0x5f3f2a;
        };
        for (int side = -1; side <= 1; side += 2) {
            q.joint(0, 0, 0);
            q.put(Sculpt.box(side < 0 ? -w : 0, -h, -2, side < 0 ? 0 : w, h, 0), leather);
            // The leaves: each layer of them a little apart from the next, and less high towards the spine.
            q.put(Sculpt.field(side < 0 ? -wide : 0, -tall, 0, side < 0 ? 0 : wide, tall, (float) (LEAVES / CUBE), (x, y, z) -> {
                double d = Math.floor(Math.abs(x)) * CUBE;
                return (Math.ceil(z) + 0.2) * CUBE <= lies(d);
            }), (x, y, z) -> {
                int row = (int) Math.floor(z);
                float a = Sculpt.hash((int) Math.floor(x + y), row, 3);
                return row % 2 == 0 ? a > 0.5f ? 0xd8c9a4 : 0xcdbd95 : a > 0.5f ? 0xc2b088 : 0xe0d3b0;
            });
        }
        q.joint(0, 0, 0);
        q.put(Sculpt.box(-3, -h, -3, 3, h, -1), leather);
        for (int k = -2; k <= 2; k++) {
            q.put(Sculpt.box(-3, k * h * 0.4f - 1, -4, 3, k * h * 0.4f + 1, -3), 0x4a2f1f);
        }
        // A ribbon to find the page again.
        q.put(Sculpt.box(-1, -h - 9, 0, 1, -h, 1).where((x, y, z) -> y > -h - 8 || Math.abs(x) > 0.2f), 0x8c2a2e);
        return q.finish(1);
    }

    /** How high the paper lies over the cover, so far from the spine. */
    static double lies(double d) {
        return LEAVES * (1 - Math.exp(-d / 26));
    }

    /** Whether it is before the eyes, or on its way there or away. */
    boolean out() {
        return play.reading.open || up > 0;
    }

    /** What is to be seen now. The journal is only read here, on the main thread; what goes to the painter doesn't change any more. */
    private Scene scene() {
        Reading r = play.reading;
        Journal b = play.book;
        r.at = Pages.leads(b, r.at);
        if (changes != b.changes() || !java.util.Objects.equals(of, r.at)) {
            changes = b.changes();
            of = r.at;
            slips = Pages.slips(b);
            groups = r.at == null ? List.of() : Pages.groups(b, r.at);
        }
        // A little finer than the screen, for what is nearest.
        double scale = Math.min(width * ACROSS / BookPainter.WIDE, height * UP / BookPainter.HIGH) * 1.15;
        return new Scene(Math.max(0.2, scale), b.owner, slips, r.at, groups, r.page, r.pen, r.writing.toString(), r.cut, r.from, r.to);
    }

    /**
     * Puts it on the stage, with the hands that hold it, and its pages on their sheets.
     *
     * @param third whether they are seen from outside: then it is in their hands there, and nothing is to be read
     * @param dt    0 for a picture, which has everything in its place at once
     * @param open  how open the sky is where they are
     */
    void show(Stage stage, Puppet puppet, Camera camera, boolean third, float alpha, float dt, float open) {
        Reading r = play.reading;
        time += dt;
        up = dt == 0 ? r.open ? 1 : 0 : Math.clamp(up + (r.open ? dt : -dt) / RISES, 0f, 1f);
        if (up <= 0 || third) {
            up = 0;
            drop();
            return;
        }
        width = Math.max(1, Math.round(camera.viewportWidth));
        height = Math.max(1, Math.round(camera.viewportHeight));
        if (r.open) {
            ask(scene(), dt == 0);
        }
        if (picture == null) {
            up = Math.min(up, 0.02f); // it comes up when there is something to see
            return;
        }
        if (turning < 1) {
            turning = dt == 0 ? 1 : Math.min(1, turning + dt / TURNS);
        }
        holds(camera, alpha, dt);
        int from = stage.jointCount();
        stage.light(0.8f);
        side(halves[0], at, right, high, out, unit, -1, raised);
        side(halves[1], at, right, high, out, unit, 1, raised);
        side(halves[2], at, right, high, out, unit, 0, 0);
        stage.add(BODY, BODY.colours(), 0, halves, open, at.x, at.y, at.z, 1);
        stage.light(0.75f);
        float yaw = (float) Math.toRadians(camera.yawDegrees);
        float pitch = (float) Math.toRadians(camera.pitchDegrees);
        puppet.hold(stage, yaw, pitch, hand(1), hand(-1), open);
        stage.light(0);
        stage.nearer(from, NEARER);
        pages.light(LEAST, MOST, open);
        lay(dt);
    }

    /** Works out where it is held. */
    private void holds(Camera camera, float alpha, float dt) {
        ahead.set(camera.direction);
        across.set(ahead).crs(camera.up).nor();
        over.set(across).crs(ahead);
        tan = Math.tan(Math.toRadians(camera.fovYDegrees) / 2);
        double aspect = (double) width / height;
        unit = 2 * tan * AWAY * Math.min(UP / BookPainter.HIGH, ACROSS * aspect / BookPainter.WIDE);
        float ease = 1 - (1 - up) * (1 - up);
        // It lags a little behind them, sways with their steps, and is never quite still.
        Player p = play.player;
        point.set(p.vx, p.vy, p.vz).scl(-0.011f).limit(0.05f);
        trail.lerp(point, Math.min(1, dt * 7));
        double opens = Math.clamp((up - 0.25) / 0.75, 0, 1);
        opens = opens * opens * (3 - 2 * opens);
        float down = (1 - ease) * 0.75f;
        double breath = 0.0022 * Math.sin(time * 1.5);
        at.set(ahead).scl(AWAY + 0.4f * (float) (1 - opens)); // its covers swing towards them
        // Its slips stand out on one side only, and its flags above: the middle of all of it is the middle of the view.
        at.mulAdd(across, (float) ((SPINE - BookPainter.WIDE / 2) * unit) - p.bobSide(alpha) * 0.4f);
        at.mulAdd(over, (float) ((BookPainter.HIGH / 2 - MIDDLE) * unit + breath) + p.bobUp(alpha) * 0.35f - down);
        at.add(trail);
        double tip = TIPPED + 0.5 * (1 - ease) + 0.006 * Math.sin(time * 1.1 + 1);
        float cos = (float) Math.cos(tip);
        float sin = (float) Math.sin(tip);
        right.set(across);
        high.set(over).scl(cos).mulAdd(ahead, sin);
        out.set(over).scl(sin).mulAdd(ahead, -cos);
        raised = SHUT + (FLAT - SHUT) * opens;
    }

    /**
     * Where one part of a book goes that lies or is held somewhere.
     *
     * @param unit how long a unit of the drawing is, in blocks
     * @param s    -1 for its left side, 1 for its right one, 0 for its spine
     * @param up   how far that side is turned up about the spine, in radians
     */
    static void side(Affine a, Vector3 at, Vector3 right, Vector3 high, Vector3 out, double unit, int s, double up) {
        float c = (float) Math.cos(up);
        float n = (float) Math.sin(up) * s;
        float u = (float) (unit * CUBE);
        a.ax = (right.x * c + out.x * n) * u;
        a.ay = (right.y * c + out.y * n) * u;
        a.az = (right.z * c + out.z * n) * u;
        a.bx = high.x * u;
        a.by = high.y * u;
        a.bz = high.z * u;
        a.cx = (out.x * c - right.x * n) * u;
        a.cy = (out.y * c - right.y * n) * u;
        a.cz = (out.z * c - right.z * n) * u;
        a.x = at.x;
        a.y = at.y;
        a.z = at.z;
    }

    /** Where one of their hands is, to the left, up and ahead of the eyes: at the lower edge, the thumb on the page. */
    private float[] hand(int s) {
        lies(s * HANDS, 6);
        double y = -BookPainter.PAPER / 2 - 14;
        point.set(at).mulAdd(right, (float) (flat[0] * unit)).mulAdd(high, (float) (y * unit)).mulAdd(out, (float) (flat[1] * unit));
        return new float[]{-point.dot(across), point.dot(over), point.dot(ahead)};
    }

    // ------------------------------------------------------------------ the paper

    /** Where paper is that lies on a side, so far to the right of the spine or left of it, and so far off: right and out. */
    private void lies(double d, double off) {
        double way = Math.abs(d);
        double h = lies(way) + 2.2 + off;
        double c = Math.cos(raised);
        double s = Math.sin(raised);
        flat[0] = Math.signum(d) * (way * c - h * s);
        flat[1] = way * s + h * c;
    }

    private void corner(double r, double o, double y, double nr, double no, float u, float v, float[] c) {
        double x = r * unit;
        double e = o * unit;
        double h = y * unit;
        pages.corner((float) ((at.x + right.x * x + high.x * h + out.x * e) * NEARER), (float) ((at.y + right.y * x + high.y * h + out.y * e) * NEARER),
                (float) ((at.z + right.z * x + high.z * h + out.z * e) * NEARER), (float) (right.x * nr + out.x * no), (float) (right.y * nr + out.y * no),
                (float) (right.z * nr + out.z * no), u, v, c[0], c[1], c[2], c[3]);
    }

    /** A strip of paper from one place to another, both right of the spine and out of the flat, over so much of its height; and what of a picture is on it. */
    private void strip(double r0, double o0, double r1, double o1, double top, double bottom, float u0, float v0, float u1, float v1, float[] c) {
        double n = Math.max(1e-6, Math.hypot(r1 - r0, o1 - o0));
        double nr = -(o1 - o0) / n;
        double no = (r1 - r0) / n;
        if (no < 0) {
            nr = -nr;
            no = -no;
        }
        corner(r0, o0, top, nr, no, u0, v0, c);
        corner(r1, o1, top, nr, no, u1, v0, c);
        corner(r1, o1, bottom, nr, no, u1, v1, c);
        corner(r0, o0, top, nr, no, u0, v0, c);
        corner(r1, o1, bottom, nr, no, u1, v1, c);
        corner(r0, o0, bottom, nr, no, u0, v1, c);
    }

    private static final float[] PLAIN = {1, 1, 1, 1};

    /**
     * Lays a picture on the pages, bent as they are.
     *
     * @param x0 where it goes, in units of the drawing, from its upper left corner
     * @param u0 what of the picture that is, from 0 to 1
     */
    private void lay(Texture t, double x0, double y0, double x1, double y1, double u0, double v0, double u1, double v1, double off, float[] c) {
        pages.sheet(t);
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i + 1 < STRIPS.length; i++) {
                double a = SPINE + s * STRIPS[s < 0 ? i + 1 : i];
                double b = SPINE + s * STRIPS[s < 0 ? i : i + 1];
                double from = Math.max(a, x0);
                double to = Math.min(b, x1);
                if (from >= to) {
                    continue;
                }
                lies(from == SPINE ? s * 1e-6 : from - SPINE, off);
                double r0 = flat[0];
                double o0 = flat[1];
                lies(to == SPINE ? s * 1e-6 : to - SPINE, off);
                if (!facesUs(new double[]{r0, o0}, flat)) {
                    continue; // its back is on the next page
                }
                strip(r0, o0, flat[0], flat[1], MIDDLE - y0, MIDDLE - y1, (float) (u0 + (u1 - u0) * (from - x0) / (x1 - x0)), (float) v0,
                        (float) (u0 + (u1 - u0) * (to - x0) / (x1 - x0)), (float) v1, c);
            }
        }
    }

    /** A part of a picture of the whole, where it belongs. */
    private void part(Texture t, double x0, double x1, double off) {
        lay(t, x0, 0, x1, BookPainter.HIGH, x0 / BookPainter.WIDE, 0, x1 / BookPainter.WIDE, 1, off, PLAIN);
    }

    private void lay(float dt) {
        if (turning < 1 && before != null) {
            // What is on the side it turns from is already the new one, and on the other still the old.
            part(forwards ? before : picture, 0, SPINE, 0);
            part(forwards ? picture : before, SPINE, BookPainter.WIDE, 0);
            turns();
            return;
        }
        part(picture, 0, BookPainter.WIDE, 0);
        if (corner == null) {
            corner = made(false);
            cornerBack = made(true);
        }
        double bottom = BookPainter.TOP + BookPainter.PAPER;
        if (now.page() + 1 < now.sheets()) {
            double lift = dt == 0 ? 0.5 : Math.pow(Math.max(0, Math.sin(time * 1.9)), 3);
            double s = BookPainter.FOLD * (0.5 + 0.22 * lift);
            double x = SPINE + BookPainter.PAGE;
            lay(corner, x - s, bottom - s, x, bottom, 0, 0, 1, 1, 1.5 + 3 * lift, PLAIN);
        }
        if (now.page() > 0) {
            double s = BookPainter.FOLD * 0.45;
            lay(cornerBack, BookPainter.LEFT, bottom - s, BookPainter.LEFT + s, bottom, 0, 0, 1, 1, 1.5, PLAIN);
        }
        if (now.caret() != null && play.reading.pen != null && (dt == 0 || time % 1.06f < 0.6f)) {
            double k = now.scene().scale();
            double[] c = now.caret();
            lay(white(), c[0] / k, c[1] / k, c[0] / k + 1.5, (c[1] + c[2]) / k, 0, 0, 1, 1, 1, new float[]{0.14f, 0.25f, 0.42f, 1});
        }
    }

    /** One page on its way over, bent by the air: what was on it on its one side, and what is next on the other. */
    private void turns() {
        double t = turning * turning * (3 - 2 * turning);
        t = forwards ? t : 1 - t;
        double page = BookPainter.PAGE;
        double step = page / TURNING;
        double[][] now = new double[TURNING + 1][];
        double[] r = {0, 0};
        double[] a = {0, 0};
        double[] b = {0, 0};
        for (int i = 0; i <= TURNING; i++) {
            double d = i * step;
            lies(Math.max(d, 1e-6), 0.8);
            double ar = flat[0];
            double ao = flat[1];
            lies(-Math.max(d, 1e-6), 0.8);
            // The arc it goes over in, and at either end how it lies there.
            now[i] = new double[]{r[0] + (1 - t) * (ar - a[0]) + t * (flat[0] - b[0]), r[1] + (1 - t) * (ao - a[1]) + t * (flat[1] - b[1])};
            double from = raised;
            double to = Math.PI - raised;
            double late = 0.55 * Math.sin(Math.PI * t) * (d / page - 0.35);
            double way = from + (to - from) * Math.clamp(t - (forwards ? late : -late), 0, 1);
            r[0] += Math.cos(way) * step;
            r[1] += Math.sin(way) * step;
            a[0] += Math.cos(from) * step;
            a[1] += Math.sin(from) * step;
            b[0] += Math.cos(to) * step;
            b[1] += Math.sin(to) * step;
        }
        double top = MIDDLE - BookPainter.TOP;
        double bottom = top - BookPainter.PAPER;
        float v0 = (float) (BookPainter.TOP / BookPainter.HIGH);
        float v1 = (float) ((BookPainter.TOP + BookPainter.PAPER) / BookPainter.HIGH);
        Texture front = forwards ? before : picture;
        Texture back = forwards ? picture : before;
        double wide = BookPainter.WIDE;
        for (int side = 0; side < 2; side++) {
            pages.sheet(side == 0 ? front : back);
            for (int i = 0; i < TURNING; i++) {
                double[] p = now[i];
                double[] q = now[i + 1];
                if (facesUs(p, q) != (side == 0)) {
                    continue;
                }
                double u0 = (side == 0 ? SPINE + i * step : SPINE - i * step) / wide;
                double u1 = (side == 0 ? SPINE + (i + 1) * step : SPINE - (i + 1) * step) / wide;
                strip(p[0], p[1], q[0], q[1], top, bottom, (float) u0, v0, (float) u1, v1, PLAIN);
            }
        }
    }

    /** Whether the eyes are on the front of a strip that runs from one place to another, away from the spine. */
    private boolean facesUs(double[] p, double[] q) {
        double er = -at.dot(right) / unit;
        double eo = -at.dot(out) / unit;
        return (q[0] - p[0]) * (eo - p[1]) - (q[1] - p[1]) * (er - p[0]) > 0;
    }

    void dispose() {
        thread.shutdownNow();
        for (Texture t : new Texture[]{picture, before, corner, cornerBack, white}) {
            if (t != null) {
                t.dispose();
            }
        }
    }

    private void ask(Scene s, boolean wait) {
        if (coming != null && (coming.isDone() || wait)) {
            take();
        }
        if (coming == null && !s.equals(asked)) {
            asked = s;
            comingTurned = play.reading.turned;
            coming = CompletableFuture.supplyAsync(() -> {
                if (painter == null) {
                    painter = new BookPainter();
                }
                return painter.paint(s);
            }, thread);
            if (wait) {
                take();
            }
        }
    }

    private void take() {
        Drawn d;
        try {
            d = coming.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        } catch (ExecutionException e) {
            throw new IllegalStateException("The book can't be painted", e.getCause());
        } finally {
            coming = null;
        }
        Texture t = Sheets.texture(d.pixels()); // it lies at a slant, and a page that turns is seen from its edge
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        t.setAnisotropicFilter(8);
        d.pixels().dispose();
        boolean same = now != null && picture.getWidth() == t.getWidth() && picture.getHeight() == t.getHeight();
        if (comingTurned != turned && same) {
            if (before != null) {
                before.dispose();
            }
            before = picture;
            turning = 0;
            forwards = play.reading.forwards;
        } else if (picture != null) {
            picture.dispose();
        }
        turned = comingTurned;
        picture = t;
        now = d;
        play.reading.sheets = d.sheets();
        if (play.reading.page == d.scene().page()) {
            play.reading.page = d.page(); // there aren't as many any more
        }
    }

    private static Texture made(boolean back) {
        Pixmap p = BookPainter.corner(back);
        Texture t = new Texture(p);
        t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        p.dispose();
        return t;
    }

    private Texture white() {
        if (white == null) {
            Pixmap p = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            p.drawPixel(0, 0, -1);
            white = new Texture(p);
            p.dispose();
        }
        return white;
    }

    /** It is put away: its pictures aren't needed until it is opened again. */
    private void drop() {
        if (coming != null && coming.isDone()) {
            coming.join().pixels().dispose();
            coming = null;
        }
        if (picture != null) {
            picture.dispose();
            picture = null;
            now = null;
        }
        if (before != null) {
            before.dispose();
            before = null;
        }
        trail.setZero();
        turning = 1;
        turned = play.reading.turned;
        asked = null;
    }

    // ------------------------------------------------------------------ the mouse

    /** Where on the screen something in the book is, from its top left; null if it isn't there: for films. */
    double[] at(String what, String key, int nr) {
        if (now == null) {
            return null;
        }
        double k = now.scene().scale();
        for (Box b : now.boxes()) {
            if (b.what().name().equals(what) && (key == null || b.key().equals(key)) && (nr < 0 || b.nr() == nr)) {
                return seen((b.x() + b.w() / 2) / k, (b.y() + b.h() / 2) / k);
            }
        }
        return null;
    }

    /** Where a place in the drawing is on the screen, from its top left. */
    double[] seen(double x, double y) {
        lies(x == SPINE ? 1e-6 : x - SPINE, 0);
        point.set(at).mulAdd(right, (float) (flat[0] * unit)).mulAdd(high, (float) ((MIDDLE - y) * unit)).mulAdd(out, (float) (flat[1] * unit));
        double half = height / 2.0 / (tan * point.dot(ahead));
        return new double[]{width / 2.0 + point.dot(across) * half, height / 2.0 - point.dot(over) * half};
    }

    /** What place in the drawing the mouse is on; null if it is past the book. */
    double[] under(double mx, double my) {
        point.set(ahead).mulAdd(across, (float) ((mx - width / 2.0) / (height / 2.0) * tan)).mulAdd(over, (float) ((height / 2.0 - my) / (height / 2.0) * tan));
        // The look, as the book has it: right, up and out, from the eyes.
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
                double along = ((r0 - er) * lo - (o0 - eo) * lr) / by;
                if (far > 0 && along >= 0 && along <= 1) {
                    return new double[]{SPINE + s * (STRIPS[i] + along * (STRIPS[i + 1] - STRIPS[i])), MIDDLE - eh - lh * far};
                }
            }
        }
        return null;
    }

    /** The mouse on the book, in pixels from the screen's top left. Nothing happens while a page is turning. */
    void mouse(double mx, double my, boolean pressed, boolean held) {
        Reading r = play.reading;
        if (now == null || turning < 1) {
            return;
        }
        List<Box> boxes = now.boxes();
        double k = now.scene().scale();
        double[] on = under(mx, my);
        double x = on == null ? -1e4 : on[0] * k;
        double y = on == null ? -1e4 : on[1] * k;
        if (pressed) {
            r.press(boxes, x, y);
        } else if (held) {
            r.drag(boxes, x, y);
        } else {
            r.release();
        }
    }
}
