package com.example.abyss.play;

import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Strewn;
import com.example.abyss.life.Swing;
import com.example.abyss.life.Touch;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Sound;
import com.example.abyss.entity.BlockRaycast;
import com.example.abyss.world.voxel.VoxelType;

import java.util.HashSet;
import java.util.Set;

/**
 * Fighting with a sword: a click is a quick blow, and holding the button draws it back for a heavy one, which goes when it is let go. The way the look moves round
 * the click is the way the blade goes ({@link Flick}). It goes through what was looked at then, wherever the look has gone on to, and meets things where it
 * is seen to: whoever stands in its way, and the walls.
 */
public final class Blade {

    /** How soon after a click it is settled which way it goes, at the earliest and the latest, and from when on a held button means a heavy one. Seconds. */
    private static final double SETTLED = 0.08;
    private static final double LATEST = 0.15;
    private static final double HELD = 0.22;
    private static final double LETS = 0.05;
    /** So early a click counts for the next blow. */
    private static final double EARLY = 0.45;
    /** How far it reaches from their eyes, in blocks; and how far to each side it does, in radians. */
    private static final float REACH = 2.7f;
    private static final float WIDE = 0.9f;
    /** As fine as it is looked what it meets; and what counts as straight ahead. */
    private static final float STEP = 0.05f;
    private static final float AHEAD = 0.07f;

    private final Play play;
    private final Swing swing = new Swing();
    private final Flick flick = new Flick();
    /** What it has cut off, and what drips. */
    public final Strewn strewn = new Strewn();

    private double now;
    private boolean down;
    private double clicked = -9;
    private double let = -9;
    /** A click that waits for its turn. */
    private boolean waits;
    private boolean mine;
    /** What they aimed at when it was settled, in degrees, and where they looked; and how fast they were following something. */
    private float aimYaw;
    private float aimPitch;
    private float lookYaw;
    private float lookPitch;
    private double aimedAt;
    private float[] follows = new float[2];

    private final Set<Object> met = new HashSet<>();
    private float force;
    private boolean cut;

    Blade(Play play) {
        this.play = play;
    }

    static boolean is(Kind k) {
        return k == Kind.SWORD;
    }

    public Swing swing() {
        return swing;
    }

    /** Which way they aim it, in degrees: at what they looked at when it was settled, and on with whoever they were following. */
    public float yaw() {
        return aimYaw + on(follows[0], play.player.yaw - lookYaw);
    }

    public float pitch() {
        return Math.clamp(aimPitch + on(follows[1], play.player.pitch - lookPitch), -89, 89);
    }

    private float on(float pace, float went) {
        float far = pace * (float) Math.min(0.4, now - aimedAt);
        return far * went <= 0 ? 0 : Math.signum(far) * Math.min(Math.abs(far), Math.abs(went));
    }

    // ------------------------------------------------------------------ the button and the look

    /** Every frame, with how long it took. */
    void looks(float dt) {
        now += dt;
        flick.looks(now, play.player.yaw, play.player.pitch);
    }

    void press(boolean is) {
        if (is && !down) {
            clicked = now;
            waits = true;
        } else if (!is && down) {
            let = now;
        }
        down = is;
    }

    /** One blow, for who has no mouse: to the left and up, or null for a stab. */
    public void act(float[] way, boolean heavy) {
        if (swing.ready()) {
            begin();
            mine = false;
            aim();
            if (heavy) {
                swing.hold();
                swing.let(way);
            } else {
                swing.aim(way);
            }
        }
    }

    /** Draws it back and stays so, until {@link #lets}. */
    public void holds() {
        if (swing.ready()) {
            begin();
            mine = false;
            swing.hold();
        }
    }

    public void lets(float[] way) {
        aim();
        swing.let(way);
    }

    private void begin() {
        swing.draw();
        met.clear();
        force = 1;
        cut = false;
        mine = true;
        aim();
        play.player.faceAim(0.8f);
    }

