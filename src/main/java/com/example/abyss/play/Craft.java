package com.example.abyss.play;

import com.example.abyss.art.Being;
import com.example.abyss.art.Bolt;
import com.example.abyss.art.Crescent;
import com.example.abyss.art.Fan;
import com.example.abyss.art.FarBlow;
import com.example.abyss.art.Field;
import com.example.abyss.art.Gale;
import com.example.abyss.art.HangingCut;
import com.example.abyss.art.Honey;
import com.example.abyss.art.Knives;
import com.example.abyss.art.Line;
import com.example.abyss.art.Moon;
import com.example.abyss.art.Rain;
import com.example.abyss.art.User;
import com.example.abyss.art.Whip;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Footing;
import com.example.abyss.life.Person;
import com.example.abyss.life.Stranger;
import com.example.abyss.life.Visitor;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;

import java.util.List;
import java.util.Set;

/**
 * How one of the other delvers fights with what they have found and with what has grown into them. Each thing does for them what it does for the player ({@code art/}); here
 * is only when they reach for it: for what is far off something that flies, for somebody with a drop behind them the wind, and thorns behind them when they run. All of it
 * is seen coming: the arm goes back first, and they aim at where somebody was a moment ago.
 */
final class Craft {

    /** From the arm going back to whatever leaves it, in seconds: longer than their blows take, so that there is time to be somewhere else. */
    private static final float WINDS = 0.42f;
    /** How long a thing takes to be of use again that has to fill first: a bottle its wind, a vein its charge. */
    private static final double FILLS = 45;
    private static final double CHARGES = 16;
    /** How long mist stays round them. */
    private static final double MISTS = 7;

    private final Play play;
    private final int rank;
    private final Stranger self;
    private final Ground ground;
    private final Aims me = new Aims();
    private double t;
    /** What has grown into them and they have made use of in a fight, for checks. */
    final java.util.Set<Kind> used = java.util.EnumSet.noneOf(Kind.class);

    /** Where they aim: after somebody, a little late. */
    private double aimX;
    private double aimY;
    private double aimZ;
    private Visitor at;

    /** What leaves the arm in a moment, and when. */
    private Runnable gives;
    private double givesAt;
    /** What they fight with when they don't have something else in their hand for a moment, and when they have it back. */
    private Kind arm;
    private double backAt = -1;

    /** What they threw and mean to have again; until they look for it; and how long their hand has been empty. */
    private Kind gone;
    private float looks;
    private Crescent crescent;
    private float empty;

    /** Where they have stood for how long already in the middle of it, and until when they go nearer because of that. */
    private double standX;
    private double standZ;
    private double stands;
    private double nears;

    private double rests;
    private double winds;
    private double charge = CHARGES;
    private double rams;
    private double ramming;
    private float[] ram;
    private boolean rammed;
    private boolean holed;
    private double stings;
    private double hangs;
    private double thorns;
    private double mist = -99;
    private double honeyed;
    private Knives knives;
    private Moon moon;
    private double moons;
    private Line line;
    private double lined;
    private Whip whip;
    private Honey honey;
    private Rain rain;

    Craft(Play play, Stranger self, int rank) {
        this.play = play;
        this.self = self;
        this.rank = rank;
        ground = play.arts.ground;
    }

    /** Themselves, with their eyes on whoever they are at. */
    private final class Aims implements User {

        private User body() {
            return ground.user(self.person());
        }

        @Override
        public Object self() {
            return self.person();
        }

        @Override
        public double x() {
            return self.person().x();
        }

        @Override
        public double y() {
            return self.person().y();
        }

        @Override
        public double z() {
            return self.person().z();
        }

        @Override
        public double eyes() {
            return self.person().tall() * 0.92 - 0.15;
        }

        @Override
        public double yaw() {
            return at == null ? self.person().yaw() : Math.atan2(aimZ - z(), aimX - x());
        }

        @Override
        public double pitch() {
            return at == null ? 0 : Math.atan2(aimY - y() - eyes(), Math.max(0.3, Math.hypot(aimX - x(), aimZ - z())));
        }

        @Override
        public double[] hand() {
            return body().hand();
        }

        @Override
        public boolean there() {
            return body().there();
        }

        @Override
        public void pushed(double vx, double vy, double vz) {
            body().pushed(vx, vy, vz);
        }

        @Override
        public void drawn(double vx, double vy, double vz) {
            body().drawn(vx, vy, vz);
        }

