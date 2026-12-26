package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.What;
import com.example.abyss.world.gen.places.Story.Ending;
import com.example.abyss.world.gen.places.Stuff.Way;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What places are furnished with, each drawn in a pen's frame: its front at z = 0, its middle at x = 0, standing on y = 0. Whatever holds something is
 * told to the {@link Work}.
 */
final class Parts {

    private Parts() {
    }

    // ------------------------------------------------------------------ to keep things in

    /** A crate as wide as {@code size}: with its lid off if somebody was at it. */
    static void crate(Work w, Pen p, double size) {
        double h = size / 2;
        boolean open = w.story.ending() == Ending.ROBBED;
        Paint beams = w.stuff.beams();
        Paint boards = w.stuff.sound(Way.Y);
        p.fill(-h, 0, 0, h, size, size, (x, y, z) -> {
            int edges = (x < -h + 0.25 || x >= h - 0.25 ? 1 : 0) + (y < 0.25 || y >= size - 0.25 ? 1 : 0) + (z < 0.25 || z >= size - 0.25 ? 1 : 0);
            return edges > 1 ? beams.at(x, y, z) : open && y > 0.3 && edges == 0 ? AIR : open && y >= size - 0.25 ? null : boards.at(x, y, z);
        });
        w.holder(p, What.CRATE, 0, h, h, size, size, size, 0);
    }

    /** A chest: bound with iron, its lid a little wider. */
    static void chest(Work w, Pen p) {
        Paint iron = w.stuff.iron();
        Paint beams = w.stuff.beams();
        p.fill(-0.625, 0, 0, 0.625, 0.75, 0.75, (x, y, z) -> {
            boolean band = Math.abs(Math.abs(x) - 0.4) < 0.13;
            return band ? iron.at(x, y, z) : y >= 0.5 ? (Math.abs(x) < 0.13 && z < 0.25 ? IRON : BARK) : beams.at(x, y, z);
        });
        w.holder(p, What.CHEST, 0, 0.375, 0.375, 1.25, 0.75, 0.75, 0);
    }

    static void barrel(Work w, Pen p) {
        Paint iron = w.stuff.iron();
        Paint boards = w.stuff.sound(Way.X);
        p.fill(-0.5, 0, 0, 0.5, 1.25, 1, (x, y, z) -> {
            double d = Math.hypot(x, z - 0.5);
            return d > 0.53 ? null : y >= 0.25 && y < 0.5 || y >= 0.75 && y < 1 ? iron.at(x, y, z) : boards.at(x, y, z);
        });
        w.holder(p, What.BARREL, 0, 0.625, 0.5, 1, 1.25, 1, 0);
    }

    /** Sacks, one leaning on the other. */
    static void sacks(Work w, Pen p, int many) {
        Dice d = w.dice.fork(40);
        for (int k = 0; k < many; k++) {
            double x = (k - (many - 1) / 2.0) * 0.8;
            double r = d.between(0.42, 0.55);
            double z = d.between(0.35, 0.55);
            VoxelType cloth = d.chance(0.7) ? CANVAS : THATCH;
            p.fill(x - r, 0, z - r, x + r, 1.1, z + r, (px, py, pz) -> {
                double t = py < 0.8 ? 1 - 0.35 * Math.pow(Math.abs(py - 0.35) / 0.45, 2) : 0.35;
                return Math.hypot(px - x, pz - z) < r * t ? py > 0.7 && py < 0.85 ? TIMBER : cloth : null;
            });
        }
        w.holder(p, What.SACK, 0, 0.5, 0.5, 0.8 * many, 1, 1, 0);
    }

