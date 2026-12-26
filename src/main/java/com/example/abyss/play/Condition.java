package com.example.abyss.play;

import com.example.abyss.life.Armor;
import com.example.abyss.life.Cut;
import com.example.abyss.mob.Attack;
import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.Swimming;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Injuries.Part;
import com.example.abyss.item.Injuries.State;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.item.Remains;
import com.example.abyss.world.air.Eruption;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ShaftLight;
import com.example.abyss.world.voxel.VoxelType;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * How the player's body fares: what hurts it, what that keeps it from doing, what makes it well, and what happens when it
 * dies ({@code docs/game/injuries.md}, {@code docs/game/modes_and_death.md}). What is wrong with it is in {@link Injuries}, how long and how
 * hard everything is in {@link Numbers}. Nothing touches somebody who flies or goes through blocks: that is for building and testing.
 */
final class Condition {

    /** What they are at besides living: falling over, looking where to wake, being made again, stepping out; or gone, with nowhere to wake. */
    enum Stage {ALIVE, DYING, CHOOSING, MAKING, STEPPING, GONE}

    /**
     * A blood relic they can wake at.
     *
     * @param yaw which way they step out of it, radians
     */
    record Place(String name, double x, double y, double z, float yaw) {
    }

    /** Seconds until it is dark round somebody who dies, and until they can choose where to wake. */
    private static final double DARKENS = 2.2;
    private static final double DIES = 3.4;
    /** Seconds a body takes to be made again, and to step out of the relic. */
    static final float MADE = 5.2f;
    private static final float STEPS_OUT = 0.75f;
    /** Seconds it is dark for whoever wakes nowhere, before somebody else sits there; and when in it a chisel is heard, cutting their name into the wall. */
    private static final double STAYS_DARK = 5.4;
    private static final double[] CHISELS = {1.3, 1.95, 2.45, 3.3, 3.85};
    /** How far round somebody lava is felt, in blocks. */
    private static final int NEAR = 3;
    /** Seconds with nothing new wrong before rest does any good. */
    private static final float CALM = 10;

    private final Play play;
    private final Swimming.Water water = new Swimming.Water();
    private final float[] blast = new float[4];
    final Chill chill;
    /** How a fall they lived through has them on the ground. */
    final com.example.abyss.life.Crash crash = new com.example.abyss.life.Crash();
    /** How much heat has built up, and how long they have been without air: 0 to 1, where it kills. */
    float heat;
    float drowning;
    /** The breath they have for running and climbing, 0 to 1; and whether they have to get it back first. */
    float breath = 1;
    boolean gasping;
    private float unhurt = 99;
    private double clock;
    private int ticks;
    /** How long they have had no ground under them. */
    private float aloft;
    private float lava;
    private boolean inLava;
    private boolean rests;
    private boolean told;
    private int blows;
    private double struck = -9;
    /** Until when they see nothing, and when that comes next, with a broken head. */
    private double blackUntil;
    private double blackNext = -1;
    Stage stage = Stage.ALIVE;
    /** Since when, by {@link #clock}. */
    private double since;
    /** The body they just left; null after the game was started again. */
    Remains left;
    /** Which of the places they mean to wake at. */
    int chosen;
    Place at;

    Condition(Play play) {
        this.play = play;
        chill = new Chill(play);
    }

    private Injuries body() {
        return play.own.injuries;
    }

    /** Whether they do nothing but wait: dead, or not yet out of the relic. */
    boolean away() {
        return stage != Stage.ALIVE;
    }

    /** Whether they are seen from outside, whichever way the player likes it: there is nobody to look out of. */
    boolean outside() {
        return away();
    }

    /** Whether they stand there as themselves, whole or half made. */
    boolean shown() {
        return stage != Stage.DYING && stage != Stage.CHOOSING && stage != Stage.GONE;
    }

    /** How much of them is there, from 0 to 1. */
    float made() {
        return stage == Stage.MAKING ? (float) Math.clamp((clock - since) / MADE, 0, 0.999) : 1;
    }

    // ------------------------------------------------------------------ time

