package com.example.abyss.play;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.example.abyss.item.Remains;
import com.example.abyss.life.Sculpt;
import com.example.abyss.settings.Keys;
import com.example.abyss.world.gen.Layer;

import java.util.List;
import java.util.Locale;

/**
 * Where somebody who died looks for a place to wake: the abyss cut open, no deeper than they have been, with only the layers they have been
 * in lit; a drop of blood wherever they can be made again, and a mark where their body lies ({@code docs/game/modes_and_death.md}). It is
 * made of squares, as everything is of cubes. Only reads; main thread only.
 */
final class WakeView {

    /** How far the walls are from the middle at a depth, both in blocks: the drawing's own, near enough to the real ones. */
    private static final int[][] WALLS = {{0, 1010}, {-300, 1000}, {-800, 930}, {-1200, 640}, {-1500, 350}, {-1540, 540}, {-2000, 580}, {-2440, 540}, {-2500, 75}, {-3900, 62}, {-4000, 240}, {-4120, 3000},
            {-5400, 3250}, {-6480, 3000}, {-6600, 190}, {-6900, 240}, {-7180, 250}, {-7240, 1500}, {-7600, 3400}, {-8080, 4000}, {-8140, 5400}, {-9300, 5600}, {-10180, 4600}, {-10300, 110}, {-11280, 60},
            {-11330, 560}, {-11800, 760}, {-12280, 650}, {-12310, 170}, {-12600, 310}, {-12890, 40}};
    private static final int[] COLOURS = {0x9fb4bd, 0x7f9b86, 0x4d7a5b, 0x5f9a86, 0x7a8f97, 0x9fb0b8, 0x7f7396, 0xc0a25e, 0x2f7396, 0x2b8a96, 0xa8492f, 0xf0c890};
    private static final int ROCK = 0x222a2c, NIGHT = 0x0b1014, UNLIT = 0x0a0c0f;
    private static final String[] DROP = {"...#...", "...#...", "..###..", "..###..", ".#####.", "#######", "#######", "#######", ".#####."};
    private static final String[] BODY = {"#...#", ".#.#.", "..#..", ".#.#.", "#...#"};
    private static final String[] HOUSE = {"..#..", ".###.", "#####", ".###.", ".#.#."};
    /** Seconds the view takes to fall to the place they chose. */
    private static final double FALLS = 0.9;

    private final GlyphLayout layout = new GlyphLayout();
    private Texture drawn;

    void dispose() {
        if (drawn != null) {
            drawn.dispose();
        }
    }
    private String of = "";
    private int cols;
    private int rows;
    private int cell = 3;
    private double low = -400;
    private boolean chose;
    private double fell = 9;

    private double top() {
        return rows * 0.16;
    }

    /** The row a height is on, from the top. */
    private double row(double y) {
        return y > 0 ? top() - 3 : top() + y / low * (rows - top() - rows * 0.24);
    }

    /** The column something so far from the middle is in; what is on the far side is left of it. */
    private double col(double r) {
        return cols * 0.52 + Math.signum(r) * Math.sqrt(Math.abs(r) / 5600) * cols * 0.4;
    }

    private static double wall(double y) {
        for (int i = 1; i < WALLS.length; i++) {
            if (y >= WALLS[i][0]) {
                double t = (y - WALLS[i - 1][0]) / (WALLS[i][0] - WALLS[i - 1][0]);
                return WALLS[i - 1][1] + (WALLS[i][1] - WALLS[i - 1][1]) * Math.clamp(t, 0, 1);
            }
        }
        return 40;
    }

