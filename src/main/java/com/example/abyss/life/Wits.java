package com.example.abyss.life;

import com.example.abyss.item.Injuries;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Soul.Mode;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Comparator;
import java.util.List;

/**
 * What people who fight make of where they stand, of who is with them, and of how it goes for them. They keep moving between blows, don't stand with their backs to a
 * drop and like it when somebody else does, go round whoever looks another way, and know when they have had enough. How a blow itself goes is in {@link Folk}.
 */
final class Wits {

    /** A drop or water near somebody: which way from them, and how far. How deep it goes is all the same to whoever fights for their life. */
    record Edge(double ux, double uz, double far) {
    }

    /** From how deep on a step down is a drop, in blocks. */
    private static final double DROP = 1.6;
    /** Further from them than this it is of no use to anybody, in blocks. */
    private static final double BY = 2;
    /** From how near two hands reach somebody. */
    static final double HANDS = 1.55;
    /** Seconds somebody goes round for, before they come on from wherever they are. */
    private static final double ROUNDS = 4.5;
    /** How far a cry for help is heard, in blocks, and by how many of those who aren't guards it is answered. */
    static final double CRY = 26;
    private static final int HELPERS = 2;

    private final Folk folk;

    Wits(Folk folk) {
        this.folk = folk;
    }

    // ------------------------------------------------------------------ the place

    /** What goes down that way before anything is in the way, or null. */
    Edge edge(double x, double y, double z, double ux, double uz, double within) {
        for (double on = 0.25; on <= within; on += 0.25) {
            double px = x + ux * on;
            double pz = z + uz * on;
            double f = folk.foot(px, y, pz);
            if (!Double.isNaN(f)) {
                y = f;
                continue;
            }
            for (double up = 0.3; up < 1.8; up += 0.25) {
                if (solid(px, y + up, pz)) {
                    return null; // a wall, or a rail
                }
            }
            double down = 0;
            while (down < DROP && !solid(px, y - down - 0.1, pz) && !VoxelType.isWater(folk.at(px, y - down - 0.1, pz))) {
                down += 0.25;
            }
            boolean wet = VoxelType.isWater(folk.at(px, y - down - 0.1, pz)) && VoxelType.isWater(folk.at(px, y - down - 1.3, pz));
            return wet || down >= DROP ? new Edge(ux, uz, on) : null;
        }
        return null;
    }

    private boolean solid(double x, double y, double z) {
        int id = folk.at(x, y, z);
        return id > 0 && VoxelType.isSolid(id);
    }

    /** The nearest drop round a place, or null. */
    Edge nearest(double x, double y, double z, double within) {
        Edge best = null;
        for (int k = 0; k < 8; k++) {
            Edge e = edge(x, y, z, Math.cos(k * Math.PI / 4), Math.sin(k * Math.PI / 4), best == null ? within : best.far - 0.25);
            best = e == null ? best : e;
        }
        return best;
    }

    // ------------------------------------------------------------------ on their feet

    /** One step that way, with their face to whoever it is about, if there is ground there and beyond, and nobody. */
    private boolean steps(Person p, Soul s, double ux, double uz, double speed, float dt) {
        double go = speed * dt;
        double y = folk.foot(s.x + ux * go, s.y, s.z + uz * go);
        double on = folk.foot(s.x + ux * (go + 0.4), Double.isNaN(y) ? s.y : y, s.z + uz * (go + 0.4));
        if (Double.isNaN(y) || Double.isNaN(on) || Math.abs(y - s.y) > 0.6) {
            return false;
        }
        for (Person q : folk.off) {
            double dx = q.soul.x - s.x;
            double dz = q.soul.z - s.z;
            if (q != p && !q.dead() && !q.out() && Math.hypot(dx, dz) < 0.75 && dx * ux + dz * uz > 0 && Math.abs(q.soul.y - s.y) < 1.5) {
                return false;
            }
        }
        s.x += ux * go;
        s.z += uz * go;
        s.y += Math.clamp(y - s.y, -dt * 9, dt * 7);
        return true;
    }

