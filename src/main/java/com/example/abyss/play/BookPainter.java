package com.example.abyss.play;

import com.badlogic.gdx.graphics.Pixmap;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Haven;
import com.example.abyss.item.Journal;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Ledger;
import com.example.abyss.item.Rarity;
import com.example.abyss.life.Sketch;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Paints the open knowledge book as a picture, and says where on it everything is. The paper and the slips are made of squares, as all else is of
 * cubes; the ink is fine enough to be read. It has a thread of its own ({@link BookView}) and keeps no hold on anything the game changes.
 */
final class BookPainter {

    static {
        System.setProperty("java.awt.headless", "true"); // pictures only, no windows
    }

    /** All of it, in units of the drawing: the flags above, the book, and the slips to its right. */
    static final double WIDE = 1172, HIGH = 620;
    static final double FLAGS = 27;
    static final double LEFT = 15, TOP = FLAGS + 15, PAGE = 482.5, PAPER = 556;
    private static final double PAD = 22, HEAD = 40, FOOT = 46;
    private static final double INNER = PAGE - 2 * PAD;
    static final double FOLD = 58;
    private static final int INK = 0x33261a, MINE = 0x24406b, THEIRS = 0x6b2a2a, SHEET = 0xeadfc3;
    private static final double ROOM = PAPER - 18 - HEAD - FOOT;
    /** What a free line for a note takes. */
    private static final double BLANK = 34;

    /** What can be clicked. */
    enum What {SLIP, FLAG, BACK, ON, WORD, LINE, PAGE}

    /**
     * Somewhere on the picture, in pixels.
     *
     * @param key a slip, a line, or the page a note would stand on
     * @param nr  a word's place in its line, or the double page a flag is on
     */
    record Box(What what, String key, int nr, double x, double y, double w, double h) {
        boolean has(double px, double py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }
    }

    /**
     * Everything the picture is to show.
     *
     * @param page    which double page is open; the last if there aren't so many
     * @param pen     the line that is being written on, or the page a new note is being written on, or null
     * @param writing what has been written of it so far
     * @param cut     the line a stroke is being drawn through, from one word to another; or null
     */
    record Scene(double scale, String owner, List<Pages.Slip> slips, String at, List<Pages.Group> groups, int page, String pen, String writing, String cut, int from, int to) {
    }

    /** The picture. Whoever gets it disposes of the pixels. */
    record Drawn(Scene scene, Pixmap pixels, List<Box> boxes, int page, int sheets, double[] caret) {
    }

    private record Fonts(Font head, Font small, Font name, Font text, Font hint, Font hand, Font note, Font slip, Font sub) {
    }

    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
    private final Fonts fonts = fonts();
    private final Map<String, int[]> sketches = new HashMap<>();
    private double sketched;
    private List<Box> boxes;
    private double[] caret;
    private double k;

    private static Fonts fonts() {
        Font serif = first(Font.SERIF, "Georgia", "DejaVu Serif", "Liberation Serif");
        Font hand = first(Font.SERIF, "Segoe Print", "Bradley Hand ITC", "Ink Free", "Comic Neue");
        if (hand.getFamily().equals(new Font(Font.SERIF, Font.PLAIN, 1).getFamily())) {
            hand = hand.deriveFont(Font.ITALIC);
        }
        return new Fonts(serif.deriveFont(Font.ITALIC, 25f), serif.deriveFont(Font.ITALIC, 16f), serif.deriveFont(Font.BOLD, 16.5f), serif.deriveFont(14.5f), serif.deriveFont(17f),
                hand.deriveFont(14.5f), hand.deriveFont(17f), hand.deriveFont(15f), hand.deriveFont(12f));
    }