    /** Shelves so wide, some of what stood on them still there. */
    static void shelves(Work w, Pen p, double wide, int boards) {
        double h = wide / 2;
        double high = 0.75 * boards + 0.25;
        Paint beams = w.stuff.beams();
        for (int k = 0; k < 2; k++) {
            double x = k == 0 ? -h : h - 0.25;
            p.fill(x, 0, 0, x + 0.25, high, 0.5, beams);
        }
        Dice d = w.dice.fork(41);
        double full = switch (w.story.ending()) {
            case KEPT, LEFT -> 0.7;
            case ROBBED -> 0.12;
            default -> 0.4;
        } * (1 - 0.4 * w.story.old());
        VoxelType[] goods = {GLASS, IRON, CANVAS, TILE, CLOTH, STEM, TIMBER};
        for (int k = 0; k < boards; k++) {
            double y = 0.75 * k + 0.5;
            if (w.story.old() > 0.55 && d.chance(0.3)) {
                continue; // this board has gone
            }
            p.fill(-h, y, 0, h, y + 0.25, 0.5, w.stuff.sound(Way.Y));
            for (double x = -h + 0.25; x < h - 0.3; x += 0.25) {
                if (d.chance(full)) {
                    VoxelType g = goods[d.below(goods.length)];
                    p.fill(x, y + 0.25, 0.25, x + 0.25, y + 0.25 + (d.chance(0.4) ? 0.5 : 0.25), 0.5, g);
                }
            }
        }
        w.holder(p, What.SHELF, 0, high / 2, 0.25, wide, high, 0.5, 0);
    }

    /** A box of stone with a heavy lid, pushed a little aside if somebody was here first. */
    static void stoneBox(Work w, Pen p) {
        Paint stone = w.stuff.dressed();
        p.fill(-0.75, 0, 0, 0.75, 0.75, 1, (x, y, z) -> Math.abs(x) < 0.5 && y > 0.25 && z > 0.25 && z < 0.75 ? AIR : stone.at(x, y, z));
        double aside = w.story.ending() == Ending.ROBBED ? 0.75 : 0;
        p.at(aside, 0.75, 0).turned(aside * 0.4).fill(-0.875, 0, -0.125, 0.875, 0.25, 1.125, stone);
        w.holder(p, What.STONE_BOX, 0, 0.5, 0.5, 1.75, 1, 1.25, 0);
    }

    static void pot(Work w, Pen p) {
        boolean broken = w.story.wreck() > 0.5;
        p.fill(-0.5, 0, 0, 0.5, 1, 1, (x, y, z) -> {
            double r = y < 0.75 ? 0.5 - 0.35 * Math.pow(y - 0.4, 2) * 2 : 0.3;
            double d = Math.hypot(x, z - 0.5);
            return d > r || broken && y > 0.5 && x > 0 ? null : d < r - 0.25 && y > 0.25 ? AIR : TILE;
        });
        w.holder(p, What.POT, 0, 0.5, 0.5, 1, 1, 1, 0);
    }

    // ------------------------------------------------------------------ to live with

    /** A roll of blankets laid out, or rolled up by whoever meant to come back. */
    static void bedroll(Work w, Pen p) {
        VoxelType colour = w.dice.fork(42).chance(0.4) ? CLOTH : CANVAS;
        if (w.story.ending() == Ending.LEFT && w.story.old() < 0.5) {
            p.fill(-0.5, 0, 0, 0.5, 0.5, 0.5, (x, y, z) -> Math.abs(Math.abs(x) - 0.3) < 0.13 && y > 0.2 ? BARK : colour);
            return;
        }
        Paint cloth = w.stuff.cloth(colour);
        p.fill(-0.5, 0, 0, 0.5, 0.25, 2, (x, y, z) -> z > 1.5 ? CANVAS : cloth.at(x, y, z));
    }

    /** A bunk: a frame, boards, and what is left of the bedding. */
    static void bunk(Work w, Pen p, boolean two) {
        Paint beams = w.stuff.beams();
        VoxelType colour = w.dice.fork(43).chance(0.5) ? CLOTH : CANVAS;
        double high = two ? 1.75 : 0.5;
        for (int k = 0; k < 4; k++) {
            double x = (k & 1) == 0 ? -0.5 : 0.25;
            double z = k < 2 ? 0 : 1.75;
            p.fill(x, 0, z, x + 0.25, high + 0.25, z + 0.25, beams);
        }
        for (int k = 0; k < (two ? 2 : 1); k++) {
            double y = 0.25 + 1.25 * k;
            p.own().fill(-0.5, y, 0, 0.5, y + 0.25, 2, w.stuff.sound(Way.Z));
            Paint cloth = w.stuff.cloth(colour);
            p.own().fill(-0.5, y + 0.25, 0, 0.5, y + 0.5, 2, (x, py, z) -> z > 1.5 ? w.story.old() < 0.6 ? CANVAS : null : cloth.at(x, py, z));
        }
    }

