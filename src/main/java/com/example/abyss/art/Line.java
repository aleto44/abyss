package com.example.abyss.art;

import com.example.abyss.item.Item;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Shots;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Things;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;

import java.util.List;
import java.util.Set;

/** Give and Take, thrown: a harpoon with its line still in the hand. What it is in and who holds the line are pulled together, the lighter one more. */
public final class Line implements Going {

    /** How long the line is. */
    public static final double LONG = 24;
    private static final double PULLS = 10.5;
    private static final double FALLS = 9.8;

    private enum State {FLIES, HOLDS, RETURNS}

    private final Field field;
    private final User by;
    private final Item item;
    private State state = State.FLIES;
    private double x;
    private double y;
    private double z;
    private double wasX;
    private double wasY;
    private double wasZ;
    private double vx;
    private double vy;
    private double vz;
    private float yaw;
    private float pitch;
    /** What it is in: somebody, and where on them; a loose thing; or else a wall. */
    private Being in;
    private double high;
    private double aside;
    private Loose thing;
    private boolean pulls;
    private boolean lost;
    private double creaked;
    private double t;

    public Line(Field field, User by, Item item, double[] from, float[] ray, double fast) {
        this.field = field;
        this.by = by;
        this.item = item;
        x = wasX = from[0];
        y = wasY = from[1];
        z = wasZ = from[2];
        double[] v = Aim.at(field, by, x, y, z, ray, fast, FALLS, 14);
        vx = v[0];
        vy = v[1];
        vz = v[2];
        turns(ray);
        field.heard(Sound.SWISH, x, y, z, 0.8f, 0.9f);
    }

    private void turns(float[] ray) {
        yaw = (float) Math.atan2(ray[2], ray[0]);
        pitch = (float) -Math.atan2(ray[1], Math.hypot(ray[0], ray[2]));
    }

    /** Which way the line goes, from the hand, one long. */
    public double[] way() {
        double[] h = by.hand();
        double d = Math.max(1e-3, Math.sqrt((x - h[0]) * (x - h[0]) + (y - h[1]) * (y - h[1]) + (z - h[2]) * (z - h[2])));
        return new double[]{(x - h[0]) / d, (y - h[1]) / d, (z - h[2]) / d};
    }

    /** How fast line comes in, in blocks a second, and how much of that is whoever holds it going to the other end, 0 to 1; 0 while nobody pulls. */
    private double reels;
    private double mine;

    public double reels() {
        return reels;
    }

    public double mine() {
        return mine;
    }

    /** Whether it is on its way back, and almost there. */
    public boolean comesBack() {
        return state == State.RETURNS;
    }

    /** Whether it is in something. */
    public boolean holds() {
        return state == State.HOLDS;
    }

    /** The button is held: it pulls. */
    public void pulls(boolean is) {
        pulls = is;
    }

    /** They wrench it out, and it comes back along the line. */
    public void comes() {
        if (state != State.RETURNS) {
            if (in != null) {
                field.heard(Sound.DIG_LEAVES, x, y, z, 0.7f, 0.8f);
                field.strewn().drips(x, y, z, 0, 0.6f, 0, 6, 2);
            }
            state = State.RETURNS;
            in = null;
            thing = null;
        }
    }

    /** They let go of the line. */
    public void letGo() {
        lost = true;
    }

    /** Whom or what it holds on to, or null. */
    public Being in() {
        return in;
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        wasX = x;
        wasY = y;
        wasZ = z;
        reels = 0;
        if (lost || !by.there()) {
            falls();
            return false;
        }
        switch (state) {
            case FLIES -> {
                return flies(dt);
            }
            case HOLDS -> pulling(dt);
            case RETURNS -> {
                double[] h = by.hand();
                double dx = h[0] - x;
                double dy = h[1] - y;
                double dz = h[2] - z;
                double d = Math.max(1e-3, Math.sqrt(dx * dx + dy * dy + dz * dz));
                double go = Math.min(d, 26 * dt);
                x += dx / d * go;
                y += dy / d * go;
                z += dz / d * go;
                turns(new float[]{(float) (-dx / d), (float) (-dy / d), (float) (-dz / d)});
                if (d < 0.6) {
                    if (!by.gets(item)) {
                        field.drop(item, x, y, z, 0, 0.5, 0);
                    }
                    return false;
                }
            }
        }
        return true;
    }

