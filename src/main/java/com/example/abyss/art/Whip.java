package com.example.abyss.art;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Relics;
import com.example.abyss.life.Shots;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Things;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;

import java.util.HashSet;
import java.util.Set;

/** The Backbone drawn apart: its bones on their cord lash round once, about shields, corners and legs, and snap back. With a wide swing it goes far round, and with a quick one
 * less far and sooner. */
public final class Whip implements Going {

    /** How far it reaches, and how long a lash and the way back take. */
    public static final double REACH = 6;
    private static final double BACK = 0.26;
    private static final int BONES = 19;

    private final Field field;
    private final User by;
    private final float[] f;
    private final float[] d;
    private double t;
    private double angle;
    /** How long the lash takes, how far round it goes to either side, and whether it has their weight behind it. */
    private final double out;
    private final double wide;
    private final boolean heavy;
    private boolean cracked;
    private final Set<Object> met = new HashSet<>();
    /** Where each of its bones is, and was a step ago. */
    private final double[][] at = new double[BONES + 1][3];

    /** @param f the way they look, and {@code d} the way it goes round, square to that */
    public Whip(Field field, User by, float[] f, float[] d, boolean heavy) {
        this.heavy = heavy;
        out = heavy ? 0.3 : 0.22;
        wide = heavy ? 1.35 : 0.8;
        angle = -wide;
        this.field = field;
        this.by = by;
        this.f = f.clone();
        this.d = d.clone();
        lies(0.15);
        field.heard(Sound.RATTLE, by.x(), by.y() + 1.3, by.z(), 0.6f, 1.5f);
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        if (!by.there() || t > out + BACK) {
            return false;
        }
        if (t <= out) {
            // Slow to get going, and fastest at its end.
            double k = t / out;
            double to = -wide + 2 * wide * k * k * (3 - 2 * k);
            for (double a = angle; a < to; a += 0.045) {
                angle = a;
                strikes(a);
            }
            angle = to;
            lies(0.35 + 0.65 * Math.min(1, k * 2.2));
        } else {
            if (!cracked) {
                cracked = true;
                double[] end = at[BONES];
                field.heard(Sound.STRIKE, end[0], end[1], end[2], 0.7f, 1.9f);
            }
            double k = 1 - (t - out) / BACK;
            lies(Math.max(0.08, k * k));
        }
        return true;
    }

    private float[] ray(double a) {
        double c = Math.cos(a);
        double s = Math.sin(a);
        return new float[]{(float) (f[0] * c + d[0] * s), (float) (f[1] * c + d[1] * s), (float) (f[2] * c + d[2] * s)};
    }

    private float[] moves(double a) {
        double c = Math.cos(a);
        double s = Math.sin(a);
        return new float[]{(float) (d[0] * c - f[0] * s), (float) (d[1] * c - f[1] * s), (float) (d[2] * c - f[2] * s)};
    }

    /** Along it from the eyes: straight as far as there is nothing, and from a corner on round that. */
    private void strikes(double a) {
        double x = by.x();
        double y = by.y() + by.eyes() - 0.12;
        double z = by.z();
        float[] ray = ray(a);
        float[] way = moves(a);
        double free = field.free(x, y, z, ray, REACH);
        if (along(x, y, z, ray, way, Math.min(free, REACH))) {
            return;
        }
        double left = REACH - free;
        if (left > 0.6 && free > 0.4) {
            // Its end swings on about the corner: the further round it is, the more of it is behind there.
            double px = x + ray[0] * (free - 0.12);
            double py = y + ray[1] * (free - 0.12);
            double pz = z + ray[2] * (free - 0.12);
            float[] on = bent(ray, way);
            along(px, py, pz, on, way, Math.min(left, field.free(px, py, pz, on, left)));
        }
    }

    private static float[] bent(float[] ray, float[] way) {
        float[] on = {ray[0] * 0.35f + way[0], ray[1] * 0.35f + way[1], ray[2] * 0.35f + way[2]};
        float n = (float) Math.sqrt(on[0] * on[0] + on[1] * on[1] + on[2] * on[2]);
        return new float[]{on[0] / n, on[1] / n, on[2] / n};
    }