    /** Goes round somebody toward where they would be seen from them in that direction, so far off. False if there is no getting there. */
    private boolean round(Person p, Soul s, Visitor v, double bearing, double off, double speed, float dt) {
        double b = Math.atan2(s.z - v.z(), s.x - v.x());
        double d = Math.hypot(s.z - v.z(), s.x - v.x());
        double turn = Math.IEEEremainder(bearing - b, 2 * Math.PI);
        double side = Math.clamp(turn * Math.max(1, d) / 0.5, -1, 1);
        double out = Math.clamp((off - d) / 0.4, -1, 1);
        double ux = -Math.sin(b) * side + Math.cos(b) * out;
        double uz = Math.cos(b) * side + Math.sin(b) * out;
        double n = Math.hypot(ux, uz);
        folk.faces(s, v, dt);
        if (n < 0.15) {
            return true;
        }
        double most = speed * Math.min(1, n) * Folk.lame(p);
        // Along beside them if it isn't to be had both at once.
        return steps(p, s, ux / n, uz / n, most, dt) || Math.abs(side) > 0.2 && steps(p, s, -Math.sin(b) * Math.signum(side), Math.cos(b) * Math.signum(side), most, dt);
    }

    /**
     * What they do with their feet while they don't strike.
     *
     * @param d     how far off somebody is, and {@code reach} from how far they hit them
     * @param level whether they stand on the same ground
     * @return whether that is all they do for now
     */
    boolean moves(Person p, Soul s, Visitor v, double d, double reach, boolean level, float dt) {
        Swing swing = s.stance.swing;
        if (!level || d > 6 || swing.coming()) {
            return false;
        }
        double t = folk.t;
        if (t - s.looked > 0.3) {
            s.looked = t;
            s.brink = nearest(s.x, s.y, s.z, 1.5);
            s.ledge = nearest(v.x(), v.y(), v.z(), BY);
        }
        double b = Math.atan2(s.z - v.z(), s.x - v.x());
        // Nobody who has a choice stands between somebody and a drop.
        if (s.brink != null && d < 3.2 && s.brink.ux * Math.cos(b) + s.brink.uz * Math.sin(b) > 0.25 && t > s.hurries) {
            double away = Math.atan2(-s.brink.uz, -s.brink.ux);
            double turn = Math.IEEEremainder(away - b, 2 * Math.PI);
            if (round(p, s, v, b + Math.copySign(Math.min(1.2, Math.abs(turn)), turn), Math.max(1.4, Math.min(d, 2.2)), 3.4, dt)) {
                return true;
            }
            s.hurries = t + 1.5; // there is no other place
        }
        if (pushes(p, s, v, d, b, dt)) {
            return true;
        }
        s.blocked = !friend(p, s, v) ? 0 : s.blocked == 0 ? t : s.blocked;
        if (s.blocked > 0 && t - s.blocked < 2.5) {
            // A friend is in the way: to one side of them.
            round(p, s, v, b + side(p) * 0.8, Math.max(d, 1.6), 2.2, dt);
            return true;
        }
        if (behind(p, s, v, d, b, reach, dt)) {
            return true;
        }
        if (t < s.strikes - 0.3 && d < reach + 1.9 && !swing.wards()) {
            // Between two blows: a step back, and on round them.
            if (t > s.sways) {
                s.sways = t + 1.4 + (folk.dice(p) & 7) * 0.2;
                s.side = (folk.dice(p) & 8) == 0 ? 1 : -1;
            }
            if (!round(p, s, v, b + s.side * 0.5, reach + (Weapon.of(s.weapon).reach > 3 ? 0 : 0.55), p.mind != null ? 1.6 + 0.35 * p.delver() : 1.35, dt)) {
                s.side = -s.side;
            }
            return true;
        }
        return false;
    }

    /** A step to one side, to see past somebody. */
    void aside(Person p, Soul s, Visitor v, float dt) {
        double b = Math.atan2(s.z - v.z(), s.x - v.x());
        round(p, s, v, b + side(p) * 0.8, Math.hypot(s.z - v.z(), s.x - v.x()), p.mind != null ? 2.2 + 0.4 * p.delver() : 2, dt);
    }

    /** A number of their own, the same every time, as long as it is them. */
    private static int own(Person p) {
        int h = (p.id.hashCode() * 31 + p.before) * 0x9E3779B1;
        return h >>> 16 ^ h >>> 24;
    }

