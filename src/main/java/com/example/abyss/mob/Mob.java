package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Flesh;
import com.example.abyss.life.Footing;
import com.example.abyss.life.Hide;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Touch;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;
import java.util.List;
import java.util.Random;

/**
 * Something that lives in the upper layers: where it is, how it gets about on the blocks as they are, how it is hurt and falls. What it wants is with each
 * kind of them. All of them live in ticks; nothing here knows of "the player", only of whoever is near ({@link Quarry}).
 */
abstract class Mob implements Hurtable {

    /** How fast things fall, in blocks per second squared, as for bodies. */
    private static final double GRAVITY = 22;
    private static final double[] ASIDE = {0, 0.45, 0.9, 1.4, 2, 2.7};
    /** Seconds a dead one lies there. */
    static final double LIES = 900;

    final Pit pit;
    final Home home;
    final int slot;
    final Random random;
    /** How large it is, of its kind. */
    final float size;
    float t;

    double x;
    double y;
    double z;
    double yaw;
    /** Where it was a tick ago. */
    double wasX;
    double wasY;
    double wasZ;
    double wasYaw;
    float vx;
    float vy;
    float vz;
    /** What a blow gave it, and it is losing. */
    private float kickX;
    private float kickZ;
    boolean falls;
    /** It stepped down there by itself, and minds where that leads. */
    private boolean minds;
    /** It moves by itself, through the air or up a wall: the ground has no say. */
    boolean wings;
    /** How high up it began to fall. */
    private double fellFrom = Double.NaN;
    /** The ground it stands on; its height follows that softly. */
    private double on;

    /** What it was hurt so far, in the measure of {@link com.example.abyss.item.Numbers#harm}. */
    float hurt;
    float flinch;
    /** Ticks it stands as it stood when something hit it. */
    private int holds;
    boolean dead;
    double diedAt;
    /** How far it has gone over on its side, dead, 0 to 1. */
    float over;
    /** Whether what it leaves was taken. */
    boolean stripped;
    /** How much of it is left for whatever eats of the dead, 1 for all. */
    float meat = 1;

    // Where it wants to go.
    private boolean goes;
    private double toX;
    private double toZ;
    private float fast;
    private double heading;
    private boolean headed;
    private float thinks;
    private int side = 1;
    /** How long it has got nowhere, and how often that ended in giving up. */
    private float stuck;
    int stuckFor;
    private double triedX;
    private double triedZ;

    /** Seconds it can't find its feet. */
    float dazed;
    /** What it fights over, and until when. */
    com.example.abyss.item.Loose bone;
    private double boneUntil;
    private float bites;

    float open = 1;
    private float opens;

    Mob(Pit pit, Home home, int slot) {
        this.pit = pit;
        this.home = home;
        this.slot = slot;
        random = new Random(home.seed() * 31 + slot * 7919L);
        size = 0.9f + 0.2f * random.nextFloat();
        x = home.x();
        y = home.y();
        z = home.z();
        yaw = random.nextDouble() * 6.28;
        t = random.nextFloat() * 50;
        side = random.nextBoolean() ? 1 : -1;
    }

    // ------------------------------------------------------------------ what a kind of them is

    abstract Creature creature();

    /** How much it takes to kill it, and how heavy it is: 1 for a goat. */
    abstract float tough();

    abstract float weight();

    /** Half its width and its height, in blocks: for walking under and between things, and for being hit. */
    abstract float wide();

    abstract float tall();

    /** How far from the middle of somebody its own middle stays: a long one doesn't stand in them. */
    double apart() {
        return wide() + 0.45;
    }

    /** What it does in a moment. */
    abstract void live(float dt);

    /** Holds its joints for a picture, from the camera. */
    abstract Rig pose(double cx, double cy, double cz, float alpha);

    abstract int[] coat();

    /** How far any of it is from where it stands, in blocks. */
    abstract float reach();

    /** Somebody hit it, and it lives. */
    void struck(Quarry by, float harm) {
    }

    /** Something that eats its kind is near, and it has noticed: for those who don't look about for that themselves. */
    void startled(Mob by) {
    }

    /** When the last blast was that it felt, how long until it is through to it, and where that was. */
    double boomed = -1;
    private float due;
    private double boomX;
    private double boomY;
    private double boomZ;

    /** Something went off near enough to be felt: no two of them take the same time to jump. */
    final void feels(double fx, double fy, double fz, double d) {
        due = 0.06f + (float) d / 200 + random.nextFloat() * 0.45f;
        boomX = fx;
        boomY = fy;
        boomZ = fz;
    }

    /** Powder has gone off, or the rock has come down, near enough to feel it all through, ears or none. */
    void boom(double fx, double fy, double fz, double d) {
    }

    /** A blast did for it: that is smelt a long way off. */
    boolean torn;

    /** What can be taken from it, dead. */
    List<Item> leaves() {
        return List.of();
    }

    /** What it is called when somebody can take that. */
    String taking() {
        return "take what is of use";
    }

    Sound voice() {
        return Sound.HURT_SMALL;
    }

    int[] crumbs() {
        return Bits.FUR;
    }

    /** Whether a blow can meet it as it is. */
    boolean solid() {
        return true;
    }

    /** Whether anything about it would have to be kept if nobody were near any more. */
    boolean busy() {
        return bone != null;
    }

