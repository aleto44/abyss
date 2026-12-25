package com.example.abyss.play;

import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Strewn;
import com.example.abyss.life.Swing;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Weapon;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Sound;
import com.example.abyss.entity.BlockRaycast;
import com.example.abyss.world.voxel.VoxelType;

import java.util.HashSet;
import java.util.Set;

/**
 * Fighting with whatever a player has in their hand, or with their fists: a click is a quick blow, and holding the button draws it back for a heavy one, which
 * goes when it is let go. The way the look moves round the click is the way the weapon goes ({@link Flick}), as far as that is a way it goes at all
 * ({@link Weapon}). It goes through what was looked at then, wherever the look has gone on to, and meets things where it
 * is seen to: whoever stands in its way, what they hold, and the walls. The other button holds it up before them.
 */
public final class Blade {

    /** How soon after a click it is settled which way it goes, at the earliest and the latest, and from when on a held button means a heavy one. Seconds. */
    private static final double SETTLED = 0.08;
    private static final double LATEST = 0.15;
    private static final double HELD = 0.22;
    private static final double LETS = 0.05;
    /** So early a click counts for the next blow. */
    private static final double EARLY = 0.45;
    /** How far to each side of straight ahead it meets things, in radians. */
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
    /** They hold it up; and the fist that hits next. */
    private boolean up;
    private boolean kept;
    private boolean other;
    /** What swings the weapon now, by its kind: what they held when the blow began. */
    private Kind kind;
    private boolean mine;
    /** What they aimed at when it was settled, in degrees, and where they looked; and how fast they were following something. */
    private float aimYaw;
    private float aimPitch;
    private float lookYaw;
    private float lookPitch;
    private double aimedAt;
    private float[] follows = new float[2];

    /** How far round a Thin Edge has opened what stands there, and how far before the blade it does. */
    private double slit;
    private static final double LEADS = 0.4;

    private final Set<Object> met = new HashSet<>();
    private float force;
    private boolean cut;

    Blade(Play play) {
        this.play = play;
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
        is &= play.own.injuries.arms(com.example.abyss.item.Injuries.State.BROKEN) < 2; // with neither arm there is nothing to hit with
        if (is && !down) {
            clicked = now;
            waits = true;
        } else if (!is && down) {
            let = now;
        }
        down = is;
    }

    /** The way of the first blow that comes to mind with what they hold: for who has no mouse. */
    float[] way() {
        Weapon w = play.arts.weapon();
        return w == Weapon.SWORD ? new float[]{1, 0} : w.first();
    }

    /** One blow, for who has no mouse: to the left and up, or null for a stab. */
    public void act(float[] way, boolean heavy) {
        if (swing.ready()) {
            begin();
            mine = false;
            aim();
            if (heavy) {
                swing.hold();
                goes(way);
            } else {
                swing.aim(way);
            }
        }
    }

    /** Has what is thrown up over their shoulder, until {@link Swing#let}. */
    void raises(Weapon w) {
        if (swing.ready()) {
            swing.drop();
            swing.with(w, play.leftly());
            begin();
            mine = false;
            swing.pitch();
        }
    }

    /** Pushes with both hands. */
    public void shoves() {
        if (!swing.ready() || !play.fights()) {
            return;
        }
        begin();
        mine = false;
        swing.shove();
        play.body.spends(Numbers.SHOVE_BREATH);
    }

    /** Holds it up before them, or lets it down. */
    public void wards(boolean is) {
        up = is || kept;
    }

    /** Keeps it up, or not any more, whatever the button does: for who has no mouse. */
    public void keeps(boolean is) {
        kept = is;
        up = is;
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
        goes(way);
    }

    /** What they hold back goes into the ground before them. */
    void pounds() {
        aim();
        swing.pounds();
        play.player.faceAim(0.8f);
    }

    /** What they held back is let go of, that way. */
    private void goes(float[] way) {
        if (!play.arts.leaps(swing)) {
            swing.let(way);
        }
    }

    /** What falls on them doesn't care for what they hold up: whoever is under a thing that comes over, from so far round to so far round, is hit. */
    void smashes(float from, float to) {
        double x = play.player.x;
        double y = play.player.y + play.player.eyes();
        double z = play.player.z;
        double yaw = Math.toRadians(yaw());
        float[] f = {(float) Math.cos(yaw), 0, (float) Math.sin(yaw)};
        float[] down = {0, -1, 0};
        for (float a = Math.max(from, -1.2f); a < to; a += STEP) {
            for (float side = -0.16f; side < 0.2f; side += 0.16f) {
                float[] ray = beside(round(f, down, a), new float[]{side, 0});
                double far = play.arts.ground.free(x, y, z, ray, Slam.AHEAD + 0.45);
                for (Object who = who(x, y, z, ray, (float) far, met); who != null; who = who(x, y, z, ray, (float) far, met)) {
                    met.add(whose(who));
                    cut = true;
                    float[] moves = moves(f, down, a);
                    play.arts.lands(swing, lands(null, kind, swing.with(), true, false, 1, play.arts.more(swing, moves), false, who, x, y, z, ray, moves, f, true), who, moves);
                }
            }
        }
    }

    /** Whether they are under water: there only what is pushed gets anywhere, and what is swung is held back by it. */
    private boolean under() {
        return play.player.submerged > 0.7f;
    }

    /** How much of a blow is left of it where they are. */
    private float wet(boolean stab) {
        return !under() ? 1 : stab ? 0.9f : 0.2f;
    }