    private void falls() {
        field.drop(item, x, y, z, 0, 0.4, 0);
    }

    private boolean flies(float dt) {
        vy -= FALLS * dt;
        double v = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double go = v * dt;
        float[] ray = {(float) (vx / v), (float) (vy / v), (float) (vz / v)};
        turns(ray);
        Field.Met steel = field.steel(x, y, z, ray, go, 0.05);
        if (steel != null && steel.who().self() != by.self()) {
            field.parried(by, steel, ray, false);
            field.heard(Sound.HELMET_RING, x, y, z, 0.8f, 1);
            comes();
            return true;
        }
        Field.Met on = field.touch(x, y, z, ray, go, Set.of(by.self()));
        if (on != null) {
            x += ray[0] * (on.far() + 0.12);
            y += ray[1] * (on.far() + 0.12);
            z += ray[2] * (on.far() + 0.12);
            Cut c = field.lands(by, new Field.Blow(Weapon.HARPOON, true, true, 0.8f, 1, true), on, x - ray[0], y - ray[1], z - ray[2],
                    ray, ray);
            if (c != null && (c.glanced || c.stopped)) {
                comes(); // off plates it slides
                return true;
            }
            in = on.who();
            high = y - in.y();
            aside = 0.15;
            state = State.HOLDS;
            field.heard(Sound.ARROW_STICKS, x, y, z, 0.9f, 0.7f);
            return true;
        }
        Loose l = field.lying(x + ray[0] * go, y + ray[1] * go, z + ray[2] * go, 0.45);
        if (l != null) {
            thing = l;
            state = State.HOLDS;
            field.heard(Sound.ARROW_STICKS, x, y, z, 0.6f, 1);
            return true;
        }
        double free = field.free(x, y, z, ray, go);
        if (free < go) {
            x += ray[0] * free;
            y += ray[1] * free;
            z += ray[2] * free;
            state = State.HOLDS;
            field.heard(Sound.ARROW_STICKS, x, y, z, 1, 0.7f);
            field.heard(Sound.CHISEL, x, y, z, 0.5f, 0.8f);
            return true;
        }
        x += ray[0] * go;
        y += ray[1] * go;
        z += ray[2] * go;
        double[] h = by.hand();
        if (Math.hypot(Math.hypot(x - h[0], y - h[1]), z - h[2]) > LONG) {
            comes(); // the line is out
        }
        return true;
    }