    /** What it has of somebody else's: it stays where it lives when it goes. */
    List<Item> keeps() {
        return List.of();
    }

    /** Whether it is after somebody. */
    boolean hunts() {
        return false;
    }

    /** What it is doing, for checks. */
    abstract String doing();

    /** How many blocks up and down it goes in one step. */
    int steps() {
        return 1;
    }

    int drops() {
        return 2;
    }

    /** How far it can fall and think nothing of it. */
    int lands() {
        return 4;
    }

    void lights(com.example.abyss.light.Lights to) {
    }

    /** Where its eyes are, two times x, y and z from the camera, once it is posed; or null. */
    float[] eyes(Rig r) {
        return null;
    }

    // ------------------------------------------------------------------ time

    final void tick(float dt) {
        t += dt;
        wasX = x;
        wasY = y;
        wasZ = z;
        wasYaw = yaw;
        if (holds > 0) {
            holds--; // what hit it is still on it
            return;
        }
        steps(dt);
        flinch = Math.max(0, flinch - dt);
        settles(dt);
        opens -= dt;
        if (opens <= 0) {
            opens = 0.6f + random.nextFloat() * 0.3f;
            open = skyward();
        }
        if (dead) {
            over = Math.min(1, over + dt * 2.2f);
            goes = false;
        } else if (dazed > 0) {
            dazed -= dt;
            stand();
            reels();
        } else if (bone != null) {
            quarrels(dt);
        } else if (pit.still && hurt == 0) {
            stand();
        } else {
            if (due > 0 && (due -= dt) <= 0) {
                boom(boomX, boomY, boomZ, Math.sqrt((boomX - x) * (boomX - x) + (boomY - y) * (boomY - y) + (boomZ - z) * (boomZ - z)));
            }
            live(dt);
        }
        if ((!wings || dead) && !drifts(dt)) {
            moves(dt);
        }
        follows(dt);
        if (flesh != null) {
            for (Item i : flesh.sheds(dt, !dead)) {
                pit.keeper.drop(i, x, y + tall() * 0.5, z, 0, 0.5f, 0);
            }
        }
    }

    /** Before anything of it has moved. */
    void steps(float dt) {
    }

    /** After it has moved. */
    void follows(float dt) {
    }

    /** Whether something else than the ground moves it when it doesn't: water that holds up a dead one, a wall it stays fast on. */
    boolean drifts(float dt) {
        return false;
    }

    /** What blows have given it since it was last asked, for one that moves by rules of its own. */
    final float kickTaken(boolean along) {
        float k = along ? kickX : kickZ;
        if (along) {
            kickX = 0;
        } else {
            kickZ = 0;
        }
        return k;
    }

    /** Goes there, so many blocks a second, round what is in the way. */
    void go(double tx, double tz, float speed) {
        goes = true;
        toX = tx;
        toZ = tz;
        fast = speed * lame();
    }

    void stand() {
        goes = false;
        stuck = 0;
    }

    /** Turns to look somewhere, so many radians a second. */
    void face(double tx, double tz, float dt, double quick) {
        if (Math.abs(tx - x) + Math.abs(tz - z) > 0.05) {
            yaw += Math.clamp(Math.IEEEremainder(Math.atan2(tz - z, tx - x) - yaw, 2 * Math.PI), -quick * dt, quick * dt);
        }
    }

    /** How quickly it turns while it goes. */
    double turns() {
        return 5;
    }

    double away(double tx, double tz) {
        return Math.hypot(tx - x, tz - z);
    }

