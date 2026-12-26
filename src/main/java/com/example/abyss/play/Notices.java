package com.example.abyss.play;

import com.badlogic.gdx.graphics.Pixmap;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Sketch;
import com.example.abyss.settings.Keys;
import com.example.abyss.world.gen.island.Buildings;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

/**
 * What delvers have pinned to the boards in their house for whoever comes after them: how to stay alive, in few words, each by somebody else. All a
 * beginner is told is here, and nobody has to read it. Paints the paper; {@link HallView} hangs it up. Any thread.
 */
final class Notices {

    /** Units to a block, and pixels to a unit. */
    static final double BLOCK = 100;
    static final double FINE = 2.8;
    private static final int INK = 0x2d2620, PENCIL = 0x6d6459;

    /** What somebody drew on one by hand. */
    enum Doodle {FALL, ROOM, BREATH, ARROW, ARROW_LEFT, LIFT}

    /**
     * One piece of paper.
     *
     * @param x     where its middle is on the board, in units from the left, and from the top
     * @param turn  how crooked it hangs, in degrees
     * @param hand  who wrote it: one of a few
     * @param key   what a player does for it, small and in pencil; or null
     * @param drawn what is drawn on it: {@link Kind}s and {@link Doodle}s
     */
    record Notice(double x, double y, double wide, double high, double turn, int hand, int paper, String head, String text, String key, Object... drawn) {
    }

    private static int least(float fall) {
        return (int) Math.ceil(fall);
    }

    /** What hangs on each of {@link Buildings#BOARDS}, in that order. */
    static final List<List<Notice>> ALL = List.of(
            // By the door, on the left as one comes in: the town.
            List.of(new Notice(100, 142, 160, 196, -2.2, 0, 0, "Selling", "The hall buys what you bring up. Something new pays more, to all of your party.", null, Kind.TRAY),
                    new Notice(272, 128, 152, 176, 1.6, 1, 1, "What is it?", "Ask the assayer. " + Numbers.LOOK + " coins, and worth it.", null, Kind.JAR_OF_QUIET),
                    new Notice(446, 150, 162, 228, -0.8, 2, 0, "Think first", "Hold it to your chest and it grows in. After " + (int) Numbers.GROWS_DAYS + " days it is you. It doesn't come off.", "hold right click", Kind.HEARTWOOD),
                    new Notice(612, 101, 134, 180, 3, 3, 2, "The lifts", "They stop at the ledges. After that you climb.", null, Doodle.LIFT),
                    new Notice(610, 248, 118, 75, -4, 1, 1, null, "LOST: one left boot. Tam", null)),
            // On the right: what is down there.
            List.of(new Notice(102, 148, 164, 224, 1.4, 1, 0, "Falling", least(Numbers.FALLS[0]) + " blocks: sore\n" + least(Numbers.FALLS[1]) + ": one leg\n" + least(Numbers.FALLS[2]) + ": both\n"
                            + least(Numbers.FALLS[4]) + ": see the arch", null, Doodle.FALL),
                    new Notice(282, 138, 170, 224, -1.8, 0, 1, "Rest", "Walls, floor, roof, a door that shuts. When the air turns green, stay in. You mend.", "Q to build", Doodle.ROOM),
                    new Notice(456, 140, 152, 178, 2.4, 3, 0, "It breathes", "In is fine. Out, be off the rope.", null, Doodle.BREATH),
                    new Notice(615, 138, 148, 196, -1.2, 2, 2, "Holes close", "What you dig grows shut. Don't leave your things in it.", null, Kind.PICK)),
            // Along the right wall, by the bunks: what to take.
            List.of(new Notice(94, 140, 158, 206, -1.4, 0, 0, "Rope", "Peg in the rock. Rope on the peg. Then you.", "right click, each", Kind.PEG, Kind.HAMMER, Kind.COIL),
                    new Notice(264, 134, 154, 192, 2, 2, 1, "Light", "It works in your hand or on a hook. Not in the bag.", "Tab for the bag", Kind.LAMP),
                    new Notice(432, 146, 156, 200, -2.6, 1, 0, "Broken?", "Splint it. It still hurts. Only rest mends it.", "right click", Kind.DRESSING)),
            // Beside the arch, as it hangs where the arch is to the right of it: the note about the relic is the one next to it.
            List.of(new Notice(108, 138, 178, 206, 1.2, 3, 1, "The ledger", "What one of us knows, all of us know. Write yours in, copy the rest.", "E there, J for your own", Kind.BOOK),
                    new Notice(312, 146, 188, 226, -1.6, 2, 0, "In there", "Bleed on it, once. If you die, it may give you back. Not everybody. What you carried stays there.", null, Doodle.ARROW)),
            // Over the sideboard: what the light about a find means, each over one that has it ({@link GlowTable}).
            List.of(new Notice(52, 76, 90, 126, -1.8, 0, 0, "White", "Common. You'll find more.", null),
                    new Notice(148, 73, 90, 122, 1.4, 1, 1, "Green", "Rare. A good trip.", null),
                    new Notice(245, 77, 97, 126, -0.9, 2, 0, "Purple", "Epic. A good year.", null),
                    new Notice(342, 72, 88, 122, 2.2, 3, 2, "Gold", "Legendary. Few ever see one.", null),
                    new Notice(456, 75, 122, 134, -1.5, 0, 1, "BLUE", "Helps you and harms you. Think first.", "the light sinks in")));

