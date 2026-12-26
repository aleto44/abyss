package com.example.abyss.life;

import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Soul.Mode;

/**
 * Somebody who isn't of the island's timetable at all: a delver met below. How they are hurt, fight, give up and die is the same as for everybody ({@link Folk}); where
 * they go and what they want is up to a {@link Mind} of their own, whenever they aren't in the middle of any of that.
 */
public final class Stranger {

    /** What decides for them. */
    public interface Mind {
        /** A tick in which nobody has them fighting, running or on the ground. */
        void goes(float dt);

        /** Somebody hurt them: a visitor, or null for whatever else. */
        void struck(Visitor by, boolean dead);

        /** They have had enough of a fight: whether they get away from it, sooner than put their hands up. */
        default boolean slips(Visitor from) {
            return false;
        }

        /** A blow of theirs has come to where it was meant for, whether anybody was still there or not. */
        void swung(Swing s);

        /** How what they have in their hand looks there just now: out of its sheath, or only the haft of what circles them. Null for nothing in it. */
        com.example.abyss.item.Item seen(Kind held);
    }

    /** How somebody looks: takes some milliseconds to make, on any thread. */
    public static final class Made {
        private final Look look;
        private final Figure figure;
        /** What they are, as whoever looks at them is told. */
        private final String role;

        private Made(Look look) {
            this(look, "delver");
        }

        private Made(Look look, String role) {
            this.look = look;
            this.role = role;
            figure = look.finish();
        }
    }

    /** One of those who live in the shelters below ({@link Looks#below}), and what they are there. */
    public static Made keeper(String who, String role) {
        return new Made(Looks.below(who), role);
    }

    public static Made make(int dice, int rank) {
        return new Made(Looks.delver(dice, rank));
    }

    /** Somebody with just this grown into them, and this on their hooks. */
    public static Made make(int dice, int rank, java.util.Map<Kind, Float> grown, java.util.List<com.example.abyss.item.Item> hooks) {
        Look l = Looks.delver(dice, rank, grown);
        l.hooks.clear();
        l.hooks.addAll(hooks);
        return new Made(l);
    }

    /** The same, with things of their own on their hooks. */
    public static Made make(int dice, int rank, java.util.function.Function<java.util.function.ToDoubleFunction<Kind>, java.util.List<com.example.abyss.item.Item>> hangs) {
        Look l = Looks.delver(dice, rank);
        java.util.List<com.example.abyss.item.Item> has = hangs.apply(k -> l.outfit.grown(k));
        l.hooks.clear();
        l.hooks.addAll(has);
        return new Made(l);
    }

    private final Folk folk;
    final Person p;

    Stranger(Folk folk, String id, Made made, double x, double y, double z, double yaw, Mind mind) {
        this.folk = folk;
        p = new Person(made.role, made.look, made.figure, made.figure.colours(), (t, out) -> { }, false);
        p.id = id;
        p.moves();
        p.mind = mind;
        p.lamp = false;
        p.soul = new Soul();
        p.soul.mode = Mode.WORK;
        p.soul.until = Double.MAX_VALUE;
        p.soul.put(x, y, z, yaw);
        p.x = x;
        p.y = y;
        p.z = z;
        p.yaw = yaw;
    }

    /** Moves them there in this tick: for those who are only seen from far off. */
    public void goesTo(double x, double y, double z, double yaw) {
        Soul s = p.soul;
        boolean jump = Math.abs(x - s.x) + Math.abs(y - s.y) + Math.abs(z - s.z) > 4;
        s.wasX = jump ? x : s.x;
        s.wasY = jump ? y : s.y;
        s.wasZ = jump ? z : s.z;
        s.wasYaw = s.yaw;
        s.x = x;
        s.y = y;
        s.z = z;
        s.yaw += Math.IEEEremainder(yaw - s.yaw, 2 * Math.PI) * 0.1;
    }

    public Person person() {
        return p;
    }

    /** What has grown into them, and how far: 0 for not at all. */
    public float grown(Kind k) {
        return p.look.outfit == null ? 0 : p.look.outfit.grown(k);
    }

    public Bag bag() {
        return folk.pockets(p);
    }

    /** What they have is what they had when somebody last saw them. */
    public void bag(Bag b) {
        p.pockets = b;
    }

    /** Whether they are saying something just now. */
    public boolean speaks() {
        return p.speaks > folk.age();
    }

    /** How fast somebody still gets on, of how fast they would. */
    public double lame() {
        return Folk.lame(p);
    }

    /** Whether their mind has them, and not a fight, a blow or the ground. */
    public boolean free() {
        return p.soul.mode == Mode.WORK && p.soul.floored <= 0 && p.soul.reels <= 0 && !p.soul.flung;
    }

    public boolean fights() {
        return p.soul.mode == Mode.FIGHT;
    }

    /** Whether they run from somebody, or cower. */
    public boolean flees() {
        return p.soul.mode == Mode.FLEE || p.soul.mode == Mode.HIDE;
    }