    private boolean along(double x, double y, double z, float[] ray, float[] way, double far) {
        Set<Object> not = new HashSet<>(met);
        not.add(by.self());
        Field.Met on = field.touch(x, y, z, ray, far, not); // nobody's guard is in its way: it goes round that
        if (on == null) {
            return false;
        }
        Being who = on.who();
        met.add(who.self());
        double hit = y + ray[1] * on.far() - who.y();
        boolean end = on.far() > REACH * 0.6;
        Cut c = field.lands(by, new Field.Blow(Weapon.BACKBONE, heavy && end, false, 1, end ? 1 : 0.8f, true), on, x, y, z, ray, way);
        if (!who.dead() && !who.flies() && hit < who.tall() * 0.36 && who.weight() < 2.5 && heavy && (c == null || !c.stopped)) {
            // Round the legs, and those go with it.
            who.flings(-ray[0] * 3 + way[0] * 2, 1.8, -ray[2] * 3 + way[2] * 2, 1.4);
        }
        return true;
    }

    /** Lays its bones out, so far of all the way it reaches. */
    private void lies(double k) {
        double[] h = by.hand();
        for (int i = 0; i <= BONES; i++) {
            double r = i / (double) BONES;
            // What is further out comes a little after.
            double a = angle - (t < out ? 0.85 : 0.35) * r * r * (t < 0.02 ? 0 : 1);
            float[] ray = ray(Math.max(-wide, a));
            double far = REACH * k * r;
            double x = by.x();
            double y = by.y() + by.eyes() - 0.12;
            double z = by.z();
            double px = x + ray[0] * far;
            double py = y + ray[1] * far;
            double pz = z + ray[2] * far;
            double w = Math.max(0, 1 - r * 3.2); // from the hand on
            at[i][0] = px + (h[0] - px) * w;
            at[i][1] = py + (h[1] - py) * w - 0.16 * Math.sin(Math.PI * r) * (1 - k);
            at[i][2] = pz + (h[2] - pz) * w;
            if (i > 0) {
                clear(at[i - 1], at[i], moves(a));
            }
        }
    }

    /** Where a wall is in the way it lies along that. */
    private void clear(double[] from, double[] to, float[] way) {
        double dx = to[0] - from[0];
        double dy = to[1] - from[1];
        double dz = to[2] - from[2];
        double n = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (n < 0.02) {
            return;
        }
        float[] ray = {(float) (dx / n), (float) (dy / n), (float) (dz / n)};
        double free = field.free(from[0], from[1], from[2], ray, n);
        if (free < n) {
            float[] on = bent(ray, way);
            double q = field.free(from[0], from[1], from[2], on, n);
            double go = Math.min(n, q) * 0.9;
            to[0] = from[0] + on[0] * go;
            to[1] = from[1] + on[1] * go;
            to[2] = from[2] + on[2] * go;
        }
    }

    private final Affine[] one = {new Affine()};

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        Things.Thing bone = Relics.part(Relics.Part.SPINE_BONE);
        Things.Thing point = Relics.part(Relics.Part.SPINE_POINT);
        Things.Thing cord = Relics.part(Relics.Part.SPINE_CORD);
        for (int i = 0; i < BONES; i++) {
            double[] a = at[i];
            double[] b = at[i + 1];
            double dx = b[0] - a[0];
            double dy = b[1] - a[1];
            double dz = b[2] - a[2];
            double n = Math.max(1e-3, Math.sqrt(dx * dx + dy * dy + dz * dz));
            float yaw = (float) Math.atan2(dz, dx);
            float pitch = (float) -Math.atan2(dy, Math.hypot(dx, dz));
            float x = (float) (a[0] - cx);
            float y = (float) (a[1] - cy);
            float z = (float) (a[2] - cz);
            one[0].stand(x, y, z, yaw, Puppet.UNIT).pitch(pitch).stretch((float) n);
            stage.add(cord.figure(), cord.figure().colours(), 0, one, 1, x, y, z, 1);
            Things.Thing t = i == BONES - 1 ? point : bone;
            float mx = (float) ((a[0] + b[0]) / 2 - cx);
            float my = (float) ((a[1] + b[1]) / 2 - cy);
            float mz = (float) ((a[2] + b[2]) / 2 - cz);
            Shots.lie(one[0], t, mx, my, mz, yaw, pitch, false);
            stage.add(t.figure(), t.figure().colours(), 0, one, 1, mx, my, mz, 0.5f);
        }
    }
}
