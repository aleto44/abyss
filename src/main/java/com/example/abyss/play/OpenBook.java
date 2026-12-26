package com.example.abyss.play;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.life.Affine;
import com.example.abyss.play.ShelfPainter.Drawn;
import com.example.abyss.play.ShelfPainter.Page;
import com.example.abyss.render.Camera;
import com.example.abyss.render.Sheets;
import com.example.abyss.settings.Settings;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The open pages of a world's book or of the settings, wherever it is held: before the shelf ({@link ShelfView}) or down in the world ({@link WorldBookView}). Whoever holds
 * it says where that is; this paints what is on the pages, by a thread of its own ({@link ShelfPainter}), lays it on them and finds what the pointer is on.
 */
final class OpenBook {

    /** Units of the drawing to a cube. */
    static final double CUBE = 8;
    /** How far its sides are raised, open and shut. */
    static final double FLAT = 0.1, SHUT = Math.PI / 2;
    private static final double SPINE = ShelfPainter.EDGE + ShelfPainter.PAGE, MIDDLE = ShelfPainter.EDGE + ShelfPainter.PAPER / 2;
    private static final double[] STRIPS = {0, 8, 18, 32, 50, 75, 110, 170, 260, 370, ShelfPainter.PAGE, ShelfPainter.PAGE + ShelfPainter.EDGE};

    /** Its middle from the eyes, and which way are right, up and out of the paper on it. */
    final Vector3 at = new Vector3();
    final Vector3 right = new Vector3();
    final Vector3 high = new Vector3();
    final Vector3 out = new Vector3();
    /** How long a unit of the drawing is, in blocks; and how thick its leaves lie on either side, in cubes. */
    double unit;
    int thick;
    /** So much smaller and nearer it is drawn than it is. */
    float nearer = 1;
    private double raised = SHUT;
    private double closed;

    private final ExecutorService thread;
    /** The thread's own. */
    private ShelfPainter painter;
    private CompletableFuture<Drawn> coming;
    private Page asked;
    private Drawn now;
    private Texture picture;
    private Texture white;
    private final Vector3 hinge = new Vector3();
    private final Vector3 point = new Vector3();
    private final Vector3 across = new Vector3();
    private final double[] flat = new double[2];

