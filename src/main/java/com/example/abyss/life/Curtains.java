package com.example.abyss.life;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.light.Lights;
import com.example.abyss.model.FineModel;
import com.example.abyss.render.ModelRenderer;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.places.Elsewhere;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongPredicate;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What hangs in the doors that lead {@link Elsewhere}: an old hide in two halves, that whoever goes through pushes aside and that falls to behind them. And the
 * light that comes down the hole over a deep pool, and the moss round the hole. Main thread only.
 */
public final class Curtains {

    /** The hide's cubes are so big, in blocks; it is so wide and high, each half a little more than half. */
    private static final float CUBE = 1 / 12f;
    private static final int WIDE = 9;
    private static final int HIGH = 27;
    private static final int THICK = 2;
    /** Half as wide as the doorway. */
    private static final double HALF = 0.66;
    /** How far a half swings aside, in radians. */
    private static final double SWINGS = 1.35;
    /** They push it from so far before it, have it all the way open there, and it has fallen to when they are so far past it, in blocks. */
    private static final double FROM = 0.75;
    private static final double OPEN = -0.1;
    private static final double PAST = -0.55;
    private static final double SHUT = -1.35;
    /** Further off than this nobody sees one. */
    private static final double SEEN = 90;

    /** Whether a hut with this key is a ruin, whose hide lies somewhere under it. */
    public LongPredicate gone = key -> false;

    private final List<Hung> hung = new ArrayList<>();
    private final List<Place.Moving> holes = new ArrayList<>();
    /** The moss that hangs over the edge of each puddle. */
    private final List<Fringe> fringes = new ArrayList<>();

    private record Fringe(Place.Moving at, ModelRenderer.Instance model) {
    }

    /** One in its doorway. */
    private static final class Hung {
        final long key;
        final Place.Moving at;
        final ModelRenderer.Instance[] halves = new ModelRenderer.Instance[2];
        /** Which side they came to it from: 1 from inside, -1 from outside, 0 while nobody is at it. And how far open it is. */
        int from;
        double open;

        Hung(long key, Place.Moving at) {
            this.key = key;
            this.at = at;
            for (int k = 0; k < 2; k++) {
                halves[k] = new ModelRenderer.Instance(k == 0 ? LEFT : RIGHT, 0, 0, 0, 0);
                halves[k].scale = CUBE;
                halves[k].pivotX = k == 0 ? 0 : WIDE;
                halves[k].pivotY = 0;
                halves[k].pivotZ = THICK / 2f;
            }
        }
    }

    /** These places are near now. */
    void of(List<Place> places) {
        List<Hung> before = List.copyOf(hung);
        List<Fringe> had = List.copyOf(fringes);
        hung.clear();
        fringes.clear();
        holes.clear();
        for (Place p : places) {
            Place.Moving gate = Elsewhere.gate(p);
            if (gate == null) {
                continue;
            }
            if (gate.what() == Place.Works.HIDE) {
                hung.add(before.stream().filter(h -> h.at == gate).findFirst().orElseGet(() -> new Hung(p.key, gate)));
            } else if (Elsewhere.in(p.x)) {
                holes.add(gate);
            } else {
                fringes.add(had.stream().filter(f -> f.at == gate).findFirst().orElseGet(() -> fringe(p.key, gate)));
            }
        }
    }

