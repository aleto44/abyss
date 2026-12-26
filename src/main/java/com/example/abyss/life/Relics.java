package com.example.abyss.life;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Sculpt.Paint;
import com.example.abyss.life.Things.Grip;
import com.example.abyss.life.Things.Thing;

import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Function;

import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * What the later artifacts look like, as the workshop drew them ({@code docs/game/mockups/artifacts.html}): the things themselves, what grows into people as it is
 * found, and the parts of a thing that move by themselves once it is used. The weapons are in {@link RelicsArms}, what is carried and used, and the trinkets, in
 * {@link RelicsGear}, the augments in {@link RelicsFound} and the coat in {@link RelicsCoat}.
 */
public final class Relics {

    /** Half a cube: what is one cube thick lies about there and not about 0, where two of them meet. */
    static final float HALF = Look.CUBE / 2;
    /** Seconds a Slow Candle burns, in {@link #BURNT} steps; and in how many steps a bottle fills. */
    private static final int CANDLE = com.example.abyss.item.Numbers.CANDLE_LASTS;
    private static final int BURNT = 6;
    private static final int FILLED = 5;
    private static final int MEALS = 8;

    /** How a shape is held: see {@link Thing}. */
    record Held(Grip grip, boolean upright) {
    }

    private static final AtomicReferenceArray<Thing> PARTS = new AtomicReferenceArray<>(Part.values().length);
    private static final AtomicReferenceArray<Thing> CANDLES = new AtomicReferenceArray<>(BURNT);
    private static final AtomicReferenceArray<Thing> BOTTLES = new AtomicReferenceArray<>(FILLED + 1);
    private static final AtomicReferenceArray<Thing> AXES = new AtomicReferenceArray<>(MEALS + 1);
    private static final AtomicReferenceArray<Thing> BARE = new AtomicReferenceArray<>(1);

    private Relics() {
    }

    /** Builds a kind's shape on one joint. Null if it isn't one of these. */
    static Held shape(Sculpt s, Kind k) {
        return switch (k) {
            case THIN_EDGE -> RelicsArms.sheathed(s);
            case HOUND_KNIVES -> RelicsArms.hound(s);
            case SMALL_MOON -> RelicsArms.moon(s);
            case FIRST_LIGHT -> RelicsArms.firstLight(s);
            case STANDING_CUT -> RelicsArms.standing(s);
            case GLUTTON -> RelicsArms.asleep(s);
            case BACKBONE -> RelicsArms.backbone(s);
            case GIVE_AND_TAKE -> RelicsArms.harpoon(s);
            case CRESCENT -> RelicsArms.crescent(s);
            case GRUDGE -> RelicsArms.grudge(s);
            case DOWNSTROKE -> RelicsArms.downstroke(s);
            case LAST_WORD -> RelicsArms.lastWord(s, 0);
            case UMBRELLA -> RelicsGear.shut(s);
            case PATIENT_HAMMER -> RelicsGear.hammer(s);
            case FAR_FIST -> RelicsGear.gauntlet(s);
            case THICK_AIR -> RelicsGear.ring(s);
            case OTHERS_COAT -> RelicsCoat.folded(s);
            case SLOW_CANDLE -> RelicsGear.candle(s, 0);
            case BOTTLE_OF_BREATH -> RelicsGear.bottle(s, 0);
            case ECHO_SHELL -> RelicsGear.shell(s);
            case FOLDING_STAIR -> RelicsGear.stair(s);
            case HOMESICK_COMPASS -> RelicsGear.compass(s);
            case WARM_SPOON -> RelicsGear.spoon(s);
            case DOWNHILL_MARBLE -> RelicsGear.marble(s);
            case WET_MATCH -> RelicsGear.match(s);
            case LOYAL_COIN -> RelicsGear.coin(s);
            case DRY_SOCK -> RelicsGear.sock(s);
            case FRIENDS_WHISTLE -> RelicsGear.whistle(s);
            default -> RelicsFound.shape(s, k);
        };
    }

