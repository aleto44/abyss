package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Footing;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.gen.drain.DrainGenerator;
import java.util.List;

/**
 * A holdfast lily: an animal, rooted in the rock at the rim of a ledge with its arms out in what falls. It listens to the water and to nothing else. Before an
 * eruption the water tells it, and that comes from below: the lowest fold first, and the ones at the top just before the blast is there.
 */
final class Lily extends Deep {

    private static final Anatomy BODY = SeaBodies.lily();
    /** Seconds before an eruption at which the lowest fold, and the highest. */
    static final float FIRST = 46;
    static final float LAST = 8;
    /** And how long after one begins they open again. */
    private static final float OPENS = 40;

    private Hold hold;
    private float shut;
    private float wasShut;
    /** What it has in its arms, how far those are round it, and which of them that is. */
    private Mob in;
    private float closes;
    private int toward;
    private final float late;

    Lily(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 14f * (0.72f + 0.5f * (float) home.dice(40 + slot)));
        wings = true;
        late = random.nextFloat() * 2.5f;
    }

    /** Whether those at a height are folded at a time of the breath: how far, 0 to 1. */
    static float folded(double y, float seconds, float late) {
        float up = (float) Math.clamp((y - DrainGenerator.BOTTOM) / (DrainGenerator.TOP - DrainGenerator.BOTTOM), 0, 1);
        float until = Breath.untilEruption(seconds);
        float at = FIRST + (LAST - FIRST) * up - late;
        float since = Breath.PERIOD - until;
        if (since < OPENS + late * 2) {
            return 1;
        }
        return Math.clamp(Math.max((at - until) / 2.4f, 1 - (since - OPENS - late * 2) / 9), 0, 1);
    }

    @Override
    boolean place() {
        double a = home.along() + Math.PI + (slot - 1.5) * 0.09;
        for (int i = 0; i < 72; i++) {
            double r = DrainGenerator.RADIUS - DrainGenerator.LEDGE_REACH + 1.4 + (i % 6 - 2) * 0.7;
            double b = a + (i / 6 + 1) / 2 * (i / 6 % 2 == 0 ? 0.04 : -0.04);
            double px = pit.pictured() ? home.x() + slot * 1.7 : Math.cos(b) * r;
            double pz = pit.pictured() ? home.z() : Math.sin(b) * r;
            double g = Footing.ground(pit.world, px, home.y() + 1, pz, 4 + i / 12, 7 + i / 12);
            if (Double.isNaN(g) || pit.missing(px, g, pz)) {
                if (pit.pictured()) {
                    g = home.y();
                } else {
                    continue;
                }
            }
            double l = Math.max(0.1, Math.hypot(px, pz));
            // Up, and out over the rim.
            float out = pit.pictured() ? 0.15f : 0.75f;
            double n = Math.hypot(1, out);
            hold = new Hold(px, g, pz, (float) (-px / l * out / n), (float) (1 / n), (float) (-pz / l * out / n));
            x = wasX = px + hold.nx() * 20 * scale;
            y = wasY = g + 15 * scale;
            z = wasZ = pz + hold.nz() * 20 * scale;
            yaw = wasYaw = Math.atan2(-pz, -px);
            shut = wasShut = pit.pictured() ? 0 : folded(y, pit.keeper.seconds(), late);
            return true;
        }
        return false;
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        // It folds for one thing only.
    }

    @Override
    void minds() {
        // What comes over the rim beside it, tired, and small enough.
        if (shut > 0.2f || in != null || food > FULL) {
            return;
        }
        for (Mob m : pit.near(this, 40 * scale + 1.5)) {
            if (!m.dead && !m.gone() && Web.eats(creature(), m.creature()) && m.weight() < 1.1f) {
                in = m;
                toward = (int) Math.round((Math.atan2(m.z - z, m.x - x) - yaw) / 6.283 * SeaBodies.LILY_ARMS);
                m.hurt(400, 0, 0, null);
                shows(24);
                return;
            }
        }
    }

    @Override
    void lives(float dt) {
        wasShut = shut;
        shut = pit.pictured() ? 0 : folded(y, pit.keeper.seconds(), late);
        if (wasShut < 0.05f && shut >= 0.05f) {
            pit.sound(Sound.LILY_FOLDS, this, 0.8f, 0.9f + random.nextFloat() * 0.3f);
            shows(60);
        }
        closes += ((in != null ? 1 : 0) - closes) * Math.min(1, dt * 2.6f);
        if (in != null) {
            in.x += (x - in.x) * Math.min(1, dt * 3);
            in.y += (y + 12 * scale - in.y) * Math.min(1, dt * 3);
            in.z += (z - in.z) * Math.min(1, dt * 3);
            in.vx = in.vy = in.vz = 0;
            if (eats(in, dt) || !pit.mobs().contains(in)) {
                in.meat = 0;
                in = null;
            }
        }
        for (Quarry q : pit.quarries) {
            if (q.there() && away(q) < 18) {
                q.meets(creature(), false);
            }
        }
    }

    @Override
    void pushed(double dx, double dz, float how) {
    }

    /** Dead, it hangs from the rock it grew on. */
    @Override
    public void dies(Quarry by) {
        prey = null;
        in = null;
    }

    @Override
    boolean drifts(float dt) {
        return dead;
    }

    @Override
    Creature creature() {
        return Creature.HOLDFAST;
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
        return 60;
    }

    @Override
    float weight() {
        return 4;
    }

    @Override
    float wide() {
        return 0.5f;
    }

    @Override
    float tall() {
        return 1.2f;
    }

    @Override
    float reach() {
        return 60 * scale;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    Sound voice() {
        return Sound.LILY_FOLDS;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.ROSE, Inks.PLUME, Inks.CREAM};
    }

    @Override
    String doing() {
        return shut > 0.5f ? "FOLDED" : in != null ? "EATS" : "OPEN";
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        hold.stand(rig.at[0], cx, cy, cz, (float) Math.cos(yaw), 0, (float) Math.sin(yaw), scale);
        float f = wasShut + (shut - wasShut) * alpha;
        float sways = dead ? 0 : 1 - 0.7f * f;
        for (int i = 0; i < SeaBodies.STALKS; i++) {
            rig.joint(SeaBodies.STALK + i).pitch((dead ? -0.8f : 0.08f * (float) Math.sin(t * 0.9 + i + slot)) * (dead ? 1 : sways)).roll(0.09f * sways * (float) Math.sin(t * 0.7 + i * 0.8 + slot * 2));
        }
        rig.joint(SeaBodies.CROWN).pitch(0.1f * sways * (float) Math.sin(t * 1.1 + slot));
        for (int i = 0; i < SeaBodies.LILY_ARMS; i++) {
            double a = i / 13.0 * 6.283;
            int d = Math.floorMod(i - toward, SeaBodies.LILY_ARMS);
            float round = closes * (Math.min(d, SeaBodies.LILY_ARMS - d) < 4 ? 0.8f : 0.1f);
            // What falls drags at them, one after the other.
            float w = 0.9f * Math.max(f, round) + sways * 0.13f * (float) Math.sin(t * 2.3 - i * 0.9) - (dead ? 0.4f : 0);
            rig.joint(SeaBodies.LILY_ARM + i).roll(w * (float) Math.cos(a)).pitch(-w * (float) Math.sin(a));
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return HARMLESS;
    }
}