    void tick(float dt) {
        clock += dt;
        ticks++;
        Player p = play.player;
        if (away()) {
            passes(p, dt);
            return;
        }
        boolean ghost = p.flying || p.noclip;
        unhurt += dt;
        aloft = p.onGround ? 0 : aloft + dt;
        crash.tick(dt, p.tries, ghost || p.rolling() || p.submerged > 0.45f || aloft > 0.1f);
        body().forget(dt / Numbers.KNOCK);
        if (ghost) {
            heat = drowning = 0;
            chill.clear();
        } else {
            float lands = p.landed > 0 ? play.grown.lands(play.arts.softens(p.landed)) : 0;
            if (lands > 0) {
                fell(lands);
            }
            if (play.grown.stone()) {
                heat = drowning = 0; // a stone neither breathes nor burns, and what falls on it falls off it
            } else {
                rubble(p);
                heats(p, dt);
                drowns(p, dt);
                chill.tick(p, dt);
            }
        }
        if (away()) {
            return;
        }
        heals(p, dt);
        breathes(p, dt);
        if (body().of(Part.HEAD) == State.BROKEN && !ghost) {
            if (blackNext < 0) {
                blackNext = clock + 9;
            } else if (clock > blackNext) {
                blackUntil = clock + 1.6;
                blackNext = clock + 16 + 17 * Math.abs(Math.sin(clock));
            }
        } else {
            blackNext = -1;
        }
        limits(p.gifts);
        if (ticks % 30 == 0 && !com.example.abyss.world.gen.places.Elsewhere.in(p.x) && play.own.been(p.y)) {
            play.entered(Layer.forY((int) Math.floor(p.y)));
        }
    }

    /** What their body still lets them do. */
    private void limits(Gifts g) {
        Injuries b = body();
        float cold = chill.slows();
        g.pace = b.pace() * cold * crash.pace();
        g.leap = b.leap();
        g.climb = b.climb() * cold;
        Armor worn = Armor.of(play.own.clothed(Kind.Part.BODY));
        g.heavy = worn == null ? 0 : worn.stiff();
        g.sinks = worn == null ? 0 : worn.sinks();
        g.clanks = worn == Armor.PLATES ? 1 : 0;
        g.creaks = worn == Armor.BOILED ? 1 : 0;
        g.drags = worn != null && worn.drinks() ? soaked : 0;
        g.pace *= 1 - 0.1f * g.drags;
        g.stiff = Numbers.COLD_STIFFENS * chill.stiff();
        g.runs = b.legs(State.BROKEN) == 0 && !gasping;
        g.breathless = gasping;
        g.crawls = b.legs(State.GONE) > 0 && !(b.legs(State.GONE) == 1 && play.leans());
    }

    /** Breath that a blow or a shove took since the last tick, in seconds of running. */
    private float spent;

    void spends(float seconds) {
        spent += seconds;
    }

    /** Whether they have to get their breath back. */
    boolean winded() {
        return gasping;
    }

    private void breathes(Player p, float dt) {
        float lasts = body().breath();
        if (Float.isInfinite(lasts)) {
            breath = 1;
            spent = 0;
            gasping = false;
            return;
        }
        if (spent > 0 && !p.running && !p.climbing && !p.tumbled) {
            breath -= spent / lasts;
            spent = 0;
            if (breath <= 0) {
                breath = 0;
                gasping = true;
            }
        } else if (p.running || p.climbing || p.tumbled) {
            breath -= (p.tumbled ? Numbers.ROLL_BREATH : dt) / lasts;
            if (breath <= 0) {
                breath = 0;
                if (!gasping) {
                    play.say("You have to get your breath back.");
                }
                gasping = true;
            }
        } else {
            breath = Math.min(1, breath + dt / Numbers.BREATH_BACK);
            if (breath > 0.7f) {
                gasping = false;
            }
        }
    }

    // ------------------------------------------------------------------ what hurts

    /** From this fast on, blocks a second, the ground leaves nobody a leg to fall over on. */
    private static final float SPLATS = 30;

    /** What that sounds like, and what comes off them. */
    private void splat(float speed) {
        splat(play, play.player.x, play.player.y, play.player.z, speed);
    }

    /** The same for anybody. */
    static void splat(Play play, double x, double y, double z, float speed) {
        com.example.abyss.life.Strewn s = play.blade.strewn;
        for (int i = 0; i < 9; i++) {
            float a = i * 0.698f + 0.3f;
            s.drips(x + 0.35 * Math.cos(a), y + 0.12, z + 0.35 * Math.sin(a), (float) Math.cos(a), 0.45f, (float) Math.sin(a), 9, Math.min(6.5f, speed * 0.11f));
        }
        play.heard(com.example.abyss.sound.Sound.LAND_HARD, x, y + 0.2, z, 1, 0.8f);
        play.heard(com.example.abyss.sound.Sound.HIT_FLESH, x, y + 0.2, z, 1, 0.62f);
        play.heard(com.example.abyss.sound.Sound.HIT_BONE, x, y + 0.2, z, 0.9f, 0.75f);
    }