        @Override
        public double weight() {
            return body().weight();
        }

        @Override
        public boolean gets(Item i) {
            Person p = self.person();
            if (!there()) {
                return false;
            }
            List<Item> hooks = p.hooks();
            for (int k = 0; k < hooks.size(); k++) {
                if (hooks.get(k).kind() == i.kind()) {
                    hooks.set(k, hooks.get(k).times(hooks.get(k).count() + i.count()));
                    return true;
                }
            }
            hooks.add(i);
            if (i.kind() == arm && self.fights() && self.able() && gives == null) {
                self.holds(arm);
            }
            return true;
        }
    }

    // ------------------------------------------------------------------ what they have

    boolean has(Kind k) {
        return self.person().hooks().stream().anyMatch(i -> i.kind() == k);
    }

    /** One of a kind comes off its hook. Null if there is none. */
    Item takes(Kind k) {
        List<Item> hooks = self.person().hooks();
        for (int i = 0; i < hooks.size(); i++) {
            Item is = hooks.get(i);
            if (is.kind() == k) {
                if (is.count() > 1) {
                    hooks.set(i, is.times(is.count() - 1));
                } else {
                    hooks.remove(i);
                }
                return is.times(1);
            }
        }
        return null;
    }

    /** What of theirs lies about there because it didn't come back, or null. */
    Loose misses() {
        if (gone == null || has(gone)) {
            gone = null;
            return null;
        }
        for (Loose l : play.lying.all()) {
            if (l.item.kind() == gone && Math.hypot(l.x - me.x(), l.z - me.z()) < 18 && Math.abs(l.y - me.y()) < 8) {
                return l;
            }
        }
        return null;
    }

    /** They pick it up, if they stand by it. */
    private void finds() {
        Loose l = misses();
        if (l != null && (l.onGround || l.rests()) && Math.hypot(l.x - me.x(), l.z - me.z()) < 1.4 && Math.abs(l.y - me.y()) < 1.6 && self.able()) {
            play.lying.take(l);
            me.gets(l.item);
            sounds(Sound.DIG_LEAVES, 0.4f, 1.3f);
        }
    }

    /** What they fight with: the best of what hangs on them; a bone blade if that has grown into their arm; or their fists. */
    Kind arms() {
        Kind best = null;
        for (Item i : self.person().hooks()) {
            Kind k = i.kind();
            boolean fights = switch (k) {
                case KNIFE, STAFF, HAMMER, AXE, SPEAR, CLEAVER, SWORD, JOINT_PICK, BACKBONE, CRESCENT, GIVE_AND_TAKE, STANDING_CUT, DOWNSTROKE, GLUTTON, SMALL_MOON, FIRST_LIGHT, THIN_EDGE -> true;
                default -> false;
            };
            if (fights && (best == null || com.example.abyss.item.Numbers.harm(k) > com.example.abyss.item.Numbers.harm(best))) {
                best = k;
            }
        }
        return best != null ? best : self.grown(Kind.MANTIS_ARMS) > 0.3f ? Kind.MANTIS_ARMS : null;
    }

    /** Themselves, for what comes out of their hands. */
    User self() {
        return me;
    }

    /** Whether they are in the middle of something that wants both feet where they are. */
    boolean busy() {
        return gives != null || held > 0 || slam != null || ramming > 0;
    }

    /** Whether what they fight with has to be brought up to somebody. */
    boolean near() {
        return keeps() == 0;
    }

    /** Whether nobody can make them out: mist stands round them. */
    boolean hidden() {
        return t - mist < MISTS;
    }

    // ------------------------------------------------------------------ in a fight

