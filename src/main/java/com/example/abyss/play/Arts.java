package com.example.abyss.play;

import com.example.abyss.art.Art;
import com.example.abyss.art.Beam;
import com.example.abyss.art.Being;
import com.example.abyss.art.Burst;
import com.example.abyss.art.Crescent;
import com.example.abyss.art.Fan;
import com.example.abyss.art.FarBlow;
import com.example.abyss.art.Field;
import com.example.abyss.art.Fire;
import com.example.abyss.art.Gathers;
import com.example.abyss.art.HangingCut;
import com.example.abyss.art.Knives;
import com.example.abyss.art.Lands;
import com.example.abyss.art.Line;
import com.example.abyss.art.Moon;
import com.example.abyss.art.Ripple;
import com.example.abyss.art.Whip;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Effort;
import com.example.abyss.life.Effort.Does;
import com.example.abyss.life.Person;
import com.example.abyss.life.Swing;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.power.Slice;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayDeque;
import java.util.List;

/**
 * What the player does with an artifact: which button does what, what they hold looks like while they do, and how long it has to be held. What it does then is in
 * {@code art/}, for whoever uses one.
 */
public final class Arts {

    /** How grown an augment has to be before it is something to strike with. */
    static final float STRIKES = 0.35f;
    /** How fast a bare Thin Edge sinks through whatever it lies on, in blocks a second. */
    private static final double SINKS = 0.6;

    /** Held so long, the button calls the knives back to hover; and so long again, the first comes into the hand, and after that one each time. */
    static final float CALLS = 0.7f;
    static final float COMES = 1.5f;
    private static final float EACH = 0.45f;
    /** How long The Last Word draws in light, and how long it rests after that: a game day. */
    static final float DRAWS = 3;
    static final double RESTS = 1200;
    /** How long the Patient Hammer is held up until all it has kept lands, and how much it keeps. */
    static final float GATHERS = 1.3f;
    private static final int KEEPS = 24;
    /** How long The Grudge remembers a blow, and how many. */
    static final double REMEMBERS = 60;
    private static final int BLOWS = 12;

    final Play play;
    final Ground ground;
    public final Art art;
    public final Fire fire;
    public final Handy handy;
    public final Around around;
    public final Grapnels grapnels;
    /** What they had in their hand a moment ago. */
    private Item had;
    /** Whether The Thin Edge is out of its sheath, First Light burns, and the umbrella is open: only ever in the hand. */
    boolean bare;

    /** The left button, as the artifacts have it: whether it is down, for how long, and whether it is something else than a blow until they let go. */
    private boolean down;
    private float held;
    private boolean theirs;
    /** They pressed it with an empty hand, and knives of theirs are about. */
    private boolean points;

    private Moon moon;
    private Knives knives;
    private Whip whip;
    /** The Backbone while it is a whip and lies about them. */
    public final com.example.abyss.life.Coils coils = new com.example.abyss.life.Coils();
    private boolean spine;
    private Line line;
    /** How much light The Last Word has drawn in, 0 to 1, and how far its plates are open. */
    private float drawn;
    private float plates;
    /** How they hold it: set against what comes out of it. */
    public final com.example.abyss.life.Brace brace = new com.example.abyss.life.Brace();
    private Gathers gathers;
    /** What all of them does while they use something. */
    public final Effort effort = new Effort();
    private Crescent flying;
    /** How far a stone's throw the line has them moved, for the dust their heels throw up. */
    private double scraped;
    /** Something was let go in the middle of a blow, and the arm still follows it: until then. */
    private double follows;
    private double t;

    /** A blow the Patient Hammer has kept: where on whom, or in what. */
    private record Kept(Object on, Object in, double x, double y, double z, float[] ray, float[] moves, boolean heavy) {
    }

    private final ArrayDeque<Kept> kept = new ArrayDeque<>();
    /** When each blow came that The Grudge has stopped. */
    private final ArrayDeque<Double> grudges = new ArrayDeque<>();

    /** Where the hand was drawn last that holds something, in the world, and when. */
    private final double[] hand = new double[3];
    private double handAt = -9;
    /** Where they were a moment ago. */
    private double atX;
    private double atY;
    private double atZ;

    Arts(Play play) {
        this.play = play;
        ground = new Ground(play);
        art = new Art(ground);
        fire = art.add(new Fire(ground));
        around = art.add(new Around(play, ground));
        art.add(new com.example.abyss.art.Falling(ground, ground.me));
        handy = new Handy(play, this);
        maw = new Maw(play);
        grapnels = new Grapnels(play);
    }

    /** All the rest is there as well: what slows time slows it. */
    void begins() {
        play.powers.paces(art::at);
        play.lying.paced = art::at;
        play.aiming.shots.pace = art;
        play.blade.strewn.pace = art;
    }

    /** The town is there: what slows time slows it as well. */
    void meets(com.example.abyss.life.Folk folk) {
        folk.paces(art);
        folk.shots.pace = art;
    }

    void meets(com.example.abyss.mob.Pit pit) {
        pit.paces(art);
    }

    // ------------------------------------------------------------------ what they strike with

    private Kind hand() {
        return play.own.hand == null ? null : play.own.hand.kind();
    }

    /** What a blow of theirs is one with: what they hold, and with an empty hand what has grown into it. */
    Kind with() {
        Kind k = hand();
        if (k != null) {
            return k;
        }
        double age = play.air.age();
        boolean arm = play.own.injuries.of(Injuries.Part.RIGHT_ARM).compareTo(Injuries.State.BROKEN) < 0 || play.own.injuries.of(Injuries.Part.LEFT_ARM).compareTo(Injuries.State.BROKEN) < 0;
        return !arm ? null : play.own.growth(Kind.MANTIS_ARMS, age) > STRIKES ? Kind.MANTIS_ARMS : play.own.growth(Kind.HEARTWOOD, age) > STRIKES ? Kind.HEARTWOOD : null;
    }

    /** And which weapon that is. */
    public Weapon weapon() {
        Item i = play.own.hand;
        return i == null ? Weapon.of(with()) : i.kind().sort == Kind.Sort.AUGMENT ? Weapon.LUMP : Weapon.of(i);
    }

    /** Whether something is only ever swung, and never used to work on a block. */
    boolean fights(Kind k) {
        return k == null ? with() != null : switch (k) {
            case THIN_EDGE, FIRST_LIGHT, STANDING_CUT, BACKBONE, GIVE_AND_TAKE, CRESCENT, GRUDGE, DOWNSTROKE, PATIENT_HAMMER, SMALL_MOON, FAR_FIST, LAST_WORD, HOUND_KNIVES -> true;
            default -> false;
        };
    }

    /** Whether another blow can begin: not while what they strike with is out there. */
    boolean frees() {
        Kind k = hand();
        return k == Kind.SMALL_MOON ? moon == null || !moon.away() : k != Kind.BACKBONE || whip == null;
    }

    /** A blow begins. */
    void begins(Weapon w) {
        if (w == Weapon.THIN_EDGE || w == Weapon.FIRST_LIGHT) {
            draws();
        }
    }

    /** How fast they came down, which goes into a blow as they land and just after; and how long they have stood since. */
    private double fell;
    private double landed;
    /** When The Downstroke last went into the floor. */
    private double came = -9;

    /** How many times as hard a blow is as one like that, going that way. */
    float more(Swing s, float[] moves) {
        if (s.with() == Weapon.DOWNSTROKE) {
            // Light to lift, and terribly heavy as it comes down: sideways next to nothing.
            float down = -moves[1];
            return down < 0.35f ? 0.25f : 0.8f + 1.3f * down * (s.heavy() ? 1.25f : 1) + (float) Math.min(2, fell * 0.16);
        }
        if (s.with().eats()) {
            return 1 + 2.6f * (s.with().bites() - 0.09f); // the bigger, the more there is between its teeth
        }
        return 1;
    }