    /** They are here now: a hide they are at moves aside for them. */
    void at(double x, double y, double z) {
        for (Hung h : hung) {
            double c = Math.cos(h.at.facing());
            double s = Math.sin(h.at.facing());
            double ox = x - h.at.x();
            double oz = z - h.at.z();
            double in = -(ox * c + oz * s);
            double right = ox * s - oz * c;
            if (Math.abs(in) > -SHUT || Math.abs(right) > HALF + 0.3 || Math.abs(y - h.at.y()) > 1.5) {
                h.from = 0;
                h.open = 0;
                continue;
            }
            if (h.from == 0) {
                h.from = in > 0 ? 1 : -1;
            }
            double before = in * h.from;
            h.open = before > OPEN ? smooth((FROM - before) / (FROM - OPEN)) : before > PAST ? 1 : smooth((before - SHUT) / (PAST - SHUT));
        }
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** The day that falls down the hole over a pool. */
    void lights(Lights to) {
        for (Place.Moving g : holes) {
            to.still(g, g.x(), g.y() - 3, g.z(), 0.8f, 1.12f, 1.12f, 46, 0, g);
        }
        for (Hung h : hung) {
            // The fire in the room shines out past the hide, at whichever of its doors one stands.
            if (!Elsewhere.in(h.at.x()) && !gone.test(h.key)) {
                double in = 0.4;
                to.still(h, h.at.x() - in * Math.cos(h.at.facing()), h.at.y() + 0.7, h.at.z() - in * Math.sin(h.at.facing()), 0.5f, 0.3f, 0.14f, 6, 0, h);
            }
        }
    }

    void frame(World world, Vector3 camera, List<ModelRenderer.Instance> models, double time) {
        for (Fringe f : fringes) {
            if (Math.hypot(Math.hypot(f.at.x() - camera.x, f.at.z() - camera.z), f.at.y() - camera.y) < SEEN / 2
                    && world.getBlock((int) Math.floor(f.at.x()), (int) Math.floor(f.at.y()) - 1, (int) Math.floor(f.at.z())) == WATER.id()) {
                models.add(f.model);
            }
        }
        for (Hung h : hung) {
            double away = Math.hypot(Math.hypot(h.at.x() - camera.x, h.at.z() - camera.z), h.at.y() - camera.y);
            if (away > SEEN || gone.test(h.key)) {
                continue;
            }
            double rightX = Math.sin(h.at.facing());
            double rightZ = -Math.cos(h.at.facing());
            for (int k = 0; k < 2; k++) {
                int side = k == 0 ? -1 : 1;
                ModelRenderer.Instance i = h.halves[k];
                // The draught moves it a little, and never both halves alike.
                double sways = 0.05 * Math.sin(time * 0.9 + k * 1.7) + 0.03 * Math.sin(time * 2.3 + k);
                double turn = side * h.from * SWINGS * h.open + sways * (1 - h.open);
                i.x = h.at.x() + rightX * side * HALF;
                i.y = h.at.y() + 0.04;
                i.z = h.at.z() + rightZ * side * HALF;
                i.yaw = (float) Math.toDegrees(h.at.facing() - Math.PI / 2 + turn);
                models.add(i);
            }
        }
    }

    // ------------------------------------------------------------------ what it looks like

    private static final FineModel LEFT = hide(0);
    private static final FineModel RIGHT = hide(1);

    /** So many cubes across, a little more than the hole. */
    private static final int ACROSS = 18;
    private static final FineModel MOSSES = fringe();

    private static Fringe fringe(long key, Place.Moving at) {
        ModelRenderer.Instance i = new ModelRenderer.Instance(MOSSES, (float) at.x(), (float) at.y() - 0.04f, (float) at.z(), 90f * Math.floorMod(key >> 7, 4));
        i.scale = CUBE;
        i.pivotX = ACROSS / 2f;
        i.pivotZ = ACROSS / 2f;
        return new Fringe(at, i);
    }

    /** Moss grown out over the water from all sides, more in the corners, so that a hole with four corners looks as round as any puddle. */
    private static FineModel fringe() {
        FineModel.Builder b = FineModel.builderInCubes("fringe", ACROSS, 2, ACROSS);
        for (int z = 0; z < ACROSS; z++) {
            for (int x = 0; x < ACROSS; x++) {
                double ox = (x + 0.5 - ACROSS / 2.0) * CUBE;
                double oz = (z + 0.5 - ACROSS / 2.0) * CUBE;
                double a = Math.atan2(oz, ox);
                double r = Math.hypot(ox, oz);
                int h = Math.floorMod(x * 73 ^ z * 151 ^ (x * z + 5) * 31, 16);
                double inner = 0.45 + 0.05 * Math.sin(3 * a + 1) + 0.03 * Math.sin(7 * a) + 0.004 * h;
                double outer = 0.66 + 0.07 * Math.sin(2 * a + 2) + 0.06 * Math.sin(5 * a + 1) + 0.006 * h;
                if (r < inner || r > outer) {
                    continue;
                }
                b.box(x, 0, z, x + 1, h < 5 && r > inner + 0.06 ? 2 : 1, z + 1, h == 3 || h == 11 ? DIRT : MOSS);
            }
        }
        return b.build();
    }

    /** Half a hide: worn thin and ragged at its foot, patched, with a hem along the middle where hands have made it dark. */
    private static FineModel hide(int half) {
        FineModel.Builder b = FineModel.builderInCubes("hide " + half, WIDE, HIGH, THICK);
        for (int y = 0; y < HIGH; y++) {
            for (int k = 0; k < WIDE; k++) {
                // Counted from where it hangs to where the halves meet.
                int x = half == 0 ? k : WIDE - 1 - k;
                int frays = 1 + Math.floorMod(k * 7 + half * 5 + k * k, 3) + (k > 6 ? 1 : 0);
                if (y < frays || y > 20 && k == WIDE - 1 && y % 5 == 0) {
                    continue;
                }
                int h = Math.floorMod((k * 5 + half * 3) / 7 * 31 + (y + k / 2) / 6 * 17 + half * 11, 9);
                VoxelType of = k == WIDE - 1 || y > HIGH - 3 ? BARK : y > 10 && y < 16 && k > 1 && k < 6 && half == 1 ? WICKER : h < 5 ? TIMBER : h < 8 ? BARK : DEADWOOD;
                // It hangs in folds.
                int fold = (k + half * 2) % 5 < 3 ? 0 : 1;
                b.box(x, y, fold, x + 1, y + 1, fold + 1, of);
                if ((k + half * 2) % 5 == 2 || (k + half * 2) % 5 == 4) {
                    b.box(x, y, 0, x + 1, y + 1, THICK, of);
                }
            }
        }
        return b.build();
    }
}