    private void make(Play play, int width, int height) {
        cell = Math.max(3, Math.round(height / 216f));
        cols = width / cell + 1;
        rows = height / cell + 1;
        low = Math.min(-420, play.own.deepest() * 1.04 - 30);
        StringBuilder key = new StringBuilder().append(cols).append(' ').append(rows).append(' ').append(Math.round(low));
        for (Layer l : Layer.values()) {
            key.append(play.own.been(l) ? '1' : '0');
        }
        if (key.toString().equals(of)) {
            return;
        }
        of = key.toString();
        Pixmap p = new Pixmap(cols, rows, Pixmap.Format.RGB888);
        for (int y = 0; y < rows; y++) {
            double deep = (y - top()) / (rows - top() - rows * 0.24) * low;
            double wide = wall(deep);
            Layer l = Layer.forY((int) Math.floor(deep));
            boolean lit = deep <= 0 && play.own.been(l) && deep >= low;
            double left = col(-wide) + (Sculpt.noise(y * 0.35f, 1, 0) - 0.5) * 5;
            double right = col(wide) + (Sculpt.noise(y * 0.35f, 9, 0) - 0.5) * 5;
            for (int x = 0; x < cols; x++) {
                float n = Sculpt.hash(x, y, 3);
                double ground = top() + (Sculpt.noise(x * 0.06f, 4, 0) - 0.62) * 9 * Math.min(1, Math.max(0, Math.min(Math.abs(x - left), Math.abs(x - right)) / 14));
                int c;
                if (y < (x < left || x > right ? ground : top())) {
                    c = shade(NIGHT, 0.9 + 1.1 * y / top() + 0.08 * n);
                } else if (x < left || x > right) {
                    // Layers of stone, darker the deeper.
                    double band = Sculpt.noise(x * 0.02f, y * 0.22f, 7);
                    c = shade(ROCK, (0.72 + 0.5 * band + 0.12 * n) * Math.clamp(1.2 - (y - top()) / rows, 0.3, 1.2));
                } else if (lit) {
                    double edge = Math.min(1, 0.55 + Math.min(x - left, right - x) / 22);
                    double ends = Math.clamp((deep - low) / -low * 9, 0, 1);
                    c = shade(COLOURS[l.ordinal()], (0.42 + 0.22 * Sculpt.noise(x * 0.09f, y * 0.16f, 2) + 0.06 * n) * edge * (0.25 + 0.75 * ends));
                } else {
                    c = shade(UNLIT, 0.9 + 0.3 * n);
                }
                double dark = Math.clamp((y - row(low) + rows * 0.05) / (rows * 0.09), 0, 1);
                p.drawPixel(x, y, (dark > 0 ? shade(c, 1 - 0.86 * dark) : c) << 8 | 0xFF);
            }
        }
        if (drawn != null) {
            drawn.dispose();
        }
        drawn = new Texture(p);
        drawn.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        p.dispose();
    }

    private static int shade(int c, double by) {
        int out = 0;
        for (int k = 0; k <= 16; k += 8) {
            out |= (int) Math.clamp((c >> k & 255) * by, 0, 255) << k;
        }
        return out;
    }

    private static double side(double x, double z) {
        return Math.hypot(x, z) * (x < 0 ? -1 : 1);
    }

    /** Which of the places the mouse is on, in pixels from the upper left; -1 for none. */
    int at(Play play, double mx, double my) {
        List<Condition.Place> all = play.places();
        int best = -1;
        double near = 26;
        for (int i = 0; i < all.size() && drawn != null; i++) {
            Condition.Place p = all.get(i);
            double d = Math.hypot(col(side(p.x(), p.z())) * cell - mx, (row(p.y()) - 4) * cell - my);
            if (d < near) {
                near = d;
                best = i;
            }
        }
        return best;
    }

    /** Whether there is anything of it to draw. */
    boolean on(Play play, float dt) {
        boolean now = play.choosing();
        fell = chose && !now ? 0 : fell + dt;
        chose = now;
        return now || fell < FALLS;
    }