    private void fell(float speed) {
        boolean left = (((long) Math.floor(play.player.x * 7) ^ (long) Math.floor(play.player.z * 7)) & 1) == 0;
        String before = state();
        boolean dead = body().fall(speed, left);
        if (dead || !state().equals(before)) {
            play.witness.fell();
        }
        if (dead) {
            boolean far = speed > SPLATS;
            die(far ? com.example.abyss.item.Remains.SPLAT : "You fell.");
            if (far) {
                splat(speed);
            }
        } else {
            hurts(before);
            if (play.player.onGround) { // against a wall there is nothing to lie on
                crash.begins(Injuries.height(speed), left);
                if (crash.on() && crash.breaks()) {
                    play.heard(com.example.abyss.sound.Sound.HIT_BONE, play.player.x, play.player.y + 0.3, play.player.z, 0.8f, 0.9f);
                }
                if (crash.on() && crash.flat()) {
                    play.heard(com.example.abyss.sound.Sound.HIT_FLESH, play.player.x, play.player.y + 0.2, play.player.z, 0.9f, 0.7f);
                }
            }
        }
    }

    /** Something fell on them, or they stand where something does. */
    private void rubble(Player p) {
        if (clock - struck < 0.4 || play.arts.handy.covered()) {
            return;
        }
        float water = p.noclip || p.flying ? 0 : Eruption.strikes(p.x, p.y + 0.9, p.z, play.air.time());
        float speed = Math.max(water, play.powers.strikes(p));
        if (speed > Numbers.RUBBLE_FROM) {
            struck = clock;
            String before = state();
            boolean arm = (blows++ & 1) == 0;
            Part p2 = arm ? Part.LEFT_ARM : Part.RIGHT_ARM;
            float gets = meets(p2, false, Cut.Way.WEIGHT, speed > 2 * Numbers.RUBBLE_FROM, 1);
            if (body().harm(Part.HEAD, speed / Numbers.RUBBLE_STEP) | body().harm(p2, speed / Numbers.RUBBLE_STEP * 0.6f * gets)) {
                die(water >= speed ? "The water came down on you like rock." : "Rock fell on you.");
            } else {
                hurts(before);
            }
        }
    }

    /** They stand so near the middle of a blast: 1 in it, 0 where it does nothing any more. */
    void blown(float near) {
        if (near <= 0 || away() || play.player.flying || play.player.noclip || play.grown.stone()) {
            return;
        }
        String before = state();
        float steps = near * near * Numbers.BLAST;
        boolean dead = body().harm(Part.BODY, steps * meets(Part.BODY, false, Cut.Way.WEIGHT, true, 1));
        Part[] limbs = {Part.LEFT_LEG, Part.RIGHT_ARM, Part.RIGHT_LEG, Part.LEFT_ARM};
        hits(limbs[blows & 3], steps * 0.8f, near > 0.75f); // close by it has off what was broken
        body().harm(limbs[blows + 1 & 3], steps * 0.4f);
        blows++;
        dead |= body().harm(Part.HEAD, steps * 0.3f);
        if (dead) {
            die("The blast killed you.");
        } else {
            hurts(before);
        }
    }

    /** What their armor did with the last blow, or null if it had nothing to do with it. */
    private Armor.Met met;

    /**
     * What they wear takes what it can of a blow, and keeps the mark of it.
     *
     * @return how much of it they feel, 1 for all
     */
    private float meets(Part p, boolean behind, Cut.Way way, boolean heavy, float heft) {
        Item worn = play.own.clothed(Kind.Part.BODY);
        return takes(p, Armor.meets(worn, p, behind, (dice += 0x9E3779B9) >>> 13, way, heavy, heft), way, heavy);
    }

    private float bitten(Part p, boolean behind, Attack a) {
        Item worn = play.own.clothed(Kind.Part.BODY);
        return takes(p, Armor.bitten(worn, p, behind, (dice += 0x9E3779B9) >>> 13, a.big(), a.big() && a.takes()), a.way(), a.big());
    }

