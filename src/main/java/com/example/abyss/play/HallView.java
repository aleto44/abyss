package com.example.abyss.play;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Life;
import com.example.abyss.life.Stage;
import com.example.abyss.render.Sheets;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.TownMap.Building;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

/**
 * What in the delvers' house isn't built of blocks: the great ledger, open on its stand, whose pages turn for whoever writes in it, and the
 * {@link Notices} on the boards, and what is on the sideboard ({@link GlowTable}). Only reads; main thread only.
 */
final class HallView {

    /** So far off they are painted, and so far off they are still to be seen, in blocks. */
    private static final double PAINTS = 90, SEEN = 60;
    /** How long a unit of the ledger's drawing is, in blocks; and how far its top is raised. */
    private static final double UNIT = 0.00155, TILTED = 0.3;
    /** Seconds a page takes to turn, and from one to the next. */
    private static final double TURNS = 0.7, NEXT = 0.22;
    private static final int LEAVES = 4;

    private final Play play;
    private final GlowTable glows = new GlowTable();
    private CompletableFuture<Pixmap[]> painting;
    /** The boards' paper, and last the ledger's pages; and how many of them the graphics card has. */
    private final Texture[] papers = new Texture[Buildings.BOARDS.size() + 1];
    private int hung;
    private final Affine[] halves = {new Affine(), new Affine(), new Affine()};
    private final Vector3 at = new Vector3();
    private final Vector3 right = new Vector3();
    private final Vector3 high = new Vector3();
    private final Vector3 out = new Vector3();

    HallView(Play play) {
        this.play = play;
    }

    /** @param wait whether to stand still until all is painted: for pictures */
    void show(Stage stage, Sheets sheets, Vector3 camera, double time, boolean wait) {
        Building b = play.town == null ? null : play.town.home();
        if (b == null) {
            return;
        }
        double[] middle = b.at(Buildings.LEDGER[0], Buildings.LEDGER[1]);
        double away = Math.hypot(middle[0] - camera.x, middle[1] - camera.z);
        if (away > PAINTS || !painted(b, wait) || away > SEEN) {
            return;
        }
        float open = Life.open(play.world, middle[0], b.y() + 2, middle[1]);
        sheets.light(0.8f, 1.12f, open);
        for (int i = 0; i < Buildings.BOARDS.size(); i++) {
            board(sheets, b, Buildings.BOARDS.get(i), papers[i], camera);
        }
        ledger(stage, sheets, b, middle, camera, open);
        glows.show(stage, b, camera, time, open);
    }

    void dispose() {
        for (Texture t : papers) {
            if (t != null) {
                t.dispose();
            }
        }
    }

    private boolean painted(Building b, boolean wait) {
        if (hung == papers.length) {
            return true;
        }
        if (painting == null) {
            boolean hard = play.fate.hard();
            boolean left = archLeft(b);
            painting = CompletableFuture.supplyAsync(() -> {
                Pixmap[] all = new Pixmap[papers.length];
                for (int i = 0; i < all.length; i++) {
                    all[i] = i == all.length - 1 ? Notices.ledger() : Notices.board(i, hard, left);
                }
                return all;
            });
        }
        if (!wait && !painting.isDone()) {
            return false;
        }
        try {
            Pixmap[] all = painting.get();
            // One a frame: all of them at once is a hitch for whoever walks by.
            do {
                Texture t = Sheets.texture(all[hung]);
                t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
                all[hung].dispose();
                papers[hung++] = t;
            } while (wait && hung < papers.length);
        } catch (InterruptedException | ExecutionException e) {
            throw new IllegalStateException("The notices can't be painted", e);
        }
        return hung == papers.length;
    }

    /** Whether the arch is to the left of the board beside it, for whoever looks at both: some houses are built the other way round. */
    static boolean archLeft(Building b) {
        Buildings.Board n = Buildings.BOARDS.get(3);
        double[] board = b.at(n.u() + (n.wide() + 1) / 2.0, n.v());
        double[] arch = b.at(Buildings.SHRINE[0], n.v());
        double yaw = b.facing(0, 1);
        return (arch[1] - board[1]) * Math.cos(yaw) - (arch[0] - board[0]) * Math.sin(yaw) < 0;
    }

    private void board(Sheets sheets, Building b, Buildings.Board n, Texture paper, Vector3 camera) {
        double wide = (n.wide() + 1) / 4.0;
        double tall = (n.high() + 1) / 4.0;
        // The middle of its face, a hair off the wood, and which way that looks.
        double half = (n.wide() + 1) / 2.0;
        double u = switch (n.side()) {
            case 1 -> n.u() + 2.05;
            case 2 -> n.u() - 1.05;
            default -> n.u() + half;
        };
        double v = switch (n.side()) {
            case 0 -> n.v() + 2.05;
            case 3 -> n.v() - 1.05;
            default -> n.v() + half;
        };
        double yaw = switch (n.side()) {
            case 0 -> b.facing(0, 1);
            case 1 -> b.facing(1, 0);
            case 2 -> b.facing(-1, 0);
            default -> b.facing(0, -1);
        };
        double[] m = b.at(u, v);
        float nx = (float) Math.cos(yaw);
        float nz = (float) Math.sin(yaw);
        // To the right of whoever looks at it.
        float rx = nz;
        float rz = -nx;
        float x = (float) (m[0] - camera.x);
        float z = (float) (m[1] - camera.z);
        float top = (float) (b.y() + n.y() / 4.0 + tall - camera.y);
        float low = top - (float) tall;
        float w = (float) wide / 2;
        sheets.sheet(paper);
        for (int k : new int[]{0, 1, 3, 0, 3, 2}) {
            float s = k % 2 == 0 ? -w : w;
            sheets.corner(x + rx * s, k < 2 ? top : low, z + rz * s, nx, 0, nz, k % 2, k / 2, 1, 1, 1, 1);
        }
    }