    /** Where somebody sleeps for good, low and across the frame: a rim, something soft in it, a cover; with their feet to the right. */
    static void bed(Work w, Pen p, int who, VoxelType rim, VoxelType soft, VoxelType cover) {
        p.fill(-1.1, 0, -0.55, 1.1, 0.5, 0.55, (x, y, z) -> {
            boolean edge = Math.abs(x) > 0.9 || Math.abs(z) > 0.37;
            return edge ? y < 0.25 || p.speck(x, 0, z) < 0.35 ? rim : null : y < 0.25 ? rim : x < -0.45 ? soft : p.patch(x, y, z, 0.5) < 0.25 ? soft : cover;
        });
        w.post(p, Place.Task.SLEEPS, who, 0, 0.5, 0, Math.PI / 2);
    }

    /** Crystals that grow in a clump, a big one and what leans away from it. */
    static void crystals(Work w, Pen p, double high, Dice d) {
        for (int k = 0; k < 5; k++) {
            double a = k * 1.4 + d.unit();
            double h = high * (k == 0 ? 1 : d.between(0.35, 0.7));
            double out = k == 0 ? 0.1 : d.between(0.3, 0.55) * high;
            p.beam(0.15 * Math.sin(a), -0.3, 0.15 * Math.cos(a), 0.2 + 0.06 * high, out * Math.sin(a), h, out * Math.cos(a), 0.05, Paint.of(CRYSTAL));
        }
    }

    static void table(Work w, Pen p, double wide, double deep) {
        double h = wide / 2;
        for (int k = 0; k < 4; k++) {
            double x = (k & 1) == 0 ? -h : h - 0.25;
            double z = k < 2 ? 0 : deep - 0.25;
            p.fill(x, 0, z, x + 0.25, 0.5, z + 0.25, w.stuff.beams());
        }
        p.fill(-h, 0.5, 0, h, 0.75, deep, w.stuff.sound(Way.Z));
    }

    static void stool(Work w, Pen p) {
        p.fill(-0.25, 0, -0.25, 0.25, 0.5, 0.25, w.stuff.beams());
    }

    /** Stones round a fire, and what is left of it: ash and a charred end or two, or coals if somebody keeps it. */
    static void hearth(Work w, Pen p, double radius) {
        Dice d = w.dice.fork(44);
        VoxelType[] rock = Stuff.rock(w.spot.layer());
        int n = (int) Math.round(radius * 9);
        for (int k = 0; k < n; k++) {
            if (d.chance(0.25 * w.story.old())) {
                continue; // kicked out of the ring
            }
            double a = 2 * Math.PI * (k + d.between(-0.2, 0.2)) / n;
            double r = radius * d.between(0.92, 1.1);
            double s = d.between(0.16, 0.3);
            VoxelType stone = rock[d.below(2)];
            p.beam(r * Math.cos(a), s * 0.5, r * Math.sin(a), r * Math.cos(a), s * 0.7, r * Math.sin(a), s, stone);
        }
        double inner = radius - 0.2;
        boolean lit = w.story.kept();
        w.fire(p, 0, 0.6, 0, 14);
        p.fill(-inner, 0, -inner, inner, 0.25, inner, (x, y, z) -> {
            double r = Math.hypot(x, z);
            return r > inner * (0.7 + 0.4 * p.speck(x, 0, z)) ? null : lit && r < inner * 0.6 ? LAMP : p.speck(x, 1, z) < 0.6 ? BASALT : SHALE;
        });
        for (int k = 0; k < 3; k++) {
            double a = d.unit() * 2 * Math.PI;
            p.line(0.1, 0.35, 0, inner * Math.cos(a), 0.2, inner * Math.sin(a), 0, k == 0 ? TIMBER : BASALT);
        }
    }

