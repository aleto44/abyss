package com.example.abyss.play;

import com.example.abyss.item.Haven;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.QuadCurve2D;

/**
 * The shelters as somebody drew them with a pen who has been there, for the knowledge book. They all stand in hollows, where little of them is to be seen at
 * once, so each shows what one would know it by, with the rock cut open where that hides it.
 */
final class HavenSketch {

    static final int WIDE = 112, HIGH = 84;
    private static final int INK = 0x33261a;

    private final Graphics2D g;

    private HavenSketch(Graphics2D g) {
        this.g = g;
    }

    /** Draws one, {@link #WIDE} by {@link #HIGH}, round a spot. */
    static void draw(Graphics2D g, Haven h, double x, double y) {
        AffineTransform was = g.getTransform();
        g.translate(x, y);
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        HavenSketch s = new HavenSketch(g);
        s.ink(0.88);
        switch (h) {
            case STOVEPIPE -> s.stovepipe();
            case LOW_LAMP -> s.lowLamp();
            case TETHERED_HOUSE -> s.tethered();
            case WIND_DOOR -> s.windDoor();
            case RAIN_HOUSE -> s.rainHouse();
            case BRACKET_CAMP -> s.brackets();
            case HANGERS -> s.hangers();
            case TIDE_HOUSE -> s.tideHouse();
            case WAITING_BELL -> s.waitingBell();
            case LAST_HOUSE -> s.lastHouse();
        }
        g.setTransform(was);
    }

    // ------------------------------------------------------------------ the pen

    private void ink(double a) {
        g.setColor(new Color(INK >> 16 & 255, INK >> 8 & 255, INK & 255, (int) Math.round(a * 255)));
    }