    static Font first(String or, String... names) {
        Set<String> there = Set.copyOf(Arrays.asList(java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String n : names) {
            if (there.contains(n)) {
                return new Font(n, Font.PLAIN, 12);
            }
        }
        return new Font(or, Font.PLAIN, 12);
    }

    // ------------------------------------------------------------------ all of it

    Drawn paint(Scene s) {
        k = s.scale;
        if (sketched != k) {
            sketches.clear();
            sketched = k;
        }
        boxes = new ArrayList<>();
        caret = null;
        List<Pages.Leaf> leaves = Pages.leaves(s.groups, ROOM, BLANK, new Pages.Measure() {
            @Override
            public double row(Pages.Row r) {
                return high(r, s);
            }

            @Override
            public double note(Pages.Note n) {
                return Flow.of(n.words(), s, n.key(), fonts.note, fonts.note, INNER - 14).lines * 27 + 5 + (camp(n.key()) ? CAMP : 0);
            }
        });
        int sheets = Math.max(1, leaves.size() / 2);
        int page = Math.clamp(s.page, 0, sheets - 1);
        BufferedImage image = new BufferedImage((int) Math.ceil(WIDE * k), (int) Math.ceil(HIGH * k), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        List<double[]> flags = flags(leaves, page);
        // In squares, and then as large as it is.
        int square = Math.max(2, (int) Math.round(k * 1.6));
        BufferedImage rough = new BufferedImage(image.getWidth() / square + 1, image.getHeight() / square + 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D r = rough.createGraphics();
        r.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        r.scale(k / square, k / square);
        book(r, s, leaves, flags);
        r.dispose();
        grain(rough);
        g.drawImage(rough, 0, 0, rough.getWidth() * square, rough.getHeight() * square, null);
        g.scale(k, k);
        labels(g, s);
        for (int side = 0; side < 2 && page * 2 + side < leaves.size(); side++) {
            Pages.Leaf l = leaves.get(page * 2 + side);
            if (l != null) {
                leaf(g, s, l, LEFT + side * PAGE + PAD);
            }
        }
        if (page + 1 < sheets) {
            box(What.ON, "", page + 1, LEFT + 2 * PAGE - FOLD - 62, TOP + PAPER - FOLD, FOLD + 62, FOLD);
            AffineTransform was = g.getTransform();
            g.rotate(Math.toRadians(-4), LEFT + 2 * PAGE - FOLD - 40, TOP + PAPER - 20);
            g.setColor(new Color(INK));
            g.setFont(fonts.note);
            float x = (float) (LEFT + 2 * PAGE - FOLD - 68);
            float y = (float) (TOP + PAPER - 17);
            g.drawString("over", x, y);
            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(x + 42, y - 5, x + 58, y - 5));
            g.draw(new Line2D.Double(x + 53, y - 9, x + 58, y - 5));
            g.draw(new Line2D.Double(x + 53, y - 1, x + 58, y - 5));
            g.setTransform(was);
        }
        if (page > 0) {
            box(What.BACK, "", page - 1, LEFT, TOP + PAPER - FOLD, FOLD, FOLD);
        }
        g.dispose();
        // What lies over something else is found first.
        boxes.sort(java.util.Comparator.comparingInt(b -> switch (b.what) {
            case ON, BACK, SLIP, FLAG -> 0;
            case WORD -> 1;
            case LINE -> 2;
            case PAGE -> 3;
        }));
        return new Drawn(s, pixels(image), boxes, page, sheets, caret);
    }

    static Pixmap pixels(BufferedImage image) {
        int[] argb = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        Pixmap p = new Pixmap(image.getWidth(), image.getHeight(), Pixmap.Format.RGBA8888);
        java.nio.IntBuffer out = p.getPixels().order(java.nio.ByteOrder.BIG_ENDIAN).asIntBuffer();
        for (int i = 0; i < argb.length; i++) {
            argb[i] = argb[i] << 8 | argb[i] >>> 24;
        }
        out.put(argb);
        p.getPixels().order(java.nio.ByteOrder.nativeOrder());
        return p;
    }

    private void box(What what, String key, int nr, double x, double y, double w, double h) {
        boxes.add(new Box(what, key, nr, x * k, y * k, w * k, h * k));
    }

    // ------------------------------------------------------------------ leather and paper

    /** Where each rarity's flag stands: its double page, its place, its colour. */
    private static List<double[]> flags(List<Pages.Leaf> leaves, int page) {
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < leaves.size(); i++) {
            Pages.Leaf l = leaves.get(i);
            if (l != null && l.first() && l.group().rarity() != null) {
                // On the side of the book its page is on just now.
                boolean left = i / 2 < page || i / 2 == page && i % 2 == 0;
                out.add(new double[]{i / 2, LEFT + (left ? 0 : PAGE) + 24 + out.size() * 36, l.group().rarity().ordinal()});
            }
        }
        if (out.size() < 2) {
            out.clear(); // there is nowhere else to go
        }
        return out;
    }

    static int ink(Rarity r) {
        return switch (r) {
            case COMMON -> 0xf4f1e8;
            case RARE -> 0x58c052;
            case UNIQUE -> 0x9a5ad0;
            case LEGENDARY -> 0xe0b13a;
        };
    }

    private void book(Graphics2D g, Scene s, List<Pages.Leaf> leaves, List<double[]> flags) {
        for (double[] f : flags) {
            int c = mix(ink(Rarity.values()[(int) f[2]]), 0xcbb48a, 0.45);
            AffineTransform was = g.getTransform();
            g.rotate(Math.toRadians(((int) f[1] / 36 & 1) == 0 ? -2 : 1.5), f[1] + 13, TOP);
            g.setPaint(new GradientPaint(0, (float) TOP - 24, new Color(c), 0, (float) TOP, new Color(mix(c, 0, 0.25))));
            g.fill(new RoundRectangle2D.Double(f[1], TOP - 24, 27, 30, 4, 4));
            g.setTransform(was);
            box(What.FLAG, "", (int) f[0], f[1] - 4, 0, 35, TOP);
        }
        slips(g, s, false);
        double w = 2 * PAGE;
        g.setColor(new Color(SHEET));
        g.fill(new Rectangle2D.Double(LEFT, TOP, w, PAPER));
        // Darker towards the edges, and into the fold.
        Color edge = new Color(168, 131, 70, 62);
        Color inner = new Color(168, 131, 70, 0);
        float l = (float) LEFT;
        float t = (float) TOP;
        float r = (float) (LEFT + w);
        float b = (float) (TOP + PAPER);
        g.setPaint(new GradientPaint(0, t, edge, 0, t + 40, inner));
        g.fill(new Rectangle2D.Double(LEFT, TOP, w, 40));
        g.setPaint(new GradientPaint(0, b, edge, 0, b - 40, inner));
        g.fill(new Rectangle2D.Double(LEFT, b - 40, w, 40));
        g.setPaint(new GradientPaint(l, 0, edge, l + 40, 0, inner));
        g.fill(new Rectangle2D.Double(LEFT, TOP, 40, PAPER));
        g.setPaint(new GradientPaint(r, 0, edge, r - 40, 0, inner));
        g.fill(new Rectangle2D.Double(r - 40, TOP, 40, PAPER));
        float spine = (float) (LEFT + PAGE);
        Color none = new Color(0x5a, 0x3d, 0x24, 0);
        Color fold = new Color(0x5a, 0x3d, 0x24, 78);
        g.setPaint(new GradientPaint(spine - 58, 0, none, spine, 0, fold));
        g.fill(new Rectangle2D.Double(spine - 58, TOP, 58, PAPER));
        g.setPaint(new GradientPaint(spine, 0, fold, spine + 58, 0, none));
        g.fill(new Rectangle2D.Double(spine, TOP, 58, PAPER));
        slips(g, s, true);
    }

    private static final int[] SLIPS = {0xc9a985, 0xb9b98f, 0xcdb482, 0xd6c08d};

    private static boolean chosen(Scene s, Pages.Slip p) {
        return p.id().equals(s.at) || p.id().equals(Pages.ARTIFACTS) && (Pages.UTILITY.equals(s.at) || Pages.AUGMENTS.equals(s.at) || Pages.LIGHTS.equals(s.at));
    }

    /** Where a slip is: x, y, width, height. Each is stuck to the page's edge. */
    private List<double[]> places(Scene s) {
        List<double[]> out = new ArrayList<>();
        double y = TOP + 9;
        for (Pages.Slip p : s.slips) {
            boolean on = chosen(s, p);
            Font f = font(p);
            double h = p.small() ? 23 : 37;
            double wide = f.getStringBounds(p.label(), CONTEXT).getWidth();
            double pad = p.small() ? 9 : 13;
            out.add(new double[]{LEFT + 2 * PAGE + 1, y, (on ? 26 : 16) + wide + pad, h, on ? 26 : 16});
            y += p.small() ? h + 2 : h - 0.5;
        }
        return out;
    }

    private Font font(Pages.Slip p) {
        return p.small() ? fonts.sub : fonts.slip;
    }

    private void slips(Graphics2D g, Scene s, boolean on) {
        List<double[]> places = places(s);
        for (int i = 0; i < places.size(); i++) {
            Pages.Slip p = s.slips.get(i);
            if (chosen(s, p) != on) {
                continue;
            }
            double[] at = places.get(i);
            // One that is open is of a piece with the page; the others come out from under it.
            double x = on ? at[0] - 5 : at[0] - 6;
            double r = at[0] + at[2];
            double bottom = at[1] + at[3];
            double lean = p.small() ? 0 : (i * 7 % 5 - 2) * 0.35;
            int c = on ? SHEET : p.small() ? 0xd3b591 : SLIPS[i % SLIPS.length];
            AffineTransform was = g.getTransform();
            g.rotate(Math.toRadians(lean), at[0], at[1] + at[3] / 2);
            g.setColor(new Color(0, 0, 0, 60));
            g.fill(shape(x + 2, at[1] + 2.5, r + 1.5, bottom + 2.5, p.small()));
            g.setColor(new Color(c));
            g.fill(shape(x, at[1], r, bottom, p.small()));
            if (!on) {
                g.setPaint(new GradientPaint((float) at[0] + 4, 0, new Color(0, 0, 0, 90), (float) at[0] + 13, 0, new Color(0, 0, 0, 0)));
                g.fill(shape(x, at[1], r, bottom, p.small()));
            }
            g.setTransform(was);
        }
    }

    private static Path2D shape(double x, double y, double r, double b, boolean small) {
        double c = small ? 5 : 9;
        Path2D p = new Path2D.Double();
        p.moveTo(x, y);
        p.lineTo(r - c, y);
        p.quadTo(r, y, r, y + c * 0.7);
        p.lineTo(r - 1, b - c);
        p.quadTo(r - 1, b, r - 1 - c * 0.8, b);
        p.lineTo(x, b);
        p.closePath();
        return p;
    }

    private void labels(Graphics2D g, Scene s) {
        List<double[]> places = places(s);
        for (int i = 0; i < places.size(); i++) {
            Pages.Slip p = s.slips.get(i);
            double[] at = places.get(i);
            Font f = font(p);
            boolean on = chosen(s, p);
            g.setFont(on && p.small() ? f.deriveFont(Font.BOLD) : f);
            g.setColor(new Color(INK));
            float y = (float) (at[1] + at[3] / 2 + f.getSize2D() * 0.36);
            g.drawString(p.label(), (float) (at[0] + at[4]), y);
            if (on && !p.small()) {
                g.setStroke(new BasicStroke(1.4f));
                g.draw(new Line2D.Double(at[0] + at[4], y + 5, at[0] + at[2] - 13, y + 4.4));
            }
            box(What.SLIP, p.id(), 0, at[0] - 8, at[1], at[2] + 8, at[3]);
        }
    }

    static int mix(int a, int b, double t) {
        int out = 0;
        for (int i = 0; i <= 16; i += 8) {
            out |= (int) Math.round((a >> i & 255) * (1 - t) + (b >> i & 255) * t) << i;
        }
        return out;
    }

    /** No two squares of it quite alike. */
    static void grain(BufferedImage im) {
        int[] c = ((DataBufferInt) im.getRaster().getDataBuffer()).getData();
        int w = im.getWidth();
        for (int i = 0; i < c.length; i++) {
            if (c[i] >>> 24 == 0) {
                continue;
            }
            int h = (i % w) * 374761393 + (i / w) * 668265263;
            h = (h ^ h >>> 13) * 1274126177;
            double by = 1 + ((h >>> 16 & 255) / 255.0 - 0.5) * 0.045;
            int out = c[i] & 0xff000000;
            for (int k = 0; k <= 16; k += 8) {
                out |= (int) Math.clamp((c[i] >> k & 255) * by, 0, 255) << k;
            }
            c[i] = out;
        }
    }

    // ------------------------------------------------------------------ what stands on a page

    private void leaf(Graphics2D g, Scene s, Pages.Leaf l, double x) {
        double y = TOP + 18;
        Pages.Group group = l.group();
        double at = x;
        if (group.rarity() != null) {
            double b = l.first() ? 14 : 10;
            RoundRectangle2D mark = new RoundRectangle2D.Double(x, y + (l.first() ? 8 : 9), b, b, 4, 4);
            g.setColor(new Color(ink(group.rarity())));
            g.fill(mark);
            g.setColor(new Color(INK));
            g.setStroke(new BasicStroke(1.5f));
            g.draw(mark);
            at += b + 9;
        }
        g.setFont(l.first() ? fonts.head : fonts.small);
        g.setColor(alpha(INK, l.first() ? 1 : 0.72));
        g.drawString(group.head(), (float) at, (float) (y + (l.first() ? 23 : 19)));
        y += HEAD;
        for (int i = 0; i < l.rows().size(); i++) {
            Pages.Row r = l.rows().get(i);
            double high = high(r, s);
            row(g, s, r, x, y, high);
            y += high;
            if (!r.hint()) {
                g.setColor(alpha(INK, 0.18));
                g.setStroke(new BasicStroke(1));
                g.draw(new Line2D.Double(x, y - 0.5, x + INNER, y - 0.5));
            }
        }
        double top = y;
        y += l.rows().isEmpty() ? 0 : 8;
        for (int i = 0; i < l.notes().size(); i++) {
            Pages.Note n = l.notes().get(i);
            Flow f = Flow.of(n.words(), s, n.key(), fonts.note, fonts.note, INNER - 14);
            AffineTransform was = g.getTransform();
            double in = i % 2 == 0 ? 0 : 11;
            g.rotate(Math.toRadians(i % 2 == 0 ? -0.6 : 0.45), x, y + 20);
            words(g, s, f, n.key(), n.words(), x + in, y + 20, 27);
            if (camp(n.key())) {
                camp(g, n.key(), x + INNER / 2.0, y + f.lines * 27 + CAMP / 2.0);
                y += CAMP;
            }
            g.setTransform(was);
            y += f.lines * 27 + 5;
        }
        boolean pens = group.page().equals(s.pen) && l.blank();
        if (pens) {
            Flow f = Flow.of(List.of(), s, group.page(), fonts.note, fonts.note, INNER - 14);
            words(g, s, f, null, List.of(), x, y + 20, 27);
        } else if (l.blank()) {
            g.setFont(fonts.note);
            g.setColor(alpha(INK, 0.45));
            g.drawString("write here…", (float) x, (float) y + 20);
        }
        if (l.blank()) {
            box(What.PAGE, group.page(), 0, x - PAD, top, PAGE, TOP + PAPER - top);
        }
    }

    /** How high the drawing is of one of the town's camps. */
    private static final int CAMP = 66;

    private static boolean camp(String note) {
        return note.equals(Ledger.STOVEPIPE) || note.equals(Ledger.LOW_LAMP);
    }

    /** One of the town's camps as somebody drew it who has been there: what to look for on the way, and what stands at the end of it. */
    private static void camp(Graphics2D g, String note, double x, double y) {
        g.setColor(alpha(INK, 0.85));
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D p = new Path2D.Double();
        // The rock over it, and the ground.
        p.moveTo(x - 20, y - 27);
        p.curveTo(x + 10, y - 30, x + 40, y - 24, x + 74, y - 27);
        p.curveTo(x + 86, y - 14, x + 80, y + 4, x + 88, y + 25);
        p.moveTo(x - 92, y + 27);
        p.curveTo(x - 50, y + 23, x + 20, y + 28, x + 88, y + 25);
        if (note.equals(Ledger.STOVEPIPE)) {
            // A hut, and its pipe with the smoke going up past the rock.
            p.moveTo(x + 14, y + 25);
            p.lineTo(x + 14, y + 2);
            p.lineTo(x + 38, y - 9);
            p.lineTo(x + 66, y + 3);
            p.lineTo(x + 66, y + 24);
            p.moveTo(x + 32, y + 25);
            p.lineTo(x + 32, y + 9);
            p.lineTo(x + 43, y + 9);
            p.lineTo(x + 43, y + 25);
            p.moveTo(x + 21, y - 1);
            p.lineTo(x + 21, y - 15);
            p.moveTo(x + 26, y - 4);
            p.lineTo(x + 26, y - 15);
            p.moveTo(x + 23, y - 18);
            p.curveTo(x + 14, y - 22, x + 4, y - 14, x - 6, y - 20);
        } else {
            // A house on posts, its lamp hung out before it; and Biscuit.
            p.moveTo(x + 10, y + 12);
            p.lineTo(x + 70, y + 12);
            p.lineTo(x + 70, y - 6);
            p.lineTo(x + 40, y - 17);
            p.lineTo(x + 10, y - 6);
            p.closePath();
            for (int k = 0; k < 4; k++) {
                p.moveTo(x + 14 + k * 17, y + 12);
                p.lineTo(x + 13 + k * 17, y + 25);
            }
            p.moveTo(x + 10, y - 5);
            p.lineTo(x - 4, y - 7);
            p.lineTo(x - 4, y - 1);
            g.draw(new java.awt.geom.Ellipse2D.Double(x - 8, y - 1, 8, 9));
            for (int k = 0; k < 5; k++) {
                double a = Math.PI * (0.1 + 0.2 * k);
                g.draw(new Line2D.Double(x - 4 - 8 * Math.cos(a), y + 4 + 8 * Math.sin(a), x - 4 - 12 * Math.cos(a), y + 4 + 12 * Math.sin(a)));
            }
        }
        // The poles along the path, each with its rag.
        for (int k = 0; k < 4; k++) {
            double px = x - 84 + k * 21;
            double high = 24 - k * 2.5;
            p.moveTo(px, y + 26);
            p.lineTo(px + 1.5, y + 26 - high);
        }
        g.draw(p);
        g.setColor(new Color(0xb0402c));
        for (int k = 0; k < 4; k++) {
            double px = x - 82.5 + k * 21;
            double top = y + 2 + k * 2.5;
            Path2D rag = new Path2D.Double();
            rag.moveTo(px, top);
            rag.lineTo(px + 9, top + 2 + k % 2);
            rag.lineTo(px + 7, top + 6);
            rag.lineTo(px, top + 5);
            rag.closePath();
            g.fill(rag);
        }
    }

    private static Color alpha(int rgb, double a) {
        return new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) Math.round(a * 255));
    }

    private static double wide(Pages.Row r) {
        return r.light() != null ? 74 : r.hint() ? 0 : r.large() ? 126 : 92;
    }

    private Flow flow(Pages.Row r, Scene s) {
        return r.hint() ? Flow.of(r.words(), s, r.key(), fonts.hint, fonts.note, INNER - wide(r)) : Flow.of(r.words(), s, r.key(), fonts.text, fonts.hand, INNER - wide(r));
    }

    private double high(Pages.Row r, Scene s) {
        int lines = flow(r, s).lines;
        return r.light() != null ? Math.max(62, lines * 23 + 12) : r.hint() ? lines * 23 + 9 : r.large() ? Math.max(92, 34 + lines * 20) : Math.max(58, 32 + lines * 19);
    }

    private void row(Graphics2D g, Scene s, Pages.Row r, double x, double y, double high) {
        Flow f = flow(r, s);
        if (r.hint()) {
            double in = wide(r);
            if (r.light() != null) {
                light(g, r.light().rarity, x + 31, y + high / 2 + 7);
            }
            words(g, s, f, r.key(), r.words(), x + in, in == 0 ? y + 17 : y + (high - f.lines * 23) / 2 + 17, 23);
            box(What.LINE, r.key(), 0, x + in, y, INNER - in, high);
            return;
        }
        double w = r.large() ? 112 : 78;
        double h = r.large() ? 84 : 52;
        AffineTransform was = g.getTransform();
        int pw = (int) Math.round(w * k);
        int ph = (int) Math.round(h * k);
        int[] ink = sketches.computeIfAbsent(r.key(), q -> r.kind() != null ? Sketch.of(r.kind(), pw, ph) : r.creature() != null ? Sketch.of(r.creature(), pw, ph) : haven(r.haven(), pw, ph));
        BufferedImage im = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
        im.setRGB(0, 0, pw, ph, ink, 0, pw);
        g.setTransform(new AffineTransform());
        g.drawImage(im, (int) Math.round(x * k), (int) Math.round((y + (high - h) / 2) * k), null);
        g.setTransform(was);
        double text = x + wide(r);
        double lines = r.words().isEmpty() && !r.key().equals(s.pen) ? 0 : f.lines;
        double step = r.large() ? 20 : 19;
        double top = y + (high - 19 - lines * step) / 2;
        g.setFont(fonts.name);
        g.setColor(new Color(INK));
        g.drawString(r.name(), (float) text, (float) top + 14);
        words(g, s, f, r.key(), r.words(), text, top + 14 + step, step);
        box(What.LINE, r.key(), 0, text, y, INNER - wide(r), high);
    }

    /** Somebody's drawing of a find that could be anything, with its light: rising off it, or, for the blue, sinking in. Null is the blue. */
    private static void light(Graphics2D g, Rarity rarity, double x, double y) {
        Color ink = new Color(INK);
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D lump = new Path2D.Double();
        lump.moveTo(x - 12, y + 8);
        lump.lineTo(x - 9, y + 1);
        lump.lineTo(x - 2, y - 1);
        lump.lineTo(x + 3, y + 2);
        lump.lineTo(x + 13, y + 3);
        lump.lineTo(x + 11, y + 9);
        lump.closePath();
        g.setColor(alpha(INK, 0.16));
        g.fill(lump);
        g.setColor(ink);
        g.draw(lump);
        int n = rarity == null ? 6 : 5 + rarity.ordinal();
        for (int i = 0; i < n; i++) {
            double a = Math.PI * (1.08 + 0.84 * i / (n - 1));
            double far = 18 + i * 7 % 4 * 3.2;
            double px = x + Math.cos(a) * far * 1.05;
            double py = y + 3 + Math.sin(a) * far;
            // The stroke behind it shows which way it goes.
            double back = rarity == null ? 8 : -8;
            g.setColor(alpha(INK, 0.55));
            g.draw(new Line2D.Double(px, py, px + Math.cos(a) * back, py + Math.sin(a) * back));
            double d = 5.5 - i % 3 * 0.8;
            Rectangle2D speck = new Rectangle2D.Double(px - d / 2, py - d / 2, d, d);
            g.setColor(new Color(rarity == null ? 0x3f8fe6 : ink(rarity)));
            g.fill(speck);
            g.setColor(ink);
            g.draw(speck);
        }
    }

    /** Writes a line's words where they have come to stand, with strokes through those that are crossed out. */
    private void words(Graphics2D g, Scene s, Flow f, String key, List<Journal.Word> words, double x, double y, double step) {
        int a = Math.min(s.from, s.to);
        int b = Math.max(s.from, s.to);
        for (Placed p : f.placed) {
            double px = x + p.x;
            double py = y + p.line * step;
            boolean mine = p.who.equals(s.owner);
            g.setFont(p.font);
            g.setColor(new Color(p.who.equals(Journal.PRINT) ? INK : mine ? MINE : THEIRS));
            boolean cutting = key != null && key.equals(s.cut) && p.nr >= a && p.nr <= b;
            if (cutting) {
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
            }
            g.drawString(p.text, (float) px, (float) py);
            g.setComposite(AlphaComposite.SrcOver);
            if (p.nr < 0) {
                continue;
            }
            if (words.get(p.nr).cut() || cutting) {
                boolean on = joined(f, words, p, key, s, a, b);
                g.setColor(new Color(MINE));
                g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                double up = p.font.getSize2D() * 0.3;
                double end = px + p.wide + (on ? p.font.getSize2D() * 0.3 : 0);
                double wave = (p.nr * 37 % 5 - 2) * 0.35;
                g.draw(new Line2D.Double(px - 1, py - up + wave, end + 1, py - up - wave));
            }
            box(What.WORD, key, p.nr, px - 2, py - step * 0.78, p.wide + 6, step);
        }
        if (f.caret != null) {
            caret = new double[]{(x + f.caret[0]) * k, (y + f.caret[1] * step - 14) * k, 18 * k};
        }
    }

    /** Whether the stroke goes on to the next word. */
    private static boolean joined(Flow f, List<Journal.Word> words, Placed p, String key, Scene s, int a, int b) {
        int n = p.nr + 1;
        if (n >= words.size() || f.placed.stream().noneMatch(q -> q.nr == n && q.line == p.line)) {
            return false;
        }
        return words.get(n).cut() || key.equals(s.cut) && n >= a && n <= b;
    }

    // ------------------------------------------------------------------ rows of words

    /** A word in its place: how far along, and on which line. {@code nr} is -1 for what isn't one of the line's words. */
    private record Placed(String text, String who, Font font, int nr, double x, int line, double wide) {
    }

    /** Words set in lines so wide, with what is being written after them. */
    private static final class Flow {
        final List<Placed> placed = new ArrayList<>();
        int lines = 1;
        double[] caret;
        private double x;
        private final double wide;

        private Flow(double wide) {
            this.wide = wide;
        }

        static Flow of(List<Journal.Word> words, Scene s, String key, Font print, Font hand, double wide) {
            Flow f = new Flow(wide);
            for (int i = 0; i < words.size(); i++) {
                Journal.Word w = words.get(i);
                f.add(w.text(), w.who(), w.who().equals(Journal.PRINT) ? print : hand, i);
                boolean ends = i + 1 == words.size() || words.get(i + 1).id() != w.id();
                if (ends && !w.who().equals(Journal.PRINT) && !w.who().equals(s.owner)) {
                    f.add("– " + w.who(), w.who(), hand.deriveFont(hand.getSize2D() * 0.85f), -1);
                }
            }
            if (key != null && key.equals(s.pen)) {
                for (String w : s.writing.split(" ")) {
                    if (!w.isEmpty()) {
                        f.add(w, s.owner, hand, -1);
                    }
                }
                double end = f.x == 0 ? 0 : f.x - (s.writing.endsWith(" ") || s.writing.isEmpty() ? 0 : space(hand));
                f.caret = new double[]{end, f.lines - 1};
            }
            return f;
        }

        private static double space(Font f) {
            return f.getSize2D() * 0.3;
        }

        private void add(String text, String who, Font font, int nr) {
            double w = font.getStringBounds(text, CONTEXT).getWidth();
            if (x > 0 && x + w > wide) {
                x = 0;
                lines++;
            }
            placed.add(new Placed(text, who, font, nr, x, lines - 1, w));
            x += w + space(font);
        }
    }

    // ------------------------------------------------------------------ the corner

    /** A corner of the page that has lifted, and the page after it under that. */
    static Pixmap corner(boolean back) {
        int n = 26;
        Pixmap p = new Pixmap(n, n, Pixmap.Format.RGBA8888);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                double t = (x + y) / (2.0 * (n - 1));
                int c = t < 0.42 ? mix(0xf8f0db, 0xe4d5ad, t / 0.42) : t < 0.495 ? mix(0xe4d5ad, 0xa08a58, (t - 0.42) / 0.075) : t < 0.53 ? 0xc9b688 : mix(0xc9b688, 0xddcfa9, (t - 0.53) / 0.47);
                p.drawPixel(back ? n - 1 - x : x, y, c << 8 | 0xff);
            }
        }
        return p;
    }

    /** A shelter's drawing, as {@link Sketch} gives those of things. */
    private static int[] haven(Haven h, int width, int height) {
        BufferedImage im = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale((double) width / HavenSketch.WIDE, (double) height / HavenSketch.HIGH);
        HavenSketch.draw(g, h, HavenSketch.WIDE / 2.0, HavenSketch.HIGH / 2.0);
        g.dispose();
        return im.getRGB(0, 0, width, height, null, 0, width);
    }

    /** What an entry's drawing is of, for tests. */
    static boolean draws(Kind k) {
        return Arrays.stream(Sketch.of(k, 78, 52)).anyMatch(c -> c >>> 24 > 60);
    }

    static boolean draws(Creature c) {
        return Arrays.stream(Sketch.of(c, 112, 84)).anyMatch(i -> i >>> 24 > 60);
    }

    static boolean draws(Haven h) {
        return Arrays.stream(haven(h, HavenSketch.WIDE, HavenSketch.HIGH)).anyMatch(i -> i >>> 24 > 60);
    }
}
