package com.example.abyss.life;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

import java.util.ArrayList;
import java.util.List;

/**
 * What flies because somebody shot or threw it, whoever it was: it goes in an arc, point first or over and over, and what is in its way is asked at every step
 * ({@link Way}). A blow it lands is a {@link Cut} like any other.
 */
public final class Shots {

    /** Blocks a second for an arrow from a bow that was drawn all the way. */
    public static final float BOW = 38;
    private static final double FALLS = 9.8;

    /** One thing in the air. Its place is that of its point, or of its middle if it turns over. */
    public static final class Shot {
        public final Item item;
        /** Who shot it, of the people; null for the player. */
        public final Person by;
        public double x;
        public double y;
        public double z;
        public double vx;
        public double vy;
        public double vz;
        /** How much there is behind it, 1 for all; and what it would take off somebody of the town, if whoever shot it says so. */
        public float force = 1;
        public float harm;
        /** Seconds it is on its way; and how far it has turned over, radians. */
        float age;
        float turned;
        /** Whom it met already, or null. */
        public Object met;
        /** What is tied to it, or null, and how much sooner it falls for that. */
        public Item tied;
        public float heavy;
        double wasX;
        double wasY;
        double wasZ;

        Shot(Item item, Person by, double x, double y, double z, double vx, double vy, double vz) {
            this.item = item;
            this.by = by;
            this.x = wasX = x;
            this.y = wasY = y;
            this.z = wasZ = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
        }

        public Kind kind() {
            return item.kind();
        }

        public boolean straight() {
            return Weapon.of(kind()).flies == Weapon.Flies.STRAIGHT;
        }

        public double speed() {
            return Math.sqrt(vx * vx + vy * vy + vz * vz);
        }

        /** It goes on another way: thrown back by something, with so much of its speed. */
        public void glances(double left) {
            vx *= -left;
            vz *= -left;
            vy = 1.5 + Math.abs(vy) * left;
            force = 0;
        }
    }

    /** How hard a wind blows somewhere, 0 to 1. */
    public interface Wind {
        double at(double x, double y, double z);
    }

    /** A wind takes along what flies, that way and so fast. */
    public void blown(Wind wind, float[] ray, float fast) {
        for (Shot s : all) {
            double k = Math.min(1, wind.at(s.x, s.y, s.z) * 0.5);
            if (k > 0) {
                s.vx += (ray[0] * fast - s.vx) * k;
                s.vy += (ray[1] * fast + 2 - s.vy) * k;
                s.vz += (ray[2] * fast - s.vz) * k;
                s.met = null; // it may well go back to whoever shot it
            }
        }
    }

    /** What may be in the way. */
    public interface Way {
        /** How far it is along a line of length one to the first wall or door: {@code far} or more for none. */
        double free(double x, double y, double z, double dx, double dy, double dz, double far);

        /** Whether it met somebody or something there, and its flight is over or goes on otherwise: true if there is nothing left to fly. */
        boolean meets(Shot s, float dx, float dy, float dz, double far);

        /** Whether it is under water there: it comes to nothing in a few steps. */
        default boolean wet(double x, double y, double z) {
            return false;
        }

        /** It came to a wall or the ground, there. */
        void lands(Shot s, double x, double y, double z);
    }

    private final List<Shot> all = new ArrayList<>();

    public Shot shoot(Item item, Person by, double x, double y, double z, double vx, double vy, double vz) {
        Shot s = new Shot(item, by, x, y, z, vx, vy, vz);
        all.add(s);
        return s;
    }

    public List<Shot> all() {
        return all;
    }

    /** How fast time goes by where one is. */
    public Pace pace = Pace.EVEN;