    private float takes(Part p, Armor.Met by, Cut.Way way, boolean heavy) {
        met = by;
        if (met == null) {
            return 1;
        }
        play.own.clothe(met.after());
        play.blade.clangs(met, p, way, heavy);
        return met.felt();
    }

    /** Any number, another for every blow: only its lower half counts. */
    private int dice = 0x6A09E667;

    /** Whether something at a place is behind them. */
    private boolean behind(double x, double z) {
        double yaw = Math.toRadians(play.player.yaw);
        return (x - play.player.x) * Math.cos(yaw) + (z - play.player.z) * Math.sin(yaw) < 0;
    }

    /**
     * Somebody hits them, meaning to bring them down and not to kill: nothing breaks that would. It hurts them where it landed, by what it was.
     *
     * @return what their armor did with it, or null if it did nothing
     */
    Armor.Met blow(com.example.abyss.life.Hit h) {
        if (away()) {
            return null;
        }
        String before = state();
        Part p = h.at();
        if (h.way().through() || h.with() == Kind.LAST_WORD) {
            // Whatever they wear is no more to it than they are.
            met = null;
            boolean off = h.way() == Cut.Way.KEEN || h.with() == Kind.LAST_WORD || h.heavy() || body().of(p) != State.FINE; // light takes longer to get through
            if (p.vital() || !off) {
                body().harm(p, 2);
            } else if (body().lose(p)) {
                play.lost(p);
            }
            hurts(before);
            return null;
        }
        float steps = h.much() / Numbers.STEP * (h.way() == Cut.Way.WEIGHT && !p.vital() ? 1.25f : 1) * meets(p, behind(h.fromX(), h.fromZ()), h.way(), h.heavy(), com.example.abyss.life.Weapon.of(h.with()).heft);
        Armor.Met by = met;
        if (!p.vital()) {
            hits(p, steps, by == null && h.heavy() && (h.way() == Cut.Way.AXE || h.with() == Kind.CLEAVER || h.with() == Kind.SWORD) && (h.by() == null || h.by().guard() < 0));
        } else if (body().of(p) == State.FINE) {
            body().harm(p, steps);
        }
        if (h.heavy() && h.with() != Kind.ARROW && play.player.y <= com.example.abyss.mob.Pit.GENTLE) {
            knocked(p);
        }
        hurts(before);
        return by;
    }

    /** An arm or a leg is hit; what was broken already may come off, if that is something that takes it off. */
    private void hits(Part p, float steps, boolean takes) {
        if (takes && body().of(p) == State.BROKEN && body().lose(p)) {
            play.lost(p);
            return;
        }
        body().harm(p, steps);
    }

    /** A blow with a lot behind it on the arm that holds something has that out of their hand. */
    private void knocked(Part p) {
        if (p == (play.leftly() ? Part.LEFT_ARM : Part.RIGHT_ARM)) {
            play.knocked();
        }
    }

    /**
     * Something with teeth or horns.
     *
     * @param left   how far to their left it came from, -1 to 1
     * @param behind whether it came from behind them
     * @param gentle whether nobody dies of it here, however often, or loses anything: it is a place to learn in
     */
    void struck(Attack a, float steps, float left, boolean behind, boolean gentle) {
        if (away()) {
            return;
        }
        String before = state();
        // What comes from one side gets them on that side.
        Part arm = left > 0 ? Part.LEFT_ARM : Part.RIGHT_ARM;
        Part leg = left > 0 ? Part.LEFT_LEG : Part.RIGHT_LEG;
        Part[] where = a.high() ? new Part[]{Part.BODY, arm, Part.HEAD, arm, Part.BODY, arm} : new Part[]{leg, leg, Part.BODY, leg};
        Part p = where[blows++ % where.length];
        if (gentle && p.vital() && body().of(p) == State.BROKEN) {
            p = a.high() ? arm : leg;
        }
        steps *= a.way().breaks() ? meets(p, behind, a.way(), a.big(), 1) : bitten(p, behind, a);
        if (!p.vital()) {
            hits(p, steps, a.takes() && !gentle && met == null);
        } else if (body().harm(p, steps)) {
            die(a.words());
            return;
        }
        if (a.big() && !gentle) {
            knocked(p);
        }
        hurts(before);
    }

    private String state() {
        StringBuilder s = new StringBuilder();
        for (Part p : Part.values()) {
            s.append(body().of(p).ordinal());
        }
        return s.toString();
    }