    /** What moves by itself once a thing is used, or is seen apart from it. */
    public enum Part {
        /** The Small Moon without what hangs from it, the moon alone about its middle, and one link of its chain, lying along +z. */
        MOON_HAFT, MOON, MOON_LINK,
        /** The Backbone drawn apart: its grip, one of its bones and its point, each lying along +z about its middle. */
        SPINE_GRIP, SPINE_BONE, SPINE_POINT,
        /** The umbrella put up, and shut. */
        UMBRELLA_UP, UMBRELLA_SHUT,
        /** What comes down where a Far Fist strikes: a fist as big as a cart, knuckles towards +z, about its middle. */
        FIST,
        /** One step of the Folding Stair, a block and a bit wide, lying level, about the middle of its top. */
        STEP,
        /** A compass's needle, lying level, pointing to +z. */
        NEEDLE,
        /** What First Light throws out while it is held up: a blade of light a block long, along +z from its beginning, to be made longer. */
        LIGHT,
        /** The Last Word with its plates folded back, to fire; and a block's length of its beam, along +z. */
        LAST_OPEN, BEAM,
        /** A mantis blade, folded out, held at its hinge, along +z as a sword is. */
        MANTIS_BLADE,
        /** The cord the bones of a Backbone come apart on, and the line of Give and Take: a block of each, along +z from its beginning. */
        SPINE_CORD, LINE,
        /** The end of that line in the hand, while the harpoon is out: a few turns round the fist, and a loop that hangs from it. */
        LINE_END,
        /** What The Glutton has between its teeth, and the lump that goes down its haft: both a block across, about their middle, to be made smaller. */
        CHUNK, LUMP,
        /** One blow The Grudge has kept, glowing: it goes on the shield at each of {@link RelicsArms#DENTS}, facing +z as that does. */
        DENT,
        /** A grapnel's iron alone, its ring up; and the coil of its rope, as it hangs from a hand. */
        GRAPNEL_IRON, GRAPNEL_COIL
    }

    /** A part's shape. */
    public static Thing part(Part p) {
        return switch (p) {
            case UMBRELLA_SHUT -> Things.of(Kind.UMBRELLA);
            default -> made(PARTS, p.ordinal(), s -> build(s, p), p == Part.FIST || p == Part.BEAM ? 2 : 1);
        };
    }

    private static Held build(Sculpt s, Part p) {
        switch (p) {
            case MOON_HAFT -> RelicsArms.haft(s);
            case MOON -> {
                s.joint(0, 0, 0);
                RelicsArms.moon(s, 0, 0, 0);
            }
            case MOON_LINK -> {
                s.joint(HALF, 0, 0);
                RelicsArms.link(s, HALF, 0, 0, new float[]{0, 0, 1}, true, RelicsArms.SILVER);
            }
            case SPINE_GRIP -> {
                s.joint(0, 0, 0);
                RelicsArms.spineGrip(s, 0);
            }
            case SPINE_BONE -> {
                s.joint(0, 0, 0);
                RelicsArms.bone(s, -0.3f, 0.66f, 1);
            }
            case SPINE_POINT -> {
                s.joint(0, 0, 0);
                RelicsArms.point(s, -2.4f);
            }
            case UMBRELLA_UP -> {
                return RelicsGear.open(s);
            }
            case FIST -> RelicsGear.fist(s);
            case STEP -> RelicsGear.step(s);
            case NEEDLE -> RelicsGear.needle(s);
            case LIGHT -> RelicsArms.light(s);
            case LAST_OPEN -> {
                return RelicsArms.lastWord(s, 1);
            }
            case CHUNK -> {
                s.joint(0, 0, 0);
                RelicsArms.chunk(s);
            }
            case LUMP -> {
                s.joint(0, 0, 0);
                RelicsArms.lump(s);
            }
            case BEAM -> RelicsArms.beam(s);
            case MANTIS_BLADE -> RelicsArms.mantis(s);
            case SPINE_CORD -> cord(s, 0.55f, (x, y, z) -> RelicsArms.CORD);
            case LINE -> cord(s, 0.55f, (x, y, z) -> {
                int i = Math.floorMod((int) Math.floor(z * 0.75f), 8);
                return i == 0 ? RelicsArms.HOT : i % 2 == 0 ? RelicsArms.THREAD : RelicsArms.THREAD2;
            });
            case LINE_END -> {
                return RelicsArms.lineEnd(s);
            }
            case DENT -> RelicsArms.dent(s);
            case GRAPNEL_IRON -> {
                return RelicsGear.grapnel(s, true, false);
            }
            case GRAPNEL_COIL -> {
                return RelicsGear.grapnel(s, false, true);
            }
            default -> throw new IllegalStateException("no shape for " + p);
        }
        return new Held(Grip.HAFT, false);
    }

    private static void cord(Sculpt s, float r, Paint paint) {
        s.joint(0, 0, 0);
        s.put(Sculpt.field(-1, -1, 0, 1, 1, RelicsArms.BLOCK, (x, y, z) -> Math.hypot(x, y) < r), paint);
    }