    public void tick(double time, Way way) {
        for (int i = all.size() - 1; i >= 0; i--) {
            Shot s = all.get(i);
            double dt = time * pace.at(s, s.x, s.y, s.z, s.speed());
            s.age += (float) dt;
            s.wasX = s.x;
            s.wasY = s.y;
            s.wasZ = s.z;
            s.vy -= FALLS * (1 + s.heavy) * dt;
            if (way.wet(s.x, s.y, s.z)) {
                double k = Math.exp(-7 * dt);
                s.vx *= k;
                s.vy *= k;
                s.vz *= k;
            }
            double v = Math.max(1e-6, s.speed());
            double far = v * dt;
            float dx = (float) (s.vx / v);
            float dy = (float) (s.vy / v);
            float dz = (float) (s.vz / v);
            double free = way.free(s.x, s.y, s.z, dx, dy, dz, far);
            if (s.force > 0 && way.meets(s, dx, dy, dz, Math.min(far, free))) {
                all.remove(s);
                continue;
            }
            if (s.vx * dx + s.vy * dy + s.vz * dz < 0) {
                continue; // thrown back
            }
            if (free < far) {
                way.lands(s, s.x + dx * free, s.y + dy * free, s.z + dz * free);
                all.remove(s);
                continue;
            }
            s.x += dx * far;
            s.y += dy * far;
            s.z += dz * far;
            s.turned += (float) dt * 13;
            if (s.age > 9) {
                all.remove(s);
            }
        }
    }

    private static final Affine[] ONE = {new Affine()};

    /** Shows them, between the last tick and this one. */
    public void show(Stage stage, double cx, double cy, double cz, float alpha) {
        for (Shot s : all) {
            float x = (float) (s.wasX + (s.x - s.wasX) * alpha - cx);
            float y = (float) (s.wasY + (s.y - s.wasY) * alpha - cy);
            float z = (float) (s.wasZ + (s.z - s.wasZ) * alpha - cz);
            Things.Thing t = Things.of(s.item);
            float yaw = (float) Math.atan2(s.vz, s.vx);
            float pitch = (float) -Math.atan2(s.vy, Math.hypot(s.vx, s.vz));
            lie(ONE[0], t, x, y, z, yaw, s.straight() ? pitch : pitch + s.turned, s.straight());
            stage.add(t.figure(), t.figure().colours(), 0, ONE, 1, x, y, z, 2);
            if (s.tied != null) {
                ONE[0].stand(x, y, z, yaw, Look.UNIT).pitch(pitch);
                Wield.tied(stage, ONE[0], s.tied.kind(), 1, x, y, z);
            }
        }
    }

    /** Lays a thing in the air or in what it stuck in: its long way along {@code yaw} and {@code pitch} (down is positive); by its point, or by its middle. */
    public static void lie(Affine a, Things.Thing t, float x, float y, float z, float yaw, float pitch, boolean point) {
        boolean up = t.y1() - t.y0() > t.z1() - t.z0();
        float[] p = t.figure().pivot(0);
        a.stand(x, y, z, yaw, Look.UNIT).pitch(pitch);
        if (up) {
            a.pitch((float) Math.PI / 2);
            a.move(0, p[1] - (point ? t.y1() : (t.y0() + t.y1()) / 2), 0);
        } else {
            a.move(0, 0, p[2] - (point ? t.z1() : (t.z0() + t.z1()) / 2));
        }
    }

    /** Lays a thing flat in the air by its middle, turned so far about it, and tipped over to one side seen along {@code yaw}. */
    public static void flat(Affine a, Things.Thing t, float x, float y, float z, float yaw, float turned, float tips) {
        float[] p = t.figure().pivot(0);
        float up = t.y1() - t.y0();
        float deep = t.z1() - t.z0();
        float wide = t.x1() - t.x0();
        a.stand(x, y, z, yaw, Look.UNIT).roll(tips);
        a.turn(turned);
        // Its thinnest side is up.
        if (up > wide && deep >= wide) {
            a.roll((float) Math.PI / 2);
        } else if (up > deep && wide >= deep) {
            a.pitch((float) Math.PI / 2);
        }
        a.move(p[0] - (t.x0() + t.x1()) / 2, p[1] - (t.y0() + t.y1()) / 2, p[2] - (t.z0() + t.z1()) / 2);
    }
}
