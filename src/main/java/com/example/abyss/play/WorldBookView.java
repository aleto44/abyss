package com.example.abyss.play;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.entity.Player;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Stage;
import com.example.abyss.render.Camera;
import com.example.abyss.render.Sheets;

import java.util.concurrent.CompletableFuture;

/**
 * The {@link WorldBook} in the hands of whoever opened it: bound and as thick as it is on the shelf, and held before the eyes as the knowledge book is ({@link BookView}).
 * While everything stands still it is all grey but for what lets it go on.
 */
final class WorldBookView {

    private static final float RISES = 0.45f, AWAY = 0.72f, NEARER = 0.28f;
    private static final double ACROSS = 0.86, TIPPED = 0.14;
    /** How much of the screen's height it takes up, tabs and all. */
    static final double UP = 0.84;
    /** So bright are the pages at the least and at the most. */
    private static final float LEAST = 0.95f, MOST = 1.12f;
    /** What lies over everything that stands still, and how far that is from what doesn't, in units of the drawing. */
    private static final float GREY = 0.27f, COVERS = 0.55f;
    private static final int ROUND = 48;
    /** How far off the dark is behind it, in blocks: past its covers as they swing open, so near as it is drawn. */
    private static final float BEHIND = 0.5f;
    private final com.badlogic.gdx.math.Matrix4 plane = new com.badlogic.gdx.math.Matrix4();

    private final WorldBook book;
    private final Player player;
    /** Made when it is first needed: most of the time nobody opens it. */
    private OpenBook held;
    private CompletableFuture<Figure> binding;
    private int bound;
    private Figure figure;
    private int[] colours;
    private final Affine[] halves = {new Affine(), new Affine(), new Affine()};
    private final Vector3 across = new Vector3();
    private final Vector3 over = new Vector3();
    private final Vector3 ahead = new Vector3();
    private Camera camera;
    private float up;
    private float time;

    WorldBookView(WorldBook book, Player player) {
        this.book = book;
        this.player = player;
    }

    /** Whether it is before the eyes, or on its way there or away. */
    boolean out() {
        return book.open || up > 0;
    }

    /**
     * Puts it on the stage, with the hands that hold it.
     *
     * @param puppet whose hands hold it, or null for nobody's
     * @param dt how much time really went by: it can be opened and read while everything else stands still. 0 for a picture
     */
    void show(Stage stage, Sheets sheets, Puppet puppet, Camera camera, boolean third, float alpha, float dt, float open) {
        this.camera = camera;
        time += dt;
        if (!out()) {
            return;
        }
        if (!book.open && third) {
            up = 0;
            return;
        }
        if (held == null) {
            held = new OpenBook("world's book");
            held.nearer = NEARER;
        }
        if (book.open) {
            held.ask(book.page(Math.max(0.3, camera.viewportHeight * UP / ShelfPainter.HIGH * 1.15)), dt == 0);
        }
        int leaves = ShelfView.leaves(book.book);
        if (bound != leaves) {
            bound = leaves;
            binding = CompletableFuture.supplyAsync(() -> ShelfView.bound(leaves));
        }
        if (binding != null && (binding.isDone() || dt == 0)) {
            figure = binding.join();
            colours = ShelfView.colours(figure, book.book);
            binding = null;
        }
        if (figure == null || !held.painted()) {
            return; // it comes up when there is something to see
        }
        up = dt == 0 ? 1 : Math.clamp(up + (book.open ? dt : -dt) / RISES, 0f, 1f);
        if (up <= 0) {
            return;
        }
        holds(alpha);
        int from = stage.jointCount();
        stage.light(0.8f);
        held.joints(halves);
        stage.add(figure, colours, 0, halves, open, held.at.x, held.at.y, held.at.z, 1);
        if (puppet != null) {
            stage.light(0.75f);
            puppet.hold(stage, (float) Math.toRadians(camera.yawDegrees), (float) Math.toRadians(camera.pitchDegrees), hand(1), hand(-1), open);
        }
        stage.light(0);
        stage.nearer(from, NEARER);
        sheets.light(LEAST, MOST, open);
        held.lay(sheets, held.page().leaf() != null ? book.settings : null, false);
    }

    /** Draws the dark right behind it, over all of the view. */
    void behind(ShapeRenderer shapes, Camera from, float dark) {
        Vector3 aside = new Vector3(from.direction).crs(from.up).nor();
        Vector3 high = new Vector3(aside).crs(from.direction);
        float tall = BEHIND * 1.1f * (float) Math.tan(Math.toRadians(from.fovYDegrees) / 2);
        float wide = tall * Math.max(1, (float) from.viewportWidth / Math.max(1, from.viewportHeight));
        shapes.setTransformMatrix(plane.idt());
        plane.set(aside, high, new Vector3(from.direction).scl(-1), new Vector3(from.direction).scl(BEHIND));
        shapes.setTransformMatrix(plane);
        shapes.setColor(0, 0, 0, dark);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.rect(-wide, -tall, 2 * wide, 2 * tall);
        shapes.end();
        shapes.setTransformMatrix(plane.idt());
    }