    /** Tells them what is wrong now that wasn't before, the worst of it; and whatever can't be held any more is let go. */
    private void hurts(String before) {
        unhurt = 0;
        Part worst = null;
        for (Part p : Part.values()) {
            int now = body().of(p).ordinal();
            if (now > before.charAt(p.ordinal()) - '0' && (worst == null || now > body().of(worst).ordinal())) {
                worst = p;
            }
        }
        if (worst != null) {
            play.say(body().says(worst));
        }
        play.grips();
    }

    private void heats(Player p, float dt) {
        if (ticks % 10 == 0) {
            feelsLava(p);
        }
        float bears = play.own.growth(Kind.EMBER_HEART, play.air.age());
        float hot = ambient(p) + lava;
        hot *= 1 - bears;
        Armor worn = Armor.of(play.own.clothed(Kind.Part.BODY));
        if (worn != null) {
            hot *= worn.hot();
        }
        if (Layer.forY((int) p.y) == Layer.THE_SOURCE) {
            hot = Math.max(hot, 1 / Numbers.SOURCE_KILLS * (1 - 0.8f * bears)); // out of reach, but for those who bear the most
        }
        if (play.grown.rains()) {
            hot *= 0.4f; // it rains on them
        }
        if (inLava) {
            hot = Math.max(hot, 1 / Numbers.LAVA_KILLS * (1 - 0.6f * bears));
        }
        if (hot > 0) {
            heat += hot * dt;
            unhurt = 0;
        } else {
            heat = Math.max(0, heat - dt / Numbers.HEAT_FADES);
        }
        if (heat >= 1) {
            die("The heat killed you.");
        }
    }

    /** What the place they are at adds in a second, of what kills. */
    private float ambient(Player p) {
        if (play.ruins != null && play.ruins.has(com.example.abyss.world.gen.places.Place.Good.COOL)) {
            return 0;
        }
        Layer l = Layer.forY((int) p.y);
        float deep = (float) (l.getYStart() - p.y) / (l.getYStart() - l.getYEnd());
        float hot = switch (l) {
            case THE_DRAIN -> deep < 0.5f ? 0 : (deep - 0.5f) * 2 / Numbers.DRAIN_KILLS;
            case THE_BOILER -> (0.6f + 0.4f * deep) / Numbers.BOILER_KILLS;
            default -> 0;
        };
        if (l.ordinal() >= Layer.OCEANIA.ordinal() && play.air.push((float) p.x, (float) p.y + 0.9f, (float) p.z, blast)) {
            hot += blast[3] / Numbers.STEAM_KILLS;
        }
        if (block(p, 0.4) == VoxelType.BRINE.id()) {
            hot += 1 / Numbers.BRINE_KILLS;
        }
        return hot;
    }

    private int block(Player p, double up) {
        return play.world.getBlock((int) Math.floor(p.x), (int) Math.floor(p.y + up), (int) Math.floor(p.z));
    }

    /** How near the nearest lava is, and so how hot. */
    private void feelsLava(Player p) {
        inLava = block(p, 0.1) == VoxelType.LAVA.id() || block(p, 0.9) == VoxelType.LAVA.id();
        lava = 0;
        int bx = (int) Math.floor(p.x);
        int by = (int) Math.floor(p.y + 0.9);
        int bz = (int) Math.floor(p.z);
        World w = play.world;
        for (int dy = -NEAR; dy <= NEAR; dy++) {
            for (int dx = -NEAR; dx <= NEAR; dx++) {
                for (int dz = -NEAR; dz <= NEAR; dz++) {
                    int id = w.getBlock(bx + dx, by + dy, bz + dz);
                    if (id == VoxelType.LAVA.id() || id == VoxelType.CORE.id()) {
                        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                        lava = Math.max(lava, (float) (1 - d / (NEAR + 1.5)) / Numbers.LAVA_NEAR_KILLS);
                    }
                }
            }
        }
    }

    /** How full of water what they wear is, 0 to 1. It takes a while to fill, most of it drips out in a minute, and the rest dries with them. */
    private float soaked;

    private void soaks(Player p, float dt) {
        if (p.submerged > 0.3f) {
            soaked = Math.min(1, soaked + p.submerged * dt / Numbers.FILLS);
        } else {
            soaked = soaked > 0.4f ? soaked - dt / 100 : Math.max(0, Math.min(soaked, chill.wet) - dt / Numbers.DRIES);
        }
    }

