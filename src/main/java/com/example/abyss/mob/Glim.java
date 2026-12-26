package com.example.abyss.mob;

import java.util.List;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Hide;
import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Stage;
import com.example.abyss.light.Lights;
import com.example.abyss.sound.Sound;

/**
 * Glims: snails the size of a fist whose shells shine, on the rock of caves and hollows. Whoever goes quietly has a whole cave lit for them. At a noise they shut, the
 * nearest first, and are pebbles for half a minute. If they go out and nobody moved, something else did.
 */
final class Glim extends Mob {

    private static final Figure FIGURE = Bodies.glim();
    private final Rig rig = new Rig(FIGURE, Bodies.ON_GLIM);
    private static final int[] SHINES = FIGURE.colours();
    private static final int[] DARK = FIGURE.dyed(Bodies.GLIM_A, 0x716b60, Bodies.GLIM_B, 0x7c7a72);

    private final float scale;
    private final Affine wall = new Affine();
    private float shut;
    private float waits;
    private float asks;
    private double upX;
    private double upY = 1;
    private double upZ;
    private double creeps;

    Glim(Pit pit, Home home, int slot) {
        super(pit, home, slot);
        scale = Bodies.UNIT * (0.75f + 0.5f * random.nextFloat());
        wings = true;
        waits = 1; // they open as one looks
    }

    /** Finds itself some rock: floor, wall or roof. */
    boolean perch() {
        for (int i = 0; i < 20; i++) {
            double a = random.nextDouble() * 6.28;
            double up = random.nextDouble() * 1.7 - 0.8;
            double c = Math.cos(a) * Math.cos(up);
            double s = Math.sin(a) * Math.cos(up);
            double u = Math.sin(up);
            double oy = home.y() + 1.6;
            double d = pit.cast(x, oy, z, c, u, s, 11);
            if (d > 1 && d < 10.5) {
                double px = x + c * (d + 0.03);
                double py = oy + u * (d + 0.03);
                double pz = z + s * (d + 0.03);
                double back = 0.12;
                if (!pit.blocked(px - Math.signum(c) * back, py, pz)) {
                    upX = -Math.signum(c);
                    upY = 0;
                } else if (!pit.blocked(px, py, pz - Math.signum(s) * back)) {
                    upZ = -Math.signum(s);
                    upY = 0;
                } else {
                    upY = -Math.signum(u);
                }
                x = wasX = px;
                y = wasY = py;
                z = wasZ = pz;
                return true;
            }
        }
        return false;
    }

    @Override
    Creature creature() {
        return Creature.GLIM;
    }

    @Override
    float tough() {
        return 10;
    }

    @Override
    float weight() {
        return 0.4f;
    }

    @Override
    float wide() {
        return 0.16f;
    }

    @Override
    float tall() {
        return 0.3f;
    }

    @Override
    float reach() {
        return 0.4f;
    }

    boolean lit() {
        return !dead && shut < 0.5f;
    }

    @Override
    void live(float dt) {
        asks -= dt;
        waits -= dt;
        if (asks <= 0) {
            asks = 0.12f;
            Pit.Heard h = pit.heard(this, 1.15f, 0);
            boolean near = h != null;
            for (Mob m : pit.near(this, 5)) {
                near |= !(m instanceof Glim) && !(m instanceof Moth) && !m.gone() && (Math.abs(m.vx) + Math.abs(m.vz) > 0.4f);
            }
            if (near) {
                if (waits <= 0 && shut < 0.5f) {
                    pit.sound(Sound.GLIM_SHUTS, this, 0.6f, 0.8f + random.nextFloat() * 0.5f);
                    if (slot == 0) {
                        shows(h);
                    }
                }
                waits = Math.max(waits, 22 + random.nextFloat() * 16);
            }
        }
        shut = Math.clamp(shut + (waits > 0 ? dt * 5 : -dt * 0.5f), 0f, 1f);
        creeps += dt * (1 - shut) * 0.12;
    }

    /** They stay shut for a good while. */
    @Override
    void boom(double fx, double fy, double fz, double d) {
        waits = Math.max(waits, 55 + random.nextFloat() * 50);
    }

    private void shows(Pit.Heard h) {
        for (Quarry q : pit.quarries) {
            if (q.there() && away(q) < 14) {
                q.meets(Creature.GLIM, true);
            }
        }
    }

    @Override
    void lights(Lights to) {
        // One flame for every third of them: they light a cave together.
        if (slot % 3 == 0 && lit()) {
            float f = 1 - shut * 2;
            to.moving(x + upX * 0.35, y + upY * 0.35, z + upZ * 0.35, 0.85f * f, 0.6f * f, 0.3f * f, 9, this);
        }
    }

    @Override
    public void dies(Quarry by) {
        wings = false;
        falls = true;
        shut = 1;
    }

    @Override
    Sound voice() {
        return Sound.GLIM_SHUTS;
    }

    @Override
    int[] crumbs() {
        return Bits.DUST;
    }

    @Override
    String doing() {
        return shut > 0.5f ? "SHUT" : "SHINES";
    }

    @Override
    Figure figure() {
        return FIGURE;
    }

    @Override
    int[] coat() {
        return shut > 0.5f ? DARK : SHINES;
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        // Stands with its own up off the rock; which way it looks goes round very slowly.
        double a = yaw + Math.sin(creeps) * 1.5;
        double fx = Math.cos(a), fy = 0, fz = Math.sin(a);
        if (Math.abs(upY) < 0.5) {
            // On a wall, forwards is along it.
            fx = Math.cos(a) * -upZ;
            fz = Math.cos(a) * upX;
            fy = Math.sin(a);
        }
        double lx = upY * fz - upZ * fy;
        double ly = upZ * fx - upX * fz;
        double lz = upX * fy - upY * fx;
        Affine b = rig.at[0];
        b.ax = (float) lx * scale;
        b.ay = (float) ly * scale;
        b.az = (float) lz * scale;
        b.bx = (float) upX * scale;
        b.by = (float) upY * scale;
        b.bz = (float) upZ * scale;
        b.cx = (float) fx * scale;
        b.cy = (float) fy * scale;
        b.cz = (float) fz * scale;
        b.x = (float) (mix(wasX, x, alpha) - cx);
        b.y = (float) (mix(wasY, y, alpha) - cy);
        b.z = (float) (mix(wasZ, z, alpha) - cz);
        Affine shell = rig.joint(1).move(0, -2.6f * shut, 0).pitch(0.05f * (float) Math.sin(t * 0.9));
        if (shut > 0.2f) {
            shell.scale(1.05f);
            b.scale(0);
        }
        return rig;
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    @Override
    public Hide hide(Touch.Spot s) {
        return Hide.FLESH;
    }

    @Override
    public int part(int joint) {
        return TRUNK;
    }

    /** Any blow is the end of it: there is nothing left to come off. */
    @Override
    public int[] hangs(int joint) {
        return null;
    }

    @Override
    public int holds(int joint) {
        return 0;
    }

    @Override
    public void thrown(int part, float left, float ahead, float how) {
    }

    @Override
    public void reels() {
    }

    @Override
    public float lame() {
        return 1;
    }

    @Override
    public void maimed(Quarry by) {
    }

    @Override
    public boolean knows(Quarry q) {
        return !lit();
    }

    @Override
    public List<Attack> attacks() {
        return List.of();
    }
}
