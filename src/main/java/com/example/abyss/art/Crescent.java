package com.example.abyss.art;

import com.example.abyss.item.Item;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Things;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Crescent in the air: round one side to where somebody looked, round the other side back, and into the hand. */
public final class Crescent implements Going {

    /** How far it flies at most. */
    public static final double FAR = 22;

    private static final double FAST = 23;

    private final Field field;
    private final User by;
    private final Item item;
    private final double[] from;
    private final double[] to;
    private final double[] side;
    private final double far;
    private final boolean heavy;
    private double x;
    private double y;
    private double z;
    private double wasX;
    private double wasY;
    private double wasZ;
    /** How far along the way out it is, 0 to 1; and then along the way back, from 1 to 2. */
    private double k;
    private double turned;
    private double sang;
    private final Set<Object> met = new HashSet<>();

    /**
     * @param ray   the way they look
     * @param far   how far off it turns round
     * @param left  which side it goes round: 1 for to their left, -1 for the right, and what is between goes flatter
     * @param up    and how much over or under
     */
    public Crescent(Field field, User by, Item item, float[] ray, double far, double left, double up, boolean heavy) {
        this.field = field;
        this.by = by;
        this.item = item;
        this.far = far;
        this.heavy = heavy;
        from = by.hand();
        double ey = by.y() + by.eyes();
        to = new double[]{by.x() + ray[0] * far, ey + ray[1] * far, by.z() + ray[2] * far};
        double level = Math.max(1e-3, Math.hypot(ray[0], ray[2]));
        side = new double[]{ray[2] / level * left - ray[1] * ray[0] / level * up, level * up, -ray[0] / level * left - ray[1] * ray[2] / level * up};
        x = wasX = from[0];
        y = wasY = from[1];
        z = wasZ = from[2];
        field.heard(Sound.SWISH, x, y, z, 0.7f, 1.2f);
    }

    private double[] at(double q) {
        boolean back = q > 1;
        double[] a = back ? to : from;
        double[] b = back ? by.hand() : to;
        double u = back ? q - 1 : q;
        double bulge = 0.36 * far * (back ? -1 : 1);
        double w = 4 * u * (1 - u);
        // It leaves flat and leans into the turn.
        double[] p = new double[3];
        for (int i = 0; i < 3; i++) {
            p[i] = a[i] + (b[i] - a[i]) * u + side[i] * bulge * w * 0.72;
        }
        return p;
    }

    @Override
    public boolean tick(float dt) {
        wasX = x;
        wasY = y;
        wasZ = z;
        turned += dt * 21;
        sang -= dt;
        if (sang < 0) {
            sang = 0.17;
            field.heard(Sound.SWISH, x, y, z, 0.35f, 1.5f);
        }
        boolean out = k < 1;
        double length = far * 1.28;
        double slow = out ? 1 - 0.45 * Math.max(0, k - 0.6) / 0.4 : 0.55 + 0.45 * Math.min(1, (k - 1) / 0.4); // it hangs a moment where it turns
        k += FAST * slow * dt / length;
        if (out && k >= 1) {
            met.clear();
        }
        if (k >= 2) {
            home();
            return false;
        }
        double[] p = at(k);
        double dx = p[0] - x;
        double dy = p[1] - y;
        double dz = p[2] - z;
        double d = Math.max(1e-4, Math.sqrt(dx * dx + dy * dy + dz * dz));
        float[] ray = {(float) (dx / d), (float) (dy / d), (float) (dz / d)};
        Field.Met steel = field.steel(x, y, z, ray, d + 0.2, 0.12);
        if (steel != null && !met.contains(steel.who().self()) && steel.who().self() != by.self()) {
            field.parried(by, steel, ray, heavy);
            field.strewn().sparks(x, y, z, -ray[0] * 0.5f, 0.3f, -ray[2] * 0.5f, 16);
            field.heard(Sound.HELMET_RING, x, y, z, 1, 1.2f);
            field.drop(item, x, y, z, ray[0] * -2.5, 2.5, ray[2] * -2.5);
            return false;
        }
        Set<Object> not = new HashSet<>(met);
        not.add(by.self());
        for (int i = 0; i < 3; i++) {
            double w = (i - 1) * 0.16;
            Field.Met on = field.touch(x - ray[2] * w, y, z + ray[0] * w, ray, d + 0.15, not);
            if (on != null) {
                met.add(on.who().self());
                Cut c = field.lands(by, new Field.Blow(Weapon.CRESCENT, heavy, false, 1, 1, true), on, x - ray[2] * w, y, z + ray[0] * w, ray, new float[]{-ray[2], 0, ray[0]});
                if (c != null && (c.glanced || c.stopped)) {
                    field.drop(item, x, y, z, ray[0] * -2, 2.5, ray[2] * -2); // off plates it goes to the ground
                    return false;
                }
                break;
            }
        }
        double free = field.free(x, y, z, ray, d);
        if (free < d && k < 1.92) {
            double v = FAST;
            field.ends(item, x + ray[0] * free, y + ray[1] * free, z + ray[2] * free, ray[0] * v, ray[1] * v, ray[2] * v);
            return false;
        }
        x = p[0];
        y = p[1];
        z = p[2];
        return true;
    }

    /** Whether it will be back in a moment. */
    public boolean comes() {
        return k > 1.62;
    }

    private void home() {
        field.heard(Sound.DIG_LEAVES, x, y, z, 0.5f, 1.4f);
        if (!by.there() || !by.gets(item)) {
            field.drop(item, x, y, z, 0, 0.5, 0);
        }
    }

    @Override
    public void moved() {
        double[] h = by.hand();
        x = wasX = h[0];
        y = wasY = h[1];
        z = wasZ = h[2];
        k = 2; // it finds the hand, wherever that is
    }

    @Override
    public void ends() {
        field.drop(item, x, y, z, 0, 0, 0);
    }

    @Override
    public List<Item> out() {
        return List.of(item);
    }

    private final Affine[] one = {new Affine()};

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        Things.Thing t = Things.of(item);
        float px = (float) (x - cx);
        float py = (float) (y - cy);
        float pz = (float) (z - cz);
        // Flat, and over and over about its own middle; tipped into the curve.
        com.example.abyss.life.Shots.flat(one[0], t, px, py, pz, (float) Math.atan2(to[2] - from[2], to[0] - from[0]), (float) turned, (float) (0.35 * side[1] + 0.18));
        stage.add(t.figure(), t.figure().colours(), 0, one, 1, px, py, pz, 0.8f);
    }
}
