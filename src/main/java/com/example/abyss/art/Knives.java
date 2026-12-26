package com.example.abyss.art;

import com.example.abyss.item.Item;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Shots;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Things;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Hound Knives: those somebody has let go of hover about their shoulders, and go for whatever they fight. */
public final class Knives implements Going {

    /** How far from whoever they are of they go for somebody. */
    public static final double FAR = 16;
    private static final double FAST = 19;
    private static final float ALONE = 0.4f;

    private final class Knife {
        double x;
        double y;
        double z;
        double wasX;
        double wasY;
        double wasZ;
        double vx;
        double vy;
        double vz;
        /** Seconds until it goes for them again; and whether it is on its way through them. */
        double rests;
        boolean dives;
        boolean met;
        double dived;
        double yaw;
        double pitch;
        final double salt = Math.random() * 10;
        /** How far round whoever they are of it is on a run it takes for no reason, 0 to 1; or -1. And until when it stays where it is. */
        double runs = -1;
        double bored = 2 + 4 * Math.random();
        /** How far over it has turned, thrown off the fingers. */
        double rolls;
    }

    private final Field field;
    private final User by;
    private final Item one;
    private final List<Knife> all = new ArrayList<>();
    private Being prey;
    /** One of them is on its way into the hand. */
    private Knife home;
    private double t;

    public Knives(Field field, User by, Item one) {
        this.field = field;
        this.by = by;
        this.one = one;
    }

    public User by() {
        return by;
    }

    /**
     * How hard one of them hits, of what it would do in a hand, with so many out: there is no arm behind it, and each has less of a run at them the more there are.
     * So another one always helps, but four do about twice what one does, not four times.
     */
    static float each(int out) {
        return ALONE / (float) Math.sqrt(Math.max(1, out));
    }

    /** Lets go of one more, from the hand. */
    public void lets(double[] from) {
        Knife k = new Knife();
        k.x = k.wasX = from[0];
        k.y = k.wasY = from[1];
        k.z = k.wasZ = from[2];
        float[] f = by.looks();
        // Out to one side and the other by turns, and each two further back: a fan.
        double a = by.yaw() + (all.size() % 2 == 0 ? -1 : 1) * (0.85 + 0.35 * (all.size() / 2));
        k.vx = Math.cos(a) * 8.5 + f[0] * 2;
        k.vy = 3.4;
        k.vz = Math.sin(a) * 8.5 + f[2] * 2;
        k.yaw = a;
        k.rolls = 1;
        all.add(k);
        field.heard(Sound.SWISH, k.x, k.y, k.z, 0.4f, 1.5f);
    }

    public int many() {
        return all.size();
    }

    /** Whom they go for from now on: whoever their owner fights, or points at. */
    public void goes(Being at) {
        if (at == null || at.self() == by.self() || at.dead() || prey != null && prey.self() == at.self()) {
            return;
        }
        if (prey == null || prey.dead()) {
            for (int i = 0; i < all.size(); i++) {
                all.get(i).rests = 0.12 + 0.22 * i; // one after the other
            }
        }
        prey = at;
        for (Knife k : all) {
            k.runs = -1;
            k.rolls = 0;
        }
    }

    /** Whether one is on its way into the hand. */
    public boolean homing() {
        return home != null;
    }

    /** Whom they are at, or null. */
    public Being prey() {
        return prey;
    }

    /** Back to hovering. */
    public void calls() {
        prey = null;
        for (Knife k : all) {
            k.dives = false;
        }
    }

    /** The nearest comes into the hand. */
    public void comes() {
        if (home != null || all.isEmpty()) {
            return;
        }
        double[] h = by.hand();
        double least = 1e9;
        for (Knife k : all) {
            double d = Math.hypot(Math.hypot(k.x - h[0], k.y - h[1]), k.z - h[2]);
            if (d < least) {
                least = d;
                home = k;
            }
        }
    }