    double away(Quarry q) {
        double dx = q.x() - x;
        double dy = q.y() - y;
        double dz = q.z() - z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private void moves(float dt) {
        if (pit.world == null) {
            return;
        }
        if (falls) {
            if (Double.isNaN(fellFrom)) {
                fellFrom = y;
            }
            falling(dt);
            return;
        }
        fellFrom = Double.NaN;
        double wx = 0;
        double wz = 0;
        if (goes && flinch < 0.12f) {
            thinks -= dt;
            if (thinks <= 0 || !headed) {
                thinks = 0.13f;
                heading = steer();
                headed = !Double.isNaN(heading);
            }
            if (headed) {
                double turn = Math.IEEEremainder(heading - yaw, 2 * Math.PI);
                yaw += Math.clamp(turn, -turns() * dt, turns() * dt);
                double go = fast * Math.max(0.12, Math.cos(turn)) * pit.pace(x, y, z);
                wx = Math.cos(yaw) * go;
                wz = Math.sin(yaw) * go;
            }
            stuck += dt;
            if (Math.hypot(x - triedX, z - triedZ) > 0.6) {
                stuck = 0;
                stuckFor = 0;
                triedX = x;
                triedZ = z;
            } else if (stuck > 1.6f) {
                stuck = 0;
                stuckFor++;
                side = -side;
            }
        }
        for (Quarry q : pit.quarries) { // never into somebody
            double near = Math.hypot(x - q.x(), z - q.z());
            double room = apart();
            if (near < room && near > 1e-3 && !dead && Math.abs(q.y() - y) < 1.6 && q.there()) {
                wx += (x - q.x()) / near * (room - near) * 8;
                wz += (z - q.z()) / near * (room - near) * 8;
            }
        }
        for (Mob m : pit.mobs()) { // nor into each other
            double dx = x - m.x;
            double dz = z - m.z;
            double room = (wide() + m.wide()) * 1.15;
            if (Math.abs(dx) < room && Math.abs(dz) < room && m != this && !dead && !m.dead && Math.abs(m.y - y) < 1.2) {
                double d = Math.hypot(dx, dz);
                double off = d > 1e-3 ? 1 / d : 0;
                if (d < room) {
                    wx += (off == 0 ? Math.cos(m.t) : dx * off) * (room - d) * 5;
                    wz += (off == 0 ? Math.sin(m.t) : dz * off) * (room - d) * 5;
                }
            }
        }
        float k = Math.min(1, dt * 7 / Math.clamp(weight(), 0.5f, 14));
        vx += (float) (wx - vx) * k;
        vz += (float) (wz - vz) * k;
        kickX -= kickX * Math.min(1, dt * 5);
        kickZ -= kickZ * Math.min(1, dt * 5);
        double nx = x + (vx + kickX) * dt;
        double nz = z + (vz + kickZ) * dt;
        boolean thrown = kickX * kickX + kickZ * kickZ > 3;
        if (Math.abs(on - y) > 2.4) {
            on = y; // it was put somewhere else
        }
        if (Math.abs(nx - x) + Math.abs(nz - z) < 1e-5 && (int) (t * 4) == (int) ((t - dt) * 4)) {
            eases(dt);
            return; // stands: what is under it is looked at now and then
        }
        double g = ground(nx, on, nz, 1);
        boolean low = false; // too low for it to go under
        for (double h = 1.1; h < tall() && !Double.isNaN(g) && !low; h++) {
            low = pit.blocked(nx, g + h, nz) && !pit.blocked(x, on + h, z);
        }
        if (Double.isNaN(g) || low) {
            boolean wall = low || pit.blocked(nx, on + 0.6, nz) || tall() > 1 && pit.blocked(nx, on + 1.1, nz);
            if (pit.missing(nx, on, nz)) {
                return;
            }
            double deep = Footing.ground(pit.world, nx, on, nz, 0, drops());
            if (!wall && !Double.isNaN(deep)) {
                x = nx;
                z = nz;
                falls = minds = true;
                vy = 0;
                fellFrom = y;
            } else if (!wall && (thrown || pit.world.getBlock((int) Math.floor(x), (int) Math.floor(on - 0.05), (int) Math.floor(z)) == 0)) {
                x = nx;
                z = nz;
                falls = true;
                minds = !thrown;
                fellFrom = y;
                vx += kickX;
                vz += kickZ;
                vy = 0;
            } else {
                vx = vz = 0;
                headed = false;
                eases(dt);
            }
            return;
        }
        x = nx;
        z = nz;
        on = g;
        eases(dt);
    }

    /** Up a step at once is a jerk; over a few ticks it is a step. */
    private void eases(float dt) {
        y = Math.abs(on - y) < 0.02 ? on : y + (on - y) * Math.min(1, dt * 13);
    }

    private void falling(float dt) {
        vy -= (float) (GRAVITY * dt);
        double nx = x + vx * dt;
        double nz = z + vz * dt;
        if (pit.blocked(nx, y + 0.4, nz) || tall() > 1 && pit.blocked(nx, y + 1.1, nz) || minds && Double.isNaN(Footing.ground(pit.world, nx, y, nz, 0, Math.max(1, drops() + 1 - (int) (fellFrom - y))))) {
            vx = vz = 0;
        } else {
            x = nx;
            z = nz;
        }
        double ny = y + vy * dt;
        if (vy > 0 && pit.blocked(x, ny + Math.min(1.8, tall()), z)) {
            vy = 0;
            ny = y;
        }
        if (pit.missing(x, ny, z)) {
            if (fellFrom - y > 60) {
                pit.lost(this);
            }
            return;
        }
        if (pit.world.getBlock((int) Math.floor(x), (int) Math.floor(ny + 0.3), (int) Math.floor(z)) < 0 || VoxelType.isWater(pit.world.getBlock((int) Math.floor(x), (int) Math.floor(ny + 0.3), (int) Math.floor(z)))) {
            pit.lost(this);
            return;
        }
        double g = Footing.ground(pit.world, x, ny, z, 1, 0);
        if (vy < 0 && Double.isNaN(g) && pit.blocked(x, ny + 0.2, z)) {
            for (int up = 0; up < 9 && Double.isNaN(g); up++) {
                g = Footing.ground(pit.world, x, y + up, z, 1, 1);
            }
            if (Double.isNaN(g)) {
                pit.lost(this); // into the rock: nowhere it could stand
                return;
            }
            y = Math.max(y, g);
        }
        if (vy < 0 && !Double.isNaN(g) && g >= ny && g <= y + 0.6) {
            y = on = g;
            falls = minds = false;
            double far = fellFrom - g;
            float hard = -vy;
            vy = 0;
            vx *= 0.3f;
            vz *= 0.3f;
            kickX = kickZ = 0;
            lands(hard);
            if (far > lands() + 1 && !dead) {
                hurt((float) (far - lands()) * 13, 0, 0, null);
            }
            if (far > 3) {
                pit.keeper.sound(Sound.THUD, x, y, z, Math.min(1, (float) far / 12) * Math.min(1, weight()), 1);
            }
            return;
        }
        y = ny;
        if (fellFrom - y > 220) {
            pit.lost(this);
        }
    }

    /** It comes down on its feet. */
    void lands(float hard) {
    }

    /** Leaps, whatever is under it. */
    void leap(float lx, float ly, float lz) {
        vx = lx;
        vy = ly;
        vz = lz;
        kickX = kickZ = 0;
        minds = false;
        falls = true;
        fellFrom = y;
    }

    /** The way that comes nearest to where it wants to go, or NaN if there is none. */
    private double steer() {
        double want = Math.atan2(toZ - z, toX - x);
        double ahead = Math.min(wide() + 0.35 + fast * 0.14, Math.max(0.4, away(toX, toZ) + 0.1));
        for (int i = 0; i < ASIDE.length; i++) {
            for (int s = 0; s < (i == 0 ? 1 : 2); s++) {
                int which = s == 0 ? side : -side;
                double a = want + which * ASIDE[i];
                if (free(a, ahead)) {
                    if (i > 0) {
                        side = which;
                    }
                    return a;
                }
            }
        }
        return Double.NaN;
    }

    /** Whether it can go so far that way: ground all along, room over it, and allowed there. */
    /** The ground it can step on to at a place: as high up as it steps, or less where a roof is in the way of that. */
    private double ground(double px, double py, double pz, int down) {
        double g = Double.NaN;
        for (int up = steps(); up >= 0 && Double.isNaN(g); up--) {
            g = Footing.ground(pit.world, px, py, pz, up, down);
        }
        return g;
    }

    boolean free(double a, double ahead) {
        double c = Math.cos(a);
        double s = Math.sin(a);
        double g = Math.abs(on - y) > 2.4 ? y : on;
        for (double d = Math.min(0.7, ahead); ; d = Math.min(ahead, d + 0.7)) {
            double px = x + c * d;
            double pz = z + s * d;
            g = ground(px, g, pz, drops());
            if (Double.isNaN(g) || g > pit.top() || !may(px, g, pz)) {
                return false;
            }
            for (double h = 1.1; h < tall(); h++) {
                if (pit.blocked(px, g + h, pz)) {
                    return false;
                }
            }
            double w = wide() * 0.8;
            if (w > 0.45 && (pit.blocked(px - s * w, g + 1.2, pz + c * w) || pit.blocked(px + s * w, g + 1.2, pz - c * w))) {
                return false;
            }
            if (d >= ahead) {
                return true;
            }
        }
    }

    /** Whether it would set foot there. */
    boolean may(double px, double py, double pz) {
        return !pit.keeper.safe(px, py, pz);
    }

    /** Stands it on the ground near a place; false if there is none, or it isn't loaded. */
    /** Whether it could take a step from where it is, in some direction at least: big ones fit into places they can't get out of again. */
    final boolean canStep() {
        for (int k = 0; k < 8; k++) {
            if (free(k * Math.PI / 4, wide() + 0.8)) {
                return true;
            }
        }
        return false;
    }

    boolean settle(double px, double py, double pz, int up, int down) {
        double g = Footing.ground(pit.world, px, py, pz, up, down);
        if (Double.isNaN(g)) {
            return false;
        }
        x = wasX = triedX = px;
        y = wasY = on = g;
        z = wasZ = triedZ = pz;
        wasYaw = yaw;
        return true;
    }

    // ------------------------------------------------------------------ blows

    /** Is hurt, from a direction, by somebody or by something that just happened. */
    final void hurt(float harm, double dx, double dz, Quarry by) {
        if (dead) {
            return;
        }
        hurt += harm;
        flinch = 0.3f;
        double d = Math.max(1e-3, Math.hypot(dx, dz));
        float kick = Math.min(9, 3.2f * harm / 24 / weight());
        kickX += (float) (dx / d * kick);
        kickZ += (float) (dz / d * kick);
        pit.bits.burst(x, y + tall() * 0.6, z, crumbs(), 7 + (int) (harm / 6), 2.4f, random);
        if (hurt >= tough()) {
            dead = true;
            diedAt = pit.age;
            stand();
            pit.keeper.sound(voice(), x, y + 0.5, z, 1, 0.8f);
            pit.died(this);
            dies(by);
        } else {
            pit.keeper.sound(voice(), x, y + 0.5, z, 0.8f, 0.95f + random.nextFloat() * 0.15f);
            if (bone == null && dazed <= 0) {
                struck(by, harm);
            }
        }
    }

    /** Nothing is left of it. What it had taken from people lies there, if {@code leaves}. */
    final void vanishes(boolean leaves) {
        if (!dead) {
            dead = true;
            diedAt = pit.age;
            pit.died(this);
            dies(null);
        }
        stripped = true;
        if (leaves) {
            for (com.example.abyss.item.Item i : keeps()) {
                pit.keeper.drop(i, x, y + 0.4, z, 0, 1.5f, 0);
            }
            if (flesh != null) {
                for (com.example.abyss.item.Item i : flesh.pulls()) {
                    pit.keeper.drop(i, x, y + 0.3, z, 0, 1.5f, 0);
                }
            }
        }
        pit.vanished(this);
    }

    /** Is thrown, and doesn't know for a while where up is. */
    void dazes(float seconds, float px, float py, float pz) {
        if (!shaken()) {
            return;
        }
        bone = null;
        dazed = Math.max(dazed, seconds);
        if (px == 0 && py == 0 && pz == 0) {
            return; // it stays where it is, and sways
        }
        float k = 1 / Math.max(0.8f, (float) Math.sqrt(weight()));
        leap(px * k, py * k, pz * k);
    }

    /** Where something holds it fast, and how far it gets from there; null for nowhere. */
    double[] nailed;
    /** For how long it sees nothing but light. */
    float blind;
    /** What carries a flier off, in blocks a second. */
    float awayX;
    float awayY;
    float awayZ;

    /** How fast it went in its last step. */
    final double went(float dt) {
        double dx = x - wasX;
        double dy = y - wasY;
        double dz = z - wasZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz) / Math.max(1e-3, dt);
    }