    /** They go for somebody. */
    public void fights(Visitor v, Kind with) {
        p.soul.led = false;
        p.soul.weapon = with;
        folk.fights(p, v);
    }

    /** Whom they are at, or were last. */
    public Visitor at() {
        return p.soul.at;
    }

    /** How far off they stay while they fight: as far as what they have reaches. 0 for as near as an arm. */
    public void keeps(double off) {
        p.soul.keeps = off;
    }

    /** The arm goes, and whatever leaves it leaves it: it hits nobody by itself. False if it is still busy with something else. */
    public boolean throwsArm(Kind with, boolean heavy) {
        Soul s = p.soul;
        if (s.stance.swing == null) {
            s.stance.swing = new Swing();
        }
        if (!s.stance.swing.ready() || s.stance.swing.wards() || s.reels > 0 || s.floored > 0) {
            return false;
        }
        s.stance.swing.with(Weapon.of(with), false);
        s.stance.swing.strike(null, heavy);
        s.landed = true;
        s.strikes = Math.max(s.strikes, folk.t + 0.9);
        return true;
    }

    /** What they hold goes back over their shoulder, and stays there for all to see until they {@link #leaps leap} or {@link #letsGo let it go}. False if their arm is busy. */
    public boolean holdsBack(Kind with) {
        Soul s = p.soul;
        if (s.stance.swing == null) {
            s.stance.swing = new Swing();
        }
        Swing swing = s.stance.swing;
        if (!swing.ready() || swing.wards() || s.reels > 0 || s.floored > 0) {
            return false;
        }
        swing.with(Weapon.of(with), false);
        swing.draw();
        swing.hold();
        s.landed = true;
        return true;
    }

    /** They bring it down from where they stand after all. */
    public void letsGo() {
        p.soul.landed = false;
        p.soul.stance.swing.let(new float[]{0, -1});
    }

    /** Off the ground they go with it: where their body is, is said by whoever has them leap ({@link #led}), until they {@link #lands}. */
    public Swing leaps() {
        p.soul.leaps = true;
        p.soul.landed = true;
        p.soul.way = null;
        p.soul.stance.swing.leaps();
        return p.soul.stance.swing;
    }

    /** Whether they have both feet under them and both hands for what they are at. */
    public boolean able() {
        return p.soul.floored <= 0 && p.soul.reels <= 0 && !p.soul.flung && !p.disarmed() && !p.lamed();
    }

    /** Whether nothing has them off their feet or reeling. */
    public boolean steady() {
        return p.soul.floored <= 0 && p.soul.reels <= 0 && !p.soul.flung;
    }

    /** For a moment their legs are quicker than a fight: where they are is said by whoever has them leap ({@link #led}), until they {@link #lands}. */
    public void quick() {
        p.soul.leaps = true;
        p.soul.way = null;
    }

    /** Whether their arm is in the middle of a blow, or holds something up. */
    public boolean swings() {
        Swing w = p.soul.stance.swing;
        return w != null && (!w.ready() || w.wards());
    }

    /** What they hold just now, without it being shown to anybody: in the middle of a fight. */
    public void holds(Kind k) {
        p.soul.weapon = k;
    }

    /** They get better by themselves, by so much of what they can take. */
    public void mends(float by) {
        if (!p.dead()) {
            p.health = Math.min(p.tough(), p.health + by * p.tough());
        }
    }

    /** Somebody comes upon them who was hurt before. */
    public void hurt(float left) {
        p.health = p.tough() * left;
    }

    /** They have lain here for a while. */
    public void lies() {
        Soul s = p.soul;
        s.go(Mode.DEAD, folk.t, 1e9);
        s.stance.fallen = 1;
        s.stance.limp = true;
        s.falls = folk.t - 9;
        p.died = folk.age();
    }

    /** Their hands go up. */
    public void yields(Visitor v) {
        p.soul.led = false;
        folk.givesUp(p, v);
    }

    public void runs(Visitor v) {
        p.soul.led = false;
        folk.runs(p, v);
    }

    /** That is enough: they are their own again. */
    public void stops() {
        if (p.soul.mode != Mode.DEAD && p.soul.mode != Mode.OUT) {
            folk.free(p);
        }
    }

    /** What they have in their hand, held so that everybody sees it; null for nothing. */
    public void draws(Kind k) {
        p.soul.weapon = k;
        p.drawn = k != null;
    }

    /** Whether their lamp is open. */
    public void lamp(boolean open) {
        p.lamp = open;
    }

    public void says(String what) {
        folk.calls(p, what);
        folk.speaks(p, Math.min(5, 1 + what.length() * 0.05f));
    }

    public boolean sees(Visitor v) {
        return folk.sees(p, v);
    }

    /** Turns to somewhere, as fast as somebody does who isn't in a hurry. */
    public void faces(double x, double z, float dt) {
        p.soul.turn(Math.atan2(z - p.soul.z, x - p.soul.x), dt * 5);
    }

