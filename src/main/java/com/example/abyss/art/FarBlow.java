package com.example.abyss.art;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Relics;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Things;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;

import java.util.HashSet;
import java.util.Set;

/** A Far Fist's blow where it lands: as big as a cart, up to twenty blocks off. */
public final class FarBlow implements Going {

    public static final double FAR = 20;
    private static final double R = 0.62;
    private static final double LASTS = 0.42;

    private final double x;
    private final double y;
    private final double z;
    private final float[] ray;
    private final boolean heavy;
    private double t;
    /** From where it was struck, and how far that is; and how high over the ground its way goes, all along it. */
    private final double[] from;
    private final double way;
    private final double[] over = new double[(int) FAR + 2];

    /** Strikes at once, at the first thing in the way. */
    public FarBlow(Field field, User by, float[] ray, boolean heavy) {
        this.ray = ray.clone();
        this.heavy = heavy;
        double ex = by.x();
        double ey = by.y() + by.eyes();
        double ez = by.z();
        double free = field.free(ex, ey, ez, ray, FAR);
        // It is wide: whoever it brushes along its way out there stops it.
        double least = free;
        float[] side = {-ray[2], 0, ray[0]};
        Set<Object> not = new HashSet<>(Set.of(by.self()));
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI / 4;
            double r = i == 8 ? 0 : R * 0.7;
            double ox = side[0] * Math.cos(a) * r;
            double oy = Math.sin(a) * r;
            double oz = side[2] * Math.cos(a) * r;
            Field.Met on = field.touch(ex + ox, ey + oy, ez + oz, ray, least, not);
            if (on != null) {
                least = on.far();
            }
        }
        double back = Math.max(0.3, least - 0.35);
        x = ex + ray[0] * back;
        y = ey + ray[1] * back;
        z = ez + ray[2] * back;
        from = by.hand();
        way = Math.max(0.1, Math.sqrt((x - from[0]) * (x - from[0]) + (y - from[1]) * (y - from[1]) + (z - from[2]) * (z - from[2])));
        for (int i = 0; i < over.length; i++) {
            double k = Math.min(1, i / way);
            over[i] = field.free(from[0] + (x - from[0]) * k, from[1] + (y - from[1]) * k, from[2] + (z - from[2]) * k, new float[]{0, -1, 0}, 3);
        }
        if (least >= FAR) {
            field.heard(Sound.SWISH, x, y, z, 0.8f, 0.5f); // only air
            return;
        }
        boolean flesh = false;
        double fast = heavy ? 11 : 6;
        for (int i = 0; i < 17; i++) {
            double a = i * Math.PI / 4;
            double r = i == 16 ? 0 : i < 8 ? R : R * 0.5;
            double sx = x - ray[0] * 0.5 + side[0] * Math.cos(a) * r;
            double sy = y - ray[1] * 0.5 + Math.sin(a) * r;
            double sz = z - ray[2] * 0.5 + side[2] * Math.cos(a) * r;
            Field.Met on = field.touch(sx, sy, sz, ray, 1.9, not);
            if (on == null) {
                continue;
            }
            flesh = true;
            not.add(on.who().self());
            field.lands(by, new Field.Blow(Weapon.FAR_FIST, heavy, false, 1, 1, true), on, sx, sy, sz, ray, ray);
            on.who().flings(ray[0] * fast, 1.5 + ray[1] * fast * 0.5 + fast * 0.2, ray[2] * fast, heavy ? 1.6 : 0.5);
        }
        if (free < least + 0.8) {
            double bx = ex + ray[0] * (free + 0.15);
            double by_ = ey + ray[1] * (free + 0.15);
            double bz = ez + ray[2] * (free + 0.15);
            field.breaks(by, bx, by_, bz, heavy ? 0.85 : 0.42, new float[]{ray[0], ray[2]});
        }
        field.heard(flesh ? Sound.HIT_FLESH : Sound.ROCK_HIT, x, y, z, 1, 0.55f);
        field.heard(Sound.STRIKE, x, y, z, 1, 0.6f);
        field.startles(x, y, z, heavy ? 30 : 18);
        field.wonders(by, x, y, z, 14);
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        return t < LASTS;
    }

    private final Affine[] one = {new Affine()};

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        Things.Thing fist = Relics.part(Relics.Part.FIST);
        // It comes out of nothing a step before what it hits, is there, and is gone again.
        double k = Math.min(1, t / 0.07);
        double go = Math.max(0, (t - 0.2) / (LASTS - 0.2));
        float size = (float) ((heavy ? 1 : 0.72) * (0.55 + 0.45 * k) * (1 - go * go));
        double off = -1.1 * (1 - k) - 0.35 * go;
        float px = (float) (x + ray[0] * off - cx);
        float py = (float) (y + ray[1] * off - cy);
        float pz = (float) (z + ray[2] * off - cz);
        one[0].stand(px, py, pz, (float) Math.atan2(ray[2], ray[0]), Puppet.UNIT * size).pitch((float) -Math.atan2(ray[1], Math.hypot(ray[0], ray[2])));
        stage.add(fist.figure(), fist.figure().colours(), 0, one, 1, px, py, pz, 1.6f);
        ripples(stage, cx, cy, cz);
    }

    private static final Dots AIR = new Dots(0xeaf3fa, 0.3f);
    private static final Dots DUST = new Dots(0xa89a84, 0.04f);
    private static final double RUNS = 0.09;

    /** What it is struck through on its way: the air closes behind it in rings, one after another, each wider, and the ground under it smokes. */
    private void ripples(Stage stage, double cx, double cy, double cz) {
        float[] side = {-ray[2], 0, ray[0]};
        float level = Math.max(1e-3f, (float) Math.hypot(ray[0], ray[2]));
        float[] up = {-ray[1] * ray[0] / level, level, -ray[1] * ray[2] / level};
        AIR.begin(stage);
        DUST.begin(stage);
        double each = Math.max(0.8, way / 14);
        int n = 0;
        for (double on = 0.5; on < way - 0.3; on += each, n++) {
            double k = on / way;
            double age = t - RUNS * k;
            double u = age / 0.26;
            double mx = from[0] + (x - from[0]) * k;
            double my = from[1] + (y - from[1]) * k;
            double mz = from[2] + (z - from[2]) * k;
            if (u > 0 && u < 1) {
                double r = (0.1 + 0.34 * k) * (heavy ? 1.25 : 0.8) + 0.34 * (1 - (1 - u) * (1 - u));
                int many = 12 + (int) (16 * k);
                for (int i = 0; i < many; i++) {
                    if (Sculpt.hash(i, n, 77) < 0.22) {
                        continue; // never a whole ring
                    }
                    double a = (i + 0.7 * Sculpt.hash(i, n, 78)) * 2 * Math.PI / many;
                    double q = r * (0.9 + 0.2 * Sculpt.hash(i, n, 79));
                    double c = Math.cos(a) * q / level;
                    double s = Math.sin(a) * q;
                    double drags = 0.3 * u * Sculpt.hash(i, n, 80);
                    AIR.dot(mx + side[0] * c + up[0] * s + ray[0] * drags - cx, my + up[1] * s + ray[1] * drags - cy, mz + side[2] * c + up[2] * s + ray[2] * drags - cz,
                            (float) ((0.022 + 0.022 * k) * (1 - u) * (0.6 + 0.8 * Sculpt.hash(i, n, 81))));
                }
            }
            double v = age / 0.4;
            double low = over[(int) Math.min(over.length - 1, on)];
            if (v > 0 && v < 1 && low < 2.6) {
                for (int i = 0; i < 9; i++) {
                    double off = (Sculpt.hash(i, n, 82) * 2 - 1) * (0.25 + 1.1 * (1 - (1 - v) * (1 - v)));
                    double along = (Sculpt.hash(i, n, 83) - 0.5) * each;
                    DUST.dot(mx + side[0] * off / level + ray[0] * along - cx, my - low + 1.3 * v * (1 - v) * Sculpt.hash(i, n, 84) + 0.02 - cy, mz + side[2] * off / level + ray[2] * along - cz,
                            (float) ((0.03 + 0.05 * Sculpt.hash(i, n, 85)) * Math.min(1, (1 - v) * 2.5)));
                }
            }
        }
        AIR.end();
        DUST.end();
    }
}
