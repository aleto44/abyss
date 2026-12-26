package com.example.abyss.play;

import com.badlogic.gdx.graphics.Pixmap;
import com.example.abyss.item.Party;
import com.example.abyss.play.Shelf.Book;
import com.example.abyss.settings.Keys.Action;
import com.example.abyss.settings.Settings.Level;
import com.example.abyss.settings.Settings.Switch;
import com.example.abyss.world.chunk.Chunk;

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
import java.util.Locale;
import java.util.Objects;

/**
 * Paints what is written in and on the books of the {@link Shelf}: the first two pages of one, the settings, and the label on its back; and the same in the book of the world one is in ({@link WorldBook}). As in the knowledge book
 * ({@link BookPainter}) the paper is made of squares and the ink is fine enough to be read. What the player wrote is in blue.
 */
final class ShelfPainter {

    static {
        System.setProperty("java.awt.headless", "true"); // pictures only, no windows
    }

    /** All of an open book, in units of the drawing: two pages, and a little round them. */
    static final double EDGE = 15, PAGE = BookPainter.PAGE, PAPER = BookPainter.PAPER, WIDE = 2 * PAGE + 2 * EDGE, HIGH = PAPER + 2 * EDGE;
    private static final double PAD = 44;
    /** Room over the pages, for the tabs that stand out there. */
    static final double LIFT = 40;
    /** Room beside a line one draws along, at either end, in which it can still be taken hold of. */
    static final double ROUND = 12;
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
     * @param leaf what is in the settings book, or null when it is another
     * @param book the one that is open, or null for one nothing is written in yet
     * @param pen  "name" or "seed" while that is being written, else null
     * @param on   what the pointer is on, or null
     * @param torn whether they are asked if it is to be torn up
     * @param in   whose book it is when it is read down in its world, or null at the shelf
     * @param waits they are on their way into it: so many dots have been made while they wait; else -1
     */
    record Page(double scale, Leaf leaf, Book book, String name, String seed, boolean hard, Party party, String pen, String on, boolean torn, int waits, In in) {

        /** Whether it is the same book. */
        boolean shows(Page o) {
            return (in != null || (leaf == null) == (o.leaf == null)) && Objects.equals(book, o.book);
        }
    }

    /** The book of the world somebody is in: whether that stands still. */
    record In(boolean paused) {
    }

    /**
     * Two pages of the settings.
     *
     * @param nr       0 for what is heard and seen, {@link #UI} for how big things are on the screen, {@link #KEYS} for the keys
     * @param levels   the settings' levels, switches and what the keys are called, each in their order
     * @param asks     what waits for a key, or null
     * @param note     what is said at the foot of the page
     */
    record Leaf(int nr, List<Float> levels, List<Boolean> switches, List<String> keys, Action asks, String note) {
        static final int UI = 1, KEYS = 2;

        boolean on(Switch s) {
            return switches.get(s.ordinal());
        }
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
        BufferedImage image = new BufferedImage((int) Math.ceil(WIDE * k), (int) Math.ceil((HIGH + LIFT) * k), BufferedImage.TYPE_INT_ARGB);
        g = image.createGraphics();
        smooth(g);
        int square = Math.max(2, (int) Math.round(k * 1.6));
        BufferedImage rough = new BufferedImage(image.getWidth() / square + 1, image.getHeight() / square + 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D r = rough.createGraphics();
        r.scale(k / square, k / square);
        r.translate(0, LIFT);
        List<Tab> tabs = tabs(p);
        tabs.forEach(t -> t.paper(r));
        paper(r);
        r.dispose();
        BookPainter.grain(rough);
        g.drawImage(rough, 0, 0, rough.getWidth() * square, rough.getHeight() * square, null);
        g.scale(k, k);
        g.translate(0, LIFT);
        tabs.forEach(this::tab);
        if (p.leaf != null) {
            if (p.leaf.nr == 0) {
                senses(p);
            } else if (p.leaf.nr == Leaf.UI) {
                sizes(p);
            } else {
                keys(p);
            }
        } else if (p.book == null) {
            begins(p);
        } else {
            tells(p);
        }
        g.dispose();
        return new Drawn(p, BookPainter.pixels(image), boxes, caret);
    }