    OpenBook(String name) {
        thread = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            return t;
        });
    }

    /** How far it is open, 0 to 1. */
    void opens(double t) {
        raised = SHUT + (FLAT - SHUT) * t;
        closed = Math.max(0, (Math.sin(raised) - Math.sin(FLAT)) / (1 - Math.sin(FLAT)));
    }

    /** Where its two sides and its back are. */
    void joints(Affine[] halves) {
        for (int k = -1; k <= 1; k += 2) {
            hinge.set(at).mulAdd(right, (float) (k * thick * CUBE * closed * unit));
            BookView.side(halves[k < 0 ? 0 : 1], hinge, right, high, out, unit, k, raised);
        }
        BookView.side(halves[2], at, right, high, out, unit, 0, 0);
    }

    /** Where it is held at its lower edge, the thumb on the page: on the left (-1) or the right (1). */
    Vector3 thumb(int s) {
        lies(s * 330, 6);
        return point.set(at).mulAdd(right, (float) (flat[0] * unit)).mulAdd(high, (float) ((-ShelfPainter.PAPER / 2 - 12) * unit)).mulAdd(out, (float) (flat[1] * unit));
    }

    /** Where a place in the drawing is, from the eyes. */
    Vector3 place(double x, double y) {
        lies(x == SPINE ? 1e-6 : x - SPINE, 0);
        return point.set(at).mulAdd(right, (float) (flat[0] * unit)).mulAdd(high, (float) ((MIDDLE - y) * unit)).mulAdd(out, (float) (flat[1] * unit));
    }

    /** Whether something is painted already; and whether it is this book. */
    boolean painted() {
        return now != null;
    }

    boolean shows(Page p) {
        return now != null && now.page().shows(p);
    }

    /** What is on the pages now, or null. */
    Page page() {
        return now == null ? null : now.page();
    }

    /** Has the label for a book's back painted. */
    CompletableFuture<Pixmap> label(String text) {
        return CompletableFuture.supplyAsync(() -> painter().label(text), thread);
    }

    private ShelfPainter painter() {
        return painter == null ? painter = new ShelfPainter() : painter;
    }

    // ------------------------------------------------------------------ the paper

    /**
     * Lays what is painted on the pages, if they are open far enough to see it.
     *
     * @param set   what the marks on the pages stand at, or null when there are none
     * @param caret whether the place where something is being written is marked just now
     */
    void lay(Sheets sheets, Settings set, boolean caret) {
        if (raised >= 1.3 || picture == null) {
            return;
        }
        lay(sheets, picture, 0, -ShelfPainter.LIFT, ShelfPainter.WIDE, ShelfPainter.HIGH, 0, null);
        if (set != null) {
            marks(sheets, set);
        }
        if (now.caret() != null && caret) {
            double[] c = now.caret();
            lay(sheets, white(), c[0], c[1], c[0] + 1.6, c[1] + c[2], 1, new float[]{0.14f, 0.25f, 0.42f, 1});
        }
    }

    /** The mark on every line there is to draw along: it goes with the pointer, which the thread that paints the pages couldn't. */
    private void marks(Sheets sheets, Settings set) {
        for (ShelfPainter.Box b : now.boxes()) {
            if (b.key().startsWith("level:")) {
                Settings.Level l = Settings.Level.valueOf(b.key().substring(6));
                double x = b.x() + ShelfPainter.ROUND + (b.w() - 2 * ShelfPainter.ROUND) * (set.get(l) - l.least) / (l.most - l.least);
                double y = b.y() + b.h() / 2;
                lay(sheets, white(), x - 3.5, y - 11, x + 3.5, y + 11, 1, new float[]{0.14f, 0.25f, 0.42f, 1});
            }
        }
    }

    /** Something on the pages as they are now, or null. */
    ShelfPainter.Box box(String key) {
        return now == null ? null : now.boxes().stream().filter(b -> b.key().equals(key)).findFirst().orElse(null);
    }

    /** How far to the right on the pages the pointer last was, in units of the drawing. */
    double pointsAt() {
        return pointsAt;
    }

    private double pointsAt;

    /** How high the paper lies over the cover, so far from the spine. */
    static double rises(double d, int leaves) {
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

    void corner(Sheets sheets, double r, double o, double y, double nr, double no, double u, double v, float[] c) {
        double x = r * unit;
        double e = o * unit;
        double h = y * unit;
        sheets.corner((float) (at.x + right.x * x + high.x * h + out.x * e) * nearer, (float) (at.y + right.y * x + high.y * h + out.y * e) * nearer, (float) (at.z + right.z * x + high.z * h + out.z * e) * nearer,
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

    // ------------------------------------------------------------------ the pointer

    /** What is on the pages under the pointer, or null. The pointer in the window, -1 to 1 each way, up being up. */
    String under(Camera camera, double px, double py) {
        if (now == null) {
            return null;
        }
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
                    pointsAt = x;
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

    /** Which way the pointer is from the eyes. */
    Vector3 ray(Camera camera, double px, double py) {
        double tan = Math.tan(Math.toRadians(camera.fovYDegrees) / 2);
        across.set(camera.direction).crs(camera.up).nor();
        point.set(camera.direction).mulAdd(across, (float) (px * tan * camera.viewportWidth / Math.max(1, camera.viewportHeight)));
        across.crs(camera.direction);
        point.mulAdd(across, (float) (py * tan));
        return point;
    }

    // ------------------------------------------------------------------ painting

    void ask(Page p, boolean wait) {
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

    static Texture texture(Pixmap p) {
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

    void dispose() {
        thread.shutdownNow();
        if (picture != null) {
            picture.dispose();
        }
        if (white != null) {
            white.dispose();
        }
    }
}