    /** They are at somebody. {@code sees} is whether nothing is between them. */
    void fights(Visitor v, boolean sees, float dt) {
        if (at != v) {
            at = v;
            aimX = v.x();
            aimY = v.y() + v.height() * 0.6;
            aimZ = v.z();
        }
        Person p = self.person();
        // Their eyes are as good as their years down here: the aim comes after whoever moves.
        double k = Math.min(1, dt * (4.5 + 1.8 * rank));
        aimX += (v.x() - aimX) * k;
        aimY += (v.y() + v.height() * 0.6 - aimY) * k;
        aimZ += (v.z() - aimZ) * k;
        if (arm == null || backAt < 0 && p.weapon() != null && p.weapon() != arm) {
            arm = p.weapon() == null ? arms() : p.weapon();
        }
        double d = Math.hypot(v.x() - p.x(), v.z() - p.z());
        double up = Math.abs(v.y() - p.y());
        // Where there is no room to go round, or what they have catches on the rock, they come nearer after a moment.
        double gone = Math.hypot(p.x() - standX, p.z() - standZ);
        if (gone > 0.4) {
            standX = p.x();
            standZ = p.z();
            stands = 0;
        } else {
            stands += dt;
        }
        if (stands > 1.4) {
            stands = 0;
            nears = t + 3;
        }
        self.keeps(t < nears ? 0 : keeps());
        carries(v, d, dt);
        if (!sees || gives != null || held > 0 || slam != null || !self.able()) {
            return;
        }
        if (stings(v, d) || t < rests) {
            return;
        }
        if (holdsBack(v, d, up)) {
            rests = t + 3.6 - 0.2 * rank + Math.random() * 1.6;
        } else if (blows(v, d) || shocks(v, d, up) || rams(v, d, up) || flings(v, d, up)) {
            rests = t + 1.5 - 0.15 * rank + Math.random() * 0.8;
        }
    }

    /** Whatever they are at: what has left their hand goes on, and things take their time. */
    void tick(float dt) {
        t += dt;
        charge = Math.min(CHARGES, charge + dt);
        if (gives != null && t >= givesAt) {
            Runnable g = gives;
            gives = null;
            if (self.able()) {
                g.run();
            }
        }
        if (backAt > 0 && t > backAt) {
            backAt = -1;
            if (self.fights() && self.person().weapon() != arm) {
                self.holds(has(arm) ? arm : arms());
            }
        } else if (self.fights() && gives == null && backAt < 0 && self.able() && !out()) {
            Kind in = self.person().weapon();
            empty = in == null || !has(in) ? empty + dt : 0;
            if (empty > 0.8f && arms() != in) {
                empty = 0;
                self.holds(arms()); // that isn't coming back so soon
            }
        }
        if (gone != null && (looks -= dt) < 0) {
            looks = 0.2f;
            finds();
        }
        if (rain != null && t - mist > MISTS) {
            rain.stops();
            rain = null;
        }
        if (honey != null && t > honeyed) {
            honey.up(false);
            play.arts.art.slows(honey, false);
            honey = null;
        }
        if (ramming > 0) {
            rushes(dt);
        }
        leaps(dt);
        if (self.grown(Kind.HEARTWOOD) > 0) {
            self.mends(0.002f * self.grown(Kind.HEARTWOOD) * dt);
        }
    }

    /** It is over, or they are out of it: what flies about them comes back. */
    void rests() {
        at = null;
        arm = null;
        gives = null;
        backAt = -1;
        ramming = 0;
        if (moon != null) {
            moon.letGo();
            moon = null;
        }
        if (line != null) {
            line.comes();
            line = null;
        }
        if (knives != null) {
            knives.calls();
            if (!knives.homing()) {
                knives.comes();
            }
            if (!play.arts.art.all().contains(knives)) {
                knives = null;
            }
        }
    }

    @Override
    public String toString() {
        return "holds " + self.person().weapon() + (moon == null ? "" : ", moon " + (moon.away() ? "away " : "") + moon.charge()) + (out() ? ", thrown" : "") + ", rests " + (rests - t) + (self.able() ? "" : ", not able");
    }

    /** Nobody is there to see to it any more. */
    void ends() {
        rests();
        if (honey != null) {
            honey.up(false);
            play.arts.art.slows(honey, false);
        }
        if (rain != null) {
            rain.stops();
        }
        if (knives != null && self.person().hooks().stream().noneMatch(i -> i.kind() == Kind.HOUND_KNIVES) && !self.person().dead()) {
            self.person().hooks().add(new Item(Kind.HOUND_KNIVES, Math.max(1, rank), ""));
            play.arts.art.all().remove(knives);
        }
    }

    /** Whether what they fight with is on its way, and will be back. */
    private boolean out() {
        return crescent != null && play.arts.art.all().contains(crescent) || line != null;
    }

    /** How far off they would like to be, for what they have. */
    private double keeps() {
        if (at == null || at.beast() && at.might() > 30 && !has(Kind.FAR_FIST)) {
            return 0;
        }
        Kind w = out() ? arm : self.person().weapon();
        return has(Kind.FAR_FIST) ? 6.5 : w == Kind.SMALL_MOON ? 4.5 : w == Kind.CRESCENT ? 6 : w == Kind.BACKBONE ? 4.2 : w == null && arm == Kind.CRESCENT ? 5.5 : 0;
    }

