package com.example.abyss.mob;

import com.example.abyss.life.Cut;
import java.util.List;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Hide;
import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Footing;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.sound.Sound;

/**
 * Cliff terns: a colony on a ledge, each pair with its nest. Whoever comes near is screamed at first, for long enough to turn round, and then they come down
 * one after another, on whatever of somebody is highest. It is no more than a peck; but there are a dozen of them. A pick held over the head keeps them off, and
 * at night they sleep, unless a light falls on them.
 */
final class Tern extends Mob {

    private static final Figure FIGURE = Bodies.tern();
    private final Rig rig = new Rig(FIGURE, Bodies.ON_TERN);
    private static final Figure NEST = nest();
    private static final float WARNS = 15;
    private static final float DIVES = 9.5f;

    private enum Does {SITS, FLIES, DIVES, CLIMBS, LANDS}

    private Does does = Does.SITS;
    private float left;
    private float asks;
    private float beat;
    private float bank;
    private double nestX;
    private double nestY;
    private double nestZ;
    private final float scale;
    private Quarry at;
    private boolean pecked;
    private final double round;
    private double turn;
    private float spread;

    Tern(Pit pit, Home home, int slot) {
        super(pit, home, slot);
        scale = Bodies.UNIT * 0.5f * size;
        round = 5 + random.nextDouble() * 6;
        turn = random.nextDouble() * 6.28;
        left = random.nextFloat() * 20;
    }