    private static int side(Person p) {
        return (p.id.hashCode() & 1) == 0 ? 1 : -1;
    }

    // ------------------------------------------------------------------ two hands

    /** Gets to where somebody has a drop behind them, and pushes; or pushes because nothing else gets through. */
    private boolean pushes(Person p, Soul s, Visitor v, double d, double b, float dt) {
        double t = folk.t;
        if (v.beast() || t < s.shoves || p.wound(Injuries.Part.LEFT_ARM) > 1 || p.wound(Injuries.Part.RIGHT_ARM) > 1) {
            return false;
        }
        boolean ready = s.stance.swing.ready() && !s.stance.swing.wards();
        Edge e = s.ledge;
        if (e != null) {
            double from = Math.atan2(-e.uz, -e.ux);
            double turn = Math.IEEEremainder(from - b, 2 * Math.PI);
            if (Math.abs(turn) < 0.5 && d < HANDS) {
                if (ready) {
                    shove(s);
                }
                return true;
            }
            if (s.rounds == 0) {
                s.rounds = t;
            }
            if (t - s.rounds < ROUNDS && d < 4 && round(p, s, v, Math.abs(turn) < 0.5 ? from : b + Math.copySign(Math.min(1.3, Math.abs(turn)), turn), Math.abs(turn) < 0.5 ? 1.15 : 1.7, 3.2, dt)) {
                return true;
            }
            s.rounds = 0;
            s.shoves = t + 5; // it can't be had
            return false;
        }
        s.rounds = 0;
        // Whoever hides behind what they hold, or is too near for something long.
        boolean hides = v.wards() && s.kept > 0.9;
        boolean near = Weapon.of(s.weapon).reach > 3 && d < 1.25;
        if ((hides || near) && ready) {
            if (d < HANDS) {
                shove(s);
            } else {
                round(p, s, v, b, 1.2, 3, dt);
            }
            return true;
        }
        return false;
    }

    private void shove(Soul s) {
        s.stance.swing.heave();
        s.landed = false;
        s.aims = Injuries.Part.BODY;
        s.lamp = false;
        s.rounds = 0;
        s.kept = 0;
        s.shoves = folk.t + (s.ledge != null ? 2.6 : 5);
        s.strikes = Math.max(s.strikes, folk.t + 1.3);
    }

    // ------------------------------------------------------------------ several at one

    /** Whoever else is at somebody, and near enough to be reckoned with. */
    private List<Person> with(Person p, Visitor v) {
        return folk.off.stream().filter(q -> q != p && q.soul.mode == Mode.FIGHT && q.soul.at == v && folk.t >= q.soul.sets && q.soul.floored <= 0
                && Math.hypot(q.soul.x - v.x(), q.soul.z - v.z()) < 7 && Math.abs(q.soul.y - v.y()) < 2).toList();
    }

    /** Whether one of theirs stands between them and whoever they are at. */
    private boolean friend(Person p, Soul s, Visitor v) {
        return folk.off.stream().anyMatch(q -> q != p && !q.dead() && !q.out() && q.soul.floored <= 0 && between(q.soul.x, q.soul.z, s.x, s.z, v.x(), v.z(), 0.45));
    }

    /** Whether a place is on the way from one to another, within so much of it. */
    static boolean between(double x, double z, double ax, double az, double bx, double bz, double by) {
        double dx = bx - ax;
        double dz = bz - az;
        double d = Math.max(1e-3, Math.hypot(dx, dz));
        double on = ((x - ax) * dx + (z - az) * dz) / d;
        return on > 0.2 && on < d - 0.2 && Math.abs((x - ax) * dz - (z - az) * dx) / d < by;
    }