    private void drowns(Player p, float dt) {
        soaks(p, dt);
        double mouth = p.y + Player.EYE_HEIGHT - 0.12;
        boolean under = p.submerged > 0.6f && Swimming.find(play.world, play.air, p.x, p.y, p.z, Player.HEIGHT, water) && !water.falling && mouth < water.surface;
        if (!under) {
            drowning = Math.max(0, drowning - dt / Numbers.AIR_BACK);
            return;
        }
        unhurt = 0;
        float gills = play.own.growth(Kind.BRINE_GILLS, play.air.age());
        boolean brine = block(p, Player.EYE_HEIGHT) == VoxelType.BRINE.id();
        // In plain water the first of them are enough; in the brine only when they have grown in.
        float need = brine ? gills >= 1 ? 0 : 1 : Math.max(0, 1 - gills * 3);
        if (need == 0) {
            drowning = Math.max(0, drowning - dt / Numbers.AIR_BACK);
            return;
        }
        drowning += need * (1 + 0.5f * p.gifts.drags) * dt / Numbers.AIR; // every stroke is work in it
        if (drowning >= 1) {
            die("You drowned.");
        }
    }

    // ------------------------------------------------------------------ what heals

    private void heals(Player p, float dt) {
        if (ticks % 30 == 0) {
            rests = play.restful();
        }
        Part sewn = body().sews(dt);
        if (sewn != null) {
            play.say(sewn.label + ": whole again.");
        }
        boolean hurt = body().any();
        if (resting()) {
            body().heal(dt / Numbers.REST);
            if (hurt && !told) {
                told = true;
                play.say("You can rest here. What is hurt gets well.");
            }
            if (hurt && !body().any()) {
                play.say("You are whole again.");
            }
        } else if (!rests) {
            told = false;
        }
        float wood = play.own.growth(Kind.HEARTWOOD, play.air.age());
        if (wood > 0 && hurt && com.example.abyss.world.air.Day.light(play.air.now()) > 0.4f && lit(p)) {
            body().heal(dt * wood / Numbers.HEARTWOOD_HEALS);
        }
    }

    /** They have been told that they can rest here. */
    void rested() {
        told = true;
        rests = true;
    }

    /** Whether they are getting well where they are. */
    boolean resting() {
        return rests && unhurt > CALM;
    }

    /** Whether nothing has hurt or frightened them for a while. */
    boolean calm() {
        return unhurt > CALM;
    }

    /** Whether the sun, or its light that comes down the shaft, falls on them. */
    boolean sunlit() {
        return lit(play.player);
    }

    /** Whether the light that comes down the shaft falls on them. */
    private boolean lit(Player p) {
        double r = Math.hypot(p.x, p.z);
        float edge = ShaftLight.radius((float) p.y);
        if (p.y < ShaftLight.SUN_GONE_Y && r > edge + 0.5f * ShaftLight.fadeWidth(edge)) {
            return false;
        }
        return com.example.abyss.life.Life.open(play.world, p.x, p.y, p.z) > 0.3f;
    }

    // ------------------------------------------------------------------ dying, and after

    /** They die: the body stays where it is, with all they had. */
    void die(String how) {
        if (away()) {
            return;
        }
        play.leaves();
        play.arts.dies();
        Player p = play.player;
        left = Remains.of(play.own, p.x, p.y, p.z, (float) Math.toRadians(p.facing(1)), play.air.age(), how);
        left.vx = p.vx * 0.4f;
        left.vz = p.vz * 0.4f;
        play.fallen.add(left);
        stage = Stage.DYING;
        crash.over();
        since = clock;
        heat = drowning = 0;
        chill.clear();
        breath = 1;
        gasping = false;
        chosen = 0;
        limits(p.gifts);
    }

    /** They are gone altogether: they die of it, and no body lies anywhere with what they had. The relic makes them again as after any death. */
    void vanish(String how) {
        if (away()) {
            return;
        }
        die(how);
        play.fallen.remove(left); // where it was is still known
    }

