package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Footing;
import com.example.abyss.life.Hide;
import com.example.abyss.life.Touch;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * A trundler: as large as a cart, and slower. It grazes the frost off the stones between the gorges, on fourteen short legs, with a slice of shell on each piece of its
 * back. When something comes near it shuts, and then it is a ball, and there is nothing on the Cloud Floor that could bite that open. That was enough for a very long
 * time. But a ball rolls, and what doesn't stand can be moved, and the {@link Heeler}s have learnt where to.
 */
final class Trundler extends Deep {

    private static final Anatomy BODY = CloudBodies.trundler();
    static final Attack ROLLS = new Attack("rolls over", Cut.Way.WEIGHT, false, 0, 1.1f, false, 7, Attack.Stopped.SLOWED, true, "It came down the slope at you, and you stood there.");
    /** From how high it has to fall to break. */
    private static final double BREAKS = 9;
    private static final double GRAVITY = 24;

    private enum Does {GRAZES, WALKS, FREEZES, SHUT, ROLLS}

    private Does does = Does.GRAZES;
    private float left;
    private double toX;
    private double toZ;
    private float shut;
    private float shutWas;
    private float spin;
    private float spinWas;
    private float steps;
    private boolean air;
    private double fellY;
    private float quiet;
    private float hits;
    private float grinds;
    private float cracks;