    /** A blow of theirs has landed on somebody. */
    void lands(Swing s, Cut c, Object on, float[] moves) {
        fought(Blade.whose(on), on);
        handy.struck();
        play.grown.touches(ground.being(on));
        if (s.with() == Weapon.NAIL && around.pins.goesIn(play.own.hand, c, on)) {
            play.own.hand = null; // it stays there
            play.relay();
        }
        if (s.with().eats()) {
            maw.bites(c, on);
            eats(on, c);
        }
        if (s.with() == Weapon.DOWNSTROKE && -moves[1] > 0.5f && slam == null) {
            comesDown(s); // whoever is between it and the floor doesn't keep it from the floor
        }
        if (s.with() == Weapon.DOWNSTROKE && -moves[1] > 0.5f && c.heavy) {
            Being b = ground.being(on);
            if (!b.dead() && !b.flies() && b.weight() < 4) {
                b.flings(0, -1, 0, 1.2); // there is no standing up under that
            }
        }
    }

    /** They are at it with somebody: what goes for whoever they fight goes there. */
    void fought(Object who, Object met) {
        if (knives != null && met != null) {
            knives.goes(ground.being(met));
        }
    }

    /** Somebody has gone for them. */
    void hurtBy(Person p) {
        if (knives != null && p != null) {
            knives.goes(ground.person(p));
        }
    }

    /** Something has bitten or struck them, from there. */
    void hurtFrom(double x, double y, double z) {
        if (knives == null) {
            return;
        }
        Being nearest = null;
        for (Being b : ground.near(x, y, z, 6)) {
            if (b.self() != ground.me.self() && !b.dead() && (nearest == null || b.distance(x, y + 0.5, z) < nearest.distance(x, y + 0.5, z))) {
                nearest = b;
            }
        }
        if (nearest != null) {
            knives.goes(nearest);
        }
    }

    /** Its mouth. */
    final Maw maw;

    /** How it holds its mouth, if it is in their hand. */
    public com.example.abyss.life.Jaws jaws() {
        return hand() == Kind.GLUTTON ? maw.jaws : null;
    }

    /** The Glutton eats what it has killed, and is bigger for it: what is small goes down whole, and of the rest it has as much as it bites off, until nothing is left. */
    private void eats(Object on, Cut c) {
        Being b = ground.being(on);
        Weapon w = play.arts.weapon();
        if (!c.killed && !b.dead()) {
            return;
        }
        int many = on instanceof Town.Met m ? play.town.folk.bitten(m.who()) : play.prey.pit.bitten((com.example.abyss.mob.Pit.Met) on);
        // So many mouthfuls there are in something of that weight.
        double mouthfuls = 0.22 * Math.max(0.3, b.weight()) / (w.bites() * w.bites());
        boolean all = c.killed && b.weight() <= w.gulps() || c.bitten && many >= Math.max(3, mouthfuls);
        if (!c.killed && !all) {
            return;
        }
        Item axe = play.own.hand;
        if (axe == null || axe.kind() != Kind.GLUTTON) {
            return;
        }
        double x = b.x();
        double y = b.y() + 0.5;
        double z = b.z();
        if (all) {
            b.gone(ground.me, true);
            play.heard(Sound.TEETH, x, y, z, 1, 0.55f);
            play.blade.strewn.drips(x, y, z, 0, 0.4f, 0, 26, 2.8f);
        }
        if (!c.killed) {
            return; // it grows by what it kills
        }
        int was = axe.marks();
        play.own.hand = axe.keeping(Math.min(8, was + 1));
        had = play.own.hand;
        play.learn(Kind.GLUTTON);
        if (Weapon.glutton(was + 1) != Weapon.glutton(was)) {
            play.say("It swallows, and is longer in the hand.");
        }
        play.relay();
    }

    // ------------------------------------------------------------------ what a swing lets go

    /** Whether something else strikes than the thing in the hand: what hangs on it, or leaves it. */
    boolean replaces(Swing s) {
        return !s.shoves() && !s.pitches() && switch (s.with()) {
            case SMALL_MOON, FAR_FIST -> true;
            case BACKBONE -> lashes();
            case CRESCENT, HARPOON -> s.heavy();
            case PATIENT_HAMMER -> s.pounding(); // it is for those it has struck before
            default -> false;
        };
    }

    /** The arm is where it gives what it has. {@code f} is the way they aim, and {@code d}, square to that, the way the arm goes. */
    void launches(Swing s, float[] f, float[] d) {
        switch (s.with()) {
            case SMALL_MOON -> {
                if (moon != null) {
                    if (s.heavy()) {
                        moon.shoots(f);
                        effort.begins(Does.HURLED);
                        kicks(-2);
                    } else {
                        moon.once();
                    }
                    play.learn(Kind.SMALL_MOON);
                }
            }
            case FAR_FIST -> {
                art.add(new FarBlow(ground, ground.me, f, s.heavy()));
                kicks(s.heavy() ? 2.2f : 0.8f);
                play.learn(Kind.FAR_FIST);
            }
            case BACKBONE -> {
                float[] way = s.stabs() ? new float[]{f[2], 0, -f[0]} : d;
                whip = art.add(new Whip(ground, ground.me, f, way, s.heavy()));
                play.learn(Kind.BACKBONE);
            }
            case CRESCENT -> flies(f, s.stabs() ? 1 : s.left(), s.stabs() ? 0.15 : s.up(), true);
            case HARPOON -> throwsLine(f);
            default -> {
            }
        }
    }

    /** Whether what they hold is The Backbone, and that a whip: so it is kept in the thing itself. */
    public boolean lashes() {
        return hand() == Kind.BACKBONE && play.own.hand.marks() == 2;
    }

    /** The Backbone falls apart into a whip, or draws together into a blade. */
    private void turns(boolean whip) {
        play.own.hand = play.own.hand.keeping(whip ? 2 : 0);
        play.heard(Sound.RATTLE, play.player.x, play.player.y + 1.1, play.player.z, 0.45f, whip ? 1.1f : 1.6f);
        play.learn(Kind.BACKBONE);
    }

    private void winds(float dt) {
        if (hand() != Kind.BACKBONE) {
            spine = false;
            return;
        }
        Swing s = play.blade.swing();
        if (lashes() && s.wards()) {
            turns(false); // nobody can hold a whip up against a blow
        }
        boolean is = lashes();
        if (!spine) {
            spine = true;
            coils.starts(is);
        }
        coils.away = whip != null;
        coils.vx = (float) play.player.wentX;
        coils.vy = (float) play.player.vy;
        coils.vz = (float) play.player.wentZ;
        coils.tick(dt, is, s.on() || whip != null || s.wards());
        if (coils.clicks() > 0) {
            play.heard(Sound.CHISEL, play.player.x, play.player.y + 1.1, play.player.z, 0.12f, 2.1f);
        }
    }

    /** Whether an arm goes on after what has left it. */
    boolean follows() {
        return t < follows;
    }

    /** Off goes a Crescent, round by the side they flicked to. */
    private void flies(float[] f, double left, double up, boolean heavy) {
        Item i = play.own.hand;
        if (i == null || i.kind() != Kind.CRESCENT) {
            return;
        }
        play.own.hand = null;
        double[] from = {play.player.x, play.player.y + play.player.eyes(), play.player.z};
        double far = ground.free(from[0], from[1], from[2], f, Crescent.FAR);
        Object who = play.blade.who(from[0], from[1], from[2], f, (float) far, java.util.Set.of());
        if (who != null) {
            far = Math.min(far, Blade.spot(who).far());
        }
        flying = art.add(new Crescent(ground, ground.me, i, f, Math.max(3, far), left, up, heavy));
        if (heavy) {
            effort.wheels(left >= 0);
        }
        follows = t + 0.4;
        play.learn(Kind.CRESCENT);
        play.relay();
    }