    private static Path2D path(double... xy) {
        Path2D p = new Path2D.Double();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            p.lineTo(xy[i], xy[i + 1]);
        }
        return p;
    }

    /** A stroke from spot to spot. */
    private void line(double... xy) {
        g.draw(path(xy));
    }

    /** What the corners go round, with a wash of ink in it. */
    private void shape(double wash, double... xy) {
        Path2D p = path(xy);
        p.closePath();
        wash(wash, p);
        g.draw(p);
    }

    private void wash(double a, java.awt.Shape s) {
        ink(a);
        g.fill(s);
        ink(0.88);
    }

    private void box(double wash, double x0, double y0, double x1, double y1) {
        shape(wash, x0, y0, x1, y0, x1, y1, x0, y1);
    }

    private void bend(double x0, double y0, double x, double y, double x1, double y1) {
        g.draw(new QuadCurve2D.Double(x0, y0, x, y, x1, y1));
    }

    /** Water, as short waves in a row. */
    private void waves(double x0, double x1, double y) {
        for (double x = x0; x + 6 <= x1 + 0.1; x += 8) {
            bend(x, y, x + 3, y - 3, x + 6, y);
        }
    }

    /** A bell that hangs from a spot. */
    private void bell(double x, double y, double size) {
        Path2D p = new Path2D.Double();
        p.moveTo(x - size, y + 2 * size);
        p.quadTo(x - 0.6 * size, y + 1.4 * size, x - 0.55 * size, y + 0.6 * size);
        p.quadTo(x, y - 0.5 * size, x + 0.55 * size, y + 0.6 * size);
        p.quadTo(x + 0.6 * size, y + 1.4 * size, x + size, y + 2 * size);
        p.closePath();
        wash(0.3, p);
        g.draw(p);
    }

    // ------------------------------------------------------------------ one by one

    /** A hut of boards under the rock, the pipe up over its roof, and the way there marked. */
    private void stovepipe() {
        g.draw(new CubicCurve2D.Double(-52, -30, -20, -39, 20, -32, 52, -37));
        bend(-54, 32, 0, 27, 54, 32);
        box(0.1, -20, 4, 34, 29);
        shape(0.32, -25, 5, -15, -9, 30, -9, 40, 5);
        line(-20, 12, 34, 12);
        line(-20, 20, 34, 20);
        box(0.55, -13, 13, -5, 29);
        box(0, 5, 11, 14, 20);
        box(0, 19, 11, 28, 20);
        line(9.5, 11, 9.5, 20);
        line(23.5, 11, 23.5, 20);
        box(0.5, 16, -23, 21, -9);
        g.draw(new CubicCurve2D.Double(18, -26, 8, -31, 2, -20, -9, -27));
        for (int i = 0; i < 2; i++) {
            double x = -47 + i * 14;
            line(x, 31, x + 1, 9 + 3 * i);
            g.setColor(new Color(0xb0402c));
            g.fill(new java.awt.geom.Rectangle2D.Double(x + 1.5, 9 + 3 * i, 8, 5));
            ink(0.88);
        }
    }

    /** An inn on posts, two floors and a steep roof, stairs up to its porch and the lamp hung out. */
    private void lowLamp() {
        bend(-54, 34, 0, 30, 54, 34);
        for (int i = 0; i < 5; i++) {
            line(-24 + i * 14, 16, -24 + i * 14, 32);
        }
        box(0.1, -28, -8, 36, 16);
        shape(0.32, -34, -7, -20, -27, 28, -27, 42, -7);
        shape(0.1, -3, -14, 4, -24, 11, -14);
        for (int i = 0; i < 4; i++) {
            box(0, -23 + i * 15 + (i > 1 ? 4 : 0), -2, -15 + i * 15 + (i > 1 ? 4 : 0), 6);
        }
        box(0.55, 1, 0, 8, 16);
        line(-28, 11, 0, 11);
        line(9, 11, 36, 11);
        // Up from the ground to the door.
        line(-6, 32, 0, 16);
        line(7, 32, 9, 16);
        for (int i = 1; i < 4; i++) {
            line(-6 + i * 1.6, 32 - i * 4, 7 + i * 0.5, 32 - i * 4);
        }
        line(-28, -4, -42, -4, -42, 1);
        g.setColor(new Color(0xd99a3a));
        g.fill(new Ellipse2D.Double(-46, 1, 8, 9));
        ink(0.88);
        g.draw(new Ellipse2D.Double(-46, 1, 8, 9));
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * (0.1 + 0.2 * i);
            line(-42 - 8 * Math.cos(a), 6 + 8 * Math.sin(a), -42 - 12 * Math.cos(a), 6 + 12 * Math.sin(a));
        }
    }

    /** Poles and canvas over the floor of a hollow, that ropes hold down and not up. */
    private void tethered() {
        Path2D p = path(-55, -26, -44, -25);
        p.curveTo(-37, -8, -48, 14, -34, 33);
        p.curveTo(-12, 37, 14, 34, 35, 34);
        p.curveTo(47, 16, 38, -6, 45, -24);
        p.lineTo(55, -25);
        g.draw(p);
        shape(0.1, -20, -6, 20, -6, 18, 14, -18, 14);
        shape(0.28, -25, -5, -8, -25, 9, -25, 25, -5);
        line(-8, -25, -12, -5);
        line(9, -25, 12, -5);
        box(0.5, -5, -1, 4, 14);
        box(0.2, 8, 1, 14, 7);
        line(-18, 14, -33, 30);
        line(18, 14, 34, 30);
        line(-7, 14, -13, 33);
        line(7, 14, 12, 33);
        line(-24, -5, -42, 8);
        line(24, -5, 41, 7);
        for (double[] pin : new double[][]{{-33, 30}, {34, 30}, {-13, 33}, {12, 33}, {-42, 8}, {41, 7}}) {
            g.fill(new Ellipse2D.Double(pin[0] - 2, pin[1] - 2, 4, 4));
        }
    }

    /** A disc of stone in a wall across a cave. */
    private void windDoor() {
        Path2D cave = path(-52, 37);
        cave.curveTo(-56, -12, -34, -38, 2, -38);
        cave.curveTo(36, -38, 55, -10, 51, 37);
        cave.closePath();
        wash(0.1, cave);
        g.draw(cave);
        java.awt.Shape clip = g.getClip();
        g.clip(cave);
        for (int row = 0; row < 6; row++) {
            double y = -26 + row * 12.5;
            line(-56, y, 56, y);
            for (double x = -56 + row % 2 * 9; x < 56; x += 18) {
                line(x, y, x, y + 12.5);
            }
        }
        g.setClip(clip);
        Ellipse2D ring = new Ellipse2D.Double(-28, -21, 56, 56);
        g.setColor(new Color(0xeadfc3));
        g.fill(ring);
        wash(0.42, ring);
        g.draw(ring);
        Ellipse2D disc = new Ellipse2D.Double(-23, -16, 46, 46);
        g.setColor(new Color(0xeadfc3));
        g.fill(disc);
        wash(0.12, disc);
        g.draw(disc);
        box(0.6, -4, 9, 4, 19);
        bend(-17, -2, -9, -9, 0, -10);
        bend(17, 14, 13, 22, 4, 25);
    }

    /** A steep roof down in a hole, its tank beside it, and the bell on a ledge of its own. */
    private void rainHouse() {
        Path2D p = path(-55, -9, -36, -11);
        p.curveTo(-32, 6, -38, 20, -33, 35);
        p.lineTo(31, 35);
        p.curveTo(36, 18, 28, 4, 33, -9);
        p.lineTo(55, -7);
        g.draw(p);
        box(0.1, -19, 4, 11, 35);
        shape(0.4, -26, 7, -4, -34, 18, 7);
        line(-18, -3, 10, -3);
        line(-13, -13, 5, -13);
        box(0.55, -8, 21, 0, 35);
        box(0, -14, 10, -8, 16);
        box(0, 1, 10, 7, 16);
        box(0.25, 16, 19, 27, 35);
        waves(18, 26, 24);
        line(46, -7, 46, -29, 39, -29);
        bell(39, -28, 5);
        bend(39, -18, 28, -6, 14, 16);
        ink(0.4);
        for (int i = 0; i < 9; i++) {
            double x = -46 + i * 10;
            double y = -36 + i * 7 % 4 * 5;
            if (Math.abs(x + 4) > 12) {
                line(x, y, x - 3, y + 9);
            }
        }
    }

    /** Shelves of fungus with a tent, a store and a lookout on them, and bridges of rope between. */
    private void brackets() {
        // The rock they grow from.
        ink(0.45);
        for (double[] at : new double[][]{{-34, 10}, {3, -8}, {37, 17}}) {
            for (int side = -1; side <= 1; side += 2) {
                double x = at[0] + side * 9;
                bend(x, at[1] + 11, x + 3, at[1] + 17, x - side * 2, 41);
            }
        }
        ink(0.88);
        shelf(-34, 10, 20);
        shelf(3, -8, 17);
        shelf(37, 17, 17);
        shape(0.2, -46, 10, -36, -8, -26, 10);
        shape(0.55, -39, 10, -36, 1, -33, 10);
        line(3, -8, 3, -34);
        box(0.25, -5, -26, 11, -20);
        line(-3, -26, -3, -33, 9, -33, 9, -26);
        line(-4, -8, 3, -18, 10, -8);
        box(0.2, 30, 5, 44, 17);
        shape(0.35, 27, 6, 37, -3, 47, 6);
        bridge(-17, 9, -11, -8);
        bridge(17, -8, 24, 16);
    }

    private void shelf(double x, double y, double r) {
        Path2D p = path(x - r, y, x + r, y);
        p.curveTo(x + 1.12 * r, y + 6, x + 0.8 * r, y + 11, x, y + 11);
        p.curveTo(x - 0.8 * r, y + 11, x - 1.12 * r, y + 6, x - r, y);
        wash(0.3, p);
        g.draw(p);
        for (int i = -2; i <= 2; i++) {
            line(x + i * r * 0.36, y + 3.5, x + i * r * 0.3, y + 8);
        }
    }

    private void bridge(double x0, double y0, double x1, double y1) {
        double mx = (x0 + x1) / 2;
        double my = Math.max(y0, y1) + 3;
        bend(x0, y0, mx, my, x1, y1);
        bend(x0, y0 - 7, mx, my - 7, x1, y1 - 7);
        line(x0, y0, x0, y0 - 7);
        line(x1, y1, x1, y1 - 7);
    }

    /** Three baskets in a row under a limb, a gangway under them, and the light from below. */
    private void hangers() {
        Path2D limb = path(-55, -38);
        limb.curveTo(-20, -33, 20, -40, 55, -35);
        limb.lineTo(55, -20);
        limb.curveTo(20, -25, -20, -18, -55, -23);
        limb.closePath();
        wash(0.35, limb);
        g.draw(limb);
        bend(-46, -31, -20, -27, 4, -30);
        bend(8, -27, 26, -31, 48, -28);
        for (int i = -1; i <= 1; i++) {
            double x = i * 34;
            line(x - 6, -22, x - 9, -8);
            line(x + 6, -22, x + 9, -8);
            Path2D b = path(x - 10, -8, x + 10, -8);
            b.curveTo(x + 17, 0, x + 14, 12, x + 7, 15);
            b.lineTo(x - 7, 15);
            b.curveTo(x - 14, 12, x - 17, 0, x - 10, -8);
            wash(0.14, b);
            g.draw(b);
            bend(x - 13, -1, x, 3, x + 13, -1);
            bend(x - 13, 6, x, 10, x + 13, 6);
            // The hatch, and the steps up to it.
            line(x - 3, 15, x - 3, 27);
            line(x + 3, 15, x + 3, 27);
            line(x - 3, 19, x + 3, 19);
            line(x - 3, 23, x + 3, 23);
        }
        line(-52, 27, 52, 27);
        line(-52, 30, 52, 30);
        ink(0.4);
        for (int i = 0; i < 7; i++) {
            line(-42 + i * 14, 40, -42 + i * 14, 34);
        }
    }

    /** A round house cut open: the bell under its dome, and the hammer on a mast that the tide lifts to it. */
    private void tideHouse() {
        Path2D p = path(-36, 13, -36, -10);
        p.curveTo(-32, -46, 32, -46, 36, -10);
        p.lineTo(36, 13);
        wash(0.1, p);
        g.draw(p);
        Path2D in = path(-30, 13, -30, -9);
        in.curveTo(-26, -38, 26, -38, 30, -9);
        in.lineTo(30, 13);
        g.draw(in);
        line(-54, 13, -10, 13, -10, 39);
        line(54, 13, 10, 13, 10, 39);
        line(-24, -21, 24, -21);
        bell(0, -20, 7);
        line(0, 1, 0, 28);
        box(0.6, -4, -1, 4, 4);
        box(0.35, -6, 26, 6, 31);
        waves(-9, -5, 31);
        ink(0.6);
        waves(-9, 9, 36);
        ink(0.88);
        for (int i = 0; i < 2; i++) {
            box(0.6, -23 + i * 42, -9, -20 + i * 42, 1);
        }
    }

    /** An iron bell on a chain, its mouth under water. */
    private void waitingBell() {
        box(0.35, -44, -39, 44, -34);
        for (int i = 0; i < 3; i++) {
            g.draw(new Ellipse2D.Double(-2.2, -34 + i * 5, 4.4, 6));
        }
        Path2D p = path(-28, 25);
        p.curveTo(-21, 14, -21, 2, -18, -8);
        p.curveTo(-12, -22, 12, -22, 18, -8);
        p.curveTo(21, 2, 21, 14, 28, 25);
        p.closePath();
        wash(0.3, p);
        g.draw(p);
        bend(-19, -4, 0, 0, 19, -4);
        g.setColor(new Color(0xeadfc3));
        g.fill(new Ellipse2D.Double(-12, 3, 8, 8));
        g.fill(new Ellipse2D.Double(4, 3, 8, 8));
        ink(0.88);
        g.draw(new Ellipse2D.Double(-12, 3, 8, 8));
        g.draw(new Ellipse2D.Double(4, 3, 8, 8));
        waves(-53, -24, 15);
        waves(24, 54, 15);
        ink(0.5);
        waves(-47, -31, 23);
        waves(33, 50, 23);
        waves(-20, 22, 32);
        ink(0.88);
        Path2D pool = path(-55, 11);
        pool.curveTo(-52, 42, -30, 39, 0, 39);
        pool.curveTo(30, 39, 52, 42, 55, 11);
        g.draw(pool);
    }

    /** Two domes one in the other, cut open, with water between them, and the heat about them. */
    private void lastHouse() {
        line(-55, 30, 55, 30);
        Arc2D out = new Arc2D.Double(-40, -26, 80, 112, 0, 180, Arc2D.OPEN);
        Arc2D in = new Arc2D.Double(-27, -11, 54, 82, 0, 180, Arc2D.OPEN);
        java.awt.geom.Area water = new java.awt.geom.Area(new Arc2D.Double(-40, -26, 80, 112, 0, 180, Arc2D.CHORD));
        water.subtract(new java.awt.geom.Area(new Arc2D.Double(-27, -11, 54, 82, 0, 180, Arc2D.CHORD)));
        g.setColor(new Color(0x47, 0x6a, 0x86, 120));
        g.fill(water);
        ink(0.88);
        g.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(out);
        g.draw(in);
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        box(0.55, -6, 13, 6, 30);
        waves(-9, 9, -16);
        waves(-34, -28, 8);
        waves(29, 35, 8);
        waves(-36, -30, 20);
        waves(31, 37, 20);
        ink(0.5);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 2; i++) {
                double x = side * (45 + i * 6);
                g.draw(new CubicCurve2D.Double(x, 24, x - 4, 16, x + 4, 10, x, 2 - i * 5));
            }
        }
    }
}
