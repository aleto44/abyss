package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * The two works of the older people that are still in use, each driven by what its layer does by itself: the Wind Door by the breath, the tide house by the
 * tide. What moves in them is only said here ({@link Place.Moving}); what stands still is stone, and what delvers have brought in since is wood and cloth.
 */
final class Wonders {

    private Wonders() {
    }

    // ------------------------------------------------------------------ the Wind Door

    /** Radius of the hole in the wall, and how high its middle is over the floor. */
    private static final double HOLE = 2.1;
    private static final double HUB = 1.85;
    /** How far to the side of its middle the disc hangs. */
    static final double OFF = 0.5;

    /**
     * A cave of the Throat with a wall across its passage, and in that a round door: a disc of stone that turns about an upright a little off its middle, so
     * that the wind has more to push on one side than on the other. Behind it the room, with a round floor and a bench for those who sat out the breath.
     */
    static boolean windDoor(Work w) {
        if (!(w.spot.of() instanceof ThroatGenerator.Cave c)) {
            return false;
        }
        Dice d = w.dice.fork(10);
        // Half-way in, where the passage has turned out of the wind: its middle goes over to the room's side in a smooth bend.
        double in = 11.5;
        double[] m = passage(c, in);
        double[] a = passage(c, in - 1);
        double[] b = passage(c, in + 1);
        Pen p = w.pen(m[0], c.floor(), m[1], Math.atan2(a[1] - b[1], a[0] - b[0]));
        Paint stone = w.stuff.dressed();
        p.through().fill(-3.4, -0.5, -2.8, 3.4, 5.2, 2.8, (x, y, z) -> {
            double q = Math.hypot(x, y - HUB);
            boolean wall = z >= -0.6 && z < 0.65;
            if (y < 0) {
                // The floor, worn hollow where the disc's foot goes round.
                return Math.hypot(x - OFF, z) < 1.2 && y >= -0.25 ? AIR : Math.abs(x) < 3 ? stone.at(x, y, z) : null;
            }
            if (q < (wall ? HOLE : 2.6)) {
                return AIR;
            }
            if (q >= 3.2) {
                return null;
            }
            // Great wedges set round the hole, a groove between each and the next.
            double turn = (Math.atan2(x, y - HUB) / (2 * Math.PI) + 0.5) * 11;
            double joint = Math.abs(turn - Math.rint(turn)) / 11 * 2 * Math.PI * q;
            return joint < 0.13 && (z < -0.35 && wall || !wall && q < 2.85) ? AIR : stone.at(x, y, z);
        });
        // A moulding round the hole, and the rest of the crack walled up over it.
        p.own().fill(-3, 0, -0.85, 3, 5, -0.6, (x, y, z) -> {
            double q = Math.hypot(x, y - HUB);
            return q >= HOLE && q < HOLE + 0.4 ? OCHRE : null;
        });
        p.fill(-6, -1, -0.6, 6, 8, 0.65, (x, y, z) -> y >= 0 && Math.hypot(x, y - HUB) < HOLE ? null : stone.at(x, y, z));
        // Sockets for the upright it turns on.
        p.through().fill(OFF - 0.25, HUB + HOLE - 0.2, -0.25, OFF + 0.25, HUB + HOLE + 0.25, 0.25, IRON);
        p.through().fill(OFF - 0.25, -0.5, -0.25, OFF + 0.25, -0.25, 0.25, IRON);
        w.moving(p, Place.Works.WIND_DOOR, OFF, HUB, 0, 0, HOLE - 0.1);
        w.doorway(p, -0.7, 0, -0.6);
        p.way(-1.4, 0, -4, 0.1, 2.25, 3);
        mouth(w, c, d);
        sat(w, c, p, d);
        double[] e = passage(c, 2);
        Pen out = w.pen(e[0], c.floor(), e[1], c.angle() + Math.PI);
        w.door(out, 0, Camps.zero(out.ground(0, 0)), 0);
        return true;
    }

    /** The middle of a cave's passage so far in: x and z. */
    private static double[] passage(ThroatGenerator.Cave c, double in) {
        double t = Math.clamp((in - 4) / 15, 0.0, 1.0);
        double side = c.roomSide() * t * t * (3 - 2 * t);
        return new double[]{c.x((float) in, (float) side), c.z((float) in, (float) side)};
    }

