package com.example.abyss.art;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Relics;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Things;
import com.example.abyss.life.Weapon;
import com.example.abyss.light.Lights;
import com.example.abyss.sound.Sound;

import java.util.HashSet;
import java.util.Set;

/** What comes out of The Last Word: a beam four blocks thick, a hundred blocks long, and nothing it goes through is there any more, or ever again. */
public final class Beam implements Going {

    public static final double FAR = 100;
    public static final double R = 2;
    /** How fast it goes on, in blocks a second, how long it stands there, and how long it takes to go out. */
    private static final double FAST = 240;
    private static final double STANDS = 0.75;
    private static final double FADES = 0.4;

    private final Field field;
    private final User by;
    private double x;
    private double y;
    private double z;
    private final float[] ray;
    /** Where it ends: that stays where it is, whatever they do who hold the other end. */
    private final double[] end = new double[3];
    private double out;
    private double t;
    private final Set<Object> met = new HashSet<>();
    /** What it leaves glowing where it went through something. */
    public final Hot hot = new Hot();

    public Beam(Field field, User by, double[] from, float[] ray) {
        this.field = field;
        this.by = by;
        this.ray = ray.clone();
        x = from[0];
        y = from[1];
        z = from[2];
        for (int i = 0; i < 3; i++) {
            end[i] = from[i] + ray[i] * FAR;
        }
        field.heard(Sound.ERUPTION_BURST, x, y, z, 1, 1.3f);
        field.heard(Sound.BLAST, x, y, z, 1, 0.55f);
        field.heard(Sound.BLAST_ROLLS, x, y, z, 1, 0.7f);
        field.startles(x, y, z, 200);
        by.pushed(-ray[0] * 6, -ray[1] * 5 + 0.5, -ray[2] * 6);
    }

    /** How far a place is from its middle line, in blocks. */
    public double off(double[] at) {
        return off(at[0], at[1], at[2]);
    }

    /** How thick it is just now: at the mouth no thicker than that, and a few blocks on as thick as it gets. */
    private double thick(double at) {
        return R * Math.clamp(0.22 + at / 5, 0.16, 1);
    }

    /** It comes out of their palm for as long as it stands there: if they jump, fall or are driven sideways meanwhile, that end of it goes with them. */
    private void follows() {
        double[] h = by.hand();
        double along = (h[0] - x) * ray[0] + (h[1] - y) * ray[1] + (h[2] - z) * ray[2];
        double[] off = {h[0] - x - ray[0] * along, h[1] - y - ray[1] * along, h[2] - z - ray[2] * along};
        double far = Math.sqrt(off[0] * off[0] + off[1] * off[1] + off[2] * off[2]);
        if (far > 6 || along < -12) {
            return; // they are somewhere else altogether
        }
        x += off[0] * 0.85;
        y += off[1] * 0.85;
        z += off[2] * 0.85;
        double dx = end[0] - x;
        double dy = end[1] - y;
        double dz = end[2] - z;
        double n = Math.sqrt(dx * dx + dy * dy + dz * dz);
        ray[0] = (float) (dx / n);
        ray[1] = (float) (dy / n);
        ray[2] = (float) (dz / n);
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        if (t < FAR / FAST + STANDS) {
            follows();
        }
        double was = out;
        out = Math.min(FAR, out + FAST * dt);
        if (out > was) {
            for (double a = Math.max(0.6, was); a < out; a += 5) {
                double b = Math.min(out, a + 5);
                double r = thick((a + b) / 2);
                field.unmakes(x, y, z, ray, a, b, r);
                hot.feels(field, x, y, z, ray, a, b, r);
            }
        }
        if (t < FAR / FAST + STANDS) {
            takes();
        }
        return t < FAR / FAST + STANDS + FADES;
    }

    /** Whoever is in it is gone; whoever it only brushes loses what it brushed. */
    private void takes() {
        double mid = out / 2;
        for (Being b : field.near(x + ray[0] * mid, y + ray[1] * mid, z + ray[2] * mid, mid + 4)) {
            if (b.self() == by.self() || met.contains(b.self())) {
                continue;
            }
            double cy = b.y() + b.tall() / 2;
            double along = (b.x() - x) * ray[0] + (cy - y) * ray[1] + (b.z() - z) * ray[2];
            if (along < 0.4 || along > out) {
                continue;
            }
            // Its middle line against the beam's: how much of it is in there?
            int in = 0;
            double nearest = 99;
            double upAt = cy;
            for (int i = 0; i < 9; i++) {
                double up = b.y() + b.tall() * i / 8;
                double off = off(b.x(), up, b.z());
                in += off < thick(along) ? 1 : 0;
                if (off < nearest) {
                    nearest = off;
                    upAt = up;
                }
            }
            double r = thick(along);
            if (nearest > r + b.wide()) {
                continue;
            }
            met.add(b.self());
            if (in >= 4) {
                b.gone(by, false);
                field.heard(Sound.HISS, b.x(), b.y() + 1, b.z(), 1, 0.7f);
            } else {
                brushes(b, upAt);
            }
        }
    }

