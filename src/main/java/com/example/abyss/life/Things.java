package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Sculpt.Form;

import java.util.concurrent.atomic.AtomicReferenceArray;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.disc;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * What every kind of thing looks like by itself, and how it lies on the ground and sits in somebody's hands. What the people
 * of the island hold at their work is made of the same shapes ({@link Look.Held}). Made the first time each is asked for.
 */
public final class Things {

    /** How a thing is held. */
    public enum Grip {
        /** On the open hand, upright. */
        PALM,
        /** By its handle, pointing away from the fist. */
        HAFT,
        /** From the fist, always straight down. */
        HANG,
        /** In both arms or over a shoulder, as whoever carries it at work does. */
        ARMS
    }

    /**
     * One kind's shape. The figure has one joint, at the point it is held by.
     *
     * @param upright its length goes up, so it is turned over to lie down, and to point forward in a hand
     * @param x0      the box it fills, in units
     */
    public record Thing(Figure figure, Grip grip, boolean upright, float x0, float y0, float z0, float x1, float y1, float z1) {

        /** How wide and tall it is as it lies, in blocks. */
        public double[] size() {
            float tall = upright ? z1 - z0 : y1 - y0;
            float deep = upright ? y1 - y0 : z1 - z0;
            return new double[]{Math.min(x1 - x0, deep) * Look.UNIT, tall * Look.UNIT};
        }

        /** Half its greatest length, in blocks. */
        public float reach() {
            return Math.max(x1 - x0, Math.max(y1 - y0, z1 - z0)) * Look.UNIT * 0.5f;
        }

        /** How high the lowest corner of the box it fills is, where it is held like that. */
        float lowest(Affine a) {
            float[] p = figure.pivot(0);
            return a.y + Math.min(a.ay * (x0 - p[0]), a.ay * (x1 - p[0])) + Math.min(a.by * (y0 - p[1]), a.by * (y1 - p[1])) + Math.min(a.cy * (z0 - p[2]), a.cy * (z1 - p[2]));
        }

        /** Lays it down with the middle of its underside at a place from the camera. */
        public Affine lie(Affine a, float x, float y, float z, float yaw, float scale) {
            a.stand(x, y, z, yaw, Look.UNIT * scale);
            float[] p = figure.pivot(0);
            if (upright) {
                return a.move(p[0] - (x0 + x1) / 2, z1 - p[2], p[1] - (y0 + y1) / 2).pitch((float) (Math.PI / 2));
            }
            return a.move(p[0] - (x0 + x1) / 2, p[1] - y0, p[2] - (z0 + z1) / 2);
        }

        /** Turns it about its middle, as if it were floating there. */
        public Affine float_(Affine a, float x, float y, float z, float yaw, float pitch, float scale) {
            float[] p = figure.pivot(0);
            return a.stand(x, y, z, yaw, Look.UNIT * scale).pitch(pitch).move(p[0] - (x0 + x1) / 2, p[1] - (y0 + y1) / 2, p[2] - (z0 + z1) / 2);
        }

        /**
         * Shows it lying in a bag's slots, as flat as something in a relief: its broad side towards who looks, whichever way round fills the
         * slots best.
         *
         * @param r0     along the slots' rows, to the right as it is seen
         * @param u0     and up
         * @param wide   how many blocks its slots are wide and high while it isn't turned
         * @param most   how many times its size it is shown at most
         * @param deep   how many blocks it may stand out
         * @param turned lying on its right side, a quarter round
         * @param lean   radians it is turned about its own upright
         */
        public Affine slot(Affine a, float x, float y, float z, float[] r0, float[] u0, float wide, float high, float most, float deep, boolean turned, float lean) {
            float[] d = {(x1 - x0) * Look.UNIT, (y1 - y0) * Look.UNIT, (z1 - z0) * Look.UNIT};
            int right = 0;
            int up = 1;
            float size = 0;
            float best = 0;
            for (int r = 0; r < 3; r++) {
                for (int u = 0; u < 3; u++) {
                    float s = Math.min(most, Math.min(wide / d[r], high / d[u]));
                    float filled = s * s * d[r] * d[u] * (u == 1 ? 1.3f : 1); // rather standing up
                    // Better by more than a rounding: what is as wide as it is deep would turn round with every breath otherwise.
                    if (r != u && filled > best * 1.001f) {
                        best = filled;
                        size = s * 0.88f;
                        right = r;
                        up = u;
                    }
                }
            }
            int out = 3 - right - up;
            boolean even = (up - right + 3) % 3 == 1;
            float[] r = turned ? new float[]{-u0[0], -u0[1], -u0[2]} : r0;
            float[] u = turned ? r0 : u0;
            float[] o = {r0[1] * u0[2] - r0[2] * u0[1], r0[2] * u0[0] - r0[0] * u0[2], r0[0] * u0[1] - r0[1] * u0[0]}; // towards who looks
            float flat = Math.min(1, deep / (d[out] * size));
            float c = (float) Math.cos(lean);
            float s = (float) Math.sin(lean);
            float[][] to = new float[3][3];
            for (int k = 0; k < 3; k++) {
                to[right][k] = (r[k] * c + o[k] * s) * (even ? 1 : -1) * size * Look.UNIT;
                to[up][k] = u[k] * size * Look.UNIT;
                to[out][k] = (o[k] * c - r[k] * s) * flat * size * Look.UNIT;
            }
            a.ax = to[0][0];
            a.ay = to[0][1];
            a.az = to[0][2];
            a.bx = to[1][0];
            a.by = to[1][1];
            a.bz = to[1][2];
            a.cx = to[2][0];
            a.cy = to[2][1];
            a.cz = to[2][2];
            a.x = x;
            a.y = y;
            a.z = z;
            float[] p = figure.pivot(0);
            return a.move(p[0] - (x0 + x1) / 2, p[1] - (y0 + y1) / 2, p[2] - (z0 + z1) / 2);
        }
    }

    private static final AtomicReferenceArray<Thing> MADE = new AtomicReferenceArray<>(Kind.values().length);

    private static final int TARNISH = 0x9c8a4e, VOID = 0x1d1836, STAR = glow(0xe6e0ff, 0.9f), GLASS = 0xbfe0e2, CORK = 0xa07a52, OLDCLOTH = 0x9a8a78, OLDHOOD = 0x7a6470,
            SAND = 0xd8bd84, SAC = glow(0xdccaf2, 0.25f), SACVEIN = 0x9f78c9, MEMBRANE = 0xf0b39a, MEMBVEIN = 0xc8806a, FIN = 0x2f7480, GILL = glow(0x46e6cf, 0.45f),
            SHELL = 0x8d9088, RIDGE = 0xc9c3b1, SUCKER = 0xd98d8f, BARK = 0x6a4a2f, BARKDARK = 0x4b3320, MOSS = 0x6f8f3d, LEAF = 0x8fb24a, CHAR = 0x2b1a14,
            VEIN = glow(0xff7a22, 0.8f), EMBER = glow(0xfff0b8, 1), RUNE = glow(0x9ef7ff, 0.8f), TEAL = glow(0x5ff0dc, 0.8f), LAMPGLOW = glow(0xffe08a, 1), DARK = 0x26282b,
            RUST = 0x7a4a30, STEEL = 0xaeb4ba, STONE = 0x77746e;

    private Things() {
    }

    /** The shape of a kind. Whoever asks first makes it, a few milliseconds' work, and nobody waits for anybody else's. */
    /** A stone picked up from the ground to be thrown: there is always one, and nobody carries it about. */
    public static final com.example.abyss.item.Item PEBBLE = new com.example.abyss.item.Item(Kind.STONE);
    private static Thing pebble;
    private static Thing uncorked;

