package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * A false shelf: a crab that wears a bracket fungus, on the wall of the great dead tree among real ones, just where one would step next. No small mushrooms grow on
 * it, for it moves; and it is dark at night when all others glow. It sees nothing and hears nothing. It knows what stands on it. After that it needs a moment to get
 * its claws up over the rim, and that is the time there is.
 */
final class FalseShelf extends Deep {

    enum Does {WAITS, FEELS, PINCHES, CLIMBS}

    private static final Anatomy BODY = SplinterBodies.falseshelf();
    static final float BIG = 1 / 11f;
    static final Attack PINCH = new Attack("claws", Cut.Way.EDGE, true, SplinterBodies.CLAW, 0.55f, false, 1, Attack.Stopped.TURNED, false, "The shelf closed.");

    Does does = Does.WAITS;
    private Hold on;
    private float left;
    private float claws;
    private float wasClaws;
    private float nips;
    private float breath;
    private float sags;
    /** Where the feet are that it goes for, in cubes from its middle: to its left, and out from the wall. */
    private float feetX;
    private float feetZ = 13;
    private double goX;
    private double goY;
    private double goZ;
    private float walk;
    /** It has left the wall for good, or was put on the ground: then it goes on its feet like any crab. */
    private boolean down;

    FalseShelf(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, BIG);
        wings = true;
        breath = random.nextFloat() * 6;
    }

    @Override
    boolean place() {
        if (pit.pictured()) {
            on = Hold.near(pit, home.x(), home.y() + 1.6, home.z(), 5);
            if (on == null || Math.abs(on.ny()) > 0.5) {
                down = true;
                wings = false;
                yaw = home.along();
                return settle(home.x(), home.y() + BIG * 16, home.z(), 3, 5);
            }
            sits(on);
            return true;
        }
        double c = Math.cos(home.along());
        double s = Math.sin(home.along());
        for (int i = 0; i < 40; i++) {
            // Beside the real ones, about as high.
            double aside = (slot == 0 ? 1 : -1) * (home.dice(5) * 2 + 1 + i * 0.5) * (i % 3 == 2 ? -1 : 1);
            double py = home.y() + (random.nextDouble() - 0.4) * (5 + i * 0.3);
            // The wall of the tree is never quite where it was grown to be.
            double in = 3 + i % 10 * 3;
            Hold h = Hold.onto(pit, home.x() + c * in - s * aside, py, home.z() + s * in + c * aside, -c, 0, -s, in + 22);
            if (h != null && free(h)) {
                sits(h);
                return true;
            }
        }
        return false;
    }

    /** Whether there is room for all of it at a place on the wall, and to stand on it. */
    private boolean free(Hold h) {
        if (Math.abs(h.ny()) > 0.45) {
            return false;
        }
        double l = Math.hypot(h.nx(), h.nz());
        double c = h.nx() / l;
        double s = h.nz() / l;
        int stuck = 0; // some of it may be grown into the bark
        for (double out = 0.6; out < 2.6; out += 0.6) {
            for (double a = -1.6; a <= 1.6; a += 0.8) {
                for (double up = -1.1; up < 2.3; up += 0.8) {
                    if (pit.blocked(h.x() + c * out - s * a, h.y() + up, h.z() + s * out + c * a) && (out > 1.5 || ++stuck > 5)) {
                        return false;
                    }
                }
            }
        }
        for (Mob m : pit.mobs()) {
            if (m != this && m instanceof FalseShelf && far(m.x - h.x(), m.y - h.y(), m.z - h.z()) < 5) {
                return false;
            }
        }
        return true;
    }

    private void sits(Hold h) {
        on = h;
        x = wasX = h.x();
        y = wasY = h.y();
        z = wasZ = h.z();
        yaw = wasYaw = Math.atan2(h.nz(), h.nx());
    }

    /** Whoever stands on it. */
    private Quarry stood() {
        for (Quarry q : pit.quarries) {
            if (!q.there()) {
                continue;
            }
            double dx = q.x() - x;
            double dz = q.z() - z;
            double h = back(Math.sin(yaw) * dx - Math.cos(yaw) * dz, Math.cos(yaw) * dx + Math.sin(yaw) * dz);
            if (!Double.isNaN(h) && Math.abs(q.y() - y - h) < 0.35) {
                return q;
            }
        }
        return null;
    }

    @Override
    double back(double left, double ahead) {
        double u = left / scale / SplinterBodies.SHELF_X;
        double v = Math.max(0, ahead) / scale / SplinterBodies.SHELF_Z;
        double r = u * u + v * v;
        return r > 0.95 || ahead < -0.4 || dead || down && !pit.pictured() ? Double.NaN : 5.4 * scale * Math.sqrt(1 - r);
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        if (does == Does.WAITS && d < 30) { // the wood under it jumped: it goes somewhere else
            does = Does.CLIMBS;
            goes();
        }
    }

    @Override
    void lives(float dt) {
        wasClaws = claws;
        left -= dt;
        nips = Math.max(0, nips - dt * 3);
        breath += dt * (does == Does.WAITS ? 0.9f : 2.4f);
        food = Math.min(1, food + (float) pit.shoal(x, y, z) * dt * 0.004f); // what comes to roost on it
        Quarry q = stood();
        sags += ((q != null ? 1 : 0) - sags) * Math.min(1, dt * 6);
        Quarry of = q != null ? q : does == Does.PINCHES ? nearest(1.9) : null;
        if (of != null) {
            double dx = of.x() - x;
            double dz = of.z() - z;
            float k = Math.min(1, dt * 5);
            feetX += ((float) Math.clamp((Math.sin(yaw) * dx - Math.cos(yaw) * dz) / scale, -11, 11) - feetX) * k;
            feetZ += ((float) Math.clamp((Math.cos(yaw) * dx + Math.sin(yaw) * dz) / scale, 8, 21) - feetZ) * k;
        }
        float up = 0;
        switch (does) {
            case WAITS -> {
                if (q != null) {
                    does = Does.FEELS;
                    left = 0.85f;
                    q.meets(creature(), false);
                    pit.sound(Sound.CREAK, this, 0.7f, 0.7f);
                }
                Quarry near = nearest(1.7);
                if (q == null && near != null && afraid > 0) {
                    q = near;
                    does = Does.FEELS;
                    left = 0.5f;
                }
            }
            case FEELS -> {
                up = 1;
                if (left <= 0) {
                    does = Does.PINCHES;
                    left = 5;
                    pit.sound(Sound.CRAB_CLATTER, this, 1, 0.8f);
                }
            }
            case PINCHES -> {
                up = 1;
                if (nips <= 0) {
                    Quarry it = q != null ? q : nearest(1.9);
                    if (it != null) {
                        nips = 3.2f; // about one a second
                        wasClaws = claws;
                        pit.sound(Sound.CRAB_PINCH, this, 1, 0.8f);
                        pit.hit(this, it, PINCH);
                        it.hauled(0, -0.5f, 0, 0.35f);
                        shows(18);
                        left = Math.max(left, 1.5f);
                    } else if (left < 3.6) {
                        does = Does.CLIMBS; // got off again: this place is no good any more
                        goes();
                    }
                }
                if (left <= 0) {
                    does = Does.CLIMBS;
                    goes();
                }
            }
            case CLIMBS -> climbs(dt);
        }
        claws += (up - claws) * Math.min(1, dt * (up > claws ? 3.2f : 5));
        if (down) {
            if (does == Does.CLIMBS) {
                does = Does.WAITS;
            }
            stand();
        }
    }

    /** Somewhere else on the wall, a good way from here. */
    private void goes() {
        left = 9;
        double a = random.nextDouble() * 6.28;
        double tx = -Math.sin(yaw);
        double tz = Math.cos(yaw);
        double d = 7 + random.nextDouble() * 6;
        goX = x + tx * Math.cos(a) * d;
        goY = y + Math.sin(a) * d;
        goZ = z + tz * Math.cos(a) * d;
    }

    private void climbs(float dt) {
        if (on == null) {
            does = Does.WAITS;
            return;
        }
        double step = 2.6 * lame() * dt;
        Hold h = on.on(pit, goX - x, goY - y, goZ - z, Math.max(0.05, step));
        walk += dt * 9;
        if (h != null) {
            on = h;
            x += (h.x() - x) * Math.min(1, dt * 14);
            y += (h.y() - y) * Math.min(1, dt * 14);
            z += (h.z() - z) * Math.min(1, dt * 14);
            if (Math.abs(h.ny()) < 0.7) {
                yaw += Math.clamp(Math.IEEEremainder(Math.atan2(h.nz(), h.nx()) - yaw, 2 * Math.PI), -dt * 4, dt * 4);
            }
        }
        if (random.nextFloat() < dt * 2.5f) {
            pit.sound(Sound.CRAB_CLATTER, this, 0.4f, 0.9f + random.nextFloat() * 0.3f);
        }
        if (h == null || left <= 0 || far(goX - x, goY - y, goZ - z) < 1.5) {
            if (h == null || !free(on)) {
                goes();
                left = 4;
                if (random.nextInt(4) != 0) {
                    return;
                }
            }
            does = Does.WAITS;
        }
    }

    /** What stays in its hold on the wall doesn't fall. */
    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        afraid = 5;
        if (does == Does.WAITS && !down) {
            if (by != null && away(by) < 2.4) {
                does = Does.PINCHES;
                left = 3;
            } else {
                does = Does.CLIMBS;
                goes();
            }
        }
    }

    @Override
    void pushed(double dx, double dz, float how) {
        if (down) {
            super.pushed(dx, dz, how);
        }
    }

    @Override
    boolean hunts() {
        return false;
    }

    @Override
    Creature creature() {
        return Creature.FALSE_SHELF;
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
    float loud() {
        return does == Does.WAITS ? 0 : 1;
    }

    @Override
    float tough() {
        return 60;
    }

    @Override
    float weight() {
        return 2.2f;
    }

    @Override
    float wide() {
        return 1;
    }

    @Override
    float tall() {
        return 0.6f;
    }

    @Override
    float reach() {
        return 3.4f;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    Sound voice() {
        return Sound.CRAB_CLATTER;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.FUNG_A, Inks.FUNG_B, Inks.FUNGRIM};
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        float breathes = (float) Math.sin(breath) * 0.012f;
        Affine b = fallen(rig.at[0].stand((float) (mix(wasX, x, alpha) - cx), (float) (mix(wasY, y, alpha) - cy), (float) (mix(wasZ, z, alpha) - cz), (float) turned(wasYaw, yaw, alpha), scale), 5);
        b.move(0, 0, 6).pitch(breathes * 1.4f + 0.09f * sags).scale(1 + breathes);
        float c = wasClaws + (claws - wasClaws) * alpha;
        float snap = Math.clamp(nips - 2.2f, 0, 1);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            // Out from under the rim, up round it and down on the feet from outside, one from each side; and shut.
            float over = 0.29f + (float) Math.acos(Math.clamp((feetZ - 23) / 19.8f, -0.95f, 0));
            rig.joint(SplinterBodies.CLAW + i).move(feetX * 0.55f * c, -4 * c, 7 * Math.min(1, c * 2)).pitch(-over * c).turn(s * 0.35f * c * (1 - snap));
            rig.joint(SplinterBodies.NIP + i).pitch(0.75f * c * (1 - snap));
            rig.joint(SplinterBodies.EYES + i).pitch(0.15f - 0.75f * c + 0.1f * (float) Math.sin(t * 1.3 + i * 2));
        }
        for (int k = 0; k < 6; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            float w = does == Does.CLIMBS ? 0.4f * (float) Math.sin(walk + k * 2.1) : 0;
            rig.joint(SplinterBodies.CRAB_LEG + k).turn(s * w).pitch(w * 0.5f);
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(PINCH);
    }
}