    /** What happens by itself while they aren't there. */
    private void passes(Player p, float dt) {
        p.vx = 0;
        p.vz = 0;
        double t = clock - since;
        switch (stage) {
            case DYING -> {
                if (t > DIES && play.arrived()) {
                    stage = play.places().isEmpty() ? Stage.GONE : Stage.CHOOSING;
                    since = clock;
                }
            }
            case GONE -> {
                for (int i = 0; i < CHISELS.length; i++) {
                    if (t >= CHISELS[i] && t - dt < CHISELS[i]) {
                        play.heard(com.example.abyss.sound.Sound.CHISEL, p.x, p.y + 1.5, p.z, 0.5f + 0.1f * (i % 2), 0.94f + 0.04f * (i * 2 % 3));
                    }
                }
                if (t > STAYS_DARK) {
                    play.another(left);
                }
            }
            case MAKING -> {
                if (p.waitingForChunks) {
                    since = clock; // nothing is there yet to be made in
                    p.teleport(at.x, at.y + 0.05, at.z);
                } else if (t > MADE) {
                    stage = Stage.STEPPING;
                    since = clock;
                }
            }
            case STEPPING -> {
                p.vx = 3.4f * (float) Math.cos(at.yaw);
                p.vz = 3.4f * (float) Math.sin(at.yaw);
                if (t > STEPS_OUT) {
                    stage = Stage.ALIVE;
                    play.say("You are made again. What you carried lies with your body.");
                }
            }
            default -> {
            }
        }
    }

    /** They look at another of the places they can wake at. */
    void choose(int step) {
        if (stage == Stage.CHOOSING) {
            chosen = Math.floorMod(chosen + step, play.places().size());
        }
    }

    void pick(int nr) {
        if (stage == Stage.CHOOSING && nr < play.places().size()) {
            chosen = nr;
        }
    }

    /** They wake at the place they chose. */
    void wake() {
        if (stage != Stage.CHOOSING) {
            return;
        }
        List<Place> all = play.places();
        at = all.get(Math.min(chosen, all.size() - 1));
        body().clear();
        Player p = play.player;
        p.teleport(at.x, at.y + 0.05, at.z);
        p.flying = false;
        p.noclip = false;
        p.yaw = (float) Math.toDegrees(at.yaw);
        p.pitch = -8;
        blackUntil = 0;
        unhurt = 99;
        stage = Stage.MAKING;
        since = clock;
    }

    /** Somebody else is there, with nothing wrong with them. */
    void begins() {
        stage = Stage.ALIVE;
        since = clock;
        left = null;
        heat = drowning = 0;
        chill.clear();
        breath = 1;
        gasping = false;
        blackUntil = 0;
        blackNext = -1;
        unhurt = 99;
        limits(play.player.gifts);
    }

    /** How dark it is before their eyes, from 0 to 1. */
    float dark() {
        double t = clock - since;
        return switch (stage) {
            case DYING -> (float) Math.clamp((t - 0.9) / (DARKENS - 0.9), 0, 1);
            case CHOOSING, GONE -> 1;
            case MAKING -> play.player.waitingForChunks ? 1 : (float) Math.clamp(1 - t / 1.1, 0, 1);
            default -> {
                double left = blackUntil - clock;
                yield left <= 0 ? 0 : (float) Math.clamp(Math.min(left / 0.4, (1.6 - left) / 0.3), 0, 1);
            }
        };
    }

    /** Seconds since they died, or since whatever comes after. */
    double sinceThen() {
        return clock - since;
    }

    /** How much the view sways, 0 to 1. */
    float sways() {
        return away() ? 0 : body().of(Part.HEAD) == State.BROKEN ? 1 : 0;
    }

    /** What they feel that no part of them shows, in words. */
    List<String> feels() {
        List<String> out = new ArrayList<>();
        if (heat > 0.08f) {
            out.add(heat > 0.6f ? "You are burning up. Get out of the heat." : "It is too hot here.");
        }
        if (drowning > 0.08f) {
            out.add(drowning > 0.6f ? "You are drowning." : "You are out of air.");
        }
        if (!chill.says().isEmpty()) {
            out.add(chill.says());
        }
        if (!play.mender.says().isEmpty()) {
            out.add(play.mender.says());
        }
        return out;
    }

    // ------------------------------------------------------------------ keeping

    void write(DataOutput out) throws IOException {
        out.writeFloat(heat);
        out.writeFloat(drowning);
        out.writeBoolean(stage == Stage.DYING || stage == Stage.CHOOSING || stage == Stage.GONE);
    }

    void read(DataInput in) throws IOException {
        heat = in.readFloat();
        drowning = in.readFloat();
        if (in.readBoolean()) {
            stage = Stage.DYING; // and on to where they choose
            since = clock - DARKENS;
        }
    }
}