    /** A lamp in its cage, hanging from its top or standing: lit if the place is kept. */
    static void lamp(Work w, Pen p) {
        VoxelType light = w.story.kept() ? LAMP : GLASS;
        p.fill(-0.25, 0, -0.25, 0.25, 0.75, 0.25, (x, y, z) -> y < 0.25 || y >= 0.5 ? (Math.abs(x) < 0.25 && Math.abs(z) < 0.25 ? IRON : null) : light);
        p.dot(0, 0.8, 0, IRON);
        w.lit(p, 0, 0.4, 0, 16);
    }

    /** Candle ends, burned down here one after another. */
    static void candles(Work w, Pen p, int many) {
        Dice d = w.dice.fork(45);
        for (int k = 0; k < many; k++) {
            double x = d.between(-0.6, 0.6);
            double z = d.between(-0.3, 0.3);
            double g = p.ground(x, z, 0.6, 0.6);
            if (!Double.isNaN(g)) {
                p.dot(x, g + 0.1, z, STEM);
            }
        }
    }

    /** A small iron stove on legs, its door open, and its pipe up through whatever roof there is. */
    static void stove(Work w, Pen p, double top) {
        Paint iron = w.stuff.iron();
        p.fill(-0.5, 0, -0.375, 0.5, 1, 0.5, (x, y, z) -> y < 0.25 ? (Math.abs(x) > 0.25 && Math.abs(z - 0.05) > 0.2 ? iron.at(x, y, z) : null)
                : Math.abs(x) < 0.25 && y < 0.75 && z < 0 ? (w.story.kept() ? LAMP : z < -0.2 ? AIR : BASALT) : iron.at(x, y, z));
        w.fire(p, 0, 0.5, -0.5, 9);
        boolean down = w.story.old() > 0.3 && w.dice.fork(49).chance(0.5);
        p.own().fill(-0.125, 1, 0, 0.125, down ? 1.75 : top, 0.25, iron);
        if (!down) {
            p.own().fill(-0.25, top, -0.125, 0.25, top + 0.25, 0.375, iron);
        }
    }

    /** Split logs stacked as high as a hip, their ends to the front, some of them used or rolled off. */
    static void woodstack(Work w, Pen p, double wide, int rows) {
        Dice d = w.dice.fork(50);
        double left = w.story.ending() == Ending.WAITED ? 0.25 : 0.85 - 0.5 * w.story.old();
        for (int r = 0; r < rows; r++) {
            for (double x = -wide / 2 + 0.25; x < wide / 2 - 0.2; x += 0.45) {
                if (r > 0 && !d.chance(left)) {
                    continue;
                }
                double y = 0.2 + r * 0.42;
                double off = r % 2 * 0.2;
                VoxelType bark = w.story.old() > 0.4 ? DEADWOOD : WOOD;
                p.beam(x + off, y, 0.05, x + off, y, 0.95 + d.between(-0.15, 0.2), 0.24, (px, py, pz) -> pz < 0.25 ? PLANK : bark);
            }
        }
    }

    /** A pick or a sledge, leaning on whatever is behind it. */
    static void tool(Work w, Pen p) {
        Dice d = w.dice.fork(51);
        double lean = d.between(0.2, 0.4);
        p.line(0, 0, 0, 0.15, 1.5, lean, 0, w.stuff.beams());
        Paint iron = w.stuff.iron();
        if (d.chance(0.6)) {
            p.line(-0.4, 1.35, lean, 0.6, 1.5, lean, -0.08, iron);
        } else {
            p.fill(-0.15, 1.25, lean - 0.25, 0.45, 1.6, lean + 0.1, iron);
        }
    }

    /** Rope laid down in a coil. */
    static void coil(Work w, Pen p) {
        VoxelType rope = w.story.old() > 0.4 ? ROTWOOD : THATCH;
        p.fill(-0.5, 0, -0.5, 0.5, 0.5, 0.5, (x, y, z) -> {
            double r = Math.hypot(x, z);
            return r < 0.5 - (y > 0.25 ? 0.12 : 0) && r > 0.2 ? rope : null;
        });
    }