    private void pulling(float dt) {
        if (in != null) {
            x = in.x();
            y = in.y() + Math.min(high, in.tall());
            z = in.z();
        } else if (thing != null) {
            x = thing.x;
            y = thing.y + 0.1;
            z = thing.z;
        }
        double[] h = by.hand();
        double dx = h[0] - x;
        double dy = h[1] - y;
        double dz = h[2] - z;
        double d = Math.max(1e-3, Math.sqrt(dx * dx + dy * dy + dz * dz));
        if (in != null || thing != null) {
            turns(new float[]{(float) (-dx / d), (float) (-dy / d), (float) (-dz / d)});
        }
        boolean tight = d > LONG;
        // How far there is to go until they are at arm's length: from the one body to the other, not from the hand, which is ahead of them.
        double left = in == null ? d - (thing != null ? 0.8 : 1.5)
                : Math.hypot(Math.hypot(in.x() - by.x(), in.z() - by.z()), Math.max(0, Math.abs(in.y() - by.y()) - 1)) - 1.55 - in.wide();
        if (!pulls && !tight || left < 0) {
            if (thing != null && d < 1 && field.takes(thing)) {
                Item got = thing.item;
                thing = null;
                if (!by.gets(got)) {
                    field.drop(got, h[0], h[1], h[2], 0, 0.5, 0);
                }
                comes();
            }
            return;
        }
        if ((creaked -= dt) < 0) {
            creaked = 0.45;
            field.heard(Sound.BOW_DRAW, h[0], h[1], h[2], 0.45f, 0.7f);
        }
        // Both are pulled, each by what the other weighs.
        double mine = by.weight();
        double theirs = thing != null ? 0.03 : in == null ? 1e6 : Math.max(0.05, in.weight());
        double me = theirs / (mine + theirs);
        this.mine = me;
        double fast = tight && !pulls ? 4 : thing != null ? PULLS : Math.min(PULLS, 1.5 + 5 * left); // they don't run into each other
        double ux = dx / d;
        double uy = dy / d;
        double uz = dz / d;
        reels = fast;
        if (me > 0.04) {
            by.drawn(-ux * fast * me, -uy * fast * me + (uy < -0.2 ? 1.5 * me : 0), -uz * fast * me);
        }
        double them = (1 - me) * fast;
        if (thing != null) {
            thing.sticks = false;
            thing.wakes();
            thing.vx = (float) (ux * them);
            thing.vy = (float) (uy * them + 0.8);
            thing.vz = (float) (uz * them);
        } else if (in != null && them > 0.4) {
            in.drags(ux * them, uy > 0.25 || in.flies() ? uy * them + (in.flies() ? 0 : 2) : 0, uz * them);
        }
    }

    @Override
    public void ends() {
        falls();
    }

    @Override
    public List<Item> out() {
        return List.of(item);
    }

    private final Affine[] one = {new Affine()};
    private static final Dots ROPE = new Dots(0xb49a68, 0);

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        Things.Thing th = Things.of(item);
        float px = (float) (x - cx);
        float py = (float) (y - cy);
        float pz = (float) (z - cz);
        Shots.lie(one[0], th, px, py, pz, yaw, pitch, true);
        stage.add(th.figure(), th.figure().colours(), 0, one, 1, px, py, pz, 2);
        // The line: slack it hangs, and pulled it is straight.
        double[] h = by.hand();
        double back = (Math.max(th.y1() - th.y0(), th.z1() - th.z0()) - 1) * com.example.abyss.life.Puppet.UNIT;
        double bx = x - Math.cos(yaw) * Math.cos(pitch) * back;
        double by_ = y + Math.sin(pitch) * back;
        double bz = z - Math.sin(yaw) * Math.cos(pitch) * back;
        double d = Math.sqrt((bx - h[0]) * (bx - h[0]) + (by_ - h[1]) * (by_ - h[1]) + (bz - h[2]) * (bz - h[2]));
        double sag = pulls && state == State.HOLDS ? 0.01 * d : 0.09 * d;
        int many = Math.clamp((int) (d / 0.055), 6, 260);
        ROPE.begin(stage);
        for (int i = 0; i <= many; i++) {
            double k = i / (double) many;
            ROPE.dot(h[0] + (bx - h[0]) * k - cx, h[1] + (by_ - h[1]) * k - sag * 4 * k * (1 - k) - cy, h[2] + (bz - h[2]) * k - cz, 0.034f, (float) (k * 40));
        }
        if (reels > 0) {
            // What they have pulled in hangs down before them, and swings.
            for (int i = 1; i < 16; i++) {
                double k = i / 15.0;
                double swings = 0.05 * k * Math.sin(time * 9 - k * 3);
                ROPE.dot(h[0] - (bx - h[0]) / d * 0.16 * k + swings - cx, h[1] - 0.85 * k - cy, h[2] - (bz - h[2]) / d * 0.16 * k + swings - cz, 0.034f, (float) (k * 20));
            }
        }
        ROPE.end();
    }
}