    /** One of them stays before somebody, and the others go round to their back. They come at them from there, or when it takes too long. */
    private boolean behind(Person p, Soul s, Visitor v, double d, double b, double reach, float dt) {
        List<Person> with = with(p, v);
        double t = folk.t;
        if (with.isEmpty()) {
            s.round = 0;
            return false;
        }
        double off = Math.abs(Math.IEEEremainder(b - v.yaw(), 2 * Math.PI));
        int nearer = 0;
        for (Person q : with) {
            double o = Math.abs(Math.IEEEremainder(Math.atan2(q.soul.z - v.z(), q.soul.x - v.x()) - v.yaw(), 2 * Math.PI));
            nearer += o < off || o == off && q.id.compareTo(p.id) < 0 ? 1 : 0;
        }
        // They don't all strike at once: they would hit each other.
        for (Person q : with) {
            if (q.soul.stance.swing != null && q.soul.stance.swing.coming()) {
                s.strikes = Math.max(s.strikes, t + 0.3);
            }
        }
        if (nearer == 0) {
            s.round = 0;
            return false; // they are the one who is looked at
        }
        if (s.round == 0) {
            s.round = t;
        }
        if (t - s.round > ROUNDS) {
            s.round = t < s.round + ROUNDS + 2 ? s.round : 0;
            return false;
        }
        double side = Math.signum(Math.IEEEremainder(b - v.yaw(), 2 * Math.PI));
        double to = v.yaw() + side * (Math.PI - 0.55 * (nearer - 1));
        double turn = Math.IEEEremainder(to - b, 2 * Math.PI);
        if (Math.abs(turn) < 0.75) {
            return false; // there they are
        }
        return round(p, s, v, b + Math.copySign(Math.min(1.2, Math.abs(turn)), turn), Math.max(reach + 0.9, 2.3), 3.6, dt);
    }

    // ------------------------------------------------------------------ out of the way