    static void bench(Work w, Pen p, double wide) {
        for (int k = 0; k < 2; k++) {
            double x = (k == 0 ? -1 : 1) * (wide / 2 - 0.25);
            p.fill(x - 0.125, 0, 0, x + 0.125, 0.25, 0.5, w.stuff.beams());
        }
        p.fill(-wide / 2, 0.25, 0, wide / 2, 0.5, 0.5, w.stuff.sound(Way.Z));
    }

    static void bucket(Work w, Pen p) {
        Paint iron = w.stuff.iron();
        p.fill(-0.375, 0, -0.375, 0.375, 0.75, 0.375, (x, y, z) -> {
            double r = Math.hypot(x, z);
            return r > 0.4 ? null : r < 0.2 && y > 0.25 ? AIR : y > 0.25 && y < 0.5 ? iron.at(x, y, z) : w.stuff.sound(Way.X).at(x, y, z);
        });
    }

    /** What thieves or years threw about a floor: shards, rags, a tin or two. */
    static void litter(Work w, Pen p, double hx, double hz, int many) {
        Dice d = w.dice.fork(52);
        VoxelType[] of = {GLASS, CANVAS, TILE, IRON, CLOTH, DEADWOOD, STEM};
        for (int k = 0; k < many; k++) {
            double x = d.between(-hx, hx);
            double z = d.between(-hz, hz);
            double g = p.ground(x, z, 0.6, 0.8);
            if (Double.isNaN(g)) {
                continue;
            }
            VoxelType type = of[d.below(of.length)];
            p.dot(x, g + 0.1, z, type);
            if (d.chance(0.5)) {
                p.dot(x + 0.25, g + 0.1, z, type);
            }
            if (type == CANVAS || type == CLOTH) {
                p.dot(x, g + 0.1, z + 0.25, type);
                p.dot(x + 0.25, g + 0.1, z + 0.25, type);
            }
        }
    }

    // ------------------------------------------------------------------ to build with

    /** A post from {@code top} down to whatever ground is under it, no longer than {@code most}; false if there is none so near. */
    static boolean post(Work w, Pen p, double x, double z, double top, double most, double thick) {
        double g = p.at(0, top, 0).ground(x, z, 0.3, most);
        if (Double.isNaN(g)) {
            return false;
        }
        double h = thick / 2;
        p.fill(x - h, top + g - 0.5, z - h, x + h, top, z + h, w.stuff.beams());
        return true;
    }

    /** A ladder up a wall, its rungs half a block apart, some gone. */
    static void ladder(Work w, Pen p, double from, double to) {
        Dice d = w.dice.fork(46);
        double gone = w.story.kept() ? 0 : 0.35 * w.story.old();
        for (int k = 0; k < 2; k++) {
            double x = k == 0 ? -0.5 : 0.25;
            p.fill(x, from, 0, x + 0.25, to + 0.5, 0.25, w.stuff.beams());
        }
        for (double y = from + 0.25; y < to; y += 0.5) {
            if (!d.chance(gone)) {
                p.fill(-0.25, y, 0, 0.25, y + 0.25, 0.25, w.stuff.beams());
            }
        }
    }

    /** A chain down from a spot: links turned one to the next. */
    static void chain(Work w, Pen p, double x, double y, double z, double length) {
        Paint iron = w.stuff.iron();
        int n = (int) Math.ceil(length * 4 - 0.01);
        for (int k = 0; k < n; k++) {
            double at = y - k * 0.25 - 0.125;
            VoxelType type = iron.at(x, at, z);
            p.dot(x, at, z, type);
            if (k % 4 == 1) {
                p.dot(x + 0.25, at, z, type);
            } else if (k % 4 == 3) {
                p.dot(x, at, z + 0.25, type);
            }
        }
    }

