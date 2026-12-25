package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * A tumbler: as much wool as will go on something the size of a cat, and in it a face. It holds on to an island with four small feet, on top or on the side or
 * underneath, and eats its way along. Then it lets go, and drifts until it bumps into another. It hears nothing and sees nothing but grass, and there is hardly
 * anything that could be done to it.
 */
final class Tumbler extends Deep {

    private static final Anatomy BODY = GardenBodies.tumbler();

    private Hold on;
    private double wayX = 1;
    private double wayY;
    private double wayZ;
    private float left;
    private float spinX;
    private float spinY;
    private double turnX;
    private double turnY;
    private float steps;

    Tumbler(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, ThroatBodies.SMALL * (slot == 0 ? 1.15f : 0.5f + 0.6f * new java.util.Random(home.seed() + slot * 31L).nextFloat()));
        wings = true;
        left = random.nextFloat() * 70;
        turnX = random.nextDouble() * 6;
        turnY = random.nextDouble() * 6;
        points();
    }

    private void points() {
        double a = random.nextDouble() * 6.28;
        wayX = Math.cos(a);
        wayY = (random.nextDouble() - 0.5) * 1.2;
        wayZ = Math.sin(a);
    }

    @Override
    boolean place() {
        for (int i = 0; i < 12 && on == null; i++) {
            double a = random.nextDouble() * 6.28;
            double r = (1 + i) * random.nextDouble();
            on = Hold.near(pit, home.x() + Math.cos(a) * r, home.y() + 1.5, home.z() + Math.sin(a) * r, 5);
            if (on != null && (Math.abs(on.ny()) < 0.5 || pit.blocked(on.x() + on.nx() * 1.05, on.y() + on.ny() * 1.05, on.z() + on.nz() * 1.05))) {
                on = null; // not in a corner
            }
        }
        if (on == null) {
            return false;
        }
        x = wasX = on.x();
        y = wasY = on.y();
        z = wasZ = on.z();
        if (!pit.pictured() && slot % 3 == 1) { // some are on their way
            lets(1.2f);
        }
        return true;
    }

    private double round() {
        return 19 * scale;
    }

    private void lets(float fast) {
        x += on.nx() * round();
        y += on.ny() * round();
        z += on.nz() * round();
        vx = on.nx() * fast;
        vy = on.ny() * fast;
        vz = on.nz() * fast;
        on = null;
        left = 7;
        points();
        spinX = (random.nextFloat() - 0.5f) * 1.3f;
        spinY = (random.nextFloat() - 0.5f) * 1.3f;
    }

    @Override
    void lives(float dt) {
        left -= dt;
        if (on != null) {
            grazes(dt);
        } else {
            drifts();
            tumbles(dt);
        }
    }

    private void grazes(float dt) {
        steps -= dt;
        if (steps <= 0) {
            // By a hand's breadth, and it bites; asleep it holds on or it doesn't.
            steps = 0.5f + random.nextFloat() * 1.6f;
            Hold h = pit.night ? null : on.on(pit, wayX, wayY, wayZ, 0.12 + 0.1 * random.nextDouble());
            if (h == null) {
                points();
            } else {
                on = h;
                for (Mob m : pit.near(this, 1.6)) {
                    if (m instanceof Tumbler && far(m) < round() + m.wide()) {
                        points(); // round the others
                    }
                }
            }
            if (random.nextInt(12) == 0) {
                points();
            }
        }
        float k = Math.min(1, dt * 4);
        x += (on.x() - x) * k;
        y += (on.y() - y) * k;
        z += (on.z() - z) * k;
        if (left <= 0) {
            left = 40 + random.nextFloat() * 80;
            if (random.nextFloat() < (pit.night ? 0.35f : 0.6f) && !pit.pictured()) {
                lets(0.9f);
                pit.sound(Sound.TUMBLER_HUM, this, 0.4f, 1.2f);
            }
        }
    }

    private void drifts() {
        // Home, if it has come far.
        double d = far(home.x() - x, home.y() - y, home.z() - z);
        if (d > 70) {
            wayX = (home.x() - x) / d;
            wayY = (home.y() - y) / d;
            wayZ = (home.z() - z) / d;
        }
    }

    private void tumbles(float dt) {
        double fast = Math.sqrt(vx * vx + vy * vy + vz * vz);
        turnX += spinX * dt * (0.4 + fast * 0.4);
        turnY += spinY * dt * (0.4 + fast * 0.4);
        glide(x + wayX * 20, y + wayY * 20, z + wayZ * 20, 0.9, fast > 1.4 ? 0.5f : 0.9f, dt);
        // It bumps into whatever is there: off it goes, and the other as well.
        for (Mob m : pit.near(this, 2.5)) {
            double gap = round() + m.wide();
            double d = Math.max(0.05, far(m));
            if (d < gap) {
                double nx = (x - m.x) / d;
                double ny = (y - m.y) / d;
                double nz = (z - m.z) / d;
                double in = (vx - m.vx) * nx + (vy - m.vy) * ny + (vz - m.vz) * nz;
                if (in < 0) {
                    vx -= (float) (nx * in);
                    vy -= (float) (ny * in);
                    vz -= (float) (nz * in);
                    if (m instanceof Tumbler o && o.on == null) {
                        o.vx += (float) (nx * in);
                        o.vy += (float) (ny * in);
                        o.vz += (float) (nz * in);
                        o.spinX = -spinX;
                    } else {
                        m.pushed(-nx, -nz, (float) (-in * 0.6));
                    }
                    pit.sound(Sound.TUMBLER_HUM, this, 0.35f, 0.9f + random.nextFloat() * 0.4f);
                    points();
                }
            }
        }
        Quarry q = nearest(round() + 0.9);
        if (q != null && away(q) < round() + 0.6) {
            q.hauled(vx * 1.4f, vy, vz * 1.4f, 0.4f);
            double d = Math.max(0.1, far(x - q.x(), y - q.y() - 1, z - q.z()));
            vx += (float) ((x - q.x()) / d * 0.6);
            vy += (float) ((y - q.y() - 1) / d * 0.6);
            vz += (float) ((z - q.z()) / d * 0.6);
            q.meets(Creature.TUMBLER, true);
            points();
        }
        if (left <= 0) {
            Hold h = Hold.near(pit, x, y, z, round() + 0.7);
            if (h != null && !(pit.night && random.nextFloat() < 0.98f)) {
                on = h;
                left = 30 + random.nextFloat() * 90;
                pit.sound(Sound.TUMBLER_HUM, this, 0.4f, 0.8f);
                shows(30);
            }
        }
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        if (on != null) {
            lets(2);
        }
        if (by != null) {
            double d = Math.max(0.1, far(x - by.x(), y - by.y() - 1, z - by.z()));
            vx += (float) ((x - by.x()) / d * 4);
            vy += (float) ((y - by.y() - 1) / d * 3 + 1);
            vz += (float) ((z - by.z()) / d * 4);
            spinX = 4 * (random.nextFloat() - 0.5f);
            spinY = 4 * (random.nextFloat() - 0.5f);
        }
    }

    @Override
    float rides() {
        return 0.25f;
    }

    @Override
    double room() {
        return round() * 0.95;
    }

    /** Nothing gets through the wool to it, and it knows of nothing. */
    @Override
    void minds() {
    }

    @Override
    Creature creature() {
        return Creature.TUMBLER;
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
        return 34;
    }

    @Override
    float weight() {
        return 0.35f;
    }

    @Override
    float wide() {
        return (float) round();
    }

    @Override
    float tall() {
        return (float) round() * 2;
    }

    @Override
    float reach() {
        return (float) round() * 2.2f;
    }

    @Override
    Sound voice() {
        return Sound.TUMBLER_HUM;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.WOOL, Inks.WOOL2, Inks.BEARD};
    }

    @Override
    String doing() {
        return on != null ? pit.night ? "SLEEPS" : "GRAZES" : "DRIFTS";
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine a = rig.at[0];
        double px = mix(wasX, x, alpha) - cx;
        double py = mix(wasY, y, alpha) - cy;
        double pz = mix(wasZ, z, alpha) - cz;
        float munch = 0;
        if (on != null && !dead) {
            Hold.basis(a, px, py, pz, wayX, wayY, wayZ, on.nx(), on.ny(), on.nz(), scale).move(0, 24, 0);
            // Its front is only where it goes when that lies along the face.
            munch = pit.night ? 0 : (float) Math.sin(t * 6);
            a.pitch(0.04f * munch);
        } else {
            a.stand((float) px, (float) (dead ? py + round() : py), (float) pz, (float) turned(wasYaw, yaw, alpha), scale);
            a.pitch((float) turnX).roll((float) turnY);
        }
        rig.joint(GardenBodies.FACE).move(0, 0, pit.night || on == null ? -3.5f : 0.4f * munch).pitch(on != null ? -0.25f - 0.12f * munch : 0);
        for (int k = 0; k < 4; k++) {
            rig.joint(GardenBodies.FOOT + k).pitch(on == null ? 0.5f * (float) Math.sin(t * 3 + k * 2) : 0.2f * (float) Math.sin(t * 2.2 + k * 3));
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return HARMLESS;
    }
}