    /** A slip of paper that stands out over a page, with what is there; the one that is open is of a piece with the page. */
    private record Tab(String key, String what, double x, double w, boolean open) {

        private static final double SIZE = 17;

        void paper(Graphics2D g) {
            double up = open ? 36 : 30;
            g.setColor(new Color(open ? SHEET : 0xc9b68c));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(x, EDGE - up, w, up + 12, 9, 9));
        }
    }

    /** Those of the settings are always on the right, in a world's book too; there its own pages have one on the left. */
    private List<Tab> tabs(Page p) {
        List<Tab> out = new ArrayList<>();
        double x = EDGE + PAD - 16;
        if (p.in != null) {
            tabs(out, x, new String[]{"story"}, new String[]{"The story"}, p.leaf == null ? 0 : -1);
        }
        if (p.in != null || p.leaf != null) {
            tabs(out, x + PAGE, new String[]{"leaf:0", "leaf:" + Leaf.UI, "leaf:" + Leaf.KEYS}, new String[]{"Graphics", "UI", "Key Bindings"}, p.leaf == null ? -1 : p.leaf.nr);
        }
        return out;
    }

    private void tabs(List<Tab> to, double x, String[] keys, String[] names, int open) {
        for (int i = 0; i < keys.length; i++) {
            double w = hand.deriveFont((float) Tab.SIZE).getStringBounds(names[i], CONTEXT).getWidth() + 32;
            to.add(new Tab(keys[i], names[i], x, w, i == open));
            x += w + 8;
        }
    }