    /** In a world where nobody is made again, what hangs beside the arch instead. */
    private static final Notice GONE = new Notice(312, 146, 188, 226, -1.6, 2, 0, "In there", "The oldest helmet we have. Whoever wore it isn't on the wall. Look, and leave it lie.", null, Doodle.ARROW);

    static {
        System.setProperty("java.awt.headless", "true");
    }

    /**
     * What hangs on a board, in a world where the dead are made again or in one where they are not.
     *
     * @param archLeft whether the arch is to the left of the board beside it: the house is built either way round
     */
    static List<Notice> on(int nr, boolean hard, boolean archLeft) {
        List<Notice> all = written(nr, hard);
        if (!archLeft || all.stream().noneMatch(n -> List.of(n.drawn).contains(Doodle.ARROW))) {
            return all;
        }
        double wide = (Buildings.BOARDS.get(nr).wide() + 1) * BLOCK / 4;
        return all.stream().map(n -> new Notice(wide - n.x, n.y, n.wide, n.high, n.turn, n.hand, n.paper, n.head, n.text, n.key,
                Stream.of(n.drawn).map(d -> d == Doodle.ARROW ? Doodle.ARROW_LEFT : d).toArray())).toList();
    }

    private static List<Notice> written(int nr, boolean hard) {
        return !hard ? ALL.get(nr) : ALL.get(nr).stream().map(n -> "In there".equals(n.head) ? GONE
                : new Notice(n.x, n.y, n.wide, n.high, n.turn, n.hand, n.paper, n.head, n.text.replace("see the arch", "see the wall"), n.key, n.drawn)).toList();
    }

    private Notices() {
    }

    private static final String[][] HANDS = {{"Segoe Print", "Comic Neue"}, {"Ink Free", "Segoe Print"}, {"Bradley Hand ITC", "Segoe Print"}, {"Segoe Script", "Segoe Print"}};
    /** So that all of them look about as large. */
    private static final double[] LARGE = {1, 1.18, 1.22, 0.96};
    private static final int[] PAPER = {0xe6d9b8, 0xdccba2, 0xefe6cf};

    private static BufferedImage image(double wide, double high) {
        return new BufferedImage((int) Math.ceil(wide * FINE), (int) Math.ceil(high * FINE), BufferedImage.TYPE_INT_ARGB);
    }

    private static Graphics2D pen(BufferedImage im) {
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        return g;
    }