    /** What else moves it but itself. */
    final void held(float dt) {
        blind = Math.max(0, blind - dt);
        if (awayX != 0 || awayY != 0 || awayZ != 0) {
            double nx = x + awayX * dt;
            double ny = y + awayY * dt;
            double nz = z + awayZ * dt;
            if (!pit.blocked(nx, ny + tall() / 2, nz)) {
                x = nx;
                y = ny;
                z = nz;
            } else {
                awayX = awayY = awayZ = 0;
            }
            float k = (float) Math.exp(-3 * dt);
            awayX *= k;
            awayY *= k;
            awayZ *= k;
            if (Math.abs(awayX) + Math.abs(awayY) + Math.abs(awayZ) < 0.3f) {
                awayX = awayY = awayZ = 0;
            }
        }
        if (nailed == null) {
            return;
        }
        double dx = x - nailed[0];
        double dy = y - nailed[1];
        double dz = z - nailed[2];
        double d = wings && !dead ? Math.sqrt(dx * dx + dy * dy + dz * dz) : Math.hypot(dx, dz);
        if (d > nailed[3]) {
            double k = nailed[3] / d;
            x = nailed[0] + dx * k;
            z = nailed[2] + dz * k;
            if (wings && !dead) {
                y = nailed[1] + dy * k;
            }
            on = y;
        }
    }