    /** That very thing, if it looks different from others of its kind: bare or in its sheath, burnt down, grown. Null for as the kind looks. */
    public static Thing of(Item i) {
        return switch (i.kind()) {
            case THIN_EDGE -> i.marks() == 1 ? made(BARE, 0, RelicsArms::bare, 1) : null;
            case SLOW_CANDLE -> {
                int step = Math.clamp(i.marks() * BURNT / CANDLE, 0, BURNT - 1);
                yield step == 0 ? null : made(CANDLES, step, s -> RelicsGear.candle(s, step / (float) (BURNT - 1)), 1);
            }
            case BOTTLE_OF_BREATH -> {
                int full = Math.clamp((i.marks() * FILLED + 99) / 100, 0, FILLED); // the least breath shows
                yield full == 0 ? null : made(BOTTLES, full, s -> RelicsGear.bottle(s, full), 1);
            }
            case GLUTTON -> {
                int meals = Math.clamp(i.marks(), 0, MEALS);
                yield i.blood().equals(JAWS) ? jaws(meals, RelicsArms.Maw.HAFT) : made(AXES, meals, s -> RelicsArms.glutton(s, meals, RelicsArms.Maw.ALL), 1);
            }
            // How they are only while somebody uses them; none of this is kept.
            case UMBRELLA -> i.marks() == 1 ? part(Part.UMBRELLA_UP) : null;
            case SMALL_MOON -> i.marks() == 1 ? part(Part.MOON_HAFT) : null;
            case BACKBONE -> i.marks() == 1 ? part(Part.SPINE_GRIP) : null;
            case GIVE_AND_TAKE -> i.marks() == 1 ? part(Part.LINE_END) : null;
            case GRAPNEL -> i.marks() == 1 ? part(Part.GRAPNEL_COIL) : null;
            case LAST_WORD -> i.blood().equals("open") ? part(Part.LAST_OPEN) : null;
            default -> null;
        };
    }

    /** What is written on a Glutton by whoever shows it when its mouth moves ({@link Jaws}): it is only the haft then, and {@link RelicsHeld} puts the rest on. */
    public static final String JAWS = "jaws";
    private static final AtomicReferenceArray<Thing> MAWS = new AtomicReferenceArray<>((MEALS + 1) * RelicsArms.Maw.values().length);

    static Thing jaws(int meals, RelicsArms.Maw part) {
        return made(MAWS, meals * RelicsArms.Maw.values().length + part.ordinal(), s -> RelicsArms.glutton(s, meals, part), 1);
    }

    /** The Glutton as it lies in a bag, whatever it has eaten. */
    static Thing asleep() {
        return Things.of(Kind.GLUTTON);
    }

    /**
     * Puts Somebody Else's Coat on the joints of a figure that is otherwise done, but for the pack, which goes over it.
     *
     * @param arms only what is on the arms, for their own eyes: tighter, or it would hide what the hands hold
     */
    static void coat(Sculpt q, boolean arms) {
        RelicsCoat.worn(q, arms);
    }

    // ------------------------------------------------------------------ what they are all made with

    private static Thing made(AtomicReferenceArray<Thing> all, int nr, Function<Sculpt, Held> shape, int coarse) {
        Thing t = all.get(nr);
        if (t == null) {
            Sculpt s = new Sculpt();
            Held h = shape.apply(s);
            all.compareAndSet(nr, null, done(s, h, Look.CUBE * coarse));
            t = all.get(nr);
        }
        return t;
    }

    /** The same as {@link Things} has it, for what isn't a kind. */
    private static Thing done(Sculpt s, Held h, float cube) {
        Figure f = s.finish(cube);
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
        return new Thing(f, h.grip(), h.upright(), m.originX() + lo[0] * m.cube(), m.originY() + lo[1] * m.cube(), m.originZ() + lo[2] * m.cube(),
                m.originX() + hi[0] * m.cube(), m.originY() + hi[1] * m.cube(), m.originZ() + hi[2] * m.cube());
    }

    /** Rods from point to point, thinner and thinner. */
    static void path(Sculpt q, float[][] p, float ra, float rb, Paint paint) {
        int n = p.length - 1;
        for (int i = 0; i < n; i++) {
            q.put(rod(p[i][0], p[i][1], p[i][2], p[i + 1][0], p[i + 1][1], p[i + 1][2], ra + (rb - ra) * i / n, ra + (rb - ra) * (i + 1) / n), paint);
        }
    }

    static void path(Sculpt q, float[][] p, float ra, float rb, int colour) {
        path(q, p, ra, rb, (x, y, z) -> colour);
    }

    /** Leather wound round a grip, so far along it. */
    static int band(float along) {
        return Math.floorMod((int) Math.floor(along * 0.9f + 60), 2) == 0 ? Look.LEATHER2 : Look.LEATHER;
    }

    /** The grain of a shaft that stands upright. */
    static int wood(float x, float y, float z) {
        return noise(x * 0.8f, y * 0.16f, z * 0.8f) > 0.55f ? 0x84603a : Look.PLANK;
    }
}