    private double off(double px, double py, double pz) {
        double dx = px - x;
        double dy = py - y;
        double dz = pz - z;
        double a = dx * ray[0] + dy * ray[1] + dz * ray[2];
        return Math.sqrt(Math.max(0, dx * dx + dy * dy + dz * dz - a * a));
    }

    private void brushes(Being b, double up) {
        Set<Object> not = new HashSet<>();
        for (Being o : field.near(b.x(), b.y() + 1, b.z(), 4)) {
            if (o.self() != b.self()) {
                not.add(o.self());
            }
        }
        double a = (b.x() - x) * ray[0] + (up - y) * ray[1] + (b.z() - z) * ray[2];
        double sx = x + ray[0] * a;
        double sy = y + ray[1] * a;
        double sz = z + ray[2] * a;
        double dx = b.x() - sx;
        double dy = up - sy;
        double dz = b.z() - sz;
        double n = Math.max(0.05, Math.sqrt(dx * dx + dy * dy + dz * dz));
        float[] to = {(float) (dx / n), (float) (dy / n), (float) (dz / n)};
        Field.Met on = field.touch(sx, sy, sz, to, n + 0.6, not);
        if (on != null) {
            field.lands(by, new Field.Blow(Weapon.LAST_WORD, true, false, 1, 4, true), on, sx, sy, sz, to, ray);
        }
    }

    private final Affine[] one = {new Affine()};
    private static final Dots SPARKS = new Dots(0xbfe4ff, 1);

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        double go = Math.max(0, t - FAR / FAST - STANDS) / FADES;
        double k = (1 - go) * (1 + 0.05 * Math.sin(time * 60));
        Things.Thing beam = Relics.part(Relics.Part.BEAM);
        float yaw = (float) Math.atan2(ray[2], ray[0]);
        float pitch = (float) -Math.atan2(ray[1], Math.hypot(ray[0], ray[2]));
        double[] h = by.hand();
        double begins = Math.clamp((h[0] - x) * ray[0] + (h[1] - y) * ray[1] + (h[2] - z) * ray[2], -9, 0); // it drove them back, and still comes out of their palm
        for (double a = begins; a < out; a += a < 6 ? 1 : 4) {
            double long_ = a < 6 ? 1 : Math.min(4, out - a);
            float px = (float) (x + ray[0] * a - cx);
            float py = (float) (y + ray[1] * a - cy);
            float pz = (float) (z + ray[2] * a - cz);
            float wide = (float) (thick(a + long_ / 2) * 2 * k);
            one[0].stand(px, py, pz, yaw, Puppet.UNIT).pitch(pitch).roll((float) (time * 7)).scale(wide).stretch((float) (long_ / wide));
            stage.add(beam.figure(), beam.figure().colours(), 0, one, 1, px, py, pz, 5);
        }
        // Splinters of light go with it, close about it.
        SPARKS.begin(stage);
        for (int i = 0; i < 90; i++) {
            double a = (Sculpt.hash(i, 1, 4) * FAR + time * 90) % Math.max(1, out);
            double w = Sculpt.hash(i, 2, 4) * 6.283 + time * 3;
            double r = thick(a) * (1.02 + 0.3 * Sculpt.hash(i, 3, 4)) * k;
            double ux = -ray[2];
            double uz = ray[0];
            double n = Math.max(1e-3, Math.hypot(ux, uz));
            ux /= n;
            uz /= n;
            double vx = -uz * ray[1];
            double vy = uz * ray[0] - ux * ray[2];
            double vz = ux * ray[1];
            SPARKS.dot(x + ray[0] * a + (ux * Math.cos(w) + vx * Math.sin(w)) * r - cx, y + ray[1] * a + vy * Math.sin(w) * r - cy, z + ray[2] * a + (uz * Math.cos(w) + vz * Math.sin(w)) * r - cz,
                    0.09f * (float) k);
        }
        SPARKS.end();
    }

    @Override
    public void lights(Lights to) {
        float k = (float) (1 - Math.max(0, t - FAR / FAST - STANDS) / FADES);
        for (double a = 3; a < out; a += 13) {
            to.moving(x + ray[0] * a, y + ray[1] * a, z + ray[2] * a, 0.7f * k, 0.85f * k, k, 22, this);
        }
    }
}