    /** A whole board's paper, with nothing where the board is to be seen. */
    static Pixmap board(int nr, boolean hard, boolean archLeft) {
        Buildings.Board b = Buildings.BOARDS.get(nr);
        double wide = (b.wide() + 1) * BLOCK / 4;
        double high = (b.high() + 1) * BLOCK / 4;
        BufferedImage im = image(wide, high);
        List<Notice> all = on(nr, hard, archLeft);
        // The paper in squares, as all paper here is, and then what is on it.
        int square = 4;
        BufferedImage rough = new BufferedImage(im.getWidth() / square + 1, im.getHeight() / square + 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D r = pen(rough);
        r.scale(FINE / square, FINE / square);
        Random dice = new Random(nr * 77L + 5);
        AffineTransform was = r.getTransform();
        for (Notice n : all) {
            r.translate(n.x + 3, n.y + 4);
            r.rotate(Math.toRadians(n.turn));
            Path2D edge = edge(n, dice);
            r.setColor(new Color(0, 0, 0, 90));
            r.fill(edge);
            r.setTransform(was);
            r.translate(n.x, n.y);
            r.rotate(Math.toRadians(n.turn));
            r.setColor(new Color(PAPER[n.paper]));
            r.fill(edge);
            // Creased where it was folded, and darker where hands were.
            r.setColor(new Color(90, 60, 30, 26));
            r.fill(new Rectangle2D.Double(-n.wide / 2 + 4, -2 + dice.nextInt(9), n.wide - 8, 2.4));
            if (n.wide > 130) {
                r.fill(new Rectangle2D.Double(-2, -n.high / 2 + 4, 2.4, n.high - 8));
            }
            r.fill(new Rectangle2D.Double(-n.wide / 2 + 2, n.high / 2 - 14, n.wide * (0.3 + dice.nextDouble() * 0.5), 12));
            r.setTransform(was);
        }
        r.dispose();
        BookPainter.grain(rough);
        Graphics2D g = pen(im);
        g.drawImage(rough, 0, 0, rough.getWidth() * square, rough.getHeight() * square, null);
        g.scale(FINE, FINE);
        was = g.getTransform();
        for (Notice n : all) {
            g.translate(n.x, n.y);
            g.rotate(Math.toRadians(n.turn));
            write(g, n);
            g.setTransform(was);
        }
        g.dispose();
        return BookPainter.pixels(im);
    }

    /** Cut with a knife, not by a machine; a corner is gone from some. */
    private static Path2D edge(Notice n, Random dice) {
        double w = n.wide / 2;
        double h = n.high / 2;
        Path2D p = new Path2D.Double();
        double cut = dice.nextInt(3) == 0 ? 14 : 0;
        p.moveTo(-w + dice.nextDouble() * 3, -h + dice.nextDouble() * 3);
        p.lineTo(w - dice.nextDouble() * 3, -h + dice.nextDouble() * 4);
        p.lineTo(w - dice.nextDouble() * 4, h - cut);
        p.lineTo(w - cut * 0.8 - 1, h - dice.nextDouble() * 3);
        p.lineTo(-w + dice.nextDouble() * 4, h - dice.nextDouble() * 5);
        p.closePath();
        return p;
    }

    /** The lines a text takes, broken where it says so and where there is no more room. */
    static List<String> lines(String text, Font f, double wide) {
        FontRenderContext c = new FontRenderContext(null, true, true);
        List<String> out = new ArrayList<>();
        for (String part : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : part.split(" ")) {
                if (!line.isEmpty() && f.getStringBounds(line + " " + word, c).getWidth() > wide) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                line.append(line.isEmpty() ? "" : " ").append(word);
            }
            out.add(line.toString());
        }
        return out;
    }

    static Font hand(int nr, double size) {
        return BookPainter.first(Font.SERIF, HANDS[nr]).deriveFont((float) (size * LARGE[nr]));
    }

    private static final double PAD = 12, LINE = 17.5;

    /** How much of a notice's height all that is on it takes. */
    static double needs(Notice n) {
        double y = 12 + (n.head == null ? 0 : 30) + (n.drawn.length == 0 ? 0 : 56);
        y += lines(n.text, hand(n.hand, 13.5), n.wide - 2 * PAD).size() * LINE;
        return y + (n.key == null ? 9 : 24);
    }

    /** How wide its first line is, and how much room there is for it. */
    static double[] head(Notice n) {
        return new double[]{n.head == null ? 0 : hand(n.hand, 18).deriveFont(Font.BOLD).getStringBounds(n.head, new FontRenderContext(null, true, true)).getWidth(), n.wide - 2 * PAD};
    }