    private void tab(Tab t) {
        g.setFont(hand.deriveFont((float) Tab.SIZE));
        ink(t.open || t.key.equals(on) ? INK : 0x5e4c38, 1);
        double y = EDGE - (t.open ? 11 : 8);
        g.drawString(t.what, (float) (t.x + 16), (float) y);
        if (!t.open && t.key.equals(on)) {
            under(t.x + 16, y + 4, t.w - 32, t.key.hashCode());
        }
        boxes.add(new Box(t.key, t.x, EDGE - 36, t.w, 38));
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
        if (p.in != null) {
            stays(p, x);
            return;
        }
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

    /** What can be done with the book of the world one is in. While that stands still there is only one thing. */
    private void stays(Page p, double x) {
        boolean still = p.in.paused;
        button("back", "Keep playing", x + 22, 176, 34, INK);
        button(still ? "unpause" : "pause", still ? "Unpause" : "Pause the world", x + 22, 266, 28, INK);
        says(still ? "Everything stands still until then." : "Everything stands still, and nothing is heard, until you unpause it.", x + 24, 300, PAGE - 2 * PAD - 30, 15, PALE);
        button("leave", "Put the story back on the shelf", x + 22, 400, 22, INK);
        says("It is saved as you leave it.", x + 24, 430, PAGE - 2 * PAD - 30, 15, PALE);
    }

    /** A new world: its name, which abyss it is, how many will go down, and what dying takes. */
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

    // ------------------------------------------------------------------ the settings

    /** What is heard, and what is seen. */
    private void senses(Page p) {
        Leaf l = p.leaf;
        double x = EDGE + PAD;
        double wide = PAGE - 2 * PAD;
        says("What you hear", x, 92, wide, 28, INK);
        level(l, Level.VOLUME, "Everything", percent(l, Level.VOLUME), x, 146, wide);
        level(l, Level.LASTING, "Wind, water, fire", percent(l, Level.LASTING), x, 206, wide);
        level(l, Level.SUDDEN, "Steps, blows, what happens", percent(l, Level.SUDDEN), x, 266, wide);
        yesNo(l, Switch.MUTED, "Silence", x, 326, wide);
        says("How you look round", x, 398, wide, 28, INK);
        level(l, Level.MOUSE, "How fast the mouse turns you", String.format(Locale.ROOT, "%.2f", l.levels.get(Level.MOUSE.ordinal())), x, 448, wide);
        x += PAGE;
        says("What you see", x, 92, wide, 28, INK);
        int far = Math.round(l.levels.get(Level.FAR.ordinal()));
        level(l, Level.FAR, "Full detail, as far as", far * Chunk.SIZE + " blocks", x, 146, wide);
        level(l, Level.WIDE, "Field of view", Math.round(l.levels.get(Level.WIDE.ordinal())) + "\u00b0", x, 206, wide);
        double y = 270;
        yesNo(l, Switch.FILLS, "Fill the screen", x, y, wide);
        yesNo(l, Switch.WAITS, "Wait for the screen (vsync)", x, y + 38, wide);
        yesNo(l, Switch.SMOOTH, "Smooth edges", x, y + 76, wide);
        yesNo(l, Switch.SHADOWS, "Shadows", x, y + 114, wide);
        yesNo(l, Switch.GLOW, "Bright things glow", x, y + 152, wide);
        yesNo(l, Switch.PLANTS, "Grass and small plants", x, y + 190, wide);
        right("back", closes(p), x + wide, EDGE + PAPER - 34, 20);
    }

    /** How big what is on the screen is, with a line of each as big as it will be there. */
    private void sizes(Page p) {
        Leaf l = p.leaf;
        double x = EDGE + PAD;
        double wide = PAGE - 2 * PAD;
        says("What is on the screen", x, 92, wide, 28, INK);
        level(l, Level.SIZE, "UI size", percent(l, Level.SIZE) + "%", x, 146, wide);
        double y = says("Your bag and what is laid out beside it, and what is written at the foot of the screen. The bag only gets as big as there is room for.", x, 204, wide, 15, PALE) + 26;
        sample("E: take", x, y, wide, Lettering.UI * l.levels.get(Level.SIZE.ordinal()));
        x += PAGE;
        says("What people say", x, 92, wide, 28, INK);
        level(l, Level.TALK, "Conversation text size", percent(l, Level.TALK) + "%", x, 146, wide);
        y = says("When you talk with somebody, and over the heads of those who call out.", x, 204, wide, 15, PALE) + 26;
        sample("\"What can I do for you?\"", x, y, wide, Lettering.TALK * l.levels.get(Level.TALK.ordinal()));
        right("back", closes(p), x + wide, EDGE + PAPER - 34, 20);
    }

    /** Something written as it is on the screen, on dark, and about as big: so much of the screen's height. */
    private void sample(String what, double x, double y, double wide, double share) {
        Font f = Lettering.FACE.deriveFont((float) (share * (HIGH + LIFT) / WorldBookView.UP));
        Rectangle2D b = f.getStringBounds(what, CONTEXT);
        ink(0x23232b, 0.9f);
        g.fill(new Rectangle2D.Double(x, y, wide, 86));
        g.setFont(f);
        ink(0xffffff, 1);
        g.drawString(what, (float) (x + (wide - b.getWidth()) / 2), (float) (y + 43 - b.getCenterY()));
    }

    private static String closes(Page p) {
        return p.in == null ? "Put it back" : "Close the book";
    }

    private static String percent(Leaf l, Level v) {
        return String.valueOf(Math.round(l.levels.get(v.ordinal()) * 100));
    }

    /** What every key does; one that is clicked waits for another. */
    private void keys(Page p) {
        Leaf l = p.leaf;
        double wide = PAGE - 2 * PAD;
        double left = EDGE + PAD;
        says("Getting about", left, 92, wide, 28, INK);
        says("Your hands", left + PAGE, 92, wide, 28, INK);
        double[] y = {134, 134};
        for (Action a : Action.values()) {
            int side = a.moves() ? 0 : 1;
            key(l, a, left + side * PAGE, y[side], wide);
            y[side] += 31;
        }
        double foot = y[0] + 2;
        String jump = l.keys.get(Action.JUMP.ordinal());
        String say = !l.note.isEmpty() ? l.note : l.asks == Action.ROLL ? "Press a key to roll with, or " + jump + " to roll by pressing that twice. Esc leaves it as it is." : l.asks != null ? "Press a key, or a button of the mouse. Esc leaves it as it is." : "Click one, then press the key you want for it.";
        says(say, left, foot, wide, 15, l.note.isEmpty() && l.asks == null ? PALE : MINE);
        button("usual", "Restore Defaults", left + PAGE, EDGE + PAPER - 34, 16, PALE);
        right("back", closes(p), left + PAGE + wide, EDGE + PAPER - 34, 20);
    }

    private void key(Leaf l, Action a, double x, double y, double wide) {
        String key = "key:" + a;
        boolean waits = a == l.asks;
        String is = waits ? "press one" : l.keys.get(a.ordinal());
        Font f = hand.deriveFont(17f);
        g.setFont(f);
        ink(INK, 1);
        g.drawString(a.label, (float) x, (float) y);
        double from = x + f.getStringBounds(a.label, CONTEXT).getWidth() + 10;
        double w = f.getStringBounds(is, CONTEXT).getWidth();
        double at = x + wide - w;
        ink(MINE, waits ? 0.7f : 1);
        g.drawString(is, (float) at, (float) y);
        if (waits) {
            ring(at + w / 2, y - 6, w / 2 + 12, 15, a.ordinal());
        } else if (key.equals(on)) {
            under(at, y + 5, w, a.ordinal());
        }
        ink(PALE, 0.5f);
        for (double d = Math.ceil(from / 9) * 9; d < at - 14; d += 9) {
            g.fill(new Rectangle2D.Double(d, y - 2 + wobble((int) d, a.ordinal()) * 0.7, 1.7, 1.7));
        }
        boxes.add(new Box(key, x - 6, y - 21, wide + 18, 31));
    }

    /** A line to draw along: what it is and how much above it. The mark on it is {@link ShelfView}'s. */
    private void level(Leaf l, Level v, String what, String much, double x, double y, double wide) {
        String key = "level:" + v;
        Font f = hand.deriveFont(17f);
        g.setFont(f);
        ink(INK, 1);
        g.drawString(what, (float) x, (float) y);
        ink(MINE, 1);
        g.drawString(much, (float) (x + wide - f.getStringBounds(much, CONTEXT).getWidth()), (float) y);
        double at = y + 22;
        ink(key.equals(on) ? INK : PALE, 0.9f);
        g.setStroke(new BasicStroke(key.equals(on) ? 2.2f : 1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D line = new Path2D.Double();
        line.moveTo(x, at);
        for (int i = 1; i <= 24; i++) {
            line.lineTo(x + wide * i / 24, at + wobble(i, v.ordinal() * 13) * 0.9);
        }
        g.draw(line);
        boxes.add(new Box(key, x - ROUND, at - 14, wide + 2 * ROUND, 28));
    }

    /** Whether there is something: the answer has a ring round it. */
    private void yesNo(Leaf l, Switch s, String what, double x, double y, double wide) {
        Font f = hand.deriveFont(17f);
        g.setFont(f);
        ink(INK, 1);
        g.drawString(what, (float) x, (float) y);
        for (int k = 0; k < 2; k++) {
            String word = k == 0 ? "yes" : "no";
            String key = word + ":" + s;
            boolean is = l.on(s) == (k == 0);
            double w = f.getStringBounds(word, CONTEXT).getWidth();
            double at = x + wide - 84 + k * 58;
            ink(is || key.equals(on) ? INK : PALE, 1);
            g.setFont(f);
            g.drawString(word, (float) at, (float) y);
            if (is) {
                ring(at + w / 2, y - 5, w / 2 + 11, 14, s.ordinal() * 2 + k);
            } else if (key.equals(on)) {
                under(at, y + 5, w, s.ordinal());
            }
            boxes.add(new Box(key, at - 14, y - 24, w + 28, 36));
        }
    }

    /** A button that ends there. */
    private void right(String key, String what, double end, double y, double size) {
        button(key, what, end - hand.deriveFont((float) size).getStringBounds(what, CONTEXT).getWidth(), y, size, INK);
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