    /** The arm goes back with something in it, and in a moment it goes. */
    private boolean winds(Kind with, boolean heavy, Runnable what) {
        if (!self.throwsArm(with, heavy)) {
            return false;
        }
        if (self.person().weapon() != with) {
            self.holds(with);
            backAt = t + WINDS + 0.35;
        }
        gives = what;
        givesAt = t + WINDS;
        return true;
    }

    /** How what they hold looks in their hand: a blade is out of its sheath, and what has left its haft isn't on it as well. */
    Item seen(Kind held) {
        if (held == null) {
            return line == null ? null : new Item(Kind.GIVE_AND_TAKE).keeping(1);
        }
        Item i = new Item(held);
        return switch (held) {
            case THIN_EDGE, FIRST_LIGHT -> i.keeping(1);
            case SMALL_MOON -> moon == null ? i : i.keeping(1);
            case BACKBONE -> whip == null || !play.arts.art.all().contains(whip) ? i : i.keeping(1);
            default -> i;
        };
    }

    // ------------------------------------------------------------------ a leap with The Downstroke

    /** How long they hold it back first, in seconds: that is when to get out from under it. */
    private static final double HELD = 0.5;
    /** Their own body while they are in the air, and how it goes. */
    private com.example.abyss.entity.Player body;
    private final com.example.abyss.entity.PlayerInput nothing = new com.example.abyss.entity.PlayerInput();
    private Slam slam;
    private double held = -1;
    private final Set<Object> met = new java.util.HashSet<>();

    /** They hold it back to leap with it, if there is ground all the way there and nothing over their head. */
    private boolean holdsBack(Visitor v, double d, double up) {
        if (self.person().weapon() != Kind.DOWNSTROKE || d < 1.2 || d > 5.8 || up > 1.2 || self.lame() < 0.8 || !leapable(v) || !self.holdsBack(Kind.DOWNSTROKE)) {
            return false;
        }
        held = t + HELD;
        return true;
    }

    private boolean leapable(Visitor v) {
        return ground.free(me.x(), me.y() + 1, me.z(), new float[]{0, 1, 0}, 4) >= 3.9 && !ends(me.x(), me.y(), me.z(), v.x() - me.x(), v.z() - me.z(), 4.5);
    }

    /** It is over their shoulder, or they are in the air with it. */
    private void leaps(float dt) {
        if (held > 0) {
            if (!self.fights() || !self.able() || at == null) {
                held = -1; // whatever stopped them has taken care of their arm
            } else if (t >= held) {
                held = -1;
                if (!leapable(at)) {
                    self.letsGo();
                    return;
                }
                Person p = self.person();
                if (body == null) {
                    body = new com.example.abyss.entity.Player(p.x(), p.y(), p.z());
                }
                double yaw = me.yaw();
                body.teleport(p.x(), p.y(), p.z());
                body.yaw = (float) Math.toDegrees(yaw);
                body.vx = body.vy = body.vz = 0;
                body.onGround = true;
                met.clear();
                met.add(p);
                slam = new Slam(play, body, self.leaps(), (from, to) -> smashes(yaw, from, to), yaw, Math.hypot(aimX - p.x(), aimZ - p.z()));
                sounds(Sound.SWISH, 0.8f, 1.3f);
            }
        }
        if (slam == null) {
            return;
        }
        if (!self.fights() || !self.able()) {
            slam = null; // it was knocked out of their hands
            self.lands();
            return;
        }
        Slam s = slam;
        if (!s.tick(dt)) {
            slam = null;
        }
        body.tick(play.world, nothing, dt);
        self.led(body);
        if (slam == null) {
            self.lands();
            if (body.submerged <= 0.6f) {
                play.arts.smashes(me, s.yaw(), s.high());
            }
        }
    }

