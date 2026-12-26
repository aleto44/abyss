package com.example.abyss.life;

import com.example.abyss.life.Sculpt.Form;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReferenceArray;

import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/** What hangs in a base and isn't made of the world's quarter cubes: lamps with coloured glass, banners that move in the draught, and a lift's crank. */
public final class Fittings {

    /** How much bigger than what a delver carries. */
    private static final float LAMP = Look.UNIT * 1.45f;
    /** A banner's strips, each hanging from the one before. */
    private static final int STRIPS = 7;
    private static final float STRIP = 9;
    private static final float HALF = 19;

    private static final AtomicReferenceArray<Figure> LAMPS = new AtomicReferenceArray<>(32);
    private static final AtomicReferenceArray<Figure> BANNERS = new AtomicReferenceArray<>(32);
    private static volatile Figure crank;
    private static volatile Figure spark;
    private static final AtomicReferenceArray<Figure> QUILTS = new AtomicReferenceArray<>(8);
    private static volatile Figure pallet;
    private static final Affine[] ONE = {new Affine()};
    private static final Affine[] CLOTH = new Affine[STRIPS];

    static {
        for (int i = 0; i < STRIPS; i++) {
            CLOTH[i] = new Affine();
        }
    }

    private Fittings() {
    }

    /** Makes them all, in these colours, before a frame has to: whoever asks first makes one, a few milliseconds' work. */
    public static void all(int[] colours) {
        for (int i = 0; i < colours.length; i++) {
            lampOf(i, colours[i]);
            bannerOf(i, colours[i]);
        }
        crank();
        sparkOf();
        for (int i = 0; i < QUILTS.length(); i++) {
            quiltOf(i);
        }
        palletOf();
    }

    private static int shade(int rgb, float by) {
        int r = (int) Math.min(255, (rgb >> 16 & 255) * by);
        int g = (int) Math.min(255, (rgb >> 8 & 255) * by);
        int b = (int) Math.min(255, (rgb & 255) * by);
        return r << 16 | g << 8 | b;
    }

    private static Figure lampOf(int nr, int rgb) {
        if (LAMPS.get(nr) == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            s.put(egg(0, 4.8f, 0, 1.6f, 2.8f, 1.6f), glow(rgb, 1));
            s.put(new Form((x, y, z) -> Math.abs((float) Math.hypot(x, z) - 3.1f) - 0.35f, -3.6f, 1.6f, -3.6f, 3.6f, 8, 3.6f)
                    .where((x, y, z) -> noise(x, y, z) > 0.34f), glow(shade(rgb, 0.8f), 0.55f));
            for (int k = 0; k < 4; k++) {
                float x = (k & 1) == 0 ? -2.5f : 2.5f;
                float z = k < 2 ? -2.5f : 2.5f;
                s.put(rod(x, 1, z, x, 8.4f, z, 0.6f), Look.IRON);
            }
            s.put(egg(0, 9, 0, 3.6f, 1.4f, 3.6f), Look.IRON);
            s.put(egg(0, 0.9f, 0, 3.5f, 1, 3.5f), Look.IRON);
            s.put(rod(0, 9.6f, 0, 0, 12.8f, 0, 0.6f), Look.IRON);
            LAMPS.compareAndSet(nr, null, s.finish(Look.CUBE));
        }
        return LAMPS.get(nr);
    }

    /** A lamp with its foot at a place. However far off, its light is seen. */
    public static void lamp(Stage stage, int nr, int rgb, float x, float y, float z, float yaw, float open) {
        float away = (float) Math.sqrt(x * x + y * y + z * z);
        if (away > 900) {
            return;
        }
        // Far off it is still a point of light: never much smaller than a pixel or two.
        float scale = LAMP * Math.max(1, away / 130);
        ONE[0].stand(x, y, z, yaw, scale);
        Figure f = lampOf(nr, rgb);
        stage.add(f, f.colours(), Stage.lod(away), ONE, open, x, y + 0.3f, z, scale * 14);
    }

    private static final int[][] PATCHES = {{0x8a4b3c, 0xb0764c, 0x6d5a48}, {0x4b6478, 0x7f8f8c, 0x3c4a5e}, {0x7a6a42, 0xa8925a, 0x5f6b48}, {0x6e4a5c, 0x94706a, 0x4c4456}};

