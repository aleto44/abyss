package com.example.abyss.play;

import com.badlogic.gdx.graphics.Pixmap;
import com.example.abyss.item.Party;
import com.example.abyss.play.Shelf.Book;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Paints what is written in and on the books of the {@link Shelf}: the first two pages of one, and the label on its back. As in the knowledge book
 * ({@link BookPainter}) the paper is made of squares and the ink is fine enough to be read. What the player wrote is in blue.
 */
final class ShelfPainter {

    static {
        System.setProperty("java.awt.headless", "true"); // pictures only, no windows
    }

    /** All of an open book, in units of the drawing: two pages, and a little round them. */
    static final double EDGE = 15, PAGE = BookPainter.PAGE, PAPER = BookPainter.PAPER, WIDE = 2 * PAGE + 2 * EDGE, HIGH = PAPER + 2 * EDGE;
    private static final double PAD = 44;
    /** A label: so many pixels long and high for each of its units, which are cubes of the book's. */
    static final int LABEL = 14, LONG = 48, TALL = 7;
    private static final int INK = 0x33261a, MINE = 0x24406b, PALE = 0x8a7a5e, SHEET = 0xeadfc3, RED = 0x7a2a22;

    /** Somewhere on the pages that can be clicked, in units of the drawing. */
    record Box(String key, double x, double y, double w, double h) {
        boolean has(double px, double py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }
    }

    /**
     * What the pages are to show.
     *
     * @param book the one that is open, or null for one nothing is written in yet
     * @param pen  "name" or "seed" while that is being written, else null
     * @param on   what the pointer is on, or null
     * @param torn whether they are asked if it is to be torn up
     * @param waits they are on their way into it: so many dots have been made while they wait; else -1
     */
    record Page(double scale, Book book, String name, String seed, boolean hard, Party party, String pen, String on, boolean torn, int waits) {
    }

    /** The picture, where on it things are, and where what is written goes on: x, y and height, or null. */
    record Drawn(Page page, Pixmap pixels, List<Box> boxes, double[] caret) {
    }

    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
    private final Font hand = hand();
    private Graphics2D g;
    private List<Box> boxes;
    private double[] caret;
    private String on;

    private static Font hand() {
        Font f = BookPainter.first(Font.SERIF, "Segoe Print", "Bradley Hand ITC", "Ink Free", "Comic Neue");
        return f.getFamily().equals(new Font(Font.SERIF, Font.PLAIN, 1).getFamily()) ? f.deriveFont(Font.ITALIC) : f;
    }

    // ------------------------------------------------------------------ the pages