    private void throwsLine(float[] f) {
        Item i = play.own.hand;
        if (i == null || i.kind() != Kind.GIVE_AND_TAKE) {
            return;
        }
        play.own.hand = null;
        line = art.add(new Line(ground, ground.me, i, ground.me.hand(), f, 27));
        follows = t + 0.4;
        play.learn(Kind.GIVE_AND_TAKE);
        play.relay();
    }

    /** What they throw over the shoulder, if it doesn't just fly like anything else: whether it was that. */
    boolean throwsIt(Item i) {
        if (i.kind() != Kind.CRESCENT && i.kind() != Kind.GIVE_AND_TAKE && i.kind() != Kind.HOUND_KNIVES) {
            return false;
        }
        float[] f = ground.me.looks();
        switch (i.kind()) {
            case CRESCENT -> flies(f, 0.4, 0.9, true);
            case GIVE_AND_TAKE -> throwsLine(f);
            default -> letsKnife();
        }
        return true;
    }

    /** One of the knives is let go, and stays by them. */
    private void letsKnife() {
        Item one = play.own.part(play.own.hand, 1);
        if (one == null) {
            return;
        }
        if (knives == null) {
            knives = art.add(new Knives(ground, ground.me, one));
        }
        knives.lets(ground.me.hand());
        effort.begins(Does.FLICKS);
        play.heard(Sound.SWISH, play.player.x, play.player.y + 1.4, play.player.z, 0.4f, 1.8f);
        ground.wonders(ground.me, play.player.x, play.player.y + 1.4, play.player.z, 12);
        play.learn(Kind.HOUND_KNIVES);
        play.relay();
    }

    // ------------------------------------------------------------------ the buttons

    /** The left button. Whether it does something else than strike, for as long as it is down. */
    boolean press(boolean is) {
        boolean just = is && !down;
        boolean lets = !is && down;
        down = is;
        if (just) {
            held = 0;
            theirs = points = false;
        }
        if (just && line == null && !play.building.on && play.spread == null && !play.down() && grapnels.calls()) {
            theirs = true;
            return true;
        }
        if (play.building.on || play.spread != null || !play.fights()) {
            stops();
            return false;
        }
        Kind k = hand();
        if (lets) {
            boolean was = theirs;
            theirs = false;
            if (line != null && k == null) {
                line.pulls(false);
            }
            if (points && held < 0.25f) {
                points();
                if (play.blade.faces()) { // whoever is so near gets the hand as well
                    play.blade.press(true);
                    play.blade.press(false);
                }
            }
            points = false;
            if (was && k == Kind.LAST_WORD) {
                if (drawn >= 1) {
                    speaks();
                }
            }
            return false;
        }
        if (!is) {
            return false;
        }
        if (just) {
            if (k == Kind.LAST_WORD) {
                theirs = true;
                if (!rested()) {
                    play.say("Its cracks are dark. The light creeps back slowly.");
                    play.heard(Sound.HISS, play.player.x, play.player.y + 1.2, play.player.z, 0.3f, 0.6f);
                }
            } else if (k == null && line != null) {
                theirs = true;
                line.pulls(true);
            } else if (k == null && knives != null && knives.many() > 0) {
                theirs = points = true;
            } else if (k != null) {
                theirs = handy.presses(play.own.hand);
            }
        }
        return theirs;
    }

    /** Whatever they held the button for comes to nothing: their hands are at something else. */
    private void stops() {
        theirs = points = false;
        held = drawn = 0;
        if (line != null) {
            line.pulls(false);
        }
    }

    /** They point with an empty hand: the knives go for whoever is there. */
    private void points() {
        effort.begins(Does.POINTS);
        play.heard(Sound.SWISH, play.player.x, play.player.y + 1.3, play.player.z, 0.2f, 1.9f);
        double[] from = {play.player.x, play.player.y + play.player.eyes(), play.player.z};
        float[] f = ground.me.looks();
        double free = ground.free(from[0], from[1], from[2], f, 40);
        for (double wide = 0; wide < 0.09; wide += 0.02) {
            for (int i = 0; i < (wide == 0 ? 1 : 8); i++) {
                double a = i * Math.PI / 4;
                float level = Math.max(1e-3f, (float) Math.hypot(f[0], f[2]));
                float[] r = {(float) (f[0] - f[2] / level * Math.cos(a) * wide), (float) (f[1] + Math.sin(a) * wide), (float) (f[2] + f[0] / level * Math.cos(a) * wide)};
                float n = (float) Math.sqrt(r[0] * r[0] + r[1] * r[1] + r[2] * r[2]);
                r[0] /= n;
                r[1] /= n;
                r[2] /= n;
                Object who = play.blade.who(from[0], from[1], from[2], r, (float) free, java.util.Set.of());
                if (who != null) {
                    knives.goes(ground.being(who));
                    play.player.faceAim(0.5f);
                    return;
                }
            }
        }
        knives.calls(); // nobody there: heel
    }

    /**
     * The right button, before it does anything else.
     *
     * @return whether that was all
     */
    boolean use(Item i, boolean is, boolean just) {
        if ((i != null || line == null) && grapnels.use(i, is, just)) {
            return true;
        }
        if (i == null) {
            if (just && line != null) {
                line.comes();
                return true;
            }
            return false;
        }
        switch (i.kind()) {
            case BOW -> {
                return just && around.tied.turns();
            }
            case HOUND_KNIVES -> {
                if (just) {
                    letsKnife();
                }
                return true;
            }
            case FIRST_LIGHT -> {
                if (just) {
                    covers();
                }
                return true;
            }
            default -> {
                return handy.uses(i, is, just);
            }
        }
    }

    /** The key that drops things was tapped. Whether it let go of something else. */
    boolean drops() {
        if (hand() == null && line != null) {
            line.letGo();
            line = null;
            play.say("You let the line go.");
            return true;
        }
        return grapnels.drops();
    }

    // ------------------------------------------------------------------ The Last Word

    private boolean rested() {
        return play.own.hand.marks() <= play.air.age();
    }

    /** What they hold is let go of: everything in its way is gone, for good. */
    private void speaks() {
        drawn = 0;
        float[] f = ground.me.looks();
        double[] h = ground.me.hand();
        // From the mouth of it, at what they look at.
        double ex = play.player.x;
        double ey = play.player.y + play.player.eyes();
        double ez = play.player.z;
        float[] to = {(float) (ex + f[0] * 40 - h[0]), (float) (ey + f[1] * 40 - h[1]), (float) (ez + f[2] * 40 - h[2])};
        float n = (float) Math.sqrt(to[0] * to[0] + to[1] * to[1] + to[2] * to[2]);
        Beam beam = new Beam(ground, ground.me, h, new float[]{to[0] / n, to[1] / n, to[2] / n});
        art.add(beam);
        brace.since = 0;
        kicks(6);
        brace.yaw = (float) Math.atan2(to[2], to[0]);
        brace.pitch = (float) Math.asin(Math.clamp(to[1] / n, -1, 1));
        art.add(beam.hot);
        play.own.hand = play.own.hand.keeping((int) Math.ceil(play.air.age() + RESTS));
        had = play.own.hand;
        play.learn(Kind.LAST_WORD);
        play.player.faceAim(1);
        if (play.town != null) {
            play.town.folk.alarmed(play.town, h[0], h[1], h[2], 140);
        }
        play.relay();
    }

    // ------------------------------------------------------------------ the Patient Hammer