    // ------------------------------------------------------------------ the ledger

    private void ledger(Stage stage, Sheets sheets, Building b, double[] middle, Vector3 camera, float open) {
        // Whoever comes in at the door reads it.
        double yaw = b.facing(0, 1);
        float ax = (float) Math.cos(yaw);
        float az = (float) Math.sin(yaw);
        double deep = BookPainter.PAPER * UNIT;
        double back = 0.375 - deep / 2 * Math.cos(TILTED);
        at.set((float) (middle[0] + ax * back - camera.x), (float) (b.y() + Buildings.LEDGER[2] / 4 + deep / 2 * Math.sin(TILTED) + 0.045 - camera.y), (float) (middle[1] + az * back - camera.z));
        right.set(-az, 0, ax);
        float c = (float) Math.cos(TILTED);
        float s = (float) Math.sin(TILTED);
        high.set(ax * c, s, az * c);
        out.set(-ax * s, c, -az * s);
        BookView.side(halves[0], at, right, high, out, UNIT, -1, BookView.FLAT);
        BookView.side(halves[1], at, right, high, out, UNIT, 1, BookView.FLAT);
        BookView.side(halves[2], at, right, high, out, UNIT, 0, 0);
        stage.add(BookView.BODY, BookView.BODY.colours(), 0, halves, open, at.x, at.y, at.z, 1);
        Texture pages = papers[papers.length - 1];
        sheets.sheet(pages);
        for (int side = -1; side <= 1; side += 2) {
            leaf(sheets, side < 0 ? Math.PI - BookView.FLAT : BookView.FLAT, side < 0 ? 0 : 1, 0);
        }
        double since = play.town.sinceWritten();
        for (int i = 0; i < LEAVES; i++) {
            double t = (since - i * NEXT) / TURNS;
            if (t > 0 && t < 1) {
                t = t * t * (3 - 2 * t);
                double turned = BookView.FLAT + (Math.PI - 2 * BookView.FLAT) * t;
                leaf(sheets, turned, t < 0.5 ? 1 : 0, 0.18 * Math.sin(Math.PI * t));
            }
        }
    }

    /**
     * One leaf from the spine out.
     *
     * @param angle how far it is turned: 0 flat on the right, half a turn on the left
     * @param half  which half of the picture is on the side that is seen
     * @param bends how much it trails behind at its edge
     */
    private void leaf(Sheets sheets, double angle, int half, double bends) {
        int n = 10;
        double r0 = 0;
        double o0 = BookView.lies(0) + 3;
        for (int i = 0; i < n; i++) {
            double d0 = BookPainter.PAGE * i * i / (n * n);
            double d1 = BookPainter.PAGE * (i + 1) * (i + 1) / (n * n);
            double a = angle - bends * (i + 1) / n * 4;
            double lift = BookView.lies(d1) - BookView.lies(d0);
            double r1 = r0 + (d1 - d0) * Math.cos(a);
            double o1 = o0 + (d1 - d0) * Math.sin(a) + lift;
            double l = Math.max(1e-6, Math.hypot(o1 - o0, r1 - r0)) * (r1 < r0 ? -1 : 1); // its upper side, whichever way it lies
            double nr = -(o1 - o0);
            double no = r1 - r0;
            float x0 = (float) (d0 / BookPainter.PAGE / 2);
            float x1 = (float) (d1 / BookPainter.PAGE / 2);
            float u0 = half == 0 ? 0.5f - x0 : 0.5f + x0;
            float u1 = half == 0 ? 0.5f - x1 : 0.5f + x1;
            double h = BookPainter.PAPER / 2;
            for (int k : new int[]{0, 1, 3, 0, 3, 2}) {
                boolean far = k % 2 == 1;
                corner(sheets, far ? r1 : r0, far ? o1 : o0, k < 2 ? h : -h, nr / l, no / l, far ? u1 : u0, k / 2);
            }
            r0 = r1;
            o0 = o1;
        }
    }

    private void corner(Sheets sheets, double r, double o, double y, double nr, double no, float u, float v) {
        double x = r * UNIT;
        double e = o * UNIT;
        double h = y * UNIT;
        sheets.corner((float) (at.x + right.x * x + high.x * h + out.x * e), (float) (at.y + right.y * x + high.y * h + out.y * e), (float) (at.z + right.z * x + high.z * h + out.z * e),
                (float) (right.x * nr + out.x * no), (float) (right.y * nr + out.y * no), (float) (right.z * nr + out.z * no), u, v, 1, 1, 1, 1);
    }
}