    private static void write(Graphics2D g, Notice n) {
        double x = -n.wide / 2 + PAD;
        double y = -n.high / 2 + 12;
        // What holds it.
        g.setColor(new Color(0x3a332c));
        g.fill(new Rectangle2D.Double(-3, -n.high / 2 + 4, 7, 7));
        g.setColor(new Color(0x8d8a84));
        g.fill(new Rectangle2D.Double(-4, -n.high / 2 + 3, 6, 6));
        g.setColor(new Color(INK));
        if (n.head != null) {
            Font f = hand(n.hand, 18).deriveFont(Font.BOLD);
            g.setFont(f);
            y += 22;
            g.drawString(n.head, (float) x, (float) y);
            double wide = f.getStringBounds(n.head, g.getFontRenderContext()).getWidth();
            g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(x, y + 5, x + wide, y + 3.6));
            y += 8;
        }
        if (n.drawn.length > 0) {
            double each = (n.wide - 2 * PAD) / n.drawn.length;
            for (int i = 0; i < n.drawn.length; i++) {
                double mx = x + each * (i + 0.5);
                if (n.drawn[i] instanceof Kind k) {
                    double w = Math.min(each - 4, 74);
                    sketch(g, FINE, Sketch.of(k, (int) (w * FINE), (int) (50 * FINE)), (int) (w * FINE), mx - w / 2, y + 3);
                } else {
                    doodle(g, (Doodle) n.drawn[i], mx, y + 28);
                }
            }
            y += 56;
        }
        g.setColor(new Color(INK));
        g.setFont(hand(n.hand, 13.5));
        for (String line : lines(n.text, g.getFont(), n.wide - 2 * PAD)) {
            y += LINE;
            g.drawString(line, (float) x, (float) y);
        }
        if (n.key != null) {
            // Somebody else added it later.
            g.setFont(hand((n.hand + 1) % 2, 10.5));
            g.setColor(new Color(PENCIL));
            g.drawString(Keys.current().hint(n.key), (float) x + 2, (float) (n.high / 2 - 9));
        }
    }

    /** Drawn by people who can't draw. */
    private static void doodle(Graphics2D g, Doodle d, double x, double y) {
        g.setColor(new Color(INK));
        g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D p = new Path2D.Double();
        switch (d) {
            case FALL -> {
                // A cliff, and somebody beside it, upside down.
                p.moveTo(x - 58, y - 22);
                p.lineTo(x - 24, y - 22.5);
                p.lineTo(x - 26, y - 6);
                p.lineTo(x - 23, y + 8);
                p.lineTo(x - 25, y + 24);
                p.lineTo(x + 50, y + 25);
                p.moveTo(x + 6, y + 6);
                p.lineTo(x + 9, y - 9);
                p.lineTo(x + 2, y - 19);
                p.moveTo(x + 9, y - 9);
                p.lineTo(x + 17, y - 18);
                p.moveTo(x + 7, y);
                p.lineTo(x - 4, y + 7);
                p.moveTo(x + 7, y);
                p.lineTo(x + 19, y + 5);
                g.draw(p);
                g.draw(new java.awt.geom.Ellipse2D.Double(x + 1.5, y + 6, 8.5, 8.5));
                for (int k = 0; k < 3; k++) {
                    g.draw(new Line2D.Double(x + 26 + k * 6, y - 22 + k * 3, x + 26 + k * 6, y - 10 + k * 3));
                }
            }
            case ROOM -> {
                p.moveTo(x - 38, y + 23);
                p.lineTo(x - 37, y - 12);
                p.lineTo(x, y - 25);
                p.lineTo(x + 38, y - 11);
                p.lineTo(x + 37, y + 23);
                p.closePath();
                p.moveTo(x + 16, y + 23);
                p.lineTo(x + 16, y + 2);
                p.lineTo(x + 28, y + 2);
                p.lineTo(x + 28, y + 23);
                g.draw(p);
                g.setColor(new Color(0x4f9a4a));
                int[][] at = {{-30, 12}, {-22, -4}, {-14, 15}, {-8, 2}, {-2, -12}, {4, 10}, {8, -5}, {-26, 2}, {22, -8}, {-12, -10}};
                for (int[] a : at) {
                    g.fill(new Rectangle2D.Double(x + a[0], y + a[1], 3.6, 3.6));
                }
            }
            case BREATH -> {
                for (int k = 0; k < 4; k++) {
                    double a = x - 36 + k * 22;
                    boolean up = k % 2 == 1;
                    p.moveTo(a, y + 21);
                    p.curveTo(a - 9, y + 8, a + 9, y - 6, a, y - 20);
                    double e = up ? y - 20 : y + 21;
                    double s = up ? 7 : -7;
                    p.moveTo(a - 5, e + s);
                    p.lineTo(a, e);
                    p.lineTo(a + 5, e + s);
                }
                g.draw(p);
            }
            case ARROW, ARROW_LEFT -> {
                int to = d == Doodle.ARROW ? 1 : -1;
                p.moveTo(x - 48 * to, y + 2);
                p.curveTo(x - 20 * to, y - 8, x + 14 * to, y + 8, x + 46 * to, y - 1);
                p.moveTo(x + 32 * to, y - 12);
                p.lineTo(x + 47 * to, y - 1);
                p.lineTo(x + 34 * to, y + 11);
                g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(p);
            }
            case LIFT -> {
                p.moveTo(x - 9, y - 25);
                p.lineTo(x - 9, y - 1);
                p.moveTo(x + 9, y - 25);
                p.lineTo(x + 9, y - 1);
                p.append(new Rectangle2D.Double(x - 16, y - 1, 32, 20), false);
                p.moveTo(x - 16, y + 9);
                p.lineTo(x + 16, y + 9);
                p.moveTo(x + 32, y - 14);
                p.lineTo(x + 32, y + 14);
                p.moveTo(x + 27, y + 8);
                p.lineTo(x + 32, y + 14);
                p.lineTo(x + 37, y + 8);
                g.draw(p);
            }
        }
    }

    // ------------------------------------------------------------------ the ledger's pages

    /** What lies open in the ledger: many hands, too close to read, and what they drew. In the book's own units. */
    static Pixmap ledger() {
        BufferedImage im = new BufferedImage(1448, 834, BufferedImage.TYPE_INT_ARGB);
        double k = 1448 / (2 * BookPainter.PAGE);
        int square = 4;
        BufferedImage rough = new BufferedImage(im.getWidth() / square, im.getHeight() / square + 1, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rough.getHeight(); y++) {
            for (int x = 0; x < rough.getWidth(); x++) {
                double d = Math.abs(x + 0.5 - rough.getWidth() / 2.0) / (rough.getWidth() / 2.0);
                rough.setRGB(x, y, 0xff000000 | BookPainter.mix(0xe6d8b6, 0x8d7a56, Math.exp(-d * 16) * 0.8 + Math.pow(d, 9) * 0.25));
            }
        }
        BookPainter.grain(rough);
        Graphics2D g = pen(im);
        g.drawImage(rough, 0, 0, rough.getWidth() * square, rough.getHeight() * square, null);
        g.scale(k, k);
        Random dice = new Random(11);
        Creature[] drawn = {Creature.GOAT, Creature.LIMPET, Creature.GLIDER, Creature.STILTWALKER};
        int[] inks = {0x33261a, 0x24406b, 0x6b2a2a, 0x2f4a33};
        for (int side = 0; side < 2; side++) {
            double x0 = side * BookPainter.PAGE + 26;
            double y = 34;
            for (int part = 0; part < 4; part++) {
                int ink = inks[dice.nextInt(4)];
                boolean picture = (part + side) % 2 == 0;
                if (picture) {
                    int w = (int) (130 * k);
                    sketch(g, k, Sketch.of(drawn[side * 2 + part / 2], w, (int) (96 * k)), w, x0 + (part == 0 ? 0 : 290), y);
                }
                for (int line = 0; line < 6; line++) {
                    double from = x0 + (picture && part == 0 ? 146 : 0);
                    double to = x0 + 430 - (picture && part != 0 ? 150 : 0) - (line == 5 ? 60 + dice.nextInt(120) : dice.nextInt(26));
                    scribble(g, dice, ink, from, to, y + 14 + line * 18);
                }
                y += 126;
            }
        }
        g.dispose();
        return BookPainter.pixels(im);
    }

    private static void sketch(Graphics2D g, double k, int[] argb, int wide, double x, double y) {
        BufferedImage im = new BufferedImage(wide, argb.length / wide, BufferedImage.TYPE_INT_ARGB);
        im.setRGB(0, 0, wide, im.getHeight(), argb, 0, wide);
        AffineTransform at = AffineTransform.getTranslateInstance(x, y);
        at.scale(1 / k, 1 / k);
        g.drawImage(im, at, null);
    }

    private static void scribble(Graphics2D g, Random dice, int ink, double from, double to, double y) {
        g.setColor(new Color(ink >> 16 & 255, ink >> 8 & 255, ink & 255, 205));
        g.setStroke(new BasicStroke(1.35f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double x = from;
        while (x < to) {
            double end = Math.min(to, x + 14 + dice.nextInt(44));
            Path2D p = new Path2D.Double();
            p.moveTo(x, y);
            while (x < end) {
                double up = dice.nextInt(5) == 0 ? 10 : 4.5;
                p.quadTo(x + 1.6, y - up, x + 3.4, y - dice.nextDouble() * 1.5);
                x += 3.4;
            }
            g.draw(p);
            x += 7;
        }
    }
}