    /** Where one of them hovers: beside and a little over the shoulders, one to the left, one to the right, further back with each two. */
    private double[] place(int i) {
        double side = i % 2 == 0 ? -1 : 1;
        int row = i / 2;
        double a = by.yaw() + side * (0.72 + 0.62 * row);
        double r = 1.02 + 0.06 * row;
        Knife k = all.get(i);
        double bob = 0.07 * Math.sin(t * 1.9 + k.salt) + 0.03 * Math.sin(t * 5.3 + k.salt * 3);
        a += 0.13 * Math.sin(t * 0.9 + k.salt * 2);
        if (k.runs >= 0) {
            // Once right round them, and lower behind.
            double on = k.runs * k.runs * (3 - 2 * k.runs);
            a += side * 2 * Math.PI * on;
            r += 0.55 * Math.sin(Math.PI * on);
            bob -= 0.3 * Math.sin(Math.PI * on);
        }
        return new double[]{by.x() + Math.cos(a) * r, by.y() + by.eyes() + 0.28 - 0.05 * row + bob, by.z() + Math.sin(a) * r};
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        if (!by.there()) {
            ends();
            return false;
        }
        if (prey != null && (prey.dead() || prey.distance(by.x(), by.y() + 1, by.z()) > FAR + 4)) {
            calls();
        }
        for (int i = all.size() - 1; i >= 0; i--) {
            Knife k = all.get(i);
            k.wasX = k.x;
            k.wasY = k.y;
            k.wasZ = k.z;
            if (k == home) {
                double[] h = by.hand();
                flies(k, h[0], h[1], h[2], 24, 16, dt);
                points(k, h[0] - k.x, h[1] - k.y, h[2] - k.z, dt * 16);
                if (Math.hypot(Math.hypot(k.x - h[0], k.y - h[1]), k.z - h[2]) < 0.4) {
                    all.remove(k);
                    home = null;
                    if (!by.gets(one.times(1))) {
                        field.drop(one.times(1), k.x, k.y, k.z, 0, 0.5, 0);
                    }
                    field.heard(Sound.DIG_LEAVES, k.x, k.y, k.z, 0.4f, 1.6f);
                }
            } else if (prey == null) {
                idles(k, dt);
                double[] p = place(i);
                double far = Math.hypot(Math.hypot(p[0] - k.x, p[1] - k.y), p[2] - k.z);
                // Thrown, it is let fly for a moment before it minds where it belongs.
                flies(k, p[0], p[1], p[2], 5 + far * 5, k.rolls > 0.55 ? 1.5 : 9, dt);
                // It points where they look, its edge up; on a run it looks where it goes, and for the rest it glances about.
                double to = k.runs >= 0 ? Math.atan2(k.vz, k.vx) : by.yaw() + 0.35 * Math.sin(t * 0.7 + k.salt) * Math.sin(t * 2.3 + k.salt * 4);
                k.yaw += Math.IEEEremainder(to - k.yaw, 2 * Math.PI) * Math.min(1, dt * 9);
                k.pitch += (by.pitch() * 0.6 - 0.12 - k.pitch) * Math.min(1, dt * 7);
            } else {
                hunts(k, i, dt);
            }
            if (Double.isNaN(k.x)) {
                all.remove(k);
            }
        }
        return !all.isEmpty();
    }

    /** They are never quite still: now and then one of them has to go for a run. */
    private void idles(Knife k, float dt) {
        k.rolls = Math.max(0, k.rolls - dt * 2.2);
        if (k.runs >= 0) {
            k.runs += dt / 0.95;
            if (k.runs >= 1) {
                k.runs = -1;
                k.bored = 3 + 6 * Math.random();
            }
        } else if ((k.bored -= dt) < 0) {
            boolean one = all.stream().noneMatch(o -> o.runs >= 0);
            k.runs = one ? 0 : -1; // one at a time
            k.bored = one ? 0 : 0.6;
            if (one) {
                field.heard(Sound.SWISH, k.x, k.y, k.z, 0.14f, 2.1f);
            }
        }
    }