    /** Draws it over everything; {@code k} is how many times as big as letters of 15 pixels it is written. */
    void draw(Play play, SpriteBatch batch, ShapeRenderer shapes, BitmapFont font, float k, int width, int height, double seconds) {
        if (!play.choosing()) {
            falls(play, batch, width, height);
            return;
        }
        make(play, width, height);
        float in = (float) Math.min(1, play.body.sinceThen() / 0.7);
        batch.begin();
        batch.setColor(1, 1, 1, in);
        batch.draw(drawn, 0, height - rows * cell, cols * cell, rows * cell);
        batch.setColor(Color.WHITE);
        batch.end();
        List<Condition.Place> all = play.places();
        Condition.Place to = all.get(Math.min(play.body.chosen, all.size() - 1));
        double tx = col(side(to.x(), to.z()));
        double ty = row(to.y());
        com.badlogic.gdx.Gdx.gl.glEnable(com.badlogic.gdx.graphics.GL20.GL_BLEND);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        // The town, over the drop of its relic.
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).y() > 0) {
                for (int h = -3; h < 4; h++) {
                    if (h != 0) {
                        stamp(shapes, HOUSE, col(side(all.get(i).x(), all.get(i).z())) + h * 6.4 + (h & 1), row(all.get(i).y()) - (h & 1), height, new int[]{0xc9b48a, 0xb5563c, 0x8a6440, 0x9a9484}[h & 3], in * 0.85f);
                    }
                }
            }
        }
        Remains left = play.body.left;
        double bx = 0;
        double by = 0;
        if (left != null) {
            bx = col(side(left.x, left.z));
            by = row(Math.min(0, left.y));
            int dots = (int) (Math.hypot(bx - tx, by - ty) / 4);
            for (int i = 2; i < dots - 1; i++) {
                double t = (double) i / dots;
                double off = Math.sin(t * Math.PI) * 0.12;
                double x = tx + (bx - tx) * t + (by - ty) * off;
                double y = ty + (by - ty) * t - (bx - tx) * off;
                square(shapes, x, y, height, 0xffd8c8, in * (0.35f + 0.3f * (float) Math.max(0, Math.sin(seconds * 4 - i * 0.5))));
            }
            stamp(shapes, BODY, bx, by, height, 0xffffff, in);
        }
        for (int i = 0; i < all.size(); i++) {
            Condition.Place p = all.get(i);
            boolean on = i == play.body.chosen;
            double x = col(side(p.x(), p.z()));
            double y = row(p.y());
            if (on) {
                double r = 7 + 1.5 * Math.sin(seconds * 3);
                for (int dy = -9; dy <= 9; dy++) {
                    for (int dx = -9; dx <= 9; dx++) {
                        double d = Math.hypot(dx, dy);
                        if (d < r) {
                            square(shapes, x + dx, y - 4 + dy, height, 0xff5a5a, in * 0.4f * (float) (1 - d / r));
                        }
                    }
                }
            }
            stamp(shapes, DROP, x, y - 4, height, on ? 0xff4a50 : 0xb3202c, in);
        }
        shapes.end();
        batch.begin();
        text(batch, font, "Where do you wake?", width / 2f, height * 0.955f, in, 0xf4e6da);
        for (Layer l : Layer.values()) {
            if (l != Layer.SURFACE && play.own.been(l) && l.getYStart() > low) {
                double middle = (row(l.getYStart()) + row(Math.max(low, l.getYEnd()))) / 2;
                layout.setText(font, l.displayName());
                font.setColor(0.9f, 0.92f, 0.9f, 0.7f * in);
                font.draw(batch, l.displayName(), 18, height - (float) middle * cell + layout.height / 2);
            }
        }
        if (left != null) {
            layout.setText(font, "Your body");
            font.setColor(1, 1, 1, in);
            font.draw(batch, "Your body", (float) (bx + 5) * cell, height - (float) by * cell + layout.height / 2);
        }
        text(batch, font, to.name(), width / 2f, height * 0.19f, in, 0xffffff);
        text(batch, font, says(to, left), width / 2f, height * 0.19f - 24 * k, in * 0.85f, 0xffffff);
        text(batch, font, Keys.current().hint(all.size() > 1 ? "left, right or the mouse: another place     E: wake there" : "E: wake there"), width / 2f, height * 0.19f - 56 * k, in * 0.6f, 0xffffff);
        font.setColor(Color.WHITE);
        batch.end();
    }

    /** The view falls to where they chose. */
    private void falls(Play play, SpriteBatch batch, int width, int height) {
        Condition.Place to = play.body.at;
        if (drawn == null || to == null) {
            return;
        }
        float t = (float) (fell / FALLS);
        float big = 1 + 7 * t * t;
        float x = (float) col(side(to.x(), to.z())) * cell;
        float y = height - (float) row(to.y()) * cell;
        batch.begin();
        batch.setColor(1, 1, 1, 1 - t * t);
        batch.draw(drawn, width / 2f * t + x * (1 - t) - x * big, height / 2f * t + y * (1 - t) - (y - height + rows * cell) * big, cols * cell * big, rows * cell * big);
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private String says(Condition.Place to, Remains left) {
        String where = to.y() > 0 ? "At the top" : String.format(Locale.US, "%,.0f down", -to.y());
        if (left == null) {
            return where + ".";
        }
        double gap = Math.min(0, to.y()) - left.y;
        double off = Math.hypot(to.x() - left.x, to.z() - left.z);
        String body = Math.abs(gap) < 60 ? off < 80 ? "Your body lies close by." : String.format(Locale.US, "Your body lies %,.0f blocks away.", off)
                : String.format(Locale.US, "Your body lies %,.0f blocks %s it.", Math.abs(gap), gap > 0 ? "below" : "above");
        return where + ". " + body;
    }

    private void text(SpriteBatch batch, BitmapFont font, String what, float x, float y, float shown, int colour) {
        layout.setText(font, what);
        font.setColor((colour >> 16 & 255) / 255f, (colour >> 8 & 255) / 255f, (colour & 255) / 255f, shown);
        font.draw(batch, what, x - layout.width / 2, y);
    }

    private void stamp(ShapeRenderer shapes, String[] rowsOf, double x, double y, int height, int colour, float shown) {
        for (int r = 0; r < rowsOf.length; r++) {
            for (int c = 0; c < rowsOf[r].length(); c++) {
                if (rowsOf[r].charAt(c) == '#') {
                    float n = 0.86f + 0.28f * Sculpt.hash(c, r, 5);
                    square(shapes, Math.round(x) + c - rowsOf[r].length() / 2, Math.round(y) + r - rowsOf.length / 2, height, shade(colour, n), shown);
                }
            }
        }
    }

    private void square(ShapeRenderer shapes, double x, double y, int height, int colour, float shown) {
        shapes.setColor((colour >> 16 & 255) / 255f, (colour >> 8 & 255) / 255f, (colour & 255) / 255f, shown);
        shapes.rect((int) Math.floor(x) * cell, height - ((int) Math.floor(y) + 1) * cell, cell, cell);
    }
}