    /** A blow with a Patient Hammer does nothing yet. Whether it was one. */
    boolean keeps(Swing s, Object on, double x, double y, double z, float[] ray, float[] moves) {
        if (s.with() != Weapon.PATIENT_HAMMER) {
            return false;
        }
        double far = Blade.spot(on).far();
        Being b = ground.being(on);
        keeps(new Kept(Blade.whose(on), on, x + ray[0] * far - b.x(), y + ray[1] * far - b.y(), z + ray[2] * far - b.z(), ray.clone(), moves.clone(), s.heavy()));
        play.heard(Sound.CHISEL, x + ray[0] * far, y + ray[1] * far, z + ray[2] * far, 0.25f, 1.6f);
        return true;
    }

    private void keeps(Kept k) {
        if (kept.size() >= KEEPS) {
            kept.removeFirst();
        }
        kept.addLast(k);
        play.learn(Kind.PATIENT_HAMMER);
    }

    /** All it has kept lands at once, wherever that is by now. */
    private void gathers() {
        if (kept.isEmpty()) {
            return;
        }
        double lx = 0;
        double ly = 0;
        double lz = 0;
        for (Kept k : List.copyOf(kept)) {
            double[] at = at(k);
            if (at == null) {
                continue;
            }
            art.add(new Lands(at[0] - k.ray[0] * 0.05, at[1] - k.ray[1] * 0.05, at[2] - k.ray[2] * 0.05, k.moves, k.heavy));
            lx = at[0];
            ly = at[1];
            lz = at[2];
            if (k.on == null) {
                ground.breaks(ground.me, at[0] + k.ray[0] * 0.2, at[1] + k.ray[1] * 0.2, at[2] + k.ray[2] * 0.2, k.heavy ? 0.75 : 0.5, new float[]{k.ray[0], k.ray[2]});
                continue;
            }
            double sx = at[0] - k.ray[0];
            double sy = at[1] - k.ray[1];
            double sz = at[2] - k.ray[2];
            java.util.Set<Object> not = new java.util.HashSet<>();
            not.add(play);
            for (Being o : ground.near(at[0], at[1], at[2], 3)) {
                if (o.self() != k.on) {
                    not.add(o.self());
                }
            }
            Field.Met on = ground.touch(sx, sy, sz, k.ray, 2.2, not);
            if (on != null) {
                ground.lands(ground.me, new Field.Blow(Weapon.PATIENT_HAMMER, k.heavy, false, 1, 1, true), on, sx, sy, sz, k.ray, k.moves);
                fought(k.on, on.in());
            }
        }
        double loud = Math.min(1, 0.4 + kept.size() * 0.12);
        play.heard(Sound.STRIKE, lx, ly, lz, 1, 0.55f);
        play.heard(Sound.BLAST, lx, ly, lz, (float) loud * 0.7f, 1.6f);
        play.startles(lx, ly, lz, 14 + kept.size() * 3);
        kept.clear();
    }

    /** Where a blow it has kept is now, or null if nothing is there any more. */
    private double[] at(Kept k) {
        if (k.on == null) {
            return new double[]{k.x, k.y, k.z};
        }
        Being b = ground.being(k.in);
        return b.dead() || b.y() < -90000 ? null : new double[]{b.x() + k.x, b.y() + k.y, b.z() + k.z};
    }

    // ------------------------------------------------------------------ The Grudge

    /** What they hold up has stopped a blow. */
    void stopped(boolean heavy) {
        if (hand() != Kind.GRUDGE) {
            return;
        }
        for (int i = 0; i < (heavy ? 2 : 1); i++) {
            if (grudges.size() >= BLOWS) {
                grudges.removeFirst();
            }
            grudges.addLast(t);
        }
        play.heard(Sound.CHISEL, play.player.x, play.player.y + 1.2, play.player.z, 0.4f, 0.6f + 0.05f * grudges.size());
    }

    /** Whether somebody close by is about to strike. */
    public boolean meant() {
        return ground.near(play.player.x, play.player.y + 1, play.player.z, 4).stream().anyMatch(b -> b != ground.me && b.means(ground.me));
    }

    /** How many blows it has kept, those it has forgotten left out. */
    public int grudges() {
        while (!grudges.isEmpty() && t - grudges.getFirst() > REMEMBERS) {
            grudges.removeFirst();
        }
        return grudges.size();
    }

    /**
     * They push somebody with it: whoever that is gets all of them back, and is thrown by them as far as so many blows throw; whoever stands close behind is thrown too.
     *
     * @return whether it had any to give, so that nobody is only pushed
     */
    boolean shoved(Object who, double x, double y, double z, float[] ray) {
        int many = hand() == Kind.GRUDGE ? grudges() : 0;
        if (many == 0) {
            return false;
        }
        grudges.clear();
        play.learn(Kind.GRUDGE);
        double far = Blade.spot(who).far();
        Field.Met on = new Field.Met(ground.being(who), far, Blade.spot(who), who);
        ground.lands(ground.me, new Field.Blow(Weapon.GRUDGE, true, false, 1, 0.7f + 0.55f * many, true), on, x, y, z, ray, ray);
        double v = 3.5 + 1.1 * many;
        double up = 2.6 + 0.3 * many;
        on.who().flings(ray[0] * v, up, ray[2] * v, 0.4 + 0.15 * many);
        double reach = 1.2 + 0.25 * many;
        for (Being b : ground.near(x + ray[0] * reach, y - 0.8, z + ray[2] * reach, reach)) {
            double dx = b.x() - x;
            double dz = b.z() - z;
            double off = Math.max(0.3, Math.hypot(dx, dz));
            if (b != ground.me && b != on.who() && b.self() != who && (dx * ray[0] + dz * ray[2]) / off > 0.6) {
                double k = v * 0.7 * Math.max(0.2, 1 - off / (2 * reach));
                b.flings(dx / off * k, up * 0.7, dz / off * k, 0.3);
            }
        }
        art.add(new Burst(ground, x + ray[0] * 0.6, y - 0.35, z + ray[2] * 0.6, ray, many));
        play.heard(Sound.HELMET_RING, x, y, z, 1, 0.5f);
        play.heard(Sound.BLAST, x, y, z, Math.min(1, 0.25f + 0.08f * many), 1.5f);
        play.blade.strewn.sparks(x + ray[0] * far, y + ray[1] * far, z + ray[2] * far, ray[0], 0.3f, ray[2], 8 + 3 * many);
        play.startles(x, y, z, 10 + 2 * many);
        return true;
    }

    // ------------------------------------------------------------------ what they weigh

    /** What they weigh against a person. */
    double heavy() {
        return handy.heavy();
    }

    /** How far along a line something goes that nothing alive stops: light is stopped by a wall, and an edge without thickness isn't. */
    double through(Weapon w, double x, double y, double z, float[] ray, double reach) {
        return w == Weapon.THIN_EDGE ? reach : ground.free(x, y, z, ray, reach);
    }

    void parts(Person p, double x, double y, double z) {
        Kind k = play.town.folk.parts(p);
        if (k == null) {
            return;
        }
        ground.halves(new Item(k), x, y, z, (float) p.yaw());
        play.blade.strewn.sparks(x, y, z, 0, 0.2f, 0, 3);
        play.heard(Sound.CHISEL, x, y, z, 0.6f, 2);
        play.town.folk.strike(play.town, p, 0, 0, 0);
    }

    /** A blade has been over a piece of the air. {@code through}: whether it is one that nothing stops. */
    void sweeps(Swing s, Fan over, boolean through) {
        if (s.with() == Weapon.FIRST_LIGHT) {
            shines(over);
        } else if (s.with() == Weapon.STANDING_CUT && over.to() - over.from() > 0.2) {
            art.add(new HangingCut(ground, ground.me, over));
            play.learn(Kind.STANDING_CUT);
        } else if (s.with() == Weapon.DOWNSTROKE && over.d()[1] < -0.55f) {
            comesDown(s);
        }
        if (s.with() == Weapon.THIN_EDGE) {
            slits(over, s.heavy(), true, true);
        }
    }

