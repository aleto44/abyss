package com.example.abyss.play;

import com.example.abyss.build.Work;
import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Life;
import com.example.abyss.life.Senses;
import com.example.abyss.mob.Keeper;
import com.example.abyss.mob.Attack;
import com.example.abyss.mob.Pit;
import com.example.abyss.mob.Quarry;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.island.Lift;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The player as what lives below meets them: what of them it can hear, see and smell, and what it does to them; and what it finds of theirs in the
 * world. What they have against it is here as well, as far as it is theirs and not the world's.
 */
final class Prey implements Quarry, Keeper {

    /** From how far off a lift's lower station is left alone, and how near nothing sets a foot, in blocks. */
    private static final double STATION = 30;
    private static final double AT_WORK = 13;
    /** How far round something somebody built nothing makes its home. */
    private static final double BUILT = 11;

    private final Play play;
    final Pit pit;
    /** Whether thunder is in the jar, and the world's age until when their steps can't be heard, and they can't be smelt. */
    boolean thunder;
    private double softUntil = -1;
    private double unsmeltUntil = -1;
    /** How much of their light is left with wings before it. */
    float dims = 1;
    private float wantsDims = 1;
    private float rattles;
    /** How far they are wound in silk; for how long yet more of it is being laid on, and how long ago that was. */
    private float silk;
    private float winding;
    private float hung = 99;
    /** How hard they twist against what holds them, 0 to 1: one way and then the other, over and over. Which way they last did, and how far over they are just now. */
    private float effort;
    private float side;
    private float sway;
    private boolean told;
    /** Seconds of twisting as hard as they can until somebody wound in altogether is out of it. */
    private static final float ALL_OFF = 14;
    /** From so much silk on their arms are fast to their sides, and they are only out again once no more than so much is left. */
    static final float FAST = 0.8f;
    static final float ARMS = 0.35f;
    /** With their legs bound they go over, and lie in the net; with no more than so much left of it they get up. */
    private static final float OVER = 0.45f;
    private static final float UP = 0.2f;
    private boolean fast;
    private boolean lies;
    private float laid;
    private double along;
    /** The most silk there was on them since they last were free of it: what is torn of that hangs from them. */
    private float most;
    private int blows;
    private final Map<Long, Float> open = new HashMap<>();
    private double opened;

    Prey(Play play, Pit pit) {
        this.play = play;
        this.pit = pit;
        pit.keep(play.world, this);
        pit.joins(this);
    }

    // ------------------------------------------------------------------ time

    /** Before anything else moves: how they get on among thorns, and what is heard of their steps. */
    void gifts() {
        Player p = play.player;
        Gifts g = p.gifts;
        float slow = pit.pace(p.x, p.y, p.z);
        g.pace *= slow;
        if (slow < 1) {
            g.leap *= slow < 0.2f ? 0 : 0.4f;
            g.climb *= slow;
            g.runs = false;
        }
        if (silk > 0) {
            // First it is only in the way; at the end their legs are one.
            g.pace *= Math.max(0.03f, 1 - 1.1f * silk);
            g.climb *= Math.max(0.03f, 1 - 1.1f * silk);
            g.leap *= Math.max(0, 1 - 1.6f * silk);
            g.runs &= silk < 0.15f;
            if (lies) {
                g.pace = Math.min(g.pace, 0.03f);
                g.leap = 0;
            }
        }
        float quills = play.own.growth(Kind.QUILLS, play.air.age());
        g.tread = play.air.age() < softUntil ? 0.12f : p.running && quills > 0.15f ? Numbers.RATTLES : 1;
    }