    private void begin() {
        kind = play.arts.with();
        Weapon w = play.arts.weapon();
        play.arts.begins(w);
        other = w.paired() && !other;
        swing.with(w, play.leftly() || other && play.own.injuries.of(com.example.abyss.item.Injuries.Part.LEFT_ARM).ordinal() < 2);
        swing.draw();
        met.clear();
        slit = -WIDE;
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
        if (waits && swing.ready() && play.fights() && play.arts.frees()) {
            waits = false;
            begin();
        }
        if (swing.holds()) {
            play.player.faceAim(0.3f);
        }
        if (!mine || !swing.coming() || swing.leaping()) {
            return;
        }
        if (swing.holds()) {
            if (down) {
                aim(); // it goes for what they look at when they let go
            } else if (now - let >= LETS && swing.lifted()) {
                play.body.spends(Numbers.HEAVY_BREATH);
                goes(flick.way(let, now));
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
        if (!play.fights() || swing.on() && !swing.pitches() && kind != play.arts.with() && !play.arts.follows()) {
            swing.drop();
            waits = false;
        }
        Weapon w = play.arts.weapon();
        if (up && play.fights() && w.guards() && !waits && play.arts.frees()) {
            if (!swing.wards() && swing.ready()) {
                kind = play.arts.with();
                swing.with(w, play.leftly());
                aim();
                swing.ward(true);
            }
            aim();
            swing.braces(Math.hypot(play.player.wentX, play.player.wentZ) < 1);
            play.player.faceAim(0.3f);
        } else {
            swing.ward(false);
        }
        minds();
        boolean cuts = swing.cuts();
        swing.tick(dt * play.arts.handy.slowed() * play.arms() * play.body.chill.hands() * (play.body.winded() ? Numbers.WINDED : 1) * (under() ? swing.stabs() ? 0.85f : 0.55f : 1));
        if (swing.cuts() && !cuts) {
            // It is heard going through the air: what is light whistles, and what is heavy hums.
            float loud = swing.heavy() ? 0.75f : 0.5f;
            if (swing.with() == Weapon.SWORD) {
                play.heard(Sound.TERN_DIVE, play.player.x, play.player.y + 1.3, play.player.z, loud, swing.stabs() ? 2 : swing.heavy() ? 1.35f : 1.7f);
            } else if (swing.with() == Weapon.THIN_EDGE) {
                play.heard(Sound.TERN_DIVE, play.player.x, play.player.y + 1.3, play.player.z, loud * 0.45f, 2.3f); // hardly anything is there
            } else {
                play.heard(Sound.SWISH, play.player.x, play.player.y + 1.3, play.player.z, loud, (swing.heavy() ? 0.85f : 1.1f) - 0.3f * swing.with().lug);
            }
        }
        if (cuts || swing.cuts()) {
            goes();
        }
        if (swing.leaping()) {
            aimPitch *= 0.8f; // it goes by up and down, and not by where they look
            follows = new float[2];
        } else if (swing.coming() && swing.aimed() && !swing.pitches()) {
            minds(axes());
        }
        strewn.tick(play.world, dt);
    }

    /** The blade went on a little: what was in its way? */
    private void goes() {
        if (swing.pitches()) {
            return; // it leaves the hand: Aiming
        }
        silk();
        float from = swing.from();
        float to = swing.to();
        float[][] axes = axes();
        float[] f = axes[0];
        float[] d = axes[1];
        if (play.arts.replaces(swing) || play.arts.follows()) {
            if (from < -0.25f && to >= -0.25f && !play.arts.follows()) {
                play.arts.launches(swing, f, d);
            }
            return;
        }
        if (swing.stabs()) {
            if (from < -0.25f && to >= -0.25f) {
                if (swing.shoves()) {
                    pushes(f);
                } else if (swing.with().through()) {
                    passes(f, f, f, 0);
                    play.arts.sweeps(swing, fan(f, upright(f), -0.09, 0.09), true);
                } else {
                    stabs(f);
                    play.arts.sweeps(swing, fan(f, upright(f), -0.05, 0.05), true);
                }
            }
            return;
        }
        if (swing.with().through()) {
            for (float a = Math.max(from, -WIDE); a < Math.min(to, WIDE); a += STEP) {
                passes(round(f, d, a), moves(f, d, a), f, a);
            }
            if (swing.with() == Weapon.THIN_EDGE) {
                // The slit opens where the edge is, a hair before it, so that it is there to be seen as the edge goes by; and what it frees lets go once it is through.
                double on = Math.min(WIDE, to + LEADS);
                if (on > slit) {
                    play.arts.slits(fan(f, d, slit, on), swing.heavy(), slit <= -WIDE, on >= WIDE);
                    slit = on;
                }
            } else if (from < 0 && to >= 0) {
                play.arts.sweeps(swing, fan(f, d, -WIDE, WIDE), true);
            }
            return;
        }
        if (from < WIDE * 0.6f && to >= WIDE * 0.6f) {
            play.arts.sweeps(swing, fan(f, d, -WIDE, WIDE), false);
        }
        for (float a = Math.max(from, -WIDE); a < Math.min(to, WIDE); a += STEP) {
            boolean ahead = Math.abs(a) <= AHEAD;
            if (!meets(round(f, d, a), moves(f, d, a), f, ahead, a)) {
                if (swing.with() == Weapon.STANDING_CUT) {
                    play.arts.sweeps(swing, fan(f, d, -WIDE, a), false); // as far as it got, it stays
                }
                return; // it was stopped
            }
            if (swing.stands()) {
                return; // it went no further than that yet
            }
            if (a + STEP > 0 && a <= 0 && !cut) {
                hews(f);
            }
        }
    }

    /** What the blade goes over. */
    private com.example.abyss.art.Fan fan(float[] f, float[] d, double from, double to) {
        return new com.example.abyss.art.Fan(play.player.x, play.player.y + play.player.eyes(), play.player.z, f.clone(), d.clone(), from, to, 0.35, reach());
    }

    /** Up, square to the way they look. */
    private static float[] upright(float[] f) {
        float level = Math.max(1e-3f, (float) Math.hypot(f[0], f[2]));
        return new float[]{-f[1] * f[0] / level, level, -f[1] * f[2] / level};
    }

    /** What nothing stops goes along a line: whoever is there is hit, one behind the other, and what they held up is in two. */
    private void passes(float[] ray, float[] moves, float[] f, float round) {
        double x = play.player.x;
        double y = play.player.y + play.player.eyes();
        double z = play.player.z;
        double far = play.arts.through(swing.with(), x, y, z, ray, reach());
        Town.Clash clash = play.town == null ? null : play.town.clash(x, y, z, ray[0], ray[1], ray[2], far, 0.085);
        if (clash != null && !clash.who().dead() && swing.with() == Weapon.THIN_EDGE) {
            play.arts.parts(clash.who(), x + ray[0] * clash.far(), y + ray[1] * clash.far(), z + ray[2] * clash.far());
            swing.arrives(x + ray[0] * clash.far(), y + ray[1] * clash.far(), z + ray[2] * clash.far(), swing.stabs() ? 0 : round);
        }
        for (Object who = who(x, y, z, ray, (float) far, met); who != null; who = who(x, y, z, ray, (float) far, met)) {
            double to = spot(who).far();
            swing.arrives(x + ray[0] * to, y + ray[1] * to, z + ray[2] * to, swing.stabs() ? 0 : round);
            met.add(whose(who));
            cut = true;
            play.arts.lands(swing, lands(null, kind, swing.with(), swing.heavy(), swing.stabs(), wet(swing.stabs()), play.arts.more(swing, moves), false, who, x, y, z, ray, moves, f, true), who, moves);
        }
    }

    /** An edge goes through every strand on its way, and takes something off what they are wound in themselves. */
    private void silk() {
        if (play.prey == null || swing.shoves() || !swing.with().way(swing.stabs()).opens()) {
            return;
        }
        double x = play.player.x;
        double y = play.player.y + play.player.eyes();
        double z = play.player.z;
        float[][] axes = axes();
        if (swing.stabs()) {
            if (swing.from() < -0.25f && swing.to() >= -0.25f) {
                play.prey.slashes(x, y, z, axes[0], reach());
            }
            return;
        }
        for (float a = Math.max(swing.from(), -WIDE); a < Math.min(swing.to(), WIDE); a += STEP) {
            play.prey.slashes(x, y, z, round(axes[0], axes[1], a), reach());
        }
        if (swing.from() < 0 && swing.to() >= 0 && play.prey.swathed() > 0) {
            play.prey.swathe(-0.07f);
        }
    }

    /** Which way a blow points that is so far round, and which way it goes there. */
    private static float[] round(float[] f, float[] d, float a) {
        float c = (float) Math.cos(a);
        float s = (float) Math.sin(a);
        return new float[]{f[0] * c + d[0] * s, f[1] * c + d[1] * s, f[2] * c + d[2] * s};
    }

    private static float[] moves(float[] f, float[] d, float a) {
        float c = (float) Math.cos(a);
        float s = (float) Math.sin(a);
        return new float[]{d[0] * c - f[0] * s, d[1] * c - f[1] * s, d[2] * c - f[2] * s};
    }

    /** What the blow that is coming would land on as things stand, so that they are seen to go for that. */
    private void minds(float[][] axes) {
        double x = play.player.x;
        double y = play.player.y + play.player.eyes();
        double z = play.player.z;
        float[] f = axes[0];
        if (swing.shoves()) {
            for (float[] r : WIDELY) {
                if (minds(x, y, z, shoved(f, r), SHOVES, f, 0)) {
                    return;
                }
            }
        } else if (swing.stabs()) {
            for (float[] r : ROUND) {
                if (minds(x, y, z, beside(f, r), reach(), f, 0)) {
                    return;
                }
            }
        } else {
            for (float a = Math.max(swing.to(), -WIDE); a < WIDE; a += STEP) {
                if (minds(x, y, z, round(f, axes[1], a), reach(), f, a)) {
                    return;
                }
            }
        }
        if (met.isEmpty()) {
            swing.goesForNothing();
        }
    }

    private boolean minds(double x, double y, double z, float[] ray, float reach, float[] f, float a) {
        BlockRaycast.Hit wall = BlockRaycast.cast(play.world, x, y, z, ray[0], ray[1], ray[2], reach);
        double far = wall == null ? reach : Play.meets(wall, x, y, z, ray[0], ray[1], ray[2]);
        Object who = who(x, y, z, ray, (float) far, met);
        if (who != null) {
            far = spot(who).far();
        }
        Town.Clash clash = play.town == null || swing.shoves() || swing.with().roundabout() ? null : play.town.clash(x, y, z, ray[0], ray[1], ray[2], far, 0.085);
        if (clash != null && !clash.who().dead() && !met.contains(clash.who())) {
            far = clash.far();
        } else if (who != null && a < -AHEAD && same(who, who(x, y, z, f, reach, met))) {
            return false; // it gets there in a moment: they aimed at that spot
        } else if (who == null && !stops(wall, far, Math.abs(a) <= AHEAD, a)) {
            return false;
        }
        swing.goesFor(x + ray[0] * far, y + ray[1] * far, z + ray[2] * far, a);
        return true;
    }

    /** Right beside them there is no room for a blow, and ahead of them it is stopped by what is hard. */
    private boolean stops(BlockRaycast.Hit wall, double free, boolean ahead, float round) {
        return wall != null && !swing.shoves() && free < (ahead ? 1.35 : 0.95) && Math.abs(round) < 0.8 && VoxelType.isSolid(wall.blockId()) && !yields(wall.blockId());
    }

    /** Where they aim, and square to that the way the blow goes. */
    private float[][] axes() {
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
        return new float[][]{f, d};
    }

    private void stabs(float[] f) {
        if (swing.with() != Weapon.SWORD) {
            // A fist, or the end of a staff, is wider than a point: it needn't be aimed to a hair.
            for (float[] r : ROUND) {
                float[] ray = beside(f, r);
                if (who(play.player.x, play.player.y + play.player.eyes(), play.player.z, ray, reach(), met) != null) {
                    if (!meets(ray, f, f, true, 0) || cut) {
                        return;
                    }
                }
            }
        }
        if (meets(f, f, f, true, 0) && !cut) {
            hews(f);
        }
    }

    /** From their eyes, in blocks. */
    private float reach() {
        return swing.with().reaches(swing.stabs(), swing.heavy());
    }

    /** A line a little beside another, to the side and up in radians. */
    private static float[] beside(float[] f, float[] r) {
        float level = Math.max(1e-3f, (float) Math.hypot(f[0], f[2]));
        float[] ray = {f[0] + f[2] / level * r[0] - f[0] * f[1] / level * r[1], f[1] + level * r[1], f[2] - f[0] / level * r[0] - f[2] * f[1] / level * r[1]};
        float n = (float) Math.sqrt(ray[0] * ray[0] + ray[1] * ray[1] + ray[2] * ray[2]);
        for (int i = 0; i < 3; i++) {
            ray[i] /= n;
        }
        return ray;
    }

    /** Whether somebody or something is before them that a blow could meet: then a click is one, and else it is work. */
    boolean faces() {
        double yaw = Math.toRadians(play.player.aimYaw());
        double pitch = Math.toRadians(play.player.aimPitch());
        float[] f = {(float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw))};
        double y = play.player.y + play.player.eyes();
        float far = play.arts.weapon().reach + 0.4f;
        for (float a = -0.36f; a < 0.4f; a += 0.12f) {
            for (float b = -0.24f; b < 0.3f; b += 0.24f) {
                float[] ray = beside(f, new float[]{a, b});
                BlockRaycast.Hit wall = BlockRaycast.cast(play.world, play.player.x, y, play.player.z, ray[0], ray[1], ray[2], far);
                double free = wall == null ? far : Play.meets(wall, play.player.x, y, play.player.z, ray[0], ray[1], ray[2]);
                if (who(play.player.x, y, play.player.z, ray, (float) free, Set.of()) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Somebody pushed them: what they held up is out of the way, and what they were at is over. */
    void pushed() {
        if (swing.wards()) {
            swing.knocked(true);
        } else if (swing.coming()) {
            swing.bounces();
        }
    }

    /** Both hands meet whoever is right before them: people and what weighs no more than they do go back, and whoever pushes something heavy goes back themselves. */
    private void pushes(float[] f) {
        double x = play.player.x;
        double y = play.player.y + play.player.eyes();
        double z = play.player.z;
        float[] l = level(f);
        // Who comes running pushes harder.
        float runs = Math.max(0, (float) (play.player.wentX * l[0] + play.player.wentZ * l[2]));
        float how = (1 + 0.16f * Math.min(8, runs)) * play.own.injuries.work() * (play.body.winded() ? 0.6f : 1);
        for (float[] r : WIDELY) {
            float[] ray = shoved(f, r);
            Object who = who(x, y, z, ray, SHOVES, met);
            if (who == null) {
                continue;
            }
            Touch.Spot s = spot(who);
            play.heard(Sound.HIT_FLESH, x + l[0] * s.far(), y - 0.3, z + l[2] * s.far(), 0.6f, 0.8f);
            swing.arrives(x + ray[0] * s.far(), y + ray[1] * s.far(), z + ray[2] * s.far(), 0);
            swing.met(0.6f);
            boolean thrown = play.arts.shoved(who, x, y, z, ray);
            play.grown.touches(play.arts.ground.being(who));
            if (thrown) {
                return;
            }
            float back = who instanceof Town.Met t ? play.town.shoves(t.who(), l[0], l[2], how) : play.prey.pit.shoves((Pit.Met) who, l[0], l[2], how, play.prey);
            play.player.vx -= l[0] * back;
            play.player.vz -= l[2] * back;
            return;
        }
    }

    /** From how far off somebody can be pushed. */
    private static final float SHOVES = 1.7f;

    private static float[] level(float[] f) {
        float level = Math.max(1e-3f, (float) Math.hypot(f[0], f[2]));
        return new float[]{f[0] / level, 0, f[2] / level};
    }

    private static float[] shoved(float[] f, float[] r) {
        float[] l = level(f);
        return beside(new float[]{l[0], f[1] * 0.6f - 0.15f, l[2]}, r);
    }

    private static final float[][] WIDELY = {{0, 0}, {0.2f, 0}, {-0.2f, 0}, {0, -0.3f}, {0.2f, -0.3f}, {-0.2f, -0.3f}, {0, -0.6f}, {0.4f, -0.2f}, {-0.4f, -0.2f}};

    /** What stands along a line, up to the first wall. False if the blade doesn't go on. */
    private boolean meets(float[] ray, float[] moves, float[] f, boolean ahead, float round) {
        double x = play.player.x;
        double y = play.player.y + play.player.eyes();
        double z = play.player.z;
        float reach = reach();
        BlockRaycast.Hit wall = BlockRaycast.cast(play.world, x, y, z, ray[0], ray[1], ray[2], reach);
        double free = wall == null ? reach : Play.meets(wall, x, y, z, ray[0], ray[1], ray[2]);
        Object who = who(x, y, z, ray, (float) free, met);
        // The end of a flail goes round whatever is held up.
        Town.Clash clash = play.town == null || swing.with().roundabout() ? null : play.town.clash(x, y, z, ray[0], ray[1], ray[2], who == null ? free : spot(who).far(), 0.085);
        if (clash != null && !clash.who().dead() && !met.contains(clash.who())) {
            clashes(clash, x, y, z, ray, moves, f, swing.heavy());
            swing.arrives(x + ray[0] * clash.far(), y + ray[1] * clash.far(), z + ray[2] * clash.far(), swing.stabs() ? 0 : round);
            swing.bounces();
            return false;
        }
        if (who != null && !ahead && round < 0 && same(who, who(x, y, z, f, reach, met))) {
            who = null; // it gets there in a moment: they aimed at that spot
        }
        if (who != null) {
            double far = spot(who).far();
            swing.arrives(x + ray[0] * far, y + ray[1] * far, z + ray[2] * far, swing.stabs() ? 0 : round);
            return cuts(who, x, y, z, ray, moves, f);
        }
        if (stops(wall, free, ahead, round)) {
            double t = free - 0.03;
            if (ahead && !cut) {
                hews(f); // what it bites it bites here too
            }
            play.powers.spark(wall.x(), wall.y(), wall.z(), x + ray[0] * t, y + ray[1] * t, z + ray[2] * t);
            boolean rings = swing.with() == Weapon.SWORD || swing.with().way(swing.stabs()).opens();
            play.heard(rings ? Sound.CHISEL : swing.with().way(false) == Cut.Way.WEIGHT ? Sound.ROCK_HIT : Sound.HIT_WOOD, x + ray[0] * t, y + ray[1] * t, z + ray[2] * t, rings ? 1 : 0.7f, 0.8f);
            swing.arrives(x + ray[0] * free, y + ray[1] * free, z + ray[2] * free, swing.stabs() ? 0 : round);
            play.arts.meetsWall(swing, x + ray[0] * free, y + ray[1] * free, z + ray[2] * free, ray, swing.stabs() ? ray : moves);
            swing.bounces();
            return false;
        }
        return true;
    }

    /** What anything goes through that is swung at it. */
    private static boolean yields(int block) {
        VoxelType t = VoxelType.byId(block);
        return t == VoxelType.LEAVES || t == VoxelType.VINE || t == VoxelType.CROP || t == VoxelType.SILK;
    }

    /** Where they aimed there is nobody: it goes for the leaves or whatever else is there. */
    private void hews(float[] f) {
        cut = true;
        play.hews(f[0], f[1], f[2]);
    }

    Object who(double x, double y, double z, float[] ray, float free, java.util.Collection<Object> met) {
        Town.Met p = play.town == null ? null : play.town.touch(x, y, z, ray[0], ray[1], ray[2], free, met);
        Pit.Met m = play.prey == null ? null : play.prey.pit.touch(x, y, z, ray[0], ray[1], ray[2], p == null ? free : p.spot().far(), met);
        return m != null ? m : p;
    }

    private static boolean same(Object a, Object b) {
        return b != null && whose(a) == whose(b);
    }

    static Object whose(Object met) {
        return met instanceof Town.Met t ? t.who() : ((Pit.Met) met).what();
    }

    static Touch.Spot spot(Object met) {
        return met instanceof Town.Met t ? t.spot() : ((Pit.Met) met).spot();
    }

    /** Whether the blade goes on. */
    private boolean cuts(Object who, double x, double y, double z, float[] ray, float[] moves, float[] f) {
        met.add(whose(who));
        cut = true;
        if (play.arts.keeps(swing, who, x, y, z, ray, moves)) {
            swing.rests();
            return false;
        }
        Cut c = lands(null, kind, swing.with(), swing.heavy(), swing.stabs(), force * wet(swing.stabs()), play.arts.more(swing, moves), false, who, x, y, z, ray, moves, f, true);
        play.arts.lands(swing, c, who, moves);
        if (c.glanced || c.stopped) {
            swing.bounces();
            return false;
        }
        Weapon w = swing.with();
        if (c.bitten) {
            swing.sticks(Maw.hangs(c)); // it won't let go so soon
            return false;
        }
        if (w.sticks() && c.heavy && !c.stab && !c.severed && !(w.eats() && c.killed) && c.met != com.example.abyss.life.Hide.CLOTH) {
            swing.sticks(w == Weapon.AXE || w.eats() ? 0.3f : 0.42f); // it has to be wrenched out
            return false;
        }
        if (!c.way.opens() && !(c.felled && w.grip.both())) {
            swing.rests(); // it has given all it had
            return false;
        }
        swing.met(c.severed ? 0.8f : c.heavy ? 0.7f : 0.4f);
        force *= 0.6f;
        return true;
    }

    /**
     * Something in the air has come so far: who is in its way?
     *
     * @return whether it stays with whoever it met, or is done with
     */
    boolean flies(com.example.abyss.life.Shots.Shot s, Set<Object> met, float[] d, float far) {
        Object who = who(s.x, s.y, s.z, d, far, met);
        Town.Clash clash = play.town == null ? null : play.town.clash(s.x, s.y, s.z, d[0], d[1], d[2], who == null ? far : spot(who).far(), 0.05, 0);
        if (clash != null && !clash.who().dead()) {
            double x = s.x + d[0] * clash.far();
            double y = s.y + d[1] * clash.far();
            double z = s.z + d[2] * clash.far();
            rings(x, y, z, d, false, s.kind(), clash.who().weapon());
            play.town.parried(clash.who(), d[0], d[2], false);
            s.met = clash.who();
            s.glances(0.15);
            return false;
        }
        if (who == null) {
            return false;
        }
        Weapon w = Weapon.of(s.kind());
        boolean stab = w.thrust.opens() && (s.straight() || w != Weapon.CLEAVER && w != Weapon.AXE);
        // What turns over comes down on them; what is heavy enough does all that a heavy blow does.
        float[] moves = stab ? d : new float[]{d[0] * 0.5f, -0.86f, d[2] * 0.5f};
        boolean heavy = w == Weapon.SPEAR || w == Weapon.AXE || w == Weapon.HAMMER;
        Cut c = lands(s.item, s.kind(), heavy, stab, Math.min(1, s.force * (float) Math.min(1.1, s.speed() / 16)), true, who, s.x, s.y, s.z, d, moves, d);
        s.met = whose(who);
        if (play.arts.around.pins.goesIn(s.item, c, who)) {
            return true;
        }
        if (c.stuck) {
            play.arts.around.tied.lands(s, s.x + d[0] * (spot(who).far() - 0.3), s.y + d[1] * (spot(who).far() - 0.3), s.z + d[2] * (spot(who).far() - 0.3), false);
            return true; // it is in them
        }
        s.x += d[0] * (spot(who).far() - 0.05);
        s.y += d[1] * (spot(who).far() - 0.05);
        s.z += d[2] * (spot(who).far() - 0.05);
        s.glances(c.glanced ? 0.22 : 0.08);
        return false;
    }

    private Cut lands(com.example.abyss.item.Item thrown, Kind with, boolean heavy, boolean stab, float force, boolean flew, Object who, double x, double y, double z, float[] ray,
                      float[] moves, float[] f) {
        return lands(thrown, with, thrown == null ? Weapon.of(with) : Weapon.of(thrown), heavy, stab, force, 1, flew, who, x, y, z, ray, moves, f, true);
    }

    /**
     * A blow with whatever it is lands on somebody, and is heard and seen to.
     *
     * @param more how many times as hard it is as such a blow is
     * @param mine whether it is the player's: nobody holds somebody else's against them
     */
    Cut lands(com.example.abyss.item.Item thrown, Kind with, Weapon weapon, boolean heavy, boolean stab, float force, float more, boolean flew, Object who, double x, double y, double z,
              float[] ray, float[] moves, float[] f, boolean mine) {
        Touch.Spot s = spot(who);
        double hx = x + ray[0] * s.far();
        double hy = y + ray[1] * s.far();
        double hz = z + ray[2] * s.far();
        Cut c = new Cut(with, weapon, heavy, stab, force, moves, f, hx, hy, hz, s, strewn);
        c.more = more;
        c.flew = flew;
        c.thrown = thrown;
        if (who instanceof Town.Met t) {
            if (mine) {
                play.town.cut(t, c);
            } else {
                play.town.folk.astray(t.who(), c, play.town);
            }
        } else {
            play.prey.pit.cut((Pit.Met) who, c, mine ? play.prey : null);
        }
        sounds(c, ray);
        return c;
    }

    /** What it sounds like, by what hit and what was hit. */
    private void sounds(Cut c, float[] ray) {
        double x = c.x;
        double y = c.y;
        double z = c.z;
        boolean heavy = c.heavy;
        com.example.abyss.life.Hide on = c.met == null ? com.example.abyss.life.Hide.FLESH : c.met;
        boolean metal = metal(c.with);
        switch (on) {
            case PLATE -> {
                if (metal && !c.way.breaks()) {
                    rings(x, y, z, ray, heavy, c.with, Kind.SWORD);
                } else if (c.way == Cut.Way.BLUNT) {
                    play.heard(Sound.HIT_WOOD, x, y, z, 0.6f, 1);
                    play.heard(Sound.HIT_PLATE, x, y, z, 0.25f, 1.3f);
                } else {
                    strewn.sparks(x, y, z, -ray[0] * 0.5f, 0.25f, -ray[2] * 0.5f, heavy ? 12 : 6);
                    play.heard(Sound.HIT_PLATE, x, y, z, heavy ? 1 : 0.75f, heavy ? 0.85f : 1.05f);
                }
            }
            case SHELL -> {
                boolean gives = c.answer.trace() == com.example.abyss.life.Hide.Trace.CRACK || !c.glanced;
                if (!gives && metal && c.way == Cut.Way.EDGE) {
                    rings(x, y, z, ray, heavy, c.with, Kind.SWORD);
                } else {
                    play.heard(gives ? Sound.SHELL_CRACKS : Sound.HIT_SHELL, x, y, z, heavy ? 0.9f : 0.6f, heavy ? 0.9f : 1.15f);
                }
            }
            case HORN -> play.heard(Sound.HIT_WOOD, x, y, z, heavy ? 0.9f : 0.6f, 0.8f);
            case QUILT -> {
                play.heard(Sound.THUD, x, y, z, heavy ? 0.7f : 0.45f, 0.8f);
                play.heard(Sound.DIG_LEAVES, x, y, z, 0.5f, 1.1f);
            }
            case BOILED -> play.heard(Sound.HIT_WOOD, x, y, z, heavy ? 0.9f : 0.6f, 0.65f);
            case CLOTH -> play.heard(Sound.DIG_LEAVES, x, y, z, 0.5f, 0.8f);
            default -> {
                if (c.way.opens()) {
                    play.heard(Sound.THUD, x, y, z, heavy ? 0.9f : 0.5f, heavy ? 1.3f : 1.8f);
                    play.heard(Sound.DIG_LEAVES, x, y, z, 0.5f, c.severed ? 0.7f : 1.1f);
                } else {
                    play.heard(Sound.HIT_FLESH, x, y, z, heavy ? 1 : 0.7f, (c.with == null ? 1.25f : 1) * (heavy ? 0.85f : 1.05f));
                }
            }
        }
        if (c.severed) {
            play.heard(Sound.TOWN_CHOP, x, y, z, 0.9f, 0.85f);
        }
        if (c.broke) {
            play.heard(Sound.HIT_BONE, x, y, z, 0.9f, 1);
        }
    }

    /** A blow at them meets what they wear: it rings, and sparks if it was iron too. */
    void clangs(com.example.abyss.life.Armor.Met m, com.example.abyss.item.Injuries.Part at, Cut.Way way, boolean heavy) {
        var p = play.player;
        double yaw = Math.toRadians(p.yaw);
        double fx = Math.cos(yaw);
        double fz = Math.sin(yaw);
        double ahead = at.arm() ? 0.05 : m.place() == com.example.abyss.life.Armor.Place.BACK ? -0.24 : 0.24;
        double left = at == com.example.abyss.item.Injuries.Part.LEFT_ARM ? 0.27 : at == com.example.abyss.item.Injuries.Part.RIGHT_ARM ? -0.27 : 0;
        double x = p.x + fx * ahead + fz * left;
        double y = p.y + p.eyes() - 0.4;
        double z = p.z + fz * ahead - fx * left;
        if (m.armor() == com.example.abyss.life.Armor.QUILT) {
            play.heard(Sound.THUD, x, y, z, heavy ? 0.7f : 0.45f, 0.8f);
            if (way.opens()) {
                play.heard(Sound.DIG_LEAVES, x, y, z, 0.6f, 1.2f);
            }
            return;
        }
        if (m.armor() == com.example.abyss.life.Armor.BOILED) {
            play.heard(Sound.HIT_WOOD, x, y, z, heavy ? 0.9f : 0.6f, m.trace() == com.example.abyss.life.Hide.Trace.SPLIT ? 0.55f : 0.7f);
            return;
        }
        if (way.opens()) {
            strewn.sparks(x, y, z, (float) fx * 0.3f, 0.3f, (float) fz * 0.3f, heavy ? 12 : 7);
        }
        play.heard(Sound.HIT_PLATE, x, y, z, heavy ? 1 : 0.75f, (way.breaks() ? 0.8f : 1.05f) * (heavy ? 0.92f : 1));
    }

    private static boolean metal(Kind k) {
        Weapon w = Weapon.of(k);
        return w.swung.opens() || w == Weapon.HAMMER || w == Weapon.SPEAR || w == Weapon.TONGS || w == Weapon.ANCHOR || w == Weapon.HOE;
    }

    /** One weapon on another. {@code ray}: the way the blow came. */
    private void rings(double x, double y, double z, float[] ray, boolean heavy, Kind with, Kind on) {
        boolean metal = metal(with);
        boolean both = metal && metal(on) && on != Kind.SPEAR;
        if (both) {
            strewn.sparks(x, y, z, -ray[0] * 0.5f, 0.25f, -ray[2] * 0.5f, heavy ? 26 : 16);
            play.heard(Sound.HELMET_RING, x, y, z, 1, heavy ? 1.05f : 1.25f);
            play.heard(Sound.CHISEL, x, y, z, 0.7f, 0.9f);
        } else {
            play.heard(Sound.HIT_WOOD, x, y, z, heavy ? 1 : 0.7f, heavy ? 0.9f : 1.1f);
        }
    }

    private void clashes(Town.Clash at, double x, double y, double z, float[] ray, float[] moves, float[] f, boolean heavy) {
        met.add(at.who());
        cut = true;
        rings(x + ray[0] * at.far(), y + ray[1] * at.far(), z + ray[2] * at.far(), ray, heavy, kind, at.who().weapon());
        float px = f[0] * 0.6f + moves[0] * 0.8f;
        float pz = f[2] * 0.6f + moves[2] * 0.8f;
        float n = Math.max(1e-3f, (float) Math.hypot(px, pz));
        play.town.parried(at.who(), px / n, pz / n, heavy);
    }

    // ------------------------------------------------------------------ work that somebody walks into

    /** Round what they look at, so that a blow needn't be aimed to a hair: to the side and up, in radians. */
    private static final float[][] ROUND = {{0, 0}, {0.05f, 0}, {-0.05f, 0}, {0, 0.05f}, {0, -0.05f}, {0.1f, 0}, {-0.1f, 0}};

    /** What became of a blow: it met nobody, it landed, or it was thrown back. */
    enum Landed {NOBODY, HIT, BOUNCED}

    /** A blow that was meant for a block, on whoever stepped in: it goes for what they look at. The same is in its way as in a sword's: weapons, plates and shells. */
    Landed lands(Kind with, float[] f, double free) {
        double x = play.player.x;
        double y = play.player.y + play.player.eyes();
        double z = play.player.z;
        float reach = (float) Math.min(free, Weapon.of(with).reach);
        float level = Math.max(1e-3f, (float) Math.hypot(f[0], f[2]));
        met.clear();
        boolean stab = Weapon.of(with).swung == Cut.Way.BLUNT && Weapon.of(with).thrust == Cut.Way.POINT;
        // Down and a little to the left, as the arm goes.
        float[] moves = stab ? f : new float[]{f[0] * f[1] / level * 0.9f + f[2] / level * 0.44f, -level * 0.9f, f[2] * f[1] / level * 0.9f - f[0] / level * 0.44f};
        for (float[] r : ROUND) {
            float[] ray = beside(f, r);
            Object who = who(x, y, z, ray, reach, met);
            if (who == null) {
                continue;
            }
            Town.Clash clash = play.town == null ? null : play.town.clash(x, y, z, ray[0], ray[1], ray[2], spot(who).far(), 0.1);
            if (clash != null) {
                kind = with;
                clashes(clash, x, y, z, ray, moves, f, false);
                return Landed.BOUNCED;
            }
            Cut c = lands(null, with, false, stab, 1, false, who, x, y, z, ray, moves, f);
            return c.glanced ? Landed.BOUNCED : Landed.HIT;
        }
        return Landed.NOBODY;
    }

    /** Somebody's blow met what they hold, there. */
    void stopped(double x, double y, double z, boolean heavy) {
        double yaw = Math.toRadians(play.player.yaw);
        Kind with = play.own.hand == null ? null : play.own.hand.kind();
        rings(x, y, z, new float[]{(float) Math.cos(yaw), 0, (float) Math.sin(yaw)}, heavy, with, with);
        if (swing.wards()) {
            swing.knocked(heavy);
            play.arts.stopped(heavy);
            if (heavy) {
                play.body.spends(Numbers.HEAVY_BREATH);
                if (Weapon.of(with).brittle()) {
                    play.breaks();
                }
            }
        } else if (swing.coming()) {
            swing.bounces();
        }
    }

    /** Whether what they hold is in the way of something with teeth or horns that comes at them from there. */
    com.example.abyss.mob.Quarry.Ward wards(com.example.abyss.mob.Attack a, double fx, double fy, double fz) {
        double[] steel = play.steel();
        if (steel == null) {
            return null;
        }
        Kind with = play.own.hand.kind();
        double tx = play.player.x;
        double ty = play.player.y + (a.high() ? 1.15 : 0.8);
        double tz = play.player.z;
        double dx = tx - fx;
        double dy = ty - fy;
        double dz = tz - fz;
        double d = Math.max(0.05, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double level = Math.max(0.05, Math.hypot(dx, dz));
        double yaw = Math.toRadians(swing.on() ? yaw() : play.player.yaw);
        double facing = -(Math.cos(yaw) * dx + Math.sin(yaw) * dz) / level;
        if (braces(a, fx, fz) > 0) {
            swing.met(1);
            play.heard(Sound.HIT_FLESH, fx, fy, fz, 1, 0.7f);
            return new com.example.abyss.mob.Quarry.Ward(with, true, strewn);
        }
        boolean guards = swing.wards() && facing > 0.4;
        // From where it set out: by now its mouth may be past what they hold.
        double back = 0.7;
        double t = com.example.abyss.life.Steel.meets(steel, fx - dx / d * back, fy - dy / d * back, fz - dz / d * back, dx / d, dy / d, dz / d, d + back, guards ? 0.65 : 0.13);
        if (t < 0) {
            return null;
        }
        stopped(fx + dx / d * (t - back), fy + dy / d * (t - back), fz + dz / d * (t - back), a.big());
        return new com.example.abyss.mob.Quarry.Ward(with, false, strewn);
    }

    /** How far before them the point is that they hold out against something big that comes from there, or 0. */
    double braces(com.example.abyss.mob.Attack a, double fx, double fz) {
        double[] steel = play.steel();
        if (steel == null || !a.big() || !Weapon.of(play.own.hand.kind()).braces() || !swing.wards() && !swing.holds() || Math.hypot(play.player.wentX, play.player.wentZ) >= 1) {
            return 0;
        }
        double dx = fx - play.player.x;
        double dz = fz - play.player.z;
        double d = Math.max(0.05, Math.hypot(dx, dz));
        double yaw = Math.toRadians(swing.on() ? yaw() : play.player.yaw);
        if ((Math.cos(yaw) * dx + Math.sin(yaw) * dz) / d <= 0.8) {
            return 0;
        }
        double one = ((steel[0] - play.player.x) * dx + (steel[2] - play.player.z) * dz) / d;
        double other = ((steel[3] - play.player.x) * dx + (steel[5] - play.player.z) * dz) / d;
        return Math.max(0.5, Math.max(one, other));
    }
}