    /** Over somebody who sleeps: patched wool, higher where they are, and down to the straw at its edges. The first half are for those on their side. */
    private static Figure quiltOf(int nr) {
        Figure f = QUILTS.get(nr);
        if (f == null) {
            boolean side = nr < 4;
            int[] c = PATCHES[nr & 3];
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            float high = side ? 13.5f : 9.5f;
            java.util.function.BinaryOperator<Float> top = (x, z) -> {
                float across = Math.abs(x) / (side ? 9f : 10.5f);
                float along = z > 0 ? Math.max(0, (z - 20) / 13) : Math.max(0, (-z - 10) / 8);
                float hump = 1 / (1 + across * across * across * across) * (1 - 0.55f * Math.min(1, along * along)) * (z > 0 ? 1 - z * 0.011f : 1);
                return 1.4f + high * hump + noise(x * 0.35f + nr * 7, z * 0.35f, 2) * 1.6f;
            };
            s.put(new Form((x, y, z) -> {
                float h = top.apply(x, z);
                return Math.max(y - h, h - 2.3f - y);
            }, -14, 0, -14, 14, high + 5, 31), (x, y, z) -> {
                int px = (int) Math.floor((x + 40) / 5.5f);
                int pz = (int) Math.floor((z + 40) / 6.5f);
                boolean seam = Math.abs((x + 40) / 5.5f - Math.round((x + 40) / 5.5f)) < 0.08f || Math.abs((z + 40) / 6.5f - Math.round((z + 40) / 6.5f)) < 0.07f;
                int patch = c[(int) (Sculpt.hash(px, pz, nr + 5) * 2.999f)];
                return z < -10.5f ? 0xc9bda4 : seam ? shade(patch, 0.72f) : noise(x, y, z) > 0.62f ? shade(patch, 0.88f) : patch;
            });
            QUILTS.compareAndSet(nr, null, s.finish(Look.CUBE));
            f = QUILTS.get(nr);
        }
        return f;
    }

    /** A sack of straw to lie on, that has burst here and there, and a smaller one for the head. */
    private static Figure palletOf() {
        Figure f = pallet;
        if (f == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            s.put(new Form((x, y, z) -> {
                float edge = Math.max(Math.abs(x) - 12.5f + noise(z * 0.3f, 1, 4) * 2.5f, Math.abs(z + 2) - 33 + noise(x * 0.3f, 2, 9) * 2.5f);
                return Math.max(Math.max(edge, y - 0.4f - noise(x * 0.4f, 3, z * 0.4f) * 1.1f), -2.6f - y);
            }, -13, -3, -37, 13, 2, 33), (x, y, z) -> noise(x * 0.8f, y, z * 0.8f) > 0.56f ? 0xc4a254 : noise(x * 0.2f, y, z * 0.2f) > 0.5f ? 0xb5a483 : 0xa8956f);
            s.put(egg(0, 1.2f, -29, 8.5f, 2.6f, 4.6f), 0xc6b998);
            pallet = f = s.finish(Look.CUBE);
        }
        return f;
    }

    /** What somebody sleeps under, and on if they have no bed. {@code yaw} is which way their feet are. */
    static void bedding(Stage stage, int nr, boolean side, boolean straw, int lod, float x, float y, float z, float yaw, float tall, double t, float open) {
        if (straw) {
            ONE[0].stand(x, y, z, yaw, Look.UNIT);
            Figure f = palletOf();
            stage.add(f, f.colours(), lod, ONE, open, x, y, z, 1.4f);
        }
        ONE[0].stand(x, y + 0.012f * (float) Math.sin(t * 1.4), z, yaw, Look.UNIT * Math.min(1.08f, tall));
        Figure f = quiltOf((side ? 0 : 4) + (nr & 3));
        stage.add(f, f.colours(), lod, ONE, open, x, y + 0.2f, z, 1.3f);
    }

    private static Figure sparkOf() {
        Figure f = spark;
        if (f == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            s.put(box(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f), glow(0xffb45c, 1));
            spark = f = s.finish(Look.CUBE);
        }
        return f;
    }

    /** Up to where a flame that is carried shows itself, in blocks. */
    private static final float ITSELF = 160;

    /** What is seen of a flame from afar; from near by there is the flame itself. One that is {@code carried} is never drawn larger than it is, and is soon gone. */
    static void spark(Stage stage, float x, float y, float z, float strong, boolean carried) {
        float away = (float) Math.sqrt(x * x + y * y + z * z);
        if (away < 45 || carried && away > ITSELF) {
            return;
        }
        float wide = Math.min(1, (away - 45) / 30) * (carried ? 0.4f * Math.clamp((ITSELF - away) / 60, 0f, 1f) : Math.max(0.4f, away * 0.0034f)) * Math.min(2.6f, 0.75f + 0.3f * strong);
        ONE[0].stand(x, y, z, 0, wide);
        Figure f = sparkOf();
        stage.add(f, f.colours(), 0, ONE, 0, x, y, z, wide); // coarser, there would be nothing left of it
    }

