package com.example.abyss.play;

import com.example.abyss.art.Being;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;

import java.util.ArrayList;
import java.util.List;

/**
 * Whoever has The Nail through them: a foot, a wing, a sleeve. Where it went in it stays, in the air as well, and they get no further from it than that part of them reaches,
 * until somebody pulls it out. When there is nobody left on it (carried off, gone, or the world was left) it falls down there, and is anybody's.
 */
final class Pins {

    /** How the nail's {@link Device} is told from one that holds a rock. */
    private static final double IN_SOMEBODY = 1;
    /** How far they can pull it to, on top of what they were away from it, in blocks. */
    private static final double GIVES = 0.1;
    /** Heavier than this nothing can be held: it is somebody who isn't to be moved. */
    private static final double MOST = 1e5;

    private static final class Pin {
        final Device nail;
        final Being who;
        final double[] at;
        double missed;
        double tugs = 1;

        Pin(Device nail, Being who, double[] at) {
            this.nail = nail;
            this.who = who;
            this.at = at;
        }
    }

    private final Play play;
    private final Ground ground;
    private final List<Pin> all = new ArrayList<>();
    private int ticks;

    Pins(Play play, Ground ground) {
        this.play = play;
        this.ground = ground;
    }

    /** A blow with it has landed. Whether it went in, and stays there. */
    boolean goesIn(Item nail, Cut c, Object on) {
        if (nail == null || nail.kind() != Kind.NAIL || c.glanced || c.stopped || !c.way.opens()) {
            return false;
        }
        Being b = ground.being(on);
        if (b.weight() > MOST) {
            return false;
        }
        double far = Math.hypot(b.x() - c.x, b.z() - c.z);
        if (b.flies() && !b.dead()) {
            far = Math.hypot(far, b.y() - c.y);
        }
        double[] at = {c.x, c.y, c.z, far + GIVES};
        Device d = new Device(nail.times(1), c.x, c.y, c.z, (float) Math.atan2(-c.lz, -c.lx), play.air.age(), IN_SOMEBODY);
        play.devices.add(d);
        all.add(new Pin(d, b, at));
        b.nails(at);
        play.heard(Sound.NAIL_HOLDS, c.x, c.y, c.z, 1, 1);
        play.learn(Kind.NAIL);
        return true;
    }

    /** Whether somebody is on that nail; if so they are free now. */
    boolean frees(Device d) {
        for (Pin p : all) {
            if (p.nail == d) {
                all.remove(p);
                p.who.nails(null);
                play.blade.strewn.drips(d.x, d.y, d.z, 0, 0.3f, 0, 5, 1.2f);
                return true;
            }
        }
        return false;
    }

    /** Whether it holds whoever that is. */
    boolean holds(Object self) {
        return all.stream().anyMatch(p -> p.who.self() == self);
    }

    void tick(float dt) {
        ticks++;
        for (int i = all.size() - 1; i >= 0; i--) {
            Pin p = all.get(i);
            Device d = p.nail;
            if (!play.devices.contains(d)) {
                all.remove(i);
                p.who.nails(null);
                continue;
            }
            if ((ticks + i) % 6 == 0) {
                boolean there = false;
                for (Being b : ground.near(d.x, d.y, d.z, p.at[3] + 2.5)) {
                    there |= b.self() == p.who.self();
                }
                p.missed = there ? 0 : p.missed + 6 * dt;
                if (there) {
                    p.who.nails(p.at); // somebody who was startled out of what they did has forgotten it
                }
            }
            if (p.missed > 0.7) {
                all.remove(i);
                p.who.nails(null);
                falls(d);
                continue;
            }
            p.tugs -= dt;
            if (p.tugs <= 0 && !p.who.dead()) {
                p.tugs = 1.4 + 2.2 * Math.random();
                play.heard(Sound.NAIL_HOLDS, d.x, d.y, d.z, 0.22f, 1.5f);
                play.blade.strewn.drips(d.x, d.y, d.z, 0, 0.2f, 0, 2, 0.8f);
            }
        }
        if (ticks % 30 == 1) {
            // Whoever was on it when the world was left isn't any more.
            for (Device d : List.copyOf(play.devices)) {
                if (d.kind() == Kind.NAIL && d.extent == IN_SOMEBODY && all.stream().noneMatch(p -> p.nail == d)) {
                    falls(d);
                }
            }
        }
    }

    private void falls(Device d) {
        play.devices.remove(d);
        play.lying.drop(d.item, d.x, d.y, d.z, d.yaw, 0, 0, 0, play.air.age());
    }
}