    /**
     * An edge without thickness has gone on so far: what stands there is in two.
     *
     * @param begins whether that was the first of it, and {@code ends} the last: what it freed lets go then
     */
    void slits(Fan over, boolean heavy, boolean begins, boolean ends) {
        if (begins) {
            slit = null;
        }
        Fan deep = new Fan(over.x(), over.y(), over.z(), over.f(), over.d(), over.from(), over.to(), over.near(), over.far() + (heavy ? 0.7 : 0));
        Slice.Done now = ground.opens(deep);
        if (now.any()) {
            if (slit == null) {
                rings(now);
            }
            play.powers.dusts(now.x(), now.y(), now.z(), now.of(), 2, 0.7f);
            slit = slit == null ? now : new Slice.Done(slit.cubes() + now.cubes(), slit.of(), slit.x(), slit.y(), slit.z(), List.of());
        }
        push = over;
        if (ends) {
            lets();
        }
    }

    /** What the edge has cut in this blow so far, and the way it went last. */
    private Slice.Done slit;
    private Fan push;

    /** The edge is through, or was stopped half way: what hangs on nothing now comes down. */
    private void lets() {
        float[] m = push.moves(0);
        float level = Math.max(0.3f, (float) Math.hypot(m[0], m[2]));
        var freed = play.powers.slice().loosens(new float[]{m[0] / level * 0.6f + push.f()[0] * 0.3f, m[2] / level * 0.6f + push.f()[2] * 0.3f});
        if (slit != null) {
            play.powers.dusts(slit.x(), slit.y(), slit.z(), slit.of(), Math.min(12, 2 + slit.cubes() / 12), 0.7f);
            for (var piece : freed) {
                if (piece.weight() > 40) {
                    play.startles(piece.x, piece.y, piece.z, 24);
                }
            }
            play.broke((int) Math.floor(slit.x()), (int) Math.floor(slit.y()), (int) Math.floor(slit.z()));
        }
        slit = null;
    }

    /** Rock and wood say very little to an edge like that: a thin sound, and a breath of dust along the cut. */
    private void rings(Slice.Done done) {
        boolean wood = Slice.soft(done.of().id()) || switch (done.of()) {
            case WOOD, BARK, DEADWOOD, ROTWOOD, PLANK, LEAVES, VINE -> true;
            default -> false;
        };
        play.heard(wood ? Sound.HIT_WOOD : Sound.CHISEL, done.x(), done.y(), done.z(), wood ? 0.35f : 0.4f, wood ? 1.7f : 2.2f);
        play.knows(Kind.THIN_EDGE);
    }

    /** Light is stopped by a wall: it glitters there, and nothing comes of it. */
    private void shines(Fan over) {
        boolean met = false;
        for (double a = over.from(); a <= over.to(); a += 0.16) {
            float[] ray = over.ray(a);
            double free = ground.free(over.x(), over.y(), over.z(), ray, over.far());
            if (free < over.far() - 0.05) {
                double x = over.x() + ray[0] * free;
                double y = over.y() + ray[1] * free;
                double z = over.z() + ray[2] * free;
                if (!met) {
                    met = true;
                    play.heard(Sound.HISS, x, y, z, 0.3f, 1.8f);
                }
                play.blade.strewn.sparks(x - ray[0] * 0.05, y - ray[1] * 0.05, z - ray[2] * 0.05, -ray[0] * 0.2f, 0.25f, -ray[2] * 0.2f, 1);
            }
        }
    }

    /** The Downstroke lands: the ground before them gives, and under a leap there is no floor any more. */
    private Slam slam;

    /** What they held back is let go of: with The Downstroke they leap. Whether they did. */
    boolean leaps(Swing s) {
        var p = play.player;
        if (s.with() != Weapon.DOWNSTROKE || s.pitches() || p.submerged > 0.5f || p.gifts.leap <= 0 || p.gifts.stone || p.flying || p.noclip || play.down()) {
            return false;
        }
        double yaw = Math.toRadians(play.blade.yaw());
        float[] f = ground.me.looks();
        double free = ground.free(p.x, p.y + p.eyes(), p.z, f, 12);
        double goal = free * Math.hypot(f[0], f[2]);
        for (Being b : ground.near(p.x + Math.cos(yaw) * 2.4, p.y + 1, p.z + Math.sin(yaw) * 2.4, 2.6)) {
            double on = (b.x() - p.x) * Math.cos(yaw) + (b.z() - p.z) * Math.sin(yaw);
            double off = Math.abs((b.x() - p.x) * Math.sin(yaw) - (b.z() - p.z) * Math.cos(yaw));
            if (b.self() != ground.me.self() && !b.dead() && on > 0.4 && off < 0.9) {
                goal = Math.min(goal, on); // it is meant for whoever is there
            }
        }
        s.leaps();
        slam = new Slam(play, p, s, play.blade::smashes, yaw, goal);
        p.faceAim(0.8f);
        play.heard(Sound.SWISH, p.x, p.y + 1, p.z, 0.8f, 1.3f);
        return true;
    }

    /** How fast somebody comes down who is pulled by what they hold, for what it does to their legs. */
    float softens(float landed) {
        return slam != null ? slam.softens(landed) : t - came < 0.3 ? Math.min(landed, 9) : landed;
    }

    /** The view is knocked by what they do, by so many degrees up. */
    private float kick;
    private float kicks;

    void kicks(float up) {
        kicks += up;
    }

    /** How far their view is knocked up just now, in degrees. */
    public float jolts() {
        return kick;
    }

    /** The head of it is in the ground there, from so high up. */
    private void smashes(double yaw, double high) {
        kicks(-7);
        came = t;
        if (smashes(ground.me, yaw, high)) {
            play.learn(Kind.DOWNSTROKE);
        }
    }

    /** The same for whoever leapt with it. False if there is only air under it. */
    boolean smashes(com.example.abyss.art.User by, double yaw, double high) {
        float[] over = {(float) Math.cos(yaw), 0, (float) Math.sin(yaw)};
        // Not through a wall, and not over an edge if there is ground nearer.
        double far = Math.min(Slam.AHEAD, ground.free(by.x(), by.y() + 1, by.z(), over, Slam.AHEAD + 0.3) + 0.1);
        double x = 0;
        double y = 0;
        double z = 0;
        double down = 9;
        for (; far > 0.3 && down > 2.9; far -= 0.4) {
            x = by.x() + over[0] * far;
            y = by.y() + 1.4;
            z = by.z() + over[2] * far;
            down = ground.free(x, y, z, new float[]{0, -1, 0}, 3);
        }
        if (down > 2.9) {
            return false;
        }
        y -= down;
        double r = 0.85 + Math.min(0.75, high * 0.13);
        ground.breaks(by, x, y - 0.3, z, r, new float[]{over[0] * 0.2f, over[2] * 0.2f});
        ground.breaks(by, x + over[0] * 0.15, y - 0.3 - r * 0.75, z + over[2] * 0.15, r * 0.7, new float[]{0, 0});
        cracks(by, x, y, z, r, yaw);
        art.add(new Ripple(ground, x, y, z, r));
        play.heard(Sound.BLAST, x, y, z, 0.95f, 1.15f);
        play.heard(Sound.ROCK_HIT, x, y, z, 1, 0.45f);
        play.startles(x, y, z, 45);
        throwsBack(by, x, y, z, r);
        return true;
    }