    Trundler(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, slot == 0 ? 1 / 14f : 1 / 17f);
        left = random.nextFloat() * 5;
        toX = home.x();
        toZ = home.z();
    }

    @Override
    boolean place() {
        for (int i = 0; i < 12; i++) {
            double a = random.nextDouble() * 6.28;
            double r = i * 0.7 + 3 * slot;
            if (settle(home.x() + Math.cos(a) * r, home.y(), home.z() + Math.sin(a) * r, 5, 9) && (pit.pictured() || canStep())) {
                return true;
            }
        }
        return super.place();
    }

    private double round() {
        return CloudBodies.TRUN_ROUND * scale;
    }

    boolean isShut() {
        return shut > 0.7f;
    }

    /** Something is near that it would rather be shut for. */
    @Override
    void minds() {
        super.minds();
        boolean near = afraid > 0;
        for (Mob m : pit.mobs()) {
            near |= !m.dead && !m.gone() && far(m) < (does == Does.SHUT || does == Does.ROLLS ? 9 : 7) && Web.eats(m.creature(), Creature.TRUNDLER);
        }
        Quarry q = nearest(shut > 0.5f ? 7 : 5);
        near |= q != null && (q.speed() > 0.6 || away(q) < 3 || shut > 0.5f);
        if (near) {
            if (does != Does.SHUT && does != Does.ROLLS) {
                does = Does.SHUT;
                pit.sound(Sound.CRAB_CLATTER, this, 0.8f, 0.6f);
                shows(30);
            }
            quiet = 0;
        } else if (nearest(16) != null && nearest(16).speed() > 1 && does == Does.WALKS) {
            does = Does.FREEZES; // it might not have been seen
            left = 3;
        }
    }

    @Override
    void lives(float dt) {
        left -= dt;
        quiet += dt;
        switch (does) {
            case GRAZES -> {
                stand();
                if (left <= 0) {
                    does = Does.WALKS;
                    left = 4 + random.nextFloat() * 8;
                    double a = random.nextDouble() * 6.28;
                    toX = home.x() + Math.cos(a) * (3 + 9 * random.nextDouble());
                    toZ = home.z() + Math.sin(a) * (3 + 9 * random.nextDouble());
                    if (away(home.x(), home.z()) > 40) { // it was rolled off somewhere: it lives here now
                        toX = x + Math.cos(a) * 8;
                        toZ = z + Math.sin(a) * 8;
                    }
                }
            }
            case WALKS -> {
                go(toX, toZ, 0.9f);
                if (left <= 0 || away(toX, toZ) < 1 || stuckFor > 1) {
                    stuckFor = 0;
                    does = Does.GRAZES;
                    left = 5 + random.nextFloat() * 14;
                }
            }
            case FREEZES -> {
                stand();
                if (left <= 0) {
                    does = Does.GRAZES;
                    left = 2;
                }
            }
            case SHUT, ROLLS -> {
                stand();
                if (quiet > 6 && !air && Math.hypot(vx, vz) < 0.2) {
                    does = Does.GRAZES;
                    left = 4;
                    pit.sound(Sound.CRAB_CLATTER, this, 0.4f, 0.8f);
                }
            }
        }
    }

    /** Somebody, or something, has got it moving. @param up how much of that lifts it: over a ledge */
    void kicked(double dx, double dz, float how, float up) {
        double d = Math.max(1e-3, Math.hypot(dx, dz));
        vx += (float) (dx / d * how);
        vz += (float) (dz / d * how);
        if (!air && up > 0) {
            air = true;
            vy = up;
            fellY = y;
            y += 0.02;
        }
        does = Does.ROLLS;
        quiet = 0;
        pit.keeper.sound(Sound.THUD, x, y + 0.6, z, 0.7f, 1.3f);
        pit.bits.burst(x - dx / d * round(), y + round(), z - dz / d * round(), crumbs(), 5, 1.6f, random);
    }

    /** Something leans on it, that way; what it rolls to either side of that is held. */
    void shoved(double dx, double dz, float how) {
        if (shut < 0.6f || air) {
            return;
        }
        double along = vx * dx + vz * dz;
        double side = (-vx * dz + vz * dx) * (1 - Math.min(1, how * 0.5));
        along = along < 3 ? along + how : along;
        vx = (float) (along * dx - side * dz);
        vz = (float) (along * dz + side * dx);
        quiet = 0;
    }

    // ------------------------------------------------------------------ as a ball

    @Override
    boolean drifts(float dt) {
        if (dead || shut < 0.6f && !air || pit.world == null) {
            return super.drifts(dt);
        }
        if (falls) {
            falls = false; // whatever threw it: from here on it falls as a ball
            air = true;
            fellY = y;
        }
        rolls(dt);
        return true;
    }

    private double ground(double px, double pz) {
        return Footing.ground(pit.world, px, y, pz, 1, 2);
    }

    /** What a ball of its size rests on there: a crack that is narrower than that doesn't swallow it. */
    private double rests(double px, double pz) {
        double best = Footing.ground(pit.world, px, y, pz, 1, 1);
        double d = round() * 0.62;
        for (int i = 0; i < 4; i++) {
            double g = Footing.ground(pit.world, px + (i == 0 ? d : i == 1 ? -d : 0), y, pz + (i == 2 ? d : i == 3 ? -d : 0), 1, 1) - round() * 0.215;
            if (!Double.isNaN(g) && (Double.isNaN(best) || g > best)) {
                best = g;
            }
        }
        return best;
    }

    private void rolls(float dt) {
        vx += kickTaken(true);
        vz += kickTaken(false);
        double r = round();
        // Whoever leans on it moves it.
        for (Quarry q : pit.quarries) {
            double dx = x - q.x();
            double dz = z - q.z();
            double d = Math.hypot(dx, dz);
            if (!q.there() || d > r + 0.35 || d < 1e-3 || Math.abs(q.y() - y) > r * 1.6) {
                continue;
            }
            double to = -(vx * dx + vz * dz) / d;
            if (to > 3.2 && hits <= 0) {
                hits = 1.2f;
                if (pit.hit(this, q, ROLLS)) {
                    vx *= 0.6f;
                    vz *= 0.6f;
                }
            } else {
                double push = 3 + 5 * q.speed();
                vx += (float) (dx / d * push * dt);
                vz += (float) (dz / d * push * dt);
            }
            double nx = x + dx / d * (r + 0.35 - d) * Math.min(1, dt * 9);
            double nz = z + dz / d * (r + 0.35 - d) * Math.min(1, dt * 9);
            if (!pit.blocked(nx, y + 1.1, nz)) {
                x = nx;
                z = nz;
            }
        }
        hits = Math.max(0, hits - dt);
        double speed = Math.hypot(vx, vz);
        double nx = x + vx * dt;
        double nz = z + vz * dt;
        if (pit.missing(nx, y, nz)) {
            vx = vz = 0;
            return;
        }
        if (speed > 0.02) {
            double ux = vx / speed;
            double uz = vz / speed;
            double g = ground(nx + ux * r * 0.55, nz + uz * r * 0.55);
            boolean wall = pit.blocked(nx + ux * r * 0.8, y + 1.3, nz + uz * r * 0.8) || !Double.isNaN(g) && g > y + 0.6 && speed < 2.6;
            if (wall) {
                if (speed > 2) {
                    pit.keeper.sound(Sound.THUD, x, y + 0.6, z, (float) Math.min(1, speed / 7), 1.1f);
                }
                vx *= -0.3f;
                vz *= -0.3f;
                nx = x;
                nz = z;
            } else if (!Double.isNaN(g) && g > y + 0.6) {
                vx *= 1 - 2.5f * dt; // up over a step
                vz *= 1 - 2.5f * dt;
            }
            yaw += Math.clamp(Math.IEEEremainder(Math.atan2(vz, vx) - yaw, 2 * Math.PI), -7 * dt * Math.min(1, speed), 7 * dt * Math.min(1, speed));
            spin += (float) (speed / r * dt * Math.cos(Math.IEEEremainder(Math.atan2(vz, vx) - yaw, 2 * Math.PI)));
            grinds -= dt * (float) speed;
            if (grinds <= 0 && !air && speed > 0.8) {
                grinds = 1.1f;
                pit.keeper.sound(Sound.STEP_STONE, x, y, z, (float) Math.min(0.9, 0.25 + speed / 9), 0.6f);
            }
        }
        x = nx;
        z = nz;
        double g = rests(x, z);
        if (!air && Double.isNaN(g)) {
            air = true;
            fellY = y;
            vy = 0;
        }
        if (air) {
            vy -= (float) (GRAVITY * dt);
            double ny = y + vy * dt;
            if (pit.missing(x, ny, z)) {
                if (fellY - y > 60) {
                    pit.lost(this);
                }
                return;
            }
            g = Footing.ground(pit.world, x, Math.max(ny, y - 1), z, 1, 1);
            if (vy < 0 && !Double.isNaN(g) && ny <= g) {
                double far = fellY - g;
                y = g;
                air = false;
                pit.keeper.sound(Sound.THUD, x, y, z, (float) Math.min(1, 0.3 + far / 10), 0.8f);
                if (far > 3.5) {
                    cracks += (float) ((far - 3) / (BREAKS - 3)); // and what is cracked breaks sooner
                    pit.bits.burst(x, y + 0.3, z, crumbs(), 10, 2.5f, random);
                    if (cracks >= 1) {
                        breaks();
                        return;
                    }
                }
                vx *= 0.7f;
                vz *= 0.7f;
                if (vy < -5) {
                    vy *= -0.28f;
                    air = true;
                    fellY = y;
                    y += 0.02;
                }
                return;
            }
            y = ny;
            if (fellY - y > 260) {
                pit.lost(this);
            }
            return;
        }
        y += (g - y) * Math.min(1, dt * 12);
        // Downhill it goes by itself, and what doesn't fit under it is downhill as well.
        double sx = slope(g, 1.1, 0);
        double sz = slope(g, 0, 1.1);
        vx += (float) (-sx * 6.5 * dt);
        vz += (float) (-sz * 6.5 * dt);
        double steep = Math.hypot(sx, sz);
        float drag = 1 - (steep > 0.3 ? 0.25f : 0.55f) * dt;
        vx *= drag;
        vz *= drag;
        if (speed < 0.25 && steep < 0.3) {
            vx *= 0.85f;
            vz *= 0.85f;
        }
        if (speed > 0.5) {
            does = Does.ROLLS;
        } else if (does == Does.ROLLS) {
            does = Does.SHUT;
        }
    }

    private double slope(double g, double dx, double dz) {
        double a = ground(x + dx, z + dz);
        double b = ground(x - dx, z - dz);
        // Over an edge there is nothing; against a wall there is no way.
        a = Double.isNaN(a) ? pit.blocked(x + dx, y + 1.1, z + dz) ? g + 1 : g - 2 : a;
        b = Double.isNaN(b) ? pit.blocked(x - dx, y + 1.1, z - dz) ? g + 1 : g - 2 : b;
        double s = (a - b) / 2.2;
        return Math.abs(s) < 0.4 ? 0 : s; // one block's step doesn't set it off
    }

    /** It wasn't made for that. */
    private void breaks() {
        pit.bits.burst(x, y + round(), z, crumbs(), 40, 5, random);
        pit.keeper.sound(Sound.SHELL_CRACKS, x, y + 0.5, z, 1, 0.6f);
        vx = vz = vy = 0;
        hurt(tough() + 1, 0, 0, null);
    }

    @Override
    void follows(float dt) {
        shutWas = shut;
        spinWas = spin;
        boolean in = does == Does.SHUT || does == Does.ROLLS || air;
        shut += Math.clamp((dead ? 0.35f : in ? 1 : 0) - shut, -dt * (dead ? 5 : 0.9f), dt * 4.2f);
        if (!in && !dead && shut > 0) {
            // On to its feet again, the short way round.
            double off = Math.IEEEremainder(spin, 2 * Math.PI);
            spin -= (float) (off * Math.min(1, dt * 5));
        }
        steps += (float) (Math.hypot(vx, vz) * dt * 5.5 / Math.max(0.5, scale * 14));
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        does = Does.SHUT;
        quiet = 0;
        afraid = Math.max(afraid, 8);
    }

    @Override
    void scared(double fx, double fy, double fz, float seconds) {
        super.scared(fx, fy, fz, seconds);
        if (does != Does.ROLLS) {
            does = Does.SHUT;
        }
        quiet = 0;
    }

    /** Shut, there is nothing of it to be got at but shell. */
    @Override
    public Hide hide(Touch.Spot s) {
        return shut > 0.7f && !dead ? Hide.SHELL : super.hide(s);
    }

    @Override
    Creature creature() {
        return Creature.TRUNDLER;
    }

    @Override
    float sight() {
        return 14;
    }

    @Override
    float ears() {
        return 12;
    }

    @Override
    float wary() {
        return 12;
    }

    @Override
    float tough() {
        return 170;
    }

    @Override
    float weight() {
        return 5;
    }

    @Override
    float wide() {
        return (float) round() * 0.92f;
    }

    @Override
    float tall() {
        return 21 * scale;
    }

    @Override
    float reach() {
        return 2.4f;
    }

    @Override
    double turns() {
        return 0.9;
    }

    @Override
    int[] crumbs() {
        return Bits.PLATES;
    }

    @Override
    Sound voice() {
        return Sound.HURT_SMALL;
    }

    @Override
    List<Item> leaves() {
        return List.of(one(Kind.MEAT), one(Kind.MEAT));
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    boolean busy() {
        return does == Does.ROLLS;
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        float s = shutWas + (shut - shutWas) * alpha;
        float round = s * s * (3 - 2 * s);
        float high = CloudBodies.TRUN_HIGH + (CloudBodies.TRUN_ROUND - CloudBodies.TRUN_HIGH) * round;
        Affine b = rig.at[0].stand((float) (mix(wasX, x, alpha) - cx), (float) (mix(wasY, y, alpha) - cy), (float) (mix(wasZ, z, alpha) - cz), (float) turned(wasYaw, yaw, alpha), scale);
        float bob = 0.5f * (float) Math.sin(steps * 2) * (1 - round);
        if (dead) {
            fallen(b, 6);
        }
        b.move(0, high + bob, 0).pitch(spinWas + (spin - spinWas) * alpha);
        boolean grazes = does == Does.GRAZES && !dead;
        for (int k = 1; k < CloudBodies.TRUN_PIECES; k++) {
            float wave = 0.05f * (float) Math.sin(steps * 2 - k * 0.9) * (1 - round);
            float bend = CloudBodies.TRUN_SHUTS * round * (k <= 3 ? 1 : -1);
            rig.joint(k).pitch(bend + wave + (k == CloudBodies.TRUN_HEAD && grazes ? 0.1f + 0.06f * (float) Math.sin(t * 3.1) : 0));
        }
        for (int i = 0; i < CloudBodies.TRUN_PIECES * 2; i++) {
            int p = i / 2;
            float z = CloudBodies.middle(p) / CloudBodies.TRUN_LONG;
            Affine l = rig.joint(CloudBodies.TRUN_LEG + i);
            float w = steps * 4 - z * 1.1f + (i % 2) * 3.14f;
            if (round > 0.9f) {
                l.hide();
            } else {
                l.pitch(0.55f * (float) Math.sin(w) * (1 - round)).scale(1 - 0.5f * round);
            }
        }
        for (int i = 0; i < 2; i++) {
            Affine f = rig.joint(CloudBodies.TRUN_FEEL + i);
            if (round > 0.5f) {
                f.hide();
            } else {
                f.turn((i == 0 ? 1 : -1) * 0.25f * (float) Math.sin(t * 2.3 + i)).pitch(0.3f * (float) Math.sin(t * 3.7 + i * 1.7));
            }
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(ROLLS);
    }
}
