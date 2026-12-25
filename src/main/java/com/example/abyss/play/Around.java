package com.example.abyss.play;

import com.example.abyss.art.Being;
import com.example.abyss.art.Going;
import com.example.abyss.entity.Gifts;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Shots;
import com.example.abyss.light.Lights;
import com.example.abyss.world.air.Day;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** What the first artifacts do to whoever and whatever is there: The Nail holds them ({@link Pins}), an arrow takes things along ({@link Tied}), water that falls up takes them up, and noon in a bottle blinds them. */
public final class Around implements Going {

    /** How fast water that falls up carries what stands in it, in blocks a second, and how heavy a thing it lifts at all, in people. */
    private static final double RISES = 6.5;
    private static final double LIFTS = 5;
    /** From how near noon blinds whoever looks into it, for how long, and how dark it has to be where they are. */
    private static final double DAZZLES = 18;
    private static final double BLINDS = 4;
    private static final double DARK = 0.45;

    private final Play play;
    private final Ground ground;
    final Pins pins;
    public final Tied tied;
    /** Until when whoever was blinded sees nothing. */
    private final Map<Object, Double> blind = new IdentityHashMap<>();
    private double t;
    private double looks;

    Around(Play play, Ground ground) {
        this.play = play;
        this.ground = ground;
        pins = new Pins(play, ground);
        tied = new Tied(play);
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        pins.tick(dt);
        tied.tick(dt);
        for (Device d : play.devices) {
            if (d.kind() == Kind.UPWARD_BUCKET) {
                rises(d, dt);
            }
        }
        if (play.player.gifts.way == Gifts.Way.HELD) {
            play.learn(Kind.BREATH_ANCHOR);
        }
        looks -= dt;
        if (play.glow.noon.on && looks <= 0) {
            looks = 0.2;
            dazzles();
        } else if (!play.glow.noon.on) {
            blind.clear();
        }
        return true;
    }

    @Override
    public void lights(Lights to) {
        tied.lights(to);
    }

    // ------------------------------------------------------------------ water that falls up

    /** They take its bucket from far over it: it comes up to them on the last of its water. */
    void draws(Device d) {
        play.heard(com.example.abyss.sound.Sound.BUCKET_POURED, d.x, d.y, d.z, 1, 1.3f);
        play.arts.art.add(new com.example.abyss.art.Jet.Comes(ground, ground.me, d.item, d.x, d.y, d.z, d.yaw));
    }

    @Override
    public void show(com.example.abyss.life.Stage stage, double cx, double cy, double cz, double time) {
        for (Device d : play.devices) {
            if (d.kind() == Kind.UPWARD_BUCKET && Math.hypot(d.x - cx, d.z - cz) < 60) {
                com.example.abyss.art.Jet.show(stage, d.x - cx, d.y - cy, d.z - cz, d.extent - d.y, time);
            }
        }
    }

    private static boolean in(Device d, double x, double y, double z, double wide) {
        return Math.hypot(x - d.x, z - d.z) < Play.COLUMN_WIDE + wide * 0.5 && y > d.y - 0.6 && y < d.extent;
    }

    private void rises(Device d, float dt) {
        double tall = d.extent - d.y;
        for (Being b : ground.near(d.x, d.y + tall / 2, d.z, tall / 2 + 2)) {
            if (b == ground.me || b.weight() > LIFTS || pins.holds(b.self()) || !in(d, b.x(), b.y() + 0.3, b.z(), b.wide())) {
                continue; // they themselves swim in it
            }
            double k = b.flies() ? 1 : Math.sqrt(Math.max(1, b.weight()));
            if (b.y() < d.extent - Math.min(1.5, tall / 2)) {
                // To the middle of it, and up.
                b.flings((d.x - b.x()) * 1.5, RISES * k, (d.z - b.z()) * 1.5, 0.3);
            } else {
                // Out over the top, to one side, and that is a long way down.
                double a = (System.identityHashCode(b.self()) & 63) * 0.0982;
                b.flings(Math.cos(a) * 3.4 * k, 3 * k, Math.sin(a) * 3.4 * k, 0.6);
            }
        }
        for (Loose l : play.lying.all()) {
            if (!in(d, l.x, l.y, l.z, 0) || l.item.kind() == Kind.UPWARD_BUCKET) {
                continue;
            }
            l.wakes();
            boolean top = l.y > d.extent - 0.8;
            double a = l.hashCode() * 0.7;
            l.vy = (float) Math.min(RISES, l.vy + (30 + 26) * dt);
            l.vx = (float) (top ? Math.cos(a) * 1.6 : l.vx * 0.9 + (d.x - l.x) * 0.3);
            l.vz = (float) (top ? Math.sin(a) * 1.6 : l.vz * 0.9 + (d.z - l.z) * 0.3);
        }
        for (Shots.Shot s : play.aiming.shots.all()) {
            if (in(d, s.x, s.y, s.z, 0)) {
                s.vy += 70 * dt;
            }
        }
    }

    // ------------------------------------------------------------------ noon in the dark

    /** Whoever is used to the dark, or looks into it, sees nothing but light. */
    private void dazzles() {
        double x = play.player.x;
        double y = play.player.y + 2;
        double z = play.player.z;
        float day = Day.light(play.air.now());
        for (Being b : ground.near(x, y, z, DAZZLES)) {
            double by = b.y() + b.tall() * 0.85;
            if (b == ground.me || b.dead() || blind.getOrDefault(b.self(), -1.0) > t || day * com.example.abyss.life.Life.open(play.world, b.x(), by, b.z()) > DARK) {
                continue;
            }
            double dx = x - b.x();
            double dy = y - by;
            double dz = z - b.z();
            double d = Math.max(0.1, Math.sqrt(dx * dx + dy * dy + dz * dz));
            if (b.self() instanceof com.example.abyss.life.Person p && (Math.cos(p.yaw()) * dx + Math.sin(p.yaw()) * dz) / d < 0.25) {
                continue; // it is behind them
            }
            if (ground.free(b.x(), by, b.z(), new float[]{(float) (dx / d), (float) (dy / d), (float) (dz / d)}, d) < d - 0.4) {
                continue;
            }
            b.blinds(BLINDS);
            blind.put(b.self(), t + BLINDS + 1.5);
        }
    }

    // ------------------------------------------------------------------ for saving

    @Override
    public List<Item> out() {
        List<Item> all = new java.util.ArrayList<>();
        for (Shots.Shot s : play.aiming.shots.all()) {
            if (s.tied != null) {
                all.add(s.tied);
            }
        }
        return all;
    }
}