    /** The ground is torn open outward from there, away from whoever did it. */
    private void cracks(com.example.abyss.art.User by, double x, double y, double z, double r, double yaw) {
        for (int i = 0; i < 5; i++) {
            double a = yaw + (i - 2) * 0.62 + (com.example.abyss.life.Sculpt.hash(i, (int) (x * 7), (int) (z * 7)) - 0.5) * 0.5;
            double long_ = r * (0.5 + 0.7 * com.example.abyss.life.Sculpt.hash(i, (int) (z * 5), 3));
            for (double on = r * 0.9; on < r + long_; on += 0.22) {
                a += (com.example.abyss.life.Sculpt.hash(i, (int) (on * 9), 5) - 0.5) * 0.5;
                double cx = x + Math.cos(a) * on;
                double cz = z + Math.sin(a) * on;
                double under = ground.free(cx, y + 0.6, cz, new float[]{0, -1, 0}, 1.2);
                if (under < 1.2) {
                    ground.breaks(by, cx, y + 0.6 - under, cz, 0.3 * (1 - 0.6 * (on - r) / long_), new float[]{0, 0});
                }
            }
        }
    }

    private void throwsBack(com.example.abyss.art.User by, double x, double y, double z, double r) {
        for (Being b : ground.near(x, y + 0.3, z, r + 1.1)) {
            if (b.self() != by.self() && !b.dead() && !b.flies() && b.weight() < 4) {
                double dx = b.x() - x;
                double dz = b.z() - z;
                double n = Math.max(0.2, Math.hypot(dx, dz));
                b.flings(dx / n * 3, 2.6, dz / n * 3, 1);
            }
        }
    }

    /** So far down from their chest the head of a hammer gets: to a little below their feet, and not to ground they are high over. */
    private static final double UNDER = 2.4;

    private void comesDown(Swing s) {
        if (t - came < 0.4) {
            return; // it is one blow
        }
        if (craters(ground.me, Math.toRadians(play.blade.yaw()), s.heavy())) {
            came = t;
            kicks(-2);
            play.learn(Kind.DOWNSTROKE);
        }
    }

    /** The head of a Downstroke is in the ground before whoever swung it. False if there is only air. */
    boolean craters(com.example.abyss.art.User by, double yaw, boolean heavy) {
        double at = 1.75; // where its head is
        double x = by.x() + Math.cos(yaw) * at;
        double z = by.z() + Math.sin(yaw) * at;
        double y = by.y() + 1.4;
        double down = ground.free(x, y, z, new float[]{0, -1, 0}, UNDER);
        if (down >= UNDER) {
            return false;
        }
        double r = heavy ? 0.75 : 0.5;
        y -= down;
        ground.breaks(by, x, y - 0.1, z, r, new float[]{(float) Math.cos(yaw) * 0.2f, (float) Math.sin(yaw) * 0.2f});
        play.heard(Sound.BLAST, x, y, z, heavy ? 0.6f : 0.35f, 1.25f);
        play.heard(Sound.ROCK_HIT, x, y, z, 1, 0.5f);
        play.startles(x, y, z, 28);
        throwsBack(by, x, y, z, r);
        return true;
    }

    /** An edge without thickness in somebody else's hand has gone over there, all at once: what stands there is in two, and what hangs on nothing now comes down. */
    void slices(Fan over) {
        Slice.Done d = ground.opens(over);
        if (!d.any()) {
            return;
        }
        rings(d);
        float[] m = over.moves(0);
        float level = Math.max(0.3f, (float) Math.hypot(m[0], m[2]));
        play.powers.slice().loosens(new float[]{m[0] / level * 0.6f + over.f()[0] * 0.3f, m[2] / level * 0.6f + over.f()[2] * 0.3f});
        play.powers.dusts(d.x(), d.y(), d.z(), d.of(), Math.min(12, 2 + d.cubes() / 12), 0.7f);
        play.broke((int) Math.floor(d.x()), (int) Math.floor(d.y()), (int) Math.floor(d.z()));
    }

    /** Something swung was stopped by a wall or the ground, there. */
    void meetsWall(Swing s, double x, double y, double z, float[] ray, float[] moves) {
        if (s.with() == Weapon.PATIENT_HAMMER) {
            keeps(new Kept(null, null, x, y, z, ray.clone(), moves.clone(), s.heavy()));
        }
    }

    // ------------------------------------------------------------------ the sheath

    private void draws() {
        if (!bare) {
            bare = true;
            if (hand() == Kind.FIRST_LIGHT) {
                play.heard(Sound.NOON_OPENS, play.player.x, play.player.y + 1.1, play.player.z, 0.35f, 2);
                play.learn(Kind.FIRST_LIGHT);
            } else {
                play.heard(Sound.CHISEL, play.player.x, play.player.y + 1.1, play.player.z, 0.25f, 2.4f);
            }
        }
    }

    /** Whether First Light burns in their hand. */
    boolean lit() {
        return bare && hand() == Kind.FIRST_LIGHT;
    }

    /** Whether the left button is down, and does what they hold does instead of a blow. */
    boolean presses() {
        return down && theirs;
    }

    /** The key that covers a light puts a blade into its sheath as well, or takes it out. Whether there was one. */
    public boolean covers() {
        if (hand() == Kind.FIRST_LIGHT) {
            if (bare) {
                bare = false;
                play.heard(Sound.HISS, play.player.x, play.player.y + 1.1, play.player.z, 0.2f, 1.8f);
            } else {
                draws();
            }
            return true;
        }
        if (hand() == Kind.BACKBONE) {
            if (whip == null) {
                turns(!lashes());
            }
            return true;
        }
        if (hand() != Kind.THIN_EDGE) {
            return handy.covers();
        }
        if (bare) {
            bare = false;
            play.heard(Sound.CHISEL, play.player.x, play.player.y + 1.1, play.player.z, 0.2f, 1.8f);
            play.say("In its sheath.");
        } else {
            draws();
        }
        return true;
    }

    /** Somebody's blade that nothing stops meets what they hold up, there: that is in two then. Not if it is such a blade itself, which stops it. */
    boolean parted(double x, double y, double z) {
        Item i = play.own.hand;
        if (i == null || Weapon.of(i).through()) {
            return false;
        }
        play.own.hand = null;
        ground.halves(i.times(1), x, y, z, (float) Math.toRadians(play.player.yaw));
        play.heard(Sound.CHISEL, x, y, z, 0.5f, 1.9f);
        play.say(i.kind().label + ": cut in two.");
        play.relay();
        return true;
    }

    /** What they let go of as it lies there then: a bare blade is bare. */
    Item leaves(Item i) {
        return i == null ? null : i.kind() == Kind.THIN_EDGE ? i.keeping(bare ? 1 : 0) : handy.leaves(i);
    }

    // ------------------------------------------------------------------ how it looks

    /** What of theirs is out of their hand and still does as they bid: the harpoon at the other end of its line, the knives round their head. Null if nothing is. */
    Kind afield() {
        return line != null ? Kind.GIVE_AND_TAKE : grapnels.out() ? Kind.GRAPNEL : knives != null && knives.many() > 0 ? Kind.HOUND_KNIVES : null;
    }

    /** What is seen in their hand. */
    public Item seen() {
        Item i = play.own.hand;
        if (i == null) {
            return line != null ? COIL : grapnels.out() ? ROPE : null;
        }
        return switch (i.kind()) {
            case GRAPNEL -> grapnels.twirls() ? ROPE : i;
            case THIN_EDGE -> bare == (i.marks() == 1) ? i : seen(i, bare ? 1 : 0, "");
            case FIRST_LIGHT -> bare ? seen(i, 1, "") : i;
            case SMALL_MOON -> moon == null ? i : seen(i, 1, "");
            case BACKBONE -> whip == null && !(spine && coils.shows()) ? i : seen(i, 1, "");
            case LAST_WORD -> plates > 0.25f ? seen(i, i.marks(), "open") : i;
            case GLUTTON -> seen(i, i.marks(), com.example.abyss.life.Relics.JAWS);
            case GRUDGE -> grudges() == 0 ? i : seen(i, 1 + grudges.size() / 3, "");
            default -> handy.seen(i);
        };
    }

