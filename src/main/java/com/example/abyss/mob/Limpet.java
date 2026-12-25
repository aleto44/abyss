package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Breath;
import java.util.List;

/**
 * A throat limpet: sealed into the polished wall, out where the wind brings it what it lives on. While the breath goes one way it stands open, with its eyes out from
 * under the rim, and grazes a hand's breadth this way and that. Half a minute before the wind turns it is back where its shell fits the rock, and shuts. It feels
 * that turn come in the rock; there is nothing else it knows better.
 */
final class Limpet extends Deep {

    private static final Anatomy BODY = ThroatBodies.limpet();
    /** Seconds before a turn of the wind that it shuts, and after it that it opens. */
    static final float SHUTS = 30;
    private static final float OPENS = 14;

    private Hold on;
    private final float slow;
    /** Seconds it still stays shut for something else. */
    private float minds;
    private boolean shut = true;
    private float open;
    private double grazeA;
    private double grazeR;
    private double wasR;

    Limpet(Pit pit, Home home, int slot) {
        // Old ones are as wide as a door handle is high; most are no wider than a hand.
        super(pit, home, slot, BODY, ThroatBodies.SMALL * (float) (0.95 + 1.8 * Math.pow(new java.util.Random(home.seed() + slot * 97L).nextDouble(), 2.4)));
        wings = true;
        slow = random.nextFloat() * 3.4f;
        grazeA = random.nextDouble() * 6.28;
    }

    @Override
    boolean place() {
        double c = Math.cos(home.along());
        double s = Math.sin(home.along());
        for (int i = 0; i < 9 && on == null; i++) {
            double side = random.nextGaussian() * 2.6;
            double up = random.nextGaussian() * 2.4;
            on = Hold.onto(pit, home.x() - s * side - c * 3, home.y() + up, home.z() + c * side - s * 3, c, 0, s, 12);
            if (on != null && Math.abs(on.ny()) > 0.75) {
                on = null; // a hollow's floor: that isn't in the wind
            }
            for (Mob m : pit.of(home)) {
                if (on != null && m != this && far(m.x - on.x(), m.y - on.y(), m.z - on.z()) < (m.wide() + wide()) * 1.1) {
                    on = null; // one sits there
                    break;
                }
            }
        }
        if (on == null && pit.pictured()) {
            on = Hold.near(pit, home.x() + slot % 5 * 0.4, home.y() + 0.5, home.z() + slot / 5 * 0.4, 6);
        }
        if (on == null) {
            return false;
        }
        x = wasX = on.x();
        y = wasY = on.y();
        z = wasZ = on.z();
        return true;
    }

    /** Whether the wind is about to turn, or turns just now, for one that is so many seconds slower than the first. */
    static boolean turns(float seconds, float slow) {
        float p = Breath.phase(seconds) * Breath.PERIOD;
        float half = Breath.PERIOD / 2;
        float to = half - p % half;
        return to < SHUTS - slow || half - to < OPENS + slow * 2;
    }

    boolean isShut() {
        return shut;
    }

    @Override
    void lives(float dt) {
        minds = Math.max(0, minds - dt);
        boolean wind = turns(pit.keeper.seconds(), slow);
        if (afraid > 0 || pit.heard(this, 1, 9) != null) {
            minds = Math.max(minds, 7 + random.nextFloat() * 9);
        }
        Quarry q = nearest(1.4);
        if (q != null) {
            minds = Math.max(minds, 3);
        }
        boolean now = wind || minds > 0;
        if (now && !shut) {
            shut = true;
            pit.sound(Sound.LIMPET_CLICK, this, 0.7f + 0.3f * random.nextFloat(), (0.85f + 0.4f * random.nextFloat()) * (float) Math.pow(scale * 32, -0.3));
            shows(26);
        } else if (!now && shut && random.nextFloat() < dt * 0.6f) {
            shut = false;
        }
        open += ((shut ? 0 : 1) - open) * Math.min(1, dt * (shut ? 22 : 1.6f));
        // It never goes far from the place its shell fits.
        if (!shut) {
            grazeA += dt * 0.05 * (slot % 2 == 0 ? 1 : -1);
            grazeR += (0.34 - grazeR) * dt * 0.05;
        } else {
            grazeR += (0 - grazeR) * Math.min(1, dt * (minds > 0 ? 0.2 : 1.2));
        }
        if (Math.abs(grazeR - wasR) > 1e-5 && on != null) {
            wasR = grazeR;
            // Sideways and up along the wall.
            double h = Math.max(0.05, Math.hypot(on.nx(), on.nz()));
            x = on.x() - on.nz() / h * Math.cos(grazeA) * grazeR;
            z = on.z() + on.nx() / h * Math.cos(grazeA) * grazeR;
            y = on.y() + Math.sin(grazeA) * grazeR * h;
        }
    }

    /** It stays where it sits, whatever happens. */
    @Override
    boolean shaken() {
        return false;
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        minds = 25;
    }

    @Override
    Creature creature() {
        return Creature.LIMPET;
    }

    /** It has eyes for whatever comes between it and the light, and no more. */
    @Override
    float sight() {
        return 5;
    }

    @Override
    float wary() {
        return 5;
    }

    @Override
    float ears() {
        return 6;
    }

    @Override
    float loud() {
        return 0;
    }

    @Override
    float tough() {
        return 26 * scale * 32;
    }

    @Override
    float weight() {
        return 0.8f;
    }

    @Override
    float wide() {
        return 7.4f * scale;
    }

    @Override
    float tall() {
        return 7 * scale;
    }

    @Override
    float reach() {
        return 10 * scale;
    }

    @Override
    Sound voice() {
        return Sound.LIMPET_CLICK;
    }

    @Override
    int[] crumbs() {
        return Bits.SHELL;
    }

    @Override
    String doing() {
        return shut ? "SHUT" : "OPEN";
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        double px = mix(wasX, x, alpha) - cx;
        double py = mix(wasY, y, alpha) - cy;
        double pz = mix(wasZ, z, alpha) - cz;
        Affine a = rig.at[0];
        if (on != null && !dead) {
            // Out of the wall, its eyes below: open it stands off by a finger, shut it is down on the rock.
            Hold.basis(a, px, py, pz, on.nx(), on.ny(), on.nz(), 0.02, 1, 0.01, scale).move(0, 0, 0.3f + open * 1.7f);
        } else {
            Hold.basis(a, px, py, pz, 0, 1, 0.1, 0, 0, 1, scale).move(0, 0, 0.4f);
        }
        float sway = shut ? 0 : (float) Math.sin(t * 0.7) * 0.12f;
        a.roll(sway);
        Affine rim = rig.joint(ThroatBodies.RIM);
        if (open < 0.12f && !dead) {
            rim.move(0, 0, -0.4f).scale(0.55f); // eyes and all
        } else {
            rim.move(0, 0, -1.2f * open);
        }
        return rig;
    }

    @Override
    float skyward() {
        return on == null ? super.skyward() : pit.open(x + on.nx() * 1.3, y + on.ny() * 1.3, z + on.nz() * 1.3);
    }

    @Override
    public void thrown(int part, float left, float ahead, float how) {
    }

    @Override
    public List<Attack> attacks() {
        return HARMLESS;
    }
}