    /** Lets go of whatever it held on to, and forgets what it was about. False if it keeps to the air. */
    boolean shaken() {
        return !wings;
    }

    /** What blades have done to it, or null. */
    Flesh flesh;

    /** Whether it is of that colour where a blow meets it: horns are told from a head by that. */
    final boolean looks(Touch.Spot s, int colour) {
        return s.colour() >= 0 && (coat()[s.colour()] & 0xFFFFFF) == colour;
    }

    /** How far it is rocked over to its left and forward by a blow, and how fast that goes: for whatever has no body of its own that gives ({@link Beast}). */
    private float rocks;
    private float rocking;
    private float nods;
    private float nodding;

    final void rocked(float left, float ahead, float how) {
        rocking += 5 * left * Math.min(2, how);
        nodding += 5 * ahead * Math.min(2, how);
    }

    private void settles(float dt) {
        rocking += (-rocks * 120 - rocking * 9) * dt;
        rocks += rocking * dt;
        nodding += (-nods * 120 - nodding * 9) * dt;
        nods += nodding * dt;
    }

    /** How fast something on so many legs still gets on, each that is of no use leaving so much of that. */
    final float limps(int legs, float each) {
        float k = 1;
        for (int i = 0; flesh != null && i < legs; i++) {
            int level = flesh.level(LEGS + i);
            k *= level == 0 ? 1 : level == 1 ? (1 + each) / 2 : each;
        }
        return k;
    }

    /** What it was doing is stopped short, by something it ran onto. */
    void halted(Quarry by) {
        vx = vz = 0;
    }

    /** Whether that is the lower end of a limb. */
    private boolean lower(int joint) {
        return part(joint) >= LEGS && holds(joint) != 0;
    }

    /** What hangs on a lower piece and goes along when that is broken. */
    private int[] along(int joint) {
        int[] all = hangs(joint);
        return all == null ? new int[]{joint} : all;
    }

    /** Puts on a pose what blows have done to it: what is broken hangs loose, and what is gone is gone. */
    final void harmed(Rig r) {
        if (flesh != null) {
            flesh.bends(r.at, this::along);
            flesh.hide(r.at);
        }
    }

    /** Where a line meets it, as it stands now. */
    final Touch.Spot touch(double ex, double ey, double ez, float dx, float dy, float dz, float far) {
        Rig r = pose(ex, ey, ez, 1);
        harmed(r);
        return Touch.of(r.figure, r.at, r.at.length, 0, 0, 0, dx, dy, dz, far);
    }