    private void aim() {
        aimYaw = play.player.aimYaw();
        aimPitch = play.player.aimPitch();
        lookYaw = play.player.yaw;
        lookPitch = play.player.pitch;
        aimedAt = now;
        follows = flick.pace(now);
    }

    private void minds() {
        if (waits && now - clicked > EARLY) {
            waits = down; // whoever still holds it wants a blow
        }
        if (waits && swing.ready() && play.fights()) {
            waits = false;
            begin();
        }
        if (swing.holds()) {
            play.player.faceAim(0.3f);
        }
        if (!mine || !swing.coming()) {
            return;
        }
        if (swing.holds()) {
            if (down) {
                aim(); // it goes for what they look at when they let go
            } else if (now - let >= LETS) {
                swing.let(flick.way(let, now));
                play.player.faceAim(0.6f);
            }
        } else if (!swing.aimed()) {
            double since = now - clicked;
            if (down && since > HELD) {
                swing.hold();
            } else if (!down && since >= SETTLED) {
                swing.aim(flick.way(clicked, Math.clamp(let, clicked + SETTLED, clicked + LATEST)));
            }
        }
    }

    // ------------------------------------------------------------------ time

    void tick(float dt) {
        if (!is(play.own.hand == null ? null : play.own.hand.kind()) || !play.fights()) {
            swing.drop();
            waits = false;
        }
        minds();
        boolean cuts = swing.cuts();
        swing.tick(dt * play.own.injuries.work() * play.body.chill.slows());
        if (swing.cuts() && !cuts) {
            // It is heard going through the air.
            play.heard(Sound.TERN_DIVE, play.player.x, play.player.y + 1.3, play.player.z, swing.heavy() ? 0.75f : 0.5f, swing.stabs() ? 2 : swing.heavy() ? 1.35f : 1.7f);
        }
        if (cuts || swing.cuts()) {
            goes();
        }
        strewn.tick(play.world, dt);
    }