    private void holds(float alpha) {
        ahead.set(camera.direction);
        across.set(ahead).crs(camera.up).nor();
        over.set(across).crs(ahead);
        double aspect = (double) camera.viewportWidth / Math.max(1, camera.viewportHeight);
        held.thick = bound;
        held.unit = 2 * Math.tan(Math.toRadians(camera.fovYDegrees) / 2) * AWAY * Math.min(UP / (ShelfPainter.HIGH + ShelfPainter.LIFT), ACROSS * aspect / ShelfPainter.WIDE);
        float ease = 1 - (1 - up) * (1 - up);
        double opens = Math.clamp((up - 0.25) / 0.75, 0, 1);
        opens = opens * opens * (3 - 2 * opens);
        double still = book.paused() ? 0 : 1;
        held.at.set(ahead).scl(AWAY + 0.4f * (float) (1 - opens)); // its covers swing towards them
        held.at.mulAdd(across, -player.bobSide(alpha) * 0.4f);
        held.at.mulAdd(over, (float) (0.0022 * Math.sin(time * 1.5) * still) + player.bobUp(alpha) * 0.35f - (1 - ease) * 0.75f - (float) (ShelfPainter.LIFT / 2 * held.unit));
        double tip = TIPPED + 0.5 * (1 - ease);
        float cos = (float) Math.cos(tip);
        float sin = (float) Math.sin(tip);
        held.right.set(across);
        held.high.set(over).scl(cos).mulAdd(ahead, sin);
        held.out.set(over).scl(sin).mulAdd(ahead, -cos);
        held.opens(opens);
    }

    private float[] hand(int s) {
        Vector3 p = held.thumb(s);
        return new float[]{-p.dot(across), p.dot(over), p.dot(ahead)};
    }

    /** Where the pointer is, from -1 to 1 to the right and up. True if it shut the book. */
    boolean mouse(double x, double y, boolean press, boolean holds) {
        if (up < 0.98f) {
            return false; // it isn't there yet
        }
        return book.mouse(held.under(camera, x, y), held, press, holds);
    }

    /** Greys all of the window but the one thing that can be clicked, which is brought out of it. */
    void still(ShapeRenderer shapes, int width, int height) {
        ShelfPainter.Box b = held == null ? null : held.box("unpause");
        if (b == null || up <= 0) {
            shapes.setColor(GREY, GREY, GREY, COVERS);
            shapes.rect(0, 0, width, height);
            return;
        }
        double far = 3.0 * (width + height);
        float[] in = null;
        float[] mid = null;
        float[] past = null;
        for (int i = 0; i <= ROUND; i++) {
            double a = 2 * Math.PI * i / ROUND;
            // Between a ring and a box, a little larger than what is written there.
            double c = Math.signum(Math.cos(a)) * Math.pow(Math.abs(Math.cos(a)), 0.5);
            double s = Math.signum(Math.sin(a)) * Math.pow(Math.abs(Math.sin(a)), 0.5);
            float[] nowIn = seen(b, c, s, 2, width, height);
            float[] nowMid = seen(b, c, s, 14, width, height);
            double mx = nowMid[0] - nowIn[0];
            double my = nowMid[1] - nowIn[1];
            double l = Math.max(1e-6, Math.hypot(mx, my));
            float[] nowPast = {(float) (nowMid[0] + mx / l * far), (float) (nowMid[1] + my / l * far)};
            if (in != null) {
                band(shapes, in, nowIn, mid, nowMid, 0, COVERS);
                band(shapes, mid, nowMid, past, nowPast, COVERS, COVERS);
            }
            in = nowIn;
            mid = nowMid;
            past = nowPast;
        }
    }

    private final com.badlogic.gdx.graphics.Color clear = new com.badlogic.gdx.graphics.Color();
    private final com.badlogic.gdx.graphics.Color dense = new com.badlogic.gdx.graphics.Color();

    private void band(ShapeRenderer shapes, float[] a, float[] b, float[] c, float[] d, float from, float to) {
        clear.set(GREY, GREY, GREY, from);
        dense.set(GREY, GREY, GREY, to);
        shapes.triangle(a[0], a[1], b[0], b[1], c[0], c[1], clear, clear, dense);
        shapes.triangle(b[0], b[1], d[0], d[1], c[0], c[1], clear, dense, dense);
    }

    /** A place on a ring round something on the page, in the window from its lower left. */
    private float[] seen(ShelfPainter.Box b, double c, double s, double off, int width, int height) {
        Vector3 p = held.place(b.x() + b.w() / 2 + c * (b.w() / 2 + off), b.y() + b.h() / 2 + s * (b.h() / 2 + off));
        double half = height / 2.0 / (Math.tan(Math.toRadians(camera.fovYDegrees) / 2) * p.dot(ahead));
        return new float[]{(float) (width / 2.0 + p.dot(across) * half), (float) (height / 2.0 + p.dot(over) * half)};
    }

    /** Where on the window something in it is, from -1 to 1 to the right and up, or null: for checks. */
    float[] at(String key) {
        ShelfPainter.Box b = held == null ? null : held.box(key);
        if (b == null) {
            return null;
        }
        float[] p = seen(b, 0, 0, 0, camera.viewportWidth, camera.viewportHeight);
        return new float[]{2 * p[0] / camera.viewportWidth - 1, 2 * p[1] / camera.viewportHeight - 1};
    }

    void dispose() {
        if (held != null) {
            held.dispose();
        }
    }
}