    /** Toward a place: at most so fast, and turned to it so quickly. */
    private void flies(Knife k, double x, double y, double z, double fast, double keen, float dt) {
        double dx = x - k.x;
        double dy = y - k.y;
        double dz = z - k.z;
        double d = Math.max(1e-3, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double v = Math.min(fast, d * 9);
        double q = Math.min(1, keen * dt);
        k.vx += (dx / d * v - k.vx) * q;
        k.vy += (dy / d * v - k.vy) * q;
        k.vz += (dz / d * v - k.vz) * q;
        moves(k, dt);
    }

    private static void moves(Knife k, float dt) {
        k.x += k.vx * dt;
        k.y += k.vy * dt;
        k.z += k.vz * dt;
    }

    private void hunts(Knife k, int i, float dt) {
        double tx = prey.x();
        double ty = prey.y() + prey.tall() * (0.62 + 0.12 * Math.sin(k.salt * 3 + t));
        double tz = prey.z();
        k.rests -= dt;
        if (!k.dives) {
            // Round them, its point on them, waiting for its turn.
            double a = t * 1.7 + i * 2 * Math.PI / Math.max(1, all.size()) + k.salt * 0.1;
            double r = 1.5 + prey.wide() + 0.2 * Math.sin(t * 2.3 + k.salt);
            flies(k, tx + Math.cos(a) * r, ty + 0.5 + 0.25 * Math.sin(t * 2 + k.salt), tz + Math.sin(a) * r, 13, 7, dt);
            points(k, tx - k.x, ty - k.y, tz - k.z, dt * 12);
            double d = Math.sqrt((tx - k.x) * (tx - k.x) + (ty - k.y) * (ty - k.y) + (tz - k.z) * (tz - k.z));
            float[] ray = {(float) ((tx - k.x) / d), (float) ((ty - k.y) / d), (float) ((tz - k.z) / d)};
            if (k.rests <= 0 && d < r + 1.6 && field.free(k.x, k.y, k.z, ray, d) >= d - prey.wide() - 0.1) {
                Field.Met raised = field.steel(k.x, k.y, k.z, ray, d, 0.16);
                if (raised != null && raised.who().self() == prey.self()) {
                    k.rests = 0.08; // there is iron in the way: it goes on round them until there isn't
                    return;
                }
                k.dives = true;
                k.met = false;
                k.dived = 0;
                k.vx = ray[0] * FAST;
                k.vy = ray[1] * FAST;
                k.vz = ray[2] * FAST;
                field.heard(Sound.TERN_DIVE, k.x, k.y, k.z, 0.35f, 2);
            }
            return;
        }
        k.dived += dt;
        double v = Math.sqrt(k.vx * k.vx + k.vy * k.vy + k.vz * k.vz);
        float[] ray = {(float) (k.vx / v), (float) (k.vy / v), (float) (k.vz / v)};
        points(k, ray[0], ray[1], ray[2], 1);
        double go = v * dt;
        if (!k.met) {
            Field.Met steel = field.steel(k.x, k.y, k.z, ray, go + 0.25, 0.05);
            if (steel != null && steel.who().self() == prey.self()) {
                field.parried(by, steel, ray, false);
                field.heard(Sound.CHISEL, k.x, k.y, k.z, 0.7f, 1.5f);
                field.strewn().sparks(k.x, k.y, k.z, -ray[0] * 0.5f, 0.3f, -ray[2] * 0.5f, 8);
                falls(k); // knocked down: it has to be picked up
                return;
            }
            Field.Met on = field.touch(k.x, k.y, k.z, ray, go + 0.3, Set.of(by.self()));
            if (on != null) {
                Cut c = field.lands(by, new Field.Blow(Weapon.HOUND_KNIFE, false, true, 1, each(all.size()), true), on, k.x, k.y, k.z, ray, ray);
                k.met = true;
                if (c != null && c.glanced) {
                    // Thrown back off plates or a shell.
                    k.vx *= -0.4;
                    k.vy = 3.5;
                    k.vz *= -0.4;
                    k.dives = false;
                    k.rests = 1.5 + Math.random();
                    return;
                }
                k.dived = Math.max(k.dived, 0.25);
            }
        }
        double free = field.free(k.x, k.y, k.z, ray, go + 0.1);
        if (free < go || k.dived > 0.5) {
            k.dives = false;
            k.rests = 0.75 + 0.5 * Math.random();
            k.vx *= 0.2;
            k.vy *= 0.2;
            k.vz *= 0.2;
            return;
        }
        moves(k, dt);
    }

    private static void points(Knife k, double dx, double dy, double dz, double quick) {
        double q = Math.min(1, quick);
        k.yaw += Math.IEEEremainder(Math.atan2(dz, dx) - k.yaw, 2 * Math.PI) * q;
        k.pitch += (Math.atan2(dy, Math.hypot(dx, dz)) - k.pitch) * q;
    }

    private void falls(Knife k) {
        all.remove(k);
        if (home == k) {
            home = null;
        }
        field.drop(one.times(1), k.x, k.y, k.z, k.vx * -0.12, 2, k.vz * -0.12);
    }

    @Override
    public void moved() {
        calls();
        for (int i = 0; i < all.size(); i++) {
            Knife k = all.get(i);
            double[] p = place(i);
            k.x = k.wasX = p[0];
            k.y = k.wasY = p[1];
            k.z = k.wasZ = p[2];
            k.vx = k.vy = k.vz = 0;
        }
    }

    @Override
    public void ends() {
        for (Knife k : List.copyOf(all)) {
            falls(k);
        }
    }

    @Override
    public List<Item> out() {
        return all.isEmpty() ? List.of() : List.of(one.times(all.size()));
    }

    private final Affine[] at = {new Affine()};

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        Things.Thing th = Things.of(one.kind());
        for (Knife k : all) {
            float x = (float) (k.x - cx);
            float y = (float) (k.y - cy);
            float z = (float) (k.z - cz);
            Shots.lie(at[0], th, x, y, z, (float) k.yaw, (float) -k.pitch, false);
            if (k.rolls > 0) {
                at[0].turn((float) (k.rolls * k.rolls * 4 * Math.PI)); // over and over, flat
            }
            stage.add(th.figure(), th.figure().colours(), 0, at, 1, x, y, z, 0.6f);
        }
    }
}