    /** A flight of steps up the way z runs, so wide, each a quarter block high and as deep as {@code tread}, solid down to the ground. */
    static void steps(Pen p, double wide, double high, double tread, Paint paint) {
        int n = (int) Math.round(high * 4);
        for (int k = 0; k < n; k++) {
            p.fill(-wide / 2, -1.5, k * tread, wide / 2, (k + 1) * 0.25, (k + 1) * tread, paint);
        }
    }

    // ------------------------------------------------------------------ what shows that somebody was here

    /** Scratches on a wall, in fives: the days somebody counted, as far as there is room. Only where there is wall, however rough, and never across a doorway. */
    static void tally(Work w, Pen p, int days, VoxelType mark) {
        for (int n = 0; n < Math.min(days, 30); n++) {
            double from = n / 5 % 3 * 2.25 - 3.1;
            double top = 2.1 - n / 15;
            int k = n % 5;
            if (k < 4) {
                scratch(w, p, from + 0.5 * k, top - 0.75, from + 0.5 * k + 0.25, top, mark);
            } else {
                scratch(w, p, from, top - 0.5, from + 1.75, top - 0.25, mark);
            }
        }
    }

    private static void scratch(Work w, Pen p, double x0, double y0, double x1, double y1, VoxelType mark) {
        for (double x = x0 + 0.125; x < x1; x += 0.25) {
            for (double y = y0 + 0.125; y < y1; y += 0.25) {
                double z = -0.4;
                while (z < 0.8 && !Lodges.solid(w, p, x, y, z)) {
                    z += 0.25;
                }
                if (z < 0.8) {
                    p.fill(x - 0.125, y - 0.125, z - 0.125, x + 0.125, y + 0.125, z + 0.125, mark);
                }
            }
        }
    }

    /** Some stones, lying as they fell, on the ground round a spot. */
    static void rubble(Work w, Pen p, double x, double z, double within, int many, Paint paint) {
        Dice d = w.dice.fork(47 + (int) (x * 7 + z * 13));
        for (int k = 0; k < many; k++) {
            double r = within * Math.sqrt(d.unit());
            double a = d.unit() * 2 * Math.PI;
            double px = x + r * Math.cos(a);
            double pz = z + r * Math.sin(a);
            double g = p.ground(px, pz, 1.5, 4);
            if (Double.isNaN(g)) {
                continue;
            }
            stone(p.at(px, g, pz).turned(d.unit() * 6), d.between(0.2, 0.55), d, paint);
        }
    }

    /** One stone, half as high as it is wide, a little sunk. */
    static void stone(Pen p, double size, Dice d, Paint paint) {
        double a = size * d.between(0.8, 1.2);
        double b = size * d.between(0.45, 0.8);
        double c = size * d.between(0.6, 1);
        double sunk = b * 0.45;
        p.fill(-a, -sunk, -c, a, b, c, paint.in((x, y, z) -> Math.pow(Math.abs(x) / a, 2.6) + Math.pow(Math.abs(y - (b - sunk) / 2) / ((b + sunk) / 2), 2.6)
                + Math.pow(Math.abs(z) / c, 2.6) < 1));
    }

    /** Broken boards lying about. */
    static void boards(Work w, Pen p, double x, double z, double within, int many) {
        Dice d = w.dice.fork(48 + (int) (x * 7 + z * 13));
        for (int k = 0; k < many; k++) {
            double r = within * Math.sqrt(d.unit());
            double a = d.unit() * 2 * Math.PI;
            double px = x + r * Math.cos(a);
            double pz = z + r * Math.sin(a);
            double g = p.ground(px, pz, 1.5, 4);
            if (Double.isNaN(g)) {
                continue;
            }
            double half = d.between(0.4, 1.3);
            Pen q = p.at(px, g, pz).turned(d.unit() * 6);
            double l = q.ground(-half, 0, 1, 1);
            double m = q.ground(half, 0, 1, 1);
            double lean = Double.isNaN(l) || Double.isNaN(m) ? 0 : Math.atan2(m - l, 2 * half);
            q.leaning(-lean, 0).fill(-half, 0, -0.2, half, 0.25, 0.2, w.stuff.sound(Way.Z));
        }
    }
}