    private static final Map<Integer, Figure> EYES = new java.util.concurrent.ConcurrentHashMap<>();

    /** One eye that shines back. */
    static void eye(Stage stage, int rgb, float x, float y, float z, float wide) {
        Figure f = EYES.computeIfAbsent(rgb, c -> {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            s.put(box(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f), glow(c, 0.42f));
            return s.finish(Look.CUBE);
        });
        ONE[0].stand(x, y, z, 0, wide);
        stage.add(f, f.colours(), 0, ONE, 0, x, y, z, wide); // coarser, there would be nothing left of it
    }

    private static Figure bannerOf(int nr, int rgb) {
        if (BANNERS.get(nr) == null) {
            Sculpt s = new Sculpt();
            int dark = shade(rgb, 0.52f);
            int cloth = shade(rgb, 0.8f);
            for (int i = 0; i < STRIPS; i++) {
                float top = -i * STRIP;
                s.joint(0, top, 0);
                boolean last = i == STRIPS - 1;
                Form strip = box(-HALF, top - STRIP, -0.55f, HALF, top, 0.55f);
                if (last) { // cut to two points
                    strip = strip.where((x, y, z) -> y > top - STRIP * Math.abs(x) / HALF);
                }
                s.put(strip, (x, y, z) -> {
                    float edge = HALF - Math.abs(x);
                    // A ring with a way down through it: the abyss, as delvers draw it.
                    double ring = Math.hypot(x, y + STRIP * 2.7f);
                    boolean sign = Math.abs(ring - 10) < 1.7 || Math.abs(x) < 1.5f && y < -STRIP * 1.2f && y > -STRIP * 5.2f;
                    return sign ? Look.CREAM : edge < 2.4f ? dark : noise(x * 0.3f, y * 0.3f, 3) > 0.62f ? shade(rgb, 0.72f) : cloth;
                });
            }
            BANNERS.compareAndSet(nr, null, s.finish(Look.CUBE));
        }
        return BANNERS.get(nr);
    }

    /** A banner that hangs from a place, its face towards {@code yaw}. */
    public static void banner(Stage stage, int nr, int rgb, float x, float y, float z, float yaw, double time, float open) {
        float away = (float) Math.sqrt(x * x + y * y + z * z);
        if (away > 420) {
            return;
        }
        float px = x;
        float py = y;
        float pz = z;
        float angle = 0;
        for (int i = 0; i < STRIPS; i++) {
            // Out and back in the draught, more the lower; never into the wall behind.
            float t = (float) (time * 1.3 - i * 0.55 + x * 0);
            angle = -0.02f - i * 0.012f * (1 + (float) Math.sin(t)) - 0.02f * (float) Math.sin(t * 2.3f);
            CLOTH[i].stand(px, py, pz, yaw, Look.UNIT).pitch(angle);
            Affine a = CLOTH[i];
            px -= a.bx * STRIP;
            py -= a.by * STRIP;
            pz -= a.bz * STRIP;
        }
        Figure f = bannerOf(nr, rgb);
        stage.add(f, f.colours(), Stage.lod(away), CLOTH, open, x, y - 1, z, 1.4f);
    }

    private static Figure crank() {
        Figure f = crank;
        if (f == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            s.put(rod(-5, 0, 0, 5, 0, 0, 1.2f), Look.IRON);
            s.put(rod(5, 0, 0, 5, 7, 0, 0.9f), Look.IRON);
            s.put(rod(5, 7, 0, 10, 7, 0, 1.2f), Look.WOOD);
            s.put(rod(-5, 0, 0, -3, 0, 0, 3), Look.TIMBER);
            crank = f = s.finish(Look.CUBE);
        }
        return f;
    }

    /** A lift's crank, turned so far. */
    public static void crank(Stage stage, float x, float y, float z, float turned, float open) {
        ONE[0].stand(x, y, z, 0, Look.UNIT).pitch(turned);
        Figure f = crank();
        stage.add(f, f.colours(), Stage.lod((float) Math.sqrt(x * x + y * y + z * z)), ONE, open, x, y, z, 0.6f);
    }
}