    /** Whoever is under it as it comes over is hit, whatever they hold up. */
    private void smashes(double yaw, float from, float to) {
        double y = body.y + me.eyes();
        for (float a = Math.max(from, -1.2f); a < to; a += 0.1f) {
            for (int side = -1; side <= 1; side++) {
                double c = Math.cos(yaw + side * 0.1);
                double n = Math.sin(yaw + side * 0.1);
                float[] ray = {(float) (c * Math.cos(a)), (float) -Math.sin(a), (float) (n * Math.cos(a))};
                double far = ground.free(body.x, y, body.z, ray, Slam.AHEAD + 0.45);
                Field.Met on = ground.touch(body.x, y, body.z, ray, far, met);
                if (on != null && met.add(on.who().self())) {
                    float[] moves = {(float) (-c * Math.sin(a)), (float) -Math.cos(a), (float) (-n * Math.sin(a))};
                    ground.lands(me, new Field.Blow(Weapon.DOWNSTROKE, true, false, 1, 0.6f + 0.05f * rank, true), on, body.x, y, body.z, ray, moves);
                }
            }
        }
    }

    // ------------------------------------------------------------------ what flies, reaches or pulls

    private boolean flings(Visitor v, double d, double up) {
        Kind w = self.person().weapon();
        if (has(Kind.HOUND_KNIVES) && knives == null && d < 13) {
            return winds(Kind.HOUND_KNIVES, false, () -> {
                Item one;
                while ((one = takes(Kind.HOUND_KNIVES)) != null) {
                    if (knives == null) {
                        knives = play.arts.art.add(new Knives(ground, me, one));
                    }
                    knives.lets(me.hand());
                }
                sounds(Sound.SWISH, 0.6f, 1.8f);
            });
        }
        if (w == Kind.CRESCENT && d > 3 && d < 14) {
            return winds(w, true, () -> {
                Item one = takes(Kind.CRESCENT);
                if (one != null) {
                    gone = Kind.CRESCENT;
                    self.holds(null);
                    double side = Math.random() < 0.5 ? 1 : -1;
                    crescent = play.arts.art.add(new Crescent(ground, me, one, me.looks(), Math.min(Crescent.FAR, d + 0.3), side, 0.15, true));
                }
            });
        }
        if (w == Kind.GIVE_AND_TAKE && line == null && d > 4 && d < 15) {
            return winds(w, true, () -> {
                Item one = takes(Kind.GIVE_AND_TAKE);
                if (one != null) {
                    gone = Kind.GIVE_AND_TAKE;
                    self.holds(null);
                    line = play.arts.art.add(new Line(ground, me, one, me.hand(), me.looks(), 27));
                    lined = t;
                }
            });
        }
        if (w == Kind.BACKBONE && d > 2.4 && d < 5.8 && up < 2.5 && (whip == null || !play.arts.art.all().contains(whip))) {
            return winds(w, false, () -> {
                float[] f = me.looks();
                float left = Math.random() < 0.5 ? 1 : -1;
                whip = play.arts.art.add(new Whip(ground, me, f, new float[]{f[2] * left, 0, -f[0] * left}, Math.random() < 0.3));
            });
        }
        if (has(Kind.FAR_FIST) && d > 3.6 && d < 17) {
            return winds(Kind.FAR_FIST, false, () -> play.arts.art.add(new FarBlow(ground, me, me.looks(), false)));
        }
        if (has(Kind.SKIPSTONE) && d > 6 && d < 15) {
            return winds(Kind.SKIPSTONE, true, () -> throwsIt(Kind.SKIPSTONE, me.looks(), 16));
        }
        if (v.beast() && has(Kind.BONE_OF_CONTENTION) && v.might() > 6 && d > 3) {
            return winds(Kind.BONE_OF_CONTENTION, false, () -> bone(v));
        }
        return false;
    }

    /** From their eyes to about somebody's knees. */
    private float[] low(Visitor v) {
        double dx = aimX - me.x();
        double dy = aimY - v.height() * 0.35 - me.y() - me.eyes();
        double dz = aimZ - me.z();
        double n = Math.max(0.1, Math.sqrt(dx * dx + dy * dy + dz * dz));
        return new float[]{(float) (dx / n), (float) (dy / n), (float) (dz / n)};
    }

