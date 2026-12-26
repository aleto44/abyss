package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.water.OceaniaSea;
import com.example.abyss.world.water.Rafts;
import java.util.ArrayList;
import java.util.List;

/**
 * A logback: a turtle twenty blocks long among the logs that drift there, with a few of them grown onto its shell. It is asleep, mostly, and paddles against the
 * current in its sleep. But it feels an eruption in its shell long before anybody hears one: half a minute ahead it wakes, looks round, and goes down, and comes up
 * again when the sea is quiet. Whoever sits on it has that long to be somewhere else.
 */
final class Logback extends Swimmer {

    enum Does {SLEEPS, WAKES, DIVES, UNDER, RISES}

    private static final Anatomy BODY = SeaBodies.logback();
    static final Attack FLIPPER = new Attack("flipper", Cut.Way.BLUNT, false, SeaBodies.FLIPPER, 0.3f, false, 5, Attack.Stopped.SLOWED, false, "It only wanted to turn over.");
    /** Seconds before an eruption: it wakes, and it goes. */
    static final float WAKES = 34;
    static final float DIVES = 24;
    /** Seconds after one begins until it comes up, and how far down it goes. */
    private static final float QUIET = 66;
    private static final float DOWN = 60;

    Does does = Does.SLEEPS;
    float deep;
    private float left;
    private float head;
    private float beat;
    private float hidden;
    private float slaps;

