package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.gen.drain.DrainGenerator;
import com.example.abyss.world.voxel.VoxelType;
import java.util.List;

/**
 * Climbers: long fish that haul themselves up the falling sea on their fins, a stroke and a hold and a stroke, over one ledge after another, for a quarter of an hour
 * and more, all the way to Oceania ({@link Haul}). They are only trying to get home. A big one doesn't mind somebody on its back.
 */
final class Climber extends Deep {

    private static final Anatomy BODY = SeaBodies.climber();
    static final Attack SLAP = new Attack("tail", Cut.Way.BLUNT, false, SeaBodies.FISH_TAIL + 3, 0.16f, true, 4, Attack.Stopped.TURNED, false, "It was only trying to get home.");
    /** From what size on one can be held on to. */
    static final float CARRIES = 1.5f;

    private final Haul haul;
    private final double begins;
    private Haul.Part part = Haul.Part.CLIMBS;
    private final double[] at = {0, 12.4, 1};
    /** How steep it is, and was; and how far in from the wall it is by what falls there. */
    private float steep = 1;
    private float wasSteep = 1;
    private double in = 12.4;
    private double sheet = 12.4;
    private float looks;
    private float beat;
    private final float large;

    Climber(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 27f * large(home, slot));
        large = large(home, slot);
        wings = true;
        Roams.Round way = pit.pictured() ? null : pit.dens.roams.of(home.key());
        haul = way == null ? null : new Haul(Math.atan2(way.at()[2], way.at()[0]) + (slot - 3) * 0.045);
        begins = way == null ? 0 : way.begins() - slot * 7.5 - home.dice(20 + slot) * 5;
    }

    /** One of them is old and large, the others are what they are. */
    private static float large(Home h, int slot) {
        return slot == 0 ? 1.75f : slot == 1 ? 1.5f : 0.6f + 0.7f * (float) h.dice(30 + slot);
    }

    @Override
    boolean place() {
        x = wasX = home.x();
        y = wasY = home.y() + (haul == null ? 2 + slot * 0.4 : 0);
        z = wasZ = home.z();
        yaw = wasYaw = home.along();
        if (haul != null) {
            goes(0);
            wasX = x;
            wasY = y;
            wasZ = z;
            wasYaw = yaw;
            wasSteep = steep;
        }
        return true;
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        // It lives beside the loudest thing there is.
    }

    @Override
    void minds() {
        // Too loud in there for anything else.
    }

    @Override
    void lives(float dt) {
        beat += dt;
        wasSteep = steep;
        if (haul == null) {
            return;
        }
        goes(dt);
        for (Quarry q : pit.quarries) {
            if (q.there() && away(q) < 26) {
                q.meets(creature(), part == Haul.Part.LEAPS);
            }
        }
    }

    private void goes(float dt) {
        double ox = x;
        double oy = y;
        double oz = z;
        Haul.Part was = part;
        part = haul.at(begins + pit.age, at);
        abroad = part == Haul.Part.GONE;
        looks -= dt;
        if (looks <= 0) {
            looks = 0.3f;
            sheet = falls();
        }
        double wants = part == Haul.Part.CLIMBS ? sheet : at[1];
        in += dt <= 0 ? wants - in : (wants - in) * Math.min(1, dt * 5);
        x = haul.x(in);
        y = at[0];
        z = haul.z(in);
        steep = (float) at[2];
        yaw = Math.atan2(z, x); // its head to the wall when it is level
        if (dt > 0) {
            vx = (float) ((x - ox) / dt);
            vy = (float) ((y - oy) / dt);
            vz = (float) ((z - oz) / dt);
            if (Math.abs(vy) > 60) { // from the top to the bottom: another one
                wasX = x;
                wasY = y;
                wasZ = z;
                vx = vy = vz = 0;
            }
            if (was != part && part == Haul.Part.LEAPS) {
                pit.sound(Sound.CLIMBER_LEAPS, this, 0.8f, 1.5f - 0.4f * large + random.nextFloat() * 0.2f);
                pit.bits.burst(x, y, z, Swimmer.FOAM, 26, 4, random);
            } else if (was == Haul.Part.LEAPS && part == Haul.Part.CLIMBS) {
                pit.bits.burst(x, y, z, Swimmer.FOAM, 20, 3, random);
                pit.sound(Sound.CLIMBER_LEAPS, this, 0.5f, 1.8f - 0.4f * large);
            }
        }
        if (random.nextFloat() < dt * 5 && part == Haul.Part.CLIMBS) {
            pit.bits.burst(x, y + 0.6, z, Swimmer.FOAM, 2, 1.4f, random);
        }
    }

    /** How far in from the wall's middle line what falls there stands, by the blocks. */
    private double falls() {
        for (double q = 24; q > 2; q -= 0.5) {
            int b = block(haul.x(q), y + 0.5, haul.z(q));
            if (b == VoxelType.FALLING_WATER.id() || b == VoxelType.WATER.id() || pit.blocked(haul.x(q), y + 0.5, haul.z(q))) {
                return q + 0.45 * scale * 9;
            }
        }
        return 12.4;
    }

    /**
     * Whether somebody at a place can hold on to its back, and where that is.
     *
     * @param out as {@code Play.climbs} wants it: x, z, how far up and down one can get on it, and how fast it goes up
     */
    boolean holds(double px, double py, double pz, double[] out) {
        if (dead || abroad || large < CARRIES || part == null) {
            return false;
        }
        double back = 8 * scale + 0.3;
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        // A little ahead of it, for however long the hands take to follow.
        double hx = x - c * back + vx * 0.17;
        double hz = z - s * back + vz * 0.17;
        double mid = y + 0.4;
        if (Math.hypot(px - hx, pz - hz) > 1.3 || Math.abs(py - mid) > 2.4) {
            return false;
        }
        out[0] = hx;
        out[1] = hz;
        out[2] = mid + 2;
        out[3] = mid - 3;
        // With it, and slowly to the middle of its back.
        out[4] = Math.max(0.02, vy + Math.clamp((mid - 0.2 - py) * 2, -2, 2));
        return true;
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        if (by != null && away(by) < 3) {
            pit.hit(this, by, SLAP);
        }
    }

    @Override
    void pushed(double dx, double dz, float how) {
    }

    @Override
    Creature creature() {
        return Creature.CLIMBERS;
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
        return 30 * large * large;
    }

    @Override
    float weight() {
        return 1.6f * large * large * large;
    }

    @Override
    float wide() {
        return 0.36f * large;
    }

    @Override
    float tall() {
        return 0.8f * large;
    }

    @Override
    float reach() {
        return 2.8f * large;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    Sound voice() {
        return Sound.CLIMBER_LEAPS;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.CLM1, Inks.CLM2, Inks.ROSE};
    }

    @Override
    String doing() {
        return part.name();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = afloat(cx, cy, cz, alpha);
        float up = wasSteep + (steep - wasSteep) * alpha;
        boolean leaps = part == Haul.Part.LEAPS && haul != null;
        double u = beat * 2 * Math.PI / 1.9;
        if (!dead) {
            // Its belly to what falls.
            b.pitch(-up * 1.5f);
        }
        float fast = leaps ? 3.2f : part == Haul.Part.RESTS ? 0.7f : 1;
        float w = leaps ? 0.3f : part == Haul.Part.RESTS ? 0.1f : 0.17f;
        for (int i = 0; i < SeaBodies.FISH_TAILS; i++) {
            rig.joint(SeaBodies.FISH_TAIL + i).turn(dead ? 0.08f : w * (float) Math.sin(u * fast - i * 0.75) * (0.5f + 0.16f * i));
        }
        rig.joint(SeaBodies.FISH_HEAD).turn(dead ? 0 : 0.1f * (float) Math.sin(u * fast + 0.8)).pitch(leaps ? 0.15f : 0);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            // One reaches up while the other holds.
            float r = (float) Math.sin(u * 0.5 + i * Math.PI);
            rig.joint(SeaBodies.FISH_FIN + i).turn(s * (dead ? 0.7f : leaps ? 0.9f : 0.15f - 0.5f * r)).roll(s * (dead ? 0.4f : leaps ? 0.2f : -0.25f + 0.2f * Math.max(0, r)));
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(SLAP);
    }

    /** The top of the Drain, for who waits there. */
    static final double TOP = DrainGenerator.TOP;
}
