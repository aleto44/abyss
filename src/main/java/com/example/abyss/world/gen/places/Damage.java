package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * How a place ended, done to it once it stands: what came down on it, the edge that broke off with half of it, the water that stood in it. What that leaves
 * hanging falls afterwards ({@link Canvas#settle}).
 */
final class Damage {

    private Damage() {
    }

    static void of(Work w) {
        if (w.body == null) {
            return;
        }
        switch (w.story.ending()) {
            case CRUSHED -> crushed(w);
            case FLOODED -> flooded(w);
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ something came down on it

    private static void crushed(Work w) {
        Dice d = w.dice.fork(60);
        Work.Body b = w.body;
        Layer layer = w.spot.layer();
        double most = Math.min(b.hx(), b.hz());
        // On a back corner: the way in is at the front.
        double sx = d.sign();
        double r = Math.clamp(most * d.between(0.6, 0.95), 1, 2.3);
        double x = sx * Math.max(0, b.hx() - 0.6 * r);
        double z = Math.max(0, b.hz() - d.between(0.4, 1) * r);
        if (layer == Layer.UPSIDE_DOWN_FOREST || layer == Layer.FOREST_DEPTHS && d.chance(0.4)) {
            limb(w, b, d, x, z);
            return;
        }
        double g = Camps.zero(b.p().ground(x, z, 1, 6));
        Pen at = b.p().at(x, g, z);
        double tall = r * d.between(0.75, 1.05);
        // All that stood where it came through.
        at.wipe(-r - 1, -0.5, -r - 1, r + 1, b.high() + 5, r + 1, (px, py, pz) -> Math.hypot(px, pz) < r + 0.25 + 0.7 * Dice.patch(at.grain, px, py, pz));
        boulder(at.turned(d.unit() * 6).leaning(d.between(-0.35, 0.35), d.between(-0.35, 0.35)), r, tall, r * d.between(0.75, 1), layer, d);
        // And what it broke, round it.
        b.p().heap(x - sx * r * 0.7, z - r * 0.6, r * 1.1, 0.7, w.stuff.wreckage(0.5));
        Parts.rubble(w, b.p(), x, z, r + 2, 9, rock(layer));
        Parts.boards(w, b.p(), x - sx, z - 1, r + 1.2, 5);
    }

    private static Paint rock(Layer layer) {
        VoxelType[] rock = Stuff.rock(layer);
        return (x, y, z) -> rock[0];
    }

    /** A boulder as it lies, more or less round, sunk a little into what is under it. */
    private static void boulder(Pen p, double a, double b, double c, Layer layer, Dice d) {
        VoxelType main = layer == Layer.HANGING_GARDENS || layer == Layer.THE_EDGE || layer == Layer.FOREST_DEPTHS ? STONE : Stuff.rock(layer)[0];
        VoxelType band = Stuff.rock(layer)[1];
        long grain = d.next();
        boolean green = Stuff.green(layer);
        p.own().fill(-a * 1.2, -0.6, -c * 1.2, a * 1.2, 2 * b, c * 1.2, (x, y, z) -> {
            double up = (y - b * 0.7) / (b * 1.15);
            double out = Math.pow(Math.abs(x) / a, 2.4) + Math.pow(Math.abs(up), 2.4) + Math.pow(Math.abs(z) / c, 2.4);
            if (out > 1.15 - 0.6 * Dice.patch(grain, x * 0.8, y * 0.8, z * 0.8)) {
                return null;
            }
            if (green && up > 0.45 && Dice.patch(grain + 1, x, 0, z) > 0.4) {
                return MOSS;
            }
            return Dice.patch(grain + 2, x * 0.3, y * 1.4, z * 0.3) > 0.66 ? band : main;
        });
    }

    /** A dead limb that fell right across it. */
    private static void limb(Work w, Work.Body b, Dice d, double x, double z) {
        double a = d.between(-0.5, 0.5);
        double r = d.between(0.55, 0.85);
        double long1 = d.between(4, 5.5);
        double g = Camps.zero(b.p().ground(x, z, 1, 6));
        Pen at = b.p().at(x, g + r * 0.7, z).turned(a);
        double far = b.p().at(x, g, z).turned(a).ground(-long1, 0, 3, 5);
        double near = b.p().at(x, g, z).turned(a).ground(long1, 0, 3, 5);
        Pen l = at.leaning(-Math.atan2(Camps.zero(near) - Camps.zero(far), 2 * long1), 0);
        l.wipe(-long1 - 1, -1, -r - 0.5, long1 + 1, b.high() + 5, r + 0.5, (px, py, pz) -> Math.abs(px) < long1 && Math.abs(pz) < r + 0.3 * Dice.patch(l.grain, px, py, pz));
        l.own().beam(-long1, 0, 0, r * 0.8, long1, 0, 0, r, (px, py, pz) -> Dice.patch(l.grain, px * 0.5, py * 2, pz * 2) > 0.62 ? DEADWOOD : BARK);
        for (int k = 0; k < 4; k++) {
            double at1 = d.between(-long1, long1);
            double up = d.between(0.2, 2.6);
            l.own().beam(at1, 0, 0, r * 0.4, at1 + d.between(-1.5, 1.5), up, d.sign() * d.between(0.8, 2), 0.12, Paint.of(BARK));
        }
        Parts.boards(w, b.p(), x, z - 1, 2.2, 6);
        b.p().heap(x, z - r - 0.6, 1.6, 0.5, w.stuff.wreckage(0.8));
    }

    // ------------------------------------------------------------------ water stood in it

    /** Silt over the floor and into the corners, and a line on whatever still stands. */
    private static void flooded(Work w) {
        Dice d = w.dice.fork(62);
        Work.Body b = w.body;
        VoxelType silt = Stuff.drift(w.spot.layer());
        double line = d.between(1.1, 1.6);
        double[] m = b.p().world(0, 0, 0);
        int at = Canvas.cube(m[1] + line);
        w.on.drawn((x, y, z, id) -> {
            if (y == at && Dice.patch(b.p().grain, x / 5.0, 0, z / 5.0) > 0.25) {
                w.on.set(x, y, z, silt == DIRT ? BARK : silt);
            }
        });
        int many = 5;
        for (int k = 0; k < many; k++) {
            double x = b.hx() * d.between(-0.9, 0.9);
            double z = b.hz() * d.between(-0.6, 1);
            b.p().heap(x, z, d.between(1.2, 2.2), d.between(0.35, 0.8), Paint.of(silt));
        }
    }
}