    /** What they hold has come down, or gone across: some of it doesn't stop at somebody, and the ground and the rock get it as they do from the player. */
    void swung(com.example.abyss.life.Swing s) {
        if (s.with() == Weapon.DOWNSTROKE && !s.stabs() && s.up() < -0.55f) {
            play.arts.craters(me, me.yaw(), s.heavy());
        } else if (s.with() == Weapon.THIN_EDGE) {
            float[] f = me.looks();
            double level = Math.max(1e-3, Math.hypot(f[0], f[2]));
            float left = s.stabs() ? 1 : s.left();
            float up = s.stabs() ? 0 : s.up();
            float n = (float) Math.max(1e-3, Math.hypot(left, up));
            // To the left of where they look, and up from it, both square to that.
            float[] d = {(float) ((f[2] / level * left - f[0] * f[1] / level * up) / n), (float) (level * up / n), (float) ((-f[0] / level * left - f[2] * f[1] / level * up) / n)};
            play.arts.slices(new Fan(me.x(), me.y() + me.eyes(), me.z(), f, d, s.stabs() ? -0.1 : -0.9, s.stabs() ? 0.1 : 0.9, 0.5, Weapon.THIN_EDGE.reach + (s.heavy() ? 0.7 : 0)));
        }
    }

    /** What goes on by itself once it is out there. */
    private void carries(Visitor v, double d, float dt) {
        if (knives != null) {
            Being b = being(v);
            if (b != null) {
                knives.goes(b);
            }
        }
        if (self.person().weapon() == Kind.SMALL_MOON) {
            if (moon == null) {
                moon = play.arts.art.add(new Moon(ground, me));
            }
            if (self.able() && !moon.away()) {
                if (t > moons && d < 12) {
                    moon.circles(dt);
                }
                if (moon.charge() > 0.45 + 0.1 * (3 - Math.min(3, rank)) && d > 2.6 && d < 13) {
                    moon.shoots(low(v)); // for the legs: that heavy, it goes on into the ground behind them
                    moons = t + 2.4;
                }
            }
        }
        if (line != null) {
            boolean over = !play.arts.art.all().contains(line);
            if (line.holds()) {
                line.pulls(d > 2.2);
                if (d < 2.4 || t - lined > 4) {
                    line.comes();
                }
            } else if (t - lined > 2.2) {
                line.comes();
            }
            if (over || t - lined > 9) {
                line = null;
            }
        }
        if (has(Kind.THICK_AIR) && honey == null && t > honeyed + 5 && threatened(v, d)) {
            honey = play.arts.art.add(new Honey(me));
            play.arts.art.slows(honey, true);
            honeyed = t + 1.3 + 0.2 * rank;
            sounds(Sound.GROWTH_HURRIES, 0.35f, 0.5f);
        }
        if (self.person().weapon() == Kind.STANDING_CUT && t > hangs && d < 3.4 && self.able()) {
            // A cut left in the air between them: whoever comes on walks into it.
            hangs = t + 3.4;
            float[] f = me.looks();
            float n = (float) Math.max(1e-3, Math.hypot(f[0], f[2]));
            double y = me.y() + 1.25;
            if (self.throwsArm(Kind.STANDING_CUT, false)) {
                gives = () -> play.arts.art.add(new HangingCut(ground, me, new Fan(me.x(), y, me.z(), new float[]{f[0] / n, 0, f[2] / n}, new float[]{f[2] / n, 0, -f[0] / n}, -0.8, 0.8, 1, 2.5)));
                givesAt = t + 0.25;
            }
        }
    }