    Drawn paint(Page p) {
        double k = p.scale;
        boxes = new ArrayList<>();
        caret = null;
        on = p.on;
        BufferedImage image = new BufferedImage((int) Math.ceil(WIDE * k), (int) Math.ceil(HIGH * k), BufferedImage.TYPE_INT_ARGB);
        g = image.createGraphics();
        smooth(g);
        int square = Math.max(2, (int) Math.round(k * 1.6));
        BufferedImage rough = new BufferedImage(image.getWidth() / square + 1, image.getHeight() / square + 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D r = rough.createGraphics();
        r.scale(k / square, k / square);
        paper(r);
        r.dispose();
        BookPainter.grain(rough);
        g.drawImage(rough, 0, 0, rough.getWidth() * square, rough.getHeight() * square, null);
        g.scale(k, k);
        if (p.book == null) {
            begins(p);
        } else {
            tells(p);
        }
        g.dispose();
        return new Drawn(p, BookPainter.pixels(image), boxes, caret);
    }

    private static void smooth(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    private static void paper(Graphics2D g) {
        double w = 2 * PAGE;
        g.setColor(new Color(SHEET));
        g.fill(new Rectangle2D.Double(EDGE, EDGE, w, PAPER));
        Color edge = new Color(168, 131, 70, 62);
        Color none = new Color(168, 131, 70, 0);
        float l = (float) EDGE;
        float b = (float) (EDGE + PAPER);
        float r = (float) (EDGE + w);
        g.setPaint(new GradientPaint(0, l, edge, 0, l + 40, none));
        g.fill(new Rectangle2D.Double(EDGE, EDGE, w, 40));
        g.setPaint(new GradientPaint(0, b, edge, 0, b - 40, none));
        g.fill(new Rectangle2D.Double(EDGE, b - 40, w, 40));
        g.setPaint(new GradientPaint(l, 0, edge, l + 40, 0, none));
        g.fill(new Rectangle2D.Double(EDGE, EDGE, 40, PAPER));
        g.setPaint(new GradientPaint(r, 0, edge, r - 40, 0, none));
        g.fill(new Rectangle2D.Double(r - 40, EDGE, 40, PAPER));
        float spine = (float) (EDGE + PAGE);
        Color fold = new Color(0x5a, 0x3d, 0x24, 78);
        Color flat = new Color(0x5a, 0x3d, 0x24, 0);
        g.setPaint(new GradientPaint(spine - 58, 0, flat, spine, 0, fold));
        g.fill(new Rectangle2D.Double(spine - 58, EDGE, 58, PAPER));
        g.setPaint(new GradientPaint(spine, 0, fold, spine + 58, 0, flat));
        g.fill(new Rectangle2D.Double(spine, EDGE, 58, PAPER));
    }

    /** A book that has been begun: what it is, and what can be done with it. */
    private void tells(Page p) {
        Book b = p.book;
        double x = EDGE + PAD;
        double wide = PAGE - 2 * PAD - 12;
        line("name", p, x, 104, wide, 33);
        double y = 170;
        y = says("Abyss " + b.seed(), x, y, wide, 19, INK) + 10;
        int days = (int) b.days();
        y = says(!b.begun() ? "Nobody has gone down yet." : days == 0 ? "The first day isn't over." : days == 1 ? "A day so far." : days + " days so far.", x, y, wide, 19, INK) + 10;
        if (!b.delver().isEmpty()) {
            y = says(b.dead() == 0 ? b.delver() + "'s." : b.delver() + "'s now. " + (b.dead() == 1 ? "One" : number(b.dead())) + " before them didn't come back.", x, y, wide, 19, INK) + 10;
        }
        y = says(b.hard() ? "Whoever dies there is gone, and somebody else goes on." : "Whoever dies there loses what they carry.", x, y, wide, 19, INK) + 10;
        says("Made for " + b.party().people + ".", x, y, wide, 19, INK);
        x += PAGE;
        if (p.torn) {
            y = says("Tear it up?", x, 104, wide, 30, RED) + 14;
            y = says("All of it goes: " + (days > 1 ? days + " days, " : "") + "what was built there, what lies there, and whoever is down there now. Nothing brings it back.", x, y, wide, 18, INK) + 40;
            button("yes", "Tear it up", x + 4, y, 22, RED);
            button("no", "Leave it whole", x + 190, y, 22, INK);
            return;
        }
        if (p.waits >= 0) {
            waits(p, x + 40, 230);
            return;
        }
        button("go", b.begun() ? "Go on" : "Go down", x + 40, 230, 40, INK);
        button("back", "Put it back", x + 42, 310, 22, INK);
        button("tear", "Tear it up", x + 292, EDGE + PAPER - 66, 16, PALE);
    }

    /** An empty one: its name, which abyss it is, how many will go down, and what dying takes. */
    private void begins(Page p) {
        double x = EDGE + PAD;
        double wide = PAGE - 2 * PAD + 8;
        says("What is it called?", x, 92, wide, 18, INK);
        line("name", p, x, 146, wide, 30);
        says("Which abyss is it?", x, 236, wide, 18, INK);
        line("seed", p, x, 290, wide, 30);
        says("A number, or any word. The same one is the same abyss again. Left empty, it is one nobody has seen.", x, 336, wide, 15, PALE);
        says("How many of you will go down?", x, 424, wide, 18, INK);
        parties(p.party, x, 466, wide);
        says("For " + p.party.people + ". This can't be changed later.", x, 508, wide, 15, PALE);
        x += PAGE;
        says("When you die, what do you lose?", x, 92, wide + 10, 20, INK);
        choice("carry", "What you carry", "You can be made again. What you had on you stays with the body, and what you know and what has grown into you comes back.", x, 158, wide, !p.hard);
        choice("are", "Who you are", "Nobody comes back. Somebody else is given a helmet, and knows nothing of what you knew until they find your book.", x, 288, wide, p.hard);
        says("It stays the way you choose it.", x, 414, wide, 15, PALE);
        if (p.waits >= 0) {
            waits(p, x + 6, 486);
            return;
        }
        button("begin", "Go down", x + 6, 486, 36, INK);
        button("back", "Not now", x + 236, 484, 20, INK);
    }

    private void waits(Page p, double x, double y) {
        says("On the way down " + ". ".repeat(p.waits), x, y, PAGE, 26, INK);
    }

    /** One of the answers; the one that is chosen has a ring of ink round it. */
    private void choice(String key, String name, String what, double x, double y, double wide, boolean chosen) {
        Font f = hand.deriveFont(24f);
        double w = f.getStringBounds(name, CONTEXT).getWidth();
        ink(key.equals(on) || chosen ? INK : 0x5e4c38, 1);
        g.setFont(f);
        g.drawString(name, (float) (x + 10), (float) y);
        double end = says(what, x + 10, y + 27, wide - 10, 15, chosen ? INK : PALE);
        if (chosen) {
            ring(x + 10 + w / 2, y - 8, w / 2 + 18, 22, key.hashCode());
        } else if (key.equals(on)) {
            under(x + 10, y + 7, w, key.hashCode());
        }
        boxes.add(new Box(key, x - 8, y - 32, wide + 10, end - y + 34));
    }

    /** How many a world can be made for, beside each other; the one that is chosen has a ring of ink round it. */
    private void parties(Party chosen, double x, double y, double wide) {
        Font f = hand.deriveFont(22f);
        double all = 0;
        for (Party p : Party.values()) {
            all += f.getStringBounds(p.label, CONTEXT).getWidth();
        }
        double gap = Math.min(56, (wide - 20 - all) / (Party.values().length - 1));
        x += 10;
        for (Party p : Party.values()) {
            String key = p.name();
            double w = f.getStringBounds(p.label, CONTEXT).getWidth();
            ink(key.equals(on) || p == chosen ? INK : 0x5e4c38, 1);
            g.setFont(f);
            g.drawString(p.label, (float) x, (float) y);
            if (p == chosen) {
                ring(x + w / 2, y - 7, w / 2 + 16, 20, key.hashCode());
            } else if (key.equals(on)) {
                under(x, y + 7, w, key.hashCode());
            }
            boxes.add(new Box(key, x - gap / 2, y - 28, w + gap, 42));
            x += w + gap;
        }
    }

    /** Something to do: written large, underlined when the pointer is on it. */
    private void button(String key, String what, double x, double y, double size, int colour) {
        Font f = hand.deriveFont((float) size);
        double w = f.getStringBounds(what, CONTEXT).getWidth();
        ink(key.equals(on) && colour == PALE ? RED : colour, 1);
        g.setFont(f);
        g.drawString(what, (float) x, (float) y);
        if (key.equals(on)) {
            under(x, y + size * 0.26, w, key.hashCode());
        }
        boxes.add(new Box(key, x - 12, y - size * 1.05, w + 24, size * 1.6));
    }

    /** A line to be written on, with what is on it. */
    private void line(String key, Page p, double x, double y, double wide, double size) {
        String text = key.equals("name") ? p.name : p.seed;
        boolean writes = key.equals(p.pen);
        double s = size;
        Font f = hand.deriveFont((float) s);
        while (s > 14 && f.getStringBounds(text, CONTEXT).getWidth() > wide - 6) {
            f = hand.deriveFont((float) --s);
        }
        boolean blank = p.book == null;
        if (blank || writes || key.equals(on)) {
            ink(PALE, blank || writes ? 0.8f : 0.45f);
            g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D l = new Path2D.Double();
            l.moveTo(x - 2, y + 9);
            for (int i = 1; i <= 24; i++) {
                l.lineTo(x - 2 + wide * i / 24, y + 9 + wobble(i, key.hashCode()) * 1.1);
            }
            g.draw(l);
        }
        g.setFont(f);
        if (text.isEmpty() && !writes && key.equals("seed")) {
            ink(PALE, 0.75f);
            g.setFont(hand.deriveFont(18f));
            g.drawString("one nobody has seen", (float) x, (float) y);
        } else if (text.isEmpty() && !writes) {
            ink(PALE, 0.75f);
            g.setFont(hand.deriveFont(18f));
            g.drawString("write it here", (float) x, (float) y);
        } else {
            ink(MINE, 1);
            g.drawString(text, (float) x, (float) y);
        }
        if (writes) {
            caret = new double[]{x + f.getStringBounds(text + "|", CONTEXT).getWidth() - f.getStringBounds("|", CONTEXT).getWidth() + 1, y - s * 0.85, s * 1.15};
        }
        boxes.add(new Box(key, x - 8, y - size * 1.2, wide + 8, size * 1.6));
    }

    /** Writes something over as many lines as it takes; returns where the next would stand. */
    private double says(String what, double x, double y, double wide, double size, int colour) {
        Font f = hand.deriveFont((float) size);
        g.setFont(f);
        ink(colour, 1);
        StringBuilder line = new StringBuilder();
        double step = size * 1.42;
        for (String word : what.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && f.getStringBounds(longer, CONTEXT).getWidth() > wide) {
                g.drawString(line.toString(), (float) x, (float) y);
                y += step;
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(longer);
            }
        }
        g.drawString(line.toString(), (float) x, (float) y);
        return y + step;
    }

    private void ink(int rgb, float how) {
        g.setColor(new Color(rgb));
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, how));
    }

    /** From -1 to 1: how a hand strays from the way it means to go. */
    private static double wobble(int i, int salt) {
        return Math.sin(i * 1.7 + salt % 97) * 0.6 + Math.sin(i * 0.63 + salt % 31) * 0.4;
    }

    private void under(double x, double y, double wide, int salt) {
        g.setStroke(new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D l = new Path2D.Double();
        l.moveTo(x - 3, y + 1);
        for (int i = 1; i <= 14; i++) {
            l.lineTo(x - 3 + (wide + 8) * i / 14, y + wobble(i, salt) * 1.6 - i * 0.12);
        }
        g.draw(l);
    }

    /** A ring drawn round something in one go, a little past where it began. */
    private void ring(double x, double y, double rx, double ry, int salt) {
        ink(MINE, 0.9f);
        g.setStroke(new BasicStroke(2.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D l = new Path2D.Double();
        for (int i = 0; i <= 44; i++) {
            double a = -2.2 + i * 0.158;
            double by = 1 + 0.012 * Math.sin(i * 0.21 + salt % 7) + i * 0.0016;
            double px = x + Math.cos(a) * rx * by;
            double py = y + Math.sin(a) * ry * by;
            if (i == 0) {
                l.moveTo(px, py);
            } else {
                l.lineTo(px, py);
            }
        }
        g.draw(l);
    }

    private static String number(int n) {
        String[] words = {"None", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten"};
        return n < words.length ? words[n] : String.valueOf(n);
    }

    // ------------------------------------------------------------------ what is on the outside

    /** The label on a book's back, its text along it. */
    Pixmap label(String name) {
        return slip(name, LONG, TALL, 4.6f, true);
    }

    /** A strip of paper with something written on it, so many cubes of a book long and high. */
    Pixmap slip(String what, int wide, int high, float size, boolean middle) {
        int w = wide * LABEL;
        int h = high * LABEL;
        int square = LABEL / 2;
        BufferedImage rough = new BufferedImage(w / square, h / square, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rough.getHeight(); y++) {
            for (int x = 0; x < rough.getWidth(); x++) {
                int in = Math.min(Math.min(x, rough.getWidth() - 1 - x), Math.min(y, rough.getHeight() - 1 - y));
                boolean gone = in == 0 && (x * 31 + y * 17 + what.length()) % 5 == 0;
                rough.setRGB(x, y, gone ? 0 : 0xff000000 | (in == 0 ? 0xc3ad80 : in == 1 ? 0xd9c9a2 : 0xe6dabc));
            }
        }
        BookPainter.grain(rough);
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        g = image.createGraphics();
        smooth(g);
        g.drawImage(rough, 0, 0, w, h, null);
        double s = size * LABEL;
        Font f = hand.deriveFont((float) s);
        double room = w - 2.2 * LABEL;
        while (s > 20 && f.getStringBounds(what, CONTEXT).getWidth() > room) {
            f = hand.deriveFont((float) (s -= 2));
        }
        String fits = what;
        while (fits.length() > 1 && f.getStringBounds(fits, CONTEXT).getWidth() > room) {
            fits = fits.substring(0, fits.length() - 1);
        }
        double wrote = f.getStringBounds(fits, CONTEXT).getWidth();
        g.setFont(f);
        ink(INK, 1);
        g.drawString(fits, (float) (middle ? (w - wrote) / 2 : 1.1 * LABEL), (float) (h / 2.0 + s * 0.3));
        g.dispose();
        return BookPainter.pixels(image);
    }
}
