package com.example.abyss.mob;

/** One of the creatures, for whatever does something to it from outside: artifacts, above all. */
public final class Wild {

    private final Mob m;

    Wild(Mob m) {
        this.m = m;
    }

    /** Itself: the same as in {@link Pit.Met#what()}. */
    public Object self() {
        return m;
    }

    public double x() {
        return m.x;
    }

    public double y() {
        return m.y;
    }

    public double z() {
        return m.z;
    }

    public float tall() {
        return (float) m.tall();
    }

    public float wide() {
        return (float) m.wide();
    }

    /** Against a person's. */
    public float weight() {
        return (float) m.weight();
    }

    public boolean dead() {
        return m.dead;
    }

    public boolean flies() {
        return m.wings && !m.dead;
    }

    /** Which creature it is. */
    public String kind() {
        return m.home.kind().name();
    }

    /** Throws it, in blocks a second for something as heavy as a person, and dazes it for so long. */
    public void flings(float vx, float vy, float vz, float dazed) {
        float k = 1 / Math.max(0.6f, (float) Math.sqrt(m.weight()));
        if (m.wings && !m.dead) {
            m.awayX = vx * k;
            m.awayY = vy * k;
            m.awayZ = vz * k;
            return;
        }
        if (m.dead) {
            m.leap(vx * k, vy * k, vz * k);
            return;
        }
        m.dazes(dazed, vx, vy, vz);
    }

    /** Pulls it on, so fast: along the ground, or whichever way if it flies. */
    public void drags(float vx, float vy, float vz) {
        if (m.wings && !m.dead || vy > 3) {
            m.awayX = vx;
            m.awayY = vy;
            m.awayZ = vz;
        } else {
            double d = Math.hypot(vx, vz);
            if (d > 0.1) {
                m.drawn(vx, vz);
            }
        }
    }

    /** Holds it fast there, or lets it go with null. */
    public void nails(double[] at) {
        m.nailed = at;
        if (at != null) {
            m.shaken();
        }
    }

    /** It sees nothing but light for so long. */
    public void blinds(float seconds) {
        m.blind = Math.max(m.blind, seconds);
        if (!m.dead) {
            m.dazes(Math.min(seconds, 1.4f), 0, 0, 0);
        }
    }

    /** Whether it is out to hurt somebody. */
    public boolean means() {
        return !m.dead && m.hunts();
    }

    /** Nothing is left of it; what it had taken lies there, if {@code leaves}. */
    public void vanishes(boolean leaves) {
        m.vanishes(leaves);
    }

    public void dazes(float seconds) {
        m.dazes(seconds, 0, 0, 0);
    }
}