    void tick(float dt) {
        double age = play.air.age();
        Player p = play.player;
        twists(dt);
        dims += (wantsDims - dims) * Math.min(1, dt * 3);
        if (p.running && p.onGround && play.own.growth(Kind.QUILLS, age) > 0.15f) {
            rattles -= dt;
            if (rattles <= 0) {
                rattles = 0.34f;
                play.heard(Sound.RATTLE, p.x, p.y + 1.2, p.z, 0.8f, 0.92f + 0.16f * (float) Math.random());
            }
        }
        if (softUntil > 0 && age > softUntil) {
            softUntil = -1;
            play.say("The feathers under your boots are worn through.");
        }
        if (unsmeltUntil > 0 && age > unsmeltUntil) {
            unsmeltUntil = -1;
            play.say("You can smell yourself again.");
        }
        if (age - opened > 3) {
            opened = age;
            open.clear();
        }
        pit.tick(dt, play.air.now(), age);
        if (p.y < Layer.CLOUD_FLOOR.getYEnd() && pit.erupts()) {
            swallows();
        }
    }

    // ------------------------------------------------------------------ what they do

    /** Uses something made for them down there. False if it is none of these. */
    boolean use(Item i, double x, double y, double z, float dx, float dy, float dz) {
        switch (i.kind()) {
            case QUICKTHORN, SKIPSTONE, BONE_OF_CONTENTION -> {
                play.own.hand = null;
                float fast = i.kind() == Kind.SKIPSTONE ? 17 : i.kind() == Kind.QUICKTHORN ? 11 : 9;
                pit.thrown(play.throwing(i, fast), this);
                play.knows(i.kind());
            }
            case SWALLOWED_THUNDER -> {
                if (!thunder) {
                    play.say(play.own.knows(i.kind()) ? "Empty. It wants something loud." : "You hold it to your ear. It is so still in there that it hurts.");
                    return true;
                }
                thunder = false;
                play.knows(i.kind());
                pit.thunder(x, y, z, dx, dy, dz);
                play.startles(x, y, z, 90);
                // It pushes both ways.
                play.player.vx -= dx * 7;
                play.player.vz -= dz * 7;
                play.player.vy += Math.max(0, -dy * 9);
            }
            case STUMP_FEATHER -> {
                play.own.use();
                softUntil = Math.max(softUntil, play.air.age()) + Numbers.FEATHERS_LAST;
                play.say("Tied on. You hear nothing of your own feet.");
            }
            case KNUCKLE -> {
                if (play.own.bag.take(Kind.PICK) == null) {
                    play.say("It wants a pick to sit on.");
                    return true;
                }
                play.own.use();
                play.own.hand = new Item(Kind.KNUCKLE_PICK);
                play.knows(Kind.KNUCKLE_PICK);
                play.say("Lashed on, where the point was.");
            }
            case SHED_GLASS -> {
                play.own.use();
                play.own.hand = new Item(Kind.GLASS_BLADE);
                play.knows(Kind.GLASS_BLADE);
                play.say("You split it along its length, and wind a strip of cloth round one end.");
            }
            case PALE_SKIN -> {
                play.own.use();
                unsmeltUntil = Math.max(unsmeltUntil, play.air.age()) + Numbers.SKIN_LASTS;
                play.say("It is cold, and then it is as if you weren't there.");
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Something went off: it may be swallowed. */
    void blast(double x, double y, double z, double radius) {
        pit.blast(x, y, z, (float) radius);
        if (swallows(x, y, z)) {
            swallows();
        }
    }

    /** Whether what goes off somewhere is swallowed. */
    boolean swallows(double x, double y, double z) {
        return !thunder && away(x, y, z) < Numbers.THUNDER_HEARS && play.glow.has(Kind.SWALLOWED_THUNDER) && !play.down();
    }

    /** It is loud enough where they are to fill the jar, if they have it out. */
    void swallows() {
        if (!thunder && play.glow.has(Kind.SWALLOWED_THUNDER) && !play.down()) {
            thunder = true;
            play.knows(Kind.SWALLOWED_THUNDER);
            play.heard(Sound.THUNDER_IN, play.player.x, play.player.y + 1, play.player.z, 1, 1);
            play.say("It has swallowed all of that. It hums.");
        }
    }

    private double away(double x, double y, double z) {
        Player p = play.player;
        return Math.sqrt((p.x - x) * (p.x - x) + (p.y - y) * (p.y - y) + (p.z - z) * (p.z - z));
    }

    /** What they look at of what lives there, if they can do anything with it. */
    Aim look(double x, double y, double z, float dx, float dy, float dz, double free) {
        Pit.Found f = pit.look(x, y, z, dx, dy, dz, free, c -> play.book.creatures(c.layer).contains(c));
        return f == null ? null : new Aim(Aim.What.WILD, f, f.title(), f.does());
    }

    void takes(Pit.Found f) {
        for (Item i : pit.take(f, this)) {
            if (play.own.room(i)) {
                play.own.take(i);
            } else {
                play.lying.drop(i, f.x(), f.y() + 0.5, f.z(), 0, 0, 1, 0, play.air.age());
            }
        }
    }

    // ------------------------------------------------------------------ the player, from outside

    @Override
    public double x() {
        return play.player.x;
    }

    @Override
    public double y() {
        return play.player.y;
    }

    @Override
    public double z() {
        return play.player.z;
    }

    @Override
    public double height() {
        return play.player.height;
    }

    @Override
    public double yaw() {
        return Math.toRadians(play.player.yaw);
    }

    @Override
    public double pitch() {
        return Math.toRadians(play.player.pitch);
    }

    @Override
    public double speed() {
        Player p = play.player;
        return Math.sqrt(p.vx * p.vx + p.vy * p.vy + (double) p.vz * p.vz);
    }

    @Override
    public boolean there() {
        return !play.down() && !play.player.flying && !play.player.noclip && !play.player.waitingForChunks && !play.homes.home();
    }

    @Override
    public boolean hidden() {
        return play.hidden();
    }

    @Override
    public boolean quiet() {
        return play.quiet.on;
    }

    @Override
    public float lit() {
        return play.lit();
    }

    @Override
    public float glare() {
        return play.glare();
    }

    @Override
    public boolean covered() {
        Item hand = play.own.hand;
        Item head = play.own.clothed(Kind.Part.HEAD);
        return hand != null && hand.kind().high >= 4 || head != null && head.kind() == Kind.WIDE_HAT;
    }

    @Override
    public Way way() {
        Player p = play.player;
        return p.submerged > 0.3f ? Way.WATER : p.gifts.way == Gifts.Way.CLIMB ? Way.ROPE : p.onGround ? Way.GROUND : Way.AIR;
    }

    @Override
    public boolean leavesTrail() {
        return play.air.age() > unsmeltUntil && there();
    }

    @Override
    public float struck(Attack a, float how, double fromX, double fromZ, float push) {
        Player p = play.player;
        if (!there() || p.untouchable()) {
            return 0;
        }
        double dx = p.x - fromX;
        double dz = p.z - fromZ;
        double d = Math.max(0.1, Math.hypot(dx, dz));
        com.example.abyss.life.Armor worn = com.example.abyss.life.Armor.of(play.own.clothed(Kind.Part.BODY));
        push *= worn == null ? 1 : worn.pushed();
        p.vx += (float) (dx / d * push);
        p.vz += (float) (dz / d * push);
        if (push > 1) {
            p.vy += Math.min(6, push * 0.4f);
        }
        float steps = a.steps() * how;
        double yaw = Math.toRadians(p.yaw);
        play.heard(Sound.STRIKE, p.x, p.y + 1.2, p.z, Math.min(1, 0.4f + steps * 0.5f), 0.8f);
        play.body.struck(a, steps, (float) ((-dx * Math.sin(yaw) + dz * Math.cos(yaw)) / d), dx * Math.cos(yaw) + dz * Math.sin(yaw) > 0, p.y > Pit.GENTLE);
        return Numbers.QUILLS_HARM * play.own.growth(Kind.QUILLS, play.air.age());
    }

    @Override
    public void hauled(float vx, float vy, float vz, float firm) {
        Player p = play.player;
        if (!there() || p.untouchable()) {
            return;
        }
        // Whoever holds on to a wall or a rope, or is down on their knees, is moved by much less.
        float k = firm * (p.gifts.way == Gifts.Way.CLIMB ? 0.25f : p.height < Player.HEIGHT - 0.2f ? 0.4f : 1) * (1 - 0.4f * p.gifts.heavy);
        p.vx += (vx - p.vx) * Math.min(1, k * 0.35f);
        p.vz += (vz - p.vz) * Math.min(1, k * 0.35f);
        if (Math.abs(vy) > 0.01f) {
            p.vy += (vy - p.vy) * Math.min(1, k * 0.3f);
        }
    }

    @Override
    public Ward wards(Attack a, double fromX, double fromY, double fromZ) {
        return there() && !play.player.untouchable() ? play.blade.wards(a, fromX, fromY, fromZ) : null;
    }

    @Override
    public double braces(Attack a, double fromX, double fromZ) {
        return there() && !play.player.untouchable() ? play.blade.braces(a, fromX, fromZ) : 0;
    }

    /** Whoever is wound in twists one way and then the other, and that wears it loose, slowly at first. While more of it goes on faster than that, it is no use. */
    private void twists(float dt) {
        Player p = play.player;
        if (p.twists != 0 && p.twists != side) {
            side = p.twists;
            effort = Math.min(1, effort + 0.55f);
        }
        effort = Math.max(0, effort - dt * 0.6f);
        winding -= dt;
        boolean held = silk > 0.02f || pit.held(this);
        sway += ((held ? p.twists * (0.35f + 0.65f * effort) : 0) - sway) * Math.min(1, dt * 7);
        lies();
        laid += Math.clamp((lies ? 1 : 0) - laid, -dt * 1.1f, dt * 0.75f);
        if (silk <= 0) {
            hung = 99;
            return;
        }
        hung = winding > 0 ? 0 : hung + dt;
        if (winding > 0) {
            if (effort > 0.6f && !told) {
                told = true;
                play.say("It turns you faster than you can twist.");
            }
            return;
        }
        float was = silk;
        silk -= dt * effort / ALL_OFF;
        if (silk < UP && !pit.held(this)) {
            silk -= dt / 25; // what is left of it falls off as they go
        }
        silk = Math.max(0, silk);
        lies();
        if (was > 0.94f && hung > 2.5f && hung - dt <= 2.5f) {
            play.say("You can still twist a little. Left. Right. Left.");
        } else if (was > 0.88f && silk <= 0.88f) {
            play.say("Something gave.");
        } else if (was > 0.6f && silk <= 0.6f) {
            play.say("It hangs off you in rags. The whole net shakes with you.");
        } else if (was > ARMS && silk <= ARMS) {
            play.say("Your arms are out.");
        } else if (was > UP && silk <= UP) {
            play.say("Your legs are your own again.");
        } else if (silk == 0) {
            play.say("The last of it comes off.");
        }
        if ((int) (was * 17) != (int) (silk * 17)) {
            pit.snaps(p.x, p.y + 0.4 + 1.1 * Math.random(), p.z);
        }
    }

    /** Whether their arms are bound, and whether they lie: both come on with the silk, and last longer than that took. */
    private void lies() {
        fast = silk >= FAST || fast && silk > ARMS;
        boolean lay = lies;
        lies = silk >= OVER || lies && silk > UP;
        if (lies && !lay && laid < 0.05f) {
            along = Math.toRadians(play.player.yaw);
        }
        most = silk <= 0 ? 0 : Math.max(most, silk);
    }

    /** Whether their arms are wound so fast to them that they can't move them. */
    boolean fast() {
        return fast;
    }

    /** The most silk that was on them, of which {@link #swathed} is what still holds. */
    float most() {
        return most;
    }

    @Override
    public float laid() {
        return laid;
    }

    @Override
    public double along() {
        return laid > 0 ? along : yaw();
    }

    /** How far their eyes are from where they would be if they stood: into {@code out}, in blocks. */
    void eyes(double[] out) {
        double a = laid * 1.42; // as they go over backwards, about their hips
        double high = play.player.eyes() - HIPS;
        double back = high * Math.sin(a);
        double up = (LIES - HIPS + 0.24) * laid + high * Math.cos(a) - high; // with their head up, to see what it does
        Player p = play.player;
        // Never through a wall.
        double bx = -Math.cos(along) * back;
        double bz = -Math.sin(along) * back;
        while (back > 0.05 && solid(p.x + bx * 1.25, p.y + play.player.eyes() + up, p.z + bz * 1.25)) {
            back -= 0.1;
            bx = -Math.cos(along) * back;
            bz = -Math.sin(along) * back;
        }
        out[0] = bx;
        out[1] = up;
        out[2] = bz;
    }

    /** How much higher they lie than on the ground, in blocks: a net has them round the middle. */
    float slung() {
        return (float) (LIES - 4 * com.example.abyss.life.Puppet.UNIT);
    }

    private static final double HIPS = 28 * com.example.abyss.life.Puppet.UNIT;

    private boolean solid(double x, double y, double z) {
        int id = play.world.getBlock((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        return id > 0 && id != com.example.abyss.world.voxel.VoxelType.FINE.ordinal() && com.example.abyss.world.voxel.VoxelType.isSolid(id);
    }

    /** How far over they throw themselves just now against what holds them, -1 to their left to 1. */
    float sway() {
        return sway;
    }

    @Override
    public float struggles() {
        return effort;
    }

    @Override
    public float swathed() {
        return silk;
    }

    @Override
    public void swathe(float by) {
        if (there() && !play.player.untouchable()) {
            if (by > 0) {
                told &= silk > 0.02f;
                winding = 0.3f;
            }
            silk = Math.clamp(silk + by, 0, 1);
        }
    }

    /** An edge goes along a line: through every strand of a net there, and once through what they are wound in. */
    void slashes(double x, double y, double z, float[] ray, double far) {
        pit.slashes(x, y, z, ray[0], ray[1], ray[2], far);
    }

    @Override
    public boolean flame() {
        return play.own.hand != null && play.own.hand.kind() == Kind.TORCH && there();
    }

    @Override
    public Item snuffed() {
        return play.glow.lost();
    }

    @Override
    public void dimmed(int wings) {
        wantsDims = 1 - Math.min(0.62f, 0.09f * wings);
    }

    @Override
    public void meets(Creature c, boolean does) {
        play.book.saw(c, does);
    }

    @Override
    public void notes(String words) {
        play.say(words);
    }

    // ------------------------------------------------------------------ the world, for whatever lives in it

    @Override
    public float lit(double x, double y, double z) {
        long key = ((long) Math.floor(x) & 0x1FFFFF) << 42 | ((long) Math.floor(y) & 0x1FFFFF) << 21 | (long) Math.floor(z) & 0x1FFFFF;
        float sky = open.computeIfAbsent(key, k -> Life.open(play.world, x, y, z));
        if (play.glow.dark && away(x, y, z) < Numbers.DARK_FAR) {
            return 0;
        }
        return Senses.lit(play.burning(), play.into, Day.light(play.air.now()), sky, x, y, z);
    }

    @Override
    public boolean kept(double x, double y, double z) {
        if (safe(x, y, z) || station(x, y, z, STATION)) {
            return true;
        }
        for (Work w : play.works.all()) {
            if (Math.abs(w.ax - x) < BUILT && Math.abs(w.ay - y) < BUILT && Math.abs(w.az - z) < BUILT) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean safe(double x, double y, double z) {
        return station(x, y, z, AT_WORK) || play.ruins != null && play.ruins.keeps(x, y, z);
    }

    private boolean station(double x, double y, double z, double within) {
        if (play.town == null) {
            return false;
        }
        for (Lift l : play.town.map.lifts) {
            if (Math.hypot(l.footX - x, l.footZ - z) < within && Math.abs(l.footY - y) < within) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean roped(double x, double y, double z) {
        for (Device d : play.devices) {
            if ((d.kind() == Kind.ENDLESS_ROPE || d.kind() == Kind.COIL) && Math.abs(x - d.x) < 1.6 && Math.abs(z - d.z) < 1.6 && y > d.extent - 1.5 && y < d.y + 2) {
                return true;
            }
        }
        for (Work w : play.works.all()) {
            if (w.sort == Work.Sort.LADDER && Math.abs(x - w.ax) < 1.6 && Math.abs(z - w.az) < 1.6 && y > w.ay - 1 && y < w.by + 2) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void sound(Sound s, double x, double y, double z, float loud, float pitch) {
        play.heard(s, x, y, z, loud, pitch);
    }

    @Override
    public Loose drop(Item item, double x, double y, double z, float vx, float vy, float vz) {
        Loose l = play.lying.drop(item, x, y, z, (float) (Math.random() * 6.28), vx, vy, vz, play.air.age());
        if (item.kind() == Kind.FLARE) {
            play.glow.flares.put(l, play.air.age() + 9); // it was alight when it went down
        }
        return l;
    }

    @Override
    public float seconds() {
        return play.air.time();
    }

    @Override
    public void wind(double x, double y, double z, float[] out) {
        play.air.wind((float) x, (float) y, (float) z, out);
        if (play.air.push((float) x, (float) y, (float) z, blast)) {
            for (int i = 0; i < 3; i++) {
                out[i] += (blast[i] - out[i]) * blast[3];
            }
        }
    }

    private final float[] blast = new float[4];

    @Override
    public boolean dig(int x, int y, int z) {
        if (safe(x + 0.5, y + 0.5, z + 0.5) || !play.world.setBlock(x, y, z, com.example.abyss.world.voxel.VoxelType.AIR)) {
            return false;
        }
        play.powers.changed(x, y, z);
        return true;
    }

    @Override
    public boolean weave(int x, int y, int z, byte[] cubes) {
        if (safe(x + 0.5, y + 0.5, z + 0.5) || !play.world.change(x, y, z, com.example.abyss.world.voxel.VoxelType.AIR, cubes, com.example.abyss.world.edit.WorldEdits.TENANT, play.air.age())) {
            return false;
        }
        play.powers.changed(x, y, z);
        return true;
    }

    @Override
    public List<Loose> lying() {
        return play.lying.all();
    }

    @Override
    public boolean take(Loose l) {
        return play.lying.take(l);
    }

    @Override
    public List<Bait> burning(double x, double y, double z, double within) {
        List<Bait> out = new ArrayList<>(0);
        for (Loose l : play.lying.all()) {
            if (Math.abs(l.x - x) < within && Math.abs(l.y - y) < within && Math.abs(l.z - z) < within) {
                float far = l.item.kind() == Kind.FLARE ? play.glow.burns(l) ? Numbers.FLARE_FAR : 0 : Numbers.lights(l.item.kind());
                if (far > 0) {
                    out.add(new Bait(l.x, l.y + 0.3, l.z, far, () -> play.lying.take(l) ? l.item : null));
                }
            }
        }
        for (Work w : play.works.all()) {
            if (w.sort == Work.Sort.LAMP && Math.abs(w.ax - x) < within && Math.abs(w.ay - y) < within && Math.abs(w.az - z) < within) {
                out.add(new Bait(w.ax, w.ay, w.az, Numbers.BASE_LAMP, null));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ keeping it

    void write(DataOutput out) throws IOException {
        out.writeByte(1);
        out.writeBoolean(thunder);
        out.writeDouble(softUntil);
        out.writeDouble(unsmeltUntil);
        pit.write(out);
    }

    void read(DataInput in) throws IOException {
        if (in.readByte() != 1) {
            throw new IOException("Creatures of a newer kind");
        }
        thunder = in.readBoolean();
        softUntil = in.readDouble();
        unsmeltUntil = in.readDouble();
        pit.read(in);
    }
}