    /** How that very thing looks. */
    public static synchronized Thing of(com.example.abyss.item.Item i) {
        if (i != PEBBLE) {
            if (i.kind() == Kind.BOTTLED_NOON && i.marks() == 1) {
                if (uncorked == null) {
                    uncorked = noon(new Sculpt(), true);
                }
                return uncorked;
            }
            Thing own = i.kind().keeps() || i.marks() != 0 ? Relics.of(i) : null;
            return own == null ? of(i.kind()) : own;
        }
        if (pebble == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 1, 1);
            s.put(ball(0, 1, 1.2f, 2.1f), 0x7d7a74);
            s.put(ball(0.8f, 1.5f, 0.2f, 1.5f), 0x8b8880);
            pebble = done(s, Grip.HAFT, false);
        }
        return pebble;
    }

    /** The two halves of something that was cut through in the middle, across its longest side. */
    public static Thing[] halves(com.example.abyss.item.Item i) {
        Thing whole = of(i);
        boolean up = whole.y1 - whole.y0 > whole.z1 - whole.z0;
        float m = up ? (whole.y0 + whole.y1) / 2 : (whole.z0 + whole.z1) / 2;
        Thing[] two = new Thing[2];
        for (int k = 0; k < 2; k++) {
            // The other half is cut away.
            float x0 = whole.x0 - 2;
            float x1 = whole.x1 + 2;
            CUTS.set(up ? box(x0, k == 0 ? whole.y0 - 2 : m, whole.z0 - 2, x1, k == 0 ? m : whole.y1 + 2, whole.z1 + 2)
                    : box(x0, whole.y0 - 2, k == 0 ? whole.z0 - 2 : m, x1, whole.y1 + 2, k == 0 ? m : whole.z1 + 2));
            try {
                two[k] = make(i.kind());
            } catch (RuntimeException e) {
                two[k] = whole; // it has a shape of its own that isn't cut
            } finally {
                CUTS.remove();
            }
        }
        return two;
    }

    /** What is cut off whatever is shaped just now, on this thread. */
    private static final ThreadLocal<Form> CUTS = new ThreadLocal<>();

    public static Thing of(Kind k) {
        Thing t = MADE.get(k.ordinal());
        if (t == null) {
            MADE.compareAndSet(k.ordinal(), null, make(k));
            t = MADE.get(k.ordinal());
        }
        return t;
    }

    /** Makes them all, before a frame has to. */
    static void all() {
        for (Kind k : Kind.values()) {
            of(k);
        }
    }

    /** How wide and how tall a kind lies, in blocks. */
    public static double[] size(Kind k) {
        return of(k).size();
    }

    /** What somebody at work holds, as a kind of thing. */
    static Kind kind(Look.Held h) {
        return h == null ? null : Kind.named(h.name());
    }

    static Look.Held held(Kind k) {
        for (Look.Held h : Look.Held.values()) {
            if (!h.shown() && h.name().equals(k.name())) {
                return h;
            }
        }
        return null;
    }

    private static Thing slung;

    /** The same as it hangs from somebody's belt: a coil of rope is hung up by its turns, and doesn't lie flat on the air. */
    static synchronized Thing hung(Kind k) {
        if (k != Kind.COIL) {
            return of(k);
        }
        if (slung == null) {
            Sculpt s = new Sculpt();
            RopeCoil.hanging(s);
            slung = done(s, Grip.HANG, false);
        }
        return slung;
    }

    private static Thing make(Kind k) {
        Look.Held h = held(k);
        if (h != null && k != Kind.COIL) { // that is worn, and lies differently
            boolean between = h.on < 0;
            boolean arms = h.on == Look.WAIST;
            float[] p = between ? new float[]{0, -8, 0} : arms ? new float[]{0, 30, 0} : new float[]{h.on == Look.ELBOW_R ? -9.3f : 9.3f, 24.2f, 1.8f};
            Grip g = arms ? Grip.ARMS : k == Kind.PAIL || k == Kind.FISH ? Grip.HANG : k == Kind.MUG || k == Kind.LEDGER ? Grip.PALM : Grip.HAFT;
            return done(Look.alone(h, p[0], p[1], p[2]), g, between);
        }
        Sculpt s = new Sculpt();
        return switch (k) {
            case COIL -> {
                RopeCoil.lying(s);
                yield done(s, Grip.ARMS, false);
            }
            case ENDLESS_ROPE -> {
                s.joint(0, 9.4f, 0);
                s.put(new Form((x, y, z) -> (float) Math.hypot(Math.hypot(x, y - 5.2f) - 3.8f, z * 0.6f) - 1.3f, -6, -1, -4, 6, 11, 4),
                        (x, y, z) -> Math.floorMod((int) Math.floor((Math.atan2(y - 5.2, x) + 4) * 4 + z), 2) == 0 ? Look.ROPE : 0x8f7647);
                s.put(rod(3.4f, 2, 1.4f, 5.6f, 0.6f, 4.4f, 0.6f), Look.ROPE);
                s.put(ball(5.9f, 0.9f, 5, 1), LAMPGLOW);
                s.put(rod(0, 8.4f, -1.8f, 0, 8.4f, 1.8f, 1.2f), Look.BRASS);
                yield done(s, Grip.HANG, false);
            }
            case ROCKSIGHT_LANTERN -> {
                s.joint(0, 12.6f, 0);
                lantern(s, LAMPGLOW, Look.BRASS, true);
                yield done(s, Grip.HANG, false);
            }
            case LAMP -> {
                s.joint(0, 12.6f, 0);
                lantern(s, glow(0xffb75a, 0.9f), Look.IRON, false);
                yield done(s, Grip.HANG, false);
            }
            case DEPTH_METER -> {
                s.joint(0, 0, 0);
                s.put(rod(0, 0.8f, -6, 0, 0.8f, 6, 1.1f), Look.LEATHER);
                s.put(disc(0, 0, 4, 0, 2.6f), Look.BRASS);
                s.put(disc(0, 0, 3.2f, 2, 3), DARK);
                s.put(rod(0, 3, 0, 1.4f, 3, 1.8f, 0.45f), TEAL);
                for (int i = 0; i < 8; i++) {
                    s.put(ball(2.6f * (float) Math.cos(i * 0.785), 3, 2.6f * (float) Math.sin(i * 0.785), 0.4f), i == 1 ? TEAL : Look.CREAM);
                }
                yield done(s, Grip.PALM, false);
            }
            case BREATH_ANCHOR -> {
                s.joint(0, 12, 0);
                s.put(rod(0, 2, 0, 0, 16, 0, 0.9f, 0.7f), Look.IRON);
                s.put(rod(0, 3, 0, 0, 0, 0, 0.9f, 0.1f), Look.IRON);
                for (int i = 0; i < 3; i++) {
                    float a = i * 2.094f;
                    s.put(rod(0, 13.6f, 0, 3.6f * (float) Math.cos(a), 17, 3.6f * (float) Math.sin(a), 0.6f, 0.4f), Look.BONE);
                }
                s.paint(box(-2, 5, -2, 2, 11, 2).where((x, y, z) -> Math.floorMod((int) Math.floor(y * 1.5f), 3) == 0), RUNE);
                yield done(s, Grip.HAFT, true);
            }
            case JOINT_PICK -> {
                s.joint(0, 6, 0);
                s.put(rod(0, 0, 0, 0, 23, 0, 0.8f), Look.WOOD);
                s.put(rod(0, 4, 0, 0, 7.6f, 0, 1.1f), Look.LEATHER);
                s.put(rod(0, 23, 0, 0, 20.6f, 7.4f, 1.3f, 0.35f), Look.IRON);
                s.put(rod(0, 23, 0, 0, 21.4f, -6.4f, 1.3f, 0.45f), Look.IRON);
                s.put(ball(0, 23, 0, 1.5f), RUNE);
                yield done(s, Grip.HAFT, true);
            }
            case NAIL -> {
                s.joint(0, 10, 0);
                s.put(rod(0, 0.4f, 0, 0, 15, 0, 0.35f, 1.5f), (x, y, z) -> noise(x * 0.6f, y * 0.4f, z * 0.6f) > 0.6f ? RUST : Look.IRON);
                s.put(disc(0, 0, 3.4f, 15, 17), (x, y, z) -> noise(x * 0.5f, 3, z * 0.5f) > 0.52f ? RUST : 0x565b61);
                s.put(ball(0, 0.9f, 0, 0.7f), STAR);
                yield done(s, Grip.HAFT, true);
            }
            case GRAPNEL -> {
                Relics.Held held = RelicsGear.grapnel(s, true, true);
                yield done(s, held.grip(), held.upright());
            }
            case PEG -> {
                s.joint(0, 6, 0);
                s.put(rod(0, 0.3f, 0, 0, 9, 0, 0.3f, 0.8f), (x, y, z) -> noise(x * 0.6f, y * 0.5f, z * 0.6f) > 0.62f ? RUST : Look.IRON);
                s.put(new Form((x, y, z) -> (float) Math.hypot(Math.hypot(x, y - 9.6f) - 1.5f, z) - 0.55f, -3, 7, -1, 3, 12, 1), Look.IRON);
                s.put(disc(0, 0, 1.3f, 8.2f, 9.2f), 0x565b61);
                yield done(s, Grip.PALM, true);
            }
            case HALF_DOOR -> {
                s.joint(4, 24, 0);
                // The torn edge is at the left of what is a door's left half.
                s.put(field(-3, 0, -1.4f, 13, 44, 1.4f, (x, y, z) -> x > torn(y) && x < 9 && y < 38), (x, y, z) -> Math.floorMod((int) Math.floor(x / 3), 2) == 0 ? Look.PLANK : 0x84603a);
                s.put(field(-3, 0, -2, 13, 44, 2, (x, y, z) -> x >= 9 && x < 12 || y >= 38 && x > torn(y) && x < 12), Look.TIMBER);
                for (int y = 8; y <= 30; y += 22) {
                    s.put(box(3, y, -2, 9, y + 2, 2), Look.IRON);
                }
                s.fill(field(-6, 1, -0.4f, 6, 38, 0.4f, (x, y, z) -> x <= torn(y) && x > torn(y) - 1.6f), glow(0xffd28a, 0.8f));
                s.put(ball(5, 19, 2.4f, 1.2f), Look.BRASS);
                yield done(s, Grip.ARMS, false);
            }
            case JAR_OF_QUIET -> {
                s.joint(0, 0, 0);
                s.put(disc(0, 0, 3.8f, 0, 0.9f), DARK);
                s.put(rod(0, 3.8f, 0, 0, 7, 0, 3.6f), (x, y, z) -> hash((int) Math.floor(x * 1.5f), (int) Math.floor(y * 1.5f), (int) Math.floor(z * 1.5f)) < 0.05f ? STAR : VOID);
                s.paint(field(-5, 0, -5, 5, 11, 5, (x, y, z) -> Math.abs(x) < 0.5f || Math.abs(z) < 0.5f), GLASS);
                s.put(disc(0, 0, 2.8f, 10.4f, 13.4f), 0x8f2f33);
                s.put(disc(0, 0, 3.2f, 10, 11), Look.ROPE);
                yield done(s, Grip.PALM, false);
            }
            case BOTTLED_NOON -> noon(s, false);
            case DARK_LANTERN -> {
                s.joint(0, 12.6f, 0);
                lantern(s, VOID, 0x2b2a33, true);
                s.put(ball(0, 4.8f, 0, 2.2f), (x, y, z) -> hash(Math.round(x * 1.5f), Math.round(y * 1.5f), Math.round(z * 1.5f)) < 0.07f ? STAR : VOID);
                yield done(s, Grip.HANG, false);
            }
            case EARLY_MAP -> {
                s.joint(0, 1.6f, 0);
                s.put(rod(-7, 1.6f, 0, 7, 1.6f, 0, 1.6f), Look.CREAM);
                s.put(box(-7, 0, 0, 7, 0.7f, 7), (x, y, z) -> Math.abs(noise(x * 0.35f + 4, 1, z * 0.35f) - 0.5f) < 0.07f ? Look.LEATHER2 : Math.abs(z - 3.5f - Math.sin(x * 0.6f) * 1.6f) < 0.6f ? Look.RED : Look.CREAM);
                for (int e = -1; e <= 1; e += 2) {
                    s.put(rod(e * 7, 1.6f, 0, e * 9, 1.6f, 0, 0.9f), Look.GOLD2);
                }
                yield done(s, Grip.PALM, false);
            }
            case UPWARD_BUCKET -> {
                s.joint(0, 13, 0);
                s.put(new Form((x, y, z) -> (float) Math.hypot(x, z) - 3.4f - y * 0.12f, -5.4f, 0, -5.4f, 5.4f, 8, 5.4f),
                        (x, y, z) -> Math.abs(y - 2) < 0.6f || Math.abs(y - 6.4f) < 0.6f ? Look.IRON : Math.floorMod((int) Math.floor((Math.atan2(z, x) + 4) * 3), 2) == 0 ? Look.PLANK : 0x84603a);
                s.put(new Form((x, y, z) -> (float) Math.hypot(x, z) - 3.4f * (1 - (y - 7) * 0.13f), -4, 7, -4, 4, 12.4f, 4), (x, y, z) -> noise(x * 0.6f, y * 0.3f, z * 0.6f) > 0.6f ? 0xcfe6ee : 0x4d93b8);
                s.put(ball(0.8f, 13.4f, 0.4f, 0.8f), 0x4d93b8);
                s.put(ball(-0.6f, 15.4f, -0.4f, 0.6f), 0x4d93b8);
                for (int e = -1; e <= 1; e += 2) {
                    s.put(rod(e * 4.3f, 7, 0, 0, 13, 0, 0.45f), Look.IRON);
                }
                yield done(s, Grip.HANG, false);
            }
            case EMBER_HEART -> {
                s.joint(0, 0, 0);
                Form[] parts = {egg(-1.9f, 7, 0, 3.5f, 3.7f, 3.1f), egg(1.9f, 7, 0, 3.5f, 3.7f, 3.1f), rod(0, 6, 0, 0.4f, 1.4f, 0, 3.6f, 0.8f)};
                for (Form f : parts) {
                    s.put(f, (x, y, z) -> Math.abs(noise(x * 0.42f + 5, y * 0.42f, z * 0.42f) - 0.5f) < 0.05f ? VEIN : CHAR);
                }
                s.put(egg(0.4f, 6.4f, 2.6f, 1.2f, 1.5f, 1.2f), EMBER);
                s.put(rod(-1.4f, 10, 0, -2, 13, -0.4f, 1.2f, 0.9f), CHAR);
                s.put(rod(1.4f, 10, 0, 2.8f, 12, 0.3f, 1, 0.8f), CHAR);
                yield done(s, Grip.PALM, false);
            }
            case FLOATER_SACS -> {
                s.joint(0, 0, 0);
                s.put(egg(0, 1.4f, 0, 2.6f, 1.5f, 2.2f), STONE);
                float[][] sacs = {{-2.8f, 9, 0.6f, 3}, {2.8f, 8.4f, -0.8f, 3.3f}, {0.2f, 13, 0, 2.7f}};
                for (float[] c : sacs) {
                    s.put(ball(c[0], c[1], c[2], c[3]), (x, y, z) -> Math.abs(x - c[0]) < 0.4f || Math.abs(z - c[2]) < 0.4f ? SACVEIN : SAC);
                    s.fill(rod(0, 2, 0, c[0], c[1] - c[3], c[2], 0.5f), SACVEIN);
                }
                yield done(s, Grip.PALM, false);
            }
            case GLIDER_MEMBRANE -> {
                s.joint(0, 1, 0);
                s.put(field(-9, 0, -1, 9, 11, 1, (x, y, z) -> Math.abs(z) < 0.6f && Math.hypot(x, y - 1) < 9 - Math.abs(Math.sin(Math.atan2(y - 1, x) * 5)) * 1.6),
                        (x, y, z) -> Math.abs(Math.sin(Math.atan2(y - 1, x) * 5)) < 0.17 ? Look.BONE : noise(x * 0.5f, y * 0.5f, 1) > 0.6f ? MEMBVEIN : MEMBRANE);
                s.put(rod(0, 1, -1.6f, 0, 1, 1.6f, 1.5f), Look.BONE);
                yield done(s, Grip.PALM, false);
            }
            case LIMPET_GRIP -> {
                s.joint(0, 0, 0);
                s.put(egg(0, 1.2f, 0, 5.6f, 1.6f, 5), (x, y, z) -> noise(x * 0.3f, y, z * 0.3f) > 0.5f ? 0x8b8984 : STONE);
                s.put(new Form((x, y, z) -> (float) Math.hypot(x, z * 1.1f) - (9.4f - y) * 0.68f, -5.6f, 2.2f, -5.4f, 5.6f, 9.4f, 5.4f),
                        (x, y, z) -> Math.floorMod((int) Math.floor((Math.atan2(z, x) + 4) * 4), 2) == 0 ? SHELL : RIDGE);
                for (int i = 0; i < 6; i++) {
                    s.put(ball(5 * (float) Math.cos(i * 1.05), 2.2f, 4.6f * (float) Math.sin(i * 1.05), 0.8f), SUCKER);
                }
                yield done(s, Grip.PALM, false);
            }
            case HEARTWOOD -> {
                s.joint(0, 0, 0);
                s.put(egg(0, 4.4f, 0, 4.6f, 4.4f, 3.8f), (x, y, z) -> Math.floorMod((int) Math.floor(Math.hypot(x, y - 4.4) * 1.3), 2) == 0 && z > 2 ? 0xb98a52 : noise(x * 0.6f, y * 0.3f, z * 0.6f) > 0.56f ? BARKDARK : BARK);
                s.paint(egg(0, 7, 0, 5, 3, 4).where((x, y, z) -> y > 6.6f), MOSS);
                s.put(rod(1, 8, 0, 2.6f, 13, -0.6f, 0.7f, 0.4f), BARK);
                s.put(egg(3.4f, 13.4f, -0.6f, 1.7f, 0.9f, 1.5f), LEAF);
                s.put(egg(1.2f, 11.8f, 0.6f, 1.3f, 0.7f, 1.2f), LEAF);
                yield done(s, Grip.PALM, false);
            }
            case BRINE_GILLS -> {
                s.joint(0, 0, 0);
                for (int e = -1; e <= 1; e += 2) {
                    int side = e;
                    s.put(field(e > 0 ? 0.4f : -4.6f, 0, -5.4f, e > 0 ? 4.6f : -0.4f, 11, 5.4f, (x, y, z) -> {
                        double r = Math.hypot(y - 1, z);
                        return r < 9 - Math.abs(Math.sin(Math.atan2(y - 1, z) * 5)) * 1.4 && Math.abs(x - side * (0.9 + r * 0.33)) < 0.6 && Math.abs(z) < 5.2;
                    }), (x, y, z) -> Math.floorMod((int) Math.floor(Math.atan2(y - 1, z) * 10 / Math.PI + 20), 2) == 0 ? GILL : FIN);
                }
                s.put(egg(0, 1, 0, 1.6f, 1.2f, 4.4f), FIN);
                yield done(s, Grip.PALM, false);
            }
            case SWARM -> {
                s.joint(0, 0, 0);
                for (int y = 0; y <= 16; y += 16) {
                    s.put(disc(0, 0, 4.6f, y, y + 1), Look.WOOD);
                }
                for (int i = 0; i < 3; i++) {
                    float a = i * 2.094f + 0.5f;
                    s.put(rod(3.9f * (float) Math.cos(a), 1, 3.9f * (float) Math.sin(a), 3.9f * (float) Math.cos(a), 16, 3.9f * (float) Math.sin(a), 0.5f), Look.WOOD);
                }
                s.put(field(-4, 1, -4, 4, 16, 4, (x, y, z) -> Math.hypot(x, z) < waist(y) && (y < 4.4 - Math.hypot(x, z) * 0.5 || y > 9 && y < 12.4)), SAND);
                s.put(field(-4, 1, -4, 4, 16, 4, (x, y, z) -> Math.abs(Math.hypot(x, z) - waist(y)) < 0.5 && !(x > 0.6f && z > -0.5f && y > 7 && y < 14.5f)
                        && (Math.abs(x) < 0.5f || Math.abs(z) < 0.5f || Math.abs(y - 8.5f) < 1.4f)), GLASS);
                s.put(field(1, 5, -2, 9, 14, 5, (x, y, z) -> hash(Math.round(x * 1.5f) + 2, Math.round(y * 1.5f), Math.round(z * 1.5f)) < 0.16f * (1 - (x - 1) / 9) && Math.abs(y - (12 - (x - 1) * 0.4f)) < 2.2f), SAND);
                yield done(s, Grip.PALM, false);
            }
            case HOLLOW_CHEST -> {
                s.joint(0, 15.6f, 0);
                s.put(disc(0, 0, 5.4f, 0, 1), TARNISH);
                for (int i = 0; i < 11; i++) {
                    if (i == 2) {
                        continue;
                    }
                    double a = i / 11.0 * Math.PI * 2 + 0.35;
                    float x = (float) Math.cos(a) * 4.8f;
                    float z = (float) Math.sin(a) * 4.8f;
                    s.put(rod(x, 1, z, x, 9, z, 0.45f), TARNISH);
                    for (int n = 0; n < 5; n++) {
                        double t = n / 5.0 * Math.PI / 2;
                        double u = (n + 1) / 5.0 * Math.PI / 2;
                        s.put(rod(x * (float) Math.cos(t), 9 + 4.6f * (float) Math.sin(t), z * (float) Math.cos(t), x * (float) Math.cos(u), 9 + 4.6f * (float) Math.sin(u), z * (float) Math.cos(u), 0.45f), TARNISH);
                    }
                }
                s.put(new Form((x, y, z) -> (float) Math.hypot(Math.hypot(x, z) - 4.8, y - 5.5) - 0.5f, -6, 4, -6, 6, 7, 6), TARNISH);
                s.put(new Form((x, y, z) -> (float) Math.hypot(Math.hypot(x, y - 14.8) - 1.2, z) - 0.5f, -2, 13, -1, 2, 17, 1), TARNISH);
                s.put(egg(0, 6, 0, 2.8f, 3.2f, 2.8f), (x, y, z) -> hash(Math.round(x * 1.5f), Math.round(y * 1.5f), Math.round(z * 1.5f)) < 0.12f ? STAR : VOID);
                yield done(s, Grip.HANG, false);
            }
            case PASSENGER -> {
                s.joint(0, 0, 0);
                s.put(egg(0, 5.6f, 0, 2.8f, 3.8f, 2.2f), OLDCLOTH);
                for (int e = -1; e <= 1; e += 2) {
                    s.put(rod(e * 1.4f, 3, 0, e * 2.2f, 0.9f, 1.6f, 1.2f, 1), OLDCLOTH);
                    s.put(rod(e * 2.4f, 7.6f, 0, e * 4.6f, 4.6f, 0.8f, 0.95f, 0.8f), OLDCLOTH);
                }
                s.put(rod(0, 6, 2.1f, 0, 8, 2, 0.4f), Look.SCARF);
                s.put(egg(0, 11.6f, 0.1f, 2.9f, 3.1f, 2.8f), 0x2a2422);
                s.put(egg(0, 11.8f, -0.2f, 3.8f, 4.1f, 3.8f).where((x, y, z) -> !(z > 1.2f && Math.pow(x / 2.3, 2) + Math.pow((y - 11.5) / 2.5, 2) < 1)), OLDHOOD);
                s.put(rod(0.2f, 15, -1, 1.2f, 17, -2.6f, 1.2f, 0.4f), OLDHOOD);
                s.put(ball(-1.1f, 12, 2.8f, 0.7f), Look.EYE);
                s.put(ball(1.1f, 12, 2.8f, 0.7f), glow(0xffe9a8, 0.9f));
                yield done(s, Grip.PALM, false);
            }
            case SMALL_WEATHER -> {
                s.joint(0, 0, 0);
                s.put(field(-5, 0, -5, 5, 12, 5, (x, y, z) -> {
                    double r = Math.hypot(x, z);
                    double wall = y < 7.6 ? 4.6 : 4.6 - (y - 7.6);
                    return Math.abs(r - wall) < 0.5 && (Math.abs(x) < 0.5f || Math.abs(z) < 0.5f || y < 1.2f || y > 10.6f) || y < 0.8f && r < 4.6;
                }), GLASS);
                s.put(egg(0, 6.2f, 0, 3.6f, 3, 3.4f).where((x, y, z) -> noise(x * 0.8f, y * 0.8f, z * 0.8f) > 0.3f), 0xcdd8de);
                s.fill(field(-3, 1, -3, 3, 4, 3, (x, y, z) -> Math.hypot(x, z) < 3 && hash(Math.round(x * 1.5f), 1, Math.round(z * 1.5f)) < 0.3f), 0x7fb6d8);
                s.put(disc(0, 0, 2.7f, 11, 12.4f), GLASS);
                s.put(disc(0, 0, 2.5f, 12.4f, 15), CORK);
                yield done(s, Grip.PALM, false);
            }
            case COINS -> {
                s.joint(0, 0, 0);
                float[][] at = {{0, 0, 0}, {2.4f, 0.8f, 0}, {-1.8f, 2, 0}, {0.6f, -2.2f, 0}, {0.3f, 0.3f, 1}, {1.6f, 0.2f, 1}, {0.7f, 0.5f, 2}};
                for (int i = 0; i < at.length; i++) {
                    s.put(disc(at[i][0], at[i][1], 1.35f, at[i][2] * 0.67f, at[i][2] * 0.67f + 0.66f), i % 3 == 1 ? Look.GOLD2 : Look.GOLD);
                }
                yield done(s, Grip.PALM, false);
            }
            case KNIFE -> {
                s.joint(0, 1, 0);
                s.put(rod(0, 1, -2, 0, 1, 2, 0.75f), Look.WOOD);
                s.put(box(-0.4f, 0.4f, 2, 0.4f, 1.8f, 8), STEEL);
                s.put(box(-0.4f, 0.4f, 8, 0.4f, 1.1f, 9.4f), STEEL);
                yield done(s, Grip.HAFT, false);
            }
            case ARROW -> {
                // One cube thick, so it has to lie where there is one.
                s.joint(0.33f, 1, 0);
                s.put(box(0, 0.7f, -9, 0.65f, 1.3f, 8), Look.WOOD);
                s.put(box(0, 0, -9, 0.65f, 1.9f, -5.5f), Look.WHITE);
                s.put(box(-0.6f, 0.7f, -9, 1.3f, 1.3f, -5.5f), Look.WHITE);
                s.put(box(-0.6f, 0.7f, 8, 1.3f, 1.3f, 9.3f), STEEL);
                s.put(box(0, 0.7f, 9.3f, 0.65f, 1.3f, 10.6f), STEEL);
                yield done(s, Grip.HAFT, false);
            }
            case SWORD -> {
                s.joint(0, 1.2f, 0);
                s.put(rod(0, 1.2f, -2.6f, 0, 1.2f, 2, 0.8f), Look.LEATHER);
                s.put(ball(0, 1.2f, -3.4f, 1.1f), Look.BRASS);
                s.put(box(-0.7f, -1.6f, 2, 0.7f, 4, 3.2f), Look.BRASS);
                s.put(box(-0.4f, 0.2f, 3.2f, 0.4f, 2.4f, 22), STEEL);
                s.put(box(-0.4f, 0.9f, 22, 0.4f, 2.2f, 24), STEEL);
                yield done(s, Grip.HAFT, false);
            }
            case POWDER -> {
                s.joint(0, 0, 0);
                s.put(new Form((x, y, z) -> (float) Math.hypot(x, z) - 4 + Math.abs(y - 5) * 0.12f, -4.4f, 0, -4.4f, 4.4f, 10, 4.4f),
                        (x, y, z) -> Math.abs(y - 2) < 0.7f || Math.abs(y - 8) < 0.7f ? Look.IRON : Math.floorMod((int) Math.floor((Math.atan2(z, x) + 4) * 3), 2) == 0 ? 0x8f2f33 : 0x7a282c);
                s.put(rod(0, 10, 0, 1, 13, 0.6f, 0.4f), Look.ROPE);
                s.put(ball(1.1f, 13.4f, 0.7f, 0.6f), glow(0xffb75a, 1));
                yield done(s, Grip.PALM, false);
            }
            case BLOOD_RELIC -> {
                s.joint(0, 11, 0);
                Relic.small(s, 0);
                yield done(s, Grip.ARMS, false);
            }
            case DRESSING -> {
                s.joint(0, 0, 0);
                s.put(rod(-2, 1.7f, 0, 2, 1.7f, 0, 1.7f), Look.WHITE);
                s.put(box(-0.5f, 0, -2, 0.5f, 3.6f, 2), Look.RED);
                yield done(s, Grip.PALM, false);
            }
            case KEY -> {
                s.joint(0, 6, 0);
                s.put(new Form((x, y, z) -> (float) Math.hypot(Math.hypot(x, y - 7.4f) - 1.7f, z) - 0.55f, -3, 5, -1, 3, 10, 1), Look.IRON);
                s.put(rod(0, 0.4f, 0, 0, 5.8f, 0, 0.55f), Look.IRON);
                s.put(box(0, 0.4f, -0.4f, 2, 1.3f, 0.4f), Look.IRON);
                s.put(box(0, 2, -0.4f, 1.6f, 2.8f, 0.4f), Look.IRON);
                yield done(s, Grip.PALM, true);
            }
            case LETTER -> {
                s.joint(0, 0, 0);
                s.put(box(-3, 0, -2, 3, 0.7f, 2), Look.CREAM);
                s.put(box(-0.7f, 0.7f, -0.7f, 0.7f, 1.3f, 0.7f), Look.RED);
                yield done(s, Grip.PALM, false);
            }
            case BREAD -> {
                s.joint(0, 0, 0);
                s.put(egg(0, 1.5f, 0, 1.9f, 1.6f, 3.6f), (x, y, z) -> y > 2.2f && Math.floorMod((int) Math.floor(z), 3) == 0 ? 0xe2b272 : 0xb57a3a);
                yield done(s, Grip.PALM, false);
            }
            case APPLE -> {
                s.joint(0, 0, 0);
                s.put(ball(0, 1.4f, 0, 1.45f), (x, y, z) -> x > 0.6f ? 0xc99a3a : Look.RED);
                s.put(rod(0, 2.6f, 0, 0.3f, 3.6f, 0, 0.35f), BARKDARK);
                yield done(s, Grip.PALM, false);
            }
            case CHEESE -> {
                s.joint(0, 0, 0);
                s.put(disc(0, 0, 3, 0, 2.2f).where((x, y, z) -> !(x > 0 && z > 0 && z < x * 1.4f)), (x, y, z) -> y > 1.6f || Math.hypot(x, z) > 2.4 ? 0xd9a94a : 0xf1dc9c);
                yield done(s, Grip.PALM, false);
            }
            case BOTTLE -> {
                s.joint(0, 0, 0);
                s.put(disc(0, 0, 1.6f, 0, 5), 0x2f4a34);
                s.put(rod(0, 5, 0, 0, 8.4f, 0, 1.4f, 0.6f), 0x2f4a34);
                s.put(box(-1.8f, 1.4f, 0.6f, 1.8f, 3.8f, 1.9f), Look.CREAM);
                s.put(disc(0, 0, 0.7f, 8.4f, 9.4f), CORK);
                yield done(s, Grip.PALM, false);
            }
            case BOWL -> {
                s.joint(0, 0, 0);
                s.put(new Form((x, y, z) -> (float) Math.hypot(x, z) - 1.6f - y * 0.55f, -3.2f, 0, -3.2f, 3.2f, 2.6f, 3.2f), Look.WOOD);
                s.put(disc(0, 0, 2.3f, 2, 2.9f), (x, y, z) -> hash(Math.round(x * 1.5f), 2, Math.round(z * 1.5f)) < 0.25f ? 0x7f9a4a : 0xa85f34);
                yield done(s, Grip.PALM, false);
            }
            case TORCH -> {
                s.joint(0, 6, 0);
                s.put(rod(0, 0, 0, 0.3f, 17, 0.2f, 0.75f, 0.95f), Look.WOOD);
                s.put(rod(0.3f, 16, 0.2f, 0.3f, 21, 0.2f, 1.5f, 1.8f), (x, y, z) -> noise(x, y * 1.6f, z) > 0.52f ? 0x3a2a20 : 0x6b4d34);
                s.put(rod(0.3f, 17.4f, 0.2f, 0.3f, 18, 0.2f, 1.95f), Look.ROPE);
                s.put(egg(0.3f, 22.6f, 0.2f, 1.7f, 2.6f, 1.7f), glow(0xff9a3c, 1));
                s.put(egg(0.5f, 24.6f, 0.1f, 0.8f, 2.1f, 0.8f), glow(0xffd98a, 1));
                yield done(s, Grip.HAFT, false);
            }
            case CAP_LAMP -> {
                Clothes.folded(s, k);
                yield done(s, Grip.PALM, false);
            }
            case FLARE -> {
                s.joint(0, 0, 0);
                s.put(egg(0, 2.5f, 0, 2.5f, 2.6f, 2.5f).where((x, y, z) -> y > 0), 0xa5633f);
                s.put(disc(0, 0, 1.5f, 4.6f, 5.8f), 0x8b5033);
                s.put(disc(0, 0, 1.2f, 5.6f, 6.4f), 0xd9d3c4);
                s.put(rod(0, 6, 0, 1.2f, 8.4f, 0.5f, 0.4f), Look.ROPE);
                s.paint(field(-3, 1.8f, -3, 3, 2.8f, 3, (x, y, z) -> true), 0xd9d3c4);
                yield done(s, Grip.PALM, false);
            }
            case GLOWCAP -> {
                s.joint(0, 0, 0);
                s.put(rod(0, 0, 0, 0.5f, 3.2f, 0.2f, 0.8f, 0.6f), 0xcfe0cf);
                s.put(egg(0.5f, 3.2f, 0.2f, 3, 2.5f, 3).where((x, y, z) -> y > 3), (x, y, z) -> noise(x * 0.9f, y, z * 0.9f) > 0.62f ? glow(0xc9ffe9, 1) : glow(0x54d6b4, 0.75f));
                s.put(rod(1.8f, 0, -1, 2.3f, 1.7f, -1.3f, 0.5f), 0xcfe0cf);
                s.put(egg(2.4f, 1.8f, -1.4f, 1.3f, 1.2f, 1.3f).where((x, y, z) -> y > 1.6f), glow(0x54d6b4, 0.75f));
                yield done(s, Grip.PALM, false);
            }
            case QUICKTHORN -> {
                s.joint(0, 0, 0);
                s.put(ball(0, 2.6f, 0, 2.5f), (x, y, z) -> noise(x * 0.8f, y * 0.8f, z * 0.8f) > 0.55f ? 0x6d5138 : 0x4a3626);
                for (int i = 0; i < 26; i++) {
                    float a = i * 2.4f;
                    float up = 1 - 2 * (i + 0.5f) / 26;
                    float r = (float) Math.sqrt(1 - up * up);
                    float c = (float) Math.cos(a) * r;
                    float n = (float) Math.sin(a) * r;
                    if (up > -0.9f) {
                        s.put(rod(c * 2.2f, 2.6f + up * 2.2f, n * 2.2f, c * 4, 2.6f + up * 4, n * 4, 0.5f, 0.2f), i % 4 == 0 ? 0xc9b184 : 0x8a7350);
                    }
                }
                s.put(rod(0.5f, 5, 0, 1.5f, 7.4f, 0.6f, 0.5f), 0x86b04a);
                s.put(rod(1.5f, 7.4f, 0.6f, 3, 7.6f, 0.4f, 0.5f, 0.35f), 0x9cc65a);
                s.put(egg(3.2f, 6.9f, 0.4f, 0.9f, 0.8f, 0.6f), 0xb4d86a);
                yield done(s, Grip.PALM, false);
            }
            case SKIPSTONE -> {
                s.joint(0, 0, 0);
                s.put(egg(0, 0.9f, 0, 3.5f, 1, 2.9f), (x, y, z) -> {
                    double d = Math.hypot(x - 0.6, z * 1.15);
                    return Math.abs(d - 1) < 0.28 || Math.abs(d - 2.2) < 0.26 ? glow(0x5fd0c4, 0.55f) : noise(x, y, z) > 0.6f ? 0x5d6470 : 0x474d58;
                });
                yield done(s, Grip.PALM, false);
            }
            case BONE_OF_CONTENTION -> {
                s.joint(0, 1, 0);
                s.put(ball(-4.2f, 1.3f, 0, 1.5f), Look.CREAM);
                s.put(ball(-5, 1.3f, 1.1f, 1), Look.CREAM);
                s.put(rod(-4, 1.2f, 0, 5, 1.1f, 3.4f, 1.05f, 0.75f), (x, y, z) -> x > 3 ? 0xb23b34 : x > 0.6f && noise(x, y, z) > 0.5f ? 0xd98a7a : Look.CREAM);
                s.put(rod(-4, 1.2f, 0, 5, 1.1f, -3.4f, 1.05f, 0.75f), (x, y, z) -> x > 3 ? 0x3a62a8 : x > 0.6f && noise(x, y, z) > 0.5f ? 0x8aa4d0 : Look.CREAM);
                yield done(s, Grip.PALM, false);
            }
            case MENDING_THREAD -> {
                // A wooden spool wound full, the end of it trailing off to a needle.
                s.joint(0, 0, 0);
                for (float y = 0; y < 13; y += 11.4f) {
                    s.put(disc(0, 0, 4.7f, y, y + 1.3f), (x, yy, z) -> Math.hypot(x, z) > 3.9 ? 0x7c5a34 : Look.WOOD);
                }
                s.put(disc(0, 0, 1.4f, 0, 14.4f), 0x7c5a34);
                s.put(field(-5, 1.3f, -5, 5, 11.4f, 5, (x, y, z) -> Math.hypot(x, z) < 3.3 + 0.6 * Math.sin((y - 1.3) / 10.1 * Math.PI)), (x, y, z) -> {
                    int row = Math.floorMod((int) Math.floor(y * 1.5f + Math.atan2(z, x) * 0.8f), 5);
                    return row == 0 ? MEND : row % 2 == 1 ? THREAD : THREAD2;
                });
                float[] was = {3.5f, 7, 1};
                for (int i = 1; i <= 14; i++) {
                    float t = i / 14f;
                    float[] at = {3.5f + t * 5, 7 - t * 6.4f + (float) Math.sin(t * 9) * 0.9f, 1 + (float) Math.sin(t * 6) * 2.2f};
                    at[1] = Math.max(0.4f, at[1]);
                    s.put(rod(was[0], was[1], was[2], at[0], at[1], at[2], 0.42f), i % 4 == 0 ? MEND : THREAD);
                    was = at;
                }
                s.put(rod(was[0], was[1], was[2], was[0] + 2, was[1] + 4, was[2] + 0.4f, 0.5f, 0.3f), 0xe6e8ea);
                yield done(s, Grip.PALM, false);
            }
            case MENDING_HANDS -> {
                // A torn glove, sewn up across the back; threads come out where fingers are missing.
                s.joint(0, 0, 0);
                sew(s);
                yield done(s, Grip.PALM, false);
            }
            case QUILLS -> {
                s.joint(0, 0, 0);
                s.put(egg(0, 1.6f, 0, 3.4f, 1.7f, 3).where((x, y, z) -> y > 0), 0x7a5a4c);
                for (int i = 0; i < 19; i++) {
                    float a = i * 2.4f;
                    float r = (float) Math.sqrt(i / 19f) * 2.6f;
                    float c = (float) Math.cos(a) * r;
                    float n = (float) Math.sin(a) * r;
                    float tall = 8.5f - r;
                    s.put(rod(c, 2, n, c * 2, tall, n * 2 - 1, 0.42f, 0.2f), (x, y, z) -> y > tall - 1.8f ? 0x1f1b1d : Math.floorMod((int) Math.floor(y), 4) == 0 ? 0x4a3d38 : 0xe9dfc6);
                }
                yield done(s, Grip.PALM, false);
            }
            case CURTAIN_PELT -> {
                s.joint(0, 0, 0);
                s.put(rod(-6, 1.9f, 0, 6, 1.9f, 0, 1.9f), (x, y, z) -> Math.floorMod((int) Math.floor(x * 0.9f + noise(x, y, z) * 3), 5) < 2 ? 0x3f6a33 : 0x5d8a3f);
                for (int i = 0; i < 9; i++) {
                    float x = -5.5f + i * 1.4f;
                    s.put(rod(x, 1.6f, 1.6f, x + 0.3f, 0.4f, 3.6f + hash(i, 3, 3) * 2, 0.6f, 0.4f), i % 3 == 0 ? 0x7fae52 : 0x4d7a38);
                }
                s.put(disc(0, 0, 0.4f, 0, 0.5f), 0x3f6a33);
                s.paint(field(-1, 0, -3, -0.2f, 5, 3, (x, y, z) -> true), Look.ROPE);
                yield done(s, Grip.ARMS, false);
            }
            case STUMP_FEATHER -> {
                s.joint(0, 1.5f, 0);
                s.put(rod(0, 0, 0, 0, 15, 0, 0.5f, 0.3f), 0xd8c8a8);
                s.put(field(-3, 3, -0.6f, 3, 16, 0.6f, (x, y, z) -> Math.abs(x) < 2.6f * Math.sin(Math.min(1, (y - 3) / 12.5) * Math.PI * 0.86 + 0.3) - (Math.floorMod((int) Math.floor(y * 1.5f), 3) == 0 ? 0.8 : 0)),
                        (x, y, z) -> Math.abs(x) < 0.4f ? 0xd8c8a8 : noise(x * 0.7f, y * 0.35f, 2) > 0.5f ? 0x6d5a48 : 0x40352c);
                yield done(s, Grip.HAFT, true);
            }
            case KNUCKLE -> {
                // One bone with a head on it like a cobble, and what it hung on.
                s.joint(0, 0, 0);
                s.put(rod(0, 2.6f, -4.4f, 0, 2.4f, 1, 1.5f, 1.9f), 0xcfc3ae);
                s.put(egg(0, 3, 3.4f, 3.4f, 3, 3), (x, y, z) -> z > 4.6f || noise(x * 0.7f, y * 0.7f, z * 0.7f) > 0.6f ? 0x8f8a80 : 0xb9b0a0);
                s.put(rod(0, 2.4f, -5.6f, 0.6f, 1.6f, -7, 1.3f, 0.5f), 0x7a4a44);
                yield done(s, Grip.PALM, false);
            }
            case KNUCKLE_PICK -> {
                s.joint(0, 6, 0);
                s.put(rod(0, 0, 0, 0, 23, 0, 0.8f), Look.WOOD);
                s.put(rod(0, 22.6f, 0, 0, 20.4f, -7, 1.3f, 0.5f), Look.IRON);
                s.put(rod(0, 22.8f, 0, 0, 22, 4, 1.4f, 1.5f), 0xcfc3ae);
                s.put(egg(0, 21.4f, 6.4f, 2.4f, 2.6f, 2.8f), (x, y, z) -> z > 7.6f || noise(x * 0.7f, y * 0.7f, z * 0.7f) > 0.6f ? 0x8f8a80 : 0xb9b0a0);
                for (int i = 0; i < 4; i++) {
                    s.put(rod(-1.5f, 21.4f + i * 0.9f, 1 - i * 0.4f, 1.5f, 21.7f + i * 0.9f, 1 - i * 0.4f, 0.5f), Look.ROPE);
                }
                yield done(s, Grip.HAFT, true);
            }
            case SHED_GLASS -> {
                s.joint(0, 0, 0);
                s.put(egg(0, 0.6f, 0, 6, 5, 5).shell(0.8f).where((x, y, z) -> y > 0 && !(x > 2 && z > 1)), (x, y, z) -> noise(x * 0.6f, y * 0.6f, z * 0.6f) > 0.62f ? 0x9fc7d8 : noise(x * 0.4f, y * 0.4f, 7) > 0.5f ? 0x3a3346 : 0x2b2633);
                for (int i = 0; i < 9; i++) {
                    double a = i * 2.4;
                    float r = 1 + (i % 4);
                    float x = (float) Math.cos(a) * r;
                    float z = (float) Math.sin(a) * r;
                    s.put(rod(x, 3.6f, z, x * 1.7f, 6.4f + hash(i, 2, 5) * 3, z * 1.7f, 1.1f, 0.4f), i % 3 == 0 ? 0x4a4258 : 0x2b2633);
                }
                yield done(s, Grip.PALM, false);
            }
            case GLASS_BLADE -> {
                s.joint(0, 1, 0);
                s.put(rod(0, 1, -3, 0, 1, 2.4f, 0.95f), 0x8f7a5e);
                s.put(box(-1, 0.2f, 0, 1, 1.8f, 0.8f), 0x6a5842);
                s.put(field(-0.4f, -1, 2, 0.4f, 4, 15, (x, y, z) -> y > -0.2f + 0.06f * (z - 8) * (z - 8) * 0.12f && y < 2.6f - Math.max(0, z - 9) * 0.34f + (Math.floorMod((int) Math.floor(z * 1.5f), 5) == 0 ? -0.6f : 0)),
                        (x, y, z) -> y < 0.6f ? 0x9fc7d8 : noise(z * 0.5f, y, 3) > 0.55f ? 0x3a3346 : 0x2b2633);
                yield done(s, Grip.HAFT, false);
            }
            case PALE_SKIN -> {
                s.joint(0, 0, 0);
                s.put(box(-4, 0, -3, 4, 1.2f, 3), (x, y, z) -> noise(x * 0.4f, y, z * 0.4f) > 0.56f ? 0xb9a9a4 : 0xd9cdc6);
                s.put(box(-3.6f, 1.2f, -2.8f, 3.8f, 2.2f, 2.4f), (x, y, z) -> noise(x * 0.4f + 5, y, z * 0.4f) > 0.58f ? 0xa8918e : 0xe2d7cf);
                s.put(rod(-4.2f, 1.2f, 0.4f, 4.2f, 1.2f, 0.2f, 1.35f).where((x, y, z) -> Math.abs(z) < 0.5f), Look.ROPE);
                yield done(s, Grip.PALM, false);
            }
            case CANDLE -> {
                s.joint(0, 0, 0);
                s.put(disc(0, 0, 1.9f, 0, 0.7f), Look.BRASS);
                s.put(disc(0, 0, 0.9f, 0.7f, 4), Look.CREAM);
                s.put(egg(0, 5, 0, 0.6f, 1.1f, 0.6f), LAMPGLOW);
                yield done(s, Grip.PALM, false);
            }
            case HOOD, WIDE_HAT, COWL, CREST, GREATCOAT, ROBE, MANTLE, CAPE, PLATES, QUILT, BOILED -> {
                Clothes.folded(s, k);
                yield done(s, k == Kind.CREST ? Grip.PALM : Grip.ARMS, false);
            }
            default -> {
                Relics.Held own = Relics.shape(s, k);
                if (own == null) {
                    throw new IllegalStateException("no shape for " + k);
                }
                yield done(s, own.grip(), own.upright());
            }
        };
    }

    private static void lantern(Sculpt s, int flame, int metal, boolean odd) {
        s.put(egg(0, 4.6f, 0, 1.5f, 2.6f, 1.5f), flame);
        for (int k = 0; k < 4; k++) {
            float x = (k & 1) == 0 ? -2 : 2;
            float z = k < 2 ? -2 : 2;
            s.put(rod(x, 1, z, x, 8, z, 0.5f), metal);
        }
        s.put(egg(0, 8.6f, 0, 3, 1.3f, 3), metal);
        s.put(egg(0, 0.9f, 0, 2.9f, 0.9f, 2.9f), metal);
        for (int e = -1; e <= 1; e += 2) {
            s.put(rod(e * 1.8f, 9, 0, 0, 12.6f, 0, 0.4f), metal);
        }
        if (odd) {
            for (int k = 0; k < 3; k++) {
                float a = k * 2.094f;
                s.put(ball(2.4f * (float) Math.cos(a), 9, 2.4f * (float) Math.sin(a), 0.6f), RUNE);
            }
        }
    }

    private static float torn(float y) {
        return (float) Math.sin(y * 0.9f) * 1.4f + (Math.floorMod((int) Math.floor(y / 3), 2) == 0 ? -1 : 1);
    }

    private static double waist(float y) {
        return 0.7 + 2.7 * Math.pow(Math.abs(y - 8.5) / 7.5, 0.65);
    }

    private static final int THREAD = 0xefe3bd, THREAD2 = 0xcdb988, MEND = glow(0xe8b45c, 0.2f);

    private static void sew(Sculpt s) {
        s.put(egg(0, 5.6f, 0, 3.7f, 4.3f, 1.9f), (x, y, z) -> noise(x * 0.6f, y * 0.6f, z * 0.6f) > 0.54f ? OLDCLOTH : OLDHOOD);
        s.put(disc(0, 0, 2.7f, 0, 2.2f), (x, y, z) -> y < 0.7f ? 0x3a2c30 : OLDHOOD);
        float[] tall = {4.6f, 2, 5, 3.2f}; // one finger is short, and one half gone
        for (int i = 0; i < 4; i++) {
            float x = -2.7f + i * 1.8f;
            s.put(rod(x, 8.4f, 0, x * 1.2f, 8.8f + tall[i], 0.4f, 0.95f, 0.8f), i == 3 ? OLDCLOTH : OLDHOOD);
        }
        s.put(rod(3, 4.6f, 0.4f, 5.4f, 8, 1.2f, 1.1f, 0.85f), OLDHOOD);
        float[][] stitch = {{3.6f, 0}, {5.2f, 0.4f}, {6.8f, -0.3f}, {8.2f, 0.2f}};
        for (float[] t : stitch) {
            s.put(rod(-1.9f + t[1], t[0] - 0.6f, 1.75f, 1.8f + t[1], t[0] + 0.7f, 1.85f, 0.42f), MEND);
            s.put(rod(-1.9f + t[1], t[0] + 0.7f, -1.75f, 1.8f + t[1], t[0] - 0.6f, -1.85f, 0.42f), MEND); // right through
        }
        s.put(rod(-0.9f, 11, 0.3f, -1.7f, 13, 1, 0.45f, 0.4f), MEND);
        s.put(rod(-1.7f, 13, 1, -0.4f, 14.8f, 0.6f, 0.4f, 0.3f), THREAD);
        s.put(rod(3.2f, 12, 0.6f, 4.2f, 14, 1.1f, 0.45f, 0.35f), THREAD);
        s.put(rod(-2.2f, 1.4f, 1.6f, -4.2f, 0.5f, 3, 0.42f), THREAD2);
    }

    /** Bottled Noon, with its cork in it or not. */
    private static Thing noon(Sculpt s, boolean open) {
        s.joint(0, 0, 0);
        s.put(egg(0, 4.4f, 0, 3.7f, 4.2f, 3.7f), (x, y, z) -> hash((int) Math.floor(x * 1.4f), (int) Math.floor(y * 1.4f), (int) Math.floor(z * 1.4f)) < 0.09f ? glow(0xffe9a8, 0.6f) : noise(x * 0.6f, y * 0.6f, z * 0.6f) > 0.55f ? glow(0x9a6a1e, 0.34f) : glow(0x6e4310, 0.26f));
        s.paint(field(-5, 0, -5, 5, 11, 5, (x, y, z) -> Math.floorMod((int) Math.floor(y * 0.5f + Math.atan2(z, x) * 0.95f), 4) == 0), GLASS);
        s.put(disc(0, 0, 1.4f, 8, 11), GLASS);
        if (!open) {
            s.put(disc(0, 0, 1.7f, 10.6f, 12.6f), 0x8a6a44);
        }
        s.put(disc(0, 0, 1.9f, 9.2f, 10), Look.BRASS);
        return done(s, Grip.PALM, false);
    }

    private static Thing done(Sculpt s, Grip g, boolean upright) {
        if (CUTS.get() != null) {
            for (int j = 0; j < s.joints(); j++) {
                s.on(j).cut(CUTS.get());
            }
        }
        Figure f = s.finish(Look.CUBE);
        Figure.Mesh m = f.mesh(0);
        int[] v = m.vertices();
        int[] lo = {255, 255, 255};
        int[] hi = new int[3];
        for (int i = 0; i < v.length; i += 2) {
            for (int a = 0; a < 3; a++) {
                int c = v[i] >> a * 8 & 255;
                lo[a] = Math.min(lo[a], c);
                hi[a] = Math.max(hi[a], c);
            }
        }
        return new Thing(f, g, upright, m.originX() + lo[0] * m.cube(), m.originY() + lo[1] * m.cube(), m.originZ() + lo[2] * m.cube(),
                m.originX() + hi[0] * m.cube(), m.originY() + hi[1] * m.cube(), m.originZ() + hi[2] * m.cube());
    }
}