    /** The line of Give and Take, wound round the hand. */
    private static final Item COIL = new Item(Kind.GIVE_AND_TAKE).keeping(1);
    /** What of a grapnel's rope is still in the hand. */
    private static final Item ROPE = new Item(Kind.GRAPNEL).keeping(1);
    private Item shown;

    Item seen(Item i, int marks, String words) {
        if (shown == null || shown.kind() != i.kind() || shown.marks() != marks || !shown.blood().equals(words)) {
            shown = i.keeping(marks).keeping(words);
        }
        return shown;
    }

    /** The hand that holds something was just drawn there, in the world. */
    public void held(double x, double y, double z) {
        hand[0] = x;
        hand[1] = y;
        hand[2] = z;
        handAt = t;
    }

    /** Where that was, if it was only just now. */
    double[] held() {
        return t - handAt < 0.12 ? hand.clone() : null;
    }

    private final double[] rope = new double[3];
    private double ropeAt = -9;

    /** The same of the hand that has the coil of a grapnel's rope. */
    public void roped(double x, double y, double z) {
        rope[0] = x;
        rope[1] = y;
        rope[2] = z;
        ropeAt = t;
    }

    double[] roped() {
        return t - ropeAt < 0.12 ? rope.clone() : null;
    }

    /** Whether they are at something that has to be aimed from far off: seen from outside, the view comes in behind them then. */
    public boolean aims() {
        Swing s = play.blade.swing();
        if (play.aiming.draw() >= 0 || s.pitches()) {
            return true;
        }
        Kind k = hand();
        if (k == null) {
            return points || line != null && line.in() == null && follows() || grapnels.flies();
        }
        return switch (k) {
            case SMALL_MOON, CRESCENT, GIVE_AND_TAKE, FAR_FIST -> s.holds() || s.heavy() && s.coming() || k == Kind.SMALL_MOON && moon != null && moon.away();
            case LAST_WORD -> theirs || plates > 0.3f;
            case GRAPNEL -> grapnels.twirls();
            default -> false;
        };
    }

    /** How full what they hold the button for is, 0 to 1, and where in between something happens as well; null for nothing. */
    float[] ring() {
        Kind k = hand();
        Swing s = play.blade.swing();
        if (points && held > 0.12f) {
            float full = held < COMES ? held / COMES : ((held - COMES) % EACH) / EACH;
            return new float[]{full, held < COMES ? CALLS / COMES : -1};
        }
        if (theirs && k == Kind.LAST_WORD && drawn > 0) {
            return new float[]{drawn, -1};
        }
        if (k == Kind.SMALL_MOON && moon != null && s.holds()) {
            return new float[]{moon.charge(), -1};
        }
        if (k == Kind.PATIENT_HAMMER && !kept.isEmpty() && s.holds()) {
            return new float[]{Math.min(1, held / GATHERS), -1};
        }
        if (grapnels.charge() > 0) {
            return new float[]{grapnels.charge(), -1};
        }
        return handy.ring();
    }

    // ------------------------------------------------------------------ time

    void tick(float dt) {
        t += dt;
        if (push != null && play.powers.slice().waits() && !play.blade.swing().cuts()) {
            lets(); // they were stopped half way
        }
        kick += kicks;
        kicks = 0;
        kick *= (float) Math.exp(-dt * 9);
        if (slam != null) {
            if (!play.blade.swing().leaping()) {
                slam = null; // it is out of their hands
            } else if (!slam.tick(dt)) {
                Slam s = slam;
                slam = null;
                if (!play.blade.swing().leaping() && play.player.submerged <= 0.6f && !play.player.flying) {
                    smashes(s.yaw(), s.high());
                }
            }
        }
        if (!play.player.onGround) {
            fell = Math.max(0, -play.player.vy);
            landed = 0;
        } else if ((landed += dt) > 0.4) {
            fell = 0;
        }
        Item i = play.own.hand;
        if (i != had) {
            if (had == null || i == null || i.kind() != had.kind()) {
                changes(i);
            }
            had = i;
        }
        if (down && (play.isOpen() || play.down())) {
            down = false; // nobody tells of the button while something is open
            stops();
        }
        if (down) {
            held += dt;
        }
        Kind k = hand();
        if (points && knives != null) {
            if (held >= CALLS && held - dt < CALLS) {
                knives.calls();
                play.heard(Sound.CHISEL, play.player.x, play.player.y + 1.4, play.player.z, 0.3f, 1.9f);
            }
            if (held >= COMES && (held - dt < COMES || (int) ((held - COMES) / EACH) != (int) ((held - dt - COMES) / EACH))) {
                knives.comes();
            }
        } else {
            points = false;
        }
        boolean charges = theirs && k == Kind.LAST_WORD && rested();
        if (charges) {
            float was = drawn;
            drawn = Math.min(1, drawn + dt / DRAWS);
            play.player.faceAim(0.3f);
            if ((int) (drawn * 12) != (int) (was * 12) && drawn < 1) {
                play.heard(Sound.GROWS_IN, play.player.x, play.player.y + 1.3, play.player.z, 0.3f + 0.5f * drawn, 0.6f + 1.1f * drawn);
            } else if (drawn >= 1 && was < 1) {
                play.heard(Sound.NOON_OPENS, play.player.x, play.player.y + 1.3, play.player.z, 1, 0.7f);
            }
        } else {
            drawn = Math.max(0, drawn - dt * 1.5f);
        }
        plates += ((drawn > 0.15f || charges || brace.since >= 0 ? 1 : 0) - plates) * Math.min(1, dt * 7);
        if (k == Kind.LAST_WORD) {
            brace.tick(dt, charges, drawn);
            if (brace.speaks()) {
                play.player.faceAim(0.3f);
            }
            if (gathers == null && brace.how > 0) {
                gathers = art.add(new Gathers(ground, ground.me, brace));
            }
        } else {
            brace.stops();
        }
        if (gathers != null && !art.all().contains(gathers)) {
            gathers = null;
        }
        if (k == Kind.PATIENT_HAMMER && !kept.isEmpty() && play.blade.swing().holds() && held >= GATHERS) {
            play.blade.pounds();
        }
        play.blade.swing().aloft(aloft(play.blade.swing().poundsIn()));
        if (play.blade.swing().pounded()) {
            play.blade.swing().slams();
            pounds();
        }
        var p = play.player;
        if (Math.abs(p.x - atX) + Math.abs(p.y - atY) + Math.abs(p.z - atZ) > Grown.ELSEWHERE) {
            handAt = ropeAt = -9; // it was drawn where they were
            art.moved();
        }
        hand[0] += p.x - atX; // it was seen a moment ago, and goes where they go
        hand[1] += p.y - atY;
        hand[2] += p.z - atZ;
        rope[0] += p.x - atX;
        rope[1] += p.y - atY;
        rope[2] += p.z - atZ;
        atX = p.x;
        atY = p.y;
        atZ = p.z;
        moons(dt, k);
        if (knives != null && knives.many() == 0) {
            knives = null;
        }
        art.tick(dt);
        grapnels.tick(dt);
        if (whip != null && !art.all().contains(whip)) {
            whip = null;
        }
        if (line != null && !art.all().contains(line)) {
            line = null;
        }
        if (knives != null && !art.all().contains(knives)) {
            knives = null;
        }
        maw.tick(dt);
        winds(dt);
        handy.tick(dt);
        sinks(dt);
        strains(dt);
    }