    private static Figure nest() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        for (int i = 0; i < 34; i++) {
            float a = i * 0.61f;
            float r = 9 + Sculpt.hash(i, 1, 1) * 4;
            float y = 1 + Sculpt.hash(i, 2, 1) * 2;
            q.put(Sculpt.rod((float) Math.cos(a) * r, y, (float) Math.sin(a) * r, (float) Math.cos(a + 0.7f) * r, y * 0.6f, (float) Math.sin(a + 0.7f) * r, 0.9f, 0.7f), i % 3 == 0 ? 0xd8ccb0 : 0xa88848);
        }
        for (int i = 0; i < 3; i++) {
            float x = (float) Math.cos(i * 2.1) * 3.2f;
            float z = (float) Math.sin(i * 2.1) * 3.2f;
            q.put(Sculpt.egg(x, 2.2f, z, 2.4f, 2.2f, 3), (px, py, pz) -> Sculpt.noise(px, py, pz) > 0.66f ? 0x8a6d4c : 0xefe3c8);
        }
        return q.finish(1 / 48f / Bodies.UNIT);
    }

    /** Finds a place for its nest. */
    boolean nests() {
        for (int i = 0; i < 14; i++) {
            double a = random.nextDouble() * 6.28;
            double d = 0.8 + random.nextDouble() * 4.6;
            double px = home.x() + Math.cos(a) * d;
            double pz = home.z() + Math.sin(a) * d;
            double g = Footing.ground(pit.world, px, home.y(), pz, 5, 9);
            if (!Double.isNaN(g)) {
                nestX = px;
                nestY = g;
                nestZ = pz;
                sit();
                wasX = x;
                wasY = y;
                wasZ = z;
                return true;
            }
        }
        return false;
    }

    private void sit() {
        does = Does.SITS;
        x = nestX;
        y = nestY + 0.05;
        z = nestZ;
        vx = vy = vz = 0;
        wings = true;
        left = 8 + random.nextFloat() * 25;
    }

    @Override
    Creature creature() {
        return Creature.CLIFF_TERN;
    }

    @Override
    float tough() {
        return 12;
    }

    @Override
    float weight() {
        return 0.3f;
    }

    @Override
    float wide() {
        return 0.24f;
    }

    @Override
    float tall() {
        return 0.4f;
    }

    @Override
    float reach() {
        return 1;
    }

    @Override
    void live(float dt) {
        left -= dt;
        asks -= dt;
        scared = Math.max(0, scared - dt);
        boolean flies = does != Does.SITS;
        spread += ((flies ? 1 : 0) - spread) * Math.min(1, dt * 8);
        if (asks <= 0) {
            asks = 0.3f;
            minds();
        }
        switch (does) {
            case SITS -> {
                if (left <= 0 && !pit.night) {
                    does = Does.FLIES;
                    left = 14 + random.nextFloat() * 25;
                    vy = 2;
                }
                if (at != null) {
                    face(at.x(), at.z(), dt, 5);
                }
            }
            case FLIES -> {
                turn += dt * 7.5 / round;
                // Out over the pit; over somebody's head if there is one to be seen off.
                double cx = at != null ? at.x() : home.x() + Math.cos(home.along() + 1.57) * 6;
                double cz = at != null ? at.z() : home.z() + Math.sin(home.along() + 1.57) * 6;
                double high = at != null ? at.y() + 5.5 + slot % 4 * 0.8 : home.y() + 7 + slot % 5 * 1.4 + Math.sin(t * 0.3) * 2 + Math.min(4, scared);
                double r = at != null ? 4 + slot % 3 : round + Math.min(3, scared);
                fly(cx + Math.cos(turn) * r, high, cz + Math.sin(turn) * r, 8, 2.6f, dt);
                if (at == null && left <= 0) {
                    does = Does.LANDS;
                }
                if (at != null && left <= 0 && pit.turnOf(home, 2.1f)) {
                    does = Does.DIVES;
                    left = 1.6f;
                    pecked = false;
                    pit.sound(Sound.TERN_DIVE, this, 1, 0.95f + random.nextFloat() * 0.2f);
                }
            }
            case DIVES -> {
                if (at == null || !at.there()) {
                    climb();
                    break;
                }
                double hy = at.y() + (at.covered() ? 2.3 : 1.85);
                fly(at.x(), hy, at.z(), 14, 7, dt);
                double dx = at.x() - x;
                double dy = hy - y;
                double dz = at.z() - z;
                if (dx * dx + dy * dy + dz * dz < 0.55 && (at.covered() || dx * dx + dy * dy + dz * dz < 0.06 || gets(at, PECK, 0))) {
                    if (at.covered()) {
                        pit.sound(Sound.TERN_CLACK, this, 1, 1);
                        pit.bits.burst(x, y, z, Bits.FEATHER, 4, 1.5f, random);
                    } else {
                        pit.hit(this, at, PECK);
                    }
                    at.meets(Creature.CLIFF_TERN, true);
                    climb();
                } else if (left <= 0) {
                    climb();
                }
            }
            case CLIMBS -> {
                fly(x + vx, home.y() + 10, z + vz, 9, 3, dt);
                if (left <= 0) {
                    does = Does.FLIES;
                    left = Math.max(scared, 1 + random.nextFloat() * 2);
                }
            }
            case LANDS -> {
                fly(nestX, nestY + 0.1, nestZ, Math.min(7, 1.5 + 2 * Math.sqrt(sq(nestX - x) + sq(nestY - y) + sq(nestZ - z))), 5, dt);
                if (sq(nestX - x) + sq(nestY - y) + sq(nestZ - z) < 0.06) {
                    sit();
                }
            }
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    /** For how much longer they are up, and have no mind for anybody. */
    private float scared;

    /** Up they all go. */
    @Override
    void boom(double fx, double fy, double fz, double d) {
        at = null;
        scared = 9 + random.nextFloat() * 9;
        left = scared;
        if (does == Does.SITS || does == Does.LANDS) {
            does = Does.FLIES;
            vy = 4;
            vx = (float) (x - fx) / (float) Math.max(1, d) * 4;
            vz = (float) (z - fz) / (float) Math.max(1, d) * 4;
        } else if (does == Does.DIVES) {
            climb();
        }
        pit.sound(Sound.TERN_SCREAM, this, 1, 1 + random.nextFloat() * 0.3f);
    }

    private void climb() {
        does = Does.CLIMBS;
        left = 1.3f;
        vy = 5;
    }

    private void fly(double tx, double ty, double tz, double speed, float quick, float dt) {
        double dx = tx - x;
        double dy = ty - y;
        double dz = tz - z;
        double d = Math.max(0.05, Math.sqrt(dx * dx + dy * dy + dz * dz));
        float k = Math.min(1, dt * quick);
        vx += (float) (dx / d * speed - vx) * k;
        vy += (float) (dy / d * speed - vy) * k;
        vz += (float) (dz / d * speed - vz) * k;
        double nx = x + vx * dt;
        double ny = y + vy * dt;
        double nz = z + vz * dt;
        if (pit.blocked(nx, ny, nz) && does != Does.LANDS) {
            // Off the rock, and up.
            vx = -vx * 0.6f;
            vz = -vz * 0.6f;
            vy = Math.max(vy, 3);
        } else {
            x = nx;
            y = ny;
            z = nz;
        }
        if (vx * vx + vz * vz > 0.05f) {
            double to = Math.atan2(vz, vx);
            double by = Math.IEEEremainder(to - yaw, 2 * Math.PI);
            yaw += Math.clamp(by, -dt * 7, dt * 7);
            bank += ((float) Math.clamp(by * 1.6, -1, 1) - bank) * Math.min(1, dt * 5);
        }
        beat += dt * (vy > -1 ? 21 : 7);
    }

    /** Whether somebody is near the nests. */
    private void minds() {
        if (scared > 0) {
            if (random.nextInt(6) == 0) {
                pit.sound(Sound.TERN_SCREAM, this, 0.7f, 0.95f + random.nextFloat() * 0.35f);
            }
            return;
        }
        Quarry q = nearest(WARNS + 6);
        double d = q == null ? 99 : Math.sqrt(sq(q.x() - home.x()) + sq((q.y() - home.y()) * 1.4) + sq(q.z() - home.z()));
        boolean wakes = true;
        if (pit.night && at == null) {
            // Asleep: a light wakes them, or a noise, or a foot between the nests.
            wakes = q != null && (q.glare() > 0 && d < 9 || d < 2.2) || pit.heard(this, 1, 16) != null;
        }
        if (q == null || d > WARNS + (at != null ? 4 : 0) || !wakes || !pit.clear(home.x(), home.y() + 1.5, home.z(), q.x(), q.y() + 1.6, q.z())) {
            if (at != null) {
                at = null;
                left = 2 + random.nextFloat() * 6;
                if (does == Does.FLIES) {
                    does = pit.night ? Does.LANDS : Does.FLIES;
                }
            }
            return;
        }
        if (at == null) {
            at = q;
            q.meets(Creature.CLIFF_TERN, false);
        }
        if (does == Does.SITS && left > 0) {
            does = Does.FLIES;
            vy = 3;
        }
        // Only screaming, up to where they are near enough to be dangerous to the eggs.
        left = d < DIVES ? Math.min(left, 2.4f) : Math.max(left, 2.4f);
        if (random.nextInt(4) == 0) {
            pit.sound(Sound.TERN_SCREAM, this, 0.8f, 0.9f + random.nextFloat() * 0.3f);
        }
    }

    @Override
    void struck(Quarry by, float harm) {
        climb();
    }

    @Override
    public void dies(Quarry by) {
        wings = false;
        falls = true;
    }

    @Override
    Sound voice() {
        return Sound.TERN_SCREAM;
    }

    @Override
    int[] crumbs() {
        return Bits.FEATHER;
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    Figure figure() {
        return FIGURE;
    }

    @Override
    int[] coat() {
        return FIGURE.colours();
    }

    @Override
    void show(Stage stage, double cx, double cy, double cz, float alpha, boolean shines) {
        super.show(stage, cx, cy, cz, alpha, shines);
        if (slot % 2 == 0) {
            float px = (float) (nestX - cx);
            float py = (float) (nestY - cy);
            float pz = (float) (nestZ - cz);
            float d2 = px * px + py * py + pz * pz;
            if (d2 < 70 * 70) {
                Affine[] a = {new Affine().stand(px, py, pz, slot * 1.7f, Bodies.UNIT * 0.62f)};
                stage.add(NEST, NEST.colours(), Stage.lod((float) Math.sqrt(d2)), a, open, px, py, pz, 0.6f);
            }
        }
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        boolean air = spread > 0.4f && !dead;
        float climb = air ? (float) Math.atan2(vy, Math.max(1, Math.hypot(vx, vz))) : 0;
        Affine b = rig.at[0].stand((float) (mix(wasX, x, alpha) - cx), (float) (mix(wasY, y, alpha) - cy), (float) (mix(wasZ, z, alpha) - cz), (float) turned(wasYaw, yaw, alpha), scale);
        fallen(b, 8).move(0, 9, 0).pitch(-climb).roll(air ? bank * 0.9f : 0);
        rig.joint(Bodies.BIRD_HEAD).pitch(climb * 0.4f).turn(air ? 0 : 0.6f * (float) (Math.sin(t * 0.9) * Math.sin(t * 0.37)));
        boolean dives = does == Does.DIVES;
        float lift = dives ? 0.55f : 0.15f + 0.8f * (float) Math.sin(beat);
        float tip = dives ? -0.2f : -0.2f + 0.7f * (float) Math.sin(beat - 0.9f);
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            Affine w = rig.joint(Bodies.ARM + k).turn(dives ? -s * 0.75f : 0).roll(s * lift);
            Affine h = rig.joint(Bodies.TIP + k).turn(dives ? -s * 0.4f : 0).roll(s * tip);
            if (!air) {
                w.hide();
                h.hide();
            }
        }
        Affine folded = rig.joint(Bodies.FOLDED);
        if (air) {
            folded.hide();
        }
        return rig;
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    private static final Attack PECK = new Attack("peck", Cut.Way.POINT, false, Bodies.BIRD_HEAD, 0.12f, true, 0.6f, Attack.Stopped.TURNED, false, "The terns pecked you to the ground.");

    @Override
    public Hide hide(Touch.Spot s) {
        return Hide.FEATHERS;
    }

    @Override
    public int part(int joint) {
        return joint == Bodies.BIRD_HEAD ? HEAD : joint >= Bodies.ARM && joint < Bodies.FOLDED ? WINGS + (joint - Bodies.ARM) % 2 : TRUNK;
    }

    /** A wing comes off at the shoulder or in its middle. */
    @Override
    public int[] hangs(int joint) {
        return joint == Bodies.BIRD_HEAD ? new int[]{joint} : joint >= Bodies.ARM && joint < Bodies.TIP ? new int[]{joint, joint + 2} : joint >= Bodies.TIP && joint < Bodies.FOLDED ? new int[]{joint} : null;
    }

    @Override
    public int holds(int joint) {
        return joint >= Bodies.TIP && joint < Bodies.FOLDED ? joint - 2 : 0;
    }

    @Override
    public void thrown(int part, float left, float ahead, float how) {
        rocked(left, ahead, how);
    }

    @Override
    public void reels() {
        rocked((float) Math.sin(t * 8), 0, 0.1f);
    }

    @Override
    public float lame() {
        return 1;
    }

    /** Nothing so small lives on without a wing. */
    @Override
    public void maimed(Quarry by) {
        hurt(tough(), 0, 0, by);
    }

    @Override
    public boolean knows(Quarry q) {
        return at == q || does != Does.SITS;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(PECK);
    }
}
