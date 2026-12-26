package com.example.abyss.play;

import com.example.abyss.life.Cut;
import com.example.abyss.life.Hit;
import com.example.abyss.life.Person;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Visitor;
import com.example.abyss.life.Weapon;
import com.example.abyss.mob.Pit;
import com.example.abyss.mob.Quarry;
import com.example.abyss.mob.Wild;

import java.util.List;

/**
 * Whoever a delver fights that isn't the player: something that lives below, or another delver. To those who fight it is a {@link Visitor} like the player, so they step,
 * strike, ward and roll as they do against the player, and what lands is a cut like any other.
 */
abstract class Foe implements Visitor {

    /** How far a blow is followed until it meets something, in blocks. */
    private static final float REACH = 5;

    final Play play;

    private Foe(Play play) {
        this.play = play;
    }

    /** Itself: a {@link Person} or a creature. */
    abstract Object self();

    /** Whether they are on their way out of it. */
    final boolean goes() {
        return self() instanceof Person p && play.others.near.stream().anyMatch(o -> o.self.person() == p && o.runs());
    }

    /** As an artifact finds them. */
    final com.example.abyss.art.Being being() {
        return self() instanceof Person p ? play.arts.ground.person(p) : play.arts.ground.beast(Pit.wild(self()));
    }

    /** The blow meets them there. Whether their hide threw it back. */
    abstract boolean lands(Hit h, double x, double y, double z, float[] ray, float[] moves, boolean stab);

    @Override
    public final boolean hurt(Hit h) {
        Person p = h.by();
        double y = p.y() + 1.36;
        // At the middle of them, or wherever else there is something of them in the way.
        for (double up : new double[]{0.6, 0.35, 0.85}) {
            float[] ray = {(float) (x() - p.x()), (float) (y() + height() * up - y), (float) (z() - p.z())};
            float n = (float) Math.max(1e-3, Math.sqrt(ray[0] * ray[0] + ray[1] * ray[1] + ray[2] * ray[2]));
            for (int i = 0; i < 3; i++) {
                ray[i] /= n;
            }
            boolean stab = h.way() == Weapon.of(h.with()).way(true) && h.way() != Weapon.of(h.with()).way(false);
            Boolean back = meets(h, p.x(), y, p.z(), ray, stab);
            if (back != null) {
                return back;
            }
        }
        return false;
    }

    private Boolean meets(Hit h, double x, double y, double z, float[] ray, boolean stab) {
        if (!touches(x, y, z, ray)) {
            return null;
        }
        float[] across = {-ray[2], 0, ray[0]};
        return lands(h, x, y, z, ray, stab ? ray : across, stab);
    }

    abstract boolean touches(double x, double y, double z, float[] ray);

    final Cut cut(Hit h, Touch.Spot at, double x, double y, double z, float[] ray, float[] moves, boolean stab) {
        return new Cut(h.with(), h.heavy(), stab, 0.9f, moves, ray, x + ray[0] * at.far(), y + ray[1] * at.far(), z + ray[2] * at.far(), at, play.blade.strewn);
    }

    @Override
    public boolean hidden() {
        return false;
    }

    @Override
    public boolean quiet() {
        return false;
    }

    @Override
    public void caught(Person by) {
    }

    // ------------------------------------------------------------------ something that lives below

    /**
     * @param by   who fights it: it is as near to them as its nearest side
     * @param hunt as what it knows them, so that it turns on whoever cut it
     */
    static Foe beast(Play play, Wild m, Person by, Quarry hunt) {
        return new Foe(play) {
            private Pit.Met met;

            @Override
            Object self() {
                return m.self();
            }

            @Override
            public String id() {
                return "beast";
            }

            @Override
            public boolean beast() {
                return true;
            }

            private double nearer() {
                double d = Math.max(0.1, Math.hypot(m.x() - by.x(), m.z() - by.z()));
                return Math.min(d * 0.8, Math.max(0, m.wide() - 0.35)) / d;
            }

            @Override
            public double x() {
                return m.x() - (m.x() - by.x()) * nearer();
            }

            @Override
            public double y() {
                return m.y();
            }

            @Override
            public double z() {
                return m.z() - (m.z() - by.z()) * nearer();
            }

            @Override
            public double height() {
                return Math.max(0.4, m.tall());
            }

            @Override
            public double yaw() {
                return Math.atan2(by.z() - m.z(), by.x() - m.x()); // it has its eyes on them
            }

            @Override
            public float might() {
                return m.weight() * 6;
            }

            @Override
            public float steps() {
                return 7 + 2 * Math.min(6, m.weight());
            }

            @Override
            public boolean armed() {
                return m.means();
            }

            @Override
            public boolean strikes() {
                return m.means() && Math.hypot(m.x() - by.x(), m.z() - by.z()) < m.wide() + 2.6;
            }

            @Override
            public boolean down() {
                return m.dead();
            }

            @Override
            boolean touches(double x, double y, double z, float[] ray) {
                met = play.prey == null ? null : play.prey.pit.touch(x, y, z, ray[0], ray[1], ray[2], REACH, List.of());
                return met != null;
            }

            @Override
            boolean lands(Hit h, double x, double y, double z, float[] ray, float[] moves, boolean stab) {
                Cut c = cut(h, met.spot(), x, y, z, ray, moves, stab);
                play.prey.pit.cut(met, c, hunt);
                return c.glanced || c.stopped;
            }
        };
    }

    // ------------------------------------------------------------------ another delver

    /**
     * @param them whom somebody fights
     * @param by   what whoever fights them is to them, so that they know whom to turn on
     */
    static Foe person(Play play, Person them, java.util.function.Supplier<Visitor> by) {
        return new Foe(play) {
            private Touch.Spot met;

            @Override
            Object self() {
                return them;
            }

            @Override
            public String id() {
                return them.id();
            }

            @Override
            public double x() {
                return them.x();
            }

            @Override
            public double y() {
                return them.y();
            }

            @Override
            public double z() {
                return them.z();
            }

            @Override
            public double yaw() {
                return them.yaw();
            }

            @Override
            public float might() {
                return 12 + 14 * Math.max(0, them.delver());
            }

            @Override
            public boolean armed() {
                return them.weapon() != null;
            }

            @Override
            public double[] steel() {
                return play.town.folk.steel(them);
            }

            @Override
            public boolean wards() {
                return play.town.folk.wards(them);
            }

            @Override
            public void stopped(double x, double y, double z, boolean heavy, Person by) {
                double n = Math.max(0.1, Math.hypot(them.x() - by.x(), them.z() - by.z()));
                play.town.folk.parried(null, them, (float) ((them.x() - by.x()) / n), (float) ((them.z() - by.z()) / n), heavy);
                play.blade.strewn.sparks(x, y, z, 0, 0.2f, 0, 4);
            }

            @Override
            public void shoved(double dx, double dz, float how, Person who) {
                play.town.folk.shoves(by.get(), them, (float) dx, (float) dz, how);
            }

            @Override
            public boolean down() {
                return them.dead() || them.out() || them.yields();
            }

            @Override
            boolean touches(double x, double y, double z, float[] ray) {
                met = play.town.folk.touch(them, x, y, z, ray[0], ray[1], ray[2], REACH);
                return met != null;
            }

            @Override
            boolean lands(Hit h, double x, double y, double z, float[] ray, float[] moves, boolean stab) {
                Cut c = cut(h, met, x, y, z, ray, moves, stab);
                play.town.folk.cut(by.get(), them, c);
                return c.glanced || c.stopped;
            }
        };
    }
}