    /** The blade went on a little: what was in its way? */
    private void goes() {
        float from = swing.from();
        float to = swing.to();
        double yaw = Math.toRadians(yaw());
        double pitch = Math.toRadians(pitch());
        float[] f = {(float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw))};
        // To their left and up, square to where they aim.
        float[] l = {(float) Math.sin(yaw), 0, (float) -Math.cos(yaw)};
        float[] u = {(float) (-Math.sin(pitch) * Math.cos(yaw)), (float) Math.cos(pitch), (float) (-Math.sin(pitch) * Math.sin(yaw))};
        float[] d = new float[3];
        for (int i = 0; i < 3; i++) {
            d[i] = l[i] * swing.left() + u[i] * swing.up();
        }
        if (swing.stabs()) {
            if (from < -0.25f && to >= -0.25f) {
                stabs(f);
            }
            return;
        }
        for (float a = Math.max(from, -WIDE); a < Math.min(to, WIDE); a += STEP) {
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            float[] ray = {f[0] * c + d[0] * s, f[1] * c + d[1] * s, f[2] * c + d[2] * s};
            float[] moves = {d[0] * c - f[0] * s, d[1] * c - f[1] * s, d[2] * c - f[2] * s};
            boolean ahead = Math.abs(a) <= AHEAD;
            if (!meets(ray, moves, f, ahead, a)) {
                return; // it was stopped
            }
            if (a + STEP > 0 && a <= 0 && !cut) {
                hews(f);
            }
        }
    }

    private void stabs(float[] f) {
        if (meets(f, f, f, true, 0) && !cut) {
            hews(f);
        }
    }

    /** What stands along a line, up to the first wall. False if the blade doesn't go on. */
    private boolean meets(float[] ray, float[] moves, float[] f, boolean ahead, float round) {
        double x = play.player.x;
        double y = play.player.y + play.player.eyes();
        double z = play.player.z;
        BlockRaycast.Hit wall = BlockRaycast.cast(play.world, x, y, z, ray[0], ray[1], ray[2], REACH);
        double free = wall == null ? REACH : Play.meets(wall, x, y, z, ray[0], ray[1], ray[2]);
        Object who = who(x, y, z, ray, (float) free, met);
        Town.Clash clash = play.town == null ? null : play.town.clash(x, y, z, ray[0], ray[1], ray[2], who == null ? free : spot(who).far(), 0.085);
        if (clash != null && !clash.who().dead() && !met.contains(clash.who())) {
            clashes(clash, x, y, z, ray, moves, f, swing.heavy());
            swing.bounces();
            return false;
        }
        if (who != null && !ahead && round < 0 && same(who, who(x, y, z, f, REACH, met))) {
            who = null; // it gets there in a moment: they aimed at that spot
        }
        if (who != null) {
            return cuts(who, x, y, z, ray, moves, f);
        }
        // Right beside them there is no room for it, and ahead of them it is stopped by what is hard.
        boolean near = free < (ahead ? 1.35 : 0.95) && Math.abs(round) < 0.8;
        if (near && wall != null && Play.bite(Kind.SWORD, wall.blockId()) <= 0 && VoxelType.isSolid(wall.blockId())) {
            double t = free - 0.03;
            play.powers.spark(wall.x(), wall.y(), wall.z(), x + ray[0] * t, y + ray[1] * t, z + ray[2] * t);
            play.heard(Sound.CHISEL, x + ray[0] * t, y + ray[1] * t, z + ray[2] * t, 1, 0.8f);
            swing.bounces();
            return false;
        }
        return true;
    }

    /** Where they aimed there is nobody: it goes for the leaves or whatever else is there. */
    private void hews(float[] f) {
        cut = true;
        play.hews(f[0], f[1], f[2]);
    }

    private Object who(double x, double y, double z, float[] ray, float free, Set<Object> met) {
        Town.Met p = play.town == null ? null : play.town.touch(x, y, z, ray[0], ray[1], ray[2], free, met);
        Pit.Met m = play.prey == null ? null : play.prey.pit.touch(x, y, z, ray[0], ray[1], ray[2], p == null ? free : p.spot().far(), met);
        return m != null ? m : p;
    }

    private static boolean same(Object a, Object b) {
        return b != null && whose(a) == whose(b);
    }

    private static Object whose(Object met) {
        return met instanceof Town.Met t ? t.who() : ((Pit.Met) met).what();
    }

    private static Touch.Spot spot(Object met) {
        return met instanceof Town.Met t ? t.spot() : ((Pit.Met) met).spot();
    }

    /** Whether the blade goes on. */
    private boolean cuts(Object who, double x, double y, double z, float[] ray, float[] moves, float[] f) {
        met.add(whose(who));
        cut = true;
        Cut c = lands(Kind.SWORD, swing.heavy(), swing.stabs(), force, who, x, y, z, ray, moves, f);
        if (c.glanced || c.stopped) {
            swing.bounces();
            return false;
        }
        swing.met(c.severed ? 0.8f : c.heavy ? 0.7f : 0.4f);
        force *= 0.6f;
        return true;
    }

    /** A blow with whatever it is lands on somebody, and is heard and seen to. */
    private Cut lands(Kind with, boolean heavy, boolean stab, float force, Object who, double x, double y, double z, float[] ray, float[] moves, float[] f) {
        Touch.Spot s = spot(who);
        double hx = x + ray[0] * s.far();
        double hy = y + ray[1] * s.far();
        double hz = z + ray[2] * s.far();
        Cut c = new Cut(with, heavy, stab, force, moves, f, hx, hy, hz, s, strewn);
        if (who instanceof Town.Met t) {
            play.town.cut(t, c);
        } else {
            play.prey.pit.cut((Pit.Met) who, c, play.prey);
        }
        if (c.glanced) {
            rings(hx, hy, hz, ray, heavy);
            return c;
        }
        play.heard(Sound.THUD, hx, hy, hz, c.heavy ? 0.9f : 0.5f, c.heavy ? 1.3f : 1.8f);
        play.heard(Sound.DIG_LEAVES, hx, hy, hz, 0.5f, c.severed ? 0.7f : 1.1f);
        if (c.severed) {
            play.heard(Sound.TOWN_CHOP, hx, hy, hz, 0.9f, 0.85f);
        }
        return c;
    }

    /** Metal on metal, or on a shell. {@code ray}: the way the blow came. */
    private void rings(double x, double y, double z, float[] ray, boolean heavy) {
        strewn.sparks(x, y, z, -ray[0] * 0.5f, 0.25f, -ray[2] * 0.5f, heavy ? 26 : 16);
        play.heard(Sound.HELMET_RING, x, y, z, 1, heavy ? 1.05f : 1.25f);
        play.heard(Sound.CHISEL, x, y, z, 0.7f, 0.9f);
    }

    private void clashes(Town.Clash at, double x, double y, double z, float[] ray, float[] moves, float[] f, boolean heavy) {
        met.add(at.who());
        cut = true;
        rings(x + ray[0] * at.far(), y + ray[1] * at.far(), z + ray[2] * at.far(), ray, heavy);
        float px = f[0] * 0.6f + moves[0] * 0.8f;
        float pz = f[2] * 0.6f + moves[2] * 0.8f;
        float n = Math.max(1e-3f, (float) Math.hypot(px, pz));
        play.town.parried(at.who(), px / n, pz / n, heavy);
    }

    // ------------------------------------------------------------------ every other weapon

    /** Round what they look at, so that a blow needn't be aimed to a hair: to the side and up, in radians. */
    private static final float[][] ROUND = {{0, 0}, {0.05f, 0}, {-0.05f, 0}, {0, 0.05f}, {0, -0.05f}, {0.1f, 0}, {-0.1f, 0}};

    /** What became of a blow: it met nobody, it landed, or it was thrown back. */
    enum Landed {NOBODY, HIT, BOUNCED}

    /** A blow with anything but a sword, which goes for what they look at. The same is in its way as in a sword's: weapons, plates and shells. */
    Landed lands(Kind with, float[] f, double free) {
        double x = play.player.x;
        double y = play.player.y + play.player.eyes();
        double z = play.player.z;
        float reach = (float) Math.min(free, with == Kind.SPEAR ? 3.6 : REACH);
        float level = Math.max(1e-3f, (float) Math.hypot(f[0], f[2]));
        met.clear();
        Cut.Way way = Cut.Way.of(with);
        boolean stab = way == Cut.Way.POINT || way == Cut.Way.PICK;
        // Down and a little to the left, as the arm goes.
        float[] moves = stab ? f : new float[]{f[0] * f[1] / level * 0.9f + f[2] / level * 0.44f, -level * 0.9f, f[2] * f[1] / level * 0.9f - f[0] / level * 0.44f};
        for (float[] r : ROUND) {
            float[] ray = {f[0] + f[2] / level * r[0] - f[0] * f[1] / level * r[1], f[1] + level * r[1], f[2] - f[0] / level * r[0] - f[2] * f[1] / level * r[1]};
            float n = (float) Math.sqrt(ray[0] * ray[0] + ray[1] * ray[1] + ray[2] * ray[2]);
            for (int i = 0; i < 3; i++) {
                ray[i] /= n;
            }
            Object who = who(x, y, z, ray, reach, met);
            if (who == null) {
                continue;
            }
            Town.Clash clash = play.town == null ? null : play.town.clash(x, y, z, ray[0], ray[1], ray[2], spot(who).far(), 0.1);
            if (clash != null) {
                clashes(clash, x, y, z, ray, moves, f, false);
                return Landed.BOUNCED;
            }
            Cut c = lands(with, false, stab, 1, who, x, y, z, ray, moves, f);
            return c.glanced ? Landed.BOUNCED : Landed.HIT;
        }
        return Landed.NOBODY;
    }

    /** Somebody's blow met what they hold, there. */
    void stopped(double x, double y, double z) {
        double yaw = Math.toRadians(play.player.yaw);
        rings(x, y, z, new float[]{(float) Math.cos(yaw), 0, (float) Math.sin(yaw)}, false);
        if (swing.coming()) {
            swing.bounces();
        }
    }
}