    /** Whether they throw themselves aside from a blow that comes: only who has learned it, and not again at once. */
    boolean rolls(Person p, Soul s, Visitor v) {
        int often = p.guard() == 2 ? 35 : p.mind != null ? Math.max(0, 10 + 15 * p.delver()) : p.delver() >= 2 ? 40 : 0;
        if (folk.t < s.rolls || Folk.lame(p) < 0.7 || folk.dice(p) / 11 % 100 >= often) {
            return false;
        }
        double b = Math.atan2(s.z - v.z(), s.x - v.x());
        int side = (folk.dice(p) & 1) == 0 ? 1 : -1;
        for (double a : new double[]{1.25 * side, -1.25 * side, 0}) {
            double ux = Math.cos(b + a);
            double uz = Math.sin(b + a);
            boolean free = true;
            double y = s.y;
            for (double on = 0.4; on < 3.3 && free; on += 0.4) {
                y = folk.foot(s.x + ux * on, y, s.z + uz * on);
                free = !Double.isNaN(y) && Math.abs(y - s.y) < 1.1;
            }
            if (free) {
                s.roll = 0;
                s.rollX = ux;
                s.rollZ = uz;
                s.rolls = folk.t + (p.mind != null ? 3.6 - 0.45 * p.delver() : 3.5);
                s.stance.swing.drop();
                s.landed = true;
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ how it goes

    /**
     * Somebody who fights or runs was hit. Most have had enough before it kills them: they give up if whoever did it is right there, and else they run. Some never do.
     * Nobody gives up to somebody who is known to have killed people who had.
     */
    void hurt(Person p, Visitor v) {
        Soul s = p.soul;
        if (v == null || !p.off() || p.dead() || p.isChild() || p.isLeader() || p.out()) {
            return;
        }
        boolean fights = s.mode == Mode.FIGHT || s.mode == Mode.CATCH || s.mode == Mode.SEARCH;
        if (!fights && (s.mode != Mode.FLEE || folk.t - s.since < 0.8)) {
            return;
        }
        boolean useless = p.disarmed() || p.lamed();
        if (!useless && p.health() > nerve(p, v)) {
            return;
        }
        int kind = s.practice ? 7 : own(p) & 7;
        boolean merciless = !s.practice && (v.beast() || folk.standing(v).slain() > 0);
        if (!useless && kind == 0) {
            return; // to the end
        }
        double d = Math.hypot(v.x() - s.x, v.z() - s.z);
        boolean cornered = s.mode == Mode.FLEE && d < 3;
        if (!useless && p.mind != null && p.mind.slips(v)) {
            folk.runs(p, v);
            return;
        }
        if (merciless ? p.lamed() : d < 5 && (kind > 2 || cornered || p.lamed())) {
            folk.givesUp(p, v);
        } else {
            folk.runs(p, v);
        }
    }

    /** At how much of their health they have had enough: the less, the better they are at it, and with friends beside them. */
    double nerve(Person p, Visitor v) {
        double n = p.guard() >= 0 ? 0.42 - 0.1 * p.guard() : p.delver() > 0 ? 0.45 - 0.07 * p.delver() : 0.5;
        n -= 0.07 * Math.min(2, with(p, v).size());
        return Math.clamp(n + Math.min(0.12, v.might() / 400), 0.12, 0.6);
    }

    /** Whoever hears somebody cry for help and would come: guards, and two or so of those who are strong enough for it. */
    void cries(Person p, Soul s, Visitor v) {
        double t = folk.t;
        if (s.practice || t < s.cries || t - s.since < 1 || p.guard() >= 0 && !with(p, v).isEmpty() || p.health() > 0.85 && p.guard() >= 0) {
            return;
        }
        s.cries = t + 7;
        if (p.mind == null) { // nobody would come, down there
            folk.say(p, Words.help(p.guard() >= 0, folk.dice(p)));
        }
        for (Person q : folk.near()) {
            if (q != p && q.guard() >= 0 && !q.dead() && !q.asleep() && hears(q, s.x, s.y, s.z)) {
                folk.told(p, v);
                break;
            }
        }
        rally(p, v);
    }

    private boolean hears(Person q, double x, double y, double z) {
        double d = Math.hypot(q.x - x, q.z - z);
        return Math.abs(q.y - y) < 9 && d < CRY && (d < CRY * 0.5 || folk.clear(q.x, q.y + 1.6, q.z, x, y + 1.6, z));
    }

    /** Some of those who are near come to help somebody who is being beaten. */
    void rally(Person victim, Visitor v) {
        if (victim.guard() >= 0 || folk.yielding(v) || v.might() >= 45 || folk.standing(v).slain() > 0) {
            return;
        }
        long there = folk.off.stream().filter(q -> q != victim && q.guard() < 0 && q.soul.mode == Mode.FIGHT && q.soul.at == v).count();
        List<Person> come = folk.near().stream().filter(q -> q != victim && !q.dead() && !q.off() && !q.asleep() && !q.isChild() && !q.isLeader() && q.guard() < 0 && !Folk.shady(q) && !q.tired(folk.age())
                        && (victim.delver() > 0 ? q.delver() > 0 : q.delver() <= 0 && Words.sturdy(q.role)) && q.health() > 0.7f && (q.role.equals(victim.role) || (own(q) & 3) != 0) && hears(q, victim.x, victim.y, victim.z))
                .sorted(Comparator.comparingDouble(q -> Math.hypot(q.x - victim.x, q.z - victim.z))).limit(Math.max(0, HELPERS - there)).toList();
        for (Person q : come) {
            folk.helps(q, v);
        }
    }

    /** What somebody goes for: the middle mostly, the arm of whoever hides behind what is in it, and in the dark now and then the light they have. */
    void aims(Person p, Soul s, Visitor v, int dice) {
        s.lamp = v.glare() > 0 && dice % 3 == 1;
        s.aims = s.lamp ? Injuries.Part.BODY : (v.wards() || v.might() > 20) && dice % 5 < 2 ? Injuries.Part.RIGHT_ARM : Folk.aims(Weapon.of(s.weapon), dice / 5);
    }

    /** Whether a blow that found nobody goes on into somebody else who stands there. */
    Person beyond(Person p, Soul s, double reach) {
        double yaw = s.yaw;
        for (Person q : folk.near()) {
            double dx = q.x - s.x;
            double dz = q.z - s.z;
            double d = Math.hypot(dx, dz);
            if (q != p && !q.dead() && !q.isChild() && !q.isLeader() && d < reach && Math.abs(q.y - s.y) < 1 && Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - yaw, 2 * Math.PI)) < 0.55) {
                return q;
            }
        }
        return null;
    }

    /** What a guard has in hand, by how far they have come. */
    static Kind arms(Person p) {
        return p.guard() == 0 ? Kind.SPEAR : Kind.SWORD;
    }
}