    /** A blow meets it, and does to it what it would there: by the weapon, by what it is made of at that spot, and by how hard it was. */
    final void cut(Cut c, Quarry by) {
        int joint = c.spot.joint();
        int part = part(joint);
        boolean limb = part >= TAIL;
        float fresh = dead ? com.example.abyss.life.Folk.fresh(pit.age - diedAt) : 1;
        if (flesh == null) {
            flesh = new Flesh();
        }
        Hide hide = hide(c.spot);
        if (hide == Hide.SHELL && flesh.open(c.spot)) {
            hide = Hide.FLESH; // broken open: there it is as soft as anybody
        }
        c.unseen = !dead && by != null && hurt == 0 && !pit.still && !knows(by);
        Hide.Answer answer = c.meets(hide);
        boolean worn = hide == Hide.CLOTH;
        float harm = com.example.abyss.item.Numbers.harm(c.with) * c.harder() * (part == HEAD ? 1.5f : limb ? 0.45f : c.stab ? 1.2f : 1) * answer.felt();
        if (limb) {
            harm = Math.min(harm, Math.max(0, tough() - hurt - 1)); // nothing dies of a leg
        }
        Rig r = pose(c.x, c.y, c.z, 1);
        harmed(r);
        int had = flesh.level(part);
        int[] pieces = c.glanced ? null : hangs(joint);
        boolean thin = part == TAIL || lower(joint);
        boolean big = weight() >= 3; // that takes one more
        boolean off = pieces != null && !flesh.gone(joint)
                && (part == HEAD && !dead ? c.heavy && hurt + harm >= tough() && c.severs(1, true, false) : c.severs(big ? had - 1 : had, thin && !big, dead && !(big && had == 0)));
        if (off) {
            Affine end = r.at[pieces[0]];
            boolean along = part == TAIL || part == HEAD;
            float s = along ? 1 : -1;
            float ox = along ? part == TAIL ? -end.cx : end.cx : -end.bx;
            float oy = along ? part == TAIL ? -end.cy : end.cy : -end.by;
            float oz = along ? part == TAIL ? -end.cz : end.cz : -end.bz;
            float n = Math.max(1e-6f, (float) Math.sqrt(ox * ox + oy * oy + oz * oz));
            float wide = Touch.thick(r.figure, pieces[0], along ? 2 : 1);
            if (c.weapon.swallows() && !big) {
                c.bitten = true;
                c.chunk = 0.14f;
            } else {
                c.strewn.falls(r.figure, coat(), r.at, pieces, c.x, c.y, c.z, new float[]{end.x, end.y, end.z}, new float[]{ox / n, oy / n, oz / n}, wide, fresh,
                        c.mx * 2.6f + c.lx * 0.8f, 2 + Math.max(0, c.my) * 1.5f, c.mz * 2.6f + c.lz * 0.8f);
            }
            flesh.sever(pieces, holds(pieces[0]), r.figure.pivot(pieces[0]).clone(), wide, along ? new float[]{0, 0, part == TAIL ? -s : s} : new float[]{0, s, 0}, false, fresh);
            flesh.level(part, 3);
            c.severed = true;
        } else {
            Hide.Trace left = Hide.Trace.NONE;
            if (c.chunk(hide) > 0) {
                flesh.bites(c, r.at[joint], c.chunk(hide));
            } else {
                left = flesh.mark(c, r.at[joint], fresh, c.spot.colour() < 0 ? 0x808080 : coat()[c.spot.colour()], Touch.lies(r.figure, c.spot));
            }
            if (left == Hide.Trace.OPEN) {
                c.glanced = false; // it gave way
                pit.bits.burst(c.x, c.y, c.z, crumbs(), 9, 2.2f, random);
            }
            if (!worn) {
                flesh.level(part, limb || dead ? big && !dead ? Math.min(c.worsens(had), had + 1) : c.worsens(had) : answer.felt() > 0.35f ? 1 : 0);
                if (c.broke && part >= LEGS && flesh.level(part) == 2) {
                    int low = lower(joint) ? joint : hangs(joint) != null && hangs(joint).length > 1 ? hangs(joint)[1] : joint;
                    flesh.breaks(low, (joint % 2 == 0 ? 1 : -1) * 0.55f);
                }
            }
        }
        int many = c.opens() && !worn ? Math.round((c.heavy ? 12 : 6) * fresh * (c.stab ? 0.6f : 1)) : 0;
        c.strewn.drips(c.x, c.y, c.z, c.stab ? -c.lx : c.mx * 0.8f - c.lx * 0.4f, c.stab ? 0.2f : c.my * 0.8f + 0.1f, c.stab ? -c.lz : c.mz * 0.8f - c.lz * 0.4f, many, 2.6f);
        if (c.stays(hide)) {
            flesh.sticks(c.thrown, c.spot, r.at[joint], c.lx, c.ly, c.lz);
            c.stuck = true;
        }
        holds = c.flew ? 0 : com.example.abyss.life.Swing.HOLDS;
        if (dead) {
            return;
        }
        float[] push = c.push();
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        float ahead = (float) (push[0] * cos + push[1] * sin);
        float left = (float) (push[0] * sin - push[1] * cos);
        // Weight throws what an edge only cuts.
        float throws_ = c.way == Cut.Way.WEIGHT ? 1.5f : c.way == Cut.Way.BLUNT ? 1.15f : 1;
        thrown(part, left, ahead, throws_ * c.force * (c.heavy ? 1.9f : 1) / (float) Math.sqrt(Math.max(0.6f, weight())));
        if (hurt + harm >= tough()) {
            side = left > 0 ? -1 : 1; // over, the way the blow went
        }
        hurt(harm, push[0], push[1], by);
        c.killed = dead;
        if (dead) {
            return;
        }
        if (c.severed || flesh.level(part) == 2 && had < 2 && limb) {
            maimed(by);
        }
        // A blow on the head, or so heavy a one that it goes over.
        if (part == HEAD && c.heavy && c.way.breaks() && answer.felt() > 0.3f) {
            dazes(1.6f / (float) Math.sqrt(Math.max(0.6f, weight())), 0, 0, 0);
        } else if (c.fells(part >= LEGS, weight())) {
            c.felled = true;
            dazes(1.1f, push[0] * 2.5f, 1.6f, push[1] * 2.5f);
        }
    }

