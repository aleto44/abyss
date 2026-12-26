package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.gen.Layer;
import java.util.List;

/**
 * A listener. There were never eyes in that head. It swims through the clouds as a ray does through water, and its two ears turn each on its own, until both of them
 * point the same way: then it has heard something, and goes there. Not to who made that noise, but to where it was. Whoever stands still, or throws a stone, or walks
 * while it thunders, it doesn't find.
 */
final class Listener extends Deep {

    private static final Anatomy BODY = CloudBodies.listener();
    /** For how long it hangs there with both ears on something before it comes. */
    static final float AIMS = 1.15f;
    static final Attack BITE = new Attack("bite", Cut.Way.EDGE, true, CloudBodies.JAW, 0.62f, true, 4, Attack.Stopped.TURNED, true, "It came to where you had been standing.");

    private enum Does {SWIMS, AIMS, STRIKES, SEARCHES, EATS, FLEES}

    private Does does = Does.SWIMS;
    private double soundX;
    private double soundY;
    private double soundZ;
    private double heardAt = -99;
    private float left;
    private float round;
    private boolean bit;
    /** Seconds it hears nothing but what was so loud. */
    private float deaf;
    private float earL;
    private float earR;
    private float jaw;
    private final int way;
    private final double wide;

    Listener(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 25f);
        wings = true;
        way = random.nextBoolean() ? 1 : -1;
        wide = home.y() > Layer.THE_THROAT.getYEnd() ? 22 : 18 + random.nextFloat() * 16;
        round = random.nextFloat() * 6.28f;
        left = 5;
    }

    private boolean visitor() {
        return home.y() > Layer.THE_THROAT.getYEnd();
    }

    /** By night it is up in the Throat, where the Risers are thick; one in three stays down. */
    @Override
    boolean here() {
        boolean goes = pit.hour > 20.2 || pit.hour < 5.4;
        return visitor() ? goes && !braces() : !goes || home.dice(3) < 0.34;
    }

    @Override
    boolean place() {
        for (int i = 0; i < 80; i++) {
            double py = home.y() + (visitor() ? 0 : 5) + i % 20 * 0.8;
            double px = home.x() + i / 20 * 5 * Math.cos(i * 2.4);
            double pz = home.z() + i / 20 * 5 * Math.sin(i * 2.4);
            if (fits(px, py, pz)) {
                x = wasX = px;
                y = wasY = py;
                z = wasZ = pz;
                yaw = wasYaw = home.along();
                return true;
            }
        }
        return false;
    }

    @Override
    void minds() {
        if (abroad) {
            return;
        }
        food = Math.min(1, food + (float) pit.shoal(x, y, z) * 0.012f);
        deaf -= 0.45f;
        Pit.Heard h = pit.din(this, 1.5f, 5);
        if (h == null || h.at() <= heardAt || does == Does.EATS || does == Does.FLEES) {
            return;
        }
        double d = far(h.x() - x, h.y() - y, h.z() - z);
        if (h.carries() > 220) {
            // Thunder, a rockfall: for a while there is nothing else in its ears.
            heardAt = h.at();
            deaf = 5;
            soundX = h.x();
            soundY = h.y();
            soundZ = h.z();
            if (d < 26) {
                scared(h.x(), h.y(), h.z(), 6);
                does = Does.FLEES;
                left = 6;
            }
            return;
        }
        if (deaf > 0 || d > 70 || food > FULL && d > 9) {
            return;
        }
        heardAt = h.at();
        // It goes on to what it hears last, up to the moment it lets go.
        soundX = h.x();
        soundY = h.y();
        soundZ = h.z();
        if (does == Does.SWIMS || does == Does.SEARCHES) {
            does = Does.AIMS;
            left = d > 22 ? 0.5f : AIMS;
            pit.sound(Sound.LISTENER_CLICKS, this, 0.8f, 1);
        }
    }

    @Override
    void lives(float dt) {
        if (travels(dt, visitor() ? -1 : 1, 5)) {
            return;
        }
        left -= dt;
        double d = far(soundX - x, soundY - y, soundZ - z);
        // Its ears: each looks about for itself, and both go to a sound together.
        double by = Math.IEEEremainder(Math.atan2(soundZ - z, soundX - x) - yaw, 2 * Math.PI);
        boolean on = does == Does.AIMS || does == Does.STRIKES;
        float toL = on ? (float) Math.clamp(by, -1, 1) : 0.7f * (float) Math.sin(t * 0.9 + slot);
        float toR = on ? (float) Math.clamp(by, -1, 1) : 0.7f * (float) Math.sin(t * 0.67 + 2);
        earL += (toL - earL) * Math.min(1, dt * 7);
        earR += (toR - earR) * Math.min(1, dt * 7);
        jaw += ((does == Does.STRIKES ? 1 : does == Does.EATS ? 0.4f + 0.4f * (float) Math.sin(t * 7) : 0) - jaw) * Math.min(1, dt * 9);
        switch (does) {
            case SWIMS -> {
                round += way * dt * (float) (3.2 / wide);
                double ty = home.y() + (visitor() ? 14 * Math.sin(t * 0.07) : 7 + 5 * Math.sin(t * 0.11 + home.dice(2) * 6));
                glide(home.x() + Math.cos(round) * wide, ty, home.z() + Math.sin(round) * wide, 3.2, 0.9f, dt);
                if (left < 0) {
                    left = 9 + random.nextFloat() * 14;
                    pit.sound(Sound.LISTENER_CLICKS, this, 0.35f, 0.75f + random.nextFloat() * 0.2f);
                }
                if (prey != null && prey.dead && food < HUNGRY) {
                    does = Does.EATS;
                }
            }
            case AIMS -> {
                drift(2.5f, dt);
                heads(soundX - x, soundY - y, soundZ - z, 2.4f, dt);
                if (left <= 0) {
                    if (d > 22) { // nearer first, without a sound
                        glide(soundX, soundY + 4, soundZ, 6, 2, dt);
                        if (d > 20 && pit.age - heardAt > 9) {
                            does = Does.SWIMS;
                        }
                    } else {
                        does = Does.STRIKES;
                        left = 1.7f;
                        bit = false;
                        pit.sound(Sound.LISTENER_STRIKES, this, 1, 1);
                        shows(40);
                    }
                }
            }
            case STRIKES -> {
                glide(soundX, soundY + 0.6, soundZ, 15, 4.5f, dt);
                snaps();
                if (d < 1.1 || left <= 0) {
                    does = Does.SEARCHES;
                    left = 4;
                }
            }
            case SEARCHES -> {
                // Nothing in its mouth. It hangs there and listens, very near.
                double a = t * 1.3;
                glide(soundX + Math.cos(a) * 3.4, soundY + 1.6 + Math.sin(t) * 0.7, soundZ + Math.sin(a) * 3.4, 2, 2, dt);
                if (left <= 0) {
                    does = Does.SWIMS;
                    left = 6;
                }
            }
            case EATS -> {
                if (prey == null || food >= FULL) {
                    prey = null;
                    does = Does.SWIMS;
                    break;
                }
                glide(prey.x, prey.y + 0.7, prey.z, 4, 2, dt);
                if (far(prey) < 2 + prey.wide() && eats(prey, dt)) {
                    prey = null;
                    does = Does.SWIMS;
                }
            }
            case FLEES -> {
                glide(x * 2 - fearX, y + 12, z * 2 - fearZ, 9, 2, dt);
                if (left <= 0) {
                    does = Does.SWIMS;
                    left = 8;
                }
            }
        }
    }

    /** Whatever is before its mouth, whoever it was that made the noise. */
    private void snaps() {
        if (bit) {
            return;
        }
        for (Quarry q : pit.quarries) {
            if (q.there() && !q.hidden() && gets(q, BITE, 1.7)) {
                bit = true;
                left = Math.min(left, 0.25f);
                pit.hit(this, q, BITE);
                return;
            }
        }
        for (Mob m : pit.near(this, 2.4)) {
            if (!m.dead && m.weight() < 4 && m.creature() != creature() && !(m instanceof Stilt)) {
                bit = true;
                if (bites(m, 45)) {
                    prey = m;
                    does = Does.EATS;
                }
                return;
            }
        }
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        if (hurt > tough() * 0.45f) {
            does = Does.FLEES;
            left = 9;
            if (by != null) {
                scared(by.x(), by.y(), by.z(), 9);
            }
        } else if (by != null) {
            soundX = by.x();
            soundY = by.y() + 1;
            soundZ = by.z();
            heardAt = pit.age;
            does = Does.AIMS;
            left = 0.7f;
        }
    }

    @Override
    boolean hunts() {
        return !dead && !abroad && (does == Does.AIMS || does == Does.STRIKES);
    }

    @Override
    float rides() {
        return 0.25f;
    }

    @Override
    double room() {
        return 0.9;
    }

    @Override
    Creature creature() {
        return Creature.LISTENER;
    }

    @Override
    float sight() {
        return 0;
    }

    @Override
    float ears() {
        return 45;
    }

    @Override
    float tough() {
        return 95;
    }

    @Override
    float weight() {
        return 2.2f;
    }

    @Override
    float wide() {
        return 0.7f;
    }

    @Override
    float tall() {
        return 0.8f;
    }

    @Override
    float reach() {
        return 3.4f;
    }

    @Override
    Sound voice() {
        return Sound.LISTENER_CLICKS;
    }

    @Override
    int[] crumbs() {
        return Bits.SKIN;
    }

    @Override
    String doing() {
        return abroad ? "ABROAD" : does.name();
    }

    @Override
    boolean shuns() {
        return true;
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = afloat(cx, cy, cz, alpha);
        b.pitch(-climb).roll(bank * 0.6f);
        rig.joint(CloudBodies.JAW).pitch(-0.75f * jaw);
        rig.joint(CloudBodies.DISH_L).turn(earL).pitch(0.15f * (float) Math.sin(t * 1.1));
        rig.joint(CloudBodies.DISH_R).turn(earR).pitch(0.15f * (float) Math.sin(t * 1.4 + 1));
        double fast = Math.min(1, Deep.far(vx, vy, vz) / 6);
        for (int i = 0; i < CloudBodies.SPINES; i++) {
            float w = (float) Math.sin(t * (1.5 + fast * 4) - i * 0.9);
            rig.joint(CloudBodies.SPINE + i).pitch((0.05f + 0.13f * (float) fast) * w).turn(-bank * 0.22f + 0.05f * (float) Math.sin(t * 0.8 - i)).roll(0.12f * w);
        }
        return rig;
    }

    @Override
    public boolean knows(Quarry q) {
        return does == Does.AIMS && far(q.x() - soundX, q.y() - soundY, q.z() - soundZ) < 3;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(BITE);
    }
}