    /** Whether something is on its way to them that thick air would stop: an arrow, a thrown axe, or a blow. */
    private boolean threatened(Visitor v, double d) {
        if (d < 3 && v.strikes()) {
            return true;
        }
        for (Loose l : play.lying.all()) {
            double dx = me.x() - l.x;
            double dy = me.y() + 1 - l.y;
            double dz = me.z() - l.z;
            double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double fast = Math.sqrt(l.vx * l.vx + l.vy * l.vy + l.vz * l.vz);
            if (far < 9 && fast > 6 && (dx * l.vx + dy * l.vy + dz * l.vz) / (far * fast) > 0.8) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ what throws somebody back

    /** Lets all of a bottle's wind out: at somebody with a drop behind them, or because they have had about enough. */
    private boolean blows(Visitor v, double d) {
        if (!has(Kind.BOTTLE_OF_BREATH) || t < winds || d > 5.5 || v.beast() && v.might() > 40 || !(self.person().health() < 0.55f || drops(v))) {
            return false;
        }
        if (unsafe()) {
            return false; // it throws them back as well
        }
        winds = t + FILLS;
        return winds(Kind.BOTTLE_OF_BREATH, false, () -> play.arts.art.add(new Gale(ground, me, 0.85)));
    }

    /** Whether the ground ends within a few steps behind somebody. */
    private boolean drops(Visitor v) {
        double dx = v.x() - me.x();
        double dz = v.z() - me.z();
        return ends(v.x(), v.y(), v.z(), dx, dz, 5);
    }

    /** Whether it ends within a few steps at their own back. */
    private boolean unsafe() {
        double yaw = me.yaw();
        return ends(me.x(), me.y(), me.z(), -Math.cos(yaw), -Math.sin(yaw), 4);
    }

    private boolean ends(double x, double y, double z, double dx, double dz, double far) {
        double n = Math.max(0.1, Math.hypot(dx, dz));
        for (double on = 0.8; on < far; on += 0.8) {
            double f = Footing.ground(play.world, x + dx / n * on, y, z + dz / n * on, 2, 3);
            if (Double.isNaN(f)) {
                return !play.world.isSolidOrUnloaded((int) Math.floor(x + dx / n * on), (int) Math.floor(y + 1), (int) Math.floor(z + dz / n * on));
            }
            y = f;
        }
        return false;
    }

    /** What has gathered in their veins goes into whoever they reach. */
    private boolean shocks(Visitor v, double d, double up) {
        float own = self.grown(Kind.STORM_VEIN);
        if (own < 0.3f || charge < CHARGES || d > 2.3 || up > 1.6) {
            return false;
        }
        charge = 0;
        used.add(Kind.STORM_VEIN);
        float how = 0.2f + 0.3f * own;
        Being b = being(v);
        lands(b, new Field.Blow(Weapon.FISTS, true, false, 1, 0.3f + 4 * how, true), me.y() + 1.2);
        float[] f = me.looks();
        if (b != null) {
            play.arts.art.add(new Bolt(me.hand(), new double[]{b.x(), b.y() + b.tall() * 0.6, b.z()}, how));
            double k = 1 / Math.max(0.7, b.weight());
            b.flings(f[0] * 8 * how * k, 1.2 + 3 * how, f[2] * 8 * how * k, 0.5 + 1.6 * how);
        }
        sounds(Sound.THUNDER, 0.6f, 1.3f);
        return true;
    }

    private void lands(Being b, Field.Blow blow, double y) {
        if (b == null) {
            return;
        }
        double dx = b.x() - me.x();
        double dy = b.y() + b.tall() * 0.6 - y;
        double dz = b.z() - me.z();
        double n = Math.max(1e-3, Math.sqrt(dx * dx + dy * dy + dz * dz));
        float[] w = {(float) (dx / n), (float) (dy / n), (float) (dz / n)};
        Field.Met on = ground.touch(me.x(), y, me.z(), w, n + 1, Set.of(self.person()));
        if (on != null && on.who().self() == b.self()) {
            ground.lands(me, blow, on, me.x(), y, me.z(), w, w);
        }
    }

    // ------------------------------------------------------------------ head first

    /** Whether they are running at somebody that way just now. */
    boolean ramming() {
        return ramming > 0;
    }

    /** Down goes their head, and they come. Who steps aside has their back before them. */
    private boolean rams(Visitor v, double d, double up) {
        if (self.grown(Kind.RAM_BROW) < 0.3f || t < rams || d < 3.5 || d > 9 || up > 0.8 || v.might() > 60) {
            return false;
        }
        double dx = (v.x() - me.x()) / d;
        double dz = (v.z() - me.z()) / d;
        if (ends(me.x(), me.y(), me.z(), dx, dz, d + 2.5)) {
            return false; // nobody runs at somebody who stands before a drop
        }
        rams = t + 11;
        ram = new float[]{(float) dx, 0, (float) dz};
        ramming = 0.35 + (d + 1.5) / 9; // first the head goes down
        rammed = false;
        holed = false;
        sounds(Sound.OX_STEP, 0.8f, 1.3f);
        return true;
    }

    private void rushes(float dt) {
        ramming -= dt;
        if (!self.fights() || !self.able()) {
            ramming = 0;
            return;
        }
        Person p = self.person();
        play.town.folk.drags(null, p, ram[0] * 9, ram[2] * 9);
        for (Being b : ground.near(p.x() + ram[0] * 0.6, p.y() + 1, p.z() + ram[2] * 0.6, 0.6)) {
            if (rammed || b.self() == p || b.dead()) {
                continue;
            }
            rammed = true;
            used.add(Kind.RAM_BROW);
            ramming = 0;
            float own = self.grown(Kind.RAM_BROW);
            lands(b, new Field.Blow(Weapon.BROW, true, false, 1, 0.4f + 0.5f * own, false), p.y() + 1.35);
            double k = Math.min(1.3, 1 / Math.max(0.5, b.weight()));
            b.flings(ram[0] * (6 + 5 * own) * k, 3, ram[2] * (6 + 5 * own) * k, 0.8);
            sounds(Sound.HEAVY_LANDS, 1, 1.2f);
            return;
        }
        double free = Math.min(ground.free(p.x(), p.y() + 1.3, p.z(), ram, 1.4), ground.free(p.x(), p.y() + 0.9, p.z(), ram, 1.4));
        if (free < 0.7) {
            // They missed, and here is a wall: an old brow goes through it, once, and any other finds out that it is hard.
            boolean through = self.grown(Kind.RAM_BROW) > 0.8f && !holed && play.grown.through(p.x(), p.y(), p.z(), ram, free) > 0;
            holed = true;
            sounds(through ? Sound.ROCK_SPLITS : Sound.HEAVY_LANDS, 1, through ? 0.9f : 1);
            if (through) {
                ramming = Math.max(ramming, 0.3);
            } else {
                ramming = 0;
                play.town.folk.flings(null, p, -ram[0] * 3.2f, 1.6f, -ram[2] * 3.2f);
                rests = t + 1.6;
            }
        }
    }

    // ------------------------------------------------------------------ by itself

    /** The tail strikes at whoever gets behind them. */
    private boolean stings(Visitor v, double d) {
        if (self.grown(Kind.STING) < 0.3f || t < stings || d > 2.3
                || Math.abs(Math.IEEEremainder(Math.atan2(v.z() - me.z(), v.x() - me.x()) - self.person().yaw(), 2 * Math.PI)) < 1.9) {
            return false;
        }
        stings = t + 2.2;
        used.add(Kind.STING);
        lands(being(v), new Field.Blow(Weapon.STING, false, true, 1, 0.8f, true), me.y() + 1.2);
        return true;
    }

    // ------------------------------------------------------------------ away from here

    /** They run from somebody: what they have goes between them. */
    void flees(double fromX, double fromY, double fromZ, boolean beast) {
        double d = Math.hypot(fromX - me.x(), fromZ - me.z());
        if (t < thorns || d > 12) {
            return;
        }
        thorns = t + 2.5;
        double n = Math.max(0.1, d);
        float[] back = {(float) ((fromX - me.x()) / n), 0.15f, (float) ((fromZ - me.z()) / n)};
        if (beast && has(Kind.BONE_OF_CONTENTION)) {
            throwsIt(Kind.BONE_OF_CONTENTION, new float[]{back[2], 0.3f, -back[0]}, 8);
        } else if (has(Kind.QUICKTHORN) && d > 2.5) {
            throwsIt(Kind.QUICKTHORN, back, (float) Math.min(9, 2 + d));
        } else if (self.grown(Kind.SMALL_WEATHER) > 0.3f && t - mist > 60) {
            mist = t;
            rain = play.arts.art.add(new Rain(ground, me));
        }
    }

    /** Something with teeth would rather have that, and nobody else to have it. */
    private void bone(Visitor v) {
        double yaw = me.yaw() + (Math.random() < 0.5 ? 1 : -1);
        throwsIt(Kind.BONE_OF_CONTENTION, new float[]{(float) Math.cos(yaw), 0.3f, (float) Math.sin(yaw)}, 8);
    }

    private void throwsIt(Kind k, float[] way, float fast) {
        Item i = takes(k);
        if (i == null) {
            return;
        }
        Loose l = play.lying.drop(i, me.x() + way[0] * 0.4, me.y() + 1.2, me.z() + way[2] * 0.4, (float) Math.atan2(way[2], way[0]), way[0] * fast, 1 + way[1] * fast, way[2] * fast, play.air.age());
        if (play.prey != null) {
            play.prey.pit.thrown(l, null);
        }
        sounds(Sound.SWISH, 0.5f, 1.2f);
    }

    private Being being(Visitor v) {
        return v == play.town ? ground.me : v instanceof Foe f ? f.being() : null;
    }

    private void sounds(Sound s, float loud, float pitch) {
        play.heard(s, me.x(), me.y() + 1.2, me.z(), loud, pitch);
    }
}