    /**
     * Whether what it attacks with has got to somebody, or to the point they hold out: it hurts when it is seen to touch, and not from a step away.
     *
     * @param sure so near it is on them in any case, whatever it does with its head
     */
    final boolean gets(Quarry q, Attack a, double sure) {
        if (away(q) < sure) {
            return true;
        }
        Rig r = pose(0, 0, 0, 1);
        float[] miss = com.example.abyss.life.Touch.missing(r.figure, r.at[a.joint()], a.joint(), q.x(), q.y(), q.z(), 0.2, 1.8);
        // A point that is held out is met first, and goes in a hand's breadth before it is felt.
        float[] p = r.figure.pivot(a.joint());
        float[] mouth = r.where(a.joint(), p[0], p[1], p[2]);
        double point = q.braces(a, mouth[0], mouth[2]);
        return point > 0 && Math.hypot(miss[0], miss[2]) + 0.2 < point - 0.15 || miss[0] * miss[0] + miss[1] * miss[1] + miss[2] * miss[2] < 0.15 * 0.15;
    }

    /** Its own attack met a weapon: what it did it with is thrown back and takes some of that, and it has to gather itself. */
    void turned(Attack a, double fromX, double fromZ, Cut c, Quarry by) {
        double dx = x - fromX;
        double dz = z - fromZ;
        double d = Math.max(1e-3, Math.hypot(dx, dz));
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        thrown(part(a.joint()), (float) (dx / d * sin - dz / d * cos), (float) (dx / d * cos + dz / d * sin), 1.4f / (float) Math.sqrt(Math.max(0.6f, weight())));
        if (Math.hypot(vx, vz) > 3) {
            // What came flying goes back the way it came.
            dx = -vx;
            dz = -vz;
            vx *= -0.25;
            vz *= -0.25;
        }
        pushed(dx, dz, 5);
        flinch = 0.4f;
        if (c != null) {
            cut(c, by);
        }
    }

    // ------------------------------------------------------------------ a bone to fight over

    /** Whether it has teeth, and so wants one. */
    boolean covets() {
        return false;
    }

    void tempted(com.example.abyss.item.Loose at) {
        if (shaken()) {
            bone = at;
            boneUntil = pit.age + com.example.abyss.item.Numbers.BONE_LASTS;
            stuckFor = 0;
        }
    }

    /** Whatever has teeth uses them on whoever reaches in between. */
    static final Attack QUARREL = new Attack("quarrel", Cut.Way.POINT, false, Bodies.HEAD, 0.5f, false, 3, Attack.Stopped.TURNED, false, "You came between them.");

    private void quarrels(float dt) {
        bites -= dt;
        if (pit.age > boneUntil || !pit.keeper.lying().contains(bone) || stuckFor > 2) {
            bone = null;
            stand();
            gnaws(false);
            shaken();
            return;
        }
        Mob other = null;
        double least = 9;
        for (Mob m : pit.mobs()) {
            double d = Math.hypot(m.x - x, m.z - z);
            if (m != this && m.bone == bone && !m.dead && Math.abs(m.y - y) < 2.5 && d < least) {
                least = d;
                other = m;
            }
        }
        Quarry q = nearest(1.5 + wide());
        if (q != null && bites <= 0 && Math.hypot(q.x() - bone.x, q.z() - bone.z) < 3) {
            // Whoever reaches in between is bitten as well.
            bites = 1.4f;
            face(q.x(), q.z(), 1, 9);
            pushed(q.x() - x, q.z() - z, (float) (Math.max(0, away(q) - 0.6 - wide()) * 6 * weight()));
            pit.hit(this, q, QUARREL);
        } else if (other != null) {
            gnaws(false);
            face(other.x, other.z, dt, 6);
            if (least > wide() + other.wide() + 0.45) {
                go(other.x, other.z, 4.6f);
            } else {
                stand();
                if (bites <= 0) {
                    bites = 0.8f + random.nextFloat() * 0.5f;
                    other.hurt(13 + 7 * (float) Math.sqrt(weight()), other.x - x, other.z - z, null);
                }
            }
        } else if (away(bone.x, bone.z) > 0.7 + wide()) {
            gnaws(false);
            go(bone.x, bone.z, 4);
        } else {
            stand();
            gnaws(true);
            if (bites <= 0) {
                bites = 0.9f + random.nextFloat() * 0.6f;
                pit.sound(Sound.FOLLOWER_EATS, this, 0.6f, 1.1f);
            }
        }
    }

    /** Its head is down over it. */
    void gnaws(boolean does) {
    }

    /** Pulled along the ground at that speed, whatever it weighs. */
    final void drawn(float dx, float dz) {
        kickX = dx;
        kickZ = dz;
    }

    /** Is pushed without being hurt, so many blocks a second. */
    void pushed(double dx, double dz, float how) {
        double d = Math.max(1e-3, Math.hypot(dx, dz));
        kickX += (float) (dx / d * how / weight());
        kickZ += (float) (dz / d * how / weight());
    }