    /** They stand there and do something with their hands, or nothing. */
    public enum Pose {STANDS, WAVES, TALKS, CROUCHES, LOOKS_OUT, THREATENS, LISTENS, STIRS, SWEEPS, MENDS, WRITES, LEANS, HAMMERS, SCRAPES, READS, SITS, SITS_TALKING, SLEEPS}

    public void stands(Pose how) {
        Stance s = p.soul.stance;
        s.doing = switch (how) {
            case WAVES -> Actor.Doing.WAVE;
            case TALKS -> Actor.Doing.TALK;
            case LOOKS_OUT -> Actor.Doing.LOOK_OUT;
            case THREATENS -> Actor.Doing.HOLDS_UP;
            case LISTENS -> Actor.Doing.LISTEN;
            case STIRS -> Actor.Doing.STIR;
            case SWEEPS -> Actor.Doing.SWEEP;
            case MENDS -> Actor.Doing.MEND;
            case WRITES -> Actor.Doing.WRITE;
            case LEANS -> Actor.Doing.LEAN;
            case HAMMERS -> Actor.Doing.HAMMER;
            case SCRAPES -> Actor.Doing.SCRUB;
            case READS -> Actor.Doing.READ;
            case SITS, SITS_TALKING -> Actor.Doing.SIT;
            case SLEEPS -> Actor.Doing.SLEEP;
            default -> null;
        };
        s.laid = how == Pose.SLEEPS ? Math.min(1, s.laid + 0.03f) : Math.max(0, s.laid - 0.03f);
        p.soul.sleeps = how == Pose.SLEEPS;
        s.low = how == Pose.CROUCHES ? Math.min(1, s.low + 0.06f) : Math.max(0, s.low - 0.06f);
    }

    /** They are on something there, on a bench or in a bed, that nobody has to look for ground under; until they go anywhere else. */
    public void settles(double x, double y, double z, double yaw) {
        Soul s = p.soul;
        s.led = true;
        s.x = x;
        s.y = y;
        s.z = z;
        s.turn(yaw, 0.12);
        s.stance.way = Stance.Way.FOOT;
    }

    /** They are nowhere near anybody's eyes, and are just there. */
    public void puts(double x, double y, double z, double yaw) {
        p.soul.put(x, y, z, yaw);
        p.soul.yaw = p.soul.wasYaw = yaw;
        p.x = x;
        p.y = y;
        p.z = z;
        p.yaw = yaw;
    }

    /** They have something in their arms or their hand that goes with what they do; null for nothing. */
    public void carries(Kind k) {
        p.soul.carried = k == null ? null : Things.held(k);
    }

    /** A step along the ground with their face to where it was, away from somewhere or to one side. False if there is no ground. */
    public boolean steps(double ux, double uz, double speed, float dt) {
        double x = p.soul.x + ux * speed * dt;
        double z = p.soul.z + uz * speed * dt;
        double y = folk.foot(x, p.soul.y, z);
        if (Double.isNaN(y) || Double.isNaN(folk.foot(x + ux * 0.5, y, z + uz * 0.5))) {
            return false;
        }
        p.soul.x = x;
        p.soul.z = z;
        p.soul.y += Math.clamp(y - p.soul.y, -dt * 9, dt * 7);
        return true;
    }

    /** Their body went a tick by itself, as a player's does: they are where it is, and hold themselves as it does. */
    public void led(Player b) {
        Soul s = p.soul;
        s.led = true;
        s.x = b.x;
        s.y = b.y;
        s.z = b.z;
        s.turn(Math.toRadians(b.facing(1)), 0.2);
        Gifts g = b.gifts;
        s.stance.way = switch (g.way) {
            case CLIMB -> Stance.Way.CLIMB;
            case OVER -> Stance.Way.OVER;
            case CLING -> g.wallX == 0 && g.wallZ == 0 ? Stance.Way.HANG : Stance.Way.CLING;
            case GLIDE -> Stance.Way.GLIDE;
            case HANG, HELD, SWING -> Stance.Way.HANG;
            case FLOAT, STREAM -> Stance.Way.FLY;
            case FOOT -> b.submerged > 0.45f ? Stance.Way.SWIM : b.onGround || Math.abs(b.vy) < 3 ? Stance.Way.FOOT : Stance.Way.AIR;
        };
        s.stance.nose = b.nose();
        s.stance.depth = (float) (b.submerged * Player.HEIGHT);
        if (b.landed > Folk.SPLATS && !p.dead()) {
            folk.splats(p, b.landed);
        }
        s.stance.leaps = b.leapt();
        s.stance.climbs(b, b.x, b.y, b.z);
    }

    /** Their body is their own again, on the ground. */
    public void lands() {
        p.soul.led = p.soul.leaps = false;
        p.soul.high = Double.NaN;
    }

    /** Whether they have given up to somebody once, whatever came after. */
    public boolean beaten() {
        return p.tired(folk.age());
    }
}