    /** What all of them is at, as things stand. */
    private void strains(float dt) {
        var p = play.player;
        if (play.down() || p.rolling()) {
            effort.stops();
            return;
        }
        double yaw = Math.toRadians(p.facing(1));
        Swing s = play.blade.swing();
        s.casts(true);
        if (moon != null) {
            if (moon.charge() > 0 && s.holds()) {
                effort.circles(moon.angle(), moon.fast(), moon.charge());
            }
            if (moon.snapped()) {
                effort.jerks();
                kicks(-2.5f);
            }
            if (moon.comes()) {
                effort.keeps(Does.REACHES);
                comes = true;
            } else if (comes) {
                comes = false;
                if (!moon.away()) {
                    effort.begins(Does.CAUGHT);
                }
            }
        }
        if (line != null) {
            double[] w = line.way();
            boolean yanked = line.reels() * line.mine() > 2.5;
            if (line.reels() > 0) {
                effort.hauls(w[0], w[1], w[2], line.reels() * (1 - line.mine()) * dt, yanked, !p.onGround);
                if (yanked && p.onGround && (scraped += line.reels() * line.mine() * dt) > 0.35) {
                    scraped = 0;
                    play.powers.dusts(p.x + w[0] * 0.4, p.y + 0.1, p.z + w[2] * 0.4, under(), 3, 0.9f);
                }
            } else if (line.comesBack()) {
                effort.keeps(Does.REACHES);
            }
        }
        grapnels.strains(effort, dt);
        if (flying != null) {
            if (!art.all().contains(flying)) {
                flying = null;
            } else if (flying.comes()) {
                effort.keeps(Does.REACHES);
            }
        }
        if (knives != null && knives.homing()) {
            effort.keeps(Does.REACHES);
        }
        effort.shakes(hand() != Kind.PATIENT_HAMMER || kept.isEmpty() ? 0 : Math.min(1, (0.1f + 0.1f * kept.size()) * (s.holds() ? 1 + Math.min(1, held / GATHERS) : 1)));
        effort.along(yaw);
        effort.follows(yaw, dt);
        effort.tick(dt);
    }

    /** The moon was all but back. */
    private boolean comes;

    /** What they stand on, for the dust of it. */
    VoxelType under() {
        var p = play.player;
        int id = play.world.getBlock((int) Math.floor(p.x), (int) Math.floor(p.y - 0.1), (int) Math.floor(p.z));
        return id > 0 && VoxelType.isSolid(id) && id != VoxelType.FINE.id() ? VoxelType.byId(id) : VoxelType.STONE;
    }

    /** Whether they are falling, and won't be down on the ground in that time, in seconds. */
    private boolean aloft(float in) {
        var p = play.player;
        if (p.onGround || p.flying || p.submerged > 0.6f) {
            return false;
        }
        double falls = Math.max(0, -p.vy) * in + 0.3;
        return ground.free(p.x, p.y + 0.5, p.z, new float[]{0, -1, 0}, falls + 0.5) >= falls + 0.5;
    }

    /** The Patient Hammer is on the ground: a ring goes out from it, and all it has kept lands. */
    private void pounds() {
        double yaw = Math.toRadians(play.blade.yaw());
        double x = play.player.x + Math.cos(yaw) * 1.5;
        double z = play.player.z + Math.sin(yaw) * 1.5;
        double y = play.player.y + 1.4;
        double down = ground.free(x, y, z, new float[]{0, -1, 0}, UNDER);
        int many = kept.size();
        if (down < UNDER) {
            y -= down;
            ground.breaks(ground.me, x, y - 0.1, z, 0.35 + 0.05 * many, new float[]{(float) Math.cos(yaw) * 0.2f, (float) Math.sin(yaw) * 0.2f});
            art.add(new Ripple(ground, x, y, z, 0.4 + 0.07 * many));
            play.heard(Sound.ROCK_HIT, x, y, z, 1, 0.5f);
        }
        kicks(-3 - 0.4f * many);
        gathers();
    }

    /** A moon hangs there for as long as somebody holds its haft. */
    private void moons(float dt, Kind k) {
        if (k == Kind.SMALL_MOON && moon == null && !play.down()) {
            moon = art.add(new Moon(ground, ground.me));
        } else if (moon != null && (k != Kind.SMALL_MOON || !art.all().contains(moon) && t > 1)) {
            moon.letGo();
            moon = null;
        }
        if (moon != null && play.blade.swing().holds() && !play.blade.swing().pitches()) {
            moon.circles(dt);
            play.blade.swing().whirls((float) (Math.toRadians(play.player.yaw) - moon.angle()));
        } else {
            play.blade.swing().whirls(Float.NaN);
        }
    }

    /** They are dead: what was out of their hand lies where it fell, and nothing is drawn out or kept any more. */
    void dies() {
        art.falls();
        knives = null;
        line = null;
        effort.stops();
        flying = null;
        kept.clear();
        grudges.clear();
        down = theirs = points = false;
        held = drawn = 0;
        play.grown.rests();
    }

    /** They have something else in their hand. */
    private void changes(Item to) {
        bare = to != null && to.kind() == Kind.THIN_EDGE && to.marks() == 1; // picked up as it lay
        drawn = 0;
        if (to != null && line != null && to.kind() == Kind.GIVE_AND_TAKE) {
            line = null; // it is back
        }
        handy.changes(to);
    }

    /** What is out there and theirs, for keeping: it is in their hands or before their feet the next time. */
    List<Item> out() {
        List<Item> all = new java.util.ArrayList<>();
        for (var g : art.all()) {
            all.addAll(g.out());
        }
        return all;
    }

    /** What the hammer has kept, and where: small lights on whatever it is. */
    public void marks(com.example.abyss.life.Stage stage, double cx, double cy, double cz) {
        if (kept.isEmpty()) {
            return;
        }
        MARK.begin(stage);
        for (Kept k : kept) {
            double[] at = at(k);
            if (at != null) {
                for (int i = 0; i < 5; i++) {
                    double a = i * 1.2566 + t;
                    double r = i == 0 ? 0 : 0.05;
                    MARK.dot(at[0] - k.ray[0] * 0.05 + Math.cos(a) * r - cx, at[1] - k.ray[1] * 0.05 + Math.sin(a) * r - cy, at[2] - k.ray[2] * 0.05 - cz, i == 0 ? 0.035f : 0.018f);
                }
            }
        }
        MARK.end();
    }

    private static final com.example.abyss.art.Dots MARK = new com.example.abyss.art.Dots(0xffc26a, 1);

    /** A Thin Edge that lies bare goes down through whatever it lies on, and leaves a slit; only the core holds it. */
    private void sinks(float dt) {
        List<Loose> all = play.lying.all();
        for (int k = 0; k < all.size(); k++) {
            Loose l = all.get(k);
            if (l.item.kind() != Kind.THIN_EDGE || l.item.marks() != 1 || !l.sticks && !l.rests()) {
                continue;
            }
            if (Math.abs(l.x - play.player.x) > 120 || Math.abs(l.z - play.player.z) > 120) {
                continue;
            }
            int x = (int) Math.floor(l.x);
            int z = (int) Math.floor(l.z);
            double to = l.y - SINKS * dt;
            int under = play.world.getBlock(x, (int) Math.floor(to), z);
            if (under == com.example.abyss.world.World.UNLOADED || under == VoxelType.CORE.id()) {
                continue;
            }
            if (!l.sticks) {
                l.stick(l.yaw, (float) Math.PI / 2); // its point down
            }
            if (Math.floor(to * 4) != Math.floor(l.y * 4)) {
                double c = Math.cos(l.yaw);
                double s = Math.sin(l.yaw);
                float[] ahead = {0, -1, 0};
                Slice.Done d = play.powers.slice().fan(l.x, l.y + 0.3, l.z, ahead, new float[]{(float) c, 0, (float) s}, -0.35, 0.35, 0, 0.6, new float[]{0, 0});
                if (d.any()) {
                    play.powers.dusts(l.x, l.y, l.z, d.of(), 1, 0.3f);
                }
            }
            l.prevY = l.y;
            l.y = to;
        }
    }
}