    Logback(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 8f);
    }

    @Override
    boolean place() {
        dry = !atSea();
        x = home.x();
        z = home.z();
        if (!dry) {
            // Not where a log lies already.
            Rafts rafts = new Rafts(pit.dens.seed);
            List<Rafts.Log> logs = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                double a = i * 2.4;
                double px = home.x() + Math.cos(a) * i * 2;
                double pz = home.z() + Math.sin(a) * i * 2;
                logs.clear();
                rafts.near((float) px, (float) pz, pit.keeper.seconds(), 60, logs);
                if (logs.stream().map(l -> rafts.now(l, pit.keeper.seconds())).noneMatch(l -> beside(l, px, pz) < l.beam() + 11)) {
                    x = px;
                    z = pz;
                    break;
                }
            }
        }
        yaw = home.along();
        sinks(0);
        wasX = x;
        wasY = y;
        wasZ = z;
        wasYaw = yaw;
        // Asked while one is about to come, or just over: it is down already.
        float until = Breath.untilEruption(pit.keeper.seconds());
        if (!dry && (until < 6 || Breath.PERIOD - until < QUIET)) {
            does = Does.UNDER;
            deep = DOWN;
            sinks(0);
            wasY = y;
        }
        return true;
    }

    /** How far from a log's middle line that is. */
    private static double beside(Rafts.Log log, double px, double pz) {
        double t = Math.clamp((px - log.x()) * log.dirX() + (pz - log.z()) * log.dirZ(), -log.looks().reach, log.looks().reach);
        return Math.hypot(log.x() + t * log.dirX() - px, log.z() + t * log.dirZ() - pz);
    }

    private void sinks(float dt) {
        y = sea(x, z) - SeaBodies.LOG_WATER * scale - deep;
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        head = 0.35f; // far off it only looks up
        if (d < 45) {
            hidden = Math.max(hidden, 60);
        }
    }

    @Override
    void minds() {
        if (giant()) {
            hidden = Math.max(hidden, 12);
        }
    }

    @Override
    void lives(float dt) {
        left -= dt;
        hidden -= dt;
        slaps -= dt;
        float until = dry ? 200 : Breath.untilEruption(pit.keeper.seconds());
        float since = Breath.PERIOD - until;
        double ox = x;
        double oz = z;
        float wants = 0;
        float fast = 0.5f;
        switch (does) {
            case SLEEPS -> {
                wants = -0.35f;
                if (until < WAKES || hidden > 0) {
                    does = Does.WAKES;
                    left = 9;
                    pit.sound(Sound.LOGBACK_GROANS, this, 1, 0.9f + random.nextFloat() * 0.2f);
                    pit.cry(this, 60);
                } else if (left <= 0) {
                    left = 70 + random.nextFloat() * 120; // now and then it opens an eye, and bites off some weed
                    head = 0.3f;
                }
            }
            case WAKES -> {
                wants = 0.35f;
                if (until < DIVES || hidden > 0) {
                    does = Does.DIVES;
                    shows(60);
                } else if (until > WAKES + 5) {
                    does = Does.SLEEPS;
                }
            }
            case DIVES -> {
                wants = -0.5f;
                fast = 2.2f;
                // Slowly at first: its shell is awash for a good while before it is gone.
                float was = deep;
                deep = Math.min(DOWN, deep + dt * Math.min(5, 0.35f + deep * 0.5f));
                if (was < 4 && random.nextFloat() < dt * 14) {
                    double a = random.nextDouble() * 6.28;
                    splash(x + Math.cos(a) * 8, z + Math.sin(a) * 8, 4, 2.4f);
                }
                if (deep >= DOWN) {
                    does = Does.UNDER;
                }
            }
            case UNDER -> {
                fast = 1;
                if (hidden <= 0 && since > QUIET && until > WAKES + 20) {
                    does = Does.RISES;
                }
            }
            case RISES -> {
                fast = 1;
                deep = Math.max(0, deep - dt * Math.min(2.2f, 0.4f + deep * 0.4f));
                if (deep <= 0) {
                    does = Does.SLEEPS;
                    left = 30;
                    splash(x, z, 40, 4);
                }
            }
        }
        head += (wants - head) * Math.min(1, dt * 1.5f);
        beat += dt * (0.5f + fast * 0.7f);
        // Against the current, and so nearly nowhere.
        if (!dry) {
            float[] c = new float[2];
            OceaniaSea.current((float) x, (float) z, pit.keeper.seconds(), c);
            double bx = -c[0] * 0.25 + (home.x() - x) * 0.012;
            double bz = -c[1] * 0.25 + (home.z() - z) * 0.012;
            double to = Math.atan2(bz, bx);
            yaw += Math.clamp(Math.IEEEremainder(to - yaw, 2 * Math.PI), -dt * 0.05, dt * 0.05);
            double b = Math.min(0.6, Math.hypot(bx, bz));
            x += Math.cos(yaw) * b * dt;
            z += Math.sin(yaw) * b * dt;
        }
        sinks(dt);
        vx = (float) ((x - ox) / dt);
        vz = (float) ((z - oz) / dt);
        vy = 0;
        for (Quarry q : pit.quarries) {
            if (!q.there()) {
                continue;
            }
            double d = Math.hypot(q.x() - x, q.z() - z);
            if (d < 40 && Math.abs(q.y() - y) < 30) {
                q.meets(creature(), false);
            }
            // Beside it as it goes down, its flippers do what flippers do.
            if (does == Does.DIVES && deep < 6 && slaps <= 0 && d > 5 && d < 11.5 * size && Math.abs(q.y() - y) < 1.6) {
                slaps = 2;
                pit.hit(this, q, FLIPPER);
            }
        }
    }

    @Override
    double back(double left, double ahead) {
        return SeaBodies.shell((float) (left / scale), (float) (ahead / scale)) * scale;
    }

    @Override
    boolean carries() {
        return !dead;
    }

    @Override
    double belly() {
        return 0;
    }

    /** A blow on that shell means that somebody is up there, and it is better off below. */
    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        hidden = 90;
    }

    @Override
    void pushed(double dx, double dz, float how) {
    }

    @Override
    Creature creature() {
        return Creature.LOGBACK;
    }

    @Override
    float sight() {
        return 0;
    }

    @Override
    float ears() {
        return 0;
    }

    @Override
    float tough() {
        return 900;
    }

    @Override
    float weight() {
        return 300;
    }

    @Override
    float wide() {
        return 5;
    }

    @Override
    float tall() {
        return 5;
    }

    @Override
    float reach() {
        return 14;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    Sound voice() {
        return Sound.LOGBACK_GROANS;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.HIDE2, Inks.FUR_B, Inks.MOSS_A};
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = afloat(cx, cy, cz, alpha);
        if (dead) {
            b.roll(2.6f); // on its back
        } else {
            b.move(0, 14, 0).pitch(0.018f * (float) Math.sin(t * 0.5) - (does == Does.DIVES ? 0.16f * Math.min(1, deep / 4) : does == Does.RISES ? -0.1f * Math.min(1, deep / 8) : 0)).roll(0.02f * (float) Math.sin(t * 0.37 + 1));
        }
        rig.joint(SeaBodies.LOG_HEAD).pitch(head + 0.04f * (float) Math.sin(t * 0.6)).turn(does == Does.WAKES ? 0.6f * (float) Math.sin(t * 0.9) : 0.1f * (float) Math.sin(t * 0.21));
        for (int k = 0; k < 4; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            float w = (float) Math.sin(beat * 1.4 + (k < 2 ? 0 : 2.4) + (s > 0 ? 0 : 0.5));
            rig.joint(SeaBodies.FLIPPER + k).roll(s * (0.12f + 0.24f * w)).turn(0.22f * (float) Math.cos(beat * 1.4 + k));
        }
        rig.joint(SeaBodies.LOG_TAIL).turn(0.2f * (float) Math.sin(t * 0.5));
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(FLIPPER);
    }
}
