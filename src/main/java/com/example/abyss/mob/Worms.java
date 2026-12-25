package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Footing;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Breath;
import java.util.List;

/**
 * Vent worms: white tubes with a red plume in each, in a ring round a small vent of the Boiler's floor, that blows whenever it is full. They feel that coming in the
 * rock and pull in, and so they are the only clock there is down there. They pull in just as well when something heavy walks by, or bangs: then the vent does nothing.
 */
final class Worms extends Deep {

    private static final Anatomy BODY = BoilerBodies.ventworms();
    static final Attack SCALDS = new Attack("steam", Cut.Way.BLUNT, false, BoilerBodies.MOUND, 0.5f, true, 5, Attack.Stopped.SLOWED, true, "The plumes were in.");
    /** Seconds before it blows in which they are in already, and how long it blows. */
    static final float AHEAD = 4;
    static final float BLOWS = 5;

    private final float every;
    private final float begins;
    private final float[] in = new float[BoilerBodies.RINGS];
    private final float[] wasIn = new float[BoilerBodies.RINGS];
    private float fear;
    private boolean blew;
    private float scalds;
    /** How much of it has been eaten off, ring by ring; it grows again. */
    final float[] bitten = new float[BoilerBodies.RINGS];

    Worms(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 16f);
        every = 34 + 34 * (float) home.dice(3);
        begins = 90 * (float) home.dice(4);
    }

    @Override
    boolean place() {
        for (int i = 0; i < 60; i++) {
            double a = home.along() + i * 2.4;
            double r = i * 0.25;
            if (stands(home.x() + Math.cos(a) * r, home.z() + Math.sin(a) * r)) {
                return true;
            }
        }
        return pit.pictured() && put(home.x(), home.y(), home.z());
    }

    private boolean put(double px, double g, double pz) {
        x = wasX = px;
        y = wasY = g - 0.1;
        z = wasZ = pz;
        yaw = wasYaw = home.along();
        return true;
    }

    /** Not half in a lump of rock, not on an edge, and not in what melted it. */
    private boolean stands(double px, double pz) {
        double g = Footing.ground(pit.world, px, home.y() + 1, pz, 6, 12);
        if (Double.isNaN(g) || block(px, g - 0.5, pz) == com.example.abyss.world.voxel.VoxelType.LAVA.id()) {
            return false;
        }
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            double at = Footing.ground(pit.world, px + Math.cos(a) * 2.4, g + 1, pz + Math.sin(a) * 2.4, 2, 3);
            if (Double.isNaN(at) || Math.abs(at - g) > 1.6) {
                return pit.pictured() && put(px, g, pz);
            }
        }
        return put(px, g, pz);
    }

    /** Seconds until it blows next; 0 or less while it does, down to how long it does. */
    float until() {
        double s = (pit.age + begins) % every;
        float own = (float) (s < BLOWS ? -s : every - s);
        // And all of them do when everything does.
        float next = Breath.untilEruption(pit.keeper.seconds());
        float since = Breath.PERIOD - next;
        if (since < 14 && pit.keeper.seconds() > 14) {
            return Math.min(own, -0.01f);
        }
        return own <= 0 ? own : Math.min(own, next);
    }

    boolean blows() {
        return !dead && until() <= 0;
    }

    /** Whether the plumes are out. */
    boolean out() {
        return in[0] < 0.5f;
    }

    @Override
    void minds() {
        Pit.Heard h = pit.din(this, 1, 13);
        if (h != null && h.at() > pit.age - 0.7 && far(h.x() - x, h.y() - y, h.z() - z) < Math.min(44, h.carries())) {
            fear = Math.max(fear, 7 + random.nextFloat() * 2);
        }
        for (Mob m : pit.near(this, 9)) {
            if (!m.dead && Web.eats(m.creature(), creature()) && Math.hypot(m.vx, m.vz) > 0.25) {
                fear = Math.max(fear, 2.5f);
            }
        }
        for (Quarry q : pit.quarries) {
            if (q.there() && away(q) < 24) {
                q.meets(creature(), false);
            }
        }
    }

    @Override
    void lives(float dt) {
        fear -= dt;
        scalds -= dt;
        food = 1;
        float until = until();
        boolean hide = until < AHEAD || fear > 0;
        for (int k = 0; k < in.length; k++) {
            wasIn[k] = in[k];
            bitten[k] = Math.max(0, bitten[k] - dt / 240);
            // In like a shot, one ring after the other; out again slowly.
            float wait = k * 0.09f;
            boolean now = hide && (fear > 0 || until < AHEAD - wait);
            in[k] = Math.clamp(in[k] + (now ? dt * 7 : -dt * (0.24f + 0.05f * k)), 0, 1);
            if (now && wasIn[k] < 0.05f && in[k] >= 0.05f && k % 2 == 0) {
                pit.sound(Sound.WORMS_PULL, this, 0.6f, 0.9f + 0.1f * k);
            }
        }
        boolean blows = until <= 0;
        if (blows && !blew) {
            pit.sound(Sound.VENT_BLOWS, this, 1, 0.9f + random.nextFloat() * 0.2f);
            pit.cry(this, 24);
            shows(40);
        }
        blew = blows;
        if (!blows) {
            if (random.nextFloat() < dt * 3) {
                steam(1, 1.6);
            }
            return;
        }
        steam(3, 7);
        if (scalds <= 0) {
            scalds = 0.8f;
            for (Quarry q : pit.quarries) {
                if (q.there() && Math.hypot(q.x() - x, q.z() - z) < 3.1 && q.y() > y - 1 && q.y() < y + 11) {
                    pit.hit(this, q, SCALDS);
                    q.hauled((float) (q.x() - x) * 2, 7, (float) (q.z() - z) * 2, 1);
                }
            }
            for (Mob m : pit.near(this, 9)) {
                if (!m.dead && m.weight() < 20 && Math.hypot(m.x - x, m.z - z) < 2.8 && m.creature() != Creature.GLASS_CRAB) {
                    m.hurt(12, m.x - x, m.z - z, null);
                }
            }
        }
    }

    /** Out of its four chimneys. */
    private void steam(int many, double high) {
        for (int i = 0; i < many; i++) {
            float[] c = BoilerBodies.CHIMNEYS[random.nextInt(4)];
            double n = Math.cos(yaw);
            double s = Math.sin(yaw);
            double px = x + (n * c[1] + s * c[0]) * scale;
            double pz = z + (s * c[1] - n * c[0]) * scale;
            double py = y + c[2] * scale;
            double r = 0.25 + high * 0.14;
            pit.bits.draw(px, py, pz, px + (random.nextDouble() - 0.5) * r * 2, py + high * (0.6 + 0.5 * random.nextDouble()), pz + (random.nextDouble() - 0.5) * r * 2, high > 3 ? 0.8f : 1.8f, random.nextInt(4) == 0 ? Inks.CLOUDY : Inks.STEAMY);
        }
    }

    @Override
    double back(double left, double ahead) {
        return BoilerBodies.mound((float) (left / scale), (float) (ahead / scale)) * scale;
    }

    @Override
    boolean carries() {
        return true;
    }

    @Override
    double belly() {
        return -1;
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        fear = 20;
    }

    @Override
    void pushed(double dx, double dz, float how) {
    }

    @Override
    public void dies(Quarry by) {
        prey = null;
    }

    @Override
    boolean drifts(float dt) {
        return true; // it is where it is
    }

    @Override
    Creature creature() {
        return Creature.VENT_WORMS;
    }

    @Override
    float sight() {
        return 0;
    }

    @Override
    float loud() {
        return 0;
    }

    @Override
    float tough() {
        return 160;
    }

    @Override
    float weight() {
        return 90;
    }

    @Override
    float wide() {
        return 2.2f;
    }

    @Override
    float tall() {
        return 2;
    }

    @Override
    float reach() {
        return 5.4f;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    Sound voice() {
        return Sound.WORMS_PULL;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.WORM, Inks.PLUME, Inks.BASALT};
    }

    @Override
    String doing() {
        return blows() ? "BLOWS" : in[0] > 0.5f ? "IN" : "OUT";
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        rig.at[0].stand((float) (mix(wasX, x, alpha) - cx), (float) (mix(wasY, y, alpha) - cy), (float) (mix(wasZ, z, alpha) - cz), (float) yaw, scale);
        for (int k = 0; k < BoilerBodies.RINGS; k++) {
            rig.joint(BoilerBodies.TUBES + k * 2);
            float f = dead ? 1 : Math.max(bitten[k], wasIn[k] + (in[k] - wasIn[k]) * alpha);
            Affine p = rig.joint(BoilerBodies.TUBES + k * 2 + 1);
            if (f > 0.97f) {
                p.hide();
            } else {
                p.move(0.25f * (1 - f) * (float) Math.sin(t * 1.6 + k), -8.5f * f, 0.25f * (1 - f) * (float) Math.cos(t * 1.3 + k * 2));
            }
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(SCALDS);
    }
}