    /** At the mouth, where it can be seen from the shaft: a lamp on each side, and a line of rags to show which way the breath goes. */
    private static void mouth(Work w, ThroatGenerator.Cave c, Dice d) {
        double[] at = {c.x(2.5f, 0), c.z(2.5f, 0)};
        Pen p = w.pen(at[0], c.floor(), at[1], c.angle() + Math.PI);
        double[] ends = new double[2];
        for (int k = 0; k < 2; k++) {
            int side = k == 0 ? -1 : 1;
            double x = 0;
            while (x < 8) {
                double[] m = p.world(side * x, 3.2, 0);
                if (!w.on.open(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2]))) {
                    break;
                }
                x += 0.25;
            }
            ends[k] = side * x;
            Pen q = p.at(side * (x - 0.2), 3, 0);
            q.fill(-0.7, 0, -0.13, 0.7, 0.25, 0.12, w.stuff.iron());
            Lodges.hung(w, p, side * (x - 0.75), 3, 0, 0.25);
        }
        double sag = 0.5;
        p.line(ends[0], 3.4, 0.4, ends[1], 3.4, 0.4, sag, THATCH);
        VoxelType[] rags = {CLOTH, CANVAS, CANVAS, THATCH};
        for (double x = ends[0] + 1.2; x < ends[1] - 1; x += d.between(0.5, 0.9)) {
            double t = (x - ends[0]) / (ends[1] - ends[0]);
            double y = 3.4 - sag * 4 * t * (1 - t);
            double drop = d.between(0.4, 1);
            VoxelType rag = rags[d.below(rags.length)];
            // They all hang a little the same way: in.
            for (double s = 0; s < drop; s += 0.12) {
                p.dot(x, y - s, 0.4 + 0.35 * s, rag);
                if (s < drop * 0.6) {
                    p.dot(x + 0.25, y - s, 0.4 + 0.35 * s, rag);
                }
            }
        }
    }

    /** The room behind it. */
    private static void sat(Work w, ThroatGenerator.Cave c, Pen door, Dice d) {
        double[] m = {c.x(ThroatGenerator.ROOM_IN - 0.5f, c.roomSide()), c.z(ThroatGenerator.ROOM_IN - 0.5f, c.roomSide())};
        double[] e = passage(c, 17);
        Pen p = w.pen(m[0], c.floor(), m[1], Math.atan2(e[1] - m[1], e[0] - m[0]));
        w.on.skin = Skin.wind();
        Paint stone = w.stuff.dressed();
        // A round floor in rings, a bench round it that is open to the door and to the back.
        p.through().fill(-4.6, -0.25, -4.6, 4.6, 0, 4.6, (x, y, z) -> {
            double q = Math.hypot(x, z);
            return q > 4.6 ? null : (q + 0.4) % 1.5 < 0.26 ? OCHRE : stone.at(x, y, z);
        });
        p.fill(-4, 0, -4, 4, 0.5, 4, (x, y, z) -> {
            double q = Math.hypot(x, z);
            return q < 4 && q > 3.2 && Math.abs(x) > 1.1 ? stone.at(x, y, z) : null;
        });
        // Fire in a bowl on a foot, its hole not in the middle: their sign, lying flat.
        p.fill(-1.2, 0, -1.2, 1.2, 0.75, 1.2, (x, y, z) -> {
            double q = Math.hypot(x, z);
            double hole = Math.hypot(x, z + 0.3);
            return q > (y < 0.25 ? 0.8 : 1.15) ? null : y >= 0.5 && hole < 0.7 ? null : y >= 0.25 && hole < 0.6 ? LAMP : stone.at(x, y, z);
        });
        w.fire(p, 0, 1, -0.3, 20);
        // Squat pillars up to the roof.
        int n = 6;
        for (int k = 0; k < n; k++) {
            double a = (k + 0.5) * 2 * Math.PI / n;
            double x = 5 * Math.sin(a);
            double z = -5 * Math.cos(a);
            double g = p.ground(x, z, 2.5, 1.5);
            if (Double.isNaN(g) || g > 1.5) {
                continue;
            }
            double[] at = p.world(x, g, z);
            double high = w.on.over(at[0], at[1], at[2], 9);
            if (high < 2.5 || high >= 9) {
                continue;
            }
            p.at(x, g, z).fill(-0.95, -0.75, -0.95, 0.95, high + 0.75, 0.95, (px, y, pz) -> {
                double q = Math.hypot(px, pz);
                double wide = 0.5 + 0.35 * Math.pow(Math.max(0, 1 - Math.min(y, high - y) / 0.9), 2);
                return q < wide && !(q > wide - 0.2 && Math.abs(y % 1.25) < 0.13 && y > 0.5 && y < high - 0.5) ? stone.at(px, y, pz) : null;
            });
        }
        // What delvers brought: beds along one side, stores on the other, a table by the fire, and a line with something always drying on it.
        int one = d.sign();
        for (int k = 0; k < 2; k++) {
            Pen b = p.at(one * 5.7, 0, -1.2 + 2.6 * k);
            double g = b.ground(0, 1, 1.5, 1);
            if (!Double.isNaN(g)) {
                // A nest: a ring of stones with the spinners' net in it.
                Parts.bed(w, b.at(0, g, 1).turned(Math.PI / 2), k == 0 ? 0 : -1, WINDSTONE, SILK, SILK);
            }
        }
        put(p, -one * 5.6, -1.4, q -> Parts.stoneBox(w, q.turned(0.2)));
        put(p, -one * 5.8, 0.4, q -> Parts.pot(w, q));
        // Limpets, the big ones that hold to the wall outside, for bowls and to sit by.
        for (int k = 0; k < 6; k++) {
            double x = -one * (4.6 + d.between(0, 1.3));
            double r = d.between(0.25, 0.5);
            put(p, x, -2.6 + 0.5 * k, q -> q.fill(-r, 0, -r, r, r, r, (a, h, b) -> Math.hypot(a, b) < r - 0.7 * h ? SHELL : null));
        }
        w.post(p, Place.Task.RELIC, 0, 0, 0, 4.2, 0);
        w.post(p, Place.Task.STIRS, 0, 0.2, 0, 1.75, 0);
        w.post(p, Place.Task.SITS, 0, one * 3.55, 0, 0, -one * Math.PI / 2);
        w.post(p, Place.Task.MENDS, 0, -one * 3.5, 0, 0.8, one * Math.PI / 2);
        w.post(p, Place.Task.SITS, -1, -one * 3.5, 0, -0.8, one * Math.PI / 2);
        w.post(door, Place.Task.LOOKS_OUT, 0, -0.6, 0, 1.9, 0);
        put(p, -one * 5.4, 1.7, q -> Parts.chest(w, q.turned(one * 0.9)));
        put(p, -one * 4.6, 3.2, q -> Parts.sacks(w, q, 2));
        put(p, one * 1.9, 1.2, q -> {
            Parts.table(w, q, 1.5, 1);
            w.loose(q, Role.LIGHT, 0.2, 0.75, 0.5);
            Parts.stool(w, q.at(0.1, 0, 1.5));
        });
        Lodges.hung(w, p, one * 4.4, 3.4, 0.6, 0.5);
        Lodges.hung(w, p, -one * 4.4, 3.4, 0.4, 0.5);
        Lodges.strung(w, p, -4.3, 4.3, 2.9, 2.7, 0.25, THATCH);
        VoxelType[] cloth = {CANVAS, LASHING, BARK};
        for (int k = 0; k < 3; k++) {
            double x = -2 + 1.7 * k + d.between(-0.3, 0.3);
            VoxelType of = cloth[k];
            p.fill(x, 1.75, 2.6, x + 0.9, 2.7, 2.85, (px, y, z) -> y < 2 && p.speck(px, 0, z) < 0.4 ? null : of);
        }
        w.body(p, 5, 4, 5);
        w.refuge(p, Good.ROOF, -7, 0, -7, 7, 7, 7);
        w.refuge(door, Good.ROOF, -2.4, 0, 0.7, 2.4, 4, 5);
        w.on.skin = null;
    }

    private interface Put {
        void at(Pen q);
    }

    /** Puts something on the ground at a spot, if there is any near the frame's own floor. */
    private static void put(Pen p, double x, double z, Put what) {
        double g = p.ground(x, z + 0.4, 1.75, 1);
        if (!Double.isNaN(g)) {
            what.at(p.at(x, g, z));
        }
    }

    // ------------------------------------------------------------------ the tide house

    /** From the sea's own level up to its floor: over the highest waves of the highest tide. */
    private static final double DRY = 10.25;
    /** Half the shaft's width, and how deep under the sea's level it and the tunnel to the sea go: the lowest tide still comes in. */
    private static final double SHAFT = 3;
    private static final int DEEP = 13;
    /** How high over its float the head of the hammer is, and where the bell's mouth is over the floor. */
    static final double MAST = 7.9;
    static final double MOUTH = 3.25;

    /**
     * A round house on the sea's own beach, over a shaft that the sea comes into from below. A float rides the tide in it with a tall mast, and when the tide is at
     * its highest the mast's head goes up into the bell that hangs under the eye of the dome. Stairs go round the shaft down into the water.
     */
    static boolean tideHouse(Work w) {
        Dice d = w.dice.fork(10);
        double r = 7.4;
        double in = 6.2;
        Work.Site s = w.level(2 * r, 2 * r, 9, 14, 2.5, 0.35);
        if (s == null) {
            return false;
        }
        int sea = DomeGenerator.SEA;
        double floor = sea + DRY;
        if (Math.abs(s.y() - floor) > 3) {
            return false;
        }
        w.on.skin = Skin.drift();
        Pen p = w.pen(s.x(), floor, s.z(), s.facing());
        double eye = -1.7;
        double open = seaward(w, p, sea);
        if (Double.isNaN(open)) {
            return false;
        }
        Paint stone = w.stuff.dressed();
        double high = 3;
        double dome = 3.4;
        int side = d.sign();
        // A plinth down to the sand and into it, then the house: wall, dome, and the eye over the shaft.
        p.through().fill(-r - 0.8, -4, -r - 0.8, r + 0.8, 0, r + 0.8, (x, y, z) -> {
            double q = Math.hypot(x, z);
            return q > r + 0.6 - (y > -0.5 ? 0.35 : 0) ? null : y > -0.25 && q < in && (q + 0.2) % 1.75 < 0.26 ? OCHRE : stone.at(x, y, z);
        });
        p.through().fill(-in, 0, -in, in, high + dome, in, (x, y, z) -> {
            double shell = Math.hypot(Math.hypot(x, z) / in, Math.max(0, (y - high) / dome));
            return shell < 1 ? AIR : null;
        });
        Lodges.Gap way = new Lodges.Gap(-0.8, 0.8, 0, 2.5, true);
        p.own().fill(-r, 0, -r, r, high + dome + 1, r, (x, y, z) -> {
            double q = Math.hypot(x, z);
            boolean wall = y < high && q >= in && q < r - 0.1;
            boolean roof = y >= high && Math.hypot(q / in, (y - high) / dome) >= 1 && Math.hypot(q / (r - 0.1), (y - high) / (dome + 0.9)) < 1;
            if (!wall && !roof || roof && Math.hypot(x, z - eye) < 1.15) {
                return null;
            }
            // The door is on the side; slots look out to sea and along the shore.
            if (way.has(z * side, y) && x * side > 0) {
                return null;
            }
            double a = Math.atan2(x, -z);
            if (wall && y > 1 && y < 2.25 && Math.abs(a) < 0.95 && Math.abs(Math.IEEEremainder(a, 0.44)) * q < 0.3) {
                return null;
            }
            // Courses, set back a finger's breadth each, and a band under the dome.
            if (Math.abs(y - high) < 0.26) {
                return OCHRE;
            }
            return q > r - 0.4 && y % 1.25 < 0.25 && wall && y > 0.3 ? null : stone.at(x, y, z);
        });
        p.room(-in, 0, -in, in, high + dome, in);
        shaft(w, p, eye, sea, open, stone);
        // The bell, from a beam of stone across the eye.
        p.own().fill(-in, MOUTH + 2.4, eye - 0.35, in, MOUTH + 2.95, eye + 0.35, stone);
        p.own().fill(-0.13, MOUTH + 1.4, eye - 0.13, 0.12, MOUTH + 2.4, eye + 0.12, IRON);
        w.moving(p, Place.Works.BELL, 0, MOUTH + 1.6, eye, 0, 0.95);
        w.moving(p, Place.Works.TIDE_HAMMER, 0, -DRY, eye, 0, MAST);
        lived(w, p, d, in, eye, side);
        // In at the side, up a few steps from the sand.
        Pen o = p.at(side * (r - 0.1), 0, 0).turned(side * Math.PI / 2);
        double foot = Lodges.flight(w, o.at(0, 0, -0.6), 1.75, 0.55) - 0.6;
        o.own().fill(-1.1, -4, -0.8, 1.1, 0, 0, stone);
        w.doorway(o, 0, 0, 0);
        double g = o.ground(0, foot - 1.2, 5, 5);
        w.door(o, 0, Camps.zero(g), foot - 1.2);
        w.body(p, r, high + dome, r);
        w.refuge(p, Good.ROOF, in, 0, high + 0.4 * dome);
        return true;
    }

    /** How far out from the frame's middle there is open sea at the tunnel's depth, or NaN if it is too far. */
    private static double seaward(Work w, Pen p, int sea) {
        for (double z = 4; z < 110; z += 1) {
            boolean wet = true;
            for (int k = -1; k <= 1 && wet; k++) {
                double[] m = p.world(1.5 * k, sea - DEEP + 2 - p.world(0, 0, 0)[1], -z);
                wet = VoxelType.isWater(w.on.at(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2])));
            }
            if (wet) {
                return z;
            }
        }
        return Double.NaN;
    }

    /** The shaft, the tunnel from its foot to the sea, and the stair round it: all in whole blocks where there is water, which is only drawn in those. */
    private static void shaft(Work w, Pen p, double eye, int sea, double open, Paint stone) {
        Paint water = (x, y, z) -> y + DRY < -11 ? WATER : y + DRY < 0 ? SEA : AIR;
        double low = -DRY - DEEP;
        p.blocks(-SHAFT - 1.2, low - 1, eye - SHAFT - 1.2, SHAFT + 1.2, -0.5, eye + SHAFT + 1.2, (x, y, z) -> {
            double q = Math.hypot(x, z - eye);
            return q > SHAFT + 1.2 ? null : q > SHAFT || y < low ? SANDSTONE : water.at(x, y, z);
        });
        p.blocks(-2.2, low - 1, -open - 1.5, 2.2, low + 4, eye - SHAFT + 0.6, (x, y, z) ->
                Math.abs(x) < 1.4 && y >= low && y < low + 3 ? water.at(x, y, z) : z < -open + 0.5 ? null : SANDSTONE);
        // The last bit up to the floor, round again, with a kerb that is open where the stair begins.
        p.through().fill(-SHAFT, -1.5, eye - SHAFT, SHAFT, 0, eye + SHAFT, (x, y, z) -> Math.hypot(x, z - eye) < SHAFT - 0.1 ? AIR : null);
        p.own().fill(-SHAFT - 0.5, 0, eye - SHAFT - 0.5, SHAFT + 0.5, 0.5, eye + SHAFT + 0.5, (x, y, z) -> {
            double q = Math.hypot(x, z - eye);
            double a = Math.atan2(x, z - eye);
            return q < SHAFT - 0.1 || q > SHAFT + 0.4 || a > -0.1 && a < 0.55 ? null : stone.at(x, y, z);
        });
        // Steps let into its wall, nearly twice round and down into the water as far as the lowest tide goes.
        int steps = 33;
        double each = 1.85 * Math.PI / 17;
        p.own().fill(-SHAFT, -0.5 * steps - 0.5, eye - SHAFT, SHAFT, 0, eye + SHAFT, (x, y, z) -> {
            double q = Math.hypot(x, z - eye);
            double a = Math.atan2(x, z - eye);
            double t = Math.floorMod((int) Math.floor((a + 2 * Math.PI) / each * 1000), (int) (2 * Math.PI / each * 1000)) / 1000.0;
            boolean step = false;
            for (int round = 0; round < 2; round++) {
                int k = (int) Math.floor(t + round * 2 * Math.PI / each);
                double top = -0.5 * (k + 1);
                step |= k < steps && y < top && y > top - 0.5;
            }
            return step && q > SHAFT - 1.45 && q < SHAFT + 0.2 ? stone.at(x, y, z) : null;
        });
    }

    /** How many have kept the tide house's lamp. */
    private static final int KEPT_BY = 26;

    /** Under the rings a mark for everybody who has kept the lamp, each made another way; the first are like nothing anybody can read. */
    private static void marks(Pen p, double in, int side, Dice d) {
        for (int k = 0; k < KEPT_BY; k++) {
            double a = Math.PI + side * (1.75 - 0.135 * k);
            Pen q = p.at((in + 0.13) * Math.sin(a), 0.95, -(in + 0.13) * Math.cos(a)).turned(a);
            VoxelType of = k < 7 ? OBSIDIAN : k < 16 ? OCHRE : BARK;
            boolean old = k < 7;
            for (int j = 0; j < 3; j++) {
                // The old ones are bent round a middle, the later ones cut straight with a knife.
                double x = old ? 0.25 * Math.sin(k + 2.1 * j) : j == 0 ? 0 : (d.unit() - 0.5) * 0.5;
                double y = old ? 0.25 * Math.cos(k + 2.1 * j) : 0.25 - 0.25 * j;
                q.mark(x, y, 0, of);
            }
        }
    }

    /** A bench round the landward side with their row of rings over it, and what delvers keep there now. */
    private static void lived(Work w, Pen p, Dice d, double in, double eye, int side) {

        Paint stone = w.stuff.dressed();
        p.own().fill(-in, 0, -in, in, 0.5, in, (x, y, z) -> Math.hypot(x, z) > in - 0.8 && z > 0.5 && x * side < in - 2.2 ? stone.at(x, y, z) : null);
        Elders.frieze(w, p, in, d);
        double back = in - 1.3;
        Parts.chest(w, p.at(-side * 1.2, 0, back - 0.9));
        Parts.barrel(w, p.at(-side * 2.8, 0, back - 1.6));
        Parts.crate(w, p.at(-side * 4, 0, back - 2.5).turned(side * 0.5), 1);
        Parts.bucket(w, p.at(-side * 3.9, 0, 1.4));
        Parts.coil(w, p.at(side * 4.3, 0, -2.5));
        marks(p, in, side, d);
        // A relic nobody there set down: it was in the house before the first of them.
        p.own().fill(-side * 4.7 - 0.9, 0, -1.4, -side * 4.7 + 0.9, 0.25, 0.4, (x, y, z) -> Math.hypot(x + side * 4.7, z + 0.5) < 0.9 && Math.hypot(x, z) < in ? OCHRE : null);
        w.post(p, Place.Task.RELIC, 0, -side * 4.7, 0.25, -0.5, side * Math.PI / 2);
        Parts.bed(w, p.turned(-side * 0.3).at(0, 0, 4.35), 0, PLASTER, MOSS, LASHING);
        w.post(p, Place.Task.LOOKS_OUT, 0, 0, 0, 2.3, 0);
        w.post(p, Place.Task.STANDS, 0, side * 4.4, 0, 0.8, 0);
        // Ribs of something that came in with the tide, up the wall to both sides of the bench.
        for (int k = -1; k <= 1; k += 2) {
            for (int j = 0; j < 5; j++) {
                double a = Math.PI + k * (1.05 + 0.02 * j);
                p.own().line((in - 0.25 - 0.09 * j * j) * Math.sin(a), 0.6 * j, -(in - 0.25 - 0.09 * j * j) * Math.cos(a), (in - 0.25 - 0.09 * (j + 1) * (j + 1)) * Math.sin(a), 0.6 * (j + 1), -(in - 0.25 - 0.09 * (j + 1) * (j + 1)) * Math.cos(a), 0, PLASTER);
            }
        }
        Slung.hammock(w, p, -side * 5.6, 2.1, 2.2, -side * 2.2, 2.1, in - 0.6, CLOTH);
        Pen t = p.at(side * 2.6, 0, 2.2).turned(side * 0.4);
        Parts.table(w, t, 1.5, 1);
        Parts.stool(w, t.at(0, 0, -0.6));
        w.post(t, Place.Task.MENDS, 0, 0, 0, -0.6, Math.PI);
        w.post(p, Place.Task.SITS, -1, -side * 4, 0, 4.1, -side * 0.7);
        w.loose(t, Role.LIGHT, 0.3, 0.75, 0.5);
        Lodges.hung(w, p, side * 3.4, 4.6, 1.2, 1.4);
        Lodges.hung(w, p, -side * 3.4, 4.6, 1.2, 1.4);
        // Outside, over the door, one that is seen from the water.
        Pen o = p.at(side * 7.3, 0, 0).turned(side * Math.PI / 2);
        o.fill(-0.13, 2.9, -0.9, 0.12, 3.15, 0.4, w.stuff.iron());
        Lodges.hung(w, o, 0, 2.9, -0.7, 0);
    }
}