    // ------------------------------------------------------------------ eyes and ears

    /** Whoever is nearest of those who are there, up to so far off; or null. */
    Quarry nearest(double within) {
        Quarry best = null;
        double least = within;
        for (Quarry q : pit.quarries) {
            double d = q.there() ? away(q) : Double.MAX_VALUE;
            if (d < least) {
                least = d;
                best = q;
            }
        }
        return best;
    }

    /**
     * Whether it can make somebody out.
     *
     * @param far  how far it sees by day
     * @param dark what share of that it keeps in the dark
     */
    boolean sees(Quarry q, double far, float dark) {
        if (blind > 0) {
            return false;
        }
        double d = away(q);
        if (q.hidden() && d > 1.8 || q.disguised() && d > 1.2) {
            return false;
        }
        double most = Math.max(far * com.example.abyss.life.Senses.seen(q.lit(), dark), pit.day < 0.5f ? q.glare() * 0.8 : 0);
        return d < most && pit.clear(x, y + tall() * 0.8, z, q.x(), q.y() + 0.78 * q.height(), q.z());
    }

    /** Whether somebody looks at it: it is before their eyes, and nothing between. */
    boolean watched(Quarry q, double cone) {
        double dx = x - q.x();
        double dy = y + tall() * 0.5 - q.y() - 1.6;
        double dz = z - q.z();
        double d = Math.max(1e-3, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double cp = Math.cos(q.pitch());
        double dot = (dx * Math.cos(q.yaw()) * cp + dy * Math.sin(q.pitch()) + dz * Math.sin(q.yaw()) * cp) / d;
        return dot > cone && pit.clear(q.x(), q.y() + 1.6, q.z(), x, y + tall() * 0.6, z);
    }

    // ------------------------------------------------------------------ being seen

    static double mix(double from, double to, float alpha) {
        return from + (to - from) * alpha;
    }

    static double turned(double from, double to, float alpha) {
        return from + Math.IEEEremainder(to - from, 2 * Math.PI) * alpha;
    }

    /** Whether it is out of sight altogether: in its hole. */
    boolean gone() {
        return false;
    }

    /** Whether somebody can stand on it. */
    boolean carries() {
        return !Double.isNaN(back(0, 0));
    }

    /** How high over its feet its back is, so far to its left and ahead of its middle, all in blocks; NaN beside it, and for whatever nobody stands on. */
    double back(double left, double ahead) {
        return Double.NaN;
    }

    /** Whether something on its back, a tree, is in the way of who stands there: how far it puts them to its left and ahead, into out. */
    boolean trunk(double left, double up, double ahead, double halfWidth, double[] out) {
        return false;
    }

    /** Adds what it carries about that is made of the world's own blocks. */
    void carries(java.util.List<com.example.abyss.render.ModelRenderer.Instance> to, double cx, double cy, double cz, float alpha) {
    }

    /** Adds the small plants that grow on it. */
    void tufts(com.example.abyss.render.Planting to, double cx, double cy, double cz, float alpha) {
    }

    /** And how high over its feet the underside of that. */
    double belly() {
        return 0;
    }

    /** How open it is over it, for the light on it. */
    float skyward() {
        return pit.open(x, y, z);
    }

    /** Puts itself on the stage, from a camera. */
    void show(Stage stage, double cx, double cy, double cz, float alpha, boolean shines) {
        float px = (float) (mix(wasX, x, alpha) - cx);
        float py = (float) (mix(wasY, y, alpha) - cy);
        float pz = (float) (mix(wasZ, z, alpha) - cz);
        float d2 = px * px + py * py + pz * pz;
        float seen = 60 + reach() * 60;
        if (gone() || d2 > seen * seen) {
            return;
        }
        float large = Math.max(1, reach() * reach() / 16); // what is large is seen well from further off
        int lod = d2 < 15 * 15 * large ? 0 : d2 < 45 * 45 * large ? 1 : 2;
        Figure f = figure();
        if (!stage.sees(f, lod, px, py, pz, reach())) {
            return;
        }
        Rig r = pose(cx, cy, cz, alpha);
        harmed(r);
        stage.add(flesh == null ? r.figure : flesh.left(r.figure), flesh == null ? coat() : flesh.left(coat()), lod, r.at, open, px, py, pz, reach());
        if (flesh != null) {
            flesh.show(stage, r.figure, r.at, lod, open, px, py, pz);
        }
        if (shines && d2 > 25) {
            float[] e = dead ? null : eyes(r);
            if (e != null) {
                for (int i = 0; i < e.length; i += 3) {
                    pit.bits.shine(stage, e[i], e[i + 1], e[i + 2], (float) Math.sqrt(d2));
                }
            }
        }
    }

    abstract Figure figure();

    /** Rolls a dead one on its side about its feet. */
    Affine fallen(Affine at, float half) {
        if (over > 0) {
            float o = over * over * (3 - 2 * over);
            at.roll(o * 1.45f * side).move(side * half * o * 0.4f, -half * 0.35f * o, 0); // it lies on the ground, not in it
        }
        return at.roll(-rocks).pitch(nods);
    }

    int side() {
        return side;
    }

    static Item one(Kind k) {
        return new Item(k);
    }
}
